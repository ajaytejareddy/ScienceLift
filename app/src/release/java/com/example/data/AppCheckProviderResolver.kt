package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val USE_PLAY_INTEGRITY_RES = "use_play_integrity_app_check"

/**
 * Release App Check provider resolver (zero debug provider classes compiled into release APKs).
 * Uses Play Integrity on Google Play installs when `use_play_integrity_app_check` is enabled,
 * and falls back cleanly to the provisioned reCAPTCHA Enterprise provider.
 */
internal fun installVariantAppCheckProvider(context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    val usePlayIntegrity = runCatching {
        val boolId = context.resources.getIdentifier(USE_PLAY_INTEGRITY_RES, "bool", context.packageName)
        boolId != 0 && context.resources.getBoolean(boolId)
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

    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            return
        } else {
            Log.e(TAG, "recaptcha_site_key resource string is blank.")
        }
    } else {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
    }
}
