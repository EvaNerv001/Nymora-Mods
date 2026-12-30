package etherealms.races.client.render;

import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.ModData;
import etherealms.races.race.SmashState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * KANABÔ do Oni (clava de ferro cravejada): só aparece durante o Esmagar o Chão, preso à mão direita (acompanha a pose de SmashMotion).
 * Usa textures/entity/kanabo.png (atlas 64x32). Cabo na mão (HAND_*), tamanho em SIZE. Eixo da arma = +Y local do braço.
 */
public class KanaboLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath("etherealms_races", "textures/entity/kanabo.png");   // atlas 64x32
    // regiões do atlas (px): madeira, couro, ferro, cabeça queimada, gema, ponta do espeto
    private static final int[] WOOD = {0, 0, 16, 16}, WRAP = {16, 0, 32, 16}, IRON = {32, 0, 48, 16}, HEAD = {48, 0, 64, 16}, GEM = {0, 16, 8, 24}, TIP = {8, 16, 16, 24};
    /** Palma no espaço do braço direito (px): o cabo ATRAVESSA o punho (perpendicular ao antebraço), como se segura um bastão. */
    private static final float HAND_X = 0F, HAND_Y = 8F, HAND_Z = 0F;
    /** Tamanho geral: o modelo tem 46 px (pomo 4 + cabo 18 + cabeça 24); 0,62 => ~28 px no jogo. */
    private static final float SIZE = 0.62F, GRIP_Y = 12F;   // GRIP_Y = ponto do cabo que fica na mão (meio do couro)
    private static final float[] HY = {24.4F, 29.5F, 34.5F, 39.5F, 44.0F}, HH = {2.0F, 2.3F, 2.6F, 2.85F, 3.0F};   // altura e meia-largura da cabeça (afina para baixo: 4 -> 6 px)
    public KanaboLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float pt, float age, float headYaw, float headPitch) {
        if (!"oni".equals(ModData.race(p)) || p.isInvisible()) return;
        float s = SmashState.peek(p.getId());
        if (s < 0F || s > SmashMotion.LEN) return;
        float k = SmashMotion.club(s);
        if (k <= 0.01F) return;
        ps.pushPose();
        getParentModel().rightArm.translateAndRotate(ps);
        draw(ps, buf, light, k, SmashMotion.psi(s) - getParentModel().rightArm.xRot);
        ps.popPose();
    }

    private static float half(float y) {
        for (int i = 0; i < HY.length - 1; i++) if (y <= HY[i + 1]) return HH[i] + (HH[i + 1] - HH[i]) * Math.max(0F, (y - HY[i]) / (HY[i + 1] - HY[i]));
        return HH[HH.length - 1];
    }
    /** Desenha o kanabô no espaço do braço direito; k = escala 0..1; phi = giro do cabo em torno do punho (X), calculado por quem chama para o ângulo da arma no mundo. */
    public static void draw(PoseStack ps, MultiBufferSource buf, int light, float k, float phi) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TEX));
        ps.pushPose();
        ps.translate(HAND_X / 16F, HAND_Y / 16F, HAND_Z / 16F);
        ps.mulPose(Axis.XP.rotation(phi));
        float sc = k * SIZE / 16F; ps.scale(sc, sc, sc);
        ps.translate(0F, -GRIP_Y, 0F);
        int L = light;
        // eixo da arma = +Y: pomo 0-4 | cabo 4-22 | anel 22-24,4 | cabeça 24,4-44 | tampa 44-46
        box(ps, vc, IRON, -0.8F, 0F, -0.8F, 0.8F, 4.0F, 0.8F, L);                    // haste do pomo
        oct(ps, vc, IRON, 1.5F, 3.4F, 4.3F, L);                                       // prato do pomo
        for (int q = 0; q < 4; q++) {                                                 // 4 volutas (flâmulas de ferro) em S
            ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(90F * q));
            box(ps, vc, IRON, 0.7F, 0.2F, -0.4F, 2.3F, 1.0F, 0.4F, L);
            box(ps, vc, IRON, 1.9F, 1.0F, -0.4F, 2.3F, 2.5F, 0.4F, L);
            box(ps, vc, IRON, 1.0F, 2.1F, -0.4F, 1.9F, 2.5F, 0.4F, L);
            ps.popPose();
        }
        oct(ps, vc, IRON, 1.5F, 4.3F, 5.6F, L);                                       // manga inferior
        box(ps, vc, WOOD, -0.9F, 5.6F, -0.9F, 0.9F, 8.4F, 0.9F, L);                   // cabo de madeira
        box(ps, vc, WRAP, -1.05F, 8.4F, -1.05F, 1.05F, 19.0F, 1.05F, L);              // trançado de couro (onde fica a mão)
        box(ps, vc, WOOD, -0.9F, 19.0F, -0.9F, 0.9F, 22.0F, 0.9F, L);
        oct(ps, vc, IRON, 1.9F, 22.0F, 24.4F, L);                                     // anel ornamental (sem gema)
        for (int q = 0; q < 4; q++) { ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(90F * q)); box(ps, vc, TIP, 1.85F, 22.6F, -0.35F, 2.2F, 23.8F, 0.35F, L); ps.popPose(); }   // 4 rebites no anel
        for (int i = 0; i < HY.length - 1; i++) oct(ps, vc, HEAD, (HH[i] + HH[i + 1]) / 2F, HY[i], HY[i + 1], L);   // cabeça: 4 segmentos que engrossam para a ponta
        for (int i = 1; i < 4; i++) oct(ps, vc, IRON, HH[i] + 0.18F, HY[i] - 0.4F, HY[i] + 0.4F, L);                  // cintas de ferro
        oct(ps, vc, IRON, 3.3F, 44.0F, 45.3F, L);                                     // tampa de ferro maciça
        box(ps, vc, IRON, -0.8F, 45.3F, -0.8F, 0.8F, 45.9F, 0.8F, L);                 // rebite central
        for (int q = 0; q < 4; q++) { ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(90F * q)); box(ps, vc, IRON, 2.9F, 43.4F, -0.5F, 3.7F, 44.7F, 0.5F, L); ps.popPose(); }   // pétalas da ponta
        float[] sy = {27.0F, 30.9F, 34.3F, 37.7F, 41.2F};                             // 5 anéis de espinhos, alternando 0 / 45 graus (espiral)
        for (int i = 0; i < sy.length; i++) {
            float r = half(sy[i]), len = i < 2 ? 1.0F : 2.0F;                          // 1x1x1 embaixo, 1x1x2 em cima
            ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(45F * (i % 2)));
            for (int q = 0; q < 4; q++) {
                ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(90F * q));
                box(ps, vc, IRON, r - 0.15F, sy[i] - 0.65F, -0.65F, r + 0.85F, sy[i] + 0.65F, 0.65F, L);              // base quadrada (~1,3)
                box(ps, vc, TIP, r + 0.85F, sy[i] - 0.42F, -0.42F, r + 1.85F, sy[i] + 0.42F, 0.42F, L);              // corpo do espinho
                if (len > 1.5F) box(ps, vc, TIP, r + 1.85F, sy[i] - 0.2F, -0.2F, r + 0.85F + len + 0.8F, sy[i] + 0.2F, 0.2F, L);   // ponta fina (espinhos de cima: 1x1x2+)
                ps.popPose();
            }
            ps.popPose();
        }
        ps.popPose();
    }

    /** Prisma de 8 lados: caixa + a mesma caixa girada 45° (visual de cilindro grosso). */
    private static void oct(PoseStack ps, VertexConsumer vc, int[] r, float h, float y0, float y1, int l) {
        box(ps, vc, r, -h, y0, -h, h, y1, h, l);
        ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(45F));
        box(ps, vc, r, -h, y0, -h, h, y1, h, l);
        ps.popPose();
    }
    private static void box(PoseStack ps, VertexConsumer vc, int[] r, float x0, float y0, float z0, float x1, float y1, float z1, int l) {
        PoseStack.Pose p = ps.last();
        q(p, vc, r, l, 0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        q(p, vc, r, l, 0, 0, 1, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1);
        q(p, vc, r, l, -1, 0, 0, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1);
        q(p, vc, r, l, 1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        q(p, vc, r, l, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
        q(p, vc, r, l, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }
    /** Cada face usa a região inteira do atlas (u,v em 0..1 do atlas 64x32). Cantos: (u0,v1) (u1,v1) (u1,v0) (u0,v0). */
    private static void q(PoseStack.Pose p, VertexConsumer vc, int[] r, int l, float nx, float ny, float nz, float... c) {
        float u0 = (r[0] + 0.5F) / 64F, u1 = (r[2] - 0.5F) / 64F, v0 = (r[1] + 0.5F) / 32F, v1 = (r[3] - 0.5F) / 32F;
        float[] us = {u0, u1, u1, u0}, vs = {v1, v1, v0, v0};
        for (int i = 0; i < 4; i++) vc.addVertex(p, c[i * 3], c[i * 3 + 1], c[i * 3 + 2]).setColor(0xFFFFFFFF).setUv(us[i], vs[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, nx, ny, nz);
    }
}
