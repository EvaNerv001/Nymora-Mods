package etherealms.races.mixin;

import etherealms.races.race.RamSweep;
import etherealms.races.race.SatyrDashState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Previsão apenas do deslocamento local entre a ordem de arrancada e a resposta do servidor. */
@Mixin(Entity.class)
abstract class SatyrRamMoveMixin {
    @ModifyVariable(method="move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            at=@At("HEAD"),argsOnly=true,index=2)
    private Vec3 etherealms$ramStep(Vec3 movement, MoverType type, Vec3 original) {
        if (type!=MoverType.SELF || !((Object)this instanceof LocalPlayer p)
                || !SatyrDashState.guarding(p.getId())) return movement;
        double length=movement.horizontalDistance();
        if (length<1e-6) return movement;
        Vec3 dir=new Vec3(movement.x/length,0,movement.z/length);
        if (!SatyrDashState.advance(dir,length)) return movement;
        double limit=Math.min(length,SatyrDashState.remaining());
        Vec3 step=movement.scale(limit/length);
        var hit=RamSweep.first(p,p.getBoundingBox(),step,dir);
        if (hit==null) {
            SatyrDashState.consume(length);
            return movement;
        }
        // Previsão de um só passo. Apenas o servidor pode cancelar o impulso ou aplicar recuo.
        double fraction=limit*hit.fraction()/length;
        SatyrDashState.consume(length*fraction);
        return movement.scale(fraction);
    }
}
