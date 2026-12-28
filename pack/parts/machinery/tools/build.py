"""Build deterministic runtime files. Run from any cwd. Needs Python 3.11+ and Pillow."""
from model import MM, DATA, KUBE, ROOT, STAGES, dump, write
from processes import PROCESSES
from architecture import TOWERS
from assembly import CRAFT, ADVANCEMENTS, startup, hints
from manual import quest_book
from guide import section, handoff, atlas
import pixel

def build():
    for b in TOWERS:
        assert len(b.groups())==1,b.s.name
        dump(MM/'machinery'/(b.s.machine+'.json'), b.json())
    for r in PROCESSES:
        dump(MM/'recipes'/(r.id+'.json'), r.as_json())
    for key,content in CRAFT.items():
        dump(DATA/'recipes/mm'/(key+'.json'),content)
    for key,content in ADVANCEMENTS.items():
        dump(DATA/'advancements/mm'/(key+'.json'),content)
    write(KUBE/'startup_scripts/ut_mm_registry.js',startup())
    write(KUBE/'client_scripts/ut_mm_tooltips.js',hints())
    dump(KUBE/'assets/modularmachinery/lang/zh_cn.json',
         {'machine.modularmachinery.'+s.machine+'.name':s.name for s in STAGES})
    dump(ROOT/'quests/machinery.json',quest_book())
    pixel.generate()
    section()
    handoff()
    atlas()
    print(f'Generated {len(TOWERS)} observatories, {len(PROCESSES)} processes, '
          f'{len(CRAFT)} crafting recipes, {len(ADVANCEMENTS)} advancements.')
if __name__=='__main__':
    build()
