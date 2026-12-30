package com.hv.pocket.feature.battle.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.hv.ItemPriceRepository
import com.hv.pocket.core.hv.ItemPriceSnapshot
import com.hv.pocket.core.hv.SkillTargetRegistry
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.battle.data.BattleCooldowns
import com.hv.pocket.feature.battle.data.BattleDamagePopup
import com.hv.pocket.feature.battle.data.BattleEffect
import com.hv.pocket.feature.battle.data.BattleEnemy
import com.hv.pocket.feature.battle.data.BattleHitEffectParser
import com.hv.pocket.feature.battle.data.BattleWorldSession
import com.hv.pocket.feature.battle.data.BattleHistoryRepository
import com.hv.pocket.feature.battle.data.BattleItem
import com.hv.pocket.feature.battle.data.BattleLogEntry
import com.hv.pocket.feature.battle.data.BattleLogLedger
import com.hv.pocket.feature.battle.data.BattleMacroRepository
import com.hv.pocket.feature.battle.data.BattleOutcome
import com.hv.pocket.feature.battle.data.BattlePage
import com.hv.pocket.feature.battle.data.BattleRiddleData
import com.hv.pocket.feature.battle.data.BattleRound
import com.hv.pocket.feature.battle.data.BattleRuleRepository
import com.hv.pocket.feature.battle.data.BattleSettlement
import com.hv.pocket.feature.battle.data.BattleSettlementStats
import com.hv.pocket.feature.battle.data.BattleSnapshot
import com.hv.pocket.feature.battle.data.BattleParser
import com.hv.pocket.feature.battle.data.BattleVitals
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
import com.hv.pocket.feature.battle.data.QuickSkill
import com.hv.pocket.feature.battle.data.RuleSkillCatalogEntry
import com.hv.pocket.feature.battle.data.Spell
import com.hv.pocket.feature.battle.domain.BattleMacro
import com.hv.pocket.feature.battle.domain.BattleMacroDecision
import com.hv.pocket.feature.battle.domain.BattleMacroEngine
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.battle.domain.MacroTriggerMode
import com.hv.pocket.feature.battle.domain.BattleType
import com.hv.pocket.feature.battle.domain.BattleRuleContext
import com.hv.pocket.feature.battle.domain.BattleRuleDecision
import com.hv.pocket.feature.battle.domain.BattleRuleEngine
import com.hv.pocket.feature.battle.domain.BattleStateManager
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

data class BattleLevelUpEvent(
    val level: Int,
    val id: Long = System.nanoTime(),
)

data class FriendshipCannonEvent(
    val id: Long = System.nanoTime(),
)

internal data class BattleUiState(
    val page: BattlePage? = null,
    val isLoading: Boolean = false,
    val message: BattleMessage? = null,
    val isSubmitting: Boolean = false,
    val log: List<BattleLogEntry> = emptyList(),
    val actionsPerSecond: Float = 0f,
    /** 最近一次战斗网络请求往返延迟（毫秒）；未测得时为 null。 */
    val lastLatencyMs: Long? = null,
    val round: BattleRound? = null,
    val settlement: BattleSettlement? = null,
    val canAdvanceRound: Boolean = false,
    val isRiddle: Boolean = false,
    val riddle: BattleRiddleData? = null,
    val riddleImageBytes: ByteArray? = null,
    val isRiddleImageLoading: Boolean = false,
    val isRiddleSubmitting: Boolean = false,
    val isFinished: Boolean = false,
    val showSparkAlert: Boolean = false,
    /** 待玩家二次确认的逃跑请求（非 null 时弹出确认框）。 */
    val pendingFleeSkill: QuickSkill? = null,
    val latestHitPopups: List<BattleDamagePopup> = emptyList(),
    val levelUpEvent: BattleLevelUpEvent? = null,
    val friendshipCannonEvent: FriendshipCannonEvent? = null,
    val ruleAlert: BattleRuleDecision.ShowGuiAlert? = null,
    val ruleToast: String? = null,
    val pauseHoldSignal: Long = 0L,
    /** 当前正在运行的「循环判断（本轮）」规则 ID（非 null 时按钮高亮并支持一键停止）。 */
    val activeLoopRuleId: String? = null,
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
    private val battleRuleRepository: BattleRuleRepository,
    private val battleMacroRepository: BattleMacroRepository,
    private val equippedGearCache: EquippedGearCache,
    private val equippedBattleItemsCache: EquippedBattleItemsCache,
    private val battleWorldSession: BattleWorldSession,
    private val alertFeedbackPlayer: com.hv.pocket.core.system.AlertFeedbackPlayer,
    private val battleHistoryRepository: BattleHistoryRepository,
    private val characterOverviewRepository: com.hv.pocket.feature.character.data.CharacterOverviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BattleUiState())
    internal val uiState: StateFlow<BattleUiState> = _uiState.asStateFlow()

    private var sequenceJob: Job? = null
    private var actionJob: Job? = null
    private var fetchJob: Job? = null
    private var fetchIsBackgroundPoll: Boolean = false
    private var lastCelebratedLevel: Int = 0
    private var debugTestLevel: Int = 72

    fun consumeLevelUpEvent(id: Long) {
        if (_uiState.value.levelUpEvent?.id == id) {
            _uiState.value = _uiState.value.copy(levelUpEvent = null)
        }
    }

    fun consumeFriendshipCannonEvent(id: Long) {
        if (_uiState.value.friendshipCannonEvent?.id == id) {
            _uiState.value = _uiState.value.copy(friendshipCannonEvent = null)
        }
    }

    /** 多步宏 / 多动作规则正在串行执行时拒绝并发重入。 */
    private fun isSequenceActive(): Boolean = sequenceJob?.isActive == true

    private fun canContinueBattleSequence(): Boolean {
        val cur = _uiState.value
        return cur.page != null &&
            cur.settlement == null &&
            !cur.isRiddle &&
            !cur.isFinished &&
            !cur.canAdvanceRound &&
            !cur.showSparkAlert
    }

    val itemPriceSnapshot: StateFlow<ItemPriceSnapshot> = itemPriceRepository.snapshot

    val battleLogHeightFraction: StateFlow<Float> = appPreferencesRepository.prefs
        .map { it.battleLogHeightFraction }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BATTLE_LOG_DEFAULT_FRACTION)

    val appPrefs: StateFlow<AppPreferences> = appPreferencesRepository.prefs
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    /** 当前活跃世界（主世界 / 异世界）的战斗规则与快捷按钮流，主/异世界完全隔离。 */
    val battleRules: StateFlow<List<BattleRule>> = kotlinx.coroutines.flow.combine(
        battleRuleRepository.rules,
        battleRuleRepository.isekaiRules,
        battleWorldSession.isekaiFlow,
        appPreferencesRepository.prefs,
    ) { persistent, isekai, lockedIsekai, prefs ->
        val useIsekai = lockedIsekai ?: prefs.isekaiMode
        if (useIsekai) isekai else persistent
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val battleMacros: StateFlow<List<BattleMacro>> = battleMacroRepository.macros
        .stateIn(viewModelScope, SharingStarted.Eagerly, BattleMacroEngine.defaultMacros())

    val equippedWeapon: StateFlow<EquippedWeaponSnapshot> = equippedGearCache.mainHand
    val equippedOffHand: StateFlow<EquippedWeaponSnapshot> = equippedGearCache.offHand
    val carriedBattleItems: StateFlow<List<CarriedBattleItem>> = equippedBattleItemsCache.carriedItems
    val skillCatalog: StateFlow<List<RuleSkillCatalogEntry>> = equippedBattleItemsCache.skillCatalog

    fun setBattleLogHeightFraction(fraction: Float) {
        viewModelScope.launch {
            appPreferencesRepository.setBattleLogHeightFraction(fraction.coerceIn(0f, 1f))
        }
    }

    fun setBattleBuffDisplay(mode: String) = viewModelScope.launch { appPreferencesRepository.setBattleBuffDisplay(mode) }
    fun setBattleShowHitEffects(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowHitEffects(enabled) }
    fun setBattleShowSpikeHitEffects(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowSpikeHitEffects(enabled) }
    fun setBattleShowMonsterHp(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowMonsterHp(enabled) }
    fun setBattleShortenMonsterHpBars(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShortenMonsterHpBars(enabled) }
    fun setBattleShowStatusBar(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowStatusBar(enabled) }
    fun setBattleShowEnemyList(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowEnemyList(enabled) }
    fun setBattleShowQuickBar(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowQuickBar(enabled) }
    fun setBattleShowActionBar(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowActionBar(enabled) }
    fun setBattleShowLogDrawer(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowLogDrawer(enabled) }
    fun setBattleShowCustomBar(enabled: Boolean) = viewModelScope.launch { appPreferencesRepository.setBattleShowCustomBar(enabled) }
    fun setBattleLayoutOrder(order: List<BattleModuleSlot>) = viewModelScope.launch { appPreferencesRepository.setBattleLayoutOrder(order) }

    fun toggleBattleRule(id: String, enabled: Boolean) = viewModelScope.launch { battleRuleRepository.toggleRule(id, enabled) }
    fun moveBattleRule(id: String, delta: Int) = viewModelScope.launch { battleRuleRepository.moveRule(id, delta) }
    fun deleteBattleRule(id: String) = viewModelScope.launch { battleRuleRepository.deleteRule(id) }
    fun saveBattleRule(rule: BattleRule) = viewModelScope.launch { battleRuleRepository.updateRule(rule) }
    fun importBattleRules(rawJson: String, onResult: (Result<Int>) -> Unit) = viewModelScope.launch {
        onResult(battleRuleRepository.importFromJson(rawJson))
    }
    fun toggleBattleMacro(id: String, enabled: Boolean) = viewModelScope.launch { battleMacroRepository.toggleMacro(id, enabled) }
    fun moveBattleMacro(id: String, delta: Int) = viewModelScope.launch { battleMacroRepository.moveMacro(id, delta) }
    fun deleteBattleMacro(id: String) = viewModelScope.launch { battleMacroRepository.deleteMacro(id) }
    fun saveBattleMacro(macro: BattleMacro) = viewModelScope.launch { battleMacroRepository.updateMacro(macro) }
    fun importBattleMacros(rawJson: String, onResult: (Result<Int>) -> Unit) = viewModelScope.launch {
        onResult(battleMacroRepository.importFromJson(rawJson))
    }
    fun resetBattleMacros() = viewModelScope.launch { battleMacroRepository.resetDefaults() }

    /**
     * 执行自定义快捷宏（严格仅限对自身生效的物品/卷轴与治疗增益魔法）：
     * - [MacroTriggerMode.SEQUENTIAL]：顺序触发，每次点按执行第一个未冷却、未重复挂 Buff 的步骤；
     * - [MacroTriggerMode.BATCH_ALL]：同时触发，点按一次自动依次连发所有当前可用步骤（遇冷却/未携带/已生效跳过，遇战局结束/小马/爆火花立即中止）。
     */
    fun executeCustomMacro(macro: BattleMacro) {
        val state = _uiState.value
        val page = state.page ?: return
        if (state.showSparkAlert) return
        if (state.isSubmitting || state.isLoading || state.settlement != null || state.isRiddle || state.isFinished) return

        if (macro.triggerMode == MacroTriggerMode.SEQUENTIAL) {
            when (val decision = BattleMacroEngine.evaluate(macro, page)) {
                is BattleMacroDecision.UseBattleItem -> {
                    if (!decision.warning.isNullOrBlank()) {
                        _uiState.value = _uiState.value.copy(ruleToast = decision.warning)
                    }
                    useItem(decision.item)
                }
                is BattleMacroDecision.CastFriendlySkill -> {
                    castSkill(decision.skill, null)
                }
                is BattleMacroDecision.NothingToDo -> {
                    _uiState.value = _uiState.value.copy(ruleToast = decision.message)
                }
            }
            return
        }

        // 同时触发（一键连发所有可用步骤，每步最多触发一次）
        if (isSequenceActive()) return
        sequenceJob = viewModelScope.launch {
            val executedSteps = mutableSetOf<Int>()
            var executedCount = 0
            for (attempt in macro.steps.indices) {
                if (!canContinueBattleSequence()) break
                val curPage = _uiState.value.page ?: break

                when (val decision = BattleMacroEngine.evaluate(macro, curPage, executedSteps)) {
                    is BattleMacroDecision.UseBattleItem -> {
                        executedSteps += decision.stepIndex
                        if (!decision.warning.isNullOrBlank()) {
                            _uiState.value = _uiState.value.copy(ruleToast = decision.warning)
                        }
                        val ok = submitActionAndWait(
                            mode = "items",
                            target = 0,
                            skillStr = decision.item.skillId.toString(),
                        )
                        if (!ok) break
                        executedCount++
                        kotlinx.coroutines.delay(120L)
                    }
                    is BattleMacroDecision.CastFriendlySkill -> {
                        executedSteps += decision.stepIndex
                        val ok = submitActionAndWait(
                            mode = decision.skill.actionMode.ifBlank { "magic" },
                            target = 0,
                            skillInt = decision.skill.skillId,
                        )
                        if (!ok) break
                        executedCount++
                        kotlinx.coroutines.delay(120L)
                    }
                    is BattleMacroDecision.NothingToDo -> {
                        if (executedCount == 0) {
                            _uiState.value = _uiState.value.copy(ruleToast = decision.message)
                        }
                        break
                    }
                }
            }
        }
    }

    /**
     * 执行单条规则决策。
     * 返回 false 表示应中断该规则后续动作（请求失败 / 需要玩家确认 / 主动暂停）。
     */
    private suspend fun applyRuleDecision(decision: BattleRuleDecision): Boolean = when (decision) {
        is BattleRuleDecision.CastQuickSkill -> {
            val skill = decision.skill
            if (isFleeSkill(skill)) {
                // 逃跑需要二次确认：挂起等玩家点击，并中断该规则的后续动作
                if (_uiState.value.pendingFleeSkill == null) {
                    _uiState.value = _uiState.value.copy(pendingFleeSkill = skill)
                }
                false
            } else {
                val selfCast = SkillTargetRegistry.isSelfCast(skill.skillId, skill.name, skill.isFriendly)
                submitActionAndWait(
                    mode = skill.actionMode.ifBlank { "magic" },
                    target = if (selfCast) 0 else decision.target?.targetIndex ?: 0,
                    skillInt = skill.skillId,
                )
            }
        }

        is BattleRuleDecision.CastSpellBook -> {
            val spell = decision.spell
            val selfCast = SkillTargetRegistry.isSelfCast(spell.skillId, spell.name, spell.isFriendly)
            submitActionAndWait(
                mode = spell.actionMode.ifBlank { "magic" },
                target = if (selfCast) 0 else decision.target?.targetIndex ?: 0,
                skillInt = spell.skillId,
            )
        }

        is BattleRuleDecision.UseBattleItem -> {
            if (!decision.warning.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(ruleToast = decision.warning)
            }
            submitActionAndWait(mode = "items", target = 0, skillStr = decision.item.skillId.toString())
        }

        is BattleRuleDecision.RunBasicAction -> when (decision.mode.lowercase()) {
            "attack" -> decision.target?.targetIndex
                ?.let { submitActionAndWait(mode = "attack", target = it, skillInt = 0) } ?: true
            "spirit", "spirit_on", "spirit_off" ->
                submitActionAndWait(mode = "spirit", target = 0, skillInt = 0)
            "defend", "focus" ->
                submitActionAndWait(mode = decision.mode.lowercase(), target = 0, skillInt = 0)
            else -> true
        }

        is BattleRuleDecision.ShowGuiAlert -> {
            _uiState.value = _uiState.value.copy(
                ruleAlert = decision,
                activeLoopRuleId = null,
                pauseHoldSignal = System.currentTimeMillis(),
            )
            false
        }

        is BattleRuleDecision.ShowGuiToast -> {
            _uiState.value = _uiState.value.copy(ruleToast = decision.message)
            true
        }

        is BattleRuleDecision.PauseHoldAttack -> {
            _uiState.value = _uiState.value.copy(
                pauseHoldSignal = System.currentTimeMillis(),
                ruleToast = decision.message.ifBlank { "已暂停长按连击（${decision.ruleName}）" },
            )
            false
        }

        is BattleRuleDecision.StopAllLoops -> {
            _uiState.value = _uiState.value.copy(
                activeLoopRuleId = null,
                pauseHoldSignal = System.currentTimeMillis(),
                ruleToast = decision.message.ifBlank { "已停止所有循环（${decision.ruleName}）" },
            )
            true
        }

        is BattleRuleDecision.PlaySound -> {
            alertFeedbackPlayer.play(decision.sound, decision.volumePercent)
            true
        }

        is BattleRuleDecision.Vibrate -> {
            alertFeedbackPlayer.vibrate(decision.durationMs, decision.amplitude)
            true
        }
    }

    fun dismissRuleAlert() { _uiState.value = _uiState.value.copy(ruleAlert = null) }
    fun consumeBattleReturnRoute(): String? = battleStateManager.consumeReturnRoute()

    fun dismissRuleToast() { _uiState.value = _uiState.value.copy(ruleToast = null) }

    /** 手动立即中止当前正在运行的「循环判断（本轮）」任务。 */
    fun stopActiveRuleLoop(toastMessage: String? = "已停止本轮循环") {
        sequenceJob?.cancel()
        sequenceJob = null
        _uiState.value = _uiState.value.copy(
            activeLoopRuleId = null,
            ruleToast = toastMessage ?: _uiState.value.ruleToast,
        )
    }

    /** 若当前有后台定时轮询刷新在跑，立即取消并解锁，绝不阻塞用户手动操作。 */
    private fun cancelBackgroundFetchIfRunning() {
        if (fetchIsBackgroundPoll && fetchJob?.isActive == true) {
            fetchJob?.cancel()
            fetchJob = null
            fetchIsBackgroundPoll = false
            if (_uiState.value.isLoading) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    /** 用户发起任何手动操作（点击怪物/放技能/用物品/进设置/切页面等）时立即中止当前循环与串行动作。 */
    fun cancelActiveLoopForUserAction() {
        cancelBackgroundFetchIfRunning()
        if (sequenceJob != null || _uiState.value.activeLoopRuleId != null) {
            sequenceJob?.cancel()
            sequenceJob = null
            _uiState.value = _uiState.value.copy(activeLoopRuleId = null)
        }
    }

    private fun buildRuleContext(page: BattlePage, selectedTargetIndex: Int?): BattleRuleContext {
        val target = page.enemies.firstOrNull { it.targetIndex == selectedTargetIndex }
            ?: page.enemies.firstOrNull()
        val battleMainHand = equippedGearCache.mainHandForWorld(page.isIsekaiWorld)
        val battleOffHand = equippedGearCache.offHandForWorld(page.isIsekaiWorld)
        return BattleRuleContext(
            equippedWeapon = battleMainHand,
            equippedOffHand = battleOffHand,
            playerVitals = page.vitals,
            playerEffects = page.playerEffects,
            sparkTriggered = page.sparkTriggered,
            selectedEnemy = target,
            allEnemies = page.enemies,
            quickSkills = page.quickSkills,
            spells = page.spells,
            items = page.items,
            roundNumber = ledger.round?.current ?: 1,
            totalRounds = ledger.round?.total,
            battleType = resolveCurrentBattleType(),
            towerFloor = resolveCurrentTowerFloor(page),
            playerLevel = characterOverviewRepository.state.value.page?.levelNumber,
            difficulty = characterOverviewRepository.state.value.page?.difficultyName?.takeIf { it.isNotBlank() },
        )
    }

    private fun resolveCurrentTowerFloor(page: BattlePage): Int? {
        BattleType.detectTowerFloorFromLogs(
            ledger.turns.asSequence().flatMap { it.lines.asSequence() }.map { it.text }.asIterable(),
        )?.let { return it }
        return BattleType.detectTowerFloorFromLogs(page.log.map { it.raw })
    }

    private suspend fun executeDecisionList(decisions: List<BattleRuleDecision>): Boolean {
        for (decision in decisions) {
            if (!canContinueBattleSequence()) return false
            val keepGoing = applyRuleDecision(decision)
            if (!keepGoing) return false
            val isInstantFeedback = decision is BattleRuleDecision.Vibrate ||
                decision is BattleRuleDecision.PlaySound ||
                decision is BattleRuleDecision.ShowGuiToast
            if (!isInstantFeedback) {
                delay(RULE_ACTION_GAP_MS)
            }
        }
        return true
    }

    /**
     * 在当前轮次内循环重判 [loopNode]：
     * 每次动作完成后重新读取最新战场状态；换轮、出现「下一轮」按钮、条件不再满足或触发提醒/火花时立即停止并重置。
     */
    private suspend fun runSingleRoundLoop(
        loopNode: BattleRule,
        loopOwnerId: String,
        startRound: Int,
        initialTargetIndex: Int? = null,
    ) {
        _uiState.value = _uiState.value.copy(activeLoopRuleId = loopOwnerId)
        alertFeedbackPlayer.acquireBattleLoopWakeLock()
        try {
            var turns = 0
            while (turns < 60) {
                if (!canContinueBattleSequence()) break
                val curState = _uiState.value
                val curPage = curState.page ?: break
                // 换轮或本轮结束等待进入下一轮时，强制停止并重置（绝不跨轮全自动）
                if (curState.canAdvanceRound) break
                val curRound = ledger.round?.current ?: 1
                if (curRound != startRound) break

                val freshCtx = buildRuleContext(curPage, initialTargetIndex)
                val turnDecisions = BattleRuleEngine.evaluateLoopNodeTurn(loopNode, freshCtx)
                if (turnDecisions.isEmpty()) break

                val ok = executeDecisionList(turnDecisions)
                if (!ok) break
                // 若本回合执行了「停止所有循环」或用户已手动中止，立刻退出循环
                if (_uiState.value.activeLoopRuleId != loopOwnerId) break
                turns++
            }
        } finally {
            alertFeedbackPlayer.releaseBattleLoopWakeLock()
            if (_uiState.value.activeLoopRuleId == loopOwnerId) {
                _uiState.value = _uiState.value.copy(activeLoopRuleId = null)
            }
        }
    }

    /**
     * 按当前已启用的条件判断规则执行一步半自动操作（类 MB 单击推进）。
     * 当 [fallbackBasicAttack] 为 true（单纯点击怪物时）：若无规则命中，自动退回普通攻击/法杖敲击（与原版网页一致）。
     */
    fun executeRuleStep(selectedTargetIndex: Int?, fallbackBasicAttack: Boolean = false) {
        cancelBackgroundFetchIfRunning()
        if (_uiState.value.activeLoopRuleId != null) {
            stopActiveRuleLoop("检测到手动操作，已停止本轮循环")
            return
        }
        val state = _uiState.value
        val page = state.page ?: return
        // 爆火花弹窗未确认时禁止任何自动/半自动动作
        if (state.showSparkAlert) return
        if (state.isSubmitting || state.isLoading || state.settlement != null || state.isRiddle || state.isFinished) return

        val context = buildRuleContext(page, selectedTargetIndex)
        val target = context.selectedEnemy
        val battleMainHand = context.equippedWeapon

        val (decisions, loopNode) = BattleRuleEngine.evaluateTapWithLoop(battleRules.value, context)
        if (decisions.isEmpty()) {
            if (fallbackBasicAttack && target != null) {
                if (!battleMainHand.isKnown &&
                    battleRules.value.any { it.enabled && BattleRuleEngine.usesWeaponCondition(it) } &&
                    !warnedUnknownWeapon
                ) {
                    warnedUnknownWeapon = true
                    _uiState.value = _uiState.value.copy(
                        ruleToast = "尚未同步主手武器（本回合退回普攻），返回主页或装备页后将自动识别",
                    )
                }
                attack(target)
            } else {
                _uiState.value = _uiState.value.copy(ruleToast = "")
            }
            return
        }

        // 一条规则可以配置多个动作：按顺序串行提交，任一动作失败或战斗中断即停止剩余动作。
        if (isSequenceActive()) return
        val startRound = ledger.round?.current ?: 1
        sequenceJob = viewModelScope.launch {
            val ok = executeDecisionList(decisions)
            if (ok && loopNode != null) {
                runSingleRoundLoop(
                    loopNode = loopNode,
                    loopOwnerId = loopNode.id,
                    startRound = startRound,
                    initialTargetIndex = selectedTargetIndex,
                )
            }
        }
    }

    /**
     * 执行「战斗快捷按钮」触发的条件判断规则（合并原快捷宏能力）：
     * - 若该按钮对应的本轮循环正在运行，再次点击立即中止；
     * - 否则先执行一次性动作（振动/补魔药/三长效等），再对命中的「循环判断（本轮）」节点逐回合重判直到换轮或条件不满足。
     */
    fun executeButtonRule(rule: BattleRule) {
        if (_uiState.value.activeLoopRuleId == rule.id) {
            stopActiveRuleLoop("已停止「${rule.effectiveButtonLabel}」")
            return
        }
        cancelActiveLoopForUserAction()
        val state = _uiState.value
        val page = state.page ?: return
        if (state.showSparkAlert) return
        if (state.isSubmitting || state.isLoading || state.settlement != null || state.isRiddle || state.isFinished) return

        val context = buildRuleContext(page, selectedTargetIndex = null)
        val plan = BattleRuleEngine.planButtonRule(rule, context)
        if (plan.immediateDecisions.isEmpty() && plan.loopNodes.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                ruleToast = "「${rule.effectiveButtonLabel}」当前无需执行或条件未满足",
            )
            return
        }
        if (isSequenceActive()) return
        val startRound = ledger.round?.current ?: 1
        sequenceJob = viewModelScope.launch {
            val ok = executeDecisionList(plan.immediateDecisions)
            if (!ok) return@launch
            for (loopNode in plan.loopNodes) {
                runSingleRoundLoop(
                    loopNode = loopNode,
                    loopOwnerId = rule.id,
                    startRound = startRound,
                    initialTargetIndex = null,
                )
            }
        }
    }

    /** 自定义栏宏 1：依次补齐三种长效药水（生命饮剂 / 魔力饮剂 / 灵力饮剂），每次点击自动使用下一个未生效的饮剂。 */
    fun applyNextLongDraught() {
        val page = _uiState.value.page ?: return
        val pairs = listOf(
            "Regeneration" to "Health Draught",
            "Replenishment" to "Mana Draught",
            "Refreshment" to "Spirit Draught",
        )
        val activeNames = page.playerEffects.map { it.name.lowercase() }.toSet()
        for ((effectName, itemName) in pairs) {
            if (effectName.lowercase() in activeNames) continue
            val item = page.items.firstOrNull {
                it.name.equals(itemName, ignoreCase = true) && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0)
            }
            if (item != null) {
                useItem(item)
                return
            }
        }
        _uiState.value = _uiState.value.copy(ruleToast = "三种长效饮剂已齐或暂无可用饮剂")
    }

    /** 自定义栏宏 2：顺序治疗（生命药水 -> 生命秘药 -> 终极秘药 -> 治愈术/完全治疗术）。 */
    fun executeSequentialHeal() {
        val page = _uiState.value.page ?: return
        val itemOrder = listOf("Health Potion", "Health Elixir", "Last Elixir")
        for (name in itemOrder) {
            val item = page.items.firstOrNull {
                it.name.equals(name, ignoreCase = true) && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0)
            }
            if (item != null) {
                useItem(item)
                return
            }
        }
        val healSkill = listOf(313, 311).firstNotNullOfOrNull { id ->
            page.quickSkills.firstOrNull { it.skillId == id && it.isAvailable }
                ?: page.spells.firstOrNull { it.skillId == id }?.let { sp ->
                    QuickSkill(skillId = sp.skillId, name = sp.name, iconUrl = sp.iconUrl, isFriendly = true, isAvailable = true)
                }
        }
        if (healSkill != null) {
            castSkill(healSkill, null)
        } else {
            _uiState.value = _uiState.value.copy(ruleToast = "暂无可用的治疗药水或治疗法术")
        }
    }

    /** 自定义栏宏 3：按顺序补齐常用卷轴（加速/保护/影纱/吸收/生命/神之卷轴）。 */
    fun applyNextMissingScroll() {
        val page = _uiState.value.page ?: return
        val scrollChecks = listOf(
            "Hastened" to "Scroll of Swiftness",
            "Protection" to "Scroll of Protection",
            "Shadow Veil" to "Scroll of Shadows",
            "Absorbing Ward" to "Scroll of Absorption",
            "Spark of Life" to "Scroll of Life",
        )
        val activeNames = page.playerEffects.map { it.name.lowercase() }.toSet()
        for ((effectName, scrollName) in scrollChecks) {
            if (activeNames.any { it.contains(effectName.lowercase()) }) continue
            val item = page.items.firstOrNull {
                it.name.equals(scrollName, ignoreCase = true) && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0)
            }
            if (item != null) {
                useItem(item)
                return
            }
        }
        _uiState.value = _uiState.value.copy(ruleToast = "常用卷轴 Buff 已齐或未携带对应卷轴")
    }

    private var ledger = BattleLogLedger()
    private var detectedBattleType: BattleType = BattleType.UNKNOWN
    private var settlementRecorded: Boolean = false

    private fun resolveCurrentBattleType(): BattleType {
        if (detectedBattleType != BattleType.UNKNOWN) return detectedBattleType
        return battleStateManager.currentBattleType()
    }
    private val actionTimestamps = mutableListOf<Long>()
    private var battleSeen = false
    private var startedAtMillis: Long? = null
    private var lastBattleUrl = BATTLE_URL

    init {
        var observedEpoch = battleWorldSession.sessionEpoch.value
        viewModelScope.launch {
            battleWorldSession.sessionEpoch.collect { epoch ->
                if (epoch != observedEpoch) {
                    observedEpoch = epoch
                    if (!isDebugTestMode) {
                        resetForBattleWorldSwitch()
                    }
                }
            }
        }
    }

    /** 异世界战斗中途通过通知切入主世界遭遇战时，清空旧场次缓存并立即拉取新世界战斗页。 */
    private fun resetForBattleWorldSwitch() {
        sequenceJob?.cancel()
        sequenceJob = null
        actionJob?.cancel()
        actionJob = null
        fetchJob?.cancel()
        fetchJob = null
        hitPopupClearJob?.cancel()
        hitPopupClearJob = null
        ledger = BattleLogLedger()
        detectedBattleType = battleStateManager.currentBattleType()
        settlementRecorded = false
        peakActionsPerSecond = 0.0
        actionTimestamps.clear()
        battleSeen = false
        startedAtMillis = null
        lastBattleUrl = BATTLE_URL
        lastKnownItems = emptyMap()
        vitalsBaseline = null
        wasSparkTriggered = false
        warnedUnknownWeapon = false
        lastHitTurnSignature = ""
        actionTurnCounter = 0
        totalActionCounter = 0
        skillLastUsedTurn.clear()
        itemLastUsedAction.clear()
        itemLastUsedBySlot.clear()
        trackedItemsUsed.clear()
        _uiState.value = BattleUiState(isLoading = true)
        fetchIsBackgroundPoll = false
        fetchJob = viewModelScope.launch { doFetchBattle() }
    }

    /**
     * 本场战斗实际所在的世界：已锁定则用锁定值，否则从 DataStore 读取真实的 isekaiMode。
     * 绝不能读 `appPrefs.value.isekaiMode`：刚进入 BattleScreen 时 StateFlow 仍处于
     * `AppPreferences()` 初始值（isekaiMode=false），会导致异世界战斗首帧误拉主世界首页并反复踢回主界面。
     */
    private suspend fun currentBattleWorld(): Boolean =
        battleWorldSession.isekai ?: appPreferencesRepository.prefs.first().isekaiMode

    /**
     * 战斗中物品栏是固定的。冷却/暂不可用的槽位可能直接从页面消失，
     * 这里用上一次已知快照补齐缺失槽位并标记为不可用（界面置灰），
     * 避免物品「冷不丁不见」让玩家以为装备丢了。
     */
    private var lastKnownItems: Map<String, BattleItem> = emptyMap()

    /**
     * 战斗开始时的数值基准（HP / MP / SP）。
     *
     * 规则：进入战斗那一刻视为满值，之后百分比 = 当前值 ÷ 基准值。
     * 血条像素宽度只有整数级精度（低血量时误差可达十几个百分点），数值换算才是真正的 1% 精度。
     * 基准在观测到更大数值时自动抬升（治疗回满、上限被 buff 提高），避免长期低估。
     */
    private data class VitalsBaseline(val hp: Long = 0L, val mp: Long = 0L, val sp: Long = 0L)

    private var vitalsBaseline: VitalsBaseline? = null

    private fun enrichVitals(vitals: BattleVitals): BattleVitals {
        val hp = vitalToLong(vitals.hp)
        val mp = vitalToLong(vitals.mp)
        val sp = vitalToLong(vitals.sp)
        if (hp == null && mp == null && sp == null) return vitals

        // 强退重进中途战斗时，当前三围可能并非满值；用 HV 血条真实百分比反推上限，避免把残血/残蓝当成 100% 基准！
        fun estimateInitialMax(current: Long?, barPct: Int): Long {
            if (current == null || current <= 0L) return 0L
            return if (barPct in 1..99) {
                kotlin.math.round(current * 100.0 / barPct).toLong().coerceAtLeast(current)
            } else {
                current
            }
        }

        val base = vitalsBaseline
        val next = if (base == null) {
            VitalsBaseline(
                hp = estimateInitialMax(hp, vitals.hpPercent),
                mp = estimateInitialMax(mp, vitals.mpPercent),
                sp = estimateInitialMax(sp, vitals.spPercent),
            )
        } else {
            VitalsBaseline(
                hp = maxOf(base.hp, hp ?: 0L),
                mp = maxOf(base.mp, mp ?: 0L),
                sp = maxOf(base.sp, sp ?: 0L),
            )
        }
        vitalsBaseline = next
        fun percentOf(current: Long?, max: Long, fallback: Int): Int =
            if (current != null && max > 0L) {
                ((current * 100.0) / max).toInt().coerceIn(0, 100)
            } else {
                fallback
            }
        return vitals.copy(
            hpPercent = percentOf(hp, next.hp, vitals.hpPercent),
            mpPercent = percentOf(mp, next.mp, vitals.mpPercent),
            spPercent = percentOf(sp, next.sp, vitals.spPercent),
        )
    }

    /** "22,412" / "11196" / "—" → 数值；非数字返回 null。 */
    private fun vitalToLong(raw: String): Long? =
        raw.filter { it.isDigit() }.takeIf { it.isNotEmpty() }?.toLongOrNull()

    private fun mergeItemsWithLastKnown(current: List<BattleItem>): List<BattleItem> {
        val merged = linkedMapOf<String, BattleItem>()
        current.forEach { merged[it.ikey] = it }
        if (battleSeen) {
            lastKnownItems.forEach { (ikey, cached) ->
                if (ikey !in merged) merged[ikey] = cached.copy(isAvailable = false)
            }
        }
        lastKnownItems = merged
        return merged.values.sortedBy { battleItemSlotOrder(it.ikey) }
    }

    /** 与解析层一致的槽位顺序：普通 1..N → 宝石 → 注射剂 N1..N6 → 卷轴 S1..S6。 */
    private fun battleItemSlotOrder(ikey: String): Int {
        val key = ikey.removePrefix("ikey_")
        val num = key.dropWhile { !it.isDigit() }.toIntOrNull() ?: 0
        return when {
            key.startsWith("p", ignoreCase = true) -> 900 + num
            key.startsWith("n", ignoreCase = true) -> 1000 + num
            key.startsWith("s", ignoreCase = true) -> 2000 + num
            else -> num
        }
    }
    private var isDebugTestMode = false
    private var wasSparkTriggered = false
    private var wasRiddleActive = false
    private var warnedUnknownWeapon = false
    private var lastHitTurnSignature = ""
    private var hitPopupClearJob: kotlinx.coroutines.Job? = null
    // 对齐 Monsterbation.user.js 的 timelog.turn / timelog.action / timelog.lastuse：
    // 技能冷却按真实消耗回合动作（actionTurnCounter）计算；物品冷却按总行动数（totalActionCounter，41 行动冷却）计算。
    private var actionTurnCounter = 0
    private var totalActionCounter = 0
    private val skillLastUsedTurn = mutableMapOf<String, Int>()
    private val itemLastUsedAction = mutableMapOf<String, Int>()
    private val itemLastUsedBySlot = mutableMapOf<String, Int>()
    private val trackedItemsUsed = linkedMapOf<String, Int>()

    fun dismissSparkAlert() {
        _uiState.value = _uiState.value.copy(showSparkAlert = false)
    }

    fun startDebugTestMode() {
        if (isDebugTestMode && _uiState.value.page != null) return
        isDebugTestMode = true
        val quickSkills = listOf(
            QuickSkill(313, "Full-Cure", "/y/a/fullcure.png", "Q", isFriendly = true, isAvailable = true),
            QuickSkill(212, "Weaken", "/y/a/weaken.png", "1", isFriendly = false, isAvailable = true),
            QuickSkill(1111, "Orbital Friendship Cannon", "/y/a/sofc.png", "F", isFriendly = false, isAvailable = true),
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
        )
        val spells = quickSkills.map { qs ->
            Spell(
                skillId = qs.skillId,
                name = qs.name,
                iconUrl = qs.iconUrl,
                school = com.hv.pocket.feature.battle.data.SKILL_SCHOOL[qs.skillId]
                    ?: com.hv.pocket.feature.battle.data.MagicSchool.OTHER,
            )
        }
        val enemies = listOf(
            BattleEnemy(
                name = "Timepiece Phase II",
                hp = "184,500",
                targetIndex = 1,
                effects = listOf(
                    com.hv.pocket.feature.battle.data.BattleEffect("Imperiled", "/y/e/imperil.png"),
                    com.hv.pocket.feature.battle.data.BattleEffect("Coalesced Mana", "/y/e/coalescedmana.png"),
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
                    com.hv.pocket.feature.battle.data.BattleEffect("Weakened", "/y/e/weaken.png"),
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
                expPercent = 0.68f,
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
            lastLatencyMs = 68L,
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

    private var peakActionsPerSecond: Double = 0.0

    private fun currentRate(): Float {
        val cutoff = System.currentTimeMillis() - RATE_WINDOW_MS
        val recent = actionTimestamps.count { it >= cutoff }
        val rate = recent / (RATE_WINDOW_MS / 1000f)
        if (rate.toDouble() > peakActionsPerSecond) peakActionsPerSecond = rate.toDouble()
        return rate
    }

    fun fetchBattle(userInitiated: Boolean = false) {
        if (isDebugTestMode) return
        if (userInitiated) {
            val state = _uiState.value
            if (state.isFinished || state.settlement != null) return
            // 手动点刷新是最高优先级逃生舱：强制中止任何卡住的动作/循环/刷新请求，
            // 清空半开连接池并重置忙碌态，避免网络抖动或切换代理后战斗页永久卡死。
            cancelActiveLoopForUserAction()
            actionJob?.cancel()
            actionJob = null
            if (fetchJob?.isActive == true) {
                fetchJob?.cancel()
                fetchJob = null
                fetchIsBackgroundPoll = false
            }
            httpClient.evictIdleConnections()
            if (state.isSubmitting || state.isLoading || state.isRiddleSubmitting) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    isLoading = false,
                    isRiddleSubmitting = false,
                )
            }
            fetchIsBackgroundPoll = false
            fetchJob = viewModelScope.launch { doFetchBattle(silent = false) }
            return
        }
        if (_uiState.value.activeLoopRuleId != null) {
            // 本轮循环正在主动推进战斗，后台定时轮询跳过，避免干扰或误停循环
            return
        }
        val state = _uiState.value
        if (state.isLoading || state.isSubmitting || fetchJob?.isActive == true ||
            state.isFinished || state.isRiddle || state.settlement != null || state.canAdvanceRound) return
        fetchIsBackgroundPoll = true
        fetchJob = viewModelScope.launch { doFetchBattle(silent = state.page != null) }
    }

    fun advanceRound() {
        cancelActiveLoopForUserAction()
        val state = _uiState.value
        if (!state.canAdvanceRound || state.isLoading || state.isSubmitting || state.settlement != null) return
        fetchIsBackgroundPoll = false
        fetchJob = viewModelScope.launch { doFetchBattle() }
    }

    fun refreshAfterRiddle() {
        val state = _uiState.value
        if (!state.isRiddle || state.isLoading || state.isSubmitting || state.isRiddleSubmitting || state.settlement != null) return
        fetchIsBackgroundPoll = false
        fetchJob = viewModelScope.launch { doFetchBattle() }
    }

    /**
     * 仅重新拉取小马验证图，绝不重新 GET 战斗页（否则 HV 服务端会直接判定放弃/跳过本次小马题）。
     */
    fun retryRiddleImage() {
        val state = _uiState.value
        val riddle = state.riddle ?: return
        val imageUrl = riddle.imageUrl
        if (!state.isRiddle || state.isRiddleImageLoading || state.isRiddleSubmitting || imageUrl.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRiddleImageLoading = true)
            try {
                val bytes = httpClient.getBytesInWorld(
                    url = imageUrl,
                    isekai = currentBattleWorld(),
                    referer = riddle.formAction.ifBlank { lastBattleUrl },
                )
                _uiState.value = _uiState.value.copy(
                    riddleImageBytes = bytes ?: _uiState.value.riddleImageBytes,
                    isRiddleImageLoading = false,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Retry riddle image failed")
                _uiState.value = _uiState.value.copy(isRiddleImageLoading = false)
            }
        }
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
                val res = httpClient.postFormEntriesInWorld(
                riddle.formAction.ifBlank { lastBattleUrl },
                formEntries,
                currentBattleWorld(),
            )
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
        silent: Boolean = false,
    ) {
        if (!silent || _uiState.value.page == null) {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null)
        }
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
            // 世界锁定：异世界爬塔时可能通过通知进入主世界遭遇战，请求必须跟着战斗实际所在的世界。
            val reqStart = android.os.SystemClock.elapsedRealtime()
            val res = kotlinx.coroutines.withTimeout(12_000L) {
                httpClient.getInWorld(lastBattleUrl, currentBattleWorld())
            }
            val elapsedMs = (android.os.SystemClock.elapsedRealtime() - reqStart).coerceAtLeast(1L)
            if (actionSnapshot == null || _uiState.value.lastLatencyMs == null) {
                _uiState.value = _uiState.value.copy(lastLatencyMs = elapsedMs)
            }
            if (!res.isSuccess) {
                if (actionSnapshot != null) ledger.mergeAction(actionSnapshot)
                if (!silent) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        message = BattleMessage.requestFailure(res.statusCode),
                        log = visibleLog(),
                    )
                }
                return
            }
            handleFetchedBattleHtml(res, actionSnapshot, autoAdvanceAttempt)
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Timber.w(e, "Battle load timed out")
            httpClient.evictIdleConnections()
            if (!silent) {
                _uiState.value = _uiState.value.copy(isLoading = false, message = BattleMessage.LoadFailure)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Battle load failed")
            if (!silent) {
                _uiState.value = _uiState.value.copy(isLoading = false, message = BattleMessage.LoadFailure)
            }
        } finally {
            fetchIsBackgroundPoll = false
            if (_uiState.value.isLoading) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    private suspend fun handleFetchedBattleHtml(
        res: com.hv.pocket.core.network.HttpFetchResult,
        actionSnapshot: BattleSnapshot?,
        autoAdvanceAttempt: Int,
    ) {
        // 战斗页解析（Jsoup）放到后台线程，并且只解析一次：
        // 之前 BattleSnapshot 与 BattleParser 各自 Jsoup.parse 一遍、且都在主线程，
        // 是每回合/每次动作卡顿的主要来源。
        val (snapshot, page) = withContext(Dispatchers.Default) {
            parser.parseWithSnapshot(res.body, res.finalUrl)
        }
        applyParsedBattleState(
            snapshot = snapshot,
            page = page,
            finalUrl = res.finalUrl,
            actionSnapshot = actionSnapshot,
            autoAdvanceAttempt = autoAdvanceAttempt,
            isActionJsonFastPath = false,
        )
    }

    private suspend fun applyParsedBattleState(
        snapshot: BattleSnapshot,
        page: BattlePage,
        finalUrl: String,
        actionSnapshot: BattleSnapshot?,
        autoAdvanceAttempt: Int,
        isActionJsonFastPath: Boolean,
    ) {
        // 首次识别出战斗页或小马验证页时锁定本场战斗的世界（遭遇战=主世界，塔/竞技场跟随当前世界）。
        if (page.isInBattle || page.riddle != null) battleWorldSession.enter(page.isIsekaiWorld)
        when {
            isActionJsonFastPath && actionSnapshot != null -> ledger.mergeAction(actionSnapshot)
            actionSnapshot != null -> ledger.mergeAction(actionSnapshot, snapshot)
            else -> ledger.merge(snapshot)
        }
        // 从战斗日志或 URL 自动识别当前战局类型（遭遇战 / 竞技场 / 浴血擂台 / 压榨界 / 塔楼 / 道具界）
        if (detectedBattleType == BattleType.UNKNOWN) {
            val fromLog = BattleType.detectFromLogs(ledger.turns.asSequence().flatMap { it.lines.asSequence() }.map { it.text }.asIterable())
                ?: BattleType.detectFromLogs(page.log.map { it.raw })
                ?: BattleType.fromUrl(finalUrl)
                ?: battleStateManager.currentBattleType().takeIf { it != BattleType.UNKNOWN }
            if (fromLog != null) {
                detectedBattleType = fromLog
                battleStateManager.setBattleType(fromLog)
            }
        }
        val isRiddlePage = snapshot.isRiddle || page.riddle != null
        val active = page.isInBattle || isRiddlePage || snapshot.nextRound
        if (active || snapshot.isFinal) {
            battleSeen = true
            if (startedAtMillis == null) startedAtMillis = android.os.SystemClock.elapsedRealtime()
            lastBattleUrl = finalUrl
            battleStateManager.markInBattle()
        }
        if (snapshot.isFinal || !active && battleSeen) {
            showSettlement(snapshot.outcome ?: actionSnapshot?.outcome)
        } else if (!active) {
            battleWorldSession.clear()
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
                page.riddle ?: BattleRiddleData(formAction = finalUrl)
            } else null
            val riddleBytes = if (riddleData != null && riddleData.imageUrl.isNotBlank()) {
                httpClient.getBytesInWorld(
                    url = riddleData.imageUrl,
                    isekai = currentBattleWorld(),
                    referer = finalUrl,
                )
            } else null

            val prevPage = _uiState.value.page
            val mergedEnemies = if (prevPage != null && page.enemies.any { it.maxHp == null }) {
                val prevByTarget = prevPage.enemies.associateBy { it.targetIndex }
                page.enemies.map { enemy ->
                    if (enemy.maxHp != null) enemy
                    else {
                        val prev = prevByTarget[enemy.targetIndex]?.takeIf {
                            it.name.equals(enemy.name, ignoreCase = true)
                        }
                        if (prev != null) enemy.copy(monsterId = prev.monsterId, maxHp = prev.maxHp) else enemy
                    }
                }
            } else page.enemies
            val mergedRefMaxHp = page.monsterRefMaxHp
                ?: prevPage?.monsterRefMaxHp?.takeIf { mergedEnemies.any { e -> e.maxHp != null } }

            val ledgerCooldowns = BattleCooldowns.fromTurns(ledger.turns)
            val enrichedPage = page.copy(
                // 用「战斗开始时的数值 = 满值」换算精确百分比（血条像素只有整数级精度）
                vitals = enrichVitals(page.vitals),
                enemies = mergedEnemies,
                monsterRefMaxHp = mergedRefMaxHp,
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
                // 先合并历史槽位（冷却中被 HV 隐藏的物品仍保留在对应槽位），再统一计算 MB 41 行动倒计时
                items = mergeItemsWithLastKnown(page.items).map { item ->
                    if (item.isBattleGem) {
                        item.copy(cooldownTurns = null)
                    } else {
                        val slotKey = item.ikey.lowercase(java.util.Locale.ROOT)
                        val nameKey = item.name.trim().lowercase(java.util.Locale.ROOT)
                        if (item.isAvailable) {
                            itemLastUsedBySlot.remove(slotKey)
                            item.copy(cooldownTurns = null)
                        } else {
                            // 对齐 Monsterbation：物品冷却 = 41 - timelog.action + used
                            val lastUsed = itemLastUsedBySlot[slotKey] ?: itemLastUsedAction[nameKey]
                            val cd = lastUsed?.let { (ITEM_COOLDOWN_ACTIONS - (totalActionCounter - it)).takeIf { rem -> rem > 0 } }
                            item.copy(cooldownTurns = cd)
                        }
                    }
                },
            )
            val newlySparked = enrichedPage.sparkTriggered && !wasSparkTriggered
            wasSparkTriggered = enrichedPage.sparkTriggered
            equippedBattleItemsCache.updateFromBattleItems(enrichedPage.items)
            equippedBattleItemsCache.updateSkillsFromBattle(enrichedPage.quickSkills, enrichedPage.spells)
            // 仅在真正执行战斗动作返回结果（actionSnapshot != null）的瞬间解析一次跳字；
            // 优先从动作 JSON 响应解析，若 JSON 未带日志则回退到紧随其后拉取的 HTML 最新一回合日志，
            // 并用回合签名去重，确保后台刷新或非出伤动作（喝药/加 Buff）绝不重复播放。
            val hitPopups = if (actionSnapshot != null) {
                val isIsekaiBattle = finalUrl.contains("/isekai/", ignoreCase = true)
                val includeSpike = appPrefs.value.battleShowSpikeHitEffects
                val actionLines = actionSnapshot.turns.lastOrNull()?.lines.orEmpty().map { it.text }
                val htmlLines = snapshot.turns.lastOrNull()?.lines.orEmpty().map { it.text }
                val fromAction = BattleHitEffectParser.parseTurnHits(
                    actionLines,
                    isIsekai = isIsekaiBattle,
                    includeSpikeShield = includeSpike,
                )
                val candidateLines = if (fromAction.isNotEmpty()) actionLines else htmlLines
                val signature = "${ledger.turns.size}|${candidateLines.joinToString("\n")}"
                if (candidateLines.isNotEmpty() && signature != lastHitTurnSignature) {
                    lastHitTurnSignature = signature
                    if (fromAction.isNotEmpty()) {
                        fromAction
                    } else {
                        BattleHitEffectParser.parseTurnHits(
                            htmlLines,
                            isIsekai = isIsekaiBattle,
                            includeSpikeShield = includeSpike,
                        )
                    }
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val nextHitPopups = if (hitPopups.isNotEmpty()) {
                hitPopupClearJob?.cancel()
                hitPopupClearJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(1100L)
                    _uiState.value = _uiState.value.copy(latestHitPopups = emptyList())
                }
                hitPopups
            } else {
                _uiState.value.latestHitPopups
            }
            val spiritInsufficient = actionSnapshot != null && (
                actionSnapshot.turns.lastOrNull()?.lines.orEmpty().any {
                    it.text.contains("Insufficient overcharge or spirit", ignoreCase = true)
                } || snapshot.turns.lastOrNull()?.lines.orEmpty().any {
                    it.text.contains("Insufficient overcharge or spirit", ignoreCase = true)
                }
            )
            val detectedLevelUp = run {
                val candidateTexts = buildList {
                    actionSnapshot?.turns?.forEach { turn -> turn.lines.forEach { add(it.text) } }
                    snapshot.turns.lastOrNull()?.lines?.forEach { add(it.text) }
                    page.log.take(16).forEach { add(it.raw) }
                }
                candidateTexts.firstNotNullOfOrNull { line ->
                    LEVEL_UP_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                }?.takeIf { lv -> lv > lastCelebratedLevel }?.also { lv ->
                    lastCelebratedLevel = lv
                }?.let { lv -> BattleLevelUpEvent(level = lv) }
            }
            val triggeredFriendshipCannon = actionSnapshot != null && (
                actionSnapshot.turns.lastOrNull()?.lines.orEmpty().any {
                    it.text.contains("Orbital Friendship Cannon", ignoreCase = true)
                } || snapshot.turns.lastOrNull()?.lines.orEmpty().any {
                    it.text.contains("Orbital Friendship Cannon", ignoreCase = true)
                }
            )
            val disableSparkAlert = appPrefs.value.battleDisableSparkAlert
            val shouldTriggerSparkAlert = newlySparked && !disableSparkAlert
            val newlyRiddle = isRiddlePage && !wasRiddleActive
            wasRiddleActive = isRiddlePage
            val shouldTriggerRiddleAlert = newlyRiddle && appPrefs.value.battleRiddleAlert
            _uiState.value = _uiState.value.copy(
                page = if (enrichedPage.isInBattle) enrichedPage else (_uiState.value.page ?: enrichedPage),
                isLoading = false,
                log = visibleLog(),
                actionsPerSecond = currentRate(),
                round = ledger.round,
                canAdvanceRound = snapshot.nextRound,
                isRiddle = isRiddlePage,
                riddle = riddleData,
                riddleImageBytes = riddleBytes,
                showSparkAlert = if (shouldTriggerSparkAlert) true else _uiState.value.showSparkAlert,
                // 爆火花（陨落斗篷）默认强制中断长按连击与自动化（仅在用户主动开启危险开关「关闭火花弹窗」时跳过）
                pauseHoldSignal = if (shouldTriggerSparkAlert) System.currentTimeMillis() else _uiState.value.pauseHoldSignal,
                latestHitPopups = nextHitPopups,
                levelUpEvent = detectedLevelUp ?: _uiState.value.levelUpEvent,
                friendshipCannonEvent = if (triggeredFriendshipCannon) FriendshipCannonEvent() else _uiState.value.friendshipCannonEvent,
                ruleToast = if (spiritInsufficient) "斗气或灵力不足，无法开启灵动架势" else _uiState.value.ruleToast,
            )
            // 爆火花是必须立刻处理的危险事件：未关闭火花弹窗时给一段明显的长振动提醒
            if (shouldTriggerSparkAlert) alertFeedbackPlayer.vibrateLong()
            // 小马答题警告：弹出三连强振动 + 告警提示音（可在战斗设置中关闭）
            if (shouldTriggerRiddleAlert) alertFeedbackPlayer.alertRiddle()
        }
    }

    private fun showSettlement(outcome: BattleOutcome?) {
        val elapsed = startedAtMillis?.let { (android.os.SystemClock.elapsedRealtime() - it).coerceAtLeast(0) }
        val rawStats = BattleSettlementStats.compute(ledger.turns, outcome ?: BattleOutcome.Unknown, ledger.round, elapsed)
        val mergedItems = linkedMapOf<String, Int>()
        rawStats.items.forEach { (name, count) -> mergedItems[name] = count }
        trackedItemsUsed.forEach { (name, trackedCount) ->
            val existingKey = mergedItems.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: name
            mergedItems[existingKey] = maxOf(mergedItems[existingKey] ?: 0, trackedCount)
        }
        val baseStats = if (mergedItems == rawStats.items) rawStats else rawStats.copy(items = mergedItems.toMap())
        val avgSpeed = if (elapsed != null && elapsed >= 500L && baseStats.turns > 0) baseStats.turns * 1000.0 / elapsed else 0.0
        val resolvedPeak = maxOf(peakActionsPerSecond, avgSpeed).takeIf { it > 0.0 }
        val stats = baseStats.copy(peakSpeed = resolvedPeak)
        val isDebugBattle = _uiState.value.page?.battleToken == "debug_token"
        if (!settlementRecorded && !isDebugBattle && stats.lines.isNotEmpty()) {
            settlementRecorded = true
            val isIsekai = battleWorldSession.isekai ?: _uiState.value.page?.isIsekaiWorld ?: appPrefs.value.isekaiMode
            val resolvedType = resolveCurrentBattleType()
            viewModelScope.launch {
                battleHistoryRepository.recordSettlement(
                    isIsekai = isIsekai,
                    battleType = resolvedType,
                    settlement = stats,
                )
                if (resolvedType == BattleType.RANDOM_ENCOUNTER) {
                    appPreferencesRepository.incrementEncounterDailyCount()
                }
            }
        }
        _uiState.value = _uiState.value.copy(
            isLoading = false, settlement = stats, canAdvanceRound = false, log = visibleLog(),
        )
        // 战斗已结束：释放世界锁定（幂等），避免残留到下一场（例如回异世界继续爬塔）。
        battleWorldSession.clear()
        lastKnownItems = emptyMap()
        vitalsBaseline = null
        // 遭遇战结算完成，立即拉取下一场遭遇战 key（若冷却已好可直接连打两场）
        newsMonitorManager.onBattleFinished()
    }

    fun confirmSettlement() {
        val state = _uiState.value
        if (state.settlement == null || state.isFinished) return
        battleStateManager.markEnded()
        // 本场结束，释放世界锁定：下一场（例如回异世界爬塔）重新按当前世界判断。
        battleWorldSession.clear()
        lastKnownItems = emptyMap()
        vitalsBaseline = null
        newsMonitorManager.onBattleFinished()
        _uiState.value = state.copy(isFinished = true)
    }

    // ── 战斗动作 ─────────────────────────────────────────────────────────────

    /** 普通攻击指定敌人。 */
    fun attack(target: BattleEnemy) {
        cancelActiveLoopForUserAction()
        submitAction(mode = "attack", target = target.targetIndex, skillInt = 0)
    }

    /** 释放技能（友好技能 target 忽略，敌对技能需指定 target；自动区分 magic / skill 模式）。 */
    fun castSkill(skill: QuickSkill, target: BattleEnemy?) {
        cancelActiveLoopForUserAction()
        // 逃跑是特殊动作：HV 端固定 mode=magic、skill=1001、target=0。
        // 之前按普通技能走「先选怪再施放」的分支，提交了怪物 target，
        // 导致逃跑请求被服务端拒绝（表现就是「放不出来」）。
        if (isFleeSkill(skill)) {
            if (_uiState.value.pendingFleeSkill != null) return
            _uiState.value = _uiState.value.copy(pendingFleeSkill = skill)
            return
        }
        // 释放目标以全局 SkillTargetRegistry 为准；skill.isFriendly 只作为未收录技能的回退。
        val selfCast = SkillTargetRegistry.isSelfCast(
            skillId = skill.skillId,
            name = skill.name,
            fallback = skill.isFriendly,
        )
        if (!selfCast && target == null && SkillTargetRegistry.requiresEnemyTarget(skill.skillId, skill.name)) {
            return
        }
        val targetIdx = if (selfCast) 0 else target?.targetIndex ?: 0
        submitAction(mode = skill.actionMode.ifBlank { "magic" }, target = targetIdx, skillInt = skill.skillId)
    }

    /** 玩家在确认弹窗里点了「确认逃跑」。 */
    fun confirmFlee() {
        cancelActiveLoopForUserAction()
        val pending = _uiState.value.pendingFleeSkill ?: return
        _uiState.value = _uiState.value.copy(pendingFleeSkill = null)
        if (!pending.isAvailable) return
        submitAction(mode = "magic", target = 0, skillInt = FLEE_SKILL_ID)
    }

    fun dismissFleeConfirm() {
        _uiState.value = _uiState.value.copy(pendingFleeSkill = null)
    }

    /** 使用战斗物品（对自己使用，无需目标；HV 协议 mode 必须为复数 "items"）。 */
    fun useItem(item: BattleItem) {
        cancelActiveLoopForUserAction()
        if (!item.isAvailable || item.skillId <= 0) return
        submitAction(mode = "items", target = 0, skillStr = item.skillId.toString())
    }

    /** spirit / defend / focus 等无需目标的动作。 */
    fun doAction(action: String) {
        cancelActiveLoopForUserAction()
        if (action == "spirit") {
            val vitals = _uiState.value.page?.vitals
            if (vitals != null && !vitals.spiritStanceActive) {
                val spNum = vitalToLong(vitals.sp)
                val noSp = (spNum != null && spNum <= 0L) || (spNum == null && vitals.spPercent <= 0)
                if (vitals.overchargePercent < 50) {
                    _uiState.value = _uiState.value.copy(ruleToast = "斗气不足 50%，无法开启灵动架势")
                    return
                }
                if (noSp) {
                    _uiState.value = _uiState.value.copy(ruleToast = "灵力不足（需至少 1 点 SP），无法开启灵动架势")
                    return
                }
            }
        }
        submitAction(mode = action, target = 0, skillInt = 0)
    }

    private fun submitAction(mode: String, target: Int, skillInt: Int? = null, skillStr: String? = null) {
        actionJob = viewModelScope.launch {
            submitActionAndWait(mode = mode, target = target, skillInt = skillInt, skillStr = skillStr)
        }
    }

    private suspend fun submitActionAndWait(
        mode: String,
        target: Int,
        skillInt: Int? = null,
        skillStr: String? = null,
    ): Boolean {
        val state = _uiState.value
        val page = state.page ?: return false
        if (isDebugTestMode) {
            simulateDebugAction(mode, target, skillInt)
            return true
        }
        if (page.battleToken.isBlank() || state.isSubmitting || state.isLoading || state.canAdvanceRound ||
            state.settlement != null || state.isRiddle || state.isFinished || state.showSparkAlert) return false
        _uiState.value = _uiState.value.copy(isSubmitting = true)
        return try {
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
                    ?: skillInt?.let { com.hv.pocket.feature.battle.data.SKILL_NAMES[it] }
            } else null
            val submittedItem = if (mode == "items") {
                page.items.firstOrNull { it.skillId.toString() == skillStr }
            } else null
            val submittedItemName = submittedItem?.name
            recordAction()
            val reqStart = android.os.SystemClock.elapsedRealtime()
            val res = kotlinx.coroutines.withTimeout(12_000L) {
                httpClient.postJsonInWorld(JSON_URL, body.toString(), currentBattleWorld())
            }
            val elapsedMs = (android.os.SystemClock.elapsedRealtime() - reqStart).coerceAtLeast(1L)
            _uiState.value = _uiState.value.copy(lastLatencyMs = elapsedMs)
            Timber.d("Battle action $mode target=$target -> HTTP ${res.statusCode} (${elapsedMs}ms)")
            if (res.isSuccess) {
                totalActionCounter++
                if (mode == "items" && !submittedItemName.isNullOrBlank() &&
                    !res.body.contains("\"error\"", ignoreCase = true)
                ) {
                    val cleanName = submittedItemName.trim()
                    itemLastUsedAction[cleanName.lowercase(java.util.Locale.ROOT)] = totalActionCounter
                    submittedItem?.ikey?.takeIf { it.isNotBlank() }?.let { slotKey ->
                        itemLastUsedBySlot[slotKey.lowercase(java.util.Locale.ROOT)] = totalActionCounter
                    }
                    trackedItemsUsed[cleanName] = (trackedItemsUsed[cleanName] ?: 0) + 1
                }
                if (mode == "attack" || mode == "defend" || mode == "focus" || mode == "magic" || mode == "skill") {
                    actionTurnCounter++
                    if ((mode == "magic" || mode == "skill") && !submittedSkillName.isNullOrBlank()) {
                        skillLastUsedTurn[submittedSkillName.trim().lowercase(java.util.Locale.ROOT)] = actionTurnCounter
                    }
                }
                // 1-RTT 极速路径：直接解析 POST /json 返回的增量 DOM 片段，省去多余的整页 GET /；
                // 仅在切轮次 / 结算 / 小马答题 / 报错或片段缺失时自动回退 doFetchBattle()。
                val fastParsed = withContext(Dispatchers.Default) {
                    parser.parseActionJsonResponse(res.body, page, lastBattleUrl)
                }
                if (fastParsed != null) {
                    val (actionSnap, updatedPage) = fastParsed
                    applyParsedBattleState(
                        snapshot = actionSnap,
                        page = updatedPage,
                        finalUrl = lastBattleUrl,
                        actionSnapshot = actionSnap,
                        autoAdvanceAttempt = 0,
                        isActionJsonFastPath = true,
                    )
                } else {
                    doFetchBattle(BattleSnapshot.fromActionResponse(res.body))
                }
                true
            } else {
                _uiState.value = _uiState.value.copy(message = BattleMessage.requestFailure(res.statusCode))
                false
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Timber.w(e, "Battle action timed out")
            httpClient.evictIdleConnections()
            _uiState.value = _uiState.value.copy(message = BattleMessage.LoadFailure)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Battle action failed")
            _uiState.value = _uiState.value.copy(message = BattleMessage.LoadFailure)
            false
        } finally {
            _uiState.value = _uiState.value.copy(isSubmitting = false)
        }
    }

    private fun simulateDebugAction(mode: String, target: Int, skillInt: Int?) {
        val cur = _uiState.value
        val page = cur.page ?: return
        recordAction()
        val enemyName = page.enemies.firstOrNull { it.targetIndex == target }?.name ?: "Enemy"
        var nextVitals = page.vitals
        var nextEnemies = page.enemies
        val isFriendshipCannon = (mode == "magic" || mode == "skill") && skillInt == ORBITAL_FRIENDSHIP_CANNON_ID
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
            "magic", "skill" -> {
                val skillName = com.hv.pocket.feature.battle.data.SKILL_NAMES[skillInt]
                    ?: page.quickSkills.firstOrNull { it.skillId == skillInt }?.name ?: "Spell"
                if (isFriendshipCannon) {
                    nextEnemies = page.enemies.map { e ->
                        e.copy(hpPercent = (e.hpPercent - 35).coerceAtLeast(5))
                    }
                    "Your Orbital Friendship Cannon 3x-crits $enemyName for 99,999 holy damage."
                } else if (target == 0) {
                    nextVitals = page.vitals.copy(hpPercent = (page.vitals.hpPercent + 10).coerceAtMost(100))
                    "You cast $skillName."
                } else {
                    nextEnemies = page.enemies.map { e ->
                        if (e.targetIndex == target) e.copy(hpPercent = (e.hpPercent - 18).coerceAtLeast(5)) else e
                    }
                    "Your $skillName hits $enemyName for 6,950 wind damage."
                }
            }
            "items" -> "You use Health Elixir."
            "defend" -> "You are Defending."
            "focus" -> {
                val orbs = (page.vitals.overchargeOrbs + 1f).coerceAtMost(10f)
                nextVitals = page.vitals.copy(overchargeOrbs = orbs, overchargePercent = (orbs * 25f).toInt())
                "You are Focusing."
            }
            else -> "Action: $mode"
        }
        val isMonsterHit = mode == "attack" || ((mode == "magic" || mode == "skill") && target > 0 && !isFriendshipCannon)
        val debugLevelUpEvent = if (isMonsterHit) {
            debugTestLevel += 1
            val nextExp = ((nextVitals.expPercent ?: 0.68f) + 0.37f) % 1f
            nextVitals = nextVitals.copy(expPercent = nextExp)
            BattleLevelUpEvent(level = debugTestLevel)
        } else null
        val debugCannonEvent = if (isFriendshipCannon) FriendshipCannonEvent() else null
        val appendedLogs = buildList {
            if (isFriendshipCannon) {
                add(BattleLogEntry("You cast Orbital Friendship Cannon."))
            }
            add(BattleLogEntry(appendedLog))
            if (debugLevelUpEvent != null) {
                add(BattleLogEntry("You have reached Level ${debugLevelUpEvent.level}!"))
            }
        }
        val nextLogs = (cur.log + appendedLogs).takeLast(MAX_LOG_ENTRIES)
        // 沙盒模式下每次非物品行动让冷却中的技能倒数 1 回合
        val updatedSkills = if (mode != "items") {
            page.quickSkills.map { qs ->
                val cd = qs.cooldownTurns
                if (cd != null && cd > 1) {
                    qs.copy(cooldownTurns = cd - 1)
                } else if (cd == 1) {
                    qs.copy(cooldownTurns = null, isAvailable = true)
                } else qs
            }
        } else page.quickSkills
        val debugHits = BattleHitEffectParser.parseTurnHits(listOf(appendedLog), isIsekai = false)
        val nextHitPopups = if (debugHits.isNotEmpty()) {
            hitPopupClearJob?.cancel()
            hitPopupClearJob = viewModelScope.launch {
                kotlinx.coroutines.delay(1100L)
                _uiState.value = _uiState.value.copy(latestHitPopups = emptyList())
            }
            debugHits
        } else {
            cur.latestHitPopups
        }
        _uiState.value = cur.copy(
            page = page.copy(vitals = nextVitals, enemies = nextEnemies, quickSkills = updatedSkills, log = nextLogs),
            log = nextLogs,
            latestHitPopups = nextHitPopups,
            levelUpEvent = debugLevelUpEvent ?: cur.levelUpEvent,
            friendshipCannonEvent = debugCannonEvent ?: cur.friendshipCannonEvent,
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
        const val ORBITAL_FRIENDSHIP_CANNON_ID = 1111
        private val LEVEL_UP_REGEX = Regex("""You have reached Level\s+(\d+)!""", RegexOption.IGNORE_CASE)

        /** 一条规则里多个动作之间的提交间隔（避免把服务器请求打满）。 */
        const val RULE_ACTION_GAP_MS = 150L

        /** 逃跑技能 ID（HV 快捷栏 qb: lock_action(this,1,'magic',1001)）。 */
        const val FLEE_SKILL_ID = 1001

        fun isFleeSkill(skill: QuickSkill): Boolean =
            skill.skillId == FLEE_SKILL_ID || skill.name.trim().equals("Flee", ignoreCase = true)
    }
}
