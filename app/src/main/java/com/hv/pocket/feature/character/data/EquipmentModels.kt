package com.hv.pocket.feature.character.data

import androidx.compose.ui.graphics.Color
import com.hv.pocket.core.ui.theme.HvColors

/**
 * Equipment rarity / quality tiers in HentaiVerse, ordered from lowest to highest.
 */
enum class EquipmentQuality(
    val label: String,
    val grade: Int,
    val color: Color,
) {
    FLIMSY("Flimsy", 0, Color(0xFFA1887F)),
    CRUDE("Crude", 1, Color(0xFF8D6E63)),
    FAIR("Fair", 2, HvColors.RarityCommon),
    AVERAGE("Average", 3, Color(0xFF78909C)),
    FINE("Fine", 4, Color(0xFF26A69A)),
    SUPERIOR("Superior", 4, HvColors.RarityUncommon),
    EXQUISITE("Exquisite", 5, HvColors.RarityRare),
    MAGNIFICENT("Magnificent", 6, HvColors.RarityEpic),
    LEGENDARY("Legendary", 7, HvColors.RarityLegendary),
    PEERLESS("Peerless", 8, Color(0xFFE65100)),
    UNKNOWN("", 0, HvColors.RarityCommon),
    ;

    /** Peerless & Legendary are considered high-value and skipped by default in batch sell/salvage. */
    val isHighValue: Boolean
        get() = this == PEERLESS || this == LEGENDARY

    companion object {
        private val ORDERED_PREFIXES = listOf(
            PEERLESS, LEGENDARY, MAGNIFICENT, EXQUISITE,
            SUPERIOR, FINE, AVERAGE, FAIR, CRUDE, FLIMSY,
        )

        /** Detect quality from an English equipment name (e.g. "Legendary Radiant Phase Cap of Freyr"). */
        fun fromName(name: String): EquipmentQuality {
            var cleaned = name.trim()
            while (true) {
                val next = cleaned
                    .removePrefix("▲").removePrefix("🔺").removePrefix("⚠").removePrefix("⚠️")
                    .removePrefix("📌").removePrefix("🛡️").removePrefix("🔒")
                    .removePrefix("📦").removePrefix("🗡️").trimStart()
                if (next == cleaned) break
                cleaned = next
            }
            val firstWord = cleaned.substringBefore(' ').trim()
            return ORDERED_PREFIXES.firstOrNull { it.label.equals(firstWord, ignoreCase = true) }
                ?: ORDERED_PREFIXES.firstOrNull { cleaned.startsWith(it.label + " ", ignoreCase = true) }
                ?: UNKNOWN
        }

        /** Map HV numeric `q` field from `dynjs_equip` / `dynjs_eqstore` (1..8). */
        fun fromGrade(q: Int): EquipmentQuality = when (q) {
            1 -> CRUDE
            2 -> FAIR
            3 -> AVERAGE
            4 -> SUPERIOR
            5 -> EXQUISITE
            6 -> MAGNIFICENT
            7 -> LEGENDARY
            8 -> PEERLESS
            else -> UNKNOWN
        }
    }
}

/** Equipment set selector button (SET 1, SET 2, ...). */
data class EquipmentSetTab(
    val setNumber: Int,
    val isActive: Boolean,
)

/** One of the 7 equipment slots on `?s=Character&ss=eq`. */
data class EquipmentSlotItem(
    val slotId: Int,
    val slotName: String,
    val itemName: String,
    val equipId: Long? = null,
    val equipKey: String? = null,
    val quality: EquipmentQuality = EquipmentQuality.UNKNOWN,
    val isUnavailable: Boolean = false,
    val isEmpty: Boolean = false,
    val clickUrl: String? = null,
    val inlineDetail: EquipmentDetail? = null,
)

/** Combat stat section on the right pane of `?s=Character&ss=eq`. */
data class CharacterStatSection(
    val title: String,
    val rows: List<Pair<String, String>>,
)

/** Parsed `?s=Character&ss=eq` page. */
data class CharacterEquipmentPage(
    val isLoggedIn: Boolean = true,
    val sets: List<EquipmentSetTab> = emptyList(),
    val activeSet: Int = 1,
    val setFormHiddenInputs: Map<String, String> = emptyMap(),
    val slots: List<EquipmentSlotItem> = emptyList(),
    val statSections: List<CharacterStatSection> = emptyList(),
    val message: String? = null,
)

/** Candidate item shown on `?s=Character&ss=eq&equip_slot=<n>`. */
data class CandidateEquipItem(
    val equipId: Long,
    val equipKey: String? = null,
    val name: String,
    val groupLabel: String = "",
    val quality: EquipmentQuality = EquipmentQuality.UNKNOWN,
    val isEquipped: Boolean = false,
    val isLocked: Boolean = false,
    val isProtected: Boolean = false,
    val isPinned: Boolean = false,
    val isStored: Boolean = false,
    val inlineDetail: EquipmentDetail? = null,
)

/** Parsed `?s=Character&ss=eq&equip_slot=<n>` page. */
data class EquipSlotSelectionPage(
    val isLoggedIn: Boolean = true,
    val slotId: Int,
    val slotName: String = "",
    val currentItemName: String = "",
    val currentDetail: EquipmentDetail? = null,
    val formAction: String = "https://hentaiverse.org/?s=Character&ss=eq",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val canUnequip: Boolean = false,
    val candidates: List<CandidateEquipItem> = emptyList(),
)

/** Single stat row inside an equipment detail popup. */
data class EquipStatEntry(
    val label: String,
    val value: String,
    val baseRoll: String? = null,
)

/** Grouped stats inside an equipment detail popup (e.g. Spell Damage, Proficiency, Primary Attributes). */
data class EquipStatGroup(
    val title: String,
    val entries: List<EquipStatEntry>,
)

/** Full equipment detail parsed from `/equip/<id>/<key>` or inline `dynjs_equip` HTML. */
data class EquipmentDetail(
    val equipId: Long? = null,
    val equipKey: String? = null,
    val name: String = "",
    val quality: EquipmentQuality = EquipmentQuality.UNKNOWN,
    val category: String = "",
    val levelOrTier: String = "",
    val tradeStatus: String = "",
    val condition: String? = null,
    val energy: String? = null,
    val burden: String? = null,
    val interference: String? = null,
    val highlights: List<String> = emptyList(),
    val combatStats: List<EquipStatEntry> = emptyList(),
    val statGroups: List<EquipStatGroup> = emptyList(),
    val ownerOrDropInfo: String? = null,
    val modifyUrl: String? = null,
)

/** Parsed entry from inline `dynjs_equip` / `dynjs_eqstore` JS object. */
data class DynEquipData(
    val equipId: Long,
    val title: String,
    val key: String? = null,
    val detailHtml: String = "",
    val qualityGrade: Int = 0,
    val isSoulbound: Boolean = false,
    val customNote: String? = null,
)
