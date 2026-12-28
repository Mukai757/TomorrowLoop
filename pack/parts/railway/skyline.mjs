// Panorama, Chinese title, launcher badge and star crystal.
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';
const root=fileURLToPath(new URL('./',import.meta.url)),out=root+'overrides/kubejs/assets/minecraft/';
fs.writeFileSync(out+'texts/splashes.txt',[
'三城来信！','这封电报寄自明天。','记得收割月晷稻。','第十三声钟响。','最后一班车还在等你。','开往所有明天！','一小时也是六十分钟。','旧港的灯还亮着。','别把石英全磨了！','多出来的一格。','去码头看看。','一颗星要多少圆石？','听见了吗？是汽笛。','看见那张旧木牌了吗？','/ut 和 /ring','快到站了！'
].join('\n')+'\n');
execFileSync(process.env.UT_PYTHON||'python',['starlit.py','--all'],{cwd:root,stdio:'inherit'});

