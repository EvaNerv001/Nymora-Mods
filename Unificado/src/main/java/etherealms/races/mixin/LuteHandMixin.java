package etherealms.races.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import etherealms.races.client.render.LuteLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class LuteHandMixin {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void races$lute(LivingEntity actor,ItemStack tool,ItemDisplayContext context,HumanoidArm hand,
                             PoseStack pose,MultiBufferSource buffer,int light,CallbackInfo ci){
        if(actor instanceof net.minecraft.client.player.AbstractClientPlayer p && LuteLayer.handsBusy(p))ci.cancel();
    }
}
