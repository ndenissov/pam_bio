package ovh.dep.pam.ui

import androidx.biometric.BiometricPrompt

enum class AuthErrorAction {
    SEND_DENIED,
    FINISH_WITHOUT_RESPONSE,
    KEEP_OPEN
}

object BiometricAuthPolicy {
    fun targetActivityClass(hideOverlay: Boolean): Class<out BiometricAuthActivity> {
        return if (hideOverlay) {
            TransparentBiometricAuthActivity::class.java
        } else {
            BiometricAuthActivity::class.java
        }
    }

    fun resolveAuthErrorAction(errorCode: Int, hideOverlay: Boolean): AuthErrorAction {
        return when {
            errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                errorCode == BiometricPrompt.ERROR_USER_CANCELED -> AuthErrorAction.SEND_DENIED
            hideOverlay -> AuthErrorAction.FINISH_WITHOUT_RESPONSE
            else -> AuthErrorAction.KEEP_OPEN
        }
    }

    fun shouldShowErrorToast(errorCode: Int, hideOverlay: Boolean): Boolean {
        return hideOverlay &&
            errorCode != BiometricPrompt.ERROR_CANCELED &&
            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
    }
}
