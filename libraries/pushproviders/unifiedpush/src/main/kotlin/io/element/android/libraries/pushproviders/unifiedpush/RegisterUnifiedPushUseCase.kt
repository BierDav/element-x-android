/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.pushproviders.api.Distributor
import io.element.android.libraries.pushproviders.unifiedpush.registration.EndpointRegistrationHandler
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.unifiedpush.android.connector.UnifiedPush
import kotlin.time.Duration.Companion.seconds

interface RegisterUnifiedPushUseCase {
    suspend fun execute(distributor: Distributor, clientSecret: String, sessionId: SessionId): Result<Unit>
}

@ContributesBinding(AppScope::class)
class DefaultRegisterUnifiedPushUseCase(
    @ApplicationContext private val context: Context,
    private val endpointRegistrationHandler: EndpointRegistrationHandler,
    private val store: UnifiedPushStore,
    private val newGatewayHandler: UnifiedPushNewGatewayHandler,
) : RegisterUnifiedPushUseCase {
    override suspend fun execute(distributor: Distributor, clientSecret: String, sessionId: SessionId): Result<Unit> {
        if (distributor == QuickMePush.distributor) {
            val saved = store.getEndpoint(clientSecret)
            if (saved != null && QuickMePush.topic(saved) != null) {
                // A previously registered pusher can still receive events while the homeserver is unreachable.
                store.storePushGateway(clientSecret, QuickMePush.GATEWAY)
                QuickMePush.start(context).onFailure { return Result.failure(it) }
                return newGatewayHandler.handle(saved, QuickMePush.GATEWAY, clientSecret)
            }
            val endpoint = QuickMePush.newEndpoint()
            newGatewayHandler.handle(endpoint, QuickMePush.GATEWAY, clientSecret).onFailure { return Result.failure(it) }
            store.storePushGateway(clientSecret, QuickMePush.GATEWAY)
            store.storeUpEndpoint(clientSecret, endpoint)
            return QuickMePush.start(context)
        }
        UnifiedPush.saveDistributor(context, distributor.value)
        // This will trigger the callback
        // VectorUnifiedPushMessagingReceiver.onNewEndpoint
        UnifiedPush.register(context = context, instance = clientSecret, messageForDistributor = sessionId.value)
        // Wait for VectorUnifiedPushMessagingReceiver.onNewEndpoint to proceed
        // The TimeoutCancellationException thrown by withTimeout is expected to be caught here and returned as a failure.
        @Suppress("RunCatchingNotAllowed", "SuspendFunSwallowedCancellation")
        return runCatching {
            withTimeout(30.seconds) {
                val result = endpointRegistrationHandler.state
                    .filter { it.clientSecret == clientSecret }
                    .first()
                    .result
                result.getOrThrow()
            }
        }
    }
}
