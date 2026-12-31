package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.MaskState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * Efeitos da MÁSCARA ONI V20. Sincroniza com MaskState/MaskFxPacket.
 * Photon toca o .fx quando o arquivo existe. O fallback antigo permanece até o efeito novo ser validado.
 */
public final class MaskFxRenderer {
    private static final ResourceLocation WAVE = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/roar_wave.png");
    private static final float PULSE_EVERY = 0.07F, PULSE_LIFE = 0.28F;
    private static final int PULSES = 5, RING = 16;
    private static final float CAM_RANGE = 20F;
    private static final Map<Integer, Boolean> STARTED = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Long> LAST_TICK = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Integer> STAGE = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Integer> OFF_STAGE = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Long> LAST_AURA = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final float[] AT = {MaskState.GRAB, 0.58F, MaskState.PRESENT, MaskState.PUT, 1.90F};
    private static final float[] OFF_AT = {MaskState.OFF_CUT, 0.70F, 1.00F};

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(WAVE);
        boolean any = false;
        for (AbstractClientPlayer p : mc.level.players()) {
            takeoff(mc, p, pt);
            float s = MaskState.peek(p.getId());
            if (s < 0F) { clear(p.getId()); continue; }
            if (s <= MaskState.LEN) {
                stages(mc, p, s, pt);
                if (s >= MaskState.ROAR) {
                    if (!STARTED.containsKey(p.getId()) && s > MaskState.ROAR + 0.18F) STARTED.put(p.getId(), true);
                    if (STARTED.put(p.getId(), true) == null) burst(mc, p, pt);
                    tickFx(mc, p, s, pt);
                    any |= waves(e, bs.getBuffer(rt), p, s, pt, cam);
                } else tickHeld(mc, p, s, pt);
            }
            if (s >= MaskState.PUT) aura(mc, p);
        }
        if (any) bs.endBatch(rt);
    }

    private static void clear(int id) {
        STARTED.remove(id); STAGE.remove(id); OFF_STAGE.remove(id); LAST_TICK.remove(id); LAST_AURA.remove(id);
    }

    private static int catchUp(Map<Integer, Integer> map, int id, float t, float[] at) {
        Integer cur = map.get(id);
        if (cur != null) return cur;
        int done = 0;
        while (done < at.length && t >= at[done]) done++;
        if (done > 0) map.put(id, done);
        return done;
    }

    private static void takeoff(Minecraft mc, AbstractClientPlayer p, float pt) {
        float o = MaskState.takeoff(p.getId());
        if (o < 0F) { OFF_STAGE.remove(p.getId()); return; }
        int done = catchUp(OFF_STAGE, p.getId(), o, OFF_AT);
        while (done < OFF_AT.length && o >= OFF_AT[done]) {
            Vec3 f = p.position(), h = p.getPosition(pt).add(0, 1.55, 0), waist = waist(p, pt);
            Vec3 pull = waist.subtract(h).scale(0.18);
            RandomSource r = mc.level.random;
            switch (done) {
                case 0 -> {
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7F, 0.85F, false);
                    PhotonFx.play(p, "oni/mask_off", h.subtract(p.getEyePosition(pt)), true);
                    for (int i = 0; i < 5; i++) mc.level.addParticle(ParticleTypes.SMOKE, h.x, h.y, h.z, pull.x, pull.y, pull.z);
                }
                case 1 -> {
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.55F, 0.75F, false);
                    for (int i = 0; i < 4; i++) mc.level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.32F, 0.08F), 0.9F), h.x, h.y - 0.2, h.z, pull.x, pull.y - 0.05, pull.z);
                }
                default -> {
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.65F, 0.62F, false);
                    PhotonFx.play(p, "oni/kar_seal", waist.subtract(p.getEyePosition(pt)), false);
                    for (int i = 0; i < 6; i++) mc.level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.42F, 0.08F), 1.15F), waist.x, waist.y, waist.z, (r.nextDouble() - 0.5) * 0.04, 0.03, (r.nextDouble() - 0.5) * 0.04);
                }
            }
            done++;
        }
        OFF_STAGE.put(p.getId(), done);
    }

    private static void stages(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        int done = catchUp(STAGE, p.getId(), s, AT);
        while (done < AT.length && s >= AT[done]) {
            Vec3 f = p.position(), h = p.getPosition(pt).add(0, 1.55, 0), wpos = waist(p, pt);
            RandomSource r = mc.level.random;
            switch (done) {
                case 0 -> {
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.9F, 0.7F, false);
                    for (int i = 0; i < 4; i++) mc.level.addParticle(ParticleTypes.SMOKE, wpos.x, wpos.y, wpos.z, 0, 0.02, 0);
                }
                case 1 -> {
                    PhotonFx.play(p, "oni/kar_break", wpos.subtract(p.getEyePosition(pt)), false);
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.15F, 0.52F, false);
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.75F, 0.68F, false);
                    for (int i = 0; i < 10; i++) mc.level.addParticle(new DustParticleOptions(new Vector3f(1.0F, i % 2 == 0 ? 0.16F : 0.40F, 0.04F), 1.35F), wpos.x, wpos.y + 0.12, wpos.z, (r.nextDouble() - 0.5) * 0.16, 0.08 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.16);
                    for (int i = 0; i < 5; i++) mc.level.addParticle(ParticleTypes.LARGE_SMOKE, wpos.x, wpos.y, wpos.z, (r.nextDouble() - 0.5) * 0.06, 0.03, (r.nextDouble() - 0.5) * 0.06);
                }
                case 2 -> mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.7F, 0.58F, false);
                case 3 -> {
                    PhotonFx.play(p, "oni/mask_lock", h.subtract(p.getEyePosition(pt)), true);
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.7F, 1.35F, false);
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.55F, 1.15F, false);
                    for (int i = 0; i < 6; i++) mc.level.addParticle(ParticleTypes.CRIT, h.x, h.y, h.z, (r.nextDouble() - 0.5) * 0.12, (r.nextDouble() - 0.4) * 0.08, (r.nextDouble() - 0.5) * 0.12);
                }
                default -> mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.45F, 0.55F, false);
            }
            done++;
        }
        STAGE.put(p.getId(), done);
    }

    private static void tickHeld(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        if (s < 0.65F || s > MaskState.PUT || mc.level.getGameTime() % 3 != 0) return;
        RandomSource r = mc.level.random;
        float k = Mth.clamp((s - MaskState.GRAB) / (MaskState.PUT - MaskState.GRAB), 0F, 1F);
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 c = p.getPosition(pt).add(-Mth.sin(yaw) * (0.22 + 0.16 * k) - Mth.cos(yaw) * 0.16 * (1F - k), 0.88 + 0.78 * k, Mth.cos(yaw) * (0.22 + 0.16 * k) - Mth.sin(yaw) * 0.16 * (1F - k));
        mc.level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.28F, 0.06F), 0.85F), c.x, c.y, c.z, 0, 0.02, 0);
        if (s < MaskState.PRESENT && r.nextBoolean()) mc.level.addParticle(ParticleTypes.SMOKE, c.x, c.y, c.z, 0, 0.01, 0);
    }

    private static void aura(Minecraft mc, AbstractClientPlayer p) {
        long gt = mc.level.getGameTime();
        Long last = LAST_AURA.get(p.getId());
        if (last != null && gt - last < 12) return;
        LAST_AURA.put(p.getId(), gt);
        RandomSource r = mc.level.random;
        mc.level.addParticle(new DustParticleOptions(new Vector3f(0.72F, 0.08F, 0.08F), 0.55F), p.getX() + (r.nextDouble() - 0.5) * 0.28, p.getY() + 1.72, p.getZ() + (r.nextDouble() - 0.5) * 0.28, 0, 0.025, 0);
    }

    private static float lookUp(float s) {
        if (s < MaskState.ROAR - 0.1F) return 0F;
        if (s < MaskState.ROAR + 0.15F) return (float) Math.sin((s - (MaskState.ROAR - 0.1F)) / 0.25F * Math.PI / 2);
        if (s <= MaskState.HOLD_END) return 1F;
        return 1F - Math.min(1F, (s - MaskState.HOLD_END) / 0.5F);
    }

    public static void onFov(ViewportEvent.ComputeFov e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float s = MaskState.elapsed(mc.player.getId());
        if (s < 0F) return;
        float punch = s >= MaskState.ROAR ? 8F * (float) Math.exp(-(s - MaskState.ROAR) * 7F) : 0F;
        e.setFOV(e.getFOV() + punch);
    }

    private static float pitchOf(AbstractClientPlayer p, float s, float pt) { return Mth.lerp(pt, p.xRotO, p.getXRot()) * Mth.DEG_TO_RAD + MaskMotion.headPitch(s); }
    private static Vec3 faceDir(AbstractClientPlayer p, float s, float pt) {
        float yaw = Mth.lerp(pt, p.yHeadRotO, p.yHeadRot) * Mth.DEG_TO_RAD, pi = pitchOf(p, s, pt);
        return new Vec3(-Mth.sin(yaw) * Mth.cos(pi), -Mth.sin(pi), Mth.cos(yaw) * Mth.cos(pi));
    }
    private static Vec3 mouth(AbstractClientPlayer p, float s, float pt) {
        float yaw = Mth.lerp(pt, p.yHeadRotO, p.yHeadRot) * Mth.DEG_TO_RAD, pi = pitchOf(p, s, pt);
        Vec3 dir = faceDir(p, s, pt), up = new Vec3(-Mth.sin(yaw) * Mth.sin(pi), Mth.cos(pi), Mth.cos(yaw) * Mth.sin(pi));
        return p.getPosition(pt).add(0, 1.38, 0).add(up.scale(0.22)).add(dir.scale(0.27)).subtract(up.scale(0.09));
    }
    private static Vec3 waist(AbstractClientPlayer p, float pt) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        return p.getPosition(pt).add(-Mth.cos(yaw) * 0.18 - Mth.sin(yaw) * 0.22, 0.82, -Mth.sin(yaw) * 0.18 + Mth.cos(yaw) * 0.22);
    }

    private static void burst(Minecraft mc, AbstractClientPlayer p, float pt) {
        Vec3 f = p.position(), m = mouth(p, MaskState.ROAR, pt), d = faceDir(p, MaskState.ROAR + 0.1F, pt);
        PhotonFx.play(p, "oni/roar", m.subtract(p.getEyePosition(pt)), false);
        mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.4F, 0.46F, false);
        mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.15F, 0.62F, false);
        mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7F, 0.42F, false);
        RandomSource r = mc.level.random;
        BlockState under = mc.level.getBlockState(p.blockPosition().below());
        for (int i = 0; i < 14; i++) {
            double a = r.nextDouble() * Math.PI * 2, v = 0.18 + r.nextDouble() * 0.16;
            mc.level.addParticle(ParticleTypes.CLOUD, f.x, f.y + 0.08, f.z, Math.cos(a) * v, 0.03, Math.sin(a) * v);
            if (!under.isAir() && i % 2 == 0) mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), f.x + Math.cos(a) * 0.25, f.y + 0.08, f.z + Math.sin(a) * 0.25, Math.cos(a) * v, 0.12, Math.sin(a) * v);
        }
        for (int i = 0; i < 6; i++) mc.level.addParticle(ParticleTypes.LARGE_SMOKE, m.x, m.y, m.z, d.x * 0.28, d.y * 0.28, d.z * 0.28);
    }

    private static void tickFx(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        long gt = mc.level.getGameTime();
        Long last = LAST_TICK.put(p.getId(), gt);
        if (last != null && last == gt) return;
        if (s > MaskState.ROAR + 0.45F) return;
        Vec3 f = p.position();
        double rad = (s - MaskState.ROAR) * 9.0;
        BlockState under = mc.level.getBlockState(p.blockPosition().below());
        RandomSource r = mc.level.random;
        for (int i = 0; i < 10; i++) {
            double a = (i + r.nextDouble()) / 10.0 * Math.PI * 2, c = Math.cos(a), sn = Math.sin(a);
            mc.level.addParticle(ParticleTypes.CLOUD, f.x + c * rad, f.y + 0.08, f.z + sn * rad, c * 0.16, 0.02, sn * 0.16);
            if (!under.isAir() && i % 2 == 0) mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), f.x + c * rad, f.y + 0.08, f.z + sn * rad, c * 0.12, 0.05, sn * 0.12);
        }
    }

    private static boolean waves(RenderLevelStageEvent e, VertexConsumer vc, AbstractClientPlayer p, float s, float pt, Vec3 cam) {
        Vec3 m = mouth(p, s, pt), dir = faceDir(p, s, pt).normalize();
        Vec3 up = Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        up = right.cross(dir).normalize();
        PoseStack ps = e.getPoseStack();
        boolean any = false;
        for (int i = 0; i < PULSES; i++) {
            float a = s - (MaskState.ROAR + i * PULSE_EVERY);
            if (a < 0F || a > PULSE_LIFE) continue;
            float k = a / PULSE_LIFE, fade = (1F - k) * (1F - k);
            double dist = 0.35 + a * 11.0;
            float rad = 0.28F + a * 5.4F, thick = 0.055F + a * 0.04F;
            int al = (int) (210 * fade);
            Vec3 c = m.add(dir.scale(dist));
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            PoseStack.Pose pose = ps.last();
            ring(vc, pose, right, up, dir, rad, rad + thick, 255, 255, 255, al);
            ring(vc, pose, right, up, dir, Math.max(0.04F, rad - thick * 1.6F), rad, 196, 18, 28, (int) (al * 0.85F));
            ps.popPose();
            any = true;
        }
        return any;
    }

    private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 right, Vec3 up, Vec3 dir, float inner, float outer, int r, int g, int b, int a) {
        for (int i = 0; i < RING; i++) {
            double a0 = i * Math.PI * 2 / RING, a1 = (i + 1) * Math.PI * 2 / RING;
            Vec3 i0 = right.scale(Math.cos(a0) * inner).add(up.scale(Math.sin(a0) * inner));
            Vec3 i1 = right.scale(Math.cos(a1) * inner).add(up.scale(Math.sin(a1) * inner));
            Vec3 o0 = right.scale(Math.cos(a0) * outer).add(up.scale(Math.sin(a0) * outer));
            Vec3 o1 = right.scale(Math.cos(a1) * outer).add(up.scale(Math.sin(a1) * outer));
            vert(vc, pose, i0, r, g, b, a, dir); vert(vc, pose, o0, r, g, b, a, dir); vert(vc, pose, o1, r, g, b, a, dir); vert(vc, pose, i1, r, g, b, a, dir);
        }
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, int r, int g, int b, int a, Vec3 n) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    private static float camEnv(float s) {
        if (s < MaskState.ROAR || s > MaskState.ROAR + 0.38F) return 0F;
        float u = (s - MaskState.ROAR) / 0.38F;
        return (1F - u) * (1F - u);
    }

    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float k = 0F;
        for (AbstractClientPlayer p : mc.level.players()) {
            float s = MaskState.peek(p.getId());
            if (s < MaskState.ROAR || s > MaskState.ROAR + 0.38F) continue;
            float near = Mth.clamp(1F - mc.player.distanceTo(p) / CAM_RANGE, 0F, 1F);
            k = Math.max(k, near * near * camEnv(s));
        }
        if (mc.options.getCameraType().isFirstPerson()) { float sp = MaskState.elapsed(mc.player.getId()); if (sp >= 0F) e.setPitch(e.getPitch() - 7F * lookUp(sp)); }
        if (k <= 0F) return;
        double t = (mc.level.getGameTime() + e.getPartialTick()) * 2.4;
        e.setPitch(e.getPitch() + (float) (k * 0.85 * Math.sin(t)));
        e.setYaw(e.getYaw() + (float) (k * 0.55 * Math.sin(t * 1.4 + 1.2)));
    }
    private MaskFxRenderer() {}
}
