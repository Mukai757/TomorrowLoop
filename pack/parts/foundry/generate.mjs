import {json,here,ov,names} from './art.mjs';
import fs from 'node:fs';
import path from 'node:path';
const book=[], seen=new Set(),removed=[];
const item=s=>s[0]==='@'?'kubejs:line_'+s.slice(1):s[0]==='~'?'underneathtime:'+s.slice(1):s[0]==='!'?'kubejs:mm_'+s.slice(1):s[0]==='%'?'kubejs:astral_'+s.slice(1):s.includes(':')?s:'minecraft:'+s;
const ing=s=>{if(s.startsWith('#'))return {tag:s.slice(1)};const name=item(s);return /^(underneathtime:)(hourglass_[123]|wristwatch|grand_watch)$/.test(name)?{type:'underneathtime:empty_vessel',item:name}:{item:name}};
const stack=(s,n=1)=>n===1?ing(s):{...ing(s),count:n};
const fluid=n=>({fluid:'underneathtime:chronoplasm',amount:n});
function add(key,recipe,note=''){
 const id=key.includes(':')?key:'underneathtime:line/'+key;
 if(seen.has(id))throw new Error(id);seen.add(id);
 book.push({id,recipe,note});
 const [ns,loc]=id.split(':');
 json(ov+'data/'+ns+'/recipes/'+loc,recipe);
}
function shape(id,out,n,rows,symbols,type='minecraft:crafting_shaped'){
 const pattern=rows.split('/');
 const key=Object.fromEntries(Object.entries(symbols).map(([k,v])=>[k,ing(v)]));
 if(pattern.some(row=>row.length!==pattern[0].length)||[...rows.replace(/[/ ]/g,'')].some(k=>!key[k])||Object.keys(key).some(k=>!rows.includes(k)))throw Error('Bad stamp '+id);
 add(id,{type,pattern,key,result:stack(out,n),...(type.includes('mechanical')?{acceptMirrored:true}:{})});
}
function mix(id,out,n,...inputs){add(id,{type:'minecraft:crafting_shapeless',ingredients:inputs.map(ing),result:stack(out,n)});}
function cooking(id,input,out,ticks=200){for(const [key,m] of [['smelting',1],['blasting',.5]])add(key+'/'+id,{type:'minecraft:'+key,ingredient:ing(input),result:item(out),experience:.4,cookingtime:Math.floor(ticks*m)})}
function machine(id,t,a,b,count=1,props={}){
 add(t+'/'+id,{type:'create:'+t,ingredients:(Array.isArray(a)?a:[a]).map(s=>typeof s==='string'?ing(s):s),results:[stack(b,count)],...props})
}
const mek=(k,a,b,n=1,m=1)=>add(k+'/'+item(a).split(':')[1],{type:'mekanism:'+k,input:{ingredient:ing(a),...(m>1?{amount:m}:{})},output:stack(b,n)});
const alloy=(name,a,b,c,n=1)=>add('alloy/'+name,{type:'immersiveengineering:alloy',input0:ing(a),input1:ing(b),result:stack(c,n),time:240});
const press=(a,b,n,mold='plate')=>add('stamp/'+item(b).split(':')[1],{type:'immersiveengineering:metal_press',energy:2600,input:ing(a),mold:'immersiveengineering:mold_'+mold,result:stack(b,n)});
function th(id,k,a,b,n=1,e=4200){
 const input=s=>typeof s==='string'?ing(s):s;
 const opts=Array.isArray(a)?{ingredients:a.map(input)}:{ingredient:input(a)};
 add(k+'/'+id,{type:'thermal:'+k,...opts,result:[typeof b==='string'?stack(b,n):b],energy:e});
}
function inscribe(id,u,m,d,out,n=1){
 add('inscriber/'+id,{type:'ae2:inscriber',mode:'press',ingredients:{top:ing(u),middle:ing(m),bottom:ing(d)},result:stack(out,n)});
}
const change=(id,out,rows,symbols,n=1)=>{removed.push(id);shape(id,out,n,rows,symbols)};
const u=(id,rows,syms)=>change('underneathtime:chronicle/'+id,'~'+id,rows,syms);
const tin='thermal:tin_ingot',invar='thermal:invar_ingot',sig='thermal:signalum_ingot',lum='thermal:lumium_ingot',ender='thermal:enderium_ingot';
const f='ae2:fluix_crystal',ae='ae2:engineering_processor',logic='ae2:logic_processor',calc='ae2:calculation_processor';
const r='redstone',copper='copper_ingot',gold='gold_ingot',iron='iron_ingot',plate='~brass_plate',time='~time_crystal',sand='~time_sand',wire='~resonant_wire',star='~star_core',space='~space_alloy',chrono='~chrono_ingot',bright='~light_spool',shadow='~void_pearl',all='~spacetime_alloy',inlay='~star_inlay',orb='~orbital_gear',lens='~moon_lens',horizon='~horizon_plate';
const infused='mekanism:alloy_infused',reinforced='mekanism:alloy_reinforced',atomic='mekanism:alloy_atomic',ultra='mekanism:ultimate_control_circuit',ie='immersiveengineering:component_steel',precision='create:precision_mechanism',punch='utline:punch';
// 站前市场。先有手工线；用机器以后，同一份金属会变得更经用。
shape('book','utline:timetable',1,' P /RBR/ C ',{P:'paper',R:r,B:'book',C:copper});
shape('strip','@strip',4,' AB/ABA/BA ',{A:plate,B:copper});
mix('cinder','@cinder',4,'charcoal',sand,'brick','redstone');
cooking('mica','@cinder','@mica');
shape('ceramic','@ceramic',4,' C /BMB/ C ',{C:'clay_ball',B:'brick',M:'@mica'});
shape('escapement','@escapement',2,' S /SIS/ R ',{S:'@strip',I:iron,R:r});
shape('scale','@scale',3,'QGQ/BBB',{Q:'quartz',G:'gold_nugget',B:plate});
shape('seal','@seal',3,' C /BAB/ C ',{C:'@ceramic',B:'slime_ball',A:'@strip'});
shape('filament','@filament',6,'WLW',{W:wire,L:lum});
shape('band','@band',4,'PQP/TTT',{P:'paper',Q:time,T:tin});
shape('pulse','@pulse',2,' R /SCS/ R ',{S:'@strip',C:f,R:'~space_dust'});
shape('reservoir','~conduit',12,'GRG/SPS/GRG',{G:'#forge:glass',R:r,S:'@seal',P:plate});
shape('starter_strip','@strip',1,' C / A / C ',{C:copper,A:plate});
mix('treat','~time_sand',2,'amethyst_shard','redstone','glowstone_dust');
mix('lamp','~chronostice',2,'~chronostice_petals','bone_meal','poppy','~time_sand');
mix('transfer','~dispatch',3,'paper','ink_sac',punch);
shape('tune','~metronome',1,' B /RCR/SSS',{B:'note_block',R:r,C:'@escapement',S:'smooth_stone'});
shape('punch_case','~hourglass_2',1,' G /PTP/ G ',{G:'#forge:glass',T:'~hourglass_1',P:punch});
mix('renew','~time_fragment',2,punch,'clock');
mix('trade_ration','farmersdelight:chicken_sandwich',3,punch,'bread','cooked_chicken');
shape('trade_crystal','ae2:certus_quartz_crystal',6,' P /QAQ/ P ',{P:punch,Q:'quartz',A:'amethyst_shard'});
shape('trade_metal',invar,8,' P /INI/ P ',{P:punch,I:iron,N:'thermal:nickel_ingot'});
shape('trade_steel','mekanism:ingot_steel',4,' P /ICI/ P ',{P:punch,C:'charcoal',I:iron});
mix('trade_ore','twilightforest:ironwood_ingot',4,punch,punch,'twilightforest:torchberries','iron_ingot');
mix('trade_vine','slime_ball',4,punch,'cactus','kelp');
mix('trade_quartz','quartz',8,punch,'diorite','glowstone_dust');
mix('trade_shell','shulker_shell',1,punch,punch,'chorus_fruit','end_stone','~void_crystal');
// 机械动力。水车、压床与锯切，不要求黄铜或烈焰人。
machine('spring','pressing',plate,'@strip',3);
machine('line','cutting','@mica','@scale',3,{processingTime:85});
machine('clay','milling','@ceramic','@cinder',1,{processingTime:180});
machine('coil','deploying',['@strip','create:cogwheel'],'@escapement',1);
machine('filament','deploying',[wire,'thermal:lumium_nugget'],'@filament',2);
machine('gasket','mixing',['@ceramic','@strip','dried_kelp','dried_kelp'],'@seal',3);
machine('wash','splashing','@cinder',sand,1);
machine('band','pressing','~memory_foil','@band',4);
machine('airclock','mixing',[fluid(500),f,'@strip','@strip'],'@pulse',3);
machine('dark','mixing',[fluid(750),'blue_ice','~void_crystal'],'@dark_ice',3);
machine('steam','mixing',['@filament',f,'redstone_block','gold_ingot'],'@resonator',2,{heatRequirement:'heated'});
machine('circuit','deploying',['@band',logic],'@processor',1);
machine('chip','deploying',['@processor','@resonator'],'@matrix',1);
machine('dust','crushing',['~deep_time_ore'],'~time_diamond',1,{processingTime:380});
machine('one','crushing','~timesand_ore',sand,4,{processingTime:250});
machine('two','crushing','~void_ore','~void_crystal',3,{processingTime:350});
machine('tracker','cutting','!conductor','create:track',6,{processingTime:220});
shape('precision/engine','@engine',2,'  A  / BCB /DEFGD/ BCB /  A  ',{A:'@bearing',B:'@magnet',C:'@processor',D:precision,E:ie,F:'@resonator',G:orb},'create:mechanical_crafting');
shape('precision/watch','~grand_watch',1,'  A  / BAB /ACDCA/ BAB /  A  ',{A:'@filament',B:invar,C:'@charged',D:'~wristwatch'},'create:mechanical_crafting');
// 热力膨胀。熔岩炉和急速冷冻机把个人时钟和时流隔开。
th('cinder','pulverizer','@mica','@cinder',1);
th('sand','pulverizer','~timesand_ore',sand,5);
th('rift','pulverizer','~void_ore','~void_crystal',3);
th('glass','pulverizer','~rift_glass','~space_dust',1);
th('spring','press',plate,'@strip',3,2200);
th('panel','press','~memory_foil','@band',4,3600);
th('bearing','press',[stack('@magnet',2),'thermal:press_gear_die'],'@bearing',2,8500);
th('brass','smelter',[stack(copper,2),'gold_nugget',sand],plate,6,3200);
th('mica','smelter',[stack('@cinder',2),'amethyst_shard'],'@mica',3,3900);
th('hot','smelter',['@mica',stack('brick',2),'clay_ball'],'@ceramic',8,4800);
th('silk','smelter',[stack(wire,2),lum,'glowstone_dust'],'@filament',12,5200);
th('phase','smelter',[sig,'@pulse',time],'@resonator',2,12000);
th('film','smelter',['@band','@dark_ice',shadow],'@snapshot',4,16800);
th('ore','smelter',[stack('~space_dust',2),stack(iron,2),invar],space,3,4600);
th('pin','smelter',[reinforced,ender,'@dark_ice'],'@magnet',3,22800);
th('clock','crucible','~time_fragment',fluid(300),1,2800);
th('diamond','crucible','~time_diamond',fluid(3600),1,6000);
th('crystal','crucible',time,fluid(180),1,1500);
th('dark','chiller',fluid(3600),'@dark_ice',1,14400);
th('stamp','bottler',['@band',fluid(500)],'@snapshot',1,5100);
th('fill','bottler',['@pulse',fluid(900)],'@charged',1,8100);
th('inductor','bottler',['@mica',fluid(900)],time,1,4600);
// 沉浸工程与通用机械
press(plate,'@strip',4,'wire');press('@mica','@scale',3);press('@magnet','@bearing',1,'gear');
press('~memory_foil','@band',5);press('@charged','@resonator',1,'gear');
alloy('ceramic','brick','@mica','@ceramic',5);alloy('seal','@strip','@ceramic','@seal',2);
alloy('resonator','@charged',sig,'@resonator',2);alloy('invar',invar,'@cinder','@magnet',1);
for(const [a,b,n]of[['~timesand_ore',sand,5],['~void_ore','~void_crystal',3],['@mica','@cinder',1],['~deep_time_ore','~time_diamond',1]]){
 add('crusher/'+item(a).split(':')[1],{type:'immersiveengineering:crusher',energy:4600,input:ing(a),result:stack(b,n),secondaries:[]});
}
for(const [a,b,n]of[['~timesand_ore',sand,4],['~void_ore','~void_crystal',3],['~deep_time_ore','~time_diamond',1],['@mica','@cinder',1],['~rift_glass','~space_dust',1]])mek('crushing',a,b,n);
for(const [a,b,n]of[['@band','@pulse',1],['@pulse','@charged',1],['@charged','@resonator',1],['@cinder','@mica',1],['~timesand_ore',sand,5],['~void_ore','~void_crystal',3],['~memory_foil','@band',3]])mek('enriching',a,b,n);
for(const [a,b,o,n]of[['@pulse',infused,'@resonator',2],['@scale','@filament','@band',4],['@snapshot','~void_crystal','@prism',1],['@magnet',ie,'@bearing',2],['@filament',logic,'@processor',2],['@ceramic','@strip','@seal',2],['@mica','create:andesite_alloy','@escapement',1]]){
 add('combine/'+item(o).split(':')[1],{type:'mekanism:combining',mainInput:{ingredient:ing(a)},extraInput:{ingredient:ing(b)},output:stack(o,n)});
}
// 应用能源。充能与三材料压印，用于工厂模式，也有向下兼容的手工方案。
for(const [a,b]of[['@pulse','@charged'],['@scale','@band']])add('charge/'+b.slice(1),{type:'ae2:charger',ingredient:ing(a),result:ing(b)});
inscribe('logic','@band','@charged','ae2:printed_silicon','@processor');
inscribe('matrix',ae,'@filament','@processor','@matrix');
inscribe('phase',time,'@filament',sand,'@resonator');
inscribe('plate','@scale','@band',calc,'@snapshot');
inscribe('record','@snapshot','!memory_matrix','@processor','@index');
inscribe('gear','@strip','@charged','@strip','@bearing');
inscribe('key','@charged',time,'@filament','~time_fragment');
shape('oscillator','@resonator',1,' R /ACA/ R ',{R:r,A:wire,C:'@charged'});
shape('motherboard','@matrix',1,' F /CAC/ F ',{F:'@filament',C:logic,A:'@processor'});
shape('image','@snapshot',2,'IBI/ S ',{I:'packed_ice',B:'@band',S:shadow});
shape('prism','@prism',2,' L /FQF/ V ',{L:lens,F:'@snapshot',Q:'~rift_glass',V:'~void_crystal'});
shape('bearing','@bearing',2,' C /GAG/ C ',{C:'@magnet',G:'thermal:invar_gear',A:orb});
shape('magnet','@magnet',2,'RFR/ I ',{R:infused,F:'~paradox_dust',I:invar});
shape('engine','@engine',1,'BMB/CRC/GIG',{B:'@bearing',M:'@matrix',C:precision,R:'@resonator',G:orb,I:ie});
shape('manual','@almanac',1,'SYS/FPF/SXS',{S:'@filament',Y:'%ephemeris',F:'@snapshot',P:'book',X:'@processor'});
shape('directory','@index',2,'ACA/IMI/BDB',{A:logic,C:calc,I:'@processor',M:'!memory_matrix',B:'@band',D:'ae2:cell_component_1k'});
shape('ringing','@echo',1,' P /CBC/LAL',{P:'!parallax_lens',C:chrono,B:'bell',L:bright,A:'@resonator'});
shape('box','@blackbox',1,'EHE/CMC/SBS',{E:ender,H:ae,C:'@matrix',M:'@index',S:space,B:'ae2:cell_component_16k'});
shape('relay','@relay',1,'PXP/QMQ/CTC',{P:'@prism',X:'!horizon_core',Q:'!phase_shuttle',M:'@engine',C:'@charged',T:'mekanism:teleportation_core'});
// 重设关键配方，保留原配方编号和低阶路线。
change('thermal:machine_frame','thermal:machine_frame','IGI/CTC/IGI',{I:iron,G:'#forge:glass',T:'thermal:tin_gear',C:'@ceramic'});
change('thermal:rf_coil','thermal:rf_coil','  R/ S /R  ',{R:r,S:'@strip'});
change('ae2:network/blocks/controller','ae2:controller','SFS/PEP/SFS',{S:'ae2:smooth_sky_stone_block',F:f,P:'@processor',E:ae});
change('ae2:network/blocks/storage_drive','ae2:drive','IEI/GSG/IEI',{I:iron,E:ae,G:'ae2:fluix_glass_cable',S:'@seal'});
change('ae2:network/crafting/cpu_crafting_unit','ae2:crafting_unit','ICI/GPG/ICI',{I:iron,C:calc,G:'ae2:fluix_glass_cable',P:'@processor'});
change('ae2:network/crafting/molecular_assembler','ae2:molecular_assembler','IQI/ACF/IRI',{I:iron,Q:'ae2:quartz_glass',A:'ae2:annihilation_core',F:'ae2:formation_core',C:'crafting_table',R:'@resonator'});
change('ae2:network/blocks/quantum_link','ae2:quantum_link','GPG/PLP/GPG',{G:'ae2:quartz_glass',P:'ae2:fluix_pearl',L:'@prism'});
change('mekanism:steel_casing','mekanism:steel_casing','SGS/CIC/SGS',{S:'#forge:ingots/steel',G:'#forge:glass',C:'@seal',I:'mekanism:ingot_osmium'});
change('mekanism:digital_miner','mekanism:digital_miner','APA/SRS/TCT',{A:atomic,P:'@prism',S:'mekanism:logistical_sorter',R:'mekanism:robit',T:'mekanism:teleportation_core',C:'mekanism:steel_casing'});
change('fluxnetworks:fluxcore','fluxnetworks:flux_core','FOF/PEP/FOF',{F:'fluxnetworks:flux_dust',O:'obsidian',E:'ender_eye',P:'@processor'},4);
change('create:crafting/kinetics/mechanical_crafter','create:mechanical_crafter',' E /SBS/ C ',{E:'create:electron_tube',B:'create:brass_casing',C:'crafting_table',S:'@escapement'},3);
u('star_loom','ARA/MLM/AGA',{A:space,R:wire,M:lens,L:'~brass_casing',G:'@escapement'});
u('hour_producer','CDC/FLF/CPC',{C:chrono,D:'~time_diamond',F:bright,L:'~minute_producer',P:'@resonator'});
u('day_producer','HTH/VAV/HPH',{H:horizon,T:'!hourglass',V:'~void_crystal',A:'~hour_producer',P:'@processor'});
u('spindle','HVH/CGC/ASA',{H:horizon,V:'~void_crystal',C:chrono,G:'!phase_fiber',A:space,S:star});
u('rift_miner','AHA/VPV/SCS',{A:all,H:horizon,V:'~void_crystal',P:'diamond_pickaxe',S:'@prism',C:star});
u('month_producer','ASA/PDP/AIA',{A:all,S:star,P:'~zenith_prism',D:'~day_producer',I:'@index'});
u('distiller','AZA/HSH/BCB',{A:all,Z:'~zenith_prism',H:horizon,S:star,B:'@bearing',C:'~brass_casing'});
u('year_producer','VLV/MAM/VSV',{V:'~void_frame',L:'!parallax_lens',M:'~midnight',A:'~month_producer',S:all});
u('space_producer_3','HVH/CPC/HBH',{H:horizon,V:'~void_crystal',C:chrono,P:'~space_producer_2',B:'@bearing'});
u('space_producer_5','VIV/APA/VCV',{V:'~void_frame',I:'@index',A:all,P:'~space_producer_4',C:'~space_coil'});
// 第八章。终局件永远不依赖身份或不可再生战利品。
shape('signal','utline:signal',1,'BSB/TCT/FPF',{B:'~station_clock',S:'@index',T:'!tide_brass',C:'@blackbox',F:'~void_frame',P:'~eternity'});
shape('bogie','@bogie',1,'RBR/CEC/TAT',{R:'create:railway_casing',B:'@bearing',C:ie,E:'@engine',T:'create:track',A:atomic});
shape('tunnel','@tunnel',1,'QHQ/AVA/MDM',{Q:'ae2:quantum_ring',H:'!horizon_core',A:'!anchor_ring',V:'~void_frame',M:'@magnet',D:'ae2:spatial_cell_component_16'});
shape('ephemeron','@ephemeron',1,'PLP/AWA/SCS',{P:'!parallax_lens',L:'~zenith_prism',A:'@almanac',W:'%orbit_weave',S:star,C:calc});
shape('conductor','@conductor',1,'FTF/GEG/AXA',{F:'!phase_fiber',T:'twilightforest:ironwood_ingot',G:'%verdant_core',E:'@echo',A:all,X:'botania:terrasteel_ingot'});
shape('singularity','@singularity',1,'UBU/KHK/SRS',{U:ultra,B:'@blackbox',K:'ae2:cell_component_64k',H:'!meridian_heart',S:'ae2:singularity',R:'@relay'});
shape('midnight','@midnight',1,'YMT/WEW/BRB',{Y:'~yesterday',M:'~midnight',T:'~tomorrow',W:'%orbit_weave',E:'~eternity',B:'@almanac',R:'@relay'});
const counts={};
for(const row of book)counts[row.recipe.type]=(counts[row.recipe.type]||0)+1;
for(const k in names){
 if(!book.some(r=>JSON.stringify(r.recipe.result||r.recipe.results||r.recipe.output||'').includes('"'+k+'"')))throw Error('No producer '+k);
}
fs.writeFileSync(here+'catalog.json',JSON.stringify({counts,removed,book},null,2)+'\n');
console.log(counts,book.length+' recipes, '+removed.length+' substitutions');
