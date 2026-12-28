import assert from 'node:assert/strict';
import { existsSync,readFileSync,readdirSync } from 'node:fs';
import { join,resolve } from 'node:path';
import { chronicle,resources,hidden,here } from './schema.mjs';

const lines=path=>readFileSync(path,'utf8').replace(/^\ufeff/,'').split(/\r?\n/).filter(Boolean);
export function inspect({files,summary,graph},chapters,dump,strict=false) {
  const own = chapters.filter(c=>/^main[1-7]$/.test(c.key)||['legacy','gear'].includes(c.key));
  const story=[], progress={memory:new Set(),challenge:new Set()}, covered=new Set();
  for(const c of own) {
    const compiled=files['chapters/'+c.key+'.snbt'];
    if(c.key.startsWith('main')) {
      assert(compiled.quests.length>=13&&compiled.quests.length<=20,c.key+' size');
      const sequence=c.quests.filter(q=>!q.optional);
      for(const [i,q] of sequence.entries()) {
        const name=c.key+'.'+q.key;
        const wanted=i?[c.key+'.'+sequence[i-1].key]:c.key==='main1'?[]:['main'+(Number(c.key.slice(4))-1)+'.end'];
        assert.deepEqual(graph.get(name),wanted,'The critical path must be linear at '+name);
        assert(q.tasks.length===1 && q.tasks[0].advancement?.startsWith('story/'),'Critical path cannot consume '+name);
        story.push(q.tasks[0].advancement.slice(6));
      }
      assert(sequence[0].key==='start'&&sequence.at(-1).key==='end','Chapter anchor missing '+c.key);
    }
    for(const q of compiled.quests) {
      assert(q.description.join('').length>=55,'Instruction too short '+q.title);
      for(const task of q.tasks) {
        if(task.type!=='advancement') continue;
        const [kind,key]=task.advancement.split(':')[1].split('/');
        if(kind in progress) progress[kind].add(key);
      }
    }
  }
  assert.deepEqual(story,chronicle.map(s=>s.flag),'Core story not covered exactly in order');
  for(const [kind,seen] of Object.entries(progress)) {
    const actual=readdirSync(join(resources,'data/underneathtime/advancements',kind)).map(f=>f.slice(0,-5));
    assert.deepEqual(seen,new Set(actual),'Missing '+kind);
  }
  const report={story:story.length,memory:progress.memory.size,challenge:progress.challenge.size,
    mainQuests:own.filter(c=>c.key.startsWith('main')).reduce((n,c)=>n+c.quests.length,0),
    allOwn:own.reduce((n,c)=>n+c.quests.length,0),hidden:hidden.size};
  assert(report.allOwn>=145);
  for(const [name,obj] of hidden) {
    for(const crit of Object.values(obj.criteria)) {
      assert(crit.trigger==='minecraft:inventory_changed');
      for(const p of crit.conditions.items) {
        assert(p.items.length,'Empty predicate '+name);
        for(const id of p.items) (summary.refs.item[id]??=[]).push('line/'+name);
        if(!p.nbt) continue;
        const mods=[...p.nbt.matchAll(/id:"underneathtime:module_([a-z_]+)"/g)].map(m=>m[1]);
        const cap=mods.includes('amplify')?4:8;
        assert(new Set(mods).size===mods.length && mods.length<=cap,'Impossible inlays '+name);
        mods.forEach(m=>covered.add(m));
        for(const m of mods) {
          const id='underneathtime:module_'+m;
          (summary.refs.item[id]??=[]).push('line/'+name);
        }
      }
    }
    assert(summary.refs.advancement['underneathtime:line/'+name],'Orphan hidden criterion '+name);
  }
  const modules=readdirSync(join(resources,'assets/underneathtime/models/item')).filter(f=>f.startsWith('module_')).map(f=>f.slice(7,-5));
  assert.deepEqual(covered,new Set(modules),'Gear lessons missing one or more modules');
  report.modules=covered.size;
  for (const [n,obj] of Object.entries(summary.refs)) {
    for(const [id] of Object.entries(obj)) {
      assert(!id.startsWith('twilightdelight:'),'Removed mod '+id);
    }
  }
  if(!dump) return report;
  const unresolved=[], generated=[],pending=[];
  const parts=readdirSync(resolve(here,'..'));
  for(const kind of ['item','dimension','advancement']) {
    const path=resolve(dump,kind+'s.txt');
    const ids=new Set(lines(path).map(s=>s.split('\t')[0]));
    for(const [id,where] of Object.entries(summary.refs[kind]??{})) {
      if(ids.has(id)) continue;
      const [space,key]=id.split(':');
      if(kind==='advancement'&&((space==='underneathtime'&&key.startsWith('line/')&&hidden.has(key.slice(5)))||
         parts.some(p=>existsSync(resolve(here,'..',p,'overrides/kubejs/data',space,'advancements',key+'.json'))))) {
        generated.push(id);continue;
      }
      if(kind==='item'&&['kubejs','utline'].includes(space)||kind==='item'&&id.startsWith('modularmachinery:ut_')) {
        pending.push(id);continue;
      }
      unresolved.push({kind,id,at:where[0]});
    }
  }
  report.registry={verifiedAgainst:resolve(dump).split(/[\\/]/).at(-1),unresolved,generated:generated.length,pending};
  assert(!unresolved.length,'Registry mismatch '+JSON.stringify(unresolved));
  if(strict) assert(!pending.length&&!generated.length,'The boot dump does not yet contain all custom data '+JSON.stringify(report.registry));
  return report;
}
