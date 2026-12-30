package br.com.nymora.events.mixin;

import br.com.nymora.events.tavernclient.TavernDrinkState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import br.com.nymora.events.DrinkMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class TavernPlayerModelMixin {
    @Unique private boolean nymora$baseCaptured;
    @Unique private float[] nymora$basePositions;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),require=1)
    private void nymora$drinkPose(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo ci){
        PlayerModel<?> model=(PlayerModel<?>)(Object)this;
        if(!nymora$baseCaptured){nymora$basePositions=new float[]{model.body.x,model.body.y,model.body.z,model.head.x,model.head.y,model.head.z,
            model.rightLeg.x,model.rightLeg.y,model.rightLeg.z,model.leftLeg.x,model.leftLeg.y,model.leftLeg.z};nymora$baseCaptured=true;}
        var motion=TavernDrinkState.pose(entity,age-entity.tickCount);
        reset(model);
        if(motion==null){
            model.rightArm.visible=true;model.leftArm.visible=true;
            if(entity instanceof net.minecraft.world.entity.player.Player player){
                model.rightSleeve.visible=player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE);
                model.leftSleeve.visible=player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
            }else {model.rightSleeve.visible=true;model.leftSleeve.visible=true;}
            return;
        }
        model.leftArm.visible=false;model.rightArm.visible=false;
        model.leftSleeve.visible=false;model.rightSleeve.visible=false;
        apply(model.body,0,motion.root(),motion.body());
        apply(model.head,3,motion.root(),motion.body(),motion.headPose());
        apply(model.rightLeg,6,motion.root(),motion.rightLeg());
        apply(model.leftLeg,9,motion.root(),motion.leftLeg());
        model.hat.copyFrom(model.head);
    }
    @Unique private void reset(PlayerModel<?> model){
        if(!nymora$baseCaptured)return;
        net.minecraft.client.model.geom.ModelPart[] parts={model.body,model.head,model.rightLeg,model.leftLeg};
        for(int i=0;i<parts.length;i++){int n=i*3;parts[i].setPos(nymora$basePositions[n],nymora$basePositions[n+1],nymora$basePositions[n+2]);}
    }
    @Unique private void apply(net.minecraft.client.model.geom.ModelPart part,int offset,DrinkMotion.Bone... bones){
        float x=0,y=0,z=0,rx=0,ry=0,rz=0;
        for(var bone:bones){x+=bone.px();y+=bone.py();z+=bone.pz();rx+=bone.x();ry+=bone.y();rz+=bone.z();}
        part.setPos(nymora$basePositions[offset]+x,nymora$basePositions[offset+1]+y,nymora$basePositions[offset+2]+z);
        // The tracks contain full Blockbench poses (not offsets). Replacing the
        // vanilla riding angles prevents the seated legs folding through the torso.
        part.xRot=(float)Math.toRadians(rx);part.yRot=(float)Math.toRadians(ry);part.zRot=(float)Math.toRadians(rz);
    }
}
