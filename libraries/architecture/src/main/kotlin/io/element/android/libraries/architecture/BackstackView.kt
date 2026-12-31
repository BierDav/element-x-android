/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.architecture

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import at.quickme.element.activityTransition
import at.quickme.element.placeholderTransition
import at.quickme.element.slidingPage
import com.bumble.appyx.core.navigation.BaseNavModel
import com.bumble.appyx.core.navigation.NavKey
import com.bumble.appyx.core.navigation.isTransitioning
import com.bumble.appyx.core.node.LocalNodeTargetVisibility
import com.bumble.appyx.navmodel.backstack.BackStack.State
import com.bumble.appyx.navmodel.backstack.operation.pop
import io.element.android.libraries.architecture.overlay.operation.hide
import kotlin.math.abs

private class BackCompletion {
    var action by mutableStateOf<(() -> Unit)?>(null)
}

private val LocalBackCompletion = compositionLocalOf<BackCompletion?> { null }

private val LocalActiveStack = compositionLocalOf { true }

private enum class Motion { Open, Close, Reveal }

/** How the pages move after the last change of the stack. */
private class Motions<T : Any>(private val isPlaceholder: (T) -> Boolean) {
    private var pages = emptyList<NavKey<T>>()
    var current = Motion.Open
        private set

    fun next(keys: List<NavKey<T>>): Motion {
        val last = pages.lastOrNull()
        current = when {
            keys.size < pages.size && keys == pages.take(keys.size) -> Motion.Close
            last != null && last !in keys && isPlaceholder(last.navTarget) -> Motion.Reveal
            else -> Motion.Open
        }
        pages = keys
        return current
    }
}

/** Let the nearest poppable Navigation 3 display drive the gesture. Run screen-specific exit work only on commit. */
@Composable
fun OnBackNavigation(onBack: () -> Unit) {
    val completion = LocalBackCompletion.current
    val current by rememberUpdatedState(onBack)
    if (completion == null) {
        BackHandler(enabled = LocalActiveStack.current, onBack = onBack)
    } else if (LocalActiveStack.current) {
        DisposableEffect(completion) {
            val action = { current() }
            completion.action = action
            onDispose {
                if (completion.action === action) completion.action = null
            }
        }
    }
}

/**
 * Appyx owns the nodes and restored history. Navigation 3 owns their display, saved UI state and back gesture.
 *
 * @param isPlaceholder whether a target only fills the time until its replacement is known, such as a splash screen.
 * It is not a page that somebody leaves, so its replacement fades in instead of sliding.
 */
@Composable
fun <T : Any> BaseFlowNode<T>.BackstackView(
    modifier: Modifier = Modifier,
    isPlaceholder: (T) -> Boolean = { false },
) {
    val overlays by overlay.elements.collectAsState()
    FlowDisplay(
        model = backstack,
        modifier = modifier,
        enabled = overlays.none { it.targetState == State.ACTIVE },
        isPlaceholder = isPlaceholder,
        onBack = { backstack.pop() },
    )
}

@Composable
fun <T : Any> BaseFlowNode<T>.OverlayView(modifier: Modifier = Modifier) {
    val elements by overlay.elements.collectAsState()
    if (elements.isNotEmpty()) FlowDisplay(overlay, modifier, enabled = true) { overlay.hide() }
}

@Composable
private fun <T : Any> BaseFlowNode<T>.FlowDisplay(
    model: BaseNavModel<T, State>,
    modifier: Modifier,
    enabled: Boolean,
    isPlaceholder: (T) -> Boolean = { false },
    onBack: () -> Unit,
) {
    val elements by model.elements.collectAsState()
    val keys = remember(elements) {
        elements.filter { it.targetState == State.ACTIVE || it.targetState == State.STASHED }.map { it.key }
    }
    val active by rememberUpdatedState(keys.lastOrNull())
    val visible by rememberUpdatedState(LocalActiveStack.current && enabled)
    val canGoBack = visible && model.onBackPressedCallback.isEnabled && (model === overlay || keys.size > 1)
    val completion = if (canGoBack) remember(model, active) { BackCompletion() } else LocalBackCompletion.current
    val activityBack = remember { CrossActivityBack() }
    val composed = remember { mutableSetOf<NavKey<T>>() }

    // An outgoing node stays alive until NavDisplay releases its content. A rapid second
    // navigation can also skip an entry altogether, in which case there is no disposal.
    SideEffect {
        val completed = elements.filter { it.isTransitioning && (it.key == active || it.key !in composed) }
        if (completed.isNotEmpty()) model.onTransitionFinished(completed.map { it.key })
    }

    // A transparent first entry reveals the underlying screen while an overlay is dismissed.
    val entries = buildList {
        if (model === overlay) add(NavEntry("") {})
        keys.forEach { page ->
            // Compose remembers a lambda by its place in the loop. Without a key, a page that is replaced would show its replacement,
            // so the app would build the chats twice at each start.
            key(page.id) {
                add(NavEntry(page.id) {
                    val child = remember(page) { childOrCreate(page).node }
                    DisposableEffect(page) {
                        composed.add(page)
                        onDispose {
                            composed.remove(page)
                            model.onTransitionFinished(page)
                        }
                    }
                    CompositionLocalProvider(
                        LocalNodeTargetVisibility provides (page == active),
                        LocalActiveStack provides (visible && page == active),
                        LocalBackCompletion provides completion,
                    ) {
                        child.Compose()
                    }
                })
            }
        }
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val distance = with(LocalDensity.current) { 96.dp.roundToPx() } * direction
    val motions = remember { Motions(isPlaceholder) }
    val motion = remember(keys) { motions.next(keys) }
    val edges = remember(distance) {
        NavEntryDecorator<String> { entry ->
            // A back gesture scales its pages and draws what is around them by itself. Another page can open before it has ended.
            val isInGesture = activityBack.gesture?.let { entry.contentKey == it.closing || entry.contentKey == it.entering } == true
            val page = if (!isInGesture && motions.current != Motion.Reveal) {
                Modifier.slidingPage(LocalNavAnimatedContentScope.current.transition, abs(distance), motions.current == Motion.Open)
            } else {
                Modifier
            }
            Box(page, propagateMinConstraints = true) { entry.Content() }
        }
    }
    val decorators = listOf(rememberSaveableStateHolderNavEntryDecorator<String>(), activityBack.decorator, edges)
    val decorated = rememberDecoratedNavEntries(entries, decorators)
    val scenes = rememberSceneState(decorated, sceneStrategies = listOf(SinglePaneSceneStrategy()), onBack = onBack)
    val events = if (entries.size > 1) {
        key(active) {
            activityBack.previewEvents(scenes, enabled = canGoBack) { completion?.action?.invoke() ?: onBack() }
        }
    } else {
        rememberNavigationEventState(scenes)
    }
    NavDisplay(
        sceneState = scenes,
        navigationEventState = events,
        modifier = modifier,
        transitionSpec = {
            if (motion == Motion.Reveal) placeholderTransition() else activityTransition(distance, opening = true, easing = Emphasized::getInterpolation)
        },
        popTransitionSpec = {
            val gesture = activityBack.gesture
            if (gesture?.closing == initialState.key && gesture.entering == targetState.key) {
                EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
            } else {
                activityTransition(distance, opening = false, easing = Emphasized::getInterpolation)
            }
        },
        predictivePopTransitionSpec = {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        },
    )
}
