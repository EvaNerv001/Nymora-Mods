package br.com.nymora.events;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.Tags;

@EventBusSubscriber(modid="nymora_events",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class ClientHooks {
    private static final RandomSource RANDOM=RandomSource.create();
    private static int cooldown, biomeTicks, soundTicks;
    private static double forestTarget;
    private static ClientLevel previousLevel;
    private static boolean previousBlood;
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        ClientEventState.reset(); cooldown=0; biomeTicks=0; soundTicks=0; previousLevel=null; previousBlood=false; AtmosphereState.reset();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        ClientLevel level=mc.level;
        if(level==null || mc.player==null){ AtmosphereState.reset(); previousLevel=null; return; }
        if(mc.isPaused())return;
        boolean changed = previousLevel != level;
        if(changed){ previousLevel=level; biomeTicks=0; soundTicks=0; previousBlood=false; AtmosphereState.reset(); }
        if(biomeTicks--<=0){
            biomeTicks=19;
            int count=0, wooded=0;
            BlockPos center=mc.player.blockPosition();
            if(level.dimensionType().hasSkyLight()){
                for(int dx=-16;dx<=16;dx+=16)for(int dz=-16;dz<=16;dz+=16){
                    BlockPos pos=center.offset(dx,0,dz);
                    if(!level.hasChunkAt(pos))continue;
                    var biome=level.getBiome(pos); count++;
                    if(biome.is(Tags.Biomes.IS_FOREST) || biome.is(BiomeTags.IS_FOREST) ||
                       biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA))wooded++;
                }
            }
            forestTarget=count==0?0:wooded/(double)count;
        }
        AtmosphereState.tick(forestTarget,AtmosphereConfig.MIST_SCALE.get(),changed);
        if(mc.player.isSpectator() || mc.player.isUnderWater())return;
        updateSound(mc,level);
        int detail=AtmosphereConfig.DETAIL.get();
        if(detail==0 || mc.options.particles().get()==ParticleStatus.MINIMAL)return;
        if(mc.options.particles().get()==ParticleStatus.DECREASED)detail=1;
        if(++cooldown<AtmosphereBudget.interval(detail))return;
        cooldown=0;
        boolean nether=level.dimension()==Level.NETHER;
        boolean end=level.dimension()==Level.END;
        boolean sky=level.dimensionType().hasSkyLight();
        boolean blood=ClientEventState.active()>0.0 && ClientEventState.progress()>0.45 && ClientEventState.exit()<0.9;
        // Local work only. Sample one fixed world position per interval, never scan chunks.
        double angle=RANDOM.nextDouble()*Math.PI*2;
        double radius=6+RANDOM.nextDouble()*11;
        double x=mc.player.getX()+Math.cos(angle)*radius;
        double z=mc.player.getZ()+Math.sin(angle)*radius;
        BlockPos start=BlockPos.containing(x,mc.player.getY()+3,z);
        if(!level.hasChunkAt(start))return;
        var biome=level.getBiome(start);
        boolean forest=biome.is(Tags.Biomes.IS_FOREST) || biome.is(BiomeTags.IS_FOREST) ||
            biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA);
        double vx=(RANDOM.nextDouble()-0.5)*0.016;
        double vz=(RANDOM.nextDouble()-0.5)*0.016;
        if(sky && !nether && !end && forest && detail>=2 && AtmosphereConfig.GROUND_MIST.get() && RANDOM.nextFloat()<0.3f && !(blood && RANDOM.nextFloat()<0.35f)){
            BlockPos ground=findOpenGround(level,start);
            if(ground!=null && level.getBrightness(LightLayer.SKY,ground)>=4){
                level.addParticle(AtmosphereParticles.MIST.get(),x,ground.getY()+0.32+RANDOM.nextDouble()*0.55,z,vx,0.002,vz);
                if(detail>=2 && AtmosphereConfig.SPORES.get() && RANDOM.nextFloat()<0.20)
                    level.addParticle(AtmosphereParticles.SPORE.get(),x,ground.getY()+1.1,z,vx,0.008,vz);
            }
        } else if((nether || blood) && AtmosphereConfig.ASH.get()){
            BlockPos air=BlockPos.containing(x,mc.player.getY()+RANDOM.nextDouble()*4,z);
            if(level.isEmptyBlock(air))level.addParticle(AtmosphereParticles.ASH.get(),x,air.getY()+0.4,z,vx,-0.006,vz);
        } else if(end && AtmosphereConfig.SPORES.get()){
            BlockPos air=BlockPos.containing(x,mc.player.getY()+RANDOM.nextDouble()*3,z);
            if(level.isEmptyBlock(air))level.addParticle(AtmosphereParticles.SPORE.get(),x,air.getY()+0.4,z,vx,0.006,vz);
        }
    }
    private static void updateSound(Minecraft mc,ClientLevel level){
        boolean blood=ClientEventState.active()>0.0 && level.dimension()==Level.OVERWORLD;
        if(!AtmosphereConfig.AMBIENT_SOUND.get()){previousBlood=blood;return;}
        SoundEvent sound=null;
        if(blood && !previousBlood){sound=AtmosphereSounds.ECLIPSE.get(); soundTicks=280;}
        previousBlood=blood;
        if(sound==null && --soundTicks<=0){
            soundTicks=240+RANDOM.nextInt(160);
            if(level.dimension()==Level.NETHER)sound=AtmosphereSounds.ASH_WIND.get();
            else if(level.dimension()==Level.END)sound=AtmosphereSounds.END_WIND.get();
            else if(level.dimensionType().hasSkyLight() && AtmosphereState.forest()>0.35)sound=AtmosphereSounds.FOREST_WIND.get();
        }
        if(sound!=null)level.playLocalSound(mc.player.getX(),mc.player.getY(),mc.player.getZ(),sound,
            SoundSource.AMBIENT,AtmosphereConfig.AMBIENT_VOLUME.get().floatValue(),0.94f+RANDOM.nextFloat()*0.12f,false);
    }
    private static BlockPos findOpenGround(ClientLevel level,BlockPos start){
        for(int i=0;i<=10;i++){
            BlockPos p=start.below(i), below=p.below();
            if(p.getY()<=level.getMinBuildHeight())return null;
            if(!level.isEmptyBlock(p) || !level.isEmptyBlock(p.above()))continue;
            var floor=level.getBlockState(below);
            if(!floor.is(BlockTags.LEAVES) && floor.isFaceSturdy(level,below,Direction.UP))return p;
        }
        return null;
    }
}
