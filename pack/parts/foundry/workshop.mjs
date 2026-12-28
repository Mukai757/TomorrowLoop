// Original miniature instruments for 明日环线. All coordinates are 32×32 texels.
// Campaign parts keep distinct profiles in both the inventory and recipe views.
import {Canvas,ink,dark,stone as S,pearl as P,gilt as G,frost as I,violet as V,
        rose as R,lapis as B,lagoon as L,TAU,point,cut,oval,star,oct,duo,copy,lerp} from '../../../mod/parts/gear/moon.mjs';
import {join} from 'node:path';
import assert from 'node:assert/strict';

const C=['3b2037','6e3442','b24c49','ee7752','ffa764','ffdfa0','fff7d9'];
const W=['172a46','21485d','2b857f','42ab95','8de3bc','d9ffdb','fdfff5'];
function outline(c) {
  const o=copy(c);
  for(let x=0;x<32;x++)for(let y=0;y<32;y++) {
    if(c.get(x,y))continue;
    if([[0,1],[0,-1],[-1,0],[1,0]].some(([a,b])=>x+a>=0&&x+a<32&&y+b>=0&&y+b<32&&c.get(x+a,y+b)))o.p(x,y,ink);
  }
  return o;
}
function ring(c,x,y,r,p) {
  c.circle(x,y,r,ink);c.circle(x,y,r-1,p[2]);
  oval(c,x,y,r-1,r-1,0,p[5],Math.PI*.95,Math.PI*1.9);
  c.circle(x,y,r-2,p[3]);c.circle(x,y,r-3,S[0]);
}
function wheel(c,x,y,n,r,p,phase=0) {
  for(let j=0;j<n;j++){
    const a=j*TAU/n+phase;
    const path=[point(x,y,r-3,a),point(x,y,r,a)];
    c.path(path,p[j>=n/2?4:2],1);c.p(...path[1],p[j>=n/2?6:4]);
  }
  ring(c,x,y,r,p);
  for(let j=0;j<n;j+=2){
    const a=j*TAU/n+phase;
    c.line(x,y,...point(x,y,r-3,a),p[2]);
    c.line(x-1,y,...point(x,y,r-3,a-.09),p[4]);
  }
  cut(c,x,y,3,3,I,p[2]);
}
function watch(c,x,y,r,p,angle=-.42){
  ring(c,x,y,r,p);
  for(let j=0;j<12;j++){
    const a=j*TAU/12;
    c.p(...point(x,y,r-4,a),j%3?p[2]:p[6]);
  }
  c.line(x,y,...point(x,y,r-4,angle),I[5]);
  c.line(x,y,...point(x,y,r-6,angle===0?0:angle+1.86),G[4]);
  c.box(x-1,y-1,2,2,G[4]);c.p(x,y,P[6]);
}
function cabochon(c,x,y,p) {
  c.circle(x,y,3,ink);c.circle(x,y,2.5,G[3]);c.circle(x,y,1.5,p[3]);
  c.p(x-1,y-1,p[6]);c.p(x,y,p[5]);
}
function wire(c,pts,p=G){
  c.path(pts,p[1],1);c.path(pts,p[4]);
  c.path(pts.map(([x,y])=>[x,y+1]),p[2]);
}

function dynamics(id,c){
  switch(id){
  case 'strip':{
    // A balance spring anchored at the winding pin on the escapement.
    wire(c,[[2,6],[6,6],[9,9]],G);
    const points=[];
    for(let t=0;t<2.47;t+=.006)points.push(point(15,16,13-t*4.5,5.53-t*TAU));
    wire(c,points,G);
    c.line(5,13,8,9,G[6]);c.line(10,12,13,10,G[6]);
    c.box(2,4,3,6,S[3]);c.box(2,4,1,5,P[4]);
    c.line(21,23,25,27,P[3],1);c.line(20,23,26,27,P[6]);
    cabochon(c,15,16,I);
    break;
  }
  case 'escapement':{
    wheel(c,12,17,12,10,G,.15);
    c.path([[10,4],[18,3],[25,8],[28,17],[23,25],[17,28]],S[1],1);
    c.path([[11,4],[17,4],[24,9],[27,17],[22,25]],P[4]);
    c.poly([[9,3],[17,2],[23,6],[25,10],[22,12],[17,6],[11,6]],P[2]);
    c.path([[10,3],[17,3],[23,7]],P[6]);
    c.line(24,9,14,19,P[3],1);c.line(23,9,13,19,P[6]);
    c.line(18,15,22,18,G[4]);c.line(22,18,22,22,G[4]);
    cabochon(c,23,9,C);cabochon(c,12,17,I);break;
  }
  case 'scale':{
    c.poly([[2,21],[21,2],[29,10],[10,29]],G[2]);
    c.poly([[2,21],[21,2],[28,9],[9,28]],P[4]);
    c.path([[2,21],[21,2],[28,9]],P[6]);
    c.path([[7,26],[26,7]],G[3],1);
    c.line(8,27,27,8,S[2]);c.line(10,27,28,9,P[2]);
    for(let k=0;k<13;k++){
      const x=3+Math.round(k*1.42),y=24-x;
      const h=k%3===0?3:1;
      c.line(x,y,x+h,y+h,S[0]);
    }
    c.box(18,12,4,4,S[1]);c.p(19,13,G[4]);c.p(20,14,G[4]);
    cabochon(c,8,24,B);star(c,23,5,2,G);break;
  }
  case 'cinder':{
    c.poly([[2,23],[7,18],[10,18],[15,12],[19,12],[22,16],[25,17],[28,22],[25,25],[11,27],[4,25]],C[1]);
    c.poly([[4,22],[10,18],[14,13],[19,13],[23,17],[26,19],[20,23],[9,24]],C[3]);
    c.poly([[7,21],[12,15],[16,14],[18,10],[20,15],[17,19],[14,18],[10,22]],C[4]);
    c.path([[8,21],[13,16],[16,16],[18,11]],C[5]);
    c.path([[12,21],[15,18],[17,20],[21,17],[24,20]],C[2]);
    for(const [x,y,j] of [[3,21,2],[10,24,3],[17,23,2],[23,20,3],[24,24,2]]){
      c.circle(x,y,j,C[0]);c.line(x-j+1,y-1,x,y-j+1,C[3]);c.p(x,y,C[1]);
    }
    cut(c,11,10,2,4,C,C[2]);cut(c,22,7,2,3,C,C[1]);star(c,16,14,3,C);
    c.p(6,13,C[5]);c.p(14,4,C[4]);c.box(27,12,2,2,G[4]);c.p(10,18,P[6]);break;
  }
  case 'mica':{
    c.poly([[4,18],[8,8],[21,3],[28,11],[28,20],[19,27],[9,25]],C[1]);
    for(let j=2;j>=0;j--){
      const y=j*3,p=j===0?P:j===1?G:C;
      c.poly([[4,15+y],[8,7+y],[19,3+y],[26,7+y],[28,13+y],[22,19+y],[10,21+y]],p[2]);
      c.path([[4,15+y],[8,7+y],[19,3+y],[26,7+y]],p[5]);
      c.path([[5,16+y],[10,21+y],[21,19+y],[27,14+y]],p[4]);
    }
    c.poly([[6,14],[11,7],[20,4],[25,8],[22,15],[12,19]],C[4]);
    c.poly([[9,13],[19,5],[20,8],[14,16],[11,17]],C[5]);
    c.poly([[14,18],[25,8],[26,13],[22,17]],R[3]);
    c.path([[20,5],[15,12],[9,14]],G[4]);c.line(12,19,21,17,P[6]);
    star(c,21,10,3,C);star(c,9,10,1,I);break;
  }
  case 'ceramic':{
    c.poly([[4,5],[22,6],[29,22],[24,27],[8,26],[2,10]],P[1]);
    c.poly([[4,5],[22,6],[27,21],[9,24]],P[4]);
    c.line(4,5,22,6,P[6]);c.line(5,6,10,23,P[6]);
    c.path([[10,24],[27,21],[25,24],[12,26]],P[2]);
    c.path([[3,8],[9,25],[23,24]],G[3]);
    c.poly([[9,8],[21,9],[24,19],[12,21]],C[2]);
    c.poly([[10,9],[20,10],[23,18],[13,20]],S[1]);
    c.poly([[15,10],[18,15],[20,13],[21,17],[17,19],[13,17]],C[3]);
    c.line(16,14,17,17,C[5]);c.p(13,11,G[4]);c.p(20,17,G[4]);
    c.poly([[2,22],[5,23],[6,27],[3,28]],P[3]);c.line(3,23,4,25,P[6]);break;
  }
  case 'seal':{
    for(let j=3;j>=0;j--){
      const p=j===0?P:j===1?G:S;
      oval(c,16,14+j,13,10,-.32,p[2]);
      oval(c,16,14+j,12,9,-.32,p[3]);
      oval(c,16,14+j,11,8,-.32,p[4]);
      oval(c,16,14+j,10,7,-.32,p[1]);
      oval(c,16,14+j,9,6,-.32,S[0]);
    }
    oval(c,16,14,10,7,-.32,G[3]);
    oval(c,16,14,12,9,-.32,P[6],3.1,5.25);
    for(const [x,y]of[[7,11],[24,7],[27,16],[12,23]])cabochon(c,x,y,C);
    c.line(16,22,17,26,S[1]);c.line(17,22,18,26,G[3]);break;
  }
  default:return false;
  }
  return true;
}

function winding(c,charged){
  const p=charged?V:I;
  for(let j=0;j<4;j++){
    const y=7+j*6;
    oval(c,15,y,10.5,4,.18,ink);
    oval(c,15,y+1,10.5,4,.18,p[2]);oval(c,15,y+2,10.5,4,.18,S[0]);
    oval(c,15,y,10.5,4,.18,p[5],.2,3.34);
    oval(c,15,y,8.5,3,.18,p[3]);
    c.path([[5,y],[7,y+2],[12,y+4],[19,y+4],[24,y+3]],p[5]);
    c.line(11,y+4,20,y+4,p[4]);
    c.line(11,y+5,20,y+5,p[3]);c.p(13,y+4,p[6]);c.p(14,y+4,p[6]);
    c.p(6,y-1,G[3]);c.p(22,y+4,G[3]);
  }
  c.line(18,3,27,5,G[3],1);c.line(18,2,28,4,P[5]);
  if(charged){
    c.poly([[19,2],[9,17],[14,16],[11,29],[24,12],[18,12],[22,2]],I[2],ink);
    c.poly([[20,3],[11,15],[16,14],[13,25],[22,13],[17,13]],P[6]);
    c.p(17,14,G[5]);star(c,26,10,2,I);star(c,4,19,2,V);
  }else{
    c.line(3,24,6,28,P[4],1);c.line(2,23,6,27,G[3]);
    c.line(14,6,16,23,I[2]);c.line(15,8,16,22,I[4]);cut(c,16,15,3,5,I,S[1]);
  }
}

function current(id,c) {
  switch(id){
  case 'filament':{
    c.line(6,6,19,1,P[3],1);c.line(6,5,19,1,P[6]);
    c.poly([[6,7],[18,2],[23,17],[10,22]],S[1]);
    for(let j=0;j<6;j++){
      const x=6+j,y=7+j*2;
      c.path([[x,y],[x+4,y+1],[x+10,y-1],[x+13,y-4]],L[j%2?4:3],1);
      c.line(x+2,y,x+8,y-1,j%3?I[4]:P[6]);
    }
    c.poly([[6,20],[10,22],[24,17],[27,19],[26,22],[11,27],[7,24]],P[2],ink);
    c.line(8,21,11,23,P[6]);c.line(11,23,26,18,P[5]);
    c.line(12,26,25,21,G[3]);c.path([[18,11],[25,10],[29,14],[25,25],[21,28],[16,28]],L[3]);
    c.path([[25,10],[28,14],[27,18]],I[5]);star(c,18,10,3,L);star(c,17,28,1,G);break;
  }
  case 'band':{
    c.poly([[3,10],[15,5],[26,7],[28,13],[18,17],[5,17]],P[2]);
    c.poly([[4,11],[16,6],[25,8],[13,12]],I[1]);
    c.line(4,10,16,5,P[6]);c.line(16,5,26,7,P[4]);c.line(6,11,19,6,L[4]);
    c.poly([[4,12],[6,17],[24,22],[27,16],[26,11],[17,15]],P[3]);
    c.poly([[4,12],[7,15],[21,18],[26,14],[26,10],[14,13]],I[1]);
    c.path([[4,12],[13,14],[21,14],[26,10]],G[4]);
    for(let i=0;i<5;i++)c.line(8+i*3,14,9+i*3,17,i%2?I[3]:P[5]);
    c.poly([[23,18],[26,20],[25,24],[11,28],[3,24],[7,20],[12,19]],P[2]);
    c.poly([[22,18],[26,20],[24,22],[10,26],[5,23],[10,21]],L[1]);
    c.line(10,21,22,18,L[5]);c.line(10,26,25,22,P[5]);
    for(let j=0;j<4;j++)c.line(11+3*j,22-Math.round(j*.74),12+3*j,24-Math.round(j*.74),G[4]);
    cut(c,6,23,3,3,L,G[3]);break;
  }
  case 'pulse':case 'charged':
    winding(c,id==='charged');break;
  case 'resonator':{
    // Fork and bridge enclose a freely vibrating sapphire.
    c.poly([[5,4],[10,2],[10,15],[13,19],[18,19],[21,15],[21,2],[26,4],[26,17],[20,23],[19,27],[12,27],[11,23],[5,17]],P[2]);
    const a=duo(c,15.5);
    a.line([[5,4],[8,3],[8,14],[11,19],[15,21]],P[6]);
    a.line([[7,4],[7,13],[10,18]],B[3]);a.line([[10,3],[10,15],[14,19]],G[4]);
    a.line([[5,16],[12,23],[12,25]],S[1]);
    a.pixels(4,4,7,2,P[5]);a.pixels(4,6,7,1,G[3]);a.line([[3,9],[2,12],[3,15]],I[4]);
    oct(c,9,23,14,6,2,S[2],G[3]);c.box(11,24,10,2,P[4]);c.box(12,26,8,1,I[2]);
    cut(c,16,12,4,7,B,B[1]);star(c,15,11,1,I);c.p(17,8,P[6]);c.p(16,3,I[3]);break;
  }
  case 'processor':{
    const a=duo(c,15.5);
    for(let k=0;k<6;k++){
      a.pixels(2,7+k*3,4,2,G[2]);a.pixels(2,7+k*3,4,1,G[4]);
      c.box(7+k*3,2,2,28,G[3]);c.box(7+k*3,2,1,28,G[5]);
    }
    oct(c,5,5,22,22,3,S[0],P[2]);oct(c,7,7,18,18,3,B[1],S[3]);
    a.line([[7,10],[11,10],[13,12],[13,14]],P[4]);
    a.line([[10,7],[10,9],[12,9]],I[3]);
    a.line([[7,19],[10,19],[13,16]],I[4]);
    a.line([[12,24],[12,21],[15,19]],G[3]);a.pixels(9,21,2,2,P[2]);
    cut(c,16,15,6,7,I,ink);cut(c,16,15,4,5,B,G[4]);star(c,15,14,1,I);
    c.p(22,8,P[5]);break;
  }
  case 'matrix':{
    c.poly([[2,8],[20,3],[28,7],[29,23],[11,29],[3,25]],S[2],ink);
    c.poly([[3,9],[11,12],[11,28],[3,24]],S[0]);
    c.poly([[3,8],[20,3],[28,7],[10,12]],P[3]);
    c.line(3,8,20,3,P[5]);c.line(11,12,28,7,P[5]);
    for(let i=0;i<3;i++){
      c.line(5+2*i,11+i,5+2*i,22+i,i%2?G[3]:I[2]);
      c.line(9+i*5,7-i,11+i*5,9-i,S[1]);
      c.line(10+i*5,7-i,12+i*5,9-i,P[5]);
    }
    for(let i=0;i<3;i++)for(let j=0;j<3;j++){
      const x=12+i*5,y=12+j*5-Math.round(1.5*i),p=(i+j)%2?V:I;
      c.box(x,y,4,4,S[0]);c.box(x+1,y+1,2,2,p[3]);c.p(x+1,y+1,p[6]);
    }
    c.line(12,28,27,23,G[3]);break;
  }
  case 'snapshot':{
    c.poly([[9,2],[28,5],[25,28],[7,24]],P[2]);
    c.poly([[2,9],[20,3],[27,23],[8,29]],P[4]);
    c.poly([[4,10],[19,5],[24,19],[9,24]],S[0]);
    c.poly([[5,10],[19,6],[22,14],[8,18]],V[1]);
    c.circle(16,11,3,P[6]);c.circle(17,10,2.5,V[1]);
    c.p(8,12,I[5]);c.p(12,10,G[5]);
    c.poly([[8,18],[10,15],[12,16],[15,12],[18,16],[21,13],[24,19],[10,23]],B[3]);
    c.path([[8,18],[10,15],[12,16],[15,12],[18,16],[21,13]],P[5]);
    c.poly([[10,22],[16,17],[19,19],[22,16],[24,19]],S[1]);
    c.line(11,25,23,21,P[2]);c.line(10,27,22,23,P[6]);
    cut(c,23,23,3,4,I,G[3]);break;
  }
  case 'prism':{
    c.poly([[3,23],[15,3],[22,7],[29,23],[17,29]],P[2],ink);
    c.poly([[4,23],[15,4],[17,27]],I[3]);c.poly([[15,4],[22,8],[28,23],[18,26]],V[2]);
    c.poly([[15,4],[22,8],[18,27]],V[4]);c.poly([[4,23],[17,25],[24,22],[28,23],[17,28]],B[2]);
    c.path([[5,22],[15,4],[17,27]],P[6]);c.path([[16,4],[22,7],[28,22]],P[4]);
    c.line(2,14,16,15,G[5],1);c.line(2,14,16,15,P[6]);
    c.line(16,15,29,8,I[4]);c.line(16,15,29,10,I[5]);
    c.line(16,15,29,14,V[5]);c.line(16,15,29,16,R[4]);c.line(16,15,29,19,C[4]);
    star(c,16,15,3,I);star(c,11,19,1,G);break;
  }
  case 'dark_ice':{
    c.poly([[3,8],[16,2],[28,8],[28,23],[16,29],[3,23]],S[0],P[1]);
    c.poly([[4,8],[16,3],[27,8],[16,14]],V[2]);
    c.poly([[4,8],[16,3],[15,8],[16,13]],V[3]);
    c.poly([[5,9],[16,6],[23,9],[16,13]],S[2]);
    c.poly([[4,10],[14,15],[15,27],[4,22]],B[1]);
    c.poly([[16,14],[27,9],[27,22],[16,28]],V[0]);
    c.poly([[24,12],[27,10],[27,20],[23,21]],V[1]);
    c.path([[3,8],[16,14],[27,8]],P[4]);c.line(16,14,16,28,I[3]);
    c.path([[6,10],[9,16],[8,18],[14,26]],V[4]);
    c.path([[9,16],[12,14],[14,15]],B[3]);c.line(5,20,8,18,I[3]);
    c.path([[18,25],[20,19],[24,17],[23,11]],V[3]);c.p(26,19,G[3]);star(c,10,15,2,I);
    c.p(20,7,P[6]);c.p(13,6,P[4]);break;
  }
  case 'magnet':{
    c.poly([[5,5],[11,6],[11,18],[13,21],[18,21],[20,18],[20,5],[27,5],[28,19],[24,26],[18,29],[11,28],[5,24],[3,18]],S[1]);
    const a=duo(c,15.5);
    a.line([[4,8],[4,18],[7,23],[12,27],[15,27]],P[3],1);
    a.line([[4,7],[4,18],[7,23],[12,27],[15,27]],P[5]);
    a.line([[9,6],[9,17],[12,22],[15,23]],G[3]);
    a.line([[7,10],[7,18],[10,22]],S[3]);
    for(const [x,p] of [[3,V],[20,I]]){
      oct(c,x,3,9,10,2,p[2],P[4]);c.box(x+1,4,7,2,p[5]);c.box(x+2,6,5,4,p[3]);c.box(x+3,6,2,2,p[6]);
      c.box(x,12,9,1,G[3]);
    }
    cabochon(c,16,25,V);star(c,16,11,2,I);c.p(15,15,G[3]);break;
  }
  case 'bearing':{
    for(let j=3;j>=0;j--){
      oval(c,16,14+j,13,11,-.6,j===0?P[5]:S[2]);
      oval(c,16,14+j,12,10,-.6,j===0?P[3]:S[0]);
      oval(c,16,14+j,10,8,-.6,S[1]);oval(c,16,14+j,9,7,-.6,S[0]);
      oval(c,16,14+j,6,5,-.6,j===0?G[4]:G[1]);
    }
    oval(c,16,14,11,9,-.6,B[1]);oval(c,16,14,7,6,-.6,P[3]);
    for(let n=0;n<10;n++){
      const a=n*TAU/10;
      const x=Math.round(16+Math.cos(a)*9.1+Math.sin(a)),y=Math.round(14+Math.sin(a)*8.8-Math.cos(a)*.9);
      const p=n%2?V:I;
      c.circle(x,y,2,ink);c.circle(x,y,1.6,p[3]);c.p(x-1,y-1,p[6]);c.p(x,y,p[5]);
    }
    c.path([[9,28],[17,29],[24,26]],G[3]);c.path([[22,25],[25,25],[24,28]],G[5]);break;
  }
  default:return false;
  }
  return true;
}

function chamber(c,black=false) {
  const p=black?S:P;
  c.poly([[3,8],[18,3],[28,8],[28,23],[14,29],[3,24]],S[2]);
  c.poly([[3,8],[18,3],[28,8],[14,14]],p[3]);
  c.poly([[3,8],[14,14],[14,29],[3,24]],p[1]);
  c.poly([[14,14],[28,8],[28,23],[14,29]],S[0]);
  c.path([[3,8],[18,3],[28,8],[14,14],[3,8]],p[5]);
  c.path([[4,11],[14,16],[27,11]],p[2]);
  c.path([[3,22],[14,27],[28,21]],G[3]);c.line(14,14,14,28,p[4]);
}
function transit(id,c){
  switch(id){
  case 'engine':{
    chamber(c);
    oct(c,4,4,8,12,1,S[1],P[2]);c.box(5,4,4,9,P[3]);c.box(6,5,1,7,P[6]);
    c.box(3,3,10,3,S[2]);c.box(3,3,10,1,G[4]);c.box(4,6,8,1,P[5]);c.box(4,11,8,1,G[3]);
    c.box(16,6,5,4,B[1]);c.line(15,6,19,4,I[5]);c.line(17,9,22,7,I[3]);
    for(let j=0;j<3;j++)c.line(18+3*j,16-j,18+3*j,22-j,j%2?P[4]:I[4],1);
    c.path([[16,15],[25,11],[25,20],[17,24],[16,15]],G[3]);
    wheel(c,9,21,8,6,P,.38);c.line(9,21,17,26,G[3]);c.p(8,20,I[6]);break;
  }
  case 'almanac':{
    c.poly([[2,6],[14,9],[21,3],[29,5],[29,24],[17,28],[14,28],[2,25]],S[1],G[3]);
    const a=duo(c,15.5);
    a.poly([[3,8],[10,8],[15,10],[15,26],[10,24],[3,24]],P[2]);
    a.poly([[4,5],[10,5],[15,8],[15,24],[11,22],[4,22]],P[4]);
    a.line([[4,5],[10,5],[15,8]],P[6]);a.line([[4,7],[9,7],[14,10]],G[3]);
    a.line([[4,21],[10,21],[14,23]],G[3]);a.line([[5,16],[10,16],[13,17]],P[2]);
    a.line([[5,18],[10,18],[13,19]],P[1]);
    c.box(15,8,2,18,P[1]);c.line(16,9,16,24,G[2]);
    c.box(18,7,8,13,B[1]);c.line(18,8,25,7,G[3]);c.line(18,19,25,18,G[3]);
    star(c,22,13,3,I);c.p(19,10,P[6]);c.p(24,16,P[5]);
    c.circle(9,12,3,C[4]);c.circle(9,12,1.5,G[5]);c.line(5,14,12,14,C[2]);
    c.poly([[20,19],[23,18],[23,28],[21,26],[20,29]],R[2]);break;
  }
  case 'index':{
    // A brass locator on a chained series of three route cards.
    for(let j=2;j>=0;j--){
      const x=4+3*j,y=8-j*3,p=[P,I,V][j];
      oct(c,x,y,19,19,2,p[3],ink);c.box(x+2,y+1,15,2,p[6]);c.box(x+16,y+4,2,12,p[2]);
      c.box(x+2,y+4,13,12,S[1]);c.box(x+3,y+16,13,1,G[3]);
      c.box(x+4,y-1,7,2,G[3]);c.line(x+5,y-1,x+8,y-1,G[5]);
    }
    c.path([[8,21],[10,19],[14,19],[17,14]],I[3]);
    for(const [x,y,p]of[[8,21,G],[13,19,V],[17,14,I]]){
      c.circle(x,y,2,p[3]);c.p(x,y,p[6]);
    }
    c.poly([[7,12],[10,12],[10,16],[8,18],[6,16],[6,13]],C[2]);c.box(7,13,2,2,G[5]);
    c.box(19,23,5,5,S[2]);cut(c,22,25,4,4,G,S[0]);break;
  }
  case 'echo':{
    oval(c,16,5,4,4,0,G[3]);oval(c,16,5,3,3,0,G[5]);
    c.path([[14,6],[9,4],[5,6],[11,8],[17,7],[21,4],[25,5],[20,8]],R[2],1);
    c.path([[12,5],[8,4],[6,5]],R[4]);c.path([[18,6],[21,4],[25,4]],R[4]);
    c.line(7,6,4,16,R[2],1);c.line(8,7,5,15,R[4]);
    c.circle(16,25,4,G[2]);c.circle(16,25,3,G[4]);c.p(15,26,P[6]);
    c.poly([[4,22],[8,18],[9,12],[13,8],[19,8],[23,12],[24,18],[28,22],[28,24],[4,24]],P[3]);
    c.poly([[6,21],[10,17],[11,12],[14,9],[16,10],[16,19]],P[5]);
    c.poly([[20,11],[22,13],[23,19],[26,21],[18,18]],P[2]);
    c.path([[7,19],[13,18],[19,18],[25,19]],G[3]);
    c.line(5,22,27,22,G[4]);c.line(4,24,28,24,G[2]);
    c.line(10,12,13,9,G[4]);c.line(18,9,21,11,G[3]);
    cut(c,16,15,3,5,I,S[1]);c.p(14,16,G[3]);star(c,26,12,2,G);break;
  }
  case 'blackbox':{
    chamber(c,true);
    c.poly([[4,9],[16,4],[26,8],[14,12]],ink);
    c.path([[6,8],[14,11],[22,7]],S[3]);
    c.path([[9,8],[9,5],[18,2],[22,4],[22,7]],S[0],1);
    c.line(9,5,18,2,G[3]);c.line(18,2,22,4,P[4]);c.p(9,6,P[6]);
    c.path([[3,14],[14,19],[28,13]],G[3]);c.path([[3,15],[14,20],[27,15]],ink);
    c.line(5,11,5,24,G[2]);c.line(26,10,26,23,G[3]);
    c.line(9,13,9,22,S[1]);c.box(7,17,4,5,G[3]);c.box(8,18,2,3,S[0]);
    cut(c,21,17,4,5,R,G[3]);c.line(21,18,21,21,G[5]);
    c.line(17,24,24,21,P[3]);c.p(18,13,I[5]);break;
  }
  case 'relay':{
    ring(c,16,16,12,P);
    c.line(7,18,24,12,V[2]);c.line(7,11,24,21,I[3]);
    c.poly([[3,10],[9,3],[10,6],[22,6],[24,10],[10,10],[9,13]],I[3],ink);
    c.path([[4,9],[9,4],[10,7],[22,7]],I[5]);
    c.poly([[28,21],[22,28],[21,25],[8,25],[6,21],[21,21],[22,18]],V[3],V[0]);
    c.path([[8,22],[21,22],[22,19],[27,21]],V[5]);
    c.p(25,23,G[5]);c.p(6,8,G[5]);
    c.line(16,3,16,28,G[3]);c.line(17,6,17,25,G[1]);
    cut(c,16,15,6,8,I,G[4]);star(c,16,15,2,I);break;
  }
  default:return false;
  }
  return true;
}
function terminal(id,c) {
  switch(id) {
  case 'bogie':{
    // Two suspended wheels, an axle rod and the front coupler.
    c.poly([[2,11],[8,8],[25,8],[29,11],[27,17],[5,17]],P[2],S[1]);
    c.line(5,10,26,10,P[5]);c.line(3,13,28,13,G[4]);
    c.box(8,6,16,4,S[2]);c.box(8,6,16,1,P[5]);c.box(11,5,10,2,G[3]);
    oct(c,13,3,6,6,2,P[3],G[3]);c.box(15,4,2,3,I[5]);
    for(const x of [2,26]){
      c.box(x,12,4,6,S[1]);c.box(x,13,4,3,P[4]);c.box(x+1,14,2,2,G[2]);
    }
    for(const x of [9,23])wheel(c,x,21,8,6,P);
    c.line(8,21,23,21,S[1],1);c.line(8,20,23,20,G[4]);c.line(8,22,23,22,G[2]);
    cut(c,9,21,3,3,I,S[2]);cut(c,23,21,3,3,I,S[2]);
    star(c,18,13,2,I);break;
  }
  case 'tunnel':{
    c.circle(16,15,13,P[2]);c.box(3,15,27,12,P[3]);c.circle(16,15,10,S[2]);c.box(6,15,21,12,S[1]);
    c.circle(16,15,8,I[2]);c.box(8,15,17,11,I[2]);c.circle(16,16,7,S[0]);c.box(9,16,15,11,S[0]);
    oval(c,16,15,12,12,0,P[5],Math.PI,TAU);oval(c,16,15,9,9,0,G[3],Math.PI,TAU);
    for(const x of [3,25]){
      c.box(x,14,4,13,P[2]);c.box(x+1,15,1,11,P[5]);
      c.box(x-1,13,6,3,G[3]);c.box(x,14,4,1,G[5]);c.box(x+2,17,1,8,I[3]);
      c.box(x-1,25,6,3,S[3]);c.box(x,26,4,1,P[5]);
    }
    for(const k of [-1,1]){
      c.line(16+k,17,16+k*8,28,G[3]);c.line(16+k,17,16+k*6,28,P[4]);
    }
    for(let j=0;j<3;j++)c.line(14-j,20+j*3,18+j,20+j*3,I[3]);
    cut(c,16,6,4,5,I,G[3]);star(c,16,15,3,I);
    c.p(12,14,V[4]);c.p(20,19,I[3]);break;
  }
  case 'ephemeron':{
    watch(c,16,16,12,P,-.61);
    oval(c,16,16,16,7,-.49,G[3]);
    oval(c,16,16,15,5,.64,V[3],.28,3.5);
    oval(c,16,16,15,6,-.49,I[4],.45,2.84);
    c.circle(19,11,3,G[4]);c.circle(21,10,3,S[0]);
    c.line(16,16,12,9,P[6]);c.line(16,16,22,15,I[4]);
    cut(c,16,16,3,3,I,G[4]);star(c,9,18,2,G);star(c,24,6,3,I);
    c.p(16,23,P[6]);c.p(11,14,B[4]);c.p(17,8,P[5]);c.p(22,19,I[3]);break;
  }
  case 'conductor':{
    const a=duo(c,15.5);
    a.poly([[1,6],[6,9],[10,9],[14,13],[15,19],[10,22],[6,20],[10,18],[5,17],[3,13],[6,13],[2,10]],P[2],S[1]);
    a.line([[1,6],[6,9],[10,9],[14,13]],P[6]);a.line([[3,10],[7,13],[13,14]],G[4]);
    a.line([[4,14],[9,16],[13,16]],P[4]);a.line([[7,20],[12,18],[15,17]],P[5]);
    a.poly([[9,18],[14,17],[14,25],[10,27],[11,22],[8,23]],V[2]);
    a.line([[10,20],[13,20],[13,24],[10,27]],V[4]);
    c.line(15,6,16,26,G[3]);cut(c,16,15,7,10,G,G[2]);cut(c,16,15,5,8,V,ink);
    star(c,16,14,3,V);star(c,23,5,1,G);star(c,10,5,1,I);break;
  }
  case 'singularity':{
    c.circle(16,16,12,V[1]);c.circle(16,16,10,V[2]);c.circle(16,16,9,V[4]);
    c.circle(16,16,8,ink);c.circle(16,16,7,'040819');
    oval(c,16,16,15,6,-.46,P[3]);oval(c,16,16,15,5,-.46,V[4]);
    oval(c,16,16,15,4,-.46,I[5],0,3.25);
    c.circle(16,15,6,ink);c.circle(16,15,5,'030517');
    c.path([[6,23],[14,21],[23,17],[27,13]],G[5]);
    for(let i=0;i<4;i++){
      const [x,y]=point(16,16,13.5,(i+.54)*TAU/4);
      cut(c,x,y,3,4,i%2?V:I,G[3]);
    }
    star(c,11,10,2,I);star(c,21,21,1,V);break;
  }
  case 'midnight':{
    c.poly([[3,7],[25,3],[29,23],[6,26]],P[2]);
    c.poly([[2,6],[25,2],[28,21],[5,25]],P[5]);
    c.poly([[4,8],[23,4],[26,19],[6,23]],S[1],G[3]);
    c.line(6,10,11,9,P[4]);c.line(6,13,10,12,I[3]);
    c.path([[7,19],[10,19],[12,21]],G[3]);c.p(7,16,G[4]);
    c.poly([[16,20],[23,17],[27,28],[22,26],[20,29]],R[2],R[0]);
    c.line(19,21,21,27,R[3]);c.line(23,20,25,26,G[3]);
    watch(c,19,13,8,G,0);c.box(19,8,1,6,P[6]);c.line(19,12,19,14,I[4]);
    cut(c,21,21,4,4,R,G[3]);star(c,20,20,1,G);
    star(c,11,7,2,I);c.p(24,7,G[4]);break;
  }
  default:return false;
  }
  return true;
}

export function drawLine(id) {
  const c=new Canvas();
  assert.ok(dynamics(id,c)||current(id,c)||transit(id,c)||terminal(id,c),'Unknown line part '+id);
  return outline(c);
}
export function drawParts(here,ov,defs,proof=process.env.UT_PROOF) {
  const atlas=new Canvas(8*38+8,4*38+8);
  for(let row=0;row<atlas.h;row++)atlas.box(0,row,atlas.w,1,lerp('18284d','080e24',row/atlas.h));
  const mini=new Canvas(8*18,8*18);
  const distinct=new Set();
  for(let i=0;i<defs.length;i++) {
    const [id]=defs[i],sprite=drawLine(id);
    assert.ok(sprite.pixels.filter(Boolean).length>90&&sprite.pixels.some(p=>!p));
    assert.ok(sprite.pixels.every(p=>!p||/^[a-f0-9]{6}$/i.test(p)),id);
    distinct.add(sprite.pixels.join());
    const x=i%8*38+4,y=Math.floor(i/8)*38+4;
    oct(atlas,x,y,37,37,6,'19294b','344a72');
    atlas.stamp(sprite,x+2,y+2);
    for(let phase=0;phase<2;phase++){
      const u=i%8*18,v=Math.floor(i/8)*18+phase*72;
      mini.box(u,v,18,18,phase?'8b8b8b':'1a294b');
      for(let yy=0;yy<16;yy++)for(let xx=0;xx<16;xx++){
        const colour=sprite.get(2*xx+phase,2*yy+phase);
        if(colour)mini.p(u+1+xx,v+1+yy,colour);
      }
    }
    sprite.save(join(ov,'assets/kubejs/textures/item/line_'+id+'.png'));
  }
  assert.equal(distinct.size,31);
  for(const x of [3,atlas.w-4])for(const y of [3,atlas.h-4])star(atlas,x,y,3,G);
  const cx=288,cy=136;
  oval(atlas,cx,cy,13,13,0,S[3]);oval(atlas,cx,cy,15,6,-.54,G[3]);
  star(atlas,cx,cy,6,I);star(atlas,cx+8,cy-8,2,G);star(atlas,cx-9,cy+8,1,G);
  const page=new Canvas(atlas.w*4,atlas.h*4);page.stamp(atlas,0,0,4);
  page.save(join(here,'../../docs/line-parts.png'));
  if(proof) {
    page.save(join(proof,'line-parts.png'));
    const cmp=new Canvas(864,864);cmp.stamp(mini,0,0,6);cmp.save(join(proof,'line-small.png'));
  }
}
