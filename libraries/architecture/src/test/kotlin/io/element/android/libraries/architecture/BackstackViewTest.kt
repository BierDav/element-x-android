/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.libraries.architecture

import android.view.VelocityTracker
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.navigationevent.NavigationEvent
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.node.node
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.activeElement
import com.bumble.appyx.navmodel.backstack.operation.newRoot
import com.bumble.appyx.navmodel.backstack.operation.pop
import com.bumble.appyx.navmodel.backstack.operation.push
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.architecture.overlay.operation.show
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.annotation.GraphicsMode

class BackstackViewTest : RobolectricTest() {
    private class Flow(
        val autoPop: Boolean = true,
        val onTap: (String) -> Unit = {},
        root: String = "Chats",
        val exitRoom: (() -> Unit)? = null,
    ) : BaseFlowNode<String>(BackStack(root, null), BuildContext.root(null), emptyList()) {
        lateinit var room: BaseFlowNode<String>

        override fun resolve(navTarget: String, buildContext: BuildContext): Node {
            if (navTarget != "Room") {
                val color = if (navTarget == "Search") Color.Blue else Color.Red
                return node(buildContext) { Text(navTarget, Modifier.fillMaxSize().background(color).clickable { onTap(navTarget) }) }
            }
            // The chat is the only destination of an inner flow. The outer flow owns the pop.
            return object : BaseFlowNode<String>(BackStack("Timeline", null), buildContext, emptyList()) {
                override fun resolve(navTarget: String, buildContext: BuildContext): Node = node(buildContext) {
                    if (navTarget == "Timeline" && exitRoom != null) {
                        OnBackNavigation {
                            exitRoom()
                            if (autoPop) this@Flow.backstack.pop()
                        }
                    }
                    Text(if (navTarget == "Timeline") "Room" else navTarget, Modifier.fillMaxSize().clickable { onTap(navTarget) })
                }

                @Composable
                override fun View(modifier: Modifier) = BackstackView(modifier)
            }.also { room = it }
        }

        @Composable
        override fun View(modifier: Modifier) {
            Box(modifier) {
                BackstackView(isPlaceholder = { it == "Placeholder" })
                OverlayView()
            }
        }
    }

    @Test
    fun `opening a page uses the short activity offset and the two pages move together`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow().apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        onNodeWithText("Chats").assertIsDisplayed()
        mainClock.autoAdvance = false
        runOnUiThread { flow.backstack.push("Search") }
        mainClock.advanceTimeBy(80)
        val start = onNodeWithText("Chats").fetchSemanticsNode().positionInRoot.x
        val end = onNodeWithText("Search").fetchSemanticsNode().positionInRoot.x
        assertThat(start).isLessThan(0f)
        assertThat(end).isGreaterThan(0f)
        assertThat(end - start).isWithin(2f).of(96f * density.density)
        mainClock.advanceTimeBy(240)
        onNodeWithText("Chats").assertExists()
        mainClock.autoAdvance = true
        onNodeWithText("Chats").assertDoesNotExist()
        onNodeWithText("Search").assertIsDisplayed()
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a page that opens covers the edge it slides away from, and the page below the other one`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow().apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        onNodeWithText("Chats").assertIsDisplayed()
        mainClock.autoAdvance = false
        runOnUiThread { flow.backstack.push("Search") }
        // The gap is widest during the fade, so the edge fades in with the page.
        mainClock.advanceTimeBy(96)
        val fading = onRoot().captureToImage().toPixelMap()
        val page = fading[fading.width / 2, fading.height / 2]
        assertThat(page.blue).isGreaterThan(0.1f)
        assertThat(fading[1, fading.height / 2].blue).isWithin(0.02f).of(page.blue)
        // The fade is over, and the slide is not.
        mainClock.advanceTimeBy(80)
        assertThat(onNodeWithText("Search").fetchSemanticsNode().positionInRoot.x).isGreaterThan(4f)
        val opening = onRoot().captureToImage().toPixelMap()
        assertThat(opening[1, opening.height / 2]).isEqualTo(Color.Blue)
        mainClock.autoAdvance = true
        waitForIdle()
        mainClock.autoAdvance = false
        runOnUiThread { flow.backstack.pop() }
        mainClock.advanceTimeBy(160)
        assertThat(onNodeWithText("Chats").fetchSemanticsNode().positionInRoot.x).isLessThan(-4f)
        val closing = onRoot().captureToImage().toPixelMap()
        assertThat(closing[closing.width - 2, closing.height / 2]).isEqualTo(Color.Red)
        mainClock.autoAdvance = true
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a page that opens while a back gesture settles covers its edge as well`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow().apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        runOnIdle { flow.backstack.push("Room") }
        onNodeWithText("Room").assertIsDisplayed()
        val dispatcher = activity!!.onBackPressedDispatcher
        runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 0f, 0.6f, BackEventCompat.EDGE_LEFT))
        }
        mainClock.autoAdvance = false
        runOnUiThread { dispatcher.onBackPressed() }
        mainClock.advanceTimeBy(208)
        runOnUiThread { flow.backstack.push("Search") }
        mainClock.advanceTimeBy(176)
        assertThat(onNodeWithText("Search").fetchSemanticsNode().positionInRoot.x).isGreaterThan(4f)
        val opening = onRoot().captureToImage().toPixelMap()
        assertThat(opening[1, opening.height / 2]).isEqualTo(Color.Blue)
        mainClock.autoAdvance = true
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `the page that replaces a placeholder does not slide`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow(root = "Placeholder").apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        onNodeWithText("Placeholder").assertIsDisplayed()
        mainClock.autoAdvance = false
        runOnUiThread { flow.backstack.newRoot("Chats") }
        mainClock.advanceTimeBy(80)
        assertThat(onNodeWithText("Chats").fetchSemanticsNode().positionInRoot.x).isEqualTo(0f)
        assertThat(onNodeWithText("Placeholder").fetchSemanticsNode().positionInRoot.x).isEqualTo(0f)
        mainClock.advanceTimeBy(160)
        onNodeWithText("Placeholder").assertDoesNotExist()
        // The next step of a flow is a page, so it slides although it replaces the one before.
        runOnUiThread { flow.backstack.newRoot("Search") }
        mainClock.advanceTimeBy(80)
        assertThat(onNodeWithText("Search").fetchSemanticsNode().positionInRoot.x).isGreaterThan(0f)
        mainClock.autoAdvance = true
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `back closes an overlay before popping its screen`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow().apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        runOnIdle { flow.backstack.push("Room") }
        onNodeWithText("Room").assertIsDisplayed()
        runOnIdle { flow.overlay.show("Details") }
        onNodeWithText("Details").assertIsDisplayed()
        runOnIdle { activity!!.onBackPressedDispatcher.onBackPressed() }
        onNodeWithText("Details").assertDoesNotExist()
        onNodeWithText("Room").assertIsDisplayed()
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `predictive back reveals the previous entry, cancels and then pops exactly once`() = runAndroidComposeUiTest<ComponentActivity> {
        var exits = 0
        val flow = runOnUiThread {
            Flow { exits++ }.apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        onNodeWithText("Chats").assertIsDisplayed()
        runOnIdle { flow.backstack.push("Room") }
        onNodeWithText("Room").assertIsDisplayed()
        onNodeWithText("Chats").assertDoesNotExist()
        val dispatcher = activity!!.onBackPressedDispatcher
        fun startGesture(edge: Int) = runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, edge))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 0f, 0.6f, edge))
        }
        startGesture(BackEventCompat.EDGE_LEFT)
        onNodeWithText("Chats").assertExists()
        assertThat(onNodeWithText("Room").fetchSemanticsNode().positionInRoot.x).isGreaterThan(0f)
        assertThat(onNodeWithText("Chats").fetchSemanticsNode().positionInRoot.x).isLessThan(0f)
        runOnIdle { dispatcher.dispatchOnBackCancelled() }
        onNodeWithText("Room").assertIsDisplayed()
        onNodeWithText("Chats").assertDoesNotExist()
        runOnIdle {
            assertThat(flow.backstack.activeElement).isEqualTo("Room")
            assertThat(exits).isEqualTo(0)
        }
        startGesture(BackEventCompat.EDGE_RIGHT)
        assertThat(onNodeWithText("Room").fetchSemanticsNode().positionInRoot.x).isGreaterThan(0f)
        runOnIdle { dispatcher.onBackPressed() }
        onNodeWithText("Chats").assertIsDisplayed()
        onNodeWithText("Room").assertDoesNotExist()
        runOnIdle {
            assertThat(exits).isEqualTo(1)
            assertThat(flow.children.value.keys.map { it.navTarget }).containsExactly("Chats")
            flow.updateLifecycleState(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    fun `activity back tracks both physical edges in RTL and waits for a single exit before settling`() = runAndroidComposeUiTest<ComponentActivity> {
        var exits = 0
        val flow = runOnUiThread {
            Flow(autoPop = false) { exits++ }.apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { flow.Compose() } }
        runOnIdle { flow.backstack.push("Room") }
        val room = onNodeWithText("Room")
        val chats = onNodeWithText("Chats")
        val bounds = room.fetchSemanticsNode().size
        val dispatcher = activity!!.onBackPressedDispatcher
        fun swipe(edge: Int) = runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 20f, 0f, edge, frameTimeMillis = 100L))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 20f + bounds.height / 2f, 1f, edge, frameTimeMillis = 1100L))
        }
        swipe(BackEventCompat.EDGE_LEFT)
        val margin = 8f * density.density
        assertThat(room.fetchSemanticsNode().positionInRoot.x).isWithin(1f).of(bounds.width * 0.15f - margin)
        assertThat(room.fetchSemanticsNode().positionInRoot.y).isWithin(1f).of(bounds.height * 0.15f - margin)
        val chatsX = chats.fetchSemanticsNode().positionInRoot.x
        assertThat(chatsX).isLessThan(0f)
        runOnIdle { dispatcher.dispatchOnBackCancelled() }
        chats.assertDoesNotExist()
        assertThat(room.fetchSemanticsNode().positionInRoot.x).isEqualTo(0f)
        assertThat(exits).isEqualTo(0)

        swipe(BackEventCompat.EDGE_RIGHT)
        assertThat(room.fetchSemanticsNode().positionInRoot.x).isWithin(1f).of(bounds.width * 0.075f)
        assertThat(chats.fetchSemanticsNode().positionInRoot.x).isWithin(1f).of(chatsX)
        runOnIdle { dispatcher.onBackPressed() }
        runOnIdle { dispatcher.onBackPressed() }
        assertThat(exits).isEqualTo(1)
        assertThat(chats.fetchSemanticsNode().positionInRoot.x).isWithin(1f).of(chatsX)
        mainClock.autoAdvance = false
        runOnUiThread { flow.backstack.pop() }
        mainClock.advanceTimeBy(64)
        assertThat(room.fetchSemanticsNode().positionInRoot.x).isWithin(4f).of(bounds.width * 0.075f)
        mainClock.advanceTimeBy(136)
        room.assertExists()
        val settling = chats.fetchSemanticsNode().positionInRoot.x
        assertThat(settling).isGreaterThan(chatsX)
        assertThat(settling).isLessThan(0f)
        mainClock.autoAdvance = true
        room.assertDoesNotExist()
        assertThat(chats.fetchSemanticsNode().positionInRoot.x).isEqualTo(0f)
        runOnIdle {
            assertThat(exits).isEqualTo(1)
            assertThat(flow.children.value.keys.map { it.navTarget }).containsExactly("Chats")
            flow.updateLifecycleState(Lifecycle.State.DESTROYED)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `transparent chat padding stays opaque over the scrim`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow {}.apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { MaterialTheme(colorScheme = lightColorScheme(background = Color.White)) { flow.Compose() } }
        runOnIdle { flow.backstack.push("Room") }
        val dispatcher = activity!!.onBackPressedDispatcher
        runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 0f, 1f, BackEventCompat.EDGE_LEFT))
        }
        val image = onRoot().captureToImage().toPixelMap()
        assertThat(image[image.width / 2, image.height / 2]).isEqualTo(Color.White)
        assertThat(image[image.width / 32, image.height / 2].red).isLessThan(0.95f)
        runOnIdle { dispatcher.dispatchOnBackCancelled() }
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `the faded conversation cannot intercept taps after a back gesture`() = checkTapsAfterBack(gesture = true)

    @Test
    fun `the faded conversation cannot intercept taps after the back button`() = checkTapsAfterBack(gesture = false)

    private fun checkTapsAfterBack(gesture: Boolean) = runAndroidComposeUiTest<ComponentActivity> {
        val taps = mutableListOf<String>()
        val flow = runOnUiThread {
            Flow(onTap = { taps.add(it) }) {}.apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        runOnIdle { flow.backstack.push("Room") }
        onNodeWithText("Room").assertIsDisplayed()
        onNodeWithText("Chats").assertDoesNotExist()
        val dispatcher = activity!!.onBackPressedDispatcher
        if (gesture) {
            runOnIdle {
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 0f, 0.6f, BackEventCompat.EDGE_LEFT))
            }
        }
        mainClock.autoAdvance = false
        runOnUiThread { dispatcher.onBackPressed() }
        mainClock.advanceTimeBy(208)
        if (gesture) onNodeWithText("Room").assertExists()
        assertThat(onNodeWithText("Chats").fetchSemanticsNode().positionInRoot.x).isLessThan(0f)
        onRoot().performTouchInput { click() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertThat(taps).containsExactly("Chats")
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `nested details and rooms opened from other pages use the same back gesture`() = runAndroidComposeUiTest<ComponentActivity> {
        var exits = 0
        val flow = runOnUiThread {
            Flow { exits++ }.apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        val dispatcher = activity!!.onBackPressedDispatcher
        fun checkGesture(page: String, previous: String) {
            runOnIdle {
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_RIGHT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 50f, 0.6f, BackEventCompat.EDGE_RIGHT))
            }
            assertThat(onNodeWithText(page).fetchSemanticsNode().positionInRoot.x).isGreaterThan(0f)
            assertThat(onNodeWithText(previous).fetchSemanticsNode().positionInRoot.x).isLessThan(0f)
            runOnIdle { dispatcher.onBackPressed() }
            onNodeWithText(page).assertDoesNotExist()
        }
        runOnIdle { flow.backstack.push("Room") }
        runOnIdle { flow.room.backstack.push("Details") }
        checkGesture("Details", "Room")
        assertThat(exits).isEqualTo(0)
        runOnIdle { flow.backstack.pop() }
        runOnIdle { flow.backstack.push("Search") }
        runOnIdle { flow.backstack.push("Room") }
        checkGesture("Room", "Search")
        assertThat(exits).isEqualTo(1)
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `routes without a conversation exit handler use the same back gesture`() = runAndroidComposeUiTest<ComponentActivity> {
        val flow = runOnUiThread {
            Flow().apply {
                onBuilt()
                updateLifecycleState(Lifecycle.State.RESUMED)
            }
        }
        setContent { flow.Compose() }
        runOnIdle { flow.backstack.push("Room") }
        val dispatcher = activity!!.onBackPressedDispatcher
        runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_RIGHT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 0f, 0.6f, BackEventCompat.EDGE_RIGHT))
        }
        assertThat(onNodeWithText("Room").fetchSemanticsNode().positionInRoot.x).isGreaterThan(0f)
        runOnIdle { dispatcher.onBackPressed() }
        onNodeWithText("Room").assertDoesNotExist()
        onNodeWithText("Chats").assertIsDisplayed()
        runOnIdle { flow.updateLifecycleState(Lifecycle.State.DESTROYED) }
    }

    @Test
    fun `activity back applies Shell easing, corner limit, offsets and post commit fade`() {
        val tracker = VelocityTracker.obtain()
        try {
            val motion = CrossActivityGesture("Room", "Chats", NavigationEvent(NavigationEvent.EDGE_LEFT, touchY = 500f))
            motion.update(NavigationEvent(NavigationEvent.EDGE_LEFT, progress = 0.5f, touchY = 250f), tracker)
            fun frame(closing: Boolean, width: Float = 400f, time: Float = 0f) = motion.frame(
                closing = closing,
                width = width,
                height = 1000f,
                radius = 50f,
                density = Density(1f),
                time = time,
            )
            // At half progress the (0.1, 0.1, 0, 1) cubic is about 0.895. A 250 px
            // upward drag uses 75% of the remaining vertical inset after the 8 dp margin.
            val room = frame(closing = true)
            assertThat(room.scale).isWithin(0.001f).of(0.8658f)
            assertThat(room.x).isWithin(0.1f).of(19.69f)
            assertThat(room.y).isWithin(0.2f).of(-44.34f)
            assertThat(room.alpha).isEqualTo(1f)
            val chats = frame(closing = false)
            assertThat(chats.y).isEqualTo(room.y)
            assertThat(chats.scale).isWithin(0.001f).of(room.scale * 0.9f)
            assertThat(chats.x).isEqualTo(-96f)
            assertThat(frame(closing = false, width = 1000f).x).isWithin(0.01f).of(-135f)

            // ValueAnimator eases the clock before applying the 5x alpha fade.
            assertThat(frame(closing = true, time = 0.2f).alpha).isWithin(0.001f).of(0.5225f)
            assertThat(frame(closing = true, time = 0.3f).alpha).isEqualTo(0f)
            assertThat(frame(closing = true, time = 1f).x).isWithin(0.1f).of(142.54f)
            assertThat(frame(closing = false, time = 1f)).isEqualTo(BackFrame(0f, 0f, 1f, 1f))
        } finally {
            tracker.recycle()
        }
    }

    @Test
    fun `a quick release near zero still gives both pages the default fling and returns to full scale`() {
        val tracker = VelocityTracker.obtain()
        try {
            val start = NavigationEvent(NavigationEvent.EDGE_LEFT)
            val motion = CrossActivityGesture("Room", "Chats", start)
            motion.update(start, tracker)
            motion.commit(tracker)
            fun scale(closing: Boolean, time: Float) = motion.frame(closing, 400f, 1000f, 0f, Density(1f), time).scale
            // An initial spring velocity of -120, stiffness 200 and damping ratio 0.75
            // brings the closing scale down to roughly 0.962 after 90 ms.
            assertThat(scale(closing = true, time = 0.2f)).isWithin(0.002f).of(0.962f)
            assertThat(scale(closing = false, time = 0.2f)).isLessThan(0.95f)
            assertThat(scale(closing = true, time = 1f)).isEqualTo(1f)
            assertThat(scale(closing = false, time = 1f)).isEqualTo(1f)
        } finally {
            tracker.recycle()
        }
    }
}
