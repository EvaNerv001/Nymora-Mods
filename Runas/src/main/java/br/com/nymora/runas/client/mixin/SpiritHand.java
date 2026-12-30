package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.Runas;
import br.com.nymora.runas.client.RunasClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class SpiritHand {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void nymora$lift(LivingEntity actor,ItemStack stack,ItemDisplayContext context,HumanoidArm arm,PoseStack ps,MultiBufferSource out,int light,CallbackInfo ci){
        if(br.com.nymora.runas.client.ScribePose.instrument(actor,stack,arm,ps,out,light)){ci.cancel();return;}
        if(stack.is(Runas.MARKER.get())||stack.is(Runas.NECKLACE.get())){
            float t=RunasClient.castTime(actor.getId());
            if(t>=0)ci.cancel();
        }
    }
}