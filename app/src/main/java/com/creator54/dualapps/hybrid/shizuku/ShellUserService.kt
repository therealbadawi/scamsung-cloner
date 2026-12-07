package com.creator54.dualapps.hybrid.shizuku

import android.os.Bundle
import com.creator54.dualapps.hybrid.IShellService
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread
import kotlin.system.exitProcess

class ShellUserService : IShellService.Stub() {

    override fun destroy() {
        thread(start = true) {
            Thread.sleep(50)
            exitProcess(0)
        }
    }

    override fun exec(command: String): Bundle {
        val result = Bundle()
        try {
            val process = ProcessBuilder("sh", "-c", command).start()

            val stdoutBuffer = ByteArrayOutputStream()
            val stderrBuffer = ByteArrayOutputStream()

            val outThread = thread(start = true) {
                process.inputStream.copyTo(stdoutBuffer)
            }
            val errThread = thread(start = true) {
                process.errorStream.copyTo(stderrBuffer)
            }

            val exitCode = process.waitFor()
            outThread.join()
            errThread.join()

            result.putInt("exitCode", exitCode)
            result.putString("stdout", stdoutBuffer.toString(StandardCharsets.UTF_8.name()))
            result.putString("stderr", stderrBuffer.toString(StandardCharsets.UTF_8.name()))
        } catch (t: Throwable) {
            result.putInt("exitCode", -1)
            result.putString("stdout", "")
            result.putString("stderr", t.message ?: t.javaClass.simpleName)
        }
        return result
    }
}
