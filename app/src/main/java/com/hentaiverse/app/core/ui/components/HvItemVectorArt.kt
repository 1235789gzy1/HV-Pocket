package com.hentaiverse.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import java.util.Locale

private val InkStroke = Color(0xFF1E293B)
private val GoldFill = Color(0xFFFACC15)
private val GoldStroke = Color(0xFF854D0E)
private val SilverFill = Color(0xFFCBD5E1)
private val SilverStroke = Color(0xFF475569)

internal enum class ItemArtKind {
    GEM,
    SOUL_STONE,
    CRYSTAL,
    MATERIAL_CLOTH,
    MATERIAL_LEATHER,
    MATERIAL_METAL,
    MATERIAL_WOOD,
    SHARD,
    TECH_CELL,
    TECH_MATRIX,
    TECH_ACTUATOR,
    CATALYST,
    CORE_WEAPON,
    CORE_STAFF,
    CORE_ARMOR,
    MONSTER_FOOD,
    HAPPY_PILLS,
    CHARM_POUCH,
    CHARM,
    BINDING,
    COIN_TOKEN,
    WORLD_SEED,
    TICKET_COUPON,
    OMIKUJI,
    FIGURINE,
    ARTIFACT_RELIC,
    TROPHY_GRENADE,
    TROPHY_VASE,
    TROPHY_FLOWER,
    TROPHY_CLOVER,
    TROPHY_WEAPON,
    TROPHY_HORN,
    TROPHY_GLASSES,
    TROPHY_SHIRT,
    TROPHY_SAPLING,
    TROPHY_BUNNY,
    TROPHY_DOLL,
}

internal data class ItemArtSpec(
    val kind: ItemArtKind,
    val primary: Color,
    val secondary: Color = Color(0xFFFFFFFF),
    val accent: Color = GoldFill,
    /** 0 = 基础/碎料, 1 = 低阶/Lesser, 2 = 中阶, 3 = 高阶/Greater, 4 = 终极/Peerless */
    val tier: Int = 1,
    val rainbow: Boolean = false,
)

/**
 * 将任意 HentaiVerse 物品英文名映射到专属矢量造型与配色方案，覆盖全词典 240+ 物品。
 */
internal fun resolveItemArtSpec(rawName: String): ItemArtSpec? {
    val n = rawName.trim().lowercase(Locale.ROOT)
    if (n.isEmpty()) return null

    // 1. 战斗宝石 & 灵魂石
    when (n) {
        "health gem" -> return ItemArtSpec(ItemArtKind.GEM, Color(0xFF22C55E), Color(0xFFBBF7D0), Color(0xFF15803D))
        "mana gem" -> return ItemArtSpec(ItemArtKind.GEM, Color(0xFF3B82F6), Color(0xFFBFDBFE), Color(0xFF1D4ED8))
        "spirit gem" -> return ItemArtSpec(ItemArtKind.GEM, Color(0xFFEAB308), Color(0xFFFEF08A), Color(0xFFB45309))
        "mystic gem" -> return ItemArtSpec(ItemArtKind.GEM, Color(0xFFA855F7), Color(0xFFF3E8FF), Color(0xFF6B21A8), rainbow = true)
        "soul stone" -> return ItemArtSpec(ItemArtKind.SOUL_STONE, Color(0xFF06B6D4), Color(0xFFCFFAFE), Color(0xFF8B5CF6))
    }

    // 2. 13 种怪物水晶
    if (n.startsWith("crystal of ")) {
        val (p, s, r) = when (n.removePrefix("crystal of ")) {
            "vigor" -> Triple(Color(0xFFEF4444), Color(0xFFFECACA), false)
            "finesse" -> Triple(Color(0xFF10B981), Color(0xFFA7F3D0), false)
            "swiftness" -> Triple(Color(0xFF0EA5E9), Color(0xFFBAE6FD), false)
            "fortitude" -> Triple(Color(0xFFD97706), Color(0xFFFDE68A), false)
            "cunning" -> Triple(Color(0xFF8B5CF6), Color(0xFFDDD6FE), false)
            "knowledge" -> Triple(Color(0xFF6366F1), Color(0xFFC7D2FE), false)
            "flames" -> Triple(Color(0xFFF97316), Color(0xFFFED7AA), false)
            "frost" -> Triple(Color(0xFF38BDF8), Color(0xFFE0F2FE), false)
            "lightning" -> Triple(Color(0xFFEAB308), Color(0xFFFEF9C3), false)
            "tempest" -> Triple(Color(0xFF2DD4BF), Color(0xFFCCFBF1), false)
            "devotion" -> Triple(Color(0xFFFBBF24), Color(0xFFFEF3C7), false)
            "corruption" -> Triple(Color(0xFF7E22CE), Color(0xFFE9D5FF), false)
            "quintessence" -> Triple(Color(0xFFEC4899), Color(0xFFFFFFFF), true)
            else -> Triple(Color(0xFF38BDF8), Color(0xFFE0F2FE), false)
        }
        return ItemArtSpec(ItemArtKind.CRYSTAL, p, s, rainbow = r)
    }

    // 3. 16 种锻造与修复材料（4 材质 × 4 阶：碎料 / 初级 / 中级 / 高级）
    val matTier = when {
        n.startsWith("scrap ") -> 0
        n.startsWith("low-grade ") -> 1
        n.startsWith("mid-grade ") -> 2
        n.startsWith("high-grade ") -> 3
        else -> -1
    }
    if (matTier >= 0) {
        return when {
            n.endsWith("cloth") -> ItemArtSpec(
                ItemArtKind.MATERIAL_CLOTH,
                primary = listOf(Color(0xFF94A3B8), Color(0xFF60A5FA), Color(0xFF3B82F6), Color(0xFF6366F1))[matTier],
                secondary = Color(0xFFDBEAFE),
                tier = matTier,
            )
            n.endsWith("leather") -> ItemArtSpec(
                ItemArtKind.MATERIAL_LEATHER,
                primary = listOf(Color(0xFFA16207), Color(0xFFB45309), Color(0xFF9A3412), Color(0xFF7C2D12))[matTier],
                secondary = Color(0xFFFDE68A),
                tier = matTier,
            )
            n.endsWith("metal") || n.endsWith("metals") -> ItemArtSpec(
                ItemArtKind.MATERIAL_METAL,
                primary = listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFFE2E8F0))[matTier],
                secondary = Color(0xFFFFFFFF),
                tier = matTier,
            )
            n.endsWith("wood") -> ItemArtSpec(
                ItemArtKind.MATERIAL_WOOD,
                primary = listOf(Color(0xFF92400E), Color(0xFFA16207), Color(0xFF854D0E), Color(0xFF713F12))[matTier],
                secondary = Color(0xFFFCD34D),
                tier = matTier,
            )
            else -> null
        }
    }

    // 4. 碎片 & 科技强化件
    when (n) {
        "soul fragment", "soul fragments" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFF22D3EE), Color(0xFFCFFAFE), tier = 2)
        "shade fragment" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFF6B21A8), Color(0xFFD8B4FE), tier = 2)
        "crystallized phazon" -> return ItemArtSpec(ItemArtKind.CRYSTAL, Color(0xFF06B6D4), Color(0xFF67E8F9), tier = 3)
        "voidseeker shard" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFF4F46E5), Color(0xFFC7D2FE), tier = 3)
        "featherweight shard" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFF5EEAD4), Color(0xFFF0FDFA), tier = 2)
        "aether shard" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFF38BDF8), Color(0xFFFEF08A), tier = 3)
        "amnesia shard" -> return ItemArtSpec(ItemArtKind.SHARD, Color(0xFFF472B6), Color(0xFFFCE7F3), tier = 2)
        "energy cell" -> return ItemArtSpec(ItemArtKind.TECH_CELL, Color(0xFF06B6D4), Color(0xFFA5F3FC))
        "defense matrix modulator" -> return ItemArtSpec(ItemArtKind.TECH_MATRIX, Color(0xFF3B82F6), Color(0xFF93C5FD))
        "repurposed actuator" -> return ItemArtSpec(ItemArtKind.TECH_ACTUATOR, Color(0xFFF59E0B), Color(0xFFCBD5E1))
    }

    // 5. 6 阶催化剂（泰拉瑞亚递进式：由浅到浓 + 逐级金环 + 星芒）
    if (n.endsWith(" catalyst")) {
        return when (n.removeSuffix(" catalyst")) {
            "wispy" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFF94A3B8), Color(0xFFE2E8F0), tier = 0)
            "diluted" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFF38BDF8), Color(0xFFBAE6FD), tier = 1)
            "regular" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFF22C55E), Color(0xFFBBF7D0), tier = 2)
            "robust" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFFF59E0B), Color(0xFFFEF08A), tier = 3)
            "vibrant" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFFA855F7), Color(0xFFE9D5FF), tier = 3)
            "coruscating" -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFFEC4899), Color(0xFFFFFFFF), tier = 4, rainbow = true)
            else -> ItemArtSpec(ItemArtKind.CATALYST, Color(0xFF38BDF8), Color(0xFFBAE6FD), tier = 2)
        }
    }

    // 6. 传奇 / 无双核心（武器 / 法杖 / 防具）
    if (n.endsWith(" core")) {
        val isPeerless = n.startsWith("peerless")
        val p = if (isPeerless) Color(0xFFA855F7) else Color(0xFFF59E0B)
        val s = if (isPeerless) Color(0xFFF0ABFC) else Color(0xFFFEF08A)
        val kind = when {
            "staff" in n -> ItemArtKind.CORE_STAFF
            "armor" in n -> ItemArtKind.CORE_ARMOR
            else -> ItemArtKind.CORE_WEAPON
        }
        return ItemArtSpec(kind, p, s, tier = if (isPeerless) 4 else 3, rainbow = isPeerless)
    }

    // 7. 怪物实验室口粮与快乐丸
    when (n) {
        "monster chow" -> return ItemArtSpec(ItemArtKind.MONSTER_FOOD, Color(0xFFA16207), Color(0xFFFDE68A), tier = 1)
        "monster edibles" -> return ItemArtSpec(ItemArtKind.MONSTER_FOOD, Color(0xFFEA580C), Color(0xFFFED7AA), tier = 2)
        "monster cuisine" -> return ItemArtSpec(ItemArtKind.MONSTER_FOOD, Color(0xFFDC2626), Color(0xFFFEF08A), tier = 3)
        "happy pills" -> return ItemArtSpec(ItemArtKind.HAPPY_PILLS, Color(0xFFEC4899), Color(0xFFFDE047))
    }

    // 8. 护符袋 & 护符（Lesser 银框 vs Greater 金框 + 语义配色）
    if (n.contains("pouch")) {
        return when {
            "mithril" in n -> ItemArtSpec(ItemArtKind.CHARM_POUCH, Color(0xFF38BDF8), Color(0xFFE0F2FE), tier = 3)
            "kevlar" in n -> ItemArtSpec(ItemArtKind.CHARM_POUCH, Color(0xFF475569), Color(0xFFCBD5E1), tier = 2)
            "silk" in n -> ItemArtSpec(ItemArtKind.CHARM_POUCH, Color(0xFFA855F7), Color(0xFFF3E8FF), tier = 1)
            else -> ItemArtSpec(ItemArtKind.CHARM_POUCH, Color(0xFFB45309), Color(0xFFFDE68A), tier = 1)
        }
    }
    if (n.endsWith(" charm")) {
        val isGreater = n.startsWith("greater ")
        val color = semanticAccentColor(n)
        return ItemArtSpec(ItemArtKind.CHARM, color, Color(0xFFFFFFFF), tier = if (isGreater) 3 else 1)
    }

    // 9. 40 种粘合剂（Binding of ...）
    if (n.startsWith("binding of ")) {
        val color = semanticAccentColor(n)
        return ItemArtSpec(ItemArtKind.BINDING, color, Color(0xFFFEF3C7), tier = 2)
    }

    // 10. 令牌 / 礼券 / 彩票 / 种子 / 灵签
    when (n) {
        "blood token", "token of blood", "token of bloods" ->
            return ItemArtSpec(ItemArtKind.COIN_TOKEN, Color(0xFFDC2626), Color(0xFFFCA5A5), tier = 3)
        "chaos token", "chaos tokens" ->
            return ItemArtSpec(ItemArtKind.COIN_TOKEN, Color(0xFF7C3AED), Color(0xFFDDD6FE), tier = 3)
        "world seed", "world seeds" ->
            return ItemArtSpec(ItemArtKind.WORLD_SEED, Color(0xFF10B981), Color(0xFFFEF08A), tier = 3)
        "golden lottery ticket", "golden lottery tickets" ->
            return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFFF59E0B), Color(0xFFFEF9C3), tier = 3)
        "bronze coupon" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFFB45309), Color(0xFFFDE68A), tier = 1)
        "silver coupon" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFF94A3B8), Color(0xFFF1F5F9), tier = 2)
        "gold coupon" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFFEAB308), Color(0xFFFEF9C3), tier = 3)
        "platinum coupon" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFF38BDF8), Color(0xFFE0F2FE), tier = 4)
        "festival coupon" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFFEC4899), Color(0xFFFCE7F3), tier = 3, rainbow = true)
        "peerless voucher" -> return ItemArtSpec(ItemArtKind.TICKET_COUPON, Color(0xFF9333EA), Color(0xFFFEF08A), tier = 4)
        "shrine fortune" -> return ItemArtSpec(ItemArtKind.OMIKUJI, Color(0xFFEF4444), Color(0xFFFFFBEB))
    }

    // 11. 27 种小马公仔（按每只小马标志主体色 + 鬃毛色区分）
    if (n.endsWith(" figurine")) {
        val (coat, mane) = ponyColors(n)
        return ItemArtSpec(ItemArtKind.FIGURINE, coat, mane)
    }

    // 12. 奖杯 & 圣遗物
    return when (n) {
        "precursor artifact" -> ItemArtSpec(ItemArtKind.ARTIFACT_RELIC, Color(0xFF06B6D4), Color(0xFFFEF08A), tier = 3)
        "holy hand grenade of antioch" -> ItemArtSpec(ItemArtKind.TROPHY_GRENADE, Color(0xFFF59E0B), Color(0xFFFEF08A))
        "priceless ming vase" -> ItemArtSpec(ItemArtKind.TROPHY_VASE, Color(0xFFF8FAFC), Color(0xFF2563EB))
        "mithra's flower" -> ItemArtSpec(ItemArtKind.TROPHY_FLOWER, Color(0xFFEC4899), Color(0xFFFEF08A))
        "seven-leafed clover" -> ItemArtSpec(ItemArtKind.TROPHY_CLOVER, Color(0xFF22C55E), Color(0xFFBBF7D0))
        "bfg9000", "shark-mounted laser" -> ItemArtSpec(ItemArtKind.TROPHY_WEAPON, Color(0xFF475569), Color(0xFF4ADE80))
        "unicorn horn" -> ItemArtSpec(ItemArtKind.TROPHY_HORN, Color(0xFFF8FAFC), Color(0xFFF0ABFC))
        "broken glasses" -> ItemArtSpec(ItemArtKind.TROPHY_GLASSES, Color(0xFF334155), Color(0xFFBAE6FD))
        "black t-shirt" -> ItemArtSpec(ItemArtKind.TROPHY_SHIRT, Color(0xFF1F2937), Color(0xFF94A3B8))
        "sapling" -> ItemArtSpec(ItemArtKind.TROPHY_SAPLING, Color(0xFF22C55E), Color(0xFF92400E))
        "bunny-girl costume" -> ItemArtSpec(ItemArtKind.TROPHY_BUNNY, Color(0xFF1F2937), Color(0xFFF472B6))
        "hinamatsuri doll" -> ItemArtSpec(ItemArtKind.TROPHY_DOLL, Color(0xFFEF4444), Color(0xFFFDE047))
        "manbearpig tail", "dalek voicebox", "lock of blue hair", "noodly appendage",
        "grue", "rabbit's foot", "wirts leg" ->
            ItemArtSpec(ItemArtKind.ARTIFACT_RELIC, Color(0xFFD97706), Color(0xFFFEF3C7), tier = 2)
        else -> null
    }
}

private fun semanticAccentColor(lower: String): Color = when {
    "fire" in lower || "flame" in lower || "surtr" in lower -> Color(0xFFF97316)
    "cold" in lower || "frost" in lower || "niflheim" in lower -> Color(0xFF38BDF8)
    "lightning" in lower || "thunder" in lower || "mjolnir" in lower -> Color(0xFFEAB308)
    "wind" in lower || "tempest" in lower || "freyr" in lower || "feather" in lower -> Color(0xFF2DD4BF)
    "holy" in lower || "heimdall" in lower || "heaven" in lower || "blessed" in lower -> Color(0xFFFBBF24)
    "dark" in lower || "demon" in lower || "fenrir" in lower || "curse" in lower -> Color(0xFF9333EA)
    "void" in lower || "aether" in lower || "archmage" in lower || "spell" in lower || "focus" in lower -> Color(0xFF6366F1)
    "slaughter" in lower || "butcher" in lower || "fatality" in lower || "destruction" in lower || "hollow" in lower || "annihilator" in lower -> Color(0xFFEF4444)
    "juggernaut" in lower || "protection" in lower || "stoneskin" in lower || "barrier" in lower || "turtle" in lower || "earth" in lower -> Color(0xFF10B981)
    "swift" in lower || "nimble" in lower || "fleet" in lower || "cheetah" in lower -> Color(0xFF0EA5E9)
    else -> Color(0xFFEC4899)
}

private fun ponyColors(lower: String): Pair<Color, Color> = when {
    "twilight" in lower -> Color(0xFFC084FC) to Color(0xFF312E81)
    "rainbow" in lower -> Color(0xFF38BDF8) to Color(0xFFEF4444)
    "applejack" in lower -> Color(0xFFFB923C) to Color(0xFFFEF08A)
    "fluttershy" in lower -> Color(0xFFFEF08A) to Color(0xFFF472B6)
    "pinkie" in lower -> Color(0xFFF472B6) to Color(0xFFDB2777)
    "rarity" in lower -> Color(0xFFF8FAFC) to Color(0xFF7C3AED)
    "trixie" in lower -> Color(0xFF60A5FA) to Color(0xFFE0F2FE)
    "celestia" in lower -> Color(0xFFFFFBEB) to Color(0xFF34D399)
    "luna" in lower -> Color(0xFF3730A3) to Color(0xFF38BDF8)
    "apple bloom" in lower -> Color(0xFFFDE047) to Color(0xFFEF4444)
    "scootaloo" in lower -> Color(0xFFF97316) to Color(0xFFA855F7)
    "sweetie belle" in lower -> Color(0xFFF8FAFC) to Color(0xFFF472B6)
    "big macintosh" in lower -> Color(0xFFDC2626) to Color(0xFFFB923C)
    "spitfire" in lower -> Color(0xFFFACC15) to Color(0xFFEA580C)
    "derpy" in lower -> Color(0xFF94A3B8) to Color(0xFFFEF08A)
    "lyra" in lower -> Color(0xFF5EEAD4) to Color(0xFFF8FAFC)
    "octavia" in lower -> Color(0xFF9CA3AF) to Color(0xFF1F2937)
    "zecora" in lower -> Color(0xFFE2E8F0) to Color(0xFF1E293B)
    "cheerilee" in lower -> Color(0xFFDB2777) to Color(0xFFF9A8D4)
    "vinyl" in lower -> Color(0xFFF8FAFC) to Color(0xFF0EA5E9)
    "daring" in lower -> Color(0xFFD97706) to Color(0xFF475569)
    "whooves" in lower -> Color(0xFFB45309) to Color(0xFF78350F)
    "berry" in lower -> Color(0xFFC084FC) to Color(0xFFBE185D)
    "bon-bon" in lower -> Color(0xFFFEF3C7) to Color(0xFF3B82F6)
    "fluffle" in lower -> Color(0xFFF9A8D4) to Color(0xFFFDF2F8)
    "angel" in lower -> Color(0xFFFFFFFF) to Color(0xFFFDA4AF)
    "gummy" in lower -> Color(0xFF4ADE80) to Color(0xFFA855F7)
    else -> Color(0xFFC084FC) to Color(0xFFF472B6)
}

@Composable
internal fun HvItemVectorCanvas(spec: ItemArtSpec, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.defaultMinSize(20.dp)) {
        val u = size.minDimension / 24f
        if (!u.isFinite() || u <= 0.05f) return@Canvas
        val stroke = Stroke(width = 1.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = 0.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (spec.kind) {
            ItemArtKind.GEM -> drawGem(u, spec, stroke)
            ItemArtKind.SOUL_STONE -> drawSoulStone(u, spec, stroke)
            ItemArtKind.CRYSTAL -> drawCrystal(u, spec, stroke)
            ItemArtKind.MATERIAL_CLOTH -> drawCloth(u, spec, stroke, thinStroke)
            ItemArtKind.MATERIAL_LEATHER -> drawLeather(u, spec, stroke, thinStroke)
            ItemArtKind.MATERIAL_METAL -> drawMetal(u, spec, stroke, thinStroke)
            ItemArtKind.MATERIAL_WOOD -> drawWood(u, spec, stroke, thinStroke)
            ItemArtKind.SHARD -> drawShard(u, spec, stroke)
            ItemArtKind.TECH_CELL -> drawEnergyCell(u, spec, stroke)
            ItemArtKind.TECH_MATRIX -> drawTechMatrix(u, spec, stroke)
            ItemArtKind.TECH_ACTUATOR -> drawActuator(u, spec, stroke)
            ItemArtKind.CATALYST -> drawCatalyst(u, spec, stroke, thinStroke)
            ItemArtKind.CORE_WEAPON, ItemArtKind.CORE_STAFF, ItemArtKind.CORE_ARMOR -> drawCore(u, spec, stroke)
            ItemArtKind.MONSTER_FOOD -> drawMonsterFood(u, spec, stroke, thinStroke)
            ItemArtKind.HAPPY_PILLS -> drawHappyPills(u, spec, stroke)
            ItemArtKind.CHARM_POUCH -> drawPouch(u, spec, stroke, thinStroke)
            ItemArtKind.CHARM -> drawCharm(u, spec, stroke, thinStroke)
            ItemArtKind.BINDING -> drawBinding(u, spec, stroke, thinStroke)
            ItemArtKind.COIN_TOKEN -> drawCoinToken(u, spec, stroke)
            ItemArtKind.WORLD_SEED -> drawWorldSeed(u, spec, stroke)
            ItemArtKind.TICKET_COUPON -> drawTicket(u, spec, stroke, thinStroke)
            ItemArtKind.OMIKUJI -> drawOmikuji(u, spec, stroke)
            ItemArtKind.FIGURINE -> drawFigurine(u, spec, stroke, thinStroke)
            ItemArtKind.ARTIFACT_RELIC -> drawRelic(u, spec, stroke)
            ItemArtKind.TROPHY_GRENADE -> drawGrenade(u, spec, stroke)
            ItemArtKind.TROPHY_VASE -> drawVase(u, spec, stroke)
            ItemArtKind.TROPHY_FLOWER -> drawFlower(u, spec, stroke)
            ItemArtKind.TROPHY_CLOVER -> drawClover(u, spec, stroke)
            ItemArtKind.TROPHY_WEAPON -> drawCannon(u, spec, stroke)
            ItemArtKind.TROPHY_HORN -> drawHorn(u, spec, stroke)
            ItemArtKind.TROPHY_GLASSES -> drawGlasses(u, spec, stroke)
            ItemArtKind.TROPHY_SHIRT -> drawShirt(u, spec, stroke)
            ItemArtKind.TROPHY_SAPLING -> drawSapling(u, spec, stroke)
            ItemArtKind.TROPHY_BUNNY -> drawBunny(u, spec, stroke)
            ItemArtKind.TROPHY_DOLL -> drawDoll(u, spec, stroke)
        }
    }
}

private fun DrawScope.drawGem(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val body = Path().apply {
        moveTo(12f * u, 2.5f * u)
        lineTo(19.5f * u, 8.5f * u)
        lineTo(17f * u, 19.5f * u)
        lineTo(12f * u, 21.8f * u)
        lineTo(7f * u, 19.5f * u)
        lineTo(4.5f * u, 8.5f * u)
        close()
    }
    if (spec.rainbow) {
        drawPath(body, Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFFACC15))))
    } else {
        drawPath(body, spec.primary)
    }
    val facet = Path().apply {
        moveTo(12f * u, 5.5f * u)
        lineTo(16f * u, 9.5f * u)
        lineTo(12f * u, 17f * u)
        lineTo(8f * u, 9.5f * u)
        close()
    }
    drawPath(facet, spec.secondary.copy(alpha = 0.55f))
    drawPath(body, InkStroke, style = stroke)
}

private fun DrawScope.drawSoulStone(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawOval(spec.primary, Offset(5.5f * u, 2.5f * u), Size(13f * u, 19f * u))
    drawOval(spec.accent.copy(alpha = 0.5f), Offset(8f * u, 5.5f * u), Size(8f * u, 13f * u))
    drawCircle(spec.secondary, 2.3f * u, Offset(10.5f * u, 9f * u))
    drawOval(InkStroke, Offset(5.5f * u, 2.5f * u), Size(13f * u, 19f * u), style = stroke)
}

private fun DrawScope.drawCrystal(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val main = Path().apply {
        moveTo(12f * u, 2f * u)
        lineTo(17.2f * u, 7.5f * u)
        lineTo(15.6f * u, 21.5f * u)
        lineTo(8.4f * u, 21.5f * u)
        lineTo(6.8f * u, 7.5f * u)
        close()
    }
    val sideL = Path().apply {
        moveTo(5.5f * u, 10f * u)
        lineTo(8.5f * u, 13f * u)
        lineTo(8.4f * u, 21.5f * u)
        lineTo(4f * u, 19.5f * u)
        close()
    }
    val sideR = Path().apply {
        moveTo(18.5f * u, 11f * u)
        lineTo(20f * u, 19.5f * u)
        lineTo(15.6f * u, 21.5f * u)
        lineTo(16f * u, 14f * u)
        close()
    }
    val fillBrush = if (spec.rainbow) {
        Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFFACC15)))
    } else {
        Brush.verticalGradient(listOf(spec.secondary, spec.primary))
    }
    drawPath(sideL, spec.primary.copy(alpha = 0.85f))
    drawPath(sideR, spec.primary.copy(alpha = 0.85f))
    drawPath(main, fillBrush)
    drawLine(Color.White.copy(alpha = 0.8f), Offset(10.5f * u, 6f * u), Offset(10f * u, 15f * u), 1.2f * u, StrokeCap.Round)
    drawPath(sideL, InkStroke, style = stroke)
    drawPath(sideR, InkStroke, style = stroke)
    drawPath(main, InkStroke, style = stroke)
}

private fun DrawScope.drawCloth(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    if (spec.tier == 0) {
        // 碎料：不规则布片
        val p = Path().apply {
            moveTo(6f * u, 8f * u); lineTo(16f * u, 6f * u); lineTo(18.5f * u, 13f * u)
            lineTo(13f * u, 18.5f * u); lineTo(5.5f * u, 16f * u); close()
        }
        drawPath(p, spec.primary)
        drawPath(p, InkStroke, style = stroke)
        return
    }
    // 折叠布匹，按阶位增加厚实度与金丝边
    drawRoundRect(spec.primary, Offset(4f * u, 6f * u), Size(16f * u, 12.5f * u), CornerRadius(3f * u))
    drawLine(spec.secondary, Offset(5.5f * u, 10f * u), Offset(18.5f * u, 10f * u), 1.4f * u)
    if (spec.tier >= 2) {
        drawRect(GoldFill, Offset(10.5f * u, 6f * u), Size(3f * u, 12.5f * u))
        drawRect(GoldStroke, Offset(10.5f * u, 6f * u), Size(3f * u, 12.5f * u), style = thin)
    }
    if (spec.tier >= 3) {
        drawSparkle(u, 18.5f, 5.5f)
    }
    drawRoundRect(InkStroke, Offset(4f * u, 6f * u), Size(16f * u, 12.5f * u), CornerRadius(3f * u), style = stroke)
}

private fun DrawScope.drawLeather(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    val hide = Path().apply {
        val inset = if (spec.tier == 0) 2.5f else 0f
        moveTo((6f + inset) * u, (4f + inset) * u)
        lineTo((18f - inset) * u, (4f + inset) * u)
        lineTo((19.5f - inset) * u, 12f * u)
        lineTo((17.5f - inset) * u, (20f - inset) * u)
        lineTo((6.5f + inset) * u, (20f - inset) * u)
        lineTo((4.5f + inset) * u, 12f * u)
        close()
    }
    drawPath(hide, spec.primary)
    if (spec.tier >= 2) {
        drawLine(GoldFill, Offset(6.5f * u, 12f * u), Offset(17.5f * u, 12f * u), 2.2f * u, StrokeCap.Round)
    }
    if (spec.tier >= 3) {
        drawLine(GoldFill, Offset(7.5f * u, 15.5f * u), Offset(16.5f * u, 15.5f * u), 1.8f * u, StrokeCap.Round)
        drawSparkle(u, 18.5f, 5.5f)
    }
    drawPath(hide, InkStroke, style = stroke)
}

private fun DrawScope.drawMetal(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    if (spec.tier == 0) {
        val scrap = Path().apply {
            moveTo(6f * u, 15f * u); lineTo(10f * u, 8f * u); lineTo(18f * u, 10f * u)
            lineTo(16f * u, 17f * u); close()
        }
        drawPath(scrap, spec.primary)
        drawPath(scrap, InkStroke, style = stroke)
        return
    }
    fun drawIngot(dx: Float, dy: Float, fill: Color) {
        val p = Path().apply {
            moveTo((5f + dx) * u, (16f + dy) * u)
            lineTo((7.5f + dx) * u, (10f + dy) * u)
            lineTo((16.5f + dx) * u, (10f + dy) * u)
            lineTo((19f + dx) * u, (16f + dy) * u)
            close()
        }
        drawPath(p, fill)
        drawLine(Color.White.copy(alpha = 0.7f), Offset((8.5f + dx) * u, (12f + dy) * u), Offset((15.5f + dx) * u, (12f + dy) * u), 1.1f * u, StrokeCap.Round)
        drawPath(p, InkStroke, style = stroke)
    }
    if (spec.tier == 1) {
        drawIngot(0f, 0f, spec.primary)
    } else if (spec.tier == 2) {
        drawIngot(-1.5f, 3f, spec.primary)
        drawIngot(1.5f, -2.5f, spec.primary)
    } else {
        drawIngot(-2f, 3.5f, spec.primary)
        drawIngot(2f, 3.5f, spec.primary)
        drawIngot(0f, -2.5f, GoldFill)
        drawSparkle(u, 19f, 5f)
    }
}

private fun DrawScope.drawWood(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    if (spec.tier == 0) {
        drawRoundRect(spec.primary, Offset(5f * u, 10f * u), Size(14f * u, 5f * u), CornerRadius(2f * u))
        drawRoundRect(InkStroke, Offset(5f * u, 10f * u), Size(14f * u, 5f * u), CornerRadius(2f * u), style = stroke)
        return
    }
    fun drawLog(y: Float) {
        drawRoundRect(spec.primary, Offset(3.5f * u, y * u), Size(17f * u, 6f * u), CornerRadius(3f * u))
        drawCircle(spec.secondary, 2.4f * u, Offset(17.5f * u, (y + 3f) * u))
        drawRoundRect(InkStroke, Offset(3.5f * u, y * u), Size(17f * u, 6f * u), CornerRadius(3f * u), style = stroke)
    }
    if (spec.tier == 1) {
        drawLog(9f)
    } else {
        drawLog(12.5f)
        drawLog(6.5f)
        if (spec.tier >= 3) {
            drawRect(GoldFill, Offset(9.5f * u, 6f * u), Size(2.5f * u, 13f * u))
            drawRect(GoldStroke, Offset(9.5f * u, 6f * u), Size(2.5f * u, 13f * u), style = thin)
            drawSparkle(u, 19f, 4.5f)
        }
    }
}

private fun DrawScope.drawShard(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val p = Path().apply {
        moveTo(13.5f * u, 2.5f * u)
        lineTo(18.5f * u, 10f * u)
        lineTo(14.5f * u, 21.5f * u)
        lineTo(8.5f * u, 19f * u)
        lineTo(5.5f * u, 11.5f * u)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(spec.secondary, spec.primary)))
    drawLine(Color.White.copy(alpha = 0.85f), Offset(12.5f * u, 6f * u), Offset(10f * u, 15f * u), 1.3f * u, StrokeCap.Round)
    drawPath(p, InkStroke, style = stroke)
    if (spec.tier >= 3) drawSparkle(u, 18.5f, 5.5f)
}

private fun DrawScope.drawEnergyCell(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawRect(SilverFill, Offset(9f * u, 2.5f * u), Size(6f * u, 2.5f * u))
    drawRect(InkStroke, Offset(9f * u, 2.5f * u), Size(6f * u, 2.5f * u), style = stroke)
    drawRoundRect(Color(0xFF334155), Offset(6f * u, 5f * u), Size(12f * u, 16.5f * u), CornerRadius(2.5f * u))
    drawRoundRect(spec.primary, Offset(8f * u, 8f * u), Size(8f * u, 10.5f * u), CornerRadius(1.5f * u))
    drawLine(spec.secondary, Offset(12f * u, 9.5f * u), Offset(10.5f * u, 13.5f * u), 1.3f * u, StrokeCap.Round)
    drawLine(spec.secondary, Offset(10.5f * u, 13.5f * u), Offset(13.5f * u, 13.5f * u), 1.3f * u, StrokeCap.Round)
    drawLine(spec.secondary, Offset(13.5f * u, 13.5f * u), Offset(12f * u, 17f * u), 1.3f * u, StrokeCap.Round)
    drawRoundRect(InkStroke, Offset(6f * u, 5f * u), Size(12f * u, 16.5f * u), CornerRadius(2.5f * u), style = stroke)
}

private fun DrawScope.drawTechMatrix(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val hex = Path().apply {
        moveTo(12f * u, 2.5f * u); lineTo(20f * u, 7.2f * u); lineTo(20f * u, 16.8f * u)
        lineTo(12f * u, 21.5f * u); lineTo(4f * u, 16.8f * u); lineTo(4f * u, 7.2f * u); close()
    }
    drawPath(hex, Color(0xFF1E293B))
    drawCircle(spec.primary, 5.2f * u, Offset(12f * u, 12f * u))
    drawCircle(spec.secondary, 2.4f * u, Offset(12f * u, 12f * u))
    drawPath(hex, spec.secondary, style = stroke)
}

private fun DrawScope.drawActuator(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawCircle(spec.secondary, 7.5f * u, Offset(12f * u, 12f * u))
    drawCircle(spec.primary, 4.2f * u, Offset(12f * u, 12f * u))
    drawCircle(InkStroke, 2f * u, Offset(12f * u, 12f * u))
    drawCircle(InkStroke, 7.5f * u, Offset(12f * u, 12f * u), style = stroke)
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        val rad = Math.toRadians(angle.toDouble())
        val cx = 12f + 8.5f * kotlin.math.cos(rad).toFloat()
        val cy = 12f + 8.5f * kotlin.math.sin(rad).toFloat()
        drawCircle(spec.primary, 2f * u, Offset(cx * u, cy * u))
        drawCircle(InkStroke, 2f * u, Offset(cx * u, cy * u), style = Stroke(0.9f * u))
    }
}

private fun DrawScope.drawCatalyst(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    // 催化剂瓶：球形烧瓶 + 随阶位增加金环与星芒
    drawRect(SilverFill, Offset(9.5f * u, 2.5f * u), Size(5f * u, 3.5f * u))
    drawRect(InkStroke, Offset(9.5f * u, 2.5f * u), Size(5f * u, 3.5f * u), style = stroke)
    val radius = ((6.2f + spec.tier * 0.45f) * u).coerceAtLeast(1f)
    val center = Offset(12f * u, 14.2f * u)
    if (spec.rainbow) {
        drawCircle(Brush.sweepGradient(listOf(Color(0xFFEC4899), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFEC4899)), center), radius, center)
    } else {
        drawCircle(Brush.radialGradient(listOf(spec.secondary, spec.primary), center, radius.coerceAtLeast(1f)), radius, center)
    }
    if (spec.tier >= 2) {
        drawLine(GoldFill, Offset(center.x - radius + u, center.y), Offset(center.x + radius - u, center.y), 2.1f * u)
    }
    if (spec.tier >= 3) {
        drawLine(GoldFill, Offset(center.x - radius + 1.5f * u, center.y + 3f * u), Offset(center.x + radius - 1.5f * u, center.y + 3f * u), 1.6f * u)
    }
    drawCircle(InkStroke, radius, center, style = stroke)
    if (spec.tier >= 3) drawSparkle(u, 19f, 5.5f)
}

private fun DrawScope.drawCore(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val center = Offset(12f * u, 12f * u)
    val outerRadius = (9.5f * u).coerceAtLeast(1f)
    val outerBrush = if (spec.rainbow) {
        Brush.sweepGradient(listOf(Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFA855F7)), center)
    } else {
        Brush.radialGradient(listOf(spec.secondary, spec.primary), center, outerRadius)
    }
    drawCircle(outerBrush, 9.2f * u, center)
    drawCircle(Color(0xFF0F172A).copy(alpha = 0.45f), 6.2f * u, center)
    drawCircle(InkStroke, 9.2f * u, center, style = stroke)
    when (spec.kind) {
        ItemArtKind.CORE_WEAPON -> {
            drawLine(Color.White, Offset(8f * u, 16f * u), Offset(16f * u, 8f * u), 2f * u, StrokeCap.Round)
            drawLine(GoldFill, Offset(8.5f * u, 12.5f * u), Offset(11.5f * u, 15.5f * u), 1.8f * u, StrokeCap.Round)
        }
        ItemArtKind.CORE_STAFF -> {
            drawLine(Color.White, Offset(8.5f * u, 16.5f * u), Offset(14.5f * u, 9.5f * u), 1.8f * u, StrokeCap.Round)
            drawCircle(spec.secondary, 2.5f * u, Offset(15.2f * u, 8.8f * u))
        }
        else -> {
            val shield = Path().apply {
                moveTo(12f * u, 7.5f * u); lineTo(16f * u, 9.2f * u); lineTo(15.2f * u, 14.5f * u)
                lineTo(12f * u, 16.8f * u); lineTo(8.8f * u, 14.5f * u); lineTo(8f * u, 9.2f * u); close()
            }
            drawPath(shield, Color.White)
        }
    }
    if (spec.tier >= 4) drawSparkle(u, 19.5f, 4.5f)
}

private fun DrawScope.drawMonsterFood(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    // 碗/餐盘 + 随档位升级（饲料碗 → 美味大餐带金边盖）
    drawOval(spec.primary, Offset(4f * u, 12f * u), Size(16f * u, 7.5f * u))
    drawOval(spec.secondary, Offset(6f * u, 10f * u), Size(12f * u, 5f * u))
    if (spec.tier >= 2) {
        drawCircle(spec.primary, 3f * u, Offset(12f * u, 10.5f * u))
    }
    if (spec.tier >= 3) {
        drawArc(GoldFill, 180f, 180f, true, Offset(4.5f * u, 6.5f * u), Size(15f * u, 11f * u))
        drawCircle(GoldFill, 1.6f * u, Offset(12f * u, 5.5f * u))
        drawSparkle(u, 19f, 5.5f)
    }
    drawOval(InkStroke, Offset(4f * u, 12f * u), Size(16f * u, 7.5f * u), style = stroke)
}

private fun DrawScope.drawHappyPills(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawRoundRect(spec.primary, Offset(4f * u, 7.5f * u), Size(16f * u, 9f * u), CornerRadius(4.5f * u))
    drawRoundRect(spec.secondary, Offset(12f * u, 7.5f * u), Size(8f * u, 9f * u), CornerRadius(4.5f * u))
    drawLine(InkStroke, Offset(12f * u, 7.5f * u), Offset(12f * u, 16.5f * u), 1.2f * u)
    drawRoundRect(InkStroke, Offset(4f * u, 7.5f * u), Size(16f * u, 9f * u), CornerRadius(4.5f * u), style = stroke)
}

private fun DrawScope.drawPouch(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    val bag = Path().apply {
        moveTo(8.5f * u, 5f * u); lineTo(15.5f * u, 5f * u); lineTo(14.2f * u, 8.5f * u)
        cubicTo(19f * u, 10f * u, 20f * u, 19.5f * u, 15.5f * u, 21f * u)
        lineTo(8.5f * u, 21f * u)
        cubicTo(4f * u, 19.5f * u, 5f * u, 10f * u, 9.8f * u, 8.5f * u)
        close()
    }
    drawPath(bag, spec.primary)
    drawLine(GoldFill, Offset(8.5f * u, 8.5f * u), Offset(15.5f * u, 8.5f * u), 2f * u, StrokeCap.Round)
    drawCircle(spec.secondary, 2.2f * u, Offset(12f * u, 14.5f * u))
    drawPath(bag, InkStroke, style = stroke)
    if (spec.tier >= 3) drawSparkle(u, 18.5f, 5f)
}

private fun DrawScope.drawCharm(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    val bezel = if (spec.tier >= 3) GoldFill else SilverFill
    val bezelStroke = if (spec.tier >= 3) GoldStroke else SilverStroke
    drawCircle(bezel, 2f * u, Offset(12f * u, 4.2f * u), style = stroke)
    val body = Path().apply {
        moveTo(12f * u, 6f * u); lineTo(18.5f * u, 11.5f * u); lineTo(12f * u, 21.5f * u); lineTo(5.5f * u, 11.5f * u); close()
    }
    drawPath(body, bezel)
    drawPath(body, bezelStroke, style = stroke)
    val gem = Path().apply {
        moveTo(12f * u, 8.5f * u); lineTo(16f * u, 12f * u); lineTo(12f * u, 18.5f * u); lineTo(8f * u, 12f * u); close()
    }
    drawPath(gem, spec.primary)
    drawCircle(Color.White.copy(alpha = 0.8f), 1.3f * u, Offset(11f * u, 11.5f * u))
    if (spec.tier >= 3) drawSparkle(u, 19f, 6f)
}

private fun DrawScope.drawBinding(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    // 魔法封缄环 + 缎带
    drawCircle(spec.primary.copy(alpha = 0.25f), 8.5f * u, Offset(12f * u, 12f * u))
    drawCircle(spec.primary, 7.5f * u, Offset(12f * u, 12f * u), style = Stroke(2.6f * u))
    drawCircle(GoldFill, 4.2f * u, Offset(12f * u, 12f * u))
    drawCircle(InkStroke, 4.2f * u, Offset(12f * u, 12f * u), style = thin)
    drawCircle(InkStroke, 8.8f * u, Offset(12f * u, 12f * u), style = thin)
}

private fun DrawScope.drawCoinToken(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawCircle(spec.primary, 9f * u, Offset(12f * u, 12f * u))
    drawCircle(GoldFill, 6.8f * u, Offset(12f * u, 12f * u), style = Stroke(1.4f * u))
    val drop = Path().apply {
        moveTo(12f * u, 7.5f * u); lineTo(15f * u, 13.5f * u)
        cubicTo(15f * u, 16f * u, 9f * u, 16f * u, 9f * u, 13.5f * u); close()
    }
    drawPath(drop, spec.secondary)
    drawCircle(InkStroke, 9f * u, Offset(12f * u, 12f * u), style = stroke)
}

private fun DrawScope.drawWorldSeed(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val seed = Path().apply {
        moveTo(12f * u, 3f * u)
        cubicTo(19f * u, 8f * u, 19f * u, 17f * u, 12f * u, 21.5f * u)
        cubicTo(5f * u, 17f * u, 5f * u, 8f * u, 12f * u, 3f * u)
        close()
    }
    drawPath(seed, Brush.verticalGradient(listOf(spec.secondary, spec.primary)))
    drawLine(Color.White.copy(alpha = 0.85f), Offset(12f * u, 7f * u), Offset(12f * u, 17.5f * u), 1.4f * u, StrokeCap.Round)
    drawPath(seed, InkStroke, style = stroke)
    drawSparkle(u, 18.5f, 5.5f)
}

private fun DrawScope.drawTicket(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    val fill = if (spec.rainbow) {
        Brush.horizontalGradient(listOf(Color(0xFFEC4899), Color(0xFFFACC15), Color(0xFF38BDF8)))
    } else {
        Brush.horizontalGradient(listOf(spec.primary, spec.secondary))
    }
    drawRoundRect(fill, Offset(2.5f * u, 6f * u), Size(19f * u, 12f * u), CornerRadius(2.5f * u))
    drawLine(InkStroke, Offset(16f * u, 6.5f * u), Offset(16f * u, 17.5f * u), 1f * u)
    drawCircle(GoldFill, 2.5f * u, Offset(9.5f * u, 12f * u))
    drawRoundRect(InkStroke, Offset(2.5f * u, 6f * u), Size(19f * u, 12f * u), CornerRadius(2.5f * u), style = stroke)
    if (spec.tier >= 3) drawSparkle(u, 19.5f, 4.5f)
}

private fun DrawScope.drawOmikuji(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawRoundRect(spec.secondary, Offset(7f * u, 2.5f * u), Size(10f * u, 19f * u), CornerRadius(1.5f * u))
    drawRect(spec.primary, Offset(7f * u, 2.5f * u), Size(10f * u, 4.2f * u))
    drawLine(spec.primary, Offset(12f * u, 9f * u), Offset(12f * u, 18.5f * u), 1.8f * u, StrokeCap.Round)
    drawRoundRect(InkStroke, Offset(7f * u, 2.5f * u), Size(10f * u, 19f * u), CornerRadius(1.5f * u), style = stroke)
}

private fun DrawScope.drawFigurine(u: Float, spec: ItemArtSpec, stroke: Stroke, thin: Stroke) {
    // 展示底座
    drawRoundRect(GoldFill, Offset(4.5f * u, 18.2f * u), Size(15f * u, 3.5f * u), CornerRadius(1.5f * u))
    drawRoundRect(GoldStroke, Offset(4.5f * u, 18.2f * u), Size(15f * u, 3.5f * u), CornerRadius(1.5f * u), style = thin)
    // 小马主体剪影
    drawOval(spec.primary, Offset(7f * u, 10.5f * u), Size(10f * u, 8f * u))
    drawCircle(spec.primary, 4.5f * u, Offset(11.5f * u, 8.2f * u))
    // 标志鬃毛与马尾
    val mane = Path().apply {
        moveTo(9f * u, 4.2f * u); cubicTo(15f * u, 2.5f * u, 18f * u, 7f * u, 15.5f * u, 12.5f * u)
        cubicTo(13.5f * u, 10.5f * u, 13f * u, 7f * u, 9f * u, 4.2f * u); close()
    }
    drawPath(mane, spec.secondary)
    drawCircle(InkStroke, 0.9f * u, Offset(9.5f * u, 8f * u))
    drawCircle(InkStroke, 4.5f * u, Offset(11.5f * u, 8.2f * u), style = thin)
}

private fun DrawScope.drawRelic(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val pyramid = Path().apply {
        moveTo(12f * u, 3f * u); lineTo(20.5f * u, 19.5f * u); lineTo(3.5f * u, 19.5f * u); close()
    }
    drawPath(pyramid, spec.primary)
    drawCircle(spec.secondary, 2.5f * u, Offset(12f * u, 13.5f * u))
    drawPath(pyramid, InkStroke, style = stroke)
}

private fun DrawScope.drawGrenade(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawLine(spec.primary, Offset(12f * u, 2.5f * u), Offset(12f * u, 7.5f * u), 2f * u, StrokeCap.Round)
    drawLine(spec.primary, Offset(9.5f * u, 4.5f * u), Offset(14.5f * u, 4.5f * u), 2f * u, StrokeCap.Round)
    drawCircle(spec.primary, 7.2f * u, Offset(12f * u, 14.5f * u))
    drawLine(Color(0xFFDC2626), Offset(5f * u, 14.5f * u), Offset(19f * u, 14.5f * u), 2f * u)
    drawCircle(InkStroke, 7.2f * u, Offset(12f * u, 14.5f * u), style = stroke)
}

private fun DrawScope.drawVase(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val vase = Path().apply {
        moveTo(9f * u, 3f * u); lineTo(15f * u, 3f * u); lineTo(14f * u, 7f * u)
        cubicTo(19f * u, 9.5f * u, 18.5f * u, 18f * u, 15f * u, 21f * u)
        lineTo(9f * u, 21f * u)
        cubicTo(5.5f * u, 18f * u, 5f * u, 9.5f * u, 10f * u, 7f * u); close()
    }
    drawPath(vase, spec.primary)
    drawLine(spec.secondary, Offset(7.2f * u, 13f * u), Offset(16.8f * u, 13f * u), 2.4f * u)
    drawPath(vase, InkStroke, style = stroke)
}

private fun DrawScope.drawFlower(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    for (i in 0 until 5) {
        val rad = Math.toRadians(i * 72.0 - 90.0)
        val cx = 12f + 4.5f * kotlin.math.cos(rad).toFloat()
        val cy = 11f + 4.5f * kotlin.math.sin(rad).toFloat()
        drawCircle(spec.primary, 3.8f * u, Offset(cx * u, cy * u))
    }
    drawCircle(spec.secondary, 3f * u, Offset(12f * u, 11f * u))
    drawLine(Color(0xFF16A34A), Offset(12f * u, 15f * u), Offset(12f * u, 21.5f * u), 1.8f * u, StrokeCap.Round)
}

private fun DrawScope.drawClover(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    for (i in 0 until 4) {
        val rad = Math.toRadians(i * 90.0 + 45.0)
        drawCircle(spec.primary, 4f * u, Offset((12f + 3.8f * kotlin.math.cos(rad).toFloat()) * u, (10.5f + 3.8f * kotlin.math.sin(rad).toFloat()) * u))
    }
    drawLine(Color(0xFF15803D), Offset(12f * u, 14f * u), Offset(12f * u, 21.5f * u), 1.8f * u, StrokeCap.Round)
}

private fun DrawScope.drawCannon(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawRoundRect(spec.primary, Offset(3f * u, 7.5f * u), Size(18f * u, 8.5f * u), CornerRadius(2.5f * u))
    drawCircle(spec.secondary, 2.8f * u, Offset(16.5f * u, 11.8f * u))
    drawRect(spec.secondary, Offset(6f * u, 10f * u), Size(6.5f * u, 3.2f * u))
    drawRoundRect(InkStroke, Offset(3f * u, 7.5f * u), Size(18f * u, 8.5f * u), CornerRadius(2.5f * u), style = stroke)
}

private fun DrawScope.drawHorn(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val horn = Path().apply {
        moveTo(19f * u, 3.5f * u); lineTo(11f * u, 20.5f * u); lineTo(5f * u, 16.5f * u); close()
    }
    drawPath(horn, Brush.linearGradient(listOf(spec.secondary, spec.primary)))
    drawPath(horn, InkStroke, style = stroke)
}

private fun DrawScope.drawGlasses(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawCircle(spec.secondary, 4f * u, Offset(7.2f * u, 12.5f * u))
    drawCircle(spec.secondary, 4f * u, Offset(16.8f * u, 12.5f * u))
    drawCircle(spec.primary, 4f * u, Offset(7.2f * u, 12.5f * u), style = stroke)
    drawCircle(spec.primary, 4f * u, Offset(16.8f * u, 12.5f * u), style = stroke)
    drawLine(spec.primary, Offset(11.2f * u, 12.5f * u), Offset(12.8f * u, 12.5f * u), 1.5f * u)
}

private fun DrawScope.drawShirt(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    val p = Path().apply {
        moveTo(8f * u, 4.5f * u); lineTo(16f * u, 4.5f * u); lineTo(21f * u, 9f * u)
        lineTo(18f * u, 12f * u); lineTo(16.5f * u, 10.5f * u); lineTo(16.5f * u, 20f * u)
        lineTo(7.5f * u, 20f * u); lineTo(7.5f * u, 10.5f * u); lineTo(6f * u, 12f * u)
        lineTo(3f * u, 9f * u); close()
    }
    drawPath(p, spec.primary)
    drawPath(p, spec.secondary, style = stroke)
}

private fun DrawScope.drawSapling(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawLine(spec.secondary, Offset(12f * u, 12f * u), Offset(12f * u, 21f * u), 2f * u, StrokeCap.Round)
    drawOval(spec.primary, Offset(5.5f * u, 6.5f * u), Size(6.5f * u, 5f * u))
    drawOval(spec.primary, Offset(12f * u, 4.5f * u), Size(6.5f * u, 5f * u))
}

private fun DrawScope.drawBunny(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawOval(spec.primary, Offset(7f * u, 3f * u), Size(4f * u, 11f * u))
    drawOval(spec.primary, Offset(13f * u, 3f * u), Size(4f * u, 11f * u))
    drawOval(spec.secondary, Offset(8.2f * u, 5f * u), Size(1.6f * u, 7f * u))
    drawOval(spec.secondary, Offset(14.2f * u, 5f * u), Size(1.6f * u, 7f * u))
    drawArc(spec.primary, 180f, 180f, false, Offset(5.5f * u, 13f * u), Size(13f * u, 8f * u), style = Stroke(2.2f * u))
}

private fun DrawScope.drawDoll(u: Float, spec: ItemArtSpec, stroke: Stroke) {
    drawCircle(Color(0xFFFFF1F2), 3.6f * u, Offset(12f * u, 7f * u))
    drawCircle(InkStroke, 3.6f * u, Offset(12f * u, 7f * u), style = stroke)
    val kimono = Path().apply {
        moveTo(12f * u, 10.5f * u); lineTo(18.5f * u, 20.5f * u); lineTo(5.5f * u, 20.5f * u); close()
    }
    drawPath(kimono, spec.primary)
    drawLine(spec.secondary, Offset(8f * u, 15.5f * u), Offset(16f * u, 15.5f * u), 2.2f * u)
    drawPath(kimono, InkStroke, style = stroke)
}

private fun DrawScope.drawSparkle(u: Float, cx: Float, cy: Float) {
    val p = Path().apply {
        moveTo(cx * u, (cy - 2.6f) * u); lineTo((cx + 0.8f) * u, (cy - 0.8f) * u)
        lineTo((cx + 2.6f) * u, cy * u); lineTo((cx + 0.8f) * u, (cy + 0.8f) * u)
        lineTo(cx * u, (cy + 2.6f) * u); lineTo((cx - 0.8f) * u, (cy + 0.8f) * u)
        lineTo((cx - 2.6f) * u, cy * u); lineTo((cx - 0.8f) * u, (cy - 0.8f) * u)
        close()
    }
    drawPath(p, Color(0xFFFEF08A))
}
