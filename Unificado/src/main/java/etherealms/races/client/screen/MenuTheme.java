package etherealms.races.client.screen;

import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Tema do menu de raça (config de CLIENTE, só vale neste computador): config/etherealms_races-client.toml -> theme = "roxo" ou "evangelion". */
public final class MenuTheme {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<String> THEME;
    static {
        var b = new ModConfigSpec.Builder();
        THEME = b.comment("Tema do menu de raca: roxo, carmesim ou evangelion").define("theme", "roxo", o -> "roxo".equals(o) || "carmesim".equals(o) || "evangelion".equals(o));
        SPEC = b.build();
    }
    // cor original -> {roxo, evangelion, carmesim}. Para ajustar uma cor, mude só aqui.
    private static final Map<Integer, int[]> MAP = Map.ofEntries(
        Map.entry(0x000002, new int[]{0x0A0A0C, 0x050308, 0x0A0A0C}),
        Map.entry(0x000005, new int[]{0x050507, 0x030205, 0x050507}),
        Map.entry(0x0C0618, new int[]{0x110B1E, 0x07040C, 0x110B1E}),
        Map.entry(0x0F0818, new int[]{0x150E24, 0x0A0610, 0x150E24}),
        Map.entry(0x120826, new int[]{0x1B1230, 0x120A1E, 0x1B1230}),
        Map.entry(0x140A26, new int[]{0x1E1434, 0x130B20, 0x1E1434}),
        Map.entry(0x160A2A, new int[]{0x201638, 0x150C22, 0x201638}),
        Map.entry(0x1B0E3A, new int[]{0x291C4A, 0x1A0F2C, 0x291C4A}),
        Map.entry(0x1B1430, new int[]{0x251C40, 0x181024, 0x251C40}),
        Map.entry(0x1E1236, new int[]{0x281D45, 0x1C1030, 0x281D45}),
        Map.entry(0x240F4A, new int[]{0x2F2056, 0x2A0F4A, 0x2F2056}),
        Map.entry(0x241C3C, new int[]{0x31264F, 0x201433, 0x31264F}),
        Map.entry(0x2A1260, new int[]{0x33265A, 0x35155C, 0x33265A}),
        Map.entry(0x2A1458, new int[]{0x33265A, 0x321656, 0x33265A}),
        Map.entry(0x2E1A5C, new int[]{0x3A2C66, 0x33195A, 0x3A2C66}),
        Map.entry(0x3A2470, new int[]{0x47367F, 0x4B2380, 0x47367F}),
        Map.entry(0x3B1A7A, new int[]{0x45308A, 0x4A1C86, 0x45308A}),
        Map.entry(0x4C2A8F, new int[]{0x5B44A0, 0x5E2E9C, 0x6A3FA8}),
        Map.entry(0x7C3AED, new int[]{0x7F4FEA, 0x5B2599, 0x7F4FEA}),
        Map.entry(0x8F63E8, new int[]{0x8F63E8, 0x6FBF3A, 0x8F63E8}),
        Map.entry(0x9F67FF, new int[]{0x9F67FF, 0x7B38C4, 0xE0405A}),
        Map.entry(0x9F7AEA, new int[]{0x9F7AEA, 0x7CCB45, 0x9F7AEA}),
        Map.entry(0xB28CFF, new int[]{0xB28CFF, 0x8BE04E, 0xB28CFF}),
        Map.entry(0xC4A1FF, new int[]{0xC4A1FF, 0x9BF05A, 0xF2677A}),
        Map.entry(0xE3D2FF, new int[]{0xE6D8FF, 0xD5FFB8, 0xFFD3D8}),
        Map.entry(0xE6E8F4, new int[]{0xE8E8EC, 0xECECEC, 0xE8E8EC}),
        Map.entry(0xEFE7FF, new int[]{0xF2F2F4, 0xF1F5EE, 0xF2F2F4}),
        Map.entry(0xB9A6E6, new int[]{0xBBA8EA, 0xA9D894, 0xC9A8E8}),
        Map.entry(0xE9C46A, new int[]{0xE6C47A, 0xFF7A1A, 0xE8576B}),
        Map.entry(0xF6DC8A, new int[]{0xF4DC9C, 0xFFA94D, 0xFF8E9C}),
        Map.entry(0x9A7B2E, new int[]{0x8F7A48, 0xA84A0C, 0xA8323F}));
    public static boolean eva() { return SPEC.isLoaded() && "evangelion".equals(THEME.get()); }
    private static int idx() { if (!SPEC.isLoaded()) return 0; String t = THEME.get(); return "evangelion".equals(t) ? 1 : "carmesim".equals(t) ? 2 : 0; }
    /** Troca o RGB pelo do tema, mantendo a transparência. */
    public static int c(int argb) {
        int[] v = MAP.get(argb & 0xFFFFFF);
        return v == null ? argb : argb & 0xFF000000 | v[idx()];
    }
    private MenuTheme() {}
}
