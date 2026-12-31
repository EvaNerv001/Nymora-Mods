package br.com.nymora.runas.client.mixin;


import br.com.nymora.runas.client.RunasClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
abstract class TravelLift {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(
        method="render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at=@At("HEAD"),argsOnly=true,require=1)
    private net.minecraft.client.renderer.MultiBufferSource nymora$fragments(
            net.minecraft.client.renderer.MultiBufferSource original,AbstractClientPlayer actor,
            float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack pose){
        if(!actor.isAlive()||actor.isInvisible())return original;
        float amount=1-RunasClient.material(actor.getId(),partial);
        return amount<=0?original:new br.com.nymora.runas.client.SkinFragments(original,actor,amount,partial,pose.last().pose());
    }

    @Inject(method="getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",at=@At("RETURN"),cancellable=true)
    private void nymora$lift(AbstractClientPlayer actor,float partial,CallbackInfoReturnable<Vec3> result){
        if(!actor.isAlive())return;
        float lift=RunasClient.elevation(actor.getId(),partial);
        if(lift>0)result.setReturnValue(result.getReturnValue().add(0,lift,0));
    }
}
