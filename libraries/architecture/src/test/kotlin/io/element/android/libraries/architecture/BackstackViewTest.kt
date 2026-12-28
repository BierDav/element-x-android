/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.libraries.architecture

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.lifecycle.Lifecycle
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.node.node
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.activeElement
import com.bumble.appyx.navmodel.backstack.operation.pop
import com.bumble.appyx.navmodel.backstack.operation.push
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.architecture.overlay.operation.show
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

class BackstackViewTest : RobolectricTest() {
    private class Flow(val exitRoom: (() -> Unit)? = null) : BaseFlowNode<String>(BackStack("Chats", null), BuildContext.root(null), emptyList()) {
        override fun resolve(navTarget: String, buildContext: BuildContext): Node {
            if (navTarget != "Room") return node(buildContext) { Text(navTarget, Modifier.fillMaxSize()) }
            // The chat is the only destination of an inner flow. The outer flow owns the pop.
            return object : BaseFlowNode<String>(BackStack("Timeline", null), buildContext, emptyList()) {
                override fun resolve(navTarget: String, buildContext: BuildContext): Node = node(buildContext) {
                    if (exitRoom != null) {
                        OnBackNavigation {
                            exitRoom()
                            this@Flow.backstack.pop()
                        }
                    }
                    Text("Room", Modifier.fillMaxSize())
                }

                @Composable
                override fun View(modifier: Modifier) = BackstackView(modifier)
            }
        }

        @Composable
        override fun View(modifier: Modifier) = BackstackWithOverlayBox(modifier)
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
        assertThat(onNodeWithText("Room").fetchSemanticsNode().positionInRoot.x).isLessThan(0f)
        runOnIdle { dispatcher.onBackPressed() }
        onNodeWithText("Chats").assertIsDisplayed()
        onNodeWithText("Room").assertDoesNotExist()
        runOnIdle {
            assertThat(exits).isEqualTo(1)
            assertThat(flow.children.value.keys.map { it.navTarget }).containsExactly("Chats")
            flow.updateLifecycleState(Lifecycle.State.DESTROYED)
        }
    }
}
