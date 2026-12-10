package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentQuality

/**
 * Equipment Stat Fusion simulator & optimal pairing ("自动搭配") planner.
 *
 * Faithfully implements HentaiVerse's Stat Fusion mechanics and the Beam Search +
 * Peerless-minimization optimizer from `HV 熔装备模拟器.user.js`:
 * - For each base stat key: if `donorVal > mainVal`, base gain is `+2`, else `+1`.
 * - If `mainVal >= 200`, the base gain overflows; otherwise gain is capped at `200 - mainVal`.
 * - Total overflow points are distributed `+1` at a time to the currently lowest `< 200`
 *   stats in ascending order until overflow is exhausted or all stats reach `200`.
 * - Enforces same-equipment-type compatibility so incompatible items are never paired.
 * - Evaluates removing `0..peerlessCount` Peerless donors to find the plan that maximizes
 *   total stat gain, then minimizes fusion steps, then minimizes Peerless items consumed.
 */
object StatFusionPlanner {

    const val MAX_BASE_ROLL = 200
    private const val DEFAULT_BEAM_WIDTH = 150
    private const val DEFAULT_CANDIDATE_WIDTH = 20
    private const val MAX_CHUNK_DEPTH = 20

    data class FusionCandidate(
        val equipId: Long,
        val name: String,
        val quality: EquipmentQuality,
        val baseType: String,
        val attrs: Map<String, Int>,
        val creditsCost: Long = 0L,
        val isProtected: Boolean = false,
        val isPeerless: Boolean = quality == EquipmentQuality.PEERLESS ||
            name.trim().startsWith("Peerless", ignoreCase = true),
    )

    data class StatDelta(
        val key: String,
        val before: Int,
        val gain: Int,
    ) {
        val after: Int get() = before + gain
    }

    data class FusionPreview(
        val newAttrs: Map<String, Int>,
        val changes: Map<String, StatDelta>,
        val totalGain: Int,
    )

    data class PlanStep(
        val stepIndex: Int,
        val donor: FusionCandidate,
        val preview: FusionPreview,
    )

    data class OptimalFusionPlan(
        val startAttrs: Map<String, Int>,
        val finalAttrs: Map<String, Int>,
        val steps: List<PlanStep>,
        val totalGain: Int,
        val peerlessUsed: Int,
        val totalCredits: Long,
        val isMaxed: Boolean,
        val skippedIncompatibleCount: Int = 0,
    )

    private val BASE_ROLL_REGEX = Regex("""Base:\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val HIGHLIGHT_BASE_SUFFIX_REGEX = Regex("""\s*\(Base:\s*\d+\)\s*$""", RegexOption.IGNORE_CASE)
    private val LEADING_NUM_REGEX = Regex("""^\+?\d+\s+""")
    private val PHYSICAL_DAMAGE_NAMES = setOf(
        "Crushing Damage",
        "Slashing Damage",
        "Piercing Damage",
        "Void Damage",
        "Attack Damage",
        "Physical Damage",
    )
    private val QUALIFIED_GROUPS = setOf("Spell Damage", "Damage Mitigation")

    /**
     * Extract a canonical `statKey -> baseRoll` map from a parsed [EquipmentDetail].
     */
    fun extractBaseStats(detail: EquipmentDetail?): Map<String, Int> {
        if (detail == null) return emptyMap()
        val result = linkedMapOf<String, Int>()

        // 1. Direct highlights (e.g. "+905 Crushing Damage (Base: 176)")
        detail.highlights.forEach { line ->
            val baseMatch = BASE_ROLL_REGEX.find(line) ?: return@forEach
            val baseVal = baseMatch.groupValues[1].toIntOrNull() ?: return@forEach
            val rawLabel = line.replace(HIGHLIGHT_BASE_SUFFIX_REGEX, "").trim()
            val key = normalizeStatKey(rawLabel, groupTitle = null)
            if (key.isNotBlank()) {
                result[key] = baseVal
            }
        }

        // 2. Combat stats (.ex)
        detail.combatStats.forEach { entry ->
            val baseVal = entry.baseRoll?.let { BASE_ROLL_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                ?: return@forEach
            val key = normalizeStatKey(entry.label, groupTitle = null)
            if (key.isNotBlank()) {
                result[key] = baseVal
            }
        }

        // 3. Stat groups (.ep)
        detail.statGroups.forEach { group ->
            group.entries.forEach { entry ->
                val baseVal = entry.baseRoll?.let { BASE_ROLL_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                    ?: return@forEach
                val key = normalizeStatKey(entry.label, groupTitle = group.title)
                if (key.isNotBlank()) {
                    result[key] = baseVal
                }
            }
        }

        return result
    }

    /**
     * Extract base equipment type (e.g. "willow staff", "phase robe") for same-type verification.
     * Prefers [groupLabel] from HV's `#equiplist` `<tr class="eqtplabel">` when available.
     */
    fun extractBaseEquipmentType(name: String, groupLabel: String = ""): String {
        val g = groupLabel.trim()
        if (g.isNotBlank()) return g.lowercase()
        val withoutSuffix = name.trim().substringBefore(" of ", missingDelimiterValue = name.trim())
        val tokens = withoutSuffix.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        // Drop leading quality word if present
        val startIdx = if (EquipmentQuality.fromName(tokens[0]) != EquipmentQuality.UNKNOWN) 1 else 0
        val remaining = tokens.drop(startIdx)
        if (remaining.isEmpty()) return ""
        // Known 2-word base types (e.g. "Willow Staff", "Phase Robe", "Force Shield", "Tower Shield",
        // "Great Maul", "Battle Axe", "Tower Shield", "Plate Cuirass", etc.)
        return if (remaining.size >= 2) {
            remaining.takeLast(2).joinToString(" ").lowercase()
        } else {
            remaining.last().lowercase()
        }
    }

    /**
     * Check whether [donor] is type-compatible with [target] for Stat Fusion.
     * Both must be different items, have non-empty base stats, match base equipment type when known,
     * and share the same base stat keys.
     */
    fun isCompatibleDonor(target: FusionCandidate, donor: FusionCandidate): Boolean {
        if (donor.equipId == target.equipId) return false
        if (target.attrs.isEmpty() || donor.attrs.isEmpty()) return false
        if (target.baseType.isNotBlank() && donor.baseType.isNotBlank() &&
            !target.baseType.equals(donor.baseType, ignoreCase = true)
        ) {
            return false
        }
        // Donors of the same equipment type share the same base stat keys
        return donor.attrs.keys == target.attrs.keys
    }

    /**
     * Calculate the exact single-step Stat Fusion result of sacrificing [donorAttrs] into [mainAttrs].
     */
    fun calcPreview(
        mainAttrs: Map<String, Int>,
        donorAttrs: Map<String, Int>,
        attrKeys: List<String> = mainAttrs.keys.toList(),
    ): FusionPreview {
        val actualAdds = linkedMapOf<String, Int>()
        var totalOverflow = 0

        for (key in attrKeys) {
            val mainVal = mainAttrs[key] ?: 0
            val fuseVal = donorAttrs[key] ?: 0
            val baseGain = if (fuseVal > mainVal) 2 else 1
            val actualGain: Int
            val overflow: Int
            if (mainVal >= MAX_BASE_ROLL) {
                actualGain = 0
                overflow = baseGain
            } else {
                val maxPossible = MAX_BASE_ROLL - mainVal
                actualGain = minOf(baseGain, maxPossible)
                overflow = 0
            }
            actualAdds[key] = actualGain
            totalOverflow += overflow
        }

        var remainingOverflow = totalOverflow
        while (remainingOverflow > 0) {
            val currentValues = attrKeys.associateWith { key -> (mainAttrs[key] ?: 0) + (actualAdds[key] ?: 0) }
            val sortedKeys = attrKeys.sortedBy { currentValues[it] ?: 0 }
            var assignedThisRound = 0
            for (key in sortedKeys) {
                if (remainingOverflow <= 0) break
                if ((currentValues[key] ?: 0) < MAX_BASE_ROLL) {
                    actualAdds[key] = (actualAdds[key] ?: 0) + 1
                    remainingOverflow -= 1
                    assignedThisRound += 1
                }
            }
            if (assignedThisRound == 0) break
        }

        val newAttrs = linkedMapOf<String, Int>()
        val changes = linkedMapOf<String, StatDelta>()
        var totalGain = 0
        for (key in attrKeys) {
            val mainVal = mainAttrs[key] ?: 0
            val gain = actualAdds[key] ?: 0
            newAttrs[key] = mainVal + gain
            changes[key] = StatDelta(key = key, before = mainVal, gain = gain)
            totalGain += gain
        }

        return FusionPreview(
            newAttrs = newAttrs,
            changes = changes,
            totalGain = totalGain,
        )
    }

    fun isMaxed(attrs: Map<String, Int>): Boolean =
        attrs.isNotEmpty() && attrs.values.all { it >= MAX_BASE_ROLL }

    /**
     * Find the optimal ordered fusion sequence for [target] from [allDonors].
     *
     * @param includeProtected whether `🛡️` protected donors may be included in the plan.
     * @param minimizePeerless if true, sweeps removing `0..peerlessCount` Peerless donors (matching
     *        `HV 熔装备模拟器.user.js`'s `autoFusion()`) to prefer plans using fewer Peerless items.
     */
    fun findOptimalPlan(
        target: FusionCandidate,
        allDonors: List<FusionCandidate>,
        includeProtected: Boolean = false,
        minimizePeerless: Boolean = true,
        beamWidth: Int = DEFAULT_BEAM_WIDTH,
        candidateWidth: Int = DEFAULT_CANDIDATE_WIDTH,
    ): OptimalFusionPlan {
        if (target.attrs.isEmpty() || isMaxed(target.attrs)) {
            return OptimalFusionPlan(
                startAttrs = target.attrs,
                finalAttrs = target.attrs,
                steps = emptyList(),
                totalGain = 0,
                peerlessUsed = 0,
                totalCredits = 0L,
                isMaxed = isMaxed(target.attrs),
            )
        }

        val compatible = mutableListOf<FusionCandidate>()
        var skippedIncompatible = 0
        for (donor in allDonors) {
            if (donor.equipId == target.equipId) continue
            if (!includeProtected && donor.isProtected) continue
            if (isCompatibleDonor(target, donor)) {
                compatible += donor
            } else {
                skippedIncompatible++
            }
        }

        if (compatible.isEmpty()) {
            return OptimalFusionPlan(
                startAttrs = target.attrs,
                finalAttrs = target.attrs,
                steps = emptyList(),
                totalGain = 0,
                peerlessUsed = 0,
                totalCredits = 0L,
                isMaxed = false,
                skippedIncompatibleCount = skippedIncompatible,
            )
        }

        val attrKeys = target.attrs.keys.toList()
        val peerlessList = compatible.filter { it.isPeerless }
        val maxRemove = if (minimizePeerless) peerlessList.size else 0

        data class SimResult(
            val steps: List<PlanStep>,
            val finalAttrs: Map<String, Int>,
            val totalGain: Int,
            val peerlessUsed: Int,
            val totalCredits: Long,
        )

        var bestResult: SimResult? = null

        for (removeCount in 0..maxRemove) {
            val excludedIds = if (removeCount > 0) {
                peerlessList.take(removeCount).map { it.equipId }.toHashSet()
            } else {
                emptySet()
            }
            val pool = if (excludedIds.isEmpty()) compatible else compatible.filter { it.equipId !in excludedIds }
            if (pool.isEmpty()) continue

            val sim = simulateFusionPlan(
                startAttrs = target.attrs,
                attrKeys = attrKeys,
                donors = pool,
                beamWidth = beamWidth,
                candidateWidth = candidateWidth,
            )
            val candidate = SimResult(
                steps = sim.first,
                finalAttrs = sim.second,
                totalGain = sim.first.sumOf { it.preview.totalGain },
                peerlessUsed = sim.first.count { it.donor.isPeerless },
                totalCredits = sim.first.sumOf { it.donor.creditsCost },
            )
            if (bestResult == null || isBetterResult(candidate.totalGain, candidate.steps.size, candidate.peerlessUsed, bestResult.totalGain, bestResult.steps.size, bestResult.peerlessUsed)) {
                bestResult = candidate
            }
        }

        val winner = bestResult ?: return OptimalFusionPlan(
            startAttrs = target.attrs,
            finalAttrs = target.attrs,
            steps = emptyList(),
            totalGain = 0,
            peerlessUsed = 0,
            totalCredits = 0L,
            isMaxed = false,
            skippedIncompatibleCount = skippedIncompatible,
        )

        return OptimalFusionPlan(
            startAttrs = target.attrs,
            finalAttrs = winner.finalAttrs,
            steps = winner.steps,
            totalGain = winner.totalGain,
            peerlessUsed = winner.peerlessUsed,
            totalCredits = winner.totalCredits,
            isMaxed = isMaxed(winner.finalAttrs),
            skippedIncompatibleCount = skippedIncompatible,
        )
    }

    private fun isBetterResult(
        gainA: Int,
        stepsA: Int,
        peerlessA: Int,
        gainB: Int,
        stepsB: Int,
        peerlessB: Int,
    ): Boolean {
        if (gainA != gainB) return gainA > gainB
        if (stepsA != stepsB) return stepsA < stepsB
        return peerlessA < peerlessB
    }

    private fun simulateFusionPlan(
        startAttrs: Map<String, Int>,
        attrKeys: List<String>,
        donors: List<FusionCandidate>,
        beamWidth: Int,
        candidateWidth: Int,
    ): Pair<List<PlanStep>, Map<String, Int>> {
        var currentAttrs = startAttrs
        var remaining = donors
        val path = mutableListOf<PlanStep>()

        while (!isMaxed(currentAttrs) && remaining.isNotEmpty()) {
            val chunk = findBestChunk(
                startAttrs = currentAttrs,
                attrKeys = attrKeys,
                donors = remaining,
                beamWidth = beamWidth,
                candidateWidth = candidateWidth,
            )
            if (chunk.isEmpty()) break

            val usedIds = HashSet<Long>(chunk.size)
            for (donor in chunk) {
                if (donor.equipId in usedIds) continue
                val preview = calcPreview(currentAttrs, donor.attrs, attrKeys)
                if (preview.totalGain <= 0) break
                currentAttrs = preview.newAttrs
                usedIds += donor.equipId
                path += PlanStep(
                    stepIndex = path.size + 1,
                    donor = donor,
                    preview = preview,
                )
                if (isMaxed(currentAttrs)) break
            }
            if (usedIds.isEmpty()) break
            remaining = remaining.filter { it.equipId !in usedIds }
        }

        return path to currentAttrs
    }

    private class BeamNode(
        val attrs: Map<String, Int>,
        val remaining: List<FusionCandidate>,
        val score: Int,
        val length: Int,
        val parent: BeamNode?,
        val chosenDonor: FusionCandidate?,
    )

    private fun findBestChunk(
        startAttrs: Map<String, Int>,
        attrKeys: List<String>,
        donors: List<FusionCandidate>,
        beamWidth: Int,
        candidateWidth: Int,
    ): List<FusionCandidate> {
        val depth = minOf(MAX_CHUNK_DEPTH, donors.size)
        var beam = listOf(
            BeamNode(
                attrs = startAttrs,
                remaining = donors,
                score = 0,
                length = 0,
                parent = null,
                chosenDonor = null,
            )
        )

        var bestCompleted: BeamNode? = null

        for (d in 0 until depth) {
            val next = ArrayList<BeamNode>(beam.size * minOf(candidateWidth, donors.size))

            for (state in beam) {
                if (isMaxed(state.attrs)) {
                    if (bestCompleted == null ||
                        state.score > bestCompleted.score ||
                        (state.score == bestCompleted.score && state.length < bestCompleted.length)
                    ) {
                        bestCompleted = state
                    }
                    continue
                }

                val allScored = state.remaining
                    .map { donor -> donor to calcPreview(state.attrs, donor.attrs, attrKeys) }
                    .filter { it.second.totalGain > 0 }
                    .sortedByDescending { it.second.totalGain }
                val ranked = if (allScored.size <= candidateWidth) {
                    allScored
                } else {
                    val padSlots = minOf(5, candidateWidth / 4)
                    val topCount = candidateWidth - padSlots
                    val top = allScored.take(topCount)
                    val topIds = top.mapTo(HashSet(top.size)) { it.first.equipId }
                    // Include lowest-tier / padding candidates so "pad low first, finish high" paths are explored
                    val pads = allScored.asReversed()
                        .asSequence()
                        .filter { it.first.equipId !in topIds }
                        .take(padSlots)
                        .toList()
                    top + pads
                }

                for ((donor, preview) in ranked) {
                    if (preview.totalGain <= 0) continue
                    val nextNode = BeamNode(
                        attrs = preview.newAttrs,
                        remaining = state.remaining.filter { it.equipId != donor.equipId },
                        score = state.score + preview.totalGain,
                        length = state.length + 1,
                        parent = state,
                        chosenDonor = donor,
                    )
                    if (isMaxed(nextNode.attrs)) {
                        if (bestCompleted == null ||
                            nextNode.score > bestCompleted.score ||
                            (nextNode.score == bestCompleted.score && nextNode.length < bestCompleted.length)
                        ) {
                            bestCompleted = nextNode
                        }
                    }
                    next += nextNode
                }
            }

            if (next.isEmpty()) break

            // Deduplicate identical (attrs, remainingIds) states, keeping higher score / shorter length
            val dedup = HashMap<String, BeamNode>(next.size)
            for (node in next) {
                val key = buildStateKey(attrKeys, node.attrs, node.remaining)
                val existing = dedup[key]
                if (existing == null ||
                    node.score > existing.score ||
                    (node.score == existing.score && node.length < existing.length)
                ) {
                    dedup[key] = node
                }
            }

            beam = dedup.values
                .sortedWith(compareByDescending<BeamNode> { it.score }.thenBy { it.length })
                .take(beamWidth)
        }

        val bestFromBeam = beam.minWithOrNull(
            compareByDescending<BeamNode> { it.score }.thenBy { it.length }
        )
        val best = when {
            bestCompleted == null -> bestFromBeam
            bestFromBeam == null -> bestCompleted
            bestCompleted.score > bestFromBeam.score -> bestCompleted
            bestCompleted.score == bestFromBeam.score && bestCompleted.length <= bestFromBeam.length -> bestCompleted
            else -> bestFromBeam
        } ?: return emptyList()

        val steps = ArrayList<FusionCandidate>(best.length)
        var cur: BeamNode? = best
        while (cur?.chosenDonor != null) {
            steps += cur.chosenDonor
            cur = cur.parent
        }
        steps.reverse()
        return steps
    }

    private fun buildStateKey(
        attrKeys: List<String>,
        attrs: Map<String, Int>,
        remaining: List<FusionCandidate>,
    ): String = buildString(attrKeys.size * 4 + remaining.size * 10) {
        attrKeys.forEachIndexed { idx, key ->
            if (idx > 0) append(',')
            append(attrs[key] ?: 0)
        }
        append('|')
        remaining.forEachIndexed { idx, donor ->
            if (idx > 0) append(',')
            append(donor.equipId)
        }
    }

    private fun normalizeStatKey(rawLabel: String, groupTitle: String?): String {
        var name = rawLabel.trim()
            .replace(LEADING_NUM_REGEX, "")
            .removePrefix("+")
            .trim()
        if (name in PHYSICAL_DAMAGE_NAMES) {
            return "Physical Damage"
        }
        val group = groupTitle?.trim().orEmpty()
        if (group in QUALIFIED_GROUPS && name.isNotBlank()) {
            return "$group: $name"
        }
        return name
    }
}
