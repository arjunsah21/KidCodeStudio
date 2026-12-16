package com.paliganj.kidcodestudio.engine

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Chaquopy-backed Python 3 execution engine running locally on-device.
 */
class PythonExecutionEngine(private val context: Context) : CodeExecutionEngine {

    override val languageName: String = "Python 3"
    override val languageId: String = "python"

    private fun ensurePythonInitialized() {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
    }

    override suspend fun execute(
        code: String,
        onInputRequired: suspend (String) -> String
    ): ExecutionResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            ensurePythonInitialized()
            val py = Python.getInstance()

            // Bridge interface called by Python's overridden input() function
            val inputBridge = object {
                @Suppress("unused")
                fun getInput(prompt: String): String {
                    return runBlocking {
                        onInputRequired(prompt)
                    }
                }
            }

            val setupScript = """
import sys
import builtins

class OutputCatcher:
    def __init__(self):
        self.buf = []
    def write(self, s):
        self.buf.append(str(s))
    def flush(self):
        pass
    def getvalue(self):
        return "".join(self.buf)

stdout_catcher = OutputCatcher()
stderr_catcher = OutputCatcher()
sys.stdout = stdout_catcher
sys.stderr = stderr_catcher

def custom_input(prompt=""):
    p_str = str(prompt) if prompt is not None else ""
    if p_str:
        sys.stdout.write(p_str)
        sys.stdout.flush()
    res = input_bridge.getInput(p_str)
    sys.stdout.write(res + "\n")
    sys.stdout.flush()
    return res

builtins.input = custom_input
""".trimIndent()

            val globals = py.builtins.callAttr("dict")
            globals.callAttr("__setitem__", "input_bridge", inputBridge)

            // Prepare Python environment
            py.builtins.callAttr("exec", setupScript, globals)

            var timedOut = false
            try {
                withTimeout(5000L) {
                    py.builtins.callAttr("exec", code, globals)
                }
            } catch (e: TimeoutCancellationException) {
                timedOut = true
            }

            val stdoutCatcher = globals.callAttr("get", "stdout_catcher") as? PyObject
            val stderrCatcher = globals.callAttr("get", "stderr_catcher") as? PyObject

            val stdoutText = stdoutCatcher?.callAttr("getvalue")?.toString() ?: ""
            val stderrText = stderrCatcher?.callAttr("getvalue")?.toString() ?: ""

            val duration = System.currentTimeMillis() - startTime

            if (timedOut) {
                ExecutionResult(
                    output = stdoutText,
                    error = "Execution Timed Out (5s limit reached)!\nYour Python code took too long to finish. Check for infinite loops like 'while True:'!",
                    isSuccess = false,
                    executionTimeMs = duration
                )
            } else if (stderrText.isNotBlank()) {
                ExecutionResult(
                    output = stdoutText,
                    error = formatPythonError(stderrText),
                    isSuccess = false,
                    executionTimeMs = duration
                )
            } else {
                ExecutionResult(
                    output = stdoutText.ifEmpty { "Program finished successfully with no printed output." },
                    error = null,
                    isSuccess = true,
                    executionTimeMs = duration
                )
            }

        } catch (e: Throwable) {
            val duration = System.currentTimeMillis() - startTime
            val rawMsg = e.message ?: e.toString()
            ExecutionResult(
                output = "",
                error = formatPythonError(rawMsg),
                isSuccess = false,
                executionTimeMs = duration
            )
        }
    }

    private fun formatPythonError(rawError: String): String {
        val lines = rawError.lines().filter { it.isNotBlank() }
        val lastLine = lines.lastOrNull() ?: rawError
        val lineInfo = lines.find { it.contains("line ") } ?: ""

        return buildString {
            append("Python Error:\n\n")
            append(lastLine)
            if (lineInfo.isNotBlank()) {
                append("\nNote: Error found around ")
                append(lineInfo.trim())
            }
            append("\n\nFull Error Details:\n")
            append(rawError)
        }
    }
}
