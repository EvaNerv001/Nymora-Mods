import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageOutputStream;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.IIOImage;
import javax.imageio.ImageTypeSpecifier;

/** Prévia esquemática do encaixe da corda Oni: cabeça 4,0 / hat 4,5 / capacete 5,0. */
public class OniCordFitPreview {
    static final int S = 420;
    static final float PX = 28F;

    public static void main(String[] args) throws Exception {
        File dir = new File("preview/oni_corda");
        dir.mkdirs();
        save(dir, "antes_topo", view("Antes: folga", 4.52F, 4.0F, false, 0));
        save(dir, "depois_topo", view("Depois: rente à cabeça", 4.02F, 4.0F, false, 0));
        save(dir, "depois_frente", view("Frente, sem capacete", 4.02F, 4.0F, false, 1));
        save(dir, "depois_lado", view("Lado, sem capacete", 4.02F, 4.0F, false, 2));
        save(dir, "depois_costas", view("Costas, sem capacete", 4.02F, 4.0F, false, 3));
        save(dir, "capacete_topo", view("Capacete: corda por fora", 5.02F, 5.0F, true, 0));
        save(dir, "capacete_lado", view("Capacete, lado", 5.02F, 5.0F, true, 2));
        gif(dir);
        System.out.println("OK " + dir.getAbsolutePath());
    }

    static void save(File dir, String name, BufferedImage img) throws Exception {
        ImageIO.write(img, "png", new File(dir, name + ".png"));
    }

    static BufferedImage view(String title, float inner, float shell, boolean helmet, int mode) {
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(28, 36, 28));
        g.fillRect(0, 0, S, S);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString(title, 16, 26);
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.drawString(String.format("vao interno %.2f   casca %.2f   folga %.2f", inner, shell, inner - shell), 16, 46);
        int cx = S / 2, cy = S / 2 + 16;
        if (mode == 0) top(g, cx, cy, inner, shell, helmet);
        else side(g, cx, cy, inner, shell, helmet, mode);
        g.dispose();
        return img;
    }

    static void top(Graphics2D g, int cx, int cy, float inner, float shell, boolean helmet) {
        box(g, cx, cy, 4.0F, new Color(92, 62, 42), true);
        if (!helmet && shell > 4.1F) box(g, cx, cy, 4.5F, new Color(120, 84, 150), false);
        if (helmet) box(g, cx, cy, 5.0F, new Color(150, 150, 160), false);
        float outer = inner + 0.26F;
        g.setStroke(new BasicStroke(Math.max(2F, 0.26F * PX)));
        g.setColor(new Color(168, 112, 64));
        int a = Math.round(inner * PX), b = Math.round(outer * PX);
        g.drawRect(cx - b, cy - b, b * 2, b * 2);
        g.setColor(new Color(210, 160, 90));
        int k = Math.round(0.85F * PX);
        g.fillOval(cx - k, cy + Math.round(outer * PX) - 4, k * 2, Math.round(0.75F * PX));
        g.setColor(new Color(255, 220, 120));
        g.drawString(inner - shell < 0.05F ? "sem vao" : "vao visivel", cx - 36, cy + Math.round(shell * PX) + 28);
    }

    static void side(Graphics2D g, int cx, int cy, float inner, float shell, boolean helmet, int mode) {
        int hw = Math.round(4F * PX), hh = Math.round(4F * PX);
        g.setColor(new Color(92, 62, 42));
        g.fillRect(cx - hw, cy - hh, hw * 2, hh * 2);
        if (helmet) {
            g.setColor(new Color(150, 150, 160));
            g.setStroke(new BasicStroke(2F));
            int s = Math.round(5F * PX);
            g.drawRect(cx - s, cy - s, s * 2, s * 2);
        } else if (shell > 4.1F) {
            g.setColor(new Color(120, 84, 150));
            int s = Math.round(4.5F * PX);
            g.drawRect(cx - s, cy - s, s * 2, s * 2);
        }
        int y0 = cy - Math.round((28.6F - 28F) * PX), y1 = cy - Math.round((27.2F - 28F) * PX);
        g.setColor(new Color(168, 112, 64));
        int band = Math.max(3, Math.round(0.26F * PX));
        if (mode == 1) {
            g.fillRect(cx - Math.round((inner + 0.26F) * PX), y0, band, y1 - y0);
            g.fillRect(cx + Math.round(inner * PX), y0, band, y1 - y0);
            g.fillRect(cx - Math.round(inner * PX), y0, Math.round(inner * 2F * PX), band);
        } else if (mode == 3) {
            g.fillRect(cx - Math.round((inner + 0.26F) * PX), y0, Math.round((inner + 0.26F) * 2F * PX), band);
            g.fillRect(cx - Math.round(0.85F * PX), y0, Math.round(1.7F * PX), Math.round(1.9F * PX));
        } else {
            g.fillRect(cx + Math.round(inner * PX), y0, band, y1 - y0);
            g.fillRect(cx - Math.round((inner + 0.26F) * PX), y0, Math.round((inner + 0.26F) * 2F * PX), band);
        }
        g.setColor(Color.WHITE);
        g.drawString(mode == 1 ? "frente" : mode == 3 ? "costas" : "lado", cx - 20, cy + hh + 28);
    }

    static void box(Graphics2D g, int cx, int cy, float half, Color c, boolean fill) {
        int h = Math.round(half * PX);
        g.setColor(c);
        if (fill) g.fillRect(cx - h, cy - h, h * 2, h * 2);
        else { g.setStroke(new BasicStroke(2F)); g.drawRect(cx - h, cy - h, h * 2, h * 2); }
    }

    static void gif(File dir) throws Exception {
        ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
        FileImageOutputStream out = new FileImageOutputStream(new File(dir, "capacete_transicao.gif"));
        w.setOutput(out);
        w.prepareWriteSequence(null);
        for (int i = 0; i <= 16; i++) {
            float u = i / 16F; u = u * u * (3F - 2F * u);
            float inner = 4.02F + (5.02F - 4.02F) * u;
            BufferedImage frame = view("Capacete entra", inner, 4.0F + u, u > 0.5F, 0);
            IIOMetadata meta = w.getDefaultImageMetadata(new ImageTypeSpecifier(frame), null);
            String fmt = meta.getNativeMetadataFormatName();
            IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(fmt);
            IIOMetadataNode gce = new IIOMetadataNode("GraphicControlExtension");
            gce.setAttribute("disposalMethod", "none");
            gce.setAttribute("userInputFlag", "FALSE");
            gce.setAttribute("transparentColorFlag", "FALSE");
            gce.setAttribute("delayTime", "8");
            gce.setAttribute("transparentColorIndex", "0");
            root.appendChild(gce);
            meta.setFromTree(fmt, root);
            w.writeToSequence(new IIOImage(frame, null, meta), null);
        }
        w.endWriteSequence();
        out.close();
    }
}
