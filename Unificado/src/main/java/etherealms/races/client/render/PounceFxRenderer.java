package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.PounceState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Corte do bote do felino (3 marcas de garra em pixel art, 16 quadros) desenhado NO MUNDO, SOBRE A SUPERFÍCIE do inimigo atingido.
 * Regras: só existe com acerto confirmado (alvo >= 0, existe e está vivo); nunca à frente do jogador sem alvo; some sozinho se o alvo morrer/sumir.
 * A pose de avanço e as garras (RaceLayer) NÃO dependem disto e continuam mesmo quando o bote erra.
 * Folha: assets/etherealms_races/textures/effect/pounce_slash.png (512x512 = 4 colunas x 4 linhas, quadros de 128x128).
 */
public final class PounceFxRenderer {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/effect/pounce_slash.png");
    private static final int COLS = 4, ROWS = 4;           // 16 quadros (4x4), cada um 128x128 na folha de 512x512

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(TEX);
        boolean any = false;
        for (AbstractClientPlayer p : mc.level.players()) {
            float s = PounceState.elapsed(p.getId());
            cues(mc, p, s, pt);
            if (s < PounceState.SLASH_AT) continue;                            // o X só aparece quando as garras cruzam
            for (int tid : new java.util.ArrayList<>(PounceState.targets(p.getId()))) {   // um corte em CADA inimigo atingido (lista vazia = errou: nenhum corte)
                Entity tg = mc.level.getEntity(tid);
                if (!(tg instanceof LivingEntity le) || !le.isAlive()) { PounceState.removeTarget(p.getId(), tid); continue; }   // alvo morreu/sumiu: remove o efeito dele
                draw(e.getPoseStack(), bs.getBuffer(rt), p, tg, s, pt, cam, false);            // corte 1 (direita)
                if (s >= CUT2) draw(e.getPoseStack(), bs.getBuffer(rt), p, tg, PounceState.SLASH_AT + (s - CUT2) * ((PounceState.LEN - PounceState.SLASH_AT) / (PounceState.LEN - CUT2)), pt, cam, true);   // corte 2 (esquerda, espelhado) => X
                any = true;
            }
        }
        if (any) bs.endBatch(rt);
    }

    private static void draw(PoseStack ps, VertexConsumer vc, AbstractClientPlayer p, Entity tg, float s, float pt, Vec3 cam, boolean mirror) {
        Vec3 tp = tg.getPosition(pt), from = p.getPosition(pt);
        float h = tg.getBbHeight(), w = tg.getBbWidth();
        // n = direção HORIZONTAL do alvo para quem atacou (o corte "olha" para o atacante)
        double dx = from.x - tp.x, dz = from.z - tp.z, len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-3) { Vec3 lv = p.getViewVector(pt); dx = -lv.x; dz = -lv.z; len = Math.sqrt(dx * dx + dz * dz); if (len < 1e-3) { dx = 0; dz = 1; len = 1; } }
        dx /= len; dz /= len;
        // superfície: a caixa de colisão é quadrada (w x w), então do centro até a face voltada ao atacante = (w/2) / max(|nx|,|nz|); mais uma folga contra z-fighting e para não afundar no modelo
        double surface = (w * 0.5) / Math.max(Math.abs(dx), Math.abs(dz));
        double off = surface + 0.10 + 0.05 * w;
        Vec3 c = tp.add(dx * off, h * 0.58, dz * off);                        // centrado na região atingida (peito); acompanha o alvo todo quadro
        // base do quadro: vista do atacante (olhando para -n) o "direita" é (dz,0,-dx); o "cima" é o do mundo (o corte nunca fica deitado)
        float rx = (float) dz, rz = (float) -dx, nx = (float) dx, nz = (float) dz;
        float roll = 0F;                                                       // o X fica reto (sem balanço) para ler como um X   // leve balanço, parece golpe de verdade
        float cr = Mth.cos(roll), sr = Mth.sin(roll);
        float rX = rx * cr, rY = sr, rZ = rz * cr;                            // direita girada em torno de n
        float uX = -rx * sr, uY = cr, uZ = -rz * sr;                          // cima girado em torno de n
        float grow = 0.90F + 0.10F * ease(Mth.clamp((s - PounceState.SLASH_AT) / 0.30F, 0F, 1F));
        float half = Mth.clamp(0.36F * h + 0.12F * w, 0.35F, 1.8F) * grow;   // proporcional ao inimigo
        int fr = PounceState.frame(s);
        float du = 1F / COLS, dv = 1F / ROWS, u0 = (fr % COLS) * du, v0 = (fr / COLS) * dv;
        float in = Mth.clamp((s - PounceState.SLASH_AT) / 0.04F, 0F, 1F), out = Mth.clamp((PounceState.LEN - s) / 0.06F, 0F, 1F);
        int a = (int) (255 * in * out);
        ps.pushPose();
        ps.translate(c.x - cam.x + (mirror ? dx * 0.03 : 0), c.y - cam.y, c.z - cam.z + (mirror ? dz * 0.03 : 0));
        PoseStack.Pose pose = ps.last();
        float[][] k = {{-1, 1, 0, 0}, {1, 1, 1, 0}, {1, -1, 1, 1}, {-1, -1, 0, 1}};   // canto (x, y) e UV (u, v) dentro do quadro
        for (float[] v : k) {                                                          // UM quadrilátero só (sem camada dupla coplanar = sem z-fighting)
            float x = v[0] * half, y = v[1] * half;
            vc.addVertex(pose, rX * x + uX * y, rY * x + uY * y, rZ * x + uZ * y)
                .setColor(255, 255, 255, a).setUv(u0 + (mirror ? 1F - v[2] : v[2]) * du, v0 + v[3] * dv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, nx, 0F, nz);
        }
        ps.popPose();
    }
    private static final float CUT1 = 0.20F, CUT2 = 0.32F;      // instantes de contato (iguais ao PounceMotion)
    private static final java.util.Map<Integer, Integer> STAGE = etherealms.races.client.render.EntityMaps.track(new java.util.HashMap<>());
    /** Sons e partículas de rasgo exatamente nos dois cortes (1 vez cada), para todos os jogadores. */
    private static void cues(Minecraft mc, AbstractClientPlayer p, float s, float pt) {
        if (s < 0F) { STAGE.remove(p.getId()); return; }
        int st = STAGE.getOrDefault(p.getId(), 0);
        int want = s >= CUT2 ? 2 : s >= CUT1 ? 1 : 0;
        while (st < want) {
            st++;
            Vec3 look = p.getViewVector(pt), c = p.getEyePosition(pt).add(look.scale(1.2)).add(0, -0.4, 0);
            mc.level.playLocalSound(c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, st == 1 ? 1.25F : 1.45F, false);
            mc.level.playLocalSound(c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, st == 1 ? 1.1F : 1.3F, false);
            double sx = st == 1 ? 0.5 : -0.5;                                    // o rastro varre na diagonal de cada corte
            for (int i = 0; i < 8; i++) mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.CRIT, c.x - look.z * sx * (i / 4.0 - 1), c.y + 0.5 - i * 0.14, c.z + look.x * sx * (i / 4.0 - 1), look.x * 0.2, -0.05, look.z * 0.2);
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, c.x, c.y + 0.2, c.z, 0, 0, 0);
        }
        STAGE.put(p.getId(), st);
    }
    private static float ease(float t) { float x = 1F - t; return 1F - x * x * x; }
    private PounceFxRenderer() {}
}
