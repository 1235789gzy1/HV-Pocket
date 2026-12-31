package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterOverviewPage
import com.hv.pocket.feature.character.data.CharacterStatSection
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * HVU 风格法师伤害计算器与法师面板评分引擎。
 *
 * 数据来源：
 * - `?s=Character&ss=eq` 的 `#stats_scrollable`（切换套装或换装后实时更新）
 * - `?s=Character&ss=ch` 的角色概览（角色等级、主属性、魔法熟练度，作为补充回退）
 */
object MageDamageCalculator {

    enum class MageElement(
        val zhLabel: String,
        val enLabel: String,
        val isElemental: Boolean = true,
    ) {
        AUTO("自动", "Auto", true),
        FIRE("火", "Fire", true),
        COLD("冰", "Cold", true),
        ELEC("雷", "Elec", true),
        WIND("风", "Wind", true),
        HOLY("神圣", "Holy", false),
        DARK("黑暗", "Dark", false),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    /**
     * HV 怪物种族表：包含魔缓基准、各元素抗性修正、抵抗系数与血量系数。
     */
    enum class MonsterClass(
        val zhLabel: String,
        val enLabel: String,
        val baseMagicMit: Double,
        val resistMult: Double,
        val hpMult: Double,
        val elemMit: Map<MageElement, Double>,
    ) {
        ARTHROPOD(
            "节肢动物", "Arthropod",
            baseMagicMit = 38.2, resistMult = 2.50, hpMult = 1.00,
            elemMit = mapOf(
                MageElement.FIRE to -25.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 25.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        AVION(
            "鸟类", "Avion",
            baseMagicMit = 34.0, resistMult = 2.30, hpMult = 0.90,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to -25.0, MageElement.WIND to 25.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        BEAST(
            "野兽", "Beast",
            baseMagicMit = 35.0, resistMult = 2.20, hpMult = 1.05,
            elemMit = mapOf(
                MageElement.FIRE to -25.0, MageElement.COLD to 25.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        CELESTIAL(
            "天界生物", "Celestial",
            baseMagicMit = 42.0, resistMult = 2.80, hpMult = 1.15,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 50.0, MageElement.DARK to -25.0,
            ),
        ),
        DAIMON(
            "恶魔", "Daimon",
            baseMagicMit = 42.0, resistMult = 2.80, hpMult = 1.15,
            elemMit = mapOf(
                MageElement.FIRE to 25.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to -25.0, MageElement.DARK to 50.0,
            ),
        ),
        DRAGONKIN(
            "龙族", "Dragonkin",
            baseMagicMit = 40.0, resistMult = 2.65, hpMult = 1.25,
            elemMit = mapOf(
                MageElement.FIRE to 25.0, MageElement.COLD to -25.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        ELEMENTAL(
            "元素", "Elemental",
            baseMagicMit = 44.0, resistMult = 2.90, hpMult = 0.95,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        GIANT(
            "巨人", "Giant",
            baseMagicMit = 32.0, resistMult = 2.10, hpMult = 1.35,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to -25.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        HUMANOID(
            "人形", "Humanoid",
            baseMagicMit = 36.0, resistMult = 2.40, hpMult = 1.00,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        MECHANOID(
            "机械", "Mechanoid",
            baseMagicMit = 38.0, resistMult = 2.55, hpMult = 1.20,
            elemMit = mapOf(
                MageElement.FIRE to 25.0, MageElement.COLD to 0.0,
                MageElement.ELEC to -25.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        REPTILIAN(
            "爬行动物", "Reptilian",
            baseMagicMit = 35.0, resistMult = 2.30, hpMult = 1.05,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to -25.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to 0.0,
            ),
        ),
        SPRITE(
            "妖精", "Sprite",
            baseMagicMit = 41.0, resistMult = 2.75, hpMult = 0.85,
            elemMit = mapOf(
                MageElement.FIRE to 0.0, MageElement.COLD to 0.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to 0.0, MageElement.DARK to -25.0,
            ),
        ),
        UNDEAD(
            "亡灵", "Undead",
            baseMagicMit = 36.0, resistMult = 2.45, hpMult = 1.05,
            elemMit = mapOf(
                MageElement.FIRE to -25.0, MageElement.COLD to 25.0,
                MageElement.ELEC to 0.0, MageElement.WIND to 0.0,
                MageElement.HOLY to -25.0, MageElement.DARK to 50.0,
            ),
        ),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    /** 难度/DD 档位（DD0..DD5，每档 +6%，对应最高 30%）。 */
    enum class DdTier(val label: String, val bonusPercent: Int) {
        DD0("DD0 (0%)", 0),
        DD1("DD1 (6%)", 6),
        DD2("DD2 (12%)", 12),
        DD3("DD3 (18%)", 18),
        DD4("DD4 (24%)", 24),
        DD5("DD5 (30%)", 30),
    }

    /** 从角色装备页与概览页提取出的法师战斗面板快照。 */
    data class MageStatSnapshot(
        val playerLevel: Int = 1,
        val intelligence: Double = 0.0,
        val wisdom: Double = 0.0,
        val magicDamageBase: Double = 0.0,
        val spellDamageBonusPct: Double = 0.0,
        val magicAccuracy: Double = 0.0,
        val magicCritChancePct: Double = 5.0,
        val magicCritDamageMult: Double = 1.5,
        val castingSpeedPct: Double = 0.0,
        val elementalProf: Double = 0.0,
        val divineProf: Double = 0.0,
        val forbiddenProf: Double = 0.0,
        val deprecatingProf: Double = 0.0,
        val supportiveProf: Double = 0.0,
        val cureBonusPct: Double = 0.0,
        val elementBonusPct: Map<MageElement, Double> = emptyMap(),
    )

    data class CalcInput(
        val monsterClass: MonsterClass = MonsterClass.ARTHROPOD,
        val monsterLevel: Int = 450,
        val element: MageElement = MageElement.AUTO,
        val ddTier: DdTier = DdTier.DD5,
        val towerFloor: Int = 0,
        val imperiled: Boolean = true,
        val isCrit: Boolean = false,
    )

    data class TierResult(
        val damage: Int,
        val oneShotChancePct: Double,
    )

    data class CalcResult(
        val resolvedElement: MageElement,
        val proficiencyFactor: Double,
        val effectiveMagicMitPct: Double,
        val effectiveElemMitPct: Double,
        val monsterResist: Double,
        val resistMultiplier: Double,
        val resistChancePct: Double,
        val monsterHp: Int,
        val t1: TierResult,
        val t2: TierResult,
        val t3: TierResult,
        // 右侧「法师面板数据」
        val mageScore: Int,
        val elemMitReductionPct: Double,
        val counterResistPct: Double,
        val debuffHitRatePct: Double,
        val cureBonusPct: Double,
        val requiredMacc: Double,
        val playerMacc: Double,
        val maccPassed: Boolean,
    )

    private val NUM_REGEX = Regex("""[-+]?\d+(?:,\d+)*(?:\.\d+)?""")

    private fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val match = NUM_REGEX.find(raw) ?: return null
        return match.value.replace(",", "").toDoubleOrNull()
    }

    /**
     * 从装备页 `#stats_scrollable`（主数据源，随套装切换实时变化）和角色概览页提取法师面板。
     */
    fun extractSnapshot(
        equipPage: CharacterEquipmentPage?,
        overviewPage: CharacterOverviewPage?,
    ): MageStatSnapshot {
        // 按分组名 + 行名建立二级索引，避免 Mainhand Attack 与 Magic Attack 的 "Accuracy" / "Crit Multiplier"
        // 以及 Damage Mitigation 与 Spell Damage Bonus 的 "Fire/Cold/Elec/Wind/Holy/Dark" 互相覆盖。
        val sectionMap = linkedMapOf<String, LinkedHashMap<String, String>>()
        val flatMap = linkedMapOf<String, String>()

        fun putRow(sectionTitle: String, rowLabel: String, rowValue: String) {
            val secKey = sectionTitle.trim().lowercase()
            val rowKey = rowLabel.trim().lowercase()
            val valStr = rowValue.trim()
            if (rowKey.isEmpty() || valStr.isEmpty() || valStr == "-") return
            if (secKey.isNotEmpty()) {
                val sec = sectionMap.getOrPut(secKey) { linkedMapOf() }
                if (!sec.containsKey(rowKey)) sec[rowKey] = valStr
            }
            if (!flatMap.containsKey(rowKey)) {
                flatMap[rowKey] = valStr
            }
        }

        // 装备页 #stats_scrollable 随套装切换实时变化，优先级最高
        equipPage?.statSections.orEmpty().forEach { sec: CharacterStatSection ->
            sec.rows.forEach { (label, value) -> putRow(sec.title, label, value) }
        }
        // 概览页 combatStatGroups 作为兜底
        overviewPage?.combatStatGroups.orEmpty().forEach { grp ->
            grp.entries.forEach { entry -> putRow(grp.title, entry.label, entry.value) }
        }

        fun lookupInSection(sectionKeyword: String, vararg rowAliases: String): Double? {
            val secKey = sectionKeyword.lowercase()
            val matchingSections = sectionMap.entries
                .filter { it.key == secKey || it.key.contains(secKey) }
                .map { it.value }
            for (sec in matchingSections) {
                for (a in rowAliases) {
                    val low = a.lowercase()
                    sec[low]?.let { parseNumber(it) }?.let { return it }
                }
                for (a in rowAliases) {
                    val low = a.lowercase()
                    sec.entries.firstOrNull { it.key.contains(low) }?.value
                        ?.let { parseNumber(it) }?.let { return it }
                }
            }
            return null
        }

        fun lookup(vararg aliases: String): Double? {
            for (a in aliases) {
                val low = a.lowercase()
                flatMap[low]?.let { parseNumber(it) }?.let { return it }
            }
            for (a in aliases) {
                val low = a.lowercase()
                flatMap.entries.firstOrNull { it.key.contains(low) }?.value
                    ?.let { parseNumber(it) }?.let { return it }
            }
            return null
        }

        fun lookupProf(name: String): Double {
            // 优先使用 Effective Proficiency（包含装备与护符加成，且随套装切换实时更新）
            lookupInSection("effective proficiency", name)?.let { return it }
            overviewPage?.magicProficiencies.orEmpty()
                .firstOrNull { it.label.equals(name, ignoreCase = true) || it.label.contains(name, ignoreCase = true) }
                ?.let { parseNumber(it.value) }
                ?.let { return it }
            return lookup("$name proficiency", name) ?: 0.0
        }

        fun lookupAttr(key: String, label: String): Double {
            // 优先使用 Effective Primary Stats（包含装备/护符/称号等有效属性）
            lookupInSection("effective primary stats", label, key)?.let { return it }
            overviewPage?.attributes.orEmpty()
                .firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(label, ignoreCase = true) }
                ?.let { return (it.base + it.redBonus + it.blueBonus).toDouble() }
            return lookup(label) ?: 0.0
        }

        // 精准读取 Spell Damage Bonus 分组（绝不误读 Damage Mitigation 的抗性行）
        val elemBonuses = linkedMapOf(
            MageElement.FIRE to (lookupInSection("spell damage bonus", "fire") ?: 0.0),
            MageElement.COLD to (lookupInSection("spell damage bonus", "cold") ?: 0.0),
            MageElement.ELEC to (lookupInSection("spell damage bonus", "elec", "electricity") ?: 0.0),
            MageElement.WIND to (lookupInSection("spell damage bonus", "wind") ?: 0.0),
            MageElement.HOLY to (lookupInSection("spell damage bonus", "holy") ?: 0.0),
            MageElement.DARK to (lookupInSection("spell damage bonus", "dark") ?: 0.0),
        )
        // 如果右侧表没有 Spell Damage Bonus 分组，从已装备槽位 inlineDetail 的「Spell Damage」分组精准累加
        if (elemBonuses.values.all { it == 0.0 } && equipPage != null) {
            equipPage.slots.forEach { slot ->
                val detail = slot.inlineDetail ?: return@forEach
                detail.statGroups.forEach { grp ->
                    val gt = grp.title.lowercase()
                    if (!gt.contains("spell") && !gt.contains("damage")) return@forEach
                    if (gt.contains("mitigation") || gt.contains("resist") || gt.contains("defense")) return@forEach
                    grp.entries.forEach { st ->
                        val k = st.label.trim().lowercase()
                        val v = parseNumber(st.value) ?: return@forEach
                        when {
                            k == "fire" || k.contains("fire") -> elemBonuses[MageElement.FIRE] = (elemBonuses[MageElement.FIRE] ?: 0.0) + v
                            k == "cold" || k.contains("cold") -> elemBonuses[MageElement.COLD] = (elemBonuses[MageElement.COLD] ?: 0.0) + v
                            k == "elec" || k.contains("elec") -> elemBonuses[MageElement.ELEC] = (elemBonuses[MageElement.ELEC] ?: 0.0) + v
                            k == "wind" || k.contains("wind") -> elemBonuses[MageElement.WIND] = (elemBonuses[MageElement.WIND] ?: 0.0) + v
                            k == "holy" || k.contains("holy") -> elemBonuses[MageElement.HOLY] = (elemBonuses[MageElement.HOLY] ?: 0.0) + v
                            k == "dark" || k.contains("dark") -> elemBonuses[MageElement.DARK] = (elemBonuses[MageElement.DARK] ?: 0.0) + v
                        }
                    }
                }
                detail.combatStats.forEach { st ->
                    val k = st.label.trim().lowercase()
                    val v = parseNumber(st.value) ?: return@forEach
                    when {
                        k.contains("fire") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.FIRE] = (elemBonuses[MageElement.FIRE] ?: 0.0) + v
                        k.contains("cold") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.COLD] = (elemBonuses[MageElement.COLD] ?: 0.0) + v
                        k.contains("elec") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.ELEC] = (elemBonuses[MageElement.ELEC] ?: 0.0) + v
                        k.contains("wind") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.WIND] = (elemBonuses[MageElement.WIND] ?: 0.0) + v
                        k.contains("holy") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.HOLY] = (elemBonuses[MageElement.HOLY] ?: 0.0) + v
                        k.contains("dark") && (k.contains("spell") || k.contains("damage")) ->
                            elemBonuses[MageElement.DARK] = (elemBonuses[MageElement.DARK] ?: 0.0) + v
                    }
                }
            }
        }

        val critMultRaw = lookupInSection("magic attack", "crit multiplier", "magic crit damage", "critical multiplier")
            ?: lookup("magic crit damage", "magic critical damage")
        val critMult = when {
            critMultRaw == null -> 1.5
            critMultRaw in 1.0..10.0 -> critMultRaw
            else -> 1.0 + critMultRaw / 100.0
        }

        return MageStatSnapshot(
            playerLevel = overviewPage?.levelNumber ?: 1,
            intelligence = lookupAttr("int", "Intelligence"),
            wisdom = lookupAttr("wis", "Wisdom"),
            magicDamageBase = lookupInSection("magic attack", "damage bonus", "magic base damage", "spell base damage")
                ?: lookup("magic base damage", "spell base damage", "magic damage")
                ?: 0.0,
            spellDamageBonusPct = lookupInSection("magic attack", "spell damage bonus", "magic damage bonus")
                ?: 0.0,
            magicAccuracy = lookupInSection("magic attack", "accuracy", "magic accuracy")
                ?: lookup("magic accuracy", "macc")
                ?: 0.0,
            magicCritChancePct = (lookupInSection("magic attack", "crit chance", "magic crit chance")
                ?: lookup("magic crit chance", "magic critical")
                ?: 5.0).coerceIn(0.0, 100.0),
            magicCritDamageMult = critMult.coerceAtLeast(1.0),
            castingSpeedPct = lookupInSection("magic attack", "cast speed bonus", "casting speed", "cast speed")
                ?: lookup("cast speed bonus", "casting speed", "cast speed")
                ?: 0.0,
            elementalProf = lookupProf("Elemental"),
            divineProf = lookupProf("Divine"),
            forbiddenProf = lookupProf("Forbidden"),
            deprecatingProf = lookupProf("Deprecating"),
            supportiveProf = lookupProf("Supportive"),
            cureBonusPct = lookup("cure", "healing", "supportive bonus") ?: 0.0,
            elementBonusPct = elemBonuses,
        )
    }

    /** 自动推断主元素：优先按已装备单元素加成最高者，其次按主手前缀关键字。 */
    fun detectPrimaryElement(
        snapshot: MageStatSnapshot,
        equipPage: CharacterEquipmentPage?,
    ): MageElement {
        val bestByStat = snapshot.elementBonusPct.entries
            .filter { it.key != MageElement.AUTO && it.value > 0.0 }
            .maxByOrNull { it.value }
            ?.key
        if (bestByStat != null) return bestByStat

        val mainName = equipPage?.slots?.firstOrNull()?.itemName?.lowercase().orEmpty()
        return when {
            mainName.contains("fiery") || mainName.contains("katalox") || mainName.contains("surtur") -> MageElement.FIRE
            mainName.contains("arctic") || mainName.contains("frost") || mainName.contains("niflheim") -> MageElement.COLD
            mainName.contains("shock") || mainName.contains("mjolnir") -> MageElement.ELEC
            mainName.contains("tempest") || mainName.contains("freyr") -> MageElement.WIND
            mainName.contains("hallowed") || mainName.contains("heaven") -> MageElement.HOLY
            mainName.contains("demonic") || mainName.contains("demon") -> MageElement.DARK
            else -> MageElement.COLD
        }
    }

    fun calculate(
        snapshot: MageStatSnapshot,
        input: CalcInput,
        equipPage: CharacterEquipmentPage? = null,
    ): CalcResult {
        val mlv = input.monsterLevel.coerceIn(1, 9999)
        val floor = input.towerFloor.coerceIn(0, 999)
        val elem = if (input.element == MageElement.AUTO) {
            detectPrimaryElement(snapshot, equipPage)
        } else {
            input.element
        }

        val practicalProf = when (elem) {
            MageElement.HOLY -> snapshot.divineProf
            MageElement.DARK -> snapshot.forbiddenProf
            else -> snapshot.elementalProf
        }.coerceAtLeast(0.0)

        // 1. Proficiency Factor: (PracticalProf - MLv) / MLv
        val pf = max(0.0, (practicalProf - mlv) / mlv.toDouble())
        // 降低元素缓伤 = PF^1.5 * 50% (上限 50%)
        val elemMitReductionPct = min(50.0, pf.pow(1.5) * 50.0)
        // 反抵抗 = PF * 100% (上限 100%，实际抵抗绕过按 HV 机制缩放)
        val counterResistPct = min(100.0, pf * 100.0)

        // 2. 怪物抵抗与穿抗所需 MACC（由怪物等级与种族决定，不受玩家塔楼层数加成影响）
        val monsterResist = mlv * input.monsterClass.resistMult
        // 穿抗（压到 1% 最低抵抗率）所需 MACC 近似 = 怪物抵抗 * 1.0319
        val requiredMacc = monsterResist * 1.0319
        val playerMacc = snapshot.magicAccuracy
        val maccPassed = playerMacc >= requiredMacc

        // 抵抗概率（1.0% 保底，上限 95%）
        val maccGap = max(0.0, requiredMacc - playerMacc)
        val resistChancePct = if (maccGap <= 0.0) {
            1.0
        } else {
            (1.0 + (maccGap / max(1.0, monsterResist)) * 65.0).coerceIn(1.0, 95.0)
        }
        val resistMultiplier = (0.33 + 0.17 * (counterResistPct / 100.0)).coerceIn(0.25, 0.75)

        // 3. 怪物魔缓 & 元素缓伤
        val impMagicDrop = if (input.imperiled) 20.0 else 0.0
        val impElemDrop = if (input.imperiled) 20.0 else 0.0
        val effMagicMitPct = (input.monsterClass.baseMagicMit - impMagicDrop).coerceIn(0.0, 90.0)
        val rawElemMit = input.monsterClass.elemMit[elem] ?: 0.0
        val effElemMitPct = (rawElemMit - impElemDrop - elemMitReductionPct).coerceIn(-50.0, 90.0)

        // 4. 估算怪物血量（由怪物等级与种族决定）
        val monsterHp = ((220.0 * mlv + 0.18 * mlv * mlv) * input.monsterClass.hpMult)
            .roundToInt()
            .coerceAtLeast(1)

        // 5. 估算 T1 / T2 / T3 伤害
        // 若面板有 magicDamageBase 直接使用，否则由 INT/WIS 推算基础魔伤
        val baseMagicPower = if (snapshot.magicDamageBase > 0.0) {
            snapshot.magicDamageBase
        } else {
            max(100.0, 60.0 + snapshot.intelligence * 2.2 + snapshot.wisdom * 0.6)
        }
        val elemBonus = snapshot.elementBonusPct[elem] ?: 0.0
        // 异世界塔楼通关层数加成：每成功攀爬 1 层获得 +0.1% 伤害加成
        val towerDamageMult = 1.0 + floor * 0.001
        val totalBonusMult = (1.0 + (snapshot.spellDamageBonusPct + elemBonus) / 100.0) *
            (1.0 + input.ddTier.bonusPercent / 100.0) *
            towerDamageMult *
            (1.0 + pf * 0.35)
        val mitMult = (1.0 - effMagicMitPct / 100.0) * (1.0 - effElemMitPct / 100.0)
        val critMult = if (input.isCrit) snapshot.magicCritDamageMult else 1.0

        // HV T1 / T2 / T3 相对基础法术倍率（约为 1.0 : 1.376 : 1.768，与截图 64,869 / 89,290 / 114,475 比例一致）
        val t1Base = baseMagicPower * 1.00 * totalBonusMult * mitMult * critMult
        val t2Base = baseMagicPower * 1.376 * totalBonusMult * mitMult * critMult
        val t3Base = baseMagicPower * 1.768 * totalBonusMult * mitMult * critMult

        fun buildTier(avgDmg: Double): TierResult {
            val dmg = avgDmg.roundToInt().coerceAtLeast(1)
            // HV 伤害浮动约 ±12.5%，未勾选强制暴击时结合暴击率估算一击秒杀率
            val minNonCrit = avgDmg * 0.875
            val maxNonCrit = avgDmg * 1.125
            val nonCritKill = when {
                monsterHp <= minNonCrit -> 1.0
                monsterHp >= maxNonCrit -> 0.0
                else -> (maxNonCrit - monsterHp) / (maxNonCrit - minNonCrit)
            }
            val killRate = if (input.isCrit) {
                nonCritKill
            } else {
                val critChance = (snapshot.magicCritChancePct / 100.0).coerceIn(0.0, 1.0)
                val minCrit = avgDmg * snapshot.magicCritDamageMult * 0.875
                val maxCrit = avgDmg * snapshot.magicCritDamageMult * 1.125
                val critKill = when {
                    monsterHp <= minCrit -> 1.0
                    monsterHp >= maxCrit -> 0.0
                    else -> (maxCrit - monsterHp) / (maxCrit - minCrit)
                }
                (1.0 - critChance) * nonCritKill + critChance * critKill
            }
            // 扣除被抵抗导致无法秒杀的概率
            val effKillPct = (killRate * (1.0 - resistChancePct / 100.0) * 100.0).coerceIn(0.0, 100.0)
            return TierResult(damage = dmg, oneShotChancePct = effKillPct)
        }

        val t1 = buildTier(t1Base)
        val t2 = buildTier(t2Base)
        val t3 = buildTier(t3Base)

        // 6. 右侧「法师面板数据」
        val depPf = max(0.0, (snapshot.deprecatingProf - mlv) / mlv.toDouble())
        val debuffHitRatePct = (100.0 - resistChancePct * (1.0 - min(0.75, depPf * 0.5))).coerceIn(5.0, 99.99)
        val cureBonusPct = if (snapshot.cureBonusPct > 0.0) {
            snapshot.cureBonusPct
        } else {
            (snapshot.supportiveProf * 0.02).coerceIn(0.0, 100.0)
        }
        // 法师综合分（综合 T3 期望输出、施法速度与有效命中率）
        val speedFactor = 1.0 + snapshot.castingSpeedPct.coerceAtLeast(0.0) / 100.0
        val hitFactor = 1.0 - (resistChancePct / 100.0) * (1.0 - resistMultiplier)
        val mageScore = ((t3Base / 10.0) * speedFactor * hitFactor).roundToInt().coerceAtLeast(0)

        return CalcResult(
            resolvedElement = elem,
            proficiencyFactor = pf,
            effectiveMagicMitPct = effMagicMitPct,
            effectiveElemMitPct = effElemMitPct,
            monsterResist = monsterResist,
            resistMultiplier = resistMultiplier,
            resistChancePct = resistChancePct,
            monsterHp = monsterHp,
            t1 = t1,
            t2 = t2,
            t3 = t3,
            mageScore = mageScore,
            elemMitReductionPct = elemMitReductionPct,
            counterResistPct = counterResistPct,
            debuffHitRatePct = debuffHitRatePct,
            cureBonusPct = cureBonusPct,
            requiredMacc = requiredMacc,
            playerMacc = playerMacc,
            maccPassed = maccPassed,
        )
    }
}
