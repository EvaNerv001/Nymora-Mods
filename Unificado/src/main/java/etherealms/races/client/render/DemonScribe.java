package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.entity.DemonSuccession;
import etherealms.races.entity.UnholyPortalEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Vector3f;
import static etherealms.races.client.render.ProfaneInk.*;

/** Deslocamento visual do modelo completo. Não move a hitbox nem muda a rotação do jogador. */
@EventBusSubscriber(modid=EtherealmsRaces.ID,value=Dist.CLIENT)
public final class DemonScribe {
    private static final Map<Integer,UnholyPortalEntity> active=new HashMap<>();
    private static final DustParticleOptions CHALK=new DustParticleOptions(new Vector3f(.63F,.24F,.16F),.37F);
    private static final DustParticleOptions EMBER=new DustParticleOptions(new Vector3f(.93F,.023F,.066F),.54F);
    private static final DustParticleOptions ASH=new DustParticleOptions(new Vector3f(.045F,.011F,.024F),.84F);
    private static void sparks(UnholyPortalEntity e){
        int t=(int)e.age(0);
        var level=e.level();
        if(t>6 && t<138 && t%2==0){
            int i=(t/2)%6;
            var wick=DemonSuccession.SOCKETS.get(i);
            float f=smooth(t-i*4,27,100),curve=.12F*Mth.sin(f*Mth.PI);
            double x=wick.getX()*(1-f)+wick.getZ()*curve,z=wick.getZ()*(1-f)-wick.getX()*curve;
            level.addParticle(EMBER,e.getX()+x,e.getY()+.066,e.getZ()+z,0,.014,0);
        }
        if(t<162 || t>=271)return;
        int n=t<188?1:t<213?4:2;
        float radius=.09F+.21F*smooth(t,173,204);
        for(int i=0;i<n;i++){
            float a=t*.31F+i*2.4F;
            double x=e.getX()+radius*Mth.sin(a),z=e.getZ()+radius*.77F*Mth.cos(a);
            level.addParticle(i==1?ASH:EMBER,x,e.getY()+.102,z,.011*Mth.sin(a),.021,.011*Mth.cos(a));
            if(i==1 && t%2==0)level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,x,
                e.getY()+.109,z,.009*Mth.sin(a),.029,.009*Mth.cos(a));
        }
    }
    private static Frame current;
    private static final Map<Integer,UnholyPortalEntity> witnessing=new HashMap<>();
    private static ModelPart writingArm;
    private static final Map<ModelPart,net.minecraft.client.model.geom.PartPose> saved=new java.util.IdentityHashMap<>();
    private static void restore(){
        saved.forEach(ModelPart::loadPose);
        saved.clear();
        current=null;
        writingArm=null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        active.clear();
        witnessing.clear();
        if(current!=null)restore();
        if(mc.level==null || mc.player==null)return;
        for(var player:mc.level.players()){
            if(!player.isAlive())continue;
            for(var e:mc.level.getEntitiesOfClass(UnholyPortalEntity.class,player.getBoundingBox().inflate(6),
                c->c.caster()==player.getId() && (c.phase()==DemonSuccession.WRITE || c.phase()==DemonSuccession.AWAKEN))){
                if(e.phase()==DemonSuccession.AWAKEN){
                    witnessing.put(e.caster(),e);
                    sparks(e);
                    if(player==mc.player)SuccessionRender.camera(e,mc.player);
                    break;
                }
                if(!player.isUsingItem() || !DemonSuccession.tools(player))continue;
                float t=e.age(0);
                if(t>=DemonSuccession.STROKES)continue;
                active.put(player.getId(),e);
                if(player==mc.player && t<10){
                    Vec3 center=e.position();
                    Vec3 view=player.position().subtract(center).multiply(1,0,1);
                    Vec3 direction=view.lengthSqr()<.01?new Vec3(0,0,1):view.normalize();
                    SummonCamera.start(e,e.caster(),e.born(),DemonSuccession.STROKES,time->{
                        float wide=smooth(time,217,284),close=smooth(time,15,45)*(1-wide);
                        Vec3 hand=world(e,time-3).add(world(e,time+3)).add(world(e,time).scale(2)).scale(.25).subtract(center);
                        Vec3 focus=hand.scale(.52*close).add(view.scale(.54*(1-smooth(time,0,39))));
                        Vec3 side=direction.yRot(.88F+1.42F*smooth(time,25,288));
                        return new SummonCamera.Shot(center.add(side.scale(3.4-1.05*close)).add(focus.scale(.56))
                            .add(0,2.32-.79*close+3.25*wide,0),center.add(focus).add(0,.34-.21*wide,0));
                    });
                }
                if(touching(t)){
                    Vec3 point=world(e,t);
                    for(int i=0;i<3;i++){
                        Vec3 dust=world(e,t-i*.25F);
                        mc.level.addParticle(CHALK,dust.x,dust.y+.033,dust.z,.006*(i-1),.018,.003);
                    }
                    if((int)t%6==0)mc.level.playLocalSound(point.x,point.y,point.z,
                        net.minecraft.sounds.SoundEvents.SAND_STEP,net.minecraft.sounds.SoundSource.PLAYERS,
                        .21F,1.28F+.16F*Mth.sin(t*.27F),false);
                }
                break;
            }
        }
    }

    public static boolean inView(AbstractClientPlayer p,net.minecraft.client.renderer.culling.Frustum view){
        var e=active.get(p.getId());
        return e!=null && !e.isRemoved() && p.level()==e.level() && e.phase()==DemonSuccession.WRITE
            && view.isVisible(e.getBoundingBox().inflate(1.2));
    }

    private record Frame(AbstractClientPlayer player,float t,float weight,int side,float shoulderY,
                         float shoulderZ,float reach,float roll,float wristX,float wristY,float wristZ,float lift,float step){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre event){
        if(!(event.getEntity() instanceof AbstractClientPlayer p) || RaceLayer.SCREEN_PASS || current!=null)return;
        var witness=witnessing.get(p.getId());
        if(witness!=null && !witness.isRemoved() && witness.phase()==DemonSuccession.AWAKEN){
            float pt=event.getPartialTick(),t=witness.age(pt);
            float weight=smooth(t,2,27)*(1-smooth(t,330,359));
            float yaw=(float)Math.toDegrees(Math.atan2(p.getX()-witness.getX(),witness.getZ()-p.getZ()
                    +(witness.getYRot()==0?1:-1)*smooth(t,246,280)));
            current=new Frame(p,t,weight,0,0,0,0,0,0,0,0,0,0);
            event.getPoseStack().pushPose();
            event.getPoseStack().mulPose(Axis.YP.rotationDegrees(weight*Mth.wrapDegrees(Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot)-yaw)));
            return;
        }
        var e=active.get(p.getId());
        if(e==null || e.isRemoved() || e.level()!=p.level() || e.phase()!=DemonSuccession.WRITE)return;
        float pt=event.getPartialTick(),t=e.age(pt);
        float motion=smooth(t,3,36)*(1-smooth(t,293,318));
        if(motion<=0)return;
        float w=smooth(t,16,39)*(1-smooth(t,290,308));
        int side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        float cadence=(t-40)*.94F;
        float pace=t-.98F*Mth.sin(cadence)*smooth(t,36,43)*(1-smooth(t,284,290));
        float step=Mth.sin(cadence*.5F),breath=Mth.sin(t*.16F);
        float advance=.56F*(1-smooth(t,24,40)+smooth(t,290,301));
        float shoulderY=13.85F+.21F*breath+.14F*step-advance;
        float shoulderZ=-8.85F+.28F*step;
        float reach=.79F+.11F*Mth.sin(t*.34F)+.045F*breath;
        // Filtra a base do corpo. As pequenas voltas e mudancas de direcao ficam no braco.
        float heading=angle(pace)+(e.getYRot()==0?0:Mth.PI);
        float unit=.9375F*p.getScale()/16;
        Vec3 target=world(e,t);
        Vec3 center=world(e,pace-1.6F).add(world(e,pace+1.6F)).add(world(e,pace).scale(2)).scale(.25);
        Vec3 delta=target.subtract(center);
        float across=(float)(-delta.x*Mth.cos(heading)+delta.z*Mth.sin(heading))/unit;
        float ahead=(float)(delta.x*Mth.sin(heading)+delta.z*Mth.cos(heading))/unit;
        reach=(float)Math.asin(Mth.clamp(Mth.sin(reach)+ahead/9,.37F,.94F));
        float vertical=9*Mth.cos(reach);
        float roll=(float)Math.asin(Mth.clamp(across/vertical,-.65F,.65F));
        float wristX=-5*side-vertical*Mth.sin(roll),wristZ=shoulderZ-9*Mth.sin(reach);
        float wristY=shoulderY+vertical*Mth.cos(roll);
        float lift=0;
        if(!touching(t) && t>=40 && t<290){
            float u=t<104?(t-100)/4:t<147?(t-143)/4:t<193?(t-187)/6:t<246?(t-242)/4:((t-246)%8-3.52F)/4.48F;
            lift=Mth.sin(Mth.PI*Mth.clamp(u,0,1))*1.8F;
        }
        current=new Frame(p,t,w,side,shoulderY,shoulderZ,reach,roll,wristX,wristY,wristZ,lift,step);
        float yaw=-heading*Mth.RAD_TO_DEG;
        float body=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
        float forward=(3.95F-wristZ)*unit,right=-wristX*unit;
        Vec3 at=target.subtract(Mth.sin(heading)*forward-Mth.cos(heading)*right,0,
                                    Mth.cos(heading)*forward+Mth.sin(heading)*right);
        Vec3 offset=at.subtract(p.getPosition(pt)).scale(motion);
        PoseStack ps=event.getPoseStack();
        ps.pushPose();
        ps.translate(offset.x,offset.y,offset.z);
        float turn=Mth.wrapDegrees(body-yaw);
        if(t>=290){
            float inward=(float)Math.toDegrees(Math.atan2(at.x-e.getX(),e.getZ()-at.z));
            turn=Mth.wrapDegrees(body-inward)+Mth.wrapDegrees(inward-yaw)*(1-smooth(t,290,307));
        }
        ps.mulPose(Axis.YP.rotationDegrees(turn*motion));
    }
    @SubscribeEvent public static void after(RenderPlayerEvent.Post event){
        if(current!=null && current.player==event.getEntity()){
            event.getPoseStack().popPose();
            restore();
        }
    }

    private static void part(ModelPart b,float w,float y,float z,float pitch,float yaw,float roll){
        b.y=Mth.lerp(w,b.y,y);b.z=Mth.lerp(w,b.z,z);
        b.xRot=Mth.lerp(w,b.xRot,pitch);b.yRot=Mth.lerp(w,b.yRot,yaw);b.zRot=Mth.lerp(w,b.zRot,roll);
    }
    public static void pose(AbstractClientPlayer p,PlayerModel<?> m){
        Frame f=current;
        if(f==null || f.player!=p)return;
        if(saved.isEmpty())for(ModelPart part:new ModelPart[]{m.body,m.head,m.leftArm,m.rightArm,m.leftLeg,m.rightLeg,
                m.hat,m.jacket,m.leftSleeve,m.rightSleeve,m.leftPants,m.rightPants})saved.put(part,part.storePose());
        float w=f.weight,t=f.t;
        if(f.side==0){
            float startle=smooth(t,41,53)*(1-smooth(t,54,83))+smooth(t,181,200)*(1-smooth(t,201,229));
            float welcome=smooth(t,271,303)*(1-smooth(t,321,352));
            float guard=smooth(t,50,122)*(1-smooth(t,209,270));
            float nod=welcome*Mth.sin((t-301)*.21F);
            float lean=.08F+.23F*welcome-.21F*startle;
            float z=-12*Mth.sin(lean),y=12-12*Mth.cos(lean);
            part(m.body,w,y,z,lean,0,0);
            part(m.head,w,y,z,.52F-.16F*smooth(t,201,233)+nod*.1F,.11F*Mth.sin(t*.071F),-.08F*welcome);
            part(m.rightArm,w,y+2,z,-.2F-.93F*guard-.61F*welcome-.32F*startle,-.15F,.18F+.23F*welcome);
            part(m.leftArm,w,y+2,z,-.18F-.56F*startle-.42F*welcome,.15F,-.18F-.19F*welcome);
            m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
            m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
            return;
        }
        float look=.08F*Mth.sin(t*.23F),lean=1.09F+.028F*f.step;
        part(m.body,w,f.shoulderY-.96F,f.shoulderZ-1.75F,lean,0,-.045F*f.side);
        part(m.head,w,f.shoulderY-1.12F,f.shoulderZ-2,.82F+look,-f.side*.32F,.055F*f.step);
        var arm=f.side>0?m.rightArm:m.leftArm;
        var free=f.side>0?m.leftArm:m.rightArm;
        writingArm=arm;
        arm.x=Mth.lerp(w,arm.x,-5*f.side);
        free.x=Mth.lerp(w,free.x,5*f.side);
        part(arm,w,f.shoulderY,f.shoulderZ,-f.reach,0,f.roll);
        float brace=.26F+.12F*f.step;
        float shift=f.step*f.step*(1.18F+Math.min(1,f.lift));
        float support=24-10*Mth.cos(brace)-2*Mth.sin(brace)-shift;
        part(free,w,support,f.shoulderZ+1.15F,0,0,-brace*f.side);
        float walking=smooth(t,0,12)*(1-smooth(t,310,320));
        for(int s=-1;s<=1;s+=2){
            ModelPart leg=s==1?m.rightLeg:m.leftLeg;
            float stride=s*f.step;
            float pitch=s==f.side?1.26F+.065F*stride:-1.17F+.095F*stride;
            float y=24-12*Mth.cos(pitch)-2*Mth.abs(Mth.sin(pitch))-.64F*Math.max(0,s*Mth.cos((t-40)*.47F));
            leg.xRot+=walking*(1-w)*stride*.56F;
            part(leg,w,y,.86F*stride,pitch,s*.22F,s*.04F);
        }
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }

    // Ponta do cinzel (59,4) e empunhadura (32,28) na textura original de 64 px.
    public static boolean pen(LivingEntity actor,ItemStack tool,HumanoidArm hand,PoseStack ps,MultiBufferSource buf,int light){
        Frame f=current;
        if(f!=null && f.player==actor && f.side!=0 && hand!=actor.getMainArm() && f.weight>.2F)return true;
        if(f==null || writingArm==null || f.player!=actor || hand!=actor.getMainArm() || f.weight<=0)return false;
        float v=f.weight;
        var arm=writingArm;
        var grip=new Vector3f(0,9,0).rotateX(arm.xRot).rotateY(arm.yRot).rotateZ(arm.zRot);
        grip.add(arm.x,arm.y,arm.z);
        float dy=Mth.lerp(v,4.2F,24.016F-.32F/actor.getScale()-f.lift-f.wristY);
        float dz=3.95F;
        float scale=.66F;
        float slide=Mth.sqrt(dy*dy+dz*dz)*4/(scale*Mth.sqrt(27*27+24*24))-1;
        ps.pushPose();
        ps.translate(grip.x/16,grip.y/16,grip.z/16);
        ps.mulPose(Axis.YP.rotationDegrees(90));
        ps.mulPose(Axis.ZP.rotation((float)(Math.atan2(dy,dz)-Math.atan2(24,27))));
        ps.scale(scale,scale,scale);
        ps.translate(slide*27/64,-.0625+slide*24/64,0);
        Minecraft.getInstance().getItemRenderer().renderStatic(tool,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,
            ps,buf,actor.level(),actor.getId());
        ps.popPose();
        return true;
    }
    private DemonScribe(){}
}
