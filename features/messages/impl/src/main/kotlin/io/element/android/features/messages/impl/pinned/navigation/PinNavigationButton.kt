/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.pinned.navigation

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.ui.strings.CommonStrings

/**
 * Shows the pinned messages one after the other. It is hidden when nothing is pinned.
 *
 * @param state the state to render.
 * @param onShowMessage called with the message to scroll to.
 * @param onViewAllClick called on a long press, when messages are pinned for everyone.
 * @param modifier the modifier to apply.
 */
@Composable
internal fun PinNavigationButton(
    state: PinNavigationState,
    onShowMessage: (EventId) -> Unit,
    onViewAllClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nextEventId = state.nextEventId ?: return
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onLongClick = onViewAllClick.takeIf { state.hasSharedPins },
                onClick = {
                    onShowMessage(nextEventId)
                    state.eventSink(PinNavigationEvent.MoveToNext)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CompoundIcons.PinSolid(),
            contentDescription = stringResource(CommonStrings.a11y_next_pinned_message),
        )
    }
}

@PreviewsDayNight
@Composable
internal fun PinNavigationButtonPreview() = ElementPreview {
    PinNavigationButton(
        state = aPinNavigationState(pinnedEventIds = listOf(EventId("\$pinned"))),
        onShowMessage = {},
        onViewAllClick = {},
    )
}
