package de.yukigasai.obsidiantodowidget.todo

import de.yukigasai.obsidiantodowidget.WidgetConfig
import de.yukigasai.obsidiantodowidget.reminder.ReminderTime
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// occurrence: how many earlier tasks in the same section have the same text, so identical tasks
// can be told apart when one of them is toggled
data class TodoItem(val id: Int, val name:String, val state:String, var isChecked: Boolean, var offSet: String, var count: Int = 0, val repeats: Int?, val occurrence: Int = 0) {
    // The task's line after a tap: unchecks a done task, counts up a repeating task, otherwise checks it
    fun toggledLine(config: WidgetConfig): String {
        if (this.isChecked) {
            // Strip completion date suffix (✅ YYYY-MM-DD) if present, regardless of current config
            val nameWithoutCompletion = this.name.replace(Regex("\\s*✅\\s*\\d{4}-\\d{2}-\\d{2}\\s*$"), "")
            return "$offSet- [ ] $nameWithoutCompletion"
        }

        if (this.repeats == null) {
            val completionSuffix = if (config.addCompletionDate) {
                " ✅ ${LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)}"
            } else ""
            return "$offSet- [x] ${this.name}$completionSuffix"
        }

        // Repeating task: check it once the repeat count is reached, otherwise count up
        val newCount = this.count + 1
        return if (newCount >= this.repeats) "$offSet- [x] ${this.name}" else "$offSet- [$newCount] ${this.name}"
    }

    fun getStateEmoji(): String {
        if(this.state.lowercase() == "x") {
            return ""
        }

        if(this.repeats != null) {
            return getEmojiForNumber(this.count)
        }

        when (this.state) {
            "/" -> {
                return "🔃"
            }
            "-" -> {
                return "✖️"
            }
            ">" -> {
                return "➡️"
            }
            "<" -> {
                return "📅"
            }
            "?" -> {
                return "❓"
            }
            "!" -> {
                return "❗"
            }
            "\"" -> {
                return "💬"
            }
            "l" -> {
                return "📍"
            }
            "b" -> {
                return "🔖"
            }
            "i" -> {
                return "ℹ️"
            }
            "S" -> {
                return "💲"
            }
            "*" -> {
                return "⭐"
            }
            "I" -> {
                return "💡"
            }
            "p" -> {
                return "👍"
            }
            "c" -> {
                return "👎"
            }
            "f" -> {
                return "🔥"
            }
            "k" -> {
                return "🔑"
            }
            "w" -> {
                return "🎂"
            }
            "u" -> {
                return "📈"
            }
            "d" -> {
                return "📉"
            }
        }

        return ""
    }

    private fun getEmojiForNumber(number: Int): String {
        when (number) {
            0 -> return "0️⃣"
            1 -> return "1️⃣"
            2 -> return "2️⃣"
            3 -> return "3️⃣"
            4 -> return "4️⃣"
            5 -> return "5️⃣"
            6 -> return "6️⃣"
            7 -> return "7️⃣"
            8 -> return "8️⃣"
            9 -> return "9️⃣"
        }
        return number.toString()
    }

    // Plain text for the widget and notifications: links show their label, the reminder date is
    // dropped (it has its own line), and inline Markdown formatting is removed
    fun getTodoText(): String {

        val replaceLink = Regex("\\[([^]]+)]\\([^)]*\\)")
        // [[Note]], [[Note#Heading]] and [[Note|Alias]] show the alias, else the note name
        val replaceWikiLink = Regex("\\[\\[([^\\]|#]*)[^\\]|]*(?:\\|([^\\]]*))?]]")

        // The reminder date is shown on its own line under the task
        val withoutReminder = ReminderTime.parse(name)?.let { name.replace(it.text, "").trim() } ?: name

        return stripInlineMarkdown(
            withoutReminder
                .replace(replaceWikiLink) { it.groupValues[2].ifEmpty { it.groupValues[1] } }
                .replace(replaceLink, "$1")
        )

    }

    // Uri for the first link in the task: web links open in the browser, vault links in Obsidian
    // ponytail: only the first link is tappable, add per-link chips if multi-link tasks are common
    fun getLinkUri(vaultName: String): String? {
        val findLink = Regex("\\[\\[([^\\]|#]+)[^\\]]*]]|\\[[^\\]]*]\\(([^)]+)\\)|https?://[^\\s)]+")
        val match = findLink.find(name) ?: return null
        val target = match.groupValues[1].ifEmpty { match.groupValues[2] }.ifEmpty { match.value }

        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(target)) {
            return target.trimEnd('.', ',')
        }

        val file = target.substringBefore("#").replace("%20", " ")
        return "obsidian://open?vault=${encodeUriPart(vaultName)}&file=${encodeUriPart(file)}"
    }

    private fun encodeUriPart(text: String): String {
        return URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    }
}

// Inline Markdown that should show as plain text: **bold**, __bold__, *italic*, _italic_,
// ~~strikethrough~~, ==highlight== (Obsidian) and `code`. Underscores inside words (snake_case)
// and lone asterisks are left alone.
private val inlineMarkdown = listOf(
    Regex("\\*\\*(.+?)\\*\\*"),
    Regex("(?<!\\w)__(.+?)__(?!\\w)"),
    Regex("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])"),
    Regex("(?<!\\w)_(?!\\s)(.+?)(?<!\\s)_(?!\\w)"),
    Regex("~~(.+?)~~"),
    Regex("==(.+?)=="),
    Regex("`([^`]+)`"),
)

internal fun stripInlineMarkdown(text: String): String =
    inlineMarkdown.fold(text) { acc, regex -> acc.replace(regex, "$1") }

