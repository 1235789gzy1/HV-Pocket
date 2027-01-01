package com.hv.pocket.feature.character.domain

import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.i18n.AbilityDictZh
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.AbilityEntry
import com.hv.pocket.feature.character.data.AbilitySlotEntry
import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterSubPagesParser
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquippedAbilitiesCache
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.ActiveArmorSet
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.ActiveWeaponStyle
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.GearAbilityConsistencyReport
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.MismatchKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 智能槽位技能切换协调器。
 *
 * 全流程严格锁定单一世界（主世界或异世界，所有 GET/POST 均通过 `getInWorld` / `postFormEntriesInWorld` 定向发送），
 * 并且 **绝不消耗技能点（不调用 unlock_ability / reset_ability / reset_all）**：
 * 1. 检查当前世界游戏设置（?s=Character&ss=se），若未开启「独立技能配置 (eqs_ability)」则自动开启并保留其余全部设置；
 * 2. 读取目标护甲/武器分支中已解锁（currentTier > 0）的技能；
 * 3. 将原始技能栏中与当前装备兼容的技能迁移到当前套装槽位；
 * 4. 仅使用已解锁的目标分支同色技能替换失效槽位；若目标分支尚未解锁，则自动跳过并明确提示，不强行卸下或加点。
 */
@Singleton
class SmartAbilitySwitchCoordinator @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val equipmentParser: EquipmentParser,
    private val equippedAbilitiesCache: EquippedAbilitiesCache,
) {

    data class SmartAbilityProgress(
        val isIsekai: Boolean,
        val activeSet: Int,
        val stepIndex: Int,
        val totalSteps: Int,
        val titleZh: String,
        val titleEn: String,
        val detailZh: String = "",
        val detailEn: String = "",
    )

    data class ReplacedAbilityPair(
        val fromEn: String,
        val fromZh: String,
        val toEn: String,
        val toZh: String,
    )

    data class SkippedAbilityItem(
        val abilityEn: String,
        val abilityZh: String,
        val targetCategoryEn: String,
        val targetCategoryZh: String,
    )

    data class SmartAbilitySwitchResult(
        val success: Boolean,
        val isIsekai: Boolean,
        val activeSet: Int,
        val enabledIndependentSetting: Boolean = false,
        val alreadyIndependentSetting: Boolean = false,
        val migratedCount: Int = 0,
        val replacedPairs: List<ReplacedAbilityPair> = emptyList(),
        val skippedNotUnlocked: List<SkippedAbilityItem> = emptyList(),
        val updatedReport: GearAbilityConsistencyReport? = null,
        val errorMessage: String? = null,
    )

    data class CrossSetSyncMeta(
        val isIsekai: Boolean = false,
        val eqsAbilityEnabled: Boolean = false,
        val activeSet: Int = 1,
        val availableSets: List<Int> = emptyList(),
    ) {
        val otherSets: List<Int> get() = availableSets.filter { it != activeSet }
        val canSyncOtherSets: Boolean get() = eqsAbilityEnabled && otherSets.isNotEmpty()
    }

    data class TargetSetSyncOutcome(
        val targetSet: Int,
        val updatedCount: Int,
        val clearedCount: Int,
        val skippedNoSpaceCount: Int,
        val preservedProtectedCount: Int,
    )

    data class CrossSetSyncResult(
        val success: Boolean,
        val isIsekai: Boolean,
        val sourceSet: Int,
        val outcomes: List<TargetSetSyncOutcome> = emptyList(),
        val restoredSourceSet: Boolean = true,
        val errorMessage: String? = null,
    )

    suspend fun currentIsIsekai(): Boolean =
        runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)

    /** 静默读取当前世界的独立技能开关与可用套装列表（用于技能页展示常驻同步按钮与智能弹窗）。 */
    suspend fun loadCrossSetSyncMeta(): CrossSetSyncMeta? {
        val lockedIsIsekai = currentIsIsekai()
        val settingsRes = runCatching { httpClient.getInWorld(SETTINGS_URL, lockedIsIsekai) }.getOrNull()
            ?: return null
        if (!settingsRes.isSuccess) return null
        val settingsPage = withContext(Dispatchers.Default) { parser.parseSettings(settingsRes.body) }
        if (!settingsPage.isLoggedIn) return null
        if (!settingsPage.eqsAbility) {
            return CrossSetSyncMeta(
                isIsekai = lockedIsIsekai,
                eqsAbilityEnabled = false,
            )
        }
        val eqRes = runCatching { httpClient.getInWorld(EQUIP_URL, lockedIsIsekai) }.getOrNull()
            ?: return null
        if (!eqRes.isSuccess) return null
        val eqPage = withContext(Dispatchers.Default) {
            equipmentParser.parseEquipmentPage(eqRes.body, emptyMap())
        }
        if (!eqPage.isLoggedIn) return null
        return CrossSetSyncMeta(
            isIsekai = lockedIsIsekai,
            eqsAbilityEnabled = true,
            activeSet = eqPage.activeSet,
            availableSets = eqPage.sets.map { it.setNumber }.distinct().sorted(),
        )
    }

    /** 判断某技能是否属于「护甲精通」或「武器精通」——修改此类技能时不应弹窗提醒同步通用技能。 */
    fun isArmorOrWeaponAbility(abilityNameEn: String): Boolean {
        val cat = GearAbilityConsistencyChecker.resolveAbilityCategoryEn(abilityNameEn) ?: return false
        return GearAbilityConsistencyChecker.isArmorCategory(cat) || GearAbilityConsistencyChecker.isWeaponCategory(cat)
    }

    /**
     * 一键将当前套装的通用技能同步到选定的其他装备套装：
     * - 全程锁定单一世界（主/异世界隔离）；
     * - 严格保护目标套装中已装备的护甲/武器精通技能，绝不覆盖，绝不消耗技能点；
     * - 无论成功与否，`finally` 块自动切回原装备套装。
     */
    suspend fun syncGeneralAbilitiesToOtherSets(
        sourceSlots: List<AbilitySlotEntry>,
        sourceSet: Int,
        targetSets: List<Int>,
        lockedIsIsekai: Boolean,
        skipArmorAbilities: Boolean = true,
        skipWeaponAbilities: Boolean = true,
        onProgress: (SmartAbilityProgress) -> Unit,
    ): CrossSetSyncResult {
        val validTargets = targetSets.filter { it != sourceSet }.distinct()
        if (validTargets.isEmpty()) {
            return CrossSetSyncResult(
                success = false,
                isIsekai = lockedIsIsekai,
                sourceSet = sourceSet,
                errorMessage = "未选择可同步的目标套装",
            )
        }

        val totalSteps = validTargets.size + 2
        fun emit(step: Int, titleZh: String, titleEn: String, detailZh: String = "", detailEn: String = "") {
            onProgress(
                SmartAbilityProgress(
                    isIsekai = lockedIsIsekai,
                    activeSet = sourceSet,
                    stepIndex = step,
                    totalSteps = totalSteps,
                    titleZh = titleZh,
                    titleEn = titleEn,
                    detailZh = detailZh,
                    detailEn = detailEn,
                ),
            )
        }

        fun isProtectedName(nameEn: String): Boolean {
            if (nameEn.isBlank()) return false
            val cat = GearAbilityConsistencyChecker.resolveAbilityCategoryEn(nameEn) ?: return false
            return (skipArmorAbilities && GearAbilityConsistencyChecker.isArmorCategory(cat)) ||
                (skipWeaponAbilities && GearAbilityConsistencyChecker.isWeaponCategory(cat))
        }

        emit(
            1,
            titleZh = "正在读取当前世界套装信息…",
            titleEn = "Loading equipment sets…",
            detailZh = "锁定${worldLabelZh(lockedIsIsekai)} · 来源 SET $sourceSet",
            detailEn = "Locked to ${worldLabelEn(lockedIsIsekai)} · From SET $sourceSet",
        )

        val eqRes = httpClient.getInWorld(EQUIP_URL, lockedIsIsekai)
        if (!eqRes.isSuccess) {
            return CrossSetSyncResult(
                success = false,
                isIsekai = lockedIsIsekai,
                sourceSet = sourceSet,
                errorMessage = eqRes.errorMessage ?: "HTTP ${eqRes.statusCode}",
            )
        }
        var latestEqPage = withContext(Dispatchers.Default) {
            equipmentParser.parseEquipmentPage(eqRes.body, emptyMap())
        }
        if (!latestEqPage.isLoggedIn) {
            return CrossSetSyncResult(
                success = false,
                isIsekai = lockedIsIsekai,
                sourceSet = sourceSet,
                errorMessage = "登录状态已失效，请重新登录",
            )
        }

        // 预先拉取一次 ?s=Character&ss=ab（默认展示 General 常规树），
        // 动态收集 HP Tank / MP Tank / SP Tank / Better Health/Mana/Spirit Pots 等服务端真实技能 ID，
        // 避免静态字典缺失导致红槽主技能无法解析而被跳过！
        val dynamicIds = linkedMapOf<String, String>()
        val generalAbRes = httpClient.getInWorld(ABILITIES_URL, lockedIsIsekai)
        if (generalAbRes.isSuccess) {
            val generalAbPage = withContext(Dispatchers.Default) {
                parser.parseAbilities(generalAbRes.body, ABILITIES_URL)
            }
            recordAbilityIds(generalAbPage.abilities, dynamicIds)
        }

        val sourceSyncByType = sourceSlots
            .filter { !it.isLocked && !it.isEmpty && it.name.isNotBlank() && !isProtectedName(it.name) }
            .mapNotNull { slot ->
                val abId = resolveAbilityId(slot, dynamicIds)
                if (abId.isBlank()) null else Triple(slot.slotId, abId, slot)
            }
            .groupBy { it.third.slotType }

        var currentActiveSet = latestEqPage.activeSet
        val outcomes = mutableListOf<TargetSetSyncOutcome>()
        var fatalError: String? = null
        var restoredSource = true

        try {
            validTargets.forEachIndexed { idx, targetSet ->
                val stepNum = idx + 2
                emit(
                    stepNum,
                    titleZh = "正在同步到 SET $targetSet（${idx + 1}/${validTargets.size}）…",
                    titleEn = "Syncing to SET $targetSet (${idx + 1}/${validTargets.size})…",
                    detailZh = "切换套装并同步通用技能，保留目标护甲/武器精通",
                    detailEn = "Switching set & syncing general abilities",
                )

                // 1. 切换到目标套装
                val switchParams = LinkedHashMap(latestEqPage.setFormHiddenInputs)
                switchParams["equip_set"] = targetSet.toString()
                val swRes = httpClient.postFormEntriesInWorld(
                    url = EQUIP_URL,
                    formEntries = switchParams.entries.map { it.key to it.value },
                    isekai = lockedIsIsekai,
                )
                if (!swRes.isSuccess) {
                    fatalError = swRes.errorMessage ?: "HTTP ${swRes.statusCode}"
                    return@forEachIndexed
                }
                latestEqPage = withContext(Dispatchers.Default) {
                    equipmentParser.parseEquipmentPage(swRes.body, emptyMap())
                }
                currentActiveSet = latestEqPage.activeSet

                // 2. 读取目标套装当前技能槽位
                val targetAbRes = httpClient.getInWorld(ABILITIES_URL, lockedIsIsekai)
                if (!targetAbRes.isSuccess) {
                    fatalError = targetAbRes.errorMessage ?: "HTTP ${targetAbRes.statusCode}"
                    return@forEachIndexed
                }
                val targetAbPage = withContext(Dispatchers.Default) {
                    parser.parseAbilities(targetAbRes.body, ABILITIES_URL)
                }
                recordAbilityIds(targetAbPage.abilities, dynamicIds)
                val targetSlots = targetAbPage.slots

                var updatedCount = 0
                var clearedCount = 0
                var skippedNoSpaceCount = 0
                var preservedProtectedCount = 0

                val workingBySlot = linkedMapOf<String, String>()
                targetSlots.forEach { s ->
                    if (!s.isLocked && !s.isEmpty && s.name.isNotBlank()) {
                        val id = resolveAbilityId(s, dynamicIds)
                        if (id.isNotBlank()) workingBySlot[s.slotId] = id
                    }
                }

                // 按槽位颜色（红/绿/蓝/紫）逐组对齐同步
                val allTypes = targetSlots.map { it.slotType }.distinct()
                for (slotType in allTypes) {
                    val unlockedOfType = targetSlots.filter { !it.isLocked && it.slotType == slotType }
                    val protectedSlotIds = unlockedOfType
                        .filter { !it.isEmpty && isProtectedName(it.name) }
                        .map { it.slotId }
                        .toSet()
                    preservedProtectedCount += protectedSlotIds.size

                    val mutableSlots = unlockedOfType.filter { it.slotId !in protectedSlotIds }
                    val desiredList = sourceSyncByType[slotType].orEmpty()
                    val desiredIdSet = desiredList.map { it.second }.toSet()

                    // 先清理目标套装非受保护槽位中「不在源通用列表内」的旧技能（空出槽位避免冲突）
                    for (ms in mutableSlots) {
                        val curId = workingBySlot[ms.slotId]
                        if (curId != null && curId !in desiredIdSet) {
                            val clrRes = httpClient.postFormEntriesInWorld(
                                url = ABILITIES_URL,
                                formEntries = listOf("equip_slot" to ms.slotId, "equip_ability" to "0"),
                                isekai = lockedIsIsekai,
                            )
                            if (clrRes.isSuccess) {
                                workingBySlot.remove(ms.slotId)
                                clearedCount++
                            }
                        }
                    }

                    // 将源套装的通用技能填入目标套装的非受保护槽位（优先同槽位号，冲突则顺延空槽）
                    for ((srcSlotId, abId, _) in desiredList) {
                        if (abId in workingBySlot.values) continue // 已在该套装槽位里，无需重复操作
                        val preferred = mutableSlots.firstOrNull { it.slotId == srcSlotId && !workingBySlot.containsKey(it.slotId) }
                            ?: mutableSlots.firstOrNull { !workingBySlot.containsKey(it.slotId) }
                        if (preferred == null) {
                            skippedNoSpaceCount++
                            continue
                        }
                        val eqAbRes = httpClient.postFormEntriesInWorld(
                            url = ABILITIES_URL,
                            formEntries = listOf("equip_slot" to preferred.slotId, "equip_ability" to abId),
                            isekai = lockedIsIsekai,
                        )
                        if (eqAbRes.isSuccess) {
                            workingBySlot[preferred.slotId] = abId
                            updatedCount++
                        }
                    }
                }

                outcomes += TargetSetSyncOutcome(
                    targetSet = targetSet,
                    updatedCount = updatedCount,
                    clearedCount = clearedCount,
                    skippedNoSpaceCount = skippedNoSpaceCount,
                    preservedProtectedCount = preservedProtectedCount,
                )
            }
        } finally {
            // 无论中途是否发生网络错误，务必切回用户原本所在的套装！
            if (currentActiveSet != sourceSet) {
                emit(
                    totalSteps,
                    titleZh = "正在切回原套装 SET $sourceSet…",
                    titleEn = "Restoring original SET $sourceSet…",
                )
                val restoreParams = LinkedHashMap(latestEqPage.setFormHiddenInputs)
                restoreParams["equip_set"] = sourceSet.toString()
                val restoreRes = runCatching {
                    httpClient.postFormEntriesInWorld(
                        url = EQUIP_URL,
                        formEntries = restoreParams.entries.map { it.key to it.value },
                        isekai = lockedIsIsekai,
                    )
                }.getOrNull()
                restoredSource = restoreRes?.isSuccess == true
            }
        }

        return CrossSetSyncResult(
            success = fatalError == null,
            isIsekai = lockedIsIsekai,
            sourceSet = sourceSet,
            outcomes = outcomes,
            restoredSourceSet = restoredSource,
            errorMessage = fatalError,
        )
    }

    suspend fun execute(
        equipmentPage: CharacterEquipmentPage,
        lockedIsIsekai: Boolean,
        onProgress: (SmartAbilityProgress) -> Unit,
    ): SmartAbilitySwitchResult {
        val activeSet = equipmentPage.activeSet
        val totalSteps = 5

        fun emit(step: Int, titleZh: String, titleEn: String, detailZh: String = "", detailEn: String = "") {
            onProgress(
                SmartAbilityProgress(
                    isIsekai = lockedIsIsekai,
                    activeSet = activeSet,
                    stepIndex = step,
                    totalSteps = totalSteps,
                    titleZh = titleZh,
                    titleEn = titleEn,
                    detailZh = detailZh,
                    detailEn = detailEn,
                ),
            )
        }

        // ── Step 1: 读取修改前的原始技能配置与当前游戏设置 ──
        emit(
            1,
            titleZh = "正在检查设置与原始技能配置…",
            titleEn = "Checking settings & current abilities…",
            detailZh = "锁定${worldLabelZh(lockedIsIsekai)} · SET $activeSet",
            detailEn = "Locked to ${worldLabelEn(lockedIsIsekai)} · SET $activeSet",
        )

        val preAbRes = httpClient.getInWorld(ABILITIES_URL, lockedIsIsekai)
        if (!preAbRes.isSuccess) {
            return SmartAbilitySwitchResult(
                success = false,
                isIsekai = lockedIsIsekai,
                activeSet = activeSet,
                errorMessage = preAbRes.errorMessage ?: "HTTP ${preAbRes.statusCode}",
            )
        }
        val preAbPage = withContext(Dispatchers.Default) {
            parser.parseAbilities(preAbRes.body, ABILITIES_URL)
        }
        if (!preAbPage.isLoggedIn) {
            return SmartAbilitySwitchResult(
                success = false,
                isIsekai = lockedIsIsekai,
                activeSet = activeSet,
                errorMessage = "登录状态已失效，请重新登录",
            )
        }
        val preSlots = preAbPage.slots
        // 动态收集默认 General 常规树（HP/MP/SP Tank、药水加成等）真实服务端 ID
        val dynamicIds = linkedMapOf<String, String>()
        recordAbilityIds(preAbPage.abilities, dynamicIds)

        val settingsRes = httpClient.getInWorld(SETTINGS_URL, lockedIsIsekai)
        if (!settingsRes.isSuccess) {
            return SmartAbilitySwitchResult(
                success = false,
                isIsekai = lockedIsIsekai,
                activeSet = activeSet,
                errorMessage = settingsRes.errorMessage ?: "HTTP ${settingsRes.statusCode}",
            )
        }
        val settingsPage = withContext(Dispatchers.Default) {
            parser.parseSettings(settingsRes.body)
        }
        if (!settingsPage.isLoggedIn) {
            return SmartAbilitySwitchResult(
                success = false,
                isIsekai = lockedIsIsekai,
                activeSet = activeSet,
                errorMessage = "登录状态已失效，请重新登录",
            )
        }

        // ── Step 2: 如未开启「独立技能配置 (eqs_ability)」，自动开启 ──
        var enabledIndependent = false
        val alreadyIndependent = settingsPage.eqsAbility
        if (!alreadyIndependent) {
            emit(
                2,
                titleZh = "正在修改设置：开启「独立技能配置」…",
                titleEn = "Updating settings: enabling Per-Set Abilities…",
                detailZh = "仅勾选 eqs_ability，保留其余全部游戏设置",
                detailEn = "Enabling eqs_ability while preserving all other settings",
            )
            val formParams = LinkedHashMap(settingsPage.rawFormDefaults)
            formParams["eqs_ability"] = formParams["eqs_ability"]?.takeIf { it.isNotBlank() } ?: "on"
            formParams["submit"] = "Apply Changes"
            val saveRes = httpClient.postFormEntriesInWorld(
                url = SETTINGS_URL,
                formEntries = formParams.entries.map { it.key to it.value },
                isekai = lockedIsIsekai,
            )
            if (!saveRes.isSuccess) {
                return SmartAbilitySwitchResult(
                    success = false,
                    isIsekai = lockedIsIsekai,
                    activeSet = activeSet,
                    errorMessage = saveRes.errorMessage ?: "HTTP ${saveRes.statusCode}",
                )
            }
            val savedSettings = withContext(Dispatchers.Default) { parser.parseSettings(saveRes.body) }
            if (!savedSettings.eqsAbility) {
                return SmartAbilitySwitchResult(
                    success = false,
                    isIsekai = lockedIsIsekai,
                    activeSet = activeSet,
                    errorMessage = savedSettings.serverMessage ?: "未能成功开启独立技能配置，请手动检查游戏设置",
                )
            }
            enabledIndependent = true
        } else {
            emit(
                2,
                titleZh = "已开启「独立技能配置」，跳过设置修改",
                titleEn = "Per-Set Abilities already enabled",
            )
        }

        // ── Step 3: 读取当前套装实际技能槽位 + 查询目标分支已解锁技能（绝不消耗技能点） ──
        emit(
            3,
            titleZh = "正在查询已解锁的目标护甲/武器技能…",
            titleEn = "Checking unlocked target armor/weapon abilities…",
            detailZh = "仅读取已点亮技能，不会消耗任何技能点",
            detailEn = "Read-only check; zero AP will be spent",
        )

        val currentAbPage = if (enabledIndependent) {
            val curRes = httpClient.getInWorld(ABILITIES_URL, lockedIsIsekai)
            if (!curRes.isSuccess) {
                return SmartAbilitySwitchResult(
                    success = false,
                    isIsekai = lockedIsIsekai,
                    activeSet = activeSet,
                    enabledIndependentSetting = enabledIndependent,
                    errorMessage = curRes.errorMessage ?: "HTTP ${curRes.statusCode}",
                )
            }
            withContext(Dispatchers.Default) { parser.parseAbilities(curRes.body, ABILITIES_URL) }
        } else {
            preAbPage
        }
        val currentSlots = currentAbPage.slots
        recordAbilityIds(currentAbPage.abilities, dynamicIds)

        val preReport = GearAbilityConsistencyChecker.check(equipmentPage.slots, preSlots)
        val curReport = GearAbilityConsistencyChecker.check(equipmentPage.slots, currentSlots)
        val mismatchedNameSetLower = (preReport.mismatches + curReport.mismatches)
            .map { it.abilityNameEn.lowercase(Locale.ROOT) }
            .toSet()

        val targetCategoriesToFetch = linkedSetOf<String>()
        val allMismatches = preReport.mismatches + curReport.mismatches
        if (allMismatches.any { it.kind == MismatchKind.ARMOR }) {
            preReport.activeArmorSet.requiredCategoryEn?.let { targetCategoriesToFetch += it }
        }
        if (allMismatches.any { it.kind == MismatchKind.WEAPON }) {
            preReport.activeWeaponStyle.requiredCategoryEn?.let { targetCategoriesToFetch += it }
        }

        val unlockedByCategory = linkedMapOf<String, List<AbilityEntry>>()
        for (catEn in targetCategoriesToFetch) {
            val slug = categoryToSlug(catEn) ?: continue
            val treeUrl = "$ABILITIES_URL&tree=$slug"
            val treeRes = httpClient.getInWorld(treeUrl, lockedIsIsekai)
            if (treeRes.isSuccess) {
                val treePage = withContext(Dispatchers.Default) { parser.parseAbilities(treeRes.body, treeUrl) }
                recordAbilityIds(treePage.abilities, dynamicIds)
                unlockedByCategory[catEn] = treePage.abilities.filter { it.currentTier > 0 && it.id.isNotBlank() }
            }
        }

        // 记录当前套装每个槽位里目前装备的技能 ID
        val workingSlotToAbId = linkedMapOf<String, String>()
        val workingSlotToName = linkedMapOf<String, String>()
        currentSlots.forEach { s ->
            if (!s.isLocked && !s.isEmpty && s.name.isNotBlank()) {
                val id = resolveAbilityId(s, dynamicIds)
                if (id.isNotBlank()) workingSlotToAbId[s.slotId] = id
                workingSlotToName[s.slotId] = s.name
            }
        }

        // ── Step 4: 迁移原始技能搭配（仅复制与当前装备兼容的技能） ──
        var migratedCount = 0
        val compatiblePreSlots = preSlots.filter { s ->
            !s.isLocked && !s.isEmpty && s.name.isNotBlank() &&
                s.name.lowercase(Locale.ROOT) !in mismatchedNameSetLower
        }
        val toMigrate = compatiblePreSlots.filter { pre ->
            val abId = resolveAbilityId(pre, dynamicIds)
            abId.isNotBlank() && workingSlotToAbId[pre.slotId] != abId && abId !in workingSlotToAbId.values
        }
        if (toMigrate.isNotEmpty()) {
            toMigrate.forEachIndexed { idx, pre ->
                val abId = resolveAbilityId(pre, dynamicIds)
                emit(
                    4,
                    titleZh = "正在迁移原始技能搭配（${idx + 1}/${toMigrate.size}）…",
                    titleEn = "Migrating compatible abilities (${idx + 1}/${toMigrate.size})…",
                    detailZh = AbilityDictZh.displayName(pre.name, "zh"),
                    detailEn = pre.name,
                )
                val postRes = httpClient.postFormEntriesInWorld(
                    url = ABILITIES_URL,
                    formEntries = listOf("equip_slot" to pre.slotId, "equip_ability" to abId),
                    isekai = lockedIsIsekai,
                )
                if (postRes.isSuccess) {
                    workingSlotToAbId[pre.slotId] = abId
                    workingSlotToName[pre.slotId] = pre.name
                    migratedCount++
                }
            }
        } else {
            emit(
                4,
                titleZh = "原始兼容技能已就位，无需迁移",
                titleEn = "Compatible abilities already in place",
            )
        }

        // ── Step 5: 使用「已解锁」的目标护甲/武器技能替换失效槽位（绝不消耗技能点） ──
        val targetArmorLabelZh = preReport.activeArmorSet.zhLabel
        val targetWeaponLabelZh = preReport.activeWeaponStyle.zhLabel
        val replaceActionTitleZh = when {
            allMismatches.any { it.kind == MismatchKind.ARMOR } && preReport.activeArmorSet != ActiveArmorSet.MIXED_OR_NONE ->
                "正在替换${targetArmorLabelZh}技能…"
            allMismatches.any { it.kind == MismatchKind.WEAPON } && preReport.activeWeaponStyle != ActiveWeaponStyle.NONE ->
                "正在替换${targetWeaponLabelZh}技能…"
            else -> "正在检查失效技能槽位…"
        }
        emit(
            5,
            titleZh = replaceActionTitleZh,
            titleEn = "Replacing mismatched abilities with unlocked ones…",
            detailZh = "仅替换已解锁的目标分支技能，未解锁自动跳过",
            detailEn = "Only unlocked target abilities will be slotted",
        )

        // 汇总所有需要处理的冲突槽位（优先按 preSlots 对应位置保留原有槽位顺序）
        val mismatchByNameLower = (preReport.mismatches + curReport.mismatches)
            .associateBy { it.abilityNameEn.lowercase(Locale.ROOT) }
        val slotsNeedingReplacement = linkedMapOf<String, Pair<AbilitySlotEntry, GearAbilityConsistencyChecker.AbilityMismatchItem>>()
        (preSlots + currentSlots).forEach { s ->
            if (s.isLocked || s.isEmpty || s.name.isBlank()) return@forEach
            val mismatch = mismatchByNameLower[s.name.lowercase(Locale.ROOT)] ?: return@forEach
            if (!slotsNeedingReplacement.containsKey(s.slotId)) {
                slotsNeedingReplacement[s.slotId] = s to mismatch
            }
        }

        val replacedPairs = mutableListOf<ReplacedAbilityPair>()
        val skippedNotUnlocked = mutableListOf<SkippedAbilityItem>()

        for ((slotId, pair) in slotsNeedingReplacement) {
            val (origSlot, mismatch) = pair
            val targetCatEn = when (mismatch.kind) {
                MismatchKind.ARMOR -> preReport.activeArmorSet.requiredCategoryEn
                MismatchKind.WEAPON -> preReport.activeWeaponStyle.requiredCategoryEn
            }
            val targetCatZh = targetCatEn?.let { AbilityDictZh.displayCategory(it, "zh") }
                ?: if (mismatch.kind == MismatchKind.ARMOR) preReport.activeArmorSet.zhLabel else preReport.activeWeaponStyle.zhLabel

            if (targetCatEn == null) {
                skippedNotUnlocked += SkippedAbilityItem(
                    abilityEn = mismatch.abilityNameEn,
                    abilityZh = mismatch.abilityNameZh,
                    targetCategoryEn = mismatch.currentGearEn,
                    targetCategoryZh = targetCatZh,
                )
                continue
            }

            val unlockedPool = unlockedByCategory[targetCatEn].orEmpty()
            val chosen = pickBestUnlockedReplacement(
                origSlot = origSlot,
                candidates = unlockedPool,
                alreadySlottedIds = workingSlotToAbId.values.toSet(),
            )
            if (chosen == null) {
                // 目标分支尚未解锁（或可用技能已全部装完）：绝不消耗技能点，也不强行清空原有技能，仅记录跳过原因
                skippedNotUnlocked += SkippedAbilityItem(
                    abilityEn = mismatch.abilityNameEn,
                    abilityZh = mismatch.abilityNameZh,
                    targetCategoryEn = targetCatEn,
                    targetCategoryZh = targetCatZh,
                )
                continue
            }

            // 如果当前槽位里有旧技能，先卸下该槽位再装入已解锁的新技能（保证 HV 服务端不拒绝覆盖）
            if (!workingSlotToAbId[slotId].isNullOrBlank()) {
                httpClient.postFormEntriesInWorld(
                    url = ABILITIES_URL,
                    formEntries = listOf("equip_slot" to slotId, "equip_ability" to "0"),
                    isekai = lockedIsIsekai,
                )
            }
            val equipRes = httpClient.postFormEntriesInWorld(
                url = ABILITIES_URL,
                formEntries = listOf("equip_slot" to slotId, "equip_ability" to chosen.id),
                isekai = lockedIsIsekai,
            )
            if (equipRes.isSuccess) {
                workingSlotToAbId[slotId] = chosen.id
                workingSlotToName[slotId] = chosen.name
                replacedPairs += ReplacedAbilityPair(
                    fromEn = mismatch.abilityNameEn,
                    fromZh = mismatch.abilityNameZh,
                    toEn = chosen.name,
                    toZh = AbilityDictZh.displayName(chosen.name, "zh"),
                )
            }
        }

        // 若存在「未装备对应护甲/武器技能组（isMissing == true）」，尝试将目标分支已解锁的技能填入空槽位（绝不消耗技能点）
        val missingCategories = allMismatches
            .filter { it.isMissing }
            .distinctBy { it.requiredCategoryEn }
        for (missing in missingCategories) {
            val targetCatEn = missing.requiredCategoryEn
            val unlockedCandidates = unlockedByCategory[targetCatEn].orEmpty()
                .filter { it.currentTier > 0 && it.id.isNotBlank() && it.id !in workingSlotToAbId.values }
                .sortedByDescending { it.currentTier }
            if (unlockedCandidates.isEmpty()) {
                skippedNotUnlocked += SkippedAbilityItem(
                    abilityEn = missing.abilityNameEn,
                    abilityZh = missing.abilityNameZh,
                    targetCategoryEn = targetCatEn,
                    targetCategoryZh = missing.requiredCategoryZh,
                )
                continue
            }
            var filledAny = false
            for (cand in unlockedCandidates) {
                val freeSlot = currentSlots.firstOrNull { s ->
                    !s.isLocked && s.slotType == cand.slotType && !workingSlotToAbId.containsKey(s.slotId)
                } ?: continue
                val eqRes = httpClient.postFormEntriesInWorld(
                    url = ABILITIES_URL,
                    formEntries = listOf("equip_slot" to freeSlot.slotId, "equip_ability" to cand.id),
                    isekai = lockedIsIsekai,
                )
                if (eqRes.isSuccess) {
                    workingSlotToAbId[freeSlot.slotId] = cand.id
                    workingSlotToName[freeSlot.slotId] = cand.name
                    replacedPairs += ReplacedAbilityPair(
                        fromEn = "Empty #${freeSlot.slotId}",
                        fromZh = "空槽 #${freeSlot.slotId}",
                        toEn = cand.name,
                        toZh = AbilityDictZh.displayName(cand.name, "zh"),
                    )
                    filledAny = true
                }
            }
            if (!filledAny) {
                skippedNotUnlocked += SkippedAbilityItem(
                    abilityEn = missing.abilityNameEn,
                    abilityZh = missing.abilityNameZh,
                    targetCategoryEn = targetCatEn,
                    targetCategoryZh = missing.requiredCategoryZh,
                )
            }
        }

        // 最终拉取一次该世界的技能页并刷新缓存
        val finalRes = httpClient.getInWorld(ABILITIES_URL, lockedIsIsekai)
        val finalReport = if (finalRes.isSuccess) {
            val finalPage = withContext(Dispatchers.Default) { parser.parseAbilities(finalRes.body, ABILITIES_URL) }
            equippedAbilitiesCache.updateFromPageInWorld(finalPage, lockedIsIsekai)
            GearAbilityConsistencyChecker.check(equipmentPage.slots, finalPage.slots)
        } else {
            null
        }

        return SmartAbilitySwitchResult(
            success = true,
            isIsekai = lockedIsIsekai,
            activeSet = activeSet,
            enabledIndependentSetting = enabledIndependent,
            alreadyIndependentSetting = alreadyIndependent,
            migratedCount = migratedCount,
            replacedPairs = replacedPairs,
            skippedNotUnlocked = skippedNotUnlocked,
            updatedReport = finalReport,
        )
    }

    internal fun pickBestUnlockedReplacement(
        origSlot: AbilitySlotEntry,
        candidates: List<AbilityEntry>,
        alreadySlottedIds: Set<String>,
    ): AbilityEntry? {
        val eligible = candidates.filter { cand ->
            cand.currentTier > 0 &&
                cand.id.isNotBlank() &&
                cand.slotType == origSlot.slotType &&
                cand.id !in alreadySlottedIds
        }
        if (eligible.isEmpty()) return null

        val origLower = origSlot.name.lowercase(Locale.ROOT)
        fun semanticScore(cand: AbilityEntry): Int {
            val nameLower = cand.name.lowercase(Locale.ROOT)
            var score = cand.currentTier * 10
            // 同类语义优先配对（HP/MP ↔ HP/MP、Damage ↔ Damage、Accuracy ↔ Accuracy、Crit ↔ Crit 等）
            if ((origLower.contains("hp") || origLower.contains("mp")) && (nameLower.contains("hp") || nameLower.contains("mp"))) {
                score += 500
            }
            if (origLower.contains("damage") && nameLower.contains("damage")) score += 500
            if ((origLower.contains("acc") || origLower.contains("accuracy")) && (nameLower.contains("acc") || nameLower.contains("accuracy"))) {
                score += 500
            }
            if (origLower.contains("crit") && nameLower.contains("crit")) score += 500
            if (origLower.contains("speed") && nameLower.contains("speed")) score += 500
            if ((origLower.contains("block") || origLower.contains("parry")) && (nameLower.contains("block") || nameLower.contains("parry"))) {
                score += 500
            }
            return score
        }

        return eligible.maxByOrNull { semanticScore(it) }
    }

    private fun recordAbilityIds(
        abilities: List<AbilityEntry>,
        out: MutableMap<String, String>,
    ) {
        abilities.forEach { ab ->
            if (ab.name.isNotBlank() && ab.id.isNotBlank()) {
                out[ab.name.trim().lowercase(Locale.ROOT)] = ab.id.trim()
            }
        }
    }

    private fun resolveAbilityId(
        slot: AbilitySlotEntry,
        dynamicIds: Map<String, String> = emptyMap(),
    ): String =
        slot.equippedAbilityId.takeIf { it.isNotBlank() }
            ?: dynamicIds[slot.name.trim().lowercase(Locale.ROOT)]?.takeIf { it.isNotBlank() }
            ?: AbilityDictZh.findAbilityId(slot.name).orEmpty()

    private fun categoryToSlug(categoryEn: String): String? = when (categoryEn) {
        "Cloth Armor" -> "cloth"
        "Light Armor" -> "light"
        "Heavy Armor" -> "heavy"
        "One-handed" -> "onehanded"
        "Two-handed" -> "twohanded"
        "Dual-wielding" -> "dualwield"
        "Niten Ichiryuu" -> "niten"
        "Staff" -> "staff"
        else -> null
    }

    companion object {
        private const val EQUIP_URL = "https://hentaiverse.org/?s=Character&ss=eq"
        private const val SETTINGS_URL = "https://hentaiverse.org/?s=Character&ss=se"
        private const val ABILITIES_URL = "https://hentaiverse.org/?s=Character&ss=ab"

        fun worldLabelZh(isIsekai: Boolean): String = if (isIsekai) "异世界" else "主世界"
        fun worldLabelEn(isIsekai: Boolean): String = if (isIsekai) "Isekai" else "Persistent"
    }
}
