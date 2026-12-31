package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.Runas;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.*;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CustomHeadLayer.class)
abstract class NecklaceHead {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true,require=1)
    private void nymora$neck(PoseStack ps,MultiBufferSource out,int light,LivingEntity actor,float a,float b,float c,float d,float e,float f,CallbackInfo ci){
        if(actor.getItemBySlot(EquipmentSlot.HEAD).is(Runas.NECKLACE.get()))ci.cancel();
    }
}
