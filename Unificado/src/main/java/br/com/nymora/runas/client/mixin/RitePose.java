package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.client.ScribePose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class RitePose {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void nymora$pose(LivingEntity actor,float stride,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        var model=(PlayerModel<?>)(Object)this;
        ScribePose.apply(model,actor);
    }
}
