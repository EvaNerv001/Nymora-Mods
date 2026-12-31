package br.com.nymora.runas.client.mixin;

import br.com.nymora.runas.client.RunasClient;
import br.com.nymora.runas.ScribeShot;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method="setup",at=@At("HEAD"),require=1)
    private void nymora$sample(net.minecraft.world.level.BlockGetter level,net.minecraft.world.entity.Entity actor,
                               boolean third,boolean mirror,float partial,
                               org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        RunasClient.sampleCamera(partial);
    }
    // Extend vanilla's own collision-aware zoom rather than moving through walls.
    @ModifyArg(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;getMaxZoom(F)F"),index=0,require=0)
    private float nymora$zoom(float value){return RunasClient.zoom(value);}
    @ModifyArg(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;setRotation(FFF)V",ordinal=0),index=1,require=0)
    private float nymora$pitch(float pitch){return RunasClient.pitch(pitch);}
    @ModifyArg(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;setRotation(FFF)V",ordinal=0),index=0,require=0)
    private float nymora$yaw(float yaw){return RunasClient.yaw(yaw);}

    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow private boolean detached;
    @org.spongepowered.asm.mixin.Unique private long nymora$tick=-10;
    @org.spongepowered.asm.mixin.Unique private float nymora$side,nymora$rise,nymora$prevSide,nymora$prevRise;
    @Shadow protected abstract void setRotation(float yaw,float pitch,float roll);
    @org.spongepowered.asm.mixin.gen.Invoker("getMaxZoom")
    protected abstract float nymora$maxZoom(float requested);

    @Inject(method="setup",at=@At("TAIL"),require=1)
    private void nymora$script(BlockGetter level,Entity actor,boolean third,boolean mirror,float partial,CallbackInfo ci){
        var shot=etherealms.races.client.render.SummonCamera.frame((Camera)(Object)this,actor,partial);
        if(shot!=null){
            detached=shot.detached();
            setPosition(shot.position());
            setRotation(shot.yaw(),shot.pitch(),0);
            return;
        }
        if(!third||actor!=Minecraft.getInstance().player)return;
        if(!RunasClient.scribing()){
            // Keep vanilla's collision-tested position. Frame the full silhouette below eye level.
            float drop=RunasClient.travelDrop();
            if(Math.abs(drop)>.0001f){
                Camera view=(Camera)(Object)this;
                Vec3 eye=actor.getEyePosition(partial);
                float range=(float)view.getPosition().distanceTo(eye);
                float wanted=RunasClient.travelRoom();
                if(wanted>.25f && (range+.25f<wanted || Math.abs(nymora$side)>.01f || Math.abs(nymora$rise)>.01f)){
                    float yaw=view.getYRot(),low=view.getXRot();
                    long tick=actor.tickCount;
                    if(tick!=nymora$tick){
                        boolean fresh=tick!=nymora$tick+1;
                        nymora$tick=tick;
                        if(fresh)nymora$side=nymora$rise=0;
                        nymora$prevSide=nymora$side;
                        nymora$prevRise=nymora$rise;
                        float best=range,side=0,rise=0;
                        if(range+.25f<wanted){
                            for(int i=0;i<br.com.nymora.runas.CameraPath.PROBES;i++){
                                float off=br.com.nymora.runas.CameraPath.probeYaw(i);
                                float pitch=br.com.nymora.runas.CameraPath.probePitch(i);
                                Vec3 goal=eye.subtract(Vec3.directionFromRotation(pitch,yaw+off).scale(wanted));
                                float score=(float)eye.distanceTo(nymora$clip(level,actor,eye,goal))
                                    -.002f*Math.abs(off-nymora$side)-.09f;
                                if(score>best){best=score;side=off;rise=pitch-low;}
                            }
                        }
                        nymora$side+=Math.clamp(side-nymora$side,-13f,13f);
                        nymora$rise+=Math.clamp(rise-nymora$rise,-8f,8f);
                    }
                    float blend=br.com.nymora.runas.SpiritPath.smoother(wanted/1.65f);
                    yaw+=blend*Mth.lerp(partial,nymora$prevSide,nymora$side);
                    float pitch=low+blend*Mth.lerp(partial,nymora$prevRise,nymora$rise);
                    setPosition(eye);
                    setRotation(yaw,pitch,0);
                    float radius=nymora$maxZoom(wanted);
                    Vec3 point=nymora$clip(level,actor,eye,eye.subtract(Vec3.directionFromRotation(pitch,yaw).scale(radius)));
                    setPosition(point);
                    range=(float)point.distanceTo(eye);
                }
                float a=view.getXRot()*Mth.DEG_TO_RAD;
                float correction=(float)Math.atan2(drop*Mth.cos(a),Math.max(1.5,range)+drop*Mth.sin(a));
                setRotation(view.getYRot(),view.getXRot()+correction*Mth.RAD_TO_DEG,0);
            }
            return;
        }
        float blend=RunasClient.scriptWeight();
        if(blend<=0)return;
        Camera cam=(Camera)(Object)this;
        float t=RunasClient.scriptTime();
        float side=Minecraft.getInstance().player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
        float facing=RunasClient.scriptBearing();
        float rad=facing*Mth.DEG_TO_RAD;
        float detail=ScribeShot.detail(t),reveal=ScribeShot.reveal(t);
        Vec3 feet=actor.getPosition(partial),eye=actor.getEyePosition(partial);
        Vec3 centre=Vec3.atBottomCenterOf(RunasClient.origin());
        double separation=feet.distanceTo(centre);
        double forward=.24+.54*detail-.24*reveal;
        double across=side*(.12+.23*detail)*(1-reveal);
        Vec3 target=feet.lerp(centre,ScribeShot.focus(t)).add(
            -forward*Mth.sin(rad)-across*Mth.cos(rad),.92-.59*detail-.68*reveal,
            forward*Mth.cos(rad)-across*Mth.sin(rad));
        float yaw=cam.getYRot(),pitch=cam.getXRot();
        float desired=facing-side*ScribeShot.bearing(t);
        float distance=ScribeShot.distance(t,(float)separation);
        Vec3 pivot=nymora$clip(level,actor,eye,eye.lerp(target,blend));
        float back=(float)cam.getPosition().distanceTo(eye);
        float radius=Mth.lerp(blend,back,distance);
        float heading=yaw+Mth.wrapDegrees(desired-yaw)*blend;
        float elevation=Mth.lerp(blend,pitch,ScribeShot.pitch(t));
        setPosition(pivot);
        setRotation(heading,elevation,0);
        float room=nymora$maxZoom(radius);
        if(room<radius-.05f){
            // Raise the sightline progressively where the lateral shot is obstructed.
            float adjust=blend*Mth.clamp((radius-room-.05f)/2.5f,0,1);
            float high=Mth.lerp(adjust,elevation,Math.max(elevation,59));
            setRotation(heading,high,0);
            float alternate=nymora$maxZoom(radius);
            float fraction=br.com.nymora.runas.SpiritPath.smoother((alternate-room)/1.25f);
            elevation=Mth.lerp(fraction,elevation,high);
            setRotation(heading,elevation,0);
            room=nymora$maxZoom(radius);
        }
        Vec3 backward=Vec3.directionFromRotation(elevation,heading).scale(-room);
        Vec3 position=nymora$clip(level,actor,eye,pivot.add(backward));
        setPosition(position);
        Vec3 aim=pivot.subtract(position);
        if(aim.lengthSqr()>.0225){
            float realYaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
            setRotation(heading+Mth.wrapDegrees(realYaw-heading),
                (float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())),0);
        }
    }

    @Unique
    private static Vec3 nymora$clip(BlockGetter level,Entity actor,Vec3 eye,Vec3 goal){
        Vec3 ray=goal.subtract(eye);
        double len=ray.length();
        if(len<.001)return goal;
        var hit=level.clip(new ClipContext(eye,goal,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,actor));
        if(hit.getType()==HitResult.Type.MISS)return goal;
        return eye.add(ray.scale(Math.max(0,eye.distanceTo(hit.getLocation())-.19)/len));
    }
}
