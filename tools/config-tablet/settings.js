// The final tablet stacks the two sections. Earlier mock-ups used two branches.
const CURRENT = '已有配置', IDEA = '调节方案', OPTION = '候选规则', EXTRA = '扩展示例';
const EQUIPMENT = '装备方案';
function value(key, name, icon, text, initial, min, max, step, unit, source = IDEA, more = {}) {
  return {key, name, icon, text, initial, min, max, step, unit, source, kind:'number', ...more};
}
function multiplier(key, name, icon, text, max = 5, source = IDEA) {
  return value(key, name, icon, text, 1, .1, max, .05, '×', source);
}
function toggle(key, name, icon, text, initial = false, source = OPTION) {
  return {key, name, icon, text, initial, source, kind:'toggle'};
}
const groups = [
  {
    name:'英灵属性', icon:'attack_damage', title:'全部英灵', caption:'六名英灵共用这组倍率',
    left:[
      multiplier('attack','攻击力','attack_damage','只调整英灵自身攻击力。武器额外攻击力单独折算后再加上，技能按合计值计算。'),
      multiplier('attackSpeed','攻击速度','attack_speed','调整英灵自身的普攻速度，仍受动作时长限制。武器相对长剑的快慢差异在「装备饰品」中单独设置。',3),
      multiplier('reach','攻击范围','crescent_blade','影响近战普攻距离和普通射击的射程。索敌距离、技能范围和横扫角度保持独立。',2),
      multiplier('sight','索敌范围','alert_range','决定主动搜索敌人的距离。等待时最多 8 格，其他模式最多 32 格。',2)
    ],
    right:[
      multiplier('health','最大生命','health','调整最大生命。提高上限时保留原有血量，降低时只截去超出新上限的部分。'),
      multiplier('armor','护甲','armor','只调整英灵自身的基础护甲。弓箭手初始护甲为 0，倍率不会增加这部分护甲。盔甲提供的护甲另算。'),
      multiplier('resist','击退抗性','legionary_bulwark','按原抗性乘算。例如原本 20% 的抗性调到 1.5 倍，结果为 30%。',3),
      multiplier('move','移动速度','movement_speed','影响陆地移动速度。技能位移、瞬移距离和水中加速保持原值。',2)
    ]
  },
  {
    name:'成长经验', icon:'wisdom_legacy', title:'等级与经验', caption:'调整升级节奏与每级增幅',
    left:[
      value('maxLevel','等级上限','level','上限降低时保留遗物已培养的等级和经验，调高后恢复。现有正式版修改后需重启。',100,1,1000000,1,'级',CURRENT,{slideMax:200, quick:[30,100,200,1000]}),
      multiplier('xpNeed','升级所需经验','training_notes_accessory','倍率越大，升级越慢。当前每级需要 15 加上当前等级的两倍经验。',5,OPTION),
      toggle('assistXP','助攻经验','twin_oath_badge_accessory','开启后，参与过战斗的英灵也能获得成长经验。不会额外生成供玩家拾取的经验球。')
    ],
    right:[
      multiplier('hpGrowth','生命成长','heart_sprout_amber_accessory','只调整升级增加的生命。设为 2 倍时，每级增量翻倍，一级生命保持原值。',5,OPTION),
      multiplier('attackGrowth','攻击成长','courage_legacy','只调整升级增加的攻击力，与全等级生效的攻击力倍率分开计算。',5,OPTION),
      value('armorGrowth','每级护甲','fortitude_legacy','每升一级额外增加的护甲点数。设为 0 沿用原来的固定护甲，一级不加。',0,0,2,.05,'点',OPTION)
    ]
  },
  {
    name:'装备饰品', icon:'plate_armor_accessory', title:'装备继承', caption:'所有英灵共用，独立于自身属性倍率',
    left:[
      value('armorInheritance','盔甲属性继承','plate_armor_accessory','从盔甲获得的护甲、护甲韧性等基础属性比例。英灵自身的护甲倍率只作用于自身。',50,0,300,1,'%',EQUIPMENT,
        {fullName:'盔甲属性继承倍率',bonus:'护甲与护甲韧性'}),
      value('weaponDamageInheritance','武器攻击力继承','fractured_crystal_blade_accessory','武器额外攻击力按此折算，完整计入对应攻击方式的技能伤害。纯伤害型武器附魔也按此折算。',50,0,300,1,'%',EQUIPMENT,
        {fullName:'武器攻击力继承倍率',bonus:'武器额外攻击力'}),
      value('weaponSpeedInheritance','武器攻速继承','attack_speed','按相对长剑的攻速差修正近战普攻。与等级、技能动画、冷却和充能无关。',50,0,300,1,'%',EQUIPMENT,
        {fullName:'武器攻击速度继承倍率',bonus:'武器攻速差异'}),
      value('accessoryEffect','饰品效果倍率','viking_tortoise_brooch_accessory','独立调整饰品数值加成，不受盔甲或武器继承倍率影响。沿用原方案，特殊机制和触发概率保持不变。',100,0,300,1,'%',EQUIPMENT)
    ],
    right:[
      {key:'weaponAreaEffectMode',name:'武器群攻特效',icon:'zan',source:EQUIPMENT,kind:'choice',initial:'restore',
        options:['尽可能还原','疯狂派对','无聊平衡'],values:['restore','party','balanced'],
        summaries:['沿用原规则，未知时每段最多一次','每段逐个目标判定','每段最多尝试一次'],
        details:[
          '尽量遵循玩家使用该武器时的群攻规则。无法可靠识别时，每个独立攻击段最多主动尝试一次。',
          '普攻或技能直接命中的每个敌人可独立判定。同一段对同一敌人只算一次。',
          '每个独立攻击段最多主动尝试一次武器特效，与命中的敌人数无关。'
        ],
        warning:'疯狂派对可能造成数值失衡，极端情况下会拖慢服务器。',
        text:'遵循原武器的概率、冷却和资源消耗。流血、反伤、连锁闪电、武器爆炸等衍生伤害不会再次触发特效。'},
      toggle('equipmentEnchantments','装备附魔','purity_legacy','功能型附魔尽量完整继承，伤害型附魔跟随对应装备倍率。耐久相关附魔按原物品规则处理。生物附魔书的保留另设开关。',true,EQUIPMENT),
      toggle('modSpecialEffects','模组特殊效果','viking_cloak_pin_accessory','尽量保留武器和盔甲被动、套装效果、电力吸伤与符文护盾。特殊防御可吸收 100% 伤害，仍须照常消耗能量等资源。暂不通用支持主动按键技能。',true,EQUIPMENT),
      {...toggle('equipmentGrowth','装备随等级成长','growing_valor','关闭时直接采用固定继承倍率。开启后的衔接方式待讨论，武器攻速默认不参与成长。',false,'待讨论'),reserved:true}
    ]
  },
  {
    name:'召唤阵亡', icon:'test_echo_summoner', title:'召唤规则', caption:'限制按每位玩家分别计算',
    left:[
      value('maxLivingEchoesPerController','每人总上限','follow','每位控制者同时在场的英灵总数，0 表示不限。降低上限时保留已在场的英灵。',0,0,1000000,1,'名',CURRENT,{slideMax:20,zero:'不限',quick:[0,1,3,6]}),
      value('maxSame','同种上限','roman_legionary_relic','限制每位玩家同时召唤同一种英灵的数量。设为 1 时，仍可同时带不同种类的英灵。',0,0,1000000,1,'名',OPTION,{slideMax:10,zero:'不限',quick:[0,1,2,3]}),
      toggle('protectOthers','保护他人英灵','peacemaker_accessory','开启后禁止英灵攻击其他玩家的英灵。关闭时仍保留原有队伍和盟友保护。',true)
    ],
    right:[
      value('respawn','阵亡重召冷却','substitute_doll_accessory','阵亡后，同一遗物需要等待多久才能再召唤。主动收回不触发。设为 0 可立即重召。',0,0,86400,1,'秒',OPTION,{slideMax:300,quick:[0,30,60,300]}),
      {key:'death',name:'阵亡惩罚',icon:'undead_slayer',source:OPTION,kind:'choice',initial:0,options:['无惩罚','清空本级经验','掉一级并清空经验'],short:['无','清经验','掉一级'],text:'只在阵亡时结算。掉级最低到 1 级，主动收回不会损失经验。'},
      toggle('tbf','沿用伙伴冷却','wait','安装「真正的永恒伙伴」并支持联动时，优先使用它的复活时间。否则使用本页的阵亡重召冷却。',false,OPTION)
    ]
  },
  {
    name:'燃料恢复', icon:'moondew_bottle_accessory', title:'灵魂燃料', caption:'召唤与脱战恢复各自计费',
    left:[
      value('capacity','燃料容量','moondew_bottle_accessory','单个召唤器可储存的燃料上限。放入的材料必须能完整转化才会被消耗。',1000,1,100000,10,'点',EXTRA,{slideMax:5000}),
      value('summonCost','召唤消耗','summon_cost_ratio','每次成功召唤消耗的基础燃料，随后再计入天赋和饰品修正。英灵在场时不持续扣费。',100,0,10000,5,'点',EXTRA,{slideMax:500}),
      value('soulFuel','灵魂沙与灵魂土','memory_ritual_knife_accessory','每个灵魂沙或灵魂土提供的燃料点数，两种材料使用同一数值。',50,1,1000,1,'点',EXTRA,{slideMax:200}),
      value('fleshFuel','腐肉燃料值','feast_ham_accessory','每个腐肉转化的燃料点数。',20,1,1000,1,'点',EXTRA,{slideMax:200})
    ],
    right:[
      value('restDelay','脱战等待','night_owl','脱离战斗多久后开始自然恢复。受击、锁定目标或再次参战会打断恢复。',5,0,120,1,'秒',EXTRA),
      value('healPeriod','恢复间隔','windchaser_feather_accessory','自然恢复两次结算之间的时间。间隔越短，生命和燃料变化越快。',2,.5,60,.5,'秒',EXTRA),
      value('healAmount','单次恢复','blood_pact_fang_accessory','每次自然恢复最多补回的生命点数。快满血时只补足缺少的部分。',1,.25,20,.25,'点',EXTRA),
      value('healCost','每点恢复消耗','viking_antler_comb_accessory','每实际补回 1 点生命消耗的基础燃料。燃料不够时暂停自然恢复。',2,0,50,.25,'点',EXTRA)
    ]
  },
  {
    name:'特殊规则', icon:'viking_thors_hammer_accessory', title:'世界与兼容', caption:'维京掠夺、考古与模组联动',
    left:[
      toggle('allowBossPlunder','允许掠夺首领','viking_berserker_relic','允许维京狂战士从首领身上掠夺物品。首领由 c:bosses 标签识别。',false,CURRENT),
      toggle('sharePlunderHistory','共享掠夺记录','coastal_raider','一名狂战士成功掠夺后，所有狂战士再掠夺该目标的概率都会降低。关闭后按遗物分别记录。',true,CURRENT),
      toggle('preserveEnchantWithMobBooks','保留生物附魔','knowledge_fragment_collection','仅适用于 1.20.1 Forge 的 Enchant With Mob。普通附魔书词条随原遗物保留，阵亡重召也能恢复。',true,CURRENT)
    ],
    right:[
      value('battlefieldTime','战场复用冷却','knowledge_fragment','保底方块消失后，该区域再次允许生成战场前要等多久。到时还要满足地形和加载条件。',20,0,1440,1,'分钟',EXTRA,{slideMax:120}),
      toggle('nearbyLoot','多人额外掉落','light_gathering_magnet_accessory','尝试为考古点附近 16 格内的其他玩家额外抽取战利品。关闭时每个方块全服共享一份。'),
      multiplier('skillReach','技能范围','guandao_combo','单独试调技能的伤害半径。普通攻击距离、冲刺位移和技能冷却保持不变。',2,EXTRA)
    ]
  }
];
// The archived star map and simple mock-up keep their original curve editor.
if(typeof legacyEquipment==='function')groups[2]=legacyEquipment();
if(typeof configureHanddrawn==='function')configureHanddrawn(groups);
const fields = groups.flatMap((g,i) => [...g.left,...g.right].map(f => Object.assign(f,{group:i})));
const byKey = Object.fromEntries(fields.map(f=>[f.key,f]));
const defaults = Object.fromEntries(fields.map(f=>[f.key,f.initial]));
const relics = ['roman_legionary','aztec_warrior','egyptian_archer','guandao_warrior','japanese_samurai','viking_berserker'];
