package br.com.nymora.runas.client;

import br.com.nymora.runas.Runas;
import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.Constant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Color;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid=Runas.ID,value=Dist.CLIENT)
public final class PhotonPreview {
    private static long next;

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        var mods=ModList.get();
        if(!mods.isLoaded("photon") || !mods.isLoaded("ldlib2"))return;
        Ascension.pulse=PhotonPreview::pulse;
        event.getDispatcher().register(Commands.literal("nymora_fx").executes(ctx->{
            var mc=Minecraft.getInstance();
            if(mc.level==null || !(mc.hitResult instanceof BlockHitResult hit)
                    || hit.getType()!=HitResult.Type.BLOCK){
                ctx.getSource().sendFailure(Component.literal("Mire em um bloco para testar o efeito."));
                return 0;
            }
            long now=net.minecraft.Util.getMillis();
            if(now<next)return 0;
            next=now+2000;
            Preview.play(mc,hit);
            return 1;
        }));
    }

    private static boolean failed;
    private static final class Available {
        static final boolean loaded=ModList.get().isLoaded("photon")&&ModList.get().isLoaded("ldlib2");
    }

    static Runnable pulse(Minecraft mc,net.minecraft.world.phys.Vec3 center,int stage,int ticks){
        if(failed||!Visuals.PHOTON.get()||!Available.loaded||mc.level==null||mc.player==null)return null;
        int range=Visuals.range();
        if(mc.player.distanceToSqr(center)>range*range)return null;
        try{
            return Preview.ritual(mc,center,stage,ticks);
        }catch(LinkageError|RuntimeException ex){
            failed=true;
            com.mojang.logging.LogUtils.getLogger().warn("Photon indisponível. Mantendo efeitos nativos.",ex);
            return null;
        }
    }

    // Keep optional library types out of the event subscriber signatures.
    private static final class Preview {
        static Runnable ritual(Minecraft mc,net.minecraft.world.phys.Vec3 center,int stage,int ticks){
            var fx=new FX();
            fx.setFxLocation(Runas.id("travessia_"+stage));
            if(ticks<6)return null;
            int count=stage==AnchorMarks.PHOTON_STAGE?4:stage==3?Visuals.density():Math.max(3,Visuals.density()/3);
            if(Visuals.REDUCED.get())count=Math.max(3,count/2);
            // Counter-rotating streams share the profile's original particle budget.
            int inner=stage>=2&&count>=10?count/3:0;
            stream(fx,stage,ticks,count-inner,false);
            if(inner>0)stream(fx,stage,ticks,inner,true);
            var pos=net.minecraft.core.BlockPos.containing(center);
            var offset=center.subtract(pos.getCenter());
            float height=stage==1?1.52f:stage==3?2.08f:.09f;
            var effect=new BlockEffectExecutor(fx,mc.level,pos);
            effect.setOffset(new Vector3f((float)offset.x,(float)offset.y+height,(float)offset.z));
            effect.start();
            var runtime=effect.getRuntime();
            if(runtime==null)return null;
            return ()->{
                try{
                    if(runtime.isAlive())runtime.destroy(true);
                }catch(LinkageError|RuntimeException err){
                    failed=true;
                    com.mojang.logging.LogUtils.getLogger().warn("Falha ao encerrar emissor da viagem.",err);
                }
            };
        }

        private static void stream(FX fx,int stage,int ticks,int budget,boolean inner){
            var emitter=new ParticleEmitter();
            var c=emitter.config;
            var ring=new com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle();
            float radius=switch(stage){case AnchorMarks.PHOTON_STAGE->.19f;case 0->2.92f;case 1->.42f;case 2->.73f;default->.86f;};
            ring.setRadius(radius*(inner?.65f:1));
            ring.setRadiusThickness(stage==0?.05f:.18f);
            c.shape.setShape(ring);
            int burst=Math.min(budget,Math.min(ticks/3,stage==2?20:12));
            int life=Math.min(ticks-burst,switch(stage){case 0->32;case 1->35;default->46;});
            c.setLooping(false);
            c.setDuration(burst);
            c.setMaxParticles(budget);
            c.emission.setEmissionRate(new Constant(1));
            c.setStartSpeed(new Constant(0));
            c.setStartLifetime(new Constant(life));
            var motion=c.velocityOverLifetime;
            motion.setEnable(true);
            float distance=switch(stage){case AnchorMarks.PHOTON_STAGE->.04f;case 0->.48f;case 1->-1.36f;case 2->2.22f;default->-1.96f;};
            float angle=switch(stage){case AnchorMarks.PHOTON_STAGE->.12f;case 0->.29f;case 1->-1.18f;case 2->2.18f;default->-1.85f;};
            float rate=20f/life;
            motion.setLinear(new NumberFunction3(0,distance*rate,0));
            motion.setOrbitalMode(com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
            motion.setOrbital(new NumberFunction3(0,angle*rate*(inner?-1:1),0));
            float size=stage==AnchorMarks.PHOTON_STAGE?.085f:stage==3?(inner?.036f:.052f):.026f;
            c.setStartSize(new NumberFunction3(size,size,size));
            c.setStartColor(new Color(Visuals.REDUCED.get()?0x80ffffff:0xe0ffffff));
            var colors=new com.lowdragmc.lowdraglib2.math.GradientColor(
                0x00ffdb96,0xbaffd392,inner||stage==1?0xfffffae9:0xffffe5b6,
                stage==3?0xaaffca83:0xbbfff1cb,0x00ffeacc);
            c.colorOverLifetime.setEnable(true);
            c.colorOverLifetime.setColor(new com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient(colors));
            fx.getFxData().objects().add(emitter);
        }

        static void play(Minecraft mc,BlockHitResult hit){
            var fx=new FX();
            fx.setFxLocation(Runas.id("teste_ambar"));
            var emitter=new ParticleEmitter();
            var config=emitter.config;
            config.setLooping(false);
            config.setDuration(12);
            config.setMaxParticles(24);
            config.emission.setEmissionRate(new Constant(2));
            config.setStartLifetime(new Constant(18));
            config.setStartSpeed(new Constant(.045f));
            config.setStartSize(new NumberFunction3(.1f,.1f,.1f));
            config.setStartColor(new Color(0xffffd58a));
            fx.getFxData().objects().add(emitter);
            var pos=hit.getBlockPos();
            var effect=new BlockEffectExecutor(fx,mc.level,pos);
            var offset=hit.getLocation().subtract(pos.getCenter());
            effect.setOffset(new Vector3f((float)offset.x,(float)offset.y+.08f,(float)offset.z));
            effect.start();
        }
    }
}
