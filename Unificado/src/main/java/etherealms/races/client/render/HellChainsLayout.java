package etherealms.races.client.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Correntes do Inferno: espalha elos ao longo do caminho de cada corrente, SEM esticar os elos.
 * Corrente maior (alvo grande ou no alto) = mais elos, nunca elos deformados. Matemática pura (não usa nada do Minecraft).
 * Mesma orientação de scripts/gerar_hell_chains.py (função basis): elos alternados a 90 graus, entrelaçados.
 */
public final class HellChainsLayout {
    private static final int MAX_LINKS = 64;

    /** Um elo pronto para desenhar: posição, eixos (X lado, Y normal, Z comprimento), escala e o ponto do caminho mais próximo. */
    public static final class Link {
        public final float[] pos, x, y, z;
        public final float vis;
        public final int ref, index;
        Link(float[] pos, float[] x, float[] y, float[] z, float vis, int ref, int index) {
            this.pos = pos; this.x = x; this.y = y; this.z = z; this.vis = vis; this.ref = ref; this.index = index;
        }
    }

    /** Corrente aberta (captura): pts[0] = base no chão ... pts[n-1] = ponta. Os elos são contados A PARTIR DA PONTA, então parecem sair do chão. */
    public static List<Link> open(float[][] pts, float[] vis, float step) {
        int n = pts.length;
        List<float[]> path = new ArrayList<>();
        List<Float> pv = new ArrayList<>();
        List<Integer> idx = new ArrayList<>();
        for (int i = n - 1; i >= 0; i--) {
            path.add(pts[i]); pv.add(vis[i]); idx.add(i);
            if (vis[i] < 0.05F) break;                       // daqui para baixo ainda não saiu do chão
        }
        List<Link> out = new ArrayList<>();
        if (path.size() < 2 || step <= 0F) return out;
        float[] acc = lengths(path);
        float total = acc[acc.length - 1];
        for (int j = 0; j < MAX_LINKS && j * step <= total + 0.05F; j++) {
            float s = j * step;
            int seg = segment(acc, s);
            float u = fraction(acc, seg, s);
            float v = pv.get(seg) + (pv.get(seg + 1) - pv.get(seg)) * u;
            if (v < 0.05F) continue;
            float[] p = point(path, acc, s);
            // tangente aponta da base para a ponta
            float[] t = normalize(sub(point(path, acc, Math.max(0F, s - step * 0.5F)), point(path, acc, Math.min(total, s + step * 0.5F))), 0F, 1F, 0F);
            out.add(link(p, t, false, j % 2 == 1, v, idx.get(u < 0.5F ? seg : seg + 1), j));
        }
        return out;
    }

    /** Anel fechado em volta do corpo. count precisa ser par (senão dois elos vizinhos ficam no mesmo plano). */
    public static List<Link> closed(float[][] pts, float[] vis, int count) {
        List<float[]> path = new ArrayList<>(List.of(pts));
        path.add(pts[0]);
        float[] acc = lengths(path);
        float total = acc[acc.length - 1];
        List<Link> out = new ArrayList<>();
        if (total < 0.001F || count < 2) return out;
        float step = total / count;
        for (int j = 0; j < count; j++) {
            float s = j * step;
            int seg = segment(acc, s);
            float u = fraction(acc, seg, s);
            int a = seg % pts.length, b = (seg + 1) % pts.length;
            float v = vis[a] + (vis[b] - vis[a]) * u;
            if (v < 0.05F) continue;
            float[] p = point(path, acc, s);
            float[] t = normalize(sub(point(path, acc, (s + step * 0.5F) % total), point(path, acc, (s - step * 0.5F + total) % total)), 1F, 0F, 0F);
            out.add(link(p, t, true, j % 2 == 1, v, u < 0.5F ? a : b, j));
        }
        return out;
    }

    /** Quantos elos (par) cabem num anel com esses pontos. */
    public static int ringCount(float[][] pts, float pitch) {
        List<float[]> path = new ArrayList<>(List.of(pts));
        path.add(pts[0]);
        float[] acc = lengths(path);
        return Math.max(6, Math.min(MAX_LINKS, 2 * Math.round(acc[acc.length - 1] / (2F * pitch))));
    }

    static Link link(float[] p, float[] t, boolean ring, boolean odd, float vis, int ref, int index) {
        float[] radial = normalize(new float[]{p[0], 0F, p[2]}, 1F, 0F, 0F);
        float[] up = radial;
        if (!ring) {
            float w = Math.abs(t[1]);
            up = normalize(new float[]{radial[0] * w, 1F - w, radial[2] * w}, 0F, 1F, 0F);
        }
        float d = up[0] * t[0] + up[1] * t[1] + up[2] * t[2];
        float[] nn = normalize(new float[]{up[0] - t[0] * d, up[1] - t[1] * d, up[2] - t[2] * d}, -t[1], t[0], 0F);
        float[] side = cross(nn, t);
        if (odd) { float[] old = side; side = nn; nn = new float[]{-old[0], -old[1], -old[2]}; }
        return new Link(p, side, nn, t, vis, ref, index);
    }

    private static float[] sub(float[] a, float[] b) { return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static float[] cross(float[] a, float[] b) { return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    private static float[] normalize(float[] a, float fx, float fy, float fz) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        if (l > 1e-5F) return new float[]{a[0] / l, a[1] / l, a[2] / l};
        float f = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        return f > 1e-5F ? new float[]{fx / f, fy / f, fz / f} : new float[]{0F, 0F, 1F};
    }
    private static float[] lengths(List<float[]> path) {
        float[] acc = new float[path.size()];
        for (int i = 1; i < acc.length; i++) {
            float[] d = sub(path.get(i), path.get(i - 1));
            acc[i] = acc[i - 1] + (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        }
        return acc;
    }
    private static int segment(float[] acc, float s) { int i = 0; while (i < acc.length - 2 && acc[i + 1] < s) i++; return i; }
    private static float fraction(float[] acc, int seg, float s) {
        float l = acc[seg + 1] - acc[seg];
        return l < 1e-5F ? 0F : Math.max(0F, Math.min(1F, (s - acc[seg]) / l));
    }
    private static float[] point(List<float[]> path, float[] acc, float s) {
        int i = segment(acc, s);
        float u = fraction(acc, i, s);
        float[] a = path.get(i), b = path.get(i + 1);
        return new float[]{a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u};
    }
    private HellChainsLayout() {}
}
