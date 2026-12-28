"""Update the visual ledger in the source tree without running a game or resizing registry data."""
from __future__ import annotations
import json
from pathlib import Path
import re
import runpy
import sys
from PIL import Image

HERE=Path(__file__).resolve().parent
PARTS=HERE.parents[1]
REPO=PARTS.parents[1]
SHARED=runpy.run_path(str(REPO/'mod/tools/atlas/artbook.py'))
PLANNER=HERE.parent/'始发站备料核算.html'


def read(path):
    return path.read_text('utf-8-sig')


def icon_paths(labels):
    root=SHARED['GALLERY']/'textures'
    rail=PARTS/'railway/src/main/resources/assets/utline/textures'
    sub={'mm':'machinery','line':'foundry','astral':'astral'}
    for name in sorted(labels):
        namespace,key=name.split(':',1)
        if namespace=='kubejs':
            base=PARTS/sub[key.split('_')[0]]/'overrides/kubejs/assets/kubejs/textures'
        elif namespace=='underneathtime':
            base=root
        elif namespace=='utline':
            base=rail
            if key=='signal':key='signal_face'
        else:continue
        paths=[base/folder/(key+'.png') for folder in ('item','block')]
        yield name,next((p for p in paths if p.is_file()),paths[0])


def logos(labels):
    icons={}
    for key,path in icon_paths(labels):
        with Image.open(path)as icon:
            w=icon.width
            assert w>0 and icon.height%w==0,(key,icon.size)
            icons[key]=SHARED['as_uri'](icon.convert('RGBA').crop((0,0,w,w)),codec='PNG',optimize=True)
    return icons


def get_payload(text):
    return re.search(r'\nconst DATA=(\{.*\});\n',text)[1]


def render(payload):
    """Retain the JSON model byte for byte. The icon gallery cannot affect costs."""
    data=json.loads(payload)
    icons=logos(data['labels'])
    assert all(p['item'] in icons for p in data['phases'])
    encoded=json.dumps(icons,separators=(',',':'))
    template=read(HERE/'planner.html')
    for k,source in [('SKY',read(HERE/'station.css')),('MODEL',payload),('ICONS',encoded),('ENGINE',read(HERE/'estimate.js')),('VIEW',read(HERE/'view.js'))]:
        tag='/*'+k+'*/'
        assert template.count(tag)==1
        template=template.replace(tag,source)
    out=SHARED['include'](template)
    assert get_payload(out)==payload
    return out.rstrip()+'\n'


if __name__=='__main__':
    old=read(PLANNER)
    data=get_payload(old)
    page=render(data)
    if '--check' in sys.argv[1:]:
        assert page==old,'The gallery or design of the offline ledger needs a refresh'
    else:PLANNER.write_text(page,encoding='utf8',newline='\n')
    print(f"Offline planner verified. {len(json.loads(data)['labels'])} items, {page.count('data:image/png;base64,')} original sprites.")

