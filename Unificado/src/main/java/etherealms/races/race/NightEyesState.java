package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: quem acabou de usar a Visão Noturna do felino (id da entidade -> início). Dirige o clarão dos olhos, a pose da cabeça e o brilho na tela. */
public final class NightEyesState {
    public static final float LEN = 3.0F;      // quanto tempo o estado "acabou de ativar" vale (o brilho depois segue o efeito de poção)
    private static final Map<Integer, Long> START = new HashMap<>();
    public static void start(int entityId) { START.put(entityId, System.currentTimeMillis()); }
    /** Segundos desde a ativação, ou -1. */
    public static float elapsed(int entityId) {
        Long t = START.get(entityId);
        if (t == null) return -1F;
        float s = (System.currentTimeMillis() - t) / 1000F;
        if (s > LEN) { START.remove(entityId); return -1F; }
        return s;
    }
    private NightEyesState() {}
}
