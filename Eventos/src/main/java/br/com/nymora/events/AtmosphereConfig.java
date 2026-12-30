package br.com.nymora.events;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class AtmosphereConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue DETAIL;
    public static final ModConfigSpec.BooleanValue GROUND_MIST, ASH, SPORES, AMBIENT_SOUND;
    public static final ModConfigSpec.DoubleValue MIST_SCALE, AMBIENT_VOLUME;
    static {
        var b = new ModConfigSpec.Builder();
        DETAIL = b.comment("0 off, 1 fast (default), 2 balanced, 3 cinematic. Only local particles.")
                  .defineInRange("detail", 1, 0, 3);
        GROUND_MIST = b.comment("Optional wisps, not the shader mist layer.").define("groundMist", false);
        MIST_SCALE = b.defineInRange("mistScale", 1.0, 0.4, 1.4);
        AMBIENT_SOUND = b.define("ambientSound", true);
        AMBIENT_VOLUME = b.defineInRange("ambientVolume", 0.28, 0.0, 0.8);
        ASH = b.define("ash", true);
        SPORES = b.define("spores", true);
        SPEC = b.build();
    }
    private AtmosphereConfig() {}
}
