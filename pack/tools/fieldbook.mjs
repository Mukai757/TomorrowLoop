import fs from 'node:fs';
import {inflateSync,crc32,deflateSync} from 'node:zlib';
import {resolve,join} from 'node:path';
import {fileURLToPath} from 'node:url';
import {compile,external,groups} from '../parts/quests/schema.mjs';
import {chapterMark} from '../parts/quests/art.mjs';

const tools=fileURLToPath(new URL('./',import.meta.url)),pack=resolve(tools,'..');
const input=[],chapters=[],names={},icons={},paths=fs.readdirSync(pack+'/parts').map(p=>pack+'/parts/'+p+'/overrides/kubejs/assets/');
paths.push(pack+'/../mod/src/main/resources/assets/',pack+'/parts/railway/src/main/resources/assets/');
const read=p=>fs.readFileSync(p,'utf8');
const data=p=>'data:image/png;base64,'+fs.readFileSync(p).toString('base64');
for(const k of ['main1','main2','main3','main4','main5','main6','main7','gear','legacy']) input.push((await import('../parts/quests/chapters/'+k+'.mjs')).default);
const {files,summary}=compile([...input,...await external()]);
const keys=Object.fromEntries(Object.entries(summary.ids).map(([k,v])=>[v,k]));
let dump=process.argv[2];
const cn=dump?Object.fromEntries(read(join(dump,'items.txt')).split(/\r?\n/).filter(s=>s.includes('\t')).map(line=>line.split('\t'))):JSON.parse(read(tools+'itemnames.json'));
const plain=s=>s?.replace(/[&§][0-9a-fk-or]/gi,'')||'';
// Project first-party machine and altar models into the same pocket book as
// the item icons. Only static frame zero is needed. The source files stay put.
const tileCache=new Map();
function imageTile(path) {
 if(tileCache.has(path))return tileCache.get(path);
 const png=fs.readFileSync(path),n=png.readUInt32BE(16),h=png.readUInt32BE(20);
 if(n<1||n>1024||h<n||h%n||png[24]!==8||png[25]!==6||png[28])throw Error('Expected RGBA8 square tiles: '+path);
 const blocks=[];
 for(let i=8;i+12<=png.length;){
  const len=png.readUInt32BE(i);
  if(png.toString('ascii',i+4,i+8)==='IDAT')blocks.push(png.subarray(i+8,i+8+len));
  i+=len+12;
 }
 const rows=inflateSync(Buffer.concat(blocks)),w=4*n,pixels=Buffer.alloc(w*n);
 if(rows.length!==h*(w+1))throw Error('Truncated source image: '+path);
 for(let y=0;y<n;y++) {
  const start=y*(w+1),kind=rows[start];
  if(kind>4)throw Error('Bad row filter: '+path);
  for(let x=0;x<w;x++) {
   const i=y*w+x,a=x<4?0:pixels[i-4],b=y?pixels[i-w]:0,c=x<4||!y?0:pixels[i-w-4];
   const u=Math.abs(b-c),v=Math.abs(a-c),t=Math.abs(a+b-c-c);
   const p=kind===0?0:kind===1?a:kind===2?b:kind===3?(a+b)>>1:u<=v&&u<=t?a:v<=t?b:c;
   pixels[i]=rows[start+x+1]+p;
  }
 }
 const tile={n,pixels};tileCache.set(path,tile);return tile;
}
function thumbData(n,rgba) {
 const integer=i=>{const value=Buffer.alloc(4);value.writeUInt32BE(i);return value};
 const chunk=(type,bytes)=>{
  const body=Buffer.concat([Buffer.from(type),bytes]);return Buffer.concat([integer(bytes.length),body,integer(crc32(body))]);
 };
 const raw=Buffer.alloc(n*(n*4+1));
 for(let y=0;y<n;y++)rgba.copy(raw,y*(4*n+1)+1,y*n*4,(y+1)*n*4);
 return 'data:image/png;base64,'+Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
   chunk('IHDR',Buffer.concat([integer(n),integer(n),Buffer.from([8,6,0,0,0])])),
   chunk('IDAT',deflateSync(raw,{level:9})),chunk('IEND',Buffer.alloc(0))]).toString('base64');
}
function itemThumb(path) {
 const bytes=fs.readFileSync(path);
 if(bytes.readUInt32BE(16)===bytes.readUInt32BE(20))return 'data:image/png;base64,'+bytes.toString('base64');
 // Some KubeJS item atlases stack three animation frames in one PNG.
 const {n,pixels}=imageTile(path);
 return thumbData(n,pixels);
}
function blockIcon(base,ns,key) {
 const file=base+ns+'/models/block/'+key+'.json';
 if(!fs.existsSync(file))return;
 const {textures,elements}=JSON.parse(read(file));
 if(!elements?.length)return;
 // Corner indices are x+2y+4z, in texture order (0,0), (1,0), (0,1).
 const corners={north:[3,2,1],west:[2,6,0],east:[7,3,5],south:[6,7,4],up:[2,3,6],down:[4,5,0]};
 const size=64,s=2,dim=size*s,im=Buffer.alloc(dim*dim*4),depth=new Float32Array(dim*dim).fill(-Infinity);
 const ca=Math.cos(.54),sa=Math.sin(.54),ce=Math.cos(.45),se=Math.sin(.45);
 let x0=Infinity,x1=-Infinity,y0=Infinity,y1=-Infinity;
 const models=elements.map(el=>{
  const vertices=Array.from({length:8},(_,i)=>{
   const p=el.from.map((x,j)=>i&(1<<j)?el.to[j]:x);
   const r=el.rotation;
   if(r) {
    const axis='xyz'.indexOf(r.axis),u=(axis+1)%3,v=(axis+2)%3,rad=Math.PI*r.angle/180;
    const a=p[u]-r.origin[u],b=p[v]-r.origin[v],sc=r.rescale?1/Math.cos(rad):1;
    p[u]=r.origin[u]+sc*(a*Math.cos(rad)-b*Math.sin(rad));
    p[v]=r.origin[v]+sc*(b*Math.cos(rad)+a*Math.sin(rad));
   }
   const [x,y,z]=p,h=x*sa+z*ca;
   const a=z*sa-x*ca,b=-y*ce-h*se;
   x0=Math.min(x0,a);x1=Math.max(x1,a);y0=Math.min(y0,b);y1=Math.max(y1,b);
   return [a,b,y*se-h*ce];
  });
  return {el,vertices};
 });
 const scale=(dim-4)/Math.max(x1-x0,y1-y0);
 const sub=(a,b)=>a.map((x,i)=>x-b[i]);
 for(const {el,vertices} of models) {
  const screen=vertices.map(([x,y,z])=>[(x-(x0+x1)/2)*scale+dim/2,(y-(y0+y1)/2)*scale+dim/2,z]);
  for(const [face,props] of Object.entries(el.faces)) {
   const [p,q,r]=corners[face].map(i=>screen[i]),u=sub(q,p),v=sub(r,p);
   const det=u[0]*v[1]-u[1]*v[0];
   if(det<1e-8)continue;
   let name=props.texture;
   if(name[0]==='#')name=textures[name.slice(1)];
   if(!name.startsWith(ns+':')||name.includes('..'))throw Error('Unexpected texture '+name);
   const {n,pixels}=imageTile(base+ns+'/textures/'+name.split(':')[1]+'.png');
   const [a,b,c,d]=props.uv||[0,0,16,16],rot=(props.rotation||0)/90;
   const light=el.shade===false ? 1 : face==='north' ? .97 : face==='up' ? 1.12 : .75;
   const xmin=Math.floor(p[0]+Math.min(0,u[0])+Math.min(0,v[0])),xmax=Math.ceil(p[0]+Math.max(0,u[0])+Math.max(0,v[0]));
   const ymin=Math.floor(p[1]+Math.min(0,u[1])+Math.min(0,v[1])),ymax=Math.ceil(p[1]+Math.max(0,u[1])+Math.max(0,v[1]));
   for(let y=ymin;y<ymax;y++)for(let x=xmin;x<xmax;x++) {
    const px=x+.5-p[0],py=y+.5-p[1],i=y*dim+x;
    let tx=(px*v[1]-py*v[0])/det,ty=(py*u[0]-px*u[1])/det;
    if(tx<0||ty<0||tx>=1||ty>=1)continue;
    const z=p[2]+tx*u[2]+ty*v[2];if(z<depth[i])continue;
    for(let k=0;k<rot;k++)[tx,ty]=[ty,1-tx];
    const col=Math.max(0,Math.min(n-1,Math.floor((a+(c-a)*tx)*n/16)));
    const row=Math.max(0,Math.min(n-1,Math.floor((b+(d-b)*ty)*n/16)));
    const src=(row*n+col)*4;if(pixels[src+3]<16)continue;
    for(let k=0;k<3;k++)im[i*4+k]=Math.min(255,Math.round(pixels[src+k]*light));
    im[i*4+3]=pixels[src+3];depth[i]=z;
   }
  }
 }
 const out=Buffer.alloc(size*size*4);
 for(let y=0;y<size;y++)for(let x=0;x<size;x++) {
  const sum=[0,0,0,0],j=(y*size+x)*4;
  for(let dy=0;dy<s;dy++)for(let dx=0;dx<s;dx++) {
   const i=((s*y+dy)*dim+s*x+dx)*4,alpha=im[i+3];
   for(let k=0;k<3;k++)sum[k]+=im[i+k]*alpha;
   sum[3]+=alpha;
  }
  if(sum[3])for(let k=0;k<3;k++)out[j+k]=Math.round(sum[k]/sum[3]);
  out[j+3]=Math.round(sum[3]/(s*s));
 }
 if(!out.some(Boolean))throw Error('No visible model for '+key);
 return thumbData(size,out);
}
const projected=[];
function get(key) {
 if(!key)return '';
 if(typeof key!=='string')key=key.id||'';
 if(!key)return '';
 const [ns,name]=key.split(':');
 names[key]=cn[key]||key;
 if(!(key in icons)&&['underneathtime','utline','kubejs'].includes(ns)){
   for(let base of paths){
    let found=base+ns+'/textures/item/'+name+'.png';
    if(fs.existsSync(found)){icons[key]=itemThumb(found);break}
    const view=blockIcon(base,ns,name);
    if(view){icons[key]=view;projected.push(key);break}
    found=['block/'+name+'_front','block/'+name+'_face','block/'+name].map(k=>base+ns+'/textures/'+k+'.png').find(f=>fs.existsSync(f));
    if(found){icons[key]=itemThumb(found);break}
   }
 }
 return key;
}
const tnames={advancement:'达成进度',checkmark:'手动确认',location:'实地走访',item:'随身携带',dimension:'抵达维度',kill:'完成击杀'};
const amount=n=>String(n?.text??n??1).replace(/L$/,'');
const vector=n=>n.text.slice(3,-1).split(',').map(Number);
function objective(t){
 const label=plain(t.title);
 let value='';
 if(t.item)value=names[get(t.item)]+' × '+amount(t.count);
 if(t.type==='kill')value=(!label?t.entity:'')+' × '+amount(t.value);
 if(t.type==='location'){
   const size=vector(t.size),pos=vector(t.position);
   value='坐标 '+pos.map((x,i)=>x+(size[i]-1)/2).join(' / ');
 }
 return [tnames[t.type],label+(value&&label&&t.type!=='kill'?'　':'')+value];
}
let n=0;
for(const c of summary.chapters) {
 const root=files['chapters/'+c.key+'.snbt'];
 const block={key:c.key,group:plain(groups[c.group]),title:plain(c.title),sub:plain(root.subtitle?.join(' ')),icon:get(root.icon),q:[]};
 let ticket=paths.map(d=>d+'underneathtime/textures/quests/'+c.key+'.png').find(f=>fs.existsSync(f));
 if(ticket)block.ticket=data(ticket);
 else if(c.key==='machinery')block.ticket='data:image/png;base64,'+chapterMark(c.key).toString('base64');
 for(let q of root.quests){
  let a={k:keys[q.id],n:++n,id:q.id,t:plain(q.title),sub:plain(q.subtitle),icon:get(q.icon),o:!!q.optional,d:q.description.filter(t=>t.trim()),pre:(q.dependencies||[]).map(i=>keys[i]),todo:q.tasks.map(objective),prizes:(q.rewards||[]).map(r=>r.xp?'经验 '+r.xp:names[get(r.item)]+' × '+(r.count??1))};
  a.rewardIcons=(q.rewards||[]).map(r=>r.xp?'':get(r.item));
  if(!a.k||a.pre.includes(undefined))throw new Error('Unresolved '+a.t);
  block.q.push(a);
 }
 chapters.push(block);
}
if(dump)fs.writeFileSync(tools+'itemnames.json',JSON.stringify(names,null,2)+'\n');
const gui=pack+'/../mod/src/main/resources/assets/underneathtime/textures/gui/';
const doc={chapters,names,icons,projected,logo:data(pack+'/docs/utline-mark.png'),
 cover:data(pack+'/docs/observatory.png'),art:data(gui+'miniatures.png'),
 edges:data(gui+'edges.png'),seals:data(gui+'seals.png')};
const html=read(tools+'fieldbook.html').replace('/*@inject*/null',()=>JSON.stringify(doc).replaceAll('<','\\u003c'));
const out=process.argv[3]||pack+'/docs';
fs.mkdirSync(out,{recursive:true});
fs.writeFileSync(resolve(out,'环线随身任务书.html'),html);
console.log('Field book',n,chapters.length,Object.keys(names).length,Object.keys(icons).length,projected.length+' block models',Buffer.byteLength(html));
