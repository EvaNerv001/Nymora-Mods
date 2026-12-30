package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.mojang.blaze3d.vertex.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CircleRenderer implements BlockEntityRenderer<CircleEntity> {
    private static ResourceLocation texture(String name){return Runas.id("textures/ritual/"+name+".png");}
    static final ResourceLocation RIM=texture("rim"),OUTER=texture("red_circle_outer_runes"),
        INNER=texture("red_circle_inner_runes"), CORE=texture("red_circle_core"), MASK=texture("circle_mask"),
        WAVE=texture("wave"),CREST=texture("crest"),BOND=texture("bond"),
        NODES=texture("nodes"),FLOW=texture("flow");
    static final ResourceLocation[] RUNES=new ResourceLocation[6];
    static {for(int i=0;i<6;i++)RUNES[i]=Runas.id("textures/codex/l"+i+".png");}
    public CircleRenderer(BlockEntityRendererProvider.Context ctx){}
    @Override public int getViewDistance(){return Visuals.range();}
    @Override public boolean shouldRenderOffScreen(CircleEntity e){return false;}
    @Override public AABB getRenderBoundingBox(CircleEntity e){return new AABB(e.getBlockPos()).inflate(5,4,5);}
    @Override public void render(CircleEntity e,float partial,PoseStack ps,MultiBufferSource out,int packedLight,int overlay){
        if(e.words()<5)return;
        ps.pushPose();ps.translate(.5,.017,.5);
        try{
            var pos=e.getBlockPos();
            float phase=Ascension.at(pos,partial);
            float wake=phase<0?-1:Ascension.wake(pos,partial);
            float idle=.85f+.026f*(float)Math.sin((e.getLevel().getGameTime()+(double)partial)*.06);
            Ascension.charge(pos,partial,charge);
            ink.ritual(ps,out,packedLight,idle,wake,phase,charge.tick,charge.fade,
                phase<0?0:Ascension.corruption(pos,partial),phase>=0&&Ascension.anchoredAt(pos));
        }finally{ps.popPose();}
    }
    private final InkScore ink=new InkScore();
    private final Ascension.Charge charge=new Ascension.Charge();
    static void horizontal(PoseStack ps,MultiBufferSource out,ResourceLocation tex,float r,float alpha){
        horizontal(ps,out,tex,r,alpha,LightTexture.FULL_BRIGHT);
    }
    private static void horizontal(PoseStack ps,MultiBufferSource out,ResourceLocation tex,float r,float alpha,int light){
        tinted(ps,out,tex,r,alpha,light,0xffffff);
    }
    private static void tinted(PoseStack ps,MultiBufferSource out,ResourceLocation tex,float r,float alpha,int light,int tint){
        if(alpha<=0)return;
        var c=out.getBuffer(RenderType.entityTranslucent(tex));
        var p=ps.last();int a=(int)(alpha*255);
        v(c,p,-r,0,-r,0,0,a,light,tint);
        v(c,p,-r,0,r,0,1,a,light,tint);
        v(c,p,r,0,r,1,1,a,light,tint);
        v(c,p,r,0,-r,1,0,a,light,tint);
    }
    private static void v(VertexConsumer c,PoseStack.Pose p,float x,float y,float z,float u,float v,int a,int light){
        v(c,p,x,y,z,u,v,a,light,0xffffff);
    }
    private static void v(VertexConsumer c,PoseStack.Pose p,float x,float y,float z,float u,float v,int a,int light,int tint){
        c.addVertex(p.pose(),x,y,z).setColor((Math.clamp(a,0,255)<<24)|(tint&0xffffff)).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,1,0);
    }
}
