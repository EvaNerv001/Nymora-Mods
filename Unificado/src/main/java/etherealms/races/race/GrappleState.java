package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * GANCHO MECÂNICO (X do Humano), lado do cliente: o que cada jogador disparou.
 * Preenchido pelo GrappleFxPacket; desenhado por client/render/GrappleFx (gancho voando, cravado, corda até a mão).
 * Sem classes de cliente aqui: o pacote é registrado também no servidor.
 */
public final class GrappleState {
    /** Alcance do cabo em blocos (servidor e cliente usam o mesmo número). */
    public static final double RANGE = 24.0;
    /** Velocidade do gancho voando (blocos por tick) e quanto tempo ele leva para voltar à mão ao soltar. */
    public static final double SPEED = 3.0;
    public static final int RETRACT = 5;

    public static final class Shot {
        public final Vec3 anchor; public final Direction face; public final long start; public final int flight;
        public long release = -1L;                 // tick em que soltou (-1 = ainda preso/voando)
        public Vec3 last, lastDir, releasePos;     // usados pelo desenho (onde estava no último quadro)
        Shot(Vec3 anchor, Direction face, long start, int flight) { this.anchor = anchor; this.face = face; this.start = start; this.flight = flight; }
    }
    private static final Map<Integer, Shot> SHOTS = new HashMap<>();

    /** flight >= 0: novo disparo (ticks até cravar). flight < 0: soltou (o gancho volta para a mão). */
    public static void packet(int entityId, Vec3 anchor, int face, int flight, long now) {
        if (flight < 0) { Shot s = SHOTS.get(entityId); if (s != null && s.release < 0) s.release = now; return; }
        SHOTS.put(entityId, new Shot(anchor, Direction.from3DDataValue(face), now, flight));
    }
    public static Shot get(int entityId) { return SHOTS.get(entityId); }
    public static Map<Integer, Shot> all() { return SHOTS; }
    public static void clear() { SHOTS.clear(); }
}
