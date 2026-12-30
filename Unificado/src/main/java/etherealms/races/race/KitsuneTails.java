package etherealms.races.race;

import etherealms.races.data.ModData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Recolher / libertar as nove caudas da Kitsune. Estados: NINE_TAILS(0) -> FOLDING(1) -> ONE_TAIL(2) -> UNFOLDING(3) -> NINE_TAILS.
 *  O SERVIDOR é a única fonte da verdade (valida e grava o tick de início); o cliente só calcula o progresso a partir do estado sincronizado,
 *  então todos veem a mesma animação e ela continua correta após reconectar. Só existe UMA transição por vez. */
public final class KitsuneTails {
    public static final int NINE = 0, FOLDING = 1, ONE = 2, UNFOLDING = 3, DUR = 50;   // 2,5 s
    private static long raw(Player p) { return p.getData(ModData.TAILS); }
    /** Estado atual (transições que já acabaram viram o estado final). */
    public static int state(Player p, long now) {
        long v = raw(p); int s = (int) (v & 3); long st = v >> 2;
        if (s == FOLDING && now - st >= DUR) return ONE;
        if (s == UNFOLDING && now - st >= DUR) return NINE;
        return s;
    }
    /** 0 = nove caudas abertas, 1 = uma cauda; valores no meio = animação. */
    public static float progress(Player p, float now) {
        long v = raw(p); int s = (int) (v & 3); if (s == NINE) return 0F;
        float e = Mth.clamp((now - (v >> 2)) / DUR, 0F, 1F);
        return s == FOLDING ? e : s == UNFOLDING ? 1F - e : 1F;
    }
    public static String label(Player p) {
        return switch (state(p, p.level().getGameTime())) { case NINE -> "Recolher as Caudas"; case ONE -> "Libertar as 9 Caudas"; case FOLDING -> "Recolhendo..."; default -> "Libertando..."; };
    }
    /** Servidor: troca o estado se (e só se) não houver transição em andamento. */
    public static void toggle(ServerPlayer sp) {
        if (!"kitsune".equals(ModData.race(sp))) return;
        long now = sp.level().getGameTime(); int s = state(sp, now);
        if (s == NINE) sp.setData(ModData.TAILS, (now << 2) | FOLDING);
        else if (s == ONE) sp.setData(ModData.TAILS, (now << 2) | UNFOLDING);
        else sp.displayClientMessage(Component.literal("§7As caudas ainda estão se movendo"), true);
    }
    private KitsuneTails() {}
}
