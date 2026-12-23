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

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Authenticates destructive vault actions (permanent capsule deletion, vault lock changes).
 *
 * The prompt is bound to a hardware-backed Android Keystore key that requires user
 * authentication for every use. The action only runs once the authenticated cipher has
 * actually performed a cryptographic operation with that key, so an attacker with a
 * hooking tool cannot skip the check by calling the success callback directly.
 *
 * When no biometric is enrolled, the device credential is confirmed through the system's
 * own confirm-credential screen instead of a prompt whose result would not be
 * cryptographically bound.
 */
object DeleteAuthHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "futurity_delete_auth_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    /** Fixed, non-secret challenge. The operation is the proof, not the value. */
    private val AUTH_CHALLENGE = "futurity.delete.auth".toByteArray(Charsets.UTF_8)

    fun Context.findFragmentActivity(): FragmentActivity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is FragmentActivity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    /**

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Authenticates destructive vault actions (permanent capsule deletion, vault lock changes).
 *
 * The prompt is bound to a hardware-backed Android Keystore key that requires user
 * authentication for every use. The action only runs once the authenticated cipher has
 * actually performed a cryptographic operation with that key, so an attacker with a
 * hooking tool cannot skip the check by calling the success callback directly.
 *
 * When no biometric is enrolled, the device credential is confirmed through the system's
 * own confirm-credential screen instead of a prompt whose result would not be
 * cryptographically bound.
 */
object DeleteAuthHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "futurity_delete_auth_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    /** Fixed, non-secret challenge. The operation is the proof, not the value. */
    private val AUTH_CHALLENGE = "futurity.delete.auth".toByteArray(Charsets.UTF_8)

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
     * - [onSuccess]: the user verified identity and the Keystore key completed a
     *   cryptographic operation, so the verification cannot have been simulated.
     * - [onCancelled]: the user dismissed or failed verification.
     * - [onRequestLegacyCredentialIntent]: no biometric is enrolled but the device has a
     *   screen lock. Caller should launch this intent via `StartActivityForResult` and treat
     *   `RESULT_OK` as verified.
     * - [onUnavailable]: neither a biometric nor a screen-lock credential is configured.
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

        val cipher = prepareCipher()
        val biometricAvailable = BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

        if (cipher != null && biometricAvailable) {
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(context.getString(android.R.string.cancel))
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    }
                }
                .build()

            showBiometricPrompt(
                activity = activity,
                promptInfo = promptInfo,
                cipher = cipher,
                onSuccess = onSuccess,
                onCancelled = onCancelled,
                onUnavailable = onUnavailable
            )
            return
        }

        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isDeviceSecure != true) {
            onUnavailable()
            return
        }

        @Suppress("DEPRECATION")
        val intent = keyguardManager.createConfirmDeviceCredentialIntent(title, subtitle)
        if (intent != null) {
            onRequestLegacyCredentialIntent(intent)
        } else {
            onUnavailable()
        }
    }

    private fun showBiometricPrompt(
        activity: FragmentActivity,
        promptInfo: BiometricPrompt.PromptInfo,
        cipher: Cipher,
        onSuccess: () -> Unit,
        onCancelled: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                val unlocked = result.cryptoObject?.cipher
                val proven = unlocked != null &&
                    runCatching { unlocked.doFinal(AUTH_CHALLENGE) }.isSuccess
                if (proven) onSuccess() else onCancelled()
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
            BiometricPrompt(activity, executor, callback)
                .authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        }.onFailure {
            onUnavailable()
        }
    }

    /** Cipher bound to a Keystore key that unlocks for one authenticated operation. */
    private fun prepareCipher(): Cipher? = runCatching { newCipher() }
        .recoverCatching { failure ->
            val invalidated = failure is KeyPermanentlyInvalidatedException ||
                failure.cause is KeyPermanentlyInvalidatedException
            if (invalidated) {
                deleteKey()
                newCipher()
            } else {
                throw failure
            }
        }
        .getOrNull()

    private fun newCipher(): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return cipher
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_BIOMETRIC_WEAK
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            .apply { init(builder.build()) }
            .generateKey()
    }

    private fun deleteKey() {
        runCatching {
            KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
    }
}
