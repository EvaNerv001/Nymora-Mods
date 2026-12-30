package br.com.nymora.events.mixin;
import br.com.nymora.events.ClientEventState;
import br.com.nymora.events.AtmosphereState;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.DoubleSupplier;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Optional bridge to Iris 1.8.x internal API. No GL calls per draw and no Iris hard dependency. */
@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CommonUniforms",remap=false)
public abstract class IrisUniformMixin {
    @Unique private static boolean nymora$warned;
    @Inject(method="addDynamicUniforms",at=@At("TAIL"),require=0,remap=false)
    private static void nymora$register(@Coerce Object holder,@Coerce Object fogMode,CallbackInfo ci){
        try {
            nymora$add(holder,"nymoraEventActive",ClientEventState::active);
            nymora$add(holder,"nymoraEventProgress",ClientEventState::progress);
            nymora$add(holder,"nymoraEventExit",ClientEventState::exit);
            nymora$add(holder,"nymoraBiomeForest",AtmosphereState::forest);
            nymora$add(holder,"nymoraMistScale",AtmosphereState::mistScale);
            nymora$add(holder,"nymoraAtmosphereReady",AtmosphereState::ready);
        }catch(ReflectiveOperationException | RuntimeException e){
            if(!nymora$warned){nymora$warned=true;LoggerFactory.getLogger("Nymora Events").warn("Iris uniform bridge unavailable; visual event stays inactive.",e);}
        }
    }
    @Unique private static void nymora$add(Object holder,String name,DoubleSupplier value) throws ReflectiveOperationException {
        Method selected=null;
        for(Method m:holder.getClass().getMethods()){
            Class<?>[] p=m.getParameterTypes();
            if(!m.getName().equals("uniform1f") || p.length!=3 || !p[0].isEnum()
                    || p[1]!=String.class || p[2]!=DoubleSupplier.class)continue;
            Object freq=null;
            for(Object en:p[0].getEnumConstants())if(((Enum<?>)en).name().equals("PER_FRAME"))freq=en;
            if(freq==null)continue;
            selected=m;
            break;
        }
        if(selected==null)throw new NoSuchMethodException("Iris uniform1f PER_FRAME DoubleSupplier");
        Object freq=null;
        for(Object en:selected.getParameterTypes()[0].getEnumConstants())
            if(((Enum<?>)en).name().equals("PER_FRAME"))freq=en;
        selected.setAccessible(true);
        selected.invoke(holder,freq,name,value);
    }
}
