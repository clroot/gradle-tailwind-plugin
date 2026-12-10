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

// Based on the ssr-todo example of https://github.com/sdeleuze/spring-compose-html.
// Changed to style the page with Tailwind CSS utilities instead of a Compose HTML stylesheet.

package example.todo

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.autoFocus
import org.jetbrains.compose.web.attributes.maxLength
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.required
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.*

/** Names of the form fields submitted by the page. */
object TodoFields {
    const val TITLE = "title"
    const val FILTER = "filter"
    const val COMPLETED = "completed"
}

/** Adds Tailwind utilities written as one space separated string, one class token each. */
private fun AttrsScope<*>.tw(utilities: String) {
    classes(*utilities.split(' ').filter { it.isNotEmpty() }.toTypedArray())
}

private const val FOCUS_RING = "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
private const val TEXT_INPUT =
    "min-w-0 flex-1 rounded-[10px] border px-3 py-2.5 font-serif text-xl leading-[1.3] text-ink " +
        "placeholder:italic placeholder:text-[#b0b6b1] focus:border-[#b9c2bd] focus:bg-white focus:outline-none"
private const val ADD_BUTTON =
    "cursor-pointer rounded-full border-0 bg-accent px-4 py-[9px] text-sm font-bold text-white hover:bg-[#24584a] $FOCUS_RING"
private const val LINK_BUTTON =
    "cursor-pointer border-0 bg-transparent py-1 text-muted no-underline hover:text-ink $FOCUS_RING"

/**
 * Complete todo list document. Every action is a plain HTML form posted to the server, so the
 * page works without any JavaScript.
 */
@Composable
fun TodoDocument(list: TodoList) {
    Html(attrs = { lang("en") }) {
        Head {
            Meta(attrs = { attr("charset", "utf-8") })
            Meta(attrs = {
                attr("name", "viewport")
                attr("content", "width=device-width, initial-scale=1")
            })
            // Empty inline icon, so the browser does not request /favicon.ico
            Link(attrs = {
                attr("rel", "icon")
                attr("href", "data:,")
            })
            Title { Text(if (list.activeCount == 0) "Todos" else "Todos (${list.activeCount})") }
            Link(attrs = {
                attr("rel", "stylesheet")
                attr("href", "/tailwind.css")
            })
        }
        Body(attrs = { tw("m-0 min-h-screen font-sans text-ink") }) {
            TodoPage(list)
        }
    }
}

@Composable
fun TodoPage(list: TodoList) {
    Main(attrs = { tw("mx-auto max-w-[640px] px-5 pt-[72px] pb-12 max-[520px]:px-3 max-[520px]:pt-10 max-[520px]:pb-8") }) {
        Header(attrs = { tw("mb-6 flex items-baseline justify-between gap-4") }) {
            H1(attrs = { tw("m-0 font-serif text-[64px] leading-none font-normal tracking-[-0.04em] max-[520px]:text-5xl") }) {
                Text("Todos")
            }
            P(attrs = { tw("m-0 text-sm text-muted") }) {
                Text(if (list.todos.isEmpty()) "Nothing planned yet" else "${list.completedCount} of ${list.todos.size} done")
            }
        }

        Section(attrs = { tw("overflow-hidden rounded-[18px] border border-rule bg-[#fffdf9] shadow-[0_24px_60px_#2f3b3a1f]") }) {
            Div(attrs = { tw("grid grid-cols-[56px_minmax(0,1fr)] items-center border-b border-rule") }) {
                if (list.todos.isNotEmpty()) ToggleAllForm(list) else Span()
                NewTodoForm(list)
            }

            if (list.todos.isNotEmpty()) {
                val visible = list.visible
                if (visible.isEmpty()) {
                    P(attrs = { tw("m-0 border-b border-rule px-6 py-9 text-center font-serif text-lg text-muted italic") }) {
                        Text(if (list.filter == Filter.ACTIVE) "All done, well played!" else "Nothing completed yet.")
                    }
                } else {
                    Ul(attrs = { tw("m-0 list-none p-0") }) {
                        visible.forEach { todo ->
                            if (todo.id == list.editing) EditedTodoItem(todo, list.filter) else TodoItem(todo, list.filter)
                        }
                    }
                }
                TodoFooter(list)
            }
        }

        P(attrs = { tw("mt-7 text-center text-[13px] text-muted") }) {
            Text("Click a todo to edit it, save it empty to delete it.")
        }
    }
}

@Composable
private fun NewTodoForm(list: TodoList) {
    Form("/todos", attrs = { tw("flex items-center gap-3 py-3 pr-4"); method(FormMethod.Post) }) {
        FilterInput(list.filter)
        TextInput {
            name(TodoFields.TITLE)
            tw("$TEXT_INPUT border-transparent bg-transparent")
            placeholder("What needs to be done?")
            attr("aria-label", "New todo")
            maxLength(MAX_TITLE_LENGTH)
            required()
            // Keep the focus on the input after each addition, but not while editing another todo
            if (list.editing == null) autoFocus()
        }
        Button(attrs = { tw(ADD_BUTTON); type(ButtonType.Submit) }) { Text("Add") }
    }
}

@Composable
private fun ToggleAllForm(list: TodoList) {
    Form("/todos/toggle-all", attrs = { method(FormMethod.Post) }) {
        FilterInput(list.filter)
        HiddenInput { name(TodoFields.COMPLETED); value((!list.allCompleted).toString()) }
        Button(attrs = {
            tw("h-16 w-14 rotate-90 cursor-pointer border-0 bg-transparent p-0 text-lg text-[#c4c9c4] aria-pressed:text-ink $FOCUS_RING")
            type(ButtonType.Submit)
            attr("aria-label", if (list.allCompleted) "Mark all as active" else "Mark all as completed")
            attr("aria-pressed", list.allCompleted.toString())
        }) { Text("❯") }
    }
}

@Composable
private fun TodoItem(todo: Todo, filter: Filter) {
    Li(attrs = {
        id("todo-${todo.id}")
        tw("group grid min-h-16 grid-cols-[56px_minmax(0,1fr)_48px] items-center border-b border-rule")
    }) {
        Form("/todos/${todo.id}/toggle", attrs = { method(FormMethod.Post) }) {
            FilterInput(filter)
            Button(attrs = {
                tw("mx-3.5 block size-7 cursor-pointer rounded-full border-[1.5px] bg-transparent p-0 text-[15px] font-bold text-accent hover:border-accent $FOCUS_RING")
                tw(if (todo.completed) "border-accent" else "border-[#b9c2bd]")
                type(ButtonType.Submit)
                attr("aria-label", if (todo.completed) "Mark “${todo.title}” as active" else "Mark “${todo.title}” as completed")
                attr("aria-pressed", todo.completed.toString())
            }) { if (todo.completed) Text("✓") }
        }
        A("${filter.path}?edit=${todo.id}#todo-${todo.id}", attrs = {
            tw("px-3 py-[18px] font-serif text-xl leading-[1.3] transition-colors duration-200 [overflow-wrap:anywhere] $FOCUS_RING")
            // no-underline and line-through set the same property: the stylesheet order wins, not the class order
            tw(if (todo.completed) "text-[#a7aea9] line-through" else "text-ink no-underline")
            attr("title", "Edit")
        }) { Text(todo.title) }
        Form("/todos/${todo.id}/delete", attrs = { method(FormMethod.Post) }) {
            FilterInput(filter)
            Button(attrs = {
                tw("size-12 cursor-pointer border-0 bg-transparent p-0 text-[26px] text-[#c0857a] opacity-0 hover:text-[#a64b3b] group-hover:opacity-100 focus-visible:opacity-100 [@media(hover:none)]:opacity-100 $FOCUS_RING")
                type(ButtonType.Submit)
                attr("aria-label", "Delete “${todo.title}”")
            }) { Text("×") }
        }
    }
}

@Composable
private fun EditedTodoItem(todo: Todo, filter: Filter) {
    Li(attrs = {
        id("todo-${todo.id}")
        tw("grid min-h-16 grid-cols-[56px_minmax(0,1fr)] items-center border-b border-rule py-2 pr-4")
    }) {
        Form("/todos/${todo.id}", attrs = { tw("col-start-2 flex w-full items-center gap-3"); method(FormMethod.Post) }) {
            FilterInput(filter)
            TextInput(todo.title) {
                name(TodoFields.TITLE)
                tw("$TEXT_INPUT border-[#b9c2bd] bg-white")
                attr("aria-label", "Edit “${todo.title}”")
                maxLength(MAX_TITLE_LENGTH)
                autoFocus()
            }
            Button(attrs = { tw(ADD_BUTTON); type(ButtonType.Submit) }) { Text("Save") }
            A(filter.path, attrs = { tw(LINK_BUTTON) }) { Text("Cancel") }
        }
    }
}

@Composable
private fun TodoFooter(list: TodoList) {
    Footer(attrs = { tw("grid grid-cols-[1fr_auto_1fr] items-center gap-3 px-[18px] py-2.5 text-sm text-muted max-[520px]:grid-cols-[1fr_auto]") }) {
        Span(attrs = { tw("[&_b]:text-ink") }) {
            B { Text("${list.activeCount}") }
            Text(if (list.activeCount == 1) " item left" else " items left")
        }
        Nav(attrs = {
            tw("flex gap-1 max-[520px]:col-span-2 max-[520px]:row-start-2 max-[520px]:justify-center")
            attr("aria-label", "Filter todos")
        }) {
            Filter.entries.forEach { filter ->
                A(filter.path, attrs = {
                    tw("rounded-lg border border-transparent px-2.5 py-1 text-muted no-underline hover:text-ink aria-[current=page]:border-[#cfd6d1] aria-[current=page]:text-ink $FOCUS_RING")
                    if (filter == list.filter) attr("aria-current", "page")
                }) { Text(filter.label) }
            }
        }
        if (list.completedCount > 0) {
            Form("/todos/clear-completed", attrs = { tw("justify-self-end"); method(FormMethod.Post) }) {
                FilterInput(list.filter)
                Button(attrs = { tw(LINK_BUTTON); type(ButtonType.Submit) }) {
                    Text("Clear completed (${list.completedCount})")
                }
            }
        } else {
            Span(attrs = { tw("justify-self-end") })
        }
    }
}

/** Filter the form was submitted from, so that the server redirects back to the same page. */
@Composable
private fun FilterInput(filter: Filter) {
    HiddenInput { name(TodoFields.FILTER); value(filter.name) }
}
