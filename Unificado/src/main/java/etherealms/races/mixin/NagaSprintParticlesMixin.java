package etherealms.races.mixin;

import etherealms.races.data.ModData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class NagaSprintParticlesMixin {
    @Inject(method="spawnSprintParticle()V", at=@At("HEAD"), cancellable=true)
    private void etherealms$nagaSteps(CallbackInfo ci) {
        if ((Object)this instanceof AbstractClientPlayer p && "naga".equals(ModData.race(p))) ci.cancel();
    }
}
