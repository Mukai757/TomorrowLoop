import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {chapterMark} from '../quests/art.mjs';
const here=fileURLToPath(new URL('./',import.meta.url));
const out=here+'overrides/kubejs/';
const source=fs.readFileSync(here+'workshops.txt','utf8').trim().split(/\r?\n/);
const chapters=[];
const item=s=>s[0]==='@'?'kubejs:line_'+s.slice(1):s[0]==='~'?'underneathtime:'+s.slice(1):s[0]==='!'?'kubejs:mm_'+s.slice(1):s[0]==='%'?'kubejs:astral_'+s.slice(1):s.includes(':')?s:'minecraft:'+s;
function save(p,o){fs.mkdirSync(path.dirname(p),{recursive:true});fs.writeFileSync(p,JSON.stringify(o,null,2)+'\n')}
let chap;
function badge(c){
 const file=out+'assets/underneathtime/textures/quests/'+c.key+'.png';
 fs.mkdirSync(path.dirname(file),{recursive:true});
 fs.writeFileSync(file,chapterMark(c.key));
}
function condition(ch,id,raw,icon,title){
 const key=ch+'_'+id;
 if(raw.startsWith('^'))return {advancement:raw.slice(1)};
 if(raw.startsWith('kill='))return {kill:raw.slice(5)};
 if(raw==='check')return 'check';
 let parts=(raw?raw.split(','):[icon]).map(s=>{
  let [v,n]=s.split('*');return {items:[item(v)],...(n?{count:{min:Number(n)}}:{})}
 });
 let ids=[];
 let criteria={};
 for(let i=0;i<parts.length;i++){
   const name='obtain_'+i;
   criteria[name]={trigger:'minecraft:inventory_changed',conditions:{items:[parts[i]]}};
 }
 save(out+'data/utline/advancements/practice/'+key+'.json',{criteria});
 return {advancement:'utline:practice/'+key,title:'曾获得 · '+title};
}
function reward(raw,i){
 if(!raw)return [{xp:(i%3+1)*10}];
 return raw.split(',').map(a=>{if(a.startsWith('+'))return {xp:+a.slice(1)};const [s,c]=a.split('*');return {item:item(s),count:+c||1}});
}
for(let [l,text] of source.entries()){
 if(!text||text[0]==='#')continue;
 if(text[0]==='['){
  let [key,title,group,at,icon,summary]=text.slice(1).split('|');
  chap={key,title,group,order:+at,icon:item(icon),summary,stamp:{x:0,y:0,width:3.6,height:1.35},quests:[]};
  chapters.push(chap);badge(chap);continue;
 }
 const [key,rawIcon,title,body,dep,task,rewards]=text.split('|');
 if(!title||!body||!rawIcon)throw Error('line '+l+' '+text);
 let i=chap.quests.length;
 if(i>=24)throw Error('size '+chap.key);
 let x=i<6?i:i<12?11-i:i<18?i-12:23-i;
 let y=[-1.45,1.45,-3.85,3.85][Math.floor(i/6)];
 let icon=item(rawIcon),deps=dep?dep==='-'?[]:dep.split(','):i?[chap.quests[i<12?i-1:i-12].key]:[];
 let conditionData=condition(chap.key,key,task??'',icon,title);
 const description=body.split('～').map(t=>t.replaceAll('【','&6').replaceAll('】','&r'));
 if(task==='check')description.push('&7完成这项练习后手动确认。');
 chap.quests.push({key,title,icon,desc:description,x:(x-2.5)*2.25,y,shape:i===11?'hexagon':i===0?'diamond':i<12?'rsquare':i%2?'circle':'octagon',size:i===0||i===11?1.35:1,optional:i>=12,tasks:[conditionData],deps,rewards:reward(rewards,i)});
}
// Keep the 12 primary stops legible. Side work uses the nearest available siding.
function setRow(c,names,y,start=0){
 for(let [col,key] of names.split(' ').entries()){
  if(key==='-') continue;
  const q=c.quests.find(v=>v.key===key);if(!q)throw Error(c.key+'.'+key);
  q.x=(col-2.5)*2.25+start;q.y=y;
 }
}
for(const c of chapters){
 const q=key=>{let o=c.quests.find(x=>x.key===key); if(!o)throw Error(c.key+'.'+key);return o};
 const place=(key,x,y)=>Object.assign(q(key),{x,y});
 for(let node of c.quests){
  if(node.tasks[0]?.advancement && !node.tasks[0].title)node.tasks[0].title=node.title;
 }
 if(c.key==='boiler')setRow(c,'buffer - bottle ice mag augment',3.85);
 if(c.key==='rotary'){
  setRow(c,'signal rails pilot clock - proud',3.85);
  place('stop',-3.375,5.70);place('pilot',-1.125,5.70);place('signal',-5.625,5.70);
  place('clock',1.125,5.70);
 }
 if(c.key==='network')setRow(c,'pair link ring space tunnel dense',3.85);
 if(c.key==='calibration'){
  setRow(c,'glass binder wire ice watch index',-3.85);
  setRow(c,'relay echo year box manual power',3.85);
  q('year').deps=['prism'];q('box').deps=['magnet'];
 }
 if(c.key==='utility'){
  setRow(c,'pot pull send fridge cook mgr',3.85);
  place('cook',-3.375,5.7);place('fridge',-1.125,5.7);place('pot',-5.625,5.7);
  q('mgr').deps=['spanner'];
 }
 if(c.key==='main8'){
  setRow(c,'gifts clock2 fields core one two',-3.85);
  setRow(c,'last pass six five four three',3.85);
  q('pass').deps=['phase6'];
  q('clock').desc.push('&7自动化工厂可跳过中间件检测。首段试行完成会补记车站、黑匣和两层结构。');
 }
 if(c.key==='freight'){
  // Branching ticket bureau. The three city stamps are independent.
  place('start',-6.9,0);place('pay',-4.6,0);place('bags',-6.9,-2.25);
  place('rail',-6.9,-4.5);place('sugar',-6.9,2.25);place('lamp',-4.6,-2.25);
  for(let [i,key] of ['port','terrace','orbit'].entries())place(key,(i-1)*2.25,-2.25);
  for(let [i,key] of ['wild','typed','sun'].entries())place(key,(i-1)*2.25,-4.5);
  place('licence',4.6,0);place('end',6.9,0);place('all',6.9,-2.25);place('timer',4.6,-2.25);
  for(let [i,key] of ['first','rations','spores','quartz'].entries())place(key,-4.6+2.3*i,2.25);
  for(let [i,key] of ['room','steel','metal','receipt'].entries())place(key,-4.6+2.3*i,4.5);
  q('spores').deps=['rations'];q('quartz').deps=['spores'];
  // Keep the two inner lines clear of the seal.
  c.stamp.width=2.75;c.stamp.height=1.04;
  q('bags').optional=true; q('rations').optional=true; q('spores').optional=true;q('quartz').optional=true;
 }
 if(c.key==='twilight'){
  for(let [i,key] of ['start','focus','chart','naga','lich'].entries())place(key,-7.35+i*1.98,-.9);
  for(let [i,key] of ['wood','roots','berries','coat','wand'].entries())place(key,-7.35+i*1.98,-3.32);
  for(let [i,key] of ['maze','altar','yeti'].entries())place(key,2.68,-2.94+2.04*i);
  for(let [i,key] of ['hydra','ghast','queen'].entries())place(key,4.8,-2.94+2.04*i);
  place('end',6.95,-.90);place('castle',6.95,-3.32);
  place('wafer',2.68,-5.1);place('fire',4.8,-5.1);
  place('knights',1.68,.14);place('gem',4.8,3.37);place('giant',6.95,3.37);place('yarn',2.68,3.37);
  place('knights',3.74,-1.94);q('knights').hideLines=true;q('gem').hideLines=true;
  c.stamp.x=-3.3;c.stamp.y=1.65;c.stamp.width=5;c.stamp.height=1.875;
 }
}

for(const c of chapters){
 if(c.quests.length<12)throw Error('short '+c.key);
 console.log(c.key,c.quests.length);
}
save(here+'quests/lines.json',chapters);
