const {chromium}=require('playwright'), {pathToFileURL,fileURLToPath}=require('url'), path=require('path'), fs=require('fs'), assert=require('assert').strict;
const out=path.resolve(process.argv[2]), env=path.resolve(process.argv[3]);
const link=f=>pathToFileURL(path.resolve(out,f)).href;
(async()=>{
 fs.mkdirSync(env,{recursive:true});
 const browser=await chromium.launch({...(process.env.UT_CHROMIUM ? {executablePath:process.env.UT_CHROMIUM} : {channel:'chrome'}),headless:true,args:['--disable-gpu','--disable-background-networking']});
 let bad=[],warn=[],local=0,probes=0,books=0;
 try{
   const c=await browser.newContext({offline:true, viewport:{width:1440,height:940}, deviceScaleFactor:1});
   await c.route(/https?:\/\//,route=>{bad.push(route.request().url().slice(0,170));return route.abort()});
   const t=await c.newPage();
   t.on('pageerror', e=>bad.push(e.stack.slice(0,200)));
   t.on('response',r=>{if(r.status()>=400)bad.push(r.url().slice(0,140))});
   t.on('requestfailed',r=>{if(r.failure().errorText!=='net::ERR_ABORTED')bad.push([r.url().slice(0,180),r.failure().errorText])});
   t.setDefaultTimeout(5000);
   async function size(label,w,h){
     await t.setViewportSize({width:w,height:h});
     await t.evaluate(async()=>{await document.fonts.ready; await new Promise(r=>requestAnimationFrame(r))});
     const issues=await t.evaluate(()=>({
       body:document.documentElement.scrollWidth, screen:innerWidth,
       images:[...document.images].filter(i=>i.complete&&!i.naturalWidth&&(i.getAttribute('src')||i.getClientRects().length)).map(x=>x.src.substring(0,85)),
       anchors:[...document.querySelectorAll('a')].filter(a=>a.href&&a.href.startsWith('file:')).map(a=>a.href)
     }));
     if(issues.body>issues.screen+2||issues.images.length)bad.push({w,label,overflow:issues.body-issues.screen,imgs:issues.images});
     for(let href of issues.anchors){local++;if(!fs.existsSync(fileURLToPath(href)))bad.push([label,href.slice(0,170)])}
     probes++;
     if([390,1440].includes(w))await t.screenshot({path:path.join(env,label+'-'+w+'.png')});
   }
   const files=['从这里开始.html','01 独立模组/使用说明.html','02 整合包/使用说明.html','03 挂机游戏/使用说明.html','02 整合包/本机服务端/使用说明.html'];
   for(let [i,name] of files.entries()){
      await t.goto(link(name)); await t.waitForLoadState('load');
      for(let w of [320,390,720,960,1200,1440])await size('guide'+i,w,Math.round(w>=950?895:820));
      if(i===0){
        assert.equal(await t.locator('.pass').count(),3);
        await t.locator('button.scene').click();
        await t.locator('#light[open] #big').waitFor();
        await t.evaluate(()=>document.getElementById('big').decode());
        assert(await t.locator('#big').evaluate(e=>e.naturalWidth>1000));
        await t.keyboard.press('Escape');
        for(let key of ['core','pack','game']){
          await t.locator('.pass[data-product="'+key+'"]').click();
          const file=await t.locator('#primary').getAttribute('href');
          assert(fs.existsSync(path.join(out,file)),file);
          if(key==='game')assert(file.endsWith('回声群岛.html'));
          else{
            await t.locator('#primary').click();
            await t.locator('#reader[open]').waitFor();
            assert((await t.locator('#path').textContent()).includes('.exe'));
            await t.screenshot({path:path.join(env,key+'-dialog.png')});
            await t.keyboard.press('Escape');
          }
        }
        const keys=await t.locator('template[data-text]').evaluateAll(nodes=>nodes.map(x=>x.dataset.text));
        assert.equal(keys.length,17);
        for(let key of keys){
          await t.evaluate(k=>read(k),key);
          let refs=await t.locator('#reader a').evaluateAll(nodes=>nodes.filter(n=>n.getAttribute('href')&&n.href.startsWith('file:')).map(x=>x.href));
          for(let addr of refs){local++;if(!fs.existsSync(fileURLToPath(addr)))bad.push([key,addr.slice(0,130)])}
          books++;
          await t.keyboard.press('Escape');
        }
      }
   }
   await t.goto(link('03 挂机游戏/时空编织者·回声群岛.html'));
   await t.waitForTimeout(400);
   for(let w of [390,1440])await size('idle',w,w===390?850:940);
   await t.keyboard.down('Space');await t.waitForTimeout(850);await t.keyboard.up('Space');
   console.log('game',await t.title(),(await t.locator('body').innerText()).slice(0,70).replace(/\s+/g,' '));
   console.log({probes,local,books,count:bad.length},JSON.stringify(bad.slice(0,6)));
   if(bad.length) process.exitCode=1;
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=2})
