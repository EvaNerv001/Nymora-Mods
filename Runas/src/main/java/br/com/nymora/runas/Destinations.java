package br.com.nymora.runas;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.ArrayList;
import java.util.List;

public final class Destinations {
    private static final String KEY="NymoraRuneDestinations";
    public record Point(String name,String dimension,double x,double y,double z,float yaw,float pitch){}
    private static CompoundTag data(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    public static Point get(ServerPlayer p,int i){
        if(!RitualRules.slot(i))return null;
        CompoundTag data=data(p);
        if(!data.contains("slot"+i))return null;
        CompoundTag s=data.getCompound("slot"+i);
        return new Point(s.getString("name"),s.getString("dimension"),s.getDouble("x"),s.getDouble("y"),s.getDouble("z"),s.getFloat("yaw"),s.getFloat("pitch"));
    }
    public static void save(ServerPlayer p,int i,String name){
        if(!RitualRules.slot(i)||!Travel.hasCompass(p))return;
        CompoundTag data=data(p), s=new CompoundTag();
        String n=RitualRules.name(name);
        s.putString("name",n.isBlank()?"Destino "+(i+1):n);
        s.putString("dimension",p.serverLevel().dimension().location().toString());
        s.putDouble("x",p.getX());s.putDouble("y",p.getY());s.putDouble("z",p.getZ());s.putFloat("yaw",p.getYRot());s.putFloat("pitch",p.getXRot());
        data.put("slot"+i,s);p.getPersistentData().put(KEY,data);
    }
    public static void rename(ServerPlayer p,int i,String name){
        String clean=RitualRules.name(name);
        if(get(p,i)!=null&&!clean.isBlank())data(p).getCompound("slot"+i).putString("name",clean);
    }
    public static void remove(ServerPlayer p,int i){if(!RitualRules.slot(i))return;CompoundTag d=data(p);d.remove("slot"+i);p.getPersistentData().put(KEY,d);}
    public static List<String> labels(ServerPlayer p){
        List<String> names=new ArrayList<>();
        for(int i=0;i<5;i++){Point d=get(p,i);names.add(d==null?"":d.name());}return names;
    }
    public static void clonePlayer(PlayerEvent.Clone e){
        if(e.getOriginal().getPersistentData().contains(KEY))e.getEntity().getPersistentData().put(KEY,e.getOriginal().getPersistentData().getCompound(KEY).copy());
    }
}
