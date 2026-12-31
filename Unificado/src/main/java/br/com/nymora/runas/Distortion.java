package br.com.nymora.runas;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class Distortion {
    static final String TEST="DistortionTestDone";
    private static final String REMAINING="DistortionArrivalRemaining";
    private static final String BODY="DistortionPreset", UNTIL="DistortionUntil";
    private static RuneNet.Body packet(ServerPlayer p){
        return new RuneNet.Body(p.getUUID(),Study.data(p).getString(BODY));
    }
    private static void sync(ServerPlayer p){
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,packet(p));
    }
    static void register(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((PlayerEvent.StartTracking e)->{
            if(e.getEntity() instanceof ServerPlayer viewer&&e.getTarget() instanceof ServerPlayer target)
                PacketDistributor.sendToPlayer(viewer,packet(target));
        });
        bus.addListener((PlayerEvent.StopTracking e)->{
            if(e.getEntity() instanceof ServerPlayer viewer&&e.getTarget() instanceof ServerPlayer target)
                PacketDistributor.sendToPlayer(viewer,new RuneNet.Body(target.getUUID(),""));
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p){tick(p);sync(p);}
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)sync(p);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p){
                if(!e.isEndConquered())clear(p);
                sync(p);
            }
        });
    }
    private static void clear(ServerPlayer p){
        Study.data(p).remove(REMAINING);Study.data(p).remove(BODY);Study.data(p).remove(UNTIL);
    }
    static void tick(ServerPlayer p){
        var d=Study.data(p);
        if(!d.contains(BODY))return;
        long end=d.getLong(UNTIL);
        if(p.isDeadOrDying()||end>=0&&p.getServer().overworld().getGameTime()>=end){
            clear(p);sync(p);
        }else if(d.contains(REMAINING)){
            int ticks=d.getInt(REMAINING)-1;
            if(ticks>0)d.putInt(REMAINING,ticks);
            else{d.remove(REMAINING);d.putBoolean(TEST,true);}
        }
    }
    static void arrive(ServerPlayer p,boolean forced,int duration){
        if(forced)Study.data(p).putInt(REMAINING,duration);
        var presets=DistortionPreset.values();
        // The preset is cosmetic. Do not draw another random number for the crossing.
        int index=Math.floorMod(p.getUUID().hashCode()^Long.hashCode(p.getServer().overworld().getGameTime()),presets.length);
        apply(p,forced?RiteTiming.TEST_PRESET.get():presets[index]);
    }
    private static void apply(ServerPlayer p,DistortionPreset preset){
        int duration=RiteTiming.LIFETIME.get();
        var d=Study.data(p);
        d.putString(BODY,preset.name());
        d.putLong(UNTIL,duration<0?-1:p.getServer().overworld().getGameTime()+duration);
        sync(p);
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        var root=Commands.literal("dissonancia");
        for(String action:new String[]{"aplicar","curar","consultar","reiniciar_teste"}){
            var target=Commands.argument("jogador",EntityArgument.player());
            if(action.equals("aplicar")){
                for(var preset:DistortionPreset.values())target.then(Commands.literal(preset.name()).executes(c->{
                    ServerPlayer p=EntityArgument.getPlayer(c,"jogador");
                    apply(p,preset);return report(c.getSource(),p);
                }));
            }else target.executes(c->{
                ServerPlayer p=EntityArgument.getPlayer(c,"jogador");
                if(action.equals("curar")){clear(p);sync(p);}
                if(action.equals("reiniciar_teste")){Study.data(p).remove(TEST);Study.data(p).remove(REMAINING);}
                return report(c.getSource(),p);
            });
            root.then(Commands.literal(action).then(target));
        }
        return root;
    }
    private static int report(CommandSourceStack source,ServerPlayer p){
        var d=Study.data(p);
        source.sendSuccess(()->Component.literal(p.getScoreboardName()+" — "+
            (d.contains(BODY)?d.getString(BODY):"sem dissonância")+" · teste "+
            (d.getBoolean(TEST)?"concluído":"pendente")),false);
        return 1;
    }
}
