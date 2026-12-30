package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: estado visual recebido do servidor, por id de entidade. */
public final class CrystalState {
    public static final int WEAR_STEPS = 60;
    public static final class View {
        public long begin, endAt;                       // ms; endAt = 0 enquanto ativa
        public int stages;
        private int from, target;
        private long changed;
        private boolean pending;

        // Seis passos de 50 ms por transição. Sem repetir fragmentos no rastreamento inicial.
        public int wear(long now) {
            if (changed == 0) return target;
            int step = Math.clamp((now - changed) / 50, 0, 6);
            return from + (target-from)*step/6;
        }

        public boolean takeFragments(long now) {
            if (!pending) return false;
            pending = false;
            return now-changed < 350;
        }
        public final long[] brokeAt = new long[Crystals.REGIONS];
        public int stage(int i) { return stages >> (i * 2) & 3; }
        public float age() { return (System.currentTimeMillis() - begin) / 1000F; }
    }
    private static final Map<Integer, View> MAP = new HashMap<>();
    public static void update(int id, int packed, int ageTicks, boolean ending) {
        int stages = packed & 3, target = Math.min(WEAR_STEPS, packed >>> 2);
        long now = System.currentTimeMillis();
        View v = MAP.get(id);
        boolean fresh = v == null || (ageTicks == 0 && stages == 0 && !ending) || v.endAt != 0;
        if (fresh) { v = new View(); v.begin = now - ageTicks * 50L; MAP.put(id, v); }
        for (int i = 0; i < Crystals.REGIONS; i++)
            if ((stages >> (i * 2) & 3) != v.stage(i)) v.brokeAt[i] = fresh ? 1 : now;
        if (!fresh && target > v.target) {
            v.from = v.wear(now);
            v.changed = now;
            if (stages > v.stages) v.pending = true;
        }
        v.target = target;
        v.stages = stages;
        if (ending) v.endAt = now;
    }
    public static View get(int id) {
        View v = MAP.get(id);
        if (v != null && v.endAt != 0 && System.currentTimeMillis() - v.endAt > FADE_MS) { MAP.remove(id); return null; }
        return v;
    }
    public static final int FADE_MS = 1200;
    public static void remove(int id) { MAP.remove(id); }
    public static void clear() { MAP.clear(); }
    private CrystalState() {}
}
