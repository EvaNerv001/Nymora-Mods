package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.PhantomFxPacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/** CLIENTE: mini Kitsune espectral, silhueta residual, fumaça 2D e pose de evasão. */
public final class PhantomReflexFx {
    private static final ResourceLocation SMOKE = tex("phantom_smoke"), WHITE = tex("phantom_white");
    private static final int FULL = 0xF000F0;
    private static final float GHOST_TICKS = 18F, POSE_TICKS = 12F, ANTIC_TICKS = 3F;
    private static ResourceLocation tex(String n) { return ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/" + n + ".png"); }

    private static final class Fox {
        long start, end, hiddenUntil, dodge = -100;
        long petReq = -1, petFrom = -1, callUntil; Vec3 hand;
        Vec3 pos; double last, orbit; float yaw, walk, run, move;   // posição própria do espírito e mistura das animações
    }
    private record Ghost(PlayerModel<AbstractClientPlayer> model, Vec3 pos, float yaw, long born, boolean tails, etherealms.races.data.Customization.Data data) {}
    private record Puff(Vec3 pos, Vec3 vel, float size, long born, float life, int row) {}
    private static final Map<Integer, Fox> FOXES = new HashMap<>();
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static final List<Puff> PUFFS = new ArrayList<>();
    private static final Random RND = new Random();
    private static Object world;

    public static void receive(PhantomFxPacket k) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        sync(mc);
        long now = mc.level.getGameTime();
        Vec3 at = new Vec3(k.x(), k.y(), k.z());
        switch (k.phase()) {
            case PhantomFxPacket.START -> { Fox f = new Fox(); f.start = now; f.end = now + k.ticks(); FOXES.put(k.entityId(), f); }
            case PhantomFxPacket.DODGE -> {
                Fox f = FOXES.computeIfAbsent(k.entityId(), i -> new Fox());
                f.dodge = now; f.hiddenUntil = Long.MAX_VALUE; f.end = Math.max(f.end, now + 20);
                if (mc.level.getEntity(k.entityId()) instanceof AbstractClientPlayer p) ghost(mc, p, at, now);
                smoke(at, now, 0);
            }
            case PhantomFxPacket.ARRIVE -> {
                smoke(at, now, 1);
                Fox f = FOXES.get(k.entityId());
                if (f != null) { f.end = now + k.ticks(); f.hiddenUntil = now + 14; f.start = now + 14; f.pos = null; }
            }
            case PhantomFxPacket.PET -> { Fox f = FOXES.get(k.entityId()); if (f != null && f.petReq < 0) { f.petReq = now; f.petFrom = -1; } }
            case PhantomFxPacket.CALL -> { Fox f = FOXES.get(k.entityId()); if (f != null) f.callUntil = now + 100; }
            default -> { Fox f = FOXES.get(k.entityId()); if (f != null && now - f.dodge > POSE_TICKS) FOXES.remove(k.entityId()); else if (f != null) f.end = now; }
        }
    }

    public static final float PET_LEN = 3.2F;   // segundos (clipe "pet" do modelo)
    public static boolean hasFox(int id) { Fox f = FOXES.get(id); var l = Minecraft.getInstance().level; return f != null && l != null && l == world && l.getGameTime() < f.end; }
    /** Onde está a raposa sendo acariciada e há quantos segundos (para a mão do jogador); null se não há carinho. */
    static Vec3 petPos(AbstractClientPlayer p) { Fox f = FOXES.get(p.getId()); return f != null && p.level() == world && petAge(f, p.level().getGameTime()) >= 0F ? f.hand : null; }
    static float petTime(AbstractClientPlayer p) { Fox f = FOXES.get(p.getId()); return f == null ? 0F : Math.max(0F, petAge(f, p.level().getGameTime())); }
    private static float petAge(Fox f, double now) { if (f.petFrom < 0) return -1F; float t = (float) (now - f.petFrom) / 20F; return t < PET_LEN ? t : -1F; }

    private static void sync(Minecraft mc) { if (world != mc.level) { world = mc.level; FOXES.clear(); GHOSTS.clear(); PUFFS.clear(); } }

    /** Pose de evasão: o tronco inclina para o lado, braços abertos para trás. Chamado pelo RaceLayer (setupAnim). */
    public static void pose(AbstractClientPlayer p, PlayerModel<?> m) {
        Fox f = FOXES.get(p.getId());
        if (f == null || p.level() != world) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float t = p.level().getGameTime() - f.dodge + pt;
        if (t < 0F || t > POSE_TICKS) return;
        if (t < ANTIC_TICKS) {
            float a = (float) Math.sin(t / ANTIC_TICKS * Math.PI * 0.5);
            m.body.xRot += 0.18F * a; m.head.xRot += 0.06F * a;
            m.rightArm.xRot -= 0.25F * a; m.leftArm.xRot -= 0.25F * a;
        } else {
            float w = (float) Math.sin((t - ANTIC_TICKS) / (POSE_TICKS - ANTIC_TICKS) * Math.PI);
            m.rightArm.xRot += 0.8F * w; m.leftArm.xRot += 0.6F * w; m.rightArm.zRot += 0.4F * w; m.leftArm.zRot -= 0.4F * w;
            m.rightLeg.xRot -= 0.4F * w; m.leftLeg.xRot += 0.4F * w;
        }
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body); m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }

    /** 0..1: força da evasão (também abre/chicoteia as nove caudas no RaceLayer). */
    static float dodgeWeight(AbstractClientPlayer p, float pt) {
        Fox f = FOXES.get(p.getId());
        if (f == null || p.level() != world) return 0F;
        float t = p.level().getGameTime() - f.dodge + pt;
        if (t < ANTIC_TICKS || t > POSE_TICKS) return 0F;
        return Mth.sin((t - ANTIC_TICKS) / (POSE_TICKS - ANTIC_TICKS) * Mth.PI);
    }

    private static void ghost(Minecraft mc, AbstractClientPlayer p, Vec3 at, long now) {
        PlayerModel<AbstractClientPlayer> m = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        m.young = false; m.crouching = p.isCrouching(); m.riding = p.isPassenger(); m.attackTime = p.getAttackAnim(1F);
        float body = p.yBodyRot;
        m.setupAnim(p, p.walkAnimation.position(), Math.min(1F, p.walkAnimation.speed()), p.tickCount, Mth.wrapDegrees(p.yHeadRot - body), p.getXRot());
        var d = RaceLayer.dataOf(p);
        GHOSTS.add(new Ghost(m, at, body, now, d != null, d != null ? d : p.getData(ModData.CUSTOM)));
    }

    private static void smoke(Vec3 at, long now, int row) {
        for (int i = 0; i < 16; i++) {
            double a = RND.nextDouble() * Math.PI * 2, r = row == 0 ? RND.nextDouble() * 0.55 : 0.55 + RND.nextDouble() * 0.25;
            Vec3 o = new Vec3(Math.cos(a) * r, 0.1 + RND.nextDouble() * (row == 0 ? 0.6 : 0.15), Math.sin(a) * r);
            Vec3 v = row == 0 ? new Vec3(o.x * 0.012, 0.025 + RND.nextDouble() * 0.04, o.z * 0.012) : new Vec3(Math.cos(a) * 0.045, 0.006, Math.sin(a) * 0.045);
            PUFFS.add(new Puff(at.add(o), v, (row == 0 ? 0.45F : 0.32F) + RND.nextFloat() * 0.25F, now, 14 + RND.nextInt(10), row));
        }
        var lv = Minecraft.getInstance().level;
        for (int i = 0; i < 14; i++)   // faíscas ciano da transição
            lv.addParticle(new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.45F, 0.92F, 1F), 0.7F),
                at.x + (RND.nextDouble() - 0.5) * 1.6, at.y + RND.nextDouble() * 1.8, at.z + (RND.nextDouble() - 0.5) * 1.6, 0, 0.04, 0);
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        sync(mc);
        if (FOXES.isEmpty() && GHOSTS.isEmpty() && PUFFS.isEmpty()) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        long now = mc.level.getGameTime();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();

        FOXES.entrySet().removeIf(en -> now >= en.getValue().end && now - en.getValue().dodge > POSE_TICKS);
        for (var en : FOXES.entrySet()) {
            Fox f = en.getValue();
            if (now >= f.end || now < f.hiddenUntil || !(mc.level.getEntity(en.getKey()) instanceof AbstractClientPlayer p) || p.isInvisible()) continue;
            fox(mc, ps, bs, p, f, now - f.start + pt, pt, cam, p == mc.player && mc.options.getCameraType().isFirstPerson());
        }

        GHOSTS.removeIf(g -> now - g.born >= GHOST_TICKS);
        for (Ghost g : GHOSTS) {
            float t = (now - g.born + pt) / GHOST_TICKS;
            if (g.pos.distanceToSqr(cam) < 3.2 && mc.options.getCameraType().isFirstPerson()) continue;   // não tampa a visão do dono
            drawGhost(ps, bs, g, Mth.clamp(1F - t * t, 0F, 1F), cam);
        }

        PUFFS.removeIf(q -> now - q.born >= q.life);
        if (!PUFFS.isEmpty()) {
            RenderType rt = RenderType.entityTranslucent(SMOKE);
            VertexConsumer vc = bs.getBuffer(rt);
            for (Puff q : PUFFS) puff(ps, vc, q, now - q.born + pt, cam, e.getCamera().rotation());
            bs.endBatch(rt);
        }
    }

    /** Parado: anda em volta e dá pulinhos. Andando: trota ao lado. Correndo: galopa no ar, alcançando o jogador. */
    private static void move(Fox f, AbstractClientPlayer p, float pt, double now, boolean firstPerson) {
        Vec3 center = p.getPosition(pt);
        double dt = f.pos == null ? 0 : Mth.clamp(now - f.last, 0, 4);              // em ticks
        f.last = now;
        double vx = p.getX() - p.xo, vz = p.getZ() - p.zo, speed = Math.sqrt(vx * vx + vz * vz);
        boolean moving = speed > 0.07, running = moving && (p.isSprinting() || speed > 0.24 || p.isFallFlying());
        float radius = firstPerson ? 1.8F : 1.25F;
        Vec3 target;
        if (f.petFrom >= 0 && now - f.petFrom >= PET_LEN * 20F) f.petReq = f.petFrom = -1;
        boolean near = f.petReq >= 0 || now < f.callUntil;                        // carinho/chamado: fica no chão, à frente do dono
        if (near) {
            float look = p.getViewYRot(pt) * Mth.DEG_TO_RAD;
            target = center.add(-Mth.sin(look) * 0.8, 0, Mth.cos(look) * 0.8);
            if (f.petFrom >= 0) target = f.hand;                                    // parada enquanto recebe carinho
            else if (f.petReq >= 0 && f.pos != null && (f.pos.distanceToSqr(target) < 0.06 || now - f.petReq > 40)) { f.petFrom = (long) now; f.hand = f.pos; target = f.pos; }
            running = false;
        } else if (moving) {
            Vec3 fwd = new Vec3(vx, 0, vz).normalize(), right = new Vec3(-fwd.z, 0, fwd.x);
            target = center.add(right.scale(firstPerson ? 1.5 : 1.0)).add(fwd.scale(running ? -0.7 : firstPerson ? 1.2 : 0.1)).add(0, running ? 0.8 : 0, 0);
            f.orbit = Math.atan2(target.z - center.z, target.x - center.x);        // ao parar, continua a volta de onde está
        } else {
            f.orbit += dt * 0.045;
            target = center.add(Math.cos(f.orbit) * radius, 0, Math.sin(f.orbit) * radius);
        }
        if (f.pos == null || f.pos.distanceToSqr(center) > 100) f.pos = target;
        Vec3 old = f.pos;
        f.pos = f.pos.lerp(target, 1 - Math.exp(-dt * (running ? 0.17 : 0.22)));   // o atraso é o que faz ela "correr atrás"
        double dx = f.pos.x - old.x, dz = f.pos.z - old.z;
        if (near) { dx = center.x - f.pos.x; dz = center.z - f.pos.z; }               // olha para o dono
        float want = dx * dx + dz * dz > 1.0e-5 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : f.yaw;
        f.yaw = Mth.rotLerp((float) Math.min(1, dt * 0.3), f.yaw, want);
        float k = (float) Math.min(1, dt * 0.2);
        f.run += ((running ? 1F : 0F) - f.run) * k;
        f.walk += ((running ? 0F : 1F) - f.walk) * k;
    }

    private static void fox(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource bs, AbstractClientPlayer p, Fox f, float age, float pt, Vec3 cam, boolean firstPerson) {
        BbModel m = RaceModels.namedModel("kitsune", "phantom_fox_fx");
        if (m == null) return;
        double now = mc.level.getGameTime() + (double) pt;
        move(f, p, pt, now, firstPerson);
        float sec = (float) (now % 24000.0) / 20F;
        // pulinho a cada 3,5 s (um mais alto a cada três); correndo não pula
        float petting = petAge(f, now);
        float cycle = (age % 70F) / 18F, hopping = cycle < 1F && f.petReq < 0 ? 1F - f.run : 0F;
        float high = ((int) (age / 70F)) % 3 == 2 ? 1.25F : 0.6F;
        float hop = hopping > 0F ? Mth.sin(cycle * Mth.PI) * high * hopping : 0F;
        float jump = hopping * Mth.clamp(Math.min(cycle, 1F - cycle) * 6F, 0F, 1F);
        float air = f.run * (Mth.sin(sec * 7F) * 0.08F);
        Vec3 pos = f.pos.add(0, hop + air, 0);
        float walk = f.walk * (1F - jump), run = f.run, idle = Math.max(0F, 1F - walk - run - jump);
        BbModel.Anim anim = BbModel.Anim.clip("idle", sec, true).mix(idle)
            .layer("walk", sec, walk, true).layer("run", sec, run, true).layer("jump", Mth.clamp(cycle, 0F, 0.999F), jump, false);
        if (petting >= 0F) {
            anim = BbModel.Anim.clip("pet", petting, false);
            if (!mc.isPaused() && RND.nextInt(18) == 0) mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.HEART, pos.x, pos.y + 0.8, pos.z, 0, 0.02, 0);
        }
        ResourceLocation tex = RaceModels.namedTex("kitsune", "phantom_fox_fx");
        RenderType rt = RenderType.entityTranslucent(tex);
        float grow = Mth.clamp(age / 6F, 0.05F, 1F);
        ps.pushPose();
        ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(180F - f.yaw));                          // o modelo olha para -Z
        float size = grow * 0.6F / 16F;
        ps.scale(size, size, size);
        float near = (float) Mth.clamp((pos.distanceTo(cam) - 0.8) / 1.8, 0.2, 1.0);       // nunca tampa a tela
        m.render(ps, new Fade(bs.getBuffer(rt), near), FULL, OverlayTexture.NO_OVERLAY, p.getData(ModData.CUSTOM), anim);
        ps.popPose();
        bs.endBatch(rt);
        if (!mc.isPaused() && RND.nextInt(f.run > 0.5F ? 4 : 16) == 0)             // rastro espiritual
            mc.level.addParticle(new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.6F, 0.95F, 1F), 0.45F), pos.x, pos.y + 0.35, pos.z, 0, 0, 0);
    }

    /** Silhueta limpa: só blocos ciano (corpo na pose do jogador + 9 caudas), sem usar textura da raça. */
    private static void drawGhost(PoseStack ps, MultiBufferSource.BufferSource bs, Ghost g, float fade, Vec3 cam) {
        fade *= (float) Mth.clamp((g.pos.add(0, 1, 0).distanceTo(cam) - 1.0) / 2.0, 0.15, 1.0);   // perto da câmera fica quase invisível
        int body = ((int) (80 * fade) << 24) | 0x8FDCFF, tail = ((int) (60 * fade) << 24) | 0xBDEBFF;
        RenderType rt = RenderType.entityTranslucent(WHITE);
        ps.pushPose();
        ps.translate(g.pos.x - cam.x, g.pos.y - cam.y, g.pos.z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(180F - g.yaw));
        ps.scale(-0.9375F, -0.9375F, 0.9375F);
        ps.translate(0F, -1.501F, 0F);
        PlayerModel<AbstractClientPlayer> m = g.model;
        ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        float[][] box = {{-4, -8, -4, 4, 0, 4}, {-4, 0, -2, 4, 12, 2}, {-3, -2, -2, 1, 10, 2}, {-1, -2, -2, 3, 10, 2}, {-2, 0, -2, 2, 12, 2}, {-2, 0, -2, 2, 12, 2}};
        VertexConsumer vc = bs.getBuffer(rt);
        for (int i = 0; i < parts.length; i++) {
            ps.pushPose(); parts[i].translateAndRotate(ps);
            cube(ps, vc, box[i], body);
            ps.popPose();
        }
        for (int i = -4; i <= 4; i++) {                                             // nove caudas em leque nas costas
            ps.pushPose();
            m.body.translateAndRotate(ps);
            ps.translate(0F, 10F / 16F, 2F / 16F);
            ps.mulPose(Axis.ZP.rotationDegrees(i * 19F));
            ps.mulPose(Axis.XP.rotationDegrees((i & 1) == 0 ? -40F : -65F));
            cube(ps, vc, new float[]{-0.8F, -6, -0.8F, 0.8F, 0, 0.8F}, tail);
            cube(ps, vc, new float[]{-1.5F, -12, -1.2F, 1.5F, -6, 1.2F}, tail);
            cube(ps, vc, new float[]{-0.8F, -15, -0.7F, 0.8F, -12, 0.7F}, tail);
            ps.popPose();
        }
        bs.endBatch(rt);
        VertexConsumer lines = bs.getBuffer(RenderType.lines());
        for (int i = 0; i < parts.length; i++) edge(ps, lines, parts[i], box[i][0], box[i][1], box[i][2], box[i][3], box[i][4], box[i][5], fade);
        bs.endBatch(RenderType.lines());
        ps.popPose();
    }

    /** Caixa lisa em pixels do modelo. */
    private static void cube(PoseStack ps, VertexConsumer vc, float[] b, int argb) {
        PoseStack.Pose p = ps.last();
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] f : faces)
            for (int c : f)
                vc.addVertex(p, b[(c & 4) != 0 ? 3 : 0] / 16F, b[(c & 2) != 0 ? 4 : 1] / 16F, b[(c & 1) != 0 ? 5 : 2] / 16F)
                    .setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0F, -1F, 0F);
    }

    /** Evasão: o corpo INTEIRO inclina para o lado a partir dos pés (nada se desencaixa). */
    private static final java.util.Set<Integer> TILTED = etherealms.races.client.render.EntityMaps.trackSet(new java.util.HashSet<>());
    public static void preRender(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p)) return;
        float w = dodgeWeight(p, e.getPartialTick());
        if (w <= 0F) return;
        float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        e.getPoseStack().pushPose();
        e.getPoseStack().mulPose(new org.joml.Quaternionf().rotateAxis(0.22F * w, -Mth.sin(yaw), 0F, Mth.cos(yaw)));
        TILTED.add(p.getId());
    }
    public static void postRender(net.neoforged.neoforge.client.event.RenderPlayerEvent.Post e) {
        if (TILTED.remove(e.getEntity().getId())) e.getPoseStack().popPose();
    }

    private static void edge(PoseStack ps, VertexConsumer vc, ModelPart part, float x0, float y0, float z0, float x1, float y1, float z1, float fade) {
        ps.pushPose();
        part.translateAndRotate(ps);
        LevelRenderer.renderLineBox(ps, vc, x0 / 16F, y0 / 16F, z0 / 16F, x1 / 16F, y1 / 16F, z1 / 16F, 0.75F, 0.95F, 1F, 0.8F * fade);
        ps.popPose();
    }

    /** Billboard: sempre de frente para a câmera; 8 quadros (linha 0 = sumiço, linha 1 = chegada). */
    private static void puff(PoseStack ps, VertexConsumer vc, Puff q, float age, Vec3 cam, org.joml.Quaternionf camRot) {
        float t = Mth.clamp(age / q.life, 0F, 0.999F), s = q.size * (0.7F + t * 0.9F);
        int fr = (int) (t * 8F), al = (int) (255 * Mth.clamp((1F - t) * 1.6F, 0F, 1F));
        Vec3 c = q.pos.add(q.vel.scale(age)).subtract(cam);
        float u0 = fr / 8F, v0 = q.row / 2F;
        ps.pushPose();
        ps.translate(c.x, c.y, c.z);
        ps.mulPose(camRot);
        PoseStack.Pose p = ps.last();
        float[][] k = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (float[] v : k)
            vc.addVertex(p, v[0] * s, v[1] * s, 0F).setColor(255, 255, 255, al).setUv(u0 + v[2] / 8F, v0 + v[3] / 2F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0F, 1F, 0F);
        ps.popPose();
    }

    /** Multiplica o alpha dos vértices. */
    private record Fade(VertexConsumer to, float k) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r, g, b, (int) (a * k)); return this; }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }
    private PhantomReflexFx() {}
}
