package com.creator54.dualapps.hybrid.nativecore

import com.creator54.dualapps.hybrid.data.AndroidUser

object RustCore {
    init {
        System.loadLibrary("dual_apps_core")
    }

    external fun parseUsers(raw: String): Array<String>
    external fun parsePackageLines(raw: String): Array<String>
    external fun parseSessionId(raw: String): String?
    external fun formatBytes(bytes: Long): String
    external fun shellQuote(input: String): String

    fun parseUsersStructured(raw: String): List<AndroidUser> {
        val packed = parseUsers(raw)
        if (packed.isEmpty()) return emptyList()
        val result = ArrayList<AndroidUser>(packed.size)
        for (item in packed) {
            val parts = item.split('|', limit = 4)
            if (parts.size == 4) {
                val id = parts[0].toIntOrNull() ?: continue
                result.add(
                    AndroidUser(
                        id = id,
                        name = parts[1],
                        flags = parts[2],
                        isRunning = parts[3] == "1"
                    )
                )
            }
        }
        return result
    }
}
