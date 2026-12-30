package etherealms.races.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Moldura dos ÍCONES DE HABILIDADE, desenhada em código (na cor da raça). Visual simples e arredondado:
 * contorno escuro fino + aro de 1 px na cor da raça (degradê suave de cima para baixo) + sombrinha interna.
 * Com a habilidade pronta o aro "respira" de leve; em recarga (dim) tudo escurece.
 * A borda velha embutida na arte (6 px de 128) é CORTADA e a arte é desenhada em 3 faixas para respeitar os cantos arredondados.
 * Também tem a TECLA (keycap) usada pelo SkillHud, o contorno arredondado (outline) e o sombreado interno (shade) da recarga.
 */
public final class SkillFrame {
    private static final int K = 0x08050E, CROP = 6, TEX = 128;
    public static final int KEY_H = 10;

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t), g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t), bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** Retângulo preenchido com cantos arredondados em degrau: 'big' = quantos px o canto recua na linha de cima (2 = canto bem redondo, 1 = canto suave). */
    private static void rrect(GuiGraphics g, int x, int y, int w, int h, int big, int color) {
        for (int r = 0; r < h; r++) {
            int in = Math.max(0, big - Math.min(r, h - 1 - r));
            g.fill(x + in, y + r, x + w - in, y + r + 1, color);
        }
    }

    public static void draw(GuiGraphics g, ResourceLocation icon, int x, int y, int s, int rgb, boolean dim) {
        long now = System.currentTimeMillis();
        int hi = mix(rgb, 0xFFFFFF, .35F), lo = mix(rgb, K, .35F), out = 0xFF000000 | K;
        if (dim) { hi = mix(hi, 0x50505A, .55F); lo = mix(lo, 0x50505A, .55F); }
        float pulse = dim ? 0F : (float) (0.5 + 0.5 * Math.sin(now / 600.0)) * .25F;     // respiração leve do aro (só pronta)

        rrect(g, x, y, s, s, 2, out);                                                   // contorno escuro arredondado

        int rs = s - 2;                                                                 // aro de 1 px, degradê vertical
        for (int r = 0; r < rs; r++) {
            int in = (r == 0 || r == rs - 1) ? 1 : 0;
            int col = mix(hi, lo, r / (float) (rs - 1));
            if (pulse > 0F) col = mix(col, 0xFFFFFF, pulse);
            g.fill(x + 1 + in, y + 1 + r, x + 1 + rs - in, y + 2 + r, col);
        }

        int crop = 0;
        int a = s - 4, ax = x + 2, ay = y + 2, src = TEX - 2 * crop;                    // arte sem a borda velha, em 3 faixas (cantos arredondados)
        int e = Math.max(1, Math.round(src / (float) a));                               // texels de arte por pixel da tela
        g.fill(ax, ay, ax + a, ay + a, 0xFF100D16);
        if (dim) g.setColor(0.45F, 0.45F, 0.5F, 1F);
        g.blit(icon, ax + 1, ay, a - 2, 1, (float) (crop + e), (float) crop, src - 2 * e, e, TEX, TEX);                         // linha de cima
        g.blit(icon, ax, ay + 1, a, a - 2, (float) crop, (float) (crop + e), src, src - 2 * e, TEX, TEX);                       // meio
        g.blit(icon, ax + 1, ay + a - 1, a - 2, 1, (float) (crop + e), (float) (TEX - crop - e), src - 2 * e, e, TEX, TEX);     // linha de baixo
        g.setColor(1F, 1F, 1F, 1F);

        g.fill(ax + 1, ay, ax + a - 1, ay + 1, 0x55000000 | K);                         // sombra interna (profundidade)
        g.fill(ax, ay + 1, ax + 1, ay + a - 1, 0x40000000 | K);
    }

    /** Contorno de 1 px com os mesmos cantos arredondados da moldura (brilho de "pronta" e feedback de uso). */
    public static void outline(GuiGraphics g, int x, int y, int s, int argb) {
        g.fill(x + 2, y, x + s - 2, y + 1, argb); g.fill(x + 2, y + s - 1, x + s - 2, y + s, argb);
        g.fill(x, y + 2, x + 1, y + s - 2, argb); g.fill(x + s - 1, y + 2, x + s, y + s - 2, argb);
        g.fill(x + 1, y + 1, x + 2, y + 2, argb); g.fill(x + s - 2, y + 1, x + s - 1, y + 2, argb);
        g.fill(x + 1, y + s - 2, x + 2, y + s - 1, argb); g.fill(x + s - 2, y + s - 2, x + s - 1, y + s - 1, argb);
    }

    /** Pinta as linhas [from, to) da área da arte (0 = primeira linha) sem vazar pelos cantos arredondados. Usado na varredura da recarga. */
    public static void shade(GuiGraphics g, int x, int y, int s, int from, int to, int argb) {
        int a = s - 4;
        for (int r = Math.max(0, from); r < Math.min(a, to); r++) {
            int in = (r == 0 || r == a - 1) ? 1 : 0;
            g.fill(x + 2 + in, y + 2 + r, x + s - 2 - in, y + 3 + r, argb);
        }
    }

    // ---------------- TECLA (keycap) ----------------
    public static int keyW(Font font, String label) { return Math.max(10, (int) Math.ceil(font.width(label) * .75F) + 5); }

    /** Tecla clara com letra escura e "pé" mais escuro embaixo (efeito de tecla levantada), tingida na cor da raça. Tamanho: keyW x KEY_H. */
    public static void keycap(GuiGraphics g, Font font, String label, int x, int y, int rgb, boolean dim) {
        int w = keyW(font, label), h = KEY_H;
        int face = mix(rgb, 0xFFFFFF, .85F), edge = mix(rgb, K, .30F), ink = 0xFF000000 | K;
        if (dim) { face = mix(face, 0x50505A, .5F); edge = mix(edge, 0x50505A, .5F); }
        rrect(g, x, y, w, h, 1, ink);                                                   // contorno escuro
        g.fill(x + 1, y + 1, x + w - 1, y + h - 2, face);                               // face da tecla
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, edge);                           // "pé" da tecla
        g.pose().pushPose();
        g.pose().translate(x + (w - font.width(label) * .75F) / 2F + .25F, y + 1.5F, 200F);
        g.pose().scale(.75F, .75F, 1F);
        g.drawString(font, label, 0, 0, ink, false);
        g.pose().popPose();
    }

    private SkillFrame() {}
}
