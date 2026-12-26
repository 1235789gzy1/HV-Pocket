package com.hv.pocket.feature.bazaar.data

import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.EquipmentNameTranslator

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
        """^Sold the salvage remains for\s+([\d,]+)\s*Credits?[:.]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val soldBulkRegex = Regex(
        """^Sold\s+(\d+)\s+(?:equipment|items?)\s+for\s+([\d,]+)\s*Credits?([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val soldRegex = Regex(
        """^Sold\s+(.+?)\s+for\s+([\d,]+)\s*Credits?[:.]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val purchasedBulkRegex = Regex(
        """^(?:Purchased|Bought)\s+(\d+)\s+(?:equipment|items?)\s+for\s+([\d,]+)\s*Credits?([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val purchasedRegex = Regex(
        """^(?:Purchased|Bought)\s+(.+?)\s+for\s+([\d,]+)\s*Credits?[:.]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val bondedBulkRegex = Regex(
        """^(?:Bonded with|Soulbound|Bound)\s+(\d+)\s+(?:equipment|items?)([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val bondedRegex = Regex(
        """^(?:Bonded with|Soulbound|Bound)\s+(.+?)[:.]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val repairedBulkWithCostRegex = Regex(
        """^Repaired\s+(\d+)\s+(?:equipment|items?)\s+for\s+([\d,]+)\s*Credits?([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val repairedBulkRegex = Regex(
        """^Repaired\s+(\d+)\s+(?:equipment|items?)([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val repairedWithCostRegex = Regex(
        """^Repaired\s+(.+?)\s+for\s+([\d,]+)\s*Credits?[:.]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val repairedRegex = Regex("""^Repaired\s+(.+?)[:.]?$""", RegexOption.IGNORE_CASE)
    private val salvagedBulkRegex = Regex(
        """^Salvaged\s+(\d+)\s+(?:equipment|items?)([:.]?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val inlineSplitRegex = Regex(
        """(?<=.)\s+(?=(?:Salvaged|Acquired|Sold|Bonded with|Soulbound|Repaired|Purchased|Bought)\s+)""",
    )

    private val gradePrefixes = listOf(
        "High-Grade " to "高级",
        "Mid-Grade " to "中级",
        "Low-Grade " to "低级",
    )

    private val materialZh = mapOf(
        "metals" to "金属", "metal" to "金属",
        "leather" to "皮革",
        "cloth" to "布料",
        "wood" to "木材",
        "energy cell" to "能量元",
        "scrap metal" to "废金属",
        "scrap leather" to "废皮革",
        "scrap cloth" to "废布料",
        "scrap wood" to "废木材",
    )

    private val fallbackActionZh = mapOf(
        "organize equipment" to "装备整理已完成",
        "organize" to "装备整理已完成",
        "repair equipment" to "装备修理已完成",
        "repair" to "装备修理已完成",
        "sell equipment" to "装备出售已完成",
        "sell" to "装备出售已完成",
        "salvage equipment" to "装备分解已完成",
        "salvage" to "装备分解已完成",
        "soulbind equipment" to "灵魂绑定已完成",
        "soulbind" to "灵魂绑定已完成",
        "purchase equipment" to "装备购买已完成",
        "purchase" to "装备购买已完成",
    )

    /** 翻译整段状态消息（保持原有换行，并兜底拆分被压成单行的多条批量消息）。 */
    fun translate(raw: String, language: String): String {
        if (raw.isBlank() || !language.startsWith("zh")) return raw
        fallbackActionZh[raw.trim().lowercase()]?.let { return it }
        val normalized = raw.replace(inlineSplitRegex, "\n")
        return normalized.split("\n").joinToString("\n") { line -> translateLine(line) }
    }

    private fun translateLine(line: String): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return line

        when {
            trimmed.equals("You do not have enough materials for this repair.", ignoreCase = true) -> {
                return "修复材料不足，无法完成修理。"
            }
            trimmed.equals("You do not have enough credits for this repair.", ignoreCase = true) -> {
                return "Credits 不足，无法完成修理。"
            }
            bondedBulkRegex.matches(trimmed) -> {
                val m = bondedBulkRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[2] == ":") "：" else ""
                return "已灵魂绑定 ${m.groupValues[1]} 件装备$suffix"
            }
            bondedRegex.matches(trimmed) -> {
                val m = bondedRegex.find(trimmed) ?: return line
                return "已灵魂绑定 " + translateEquipName(m.groupValues[1].trim())
            }
            repairedBulkWithCostRegex.matches(trimmed) -> {
                val m = repairedBulkWithCostRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[3] == ":") "：" else ""
                return "已修理 ${m.groupValues[1]} 件装备，花费 ${m.groupValues[2]} Credits$suffix"
            }
            repairedBulkRegex.matches(trimmed) -> {
                val m = repairedBulkRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[2] == ":") "：" else ""
                return "已修理 ${m.groupValues[1]} 件装备$suffix"
            }
            repairedWithCostRegex.matches(trimmed) -> {
                val m = repairedWithCostRegex.find(trimmed) ?: return line
                return "已修理 ${translateEquipName(m.groupValues[1].trim())}，花费 ${m.groupValues[2]} Credits"
            }
            repairedRegex.matches(trimmed) -> {
                val m = repairedRegex.find(trimmed) ?: return line
                return "已修理 " + translateEquipName(m.groupValues[1].trim())
            }
            salvagedBulkRegex.matches(trimmed) -> {
                val m = salvagedBulkRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[2] == ":") "：" else ""
                return "已分解 ${m.groupValues[1]} 件装备$suffix"
            }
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
            soldBulkRegex.matches(trimmed) -> {
                val m = soldBulkRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[3] == ":") "：" else ""
                return "已出售 ${m.groupValues[1]} 件装备，获得 ${m.groupValues[2]} Credits$suffix"
            }
            soldRegex.matches(trimmed) -> {
                val m = soldRegex.find(trimmed) ?: return line
                return "已出售 ${translateEquipName(m.groupValues[1].trim())}，获得 ${m.groupValues[2]} Credits"
            }
            purchasedBulkRegex.matches(trimmed) -> {
                val m = purchasedBulkRegex.find(trimmed) ?: return line
                val suffix = if (m.groupValues[3] == ":") "：" else ""
                return "已购买 ${m.groupValues[1]} 件装备，花费 ${m.groupValues[2]} Credits$suffix"
            }
            purchasedRegex.matches(trimmed) -> {
                val m = purchasedRegex.find(trimmed) ?: return line
                return "已购买 ${translateEquipName(m.groupValues[1].trim())}，花费 ${m.groupValues[2]} Credits"
            }
            EquipmentNameTranslator.isEquipmentName(trimmed) -> {
                return translateEquipName(trimmed)
            }
        }
        return line
    }

    /** 公开材料名翻译（供战前一键修理材料清单等处复用）。 */
    fun translateMaterial(raw: String, language: String): String {
        if (raw.isBlank() || !language.startsWith("zh")) return raw
        return translateMaterial(raw)
    }

    /** 装备名翻译：优先整套中文组合（品质+前缀+材质+类型+后缀），否则退回装备词典。 */
    private fun translateEquipName(raw: String): String {
        if (raw.isBlank()) return raw
        EquipmentNameTranslator.translate(raw)?.let { return it }
        val viaDict = HvDictionary.equipment(raw, "zh")
        return viaDict.ifBlank { raw }
    }

    /** 材料名翻译：优先统一走全应用物品词典 [HvDictionary.item]，确保与仓库/市场/结算完全一致。 */
    private fun translateMaterial(raw: String): String {
        val fullTrimmed = raw.trim()
        if (fullTrimmed.isEmpty()) return raw
        val fromDict = HvDictionary.item(fullTrimmed, "zh")
        if (fromDict != fullTrimmed) return fromDict

        var rest = fullTrimmed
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
            if (baseZh != null) return "${grade}废${baseZh}"
        }
        return raw
    }
}
