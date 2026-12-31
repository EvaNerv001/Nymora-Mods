package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Círculo de invocação desenhado por código, para poder ser TRAÇADO aos poucos (anel, estrela, runas, chamas, abismo e pilar). */
final class PentagramFx {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/entity/crystal_white.png");
    private static final float TAU = (float) (Math.PI * 2);

    /** Todos os valores vão de 0 a 1 (spin em radianos). */
    static void draw(PoseStack ps, MultiBufferSource buf, float radius, float ring, float star, float fire, float abyss, float pillar, float spin, float alpha, float time) {
        if (alpha <= 0.01F || radius <= 0.05F) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        PoseStack.Pose p = ps.last();
        if (abyss > 0) disc(vc, p, radius * 0.62F * abyss, 0.015F, argb(alpha * 0.85F, 0x0A0002));
        // anéis: varrem a partir de um ponto, com brilho largo por baixo
        arc(vc, p, radius, 0.11F, ring, spin, argb(alpha * 0.30F, 0xFF1A1A), 0.025F);
        arc(vc, p, radius, 0.035F, ring, spin, argb(alpha, 0xFF3A28), 0.030F);
        arc(vc, p, radius * 0.80F, 0.020F, ring, -spin + 2F, argb(alpha, 0xC4101C), 0.030F);
        // runas entre os anéis, acendendo uma a uma
        int runes = (int) (ring * 18);
        for (int i = 0; i < runes; i++) {
            float a = i * TAU / 18 + spin, r = radius * 0.90F, x = Mth.cos(a) * r, z = Mth.sin(a) * r, s = radius * 0.055F;
            float tx = -Mth.sin(a), tz = Mth.cos(a), nx = Mth.cos(a), nz = Mth.sin(a);
            int c = argb(alpha * (0.65F + 0.35F * Mth.sin(time * 0.25F + i)), 0xFF8A50);
            line(vc, p, x - nx * s, z - nz * s, x + nx * s, z + nz * s, 0.016F, 0.032F, c);
            line(vc, p, x + nx * s * (i % 3 - 1), z + nz * s * (i % 3 - 1), x + tx * s, z + tz * s, 0.016F, 0.032F, c);
            if (i % 2 == 0) line(vc, p, x - tx * s, z - tz * s, x, z, 0.016F, 0.032F, c);
        }
        // pentagrama: cinco traços em sequência, com uma faísca na ponta do traço
        float drawn = star * 5F, sr = radius * 0.80F, turn = -spin * 0.5F;
        for (int i = 0; i < 5 && i < drawn; i++) {
            float a0 = (i * 2 % 5) * TAU / 5 + turn, a1 = ((i + 1) * 2 % 5) * TAU / 5 + turn, k = Math.min(1F, drawn - i);
            float x0 = Mth.cos(a0) * sr, z0 = Mth.sin(a0) * sr, x1 = Mth.lerp(k, x0, Mth.cos(a1) * sr), z1 = Mth.lerp(k, z0, Mth.sin(a1) * sr);
            line(vc, p, x0, z0, x1, z1, 0.12F, 0.034F, argb(alpha * 0.28F, 0xFF1010));
            line(vc, p, x0, z0, x1, z1, 0.034F, 0.040F, argb(alpha, 0xFF4030));
            if (k < 1F) disc2(vc, p, x1, z1, 0.10F, 0.05F, argb(alpha, 0xFFE0A0));
        }
        // chamas nas cinco pontas, acendendo em sequência
        for (int i = 0; i < 5; i++) {
            float lit = Mth.clamp(fire * 5F - i, 0F, 1F);
            if (lit <= 0) continue;
            float a = i * TAU / 5 + turn, x = Mth.cos(a) * sr, z = Mth.sin(a) * sr;
            float h = radius * 0.42F * lit * (0.85F + 0.15F * Mth.sin(time * 0.9F + i * 2));
            flame(vc, p, x, z, radius * 0.09F, h, argb(alpha * 0.8F, 0xE01818));
            flame(vc, p, x, z, radius * 0.045F, h * 0.65F, argb(alpha, 0xFFB040));
        }
        // pilar de energia: parede que sobe e some no topo
        if (pillar > 0) for (int i = 0; i < 40; i++) {
            float a0 = i * TAU / 40 + spin * 2, a1 = (i + 1) * TAU / 40 + spin * 2, r = radius * 0.62F;
            float h = pillar * (1.1F + 0.7F * Math.abs(Mth.sin(i * 2.7F + time * 0.3F)));
            quad(vc, p, Mth.cos(a0) * r, 0.03F, Mth.sin(a0) * r, Mth.cos(a1) * r, 0.03F, Mth.sin(a1) * r,
                Mth.cos(a1) * r, h, Mth.sin(a1) * r, Mth.cos(a0) * r, h, Mth.sin(a0) * r, argb(alpha * pillar * 0.45F, 0xD00818), argb(0F, 0xFF3010));
        }
    }

    private static int argb(float a, int rgb) { return (int) (Mth.clamp(a, 0F, 1F) * 255) << 24 | rgb; }
    private static void arc(VertexConsumer vc, PoseStack.Pose p, float r, float w, float part, float from, int c, float y) {
        int n = (int) Math.ceil(64 * part);
        for (int i = 0; i < n; i++) {
            float a0 = from + i * TAU / 64, a1 = from + Math.min((i + 1) / 64F, part) * TAU;
            quad(vc, p, Mth.cos(a0) * (r - w), y, Mth.sin(a0) * (r - w), Mth.cos(a0) * (r + w), y, Mth.sin(a0) * (r + w),
                Mth.cos(a1) * (r + w), y, Mth.sin(a1) * (r + w), Mth.cos(a1) * (r - w), y, Mth.sin(a1) * (r - w), c, c);
        }
    }
    private static void line(VertexConsumer vc, PoseStack.Pose p, float x0, float z0, float x1, float z1, float w, float y, int c) {
        float dx = x1 - x0, dz = z1 - z0, len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4F) return;
        float ox = -dz / len * w, oz = dx / len * w;
        quad(vc, p, x0 + ox, y, z0 + oz, x0 - ox, y, z0 - oz, x1 - ox, y, z1 - oz, x1 + ox, y, z1 + oz, c, c);
    }
    private static void disc(VertexConsumer vc, PoseStack.Pose p, float r, float y, int c) {
        for (int i = 0; i < 32; i++) {
            float a0 = i * TAU / 32, a1 = (i + 1) * TAU / 32;
            quad(vc, p, 0, y, 0, 0, y, 0, Mth.cos(a1) * r, y, Mth.sin(a1) * r, Mth.cos(a0) * r, y, Mth.sin(a0) * r, c, c);
        }
    }
    private static void disc2(VertexConsumer vc, PoseStack.Pose p, float x, float z, float r, float y, int c) {
        quad(vc, p, x - r, y, z, x, y, z - r, x + r, y, z, x, y, z + r, c, c);
    }
    private static void flame(VertexConsumer vc, PoseStack.Pose p, float x, float z, float w, float h, int c) {
        quad(vc, p, x - w, 0.04F, z, x + w, 0.04F, z, x, h, z, x, h, z, c, c);
        quad(vc, p, x, 0.04F, z - w, x, 0.04F, z + w, x, h, z, x, h, z, c, c);
    }
    private static void quad(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int low, int high) {
        vertex(vc, p, ax, ay, az, low); vertex(vc, p, bx, by, bz, low); vertex(vc, p, cx, cy, cz, high); vertex(vc, p, dx, dy, dz, high);
    }
    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int c) {
        vc.addVertex(p, x, y, z).setColor(c).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0F, 1F, 0F);
    }
    private PentagramFx() {}
}
