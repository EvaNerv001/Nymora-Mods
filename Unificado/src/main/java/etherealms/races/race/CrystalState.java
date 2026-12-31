package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: estado visual recebido do servidor, por id de entidade. */
public final class CrystalState {
    public static final class View {
        public long begin, endAt;                       // ms; endAt = 0 enquanto ativa
        public int stages;
        public final long[] brokeAt = new long[Crystals.REGIONS];
        public int stage(int i) { return stages >> (i * 2) & 3; }
        public float age() { return (System.currentTimeMillis() - begin) / 1000F; }
    }
    private static final Map<Integer, View> MAP = new HashMap<>();
    public static void update(int id, int stages, int ageTicks, boolean ending) {
        long now = System.currentTimeMillis();
        View v = MAP.get(id);
        boolean fresh = v == null || ageTicks == 0 || v.endAt != 0;
        if (fresh) { v = new View(); v.begin = now - ageTicks * 50L; MAP.put(id, v); }
        for (int i = 0; i < Crystals.REGIONS; i++)
            if ((stages >> (i * 2) & 3) != v.stage(i)) v.brokeAt[i] = fresh ? 1 : now;
        v.stages = stages;
        if (ending) v.endAt = now;
    }
    public static View get(int id) {
        View v = MAP.get(id);
        if (v != null && v.endAt != 0 && System.currentTimeMillis() - v.endAt > CrystalConfig.FADE.get() * 1000) { MAP.remove(id); return null; }
        return v;
    }
    public static void clear() { MAP.clear(); }
    private CrystalState() {}
}
