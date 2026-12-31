package ovh.dep.pam.ui

class TransparentBiometricAuthActivity : BiometricAuthActivity() {
    override val hideOverlay: Boolean = true
}
