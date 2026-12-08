package com.lernspace.app.ui.workspace.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLatexVisualTransformationTest {

    private fun assertValidMapping(src: String) {
        val result = transformMarkdownLatex(
            src = src,
            baseFontSize = 20.sp,
            textColor = Color.Black,
            accentColor = Color.Blue,
            isDarkSurface = false
        )
        val transLen = result.text.text.length
        val map = result.offsetMapping

        var prevTrans = 0
        for (i in 0..src.length) {
            val mapped = map.originalToTransformed(i)
            assertTrue("origToTrans($i)=$mapped out of bounds 0..$transLen", mapped in 0..transLen)
            assertTrue("origToTrans($i)=$mapped < prev=$prevTrans for '$src'", mapped >= prevTrans)
            prevTrans = mapped
        }
        assertEquals(transLen, map.originalToTransformed(src.length))

        var prevOrig = 0
        for (j in 0..transLen) {
            val mapped = map.transformedToOriginal(j)
            assertTrue("transToOrig($j)=$mapped out of bounds 0..${src.length}", mapped in 0..src.length)
            assertTrue("transToOrig($j)=$mapped < prev=$prevOrig for '$src'", mapped >= prevOrig)
            prevOrig = mapped
        }
        assertEquals(src.length, map.transformedToOriginal(transLen))
    }

    @Test
    fun emptyAndPlainTextPreserveIdentityMapping() {
        assertValidMapping("")
        val plain = "Catatan kuliah aljabar linear"
        assertValidMapping(plain)
        val out = transformMarkdownLatex(plain, 20.sp, Color.Black, Color.Blue, false)
        assertEquals(plain, out.text.text)
    }

    @Test
    fun headingsBulletsBlockquoteHideRawMarkdownMarkers() {
        val md = """
            # Bab 1
            ## Subbab 2
            ### Poin 3
            #### Detail 4
            - Item pertama
              * Item kedua
            > Kutipan penting
            ---
        """.trimIndent()
        assertValidMapping(md)
        val out = transformMarkdownLatex(md, 20.sp, Color.Black, Color.Blue, false).text.text
        assertFalse(out.contains("#"))
        assertFalse(out.contains("> "))
        assertTrue(out.contains("Bab 1"))
        assertTrue(out.contains("• Item pertama"))
        assertTrue(out.contains("• Item kedua"))
        assertTrue(out.contains("│ Kutipan penting"))
        assertTrue(out.contains("──────────"))
    }

    @Test
    fun inlineStylesAndLatexRenderWithoutRawMarkers() {
        val md = "Ini **tebal** dan *miring* serta `kode` dengan rumus \$x^2 + \\alpha\$."
        assertValidMapping(md)
        val out = transformMarkdownLatex(md, 20.sp, Color.Black, Color.Blue, false).text.text
        assertFalse(out.contains("**"))
        assertFalse(out.contains("`"))
        assertFalse(out.contains("$"))
        assertTrue(out.contains("tebal"))
        assertTrue(out.contains("miring"))
        assertTrue(out.contains("kode"))
        assertTrue(out.contains("α"))
    }

    @Test
    fun multilineDisplayMathAndUnclosedMarkersStaySafe() {
        val md = """
            Rumus integral:
            $$
            \int_0^1 x^2 \, dx = \frac{1}{3}
            $$
            Teks **belum ditutup dan $ belum tutup
        """.trimIndent()
        assertValidMapping(md)
        val out = transformMarkdownLatex(md, 20.sp, Color.Black, Color.Blue, false).text.text
        assertTrue(out.contains("∫"))
        assertTrue(out.contains("⅓"))
        assertTrue(out.contains("Teks **belum ditutup"))
    }
}
