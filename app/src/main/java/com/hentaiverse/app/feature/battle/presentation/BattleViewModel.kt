package com.hentaiverse.app.feature.battle.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.hv.ItemPriceSnapshot
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.data.BattleCooldowns
import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleLogEntry
import com.hentaiverse.app.feature.battle.data.BattleLogLedger
import com.hentaiverse.app.feature.battle.data.BattleOutcome
import com.hentaiverse.app.feature.battle.data.BattlePage
import com.hentaiverse.app.feature.battle.data.BattleRiddleData
import com.hentaiverse.app.feature.battle.data.BattleSettlement
import com.hentaiverse.app.feature.battle.data.BattleSettlementStats
import com.hentaiverse.app.feature.battle.data.BattleSnapshot
import com.hentaiverse.app.feature.battle.data.BattleParser
import com.hentaiverse.app.feature.battle.data.BattleVitals
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.Spell
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

internal data class BattleUiState(
    val page: BattlePage? = null,
    val isLoading: Boolean = false,
    val message: BattleMessage? = null,
    val isSubmitting: Boolean = false,
    val log: List<BattleLogEntry> = emptyList(),
    val actionsPerSecond: Float = 0f,
    val settlement: BattleSettlement? = null,
    val canAdvanceRound: Boolean = false,
    val isRiddle: Boolean = false,
    val riddle: BattleRiddleData? = null,
    val riddleImageBytes: ByteArray? = null,
    val isRiddleSubmitting: Boolean = false,
    val isFinished: Boolean = false,
    val showSparkAlert: Boolean = false,
)

/**
 * 战斗页面 ViewModel。
 *
 * 战斗动作通过 POST /json 提交（与网页 battle.touch_and_go 一致）：
 *   {"type":"battle","method":"action","token":<battle_token>,"mode":<mode>,"target":<target>,"skill":<skill>}
 *
 * mode 取值：attack / magic / item / spirit / defend / focus；
 * skill 为数字（魔法技能 ID）或字符串（物品 ID）。
 */
@HiltViewModel
class BattleViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BattleParser,
    private val battleStateManager: BattleStateManager,
    private val itemPriceRepository: ItemPriceRepository,
    private val appPreferencesRepository: AppPreferencesRepository,
    private val newsMonitorManager: NewsMonitorManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BattleUiState())
    internal val uiState: StateFlow<BattleUiState> = _uiState.asStateFlow()

    val itemPriceSnapshot: StateFlow<ItemPriceSnapshot> = itemPriceRepository.snapshot

    val battleLogHeightFraction: StateFlow<Float> = appPreferencesRepository.prefs
        .map { it.battleLogHeightFraction }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BATTLE_LOG_DEFAULT_FRACTION)

    fun setBattleLogHeightFraction(fraction: Float) {
        viewModelScope.launch {
            appPreferencesRepository.setBattleLogHeightFraction(fraction.coerceIn(0f, 1f))
        }
    }

    private val ledger = BattleLogLedger()
    private val actionTimestamps = mutableListOf<Long>()
    private var battleSeen = false
    private var startedAtMillis: Long? = null
    private var lastBattleUrl = BATTLE_URL
    private var isDebugTestMode = false
    private var wasSparkTriggered = false
    // 对齐 Monsterbation.user.js 的 timelog.turn / timelog.action / timelog.lastuse：
    // 技能冷却按真实消耗回合动作（actionTurnCounter）计算；物品冷却按总行动数（totalActionCounter，41 行动冷却）计算。
    private var actionTurnCounter = 0
    private var totalActionCounter = 0
    private val skillLastUsedTurn = mutableMapOf<String, Int>()
    private val itemLastUsedAction = mutableMapOf<String, Int>()

    fun dismissSparkAlert() {
        _uiState.value = _uiState.value.copy(showSparkAlert = false)
    }

    fun startDebugTestMode() {
        if (isDebugTestMode && _uiState.value.page != null) return
        isDebugTestMode = true
        val quickSkills = listOf(
            QuickSkill(313, "Full-Cure", "/y/a/fullcure.png", "Q", isFriendly = true, isAvailable = true),
            QuickSkill(212, "Weaken", "/y/a/weaken.png", "1", isFriendly = false, isAvailable = true),
            QuickSkill(213, "Imperil", "/y/a/imperil.png", "2", isFriendly = false, isAvailable = true),
            QuickSkill(141, "Gale", "/y/a/gale.png", "3", isFriendly = false, isAvailable = true),
            QuickSkill(142, "Downburst", "/y/a/downburst.png", "4", isFriendly = false, isAvailable = true),
            QuickSkill(143, "Storms of Njord", "/y/a/storms.png", "5", isFriendly = false, isAvailable = true),
            QuickSkill(432, "Arcane Focus", "/y/a/arcanefocus.png", "6", isFriendly = true, isAvailable = true),
            QuickSkill(223, "Confuse", "/y/a/confuse.png", "7", isFriendly = false, isAvailable = true),
            QuickSkill(1101, "FUS RO DAH", "/y/a/fusrodah.png", "8", isFriendly = false, isAvailable = true),
            QuickSkill(211, "Drain", "/y/a/drain.png", "9", isFriendly = false, isAvailable = true),
            QuickSkill(312, "Regen", "/y/a/regen.png", "W", isFriendly = true, isAvailable = false, cooldownTurns = 2, maxCooldownTurns = 12),
            QuickSkill(411, "Protection", "/y/a/protection.png", "E", isFriendly = true, isAvailable = true),
            QuickSkill(412, "Haste", "/y/a/haste.png", "R", isFriendly = true, isAvailable = true),
            QuickSkill(413, "Shadow Veil", "/y/a/shadowveil.png", "T", isFriendly = true, isAvailable = true),
            QuickSkill(423, "Spirit Shield", "/y/a/spiritshield.png", "Y", isFriendly = true, isAvailable = true),
            QuickSkill(1111, "Orbital Friendship Cannon", "/y/a/ofc.png", "F", isFriendly = false, isAvailable = true),
        )
        val spells = quickSkills.map { qs ->
            Spell(
                skillId = qs.skillId,
                name = qs.name,
                iconUrl = qs.iconUrl,
                school = com.hentaiverse.app.feature.battle.data.SKILL_SCHOOL[qs.skillId]
                    ?: com.hentaiverse.app.feature.battle.data.MagicSchool.OTHER,
            )
        }
        val enemies = listOf(
            BattleEnemy(
                name = "Timepiece Phase II",
                hp = "184,500",
                targetIndex = 1,
                effects = listOf(
                    com.hentaiverse.app.feature.battle.data.BattleEffect("Imperiled", "/y/e/imperil.png"),
                    com.hentaiverse.app.feature.battle.data.BattleEffect("Coalesced Mana", "/y/e/coalescedmana.png"),
                ),
                hpPercent = 84,
                mpPercent = 65,
                spPercent = 40,
                isElite = true,
                eliteColorHex = "#FFB300",
            ),
            BattleEnemy(
                name = "Konata",
                hp = "92,300",
                targetIndex = 2,
                effects = listOf(
                    com.hentaiverse.app.feature.battle.data.BattleEffect("Weakened", "/y/e/weaken.png"),
                ),
                hpPercent = 56,
                mpPercent = 80,
                spPercent = 30,
                isElite = true,
                eliteColorHex = "#AB47BC",
            ),
            BattleEnemy(
                name = "Myth Android",
                hp = "41,200",
                targetIndex = 3,
                effects = emptyList(),
                hpPercent = 100,
                mpPercent = 45,
                spPercent = 20,
            ),
            BattleEnemy(
                name = "Raw-tuna",
                hp = "22,800",
                targetIndex = 4,
                effects = emptyList(),
                hpPercent = 32,
                mpPercent = 15,
                spPercent = 10,
            ),
        )
        val items = listOf(
            BattleItem("ikey_1", "Health Elixir", 1, isScroll = false),
            BattleItem("ikey_2", "Mana Elixir", 2, isScroll = false),
            BattleItem("ikey_3", "Spirit Draught", 3, isScroll = false),
            BattleItem("ikey_s1", "Scroll of Swiftness", 4, isScroll = true),
        )
        val sampleLogs = listOf(
            "Initializing Grindfest ...",
            "Spirit Stance Engaged",
            "You cast Imperil.",
            "Timepiece Phase II gains the effect Imperiled.",
            "Myth Android uses Lumbering Blow, but misses the attack.",
            "You evade the attack from Raw-tuna.",
            "Timepiece Phase II glances you, causing 237 points of slashing damage.",
            "Your spike shield hits Timepiece Phase II for 14 points of cold damage.",
            "Your Downburst crits Konata for 9,800 wind damage.",
            "You 2x-crit Myth Android for 3,500 fire damage.",
            "You are healed for 3,200 Health Points.",
            "Orc drops [Health Draught].",
            "You gain 15,000 EXP.",
        ).map(::BattleLogEntry)

        val page = BattlePage(
            isInBattle = true,
            battleToken = "debug_token",
            vitals = BattleVitals(
                hp = "18,450",
                mp = "6,120",
                sp = "2,180",
                hpPercent = 82,
                mpPercent = 91,
                spPercent = 76,
                overchargePercent = 175,
                overchargeOrbs = 7.0f,
                spiritStanceActive = false,
            ),
            playerEffects = listOf(
                BattleEffect("Spark of Life", "/y/e/sparklife.png", durationTurns = 48),
                BattleEffect("Regen", "/y/e/regen.png", durationTurns = 12),
                BattleEffect("Haste", "/y/e/haste.png", durationTurns = 2),
                BattleEffect("Protection", "/y/e/protection.png", durationTurns = 35),
                BattleEffect("Channeling", "/y/e/channeling.png", durationTurns = 1),
            ),
            quickSkills = quickSkills,
            items = items,
            enemies = enemies,
            spells = spells,
            log = sampleLogs,
        )
        _uiState.value = BattleUiState(
            page = page,
            isLoading = false,
            log = sampleLogs,
            actionsPerSecond = 2.4f,
        )
    }

    private fun visibleLog(): List<BattleLogEntry> = ledger.turns.asSequence()
        .flatMap { it.lines.asSequence() }
        .map { BattleLogEntry(raw = it.text) }
        .toList().takeLast(MAX_LOG_ENTRIES)

    private fun recordAction() {
        val now = System.currentTimeMillis()
        actionTimestamps.add(now)
        val cutoff = now - RATE_WINDOW_MS
        actionTimestamps.removeAll { it < cutoff }
    }

    private fun currentRate(): Float {
        val cutoff = System.currentTimeMillis() - RATE_WINDOW_MS
        val recent = actionTimestamps.count { it >= cutoff }
        return recent / (RATE_WINDOW_MS / 1000f)
    }

    fun fetchBattle() {
        if (isDebugTestMode) return
        val state = _uiState.value
        if (state.isLoading || state.isSubmitting || state.isFinished || state.isRiddle ||
            state.settlement != null || state.canAdvanceRound) return
        viewModelScope.launch { doFetchBattle() }
    }

    fun advanceRound() {
        val state = _uiState.value
        if (!state.canAdvanceRound || state.isLoading || state.isSubmitting || state.settlement != null) return
        viewModelScope.launch { doFetchBattle() }
    }

    fun refreshAfterRiddle() {
        val state = _uiState.value
        if (!state.isRiddle || state.isLoading || state.isSubmitting || state.isRiddleSubmitting || state.settlement != null) return
        viewModelScope.launch { doFetchBattle() }
    }

    /**
     * 提交用户手动勾选的小马验证答案（支持多选 checkbox，绝不自动答题，仅在用户点击提交按钮后调用）。
     */
    fun submitRiddleAnswer(selectedValues: Set<String>) {
        val state = _uiState.value
        val riddle = state.riddle ?: return
        if (!state.isRiddle || state.isRiddleSubmitting || state.isLoading || selectedValues.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRiddleSubmitting = true, message = null)
            try {
                val formEntries = mutableListOf<Pair<String, String>>()
                riddle.hiddenInputs.forEach { (k, v) -> formEntries += k to v }
                riddle.options
                    .filter { it.value in selectedValues }
                    .forEach { opt ->
                        val field = opt.fieldName.ifBlank { riddle.answerFieldName }
                        formEntries += field to opt.value
                    }
                if (!riddle.submitName.isNullOrBlank()) {
                    formEntries += riddle.submitName to riddle.submitValue.orEmpty()
                }
                val res = httpClient.postFormEntries(riddle.formAction.ifBlank { lastBattleUrl }, formEntries)
                if (!res.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        isRiddleSubmitting = false,
                        message = BattleMessage.requestFailure(res.statusCode),
                    )
                    return@launch
                }
                _uiState.value = _uiState.value.copy(isRiddleSubmitting = false)
                handleFetchedBattleHtml(res, actionSnapshot = null, autoAdvanceAttempt = 0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Riddle submit failed")
                _uiState.value = _uiState.value.copy(
                    isRiddleSubmitting = false,
                    message = BattleMessage.LoadFailure,
                )
            }
        }
    }

    private suspend fun doFetchBattle(
        actionSnapshot: BattleSnapshot? = null,
        autoAdvanceAttempt: Int = 0,
    ) {
        _uiState.value = _uiState.value.copy(isLoading = true, message = null)
        try {
            // 动作响应里的最终一击可能在重新加载战斗页前就已送达。
            val knownRound = actionSnapshot?.round ?: ledger.round
            val victory = actionSnapshot?.outcome == BattleOutcome.Victory
            if (actionSnapshot != null && (actionSnapshot.isFinal ||
                    victory && knownRound != null && knownRound.current == knownRound.total)) {
                ledger.mergeAction(actionSnapshot)
                showSettlement(actionSnapshot.outcome)
                return
            }
            // 每轮结束（nextRound）不弹窗，直接 GET 战斗页自动进入下一轮。
            val res = httpClient.get(lastBattleUrl)
            if (!res.isSuccess) {
                if (actionSnapshot != null) ledger.mergeAction(actionSnapshot)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = BattleMessage.requestFailure(res.statusCode),
                    log = visibleLog(),
                )
                return
            }
            handleFetchedBattleHtml(res, actionSnapshot, autoAdvanceAttempt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Battle load failed")
            _uiState.value = _uiState.value.copy(isLoading = false, message = BattleMessage.LoadFailure)
        }
    }

    private suspend fun handleFetchedBattleHtml(
        res: com.hentaiverse.app.core.network.HttpFetchResult,
        actionSnapshot: BattleSnapshot?,
        autoAdvanceAttempt: Int,
    ) {
        val snapshot = BattleSnapshot.fromHtml(res.body)
        val page = parser.parse(res.body, res.finalUrl)
        if (actionSnapshot != null) ledger.mergeAction(actionSnapshot, snapshot) else ledger.merge(snapshot)
        val isRiddlePage = snapshot.isRiddle || page.riddle != null
        val active = page.isInBattle || isRiddlePage || snapshot.nextRound
        if (active || snapshot.isFinal) {
            battleSeen = true
            if (startedAtMillis == null) startedAtMillis = android.os.SystemClock.elapsedRealtime()
            lastBattleUrl = res.finalUrl
            battleStateManager.markInBattle()
        }
        if (snapshot.isFinal || !active && battleSeen) {
            showSettlement(snapshot.outcome ?: actionSnapshot?.outcome)
        } else if (!active) {
            battleStateManager.markEnded()
            newsMonitorManager.onBattleFinished()
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isRiddle = false,
                riddle = null,
                riddleImageBytes = null,
                isFinished = true,
            )
        } else if (snapshot.nextRound && !isRiddlePage && autoAdvanceAttempt < 2) {
            // 若当前页面仍停留在轮次过渡页，自动再拉一次进入下一轮（最多 2 次防死循环）。
            doFetchBattle(actionSnapshot = null, autoAdvanceAttempt = autoAdvanceAttempt + 1)
        } else {
            val riddleData = if (isRiddlePage) {
                page.riddle ?: BattleRiddleData(formAction = res.finalUrl)
            } else null
            val riddleBytes = if (riddleData != null && riddleData.imageUrl.isNotBlank()) {
                httpClient.getBytes(riddleData.imageUrl)
            } else null

            val ledgerCooldowns = BattleCooldowns.fromTurns(ledger.turns)
            val enrichedPage = page.copy(
                quickSkills = page.quickSkills.map { skill ->
                    val key = skill.name.trim().lowercase(java.util.Locale.ROOT)
                    if (skill.isAvailable) {
                        skillLastUsedTurn.remove(key)
                        skill.copy(cooldownTurns = null)
                    } else if (skill.maxCooldownTurns != null) {
                        val tracked = skillLastUsedTurn[key]
                        val cd = if (tracked != null) {
                            // 与 Monsterbation ShowCooldowns 公式一致：cooldown = info[2] - timelog.turn + used
                            (skill.maxCooldownTurns - (actionTurnCounter - tracked)).takeIf { it > 0 }
                        } else {
                            skill.cooldownTurns ?: ledgerCooldowns.remaining(skill.name, skill.maxCooldownTurns)
                        }
                        skill.copy(cooldownTurns = cd)
                    } else skill
                },
                items = page.items.map { item ->
                    val key = item.name.trim().lowercase(java.util.Locale.ROOT)
                    if (item.isAvailable) {
                        itemLastUsedAction.remove(key)
                        item.copy(cooldownTurns = null)
                    } else {
                        // 对齐 Monsterbation：物品冷却 = 41 - timelog.action + used
                        val lastUsed = itemLastUsedAction[key]
                        val cd = lastUsed?.let { (ITEM_COOLDOWN_ACTIONS - (totalActionCounter - it)).takeIf { rem -> rem > 0 } }
                        item.copy(cooldownTurns = cd)
                    }
                },
            )
            val newlySparked = enrichedPage.sparkTriggered && !wasSparkTriggered
            wasSparkTriggered = enrichedPage.sparkTriggered
            _uiState.value = _uiState.value.copy(
                page = if (enrichedPage.isInBattle) enrichedPage else (_uiState.value.page ?: enrichedPage),
                isLoading = false,
                log = visibleLog(),
                actionsPerSecond = currentRate(),
                canAdvanceRound = snapshot.nextRound,
                isRiddle = isRiddlePage,
                riddle = riddleData,
                riddleImageBytes = riddleBytes,
                showSparkAlert = if (newlySparked) true else _uiState.value.showSparkAlert,
            )
        }
    }

    private fun showSettlement(outcome: BattleOutcome?) {
        val elapsed = startedAtMillis?.let { (android.os.SystemClock.elapsedRealtime() - it).coerceAtLeast(0) }
        val stats = BattleSettlementStats.compute(ledger.turns, outcome ?: BattleOutcome.Unknown, ledger.round, elapsed)
        _uiState.value = _uiState.value.copy(
            isLoading = false, settlement = stats, canAdvanceRound = false, log = visibleLog(),
        )
        // 遭遇战结算完成，立即拉取下一场遭遇战 key（若冷却已好可直接连打两场）
        newsMonitorManager.onBattleFinished()
    }

    fun confirmSettlement() {
        val state = _uiState.value
        if (state.settlement == null || state.isFinished) return
        battleStateManager.markEnded()
        newsMonitorManager.onBattleFinished()
        _uiState.value = state.copy(isFinished = true)
    }

    // ── 战斗动作 ─────────────────────────────────────────────────────────────

    /** 普通攻击指定敌人。 */
    fun attack(target: BattleEnemy) {
        submitAction(mode = "attack", target = target.targetIndex, skillInt = 0)
    }

    /** 释放技能（友好技能 target 忽略，敌对技能需指定 target；自动区分 magic / skill 模式）。 */
    fun castSkill(skill: QuickSkill, target: BattleEnemy?) {
        val targetIdx = if (skill.isFriendly) 0 else target?.targetIndex ?: 0
        submitAction(mode = skill.actionMode.ifBlank { "magic" }, target = targetIdx, skillInt = skill.skillId)
    }

    /** 使用战斗物品（对自己使用，无需目标）。 */
    fun useItem(item: BattleItem) {
        submitAction(mode = "item", target = 0, skillStr = item.skillId.toString())
    }

    /** spirit / defend / focus 等无需目标的动作。 */
    fun doAction(action: String) {
        submitAction(mode = action, target = 0, skillInt = 0)
    }

    private fun submitAction(mode: String, target: Int, skillInt: Int? = null, skillStr: String? = null) {
        val state = _uiState.value
        val page = state.page ?: return
        if (isDebugTestMode) {
            simulateDebugAction(mode, target, skillInt)
            return
        }
        if (page.battleToken.isBlank() || state.isSubmitting || state.isLoading || state.canAdvanceRound ||
            state.settlement != null || state.isRiddle || state.isFinished) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            try {
                val body = buildJsonObject {
                    put("type", "battle")
                    put("method", "action")
                    put("token", page.battleToken)
                    put("mode", mode)
                    put("target", target)
                    when {
                        skillInt != null -> put("skill", JsonPrimitive(skillInt))
                        skillStr != null -> put("skill", JsonPrimitive(skillStr))
                        else -> put("skill", JsonPrimitive(0))
                    }
                }
                val submittedSkillName = if (mode == "magic" || mode == "skill") {
                    page.quickSkills.firstOrNull { it.skillId == skillInt }?.name
                        ?: page.spells.firstOrNull { it.skillId == skillInt }?.name
                        ?: skillInt?.let { com.hentaiverse.app.feature.battle.data.SKILL_NAMES[it] }
                } else null
                val submittedItemName = if (mode == "item") {
                    page.items.firstOrNull { it.skillId.toString() == skillStr }?.name
                } else null
                recordAction()
                val res = httpClient.postJson(JSON_URL, body.toString())
                Timber.d("Battle action $mode target=$target -> HTTP ${res.statusCode}")
                if (res.isSuccess) {
                    totalActionCounter++
                    if (mode == "item" && !submittedItemName.isNullOrBlank()) {
                        itemLastUsedAction[submittedItemName.trim().lowercase(java.util.Locale.ROOT)] = totalActionCounter
                    }
                    if (mode == "attack" || mode == "defend" || mode == "focus" || mode == "magic" || mode == "skill") {
                        actionTurnCounter++
                        if ((mode == "magic" || mode == "skill") && !submittedSkillName.isNullOrBlank()) {
                            skillLastUsedTurn[submittedSkillName.trim().lowercase(java.util.Locale.ROOT)] = actionTurnCounter
                        }
                    }
                    doFetchBattle(BattleSnapshot.fromActionResponse(res.body))
                } else {
                    _uiState.value = _uiState.value.copy(message = BattleMessage.requestFailure(res.statusCode))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Battle action failed")
                _uiState.value = _uiState.value.copy(message = BattleMessage.LoadFailure)
            } finally {
                _uiState.value = _uiState.value.copy(isSubmitting = false)
            }
        }
    }

    private fun simulateDebugAction(mode: String, target: Int, skillInt: Int?) {
        val cur = _uiState.value
        val page = cur.page ?: return
        recordAction()
        val enemyName = page.enemies.firstOrNull { it.targetIndex == target }?.name ?: "Enemy"
        var nextVitals = page.vitals
        var nextEnemies = page.enemies
        val appendedLog = when (mode) {
            "spirit" -> {
                val nowActive = !page.vitals.spiritStanceActive
                nextVitals = page.vitals.copy(spiritStanceActive = nowActive)
                if (nowActive) "Spirit Stance Engaged" else "Spirit Stance Disabled"
            }
            "attack" -> {
                nextEnemies = page.enemies.map { e ->
                    if (e.targetIndex == target) e.copy(hpPercent = (e.hpPercent - 12).coerceAtLeast(5)) else e
                }
                "You 2x-crit $enemyName for 4,280 fire damage."
            }
            "magic" -> {
                val skillName = com.hentaiverse.app.feature.battle.data.SKILL_NAMES[skillInt]
                    ?: page.quickSkills.firstOrNull { it.skillId == skillInt }?.name ?: "Spell"
                if (target == 0) {
                    nextVitals = page.vitals.copy(hpPercent = (page.vitals.hpPercent + 10).coerceAtMost(100))
                    "You cast $skillName."
                } else {
                    nextEnemies = page.enemies.map { e ->
                        if (e.targetIndex == target) e.copy(hpPercent = (e.hpPercent - 18).coerceAtLeast(5)) else e
                    }
                    "Your $skillName hits $enemyName for 6,950 wind damage."
                }
            }
            "item" -> "You use Health Elixir."
            "defend" -> "You are Defending."
            "focus" -> {
                val orbs = (page.vitals.overchargeOrbs + 1f).coerceAtMost(10f)
                nextVitals = page.vitals.copy(overchargeOrbs = orbs, overchargePercent = (orbs * 25f).toInt())
                "You are Focusing."
            }
            else -> "Action: $mode"
        }
        val nextLogs = (cur.log + BattleLogEntry(appendedLog)).takeLast(MAX_LOG_ENTRIES)
        // 沙盒模式下每次非物品行动让冷却中的技能倒数 1 回合
        val updatedSkills = if (mode != "item") {
            page.quickSkills.map { qs ->
                val cd = qs.cooldownTurns
                if (cd != null && cd > 1) {
                    qs.copy(cooldownTurns = cd - 1)
                } else if (cd == 1) {
                    qs.copy(cooldownTurns = null, isAvailable = true)
                } else qs
            }
        } else page.quickSkills
        _uiState.value = cur.copy(
            page = page.copy(vitals = nextVitals, enemies = nextEnemies, quickSkills = updatedSkills, log = nextLogs),
            log = nextLogs,
            actionsPerSecond = currentRate(),
        )
    }

    companion object {
        const val BATTLE_URL = "https://hentaiverse.org/"
        const val JSON_URL = "https://hentaiverse.org/json"
        const val BATTLE_POLL_INTERVAL_MS = 5_000L
        const val MAX_LOG_ENTRIES = 200
        const val RATE_WINDOW_MS = 10_000L
        const val ITEM_COOLDOWN_ACTIONS = 41
    }
}
