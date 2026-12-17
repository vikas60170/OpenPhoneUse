package com.phoneuse.i18n

/**
 * Hindi text for [tr]. Every key is the exact English string the code passes to [tr]; a string with no entry
 * stays English, so the app never shows a blank. Text with a changing part (a number, a name) goes through
 * [templates]. Names and identifiers the app or the model rely on are left in English on purpose.
 */
object HindiStrings {
    private val exact: Map<String, String> by lazy {
        HashMap<String, String>().apply {
            putAll(hindiErrors)
            putAll(hindiPermissions)
            putAll(hindiChat)
            putAll(hindiHome)
            putAll(hindiSettings)
        }
    }

    private class Template(val regex: Regex, val build: (MatchResult) -> String)

    /** A captured part of a template: its Hindi text when it has an entry, otherwise as written. */
    private fun part(text: String): String = exact[text] ?: text

    private val templates: List<Template> = listOf(
        Template(Regex("(.+) permission needed")) { "«${part(it.groupValues[1])}» की अनुमति चाहिए" },
        Template(Regex("(\\d{1,9}) seconds")) { "${it.groupValues[1]} सेकंड" },
    )

    fun translate(en: String): String {
        exact[en]?.let { return it }
        for (template in templates) {
            template.regex.matchEntire(en)?.let { return template.build(it) }
        }
        return en
    }
}
