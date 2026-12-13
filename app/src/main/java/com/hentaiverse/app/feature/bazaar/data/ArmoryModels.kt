package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentQuality

/** The 7 Armory sub-tabs (`?s=Bazaar&ss=am&screen=<screen>`). */
enum class ArmoryScreenTab(val screenParam: String) {
    ORGANIZE("organize"),
    MODIFY("modify"),
    REPAIR("repair"),
    SOULBIND("soulbind"),
    PURCHASE("purchase"),
    SELL("sell"),
    SALVAGE("salvage"),
    ;

    companion object {
        fun fromParam(param: String?): ArmoryScreenTab =
            entries.firstOrNull { it.screenParam.equals(param, ignoreCase = true) } ?: ORGANIZE
    }
}

/** Equipment type filter bar (`&filter=<filter>`). */
enum class ArmoryFilter(val filterParam: String) {
    /** 全部装备：不附加 filter 参数，由服务器返回军械库中的所有装备。 */
    ALL(""),
    EQUIPPED("equipped"),
    NEW("new"),
    WEAPON_1H("weapon_1handed"),
    WEAPON_2H("weapon_2handed"),
    WEAPON_STAFF("weapon_staff"),
    SHIELD("shield"),
    ARMOR_CLOTH("armor_cloth"),
    ARMOR_LIGHT("armor_light"),
    ARMOR_HEAVY("armor_heavy"),
    SALVAGED("salvaged"),
    ;

    /** 是否需要在 URL 上附加 filter 参数（"全部"由服务器默认列表提供）。 */
    val hasQueryParam: Boolean get() = filterParam.isNotBlank()

    companion object {
        fun fromParam(param: String?): ArmoryFilter {
            if (param.isNullOrBlank()) return ALL
            return entries.firstOrNull { it.filterParam.isNotBlank() && it.filterParam.equals(param, ignoreCase = true) }
                ?: NEW
        }
    }
}

/** Organize batch actions (`set_pinned`, `set_stored`, `set_locked`). */
enum class ArmoryOrganizeAction(val paramName: String, val paramValue: String) {
    PIN("set_pinned", "1"),
    UNPIN("set_pinned", "-1"),
    STORE("set_stored", "1"),
    UNSTORE("set_stored", "-1"),
    PROTECT("set_locked", "1"),
    LOCK("set_locked", "2"),
    CLEAR_PROTECT_LOCK("set_locked", "-1"),
}

/** One equipment row inside `#equiplist`. */
data class ArmoryEquipRow(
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
    val isCheckboxDisabled: Boolean = false,
    val extraColumnText: String = "",
    /** Credits from `eqitems[id].c` or parsed from the row's price column (sell price / purchase price / salvage remains). */
    val credits: Long? = null,
    /** Exact materials from `eqitems[id].m` resolved through `itemdata` (repair cost / salvage yield / soulbind cost). */
    val materials: Map<String, Long> = emptyMap(),
    val checkboxName: String = "eqids[]",
    val checkboxValue: String = equipId.toString(),
    val inlineDetail: EquipmentDetail? = null,
) {
    /** Whether this item should be skipped by "Select All Unprotected". */
    val isProtectedForBatch: Boolean
        get() = isLocked || isProtected || isPinned || isCheckboxDisabled || quality.isHighValue
}

/** Parsed Armory list page (`?s=Bazaar&ss=am&screen=<tab>&filter=<filter>`). */
data class ArmoryListPage(
    val isLoggedIn: Boolean = true,
    val screen: ArmoryScreenTab = ArmoryScreenTab.ORGANIZE,
    val filter: ArmoryFilter = ArmoryFilter.NEW,
    val availableFilters: List<ArmoryFilter> = emptyList(),
    val formMethod: String = "post",
    val formAction: String? = null,
    val hiddenInputs: Map<String, String> = emptyMap(),
    val submitLabel: String = "",
    val inventoryUsed: Int? = null,
    val inventoryMax: Int? = null,
    val storageUsed: Int? = null,
    val storageMax: Int? = null,
    val creditBalance: Long? = null,
    val hasSellSalvageOption: Boolean = false,
    val hasReplaceCharmsOption: Boolean = false,
    val itemStock: Map<String, Long> = emptyMap(),
    val items: List<ArmoryEquipRow> = emptyList(),
    val message: String? = null,
)

/** One charm slot on the single-item Modify screen. */
data class ArmoryCharmSlot(
    val slotNumber: Int,
    val charmName: String? = null,
    val conditionText: String? = null,
    val pouchName: String? = null,
    val isPouchDamaged: Boolean = false,
    val clickUrl: String? = null,
)

/** One material requirement row inside `#upgrmats` with current player stock. */
data class ArmoryUpgradeMatRow(
    val name: String,
    val required: Long,
    val stock: Long? = null,
) {
    val isInsufficient: Boolean
        get() = stock != null && stock < required
}

/** Item World challenge metadata embedded on the Modify screen (`info_itemworld`). */
data class ArmoryItemWorldInfo(
    val iwLevel: Int = 0,
    val rounds: Int = 0,
    val diffName: String = "",
    val monsterLevel: Int = 0,
    val reqWorldSeeds: Int = 0,
    val hasWorldSeeds: Int = 0,
    val entryUrl: String? = null,
    val canEnter: Boolean = false,
    val disabledReason: String = "",
)

/** One charm radio option inside `#eqselcharm`. */
data class ArmoryCharmOption(
    val value: String,
    val name: String,
    val cpCost: Int = 0,
    val isSelected: Boolean = false,
    val isDisabled: Boolean = false,
    val disabledReason: String = "",
    val requiredMaterials: List<Pair<String, Int>> = emptyList(),
)

/** One pouch radio option inside `#eqselpouch`. */
data class ArmoryPouchOption(
    val value: String,
    val name: String,
    val cpCost: Int = 0,
    val isSelected: Boolean = false,
    val isDisabled: Boolean = false,
    val disabledReason: String = "",
    val requiredMaterials: List<Pair<String, Int>> = emptyList(),
)

/** Parsed Charm Slot editor (`&charmslot=<n>`). */
data class ArmoryCharmEditState(
    val equipId: Long,
    val slotNumber: Int,
    val maxCp: Int = 0,
    val otherSlotsCp: Int = 0,
    val charms: List<ArmoryCharmOption> = emptyList(),
    val pouches: List<ArmoryPouchOption> = emptyList(),
    val formAction: String? = null,
    val hiddenInputs: Map<String, String> = emptyMap(),
)

/** Parsed Stat Fusion donor selection page (`?s=Bazaar&ss=am&screen=statfuse&upgrade_eqid=<id>`). */
data class ArmoryStatFusePage(
    val isLoggedIn: Boolean = true,
    val targetEquipId: Long,
    val targetName: String = "",
    val backUrl: String? = null,
    val formAction: String? = null,
    val hiddenInputs: Map<String, String> = emptyMap(),
    val donors: List<ArmoryEquipRow> = emptyList(),
    val message: String? = null,
)

/** Action button/form available on the single-item Modify screen (e.g. Upgrade, Reforge, Enchant, Stat Fuse). */
data class ArmoryModifyAction(
    val label: String,
    val enabled: Boolean = true,
    val formAction: String? = null,
    val formMethod: String = "post",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val navigateUrl: String? = null,
)

/** Parsed single-item Modify screen (`?s=Bazaar&ss=am&screen=modify&filter=<f>&eqids[]=<id>`). */
data class ArmoryModifyPage(
    val isLoggedIn: Boolean = true,
    val equipId: Long,
    val name: String = "",
    val quality: EquipmentQuality = EquipmentQuality.UNKNOWN,
    val detail: EquipmentDetail? = null,
    val charmPoints: String = "",
    val charmSlots: List<ArmoryCharmSlot> = emptyList(),
    val upgradeTierText: String = "",
    val canUpgrade: Boolean = false,
    val upgradeDisabledReason: String = "",
    val upgradeButtonText: String = "",
    val upgradeFormAction: String? = null,
    val upgradeHiddenInputs: Map<String, String> = emptyMap(),
    val upgradeMaterials: Map<String, Long> = emptyMap(),
    val upgradeMatRows: List<ArmoryUpgradeMatRow> = emptyList(),
    val upgradeCredits: Long = 0L,
    val itemWorldInfo: ArmoryItemWorldInfo? = null,
    val canRepairOnModify: Boolean = false,
    val baseRolls: List<Pair<String, String>> = emptyList(),
    val statFuseUrl: String? = null,
    val extraActions: List<ArmoryModifyAction> = emptyList(),
    val message: String? = null,
)
