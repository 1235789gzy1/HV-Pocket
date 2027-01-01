package com.hv.pocket.feature.character.domain

import com.hv.pocket.core.hv.i18n.AbilityDictZh
import com.hv.pocket.feature.character.data.AbilitySlotEntry
import com.hv.pocket.feature.character.data.EquipmentSlotItem
import java.util.Locale

/**
 * 装备 ↔ 角色技能（?s=Character&ss=ab）一致性检查器。
 *
 * HentaiVerse 规则：
 * - 布甲 / 轻甲 / 重甲精通技能需要当前穿戴至少 **3 件** 对应护甲才能生效；
 * - 单手 / 双手 / 双持 / 二天一流 / 法杖精通技能需要当前武器形态完全匹配才能生效。
 *
 * 用于在装备页与一键换装后及时提醒用户：当前装备套装变化已导致部分已槽位技能失效。
 */
object GearAbilityConsistencyChecker {

    enum class ActiveArmorSet(
        val requiredCategoryEn: String?,
        val zhLabel: String,
        val enLabel: String,
    ) {
        CLOTH("Cloth Armor", "布甲套", "Cloth Armor"),
        LIGHT("Light Armor", "轻甲套", "Light Armor"),
        HEAVY("Heavy Armor", "重甲套", "Heavy Armor"),
        MIXED_OR_NONE(null, "混搭/不足3件", "Mixed (<3 pcs)"),
    }

    enum class ActiveWeaponStyle(
        val requiredCategoryEn: String?,
        val zhLabel: String,
        val enLabel: String,
    ) {
        ONE_HANDED("One-handed", "单手流", "One-handed"),
        TWO_HANDED("Two-handed", "双手流", "Two-handed"),
        DUAL_WIELD("Dual-wielding", "双持流", "Dual-wielding"),
        NITEN("Niten Ichiryuu", "二天一流", "Niten Ichiryuu"),
        STAFF("Staff", "法杖流", "Staff"),
        NONE(null, "未装备武器", "No Weapon"),
    }

    enum class MismatchKind {
        ARMOR,
        WEAPON,
    }

    data class AbilityMismatchItem(
        val kind: MismatchKind,
        val abilityNameEn: String,
        val abilityNameZh: String,
        val requiredCategoryEn: String,
        val requiredCategoryZh: String,
        val currentGearZh: String,
        val currentGearEn: String,
        val isMissing: Boolean = false,
    )

    data class GearAbilityConsistencyReport(
        val activeArmorSet: ActiveArmorSet,
        val armorCounts: Map<ActiveArmorSet, Int>,
        val activeWeaponStyle: ActiveWeaponStyle,
        val mismatches: List<AbilityMismatchItem>,
    ) {
        val hasMismatches: Boolean get() = mismatches.isNotEmpty()
    }

    private val ARMOR_CATEGORIES = setOf("Cloth Armor", "Light Armor", "Heavy Armor")
    private val WEAPON_CATEGORIES = setOf(
        "One-handed",
        "Two-handed",
        "Dual-wielding",
        "Niten Ichiryuu",
        "Staff",
    )
    private val NITEN_COMPATIBLE_ABILITIES = setOf(
        "2h damage",
        "dw accuracy",
        "2h parry",
        "dw crit",
    )

    fun check(
        equipmentSlots: List<EquipmentSlotItem>,
        abilitySlots: List<AbilitySlotEntry>,
    ): GearAbilityConsistencyReport {
        val (activeArmor, armorCounts) = detectActiveArmorSet(equipmentSlots)
        val totalEquippedArmor = armorCounts.values.sum()
        val activeWeapon = detectActiveWeaponStyle(equipmentSlots)

        val mismatches = mutableListOf<AbilityMismatchItem>()
        var hasMatchingArmorAbility = false
        var hasMatchingWeaponAbility = false

        for (slot in abilitySlots) {
            if (slot.isLocked || slot.isEmpty || slot.name.isBlank()) continue
            val rawName = slot.name.trim()
            val categoryEn = resolveAbilityCategoryEn(rawName) ?: continue
            val nameZh = AbilityDictZh.displayName(rawName, "zh")
            val catZh = AbilityDictZh.displayCategory(categoryEn, "zh")

            when {
                categoryEn in ARMOR_CATEGORIES -> {
                    // 空护甲槽（未穿戴任何护甲，例如空白的 SET 2）忽略提示，避免误报
                    if (totalEquippedArmor == 0) continue
                    if (activeArmor.requiredCategoryEn == categoryEn) {
                        hasMatchingArmorAbility = true
                    } else {
                        val currentZh = buildArmorSummaryZh(activeArmor, armorCounts)
                        val currentEn = buildArmorSummaryEn(activeArmor, armorCounts)
                        mismatches += AbilityMismatchItem(
                            kind = MismatchKind.ARMOR,
                            abilityNameEn = rawName,
                            abilityNameZh = nameZh,
                            requiredCategoryEn = categoryEn,
                            requiredCategoryZh = catZh,
                            currentGearZh = currentZh,
                            currentGearEn = currentEn,
                        )
                    }
                }
                categoryEn in WEAPON_CATEGORIES -> {
                    // 空武器槽（主副手未装备任何武器，例如空白的 SET 2）忽略提示，避免误报
                    if (activeWeapon == ActiveWeaponStyle.NONE) continue
                    // HV 二天一流树实际复用 2H Damage / DW Accuracy / 2H Parry / DW Crit 四项技能
                    val validForNiten = activeWeapon == ActiveWeaponStyle.NITEN &&
                        rawName.lowercase(Locale.ROOT) in NITEN_COMPATIBLE_ABILITIES
                    if (validForNiten || activeWeapon.requiredCategoryEn == categoryEn) {
                        hasMatchingWeaponAbility = true
                    } else {
                        mismatches += AbilityMismatchItem(
                            kind = MismatchKind.WEAPON,
                            abilityNameEn = rawName,
                            abilityNameZh = nameZh,
                            requiredCategoryEn = categoryEn,
                            requiredCategoryZh = catZh,
                            currentGearZh = activeWeapon.zhLabel,
                            currentGearEn = activeWeapon.enLabel,
                        )
                    }
                }
            }
        }

        // 缺失检测：当已穿戴成型护甲套（≥3 件）或已装备武器，但技能栏里完全没有对应护甲/武器精通技能时同样提醒！
        val armorCatEn = activeArmor.requiredCategoryEn
        if (armorCatEn != null && !hasMatchingArmorAbility && mismatches.none { it.kind == MismatchKind.ARMOR }) {
            val catZh = AbilityDictZh.displayCategory(armorCatEn, "zh")
            mismatches += AbilityMismatchItem(
                kind = MismatchKind.ARMOR,
                abilityNameEn = "Missing $armorCatEn abilities",
                abilityNameZh = "未装备${catZh}技能组",
                requiredCategoryEn = armorCatEn,
                requiredCategoryZh = catZh,
                currentGearZh = buildArmorSummaryZh(activeArmor, armorCounts),
                currentGearEn = buildArmorSummaryEn(activeArmor, armorCounts),
                isMissing = true,
            )
        }
        val weaponCatEn = activeWeapon.requiredCategoryEn
        if (weaponCatEn != null && !hasMatchingWeaponAbility && mismatches.none { it.kind == MismatchKind.WEAPON }) {
            val catZh = AbilityDictZh.displayCategory(weaponCatEn, "zh")
            mismatches += AbilityMismatchItem(
                kind = MismatchKind.WEAPON,
                abilityNameEn = "Missing $weaponCatEn abilities",
                abilityNameZh = "未装备${catZh}技能组",
                requiredCategoryEn = weaponCatEn,
                requiredCategoryZh = catZh,
                currentGearZh = activeWeapon.zhLabel,
                currentGearEn = activeWeapon.enLabel,
                isMissing = true,
            )
        }

        return GearAbilityConsistencyReport(
            activeArmorSet = activeArmor,
            armorCounts = armorCounts,
            activeWeaponStyle = activeWeapon,
            mismatches = mismatches,
        )
    }

    internal fun detectActiveArmorSet(
        slots: List<EquipmentSlotItem>,
    ): Pair<ActiveArmorSet, Map<ActiveArmorSet, Int>> {
        var cloth = 0
        var light = 0
        var heavy = 0

        slots.forEachIndexed { idx, slot ->
            val logicalSlot = toLogicalSlot(slot.slotId, slot.slotName, idx)
            if (logicalSlot !in 3..7) return@forEachIndexed
            if (slot.isEmpty || slot.isUnavailable || slot.itemName.isBlank()) return@forEachIndexed

            when (classifyArmorPiece(slot)) {
                ActiveArmorSet.CLOTH -> cloth++
                ActiveArmorSet.LIGHT -> light++
                ActiveArmorSet.HEAVY -> heavy++
                ActiveArmorSet.MIXED_OR_NONE -> Unit
            }
        }

        val counts = mapOf(
            ActiveArmorSet.CLOTH to cloth,
            ActiveArmorSet.LIGHT to light,
            ActiveArmorSet.HEAVY to heavy,
        )
        val active = when {
            cloth >= 3 -> ActiveArmorSet.CLOTH
            light >= 3 -> ActiveArmorSet.LIGHT
            heavy >= 3 -> ActiveArmorSet.HEAVY
            else -> ActiveArmorSet.MIXED_OR_NONE
        }
        return active to counts
    }

    internal fun detectActiveWeaponStyle(slots: List<EquipmentSlotItem>): ActiveWeaponStyle {
        var mainSlot: EquipmentSlotItem? = null
        var offSlot: EquipmentSlotItem? = null
        slots.forEachIndexed { idx, slot ->
            when (toLogicalSlot(slot.slotId, slot.slotName, idx)) {
                1 -> mainSlot = slot
                2 -> offSlot = slot
            }
        }

        val main = mainSlot?.takeIf { !it.isEmpty && !it.isUnavailable && it.itemName.isNotBlank() }
            ?: return ActiveWeaponStyle.NONE
        val off = offSlot?.takeIf { !it.isEmpty && !it.isUnavailable && it.itemName.isNotBlank() }

        // HV 中 Katana(太刀) 本身属于 Two-handed 类别，装备「主手太刀 + 副手胁差」即激活二天一流，
        // 必须优先于 mainKind == TWO_HANDED 判断，否则二天一流会被误判成双手流！
        val mainLower = main.itemName.lowercase(Locale.ROOT)
        val offLower = off?.itemName?.lowercase(Locale.ROOT).orEmpty()
        if (mainLower.contains("katana") && offLower.contains("wakizashi")) {
            return ActiveWeaponStyle.NITEN
        }

        val mainKind = classifyWeaponSlot(main)
        val offKind = off?.let { classifyWeaponSlot(it) } ?: WeaponSlotKind.NONE

        return when (mainKind) {
            WeaponSlotKind.STAFF -> ActiveWeaponStyle.STAFF
            WeaponSlotKind.TWO_HANDED -> ActiveWeaponStyle.TWO_HANDED
            WeaponSlotKind.ONE_HANDED -> when (offKind) {
                WeaponSlotKind.ONE_HANDED -> ActiveWeaponStyle.DUAL_WIELD
                else -> ActiveWeaponStyle.ONE_HANDED
            }
            WeaponSlotKind.SHIELD, WeaponSlotKind.NONE -> ActiveWeaponStyle.NONE
        }
    }

    private enum class WeaponSlotKind {
        ONE_HANDED,
        TWO_HANDED,
        STAFF,
        SHIELD,
        NONE,
    }

    private fun classifyArmorPiece(slot: EquipmentSlotItem): ActiveArmorSet {
        val cat = slot.inlineDetail?.category.orEmpty().lowercase(Locale.ROOT)
        when {
            cat.contains("cloth") -> return ActiveArmorSet.CLOTH
            cat.contains("light") -> return ActiveArmorSet.LIGHT
            cat.contains("heavy") -> return ActiveArmorSet.HEAVY
        }
        val name = slot.itemName.lowercase(Locale.ROOT)
        return when {
            name.contains("cotton") || name.contains("phase") || name.contains("gossamer") ||
                name.contains("silk") || name.contains("robe") || name.contains("tunic") ||
                name.contains("slippers") || name.contains("sandals") -> ActiveArmorSet.CLOTH
            name.contains("kevlar") || name.contains("shade") || name.contains("leather") ||
                name.contains("dragonhide") -> ActiveArmorSet.LIGHT
            name.contains("power ") || name.contains("plate") || name.contains("chainmail") ||
                name.contains("scale ") || name.contains("cuirass") || name.contains("gauntlets") ||
                name.contains("greaves") || name.contains("sabatons") || name.contains("sollerets") -> ActiveArmorSet.HEAVY
            else -> ActiveArmorSet.MIXED_OR_NONE
        }
    }

    private fun classifyWeaponSlot(slot: EquipmentSlotItem): WeaponSlotKind {
        val cat = slot.inlineDetail?.category.orEmpty().lowercase(Locale.ROOT)
        when {
            cat.contains("staff") -> return WeaponSlotKind.STAFF
            cat.contains("shield") -> return WeaponSlotKind.SHIELD
            cat.contains("two-handed") || cat.contains("2h") -> return WeaponSlotKind.TWO_HANDED
            cat.contains("one-handed") || cat.contains("1h") -> return WeaponSlotKind.ONE_HANDED
        }
        val name = slot.itemName.lowercase(Locale.ROOT)
        return when {
            name.contains("staff") -> WeaponSlotKind.STAFF
            name.contains("shield") || name.contains("buckler") || name.contains("kite") -> WeaponSlotKind.SHIELD
            TWO_HANDED_NAMES.any { name.contains(it) } -> WeaponSlotKind.TWO_HANDED
            ONE_HANDED_NAMES.any { name.contains(it) } -> WeaponSlotKind.ONE_HANDED
            else -> WeaponSlotKind.NONE
        }
    }

    internal fun isArmorCategory(categoryEn: String?): Boolean = categoryEn in ARMOR_CATEGORIES
    internal fun isWeaponCategory(categoryEn: String?): Boolean = categoryEn in WEAPON_CATEGORIES

    internal fun resolveAbilityCategoryEn(rawName: String): String? {
        AbilityDictZh.findMeta(rawName)?.categoryEn?.let { return it }
        val lower = rawName.trim().lowercase(Locale.ROOT)
        return when {
            lower.startsWith("cloth ") -> "Cloth Armor"
            lower.startsWith("light ") -> "Light Armor"
            lower.startsWith("heavy ") -> "Heavy Armor"
            lower.startsWith("1h ") -> "One-handed"
            lower.startsWith("2h ") -> "Two-handed"
            lower.startsWith("dw ") -> "Dual-wielding"
            lower.startsWith("niten ") -> "Niten Ichiryuu"
            lower.startsWith("staff ") -> "Staff"
            else -> null
        }
    }

    private fun buildArmorSummaryZh(
        active: ActiveArmorSet,
        counts: Map<ActiveArmorSet, Int>,
    ): String {
        val n = counts[active] ?: 0
        return when (active) {
            ActiveArmorSet.CLOTH -> "布甲套(${n}件)"
            ActiveArmorSet.LIGHT -> "轻甲套(${n}件)"
            ActiveArmorSet.HEAVY -> "重甲套(${n}件)"
            ActiveArmorSet.MIXED_OR_NONE -> {
                val parts = buildList {
                    counts[ActiveArmorSet.CLOTH]?.takeIf { it > 0 }?.let { add("布${it}") }
                    counts[ActiveArmorSet.LIGHT]?.takeIf { it > 0 }?.let { add("轻${it}") }
                    counts[ActiveArmorSet.HEAVY]?.takeIf { it > 0 }?.let { add("重${it}") }
                }
                if (parts.isEmpty()) "未穿护甲" else "混搭(${parts.joinToString("/")}, 不足3件)"
            }
        }
    }

    private fun buildArmorSummaryEn(
        active: ActiveArmorSet,
        counts: Map<ActiveArmorSet, Int>,
    ): String {
        val n = counts[active] ?: 0
        return when (active) {
            ActiveArmorSet.CLOTH -> "Cloth ($n pcs)"
            ActiveArmorSet.LIGHT -> "Light ($n pcs)"
            ActiveArmorSet.HEAVY -> "Heavy ($n pcs)"
            ActiveArmorSet.MIXED_OR_NONE -> {
                val parts = buildList {
                    counts[ActiveArmorSet.CLOTH]?.takeIf { it > 0 }?.let { add("Cloth $it") }
                    counts[ActiveArmorSet.LIGHT]?.takeIf { it > 0 }?.let { add("Light $it") }
                    counts[ActiveArmorSet.HEAVY]?.takeIf { it > 0 }?.let { add("Heavy $it") }
                }
                if (parts.isEmpty()) "No armor" else "Mixed (${parts.joinToString("/")}, <3 pcs)"
            }
        }
    }

    private fun toLogicalSlot(hvSlotId: Int, slotName: String, fallbackIndex: Int): Int = when (hvSlotId) {
        1 -> 1
        2 -> 2
        13 -> 3
        11 -> 4
        14 -> 5
        12 -> 6
        15 -> 7
        else -> {
            val n = slotName.lowercase(Locale.ROOT)
            when {
                n.contains("main") -> 1
                n.contains("off") -> 2
                n.contains("helm") || n.contains("head") -> 3
                n.contains("body") -> 4
                n.contains("hand") -> 5
                n.contains("leg") -> 6
                n.contains("feet") || n.contains("foot") -> 7
                else -> (fallbackIndex + 1).coerceIn(1, 7)
            }
        }
    }

    private val TWO_HANDED_NAMES = listOf(
        "longsword", "greatsword", "battleaxe", "halberd", "scythe", "maul",
        "estoc", "claymore", "zweihander", "nodachi", "katana", "two-handed", "mace",
    )

    private val ONE_HANDED_NAMES = listOf(
        "shortsword", "wakizashi", "rapier", "dagger", "dirk",
        "club", "axe", "sword", "one-handed",
    )
}
