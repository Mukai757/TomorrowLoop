package cn.mukai.utline;

import cn.mukai.underneathtime.client.Ink;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import static java.lang.Math.*;

/** Decorative art behind the pack's title controls. Keep Forge's real buttons, key focus,
 * tooltips, legal text, loader branding and update logic. No changes to other screen types. */
@Mod.EventBusSubscriber(modid=RingLine.ID,value=Dist.CLIENT)
public final class Departure {
    private static final ResourceLocation PAINT=RingLine.id("textures/gui/observatory.png"),
        TITLE=RingLine.id("textures/gui/mark.png"),
        GLYPHS=RingLine.id("textures/gui/services.png");
    private static final int GOLD=0xffffdda3,ICE=0xffa4efff,WHITE=0xfff4f8ff;
    private static final String[] MOTTO={"最后一班车还在等你","愿你口袋里的明天永不见底",
            "一张旧车票，三座不眠的城","群星点亮时，第十三刻抵达","从矿港出发，开往所有明天"};
    private Departure(){}
    private interface Decor extends Renderable,GuiEventListener {
        @Override default void setFocused(boolean state){}
        @Override default boolean isFocused(){return false;}
        @Override default boolean isMouseOver(double x,double y){return false;}
    }
    private static final class Back implements Decor {
        final TitleScreen screen;
        final String message;
        boolean ready;
        int center,row;
        Back(TitleScreen t) {
            screen=t;
            message=MOTTO[(int)Math.floorMod(System.currentTimeMillis()/60000L,MOTTO.length)];
        }
        @Override public void render(GuiGraphics g,int mx,int my,float dt) {
            if(!ready)return;
            int w=screen.width,h=screen.height;
            // The native Forge footer remains on the underlying dark panorama.
            int bottom=h-51;
            int dw=max(w,(int)ceil(bottom*1852./849.)),dh=max(bottom,(int)ceil(w*849./1852.));
            int x=(int)((w-dw)*.73),y=(int)((bottom-dh)*.47);
            g.enableScissor(0,0,w,bottom);
            // Drop shadow text uses a positive depth bias. Begin the artwork with
            // a clean depth buffer in this rectangle only, before the real widgets.
            g.flush();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT,Minecraft.ON_OSX);
            Ink.picture(g,PAINT,x,y,dw,dh);
            g.fillGradient(0,bottom-max(23,h/8),w,bottom,0,0xff080f24);
            int boundary=min(w,center+158);
            for(int i=0;i<36;i++){
                int x0=(int)(i*(boundary/36.)),x1=(int)((i+1)*(boundary/36.));
                double f=min(1,(boundary-x0)/96.);
                g.fill(x0,0,x1,bottom,((int)(f*100)<<24)|0x040d24);
            }
            float sec=Ink.now();
            for(int i=1;i<=27;i++){
                int sx=x+(int)(dw*(.09+(i*.618033%1)*.87));
                int sy=y+(int)(dh*(.072+(i*.732051%1)*.65)+3*cos(sec*PI*.1+i));
                float pulse=.39f+.38f*(float)cos(sec*PI*(24+i)/90.+i*3.157);
                Ink.light(g,sx,sy,6+i%8,i%3==0?GOLD:WHITE,pulse,true);
            }
            int sx=x+(int)(dw*.812),sy=y+(int)(dh*.38);
            Ink.light(g,sx,sy,(int)(.07*dh),ICE,.37f+.23f*(float)cos(sec*PI*.5),false);
            Ink.light(g,sx,sy,(int)(.048*dh),WHITE,.79f,true);
            int mw=min((row-26)*1024/244,min(269,min(center*2-6,w-16))),mh=(int)(mw*244./1024.);
            int yy=max(2,row-mh-24);
            Ink.picture(g,TITLE,center-mw/2,yy,mw,mh);
            var font=Minecraft.getInstance().font;
            g.drawCenteredString(font,message,center,row-17,0xfff4e9d9);
            g.disableScissor();
        }
    }
    private static final class Trims implements Decor {
        final List<AbstractWidget> actions;
        private final Back back;
        Trims(List<AbstractWidget> widgets,Back back){actions=widgets;this.back=back;}
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float pt) {
            var font=Minecraft.getInstance().font;
            // Keep the focus and key narration on the real controls. Paint only the
            // primary columns and the three known pictograms of this pack.
            g.pose().pushPose();
            g.pose().translate(0,0,1);
            int i=0;
            for(var button:actions) {
                if(!button.visible)continue;
                int x=button.getX(),y=button.getY(),w=button.getWidth(),h=button.getHeight();
                boolean focus=button.active && button.isHoveredOrFocused();
                var msg=button.getMessage();
                int glyph=-1;
                if(w==20){
                    if(x==back.center-124 && y==back.row+84)glyph=0;
                    else if(x==back.center+104 && y==back.row+84)glyph=1;
                    else if(x==back.center-124 && y==back.row+24 && button.getClass().getSimpleName().equals("OpenCreateMenuButton"))glyph=2;
                }
                if(glyph<0 && (w<86 || !(button instanceof Button) || font.width(msg)>w-6))continue;
                int color=focus?GOLD:button.active?0xff9caed6:0xff59647d;
                g.fill(x,y,x+w,y+h,0xff0a122b);
                g.fillGradient(x+1,y+1,x+w-1,y+h-1,focus?0xff456596:0xff273965,focus?0xff182f50:0xff0d1836);
                g.renderOutline(x,y,w,h,color);
                g.fill(x+2,y+2,x+w-2,y+3,0x344cbcee);
                if(glyph>=0){
                    Ink.graphic(g,GLYPHS,x+1,y+1,18,18,48*glyph,0,48,48,144,48);
                    continue;
                }
                if(font.width(msg)<=w-17)for(int sign:new int[]{-1,1}){
                    int xx=sign<0?x+3:x+w-4;
                    g.fill(xx-1,y+h/2-1,xx+2,y+h/2+2,color);
                    int edge=sign<0?x:x+w-1;
                    g.fill(edge,y+3,edge+1,y+h-3,focus?GOLD:0xff485a89);
                    if(focus)Ink.light(g,xx,y+h/2,9,ICE,.93f,true);
                }
                if(w>=180) Ink.seal(g,x+12,y+(h-12)/2,12,i==0?6:2);
                int ink=button.active?focus?GOLD:WHITE:0xff94a2bf;
                g.drawString(font,msg,x+(w-font.width(msg))/2,y+(h-8)/2,ink,false);
                i++;
            }
            g.pose().popPose();
        }
    }
    @SubscribeEvent public static void before(ScreenEvent.Init.Pre e) {
        if(e.getScreen().getClass()==TitleScreen.class && !Minecraft.getInstance().isDemo())
            e.addListener(new Back((TitleScreen)e.getScreen()));
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void after(ScreenEvent.Init.Post e) {
        if(!(e.getScreen() instanceof TitleScreen screen))return;
        int w=screen.width,h=screen.height;
        if(w<318 || h<235)return;
        Back art=null;
        List<AbstractWidget> buttons=new ArrayList<>();
        int first=Integer.MAX_VALUE,rows=0;
        for(var listener:e.getListenersList()){
            if(listener instanceof Back bg)art=bg;
            if(listener instanceof AbstractWidget b && b.getY()>=h/4+42 && b.getY()<h/4+160
                    && b.getHeight()==20 && abs(b.getX()+b.getWidth()/2-w/2)<=128){
                if(b.getWidth()==200)rows++;
                first=min(first,b.getY());buttons.add(b);
            }
        }
        // Do not lay out another mod's replacement title screen.
        if(art==null || rows<2 || buttons.size()<5)return;
        art.center=w>=430?max(142,(int)(w*.248)):w/2;
        art.row=max(78,min(h-159,first+max(0,h-280)/6));
        for(var b:buttons){
            b.setX(b.getX()-w/2+art.center);
            b.setY(b.getY()-first+art.row);
        }
        art.ready=true;
        e.addListener(new Trims(buttons,art));
    }
}
