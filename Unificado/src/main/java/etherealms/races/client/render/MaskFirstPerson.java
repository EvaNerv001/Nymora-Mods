package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.race.MaskState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * MÁSCARA ONI em PRIMEIRA PESSOA: os braços e a máscara seguem o clipe Blender V22, o mesmo da 3ª pessoa.
 */
public final class MaskFirstPerson {
    private static final float E = MaskState.LEN;
    private static final float[] AR = new float[3], AL = new float[3];
    private static final MaskMotion.Curve DN = new MaskMotion.Curve(0, 0, .35F, 5F, 1.10F, 1.5F, 1.50F, -3.5F, 1.85F, 2.5F, 2.65F, 2F, E, 0);
    private static final MaskMotion.Curve BK = new MaskMotion.Curve(0, 0, .35F, 1.5F, 1.10F, -1.5F, 1.50F, 3.5F, 1.85F, 0, E, 0);
    private static float smooth(float x) { x = Math.max(0F, Math.min(1F, x)); return x * x * (3F - 2F * x); }

    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson() || !"oni".equals(ModData.race(p))) return;
        float s = MaskState.elapsed(p.getId());
        if (s < 0F) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        try {
            if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
            PlayerModel<AbstractClientPlayer> m = pr.getModel();
            float in = smooth(s / 0.12F), out = smooth((E - s) / 0.35F), w = in * out;
            MaskPath.arm(s, true, AR);
            MaskPath.arm(s, false, AL);
            float rx = lerp(-1F, AR[0], w), lx = lerp(-1F, AL[0], w), ry = lerp(.15F, AR[1], w), ly = lerp(.15F, AL[1], w);
            float rz = AR[2] * w, lz = AL[2] * w, dn = DN.at(s) * w, bk = BK.at(s) * w;
            MaskBlenderClip.Frame clip = MaskBlenderClip.ready() ? MaskBlenderClip.at(s) : null;
            if (clip != null) { dn = clip.crouch * w; bk = clip.body[0] * 0.04F * w; }
            float vib = s > 0.65F && s < MaskState.PUT ? 0.012F * (float) Math.sin(s * 70F) * smooth((s - 0.65F) / .18F) : 0F;
            PoseStack ps = e.getPoseStack(); MultiBufferSource buf = e.getMultiBufferSource(); int light = e.getPackedLight();
            ps.pushPose();
            ps.scale(-1F, -1F, 1F);
            ps.translate(0F, 0.119F, 0F);
            Customization.Data d = RaceLayer.dataOf(p);
            BbModel fx = d == null ? null : RaceModels.fxModel(d.race());
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture()));
            arm(m.rightArm, m.rightSleeve, -5F, rx + vib, -ry, rz, dn, bk, ps, vc, light);
            arm(m.leftArm, m.leftSleeve, 5F, lx - vib, ly, lz, dn, bk, ps, vc, light);
            if (fx != null) {
                ps.pushPose();
                ps.translate(0F, 1.5F, 0F); ps.scale(1F / 16F, -1F / 16F, 1F / 16F);
                BbModel.Anim fa = BbModel.Anim.of(m, s * 20F).at(s).limb(2, 0F, dn, bk, rx, -ry, rz).limb(3, 0F, dn, bk, lx, ly, lz);
                MaskPath.hold(fa, m.rightArm, s);
                fx.render(ps, buf.getBuffer(RenderType.entityTranslucent(RaceModels.fxTex(d.race()))), 0xF000F0, OverlayTexture.NO_OVERLAY, d, fa);
                ps.popPose();
            }
            ps.popPose();
        } catch (Exception ex) { /* só visual: se falhar, não derruba o jogo */ }
    }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }

    private static void arm(ModelPart a, ModelPart sleeve, float x, float xr, float yaw, float zr, float down, float back, PoseStack ps, VertexConsumer vc, int light) {
        a.setPos(x, 2F + down, back); a.xRot = xr; a.yRot = yaw; a.zRot = zr; a.visible = true;
        sleeve.copyFrom(a); sleeve.visible = true;
        a.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
    }
    private MaskFirstPerson() {}
}
