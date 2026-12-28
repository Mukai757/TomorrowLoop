// 本地行为与包内依赖检查。传入整包实际导出的 items.txt，额外检查全部物品 ID。
import { strict as assert } from 'node:assert';
import { createHash } from 'node:crypto';
import { readFileSync, existsSync, readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { runInNewContext } from 'node:vm';
import path from 'node:path';

const dir=fileURLToPath(new URL('..',import.meta.url));
const base=path.join(dir,'overrides','kubejs');
const k='kubejs:astral_';
const ns='underneathtime:astral/';
const items=new Map(), crops=new Map(), handlers=new Map(), recipes=new Map();
const registry=new Set();
if(process.argv[2])for(const row of readFileSync(process.argv[2],'utf8').split(/\r?\n/))
  if(row.trim())registry.add(row.split('\t')[0]);
const refs=new Set();
function checkRef(id) {
  assert.match(id,/^[a-z0-9_]+:[a-z0-9_\/.-]+$/);
  refs.add(id);
  if(id.startsWith('kubejs:'))assert(items.has(id),'unregistered '+id);
  else if(registry.size)assert(registry.has(id),'missing from export '+id);
}
function walkIngredient(obj) {
  if(Array.isArray(obj))return obj.forEach(walkIngredient);
  if(obj && typeof obj==='object') {
    for(const [key,v] of Object.entries(obj)){
      if((key==='item'||key==='output')&&typeof v==='string')checkRef(v);
      if(key==='count')assert(Number.isInteger(v)&&v>=1&&v<=64);
      if(key==='tag')assert(['botania:seed_apothecary_reagent','minecraft:saplings','forge:tools/knives'].includes(v));
      walkIngredient(v);
    }
  }
}
function fresh(map,key,value) {
  assert(!map.has(key),'duplicate '+key);map.set(key,value);return value;
}
function item(id) {
  const d=fresh(items,'kubejs:'+id,{id,lines:[],texture:'kubejs:item/'+id});
  return {
    texture(s){d.texture=s;return this},
    displayName(s){d.name=s;return this},
    tooltip(s){d.lines.push(s);return this},
    food(f){
      const a=d.food={effects:[]};
      f({
        hunger(n){a.h=n;return this},saturation(n){a.s=n;return this},
        fastToEat(){a.fast=true;return this},alwaysEdible(){a.full=true;return this},
        effect(e,t,i,p){a.effects.push({e,t,i,p});return this}
      });
      return this;
    }
  };
}
const StartupEvents={registry(kind,fn){
  if(kind==='item')return fn({create:item});
  assert.equal(kind,'block');
  fn({create(id,ctor){
    assert.equal(ctor,'crop');
    const data=fresh(crops,'kubejs:'+id,{shapes:[],drops:[],stages:[]});
    return {
      displayName(s){data.name=s;return this},
      age(n,f){data.max=n;f({shape(i,...shape){data.shapes[i]=shape}});return this},
      texture(i,t){data.stages[+i]=t;return this},
      crop(out,p=1){data.drops.push({out,p});return this},
      item(f){f(item(id+'_seed'));return this},
      growTick(f){data.roll=f;return this}
    };
  }});
}};
const BlockEvents={rightClicked(id,f){fresh(handlers,id,f)}};
const ServerEvents={recipes(f){
  f({custom(json){return {id(name){fresh(recipes,name,JSON.parse(JSON.stringify(json)))}}}});
}};
let hwe;
const Platform={isLoaded:id=>id==='harvestwithease'};
const ForgeEvents={onEvent(id,fn){
  assert.equal(id,'crystalspider.harvestwithease.api.event.HarvestWithEaseEvent$RightClickHarvestCheck');
  hwe=fn;
}};
for (const type of ['startup','server']) {
  const script=path.join(base,type+'_scripts','ut_astral.js');
  runInNewContext(readFileSync(script,'utf8'),{StartupEvents,BlockEvents,ServerEvents,ForgeEvents,Platform,Text:{of:q=>q}},
    {filename:script,timeout:2000});
}
assert.equal(items.size,16);assert.equal(crops.size,2);assert.equal(handlers.size,2);
assert.equal([...items.values()].filter(d=>d.food).length,4);
const textures=new Set();
function hasTexture(key){
  const fp=path.join(base,'assets','kubejs','textures',key.split(':')[1]+'.png');
  const data=readFileSync(fp);
  assert.equal(data.readUInt32BE(0),0x89504e47);
  assert.equal(data.readUInt32BE(16),32);assert.equal(data.readUInt32BE(20),32);
  const hash=createHash('sha256').update(data).digest('hex');
  assert(!textures.has(hash),'duplicate sprites '+key);textures.add(hash);
}
for(const [id,d] of items){
  assert(d.name&&d.lines.length&&d.lines.every(q=>q.length>4));
  hasTexture(d.texture);
  if(d.food) {
    assert(d.food.h>0&&d.food.h<=8&&d.food.s>0&&d.food.s<=.55&&d.food.effects.length);
    for(const {e,t,i,p} of d.food.effects){
      assert.match(e,/^minecraft:(speed|night_vision|fire_resistance|water_breathing|slow_falling)$/);
      assert(i===0&&p===1&&t>=1800&&t<=3600);
    }
  }
}
const rice=k+'moonrice',flower=k+'dawnflower';
assert(hwe);
for (const id of [rice,flower,'minecraft:wheat']) {
  for (const tool of ['minecraft:air','minecraft:iron_hoe',k+'ephemeris',k+'verdant_core',k+'orbit_weave']) {
    let allowed=true;
    hwe({getEntity:()=>({getItemInHand:hand=>({id:tool})}),getHand:()=>'main_hand',
        getLevel:()=>({getBlock:pos=>({getId:()=>id})}),getPos:()=>[0,60,0],setCanHarvest:b=>{allowed=b}});
    assert.equal(allowed,!(id.startsWith(k)&&tool.startsWith(k)));
  }
}
function field(read,x=0,z=0) {
  const {id='minecraft:air',soil=false,light=13,age=0}=read(x,z)||{};
  const at=(dx,dz)=>field(read,x+dx,z+dz);
  return {
    getId(){return id},
    getDown(){return {getId:()=>soil?'farmersdelight:rich_soil_farmland':'minecraft:farmland'}},
    getNorth(){return at(0,-1)}, getSouth(){return at(0,1)},
    getEast(){return at(1,0)}, getWest(){return at(-1,0)},
    getLight(){return light},getProperties(){return {age:String(age)}},
    offset(a,b,c){assert.equal(b,0);return at(a,c)}
  };
}
for(const [id,d] of crops){
  assert.equal(d.max,7);assert.equal(d.stages.length,8);
  d.stages.forEach((key,i)=>{
    hasTexture(key);assert.deepEqual(d.shapes[i],[0,0,0,16,2+2*i,16]);
  });
  const other=id===rice?flower:rice;
  d.drops.forEach(q=>checkRef(q.out));assert.equal(d.drops.length,2);
  assert.equal(d.drops[0].p,1);assert.equal(d.drops[1].p,.35);
  for(const soil of [false,true])for(const pair of [false,true])for(const light of [0,8,9,15]) {
    for(const [dx,dz] of [[1,0],[0,1],[-1,0],[0,-1],[1,1]]) {
      const yes=pair&&(dx===0||dz===0);
      const block=field((x,z)=>({soil,light,id:pair&&x===dx&&z===dz?other:id}));
      const n=d.roll({block});
      assert.equal(n,light<9?0 : (soil&&yes?13:(soil||yes?9:5)));
      if(n)assert.equal(Math.floor(25/n)+1,soil&&yes?2:(soil||yes?3:6));
    }
  }
  const board=field((x,z)=>({id:(x+z)%2===0?id:other,age:x===0?7:3,soil:z===0,light:x===2?7:11}));
  const msgs=[];
  for(const tool of ['minecraft:coal',k+'ephemeris',k+'verdant_core',k+'orbit_weave']){
    handlers.get(id)({item:{id:tool},block:board,player:{setStatusMessage:m=>msgs.push(m)}});
  }
  assert.equal(msgs.length,3);assert.match(msgs[0],/成熟.*光照 11.*沃土.*已间作/);
  assert.match(msgs[1],/成熟 3\/9.*间作 9/);
  assert.match(msgs[2],/成熟 5\/25.*间作 25.*沃土 5.*缺光 5/);
  handlers.get(id)({item:{id:k+'ephemeris'},block:field(()=>({id,age:2,light:8})),
    player:{setStatusMessage:m=>msgs.push(m)}});
  assert.match(msgs[3],/2\/7.*缺光 8.*常土.*未间作/);
}
assert.equal(textures.size,32);

const types={}, inputs=new Set(), flow=[];
for(const [id,r] of recipes){
  assert.match(id,/^kubejs:astral\/[a-z_]+\/[a-z_]+$/);
  walkIngredient(r);
  types[r.type]=(types[r.type]||0)+1;
  const direct=r.ingredients||[];
  let ins=direct,outs=[],center='';
  if(r.result||r.output) {
    const value=r.result||r.output;
    outs=(Array.isArray(value)?value:[value]).map(s=>typeof s==='string'?s:s.item);
  }
  if(r.input)center=r.input.item;
  if(r.reagent&&Array.isArray(r.reagent))center=r.reagent[0].item;
  switch(r.type) {
    case 'minecraft:crafting_shapeless':
      assert(direct.length<=9&&direct.length>0&&r.result.item);break;
    case 'farmersdelight:cooking':
      assert(direct.length<=6&&direct.length>0&&r.result.item&&r.cookingtime>0);
      assert(['drinks','misc','meals'].includes(r.recipe_book_tab));break;
    case 'farmersdelight:cutting':
      assert(r.result.length<=4&&direct.length===1&&r.tool.tag==='forge:tools/knives');break;
    case 'botania:mana_infusion':
      assert(center&&r.output.item&&r.mana>0);break;
    case 'botania:petal_apothecary':
      assert(direct.length&&r.output.item&&r.reagent.tag==='botania:seed_apothecary_reagent');
      assert(direct.every(o=>o.item!=='farmersdelight:rice'&&!o.item.endsWith('_seed')));break;
    case 'botania:runic_altar':
      assert(direct.length<=16&&direct.length>0&&r.mana>0&&r.output.item);break;
    case 'ars_nouveau:imbuement':
      assert(center&&typeof r.output==='string'&&r.count>0&&r.source>0);
      ins=r.pedestalItems.map(o=>o.item);assert(ins.length===3&&ins.every(o=>o.item));break;
    case 'ars_nouveau:enchanting_apparatus':
      assert(center&&r.output.item&&r.sourceCost>0&&r.sourceCost<=10000&&r.keepNbtOfReagent===false);
      ins=r.pedestalItems;assert(ins.length<=8&&ins.length>0&&ins.every(o=>o.item));break;
    case 'ars_nouveau:crush':
      assert(center&&r.output.length&&r.output.every(o=>o.count>0&&o.maxRange===1&&o.chance===1));break;
    default:throw Error(r.type);
  }
  const ids=ins.map(o=>o.item||'#'+o.tag).sort();
  const key=[r.type,center,...ids].join('|');
  assert(!inputs.has(key),'conflict '+id);inputs.add(key);
  assert(outs.some(s=>s.startsWith(k))||[center,...ids].some(s=>s.startsWith(k)));
  flow.push({id,ins:[center,...ids].filter(Boolean),outs});
}
for(const [key,crop] of crops)flow.push({id:key,ins:[key+'_seed'],outs:crop.drops.map(q=>q.out)});
const known=new Set();
for(let i=0;i<items.size;i++)for(const r of flow){
  if(r.ins.filter(x=>x.startsWith(k)).every(x=>known.has(x)))r.outs.forEach(x=>known.add(x));
}
for(const key of items.keys())assert(known.has(key),'cyclic or unreachable '+key);
assert(recipes.size>=45);
console.log('items '+items.size+'   blocks '+crops.size+'   textures '+textures.size+'   recipes '+recipes.size);
console.log(types);
console.log('Growth, field reports, food caps, unique inputs, recipe schemas and reachability passed.');

const {default:chapters,memories}=await import('../quests/stargarden.mjs');
const graph=new Map([['main1.start',[]]]);
const pathDir=path.join(base,'data','underneathtime','advancements','astral');
const expected=new Set(memories.keys());
assert.equal(readdirSync(pathDir).filter(x=>x.endsWith('.json')).length,expected.size);
for (const [name,id] of memories) {
  const actual=JSON.parse(readFileSync(path.join(pathDir,name+'.json'),'utf8'));
  assert.deepEqual(actual,{criteria:{first:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:[id]}]}}}});
  checkRef(id);
}
let questCount=0,checks=0,side=0;
for(const c of chapters) {
  const mark=readFileSync(path.join(base,'assets','underneathtime','textures','quests',c.key+'.png'));
  assert.equal(mark.readUInt32BE(16),96);
  assert.equal(mark.readUInt32BE(20),40);
  checkRef(c.icon);
  assert.equal(c.quests.length,18);
  const nodes=[...c.quests,...c.links];
  for(const q of c.quests) {
    const key=c.key+'.'+q.key;
    questCount++;
    if(q.optional)side++;
    checkRef(q.icon);
    assert(q.title&&Array.isArray(q.desc)&&q.desc.length>=2);
    assert(q.tasks.length&&q.rewards.length);
    for(const t of q.tasks) {
      if(t==='check'){checks++;continue;}
      if(t.advancement?.startsWith(ns)) {
        const name=t.advancement.slice(ns.length);
        assert(memories.has(name),name);expected.delete(name);assert(t.title);
      }
      if(t.item)checkRef(t.item);
    }
    for(const r of q.rewards){
      if(r.item){checkRef(r.item);assert(!r.item.startsWith(k),'bypasses custom production');}
      else assert(r.xp<=100&&r.xp>0);
    }
    fresh(graph,key,q.deps.map(d=>d.includes('.')?d:c.key+'.'+d));
    for(const dep of q.deps) {
      const r=nodes.find(p=>p.key===dep);
      if(!r)continue;
      const u=r.x-q.x,v=r.y-q.y;
      for(const p of nodes) {
        if(p===r||p===q)continue;
        const t=Math.max(0,Math.min(1,((p.x-q.x)*u+(p.y-q.y)*v)/(u*u+v*v)));
        const d=Math.hypot(p.x-(q.x+t*u),p.y-(q.y+t*v));
        assert(d>=(p.size??1)*.65,key+' line to '+dep+' crosses '+p.key);
      }
    }
    for(const p of nodes) if(p!==q)assert(Math.hypot(p.x-q.x,p.y-q.y)>=1.5,'tight '+key+' vs '+p.key);
  }
}
assert(!expected.size,'unused hidden memories');
const ok=new Set();
function visit(id,trail=[]) {
  if(ok.has(id))return;
  assert(graph.has(id),'missing '+id);
  assert(!trail.includes(id),'cycle '+[...trail,id].join(' → '));
  graph.get(id).forEach(d=>visit(d,[...trail,id]));ok.add(id);
}
for(const id of graph.keys())visit(id);
for(const c of chapters)for(const p of c.links)assert(graph.has(p.key));
assert.equal(checks,2);assert.equal(questCount,54);
console.log('chapters '+chapters.length+'   quests '+questCount+'   optional '+side+
            '   manual '+checks+'   hidden advancements '+memories.size+'   unique item refs '+refs.size);
console.log('Quest geometry, graph, inventory memories and references passed'+(registry.size?' against '+registry.size+' exported items.':'.'));
if(process.argv[3]) {
  const lines=readFileSync(process.argv[3],'utf8').split(/\r?\n/);
  const actual=new Map(lines.filter(l=>l.startsWith('kubejs:astral/')).map(l=>[l.split('\t')[0],l.split('\t').slice(1)]));
  assert.equal(actual.size,recipes.size);
  for(const [id,r] of recipes){
    const row=actual.get(id);
    assert(row,id);
    assert(row[0]===r.type||(r.type==='minecraft:crafting_shapeless'&&row[0]==='crafting'),id+' '+row[0]);
    if(!row[1]||row[1]==='minecraft:air')continue;
    const result=r.result||r.output;
    const item=Array.isArray(result)?result[0]:typeof result==='string'?{item:result,count:r.count}:result;
    assert.equal(row[1],item.item,id);
    assert.equal(+row[2],item.count||1,id);
  }
  console.log('In-game recipe IDs, types and visible outputs passed.');
  const railway=new Map(lines.filter(l=>l.startsWith('underneathtime:line/')).map(l=>{
    const columns=l.split('\t');
    return [columns[2],(columns[4]??'').split(' ')];
  }));
  if(railway.has('kubejs:line_midnight')) {
    const partIds=['ephemeron','conductor','midnight'].map(s=>'kubejs:line_'+s);
    const direct=partIds.flatMap(id=>railway.get(id));
    const count=(ins,id)=>ins.filter(x=>x===id).length;
    const manuals=count(direct,'kubejs:line_almanac');
    const planned=direct.concat(Array.from({length:manuals},()=>railway.get('kubejs:line_almanac')).flat());
    const weaves=count(planned,k+'orbit_weave');
    const recipe=(id,t)=>recipes.get('kubejs:astral/'+id)[t].map(x=>x.item);
    const repeat=(n,items)=>Array.from({length:n},()=>items).flat();
    planned.push(...repeat(weaves,recipe('apparatus/orbit_weave','pedestalItems')));
    const cores=count(planned,k+'verdant_core');
    planned.push(...repeat(cores,recipe('apparatus/verdant_core','pedestalItems')));
    const charts=count(planned,k+'ephemeris');
    const batches=Math.ceil(charts/recipes.get('kubejs:astral/altar/ephemeris').output.count);
    planned.push(...repeat(batches,recipe('altar/ephemeris','ingredients')));
    assert.deepEqual([manuals,weaves,cores,charts,batches,count(planned,k+'tide_rune'),
      count(planned,k+'dawn_thread')],[4,3,5,7,4,12,11],'Update railway materials in guide');
    assert.equal(cores*recipes.get('kubejs:astral/apparatus/verdant_core').sourceCost+
      weaves*recipes.get('kubejs:astral/apparatus/orbit_weave').sourceCost,43500);
    console.log('Railway bill of materials verified for parts 3, 4 and 6.');
  }
}
