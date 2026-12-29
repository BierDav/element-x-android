/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.x

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.ui.strings.CommonPlurals
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.github.bierdav.schmaeh.Catalog
import io.github.bierdav.schmaeh.Layer
import io.github.bierdav.schmaeh.Translations
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@Config(application = Application::class)
class LiveTranslationsTest : RobolectricTest() {
    private val catalog by lazy {
        RuntimeEnvironment.getApplication().assets.open("schmaeh/catalog.json").bufferedReader().use { Catalog.parse(it.readText()) }
    }

    private fun translations(vararg messages: Pair<String, String>) = Translations("de", catalog, listOf(Layer("de", mapOf(*messages))))

    @Test
    fun `Chinese locales with a script use the imported regional bundles before generic Chinese`() {
        for (locale in listOf("zh-Hant-TW", "zh-Hant", "zh-HK", "zh-TW")) {
            assertThat(Locale.forLanguageTag(locale).catalogLocale()).isEqualTo("zh-TW")
        }
        assertThat(Locale.forLanguageTag("zh-Hans-CN").catalogLocale()).isEqualTo("zh-CN")
        assertThat(Locale.forLanguageTag("zh").catalogLocale()).isEqualTo("zh")
    }

    @Test
    fun `a live bundle updates formatted strings and plurals without recreating the screen`() = runAndroidComposeUiTest<ComponentActivity> {
        val strings = mutableStateOf(translations())
        var created = 0
        setContent {
            remember { ++created }
            CompositionLocalProvider(LocalResources provides LiveResources(LocalResources.current, strings.value)) {
                Text(stringResource(CommonStrings.a11y_add_reaction, "A"))
                Text(pluralStringResource(CommonPlurals.a11y_digits_entered, 2, 2))
            }
        }
        val original = RuntimeEnvironment.getApplication().getString(CommonStrings.a11y_add_reaction, "A")
        onNodeWithText(original).assertExists()
        strings.value = translations(
            "string.a11y_add_reaction" to "Reaktion {{arg1_s}}",
            "plurals.a11y_digits_entered" to "{quantity, plural, one {{arg1_d} Ziffer} other {{arg1_d} Ziffern}}",
        )
        onNodeWithText("Reaktion A").assertExists()
        onNodeWithText("2 Ziffern").assertExists()
        strings.value = translations()
        onNodeWithText(original).assertExists()
        assertThat(created).isEqualTo(1)
    }

    @Test
    fun `malformed or missing values keep the Android resource`() {
        val bundled = RuntimeEnvironment.getApplication().resources
        for (invalid in listOf("Reaktion", "Reaktion {{arg1_s}} %d", "Reaktion {{arg2_s}}")) {
            val resources = LiveResources(bundled, translations("string.a11y_add_reaction" to invalid))
            assertThat(resources.getString(CommonStrings.a11y_add_reaction, "A")).isEqualTo(bundled.getString(CommonStrings.a11y_add_reaction, "A"))
            assertThat(resources.getString(CommonStrings.action_save)).isEqualTo(bundled.getString(CommonStrings.action_save))
        }
    }
}
