/* ==========================================================================
   HV Pocket Web Condition Block Engine (rule-blocks.js)
   1:1 JSON parser & visual renderer matching BattleRuleBlockEditor.kt
   Usage:
     1) Embed raw APP-exported JSON directly in HTML:
        <script type="application/json" class="hv-rule-json">
          { ... BattleRule JSON or [ ... ] ... }
        </script>
     2) Or use a container with data-src / data-rule:
        <div class="hv-rule-embed" data-src="../presets/my-rule.json"></div>
     3) Or call programmatically:
        HvRuleBlocks.render(element, jsonStringOrObject, { expanded: true });
   ========================================================================== */
(function (global) {
  'use strict';

  const COMPARE_OP = {
    LT: '<',
    LTE: '<=',
    GT: '>',
    GTE: '>=',
    EQ: '=',
  };

  const VITAL_LABELS = {
    HP: { zh: '生命', en: 'HP' },
    MP: { zh: '法力', en: 'MP' },
    SP: { zh: '灵力', en: 'SP' },
    OVERCHARGE: { zh: '斗气', en: 'OC' },
  };

  const WEAPON_CATEGORIES = {
    STAFF: { zh: '法杖', en: 'Staff' },
    ONE_HANDED: { zh: '单手武器', en: 'One-Handed' },
    TWO_HANDED: { zh: '双手武器', en: 'Two-Handed' },
    SHIELD: { zh: '盾牌', en: 'Shield' },
    EMPTY: { zh: '空手/无', en: 'Empty' },
    UNARMED: { zh: '空手', en: 'Unarmed' },
  };

  const BATTLE_TYPES = {
    RANDOM_ENCOUNTER: { zh: '遭遇战', en: 'Random Encounter' },
    ARENA: { zh: '竞技场', en: 'Arena' },
    RING_OF_BLOOD: { zh: '浴血擂台', en: 'Ring of Blood' },
    GRINDFEST: { zh: '压榨界', en: 'Grindfest' },
    TOWER: { zh: '塔楼', en: 'The Tower' },
    ITEM_WORLD: { zh: '道具界', en: 'Item World' },
  };

  const SOUND_LABELS = {
    NOTIFICATION: { zh: '通知', en: 'Notification' },
    ALARM: { zh: '警报', en: 'Alarm' },
    CLICK: { zh: '点击', en: 'Click' },
    BEEP: { zh: '蜂鸣', en: 'Beep' },
  };

  // Common HV spells / effects / items dictionary (bi-directional EN <-> ZH)
  const DICT_EN_TO_ZH = {
    // Effects & Buffs
    'imperil': '陷危',
    'imperiled': '陷危',
    'weaken': '虚弱',
    'weakened': '虚弱',
    'slow': '缓慢',
    'slowed': '缓慢',
    'sleep': '沉睡',
    'asleep': '沉睡',
    'confuse': '混乱',
    'confused': '混乱',
    'blind': '致盲',
    'blinded': '致盲',
    'silence': '沉默',
    'silenced': '沉默',
    'magically snared': '魔力束缚',
    'magnet': '磁力',
    'drain': '吸取',
    'regen': '细胞活化',
    'regeneration': '细胞活化',
    'heartseeker': '穿心',
    'arcane focus': '奥术专注',
    'shadow veil': '暗影面纱',
    'spark of life': '生命火花',
    'protection': '保护',
    'haste': '加速',
    'spirit shield': '灵力护盾',
    'absorb': '吸收',
    'channeling': '引导',
    'vitality': '活力',
    'clarity': '清明',
    'spirit': '灵气',
    'replenishment': '生命饮剂',
    'refreshment': '法力饮剂',
    'regeneration (draught)': '灵力饮剂',
    'scroll of swiftness': '加速卷轴',
    'scroll of protection': '保护卷轴',
    'scroll of shadows': '暗影卷轴',
    'scroll of absorption': '吸收卷轴',
    'scroll of life': '生命卷轴',
    'scroll of the gods': '诸神卷轴',
    // Spells & Skills
    'cure': '治疗',
    'full-cure': '完全治疗',
    'full cure': '完全治疗',
    'flee': '逃跑',
    'scan': '扫描',
    'great cleave': '大劈斩',
    'rending blow': '撕裂打击',
    'shield bash': '盾击',
    'vital strike': '要害打击',
    'merciful blow': '仁慈打击',
    'iris strike': '虹膜打击',
    'backstab': '背刺',
    'frenzied blows': '狂暴连击',
    'skyward sword': '升龙斩',
    'concussive strike': '震荡打击',
    'orbital friendship cannon': '轨道友谊炮',
    'fiery blast': '烈焰爆破',
    'inferno': '地狱火',
    'flames of loki': '洛基之焰',
    'freeze': '冰冻',
    'blizzard': '暴风雪',
    'fimbulvetr': '芬布尔之冬',
    'shockblast': '电击爆破',
    'chain lightning': '闪电链',
    'thunderstorm': '雷暴',
    'gale': '疾风',
    'downburst': '下击暴流',
    'storms of njord': '尼奥尔德风暴',
    'smite': '惩击',
    'banishment': '放逐',
    'paradise lost': '失乐园',
    'corruption': '腐化',
    'disintegrate': '瓦解',
    'ragnarok': '诸神黄昏',
    'riddlemaster': '小马祝福',
    // Consumables & Infusions
    'health draught': '生命饮剂',
    'health potion': '生命药水',
    'health elixir': '生命灵药',
    'mana draught': '法力饮剂',
    'mana potion': '法力药水',
    'mana elixir': '法力灵药',
    'spirit draught': '灵力饮剂',
    'spirit potion': '灵力药水',
    'spirit elixir': '灵力灵药',
    'last elixir': '终极灵药',
    'energy drink': '能量饮料',
    'caffeinated candy': '咖啡因糖果',
    'bubble-gum': '泡泡糖',
    'flower vase': '花瓶',
    'infusion of flames': '火焰注入',
    'infusion of frost': '冰霜注入',
    'infusion of lightning': '闪电注入',
    'infusion of storms': '风暴注入',
    'infusion of divinity': '神圣注入',
    'infusion of darkness': '黑暗注入',
  };

  const DICT_ZH_TO_EN = {};
  Object.keys(DICT_EN_TO_ZH).forEach((en) => {
    const zh = DICT_EN_TO_ZH[en];
    if (!DICT_ZH_TO_EN[zh]) {
      DICT_ZH_TO_EN[zh] = en.replace(/\b\w/g, (c) => c.toUpperCase());
    }
  });

  function isZhLang() {
    const htmlLang = (document.documentElement.lang || '').toLowerCase();
    if (htmlLang) return htmlLang.startsWith('zh');
    const saved = localStorage.getItem('hvapp-lang');
    if (saved) return saved === 'zh';
    return (navigator.language || '').toLowerCase().startsWith('zh');
  }

  function tr(isZh, zh, en) {
    return isZh ? zh : en;
  }

  function localizeTerm(raw, isZh) {
    if (!raw) return '';
    const s = String(raw).trim();
    const low = s.toLowerCase();
    if (isZh) {
      return DICT_EN_TO_ZH[low] || s;
    }
    return DICT_ZH_TO_EN[s] || s;
  }

  function opSymbol(op) {
    return COMPARE_OP[op] || op || '';
  }

  function displayWeaponCategory(cat, isZh) {
    const key = String(cat || '').trim().toUpperCase();
    if (WEAPON_CATEGORIES[key]) return tr(isZh, WEAPON_CATEGORIES[key].zh, WEAPON_CATEGORIES[key].en);
    return cat || '';
  }

  function displayBattleType(bt, isZh) {
    const key = String(bt || '').trim().toUpperCase();
    if (BATTLE_TYPES[key]) return tr(isZh, BATTLE_TYPES[key].zh, BATTLE_TYPES[key].en);
    return bt || '';
  }

  function formatTargetFilter(filter, isZh) {
    if (!filter || typeof filter !== 'object') return '';
    const t = filter.type || '';
    switch (t) {
      case 'effect': {
        const eff = localizeTerm(filter.effectName, isZh);
        const neg = filter.negated !== undefined ? !!filter.negated : true;
        return isZh
          ? `【选${neg ? '无' : '有'}「${eff}」怪】`
          : `[Target ${neg ? 'without' : 'with'} ${eff}]`;
      }
      case 'lowest_hp':
        return tr(isZh, '【选血量最低怪】', '[Lowest HP]');
      case 'highest_hp':
        return tr(isZh, '【选血量最高怪】', '[Highest HP]');
      case 'elite':
        return tr(isZh, '【选精英怪】', '[Elite]');
      case 'position': {
        const idx = filter.index || 2;
        const rev = !!filter.reverse;
        return isZh
          ? (rev ? `【选倒数第${idx}怪】` : `【选正序第${idx}怪】`)
          : (rev ? `[Slot #${idx} from end]` : `[Slot #${idx}]`);
      }
      case 'priority_chain': {
        const n = Array.isArray(filter.tiers) ? filter.tiers.length : 0;
        return tr(isZh, `【优先选怪(${n}级)】`, `[Priority (${n} tiers)]`);
      }
      default:
        return '';
    }
  }

  function formatCondition(c, isZh) {
    if (!c || typeof c !== 'object') return '';
    const yn = c.negated ? tr(isZh, '否', 'No') : tr(isZh, '是', 'Yes');
    switch (c.type) {
      case 'weapon_category':
        return `${tr(isZh, '主手', 'Main')} ${yn} ${displayWeaponCategory(c.category, isZh)}`;
      case 'weapon_prefix':
        return `${tr(isZh, '主手前缀', 'Main Prefix')} ${yn} ${c.prefix || ''}`;
      case 'weapon_suffix':
        return `${tr(isZh, '主手后缀', 'Main Suffix')} ${yn} ${c.suffix || ''}`;
      case 'offhand_category':
        return `${tr(isZh, '副手', 'Offhand')} ${yn} ${displayWeaponCategory(c.category, isZh)}`;
      case 'offhand_prefix':
        return `${tr(isZh, '副手前缀', 'Offhand Prefix')} ${yn} ${c.prefix || ''}`;
      case 'offhand_suffix':
        return `${tr(isZh, '副手后缀', 'Offhand Suffix')} ${yn} ${c.suffix || ''}`;
      case 'target_effect':
        return `${tr(isZh, '怪物', 'Target')} ${yn} ${localizeTerm(c.effectName, isZh)}`;
      case 'target_hp':
        return `${tr(isZh, '怪物HP', 'Target HP')} ${opSymbol(c.op)} ${c.percent}%`;
      case 'target_elite':
        return `${tr(isZh, '怪物', 'Target')} ${yn} ${tr(isZh, '精英', 'Elite')}`;
      case 'player_effect':
        return `${tr(isZh, '自身', 'Self')} ${yn} ${localizeTerm(c.effectName, isZh)}`;
      case 'player_vital': {
        const v = VITAL_LABELS[c.vital] || { zh: c.vital || '', en: c.vital || '' };
        return `${tr(isZh, '自身', 'Self ')}${tr(isZh, v.zh, v.en)} ${opSymbol(c.op)} ${c.percent}%`;
      }
      case 'player_spark':
        return `${tr(isZh, '生命火花', 'Spark of Life')} ${yn} ${tr(isZh, '已触发', 'Triggered')}`;
      case 'enemy_count':
        return `${tr(isZh, '存活怪数', 'Alive Enemies')} ${opSymbol(c.op)} ${c.count}`;
      case 'skill_ready':
        return `${tr(isZh, '可用', 'Ready')} ${yn} ${localizeTerm(c.skillQuery, isZh)}`;
      case 'all_enemies_effect': {
        const eff = localizeTerm(c.effectName, isZh);
        return c.negated
          ? tr(isZh, `存在怪物缺少 ${eff}`, `Any enemy lacks ${eff}`)
          : tr(isZh, `所有怪物都有 ${eff}`, `All enemies have ${eff}`);
      }
      case 'player_effect_duration':
        return `${tr(isZh, '自身', 'Self ')}${localizeTerm(c.effectName, isZh)} ${opSymbol(c.op)} ${c.turns}T`;
      case 'target_effect_duration':
        return `${tr(isZh, '怪物', 'Target ')}${localizeTerm(c.effectName, isZh)} ${opSymbol(c.op)} ${c.turns}T`;
      case 'player_spirit_active':
        return `${tr(isZh, '灵动架势', 'Spirit Stance')} ${yn} ${tr(isZh, '已开启', 'Active')}`;
      case 'round_compare':
        return isZh ? `轮次 ${opSymbol(c.op)} 第${c.round}轮` : `Round ${opSymbol(c.op)} ${c.round}`;
      case 'target_name':
        return `${tr(isZh, '怪物名称', 'Target Name')} ${yn} ${c.nameQuery || ''}`;
      case 'battle_type':
        return `${tr(isZh, '战局', 'Battle')} ${yn} ${displayBattleType(c.battleType, isZh)}`;
      case 'elite_count':
        return `${tr(isZh, '精英数', 'Elites')} ${opSymbol(c.op)} ${c.count}`;
      case 'tower_floor':
        return isZh ? `塔层 ${opSymbol(c.op)} 第${c.floor}层` : `Floor ${opSymbol(c.op)} ${c.floor}`;
      case 'player_level':
        return `${tr(isZh, '等级', 'Lv.')} ${opSymbol(c.op)} ${c.level}`;
      case 'defeated_count':
        return `${tr(isZh, '已击杀', 'Defeated')} ${opSymbol(c.op)} ${c.count}`;
      case 'target_slot':
        return `${tr(isZh, '站位', 'Slot')} ${opSymbol(c.op)} #${c.slot}`;
      case 'round_left':
        return `${tr(isZh, '剩余轮次', 'Rounds Left')} ${opSymbol(c.op)} ${c.rounds}`;
      case 'round_total':
        return `${tr(isZh, '总轮次', 'Total Rounds')} ${opSymbol(c.op)} ${c.rounds}`;
      case 'difficulty_is':
        return `${tr(isZh, '难度', 'Difficulty')} ${yn} ${c.difficulty || ''}`;
      case 'disabled':
        return tr(isZh, '🚫 禁用', '🚫 Disabled');
      default:
        return JSON.stringify(c);
    }
  }

  function actionClassFor(a) {
    if (!a || !a.type) return 'hv-action-skill';
    switch (a.type) {
      case 'cast_skill':
      case 'cast_sequence':
        return 'hv-action-skill';
      case 'use_item':
      case 'use_items_batch':
        return 'hv-action-item';
      case 'basic_action':
        return 'hv-action-basic';
      default:
        return 'hv-action-alert';
    }
  }

  function formatAction(a, isZh) {
    if (!a || typeof a !== 'object') return '';
    switch (a.type) {
      case 'cast_skill': {
        const s = localizeTerm(a.skillQuery, isZh);
        const t = formatTargetFilter(a.targetFilter, isZh);
        return t ? `${tr(isZh, '释放', 'Cast')} ${s} ${t}` : `${tr(isZh, '释放', 'Cast')} ${s}`;
      }
      case 'cast_sequence': {
        const list = Array.isArray(a.skillQueries) ? a.skillQueries : [];
        const seq = list.map((q) => localizeTerm(q, isZh)).join(' → ');
        const t = formatTargetFilter(a.targetFilter, isZh);
        return t ? `${tr(isZh, '顺序', 'Seq')}: ${seq} ${t}` : `${tr(isZh, '顺序', 'Seq')}: ${seq}`;
      }
      case 'use_item': {
        const slot = a.slotKey ? `[${a.slotKey}] ` : '';
        return `${tr(isZh, '使用', 'Use')} ${slot}${localizeTerm(a.itemQuery, isZh)}`;
      }
      case 'use_items_batch': {
        const list = Array.isArray(a.itemQueries) ? a.itemQueries : [];
        const items = list.map((q) => localizeTerm(q, isZh)).join(' + ');
        const t = formatTargetFilter(a.targetFilter, isZh);
        return `${tr(isZh, '同时使用', 'Use Together')}: ${items}${t ? ' ' + t : ''}`;
      }
      case 'basic_action': {
        const mode = String(a.mode || '').toLowerCase();
        const map = {
          attack: tr(isZh, '普通攻击', 'Attack'),
          spirit_on: tr(isZh, '开启灵动架势', 'Enable Spirit Stance'),
          spirit_off: tr(isZh, '关闭灵动架势', 'Disable Spirit Stance'),
          spirit: tr(isZh, '切换灵动架势', 'Toggle Spirit Stance'),
          defend: tr(isZh, '防御', 'Defend'),
          focus: tr(isZh, '专注', 'Focus'),
        };
        const label = map[mode] || a.mode || '';
        const t = formatTargetFilter(a.targetFilter, isZh);
        return t ? `${label} ${t}` : label;
      }
      case 'gui_alert':
        return `${tr(isZh, '弹窗', 'Alert')}: [${a.title || ''}] ${a.message || ''}`;
      case 'gui_toast':
        return `${tr(isZh, '提示', 'Toast')}: ${a.message || ''}`;
      case 'pause_hold':
        return tr(isZh, '暂停长按连击', 'Pause Hold-Attack') + (a.message ? ` (${a.message})` : '');
      case 'stop_all_loops':
        return tr(isZh, '停止所有循环', 'Stop All Loops') + (a.message ? ` (${a.message})` : '');
      case 'play_sound': {
        const sKey = String(a.sound || 'NOTIFICATION').toUpperCase();
        const sLabel = SOUND_LABELS[sKey] ? tr(isZh, SOUND_LABELS[sKey].zh, SOUND_LABELS[sKey].en) : sKey;
        const vol = a.volumePercent != null ? a.volumePercent : 80;
        return `🔊 ${sLabel} (${vol}%)`;
      }
      case 'vibrate':
        return `📳 ${tr(isZh, '振动', 'Vibrate')} ${a.durationMs != null ? a.durationMs : 300}ms`;
      default:
        return JSON.stringify(a);
    }
  }

  function getEffectiveActions(rule) {
    if (Array.isArray(rule.actions) && rule.actions.length > 0) return rule.actions;
    if (rule.action && typeof rule.action === 'object') return [rule.action];
    return [];
  }

  function countTreeNodes(rule) {
    const children = Array.isArray(rule.childRules) ? rule.childRules : [];
    let total = 1;
    for (let i = 0; i < children.length; i++) {
      total += countTreeNodes(children[i]);
    }
    return total;
  }

  function normalizeRules(parsed) {
    if (!parsed) return [];
    if (Array.isArray(parsed)) return parsed;
    if (typeof parsed === 'object') {
      if (Array.isArray(parsed.rules)) return parsed.rules;
      if (Array.isArray(parsed.battleRules)) return parsed.battleRules;
      if (parsed.id || parsed.name || parsed.conditions || parsed.childRules || parsed.actions || parsed.action) {
        return [parsed];
      }
    }
    return [];
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      return navigator.clipboard.writeText(text);
    }
    return new Promise((resolve, reject) => {
      try {
        const ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.focus();
        ta.select();
        const ok = document.execCommand('copy');
        document.body.removeChild(ta);
        if (ok) resolve();
        else reject(new Error('execCommand copy failed'));
      } catch (e) {
        reject(e);
      }
    });
  }

  function createCBlockElement(rule, opts) {
    const { isZh, depth, isParentDisabled, collapsedParent, expandedState, onToggleExpand } = opts;
    const conditions = Array.isArray(rule.conditions) ? rule.conditions : [];
    const children = Array.isArray(rule.childRules) ? rule.childRules : [];
    const actions = getEffectiveActions(rule);
    const hasDisabledCond = conditions.some((c) => c && c.type === 'disabled');
    const isEffectiveDisabled = isParentDisabled || (depth > 0 && rule.enabled === false) || hasDisabledCond;

    const totalNodes = depth === 0 ? countTreeNodes(rule) : 0;
    const isLargeTree = depth === 0 && !opts.alwaysExpanded && (children.length > 3 || totalNodes > 5);
    const shouldTruncate = (isLargeTree && !expandedState) || collapsedParent;
    const maxChildren = depth === 0 ? 3 : 2;
    const visibleChildren = shouldTruncate ? children.slice(0, maxChildren) : children;
    const hiddenChildCount = Math.max(0, children.length - visibleChildren.length);

    const block = document.createElement('div');
    const depthClass = depth >= 2 ? 'depth-2' : `depth-${depth}`;
    block.className = 'hv-cblock ' + depthClass;
    if (rule.repeatInRound) block.classList.add('is-loop');
    if (isEffectiveDisabled) block.classList.add('is-disabled');

    // Header bar
    const header = document.createElement('div');
    header.className = 'hv-cblock-header';

    const kw = document.createElement('span');
    kw.className = 'hv-cblock-kw';
    kw.textContent = rule.repeatInRound
      ? tr(isZh, '🔁 循环(本轮)', '🔁 Loop (Round)')
      : depth === 0
        ? tr(isZh, '如果', 'If')
        : tr(isZh, '子如果', 'Sub-If');
    header.appendChild(kw);

    if (conditions.length === 0) {
      const always = document.createElement('span');
      always.className = 'hv-cblock-always';
      always.textContent = tr(isZh, '始终满足', 'Always True');
      header.appendChild(always);
    } else {
      const logicWord = rule.logic === 'ANY' ? tr(isZh, '或', 'OR') : tr(isZh, '且', 'AND');
      conditions.forEach((c, idx) => {
        if (idx > 0) {
          const logicSpan = document.createElement('span');
          logicSpan.className = 'hv-cblock-logic';
          logicSpan.textContent = logicWord;
          header.appendChild(logicSpan);
        }
        const pill = document.createElement('span');
        pill.className = 'hv-cond-pill' + (c && c.type === 'disabled' ? ' is-disabled-cond' : '');
        pill.textContent = formatCondition(c, isZh);
        header.appendChild(pill);
      });
    }
    block.appendChild(header);

    // Body (left spine + nested children + actions)
    const body = document.createElement('div');
    body.className = 'hv-cblock-body';

    visibleChildren.forEach((child) => {
      body.appendChild(
        createCBlockElement(child, {
          isZh,
          depth: depth + 1,
          isParentDisabled: isEffectiveDisabled,
          collapsedParent: shouldTruncate,
          expandedState: true,
          alwaysExpanded: opts.alwaysExpanded,
        }),
      );
    });

    if (depth > 0 && hiddenChildCount > 0) {
      const more = document.createElement('div');
      more.className = 'hv-cblock-more-hint';
      more.textContent = tr(
        isZh,
        `… 另有 ${hiddenChildCount} 条子积木（展开顶层查看）`,
        `… ${hiddenChildCount} more sub-block(s) (expand root to view)`,
      );
      body.appendChild(more);
    }

    if (isLargeTree) {
      const toggleBtn = document.createElement('button');
      toggleBtn.type = 'button';
      toggleBtn.className = 'hv-cblock-toggle';
      toggleBtn.textContent = expandedState
        ? tr(isZh, `▲ 收起预览（共 ${children.length} 条子规则 / ${totalNodes} 个积木）`, `▲ Collapse (${children.length} sub-rules / ${totalNodes} blocks)`)
        : tr(
            isZh,
            `▼ 展开全部（已折叠 ${hiddenChildCount > 0 ? hiddenChildCount + ' 条子规则 / ' : ''}共 ${totalNodes} 个积木）`,
            `▼ Expand All (${hiddenChildCount > 0 ? hiddenChildCount + ' hidden / ' : ''}${totalNodes} blocks)`,
          );
      toggleBtn.addEventListener('click', () => {
        if (onToggleExpand) onToggleExpand();
      });
      body.appendChild(toggleBtn);
    }

    actions.forEach((act, idx) => {
      const actEl = document.createElement('div');
      actEl.className = 'hv-action-block ' + actionClassFor(act);
      const prefix = actions.length > 1 ? `${idx + 1}. ` : `${tr(isZh, '那么', 'Then')} `;
      actEl.textContent = prefix + formatAction(act, isZh);
      body.appendChild(actEl);
    });

    block.appendChild(body);

    // Bottom C-block foot
    const foot = document.createElement('div');
    foot.className = 'hv-cblock-foot';
    block.appendChild(foot);

    return block;
  }

  function createRuleCard(rule, options) {
    const isZh = isZhLang();
    const card = document.createElement('div');
    card.className = 'hv-rule-card';

    // Top bar (title + badges + top-right Copy JSON button)
    const head = document.createElement('div');
    head.className = 'hv-rule-card-head';

    const meta = document.createElement('div');
    meta.className = 'hv-rule-card-meta';

    const title = document.createElement('span');
    title.className = 'hv-rule-title';
    const isButton = rule.triggerKind === 'CUSTOM_BUTTON';
    title.textContent = (isButton && rule.buttonLabel) ? rule.buttonLabel : (rule.name || tr(isZh, '未命名规则', 'Untitled Rule'));
    meta.appendChild(title);

    if (isButton) {
      const gestureTag = document.createElement('span');
      gestureTag.className = 'hv-rule-tag hv-rule-tag-gesture';
      if (rule.buttonGestureMode === 'LONG_PRESS') {
        const sec = rule.buttonHoldSeconds != null ? rule.buttonHoldSeconds : 1.5;
        gestureTag.textContent = tr(isZh, `长按 ${sec}s`, `Hold ${sec}s`);
      } else {
        const cnt = rule.buttonTapCount != null ? rule.buttonTapCount : 1;
        gestureTag.textContent = cnt <= 1 ? tr(isZh, '单击', 'Tap') : tr(isZh, `连点 ${cnt} 次`, `${cnt}× Tap`);
      }
      meta.appendChild(gestureTag);

      const bindTag = document.createElement('span');
      bindTag.className = 'hv-rule-tag hv-rule-tag-button';
      bindTag.textContent = tr(isZh, '快捷按钮', 'Shortcut Button');
      meta.appendChild(bindTag);
    }

    if (rule.repeatInRound) {
      const loopTag = document.createElement('span');
      loopTag.className = 'hv-rule-tag hv-rule-tag-loop';
      loopTag.textContent = tr(isZh, '🔁 本轮循环', '🔁 Round Loop');
      meta.appendChild(loopTag);
    }

    if (rule.enabled === false) {
      const disTag = document.createElement('span');
      disTag.className = 'hv-rule-tag hv-rule-tag-disabled';
      disTag.textContent = tr(isZh, '已禁用', 'Disabled');
      meta.appendChild(disTag);
    }

    if (options.hideCopy) {
      head.append(meta);
    } else {
      const copyBtn = document.createElement('button');
      copyBtn.type = 'button';
      copyBtn.className = 'hv-rule-copy-btn';
      const defaultCopyLabel = tr(isZh, '📋 复制 JSON', '📋 Copy JSON');
      copyBtn.textContent = defaultCopyLabel;
      copyBtn.setAttribute('aria-label', tr(isZh, '复制规则 JSON 以便导入 APP', 'Copy rule JSON to import into APP'));

      const exportJson = JSON.stringify(rule, null, 2);
      let copyTimer = null;
      copyBtn.addEventListener('click', () => {
        copyText(exportJson)
          .then(() => {
            copyBtn.classList.add('is-copied');
            copyBtn.textContent = tr(isZh, '✓ 已复制', '✓ Copied');
            clearTimeout(copyTimer);
            copyTimer = setTimeout(() => {
              copyBtn.classList.remove('is-copied');
              copyBtn.textContent = defaultCopyLabel;
            }, 1800);
          })
          .catch(() => {
            copyBtn.textContent = tr(isZh, '复制失败', 'Copy failed');
          });
      });

      head.append(meta, copyBtn);
    }
    card.appendChild(head);

    const bodyWrap = document.createElement('div');
    bodyWrap.className = 'hv-rule-card-body';

    let expanded = !!options.expanded;
    function renderTree() {
      bodyWrap.innerHTML = '';
      bodyWrap.appendChild(
        createCBlockElement(rule, {
          isZh,
          depth: 0,
          isParentDisabled: rule.enabled === false,
          collapsedParent: false,
          expandedState: expanded,
          alwaysExpanded: !!options.alwaysExpanded,
          onToggleExpand: () => {
            expanded = !expanded;
            renderTree();
          },
        }),
      );
    }
    renderTree();
    card.appendChild(bodyWrap);
    return card;
  }

  // Track mounted containers so language toggles re-render them live
  const mountedRegistry = [];

  function renderInto(container, jsonOrObject, options) {
    const opts = options || {};
    let parsed = jsonOrObject;
    if (typeof jsonOrObject === 'string') {
      try {
        parsed = JSON.parse(jsonOrObject);
      } catch (err) {
        container.innerHTML = '';
        const errBox = document.createElement('div');
        errBox.className = 'hv-rule-error';
        errBox.textContent = tr(isZhLang(), `规则 JSON 解析失败：${err.message}`, `Invalid rule JSON: ${err.message}`);
        container.appendChild(errBox);
        return;
      }
    }

    const rules = normalizeRules(parsed);
    container.innerHTML = '';
    if (rules.length === 0) {
      const errBox = document.createElement('div');
      errBox.className = 'hv-rule-error';
      errBox.textContent = tr(isZhLang(), '未检测到有效的条件积木规则。', 'No valid battle rules found in JSON.');
      container.appendChild(errBox);
      return;
    }

    const group = document.createElement('div');
    group.className = 'hv-rule-group';
    rules.forEach((rule) => {
      group.appendChild(createRuleCard(rule, opts));
    });
    container.appendChild(group);

    // Register for live language re-rendering
    if (!opts._skipRegister) {
      const existing = mountedRegistry.find((item) => item.container === container);
      if (existing) {
        existing.data = parsed;
        existing.options = opts;
      } else {
        mountedRegistry.push({ container, data: parsed, options: opts });
      }
    }
  }

  function hydrateAll(root) {
    const scope = root || document;

    // 1. <script type="application/json" class="hv-rule-json">...</script>
    scope.querySelectorAll('script.hv-rule-json').forEach((scriptEl) => {
      if (scriptEl.dataset.hvRuleHydrated === '1') return;
      scriptEl.dataset.hvRuleHydrated = '1';
      const mount = document.createElement('div');
      mount.className = 'hv-rule-mount';
      scriptEl.insertAdjacentElement('afterend', mount);
      const expanded = scriptEl.dataset.expanded === 'true';
      const alwaysExpanded = scriptEl.dataset.alwaysExpanded === 'true';
      renderInto(mount, scriptEl.textContent.trim(), { expanded, alwaysExpanded });
    });

    // 2. <div class="hv-rule-embed" data-rule="..." | data-src="..."></div>
    scope.querySelectorAll('.hv-rule-embed').forEach((el) => {
      if (el.dataset.hvRuleHydrated === '1') return;
      const expanded = el.dataset.expanded === 'true';
      const alwaysExpanded = el.dataset.alwaysExpanded === 'true';
      const hideCopy = el.dataset.readonly === 'true';
      const opts = { expanded, alwaysExpanded, hideCopy };

      function loadNow() {
        if (el.dataset.hvRuleHydrated === '1') return;
        el.dataset.hvRuleHydrated = '1';
        if (el.dataset.rule) {
          renderInto(el, el.dataset.rule, opts);
        } else if (el.dataset.src) {
          el.innerHTML = `<div style="padding:12px;font-size:13px;color:var(--text-muted);">${tr(isZhLang(), '正在加载积木预览…', 'Loading block preview…')}</div>`;
          fetch(el.dataset.src)
            .then((r) => {
              if (!r.ok) throw new Error(`HTTP ${r.status}`);
              return r.text();
            })
            .then((txt) => renderInto(el, txt, opts))
            .catch((err) => {
              el.innerHTML = '';
              const errBox = document.createElement('div');
              errBox.className = 'hv-rule-error';
              errBox.textContent = tr(isZhLang(), `加载规则 JSON 失败：${err.message}`, `Failed to load rule JSON: ${err.message}`);
              el.appendChild(errBox);
            });
        }
      }

      // 若嵌套在默认折叠的 <details> 内，延迟到用户首次展开时再按需拉取渲染
      const parentDetails = el.closest('details');
      if (parentDetails && !parentDetails.open) {
        parentDetails.addEventListener('toggle', () => {
          if (parentDetails.open) loadNow();
        });
      } else {
        loadNow();
      }
    });
  }

  function rerenderAll() {
    mountedRegistry.forEach((entry) => {
      if (document.body.contains(entry.container)) {
        renderInto(entry.container, entry.data, Object.assign({}, entry.options, { _skipRegister: true }));
      }
    });
  }

  window.addEventListener('hvapp-lang-change', rerenderAll);
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => hydrateAll(document));
  } else {
    hydrateAll(document);
  }

  global.HvRuleBlocks = {
    render: renderInto,
    hydrateAll,
    rerenderAll,
  };
})(window);
