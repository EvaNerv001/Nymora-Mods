package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.race.NightEyesState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Olhos brilhantes da Visão Noturna, desenhados NO ESPAÇO DA CABEÇA (head.translateAndRotate): o brilho fica colado na face
 * e acompanha qualquer movimento/pose (bote, olhar, agachar). Olhos do jogador: centros em x = ±2, y = -3 (px) na face da cabeça.
 */
public final class NightEyesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/night_eyes.png");
    private static final int COLS = 4, ROWS = 2;

    public NightEyesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float ls, float lsa, float pt, float age, float yaw, float pitch) {
        if (p.isInvisible() || p.isSpectator() || !"feline".equals(ModData.race(p))) return;
        if (!p.getData(ModData.CUSTOM).modSkin()) return;                         // skin do mod desligada: nada da raça aparece
        float s = NightEyesState.elapsed(p.getId());
        MobEffectInstance nv = p.getEffect(MobEffects.NIGHT_VISION);
        if (s < 0F && nv == null) return;
        int fr; float a;
        if (s >= 0F && s < 0.72F) { fr = Math.min(5, (int) (s / 0.12F)); a = 1F; }          // abre -> clarão -> assenta
        else {
            fr = 6 + (int) ((p.level().getGameTime() / 8) & 1);                              // pulso suave
            a = s >= 0F ? Mth.lerp(Mth.clamp((s - 0.72F) / 0.8F, 0F, 1F), 1F, 0.65F) : 0.65F;
            if (nv != null && s < 0F && nv.getDuration() < 60) a *= nv.getDuration() / 60F;  // apaga ao acabar
        }
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(TEX));
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);                                        // segue a cabeça (posição + rotação)
        PoseStack.Pose pose = ps.last();
        float u0 = (fr % COLS) / (float) COLS, v0 = (fr / COLS) / (float) ROWS, du = 1F / COLS, dv = 1F / ROWS;
        float x0 = -8F / 16F, x1 = 8F / 16F, y0 = -7F / 16F, y1 = 1F / 16F, z = -4.62F / 16F;   // 16 x 8 px, centro y = -3 px, um pouco à frente da camada do chapéu
        int al = (int) (255 * Mth.clamp(a, 0F, 1F));
        float[][] c = {{x0, y0, u0, v0}, {x1, y0, u0 + du, v0}, {x1, y1, u0 + du, v0 + dv}, {x0, y1, u0, v0 + dv}};
        for (float[] v : c)
            vc.addVertex(pose, v[0], v[1], z).setColor(255, 255, 255, al).setUv(v[2], v[3])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0F, 0F, -1F);
        ps.popPose();
    }
}
