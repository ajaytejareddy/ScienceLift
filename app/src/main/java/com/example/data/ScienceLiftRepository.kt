package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ScienceLiftRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun handleStreamError(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- INITIALIZATION & SEEDING ---

    suspend fun ensureUserInitialized(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val userPath = "users/$uid"
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            if (!userDoc.exists()) {
                val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "ScienceLifter").take(80)
                val friendCode = generateFriendCode(uid)
                val photoUrl = user.photoUrl?.toString()?.take(600)

                val profilePayload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("photoUrl", photoUrl)
                    put("friendCode", friendCode)
                    put("goal", FitnessGoal.LOSE_FAT.name)
                    put("activeProgramId", "prog_ulppl")
                    put("unitSystem", UnitSystem.LBS.name)
                    put("friendUids", emptyList<String>())
                    put("reminderEnabled", false)
                    put("reminderHour", 18)
                    put("reminderMinute", 0)
                    put("reminderDays", listOf("MON", "TUE", "THU", "FRI", "SAT"))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }

                val publicPayload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("photoUrl", photoUrl)
                    put("friendCode", friendCode)
                    put("goal", FitnessGoal.LOSE_FAT.name)
                    put("totalWorkouts", 0)
                    put("totalVolumeLbs", 0.0)
                    put("currentStreakDays", 0)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }

                val codePayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "friendCode" to friendCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                val batch = db.batch()
                batch.set(db.collection("users").document(uid), profilePayload)
                batch.set(db.collection("publicProfiles").document(uid), publicPayload)
                batch.set(db.collection("friendCodes").document(friendCode), codePayload)

                StarterCatalog.defaultPrograms(uid).forEach { prog ->
                    batch.set(
                        db.collection("users").document(uid).collection("programs").document(prog.id),
                        programToCreateMap(uid, prog)
                    )
                }

                StarterCatalog.defaultExercises(uid).forEach { ex ->
                    batch.set(
                        db.collection("users").document(uid).collection("exercises").document(ex.id),
                        exerciseToCreateMap(uid, ex)
                    )
                }
                batch.commit().await()
            } else {
                migrateLegacyAssistedPullupsToInvertedRow(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    /**
     * One-time idempotent migration for existing accounts so Pull Day / Upper Strength
     * and the exercise catalog use Inverted Row (with its BWS Inverted Row video)
     * instead of Machine Assisted Pull-Ups.
     */
    private suspend fun migrateLegacyAssistedPullupsToInvertedRow(uid: String) {
        try {
            val userRef = db.collection("users").document(uid)
            val programsSnap = userRef.collection("programs").get().await()
            programsSnap.documents.forEach { doc ->
                val prog = doc.toObject(WorkoutProgram::class.java) ?: return@forEach
                val migrated = StarterCatalog.migrateAssistedPullupProgram(prog) ?: return@forEach
                doc.reference.update(
                    mapOf(
                        "days" to migrated.days.take(7).map { dayToMap(it) },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val assistedDocRef = userRef.collection("exercises").document("ex_assisted_pullup")
            val assistedSnap = assistedDocRef.get().await()
            if (assistedSnap.exists() && assistedSnap.getBoolean("custom") != true) {
                assistedDocRef.delete().await()
            }

            val invertedDocRef = userRef.collection("exercises").document("ex_inverted_row")
            val invertedSnap = invertedDocRef.get().await()
            if (!invertedSnap.exists()) {
                val invertedDef = StarterCatalog.defaultExercises(uid)
                    .firstOrNull { it.id == "ex_inverted_row" }
                if (invertedDef != null) {
                    invertedDocRef.set(exerciseToCreateMap(uid, invertedDef)).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking best-effort migration; retries cleanly on next online launch
        }
    }

    // --- REALTIME OBSERVATION FLOWS ---

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observePrograms(): Flow<List<WorkoutProgram>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/programs"
        emitAll(
            db.collection("users").document(uid).collection("programs").snapshots()
                .map { snap -> snap.toObjects(WorkoutProgram::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeExercises(): Flow<List<ExerciseDefinition>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/exercises"
        emitAll(
            db.collection("users").document(uid).collection("exercises").snapshots()
                .map { snap ->
                    snap.toObjects(ExerciseDefinition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeWorkouts(): Flow<List<WorkoutSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/workouts"
        emitAll(
            db.collection("users").document(uid).collection("workouts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(300)
                .snapshots()
                .map { snap -> snap.toObjects(WorkoutSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeAiReviews(): Flow<List<AiProgressReview>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/insights"
        emitAll(
            db.collection("users").document(uid).collection("insights")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(AiProgressReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeWeightLogs(): Flow<List<BodyWeightEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/weightLogs"
        emitAll(
            db.collection("users").document(uid).collection("weightLogs")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(365)
                .snapshots()
                .map { snap -> snap.toObjects(BodyWeightEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeFriendsFeed(): Flow<List<SocialPost>> = flow {
        val uid = requireUserId()
        val path = "socialPosts"
        emitAll(
            db.collection("socialPosts")
                .whereArrayContains("audienceUids", uid)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeCommunityFeed(): Flow<List<SocialPost>> = flow {
        val uid = requireUserId()
        val path = "socialPosts"
        emitAll(
            db.collection("socialPosts")
                .whereEqualTo("visibility", SocialVisibility.COMMUNITY.name)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeComments(post: SocialPost): Flow<List<SocialComment>> = flow {
        val uid = requireUserId()
        val path = "socialPosts/${post.id}/comments"
        val query = if (post.visibility == SocialVisibility.COMMUNITY.name) {
            db.collection("socialPosts").document(post.id).collection("comments")
                .whereEqualTo("visibility", SocialVisibility.COMMUNITY.name)
                .limit(100)
        } else {
            db.collection("socialPosts").document(post.id).collection("comments")
                .whereArrayContains("audienceUids", uid)
                .limit(100)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SocialComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    // --- PROFILE & SETTINGS MUTATIONS ---

    suspend fun updateProfilePreferences(
        goal: FitnessGoal? = null,
        activeProgramId: String? = null,
        unitSystem: UnitSystem? = null,
        reminderEnabled: Boolean? = null,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
        reminderDays: List<String>? = null,
        experienceLevel: ExperienceLevel? = null,
        equipmentPreset: EquipmentPreset? = null,
        availableEquipment: List<String>? = null,
        preferredDurationMinutes: Int? = null,
        injuryAreas: List<String>? = null,
        targetWeightLbs: Double? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = buildMap<String, Any> {
                goal?.let { put("goal", it.name) }
                activeProgramId?.takeIf { it.isNotBlank() }?.let { put("activeProgramId", it) }
                unitSystem?.let { put("unitSystem", it.name) }
                reminderEnabled?.let { put("reminderEnabled", it) }
                reminderHour?.let { put("reminderHour", it.coerceIn(0, 23)) }
                reminderMinute?.let { put("reminderMinute", it.coerceIn(0, 59)) }
                reminderDays?.let { put("reminderDays", it.take(7)) }
                experienceLevel?.let { put("experienceLevel", it.name) }
                equipmentPreset?.let { put("equipmentPreset", it.name) }
                availableEquipment?.let { put("availableEquipment", it.distinct().take(12)) }
                preferredDurationMinutes?.let { put("preferredDurationMinutes", it.coerceIn(15, 120)) }
                injuryAreas?.let { put("injuryAreas", it.distinct().take(6)) }
                targetWeightLbs?.let { put("targetWeightLbs", it.coerceIn(0.0, 1500.0)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            if (goal != null) {
                db.collection("publicProfiles").document(uid).update(
                    mapOf("goal" to goal.name, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PROGRAM & EXERCISE MUTATIONS ---

    suspend fun saveProgram(program: WorkoutProgram, isNew: Boolean): Result<String> {
        var path = "users/unknown/programs"
        return try {
            val uid = requireUserId()
            val docId = if (isNew || program.id.isBlank()) {
                "prog_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            } else {
                program.id
            }
            path = "users/$uid/programs/$docId"
            val docRef = db.collection("users").document(uid).collection("programs").document(docId)
            if (isNew) {
                docRef.set(programToCreateMap(uid, program)).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to program.name.trim().take(100),
                        "phaseLabel" to program.phaseLabel.trim().take(100),
                        "goal" to FitnessGoal.safeValueOf(program.goal).name,
                        "days" to program.days.take(7).map { dayToMap(it) },
                        "custom" to program.custom,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProgram(programId: String): Result<Unit> {
        var path = "users/unknown/programs/$programId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/programs/$programId"
            db.collection("users").document(uid).collection("programs").document(programId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExercise(exercise: ExerciseDefinition, isNew: Boolean): Result<String> {
        var path = "users/unknown/exercises"
        return try {
            val uid = requireUserId()
            val cleanName = exercise.name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Exercise name cannot be blank" }
            val docId = if (isNew || exercise.id.isBlank()) {
                "ex_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            } else {
                exercise.id
            }
            path = "users/$uid/exercises/$docId"
            val docRef = db.collection("users").document(uid).collection("exercises").document(docId)
            val safe = exercise.copy(
                name = cleanName,
                defaultRestSeconds = exercise.defaultRestSeconds.coerceIn(15, 600),
                notes = exercise.notes.trim().take(500),
                youtubeUrl = exercise.youtubeUrl.trim().take(300)
            )
            val shouldCreate = isNew || !docRef.get().await().exists()
            if (shouldCreate) {
                docRef.set(exerciseToCreateMap(uid, safe)).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to safe.name,
                        "primaryMuscle" to safe.primaryMuscle.take(40),
                        "secondaryMuscles" to safe.secondaryMuscles.take(6),
                        "equipment" to safe.equipment.take(40),
                        "unilateral" to safe.unilateral,
                        "defaultRestSeconds" to safe.defaultRestSeconds,
                        "thumbnailKey" to safe.thumbnailKey.take(40),
                        "custom" to safe.custom,
                        "notes" to safe.notes,
                        "youtubeUrl" to safe.youtubeUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExercise(exerciseId: String): Result<Unit> {
        var path = "users/unknown/exercises/$exerciseId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/exercises/$exerciseId"
            db.collection("users").document(uid).collection("exercises").document(exerciseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WORKOUT SESSION MUTATIONS ---

    suspend fun logWorkoutSession(
        session: WorkoutSession,
        newTotalWorkouts: Int,
        newTotalVolumeLbs: Double,
        newStreakDays: Int,
        createdAtMillis: Long? = null
    ): Result<String> {
        var path = "users/unknown/workouts"
        return try {
            val uid = requireUserId()
            val docId = "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            path = "users/$uid/workouts/$docId"
            val nowMillis = System.currentTimeMillis()
            val createdAtValue: Any = if (createdAtMillis != null && createdAtMillis < nowMillis - 1000L) {
                com.google.firebase.Timestamp(java.util.Date(createdAtMillis))
            } else {
                FieldValue.serverTimestamp()
            }
            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("programId", session.programId.take(128))
                put("dayKey", session.dayKey.take(10))
                put("weekKey", session.weekKey.take(16))
                put("title", session.title.trim().ifBlank { "Workout" }.take(100))
                put("focusSubtitle", session.focusSubtitle.trim().take(100))
                put("durationSeconds", session.durationSeconds.coerceIn(0, 86400))
                put("totalVolumeLbs", session.totalVolumeLbs.coerceIn(0.0, 10_000_000.0))
                put("prCount", session.prCount.coerceIn(0, 100))
                put("activityType", ActivityType.safeValueOf(session.activityType).name)
                put("exercises", session.exercises.take(30).map { loggedExerciseToMap(it) })
                put("notes", session.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000))
                put("createdAt", createdAtValue)
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            val batch = db.batch()
            batch.set(
                db.collection("users").document(uid).collection("workouts").document(docId),
                payload
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "totalWorkouts" to newTotalWorkouts.coerceIn(0, 100_000),
                    "totalVolumeLbs" to newTotalVolumeLbs.coerceIn(0.0, 1_000_000_000.0),
                    "currentStreakDays" to newStreakDays.coerceIn(0, 10_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkoutSession(
        existing: WorkoutSession,
        updated: WorkoutSession
    ): Result<String> {
        var path = "users/unknown/workouts/${existing.id}"
        return try {
            val uid = requireUserId()
            require(existing.id.isNotBlank()) { "Existing session ID required for update" }
            path = "users/$uid/workouts/${existing.id}"
            val workoutsCol = db.collection("users").document(uid).collection("workouts")
            val safeTitle = updated.title.trim().ifBlank { "Active Recovery" }.take(100)
            val safeSubtitle = updated.focusSubtitle.trim().take(100)
            val safeDuration = updated.durationSeconds.coerceIn(0, 86400)
            val safeNotes = updated.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
            val safeType = ActivityType.safeValueOf(updated.activityType).name

            if (existing.activityType == safeType) {
                val updates = buildMap<String, Any?> {
                    put("title", safeTitle)
                    put("focusSubtitle", safeSubtitle)
                    put("durationSeconds", safeDuration)
                    put("notes", safeNotes)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                workoutsCol.document(existing.id).update(updates).await()
                Result.success(existing.id)
            } else {
                // Atomic replace when switching activityType (e.g. CARDIO <-> MOBILITY) to preserve zero duplicates & rules compliance
                val newDocId = "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val preservedCreatedAt: Any = existing.createdAt?.takeIf {
                    it.toDate().time <= System.currentTimeMillis()
                } ?: FieldValue.serverTimestamp()
                val payload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("programId", existing.programId.take(128))
                    put("dayKey", existing.dayKey.take(10))
                    put("weekKey", existing.weekKey.take(16))
                    put("title", safeTitle)
                    put("focusSubtitle", safeSubtitle)
                    put("durationSeconds", safeDuration)
                    put("totalVolumeLbs", existing.totalVolumeLbs.coerceIn(0.0, 10_000_000.0))
                    put("prCount", existing.prCount.coerceIn(0, 100))
                    put("activityType", safeType)
                    put("exercises", existing.exercises.take(30).map { loggedExerciseToMap(it) })
                    put("notes", safeNotes)
                    put("createdAt", preservedCreatedAt)
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }

                val batch = db.batch()
                batch.delete(workoutsCol.document(existing.id))
                batch.set(workoutsCol.document(newDocId), payload)
                batch.commit().await()
                Result.success(newDocId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkoutSessionDate(
        workoutId: String,
        newDayKey: String,
        newWeekKey: String,
        newCreatedAtMillis: Long,
        newStreakDays: Int
    ): Result<Unit> {
        var path = "users/unknown/workouts/$workoutId"
        return try {
            val uid = requireUserId()
            require(workoutId.isNotBlank()) { "Workout ID required to reschedule date" }
            path = "users/$uid/workouts/$workoutId"
            val safeCreatedAtMillis = newCreatedAtMillis.coerceAtMost(System.currentTimeMillis() - 1000L)
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid).collection("workouts").document(workoutId),
                mapOf(
                    "dayKey" to newDayKey.take(10),
                    "weekKey" to newWeekKey.take(16),
                    "createdAt" to com.google.firebase.Timestamp(java.util.Date(safeCreatedAtMillis)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "currentStreakDays" to newStreakDays.coerceIn(0, 10_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCompletedWorkoutExercises(
        workoutId: String,
        exercises: List<LoggedExercise>,
        totalVolumeLbs: Double,
        prCount: Int,
        notes: String?,
        newTotalVolumeLbs: Double
    ): Result<Unit> {
        var path = "users/unknown/workouts/$workoutId"
        return try {
            val uid = requireUserId()
            require(workoutId.isNotBlank()) { "Workout ID required to update completed workout" }
            path = "users/$uid/workouts/$workoutId"
            val safeNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
            val workoutUpdates = mapOf<String, Any?>(
                "exercises" to exercises.take(30).map { loggedExerciseToMap(it) },
                "totalVolumeLbs" to totalVolumeLbs.coerceIn(0.0, 10_000_000.0),
                "prCount" to prCount.coerceIn(0, 100),
                "notes" to safeNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid).collection("workouts").document(workoutId),
                workoutUpdates
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "totalVolumeLbs" to newTotalVolumeLbs.coerceIn(0.0, 1_000_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkoutSession(
        workoutId: String,
        newTotalWorkouts: Int,
        newTotalVolumeLbs: Double,
        newStreakDays: Int
    ): Result<Unit> {
        var path = "users/unknown/workouts/$workoutId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/workouts/$workoutId"
            val batch = db.batch()
            batch.delete(
                db.collection("users").document(uid).collection("workouts").document(workoutId)
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "totalWorkouts" to newTotalWorkouts.coerceIn(0, 100_000),
                    "totalVolumeLbs" to newTotalVolumeLbs.coerceIn(0.0, 1_000_000_000.0),
                    "currentStreakDays" to newStreakDays.coerceIn(0, 10_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI INSIGHTS MUTATIONS ---

    suspend fun saveAiReview(review: AiProgressReview): Result<String> {
        var path = "users/unknown/insights"
        return try {
            val uid = requireUserId()
            val docId = "rev_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            path = "users/$uid/insights/$docId"
            val payload = mapOf(
                "userId" to uid,
                "headline" to review.headline.trim().ifBlank { "Training Progress Review" }.take(160),
                "summary" to review.summary.trim().ifBlank { "Review generated." }.take(2000),
                "readinessScore" to review.readinessScore.coerceIn(0, 100),
                "recommendations" to review.recommendations.take(12).map { recToMap(it) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("insights").document(docId).set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markRecommendationApplied(reviewId: String, updatedRecs: List<AiRecommendation>): Result<Unit> {
        var path = "users/unknown/insights/$reviewId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/insights/$reviewId"
            db.collection("users").document(uid).collection("insights").document(reviewId).update(
                mapOf(
                    "recommendations" to updatedRecs.take(12).map { recToMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiReview(reviewId: String): Result<Unit> {
        var path = "users/unknown/insights/$reviewId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/insights/$reviewId"
            db.collection("users").document(uid).collection("insights").document(reviewId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BODY WEIGHT LOG MUTATIONS ---

    suspend fun saveWeightEntry(
        dateKey: String,
        weightLbs: Double,
        notes: String = "",
        source: String = "MANUAL"
    ): Result<Unit> {
        var path = "users/unknown/weightLogs/$dateKey"
        return try {
            val uid = requireUserId()
            val cleanDateKey = dateKey.trim()
            require(cleanDateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Invalid date format." }
            val safeWeight = ((weightLbs.coerceIn(40.0, 1500.0)) * 100.0).toInt() / 100.0
            val cleanNotes = notes.trim().take(200)
            val cleanSource = if (source == "HEALTH_CONNECT") "HEALTH_CONNECT" else "MANUAL"
            path = "users/$uid/weightLogs/$cleanDateKey"
            val docRef = db.collection("users").document(uid).collection("weightLogs").document(cleanDateKey)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "weightLbs" to safeWeight,
                        "notes" to cleanNotes,
                        "source" to cleanSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to cleanDateKey,
                        "weightLbs" to safeWeight,
                        "notes" to cleanNotes,
                        "source" to cleanSource,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeightEntry(dateKey: String): Result<Unit> {
        var path = "users/unknown/weightLogs/$dateKey"
        return try {
            val uid = requireUserId()
            val cleanDateKey = dateKey.trim()
            path = "users/$uid/weightLogs/$cleanDateKey"
            db.collection("users").document(uid).collection("weightLogs").document(cleanDateKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FRIENDS & SOCIAL FEED ---

    suspend fun addFriendByCode(rawCode: String, currentFriendUids: List<String>): Result<PublicProfile> {
        val code = rawCode.trim().uppercase()
        val path = "friendCodes/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9_\\-]{4,20}$"))) { "Enter a valid friend code (e.g. SL-7K4M)." }
            val snap = db.collection("friendCodes").document(code).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No lifter found with code $code."))
            }
            val friendUid = snap.getString("userId")
                ?: return Result.failure(IllegalStateException("Invalid friend record."))
            if (friendUid == uid) {
                return Result.failure(IllegalArgumentException("That is your own friend code!"))
            }
            val updatedFriends = (currentFriendUids + friendUid).distinct().take(50)
            db.collection("users").document(uid).update(
                mapOf(
                    "friendUids" to updatedFriends,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val pubSnap = db.collection("publicProfiles").document(friendUid).get().await()
            val profile = pubSnap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: PublicProfile(id = friendUid, userId = friendUid, displayName = snap.getString("displayName") ?: "Friend", friendCode = code)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String, currentFriendUids: List<String>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updated = currentFriendUids.filterNot { it == friendUid }
            db.collection("users").document(uid).update(
                mapOf("friendUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfile>> {
        return try {
            requireUserId()
            val targetUids = uids.distinct().take(50)
            val profiles = coroutineScope {
                targetUids.map { targetUid ->
                    async {
                        val snap = db.collection("publicProfiles").document(targetUid).get().await()
                        snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }.awaitAll().filterNotNull()
            }
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "publicProfiles")
            Result.failure(e)
        }
    }

    suspend fun createSocialPost(
        authorName: String,
        postType: String,
        workoutTitle: String,
        caption: String,
        totalVolumeLbs: Double,
        durationMinutes: Int,
        prCount: Int,
        muscleTags: List<String>,
        visibility: SocialVisibility,
        friendUids: List<String>,
        routineProgram: WorkoutProgram? = null
    ): Result<String> {
        var path = "socialPosts"
        return try {
            val uid = requireUserId()
            val postId = "post_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            path = "socialPosts/$postId"
            val audience = (listOf(uid) + friendUids).distinct().take(51)
            val snapshotMap = routineProgram?.let {
                mapOf(
                    "name" to it.name.take(100),
                    "phaseLabel" to it.phaseLabel.take(100),
                    "goal" to it.goal,
                    "days" to it.days.take(7).map { d -> dayToMap(d) }
                )
            }
            val payload = buildMap<String, Any?> {
                put("authorId", uid)
                put("authorName", authorName.trim().ifBlank { "Athlete" }.take(80))
                put("postType", postType)
                put("workoutTitle", workoutTitle.trim().ifBlank { "Training Session" }.take(100))
                put("caption", caption.trim().take(600))
                put("totalVolumeLbs", totalVolumeLbs.coerceIn(0.0, 10_000_000.0))
                put("durationMinutes", durationMinutes.coerceIn(0, 1440))
                put("prCount", prCount.coerceIn(0, 100))
                put("muscleTags", muscleTags.distinct().take(10))
                put("visibility", visibility.name)
                put("audienceUids", audience)
                put("kudosUids", emptyList<String>())
                put("commentCount", 0)
                put("routineSnapshot", snapshotMap)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            db.collection("socialPosts").document(postId).set(payload).await()
            Result.success(postId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleKudos(post: SocialPost): Result<Unit> {
        val path = "socialPosts/${post.id}"
        return try {
            val uid = requireUserId()
            val hasKudos = uid in post.kudosUids
            if (!hasKudos && post.kudosUids.size >= 200) {
                return Result.failure(IllegalStateException("This post has reached the maximum kudos count."))
            }
            val kudosOp = if (hasKudos) {
                FieldValue.arrayRemove(uid)
            } else {
                FieldValue.arrayUnion(uid)
            }
            db.collection("socialPosts").document(post.id).update(
                mapOf(
                    "kudosUids" to kudosOp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(post: SocialPost, authorName: String, text: String): Result<Unit> {
        val path = "socialPosts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty." }
            val commentId = "c_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val commentPayload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Athlete" }.take(80),
                "postAuthorId" to post.authorId,
                "visibility" to post.visibility,
                "audienceUids" to post.audienceUids.ifEmpty { listOf(post.authorId) },
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(
                db.collection("socialPosts").document(post.id).collection("comments").document(commentId),
                commentPayload
            )
            batch.update(
                db.collection("socialPosts").document(post.id),
                mapOf(
                    "commentCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSocialPost(postId: String): Result<Unit> {
        val path = "socialPosts/$postId"
        return try {
            requireUserId()
            db.collection("socialPosts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SERIALIZATION MAPS (1:1 PARITY WITH FIRESTORE.RULES) ---

    private fun programToCreateMap(uid: String, program: WorkoutProgram): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to program.name.trim().ifBlank { "Custom Program" }.take(100),
        "phaseLabel" to program.phaseLabel.trim().take(100),
        "goal" to FitnessGoal.safeValueOf(program.goal).name,
        "days" to program.days.take(7).map { dayToMap(it) },
        "custom" to program.custom,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun dayToMap(day: DayTemplate): Map<String, Any> = mapOf(
        "dayKey" to day.dayKey,
        "title" to day.title,
        "focusSubtitle" to day.focusSubtitle,
        "restDay" to day.restDay,
        "targetMuscles" to day.targetMuscles.map {
            mapOf("muscle" to it.muscle, "percent" to it.percent, "imageKey" to it.imageKey)
        },
        "exercises" to day.exercises.map {
            mapOf(
                "exerciseId" to it.exerciseId,
                "name" to it.name,
                "primaryMuscle" to it.primaryMuscle,
                "targetSets" to it.targetSets,
                "minReps" to it.minReps,
                "maxReps" to it.maxReps,
                "unilateral" to it.unilateral,
                "restSeconds" to it.restSeconds,
                "thumbnailKey" to it.thumbnailKey,
                "notes" to it.notes
            )
        }
    )

    private fun exerciseToCreateMap(uid: String, ex: ExerciseDefinition): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to ex.name.trim().take(100),
        "primaryMuscle" to ex.primaryMuscle.take(40),
        "secondaryMuscles" to ex.secondaryMuscles.take(6),
        "equipment" to ex.equipment.take(40),
        "unilateral" to ex.unilateral,
        "defaultRestSeconds" to ex.defaultRestSeconds.coerceIn(15, 600),
        "thumbnailKey" to ex.thumbnailKey.take(40),
        "custom" to ex.custom,
        "notes" to ex.notes.take(500),
        "youtubeUrl" to ex.youtubeUrl.trim().take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun loggedExerciseToMap(ex: LoggedExercise): Map<String, Any> = mapOf(
        "exerciseId" to ex.exerciseId,
        "name" to ex.name,
        "primaryMuscle" to ex.primaryMuscle,
        "thumbnailKey" to ex.thumbnailKey,
        "restSeconds" to ex.restSeconds,
        "notes" to ex.notes.take(300),
        "hitPr" to ex.hitPr,
        "warmupSets" to ex.warmupSets.take(15).map { s ->
            mapOf(
                "setNumber" to s.setNumber,
                "weightLbs" to s.weightLbs,
                "reps" to s.reps,
                "effortLevel" to EffortLevel.safeValueOf(s.effortLevel).name,
                "completed" to s.completed,
                "hitPr" to false
            )
        },
        "sets" to ex.sets.map { s ->
            mapOf(
                "setNumber" to s.setNumber,
                "weightLbs" to s.weightLbs,
                "reps" to s.reps,
                "effortLevel" to EffortLevel.safeValueOf(s.effortLevel).name,
                "completed" to s.completed,
                "hitPr" to s.hitPr
            )
        }
    )

    private fun recToMap(rec: AiRecommendation): Map<String, Any> = mapOf(
        "exerciseName" to rec.exerciseName,
        "actionType" to rec.actionType,
        "suggestedChange" to rec.suggestedChange,
        "rationale" to rec.rationale,
        "applied" to rec.applied
    )
}
