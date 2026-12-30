package etherealms.races.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import etherealms.races.EtherealmsRaces;

/**
 * Ajuste automático da skin do jogador ao corpo do anão.
 * Em vez de esticar/achatar, escolhe linhas e colunas inteiras para repetir ou remover
 * (as mais parecidas com a vizinha), preservando bordas: gola, cinto, barra das botas.
 */
final class SkinFit {
    static boolean uses(String race) { return "dwarf".equals(race); }

    /** Skin original de cada jogador (o mixin troca a dele por uma transparente). */
    static final Map<AbstractClientPlayer, PlayerSkin> ORIGINAL = new WeakHashMap<>();
    private static final Map<String, ResourceLocation> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> e) {
            if (size() <= 64) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue());
            return true;
        }
    };
    private static int serial;

    static void clear() {
        CACHE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        CACHE.clear();
    }

    /** Textura do modelo com a skin (ajustada) deste jogador. Em caso de falha devolve a textura do modelo. */
    static ResourceLocation texture(BbModel model, ResourceLocation fallback, AbstractClientPlayer p) {
        PlayerSkin s = ORIGINAL.containsKey(p) ? ORIGINAL.get(p) : p.getSkin();
        boolean slim = s.model() == PlayerSkin.Model.SLIM;
        String key = s.texture() + "|" + slim;
        ResourceLocation have = CACHE.get(key);
        if (have != null) return have;
        try (NativeImage skin = download(s.texture())) {
            if (skin == null) return fallback;
            NativeImage out = new NativeImage(model.image.getWidth(), model.image.getHeight(), true);
            out.copyFrom(model.image);
            out.fillRect(0, 0, 128, 64, 0);
            paint(skin, out, slim);
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/fit_" + serial++);
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(out));
            CACHE.put(key, rl);
            return rl;
        } catch (Exception ex) {
            com.mojang.logging.LogUtils.getLogger().warn("[etherealms_races] ajuste de skin falhou: {}", ex.toString());
            CACHE.put(key, fallback);
            return fallback;
        }
    }

    private static NativeImage download(ResourceLocation id) {
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(id).getId());
        int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (w < 64 || h < 64) return null;
        NativeImage img = new NativeImage(w, h, false);
        img.downloadTexture(0, false);
        return img;
    }

    private static void paint(NativeImage skin, NativeImage out, boolean slim) {
        int a = slim ? 3 : 4;
        // origem u,v | destino u,v (mesma tabela do gerar_anao.py)
        box(skin, out, 0, 0, 0, 0, 8, 8, 8, 8, 8, 8);
        box(skin, out, 32, 0, 32, 0, 8, 8, 8, 8, 8, 8);
        box(skin, out, 16, 16, 0, 16, 8, 12, 4, 11, 10, 6);
        box(skin, out, 16, 32, 34, 16, 8, 12, 4, 11, 10, 6);
        box(skin, out, 40, 16, 0, 32, a, 12, 4, 5, 11, 5);
        box(skin, out, 40, 32, 20, 32, a, 12, 4, 5, 11, 5);
        box(skin, out, 32, 48, 40, 32, a, 12, 4, 5, 11, 5);
        box(skin, out, 48, 48, 60, 32, a, 12, 4, 5, 11, 5);
        box(skin, out, 0, 16, 0, 48, 4, 12, 4, 5, 7, 5);
        box(skin, out, 0, 32, 20, 48, 4, 12, 4, 5, 7, 5);
        box(skin, out, 16, 48, 40, 48, 4, 12, 4, 5, 7, 5);
        box(skin, out, 0, 48, 60, 48, 4, 12, 4, 5, 7, 5);
    }

    /** Uma caixa da skin (w,h,d) redesenhada no tamanho (W,H,D). */
    private static void box(NativeImage s, NativeImage o, int su, int sv, int du, int dv, int w, int h, int d, int W, int H, int D) {
        int k = s.getWidth() / 64;   // skins HD: 1 pixel a cada k
        // as MESMAS linhas valem para as 4 laterais, senão o cinto "quebra" nas quinas
        int[] rows = pick(cost(s, k, su, sv + d, 2 * (w + d), h, false), H);
        int[] front = pick(cost(s, k, su + d, sv + d, w, h, true), W);
        int[] side = pick(cost(s, k, su, sv + d, d, h, true), D);
        face(s, o, k, su, sv + d, du, dv + D, side, rows);
        face(s, o, k, su + d, sv + d, du + D, dv + D, front, rows);
        face(s, o, k, su + d + w, sv + d, du + D + W, dv + D, side, rows);
        face(s, o, k, su + 2 * d + w, sv + d, du + 2 * D + W, dv + D, front, rows);
        face(s, o, k, su + d, sv, du + D, dv, front, side);
        face(s, o, k, su + d + w, sv, du + D + W, dv, front, side);
    }

    private static void face(NativeImage s, NativeImage o, int k, int su, int sv, int du, int dv, int[] xs, int[] ys) {
        for (int y = 0; y < ys.length; y++)
            for (int x = 0; x < xs.length; x++) o.setPixelRGBA(du + x, dv + y, s.getPixelRGBA((su + xs[x]) * k, (sv + ys[y]) * k));
    }

    /** Diferença de cada coluna (ou linha) para a vizinha; bordas custam mais, para serem preservadas. */
    private static long[] cost(NativeImage s, int k, int u, int v, int w, int h, boolean columns) {
        int n = columns ? w : h, m = columns ? h : w;
        long[] c = new long[n];
        for (int i = 0; i < n; i++) {
            int j = i + 1 < n ? i + 1 : i - 1;
            for (int t = 0; t < m; t++) {
                int p = s.getPixelRGBA((u + (columns ? i : t)) * k, (v + (columns ? t : i)) * k);
                int q = s.getPixelRGBA((u + (columns ? j : t)) * k, (v + (columns ? t : j)) * k);
                for (int b = 0; b < 32; b += 8) c[i] += Math.abs((p >>> b & 255) - (q >>> b & 255));
            }
            if (i == 0 || i == n - 1) c[i] += 4000L * m;
            else if (i == 1 || i == n - 2) c[i] += 60L * m;
        }
        return c;
    }

    /** Índices de origem para um tamanho novo: remove ou repete as linhas mais baratas, sem escolher vizinhas seguidas. */
    private static int[] pick(long[] cost, int target) {
        int n = cost.length, diff = target - n;
        int[] times = new int[n];
        java.util.Arrays.fill(times, 1);
        for (int step = 0; step < Math.abs(diff); step++) {
            int best = -1;
            long bestCost = Long.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if (times[i] != 1) continue;
                long c = cost[i];
                if (i > 0 && times[i - 1] != 1 || i < n - 1 && times[i + 1] != 1) c += 1_000_000L;
                c = c * 100 + Math.abs(2 * i - (n - 1));   // empate: prefere o meio
                if (c < bestCost) { bestCost = c; best = i; }
            }
            times[best] += diff > 0 ? 1 : -1;
        }
        int[] r = new int[target];
        for (int i = 0, x = 0; i < n; i++) for (int t = 0; t < times[i]; t++) r[x++] = i;
        return r;
    }

    private SkinFit() {}
}
