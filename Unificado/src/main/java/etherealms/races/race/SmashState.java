package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: quem está dando o Esmagar o Chão do Oni (skill "ground_smash", Z). Pose = SmashMotion.LEN; efeitos (rachadura no chão) duram até LEN_FX. */
public final class SmashState {
    public static final float LEN_FX = 2.5F;
    private static final Map<Integer, Long> START = new HashMap<>();
    public static void start(int id) { START.put(id, System.currentTimeMillis()); }
    public static float elapsed(int id) { float s = peek(id); if (s > LEN_FX) { START.remove(id); return -1F; } return s; }
    public static float peek(int id) { Long t = START.get(id); return t == null ? -1F : (System.currentTimeMillis() - t) / 1000F; }
    private SmashState() {}
}
