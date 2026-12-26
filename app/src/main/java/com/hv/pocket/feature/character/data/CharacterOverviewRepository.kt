package com.hv.pocket.feature.character.data

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.battle.domain.BattleStateManager
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class CharacterOverviewUiState(
    val page: CharacterOverviewPage? = null,
    val currencies: CurrencyBalances = CurrencyBalances(),
    val pendingDeltas: Map<String, Int> = emptyMap(),
    val isLoadingCharacter: Boolean = false,
    val isLoadingCurrencies: Boolean = false,
    val isSubmittingAction: Boolean = false,
    @StringRes val errorMessageRes: Int? = null,
    @StringRes val statusMessageRes: Int? = null,
)

/**
 * 进程级角色数据与余额缓存仓库。
 *
 * 为避免切换标签页触发高频请求导致限速，仅在以下时机主动请求网络：
 *  1. APP 冷启动首次进入主页；
 *  2. 战斗状态由 true -> false（战斗结束返回主页）；
 *  3. 用户手动点击刷新按钮，或提交加点/切换人格操作。
 */
@Singleton
class CharacterOverviewRepository @Inject constructor(
    private val httpClient: HvHttpClient,
    private val characterParser: CharacterParser,
    private val currencyParser: CurrencyParser,
    private val battleStateManager: BattleStateManager,
    private val preferencesRepository: AppPreferencesRepository,
    private val homeCacheStore: HomeCacheStore,
    private val mailMonitorManager: MailMonitorManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(CharacterOverviewUiState())
    val state: StateFlow<CharacterOverviewUiState> = _state.asStateFlow()

    @Volatile
    private var needsRefresh: Boolean = true

    @Volatile
    private var wasInBattle: Boolean = battleStateManager.inBattle.value

    @Volatile
    private var activeCharacterFetchWorld: Boolean? = null

    @Volatile
    private var characterFetchGeneration: Long = 0L

    private val ensuringInitialLoad = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun CharacterOverviewPage.matchesWorld(isIsekai: Boolean): Boolean {
        val w = worldName.trim()
        if (w.isBlank()) return true
        return if (isIsekai) {
            w.contains("Isekai", ignoreCase = true)
        } else {
            !w.contains("Isekai", ignoreCase = true)
        }
    }

    init {
        scope.launch {
            hydrateFromCacheIfEmpty()
        }
        scope.launch {
            battleStateManager.inBattle.collect { inBattle ->
                if (wasInBattle && !inBattle) {
                    needsRefresh = true
                }
                wasInBattle = inBattle
            }
        }
        // 统一监听世界切换（无论是主页地球图标、桌面快捷方式还是备份恢复），
        // 只要主世界 <-> 异世界发生变化，立即清掉旧世界残影并强制拉取目标世界最新数据。
        scope.launch {
            preferencesRepository.prefs
                .map { it.isekaiMode }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    needsRefresh = false
                    hydrateFromCacheIfEmpty(forceApply = true)
                    refreshAll(force = true)
                }
        }
    }

    suspend fun hydrateFromCacheIfEmpty(forceApply: Boolean = false) {
        val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        val currentPage = _state.value.page
        if (!forceApply && currentPage != null && currentPage.matchesWorld(isIsekai)) return
        val cached = homeCacheStore.loadOverview(isIsekai)
        val validCachedPage = cached?.page?.takeIf { it.matchesWorld(isIsekai) }
        val validCachedCurrencies = if (validCachedPage != null && cached.currencies.updatedAtMillis > 0L) {
            cached.currencies
        } else {
            null
        }
        _state.update { cur ->
            if (forceApply || (cur.page != null && !cur.page.matchesWorld(isIsekai))) {
                // 切世界时严格隔离：绝不把另一个世界的人物属性残留到当前世界
                cur.copy(
                    page = validCachedPage,
                    currencies = validCachedCurrencies ?: CurrencyBalances(),
                    pendingDeltas = emptyMap(),
                    errorMessageRes = null,
                    statusMessageRes = null,
                )
            } else if (cur.page != null || validCachedPage == null) {
                cur
            } else {
                cur.copy(
                    page = validCachedPage,
                    currencies = validCachedCurrencies ?: cur.currencies,
                )
            }
        }
    }

    suspend fun ensureLoadedIfNeeded() {
        if (!ensuringInitialLoad.compareAndSet(false, true)) return
        try {
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            val staleWorld = _state.value.page?.let { !it.matchesWorld(isIsekai) } == true
            hydrateFromCacheIfEmpty(forceApply = staleWorld)
            val current = _state.value
            if (!staleWorld && (!needsRefresh || current.isLoadingCharacter || current.isLoadingCurrencies)) return
            needsRefresh = false
            refreshAll(force = staleWorld)
        } finally {
            ensuringInitialLoad.set(false)
        }
    }

    suspend fun refreshAll(force: Boolean = false) {
        needsRefresh = false
        coroutineScope {
            val charJob = async { fetchCharacterOverviewInternal(force = force) }
            val currJob = async { fetchCurrenciesInternal() }
            charJob.await()
            currJob.await()
        }
    }

    suspend fun refreshCharacter() {
        needsRefresh = false
        fetchCharacterOverviewInternal(force = true)
    }

    suspend fun refreshCurrencies() {
        fetchCurrenciesInternal()
    }

    /**
     * 供子页面（如 Hath 能力、货币交易、市场等）同步回写最新解析到的货币余额，
     * 保持全应用货币展示统一继承主页余额，减少重复请求。
     */
    suspend fun updateCachedCurrencies(
        credits: String? = null,
        hath: String? = null,
        gp: String? = null,
        gpUnit: GpUnit? = null,
    ) {
        val cleanCredits = credits?.trim()?.takeIf { it.isNotBlank() && it != "-" }
        val cleanHath = hath?.trim()?.takeIf { it.isNotBlank() && it != "-" }
        val cleanGp = gp?.trim()?.takeIf { it.isNotBlank() && it != "-" }
        if (cleanCredits == null && cleanHath == null && cleanGp == null) return

        _state.update { cur ->
            val updated = cur.currencies.copy(
                credits = cleanCredits ?: cur.currencies.credits,
                hath = cleanHath ?: cur.currencies.hath,
                gp = cleanGp ?: cur.currencies.gp,
                gpUnit = gpUnit ?: cur.currencies.gpUnit,
                updatedAtMillis = System.currentTimeMillis(),
            )
            cur.copy(currencies = updated)
        }
        val isIsekai = preferencesRepository.prefs.first().isekaiMode
        val latest = _state.value
        val validPage = latest.page?.takeIf { it.matchesWorld(isIsekai) }
        homeCacheStore.saveOverview(isIsekai, validPage, latest.currencies)
    }

    private suspend fun fetchCharacterOverviewInternal(force: Boolean = false) {
        val requestWorld = preferencesRepository.prefs.first().isekaiMode
        if (!force && _state.value.isLoadingCharacter && activeCharacterFetchWorld == requestWorld) return
        val gen = ++characterFetchGeneration
        activeCharacterFetchWorld = requestWorld
        _state.update { it.copy(isLoadingCharacter = true, errorMessageRes = null) }
        try {
            val res = httpClient.getInWorld(CHARACTER_URL, requestWorld)
            if (gen != characterFetchGeneration || preferencesRepository.prefs.first().isekaiMode != requestWorld) return
            if (!res.isSuccess) {
                _state.update {
                    it.copy(isLoadingCharacter = false, errorMessageRes = R.string.character_load_failed)
                }
                return
            }
            val (parsed, partialNetworth) = withContext(Dispatchers.Default) {
                val p = characterParser.parse(res.body, res.finalUrl)
                val nw = if (p.isLoggedIn && !p.isInBattle) currencyParser.parseExchangePage(res.body) else null
                p to nw
            }
            if (gen != characterFetchGeneration || preferencesRepository.prefs.first().isekaiMode != requestWorld) return
            if (parsed.isInBattle) {
                needsRefresh = true
                battleStateManager.markInBattle()
                _state.update { it.copy(isLoadingCharacter = false) }
                return
            }
            if (!parsed.isLoggedIn) {
                needsRefresh = true
                _state.update {
                    it.copy(
                        page = parsed,
                        isLoadingCharacter = false,
                        errorMessageRes = R.string.character_login_required,
                    )
                }
                return
            }
            mailMonitorManager.onHomeRefreshed(
                hasNavbarUnread = parsed.hasUnreadMail,
                forceCheckInbox = force,
            )
            _state.update { cur ->
                cur.copy(
                    page = parsed,
                    currencies = if (!partialNetworth?.credits.isNullOrBlank()) {
                        cur.currencies.copy(credits = partialNetworth!!.credits!!)
                    } else {
                        cur.currencies
                    },
                    isLoadingCharacter = false,
                    errorMessageRes = null,
                )
            }
            val latest = _state.value
            handleIsekaiSeasonRollover(parsed)
            if (parsed.matchesWorld(requestWorld)) {
                homeCacheStore.saveOverview(requestWorld, latest.page, latest.currencies)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load character overview")
            if (gen == characterFetchGeneration) {
                _state.update {
                    it.copy(isLoadingCharacter = false, errorMessageRes = R.string.character_load_failed)
                }
            }
        } finally {
            // 仅当本批次仍是最新请求时复位，避免旧世界请求提前结束时把新世界加载态清掉
            if (gen == characterFetchGeneration) {
                activeCharacterFetchWorld = null
                _state.update { if (it.isLoadingCharacter) it.copy(isLoadingCharacter = false) else it }
            }
        }
    }

    /**
     * 异世界是赛季服，每赛季整体重置。
     *
     * 页面会给出赛季文本（例如 "2026 Season 2"）。一旦发现与本地记录不同，
     * 说明已经进入新赛季：旧赛季的主页快照、彩票缓存与装备快照全部作废，
     * 否则新赛季账号会继续显示上赛季的等级/货币，战斗规则也会拿上赛季的武器做条件判断。
     */
    private suspend fun handleIsekaiSeasonRollover(parsed: CharacterOverviewPage) {
        val prefs = runCatching { preferencesRepository.prefs.first() }.getOrNull() ?: return
        if (!prefs.isekaiMode) return
        val current = parsed.worldSeasonText.trim()
        if (current.isEmpty()) return
        val stored = prefs.lastIsekaiSeasonText.trim()
        val rolledOver = stored.isNotEmpty() && !stored.equals(current, ignoreCase = true)
        if (rolledOver) {
            Timber.i("Isekai season changed (%s -> %s); clearing stale caches", stored, current)
            homeCacheStore.clear(isIsekai = true)
            preferencesRepository.saveLastMainHand("", "EMPTY", isekai = true)
            preferencesRepository.saveLastOffHand("", "EMPTY", isekai = true)
        }
        if (stored != current) preferencesRepository.setLastIsekaiSeasonText(current)
    }

    private suspend fun fetchCurrenciesInternal() = withContext(Dispatchers.Default) {
        val requestWorld = preferencesRepository.prefs.first().isekaiMode
        if (requestWorld) {
            val result = httpClient.getInWorld("https://hentaiverse.org/?s=Bazaar&ss=is", isekai = true)
            if (result.isSuccess && preferencesRepository.prefs.first().isekaiMode == requestWorld) {
                val credits = currencyParser.parseExchangePage(result.body).credits
                val updatedCurrencies = CurrencyBalances(credits = credits ?: "-", updatedAtMillis = System.currentTimeMillis())
                _state.update { it.copy(currencies = updatedCurrencies) }
                val latestPage = _state.value.page?.takeIf { it.matchesWorld(true) }
                homeCacheStore.saveOverview(true, latestPage, updatedCurrencies)
            }
            return@withContext
        }
        if (_state.value.isLoadingCurrencies) return@withContext
        _state.update { it.copy(isLoadingCurrencies = true) }
        try {
            var credits: String? = null
            var hath: String? = null
            var gpRaw: Long? = null

            coroutineScope {
                val hathDeferred = async { httpClient.get(EXCHANGE_HATH_URL) }
                val gpDeferred = async { httpClient.get(EXCHANGE_GP_URL) }

                val hathRes = hathDeferred.await()
                if (hathRes.isSuccess) {
                    val p = currencyParser.parseExchangePage(hathRes.body)
                    credits = p.credits ?: credits
                    hath = p.hath ?: hath
                }
                val gpRes = gpDeferred.await()
                if (gpRes.isSuccess) {
                    val p = currencyParser.parseExchangePage(gpRes.body)
                    credits = credits ?: p.credits
                    gpRaw = p.gpRaw ?: gpRaw
                }
            }

            if (!battleStateManager.inBattle.value && (credits == null || gpRaw == null)) {
                val lotteryRes = httpClient.get(LOTTERY_URL)
                if (lotteryRes.isSuccess) {
                    val p = currencyParser.parseExchangePage(lotteryRes.body)
                    credits = credits ?: p.credits
                    gpRaw = gpRaw ?: p.gpRaw
                }
            }
            if (!battleStateManager.inBattle.value && (credits == null || hath == null)) {
                val mailRes = httpClient.get(MOOGLE_MAIL_URL)
                if (mailRes.isSuccess) {
                    val p = currencyParser.parseExchangePage(mailRes.body)
                    credits = credits ?: p.credits
                    hath = hath ?: p.hath
                }
            }

            if (preferencesRepository.prefs.first().isekaiMode != requestWorld) return@withContext
            val formattedGp = gpRaw?.let(CurrencyParser::formatGp)

            _state.update { cur ->
                cur.copy(
                    currencies = CurrencyBalances(
                        credits = credits ?: cur.currencies.credits,
                        hath = hath ?: cur.currencies.hath,
                        gp = formattedGp?.value ?: cur.currencies.gp,
                        gpUnit = formattedGp?.unit ?: cur.currencies.gpUnit,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                    isLoadingCurrencies = false,
                )
            }
            val latest = _state.value
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            homeCacheStore.saveOverview(isIsekai, latest.page, latest.currencies)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load currency balances")
            _state.update { it.copy(isLoadingCurrencies = false) }
        } finally {
            // 与角色数据一致：切世界提前 return 时也要复位，避免永久“加载中”挡住后续刷新。
            _state.update { if (it.isLoadingCurrencies) it.copy(isLoadingCurrencies = false) else it }
        }
    }

    fun computePendingExpCost(page: CharacterOverviewPage?, deltas: Map<String, Int>): Long {
        if (page == null) return 0L
        return page.attributes.sumOf { attr ->
            AttributeExpCalculator.deltaCost(attr.base, deltas[attr.key] ?: 0)
        }
    }

    fun adjustAttribute(key: String, delta: Int) {
        val current = _state.value
        val page = current.page ?: return
        val attr = page.attributes.firstOrNull { it.key == key } ?: return
        val usableExp = page.usableExp

        _state.update { cur ->
            val oldDelta = cur.pendingDeltas[key] ?: 0
            var newDelta = (oldDelta + delta).coerceAtLeast(-attr.base)
            if (delta > 0 && usableExp != null) {
                // 逐点校验经验预算，最多加到剩余经验允许的最大值
                var candidate = oldDelta
                val targetEnd = newDelta
                while (candidate < targetEnd) {
                    val trialMap = cur.pendingDeltas.toMutableMap().apply { put(key, candidate + 1) }
                    if (computePendingExpCost(page, trialMap) <= usableExp) {
                        candidate++
                    } else {
                        break
                    }
                }
                if (candidate == oldDelta) {
                    return@update cur.copy(statusMessageRes = R.string.character_insufficient_exp)
                }
                newDelta = candidate
            }
            val updatedMap = cur.pendingDeltas.toMutableMap()
            if (newDelta == 0) updatedMap.remove(key) else updatedMap[key] = newDelta
            cur.copy(pendingDeltas = updatedMap, statusMessageRes = null)
        }
    }

    fun setAttributeTarget(key: String, targetValue: Int) {
        val current = _state.value
        val page = current.page ?: return
        val attr = page.attributes.firstOrNull { it.key == key } ?: return
        val desiredDelta = (targetValue.coerceAtLeast(0)) - attr.base
        val usableExp = page.usableExp

        _state.update { cur ->
            val trialMap = cur.pendingDeltas.toMutableMap()
            if (desiredDelta == 0) trialMap.remove(key) else trialMap[key] = desiredDelta
            if (usableExp != null && computePendingExpCost(page, trialMap) > usableExp) {
                return@update cur.copy(statusMessageRes = R.string.character_insufficient_exp)
            }
            cur.copy(pendingDeltas = trialMap, statusMessageRes = null)
        }
    }

    fun resetAttributes() {
        _state.update { it.copy(pendingDeltas = emptyMap(), statusMessageRes = null) }
    }

    suspend fun applyAttributes() {
        val current = _state.value
        val page = current.page ?: return
        if (current.isSubmittingAction) return
        if (current.pendingDeltas.values.none { it != 0 }) return
        val usable = page.usableExp
        if (usable != null && computePendingExpCost(page, current.pendingDeltas) > usable) {
            _state.update { it.copy(statusMessageRes = R.string.character_insufficient_exp) }
            return
        }

        _state.update { it.copy(isSubmittingAction = true, statusMessageRes = null) }
        try {
            val params = linkedMapOf<String, String>()
            params.putAll(page.attrHiddenInputs)
            page.attributes.forEach { attr ->
                val fieldName = page.attrInputNames[attr.key] ?: attr.key
                val delta = current.pendingDeltas[attr.key] ?: 0
                val valueToSend = if (page.attrSubmitTotalValue) attr.base + delta else delta
                params[fieldName] = valueToSend.toString()
            }
            val targetUrl = page.attrFormAction.ifBlank { CHARACTER_URL }
            val res = httpClient.postForm(targetUrl, params)
            if (!res.isSuccess) {
                _state.update {
                    it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_apply_failed)
                }
                return
            }
            val updated = characterParser.parse(res.body, res.finalUrl)
            if (updated.isInBattle) {
                needsRefresh = true
                battleStateManager.markInBattle()
                _state.update { it.copy(isSubmittingAction = false, pendingDeltas = emptyMap()) }
                return
            }
            if (!updated.isLoggedIn || updated.attributes.isEmpty()) {
                _state.update {
                    it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_apply_failed)
                }
                return
            }
            val anyChanged = updated.attributes.any { next ->
                val prev = page.attributes.firstOrNull { it.key == next.key }
                prev != null && prev.base != next.base
            }
            if (!anyChanged) {
                _state.update {
                    it.copy(
                        page = updated,
                        isSubmittingAction = false,
                        statusMessageRes = R.string.character_apply_failed,
                    )
                }
                return
            }
            _state.update { cur ->
                cur.copy(
                    page = updated,
                    pendingDeltas = emptyMap(),
                    isSubmittingAction = false,
                    statusMessageRes = R.string.character_apply_success,
                )
            }
            val latest = _state.value
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            if (updated.matchesWorld(isIsekai)) {
                homeCacheStore.saveOverview(isIsekai, latest.page, latest.currencies)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to apply attribute allocation")
            _state.update {
                it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_apply_failed)
            }
        }
    }

    suspend fun switchPersona(personaId: String) {
        val current = _state.value
        val page = current.page ?: return
        if (current.isSubmittingAction) return
        val currentSelectedId = page.personas.firstOrNull { it.isSelected }?.id
        if (currentSelectedId == personaId) return

        _state.update { it.copy(isSubmittingAction = true, statusMessageRes = null) }
        try {
            val params = linkedMapOf<String, String>()
            params.putAll(page.personaHiddenInputs)
            params["persona_set"] = personaId
            val targetUrl = page.personaFormAction.ifBlank { CHARACTER_URL }
            val res = httpClient.postForm(targetUrl, params)
            if (!res.isSuccess) {
                _state.update {
                    it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_switch_failed)
                }
                return
            }
            val updated = characterParser.parse(res.body, res.finalUrl)
            if (updated.isInBattle) {
                needsRefresh = true
                battleStateManager.markInBattle()
                _state.update { it.copy(isSubmittingAction = false) }
                return
            }
            _state.update { cur ->
                cur.copy(
                    page = updated,
                    pendingDeltas = emptyMap(),
                    isSubmittingAction = false,
                    statusMessageRes = R.string.character_persona_switched,
                )
            }
            val latest = _state.value
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            if (updated.matchesWorld(isIsekai)) {
                homeCacheStore.saveOverview(isIsekai, latest.page, latest.currencies)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to switch persona")
            _state.update {
                it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_switch_failed)
            }
        }
    }

    suspend fun renamePersona(newName: String) {
        val current = _state.value
        val page = current.page ?: return
        if (current.isSubmittingAction) return
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || !trimmed.all { it.code in 0x20..0x7E }) return
        val currentSelectedId = page.personas.firstOrNull { it.isSelected }?.id ?: return

        _state.update { it.copy(isSubmittingAction = true, statusMessageRes = null) }
        try {
            val params = linkedMapOf<String, String>()
            params.putAll(page.personaHiddenInputs)
            params["persona_set"] = currentSelectedId
            params["persona_rename"] = trimmed
            params["persona_create"] = ""
            val targetUrl = page.personaFormAction.ifBlank { CHARACTER_URL }
            val res = httpClient.postForm(targetUrl, params)
            if (!res.isSuccess) {
                _state.update {
                    it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_rename_failed)
                }
                return
            }
            val updated = characterParser.parse(res.body, res.finalUrl)
            if (updated.isInBattle) {
                needsRefresh = true
                battleStateManager.markInBattle()
                _state.update { it.copy(isSubmittingAction = false) }
                return
            }
            _state.update { cur ->
                cur.copy(
                    page = updated,
                    isSubmittingAction = false,
                    statusMessageRes = R.string.character_persona_renamed,
                )
            }
            val latest = _state.value
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            homeCacheStore.saveOverview(isIsekai, latest.page, latest.currencies)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to rename persona")
            _state.update {
                it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_rename_failed)
            }
        }
    }

    suspend fun createPersona(mode: String) {
        val current = _state.value
        val page = current.page ?: return
        if (current.isSubmittingAction) return
        if (mode != "clone" && mode != "blank") return
        val currentSelectedId = page.personas.firstOrNull { it.isSelected }?.id ?: ""

        _state.update { it.copy(isSubmittingAction = true, statusMessageRes = null) }
        try {
            val params = linkedMapOf<String, String>()
            params.putAll(page.personaHiddenInputs)
            if (currentSelectedId.isNotBlank()) params["persona_set"] = currentSelectedId
            params["persona_rename"] = ""
            params["persona_create"] = mode
            val targetUrl = page.personaFormAction.ifBlank { CHARACTER_URL }
            val res = httpClient.postForm(targetUrl, params)
            if (!res.isSuccess) {
                _state.update {
                    it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_create_failed)
                }
                return
            }
            val updated = characterParser.parse(res.body, res.finalUrl)
            if (updated.isInBattle) {
                needsRefresh = true
                battleStateManager.markInBattle()
                _state.update { it.copy(isSubmittingAction = false) }
                return
            }
            _state.update { cur ->
                cur.copy(
                    page = updated,
                    pendingDeltas = emptyMap(),
                    isSubmittingAction = false,
                    statusMessageRes = R.string.character_persona_created,
                )
            }
            val latest = _state.value
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            homeCacheStore.saveOverview(isIsekai, latest.page, latest.currencies)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to create persona")
            _state.update {
                it.copy(isSubmittingAction = false, statusMessageRes = R.string.character_persona_create_failed)
            }
        }
    }

    fun dismissStatusMessage() {
        _state.update { it.copy(statusMessageRes = null) }
    }

    companion object {
        const val CHARACTER_URL = "https://hentaiverse.org/?s=Character&ss=ch"
        const val EXCHANGE_HATH_URL = "https://e-hentai.org/exchange.php?t=hath"
        const val EXCHANGE_GP_URL = "https://e-hentai.org/exchange.php?t=gp"
        const val LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=la"
        const val MOOGLE_MAIL_URL = "https://hentaiverse.org/?s=Bazaar&ss=mm"
    }
}
