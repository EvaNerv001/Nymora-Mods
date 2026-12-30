package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/**
 * CLIENTE: quem está vestindo a MÁSCARA ONI (skill "oni_mask").
 * Clipe Blender continuo: 0,34 pega na presilha · 0,86 mostra a mascara · 1,58 encaixa · 2,04 rugido · 2,70 segura o rugido · 3,40 fim.
 * TIRAR (1,2 s), fluxo inverso: 0,20 a máscara sai do rosto · encolhe · volta à cintura · o selo reativa.
 */
public final class MaskState {
    public static final float GRAB = 0.34F, PRESENT = 0.86F, PUT = 1.58F, ROAR = 2.04F, HOLD_END = 2.70F, LEN = 3.40F;
    private static final Map<Integer, Long> BEGIN = new HashMap<>(), END = new HashMap<>();
    /** Tempo da animação de TIRAR a máscara (s), nos últimos instantes do buff. A máscara sai do rosto no meio dela. */
    public static final float OFF = 1.2F, OFF_CUT = 0.20F;
    /** A corda aparece quando a máscara encaixa e fica até o início da retirada. */
    public static final float CORD = 1.58F, CORD_OFF = 0.20F;
    /** remainingTicks = quanto falta até a máscara sair (0 = acabou agora); elapsedTicks = há quanto tempo começou (quem entra no alcance depois não repete a animação). */
    public static void start(int entityId, int remainingTicks, int elapsedTicks) {
        long now = now();
        if (remainingTicks <= 0) { BEGIN.remove(entityId); END.remove(entityId); return; }
        BEGIN.put(entityId, now - elapsedTicks * 50L); END.put(entityId, now + remainingTicks * 50L);
    }
    /** Segundos que faltam para a máscara sair (-1 = sem máscara ativa). */
    public static float remaining(int entityId) { Long e = END.get(entityId); return e == null ? -1F : Math.max(0F, (e - now()) / 1000F); }
    /** Segundos da animação de tirar a máscara (0..OFF), ou -1 se não está tirando. */
    public static float takeoff(int entityId) { float s = peek(entityId), r = remaining(entityId); return s >= LEN && r >= 0F && r < OFF ? OFF - r : -1F; }
    /** Segundos desde o início, sem limite (-1 = nunca começou ou já acabou o buff). */
    public static float peek(int entityId) {
        Long b = BEGIN.get(entityId);
        if (b == null) return -1F;
        if (now() >= END.get(entityId)) { BEGIN.remove(entityId); END.remove(entityId); return -1F; }
        return (now() - b) / 1000F;
    }
    /** Segundos da ANIMAÇÃO (0..LEN), ou -1 se não está animando. */
    public static float elapsed(int entityId) { float s = peek(entityId); return s > LEN ? -1F : s; }
    /** A máscara está no rosto (encaixou e o buff ainda dura). */
    public static boolean worn(int entityId) { float r = remaining(entityId); return peek(entityId) >= PUT && (r < 0F || r > OFF - OFF_CUT); }
    /** A corda está em volta da cabeça (antes da máscara chegar ao rosto, enquanto ela está no rosto e até o fim de desamarrar). */
    public static boolean cordShown(int entityId) { float s = peek(entityId), r = remaining(entityId); return s >= CORD && (r < 0F || r > OFF - CORD_OFF); }
    /** A máscara está guardada na presilha da cintura (antes de puxar e depois que o buff acaba). Na retirada ela só reaparece quando a da mão já voltou. */
    public static boolean stored(int entityId) {
        float off = takeoff(entityId);
        if (off >= 0F) return off >= 1.12F;
        float s = peek(entityId);
        return s < GRAB || !worn(entityId) && s >= LEN;
    }
    /** Relógio PRÓPRIO do cliente: só anda com o jogo rodando (pausa do singleplayer e fora do mundo ele para; o tempo da máscara e a animação param junto). */
    private static long CLOCK, LAST_NS;
    private static long now() { return CLOCK; }
    public static void frame(boolean inWorld, boolean paused) {
        long n = System.nanoTime();
        if (LAST_NS != 0L && inWorld && !paused) CLOCK += (n - LAST_NS) / 1_000_000L;
        LAST_NS = n;
        if (!inWorld) { BEGIN.clear(); END.clear(); }                 // saiu do mundo: esquece (o servidor reenvia ao voltar)
    }
    private MaskState() {}
}
