package com.hv.pocket.feature.battle.data

import com.hv.pocket.core.hv.HvDictionary
import java.math.BigDecimal
import java.util.Locale

internal enum class BattleLootKind { Equipment, Material, Consumable, Token, Food, Figurine, Artifact, Trophy, Crystal, Other }
internal data class BattleLoot(val name: String, val kind: BattleLootKind)
internal data class BattleDamage(
    val byType: Map<String, Long>,
    val outcomes: Map<BattleHit, Int>,
    val extra: Long,
) {
    val total: Long get() = byType.values.sum() + extra
}
internal data class BattleSettlement(
    val outcome: BattleOutcome,
    val round: BattleRound?,
    val battleName: String?,
    val actions: Int,
    val turns: Int,
    val elapsedMillis: Long?,
    val riddles: Int,
    val sparks: Int,
    val dealt: Map<BattleDamageKind, BattleDamage>,
    val taken: Map<BattleDamageKind, BattleDamage>,
    val critStacks: Map<Int, Int>,
    val debuffResists: Map<Int, Int>,
    val spiritShield: Long,
    val basicActions: Map<String, Int>,
    val skills: Map<String, Int>,
    val items: Map<String, Int>,
    val exp: Long,
    val credits: Long,
    val proficiency: Map<String, BigDecimal>,
    val loot: Map<BattleLoot, Long>,
    val lines: List<BattleLogLine>,
    val peakSpeed: Double? = null,
    val salvageLoot: Map<BattleLoot, Long> = emptyMap(),
    val salvageCredits: Long = 0L,
)

/** 只统计服务器日志中有证据的事件；分析始终基于原始英文而不是显示文案。 */
internal object BattleSettlementStats {
    private const val amount = "[0-9][0-9,]*"
    private const val type = "crushing|slashing|piercing|fire|cold|wind|elec(?:tric)?|holy|dark|void"
    private val typedDamage = rx("""\b($amount)\s+(?:points?\s+of\s+)?($type)\s+damage\b""")
    private val extraDamage = rx("""\bfor\s+($amount)\s+damage\b""")
    private val incoming = rx("""\b(?:glances?|hits?|crits?) (?:at )?you\b|\byou are (?:hit|crit|glanced)\b|\bwhich (?:glances|hits|crits)\b""")
    private val outgoing = rx("""^(?:You |Your offhand attack |Arcane Blow )|\b(?:glanced|hit|crit|eviscerated) for\b""")
    private val hit = rx("""\b(?:\d+x-)?(glanc(?:e|es|ed)|crits?|hit[s]?|eviscerated)\b""")
    private val stack = rx("""\b(\d+)x-crit\b""")
    private val cast = rx("""^You cast (.+?)[.!]?$""")
    private val use = rx("""^You uses?d?\s+(?:an?\s+|1x\s+)?(.+?)[.!]?$""")
    private val zeroTurn = rx("""\b(?:Gem|Draught|Potion|Elixir|Drink|Candy|Infusion|Scroll|Vase|Bubble|Gum|Soul Stone)\b""")
    private val init = rx("""^Initializing (.+?)\s*\.{2,}""")
    private val expGain = rx("""\bgain(?:ed)?\s+($amount)\s+EXP\b""")
    private val creditGain = rx("""\b(?:gain(?:ed)?|gives you)\s+($amount)\s+Credits?\b""")
    private val proficiencyGain = rx("""($amount(?:\.\d+)?)\s+points? of ([a-z][a-z -]+?) proficiency\b""")
    private val drop = rx("""\[([^\]]+)\]""")
    private val quantity = rx("""^($amount)\s*x?\s+(.*)$""")
    private val multiplier = rx("""\b($amount)\s*x\s*$""")
    private val dropVerb = rx("""\b(?:drops?|dropped|obtained|found|loot(?:ed)?|salvages?|salvaged|sold|bonus)\b""")
    private val quality = rx("""^(?:Crude|Fair|Average|Superior|Exquisite|Magnificent|Legendary|Peerless)\b""")

    fun compute(
        groups: List<BattleTurn>,
        outcome: BattleOutcome,
        round: BattleRound?,
        elapsedMillis: Long?,
    ): BattleSettlement {
        val dealt = linkedMapOf<BattleDamageKind, Tally>()
        val taken = linkedMapOf<BattleDamageKind, Tally>()
        val basic = linkedMapOf<String, Int>()
        val skills = linkedMapOf<String, Int>()
        val items = linkedMapOf<String, Int>()
        val stacks = linkedMapOf<Int, Int>()
        val debuffs = linkedMapOf<Int, Int>()
        val proficiency = linkedMapOf<String, BigDecimal>()
        val loot = linkedMapOf<BattleLoot, Long>()
        val salvageLoot = linkedMapOf<BattleLoot, Long>()
        var battleName: String? = null
        var actions = 0
        var turns = 0
        var riddles = 0
        var sparks = 0
        var spirit = 0L
        var exp = 0L
        var credits = 0L
        var salvageCredits = 0L
        for (group in groups) {
            val text = group.lines.map { it.text }
            val castName = text.firstNotNullOfOrNull { cast.find(it)?.groupValues?.get(1) }
            val useName = text.firstNotNullOfOrNull { use.find(it)?.groupValues?.get(1) }
            val action = when {
                castName != null || useName != null -> null
                text.any { it.contains("Spirit Stance Engaged", true) } -> "spirit"
                text.any { it.equals("Defending.", true) } -> "defend"
                text.any { it.equals("Focusing.", true) } -> "focus"
                text.any { attackEvidence.containsMatchIn(it) } -> "attack"
                else -> null
            }
            if (castName != null || useName != null || action != null) {
                actions++
                if (useName == null || !zeroTurn.containsMatchIn(useName)) turns++
                if (action != null) basic.add(action)
            }
            var groupHasRiddle = false
            for (line in group.lines) {
                val raw = line.text
                if (battleName == null) battleName = init.find(raw)?.groupValues?.get(1)
                cast.find(raw)?.groupValues?.get(1)?.let { skills.add(it) }
                use.find(raw)?.groupValues?.get(1)?.let { used ->
                    if (zeroTurn.containsMatchIn(used)) {
                        items.add(used)
                    } else {
                        // HV 中战技（如 Shield Bash / Vital Strike / Merciful Blow）日志也使用 "You use ..."，归入技能而非消耗品
                        skills.add(used)
                    }
                }
                if (raw.startsWith("You counter ", true)) basic.add("counter")
                if (raw.contains("The Riddlemaster listens to your answer", true) ||
                    raw.contains("You gain the effect Blessing of the RiddleMaster.", true) ||
                    raw.contains("You have been blessed by the RiddleMaster", true)
                ) {
                    groupHasRiddle = true
                }
                if (raw.contains("You gain the effect Cloak of the Fallen.", true)) sparks++
                if (raw.contains("Spirit Shield", true)) {
                    spirit += rx("""\babsorbs ($amount)""").find(raw)?.groupValues?.get(1).number()
                }
                if (castName != null) when {
                    raw.contains("shrugs off the effects of your spell", true) -> debuffs.add(3)
                    raw.contains("partially resists the effects of your spell", true) -> debuffs.add(1)
                    raw.contains(" gains the effect ", true) && !raw.startsWith("You ", true) && !raw.contains("Coalesced Mana", true) -> debuffs.add(0)
                }
                val isSalvageOrAutoSellLine = raw.contains("salvage", ignoreCase = true) ||
                    raw.contains("salesmoogle", ignoreCase = true)
                exp += expGain.findAll(raw).sumOf { it.groupValues[1].number() }
                val lineCredits = creditGain.findAll(raw).sumOf { it.groupValues[1].number() }
                credits += lineCredits
                if (isSalvageOrAutoSellLine) salvageCredits += lineCredits
                proficiencyGain.findAll(raw).forEach { match ->
                    val points = match.groupValues[1].replace(",", "").toBigDecimalOrNull() ?: return@forEach
                    val name = match.groupValues[2].lowercase(Locale.ROOT)
                    proficiency[name] = (proficiency[name] ?: BigDecimal.ZERO) + points
                }
                drop.findAll(raw).forEach { match ->
                    if (line.lootColor == null && !dropVerb.containsMatchIn(raw)) return@forEach
                    if (raw.endsWith("(sold)", true) || raw.endsWith("(salvaged)", true)) return@forEach
                    val content = match.groupValues[1]
                    val inner = quantity.matchEntire(content)
                    val preceding = raw.substring(0, match.range.first).trimEnd()
                    val name = inner?.groupValues?.get(2) ?: content
                    val count = inner?.groupValues?.get(1)?.number() ?: multiplier.find(preceding)?.groupValues?.get(1)?.number()
                        ?: if (preceding.endsWith(" five", true)) 5L else 1L
                    if (name.equals("Credit", true) || name.equals("Credits", true) || line.lootColor == "A89000") {
                        credits += count
                        if (isSalvageOrAutoSellLine) {
                            salvageCredits += count
                        }
                    } else if (!name.endsWith(" Gem", true)) {
                        val key = BattleLoot(name, lootKind(name, line.lootColor))
                        if (isSalvageOrAutoSellLine) {
                            salvageLoot[key] = (salvageLoot[key] ?: 0L) + count
                        } else {
                            loot[key] = (loot[key] ?: 0L) + count
                        }
                    }
                }
                classify(raw, castName != null)?.let { result ->
                    val tally = (if (result.isTaken) taken else dealt).getOrPut(result.kind) { Tally() }
                    val damageType = result.type
                    if (damageType == null) tally.extra += result.amount
                    else tally.damage[damageType] = (tally.damage[damageType] ?: 0) + result.amount
                    result.hit?.let { tally.hits.add(it) }
                    if (!result.isTaken && result.kind == BattleDamageKind.Physical && result.hit == BattleHit.Crit) {
                        stacks.add(stack.find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 1)
                    }
                }
            }
            if (groupHasRiddle) riddles++
        }
        return BattleSettlement(
            outcome = outcome,
            round = round,
            battleName = battleName,
            actions = actions,
            turns = turns,
            elapsedMillis = elapsedMillis,
            riddles = riddles,
            sparks = sparks,
            dealt = dealt.mapValues { it.value.finish() },
            taken = taken.mapValues { it.value.finish() },
            critStacks = stacks,
            debuffResists = debuffs,
            spiritShield = spirit,
            basicActions = basic,
            skills = skills,
            items = items,
            exp = exp,
            credits = credits,
            proficiency = proficiency,
            loot = loot,
            lines = groups.flatMap { it.lines },
            salvageLoot = salvageLoot,
            salvageCredits = salvageCredits,
        )
    }

    private data class Classified(
        val isTaken: Boolean, val kind: BattleDamageKind, val amount: Long,
        val type: String?, val hit: BattleHit?,
    )

    private val attackEvidence = rx("""^(?:You|Your offhand attack|Arcane Blow) (?:(?:\d+x-)?(?:crit|hit|glance)|attack)\b| (?:dodges|parries) your attack|its mark\.""")
    private val strike = rx("""\b(?:$type) Strike hits\b""")
    private val physicalDot = rx("""^(?:Bleeding Wound|Spreading Poison)\b""")
    private val magicalDot = rx("""^(?:Burning Soul|Ripened Soul)\b""")
    private val defenses = listOf(
        Triple(rx("""dodges your attack|evades your spell"""), false, BattleHit.Evade),
        Triple(rx("""parries your attack"""), false, BattleHit.Parry),
        Triple(rx("""\bparries\b.*\bdamage\b"""), false, BattleHit.PartialParry),
        Triple(rx("""\bresists, and was\b"""), false, BattleHit.PartialResist),
        Triple(rx("""resists your spell"""), false, BattleHit.Resist),
        Triple(rx("""its mark\.|to connect\."""), false, BattleHit.Miss),
        Triple(rx("""\bYou evade the attack"""), true, BattleHit.Evade),
        Triple(rx("""\b(?:you )?partially parry the attack"""), true, BattleHit.PartialParry),
        Triple(rx("""\b(?:you )?parry the attack"""), true, BattleHit.Parry),
        Triple(rx("""\b(?:you )?partially block\b"""), true, BattleHit.PartialBlock),
        Triple(rx("""\b(?:you )?block (?:and resist |and parry )?the attack"""), true, BattleHit.Block),
        Triple(rx("""\b(?:you )?(?:partially )?resist the attack"""), true, BattleHit.PartialResist),
        Triple(rx("""misses the attack|missing you completely"""), true, BattleHit.Miss),
    )

    private fun classify(raw: String, casting: Boolean): Classified? {
        val typed = typedDamage.find(raw)
        val plain = extraDamage.find(raw)
        val incomingHit = incoming.find(raw)
        val defense = defenses.firstOrNull { it.first.containsMatchIn(raw) }
        val fromPlayer = outgoing.containsMatchIn(raw)
        val counter = raw.startsWith("You counter ", true)
        val spike = raw.startsWith("Your spike shield ", true)
        val perk = strike.containsMatchIn(raw)
        val explosion = raw.contains(" explodes for ", true)
        val physicalDot = physicalDot.containsMatchIn(raw)
        val magicalDot = magicalDot.containsMatchIn(raw)
        val isTaken = incomingHit != null || defense?.second == true
        val supplementary = counter || spike || perk || explosion || physicalDot || magicalDot
        if (!isTaken && !fromPlayer && !supplementary && defense == null) return null
        val kind = when {
            isTaken && (raw.contains(" casts ", true) || raw.equals("You evade the attack.", true)) -> BattleDamageKind.Magical
            isTaken && incomingHit?.value?.startsWith("which", true) == true && !raw.contains(" uses ", true) -> BattleDamageKind.Unclassified
            isTaken -> BattleDamageKind.Physical
            counter || perk || physicalDot -> BattleDamageKind.Physical
            spike || explosion || magicalDot || casting || raw.contains(" your spell", true) || raw.contains(" to connect.", true) -> BattleDamageKind.Magical
            else -> BattleDamageKind.Physical
        }
        val hitResult = if (supplementary || typed == null && plain == null) null else {
            val prefix = raw.substring(0, (typed ?: plain)!!.range.first)
            val verb = hit.findAll(prefix).lastOrNull()?.groupValues?.get(1).orEmpty().lowercase(Locale.ROOT)
            when {
                verb.startsWith("glanc") -> BattleHit.Glance
                verb.startsWith("crit") -> BattleHit.Crit
                else -> BattleHit.Hit
            }
        }
        if (typed == null && plain == null && defense == null) return null
        val damageType = typed?.groupValues?.get(2)?.lowercase(Locale.ROOT)?.let { if (it == "electric") "elec" else it }
        return Classified(isTaken, kind, (typed ?: plain)?.groupValues?.get(1).number(), damageType, defense?.third ?: hitResult)
    }

    private fun lootKind(name: String, color: String?): BattleLootKind = when {
        name.startsWith("Crystal of ", true) || color == "BA05B4" -> BattleLootKind.Crystal
        name.contains("Figurine", true) -> BattleLootKind.Figurine
        HvDictionary.isEquipmentName(name) ||
            (quality.containsMatchIn(name) && !name.endsWith(" Core", true) && !name.endsWith(" Voucher", true)) ->
            BattleLootKind.Equipment
        color == "FF0000" -> BattleLootKind.Material
        color == "254117" || name.contains("Token", true) || name.equals("Soul Fragment", true) -> BattleLootKind.Token
        color == "489EFF" -> BattleLootKind.Food
        color == "0000FF" -> BattleLootKind.Artifact
        color == "461B7E" && !name.contains("World Seed", true) -> BattleLootKind.Trophy
        color == "00B000" || zeroTurn.containsMatchIn(name) || name.contains("World Seed", true) -> BattleLootKind.Consumable
        else -> BattleLootKind.Other
    }

    private class Tally {
        val damage = linkedMapOf<String, Long>()
        val hits = linkedMapOf<BattleHit, Int>()
        var extra = 0L
        fun finish() = BattleDamage(damage.toMap(), hits.toMap(), extra)
    }
    private fun rx(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
    private fun String?.number() = this?.replace(",", "")?.toLongOrNull() ?: 0L
    private fun <T> MutableMap<T, Int>.add(key: T) { this[key] = (this[key] ?: 0) + 1 }
}
