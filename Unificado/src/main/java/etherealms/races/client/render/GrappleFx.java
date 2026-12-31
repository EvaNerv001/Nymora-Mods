package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import etherealms.races.race.GrappleState;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * GANCHO MECÂNICO (X do Humano): desenha o gancho (modelos_bbmodel/human/gancho_fx.bbmodel, F3+T relê) voando da mão até o ponto
 * da mira, cravado na superfície, e a corda (textures/entity/gancho_corda.png, repetida ao longo do comprimento) da MÃO até o olhal do gancho.
 * Em 3ª pessoa o braço principal aponta para o gancho (pose()), e a corda sai dessa mão; em 1ª pessoa sai do canto da tela, como a linha da vara de pesca.
 * Estado vem do GrappleFxPacket (race/GrappleState).
 */
public final class GrappleFx {
    private GrappleFx() {}
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);
    private static final ResourceLocation ROPE = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/entity/gancho_corda.png");
    /** Tamanho do modelo: blocos por pixel do .bbmodel. */
    private static final float S = 0.75F / 16F;
    /** No modelo (px): ponta das garras em z = -12,5; olhal (onde a corda amarra) em z = +1,5. A ponta crava 2 px na superfície. */
    private static final float TIP = 12.5F, RING = 1.5F, BITE = 2F;
    private static final float ROPE_HALF = 0.03F;

    // ---------------- tempo / posições ----------------
    private static double now(float pt) { Minecraft mc = Minecraft.getInstance(); return mc.level == null ? 0 : mc.level.getGameTime() + pt; }

    /** Onde fica o centro do gancho (o olhal = origem do modelo) e para onde ele aponta, neste quadro. */
    private record Hook(Vec3 pos, Vec3 dir, float spin, float sag) {}
    private static Hook hook(GrappleState.Shot s, Vec3 hand, double t) {
        if (s.release >= 0 && t >= s.release) {                                                       // soltou: volta para a mão
            if (s.releasePos == null) s.releasePos = s.last != null ? s.last : s.anchor;
            float r = (float) Mth.clamp((t - s.release) / GrappleState.RETRACT, 0, 1);
            Vec3 d = s.releasePos.subtract(hand); Vec3 dir = d.lengthSqr() < 1e-6 ? (s.lastDir != null ? s.lastDir : new Vec3(0, 0, 1)) : d.normalize();
            return new Hook(s.releasePos.lerp(hand, r * r), dir, (float) t * 50F, 0.06F * (1F - r));
        }
        double age = t - s.start;
        if (age < s.flight) {                                                                         // voando até o ponto da mira
            Vec3 d = s.anchor.subtract(hand); Vec3 dir = d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
            float u = (float) Mth.clamp(age / s.flight, 0, 1);
            Vec3 end = s.anchor.subtract(dir.scale((TIP - BITE) * S));
            s.lastDir = dir;
            return new Hook(hand.lerp(end, u), dir, (float) age * 40F, 0.05F * (1F - u));
        }
        if (s.lastDir == null) { Vec3 d = s.anchor.subtract(hand); s.lastDir = d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize(); }
        return new Hook(s.anchor.subtract(s.lastDir.scale((TIP - BITE) * S)), s.lastDir, s.flight * 40F, 0F);   // cravado: parado, corda esticada
    }

    /** Mão que segura a corda (a principal). */
    private static int side(Player p) { return p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; }
    private static Vec3 shoulder(Player p, float pt) {
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, k = p.getScale();
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        return p.getPosition(pt).add(0, (p.isCrouching() ? 1.15 : 1.375) * k, 0).add(right.scale(side(p) * 5 / 16.0 * k));
    }
    /** Ângulos do braço que aponta para `target` (yaw relativo ao corpo, pitch), já limitados ao que o ombro alcança. */
    private static float[] armAngles(Player p, float pt, Vec3 target) {
        Vec3 d = target.subtract(shoulder(p, pt));
        if (d.lengthSqr() < 1e-6) return new float[]{0F, 0F};
        d = d.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(d.y, -1, 1)));
        float net = Mth.clamp(Mth.wrapDegrees(yaw - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)), -80F, 80F);
        return new float[]{net, Mth.clamp(pitch, -90F, 90F)};
    }
    /** Para onde o braço aponta neste quadro (fim da corda mais recente; antes do 1º quadro, o ponto da mira). */
    private static Vec3 armTarget(GrappleState.Shot s) { return s.last != null ? s.last : s.anchor; }
    private static Vec3 hand(Player p, GrappleState.Shot s, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {                            // 1ª pessoa: canto da tela (mesma conta da vara de pesca)
            double fov = 960.0 / mc.options.fov().get();
            Vec3 v = mc.gameRenderer.getMainCamera().getNearPlane().getPointOnPlane(side(p) * 0.525F, -0.1F).scale(fov);
            return p.getEyePosition(pt).add(v);
        }
        float[] a = armAngles(p, pt, armTarget(s));
        Vec3 arm = Vec3.directionFromRotation(a[1], Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) + a[0]);
        return shoulder(p, pt).add(arm.scale(0.6 * p.getScale() * weight(s, now(pt))));
    }
    /** Quanto da pose de "braço apontado" vale agora (entra em 2 ticks, sai junto com o recolher). */
    private static float weight(GrappleState.Shot s, double t) {
        float in = (float) Mth.clamp((t - s.start) / 2.0, 0, 1);
        float out = s.release < 0 ? 1F : 1F - (float) Mth.clamp((t - s.release) / GrappleState.RETRACT, 0, 1);
        return Math.min(in, out);
    }

    // ---------------- pose do braço (chamado depois do setupAnim, ver RaceLayer.applyPounce) ----------------
    public static void pose(AbstractClientPlayer p, PlayerModel<?> m) {
        GrappleState.Shot s = GrappleState.get(p.getId());
        if (s == null) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float w = weight(s, now(pt));
        if (w <= 0F) return;
        float[] a = armAngles(p, pt, armTarget(s));
        float x = a[1] * Mth.DEG_TO_RAD - Mth.HALF_PI, y = a[0] * Mth.DEG_TO_RAD;                     // igual à pose do arco do jogo (braço segue a "cabeça")
        var arm = side(p) > 0 ? m.rightArm : m.leftArm;
        arm.xRot = Mth.lerp(w, arm.xRot, x); arm.yRot = Mth.lerp(w, arm.yRot, y); arm.zRot = Mth.lerp(w, arm.zRot, 0F);
        (side(p) > 0 ? m.rightSleeve : m.leftSleeve).copyFrom(arm);
    }

    // ---------------- limpeza ----------------
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        Map<Integer, GrappleState.Shot> all = GrappleState.all();
        if (all.isEmpty()) return;
        if (mc.level == null) { all.clear(); return; }
        long t = mc.level.getGameTime();
        all.entrySet().removeIf(en -> {
            GrappleState.Shot s = en.getValue();
            return !(mc.level.getEntity(en.getKey()) instanceof Player)
                    || (s.release >= 0 && t > s.release + GrappleState.RETRACT)
                    || (s.release < 0 && t > s.start + s.flight + 80);                                 // segurança: servidor nunca avisou que soltou
        });
    }

    // ---------------- desenho ----------------
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || GrappleState.all().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        double t = now(pt);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        BbModel model = RaceModels.namedModel("human", "gancho_fx");
        ResourceLocation tex = model == null ? null : RaceModels.namedTex("human", "gancho_fx");
        for (Map.Entry<Integer, GrappleState.Shot> en : GrappleState.all().entrySet()) {
            Entity ent = mc.level.getEntity(en.getKey());
            if (!(ent instanceof Player p) || p.isInvisible() && p != mc.player) continue;
            GrappleState.Shot s = en.getValue();
            if (s.start > t) continue;
            Vec3 hand = hand(p, s, pt);
            Hook h = hook(s, hand, t);
            s.last = h.pos;
            Vec3 ring = h.pos.subtract(h.dir.scale(RING * S));
            rope(bs.getBuffer(RenderType.entityCutoutNoCull(ROPE)), ps, cam, hand, ring, h.sag, mc);
            if (model != null && tex != null) {
                ps.pushPose();
                ps.translate(h.pos.x - cam.x, h.pos.y - cam.y, h.pos.z - cam.z);
                ps.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(-h.dir.x, -h.dir.z))));
                ps.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(Math.asin(Mth.clamp(h.dir.y, -1.0, 1.0)))));
                ps.mulPose(Axis.ZP.rotationDegrees(h.spin));
                ps.scale(-S, S, S);
                int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(h.pos.subtract(h.dir.scale(0.3))));
                model.render(ps, bs.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.idle(0));
                ps.popPose();
            }
        }
        bs.endBatch(RenderType.entityCutoutNoCull(ROPE));
        if (tex != null) bs.endBatch(RenderType.entityCutoutNoCull(tex));
    }

    /** Corda: prisma quadrado e fino da mão até o olhal, em segmentos (com uma barriga leve enquanto não está esticada). */
    private static void rope(VertexConsumer vc, PoseStack ps, Vec3 cam, Vec3 a, Vec3 b, float sag, Minecraft mc) {
        double len = a.distanceTo(b);
        if (len < 0.05) return;
        int n = Mth.clamp((int) Math.ceil(len * 1.5), 1, 24);
        PoseStack.Pose pose = ps.last();
        Vec3 prev = a; double v0 = 0;
        for (int i = 1; i <= n; i++) {
            double u = i / (double) n;
            Vec3 cur = a.lerp(b, u).subtract(0, sag * len * 4 * u * (1 - u), 0);
            double seg = prev.distanceTo(cur), v1 = v0 + seg * 2.0;                                // a textura (8 px) repete a cada meio bloco
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(prev.lerp(cur, 0.5)));
            prism(vc, pose, prev.subtract(cam), cur.subtract(cam), (float) v0, (float) v1, light);
            prev = cur; v0 = v1;
        }
    }
    private static void prism(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, float v0, float v1, int light) {
        Vector3f d = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
        if (d.lengthSquared() < 1e-8F) return;
        d.normalize();
        Vector3f s1 = Math.abs(d.y) > 0.95F ? new Vector3f(1, 0, 0).cross(d) : new Vector3f(0, 1, 0).cross(d);
        s1.normalize();
        Vector3f s2 = new Vector3f(d).cross(s1).normalize();
        Vector3f[] c = {new Vector3f(s1).add(s2), new Vector3f(s1).sub(s2), new Vector3f(s1).negate().sub(s2), new Vector3f(s2).sub(s1)};
        for (Vector3f k : c) k.mul(ROPE_HALF);
        for (int f = 0; f < 4; f++) {
            Vector3f p = c[f], q = c[(f + 1) % 4];
            Vector3f nrm = new Vector3f(p).add(q).normalize();
            vtx(vc, pose, a, p, 0F, v0, nrm, light); vtx(vc, pose, a, q, 1F, v0, nrm, light);
            vtx(vc, pose, b, q, 1F, v1, nrm, light); vtx(vc, pose, b, p, 0F, v1, nrm, light);
        }
    }
    private static void vtx(VertexConsumer vc, PoseStack.Pose pose, Vec3 base, Vector3f off, float u, float v, Vector3f n, int light) {
        vc.addVertex(pose, (float) base.x + off.x, (float) base.y + off.y, (float) base.z + off.z).setColor(255, 255, 255, 255)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }
}
