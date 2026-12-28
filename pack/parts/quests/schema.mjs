import { createHash } from 'node:crypto';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { resolve, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import assert from 'node:assert/strict';

export const here = fileURLToPath(new URL('.', import.meta.url));
export const out = join(here, 'overrides/config/ftbquests/quests');
export const assets = join(here, 'overrides/kubejs/assets/underneathtime/textures/quests');
export const extraData = join(here,'overrides/kubejs/data/underneathtime/advancements/line');
export const hidden = new Map();
export const resources = resolve(here, '../../../mod/src/main/resources');
export const chronicle = readFileSync(join(resources, 'underneathtime/chronicle.txt'),'utf8')
  .split(/\r?\n/).filter(line => line && !line.startsWith('#'))
  .map(line => {
    const [chapter,flag,icon,title,hint,time,item,count] = line.split('|');
    assert(/^\d+$/.test(time)&&/^[1-9]\d*$/.test(count),'Invalid story reward '+flag);
    return {chapter,flag,icon,title,hint,credit:+time,item,count:+count};
  });
export const groups = {
  main: '&6明日环线 &r· 主线',
  industry: '&b发条车间 &r· 工业',
  arcana: '&d星光书房 &r· 魔法',
  gear: '&e时序刻盘 &r· 装备',
  explore: '&a未标地点 &r· 探索',
  life: '&2列车沿途 &r· 生活',
  legacy: '&3旧日底片 &r· 回忆'
};
const SHAPES = new Set('circle square rsquare diamond heart pentagon hexagon octagon gear'.split(' '));
const KEY = /^[a-z][a-z0-9_]*$/;
const ID = /^[a-z0-9_.-]+:[a-z0-9/_.-]+$/;
const registered = new Set(readdirSync(join(resources,'assets/underneathtime/models/item'))
  .filter(f => f.endsWith('.json') && !f.endsWith('_active.json')).map(f=>'underneathtime:'+f.slice(0,-5)));
const marks = new Map();
const refs = {};
const warnings = [];
let version = 1;

export function uid(key) {
  // FTB Quests expects a positive signed Java long, rendered as a fixed-width hex string.
  const hex = createHash('sha256').update('utline-v1/'+key).digest('hex').slice(0,16);
  const id = (BigInt('0x'+hex) & 0x7fffffffffffffffn).toString(16).toUpperCase().padStart(16,'0');
  assert(id!=='0000000000000000' && (!marks.has(id) || marks.get(id)===key), 'ID collision at '+key);
  marks.set(id,key);
  return id;
}
function txt(s,at) {
  assert(typeof s==='string' && s.trim().length>0 && !/[\x00-\x1f]/.test(s) && !/\ufffd/.test(s),'Bad text '+at);
  return s;
}
function fields(obj,allowed,at) {
  assert(obj && typeof obj==='object' && !Array.isArray(obj),'Object required '+at);
  for(const k of Object.keys(obj)) assert(allowed.includes(k),'Unknown field "'+k+'" at '+at);
}
function lines(data,at) {
  const a = Array.isArray(data) ? data : [data];
  assert(a.length && a.some(s=>typeof s==='string' && s.trim()), 'No text '+at);
  return a.map(t=>t===''?'':txt(t,at));
}
function positive(n,at,max=2147483647) {
  assert(Number.isSafeInteger(n)&&n>0&&n<=max, 'Invalid amount '+at+' = '+n);
  return n;
}
function ref(raw,kind,at) {
  txt(raw,at);
  const id = raw.includes(':') ? raw : 'underneathtime:'+raw;
  assert(ID.test(id) && !id.includes('..') && !id.includes(':/'), 'Bad identifier '+at+' = '+id);
  if(id.startsWith('underneathtime:')) {
    if(kind==='item') assert(registered.has(id),'Not a core item '+at+' = '+id);
    if(kind==='advancement'||kind==='dimension') {
      const target = join(resources,'data/underneathtime',kind==='dimension'?'dimension':'advancements',id.split(':')[1]+'.json');
      const path = id.split(':')[1];
      const extra = kind==='advancement' && (path.startsWith('line/') && hidden.has(path.slice(5))
        || readdirSync(resolve(here,'..')).some(part=>part!=='quests' &&
          existsSync(resolve(here,'..',part,'overrides/kubejs/data/underneathtime/advancements',path+'.json'))));
      assert(existsSync(target) || extra,'Missing '+kind+' '+id+' at '+at);
    }
  }
  const where = ((refs[kind]??={})[id]??=[]);
  if(!where.includes(at)) where.push(at);
  return id;
}

class NbtLiteral { constructor(s){this.text=s;} }
const double = n => {
  assert(Number.isFinite(n) && Math.abs(n)<=10000, 'Not a finite coordinate '+n);
  return new NbtLiteral((Number.isInteger(n) ? n+'.0' : String(n))+'d');
};
const long = n => new NbtLiteral(n+'L');
const ints = a => {
  assert(a.length===3 && a.every(v=>Number.isInteger(v)&&Math.abs(v)<2147483647), 'Bad int triple '+a);
  return new NbtLiteral('[I; '+a.join(', ')+']');
};
// FTB Library's SNBT dialect accepts newline-delimited entries and Java-style numeric suffixes.
export function snbt(x,indent=0) {
  if(x instanceof NbtLiteral) return x.text;
  if(typeof x==='string') return JSON.stringify(x);
  if(typeof x==='boolean'||(typeof x==='number'&&Number.isInteger(x))) return String(x);
  assert(x!==null && typeof x==='object', 'Unsupported value '+x);
  const arr = Array.isArray(x);
  const entries = arr ? x.map(i=>snbt(i,indent+1)) :
    Object.entries(x).filter(([,v])=>v!==undefined).map(([k,v])=>{
      assert(/^[a-z_]+$/.test(k),'Invalid SNBT key '+k);
      return k+': '+snbt(v,indent+1);
    });
  if (!entries.length) return arr?'[ ]':'{ }';
  if(arr && entries.length===1&&!entries[0].includes('\n')) return '['+entries[0]+']';
  const tab='\t'.repeat(indent);
  return (arr?'[':'{')+'\n'+entries.map(v=>tab+'\t'+v).join('\n')+'\n'+tab+(arr?']':'}');
}

const at = (chapter,quest)=>chapter.key+'.'+quest.key;
const link = (chapter,name)=>name.includes('.') ? name : chapter.key+'.'+name;
function task(raw,key,i) {
  const where = key+' / task '+i;
  const t = typeof raw==='string' ? raw==='check'?{check:true}:{item:raw} : raw;
  const id = uid('task/'+key+'/'+i);
  const title = t.title!==undefined ? txt(t.title,where) : undefined;
  if(t.item!==undefined) {
    fields(t,['item','count','title'],where);
    return {id,type:'item',title,item:ref(t.item,'item',where),count:long(positive(t.count??1,where)),consume_items:false,match_nbt:false};
  }
  if(t.advancement!==undefined) {
    fields(t,['advancement','title'],where);
    return {id,type:'advancement',title,advancement:ref(t.advancement,'advancement',where)};
  }
  if(t.kill!==undefined) {
    fields(t,['kill','count','title'],where);
    return {id,type:'kill',title,entity:ref(t.kill,'entity',where),value:long(positive(t.count??1,where))};
  }
  if(t.location!==undefined) {
    fields(t,['location','radius','title','dimension'],where);
    const r = t.radius??6, radii = Array.isArray(r) ? r : [r,r,r];
    assert(radii.length===3 && radii.every(v=>Number.isInteger(v)&&v>=0&&v<=30000000), 'Bad radius '+where);
    return {id,type:'location',title,dimension:ref(t.dimension,'dimension',where),ignore_dimension:false,
      position:ints(t.location.map((v,k)=>v-radii[k])),size:ints(radii.map(v=>v*2+1))};
  }
  if(t.dimension!==undefined) {
    fields(t,['dimension','title'],where);
    return {id,type:'dimension',title,dimension:ref(t.dimension,'dimension',where)};
  }
  if(t.check===true) {
    fields(t,['check','title'],where);
    return {id,type:'checkmark',title:title??'已完成这项实践'};
  }
  throw new Error('Unknown task '+JSON.stringify(raw)+' at '+where);
}
function reward(raw,key,i) {
  const where=key+' / reward '+i;
  const r = typeof raw==='string' ? {item:raw} : raw;
  const id=uid('reward/'+key+'/'+i);
  const title=r.title!==undefined ? txt(r.title,where) : undefined;
  if(r.xp!==undefined) {
    fields(r,['xp','title'],where);
    return {id,type:'xp',title,xp:positive(r.xp,where)};
  }
  fields(r,['item','count','title'],where);
  return {id,type:'item',title,item:ref(r.item,'item',where),count:positive(r.count??1,where,64)};
}

function validate(chapters) {
  const graph = new Map();
  const titles = new Set();
  for (const c of chapters) {
    fields(c,['key','title','order','group','shape','summary','icon','quests','links','stamp'],c.key);
    assert(typeof c.key==='string' && KEY.test(c.key) && Object.hasOwn(groups,c.group) && Array.isArray(c.quests)&&c.quests.length,'Bad chapter '+c.key);
    assert(!titles.has(c.key),'Duplicate chapter '+c.key); titles.add(c.key);
    assert(Number.isInteger(c.order??0) && (c.shape===undefined || SHAPES.has(c.shape)), 'Bad order/shape '+c.key);
    assert(Array.isArray(c.links??[]) && new Set((c.links??[]).map(l=>l.key)).size===(c.links??[]).length,
      'Bad or duplicate chapter links '+c.key);
    if(c.stamp!==undefined) {
      fields(c.stamp,['x','y','width','height'],c.key+' / stamp');
      const {x,y,width=3,height=1.25}=c.stamp;
      assert([x,y,width,height].every(Number.isFinite) && width>0 && height>0, 'Bad chapter image '+c.key);
    }
    const taken=[];
    for(const q of [...c.quests,...(c.links??[])]) {
      const key = at(c,q);
      assert(Number.isFinite(q.x)&&Number.isFinite(q.y)&&Number.isFinite(q.size??1)
        && (q.size??1)>=.25&&(q.size??1)<=5 && (q.shape===undefined||SHAPES.has(q.shape)), 'Bad geometry '+key);
      for(const other of taken) {
        const dist=Math.hypot(q.x-other.x,q.y-other.y);
        const min=((q.size??1)+(other.size??1))*.5;
        assert(dist>=min*.80,'Overlapping nodes '+key+' + '+other.key);
        if(dist<min+.10) warnings.push('Tight spacing '+key+' + '+other.key);
      }
      taken.push(q);
    }
    for(const q of c.quests) {
      const key=at(c,q);
      fields(q,['key','title','subtitle','x','y','desc','deps','icon','tasks','rewards','shape','size','optional','hideLines'],key);
      assert(typeof q.key==='string'&&KEY.test(q.key)&&!graph.has(key),'Bad or duplicate key '+key);
      assert(Array.isArray(q.tasks) && q.tasks.length>0 && Array.isArray(q.rewards??[])&&Array.isArray(q.deps??[]),'Bad tasks, deps or rewards '+key);
      assert(typeof(q.optional??false)==='boolean' && typeof(q.hideLines??false)==='boolean','Bad option '+key);
      const deps=(q.deps??[]).map(k=>link(c,k));
      assert(new Set(deps).size===deps.length, 'Repeated dependency '+key);
      graph.set(key,deps);
    }
  }
  for(const c of chapters) for(const l of c.links??[]) {
    fields(l,['key','x','y','shape','size'],c.key+' / link');
    assert(graph.has(l.key)&&!l.key.startsWith(c.key+'.'),'Bad chapter link '+l.key);
  }
  const passed=new Set();
  function visit(key,path=[]) {
    if (passed.has(key)) return;
    assert(graph.has(key),'Missing prerequisite '+[...path,key].join(' -> '));
    assert(!path.includes(key),'Cycle '+[...path,key].join(' -> '));
    for(const dep of graph.get(key)) visit(dep,[...path,key]);
    passed.add(key);
  }
  for(const key of graph.keys()) visit(key);
  return graph;
}

export async function external(selection) {
  const base=resolve(here,'..'), extra=[];
  for(const part of readdirSync(base,{withFileTypes:true}).filter(p=>p.isDirectory()&&p.name!=='quests').map(p=>p.name).sort()) {
    if(selection && !selection.includes(part)) continue;
    const path=join(base,part,'quests');
    if(!existsSync(path)) continue;
    for(const name of readdirSync(path).filter(s=>/\.(json|mjs)$/.test(s)&&!s.startsWith('_')).sort()) {
      const f=join(path,name);
      const result = f.endsWith('.json') ? JSON.parse(readFileSync(f,'utf8').replace(/^\ufeff/,'')) :
        (await import(pathToFileURL(f).href+'?build='+version)).default;
      assert(result,'Missing default export '+f);
      extra.push(...(Array.isArray(result)?result:[result]));
    }
  }
  version++;
  return extra;
}

export function compile(chapters) {
  marks.clear();
  for(const k of Object.keys(refs)) delete refs[k];
  warnings.length=0;
  const graph=validate(chapters);
  const files = {}, groupNames=Object.keys(groups).filter(g=>chapters.some(c=>c.group===g));
  const summary = {chapters:[],quests:0,tasks:{},rewards:{},ids:{},refs,warnings,links:0};
  const note=(kind,type)=>summary[kind][type]=(summary[kind][type]??0)+1;
  function convert(c,q) {
    const key=at(c,q), id=uid('quest/'+key);
    summary.ids[key]=id;
    summary.quests++;
    const tasks=q.tasks.map((t,i)=>task(t,key,i));
    // A hidden advancement has no display icon. Give the task its subject rather than the default wheat.
    for (const t of tasks) if(t.type==='advancement')t.icon=ref(q.icon,'item',key);
    const rewards=(q.rewards??[]).map((r,i)=>reward(r,key,i));
    for(const t of tasks) note('tasks',t.type);
    for(const r of rewards) note('rewards',r.type);
    const deps=graph.get(key);
    return {
      id, title:txt(q.title,key), subtitle:q.subtitle?txt(q.subtitle,key):undefined,
      icon:ref(q.icon,'item',key),x:double(q.x),y:double(q.y),
      shape:q.shape,size:q.size!==undefined?double(q.size):undefined,
      optional:q.optional||undefined,hide_dependency_lines:q.hideLines||undefined,
      description:lines(q.desc,key),dependencies:deps.length ? deps.map(d=>uid('quest/'+d)) : undefined,
      tasks,rewards:rewards.length?rewards:undefined
    };
  }
  files['data.snbt'] = {
    version:13, title:'&6时空深渊 &7· &b明日环线',icon:ref('ftbquests:book','item','book'),
    default_autoclaim_rewards:'disabled',default_consume_items:false,default_quest_disable_jei:false,
    default_reward_team:false,default_quest_shape:'circle',detection_delay:20,disable_gui:false,
    drop_loot_crates:false,drop_book_on_death:false,emergency_items_cooldown:300,grid_scale:double(.5),
    lock_message:'',pause_game:false,progression_mode:'flexible',show_lock_icons:true
  };
  files['chapter_groups.snbt']={chapter_groups:groupNames.map(key=>({id:uid('group/'+key),title:groups[key]}))};
  for(const c of [...chapters].sort((a,b)=>groupNames.indexOf(a.group)-groupNames.indexOf(b.group)||
    (a.order??0)-(b.order??0)||a.key.localeCompare(b.key,'en'))) {
    const quests=c.quests.map(q=>convert(c,q));
    const id=uid('chapter/'+c.key);
    const links=(c.links??[]).map(l=>({
      id:uid('link/'+c.key+'/'+l.key),linked_quest:uid('quest/'+l.key),
      x:double(l.x),y:double(l.y),size:double(l.size??1),shape:l.shape??'circle'
    }));
    const title=txt(c.title,c.key);
    let images;
    if(c.stamp) {
      const {x,y,width=3,height=1.25}=c.stamp;
      images=[{x:double(x),y:double(y),width:double(width),height:double(height),rotation:double(0),
        image:'underneathtime:textures/quests/'+c.key+'.png',alpha:228}];
    }
    summary.links+=links.length;
    summary.chapters.push({key:c.key,id,group:c.group,title,quests:quests.length,
      optional:quests.filter(q=>q.optional).length});
    files['chapters/'+c.key+'.snbt'] = {
      id,filename:c.key,group:uid('group/'+c.group),order_index:c.order??0,
      title,subtitle:c.summary?lines(c.summary,c.key):undefined,icon:ref(c.icon,'item',c.key),
      default_hide_dependency_lines:false,default_quest_shape:c.shape??'circle',
      progression_mode:'flexible',consume_items:false,images,quest_links:links,quests
    };
  }
  summary.uniqueIds=marks.size;
  // A later compilation in the same process must never overwrite this review.
  return {files,summary:structuredClone(summary),graph};
}
