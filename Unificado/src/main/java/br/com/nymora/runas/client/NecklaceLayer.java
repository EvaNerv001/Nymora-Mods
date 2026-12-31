package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.*;
import java.io.*;
import java.util.WeakHashMap;
import java.lang.Math;

public final class NecklaceLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private static final RenderType METAL=RenderType.entityCutoutNoCull(Runas.id("textures/entity/permanence.png"));
    private record Face(int group,int material,Vector3f[] vertices,Vector3f normal){}
    private static final Vector3f pivot=new Vector3f(),anchor=new Vector3f();
    private static Face[] faces;
    private static final Face[][] batches=new Face[4][];
    private static final WeakHashMap<AbstractClientPlayer,Swing> swings=new WeakHashMap<>();
    private static final class Swing {
        int tick=-1;
        float last,angle,speed;
        final Vector3f projected=new Vector3f();
        final Matrix4f inverse=new Matrix4f();
        boolean ready;
        float sample(AbstractClientPlayer p,float partial,float phase){
            if(p.tickCount!=tick){
                if(tick!=p.tickCount-1)last=angle=speed=0;
                tick=p.tickCount;last=angle;
                float target=.105f*p.walkAnimation.speed()*Mth.sin(p.walkAnimation.position()*.72f)
                    +Mth.clamp((float)(p.getY()-p.yOld)*.37f,-.13f,.13f);
                speed=(speed+.28f*(target-angle))*.68f;
                angle=Mth.clamp(angle+speed,-.16f,.16f);
            }
            return Mth.lerp(partial,last,angle)+(phase>0?.024f*Mth.sin(phase*.19f)*SpiritPath.smoother(phase/30):0);
        }
    }
    public static void register(EntityRenderersEvent.AddLayers event){
        try(var in=new DataInputStream(NecklaceLayer.class.getResourceAsStream("/assets/nymora_runas/permanence.bin"))){
            pivot.set(point(in));anchor.set(point(in));faces=new Face[in.readInt()];
            for(int i=0;i<faces.length;i++){
                int group=in.readUnsignedByte(),mat=in.readUnsignedByte();
                Vector3f[] v={point(in),point(in),point(in),point(in)};
                var normal=new Vector3f(v[1]).sub(v[0]).cross(new Vector3f(v[2]).sub(v[0])).normalize();
                faces[i]=new Face(group,mat,v,normal);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        for(int i=0;i<3;i++){
            int batch=i;
            batches[i]=java.util.Arrays.stream(faces).filter(f->(f.group>=3?1:f.group)==batch).toArray(Face[]::new);
        }
        batches[3]=fitChain(batches[0],true);
        batches[0]=fitChain(batches[0],false);
        for(var skin:event.getSkins()){
            PlayerRenderer renderer=event.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new NecklaceLayer(renderer));
        }
    }
    private static Face[] fitChain(Face[] chain,boolean armored){
        Face[] fitted=new Face[chain.length];
        for(int i=0;i<chain.length;i++){
            Face face=chain[i];
            Vector3f[] v=new Vector3f[4];
            for(int k=0;k<4;k++){
                v[k]=new Vector3f(face.vertices[k]);
                v[k].y=NecklaceFit.chainY(v[k].y,pivot.y,armored);
            }
            var normal=new Vector3f(v[1]).sub(v[0]).cross(new Vector3f(v[2]).sub(v[0])).normalize();
            fitted[i]=new Face(0,face.material,v,normal);
        }
        return fitted;
    }
    private static Vector3f point(DataInputStream in)throws IOException{return new Vector3f(in.readFloat(),-in.readFloat(),in.readFloat()).div(16);}
    private NecklaceLayer(PlayerRenderer renderer){super(renderer);}
    private static final float CEL_X=1f;
    /** Quanto o colar abre para a frente em cada modelo do Celestial (frente do peitoral: AL-01 4,75 px · AL-02 3,8 · AL-03 3,5 · AL-04 3,7 · AL-05 3,7; o peitoral normal = 3 com CHEST_DEPTH). */
    private static final float[] CEL_FRONT={4.75f,3.8f,3.5f,3.7f,3.7f};
    // o pingente do colar fica 2,7 px à frente do pescoço (permanence.bin): a escala em Z põe ele ENCOSTADO no peitoral de cada modelo (antes usava a regra do peitoral de ferro x1,34 e ficava 1-2 px solto no ar)
    private static float celZ(AbstractClientPlayer p){int m=etherealms.races.client.render.RaceLayer.celestialModel(p);return (CEL_FRONT[Math.max(0,m-1)]+.08f)/2.7f;}
    private static boolean celestial(AbstractClientPlayer p){return etherealms.races.client.render.RaceLayer.shape(p,"celestial");}
    public static void origin(net.minecraft.world.entity.LivingEntity actor,PoseStack ps,float partial){
        if(actor instanceof AbstractClientPlayer p&&Ascension.actorTime(p.getId(),partial)>=0){
            var motion=swings.computeIfAbsent(p,k->new Swing());
            ps.last().pose().invert(motion.inverse);
            motion.ready=false;
        }
    }
    static void locate(AbstractClientPlayer actor,Vector3f target,float yaw,float partial,float t){
        var motion=swings.computeIfAbsent(actor,k->new Swing());
        if(motion.ready&&motion.tick==actor.tickCount){
            motion.ready=false;
            target.set(motion.projected);
            return;
        }
        // First-person and culled players have no third-person layer. Use the same model-space pivot.
        float a=motion.sample(actor,partial,t);
        target.set(anchor).sub(pivot).rotateX(-Math.abs(a)*.48f).rotateZ(a).add(pivot);
        if(celestial(actor)){target.x*=CEL_X;target.z*=celZ(actor);}
        else if(!actor.getItemBySlot(EquipmentSlot.CHEST).isEmpty())target.z*=NecklaceFit.CHEST_DEPTH;
        target.mul(.9375f,-.9375f,-.9375f).add(0,1.501f*.9375f,0).rotateY(-yaw*Mth.DEG_TO_RAD);
    }
    @Override public void render(PoseStack ps,MultiBufferSource buffers,int light,AbstractClientPlayer actor,
        float stride,float amount,float partial,float time,float yaw,float pitch){
        int id=actor.getId();
        float t=Ascension.actorTime(id,partial);
        if(t<0){
            var mc=net.minecraft.client.Minecraft.getInstance();
            int range=Visuals.range();
            if(actor!=mc.player&&mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(actor.position())>range*range)return;
        }
        boolean worn=t>=0?Ascension.anchored(id):Permanence.worn(actor);
        if((!worn&&t<0)||actor.isInvisible())return;
        var motion=swings.computeIfAbsent(actor,k->new Swing());
        float angle=motion.sample(actor,partial,t);
        boolean armor=!actor.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        ps.pushPose();
        try{
            getParentModel().body.translateAndRotate(ps);
            boolean cel=celestial(actor);
            if(cel){ps.scale(CEL_X,1f,celZ(actor));armor=true;}   // Celestial: o peitoral do modelo vai até 4 px à frente (corpo normal = 2): o colar abre por cima da armadura
            else if(armor)ps.scale(1,1,NecklaceFit.CHEST_DEPTH);
            if(worn)draw(ps,buffers,light,armor?3:0,0);
            ps.translate(pivot.x,pivot.y,pivot.z);
            ps.mulPose(Axis.ZP.rotation(angle));
            ps.mulPose(Axis.XP.rotation(-Math.abs(angle)*.48f));
            ps.translate(-pivot.x,-pivot.y,-pivot.z);
            if(t>=0){
                ps.last().pose().transformPosition(anchor,motion.projected);
                motion.inverse.transformPosition(motion.projected);
                motion.ready=true;
            }
            if(worn){
                draw(ps,buffers,light,1,t);
                draw(ps,buffers,light,2,Convergence.energy(t));
            }
        }finally{ps.popPose();}
    }
    private static void draw(PoseStack ps,MultiBufferSource out,int light,int group,float energy){
        var pose=ps.last();
        var sink=out.getBuffer(METAL);
        if(group==2)light=LightTexture.pack(Math.max(LightTexture.block(light),9+Math.round(6*energy)),LightTexture.sky(light));
        for(var f:batches[group]){
            int packed=light;
            if(f.group>=3){
                float glow=Convergence.ornament(energy,f.group-3);
                packed=LightTexture.pack(Math.max(LightTexture.block(light),Math.round(15*glow)),LightTexture.sky(light));
            }
            int mat=f.material;
            if(group==2)mat=Math.min(11,mat+Math.round(energy*2));
            for(int k=0;k<4;k++){
                var v=f.vertices[k];
                float u=((mat%8)*8+(k>=2?7.95f:.05f))/64;
                float w=((mat/8)*8+(k==1||k==2?.05f:7.95f))/64;
                sink.addVertex(pose.pose(),v.x,v.y,v.z).setColor(-1).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(packed).setNormal(pose,f.normal.x,f.normal.y,f.normal.z);
            }
        }
    }
}
