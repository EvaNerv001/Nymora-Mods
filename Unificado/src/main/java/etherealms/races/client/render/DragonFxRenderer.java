package etherealms.races.client.render;

import etherealms.races.data.Customization;
import etherealms.races.race.BreathState;
import etherealms.races.race.ScaleState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * Efeitos do DRACONATO (todos no cliente, disparados por BreathFxPacket / ScaleFxPacket e presos às linhas do tempo de BreathState / ScaleState):
 *  SOPRO DE FOGO: inspira (som) · 0,55 s o fogo se reúne no peito (brasas que convergem) · 1,20 s estalo · 1,40 s SOPRO: jato de chamas e fumaça saindo da boca
 *    na direção do olhar (a mesma do cone de dano do servidor), sons de dragão · 2,60 s apaga. 1ª pessoa: a câmera sobe ao acumular, treme e dá "soco" de FOV ao soprar.
 *  ARMADURA DE ESCAMAS: estalos cristalinos conforme as escamas crescem (mãos -> braços -> rosto), faíscas discretas na cor das escamas; encaixe no fim e som ao recolher.
 * Partículas só 1x por tick de jogo (não por quadro).
 */
public final class DragonFxRenderer {
    private static final Map<Integer, Long> LAST_TICK = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Map<Integer, Integer> BSTAGE = etherealms.races.client.render.EntityMaps.track(new HashMap<>()), SSTAGE = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final float[] B_AT = {0.00F, BreathState.PREP, BreathState.CHARGE, BreathState.BLOW, BreathState.BLOW_END};

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        DragonFlame.render(mc, e.getCamera(), e.getPoseStack());   // chamas 2D (desenhadas todo quadro)
        for (AbstractClientPlayer p : mc.level.players()) {
            int id = p.getId();
            float b = BreathState.elapsed(id);
            if (b < 0F) BSTAGE.remove(id); else breath(mc, p, b, pt);
            if (!p.isAlive()) ScaleState.stop(id);
            float s = ScaleState.peek(id);
            if (s < 0F) SSTAGE.remove(id); else scales(mc, p, s);
        }
    }

    // ------------------------------------------------------------ SOPRO DE FOGO
    private static boolean tickGate(Minecraft mc, int id) {
        long gt = mc.level.getGameTime();
        Long last = LAST_TICK.put(id, gt);
        return last == null || last != gt;
    }
    private static void breath(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        int st = BSTAGE.getOrDefault(p.getId(), 0);
        while (st < B_AT.length && s >= B_AT[st]) { cue(mc, p, st, pt); st++; }
        BSTAGE.put(p.getId(), st);
        if (!tickGate(mc, p.getId())) return;
        RandomSource r = mc.level.random;
        long gt = mc.level.getGameTime();
        if (s >= BreathState.PREP && s < BreathState.BLOW) {                                                        // ACUMULA: uma bola de fogo cresce no peito, com brasas girando e sendo sugadas
            float k = Mth.clamp((s - BreathState.PREP) / (BreathState.BLOW - BreathState.PREP), 0F, 1F);
            Vec3 c = chest(p, pt).lerp(mouth(p, pt, p.getViewVector(pt)), k);
            for (int i = 0; i < 2 + (int) (k * 6); i++)                                                             // núcleo de fogo que engrossa no peito
                mc.level.addParticle(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, c.x + (r.nextDouble() - 0.5) * 0.35 * (0.4 + k), c.y + (r.nextDouble() - 0.5) * 0.35 * (0.4 + k), c.z + (r.nextDouble() - 0.5) * 0.35 * (0.4 + k), 0, 0.02, 0);
            for (int i = 0; i < 3 + (int) (k * 5); i++) {
                double a = gt * 0.55 + i * 2.1 + r.nextDouble() * 0.5, rad = 1.0 - 0.65 * k + r.nextDouble() * 0.25, h = (r.nextDouble() - 0.4) * 0.9;
                double px = c.x + Math.cos(a) * rad, py = c.y + h, pz = c.z + Math.sin(a) * rad;
                mc.level.addParticle(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, px, py, pz, (c.x - px) * 0.09 - Math.sin(a) * 0.05, (c.y - py) * 0.09, (c.z - pz) * 0.09 + Math.cos(a) * 0.05);   // espiral para dentro
            }
            if (r.nextInt(3) == 0) mc.level.addParticle(ParticleTypes.LAVA, c.x + (r.nextDouble() - 0.5) * 0.5, c.y + (r.nextDouble() - 0.5) * 0.5, c.z + (r.nextDouble() - 0.5) * 0.5, 0, 0, 0);
        }
        if (s >= BreathState.BLOW && s <= BreathState.BLOW_END) {                                                   // SOPRO: jato de chamas 2D (DragonFlame) até BreathState.RANGE blocos
            Vec3 d = p.getViewVector(pt), m = mouth(p, pt, d);
            DragonFlame.emit(mc, p, m, d, s < BreathState.BLOW + .15F ? 24 : 14);
            if (r.nextInt(3) == 0) { double dist = 5 + r.nextDouble() * (BreathState.RANGE - 6); mc.level.addParticle(ParticleTypes.LAVA, m.x + d.x * dist, m.y + d.y * dist, m.z + d.z * dist, 0, 0, 0); }   // brasas ao longo do jato
            if (gt % 5 == 0) mc.level.playLocalSound(m.x, m.y, m.z, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.8F + r.nextFloat() * 0.3F, false);
        }
    }
    private static void cue(Minecraft mc, AbstractClientPlayer p, int stage, float pt) {
        Vec3 f = p.position(), d = p.getViewVector(pt), m = mouth(p, pt, d);
        RandomSource r = mc.level.random;
        switch (stage) {
            case 0 -> { mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.9F, 0.65F, false); mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.5F, 0.6F, false); }   // inspira
            case 1 -> { mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 0.9F, 0.5F, false); mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.8F, 0.7F, false); }          // fogo se reúne
            case 2 -> { mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1.0F, 0.6F, false); mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.5F, 1.4F, false); }            // estalo
            case 3 -> {                                                                                                                                                                                                                                         // SOPRO
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1.2F, 0.8F, false);
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.3F, 0.6F, false);
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.0F, 0.75F, false);   // RUGIDO brabo: dragão grave + devastador + warden (volume > 1 = ouvido de longe)
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.6F, 0.6F, false);
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.8F, 1.25F, false);
                DragonFlame.emit(mc, p, m, d, 40);
                Vec3 side = d.cross(Math.abs(d.y) > .9 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
                Vec3 up = d.cross(side).normalize();
                for (int j = 0; j < 20; j++) {
                    double a = j * Math.PI * 2 / 20;
                    Vec3 v = side.scale(Math.cos(a)*.65).add(up.scale(Math.sin(a)*.65)).add(d.scale(.35));
                    Vec3 at = m.add(d.scale(.8));
                    mc.level.addParticle(ParticleTypes.FLAME, at.x, at.y, at.z, v.x, v.y, v.z);
                }
                mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 0.65F, 0.8F, false);
                for (int i = 0; i < 24; i++) mc.level.addParticle(ParticleTypes.FLAME, m.x, m.y, m.z, d.x * 0.7 + (r.nextDouble() - 0.5) * 0.8, d.y * 0.7 + (r.nextDouble() - 0.5) * 0.8, d.z * 0.7 + (r.nextDouble() - 0.5) * 0.8);   // rajada inicial
            }
            default -> mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.2F, false);                                                                                                              // apaga
        }
    }
    /** Peito do Draconato (onde o fogo se reúne), à frente do corpo. */
    private static Vec3 chest(AbstractClientPlayer p, float pt) {
        float yaw = Mth.lerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        return p.getPosition(pt).add(-Mth.sin(yaw) * 0.45, 1.15, Mth.cos(yaw) * 0.45);
    }
    /** Boca: pouco à frente e abaixo dos olhos, na direção do olhar. */
    private static Vec3 mouth(AbstractClientPlayer p, float pt, Vec3 dir) {
        boolean fp = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        return fp ? p.getEyePosition(pt).add(dir.scale(1.1)).add(0, -0.42, 0) : p.getEyePosition(pt).add(dir.scale(0.35)).add(0, -0.17, 0);
    }

    // ------------------------------------------------------------ 1ª pessoa: câmera e FOV
    private static float lift(float s) {   // 0..1: a cabeça sobe ao acumular, desce no estalo
        if (s < 0.03F) return 0F;
        if (s < BreathState.PREP) return Mth.clamp((s - 0.03F) / 0.12F, 0F, 1F);
        if (s < BreathState.CHARGE) return 1F;
        return 1F - Mth.clamp((s - BreathState.CHARGE) / 0.10F, 0F, 1F);
    }
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float s = BreathState.elapsed(mc.player.getId());
        if (s < 0F) return;
        e.setPitch(e.getPitch() - 3F * lift(s));
        if (s >= BreathState.BLOW && s <= BreathState.BLOW_END + 0.2F) {
            double t = (mc.level.getGameTime() + e.getPartialTick()) * 2.9;
            float k = s < BreathState.BLOW + 0.25F ? 0.8F : 0.12F;                                       // soco forte no início do sopro, depois treme
            e.setPitch(e.getPitch() + (float) (k * 0.9 * (Math.sin(t) + 0.5 * Math.sin(t * 2.3 + 1.0))));
            e.setYaw(e.getYaw() + (float) (k * 0.6 * Math.sin(t * 1.3 + 2.0)));
            e.setPitch(e.getPitch() - 0.4F * pulse(s));                                                 // cada pulso de fogo dá um tranco na câmera
            e.setRoll(e.getRoll() + (float) (k * 0.5 * Math.sin(t * 1.7 + 0.5)));
        }
    }
    /** 0..1 em cada um dos 5 pulsos de fogo (a cada 0,3 s a partir do início do sopro = pulsos de dano do servidor). */
    private static float pulse(float s) {
        if (s < BreathState.BLOW - .05F || s > BreathState.BLOW_END + .1F) return 0F;
        float p = 0F; for (int i = 0; i < 5; i++) { float d = (s - (BreathState.BLOW + i * 0.3F)) / .09F; p += (float) Math.exp(-d * d); }
        return Math.min(1F, p);
    }
    public static void onFov(ViewportEvent.ComputeFov e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float s = BreathState.elapsed(mc.player.getId());
        if (s < 0F) return;
        float zoom = Mth.clamp((s - 0.05F) / 0.18F, 0F, 1F) * Mth.clamp((BreathState.BLOW - s) / 0.2F, 0F, 1F);
        float punch = s >= BreathState.BLOW ? 6F * (float) Math.exp(-(s - BreathState.BLOW) * 6F) : 0F;
        e.setFOV(e.getFOV() - 4.0 * zoom + punch + 0.5 * pulse(s));
    }

    // ------------------------------------------------------------ ARMADURA DE ESCAMAS
    private static final float FACE_AT = 1.35F;   // momento da EXPLOSÃO do peito (animação nova)
    private static void scales(Minecraft mc, AbstractClientPlayer p, float s) {
        int id = p.getId();
        float total = ScaleState.total(id);
        Vec3 f = p.position();
        RandomSource r = mc.level.random;
        Customization.Data d = RaceLayer.dataOf(p);
        int col = d == null ? 0xFFB5382C : d.skin();
        Vector3f c = new Vector3f((col >> 16 & 255) / 255F, (col >> 8 & 255) / 255F, (col & 255) / 255F);
        int st = SSTAGE.getOrDefault(id, -1);
        if (st < 0) { st = 0; if (s < 0.5F) mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.8F, false); }   // começou (não toca para quem só passou a ver)
        int want = s >= total ? 3 : s >= ScaleState.GROW_LEN ? 2 : s >= FACE_AT ? 1 : 0;
        while (st < want) {
            st++;
            switch (st) {
                case 1 -> {                                                                                                                                       // EXPLOSÃO: anel de partículas saindo do peito
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.9F, 1.2F, false);
                    mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 0.25F, 1.7F, false);
                    for (int i = 0; i < 36; i++) {
                        double ang = r.nextDouble() * Math.PI * 2, sp = 0.10 + r.nextDouble() * 0.14;
                        mc.level.addParticle(new DustParticleOptions(c, 0.9F), f.x, f.y + 1.2, f.z, Math.cos(ang) * sp, 0.02 + r.nextDouble() * 0.06, Math.sin(ang) * sp);
                    }
                }
                case 2 -> mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.6F, 1.6F, false);                         // armadura completa
                default -> mc.level.playLocalSound(f.x, f.y, f.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F, false);                  // recolhendo
            }
        }
        SSTAGE.put(id, st);
        if (s >= ScaleState.GROW_LEN && s < total) return;                                                // armadura formada: sem faíscas
        if (!tickGate(mc, id + 1_000_000)) return;
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD, rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);                  // vetor "direita" do corpo
        boolean retract = s >= total;
        float t = retract ? 1F - Mth.clamp((s - total) / ScaleState.RETRACT_LEN, 0F, 1F) : Mth.clamp((s - 0.75F) / 0.8F, 0F, 1F);   // 0..1: do cotovelo para as pontas (0,75-1,55 s; ao recolher, ao contrário)
        double h = 1.0 + (r.nextDouble() * 2 - 1) * 0.42 * t;                                                // faíscas nascem no cotovelo e se espalham para ombro e mão (igual à textura)
        for (int side = -1; side <= 1; side += 2)
            mc.level.addParticle(new DustParticleOptions(c, 0.6F), p.getX() + rx * 0.37 * side + (r.nextDouble() - 0.5) * 0.2, p.getY() + h, p.getZ() + rz * 0.37 * side + (r.nextDouble() - 0.5) * 0.2, 0, 0.02, 0);
        if (s >= FACE_AT && !retract && r.nextInt(2) == 0) mc.level.addParticle(new DustParticleOptions(c, 0.5F), p.getX() + (r.nextDouble() - 0.5) * 0.7, p.getY() + 1.65 + (r.nextDouble() - 0.5) * 0.2, p.getZ() + (r.nextDouble() - 0.5) * 0.7, 0, 0.01, 0);
    }

    private DragonFxRenderer() {}
}
