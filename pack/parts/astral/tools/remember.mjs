import { memories } from '../quests/stargarden.mjs';
import { mkdirSync, writeFileSync } from 'node:fs';

const base=new URL('../overrides/kubejs/data/underneathtime/advancements/astral/',import.meta.url);
mkdirSync(base,{recursive:true});
for (const [key,item] of memories) {
  const data={criteria:{first:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:[item]}]}}}};
  writeFileSync(new URL(key+'.json',base),JSON.stringify(data,null,2)+'\n','utf8');
}
console.log('Registered '+memories.size+' hidden inventory memories.');
