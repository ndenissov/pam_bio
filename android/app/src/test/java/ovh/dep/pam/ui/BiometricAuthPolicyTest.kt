package ovh.dep.pam.ui

import androidx.biometric.BiometricPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricAuthPolicyTest {

    @Test
    fun targetActivityClass_selectsExpectedActivity() {
        assertEquals(
            BiometricAuthActivity::class.java,
            BiometricAuthPolicy.targetActivityClass(hideOverlay = false)
        )
        assertEquals(
            TransparentBiometricAuthActivity::class.java,
            BiometricAuthPolicy.targetActivityClass(hideOverlay = true)
        )
    }

    @Test
    fun resolveAuthErrorAction_userCancelAndNegativeButtonAlwaysSendDenied() {
        assertEquals(
            AuthErrorAction.SEND_DENIED,
            BiometricAuthPolicy.resolveAuthErrorAction(BiometricPrompt.ERROR_USER_CANCELED, hideOverlay = false)
        )
        assertEquals(
            AuthErrorAction.SEND_DENIED,
            BiometricAuthPolicy.resolveAuthErrorAction(BiometricPrompt.ERROR_USER_CANCELED, hideOverlay = true)
        )
        assertEquals(
            AuthErrorAction.SEND_DENIED,
            BiometricAuthPolicy.resolveAuthErrorAction(BiometricPrompt.ERROR_NEGATIVE_BUTTON, hideOverlay = false)
        )
        assertEquals(
            AuthErrorAction.SEND_DENIED,
            BiometricAuthPolicy.resolveAuthErrorAction(BiometricPrompt.ERROR_NEGATIVE_BUTTON, hideOverlay = true)
        )
    }

    @Test
    fun resolveAuthErrorAction_otherErrorsKeepOpenWhenVisibleAndFinishWhenHidden() {
        val nonUserErrors = listOf(
            BiometricPrompt.ERROR_CANCELED,
            BiometricPrompt.ERROR_TIMEOUT,
            BiometricPrompt.ERROR_LOCKOUT,
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT
        )

        for (code in nonUserErrors) {
            assertEquals(
                "Expected KEEP_OPEN for error $code when overlay visible",
                AuthErrorAction.KEEP_OPEN,
                BiometricAuthPolicy.resolveAuthErrorAction(code, hideOverlay = false)
            )
            assertEquals(
                "Expected FINISH_WITHOUT_RESPONSE for error $code when overlay hidden",
                AuthErrorAction.FINISH_WITHOUT_RESPONSE,
                BiometricAuthPolicy.resolveAuthErrorAction(code, hideOverlay = true)
            )
        }
    }

    @Test
    fun shouldShowErrorToast_onlyForUnexpectedErrorsWhenHidden() {
        assertFalse(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_TIMEOUT, hideOverlay = false))
        assertFalse(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_LOCKOUT, hideOverlay = false))
        assertFalse(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_CANCELED, hideOverlay = true))
        assertFalse(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_USER_CANCELED, hideOverlay = true))
        assertFalse(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_NEGATIVE_BUTTON, hideOverlay = true))

        assertTrue(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_TIMEOUT, hideOverlay = true))
        assertTrue(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_LOCKOUT, hideOverlay = true))
        assertTrue(BiometricAuthPolicy.shouldShowErrorToast(BiometricPrompt.ERROR_LOCKOUT_PERMANENT, hideOverlay = true))
    }
}
