package com.hv.pocket.feature.character.data

import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.i18n.EquipmentDictZh
import com.hv.pocket.core.network.HvHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

enum class WeaponCategory(val zhLabel: String, val enLabel: String) {
    STAFF("法杖", "Staff"),
    ONE_HANDED("单手武器", "One-Handed"),
    TWO_HANDED("双手武器", "Two-Handed"),
    SHIELD("盾牌", "Shield"),
    EMPTY("空手/无", "Empty"),
    UNKNOWN("未知", "Unknown"),
    ;

    companion object {
        fun fromQuery(query: String): WeaponCategory? {
            val q = query.trim().lowercase()
            return when {
                q in setOf("staff", "法杖", "杖") -> STAFF
                q in setOf("one_handed", "one-handed", "1h", "单手", "单手武器") -> ONE_HANDED
                q in setOf("two_handed", "two-handed", "2h", "双手", "双手武器") -> TWO_HANDED
                q in setOf("shield", "盾", "盾牌") -> SHIELD
                q in setOf("empty", "none", "空", "空手", "无", "空手/无") -> EMPTY
                else -> null
            }
        }
    }
}

/**
 * 当前主手装备的轻量快照，供战斗条件判断系统实时读取（类型、前缀、后缀、品质）。
 */
data class EquippedWeaponSnapshot(
    val rawName: String = "",
    val category: WeaponCategory = WeaponCategory.UNKNOWN,
    val prefixEn: String = "",
    val prefixZh: String = "",
    val suffixEn: String = "",
    val suffixZh: String = "",
    val quality: EquipmentQuality = EquipmentQuality.UNKNOWN,
) {
    val isKnown: Boolean get() = rawName.isNotBlank()

    companion object {
        private val ONE_HANDED_HINTS = listOf(
            "sword", "dagger", "axe", "club", "rapier", "wakizashi", "shortsword", "mace", "dirk",
        )
        private val TWO_HANDED_HINTS = listOf(
            "katana", "greatsword", "longsword", "battleaxe", "halberd", "scythe", "maul", "estoc", "mace",
            "two-handed", "claymore", "zweihander", "nodachi",
        )

        private val SHIELD_HINTS = listOf(
            "shield", "buckler", "kite", "tower shield", "force shield",
        )

        fun emptySlot(): EquippedWeaponSnapshot = EquippedWeaponSnapshot(category = WeaponCategory.EMPTY)

        fun fromRawName(rawName: String, slotCategoryHint: String = ""): EquippedWeaponSnapshot {
            val cleaned = rawName.trim()
            if (cleaned.isBlank() || cleaned.equals("Empty", ignoreCase = true) || cleaned.equals("(empty)", ignoreCase = true)) {
                return if (slotCategoryHint.equals("EMPTY", ignoreCase = true)) emptySlot() else EquippedWeaponSnapshot()
            }
            val quality = EquipmentQuality.fromName(cleaned)
            val afterQuality = if (quality != EquipmentQuality.UNKNOWN &&
                cleaned.startsWith(quality.label + " ", ignoreCase = true)
            ) {
                cleaned.substring(quality.label.length).trim()
            } else {
                cleaned
            }

            // Suffix: "... of Destruction" / "... of the Owl"
            val ofIdx = afterQuality.indexOf(" of ", ignoreCase = true)
            val mainPart = if (ofIdx > 0) afterQuality.substring(0, ofIdx).trim() else afterQuality
            val suffixEn = if (ofIdx > 0) afterQuality.substring(ofIdx + 4).trim() else ""
            val suffixZh = EquipmentDictZh.suffixes.entries
                .firstOrNull { (k, _) -> k.equals("of $suffixEn", ignoreCase = true) || k.equals(suffixEn, ignoreCase = true) }
                ?.value.orEmpty()

            // Prefix: first word(s) matching EquipmentDictZh.prefixes
            val matchedPrefix = EquipmentDictZh.prefixes.entries
                .sortedByDescending { it.key.length }
                .firstOrNull { (k, _) ->
                    mainPart.startsWith("$k ", ignoreCase = true) || mainPart.equals(k, ignoreCase = true)
                }
            val prefixEn = matchedPrefix?.key.orEmpty()
            val prefixZh = matchedPrefix?.value.orEmpty()

            val lower = (cleaned + " " + slotCategoryHint).lowercase()
            val category = when {
                SHIELD_HINTS.any { lower.contains(it) } -> WeaponCategory.SHIELD
                lower.contains("staff") -> WeaponCategory.STAFF
                lower.contains("two-handed") || TWO_HANDED_HINTS.any { lower.contains(it) } -> WeaponCategory.TWO_HANDED
                lower.contains("one-handed") || ONE_HANDED_HINTS.any { lower.contains(it) } -> WeaponCategory.ONE_HANDED
                else -> WeaponCategory.UNKNOWN
            }

            return EquippedWeaponSnapshot(
                rawName = cleaned,
                category = category,
                prefixEn = prefixEn,
                prefixZh = prefixZh,
                suffixEn = suffixEn,
                suffixZh = suffixZh,
                quality = quality,
            )
        }
    }
}

/**
 * 持久化 + 内存级主手装备缓存：
 * - 启动时自动从 DataStore 恢复上次记录的主手装备；
 * - 每次加载装备页或主页后台静默同步时自动更新并持久化，战斗中零额外网络请求即可读取。
 */
@Singleton
class EquippedGearCache @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val httpClient: HvHttpClient,
    private val equipmentParser: EquipmentParser,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _mainHand = MutableStateFlow(EquippedWeaponSnapshot())
    val mainHand: StateFlow<EquippedWeaponSnapshot> = _mainHand.asStateFlow()
    private val _offHand = MutableStateFlow(EquippedWeaponSnapshot())
    val offHand: StateFlow<EquippedWeaponSnapshot> = _offHand.asStateFlow()
    private val _activeEquipmentSet = MutableStateFlow(1)
    val activeEquipmentSet: StateFlow<Int> = _activeEquipmentSet.asStateFlow()
    private val _availableEquipmentSets = MutableStateFlow<List<Int>>(listOf(1))
    val availableEquipmentSets: StateFlow<List<Int>> = _availableEquipmentSets.asStateFlow()
    private val _equipPageRevision = MutableStateFlow(0L)
    val equipPageRevision: StateFlow<Long> = _equipPageRevision.asStateFlow()

    /** 当前快照属于哪个世界：false=主世界(赛季外)，true=异世界(赛季服)。 */
    @Volatile
    private var currentWorldIsekai: Boolean = false

    /** 两个世界各自的内存快照，避免切换世界或跨世界打遭遇战时互相覆盖。 */
    private val worldSnapshots =
        java.util.concurrent.ConcurrentHashMap<Boolean, Pair<EquippedWeaponSnapshot, EquippedWeaponSnapshot>>()

    /** 两个世界各自的当前激活套装号与可用套装列表（供全应用顶栏展示 ①②③ 套装徽标）。 */
    private val worldSetState =
        java.util.concurrent.ConcurrentHashMap<Boolean, Pair<Int, List<Int>>>()

    /** 两个世界各自缓存的完整 7 槽位装备页（含 inlineDetail 与实时 #stats_scrollable），供商店提升估算直接复用。 */
    private val worldEquipPages =
        java.util.concurrent.ConcurrentHashMap<Boolean, CharacterEquipmentPage>()

    init {
        scope.launch {
            // 启动时预先加载两个世界的本地快照（确保在异世界打主世界遭遇战时也能立刻读到主世界武器）。
            val prefsFlow = preferencesRepository.prefs
            val initialPrefs = prefsFlow.first()
            loadWorldFromPrefs(false, initialPrefs)
            loadWorldFromPrefs(true, initialPrefs)
            // 世界切换时切换当前展示快照：异世界与主世界的角色、装备完全隔离。
            prefsFlow.map { it.isekaiMode }.distinctUntilChanged().collect { isekai ->
                applyWorld(isekai, prefsFlow.first())
            }
        }
    }

    /** 读取指定世界的主手武器快照（战斗条件引擎按战斗实际所在世界读取，避免异世界打主世界遭遇战拿错武器）。 */
    fun mainHandForWorld(isIsekai: Boolean): EquippedWeaponSnapshot =
        worldSnapshots[isIsekai]?.first
            ?: if (isIsekai == currentWorldIsekai) _mainHand.value else EquippedWeaponSnapshot()

    /** 读取指定世界的副手装备快照。 */
    fun offHandForWorld(isIsekai: Boolean): EquippedWeaponSnapshot =
        worldSnapshots[isIsekai]?.second
            ?: if (isIsekai == currentWorldIsekai) _offHand.value else EquippedWeaponSnapshot()

    private fun loadWorldFromPrefs(
        isekai: Boolean,
        prefs: com.hv.pocket.core.data.preferences.AppPreferences,
    ): Pair<EquippedWeaponSnapshot, EquippedWeaponSnapshot> {
        val mainName = if (isekai) prefs.lastMainHandNameIsekai else prefs.lastMainHandName
        val mainCat = if (isekai) prefs.lastMainHandCategoryIsekai else prefs.lastMainHandCategory
        val offName = if (isekai) prefs.lastOffHandNameIsekai else prefs.lastOffHandName
        val offCat = if (isekai) prefs.lastOffHandCategoryIsekai else prefs.lastOffHandCategory
        val main = if (mainName.isNotBlank()) {
            EquippedWeaponSnapshot.fromRawName(rawName = mainName, slotCategoryHint = mainCat)
        } else {
            EquippedWeaponSnapshot()
        }
        val off = if (offName.isNotBlank() || offCat.equals("EMPTY", ignoreCase = true)) {
            EquippedWeaponSnapshot.fromRawName(rawName = offName, slotCategoryHint = offCat)
        } else {
            EquippedWeaponSnapshot()
        }
        val pair = main to off
        worldSnapshots[isekai] = pair
        return pair
    }

    private fun applyWorld(isekai: Boolean, prefs: com.hv.pocket.core.data.preferences.AppPreferences) {
        currentWorldIsekai = isekai
        val (main, off) = worldSnapshots[isekai] ?: loadWorldFromPrefs(isekai, prefs)
        _mainHand.value = main
        _offHand.value = off
        val (activeSet, sets) = worldSetState[isekai] ?: (1 to listOf(1))
        _activeEquipmentSet.value = activeSet
        _availableEquipmentSets.value = sets
    }

    private fun rememberSnapshot() {
        worldSnapshots[currentWorldIsekai] = _mainHand.value to _offHand.value
    }

    private suspend fun hydrateFromPrefsIfNeeded() {
        val prefs = preferencesRepository.prefs.first()
        applyWorld(prefs.isekaiMode, prefs)
    }

    /**
     * 后台静默同步主手与副手装备（解决直接从主页/通知进入随机遭遇战时未经过战前检查导致装备缓存为空的问题）。
     * 若当前已在战斗中，服务端会重定向回战斗页导致 slots 为空，此时不会覆盖本地缓存。
     */
    suspend fun syncFromServer(force: Boolean = false) {
        hydrateFromPrefsIfNeeded()
        if (!force && _mainHand.value.isKnown && _offHand.value.category != WeaponCategory.UNKNOWN) return
        runCatching {
            val res = httpClient.get(EQUIPMENT_URL)
            if (!res.isSuccess) return
            val parsed = equipmentParser.parseEquipmentPage(res.body)
            if (parsed.isLoggedIn && parsed.slots.isNotEmpty()) {
                updateFromEquipmentPage(parsed)
            }
        }.onFailure { Timber.w(it, "Silent main/off-hand gear sync failed") }
    }

    /** 获取当前世界已缓存的完整装备页（含 7 槽位详情与实时面板）；若未缓存则自动拉取一次并缓存。 */
    suspend fun getOrFetchEquipmentPage(force: Boolean = false): CharacterEquipmentPage? {
        hydrateFromPrefsIfNeeded()
        val world = currentWorldIsekai
        val cached = worldEquipPages[world]
        val cachedEquipped = cached?.slots?.filter { !it.isEmpty && !it.isUnavailable }.orEmpty()
        if (!force && cached != null && cachedEquipped.isNotEmpty() && cachedEquipped.all { it.inlineDetail != null }) {
            return cached
        }
        return runCatching {
            val res = httpClient.get(EQUIPMENT_URL)
            if (!res.isSuccess) return cached
            val dynUrls = equipmentParser.extractDynJsUrls(res.body)
            val dynMap = linkedMapOf<Long, DynEquipData>()
            for (url in dynUrls) {
                val dynRes = runCatching { httpClient.get(url) }.getOrNull()
                if (dynRes != null && dynRes.isSuccess) {
                    dynMap.putAll(equipmentParser.parseDynEquipMap(dynRes.body))
                }
            }
            val parsed = equipmentParser.parseEquipmentPage(res.body, dynMap)
            if (parsed.isLoggedIn && parsed.slots.isNotEmpty()) {
                updateFromEquipmentPage(parsed, targetIsekai = world)
                parsed
            } else {
                cached
            }
        }.getOrElse {
            Timber.w(it, "Failed to fetch full equipment page for upgrade estimator")
            cached
        }
    }

    /** 切换人格或切换装备套装时立即失效当前世界的装备页缓存，避免商店/军械库对比读到旧人格的装备。 */
    fun invalidateEquipmentPage(targetIsekai: Boolean = currentWorldIsekai) {
        worldEquipPages.remove(targetIsekai)
        _equipPageRevision.value = _equipPageRevision.value + 1L
    }

    fun updateFromEquipmentPage(page: CharacterEquipmentPage, targetIsekai: Boolean = currentWorldIsekai) {
        val isekai = targetIsekai
        if (page.isLoggedIn && page.sets.isNotEmpty()) {
            val avail = page.sets.map { it.setNumber }.distinct().sorted()
            worldSetState[isekai] = page.activeSet to avail
            if (isekai == currentWorldIsekai) {
                _activeEquipmentSet.value = page.activeSet
                _availableEquipmentSets.value = avail
            }
        }
        if (page.isLoggedIn && page.slots.isNotEmpty()) {
            val prev = worldEquipPages[isekai]
            val prevEquipIds = prev?.slots?.map { it.slotId to it.equipId }
            val newEquipIds = page.slots.map { it.slotId to it.equipId }
            val gearChanged = prev == null || prev.activeSet != page.activeSet || prevEquipIds != newEquipIds
            val newDetailCount = page.slots.count { it.inlineDetail != null }
            val prevDetailCount = prev?.slots?.count { it.inlineDetail != null } ?: 0
            if (gearChanged) {
                if (newDetailCount > 0 || page.slots.all { it.isEmpty || it.isUnavailable }) {
                    worldEquipPages[isekai] = page
                } else {
                    // 新页面穿戴装备已变化（例如切换了人格或套装）但本次同步未带 inlineDetail：
                    // 必须清除旧人格的详细缓存，迫使下次对比重新拉取完整详情，绝不能沿用旧人格装备！
                    worldEquipPages.remove(isekai)
                }
                _equipPageRevision.value = _equipPageRevision.value + 1L
            } else if (newDetailCount >= prevDetailCount) {
                worldEquipPages[isekai] = page
            }
        }
        val existingPair = worldSnapshots[isekai]
        var nextMain = existingPair?.first ?: if (isekai == currentWorldIsekai) _mainHand.value else EquippedWeaponSnapshot()
        var nextOff = existingPair?.second ?: if (isekai == currentWorldIsekai) _offHand.value else EquippedWeaponSnapshot()

        val mainSlot = page.slots.firstOrNull {
            it.slotId == 1 || it.slotName.contains("Main Hand", ignoreCase = true)
        }
        if (mainSlot != null) {
            if (mainSlot.isEmpty) {
                nextMain = EquippedWeaponSnapshot.emptySlot()
                scope.launch { preferencesRepository.saveLastMainHand("", "EMPTY", isekai) }
            } else {
                val catHint = mainSlot.inlineDetail?.category.orEmpty()
                nextMain = EquippedWeaponSnapshot.fromRawName(
                    rawName = mainSlot.itemName,
                    slotCategoryHint = catHint,
                )
                scope.launch { preferencesRepository.saveLastMainHand(mainSlot.itemName, catHint, isekai) }
            }
        }

        val offSlot = page.slots.firstOrNull {
            it.slotId == 2 || it.slotName.contains("Off Hand", ignoreCase = true)
        }
        if (offSlot != null) {
            if (offSlot.isEmpty || offSlot.isUnavailable) {
                nextOff = EquippedWeaponSnapshot.emptySlot()
                scope.launch { preferencesRepository.saveLastOffHand("", "EMPTY", isekai) }
            } else {
                val catHint = offSlot.inlineDetail?.category.orEmpty()
                nextOff = EquippedWeaponSnapshot.fromRawName(
                    rawName = offSlot.itemName,
                    slotCategoryHint = catHint,
                )
                scope.launch { preferencesRepository.saveLastOffHand(offSlot.itemName, catHint, isekai) }
            }
        }

        worldSnapshots[isekai] = nextMain to nextOff
        if (isekai == currentWorldIsekai) {
            _mainHand.value = nextMain
            _offHand.value = nextOff
        }
    }

    fun updateMainHandRawName(rawName: String, categoryHint: String = "") {
        _mainHand.value = EquippedWeaponSnapshot.fromRawName(rawName, categoryHint)
        rememberSnapshot()
        scope.launch {
            preferencesRepository.saveLastMainHand(rawName, categoryHint, currentWorldIsekai)
        }
    }

    companion object {
        private const val EQUIPMENT_URL = "https://hentaiverse.org/?s=Character&ss=eq"
    }
}
