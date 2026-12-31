package etherealms.races.race;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Habilidades das raças: 2 por raça (teclas Z e X), e uma 3ª opcional (tecla C). Só a DEFINIÇÃO (id, recarga, cor) — o efeito de cada uma entra em SkillEffects.cast.
 * Skill nova: 1) uma linha em add(...)   2) ícone textures/skill/<id>.png (128x128)   3) lang: etherealms.skill.<id> e etherealms.skill.<id>.desc
 */
public final class Skills {
    public static boolean testing() {
        return !CrystalConfig.SPEC.isLoaded() || CrystalConfig.TEST_NO_COOLDOWNS.get();
    }
    public record Skill(String id, int cooldown, int color) {
        public int cooldown() { if (testing()) return 0; return id.equals("peak_leap") && CrystalConfig.SPEC.isLoaded() ? CrystalConfig.PEAK_COOLDOWN.get() : cooldown; }
        public String nameKey() { return "etherealms.skill." + id; }
        public String descKey() { return "etherealms.skill." + id + ".desc"; }
    }
    public static final int MAX = 3;   // Z, X e C (a 3ª só existe nas raças que juntaram skills dos dois Unificados: Sátiro e Slime)
    private static final Map<String, List<Skill>> BY = new HashMap<>();
    /** race, cor (RGB) da raça, habilidade 1 = DANO e habilidade 2 = UTILIDADE (cada uma: id + recarga em segundos) */
    // ===== ONDE MEXER NAS RECARGAS (cooldown) — hoje TODAS estão desligadas, menos a hell_chains do Demônio (22 s) (ver README.md, "Recargas") =====
    // Para religar: na linha add(...) abaixo, troque os dois "0" de new Skill(...) por cd1 e cd2. Os segundos de cada raça ficam no bloco static.
    // Exceção: a Cristalização Dracônica (scale_armor) usa "cooldown_seconds" em serverconfig/etherealms_races-server.toml (padrão em CrystalConfig.java).
    private static void add(String race, int color, String id1, int cd1, String id2, int cd2) { BY.put(race, List.of(new Skill(id1, 0, color), new Skill(id2, 0, color))); }   // SEM RECARGA (cd1/cd2 ignorados)
    static {
        // race, cor, DANO (id, recarga s), UTILIDADE (id, recarga s)
        BY.put("elf", List.of(new Skill("forest_blessing", 0, 0x5AC85A), new Skill("astral_arrows", 0, 0x5AC85A)));   // recarga real da Bênção: config forest_blessing
        add("human",     0xF0C850, "heroic_strike", 8, "second_wind", 40);
        BY.put("kitsune", List.of(new Skill("ninefold_rupture", 30, 0xFF8C28), new Skill("phantom_reflex", PhantomReflex.TEST_MODE ? 0 : 35, 0xFF8C28)));   // X: Reflexo Fantasma COM recarga (35 s)
        add("draconian", 0xD23228, "dragon_breath", 14, "scale_armor", 40);
        add("fairy",     0xFF96E6, "pixie_dust", 12, "flutter", 15);
        add("oni",       0xBE1E3C, "ground_smash", 14, "oni_mask", 0);
        BY.put("orc", List.of(new Skill("cleave", 0, 0x6EA03C), new Skill("war_cry", 35, 0x6EA03C)));
        add("feline",    0xFAAA28, "pounce", 8, "night_eyes", 30);
        BY.put("slime", List.of(new Skill("split", 0, 0x78E664), new Skill("imitacao", 0, 0x78E664), new Skill("bounce", 0, 0x78E664)));   // X: Imitação (Mimicry) · C: Quique (versão da Eva)
        add("unicorn",   0xC896FF, "horn_charge", 12, "healing_light", 30);
        add("celestial", 0xFFF0AA, "radiance", 16, "ascend", 25);
        add("vampire",   0xAA1428, "blood_drain", 10, "bat_form", 35);
        add("merling",   0x3CBEE6, "tidal_wave", 14, "aqua_breath", 40);
        add("naga",      0x28AA82, "venom_spit", 9, "coil", 35);
        BY.put("satyr", List.of(new Skill("peak_leap", 12, 0xAA8246), new Skill("headbutt", 0, 0xAA8246), new Skill("pan_flute", 0, 0xAA8246)));   // Z: Salto dos Picos · X: Chifrada · C: Canção da Montanha
        BY.put("demon", List.of(new Skill("hell_chains", 0, 0xC82878), new Skill("unholy_portal", 0, 0xC82878)));   // Correntes do Inferno COM recarga (22 s); o Portal fica como estava
        add("dwarf",     0xA0AABE, "forge_strike", 9, "stone_skin", 35);
    }
    public static List<Skill> of(String race) { return BY.getOrDefault(race == null ? "" : race, List.of()); }
    private Skills() {}
}
