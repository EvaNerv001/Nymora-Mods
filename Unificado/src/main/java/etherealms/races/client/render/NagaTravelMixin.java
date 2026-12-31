package etherealms.races.mixin;

import etherealms.races.data.ModData;
import etherealms.races.race.NagaDrive;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class NagaTravelMixin {
    // Substitui a entrada de tração antes da integração vanilla. Não escala impulsos externos.
    @ModifyVariable(method="travel(Lnet/minecraft/world/phys/Vec3;)V",at=@At("HEAD"),argsOnly=true,index=1)
    private Vec3 etherealms$propel(Vec3 input) {
        Player p=(Player)(Object)this;
        if (!"naga".equals(ModData.race(p)) || !NagaDrive.grounded(p)) return input;
        float drive=NagaDrive.sample(p).thrust();
        if (input.horizontalDistanceSqr()<1e-9 || drive<=0) return input;
        double scale=drive/Math.max(1,input.horizontalDistance());
        return new Vec3(input.x*scale,input.y,input.z*scale);
    }

    // Keep the vanilla distance cadence and sound routing, replacing only the footfall.
    @org.spongepowered.asm.mixin.injection.Inject(method="playStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
        at=@At("HEAD"), cancellable=true)
    private void etherealms$slide(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                  org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        Player p=(Player)(Object)this;
        if(!"naga".equals(ModData.race(p))) return;
        ci.cancel();
        if(!NagaDrive.grounded(p) || p.isSilent() || p.isCrouching()) return;
        float speed=(float)Math.min(1,Math.hypot(p.getX()-p.xo,p.getZ()-p.zo)/.3);
        if(speed<.025f) return;
        var material=state.getSoundType(p.level(),pos,p);
        var brush=material==net.minecraft.world.level.block.SoundType.SAND ? net.minecraft.sounds.SoundEvents.BRUSH_SAND
            : material==net.minecraft.world.level.block.SoundType.GRAVEL || material==net.minecraft.world.level.block.SoundType.STONE
                ? net.minecraft.sounds.SoundEvents.BRUSH_GRAVEL : net.minecraft.sounds.SoundEvents.BRUSH_GENERIC;
        p.playSound(brush,.045f+.085f*speed,.74f+.26f*speed);
    }
}
