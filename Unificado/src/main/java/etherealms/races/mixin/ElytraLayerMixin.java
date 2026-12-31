package etherealms.races.mixin;

import etherealms.races.client.render.RaceLayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fada: a elytra fica INVISÍVEL (ela voa com as próprias asas; a elytra continua funcionando normalmente). */
@Mixin(ElytraLayer.class)
abstract class ElytraLayerMixin {
    @Inject(method = "shouldRender(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void etherealms$fairy(ItemStack stack, LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof AbstractClientPlayer p && RaceLayer.shape(p, "fairy")) cir.setReturnValue(false);
    }
}
