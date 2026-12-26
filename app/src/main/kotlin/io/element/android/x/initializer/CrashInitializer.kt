/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x.initializer

import android.content.Context
import androidx.startup.Initializer
import io.element.android.features.rageshake.impl.crash.VectorUncaughtExceptionHandler
import io.element.android.features.rageshake.impl.di.RageshakeBindings
import io.element.android.libraries.architecture.bindings
import io.element.android.x.BuildConfig
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

class CrashInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        VectorUncaughtExceptionHandler(
            context.bindings<RageshakeBindings>().preferencesCrashDataStore(),
        ).activate()
        SentryAndroid.init(context) { options ->
            options.dsn = "https://6300ac3b3acbd9e4658ee4dca27d0325@sentry.quickme.at/75"
            options.environment = BuildConfig.BUILD_TYPE
            options.dataCollection.userInfo = false
            // The SDK adds its installation ID even when automatic user enrichment is off.
            options.beforeSend = SentryOptions.BeforeSendCallback { event, _ ->
                event.user = null
                event.contexts.device?.id = null
                event
            }
            options.isEnableAutoSessionTracking = false
            options.beforeBreadcrumb = SentryOptions.BeforeBreadcrumbCallback { _, _ -> null }
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
