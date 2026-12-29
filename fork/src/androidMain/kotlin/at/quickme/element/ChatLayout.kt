/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package at.quickme.element

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

// Android 17 core/res/res/anim/activity_{open,close}_{enter,exit}.xml.
fun activityTransition(distance: Int, opening: Boolean, easing: Easing): ContentTransform {
    val slide = tween<IntOffset>(450, easing = easing)
    val enter = slideInHorizontally(slide) { if (opening) distance else -distance }
    val exit = slideOutHorizontally(slide) { if (opening) -distance else distance }
    return if (opening) {
        (enter + fadeIn(tween(83, delayMillis = 50, easing = LinearEasing))) togetherWith exit
    } else {
        // A transparent outgoing screen can still intercept taps. Clip it to zero when its fade finishes.
        val fade = fadeOut(tween(83, delayMillis = 35, easing = LinearEasing))
        enter togetherWith (exit + fade + shrinkOut(snap(delayMillis = 35 + 83)))
    }
}

fun navigationBarTopPadding(): Dp = 6.dp

@Composable
fun AvatarWithSpaceBadge(
    modifier: Modifier,
    size: Dp,
    background: Color,
    avatar: @Composable () -> Unit,
    badge: @Composable (Dp) -> Unit,
) {
    Box(modifier) {
        avatar()
        Box(
            Modifier
                .align(AbsoluteAlignment.BottomLeft)
                .background(background, RoundedCornerShape(30))
                .padding(1.5.dp)
        ) {
            badge((size * 0.36f).coerceIn(12.dp, 28.dp))
        }
    }
}
