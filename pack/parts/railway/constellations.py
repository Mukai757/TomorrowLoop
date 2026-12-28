"""Star charts and enamel mounts for the FTB quest tree. Original procedural art."""
from starlit import *
TARGET=HERE/'overrides/kubejs/assets/ftbquests'
def glyphs():
    p=Pen(144,48,4)
    p.circ(24,24,17,b[1]);p.circ(24,24,17,a[5],2.5);p.oval(24,24,8,16,a[4],2)
    p.stroke(a[5],2,(7,24),(41,24));p.star(33,14,8,g[5])
    p.circ(72,11,5,g[5])
    p.stroke(a[5],4,(55,16),(72,21),(89,16))
    p.stroke(a[5],6,(72,19),(72,27))
    p.stroke(a[5],5,(63,40),(72,26),(81,40))
    p.rh(72,22,3,4,g[4])
    p.stroke(g[4],3,(100,25),(108,12),(132,12),(140,25))
    p.stroke(g[4],4,(111,28),(129,28))
    for x in [109,131]:
        p.circ(x,27,10,g[4]);p.circ(x,27,7.6,g[1]);p.circ(x,27,6.5,a[2])
        p.circ(x,27,5,a[4],2,18,126);p.star(x-2,25,4,W)
    p.done(4).save(GUI/'services.png')
    save_json(GUI/'services.png.mcmeta',{'texture':{'blur':True,'clamp':True}})
def constellation():
    gen=random.Random(119064)
    ar=np.array(sky(1536,864,74321)).astype('f')
    yy,xx=np.mgrid[:864,:1536].astype('f')
    d=unit(((xx-768)/700)**2+((yy-432)/366)**2)
    col=rgba(np.array([6.,13.,33.])+ar*(.21+.215*d[...,None]))
    neb=Pen(768,432,2)
    def drawArc(x,y,radius):
        for k in range(3):
            neb.circ(x,y,radius-4*k,(148,208,255,75-20*k),.6)
        for j in range(72):
            a=j*tau/72
            pt=lambda r:(x+r*cos(a),y+r*sin(a))
            neb.stroke((235,218,179,86),.7,pt(radius-8),pt(radius-(16 if j%6==0 else 12)))
            if j%18==0:neb.star(*pt(radius),7,(255,226,178,191))
        for u in range(6):
            t=tau*u/6+.3
            neb.poly((162,210,255,38),.5,*[(x+(radius-17)*cos(t+j*tau/3),y+(radius-17)*sin(t+j*tau/3)) for j in range(3)])
    drawArc(14,440,171);drawArc(782,-42,216)
    for group in [[(19,81),(55,121),(94,103),(86,72),(105,55),(151,63),(197,27)],
                  [(544,421),(568,355),(621,362),(617,384),(568,355),(609,313),(661,277),(674,289),(731,228)],
                  [(656,34),(601,76),(615,104),(681,133),(721,99),(705,40),(656,34)],
                  [(162,399),(113,394),(73,369),(44,306),(87,272),(112,314),(73,369)],
                  [(252,64),(313,93),(356,54),(365,68),(313,93),(392,135),(424,99)]]:
        neb.stroke((181,210,255,85),.7,*group)
        for x,y in group:
            neb.star(x,y,gen.uniform(2,5),(228,242,255,177));neb.circ(x,y,1,(255,239,204,205))
    for j in range(110):
        x,y=gen.random()*768,gen.random()*432;z=gen.random()*2.8+.5
        neb.star(x,y,z,(177,224,255,105));neb.circ(x,y,.48,(255,245,216,142))
    full=col.convert('RGBA')
    full.alpha_composite(neb.img)
    full.convert('RGB').save(GUI/'chart.png')
    save_json(GUI/'chart.png.mcmeta',{'texture':{'blur':True,'clamp':True}})
    # Quiet indigo behind text. Use a separate texture so the quest window never
    # duplicates the stars behind it.
    y,x=np.mgrid[:320,:576]
    skyink=1-((x/576-.5)**2*2+(y/320-.5)**2*2)
    col=np.array((9,16,39))+skyink[...,None]*np.array((12,18,37))
    rgba(col).save(GUI/'chapter.png')
def rim(kind,sz):
    def polar(d,r):return (32+sz*r*cos(d),32+sz*r*sin(d))
    if kind=='circle':return [polar(tau*j/96,1) for j in range(96)]
    if kind=='diamond':return [polar(j*pi/2,1.05) for j in range(4)]
    if kind=='hexagon':return [polar(j*pi/3-pi/2,1.02) for j in range(6)]
    if kind=='pentagon':return [polar(tau*j/5-pi/2,1.04) for j in range(5)]
    if kind=='octagon':return [polar(pi*j/4+pi/8,1.03) for j in range(8)]
    if kind=='heart':
        return [(32+sz*sin(t)**3,32-sz*(13*cos(t)-5*cos(2*t)-2*cos(3*t)-cos(4*t)+2)/16) for t in np.linspace(0,tau,99)]
    if kind=='gear':
        return [polar(tau*(j+k)/12,r) for j in range(12) for k,r in [(0,.855),(.18,.855),(.25,1),(.73,1),(.81,.855)]]
    if kind=='rsquare':
        return [(32+sz*(.69*sx+.26*cos(t)),32+sz*(.69*sy+.26*sin(t))) for j,(sx,sy) in enumerate([(1,1),(-1,1),(-1,-1),(1,-1)]) for t in np.linspace(j*pi/2,(j+1)*pi/2,10)]
    raise ValueError(kind)
def mounts():
    for kind in ('circle','rsquare','diamond','heart','gear','hexagon','pentagon','octagon'):
        path=TARGET/'textures/shapes'/kind
        path.mkdir(parents=True,exist_ok=True)
        def R(sz):return rim(kind,sz)
        p=Pen(64,64,4)
        p.fill('#101830FA',*R(29.6));p.poly('#080c24',2,*R(29))
        p.poly('#374d83',4,*R(26.5));p.poly('#ffe5ad',.94,*R(28.2));p.poly('#7e94c7',1,*R(24.3))
        if kind not in ('heart','diamond'):
            for j in range(36):
                t=tau*j/36
                x,y=cos(t),sin(t)
                if j%9==0:p.star(32+24*x,32+24*y,3.3,g[4])
                elif j%3==0:p.circ(32+22*x,32+22*y,.98,s[3])
        else:
            p.rh(32,54,1.8,3,g[4])
        p.done(2).save(path/'background.png')
        # White contour is multiplied by FTB's progress and hover colours at runtime.
        p=Pen(64,64,4);p.poly(W,1.86,*R(29.2))
        if kind in ('rsquare','circle','diamond','hexagon','gear'):
            for j in [1,-1]:
                p.rh(32,32+29*j,2,2.6,W)
        p.done(2).save(path/'outline.png')
    # Chain of luminous diamonds, tinted by dependency state.
    p=Pen(64,64,3)
    p.stroke('#ffffffdb',18,(0,32),(64,32))
    p.fill(W,(0,4),(23,4),(54,32),(23,60),(0,60),(23,32))
    p.rh(54,32,9.5,14,W)
    p.done(3).save(GUI/'path.png')
    save_json(GUI/'path.png.mcmeta',{'texture':{'blur':True,'clamp':False}})
def keys():
    p=Pen(32,32,4)
    p.circ(16,16,15,n[0]);p.circ(16,16,14,r[2]);p.circ(16,16,14,g[4],1.4)
    p.rh(16,12,2.3,8,g[6]);p.rh(16,23,2.4,2.4,g[5]);p.done(2).save(GUI/'alert.png')
    p=Pen(32,32,4)
    p.circ(16,16,15,n[0]);p.circ(16,16,14,n[2]);p.circ(16,16,14,s[4],1.4)
    p.circ(16,13,6,s[5],2.5,180,360);p.fill(s[4],(8,13),(24,13),(24,22),(16,27),(8,22));p.rh(16,19,2,4,n[0]);p.done(2).save(GUI/'lock.png')
if __name__=='__main__':
    glyphs();constellation();mounts();keys()
