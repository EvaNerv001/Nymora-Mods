package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.KitsuneTails;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * CLIENTE: pozinho espiritual ao recolher / libertar as caudas da Kitsune.
 * 8 caudas laterais × poucos motes (orçamento RTX 3050). Recolher: o pó sai das pontas e deriva ao centro / para cima.
 * Libertar: o pó junta-se e as caudas voltam a crescer. Sem partículas vanilla.
 */
final class KitsuneTailFx {
    private static final ResourceLocation RING = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/spirit_ring.png");
    private static final Matrix4f I = new Matrix4f();
    private static final int MOTES = 4;   // por cauda lateral

    /** Depois do modelo: TIPS ainda válidos (RaceLayer só limpa depois disto). Não mexe nas chamas da Ruptura. */
    static void afterModel(AbstractClientPlayer p, MultiBufferSource buf, float pt, float fold) {
        if (fold <= 0.01F || fold >= 0.995F) return;
        Vector3f[] t = BbModel.TIPS; if (t == null) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        int st = KitsuneTails.state(p, p.level().getGameTime());
        boolean unfold = st == KitsuneTails.UNFOLDING;
        float age = p.level().getGameTime() + pt;
        Camera cam = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(cam.getLeftVector()).negate(), up = new Vector3f(cam.getUpVector());
        Vector3f mid = Float.isFinite(t[4].x) ? t[4] : null;
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(RING));
        float wave = Mth.sin(fold * Mth.PI);                                      // mais pó no meio da transição
        for (int i = 0; i < 9; i++) {
            if (i == 4) continue;
            if (!Float.isFinite(t[i].x)) continue;                                // cauda já sumiu neste quadro
            float f = BbModel.foldLocal(fold, i);
            float vis = BbModel.foldSegScale(f, 4);                               // ponta some primeiro: o emissor acompanha
            if (f <= 0.02F) continue;
            Vector3f tip = t[i], dest = mid != null ? mid : tip;
            for (int k = 0; k < MOTES; k++) {
                float u = (age * 0.038F + k / (float) MOTES + i * 0.13F) % 1F;
                float drift = unfold ? 1F - u : u;                                // libertar: o pó junta-se na ponta que volta
                Vector3f c = new Vector3f(tip).lerp(dest, 0.42F * drift);
                c.y += 0.06F + 0.22F * drift;
                float sw = age * 0.11F + k * 1.7F + i;
                c.x += Mth.cos(sw) * 0.05F * (1F - 0.4F * drift);
                c.z += Mth.sin(sw) * 0.05F * (1F - 0.4F * drift);
                float life = unfold ? (0.35F + 0.65F * (1F - u)) : (1F - u);
                int a = (int) (210 * wave * life * (0.35F + 0.65F * (1F - vis * 0.5F)));
                boolean cyan = ((i + k) & 1) == 0;
                float sz = 0.028F + 0.018F * (1F - u);
                mote(vc, c, right, up, sz, cyan ? 168 : 255, cyan ? 232 : 214, cyan ? 255 : 232, a);
            }
        }
        if (mid != null && fold > 0.72F) {                                        // redemoinho barato na cauda que fica
            float pw = Mth.clamp((fold - 0.72F) / 0.28F, 0F, 1F);
            for (int k = 0; k < 3; k++) {
                float a0 = age * 0.16F + k * 2.094F;
                Vector3f c = new Vector3f(mid).add(Mth.cos(a0) * 0.10F, 0.08F + 0.04F * Mth.sin(age * 0.2F + k), Mth.sin(a0) * 0.10F);
                int a = (int) (160 * pw * wave);
                mote(vc, c, right, up, 0.026F, k == 1 ? 170 : 255, k == 1 ? 230 : 220, 255, a);
            }
        }
    }

    private static void mote(VertexConsumer vc, Vector3f c, Vector3f right, Vector3f up, float s, int r, int g, int b, int a) {
        if (a <= 4) return;
        float rx = right.x * s, ry = right.y * s, rz = right.z * s, ux = up.x * s, uy = up.y * s, uz = up.z * s;
        corner(vc, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz, 0F, 1F, r, g, b, a);
        corner(vc, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz, 1F, 1F, r, g, b, a);
        corner(vc, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz, 1F, 0F, r, g, b, a);
        corner(vc, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz, 0F, 0F, r, g, b, a);
    }

    private static void corner(VertexConsumer vc, float x, float y, float z, float u, float v, int r, int g, int b, int a) {
        vc.addVertex(I, x, y, z).setColor(r, g, b, Math.max(0, Math.min(255, a))).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0F, 1F, 0F);
    }

    private KitsuneTailFx() {}
}
