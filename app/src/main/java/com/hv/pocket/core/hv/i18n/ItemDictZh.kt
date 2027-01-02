package com.hv.pocket.core.hv.i18n

/**
 * 物品中文词库与物品功能说明（消耗品、材料、水晶、奖杯、圣遗物、公仔、怪物用品等）。
 *
 * 维护指南：
 *  - 新增物品名称：在 [itemsPart1] / [itemsPart2] 中添加 "English Name" to "中文名"
 *  - 新增物品说明：在 [descriptions] 中添加 "english name" to ("中文说明" to "English desc")
 *  - 纯编译期静态表 + 按需 lazy 索引，零 I/O 与 JSON 解析开销
 */
internal object ItemDictZh {

    /** 英文原名 -> 简洁中文名（437+ 条）。 */
    val items: Map<String, String> by lazy {
        buildMap(460) {
            putAll(itemsPart1())
            putAll(itemsPart2())
        }
    }

    val itemsLower: Map<String, String> by lazy { items.mapKeys { it.key.lowercase() } }
    val itemsNoSpace: Map<String, String> by lazy { items.mapKeys { it.key.lowercase().replace(" ", "") } }
    /** 无空格小写 -> 标准英文原名（用于战斗界面图片字体还原物品名）。 */
    val canonicalNameByNoSpace: Map<String, String> by lazy {
        items.keys.associateBy { it.lowercase().replace(" ", "") }
    }

    /** 奖杯与等级礼券的祭坛献祭等级（T2~T10），key 为小写英文原名。 */
    val trophyTiers: Map<String, Int> = mapOf(
        // T2 奖杯
        "manbearpig tail" to 2,
        "holy hand grenade of antioch" to 2,
        "mithra's flower" to 2,
        "dalek voicebox" to 2,
        "lock of blue hair" to 2,
        // T3 奖杯 & 铜礼券
        "bunny-girl costume" to 3,
        "hinamatsuri doll" to 3,
        "broken glasses" to 3,
        "bronze coupon" to 3,
        // T4 奖杯
        "sapling" to 4,
        "black t-shirt" to 4,
        // T5 奖杯 & 银礼券
        "unicorn horn" to 5,
        "silver coupon" to 5,
        // T6 奖杯
        "noodly appendage" to 6,
        // T7 礼券 & 灵签
        "gold coupon" to 7,
        "festival coupon" to 7,
        "shrine fortune" to 7,
        // T8 白金礼券
        "platinum coupon" to 8,
        // T10 无双凭证
        "peerless voucher" to 10,
    )

    val trophyTiersNoSpace: Map<String, Int> by lazy {
        trophyTiers.entries.associate { (k, v) -> k.replace(" ", "") to v }
    }

    val descriptions: Map<String, Pair<String, String>> = mapOf(
        // 消耗品（恢复类）
        "health draught" to (
            "持续回复一定量的生命，持续50回合。" to
                "Provides a long-lasting health restoration effect (50 turns)."
            ),
        "health potion" to (
            "立刻回复大量的生命。" to
                "Instantly restores a large amount of health."
            ),
        "health elixir" to (
            "生命值全满，并持续回复一定量的生命，持续100回合。" to
                "Fully restores health, and grants a long-lasting health restoration effect (100 turns)."
            ),
        "mana draught" to (
            "持续回复一定量的魔力值，持续50回合。" to
                "Provides a long-lasting mana restoration effect (50 turns)."
            ),
        "mana potion" to (
            "立刻回复一定量的魔力值。" to
                "Instantly restores a moderate amount of mana."
            ),
        "mana elixir" to (
            "魔力值全满，并持续回复一定量的魔力值，持续100回合。" to
                "Fully restores mana, and grants a long-lasting mana restoration effect (100 turns)."
            ),
        "spirit draught" to (
            "持续回复一定量的灵力值，持续50回合。" to
                "Provides a long-lasting spirit restoration effect (50 turns)."
            ),
        "spirit potion" to (
            "立刻回复一定量的灵力值。" to
                "Instantly restores a moderate amount of spirit."
            ),
        "spirit elixir" to (
            "灵力值全满，并持续回复一定量的灵力值，持续100回合。" to
                "Fully restores spirit, and grants a long-lasting spirit restoration effect (100 turns)."
            ),
        "last elixir" to (
            "生命、魔力、灵力全满，并同时产生三种饮剂的效果，持续100回合。" to
                "Fully restores all vitals, and grants long-lasting restoration effects (100 turns)."
            ),
        "energy drink" to (
            "恢复10点体力（上限99）；战斗中使用另附带10回合每回合+10%灵力与斗气。" to
                "Restores 10 Stamina (max 99); in battle also boosts Overcharge & Spirit by 10% for 10 turns."
            ),
        "caffeinated candy" to (
            "恢复5点体力（上限99）；战斗中使用另附带5回合每回合+10%灵力与斗气。" to
                "Restores 5 Stamina (max 99); in battle also boosts Overcharge & Spirit by 10% for 5 turns."
            ),
        "flower vase" to (
            "持续50回合大幅提升攻击/魔法伤害、命中、暴击、回避与抵抗率。" to
                "Greatly boosts attack/magic damage, accuracy, crit, evade, and resist for 50 turns."
            ),
        "bubble-gum" to (
            "持续50回合攻击和魔法伤害提升100%，必定命中且必定暴击。" to
                "Boosts attack and magic damage by 100% with guaranteed hits and crits for 50 turns."
            ),
        // 元素魔药
        "infusion of flames" to (
            "获得 +25% 火焰抗性与 +25% 额外火焰魔法伤害，持续50回合。" to
                "+25% Fire resistance and +25% Fire magic damage for 50 turns."
            ),
        "infusion of frost" to (
            "获得 +25% 冰冷抗性与 +25% 额外冰冷魔法伤害，持续50回合。" to
                "+25% Cold resistance and +25% Cold magic damage for 50 turns."
            ),
        "infusion of lightning" to (
            "获得 +25% 闪电抗性与 +25% 额外闪电魔法伤害，持续50回合。" to
                "+25% Elec resistance and +25% Elec magic damage for 50 turns."
            ),
        "infusion of storms" to (
            "获得 +25% 疾风抗性与 +25% 额外疾风魔法伤害，持续50回合。" to
                "+25% Wind resistance and +25% Wind magic damage for 50 turns."
            ),
        "infusion of divinity" to (
            "获得 +25% 神圣抗性与 +25% 额外神圣魔法伤害，持续50回合。" to
                "+25% Holy resistance and +25% Holy magic damage for 50 turns."
            ),
        "infusion of darkness" to (
            "获得 +25% 黑暗抗性与 +25% 额外黑暗魔法伤害，持续50回合。" to
                "+25% Dark resistance and +25% Dark magic damage for 50 turns."
            ),
        // 卷轴
        "scroll of swiftness" to (
            "使用后产生加速（60%加速）效果，持续100回合。" to
                "Grants the Haste effect (100 turns)."
            ),
        "scroll of protection" to (
            "使用后产生保护（50%减伤）效果，持续100回合。" to
                "Grants the Protection effect (100 turns)."
            ),
        "scroll of the avatar" to (
            "使用后产生加速和保护效果，持续200回合。" to
                "Grants Haste and Protection with twice the normal duration (200 turns)."
            ),
        "scroll of absorption" to (
            "使用后获得吸收（100%触发）效果，持续100回合。" to
                "Grants the Absorb effect (100 turns)."
            ),
        "scroll of shadows" to (
            "使用后产生暗影面纱（提升25%回避值）效果，持续100回合。" to
                "Grants the Shadow Veil effect (100 turns)."
            ),
        "scroll of life" to (
            "使用后产生生命火花（受到致命伤害后消耗25%基础SP并以50%最大生命复活）效果，持续100回合。" to
                "Grants the Spark of Life effect (100 turns)."
            ),
        "scroll of the gods" to (
            "同时产生吸收、暗影面纱与生命火花效果，持续200回合。" to
                "Grants Absorb, Shadow Veil, and Spark of Life with twice the normal duration (200 turns)."
            ),
        // 怪物实验室用品
        "monster cuisine" to (
            "高级怪物食物，在怪物实验室喂养怪物以大幅降低饥饿度。" to
                "Fine monster food used in the Monster Lab to reduce hunger."
            ),
        "monster chow" to (
            "基础怪物食物，在怪物实验室喂养怪物以降低饥饿度。" to
                "Basic monster food used in the Monster Lab to reduce hunger."
            ),
        "happy pills" to (
            "在怪物实验室使用以提升怪物心情（Morale）。" to
                "Used in the Monster Lab to boost monster Morale."
            ),
        "chaos token" to (
            "用于怪物实验室解锁新槽位及进行令牌加点（寻宝/潜力等）。" to
                "Used in the Monster Lab to unlock slots and upgrade token stats."
            ),
        // 常见水晶
        "crystal of vigor" to ("在怪物实验室融合以提升怪物力量。" to "Fuse with a monster to increase Strength."),
        "crystal of finesse" to ("在怪物实验室融合以提升怪物灵巧。" to "Fuse with a monster to increase Dexterity."),
        "crystal of swiftness" to ("在怪物实验室融合以提升怪物敏捷。" to "Fuse with a monster to increase Agility."),
        "crystal of fortitude" to ("在怪物实验室融合以提升怪物体质。" to "Fuse with a monster to increase Endurance."),
        "crystal of cunning" to ("在怪物实验室融合以提升怪物智力。" to "Fuse with a monster to increase Intelligence."),
        "crystal of knowledge" to ("在怪物实验室融合以提升怪物智慧。" to "Fuse with a monster to increase Wisdom."),
        "crystal of flames" to ("在怪物实验室融合以提升怪物火焰抗性。" to "Fuse with a monster to increase Fire Resistance."),
        "crystal of frost" to ("在怪物实验室融合以提升怪物冰冷抗性。" to "Fuse with a monster to increase Cold Resistance."),
        "crystal of lightning" to ("在怪物实验室融合以提升怪物闪电抗性。" to "Fuse with a monster to increase Electrical Resistance."),
        "crystal of tempest" to ("在怪物实验室融合以提升怪物疾风抗性。" to "Fuse with a monster to increase Wind Resistance."),
        "crystal of devotion" to ("在怪物实验室融合以提升怪物神圣抗性。" to "Fuse with a monster to increase Holy Resistance."),
        "crystal of corruption" to ("在怪物实验室融合以提升怪物黑暗抗性。" to "Fuse with a monster to increase Dark Resistance."),
        // 圣遗物与强化材料
        "precursor artifact" to (
            "古代文明技术结晶，在雪花祭坛献祭可获得材料与货币奖励。" to
                "An ancient artifact. Hand in at the Shrine of Snowflake for materials & credits."
            ),
        "catalyst" to (
            "用于锻造坊升级与修复装备的催化剂，每次使用消耗一个。" to
                "Catalytic substance required for upgrading and repairing equipment in the forge."
            ),
        "soul fragment" to (
            "在锻造坊中用于将装备永久灵魂绑定，使其随等级成长。" to
                "Used in the forge to permanently soulbind an equipment piece so it levels with you."
            ),
        "scrap cloth" to ("零碎布料，用于修复布甲类装备。" to "Scrap cloth used to repair equipment."),
        "scrap leather" to ("零碎皮革，用于修复轻甲类装备。" to "Scrap leather used to repair equipment."),
        "scrap metal" to ("零碎金属，用于修复重甲与武器。" to "Scrap metal used to repair equipment."),
        "scrap wood" to ("零碎木材，用于修复法杖与盾牌。" to "Scrap wood used to repair equipment."),
        "energy cell" to (
            "充斥奥术能量的圆柱体，用于为护身符与先进装备供电。" to
                "Filled with magitech energy; used to power charms and advanced equipment."
            ),
        // 奖杯与无双凭证（来自 Hentaiverse 汉化脚本）
        "manbearpig tail" to (
            "不会再有人熊猪扩散浩劫、破坏和融化的极地冰帽了。（等级2奖杯）" to
                "No longer will MBP spread havoc, destruction, and melted polar ice caps."
            ),
        "holy hand grenade of antioch" to (
            "在一只杀人兔的巢穴里发现的未爆弹。（等级2奖杯）" to
                "You found this item in the lair of a White Bunneh. It appears to be a dud."
            ),
        "mithra's flower" to (
            "击败小猫娘后她送你的紫丁香，很显然这品种是她的最爱。（等级2奖杯）" to
                "A Lilac flower given to you by a Mithra when you defeated her."
            ),
        "dalek voicebox" to (
            "从戴立克的残骸里取出来的音箱。（等级2奖杯）" to
                "Taken from the destroyed remains of a Dalek shell."
            ),
        "lock of blue hair" to (
            "击败泉此方后获得的蓝发，闻起来像蒂沐蝶洗发精的味道。（等级2奖杯）" to
                "Given to you by Konata when you defeated her. It smells of Timotei."
            ),
        "bunny-girl costume" to (
            "击败朝比奈后获得的兔女郎装，不要告诉别人你有穿过。（等级3奖杯）" to
                "Given to you by Mikuru when you defeated her. If you wear it, keep it to yourself."
            ),
        "hinamatsuri doll" to (
            "击败朝仓凉子后获得的人形，你决定取名叫朝仓。（等级3奖杯）" to
                "Given to you by Ryouko when you defeated her. You decided to name it Achakura."
            ),
        "broken glasses" to (
            "击败长门有希后获得的眼镜，她不戴眼镜时看起来好多了。（等级3奖杯）" to
                "Given to you by Yuki when you defeated her. She looked better without them anyway."
            ),
        "sapling" to (
            "一棵来自世界树 Yggdrasil 的树苗。（等级4奖杯）" to
                "A sapling from Yggdrasil, the World Tree."
            ),
        "black t-shirt" to (
            "一件100%纯棉黑色T恤，正面写着“战胜了现实后，我就得到了这么一件T恤衫”。（等级4奖杯）" to
                "A plain black 100% cotton T-Shirt."
            ),
        "unicorn horn" to (
            "从隐形粉红独角兽头上取下来的角，轻若空气但你确信它是真实存在的。（等级5奖杯）" to
                "An Invisible Pink Unicorn Horn taken from the Invisible Pink Unicorn."
            ),
        "noodly appendage" to (
            "一条用飞行意大利面怪物身上的面团做成的营养附肢。（等级6奖杯）" to
                "A nutritious pasta-based appendage from the Flying Spaghetti Monster."
            ),
        "precursor necklace" to (
            "一条以镀镍先驱者内存条作为吊坠的项链。曾一度身价高不可攀、备受追捧，而在大崩盘之后，人们习惯把它们改造成满是锯齿、根本没法戴的饰品。" to
                "A necklace with a nickel-plated precursor memory module used as a pendant. Once prized (and priced) above all else, after the Great Collapse it became customary to turn these into accessories too jaggedy to wear."
            ),
        "peerless voucher" to (
            "可自由选择部位兑换一件免费灵魂绑定无双装备的凭证，由雪花女神赠予虔诚的信徒。（等级10）" to
                "A voucher for a free soulbound Peerless equipment piece of your choice."
            ),
        "bronze coupon" to ("在 E-Hentai 活跃排行榜获得的铜礼券，献祭作用与奖杯相同。（等级3）" to "Toplist Reward coupon (Tier 3)."),
        "silver coupon" to ("在 E-Hentai 活跃排行榜获得的银礼券，献祭作用与奖杯相同。（等级5）" to "Toplist Reward coupon (Tier 5)."),
        "gold coupon" to ("在 E-Hentai 活跃排行榜获得的黄金礼券，献祭作用与奖杯相同。（等级7）" to "Toplist Reward coupon (Tier 7)."),
        "platinum coupon" to ("在 E-Hentai 活跃排行榜获得的白金礼券，献祭作用与奖杯相同。（等级8）" to "Toplist Reward coupon (Tier 8)."),
        "festival coupon" to ("战利与丰收节日期间获得的节日礼券，献祭给雪花可换取额外战利品。（等级7）" to "Festival coupon for bonus loot at the Shrine."),
        "shrine fortune" to ("特殊的神社灵签，献祭给雪花可换取随机奖励。（等级7）" to "A special omikuji you can offer to Snowflake."),
        // 小马公仔（收藏品，献祭可获 1 粘合剂 + 1~3 高阶素材）
        "twilight sparkle figurine" to ("NO.1 暮光闪闪的 1/10 比例公仔。最可爱、最聪明、最全能的小马（萍琪如是说）。" to "A 1/10th scale figurine of Twilight Sparkle."),
        "rainbow dash figurine" to ("NO.2 云宝黛西的 1/10 比例公仔。杰出的飞行员，拥有它让你酷上 20%。" to "A 1/10th scale figurine of Rainbow Dash."),
        "applejack figurine" to ("NO.3 苹果杰克的 1/10 比例公仔。最忠诚可靠的小马，苹果农庄创始马。" to "A 1/10th scale figurine of Applejack."),
        "fluttershy figurine" to ("NO.4 小蝶的 1/10 比例公仔。小马镇动物的保姆，喜欢幼龙、害怕大龙。" to "A 1/10th scale figurine of Fluttershy."),
        "pinkie pie figurine" to ("NO.5 萍琪派的 1/10 比例公仔。著名的杯子蛋糕行家，只想让大家永远保持笑容。" to "A 1/10th scale figurine of Pinkie Pie."),
        "rarity figurine" to ("NO.6 瑞瑞的 1/10 比例公仔。时尚与品味的女主宰，枕头大战也能保持优雅。" to "A 1/10th scale figurine of Rarity."),
        "trixie figurine" to ("NO.7 崔克茜的 1/10 比例公仔。失去篷车后偷偷与暮光闪闪住在图书馆中。" to "A 1/10th scale figurine of The Great and Powerful Trixie."),
        "princess celestia figurine" to ("NO.8 塞拉斯蒂亚公主的 1/10 比例公仔。厌倦皇家争吵后迷上了互换袜子。" to "A 1/10th scale figurine of Princess Celestia."),
        "princess luna figurine" to ("NO.9 露娜公主的 1/10 比例公仔。结束千年放逐后因偷塞拉斯蒂亚的袜子被禁足。" to "A 1/10th scale figurine of Princess Luna."),
        "apple bloom figurine" to ("NO.10 小苹花的 1/10 比例公仔。苹果杰克的小妹，附带自绘可爱标志套装。" to "A 1/10th scale figurine of Apple Bloom."),
        "scootaloo figurine" to ("NO.11 飞板璐的 1/10 比例公仔。云宝黛西铁杆迷妹，可爱标志十字军成员。" to "A 1/10th scale figurine of Scootaloo."),
        "sweetie belle figurine" to ("NO.12 甜贝儿的 1/10 比例公仔。瑞瑞的小妹，附带 100% 蠢布料晚礼服配件。" to "A 1/10th scale figurine of Sweetie Belle."),
        "big macintosh figurine" to ("NO.13 大麦克的 1/10 比例公仔。苹果杰克的大哥，大力马与应用数学专家。" to "A 1/10th scale figurine of Big Macintosh."),
        "spitfire figurine" to ("NO.14 飞火的 1/10 比例公仔。惊奇闪电队长，云宝黛西的偶像，实际上不会吐火。" to "A 1/10th scale figurine of Spitfire."),
        "derpy hooves figurine" to ("NO.15 小呆的 1/10 比例公仔。小马镇邮差马，热衷通过猛吃马芬刺激经济。" to "A 1/10th scale figurine of Derpy Hooves."),
        "lyra heartstrings figurine" to ("NO.16 天琴心弦的 1/10 比例公仔。拥有 26 个可动关节与可拆卸独角兽角。" to "A 1/10th scale figurine of Lyra Heartstrings."),
        "octavia figurine" to ("NO.17 奥塔维亚的 1/10 比例公仔。著名大提琴家。" to "A 1/10th scale figurine of Octavia."),
        "zecora figurine" to ("NO.18 泽科拉的 1/10 比例公仔。来自远方的神秘斑马，乐于调制魔药相助。" to "A 1/10th scale figurine of Zecora."),
        "cheerilee figurine" to ("NO.19 车厘子的 1/10 比例公仔。小马镇最有爱心的老师。" to "A 1/10th scale figurine of Cheerilee."),
        "vinyl scratch figurine" to ("NO.20 维尼尔的 1/10 比例摇头公仔。原版 DJ P0n-3，奥塔维亚的音乐对手。" to "A 1/10th scale bobblehead figurine of Vinyl Scratch."),
        "daring do figurine" to ("NO.21 无畏天马的 1/10 比例公仔。畅销冒险小说主角，云宝黛西最爱的角色。" to "A 1/10th scale figurine of Daring Do."),
        "doctor whooves figurine" to ("NO.22 神秘博士的 1/10 比例公仔。不是医生，曾因评价苹果与苹果杰克蹄斗。" to "A 1/10th scale figurine of Doctor Whooves."),
        "berry punch figurine" to ("NO.23 酸梅酒的 1/10 比例公仔。小马镇万年酒鬼，闻起来有淡淡果酒香。" to "A 1/10th scale figurine of Berry Punch."),
        "bon-bon figurine" to ("NO.24 糖糖的 1/10 比例公仔。常与天琴心弦同行，每次听见她声音都不同。" to "A 1/10th scale figurine of Bon-Bon."),
        "fluffle puff figurine" to ("NO.25 毛毛马的 1/10 比例毛茸茸玩偶。让人想永远躺在上面。" to "A 1/10th scale fluffy figurine of Fluffle Puff."),
        "angel bunny figurine" to ("NO.26 天使兔的等身大玩偶。小蝶忠实且易怒的宠物、万能助理与报时器。" to "A lifesize figurine of Angel Bunny."),
        "gummy figurine" to ("NO.27 嘎米的等身大玩偶。萍琪的短吻鳄宠物，常潜伏在浴缸里。" to "A lifesize figurine of Gummy."),
    )


    private fun itemsPart1(): Map<String, String> = mapOf(
        "Health Gem" to "生命宝石",
        "Mana Gem" to "魔力宝石",
        "Spirit Gem" to "灵力宝石",
        "Mystic Gem" to "神秘宝石",
        "Health Potion" to "生命药水",
        "Health Draught" to "生命饮剂",
        "Health Elixir" to "生命秘药",
        "Mana Potion" to "法力药水",
        "Mana Draught" to "法力饮剂",
        "Mana Elixir" to "法力秘药",
        "Spirit Potion" to "灵力药水",
        "Spirit Draught" to "灵力饮剂",
        "Spirit Elixir" to "灵力秘药",
        "Last Elixir" to "终极秘药",
        "Energy Drink" to "能量饮料",
        "Caffeinated Candy" to "咖啡因糖果",
        "Soul Stone" to "灵魂石",
        "Flower Vase" to "花瓶",
        "Bubble-Gum" to "泡泡糖",
        "Infusion of Darkness" to "黑暗魔药",
        "Infusion of Divinity" to "神圣魔药",
        "Infusion of Storms" to "风暴魔药",
        "Infusion of Lightning" to "闪电魔药",
        "Infusion of Frost" to "冰冷魔药",
        "Infusion of Flames" to "火焰魔药",
        "Infusion of Gaia" to "盖亚魔药",
        "Soul Fragments" to "灵魂碎片",
        "Soul Fragment" to "灵魂碎片",
        "Scroll of Swiftness" to "加速卷轴",
        "Scroll of the Avatar" to "化身卷轴",
        "Scroll of Shadows" to "幻影卷轴",
        "Scroll of Absorption" to "吸收卷轴",
        "Scroll of Life" to "生命卷轴",
        "Scroll of Protection" to "保护卷轴",
        "Scroll of the Gods" to "神之卷轴",
        "Crystal of Vigor" to "力量水晶",
        "Crystal of Finesse" to "灵巧水晶",
        "Crystal of Swiftness" to "敏捷水晶",
        "Crystal of Fortitude" to "体质水晶",
        "Crystal of Cunning" to "智力水晶",
        "Crystal of Knowledge" to "智慧水晶",
        "Crystal of Flames" to "火焰水晶",
        "Crystal of Frost" to "冰冻水晶",
        "Crystal of Lightning" to "闪电水晶",
        "Crystal of Tempest" to "疾风水晶",
        "Crystal of Devotion" to "神圣水晶",
        "Crystal of Corruption" to "暗黑水晶",
        "Crystal of Quintessence" to "灵魂水晶",
        "Monster Edibles" to "怪物食品",
        "Monster Chow" to "怪物饲料",
        "Monster Cuisine" to "怪物料理",
        "Happy Pills" to "快乐药丸",
        "Low-Grade Cloth" to "低级布料",
        "Mid-Grade Cloth" to "中级布料",
        "High-Grade Cloth" to "高级布料",
        "Low-Grade Leather" to "低级皮革",
        "Mid-Grade Leather" to "中级皮革",
        "High-Grade Leather" to "高级皮革",
        "Low-Grade Metals" to "低级金属",
        "Mid-Grade Metals" to "中级金属",
        "High-Grade Metals" to "高级金属",
        "Low-Grade Wood" to "低级木材",
        "Mid-Grade Wood" to "中级木材",
        "High-Grade Wood" to "高级木材",
        "Scrap Metal" to "金属废料",
        "Scrap Leather" to "皮革废料",
        "Scrap Wood" to "木材废料",
        "Scrap Cloth" to "废布料",
        "Energy Cell" to "能量元",
        "Defense Matrix Modulator" to "力场碎片(盾)",
        "Repurposed Actuator" to "动力碎片(重)",
        "Shade Fragment" to "暗影碎片(轻)",
        "Crystallized Phazon" to "相位碎片(布)",
        "Voidseeker Shard" to "虚空碎片",
        "Featherweight Shard" to "羽毛碎片",
        "Aether Shard" to "以太碎片",
        "Amnesia Shard" to "重铸碎片",
        "Blood Token" to "鲜血令牌",
        "Token of Blood" to "鲜血令牌",
        "Chaos Token" to "混沌令牌",
        "Precursor Artifact" to "古遗物",
        "ManBearPig Tail" to "人熊猪的尾巴",
        "Mithra's Flower" to "猫人族的花",
        "Holy Hand Grenade of Antioch" to "安提阿的神圣手榴弹",
        "Dalek Voicebox" to "戴立克音箱",
        "Lock of Blue Hair" to "一绺蓝发",
        "Bunny-Girl Costume" to "兔女郎装",
        "Hinamatsuri Doll" to "雏人形",
        "Broken Glasses" to "破碎的眼镜",
        "Sapling" to "树苗",
        "Black T-Shirt" to "黑色Ｔ恤",
        "Unicorn Horn" to "独角兽的角",
        "Noodly Appendage" to "面条般的附肢",
        "Precursor Necklace" to "先驱者项链",
        "Festival Coupon" to "节日礼券",
        "Charm Pouch" to "护符袋",
        "Lesser Featherweight Charm" to "小型轻羽护符",
        "Greater Featherweight Charm" to "大型轻羽护符",
        "Lesser Fire Strike Charm" to "小型火焰打击护符",
        "Greater Fire Strike Charm" to "大型火焰打击护符",
        "Lesser Cold Strike Charm" to "小型冰霜打击护符",
        "Greater Cold Strike Charm" to "大型冰霜打击护符",
        "Lesser Lightning Strike Charm" to "小型闪电打击护符",
        "Greater Lightning Strike Charm" to "大型闪电打击护符",
        "Lesser Wind Strike Charm" to "小型疾风打击护符",
        "Greater Wind Strike Charm" to "大型疾风打击护符",
        "Lesser Holy Strike Charm" to "小型神圣打击护符",
        "Greater Holy Strike Charm" to "大型神圣打击护符",
        "Lesser Dark Strike Charm" to "小型黑暗打击护符",
        "Greater Dark Strike Charm" to "大型黑暗打击护符",
        "Lesser Capacitor Charm" to "小型魔力护符",
        "Greater Capacitor Charm" to "大型魔力护符",
        "Lesser Juggernaut Charm" to "小型生命护符",
        "Greater Juggernaut Charm" to "大型生命护符",
        "Lesser Butcher Charm" to "小型攻击伤害护符",
        "Greater Butcher Charm" to "大型攻击伤害护符",
        "Lesser Fatality Charm" to "小型攻击暴击伤害护符",
        "Greater Fatality Charm" to "大型攻击暴击伤害护符",
        "Lesser Overpower Charm" to "小型反招架护符",
        "Greater Overpower Charm" to "大型反招架护符",
        "Lesser Swiftness Charm" to "小型攻速护符",
        "Greater Swiftness Charm" to "大型攻速护符",
        "Lesser Annihilator Charm" to "小型魔法暴击伤害护符",
        "Greater Annihilator Charm" to "大型魔法暴击伤害护符",
        "Lesser Archmage Charm" to "小型魔法伤害护符",
        "Greater Archmage Charm" to "大型魔法伤害护符",
        "Lesser Economizer Charm" to "小型魔力消耗减免护符",
        "Greater Economizer Charm" to "大型魔力消耗减免护符",
        "Lesser Penetrator Charm" to "小型反抵抗护符",
        "Greater Penetrator Charm" to "大型反抵抗护符",
        "Lesser Spellweaver Charm" to "小型施法速度护符",
        "Greater Spellweaver Charm" to "大型施法速度护符",
        "Lesser Cold-proof Charm" to "小型冰抗护符",
        "Greater Cold-proof Charm" to "大型冰抗护符",
        "Lesser Dark-proof Charm" to "小型暗抗护符",
        "Greater Dark-proof Charm" to "大型暗抗护符",
        "Lesser Lightning-proof Charm" to "小型电抗护符",
        "Greater Lightning-proof Charm" to "大型电抗护符",
        "Lesser Fire-proof Charm" to "小型火抗护符",
        "Greater Fire-proof Charm" to "大型火抗护符",
        "Lesser Holy-proof Charm" to "小型圣抗护符",
        "Greater Holy-proof Charm" to "大型圣抗护符",
        "Lesser Wind-proof Charm" to "小型风抗护符",
        "Greater Wind-proof Charm" to "大型风抗护符",
        "Lesser Voidseeker Charm" to "小型虚空祝福护符",
        "Greater Voidseeker Charm" to "大型虚空祝福护符",
        "Lesser Aether Charm" to "小型以太护符",
        "Greater Aether Charm" to "大型以太护符",
        "Lesser Hollowforged Charm" to "小型虚空升华护符",
        "Greater Hollowforged Charm" to "大型虚空升华护符",
        "World Seed" to "世界之种",
        "World Seeds" to "世界之种",
        "Golden Lottery Ticket" to "黄金彩票券",
        "Golden Lottery Tickets" to "黄金彩票券",
        "Token of Bloods" to "鲜血令牌",
        "Chaos Tokens" to "混沌令牌",
        "Binding of Slaughter" to "粘合剂·基础攻击伤害",
        "Binding of Balance" to "粘合剂·物理命中率",
        "Binding of Isaac" to "粘合剂·物理暴击率",
        "Binding of Destruction" to "粘合剂·基础魔法伤害",
        "Binding of Focus" to "粘合剂·魔法命中率",
        "Binding of Friendship" to "粘合剂·魔法暴击率",
        "Binding of Protection" to "粘合剂·物理减伤",
        "Binding of Warding" to "粘合剂·魔法减伤",
        "Binding of the Fleet" to "粘合剂·回避率",
        "Binding of the Barrier" to "粘合剂·格挡率",
        "Binding of the Nimble" to "粘合剂·招架率",
        "Binding of Negation" to "粘合剂·抵抗率",
        "Binding of the Ox" to "粘合剂·力量",
        "Binding of the Raccoon" to "粘合剂·灵巧",
        "Binding of the Cheetah" to "粘合剂·敏捷",
        "Binding of the Turtle" to "粘合剂·体质",
        "Binding of the Fox" to "粘合剂·智力",
        "Binding of the Owl" to "粘合剂·智慧",
        "Binding of the Elementalist" to "粘合剂·元素魔法熟练度",
        "Binding of the Heaven-sent" to "粘合剂·神圣魔法熟练度",
        "Binding of the Demon-fiend" to "粘合剂·黑暗魔法熟练度",
        "Binding of the Curse-weaver" to "粘合剂·减益魔法熟练度",
        "Binding of the Earth-walker" to "粘合剂·增益魔法熟练度",
        "Binding of Surtr" to "粘合剂·火焰魔法伤害",
        "Binding of Niflheim" to "粘合剂·冰冷魔法伤害",
        "Binding of Mjolnir" to "粘合剂·闪电魔法伤害",
        "Binding of Freyr" to "粘合剂·疾风魔法伤害",
        "Binding of Heimdall" to "粘合剂·神圣魔法伤害",
        "Binding of Fenrir" to "粘合剂·黑暗魔法伤害",
        "Binding of Dampening" to "粘合剂·打击减伤",
        "Binding of Stoneskin" to "粘合剂·斩击减伤",
        "Binding of Deflection" to "粘合剂·刺击减伤",
        "Binding of the Fire-eater" to "粘合剂·火焰减伤",
        "Binding of the Frost-born" to "粘合剂·冰冷减伤",
        "Binding of the Thunder-child" to "粘合剂·闪电减伤",
        "Binding of the Wind-waker" to "粘合剂·疾风减伤",
        "Binding of the Thrice-blessed" to "粘合剂·神圣减伤",
        "Binding of the Spirit-ward" to "粘合剂·黑暗减伤",
        "Wispy Catalyst" to "纤细催化剂",
        "Diluted Catalyst" to "稀释催化剂",
        "Regular Catalyst" to "平凡催化剂",
        "Robust Catalyst" to "稳健催化剂",
        "Vibrant Catalyst" to "活力催化剂",
        "Coruscating Catalyst" to "闪耀催化剂",
        "Legendary Weapon Core" to "传奇武器核心",
        "Peerless Weapon Core" to "无双武器核心",
        "Legendary Staff Core" to "传奇法杖核心",
        "Peerless Staff Core" to "无双法杖核心",
        "Legendary Armor Core" to "传奇护甲核心",
        "Peerless Armor Core" to "无双护甲核心",
        "Twilight Sparkle Figurine" to "暮光闪闪公仔",
        "Rainbow Dash Figurine" to "云宝黛西公仔",
        "Applejack Figurine" to "苹果杰克公仔",
        "Fluttershy Figurine" to "小蝶公仔",
        "Pinkie Pie Figurine" to "萍琪派公仔",
        "Rarity Figurine" to "瑞瑞公仔",
        "Trixie Figurine" to "崔克茜公仔",
        "Princess Celestia Figurine" to "塞拉斯蒂亚公主公仔",
        "Princess Luna Figurine" to "露娜公主公仔",
        "Apple Bloom Figurine" to "小苹花公仔",
        "Scootaloo Figurine" to "飞板璐公仔",
        "Sweetie Belle Figurine" to "甜贝儿公仔",
        "Big Macintosh Figurine" to "大麦克公仔",
    )

    private fun itemsPart2(): Map<String, String> = mapOf(
        "Spitfire Figurine" to "飞火公仔",
        "Derpy Hooves Figurine" to "小呆公仔",
        "Lyra Heartstrings Figurine" to "天琴心弦公仔",
        "Octavia Figurine" to "奥塔维亚公仔",
        "Zecora Figurine" to "泽科拉公仔",
        "Cheerilee Figurine" to "车厘子公仔",
        "Vinyl Scratch Figurine" to "维尼尔公仔",
        "Daring Do Figurine" to "无畏天马公仔",
        "Doctor Whooves Figurine" to "神秘博士公仔",
        "Berry Punch Figurine" to "酸梅酒公仔",
        "Bon-Bon Figurine" to "糖糖公仔",
        "Fluffle Puff Figurine" to "毛毛马公仔",
        "Angel Bunny Figurine" to "天使兔公仔",
        "Gummy Figurine" to "嘎米公仔",
        "Mithril Charm Pouch" to "秘银护符袋(T3)",
        "Kevlar Charm Pouch" to "凯夫拉护符袋(T2)",
        "Silk Charm Pouch" to "丝绸护符袋(T1)",
        "Mithril Pouch" to "秘银护符袋(T3)",
        "Kevlar Pouch" to "凯夫拉护符袋(T2)",
        "Silk Pouch" to "丝绸护符袋(T1)",
        "Bronze Coupon" to "铜礼券",
        "Silver Coupon" to "银礼券",
        "Gold Coupon" to "黄金礼券",
        "Platinum Coupon" to "白金礼券",
        "Peerless Voucher" to "无双凭证",
        "Priceless Ming Vase" to "无价的明朝瓷器",
        "Grue" to "格鲁",
        "Seven-Leafed Clover" to "七叶幸运草",
        "Rabbit's Foot" to "幸运兔脚",
        "Wirts Leg" to "维特之脚",
        "Shark-Mounted Laser" to "装在鲨鱼头上的激光枪",
        "BFG9000" to "BFG9000",
        "Railgun" to "磁道炮",
        "Flame Thrower" to "火焰喷射器",
        "Small Nuke" to "小型核武",
        "Chainsaw Oil" to "电锯油",
        "Chainsaw Fuel" to "电锯燃油",
        "Chainsaw Chain" to "电锯链",
        "Chainsaw Safety Manual" to "电锯安全手册",
        "Chainsaw Repair Guide" to "电锯维修指南",
        "Chainsaw Guide Bar" to "电锯导板",
        "ASHPD Portal Gun" to "光圈科技传送门手持发射器",
        "Smart Bomb" to "炸弹机器人",
        "Tesla Coil" to "电光塔",
        "Vorpal Blade Hilt" to "斩龙剑的剑柄",
        "Crystal Jiggy" to "水晶拼图",
        "Fiber-Optic Xmas Tree" to "光纤圣诞树",
        "Decorative Pony Sled" to "小马雪橇装饰品",
        "Hearth Warming Lantern" to "暖心节灯笼",
        "Mayan Desk Calendar" to "马雅桌历",
        "Fiber-Optic Tree of Harmony" to "光纤谐律之树",
        "Crystal Snowman" to "水晶雪人",
        "Annoying Dog" to "烦人的狗",
        "Iridium Sprinkler" to "铱制洒水器",
        "Robo Rabbit Head" to "机器兔子头",
        "Easter Egg" to "复活节彩蛋",
        "Red Ponyfeather" to "红色天马羽毛",
        "Orange Ponyfeather" to "橙色天马羽毛",
        "Yellow Ponyfeather" to "黄色天马羽毛",
        "Green Ponyfeather" to "绿色天马羽毛",
        "Blue Ponyfeather" to "蓝色天马羽毛",
        "Indigo Ponyfeather" to "靛色天马羽毛",
        "Violet Ponyfeather" to "紫色天马羽毛",
        "Twinkling Snowflake" to "闪闪发光(Twinkling)的雪花",
        "Glittering Snowflake" to "闪闪发光(Glittering)的雪花",
        "Shimmering Snowflake" to "闪闪发光(Shimmering)的雪花",
        "Gleaming Snowflake" to "闪闪发光(Gleaming)的雪花",
        "Sparkling Snowflake" to "闪闪发光(Sparkling)的雪花",
        "Glinting Snowflake" to "闪闪发光(Glinting)的雪花",
        "Scintillating Snowflake" to "闪闪发光(Scintillating)的雪花",
        "Altcoin" to "山寨币",
        "LiteCoin" to "莱特币",
        "DogeCoin" to "多吉币",
        "PeerCoin" to "点点币",
        "FlappyCoin" to "象素鸟币",
        "VertCoin" to "绿币",
        "AuroraCoin" to "极光币",
        "DarkCoin" to "暗黑币",
        "Ancient Server Part" to "古老的服务器零组件",
        "Server Motherboard" to "服务器主板",
        "Server CPU Module" to "服务器中央处理器模组",
        "Server RAM Module" to "服务器主内存模组",
        "Server Chassis" to "服务器机壳",
        "Server Network Card" to "服务器网络卡",
        "Server Hard Drive" to "服务器硬盘",
        "Server Power Supply" to "服务器电源供应器",
        "Chicken Figurines" to "小鸡公仔",
        "Red Chicken Figurine" to "红色小鸡公仔",
        "Orange Chicken Figurine" to "橙色小鸡公仔",
        "Yellow Chicken Figurine" to "黄色小鸡公仔",
        "Green Chicken Figurine" to "绿色小鸡公仔",
        "Blue Chicken Figurine" to "蓝色小鸡公仔",
        "Indigo Chicken Figurine" to "靛色小鸡公仔",
        "Violet Chicken Figurine" to "紫色小鸡公仔",
        "Ancient Fruit Smoothies" to "古老的水果冰沙",
        "Ancient Lemon" to "古代柠檬",
        "Ancient Plum" to "古代李子",
        "Ancient Kiwi" to "古代奇异果",
        "Ancient Mulberry" to "古代桑葚",
        "Ancient Blueberry" to "古代蓝莓",
        "Ancient Strawberry" to "古代草莓",
        "Ancient Orange" to "古代橙子",
        "Aggravating Spelling Error" to "严重的拼写错误",
        "Exasperating Spelling Error" to "恼人的拼写错误",
        "Galling Spelling Error" to "恼怒的拼写错误",
        "Infuriating Spelling Error" to "激怒的拼写错误",
        "Irking Spelling Error" to "忿怒的拼写错误",
        "Vexing Spelling Error" to "烦恼的拼写错误",
        "Riling Spelling Error" to "愤怒的拼写错误",
        "Manga Category Button" to "漫画类别按钮",
        "Doujinshi Category Button" to "同人志类别按钮",
        "Artist CG Category Button" to "画师CG类别按钮",
        "Western Category Button" to "西方类别按钮",
        "Image Set Category Button" to "图集类别按钮",
        "Game CG Category Button" to "游戏CG类别按钮",
        "Non-H Category Button" to "非H类别按钮",
        "Cosplay Category Button" to "Cosplay类别按钮",
        "Asian Porn Category Button" to "亚洲色情类别按钮",
        "Misc Category Button" to "杂项类别按钮",
        "Hoarded Hand Sanitizer" to "库存的洗手液",
        "Hoarded Disinfecting Wipes" to "库存的消毒湿巾",
        "Hoarded Face Masks" to "库存的口罩",
        "Hoarded Toilet Paper" to "库存的厕纸",
        "Hoarded Dried Pasta" to "库存的干面",
        "Hoarded Canned Goods" to "库存的罐头",
        "Hoarded Powdered Milk" to "库存的奶粉",
        "Red Vaccine Vial" to "红色疫苗瓶",
        "Orange Vaccine Vial" to "橙色疫苗瓶",
        "Yellow Vaccine Vial" to "黄色疫苗瓶",
        "Green Vaccine Vial" to "绿色疫苗瓶",
        "Blue Vaccine Vial" to "蓝色疫苗瓶",
        "Indigo Vaccine Vial" to "靛色疫苗瓶",
        "Violet Vaccine Vial" to "紫色疫苗瓶",
        "Core Carrying Bag" to "核心携带包",
        "Core Display Stand" to "核心展示架",
        "Core Ornament Set" to "核心饰品套装",
        "Core Maintenance Set" to "核心维护套装",
        "Core Wall-Mount Display" to "核心壁挂显示器",
        "Core LED Illumination" to "核心LED照明",
        "Search Engine Crankshaft" to "搜索引擎曲轴",
        "Search Engine Carburetor" to "搜索引擎化油器",
        "Search Engine Piston" to "搜索引擎活塞",
        "Search Engine Manifold" to "搜索引擎歧管",
        "Search Engine Distributor" to "搜索引擎分电器",
        "Search Engine Water Pump" to "搜索引擎水泵",
        "Search Engine Oil Filter" to "搜索引擎机油滤清器",
        "Search Engine Spark Plug" to "搜索引擎火花塞",
        "Search Engine Valve" to "搜索引擎阀门",
        "Abstract Art of Fire Hydrants" to "抽象艺术消防栓",
        "Abstract Art of Staircases" to "抽象艺术楼梯",
        "Abstract Art of Bridges" to "抽象艺术桥梁",
        "Abstract Art of Traffic Lights" to "抽象艺术红绿灯",
        "Abstract Art of Bicycles" to "抽象艺术自行车",
        "Abstract Art of Tractors" to "抽象艺术拖拉机",
        "Abstract Art of Busses" to "抽象艺术公交车",
        "Abstract Art of Motorcycles" to "抽象艺术摩托车",
        "Abstract Art of Crosswalks" to "抽象艺术人行道",
        "Fluffy Ear Headband" to "毛绒发带",
        "White Fluffy Tail" to "毛绒白尾巴",
        "Black Latex Top" to "黑色乳胶上衣",
        "Black Latex Gloves" to "黑色乳胶手套",
        "Black High Heels" to "黑色高跟鞋",
        "Black Fishnet Stockings" to "黑色渔网袜",
        "Black Underwear" to "黑色内衣",
        "Choker and Bowtie" to "项圈与领带",
        "Bunny Girl: Fluffy Ear Headband" to "兔女郎装扮：毛绒发带",
        "Bunny Girl: White Fluffy Tail" to "兔女郎装扮：毛绒白尾巴",
        "Bunny Girl: Black Latex Top" to "兔女郎装扮：黑色乳胶上衣",
        "Bunny Girl: Black Latex Gloves" to "兔女郎装扮：黑色乳胶手套",
        "Bunny Girl: Black High Heels" to "兔女郎装扮：黑色高跟鞋",
        "Bunny Girl: Black Fishnet Stockings" to "兔女郎装扮：黑色渔网袜",
        "Bunny Girl: Black Underwear" to "兔女郎装扮：黑色内衣",
        "Bunny Girl: Choker and Bowtie" to "兔女郎装扮：项圈与领带",
        "Wispy Catalyst - Final Edition" to "纤细催化剂·终极版",
        "Diluted Catalyst - Final Edition" to "稀释催化剂·终极版",
        "Regular Catalyst - Final Edition" to "平凡催化剂·终极版",
        "Robust Catalyst - Final Edition" to "稳健催化剂·终极版",
        "Vibrant Catalyst - Final Edition" to "活力催化剂·终极版",
        "Coruscating Catalyst - Final Edition" to "闪耀催化剂·终极版",
        "Mysterious Box" to "神秘宝盒",
        "Solstice Gift" to "冬至赠礼",
        "Stocking Stuffers" to "圣诞袜小礼物",
        "Tenbora's Box" to "天菠拉的盒子",
        "Shimmering Present" to "微光闪动的礼品",
        "Potato Battery" to "马铃薯电池",
        "RealPervert Badge" to "真-变态胸章",
        "Rainbow Egg" to "彩虹蛋",
        "Colored Egg" to "彩绘蛋",
        "Raptor Jesus" to "猛禽耶稣",
        "Gift Pony" to "礼品小马",
        "Faux Rainbow Mane Cap" to "人造彩虹鬃毛帽",
        "Pegasopolis Emblem" to "天马族徽",
        "Fire Keeper Soul" to "防火女的灵魂",
        "Crystalline Galanthus" to "结晶雪花莲",
        "Sense of Self-Satisfaction" to "自我满足感",
        "Six-Lock Box" to "六道锁盒子",
        "Golden One-Bit Coin" to "金色一比特硬币",
        "USB ASIC Miner" to "随身型特定应用积体电路挖矿机",
        "Reindeer Antlers" to "驯鹿鹿角",
        "Ancient Porn Stash" to "古老的色情隐藏档案",
        "VPS Hosting Coupon" to "虚拟专用服务器代管优惠券",
        "Heart Locket" to "心型盒坠",
        "Holographic Rainbow Projector" to "全像式彩虹投影机",
        "Pot of Gold" to "黄金罐",
        "Dinosaur Egg" to "恐龙蛋",
        "Precursor Smoothie Blender" to "旧世界冰沙机",
        "Rainbow Smoothie" to "彩虹冰沙",
        "Mysterious Tooth" to "神秘的牙齿",
        "Grammar Nazi Armband" to "语法纳粹臂章",
        "Abstract Wire Sculpture" to "抽象线雕",
        "Delicate Flower" to "娇嫩的花朵",
        "Assorted Coins" to "什锦硬币",
        "Coin Collector's Guide" to "硬币收藏家指南",
        "Iron Heart" to "钢铁之心",
        "Shrine Fortune" to "神社灵签",
        "Plague Mask" to "瘟疫面具",
        "Annoying Gun" to "烦人的枪",
        "Vaccine Certificate" to "疫苗证明",
        "Barrel" to "酒桶",
        "CoreCare Starter Kit" to "核心服务工具套件",
        "Star Compass" to "星罗盘",
        "Museum Ticket" to "博物馆门票",
        "Idol Fan Starter Pack" to "偶像粉丝入门包",
        "AI-Based Captcha Solver" to "基于AI的验证码解答器",
        "Vintage Paper Tag" to "复古的纸质标签",
        "Marten Pelt" to "貂皮",
        "Snowflake Bunny Girl Figure" to "兔女郎雪花女神公仔",
        "Bath Salts" to "浴盐",
        "Collector's Catalyst Cabinet" to "收藏家的催化剂储藏柜",
        "Tokens of Blood" to "鲜血令牌",
        "Silk Pouch" to "丝绸护符袋(T1)",
        "Kevlar Pouch" to "凯夫拉护符袋(T2)",
        "Mithril Pouch" to "秘银护符袋(T3)",
        "Crystal Pack" to "水晶包",
        "Caffeinated Candies" to "咖啡因糖果",
        "Energy Drinks" to "能量饮料",
    )

}