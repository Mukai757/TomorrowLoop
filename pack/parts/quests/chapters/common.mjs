import { hidden,chronicle,resources } from '../schema.mjs';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import assert from 'node:assert/strict';

export const tr = JSON.parse(readFileSync(join(resources,'assets/underneathtime/lang/zh_cn.json'),'utf8'));
export const full = item=>item.includes(':') ? item : 'underneathtime:'+item;
export const label = id=>tr['item.underneathtime.'+id]??tr['block.underneathtime.'+id]??({
  'minecraft:bread':'面包','minecraft:glass':'玻璃','minecraft:sand':'沙子','minecraft:amethyst_shard':'紫水晶碎片',
  'minecraft:redstone':'红石粉','minecraft:copper_ingot':'铜锭','minecraft:gold_ingot':'金锭','minecraft:lapis_lazuli':'青金石',
  'minecraft:coal':'煤炭','minecraft:quartz':'下界石英','minecraft:iron_ingot':'铁锭','minecraft:diamond':'钻石',
  'minecraft:golden_apple':'金苹果','minecraft:blaze_rod':'烈焰棒','minecraft:ender_pearl':'末影珍珠',
  'minecraft:glowstone_dust':'萤石粉','minecraft:obsidian':'黑曜石','minecraft:enchanted_golden_apple':'附魔金苹果',
  'minecraft:cooked_beef':'牛排'
})[id];
export const qty = (item,count=1)=>({item,count});
export const xp = xp=>({xp});
export const adv = (advancement,title)=>({advancement,title});
export const loc = (dimension,x,y,z,radius,title)=>({dimension,location:[x,y,z],radius,title});
export const hours = n => {
  const units=[[86400,'天'],[3600,'时'],[60,'分'],[1,'秒']];
  let s='';
  for(const [v,t] of units) { if(n>=v) s+=Math.floor(n/v)+t; n%=v; }
  return s;
};

// Hidden vanilla criteria stay complete after an ingredient is used or an inlay is mounted.
// Each item predicate is a distinct criterion, so collecting several pieces need not be simultaneous.
export function milestone(key,title,...predicates) {
  assert(!hidden.has(key)&&/^[a-z][a-z0-9_]*$/.test(key)&&predicates.length,'Bad milestone '+key);
  const criteria={};
  for(let i=0;i<predicates.length;i++) {
    const item=predicates[i], condition=typeof item==='string'?{items:[full(item)]}:item;
    criteria['entry_'+i]={trigger:'minecraft:inventory_changed',conditions:{items:[condition]}};
  }
  hidden.set(key,{criteria});
  return adv('line/'+key,title);
}
export function gear(key,title,gear,...mods) {
  const items=(Array.isArray(gear)?gear:[gear]).map(g=>full('gear_'+g));
  const inlays=mods.map(m=>'{id:"underneathtime:module_'+m+'"}').join(',');
  return milestone('inlay_'+key,title,{items,nbt:'{UTAbyssDial:{Inlays:['+inlays+']}}'});
}

export function chapter(number,headline,icon,summary,paragraphs,branches) {
  const name=[...new Set(chronicle.map(r=>r.chapter))][number-1];
  const rows=chronicle.filter(r=>r.chapter===name);
  assert.deepEqual(Object.keys(paragraphs),rows.map(r=>r.flag),'Story mismatch: '+name);
  const keys=rows.map(({flag},i)=>i===0?'start':i===rows.length-1?'end':flag==='end'?'the_end':flag);
  const top=Math.floor(rows.length/2);
  // Outward leg along the upper rail. The lower rail returns from the right, leaving the centre for a ticket.
  function point(i) {
    const corner=rows.length%2 && i===top;
    return {x:corner?top*2.25-(top-1)*1.125:(Math.min(i,rows.length-i-1)-(top-1)/2)*2.25,
      y:corner?0:i<top?-1.25:1.25};
  }
  const quests=rows.map((r,i)=>{
    const [title,primary,secondary,bonus=[]]=paragraphs[r.flag];
    const edge=!i||i===rows.length-1;
    const item=label(r.item);
    assert(item,'Missing label for '+r.item);
    const receipt='&7时之书自动发放  '+(r.credit?'&b'+hours(r.credit)+' &7· ':'')+item+' ×'+r.count;
    const marker='&6'+number+'-'+String(i+1).padStart(2,'0')+'  &7'+r.title;
    return {
      key:keys[i],title,subtitle:marker,...point(i),
      icon:r.icon,size:edge?1.5:1.1,shape:edge?'diamond':'hexagon',
      desc:[primary,'',secondary,'',receipt],
      tasks:[adv('story/'+r.flag,'时之书 · '+r.title)],
      rewards:[xp(8+number*4+(edge?10:0)),...bonus],
      deps:i?[keys[i-1]]:number===1?[]:['main'+(number-1)+'.end']
    };
  });
  for(const [flag,key,title,icon,tasks,paragraphs,rewards,shape='circle'] of branches) {
    const i=rows.findIndex(r=>r.flag===flag);
    assert(i>=0,flag);
    const near=point(i);
    const spot=near.y?{x:near.x,y:near.y+Math.sign(near.y)*2.2}:{x:near.x+2.15,y:0};
    quests.push({key,title,subtitle:'&a沿途实践  &7可选',icon,shape,...spot,optional:true,deps:[keys[i]],
      tasks,desc:paragraphs.flatMap((s,i)=>i?['',s]:[s]),rewards});
  }
  const links=number>1?[{key:'main'+(number-1)+'.end',x:point(0).x-2.25,y:point(0).y,shape:'rsquare',size:1.05}]:[];
  return {
    key:'main'+number,group:'main',order:number,title:'&6'+['Ⅰ','Ⅱ','Ⅲ','Ⅳ','Ⅴ','Ⅵ','Ⅶ'][number-1]+' &r'+headline,icon,
    summary:[summary,'&6菱形 &7始末站  &b六边形 &7行程  &a外侧 &7自选实践'],
    stamp:{x:0,y:0,width:3.25,height:1.125},links,quests
  };
}
