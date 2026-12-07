package com.creator54.dualapps.hybrid.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.creator54.dualapps.hybrid.nativecore.RustCore
import com.creator54.dualapps.hybrid.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AndroidUser(
    val id: Int,
    val name: String,
    val flags: String,
    val isRunning: Boolean
)

data class AppEntry(
    val packageName: String,
    val label: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val isDualInstalled: Boolean,
    val canLaunch: Boolean = false
)

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val text: String,
    val kind: LogKind = LogKind.INFO
)

enum class LogKind {
    INFO,
    COMMAND,
    SUCCESS,
    ERROR
}

enum class InstallScope(val title: String, val subtitle: String) {
    ALL_USERS(
        title = "All users (Script default)",
        subtitle = "Runs pm install-create -S <size> matching adb-dual-app-install.sh"
    ),
    TARGET_USER_ONLY(
        title = "Dual user only (--user)",
        subtitle = "Runs pm install-create --user <id> -S <size>"
    )
}

class DualAppRepository(
    context: Context,
    private val shizuku: ShizukuManager
) {
    private val pm: PackageManager = context.applicationContext.packageManager
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun nowStamp(): String = timeFormat.format(Date())

    private fun String.shellQuote(): String = RustCore.shellQuote(this)

    suspend fun fetchUsers(): Result<List<AndroidUser>> = withContext(Dispatchers.IO) {
        runCatching {
            val res = shizuku.runShell("pm list users")
            if (!res.isSuccess) {
                error(res.combinedOutput.ifEmpty { "Failed to list Android users (exit ${res.exitCode})" })
            }
            RustCore.parseUsersStructured(res.stdout)
        }
    }

    suspend fun fetchApps(dualUserId: Int): Result<List<AppEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val user0Res = shizuku.runShell("pm list packages --user 0")
            if (!user0Res.isSuccess) {
                error(user0Res.combinedOutput.ifEmpty { "Failed to query user 0 packages" })
            }

            val dualRes = shizuku.runShell("pm list packages --user $dualUserId")
            val dualPackages = if (dualRes.isSuccess) {
                RustCore.parsePackageLines(dualRes.stdout).toHashSet()
            } else {
                emptySet()
            }

            val user0Packages = RustCore.parsePackageLines(user0Res.stdout)
            user0Packages.map { pkg ->
                loadAppEntry(pkg, isDual = pkg in dualPackages)
            }.sortedWith(
                compareBy<AppEntry> { !it.isDualInstalled }
                    .thenBy { it.label.lowercase(Locale.ROOT) }
                    .thenBy { it.packageName }
            )
        }
    }

    suspend fun fetchPackageApks(packageName: String): Result<List<Pair<String, Long>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pathRes = shizuku.runShell("pm path ${packageName.shellQuote()}")
                if (!pathRes.isSuccess) {
                    error(pathRes.combinedOutput.ifEmpty { "pm path failed" })
                }
                val paths = RustCore.parsePackageLines(pathRes.stdout)
                if (paths.isEmpty()) {
                    error("No APK paths returned for $packageName")
                }
                paths.map { apkPath ->
                    val statRes = shizuku.runShell("stat -c %s ${apkPath.shellQuote()}")
                    val size = statRes.stdout.trim().toLongOrNull() ?: 0L
                    apkPath to size
                }
            }
        }

    suspend fun installDualApp(
        packageName: String,
        dualUserId: Int,
        scope: InstallScope,
        onLog: (LogEntry) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var seq = System.nanoTime()
        fun emit(text: String, kind: LogKind = LogKind.INFO) {
            onLog(LogEntry(id = seq++, timestamp = nowStamp(), text = text, kind = kind))
        }

        val stageDir = "/data/local/tmp/$packageName"
        var sessionId: String? = null

        try {
            emit("Resolving APK paths for $packageName...")
            val pathCmd = "pm path ${packageName.shellQuote()}"
            emit(pathCmd, LogKind.COMMAND)
            val pathRes = shizuku.runShell(pathCmd)
            if (!pathRes.isSuccess) {
                error(pathRes.combinedOutput.ifEmpty { "pm path failed (exit ${pathRes.exitCode})" })
            }

            val sourceApks = RustCore.parsePackageLines(pathRes.stdout)
            if (sourceApks.isEmpty()) {
                error("No APK paths found for $packageName.")
            }
            emit("Found ${sourceApks.size} APK file(s).")

            val prepCmd = "rm -rf ${stageDir.shellQuote()} && mkdir -p ${stageDir.shellQuote()}"
            emit(prepCmd, LogKind.COMMAND)
            val mkdirRes = shizuku.runShell(prepCmd)
            if (!mkdirRes.isSuccess) {
                error(mkdirRes.combinedOutput.ifEmpty { "Failed to create staging directory" })
            }

            val stagedApks = ArrayList<Pair<String, Long>>(sourceApks.size)
            var totalSize = 0L

            for (srcPath in sourceApks) {
                val fileName = srcPath.substringAfterLast('/')
                val destPath = "$stageDir/$fileName"
                val cpCmd = "cp ${srcPath.shellQuote()} ${destPath.shellQuote()}"
                emit(cpCmd, LogKind.COMMAND)
                val cpRes = shizuku.runShell(cpCmd)
                if (!cpRes.isSuccess) {
                    error(cpRes.combinedOutput.ifEmpty { "Failed to copy $fileName" })
                }

                val statRes = shizuku.runShell("stat -c %s ${destPath.shellQuote()}")
                if (!statRes.isSuccess) {
                    error(statRes.combinedOutput.ifEmpty { "Failed to stat $fileName" })
                }
                val size = statRes.stdout.trim().toLongOrNull()
                    ?: error("Invalid file size for $fileName: ${statRes.stdout}")
                totalSize += size
                stagedApks += destPath to size
            }

            emit("Total APKs size: $totalSize bytes (${formatBytes(totalSize)})")

            val createCmd = when (scope) {
                InstallScope.ALL_USERS -> "pm install-create -i com.android.vending -S $totalSize"
                InstallScope.TARGET_USER_ONLY -> "pm install-create -i com.android.vending --user $dualUserId -S $totalSize"
            }
            emit(createCmd, LogKind.COMMAND)
            val createRes = shizuku.runShell(createCmd)
            if (!createRes.isSuccess) {
                error(createRes.combinedOutput.ifEmpty { "pm install-create failed" })
            }

            val parsedSession = RustCore.parseSessionId(createRes.stdout)
                ?: error("Could not parse session ID from: ${createRes.stdout.trim()}")
            sessionId = parsedSession
            emit("Session ID: $parsedSession")

            stagedApks.forEachIndexed { idx, (stagedPath, apkSize) ->
                val index = idx + 1
                val fileName = stagedPath.substringAfterLast('/')
                val splitName = "${index}_$fileName"
                emit("Staging APK $index/${stagedApks.size}: $fileName (${formatBytes(apkSize)})")
                val writeCmd =
                    "pm install-write -S $apkSize $parsedSession ${splitName.shellQuote()} ${stagedPath.shellQuote()}"
                emit(writeCmd, LogKind.COMMAND)
                val writeRes = shizuku.runShell(writeCmd)
                if (!writeRes.isSuccess) {
                    error(writeRes.combinedOutput.ifEmpty { "pm install-write failed for $fileName" })
                }
            }

            emit("Committing installation session $parsedSession...")
            val commitCmd = "pm install-commit $parsedSession"
            emit(commitCmd, LogKind.COMMAND)
            val commitRes = shizuku.runShell(commitCmd)
            if (!commitRes.isSuccess || commitRes.stdout.contains("Failure", ignoreCase = true)) {
                error(commitRes.combinedOutput.ifEmpty { "pm install-commit failed" })
            }

            sessionId = null
            emit(
                commitRes.stdout.trim().ifEmpty { "Installation committed successfully." },
                LogKind.SUCCESS
            )
            Result.success(Unit)
        } catch (t: Throwable) {
            sessionId?.let { abandonedId ->
                runCatching { shizuku.runShell("pm install-abandon $abandonedId") }
            }
            emit(t.message ?: "Installation failed.", LogKind.ERROR)
            Result.failure(t)
        } finally {
            val cleanCmd = "rm -rf ${stageDir.shellQuote()}"
            emit(cleanCmd, LogKind.COMMAND)
            runCatching { shizuku.runShell(cleanCmd) }
        }
    }

    suspend fun uninstallDualApp(
        packageName: String,
        dualUserId: Int,
        onLog: (LogEntry) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var seq = System.nanoTime()
        fun emit(text: String, kind: LogKind = LogKind.INFO) {
            onLog(LogEntry(id = seq++, timestamp = nowStamp(), text = text, kind = kind))
        }

        runCatching {
            emit("Uninstalling $packageName from user $dualUserId...")
            val cmd = "pm uninstall --user $dualUserId ${packageName.shellQuote()}"
            emit(cmd, LogKind.COMMAND)
            val res = shizuku.runShell(cmd)
            if (!res.isSuccess || res.stdout.contains("Failure", ignoreCase = true)) {
                error(res.combinedOutput.ifEmpty { "pm uninstall failed (exit ${res.exitCode})" })
            }
            emit(
                res.stdout.trim().ifEmpty { "Package uninstalled from user $dualUserId." },
                LogKind.SUCCESS
            )
        }.onFailure { err ->
            emit(err.message ?: "Uninstall failed.", LogKind.ERROR)
        }
    }

    suspend fun launchDualApp(
        packageName: String,
        dualUserId: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val component = pm.getLaunchIntentForPackage(packageName)?.component?.flattenToShortString()
            val cmd = if (!component.isNullOrBlank()) {
                "am start --user $dualUserId -n ${component.shellQuote()}"
            } else {
                "monkey -p ${packageName.shellQuote()} -c android.intent.category.LAUNCHER 1"
            }
            val res = shizuku.runShell(cmd)
            if (!res.isSuccess || res.combinedOutput.contains("Error", ignoreCase = true)) {
                error(res.combinedOutput.ifEmpty { "Failed to launch $packageName (exit ${res.exitCode})" })
            }
        }
    }

    private fun loadAppEntry(packageName: String, isDual: Boolean): AppEntry {
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            val appInfo = pkgInfo.applicationInfo
            val label = appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: packageName
            val flags = appInfo?.flags ?: 0
            val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            val canLaunch = pm.getLaunchIntentForPackage(packageName) != null
            AppEntry(
                packageName = packageName,
                label = label,
                versionName = pkgInfo.versionName.orEmpty(),
                isSystemApp = isSystem,
                isDualInstalled = isDual,
                canLaunch = canLaunch
            )
        } catch (_: Exception) {
            AppEntry(
                packageName = packageName,
                label = packageName,
                versionName = "",
                isSystemApp = false,
                isDualInstalled = isDual,
                canLaunch = false
            )
        }
    }

    companion object {
        fun formatBytes(bytes: Long): String = RustCore.formatBytes(bytes)
    }
}
