package cn.mukai.utline;

import cn.mukai.underneathtime.client.StarBrush;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.lang.invoke.*;
import java.util.*;
import static cn.mukai.underneathtime.client.StarBrush.*;
import static java.lang.Math.*;

/** Seven different stars above seven formed MMC structures.
 * Render-only, safe with the core alone, no controller capability or recipe writes.
 * Uses the actual block state for orientation and formation. The public isWorking()
 * animation signal is optional. Its absence still gives a valid idle ornament. */
@Mod.EventBusSubscriber(modid=RingLine.ID,value=Dist.CLIENT)
public final class Stations {
    private Stations(){}
    private record Layout(int id,int depth,int height,int color){}
    private static final Map<String,Layout> PLANS=Map.of(
            "ut_rain_controller",new Layout(0,2,7,0x79f2ff),
            "ut_tide_controller",new Layout(1,2,8,0xff9d56),
            "ut_loom_controller",new Layout(2,4,6,0xa1ffbd),
            "ut_archive_controller",new Layout(3,3,8,0xc2acff),
            "ut_binary_controller",new Layout(4,3,9,0xffdf91),
            "ut_horizon_controller",new Layout(5,5,10,0xff95ca),
            "ut_meridian_controller",new Layout(6,7,15,0xffda89));
    private static final int[] ORDER={0,1,-1,2,-2};
    private static final Map<BlockPos,Station> known=new LinkedHashMap<>();
    private static ClientLevel world;
    private static int index;
    private static final class Station {
        final BlockPos base;
        final Layout plan;
        final Direction back;
        final BlockState state;
        final Vec3 side,depth,top;
        final AABB bounds;
        MethodHandle signal;
        float energy,last;
        Station(BlockPos pos, BlockState state,Layout layout,BlockEntity be, Direction back){
            this.base=pos.immutable();this.plan=layout;this.state=state;this.back=back;
            depth=Vec3.atLowerCornerOf(back.getNormal());
            side=Vec3.atLowerCornerOf(back.getCounterClockWise().getNormal());
            top=Vec3.atBottomCenterOf(base).add(depth.scale(plan.depth)).add(0,plan.height,0);
            bounds=new AABB(top,top).inflate(plan.id==6?7:5);
            // Resolve just this signature. Enumerating every controller method would
            // force the JVM to resolve optional CraftTweaker symbols in other APIs.
            try{signal=MethodHandles.publicLookup().findVirtual(be.getClass(),"isWorking",
                        MethodType.methodType(boolean.class)).asType(MethodType.methodType(boolean.class,BlockEntity.class));}
            catch(ReflectiveOperationException | RuntimeException | LinkageError unavailable){signal=null;}
        }
        boolean energized(BlockEntity be){
            if(be==null||signal==null)return false;
            try{return (boolean)signal.invokeExact(be);}
            catch(ThreadDeath|VirtualMachineError fatal){throw fatal;}
            catch(Throwable unavailable){signal=null;return false;}
        }
        boolean powered;
        void tick(int tick){
            last=energy;
            if(tick%5==0)powered=energized(world.getBlockEntity(base));
            energy=powered?min(1,energy+.075f):max(0,energy-.046f);
        }
        Vec3 pos(double x,double y,double z){return top.add(side.scale(x)).add(0,y,0).add(depth.scale(z));}
    }
    @SubscribeEvent public static void update(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=world){known.clear();index=0;world=mc.level;}
        if(world==null||mc.player==null||mc.isPaused())return;
        if(mc.options.particles().get()==ParticleStatus.MINIMAL){known.clear();return;}
        BlockPos eye=mc.gameRenderer.getMainCamera().getBlockPosition();
        int tick=index;index=(index+1)%25000;
        if(tick%5==0)known.values().removeIf(s->s.base.distSqr(eye)>42*42 ||
                !world.hasChunkAt(s.base)||world.getBlockState(s.base)!=s.state);
        int x=(eye.getX()>>4)+ORDER[tick%5], z=(eye.getZ()>>4)+ORDER[tick/5%5];
        var chunk=world.getChunkSource().getChunk(x,z,ChunkStatus.FULL,false);
        if(chunk!=null&&known.size()<72) for(BlockEntity be:chunk.getBlockEntities().values()){
            BlockPos p=be.getBlockPos();
            if(known.containsKey(p)||p.distSqr(eye)>42*42)continue;
            var state=be.getBlockState();
            var key=ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if(key==null||!key.getNamespace().equals("modularmachinery"))continue;
            Layout plan=PLANS.get(key.getPath());if(plan==null)continue;
            var props=state.getBlock().getStateDefinition();
            if(!(props.getProperty("formed") instanceof BooleanProperty formed)||!state.getValue(formed))continue;
            if(!(props.getProperty("facing") instanceof DirectionProperty facing))continue;
            Direction back=state.getValue(facing).getOpposite();
            if(!back.getAxis().isHorizontal())continue;
            known.put(p,new Station(p,state,plan,be,back));
            if(known.size()>=72)break;
        }
        for(Station station:known.values())station.tick(tick);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || known.isEmpty() ||
           world==null || world!=Minecraft.getInstance().level)return;
        float dt=event.getPartialTick();
        double t=(world.getGameTime()%1728000L+dt)/20.;
        Vec3 camera=event.getCamera().getPosition();
        try(StarBrush brush=StarBrush.begin(event)){
            int count=0;
            for(Station station:known.values()){
                if(!event.getFrustum().isVisible(station.bounds))continue;
                double dist=station.top.distanceTo(camera);
                if(dist>37||dist<.53)continue;
                double a=min(1,min((37-dist)*.18,(dist-.53)*.56));
                double energy=station.last+dt*(station.energy-station.last);
                draw(brush,station,t+station.plan.id*1.47,energy,a);
                if(++count==10)break;
            }
        }
    }
    private static final double TWOPI=2*PI;
    private static Vec3 orbit(Vec3 c,double a,double r,double h){
        return c.add(cos(a)*r,h,sin(a)*r);
    }
    private static void spark(StarBrush pen,Vec3 p,double r,int hue,double d){
        pen.light(p,r*1.65,GLOW,hue,.57*d);
        pen.light(p,r,STAR,hue,.94*d);
        pen.light(p,r*.36,FLARE,WHITE,.87*d);
    }
    private static void draw(StarBrush b,Station s,double t,double e,double a){
        int hue=s.plan.color;
        double fade=a*(.73+e*.27),z=.08*sin(t*1.6);
        Vec3 center=s.pos(0,1.28+z,0);
        switch(s.plan.id){
            case 0->{ // Condensate collects in a suspended prism and rains into the open roof.
                b.disc(s.pos(0,.12,0),2.17,-t*.26,DIAL,hue,.77*fade);
                b.gem(center,.34,.72,t*.77,ICE,fade);
                for(int i=0;i<20;i++){
                    double angle=i*2.39996+t*.29;
                    double f=(t*.56+i*.382)%1;
                    Vec3 p=orbit(center,angle,1.22+.6*cos(i*3.21),1.48-2.5*f);
                    b.thread(p,p.add(0,.06+.13*f,0),.015,hue,fade*(1-f*.45));
                    spark(b,p,.115+.04*e,hue,fade);
                }
                b.ring(center,1.19,.26,t*.39,-t*.45,CIRCLE,WHITE,.69*fade);
            }
            case 1->{ // Two arcs link copper furnace and tide.
                for(int sign:new int[]{-1,1}){
                    Vec3 jet=s.pos(sign*2,.1,0);
                    int tint=sign==1?hue:ICE;
                    b.disc(jet,1.02,sign*t*.58,DIAL,tint,.84*fade);
                    Vec3 old=jet;
                    for(int i=1;i<=24;i++){
                        double f=i/24.;
                        Vec3 p=s.pos(sign*2*cos(PI*f/2),.12+1.17*f+1.14*sin(f*PI),sign*.36*sin(f*2*PI));
                        b.thread(old,p,.017,tint,.9*fade);
                        if(i%4==0)spark(b,p,.11,tint,fade);
                        old=p;
                    }
                    double u=t*.52%1;
                    spark(b,s.pos(sign*2*cos(PI*u/2),.12+1.17*u+1.14*sin(u*PI),sign*.36*sin(u*2*PI)),.37,tint,fade);
                }
                b.gem(center,.34,.56,t,GOLD,fade);
            }
            case 2->{ // A flying shuttle crosses a warp over the three woven beams.
                for(int k=-3;k<=3;k++){
                    Vec3 prev=s.pos(k*.55,.16,-3.0);
                    for(int i=1;i<=16;i++){
                        double f=i/16.,x=k*.55;
                        Vec3 p=s.pos(x,.16+sin(f*PI)*(.65+.24*sin(f*3*PI+t*2+k*PI)),6*f-3);
                        b.thread(prev,p,.021,k%2==0?hue:VIOLET,.83*fade);
                        prev=p;
                    }
                }
                for(int k=-1;k<=1;k++){
                    Vec3 q=s.pos(1.82*cos(t*1.6+2.1*k),1.20+z,k*1.79);
                    spark(b,q,.5,hue,fade);b.gem(q,.15,.31,t+k,ICE,fade);
                }
            }
            case 3->{ // Seven sheets on a rotating archive spindle.
                b.disc(s.pos(0,.06,0),2.26,t*.13,MAP,hue,.85*fade);
                for(int i=0;i<7;i++){
                    double ang=t*.45+i*TWOPI/7;
                    Vec3 p=orbit(center,ang,1.88,.31*sin(ang*3));
                    Vec3 u=new Vec3(-sin(ang)*.48,0,cos(ang)*.48);
                    b.sheet(p,u,new Vec3(0,.67,0),JEWEL,i==0?GOLD:hue,.9*fade);
                    b.thread(center,p,.008,hue,.69*fade);spark(b,p,.27,hue,fade);
                }
                b.gem(center,.33,.81,t*.74,VIOLET,fade);
            }
            case 4->{ // Twin optics and a luminous interference fringe.
                Vec3 focus=center.add(0,.28,0);
                for(int sign:new int[]{-1,1}){
                    int col=sign>0?hue:ICE;
                    Vec3 p=s.pos(sign*3,1.09+.26*cos(t*2+sign),0);
                    b.ring(p,1.88,PI*.39,t*.27,sign*t*.49,DIAL,col,.89*fade);
                    b.gem(p,.37,.67,sign*t,sign>0?GOLD:ICE,fade);b.shaft(p,focus,.086,col,.7*fade);
                    b.thread(p,focus,.018,WHITE,fade);
                }
                b.sheet(focus,s.depth.scale(1.16),new Vec3(0,1.16,0),MAP,WHITE,fade);
                spark(b,focus,1.08,hue,fade);
            }
            case 5->{ // Accretion disk and four wells.
                b.ring(center,2.76,.31,t*.21,t*.54,VORTEX,hue,.94*fade);
                b.ring(center,2.42,.78,-t*.23,-t*.66,CIRCLE,GOLD,.8*fade);
                b.gem(center,.44,.94,t,VIOLET,fade);
                for(int x:new int[]{-3,3})for(int y:new int[]{-3,3}){
                    Vec3 p=s.pos(x,.08,y);
                    Vec3 q=orbit(center,t*.67+atan2(y,x),2.3,0);
                    spark(b,q,.39,hue,fade);
                    b.thread(p,q,.024,hue,fade);b.thread(q,center,.012,WHITE,.6*fade);
                }
            }
            case 6->{ // The station clock inside an armillary sphere.
                center=s.pos(0,2.72+z,0);
                b.gem(center,.87,1.78,.52*t,ICE,fade);
                b.ring(center,4.38,.72,t*.21,.3*t,DIAL,hue,.93*fade);
                b.ring(center,3.54,-1.15,.5+t*.21,-.29*t,CIRCLE,ICE,.97*fade);
                b.ring(center,3.77,.11,-.31*t,-.38*t,CIRCLE,GOLD,.97*fade);
                b.disc(s.pos(0,.05,0),3.0,.24*t,MAP,WHITE,.8*fade);
                for(int i=0;i<12;i++){
                    Vec3 p=orbit(center,-t*.26+i*PI/6,3.16,i%2*.19);
                    spark(b,p,i%3==0?.55:.31,i%2==0?GOLD:WHITE,fade);
                }
            }
        }
        if(e>.01){
            Vec3 base=s.pos(0,-s.plan.height+.53,-.56);
            spark(b,base,.57,ICE,e*a);
            for(int i=0;i<12;i++){
                double u=(i*.629+t*.51)%1;
                Vec3 p=orbit(center,t*.81+i*2.4,.59+.24*u,2.43*u);
                spark(b,p,.28,hue,(1-u)*e*a);
            }
        }
    }
}
