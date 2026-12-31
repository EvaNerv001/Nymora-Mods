package br.com.nymora.runas.client;

import br.com.nymora.runas.RuneNet;
import br.com.nymora.runas.Runas;
import br.com.nymora.runas.SpiritPath;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Owner-only destination marks. Never creates or modifies a world block. */
final class AnchorMarks {
    private static final net.minecraft.resources.ResourceLocation MARK=Runas.id("textures/ritual/anchor_mark.png");
    private static List<RuneNet.Anchor> points=List.of();
    static final int PHOTON_STAGE=4;
    private static long start;
    private static Runnable stop;
    static void receive(RuneNet.Anchors packet){
        clear();
        points=List.copyOf(packet.points());
        start=net.minecraft.Util.getMillis();
    }
    static void clear(){
        points=List.of();
        if(stop!=null)stop.run();
        stop=null;
    }
    static void render(PoseStack ps,Vec3 camera,ClientLevel level,MultiBufferSource buffer){
        var mc=Minecraft.getInstance();
        if(points.isEmpty()||mc.player==null)return;
        long age=net.minecraft.Util.getMillis()-start;
        if(age>=2200){clear();return;}
        String dim=level.dimension().location().toString();
        int range=Math.min(32,Visuals.range());
        for(var point:points){
            if(!dim.equals(point.dimension())||!Double.isFinite(point.x())||!Double.isFinite(point.y())||!Double.isFinite(point.z()))continue;
            BlockPos cell=BlockPos.containing(point.x(),point.y(),point.z());
            if(!level.hasChunkAt(cell))continue;
            double x=cell.getX()+.5,z=cell.getZ()+.5,y=point.y()+.025;
            if(camera.distanceToSqr(x,y,z)>range*range)continue;
            if(stop==null&&age<200){
                stop=Ascension.pulse.play(mc,new Vec3(x,y,z),PHOTON_STAGE,12);
                if(stop==null)stop=()->{};
            }
            float alpha=age<200?SpiritPath.smoother(age/200f):1-SpiritPath.smoother((age-200)/2000f);
            ps.pushPose();
            try{
                ps.translate(x-camera.x,y-camera.y,z-camera.z);
                CircleRenderer.horizontal(ps,buffer,MARK,.46f,alpha);
            }finally{ps.popPose();}
        }
    }
}
