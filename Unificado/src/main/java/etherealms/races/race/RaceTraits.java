package etherealms.races.race;

import java.util.Map;

/**
 * Quais opções de personalização cada raça tem. Categorias: 0 cabelo, 1 estilo do cabelo, 2 pele, 3 olhos, 4 rabo/cauda/asas, 5 orelhas/chifres.
 * Raças sem variantes usam somente a categoria de cor. Os nomes ficam no lang:
 * etherealms.cat.<raça>.<categoria> e etherealms.opt.<raça>.<n da categoria>.<n da opção> (sem eles, vale o nome geral).
 */
public final class RaceTraits {
    private static final int[] DEFAULT = {2};
    // ===== EDITE AQUI: opções de cada raça =====
    // A categoria 1 só aparece quando há mais de uma variação.
    private static final int[] BASIC = {1, 2};
    private static final Map<String, int[]> CATS = new java.util.HashMap<>(Map.of(
        "human", new int[0], "feline", BASIC, "avian", BASIC, "blazeborn", BASIC, "elytrian", BASIC,
        "merling", BASIC, "arachnid", BASIC, "enderian", BASIC, "phantom", BASIC, "shulk", BASIC));
    static {
        for (String id : java.util.List.of("fairy","vampire","celestial","merling")) CATS.put(id,new int[]{1});
        CATS.put("naga", new int[]{2, 6}); CATS.put("unicorn", new int[]{1}); CATS.put("oni", new int[]{5, 6}); CATS.put("draconian", new int[]{1, 2, 6}); CATS.put("elf", new int[]{1, 2}); CATS.put("dwarf", new int[]{1, 0}); CATS.put("demon", new int[]{1, 2, 6}); }   // Demônio: 1 = Variação (4 estilos: chifre A/B, com/sem rabo), 2 = cor da pele + rabo, 6 = cor dos chifres
      // Draconato: 1 = Variação (estilo 1/2), 2 = cor das escamas, 6 = cor dos chifres/espinhos · Elfo: 1 = Variação (1 = lisa, 2 = rasgada, 3 = brincos, 4 = coroa de flores), 2 = cor das orelhas
    //   // Oni: só a escolha de CHIFRE (categoria 5: 1 = dois chifres, 2 = chifre único); a máscara tem corda bordada fixa (cor = cor do chifre)
    private static final java.util.Set<String> NO_GENDER = java.util.Set.of("phantom", "shulk", "celestial");   // raças sem Fem/Masc

    /** Raças em que o ESTILO escolhe o modelo inteiro (orelhas + cauda juntas): grupos ears1/tail1 = estilo 1, ears2/tail2 = estilo 2. */
    private static final java.util.Set<String> STYLE_MODEL = java.util.Set.of("feline", "draconian", "elf", "demon", "dwarf", "unicorn", "fairy", "vampire", "celestial", "merling");
    public static boolean styleModel(String race) { return STYLE_MODEL.contains(race); }
    /** Quantas opções tem a "Variação" das raças de modelo por estilo (o Elfo tem 4: lisa / rasgada / brincos / coroa de flores; os 3 estilos de brinco — folha, cristal, pena — são escolhidos numa linha extra da tela; as outras têm 2). */
    public static int styleCount(String race) {
        return switch (race) {
            case "elf", "demon" -> 4;
            case "dwarf", "unicorn" -> 3;
            case "fairy", "celestial" -> 5;
            case "feline", "draconian", "vampire", "merling" -> 2;
            default -> 1;
        };
    }
    public static boolean known(String race) { return CATS.containsKey(race); }
    public static int[] cats(String race) {
        int[] cats = CATS.getOrDefault(race, DEFAULT);
        return cats.length > 0 && styleCount(race) == 1 && cats[0] == 1 ? DEFAULT : cats;
    }
    public static boolean gender(String race) { return !NO_GENDER.contains(race); }
    private RaceTraits() {}
}
