package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.race.NightEyesState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * Visão Noturna do felino: os olhos brilham na cabeça (clarão ao ativar, depois pulsando fraco enquanto o efeito durar) e,
 * em 1ª pessoa, a tela ganha um clarão azul-turquesa que se apaga. Folha: textures/effect/night_eyes.png (4x2 quadros de 64x32).
 */
public final class NightEyesFx {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/night_eyes.png");
    private static final int COLS = 4, ROWS = 2;

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(TEX);
        boolean any = false;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (!"feline".equals(ModData.race(p)) || p.isInvisible() || p.isSpectator()) continue;
            if (etherealms.races.race.PounceState.elapsed(p.getId()) >= 0F) continue;                 // no bote a cabeça sai do eixo do corpo: sem brilho solto
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;      // na 1ª pessoa você não vê seus olhos (tem o clarão na tela)
            float s = NightEyesState.elapsed(p.getId());
            MobEffectInstance nv = p.getEffect(MobEffects.NIGHT_VISION);
            if (s < 0F && nv == null) continue;
            int fr; float a;
            if (s >= 0F && s < 0.72F) { fr = Math.min(5, (int) (s / 0.12F)); a = 1F; }                                     // abre -> clarão -> assenta
            else {
                long t = mc.level.getGameTime();
                fr = 6 + (int) ((t / 8) & 1);                                                                              // pulso suave
                a = s >= 0F ? Mth.lerp(Mth.clamp((s - 0.72F) / 0.8F, 0F, 1F), 1F, 0.65F) : 0.65F;
                if (nv != null && s < 0F && nv.getDuration() < 60) a *= nv.getDuration() / 60F;                             // apaga ao acabar
            }
            draw(e.getPoseStack(), bs.getBuffer(rt), p, fr, a, pt, cam);
            any = true;
        }
        if (any) bs.endBatch(rt);
    }

    private static void draw(PoseStack ps, VertexConsumer vc, AbstractClientPlayer p, int fr, float alpha, float pt, Vec3 cam) {
        float yaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot), pitch = Mth.lerp(pt, p.xRotO, p.getXRot());
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        Vec3 c = p.getEyePosition(pt).add(0, -0.03, 0).add(dir.scale(0.27));            // um pouco à frente da face (e da camada do chapéu)
        Vector3f f = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
        Vector3f right = new Vector3f(f).cross(0F, 1F, 0F);
        if (right.lengthSquared() < 1e-4F) right.set(1F, 0F, 0F);
        right.normalize();
        Vector3f up = new Vector3f(right).cross(f).normalize();
        float hw = 0.5F, hh = 0.25F;                                                      // quadro de 1 x 0,5 bloco: olhos a ±0,125 como no modelo do jogador
        float u0 = (fr % COLS) / (float) COLS, v0 = (fr / COLS) / (float) ROWS, du = 1F / COLS, dv = 1F / ROWS;
        ps.pushPose();
        ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
        PoseStack.Pose pose = ps.last();
        float[][] k = {{-1, 1, 0, 0}, {1, 1, 1, 0}, {1, -1, 1, 1}, {-1, -1, 0, 1}};
        int al = (int) (255 * Mth.clamp(alpha, 0F, 1F));
        for (float[] v : k) {
            float x = v[0] * hw, y = v[1] * hh;
            vc.addVertex(pose, right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y)
                .setColor(255, 255, 255, al).setUv(u0 + v[2] * du, v0 + v[3] * dv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, f.x, f.y, f.z);
        }
        ps.popPose();
    }

    /** 1ª pessoa: as "pálpebras" fecham rápido e abrem devagar (olhos se ajustando ao escuro) e a tela ganha um clarão turquesa que apaga. */
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !"feline".equals(ModData.race(mc.player))) return;
        float s = NightEyesState.elapsed(mc.player.getId());
        if (s < 0F || s > 1.4F) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float lid = s < 0.10F ? s / 0.10F * 0.62F : s < 0.55F ? 0.62F * (1F - smooth((s - 0.10F) / 0.45F)) : 0F;
        if (lid > 0.005F) {
            int bh = (int) (h * 0.5F * lid);
            g.fill(0, 0, w, bh, 0xFF05080A); g.fill(0, h - bh, w, h, 0xFF05080A);
            g.fillGradient(0, bh, w, bh + 14, 0xC005080A, 0x0005080A);                 // borda macia da pálpebra
            g.fillGradient(0, h - bh - 14, w, h - bh, 0x0005080A, 0xC005080A);
        }
        float k = s < 0.18F ? 0F : s < 0.40F ? (s - 0.18F) / 0.22F : Math.max(0F, 1F - (s - 0.40F) / 1.0F);
        if (k > 0.01F) {
            int rgb = 0x30F0E0, a1 = (int) (k * 34), a2 = (int) (k * 110);
            g.fill(0, 0, w, h, (a1 << 24) | rgb);
            int bw = w / 7, bv = h / 5;
            g.fillGradient(0, 0, w, bv, (a2 << 24) | rgb, rgb);
            g.fillGradient(0, h - bv, w, h, rgb, (a2 << 24) | rgb);
        }
    }
    private static float smooth(float t) { t = Mth.clamp(t, 0F, 1F); return t * t * (3F - 2F * t); }
    private NightEyesFx() {}
}
