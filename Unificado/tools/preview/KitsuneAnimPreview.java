import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Esquema fiel aos tempos Java (não captura Minecraft). */
public class KitsuneAnimPreview {
    static final Color BG = new Color(42, 49, 64), BODY = new Color(200, 212, 232), SKIN = new Color(245, 208, 176);
    static final Color TAIL = new Color(232, 102, 134), FLAME = new Color(255, 164, 74), ACC = new Color(143, 220, 143);

    static float smooth(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x * x * (3 - 2 * x);
    }

    static Color blend(Color c, float k) {
        k = Math.max(0f, Math.min(1f, k));
        return new Color(
            Math.round(BG.getRed() * (1f - k) + c.getRed() * k),
            Math.round(BG.getGreen() * (1f - k) + c.getGreen() * k),
            Math.round(BG.getBlue() * (1f - k) + c.getBlue() * k));
    }

    static float tailLocalF(float fold, int li) {
        float f = Math.max(0f, Math.min(1f, (fold - Math.abs(li - 4) * 0.045f) / 0.82f));
        return f * f * (3 - 2 * f);
    }

    /** Igual a BbModel.foldSegScale: ponta some primeiro, raiz por último, até 0. */
    static float tailSegScale(float f, int tailIdx) {
        int j = Math.max(0, Math.min(4, tailIdx));
        float u = Math.max(0f, Math.min(1f, (f - 0.08f - (4 - j) * 0.10f) / 0.42f));
        u = u * u * (3 - 2 * u);
        return 1f - u;
    }

    static boolean tailGone(float fold, int li) {
        return li != 4 && (fold >= 0.995f || tailSegScale(tailLocalF(fold, li), 0) <= 0.02f);
    }

    static BufferedImage base(String title) {
        BufferedImage im = new BufferedImage(280, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BG);
        g.fillRect(0, 0, 280, 220);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        g.setColor(Color.WHITE);
        g.drawString(title, 8, 18);
        g.setColor(new Color(106, 122, 144));
        g.drawString("esquema (código Java)", 8, 34);
        g.dispose();
        return im;
    }

    static BufferedImage foldFrame(float tick) {
        return foldFrame(tick, false, "Recolher caudas (0–2,5 s)");
    }

    static BufferedImage foldFrame(float tick, boolean unfold, String title) {
        BufferedImage im = base(title);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = 140, cy = 115;
        float fold = Math.max(0f, Math.min(1f, tick / 50f));
        g.setColor(SKIN);
        g.fillOval(cx - 14, cy - 52, 28, 28);
        g.setColor(BODY);
        g.fillRect(cx - 10, cy - 24, 20, 32);
        int[][] fan = {{-78, 22}, {-58, 16}, {-38, 12}, {-18, 8}, {18, 8}, {38, 12}, {58, 16}, {78, 22}};
        float[] tipX = new float[9], tipY = new float[9];
        boolean[] live = new boolean[9];
        for (int li = 0; li < 9; li++) {
            if (tailGone(fold, li)) continue;
            float f = tailLocalF(fold, li);
            int ox = 0, oy = 10;
            if (li != 4) {
                int fi = li < 4 ? li : li - 1;
                ox = fan[fi][0];
                oy = fan[fi][1];
            }
            float tx = cx + ox * (1f - 0.85f * f);
            float ty = cy + oy + 28f * f;
            if (li == 4) { tx = cx; ty = cy + 38; }
            float rootS = li == 4 ? 1f : tailSegScale(f, 0);
            float vis = 0f;
            if (li == 4) vis = 1f;
            else for (int j = 0; j < 5; j++) vis += tailSegScale(f, j);
            if (li != 4) vis /= 5f;
            if (li != 4 && rootS <= 0.02f) continue;
            live[li] = true;
            float len = 52f * (li == 4 ? 1f : Math.max(0.08f, vis));
            float sc = li == 4 ? 1f : Math.max(0.12f, rootS);
            if (li == 4 && fold > 0.82f) sc *= 1f + 0.04f * (float) Math.sin(tick * 0.42f);
            int x1 = (int) tx, y1 = (int) ty;
            int x2 = (int) (tx + (li == 4 ? 0 : 6 * sc * (1f - f) * Math.signum(li - 4)));
            int y2 = (int) (ty + len * sc);
            tipX[li] = x2; tipY[li] = y2;
            int sw = Math.max(2, Math.round((li == 4 ? 7 : 5) * (li == 4 ? 1f : Math.max(0.2f, vis))));
            g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float fade = li == 4 ? 1f : Math.max(0.18f, vis);
            g.setColor(blend(TAIL, fade));
            g.drawLine(cx, cy + 8, x1, y1);
            g.drawLine(x1, y1, x2, y2);
        }
        if (fold > 0.02f && fold < 0.995f) {
            float wave = (float) Math.sin(fold * Math.PI);
            for (int li = 0; li < 9; li++) {
                if (li == 4 || !live[li]) continue;
                float f = tailLocalF(fold, li);
                if (f <= 0.02f) continue;
                for (int k = 0; k < 4; k++) {
                    float u = (tick * 0.038f + k / 4f + li * 0.13f) % 1f;
                    float drift = unfold ? 1f - u : u;
                    float mx = tipX[li] + (cx - tipX[li]) * 0.42f * drift;
                    float my = tipY[li] - (8f + 18f * drift);
                    mx += Math.cos(tick * 0.11f + k * 1.7f + li) * 5f;
                    boolean cyan = ((li + k) & 1) == 0;
                    int a = Math.max(0, Math.min(220, Math.round(200 * wave * (unfold ? (0.4f + 0.6f * (1f - u)) : (1f - u)))));
                    g.setColor(blend(cyan ? new Color(168, 232, 255) : new Color(255, 214, 232), a / 255f));
                    int sz = 3 + Math.round(3 * (1f - u));
                    g.fillOval(Math.round(mx) - sz / 2, Math.round(my) - sz / 2, sz, sz);
                }
            }
            if (fold > 0.72f) {
                float pw = Math.max(0f, Math.min(1f, (fold - 0.72f) / 0.28f));
                for (int k = 0; k < 3; k++) {
                    float a0 = tick * 0.16f + k * 2.094f;
                    int a = Math.round(150 * pw * wave);
                    g.setColor(blend(k == 1 ? new Color(170, 230, 255) : new Color(255, 220, 255), a / 255f));
                    g.fillOval(cx + Math.round((float) Math.cos(a0) * 10) - 2, cy + 36 + Math.round((float) Math.sin(a0) * 6) - 2, 5, 5);
                }
            }
        }
        g.setColor(new Color(159, 176, 200));
        g.drawString(String.format("%s fold=%.2f t=%.2fs", unfold ? "libertar" : "recolher", fold, tick / 20f), 12, cy + 78);
        g.dispose();
        return im;
    }

    static BufferedImage ninefoldFrame(float tick) {
        BufferedImage im = base("Fogo-Fátuo Z — START");
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = 140, cy = 115;
        float w = smooth(tick / 16f);
        float lean = 0.15f * w;
        int hx = cx, hy = cy - 44 - Math.round(lean * 12);
        g.setColor(SKIN);
        g.fillOval(hx - 14, hy - 14, 28, 28);
        int by = cy - 28 + Math.round(lean * 8);
        g.setColor(BODY);
        g.fillRect(cx - 10, by - 6, 20, 32);
        float arm = 1.1f * w;
        g.setStroke(new BasicStroke(4));
        g.drawLine(cx - 10, by + 4, cx - 28, by + 22 + Math.round(arm * 8));
        g.drawLine(cx + 10, by + 4, cx + 28, by + 22 + Math.round(arm * 8));
        g.setStroke(new BasicStroke(3));
        g.drawLine(cx - 6, by + 22, cx - 14, by + 48 + Math.round(0.12f * w * 10));
        g.drawLine(cx + 6, by + 22, cx + 14, by + 48 + Math.round(0.12f * w * 10));
        for (int i = -4; i <= 4; i++) {
            int sx = cx + i * 14;
            int tip = cy + 38 - Math.round(w * 18);
            g.setColor(TAIL);
            g.drawLine(cx, cy + 6, sx, tip + 10);
            g.setColor(FLAME);
            g.fillOval(sx - 5, tip, 10, 10);
        }
        g.setColor(ACC);
        g.drawString(String.format("w=%.2f (%.0f/16t)", w, tick), cx - 70, cy + 72);
        g.dispose();
        return im;
    }

    static BufferedImage dodgeFrame(float tick) {
        BufferedImage im = base("Evasão Espectral X");
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = 140, cy = 115;
        float antic = 3f, pose = 12f;
        g.setColor(SKIN);
        if (tick < antic) {
            float a = (float) Math.sin(tick / antic * Math.PI * 0.5);
            int lean = Math.round(a * 0.18f * 50);
            g.fillOval(cx - 14, cy - 48, 28, 28);
            g.setColor(BODY);
            g.fillRect(cx - 10, cy - 20 + lean, 20, 32);
            g.setColor(ACC);
            g.drawString(String.format("antic %.1f/3t", tick), cx - 48, cy + 70);
        } else {
            float w = (float) Math.sin((tick - antic) / (pose - antic) * Math.PI);
            g.fillOval(cx - 14, cy - 46, 28, 28);
            g.setColor(BODY);
            g.fillRect(cx - 10, cy - 18, 20, 32);
            g.setStroke(new BasicStroke(3));
            g.setColor(TAIL);
            for (int i = 0; i < 5; i++) {
                float whip = w * (0.08f + 0.012f * i);
                g.drawLine(cx, cy + 10, cx + 40 + Math.round(whip * 80), cy + 35 + i * 8);
            }
            g.setColor(ACC);
            g.drawString(String.format("w=%.2f chicote 0.08+0.012*i", w), cx - 95, cy + 70);
        }
        g.dispose();
        return im;
    }

    static void writeGif(List<BufferedImage> frames, File file, int delayCs) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(ios);
            writer.prepareWriteSequence(null);
            for (BufferedImage src : frames) {
                BufferedImage indexed = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_INDEXED);
                Graphics2D g = indexed.createGraphics();
                g.drawImage(src, 0, 0, null);
                g.dispose();
                IIOMetadata meta = writer.getDefaultImageMetadata(new javax.imageio.ImageTypeSpecifier(indexed), null);
                String fmt = meta.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(fmt);
                IIOMetadataNode gce = child(root, "GraphicControlExtension");
                gce.setAttribute("disposalMethod", "doNotDispose");
                gce.setAttribute("delayTime", Integer.toString(delayCs));
                meta.setFromTree(fmt, root);
                writer.writeToSequence(new javax.imageio.IIOImage(indexed, null, meta), null);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
    }

    static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++)
            if (root.item(i).getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) root.item(i);
        IIOMetadataNode n = new IIOMetadataNode(name);
        root.appendChild(n);
        return n;
    }

    public static void main(String[] args) throws Exception {
        File out = new File("preview/kitsune/implementado");
        out.mkdirs();
        List<BufferedImage> fold = new ArrayList<>();
        for (int i = 0; i < 40; i++) fold.add(foldFrame(i * 50f / 39f));
        writeGif(fold, new File(out, "recolher_caudas_depois.gif"), 6);
        BufferedImage inicio = foldFrame(0f, false, "Inicio — 9 caudas");
        BufferedImage meio = foldFrame(22f, false, "Meio — junta + pozinho");
        BufferedImage uma = foldFrame(50f, false, "So uma cauda");
        BufferedImage desfazer = foldFrame(22f, true, "Desfazer — po junta, caudas voltam");
        ImageIO.write(inicio, "png", new File(out, "recolher_inicio.png"));
        ImageIO.write(meio, "png", new File(out, "recolher_meio_pozinho.png"));
        ImageIO.write(uma, "png", new File(out, "recolher_uma_cauda.png"));
        ImageIO.write(desfazer, "png", new File(out, "recolher_desfazer.png"));
        BufferedImage faixa = new BufferedImage(1120, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D gf = faixa.createGraphics();
        gf.drawImage(inicio, 0, 0, null);
        gf.drawImage(meio, 280, 0, null);
        gf.drawImage(uma, 560, 0, null);
        gf.drawImage(desfazer, 840, 0, null);
        gf.dispose();
        ImageIO.write(faixa, "png", new File(out, "recolher_faixa.png"));
        List<BufferedImage> z = new ArrayList<>();
        for (int i = 0; i < 16; i++) z.add(ninefoldFrame(i));
        writeGif(z, new File(out, "fogo_fatuo_z_depois.gif"), 10);
        List<BufferedImage> x = new ArrayList<>();
        for (int i = 0; i < 12; i++) x.add(dodgeFrame(i));
        writeGif(x, new File(out, "evasao_espectral_x_depois.gif"), 9);
        BufferedImage combo = new BufferedImage(840, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = combo.createGraphics();
        g.drawImage(meio, 0, 0, null);
        g.drawImage(z.get(8), 280, 0, null);
        g.drawImage(x.get(6), 560, 0, null);
        g.dispose();
        ImageIO.write(combo, "png", new File(out, "resumo_implementado.png"));
        java.nio.file.Files.writeString(new File(out, "LEIA-ME.txt").toPath(),
            "Previews ESQUEMA (não captura do Minecraft).\n"
                + "Fiel a: KitsuneTails DUR=50, BbModel fold (junta + dissolve da ponta, escala até 0), pozinho, NinefoldFx.pose (16t), PhantomReflexFx (12t, antic 3t).\n");
        System.out.println(out.getAbsolutePath());
    }
}