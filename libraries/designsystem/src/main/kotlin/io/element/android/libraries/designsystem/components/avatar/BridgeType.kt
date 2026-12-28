/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.avatar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.theme.components.Icon

enum class BridgeType {
    WHATSAPP,
    TELEGRAM,
    SMS,
}

data class ParsedBridgeName(
    val cleanName: String,
    val bridgeType: BridgeType?,
)

object BridgeDisplayNameParser {
    private val whatsappSuffixRegex = Regex(
        pattern = """(?i)(?:\s*(?:\((?:WA|WhatsApp|WA\s*Bridge)\)|\[(?:WA|WhatsApp)\]|[-|·]\s*(?:WA|WhatsApp)))\s*$"""
    )
    private val telegramSuffixRegex = Regex(
        pattern = """(?i)(?:\s*(?:\((?:TG|Telegram|TG\s*Bridge)\)|\[(?:TG|Telegram)\]|[-|·]\s*(?:TG|Telegram)))\s*$"""
    )
    private val smsSuffixRegex = Regex(
        pattern = """(?i)(?:\s*(?:\((?:SMS|RCS|Google\s*Messages)\)|\[(?:SMS|RCS)\]|[-|·]\s*(?:SMS|RCS)))\s*$"""
    )

    private val whatsappIdRegex = Regex("""(?i)^@(?:whatsapp|wa)[_:-]|whatsappbot:""")
    private val telegramIdRegex = Regex("""(?i)^@(?:telegram|tg)[_:-]|telegrambot:""")
    private val smsIdRegex = Regex("""(?i)^@(?:sms|gmessages|googlemessages|androidsms|rcs)[_:-]|smsbot:|gmessagesbot:""")

    fun parse(
        rawName: String?,
        hintIds: Iterable<String> = emptyList(),
    ): ParsedBridgeName {
        val original = rawName.orEmpty().trim()
        var current = original
        var detectedBridge: BridgeType? = null

        var changed = true
        while (changed && current.isNotEmpty()) {
            changed = false
            when {
                whatsappSuffixRegex.containsMatchIn(current) -> {
                    detectedBridge = detectedBridge ?: BridgeType.WHATSAPP
                    current = whatsappSuffixRegex.replace(current, "").trimEnd()
                    changed = true
                }
                telegramSuffixRegex.containsMatchIn(current) -> {
                    detectedBridge = detectedBridge ?: BridgeType.TELEGRAM
                    current = telegramSuffixRegex.replace(current, "").trimEnd()
                    changed = true
                }
                smsSuffixRegex.containsMatchIn(current) -> {
                    detectedBridge = detectedBridge ?: BridgeType.SMS
                    current = smsSuffixRegex.replace(current, "").trimEnd()
                    changed = true
                }
            }
        }

        if (detectedBridge == null) {
            detectedBridge = detectFromIds(hintIds)
        }

        val cleanName = current.ifBlank { original }
        return ParsedBridgeName(
            cleanName = cleanName,
            bridgeType = detectedBridge,
        )
    }

    fun stripSuffix(rawName: String?): String? {
        if (rawName == null) return null
        return parse(rawName).cleanName
    }

    fun detectBridge(
        rawName: String?,
        hintIds: Iterable<String> = emptyList(),
    ): BridgeType? {
        return parse(rawName, hintIds).bridgeType
    }

    private fun detectFromIds(ids: Iterable<String>): BridgeType? {
        for (id in ids) {
            when {
                whatsappIdRegex.containsMatchIn(id) -> return BridgeType.WHATSAPP
                telegramIdRegex.containsMatchIn(id) -> return BridgeType.TELEGRAM
                smsIdRegex.containsMatchIn(id) -> return BridgeType.SMS
            }
        }
        return null
    }
}

@Composable
internal fun BridgeAvatarBadge(
    bridgeType: BridgeType,
    avatarSize: Dp,
    modifier: Modifier = Modifier,
) {
    val badgeSize = (avatarSize * 0.30f).coerceIn(11.dp, 20.dp)
    val iconPadding = (badgeSize * 0.18f).coerceAtLeast(2.dp)
    val accentColor = when (bridgeType) {
        BridgeType.WHATSAPP -> Color(0xFF25D366)
        BridgeType.TELEGRAM -> Color(0xFF2AABEE)
        BridgeType.SMS -> Color(0xFF42A5F5)
    }
    val icon = when (bridgeType) {
        BridgeType.WHATSAPP -> WhatsAppBridgeIcon
        BridgeType.TELEGRAM -> TelegramBridgeIcon
        BridgeType.SMS -> SmsBridgeIcon
    }
    Box(
        modifier = modifier
            .size(badgeSize)
            .alpha(0.68f)
            .clip(CircleShape)
            .background(ElementTheme.colors.bgCanvasDefault.copy(alpha = 0.82f))
            .border(width = 0.5.dp, color = accentColor.copy(alpha = 0.35f), shape = CircleShape)
            .padding(iconPadding),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private val WhatsAppBridgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "WhatsAppBridge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.EvenOdd,
        ) {
            // Outer WhatsApp speech bubble silhouette
            moveTo(12.04f, 2f)
            curveTo(6.58f, 2f, 2.13f, 6.45f, 2.13f, 11.91f)
            curveTo(2.13f, 13.66f, 2.59f, 15.36f, 3.45f, 16.86f)
            lineTo(2.05f, 22f)
            lineTo(7.31f, 20.62f)
            curveTo(8.76f, 21.41f, 10.38f, 21.83f, 12.04f, 21.83f)
            curveTo(17.5f, 21.83f, 21.95f, 17.38f, 21.95f, 11.92f)
            curveTo(21.95f, 6.46f, 17.5f, 2f, 12.04f, 2f)
            close()
            // Inner curved phone receiver cutout
            moveTo(16.65f, 15.48f)
            curveTo(16.45f, 16.04f, 15.49f, 16.55f, 15.02f, 16.62f)
            curveTo(14.59f, 16.69f, 14.05f, 16.71f, 13.45f, 16.52f)
            curveTo(13.08f, 16.4f, 12.61f, 16.25f, 12.01f, 15.99f)
            curveTo(9.48f, 14.9f, 7.83f, 12.34f, 7.7f, 12.17f)
            curveTo(7.57f, 12f, 6.67f, 10.8f, 6.67f, 9.56f)
            curveTo(6.67f, 8.32f, 7.32f, 7.71f, 7.55f, 7.46f)
            curveTo(7.78f, 7.21f, 8.05f, 7.15f, 8.22f, 7.15f)
            lineTo(8.7f, 7.16f)
            curveTo(8.86f, 7.17f, 9.07f, 7.1f, 9.28f, 7.6f)
            curveTo(9.49f, 8.11f, 10f, 9.35f, 10.06f, 9.48f)
            curveTo(10.12f, 9.61f, 10.16f, 9.76f, 10.08f, 9.93f)
            curveTo(10f, 10.1f, 9.96f, 10.2f, 9.83f, 10.35f)
            curveTo(9.7f, 10.5f, 9.56f, 10.69f, 9.44f, 10.8f)
            curveTo(9.31f, 10.93f, 9.18f, 11.07f, 9.33f, 11.33f)
            curveTo(9.48f, 11.59f, 10f, 12.43f, 10.77f, 13.11f)
            curveTo(11.76f, 13.99f, 12.6f, 14.27f, 12.86f, 14.4f)
            curveTo(13.12f, 14.53f, 13.27f, 14.51f, 13.42f, 14.34f)
            curveTo(13.57f, 14.17f, 14.07f, 13.58f, 14.24f, 13.32f)
            curveTo(14.41f, 13.06f, 14.58f, 13.11f, 14.81f, 13.19f)
            curveTo(15.05f, 13.27f, 16.31f, 13.9f, 16.57f, 14.03f)
            curveTo(16.83f, 14.16f, 17f, 14.22f, 17.06f, 14.33f)
            curveTo(17.12f, 14.44f, 17.12f, 14.92f, 16.65f, 15.48f)
            close()
        }
    }.build()
}

private val TelegramBridgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "TelegramBridge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(21.1f, 4.3f)
            lineTo(2.9f, 11.3f)
            curveTo(1.7f, 11.8f, 1.7f, 12.5f, 2.7f, 12.8f)
            lineTo(7.4f, 14.3f)
            lineTo(18.2f, 7.5f)
            curveTo(18.7f, 7.2f, 19.2f, 7.4f, 18.8f, 7.7f)
            lineTo(10f, 15.6f)
            lineTo(9.7f, 20.3f)
            curveTo(10.2f, 20.3f, 10.4f, 20.1f, 10.7f, 19.8f)
            lineTo(13f, 17.6f)
            lineTo(17.7f, 21.1f)
            curveTo(18.6f, 21.6f, 19.2f, 21.3f, 19.4f, 20.3f)
            lineTo(22.5f, 5.7f)
            curveTo(22.8f, 4.4f, 22f, 3.9f, 21.1f, 4.3f)
            close()
        }
    }.build()
}

private val SmsBridgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SmsBridge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.EvenOdd,
        ) {
            moveTo(4f, 3f)
            horizontalLineTo(20f)
            curveTo(21.1f, 3f, 22f, 3.9f, 22f, 5f)
            verticalLineTo(17f)
            curveTo(22f, 18.1f, 21.1f, 19f, 20f, 19f)
            horizontalLineTo(8f)
            lineTo(3f, 22f)
            verticalLineTo(5f)
            curveTo(3f, 3.9f, 3.4f, 3f, 4f, 3f)
            close()
            // Top message line cutout
            moveTo(7f, 8.5f)
            horizontalLineTo(17f)
            verticalLineTo(10.2f)
            horizontalLineTo(7f)
            close()
            // Bottom message line cutout
            moveTo(7f, 12.3f)
            horizontalLineTo(13.5f)
            verticalLineTo(14f)
            horizontalLineTo(7f)
            close()
        }
    }.build()
}
