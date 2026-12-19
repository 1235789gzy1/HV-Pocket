package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.DynEquipData
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentParser
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.min

/**
 * Parser for all Armory (`?s=Bazaar&ss=am`) screens:
 * - Organize, Modify (list), Repair, Soulbind, Purchase, Sell, Salvage
 * - Single-item Modify (`screen=modify&eqids[]=<id>`)
 *
 * Also implements HV Utils salvage material & value estimation.
 */
@Singleton
class ArmoryParser @Inject constructor(
    private val equipmentParser: EquipmentParser,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseArmoryListPage(
        html: String,
        requestedScreen: ArmoryScreenTab,
        requestedFilter: ArmoryFilter,
        extraDynMap: Map<Long, DynEquipData> = emptyMap(),
    ): ArmoryListPage {
        val doc = Jsoup.parse(html)
        if (isLoginPage(doc, html)) {
            return ArmoryListPage(isLoggedIn = false, screen = requestedScreen, filter = requestedFilter)
        }

        val dynMap = equipmentParser.parseDynEquipMap(html) + extraDynMap
        val itemDataMap = parseItemDataMap(html) // itemId -> (name, stock)
        val eqItemsMap = parseEqItemsMap(html, itemDataMap) // equipId -> (credits, materials)

        // Active screen from #armory_left .armory_cur
        val activeScreen = doc.selectFirst("#armory_left a:has(.armory_cur)")?.attr("href")
            ?.let { SCREEN_PARAM_REGEX.find(it)?.groupValues?.get(1) }
            ?.let { ArmoryScreenTab.fromParam(it) }
            ?: requestedScreen

        // Available & active filters from #filterbar
        val availableFilters = mutableListOf<ArmoryFilter>()
        var activeFilter = requestedFilter
        doc.select("#filterbar a").forEach { a ->
            val href = a.attr("href")
            val param = FILTER_PARAM_REGEX.find(href)?.groupValues?.get(1) ?: return@forEach
            val filter = ArmoryFilter.entries.firstOrNull { it.filterParam.equals(param, ignoreCase = true) }
                ?: return@forEach
            availableFilters += filter
            if (a.selectFirst(".cfbs") != null) {
                activeFilter = filter
            }
        }

        // Parse #equipform metadata
        val form = doc.selectFirst("#equipform")
        val formMethod = form?.attr("method")?.lowercase()?.ifBlank { "post" } ?: "post"
        val formAction = form?.attr("action")?.takeIf { it.isNotBlank() }
        val hiddenInputs = linkedMapOf<String, String>()
        form?.select("input[type=hidden][name]")?.forEach { input ->
            hiddenInputs[input.attr("name")] = input.attr("value")
        }
        val submitLabel = form?.selectFirst("#equipsubmit")?.let { btn ->
            btn.attr("value").ifBlank { btn.text().trim() }
        }.orEmpty()

        val hasSellSalvage = form?.selectFirst("input[name=sell_salvage], #sell_salvage") != null ||
            doc.selectFirst("#equipaction")?.text()?.contains("Sell Salvaged Equipment", ignoreCase = true) == true
        val hasReplaceCharms = form?.selectFirst("input[name=replace_charms], #replace_charms") != null

        // Parse capacities & balance from #equipblurb
        var invUsed: Int? = null
        var invMax: Int? = null
        var storeUsed: Int? = null
        var storeMax: Int? = null
        var creditBalance: Long? = null
        doc.select("#equipblurb tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size >= 4) {
                val label = tds[0].text().trim()
                val cur = tds[1].text().replace(",", "").trim().toIntOrNull()
                val max = tds[3].text().replace(",", "").trim().toIntOrNull()
                when {
                    label.contains("Inventory Capacity", ignoreCase = true) -> {
                        invUsed = cur; invMax = max
                    }
                    label.contains("Storage Capacity", ignoreCase = true) -> {
                        storeUsed = cur; storeMax = max
                    }
                }
            }
        }
        doc.selectFirst("#equipblurb")?.text()?.let { blurb ->
            BALANCE_REGEX.find(blurb)?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()?.let {
                creditBalance = it
            }
        }

        // Parse #equiplist rows
        val items = mutableListOf<ArmoryEquipRow>()
        var currentGroup = ""
        doc.select("#equiplist tr").forEach { tr ->
            if (tr.hasClass("eqtplabel")) {
                currentGroup = tr.text().trim()
                return@forEach
            }
            if (tr.hasClass("eqselall") || tr.select("th").isNotEmpty()) return@forEach

            val equipId = equipmentParser.extractEquipIdFromRow(tr) ?: return@forEach
            val tds = tr.select("td")
            val firstTd = tds.firstOrNull() ?: return@forEach
            val labelEl = firstTd.selectFirst("label") ?: firstTd
            val rawText = labelEl.text().trim()
            val flags = equipmentParser.parseStatusIcons(rawText)
            val cleanName = equipmentParser.stripStatusIcons(rawText)

            val checkbox = tr.selectFirst("input[type=checkbox]")
            val checkboxName = checkbox?.attr("name")?.takeIf { it.isNotBlank() } ?: "eqids[]"
            val checkboxValue = checkbox?.attr("value")?.takeIf { it.isNotBlank() } ?: equipId.toString()
            val isDisabled = checkbox?.hasAttr("disabled") == true || tr.hasAttr("data-eqprotect")

            val extraCol = tds.getOrNull(1)?.text()?.trim().orEmpty()
            val parsedPriceFromCol = PRICE_COL_REGEX.find(extraCol)?.groupValues?.get(1)
                ?.replace(",", "")?.toLongOrNull()

            val dyn = dynMap[equipId]
            val finalName = dyn?.title?.takeIf { it.isNotBlank() } ?: cleanName
            val quality = if (dyn != null && dyn.qualityGrade > 0) {
                EquipmentQuality.fromGrade(dyn.qualityGrade)
            } else {
                EquipmentQuality.fromName(finalName)
            }

            val inlineDetail = dyn?.detailHtml?.takeIf { it.isNotBlank() }?.let { detailHtml ->
                equipmentParser.parseDetailFragment(
                    detailHtml = detailHtml,
                    equipId = equipId,
                    equipKey = dyn.key,
                    name = finalName,
                    quality = quality,
                )
            }

            val eqItemInfo = eqItemsMap[equipId]
            val credits = eqItemInfo?.credits ?: parsedPriceFromCol
            val materials = eqItemInfo?.materials ?: emptyMap()

            items += ArmoryEquipRow(
                equipId = equipId,
                equipKey = dyn?.key,
                name = finalName,
                groupLabel = currentGroup,
                quality = quality,
                isEquipped = flags.equipped,
                isLocked = flags.locked,
                isProtected = flags.protected,
                isPinned = flags.pinned,
                isStored = flags.stored,
                isCheckboxDisabled = isDisabled,
                extraColumnText = extraCol,
                credits = credits,
                materials = materials,
                checkboxName = checkboxName,
                checkboxValue = checkboxValue,
                inlineDetail = inlineDetail,
            )
        }

        val itemStock = itemDataMap.values.associate { it.name to it.stock }
        val message = extractMessageText(doc)

        return ArmoryListPage(
            isLoggedIn = true,
            screen = activeScreen,
            filter = activeFilter,
            availableFilters = availableFilters,
            formMethod = formMethod,
            formAction = formAction,
            hiddenInputs = hiddenInputs,
            submitLabel = submitLabel,
            inventoryUsed = invUsed,
            inventoryMax = invMax,
            storageUsed = storeUsed,
            storageMax = storeMax,
            creditBalance = creditBalance,
            hasSellSalvageOption = hasSellSalvage,
            hasReplaceCharmsOption = hasReplaceCharms,
            itemStock = itemStock,
            items = items,
            message = message,
        )
    }

    /** Parse single-item Modify page (`?s=Bazaar&ss=am&screen=modify&filter=<f>&eqids[]=<id>`). */
    fun parseModifyPage(html: String, equipId: Long): ArmoryModifyPage {
        val doc = Jsoup.parse(html)
        if (isLoginPage(doc, html)) {
            return ArmoryModifyPage(isLoggedIn = false, equipId = equipId)
        }

        val name = doc.selectFirst("#equipinfo .showequip a")?.text()?.trim()
            ?: doc.selectFirst("#equipinfo .showequip > div")?.text()?.trim().orEmpty()
        val quality = EquipmentQuality.fromName(name)

        val detail: EquipmentDetail? = doc.selectFirst("#eqstats .eq, #equipinfo .eq")?.let { eqEl ->
            equipmentParser.parseEqElement(
                eqEl = eqEl,
                equipId = equipId,
                equipKey = null,
                name = name,
                quality = quality,
            )
        }

        val charmPoints = doc.selectFirst("#cpreadout")?.text()?.trim().orEmpty()
        val charmSlots = doc.select("#charmslots .eqcharm").mapIndexed { idx, el ->
            val onclick = el.attr("onclick")
            val clickUrl = URL_IN_ONCLICK_REGEX.find(onclick)?.groupValues?.get(1)
            val slotNum = CHARMSLOT_PARAM_REGEX.find(onclick)?.groupValues?.get(1)?.toIntOrNull() ?: (idx + 1)
            val charmName = el.selectFirst("table th")?.text()?.trim()?.takeIf { it.isNotBlank() }
            val tds = el.select("table td")
            val condition = tds.getOrNull(0)?.text()?.trim()?.takeIf { it.isNotBlank() }
            val pouchTd = tds.getOrNull(1)
            val pouch = pouchTd?.text()?.trim()?.takeIf { it.isNotBlank() }
            val isPouchDamaged = pouchTd?.hasClass("chdmg") == true
            ArmoryCharmSlot(
                slotNumber = slotNum,
                charmName = charmName,
                conditionText = condition,
                pouchName = pouch,
                isPouchDamaged = isPouchDamaged,
                clickUrl = clickUrl,
            )
        }

        // #equpgrade section
        val upgrDiv = doc.selectFirst("#equpgrade")
        val upgradeTierText = upgrDiv?.selectFirst("p")?.text()?.trim().orEmpty()
        val upgrButtons = upgrDiv?.select("button, input[type=submit]").orEmpty()
        val upgradeBtn = upgrButtons.firstOrNull { btn ->
            val onclick = btn.attr("onclick")
            val txt = btn.text().trim().ifBlank { btn.attr("value") }
            onclick.contains("pop_upgrade", ignoreCase = true) ||
                txt.contains("Upgrade", ignoreCase = true) ||
                txt.contains("升级")
        } ?: upgrButtons.firstOrNull()
        val upgradeBtnText = upgradeBtn?.let { it.text().trim().ifBlank { it.attr("value") } }.orEmpty()
        val upgradeDisabledReason = upgradeBtn?.attr("title")?.trim().orEmpty()
        val canUpgrade = upgradeBtn != null && !upgradeBtn.hasAttr("disabled")
        val upgradeForm = upgrDiv?.selectFirst("form") ?: upgrDiv?.closest("form") ?: doc.selectFirst("#equipform")
        val upgradeFormAction = upgradeForm?.attr("action")?.takeIf { it.isNotBlank() }
        val upgradeHiddenInputs = linkedMapOf<String, String>()
        upgradeForm?.select("input[type=hidden][name]")?.forEach { input ->
            upgradeHiddenInputs[input.attr("name")] = input.attr("value")
        }
        // HV's pop_upgrade() dynamically injects <button type="submit" name="action" value="upgrade">
        upgradeHiddenInputs["action"] = "upgrade"

        // #upgrmats material & stock & credit table (col0=count, col1=name, col2=(stock))
        val upgradeMaterials = linkedMapOf<String, Long>()
        val upgradeMatRows = mutableListOf<ArmoryUpgradeMatRow>()
        var upgradeCredits = 0L
        doc.select("#upgrmats tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.isEmpty()) return@forEach
            val firstColSpan = tds[0].attr("colspan").toIntOrNull() ?: 1
            if (firstColSpan > 1 || tds.size == 1) {
                val text = tds[0].text()
                CREDITS_REGEX.find(text)?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()?.let {
                    upgradeCredits = it
                }
            } else if (tds.size >= 2) {
                val count = tds[0].text().replace("x", "", ignoreCase = true).replace(",", "").trim().toLongOrNull()
                val matName = tds[1].text().trim()
                val stock = tds.getOrNull(2)?.text()
                    ?.replace("(", "")?.replace(")", "")?.replace(",", "")?.trim()?.toLongOrNull()
                if (count != null && count > 0 && matName.isNotBlank()) {
                    upgradeMaterials[matName] = (upgradeMaterials[matName] ?: 0L) + count
                    upgradeMatRows += ArmoryUpgradeMatRow(name = matName, required = count, stock = stock)
                }
            }
        }

        // Item World button + info_itemworld JSON
        val iwBtn = upgrButtons.firstOrNull { btn ->
            val onclick = btn.attr("onclick")
            val txt = btn.text().trim().ifBlank { btn.attr("value") }
            onclick.contains("armory_itemworld", ignoreCase = true) ||
                txt.contains("Item World", ignoreCase = true) ||
                txt.contains("道具界")
        }
        val itemWorldInfo = parseItemWorldInfo(html, iwBtn)

        // Damaged equipment/pouch repair support on Modify screen
        val canRepairOnModify = html.contains("function armory_repair()", ignoreCase = true) ||
            doc.selectFirst("button[onclick*=armory_repair]") != null

        // #eqbaserolls table + Fuse button
        val baseRolls = doc.select("#eqbaserolls table tr").mapNotNull { tr ->
            val tds = tr.select("td")
            if (tds.size >= 2) {
                tds[0].text().trim().removeSuffix(":") to tds[1].text().trim()
            } else null
        }
        val statFuseUrl = doc.selectFirst("#eqbaserolls button")?.attr("onclick")?.let { onclick ->
            URL_IN_ONCLICK_REGEX.find(onclick)?.groupValues?.get(1)
        }

        // Any other standalone forms in #equipmodify_middle
        val extraActions = mutableListOf<ArmoryModifyAction>()
        doc.select("#equipmodify_middle form").forEach { form ->
            if (form == upgradeForm) return@forEach
            val btn = form.selectFirst("button[type=submit], input[type=submit], button") ?: return@forEach
            val label = btn.text().trim().ifBlank { btn.attr("value") }
            if (label.isBlank()) return@forEach
            val inputs = linkedMapOf<String, String>()
            form.select("input[type=hidden][name]").forEach { inputs[it.attr("name")] = it.attr("value") }
            btn.attr("name").takeIf { it.isNotBlank() }?.let { inputs[it] = btn.attr("value") }
            extraActions += ArmoryModifyAction(
                label = label,
                enabled = !btn.hasAttr("disabled"),
                formAction = form.attr("action").takeIf { it.isNotBlank() },
                formMethod = form.attr("method").lowercase().ifBlank { "post" },
                hiddenInputs = inputs,
            )
        }

        val message = extractMessageText(doc)

        return ArmoryModifyPage(
            isLoggedIn = true,
            equipId = equipId,
            name = name,
            quality = quality,
            detail = detail,
            charmPoints = charmPoints,
            charmSlots = charmSlots,
            upgradeTierText = upgradeTierText,
            canUpgrade = canUpgrade,
            upgradeDisabledReason = upgradeDisabledReason,
            upgradeButtonText = upgradeBtnText,
            upgradeFormAction = upgradeFormAction,
            upgradeHiddenInputs = upgradeHiddenInputs,
            upgradeMaterials = upgradeMaterials,
            upgradeMatRows = upgradeMatRows,
            upgradeCredits = upgradeCredits,
            itemWorldInfo = itemWorldInfo,
            canRepairOnModify = canRepairOnModify,
            baseRolls = baseRolls,
            statFuseUrl = statFuseUrl,
            extraActions = extraActions,
            message = message,
        )
    }

    /** Parse Charm Slot editor (`?s=Bazaar&ss=am&screen=modify&filter=<f>&eqids[]=<id>&charmslot=<n>`). */
    fun parseCharmEditPage(html: String, equipId: Long, slotNumber: Int): ArmoryCharmEditState {
        val doc = Jsoup.parse(html)
        val form = doc.selectFirst("#equipform")
        val hidden = linkedMapOf<String, String>()
        form?.select("input[type=hidden][name]")?.forEach { input ->
            hidden[input.attr("name")] = input.attr("value")
        }

        val maxCp = Regex("""const\s+max_cp\s*=\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val otherCp = Regex("""let\s+exl_cp\s*=\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val charmMatsMap = parseCharmMaterialsJson(html, "charm_mats")
        val pouchMatsMap = parseCharmMaterialsJson(html, "pouch_mats")

        val charms = doc.select("#eqselcharm tr").mapNotNull { tr ->
            val inp = tr.selectFirst("input[name=charmtype]") ?: return@mapNotNull null
            val value = inp.attr("value")
            val name = inp.attr("data-name").ifBlank { tr.selectFirst("label")?.text()?.trim().orEmpty() }
            val cp = inp.attr("data-cp").toIntOrNull() ?: 0
            val disabledReason = inp.attr("data-disabled").ifBlank { tr.attr("title") }.trim()
            val isDisabled = tr.attr("data-disabled") == "1" || inp.hasAttr("disabled") || disabledReason.isNotBlank()
            ArmoryCharmOption(
                value = value,
                name = if (value == "0") "No Charm" else name,
                cpCost = cp,
                isSelected = inp.hasAttr("checked"),
                isDisabled = isDisabled,
                disabledReason = disabledReason,
                requiredMaterials = charmMatsMap[value].orEmpty(),
            )
        }

        val pouches = doc.select("#eqselpouch tr").mapNotNull { tr ->
            val inp = tr.selectFirst("input[name=pouchtype]") ?: return@mapNotNull null
            val value = inp.attr("value")
            val name = inp.attr("data-name").ifBlank { tr.selectFirst("label")?.text()?.trim().orEmpty() }
            val cp = inp.attr("data-cp").toIntOrNull() ?: 0
            val disabledReason = inp.attr("data-disabled").ifBlank { tr.attr("title") }.trim()
            val isDisabled = tr.attr("data-disabled") == "1" || inp.hasAttr("disabled") || disabledReason.isNotBlank()
            ArmoryPouchOption(
                value = value,
                name = name,
                cpCost = cp,
                isSelected = inp.hasAttr("checked"),
                isDisabled = isDisabled,
                disabledReason = disabledReason,
                requiredMaterials = pouchMatsMap[value].orEmpty(),
            )
        }

        return ArmoryCharmEditState(
            equipId = equipId,
            slotNumber = slotNumber,
            maxCp = maxCp,
            otherSlotsCp = otherCp,
            charms = charms,
            pouches = pouches,
            formAction = form?.attr("action")?.takeIf { it.isNotBlank() },
            hiddenInputs = hidden,
        )
    }

    /** 解析 `let charm_mats = {...};` 或 `let pouch_mats = {...};` 为 `optionValue -> List<(itemName, count)>`。 */
    private fun parseCharmMaterialsJson(html: String, varName: String): Map<String, List<Pair<String, Int>>> {
        val raw = Regex("""(?:let|var|const)\s+$varName\s*=\s*(\{[\s\S]*?\})\s*;""").find(html)
            ?.groupValues?.getOrNull(1) ?: return emptyMap()
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
        val result = linkedMapOf<String, List<Pair<String, Int>>>()
        obj.forEach { (optionKey, elem) ->
            val matsObj = runCatching { elem.jsonObject }.getOrNull() ?: return@forEach
            val list = matsObj.values.mapNotNull { matEl ->
                val m = runCatching { matEl.jsonObject }.getOrNull() ?: return@mapNotNull null
                val name = (m["n"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val count = (m["c"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
                if (name.isNotBlank() && count > 0) name to count else null
            }
            if (list.isNotEmpty()) result[optionKey] = list
        }
        return result
    }

    /** Parse Stat Fusion donor selection page (`?s=Bazaar&ss=am&screen=statfuse&upgrade_eqid=<id>`). */
    fun parseStatFusePage(
        html: String,
        targetEquipId: Long,
        extraDynMap: Map<Long, DynEquipData> = emptyMap(),
    ): ArmoryStatFusePage {
        val listPage = parseArmoryListPage(html, ArmoryScreenTab.MODIFY, ArmoryFilter.NEW, extraDynMap)
        if (!listPage.isLoggedIn) {
            return ArmoryStatFusePage(isLoggedIn = false, targetEquipId = targetEquipId)
        }
        val doc = Jsoup.parse(html)
        val backUrl = doc.selectFirst("#eqback a")?.attr("href")?.takeIf { it.isNotBlank() }
        val targetName = Regex("""const\s+fusename\s*=\s*"([^"]+)"""").find(html)?.groupValues?.getOrNull(1).orEmpty()
        return ArmoryStatFusePage(
            isLoggedIn = true,
            targetEquipId = targetEquipId,
            targetName = targetName,
            backUrl = backUrl,
            formAction = listPage.formAction,
            hiddenInputs = listPage.hiddenInputs,
            donors = listPage.items,
            message = listPage.message,
        )
    }

    private fun parseItemWorldInfo(html: String, iwBtn: org.jsoup.nodes.Element?): ArmoryItemWorldInfo? {
        val raw = equipmentParser.extractJsJsonObject(html, "info_itemworld")
        val obj = raw?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
        if (obj == null && iwBtn == null) return null
        val entryUrl = Regex("""\?s=Battle&ss=iw[^`'"]+""").find(html)?.value?.let {
            "https://hentaiverse.org/$it"
        }
        return ArmoryItemWorldInfo(
            iwLevel = (obj?.get("iwlvl") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
            rounds = (obj?.get("rounds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
            diffName = (obj?.get("diffname") as? JsonPrimitive)?.contentOrNull.orEmpty(),
            monsterLevel = (obj?.get("monsterlevel") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
            reqWorldSeeds = (obj?.get("req_worldseeds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
            hasWorldSeeds = (obj?.get("has_worldseeds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
            entryUrl = entryUrl,
            canEnter = iwBtn != null && !iwBtn.hasAttr("disabled"),
            disabledReason = iwBtn?.attr("title")?.trim().orEmpty(),
        )
    }

    /**
     * HV Utils `$armory.calc.materials` implementation:
     * Estimate salvage materials when exact `eqitems.salvage` data is not present on the current page.
     */
    fun estimateSalvageMaterials(
        row: ArmoryEquipRow,
        filter: ArmoryFilter,
        isPurchasePrice: Boolean = false,
    ): Map<String, Long> {
        if (row.materials.isNotEmpty()) return row.materials

        val q = row.quality.grade
        if (q <= 0) return emptyMap()

        val nameLower = row.name.lowercase()
        val groupLower = row.groupLabel.lowercase()
        val isRare = RARE_KEYWORDS.any { nameLower.contains(it) || groupLower.contains(it) }

        val matType = inferMaterialType(nameLower, groupLower, filter)
        val coreType = inferCoreType(nameLower, groupLower, filter)

        val result = linkedMapOf<String, Long>()
        if (q < 4) {
            val sellPrice = row.credits?.let { if (isPurchasePrice) it / 5.0 else it.toDouble() } ?: 100.0
            val count = min(10L, ceil(sellPrice / 100.0).toLong().coerceAtLeast(1L))
            result["Scrap $matType"] = count
        } else {
            val gradePrefix = when (q) {
                4 -> "Low-Grade "
                5 -> "Mid-Grade "
                else -> "High-Grade "
            }
            val matPlural = if (matType == "Metal") "Metals" else matType
            result["$gradePrefix$matPlural"] = 1L
        }

        if (q >= 7) {
            val corePrefix = if (q == 7) "Legendary " else "Peerless "
            result["$corePrefix$coreType Core"] = if (isRare) 5L else 1L
        }
        if (isRare) {
            result["Energy Cell"] = 1L
        }
        return result
    }

    /** Compute estimated salvage value in Credits using [priceLookup] (from `ItemPriceRepository`). */
    fun estimateSalvageValue(
        row: ArmoryEquipRow,
        filter: ArmoryFilter,
        isPurchasePrice: Boolean,
        priceLookup: (String) -> Double?,
    ): Long {
        val mats = estimateSalvageMaterials(row, filter, isPurchasePrice)
        val matValue = mats.entries.sumOf { (name, count) -> (priceLookup(name) ?: 0.0) * count }
        // On salvage tab, row.credits is the salvage remains credit value
        val remainsCredits = if (row.materials.isNotEmpty()) (row.credits ?: 0L) else 0L
        return matValue.toLong() + remainsCredits
    }

    private fun inferMaterialType(nameLower: String, groupLower: String, filter: ArmoryFilter): String {
        if (nameLower.contains("force shield") || groupLower.contains("force shield")) return "Metal"
        return when (filter) {
            ArmoryFilter.WEAPON_1H, ArmoryFilter.WEAPON_2H, ArmoryFilter.ARMOR_HEAVY -> "Metal"
            ArmoryFilter.WEAPON_STAFF, ArmoryFilter.SHIELD -> "Wood"
            ArmoryFilter.ARMOR_CLOTH -> "Cloth"
            ArmoryFilter.ARMOR_LIGHT -> "Leather"
            else -> when {
                nameLower.contains("staff") || groupLower.contains("staff") -> "Wood"
                nameLower.contains("shield") || nameLower.contains("buckler") -> "Wood"
                nameLower.contains("cotton") || nameLower.contains("phase") || nameLower.contains("gossamer") ||
                    nameLower.contains("robe") || groupLower.contains("cloth") -> "Cloth"
                nameLower.contains("leather") || nameLower.contains("shade") || nameLower.contains("kevlar") ||
                    nameLower.contains("jerkin") || groupLower.contains("light") -> "Leather"
                else -> "Metal"
            }
        }
    }

    private fun inferCoreType(nameLower: String, groupLower: String, filter: ArmoryFilter): String {
        return when (filter) {
            ArmoryFilter.WEAPON_1H, ArmoryFilter.WEAPON_2H -> "Weapon"
            ArmoryFilter.WEAPON_STAFF -> "Staff"
            ArmoryFilter.SHIELD, ArmoryFilter.ARMOR_CLOTH, ArmoryFilter.ARMOR_LIGHT, ArmoryFilter.ARMOR_HEAVY -> "Armor"
            else -> when {
                nameLower.contains("staff") || groupLower.contains("staff") -> "Staff"
                WEAPON_KEYWORDS.any { nameLower.contains(it) || groupLower.contains(it) } -> "Weapon"
                else -> "Armor"
            }
        }
    }

    private data class ItemDataEntry(val name: String, val stock: Long)
    private data class EqItemEntry(val credits: Long?, val materials: Map<String, Long>)

    private fun parseItemDataMap(html: String): Map<String, ItemDataEntry> {
        val raw = equipmentParser.extractJsJsonObject(html, "itemdata") ?: return emptyMap()
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
        val result = linkedMapOf<String, ItemDataEntry>()
        root.forEach { (id, elem) ->
            val obj = elem as? JsonObject ?: return@forEach
            val name = (obj["n"] as? JsonPrimitive)?.contentOrNull ?: return@forEach
            val stock = (obj["c"] as? JsonPrimitive)?.longOrNull ?: 0L
            result[id] = ItemDataEntry(name = name, stock = stock)
        }
        return result
    }

    private fun parseEqItemsMap(
        html: String,
        itemDataMap: Map<String, ItemDataEntry>,
    ): Map<Long, EqItemEntry> {
        val raw = equipmentParser.extractJsJsonObject(html, "eqitems") ?: return emptyMap()
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
        val result = linkedMapOf<Long, EqItemEntry>()
        root.forEach { (idStr, elem) ->
            val id = idStr.toLongOrNull() ?: return@forEach
            val obj = elem as? JsonObject ?: return@forEach
            val credits = (obj["c"] as? JsonPrimitive)?.longOrNull
            val matsObj = obj["m"] as? JsonObject
            val mats = linkedMapOf<String, Long>()
            matsObj?.forEach { (matId, countEl) ->
                val count = (countEl as? JsonPrimitive)?.longOrNull ?: return@forEach
                val matName = itemDataMap[matId]?.name ?: matId
                mats[matName] = count
            }
            result[id] = EqItemEntry(credits = credits, materials = mats)
        }
        return result
    }

    /** 保留 #messagebox 内部的 <br>/<div>/<p> 换行，避免多件批量操作消息黏成一行导致翻译错乱。 */
    private fun extractMessageText(doc: Document): String? {
        val el = doc.selectFirst("#messagebox_outer, #messagebox") ?: return null
        val html = el.html()
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div|li|tr)>""", RegexOption.IGNORE_CASE), "\n")
        val text = Jsoup.parse(html).wholeText()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        return text.takeIf { it.isNotBlank() }
    }

    private fun isLoginPage(doc: Document, html: String): Boolean {
        if (doc.selectFirst("form[action*=login], input[name=UserName], input[name=PassWord]") != null) {
            return true
        }
        return html.contains("You are not logged in", ignoreCase = true)
    }

    companion object {
        private val SCREEN_PARAM_REGEX = Regex("""screen=([a-zA-Z0-9_]+)""")
        private val FILTER_PARAM_REGEX = Regex("""filter=([a-zA-Z0-9_]+)""")
        private val CHARMSLOT_PARAM_REGEX = Regex("""charmslot=(\d+)""")
        private val URL_IN_ONCLICK_REGEX = Regex("""document\.location\s*=\s*['"]([^'"]+)['"]""")
        private val PRICE_COL_REGEX = Regex("""([0-9,]+)\s*C\b""")
        private val BALANCE_REGEX = Regex("""Current Balance:\s*([0-9,]+)\s*Credits""", RegexOption.IGNORE_CASE)
        private val CREDITS_REGEX = Regex("""([0-9,]+)\s*Credits""", RegexOption.IGNORE_CASE)
        private val RARE_KEYWORDS = listOf("force shield", "phase", "shade", "power", "reactive")
        private val WEAPON_KEYWORDS = listOf(
            "sword", "dagger", "axe", "club", "rapier", "wakizashi", "katana",
            "estoc", "longsword", "mace", "scimitar", "blade", "halberd", "spear",
        )
    }
}
