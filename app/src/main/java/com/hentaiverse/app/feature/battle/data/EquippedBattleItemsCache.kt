package com.hentaiverse.app.feature.battle.data

import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.feature.character.data.BattleSlotEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** 一条当前装备在战斗物品栏里的槽位+物品快照。 */
data class CarriedBattleItem(
    val slotKey: String,     // e.g. "ikey_1", "ikey_s2"
    val slotLabel: String,   // e.g. "1", "S2"
    val itemName: String,
)

/** 一条可供规则编辑器选择的技能/法术条目（带官方图标与名称）。 */
data class RuleSkillCatalogEntry(
    val skillId: Int,
    val nameEn: String,
    val iconUrl: String,
)

/**
 * 内存级战斗携带物品与技能图标缓存（按主世界 / 异世界隔离）：
 * - 在进入战斗页或角色-物品页时自动刷新；
 * - 供全屏战斗规则编辑器提供带槽位的携带物品列表与带图标的技能选择列表，并用于检测槽位/物品变动提醒。
 */
@Singleton
class EquippedBattleItemsCache @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val worldCarriedItems = ConcurrentHashMap<Boolean, List<CarriedBattleItem>>()

    @Volatile
    private var currentWorldIsekai: Boolean = false

    private val _carriedItems = MutableStateFlow<List<CarriedBattleItem>>(emptyList())
    val carriedItems: StateFlow<List<CarriedBattleItem>> = _carriedItems.asStateFlow()

    private val _skillCatalog = MutableStateFlow<List<RuleSkillCatalogEntry>>(DEFAULT_SKILL_CATALOG)
    val skillCatalog: StateFlow<List<RuleSkillCatalogEntry>> = _skillCatalog.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.prefs
                .map { it.isekaiMode }
                .distinctUntilChanged()
                .collect { isekai ->
                    currentWorldIsekai = isekai
                    _carriedItems.value = worldCarriedItems[isekai].orEmpty()
                }
        }
    }

    fun updateFromBattleItems(items: List<BattleItem>, isIsekaiWorld: Boolean = currentWorldIsekai) {
        val list = items
            .filter { !it.isBattleGem && it.name.isNotBlank() }
            .map { item ->
                CarriedBattleItem(
                    slotKey = item.ikey,
                    slotLabel = formatSlotLabel(item.ikey),
                    itemName = item.name.trim(),
                )
            }
        if (list.isNotEmpty()) {
            worldCarriedItems[isIsekaiWorld] = list
            if (isIsekaiWorld == currentWorldIsekai) {
                _carriedItems.value = list
            }
        }
    }

    fun updateFromInventorySlots(slots: List<BattleSlotEntry>, targetIsekai: Boolean = currentWorldIsekai) {
        val list = slots
            .filter { it.isOccupied && it.itemName.isNotBlank() }
            .map { slot ->
                // HV 槽位号：1..13 普通物品、101..106 卷轴(S1-S6)、201..206 注射剂(N1-N6)。
                // 之前把 201..206 也映射成 ikey_sN（S101…），导致卷轴/注射剂槽位 key 与战斗页不一致。
                val rawKey = when {
                    slot.slotId >= 200 -> "ikey_n${slot.slotId - 200}"
                    slot.slotId > 100 -> "ikey_s${slot.slotId - 100}"
                    else -> "ikey_${slot.slotId}"
                }
                CarriedBattleItem(
                    slotKey = rawKey,
                    slotLabel = slot.slotLabel.ifBlank { formatSlotLabel(rawKey) },
                    itemName = slot.itemName.trim(),
                )
            }
        worldCarriedItems[targetIsekai] = list
        if (targetIsekai == currentWorldIsekai) {
            _carriedItems.value = list
        }
    }

    fun updateSkillsFromBattle(quickSkills: List<QuickSkill>, spells: List<Spell>) {
        val merged = linkedMapOf<String, RuleSkillCatalogEntry>()
        quickSkills.filter { it.skillId > 0 && it.name.isNotBlank() }.forEach { q ->
            merged[q.name.lowercase()] = RuleSkillCatalogEntry(q.skillId, q.name, q.iconUrl)
        }
        spells.filter { it.skillId > 0 && it.name.isNotBlank() }.forEach { s ->
            merged.putIfAbsent(s.name.lowercase(), RuleSkillCatalogEntry(s.skillId, s.name, s.iconUrl))
        }
        DEFAULT_SKILL_CATALOG.forEach { d ->
            merged.putIfAbsent(d.nameEn.lowercase(), d)
        }
        _skillCatalog.value = merged.values.toList()
    }

    companion object {
        fun formatSlotLabel(slotKey: String): String {
            val clean = slotKey.removePrefix("ikey_")
            return if (clean.startsWith("s", ignoreCase = true)) {
                "S${clean.drop(1)}"
            } else {
                clean
            }
        }

        /** 常用战斗法术/技能默认目录（官方图标路径已对照 HV 实际战斗页逐一校验）。 */
        val DEFAULT_SKILL_CATALOG: List<RuleSkillCatalogEntry> = listOf(
            // 常用减益
            RuleSkillCatalogEntry(213, "Imperil", "/y/a/m_imperil.png"),
            RuleSkillCatalogEntry(212, "Weaken", "/y/a/0333.png"),
            RuleSkillCatalogEntry(221, "Slow", "/y/a/0233.png"),
            RuleSkillCatalogEntry(222, "Sleep", "/y/a/0433.png"),
            RuleSkillCatalogEntry(232, "Silence", "/y/a/0833.png"),
            RuleSkillCatalogEntry(223, "Confuse", "/y/a/0733.png"),
            RuleSkillCatalogEntry(211, "Drain", "/y/a/0133.png"),
            RuleSkillCatalogEntry(231, "Blind", "/y/a/0933.png"),
            RuleSkillCatalogEntry(233, "Immobilize", "/y/a/m2082.png"),
            // 常用增益 / 治疗
            RuleSkillCatalogEntry(311, "Cure", "/y/a/0530.png"),
            RuleSkillCatalogEntry(312, "Regen", "/y/a/1030.png"),
            RuleSkillCatalogEntry(313, "Full-Cure", "/y/a/0530.png"),
            RuleSkillCatalogEntry(411, "Protection", "/y/a/0532.png"),
            RuleSkillCatalogEntry(412, "Haste", "/y/a/0533.png"),
            RuleSkillCatalogEntry(413, "Shadow Veil", "/y/a/0633.png"),
            RuleSkillCatalogEntry(421, "Absorb", "/y/a/1033.png"),
            RuleSkillCatalogEntry(422, "Spark of Life", "/y/a/1133.png"),
            RuleSkillCatalogEntry(423, "Spirit Shield", "/y/a/m4040.png"),
            RuleSkillCatalogEntry(431, "Heartseeker", "/y/a/m4021.png"),
            RuleSkillCatalogEntry(432, "Arcane Focus", "/y/a/m4020.png"),
            // 风系法术
            RuleSkillCatalogEntry(143, "Storms of Njord", "/y/a/m1431.png"),
            RuleSkillCatalogEntry(142, "Downburst", "/y/a/0930.png"),
            RuleSkillCatalogEntry(141, "Gale", "/y/a/0430.png"),
            // 火系法术
            RuleSkillCatalogEntry(113, "Flames of Loki", "/y/a/m1130.png"),
            RuleSkillCatalogEntry(112, "Inferno", "/y/a/0132.png"),
            RuleSkillCatalogEntry(111, "Fiery Blast", "/y/a/0130.png"),
            // 冰系法术
            RuleSkillCatalogEntry(123, "Fimbulvetr", "/y/a/m1231.png"),
            RuleSkillCatalogEntry(122, "Blizzard", "/y/a/0732.png"),
            RuleSkillCatalogEntry(121, "Freeze", "/y/a/0730.png"),
            // 电系法术
            RuleSkillCatalogEntry(133, "Wrath of Thor", "/y/a/m1330.png"),
            RuleSkillCatalogEntry(132, "Chained Lightning", "/y/a/0832.png"),
            RuleSkillCatalogEntry(131, "Shockblast", "/y/a/0330.png"),
            // 圣系 / 暗系
            RuleSkillCatalogEntry(153, "Paradise Lost", "/y/a/m1740.png"),
            RuleSkillCatalogEntry(152, "Banishment", "/y/a/1132.png"),
            RuleSkillCatalogEntry(151, "Smite", "/y/a/1130.png"),
            RuleSkillCatalogEntry(163, "Ragnarok", "/y/a/1332.png"),
            RuleSkillCatalogEntry(162, "Disintegrate", "/y/a/1330.png"),
            RuleSkillCatalogEntry(161, "Corruption", "/y/a/1230.png"),
            // 武器战技（单手 / 双持 / 双手 / 法杖）
            RuleSkillCatalogEntry(2101, "Shield Bash", "/y/a/sbash.png"),
            RuleSkillCatalogEntry(2102, "Vital Strike", "/y/a/svital.png"),
            RuleSkillCatalogEntry(2103, "Merciful Blow", "/y/a/smerciful.png"),
            RuleSkillCatalogEntry(2201, "Iris Strike", "/y/a/siris.png"),
            RuleSkillCatalogEntry(2202, "Backstab", "/y/a/sbackstab.png"),
            RuleSkillCatalogEntry(2203, "Frenzied Blows", "/y/a/sfrenzied.png"),
            RuleSkillCatalogEntry(2301, "Great Cleave", "/y/a/scleave.png"),
            RuleSkillCatalogEntry(2302, "Rending Blow", "/y/a/srending.png"),
            RuleSkillCatalogEntry(2303, "Shatter Strike", "/y/a/sshatter.png"),
            RuleSkillCatalogEntry(2401, "Skyward Sword", "/y/a/sskyward.png"),
            RuleSkillCatalogEntry(2501, "Concussive Strike", "/y/a/sconcussive.png"),
            // 特殊技能
            RuleSkillCatalogEntry(1101, "FUS RO DAH", "/y/a/sfus.png"),
            RuleSkillCatalogEntry(1111, "Orbital Friendship Cannon", "/y/a/sofc.png"),
            RuleSkillCatalogEntry(1011, "Scan", "/y/a/sscan.png"),
            RuleSkillCatalogEntry(1001, "Flee", "/y/a/sflee.png"),
        )
    }
}
