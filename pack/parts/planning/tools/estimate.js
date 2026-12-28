/* Deterministic, local bill of materials. No player data is read. */
function estimate(model,state) {
  const pick={},power={fe:0,mb:0,s:0},fee={fe:0,mb:0,ticks:0,water:0,seconds:0,mana:0,ars:0};
  const pay={seconds:0,punch:0,station:[0,0,0]},rows={},sources={},crew=state.crew;
  const num=(v)=>Number.isSafeInteger(v)&&v>0?v:0;
  function add(items,count,src){
    for(const [k,x] of Object.entries(items)){
      pick[k]=(pick[k]||0)+x*count;
      if(!sources[k])sources[k]=[];
      sources[k].push([src,x*count]);
    }
  }
  if (state.frame)add(model.frame,1,'始发站');
  for(const i of state.towers)add(model.towers[i].parts,1,model.towers[i].name);
  for(const i of state.steps){
    const phase=model.phases[i];
    add({[phase.item]:1},crew,'第 '+(i+1)+' 段');
    for(const key in power)power[key]+=phase[key]*crew;
  }
  for(const i of state.orders){
    const j=model.orders[i],city=Math.floor(i/8);
    add(j.parts,crew,j.title);
    pay.seconds+=crew*j.seconds;
    pay.punch+=crew*(city+1);
    pay.station[city]++;
  }
  const base={...pick};
  const losses=num(state.loss);
  const needs=Object.create(null),raw={},counts={},extra={};
  for(const key of model.order){
    let n=pick[key]||0, loan=key==='botania:rune_water';
    if(loan&&n>0)n=1;
    if(n>0)needs[key]=n;
    const have=num(state.stock[key]);
    const used=Math.min(n,have),gap=n-used;
    const alt=(state.void&&key==='underneathtime:eternity')||(state.fiber&&key==='kubejs:astral_dawn_thread')||
      (state.press>=1&&['ae2:cell_component_4k','ae2:cell_component_16k'].includes(key))||
      (state.press>=2&&key==='ae2:cell_component_64k');
    const r=alt?model.tabs[key][0]:model.recipes[key];
    const row={key,n,have,used,gap,r,loan,inc:sources[key]||[],batches:0,left:0,failure:0};
    if(n>0||have>0)rows[key]=row;
    if(!gap)continue;
    if(!r){raw[key]=gap;continue;}
    const good=Math.ceil(gap/r.n);
    row.failure=key==='underneathtime:void_pearl'?losses:0;
    row.batches=good+row.failure;
    counts[key]=row.batches;
    row.left=good*r.n-gap;
    if(row.left)extra[key]=row.left;
    add(r.parts,row.batches,model.labels[key]);
    for(const k of Object.keys(fee))fee[k]+=(r[k]||0)*row.batches;
  }
  return {base,demand:needs,batches:counts,extra,raw,fees:power,costs:fee,pay,rows};
}
