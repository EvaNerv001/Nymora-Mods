package etherealms.races.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * RETRATO FIXO do personagem: uma foto (PNG com fundo transparente) tirada na tela de criação, de frente, exatamente como o boneco aparece no menu de raça
 * (skin do jogador + orelhas/rabo, ou o modelo da raça). Fica em {config}/../etherealms_races/portraits/{uuid}.png (+ .txt com a escala) e é o que o Cartão de ID desenha.
 * A foto é sempre local (cada jogador só tem a própria); sem foto, quem chama (Economia) desenha o jogador normal.
 * Truque do fundo transparente: captura o quadro ANTES e DEPOIS de desenhar o boneco e guarda só os pixels que mudaram.
 */
public final class Portrait {
    private static final Logger LOGGER = LogUtils.getLogger();
    private record Tex(ResourceLocation loc, int w, int h, float pxPerBlock, float feetOff, long stamp) {}
    private static final Map<UUID, Tex> CACHE = new HashMap<>();

    private static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().resolve("etherealms_races").resolve("portraits"); }

    /** Foto do quadro atual (chame DEPOIS de g.flush no mesmo quadro). */
    public static NativeImage grab(GuiGraphics g) { g.flush(); return Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget()); }

    /**
     * Chamado logo depois de desenhar o boneco. box = área do avatar (px da GUI), ps = px por bloco usado, cy = centro vertical do boneco (px da GUI).
     * Compara com o quadro de antes, recorta o boneco e salva.
     */
    public static void finish(GuiGraphics g, NativeImage before, int[] box, float ps, float cy, UUID id) {
        try (NativeImage after = grab(g); before) {
            double gs = Minecraft.getInstance().getWindow().getGuiScale();
            int W = after.getWidth(), H = after.getHeight();
            int x0 = Math.max(0, (int) (box[0] * gs)), y0 = Math.max(0, (int) (box[1] * gs)), x1 = Math.min(W, (int) (box[2] * gs)), y1 = Math.min(H, (int) (box[3] * gs));
            int minX = x1, minY = y1, maxX = x0 - 1, maxY = y0 - 1;
            boolean[][] ch = new boolean[x1 - x0][y1 - y0];
            for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
                int a = after.getPixelRGBA(x, y), b = before.getPixelRGBA(x, y);
                if (diff(a, b) > 18) { ch[x - x0][y - y0] = true; minX = Math.min(minX, x); minY = Math.min(minY, y); maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); }
            }
            if (maxX < minX || maxY < minY) { LOGGER.warn("[etherealms_races] retrato: nada desenhado na área do avatar"); return; }
            int w = maxX - minX + 1, h = maxY - minY + 1;
            try (NativeImage out = new NativeImage(NativeImage.Format.RGBA, w, h, true)) {
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                    int gx = minX + x - x0, gy = minY + y - y0;
                    out.setPixelRGBA(x, y, ch[gx][gy] ? (after.getPixelRGBA(minX + x, minY + y) | 0xFF000000) : 0);   // ABGR: alfa 255 onde o boneco mudou o quadro, 0 no resto
                }
                Files.createDirectories(dir());
                out.writeToFile(dir().resolve(id + ".png"));
            }
            float pxb = (float) (ps * gs), feetFb = (float) ((cy + 0.9F * ps) * gs), feetOff = (maxY + 1 - feetFb) / pxb;   // quanto a imagem passa dos pés (sombra/orelhas = negativo/positivo)
            Files.writeString(dir().resolve(id + ".txt"), pxb + "," + feetOff);
            CACHE.remove(id);
            LOGGER.info("[etherealms_races] retrato salvo: {}x{}", w, h);
        } catch (Throwable t) { LOGGER.warn("[etherealms_races] retrato não salvo", t); }
    }
    private static int diff(int a, int b) { return Math.abs((a & 255) - (b & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) + Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)); }

    /**
     * Desenha o retrato salvo (usado pelo Cartão de ID, mod Economia, por reflexão). cx/cy = centro do retrato, scale = pixels por bloco do cartão
     * (o cartão passa ps*0,9375). Devolve false se esse jogador não tem foto.
     */
    public static boolean draw(GuiGraphics g, float cx, float cy, float scale, UUID id) {
        try {
            Tex t = tex(id);
            if (t == null) return false;
            float ppb = scale / 0.9375F, blocksW = t.w / t.pxPerBlock, blocksH = t.h / t.pxPerBlock;
            float dw = blocksW * ppb, dh = blocksH * ppb, feetY = cy + 0.9F * ppb;
            float bottom = feetY + t.feetOff * ppb;
            g.pose().pushPose();
            g.pose().translate(cx - dw / 2F, bottom - dh, 0F);
            g.pose().scale(dw / t.w, dh / t.h, 1F);
            g.blit(t.loc, 0, 0, 0, 0F, 0F, t.w, t.h, t.w, t.h);
            g.pose().popPose();
            return true;
        } catch (Throwable e) { return false; }
    }
    private static Tex tex(UUID id) throws Exception {
        Path png = dir().resolve(id + ".png"), meta = dir().resolve(id + ".txt");
        if (!Files.isRegularFile(png) || !Files.isRegularFile(meta)) return null;
        long stamp = Files.getLastModifiedTime(png).toMillis();
        Tex t = CACHE.get(id);
        if (t != null && t.stamp == stamp) return t;
        Minecraft mc = Minecraft.getInstance();
        if (t != null) mc.getTextureManager().release(t.loc);
        try (InputStream in = Files.newInputStream(png)) {
            NativeImage img = NativeImage.read(in);
            String[] m = Files.readString(meta).trim().split(",");
            DynamicTexture dt = new DynamicTexture(img);
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("etherealms_races", "portrait/" + id.toString().replace("-", ""));
            mc.getTextureManager().register(loc, dt);
            dt.setFilter(true, false);                                                // reduz/amplia suave: o retrato muda de tamanho conforme o cartão
            t = new Tex(loc, img.getWidth(), img.getHeight(), Float.parseFloat(m[0]), Float.parseFloat(m[1]), stamp);
            CACHE.put(id, t); return t;
        }
    }
    private Portrait() {}
}
