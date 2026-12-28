/* Optional offline Playwright regression of the illustrated station planner. */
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
 await p.goto(url.pathToFileURL(path.resolve(__dirname,'../始发站备料核算.html')).href);

await p.waitForFunction(()=>Object.keys(ICONS).length===98&&document.querySelectorAll('[data-stock]').length>0);
const setNum=async(css,v)=>{await p.locator(css).fill(String(v));await p.locator(css).press('Enter')};
assert.equal(await p.evaluate(()=>bill.fees.fe),188400000);
for(let i=0;i<6;i++){
 await click('[data-phase="'+i+'"]');
 assert.equal(await p.evaluate(()=>st.steps.length),5);
 await click('[data-phase="'+i+'"]');
}
await click('#none');assert.equal(await p.evaluate(()=>bill.fees.fe),0);
await click('#all');await setNum('#crew',2);
assert.equal(await p.evaluate(()=>bill.fees.fe),376800000);
await click('summary');await click('#late');await click('#tabs button:nth-child(3)');
await p.fill('#query','恒速摆轮');assert.equal(await p.locator('[data-stock]').count(),1);
const wheel='[data-stock="kubejs:mm_regulator"]';
assert.equal(await p.evaluate(()=>bill.rows['kubejs:mm_regulator'].gap),2);
await setNum(wheel,1);assert.equal(await p.evaluate(()=>bill.rows['kubejs:mm_regulator'].gap),1);
await click('[data-item]');assert.ok((await p.locator('.full').textContent()).includes('叠片铜柱'));
await p.fill('#query','');await click('#gaps');await click('#gaps');
await click('details.config:last-of-type summary');await click('#ordersDefault');
assert.equal(await p.evaluate(()=>bill.pay.punch),24);
await p.selectOption('#press','2');await p.selectOption('#void','1');await p.selectOption('#fiber','1');
await setNum('#loss',4);
const expected=await p.evaluate(()=>st);
const exportAs=async(css,name)=>{
 const pending=p.waitForEvent('download');await click(css);const d=await pending;
 assert.equal(d.suggestedFilename(),name);
 return fs.readFileSync(await d.path());
};
const data=await exportAs('#save','始发站进度.json');
const csv=await exportAs('#csv','始发站全量清单.csv');
assert.ok(csv.toString().includes('kubejs:mm_regulator'));assert.ok(csv.length>7000);
await click('#known');await click('#ordersNone');
assert.equal(await p.evaluate(()=>bill.pay.punch),0);
await p.setInputFiles('#load',{name:'ledger.json',mimeType:'application/json',buffer:data});
await p.waitForFunction(()=>document.getElementById('status').textContent.includes('已读入'));
assert.deepEqual(await p.evaluate(()=>st),expected);
await p.setInputFiles('#load',{name:'invalid.json',mimeType:'application/json',buffer:Buffer.from('{"v":3}')});
await p.waitForFunction(()=>document.getElementById('status').textContent.includes('无法读取'));
assert.deepEqual(await p.evaluate(()=>st),expected);
await click('#every');await setNum('#crew',64);
await p.evaluate(()=>{for(const el of document.querySelectorAll('[data-fam=orders]'))if(!el.checked)el.click()});
await click('#tabs button:nth-child(5)');
await click('[data-item]');
// Diamonds between route stops overlap their buttons by design. Check the contents and entire route.
const inner='.tabs button,.head,.count,.num,.row,.route,.stop>span,.stop>b,.stop>small,.full,.group label,summary,.bar,.tools,nav';
const sizes=[320,360,375,405,445,452,560,650,740,750,770,815,910,956,1024,1127,1280,1366,1530,1680];
for(const w of sizes){
 await screen(w);await overflow(w,inner);
}
await screen(375);
await click('#tabs button:nth-child(4)');await p.waitForSelector(wheel);
await setNum(wheel,7);
assert.equal(await p.evaluate(()=>bill.rows['kubejs:mm_regulator'].gap),0);
await click('#tabs button:nth-child(5)');await p.fill('#query','kubejs:mm_regulator');
await click('#gaps');assert.equal(await p.locator('.row').count(),0);
await click('#gaps');await p.fill('#query','');
p.once('dialog',d=>d.accept());await click('#reset');
assert.equal(await p.evaluate(()=>Object.keys(st.stock).length),0);
await p.waitForFunction(()=>Array.from(document.images).every(x=>x.complete&&x.naturalWidth>0));
console.log('PASS six assembly phases, three cities, 24 jobs, governor reuse, JSON, CSV and',sizes.length,'viewport widths');
 assert.deepEqual(errors,[]);
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

