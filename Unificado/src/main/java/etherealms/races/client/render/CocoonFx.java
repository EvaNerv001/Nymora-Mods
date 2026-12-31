package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * CASULO FEÉRICO da Fada (X): uma FLOR DE LÓTUS mágica em volta do alvo (referência: folha "Casulo Feérico", 10 quadros).
 * - 3 camadas de pétalas pixeladas (8 de fora, 8 do meio, 6 de dentro): base verde-água, meio rosa, ponta magenta, nervura clara;
 *   6 folhas verde-esmeralda no chão. Pétalas OPACAS (cutout): ninguém vê a pessoa através, de nenhum ângulo.
 * - FORMAÇÃO (~0,45 s): faíscas aos pés; as pétalas crescem da base e fecham, de fora para dentro, cada uma com um atrasinho.
 * - PROTEÇÃO: botão fechado e parado no chão, luz que pulsa devagar, poucas partículas delicadas.
 * - DESABROCHAR (~1,2 s): as pontas se separam primeiro; as de fora abrem antes e as de dentro acompanham com atrasos;
 *   pétalas pixeladas se soltam, um brilho suave acompanha; a lótus abre por inteiro, revelando a pessoa em pé, e some.
 * A flor fica FIXA onde nasceu. Efeitos, trava (não anda/pula/ataca/usa habilidade) e colisão são do servidor.
 */
public final class CocoonFx {
    private static final ResourceLocation PETAL = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/lotus_petal.png");
    private static final ResourceLocation LEAF = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/lotus_leaf.png");
    private static final ResourceLocation SOFT = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/soft_glow.png");
    private static final int FORM = 9, BLOOM = 20, PETAL_T = 16, FADE = 9;   // ticks: formação, início do desabrochar antes do fim, duração por pétala, sumir
    private static final Map<Integer, long[]> LIVE = new HashMap<>();   // id -> {tick inicial, duração, estado do desabrochar (0, 1 = começou, 2 = abriu)}
    private static final Map<Integer, Vec3> ANCHOR = new HashMap<>();   // onde a flor nasceu (fica fixa)
    private static final ResourceLocation FALL = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/glitter_px.png");
    /** purpurina pixelada: x,y,z, vx,vy,vz, cor, fase, vida (ticks), tamanho */
    private static final float[][] GLIT = {{1F, .55F, .85F}, {.85F, .6F, 1F}, {1F, .9F, .55F}, {.6F, 1F, .9F}, {1F, 1F, 1F}, {1F, .4F, .7F}};
    private static final java.util.ArrayList<float[]> FALLING = new java.util.ArrayList<>();
    private static Vec3 fallOrigin = Vec3.ZERO;
    private static long lastTick;
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1F, .45F, .75F), 1.1F);
    private static final DustParticleOptions MINT = new DustParticleOptions(new Vector3f(.55F, 1F, .85F), .9F);

    // camadas: {quantas, giro, raio da base, comprimento (x altura), meia-largura máx., fechada: inclinação, curva | aberta: inclinação, curva | tom, curva², ponta p/ fora}
    // Lótus de verdade: camadas em ALTURAS diferentes (as de fora mais baixas e abertas), pontas para CIMA, cada pétala separada.
    private static final float[][] LAYER = {
        //  n  giro         r0    comp   larg   fechada        aberta         tom   pw    ponta p/ fora (fechada, aberta)
        {5, 0F,          .64F, .95F,  .64F,  .70F, -.855F,  1.35F, -.40F, .88F, 1.5F, .405F, .30F},   // de fora: baixas, pontas abertas
        {5, Mth.PI / 5,  .54F, 1.12F, .60F,  .438F, -1.025F, .90F,  -.50F, .96F, 1.9F, .185F, .15F},   // do meio
        {6, Mth.PI / 6,  .45F, 1.30F, .50F,  .205F, -1.15F,  .45F,  -.50F, 1.05F, 3.0F, 0F,   0F},    // de dentro: topo um pouco aberto, pontas sem se cruzar
    };

    public static void on(int id, int ticks) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        LIVE.put(id, new long[]{mc.level.getGameTime(), ticks, 0});
        ANCHOR.remove(id);
        Entity e = mc.level.getEntity(id);
        if (e != null) {                                                                 // faíscas feéricas aos pés
            var r = mc.level.random; Vec3 p = e.position();
            for (int i = 0, n = FxQuality.count(16); i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = .2 + r.nextDouble() * .7;
                mc.level.addParticle(ParticleTypes.END_ROD, p.x + Math.cos(a) * d, p.y + .05, p.z + Math.sin(a) * d, 0, .03 + r.nextDouble() * .04, 0);
            }
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.CHERRY_LEAVES_PLACE, SoundSource.PLAYERS, 1F, 1.3F, false);
        }
    }

    /** 0..1: quanto a pessoa está "recolhida" lá dentro (as asas da Fada dobram junto). */
    public static float fold(int id, float pt) {
        long[] s = LIVE.get(id); Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.level == null) return 0F;
        float age = mc.level.getGameTime() - s[0] + pt, dur = s[1], b = dur - BLOOM;
        return ease(Mth.clamp(age / FORM, 0F, 1F)) * (1F - Mth.clamp((age - b - 4F) / 10F, 0F, 1F));
    }
    /** Pose lá dentro: em pé, braços colados ao corpo, cabeça um pouco baixa (nada atravessa as pétalas). */
    public static void pose(net.minecraft.world.entity.player.Player p, net.minecraft.client.model.PlayerModel<?> m) {
        float w = fold(p.getId(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        if (w <= 0F) return;
        m.head.xRot = Mth.lerp(w, m.head.xRot, .25F); m.head.yRot = Mth.lerp(w, m.head.yRot, 0F);
        m.body.xRot = Mth.lerp(w, m.body.xRot, 0F); m.body.yRot = Mth.lerp(w, m.body.yRot, 0F);
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, -.08F); m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, 0F); m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, -.07F);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, -.08F); m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, 0F); m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, .07F);
        m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, 0F); m.rightLeg.yRot = 0F; m.rightLeg.zRot = Mth.lerp(w, m.rightLeg.zRot, .03F);
        m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, 0F); m.leftLeg.yRot = 0F; m.leftLeg.zRot = Mth.lerp(w, m.leftLeg.zRot, -.03F);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || (LIVE.isEmpty() && FALLING.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) { LIVE.clear(); ANCHOR.clear(); FALLING.clear(); return; }
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        long now = mc.level.getGameTime(); boolean tick = now != lastTick; lastTick = now;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        org.joml.Quaternionf rot = e.getCamera().rotation();
        for (var it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next(); long[] s = en.getValue(); int id = en.getKey();
            float age = now - s[0] + pt, dur = s[1], bloomAt = dur - BLOOM;
            final Entity ent = mc.level.getEntity(id);
            if (age > dur + PETAL_T + FADE || (ent == null && !ANCHOR.containsKey(id))) { it.remove(); ANCHOR.remove(id); continue; }
            Vec3 pos = ANCHOR.computeIfAbsent(id, k -> ent.position());               // fixa onde nasceu
            float h = ent != null ? Math.max(1.0F, ent.getBbHeight() * 1.2F) : 2.16F;
            float rad = ent != null ? Math.max(.6F, ent.getBbWidth()) / .6F : 1F;
            float fadeK = Mth.clamp((age - (dur + 4F)) / FADE, 0F, 1F), alpha = 1F - fadeK;
            boolean blooming = age >= bloomAt;
            float pulse = .5F + .5F * Mth.sin(age * .16F);
            if (tick) particles(mc, mc.level.random, pos, h, age, bloomAt, dur, s);

            BlockPos bp = BlockPos.containing(pos.x, pos.y + 1, pos.z);
            int sky = mc.level.getBrightness(LightLayer.SKY, bp), blk = mc.level.getBrightness(LightLayer.BLOCK, bp);
            float glow = blooming ? 14F : 9F + 3F * pulse;                              // pulsa devagar enquanto protege; acende ao desabrochar
            int light = LightTexture.pack(Math.max(blk, (int) glow), sky);

            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y - fadeK * .25F, pos.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(11F));
            float sc = 1F - fadeK * .15F; ps.scale(sc, sc, sc);
            PoseStack.Pose pp = ps.last();
            RenderType petalType = alpha < 1F ? RenderType.entityTranslucent(PETAL) : RenderType.entityCutoutNoCull(PETAL);
            RenderType leafType = alpha < 1F ? RenderType.entityTranslucent(LEAF) : RenderType.entityCutoutNoCull(LEAF);
            VertexConsumer lv = bs.getBuffer(leafType);
            float leafG = ease(Mth.clamp(age / 4F, 0F, 1F));
            for (int k = 0; k < 6; k++)                                                  // folhas verde-esmeralda no chão
                petal(lv, pp, k * Mth.TWO_PI / 6 + Mth.PI / 6, .40F * rad, 1.0F * rad * leafG, .34F * rad, 1.42F + .04F * Mth.sin(age * .05F + k), -.18F, 1.3F, 0F, false,
                      .9F, alpha, light, .02F);
            bs.endBatch(leafType);
            VertexConsumer v = bs.getBuffer(petalType);
            for (int L = 0; L < 3; L++) {
                float[] c = LAYER[L]; int n = (int) c[0];
                for (int k = 0; k < n; k++) {
                    float len, phi0, curl, flare;
                    if (!blooming) {                                                     // FORMAÇÃO: cresce da base e fecha (de fora para dentro)
                        float d = L * 1.6F + k * .22F;
                        float g = ease(Mth.clamp((age - d) / 6F, 0F, 1F)), cl = smooth(Mth.clamp((age - d - 1F) / 6F, 0F, 1F));
                        len = .2F + .8F * g;
                        phi0 = Mth.lerp(cl, c[7] + .15F, c[5]) + .02F * Mth.sin(age * .12F + k) * cl;   // fechado: respira de leve
                        curl = Mth.lerp(cl, c[8], c[6]);
                        flare = Mth.lerp(cl, c[12], c[11]);
                    } else {                                                             // DESABROCHAR: pontas primeiro, de fora para dentro
                        float d = L * 3.2F + k * .55F + ((k * 37) % 5) * .25F;
                        float tb = Mth.clamp((age - bloomAt - d) / PETAL_T, 0F, 1F);
                        float eC = smooth(Mth.clamp(tb * 1.5F, 0F, 1F)), eP = smooth(Mth.clamp((tb - .12F) / .88F, 0F, 1F));
                        len = 1F;
                        phi0 = Mth.lerp(eP, c[5], c[7]) + fadeK * .25F;
                        curl = Mth.lerp(eC, c[6], c[8]);
                        flare = Mth.lerp(eC, c[11], c[12]);
                    }
                    float tone = c[9] * (.93F + .07F * (((k * 53 + L * 17) % 7) / 6F));          // cada pétala um tom um pouco diferente
                    voxPetal(v, pp, k * Mth.TWO_PI / n + c[1], c[2] * rad, h * c[3] * len, phi0, curl, c[10], flare, tone, alpha, light);
                }
            }
            bs.endBatch(petalType);
            ps.popPose();

            // brilho feérico suave: discreto enquanto protege, mais forte acompanhando o desabrochar
            float bl = blooming ? Mth.sin(Mth.clamp((age - bloomAt) / (BLOOM + 6F), 0F, 1F) * Mth.PI) : .12F + .08F * pulse;
            if (bl * alpha > .02F && FxQuality.near(cam, pos.x, pos.y, pos.z, 48)) {
                VertexConsumer g = bs.getBuffer(RenderType.eyes(SOFT));
                float b = bl * alpha * .55F;
                billboard(g, ps, rot, pos.x - cam.x, pos.y + h * .45F - cam.y, pos.z - cam.z, 1.3F * rad + (blooming ? .5F : 0F), age * .01F, b, b * .55F, b * .8F);
                bs.endBatch(RenderType.eyes(SOFT));
            }

            if (FxQuality.near(cam, pos.x, pos.y, pos.z, 40)) {                          // poucas luzinhas subindo (nada de anéis)
                VertexConsumer st = bs.getBuffer(STARS);
                int motes = FxQuality.count(blooming ? 14 : 7);
                for (int k = 0; k < motes; k++) {
                    float u = (age * .018F + k / (float) motes) % 1F, a2 = k * 2.4F + age * .02F, rr = (.75F + .3F * Mth.sin(k * 1.3F)) * rad;
                    float b = alpha * Mth.sin(u * Mth.PI) * .75F;
                    billboard(st, ps, rot, pos.x + Mth.cos(a2) * rr - cam.x, pos.y + u * (h + .4F) - cam.y, pos.z + Mth.sin(a2) * rr - cam.z, .05F,
                              k, b, b * (k % 2 == 0 ? .55F : .95F), b * (k % 2 == 0 ? .8F : .75F));
                }
                bs.endBatch(STARS);
            }
        }
        drawFalling(mc, ps, bs, cam, pt, tick);
    }

    /** Pétalas pixeladas caindo: balançam de um lado pro outro e giram, como folha de cerejeira, e somem no chão. */
    private static void spawnFall(Vec3 pos, float x, float y, float z, net.minecraft.util.RandomSource r) {
        if (FALLING.size() > 160) return;
        float a = r.nextFloat() * Mth.TWO_PI;
        FALLING.add(new float[]{(float) (x - pos.x), (float) (y - pos.y), (float) (z - pos.z), Mth.cos(a) * .03F, .03F + r.nextFloat() * .03F, Mth.sin(a) * .03F,
            r.nextInt(GLIT.length), r.nextFloat() * Mth.TWO_PI, 40 + r.nextInt(30), .05F + r.nextFloat() * .05F});
        fallOrigin = pos;
    }
    private static void drawFalling(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource bs, Vec3 cam, float pt, boolean tick) {
        if (FALLING.isEmpty()) return;
        if (tick) for (var it = FALLING.iterator(); it.hasNext(); ) {
            float[] p = it.next();
            p[0] += p[3]; p[1] += p[4]; p[2] += p[5];
            p[3] = p[3] * .94F + Mth.sin(p[7]) * .006F; p[5] = p[5] * .94F + Mth.cos(p[7]) * .006F;   // balança
            p[4] = Math.max(-.03F, p[4] * .9F - .004F);                                                // cai devagar, flutuando
            p[7] += .35F;
            if (p[1] < .05F) { p[1] = .05F; p[3] *= .5F; p[5] *= .5F; }
            if (--p[8] <= 0) it.remove();
        }
        Vec3 o = fallOrigin;
        RenderType rt = RenderType.entityCutoutNoCull(FALL);
        VertexConsumer v = bs.getBuffer(rt);
        org.joml.Quaternionf rot = mc.gameRenderer.getMainCamera().rotation();
        for (float[] p : FALLING) {
            float tw = .55F + .45F * Mth.sin(p[7]);                                                   // pisca
            float sz = p[9] * Math.min(1F, p[8] / 8F) * (.7F + .3F * tw);
            float[] c = GLIT[(int) p[6]];
            ps.pushPose();
            ps.translate(o.x + p[0] - cam.x, o.y + p[1] - cam.y, o.z + p[2] - cam.z);
            ps.mulPose(rot);
            PoseStack.Pose q = ps.last();
            float br = .7F + .3F * tw;
            v.addVertex(q, -sz, -sz, 0).setColor(c[0] * br, c[1] * br, c[2] * br, 1F).setUv(0F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(q, 0F, 1F, 0F);
            v.addVertex(q, sz, -sz, 0).setColor(c[0] * br, c[1] * br, c[2] * br, 1F).setUv(1F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(q, 0F, 1F, 0F);
            v.addVertex(q, sz, sz, 0).setColor(c[0] * br, c[1] * br, c[2] * br, 1F).setUv(1F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(q, 0F, 1F, 0F);
            v.addVertex(q, -sz, sz, 0).setColor(c[0] * br, c[1] * br, c[2] * br, 1F).setUv(0F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(q, 0F, 1F, 0F);
            ps.popPose();
        }
        bs.endBatch(rt);
    }

    private static void particles(Minecraft mc, net.minecraft.util.RandomSource r, Vec3 pos, float h, float age, float bloomAt, float dur, long[] s) {
        var l = mc.level;
        if (age < bloomAt) {                                                             // protegendo: brilho curativo discreto
            if (age > FORM && r.nextInt(7) == 0) {
                double a = r.nextDouble() * Math.PI * 2;
                l.addParticle(ParticleTypes.END_ROD, pos.x + Math.cos(a) * .9, pos.y + .3 + r.nextDouble() * h * .8, pos.z + Math.sin(a) * .9, 0, .01, 0);
            }
            return;
        }
        if (s[2] == 0) {                                                                 // começou a desabrochar
            s[2] = 1;
            l.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.CHERRY_LEAVES_BREAK, SoundSource.PLAYERS, .9F, 1.25F, false);
            l.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.6F, false);
        }
        float tb = (age - bloomAt) / (BLOOM + 6F);
        if (tb < 1F) {                                                                   // pétalas pixeladas se soltando das pontas
            for (int i = 0, n = FxQuality.count(6); i < n; i++) {                    // purpurina mágica soltando das pontas
                double a = r.nextDouble() * Math.PI * 2, d = .6 + tb * 1.2 + r.nextDouble() * .3;
                double y = pos.y + h * (.95 - tb * .6) + r.nextDouble() * .2;
                spawnFall(pos, (float) (pos.x + Math.cos(a) * d), (float) y, (float) (pos.z + Math.sin(a) * d), r);
            }
            if (r.nextInt(3) == 0) l.addParticle(ParticleTypes.END_ROD, pos.x + r.nextGaussian() * .5, pos.y + .5 + r.nextDouble() * h * .6, pos.z + r.nextGaussian() * .5, 0, .015, 0);
        }
        if (age >= dur + 4F && s[2] == 1) {                                              // abriu por inteiro: últimas faíscas
            s[2] = 2;
            for (int i = 0, n = FxQuality.count(12); i < n; i++)
                l.addParticle(ParticleTypes.END_ROD, pos.x + r.nextGaussian() * .6, pos.y + .2 + r.nextDouble() * h, pos.z + r.nextGaussian() * .6, 0, .02, 0);
        }
    }

    /** Uma PÉTALA (ou folha): dobradiça no chão (ângulo a, a r0 do centro), comprimento L, meia-largura w.
     *  phi0 = inclinação na base (0 = em pé, + = para fora); curl = quanto curva para DENTRO ao subir (curva² = onde a curva pega);
     *  flare = a pontinha que vira para fora (como na lótus de verdade).
     *  shaped: a largura segue o formato de pétala de lótus (estreita na base, larga no meio, ponta fina); a textura cobre a pétala toda.
     *  Corte transversal em 5 pontos (concha arredondada): as bordas viram para dentro, o meio estufa — volume de verdade. */
    private static final int ROWS = 16, COLS = 4;
    private static final float[] PREV = new float[(COLS + 1) * 3], CUR = new float[(COLS + 1) * 3];
    private static float prof(float s) {
        return s < .55F ? .35F + .65F * Mth.sin(Mth.HALF_PI * s / .55F) : (float) Math.pow(Math.max(0F, 1F - (s - .55F) / .45F), 1.6);
    }
    private static void petal(VertexConsumer v, PoseStack.Pose p, float a, float r0, float L, float w, float phi0, float curl, float pw,
                              float flare, boolean shaped, float tone, float alpha, int light, float lift) {
        if (alpha <= .01F || L <= .01F) return;
        float rx = Mth.sin(a), rz = -Mth.cos(a), tx = Mth.cos(a), tz = Mth.sin(a);     // radial (para fora) e tangente
        float ds = L / ROWS, out = r0, y = lift;
        for (int i = 0; i <= ROWS; i++) {
            float sN = i / (float) ROWS, fl = Math.max(0F, (sN - .7F) / .3F);
            float phi = phi0 + curl * (float) Math.pow(sN, pw) + flare * fl * fl;
            if (i > 0) { out += Mth.sin(phi) * ds; y += Mth.cos(phi) * ds; }
            float ww = shaped ? w * prof(sN) : w, cup = ww * (shaped ? .45F : .38F);
            for (int j = 0; j <= COLS; j++) {
                float x = j / (float) COLS * 2F - 1F, off = out - cup * x * x;
                CUR[j * 3] = rx * off + tx * x * ww; CUR[j * 3 + 1] = y; CUR[j * 3 + 2] = rz * off + tz * x * ww;
            }
            if (i > 0) {
                float shade = (.74F + .26F * Mth.clamp(Mth.sin(phi) + .45F, 0F, 1F)) * tone;   // sombra em degraus (estilo bloco)
                float v0 = 1F - (i - 1) / (float) ROWS, v1 = 1F - sN;
                for (int j = 0; j < COLS; j++)
                    quad(v, p, PREV, CUR, j * 3, j * 3 + 3, j / (float) COLS, (j + 1) / (float) COLS, v0, v1, shade, alpha, light);
            }
            System.arraycopy(CUR, 0, PREV, 0, CUR.length);
        }
    }
    /** PÉTALA DE PIXEL (como item do Minecraft): desenho 15x28 com espessura, dobrado em 4 segmentos retos.
     *  Frente e verso = 1 quad por segmento (recorte pela textura); laterais = 1 quadradinho por pixel da borda. */
    private static final int PW = 15, PH = 28, SEG = 4, SROWS = PH / SEG;
    private static final boolean[] MASK = new boolean[PW * PH];
    static {
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            float t = 1F - (y + .5F) / PH;
            float half = t < .58F ? 2.6F + (PW / 2F - 2.6F) * Mth.sin(Mth.HALF_PI * t / .58F) : (PW / 2F) * (float) Math.pow(Math.max(0F, 1F - (t - .58F) / .42F), 1.1);
            MASK[y * PW + x] = Math.abs(x + .5F - PW / 2F) <= half + .15F;
        }
    }
    private static boolean px(int x, int y) { return x >= 0 && x < PW && y >= 0 && y < PH && MASK[y * PW + x]; }
    private static final float THICK = .045F, TWIST = .16F;
    private static void voxPetal(VertexConsumer v, PoseStack.Pose p, float a, float r0, float L, float phi0, float curl, float pw,
                                 float flare, float tone, float alpha, int light) {
        if (alpha <= .01F || L <= .01F) return;
        float rx = Mth.sin(a), rz = -Mth.cos(a), ps = L / PH, th = THICK * .5F;
        // "cata-vento": a borda direita fica um pouco pra fora, então cada pétala encaixa POR CIMA da vizinha (não se atravessam)
        float tx = Mth.cos(a) + rx * TWIST, tz = Mth.sin(a) + rz * TWIST, tl = Mth.sqrt(tx * tx + tz * tz); tx /= tl; tz /= tl;
        float bx = rx * r0, by = 0F, bz = rz * r0;
        for (int sg = 0; sg < SEG; sg++) {
            float s = (sg + .5F) / SEG, fl = Math.max(0F, (s - .6F) / .4F);
            float phi = phi0 + curl * (float) Math.pow(s, pw) + flare * fl * fl;
            float sp = Mth.sin(phi), cp = Mth.cos(phi);
            float ux = rx * sp, uy = cp, uz = rz * sp, nx = rx * cp, ny = -sp, nz = rz * cp;   // subir na pétala / normal p/ fora
            float sh = Math.min(1F, (.78F + .22F * Mth.clamp(sp + .5F, 0F, 1F)) * tone), sb = sh * .85F, se = sh * .7F;
            int yBase = PH - 1 - sg * SROWS;
            float v0 = (yBase + 1F) / PH, v1 = (yBase + 1F - SROWS) / PH, xl = -PW / 2F * ps, xr = PW / 2F * ps, ltop = SROWS * ps;
            // frente e verso do segmento (a textura recorta o formato em pixels)
            face(v, p, bx, by, bz, tx, tz, ux, uy, uz, nx, ny, nz, xl, xr, 0F, ltop, th, 0F, 1F, v0, v1, sh, alpha, light, false);
            face(v, p, bx, by, bz, tx, tz, ux, uy, uz, nx, ny, nz, xl, xr, 0F, ltop, -th, 0F, 1F, v0, v1, sb, alpha, light, true);
            // laterais: degrauzinhos de pixel com espessura
            for (int k = 0; k < SROWS; k++) {
                int y = yBase - k; float l0 = k * ps, l1 = (k + 1) * ps, tv = (y + .5F) / PH;
                for (int x = 0; x < PW; x++) {
                    if (!px(x, y)) continue;
                    float x0 = (x - PW / 2F) * ps, x1 = x0 + ps, tu = (x + .5F) / PW;
                    if (!px(x - 1, y)) side(v, p, bx, by, bz, tx, tz, ux, uy, uz, nx, ny, nz, x0, l0, x0, l1, th, tu, tv, se, alpha, light);
                    if (!px(x + 1, y)) side(v, p, bx, by, bz, tx, tz, ux, uy, uz, nx, ny, nz, x1, l1, x1, l0, th, tu, tv, se, alpha, light);
                    if (!px(x, y - 1)) side(v, p, bx, by, bz, tx, tz, ux, uy, uz, nx, ny, nz, x1, l1, x0, l1, th, tu, tv, se, alpha, light);
                }
            }
            bx += ux * ltop; by += uy * ltop; bz += uz * ltop;
        }
    }
    private static void face(VertexConsumer v, PoseStack.Pose p, float bx, float by, float bz, float tx, float tz, float ux, float uy, float uz,
                             float nx, float ny, float nz, float x0, float x1, float l0, float l1, float z, float u0, float u1, float v0, float v1,
                             float c, float a, int light, boolean back) {
        float ox = bx + nx * z, oy = by + ny * z, oz = bz + nz * z;
        float[][] q = {{x0, l0, u0, v0}, {x1, l0, u1, v0}, {x1, l1, u1, v1}, {x0, l1, u0, v1}};
        for (int i = 0; i < 4; i++) { float[] e = q[back ? 3 - i : i];
            vtx(v, p, ox + tx * e[0] + ux * e[1], oy + uy * e[1], oz + tz * e[0] + uz * e[1], e[2], e[3], Math.min(1F, c), a, light); }
    }
    private static void side(VertexConsumer v, PoseStack.Pose p, float bx, float by, float bz, float tx, float tz, float ux, float uy, float uz,
                             float nx, float ny, float nz, float xa, float la, float xb, float lb, float th, float tu, float tv, float c, float a, int light) {
        float ax = bx + tx * xa + ux * la, ay = by + uy * la, az = bz + tz * xa + uz * la;
        float cx = bx + tx * xb + ux * lb, cy = by + uy * lb, cz = bz + tz * xb + uz * lb;
        float cc = Math.min(1F, c);
        vtx(v, p, ax + nx * th, ay + ny * th, az + nz * th, tu, tv, cc, a, light);
        vtx(v, p, cx + nx * th, cy + ny * th, cz + nz * th, tu, tv, cc, a, light);
        vtx(v, p, cx - nx * th, cy - ny * th, cz - nz * th, tu, tv, cc, a, light);
        vtx(v, p, ax - nx * th, ay - ny * th, az - nz * th, tu, tv, cc, a, light);
    }
    private static void quad(VertexConsumer v, PoseStack.Pose p, float[] a, float[] b, int i0, int i1, float u0, float u1, float v0, float v1, float sh, float al, int light) {
        float c = Math.min(1F, sh);
        vtx(v, p, a[i0], a[i0 + 1], a[i0 + 2], u0, v0, c, al, light);
        vtx(v, p, a[i1], a[i1 + 1], a[i1 + 2], u1, v0, c, al, light);
        vtx(v, p, b[i1], b[i1 + 1], b[i1 + 2], u1, v1, c, al, light);
        vtx(v, p, b[i0], b[i0 + 1], b[i0 + 2], u0, v1, c, al, light);
    }
    private static void vtx(VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float t, float c, float a, int light) {
        v.addVertex(p, x, y, z).setColor(c, c, c, a).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
    }

    private static void billboard(VertexConsumer v, PoseStack ps, org.joml.Quaternionf rot, double x, double y, double z, float s, float spin, float r, float g, float b) {
        ps.pushPose(); ps.translate(x, y, z); ps.mulPose(rot); ps.mulPose(Axis.ZP.rotation(spin));
        PoseStack.Pose p = ps.last();
        float[][] q = {{-s, -s, 0, 1}, {s, -s, 1, 1}, {s, s, 1, 0}, {-s, s, 0, 0}};
        for (float[] c : q) v.addVertex(p, c[0], c[1], 0).setColor(r, g, b, 1F).setUv(c[2], c[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0F, 1F, 0F);
        ps.popPose();
    }
    private static final ResourceLocation SPARK = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/sparkle.png");
    private static final RenderType STARS = RenderType.create("etherealms_cocoon_stars", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
        com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
            .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_EYES_SHADER)
            .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(SPARK, true, false))
            .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.ADDITIVE_TRANSPARENCY)
            .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
            .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));
    private static float ease(float x) { float y = 1F - x; return 1F - y * y * y; }
    private static float smooth(float x) { return -(Mth.cos(Mth.PI * x) - 1F) * .5F; }          // entra e sai devagar (orgânico)
    private CocoonFx() {}
}
