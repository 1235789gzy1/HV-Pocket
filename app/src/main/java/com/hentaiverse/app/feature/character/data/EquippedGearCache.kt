package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.hv.i18n.EquipmentDictZh
import com.hentaiverse.app.core.network.HvHttpClient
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
                q in setOf("shield", "buckler", "kite", "force shield", "盾", "盾牌", "圆盾", "鸢盾", "力场盾") -> SHIELD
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

    /** 当前快照属于哪个世界：false=主世界(赛季外)，true=异世界(赛季服)。 */
    @Volatile
    private var currentWorldIsekai: Boolean = false

    /** 两个世界各自的内存快照，避免切换世界时互相覆盖。 */
    private val worldSnapshots =
        mutableMapOf<Boolean, Pair<EquippedWeaponSnapshot, EquippedWeaponSnapshot>>()

    init {
        scope.launch {
            // 世界切换时切换快照：异世界与主世界的角色、装备完全隔离。
            val prefs = preferencesRepository.prefs
            prefs.map { it.isekaiMode }.distinctUntilChanged().collect { isekai ->
                applyWorld(isekai, prefs.first())
            }
        }
    }

    private fun applyWorld(isekai: Boolean, prefs: com.hentaiverse.app.core.data.preferences.AppPreferences) {
        currentWorldIsekai = isekai
        worldSnapshots[isekai]?.let { (main, off) ->
            _mainHand.value = main
            _offHand.value = off
            return
        }
        val mainName = if (isekai) prefs.lastMainHandNameIsekai else prefs.lastMainHandName
        val mainCat = if (isekai) prefs.lastMainHandCategoryIsekai else prefs.lastMainHandCategory
        val offName = if (isekai) prefs.lastOffHandNameIsekai else prefs.lastOffHandName
        val offCat = if (isekai) prefs.lastOffHandCategoryIsekai else prefs.lastOffHandCategory
        _mainHand.value = if (mainName.isNotBlank()) {
            EquippedWeaponSnapshot.fromRawName(rawName = mainName, slotCategoryHint = mainCat)
        } else {
            EquippedWeaponSnapshot()
        }
        _offHand.value = if (offName.isNotBlank() || offCat.equals("EMPTY", ignoreCase = true)) {
            EquippedWeaponSnapshot.fromRawName(rawName = offName, slotCategoryHint = offCat)
        } else {
            EquippedWeaponSnapshot()
        }
        worldSnapshots[isekai] = _mainHand.value to _offHand.value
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

    fun updateFromEquipmentPage(page: CharacterEquipmentPage) {
        val isekai = currentWorldIsekai
        val mainSlot = page.slots.firstOrNull {
            it.slotId == 1 || it.slotName.contains("Main Hand", ignoreCase = true)
        }
        if (mainSlot != null) {
            if (mainSlot.isEmpty) {
                _mainHand.value = EquippedWeaponSnapshot.emptySlot()
                rememberSnapshot()
                scope.launch { preferencesRepository.saveLastMainHand("", "EMPTY", isekai) }
            } else {
                val catHint = mainSlot.inlineDetail?.category.orEmpty()
                _mainHand.value = EquippedWeaponSnapshot.fromRawName(
                    rawName = mainSlot.itemName,
                    slotCategoryHint = catHint,
                )
                rememberSnapshot()
                scope.launch { preferencesRepository.saveLastMainHand(mainSlot.itemName, catHint, isekai) }
            }
        }

        val offSlot = page.slots.firstOrNull {
            it.slotId == 2 || it.slotName.contains("Off Hand", ignoreCase = true)
        }
        if (offSlot != null) {
            if (offSlot.isEmpty || offSlot.isUnavailable) {
                _offHand.value = EquippedWeaponSnapshot.emptySlot()
                rememberSnapshot()
                scope.launch { preferencesRepository.saveLastOffHand("", "EMPTY", isekai) }
            } else {
                val catHint = offSlot.inlineDetail?.category.orEmpty()
                _offHand.value = EquippedWeaponSnapshot.fromRawName(
                    rawName = offSlot.itemName,
                    slotCategoryHint = catHint,
                )
                rememberSnapshot()
                scope.launch { preferencesRepository.saveLastOffHand(offSlot.itemName, catHint, isekai) }
            }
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
