/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.roomdetails.impl

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import io.element.android.annotations.ContributesNode
import io.element.android.libraries.architecture.callback
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.SearchField
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.di.RoomScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.search.MessageSearch
import io.element.android.libraries.matrix.api.search.MessageSearchPaginationState
import io.element.android.libraries.matrix.api.timeline.item.event.MessageContent
import io.element.android.libraries.matrix.api.timeline.item.event.getDisambiguatedDisplayName
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.delay

@ContributesNode(RoomScope::class)
@AssistedInject
class RoomSearchNode(
    @Assisted buildContext: BuildContext,
    @Assisted plugins: List<Plugin>,
    private val room: JoinedRoom,
    private val client: MatrixClient,
) : Node(buildContext, plugins = plugins) {
    interface Callback : Plugin {
        fun viewInTimeline(eventId: EventId)
    }

    private val callback: Callback = callback()

    @Composable
    override fun View(modifier: Modifier) {
        val scope = rememberCoroutineScope()
        val search = remember {
            if (client.isMessageSearchAvailable) client.messageSearchService.createMessageSearch(scope, room.roomId) else null
        }
        RoomSearchView(search, ::navigateUp, callback::viewInTimeline, modifier)
    }
}

@Composable
internal fun RoomSearchView(search: MessageSearch?, goBack: () -> Unit, select: (EventId) -> Unit, modifier: Modifier = Modifier) {
    val field = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = { BackButton(onClick = goBack) },
                title = {
                    val title = stringResource(CommonStrings.action_search)
                    if (search == null) Text(title) else SearchField(field, Modifier.focusRequester(focus), placeholder = title)
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            if (search == null) {
                Text(stringResource(R.string.screen_room_search_disabled), Modifier.padding(16.dp))
                return@Column
            }
            LaunchedEffect(focus) { focus.requestFocus() }
            val query = field.text.toString().trim()
            val results by search.results.collectAsState()
            val page by search.paginationState.collectAsState()
            var submitted by remember(query) { mutableStateOf(false) }
            var failed by remember(query) { mutableStateOf(false) }
            var loadingMore by remember(query) { mutableStateOf(false) }
            var pageFailed by remember(query) { mutableStateOf(false) }
            if (loadingMore) {
                LaunchedEffect(query) {
                    pageFailed = search.paginate().isFailure
                    loadingMore = false
                }
            }
            LaunchedEffect(query) {
                if (query.isBlank()) return@LaunchedEffect
                delay(200)
                failed = search.setQuery(query).isFailure
                submitted = true
            }
            if (query.isBlank()) return@Column
            LazyColumn {
                if (submitted && !failed) {
                    items(results) { match ->
                        ListItem(
                            content = { Text(match.senderProfile.getDisambiguatedDisplayName(match.senderId), maxLines = 1) },
                            supportingContent = {
                                Text(
                                    text = (match.content as? MessageContent)?.body ?: stringResource(CommonStrings.common_message),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = { select(match.eventId) },
                        )
                    }
                }
                item {
                    when {
                        failed -> Text(stringResource(CommonStrings.common_error), Modifier.padding(16.dp))
                        !submitted || loadingMore || page == MessageSearchPaginationState.Loading ->
                            Text(stringResource(CommonStrings.common_loading_more), Modifier.padding(16.dp))
                        // The SDK searches all rooms before filtering. Even an empty page can have a next page.
                        pageFailed || page == MessageSearchPaginationState.Idle(endReached = false) -> ListItem(
                            content = { Text(stringResource(if (pageFailed) CommonStrings.action_retry else CommonStrings.action_load_more)) },
                            onClick = { loadingMore = true },
                        )
                        results.isEmpty() -> Text(stringResource(CommonStrings.common_no_results), Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun RoomSearchDisabledPreview() = ElementPreview {
    RoomSearchView(search = null, goBack = {}, select = {})
}
