// 时空深渊 · 星圃。种子由 crop 自动命名为 <方块名>_seed。
// 每块农田仅在自己的随机刻读取光照、土壤和四个直接邻格。
StartupEvents.registry('block', event => {
  function plant(crop, id, name, partner, partnerName, produce, harvest, seedName) {
    crop.displayName(name);
    crop.age(7, boxes => {
      for (let i = 0; i <= 7; i++) boxes.shape(i, 0, 0, 0, 16, 2 + 2 * i, 16);
    });
    for (let i = 0; i <= 7; i++) {
      crop.texture(String(i), 'kubejs:block/astral_' + id + '_stage' + i);
    }
    crop.crop('kubejs:astral_' + produce);
    crop.crop('kubejs:astral_' + produce, 0.35);
    crop.item(seed => {
      seed.displayName(seedName);
      seed.texture('kubejs:item/astral_' + id + '_seed');
      seed.tooltip('§a耕地播种 · 光照至少 9 · 收获' + harvest);
      seed.tooltip('§7紧邻' + partnerName + '，或改用沃土耕地，可加快生长。');
      seed.tooltip('§8两项加成叠加，斜角不计。');
    });
    crop.growTick(ctx => {
      const b = ctx.block;
      if (b.getLight() < 9) return 0;
      const soil = b.getDown().getId() === 'farmersdelight:rich_soil_farmland';
      const pair = b.getNorth().getId() === partner || b.getSouth().getId() === partner ||
        b.getWest().getId() === partner || b.getEast().getId() === partner;
      // BasicCropBlockJS 每次随机刻判定 1 / (floor(25 / speed) + 1)。
      if (soil && pair) return 13;
      return soil || pair ? 9 : 5;
    });
  }
  plant(event.create('astral_moonrice', 'crop'), 'moonrice', '月晷稻',
    'kubejs:astral_dawnflower', '晨露花', 'moonrice_head', '月晷稻穗', '月晷稻种');
  plant(event.create('astral_dawnflower', 'crop'), 'dawnflower', '晨露花丛',
    'kubejs:astral_moonrice', '月晷稻', 'dew_blossom', '晨露花', '晨露花种');
});

StartupEvents.registry('item', event => {
  event.create('astral_moonrice_head').displayName('月晷稻穗')
    .tooltip('§7在砧板上用刀脱壳，保留米粒和草秆。')
    .tooltip('§8工作台留种，粉碎法术多得米。');
  event.create('astral_pearl_rice').displayName('月珠米')
    .tooltip('§7一粒米里，映着整座夜空。')
    .tooltip('§b厨锅主食 · 潮汐符印的白色刻度');
  event.create('astral_dew_blossom').displayName('晨露花')
    .tooltip('§7在砧板上取粉，或在工作台留种。')
    .tooltip('§8摘花时请给采蜜的朋友留一两株。');
  event.create('astral_pollen').displayName('星露粉')
    .tooltip('§7投入魔力池凝成晶滴，也能做花肥和点心。');
  event.create('astral_dewdrop').displayName('星露晶滴')
    .tooltip('§b魔力凝露 · 织线、制符、调味')
    .tooltip('§7从魔力池捞起，或在灌注室中提炼。');
  event.create('astral_dawn_thread').displayName('晨光纱')
    .tooltip('§7以蕴魔丝线为经，法师之花为纬。')
    .tooltip('§b灌注室或符文祭坛 · 用于种核与天幕织网');
  event.create('astral_tide_rune').displayName('潮汐符印')
    .tooltip('§7海潮每退一格，钟面就多一道刻痕。')
    .tooltip('§b消耗品 · 用于星历算片、四季种核和潮息粽');
  event.create('astral_ephemeris').displayName('星历算片')
    .tooltip('§b手持右击月晷稻或晨露花丛，查看生长条件。')
    .tooltip('§7测量不消耗算片。织造天幕时会消耗。');
  event.create('astral_verdant_core').displayName('四季种核')
    .tooltip('§a右击两种星圃作物，统计 3×3 范围的成熟与间作。')
    .tooltip('§7可反复巡田，也可投入天幕织造。');
  event.create('astral_orbit_weave').displayName('天幕织网')
    .tooltip('§d右击星圃作物，巡查同层 5×5 农田。')
    .tooltip('§7显示成熟、间作、沃土和缺光的株数，不消耗织网。')
    .tooltip('§8把三座世界的星空，缝在一张网里。');

  event.create('astral_field_roll').displayName('风行饭卷')
    .tooltip('§a疾行便当 · 快速食用 · 速度 1:30')
    .food(f => f.hunger(6).saturation(0.45).fastToEat()
      .effect('minecraft:speed', 1800, 0, 1));
  event.create('astral_surveyor_pie').displayName('星莓酥')
    .tooltip('§b暗室测绘 · 可饱腹食用 · 夜视 2:00')
    .food(f => f.hunger(5).saturation(0.45).alwaysEdible()
      .effect('minecraft:night_vision', 2400, 0, 1));
  event.create('astral_diver_ration').displayName('潮息粽')
    .tooltip('§b水下采集 · 可饱腹食用 · 水下呼吸 3:00')
    .food(f => f.hunger(7).saturation(0.5).alwaysEdible()
      .effect('minecraft:water_breathing', 3600, 0, 1));
  event.create('astral_watch_supper').displayName('守夜团子')
    .tooltip('§6下界踏勘 · 可饱腹食用 · 抗火 3:00 · 缓降 1:30')
    .food(f => f.hunger(8).saturation(0.55).alwaysEdible()
      .effect('minecraft:fire_resistance', 3600, 0, 1)
      .effect('minecraft:slow_falling', 1800, 0, 1));
});

// Harvest With Ease 在 Forge HIGH 优先级收割。仅当巡田器对准星圃作物时，
// 用它公开的检查事件跳过本次收割，让后续右击事件仍能读取真实的成熟状态。
if (Platform.isLoaded('harvestwithease')) {
  ForgeEvents.onEvent('crystalspider.harvestwithease.api.event.HarvestWithEaseEvent$RightClickHarvestCheck', event => {
    const held = event.getEntity().getItemInHand(event.getHand()).id;
    if (held !== 'kubejs:astral_ephemeris' && held !== 'kubejs:astral_verdant_core' &&
        held !== 'kubejs:astral_orbit_weave') return;
    const id = event.getLevel().getBlock(event.getPos()).getId();
    if (id === 'kubejs:astral_moonrice' || id === 'kubejs:astral_dawnflower') {
      event.setCanHarvest(false);
    }
  });
}
