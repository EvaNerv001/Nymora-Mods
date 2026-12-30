package etherealms.races.mixin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import etherealms.races.client.render.RaceLayer;

/** Troca a skin do jogador quando ele escolheu uma raça com modelo (só cliente). Sem escolha = não mexe em nada. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void etherealms$skin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin s = RaceLayer.override((AbstractClientPlayer) (Object) this, cir.getReturnValue());
        if (s != null) cir.setReturnValue(s);
    }
}
