package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
import etherealms.races.network.WaterTridentPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * TRIDENTE DE ÁGUA do Tritão (Z). O desenho é o modelo modelos_bbmodel/merling/tridente_oceanico.bbmodel (voxels de água translúcida,
 * gerado por tools/fontes/merling/tridente/gen.js), desenhado com transparência de verdade (entityTranslucent).
 * - SEGURANDO o Z: o tridente cresce a partir da mão (a água "estica" para os dois lados) enquanto fios de água entram em espiral; fica PRESO
 *   NO BRAÇO erguido (3ª pessoa: RaceLayer chama renderInArm; não segue a cabeça) ou embaixo à direita da tela (1ª pessoa), pingando.
 * - SOLTOU o Z: voa em linha reta (2 blocos/tick, o mesmo caminho do servidor) girando e estoura em respingos.
 */
public final class WaterTridentFx {
    public static final int FORM = 14;                          // ticks para ficar pronto (só visual; o servidor arremessa na hora em que solta)
    private static final float SPEED = 2F;                      // blocos por tick (igual ao servidor)
    private static final float K = 0.75F;                       // escala do modelo (40 px * 0,75 = 1,9 bloco)
    private static final float GRIP = 12F;                      // pivô de empunhadura no modelo (px)
    private static final float TIP = (40F - GRIP) * K / 16F;    // da mão até a ponta (blocos)
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);

    private record T(Vec3 start, Vec3 dir, float len, boolean wall, long born, boolean[] popped) {}
    private static final List<T> LIVE = new ArrayList<>();
    private static final Map<Integer, Long> HOLD = etherealms.races.client.render.EntityMaps.track(new HashMap<>());          // id -> tick em que começou a segurar
    private static final Map<Integer, boolean[]> READY = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static long lastTick;

    public static boolean holding(int id) { return HOLD.containsKey(id); }
    public static void on(WaterTridentPacket p) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        if (p.mode() == 0) { HOLD.put(p.entity(), mc.level.getGameTime()); READY.put(p.entity(), new boolean[1]); return; }
        HOLD.remove(p.entity()); READY.remove(p.entity());
        if (p.mode() != 1) return;
        LIVE.add(new T(new Vec3(p.x(), p.y(), p.z()), new Vec3(p.dx(), p.dy(), p.dz()).normalize(), p.len(), p.wall(), mc.level.getGameTime(), new boolean[1]));
    }
    private static float grow(Player pl, float pt) {
        Long b = HOLD.get(pl.getId()); if (b == null) return 1F;
        return ease(Mth.clamp((pl.level().getGameTime() - b + pt) / FORM, 0F, 1F));
    }
    private static boolean firstPerson(Minecraft mc, Player e) { return e == mc.player && mc.options.getCameraType().isFirstPerson(); }
    /** Mão (empunhadura) e frente, em 3ª pessoa: braço direito erguido acima do ombro, apontando para a frente do CORPO (não da cabeça). */
    private static Vec3[] hand3p(Player e, float pt) {
        float yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        return new Vec3[]{e.getPosition(pt).add(right.scale(.33)).add(0, 1.95 * e.getScale(), 0), f};
    }
    /** 1ª pessoa: embaixo à direita da tela, apontando para a mira. */
    private static Vec3[] hand1p(Player e, float pt) {
        Vec3 eye = e.getEyePosition(pt), look = e.getViewVector(pt);
        Vec3 right = look.cross(new Vec3(0, 1, 0)); right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        return new Vec3[]{eye.add(right.scale(.36)).add(up.scale(-.30)).add(look.scale(.55)), look};
    }

    // ------------------------------------------------------------ 3ª pessoa: preso no braço (chamado pelo RaceLayer)
    /** ps já está no espaço do BRAÇO DIREITO (rightArm.translateAndRotate). Braço erguido: a frente do braço é +z local. */
    public static void renderInArm(PoseStack ps, MultiBufferSource buf, Player p, float pt) {
        if (!holding(p.getId())) return;
        BbModel m = RaceModels.namedModel("merling", "tridente_oceanico"); ResourceLocation tex = RaceModels.namedTex("merling", "tridente_oceanico");
        if (m == null || tex == null) return;
        float g = grow(p, pt), age = p.tickCount + pt;
        ps.pushPose();
        ps.translate(-1F / 16F, 9.5F / 16F, 0F);                               // palma da mão
        ps.mulPose(Axis.XP.rotationDegrees(-90F));                              // modelo (y para cima) -> frente do braço erguido
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * .08F) * 2F));          // leve respiração da água
        ps.scale(K / 16F * (.35F + .65F * g), -K / 16F * g, K / 16F * (.35F + .65F * g));
        ps.translate(0F, -GRIP, 0F);
        m.render(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), 0xF000F0, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.NONE);
        ps.popPose();
    }

    // ------------------------------------------------------------ mundo: 1ª pessoa, voo, partículas
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || (LIVE.isEmpty() && HOLD.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) { LIVE.clear(); HOLD.clear(); return; }
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        long now = mc.level.getGameTime();
        boolean tick = now != lastTick; lastTick = now;
        var rnd = mc.level.random;
        BbModel m = RaceModels.namedModel("merling", "tridente_oceanico"); ResourceLocation tex = RaceModels.namedTex("merling", "tridente_oceanico");
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        boolean drew = false;
        // ---- segurando
        for (var it = HOLD.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            float age = now - en.getValue() + pt;
            if (!(mc.level.getEntity(en.getKey()) instanceof Player pl) || !pl.isAlive() || age > 20 * 21) { it.remove(); continue; }
            boolean fp = firstPerson(mc, pl);
            Vec3[] h = fp ? hand1p(pl, pt) : hand3p(pl, pt);
            float u = Mth.clamp(age / FORM, 0F, 1F);
            boolean[] rd = READY.computeIfAbsent(en.getKey(), k -> new boolean[1]);
            if (u >= 1F && !rd[0]) { rd[0] = true; ready(mc, h[0]); }
            if (tick) {
                if (u < 1F) for (int i = 0, n = FxQuality.count(3); i < n; i++) {                          // fios de água entrando em espiral na mão
                    double a = age * .7 + i * Mth.TWO_PI / 3, r = .9 * (1 - u) + .15;
                    Vec3 q = h[0].add(Math.cos(a) * r, (1 - u) * -.6 + rnd.nextGaussian() * .05, Math.sin(a) * r);
                    Vec3 v = h[0].subtract(q).scale(.22).add(-Math.sin(a) * .08, .03, Math.cos(a) * .08);
                    mc.level.addParticle(ParticleTypes.SPLASH, q.x, q.y, q.z, v.x, v.y, v.z);
                    if (i == 0) mc.level.addParticle(ParticleTypes.BUBBLE_POP, q.x, q.y, q.z, v.x, v.y, v.z);
                } else if (rnd.nextInt(5) == 0) {                                  // pingando ao longo do tridente (de vez em quando)
                    Vec3 q = h[0].add(h[1].scale(-.5 + rnd.nextFloat() * (TIP + .5))).add(rnd.nextGaussian() * .04, -.06, rnd.nextGaussian() * .04);
                    mc.level.addParticle(ParticleTypes.FALLING_WATER, q.x, q.y, q.z, 0, 0, 0);
                }
            }
            if (fp && m != null && tex != null) {                                  // 1ª pessoa: o corpo não é desenhado, então desenha aqui
                ps.pushPose();
                ps.translate(h[0].x - cam.x, h[0].y - cam.y, h[0].z - cam.z);
                world(ps, bs, m, tex, h[1], 0F, grow(pl, pt));
                ps.popPose();
                drew = true;
            }
        }
        // ---- voando
        for (var it = LIVE.iterator(); it.hasNext(); ) {
            T t = it.next();
            float fly = now - t.born + pt, after = fly - t.len / SPEED;
            if (after > 6F) { it.remove(); continue; }
            Vec3 tip = t.start.add(t.dir.scale(Math.min(fly * SPEED, t.len)));
            if (!t.popped[0] && after >= 0F) { t.popped[0] = true; splash(mc, tip, t.dir, t.wall); }
            if (after < 0F && tick) for (int i = 0, n = FxQuality.count(3); i < n; i++) {
                Vec3 q = tip.subtract(t.dir.scale(.3 + rnd.nextFloat() * 2.0));
                mc.level.addParticle(mc.level.getFluidState(net.minecraft.core.BlockPos.containing(q)).isEmpty() ? ParticleTypes.FALLING_WATER : ParticleTypes.BUBBLE, q.x, q.y, q.z, 0, 0, 0);
            }
            if (after >= 0F || m == null || tex == null) continue;                   // bateu: some no estouro
            Vec3 grip = tip.subtract(t.dir.scale(TIP));
            ps.pushPose();
            ps.translate(grip.x - cam.x, grip.y - cam.y, grip.z - cam.z);
            world(ps, bs, m, tex, t.dir, fly * .35F, 1F);
            ps.popPose();
            drew = true;
        }
        if (drew && tex != null) bs.endBatch(RenderType.entityTranslucent(tex));
    }
    /** Modelo no mundo com a empunhadura na origem, apontando para d (girando spin em volta do próprio eixo), crescendo por g. */
    private static void world(PoseStack ps, MultiBufferSource buf, BbModel m, ResourceLocation tex, Vec3 d, float spin, float g) {
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0F, 1F, 0F), new Vector3f((float) d.x, (float) d.y, (float) d.z)));
        ps.mulPose(Axis.YP.rotation(spin));
        float w = .35F + .65F * g;
        ps.scale(-K / 16F * w, K / 16F * g, K / 16F * w);
        ps.translate(0F, -GRIP, 0F);
        m.render(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), 0xF000F0, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.NONE);
    }

    private static void splash(Minecraft mc, Vec3 p, Vec3 d, boolean wall) {
        var l = mc.level; var r = l.random;
        for (int i = 0, n = FxQuality.count(36); i < n; i++) {
            Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian() + .6, r.nextGaussian()).scale(.18).subtract(wall ? d.scale(.15) : Vec3.ZERO);
            l.addParticle(i % 3 == 0 ? ParticleTypes.BUBBLE_POP : ParticleTypes.SPLASH, p.x, p.y, p.z, v.x, v.y, v.z);
        }
        for (int i = 0, n = FxQuality.count(14); i < n; i++) l.addParticle(ParticleTypes.FALLING_WATER, p.x + r.nextGaussian() * .35, p.y + r.nextGaussian() * .35, p.z + r.nextGaussian() * .35, 0, 0, 0);
        l.playLocalSound(p.x, p.y, p.z, net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS, .7F, 1.3F, false);
    }
    private static void ready(Minecraft mc, Vec3 p) {
        mc.level.playLocalSound(p.x, p.y, p.z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, .5F, 1.7F, false);
        mc.level.playLocalSound(p.x, p.y, p.z, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY, net.minecraft.sounds.SoundSource.PLAYERS, .5F, 1.5F, false);
        for (int i = 0, n = FxQuality.count(14); i < n; i++) { double a = i / (double) n * Mth.TWO_PI; mc.level.addParticle(ParticleTypes.SPLASH, p.x + Math.cos(a) * .3, p.y, p.z + Math.sin(a) * .3, Math.cos(a) * .08, .12, Math.sin(a) * .08); }
    }
    private static float ease(float x) { float y = 1F - x; return 1F - y * y * y; }
    private WaterTridentFx() {}
}
