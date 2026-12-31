/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.atomic.atoms.CounterAtom
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonPlurals
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.launch
import kotlin.math.abs

private val swipeThreshold = 56.dp
private val slideDistance = 64.dp

/** The top level spaces as tabs, like the folders of Telegram. */
@Composable
fun SpaceTabsView(
    state: SpaceFiltersState,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = state.tabs.indexOfFirst { it.isSelected }
    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        modifier = modifier.fillMaxWidth(),
        containerColor = ElementTheme.colors.bgCanvasDefault,
        edgePadding = 4.dp,
        minTabWidth = 0.dp,
        indicator = {
            // No tab is selected when the parent of the selected space is unknown
            if (selectedIndex >= 0) {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = true),
                    width = Dp.Unspecified,
                    color = ElementTheme.colors.textActionAccent,
                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                )
            }
        },
        divider = {},
    ) {
        state.tabs.forEach { tab ->
            SpaceTabItem(tab = tab, onClick = { state.selectTab(tab) })
        }
    }
}

@Composable
private fun SpaceTabItem(
    tab: SpaceTab,
    onClick: () -> Unit,
) {
    Tab(
        selected = tab.isSelected,
        onClick = onClick,
        selectedContentColor = ElementTheme.colors.textActionAccent,
        unselectedContentColor = ElementTheme.colors.textSecondary,
    ) {
        Row(
            // The indicator is as wide as the content only with this horizontal padding
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tab.filter?.spaceRoom?.displayName ?: stringResource(CommonStrings.screen_chat_wallpaper_category_all),
                modifier = Modifier.widthIn(max = 200.dp),
                style = ElementTheme.typography.fontBodyMdMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tab.unreadCount > 0) {
                val description = pluralStringResource(CommonPlurals.a11y_unread_chats, tab.unreadCount, tab.unreadCount)
                CounterAtom(
                    count = tab.unreadCount,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                    containerColor = if (tab.isSelected) ElementTheme.colors.iconAccentPrimary else ElementTheme.colors.iconSecondary,
                    textStyle = ElementTheme.typography.fontBodyXsMedium,
                )
            }
        }
    }
}

/**
 * Goes to the next or previous tab when the chats are swiped horizontally, and lets them slide in when the tab changes.
 * [onTabChange] is called when another space, or all the chats, got selected in any way.
 */
@Composable
fun Modifier.swipeSpaceTabs(
    state: SpaceFiltersState,
    isEnabled: Boolean,
    onTabChange: () -> Unit,
): Modifier {
    val coroutineScope = rememberCoroutineScope()
    val latestState by rememberUpdatedState(state)
    val offset = remember { Animatable(0f) }
    val slidePx = with(LocalDensity.current) { slideDistance.toPx() }
    // The direction in which the finger moves to get to the next tab
    val nextSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1 else -1
    val canSwipe = isEnabled && state.tabs.isNotEmpty()

    val selectedSpaceId = state.selectedFilter()?.spaceRoom?.roomId
    var shownSpaceId by remember { mutableStateOf(selectedSpaceId) }
    LaunchedEffect(selectedSpaceId, canSwipe) {
        if (selectedSpaceId != shownSpaceId) {
            val from = state.tabs.indexOfFirst { it.filter?.spaceRoom?.roomId == shownSpaceId }
            val to = state.tabs.indexOfFirst { it.filter?.spaceRoom?.roomId == selectedSpaceId }
            shownSpaceId = selectedSpaceId
            onTabChange()
            if (from >= 0 && to >= 0) {
                offset.snapTo(if (to > from) -nextSign * slidePx else nextSign * slidePx)
            }
        }
        offset.animateTo(0f)
    }

    // The gesture comes before the layer, or the finger would be measured against the moving chats
    return pointerInput(canSwipe, nextSign) {
        if (!canSwipe) return@pointerInput
        var dragged = 0f

        fun targetTab(): SpaceTab? {
            val selectedIndex = latestState.tabs.indexOfFirst { it.isSelected }.takeIf { it >= 0 } ?: return null
            return latestState.tabs.getOrNull(selectedIndex + if (dragged * nextSign > 0) 1 else -1)
        }

        fun settle() {
            coroutineScope.launch { offset.animateTo(0f) }
        }
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                if (abs(dragged) > swipeThreshold.toPx()) targetTab()?.let { latestState.selectTab(it) }
                settle()
            },
            // The system cancels the drag when it turns out to be its back gesture
            onDragCancel = ::settle,
        ) { change, amount ->
            change.consume()
            dragged += amount
            // Resist where there is no other tab
            val position = if (targetTab() == null) dragged / 4 else dragged
            coroutineScope.launch { offset.snapTo(position) }
        }
    }.graphicsLayer { translationX = offset.value }
}

@PreviewsDayNight
@Composable
internal fun SpaceTabsViewPreview() = ElementPreview {
    Column {
        SpaceTabsView(state = anUnselectedSpaceFiltersState(tabs = aSpaceTabList()))
        SpaceTabsView(state = aSelectedSpaceFiltersState(tabs = aSpaceTabList(selectedIndex = 1)))
        SpaceTabsView(state = aSelectedSpaceFiltersState(tabs = aSpaceTabList(selectedIndex = null)))
    }
}
