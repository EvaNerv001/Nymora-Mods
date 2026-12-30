package etherealms.races.client.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Modelo 3D da criatura no centro da roda: imp = a própria entidade; fox = modelo kitsune/phantom_fox_fx (inalterado); fairy = brilho (ela não tem modelo .bbmodel). */
public final class PetPreview {
    private static final Customization.Data DATA = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);
    public static void draw(GuiGraphics g, String kind, Player p, int cx, int cy, int size, int mx, int my) {
        try {
            switch (kind) {
                case "imp" -> {
                    var l = p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(96), e -> e.isAlive() && p.getUUID().equals(e.ownerId()));
                    if (l.isEmpty()) return; UnholySummonEntity i = l.get(0);
                    UnholyRenderers.preview = true;
                    try { InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2, (int) (size * 0.42F / Math.max(1F, i.getScale())), 0.06F, mx, my, i); }
                    finally { UnholyRenderers.preview = false; }
                }
                case "fox" -> {
                    BbModel m = RaceModels.namedModel("kitsune", "phantom_fox_fx"); if (m == null) return;
                    float t = (Minecraft.getInstance().player.tickCount) / 20F + (System.currentTimeMillis() % 50) / 1000F;
                    PoseStack ps = g.pose(); ps.pushPose(); ps.translate(cx, cy + size * 0.30F, 200F);
                    float s = size / 20F; ps.scale(s, -s, s); ps.mulPose(Axis.YP.rotationDegrees(180F + 28F + 18F * Mth.sin(t * 0.7F)));
                    Lighting.setupForEntityInInventory();
                    m.render(ps, g.bufferSource().getBuffer(RenderType.entityTranslucent(RaceModels.namedTex("kitsune", "phantom_fox_fx"))), 0xF000F0, OverlayTexture.NO_OVERLAY, DATA, BbModel.Anim.clip("idle", t, true));
                    g.flush(); Lighting.setupFor3DItems(); ps.popPose();
                }
                default -> {                                                                      // fadinha 3D
                    float t = System.currentTimeMillis() % 100000L / 50F;
                    PoseStack ps = g.pose(); ps.pushPose(); ps.translate(cx, cy + Mth.sin(t * 0.11F) * 3F, 200F);
                    float k = size * 2.4F; ps.scale(k, -k, k); ps.mulPose(Axis.YP.rotationDegrees(18F * Mth.sin(t * 0.035F))); ps.translate(0F, -0.11F, 0F);
                    Lighting.setupForEntityInInventory();
                    ForestAuraRenderer.body(ps, g.bufferSource(), t, 255, 1F, 0F);
                    g.flush(); Lighting.setupFor3DItems(); ps.popPose();
                }
            }
        } catch (Exception ex) { /* só visual */ }
    }
    private PetPreview() {}
}
