package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.NinefoldFxPacket;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * CLIENTE da Ruptura das Nove Caudas (Z da Kitsune). Tudo é MALHA 3D (nada de sprite 2D solto), com as texturas de fogo espiritual da referência:
 *  - 9 chamas volumétricas (3 planos cruzados em espiral + halo em xadrez + miolo), cada uma FLUTUANDO acima da ponta da sua cauda, com um vão visível (GAP);
 *  - concentração: anéis de energia que se fecham em volta de cada cauda;  ignição: ondas de choque no chão, cubos translúcidos e raios;
 *  - disparo: as 9 chamas voam em leque com rastro e fecham no impacto: UMA explosão (mesmo visual da ignição, maior).
 * As posições vêm do BbModel (BbModel.TIPS, SO LEITURA, no espaço de render, depois da física e da animação das caudas); a distância chama↔ponta é constante.
 * Chamas só existem enquanto a habilidade está ARMADA (estado do servidor, sincronizado por NinefoldFxPacket).
 */
public final class NinefoldFx {
    private static final String NS = EtherealmsRaces.ID;
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath(NS, "textures/effect/spirit_fire.png"), BAND = ResourceLocation.fromNamespaceAndPath(NS, "textures/effect/spirit_band.png"),
        RING = ResourceLocation.fromNamespaceAndPath(NS, "textures/effect/spirit_ring.png"), CUBE = ResourceLocation.fromNamespaceAndPath(NS, "textures/effect/spirit_cube.png"), RAY = ResourceLocation.fromNamespaceAndPath(NS, "textures/effect/spirit_ray.png");
    private static final float GAP = 0.36F;          // vão entre a ponta da cauda e a base da chama (blocos): a chama paira, não encosta
    private static final float FLAME_H = 0.95F, FLAME_W = 0.21F;
    private static final int IDLE = -1;
    private static final Matrix4f I = new Matrix4f();

    private static final class St {
        int phase = IDLE, flight; long t0, armAt = -1, expireAt, fireAt = -1, impactAt = -1, burstAt = -1; Vec3 impact = Vec3.ZERO; Vec3[] start; double ground; long seed;
    }
    private static final Map<Integer, St> ST = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Vector3f[]> TIPS = etherealms.races.client.render.EntityMaps.track(new HashMap<>());      // [0..8] pontas, [9..17] junção da ponta (espaço de render)
    private static final Map<Integer, Vec3[]> WORLD = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Long> SEEN = etherealms.races.client.render.EntityMaps.track(new HashMap<>());

    // ---------------- rede ----------------
    public static void receive(NinefoldFxPacket k) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        long now = mc.level.getGameTime(); int id = k.entityId();
        if (k.phase() == NinefoldFxPacket.CANCEL) { ST.remove(id); return; }
        St s = ST.computeIfAbsent(id, i -> new St());
        switch (k.phase()) {
            case NinefoldFxPacket.START -> { s.phase = NinefoldFxPacket.START; s.t0 = now; s.armAt = s.fireAt = s.impactAt = s.burstAt = -1; s.seed = id * 31L + now; }
            case NinefoldFxPacket.ARM -> {
                s.phase = NinefoldFxPacket.ARM; s.armAt = now; s.expireAt = now + k.ticks(); s.seed = s.seed == 0 ? id * 31L + now : s.seed;
                if (k.x() > 0.5) s.burstAt = now; else s.armAt = now - 20;           // quem só passou a ver já encontra as chamas acesas
            }
            case NinefoldFxPacket.FIRE -> {
                s.phase = NinefoldFxPacket.FIRE; s.fireAt = now; s.flight = Math.max(1, k.ticks()); s.impact = new Vec3(k.x(), k.y(), k.z());
                s.start = new Vec3[9]; Vec3[] w = WORLD.get(id); boolean fresh = w != null && now - SEEN.getOrDefault(id, -99L) < 5; var e = mc.level.getEntity(id);
                for (int i = 0; i < 9; i++) { Vec3 v = fresh ? w[i] : null; s.start[i] = v != null ? v : (e instanceof AbstractClientPlayer p ? approx(p, i) : s.impact); }
            }
            case NinefoldFxPacket.IMPACT -> {
                s.phase = NinefoldFxPacket.IMPACT; s.impactAt = now; s.impact = new Vec3(k.x(), k.y(), k.z()); if (s.seed == 0) s.seed = id * 31L + now;
                var hit = mc.level.clip(new ClipContext(s.impact, s.impact.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                s.ground = hit.getType() == HitResult.Type.MISS ? s.impact.y : hit.getLocation().y;
            }
            default -> { }
        }
    }

    /** Pontas aproximadas (1ª pessoa: o corpo do próprio jogador não é desenhado). */
    private static Vec3 approx(AbstractClientPlayer p, int i) {
        double y = Math.toRadians(p.yBodyRot), a = (i - 4) * 0.32, bx = Math.sin(y), bz = -Math.cos(y), sx = Math.cos(y), sz = Math.sin(y);
        return p.position().add(bx * 0.8 + sx * Math.sin(a) * 0.9, 1.3 + Math.cos(a) * 0.55, bz * 0.8 + sz * Math.sin(a) * 0.9);
    }

    // ---------------- ganchos do RaceLayer ----------------
    static Vector3f[] tips(int id) {
        Vector3f[] t = TIPS.computeIfAbsent(id, k -> new Vector3f[18]);
        for (int i = 0; i < 18; i++) { if (t[i] == null) t[i] = new Vector3f(); t[i].set(Float.NaN, Float.NaN, Float.NaN); }
        return t;
    }
    /** Postura de concentração (SÓ os braços; as caudas não são tocadas). */
    public static void pose(AbstractClientPlayer p, PlayerModel<?> m) {
        St s = ST.get(p.getId()); if (s == null) return;
        float age = p.level().getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float armW = 0F, bodyW = 0F;
        if (s.phase == NinefoldFxPacket.START) {
            bodyW = smooth((age - s.t0) / 16F);
            armW = bodyW;
        } else if (s.phase == NinefoldFxPacket.ARM && s.armAt >= 0) armW = 1F - Mth.clamp((age - s.armAt) / 10F, 0F, 1F);
        if (armW <= 0F && bodyW <= 0F) return;
        if (armW > 0F) {
            armW = armW * armW * (3F - 2F * armW);
            m.rightArm.xRot -= 1.1F * armW; m.leftArm.xRot -= 1.1F * armW; m.rightArm.zRot += 0.36F * armW; m.leftArm.zRot -= 0.36F * armW;
        }
        if (bodyW > 0F) {
            m.body.xRot -= 0.15F * bodyW; m.head.xRot -= 0.08F * bodyW;
            m.rightLeg.xRot += 0.12F * bodyW; m.leftLeg.xRot += 0.12F * bodyW;
        }
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body); m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }

    /** 0..1 = quanto as pontas das caudas estão curvadas para cima enquanto a Ruptura (Z) está ativa: sobem na concentração, ficam assim com as chamas armadas, descem ao disparar ou quando a habilidade expira. */
    public static float raise(int id, float age) {
        St s = ST.get(id); if (s == null) return 0F;
        float w;
        switch (s.phase) {
            case NinefoldFxPacket.START -> w = smooth((age - s.t0) / 16F);
            case NinefoldFxPacket.ARM -> w = Mth.clamp((s.expireAt - age) / 16F, 0F, 1F);          // até os últimos 16 ticks (as chamas também somem aí)
            case NinefoldFxPacket.FIRE -> w = 1F - smooth((age - s.fireAt) / 12F);                  // disparou: as pontas descem em onda
            default -> w = 0F;
        }
        return w;
    }
    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }

    /** Efeitos presos às caudas (depois que o modelo da raça foi desenhado neste quadro). */
    static void afterModel(AbstractClientPlayer p, MultiBufferSource buf, float pt) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        Vector3f[] t = TIPS.get(p.getId()); if (t == null) return;
        Camera cam = mc.gameRenderer.getMainCamera(); Vec3 cp = cam.getPosition(); long now = mc.level.getGameTime(); float age = now + pt;
        Vec3[] w = WORLD.computeIfAbsent(p.getId(), k -> new Vec3[9]); boolean any = false;
        for (int i = 0; i < 9; i++) if (Float.isFinite(t[i].x)) { w[i] = new Vec3(t[i].x + cp.x, t[i].y + cp.y, t[i].z + cp.z); any = true; }
        if (any) SEEN.put(p.getId(), now);
        St s = ST.get(p.getId()); if (s == null) return;
        boolean charging = s.phase == NinefoldFxPacket.START, armed = s.phase == NinefoldFxPacket.ARM && age < s.expireAt + 6F;
        if (!charging && !armed) return;
        float time = age / 20F;
        if (armed) {
            float grow = Mth.clamp((age - s.armAt) / 9F, 0F, 1F), fadeOut = Mth.clamp((s.expireAt - age) / 16F, 0F, 1F);     // nascem com a ignição; somem suavemente ao expirar
            float sz = (1F - (1F - grow) * (1F - grow)) * fadeOut;
            if (sz <= 0.02F) return;
            VertexConsumer vf = buf.getBuffer(RenderType.entityTranslucentEmissive(FIRE));
            for (int i = 0; i < 9; i++) {
                if (!Float.isFinite(t[i].x)) continue;
                Vector3f base = new Vector3f(t[i]).add(0F, GAP * sz + Mth.sin(age * 0.17F + i * 1.7F) * 0.03F, 0F);      // acima da ponta, com vão e leve flutuar
                flame(vf, base, new Vector3f(0, 1, 0), FLAME_H * sz, FLAME_W * sz, time, i * 5 + 1, 1, 3, 125);              // halo em xadrez
                flame(vf, base, new Vector3f(0, 1, 0), FLAME_H * sz, FLAME_W * sz, time, i * 5 + 1, 0, 0, 235);              // corpo
                flame(vf, base, new Vector3f(0, 1, 0), FLAME_H * 0.7F * sz, FLAME_W * 0.55F * sz, time, i * 5 + 3, 0, 4, 255); // miolo quente
            }
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(CUBE));                                  // brasas subindo ao redor de cada chama
            for (int i = 0; i < 9; i++) {
                if (!Float.isFinite(t[i].x)) continue;
                for (int k = 0; k < 3; k++) {
                    float u = ((age * 0.014F + k / 3F + i * 0.17F) % 1F), a = age * 0.09F + k * 2.1F + i;
                    Vector3f c = new Vector3f(t[i]).add(Mth.cos(a) * 0.14F * sz, (GAP + 0.12F + u * 0.8F) * sz, Mth.sin(a) * 0.14F * sz);
                    cube(vc, c, 0.026F * sz, a, a * 0.7F, (int) (230 * (1F - u) * sz));
                }
            }
        }
        if (charging) {
            float prog = Mth.clamp((age - s.t0) / 24F, 0F, 1F);
            VertexConsumer vb = buf.getBuffer(RenderType.entityTranslucentEmissive(BAND));
            for (int i = 0; i < 9; i++) {
                if (!Float.isFinite(t[i].x) || !Float.isFinite(t[9 + i].x)) continue;
                Vector3f ax = new Vector3f(t[i]).sub(t[9 + i]); if (ax.lengthSquared() < 1e-6F) continue; ax.normalize();
                for (int r = 0; r < 3; r++) {                                                                                 // 3 anéis por cauda: energia se fechando em espiral
                    float local = Mth.clamp(prog * 1.5F - r * 0.18F, 0F, 1F), rad = Mth.lerp(local, 0.40F, 0.12F);
                    Vector3f c = new Vector3f(t[i]).fma(-(0.10F + 0.17F * r), ax);
                    band(vb, c, ax, rad, 0.05F, age * 0.2F * (r % 2 == 0 ? 1 : -1), (int) (235 * Mth.clamp(prog * 4F, 0F, 1F) * (1F - 0.2F * r)));
                }
            }
        }
    }

    // ---------------- projéteis e explosões (mundo) ----------------
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null || ST.isEmpty()) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true), age = mc.level.getGameTime() + pt;
        Camera cam = e.getCamera(); Vec3 cp = cam.getPosition();
        ST.values().removeIf(s -> (s.phase == NinefoldFxPacket.IMPACT && age - s.impactAt > 50F) || (s.phase == NinefoldFxPacket.FIRE && age - s.fireAt > s.flight + 40F)
            || (s.phase == NinefoldFxPacket.START && age - s.t0 > 70F) || (s.phase == NinefoldFxPacket.ARM && age > s.expireAt + 40F));
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        record B(Vec3 c, double ground, float te, float radius, long seed) {}
        java.util.List<B> bursts = new java.util.ArrayList<>(); java.util.List<St> flying = new java.util.ArrayList<>();
        for (Map.Entry<Integer, St> en : ST.entrySet()) {
            St s = en.getValue();
            if (s.phase == NinefoldFxPacket.FIRE && s.start != null) flying.add(s);
            if (s.burstAt >= 0 && age - s.burstAt < 40F && mc.level.getEntity(en.getKey()) instanceof AbstractClientPlayer p) { Vec3 pos = p.getPosition(pt); bursts.add(new B(pos.add(0, 0.9, 0), pos.y + 0.05, age - s.burstAt, 3.0F, s.seed)); }
            if (s.phase == NinefoldFxPacket.IMPACT && age - s.impactAt < 40F) bursts.add(new B(s.impact, s.ground + 0.05, age - s.impactAt, 4.2F, s.seed + 7));
        }
        if (!flying.isEmpty()) {
            VertexConsumer vf = bs.getBuffer(RenderType.entityTranslucentEmissive(FIRE));
            for (St s : flying) projectiles(vf, s, age, cp);
            bs.endBatch(RenderType.entityTranslucentEmissive(FIRE));
        }
        if (bursts.isEmpty()) return;
        VertexConsumer vq = bs.getBuffer(RenderType.entityTranslucentEmissive(CUBE));
        for (B b : bursts) cubes(vq, b.c.subtract(cp), b.te, b.radius, b.seed);
        bs.endBatch(RenderType.entityTranslucentEmissive(CUBE));
        VertexConsumer vr = bs.getBuffer(RenderType.entityTranslucentEmissive(RAY));
        for (B b : bursts) rays(vr, b.c.subtract(cp), b.te, b.radius, b.seed);
        bs.endBatch(RenderType.entityTranslucentEmissive(RAY));
        VertexConsumer vg = bs.getBuffer(RenderType.entityTranslucentEmissive(RING));
        for (B b : bursts) rings(vg, b.c.subtract(cp), b.ground - cp.y, b.te, b.radius);
        bs.endBatch(RenderType.entityTranslucentEmissive(RING));
    }

    private static Vec3 bez(Vec3 a, Vec3 c, Vec3 b, double t) { double u = 1 - t; return a.scale(u * u).add(c.scale(2 * u * t)).add(b.scale(t * t)); }

    /** As 9 chamas (a mesma malha, virada para trás) saem das pontas, abrem em leque e fecham no ponto de impacto, cada uma com rastro. */
    private static void projectiles(VertexConsumer vf, St s, float age, Vec3 cp) {
        float tf = (age - s.fireAt) / s.flight; if (tf < 0F || tf > 1F) return;
        Vec3 mid = Vec3.ZERO; for (Vec3 v : s.start) mid = mid.add(v); mid = mid.scale(1.0 / 9);
        Vec3 dir = s.impact.subtract(mid); double len = Math.max(1.0, dir.length()), t = 1 - Math.pow(1 - tf, 1.5); Vec3 d = dir.scale(1 / len); float time = age / 20F;
        for (int i = 0; i < 9; i++) {
            double fan = (i - 4) * 0.17, c = Math.cos(fan), sn = Math.sin(fan);
            Vec3 fd = new Vec3(d.x * c - d.z * sn, d.y + (i - 4) * 0.01, d.x * sn + d.z * c), ctrl = s.start[i].add(fd.scale(len * 0.62)).add(0, 0.25 + 0.05 * Math.abs(i - 4), 0);
            for (int k = 0; k < 5; k++) {                                                                              // cabeça (k=0) + 4 chamas menores de rastro
                double tt = t - k * 0.05; if (tt < 0) continue;
                Vec3 p = bez(s.start[i], ctrl, s.impact, tt), v = bez(s.start[i], ctrl, s.impact, Math.min(1, tt + 0.03)).subtract(bez(s.start[i], ctrl, s.impact, Math.max(0, tt - 0.03)));
                Vector3f up = new Vector3f((float) -v.x, (float) -v.y, (float) -v.z); if (up.lengthSquared() < 1e-8F) up.set(0, 1, 0);
                float f = 1F - k * 0.17F; Vec3 r = p.subtract(cp);
                flame(vf, new Vector3f((float) r.x, (float) r.y, (float) r.z), up.normalize(), 1.15F * f, 0.2F * f, time, i * 7 + k, 0, k, (int) (255 * f));
            }
        }
    }

    // ---------------- explosão: cubos, raios, ondas ----------------
    private static float hash(long seed, int n) { double x = Math.sin(seed * 0.0001 + n * 12.9898) * 43758.5453; return (float) (x - Math.floor(x)); }
    private static float easeOut(float k) { k = Mth.clamp(k, 0F, 1F); return 1F - (1F - k) * (1F - k); }

    /** Fragmentos translúcidos de 1 a 3 "voxels" voando para fora e girando. */
    private static void cubes(VertexConsumer vc, Vec3 c, float te, float R, long seed) {
        for (int j = 0; j < 34; j++) {
            float az = hash(seed, j) * 6.283F, el = (hash(seed, j + 50) - 0.2F) * 1.3F, sp = (0.3F + hash(seed, j + 90) * 0.6F) * R / 3F, life = 24F + hash(seed, j + 130) * 14F;
            if (te > life) continue; float f = te / life, sz = 0.04F + hash(seed, j + 170) * 0.11F;
            Vector3f p = new Vector3f((float) c.x, (float) c.y, (float) c.z).add(Mth.cos(az) * Mth.cos(el) * sp * te, Mth.sin(el) * sp * te - 0.0035F * te * te, Mth.sin(az) * Mth.cos(el) * sp * te);
            cube(vc, p, sz * (1F - f * 0.4F), te * 0.2F + j, te * 0.14F + j * 0.5F, (int) (240 * (1F - f) * (1F - f)));
        }
    }
    /** Raios de energia que irradiam do centro. */
    private static void rays(VertexConsumer vc, Vec3 c, float te, float R, long seed) {
        if (te > 18F) return;
        for (int j = 0; j < 16; j++) {
            float az = hash(seed, j + 300) * 6.283F, el = (hash(seed, j + 340) * 0.9F - 0.1F), len = R * (0.35F + hash(seed, j + 380) * 0.35F) * easeOut(te / 6F);
            float r0 = 0.25F + R * 0.12F * easeOut(te / 8F), hw = 0.07F * (1F - te / 18F), a = (int) (255 * (1F - te / 18F));
            Vector3f d = new Vector3f(Mth.cos(az) * Mth.cos(el), Mth.sin(el), Mth.sin(az) * Mth.cos(el));
            Vector3f p0 = new Vector3f((float) c.x, (float) c.y, (float) c.z).fma(r0, d), p1 = new Vector3f(p0).fma(len, d);
            Vector3f mid = new Vector3f(p0).add(p1).mul(0.5F), side = new Vector3f(d).cross(mid); if (side.lengthSquared() < 1e-8F) continue; side.normalize(hw);
            corner(vc, I, p0.x - side.x, p0.y - side.y, p0.z - side.z, 0F, 1F, 255, 255, 255, (int) a); corner(vc, I, p0.x + side.x, p0.y + side.y, p0.z + side.z, 1F, 1F, 255, 255, 255, (int) a);
            corner(vc, I, p1.x + side.x, p1.y + side.y, p1.z + side.z, 1F, 0F, 255, 255, 255, (int) a); corner(vc, I, p1.x - side.x, p1.y - side.y, p1.z - side.z, 0F, 0F, 255, 255, 255, (int) a);
        }
    }
    /** Ondas de choque concentradas no chão + duas ondas "de cúpula" subindo. */
    private static void rings(VertexConsumer vc, Vec3 c, double groundY, float te, float R) {
        float cx = (float) c.x, cz = (float) c.z, gy = (float) groundY;
        for (int n = 0; n < 3; n++) {
            float t = te - n * 2.5F; if (t < 0F || t > 26F) continue;
            float rad = R * (1F - 0.2F * n) * easeOut(t / 13F) + 0.2F; int a = (int) (240 * (1F - Mth.clamp((t - 7F) / 19F, 0F, 1F)));
            flat(vc, cx, gy + 0.02F + n * 0.012F, cz, rad, a, t * 0.03F * (n % 2 == 0 ? 1 : -1));
        }
        for (int n = 0; n < 2; n++) {
            float t = te - 1F - n * 2F; if (t < 0F || t > 14F) continue;
            flat(vc, cx, (float) c.y + 0.5F + n * 0.6F, cz, R * 0.55F * easeOut(t / 9F) + 0.2F, (int) (150 * (1F - t / 14F)), t * 0.1F);
        }
    }

    // ---------------- malhas ----------------
    /**
     * Chama volumétrica: 3 planos cruzados que giram em espiral conforme sobem (vórtice), cada um em 7 faixas com balanço; base em `base`, ponta na direção `up`.
     * row 0 = chama sólida, row 1 = chama em xadrez (halo). O quadro da textura anima a 12 fps.
     */
    private static void flame(VertexConsumer vc, Vector3f base, Vector3f up, float h, float hw, float time, int seed, int row, int frameOff, int alpha) {
        if (alpha <= 2 || h <= 0.01F) return;
        Vector3f U = new Vector3f(up).normalize(), V = Math.abs(U.y) < 0.95F ? new Vector3f(0, 1, 0).cross(U).normalize() : new Vector3f(1, 0, 0), W = new Vector3f(U).cross(V);
        int frame = ((int) (time * 12F) + frameOff + seed) & 7;
        float u0 = frame * 16F / 128F, u1 = u0 + 16F / 128F, vt = row * 32F / 64F, vb = vt + 32F / 64F; final int N = 7;
        for (int k = 0; k < 3; k++) {
            float th = k * 1.0472F + time * 0.9F + seed;
            Vector3f pl = null, pr = null; float pv = 0F;
            for (int j = 0; j <= N; j++) {
                float y = j / (float) N, spin = th + y * 1.15F, wd = hw * (1F - 0.3F * y * y);
                float sx = Mth.sin(time * 2.7F + y * 3.3F + seed * 1.7F) * 0.07F * h * y * y, sz = Mth.cos(time * 2.1F + y * 2.9F + seed) * 0.07F * h * y * y;
                Vector3f ctr = new Vector3f(base).fma(y * h, U).fma(sx, V).fma(sz, W), d = new Vector3f(V).mul(Mth.cos(spin)).fma(Mth.sin(spin), W);
                Vector3f l = new Vector3f(ctr).fma(-wd, d), r = new Vector3f(ctr).fma(wd, d); float v = vb - y * (vb - vt);
                if (j > 0) {
                    corner(vc, I, pl.x, pl.y, pl.z, u0, pv, 255, 255, 255, alpha); corner(vc, I, pr.x, pr.y, pr.z, u1, pv, 255, 255, 255, alpha);
                    corner(vc, I, r.x, r.y, r.z, u1, v, 255, 255, 255, alpha); corner(vc, I, l.x, l.y, l.z, u0, v, 255, 255, 255, alpha);
                }
                pl = l; pr = r; pv = v;
            }
        }
    }

    /** Anel de energia em volta de uma cauda (faixa de 14 segmentos ao redor do eixo `ax`). */
    private static void band(VertexConsumer vc, Vector3f c, Vector3f ax, float rad, float hh, float rot, int a) {
        if (a <= 2) return;
        Vector3f e1 = Math.abs(ax.y) < 0.9F ? new Vector3f(0, 1, 0).cross(ax).normalize() : new Vector3f(1, 0, 0), e2 = new Vector3f(ax).cross(e1); final int M = 14;
        for (int m = 0; m < M; m++) {
            float a0 = rot + m * 6.2832F / M, a1 = rot + (m + 1) * 6.2832F / M;
            Vector3f p0 = new Vector3f(c).fma(Mth.cos(a0) * rad, e1).fma(Mth.sin(a0) * rad, e2), p1 = new Vector3f(c).fma(Mth.cos(a1) * rad, e1).fma(Mth.sin(a1) * rad, e2);
            corner(vc, I, p0.x - ax.x * hh, p0.y - ax.y * hh, p0.z - ax.z * hh, 0F, 1F, 255, 255, 255, a); corner(vc, I, p1.x - ax.x * hh, p1.y - ax.y * hh, p1.z - ax.z * hh, 1F, 1F, 255, 255, 255, a);
            corner(vc, I, p1.x + ax.x * hh, p1.y + ax.y * hh, p1.z + ax.z * hh, 1F, 0F, 255, 255, 255, a); corner(vc, I, p0.x + ax.x * hh, p0.y + ax.y * hh, p0.z + ax.z * hh, 0F, 0F, 255, 255, 255, a);
        }
    }

    /** Cubo translúcido (6 faces com a textura inteira), girado. */
    private static void cube(VertexConsumer vc, Vector3f c, float h, float ay, float ax, int a) {
        if (a <= 2) return;
        Matrix3f m = new Matrix3f().rotationYXZ(ay, ax, 0F); Vector3f[] p = new Vector3f[8];
        for (int i = 0; i < 8; i++) p[i] = m.transform(new Vector3f(((i & 1) * 2 - 1) * h, (((i >> 1) & 1) * 2 - 1) * h, (((i >> 2) & 1) * 2 - 1) * h)).add(c);
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] q : f) { float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}}; for (int n = 0; n < 4; n++) corner(vc, I, p[q[n]].x, p[q[n]].y, p[q[n]].z, uv[n][0], uv[n][1], 255, 255, 255, a); }
    }

    /** Quadrado horizontal (anéis concêntricos no chão), girado em torno do centro. */
    private static void flat(VertexConsumer vc, float x, float y, float z, float R, int a, float rot) {
        if (a <= 2) return;
        float cs = Mth.cos(rot) * R, sn = Mth.sin(rot) * R;
        corner(vc, I, x - cs + sn, y, z - sn - cs, 0F, 0F, 255, 255, 255, a); corner(vc, I, x - cs - sn, y, z - sn + cs, 0F, 1F, 255, 255, 255, a);
        corner(vc, I, x + cs - sn, y, z + sn + cs, 1F, 1F, 255, 255, 255, a); corner(vc, I, x + cs + sn, y, z + sn - cs, 1F, 0F, 255, 255, 255, a);
    }

    private static void corner(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int r, int g, int b, int a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, Math.max(0, Math.min(255, a))).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0F, 1F, 0F);
    }
    private NinefoldFx() {}
}
