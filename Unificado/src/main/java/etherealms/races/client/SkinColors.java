package etherealms.races.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;

/** Skin ORIGINAL do jogador (sem nenhuma mudança de raça) e os pixels dela, para a GOTA da personalização de cor (RealmCreateScreen). */
public final class SkinColors {
    private static ResourceLocation cachedTex; private static int[] cachedPx; private static boolean failed;

    /** Textura da skin que o jogador realmente usa (SkinManager: não passa pelo gancho de skin das raças). */
    public static ResourceLocation texture() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        return mc.getSkinManager().getInsecureSkin(mc.player.getGameProfile()).texture();
    }
    /** 64x64 pixels em ARGB (linha a linha), ou null se não deu para ler. */
    public static int[] pixels() {
        ResourceLocation tex = texture();
        if (tex == null || failed) return null;
        if (tex.equals(cachedTex) && cachedPx != null) return cachedPx;
        try {
            AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
            try (NativeImage img = new NativeImage(64, 64, false)) {
                RenderSystem.bindTexture(t.getId());
                img.downloadTexture(0, false);                                           // pixels vindos da GPU
                int[] px = new int[64 * 64];
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                    int p = img.getPixelRGBA(x, y);                                      // ABGR -> ARGB
                    px[y * 64 + x] = (p & 0xFF000000) | (p & 255) << 16 | (p >> 8 & 255) << 8 | (p >> 16 & 255);
                }
                cachedTex = tex; return cachedPx = px;
            }
        } catch (RuntimeException ex) { failed = true; return null; }
    }
    private SkinColors() {}
}
