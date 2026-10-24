package de.yukigasai.obsidiantodowidget.todo

import de.yukigasai.obsidiantodowidget.WidgetConfig
import de.yukigasai.obsidiantodowidget.util.FsHelper
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.text.Regex.Companion.escape

data class TodoItem(val id: Int, val name:String, val state:String, var isChecked: Boolean, var offSet: String, var count: Int = 0, val repeats: Int?) {
    fun updateInFile(config: WidgetConfig) {
        val originalFile = FsHelper.loadTextData(config)

        // Allow items to be unchecked if they are already set to done
        if(this.isChecked) {
            // Strip completion date suffix (✅ YYYY-MM-DD) if present, regardless of current config
            val nameWithoutCompletion = this.name.replace(Regex("\\s*✅\\s*\\d{4}-\\d{2}-\\d{2}\\s*$"), "")
            val regex = Regex("- \\[[xX]] ${escape(this.name)}\$", RegexOption.MULTILINE)
            val newFileData = originalFile.replace(regex, "- [ ] $nameWithoutCompletion")
            FsHelper.overwriteFile(config.getFullPath(), newFileData)
            return
        }

        // If not repeat allow item to be checked
        if(this.repeats == null && !this.isChecked) {
            val regex = Regex("- \\[[^xX]] ${escape(this.name)}\$", RegexOption.MULTILINE)
            val completionSuffix = if (config.addCompletionDate) {
                " ✅ ${LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)}"
            } else ""
            val newFileData = originalFile.replace(regex, "- [x] ${this.name}$completionSuffix")
            FsHelper.overwriteFile(config.getFullPath(), newFileData)
            return
        }

        this.count+=1

        // Check item if the repeat count is reached
        if(this.repeats != null && this.count >= this.repeats) {
            val regex = Regex("- \\[[^xX]] ${escape(this.name)}\$", RegexOption.MULTILINE)
            val newFileData = originalFile.replace(regex, "- [x] ${this.name}")
            FsHelper.overwriteFile(config.getFullPath(), newFileData)
            return
        }

        // Increment the count if item is clicked
        if(this.repeats != null && this.count < this.repeats) {
            val regex = Regex("- \\[[^xX]] ${escape(this.name)}\$", RegexOption.MULTILINE)
            val newFileData = originalFile.replace(regex, "- [${this.count}] ${this.name}")
            FsHelper.overwriteFile(config.getFullPath(), newFileData)
            return
        }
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

    fun getTodoText(): String {

        val replaceLink = Regex("\\[([^]]+)]\\([^)]*\\)")
        // [[Note]], [[Note#Heading]] and [[Note|Alias]] show the alias, else the note name
        val replaceWikiLink = Regex("\\[\\[([^\\]|#]*)[^\\]|]*(?:\\|([^\\]]*))?]]")

        return name
            .replace(replaceWikiLink) { it.groupValues[2].ifEmpty { it.groupValues[1] } }
            .replace(replaceLink, "$1")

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