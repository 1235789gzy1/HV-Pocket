package com.hentaiverse.app.feature.battle.data

import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.bazaar.data.ArmoryFilter
import com.hentaiverse.app.feature.bazaar.data.ArmoryParser
import com.hentaiverse.app.feature.bazaar.data.ArmoryScreenTab
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.DynEquipData
import com.hentaiverse.app.feature.character.data.EquipmentParser
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.feature.character.data.EquippedGearCache
import com.hentaiverse.app.feature.character.data.InventoryCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.jsoup.Jsoup
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

data class PreBattleEquipDurability(
    val equipId: Long? = null,
    val slotName: String,
    val itemName: String,
    val quality: EquipmentQuality,
    val conditionText: String?,
    val conditionPercent: Int?,
    val energyText: String? = null,
    val energyPercent: Int? = null,
    val isUnavailable: Boolean,
    val isEmpty: Boolean,
)

data class QuickRepairMaterialRequirement(
    val name: String,
    val needed: Long,
    val stock: Long,
) {
    val isSufficient: Boolean get() = stock >= needed
}

data class QuickRepairItemPreview(
    val equipId: Long,
    val name: String,
    val quality: EquipmentQuality,
    val checkboxName: String,
    val checkboxValue: String,
    val credits: Long,
    val materials: Map<String, Long>,
)

data class QuickRepairPreviewState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val targetIsekai: Boolean = false,
    val formAction: String = "",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val submitField: Pair<String, String>? = null,
    val items: List<QuickRepairItemPreview> = emptyList(),
    val totalCredits: Long = 0L,
    val creditBalance: Long? = null,
    val materials: List<QuickRepairMaterialRequirement> = emptyList(),
) {
    val hasEnoughCredits: Boolean
        get() = creditBalance == null || creditBalance >= totalCredits

    val hasEnoughMaterials: Boolean
        get() = materials.all { it.isSufficient }

    val canConfirmRepair: Boolean
        get() = !isLoading && errorMessage == null && items.isNotEmpty() && hasEnoughCredits && hasEnoughMaterials
}

enum class QuickRepairOutcome {
    DONE,
    NONE_NEEDED,
    FAILED,
}

data class PreBattleItemSlot(
    val slotLabel: String,
    val itemName: String,
    val category: InventoryCategory?,
    val stockQuantity: Long,
    val isEmpty: Boolean,
)

data class PreBattleCheckState(
    val isLoading: Boolean = false,
    val isRepairing: Boolean = false,
    val repairPreview: QuickRepairPreviewState? = null,
    val repairOutcome: QuickRepairOutcome? = null,
    val repairMessage: String? = null,
    val activeSet: Int = 1,
    val equipment: List<PreBattleEquipDurability> = emptyList(),
    val battleItems: List<PreBattleItemSlot> = emptyList(),
    val hasLoaded: Boolean = false,
    val error: Boolean = false,
    val fetchedAtMillis: Long = 0L,
) {
    val lowDurabilityCount: Int
        get() = equipment.count {
            !it.isEmpty && !it.isUnavailable && (
                (it.conditionPercent ?: 100) < LOW_DURABILITY_THRESHOLD ||
                    (it.energyPercent ?: 100) < LOW_DURABILITY_THRESHOLD
            )
        }

    val needsRepairCount: Int
        get() = equipment.count {
            !it.isEmpty && !it.isUnavailable && (
                (it.conditionPercent != null && it.conditionPercent < 100) ||
                    (it.energyPercent != null && it.energyPercent < 100)
            )
        }

    val equippedItemCount: Int
        get() = battleItems.count { !it.isEmpty }

    val emptySlotCount: Int
        get() = battleItems.count { it.isEmpty }

    val outOfStockEquippedCount: Int
        get() = battleItems.count { !it.isEmpty && it.stockQuantity <= 0L }

    val lowStockEquippedCount: Int
        get() = battleItems.count { !it.isEmpty && it.stockQuantity in 1L..9L }

    companion object {
        const val LOW_DURABILITY_THRESHOLD = 50
        const val CRITICAL_DURABILITY_THRESHOLD = 25
    }
}

/**
 * Fetches equipped gear durability (`?s=Character&ss=eq`) and equipped battle item slots + stock
 * (`?s=Character&ss=it`) for the pre-battle confirmation dialog.
 *
 * Uses a short TTL cache (60s) and automatically invalidates when a battle ends (`true -> false`)
 * so rapid dialog re-opens do not trigger HV rate limits.
 */
@Singleton
class PreBattleCheckRepository @Inject constructor(
    private val httpClient: HvHttpClient,
    private val equipmentParser: EquipmentParser,
    private val armoryParser: ArmoryParser,
    private val subPagesParser: CharacterSubPagesParser,
    private val battleStateManager: BattleStateManager,
    private val equippedGearCache: EquippedGearCache,
    private val equippedBattleItemsCache: EquippedBattleItemsCache,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(PreBattleCheckState())
    val state: StateFlow<PreBattleCheckState> = _state.asStateFlow()

    @Volatile
    private var lastLoadedIsekai: Boolean? = null

    init {
        scope.launch {
            var wasInBattle = battleStateManager.inBattle.value
            battleStateManager.inBattle.collect { nowInBattle ->
                if (wasInBattle && !nowInBattle) {
                    invalidate()
                }
                wasInBattle = nowInBattle
            }
        }
        scope.launch {
            preferencesRepository.prefs
                .map { it.isekaiMode }
                .distinctUntilChanged()
                .collect {
                    // 切换主世界/异世界时清空战前检查缓存，避免 60 秒 TTL 内把另一世界的装备耐久和药水带入弹窗
                    lastLoadedIsekai = null
                    _state.value = PreBattleCheckState()
                }
        }
    }

    fun invalidate() {
        _state.update {
            it.copy(
                fetchedAtMillis = 0L,
                repairOutcome = null,
                repairMessage = null,
            )
        }
    }

    /**
     * @param forcePersistent 遭遇战只发生在主世界，传入 true 时即使当前处于异世界也强制拉取主世界装备与物品栏。
     */
    suspend fun load(force: Boolean = false, forcePersistent: Boolean = false) {
        val targetIsekai = if (forcePersistent) {
            false
        } else {
            runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        }
        val current = _state.value
        val now = System.currentTimeMillis()
        if (current.isLoading) return
        if (!force && lastLoadedIsekai == targetIsekai && current.hasLoaded && !current.error &&
            (now - current.fetchedAtMillis) < CACHE_TTL_MILLIS
        ) {
            return
        }

        _state.update {
            it.copy(
                isLoading = true,
                error = false,
                equipment = if (lastLoadedIsekai != targetIsekai) emptyList() else it.equipment,
                battleItems = if (lastLoadedIsekai != targetIsekai) emptyList() else it.battleItems,
                repairOutcome = if (force && !it.isRepairing) null else it.repairOutcome,
                repairMessage = if (force && !it.isRepairing) null else it.repairMessage,
            )
        }
        try {
            val (eqRes, invRes) = coroutineScope {
                val eqDeferred = async { httpClient.getInWorld(EQUIPMENT_URL, targetIsekai) }
                val invDeferred = async { httpClient.getInWorld(INVENTORY_URL, targetIsekai) }
                eqDeferred.await() to invDeferred.await()
            }

            if (!eqRes.isSuccess && !invRes.isSuccess) {
                _state.update { it.copy(isLoading = false, error = true) }
                return
            }

            val parsedEqPage = if (eqRes.isSuccess) equipmentParser.parseEquipmentPage(eqRes.body) else null
            if (parsedEqPage != null && parsedEqPage.isLoggedIn) {
                equippedGearCache.updateFromEquipmentPage(parsedEqPage, targetIsekai)
            }
            val dynMap: Map<Long, DynEquipData> = if (
                parsedEqPage != null &&
                parsedEqPage.isLoggedIn &&
                parsedEqPage.slots.any { it.inlineDetail == null && it.equipId != null }
            ) {
                fetchExternalDynEquipMap(eqRes.body, targetIsekai)
            } else {
                emptyMap()
            }

            val eqList = if (parsedEqPage != null) {
                if (!parsedEqPage.isLoggedIn) emptyList() else parsedEqPage.slots.map { slot ->
                    val detail = slot.inlineDetail ?: slot.equipId?.let { id ->
                        val dyn = dynMap[id]
                        dyn?.detailHtml?.takeIf { it.isNotBlank() }?.let { detailHtml ->
                            equipmentParser.parseDetailFragment(
                                detailHtml = detailHtml,
                                equipId = id,
                                equipKey = dyn.key,
                                name = dyn.title.ifBlank { slot.itemName },
                                quality = if (dyn.qualityGrade > 0) EquipmentQuality.fromGrade(dyn.qualityGrade) else slot.quality,
                            )
                        }
                    }
                    val rawCond = detail?.condition
                    val condPct = parseDurabilityPercent(rawCond)
                    val rawEnergy = detail?.energy
                    val energyPct = parseDurabilityPercent(rawEnergy)
                    PreBattleEquipDurability(
                        equipId = slot.equipId,
                        slotName = slot.slotName,
                        itemName = slot.itemName,
                        quality = slot.quality,
                        conditionText = condPct?.let { "$it%" } ?: rawCond,
                        conditionPercent = condPct,
                        energyText = energyPct?.let { "$it%" } ?: rawEnergy,
                        energyPercent = energyPct,
                        isUnavailable = slot.isUnavailable,
                        isEmpty = slot.isEmpty,
                    )
                }
            } else current.equipment

            val activeSet = parsedEqPage?.activeSet ?: current.activeSet

            val itemSlots = if (invRes.isSuccess) {
                val invPage = subPagesParser.parseInventory(invRes.body)
                if (!invPage.isLoggedIn) emptyList() else {
                    equippedBattleItemsCache.updateFromInventorySlots(invPage.battleSlots, targetIsekai)
                    val byId = invPage.items.filter { it.itemId.isNotBlank() }.associateBy { it.itemId }
                    val byName = invPage.items.associateBy { it.name.lowercase() }
                    invPage.battleSlots.map { slot ->
                        val empty = slot.itemName.isBlank() || slot.itemId == "0"
                        val matched = if (empty) null else {
                            byId[slot.itemId] ?: byName[slot.itemName.lowercase()]
                        }
                        PreBattleItemSlot(
                            slotLabel = slot.slotLabel,
                            itemName = slot.itemName,
                            category = matched?.category,
                            stockQuantity = matched?.quantity ?: 0L,
                            isEmpty = empty,
                        )
                    }
                }
            } else current.battleItems

            lastLoadedIsekai = targetIsekai
            _state.update {
                it.copy(
                    isLoading = false,
                    activeSet = activeSet,
                    equipment = eqList,
                    battleItems = itemSlots,
                    hasLoaded = true,
                    error = false,
                    fetchedAtMillis = System.currentTimeMillis(),
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(isLoading = false) }
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load pre-battle equipment/item check")
            _state.update { it.copy(isLoading = false, error = true) }
        } finally {
            if (_state.value.isLoading) {
                _state.update { it.copy(isLoading = false) }
            }
        }
    }

    /**
     * Fetches external `<script src=".../dynjs/...">` files referenced by `?s=Character&ss=eq`
     * and parses `dynjs_equip` / `dynjs_eqstore` maps containing Condition & Energy HTML snippets.
     */
    private suspend fun fetchExternalDynEquipMap(eqHtml: String, targetIsekai: Boolean): Map<Long, DynEquipData> {
        val baseUrl = if (targetIsekai) "https://hentaiverse.org/isekai/" else BASE_URL
        val doc = Jsoup.parse(eqHtml, baseUrl)
        val scriptUrls = doc.select("script[src*=/dynjs/]").mapNotNull { el ->
            el.absUrl("src").takeIf { it.isNotBlank() }
                ?: el.attr("src").trim().takeIf { it.isNotBlank() }?.let { raw ->
                    when {
                        raw.startsWith("http://") || raw.startsWith("https://") -> raw
                        raw.startsWith("//") -> "https:$raw"
                        raw.startsWith("/") -> "https://hentaiverse.org$raw"
                        else -> "$BASE_URL$raw"
                    }
                }
        }.distinct()

        if (scriptUrls.isEmpty()) return emptyMap()

        val responses = coroutineScope {
            scriptUrls.map { url -> async { httpClient.getInWorld(url, targetIsekai) } }.awaitAll()
        }
        val merged = linkedMapOf<Long, DynEquipData>()
        responses.forEach { res ->
            if (res.isSuccess && res.body.isNotBlank()) {
                merged.putAll(equipmentParser.parseDynEquipMap(res.body))
            }
        }
        return merged
    }

    /**
     * 1-tap Quick Repair entry: fetches Armory Repair (`filter=equipped`) quote for the active set
     * and populates [PreBattleCheckState.repairPreview] so the user can inspect required materials
     * and current stock before confirming.
     */
    suspend fun quickRepairEquipped(forcePersistent: Boolean = false) {
        prepareQuickRepairPreview(forcePersistent = if (forcePersistent) true else null)
    }

    fun dismissQuickRepairPreview() {
        _state.update { it.copy(repairPreview = null) }
    }

    suspend fun prepareQuickRepairPreview(forcePersistent: Boolean? = null) {
        if (_state.value.isRepairing) return
        val targetIsekai = when (forcePersistent) {
            true -> false
            false -> true
            null -> lastLoadedIsekai ?: runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        }
        _state.update {
            it.copy(
                repairPreview = QuickRepairPreviewState(
                    isLoading = true,
                    targetIsekai = targetIsekai,
                ),
            )
        }
        try {
            val getRes = httpClient.getInWorld(REPAIR_EQUIPPED_URL, targetIsekai)
            if (!getRes.isSuccess) {
                _state.update {
                    it.copy(
                        repairPreview = QuickRepairPreviewState(
                            isLoading = false,
                            errorMessage = getRes.errorMessage ?: "HTTP ${getRes.statusCode}",
                            targetIsekai = targetIsekai,
                        ),
                    )
                }
                return
            }

            val parsed = armoryParser.parseArmoryListPage(
                html = getRes.body,
                requestedScreen = ArmoryScreenTab.REPAIR,
                requestedFilter = ArmoryFilter.EQUIPPED,
            )
            if (!parsed.isLoggedIn) {
                _state.update {
                    it.copy(
                        repairPreview = QuickRepairPreviewState(
                            isLoading = false,
                            errorMessage = "Not logged in",
                            targetIsekai = targetIsekai,
                        ),
                    )
                }
                return
            }

            val doc = Jsoup.parse(getRes.body, if (targetIsekai) "https://hentaiverse.org/isekai/" else BASE_URL)
            val form = doc.selectFirst("#equipform")
            val formAction = form?.absUrl("action")?.takeIf { it.isNotBlank() }
                ?: parsed.formAction?.takeIf { it.isNotBlank() }
                ?: REPAIR_EQUIPPED_URL
            val submitBtn = form?.selectFirst("#equipsubmit, input[type=submit], button[type=submit]")
            val submitName = submitBtn?.attr("name")?.trim().orEmpty()
            val submitField = if (submitName.isNotEmpty()) submitName to submitBtn?.attr("value").orEmpty() else null

            // 仅筛选当前穿戴套装的装备（避免 filter=equipped 把其他未激活套装的受损装备一并纳入导致材料不足）
            val activeIds = _state.value.equipment.mapNotNull { it.equipId }.toSet()
            val enabledRows = parsed.items.filter { !it.isCheckboxDisabled }
            val targetRows = if (activeIds.isNotEmpty()) {
                enabledRows.filter { it.equipId in activeIds }
            } else {
                enabledRows
            }

            val itemPreviews = targetRows.map { row ->
                QuickRepairItemPreview(
                    equipId = row.equipId,
                    name = row.name,
                    quality = row.quality,
                    checkboxName = row.checkboxName,
                    checkboxValue = row.checkboxValue,
                    credits = row.credits ?: 0L,
                    materials = row.materials,
                )
            }
            val totalCredits = itemPreviews.sumOf { it.credits }
            val aggMaterials = linkedMapOf<String, Long>()
            itemPreviews.forEach { item ->
                item.materials.forEach { (matName, count) ->
                    if (count > 0L) {
                        aggMaterials[matName] = (aggMaterials[matName] ?: 0L) + count
                    }
                }
            }
            val materialReqs = aggMaterials.entries.map { (matName, needed) ->
                QuickRepairMaterialRequirement(
                    name = matName,
                    needed = needed,
                    stock = parsed.itemStock[matName] ?: 0L,
                )
            }.sortedWith(compareBy<QuickRepairMaterialRequirement> { it.isSufficient }.thenBy { it.name })

            _state.update {
                it.copy(
                    repairPreview = QuickRepairPreviewState(
                        isLoading = false,
                        errorMessage = null,
                        targetIsekai = targetIsekai,
                        formAction = formAction,
                        hiddenInputs = parsed.hiddenInputs,
                        submitField = submitField,
                        items = itemPreviews,
                        totalCredits = totalCredits,
                        creditBalance = parsed.creditBalance,
                        materials = materialReqs,
                    ),
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(repairPreview = null) }
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load quick repair preview")
            _state.update {
                it.copy(
                    repairPreview = QuickRepairPreviewState(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                        targetIsekai = targetIsekai,
                    ),
                )
            }
        }
    }

    /**
     * Submits the previewed Quick Repair batch, checks server response accurately for errors,
     * and immediately refreshes equipment durability & inventory stock.
     */
    suspend fun confirmQuickRepair() {
        val preview = _state.value.repairPreview ?: return
        if (_state.value.isRepairing || preview.isLoading) return
        if (preview.items.isEmpty()) {
            _state.update {
                it.copy(
                    repairPreview = null,
                    repairOutcome = QuickRepairOutcome.NONE_NEEDED,
                    repairMessage = null,
                )
            }
            load(force = true, forcePersistent = !preview.targetIsekai)
            return
        }

        _state.update {
            it.copy(
                isRepairing = true,
                repairPreview = null,
                repairOutcome = null,
                repairMessage = null,
            )
        }
        try {
            val formFields = mutableListOf<Pair<String, String>>()
            preview.hiddenInputs.forEach { (k, v) -> formFields += k to v }
            preview.items.forEach { item ->
                formFields += item.checkboxName to item.checkboxValue
            }
            preview.submitField?.let { formFields += it }

            val postRes = httpClient.postFormEntriesInWorld(
                preview.formAction.ifBlank { REPAIR_EQUIPPED_URL },
                formFields,
                preview.targetIsekai,
            )
            if (!postRes.isSuccess) {
                _state.update {
                    it.copy(
                        isRepairing = false,
                        repairOutcome = QuickRepairOutcome.FAILED,
                        repairMessage = postRes.errorMessage ?: "HTTP ${postRes.statusCode}",
                    )
                }
                return
            }

            val postDoc = Jsoup.parse(postRes.body, if (preview.targetIsekai) "https://hentaiverse.org/isekai/" else BASE_URL)
            val serverMsg = postDoc.selectFirst("#messagebox_outer, #messagebox")
                ?.text()?.trim()?.takeIf { it.isNotBlank() }

            val isServerFailure = isRepairFailureMessage(serverMsg)
            // 修理提交完成后立刻强制刷新装备耐久与库存状态
            load(force = true, forcePersistent = !preview.targetIsekai)
            _state.update {
                it.copy(
                    isRepairing = false,
                    repairOutcome = if (isServerFailure) QuickRepairOutcome.FAILED else QuickRepairOutcome.DONE,
                    repairMessage = serverMsg,
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(isRepairing = false) }
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Quick repair equipped gear failed")
            _state.update {
                it.copy(
                    isRepairing = false,
                    repairOutcome = QuickRepairOutcome.FAILED,
                    repairMessage = e.localizedMessage ?: e.javaClass.simpleName,
                )
            }
        } finally {
            if (_state.value.isRepairing) {
                _state.update { it.copy(isRepairing = false) }
            }
        }
    }

    companion object {
        private const val CACHE_TTL_MILLIS = 60_000L
        private const val BASE_URL = "https://hentaiverse.org/"
        private const val EQUIPMENT_URL = "https://hentaiverse.org/?s=Character&ss=eq"
        private const val INVENTORY_URL = "https://hentaiverse.org/?s=Character&ss=it"
        private const val REPAIR_EQUIPPED_URL = "https://hentaiverse.org/?s=Bazaar&ss=am&screen=repair&filter=equipped"
        private val PERCENT_REGEX = Regex("""(\d+)\s*%""")
        private val FRACTION_REGEX = Regex("""(\d+)\s*/\s*(\d+)""")

        /** 判定军械库修理返回的消息是否属于失败/资源不足提示。 */
        internal fun isRepairFailureMessage(msg: String?): Boolean {
            if (msg.isNullOrBlank()) return false
            val lower = msg.lowercase()
            return lower.contains("not enough") ||
                lower.contains("cannot") ||
                lower.contains("unable") ||
                lower.contains("failed") ||
                lower.contains("invalid") ||
                lower.contains("error") ||
                lower.contains("no equipment")
        }

        /** 同时兼容 `87%`、`347 / 400 (87%)` 和纯分数 `347 / 400` 格式。 */
        internal fun parseDurabilityPercent(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            PERCENT_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it.coerceIn(0, 100) }
            FRACTION_REGEX.find(raw)?.let { m ->
                val cur = m.groupValues[1].toLongOrNull() ?: return null
                val max = m.groupValues[2].toLongOrNull()?.takeIf { it > 0L } ?: return null
                return ((cur * 100L) / max).toInt().coerceIn(0, 100)
            }
            return null
        }
    }
}
