package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.ModData;
import etherealms.races.race.DemonState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Habilidades do Demônio em PRIMEIRA PESSOA: desenhamos os dois braços no espaço da câmera (como SmashFirstPerson), com roteiro PRÓPRIO (não é a pose de 3ª pessoa).
 * Canais por braço: xRot (negativo = frente/cima) | giro para o centro | para fora (px) | descer (px) | recuo (px; negativo = avança).
 * Correntes: a mão direita dispara para a frente, as duas fecham o punho e PUXAM para o peito, tremem e soltam.
 * Portal: usa o mesmo gesto do modelo em terceira pessoa.
 */
public final class DemonFirstPerson {
    //  R: xRot yaw out down back | L: xRot yaw out down back
    private static final float[] TC = {0F, .10F, .38F, .75F, 1.05F, 1.5F};
    private static final float[][] KC = {
        { -1.0F, .15F, 0, 0, 0,        -1.0F, .15F, 0, 0, 0 },
        { -1.60F, .0F, 0, -1F, -3F,    -.70F, .10F, 3F, 2F, 1F },     // dispara a direita; a esquerda abre para equilibrar
        { -1.45F, .20F, 0, 0, -4F,     -1.25F, .38F, 0, 0, -2F },     // punhos fechados à frente
        { -.85F, .70F, 0, 3F, 4F,      -.60F, .55F, 0, 3F, 3F },      // PUXA para o peito
        { -.95F, .60F, 0, 2F, 3F,      -.70F, .50F, 0, 2F, 2F },      // segura
        { -1.0F, .15F, 0, 0, 0,        -1.0F, .15F, 0, 0, 0 } };
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer p = mc.player;
        if (SummonCamera.active()) { e.setCanceled(true); return; }
        if (p == null || !mc.options.getCameraType().isFirstPerson() || !"demon".equals(ModData.race(p))) return;
        float s = DemonState.elapsed(p.getId()); int kind = DemonState.kind(p.getId());
        if (s < 0F || kind == 0) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        try {
            if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
            PlayerModel<AbstractClientPlayer> m = pr.getModel();
            float[] c = new float[10];
            if (kind == DemonState.CHAINS) {
                DemonMotion.curve(TC, KC, s, c);
                float tr = DemonMotion.smooth((s - .75F) / .1F) * DemonMotion.smooth((1.45F - s) / .3F), v = Mth.sin(s * 52F) * .04F * tr;
                c[0] += v; c[5] -= v; c[4] += Mth.sin(s * 41F) * .5F * tr; c[9] += Mth.sin(s * 37F) * .5F * tr;
            } else {
                float[] pose = new float[14];
                DemonMotion.channels(kind, s, pose);
                for (int i=0;i<2;i++) {
                    int arm=6+3*i, o=5*i;
                    c[o] = -.82F + pose[arm]*.48F;
                    c[o+1] = .14F + pose[arm+1]*.65F;
                    c[o+2] = pose[arm+2]*5;
                    c[o+3] = 1.6F + pose[arm];
                    c[o+4] = pose[arm]*1.4F;
                }
            }
            float w = DemonMotion.smooth(s / .06F) * DemonMotion.smooth((DemonState.len(kind) - s) / .12F);   // entra e sai suave da mão normal
            PoseStack ps = e.getPoseStack(); var buf = e.getMultiBufferSource(); int light = e.getPackedLight();
            ps.pushPose();
            ps.scale(-1F, -1F, 1F);
            ps.translate(0F, 0.119F, 0F);
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture()));
            arm(m.rightArm, m.rightSleeve, -5F, c, 0, w, ps, vc, light);
            arm(m.leftArm, m.leftSleeve, 5F, c, 5, w, ps, vc, light);
            ps.popPose();
        } catch (Exception ex) { /* só visual */ }
    }
    private static void arm(ModelPart a, ModelPart sl, float x, float[] c, int o, float w, PoseStack ps, VertexConsumer vc, int light) {
        float rest = -1.0F, yaw = o == 0 ? -(c[o + 1]) : c[o + 1], restYaw = o == 0 ? -.15F : .15F, out = o == 0 ? -c[o + 2] : c[o + 2];
        a.setPos(x + out * w, 2F + c[o + 3] * w, c[o + 4] * w);
        a.xRot = rest + (c[o] - rest) * w; a.yRot = restYaw + (yaw - restYaw) * w; a.zRot = 0F; a.visible = true;
        sl.copyFrom(a); sl.visible = true;
        a.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        sl.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
    }
    private DemonFirstPerson() {}
}
