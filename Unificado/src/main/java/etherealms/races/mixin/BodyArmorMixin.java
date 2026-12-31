package etherealms.races.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import etherealms.races.client.render.RaceLayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class BodyArmorMixin {
    @Inject(method="renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
        at=@At("HEAD"), cancellable=true)
    private void etherealms$shape(PoseStack ps, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot,
            int light, HumanoidModel<?> model, float swing, float amount, float pt, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer p && (RaceLayer.shape(p,"slime") || RaceLayer.shape(p,"celestial")
                || ((slot==EquipmentSlot.FEET || slot==EquipmentSlot.LEGS) && (RaceLayer.shape(p,"naga") || (RaceLayer.shape(p,"merling") && p.isInWater()))))) ci.cancel();
    }
}
