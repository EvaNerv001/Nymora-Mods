package br.com.nymora.events.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class TavernSceneCullingMixin {
    @Inject(method="getBoundingBoxForCulling()Lnet/minecraft/world/phys/AABB;", at=@At("RETURN"), cancellable=true, require=1)
    private void nymora$expandTavernSceneBounds(CallbackInfoReturnable<AABB> cir){
        if(!((Object)this instanceof Villager villager)||!villager.hasCustomName())return;
        String marker=villager.getCustomName().getStyle().getInsertion();
        if(marker!=null&&marker.startsWith("nymora:duel:"))cir.setReturnValue(cir.getReturnValue().inflate(3.5,2.5,3.5));
    }
}
