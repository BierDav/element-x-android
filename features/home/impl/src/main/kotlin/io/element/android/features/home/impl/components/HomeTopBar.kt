/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.element.android.appconfig.RoomListConfig
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.impl.HomeNavigationBarItem
import io.element.android.features.home.impl.R
import io.element.android.features.home.impl.filters.RoomListFiltersState
import io.element.android.features.home.impl.filters.RoomListFiltersView
import io.element.android.features.home.impl.filters.aRoomListFiltersState
import io.element.android.features.home.impl.spacefilters.SpaceFiltersEvent
import io.element.android.features.home.impl.spacefilters.SpaceFiltersState
import io.element.android.features.home.impl.spacefilters.SpaceTabsView
import io.element.android.features.home.impl.spacefilters.aSelectedSpaceFiltersState
import io.element.android.features.home.impl.spacefilters.aSpaceTabList
import io.element.android.features.home.impl.spacefilters.anUnselectedSpaceFiltersState
import io.element.android.features.home.impl.spacefilters.selectedFilter
import io.element.android.libraries.designsystem.atomic.atoms.RedIndicatorAtom
import io.element.android.libraries.designsystem.components.TopAppBarScrollBehaviorLayout
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.preview.USER_NAME_ALICE
import io.element.android.libraries.designsystem.text.AdaptativeTitle
import io.element.android.libraries.designsystem.theme.components.DropdownMenu
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.designsystem.theme.searchBarBackground
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.user.DisplayedStatus
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.api.user.UserStatus
import io.element.android.libraries.matrix.ui.components.aMatrixUser
import io.element.android.libraries.matrix.ui.components.aMatrixUserList
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.filter

@Composable
fun HomeTopBar(
    selectedNavigationItem: HomeNavigationBarItem,
    currentUserAndNeighbors: ImmutableList<MatrixUser>,
    showAvatarIndicator: Boolean,
    areSearchResultsDisplayed: Boolean,
    onToggleSearch: () -> Unit,
    onMenuActionClick: (RoomListMenuAction) -> Unit,
    onOpenSettings: () -> Unit,
    onAccountSwitch: (SessionId) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    canReportBug: Boolean,
    displayFilters: Boolean,
    filtersState: RoomListFiltersState,
    spaceFiltersState: SpaceFiltersState,
    isViewingArchived: Boolean = false,
    onExitArchivedView: () -> Unit = {},
    onOpenArchivedView: () -> Unit = {},
    onEditNameSuffix: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val nestedSpace = spaceFiltersState.selectedFilter()?.takeIf { it.level > 0 }
    val showArchivedHeader = isViewingArchived && selectedNavigationItem == HomeNavigationBarItem.Chats
    Column(modifier) {
        TopAppBar(
            modifier = Modifier
                .statusBarsPadding()
                .padding(contentPadding),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = ElementTheme.colors.bgCanvasDefault,
                scrolledContainerColor = ElementTheme.colors.bgCanvasDefault,
            ),
            title = {
                val style = ElementTheme.typography.fontHeadingMdBold.copy(
                    // The start page carries the color of the brand, which would be too dim on a dark background
                    color = if (!showArchivedHeader && selectedNavigationItem == HomeNavigationBarItem.Chats && ElementTheme.isLightTheme) {
                        ElementTheme.colors.textActionAccent
                    } else {
                        ElementTheme.colors.textPrimary
                    }
                )
                AdaptativeTitle(
                    title = when {
                        showArchivedHeader -> stringResource(CommonStrings.common_archived)
                        // A nested space has no tab with its name
                        selectedNavigationItem == HomeNavigationBarItem.Chats && nestedSpace != null -> nestedSpace.spaceRoom.displayName
                        else -> stringResource(selectedNavigationItem.labelRes)
                    },
                    style = style,
                    twoLinesStyle = ElementTheme.typography.fontHeadingSmMedium,
                )
            },
            navigationIcon = {
                if (showArchivedHeader) {
                    BackButton(onClick = onExitArchivedView)
                } else {
                    NavigationIcon(
                        currentUserAndNeighbors = currentUserAndNeighbors,
                        showAvatarIndicator = showAvatarIndicator,
                        onAccountSwitch = onAccountSwitch,
                        onClick = onOpenSettings,
                    )
                }
            },
            actions = {
                if (!showArchivedHeader) {
                    if (selectedNavigationItem == HomeNavigationBarItem.Chats) {
                        IconButton(onClick = onOpenArchivedView) {
                            Icon(
                                resourceId = R.drawable.ic_archive,
                                contentDescription = stringResource(CommonStrings.common_archived),
                            )
                        }
                    }
                    RoomListMenuItems(
                        showChatActions = selectedNavigationItem == HomeNavigationBarItem.Chats,
                        onEditNameSuffix = onEditNameSuffix,
                        onMenuActionClick = onMenuActionClick,
                        canReportBug = canReportBug,
                        spaceFiltersState = spaceFiltersState,
                    )
                }
            },
            // We want a 16dp left padding for the navigationIcon :
            // 4dp from default TopAppBarHorizontalPadding
            // 8dp from AccountIcon default padding (48dp touch target around 32dp avatar)
            // 4dp extra padding using left insets
            windowInsets = WindowInsets(left = 4.dp),
        )
        if (selectedNavigationItem == HomeNavigationBarItem.Chats && !showArchivedHeader && !areSearchResultsDisplayed) {
            val hasTabs = spaceFiltersState.tabs.isNotEmpty()
            Row(
                modifier = Modifier
                    .padding(contentPadding)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = if (hasTabs) 4.dp else 12.dp)
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(ElementTheme.colors.searchBarBackground)
                    .clickable(role = Role.Button, onClick = onToggleSearch)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(CompoundIcons.Search(), contentDescription = null, tint = ElementTheme.colors.iconSecondary)
                Text(
                    text = stringResource(CommonStrings.action_search),
                    modifier = Modifier.padding(start = 8.dp),
                    color = ElementTheme.colors.textSecondary,
                    style = ElementTheme.typography.fontBodyLgRegular,
                )
            }
            if (hasTabs) {
                SpaceTabsView(
                    state = spaceFiltersState,
                    modifier = Modifier.padding(contentPadding),
                )
            }
        }
        if (displayFilters && !showArchivedHeader && filtersState.filterSelectionStates.isNotEmpty()) {
            TopAppBarScrollBehaviorLayout(scrollBehavior = scrollBehavior) {
                RoomListFiltersView(
                    state = filtersState,
                    modifier = Modifier
                        .padding(top = if (spaceFiltersState.tabs.isNotEmpty()) 12.dp else 0.dp, bottom = 16.dp)
                        .padding(contentPadding)
                )
            }
        }
    }
}

@Composable
private fun RowScope.RoomListMenuItems(
    showChatActions: Boolean,
    onEditNameSuffix: () -> Unit,
    onMenuActionClick: (RoomListMenuAction) -> Unit,
    canReportBug: Boolean,
    spaceFiltersState: SpaceFiltersState,
) {
    if (showChatActions) {
        SpaceFilterButton(spaceFiltersState = spaceFiltersState)
    }
    var showMenu by remember { mutableStateOf(false) }
    IconButton(
        onClick = { showMenu = !showMenu }
    ) {
        Icon(
            imageVector = CompoundIcons.OverflowVertical(),
            contentDescription = stringResource(CommonStrings.action_open_context_menu),
        )
    }
    DropdownMenu(
        expanded = showMenu,
        onDismissRequest = { showMenu = false }
    ) {
        DropdownMenuItem(
            onClick = {
                showMenu = false
                onMenuActionClick(RoomListMenuAction.StartChat)
            },
            text = { Text(stringResource(id = CommonStrings.action_create_room)) },
            leadingIcon = {
                Icon(
                    imageVector = CompoundIcons.ChatNew(),
                    tint = ElementTheme.colors.iconSecondary,
                    contentDescription = null,
                )
            }
        )
        DropdownMenuItem(
            onClick = {
                showMenu = false
                onMenuActionClick(RoomListMenuAction.CreateSpace)
            },
            text = { Text(stringResource(id = CommonStrings.action_create_space)) },
            leadingIcon = {
                Icon(
                    imageVector = CompoundIcons.Space(),
                    tint = ElementTheme.colors.iconSecondary,
                    contentDescription = null,
                )
            }
        )
        if (showChatActions) {
            DropdownMenuItem(
                onClick = {
                    showMenu = false
                    onEditNameSuffix()
                },
                text = { Text(stringResource(CommonStrings.screen_chat_appearance_suffix)) },
                leadingIcon = { Icon(imageVector = CompoundIcons.Filter(), contentDescription = null, tint = ElementTheme.colors.iconSecondary) },
            )
        }
        if (RoomListConfig.HAS_DROP_DOWN_MENU && RoomListConfig.SHOW_INVITE_MENU_ITEM) {
            DropdownMenuItem(
                onClick = {
                    showMenu = false
                    onMenuActionClick(RoomListMenuAction.InviteFriends)
                },
                text = { Text(stringResource(id = CommonStrings.action_invite)) },
                leadingIcon = {
                    Icon(
                        imageVector = CompoundIcons.ShareAndroid(),
                        tint = ElementTheme.colors.iconSecondary,
                        contentDescription = null,
                    )
                }
            )
        }
        if (RoomListConfig.HAS_DROP_DOWN_MENU && RoomListConfig.SHOW_REPORT_PROBLEM_MENU_ITEM && canReportBug) {
            DropdownMenuItem(
                onClick = {
                    showMenu = false
                    onMenuActionClick(RoomListMenuAction.ReportBug)
                },
                text = { Text(stringResource(id = CommonStrings.common_report_a_problem)) },
                leadingIcon = {
                    Icon(
                        imageVector = CompoundIcons.ChatProblem(),
                        tint = ElementTheme.colors.iconSecondary,
                        contentDescription = null,
                    )
                }
            )
        }
    }
}

@Composable
private fun SpaceFilterButton(
    spaceFiltersState: SpaceFiltersState,
) {
    if (spaceFiltersState == SpaceFiltersState.Disabled) return

    // The top level spaces have a tab, which shows that they are selected
    val isSelected = spaceFiltersState is SpaceFiltersState.Selected && spaceFiltersState.selectedFilter.level > 0

    fun onClick() {
        when (spaceFiltersState) {
            is SpaceFiltersState.Unselected -> spaceFiltersState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)
            is SpaceFiltersState.Selected -> spaceFiltersState.eventSink(
                if (isSelected) SpaceFiltersEvent.Selected.ClearSelection else SpaceFiltersEvent.Unselected.ShowFilters
            )
            SpaceFiltersState.Disabled,
            is SpaceFiltersState.Selecting -> Unit
        }
    }

    IconButton(
        onClick = ::onClick,
        colors = if (isSelected) {
            IconButtonDefaults.iconButtonColors(
                containerColor = ElementTheme.colors.bgActionPrimaryRest,
                contentColor = ElementTheme.colors.iconOnSolidPrimary,
            )
        } else {
            IconButtonDefaults.iconButtonColors()
        },
    ) {
        Icon(
            imageVector = CompoundIcons.Filter(),
            contentDescription = stringResource(R.string.screen_roomlist_your_spaces),
        )
    }
}

@Composable
private fun NavigationIcon(
    currentUserAndNeighbors: ImmutableList<MatrixUser>,
    showAvatarIndicator: Boolean,
    onAccountSwitch: (SessionId) -> Unit,
    onClick: () -> Unit,
) {
    if (currentUserAndNeighbors.size == 1) {
        AccountIcon(
            matrixUser = currentUserAndNeighbors.single(),
            isCurrentAccount = true,
            showAvatarIndicator = showAvatarIndicator,
            onClick = onClick,
        )
    } else {
        // Render a vertical pager
        val pagerState = rememberPagerState(initialPage = 1) { currentUserAndNeighbors.size }
        // Listen to page changes and switch account if needed
        val latestOnAccountSwitch by rememberUpdatedState(onAccountSwitch)
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }
                // The current account is on page 1, so there is nothing to switch to
                .filter { page -> page != 1 }
                .collect { page ->
                    latestOnAccountSwitch(SessionId(currentUserAndNeighbors[page].userId.value))
                }
        }
        VerticalPager(
            state = pagerState,
            modifier = Modifier.height(48.dp),
        ) { page ->
            AccountIcon(
                matrixUser = currentUserAndNeighbors[page],
                isCurrentAccount = page == 1,
                showAvatarIndicator = page == 1 && showAvatarIndicator,
                onClick = if (page == 1) {
                    onClick
                } else {
                    {}
                },
            )
        }
    }
}

@Composable
private fun AccountIcon(
    matrixUser: MatrixUser,
    isCurrentAccount: Boolean,
    showAvatarIndicator: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val testTag = if (isCurrentAccount) Modifier.testTag(TestTags.homeScreenSettings) else Modifier
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .then(testTag)
            .clickable(
                interactionSource = interactionSource,
                onClick = onClick,
                // The ripple is rendered on the avatar only, see below.
                indication = null,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .indication(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = false),
                ),
            contentAlignment = Alignment.Center,
        ) {
            val avatarData by remember(matrixUser) {
                derivedStateOf {
                    matrixUser.getAvatarData(size = AvatarSize.CurrentUserTopBar)
                }
            }
            Avatar(
                avatarData = avatarData,
                avatarType = AvatarType.User,
                contentDescription = if (isCurrentAccount) {
                    if (showAvatarIndicator) {
                        stringResource(CommonStrings.a11y_settings_with_required_action)
                    } else {
                        stringResource(CommonStrings.common_settings)
                    }
                } else {
                    null
                },
            )
            if (showAvatarIndicator) {
                RedIndicatorAtom(
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Chats,
        currentUserAndNeighbors = persistentListOf(aMatrixUser(id = "@id:domain", displayName = USER_NAME_ALICE)),
        showAvatarIndicator = false,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = true,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = anUnselectedSpaceFiltersState(),
        onMenuActionClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarSpaceFiltersSelectedPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Chats,
        currentUserAndNeighbors = persistentListOf(aMatrixUser(id = "@id:domain", displayName = USER_NAME_ALICE)),
        showAvatarIndicator = false,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = true,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = aSelectedSpaceFiltersState(tabs = aSpaceTabList(selectedIndex = 1)),
        onMenuActionClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarSpacesPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Spaces,
        currentUserAndNeighbors = persistentListOf(aMatrixUser(id = "@id:domain", displayName = USER_NAME_ALICE)),
        showAvatarIndicator = false,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = false,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = anUnselectedSpaceFiltersState(),
        onMenuActionClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarWithIndicatorPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Chats,
        currentUserAndNeighbors = persistentListOf(aMatrixUser(id = "@id:domain", displayName = USER_NAME_ALICE)),
        showAvatarIndicator = true,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = true,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = anUnselectedSpaceFiltersState(),
        onMenuActionClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarWithStatusPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Chats,
        currentUserAndNeighbors = persistentListOf(
            aMatrixUser(
                id = "@id:domain",
                displayName = USER_NAME_ALICE,
                displayedStatus = DisplayedStatus.UserSet(UserStatus(emoji = "🌴", text = "Away")),
            )
        ),
        showAvatarIndicator = false,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = true,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = anUnselectedSpaceFiltersState(),
        onMenuActionClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun HomeTopBarMultiAccountPreview() = ElementPreview {
    HomeTopBar(
        selectedNavigationItem = HomeNavigationBarItem.Chats,
        currentUserAndNeighbors = aMatrixUserList().take(3).toImmutableList(),
        showAvatarIndicator = false,
        areSearchResultsDisplayed = false,
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
        onOpenSettings = {},
        onAccountSwitch = {},
        onToggleSearch = {},
        canReportBug = true,
        displayFilters = true,
        filtersState = aRoomListFiltersState(),
        spaceFiltersState = anUnselectedSpaceFiltersState(),
        onMenuActionClick = {},
    )
}
