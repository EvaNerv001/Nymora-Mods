package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * RASTRO DE GOSMA do Slime (cliente, só visual): por onde o Slime passa no chão ficam manchas 2D de gosma (textures/misc/slime_trail.png),
 * giradas e de tamanhos variados, que somem aos poucos. Cada cliente desenha o rastro de todos os Slimes que vê.
 */
public final class SlimeTrail {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/slime_trail.png");
    private static final int LIFE = 160, FADE = 50, MAX = 300;   // 8 s na tela, os últimos 2,5 s sumindo
    private static final double STEP = 0.8;                       // distância entre manchas (blocos)
    // textura 32x32 desenhada em 2 blocos = 16 px por bloco, a MESMA densidade de pixels do modelo do slime; a mancha em si (~24 px) = largura da base do slime (~1,5 bloco)
    private static final float SIZE = 2.0F;
    private record Mark(double x, double y, double z, float rot, float size, long born) {}
    private static final ArrayDeque<Mark> MARKS = new ArrayDeque<>();
    private static final Map<Integer, Vec3> LAST = etherealms.races.client.render.EntityMaps.track(new HashMap<>());

    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) { MARKS.clear(); LAST.clear(); return; }
        if (mc.isPaused()) return;
        long now = mc.level.getGameTime();
        while (!MARKS.isEmpty() && (now - MARKS.peekFirst().born() > LIFE || MARKS.peekFirst().born() > now)) MARKS.pollFirst();
        for (Player p : mc.level.players()) {
            if (!(p instanceof net.minecraft.client.player.AbstractClientPlayer cp) || !RaceLayer.shape(cp, "slime") || p.isSpectator() || p.isInvisible()) { LAST.remove(p.getId()); continue; }
            if (!p.onGround() || p.isInWater() || p.isPassenger()) continue;
            Vec3 at = p.position(), last = LAST.get(p.getId());
            if (last != null && last.distanceToSqr(at) < STEP * STEP) continue;
            BlockPos below = BlockPos.containing(at.x, at.y - 0.05, at.z);
            if (!mc.level.getBlockState(below).isFaceSturdy(mc.level, below, net.minecraft.core.Direction.UP)) continue;
            LAST.put(p.getId(), at);
            var r = mc.level.random;
            MARKS.addLast(new Mark(at.x + (r.nextDouble() - 0.5) * 0.2, at.y, at.z + (r.nextDouble() - 0.5) * 0.2, r.nextInt(4) * 90F, SIZE * (0.94F + r.nextFloat() * 0.1F), now));
            if (MARKS.size() > MAX) MARKS.pollFirst();
        }
        LAST.keySet().removeIf(id -> mc.level.getEntity(id) == null);
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || MARKS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bs.getBuffer(RenderType.entityTranslucent(TEX));
        int i = 0;
        for (Mark m : MARKS) {
            float age = t - m.born();
            float a = age < 4F ? age / 4F : Mth.clamp((LIFE - age) / FADE, 0F, 1F);
            if (a <= 0F) continue;
            float grow = Mth.clamp(age / 6F, 0F, 1F);                                   // espalha ao cair no chão
            float h = m.size() * (0.8F + 0.2F * grow) / 2F;
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(m.x(), m.y() + 0.1, m.z()));
            ps.pushPose();
            ps.translate(m.x() - cam.x, m.y() - cam.y + 0.012 + (i++ % 7) * 0.0006, m.z() - cam.z);   // logo acima do chão (desnível mínimo: sem brigar com a mancha vizinha)
            ps.mulPose(Axis.YP.rotationDegrees(m.rot()));
            var pose = ps.last();
            int alpha = (int) (a * 255F);
            vertex(vc, pose, -h, -h, 0F, 0F, alpha, light);
            vertex(vc, pose, -h, h, 0F, 1F, alpha, light);
            vertex(vc, pose, h, h, 1F, 1F, alpha, light);
            vertex(vc, pose, h, -h, 1F, 0F, alpha, light);
            ps.popPose();
        }
        bs.endBatch(RenderType.entityTranslucent(TEX));
    }
    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float z, float u, float v, int alpha, int light) {
        vc.addVertex(pose, x, 0F, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0F, 1F, 0F);
    }
    private SlimeTrail() {}
}
