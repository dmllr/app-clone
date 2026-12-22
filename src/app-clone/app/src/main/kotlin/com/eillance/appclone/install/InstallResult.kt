package com.eillance.appclone.install

sealed interface InstallResult {
    data object Success : InstallResult
    data object Cancelled : InstallResult
    data class Failure(val reason: String) : InstallResult
}
