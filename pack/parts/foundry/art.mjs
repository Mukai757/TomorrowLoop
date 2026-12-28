import {drawParts} from './workshop.mjs';
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
export const here=fileURLToPath(new URL('./',import.meta.url));
export const ov=here+'overrides/kubejs/';
export const json=(s,v)=>{fs.mkdirSync(path.dirname(s),{recursive:true});fs.writeFileSync(s+'.json',JSON.stringify(v,null,2)+'\n')};
const defs=fs.readFileSync(here+'parts.txt','utf8').trim().split(/\r?\n/).map(row=>row.split(' '));
export const names=Object.fromEntries(defs.map(([id,n])=>['kubejs:line_'+id,n]));
drawParts(here,ov,defs);
const zh={},en={};
for(const [id,name] of defs){
 zh['item.kubejs.line_'+id]=name;en['item.kubejs.line_'+id]=id.slice(0,1).toUpperCase()+id.slice(1).replace(/_/g,' ');
}
json(ov+'assets/kubejs/lang/zh_cn',zh);json(ov+'assets/kubejs/lang/en_us',en);
const body=['// 明日环线 · 物品定义，按左至右的支线顺序展示','StartupEvents.registry("item", event => {'];
for(const [id,n,k,t,tip] of defs)body.push('  event.create("line_'+id+'").displayName("'+n+'").tooltip("§7'+tip+'")'+(+t>3?'.rarity("rare")':+t>1?'.rarity("uncommon")':''));
body.push('})','');
fs.mkdirSync(ov+'startup_scripts/',{recursive:true});fs.writeFileSync(ov+'startup_scripts/utline_items.js',body.join('\n'));
