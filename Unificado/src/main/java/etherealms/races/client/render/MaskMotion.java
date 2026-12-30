package etherealms.races.client.render;

import etherealms.races.race.MaskState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Pose da máscara Oni. A fonte é o clipe Blender contínuo (MaskBlenderClip).
 * Se o JSON não carregar, cai na curva antiga V3.2 para não deixar o jogador sem pose.
 */
public final class MaskMotion {
    static final class Curve {
        final float[] t, v;
        Curve(float... tv) { int n = tv.length / 2; t = new float[n]; v = new float[n]; for (int i = 0; i < n; i++) { t[i] = tv[2 * i]; v[i] = tv[2 * i + 1]; } }
        float at(float x) {
            int n = t.length;
            if (x <= t[0]) return v[0];
            if (x >= t[n - 1]) return v[n - 1];
            int i = 0; while (i < n - 2 && t[i + 1] <= x) i++;
            float h = t[i + 1] - t[i], u = (x - t[i]) / h, u2 = u * u, u3 = u2 * u;
            return (2 * u3 - 3 * u2 + 1) * v[i] + (u3 - 2 * u2 + u) * h * sl(i) + (-2 * u3 + 3 * u2) * v[i + 1] + (u3 - u2) * h * sl(i + 1);
        }
        private float sl(int i) { int n = t.length; return i <= 0 ? (v[1] - v[0]) / (t[1] - t[0]) : i >= n - 1 ? (v[n - 1] - v[n - 2]) / (t[n - 1] - t[n - 2]) : (v[i + 1] - v[i - 1]) / (t[i + 1] - t[i - 1]); }
    }
    private static final float END = MaskState.LEN;
    private static float d(float deg) { return deg * Mth.DEG_TO_RAD; }
    private static final Curve LGX = new Curve(0, 0, .28F, .10F, .43F, .14F, .61F, .06F, 1.40F, 0, 1.65F, -.32F, 1.87F, -.08F, 2.18F, -.10F, 2.65F, -.04F, END, 0);
    private static final Curve LGZ = new Curve(0, 0, .28F, .08F, .43F, .12F, 1.40F, .02F, 1.65F, .34F, 1.87F, .46F, 2.18F, .42F, 2.65F, .28F, END, 0);
    private static final float[] AR = new float[3], AL = new float[3];

    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }
    public static float headPitch(float s) { return MaskPath.headPitch(s); }
    static float shakeEnv(float s) {
        if (s < MaskState.ROAR) return 0F;
        if (s < MaskState.ROAR + 0.08F) return (s - MaskState.ROAR) / 0.08F;
        if (s <= MaskState.HOLD_END) return 1F;
        if (s < MaskState.HOLD_END + 0.22F) return 1F - (s - MaskState.HOLD_END) / 0.22F;
        return 0F;
    }

    public static void apply(PlayerModel<?> m, float s) {
        if (MaskBlenderClip.ready()) { applyClip(m, s, false); return; }
        float w = smooth(s / 0.10F) * smooth((END - s) / 0.25F);
        float sh = shakeEnv(s), ph = Mth.PI * (s - MaskState.ROAR) / 0.05F, wv = Mth.cos(ph), wq = Mth.cos(ph + Mth.PI * 0.5F);
        float a = MaskPath.bodyPitch(s), hx = MaskPath.headPitch(s), lgx = LGX.at(s), lgz = LGZ.at(s);
        m.body.xRot += a; m.body.zRot += 0.018F * sh * wq;
        m.head.xRot += hx; m.head.zRot += 0.016F * sh * wv;
        float drop = 12F * (1F - Mth.cos(lgz * w) * Mth.cos(lgx * w));
        float up = drop + 12F * (1F - Mth.cos(a));
        m.head.y += up; m.body.y += up; m.rightArm.y += up; m.leftArm.y += up;
        m.rightLeg.y += drop; m.leftLeg.y += drop;
        m.rightLeg.z += 10F * Mth.sin(a); m.leftLeg.z += 10F * Mth.sin(a);
        MaskPath.arm(s, true, AR);
        MaskPath.arm(s, false, AL);
        m.rightArm.xRot = lerp(m.rightArm.xRot, AR[0] + 0.02F * sh * wq, w);
        m.leftArm.xRot  = lerp(m.leftArm.xRot,  AL[0] - 0.02F * sh * wq, w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, AR[1], w);
        m.leftArm.yRot  = lerp(m.leftArm.yRot,  AL[1], w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, AR[2] + 0.03F * sh * wv, w);
        m.leftArm.zRot  = lerp(m.leftArm.zRot,  AL[2] - 0.03F * sh * wv, w);
        m.rightLeg.xRot = lerp(m.rightLeg.xRot, lgx, w); m.leftLeg.xRot = lerp(m.leftLeg.xRot, lgx, w);
        m.rightLeg.zRot = lerp(m.rightLeg.zRot, lgz, w); m.leftLeg.zRot = lerp(m.leftLeg.zRot, -lgz, w);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }

    private static final Curve OHX = new Curve(0, 0, .20F, d(8), .55F, d(4), MaskState.OFF, 0);
    public static void applyOff(PlayerModel<?> m, float t) {
        if (MaskBlenderClip.ready()) { applyClip(m, MaskState.LEN + t, true); return; }
        float w = smooth(t / 0.08F) * smooth((MaskState.OFF - t) / 0.18F);
        float clock = MaskState.LEN + t;
        m.head.xRot += OHX.at(t) * w; m.body.xRot += d(6) * w;
        MaskPath.arm(clock, true, AR);
        MaskPath.arm(clock, false, AL);
        m.rightArm.xRot = lerp(m.rightArm.xRot, AR[0], w); m.rightArm.yRot = lerp(m.rightArm.yRot, AR[1], w); m.rightArm.zRot = lerp(m.rightArm.zRot, AR[2], w);
        m.leftArm.xRot = lerp(m.leftArm.xRot, AL[0], w); m.leftArm.yRot = lerp(m.leftArm.yRot, AL[1], w); m.leftArm.zRot = lerp(m.leftArm.zRot, AL[2], w);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body); m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
    }
    private static void applyClip(PlayerModel<?> m, float clock, boolean off) {
        MaskBlenderClip.Frame f = MaskBlenderClip.at(clock);
        if (f == null) return;
        float w = off ? smooth((clock - MaskState.LEN) / 0.08F) * smooth((MaskState.LEN + MaskState.OFF - clock) / 0.18F)
                      : smooth(clock / 0.10F) * smooth((MaskState.LEN - clock) / 0.25F);
        float sh = shakeEnv(Math.min(clock, MaskState.LEN)), ph = Mth.PI * (clock - MaskState.ROAR) / 0.05F, wv = Mth.cos(ph), wq = Mth.cos(ph + Mth.PI * 0.5F);
        m.body.xRot = lerp(m.body.xRot, f.body[0] * Mth.DEG_TO_RAD, w);
        m.body.yRot = lerp(m.body.yRot, f.body[1] * Mth.DEG_TO_RAD, w);
        m.body.zRot = lerp(m.body.zRot, f.body[2] * Mth.DEG_TO_RAD + 0.018F * sh * wq, w);
        m.head.xRot = lerp(m.head.xRot, f.head[0] * Mth.DEG_TO_RAD, w);
        m.head.yRot = lerp(m.head.yRot, f.head[1] * Mth.DEG_TO_RAD, w);
        m.head.zRot = lerp(m.head.zRot, f.head[2] * Mth.DEG_TO_RAD + 0.016F * sh * wv, w);
        float up = f.crouch * w;
        m.head.y += up; m.body.y += up; m.rightArm.y += up; m.leftArm.y += up;
        m.rightArm.xRot = lerp(m.rightArm.xRot, f.rarm[0], w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, f.rarm[1], w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, f.rarm[2] + 0.03F * sh * wv, w);
        m.leftArm.xRot = lerp(m.leftArm.xRot, f.larm[0], w);
        m.leftArm.yRot = lerp(m.leftArm.yRot, f.larm[1], w);
        m.leftArm.zRot = lerp(m.leftArm.zRot, f.larm[2] - 0.03F * sh * wv, w);
        m.rightLeg.xRot = lerp(m.rightLeg.xRot, f.rleg[0] * Mth.DEG_TO_RAD, w);
        m.rightLeg.zRot = lerp(m.rightLeg.zRot, f.rleg[1] * Mth.DEG_TO_RAD, w);
        m.leftLeg.xRot = lerp(m.leftLeg.xRot, f.lleg[0] * Mth.DEG_TO_RAD, w);
        m.leftLeg.zRot = lerp(m.leftLeg.zRot, f.lleg[1] * Mth.DEG_TO_RAD, w);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    private MaskMotion() {}
}
