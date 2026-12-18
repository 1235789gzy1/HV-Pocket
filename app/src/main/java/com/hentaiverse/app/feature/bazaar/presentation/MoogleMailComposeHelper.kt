package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.hentaiverse.app.feature.bazaar.data.MailAttachment
import com.hentaiverse.app.feature.bazaar.data.MailAttachmentType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * 莫古力邮局写信辅助工具：
 * 1. 货币 / 数量输入解析与千位分隔（支持 k/K = ×1,000，m/M = ×1,000,000，c/C = ×1，兼容小数如 1.5m）
 * 2. HVU 风格的附件正文自动追加格式化
 */
object MoogleMailComposeHelper {

    const val ATTACHMENT_HEADER = "========== Attachment =========="
    const val ATTACHMENT_FOOTER = "================================"

    private val AMOUNT_REGEX = Regex("""^(\d+(?:\.\d*)?|\.\d+)([ckm])?$""", RegexOption.IGNORE_CASE)

    /**
     * 过滤用户输入：保留数字、至多一个小数点、以及末尾至多一个单位字母（k/m/c），自动去除逗号与空格。
     */
    fun sanitizeAmountInput(raw: String): String {
        val sb = StringBuilder()
        var hasDot = false
        var hasUnit = false
        for (ch in raw) {
            if (hasUnit) break
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    sb.append(ch)
                }
                ch.lowercaseChar() in setOf('k', 'm', 'c') && sb.isNotEmpty() -> {
                    hasUnit = true
                    sb.append(ch.lowercaseChar())
                }
            }
        }
        return sb.toString()
    }

    /**
     * 快捷点击 k / m 单位按钮时更新输入文本：
     * - 空文本 -> "1k" / "1m"
     * - 已有单位后缀 -> 替换为新单位
     * - 纯数字/小数 -> 追加单位
     */
    fun applyUnitSuffix(currentRaw: String, unit: Char): String {
        val clean = sanitizeAmountInput(currentRaw)
        val lowerUnit = unit.lowercaseChar()
        if (clean.isEmpty()) return "1$lowerUnit"
        val last = clean.last().lowercaseChar()
        return if (last == 'k' || last == 'm' || last == 'c') {
            clean.dropLast(1) + lowerUnit
        } else {
            clean + lowerUnit
        }
    }

    /**
     * 解析金额/数量字符串（如 "1500000"、"1,500,000"、"1.5m"、"250k"、"500c"）为 Long。
     * 无法解析或 <= 0 返回 null（纯 "0" 返回 0L）。
     */
    fun parseAmount(raw: String): Long? {
        val normalized = raw.replace(",", "").trim()
        if (normalized.isEmpty()) return null
        val match = AMOUNT_REGEX.matchEntire(normalized) ?: return null
        val numberPart = match.groupValues[1]
        val unit = match.groupValues[2].lowercase(Locale.US)
        val base = numberPart.toBigDecimalOrNull() ?: return null
        val multiplier = when (unit) {
            "m" -> BigDecimal(1_000_000L)
            "k" -> BigDecimal(1_000L)
            else -> BigDecimal.ONE
        }
        val result = base.multiply(multiplier).setScale(0, RoundingMode.HALF_UP)
        if (result < BigDecimal.ZERO || result > BigDecimal(Long.MAX_VALUE)) return null
        return result.toLong()
    }

    /**
     * 将大额数值转为易读的简写提示（如 1,500,000 -> "1.5m"，250,000 -> "250k"），小于 1,000 返回 null。
     */
    fun formatCompactSuffix(amount: Long): String? {
        return when {
            amount >= 1_000_000L -> {
                val v = BigDecimal(amount)
                    .divide(BigDecimal(1_000_000L), 3, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
                "${v}m"
            }
            amount >= 1_000L -> {
                val v = BigDecimal(amount)
                    .divide(BigDecimal(1_000L), 3, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
                "${v}k"
            }
            else -> null
        }
    }

    /**
     * 生成输入框下方的实时预览文本，例如 "= 1,500,000 Credits (1.5m)"。
     */
    fun formatAmountPreview(amount: Long, unitLabel: String): String {
        val grouped = NumberFormat.getIntegerInstance(Locale.US).format(amount)
        val compact = formatCompactSuffix(amount)
        val unitPart = if (unitLabel.isNotBlank()) " $unitLabel" else ""
        return if (compact != null) {
            "= $grouped$unitPart ($compact)"
        } else {
            "= $grouped$unitPart"
        }
    }

    /**
     * 按 HVU 格式生成附件清单块。无附件时返回空字符串。
     */
    fun formatAttachmentBlock(
        attachments: List<MailAttachment>,
        codAmount: Long = 0L,
    ): String {
        if (attachments.isEmpty()) return ""
        val fmt = NumberFormat.getIntegerInstance(Locale.US)
        val lines = buildList {
            attachments.forEach { att ->
                when (att.type) {
                    MailAttachmentType.EQUIPMENT -> {
                        val eid = att.equipId?.takeIf { it.isNotBlank() }
                        if (eid != null) {
                            add("[$eid] ${att.name}")
                        } else {
                            add(att.name)
                        }
                    }
                    MailAttachmentType.ITEM -> {
                        add("${fmt.format(att.count)} x ${att.name}")
                    }
                    MailAttachmentType.CREDITS -> {
                        add("${fmt.format(att.count)} x Credits")
                    }
                    MailAttachmentType.HATH -> {
                        add("${fmt.format(att.count)} x Hath")
                    }
                }
            }
        }
        return buildString {
            append(ATTACHMENT_HEADER)
            append("\n\n")
            lines.forEach { line ->
                append(line)
                append('\n')
            }
            if (codAmount > 0L) {
                append("\nCoD: ")
                append(fmt.format(codAmount))
                append(" Credits\n")
            }
            append('\n')
            append(ATTACHMENT_FOOTER)
        }
    }

    /**
     * 将附件清单追加到邮件正文末尾（若正文已包含 ATTACHMENT_HEADER 则不重复追加）。
     */
    fun buildBodyWithAttachments(
        rawBody: String,
        attachments: List<MailAttachment>,
        codAmount: Long = 0L,
        autoAppend: Boolean = true,
    ): String {
        if (!autoAppend || attachments.isEmpty()) return rawBody
        if (rawBody.contains(ATTACHMENT_HEADER)) return rawBody
        val block = formatAttachmentBlock(attachments, codAmount)
        if (block.isEmpty()) return rawBody
        val trimmedEnd = rawBody.trimEnd()
        return if (trimmedEnd.isEmpty()) {
            block
        } else {
            "$trimmedEnd\n\n$block"
        }
    }

    /**
     * 整数部分千位分隔格式化（供 VisualTransformation 及单元测试复用）：
     * - "1500000" -> "1,500,000"
     * - "1500.5k" -> "1,500.5k"
     * - "1.5m" -> "1.5m"
     */
    fun formatWithThousandSeparators(raw: String): String {
        if (raw.isEmpty()) return raw
        val intEnd = raw.indexOfFirst { !it.isDigit() }.let { if (it < 0) raw.length else it }
        if (intEnd <= 3) return raw
        val intPart = raw.substring(0, intEnd)
        val suffix = raw.substring(intEnd)
        val sb = StringBuilder(raw.length + intEnd / 3)
        for (i in intPart.indices) {
            if (i > 0 && (intEnd - i) % 3 == 0) {
                sb.append(',')
            }
            sb.append(intPart[i])
        }
        sb.append(suffix)
        return sb.toString()
    }
}

/**
 * 为金额/数量输入框提供实时千位逗号分隔显示，同时保留小数点与 k/m/c 后缀及准确的光标映射。
 */
class AmountThousandSeparatorTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val transformed = MoogleMailComposeHelper.formatWithThousandSeparators(original)
        if (transformed == original) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        // 构建双向精确索引映射表
        val origToTrans = IntArray(original.length + 1)
        val transToOrig = IntArray(transformed.length + 1)
        var origIdx = 0
        var transIdx = 0
        while (origIdx < original.length && transIdx < transformed.length) {
            if (transformed[transIdx] == ',' && original[origIdx] != ',') {
                transToOrig[transIdx] = origIdx
                transIdx++
            } else {
                origToTrans[origIdx] = transIdx
                transToOrig[transIdx] = origIdx
                origIdx++
                transIdx++
            }
        }
        while (origIdx <= original.length) {
            origToTrans[origIdx] = transformed.length
            origIdx++
        }
        while (transIdx <= transformed.length) {
            transToOrig[transIdx] = original.length
            transIdx++
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, original.length)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrig[offset.coerceIn(0, transformed.length)]
            }
        }
        return TransformedText(AnnotatedString(transformed), mapping)
    }
}
