package cn.mukai.utline;

import cn.mukai.underneathtime.UnderneathTime;
import cn.mukai.underneathtime.client.Ink;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=RingLine.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class LineView implements BlockEntityRenderer<Platform> {
    private static final int BRIGHT=0xf000f0;
    private static final ResourceLocation METAL=RingLine.id("textures/block/carriage.png");
    private static final ModelLayerLocation STOCK=new ModelLayerLocation(RingLine.id("coach"),"stock");
    private static final RenderType ORBIT=RenderType.entityTranslucentEmissive(Ink.page("rite"),false);
    private static final RenderType LIGHT=RenderType.entityTranslucentEmissive(Ink.page("lumen"),false);
    private final ModelPart engine,moon,night,rail;
    private final net.minecraft.client.renderer.entity.ItemRenderer items;
    private final ItemStack orrery=new ItemStack(UnderneathTime.item("astrolabe"));
    public LineView(BlockEntityRendererProvider.Context ctx){
        ModelPart root=ctx.bakeLayer(STOCK);
        engine=root.getChild("engine");moon=root.getChild("moon");night=root.getChild("night");
        rail=root.getChild("rail");
        items=ctx.getItemRenderer();
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterLayerDefinitions e){
        e.registerLayerDefinition(STOCK,LineView::mesh);
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(RingLine.PLATFORM.get(),LineView::new);
    }
    private static CubeListBuilder stock(){
        return CubeListBuilder.create().texOffs(0,0).addBox(-6.6f,1,-2.83f,13.2f,1.2f,5.66f)
                .texOffs(0,32).addBox(-6.84f,.6f,-3f,13.68f,.4f,6)
                .texOffs(0,0).addBox(-7.66f,1.2f,-.4f,15.32f,.52f,.8f);
    }
    private static void wheels(PartDefinition m){
        for(int i=0;i<4;i++){
            var w=CubeListBuilder.create().texOffs(0,0).addBox(-1.21f,-1.21f,-.42f,2.42f,2.42f,.84f)
                .texOffs(0,32).addBox(-.92f,-.92f,-.49f,1.84f,1.84f,.98f)
                .texOffs(0,16).addBox(-.69f,-.69f,-.56f,1.38f,1.38f,1.12f)
                .texOffs(0,64).addBox(-.29f,-.29f,-.63f,.58f,.58f,1.26f);
            var wheel=m.addOrReplaceChild("wheel"+i,w,PartPose.offset(i%2==0?-4.03f:4.03f,2.33f,i<2?-2.59f:2.59f));
            wheel.addOrReplaceChild("tire",CubeListBuilder.create().texOffs(0,0).addBox(-1.21f,-1.21f,-.38f,2.42f,2.42f,.76f),
                PartPose.rotation(0,0,.7854f));
        }
    }
    private static LayerDefinition mesh(){
        MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
        var boiler=stock()
            .texOffs(0,16).addBox(-6.4f,-5,-2.8f,5.22f,5.6f,5.6f)
            .texOffs(0,80).addBox(-5.8f,-4.6f,-2.88f,4.0f,2.7f,5.76f)
            .texOffs(0,32).addBox(-4.08f,-4.83f,-2.96f,.48f,3.1f,5.92f)
            .texOffs(0,32).addBox(-6.87f,-5.45f,-3.28f,6.11f,.52f,6.56f)
            .texOffs(0,0).addBox(-6.9f,-5.87f,-3.12f,6.15f,.45f,6.24f)
            .texOffs(0,112).addBox(-1.18f,-2.9f,-1.92f,7.46f,3.5f,3.84f)
            .texOffs(0,16).addBox(-.95f,-3.4f,-1.51f,7.23f,.6f,3.02f)
            .texOffs(0,32).addBox(6.28f,-2.98f,-1.95f,.49f,3.58f,3.9f)
            .texOffs(0,0).addBox(6.78f,-2.53f,-1.55f,.35f,2.82f,3.1f)
            .texOffs(0,80).addBox(7.15f,-1.93f,-.77f,.38f,1.64f,1.54f)
            .texOffs(0,0).addBox(3.56f,-6.14f,-.79f,1.64f,3.08f,1.58f)
            .texOffs(0,32).addBox(3.23f,-6.37f,-1.12f,2.3f,.55f,2.24f)
            .texOffs(0,64).addBox(3.53f,-6.64f,-.83f,1.7f,.34f,1.66f)
            .texOffs(0,32).addBox(.48f,-4.42f,-.9f,1.69f,1.15f,1.8f);
        for(float xx:new float[]{-.61f,2.24f,5.4f})
            boiler.texOffs(0,32).addBox(xx,-3.46f,-1.97f,.33f,3.99f,3.94f);
        wheels(root.addOrReplaceChild("engine",boiler,PartPose.ZERO));
        for(int j=0;j<2;j++){
            var coach=stock().texOffs(0,j==0?16:48).addBox(-6.22f,-4.51f,-2.68f,12.44f,5.1f,5.36f)
                .texOffs(0,32).addBox(-6.46f,-4.88f,-2.85f,12.92f,.37f,5.7f)
                .texOffs(0,j==0?48:0).addBox(-6.6f,-5.34f,-3.11f,13.2f,.46f,6.22f)
                .texOffs(0,j==0?48:16).addBox(-6.2f,-5.74f,-2.3f,12.4f,.4f,4.6f)
                .texOffs(0,32).addBox(-6.31f,-.55f,-2.8f,12.62f,.41f,5.6f);
            for(int i=0;i<4;i++)
                coach.texOffs(0,32).addBox(-5.55f+2.9f*i,-4.11f,-2.74f,2.32f,2.98f,5.48f)
                        .texOffs(0,j==0?80:64).addBox(-5.32f+2.9f*i,-3.84f,-2.8f,1.86f,2.44f,5.6f);
            wheels(root.addOrReplaceChild(j==0?"moon":"night",coach,PartPose.ZERO));
        }
        var track=CubeListBuilder.create().texOffs(0,32).addBox(-2.58f,0,-.47f,5.16f,.56f,.94f)
               .texOffs(0,48).addBox(-2.64f,.57f,-.79f,5.28f,.45f,1.58f);
        root.addOrReplaceChild("rail",track,PartPose.ZERO);
        return LayerDefinition.create(mesh,128,128);
    }
    @Override public void render(Platform be,float dt,PoseStack m,MultiBufferSource b,int light,int overlay){
        if(be.getLevel()==null)return;
        double t=(be.getLevel().getGameTime()%72000+dt);
        boolean full=be.scene>0&&be.phase==5;
        float r=full?2.31f:1.47f;
        float scale=full?1f:.613f;
        float trackY=-.239f*scale;
        m.pushPose();
        m.translate(.5,1.37+Math.sin(t*.08)*.04,.5);
        m.mulPose(Axis.YP.rotation((float)(t*Math.PI/156)));
        m.mulPose(Axis.XP.rotationDegrees(12));
        float s=full?.86f:.56f;
        m.scale(s,s,s);
        items.renderStatic(orrery,ItemDisplayContext.FIXED,BRIGHT,OverlayTexture.NO_OVERLAY,m,b,be.getLevel(),0);
        m.popPose();
        if(!full&&!be.active&&be.scene==0)return;
        m.pushPose();m.translate(.5,1.93,.5);
        float tilt=full?9:13;
        m.mulPose(Axis.ZP.rotationDegrees(tilt));
        m.pushPose();
        m.translate(0,trackY-.023,0);
        m.mulPose(Axis.YP.rotation((float)(-t*Math.PI/544)));
        float size=r*1.18f;
        var pen=b.getBuffer(ORBIT);
        vertex(m,pen,-size,-size,0,0);vertex(m,pen,size,-size,1,0);
        vertex(m,pen,size,size,1,1);vertex(m,pen,-size,size,0,1);
        m.popPose();
        var paint=b.getBuffer(RenderType.entityCutoutNoCull(METAL));
        double a=t*(full?Math.PI/90:Math.PI/150);
        float length=r*2*(float)Math.PI/48;
        for(int i=0;i<48;i++){
            m.pushPose();
            m.mulPose(Axis.YP.rotation((float)(i*Math.PI/24)));
            m.translate(0,trackY,r);
            m.scale(length*16f/5.1f,-.8f*scale,.8f*scale);
            rail.render(m,paint,BRIGHT,OverlayTexture.NO_OVERLAY);m.popPose();
        }
        for(int j=0;j<(full?5:3);j++){
            m.pushPose();
            m.mulPose(Axis.YP.rotation((float)(a-j*.408)));m.translate(0,0,r);
            m.scale(scale,-scale,scale);
            var part=j==0?engine:j%2==1?moon:night;
            for(int i=0;i<4;i++)part.getChild("wheel"+i).zRot=(float)(t*.41-j*.57);
            part.render(m,paint,BRIGHT,OverlayTexture.NO_OVERLAY);
            m.popPose();
        }
        // Every spark follows the curve occupied by the chimney when it rose.
        // Use render time only, with no particle entities or packets to replicate.
        var glow=b.getBuffer(LIGHT);
        lamp(m,glow,tilt,a,scale*.48,scale*.071,r,.30f*scale,0xfff2b2,240);
        for(int i=0;i<13;i++){
            double f=((t*.024+i/13.)%1.);
            double spin=a-f*(full?1.34:.78);
            double x=scale*(.28+Math.cos(i*4.33)*.076*f);
            double z=r+Math.sin(i*1.472)*.19*f*scale;
            double y=scale*(.427+f*(.84+.24*Math.sin(i*2.64)));
            lamp(m,glow,tilt,spin,x,y,z,scale*(.086f+.08f*(float)f),
                    i%4==1?0xffdb9f:0xa5ebff,(int)(232*(1-f*f)));
        }
        if(full)for(int i=0;i<12;i++){
            double x=t*(Math.PI/126)+i*(Math.PI/6);
            float pulse=.5f+.5f*(float)Math.cos(i*7+t*Math.PI/31);
            lamp(m,glow,tilt,x,0,trackY,2.312,.089f+.096f*pulse,
                 i%3==0?0xffcd84:0xb3deff,(int)(110+85*pulse));
        }
        m.popPose();
    }
    private static void lamp(PoseStack m,VertexConsumer buf,float tilt,double yaw,double x,double y,double z,float size,int rgb,int alpha){
        m.pushPose();
        m.translate(x*Math.cos(yaw)+z*Math.sin(yaw),y,z*Math.cos(yaw)-x*Math.sin(yaw));
        m.mulPose(Axis.ZP.rotationDegrees(-tilt));
        m.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        for(int i=0;i<4;i++){
            int u=(i==0||i==3)?0:1,v=i<2?0:1;
            buf.vertex(m.last().pose(),(2*u-1)*size,(1-2*v)*size,0)
               .color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).uv(u,v)
               .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(BRIGHT)
               .normal(m.last().normal(),0,0,1).endVertex();
        }
        m.popPose();
    }
    private static void vertex(PoseStack m,VertexConsumer pen,float x,float z,float u,float v){
        pen.vertex(m.last().pose(),x,0,z).color(204,233,255,209).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(BRIGHT).normal(m.last().normal(),0,1,0).endVertex();
    }
}
