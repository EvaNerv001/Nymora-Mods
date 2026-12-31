package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.CloudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * NUVEM DE FADA (Pó de Fada, Z) — NUVEM VOLUMÉTRICA, ~4 blocos de altura:
 * - feita de muitas camadas MACIAS e translúcidas (fumaça fofa) espalhadas por todo o volume, que se somam: borda difusa, miolo denso;
 * - sombreado de volume: em cima claro (rosa-claro), embaixo e no miolo mais escuro (lilás); usa a luz do mundo (escurece à noite);
 * - as camadas giram e flutuam devagar (a nuvem "respira"); nasce se juntando, no fim se espalha, sobe e some;
 * - por fora esconde quem está dentro; DENTRO ela vira só uma névoa leve (as camadas perto da câmera somem) e dá para ver fora;
 * - purpurina em volta.
 */
public final class CloudFx {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/white.png");
    private static final ResourceLocation STAR = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/sparkle.png");
    private static final int GLIT = 80, RAIN = 40, SPIRAL = 24, LAT = 9, LON = 14;
    private static final float[][] PAL = {{1F, .45F, .75F}, {1F, .62F, .92F}, {.80F, .55F, 1F}, {.58F, .72F, 1F}, {.55F, 1F, .85F}, {1F, .9F, .55F}, {1F, .65F, .5F}, {1F, 1F, 1F}};   // arco-íris pastel de fada: pink, rosa, lilás, azul, menta, dourado, pêssego, branco
    private static final RenderType GLITTER = RenderType.create("etherealms_fae_glitter", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
        com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
            .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_EYES_SHADER)
            .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(STAR, true, false))
            .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.ADDITIVE_TRANSPARENCY)
            .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
            .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));

    /** b: x,y,z,raio,fase por bola | g: x,y,z,fase,cor por estrela | rn: x,z,fase,velocidade,cor por glitter. */
    private record C(Vec3 c, float r, int ticks, long born, float[] b, float[] g, float[] rn) {}
    private static final ResourceLocation SOFT = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/cloud_soft.png");
    private static final List<C> LIVE = new ArrayList<>();

    public static void on(CloudPacket pk) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        RandomSource r = RandomSource.create(Double.doubleToLongBits(pk.x() * 31 + pk.z()) ^ mc.level.getGameTime());
        float R = pk.radius() * .82F;
        float[] b = puffs(r, R);
        float[] g = new float[GLIT * 5];
        for (int i = 0; i < GLIT; i++) {                                                // purpurina em volta (por fora da nuvem)
            float a = r.nextFloat() * Mth.TWO_PI, d = R * (1.05F + .45F * r.nextFloat());
            g[i * 5] = Mth.cos(a) * d; g[i * 5 + 1] = .2F + r.nextFloat() * 3.4F; g[i * 5 + 2] = Mth.sin(a) * d * .85F;
            g[i * 5 + 3] = r.nextFloat() * 100F; g[i * 5 + 4] = r.nextInt(PAL.length);
        }
        float[] rn = new float[RAIN * 5];
        for (int i = 0; i < RAIN; i++) {                                                // chuva de glitter embaixo
            float a = r.nextFloat() * Mth.TWO_PI, d = R * .9F * Mth.sqrt(r.nextFloat());
            rn[i * 5] = Mth.cos(a) * d; rn[i * 5 + 1] = Mth.sin(a) * d * .85F; rn[i * 5 + 2] = r.nextFloat();
            rn[i * 5 + 3] = .03F + r.nextFloat() * .03F; rn[i * 5 + 4] = r.nextInt(PAL.length);
        }
        // assenta no chão de verdade: procura a superfície sólida embaixo do centro (até 6 blocos para baixo / 2 para cima)
        var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(new Vec3(pk.x(), pk.y() + 2, pk.z()), new Vec3(pk.x(), pk.y() - 6, pk.z()),
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        double gy = hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getLocation().y : pk.y();
        LIVE.add(new C(new Vec3(pk.x(), gy, pk.z()), R, pk.ticks(), mc.level.getGameTime(), b, g, rn));
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) { LIVE.clear(); return; }
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        long now = mc.level.getGameTime();
        LIVE.removeIf(c -> now - c.born > c.ticks + 16);
        if (LIVE.isEmpty()) return;
        Vec3 cam = e.getCamera().getPosition();
        Quaternionf rot = e.getCamera().rotation();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();

        // 1) corpo: camadas macias viradas para a câmera (o jogo ordena de trás para a frente)
        RenderType soft = RenderType.entityTranslucent(SOFT);
        VertexConsumer v = bs.getBuffer(soft);
        for (C c : LIVE) {
            float age = now - c.born + pt, grow = grow(age), out = out(c, age);
            if (grow * (1F - out) <= 0.01F) continue;
            var bp = net.minecraft.core.BlockPos.containing(c.c.x, c.c.y + 1.5, c.c.z);
            int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, bp), blk = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, bp);
            int light = net.minecraft.client.renderer.LightTexture.pack(Math.max(blk, 6), sky);   // um pouco de brilho mágico próprio
            body(v, ps, rot, cam, c, age, grow, out, light);
        }
        bs.endBatch(soft);

        // 2) PURPURINA: estrelas em volta + chuva de glitter + faíscas subindo em espiral
        VertexConsumer st = bs.getBuffer(GLITTER);
        for (C c : LIVE) {
            float age = now - c.born + pt, grow = grow(age), f = grow * (1F - out(c, age));
            if (f <= 0F) continue;
            float[] g = c.g;
            if (!FxQuality.near(cam, c.c.x, c.c.y, c.c.z, 48)) continue;            // longe: sem purpurina
            int nG = FxQuality.count(GLIT), nR = FxQuality.count(RAIN), nS = FxQuality.count(SPIRAL);
            for (int i = 0; i < nG; i++) {
                float ph = g[i * 5 + 3], tw = Mth.sin(age * .28F + ph);
                if (tw <= 0F) continue;
                float br = tw * tw * f, s = .1F + .22F * tw * tw;
                float[] col = PAL[(int) g[i * 5 + 4]];
                billboard(st, ps, rot, c.c.x + g[i * 5] * (.4F + .6F * grow) - cam.x, c.c.y + g[i * 5 + 1] + Mth.sin(age * .05F + ph) * .15F - cam.y,
                          c.c.z + g[i * 5 + 2] * (.4F + .6F * grow) - cam.z, s, age * .05F + ph, col[0] * br, col[1] * br, col[2] * br);
            }
            float[] rn = c.rn;
            for (int i = 0; i < nR; i++) {
                float fall = (rn[i * 5 + 2] + age * rn[i * 5 + 3]) % 1F, y = .25F - fall * .3F;
                float br = f * (1F - fall) * (.6F + .4F * Mth.sin(age * .5F + i)), s = .06F + .05F * (1F - fall);
                float[] col = PAL[(int) rn[i * 5 + 4]];
                billboard(st, ps, rot, c.c.x + rn[i * 5] - cam.x, c.c.y + y + (1F - fall) * .3F - cam.y, c.c.z + rn[i * 5 + 1] - cam.z, s, i + age * .1F, col[0] * br, col[1] * br, col[2] * br);
            }
            for (int i = 0; i < nS; i++) {                                             // faíscas subindo em espiral em volta da nuvem
                float u = ((age * .012F) + i / (float) SPIRAL) % 1F, a = u * Mth.TWO_PI * 2F + i;
                float rr = c.r * (1.15F - .3F * u), br = f * Mth.sin(u * Mth.PI);
                float[] col = PAL[i % PAL.length];
                billboard(st, ps, rot, c.c.x + Mth.cos(a) * rr - cam.x, c.c.y + .2F + u * 3.6F - cam.y, c.c.z + Mth.sin(a) * rr * .85F - cam.z, .16F, age * .1F + i, col[0] * br, col[1] * br, col[2] * br);
            }
        }
        bs.endBatch(GLITTER);
    }

    private static final int PUFFS = 190;
    private static final float[][] TINT = {{1F, .62F, .86F}, {1F, .55F, .80F}, {.90F, .64F, 1F}, {1F, .72F, .78F}, {1F, .60F, .92F}, {.78F, .74F, 1F}, {1F, .66F, .88F}};
    /** Espalha as camadas por dentro de "bolotas" (base larga e baixa + torre no meio + calombos): {x, y, z, tamanho, fase, sombra}. */
    private static float[] puffs(RandomSource r, float R) {
        float A = Math.min(4.2F, R), B = A * .85F;
        int n = 7; float[] pf = new float[n * 6];
        pf[0] = 0; pf[1] = .3F; pf[2] = 0; pf[3] = A; pf[4] = 1.6F; pf[5] = B;              // base larga
        pf[6] = 0; pf[7] = 2.2F; pf[8] = 0; pf[9] = 1.6F; pf[10] = 1.4F; pf[11] = 1.4F;     // torre do meio (topo perto de 4 blocos)
        for (int i = 2; i < n; i++) {
            float a = r.nextFloat() * Mth.TWO_PI, d = A * (.3F + .35F * r.nextFloat());
            pf[i * 6] = Mth.cos(a) * d; pf[i * 6 + 1] = 1.1F + r.nextFloat() * .8F; pf[i * 6 + 2] = Mth.sin(a) * d * .85F;
            float rr = 1F + r.nextFloat() * .6F; pf[i * 6 + 3] = rr; pf[i * 6 + 4] = rr * .85F; pf[i * 6 + 5] = rr;
        }
        float[] o = new float[PUFFS * 6];
        for (int k = 0; k < PUFFS; k++) {
            int i = k < 30 ? 0 : k < 50 ? 1 : 2 + r.nextInt(n - 2);                         // mais camadas na base e na torre
            float u, w, t, l;
            do { u = r.nextFloat() * 2 - 1; w = r.nextFloat() * 2 - 1; t = r.nextFloat() * 2 - 1; l = u * u + w * w + t * t; } while (l > 1F);
            float y = Math.max(.45F, pf[i * 6 + 1] + w * pf[i * 6 + 4]);                    // base reta: nada abaixo do chão
            float x = pf[i * 6] + u * pf[i * 6 + 3], z = pf[i * 6 + 2] + t * pf[i * 6 + 5];
            float depth = Mth.sqrt(l);                                                      // 0 = miolo, 1 = borda
            o[k * 6] = x; o[k * 6 + 1] = y; o[k * 6 + 2] = z;
            o[k * 6 + 3] = 1.25F + .9F * r.nextFloat() + (1F - depth) * .6F;                // camadas do miolo maiores
            o[k * 6 + 4] = r.nextFloat() * 100F;
            o[k * 6 + 5] = Mth.clamp(.55F + .45F * (y / 3.8F) + .12F * depth, 0F, 1F);      // embaixo/miolo mais escuro, topo claro
        }
        return o;
    }
    private static void body(VertexConsumer v, PoseStack ps, Quaternionf rot, Vec3 cam, C c, float age, float grow, float out, int light) {
        float[] o = c.b; int n = FxQuality.count(PUFFS);
        float spread = (.55F + .45F * grow) * (1F + out * .6F), rise = out * 1.4F, fade = grow * (1F - out);
        for (int k = 0; k < n; k++) {
            float ph = o[k * 6 + 4];
            float x = o[k * 6] * spread + Mth.sin(age * .021F + ph) * .18F, z = o[k * 6 + 2] * spread + Mth.cos(age * .017F + ph) * .18F;
            float y = o[k * 6 + 1] * (.6F + .4F * grow) + rise + Mth.sin(age * .025F + ph * 1.3F) * .1F;
            double wx = c.c.x + x, wy = c.c.y + y, wz = c.c.z + z;
            float size = o[k * 6 + 3] * (.5F + .5F * grow) * (1F + out * .5F) * (1F + .05F * Mth.sin(age * .04F + ph));
            float dx = (float) (wx - cam.x), dy = (float) (wy - cam.y), dz = (float) (wz - cam.z);
            float d = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            float near = Mth.clamp((d - .4F) / (size * 1.1F), 0F, 1F);                         // dentro da nuvem: as camadas encostadas na câmera somem (névoa leve)
            float a = .8F * fade * near;
            if (a <= .01F) continue;
            float sh = o[k * 6 + 5];
            float[] tint = TINT[(k * 7) % TINT.length];                                     // cada camada um tom pastel: rosa, chiclete, lilás, pêssego, azul-bebê
            float shift = .5F + .5F * Mth.sin(age * .06F + ph);                              // as cores "respiram" e trocam devagar (brilho mágico)
            float[] t2 = TINT[(k * 7 + 1) % TINT.length];
            float tr = Mth.lerp(shift * .35F, tint[0], t2[0]), tg = Mth.lerp(shift * .35F, tint[1], t2[1]), tb = Mth.lerp(shift * .35F, tint[2], t2[2]);
            float lift = Mth.lerp(sh, .72F, 1.05F);                                           // embaixo/miolo mais escuro, topo claro
            float r = Math.min(1F, tr * lift), g = Math.min(1F, tg * lift), b = Math.min(1F, tb * lift);
            ps.pushPose();
            ps.translate(dx, dy, dz);
            ps.mulPose(rot);
            ps.mulPose(Axis.ZP.rotation(ph + age * .004F * (k % 2 == 0 ? 1 : -1)));
            PoseStack.Pose p = ps.last(); Matrix4f m = p.pose();
            v.addVertex(m, -size, -size, 0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
            v.addVertex(m, size, -size, 0).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
            v.addVertex(m, size, size, 0).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
            v.addVertex(m, -size, size, 0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
            ps.popPose();
        }
    }
    private static float band(float d, float edge) { float t = Mth.clamp((d - edge) / .08F + .5F, 0F, 1F); return t * t * (3F - 2F * t); }
    private static float grow(float age) { float x = Mth.clamp(age / 12F, 0F, 1F), y = 1F - x; return 1F - y * y * y; }
    private static float out(C c, float age) { return Mth.clamp((age - c.ticks) / 14F, 0F, 1F); }
    private static void billboard(VertexConsumer v, PoseStack ps, Quaternionf rot, double x, double y, double z, float s, float spin, float r, float g, float b) {
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(rot);
        ps.mulPose(Axis.ZP.rotation(spin));
        PoseStack.Pose p = ps.last();
        vtx(v, p, -s, -s, 0, 1, r, g, b); vtx(v, p, s, -s, 1, 1, r, g, b); vtx(v, p, s, s, 1, 0, r, g, b); vtx(v, p, -s, s, 0, 0, r, g, b);
        ps.popPose();
    }
    private static void vtx(VertexConsumer v, PoseStack.Pose p, float x, float y, float u, float t, float r, float g, float b) {
        v.addVertex(p, x, y, 0).setColor(r, g, b, 1F).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0F, 1F, 0F);
    }
    private CloudFx() {}
}
