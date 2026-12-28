import { mkdirSync,readFileSync,writeFileSync,existsSync } from 'node:fs';
import {join,resolve,dirname} from 'node:path';
import {compile,external,snbt,out,assets,here,hidden,extraData} from './schema.mjs';
import {inspect} from './verify.mjs';
import {tickets} from './art.mjs';

const args=process.argv.slice(2);
const get=name=>args.find(s=>s.startsWith('--'+name+'='))?.slice(name.length+3);
const chapterFiles=['main1','main2','main3','main4','main5','main6','main7','gear','legacy'];
const chapters=[];
for(const f of chapterFiles) chapters.push((await import('./chapters/'+f+'.mjs')).default);
if(!args.includes('--own')) chapters.push(...await external(get('parts')?.split(',')));
const compiled=compile(chapters);
const review=inspect(compiled,chapters,get('dump'),args.includes('--strict'));
const {summary,files}=compiled;
const {result,preview}=tickets();
const json=x=>JSON.stringify(x,null,2)+'\n';
function publish(path,contents) {
  if(args.includes('--check')) {
    if(!existsSync(path)||!readFileSync(path).equals(Buffer.from(contents))) throw new Error('Generated file is stale '+path);
    return;
  }
  if(args.includes('--dry')) return;
  mkdirSync(dirname(path),{recursive:true});
  writeFileSync(path,contents);
}
for(const [name,data] of Object.entries(files)) publish(join(out,name),snbt(data)+'\n');
for(const [name,b] of Object.entries(result)) publish(join(assets,name+'.png'),b);
for(const [name,data] of hidden) publish(join(extraData,name+'.json'),json(data));
publish(resolve(here,'review/tickets.png'),preview);
publish(resolve(here,'review/manifest.json'),json(summary));
if(get('dump'))publish(resolve(here,'review/registry.json'),json(review));
const state={chapters:summary.chapters.length,quests:summary.quests,ids:summary.uniqueIds,tasks:summary.tasks,
  warnings:summary.warnings,own:review.allOwn,modules:review.modules,coreStory:review.story,memories:review.memory,
  challenges:review.challenge,customAdvancements:review.hidden};
if(review.registry)state.registry={unresolved:review.registry.unresolved.length,generated:review.registry.generated,pending:review.registry.pending.length};
console.log(json(state));
