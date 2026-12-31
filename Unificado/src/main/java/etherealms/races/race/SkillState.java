package etherealms.races.race;

/** Recargas que o CLIENTE conhece (o servidor é quem manda). Sem nenhuma classe do cliente aqui, para poder ser usada pelo pacote em qualquer lado. */
public final class SkillState {
    public static final long[] END = new long[Skills.MAX], TOTAL = new long[Skills.MAX];
    /** ticks = o que FALTA; total = a recarga inteira (o traço do HUD = falta/total, então reapertar durante a recarga não o reinicia). */
    public static void start(int slot, int ticks, int total) { if (slot < 0 || slot >= Skills.MAX) return; TOTAL[slot] = Math.max(ticks, total) * 50L; END[slot] = System.currentTimeMillis() + ticks * 50L; }
    public static long remaining(int slot) { return Math.max(0L, END[slot] - System.currentTimeMillis()); }
    public static void clear() { ORC.clear(); HIT.clear(); THROW.clear(); for (int i = 0; i < Skills.MAX; i++) { END[i] = 0L; TOTAL[i] = 0L; } }
    private static final java.util.Map<Integer, Long> ORC = new java.util.HashMap<>(), HIT = new java.util.HashMap<>();
    public static void orcFx(int id, int phase) { (phase == 0 ? ORC : phase == 1 ? HIT : THROW).put(id, System.nanoTime()); }   // 0 = Postura | 1 = golpe recebido | 2 = Arremesso Brutal
    private static final java.util.Map<Integer, Long> THROW = new java.util.HashMap<>();
    /** Segundos desde o Arremesso Brutal (−1 = nenhum / acabou: dura 1,2 s). */
    public static float throwAge(int id) { Long s = THROW.get(id); if (s == null) return -1; float t = (System.nanoTime() - s) / 1_000_000_000F; if (t > 1.2F) { THROW.remove(id); return -1; } return t; }
    public static float orcAge(int id, boolean hit) {
        var map = hit ? HIT : ORC; Long start = map.get(id); if (start == null) return -1;
        float t = (System.nanoTime()-start)/1_000_000_000F;
        if (t > (hit ? .35F : 9.25F)) { map.remove(id); return -1; } return t;
    }
    private SkillState() {}
}
