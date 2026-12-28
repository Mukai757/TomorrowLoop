// Hand-authored 32-pixel icons and crop stages for the lunar conservatory.
// Item names and growth heights match ut_astral.js. The quest chapter sheets
// are separate assets and are never written by this renderer.
import {Canvas,ink,dark,stone as S,pearl as P,gilt as G,frost as I,violet as V,
        rose as R,lapis as B,lagoon as L,TAU,point,cut,oval,star,oct,duo,copy,lerp} from '../../../../mod/parts/gear/moon.mjs';
import {join} from 'node:path';
import assert from 'node:assert/strict';

const C=['481d3e','702844','ad4c44','e27153','fca464','ffdfa0','fff7d9'];
const leafGreen=['0d223d','174059','246658','38836e','6fbf85','b9e396','edffd2'];
const jade=['082944','115064','287979','38ada2','5fe2c7','beffef','f8ffff'];
const berry=['391f44','671e55','9c2f67','d9568c','f68da1','ffc7c1','fff7e7'];
const crust=['421f36','73313a','ac5f42','d88b58','f2b772','ffdc99','fff0bf'];
const rice=['16183a','303d69','606fa2','879dda','b9d0fe','dfefff','ffffff'];
function leaf(c,x,y,dx,dy,p=leafGreen,r=2) {
  const l=Math.max(1,Math.hypot(dx,dy)),u=dy/l*r,v=-dx/l*r;
  const at=(f,k=0)=>[Math.round(x+dx*f+u*k),Math.round(y+dy*f+v*k)];
  c.poly([at(0),at(.48,1),at(.82,.65),at(1),at(.59,-.9),at(.29,-.75)],p[2],p[1]);
  c.poly([at(.1),at(.51,.95),at(1),at(.53,-.2)],p[4]);
  c.path([at(.1),at(.65,.34),at(1)],p[5]);
}
function glowberry(c,x,y,r,p=berry) {
  c.circle(x,y,r,p[1]);c.circle(x,y-.5,r-.5,p[3]);
  c.circle(x-1,y-1,Math.max(.8,r*.46),p[4]);
  c.p(x-1,y-1,p[6]);c.p(x+1,y+1,p[2]);
}
function petal(c,x,y,a,r,width,p,high) {
  const at=(f,t=0)=>[Math.round(x+Math.sin(a)*r*f+Math.cos(a)*width*t),
    Math.round(y-Math.cos(a)*r*f+Math.sin(a)*width*t)];
  c.poly([at(0),at(.3,1),at(.7,1),at(1),at(.7,-1),at(.34,-.9)],p[2],p[1]);
  c.poly([at(.1),at(.33,.75),at(.72,.85),at(.94),at(.66,-.8),at(.49,-.8)],p[high?4:3]);
  c.path([at(.35,.59),at(.77,.64),at(1)],p[5]);
  c.path([at(.15),at(.6),at(.96)],p[high?5:4]);c.p(...at(.95),p[6]);
}
function grain(c,x,y,p=rice,dir=1) {
  const at=(a,b)=>[x+dir*a,y+b];
  c.poly([at(-2,0),at(0,-3),at(2,-3),at(2,1),at(0,3),at(-2,3)],p[2],p[1]);
  c.poly([at(-2,1),at(0,-2),at(2,-2),at(1,1),at(-1,2)],p[4]);
  c.line(...at(-1,1),...at(1,-2),p[5]);c.p(...at(0,-1),p[6]);
}
function grainBunch(c,key) {
  switch(key) {
  case 'moonrice_seed':
    leaf(c,14,15,9,-12,jade,3);leaf(c,13,15,-9,-8,leafGreen,3);
    c.path([[21,6],[18,9],[15,14],[13,20]],leafGreen[4]);
    for(const [x,y,d]of[[8,20,1],[14,17,-1],[20,19,1],[13,24,1],[24,24,-1]])grain(c,x,y,rice,d);
    c.p(18,26,P[4]);star(c,24,13,2,I);break;
  case 'moonrice_head':{
    leaf(c,7,25,1,-18,jade,2);leaf(c,7,26,14,-6,jade,3);
    leaf(c,8,24,7,-15,leafGreen,2);
    c.path([[5,28],[10,17],[15,8],[19,5],[22,5],[25,8]],leafGreen[1],1);
    c.path([[5,28],[10,17],[15,8],[19,5],[22,5],[25,8]],leafGreen[5]);
    for(const [x,y,d] of [[14,9,-1],[18,6,1],[22,7,1],[24,12,-1],[27,10,-1],[17,13,1],[21,15,1],[26,17,-1],[19,19,1],[24,21,-1]])grain(c,x,y,rice,d);
    c.path([[10,18],[13,14],[17,8],[23,6],[28,10]],G[4]);
    c.path([[12,15],[16,14],[19,17]],jade[4]);
    c.path([[13,13],[18,10],[21,13],[23,18]],P[4]);
    c.line(5,22,10,24,G[3],1);c.line(5,21,11,24,G[5]);
    c.path([[8,23],[14,25],[15,28]],G[4]);star(c,20,10,2,I);break;
  }
  case 'pearl_rice':{
    const points=[[12,11,1],[18,10,-1],[7,14,1],[14,16,1],[21,13,1],[26,16,-1],
      [5,20,-1],[10,19,1],[17,19,-1],[22,19,1],[10,24,-1],[15,23,-1],[21,24,1],[27,23,1]];
    for(const [x,y,d] of points)grain(c,x,y,rice,d);
    star(c,9,9,2,G);star(c,20,16,2,I);c.p(19,6,P[6]);c.p(6,25,G[4]);break;
  }
  case 'dawnflower_seed':{
    leaf(c,17,14,8,-7,jade,3);leaf(c,16,15,-6,-12,leafGreen,2);
    for(const [x,y,p] of [[9,19,V],[16,15,R],[22,20,R],[14,23,berry]]){
      c.poly([[x,y-5],[x+3,y-2],[x+2,y+2],[x,y+4],[x-3,y+2],[x-3,y-2]],p[2],S[0]);
      c.poly([[x,y-4],[x+2,y-2],[x-1,y+2],[x-2,y]],p[4]);
      c.p(x-1,y-1,p[6]);c.p(x,y+1,G[3]);c.line(x-2,y+2,x,y+3,G[4]);
    }
    star(c,6,12,2,G);c.p(24,14,I[4]);c.p(8,26,R[4]);break;
  }
  case 'dew_blossom':{
    leaf(c,14,17,-10,8,jade,3);leaf(c,17,17,11,9,leafGreen,3);
    for(let j=0;j<8;j++)petal(c,16,15,j*TAU/8,j%2?16:13,3,j%2?V:R,j%2===0);
    for(let j=0;j<5;j++)petal(c,16,15,(j+.15)*TAU/5,8,2,R,true);
    c.circle(16,15,5,G[3]);c.circle(16,15,4,G[5]);cut(c,16,15,4,5,I,I[1]);
    star(c,23,10,2,G);star(c,4,21,1,I);break;
  }
  case 'pollen':{
    c.poly([[3,24],[11,13],[17,8],[26,19],[29,24],[20,27],[8,26]],V[1]);
    for(let row=0;row<8;row++){
      const x0=15-Math.round(1.65*row),x1=16+Math.round(1.62*row);
      for(let x=x0;x<=x1;x+=3){
        const y=10+row*2+((row+x)%2);
        const p=(row+x)%4<2?V:R;
        c.circle(x,y,2,p[(row+x)%3?3:2]);c.line(x-1,y-1,x+1,y-1,p[4]);c.p(x,y-1,p[5]);
      }
    }
    for(const [x,y]of[[4,16],[8,11],[17,5],[23,10],[26,14],[21,23]])c.box(x,y,2,2,R[4]);
    star(c,12,15,3,G);star(c,22,17,2,I);star(c,18,21,2,V);c.p(6,21,G[5]);break;
  }
  case 'dewdrop':{
    c.poly([[16,2],[19,8],[25,16],[25,21],[22,25],[17,28],[11,27],[6,22],[6,16],[11,10]],L[1],I[3]);
    c.poly([[16,4],[16,17],[9,23],[7,16]],I[3]);
    c.poly([[16,4],[24,17],[16,16]],L[4]);c.poly([[9,23],[16,17],[22,23],[17,27]],L[3]);
    c.poly([[16,17],[24,17],[22,23]],I[2]);c.line(16,7,17,17,I[5]);
    c.path([[8,19],[9,15],[14,8]],P[6]);
    c.path([[11,25],[16,27],[21,25]],I[5]);c.p(20,21,G[5]);
    oval(c,16,18,14,5,-.31,G[3],.15,3.34);
    star(c,12,15,3,I);star(c,27,13,2,G);star(c,6,9,1,I);break;
  }
  case 'dawn_thread':{
    // The silk unwinds into a single long, translucent band.
    c.poly([[3,25],[9,21],[10,16],[5,13],[6,8],[14,4],[22,5],[26,11],[27,18],[23,20],[18,23],[14,28],[6,28],[8,25]],V[2]);
    c.poly([[3,25],[10,20],[11,14],[16,13],[20,19],[15,27],[7,28],[10,24]],R[3]);
    c.path([[3,25],[10,20],[11,14],[15,14]],R[5]);
    c.path([[7,28],[13,26],[17,21],[17,15]],G[4]);
    c.poly([[6,13],[7,8],[12,6],[22,4],[29,11],[25,17],[18,21],[13,19]],R[3]);
    c.path([[7,8],[12,6],[21,4],[25,6]],P[6]);
    c.path([[7,11],[16,7],[22,8],[25,11]],G[4]);
    c.path([[7,13],[12,14],[16,18],[21,19]],V[4]);
    c.circle(23,12,6,V[2]);c.circle(23,12,5,R[5]);c.circle(23,12,4,V[3]);
    c.circle(23,12,2,S[1]);c.p(22,11,P[6]);c.p(24,13,V[5]);
    c.path([[24,17],[27,21],[25,24],[21,25],[20,27]],G[4]);
    star(c,12,11,3,G);star(c,21,25,2,I);break;
  }
  default:return false;
  }
  return true;
}

function lunches(c,key) {
  switch(key){
  case 'field_roll':{
    c.poly([[3,12],[12,5],[22,9],[28,15],[26,23],[21,27],[16,26],[5,20]],jade[1]);
    c.poly([[4,12],[12,6],[19,8],[25,12],[16,23],[6,18]],leafGreen[3]);
    c.poly([[8,9],[12,6],[22,9],[25,13],[19,13]],leafGreen[4]);
    c.path([[7,15],[12,18],[13,23]],leafGreen[1]);
    c.path([[10,7],[14,10],[16,14],[15,19],[12,23]],G[3],1);c.path([[10,6],[15,10],[17,14],[15,19],[13,23]],G[5]);
    c.circle(21,19,9,jade[0]);c.circle(21,19,8,leafGreen[3]);c.circle(21,19,7,leafGreen[1]);
    c.circle(21,19,6,P[3]);c.circle(21,18,5,P[6]);
    c.box(17,17,3,4,leafGreen[3]);c.box(20,15,4,4,C[3]);c.box(20,19,2,2,G[3]);
    c.box(22,20,3,2,V[2]);c.p(21,21,C[3]);c.p(24,17,G[4]);c.p(18,16,jade[3]);
    c.path([[3,13],[7,12],[12,15]],P[4]);c.path([[2,18],[7,20],[11,20]],P[3]);
    star(c,22,7,2,G);star(c,8,23,1,I);break;
  }
  case 'surveyor_pie':{
    for(let j=4;j>=0;j--){
      c.poly([[4,13+j],[17,4+j],[28,13+j],[23,19+j],[4,24+j]],j===4?crust[1]:j===0?berry[2]:j===2?berry[1]:crust[3]);
    }
    c.poly([[4,14],[16,6],[25,13],[21,18],[5,22]],berry[3]);
    c.path([[5,12],[13,6],[18,5],[24,8],[28,13],[24,17]],crust[3],2);
    c.path([[5,12],[13,6],[18,5],[24,8],[28,13],[24,17]],crust[5]);
    for(const [x,y]of[[9,13],[14,10],[21,12],[16,16],[10,17],[14,19]])glowberry(c,x,y,3,berry);
    c.line(4,22,20,19,crust[4]);c.line(5,25,22,21,crust[5]);c.line(4,22,4,14,crust[4]);
    c.poly([[16,7],[18,11],[23,11],[19,14],[21,19],[16,16],[12,18],[13,14],[9,11],[14,11]],crust[5],crust[2]);
    c.line(15,11,17,12,P[6]);c.p(16,15,G[4]);star(c,24,9,2,G);break;
  }
  case 'diver_ration':{
    // Folded reed leaves, three rice kernels and a pearl knot.
    c.poly([[2,22],[10,8],[16,3],[19,4],[29,21],[26,25],[15,29],[4,25]],jade[1]);
    c.poly([[4,20],[12,6],[18,4],[26,19],[17,25]],P[3]);
    c.poly([[5,17],[13,5],[16,4],[20,9],[15,17]],P[5]);
    grain(c,15,8,P);grain(c,18,10,P,-1);c.box(11,11,2,2,G[3]);
    c.poly([[2,22],[8,12],[15,15],[23,23],[15,28],[4,25]],leafGreen[2]);
    c.poly([[4,22],[8,13],[12,15],[17,20],[11,22]],jade[3]);
    c.poly([[17,18],[22,9],[25,12],[29,21],[25,24],[15,28]],jade[2]);
    c.path([[3,21],[8,12],[16,16],[19,20]],leafGreen[5]);c.path([[12,27],[22,10],[25,13]],jade[4]);
    c.path([[4,20],[13,23],[28,18]],G[4]);c.path([[10,10],[16,22],[17,27]],G[3]);
    cut(c,16,21,3,4,I,G[4]);c.path([[19,21],[23,25],[27,26]],I[4]);
    glowberry(c,6,8,2,I);glowberry(c,24,5,2,I);star(c,7,16,2,I);c.p(27,9,B[4]);break;
  }
  case 'watch_supper':{
    c.line(3,28,26,5,crust[3],1);c.line(3,28,27,4,G[5]);
    for(const [x,y,p]of[[10,21,V],[16,15,P],[22,9,C]]){
      c.circle(x,y,7,S[0]);c.circle(x,y,6,p[2]);c.circle(x-.5,y-1,5.4,p[4]);
      c.circle(x-1,y-1,4,p[5]);c.path([[x-4,y-1],[x-3,y-3],[x-1,y-4]],p[6]);
      c.line(x-3,y-2,x+2,y+3,p[3]);c.line(x-1,y-4,x+4,y+1,p[3]);c.p(x+1,y,G[3]);
    }
    c.path([[19,6],[21,3],[22,1],[24,5],[26,5],[26,9]],C[3]);
    star(c,14,10,2,G);star(c,23,20,2,I);c.p(8,12,V[4]);break;
  }
  default:return false;
  }
  return true;
}
function celestial(c,key){
  switch(key){
  case 'tide_rune':{
    oct(c,3,3,26,26,7,S[2],ink);
    oct(c,3,3,25,24,7,P[3],P[5]);
    oct(c,5,5,21,20,6,B[1],G[3]);
    c.path([[6,16],[9,11],[14,9],[20,11],[23,15]],B[3]);
    c.poly([[7,18],[11,18],[15,15],[17,10],[20,8],[23,10],[21,13],[20,12],[18,13],[20,17],[24,19],[18,22],[14,20],[10,21]],L[3]);
    c.path([[7,18],[11,17],[14,13],[16,10],[19,9],[22,10],[21,12]],P[6]);
    c.path([[9,20],[14,17],[17,18],[21,20]],I[5]);c.p(15,21,B[4]);
    c.line(8,24,11,26,G[3]);c.line(20,25,23,23,G[3]);
    star(c,11,10,2,G);star(c,23,17,1,I);cut(c,16,26,3,3,I,S[2]);break;
  }
  case 'ephemeris':{
    c.poly([[4,3],[26,3],[29,8],[29,24],[26,27],[4,27],[2,24],[2,6]],S[2]);
    oct(c,3,3,25,23,3,P[3],P[5]);oct(c,5,5,21,18,2,S[1],G[3]);
    for(let j=0;j<3;j++){
      const y=9+5*j,p=[V,I,G][j];
      c.line(6,y,24,y,S[3]);c.line(7,y-1,23,y-1,P[3]);
      for(const x of [[9,13,22],[9,18,22],[13,17,21]][j]){
        c.box(x-1,y-2,3,4,p[2]);c.box(x-1,y-2,2,3,p[4]);c.p(x-1,y-2,p[6]);
      }
    }
    c.box(7,24,15,2,P[2]);c.line(6,26,25,26,G[4]);star(c,22,5,3,I);
    c.p(6,5,G[3]);c.p(24,23,G[3]);break;
  }
  case 'verdant_core':{
    for(let j=0;j<4;j++) {
      const a=(j+.5)*TAU/4,p=[jade,C,V,I][j];
      petal(c,16,16,a,17,5,p,true);
      petal(c,16,16,a+Math.PI/4,13,3,p,false);
    }
    c.circle(16,16,8,G[2]);c.circle(16,16,7,S[1]);
    cut(c,16,16,6,9,jade,G[4]);c.p(15,13,P[6]);c.line(16,17,19,14,leafGreen[1]);
    leaf(c,15,16,-3,-3,leafGreen,1);leaf(c,16,16,3,-6,jade,1);
    star(c,11,18,2,G);star(c,22,10,2,I);break;
  }
  case 'orbit_weave':{
    c.poly([[16,2],[29,16],[16,29],[2,16]],V[0],G[3]);
    c.line(16,2,16,29,P[4]);c.line(2,16,29,16,P[4]);
    for(let r=5;r<14;r+=4){
      oval(c,16,16,r,r,0,V[2]);
      c.path([[16,16-r],[16+r,16],[16,16+r],[16-r,16]],V[r===9?4:3],0,true);
    }
    oval(c,16,16,17,6,.71,G[3]);oval(c,16,16,17,6,-.71,I[3]);
    for(let i=0;i<4;i++){
      const [x,y]=point(16,16,12.5,TAU*i/4);
      cut(c,x,y,3,3,i%2===0?I:V,G[3]);
    }
    star(c,16,16,4,I);star(c,6,6,2,G);star(c,26,26,2,V);star(c,23,10,1,G);break;
  }
  default:return false;
  }
  return true;
}
export function gardenEmblem(key) {
  const c=new Canvas();
  assert.ok(grainBunch(c,key)||lunches(c,key)||celestial(c,key),'Unknown item '+key);
  const out=copy(c);
  for(let x=0;x<32;x++)for(let y=0;y<32;y++) {
    if(c.get(x,y))continue;
    if([[1,0],[-1,0],[0,1],[0,-1]].some(([a,b])=>x+a>=0&&x+a<32&&y+b>=0&&y+b<32&&c.get(x+a,y+b)))out.p(x,y,ink);
  }
  return out;
}

function moonrice(c,age,top) {
  const h=32-top;
  const stem=age<5?leafGreen:jade;
  function blade(x,dx,height,width) {
    const y=31-height;
    const mid=Math.round(x+dx*.54);
    const level=Math.round(y+height*.30);
    c.poly([[x-1,31],[mid-width,level],[x+dx,y],[mid+width,level],[x,30]],stem[2]);
    c.path([[x,31],[mid,level],[x+dx,y]],stem[4]);
    c.path([[mid,level],[x+dx,y]],stem[5]);
  }
  if(age<2){
    for(const [x,k]of[[9,.65],[16,1],[23,.73]]){
      const dy=Math.round(k*(h-1));
      blade(x,-2-age,dy,1);blade(x,3+age,dy-1,1);
    }
    return;
  }
  for(const [x,k,dir]of[[7,.68,-1],[14,1,1],[23,.75,1]]){
    const half=Math.round(h*k*.58);
    blade(x,dir*(age>3?6:4),half,1);
    blade(x,-dir*4,half-2,1);
    if(age<4)blade(x,dir*2,Math.round((h-1)*k),1);
    if(age>=3)blade(x+2,dir*1,Math.round(h*.66*k),1);
    if(age>=5)blade(x+2,-dir*5,Math.round(h*.47),2);
  }
  if(age<4)return;
  const ears=[[-1,9,top+4],[1,14,top],[1,22,top+5]];
  const p=age===7?rice:age===6?V:age===5?jade:leafGreen;
  for(const [d,x,y] of ears) {
    const base=x+(d>0?-1:1);
    c.path([[base,31],[x,y+5],[x+2*d,y+1],[x+4*d,y],[x+6*d,y+3]],stem[1],1);
    c.path([[base,31],[x,y+5],[x+2*d,y+1],[x+4*d,y],[x+6*d,y+3]],age===7?G[3]:stem[4]);
    c.line(x,y+5,x+d,y+3,stem[5]);
    if(age===4){c.line(x+d,y+4,x+4*d,y,stem[5]);continue;}
    for(const [i,j] of [[1,3],[3,1],[5,3],[3,5],[6,6],[4,8]]) {
      const u=x+i*d,v=y+j;
      if(age===5){
        c.box(u,v,1,2,p[4]);continue;
      }
      c.line(u,v,u-d,v+2,p[2],1);
      c.line(u,v,u-d,v+2,p[4]);c.line(u+d,v+1,u,v+2,p[3]);
      c.p(u,v,p[5]);if(age===7){
        c.box(u-1,v,2,2,p[5]);
        c.p(u,v+1,p[6]);c.p(u-d,v+2,I[4]);
      }
    }
    if(age===7) {
      c.path([[x,y+6],[x+2*d,y+2],[x+4*d,y+1],[x+6*d,y+4]],G[4]);
      c.line(x,y+9,x,y+15,leafGreen[5]);
    }
  }
  if(age===7){
    star(c,17,3,2,I);star(c,4,11,1,G);
    c.p(26,8,P[6]);c.p(18,11,I[4]);c.p(10,6,I[4]);c.p(21,13,G[3]);
  }
}
function dawnflower(c,age,top) {
  const h=32-top;
  if(age<2) {
    leaf(c,15,31,3+age,1-h,leafGreen,1);
    leaf(c,15,31,-4-age,2-h,jade,1);
    if(age===1)leaf(c,22,31,5,-3,leafGreen,1);
    return;
  }
  for(const [x,m,d]of[[10,.75,-1],[16,1,1],[22,.68,1]]){
    const y=31-Math.round((h-1)*m);
    c.line(x,31,x+d,y+2,leafGreen[1],1);c.line(x,31,x+d,y+2,jade[4]);
    leaf(c,x,29,d*8,-Math.round(m*h*.31),leafGreen,2);
    leaf(c,x,31,-d*5,-Math.round(m*h*.5),jade,2);
    if(age<4)leaf(c,x,31,d*4,y-31,leafGreen,2);
    if(age>=4){
      leaf(c,x,Math.round((31+y)*.5),d*6,-5,jade,2);
      leaf(c,x,30,-d*7,-2,leafGreen,2);
    }
  }
  if(age<4)return;
  for(const [x,row,big]of[[7,top+8,false],[24,top+6,false],[16,top,true]]){
    const y=row+(big?6:4),r=big?6:4;
    c.line(x,y,x,31,leafGreen[1],1);c.line(x,y,x,30,jade[4]);
    if(age<6) {
      const p=age===4?leafGreen:V;
      c.poly([[x,row],[x+3,row+4],[x+2,row+7],[x,row+8],[x-2,row+6],[x-2,row+3]],p[2],p[1]);
      c.line(x,row,x,row+5,p[4]);c.line(x-1,row+2,x-1,row+5,p[5]);
      c.path([[x-3,row+4],[x,row+8],[x+3,row+3]],leafGreen[4]);continue;
    }
    const p=age===6?V:R;
    for(let i=0;i<6;i++) {
      const a=i*TAU/6;
      const r0=age===6&&i>1&&i<5?r-2:r;
      petal(c,x,y,a,r0,big?2:1.2,p,i%2===0);
    }
    if(age===7){
      c.circle(x,y,big?2.3:1.5,G[3]);c.circle(x,y,big?1.6:1,G[5]);
      c.p(x,y,I[6]);c.p(x-1,y,I[4]);
    }else{
      c.circle(x,y,1.75,V[3]);c.p(x,y,V[5]);
    }
  }
  if(age===7) {
    star(c,5,5,1,G);star(c,26,20,1,I);c.p(14,14,G[5]);
    cut(c,15,19,2,3,L,I[1]);c.p(18,10,P[6]);
  }
}
function crop(type,age) {
  const c=new Canvas(),top=32-4*(age+1);
  if(type==='moonrice')moonrice(c,age,top);else dawnflower(c,age,top);
  if(top>0)c.box(0,0,32,top,null);
  assert.ok(c.pixels.slice(32*top,32*top+32).some(Boolean),type+' stage '+age+' top');
  assert.ok(c.pixels.slice(31*32).some(Boolean),type+' stage '+age+' bottom');
  return c;
}
export function paintGarden(root,sheetPath) {
  const tiles=[];
  const all=['moonrice_seed','moonrice_head','pearl_rice','dawnflower_seed','dew_blossom','pollen','dewdrop','dawn_thread',
             'field_roll','surveyor_pie','diver_ration','watch_supper','tide_rune','ephemeris','verdant_core','orbit_weave'];
  for(const key of all)tiles.push(['item',key,gardenEmblem(key)]);
  for(const kind of ['moonrice','dawnflower'])for(let age=0;age<8;age++)
    tiles.push(['block',kind+'_stage'+age,crop(kind,age)]);
  assert.equal(new Set(tiles.map(([,,sprite])=>sprite.pixels.join())).size,32);
  const plate=new Canvas(8*38+8,4*38+8),small=new Canvas(144,144);
  for(let j=0;j<plate.h;j++)plate.box(0,j,plate.w,1,lerp('18284d','080e24',j/plate.h));
  for(const [i,[kind,id,sprite]] of tiles.entries()) {
    const x=i%8*38+4,y=Math.floor(i/8)*38+4;
    assert.ok(sprite.pixels.some(p=>!p));
    assert.ok(sprite.pixels.every(p=>!p||/^[a-f0-9]{6}$/i.test(p)),id);
    sprite.save(join(root,kind,'astral_'+id+'.png'));
    if(i<16)oct(plate,x,y,37,37,5,'19294b','344a72');
    else {
      for(let r=0;r<34;r++)plate.box(x,y+r,38,1,lerp('15244a','334660',r/33));
      plate.box(x,y+34,38,3,'432d3d');plate.box(x,y+34,38,1,'8c5a4d');
      for(let k=0;k<8;k++)plate.p(x+2+5*k,y+35,'62414d');
    }
    plate.stamp(sprite,x+2,y+2);
    for(let phase=0;phase<2;phase++){
      const u=i%8*18,v=Math.floor(i/8)*18+phase*72;
      small.box(u,v,18,18,phase?'8b8b8b':'1a294b');
      for(let yy=0;yy<16;yy++)for(let xx=0;xx<16;xx++){
        const p=sprite.get(2*xx+phase,2*yy+phase);
        if(p)small.p(u+xx+1,v+yy+1,p);
      }
    }
  }
  for(const x of [3,plate.w-4])for(const y of [3,plate.h-4])star(plate,x,y,3,G);
  const scaled=new Canvas(plate.w*4,plate.h*4);scaled.stamp(plate,0,0,4);
  if(sheetPath)scaled.save(sheetPath);
  if(process.env.UT_PROOF){
    scaled.save(join(process.env.UT_PROOF,'garden.png'));
    const mini=new Canvas(864,864);mini.stamp(small,0,0,6);
    mini.save(join(process.env.UT_PROOF,'garden-small.png'));
  }
  console.log('16 garden icons and 16 crop stages, 32 × 32. Heights 4–32 verified.');
}
