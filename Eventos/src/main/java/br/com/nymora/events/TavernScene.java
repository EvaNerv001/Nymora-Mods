package br.com.nymora.events;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Physical footprint of the tavern scene drawn around the Demônia. Both sides derive it from the
 * villager's synced scene marker (yaw and table height), so it needs no extra entities or blocks
 * and always matches what DemonRenderer draws.
 */
public final class TavernScene {
    public static final String MARKER="nymora:duel:",PROP="nymora:prop:";

    /** Role of a marked table prop ("nt_cup0", "nt_deck", "nt_card", "cupd"), or null. */
    public static String prop(Entity entity){
        if(entity==null||!entity.hasCustomName())return null;
        String tag=entity.getCustomName().getStyle().getInsertion();
        return tag!=null&&tag.startsWith(PROP)?tag.substring(PROP.length()):null;
    }
    // Extents in blocks, measured from demon_v04.json with the transforms used by DemonModel.scene:
    // oak_table spans x ±11.5 px (×0.09) and z -18.245..-8.555 px (×0.194, +1.1); the chair mesh
    // spans x ±5.2 px and z -8.85..3.55 px (×0.072) and is 16.1 px tall over a 6.32 px seat.
    private static final double TABLE_SIDE=1.035,TABLE_NEAR=.56,TABLE_FAR=2.44;
    private static final double CHAIR_SIDE=.374,CHAIR_FAR=3.18,CHAIR_MESH_TOP=16.1/6.32;
    private static final double DEMON_SIDE=.45,DEMON_BACK=-.30,DEMON_ABOVE_SEAT=1.8;

    /** {yaw, height} for a duel villager, otherwise null. */
    public static float[] marker(Entity entity){
        if(!(entity instanceof Villager v)||!v.hasCustomName())return null;
        String tag=v.getCustomName().getStyle().getInsertion();
        if(tag==null||!tag.startsWith(MARKER))return null;
        String[] parts=tag.split(":");
        if(parts.length<4)return null;
        try{
            float yaw=Float.parseFloat(parts[2]),height=Float.parseFloat(parts[3]);
            return Float.isFinite(yaw)&&height>=.5f&&height<=1.6f?new float[]{yaw,height}:null;
        }catch(NumberFormatException bad){return null;}
    }

    /** Table, both chairs and the seated Demônia, in world coordinates. */
    public static List<AABB> boxes(Entity npc,float yaw,float height){
        double seat=TabernaLayout.seatHeight(height);
        int facing=TabernaLayout.direction(yaw);
        List<AABB> out=new ArrayList<>(3);
        out.add(box(npc,facing,TABLE_SIDE,TABLE_NEAR,TABLE_FAR,height));
        out.add(box(npc,facing,CHAIR_SIDE,TABLE_FAR,CHAIR_FAR,seat*CHAIR_MESH_TOP));
        out.add(box(npc,facing,DEMON_SIDE,DEMON_BACK,TABLE_NEAR,seat+DEMON_ABOVE_SEAT));
        return out;
    }

    /** Adds the scene shapes near {@code area} for a moving player. */
    public static List<VoxelShape> withScene(Entity mover,AABB area,List<VoxelShape> vanilla){
        List<VoxelShape> extra=null;
        for(Villager v:mover.level().getEntitiesOfClass(Villager.class,area.inflate(4),v->marker(v)!=null)){
            float[] m=marker(v);
            for(AABB b:boxes(v,m[0],m[1])){
                if(!b.intersects(area))continue;
                if(extra==null)extra=new ArrayList<>(vanilla);
                extra.add(Shapes.create(b));
            }
        }
        return extra==null?vanilla:extra;
    }

    // Same side/forward convention as TabernaLayout.at, anchored at the villager's current position.
    private static AABB box(Entity npc,int facing,double side,double near,double far,double top){
        double[] a=offset(facing,-side,near),b=offset(facing,side,far);
        return new AABB(npc.getX()+a[0],npc.getY(),npc.getZ()+a[1],npc.getX()+b[0],npc.getY()+top,npc.getZ()+b[1]);
    }
    private static double[] offset(int facing,double side,double forward){
        return switch(facing){
            case 0 -> new double[]{side,forward};
            case 1 -> new double[]{-forward,side};
            case 2 -> new double[]{-side,-forward};
            default -> new double[]{forward,-side};
        };
    }
    private TavernScene(){}
}
