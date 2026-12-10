/*
 * Copyright 2026-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Based on the hydration-counter example of https://github.com/sdeleuze/spring-compose-html.
// Changed to style the page with Tailwind CSS utilities instead of a Compose HTML stylesheet.

package example.counter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Output
import org.jetbrains.compose.web.dom.Text

/**
 * Adds Tailwind utilities written as one space separated string, one class token each.
 * The utilities stay complete string literals, which is what the Tailwind scanner reads.
 */
fun AttrsScope<*>.tw(utilities: String) {
    classes(*utilities.split(' ').filter { it.isNotEmpty() }.toTypedArray())
}

private const val CARD =
    "flex flex-col items-center gap-6 rounded-[18px] border border-rule bg-[#fffdf9] px-16 py-12 " +
        "shadow-[0_24px_60px_#2f3b3a1f]"
private const val COUNT = "min-w-[2em] text-center font-serif text-8xl leading-none text-ink tabular-nums"
private const val BUTTON =
    "cursor-pointer rounded-full border-0 bg-accent px-7 py-3 text-base font-bold text-white hover:bg-[#24584a] " +
        "focus-visible:outline-2 focus-visible:outline-offset-[3px] focus-visible:outline-accent"

/** Hydration ID shared by the server-rendered page and the browser entry point. */
const val COUNTER_ID = "counter"

/**
 * Counter island, rendered on the server with its initial count, then hydrated in the browser
 * where the button increments it and notifies [onCountChange], which only the browser uses.
 */
@Composable
fun Counter(initialCount: Int, onCountChange: (Int) -> Unit = {}) {
    var count by remember(initialCount) { mutableStateOf(initialCount) }

    Div(attrs = { tw(CARD) }) {
        Output(attrs = { tw(COUNT) }) { Text("$count") }
        Button(attrs = {
            tw(BUTTON)
            type(ButtonType.Button)
            onClick {
                count++
                onCountChange(count)
            }
        }) { Text("Increment") }
    }
}
