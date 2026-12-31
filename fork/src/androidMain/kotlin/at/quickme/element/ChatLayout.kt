/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package at.quickme.element

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

// Android 17 core/res/res/anim/activity_{open,close}_{enter,exit}.xml. The page that opens fades in with slidingPage.
fun activityTransition(distance: Int, opening: Boolean, easing: Easing): ContentTransform {
    val slide = tween<IntOffset>(450, easing = easing)
    val enter = slideInHorizontally(slide) { if (opening) distance else -distance }
    val exit = slideOutHorizontally(slide) { if (opening) -distance else distance }
    return if (opening) {
        enter togetherWith exit
    } else {
        // A transparent outgoing screen can still intercept taps. Clip it to zero when its fade finishes.
        val fade = fadeOut(tween(83, delayMillis = 35, easing = LinearEasing))
        enter togetherWith (exit + fade + shrinkOut(snap(delayMillis = 35 + 83)))
    }
}

/** Only for a page that fills the time until the real one is there. Sliding it away would look like the app jumps. */
fun placeholderTransition(): ContentTransform =
    fadeIn(tween(150, easing = LinearEasing)) togetherWith fadeOut(snap(delayMillis = 150))

/**
 * The `<extend>` of the activity animations: repeats the outermost pixels of a page, so that it covers the window while it
 * slides. Without it, the page below shows through next to the one that opens. A fade around it would clip these pixels, so
 * the one of the page that opens is part of this.
 */
@Composable
fun Modifier.slidingPage(transition: Transition<EnterExitState>, distance: Int, opening: Boolean): Modifier {
    if (transition.currentState == transition.targetState) return this
    val alpha = transition.animateFloat(
        transitionSpec = { tween(83, delayMillis = 50, easing = LinearEasing) },
        label = "Opening page",
    ) { state -> if (opening && state == EnterExitState.PreEnter) 0f else 1f }
    val page = rememberGraphicsLayer()
    return graphicsLayer {
        this.alpha = alpha.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }.drawWithContent {
        page.compositingStrategy = LayerStrategy.Offscreen
        page.record { this@drawWithContent.drawContent() }
        drawLayer(page)
        // The first and the last column of pixels, as wide as the distance.
        val d = distance.toFloat()
        clipRect(-d, 0f, 0f, size.height) {
            withTransform({
                translate(left = -d)
                scale(d, 1f, Offset.Zero)
            }) { drawLayer(page) }
        }
        clipRect(size.width, 0f, size.width + d, size.height) {
            withTransform({
                translate(left = size.width - (size.width - 1f) * d)
                scale(d, 1f, Offset.Zero)
            }) { drawLayer(page) }
        }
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
