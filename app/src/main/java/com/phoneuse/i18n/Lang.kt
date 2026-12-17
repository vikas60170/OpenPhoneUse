package com.phoneuse.i18n

import android.os.LocaleList
import java.util.Locale

/**
 * The app's language: English by default, Korean when the device language is Korean, Arabic when it is Arabic,
 * Hindi when it is Hindi.
 *
 * User-facing text is written in place as [tr]("English", "한국어"), so both languages stay next to each other
 * and plain JVM code (routines, nudges, cards) can be localized without a Context. Arabic and Hindi are looked up
 * by the English text in [ArabicStrings] and [HindiStrings]; a string with no entry stays English. Unit tests run
 * in Korean (`user.language=ko` in app/build.gradle.kts), so existing assertions keep their Korean text.
 */
object Lang {
    @Volatile
    var korean: Boolean = isKorean(Locale.getDefault())

    @Volatile
    var arabic: Boolean = isArabic(Locale.getDefault())

    @Volatile
    var hindi: Boolean = isHindi(Locale.getDefault())

    /** The language picked in Settings; null follows the device. */
    @Volatile
    private var chosen: String? = null

    /** Applies the language picked in Settings (null = follow the device) without waiting for a restart. */
    fun choose(tag: String?) {
        chosen = tag
        apply(if (tag == null) Locale.getDefault() else Locale.forLanguageTag(tag))
    }

    /** Follows the language picked in Settings, or [locales]' first one; called at startup and on a configuration change. */
    fun update(locales: LocaleList) {
        val picked = chosen
        apply(
            if (picked != null) Locale.forLanguageTag(picked)
            else locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
        )
    }

    private fun apply(locale: Locale) {
        korean = isKorean(locale)
        arabic = isArabic(locale)
        hindi = isHindi(locale)
    }

    fun isKorean(locale: Locale): Boolean = locale.language == "ko"

    fun isArabic(locale: Locale): Boolean = locale.language == "ar"

    fun isHindi(locale: Locale): Boolean = locale.language == "hi"

    /** The language's English name, for instructions to the model. */
    val name: String get() = when {
        korean -> "Korean"
        arabic -> "Arabic"
        hindi -> "Hindi"
        else -> "English"
    }

    /** The language tag the model is told to answer in when the user's own words do not settle it. */
    val tag: String get() = when {
        korean -> "ko"
        arabic -> "ar"
        hindi -> "hi"
        else -> "en"
    }
}

/**
 * [en], or [ko] when the app runs in Korean, or its Arabic or Hindi text when it runs in those (English if it has
 * none).
 */
fun tr(en: String, ko: String): String = when {
    Lang.korean -> ko
    Lang.arabic -> ArabicStrings.translate(en)
    Lang.hindi -> HindiStrings.translate(en)
    else -> en
}
