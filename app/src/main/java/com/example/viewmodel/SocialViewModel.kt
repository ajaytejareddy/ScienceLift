package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DayTemplate
import com.example.data.ExercisePrescription
import com.example.data.FitnessGoal
import com.example.data.PublicProfile
import com.example.data.ScienceLiftRepository
import com.example.data.SocialComment
import com.example.data.SocialPost
import com.example.data.SocialVisibility
import com.example.data.TargetMuscleShare
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    application: Application,
    val isDemoMode: Boolean = false
) : AndroidViewModel(application) {

    private val repo: ScienceLiftRepository? = if (isDemoMode) null else ScienceLiftRepository(application)

    private val _socialMessage = MutableStateFlow<String?>(null)
    val socialMessage: StateFlow<String?> = _socialMessage.asStateFlow()

    private val _friendProfiles = MutableStateFlow<List<PublicProfile>>(emptyList())
    val friendProfiles: StateFlow<List<PublicProfile>> = _friendProfiles.asStateFlow()

    private val _selectedPostForComments = MutableStateFlow<SocialPost?>(null)
    val selectedPostForComments: StateFlow<SocialPost?> = _selectedPostForComments.asStateFlow()

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: fallbackError))
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
                UiState.Loading
            )

    val friendsFeedState: StateFlow<UiState<List<SocialPost>>> =
        if (isDemoMode) MutableStateFlow<UiState<List<SocialPost>>>(UiState.Success(emptyList())).asStateFlow()
        else repo!!.observeFriendsFeed().toUiState("Failed to load friends feed")

    val communityFeedState: StateFlow<UiState<List<SocialPost>>> =
        if (isDemoMode) MutableStateFlow<UiState<List<SocialPost>>>(UiState.Success(emptyList())).asStateFlow()
        else repo!!.observeCommunityFeed().toUiState("Failed to load community feed")

    val activeCommentsState: StateFlow<UiState<List<SocialComment>>> =
        if (isDemoMode) MutableStateFlow<UiState<List<SocialComment>>>(UiState.Success(emptyList())).asStateFlow()
        else _selectedPostForComments.flatMapLatest { post ->
            if (post == null) flowOf(emptyList())
            else repo!!.observeComments(post)
        }.toUiState("Failed to load comments")

    fun clearMessage() {
        _socialMessage.value = null
    }

    fun selectPostForComments(post: SocialPost?) {
        _selectedPostForComments.value = post
    }

    fun loadFriendProfiles(friendUids: List<String>) {
        if (isDemoMode || friendUids.isEmpty()) {
            _friendProfiles.value = emptyList()
            return
        }
        viewModelScope.launch {
            val res = repo!!.fetchPublicProfiles(friendUids)
            if (res.isSuccess) {
                _friendProfiles.value = res.getOrThrow()
            }
        }
    }

    fun addFriendByCode(code: String, currentFriendUids: List<String>) {
        if (isDemoMode) {
            _socialMessage.value = "Sign in with Google to connect with friends."
            return
        }
        viewModelScope.launch {
            val res = repo!!.addFriendByCode(code, currentFriendUids)
            if (res.isSuccess) {
                val friend = res.getOrThrow()
                _socialMessage.value = "Connected with ${friend.displayName}!"
                loadFriendProfiles(currentFriendUids + friend.userId)
            } else {
                _socialMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Friend code not found"
            }
        }
    }

    fun removeFriend(friendUid: String, currentFriendUids: List<String>) {
        if (isDemoMode) return
        viewModelScope.launch {
            val res = repo!!.removeFriend(friendUid, currentFriendUids)
            if (res.isSuccess) {
                _socialMessage.value = "Friend removed"
                loadFriendProfiles(currentFriendUids.filterNot { it == friendUid })
            }
        }
    }

    fun shareWorkoutToFeed(
        profile: UserProfile,
        session: WorkoutSession,
        caption: String,
        visibility: SocialVisibility
    ) {
        if (isDemoMode) {
            _socialMessage.value = "Sign in with Google to share workouts to the live friends feed."
            return
        }
        viewModelScope.launch {
            val postType = if (session.prCount > 0) "PR_MILESTONE" else "WORKOUT_SUMMARY"
            val muscles = session.exercises.mapNotNull { it.primaryMuscle.takeIf { m -> m.isNotBlank() } }.distinct()
            val res = repo!!.createSocialPost(
                authorName = profile.displayName,
                postType = postType,
                workoutTitle = session.title,
                caption = caption.ifBlank { "Completed ${session.title} — ${session.prCount} PRs logged!" },
                totalVolumeLbs = session.totalVolumeLbs,
                durationMinutes = if (session.durationSeconds > 0) (session.durationSeconds / 60).coerceAtLeast(1) else 0,
                prCount = session.prCount,
                muscleTags = muscles,
                visibility = visibility,
                friendUids = profile.friendUids
            )
            _socialMessage.value = if (res.isSuccess) "Shared workout with ${visibility.label}!" else
                (res.exceptionOrNull()?.localizedMessage ?: "Failed to share workout")
        }
    }

    fun shareProgramToFeed(
        profile: UserProfile,
        program: WorkoutProgram,
        caption: String,
        visibility: SocialVisibility
    ) {
        if (isDemoMode) {
            _socialMessage.value = "Sign in with Google to share routines with friends."
            return
        }
        viewModelScope.launch {
            val muscles = program.days.flatMap { d -> d.targetMuscles.map { it.muscle } }.distinct()
            val res = repo!!.createSocialPost(
                authorName = profile.displayName,
                postType = "ROUTINE_SHARE",
                workoutTitle = program.name,
                caption = caption.ifBlank { "Sharing my ${program.name} routine (${program.phaseLabel}). Clone and train with me!" },
                totalVolumeLbs = 0.0,
                durationMinutes = 0,
                prCount = 0,
                muscleTags = muscles,
                visibility = visibility,
                friendUids = profile.friendUids,
                routineProgram = program
            )
            _socialMessage.value = if (res.isSuccess) "Shared routine to ${visibility.label} feed!" else
                (res.exceptionOrNull()?.localizedMessage ?: "Failed to share routine")
        }
    }

    fun toggleKudos(post: SocialPost) {
        if (isDemoMode) return
        viewModelScope.launch {
            val res = repo!!.toggleKudos(post)
            if (res.isFailure) {
                _socialMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Could not update kudos"
            }
        }
    }

    fun postComment(post: SocialPost, authorName: String, text: String) {
        if (isDemoMode) return
        viewModelScope.launch {
            val res = repo!!.addComment(post, authorName, text)
            if (res.isFailure) {
                _socialMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to add comment"
            }
        }
    }

    fun deletePost(postId: String) {
        if (isDemoMode) return
        viewModelScope.launch {
            val res = repo!!.deleteSocialPost(postId)
            _socialMessage.value = if (res.isSuccess) "Post deleted" else "Could not delete post"
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun cloneRoutineFromPost(post: SocialPost, currentUid: String) {
        if (isDemoMode) return
        val snap = post.routineSnapshot ?: return
        val name = (snap["name"] as? String ?: "${post.workoutTitle} (Cloned)").take(100)
        val phaseLabel = (snap["phaseLabel"] as? String ?: "Cloned from ${post.authorName}").take(100)
        val goal = FitnessGoal.safeValueOf(snap["goal"] as? String).name
        val rawDays = snap["days"] as? List<Map<String, Any>> ?: emptyList()

        val days = rawDays.map { d ->
            val rawMuscles = d["targetMuscles"] as? List<Map<String, Any>> ?: emptyList()
            val rawEx = d["exercises"] as? List<Map<String, Any>> ?: emptyList()
            DayTemplate(
                dayKey = d["dayKey"] as? String ?: "MON",
                title = d["title"] as? String ?: "Workout",
                focusSubtitle = d["focusSubtitle"] as? String ?: "",
                restDay = d["restDay"] as? Boolean ?: false,
                targetMuscles = rawMuscles.map { m ->
                    TargetMuscleShare(
                        muscle = m["muscle"] as? String ?: "",
                        percent = (m["percent"] as? Number)?.toInt() ?: 0,
                        imageKey = m["imageKey"] as? String ?: "upper"
                    )
                },
                exercises = rawEx.map { e ->
                    ExercisePrescription(
                        exerciseId = e["exerciseId"] as? String ?: "",
                        name = e["name"] as? String ?: "Exercise",
                        primaryMuscle = e["primaryMuscle"] as? String ?: "Chest",
                        targetSets = (e["targetSets"] as? Number)?.toInt() ?: 3,
                        minReps = (e["minReps"] as? Number)?.toInt() ?: 8,
                        maxReps = (e["maxReps"] as? Number)?.toInt() ?: 12,
                        unilateral = e["unilateral"] as? Boolean ?: false,
                        restSeconds = (e["restSeconds"] as? Number)?.toInt() ?: 120,
                        thumbnailKey = e["thumbnailKey"] as? String ?: "upper",
                        notes = e["notes"] as? String ?: ""
                    )
                }
            )
        }
        if (days.isEmpty()) return

        viewModelScope.launch {
            val program = WorkoutProgram(
                userId = currentUid,
                name = "$name (${post.authorName})",
                phaseLabel = phaseLabel,
                goal = goal,
                days = days,
                custom = true
            )
            val res = repo!!.saveProgram(program, isNew = true)
            _socialMessage.value = if (res.isSuccess) "Cloned routine to your programs!" else "Failed to clone routine"
        }
    }

    companion object {
        fun factory(application: Application, isDemoMode: Boolean): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SocialViewModel(application, isDemoMode) as T
                }
            }
    }
}
