package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** Linha do tempo local em milissegundos do clipe peak_leap, guiada pelos marcos do servidor. */
public final class PeakLeapState {
    private static final Map<Integer, PeakLeapState> STATES = new HashMap<>();
    private int cue;
    private float power;
    public static float intensity(int id,float t) {
        var s=STATES.get(id);
        if (s==null || s.cue<=200) return 1F;
        float blend=Math.clamp((t-.2F)/.13F,0F,1F);
        return 1F - (.36F*(1-s.power))*blend*blend*(3-2*blend);
    }
    private long since;
    private float from;

    private float sample(long now) {
        float elapsed = (now-since)/1_000_000F;
        if (cue <= 200) {
            if (cue==200) return 200F;
            float duration = CrystalConfig.SPEC.isLoaded() ? CrystalConfig.PEAK_CHARGE.get()*50F : 1500F;
            return Math.min(200F,cue+200F*elapsed/duration);
        }
        if (cue == 1375) {
            // Mesmo ao tocar uma plataforma alta, amortece a passagem para o contato.
            float u = Math.min(1F,elapsed/65F);
            return from + (1375F-from)*u*u*(3-2*u) + Math.max(0F,elapsed-65F);
        }
        float limit = cue<850 ? 848F : 1374F;
        float target = Math.min(limit,cue+Math.min(170F,elapsed));
        float u = Math.min(1F,elapsed/105F);
        return from + Math.max(0F,target-from)*u*u*(3-2*u);
    }

    public static void update(int id,int cue) { update(id,cue,100); }
    public static void update(int id,int cue,int power) {
        if (cue<0) { STATES.remove(id); return; }
        long now=System.nanoTime();
        PeakLeapState state=STATES.computeIfAbsent(id,k->new PeakLeapState());
        state.from = cue==0 || state.since==0 ? cue : state.sample(now);
        state.power=power*.01F;
        state.cue=cue;
        state.since=now;
    }

    public static float charge(int id) {
        var state = STATES.get(id);
        return state==null || state.cue>200 ? -1F : state.sample(System.nanoTime())/200F;
    }

    public static float time(int id) {
        var state=STATES.get(id);
        if (state==null) return -1;
        long now=System.nanoTime();
        float ms=state.sample(now);
        if (ms>=1850 || state.cue>200 && now-state.since>11_000_000_000L) { STATES.remove(id); return -1; }
        return ms*.001F;
    }
    public static void clear() { STATES.clear(); }
    private PeakLeapState() {}
}