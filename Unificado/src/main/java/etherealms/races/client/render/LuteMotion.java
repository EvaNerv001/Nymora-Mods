package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.item.LuteNotes;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import static etherealms.races.client.render.LuteLayer.ease;

/** Visual state only. Local strikes and the existing nearby-player packets share this clock. */
public final class LuteMotion {
    private static final WeakHashMap<Player,LuteMotion> PLAYERS=new WeakHashMap<>();
    private static final ResourceLocation LUTE_TEXTURE=ResourceLocation.fromNamespaceAndPath(
            EtherealmsRaces.ID,"textures/item/arcane_lute_3d.png");
    private final float[] attack=new float[6], length=new float[6], decayTicks=new float[6];
    private float nod,lean,expression;
    private float twist,leftStep,rightStep;
    private int melody;
    private float last=-100, previousGrip, targetGrip, stroke, previousPick;
    private float seen=-100, landed=-100, fall, impact, pitch, roll, bob;

    private LuteMotion() { java.util.Arrays.fill(attack,-100); }

    static LuteMotion of(Player p) {
        return PLAYERS.computeIfAbsent(p,ignored->new LuteMotion());
    }

    public static void strike(Player p,int notes) { strike(p,notes,0,0,0); }

    public static void strike(Player p,int notes,int skill,int tier,int gateMs) {
        LuteMotion m=of(p);
        m.melody=skill;
        m.expression=tier==0?0:.65F+.16F*tier;
        float now=p.tickCount+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        int count=0, fretted=0, sum=0, courses=0;
        for(int i=0;i<6;i++) {
            int fret=LuteNotes.fret(notes,i);
            if(fret<0) continue;
            m.attack[i]=now;
            m.decayTicks[i]=gateMs==0?11:Math.clamp(gateMs/50F,1F,11F);
            m.length[i]=(float)Math.pow(2,-fret/12.0);
            courses+=i;
            count++;
            if(fret>0) { sum+=fret; fretted++; }
        }
        if(count==0) return;
        m.previousGrip=m.grip(now-m.last);
        m.previousPick=m.pick(now-m.last);
        m.last=now;
        m.targetGrip=fretted==0 ? 0 : .32F-.17F*sum/fretted;
        m.stroke=(count>1 ? .96F : .48F+.065F*(2.5F-(float)courses/count))*(1+.18F*m.expression);
    }

    private float grip(float age) {
        return (previousGrip+(targetGrip-previousGrip)*ease(0,1.65F,age))*(1-ease(6,11,age));
    }

    private float pick(float age) {
        return previousPick*(1-ease(0,.85F,age))
                +stroke*ease(0,.85F,age)*(1-ease(.85F,3.4F,age));
    }

    Vector3f hand(LuteLayer.Frame frame,boolean left,float now) {
        Vector3f point=LuteArms.contact(frame,left);
        float age=now-last;
        if(age<0 || age>=11) return point;
        float hit=pick(age);
        Vector3f offset=left ? new Vector3f(-.09F*hit,grip(age)*(1-.16F*frame.spread()),0)
                : new Vector3f(hit,.16F*hit,.12F*hit);
        return point.add(offset.rotate(frame.rotation()));
    }

    Vector3f viewPalm(LuteLayer.Frame frame,boolean fret,float now) {
        float age=now-last;
        float hit=pick(age);
        Vector3f palm=fret ? new Vector3f(-.54F,3.15F+grip(age),.25F)
                : new Vector3f(-.48F+hit,-5.15F+.16F*hit,3.30F+.12F*hit);
        return palm.rotate(frame.rotation()).add(frame.center());
    }

    // Use the vanilla gait clock. Only add small local rotations to the existing racial pose.
    void sample(AbstractClientPlayer p,float pt,float weight) {
        float now=p.tickCount+pt;
        boolean land=p.onGround();
        boolean active=!p.isPassenger() && !p.isInWater() && !p.isFallFlying() && !p.getAbilities().flying;
        float vy=(float)(p.getY()-p.yo);
        if(now-seen>3 || now<seen || !active) { fall=0; landed=-100; }
        if(!land && active) fall=Math.max(fall,Math.min(1,-vy*2.5F));
        if(land && fall>0) { landed=now; impact=fall; fall=0; }
        seen=now;
        float age=now-landed;
        float settle=impact*ease(0,1.25F,age)*(1-ease(1.25F,5.8F,age));
        float air=active && !land ? Math.max(-1,Math.min(1,vy*2.6F)) : 0;
        float walk=active && land ? Math.min(1,p.walkAnimation.speed(pt)) : 0;
        float phase=(p.walkAnimation.position()-p.walkAnimation.speed()*(1-pt))*.6662F;
        float breath=(float)Math.sin(now*.108F+p.getId()*.67F);
        float step=(float)Math.sin(phase), beat=step*step*2-1;
        float stride=walk*(p.isSprinting()?1.35F:1);
        pitch=weight*(.012F*breath+stride*(.035F+.016F*beat)-.043F*air+.072F*settle);
        roll=weight*(.006F*breath+.026F*stride*step);
        bob=weight*(.07F*breath+.15F*stride*beat+.23F*air+.36F*settle);
        float since=now-last;
        float pulse=expression*weight*(.64F*ease(0,.8F,since)*(1-ease(.8F,5.5F,since))
                +.36F*pick(since));
        nod=pulse*(melody==0 || melody==4?.090F:.062F);
        lean=pulse*(float)Math.sin((now+melody*4)*.29F)*.040F;
        pitch+=nod*.37F;
        roll+=lean;
        bob+=nod*1.35F;
        twist=leftStep=rightStep=0;
        if(active && land && !p.isCrouching() && !p.isSwimming() && !p.isSleeping()) {
            BardRecitalFx.dance(p,this,weight*(1-ease(.04F,.36F,walk)));
        }
    }

    // One side-to-side cycle over two beats. Lift only the unweighted foot.
    void dance(float phase,float weight) {
        float side=(float)Math.sin(phase);
        float bounce=(float)Math.cos(2*phase);
        float turn=(float)Math.sin(phase-.45F);
        roll+=.095F*side*weight;
        twist=.16F*turn*weight;
        pitch+=(.042F+.037F*bounce)*weight;
        nod+=.068F*weight*(float)Math.cos(2*phase-.55F);
        lean+=.09F*turn*weight;
        bob+=.24F*bounce*weight;
        leftStep=weight*Math.max(0,side)*Math.max(0,side);
        rightStep=weight*Math.min(0,side)*Math.min(0,side);
    }

    void body(PlayerModel<?> model) {
        model.body.xRot+=pitch;
        model.body.zRot+=roll;
        model.body.yRot+=twist;
        model.head.yRot-=twist*.42F;
        if(leftStep+rightStep>0) {
            model.leftLeg.xRot-=.32F*leftStep;
            model.rightLeg.xRot-=.32F*rightStep;
            model.leftLeg.zRot-=.12F*leftStep;
            model.rightLeg.zRot+=.12F*rightStep;
            model.leftPants.copyFrom(model.leftLeg);
            model.rightPants.copyFrom(model.rightLeg);
        }
        model.jacket.copyFrom(model.body);
        model.head.xRot+=pitch*.27F+nod;
        model.head.zRot-=lean*.65F;
        model.hat.copyFrom(model.head);
    }

    void carry(LuteLayer.Frame f,boolean first) {
        f.center().y+=bob;
        if(first) f.rotation().rotateLocalX(pitch*.55F).rotateLocalZ(roll);
    }

    // Standing waves with fixed endpoints over the original six OBJ courses, in item space.
    void strings(PoseStack ps,MultiBufferSource buffers,float now) {
        if(now-last>=11 || now<last) return;
        VertexConsumer out=null;
        for(int i=0;i<6;i++) {
            float age=now-attack[i];
            if(age<0 || age>=decayTicks[i]) continue;
            if(out==null) out=buffers.getBuffer(RenderType.entityTranslucent(LUTE_TEXTURE));
            float decay=(1-age/decayTicks[i]);
            float amp=.014F*decay*decay*(float)Math.sin(.55F+age*(1.24F+.09F*i)/length[i]);
            float u=(i%2==0?.84F:.777F);
            float x=0,y=0,z=0;
            for(int j=0;j<=8;j++) {
                float t=j*.125F, s=t*length[i];
                float nx=(2.5F-i)*(.0211F-.00305F*s)+amp*net.minecraft.util.Mth.sin(t*net.minecraft.util.Mth.PI);
                float ny=-.6331F+1.03874F*s, nz=.096F-.00938F*s;
                if(j>0) {
                    int alpha=(int)(250*decay);
                    float width=.002F+.003F*decay;
                    vertex(ps.last(),out,x-width,y,z,u,alpha);
                    vertex(ps.last(),out,x+width,y,z,u,alpha);
                    vertex(ps.last(),out,nx+width,ny,nz,u,alpha);
                    vertex(ps.last(),out,nx-width,ny,nz,u,alpha);
                }
                x=nx; y=ny; z=nz;
            }
        }
    }

    private static void vertex(PoseStack.Pose pose,VertexConsumer out,float x,float y,float z,float u,int alpha) {
        out.addVertex(pose,x,y,z).setColor(255,255,255,alpha).setUv(u,.558F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(pose,0,0,1);
    }
}
