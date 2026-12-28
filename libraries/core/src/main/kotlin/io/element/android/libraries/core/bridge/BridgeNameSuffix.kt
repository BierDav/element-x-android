/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.core.bridge

/**
 * The network markers that bridges append to display names, such as `(WA)` or `[Telegram]`.
 */
object BridgeNameSuffix {
    val whatsApp = Regex("""(?i)(?:\s*(?:\((?:WA|WhatsApp|WA\s*Bridge)\)|\[(?:WA|WhatsApp)\]|[-|·]\s*(?:WA|WhatsApp)))\s*$""")
    val telegram = Regex("""(?i)(?:\s*(?:\((?:TG|Telegram|TG\s*Bridge)\)|\[(?:TG|Telegram)\]|[-|·]\s*(?:TG|Telegram)))\s*$""")
    val sms = Regex("""(?i)(?:\s*(?:\((?:SMS|RCS|Google\s*Messages)\)|\[(?:SMS|RCS)\]|[-|·]\s*(?:SMS|RCS)))\s*$""")

    private val all = listOf(whatsApp, telegram, sms)

    /**
     * Removes every trailing marker from [name]. A name made only of markers is returned unchanged.
     */
    fun strip(name: String): String {
        var current = name
        while (true) {
            val suffix = all.firstOrNull { it.containsMatchIn(current) } ?: break
            current = suffix.replace(current, "").trimEnd()
        }
        return current.ifBlank { name }
    }
}
