package etherealms.races.race;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
public final class SatyrDashState {
    private static final Map<Integer, Long> START = new HashMap<>();
    private static final Map<Integer, Float> HIT = new HashMap<>();
    public static String clip(int id) { return HIT.containsKey(id) ? "headbutt_hit" : "headbutt_miss"; }
    public static void clear() { guarded=-1; HIT.clear(); START.clear(); }
    private static int guarded=-1;
    private static long until;
    private static Vec3 axis;
    private static double remaining;

    public static boolean guarding(int id) { return guarded==id && System.nanoTime()<until; }
    public static boolean advance(Vec3 dir,double speed) {
        if (axis==null) {
            if (speed<.06) return false;
            axis=dir;
        }
        if (axis.dot(dir)<0) { guarded=-1; return false; }
        return true;
    }
    public static double remaining() { return remaining; }
    public static void consume(double length) {
        remaining-=length;
        if (remaining<=0) guarded=-1;
    }
    public static void start(int id, int phase) {
        if (phase==2) {
            guarded=id;
            axis=null;
            remaining=RamSweep.RANGE;
            until=System.nanoTime()+500_000_000L;
            return;
        }
        if (guarded==id) guarded=-1;
        long now=System.nanoTime();
        if (phase==1) {
            if (HIT.containsKey(id)) return;
            // Os dois clipes compartilham a arrancada. Fazer a transição a partir da pose atual.
            float from=Math.clamp((now-START.getOrDefault(id,now-250_000_000L))*1e-9F,0F,.25F);
            HIT.put(id,from);
            START.put(id,now-250_000_000L);
            return;
        }
        HIT.remove(id);
        START.values().removeIf(t -> now-t>850_000_000L);
        HIT.keySet().retainAll(START.keySet());
        START.put(id,now);
    }

    public static float elapsed(int id) {
        Long t=START.get(id);
        if (t==null) return -1F;
        float s=(System.nanoTime()-t)*1e-9F;
        if (s>=.85F) { START.remove(id); HIT.remove(id); return -1F; }
        Float from=HIT.get(id);
        if (from!=null && s<.33F) {
            float u=Math.clamp((s-.25F)/.08F,0F,1F);
            s+=(from-.25F)*(1-u*u*(3F-2F*u));
        }
        return s;
    }
    public static float weight(float s) { if (s < 0F) return 0F; float u = Math.max(0F, Math.min(1F, Math.min(s/.08F, (.85F-s)/.20F))); return u*u*(3F-2F*u); }
    private SatyrDashState() {}
}
