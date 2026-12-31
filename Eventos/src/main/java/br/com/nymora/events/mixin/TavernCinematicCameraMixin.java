package br.com.nymora.events.mixin;

import br.com.nymora.events.tavernclient.TavernCollapse;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Places the camera for the defeat film; the local body is drawn because the view is detached. */
@Mixin(Camera.class)
public abstract class TavernCinematicCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yRot,float xRot);
    @Inject(method="setup",at=@At("TAIL"))
    private void nymora$film(BlockGetter level,Entity entity,boolean detachedView,boolean mirror,float partial,CallbackInfo ci){
        var shot=TavernCollapse.shot(entity,partial);
        if(shot==null)return;
        this.detached=true;
        setRotation(shot.yaw(),shot.pitch());
        setPosition(shot.pos());
    }
}
