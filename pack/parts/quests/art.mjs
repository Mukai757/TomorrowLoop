// Illuminated railway tickets. The UI keeps each original texture size and alpha.
import {deflateSync,crc32} from 'node:zlib';
import {mkdirSync,writeFileSync} from 'node:fs';
import {join,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
import assert from 'node:assert/strict';
import {Canvas,ink,dark,stone as S,pearl as P,gilt as G,frost as I,violet as V,rose as R,
  lapis as B,lagoon as L,TAU,point,cut,oval,star,oct,duo,lerp} from '../../../mod/parts/gear/moon.mjs';
import {drawLine} from '../foundry/workshop.mjs';
import {gardenEmblem} from '../astral/tools/garden.mjs';
const fire=['3a1e3b','742946','af3e4c','e97054','ffb573','ffe2a5','fffde4'];
const jade=['102344','1c4858','28656a','42ac90','77d9ae','bcfbd9','ffffff'];
const base=dirname(fileURLToPath(import.meta.url));
const letter={
  '0':[14,17,17,17,17,17,14], '1':[4,12,4,4,4,4,14], '2':[14,17,1,2,4,8,31],
  '3':[30,1,1,14,1,1,30], '4':[2,6,10,18,31,2,2], '5':[31,16,16,30,1,1,30],
  '6':[14,16,16,30,17,17,14], '7':[31,1,2,4,8,8,8], '8':[14,17,17,14,17,17,14],
  '9':[14,17,17,15,1,1,14], M:[17,27,21,21,17,17,17], X:[17,17,10,4,10,17,17],
  U:[17,17,17,17,17,17,14], T:[31,4,4,4,4,4,4]
};
export const chapterDesigns={
  main1:['01',I], main2:['02',V], main3:['03',L], main4:['04',R], main5:['05',B],
  main6:['06',V], main7:['07',G], gear:['MX',I],legacy:['UT',G],
  boiler:['01',fire],rotary:['02',I],electric:['03',L],storage:['04',V],network:['05',B],
  calibration:['06',R],twilight:['07',V],utility:['08',jade],freight:['09',G],main8:['08',I],
  astral_garden:['',jade],astral_mana:['',I],astral_observatory:['',V],
  machinery:['07',I]
};
const core=Object.keys(chapterDesigns).slice(0,9);
const foundry=Object.keys(chapterDesigns).slice(9,19);
const beds=Object.keys(chapterDesigns).slice(19,22);
function number(c,cx,y,code,p) {
  [...code].forEach((ch,j)=>{
    const x=cx-11+13*j;
    letter[ch].forEach((row,i)=>{
      for(let k=0;k<5;k++)if(row&(16>>k)){
        const q=j===0?P:p;
        c.box(x+k*2,y+i*2+1,2,2,q[1]);
        c.box(x+k*2,y+i*2,2,2,q[i<2?6:i<5?5:4]);
      }
    });
  });
}
function train(c,front) {
  if(!front){
    c.box(2,19,27,4,S[3]);oct(c,4,12,13,9,2,B[2],P[3]);
    c.box(6,7,5,6,S[2]);c.box(5,6,7,2,P[4]);c.box(6,9,5,1,G[3]);
    c.box(16,8,12,13,S[2]);c.box(15,6,14,3,P[4]);c.box(19,10,7,6,I[3]);
    c.box(19,10,7,2,I[5]);c.box(22,10,1,6,B[1]);
    c.box(5,16,23,2,G[3]);c.box(2,14,4,4,P[5]);
    c.box(3,20,25,1,P[5]);star(c,5,16,2,G);
    for(const x of [7,15,24]){c.circle(x,24,3,P[3]);c.circle(x,24,1.5,S[1]);c.p(x,24,G[4]);}
    c.line(7,24,24,24,G[3]);c.line(2,28,29,28,P[3]);
    c.p(9,4,I[4]);c.p(11,3,P[5]);c.p(14,2,P[6]);return;
  }
  const a=duo(c);
  oct(c,5,4,22,21,5,S[1],P[3]);oct(c,7,5,18,17,4,B[1],G[3]);
  a.poly([[8,11],[11,8],[14,8],[14,15],[8,14]],I[3]);
  a.line([[9,11],[11,9],[14,9]],I[5]);a.line([[5,15],[9,17],[15,18]],P[5]);
  a.line([[6,18],[12,20],[15,20]],G[3]);a.pixels(7,21,4,2,G[4]);
  a.line([[11,24],[4,29]],P[5],1);a.line([[13,24],[8,29]],I[3]);
  c.box(10,25,12,1,G[3]);star(c,16,6,3,I);cut(c,16,18,3,4,I,G[4]);
}
function mainArt(id,p){
  const c=new Canvas();
  switch(id){
  case 'main1':{
    for(const x of [7,24]){c.box(x,6,2,21,P[3]);c.box(x,8,2,2,G[3]);c.box(x,22,2,2,G[3]);}
    for(const y of [4,25]){oct(c,5,y,23,4,1,S[2],P[5]);c.box(9,y+1,14,2,G[3]);}
    c.poly([[10,8],[22,8],[21,12],[17,16],[22,21],[22,24],[10,24],[10,21],[15,16],[11,12]],I[2],I[5]);
    c.poly([[12,10],[20,10],[16,14]],G[4]);c.line(16,13,16,22,G[4]);
    c.poly([[11,23],[16,19],[21,23]],G[5]);star(c,22,10,3,I);break;
  }
  case 'main2':{
    c.circle(10,11,8,G[4]);c.circle(13,9,7,dark);
    c.line(16,17,16,28,P[4]);c.line(16,17,9,27,G[4]);c.line(16,17,23,27,G[4]);
    c.poly([[4,17],[22,5],[26,12],[7,20]],P[2],P[5]);
    c.line(8,16,22,7,P[6]);c.line(13,11,16,15,G[3]);
    c.line(21,5,26,12,V[4],1);c.line(22,4,27,11,I[5]);c.p(15,18,I[5]);
    star(c,16,6,2,I);star(c,25,18,2,V);break;
  }
  case 'main3':{
    for(let n=0;n<8;n++)c.line(...point(14,14,8,n*TAU/8),...point(14,14,11,n*TAU/8),G[3],1);
    c.circle(14,14,9,G[5]);c.circle(14,14,7,G[2]);c.circle(14,14,5,S[1]);
    cut(c,14,14,4,5,L,S[0]);c.p(11,10,P[6]);
    c.poly([[5,25],[13,24],[18,19],[20,16],[25,14],[29,18],[25,19],[22,18],[24,23],[29,24],[26,27],[14,27]],L[3]);
    c.path([[5,25],[13,23],[18,17],[23,14],[28,16],[28,18]],I[5]);
    c.line(13,26,23,24,I[4]);star(c,23,10,2,G);break;
  }
  case 'main4':{
    c.poly([[4,13],[23,5],[28,18],[9,26]],P[3],G[3]);
    c.poly([[6,14],[22,7],[26,17],[10,24]],R[1],P[6]);
    c.line(11,11,16,21,G[3]);c.line(14,13,20,10,R[4]);
    c.line(15,15,21,12,P[4]);c.line(17,17,20,15,P[3]);
    c.circle(22,20,6,G[4]);c.circle(22,20,5,S[1]);
    c.box(21,16,2,8,P[5]);c.box(21,19,2,4,I[4]);star(c,8,10,2,I);break;
  }
  case 'main5':train(c,false);break;
  case 'main6':{
    c.circle(16,16,10,V[1]);c.circle(15,15,9,V[3]);c.circle(13,13,7,B[3]);
    c.poly([[7,18],[11,9],[18,7],[12,13]],I[3]);
    c.path([[9,13],[14,9],[18,8]],P[5]);c.path([[16,22],[21,20],[24,16]],V[4]);
    oval(c,16,16,15,5,-.53,G[4]);oval(c,16,16,15,4,-.53,P[6],0,3.6);
    star(c,23,7,3,I);star(c,8,24,2,V);break;
  }
  case 'main7':{
    c.circle(16,16,12,G[3]);c.circle(16,16,10,S[1]);
    for(let k=0;k<13;k++)c.p(...point(16,16,9,k*TAU/13),k===0?I[4]:G[4]);
    c.line(16,16,16,6,P[5],1);c.line(16,16,21,8,G[4]);c.line(16,16,20,10,G[5]);
    star(c,16,16,3,I);star(c,22,6,3,G);star(c,8,20,1,I);break;
  }
  case 'gear':{
    for(let i=0;i<8;i++){
      const a=i*TAU/8;
      c.line(...point(16,16,11,a),...point(16,16,11,a+TAU/8),S[3],1);
      c.line(...point(16,16,11,a),...point(16,16,11,a+TAU/8),I[4]);
      cut(c,...point(16,16,11,a),3,3,i%2?V:I,i%2?P[3]:G[4]);
    }
    star(c,16,16,6,I);break;
  }
  case 'legacy':return drawLine('snapshot');
  case 'main8':train(c,true);break;
  default:throw Error(id);
  }
  return c;
}

function crest(id,p) {
  if(core.includes(id)||id==='main8')return mainArt(id,p);
  const c=new Canvas();
  switch(id) {
  case 'boiler':
    oct(c,4,10,24,18,3,S[1],P[3]);oct(c,7,12,18,13,4,fire[1],G[3]);
    c.poly([[8,21],[10,12],[14,15],[15,6],[18,2],[19,8],[23,14],[23,20],[18,24],[13,24]],fire[3],fire[2]);
    c.poly([[10,21],[12,14],[15,17],[17,9],[20,17],[20,22],[16,24]],fire[5]);
    c.poly([[13,22],[16,16],[18,21],[16,24]],P[6]);
    c.box(3,25,25,3,S[3]);c.box(5,25,22,1,P[5]);star(c,23,7,2,G);break;
  case 'rotary':return drawLine('escapement');
  case 'electric':return drawLine('charged');
  case 'storage':return drawLine('matrix');
  case 'network':return drawLine('singularity');
  case 'calibration':return drawLine('prism');
  case 'twilight':{
    c.circle(13,13,10,V[3]);c.circle(12,12,8,R[3]);c.circle(11,11,6,fire[5]);
    c.poly([[2,20],[10,15],[12,19],[17,13],[21,17],[29,18],[24,25],[9,25]],V[2]);
    c.box(17,18,4,10,S[1]);
    for(let j=0;j<3;j++) {
      const y=3+j*5,w=5+2*j;
      c.poly([[19,y],[19-w,y+9],[19+w,y+9]],S[1]);
      c.path([[19-w,y+9],[19,y],[19+w,y+9]],V[5]);
    }
    c.line(6,26,26,26,V[4]);star(c,22,6,2,G);break;
  }
  case 'utility':{
    oct(c,10,3,12,9,3,ink,G[3]);oct(c,4,9,24,19,3,jade[2],P[3]);
    oct(c,7,7,18,20,3,jade[1],P[4]);oct(c,9,17,14,9,2,S[1],jade[4]);
    c.box(10,18,12,2,G[3]);c.box(11,22,10,2,jade[3]);c.box(6,15,2,9,G[4]);
    c.box(24,15,2,9,G[4]);c.line(8,10,16,14,P[4]);c.line(24,10,16,14,P[4]);cut(c,16,12,4,5,I,G[3]);break;
  }
  case 'freight':{
    for(const [x,y,q] of [[16,6,I],[7,22,V],[25,22,G]]){
      c.line(x,y,16,16,P[4],1);
      oct(c,x-5,y-4,11,9,2,q[2],q[4]);c.line(x-4,y-2,x+4,y-2,q[5]);
      c.box(x-1,y-1,3,4,S[1]);c.line(x-1,y,x+1,y,q[4]);
    }
    cut(c,16,16,6,6,G,S[0]);star(c,16,16,2,I);break;
  }
  case 'machinery':{
    for(let i=0;i<7;i++){
      const [x,y]=point(16,16,12,i*TAU/7);
      c.line(x,y,16,16,S[3]);cut(c,x,y,3,3,[I,R,G,V,B,jade,L][i],P[4]);
    }
    c.circle(16,16,7,P[3]);c.circle(16,16,6,S[2]);
    c.line(13,20,20,12,P[5],1);c.line(19,11,22,14,G[4]);c.line(16,16,17,22,P[3]);break;
  }
  default:throw Error(id);
  }
  return c;
}
function stampTo(c,src,cx,cy,side) {
  for(let j=0;j<side;j++)for(let i=0;i<side;i++){
    const p=src.get(Math.floor((i+.5)*src.w/side),Math.floor((j+.5)*src.h/side));
    if(p)c.p(cx-side/2+i,cy-side/2+j,p);
  }
}
function starChart(c,seed,p) {
  // Keep the negative space outside the carved silhouette transparent.
  const pixel=(x,y,col)=>{
    if(x>=0&&x<c.w&&y>=0&&y<c.h&&c.get(x,y)===dark)c.p(x,y,col);
  };
  for(let i=0;i<96;i++){
    const x=6+(i*527+seed*7+i*i*19)%(c.w-12);
    const y=5+(i*i*7+seed*13+i*41)%(c.h-10);
    pixel(x,y,i%11===0?p[4]:i%7===0?p[2]:S[2]);
  }
}
function armillary(c,cx,cy,r,p) {
  c.circle(cx,cy,r,ink);
  c.circle(cx,cy,r-1,P[3]);c.circle(cx,cy,r-2,S[2]);c.circle(cx,cy,r-4,dark);
  oval(c,cx,cy,r-3,r-3,0,G[3]);
  oval(c,cx,cy,r-1,r-1,0,P[6],2.83,5.11);
  for(let i=0;i<16;i++)c.p(...point(cx,cy,r-3,i*TAU/16),i%2?p[4]:P[5]);
  for(const n of [1,3,5,7])cut(c,...point(cx,cy,r-1,n*TAU/8),2,2,p,S[1]);
}
function wing(c,x,y,s,length,p) {
  const line=(pts,col)=>c.path(pts.map(([u,v])=>[x+s*u,y+v]),col);
  const a=Math.floor(length*.38),b=Math.floor(length*.65);
  line([[0,0],[length,0]],S[1]);line([[1,-1],[length,-1]],G[3]);
  line([[1,-5],[a,-4],[b,-5],[length,-9]],P[2]);
  line([[a,-4],[b,-4],[length-2,-7]],P[5]);
  line([[1,6],[a,4],[b,5],[length-2,2]],P[3]);
  line([[b,5],[length,3]],G[3]);
  line([[b,2],[b+1,-3]],p[4]);
  cut(c,x+s*(b-2),y,4,6,p,G[2]);star(c,x+s*(b-2),y,1,p);
  star(c,x+s*3,y,2,G);
}
function ticket(id) {
  const [code,p]=chapterDesigns[id],small=core.includes(id);
  const w=small?104:128,h=small?36:48,cy=h/2;
  const c=new Canvas(w,h);
  const fold=small?71:88,cx=small?36:44;
  const colour=small?P:G;
  for(let y=0;y<h;y++){
    const edge=Math.min(y,h-1-y);
    if(edge<2)continue;
    const cutout=Math.max(1,8-edge,5-Math.abs(cy-y));
    const within=small?1:2;
    c.box(cutout,y,w-2*cutout,1,edge<4?colour[3]:colour[2]);
    if(edge>2)c.box(cutout+within,y,w-2*cutout-2*within,1,dark);
    if(edge===4)c.box(cutout+4,y,w-2*cutout-8,1,S[3]);
  }
  starChart(c,Object.keys(chapterDesigns).indexOf(id)+11,p);
  for(let x=9;x<fold-5;x+=6)for(const y of [5,h-6])c.p(x,y,S[4]);
  for(let y=7;y<h-7;y+=4)c.box(fold,y,1,2,G[3]);
  const mid=Math.floor((fold+w)/2)-(small?1:0);
  c.box(mid-12,cy-8,24,17,dark);
  for(const y of [8,h-9]){
    c.line(mid-10,y,mid+10,y,S[3]);c.line(mid-4,y,mid+4,y,G[3]);star(c,mid,y,1,G);
  }
  number(c,mid,cy-7,code,p);
  const r=small?17:22;
  for(const s of [-1,1]) {
    const length=cx-r+3;
    wing(c,cx+s*(r-3),cy,s,length-7,p);
    if(!small) {
      const left=cx+s*(r+3);
      c.line(left,cy-11,left+8*s,cy-14,S[3]);star(c,left+8*s,cy-14,2,p);
      c.line(left,cy+10,left+10*s,cy+14,S[3]);star(c,left+10*s,cy+14,2,G);
      c.p(left+s*4,cy+8,P[5]);c.p(left+9*s,cy-9,p[4]);
    }
  }
  armillary(c,cx,cy,r,p);
  stampTo(c,crest(id,p),cx,cy,small?26:34);
  for(const y of [cy-r+2,cy+r-2])star(c,cx,y,2,p);
  for(const x of [cx-r+2,cx+r-2])star(c,x,cy,2,G);
  for(const x of [6,w-7])for(const y of [5,h-6])star(c,x,y,2,p);
  return c;
}
function garden(id) {
  const c=new Canvas(96,40),p=chapterDesigns[id][1],cx=48,cy=20;
  const keys={
    astral_garden:['moonrice_head','dew_blossom','pearl_rice'],
    astral_mana:['dewdrop','ephemeris','tide_rune'],
    astral_observatory:['dawn_thread','orbit_weave','verdant_core']
  }[id];
  const a=duo(c,47.5);
  a.poly([[0,20],[10,12],[18,10],[30,14],[42,13],[42,27],[28,26],[18,30],[10,28]],dark,P[3]);
  a.line([[1,20],[13,19],[22,18],[32,12],[46,7]],p[3]);
  a.line([[4,16],[14,9],[20,8],[30,13],[39,10]],G[3]);
  a.line([[6,24],[16,31],[22,31],[34,24],[39,26]],G[3]);
  a.line([[8,28],[13,33],[20,33],[36,22]],p[3]);
  a.line([[7,11],[12,7],[19,6],[25,8],[31,6],[34,4]],P[3]);
  for(const x of [16,80]){
    c.circle(x,cy,10,S[1]);oval(c,x,cy,10,10,0,G[3]);
    oval(c,x,cy,9,9,0,p[3]);
    stampTo(c,gardenEmblem(keys[x<48?0:2]),x,cy,16);
  }
  armillary(c,cx,cy,19,p);stampTo(c,gardenEmblem(keys[1]),cx,cy,30);
  for(const x of [3,92])cut(c,x,cy,3,5,p,G[3]);
  for(const [x,y]of[[26,12],[29,25],[12,7],[32,5],[23,32]]) {
    star(c,x,y,2,y%2?p:G);star(c,95-x,y,2,y%2?p:G);
  }
  star(c,cx,3,2,I);star(c,cx,37,2,G);
  return c;
}

function uint(n) {
  const b=Buffer.alloc(4);b.writeUInt32BE(n);return b;
}
function chunk(tag,body) {
  const data=Buffer.concat([Buffer.from(tag),body]);
  return Buffer.concat([uint(body.length),data,uint(crc32(data))]);
}
function png(c) {
  const block=Buffer.alloc(c.h*(4*c.w+1));
  for(let i=0;i<c.pixels.length;i++) {
    if(!c.pixels[i])continue;
    const offset=1+4*i+Math.floor(i/c.w);
    block.writeUIntBE(parseInt(c.pixels[i],16),offset,3);block[offset+3]=255;
  }
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),
    chunk('IHDR',Buffer.concat([uint(c.w),uint(c.h),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',deflateSync(block,{level:9})),chunk('IEND',Buffer.alloc(0))]);
}
function vignette(key) {
  assert.ok(Object.hasOwn(chapterDesigns,key),key);
  const c=beds.includes(key)?garden(key):ticket(key);
  const [w,h]=core.includes(key)?[104,36]:beds.includes(key)?[96,40]:[128,48];
  assert.deepEqual([c.w,c.h],[w,h],key);
  assert.ok(c.pixels.some(v=>!v)&&c.pixels.filter(Boolean).length>800);
  assert.ok(c.pixels.every(v=>v===null||/^[a-f0-9]{6}$/i.test(v)));
  return c;
}
export function chapterMark(key) { return png(vignette(key)); }

function plate(keys,n,zoom,pad=5) {
  const scenes=keys.map(vignette);
  const w=Math.max(...scenes.map(c=>c.w))+2*pad,h=Math.max(...scenes.map(c=>c.h))+2*pad;
  const c=new Canvas(n*w,Math.ceil(keys.length/n)*h);
  for(let j=0;j<c.h;j++)c.box(0,j,c.w,1,lerp('172753','091026',j/c.h));
  scenes.forEach((a,i)=>c.stamp(a,i%n*w+(w-a.w)/2,Math.floor(i/n)*h+(h-a.h)/2));
  const out=new Canvas(c.w*zoom,c.h*zoom);out.stamp(c,0,0,zoom);
  return png(out);
}
export function tickets() {
  return {result:Object.fromEntries(core.map(id=>[id,chapterMark(id)])),preview:plate(core,3,3)};
}
export const gardenSheet=()=>plate(beds,1,5);
const write=(file,b)=>{mkdirSync(dirname(file),{recursive:true});writeFileSync(file,b);};

// A dedicated command updates only the existing 22 FTB chapter images. The
// observatory design for 'machinery' is reserved for the standalone field book.
if(process.argv[1]&&fileURLToPath(import.meta.url)===process.argv[1]) {
  const distinct=new Set();
  for(const [part,keys] of [['quests',core],['astral',beds],['foundry',foundry]]) {
    for(const k of keys) {
      const dir=join(base,'..',part,'overrides/kubejs/assets/underneathtime/textures/quests');
      const bytes=chapterMark(k);distinct.add(bytes.toString('base64'));
      write(join(dir,k+'.png'),bytes);
    }
  }
  assert.equal(distinct.size,22);
  write(join(base,'review/tickets.png'),tickets().preview);
  if(process.env.UT_PROOF)write(join(process.env.UT_PROOF,'chapters.png'),plate(Object.keys(chapterDesigns),3,3));
  console.log('22 chapter stamps, 3 native dimensions, all distinct.');
}
