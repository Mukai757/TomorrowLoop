/* Optional offline Playwright regression of the rendered station atlas. */
'use strict';
const {chromium}=require('playwright');
const path=require('node:path'),url=require('node:url'),fs=require('node:fs'),assert=require('node:assert/strict');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.CHROME||undefined,args:['--disable-background-networking','--no-first-run']});
 try{
 const p=await browser.newPage({viewport:{width:1366,height:900},locale:'zh-CN',offline:true});
 const errors=[];
 p.on('pageerror',e=>errors.push('page '+e.stack));
 p.on('request',r=>{if(!/^(file|data|blob):/.test(r.url()))errors.push('network '+r.url().slice(0,96))});
 p.on('console',msg=>{if(msg.type()==='error')errors.push('error '+msg.text().slice(0,150))});
 const click=css=>p.locator(css).first().click();
 const screen=width=>p.setViewportSize({width,height:880});
 const overflow=async(width,selector)=>{
  const bad=await p.evaluate(s=>[document.documentElement,...document.querySelectorAll(s)].filter(el=>el.clientWidth&&el.scrollWidth-el.clientWidth>3).map(el=>[el.tagName,el.className,el.scrollWidth-el.clientWidth]),selector);
  if(bad.length)errors.push('overflow '+width+' '+JSON.stringify(bad));
 };
 await p.goto(url.pathToFileURL(path.resolve(__dirname,'../guide/七座观测站.html')).href);
await p.waitForFunction(()=>Object.values(cache).every(x=>x.complete&&x.naturalWidth>0)&&hits.length>0);
const summary=await p.evaluate(()=>{
 let tally={stations:0,layers:0,blocks:0,recipes:0,materials:0},err=[];
 const check=(condition,tag)=>{if(!condition)err.push(tag)};
 const click=id=>document.getElementById(id).click();
 const children=id=>document.getElementById(id).children;
 for(const tab of children('stations')){
  tab.click();tally.stations++;
  const h=s.dims[1];check(s.levels.length===h,'height');
  check(s.quantity===blocks.length,'quantity');tally.blocks+=blocks.length;
  check(h===Number(choice.max),'range');
  check($('name').textContent===s.title,'header');
  check(!solo&&!mode&&!focus&&y===h-1,'defaults');
  for(let j=0;j<h;j++){
   choice.value=j+1;choice.dispatchEvent(new Event('input'));
   check(y===j,'level input');tally.layers++;
   const count=blocks.filter(b=>b.y===j).length;
   check($('floorBlock').textContent===count+' 块','floor');
   check([...children('parts')].reduce((n,b)=>n+Number(b.lastChild.textContent.slice(2)),0)===count,'floor count');
   check([...children('parts')].reduce((n,b)=>n+Number(b.querySelector('.total').textContent),0)===blocks.length,'stock count');
  }
  for(const c of Object.keys(s.codes)){
   const btn=[...children('parts')].find(b=>b.dataset.key===c);
   check(!!btn.querySelector('img')&&!!sources[s.codes[c].id],'texture');btn.click();
   check(focus===c&&!$('track').hidden,'focus');click('track');
   check(solo&&blocks.some(b=>b.c===c&&b.y===y),'locator');
   click('clear');tally.materials++;
  }
  click('whole');check(!solo&&y===h-1,'whole');
  click('prev');check(y===h-2,'prev');click('next');check(y===h-1,'next');
  for(const [idx,b] of [...children('modes')].entries()){
   b.click();check(idx===mode,'mode');check($('ports').textContent.includes(energyGrade()),'feed');
   check($('parts').textContent.includes(modeNames[idx]),'regulator');
   check(children('table').length===7,'table');
   [...children('table')].forEach((card,k)=>{
    const row=s.recipes[k],coef=[1,.5,3][idx],t=row.t*[1,1.25,.5][idx];
    const cell=[...card.querySelectorAll('.metrics span')].map(e=>e.textContent).slice(-3);
    check([fmt(row.fe*coef)+' FE/t',fmt(t/20)+' 秒',fmt(t*row.fe*coef)+' FE'].every((x,n)=>x===cell[n]),'cost '+row.id);
    if(!idx)tally.recipes++;
   });
  }
 }
 return {tally,err};
});
assert.deepEqual(summary.err,[]);assert.deepEqual(summary.tally,{stations:7,layers:63,blocks:1884,recipes:49,materials:118});
console.log(summary.tally);
const fit=['.tabs button','.tracking','.controls','.part','.part .total','.filters button','.port','.recipe','.station','.note','.spread'].join(',');
for(const w of [320,355,375,425,460,480,552,610,729,771,850,857,920,1041,1201,1250,1366,1680]){
 await screen(w);
 await overflow(w,fit);
 const ok=await p.evaluate(()=>{const area=$('parts').getBoundingClientRect();return area.height>=135&&area.width>=270});
 if(!ok)errors.push('material viewport '+w);
}
await click('#stations button:first-child');
await p.waitForFunction(()=>!scheduled&&s.key==='rain'&&hits.length>0);const app=await p.locator('#preview').boundingBox();
const selected=await p.evaluate(()=>{const {v,c}=hits.at(-1);return {x:(v[0][0]+v[2][0])/2,y:(v[0][1]+v[2][1])/2,c}});
await p.mouse.click(app.x+selected.x,app.y+selected.y);
assert.equal(await p.evaluate(()=>focus),selected.c);
await click('#home');
await p.locator('#preview').press('ArrowDown');assert.equal(await p.evaluate(()=>y),5);
await click('#solo');assert.equal(await p.evaluate(()=>solo),true);
await click('#whole');await click('#turnRight');assert.ok(await p.evaluate(()=>angle>0));
await click('#turnLeft');assert.ok(await p.evaluate(()=>angle<0));
const pending=p.waitForEvent('download');await click('#export');const download=await pending;
assert.equal(download.suggestedFilename(),'雨滴蒸馏塔-备料单.txt');
const stock=fs.readFileSync(await download.path(),'utf8');assert.ok(stock.includes('kubejs:mm_porcelain'));assert.ok(stock.includes('恒速摆轮'));
console.log('PASS three energy modes, 18 viewport sizes, material selection, rotation and export')
 assert.deepEqual(errors,[]);
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

