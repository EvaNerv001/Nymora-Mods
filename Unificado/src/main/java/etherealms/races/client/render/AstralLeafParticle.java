package etherealms.races.client.render;

import etherealms.races.entity.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Folha 2D em pixel art que cai balançando e some. */
public final class AstralLeafParticle extends TextureSheetParticle {
    private final float phase;
    private AstralLeafParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, int kind) {
        super(level, x, y, z);
        int c = etherealms.races.race.LeafKind.rgb(kind);
        setColor(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F);
        pickSprite(sprites);
        lifetime = 30 + random.nextInt(20);
        quadSize = 0.12F + random.nextFloat() * 0.05F;
        phase = random.nextFloat() * 6.28F;
        xd = 0; yd = -0.025; zd = 0;
    }
    @Override public void tick() {
        xo = x; yo = y; zo = z; oRoll = roll;
        if (age++ >= lifetime || onGround) { remove(); return; }
        xd = Mth.sin(age * 0.2F + phase) * 0.018;
        zd = Mth.cos(age * 0.15F + phase) * 0.012;
        roll = Mth.sin(age * 0.2F + phase) * 0.7F;
        move(xd, yd, zd);
        alpha = Math.min(1F, (lifetime - age) / 10F);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public int getLightColor(float partial) { return 0xA000A0; }
    public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(ModParticles.ASTRAL_LEAF.get(), sprites -> (type, level, x, y, z, a, b, c) -> new AstralLeafParticle(level, x, y, z, sprites, (int) Math.round(a)));
    }
}
