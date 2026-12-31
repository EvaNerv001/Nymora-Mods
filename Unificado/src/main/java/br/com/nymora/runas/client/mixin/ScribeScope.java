package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.client.ScribePose;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntityRenderer.class)
abstract class ScribeScope {
    @WrapMethod(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    private void nymora$scope(LivingEntity actor,float yaw,float partial,PoseStack ps,MultiBufferSource out,int light,
                              Operation<Void> original){
        br.com.nymora.runas.client.NecklaceLayer.origin(actor,ps,partial);
        var previous=ScribePose.enter(actor,partial);
        try{original.call(actor,yaw,partial,ps,out,light);}
        finally{ScribePose.leave(previous);}
    }
}
