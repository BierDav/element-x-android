/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.core.bridge

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Match only the end of a display name. RE2 keeps matching untrusted names linear even with a custom expression. */
class NameSuffixFilter private constructor(val expression: String, private val suffix: Pattern?) {
    fun strip(name: String): String {
        if (suffix == null) return name
        var current = name
        while (true) {
            val match = suffix.matcher(current)
            if (!match.find() || match.end() != current.length || match.start() == current.length) return current
            current = current.substring(0, match.start()).trimEnd()
            if (current.isBlank()) return name
        }
    }

    companion object {
        private const val NETWORK = "WA|WhatsApp|TG|Telegram|SMS|RCS"
        const val DEFAULT = """(?i)\(($NETWORK|(?:WA|TG)\s*Bridge|Google\s*Messages)\)|\[($NETWORK)\]|[-|·]\s*($NETWORK)"""

        fun compile(expression: String): NameSuffixFilter? {
            if (expression.isBlank()) return NameSuffixFilter("", null)
            if (expression.length > 512) return null
            return try {
                // Validate before grouping, so an unmatched parenthesis cannot escape the end anchor.
                Pattern.compile(expression)
                val pattern = Pattern.compile("""(?:$expression)\s*\z""")
                NameSuffixFilter(expression, pattern)
            } catch (_: PatternSyntaxException) {
                null
            }
        }
    }
}

/** App-wide display preference, also used by background notifications and non-Compose formatters. */
object BridgeNameSuffix {
    private val current = MutableStateFlow(requireNotNull(NameSuffixFilter.compile(NameSuffixFilter.DEFAULT)))
    val filter = current.asStateFlow()

    fun configure(expression: String) {
        if (expression != current.value.expression) {
            NameSuffixFilter.compile(expression)?.let { current.value = it }
        }
    }

    fun strip(name: String): String = current.value.strip(name)
}
