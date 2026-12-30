package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.entity.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.joml.Vector3f;

/** Corte de energia roxo em pixel art (4 quadros): voa na direção do disparo, com a ponta do arco apontando para o alvo. */
public final class ShadowSlashParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private ShadowSlashParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites; xd = vx; yd = vy; zd = vz; lifetime = 15; quadSize = 1.1F; hasPhysics = false; gravity = 0F;
        setSpriteFromAge(sprites);
    }
    @Override public void tick() {
        xo = x; yo = y; zo = z;
        if (age++ >= lifetime) { remove(); return; }
        x += xd; y += yd; z += zd;
        setSpriteFromAge(sprites);
        alpha = age > lifetime - 4 ? (lifetime - age) / 4F : 1F;
    }
    @Override public void render(VertexConsumer vc, Camera cam, float pt) {
        Vec3 cp = cam.getPosition();
        float px = (float) (Mth.lerp(pt, xo, x) - cp.x), py = (float) (Mth.lerp(pt, yo, y) - cp.y), pz = (float) (Mth.lerp(pt, zo, z) - cp.z);
        Vector3f left = cam.getLeftVector(), up = cam.getUpVector();
        double vl = -(xd * left.x + yd * left.y + zd * left.z), vu = xd * up.x + yd * up.y + zd * up.z, len = Math.hypot(vl, vu);
        if (len < 1e-4) { vl = 1; vu = 0; len = 1; }
        vl /= len; vu /= len;
        float s = quadSize * (1F + age * 0.025F);
        float fx = (float) (-left.x * vl + up.x * vu) * s, fy = (float) (-left.y * vl + up.y * vu) * s, fz = (float) (-left.z * vl + up.z * vu) * s;   // frente (ponta do arco)
        float sx = (float) (-left.x * -vu + up.x * vl) * s, sy = (float) (-left.y * -vu + up.y * vl) * s, sz = (float) (-left.z * -vu + up.z * vl) * s;   // lado
        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1(); int light = getLightColor(pt);
        vc.addVertex(px - fx - sx, py - fy - sy, pz - fz - sz).setUv(u0, v1).setColor(rCol, gCol, bCol, alpha).setLight(light);
        vc.addVertex(px - fx + sx, py - fy + sy, pz - fz + sz).setUv(u0, v0).setColor(rCol, gCol, bCol, alpha).setLight(light);
        vc.addVertex(px + fx + sx, py + fy + sy, pz + fz + sz).setUv(u1, v0).setColor(rCol, gCol, bCol, alpha).setLight(light);
        vc.addVertex(px + fx - sx, py + fy - sy, pz + fz - sz).setUv(u1, v1).setColor(rCol, gCol, bCol, alpha).setLight(light);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public int getLightColor(float partial) { return 0xF000F0; }
    public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(ModParticles.SHADOW_SLASH.get(), sprites -> (type, level, x, y, z, vx, vy, vz) -> new ShadowSlashParticle(level, x, y, z, vx, vy, vz, sprites));
    }
}
