package br.com.nymora.events;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid="nymora_events", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class ClientParticles {
    enum Kind { MIST, ASH, SPORE }
    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(AtmosphereParticles.MIST.get(), sprites -> new Provider(sprites, Kind.MIST));
        e.registerSpriteSet(AtmosphereParticles.ASH.get(), sprites -> new Provider(sprites, Kind.ASH));
        e.registerSpriteSet(AtmosphereParticles.SPORE.get(), sprites -> new Provider(sprites, Kind.SPORE));
    }
    record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level,
            double x,double y,double z,double vx,double vy,double vz) {
            return new Drift(level,x,y,z,vx,vy,vz,sprites,kind);
        }
    }
    static final class Drift extends TextureSheetParticle {
        private final float opacity;
        Drift(ClientLevel level,double x,double y,double z,double vx,double vy,double vz,SpriteSet sprites,Kind kind) {
            super(level,x,y,z);
            this.xd=vx; this.yd=vy; this.zd=vz;
            this.gravity=0.0f; this.friction=0.99f;
            this.hasPhysics=true;
            this.pickSprite(sprites);
            this.lifetime=switch(kind) {case MIST -> 65+random.nextInt(40); case ASH -> 50+random.nextInt(35); case SPORE -> 45+random.nextInt(35);};
            this.quadSize=switch(kind) {case MIST -> 0.55f+random.nextFloat()*0.45f; case ASH -> 0.045f+random.nextFloat()*0.035f; case SPORE -> 0.055f+random.nextFloat()*0.045f;};
            this.opacity=switch(kind) {case MIST -> 0.34f; case ASH -> 0.62f; case SPORE -> 0.76f;};
            this.alpha=0.0f;
            if (level.dimension()==Level.END && kind==Kind.SPORE) setColor(0.76f,0.57f,1.0f);
            else if (ClientEventState.active()>0.0 && kind==Kind.MIST) {
                float blood=(float)(ClientEventState.progress()*(1.0-ClientEventState.exit()));
                setColor(1.0f,1.0f-0.32f*blood,1.0f-0.26f*blood);
            }
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override public void tick(){
            super.tick();
            float f=age/(float)Math.max(1,lifetime);
            alpha=opacity*Math.min(1.0f,Math.min(f*5.0f,(1.0f-f)*4.0f));
        }
    }
}
