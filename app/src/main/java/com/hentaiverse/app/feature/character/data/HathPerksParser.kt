package com.hentaiverse.app.feature.character.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

enum class HathPerkScope {
    HENTAIVERSE,
    GALLERY,
}

data class HathPerkPurchaseForm(
    val actionUrl: String,
    val params: Map<String, String>,
)

data class HathPerkItem(
    val id: String,
    val nameEn: String,
    val descriptionEn: String,
    val scope: HathPerkScope,
    val isObtained: Boolean,
    val costText: String = "",
    val costHath: Long? = null,
    val donationHintEn: String? = null,
    val purchaseForm: HathPerkPurchaseForm? = null,
)

data class HathPerksPage(
    val isLoggedIn: Boolean = true,
    val availableHath: String = "-",
    val availableHathNumeric: Long? = null,
    val perks: List<HathPerkItem> = emptyList(),
    val serverMessage: String? = null,
)

/**
 * 解析 E-Hentai Hath Perks 页面 (`https://e-hentai.org/hathperks.php`)。
 * 兼容每行独立 `<form>` 提交与共享 `<form>` + `onclick` 提交两种服务端结构。
 */
@Singleton
class HathPerksParser @Inject constructor() {

    fun parse(html: String): HathPerksPage {
        if (html.isBlank()) return HathPerksPage(isLoggedIn = false)
        val doc = Jsoup.parse(html, HATH_PERKS_URL)
        val bodyText = doc.text()
        if (
            bodyText.contains("You must be logged in", ignoreCase = true) ||
            doc.selectFirst("form[action*=login], input[name=UserName], input[name=PassWord]") != null
        ) {
            return HathPerksPage(isLoggedIn = false)
        }

        val hathStr = HATH_BALANCE_REGEX.find(bodyText)?.groupValues?.getOrNull(1)?.trim() ?: "-"
        val hathNum = hathStr.replace(",", "").toLongOrNull()
        val serverMessage = extractServerMessage(doc)
        val sharedForm = doc.selectFirst("form#perkform, form[action*=hathperks]")

        val perks = mutableListOf<HathPerkItem>()
        var autoIdx = 1

        doc.select("table tr").forEach { tr ->
            if (tr.select("th").isNotEmpty()) return@forEach
            val tds = tr.select("td")
            if (tds.size < 3) return@forEach

            val name = tds[0].text().trim()
            if (name.isBlank() || name.equals("Description", ignoreCase = true) || name.equals("Name", ignoreCase = true)) {
                return@forEach
            }

            val rawDesc = tds[1].text().trim()
            val donationMatch = DONATION_HINT_REGEX.find(rawDesc)
            val donationHint = donationMatch?.value?.trim()
            val cleanDesc = if (donationMatch != null) {
                rawDesc.replace(donationMatch.value, "").trim()
            } else {
                rawDesc
            }

            val statusCell = tds[2]
            val extraCell = tds.getOrNull(3)
            val statusCombined = listOfNotNull(statusCell.text().trim(), extraCell?.text()?.trim())
                .joinToString(" ")
                .trim()

            val purchaseForm = extractPurchaseForm(tr, statusCell, extraCell, sharedForm)
            val isObtained = purchaseForm == null && (
                statusCombined.contains("Obtained", ignoreCase = true) ||
                    statusCombined.contains("Activated", ignoreCase = true)
                )

            val costMatch = HATH_COST_REGEX.find(statusCombined)
                ?: purchaseForm?.params?.values?.firstNotNullOfOrNull { HATH_COST_REGEX.find(it) }
            val costHath = costMatch?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            val costText = costHath?.let { "$it Hath" }
                ?: statusCombined.takeIf { !isObtained && it.isNotBlank() && !it.equals("Purchase", ignoreCase = true) }.orEmpty()

            val id = purchaseForm?.params?.entries
                ?.firstOrNull { (k, v) ->
                    (k.contains("perk", ignoreCase = true) || k.equals("pid", ignoreCase = true)) && v.isNotBlank()
                }?.value
                ?: "perk_${autoIdx++}_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"

            perks += HathPerkItem(
                id = id,
                nameEn = name,
                descriptionEn = cleanDesc,
                scope = if (HathPerksDictZh.isGalleryPerk(name)) HathPerkScope.GALLERY else HathPerkScope.HENTAIVERSE,
                isObtained = isObtained,
                costText = costText,
                costHath = costHath,
                donationHintEn = donationHint,
                purchaseForm = purchaseForm,
            )
        }

        return HathPerksPage(
            isLoggedIn = true,
            availableHath = hathStr,
            availableHathNumeric = hathNum,
            perks = perks,
            serverMessage = serverMessage,
        )
    }

    private fun extractPurchaseForm(
        tr: Element,
        statusCell: Element,
        extraCell: Element?,
        sharedForm: Element?,
    ): HathPerkPurchaseForm? {
        // 1. 行内独立 <form>
        val rowForm = tr.selectFirst("form")
        if (rowForm != null) {
            val action = rowForm.absUrl("action").takeIf { it.isNotBlank() } ?: HATH_PERKS_URL
            val params = linkedMapOf<String, String>()
            rowForm.select("input[name]").forEach { inp ->
                val type = inp.attr("type").lowercase()
                val name = inp.attr("name").trim()
                if (name.isNotBlank() && (type == "hidden" || type == "submit")) {
                    params[name] = inp.attr("value")
                }
            }
            if (params.isNotEmpty()) {
                return HathPerkPurchaseForm(actionUrl = action, params = params)
            }
        }

        // 2. 按钮 onclick（如 buy_perk('...') / purchase_perk('...') / 设置隐藏表单字段并提交）
        val clickable = listOfNotNull(
            statusCell.selectFirst("input[type=button], input[type=submit], button, a[onclick]"),
            extraCell?.selectFirst("input[type=button], input[type=submit], button, a[onclick]"),
        ).firstOrNull()

        if (clickable != null) {
            val onclick = clickable.attr("onclick")
            val perkId = ONCLICK_PERK_REGEX.find(onclick)?.groupValues?.getOrNull(1)
            val submitName = clickable.attr("name").trim()
            val submitVal = clickable.attr("value").trim()

            if (perkId != null || submitName.isNotBlank()) {
                val action = sharedForm?.absUrl("action")?.takeIf { it.isNotBlank() } ?: HATH_PERKS_URL
                val params = linkedMapOf<String, String>()
                sharedForm?.select("input[type=hidden][name]")?.forEach { inp ->
                    val n = inp.attr("name").trim()
                    if (n.isNotBlank()) params[n] = inp.attr("value")
                }
                if (perkId != null) {
                    val key = params.keys.firstOrNull { it.contains("perk", ignoreCase = true) || it == "pid" } ?: "perk"
                    params[key] = perkId
                }
                if (submitName.isNotBlank()) {
                    params[submitName] = submitVal.ifBlank { "1" }
                }
                if (params.isNotEmpty()) {
                    return HathPerkPurchaseForm(actionUrl = action, params = params)
                }
            }
        }
        return null
    }

    private fun extractServerMessage(doc: Document): String? {
        val candidates = listOfNotNull(
            doc.selectFirst("p.br")?.text()?.trim(),
            doc.selectFirst(".d")?.text()?.trim()?.takeIf {
                it.contains("Activated!", ignoreCase = true) ||
                    it.contains("enough Hath", ignoreCase = true) ||
                    it.contains("purchased", ignoreCase = true)
            },
        )
        return candidates.firstOrNull { it.isNotBlank() }
    }

    companion object {
        const val HATH_PERKS_URL = "https://e-hentai.org/hathperks.php"
        private val HATH_BALANCE_REGEX = Regex("""You\s+currently\s+have\s+([\d,]+)\s+Hath""", RegexOption.IGNORE_CASE)
        private val HATH_COST_REGEX = Regex("""([\d,]+)\s*Hath""", RegexOption.IGNORE_CASE)
        private val DONATION_HINT_REGEX = Regex("""Free\s+with\s+a\s+\$\d+\s+donation\.?""", RegexOption.IGNORE_CASE)
        private val ONCLICK_PERK_REGEX = Regex("""(?:buy|purchase|unlock)_perk\(\s*['"]?([^'")\s,]+)['"]?""", RegexOption.IGNORE_CASE)
    }
}

/**
 * E-Hentai Hath Perks 官方对照汉化词典（覆盖全部图库能力与 HentaiVerse 能力）。
 */
object HathPerksDictZh {

    private val GALLERY_PERK_NAMES = setOf(
        "ads-be-gone",
        "source nexus",
        "multi-page viewer",
        "more thumbs",
        "thumbs up",
        "all thumbs",
        "more pages",
        "lots of pages",
        "too many pages",
        "more favorite notes i",
        "more favorite notes ii",
        "paging enlargement i",
        "paging enlargement ii",
    )

    fun isGalleryPerk(nameEn: String): Boolean =
        nameEn.trim().lowercase() in GALLERY_PERK_NAMES

    private val PERK_NAMES_ZH = mapOf(
        // Gallery Perks
        "ads-be-gone" to "广告不见了",
        "source nexus" to "原始之力",
        "multi-page viewer" to "多页查看器",
        "more thumbs" to "更多缩略图",
        "thumbs up" to "超多缩略图",
        "all thumbs" to "全部缩略图",
        "more pages" to "更多页面",
        "lots of pages" to "超多页面",
        "too many pages" to "全部页面",
        "more favorite notes i" to "更多收藏备注 I",
        "more favorite notes ii" to "更多收藏备注 II",
        "paging enlargement i" to "页面扩大 I",
        "paging enlargement ii" to "页面扩大 II",
        // HentaiVerse Perks
        "postage paid" to "邮费已付",
        "vigorous vitality" to "生机勃勃",
        "effluent ether" to "溢流以太",
        "suffusive spirit" to "心灵坚强",
        "resplendent regeneration" to "辉煌再起",
        "enigma energizer" to "谜之劲量",
        "yakety sax" to "叶克蒂·萨克斯",
        "soul catcher" to "灵魂捕手",
        "extra strength formula" to "特强配方",
        "that's good eatin'" to "这倒是挺好吃的！",
        "coupon clipper" to "食利者",
        "long gone before daylight" to "黎明之前",
        "dark descent" to "黑暗后裔",
        "eminent elementalist" to "元素大师",
        "divine warmage" to "圣战法师",
        "death and decay" to "死亡凋零",
        "evil enchantress" to "邪恶的女巫",
        "force of nature" to "自然之力",
        "manehattan project" to "曼哈顿计划",
        "follower of snowflake" to "雪花的信徒",
        "limit breaker i" to "极限突破 I",
        "limit breaker ii" to "极限突破 II",
        "limit breaker iii" to "极限突破 III",
        "limit breaker iv" to "极限突破 IV",
        "limit breaker v" to "极限突破 V",
        "thinking cap" to "深思",
        "mentats" to "晶算师",
        "learning chip" to "学习晶片",
        "cybernetic implants" to "神经植入物",
        "innate arcana i" to "天赋奥术 I",
        "innate arcana ii" to "天赋奥术 II",
        "innate arcana iii" to "天赋奥术 III",
        "innate arcana iv" to "天赋奥术 IV",
        "innate arcana v" to "天赋奥术 V",
        "crystarium i" to "水晶矿脉 I",
        "crystarium ii" to "水晶矿脉 II",
        "crystarium iii" to "水晶矿脉 III",
        "crystarium iv" to "水晶矿脉 IV",
        "crystarium v" to "水晶矿脉 V",
        "tokenizer i" to "令牌技师 I",
        "tokenizer ii" to "令牌技师 II",
        "tokenizer iii" to "令牌技师 III",
        "hoarder i" to "囤积者 I",
        "hoarder ii" to "囤积者 II",
        "hoarder iii" to "囤积者 III",
        "hoarder iv" to "囤积者 IV",
        "hoarder v" to "囤积者 V",
        "repair bear mk.1" to "修理熊 Mk.1",
        "repair bear mk.2" to "修理熊 Mk.2",
        "repair bear mk.3" to "修理熊 Mk.3",
        "repair bear mk.4" to "修理熊 Mk.4",
        "dæmon duality i" to "双重守护精灵 I",
        "daemon duality i" to "双重守护精灵 I",
        "dæmon duality ii" to "双重守护精灵 II",
        "daemon duality ii" to "双重守护精灵 II",
        "dæmon duality iii" to "双重守护精灵 III",
        "daemon duality iii" to "双重守护精灵 III",
        "dæmon duality iv" to "双重守护精灵 IV",
        "daemon duality iv" to "双重守护精灵 IV",
        "dæmon duality v" to "双重守护精灵 V",
        "daemon duality v" to "双重守护精灵 V",
        "dæmon duality vi" to "双重守护精灵 VI",
        "daemon duality vi" to "双重守护精灵 VI",
        "dæmon duality vii" to "双重守护精灵 VII",
        "daemon duality vii" to "双重守护精灵 VII",
        "dæmon duality viii" to "双重守护精灵 VIII",
        "daemon duality viii" to "双重守护精灵 VIII",
        "dæmon duality ix" to "双重守护精灵 IX",
        "daemon duality ix" to "双重守护精灵 IX",
    )

    private val PERK_DESCS_BY_NAME_ZH = mapOf(
        "ads-be-gone" to "让广告消失。",
        "source nexus" to "解锁 E-Hentai 图库的原始图像功能，这允许您直接浏览大部分图像的原始非重采样版本。",
        "multi-page viewer" to "解锁 E-Hentai 图库的多页查看器功能，这允许您在单个页面上查看图库中的所有图像。",
        "more thumbs" to "将最大缩略图行数增加到 8。",
        "thumbs up" to "将最大缩略图行数增加到 20。",
        "all thumbs" to "将最大缩略图行数增加到 40。",
        "more pages" to "将图像限制变为原来的 2 倍。",
        "lots of pages" to "将图像限制变为原来的 5 倍。",
        "too many pages" to "将图像限制变为原来的 10 倍。",
        "more favorite notes i" to "将收藏备注限制增加到 10000。",
        "more favorite notes ii" to "将收藏备注限制增加到 25000。",
        "paging enlargement i" to "将索引、搜索和种子页面的结果数量变为 50。",
        "paging enlargement ii" to "将索引、搜索和种子页面的结果数量变为 100。",
        "postage paid" to "您使用莫古利邮局可免收邮费和货到付款手续费。",
        "vigorous vitality" to "增加您的基础生命值 10%。",
        "effluent ether" to "增加您的基础魔力值 10%。",
        "suffusive spirit" to "增加您的基础灵力值 10%。",
        "resplendent regeneration" to "增强您战斗中的再生能力 50%。",
        "enigma energizer" to "加倍御谜士的奖励，持续回合数增加至 50 回合。",
        "yakety sax" to "您逃跑时不会被怪物抓到。",
        "soul catcher" to "每天可得到十片免费的灵魂碎片。如果您最近 30 天内还有开启游戏将会自动增加。",
        "extra strength formula" to "快乐药丸会加倍恢复怪物的士气值。",
        "that's good eatin'" to "增加怪物食物的饱足感 20%。",
        "coupon clipper" to "在道具店的所有购物享 10% 折扣。",
        "long gone before daylight" to "每天的第一瓶能量饮料恢复量加倍。",
        "dark descent" to "高等级竞技场掉落的世界种子数量增加 30%。",
        "eminent elementalist" to "您自身的基础元素魔法熟练度的 10% 会增加到有效熟练度里。",
        "divine warmage" to "您自身的基础神圣魔法熟练度的 10% 会增加到有效熟练度里。",
        "death and decay" to "您自身的基础黑暗魔法熟练度的 10% 会增加到有效熟练度里。",
        "evil enchantress" to "您自身的基础减益魔法熟练度的 10% 会增加到有效熟练度里。",
        "force of nature" to "您自身的基础增益魔法熟练度的 10% 会增加到有效熟练度里。",
        "manehattan project" to "大幅提升「友情小马炮」的杀伤力。",
        "follower of snowflake" to "雪花 ─ 专司战利品与收获的女神。宣示您对她不屈不挠的奉献精神。",
        "limit breaker i" to "献给那些相信力量只是一个数字的人。将装备属性融合上限提升至 210。",
        "limit breaker ii" to "进一步提高装备属性融合上限至 220。",
        "limit breaker iii" to "进一步提高装备属性融合上限至 230。",
        "limit breaker iv" to "进一步提高装备属性融合上限至 240。",
        "limit breaker v" to "进一步提高装备属性融合上限至 250。",
        "thinking cap" to "所有取得的经验值提升 25%。为计算方便，此奖励被合并到 HentaiVerse 训练奖励。",
        "mentats" to "提升经验值奖励至 50%。",
        "learning chip" to "提升经验值奖励至 75%。",
        "cybernetic implants" to "提升经验值奖励至 100%。",
        "innate arcana i" to "维持自动施法所需魔力减少 10%。",
        "innate arcana ii" to "维持自动施法所需魔力减少 20%。",
        "innate arcana iii" to "维持自动施法所需魔力减少 30%。",
        "innate arcana iv" to "维持自动施法所需魔力减少 40%。",
        "innate arcana v" to "维持自动施法所需魔力减少 50%。",
        "crystarium i" to "在 HentaiVerse 里每当一只怪物掉落一颗水晶时，您将会再获得一颗水晶作为追加奖励。",
        "crystarium ii" to "进一步提高水晶掉落数量至三倍。",
        "crystarium iii" to "进一步提高水晶掉落数量至五倍。",
        "crystarium iv" to "进一步提高水晶掉落数量至七倍。",
        "crystarium v" to "进一步提高水晶掉落数量至十倍。",
        "tokenizer i" to "打怪的令牌掉落率变成双倍。",
        "tokenizer ii" to "打怪的令牌掉落率变成三倍。",
        "tokenizer iii" to "打怪的令牌掉落率变成四倍。",
        "hoarder i" to "放置于仓库的前 200 件装备不计入您的装备数量限制。",
        "hoarder ii" to "将装备数量限制增加到 400。",
        "hoarder iii" to "将装备数量限制增加到 600。",
        "hoarder iv" to "将装备数量限制增加到 800。",
        "hoarder v" to "将装备数量限制增加到 1000。",
        "repair bear mk.1" to "作为莫古利动力学的最新发明，修理熊会一路跟随您，帮助您随时维护装备，使装备的实际磨损降低一半。对护身符无效。",
        "repair bear mk.2" to "进一步磨练您的修理熊的技巧，使它精于维护您的装备。有效装备耗损程度减少为正常值的 25%。",
        "repair bear mk.3" to "将您的修理熊培训至完全体，让那些烦人的锻造次数（几乎）成为遥远的记忆。有效装备耗损程度减少为正常值的 10%。",
        "repair bear mk.4" to "修理熊科技的顶尖之作，提供实地预防性装备维护的终极方案。装备耗损完全消除，且被击败时的装备耐久度损耗减半。",
        "dæmon duality i" to "提升攻击伤害和魔法伤害各 10%。",
        "daemon duality i" to "提升攻击伤害和魔法伤害各 10%。",
        "dæmon duality ii" to "提升攻击伤害和魔法伤害各 15%。",
        "daemon duality ii" to "提升攻击伤害和魔法伤害各 15%。",
        "dæmon duality iii" to "提升攻击伤害和魔法伤害各 20%。",
        "daemon duality iii" to "提升攻击伤害和魔法伤害各 20%。",
        "dæmon duality iv" to "提升攻击伤害和魔法伤害各 25%。",
        "daemon duality iv" to "提升攻击伤害和魔法伤害各 25%。",
        "dæmon duality v" to "提升攻击伤害和魔法伤害各 30%。",
        "daemon duality v" to "提升攻击伤害和魔法伤害各 30%。",
        "dæmon duality vi" to "提升攻击伤害和魔法伤害各 35%。",
        "daemon duality vi" to "提升攻击伤害和魔法伤害各 35%。",
        "dæmon duality vii" to "提升攻击伤害和魔法伤害各 40%。",
        "daemon duality vii" to "提升攻击伤害和魔法伤害各 40%。",
        "dæmon duality viii" to "提升攻击伤害和魔法伤害各 45%。",
        "daemon duality viii" to "提升攻击伤害和魔法伤害各 45%。",
        "dæmon duality ix" to "提升攻击伤害和魔法伤害各 50%。",
        "daemon duality ix" to "提升攻击伤害和魔法伤害各 50%。",
    )

    fun translateName(nameEn: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return nameEn
        return PERK_NAMES_ZH[nameEn.trim().lowercase()] ?: nameEn
    }

    fun translateDescription(nameEn: String, descriptionEn: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return descriptionEn
        return PERK_DESCS_BY_NAME_ZH[nameEn.trim().lowercase()] ?: descriptionEn
    }

    fun translateDonationHint(hintEn: String?, language: String): String? {
        if (hintEn.isNullOrBlank()) return null
        if (!language.startsWith("zh", ignoreCase = true)) return hintEn
        val amount = Regex("""\$(\d+)""").find(hintEn)?.groupValues?.getOrNull(1)
        return if (amount != null) "捐赠 \$$amount 免费解锁" else hintEn
    }

    fun translateServerMessage(message: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return message
        val trimmed = message.trim()
        if (trimmed.endsWith("Activated!", ignoreCase = true)) {
            val rawName = trimmed.removeSuffix("Activated!").removeSuffix("activated!").trim()
            return "${translateName(rawName, language)} 已激活！"
        }
        return when {
            trimmed.contains("enough Hath", ignoreCase = true) -> "Hath 余额不足，无法购买该能力。"
            else -> trimmed
        }
    }
}
