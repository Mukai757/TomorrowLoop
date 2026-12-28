// 时空深渊 · 星圃巡田。只读，不改方块、不吞物，也不拦截其他交互。
['kubejs:astral_moonrice', 'kubejs:astral_dawnflower'].forEach(cropId => {
  BlockEvents.rightClicked(cropId, event => {
    const held = event.item.id;
    let radius;
    if (held === 'kubejs:astral_ephemeris') radius = 0;
    else if (held === 'kubejs:astral_verdant_core') radius = 1;
    else if (held === 'kubejs:astral_orbit_weave') radius = 2;
    else return;

    const rice = 'kubejs:astral_moonrice';
    const flower = 'kubejs:astral_dawnflower';
    const center = event.block;
    let total = 0;
    let ready = 0;
    let paired = 0;
    let fertile = 0;
    let dark = 0;
    let single = '';
    // 每次巡查单独建立一层函数作用域。Rhino 2001 的循环内 const 会保留首格。
    function inspectCell(b) {
      const id = b.getId();
      if (id !== rice && id !== flower) return;
      const age = Number(b.getProperties().age);
      const light = b.getLight();
      const soil = b.getDown().getId() === 'farmersdelight:rich_soil_farmland';
      const partner = id === rice ? flower : rice;
      const pair = b.getNorth().getId() === partner || b.getSouth().getId() === partner ||
        b.getWest().getId() === partner || b.getEast().getId() === partner;
      total++;
      if (age === 7) ready++;
      if (pair) paired++;
      if (soil) fertile++;
      if (light < 9) dark++;
      if (radius === 0) {
        single = (id === rice ? '§b月晷稻' : '§6晨露花') +
          (age === 7 ? ' §a成熟' : ' §f' + age + '/7') +
          (light < 9 ? '  §c缺光 ' : '  §e光照 ') + light +
          (soil ? '  §a沃土' : '  §7常土') + (pair ? '  §a已间作' : '  §7未间作');
      }
    }
    for (let x = -radius; x <= radius; x++) {
      for (let z = -radius; z <= radius; z++) {
        inspectCell((x === 0 && z === 0) ? center : center.offset(x, 0, z));
      }
    }
    let message = single;
    if (radius > 0) {
      message = (radius === 1 ? '§a种核 3×3' : '§d天幕 5×5') +
        '  §f成熟 ' + ready + '/' + total + '  §b间作 ' + paired;
      if (radius === 2) message += '  §a沃土 ' + fertile + '  §e缺光 ' + dark;
    }
    event.player.setStatusMessage(Text.of(message));
  });
});

ServerEvents.recipes(event => {
  // 只增加具有独立 ID 的配方，不撤销任何原有配方。
  function add(id, json) {
    event.custom(json).id('kubejs:astral/' + id);
  }
  function ingredient(s) {
    return s.charAt(0) === '#' ? { tag: s.substring(1) } : { item: s };
  }
  function stack(item, count) {
    return count > 1 ? { item: item, count: count } : { item: item };
  }
  function craft(id, result, n, ins) {
    add('bench/' + id, { type: 'minecraft:crafting_shapeless', category: 'misc',
      ingredients: ins.map(ingredient), result: stack(result, n) });
  }
  function cut(id, input, outputs) {
    add('board/' + id, { type: 'farmersdelight:cutting',
      ingredients: [ingredient(input)], tool: { tag: 'forge:tools/knives' }, result: outputs });
  }
  function pot(id, result, n, tab, ticks, ins) {
    add('kitchen/' + id, { type: 'farmersdelight:cooking',
      ingredients: ins.map(ingredient), cookingtime: ticks, experience: 0.35,
      recipe_book_tab: tab, result: stack(result, n) });
  }
  function pool(id, input, output, n, mana) {
    add('pool/' + id, { type: 'botania:mana_infusion', input: ingredient(input),
      output: stack(output, n), mana: mana });
  }
  function altar(id, result, n, mana, ins) {
    add('altar/' + id, { type: 'botania:runic_altar', ingredients: ins.map(ingredient),
      output: stack(result, n), mana: mana });
  }
  function petal(id, result, n, ins) {
    add('apothecary/' + id, { type: 'botania:petal_apothecary', ingredients: ins.map(ingredient),
      output: stack(result, n), reagent: { tag: 'botania:seed_apothecary_reagent' } });
  }
  function crush(id, input, result, n) {
    add('crush/' + id, { type: 'ars_nouveau:crush', input: ingredient(input),
      output: [{ chance: 1.0, count: n, item: result, maxRange: 1 }], skip_block_place: false });
  }
  function imbue(id, center, result, n, cost, ring) {
    add('chamber/' + id, { type: 'ars_nouveau:imbuement', input: ingredient(center),
      output: result, count: n, source: cost,
      pedestalItems: ring.map(s => ({ item: ingredient(s) })) });
  }
  function enchant(id, center, result, n, cost, ring) {
    add('apparatus/' + id, { type: 'ars_nouveau:enchanting_apparatus',
      reagent: [ingredient(center)], output: stack(result, n), keepNbtOfReagent: false,
      sourceCost: cost, pedestalItems: ring.map(ingredient) });
  }

  const riceSeed = 'kubejs:astral_moonrice_seed';
  const flowerSeed = 'kubejs:astral_dawnflower_seed';
  const head = 'kubejs:astral_moonrice_head';
  const pearl = 'kubejs:astral_pearl_rice';
  const flower = 'kubejs:astral_dew_blossom';
  const pollen = 'kubejs:astral_pollen';
  const drop = 'kubejs:astral_dewdrop';
  const thread = 'kubejs:astral_dawn_thread';
  const tide = 'kubejs:astral_tide_rune';
  const chart = 'kubejs:astral_ephemeris';
  const core = 'kubejs:astral_verdant_core';
  const weave = 'kubejs:astral_orbit_weave';
  const roll = 'kubejs:astral_field_roll';
  const pie = 'kubejs:astral_surveyor_pie';
  const diver = 'kubejs:astral_diver_ration';
  const supper = 'kubejs:astral_watch_supper';
  const sand = 'underneathtime:time_sand';
  const dust = 'underneathtime:space_dust';
  const petals = 'underneathtime:chronostice_petals';
  const berry = 'ars_nouveau:sourceberry_bush';
  const fiber = 'ars_nouveau:magebloom_fiber';
  const bloom = 'ars_nouveau:magebloom';
  const gem = 'ars_nouveau:source_gem';
  const manaString = 'botania:mana_string';
  const powder = 'botania:mana_powder';
  const straw = 'farmersdelight:straw';
  const dough = 'farmersdelight:wheat_dough';
  const meal = 'minecraft:bone_meal';
  const seed = 'minecraft:wheat_seeds';

  // 苗圃。穗、花皆可留种，手工和法术加工保留不同副产品。
  craft('moonrice_seed', riceSeed, 2, ['farmersdelight:rice', seed, sand, 'minecraft:amethyst_shard']);
  craft('dawnflower_seed', flowerSeed, 2, ['minecraft:dandelion', 'minecraft:cornflower', seed, dust]);
  craft('save_rice', riceSeed, 1, [head]);
  craft('save_flower', flowerSeed, 1, [flower]);
  cut('moonrice', head, [stack(pearl, 2), stack(straw, 1)]);
  cut('dawnflower', flower, [stack(pollen, 2)]);
  crush('moonrice', head, pearl, 3);
  crush('dawnflower', flower, pollen, 3);

  // 联产。保存原有配方的同时，给收成和剩料留出消纳途径。
  craft('compost', 'farmersdelight:organic_compost', 1, [
    'minecraft:dirt', straw, straw, meal, meal, head, flower, pollen, 'farmersdelight:tree_bark']);
  craft('rice_dough', dough, 3, [pearl, pearl, 'minecraft:wheat', 'minecraft:egg']);
  craft('source_berry_roll', 'ars_nouveau:source_berry_roll', 1, [pearl, pearl, dough, berry]);
  craft('press_paper', 'minecraft:paper', 3, [straw, straw, straw, pearl]);
  craft('wick', 'minecraft:candle', 2, [thread, 'minecraft:honeycomb', 'minecraft:honeycomb']);
  craft('rope', 'farmersdelight:rope', 3, [head, straw, straw, fiber]);
  craft('scaffolding', 'minecraft:scaffolding', 6, [
    'minecraft:bamboo', 'minecraft:bamboo', 'minecraft:bamboo', 'minecraft:bamboo',
    'minecraft:bamboo', 'minecraft:bamboo', pollen, straw]);
  craft('flower_feast', 'botania:fertilizer', 1, [pollen, pollen, flower, meal, meal]);
  craft('glow_berries', 'minecraft:glow_berries', 2, [berry, berry, drop, 'minecraft:glowstone_dust']);
  craft('binding', 'minecraft:lead', 2, [thread, fiber, fiber, 'minecraft:slime_ball']);
  craft('survey_map', 'minecraft:map', 1, [
    thread, 'minecraft:compass', 'minecraft:paper', 'minecraft:paper', 'minecraft:paper', 'minecraft:paper']);
  craft('sea_lantern', 'minecraft:sea_lantern', 1, [
    drop, 'minecraft:prismarine_shard', 'minecraft:prismarine_shard',
    'minecraft:prismarine_crystals', 'minecraft:prismarine_crystals', 'minecraft:prismarine_crystals']);

  // 厨锅。四款便携餐各设日常与批量路线，药效由 StartupEvents 的 FoodBuilder 负责。
  pot('field_roll', roll, 2, 'misc', 150, [pearl, pollen, 'farmersdelight:cabbage_leaf',
    'minecraft:carrot']);
  pot('field_roll_picnic', roll, 4, 'misc', 220, [pearl, pearl, drop, 'minecraft:carrot',
    'farmersdelight:cabbage', 'minecraft:dried_kelp']);
  pot('surveyor_pie', pie, 2, 'misc', 180, [dough, berry, pollen, 'minecraft:golden_carrot']);
  pot('surveyor_pie_honey', pie, 3, 'misc', 240, [dough, berry, drop, 'minecraft:golden_carrot',
    'minecraft:honeycomb', 'farmersdelight:pumpkin_slice']);
  pot('diver_ration', diver, 2, 'misc', 180, [pearl, drop, 'minecraft:kelp',
    'minecraft:pufferfish', 'farmersdelight:cod_slice']);
  pot('diver_ration_crew', diver, 5, 'misc', 260, [pearl, pearl, tide, 'minecraft:kelp',
    'farmersdelight:salmon_slice', 'minecraft:pufferfish']);
  pot('watch_supper', supper, 2, 'misc', 240, [pearl, drop, 'minecraft:magma_cream',
    'minecraft:phantom_membrane', 'farmersdelight:onion']);
  pot('watch_supper_patrol', supper, 4, 'misc', 300, [pearl, pearl, thread,
    'minecraft:magma_cream', 'ars_nouveau:wilden_wing', 'minecraft:blaze_powder']);
  pot('steamed_pearl', 'farmersdelight:cooked_rice', 1, 'misc', 100, [pearl]);
  pot('fried_pearl', 'farmersdelight:fried_rice', 1, 'meals', 180, [
    pearl, 'minecraft:egg', 'minecraft:carrot', 'farmersdelight:onion']);
  pot('woodland_rice', 'farmersdelight:mushroom_rice', 1, 'meals', 180, [
    pearl, 'minecraft:red_mushroom', 'minecraft:brown_mushroom', 'minecraft:potato']);
  pot('dew_dumplings', 'farmersdelight:dumplings', 2, 'misc', 180, [
    dough, flower, 'farmersdelight:onion', 'minecraft:brown_mushroom']);
  pot('blossom_cider', 'farmersdelight:apple_cider', 1, 'drinks', 200, [
    'minecraft:apple', 'minecraft:apple', pollen]);

  // 魔力池与花药台。普通种子仅用作收尾的试剂，与配料分开。
  pool('distill', pollen, drop, 1, 900);
  pool('moon_dust', head, powder, 1, 650);
  pool('fertilizer', flower, 'botania:fertilizer', 1, 1400);
  pool('moon_meal', pearl, meal, 2, 1200);
  pool('mana_treat', pie, 'botania:mana_cookie', 1, 16000);
  petal('moonrice', riceSeed, 4, [
    'botania:white_petal', 'botania:light_blue_petal', 'farmersdelight:rice_panicle', sand, petals]);
  petal('dawnflower', flowerSeed, 4, [
    'botania:yellow_petal', 'botania:orange_petal', 'minecraft:dandelion', dust, petals]);
  petal('agricarnation', 'botania:agricarnation', 1, [
    'botania:lime_petal', 'botania:green_petal', 'botania:rune_spring', 'botania:redstone_root', flower, drop]);
  petal('hopperhock', 'botania:hopperhock', 1, [
    'botania:gray_petal', 'botania:light_gray_petal', 'botania:rune_air',
    'botania:redstone_root', head, pollen]);
  petal('jaded_amaranthus', 'botania:jaded_amaranthus', 1, [
    'botania:purple_petal', 'botania:lime_petal', 'botania:rune_spring',
    'botania:redstone_root', pollen, petals]);

  // 符文祭坛。两种潮汐路线分别面向海岛与内陆，消耗单独的活石收尾。
  altar('coastal_tide', tide, 2, 7600, ['botania:rune_water', drop, powder, pearl, dust,
    'minecraft:prismarine_crystals']);
  altar('inland_tide', tide, 2, 8400, ['botania:rune_water', drop, powder, pearl, dust,
    'ars_nouveau:water_essence']);
  altar('dawn_thread', thread, 3, 6300, [manaString, manaString, fiber, fiber, drop, sand]);
  altar('ephemeris', chart, 2, 16000, ['underneathtime:chrono_ingot', 'underneathtime:moon_lens',
    tide, 'botania:mana_diamond', gem, 'botania:mana_glass']);
  altar('rune_earth', 'botania:rune_earth', 2, 6000, [powder, 'botania:manasteel_ingot',
    'farmersdelight:organic_compost', 'minecraft:coal_block', flower]);
  altar('rune_spring', 'botania:rune_spring', 1, 8500, ['botania:rune_water',
    'botania:rune_fire', '#minecraft:saplings', head, flower, petals]);
  altar('rune_air', 'botania:rune_air', 2, 5500, [powder, 'botania:manasteel_ingot',
    thread, 'minecraft:feather', 'minecraft:white_carpet']);

  // 灌注室中的 pedestalItems 使用嵌套 item，附魔装置使用直接 Ingredient。
  imbue('dewdrop', flower, drop, 2, 1400, [berry, 'minecraft:glass', pollen]);
  imbue('dawn_thread', manaString, thread, 2, 1800, [fiber, drop, sand]);
  imbue('soil_essence', gem, 'ars_nouveau:earth_essence', 1, 2000, [
    'minecraft:iron_ingot', 'farmersdelight:organic_compost', flower]);
  imbue('spring_water', gem, 'ars_nouveau:water_essence', 1, 2400, [
    drop, 'minecraft:snowball', 'minecraft:kelp']);
  imbue('clockwork', gem, 'ars_nouveau:manipulation_essence', 1, 2200, [
    'minecraft:redstone', 'underneathtime:time_fragment', thread]);
  imbue('dew_fuel', gem, 'ars_nouveau:fire_essence', 1, 2200, [
    pollen, 'minecraft:blaze_powder', 'minecraft:charcoal']);
  imbue('silken_wind', gem, 'ars_nouveau:air_essence', 1, 2400, [
    thread, 'ars_nouveau:wilden_wing', 'minecraft:feather']);

  enchant('verdant_core', 'farmersdelight:rich_soil', core, 1, 4200, [
    'ars_nouveau:earth_essence', 'botania:rune_earth', 'underneathtime:time_fragment',
    tide, thread, flower, pearl, bloom]);
  enchant('orbit_weave', 'underneathtime:star_core', weave, 1, 7500, [
    chart, core, thread, thread, tide, 'ars_nouveau:manipulation_essence',
    'botania:mana_diamond', 'underneathtime:resonant_wire']);
  // 多余的算片和种核可批量刻录仪式，普通石板合成不受影响。
  enchant('sunrise', chart, 'ars_nouveau:ritual_sunrise', 4, 1800, [
    'ars_nouveau:red_archwood_log', flower, flower, drop, 'minecraft:clock']);
  enchant('moonfall', chart, 'ars_nouveau:ritual_moonfall', 4, 1800, [
    'ars_nouveau:blue_archwood_log', head, 'minecraft:ink_sac', 'minecraft:coal_block', 'minecraft:clock']);
  enchant('overgrowth', core, 'ars_nouveau:ritual_overgrowth', 3, 2600, [
    'ars_nouveau:green_archwood_log', bloom, bloom, bloom, 'ars_nouveau:earth_essence', drop]);
  enchant('harvest', core, 'ars_nouveau:ritual_harvest', 4, 1800, [
    'ars_nouveau:green_archwood_log', 'ars_nouveau:earth_essence', 'minecraft:iron_hoe', head, flower]);
});
