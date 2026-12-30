package etherealms.races.mixin;

import etherealms.races.client.render.SummonCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 900)
public abstract class SummonCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);

    @Inject(method = "setup", at = @At("TAIL"))
    private void races$summon(BlockGetter level, Entity actor, boolean third, boolean mirror,
                              float partial, CallbackInfo ci) {
        var shot = SummonCamera.frame((Camera)(Object)this, actor, partial);
        if (shot == null) shot=etherealms.races.client.render.BardRecitalFx.camera((Camera)(Object)this,actor,partial,mirror);
        if (shot == null) return;
        detached = shot.detached();
        setPosition(shot.position());
        setRotation(shot.yaw(), shot.pitch(), 0);
    }
}
