// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import helium314.keyboard.latin.utils.TranslateHelper.LanguagePair
import helium314.keyboard.latin.utils.TranslateHelper.TranslateLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TranslateHelperTest {

    @Test
    fun parseSingleAndMultiSentenceJson() {
        val singleSentence = """[[["Hello world","Xin chào thế giới",null,null,10]],null,"vi"]"""
        assertEquals("Hello world", TranslateHelper.parseTranslatedText(singleSentence))

        val multiSentence = """
            [
              [
                ["Hello everyone. ","Xin chào mọi người. ",null,null,10],
                ["How are you today? ","Hôm nay bạn thế nào? ",null,null,10],
                ["I am using iOS Key VN.","Tôi đang dùng iOS Key VN.",null,null,10]
              ],
              null,
              "vi"
            ]
        """.trimIndent()
        assertEquals(
            "Hello everyone. How are you today? I am using iOS Key VN.",
            TranslateHelper.parseTranslatedText(multiSentence)
        )

        val chineseMultiSentence = """
            [
              [
                ["你好。","Xin chào.",null,null,10],
                ["谢谢你。","Cảm ơn bạn.",null,null,10]
              ],
              null,
              "vi"
            ]
        """.trimIndent()
        assertEquals("你好。谢谢你。", TranslateHelper.parseTranslatedText(chineseMultiSentence))
    }

    @Test
    fun parseMalformedOrEmptyJsonSafelyReturnsNull() {
        assertNull(TranslateHelper.parseTranslatedText(null))
        assertNull(TranslateHelper.parseTranslatedText(""))
        assertNull(TranslateHelper.parseTranslatedText("not json"))
        assertNull(TranslateHelper.parseTranslatedText("[]"))
        assertNull(TranslateHelper.parseTranslatedText("[[[null,\"x\"]]]"))
    }

    @Test
    fun smartSwapAndAllSixBidirectionalPairs() {
        val viEn = LanguagePair(TranslateLanguage.VI, TranslateLanguage.EN)
        val enVi = TranslateHelper.swap(viEn)
        assertEquals(LanguagePair(TranslateLanguage.EN, TranslateLanguage.VI), enVi)

        // Selecting source == current target auto-swaps
        assertEquals(
            LanguagePair(TranslateLanguage.EN, TranslateLanguage.VI),
            TranslateHelper.selectSource(viEn, TranslateLanguage.EN)
        )
        // Selecting target == current source auto-swaps
        assertEquals(
            LanguagePair(TranslateLanguage.EN, TranslateLanguage.VI),
            TranslateHelper.selectTarget(viEn, TranslateLanguage.VI)
        )

        // All 6 pairs reachable via selectSource / selectTarget / swap
        val viZh = TranslateHelper.selectTarget(viEn, TranslateLanguage.ZH_CN)
        assertEquals(LanguagePair(TranslateLanguage.VI, TranslateLanguage.ZH_CN), viZh)

        val zhVi = TranslateHelper.selectSource(viZh, TranslateLanguage.ZH_CN)
        assertEquals(LanguagePair(TranslateLanguage.ZH_CN, TranslateLanguage.VI), zhVi)

        val zhEn = TranslateHelper.selectTarget(zhVi, TranslateLanguage.EN)
        assertEquals(LanguagePair(TranslateLanguage.ZH_CN, TranslateLanguage.EN), zhEn)

        val enZh = TranslateHelper.selectTarget(enVi, TranslateLanguage.ZH_CN)
        assertEquals(LanguagePair(TranslateLanguage.EN, TranslateLanguage.ZH_CN), enZh)

        val allSix = setOf(viEn, enVi, viZh, zhVi, zhEn, enZh)
        assertEquals(6, allSix.size)
        allSix.forEach { pair ->
            assert(pair.source != pair.target)
        }
    }

    @Test
    fun languageCodesAndDisplayNames() {
        assertEquals("vi", TranslateLanguage.VI.code)
        assertEquals("Việt", TranslateLanguage.VI.displayName)
        assertEquals("en", TranslateLanguage.EN.code)
        assertEquals("Anh", TranslateLanguage.EN.displayName)
        assertEquals("zh-CN", TranslateLanguage.ZH_CN.code)
        assertEquals("Trung", TranslateLanguage.ZH_CN.displayName)
        assertEquals(TranslateLanguage.ZH_CN, TranslateLanguage.fromCode("zh-CN"))
    }
}
