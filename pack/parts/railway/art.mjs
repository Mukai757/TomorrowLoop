// Base definitions remain independent of the rendered models.
import {execFileSync} from 'node:child_process';
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import path from 'node:path';
const out=fileURLToPath(new URL('./src/main/resources/',import.meta.url)),asset=out+'assets/utline/',data=out+'data/utline/';
function json(f,v){fs.mkdirSync(path.dirname(f),{recursive:true});fs.writeFileSync(f+'.json',JSON.stringify(v,null,2)+'\n')}
let zh={},en={};
for(let [key,cn,eng] of [['timetable','明日环线 · 调度手册','The Morning Line'],['punch','联运戳','Consignment Stamp'],['commuter','明日通票','Conductor’s Pass']]){
 json(asset+'models/item/'+key,{parent:'minecraft:item/generated',textures:{layer0:'utline:item/'+key}});
 zh['item.utline.'+key]=cn;en['item.utline.'+key]=eng;
}
zh['block.utline.signal']='第十三号始发站';en['block.utline.signal']='Platform Thirteen';
json(asset+'lang/zh_cn',zh);json(asset+'lang/en_us',en);
json(asset+'models/item/signal',{parent:'utline:block/signal'});json(asset+'blockstates/signal',{variants:{'':{model:'utline:block/signal'}}});
json(data+'loot_tables/blocks/signal',{type:'minecraft:block',pools:[{rolls:1,entries:[{type:'minecraft:item',name:'utline:signal'}],conditions:[{condition:'minecraft:survives_explosion'}]}]});
for(let name of ['first','mine','garden','orbit','licensed','all','phase1','phase2','phase3','phase4','phase5','phase6','last']){
 json(data+'advancements/line/'+name,{criteria:{sealed:{trigger:'minecraft:impossible'}}});
}
for(const file of ['volta.py','constellations.py','afterglow.py']){
  execFileSync(process.env.UT_PYTHON||'python',[file],{cwd:fileURLToPath(new URL('./',import.meta.url)),stdio:'inherit'});
}
