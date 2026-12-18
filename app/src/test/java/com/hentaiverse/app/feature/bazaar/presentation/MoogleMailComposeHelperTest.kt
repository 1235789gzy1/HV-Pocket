package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.ui.text.AnnotatedString
import com.hentaiverse.app.feature.bazaar.data.MailAttachment
import com.hentaiverse.app.feature.bazaar.data.MailAttachmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoogleMailComposeHelperTest {

    @Test
    fun parseAmount_supportsPlainCommasAndShorthand() {
        assertEquals(500L, MoogleMailComposeHelper.parseAmount("500"))
        assertEquals(1_500_000L, MoogleMailComposeHelper.parseAmount("1,500,000"))
        assertEquals(500_000L, MoogleMailComposeHelper.parseAmount("500k"))
        assertEquals(500_000L, MoogleMailComposeHelper.parseAmount("500K"))
        assertEquals(1_500_000L, MoogleMailComposeHelper.parseAmount("1.5m"))
        assertEquals(2_250_000L, MoogleMailComposeHelper.parseAmount("2.25M"))
        assertEquals(250L, MoogleMailComposeHelper.parseAmount("0.25k"))
        assertEquals(1_200L, MoogleMailComposeHelper.parseAmount("1200c"))
        assertEquals(0L, MoogleMailComposeHelper.parseAmount("0"))
        assertNull(MoogleMailComposeHelper.parseAmount(""))
        assertNull(MoogleMailComposeHelper.parseAmount("abc"))
        assertNull(MoogleMailComposeHelper.parseAmount("1.2.3m"))
    }

    @Test
    fun sanitizeAmountInput_stripsCommasAndInvalidChars() {
        assertEquals("1500000", MoogleMailComposeHelper.sanitizeAmountInput("1,500,000"))
        assertEquals("1.5m", MoogleMailComposeHelper.sanitizeAmountInput("1.5Mabc"))
        assertEquals("12.34k", MoogleMailComposeHelper.sanitizeAmountInput("12.3.4K"))
        assertEquals("", MoogleMailComposeHelper.sanitizeAmountInput("k"))
    }

    @Test
    fun applyUnitSuffix_handlesEmptyAndExistingSuffix() {
        assertEquals("1k", MoogleMailComposeHelper.applyUnitSuffix("", 'k'))
        assertEquals("1m", MoogleMailComposeHelper.applyUnitSuffix("", 'm'))
        assertEquals("5k", MoogleMailComposeHelper.applyUnitSuffix("5", 'k'))
        assertEquals("5m", MoogleMailComposeHelper.applyUnitSuffix("5k", 'm'))
        assertEquals("1.5m", MoogleMailComposeHelper.applyUnitSuffix("1.5", 'm'))
    }

    @Test
    fun formatWithThousandSeparators_preservesDecimalAndSuffix() {
        assertEquals("1,500,000", MoogleMailComposeHelper.formatWithThousandSeparators("1500000"))
        assertEquals("1,500.5k", MoogleMailComposeHelper.formatWithThousandSeparators("1500.5k"))
        assertEquals("1.5m", MoogleMailComposeHelper.formatWithThousandSeparators("1.5m"))
        assertEquals("999", MoogleMailComposeHelper.formatWithThousandSeparators("999"))
    }

    @Test
    fun thousandSeparatorTransformation_offsetMappingInBounds() {
        val transformation = AmountThousandSeparatorTransformation()
        val samples = listOf("", "1", "999", "1000", "1500000", "1234567.89k", "1.5m")
        for (raw in samples) {
            val result = transformation.filter(AnnotatedString(raw))
            val transLen = result.text.length
            for (o in 0..raw.length) {
                val mapped = result.offsetMapping.originalToTransformed(o)
                assert(mapped in 0..transLen) { "o=$o mapped=$mapped out of 0..$transLen for '$raw'" }
            }
            for (t in 0..transLen) {
                val mapped = result.offsetMapping.transformedToOriginal(t)
                assert(mapped in 0..raw.length) { "t=$t mapped=$mapped out of 0..${raw.length} for '$raw'" }
            }
        }
    }

    @Test
    fun formatAmountPreview_includesGroupedAndCompact() {
        assertEquals("= 1,500,000 Credits (1.5m)", MoogleMailComposeHelper.formatAmountPreview(1_500_000L, "Credits"))
        assertEquals("= 250,000 Credits (250k)", MoogleMailComposeHelper.formatAmountPreview(250_000L, "Credits"))
        assertEquals("= 500 Hath", MoogleMailComposeHelper.formatAmountPreview(500L, "Hath"))
    }

    @Test
    fun buildBodyWithAttachments_formatsHvuStyleAndAvoidsDuplicates() {
        val attachments = listOf(
            MailAttachment(
                type = MailAttachmentType.EQUIPMENT,
                name = "Peerless Oak Staff of Destruction",
                equipId = "12345678",
            ),
            MailAttachment(
                type = MailAttachmentType.ITEM,
                name = "Crystal of Vigor",
                count = 1_000L,
            ),
            MailAttachment(
                type = MailAttachmentType.CREDITS,
                name = "Credits",
                count = 500_000L,
            ),
            MailAttachment(
                type = MailAttachmentType.HATH,
                name = "Hath",
                count = 10L,
            ),
        )

        val expectedBlock = """
            ========== Attachment ==========

            [12345678] Peerless Oak Staff of Destruction
            1,000 x Crystal of Vigor
            500,000 x Credits
            10 x Hath

            CoD: 1,500,000 Credits

            ================================
        """.trimIndent()

        // Empty body
        assertEquals(
            expectedBlock,
            MoogleMailComposeHelper.buildBodyWithAttachments("", attachments, codAmount = 1_500_000L),
        )

        // Non-empty body
        val withText = MoogleMailComposeHelper.buildBodyWithAttachments("Thanks!", attachments, codAmount = 1_500_000L)
        assertEquals("Thanks!\n\n$expectedBlock", withText)

        // Idempotent (does not duplicate if already appended)
        assertEquals(
            withText,
            MoogleMailComposeHelper.buildBodyWithAttachments(withText, attachments, codAmount = 1_500_000L),
        )

        // Disabled toggle
        assertEquals(
            "Thanks!",
            MoogleMailComposeHelper.buildBodyWithAttachments("Thanks!", attachments, codAmount = 1_500_000L, autoAppend = false),
        )
    }
}
