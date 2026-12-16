package com.paliganj.kidcodestudio.engine

/**
 * Result data class for code execution.
 */
data class ExecutionResult(
    val output: String,
    val error: String? = null,
    val isSuccess: Boolean = true,
    val executionTimeMs: Long = 0L
)

/**
 * Extensible engine interface to execute code for different programming languages.
 */
interface CodeExecutionEngine {
    val languageName: String
    val languageId: String

    suspend fun execute(
        code: String,
        onInputRequired: suspend (String) -> String
    ): ExecutionResult
}
