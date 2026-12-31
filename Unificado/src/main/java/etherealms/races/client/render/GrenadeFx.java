package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * GRANADA DE REDSTONE (Z do Humano), lado do cliente:
 *  - a granada 3D (modelos_bbmodel/human/granada_fx.bbmodel, F3+T relê) voando girando, depois grudada piscando no pavio de 1 s;
 *  - a explosão: Photon (fx/humano/granada_explosao.fx: clarão, faíscas, raios, brasas) + CelestialVfx.redstoneBlast (cúpula, anel, fumaça, pó);
 * Posição vem do servidor a cada tick (GrenadeFxPacket).
 */
public final class GrenadeFx {
    private GrenadeFx() {}
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);
    private static final float SCALE = 0.65F / 16F;   // granada pequena (~0,4 bloco de altura)

    private static final class G { Vec3 prev, cur; boolean resting; float fuse; long seen, restAt = -1; float spinX, spinY; }
    private static final Map<Integer, G> ALL = new HashMap<>();

    public static void packet(int id, Vec3 pos, int phase, float r) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long t = mc.level.getGameTime();
        switch (phase) {
            case 0, 1 -> {
                G g = ALL.get(id);
                if (g == null) { g = new G(); g.prev = g.cur = pos; g.spinX = mc.level.random.nextFloat() * 360F; g.spinY = mc.level.random.nextFloat() * 360F; ALL.put(id, g); }
                g.prev = g.cur; g.cur = pos; g.seen = t;
                if (phase == 1 && !g.resting) { g.resting = true; g.restAt = t; g.prev = pos; }
                g.fuse = phase == 1 ? r : 0F;
            }
            case 2 -> { ALL.remove(id); boom(mc, pos, r); }
            default -> ALL.remove(id);
        }
    }

    private static void boom(Minecraft mc, Vec3 c, float r) {
        boolean photon = PhotonFx.playAt(mc.level, "humano/granada_explosao", c, r / 4F);
        CelestialVfx.redstoneBlast(c, r, photon);
    }

    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.isEmpty()) return;
        if (mc.level == null) { ALL.clear(); return; }
        if (mc.isPaused()) return;
        long t = mc.level.getGameTime();
        ALL.values().removeIf(g -> t - g.seen > 40);                                   // servidor parou de mandar (saiu de perto)
        for (G g : ALL.values()) {
            if (!g.resting) continue;
            long a = t - g.restAt;
            int every = a < 10 ? 5 : a < 16 ? 3 : 2;                                    // mesmo ritmo do clique do servidor
            if (a % every == 0) CelestialVfx.grenadeBlink(g.cur, g.fuse);
        }
    }

    private static boolean blinkOn(G g, long t) {
        if (!g.resting) return false;
        long a = t - g.restAt; int every = a < 10 ? 5 : a < 16 ? 3 : 2;
        return a % every == 0;
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BbModel m = RaceModels.namedModel("human", "granada_fx");
        ResourceLocation tex = m == null ? null : RaceModels.namedTex("human", "granada_fx");
        if (tex == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        long t = mc.level.getGameTime();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityCutoutNoCull(tex);
        for (G g : ALL.values()) {
            Vec3 p = g.resting ? g.cur : g.prev.lerp(g.cur, pt);
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            float time = t + pt;
            if (g.resting) {                                                            // parada: treme um pouco no fim do pavio
                float shake = g.fuse > .6F ? (g.fuse - .6F) * .06F : 0F;
                ps.translate(Mth.sin(time * 3.1F) * shake, 0, Mth.cos(time * 2.7F) * shake);
                ps.mulPose(Axis.YP.rotationDegrees(g.spinY));
            } else {
                ps.mulPose(Axis.YP.rotationDegrees(g.spinY + time * 25F));
                ps.mulPose(Axis.XP.rotationDegrees(g.spinX + time * 40F));
            }
            float s = SCALE * (g.resting ? 1F + g.fuse * .15F : 1F);                    // incha um pouco antes de estourar
            ps.scale(-s, s, s);
            int light = blinkOn(g, t) ? 0xF000F0 : LevelRenderer.getLightColor(mc.level, BlockPos.containing(p));
            m.render(ps, bs.getBuffer(rt), light, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.idle(0));
            ps.popPose();
        }
        bs.endBatch(rt);
    }

    public static void clear() { ALL.clear(); }
}
