package cn.mukai.utline;

import cn.mukai.underneathtime.*;
import cn.mukai.underneathtime.client.Ink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import java.util.*;
import static cn.mukai.utline.Freight.*;
import static cn.mukai.underneathtime.TimeLedger.words;

public final class Dispatch extends Screen {
    static final int DARK=0xff09122a,BLUE=0xff1a2e53,BORDER=0xff526d99,PALE=0xffc1d4ef,INK=0xfff3f6ff,
        GOLD=0xffffdd9c,MINT=0xff94ebff,SALMON=0xffffaa9a,W=314,H=224;
    private static final int[] ART={4,1,2,6,7};
    private static final String[] VERSE={"沿星光，赴明日","停摆钟下，矿灯犹明","旧高台，白陶门","四方汇为一环","发车于第十三刻"};
    private int wing;
    static final String[] HEAD={"环线图","矿港","白陶城","环城","始发站"};
    private int page=0,order,index,confirm=-1,x,y,u,v,age,life;
    private CompoundTag state;
    private String message="";
    private GuiGraphics g;
    private ItemStack hover=ItemStack.EMPTY;
    private record Button(int x,int y,int w,int h,Runnable go){
        boolean contains(int a,int b){return a>=x&&b>=y&&a<x+w&&b<y+h;}
    }
    private final List<Button> buttons=new ArrayList<>();
    static void receive(CompoundTag data,int target,String msg){
        var mc=Minecraft.getInstance();
        if(target==-2){
            if(mc.screen instanceof Dispatch view){
                view.state=data;
                view.age=0;view.life=78;view.message=msg;view.confirm=-1;
            }
        } else mc.setScreen(new Dispatch(data,target));
    }
    Dispatch(CompoundTag snap,int page){
        super(Component.literal("明日环线 · 调度室"));
        state=snap;this.page=Math.max(0,Math.min(4,page));index=Math.min(5,snap.getInt("stage"));
    }
    @Override protected void init(){
        wing=width>=480?148:0;
        x=(width-W+wing)/2;y=(height-H)/2;
    }
    @Override public void tick(){age++;if(life>0)life--;}
    @Override public boolean isPauseScreen(){return false;}
    private void r(int x,int y,int w,int h,int color){g.fill(x,y,x+w,y+h,color);}
    private void box(int x,int y,int w,int h,int edge,int fill){r(x,y,w,h,edge);r(x+1,y+1,w-2,h-2,fill);}
    private void t(String s,int x,int y,int col){g.drawString(font,s,x,y,col,false);}
    private void c(String s,int x,int y,int col){t(s,x-font.width(s)/2,y,col);}
    private void rt(String s,int x,int y,int col){t(s,x-font.width(s),y,col);}
    private String crop(String s,int max){return font.width(s)<=max?s:font.plainSubstrByWidth(s,max-7)+"…";}
    private void para(String s,int x,int y,int w,int n,int col){
        int i=0;for(var line:font.split(Component.literal(s),w)){if(i>=n)break;g.drawString(font,line,x,y+i++*12,col,false);}
    }
    private void item(Item item,int x,int y){
        var stack=new ItemStack(item);g.renderItem(stack,x,y);
        if(u>=x&&v>=y&&u<x+16&&v<y+16){hover=stack;g.renderOutline(x-1,y-1,18,18,GOLD);}
    }
    private void btn(String label,int x,int y,int w,int h,boolean chosen,Runnable go){
        var hit=new Button(x,y,w,h,go);buttons.add(hit);
        Ink.button(g,x,y,w,h,label,chosen,hit.contains(u,v));
    }
    private void go(int tab){page=tab;order=0;confirm=-1;life=0;}
    private void ticket(){
        int cx=-wing/2;
        Ink.panel(g,-wing,0,wing-3,H);
        Ink.vellum(g,-wing+5,6,wing-13,H-12);
        int stone=0xff2a3557;
        c(HEAD[page],cx-2,16,stone);
        Ink.miniature(g,cx-60,31,116,ART[page]);
        Ink.picture(g,Ink.page("frame"),cx-61,30,118,118);
        c(VERSE[page],cx-2,154,stone);
        int stamps=state.getInt("punches");
        for(int i=0;i<24;i++){
            int xx=cx-50+i%8*14,yy=173+i/8*13;
            boolean inked=(stamps&(1<<i))!=0;
            box(xx-5,yy-5,11,11,inked?0xff9f7940:0xffad9876,inked?BLUE:0xffdfcfae);
            if(inked)Ink.seal(g,xx-4,yy-4,9,new int[]{18,8,4}[i/8]);
            else r(xx,yy,1,1,stone);
            int job=i;
            if(u>=xx-6 && u<=xx+6 && v>=yy-6 && v<=yy+6)
                g.renderOutline(xx-6,yy-6,13,13,stone);
            buttons.add(new Button(xx-6,yy-6,13,13,()->{go(job/8+1);order=job%8;}));
        }
    }
    @Override public void render(GuiGraphics a,int mx,int my,float tick){
        Ink.vault(a,width,height);u=mx-x;v=my-y;g=a;buttons.clear();hover=ItemStack.EMPTY;
        g.pose().pushPose();g.pose().translate(x,y,0);
        if(wing>0)ticket();
        Ink.panel(g,0,0,W,H);
        item(RingLine.BOOK.get(),10,7);
        t("明日环线   /   调度室",31,11,GOLD);
        rt("联运 "+state.getInt("trips")+" 次  ·  票根 "+Integer.bitCount(state.getInt("punches"))+"/24",280,11,MINT);
        btn("×",286,7,17,15,false,this::onClose);
        for(int i=0;i<5;i++){int k=i;btn(HEAD[i],11+i*59,27,56,17,page==i,()->go(k));}
        if(page==0)overview();else if(page==4)finale();else orders();
        if(life>0){
            g.pose().pushPose();g.pose().translate(0,0,181);
            box(14,193,286,21,GOLD,DARK);c(crop(message,278),157,199,GOLD);g.pose().popPose();
        }
        g.pose().popPose();if(!hover.isEmpty())g.renderTooltip(font,hover,mx,my);
        super.render(a,mx,my,tick);
    }
    private void overview(){
        Ink.picture(g,RingLine.id("textures/gui/line.png"),12,49,290,68);
        for (int i=0;i<3;i++){
            int n=i+1,xx=12+98*i;
            Ink.miniature(g,xx+23,57,48,ART[n]);
            Ink.picture(g,Ink.page("frame"),xx+22,56,50,50);
            buttons.add(new Button(xx,49,94,68,()->go(n)));
            if(u>=xx&&u<xx+94&&v>=49&&v<117)g.renderOutline(xx,49,94,68,GOLD);
        }
        int progress=(int)((Ink.now()*24)%392);
        Ink.light(g,59+Math.min(progress,392-progress),111,9,MINT,1,true);
        int done=state.getInt("punches"),here=state.getInt("city");
        for(int i=0;i<3;i++){
            int k=i+1,a=12+i*98,n=stamps(done,i);
            btn((here==k?"◆ ":"")+STATIONS[i],a,120,94,17,here==k,()->go(k));
            c("X "+X[i]+"  Z "+Z[i],a+47,142,PALE);
            for(int j=0;j<8;j++)r(a+8+j*10,155,8,3,(done&(1<<(8*i+j)))!=0?MINT:BORDER);
            c(n>=2?"已盖站印 · "+n+"/8":"再交 "+(2-n)+" 种货",a+47,163,n>=2?MINT:INK);
        }
        r(12,176,290,1,BORDER);
        String text=state.getInt("role")==0?"先用 /ut 在时之书签约，再打开任务书。":"在各城落点 54 格内交货。加急单每 10 分钟轮换。";
        c(text,157,182,PALE);
        btn("打开时之书",12,197,92,16,false,()->Relay.request(Relay.OPEN,0));
        btn("查看航线",111,197,92,16,false,()->Relay.request(Relay.OPEN,2));
        btn("查始发站",210,197,92,16,false,()->go(4));
    }
    private void part(int y,Item it,int needed){
        int n=count(minecraft.player,it);item(it,134,y);
        t(crop(it.getDescription().getString(),95),155,y+4,INK);
        rt(n+"/"+needed,299,y+4,n>=needed?MINT:SALMON);
    }
    private void orders(){
        int city=page-1,done=state.getInt("punches"),n=city*8+order;
        long now=state.getLong("time")+age;
        int rush=highlight(now,city);boolean here=state.getInt("city")==page;
        t(STATIONS[city]+"  /  货物清单",12,51,GOLD);
        rt((here?"可交付":"去主城")+"   "+X[city]+"  109  "+Z[city],301,51,here?MINT:PALE);
        r(12,63,290,1,BORDER);
        for(int j=0;j<8;j++){
            int k=j;boolean punched=(done&(1<<(city*8+j)))!=0;
            String s=(j==rush?"★ ":punched?"✓ ":"  ")+ALL[city*8+j].title();
            btn(s,12,68+j*18,114,16,order==j,()->{order=k;confirm=-1;life=0;});
        }
        Order o=ALL[n];boolean urgent=order==rush;
        t(o.title(),134,70,GOLD);
        rt(urgent?"加急":"普通",300,70,urgent?SALMON:PALE);
        para(o.reason(),134,84,168,3,PALE);
        part(121,o.part1(),o.ac());part(140,o.part2(),o.bc());
        int reward=o.seconds()+(urgent?o.seconds()/2:0);
        t("+"+words(reward)+"  ·  "+(city+1+(urgent?1:0))+" 枚联运戳",134,161,MINT);
        long wait=state.getLong("due"+n)-now;
        String hint=wait>0?"下班车 "+words((wait+19)/20):urgent?"加急截止 "+words((12000-now%12000+19)/20):"提交会消耗所列材料";
        t(hint,134,178,PALE);
        if(here&&wait<=0){
            btn(confirm==n?"确认扣除并交付":"提交货物",134,194,166,18,confirm==n,()->{
                if(confirm==n){confirm=-1;DeskWire.request(n);}else confirm=n;
            });
        }else btn(here?"查其他城市":"打开时之书 · 航线",134,194,166,18,false,()->{if(here)go(0);else Relay.request(Relay.OPEN,2);});
    }
    private void finale(){
        t("第十三号始发站",12,52,GOLD);
        int stage=state.getInt("stage");boolean end=state.getInt("end")>0;
        rt((end?"终章 ✓":"需通关")+"  /  "+(all(state.getInt("punches"))?"站印 ✓":"需三枚站印")+"  /  "+stage+" 段",302,52,PALE);
        box(12,67,90,89,BORDER,DARK);
        Ink.light(g,57,111,49,MINT,.4f,false);
        for(int y=0;y<7;y++)for(int x=0;x<7;x++){
            boolean edge=x==0||x==6||y==0||y==6;
            boolean corner=(x==0||x==6)&&(y==0||y==6);
            int col=corner?GOLD:edge?(x==3||y==3?MINT:0xff59677a):x==3&&y==3?SALMON:BLUE;
            r(19+x*11,73+y*11,10,10,col);
            if(corner||x==3&&y==3)Ink.seal(g,19+x*11,73+y*11,10,corner?18:6);
        }
        t("俯视  7 × 7",26,161,PALE);
        para("中心控制器。底座在下方一格，外圈 20 黑曜砖、四边中点 4 星砂嵌板。四角由下向上各加黄铜机壳、裂隙玻璃、报时钟。",110,69,191,4,INK);
        for(int i=0;i<6;i++){
            int j=i;btn((i<stage?"✓":"")+(i+1),110+i*32,121,29,16,index==i,()->index=j);
        }
        var step=Platform.STEPS[index];
        item(step.key(),110,142);t(step.title()+" · "+step.time()+" 秒",131,146,GOLD);
        t(crop(step.key().getDescription().getString(),169),131,158,MINT);
        t(step.fe()+" FE   "+step.mb()+" mB",110,172,PALE);
        r(12,184,290,1,BORDER);
        if(stage==6&&end)c(crop(Platform.EPILOGUE[state.getInt("end")],280),157,196,MINT);
        else para("从任意面输入时流和电力，持本阶段部件右击控制器。六段依次施工，人须留在 48 格内。",12,190,286,2,PALE);
    }
    @Override public boolean mouseClicked(double px,double py,int mouse){
        if(mouse==1){if(confirm!=-1)confirm=-1;else go(0);return true;}
        if(mouse==0)for(var b:buttons)if(b.contains((int)px-x,(int)py-y)){
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,1.15f));
            b.go().run();return true;
        }
        return super.mouseClicked(px,py,mouse);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(page==4)index=Math.floorMod(index+(delta<0?1:-1),6);
        else if(page!=0){order=Math.floorMod(order+(delta<0?1:-1),8);confirm=-1;}
        return true;
    }
}
