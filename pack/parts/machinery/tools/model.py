"""Single source of truth for the Seven Observatories, Forge 1.20.1 / MMC 2.0.3."""
from __future__ import annotations
from dataclasses import dataclass
from pathlib import Path
from typing import NamedTuple
import json

ROOT = Path(__file__).resolve().parents[1]
OVR = ROOT / 'overrides'
MM = OVR / 'config/modularmachinery'
KUBE = OVR / 'kubejs'
DATA = KUBE / 'data/underneathtime'
GUIDE = ROOT / 'guide'
TEXTURE = KUBE / 'assets/kubejs/textures'
PREFIX = {'A':'ae2','U':'underneathtime','T':'thermal','M':'modularmachinery','K':'kubejs','V':'minecraft'}

def ident(s):
    if ':' in s:
        return s
    prefix, name = (s[0], s[2:]) if s[1:2] == '.' else ('V', s)
    return PREFIX[prefix] + ':' + ('mm_' if prefix=='K' else '') + name

def dump(path, obj, compact=False):
    path.parent.mkdir(parents=True, exist_ok=True)
    if compact:
        body = json.dumps(obj, ensure_ascii=False, separators=(',', ':'))
    else:
        body = json.dumps(obj, ensure_ascii=False, indent=2)
    path.write_text(body+'\n',encoding='utf-8',newline='\n')

def write(path, s):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(s.rstrip()+'\n',encoding='utf-8',newline='\n')

@dataclass(frozen=True)
class Stage:
    key: str
    name: str
    tone: str
    accent: str
    icon: str
    material: str
    material_name: str
    product: str
    product_name: str
    lamp_name: str
    inscription: str
    @property
    def machine(self): return 'ut_' + self.key
    @property
    def controller(self): return ident('M.'+self.machine+'_controller')
    @property
    def mat(self): return ident('K.'+self.material)
    @property
    def main(self): return ident('K.'+self.product)
    @property
    def lamp(self): return ident('K.'+self.key+'_lamp')

STAGES = [
    Stage('rain','雨滴蒸馏塔','55E5E1','4B83FF','minecraft:water_bucket',
          'dew_salt','晨露盐','hourglass','时间玻片','初雨灯',
          '雨有两次落地的声音，第一声留在塔顶，第二声才落进杯里。'),
    Stage('tide','潮汐铸炉','FF9954','FFD46D','thermal:bronze_ingot',
          'tide_brass','潮生铜锭','anchor_ring','锚定环','归潮灯',
          '潮水每次都把同一枚铜扣送回岸边。它从未生锈。'),
    Stage('loom','相位织机','99EE87','29B4B9','ae2:quartz_fiber',
          'phase_shuttle','折跃梭','phase_fiber','相位丝','经纬灯',
          '沿着一根线走到底，你会从刚才的门里回来。'),
    Stage('archive','记忆蚀刻室','AB9BFF','5CA1FF','ae2:logic_processor',
          'punched_tape','定址纸带','memory_matrix','记忆矩阵','底片灯',
          '第三卷的第十三格上，站台边的人回头看了看你。'),
    Stage('binary','双星干涉仪','FFD863','E778FC','underneathtime:moon_lens',
          'splitter','分光棱镜','parallax_lens','视差透镜','交食灯',
          '左眼看见白昼，右眼看见夜晚。两只眼睛都闭上时，钟响了。'),
    Stage('horizon','视界锻台','F472A4','9F46DA','underneathtime:star_core',
          'event_ingot','引力致密锭','horizon_core','视界核','界外灯',
          '第七锤没有声音。退到白线外，你会听见它。'),
    Stage('meridian','子午线天仪','FFDF94','31E9E6','underneathtime:spacetime_alloy',
          'solstice','至点时标','meridian_heart','子午天枢','正午灯',
          '七盏灯沿着旧航线连成一线。最后一盏的影子，指向最初的雨。')
]
ST = {s.key:s for s in STAGES}
# key -> display name, primary tint, accent, light emission (of 15)
BLOCKS = {
    'casing':('雨青机匣','3F727A','72D5D1',0),
    'conductor':('叠片铜柱','BF6939','F5C46A',0),
    'porcelain':('云瓷隔热瓦','97AEBB','EFFAFB',0),
    'eclipse':('蚀相框架','514275','E483FF',2),
    'gilt':('日珥导轨','E8A03D','FFF0A7',4),
    'regulator':('恒速摆轮','8B9EAA','F7D26D',4),
    'reclaimer':('回收摆轮','3B785B','AFE695',7),
    'accelerator':('超频摆轮','A32E57','FFC064',7),
    'observatory':('环线纪念碑','92674B','56FCED',15),
}
for s in STAGES:
    BLOCKS[s.key+'_lamp']=(s.lamp_name,s.tone,s.accent,14)

def product_icon(stage): return ident('K.'+ST[stage].product)

SIZES = ('tiny','small','normal','reinforced','big','huge','ludicrous','vacuum')
SIZE_ZH = ('微型','小型','中型','强化','大型','巨型','超级','真空')
LIQUID = (1000,8000,64000,512000,4_000_000,32_000_000,128_000_000,512_000_000)
ENERGY = (100,1000,10000,100000,1000000,10000000,100000000,214748364)
ITEM = (1,4,6,9,12,16,32)
PLASMA = 'underneathtime:chronoplasm'

class Stack(NamedTuple):
    id: str
    amount: int
    def short(self):
        return self.id + (' × ' + str(self.amount) if self.amount != 1 else '')

def stacks(line):
    return tuple(Stack(ident(bits[0]),int(bits[1]) if len(bits)>1 else 1)
                 for bits in (p.split('*') for p in line.strip().split()))

@dataclass(frozen=True)
class Process:
    stage: Stage
    key: str
    name: str
    items: tuple[Stack,...]
    outputs: tuple[Stack,...]
    fluid: int
    power: int
    ticks: int
    hint: str
    @property
    def id(self): return self.stage.machine+'_'+self.key
    @property
    def liquid(self): return 'minecraft:water' if self.stage.key=='rain' else PLASMA
    @property
    def fluid_name(self): return '水' if self.stage.key=='rain' else '时间流体'
    @property
    def consumption(self): return self.ticks*self.power
    def as_json(self):
        def req(t,io,**kwargs):
            return {'type':'modularmachinery:'+t,'io-type':io,**kwargs}
        return {
            'registryName':self.id, 'machine':self.stage.machine,'displayName':self.name,
            'recipeTime':self.ticks, 'priority':0, 'parallelized':False,
            'cancelIfPerTickFails':False,
            'tooltips':[self.hint, f'基准耗能 {self.power:,} FE/t · {self.ticks/20:g} 秒 · 每批 {self.consumption:,} FE'],
            'requirements': [
                req('energy','input',energyPerTick=self.power),
                *(req('item','input',item=i.id,amount=i.amount) for i in self.items),
                req('fluid','input',fluid=self.liquid,amount=self.fluid),
                *(req('item','output',item=i.id,amount=i.amount) for i in self.outputs)
            ]
        }
