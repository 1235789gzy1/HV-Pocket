package com.hentaiverse.app.core.hv

/**
 * 技能/法术的释放目标类型。
 *
 * HentaiVerse 的 `/json` 动作接口里，目标通过 `target` 字段表达：
 * - 对自身生效的技能固定传 `target = 0`；
 * - 对怪物生效的技能必须传该怪物的 `commit_target` 编号。
 *
 * 过去这个信息只能从战斗页的 `set_friendly_skill` / `set_hostile_skill` onclick 推断，
 * 一旦页面结构变化或技能来自自定义快捷栏，就会误判（典型：逃跑被当成对怪动作而放不出来）。
 */
enum class SkillTarget {
    /** 对自身释放（target = 0）。 */
    SELF,

    /** 对怪物释放（需要有效目标）。 */
    ENEMY,

    /** 未收录，由调用方按页面线索回退判断。 */
    UNKNOWN,
    ;

    val isSelf: Boolean get() = this == SELF
    val isEnemy: Boolean get() = this == ENEMY
}

/**
 * 全局技能目标注册表。
 *
 * 这是全应用唯一的「技能 → 释放目标」判定来源：解析层用它校准 `isFriendly`，
 * 执行层（手动施法、条件规则、快捷宏）用它决定最终提交的 `target`，
 * 因此不会再出现「解析说是友方、提交却带怪物目标」这类互相矛盾的情况。
 *
 * 维护约定：
 * - 新增 HV 技能时，只需在 [BY_ID] 或 [BY_NAME] 里补一条；
 * - 未收录的技能返回 [SkillTarget.UNKNOWN]，调用方应回退到页面线索，而不是猜测。
 */
object SkillTargetRegistry {

    /** 技能 ID → 目标类型（与 HV 的 `#pane_magic` / `#pane_skill` 中的 id 一致）。 */
    val BY_ID: Map<Int, SkillTarget> = buildMap {
        // ── 自身：治疗 ────────────────────────────────────────────────
        put(311, SkillTarget.SELF) // Cure
        put(312, SkillTarget.SELF) // Regen
        put(313, SkillTarget.SELF) // Full-Cure
        // ── 自身：增益 / 护盾 ────────────────────────────────────────
        put(411, SkillTarget.SELF) // Protection
        put(412, SkillTarget.SELF) // Haste
        put(413, SkillTarget.SELF) // Shadow Veil
        put(421, SkillTarget.SELF) // Absorb
        put(422, SkillTarget.SELF) // Spark of Life
        put(423, SkillTarget.SELF) // Spirit Shield
        put(431, SkillTarget.SELF) // Heartseeker
        put(432, SkillTarget.SELF) // Arcane Focus
        // ── 自身：特殊动作（逃跑是「对自己」的 magic 动作，target=0）────
        put(1001, SkillTarget.SELF) // Flee

        // ── 敌方：元素 / 圣 / 暗法术 ────────────────────────────────
        put(111, SkillTarget.ENEMY); put(112, SkillTarget.ENEMY); put(113, SkillTarget.ENEMY)
        put(121, SkillTarget.ENEMY); put(122, SkillTarget.ENEMY); put(123, SkillTarget.ENEMY)
        put(131, SkillTarget.ENEMY); put(132, SkillTarget.ENEMY); put(133, SkillTarget.ENEMY)
        put(141, SkillTarget.ENEMY); put(142, SkillTarget.ENEMY); put(143, SkillTarget.ENEMY)
        put(151, SkillTarget.ENEMY); put(152, SkillTarget.ENEMY); put(153, SkillTarget.ENEMY)
        put(161, SkillTarget.ENEMY); put(162, SkillTarget.ENEMY); put(163, SkillTarget.ENEMY)

        // ── 敌方：减益 / 诅咒 ───────────────────────────────────────
        put(211, SkillTarget.ENEMY) // Drain
        put(212, SkillTarget.ENEMY) // Weaken
        put(213, SkillTarget.ENEMY) // Imperil
        put(221, SkillTarget.ENEMY) // Slow
        put(222, SkillTarget.ENEMY) // Sleep
        put(223, SkillTarget.ENEMY) // Confuse
        put(231, SkillTarget.ENEMY) // Blind
        put(232, SkillTarget.ENEMY) // Silence
        put(233, SkillTarget.ENEMY) // Immobilize

        // ── 敌方：特殊技能 ──────────────────────────────────────────
        put(1011, SkillTarget.ENEMY) // Scan
        put(1101, SkillTarget.ENEMY) // FUS RO DAH
        put(1111, SkillTarget.ENEMY) // Orbital Friendship Cannon
    }

    /** 技能名（小写） → 目标类型：用于 ID 缺失或页面给出中文名时的兜底。 */
    val BY_NAME: Map<String, SkillTarget> = buildMap {
        listOf(
            "cure", "regen", "full-cure", "protection", "haste", "shadow veil",
            "absorb", "spark of life", "spirit shield", "heartseeker", "arcane focus",
            "flee",
        ).forEach { put(it, SkillTarget.SELF) }
        listOf(
            "scan", "fus ro dah", "orbital friendship cannon",
            "drain", "weaken", "imperil", "slow", "sleep", "confuse",
            "blind", "silence", "immobilize",
            "fiery blast", "inferno", "flames of loki",
            "freeze", "blizzard", "fimbulvetr",
            "shockblast", "chained lightning", "wrath of thor",
            "gale", "downburst", "storms of njord",
            "smite", "banishment", "paradise lost",
            "corruption", "disintegrate", "ragnarok",
        ).forEach { put(it, SkillTarget.ENEMY) }
    }

    /** 查询技能目标：ID 优先，其次英文名。 */
    fun resolve(skillId: Int, name: String = ""): SkillTarget {
        BY_ID[skillId]?.let { return it }
        val key = name.trim().lowercase()
        if (key.isNotEmpty()) {
            BY_NAME[key]?.let { return it }
        }
        return SkillTarget.UNKNOWN
    }

    /**
     * 是否是「对自身释放」。
     *
     * @param fallback 注册表未收录时使用的页面推断值（set_friendly_skill 等）。
     */
    fun isSelfCast(skillId: Int, name: String = "", fallback: Boolean = false): Boolean =
        when (resolve(skillId, name)) {
            SkillTarget.SELF -> true
            SkillTarget.ENEMY -> false
            SkillTarget.UNKNOWN -> fallback
        }

    /** 需要怪物目标的技能在无有效目标时应按「不可施放」处理。 */
    fun requiresEnemyTarget(skillId: Int, name: String = ""): Boolean =
        resolve(skillId, name) == SkillTarget.ENEMY
}
