package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.client.RunasClient;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class ResonanceSound {
    @Inject(method="calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",at=@At("RETURN"),cancellable=true)
    private void nymora$hush(float volume,SoundSource source,CallbackInfoReturnable<Float> cir){
        if(source==SoundSource.AMBIENT||source==SoundSource.WEATHER)
            cir.setReturnValue(cir.getReturnValueF()*RunasClient.ambience);
    }
}