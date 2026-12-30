package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import java.util.IdentityHashMap;
import static br.com.nymora.runas.ScribeMotion.*;

/** Scoped to a single entity draw, including the original model's sleeves and armour copies. */
public final class ScribePose {
    private static final net.minecraft.resources.ResourceLocation BOOK=Runas.id("textures/codex/floating.png");
    private static ScribePose current;
    private final IdentityHashMap<ModelPart,Float> joints=new IdentityHashMap<>();
    private final IdentityHashMap<ModelPart,float[]> before=new IdentityHashMap<>();
    private PlayerModel<?> model;
    private final LivingEntity actor;
    private final float t;
    private static final java.util.Map<java.util.UUID,DistortionPreset> bodies=new java.util.HashMap<>();
    static void clearBodies(){bodies.clear();}
    static void sync(RuneNet.Body packet){
        if(packet.preset().isEmpty())bodies.remove(packet.player());
        else bodies.put(packet.player(),DistortionPreset.valueOf(packet.preset()));
    }
    private DistortionPreset preset;
    private float exchangeTime=1;
    private boolean casting,returning,ordinary;
    private float breathTime;
    private ScribePose(LivingEntity actor,float time){this.actor=actor;t=time;}

    public static ScribePose enter(LivingEntity entity,float partial){
        ScribePose previous=current;
        float t=entity instanceof net.minecraft.client.player.AbstractClientPlayer?
            RunasClient.writing(entity.getId(),partial):0;
        current=t>0&&entity.isAlive()&&entity.isUsingItem()&&entity.getUseItem().is(Runas.CHISEL.get())
            &&entity.getOffhandItem().is(Runas.BOOK.get())?new ScribePose(entity,t):null;
        if(current==null&&entity instanceof net.minecraft.client.player.AbstractClientPlayer&&entity.isAlive()){
            float cast=Ascension.actorTime(entity.getId(),partial);
            if(cast>=0&&cast<140){
                current=new ScribePose(entity,cast);
                current.casting=true;
                current.breathTime=entity.tickCount+partial;
            }else{
                float u=Ascension.arrivalProgress(entity.getId(),partial);
                if(u>=0&&u<1){
                    current=new ScribePose(entity,u);
                    current.returning=true;
                }
            }
        }
        if(entity instanceof net.minecraft.client.player.AbstractClientPlayer&&entity.isAlive()){
            var preset=bodies.get(entity.getUUID());
            if(preset!=null){
                if(current==null){
                    current=new ScribePose(entity,1);
                    current.ordinary=true;
                }
                current.preset=preset;
                if(Ascension.distorted(entity.getId()))
                    current.exchangeTime=Math.clamp(Ascension.arrivalProgress(entity.getId(),partial),0,1);
            }
        }
        return previous;
    }
    public static void leave(ScribePose previous){
        var pose=current;
        current=previous;
        if(pose!=null)pose.before.forEach((part,v)->{
            part.setPos(v[0],v[1],v[2]);part.setRotation(v[3],v[4],v[5]);
        });
    }
    private void save(ModelPart p){
        if(!before.containsKey(p))before.put(p,new float[]{p.x,p.y,p.z,p.xRot,p.yRot,p.zRot});
    }
    public static float bend(ModelPart part){
        if(current==null)return 0;
        Float a=current.joints.get(part);
        return a==null?0:a;
    }
    public static void copy(ModelPart dst,ModelPart src){
        if(current==null||!current.before.containsKey(src))return;
        current.save(dst);
        Float a=current.joints.get(src);
        if(a!=null)current.joints.put(dst,a);
    }
    private void set(ModelPart p,float x,float y,float z,float pitch,float yaw,float roll,float mix){
        save(p);
        p.setPos(Mth.lerp(mix,p.x,x),Mth.lerp(mix,p.y,y),Mth.lerp(mix,p.z,z));
        p.setRotation(Mth.lerp(mix,p.xRot,pitch),Mth.lerp(mix,p.yRot,yaw),Mth.lerp(mix,p.zRot,roll));
    }
    public static boolean apply(PlayerModel<?> m,LivingEntity actor){
        if(current==null||current.actor!=actor)return false;
        if(current.returning)current.recover(m);
        else if(current.casting)current.crossing(m);
        else if(!current.ordinary)current.pose(m);
        if(current.preset!=null)current.distort(m);
        return true;
    }
    // Neutral centres in model pixels. Add offsets to the animated pivots, never swap model parts.
    private static final float[] CX={-1.9f,1.9f,0,-5,5,0}, CY={18,18,6,6,6,-4};
    private void distort(PlayerModel<?> m){
        float u=exchangeTime;
        float react=ramp(u,.76f,.84f)*(1-ramp(u,.91f,1));
        float balance=ramp(u,.79f,.865f)*(1-ramp(u,.865f,.985f));
        float scan=ramp(u,.84f,.935f);
        float look=preset.destination(5)==0?1:-1;
        for(int i=0;i<6;i++){
            ModelPart part=switch(i){
                case 0->m.rightLeg;case 1->m.leftLeg;case 2->m.body;
                case 3->m.rightArm;case 4->m.leftArm;default->m.head;
            };
            save(part);
            int to=preset.destination(i);
            float k=DistortionPreset.exchange(u,i);
            float arc=4*k*(1-k);
            float impact=DistortionPreset.recoil(u,i);
            float hover=DistortionPreset.alignment(u,i)+.36f*arc;
            float sign=(i==0||i==3||i==5)?-1:1;
            float dx=CX[to]-CX[i],dy=CY[to]-CY[i];
            if(preset==DistortionPreset.HEAD_DISPLACED&&i==5){dx=8;dy=2;}
            if(preset==DistortionPreset.INVERTED_TORSO&&i==2){part.zRot+=k*Mth.PI;dy=12;}
            if(preset==DistortionPreset.BACKWARD_LIMBS&&i!=2&&i!=5)part.yRot+=sign*k*Mth.PI;
            if(preset==DistortionPreset.CHAOTIC_RECONSTRUCTION&&i==2)part.yRot+=k*Mth.PI;
            float path=arc*(to==i?1:4);
            float seat=k+.042f*impact;
            part.x+=dx*seat+sign*(hover*(i==2?0:2.6f)+path);
            part.y+=dy*seat-hover*(i==5?4:1.4f)-path*.65f;
            part.z+=path*(i<3?-1:1)+sign*impact*.38f+hover*Mth.sin(i*2.4f+u*24);
            part.zRot+=sign*(hover*.15f+arc*.23f);
            if(i==2)part.zRot+=look*(.13f*react-.21f*balance);
            if(i<2)part.xRot+=sign*balance*.18f;
            if(i==5){
                part.xRot+=react*(to<2?-.4f:.54f);
                part.yRot+=look*react*(.52f-.82f*scan);
                part.zRot+=look*.14f*balance;
            }
            if(i==3||i==4){
                part.zRot+=sign*(.28f*react+.23f*balance);
                part.xRot-=react*(i==3?.55f:.29f);
            }
        }
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }

    private void recover(PlayerModel<?> m){
        var cut=Ascension.cut(actor.getId());
        float w=1-ramp(t,cut.shortTrip()?.47f:.76f,1);
        if(cut.shortTrip())w*=cut==TravelCut.RETURN?.38f:.66f;
        boolean normal=!Ascension.distorted(actor.getId())&&!cut.shortTrip();
        float inspect=normal?Reassembly.inspection(t):Ascension.distorted(actor.getId())?0:ramp(t,.53f,.72f)*(1-ramp(t,.77f,.95f));
        float settle=normal?ramp(t,.78f,.89f)*(1-ramp(t,.89f,1)):0;
        if(normal)w=1-ramp(t,.85f,1);
        float lean=.13f+.065f*ramp(t,.42f,.71f)+.075f*settle;
        float neck=12-12*Mth.cos(lean),z=-12*Mth.sin(lean);
        set(m.body,0,neck,z,lean,0,0,w);
        float glance=normal?inspect*(.22f-.39f*ramp(t,.76f,.88f)):0;
        set(m.head,0,neck,z,.51f-.42f*ramp(t,.74f,.96f)+.23f*settle,-.08f+glance,0,w);
        for(int side=-1;side<=1;side+=2){
            var arm=side>0?m.rightArm:m.leftArm;
            set(arm,-side*5,neck+2,z+2*Mth.sin(lean),-.26f-.53f*inspect,-side*.26f*inspect,side*(.61f-.20f*ramp(t,.48f,.77f)),w);
            joints.put(arm,-(.34f+.63f*inspect)*w);
            var leg=side>0?m.rightLeg:m.leftLeg;
            float brace=settle*(side>0?.22f:.14f);
            set(leg,-side*1.9f,12,0,-brace,0,side*.075f,w);
            if(normal)joints.put(leg,2*brace*w);
        }
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }

    // Root stays at the hips. TravelLift supplies the world-space displacement.
    private void crossing(PlayerModel<?> m){
        var cut=Ascension.cut(actor.getId());
        boolean fatal=Ascension.fatal(actor.getId());
        if(cut.shortTrip()){
            briefCrossing(m,cut);
            necklaceGesture(m,Ascension.anchored(actor.getId()));
        }else conduct(m,Ascension.anchored(actor.getId()));
        if(fatal&&t>114)collapse(m);
        copyLayers(m);
    }

    private void conduct(PlayerModel<?> m,boolean equipped){
        float w=ramp(t,0,17)*(1-ramp(t,122,140));
        float read=ramp(t,1,15)*(1-ramp(t,24,49));
        float brace=ramp(t,9,22)*(1-ramp(t,22,40));
        float lift=ramp(t,22,66);
        float gather=ramp(t,49,78)*(1-ramp(t,104,123));
        float seek=equipped?0:ramp(t,74,87)*(1-ramp(t,89,101));
        float sag=equipped?0:ramp(t,89,104)*(1-ramp(t,105,121));
        float recoil=equipped?ramp(t,104,109)*(1-ramp(t,109,118)):0;
        float release=ramp(t,109,122);
        float breath=Mth.sin(breathTime*.126f);
        float lean=.14f*read+.055f*brace-.105f*lift+.19f*gather+.12f*sag-.12f*recoil+.018f*breath;
        float twist=-.095f*read+.13f*gather-.12f*seek;
        float hip=12+.36f*brace;
        float neck=hip-12*Mth.cos(lean),front=-12*Mth.sin(lean);
        set(m.body,0,neck,front,lean,twist,.04f*(brace-seek),w);
        // The gaze anticipates the hand. Hold a quiet breath while waiting for the reply.
        float track=ramp(t,17,34)*(1-ramp(t,47,65));
        float chest=ramp(t,40,66)*(1-ramp(t,103,118));
        set(m.head,0,neck,front,.65f*read+.32f*track+.63f*chest+.10f*sag-.21f*release,
            .18f*read+.29f*track*Mth.sin((t-22)*.14f)+.37f*seek+.027f*breath,
            .056f*read-.12f*seek-.055f*recoil,w);
        for(int side=-1;side<=1;side+=2){
            boolean right=side>0;
            var arm=right?m.rightArm:m.leftArm;
            var leg=right?m.rightLeg:m.leftLeg;
            float open=ramp(t,right?19:24,right?52:59);
            float fold=right?gather:ramp(t,63,94)*(1-ramp(t,107,127));
            float residual=Mth.sin(breathTime*.091f+side*1.26f)*lift;
            float roll=.11f+.16f*brace+open*(.79f+.046f*residual)
                -(right?.73f:.43f)*fold+.21f*seek+.18f*release;
            float pitch=-.14f-.20f*read-.13f*open-(right?.12f:.46f)*fold-.36f*seek+.09f*residual;
            float shoulder=neck+2*Mth.cos(lean)-.38f*open-.54f*sag+.14f*residual;
            set(arm,-side*5,shoulder,front+2*Mth.sin(lean)+side*5*twist,
                pitch,side*(.12f*open-(right?.57f:.24f)*fold+.43f*seek),side*roll,w);
            float elbow=.13f+.17f*brace+.21f*open+(right?1.18f:.44f)*fold-.21f*seek;
            joints.put(arm,-w*elbow);
            float drift=ramp(t,right?25:34,right?66:79);
            float heel=ramp(t,right?12:17,right?24:30)*(1-ramp(t,31,48));
            float knee=.12f*heel+.27f*brace+drift*((right?.38f:.10f)+.044f*residual+.09f*gather);
            set(leg,-side*1.9f,hip,0,-knee,side*.08f*lift,side*.093f*lift,w);
            joints.put(leg,w*(.54f*brace+drift*((right?.57f:.32f)+.05f*residual+.14f*gather)));
        }
    }

    private void necklaceGesture(PlayerModel<?> m,boolean equipped){
        boolean direct=Ascension.cut(actor.getId())==TravelCut.RETURN;
        float w=direct?.62f*ramp(t,28,76)*(1-ramp(t,86,122)):ramp(t,46,72)*(1-ramp(t,101,120));
        float glance=equipped?0:ramp(t,78,88)*(1-ramp(t,94,104));
        m.head.xRot=Mth.lerp(w,m.head.xRot,.66f+.11f*glance);
        m.head.yRot=Mth.lerp(w,m.head.yRot,.32f*glance+.06f*Mth.sin(t*.15f));
        var hand=m.rightArm;
        hand.xRot=Mth.lerp(w,hand.xRot,-.38f-.42f*glance);
        hand.zRot=Mth.lerp(w,hand.zRot,.19f+.17f*glance);
        hand.yRot=Mth.lerp(w,hand.yRot,-.43f+.41f*glance);
        joints.put(hand,Mth.lerp(w,bend(hand),-1.55f-.17f*glance));
        if(!equipped){
            float sag=ramp(t,89,102)*(1-ramp(t,104,119));
            m.body.xRot+=sag*.115f;m.head.xRot+=sag*.14f;
            m.leftArm.y-=w*.55f;
            hand.y-=w*.72f;
            m.head.zRot-=.12f*glance;
        }
    }
    private void briefCrossing(PlayerModel<?> m,TravelCut cut){
        boolean direct=cut==TravelCut.RETURN,known=cut==TravelCut.KNOWN;
        boolean anchor=Ascension.anchored(actor.getId());
        float w=cut.frame(t);
        float gather=direct?ramp(t,14,80):ramp(t,39,94);
        float push=direct?ramp(t,80,129):ramp(t,93,122);
        float draw=gather*(1-push);
        float offer=anchor&&!direct?ramp(t,6,31)*(1-ramp(t,29,63)):0;
        float span=direct?.13f:known?.39f:.74f;
        float lean=(direct?.11f:.17f)*(1-gather)-.085f*push;
        float neck=12-12*Mth.cos(lean),front=-12*Mth.sin(lean);
        set(m.body,0,neck,front,lean,.09f*offer,0,w);
        set(m.head,0,neck,front,.47f*(1-gather)+(anchor?.33f:.15f)*draw-.18f*push,
            .24f*offer,0,w);
        for(int side=-1;side<=1;side+=2){
            var arm=side>0?m.rightArm:m.leftArm;
            var leg=side>0?m.rightLeg:m.leftLeg;
            float present=side>0?offer:0;
            float sweep=direct?(side>0?.83f:.26f):known?(side>0?.86f:.59f):.93f;
            set(arm,-5*side,2+neck,front,-.23f-present*.52f-sweep*draw,
                side*.21f*draw,side*(.12f+span*(1-.72f*draw)),w);
            joints.put(arm,-w*(.21f+.32f*present+.48f*draw));
            float flex=(side>0?.28f:.09f)*ramp(t,23,71)*(direct?.45f:1);
            set(leg,-side*1.9f,12,0,-flex,0,side*span*.13f,w);
            joints.put(leg,w*flex*1.62f);
        }
    }

    private static void copyLayers(PlayerModel<?> m){
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }

    private void collapse(PlayerModel<?> m){
        float loss=ramp(t,114,120),reach=ramp(t,114,119)*(1-ramp(t,123,130));
        float fall=Rupture.fall(t),fold=ramp(t,122,136);
        float recoil=Rupture.snap(t,2)*(1-ramp(t,113,123));
        float tremor=.06f*Mth.sin(.52f*t)*(1-fall);
        float settle=ramp(t,129,138);
        float lean=.12f+reach*.17f-.34f*recoil+1.01f*fold+.20f*settle+tremor;
        float kneeAngle=Mth.lerp(settle,thigh(fall),1.565f);
        float hip=hip(fall)+6*(Mth.cos(thigh(fall))-Mth.cos(kneeAngle));
        float neck=hip-12*Mth.cos(lean),front=-12*Mth.sin(lean);
        set(m.body,0,neck,front,lean,.12f*reach,tremor,loss);
        set(m.head,0,neck,front,.19f-.49f*reach-.37f*recoil+1.16f*fold+.18f*settle,-.12f*reach,.16f*fold,loss);
        for(int s=-1;s<=1;s+=2){
            var arm=s>0?m.rightArm:m.leftArm;
            var leg=s>0?m.rightLeg:m.leftLeg;
            float grasp=s>0?reach:ramp(t,117,122)*(1-ramp(t,124,130))*.84f;
            set(arm,-5*s,neck+2*Mth.cos(lean),front+2*Mth.sin(lean),
                -.18f-1.03f*grasp+.23f*recoil-1.08f*fold-.22f*settle,.12f*s,
                s*(.52f-.91f*grasp+.17f*recoil-.22f*fall),loss);
            joints.put(arm,Mth.lerp(loss,bend(arm),-.40f-.94f*grasp+.28f*settle));
            float thigh=kneeAngle-.22f*(1-fall)*(s>0?1:.24f);
            set(leg,-s*2.15f,hip,0,thigh,0,s*.07f*(1-fall),loss);
            joints.put(leg,Mth.lerp(loss,bend(leg),shin(fall)-thigh+.27f*(1-fall)));
        }
    }

    private void pose(PlayerModel<?> m){
        model=m;
        boolean right=actor.getMainArm()==HumanoidArm.RIGHT;
        float side=right?1:-1;
        float k=kneel(t),w=weight(t),read=consult(t),down=reach(t),stroke=sweep(t);
        float lean=k*(.32f+.245f*down+.035f*sweep(t-.012f)+.012f*Mth.sin(28*t));
        float twist=side*(.115f*stroke-.14f*read);
        float shift=side*(.92f*k-.76f*ramp(t,.008f,.061f)*(1-ramp(t,.063f,.146f)));
        float hip=hip(k),back=1.15f*k;
        float neck=hip-12*Mth.cos(lean),front=back-12*Mth.sin(lean);
        var knee=right?m.rightLeg:m.leftLeg;
        var support=right?m.leftLeg:m.rightLeg;
        set(knee,-side*(1.9f+.65f*k),hip,back,thigh(k),-.08f*side*k,0,w);
        set(support,side*(1.9f+.95f*k),hip,back,support(k),-.22f*side*k,0,w);
        joints.put(knee,w*(shin(k)-thigh(k)));
        joints.put(support,-w*support(k));
        set(m.body,shift,neck,front,lean,twist,.028f*side*k,w);
        set(m.head,shift,neck,front,.42f+.30f*k+.1f*read-.28f*ramp(t,.845f,.906f),
            side*(.26f*down-.61f*read+.15f*sweep(t+.009f)),side*(.09f*read+.032f*k),w);
        float shoulder=neck+2*Mth.cos(lean),z=front+2*Mth.sin(lean);
        var brush=right?m.rightArm:m.leftArm;
        var book=right?m.leftArm:m.rightArm;
        float prep=ramp(t,.005f,.07f)*(1-ramp(t,.115f,.208f));
        float pressure=flick(t);
        set(brush,shift-side*(5+.24f*k),shoulder+.5f*down+.19f*stroke*down,z+5*side*twist,
            -.38f-.55f*prep-.04f*stroke-pressure,side*(.08f+.20f*stroke),side*(.17f+.12f*stroke),w);
        set(book,shift+side*(5+.3f*k),shoulder,z-5*side*twist,
            -.89f-.23f*read+.022f*Mth.sin(t*22),-.15f*side,-.25f*side,w);
        joints.put(brush,-w*(.60f-.22f*down-.07f*stroke+.18f*prep));
        joints.put(book,-w*(1.23f+.14f*read));
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }

    public static boolean instrument(LivingEntity entity,ItemStack stack,HumanoidArm arm,
                                     PoseStack ps,MultiBufferSource out,int light){
        var pose=current;
        if(pose==null||entity!=pose.actor||pose.model==null)return false;
        boolean brush=stack.is(Runas.CHISEL.get());
        if(!brush&&!stack.is(Runas.BOOK.get()))return false;
        var part=arm==HumanoidArm.RIGHT?pose.model.rightArm:pose.model.leftArm;
        float t=pose.t,bend=bend(part),side=arm==HumanoidArm.RIGHT?1:-1;
        ps.pushPose();
        try{
            pose.model.translateToHand(arm,ps);
            ps.translate(0,.25,0);ps.mulPose(Axis.XP.rotation(bend));ps.translate(0,.295,0);
            if(brush){
                // The sprite's bristles lie on its upper right diagonal. Pivot around the grip.
                ps.mulPose(Axis.XP.rotation(-part.xRot-bend-.35f+.10f*sweep(t)-flick(t)));
                ps.mulPose(Axis.ZP.rotation(.89f+side*.17f*sweep(t)));
                ps.translate(.068,.055,0);ps.scale(.785f,.785f,.785f);
                Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,light,
                    OverlayTexture.NO_OVERLAY,ps,out,entity.level(),entity.getId());
                float ink=ramp(t,.155f,.205f)*(1-ramp(t,FINISH,.905f));
                if(ink>0){
                    ps.translate(.399,.382,0);
                    InkScore.tip(ps,out,ink*(.74f+.14f*Mth.sin(t*74)));
                }
            }else{
                ps.mulPose(Axis.XP.rotation(-part.xRot-bend-.52f-.16f*consult(t)));
                ps.translate(-side*.054,-.096,-.038);
                ps.scale(-(.26f+.74f*ramp(t,.014f,.12f)),1,.58f);
                CircleRenderer.horizontal(ps,out,BOOK,.32f,1);
            }
        }finally{ps.popPose();}
        return true;
    }
}
