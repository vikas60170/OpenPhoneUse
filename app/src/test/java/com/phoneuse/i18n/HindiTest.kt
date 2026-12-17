package com.phoneuse.i18n

import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class HindiTest {
    @Test fun followsHindiLocalesAndKeepsUnknownStrings() {
        assertTrue(Lang.isHindi(Locale.forLanguageTag("hi-IN")))
        assertFalse(Lang.isHindi(Locale.KOREA))
        assertEquals("सेटिंग्स", HindiStrings.translate("Settings"))
        assertEquals("2 सेकंड", HindiStrings.translate("2 seconds"))
        assertEquals("999999999999 seconds", HindiStrings.translate("999999999999 seconds"))
        assertEquals("OpenPhoneUse", HindiStrings.translate("OpenPhoneUse"))
    }
}
