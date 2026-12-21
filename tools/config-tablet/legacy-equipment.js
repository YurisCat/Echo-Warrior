// Historical input for the star map and simple demo only. See settings.js for current design.
function legacyEquipment(){
  return {
    name:'装备饰品', icon:'plate_armor_accessory', title:'装备效果', caption:'按装备提供的属性计算',
    left:[
      value('armorEffect','盔甲效果','plate_armor_accessory','只调整穿戴盔甲后获得的属性。100% 表示完整获得盔甲加成。',100,0,300,5,'%',IDEA),
      value('weaponEffect','武器效果','fractured_crystal_blade_accessory','调整武器提供的属性。基础攻击力倍率独立计算。100% 表示完整获得武器加成。',100,0,300,5,'%',IDEA),
      value('accessoryEffect','饰品效果','viking_tortoise_brooch_accessory','调整饰品的数值加成。此处只演示属性增减，特殊机制和触发概率保持不变。',100,0,300,5,'%',OPTION)
    ],
    right:[
      {key:'gearCurve',name:'装备随等级成长',icon:'growing_valor',source:IDEA,kind:'curve',initial:{on:false,from:0,to:80,low:20,high:100},
        text:'开启后，盔甲和武器随英灵等级逐渐发挥效果。点击设置起止等级和效果百分比。'},
      toggle('gearEnchant','装备附魔','purity_legacy','让盔甲和武器上的附魔也能生效。普通生物附魔书的保留规则另设开关。'),
      toggle('gearAffixes','模组词条','viking_cloak_pin_accessory','允许兼容的第三方装备词条参与属性计算。具体支持哪些词条还有待验证。')
    ]
  };
}
