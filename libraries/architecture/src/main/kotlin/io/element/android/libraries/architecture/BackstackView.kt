/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.architecture

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.NavigationBackHandler
import com.bumble.appyx.core.navigation.BaseNavModel
import com.bumble.appyx.core.navigation.NavKey
import com.bumble.appyx.core.navigation.isTransitioning
import com.bumble.appyx.core.node.LocalNodeTargetVisibility
import com.bumble.appyx.navmodel.backstack.BackStack.State
import com.bumble.appyx.navmodel.backstack.operation.pop
import io.element.android.libraries.architecture.overlay.operation.hide

private class BackCompletion {
    var action by mutableStateOf<(() -> Unit)?>(null)
}

private val LocalBackCompletion = compositionLocalOf<BackCompletion?> { null }

private val LocalActiveStack = compositionLocalOf { true }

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

/** Appyx owns the nodes and restored history. Navigation 3 owns their display, saved UI state and back gesture. */
@Composable
fun <T : Any> BaseFlowNode<T>.BackstackView(
    modifier: Modifier = Modifier,
    crossActivityBack: ((from: T, to: T) -> Boolean)? = null,
) {
    val overlays by overlay.elements.collectAsState()
    FlowDisplay(
        model = backstack,
        modifier = modifier,
        enabled = overlays.none { it.targetState == State.ACTIVE },
        crossActivityBack = crossActivityBack,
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
    crossActivityBack: ((from: T, to: T) -> Boolean)? = null,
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
    val activityBack = if (crossActivityBack != null) remember { CrossActivityBack() } else null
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
        keys.forEach { key ->
            add(NavEntry(key.id) {
                val child = remember(key) { childOrCreate(key).node }
                DisposableEffect(key) {
                    composed.add(key)
                    onDispose {
                        composed.remove(key)
                        model.onTransitionFinished(key)
                    }
                }
                CompositionLocalProvider(
                    LocalNodeTargetVisibility provides (key == active),
                    LocalActiveStack provides (visible && key == active),
                    LocalBackCompletion provides completion,
                ) {
                    child.Compose()
                }
            })
        }
    }
    val decorators = listOfNotNull(rememberSaveableStateHolderNavEntryDecorator<String>(), activityBack?.decorator)
    val decorated = rememberDecoratedNavEntries(entries, decorators)
    val scenes = rememberSceneState(decorated, sceneStrategies = listOf(SinglePaneSceneStrategy()), onBack = onBack)
    val events = rememberNavigationEventState(scenes)
    val completeBack = { completion?.action?.invoke() ?: onBack() }
    val matches = keys.size > 1 && crossActivityBack?.invoke(keys.last().navTarget, keys[keys.lastIndex - 1].navTarget) == true
    // A room route can also show a space, a preview or a loading screen. Only the conversation
    // registers an exit action with this display. A nested pop has its own completion.
    val useActivityBack = matches && canGoBack && completion?.action != null
    NavigationBackHandler(
        state = events,
        isBackEnabled = canGoBack && entries.size > 1 && !useActivityBack,
        onBackCompleted = completeBack,
    )
    val previewEvents = if (matches && activityBack != null) {
        key(active) { activityBack.previewEvents(scenes, useActivityBack, completeBack) }
    } else {
        null
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    NavDisplay(
        sceneState = scenes,
        navigationEventState = if (useActivityBack && previewEvents != null) previewEvents else events,
        modifier = modifier,
        transitionSpec = {
            slideInHorizontally(tween(260)) { direction * it } togetherWith
                (slideOutHorizontally(tween(260)) { -direction * it / 4 } + fadeOut(tween(260), targetAlpha = 0.84f))
        },
        popTransitionSpec = {
            if (activityBack?.gesture?.closing == initialState.key && activityBack.gesture?.entering == targetState.key) {
                EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
            } else {
                pageReturn(direction, interactive = false)
            }
        },
        predictivePopTransitionSpec = { edge ->
            val fromEdge = when (edge) {
                NavigationEvent.EDGE_LEFT -> 1
                NavigationEvent.EDGE_RIGHT -> -1
                else -> direction
            }
            if (useActivityBack) {
                EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
            } else {
                pageReturn(fromEdge, interactive = true)
            }
        },
    )
}

// Seek linearly during a gesture so the foreground page tracks the finger. NavDisplay
// keeps it above the returning page, which travels a shorter distance underneath.
private fun pageReturn(direction: Int, interactive: Boolean): ContentTransform {
    val slide = if (interactive) tween<IntOffset>(240, easing = LinearEasing) else tween(240)
    return (slideInHorizontally(slide) { -direction * it / 4 } + fadeIn(tween(240), initialAlpha = 0.84f)) togetherWith
        slideOutHorizontally(slide) { direction * it }
}
