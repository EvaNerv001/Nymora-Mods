package etherealms.races.client.render;

import etherealms.races.network.NagaBitePacket;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Executado na thread cliente. O impacto fica no alvo enquanto a Nagá recua. */
public final class NagaVenomFx {
    private NagaVenomFx() {}

    public static void play(Entity e,int phase) {
        Vec3 front=Vec3.directionFromRotation(0,e.getYRot());
        Vec3 side=new Vec3(-front.z,0,front.x);
        switch(phase) {
            case NagaBitePacket.CHARGE -> emit(e,"charge",front.scale(.26).add(0,e.getEyeHeight()-.14,0),5);
            case NagaBitePacket.DRIVE -> {
                for(int sign : new int[]{-1,1})
                    emit(e,"drive",side.scale(.34*sign).add(0,.42,0),7);
            }
            case NagaBitePacket.FANG, NagaBitePacket.FANG_BACK, NagaBitePacket.FANG_LEFT, NagaBitePacket.FANG_RIGHT -> {
                if(e instanceof net.minecraft.world.entity.LivingEntity target) VenomMarkLayer.start(target,phase);
                emit(e,"fang",new Vec3(0,e.getBbHeight()*.66,0),18);
            }
            case NagaBitePacket.LAND -> emit(e,"coil",new Vec3(0,.09,0),9);
        }
    }

    private static void emit(Entity e,String path,Vec3 offset,int count) {
        if(MaskPhotonFx.play(e,"naga/"+path,offset,false)) return;
        var dust=new DustParticleOptions(new Vector3f(.39f,1f,.18f),.72f);
        Vec3 at=e.position().add(offset);
        for(int i=0;i<count;i++) {
            double angle=i*2*Math.PI/count;
            e.level().addParticle(dust,at.x+.16*Math.sin(angle),at.y,at.z+.16*Math.cos(angle),
                .12*Math.sin(angle),.05,.12*Math.cos(angle));
        }
    }
}
