const $=s=>document.getElementById(s);
const nf=n=>Math.round(n).toLocaleString('en-US');
const f=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[c]);
const ids=(n)=>Array.from({length:n},(_,i)=>i);
const N=k=>DATA.labels[k]||k;
// Original artwork for the four local systems. Other mods use small category
// engravings in the handbook, without fetching anything from a player profile.
const marks=[
 [/^port:energy|^.*energy_cell|^.*rf_coil/,'#946120','M14 2 5 14H11L10 22 19 10H13Z'],
 [/^port:fluid|bucket|rune_water/,'#27739d','M12 2Q5 11 5 15A7 7 0 0 0 19 15Q19 11 12 2ZM8 14Q7 17 11 18'],
 [/^port:item|controller|hopper|chest|machine_frame|mechanism/,'#506390','M3 5H21V20H3ZM6 9H18M7 12V17H17V12Z'],
 [/ingot|plate|alloy|brick$|itemmodularium/,'#8e623a','M2 13 9 5 20 5 14 13ZM2 13 3 18 14 18 14 13M14 18 22 10 20 5'],
 [/gear|clock|compass|bearing/,'#8e623a','M12 4A8 8 0 1 1 11.9 4ZM12 7 14 12 12 17 10 12ZM12 1V4M12 20V23M1 12H4M20 12H23'],
 [/glass|ice$/,'#267497','M4 3H19V21H4ZM7 11 12 6M7 16 16 7M12 17 16 13'],
 [/thread|string|cable|fiber|rod/,'#4b608c','M7 4H17V20H7ZM4 3H20M4 21H20M7 11 17 6M7 16 17 11M17 16 21 13'],
 [/powder|dust|redstone$|nugget|dye|meal|sand$|charcoal|ink_sac/,'#8b5e69','M2 19 9 9 14 8 22 19ZM14 14 17 18M11 4V5M19 9V10M4 10V11'],
 [/pearl|singularity|clay_ball/,'#614f90','M12 4A8 8 0 1 0 12.1 4ZM7 11Q8 7 12 7M2 17 22 8'],
 [/cell_component|processor|circuit|silicon|repeater|quantum_ring/,'#305f83','M5 5H19V19H5ZM9 9H15V15H9ZM2 9H5M2 15H5M19 9H22M19 15H22M9 2V5M15 2V5M9 19V22M15 19V22'],
 [/crystal|diamond|shard|quartz|gem|star|essence|prismarine|core/,'#684da5','M12 2 20 10 12 22 4 10ZM12 2V22M4 10 12 13 20 10'],
 [/wheat|sugar_cane|honeycomb|pie|rice|mushroom|carrot|seeds|fruit|berries|bread|magebloom/,'#437051','M12 21V10M12 12Q4 12 3 5 12 5 12 12M12 18Q21 17 21 9 12 10 12 18M12 9Q12 4 17 2 18 7 12 9'],
 [/book|paper|rune/,'#5c517a','M11 21Q9 17 3 18V4Q9 4 11 7ZM13 21Q15 17 21 18V4Q15 4 13 7Z'],
 [/track|rail$/,'#475778','M10 2 6 22M14 2 18 22M6 5H18M5 10H19M4 15H20M3 20H21'],
 [/.*/,'#445f8b','M3 7 12 2 21 7 21 17 12 22 3 17ZM3 7 12 12 21 7M12 12V22']
];
function icon(k){
 if(ICONS[k])return '<img class=piece alt="" src="'+ICONS[k]+'">';
 const [,ink,path]=marks.find(([r])=>r.test(k));
 return '<svg aria-hidden="true" viewBox="0 0 24 24" stroke="'+ink+'" stroke-width="1.55" fill="none" class="piece stamp" stroke-linecap="round" stroke-linejoin="round"><path d="'+path+'"/></svg>';
}
const towers=['rain','tide','loom','archive','binary','horizon','meridian'];
const desc=arr=>Object.entries(arr).map(([k,n])=>f(N(k))+' ×'+nf(n)).join('、');
const checked=b=>b?' checked':'';
const num=(v,max,min=0)=>Math.max(min,Math.min(max,Math.floor(Number(v)||0)));
const parse=(e,hi,lo)=>num(e.value,hi,lo);
const maxStock=99999999;
const tabs=['外采与采集','加工队列','装配材料','已有库存','全部物资'];
const cities=['时砂矿港','白陶城','四相环城'];
const units={fe:'FE',mb:'mB 时流',ticks:'tick',water:'mB 水',seconds:'秒仪式费',mana:'魔力',ars:'魔源'};
const pp=s=>Object.entries(s).filter(([,q])=>q>0).map(([k,v])=>nf(v)+' '+units[k]).join(' · ');
let st={crew:1,frame:true,steps:ids(6),orders:[],towers:[],press:0,void:false,fiber:false,loss:0,stock:{}};
let bill,screen=0,expanded='',rendered=[];
function notify(text){$('status').textContent=text;}
function selectTab(i){
  screen=i;
  expanded='';
  $('tabs').innerHTML=tabs.map((x,j)=>'<button data-tab="'+j+'" aria-pressed="'+(j===i)+'" class="'+(j===i?'chosen':'')+'">'+x+'</button>').join('');
  items();
}
function options(){
  for (const [k,n] of [['all',6],['none',0]]) {
    const on=st.steps.length===n;
    $(k).classList.toggle('chosen',on);$(k).setAttribute('aria-pressed',String(on));
  }
  for(let k of ['crew','press','loss'])$(k).value=st[k];
  $('frame').checked=st.frame;
  for(let k of ['void','fiber'])$(k).value=st[k]?'1':'0';
  $('route').innerHTML=DATA.phases.map((q,i)=>{
    let title=N(q.item).split('·').pop(),on=st.steps.includes(i);
    return '<button class="stop '+(on?'on ':'')+(i===Math.min(...st.steps)?'active':'')+'" data-phase="'+i+'" aria-pressed="'+on+'" title="'+f(q.title)+'，'+nf(q.mb)+' mB">'+
      '<span class=tag><span>0'+(i+1)+'</span><span>'+(on?'备料':'略过')+'</span></span>'+icon(q.item)+'<b>'+f(title)+'</b><small>'+q.fe/1000000+' M FE · '+q.s+' s</small></button>';
  }).join('');
  $('towers').innerHTML=DATA.towers.map((x,i)=>'<label><input type=checkbox data-fam="towers" value="'+i+'"'+checked(st.towers.includes(i))+'>'+icon('kubejs:mm_'+towers[i]+'_lamp')+f(x.name)+' <span class=hint>× '+nf(Object.values(x.parts).reduce((n,k)=>n+k,0))+' 格</span></label>').join('');
  $('orders').innerHTML=cities.map((city,i)=>{
    return '<div class=group><h3><i class="folio '+['port','bridge','orbit'][i]+'"></i>'+city+'</h3>'+DATA.orders.slice(i*8,(i+1)*8).map((x,j)=>{
      const m=i*8+j;
      return '<label><input type=checkbox data-fam="orders" value="'+m+'"'+checked(st.orders.includes(m))+'><span>'+f(x.title)+'<small>'+desc(x.parts)+'</small></span></label>';
    }).join('')+'</div>';
  }).join('');
  refresh();
}
function card(title,n,unit,tail){return '<div class="card count"><b>'+title+'</b><strong>'+nf(n)+' '+unit+'</strong><small>'+tail+'</small></div>';}
function refresh(){
  bill=estimate(DATA,st);
  const {fees:a,costs:b,pay:c,demand,raw}=bill;
  $('configSummary').textContent=(st.towers.length?'补建 '+st.towers.length+' 座':'工坊已齐')+'　·　'+$('press').selectedOptions[0].textContent;
  $('orderSummary').textContent=st.orders.length?'本次各城 '+c.station.join(' / ')+' 份　·　全队 '+nf(c.punch)+' 联运戳，'+nf(c.seconds)+' 秒':'已备站印，货单另算';
  $('counts').innerHTML=card('控制器用电',a.fe,'FE','另需加工电力 '+nf(b.fe)+' FE')+
   card('控制器时流',a.mb,'mB','另需加工时流 '+nf(b.mb)+' mB')+
   card('植物魔法',b.mana,'魔力','新生魔艺 '+nf(b.ars)+' 魔源')+
   card('装配净时长',a.s,'秒','仪式费 '+nf(b.seconds)+' 秒 · 工艺水 '+nf(b.water)+' mB');
  const singularities=raw['ae2:singularity']||0;
  const hints=[];
  if(st.towers.length)hints.push('补建 '+st.towers.length+' 站共需恒速摆轮 '+st.towers.length+' 枚，扣除在库后还缺 '+(bill.rows['kubejs:mm_regulator']?.gap||0)+' 枚。');
  if(singularities)hints.push('待制奇点 '+nf(singularities)+' 个，按物品路线另投 '+nf(256000*singularities)+' 件。可临时借用 64k 组件，完成后取回。');
  if((raw['utline:punch']||0)>0)hints.push('铁木锭路线需联运戳 '+nf(raw['utline:punch'])+' 枚，货单奖励在领取后填入库存。');
  if(bill.batches['underneathtime:void_pearl'])hints.push('悖论炉虚空珠已预留 '+st.loss+' 炉失败。');
  if(a.fe>120000000||a.mb>400000000)hints.push('站台需分段补给，容量 120 M FE 和 400 M mB。');
  $('note').textContent=hints.join(' ')||'点击材料查看用途。单人只装配当前段时，可先点「只算设施」，再单独勾选该段。';
  items();
}
function external(k){
  if(k==='ae2:singularity')return '物质聚合器';
  if(k==='utline:punch')return '三城货单';
  if(k.startsWith('kubejs:astral'))return '星圃收成';
  const ns=k.split(':')[0];
  return ({minecraft:'原版',ae2:'AE2',thermal:'热力系列',create:'机械动力',immersiveengineering:'沉浸工程',ars_nouveau:'新生魔艺',botania:'植物魔法',twilightforest:'暮色森林',mekanism:'通用机械',farmersdelight:'农夫乐事'})[ns]||ns;
}
function details(row){
  const {r,inc,key,loan,batches}=row;
  const links=inc.map(([source,v])=>'<span class=fragment>'+f(source)+' ×'+nf(v)+'</span>').join('');
  let text='';
  if(!r){
    text='按成品备货，具体来源可查 JEI。';
    if(key==='ae2:singularity')text='物质聚合器选奇点，放入 64k ME 存储组件。每个奇点需要 256,000 件废料，或以 125 mB 折算一件。组件可取回。';
    if(key==='utline:punch')text='三城货单已获得的联运戳可以填入库存。在时刻表交货，按城市每单至少获得 1、2、3 枚。';
    if(key.startsWith('kubejs:astral'))text='请留种再加工。月晷稻穗和晨露花均能在砧板上切制。';
  }else{
    const rate=pp(Object.fromEntries(Object.keys(units).map(i=>[i,r[i]||0])));
    const part=Object.fromEntries(Object.entries(r.parts).map(([k,v])=>[k,k==='botania:rune_water'?1:v*batches]));
    text='<b>每批产 '+nf(r.n)+' 件</b>　'+desc(r.parts)+(rate?'<br>'+rate:'')+
      (batches?'<br><b>共投料</b>　'+desc(part):'')+
      (row.failure?'<br>其中已含 '+row.failure+' 炉失败备份。':'')+
      (key==='kubejs:astral_tide_rune'?'<br>取回每次掉落的水之符文可重复使用。':'')+
      (loan?'<br>祭坛循环使用一枚，其余库存可留作备用。':'')+
      '<span class=ident>'+f(r.source)+'</span>';
  }
  return '<div class=full><div>'+text+'</div><div><b>材料去向</b><br>'+(links||'当前选项下暂时没有用途。')+'</div></div>';
}
function items(){
  if(!bill)return;
  const q=$('query').value.trim().toLowerCase(),gaps=$('gaps').checked;
  let keys=(screen===1?[...DATA.order].reverse():DATA.order).filter(k=>{
    const row=bill.rows[k];
    if(!row||(!row.n&&!row.have))return false;
    if(gaps&&!row.gap)return false;
    if(screen===0&&(row.r||!row.n))return false;
    if(screen===1&&(!row.r||!row.n))return false;
    if(screen===2&&!(k in bill.base))return false;
    if(screen===3&&!row.have)return false;
    const line=[N(k),k,row.r?row.r.label:external(k),row.r?row.r.source:''].join(' ').toLowerCase();
    return q.split(/\s+/).every(w=>line.includes(w));
  });
  if(screen===0)keys.sort((a,b)=>bill.rows[b].gap-bill.rows[a].gap||N(a).localeCompare(N(b),'zh'));
  if(screen===2)keys.sort((a,b)=>Object.keys(bill.base).indexOf(a)-Object.keys(bill.base).indexOf(b));
  rendered=keys;
  const tips=['按缺口从多到少排。先做奇点，并留足组件。','按依赖先后排，优先完成上方工序。已扣除中间件库存。','只列所选装配、建筑和货单直接用到的品种，数量含上游共同消耗。','将数量改成 0 即可从库存移除。','含中间产物，各行不能相加当作净消耗。'];
  $('report').textContent=keys.length+' 种 · 尚缺 '+keys.filter(k=>bill.rows[k].gap).length+' 种　'+tips[screen];
  const digit=(v,c,t)=>'<span data-title="'+t+'" class="num '+(v?c:'dim')+'">'+(v?nf(v):'–')+'</span>';
  $('list').innerHTML=keys.map(k=>{
    const row=bill.rows[k],r=row.r,open=k===expanded;
    return '<div class="row'+(open?' expanded':'')+'"><div class=head><button class=name data-item="'+f(k)+'" aria-expanded="'+open+'"><span class=arrow>'+(open?'▼':'▶')+'</span>'+icon(k)+'<span>'+f(N(k))+'</span></button>'+
      '<span class=ident>'+f(k.startsWith('port:')?r.source:k)+'</span></div>'+
      '<span class="src '+(r?'':'strong')+'">'+f(r?r.label:external(k))+'</span>'+
      digit(row.n,'','需用')+'<label class=inventory><span>在库</span><input aria-label="'+f(N(k))+'库存" title="在库数量" type=number inputmode=numeric min=0 max='+maxStock+' data-stock="'+f(k)+'" value="'+row.have+'"></label>'+
      digit(row.gap,'gap','缺口')+digit(row.batches,'','批数')+digit(row.left,'left','余料')+(open?details(row):'')+'</div>';
  }).join('')||'<div class=empty>此处暂时没有项目。切换筛选或勾选需要的阶段。</div>';
}
function validState(o){
  if(!o||o.v!==1||!o.st||typeof o.st.stock!=='object'||!o.st.stock)throw Error('格式不对');
  let a=o.st;
  const array=(v,l)=>{
    if(!Array.isArray(v)||v.some(i=>!Number.isInteger(i)||i<0||i>=l))throw Error('清单超出范围');
    return [...new Set(v)].sort((x,y)=>x-y);
  };
  const stock={};
  for(const key of DATA.order)if(num(a.stock[key],maxStock))stock[key]=num(a.stock[key],maxStock);
  return {crew:num(a.crew,64,1),frame:!!a.frame,orders:array(a.orders,24),steps:array(a.steps,6),towers:array(a.towers,7),
      press:num(a.press,2),void:!!a.void,fiber:!!a.fiber,loss:num(a.loss,999),stock};
}
function download(name,type,text){
  const u=URL.createObjectURL(new Blob([text],{type}));
  const a=document.createElement('a'); a.href=u; a.download=name; document.body.appendChild(a); a.click();a.remove();
  setTimeout(()=>URL.revokeObjectURL(u),1000);
}
$('save').onclick=()=>download('始发站进度.json','application/json',JSON.stringify({v:1,st},null,2));
$('upload').onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();$('load').click();}};
$('load').onchange=async(e)=>{
  try{
    const file=e.target.files[0];
    if(!file)return;
    if(file.size>200000)throw Error('文件太大');
    st=validState(JSON.parse((await file.text()).replace(/^\uFEFF/,'')));
    expanded='';$('query').value='';$('gaps').checked=false;options();selectTab(0);notify('已读入本地进度。');
  }catch(err){notify('无法读取，请选择由本工具保存的 JSON 进度。');}
  finally{e.target.value='';}
};
$('csv').onclick=()=>{
  const lines=[['类别','物资','物品 ID 或仓体配方','工序','需用','库存','缺口','批数','余料','每批投入','配方或来源']];
  for(const k of [...DATA.order].reverse()){
    const x=bill.rows[k];if(!x)continue;
    const r=x.r;
    lines.push([r?'加工':'外采',N(k),k.startsWith('port:')?r.source:k,r?r.label:external(k),x.n,x.have,x.gap,x.batches,x.left,
      r?Object.entries(r.parts).map(([key,v])=>N(key)+' ×'+v).join('、'):'',r?r.source:'']);
  }
  const esc=v=>'"'+String(v).replace(/"/g,'""')+'"';
  download('始发站全量清单.csv','text/csv;charset=utf-8','\uFEFF'+lines.map(x=>x.map(esc).join(',')).join('\r\n'));
};
$('reset').onclick=()=>{if(!Object.keys(st.stock).length||confirm('清空本页手录的库存数量？已保存的进度文件不会改变。')){st.stock={};refresh();}};
function swap(a,i){return a.includes(i)?a.filter(x=>x!==i):a.concat(i).sort((x,y)=>x-y);}
$('all').onclick=()=>{st.steps=ids(6);options();};
$('none').onclick=()=>{st.steps=[];options();};
$('known').onclick=()=>{st.towers=[];options();};
$('late').onclick=()=>{st.towers=[5,6];options();};
$('every').onclick=()=>{st.towers=ids(7);options();};
$('ordersNone').onclick=()=>{st.orders=[];options();};
$('ordersDefault').onclick=()=>{st.orders=[...DATA.suggest];options();};
$('route').onclick=e=>{
  const b=e.target.closest('[data-phase]');if(!b)return;
  const key=Number(b.dataset.phase);
  st.steps=swap(st.steps,key);options();
  $('route').children[key].focus({preventScroll:true});
};
$('tabs').onclick=e=>{if(e.target.dataset.tab!==undefined)selectTab(+e.target.dataset.tab);};
$('query').oninput=items;
$('gaps').onchange=items;
$('list').onclick=e=>{
  const target=e.target.closest('[data-item]');if(!target)return;
  const k=target.dataset.item;
  expanded=k===expanded?'':k;
  items();
  const replacement=Array.from(document.querySelectorAll('[data-item]')).find(x=>x.dataset.item===k);
  if(replacement)replacement.focus({preventScroll:true});
};
document.addEventListener('change',e=>{
  const t=e.target,k=t.dataset.stock,fam=t.dataset.fam;
  if(k){
    const v=parse(t,maxStock,0);
    if(v)st.stock[k]=v;else delete st.stock[k];
    refresh();
  }else if(fam){
    st[fam]=swap(st[fam],+t.value);
    refresh();
  }else if(['crew','loss','press','void','fiber','frame'].includes(t.id)){
    st.crew=parse($('crew'),64,1);st.frame=$('frame').checked;
    st.loss=parse($('loss'),999,0);st.press=+$('press').value;
    st.fiber=!!+$('fiber').value;st.void=!!+$('void').value;
    $('crew').value=st.crew;$('loss').value=st.loss;refresh();
  }
});
document.addEventListener('keydown',e=>{if(e.key==='Enter'&&e.target.type==='number')e.target.blur();});
options();selectTab(0);
