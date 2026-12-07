package com.creator54.dualapps.hybrid.shizuku

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread

sealed interface ShizukuState {
    data object NotInstalled : ShizukuState
    data object NotRunning : ShizukuState
    data class PermissionRequired(val shouldShowRationale: Boolean) : ShizukuState
    data object Ready : ShizukuState
    data class Error(val message: String) : ShizukuState
}

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
    val combinedOutput: String
        get() = listOf(stdout.trim(), stderr.trim())
            .filter { it.isNotEmpty() }
            .joinToString("\n")
}

class ShizukuManager(context: Context) {

    private val appContext = context.applicationContext
    private val requestCode = 1001

    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.NotRunning)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { code, grantResult ->
            if (code == requestCode) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    refreshStatus()
                } else {
                    _state.value = ShizukuState.PermissionRequired(
                        shouldShowRationale = runCatching {
                            Shizuku.shouldShowRequestPermissionRationale()
                        }.getOrDefault(false)
                    )
                }
            }
        }

    fun register() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshStatus()
    }

    fun unregister() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }

    fun refreshStatus() {
        if (!isShizukuInstalled()) {
            _state.value = ShizukuState.NotInstalled
            return
        }
        if (!Shizuku.pingBinder()) {
            _state.value = ShizukuState.NotRunning
            return
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        _state.value = if (granted) {
            ShizukuState.Ready
        } else {
            ShizukuState.PermissionRequired(
                shouldShowRationale = runCatching {
                    Shizuku.shouldShowRequestPermissionRationale()
                }.getOrDefault(false)
            )
        }
    }

    fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            refreshStatus()
            return
        }
        runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshStatus()
            } else {
                Shizuku.requestPermission(requestCode)
            }
        }.onFailure { err ->
            _state.value = ShizukuState.Error(err.message ?: "Failed to request permission.")
        }
    }

    private val newProcessMethod by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    suspend fun runShell(command: String): ShellResult = withContext(Dispatchers.IO) {
        check(Shizuku.pingBinder()) { "Shizuku service is not running." }
        check(Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            "Shizuku permission is not granted."
        }

        val process = newProcessMethod.invoke(
            null,
            arrayOf("sh", "-c", command),
            null,
            null
        ) as Process
        val stdoutBuffer = ByteArrayOutputStream()
        val stderrBuffer = ByteArrayOutputStream()

        val outThread = thread(start = true) {
            runCatching { process.inputStream.copyTo(stdoutBuffer) }
        }
        val errThread = thread(start = true) {
            runCatching { process.errorStream.copyTo(stderrBuffer) }
        }

        val exitCode = process.waitFor()
        outThread.join()
        errThread.join()

        ShellResult(
            exitCode = exitCode,
            stdout = stdoutBuffer.toString(StandardCharsets.UTF_8.name()),
            stderr = stderrBuffer.toString(StandardCharsets.UTF_8.name())
        )
    }

    private fun isShizukuInstalled(): Boolean {
        val pm = appContext.packageManager
        return runCatching {
            pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrElse { false }
    }
}
