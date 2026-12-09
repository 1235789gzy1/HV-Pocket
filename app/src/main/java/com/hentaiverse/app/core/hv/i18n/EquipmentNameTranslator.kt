package com.hentaiverse.app.core.hv.i18n

/**
 * 装备名称识别与中文组合翻译器（纯算法逻辑，与词表 [EquipmentDictZh] / [ItemDictZh] 解耦）。
 *
 * 新增武器/防具种类、品质、前缀、材质或后缀时，仅需编辑 [EquipmentDictZh]，无需改动本文件。
 */
internal object EquipmentNameTranslator {

    private val ofRegex = Regex("""\s+of\s+(?:the\s+)?(.+)$""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    /**
     * Returns true if [name] looks like a HentaiVerse equipment name rather than a regular item.
     */
    fun isEquipmentName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        if (ItemDictZh.itemsLower.containsKey(lower)) return false
        val firstWord = lower.substringBefore(' ')
        if (!EquipmentDictZh.qualities.containsKey(firstWord)) return false
        val body = ofRegex.replace(trimmed, "").trim()
        val words = body.split(whitespaceRegex).drop(1)
        if (words.isEmpty()) return false
        val bodyLower = words.joinToString(" ").lowercase()
        if (EquipmentDictZh.multiWordTypes.keys.any { bodyLower.contains(it) }) return true
        return words.any { w ->
            val wl = w.lowercase()
            EquipmentDictZh.singleWordTypes.containsKey(wl) || EquipmentDictZh.materials.containsKey(wl)
        }
    }

    /**
     * Parse and compose a HentaiVerse equipment name into natural Chinese order, e.g.:
     * `"Legendary Tempestuous Redwood Staff of Destruction"` -> `"传奇 疾风 红木法杖 (毁灭)"`.
     *
     * Returns `null` if [name] is a regular item or cannot be recognized as an equipment name.
     */
    fun translate(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        if (ItemDictZh.itemsLower.containsKey(trimmed.lowercase())) return null

        // 1. Extract optional suffix ("of [the] ...")
        var suffixZh: String? = null
        var corePart = trimmed
        val ofMatch = ofRegex.find(trimmed)
        if (ofMatch != null) {
            val suffixKey = ofMatch.groupValues[1].trim().lowercase()
            val mapped = EquipmentDictZh.suffixes[suffixKey]
            if (mapped != null) {
                suffixZh = mapped
                corePart = trimmed.substring(0, ofMatch.range.first).trim()
            }
        }

        val tokens = corePart.split(whitespaceRegex).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null

        var idx = 0
        // 2. Extract optional leading quality
        val qualityZh = EquipmentDictZh.qualities[tokens[0].lowercase()]
        if (qualityZh != null) {
            idx = 1
        }

        // 3. Parse middle tokens (prefixes, materials, weapon/armor types, legacy modifiers, unknown)
        val prefixParts = mutableListOf<String>()
        val itemParts = mutableListOf<String>()
        val trailingParts = mutableListOf<String>()
        var matchedEquipTypeOrMaterial = false

        while (idx < tokens.size) {
            // Try 2-word phrase first (e.g., "Kite Shield", "Tower Shield", "Force Shield", "Power Armor", "Great Mace")
            if (idx + 1 < tokens.size) {
                val twoWord = "${tokens[idx].lowercase()} ${tokens[idx + 1].lowercase()}"
                val multiZh = EquipmentDictZh.multiWordTypes[twoWord]
                if (multiZh != null) {
                    itemParts.add(multiZh)
                    matchedEquipTypeOrMaterial = true
                    idx += 2
                    continue
                }
            }

            val rawToken = tokens[idx]
            val lower = rawToken.lowercase()

            when {
                // Hyphenated legacy tokens like "Gold-trimmed" or "Amber-tipped"
                lower.contains('-') -> {
                    val parts = rawToken.split('-', limit = 2)
                    val left = EquipmentDictZh.prefixes[parts[0].lowercase()]
                        ?: EquipmentDictZh.materials[parts[0].lowercase()]
                    val right = EquipmentDictZh.legacyModifiers[parts[1].lowercase()]
                    if (left != null && right != null) {
                        prefixParts.add("$left$right")
                    } else if (itemParts.isEmpty()) {
                        prefixParts.add(rawToken)
                    } else {
                        trailingParts.add(rawToken)
                    }
                }
                EquipmentDictZh.materials.containsKey(lower) -> {
                    itemParts.add(EquipmentDictZh.materials.getValue(lower))
                    matchedEquipTypeOrMaterial = true
                }
                EquipmentDictZh.singleWordTypes.containsKey(lower) -> {
                    itemParts.add(EquipmentDictZh.singleWordTypes.getValue(lower))
                    matchedEquipTypeOrMaterial = true
                }
                EquipmentDictZh.prefixes.containsKey(lower) -> {
                    prefixParts.add(EquipmentDictZh.prefixes.getValue(lower))
                }
                EquipmentDictZh.legacyModifiers.containsKey(lower) -> {
                    prefixParts.add(EquipmentDictZh.legacyModifiers.getValue(lower))
                }
                else -> {
                    if (itemParts.isEmpty()) prefixParts.add(rawToken) else trailingParts.add(rawToken)
                }
            }
            idx++
        }

        if (!matchedEquipTypeOrMaterial && !(qualityZh != null && suffixZh != null)) {
            return null
        }

        val sections = mutableListOf<String>()
        if (qualityZh != null) sections.add(qualityZh)
        if (prefixParts.isNotEmpty()) sections.add(prefixParts.joinToString(" "))
        if (itemParts.isNotEmpty()) sections.add(itemParts.joinToString(""))
        if (trailingParts.isNotEmpty()) sections.add(trailingParts.joinToString(" "))
        if (suffixZh != null) sections.add("($suffixZh)")

        return sections.joinToString(" ").ifEmpty { null }
    }
}
