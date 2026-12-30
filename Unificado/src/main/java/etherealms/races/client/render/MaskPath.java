package etherealms.races.client.render;

import etherealms.races.race.MaskState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Trajetória da máscara. Com o clipe Blender V22 carregado, centro, escala e braços saem desse arquivo.
 * A curva V3.2 fica só como reserva se o JSON não abrir.
 * Blender X lateral, Y frente negativa, Z cima -> Blockbench X, Y cima, Z = Y do Blender (frente = -Z).
 * A malha held_mask nasce deitada na mão. A face esculpida aponta para +Y local; o giro deixa essa face para fora, o topo para cima e o lado de contato virado ao rosto.
 */
public final class MaskPath {
    private static final float[][] K = {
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
    private static final float[][] V = bake();
    /** Centro da máscara guardada na cintura, já com o giro de 180 do grupo maskoff_waist. */
    private static final float[] STORED = {-6.12F, 12.14F, -8.38F};
    /** Centro da máscara vestida no rosto. */
    private static final float[] FACE = {-0.26F, 26.98F, -4.70F};
    private static final float[] V32_0 = bb(K[0][1], K[0][2], K[0][3]);
    private static final float[] V32_F = bb(0f, -4.8f, 28f);
    private static final float[] ORIGIN = {-6F, 9F, 0F};
    private static final float[] CENTER = {-5.74375F, 9.5F, 1.025F};
    /** Face local +Y para -Z, contato -Y para +Z, topo local -Z para +Y. O eixo X inverte para o giro continuar destro e a face não sair espelhada. */
    private static final float[][] FACE_OUT = {{-1F, 0F, 0F}, {0F, 0F, -1F}, {0F, -1F, 0F}};

    private static float[][] bake() {
        float[][] v = new float[K.length][13];
        for (int i = 0; i < K.length; i++) {
            float[] m = mask(K[i]);
            float[] r = hand(K[i], true), l = hand(K[i], false);
            v[i][0] = m[0]; v[i][1] = m[1]; v[i][2] = m[2]; v[i][3] = K[i][4];
            v[i][4] = K[i][5]; v[i][5] = K[i][6]; v[i][6] = K[i][7];
            v[i][7] = r[0]; v[i][8] = r[1]; v[i][9] = r[2];
            v[i][10] = l[0]; v[i][11] = l[1]; v[i][12] = l[2];
        }
        return v;
    }
    private static float[] mask(float[] k) { return new float[]{k[1], k[2], k[3]}; }
    private static float[] hand(float[] k, boolean right) {
        int o = right ? 8 : 11;
        if (!Float.isNaN(k[o])) return new float[]{k[o], k[o + 1], k[o + 2]};
        float s = k[4];
        return new float[]{k[1] + (right ? -3.5F : 3.5F) * s, k[2] + .15F, k[3]};
    }
    private static float[] bb(float x, float y, float z) { return new float[]{x, z, y}; }

    private static float tangent(int i, int c) {
        if (i <= 0 || i >= K.length - 1) return 0F;
        float a = (V[i][c] - V[i - 1][c]) / (K[i][0] - K[i - 1][0]);
        float b = (V[i + 1][c] - V[i][c]) / (K[i + 1][0] - K[i][0]);
        return a * b > 0F ? 2F * a * b / (a + b) : 0F;
    }
    /** Amostra a V3.2 no tempo de vestir (0..3,4). */
    public static float[] sample(float t) {
        t = Mth.clamp(t, 0F, MaskState.LEN);
        int j = K.length - 2;
        for (int i = 0; i < K.length - 1; i++) if (t <= K[i + 1][0]) { j = i; break; }
        float dt = K[j + 1][0] - K[j][0], u = Mth.clamp((t - K[j][0]) / dt, 0F, 1F), u2 = u * u, u3 = u2 * u;
        float[] o = new float[13];
        for (int c = 0; c < 13; c++) {
            o[c] = (2F * u3 - 3F * u2 + 1F) * V[j][c] + (u3 - 2F * u2 + u) * dt * tangent(j, c)
                 + (-2F * u3 + 3F * u2) * V[j + 1][c] + (u3 - u2) * dt * tangent(j + 1, c);
        }
        return o;
    }
    /** Tempo da V3.2, inclusive na retirada (caminho inverso de volta à cintura). */
    public static float donTime(float t) {
        if (t <= MaskState.LEN) return Math.max(0F, t);
        float off = t - MaskState.LEN;
        if (off <= MaskState.OFF_CUT) return MaskState.PUT;
        float u = Mth.clamp((off - MaskState.OFF_CUT) / (1.12F - MaskState.OFF_CUT), 0F, 1F);
        return MaskState.PUT * (1F - u);
    }
    public static float bodyPitch(float t) {
        MaskBlenderClip.Frame f = MaskBlenderClip.ready() ? MaskBlenderClip.at(t) : null;
        return f != null ? f.body[0] * Mth.DEG_TO_RAD : sample(donTime(t))[4] * Mth.DEG_TO_RAD;
    }
    public static float headPitch(float t) {
        MaskBlenderClip.Frame f = MaskBlenderClip.ready() ? MaskBlenderClip.at(t) : null;
        return f != null ? f.head[0] * Mth.DEG_TO_RAD : sample(donTime(t))[5] * Mth.DEG_TO_RAD;
    }
    public static float crouch(float t) { return sample(donTime(t))[6]; }

    /** Centro da máscara em pixels do Blockbench, saindo da presilha real e chegando no rosto real. */
    public static float[] center(float t) {
        if (MaskBlenderClip.ready()) {
            MaskBlenderClip.Frame f = MaskBlenderClip.at(t);
            if (f != null) return new float[]{f.mask[0], f.mask[1], f.mask[2]};
        }
        float d = donTime(t);
        float[] s = sample(d);
        float[] p = bb(s[0], s[1], s[2]);
        float u = Mth.clamp((d - MaskState.GRAB) / (MaskState.PUT - MaskState.GRAB), 0F, 1F);
        u = u * u * (3F - 2F * u);
        p[0] += (1F - u) * (STORED[0] - V32_0[0]) + u * (FACE[0] - V32_F[0]);
        p[1] += (1F - u) * (STORED[1] - V32_0[1]) + u * (FACE[1] - V32_F[1]);
        p[2] += (1F - u) * (STORED[2] - V32_0[2]) + u * (FACE[2] - V32_F[2]);
        return p;
    }
    /**
     * Alvo da mão rígida. O ponto V3.2 passava perto do ombro e o braço travava ou saltava.
     * A mão direita pega a máscara, as duas acompanham o centro até o rosto, abrem no rugido e voltam ao repouso.
     */
    public static float[] hand(float t, boolean right) {
        float d = donTime(t);
        float side = right ? -1F : 1F;
        float[] rest = {side * 6F, 12F, 0F};
        float[] roar = {side * 11.2F, 19.6F, -1.6F};
        if (d <= 0.001F) return rest;
        if (d < MaskState.GRAB) {
            float[] grab = right ? holdPoint(MaskState.GRAB, true) : rest;
            return mix(rest, grab, smooth(d / MaskState.GRAB));
        }
        if (d <= MaskState.PUT) {
            float[] hold = holdPoint(t, right);
            if (!right && d < 0.43F) return mix(rest, hold, smooth((d - MaskState.GRAB) / (0.43F - MaskState.GRAB)));
            return hold;
        }
        float[] placed = holdPoint(MaskState.PUT, right);
        if (d < MaskState.ROAR) return mix(placed, roar, smooth((d - MaskState.PUT) / (MaskState.ROAR - MaskState.PUT)));
        if (d <= MaskState.HOLD_END) return roar;
        return mix(roar, rest, smooth((d - MaskState.HOLD_END) / (MaskState.LEN - MaskState.HOLD_END)));
    }
    /** Mão ao lado da máscara, um pouco à frente, sem atravessar o ombro. */
    private static float[] holdPoint(float t, boolean right) {
        float[] c = center(t);
        float sc = Math.max(0.45F, sample(donTime(t))[3]);
        float side = right ? -1F : 1F;
        return new float[]{c[0] + side * (2.4F + 1.3F * sc), c[1] - 0.7F, c[2] + 1.2F};
    }
    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float[] mix(float[] a, float[] b, float u) { return new float[]{a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u}; }

    /** Escala do clipe donmask, para o centro compensar o pivô. */
    public static float clipScale(float t) {
        if (MaskBlenderClip.ready()) {
            MaskBlenderClip.Frame f = MaskBlenderClip.at(t);
            if (f != null) {
                if (t < MaskState.GRAB || (t >= MaskState.PUT && t < MaskState.LEN + MaskState.OFF_CUT) || t > MaskState.LEN + 1.12F) return 0F;
                return Math.max(0.45F, f.scale);
            }
        }
        if (t < .27F) return 0F;
        if (t < .28F) return 0F;
        if (t <= .43F) return .45F;
        if (t < .61F) return Mth.lerp((t - .43F) / .18F, .45F, 1F);
        if (t <= 1.38F) return 1F;
        if (t < 1.42F) return Mth.lerp((t - 1.38F) / .04F, 1F, 0F);
        if (t < 3.58F) return 0F;
        if (t < 3.60F) return Mth.lerp((t - 3.58F) / .02F, 0F, 1F);
        if (t <= 4.10F) return 1F;
        if (t < 4.35F) return Mth.lerp((t - 4.10F) / .25F, 1F, .45F);
        if (t < 4.52F) return Mth.lerp((t - 4.35F) / .17F, .45F, 0F);
        return 0F;
    }

    /** Pose suave do braço rígido. Os ângulos são contínuos: a mira ponto a ponto invertia o braço ao passar pelo ombro. */
    private static final float[] ARM_T = {0F, .28F, .55F, .85F, 1.15F, 1.40F, 1.87F, 2.65F, MaskState.LEN};
    private static final float[] ARM_RX_R = {0F, -33F, -72F, -108F, -128F, -142F, -14F, -14F, 0F};
    private static final float[] ARM_RZ_R = {0F, 21F, 26F, 16F, 14F, 14F, 69F, 69F, 0F};
    private static final float[] ARM_RX_L = {0F, 0F, -48F, -92F, -122F, -142F, -14F, -14F, 0F};
    private static final float[] ARM_RZ_L = {0F, 0F, 46F, 34F, 8F, -20F, -69F, -69F, 0F};
    public static void arm(float t, boolean right, float[] out) {
        if (MaskBlenderClip.ready()) {
            MaskBlenderClip.Frame f = MaskBlenderClip.at(t);
            if (f != null) {
                float[] a = right ? f.rarm : f.larm;
                out[0] = a[0]; out[1] = a[1]; out[2] = a[2];
                return;
            }
        }
        float d = donTime(t);
        float[] rx = right ? ARM_RX_R : ARM_RX_L, rz = right ? ARM_RZ_R : ARM_RZ_L;
        int i = 0; while (i < ARM_T.length - 2 && ARM_T[i + 1] <= d) i++;
        float u = smooth((d - ARM_T[i]) / (ARM_T[i + 1] - ARM_T[i]));
        out[0] = (float) Math.toRadians(rx[i] + (rx[i + 1] - rx[i]) * u);
        out[1] = 0F;
        out[2] = (float) Math.toRadians(rz[i] + (rz[i + 1] - rz[i]) * u);
    }

    /** rx, ry, rz contínuos do braço rígido apontando a mão para o alvo. Sem grade de 4°, que deixava o braço aos saltos. */
    public static void aim(ModelPart arm, float px, float py, float pz, float[] target, float[] out) {
        float sx = px + (arm.x - (px < 0F ? -5F : 5F));
        float sy = 22F - (arm.y - 2F);
        float sz = pz + arm.z;
        float dx = target[0] - sx, dy = target[1] - sy, dz = target[2] - sz;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) { out[0] = out[1] = out[2] = 0F; return; }
        dx /= len; dy /= len; dz /= len;
        float s = Mth.clamp(-dz, -1F, 1F);
        float a1 = (float) Math.asin(s);
        float best = 1e9F, brx = 0F, brz = 0F;
        for (int branch = 0; branch < 2; branch++) {
            float a = branch == 0 ? a1 : (a1 >= 0F ? (float) Math.PI - a1 : (float) -Math.PI - a1);
            float ca = Mth.cos(a);
            float b = Math.abs(ca) < 1e-4F ? 0F : (float) Math.atan2(dx / ca, -dy / ca);
            float rx = -a, rz = -b;
            while (rz > Math.PI) rz -= (float) (Math.PI * 2);
            while (rz < -Math.PI) rz += (float) (Math.PI * 2);
            float score = rz * rz + (rx < -3.05F || rx > 0.75F ? 8F : 0F) + (Math.abs(rz) > 2.4F ? 4F : 0F);
            if (score < best) { best = score; brx = rx; brz = rz; }
        }
        out[0] = Mth.clamp(brx, -3.05F, 0.75F); out[1] = 0F; out[2] = Mth.clamp(brz, -2.4F, 2.4F);
    }

    /** Coloca a máscara da mão no caminho do clipe, compensando o braço que a carrega. */
    public static void hold(BbModel.Anim anim, PlayerModel<?> model, float t) {
        hold(anim, model.rightArm, t);
    }
    public static void hold(BbModel.Anim anim, ModelPart rightArm, float t) {
        float sc = clipScale(t);
        if (MaskBlenderClip.ready()) {
            if (sc < .02F) { anim.bone("held_mask", 0F, 0F, 0F, 0F, 0F, 0F, 0F); return; }
        } else if (sc < .02F) return;
        float[] target = center(t);
        target[1] -= rightArm.y - 2F;
        float[] rot = holdRotation(rightArm);
        Vector3f local = orientedCenter(sc, rot);
        float dx = rightArm.x - (-5F), dy = rightArm.y - 2F, dz = rightArm.z;
        Vector3f posed = armPoint(local, dx, dy, dz, rightArm.xRot, rightArm.yRot, rightArm.zRot, -5F, 22F, 0F);
        Vector3f delta = new Vector3f(target[0] - posed.x, target[1] - posed.y, target[2] - posed.z);
        new Quaternionf().rotateZ(-rightArm.zRot).rotateY(rightArm.yRot).rotateX(-rightArm.xRot).transformInverse(delta);
        anim.bone("held_mask", rot[0], rot[1], rot[2], delta.x, delta.y, delta.z, MaskBlenderClip.ready() ? sc : 1F);
    }
    /** Cancela o giro do braço e deixa a máscara em pé, com o lado de contato virado ao corpo. */
    private static float[] holdRotation(ModelPart arm) {
        float[][] held = mul(transpose(armMatrix(arm.xRot, arm.yRot, arm.zRot)), FACE_OUT);
        return eulerZyx(held);
    }
    private static float[][] armMatrix(float x, float y, float z) {
        return mul(rz(-z), mul(ry(y), rx(-x)));
    }
    private static float[] eulerZyx(float[][] h) {
        float sy = Mth.clamp(-h[2][0], -1F, 1F);
        float ry = (float) Math.asin(sy);
        float cy = Mth.cos(ry);
        float rx, rz;
        if (Math.abs(cy) < 1e-5F) {
            rx = 0F;
            rz = (float) Math.atan2(-h[0][1], h[1][1]);
        } else {
            rx = (float) Math.atan2(h[2][1], h[2][2]);
            rz = (float) Math.atan2(h[1][0], h[0][0]);
        }
        return new float[]{rx * Mth.RAD_TO_DEG, ry * Mth.RAD_TO_DEG, rz * Mth.RAD_TO_DEG};
    }
    private static float[][] rx(float a) {
        float c = Mth.cos(a), s = Mth.sin(a);
        return new float[][]{{1F, 0F, 0F}, {0F, c, -s}, {0F, s, c}};
    }
    private static float[][] ry(float a) {
        float c = Mth.cos(a), s = Mth.sin(a);
        return new float[][]{{c, 0F, s}, {0F, 1F, 0F}, {-s, 0F, c}};
    }
    private static float[][] rz(float a) {
        float c = Mth.cos(a), s = Mth.sin(a);
        return new float[][]{{c, -s, 0F}, {s, c, 0F}, {0F, 0F, 1F}};
    }
    private static float[][] mul(float[][] a, float[][] b) {
        float[][] o = new float[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) o[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
        return o;
    }
    private static float[][] transpose(float[][] m) {
        return new float[][]{{m[0][0], m[1][0], m[2][0]}, {m[0][1], m[1][1], m[2][1]}, {m[0][2], m[1][2], m[2][2]}};
    }
    private static Vector3f orientedCenter(float sc, float[] deg) {
        Vector3f rel = new Vector3f(CENTER[0] - ORIGIN[0], CENTER[1] - ORIGIN[1], CENTER[2] - ORIGIN[2]);
        new Quaternionf().rotateZ(deg[2] * Mth.DEG_TO_RAD).rotateY(deg[1] * Mth.DEG_TO_RAD).rotateX(deg[0] * Mth.DEG_TO_RAD).transform(rel);
        rel.mul(sc);
        return new Vector3f(ORIGIN[0] + rel.x, ORIGIN[1] + rel.y, ORIGIN[2] + rel.z);
    }
    private static Vector3f armPoint(Vector3f p, float dx, float dy, float dz, float rx, float ry, float rz, float px, float py, float pz) {
        Vector3f q = new Vector3f(p.x + dx, p.y - dy, p.z + dz);
        Vector3f piv = new Vector3f(px + dx, py - dy, pz + dz);
        q.sub(piv);
        new Quaternionf().rotateZ(-rz).rotateY(ry).rotateX(-rx).transform(q);
        return q.add(piv);
    }
    private MaskPath() {}
}
