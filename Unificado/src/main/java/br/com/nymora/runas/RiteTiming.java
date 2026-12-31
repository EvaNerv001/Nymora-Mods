package br.com.nymora.runas;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class RiteTiming {
    private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue WRITE=B.defineInRange("creation_ticks",140,100,360);
    // Total ticks include the arrival seal. Loading delays are additional.
    static final ModConfigSpec.IntValue FIRST=B.defineInRange("first_trip_ticks",480,20,1200);
    static final ModConfigSpec.IntValue NEW=B.defineInRange("new_destination_ticks",280,20,1200);
    static final ModConfigSpec.IntValue KNOWN=B.defineInRange("known_destination_ticks",120,20,1200);
    static final ModConfigSpec.IntValue RETURN=B.defineInRange("immediate_return_ticks",80,20,1200);
    static final ModConfigSpec.IntValue WINDOW=B.defineInRange("return_window_ticks",600,0,72000);
    static final ModConfigSpec.IntValue ARRIVAL=B.defineInRange("seal_ticks",80,10,160);
    static final ModConfigSpec.BooleanValue UNSTABLE=B.define("unstable_travel_enabled",true);
    static final ModConfigSpec.DoubleValue CHANCE=B.defineInRange("unstable_travel_death_chance",.22,0.,1.);
    static final ModConfigSpec.BooleanValue FIRST_TEST=B.define("force_first_unstable_distortion",true);
    static final ModConfigSpec.EnumValue<DistortionPreset> TEST_PRESET=B.defineEnum("first_test_distortion_preset",DistortionPreset.CHAOTIC_RECONSTRUCTION);
    static final ModConfigSpec.IntValue LIFETIME=B.defineInRange("distortion_duration_ticks",-1,-1,Integer.MAX_VALUE);
    public static String manuscriptDistortions(){
        return TravelState.losses(TravelState.distortionChance(UNSTABLE.get()?CHANCE.get():0));
    }
    public static String manuscriptLosses(){
        return TravelState.losses(UNSTABLE.get()?CHANCE.get():0);
    }
    static final ModConfigSpec SPEC=B.build();
}
