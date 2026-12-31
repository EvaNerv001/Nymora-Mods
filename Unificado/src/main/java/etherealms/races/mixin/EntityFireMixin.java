package etherealms.races.mixin;

import etherealms.races.data.ModData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draconato nunca APARECE pegando fogo: sem chamas no corpo e sem a pose de "mãos para cima" (Not Enough Animations).
 * Só no cliente (visual). No servidor ele continua tomando dano de fogo normalmente; DraconianTraits reduz em 80%.
 */
@Mixin(Entity.class)
public abstract class EntityFireMixin {
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void etherealms$dragonFire(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player p && p.level().isClientSide && "draconian".equals(ModData.race(p))) cir.setReturnValue(true);
    }
}
