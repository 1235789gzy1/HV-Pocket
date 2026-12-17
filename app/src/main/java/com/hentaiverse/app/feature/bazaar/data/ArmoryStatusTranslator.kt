package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.EquipmentNameTranslator

/**
 * 军械库操作结果（分解 / 出售 / 改造）的提示文本翻译器。
 *
 * 服务器返回的是多行英文，例如：
 * ```
 * Salvaged Magnificent Kevlar Breastplate of Stoneskin
 * Acquired 10x High-Grade Leather
 * Acquired 2x Energy Cell
 * Sold the salvage remains for 711 Credits
 * ```
 * 这里按行就地翻译，未知行原样保留（不会丢信息）。
 */
object ArmoryStatusTranslator {

    private val acquiredRegex = Regex("""^Acquired\s+(\d+)\s*x\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val soldSalvageRegex = Regex(
        """^Sold the salvage remains for\s+([\d,]+)\s*Credits?$""",
        RegexOption.IGNORE_CASE,
    )
    private val soldRegex = Regex("""^Sold\s+(.+?)\s+for\s+([\d,]+)\s*Credits?$""", RegexOption.IGNORE_CASE)

    private val gradePrefixes = listOf(
        "High-Grade " to "高级",
        "Mid-Grade " to "中级",
        "Low-Grade " to "初级",
    )

    private val materialZh = mapOf(
        "metals" to "金属", "metal" to "金属",
        "leather" to "皮革",
        "cloth" to "布料",
        "wood" to "木材",
        "energy cell" to "能量电池",
        "scrap metal" to "金属碎料",
        "scrap leather" to "皮革碎料",
        "scrap cloth" to "布料碎料",
        "scrap wood" to "木材碎料",
    )

    /** 翻译整段状态消息（保持原有换行）。 */
    fun translate(raw: String, language: String): String {
        if (raw.isBlank() || !language.startsWith("zh")) return raw
        return raw.split("\n").joinToString("\n") { line -> translateLine(line) }
    }

    private fun translateLine(line: String): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return line

        when {
            trimmed.startsWith("Salvaged ", ignoreCase = true) -> {
                val name = trimmed.substring("Salvaged ".length).trim()
                return "已分解 " + translateEquipName(name)
            }
            trimmed.startsWith("Acquired ", ignoreCase = true) -> {
                val m = acquiredRegex.find(trimmed) ?: return line
                val count = m.groupValues[1]
                val mat = translateMaterial(m.groupValues[2].trim())
                return "获得 ${count}x $mat"
            }
            soldSalvageRegex.matches(trimmed) -> {
                val m = soldSalvageRegex.find(trimmed) ?: return line
                return "出售分解残骸，获得 ${m.groupValues[1]} Credits"
            }
            soldRegex.matches(trimmed) -> {
                val m = soldRegex.find(trimmed) ?: return line
                return "已出售 ${translateEquipName(m.groupValues[1].trim())}，获得 ${m.groupValues[2]} Credits"
            }
        }
        return line
    }

    /** 装备名翻译：优先整套中文组合（品质+前缀+材质+类型+后缀），否则退回装备词典。 */
    private fun translateEquipName(raw: String): String {
        if (raw.isBlank()) return raw
        EquipmentNameTranslator.translate(raw)?.let { return it }
        val viaDict = HvDictionary.equipment(raw, "zh")
        return viaDict.ifBlank { raw }
    }

    /** 材料名翻译：高级/中级/初级 + 类别，未知材料保持原文。 */
    private fun translateMaterial(raw: String): String {
        var rest = raw
        var grade = ""
        for ((prefix, zh) in gradePrefixes) {
            if (rest.startsWith(prefix, ignoreCase = true)) {
                grade = zh
                rest = rest.substring(prefix.length)
                break
            }
        }
        val trimmed = rest.trim()
        val directZh = materialZh[trimmed.lowercase()]
            ?: HvDictionary.item(trimmed, "zh").takeIf { it != trimmed }
        if (directZh != null) return grade + directZh
        if (trimmed.startsWith("Scrap ", ignoreCase = true)) {
            val base = trimmed.substring("Scrap ".length).trim()
            val baseZh = materialZh[base.lowercase()]
                ?: HvDictionary.item(base, "zh").takeIf { it != base }
            if (baseZh != null) return "${grade}${baseZh}碎料"
        }
        return raw
    }
}
