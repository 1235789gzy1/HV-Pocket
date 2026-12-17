package com.hentaiverse.app.feature.battle.data

/**
 * 描述进入战斗关卡所需的 HTTP 请求（表单 POST 或 URL GET）。
 */
data class BattleEntryAction(
    val actionUrl: String,
    val isPost: Boolean = true,
    val params: Map<String, String> = emptyMap(),
)

/**
 * 单个竞技场 / 浴血擂台挑战（来自 ?s=Battle&ss=ar / ss=rb 的动态表格行）。
 *
 * 表格列：Challenge | Highest Clear | Min Level | Rounds | EXP Mod | Entry Cost | Clear Bonus
 */
data class ArenaChallenge(
    val name: String,
    val highestClear: String,
    val minLevel: String,
    val rounds: Int,
    val expMod: String,
    val entryCost: String,
    val clearBonus: String,
    val entryAction: BattleEntryAction? = null,
    val isEnabled: Boolean = entryAction != null,
) {
    /** 部分关卡带 24 小时冷却，冷却中不可进入。 */
    val hasCooldown: Boolean get() = entryCost.contains("Cooldown", ignoreCase = true)

    val canEnter: Boolean get() = !hasCooldown && isEnabled && entryAction != null

    /** 从 "Lv. 100" 提取 100，用于排序。 */
    val minLevelInt: Int get() = Regex("""\d+""").find(minLevel)?.value?.toIntOrNull() ?: 0
}

/** 竞技场 / 浴血擂台页面解析结果。 */
data class ParsedArenaPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val challenges: List<ArenaChallenge> = emptyList(),
    val tokensOfBlood: String = "",
    val errorMessage: String? = null,
    val needsCustomFont: Boolean = false,
)

/** 异世界塔楼 (?s=Battle&ss=gr) 实时进度与每日次数。 */
data class TowerStatus(
    val ranking: String = "",
    val currentFloor: String = "",
    val rounds: String = "",
    val difficulty: String = "",
    val monsterLevel: String = "",
    val dailyAttempts: String = "",
    val dailyClears: String = "",
) {
    val hasAny: Boolean
        get() = ranking.isNotBlank() || currentFloor.isNotBlank() ||
            difficulty.isNotBlank() || monsterLevel.isNotBlank() ||
            dailyAttempts.isNotBlank() || dailyClears.isNotBlank()
}

/** 压榨界 / 异世界塔楼 (?s=Battle&ss=gr) 页面解析结果。 */
data class GrindFestPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val infoLines: List<String> = emptyList(),
    val towerStatus: TowerStatus? = null,
    val needsCustomFont: Boolean = false,
    val entryAction: BattleEntryAction? = null,
    val canStart: Boolean = false,
    val errorMessage: String? = null,
)

data class ItemWorldFilter(
    val label: String,
    val url: String,
    val isSelected: Boolean,
)

data class ItemWorldEquipItem(
    val eid: String,
    val name: String,
    val upgradeText: String,
    val seedCost: String = "",
    val entryAction: BattleEntryAction? = null,
)

/** 道具界 (?s=Battle&ss=iw) 页面解析结果。 */
data class ItemWorldPage(
    val isLoggedIn: Boolean,
    val isInBattle: Boolean = false,
    val availableSeeds: String = "",
    val filters: List<ItemWorldFilter> = emptyList(),
    val items: List<ItemWorldEquipItem> = emptyList(),
    val errorMessage: String? = null,
)
