"""Cross-check ordered campaign run data against the actual chapter file.
Usage: python pack/qa/ledger.py independent.log integrated.log ledger.csv
"""
from pathlib import Path
import csv, re, sys
root=Path(__file__).resolve().parents[2]
rows=[s.split('|') for s in (root/'mod/src/main/resources/underneathtime/chronicle.txt').read_text('utf8').splitlines() if s and s[0]!='#']
names={k:v for k,v in [r.split('\t',1) for r in (root/'pack/qa/reference/items.txt').read_text('utf8').splitlines() if '\t' in r]}
rx=r'UAC step (\d+)/61 (\w+) action=(.*?) seconds=(\d+) item=(.*?) age=(\d+) t=(\d+) balance=(\d+)'
adjust={
 3:(480,'出售 8 原木'),4:(300,'使用 1 枚时间碎片'),13:(-45,'星象同调仪式'),30:(-225,'星象同调仪式'),
 31:(25200,'首胜回声卫士'),32:(-21600,'一至二世界车费'),41:(-675,'星象同调仪式'),
 42:(48600,'二世界首胜'),43:(-43200,'二至三世界车费'),57:(-2700,'星象同调仪式'),
 58:(86400,'三世界首胜'),60:(-2700,'星象同调仪式')}
def run(p):
    text=Path(p).read_text('utf8',errors='replace')
    data=re.findall(rx,text)
    assert 'UAC PASS story=61/61' in text and 'UA COMPLETE' in text and len(rows)==len(data)==61
    retries=int(re.search('UAC PASS .*?paradoxRetries=([0-9]+)',text)[1])
    current=28800;credits=0;result=[]
    for i,(entry,rec) in enumerate(zip(rows,data),1):
        chapter,key,icon,title,guide,fee,prize,qty=entry
        n,flag,action,paid,earned,age,tick,balance=rec
        assert str(i)==n and key==flag and paid==fee and (not prize or earned==prize+'x'+qty),(i,rec,entry)
        amount,label=adjust.get(i,(0,''))
        if i==40 and retries:amount,label=1800,'悖论首次失败手记，实际重试 '+str(retries)+' 次'
        if i==1:label='生存者起始余额 28,800 秒'
        if i==6:label='存取等额，净额为零'
        current+=int(fee)+amount
        credits+=int(fee)
        assert int(balance)==current,(i,current,balance)
        reward=names.get(prize if ':' in prize else 'underneathtime:'+prize,prize)
        result.append(([i,chapter,title,flag,int(fee),reward,int(qty or '0')],[amount,current,label]))
    assert credits==604620
    print(Path(p).stem,'PASS credits',credits,'fares',64800,'retries',retries,'balance',current)
    return result

if __name__=='__main__':
    left=run(sys.argv[1]);right=run(sys.argv[2])
    with Path(sys.argv[3]).open('w',newline='',encoding='utf-8-sig') as f:
        w=csv.writer(f)
        w.writerow(['序号','时之书章名','目标','剧情标记','主线奖励秒数','主线奖励物品','数量','独立版额外收支秒数','独立版结余秒数','独立版收支项目','整合包额外收支秒数','整合包结余秒数','整合包收支项目'])
        for (meta,x),(dup,y) in zip(left,right):
            assert meta==dup
            w.writerow([*meta,*x,*y])
