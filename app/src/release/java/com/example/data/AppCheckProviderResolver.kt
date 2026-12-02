package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.R
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

/**
 * Release App Check provider resolver (zero debug provider classes compiled into release APKs).
 * Uses Play Integrity on Google Play installs when `use_play_integrity_app_check` is enabled,
 * and uses the provisioned reCAPTCHA Enterprise provider otherwise.
 *
 * Uses direct `R.bool` / `R.string` references so R8 resource shrinking always preserves both
 * configuration resources cleanly in release builds.
 */
internal fun installVariantAppCheckProvider(context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    val usePlayIntegrity = runCatching {
        context.resources.getBoolean(R.bool.use_play_integrity_app_check)
    }.getOrDefault(false)

    val installerPackage = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    if (usePlayIntegrity && installerPackage == AppAccessAndUpdatePolicy.PLAY_STORE_PACKAGE) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        return
    }

    val siteKey = runCatching {
        context.getString(R.string.recaptcha_site_key)
    }.getOrNull().orEmpty().trim()

    if (siteKey.isNotBlank()) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
    } else {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
    }
}
