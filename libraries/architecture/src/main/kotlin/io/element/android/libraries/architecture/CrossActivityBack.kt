/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.architecture

import android.graphics.Path
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.RoundedCorner
import android.view.VelocityTracker
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneState
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.NavigationEventState
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

// AOSP frameworks/base android-17.0.0_r1 (94b4c163b7df), libs/WindowManager/Shell:
// src/com/android/wm/shell/back/{DefaultCrossActivityBackAnimation,CrossActivityBackAnimation}.kt,
// shared/src/com/android/wm/shell/shared/animation/Interpolators.java and res/values/dimen.xml.
private const val CLOSING_SCALE = 0.85f
private const val COMMIT_DURATION = 450
private const val SPRING_SCALE = 100f

// core/java/android/view/animation/BackGestureInterpolator.java
private val BackGesture = PathInterpolator(0.1f, 0.1f, 0f, 1f)
private val VerticalMove = DecelerateInterpolator()
private val AnimatorFraction = AccelerateDecelerateInterpolator()
val Emphasized = PathInterpolator(
    Path().apply {
        moveTo(0f, 0f)
        cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
        cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
    }
)
private val Fling = FloatSpringSpec(dampingRatio = 0.75f, stiffness = 200f)

private fun closingAlpha(fraction: Float) = max(0f, 1f - 5f * fraction)

class CrossActivityBack {
    var gesture by mutableStateOf<CrossActivityGesture?>(null)
    val decorator = NavEntryDecorator<String>(
        onPop = { if (gesture?.closing == it) gesture = null },
    ) { entry ->
        Box(Modifier.crossActivityBack(gesture, entry.contentKey), propagateMinConstraints = true) { entry.Content() }
    }
}

// NavigationEvent reports zero timestamps before API 36.
private fun NavigationEvent.sampleTime() = if (Build.VERSION.SDK_INT >= 36) frameTimeMillis else SystemClock.uptimeMillis()

class CrossActivityGesture(val closing: Any, val entering: Any, start: NavigationEvent) {
    private val edge = start.swipeEdge
    private val startY = start.touchY
    private val startTime = start.sampleTime()
    private var progress by mutableFloatStateOf(0f)
    private var deltaY by mutableFloatStateOf(0f)
    private var flingVelocity = 0f
    var clock by mutableStateOf<State<Float>?>(null)
    val time: Float get() = if (committed) clock?.value ?: 0f else 0f
    var committed by mutableStateOf(false)
        private set

    fun update(event: NavigationEvent, tracker: VelocityTracker) {
        progress = BackGesture.getInterpolation(event.progress)
        deltaY = event.touchY - startY
        // Shell's ProgressVelocityTracker measures eased progress per second.
        val sample = MotionEvent.obtain(startTime, event.sampleTime(), MotionEvent.ACTION_MOVE, progress, 0f, 0)
        tracker.addMovement(sample)
        sample.recycle()
    }

    fun commit(tracker: VelocityTracker) {
        committed = true
        tracker.computeCurrentVelocity(1000)
        val factor = if (edge == NavigationEvent.EDGE_NONE) 1f else 2f
        val speed = tracker.xVelocity * SPRING_SCALE * (1f - CLOSING_SCALE) * factor
        flingVelocity = -speed.coerceIn(if (progress < 0.1f) 120f else 0f, 1000f)
    }

    // Translations are relative to the centre, matching RectF.scaleCentered in Shell.
    fun frame(closing: Boolean, width: Float, height: Float, radius: Float, density: Density, time: Float): BackFrame {
        val margin = with(density) { 8.dp.toPx() }
        val offset = with(density) { 96.dp.toPx() }
        val scale = lerp(1f, CLOSING_SCALE, progress)
        val inset = (1f - scale) / 2f
        val shift = if (edge == NavigationEvent.EDGE_RIGHT) 0f else width * inset - margin * progress
        val yRatio = (abs(deltaY) / (height / 2f)).coerceAtMost(1f)
        val y = max(0f, height * inset - margin) * VerticalMove.getInterpolation(yRatio) * deltaY.sign
        val enteringScale = min(0.95f, 1f - 2f * radius / height)
        val startX = if (closing) shift else -max(width * enteringScale * (1f - CLOSING_SCALE), offset)
        val endX = if (closing) width * inset + shift + offset else 0f
        // ValueAnimator.animatedFraction already includes the framework's default interpolator.
        val fraction = AnimatorFraction.getInterpolation(time)
        val position = Emphasized.getInterpolation(fraction)
        val elapsedNanos = (time * COMMIT_DURATION * 1_000_000).toLong()
        val fling = Fling.getValueFromNanos(elapsedNanos, SPRING_SCALE, SPRING_SCALE, flingVelocity)
        return BackFrame(
            x = lerp(startX, endX, position),
            y = lerp(y, 0f, position),
            scale = lerp(if (closing) scale else scale * enteringScale, 1f, position) * min(1f, fling / SPRING_SCALE),
            alpha = if (closing) closingAlpha(fraction) else 1f,
        )
    }
}

data class BackFrame(val x: Float, val y: Float, val scale: Float, val alpha: Float)

/**
 * NavDisplay normally seeks the pop animation during a gesture and plays only the remainder on
 * commit. Shell has two independent phases. Hold the display at the start of its pop while both
 * entries follow the real gesture, then let its transition run the full 450 ms when Appyx pops.
 * The private input controls only the display, never the application's back dispatcher.
 */
@Composable
fun <T : Any> CrossActivityBack.previewEvents(
    scenes: SceneState<T>,
    enabled: Boolean,
    onBack: () -> Unit,
): NavigationEventState<SceneInfo<T>> {
    val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
    val events = rememberNavigationEventState(scenes)
    val owner = rememberNavigationEventDispatcherOwner(parent = null)
    val input = remember(dispatcher) { DirectNavigationEventInput() }
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
        NavigationBackHandler(state = events, onBackCompleted = {})
    }
    val currentBack by rememberUpdatedState(onBack)
    val tracker = remember(input) { VelocityTracker.obtain() }
    val handler = remember(input) {
        object : NavigationEventHandler<SceneInfo<T>>(events.currentInfo, isBackEnabled = false) {
            private var exiting = false

            override fun onBackStarted(event: NavigationEvent) {
                if (exiting) return
                tracker.clear()
                gesture = CrossActivityGesture(currentInfo.scene.key, backInfo.last().scene.key, event).apply { update(event, tracker) }
                input.backStarted(NavigationEvent(swipeEdge = event.swipeEdge))
            }

            override fun onBackProgressed(event: NavigationEvent) {
                if (!exiting) gesture?.update(event, tracker)
            }

            override fun onBackCancelled() {
                if (exiting) return
                // WindowOnBackInvokedDispatcher already springs the progress back to zero.
                gesture = null
                input.backCancelled()
            }

            override fun onBackCompleted() {
                if (exiting) return
                exiting = true
                gesture?.commit(tracker)
                currentBack()
            }
        }
    }
    SideEffect {
        handler.setInfo(SceneInfo(scenes.currentScene), scenes.previousScenes.map { SceneInfo(it) })
        handler.isBackEnabled = enabled
    }
    DisposableEffect(dispatcher, handler) {
        owner.navigationEventDispatcher.addInput(input)
        dispatcher.addHandler(handler)
        onDispose {
            handler.remove()
            owner.navigationEventDispatcher.removeInput(input)
            tracker.recycle()
            if (gesture?.committed != true) gesture = null
        }
    }
    return events
}

@Composable
private fun Modifier.crossActivityBack(motion: CrossActivityGesture?, key: Any): Modifier {
    if (motion == null) return this
    val closing = key == motion.closing
    if (!closing && key != motion.entering) return this
    if (!closing) {
        // Use the newly entering page as the single clock. The outgoing page may still be
        // reversing a cancelled gesture when the next gesture starts.
        val elapsed = LocalNavAnimatedContentScope.current.transition.animateFloat(
            transitionSpec = { tween(COMMIT_DURATION, easing = LinearEasing) },
            label = "Cross-activity back",
        ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
        SideEffect { motion.clock = elapsed }
        // The first overlay entry is transparent. Keep the actual screen visible behind it.
        if (key == "") return this
    }
    val view = LocalView.current
    val radius = remember(motion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val insets = view.rootWindowInsets
            (RoundedCorner.POSITION_TOP_LEFT..RoundedCorner.POSITION_BOTTOM_LEFT)
                .mapNotNull { insets?.getRoundedCorner(it)?.radius }
                .minOrNull()?.toFloat() ?: 0f
        } else {
            0f
        }
    }
    val corners = remember(radius) { RoundedCornerShape(radius) }
    val background = MaterialTheme.colorScheme.background
    val scrim = if (isSystemInDarkTheme()) 0.8f else 0.2f
    // The scrim covers the whole task, including the space outside the scaled returning page.
    val underlay = if (closing) {
        // Alpha alone does not affect hit testing. Stop placing the outgoing page once
        // it fades, while the incoming page continues to drive the transition clock.
        layout { measurable, constraints ->
            val page = measurable.measure(constraints)
            layout(page.width, page.height) {
                if (closingAlpha(AnimatorFraction.getInterpolation(motion.time)) > 0f) page.place(0, 0)
            }
        }
    } else {
        drawWithContent {
            drawRoundRect(background, cornerRadius = CornerRadius(radius))
            drawContent()
            drawRoundRect(Color.Black, cornerRadius = CornerRadius(radius), alpha = scrim * (1f - AnimatorFraction.getInterpolation(motion.time)))
        }
    }
    return underlay.graphicsLayer {
        if (size.width > 0f && size.height > 0f) {
            val frame = motion.frame(closing, size.width, size.height, radius, this, motion.time)
            translationX = frame.x
            translationY = frame.y
            scaleX = frame.scale
            scaleY = frame.scale
            alpha = frame.alpha
            shape = corners
            clip = true
        }
    }.then(if (closing) Modifier.background(background) else Modifier)
}
