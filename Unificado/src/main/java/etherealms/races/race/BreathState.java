package etherealms.races.race;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * CLIENTE: quem está soprando fogo (skill "dragon_breath", Z do Draconato). id da entidade -> início.
 * Linha do tempo (s): 0,00 preparação · 0,55 acumula fogo · 1,20 movimento para o sopro · 1,40 SOPRO (fogo) · 2,60 fim do fogo · 3,40 fim da animação.
 * SEGURAR: enquanto o servidor não manda parar (tecla apertada e fôlego sobrando), o tempo fica em laço na janela [1,70 ; 2,00) (período de 0,3 s = o intervalo
 * dos pulsos de fogo), então a pose, o fogo e os trancos de câmera continuam sem emendas. Ao soltar/acabar o fôlego a animação segue para o fim.
 */
public final class BreathState {
    public static final float RANGE = 22F;                 // alcance do fogo (visual no cliente = dano no servidor)
    public static final float MAX_SUSTAIN = 8.0F;          // segundos de fogo contínuo (a partir de BLOW) = barra de fôlego
    public static final float PREP = 0.10F, CHARGE = 0.50F, BLOW = 0.65F, BLOW_END = 1.85F, LEN = 2.05F;
    private static final float LOOP_TOP = 1.55F, PERIOD = 0.3F;
    private static final Map<Integer, Long> START = new HashMap<>();
    private static final Map<Integer, Float> SKIP = new HashMap<>();
    private static final Set<Integer> HOLD = new HashSet<>();
    public static void start(int id) { START.put(id, System.currentTimeMillis()); SKIP.put(id, 0F); HOLD.add(id); }
    /** O servidor mandou parar de sustentar: o fogo apaga logo (some em ~0,2 s) e a pose volta ao normal. */
    public static void release(int id) {
        if (!HOLD.remove(id)) return;
        Long t = START.get(id); if (t == null) return;
        float s = elapsed(id), want = BLOW_END - 0.2F;
        if (s >= 0F && s < want) START.put(id, System.currentTimeMillis() - (long) ((want + SKIP.getOrDefault(id, 0F)) * 1000F));
    }
    /** Segundos desde o início, ou -1 se não está soprando (some sozinho ao acabar). */
    public static float elapsed(int id) {
        Long t = START.get(id);
        if (t == null) return -1F;
        float real = (System.currentTimeMillis() - t) / 1000F, sk = SKIP.getOrDefault(id, 0F), raw = real - sk;
        if (HOLD.contains(id)) {
            if (real > BLOW + MAX_SUSTAIN + 1F) { HOLD.remove(id); }                                   // segurança: o servidor nunca mandou parar
            else while (raw >= LOOP_TOP) { sk += PERIOD; raw -= PERIOD; SKIP.put(id, sk); }
        }
        if (raw > LEN) { START.remove(id); SKIP.remove(id); HOLD.remove(id); return -1F; }
        return raw;
    }
    /** Está soprando e ainda pode segurar (a tecla decide no servidor). */
    public static boolean holding(int id) { return HOLD.contains(id) && elapsed(id) >= 0F; }
    /** Fôlego restante 0..1 (1 = cheio) enquanto sustenta; -1 se não há barra para mostrar. */
    public static float breathLeft(int id) {
        if (!holding(id)) return -1F;
        float since = (System.currentTimeMillis() - START.get(id)) / 1000F - BLOW;
        return Math.max(0F, Math.min(1F, 1F - Math.max(0F, since) / MAX_SUSTAIN));
    }
    /** A boca está aberta (do movimento para o sopro até logo depois do fim do fogo). */
    public static boolean mouthOpen(int id) { float s = elapsed(id); return s >= CHARGE + 0.04F && s <= BLOW_END + 0.25F; }
    private BreathState() {}
}
