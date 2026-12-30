package etherealms.races.race;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Pele Endurecida (config de SERVIDOR, sincronizada aos clientes): <mundo>/serverconfig/etherealms_races-server.toml */
public final class CrystalConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue DURATION, COOLDOWN;
    public static final ModConfigSpec.DoubleValue ABSORB, INTEGRITY, GROW, BREAK, FADE, GLOW;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> OFFSETS;
    public static final ModConfigSpec.IntValue BLESS_DURATION, BLESS_COOLDOWN;
    public static final ModConfigSpec.DoubleValue BLESS_RANGE, BLESS_HEAL, BLESS_ARROW_BONUS, FAIRY_DAMAGE;
    public static final ModConfigSpec.IntValue FAIRY_INTERVAL;
    public static final ModConfigSpec.IntValue PEAK_COOLDOWN, PEAK_CHARGE;
    public static final ModConfigSpec.DoubleValue PEAK_HEIGHT, PEAK_DISTANCE, PEAK_MIN_HEIGHT, PEAK_MIN_DISTANCE;
    public static final ModConfigSpec.BooleanValue TEST_NO_COOLDOWNS;
    static {
        var b = new ModConfigSpec.Builder();
        TEST_NO_COOLDOWNS = b.define("test_no_racial_cooldowns", true);
        b.push("draconic_crystal");
        DURATION = b.comment("Duracao maxima (s)").defineInRange("max_duration", 30, 1, 600);
        COOLDOWN = b.comment("Recarga (s), comeca quando a habilidade termina").defineInRange("cooldown_seconds", 0, 0, 3600);
        ABSORB = b.comment("Fracao do dano fisico restante absorvida pela pele").defineInRange("skin_absorption", 0.35, 0.01, 0.95);
        INTEGRITY = b.comment("Dano fisico bruto suportado antes da ruptura").defineInRange("skin_integrity", 15.0, 1.0, 1000.0);
        GROW = b.comment("Tempo de crescimento (s)").defineInRange("grow_seconds", 2.4, 0.2, 10.0);
        BREAK = b.comment("Tempo da quebra de uma regiao (s)").defineInRange("break_seconds", 0.6, 0.1, 5.0);
        FADE = b.comment("Tempo do desaparecimento (s)").defineInRange("fade_seconds", 1.4, 0.1, 10.0);
        GLOW = b.comment("Brilho (0 a 1)").defineInRange("glow", 0.55, 0.0, 1.0);
        OFFSETS = b.comment("Ajuste por mod de armadura, em pixels para fora: \"modid=0.5\"").defineListAllowEmpty("armor_offsets", List.of(), () -> "modid=0.5", o -> o instanceof String s && s.matches("[a-z0-9_.-]+=-?\\d+(\\.\\d+)?"));
        b.pop();
        b.push("forest_blessing");
        BLESS_DURATION = b.comment("Bencao da Floresta (Z do Elfo): duracao (s); funciona em qualquer lugar").defineInRange("duration_seconds", 120, 1, 600);
        BLESS_COOLDOWN = b.comment("Recarga (s)").defineInRange("cooldown_seconds", 0, 0, 3600);
        BLESS_RANGE = b.comment("Alcance para aliados (blocos)").defineInRange("ally_range", 6.0, 1.0, 32.0);
        BLESS_HEAL = b.comment("Vida curada por segundo (2 = 1 coracao)").defineInRange("heal_per_second", 1.0, 0.0, 20.0);
        BLESS_ARROW_BONUS = b.comment("Bonus de dano das Flechas Astrais (0.25 = +25%)").defineInRange("astral_arrow_bonus", 0.25, 0.0, 5.0);
        FAIRY_DAMAGE = b.comment("Dano de cada magia da fadinha (so na floresta; 2 = 1 coracao)").defineInRange("fairy_damage", 1.0, 0.0, 20.0);
        FAIRY_INTERVAL = b.comment("Ticks entre as magias da fadinha (20 = 1 s)").defineInRange("fairy_interval_ticks", 30, 5, 200);
        b.pop();
        b.push("satyr_peak_leap");
        PEAK_CHARGE = b.defineInRange("charge_ticks", 30, 1, 200);
        PEAK_MIN_HEIGHT = b.defineInRange("short_height", 1.5, .5, 16.0);
        PEAK_MIN_DISTANCE = b.defineInRange("short_distance", 4.0, .5, 20.0);
        PEAK_HEIGHT = b.comment("Altura em blocos").defineInRange("height", 7.0, 1.0, 16.0);
        PEAK_DISTANCE = b.comment("Alcance nominal em terreno plano").defineInRange("distance", 14.0, 1.0, 20.0);
        PEAK_COOLDOWN = b.comment("Recarga em segundos").defineInRange("cooldown_seconds", 12, 0, 3600);
        b.pop();
        SPEC = b.build();
    }
    private CrystalConfig() {}
}
