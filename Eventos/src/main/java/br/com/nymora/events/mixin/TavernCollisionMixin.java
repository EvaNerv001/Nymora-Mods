package br.com.nymora.events.mixin;

import br.com.nymora.events.TavernScene;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Players collide with the tavern table, chairs and Demônia on client prediction and server checks alike. */
@Mixin(Entity.class)
public abstract class TavernCollisionMixin {
    @Redirect(method="collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"),require=1)
    private List<VoxelShape> nymora$tavernShapes(Level level,Entity self,AABB area){
        List<VoxelShape> vanilla=level.getEntityCollisions(self,area);
        if(!(self instanceof Player player)||player.isSpectator()||player.isPassenger())return vanilla;
        return TavernScene.withScene(self,area,vanilla);
    }
}
