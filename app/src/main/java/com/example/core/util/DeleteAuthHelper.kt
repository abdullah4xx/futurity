package com.example.core.util

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Authenticates destructive vault actions (permanent capsule deletion) using the
 * device's real fingerprint/face biometric or screen-lock credential (PIN/pattern/password).
 */
object DeleteAuthHelper {

    fun Context.findFragmentActivity(): FragmentActivity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is FragmentActivity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    /**
     * Launches biometric/device-credential verification.
     *
     * - [onSuccess]: User verified identity.
     * - [onCancelled]: User dismissed or failed verification.
     * - [onRequestLegacyCredentialIntent]: On older Android versions (< API 28) with a screen
     *   lock enabled, caller should launch this intent via `StartActivityForResult`.
     * - [onUnavailable]: No biometric or screen-lock password is configured on this device.
     */
    fun authenticateForDelete(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onCancelled: () -> Unit,
        onRequestLegacyCredentialIntent: (Intent) -> Unit,
        onUnavailable: () -> Unit
    ) {
        val activity = context.findFragmentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            return
        }

        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = keyguardManager?.isDeviceSecure == true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

            val canAuth = BiometricManager.from(context).canAuthenticate(authenticators)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                onUnavailable()
                return
            }

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
                .build()

            showBiometricPrompt(
                activity = activity,
                promptInfo = promptInfo,
                onSuccess = onSuccess,
                onCancelled = onCancelled,
                onUnavailable = onUnavailable
            )
            return
        }

        if (!isDeviceSecure) {
            onUnavailable()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setDeviceCredentialAllowed(true)
                .build()

            showBiometricPrompt(
                activity = activity,
                promptInfo = promptInfo,
                onSuccess = onSuccess,
                onCancelled = onCancelled,
                onUnavailable = onUnavailable
            )
        } else {
            @Suppress("DEPRECATION")
            val intent = keyguardManager?.createConfirmDeviceCredentialIntent(title, subtitle)
            if (intent != null) {
                onRequestLegacyCredentialIntent(intent)
            } else {
                onUnavailable()
            }
        }
    }

    private fun showBiometricPrompt(
        activity: FragmentActivity,
        promptInfo: BiometricPrompt.PromptInfo,
        onSuccess: () -> Unit,
        onCancelled: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                when (errorCode) {
                    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.ERROR_HW_UNAVAILABLE -> onUnavailable()
                    else -> onCancelled()
                }
            }
        }

        runCatching {
            BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
        }.onFailure {
            onUnavailable()
        }
    }
}
