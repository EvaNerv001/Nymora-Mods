package etherealms.races.client.render;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Qualidade dos efeitos do mod, para rodar bem em PC fraco. Segue as opções de vídeo do próprio jogo:
 * - Gráficos "Rápido" ou Partículas "Mínimas" → 0 (o essencial: formas principais, quase sem brilhos/partículas extras);
 * - Partículas "Reduzidas" → 1 (metade);
 * - senão → 2 (completo).
 * E pela DISTÂNCIA da câmera: longe, os detalhes pequenos (purpurina, faíscas) nem são desenhados.
 */
public final class FxQuality {
    public static int level() {
        Minecraft mc = Minecraft.getInstance();
        ParticleStatus ps = mc.options.particles().get();
        if (ps == ParticleStatus.MINIMAL || mc.options.graphicsMode().get() == GraphicsStatus.FAST) return 0;
        return ps == ParticleStatus.DECREASED ? 1 : 2;
    }
    /** Quantos de n desenhar neste nível (completo = n, reduzido = metade, mínimo = um quarto). */
    public static int count(int n) { int q = level(); return q == 2 ? n : q == 1 ? (n + 1) / 2 : (n + 3) / 4; }
    /** A câmera está a menos de d blocos? */
    public static boolean near(Vec3 cam, double x, double y, double z, double d) { return cam.distanceToSqr(x, y, z) < d * d; }
    private FxQuality() {}
}
