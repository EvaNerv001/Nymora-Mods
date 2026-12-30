package etherealms.races.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** A Nagá usa os canais skin e horn da personalização já sincronizada. */
public final class NagaColors {
    public static final int BACK = 0xff307d57, BELLY = 0xffede2b7;
    private static final LinkedHashMap<UUID, Slot> CACHE = new LinkedHashMap<>(16, .75f, true);

    private static final class Slot {
        final ResourceLocation id;
        final DynamicTexture texture;
        int back, belly;
        Slot(UUID player, NativeImage source) {
            id = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "naga/" + player);
            texture = new DynamicTexture(source.getWidth(), source.getHeight(), false);
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }
    }

    static ResourceLocation texture(UUID player, Customization.Data d, BbModel model) {
        // Estilo 0 identifica fichas antigas que ainda não escolheram as duas cores.
        if (d.style() == 0 || (d.skin() == BACK && d.horn() == BELLY)) return RaceModels.tex("naga");
        var src = model.image;
        Slot slot = CACHE.get(player);
        if (slot == null) {
            if (CACHE.size() >= 64) Minecraft.getInstance().getTextureManager().release(CACHE.pollFirstEntry().getValue().id);
            slot = new Slot(player, src);
            CACHE.put(player, slot);
        }
        if (slot.back != d.skin() || slot.belly != d.horn()) {
            var out = slot.texture.getPixels();
            if (out == null) return RaceModels.tex("naga");
            for (int y=0; y<src.getHeight(); y++) for (int x=0; x<src.getWidth(); x++) {
                // naga_escamas.png: faixa ventral U=[22,34) em 64 unidades de UV.
                boolean ventral = x*64 >= 22*src.getWidth() && x*64 < 34*src.getWidth();
                int c = src.getPixelRGBA(x,y);
                out.setPixelRGBA(x,y, tint(c, ventral ? d.horn() : d.skin(), ventral));
            }
            slot.texture.upload();
            slot.back = d.skin();
            slot.belly = d.horn();
        }
        return slot.id;
    }

    // NativeImage é ABGR. Mantém luminosidade relativa, relevos claros e filetes dourados.
    static int tint(int pixel, int color, boolean ventral) {
        int reference = ventral ? BELLY : BACK;
        int r = pixel & 255, g = pixel >>> 8 & 255, b = pixel >>> 16 & 255;
        if (color == reference || pixel >>> 24 == 0 || (!ventral && r > g && g > b)) return pixel;
        int value = 3*r + 6*g + b;
        int mid = 3*(reference >>> 16 & 255) + 6*(reference >>> 8 & 255) + (reference & 255);
        int out = pixel & 0xff000000;
        for (int s=0; s<=16; s+=8) {
            int c = color >>> (16-s) & 255;
            int v = value <= mid ? c*value/mid : c+(255-c)*(value-mid)/(2550-mid);
            out |= v << s;
        }
        return out;
    }

    static void clear() {
        var tm = Minecraft.getInstance().getTextureManager();
        CACHE.values().forEach(s -> tm.release(s.id));
        CACHE.clear();
    }
    private NagaColors() {}
}