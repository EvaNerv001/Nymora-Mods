package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.ModData;
import etherealms.races.race.SmashState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.minecraft.world.InteractionHand;

/**
 * ESMAGAR O CHÃO (Z do Oni) em PRIMEIRA PESSOA. O jogo não mostra a pose do corpo na 1ª pessoa (só a mão), então aqui desenhamos
 * nós mesmos os DOIS braços + o Kanabô, no espaço da câmera, na mesma linha do tempo de SmashMotion (puxa, empunha, ergue, martelada, impacto, levanta).
 * Espaço de desenho = o do modelo do jogador (Y para baixo, frente = -Z), com a origem na altura dos olhos.
 * Convenção dos ângulos (ModelPart): xRot negativo = braço para a frente/cima; yRot negativo no braço DIREITO (positivo no esquerdo) = para o centro.
 */
public final class SmashFirstPerson {
    //                              xRot    giro p/ centro  descer(px)  recuo(px; negativo = avança)
    private static final float[][] K = {
        { -1.00F,  .15F,  0F,  0F },   // 0,00 repouso (braços à frente, embaixo)
        { -0.25F,  .05F,  3F,  2F },   // PUXA: mãos para trás/baixo, tirando o Kanabô das costas
        { -1.25F,  .38F,  0F,  0F },   // EMPUNHA: duas mãos juntas no cabo, à frente
        { -2.75F,  .38F, -2F,  3F },   // ARMA: mãos acima da cabeça (a arma sai da tela por cima)
        { -0.62F,  .30F,  3F, -3F } }; // MARTELADA: desce pela frente, cabeça do Kanabô no chão
    private static final float[] T = { 0F, SmashMotion.PULL, SmashMotion.GRIP, SmashMotion.WIND, SmashMotion.HIT };
    private static float smooth(float x) { x = Math.max(0F, Math.min(1F, x)); return x * x * (3F - 2F * x); }

    /** Curva suave (Hermite) entre as poses; segura no impacto e volta ao repouso no fim. */
    static void channels(float s, float[] o) {
        if (s >= SmashMotion.HOLD_END) { float u = smooth((s - SmashMotion.HOLD_END) / (SmashMotion.LEN - SmashMotion.HOLD_END)); for (int i = 0; i < 4; i++) o[i] = K[4][i] + (K[0][i] - K[4][i]) * u; return; }
        if (s >= SmashMotion.HIT) { System.arraycopy(K[4], 0, o, 0, 4); return; }
        int k = s < T[1] ? 0 : s < T[2] ? 1 : s < T[3] ? 2 : 3;
        float h = T[k + 1] - T[k], u = (s - T[k]) / h, u2 = u * u, u3 = u2 * u;
        float h00 = 2 * u3 - 3 * u2 + 1, h10 = u3 - 2 * u2 + u, h01 = -2 * u3 + 3 * u2, h11 = u3 - u2;
        for (int i = 0; i < 4; i++) {
            float m0 = k == 0 ? 0F : (K[k + 1][i] - K[k - 1][i]) / (T[k + 1] - T[k - 1]) * h;
            float m1 = k == 3 ? (K[4][i] - K[3][i]) * 1.6F : (K[k + 2][i] - K[k][i]) / (T[k + 2] - T[k]) * h;   // última: entra rápido no chão
            o[i] = h00 * K[k][i] + h10 * m0 + h01 * K[k + 1][i] + h11 * m1;
        }
    }

    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson() || !"oni".equals(ModData.race(p))) return;
        float s = SmashState.peek(p.getId());
        if (s < 0F || s > SmashMotion.LEN) return;
        e.setCanceled(true);                                                  // some a mão/item normal enquanto dura o golpe
        if (e.getHand() != InteractionHand.MAIN_HAND) return;                 // desenhamos tudo de uma vez, no evento da mão principal
        try {
            if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
            PlayerModel<AbstractClientPlayer> m = pr.getModel();
            float[] c = new float[4]; channels(s, c); c[0] -= SmashMotion.rebound(s); c[3] += SmashMotion.rebound(s) * 8F;   // rebote do impacto
            PoseStack ps = e.getPoseStack(); MultiBufferSource buf = e.getMultiBufferSource(); int light = e.getPackedLight();
            ps.pushPose();
            ps.scale(-1F, -1F, 1F);                                           // mesmo espaço do modelo do jogador (como no EntityRenderer)...
            ps.translate(0F, 0.119F, 0F);                                     // ...com a origem nos OLHOS (olhos = 1,62; origem do modelo = 1,501)
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture()));
            arm(m.rightArm, m.rightSleeve, -5F, c, -c[1], ps, vc, light);
            arm(m.leftArm, m.leftSleeve, 5F, c, c[1], ps, vc, light);
            float k = SmashMotion.club(s);
            if (k > 0.01F) { ps.pushPose(); m.rightArm.translateAndRotate(ps); KanaboLayer.draw(ps, buf, light, k, SmashMotion.psi(s) - c[0]); ps.popPose(); }
            ps.popPose();
        } catch (Exception ex) { /* só visual: se falhar, não derruba o jogo */ }
    }

    private static void arm(ModelPart a, ModelPart sleeve, float x, float[] c, float yaw, PoseStack ps, VertexConsumer vc, int light) {
        a.setPos(x, 2F + c[2], c[3]); a.xRot = c[0]; a.yRot = yaw; a.zRot = 0F; a.visible = true;
        sleeve.copyFrom(a); sleeve.visible = true;
        a.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
    }
    private SmashFirstPerson() {}
}
