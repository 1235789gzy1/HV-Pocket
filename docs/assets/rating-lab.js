(() => {
  'use strict';

  const STORAGE_KEY = 'hv_pocket_rating_lab_records_v1';
  const REVIEWER_KEY = 'hv_pocket_rating_lab_reviewer_v1';

  // ── 1. HV Wiki 品质规则（对照 ehwiki Detailed_Equip_Characteristics）────
  const QUALITIES = [
    { id: 'Crude',       zh: '粗糙', cls: 'crude',       tier: 1, prefixChance: 0.00, suffixChance: 0.00 },
    { id: 'Fair',        zh: '普通', cls: 'fair',        tier: 2, prefixChance: 0.00, suffixChance: 0.00 },
    { id: 'Average',     zh: '中等', cls: 'average',     tier: 3, prefixChance: 0.00, suffixChance: 0.50 },
    { id: 'Superior',    zh: '上等', cls: 'superior',    tier: 4, prefixChance: 0.25, suffixChance: 1.00 },
    { id: 'Exquisite',   zh: '精良', cls: 'exquisite',   tier: 5, prefixChance: 0.45, suffixChance: 1.00 },
    { id: 'Magnificent', zh: '史诗', cls: 'magnificent', tier: 6, prefixChance: 0.70, suffixChance: 1.00 },
    { id: 'Legendary',   zh: '传奇', cls: 'legendary',   tier: 7, prefixChance: 1.00, suffixChance: 1.00 },
    { id: 'Peerless',    zh: '无双', cls: 'peerless',    tier: 8, prefixChance: 1.00, suffixChance: 1.00 },
  ];

  // ── 2. 前缀 / 后缀词库 ─────────────────────────────────────────────
  const PREFIXES = {
    Ethereal:    { zh: '虚空', eff: '虚空伤/无负重干涉' },
    Fiery:       { zh: '灼热', eff: '火伤+' },
    Arctic:      { zh: '极寒', eff: '冰伤+' },
    Shocking:    { zh: '闪电', eff: '电伤+' },
    Tempestuous: { zh: '疾风', eff: '风伤+' },
    Hallowed:    { zh: '神圣', eff: '圣伤+' },
    Demonic:     { zh: '恶魔', eff: '暗伤+' },
    Charged:     { zh: '充能', eff: '施速+' },
    Frugal:      { zh: '节能', eff: '魔耗-' },
    Radiant:     { zh: '魔光', eff: '法伤+' },
    Mystic:      { zh: '神秘', eff: '法爆伤+' },
    Agile:       { zh: '迅敏', eff: '攻速+' },
    Savage:      { zh: '残暴', eff: '攻暴伤+' },
    Reinforced:  { zh: '加固', eff: '斩打刺减伤+' },
    Shielding:   { zh: '盾化', eff: '格挡+' },
    Mithril:     { zh: '秘银', eff: '负重-25%' },
    Ruby:        { zh: '红宝石', eff: '火抗+' },
    Cobalt:      { zh: '钴石', eff: '冰抗+' },
    Amber:       { zh: '琥珀', eff: '电抗+' },
    Jade:        { zh: '翡翠', eff: '风抗+' },
    Zircon:      { zh: '锆石', eff: '圣抗+' },
    Onyx:        { zh: '缟玛瑙', eff: '暗抗+' },
  };

  const SUFFIXES = {
    'of Slaughter':         { key: 'Slaughter',      zh: '杀戮',   eff: '攻击+' },
    'of Balance':           { key: 'Balance',        zh: '平衡',   eff: '命中暴伤+' },
    'of the Nimble':        { key: 'Nimble',         zh: '灵活',   eff: '招架+' },
    'of Swiftness':         { key: 'Swiftness',      zh: '迅捷',   eff: '攻速+' },
    'of the Battlecaster':  { key: 'Battlecaster',   zh: '战法师', eff: '魔耗-魔命+无干涉' },
    'of Focus':             { key: 'Focus',          zh: '专注',   eff: '魔命+法暴伤+魔耗-' },
    'of Destruction':       { key: 'Destruction',    zh: '毁灭',   eff: '法伤+' },
    'of the Vampire':       { key: 'Vampire',        zh: '吸血鬼', eff: '吸血压血' },
    'of the Illithid':      { key: 'Illithid',       zh: '汲灵',   eff: '吸魔' },
    'of the Banshee':       { key: 'Banshee',        zh: '女妖',   eff: '吸灵' },
    'of the Elementalist':  { key: 'Elementalist',   zh: '元素使', eff: '元素熟练+' },
    'of the Heaven-sent':   { key: 'Heaven-sent',    zh: '天堂',   eff: '神圣熟练+' },
    'of the Demon-fiend':   { key: 'Demon-fiend',    zh: '恶魔',   eff: '黑暗熟练+' },
    'of the Curse-weaver':  { key: 'Curse-weaver',   zh: '织咒者', eff: '减益熟练+' },
    'of the Earth-walker':  { key: 'Earth-walker',   zh: '地行者', eff: '增益熟练+' },
    'of the Arcanist':      { key: 'Arcanist',       zh: '秘法',   eff: '智/慧/魔命+减干涉' },
    'of Surtr':             { key: 'Surtr',          zh: '苏尔特', eff: '火法伤+' },
    'of Niflheim':          { key: 'Niflheim',       zh: '尼芙菲姆', eff: '冰法伤+' },
    'of Mjolnir':           { key: 'Mjolnir',        zh: '妙尔尼尔', eff: '电法伤+' },
    'of Freyr':             { key: 'Freyr',          zh: '弗瑞尔', eff: '风法伤+' },
    'of Heimdall':          { key: 'Heimdall',       zh: '海姆达尔', eff: '圣法伤+' },
    'of Fenrir':            { key: 'Fenrir',         zh: '芬里尔', eff: '暗法伤+' },
    'of the Barrier':       { key: 'Barrier',        zh: '屏障',   eff: '格挡+' },
    'of Protection':        { key: 'Protection',     zh: '保护',   eff: '物减伤+' },
    'of Warding':           { key: 'Warding',        zh: '护佑',   eff: '魔减伤+' },
    'of Dampening':         { key: 'Dampening',      zh: '抑制',   eff: '打减伤+' },
    'of Stoneskin':         { key: 'Stoneskin',      zh: '石肤',   eff: '斩减伤+' },
    'of Deflection':        { key: 'Deflection',     zh: '偏转',   eff: '刺减伤+' },
    'of Negation':          { key: 'Negation',       zh: '否定',   eff: '抵抗+' },
    'of the Shadowdancer':  { key: 'Shadowdancer',   zh: '影武者', eff: '闪避+物暴伤+' },
    'of the Fleet':         { key: 'Fleet',          zh: '轻捷',   eff: '闪避+' },
    'of the Ox':            { key: 'Ox',             zh: '公牛',   eff: '力量+' },
    'of the Raccoon':       { key: 'Raccoon',        zh: '浣熊',   eff: '灵巧+' },
    'of the Cheetah':       { key: 'Cheetah',        zh: '猎豹',   eff: '敏捷+' },
    'of the Turtle':        { key: 'Turtle',         zh: '乌龟',   eff: '体质+' },
    'of the Fox':           { key: 'Fox',            zh: '狐狸',   eff: '智力+' },
    'of the Owl':           { key: 'Owl',            zh: '猫头鹰', eff: '智慧+' },
    'of the Fire-eater':    { key: 'Fire-eater',     zh: '吞火者', eff: '火抗+' },
    'of the Frost-born':    { key: 'Frost-born',     zh: '冰诞者', eff: '冰抗+' },
    'of the Thunder-child': { key: 'Thunder-child',  zh: '雷之子', eff: '电抗+' },
    'of the Wind-waker':    { key: 'Wind-waker',     zh: '驭风者', eff: '风抗+' },
    'of the Thrice-blessed':{ key: 'Thrice-blessed', zh: '恩典',   eff: '圣抗+' },
    'of the Spirit-ward':   { key: 'Spirit-ward',    zh: '魂护',   eff: '暗抗+' },
  };

  // ── 3. 100% 对照 ehwiki Detailed_Equip_Characteristics 的前/后缀表 ──────
  const WEAPON_PREFIX_WEIGHTS = [
    ['Ethereal', 20], ['Fiery', 15], ['Arctic', 15], ['Shocking', 15],
    ['Tempestuous', 15], ['Hallowed', 10], ['Demonic', 10],
  ];
  const RES_PREFIX_WEIGHTS = [
    ['Ruby', 15], ['Cobalt', 15], ['Amber', 15], ['Jade', 15], ['Zircon', 10], ['Onyx', 10],
  ];
  const PHASE_RES_PREFIX_WEIGHTS = [
    ['Ruby', 12.5], ['Cobalt', 12.5], ['Amber', 12.5], ['Jade', 12.5], ['Zircon', 10], ['Onyx', 10],
  ];
  const FORCE_SHIELD_PREFIX_WEIGHTS = [
    ['Ruby', 20], ['Cobalt', 20], ['Amber', 20], ['Jade', 20], ['Zircon', 10], ['Onyx', 10],
  ];
  const RES_PREFIX_SET = new Set(['Ruby', 'Cobalt', 'Amber', 'Jade', 'Zircon', 'Onyx']);
  const RES_SUFFIXES = [
    'of the Fire-eater', 'of the Frost-born', 'of the Thunder-child',
    'of the Wind-waker', 'of the Thrice-blessed', 'of the Spirit-ward',
  ];

  const CLOTH_SLOTS = [
    { en: 'Cap', zh: '帽' }, { en: 'Robe', zh: '长袍' }, { en: 'Gloves', zh: '手套' },
    { en: 'Pants', zh: '裤子' }, { en: 'Shoes', zh: '鞋子' },
  ];
  const LIGHT_SLOTS = [
    { en: 'Helmet', zh: '头盔' }, { en: 'Breastplate', zh: '护胸' }, { en: 'Gauntlets', zh: '手甲' },
    { en: 'Leggings', zh: '绑腿' }, { en: 'Boots', zh: '靴子' },
  ];
  const HEAVY_SLOTS = [
    { en: 'Helmet', zh: '头盔' }, { en: 'Cuirass', zh: '胸甲' }, { en: 'Gauntlets', zh: '手甲' },
    { en: 'Greaves', zh: '护胫' }, { en: 'Sabatons', zh: '马靴' },
  ];
  const POWER_SLOTS = [
    { en: 'Helmet', zh: '头盔' }, { en: 'Armor', zh: '盔甲' }, { en: 'Gauntlets', zh: '手甲' },
    { en: 'Leggings', zh: '绑腿' }, { en: 'Boots', zh: '靴子' },
  ];

  // 每种具体装备拥有独立的合法前缀/后缀表（严格按 Wiki 交叉矩阵）
  const FAMILIES = [
    // ── 单手武器 ──
    {
      id: '1H', group: 'weapon_1h', groupZh: '单手武器', material: 'One-Handed', materialZh: '单手',
      items: [
        {
          en: 'Shortsword', zh: '短剑',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of Swiftness', 'of the Battlecaster', 'of Focus', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Ox', 'of the Raccoon'],
        },
        {
          en: 'Dagger', zh: '匕首',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Nimble', 'of Swiftness', 'of the Battlecaster', 'of Focus', 'of the Raccoon', 'of the Cheetah'],
        },
        {
          en: 'Axe', zh: '斧',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Ox', 'of the Raccoon'],
        },
        {
          en: 'Wakizashi', zh: '胁差',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Nimble', 'of Swiftness', 'of the Battlecaster', 'of the Raccoon', 'of the Cheetah'],
        },
        {
          en: 'Rapier', zh: '西洋剑',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Nimble', 'of Swiftness', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Raccoon', 'of the Cheetah'],
        },
        {
          en: 'Club', zh: '棍',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of Swiftness', 'of the Nimble', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Raccoon', 'of the Cheetah'],
        },
      ],
    },
    // ── 双手武器 ──
    {
      id: '2H', group: 'weapon_2h', groupZh: '双手武器', material: 'Two-Handed', materialZh: '双手',
      items: [
        {
          en: 'Longsword', zh: '长剑',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Ox'],
        },
        {
          en: 'Katana', zh: '太刀',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Ox'],
        },
        {
          en: 'Scythe', zh: '镰刀',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Ox'],
        },
        {
          en: 'Estoc', zh: '刺剑',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Ox'],
        },
        {
          en: 'Great Mace', zh: '巨型战锤',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of Balance', 'of the Battlecaster', 'of the Vampire', 'of the Illithid', 'of the Banshee', 'of the Ox'],
        },
        {
          en: 'Swordchucks', zh: '双节剑',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Slaughter', 'of the Ox', 'of the Raccoon'],
        },
      ],
    },
    // ── 法杖（5 种木材各自严格对应合法后缀）──
    {
      id: 'Staff', group: 'staff', groupZh: '法杖', material: 'Staff', materialZh: '法杖',
      items: [
        {
          en: 'Ebony Staff', zh: '乌木法杖',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Destruction', 'of Focus', 'of Surtr', 'of Niflheim', 'of Mjolnir', 'of Freyr', 'of Heimdall', 'of Fenrir', 'of the Elementalist', 'of the Heaven-sent', 'of the Demon-fiend', 'of the Fox', 'of the Owl'],
        },
        {
          en: 'Redwood Staff', zh: '红木法杖',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Destruction', 'of Focus', 'of Surtr', 'of Niflheim', 'of Mjolnir', 'of Freyr', 'of the Elementalist', 'of the Fox', 'of the Owl'],
        },
        {
          en: 'Oak Staff', zh: '橡木法杖',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Destruction', 'of Focus', 'of Heimdall', 'of the Earth-walker', 'of the Fox', 'of the Owl'],
        },
        {
          en: 'Katalox Staff', zh: '铁木法杖',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Destruction', 'of Focus', 'of Heimdall', 'of Fenrir', 'of the Heaven-sent', 'of the Demon-fiend', 'of the Fox', 'of the Owl'],
        },
        {
          en: 'Willow Staff', zh: '柳木法杖',
          prefixes: WEAPON_PREFIX_WEIGHTS,
          suffixes: ['of Destruction', 'of Focus', 'of Fenrir', 'of the Curse-weaver', 'of the Fox', 'of the Owl'],
        },
      ],
    },
    // ── 盾牌（4 种盾各自独立前后缀）──
    {
      id: 'Shield', group: 'shield', groupZh: '盾牌', material: 'Shield', materialZh: '盾牌',
      items: [
        {
          en: 'Buckler', zh: '小圆盾',
          prefixes: [['Reinforced', 25], ['Agile', 25], ['Mithril', 50]],
          suffixes: ['of the Barrier', 'of the Nimble', 'of the Battlecaster', 'of the Fleet', 'of Protection', 'of Warding', 'of the Turtle'],
        },
        {
          en: 'Kite Shield', zh: '鸢盾',
          prefixes: [['Reinforced', 25], ['Agile', 25], ['Mithril', 50]],
          suffixes: ['of the Barrier', 'of the Battlecaster', 'of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin', 'of the Turtle'],
        },
        {
          en: 'Tower Shield', zh: '塔盾',
          prefixes: [['Reinforced', 50], ['Mithril', 50]],
          suffixes: ['of the Barrier', 'of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin', 'of the Turtle'],
        },
        {
          en: 'Force Shield', zh: '力场盾',
          prefixes: FORCE_SHIELD_PREFIX_WEIGHTS,
          suffixes: ['of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin', 'of the Turtle'],
        },
      ],
    },
    // ── 布甲（4 种材质）──
    {
      id: 'Cotton', group: 'cloth', groupZh: '布甲·棉布', material: 'Cotton', materialZh: '棉布',
      prefixes: [['Charged', 10], ['Frugal', 10], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of the Elementalist', 'of the Heaven-sent',
        'of the Demon-fiend', 'of the Earth-walker', 'of the Curse-weaver', ...RES_SUFFIXES,
      ],
      items: CLOTH_SLOTS.map(s => ({ en: `Cotton ${s.en}`, zh: `棉布${s.zh}`, slot: s.en })),
    },
    {
      id: 'Gossamer', group: 'cloth', groupZh: '布甲·薄纱', material: 'Gossamer', materialZh: '薄纱',
      prefixes: [...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of the Elementalist', 'of the Heaven-sent', 'of the Demon-fiend',
        'of the Earth-walker', 'of the Curse-weaver', 'of the Fox', 'of the Owl',
      ],
      items: CLOTH_SLOTS.map(s => ({ en: `Gossamer ${s.en}`, zh: `薄纱${s.zh}`, slot: s.en })),
    },
    {
      id: 'Ironsilk', group: 'cloth', groupZh: '布甲·铁丝', material: 'Ironsilk', materialZh: '铁丝',
      prefixes: [['Reinforced', 15], ...RES_PREFIX_WEIGHTS],
      suffixes: ['of Protection', 'of Warding', 'of the Fleet', 'of the Raccoon', 'of the Cheetah'],
      items: CLOTH_SLOTS.map(s => ({ en: `Ironsilk ${s.en}`, zh: `铁丝${s.zh}`, slot: s.en })),
    },
    {
      id: 'Phase', group: 'cloth', groupZh: '布甲·相位', material: 'Phase', materialZh: '相位',
      prefixes: [['Charged', 10], ['Frugal', 10], ['Radiant', 5], ['Mystic', 5], ...PHASE_RES_PREFIX_WEIGHTS],
      suffixes: [
        'of the Elementalist', 'of the Heaven-sent', 'of the Demon-fiend',
        'of the Earth-walker', 'of the Curse-weaver',
        'of the Raccoon', 'of the Cheetah', 'of the Fox', 'of the Owl',
        'of Surtr', 'of Niflheim', 'of Mjolnir', 'of Freyr', 'of Heimdall', 'of Fenrir',
      ],
      items: CLOTH_SLOTS.map(s => ({ en: `Phase ${s.en}`, zh: `相位${s.zh}`, slot: s.en })),
    },
    // ── 轻甲（4 种材质）──
    {
      id: 'Leather', group: 'light', groupZh: '轻甲·皮革', material: 'Leather', materialZh: '皮革',
      prefixes: [['Reinforced', 10], ['Agile', 10], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin',
        'of Negation', ...RES_SUFFIXES,
      ],
      items: LIGHT_SLOTS.map(s => ({ en: `Leather ${s.en}`, zh: `皮革${s.zh}`, slot: s.en })),
    },
    {
      id: 'Drakehide', group: 'light', groupZh: '轻甲·龙皮', material: 'Drakehide', materialZh: '龙皮',
      prefixes: [['Reinforced', 15], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of the Battlecaster', 'of Dampening', 'of Deflection',
        'of Stoneskin', 'of Negation', ...RES_SUFFIXES,
      ],
      items: LIGHT_SLOTS.map(s => ({ en: `Drakehide ${s.en}`, zh: `龙皮${s.zh}`, slot: s.en })),
    },
    {
      id: 'Kevlar', group: 'light', groupZh: '轻甲·凯夫拉', material: 'Kevlar', materialZh: '凯夫拉',
      prefixes: [['Reinforced', 15], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of the Battlecaster', 'of Dampening', 'of Deflection',
        'of Stoneskin', 'of Negation', ...RES_SUFFIXES,
      ],
      items: LIGHT_SLOTS.map(s => ({ en: `Kevlar ${s.en}`, zh: `凯夫拉${s.zh}`, slot: s.en })),
    },
    {
      id: 'Shade', group: 'light', groupZh: '轻甲·暗影', material: 'Shade', materialZh: '暗影',
      prefixes: [['Savage', 10], ['Agile', 10], ...RES_PREFIX_WEIGHTS],
      suffixWeights: [
        ['of the Shadowdancer', 10], ['of the Arcanist', 10],
        ['of the Fleet', 40], ['of Negation', 40],
      ],
      items: LIGHT_SLOTS.map(s => ({ en: `Shade ${s.en}`, zh: `暗影${s.zh}`, slot: s.en })),
    },
    // ── 重甲（4 种材质）──
    {
      id: 'Plate', group: 'heavy', groupZh: '重甲·板甲', material: 'Plate', materialZh: '板甲',
      prefixes: [['Mithril', 10], ['Shielding', 10], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin',
        ...RES_SUFFIXES,
      ],
      items: HEAVY_SLOTS.map(s => ({ en: `Plate ${s.en}`, zh: `板甲${s.zh}`, slot: s.en })),
    },
    {
      id: 'Chainmail', group: 'heavy', groupZh: '重甲·锁链', material: 'Chainmail', materialZh: '锁链',
      prefixes: [['Mithril', 10], ['Reinforced', 10], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of Protection', 'of Warding', 'of Dampening', 'of Deflection', 'of Stoneskin',
        ...RES_SUFFIXES,
      ],
      items: HEAVY_SLOTS.map(s => ({ en: `Chainmail ${s.en}`, zh: `锁链${s.zh}`, slot: s.en })),
    },
    {
      id: 'Reactive', group: 'heavy', groupZh: '重甲·反应', material: 'Reactive', materialZh: '反应',
      prefixes: [['Mithril', 15], ...RES_PREFIX_WEIGHTS],
      suffixes: [
        'of the Barrier', 'of Protection', 'of Warding', 'of Dampening', 'of Deflection',
        'of Stoneskin', ...RES_SUFFIXES,
      ],
      items: HEAVY_SLOTS.map(s => ({ en: `Reactive ${s.en}`, zh: `反应${s.zh}`, slot: s.en })),
    },
    {
      id: 'Power', group: 'heavy', groupZh: '重甲·动力', material: 'Power', materialZh: '动力',
      prefixes: [['Mithril', 10], ['Savage', 10], ...RES_PREFIX_WEIGHTS],
      suffixWeights: [
        ['of Slaughter', 8], ['of Balance', 8],
        ['of Protection', 42], ['of Warding', 42],
      ],
      items: POWER_SLOTS.map(s => ({ en: `Power ${s.en}`, zh: `动力${s.zh}`, slot: s.en })),
    },
  ];

  // ── 4. v0 初版启发式评分器（透明展示理由，供老玩家纠偏校准）────────────
  const ELEM_MATCH = {
    Fiery: 'Surtr',
    Arctic: 'Niflheim',
    Shocking: 'Mjolnir',
    Tempestuous: 'Freyr',
    Hallowed: 'Heimdall',
    Demonic: 'Fenrir',
  };

  function evaluateHeuristic(item) {
    let score = 0;
    const reasons = [];

    const qPoints = {
      Crude: 5, Fair: 12, Average: 20, Superior: 34,
      Exquisite: 48, Magnificent: 62, Legendary: 76, Peerless: 86,
    };
    score += qPoints[item.quality.id] || 20;

    const matBonus = {
      Phase: 10, Shade: 10, Power: 10,
      Kevlar: 3, Drakehide: 2, Plate: 4, Reactive: 3, Cotton: 4,
      Gossamer: -2, Leather: -3, Chainmail: -4, Ironsilk: -3,
    };
    if (matBonus[item.material] !== undefined) {
      score += matBonus[item.material];
      if (matBonus[item.material] >= 8) reasons.push(`${item.materialZh}顶级材质`);
      else if (matBonus[item.material] < 0) reasons.push(`${item.materialZh}材质偏弱`);
    }

    const p = item.prefix;
    const sKey = item.suffix ? SUFFIXES[item.suffix].key : null;

    if (item.group === 'staff') {
      if (item.baseEn === 'Katalox Staff') { score += 5; reasons.push('铁木高基础魔伤'); }
      else if (item.baseEn === 'Ebony Staff') { score += 4; reasons.push('乌木全系法杖'); }

      if (sKey === 'Focus' || sKey === 'Destruction') {
        score += 12; reasons.push(`法杖核心后缀(${SUFFIXES[item.suffix].zh})`);
      } else if (['Elementalist', 'Heaven-sent', 'Demon-fiend'].includes(sKey)) {
        score += 7; reasons.push('法系熟练后缀');
      } else if (['Surtr', 'Niflheim', 'Mjolnir', 'Freyr', 'Heimdall', 'Fenrir'].includes(sKey)) {
        if (p && ELEM_MATCH[p] === sKey) {
          score += 15; reasons.push('前后缀同元素完美契合');
        } else if (p && ELEM_MATCH[p] && ELEM_MATCH[p] !== sKey) {
          score -= 18; reasons.push('前后缀元素冲突');
        } else {
          score += 6; reasons.push('元素法伤后缀');
        }
      } else if (['Earth-walker', 'Curse-weaver'].includes(sKey)) {
        score += 2; reasons.push('辅助/减益熟练后缀');
      } else if (['Fox', 'Owl'].includes(sKey)) {
        score -= 10; reasons.push('纯主属性后缀偏弱');
      }
      if (p === 'Ethereal') { score += 6; reasons.push('虚空无干涉'); }
    } else if (item.group === 'weapon_1h' || item.group === 'weapon_2h') {
      if (sKey === 'Slaughter') { score += 14; reasons.push('杀戮物理核心输出'); }
      else if (sKey === 'Balance' || sKey === 'Swiftness') { score += 8; reasons.push('优质物理词缀'); }
      else if (sKey === 'Focus' && (item.baseEn === 'Dagger' || item.baseEn === 'Shortsword')) {
        score += 12; reasons.push('双持法专注武器胚子');
      } else if (sKey === 'Battlecaster') { score += 4; reasons.push('战法专用'); }
      else if (['Vampire', 'Illithid', 'Banshee'].includes(sKey)) { score += 2; reasons.push('吸取续航向'); }
      else if (['Ox', 'Raccoon', 'Cheetah', 'Nimble'].includes(sKey)) { score -= 8; reasons.push('物理输出向偏弱'); }

      if (p === 'Ethereal') { score += 8; reasons.push('虚空伤+无负重'); }
      else if (p && ELEM_MATCH[p] && item.baseEn === 'Dagger' && sKey === 'Focus') {
        score += 12; reasons.push('元素前缀+专注匕首(双持法神装)');
      } else if (p && ELEM_MATCH[p]) {
        score += 3; reasons.push('元素打击前缀');
      }
    } else if (item.group === 'shield') {
      if (sKey === 'Barrier' || sKey === 'Protection' || sKey === 'Warding') {
        score += 10; reasons.push('盾牌优质防御后缀');
      } else if (sKey === 'Battlecaster') {
        score += 6; reasons.push('战法盾牌后缀');
      } else if (['Dampening', 'Stoneskin', 'Deflection', 'Fleet', 'Nimble'].includes(sKey)) {
        score += 3; reasons.push('特定防御/招架闪避');
      } else {
        score -= 8; reasons.push('纯体质后缀收益低');
      }
      if (p === 'Mithril' || p === 'Reinforced' || p === 'Agile') {
        score += 8; reasons.push(`优质盾前缀(${PREFIXES[p].zh})`);
      } else if (p && RES_PREFIX_SET.has(p)) {
        score -= 3; reasons.push('单系元素抗前缀');
      }
    } else if (item.group === 'cloth') {
      if (p === 'Radiant') { score += 14; reasons.push('魔光顶级法伤前缀'); }
      else if (p === 'Charged' || p === 'Mystic') { score += 10; reasons.push(`${PREFIXES[p].zh}优质施法前缀`); }
      else if (p === 'Frugal') { score += 5; reasons.push('节能续航前缀'); }
      else if (p && RES_PREFIX_SET.has(p)) { score -= 8; reasons.push('单系抗性前缀对法师收益低'); }

      if (['Surtr', 'Niflheim', 'Mjolnir', 'Freyr', 'Heimdall', 'Fenrir'].includes(sKey)) {
        score += 12; reasons.push('元素法伤毕业向后缀');
      } else if (['Elementalist', 'Heaven-sent', 'Demon-fiend'].includes(sKey)) {
        score += 9; reasons.push('主修系熟练度后缀');
      } else if (['Curse-weaver', 'Earth-walker'].includes(sKey)) {
        score += 3; reasons.push('减益/增益熟练后缀');
      } else {
        score -= 12; reasons.push('防御/主属性/抗性后缀不适合布甲法师');
      }
    } else if (item.group === 'light') {
      if (p === 'Savage' || p === 'Agile') { score += 12; reasons.push(`${PREFIXES[p].zh}物理输出核心前缀`); }
      else if (p === 'Reinforced') { score += 5; reasons.push('加固减伤前缀'); }
      else if (p && RES_PREFIX_SET.has(p)) { score -= 6; reasons.push('单系抗性前缀偏冷门'); }

      if (sKey === 'Shadowdancer' || sKey === 'Fleet') {
        score += 12; reasons.push(`${SUFFIXES[item.suffix].zh}轻甲核心后缀`);
      } else if (sKey === 'Arcanist' || sKey === 'Battlecaster') {
        score += 8; reasons.push('战法/魔命轻甲特化');
      } else if (sKey === 'Protection' || sKey === 'Warding' || sKey === 'Negation') {
        score += 4; reasons.push('通用防御/抵抗后缀');
      } else {
        score -= 9; reasons.push('单系减伤/抗性后缀泛用性低');
      }
    } else if (item.group === 'heavy') {
      if (p === 'Savage') { score += 12; reasons.push('残暴动力甲输出向'); }
      else if (p === 'Mithril' || p === 'Reinforced' || p === 'Shielding') { score += 9; reasons.push(`${PREFIXES[p].zh}重甲优质前缀`); }
      else if (p && RES_PREFIX_SET.has(p)) { score -= 6; reasons.push('单系抗性前缀偏冷门'); }

      if (sKey === 'Slaughter' || sKey === 'Balance') { score += 13; reasons.push('动力甲专属输出后缀'); }
      else if (sKey === 'Protection' || sKey === 'Warding' || sKey === 'Barrier') { score += 9; reasons.push('重甲核心防御后缀'); }
      else if (['Dampening', 'Stoneskin', 'Deflection'].includes(sKey)) { score += 2; reasons.push('单系物减伤'); }
      else { score -= 9; reasons.push('单系抗性后缀偏冷门'); }
    }

    if (item.quality.tier <= 2) score = Math.min(score, 28);
    else if (item.quality.tier === 3) score = Math.min(score, 42);
    else if (item.quality.tier === 4) score = Math.min(score, 68);
    else if (item.quality.tier === 5) score = Math.min(score, 84);

    let grade = 'D';
    if (score >= 92) grade = 'S';
    else if (score >= 76) grade = 'A';
    else if (score >= 58) grade = 'B';
    else if (score >= 38) grade = 'C';
    else grade = 'D';

    return {
      grade,
      score: Math.round(score),
      reason: reasons.length ? reasons.slice(0, 3).join(' · ') : `${item.quality.zh}品质基础评价`,
    };
  }

  // ── 5. 随机抽卡生成器（支持按 Wiki 权重抽签）──────────────────────────
  function pick(arr) {
    return arr[Math.floor(Math.random() * arr.length)];
  }

  function pickWeighted(weightedArr) {
    const total = weightedArr.reduce((acc, pair) => acc + pair[1], 0);
    let r = Math.random() * total;
    for (const [val, w] of weightedArr) {
      r -= w;
      if (r <= 0) return val;
    }
    return weightedArr[weightedArr.length - 1][0];
  }

  function pickQuality(poolMode) {
    if (poolMode === 'all') {
      return pick(QUALITIES);
    }
    if (poolMode === 'endgame') {
      const weighted = [
        QUALITIES[4], QUALITIES[4],
        QUALITIES[5], QUALITIES[5], QUALITIES[5],
        QUALITIES[6], QUALITIES[6], QUALITIES[6],
        QUALITIES[7], QUALITIES[7],
      ];
      return pick(weighted);
    }
    const weighted = [
      QUALITIES[3], QUALITIES[3],
      QUALITIES[4], QUALITIES[4], QUALITIES[4],
      QUALITIES[5], QUALITIES[5], QUALITIES[5],
      QUALITIES[6], QUALITIES[6], QUALITIES[6],
      QUALITIES[7], QUALITIES[7],
    ];
    return pick(weighted);
  }

  function generateOne(categoryFilter, poolMode, idx) {
    const allowedFamilies = categoryFilter === 'all'
      ? FAMILIES
      : FAMILIES.filter(f => f.group === categoryFilter);
    const fam = pick(allowedFamilies);
    const quality = pickQuality(poolMode);
    const base = pick(fam.items);

    const prefixWeights = base.prefixes || fam.prefixes;
    const suffixWeights = base.suffixWeights || fam.suffixWeights;
    const suffixList = base.suffixes || fam.suffixes;

    let prefix = null;
    if (Math.random() < quality.prefixChance && prefixWeights && prefixWeights.length) {
      prefix = Array.isArray(prefixWeights[0]) ? pickWeighted(prefixWeights) : pick(prefixWeights);
    }

    let suffix = null;
    if (Math.random() < quality.suffixChance) {
      if (suffixWeights && suffixWeights.length) {
        suffix = pickWeighted(suffixWeights);
      } else if (suffixList && suffixList.length) {
        suffix = pick(suffixList);
      }
    }

    const enParts = [quality.id];
    if (prefix) enParts.push(prefix);
    enParts.push(base.en);
    if (suffix) enParts.push(suffix);
    const nameEn = enParts.join(' ');

    const zhParts = [quality.zh];
    if (prefix) {
      const pInfo = PREFIXES[prefix];
      zhParts.push(`${pInfo.zh}(${pInfo.eff})`);
    }
    zhParts.push(base.zh);
    if (suffix) {
      const sInfo = SUFFIXES[suffix];
      zhParts.push(`${sInfo.zh}(${sInfo.eff})`);
    }
    const nameZh = zhParts.join(' ');

    const item = {
      uid: `${Date.now()}_${idx}_${Math.random().toString(36).slice(2, 7)}`,
      quality,
      group: fam.group,
      groupZh: fam.groupZh,
      material: fam.material,
      materialZh: fam.materialZh,
      baseEn: base.en,
      baseZh: base.zh,
      slot: base.slot || fam.id,
      prefix,
      suffix,
      nameEn,
      nameZh,
    };
    item.ai = evaluateHeuristic(item);
    return item;
  }

  // ── 6. 本地存储管理 ────────────────────────────────────────────────
  function loadRecords() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      const parsed = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }

  function saveRecords(records) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(records));
    } catch { /* ignore quota */ }
  }

  // ── 7. UI 状态与渲染 ───────────────────────────────────────────────
  const QUICK_TAGS = [
    '评分合理', '给高了', '给低了', '词缀不搭', '材质太差',
    '品质不够', '毕业胚子', '特定流派神装', '过渡可用', '纯卖店垃圾',
  ];

  const GRADE_OPTIONS = [
    { id: 'OK',    label: '✓ 合理', cls: 'active-ok' },
    { id: 'S',     label: 'S',     cls: 'active' },
    { id: 'A',     label: 'A',     cls: 'active' },
    { id: 'B',     label: 'B',     cls: 'active' },
    { id: 'C',     label: 'C',     cls: 'active' },
    { id: 'D',     label: 'D',     cls: 'active' },
    { id: 'TRASH', label: '🗑️ 垃圾', cls: 'active-trash' },
  ];

  let currentBatch = [];
  let records = loadRecords();
  let drawRound = 0;

  const $grid = document.getElementById('rl-grid');
  const $catSelect = document.getElementById('rl-category');
  const $poolSelect = document.getElementById('rl-pool');
  const $reviewerInput = document.getElementById('rl-reviewer');
  const $savedCount = document.getElementById('rl-saved-count');
  const $roundLabel = document.getElementById('rl-round-label');
  const $historyList = document.getElementById('rl-history-list');
  const $historyCount = document.getElementById('rl-history-count');
  const $toast = document.getElementById('rl-toast');

  let toastTimer = null;
  function showToast(msg) {
    if (!$toast) return;
    $toast.textContent = msg;
    $toast.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => $toast.classList.remove('show'), 2200);
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function findRecordByUid(uid) {
    return records.find(r => r.uid === uid) || null;
  }

  function upsertRecord(item, patch) {
    const idx = records.findIndex(r => r.uid === item.uid);
    const existing = idx >= 0 ? records[idx] : {
      uid: item.uid,
      reviewedAt: new Date().toISOString(),
      itemNameEn: item.nameEn,
      itemNameZh: item.nameZh,
      quality: item.quality.id,
      category: item.group,
      material: item.material,
      baseItem: item.baseEn,
      prefix: item.prefix,
      suffix: item.suffix ? SUFFIXES[item.suffix].key : null,
      aiGrade: item.ai.grade,
      aiScore: item.ai.score,
      aiReason: item.ai.reason,
      veteranGrade: null,
      verdict: null,
      tags: [],
      comment: '',
    };

    const next = Object.assign({}, existing, patch, {
      reviewedAt: new Date().toISOString(),
    });

    const isEmpty = !next.verdict && (!next.tags || next.tags.length === 0) && !next.comment.trim();
    if (isEmpty) {
      if (idx >= 0) records.splice(idx, 1);
    } else if (idx >= 0) {
      records[idx] = next;
    } else {
      records.unshift(next);
    }

    saveRecords(records);
    updateCounters();
    renderHistory();
    return !isEmpty;
  }

  function updateCounters() {
    if ($savedCount) $savedCount.textContent = String(records.length);
    if ($historyCount) $historyCount.textContent = String(records.length);
  }

  function renderBatch() {
    if (!$grid) return;
    $grid.innerHTML = currentBatch.map((item, i) => {
      const rec = findRecordByUid(item.uid);
      const isSaved = !!rec;
      const activeVerdict = rec ? rec.verdict : null;
      const activeTags = new Set(rec ? rec.tags : []);
      const commentVal = rec ? rec.comment : '';

      const gradeBtnsHtml = GRADE_OPTIONS.map(opt => {
        const isActive = activeVerdict === opt.id;
        return `<button type="button" class="rl-grade-btn ${isActive ? opt.cls : ''}" data-action="grade" data-uid="${item.uid}" data-grade="${opt.id}">${opt.label}</button>`;
      }).join('');

      const tagsHtml = QUICK_TAGS.map(t => {
        const isActive = activeTags.has(t);
        return `<button type="button" class="rl-tag-chip ${isActive ? 'active' : ''}" data-action="tag" data-uid="${item.uid}" data-tag="${escapeHtml(t)}">${escapeHtml(t)}</button>`;
      }).join('');

      return `
        <article class="rl-card ${isSaved ? 'is-saved' : ''}" data-card-uid="${item.uid}">
          <div class="rl-card-top">
            <div>
              <div class="rl-item-meta">
                <span class="rl-index">#${i + 1}</span>
                <span class="rl-q-badge rl-q-${item.quality.cls}">${escapeHtml(item.quality.zh)} · ${escapeHtml(item.quality.id)}</span>
                <span class="rl-cat-badge">${escapeHtml(item.groupZh)}</span>
              </div>
              <h3 class="rl-item-zh">${escapeHtml(item.nameZh)}</h3>
              <p class="rl-item-en">${escapeHtml(item.nameEn)}</p>
            </div>
            <div class="rl-ai-box">
              <span class="rl-grade-pill rl-grade-${item.ai.grade}">${item.ai.grade}</span>
              <div class="rl-ai-text">
                <div class="rl-ai-label">系统初评：${item.ai.grade} 级 (${item.ai.score}分)</div>
                <div class="rl-ai-reason">${escapeHtml(item.ai.reason)}</div>
              </div>
            </div>
          </div>
          <div class="rl-review-row">
            <div class="rl-grade-buttons">
              <span style="font-size:12px;color:var(--muted);margin-right:4px;">老玩家纠偏：</span>
              ${gradeBtnsHtml}
            </div>
            <div class="rl-tags">${tagsHtml}</div>
            <div class="rl-comment-wrap">
              <input type="text" class="rl-comment-input" data-action="comment" data-uid="${item.uid}"
                     placeholder="选填：输入你的评分理由（例如：双持法极品 / 垃圾词缀直接卖店 / 这材质不值得留）… 输入即自动保存"
                     value="${escapeHtml(commentVal)}">
              <span class="rl-save-status" data-status-uid="${item.uid}">${isSaved ? '✓ 已自动保存' : ''}</span>
            </div>
          </div>
        </article>
      `;
    }).join('');
  }

  function renderHistory() {
    if (!$historyList) return;
    if (records.length === 0) {
      $historyList.innerHTML = `<div style="text-align:center;padding:24px;color:var(--muted);font-size:13px;">还没有评价记录。上面遇到评分不合理的装备，顺手点个评级或写一句理由就会自动保存在这里！</div>`;
      return;
    }
    $historyList.innerHTML = records.map(r => {
      const verdictLabel = r.verdict === 'OK'
        ? `✓ 同意 (${r.aiGrade})`
        : r.verdict === 'TRASH'
          ? `改评：🗑️ 垃圾`
          : r.verdict
            ? `改评：${r.verdict} 级`
            : '仅备注';
      const tagsStr = r.tags && r.tags.length ? `[${r.tags.join(' / ')}] ` : '';
      return `
        <div class="rl-history-item">
          <div style="flex:1 1 320px;">
            <div><strong>${escapeHtml(r.itemNameZh)}</strong> <span style="color:var(--muted);font-size:11.5px;">(${escapeHtml(r.itemNameEn)})</span></div>
            <div style="margin-top:3px;color:var(--muted);">
              系统: <strong>${escapeHtml(r.aiGrade)}</strong> → <strong style="color:var(--accent-strong,#a78bfa);">${escapeHtml(verdictLabel)}</strong>
              ${tagsStr || r.comment ? ` · ${escapeHtml(tagsStr + (r.comment || ''))}` : ''}
            </div>
          </div>
          <button type="button" class="rl-btn rl-btn-danger" style="padding:4px 9px;font-size:12px;" data-action="delete-record" data-uid="${escapeHtml(r.uid)}">删除</button>
        </div>
      `;
    }).join('');
  }

  function drawTen() {
    const cat = $catSelect ? $catSelect.value : 'all';
    const pool = $poolSelect ? $poolSelect.value : 'practical';
    drawRound += 1;
    currentBatch = Array.from({ length: 10 }, (_, idx) => generateOne(cat, pool, idx));
    if ($roundLabel) $roundLabel.textContent = `第 ${drawRound} 轮 · 本轮 10 件装备`;
    renderBatch();
  }

  function buildExportPayload() {
    const reviewer = ($reviewerInput ? $reviewerInput.value.trim() : '') || 'anonymous';
    return {
      schema: 'hv-pocket-rating-feedback-v1',
      exportedAt: new Date().toISOString(),
      reviewer,
      totalReviewed: records.length,
      records: records.map(r => ({
        itemNameEn: r.itemNameEn,
        itemNameZh: r.itemNameZh,
        quality: r.quality,
        category: r.category,
        material: r.material,
        baseItem: r.baseItem,
        prefix: r.prefix,
        suffix: r.suffix,
        aiGrade: r.aiGrade,
        aiScore: r.aiScore,
        aiReason: r.aiReason,
        veteranGrade: r.verdict === 'OK' ? r.aiGrade : r.verdict,
        verdict: r.verdict,
        tags: r.tags || [],
        comment: r.comment || '',
        reviewedAt: r.reviewedAt,
      })),
    };
  }

  // ── 8. 事件委托与自动保存 ──────────────────────────────────────────
  function markCardSavedUI(uid, saved) {
    const card = document.querySelector(`[data-card-uid="${uid}"]`);
    const status = document.querySelector(`[data-status-uid="${uid}"]`);
    if (card) card.classList.toggle('is-saved', saved);
    if (status) status.textContent = saved ? '✓ 已自动保存' : '';
  }

  if ($grid) {
    $grid.addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-action]');
      if (!btn) return;
      const action = btn.dataset.action;
      const uid = btn.dataset.uid;
      const item = currentBatch.find(x => x.uid === uid);
      if (!item) return;

      if (action === 'grade') {
        const grade = btn.dataset.grade;
        const existing = findRecordByUid(uid);
        const nextVerdict = existing && existing.verdict === grade ? null : grade;
        const saved = upsertRecord(item, {
          verdict: nextVerdict,
          veteranGrade: nextVerdict === 'OK' ? item.ai.grade : nextVerdict,
        });
        const card = btn.closest('.rl-card');
        if (card) {
          card.querySelectorAll('.rl-grade-btn').forEach(b => {
            b.classList.remove('active', 'active-ok', 'active-trash');
            if (nextVerdict && b.dataset.grade === nextVerdict) {
              const opt = GRADE_OPTIONS.find(o => o.id === nextVerdict);
              if (opt) b.classList.add(opt.cls);
            }
          });
        }
        markCardSavedUI(uid, saved);
      } else if (action === 'tag') {
        const tag = btn.dataset.tag;
        const existing = findRecordByUid(uid);
        const curTags = new Set(existing ? existing.tags : []);
        if (curTags.has(tag)) curTags.delete(tag);
        else curTags.add(tag);
        btn.classList.toggle('active', curTags.has(tag));
        const saved = upsertRecord(item, { tags: Array.from(curTags) });
        markCardSavedUI(uid, saved);
      }
    });

    const debounceMap = new Map();
    $grid.addEventListener('input', (e) => {
      const input = e.target.closest('input[data-action="comment"]');
      if (!input) return;
      const uid = input.dataset.uid;
      const item = currentBatch.find(x => x.uid === uid);
      if (!item) return;

      clearTimeout(debounceMap.get(uid));
      debounceMap.set(uid, setTimeout(() => {
        const saved = upsertRecord(item, { comment: input.value });
        markCardSavedUI(uid, saved);
      }, 220));
    });
  }

  if ($historyList) {
    $historyList.addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-action="delete-record"]');
      if (!btn) return;
      const uid = btn.dataset.uid;
      records = records.filter(r => r.uid !== uid);
      saveRecords(records);
      updateCounters();
      renderHistory();
      markCardSavedUI(uid, false);
      showToast('已删除该条记录');
    });
  }

  document.querySelectorAll('[data-rl-draw]').forEach(btn => {
    btn.addEventListener('click', () => {
      drawTen();
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
  });

  if ($catSelect) $catSelect.addEventListener('change', drawTen);
  if ($poolSelect) $poolSelect.addEventListener('change', drawTen);

  if ($reviewerInput) {
    try {
      $reviewerInput.value = localStorage.getItem(REVIEWER_KEY) || '';
    } catch { /* ignore */ }
    $reviewerInput.addEventListener('input', () => {
      try {
        localStorage.setItem(REVIEWER_KEY, $reviewerInput.value.trim());
      } catch { /* ignore */ }
    });
  }

  const $copyBtn = document.getElementById('rl-copy-json');
  if ($copyBtn) {
    $copyBtn.addEventListener('click', async () => {
      if (records.length === 0) {
        showToast('还没有可导出的评价记录哦');
        return;
      }
      const text = JSON.stringify(buildExportPayload(), null, 2);
      try {
        await navigator.clipboard.writeText(text);
        showToast(`已复制 ${records.length} 条评价 JSON，直接发给开发者即可！`);
      } catch {
        const ta = document.createElement('textarea');
        ta.value = text;
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
        showToast(`已复制 ${records.length} 条评价 JSON！`);
      }
    });
  }

  const $downloadBtn = document.getElementById('rl-download-json');
  if ($downloadBtn) {
    $downloadBtn.addEventListener('click', () => {
      if (records.length === 0) {
        showToast('还没有可导出的评价记录哦');
        return;
      }
      const payload = buildExportPayload();
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      const stamp = new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-');
      a.href = url;
      a.download = `hv-rating-feedback-${payload.reviewer}-${stamp}.json`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
      showToast(`已导出 ${records.length} 条评价文件！`);
    });
  }

  const $clearBtn = document.getElementById('rl-clear-all');
  if ($clearBtn) {
    $clearBtn.addEventListener('click', () => {
      if (records.length === 0) return;
      if (!window.confirm(`确定清空全部 ${records.length} 条本地评价记录吗？`)) return;
      records = [];
      saveRecords(records);
      updateCounters();
      renderBatch();
      renderHistory();
      showToast('已清空本地记录');
    });
  }

  updateCounters();
  drawTen();
  renderHistory();
})();
