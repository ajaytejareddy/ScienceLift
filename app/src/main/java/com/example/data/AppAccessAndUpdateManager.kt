package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import com.example.BuildConfig
import com.example.R
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

enum class InstallSource {
    PLAY_STORE,
    GITHUB_APK
}

@Keep
@IgnoreExtraProperties
data class ClientAppConfig(
    val minVersionCode: Int = 0,
    val latestVersionCode: Int = 0,
    val latestVersionName: String = "",
    val releaseNotes: String = "",
    val githubReleaseUrl: String = "",
    val playStoreUrl: String = ""
)

data class AllowedEmailRecord(
    val email: String,
    val enabled: Boolean = true,
    val role: String = "member",
    val note: String = ""
) {
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)
}

sealed interface UpdateStatus {
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class OptionalUpdate(
        val config: ClientAppConfig,
        val installSource: InstallSource
    ) : UpdateStatus

    data class ForceUpdate(
        val config: ClientAppConfig,
        val installSource: InstallSource
    ) : UpdateStatus
}

sealed interface AccessGateState {
    data object Checking : AccessGateState
    data class Allowed(val isAdmin: Boolean = false) : AccessGateState
    data class Denied(val email: String) : AccessGateState
    data class Error(val email: String, val message: String) : AccessGateState
}

object AppAccessAndUpdatePolicy {
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    const val DEFAULT_GITHUB_RELEASES_URL = "https://github.com/ajaytejareddy/ScienceLift/releases/latest"

    fun normalizeEmail(email: String?): String = email?.trim()?.lowercase().orEmpty()

    /**
     * Normalizes user-entered web URLs (auto-prepending https:// when a scheme is omitted)
     * while strictly rejecting non-HTTP(S) schemes such as javascript:, file:, or content:.
     */
    fun normalizeHttpUrl(rawUrl: String?): String {
        val cleaned = rawUrl?.trim()?.replace("\\s+".toRegex(), "").orEmpty()
        if (cleaned.isBlank()) return ""
        val lower = cleaned.lowercase()
        return when {
            lower.startsWith("https://") || lower.startsWith("http://") -> cleaned
            lower.contains("://") || lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:") -> ""
            cleaned.contains('.') -> "https://$cleaned"
            else -> ""
        }
    }

    fun isValidEmailAddress(email: String): Boolean {
        val clean = normalizeEmail(email)
        val atIdx = clean.indexOf('@')
        val dotIdx = clean.lastIndexOf('.')
        return clean.length in 5..120 &&
            !clean.contains(' ') &&
            !clean.contains('/') &&
            atIdx > 0 &&
            dotIdx > atIdx + 1 &&
            dotIdx < clean.length - 1
    }

    fun detectInstallSource(installerPackageName: String?): InstallSource =
        if (installerPackageName == PLAY_STORE_PACKAGE) {
            InstallSource.PLAY_STORE
        } else {
            InstallSource.GITHUB_APK
        }

    fun evaluateUpdateStatus(
        currentVersionCode: Int,
        config: ClientAppConfig?,
        installSource: InstallSource
    ): UpdateStatus {
        if (config == null) return UpdateStatus.UpToDate
        if (config.minVersionCode > 0 && currentVersionCode < config.minVersionCode) {
            return UpdateStatus.ForceUpdate(config = config, installSource = installSource)
        }
        val effectiveLatest = maxOf(config.latestVersionCode, config.minVersionCode)
        if (effectiveLatest > 0 && currentVersionCode < effectiveLatest) {
            return UpdateStatus.OptionalUpdate(config = config, installSource = installSource)
        }
        return UpdateStatus.UpToDate
    }

    /**
     * Resolves ordered URI candidates for updating ScienceLift based on install source.
     * Google Play installs NEVER receive external GitHub APK links to comply with Play policy.
     */
    fun resolveUpdateLaunchTargets(
        config: ClientAppConfig,
        installSource: InstallSource,
        packageName: String
    ): List<String> {
        return when (installSource) {
            InstallSource.PLAY_STORE -> {
                val customPlay = config.playStoreUrl.trim()
                val marketUri = "market://details?id=$packageName"
                val webPlayUri = if (customPlay.startsWith("https://play.google.com/")) {
                    customPlay
                } else {
                    "https://play.google.com/store/apps/details?id=$packageName"
                }
                listOf(marketUri, webPlayUri)
            }
            InstallSource.GITHUB_APK -> {
                val githubUrl = normalizeHttpUrl(config.githubReleaseUrl)
                    .ifBlank { DEFAULT_GITHUB_RELEASES_URL }
                listOf(githubUrl)
            }
        }
    }
}

class AppAccessAndUpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    fun detectCurrentInstallSource(): InstallSource {
        val installerPackage = runCatching {
            val pm = appContext.packageManager
            val pkg = appContext.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
        }.getOrNull()
        return AppAccessAndUpdatePolicy.detectInstallSource(installerPackage)
    }

    suspend fun checkClientUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): UpdateStatus {
        val installSource = detectCurrentInstallSource()
        return try {
            val config = fetchClientAppConfigOrNull() ?: return UpdateStatus.UpToDate
            AppAccessAndUpdatePolicy.evaluateUpdateStatus(
                currentVersionCode = currentVersionCode,
                config = config,
                installSource = installSource
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appConfig/client")
            UpdateStatus.UpToDate
        }
    }

    private suspend fun fetchClientAppConfigOrNull(): ClientAppConfig? {
        val docRef = db.collection("appConfig").document("client")
        val snapshot = withTimeoutOrNull(6_000L) {
            runCatching { docRef.get(Source.SERVER).await() }.getOrNull()
                ?: runCatching { docRef.get(Source.DEFAULT).await() }.getOrNull()
        }
        if (snapshot == null || !snapshot.exists()) return null
        val data = snapshot.data ?: return null
        return ClientAppConfig(
            minVersionCode = (data["minVersionCode"] as? Number)?.toInt() ?: 0,
            latestVersionCode = (data["latestVersionCode"] as? Number)?.toInt() ?: 0,
            latestVersionName = (data["latestVersionName"] as? String).orEmpty().trim(),
            releaseNotes = (data["releaseNotes"] as? String).orEmpty().trim(),
            githubReleaseUrl = (data["githubReleaseUrl"] as? String).orEmpty().trim(),
            playStoreUrl = (data["playStoreUrl"] as? String).orEmpty().trim()
        )
    }

    suspend fun checkUserAllowlist(
        user: FirebaseUser,
        forceServer: Boolean = false
    ): AccessGateState {
        val normalizedEmail = AppAccessAndUpdatePolicy.normalizeEmail(user.email)
        if (normalizedEmail.isBlank() || !user.isEmailVerified) {
            return AccessGateState.Denied(email = normalizedEmail)
        }

        val path = "allowedEmails/$normalizedEmail"
        return try {
            val docRef = db.collection("allowedEmails").document(normalizedEmail)
            val snapshot = withTimeoutOrNull(8_000L) {
                if (forceServer) {
                    docRef.get(Source.SERVER).await()
                } else {
                    docRef.get(Source.DEFAULT).await()
                }
            } ?: return AccessGateState.Error(
                email = normalizedEmail,
                message = "Could not verify beta access right now. Check your connection and try again."
            )

            if (!snapshot.exists()) {
                AccessGateState.Denied(email = normalizedEmail)
            } else {
                val enabled = snapshot.getBoolean("enabled") ?: true
                val isAdmin = snapshot.getString("role")?.equals("admin", ignoreCase = true) == true
                if (enabled) {
                    AccessGateState.Allowed(isAdmin = isAdmin)
                } else {
                    AccessGateState.Denied(email = normalizedEmail)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            AccessGateState.Denied(email = normalizedEmail)
        }
    }

    // --- OWNER ADMIN OPERATIONS (Protected server-side by role == 'admin' in firestore.rules) ---

    suspend fun loadAdminAllowedEmails(): Result<List<AllowedEmailRecord>> = try {
        val snap = db.collection("allowedEmails").get(Source.SERVER).await()
        val list = snap.documents.map { doc ->
            AllowedEmailRecord(
                email = AppAccessAndUpdatePolicy.normalizeEmail(doc.id),
                enabled = doc.getBoolean("enabled") ?: true,
                role = doc.getString("role")?.lowercase()?.takeIf { it == "admin" } ?: "member",
                note = doc.getString("note").orEmpty()
            )
        }.sortedWith(compareByDescending<AllowedEmailRecord> { it.isAdmin }.thenBy { it.email })
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "allowedEmails")
        Result.failure(e)
    }

    suspend fun upsertAllowedEmail(
        email: String,
        enabled: Boolean,
        role: String = "member",
        note: String = ""
    ): Result<Unit> {
        val cleanEmail = AppAccessAndUpdatePolicy.normalizeEmail(email)
        if (!AppAccessAndUpdatePolicy.isValidEmailAddress(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid Google email address."))
        }
        val safeRole = if (role.equals("admin", ignoreCase = true)) "admin" else "member"
        val path = "allowedEmails/$cleanEmail"
        return try {
            val payload = mapOf(
                "enabled" to enabled,
                "role" to safeRole,
                "note" to note.trim().take(120)
            )
            db.collection("allowedEmails").document(cleanEmail).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeAllowedEmail(email: String): Result<Unit> {
        val cleanEmail = AppAccessAndUpdatePolicy.normalizeEmail(email)
        if (cleanEmail.isBlank()) return Result.failure(IllegalArgumentException("Email is empty."))
        val path = "allowedEmails/$cleanEmail"
        return try {
            db.collection("allowedEmails").document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadAdminClientConfig(): Result<ClientAppConfig> = try {
        val existing = fetchClientAppConfigOrNull()
        val resolved = existing?.let { cfg ->
            if (cfg.githubReleaseUrl.isBlank()) {
                cfg.copy(githubReleaseUrl = AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL)
            } else {
                cfg
            }
        } ?: ClientAppConfig(
            minVersionCode = BuildConfig.VERSION_CODE,
            latestVersionCode = BuildConfig.VERSION_CODE,
            latestVersionName = BuildConfig.VERSION_NAME,
            githubReleaseUrl = AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL
        )
        Result.success(resolved)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "appConfig/client")
        Result.failure(e)
    }

    suspend fun saveAdminClientConfig(config: ClientAppConfig): Result<Unit> {
        val path = "appConfig/client"
        return try {
            val normalizedGithubUrl = AppAccessAndUpdatePolicy.normalizeHttpUrl(config.githubReleaseUrl)
                .ifBlank { AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL }
            val payload = mapOf(
                "minVersionCode" to config.minVersionCode.coerceIn(0, 1_000_000),
                "latestVersionCode" to config.latestVersionCode.coerceIn(0, 1_000_000),
                "latestVersionName" to config.latestVersionName.trim().take(40),
                "releaseNotes" to config.releaseNotes.trim().take(500),
                "githubReleaseUrl" to normalizedGithubUrl.take(400),
                "playStoreUrl" to AppAccessAndUpdatePolicy.normalizeHttpUrl(config.playStoreUrl).take(400)
            )
            db.collection("appConfig").document("client").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "AppAccessUpdateMgr"

        fun openUpdateDestination(
            context: Context,
            config: ClientAppConfig,
            installSource: InstallSource
        ): Boolean {
            val targets = AppAccessAndUpdatePolicy.resolveUpdateLaunchTargets(
                config = config,
                installSource = installSource,
                packageName = context.packageName
            )
            for (url in targets) {
                val uri = Uri.parse(url)
                val launchedBrowsable = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            addCategory(Intent.CATEGORY_BROWSABLE)
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.isSuccess
                if (launchedBrowsable) return true

                val launchedFallback = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.isSuccess
                if (launchedFallback) return true
            }
            Log.w(TAG, "No launchable update target for $installSource (targets=$targets)")
            return false
        }
    }
}
