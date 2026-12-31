package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.SmashState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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

/**
 * Efeitos do ESMAGAR O CHÃO (cliente, sincronizados com SmashMotion; impacto em 0,48 s):
 * estrondo + chuva de destroços do bloco sob os punhos, anel de poeira que se abre pelo chão, RACHADURA de magma deitada no chão (cresce e esmaece) e tremor de câmera forte.
 * Textura: textures/effect/smash_crack.png (256x256).
 */
public final class SmashFxRenderer {
    private static final ResourceLocation CRACK = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/smash_crack.png");
    private static final Map<Integer, Boolean> STARTED = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Long> LAST = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    /** Ponto do impacto, FIXADO no mundo quando o golpe acerta: rachadura, anel e destroços ficam onde foi ativado (não seguem mais o jogador). */
    private static final Map<Integer, Vec3> SPOT = etherealms.races.client.render.EntityMaps.track(new HashMap<>());

    /** Ponto onde os punhos batem: 1,3 bloco à frente do corpo. */
    private static Vec3 spot(AbstractClientPlayer p, float pt) {
        float yaw = Mth.lerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        return p.getPosition(pt).add(-Mth.sin(yaw) * 1.3, 0, Mth.cos(yaw) * 1.3);
    }
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(CRACK);
        boolean any = false;
        for (AbstractClientPlayer p : mc.level.players()) {
            float s = SmashState.elapsed(p.getId());
            if (s < 0F) { STARTED.remove(p.getId()); LAST.remove(p.getId()); SPOT.remove(p.getId()); continue; }
            if (s < SmashMotion.HIT) continue;
            if (STARTED.put(p.getId(), true) == null) { SPOT.put(p.getId(), spot(p, pt)); burst(mc, p, pt); }
            ring(mc, p, s, pt);
            any |= crack(e.getPoseStack(), bs.getBuffer(rt), p, s, pt, cam);
        }
        if (any) bs.endBatch(rt);
    }
    private static void burst(Minecraft mc, AbstractClientPlayer p, float pt) {
        Vec3 c = SPOT.getOrDefault(p.getId(), spot(p, pt)); RandomSource r = mc.level.random;
        mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.4F, 0.45F, false);
        mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.GENERIC_BIG_FALL, SoundSource.PLAYERS, 1.5F, 0.55F, false);
        mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.6F, 0.6F, false);
        mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8F, 0.7F, false);   // grunhido do esforço
        BlockState st = mc.level.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
        for (int i = 0; i < 55; i++) {                                                                               // chuva de destroços
            double a = r.nextDouble() * Math.PI * 2, v = 0.05 + r.nextDouble() * 0.25;
            if (st.isAir()) mc.level.addParticle(ParticleTypes.CLOUD, c.x, c.y + 0.1, c.z, Math.cos(a) * v, 0.2, Math.sin(a) * v);
            else mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st), c.x + (r.nextDouble() - 0.5) * 0.8, c.y + 0.1, c.z + (r.nextDouble() - 0.5) * 0.8, Math.cos(a) * v, 0.35 + r.nextDouble() * 0.4, Math.sin(a) * v);
        }
        for (int i = 0; i < 10; i++) mc.level.addParticle(ParticleTypes.LARGE_SMOKE, c.x + (r.nextDouble() - 0.5), c.y + 0.2, c.z + (r.nextDouble() - 0.5), 0, 0.08, 0);
        for (int i = 0; i < 14; i++) mc.level.addParticle(ParticleTypes.LAVA, c.x, c.y + 0.2, c.z, 0, 0, 0);   // faíscas de magma
    }
    private static void ring(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        if (s > 0.95F) return;
        long gt = mc.level.getGameTime();
        Long last = LAST.put(p.getId(), gt);
        if (last != null && last == gt) return;
        Vec3 c = SPOT.getOrDefault(p.getId(), spot(p, pt)); RandomSource r = mc.level.random;
        double rad = (s - SmashMotion.HIT) * 10.0;
        BlockState st = mc.level.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
        int n = 18 + (int) (rad * 5);
        for (int i = 0; i < n; i++) {
            double a = (i + r.nextDouble()) / n * Math.PI * 2, cs = Math.cos(a), sn = Math.sin(a);
            if (st.isAir() || i % 3 == 0) mc.level.addParticle(ParticleTypes.CLOUD, c.x + cs * rad, c.y + 0.1, c.z + sn * rad, cs * 0.2, 0.04, sn * 0.2);
            else mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st), c.x + cs * rad, c.y + 0.1, c.z + sn * rad, cs * 0.22, 0.08 + r.nextDouble() * 0.1, sn * 0.22);
        }
    }
    /** Rachadura deitada no chão: cresce rápido, fica, esmaece nos últimos 0,6 s. */
    private static boolean crack(PoseStack ps, VertexConsumer vc, AbstractClientPlayer p, float s, float pt, Vec3 cam) {
        float a = s - SmashMotion.HIT;
        float grow = 1F - (float) Math.pow(1F - Mth.clamp(a / 0.18F, 0F, 1F), 3), half = 2.4F * (0.35F + 0.65F * grow);
        int al = (int) (255 * Mth.clamp((SmashState.LEN_FX - s) / 0.6F, 0F, 1F));
        if (al <= 0) return false;
        Vec3 c = SPOT.getOrDefault(p.getId(), spot(p, pt));
        float rot = (p.getId() * 1.7F) % Mth.TWO_PI, cr = Mth.cos(rot), sr = Mth.sin(rot);
        ps.pushPose();
        ps.translate(c.x - cam.x, c.y + 0.02 - cam.y, c.z - cam.z);   // rente ao chão onde o Oni pisa
        PoseStack.Pose pose = ps.last();
        float[][] q = {{-1, -1, 0, 0}, {-1, 1, 0, 1}, {1, 1, 1, 1}, {1, -1, 1, 0}};
        for (float[] v : q) {
            float x = v[0] * half, z = v[1] * half;
            vc.addVertex(pose, x * cr - z * sr, 0F, x * sr + z * cr).setColor(255, 255, 255, al).setUv(v[2], v[3])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0F, 1F, 0F);
        }
        ps.popPose();
        return true;
    }
    private static float camEnv(float s) { return s < SmashMotion.HIT ? 0F : s < SmashMotion.HIT + 0.52F ? 1F - (s - SmashMotion.HIT) / 0.52F : 0F; }
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float k = 0F;
        for (AbstractClientPlayer p : mc.level.players()) {
            float s = SmashState.peek(p.getId());
            if (s < SmashMotion.HIT || s > SmashMotion.HIT + 0.52F) continue;
            float near = Mth.clamp(1F - mc.player.distanceTo(p) / 24F, 0F, 1F);
            k = Math.max(k, near * near * camEnv(s));
        }
        if (k <= 0F) return;
        double t = (mc.level.getGameTime() + e.getPartialTick()) * 2.9;
        e.setPitch(e.getPitch() + (float) (k * 2.2 * Math.sin(t)));
        e.setYaw(e.getYaw() + (float) (k * 1.0 * Math.sin(t * 1.6 + 1.0)));
        e.setRoll(e.getRoll() + (float) (k * 1.2 * Math.sin(t * 1.9 + 0.4)));
    }
    private SmashFxRenderer() {}
}
