package com.sobrou.app.ui

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.*
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.*
import androidx.fragment.app.FragmentActivity
import com.sobrou.app.R

data class Privacy(
    val lockedOnReturn: Boolean = false,
    val hidden: Boolean = false,
    val changeLock: (Boolean) -> Unit = {},
    val changeHidden: (Boolean) -> Unit = {},
)

val LocalPrivacy = compositionLocalOf { Privacy() }

internal class UnlockPrompt(
    private val activity: FragmentActivity,
    private val failed: (String) -> Unit,
) {
    private var pending: (() -> Unit)? = null
    private val authenticators =
        DEVICE_CREDENTIAL or
            (if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG else BIOMETRIC_WEAK)

    private val prompt =
        BiometricPrompt(
            activity,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val action = pending
                    pending = null
                    action?.invoke()
                }

                override fun onAuthenticationError(
                    code: Int,
                    message: CharSequence,
                ) {
                    pending = null
                    if ((code != BiometricPrompt.ERROR_USER_CANCELED) && (code != BiometricPrompt.ERROR_CANCELED)) {
                        failed(message.toString())
                    }
                }
            },
        )

    val inProgress get() = pending != null

    fun confirm(action: () -> Unit) {
        if (pending != null) return
        val keyguard = activity.getSystemService(android.app.KeyguardManager::class.java)
        if (!keyguard.isDeviceSecure) {
            failed(activity.getString(R.string.unlock_unavailable))
            return
        }
        pending = action
        prompt.authenticate(
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(activity.getString(R.string.confirm_identity))
                .setAllowedAuthenticators(authenticators)
                .build(),
        )
    }
}

internal class UnlockGate {
    private var requested = false

    fun shouldRequest(resumed: Boolean, enabled: Boolean?, unlocked: Boolean, failed: Boolean): Boolean {
        if (!resumed || (enabled != true)) return false
        if (unlocked || failed || requested) return false
        requested = true
        return true
    }

    fun stopped(inProgress: Boolean) {
        if (!inProgress) requested = false
    }
}
