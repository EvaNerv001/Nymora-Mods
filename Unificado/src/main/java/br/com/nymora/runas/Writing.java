package br.com.nymora.runas;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;

public final class Writing {
    public static boolean floor(net.minecraft.world.level.Level level,BlockPos center){
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            if(x*x+z*z>12)continue;
            BlockPos at=center.offset(x,0,z);
            if(!level.hasChunkAt(at)||!level.getWorldBorder().isWithinBounds(at)
                ||!level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)
                ||!level.getBlockState(at).getCollisionShape(level,at).isEmpty()
                ||!level.getFluidState(at).isEmpty())return false;
        }
        return true;
    }
    private record Job(ServerLevel level,BlockPos pos,long start,int duration){}
    private static final Map<UUID,Job> jobs=new HashMap<>();
    private static boolean surface(ServerPlayer p,BlockPos pos){
        var l=p.serverLevel();
        if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos)||l.isOutsideBuildHeight(pos)
            ||!l.mayInteract(p,pos)||p.distanceToSqr(Vec3.atBottomCenterOf(pos))>36
            ||!p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem()))return false;
        boolean old=l.getBlockEntity(pos) instanceof CircleEntity c&&c.words()<5;
        if(!old&&!l.isEmptyBlock(pos))return false;
        if(!l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),Direction.UP))return false;
        return floor(l,pos)&&(RitualItem.nearest(l,pos,6)==null||old);
    }
    static boolean begin(ServerPlayer p,BlockPos pos){
        if(!Study.ready(p)){message(p,"Marque a fórmula descoberta no Grimório.");return false;}
        if(!surface(p,pos)){message(p,"Procure um piso firme e livre, longe de outro círculo.");return false;}
        var l=p.serverLevel();
        var job=new Job(l,pos.immutable(),l.getGameTime(),RiteTiming.WRITE.get());
        jobs.put(p.getUUID(),job);
        RuneNet.effect(p,l,Vec3.atBottomCenterOf(pos),RuneNet.WRITE,job.duration,0,job.start);
        return true;
    }
    static void tick(ServerPlayer p){
        var j=jobs.get(p.getUUID());if(j==null)return;
        long age=j.level.getGameTime()-j.start;
        boolean valid=p.serverLevel()==j.level&&p.isAlive()&&p.isUsingItem()&&p.getUseItem().is(Runas.CHISEL.get())
            &&p.getOffhandItem().is(Runas.BOOK.get())&&Study.ready(p)&&(age<j.duration&&age%5!=0||surface(p,j.pos));
        if(valid&&age<j.duration)return;
        jobs.remove(p.getUUID());
        if(valid&&(j.level.getBlockEntity(j.pos) instanceof CircleEntity||j.level.setBlock(j.pos,Runas.CIRCLE.get().defaultBlockState(),3))
            &&j.level.getBlockEntity(j.pos) instanceof CircleEntity c){
            c.complete();
            Travel.completed(p,c);
            j.level.playSound(null,j.pos,Chime.INK_END.sound(),SoundSource.BLOCKS,.48f,1f);
        }else RuneNet.effect(p,j.level,Vec3.atBottomCenterOf(j.pos),RuneNet.STOP,0,0,j.start);
        // Keep the completed gesture latched until release to avoid a second placement.
        if(!valid&&p.isUsingItem()&&p.getUseItem().is(Runas.CHISEL.get()))p.stopUsingItem();
    }
    static boolean drawing(UUID id){return jobs.containsKey(id);}
    static void clear(UUID id){jobs.remove(id);}
    static void stop(){jobs.clear();}
    private static void message(ServerPlayer p,String s){p.displayClientMessage(net.minecraft.network.chat.Component.literal(s),true);}
}
