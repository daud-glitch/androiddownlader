package com.ddownloader.app

internal object PairingRulesPhase1 {
    fun validInstallation(value: String) = value.matches(Regex("[0-9a-f]{64}"))
    fun validDeviceId(value: String) = value.matches(Regex("[0-9a-f]{8}"))
    fun credentialRejected(status: Int, code: String) = status == 401 && code == "not-paired"
    fun legacyServer(status: Int) = status == 404 || status == 405
    // Transient failures never erase saved credentials or force a new pairing.
    fun retryDelay(failures: Int): Long = (2500L shl failures.coerceIn(0, 3)).coerceAtMost(20000L)
}
