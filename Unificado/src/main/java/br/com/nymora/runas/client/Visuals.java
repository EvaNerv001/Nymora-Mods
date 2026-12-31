package br.com.nymora.runas.client;
import net.neoforged.neoforge.common.ModConfigSpec;

final class Visuals {
    private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
    static final ModConfigSpec.DoubleValue OPACITY=B.defineInRange("spirit_opacity",.60,.1,.85);
    static final ModConfigSpec.DoubleValue GLOW=B.defineInRange("ground_glow_intensity",1.,0.,1.5);
    static final ModConfigSpec.BooleanValue PHOTON=B.define("photon_travel",true);
    static final ModConfigSpec.BooleanValue REDUCED=B.define("reduced_flashes",false);
    enum Shot { COMPLETA, REDUZIDA, DESATIVADA }
    enum Profile {
        BAIXO(6,24), MEDIO(11,32), ALTO(18,40), CINEMATOGRAFICO(26,48);
        final int count,range;
        Profile(int count,int range){this.count=count;this.range=range;}
    }
    static final ModConfigSpec.EnumValue<Shot> CAMERA=B.defineEnum("camera",Shot.COMPLETA);
    static final ModConfigSpec.EnumValue<Profile> DETAIL=B.defineEnum("perfil",Profile.MEDIO);
    static int density(){return DETAIL.get().count;}
    static int range(){return DETAIL.get().range;}
    static final ModConfigSpec.BooleanValue ADAPT=B.define("adaptive_travel_light",true);
    static final ModConfigSpec.DoubleValue SHADER_GAIN=B.defineInRange("shader_halo_gain",.78,.35,1.);
    static final ModConfigSpec SPEC=B.build();
    private static float exposure=1;
    private static int poll;
    private static boolean shaders;
    private static java.util.function.BooleanSupplier iris;

    // Optional API lookup only on the client. Cache both the method and its receiver.
    private static java.util.function.BooleanSupplier irisProbe(){
        try{
            Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance=api.getMethod("getInstance").invoke(null);
            var active=api.getMethod("isShaderPackInUse");
            return ()->{
                try{return Boolean.TRUE.equals(active.invoke(instance));}
                catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
            };
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return ()->false;}
    }

    static void updateLight(net.minecraft.client.Minecraft mc){
        if(mc.level==null||mc.player==null||!ADAPT.get()){
            exposure=1;poll=0;return;
        }
        if(mc.isPaused())return;
        if(poll--<=0){
            if(iris==null)iris=irisProbe();
            shaders=iris.getAsBoolean();
            poll=19;
        }
        float ambient=mc.level.getMaxLocalRawBrightness(mc.player.blockPosition())/15f;
        float target=(.74f+.26f*ambient)*(shaders?SHADER_GAIN.get().floatValue():1);
        exposure+=(target-exposure)*.14f;
    }
    static float halo(){return exposure*glow();}
    static float flash(){return REDUCED.get()?.26f:1;}
    static float glow(){return GLOW.get().floatValue()*(REDUCED.get()?.54f:1);}
}
