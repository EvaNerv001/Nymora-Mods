package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: animação de habilidade do Demônio em andamento por jogador (1 = Correntes do Inferno, 2 = Portal Profano). Sincronizada por DemonFxPacket. */
public final class DemonState {
    public static final int CHAINS = 1, PORTAL = 2, INTRO = 3, QUICK = 4;
    public static final float CHAINS_LEN = 1.5F, PORTAL_LEN = 6.4F;   // portal = 128 ticks (UnholyPortalEntity.END)
    private record Run(int kind, long t0, java.util.function.DoubleSupplier clock) {}
    private static final Map<Integer, Run> RUN = new HashMap<>();
    public static void start(int id, int kind) { if (kind == 0) RUN.remove(id); else RUN.put(id, new Run(kind, System.currentTimeMillis(), null)); }
    public static Runnable cast(int id, boolean intro, java.util.function.DoubleSupplier clock) {
        Run run = new Run(intro ? INTRO : QUICK, 0, clock);
        RUN.put(id, run);
        return () -> RUN.remove(id, run);
    }
    public static int kind(int id) { Run r = RUN.get(id); return r == null ? 0 : r.kind; }
    public static float len(int kind) {
        if (kind == INTRO || kind == QUICK)
            return etherealms.races.entity.SummonPresentation.SHADOW.duration(kind == INTRO) / 20F;
        return kind == PORTAL ? PORTAL_LEN : CHAINS_LEN;
    }
    /** Segundos desde o início, ou -1 se não há animação (limpa sozinho ao terminar). */
    public static float elapsed(int id) {
        Run r = RUN.get(id); if (r == null) return -1F;
        float s = r.clock == null ? (System.currentTimeMillis() - r.t0) / 1000F : (float)r.clock.getAsDouble();
        if (s > len(r.kind)) { RUN.remove(id); return -1F; }
        return s;
    }
    private DemonState() {}
}
