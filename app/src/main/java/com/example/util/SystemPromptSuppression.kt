package com.example.util

/**
 * Coordinates suppressing the one-shot biometric re-lock when FamiChat intentionally
 * launches an external Android system sheet, permission dialog, picker, browser, or installer.
 */
object SystemPromptSuppression {
    @Volatile
    private var suppressHandler: (() -> Unit)? = null

    fun register(handler: (() -> Unit)?) {
        suppressHandler = handler
    }

    fun suppressNextBiometricRelock() {
        suppressHandler?.invoke()
    }
}
