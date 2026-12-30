package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/** CLIENTE: quem está dando o bote do felino (id da entidade -> quando começou). O RaceLayer lê daqui para a pose e o modelo de garras/cortes. */
public final class PounceState {
    public static final float LEN = 0.9F;   // segundos (igual ao "length" da animação "pounce" em Feline_Pounce.bbmodel)
    private static final Map<Integer, Long> START = new HashMap<>();
    private static final Map<Integer, java.util.List<Integer>> TARGETS = new HashMap<>();
    public static void start(int entityId, java.util.List<Integer> targets) { START.put(entityId, System.currentTimeMillis()); TARGETS.put(entityId, new java.util.ArrayList<>(targets)); }
    /** Ids de TODOS os inimigos atingidos pelo bote (o corte aparece em cada um); lista vazia = errou. */
    public static java.util.List<Integer> targets(int entityId) { return TARGETS.getOrDefault(entityId, java.util.List.of()); }
    /** Alvo sumiu/morreu: o corte dele para de ser desenhado (a pose e as garras continuam até o fim da animação). */
    public static void removeTarget(int entityId, int targetId) { java.util.List<Integer> l = TARGETS.get(entityId); if (l != null) l.remove((Integer) targetId); }
    /** Segundos desde o início do bote, ou -1 se não está dando bote. */
    public static float elapsed(int entityId) {
        Long t = START.get(entityId);
        if (t == null) return -1F;
        float s = (System.currentTimeMillis() - t) / 1000F;
        if (s > LEN) { START.remove(entityId); return -1F; }
        return s;
    }
    /** 0..1: quanto o corpo está "no bote" (agacha rápido, estica, solta). */
    public static float pose(float s) {
        float e = s / LEN;
        if (e < 0.12F) return e / 0.12F;
        if (e < 0.55F) return 1F;
        return Math.max(0F, 1F - (e - 0.55F) / 0.45F);
    }
    /** Quadro (0..15) da folha do corte (512x512, 4x4, quadros de 128): riscos (0-4), forma completa (5), sangue escorre (6-10), desfaz em pixels (11-15). */
    public static final float SLASH_AT = 0.16F;   // o primeiro corte do X começa em 0,16 s (contato em 0,20); o segundo, espelhado, em 0,28 s (contato em 0,32)
    /** -1 enquanto o corte ainda não começou. */
    public static int frame(float s) {
        if (s < SLASH_AT) return -1;
        float u = (s - SLASH_AT) / (LEN - SLASH_AT) * LEN;      // reescala para a linha do tempo original (riscos, forma completa, sangue, pixels)
        float f = u < 0.30F ? u / 0.30F * 5F : u < 0.40F ? 5F : u < 0.62F ? 6F + (u - 0.40F) / 0.22F * 5F : 11F + (u - 0.62F) / 0.28F * 5F;
        return Math.max(0, Math.min(15, (int) f));
    }
    private PounceState() {}
}
