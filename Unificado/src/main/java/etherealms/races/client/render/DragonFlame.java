package etherealms.races.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.BreathState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * FOGO 2D do Draconato: sprites de chama pixel-art (textura gerada aqui, 4 quadros que piscam) sempre virados para a câmera e ESTICADOS na direção do fluxo,
 * saindo da boca em jato até BreathState.RANGE blocos (para antes se bater numa parede, igual ao dano do servidor). Cor por idade: branco-amarelo -> laranja -> vermelho -> fumaça.
 */
public final class DragonFlame {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "dragon_flame");
    private static final int F = 6, S = 32;   // quadros 0-3 = chama (piscam) | 4 = faísca | 5 = fumaça
    private static final float LIFE = 0.8F;
    private static boolean ready;
    private static final class Puff { double x, y, z; float vx, vy, vz, age, life, size, g; int seed, type; }   // type: 0 = núcleo quente, 1 = corpo da chama, 2 = faísca, 3 = fumaça
    private static final List<Puff> LIST = new ArrayList<>();
    private static long last;

    private static float noise(int x, int y, int s) { long h = x * 73856093L ^ y * 19349663L ^ s * 83492791L; h = (h ^ (h >>> 13)) * 0x5bd1e995L; return ((h ^ (h >>> 15)) & 0xFFFF) / 65535F; }
    private static void init() {
        NativeImage img = new NativeImage(S * F, S, true);
        for (int f = 0; f < F; f++) for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            float u = (x - 15.5F) / 15.5F, t = (15.5F - y) / 15.5F;
            if (f == 4) { float dd = Math.abs(u) + Math.abs(t); if (dd < .34F) img.setPixelRGBA(f * S + x, y, 0xFFFFFFFF); else if (dd < .5F && (Math.abs(u) < .12F || Math.abs(t) < .12F)) img.setPixelRGBA(f * S + x, y, 0xFFFFFFFF); continue; }   // faísca: cruz brilhante
            if (f == 5) { float rr = (float) Math.hypot(u, t) * (1F + .5F * (noise(x / 2, y / 2, 91) - .5F)); if (rr < .9F) { int g = 150 + (int) (90 * (1F - rr)); img.setPixelRGBA(f * S + x, y, ((rr < .7F ? 220 : 120) << 24) | (g << 16) | (g << 8) | g); } continue; }   // fumaça: bola irregular
            u += .20F * (float) Math.sin(t * 5.5F + f * 1.9F) * (t > -.3F ? (t + .3F) : 0F);                // a chama lambe para os lados (cada quadro com uma forma)                         // t > 0 = para onde a chama aponta (topo do sprite)
            float wob = 1F + .45F * (noise(x / 3, y / 3, f * 7 + 1) - .5F) + .25F * (noise(x, y, f * 5 + 2) - .5F);
            float dh = (float) Math.hypot(u, t + .35F) / .55F;
            float dt = t > -.35F ? Math.abs(u) / (.55F * (1F - (t + .35F) / 1.35F)) : 99F;
            float r = Math.min(dh, dt) * wob;
            if (r >= 1F) continue;
            float heat = 1F - r; int R, G, B;
            if (heat > .62F) { R = 255; G = 250; B = 190; } else if (heat > .40F) { R = 255; G = 205; B = 70; }
            else if (heat > .20F) { R = 255; G = 120; B = 20; } else { R = 205; G = 38; B = 12; }       // faixas de cor = visual pixel-art
            int a = r < .88F ? 255 : 150;
            img.setPixelRGBA(f * S + x, y, (a << 24) | (B << 16) | (G << 8) | R);
        }
        Minecraft.getInstance().getTextureManager().register(TEX, new DynamicTexture(img));
        ready = true;
    }

    /** Solta n sprites na boca m, na direção d. Chamar 1x por tick de jogo durante o sopro. */
    public static void emit(Minecraft mc, AbstractClientPlayer p, Vec3 m, Vec3 d, int n) {
        RandomSource r = mc.level.random;
        Vec3 eye = p.getEyePosition();
        var hit = mc.level.clip(new ClipContext(eye, eye.add(d.scale(BreathState.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        float len = hit.getType() == HitResult.Type.MISS ? BreathState.RANGE : (float) Math.max(1.0, hit.getLocation().distanceTo(m));
        Vec3 a = Math.abs(d.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), s = d.cross(a).normalize(), u = d.cross(s).normalize();
        for (int i = 0; i < n && LIST.size() < 420; i++) {
            Puff q = new Puff(); boolean core = i % 3 == 0; float sp = len / LIFE * (core ? 1.1F + .15F * r.nextFloat() : .8F + .4F * r.nextFloat());
            double ang = r.nextDouble() * Math.PI * 2, spread = (core ? .03 + .04 * r.nextFloat() : .06 + .19 * r.nextFloat()) * sp * Math.sqrt(r.nextDouble()) * 1.6;
            q.x = m.x + (r.nextDouble() - .5) * .12; q.y = m.y + (r.nextDouble() - .5) * .12; q.z = m.z + (r.nextDouble() - .5) * .12;
            q.vx = (float) (d.x * sp + (s.x * Math.cos(ang) + u.x * Math.sin(ang)) * spread);
            q.vy = (float) (d.y * sp + (s.y * Math.cos(ang) + u.y * Math.sin(ang)) * spread);
            q.vz = (float) (d.z * sp + (s.z * Math.cos(ang) + u.z * Math.sin(ang)) * spread);
            q.type = core ? 0 : 1; q.life = Math.min(LIFE * (core ? .6F : .85F + .3F * r.nextFloat()), len / Math.max(sp, .1F)); q.size = (core ? .75F : 1.40F) + .85F * r.nextFloat(); q.seed = r.nextInt(4);
            LIST.add(q);
        }
        for (int i = 0; i < 2 && LIST.size() < 420; i++) {                                                                   // faíscas: voam junto e caem com a gravidade
            Puff q = new Puff(); float sp = len / LIFE * (.5F + .4F * r.nextFloat());
            q.x = m.x; q.y = m.y; q.z = m.z; q.type = 2; q.g = -7F; q.life = .5F + .5F * r.nextFloat(); q.size = .5F + .5F * r.nextFloat();
            q.vx = (float) (d.x * sp + (r.nextDouble() - .5) * 3); q.vy = (float) (d.y * sp + r.nextDouble() * 2.5); q.vz = (float) (d.z * sp + (r.nextDouble() - .5) * 3);
            LIST.add(q);
        }
        if (LIST.size() < 420 && r.nextInt(2) == 0) {                                                                        // fumaça no fim do jato, subindo
            Puff q = new Puff(); double k = len * (.55 + .45 * r.nextDouble());
            q.x = m.x + d.x * k; q.y = m.y + d.y * k; q.z = m.z + d.z * k; q.type = 3; q.vx = (float) (d.x * 1.5); q.vy = 1.3F + r.nextFloat(); q.vz = (float) (d.z * 1.5); q.life = 1.1F + .4F * r.nextFloat(); q.size = 1.2F + r.nextFloat();
            LIST.add(q);
        }
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof net.minecraft.world.phys.BlockHitResult bh) {   // bateu numa parede/chão: o fogo se espalha
            Vec3 nrm = new Vec3(bh.getDirection().getStepX(), bh.getDirection().getStepY(), bh.getDirection().getStepZ()), at = hit.getLocation().add(nrm.scale(.1));
            for (int i = 0; i < 5 && LIST.size() < 420; i++) {
                Puff q = new Puff(); q.type = 1; q.x = at.x; q.y = at.y; q.z = at.z; q.life = .45F + .25F * r.nextFloat(); q.size = 1F + .5F * r.nextFloat(); q.seed = r.nextInt(4);
                q.vx = (float) (nrm.x * 2.5 + (r.nextDouble() - .5) * 4); q.vy = (float) (nrm.y * 2.5 + (r.nextDouble() - .5) * 4 + .8); q.vz = (float) (nrm.z * 2.5 + (r.nextDouble() - .5) * 4);
                LIST.add(q);
            }
        }
    }

    public static void render(Minecraft mc, Camera cam, PoseStack ps) {
        long now = System.nanoTime(); float dt = last == 0 ? 0F : Mth.clamp((now - last) / 1e9F, 0F, .05F); last = now;
        if (LIST.isEmpty()) return;
        if (!ready) init();
        Vec3 c = cam.getPosition(); Vector3f right = new Vector3f(cam.getLeftVector()).negate(), up = cam.getUpVector();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucentEmissive(TEX);
        VertexConsumer vc = bs.getBuffer(rt); Matrix4f mat = ps.last().pose();
        for (int i = LIST.size() - 1; i >= 0; i--) {
            Puff q = LIST.get(i); q.age += dt;
            if (q.age >= q.life) { LIST.remove(i); continue; }
            // FÍSICA: turbulência, calor que sobe e colisão com blocos (a chama bate, desliza no chão/parede e sobe pelas quinas; faíscas quicam)
            float tb = 4.2F * dt; q.vx += Mth.sin(q.age * 11F + q.seed * 1.7F) * tb; q.vz += Mth.cos(q.age * 9F + q.seed * 2.3F) * tb;
            float vy = q.vy + (q.type == 2 ? q.g * q.age : 1.4F * q.age); q.vy = q.type == 2 ? q.vy : q.vy;
            double nx = q.x + q.vx * dt, ny = q.y + vy * dt, nz = q.z + q.vz * dt;
            if (q.type != 3) {
                if (solid(mc, nx, q.y, q.z)) { q.vx *= q.type == 2 ? -.4F : -.15F; nx = q.x; q.vy += 1.5F; }
                if (solid(mc, q.x, q.y, nz)) { q.vz *= q.type == 2 ? -.4F : -.15F; nz = q.z; q.vy += 1.5F; }
                if (solid(mc, nx, ny, nz)) {
                    if (vy < 0F) { q.vy = q.type == 2 ? -vy * .45F : 0F; q.vx *= .8F; q.vz *= .8F; if (q.type == 2) q.g *= 1F; }       // chão: desliza espalhando
                    else q.vy = -.2F;                                                                                                  // teto
                    ny = q.y;
                }
            }
            q.x = nx; q.y = ny; q.z = nz;
            float f = q.age / q.life;
            float ax = q.vx * right.x + q.vy * right.y + q.vz * right.z, ay = q.vx * up.x + q.vy * up.y + q.vz * up.z, l = (float) Math.hypot(ax, ay);
            if (l < 1e-4F) { ax = 0F; ay = 1F; } else { ax /= l; ay /= l; }
            float flick = 1F + .12F * Mth.sin(q.age * 40F + q.seed * 2F);
            float w = Mth.lerp((float) Math.pow(f, .6), .22F, 1.0F) * q.size * .55F * flick, h = w * (q.type == 0 ? 1.35F : 1.15F - .25F * f);
            if (q.type == 2) { w = q.size * .11F * (1F - f * .6F); h = w; }
            if (q.type == 3) { w = Mth.lerp(f, .35F, 1.1F) * q.size * .5F; h = w; }             // cresce e alarga; a chama estica no fluxo
            float rx = right.x * ay - up.x * ax, ry = right.y * ay - up.y * ax, rz = right.z * ay - up.z * ax;                // eixo lateral do sprite
            float ux = right.x * ax + up.x * ay, uy = right.y * ax + up.y * ay, uz = right.z * ax + up.z * ay;              // eixo do fluxo
            int R = 255, G = 255, B = 255, A = 255;
            if (f > .3F) { float k = Mth.clamp((f - .3F) / .35F, 0F, 1F); G = (int) Mth.lerp(k, 235, 105); B = (int) Mth.lerp(k, 180, 25); }
            if (f > .65F) { float k = Mth.clamp((f - .65F) / .2F, 0F, 1F); R = (int) Mth.lerp(k, 255, 80); G = (int) Mth.lerp(k, 150, 60); B = (int) Mth.lerp(k, 70, 58); }   // esfria em fumaça
            A = (int) (255 * (f < .08F ? f / .08F : f > .7F ? (1F - f) / .3F * .75F : 1F));
            if (q.type == 0) { if (f < .6F) { G = 255; B = 235 - (int) (f * 60F); } }                                   // núcleo branco-amarelo
            if (q.type == 2) { R = 255; G = (int) Mth.lerp(f, 240, 110); B = (int) Mth.lerp(f, 150, 20); A = (int) (255 * (1F - f * f)); }
            if (q.type == 3) { R = 70; G = 62; B = 60; A = (int) (255 * (f < .2F ? f / .2F * .45F : (1F - f) * .56F)); }
            int fr = q.type == 2 ? 4 : q.type == 3 ? 5 : ((int) (q.age * 16F) + q.seed) % 4; float u0 = fr / (float) F, u1 = (fr + 1) / (float) F;
            if (mc.options.getCameraType().isFirstPerson() && c.distanceToSqr(q.x, q.y, q.z) < 2.25) continue;
            float px = (float) (q.x - c.x), py = (float) (q.y - c.y), pz = (float) (q.z - c.z);
            quad(vc, mat, px - rx * w + ux * h, py - ry * w + uy * h, pz - rz * w + uz * h, u0, 0F, R, G, B, A);
            quad(vc, mat, px + rx * w + ux * h, py + ry * w + uy * h, pz + rz * w + uz * h, u1, 0F, R, G, B, A);
            quad(vc, mat, px + rx * w - ux * h, py + ry * w - uy * h, pz + rz * w - uz * h, u1, 1F, R, G, B, A);
            quad(vc, mat, px - rx * w - ux * h, py - ry * w - uy * h, pz - rz * w - uz * h, u0, 1F, R, G, B, A);
        }
        bs.endBatch(rt);
    }
    private static boolean solid(Minecraft mc, double x, double y, double z) {
        var bp = net.minecraft.core.BlockPos.containing(x, y, z); var st = mc.level.getBlockState(bp);
        return !st.isAir() && !st.getCollisionShape(mc.level, bp).isEmpty();
    }
    private static void quad(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int r, int g, int b, int a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0F, 1F, 0F);
    }
    private DragonFlame() {}
}
