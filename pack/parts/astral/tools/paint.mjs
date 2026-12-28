// node tools/paint.mjs [物品与作物图鉴.png] [星圃章饰图鉴.png]
import {join,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
import {mkdirSync,writeFileSync} from 'node:fs';
import {paintGarden} from './garden.mjs';
import {chapterMark,gardenSheet} from '../../quests/art.mjs';
const assets=fileURLToPath(new URL('../overrides/kubejs/assets/',import.meta.url));
paintGarden(join(assets,'kubejs/textures'),process.argv[2]);
const dir=join(assets,'underneathtime/textures/quests');
mkdirSync(dir,{recursive:true});
for(const key of ['astral_garden','astral_mana','astral_observatory']){
  writeFileSync(join(dir,key+'.png'),chapterMark(key));
}
if(process.argv[3]){
  mkdirSync(dirname(process.argv[3]),{recursive:true});
  writeFileSync(process.argv[3],gardenSheet());
}
console.log('3 chapter images, 96 × 40.');
