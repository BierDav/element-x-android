/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zacsweers.metro.Inject
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.core.bridge.BridgeNameSuffix
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.dateformatter.api.DateFormatter
import io.element.android.libraries.dateformatter.api.DateFormatterMode
import io.element.android.libraries.designsystem.atomic.atoms.UnreadIndicatorAtom
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.eventformatter.api.RoomLatestEventFormatter
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.featureflag.api.ShowAllActivityInRoomListFeature
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.roomlist.LatestEventValue
import io.element.android.libraries.matrix.api.roomlist.RoomSummary
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class SpaceChat(
    val roomId: RoomId,
    val avatar: AvatarData,
    val message: String,
    val timestamp: String,
    val unreadCount: Long?,
    val failed: Boolean = false,
)

fun unreadIndicatorCount(
    muted: Boolean,
    notifications: Long,
    messages: Long,
    markedUnread: Boolean,
    showUnreadCount: Boolean,
    showAllActivity: Boolean,
): Long? = when {
    !muted && notifications > 0 -> if (showUnreadCount) notifications else 0
    markedUnread || showAllActivity && messages > 0 -> 0
    else -> null
}

@Inject
class SpaceChatMapper(
    private val dateFormatter: DateFormatter,
    private val eventFormatter: RoomLatestEventFormatter,
    private val flags: FeatureFlagService,
    private val dispatchers: CoroutineDispatchers,
) {
    /** Cache only the most recent selection, scoped to this collector and its user's display preferences. */
    fun observe(
        rooms: Flow<List<RoomSummary>>,
        groups: Flow<Map<RoomId, List<RoomId>>>,
        recentLimit: Int? = null,
    ): Flow<ImmutableMap<RoomId, ImmutableList<SpaceChat>>> = flow {
        var previous = emptyMap<RoomSummary, SpaceChat>()
        var preferences: Pair<Boolean, Boolean>? = null
        var cachedFilter = BridgeNameSuffix.filter.value
        combine(
            rooms,
            groups,
            flags.isFeatureEnabledFlow(FeatureFlags.UnreadIndicatorCount),
            flags.isFeatureEnabledFlow(ShowAllActivityInRoomListFeature),
            BridgeNameSuffix.filter,
        ) { summaries, members, counts, activity, filter ->
            if (cachedFilter !== filter || preferences != (counts to activity)) {
                cachedFilter = filter
                previous = emptyMap()
                preferences = counts to activity
            }
            val current = mutableMapOf<RoomSummary, SpaceChat>()
            val joined = summaries.asSequence().filter { !it.info.isSpace && it.info.currentUserMembership == CurrentUserMembership.JOINED }
                .associateBy { it.roomId }
            val result = members.mapValues { (_, ids) ->
                val matches = ids.distinct().mapNotNull(joined::get)
                val selected = if (recentLimit == null) matches else matches.sortedByDescending { it.latestEventTimestamp }.take(recentLimit)
                selected.map { room ->
                    current.getOrPut(room) { previous[room] ?: map(room, counts, activity) }
                }.toImmutableList()
            }
            previous = current
            result.toImmutableMap()
        }.collect { emit(it) }
    }.flowOn(dispatchers.computation)

    private fun map(room: RoomSummary, counts: Boolean, activity: Boolean): SpaceChat {
        val message = when (val event = room.latestEvent) {
            is LatestEventValue.Local -> if (event.isSending) eventFormatter.format(event, room.isDm) else null
            is LatestEventValue.Remote -> eventFormatter.format(event, room.isDm)
            LatestEventValue.None, is LatestEventValue.RoomInvite -> null
        }
        val info = room.info
        return SpaceChat(
            roomId = room.roomId,
            avatar = info.getAvatarData(AvatarSize.SpaceChat),
            message = message?.toString() ?: info.topic.orEmpty(),
            failed = (room.latestEvent as? LatestEventValue.Local)?.isSending == false,
            unreadCount = unreadIndicatorCount(
                muted = info.userDefinedNotificationMode == RoomNotificationMode.MUTE,
                notifications = info.numUnreadNotifications,
                messages = info.numUnreadMessages,
                markedUnread = info.isMarkedUnread,
                showUnreadCount = counts,
                showAllActivity = activity,
            ),
            timestamp = dateFormatter.format(room.latestEventTimestamp, DateFormatterMode.TimeOrDate, useRelative = true),
        )
    }
}

@Composable
fun SpaceChatRow(chat: SpaceChat, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val unread = chat.unreadCount != null
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 76.dp).padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(avatarData = chat.avatar, avatarType = AvatarType.Room())
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chat.avatar.name ?: chat.roomId.value,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = if (unread) ElementTheme.typography.fontBodyLgMedium else ElementTheme.typography.fontBodyLgRegular,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = chat.timestamp,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = if (unread) ElementTheme.colors.textActionAccent else ElementTheme.colors.textSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                Text(
                    text = if (chat.failed) stringResource(CommonStrings.common_message_failed_to_send) else chat.message,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                UnreadIndicatorAtom(
                    count = chat.unreadCount,
                    contentDescription = stringResource(CommonStrings.a11y_notifications_new_messages),
                )
            }
        }
    }
}
