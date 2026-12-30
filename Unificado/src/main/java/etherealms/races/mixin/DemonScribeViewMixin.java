package etherealms.races.mixin;

import etherealms.races.client.render.DemonScribe;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class DemonScribeViewMixin {
    // O corpo animado pode estar no enquadramento mesmo quando a posição física está fora dele.
    @Inject(method="shouldRender",at=@At("RETURN"),cancellable=true)
    private void races$scribeBounds(Entity actor,Frustum view,double x,double y,double z,CallbackInfoReturnable<Boolean> ci){
        if(actor instanceof AbstractClientPlayer p && !ci.getReturnValueZ() && DemonScribe.inView(p,view))
            ci.setReturnValue(true);
    }
}
