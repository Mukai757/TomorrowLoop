/* Run with plain Node 18+ after build.py. Compares the offline HTML calculation engine against Python. */
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const read = file => fs.readFileSync(path.join(__dirname,file),'utf8');
const html = read('../始发站备料核算.html');
const model = JSON.parse(html.match(/\nconst DATA=(\{.*\});\r?\n/)[1]);
const source = read('estimate.js').trim();
assert.ok(html.includes(source));
assert.ok(html.includes(read('view.js').trim()));
const estimate = vm.runInNewContext(source+'\n;estimate');
const range = n => Array.from({length:n},(_,i)=>i);
const blank = {crew:1,frame:true,towers:[],orders:[],steps:range(6),press:0,void:false,fiber:false,loss:0,stock:{}};
const cases = [
 ['七站就绪',{}],['省料线路',{press:1}],['补建末两站',{towers:[5,6]}],
 ['全工程含推荐单',{towers:range(7),orders:model.suggest}]
];
const tsv=read('核算底表.tsv').trim().split(/\r?\n/).slice(1).map(x=>x.split('\t'));
let checked=0;
for(const [scenario,mods] of cases){
  const result = estimate(model,{...blank,...mods});
  const table=tsv.filter(x=>x[0]===scenario);
  assert.equal(table.length,Object.keys(result.demand).length);
  for(const [,k,name,n,count,left] of table){
    assert.equal(model.labels[k],name);
    assert.equal(result.demand[k],+n);
    assert.equal(result.batches[k]||0,+count);
    assert.equal(result.extra[k]||0,+left);
    checked++;
  }
}
const b=estimate(model,blank);
const governor='kubejs:mm_regulator';
const sizes=[106,160,192,274,232,435,485];
for(const [idx,tower] of model.towers.entries()){
  assert.equal(tower.parts[governor],1);
  assert.equal(Object.values(tower.parts).reduce((a,b)=>a+b,0),sizes[idx]);
}
for(let bits=0;bits<128;bits++){
  const towers=range(7).filter(i=>(bits>>i)&1);
  for(const crew of [1,2,64])for(const spare of [0,1,7]){
    const g=estimate(model,{...blank,crew,towers,stock:{[governor]:spare}});
    assert.equal(g.demand[governor]||0,towers.length);
    assert.equal(g.batches[governor]||0,Math.max(0,towers.length-spare));
  }
}
assert.equal(b.costs.fe,367367800);
assert.equal(b.costs.mb,938979264);
assert.equal(b.costs.mana,781200);
assert.equal(b.costs.ars,59500);
assert.equal(b.fees.fe,188400000);
assert.equal(b.fees.mb,457272000);
assert.equal(b.fees.s,216);
assert.equal(estimate(model,{...blank,stock:b.raw}).raw['ae2:singularity'],undefined);
assert.equal(Object.keys(estimate(model,{...blank,stock:b.demand}).raw).length,0);
assert.equal(estimate(model,{...blank,loss:3}).batches['underneathtime:void_pearl'],15);
assert.equal(estimate(model,{...blank,orders:model.suggest}).pay.punch,12);
assert.equal(estimate(model,{...blank,orders:model.suggest}).pay.seconds,176400);
assert.equal(estimate(model,{...blank,fiber:true}).costs.mana,755300);
assert.equal(estimate(model,{...blank,fiber:true}).costs.ars,70300);
assert.equal(estimate(model,{...blank,void:true}).demand['minecraft:nether_star'],2);
for(const crew of [1,2,4,64])for(const press of [0,1,2])for(const frame of [true,false]){
  const result=estimate(model,{...blank,crew,press,frame});
  assert.equal(result.demand['underneathtime:eternity'],crew+Number(frame));
  assert.equal(result.fees.fe,188400000*crew);
  assert.equal(result.demand['ae2:singularity'],2*crew);
  assert.equal(result.demand['botania:rune_water'],1);
  assert.ok(Object.values(result.raw).every(n=>Number.isSafeInteger(n)&&n>0));
}
console.log('Verified',checked,'bill-of-material rows and all route and stock checks.');
