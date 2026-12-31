package etherealms.races.race;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Cristalização Dracônica (config de SERVIDOR, sincronizada aos clientes): <mundo>/serverconfig/etherealms_races-server.toml */
public final class CrystalConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue DURATION, COOLDOWN, WEAK, NORMAL, STRONG;
    public static final ModConfigSpec.DoubleValue ABSORB, ARMOR, GROW, BREAK, FADE, GLOW;
    public static final ModConfigSpec.ConfigValue<List<? extends Double>> STAGE_PROT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> OFFSETS;
    public static final ModConfigSpec.IntValue BLESS_DURATION, BLESS_COOLDOWN;
    public static final ModConfigSpec.DoubleValue BLESS_RANGE, BLESS_HEAL, BLESS_ARROW_BONUS, FAIRY_DAMAGE;
    public static final ModConfigSpec.IntValue FAIRY_INTERVAL;
    static {
        var b = new ModConfigSpec.Builder();
        b.push("draconic_crystal");
        DURATION = b.comment("Duracao maxima (s)").defineInRange("max_duration", 30, 1, 600);
        COOLDOWN = b.comment("Recarga (s), comeca quando a habilidade termina").defineInRange("cooldown_seconds", 0, 0, 3600);
        WEAK = b.comment("Quebra por golpes: cada ponto avanca 1 estagio de uma regiao (27 pontos quebram tudo). Golpe fraco (dano < 3)").defineInRange("break_weak", 1, 0, 27);
        NORMAL = b.comment("Golpe normal (dano 3 a 6,9)").defineInRange("break_normal", 3, 0, 27);
        STRONG = b.comment("Golpe forte (dano 7 ou mais)").defineInRange("break_strong", 5, 0, 27);
        ABSORB = b.comment("Fracao da mitigacao de ferro aplicada (1 = igual a armadura de ferro completa)").defineInRange("absorb_fraction", 1.0, 0.0, 1.0);
        ARMOR = b.comment("Pontos de armadura equivalentes dos cristais (ferro = 15)").defineInRange("max_armor_points", 15.0, 0.0, 15.0);
        STAGE_PROT = b.comment("Protecao de uma regiao: intacta, danificada, parcial").defineList("stage_protection", List.of(1.0, 0.75, 0.45), () -> 1.0, o -> o instanceof Double d && d >= 0 && d <= 1);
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
        SPEC = b.build();
    }
    private CrystalConfig() {}
}
