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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Preview da trajetoria V3.2 usada no mod: mascara sai da cintura, cresce, vai ao rosto e o rugido abre os bracos. */
public class OniMaskPreview {
    static final float[][] K = {
        {0f, -3f, -3.13f, 12.2f, .45f, 0f, 0f, 0f, -6f, 0f, 12f, 6f, 0f, 12f},
        {.28f, -3f, -3.13f, 12.2f, .45f, 9f, 10f, .3f, Float.NaN, Float.NaN, Float.NaN, 6f, -1f, 13f},
        {.43f, -3f, -4.5f, 14.5f, .45f, 8f, 8f, .4f, Float.NaN, Float.NaN, Float.NaN, 5f, -3f, 16f},
        {.61f, -1.3f, -7f, 19f, 1f, 3f, 5f, .25f, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN},
        {.88f, 0f, -7.4f, 22f, 1f, -3f, 0f, .1f, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN},
        {1.12f, 0f, -6.2f, 25.5f, 1f, -5f, -4f, .1f, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN},
        {1.40f, 0f, -4.8f, 28f, 1f, 0f, 0f, 0f, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN},
        {1.65f, 0f, -4.8f, 28f, 1f, 19f, 16f, 1.3f, -7f, -4f, 20f, 7f, -4f, 20f},
        {1.87f, 0f, -4.8f, 28f, 1f, -24f, -43f, .3f, -11f, -2f, 20f, 11f, -2f, 20f},
        {2.18f, 0f, -4.8f, 28f, 1f, -19f, -36f, .45f, -11f, -1f, 19f, 11f, -1f, 19f},
        {2.65f, 0f, -4.8f, 28f, 1f, -9f, -18f, .25f, -9f, -1f, 16f, 9f, -1f, 16f},
        {3.40f, 0f, -4.8f, 28f, 1f, 0f, 0f, 0f, -6f, 0f, 12f, 6f, 0f, 12f}
    };
    static final float[][] V = bake();
    static final float[] STORED = {-6.12f, 12.14f, -8.38f};
    static final float[] FACE = {-0.26f, 26.98f, -4.70f};
    static final float[] V32_0 = bb(K[0][1], K[0][2], K[0][3]);
    static final float[] V32_F = bb(0f, -4.8f, 28f);

    static float[][] bake() {
        float[][] v = new float[K.length][13];
        for (int i = 0; i < K.length; i++) {
            float[] r = handOf(K[i], true), l = handOf(K[i], false);
            v[i][0] = K[i][1]; v[i][1] = K[i][2]; v[i][2] = K[i][3]; v[i][3] = K[i][4];
            v[i][4] = K[i][5]; v[i][5] = K[i][6]; v[i][6] = K[i][7];
            v[i][7] = r[0]; v[i][8] = r[1]; v[i][9] = r[2];
            v[i][10] = l[0]; v[i][11] = l[1]; v[i][12] = l[2];
        }
        return v;
    }
    static float[] handOf(float[] k, boolean right) {
        int o = right ? 8 : 11;
        if (!Float.isNaN(k[o])) return new float[]{k[o], k[o + 1], k[o + 2]};
        return new float[]{k[1] + (right ? -3.5f : 3.5f) * k[4], k[2] + .15f, k[3]};
    }
    static float[] bb(float x, float y, float z) { return new float[]{x, z, y}; }
    static float tangent(int i, int c) {
        if (i <= 0 || i >= K.length - 1) return 0f;
        float a = (V[i][c] - V[i - 1][c]) / (K[i][0] - K[i - 1][0]);
        float b = (V[i + 1][c] - V[i][c]) / (K[i + 1][0] - K[i][0]);
        return a * b > 0f ? 2f * a * b / (a + b) : 0f;
    }
    static float[] sample(float t) {
        t = Math.max(0f, Math.min(3.4f, t));
        int j = K.length - 2;
        for (int i = 0; i < K.length - 1; i++) if (t <= K[i + 1][0]) { j = i; break; }
        float dt = K[j + 1][0] - K[j][0], u = Math.max(0f, Math.min(1f, (t - K[j][0]) / dt)), u2 = u * u, u3 = u2 * u;
        float[] o = new float[13];
        for (int c = 0; c < 13; c++) {
            o[c] = (2f * u3 - 3f * u2 + 1f) * V[j][c] + (u3 - 2f * u2 + u) * dt * tangent(j, c)
                 + (-2f * u3 + 3f * u2) * V[j + 1][c] + (u3 - u2) * dt * tangent(j + 1, c);
        }
        return o;
    }
    static float donTime(float t) {
        if (t <= 3.4f) return Math.max(0f, t);
        float off = t - 3.4f;
        if (off <= 0.20f) return 1.40f;
        float u = Math.max(0f, Math.min(1f, (off - 0.20f) / 0.92f));
        return 1.40f * (1f - u);
    }
    static float[] center(float t) {
        float d = donTime(t);
        float[] s = sample(d);
        float[] p = bb(s[0], s[1], s[2]);
        float u = Math.max(0f, Math.min(1f, (d - 0.28f) / (1.40f - 0.28f)));
        u = u * u * (3f - 2f * u);
        for (int i = 0; i < 3; i++) p[i] += (1f - u) * (STORED[i] - V32_0[i]) + u * (FACE[i] - V32_F[i]);
        return p;
    }
    static float smooth(float x) { x = Math.max(0f, Math.min(1f, x)); return x * x * (3f - 2f * x); }
    static float[] mix(float[] a, float[] b, float u) { return new float[]{a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u}; }
    static float[] holdPoint(float t, boolean right) {
        float[] c = center(t);
        float sc = Math.max(0.45f, sample(donTime(t))[3]);
        float side = right ? -1f : 1f;
        return new float[]{c[0] + side * (2.4f + 1.3f * sc), c[1] - 0.7f, c[2] + 1.2f};
    }
    static float[] hand(float t, boolean right) {
        float d = donTime(t);
        float side = right ? -1f : 1f;
        float[] rest = {side * 6f, 12f, 0f};
        float[] roar = {side * 11.2f, 19.6f, -1.6f};
        if (d <= 0.001f) return rest;
        if (d < 0.28f) return mix(rest, right ? holdPoint(0.28f, true) : rest, smooth(d / 0.28f));
        if (d <= 1.40f) {
            float[] hold = holdPoint(t, right);
            if (!right && d < 0.43f) return mix(rest, hold, smooth((d - 0.28f) / 0.15f));
            return hold;
        }
        float[] placed = holdPoint(1.40f, right);
        if (d < 1.87f) return mix(placed, roar, smooth((d - 1.40f) / 0.47f));
        if (d <= 2.65f) return roar;
        if (d <= 3.40f) return mix(roar, rest, smooth((d - 2.65f) / 0.75f));
        return hand(donTime(t), right);
    }
    static float clipScale(float t) {
        if (t < .28f) return 0f;
        if (t <= .43f) return .45f;
        if (t < .61f) return lerp((t - .43f) / .18f, .45f, 1f);
        if (t <= 1.38f) return 1f;
        if (t < 1.42f) return lerp((t - 1.38f) / .04f, 1f, 0f);
        if (t < 3.60f) return t < 3.58f ? 0f : lerp((t - 3.58f) / .02f, 0f, 1f);
        if (t <= 4.10f) return 1f;
        if (t < 4.35f) return lerp((t - 4.10f) / .25f, 1f, .45f);
        if (t < 4.52f) return lerp((t - 4.35f) / .17f, .45f, 0f);
        return 0f;
    }
    static float lerp(float u, float a, float b) { return a + (b - a) * u; }
    static final float[] ARM_T = {0f, .28f, .55f, .85f, 1.15f, 1.40f, 1.87f, 2.65f, 3.40f};
    static final float[] ARM_RX_R = {0f, -33f, -72f, -108f, -128f, -142f, -14f, -14f, 0f};
    static final float[] ARM_RZ_R = {0f, 21f, 26f, 16f, 14f, 14f, 69f, 69f, 0f};
    static final float[] ARM_RX_L = {0f, 0f, -48f, -92f, -122f, -142f, -14f, -14f, 0f};
    static final float[] ARM_RZ_L = {0f, 0f, 46f, 34f, 8f, -20f, -69f, -69f, 0f};
    static float[] arm(float t, boolean right) {
        float d = donTime(t);
        float[] rx = right ? ARM_RX_R : ARM_RX_L, rz = right ? ARM_RZ_R : ARM_RZ_L;
        int i = 0; while (i < ARM_T.length - 2 && ARM_T[i + 1] <= d) i++;
        float u = smooth((d - ARM_T[i]) / (ARM_T[i + 1] - ARM_T[i]));
        return new float[]{(float) Math.toRadians(rx[i] + (rx[i + 1] - rx[i]) * u), (float) Math.toRadians(rz[i] + (rz[i + 1] - rz[i]) * u)};
    }
    static float[] aim(float sx, float sy, float sz, float[] target) {
        float dx = target[0] - sx, dy = target[1] - sy, dz = target[2] - sz;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return new float[]{0, 0};
        dx /= len; dy /= len; dz /= len;
        float s = Math.max(-1f, Math.min(1f, -dz));
        float a1 = (float) Math.asin(s);
        float best = 1e9f, brx = 0, brz = 0;
        for (int branch = 0; branch < 2; branch++) {
            float a = branch == 0 ? a1 : (a1 >= 0f ? (float) Math.PI - a1 : (float) -Math.PI - a1);
            float ca = (float) Math.cos(a);
            float b = Math.abs(ca) < 1e-4f ? 0f : (float) Math.atan2(dx / ca, -dy / ca);
            float rx = -a, rz = -b;
            while (rz > Math.PI) rz -= (float) (Math.PI * 2);
            while (rz < -Math.PI) rz += (float) (Math.PI * 2);
            float score = rz * rz + (rx < -3.05f || rx > 0.75f ? 8f : 0f) + (Math.abs(rz) > 2.4f ? 4f : 0f);
            if (score < best) { best = score; brx = rx; brz = rz; }
        }
        return new float[]{Math.max(-3.05f, Math.min(0.75f, brx)), Math.max(-2.4f, Math.min(2.4f, brz))};
    }
    static float[] dir(float rx, float rz) {
        // rotateZ(-rz) then rotateX(-rx) of (0,-1,0)
        float x = 0, y = -1, z = 0;
        float cx = (float) Math.cos(-rx), sx = (float) Math.sin(-rx);
        float y1 = y * cx - z * sx, z1 = y * sx + z * cx;
        float cz = (float) Math.cos(-rz), szn = (float) Math.sin(-rz);
        return new float[]{x * cz - y1 * szn, x * szn + y1 * cz, z1};
    }
    static float[] handPos(float sx, float sy, float sz, float rx, float rz) {
        float[] d = dir(rx, rz);
        return new float[]{sx + d[0] * 12f, sy + d[1] * 12f, sz + d[2] * 12f};
    }

    static String label(float t) {
        if (t < 0.28f) return "mascara na cintura";
        if (t < 0.43f) return "mao pega a mascara";
        if (t < 0.61f) return "selo KAR libera";
        if (t < 1.40f) return "cresce e sobe ao rosto";
        if (t < 1.65f) return "encaixa no rosto";
        if (t < 1.87f) return "prepara o rugido";
        if (t < 2.65f) return "rugido, bracos abertos";
        if (t < 3.40f) return "recupera";
        if (t < 3.60f) return "tira a mascara";
        return "volta pra cintura";
    }

    static BufferedImage frame(float t) {
        int W = 720, H = 420; // three views
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(28, 24, 22));
        g.fillRect(0, 0, W, H);
        drawView(g, t, 16, 46, 250, 350, 0);
        drawView(g, t, 274, 46, 250, 350, 1);
        drawView(g, t, 532, 46, 172, 350, 2);
        g.setColor(new Color(236, 220, 196));
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("Preview da animacao Oni  t=" + String.format(java.util.Locale.US, "%.2f", t) + "s", 20, 24);
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.drawString(label(t), 430, 24);
        g.setColor(new Color(160, 140, 120));
        g.drawString("frente", 110, 408);
        g.drawString("3/4", 380, 408);
        g.drawString("lado", 600, 408);
        g.dispose();
        return im;
    }

    static void drawView(Graphics2D g, float t, int ox, int oy, int w, int h, int view) {
        g.setColor(new Color(42, 36, 32));
        g.fillRoundRect(ox, oy, w, h, 12, 12);
        float[] s = sample(donTime(t));
        float body = s[4], head = s[5], crouch = s[6];
        float drop = crouch * 1.6f;
        float scale = view == 2 ? 7.4f : 7.6f;
        float cx = ox + w * (view == 2 ? 0.38f : 0.50f);
        float ground = oy + h - 28;

        float[] rAim = arm(t, true);
        float[] lAim = arm(t, false);
        float[] rHand = handPos(-5, 22 - drop, 0, rAim[0], rAim[1]);
        float[] lHand = handPos(5, 22 - drop, 0, lAim[0], lAim[1]);
        float[] mask = center(t);
        mask[1] -= drop;
        float ms = clipScale(t);
        boolean worn = t >= 1.40f && t < 3.60f;
        boolean stored = t < 0.28f || t >= 4.52f;

        // body
        float hipY = 12 - drop;
        float[] hip = proj(0, hipY, 0, view, cx, ground, scale);
        float[] chest = proj(0, 22 - drop, 0, view, cx, ground, scale);
        float[] headC = proj(-(float) Math.sin(Math.toRadians(head)) * (view == 0 ? 0 : 3f), 28.2f - drop, 0, view, cx, ground, scale);

        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(196, 154, 112));
        line(g, hip, chest);
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float[] rSh = proj(-5, 22 - drop, 0, view, cx, ground, scale);
        float[] lSh = proj(5, 22 - drop, 0, view, cx, ground, scale);
        float[] rH = proj(rHand[0], rHand[1], rHand[2], view, cx, ground, scale);
        float[] lH = proj(lHand[0], lHand[1], lHand[2], view, cx, ground, scale);
        line(g, rSh, rH);
        line(g, lSh, lH);
        float[] rF = proj(-2, 0, 0, view, cx, ground, scale);
        float[] lF = proj(2, 0, 0, view, cx, ground, scale);
        float[] rK = proj(-2, 6 - drop * 0.4f, crouch * 1.2f, view, cx, ground, scale);
        float[] lK = proj(2, 6 - drop * 0.4f, crouch * 1.2f, view, cx, ground, scale);
        line(g, proj(-2, hipY, 0, view, cx, ground, scale), rK); line(g, rK, rF);
        line(g, proj(2, hipY, 0, view, cx, ground, scale), lK); line(g, lK, lF);

        g.setColor(new Color(214, 170, 126));
        g.fill(new Ellipse2D.Float(headC[0] - 16, headC[1] - 16, 32, 32));

        // waist clasp
        float[] clasp = proj(-3, 13.2f - drop, -2.4f, view, cx, ground, scale);
        g.setColor(new Color(90, 60, 40));
        g.fillRect((int) clasp[0] - 4, (int) clasp[1] - 3, 8, 6);

        if (stored) drawMask(g, proj(STORED[0], STORED[1] - drop, STORED[2], view, cx, ground, scale), 0.9f, view);
        if (ms > 0.02f) drawMask(g, proj(mask[0], mask[1], mask[2], view, cx, ground, scale), ms, view);
        if (worn) drawMask(g, proj(FACE[0], FACE[1] - drop, FACE[2], view, cx, ground, scale), 1f, view);
        g.setColor(new Color(255, 230, 180));
        g.fillOval(Math.round(rH[0]) - 3, Math.round(rH[1]) - 3, 6, 6);
        g.fillOval(Math.round(lH[0]) - 3, Math.round(lH[1]) - 3, 6, 6);

        // path ghost
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(new Color(220, 80, 60, 140));
        float[] prev = null;
        for (float u = 0.28f; u <= Math.min(t, 1.40f) + 0.001f; u += 0.04f) {
            float[] c = center(u); c[1] -= drop;
            float[] p = proj(c[0], c[1], c[2], view, cx, ground, scale);
            if (prev != null) g.drawLine((int) prev[0], (int) prev[1], (int) p[0], (int) p[1]);
            prev = p;
        }
    }

    static void drawMask(Graphics2D g, float[] p, float sc, int view) {
        float w = (view == 2 ? 10 : view == 1 ? 20 : 28) * sc, h = 26 * sc;
        g.setColor(new Color(168, 36, 32));
        g.fillRoundRect(Math.round(p[0] - w / 2), Math.round(p[1] - h / 2), Math.round(w), Math.round(h), 6, 6);
        g.setColor(new Color(240, 210, 120));
        g.fillOval(Math.round(p[0] - 3 * sc), Math.round(p[1] - 2 * sc), Math.max(2, Math.round(5 * sc)), Math.max(2, Math.round(4 * sc)));
    }
    static float[] proj(float x, float y, float z, int view, float cx, float ground, float scale) {
        if (view == 2) return new float[]{cx - z * scale, ground - y * scale};
        if (view == 1) return new float[]{cx + (x * 0.78f - z * 0.62f) * scale, ground - (y + z * 0.18f) * scale};
        return new float[]{cx + x * scale, ground - y * scale};
    }
    static void line(Graphics2D g, float[] a, float[] b) { g.drawLine(Math.round(a[0]), Math.round(a[1]), Math.round(b[0]), Math.round(b[1])); }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "preview/oni_mascara.gif");
        out.getParentFile().mkdirs();
        List<BufferedImage> frames = new ArrayList<>();
        for (int i = 0; i <= 69; i++) frames.add(frame(i / 15f)); // 0..4.6s at 15 fps
        writeGif(frames, out, 7);
        ImageIO.write(frame(0.28f), "png", new File(out.getParentFile(), "oni_pegar.png"));
        ImageIO.write(frame(0.90f), "png", new File(out.getParentFile(), "oni_subindo.png"));
        ImageIO.write(frame(1.40f), "png", new File(out.getParentFile(), "oni_rosto.png"));
        ImageIO.write(frame(1.87f), "png", new File(out.getParentFile(), "oni_rugido.png"));
        System.out.println(out.getAbsolutePath());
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
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", Integer.toString(delayCs));
                gce.setAttribute("transparentColorIndex", "0");
                IIOMetadataNode app = child(root, "ApplicationExtensions");
                IIOMetadataNode ext = new IIOMetadataNode("ApplicationExtension");
                ext.setAttribute("applicationID", "NETSCAPE");
                ext.setAttribute("authenticationCode", "2.0");
                ext.setUserObject(new byte[]{1, 0, 0});
                app.appendChild(ext);
                meta.setFromTree(fmt, root);
                writer.writeToSequence(new javax.imageio.IIOImage(indexed, null, meta), null);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
    }
    static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) if (root.item(i).getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) root.item(i);
        IIOMetadataNode n = new IIOMetadataNode(name);
        root.appendChild(n);
        return n;
    }
}
