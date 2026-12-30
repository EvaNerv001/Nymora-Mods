package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;

/**
 * CLIENTE: quem está com a ARMADURA DE ESCAMAS ativa (skill "scale_armor", X do Draconato). id da entidade -> início e fim do buff.
 * Cresce escama por escama (GROW_LEN s, pelo modelo modelos_bbmodel/draconian/Draconian_Skill_Animations.bbmodel, animação dragon_scales), fica até o buff acabar e então RECOLHE
 * (RETRACT_LEN s) tocando a mesma animação ao contrário: some primeiro o que cresceu por último (rosto), depois dos ombros para as mãos.
 */
public final class ScaleState {
    public static final float GROW_LEN = 2.4F, RETRACT_LEN = 1.4F;
    private static final Map<Integer, Long> BEGIN = new HashMap<>(), END = new HashMap<>();
    /** buffTicks = duração do buff; ageTicks = há quanto tempo começou (quem passa a ver o jogador depois recebe a armadura já formada). */
    public static void start(int id, int buffTicks, int ageTicks) {
        long b = System.currentTimeMillis() - ageTicks * 50L;
        BEGIN.put(id, b); END.put(id, b + buffTicks * 50L);
    }
    public static void stop(int id) { BEGIN.remove(id); END.remove(id); }
    /** Segundos desde o início (sem limite), ou -1 se não há armadura nem recolhimento em andamento. */
    public static float peek(int id) {
        Long b = BEGIN.get(id);
        if (b == null) return -1F;
        long now = System.currentTimeMillis();
        if (now >= END.get(id) + (long) (RETRACT_LEN * 1000F)) { stop(id); return -1F; }
        return (now - b) / 1000F;
    }
    /** Duração do buff (s): a armadura fica formada até aí e depois recolhe. */
    public static float total(int id) { Long b = BEGIN.get(id), e = END.get(id); return b == null || e == null ? 0F : (e - b) / 1000F; }
    /** Relógio da animação "grow" para desenhar agora (0..GROW_LEN; ao recolher, corre ao contrário), ou -1 se não há nada a desenhar. */
    public static float clock(int id) {
        float s = peek(id);
        if (s < 0F) return -1F;
        float hold = GROW_LEN - 0.001F, total = (END.get(id) - BEGIN.get(id)) / 1000F;
        if (s < GROW_LEN) return s;
        if (s < total) return hold;
        return Math.max(0F, hold - (s - total) * (GROW_LEN / RETRACT_LEN));
    }
    private ScaleState() {}
}
