package br.com.nymora.runas;

import java.util.*;
import br.com.nymora.runas.Presence.Phase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.minecraft.commands.Commands;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class Travel {
    private static final class Session extends Presence {
        final CircleEntity circle;
        Destinations.Point dest;
        int duration,slot,seal;
        long renewAt;
        boolean skipped,anchored,forced;
        TravelState result;
        TravelCut cut=TravelCut.FIRST;
        String originDimension;
        BlockPos origin;
        ServerLevel target;
        Vec3 safe;
        net.minecraft.world.level.ChunkPos ticket;
        void release(){
            if(ticket!=null)target.getChunkSource().removeRegionTicket(VISIT,ticket,2,ticketId);
            ticket=null;
        }
        final UUID ticketId;
        Session(CircleEntity circle,UUID ticketId){this.ticketId=ticketId;this.circle=circle;}
    }
    private static final Map<UUID,Session> ACTIVE=new HashMap<>();
    private static final TicketType<UUID> VISIT=TicketType.create("nymora_reply",UUID::compareTo,600);
    private static final String PENDING="UnresolvedCrossing";
    static boolean hasCompass(ServerPlayer p){
        var item=Runas.MARKER.get();
        if(p.getOffhandItem().is(item))return true;
        for(ItemStack stack:p.getInventory().items)if(stack.is(item))return true;
        return false;
    }
    private static void commit(ServerPlayer p,Session s){
        if(s.result!=null)return;
        var data=Study.data(p);
        TravelState pending=data.contains(PENDING)?(data.getBoolean(PENDING)?
            TravelState.UNSTABLE_FAILURE:data.getBoolean("PendingDistortion")?TravelState.DISTORTED:TravelState.UNSTABLE_SUCCESS):null;
        boolean enabled=RiteTiming.UNSTABLE.get();
        s.forced=TravelState.forceFirst(s.anchored,enabled,pending!=null,RiteTiming.FIRST_TEST.get(),data.getBoolean(Distortion.TEST));
        s.result=s.forced?TravelState.DISTORTED:TravelState.decide(s.anchored,enabled,RiteTiming.CHANCE.get(),pending,
            java.util.concurrent.ThreadLocalRandom.current());
        if(!s.anchored&&enabled&&!s.forced){
            data.putBoolean(PENDING,s.result==TravelState.UNSTABLE_FAILURE);
            data.putBoolean("PendingDistortion",s.result==TravelState.DISTORTED);
        }
    }
    private static void collapse(ServerPlayer p,Session s){
        s.release();
        signal(p,s,RuneNet.STOP);
        // Presence.arrive already closed this session. Clear the reservation before death callbacks.
        Study.data(p).remove(PENDING);
        var damage=new net.minecraft.world.damagesource.DamageSource(p.damageSources().genericKill().typeHolder()){
            @Override public Component getLocalizedDeathMessage(net.minecraft.world.entity.LivingEntity victim){
                return Component.translatableWithFallback("death.attack.nymora_runas.veils",
                    "%1$s foi desfeito, mas jamais reconstruído.",victim.getDisplayName());
            }
        };
        LOG.info("TP {}: colapso confirmado, encerrando na origem",p.getUUID());
        p.hurt(damage,Float.MAX_VALUE);
        // A mod may veto lethal damage. Never retry damage in this session or award a fresh roll.
        if(p.isAlive())Study.data(p).putBoolean(PENDING,true);
    }
    private static String absence(ServerPlayer p,CircleEntity c,Phase phase){
        if(!p.isAlive())return "morte";
        if(c.isRemoved())return "círculo removido";
        if(c.getLevel()!=p.level())return "dimensão alterada";
        if(!Study.found(p))return "fórmula indisponível";
        if(p.isSpectator())return "espectador";
        if(p.isPassenger())return "montaria";
        if(!c.ready())return "círculo inativo";
        var b=c.getBlockPos();
        if(Presence.positionAllowed(phase,p.getX()-b.getX()-.5,p.getY()-b.getY(),p.getZ()-b.getZ()-.5,p.onGround()))return null;
        return p.onGround()?"saída do centro":"perda de contato com o solo";
    }
    private static boolean present(ServerPlayer p,CircleEntity c){
        return absence(p,c,Phase.CHARGING)==null;
    }
    private static CircleEntity find(ServerPlayer p){
        if(!Study.found(p)||!p.isAlive()||p.isSpectator()||p.isPassenger()||!p.onGround())return null;
        var level=p.serverLevel();
        var b=new BlockPos.MutableBlockPos();
        int y=(int)Math.round(p.getY());
        for(int x=p.getBlockX()-1;x<=p.getBlockX()+1;x++)
            for(int z=p.getBlockZ()-1;z<=p.getBlockZ()+1;z++){
                if(!RitualRules.inside(p.getX()-x-.5,p.getY()-y,p.getZ()-z-.5))continue;
                b.set(x,y,z);
                if(level.hasChunkAt(b)&&level.getBlockEntity(b) instanceof CircleEntity c&&present(p,c))return c;
            }
        return null;
    }
    static void close(ServerPlayer p,BlockPos pos){
        Session s=ACTIVE.get(p.getUUID());
        if(s!=null&&s.phase==Phase.MENU_OPEN&&s.circle.getBlockPos().equals(pos)){signal(p,s,RuneNet.STOP);s.close();}
    }
    public static void begin(ServerPlayer p,BlockPos circle,int i){
        Session s=ACTIVE.get(p.getUUID());
        if(s==null||s.phase!=Phase.MENU_OPEN||!s.circle.getBlockPos().equals(circle)||!present(p,s.circle))return;
        s.dest=Destinations.get(p,i);
        if(!available(p,s.dest)){signal(p,s,RuneNet.STOP);s.close();RuneNet.cancel(p,circle);return;}
        s.originDimension=p.level().dimension().location().toString();
        s.origin=circle;
        int total=duration(p,s);
        s.seal=SpiritPath.arrivalTicks(total,RiteTiming.ARRIVAL.get());
        s.duration=s.cut.castDuration(total-s.seal);s.slot=i;
        if(!s.beginTravel(s.duration))return;
        s.anchored=Permanence.worn(p);
        LOG.info("TP {} slot {} iniciado: {} ticks (partida {}, chegada {})",p.getUUID(),i,s.duration+s.seal,s.duration,s.seal);
        signal(p,s,s.anchored?RuneNet.CAST:RuneNet.UNBOUND_CAST);
    }
    private static String location(Destinations.Point d){
        return d.dimension()+"/"+BlockPos.containing(d.x(),d.y(),d.z()).asLong();
    }
    private static int duration(ServerPlayer p,Session s){
        var h=Study.data(p).getCompound("Journeys");
        boolean reverse=s.originDimension.equals(h.getString("ToDim"))
                &&s.dest.dimension().equals(h.getString("FromDim"))
                &&s.origin.distSqr(BlockPos.of(h.getLong("To")))<=16
                &&BlockPos.containing(s.dest.x(),s.dest.y(),s.dest.z()).distSqr(BlockPos.of(h.getLong("From")))<=16;
        long elapsed=p.getServer().overworld().getGameTime()-h.getLong("When");
        var journey=Presence.choose(h.contains("When"),h.getBoolean(location(s.dest)),reverse,elapsed,RiteTiming.WINDOW.get());
        int total=switch(journey){
            case FIRST -> RiteTiming.FIRST.get();
            case NEW -> RiteTiming.NEW.get();
            case KNOWN -> RiteTiming.KNOWN.get();
            case RETURN -> RiteTiming.RETURN.get();
        };
        s.cut=TravelCut.choose(journey,total-SpiritPath.arrivalTicks(total,RiteTiming.ARRIVAL.get()));
        return total;
    }
    private static void remember(ServerPlayer p,Session s){
        var data=Study.data(p);
        var h=data.getCompound("Journeys");
        h.putBoolean(location(s.dest),true);
        h.putString("FromDim",s.originDimension);h.putLong("From",s.origin.asLong());
        h.putString("ToDim",s.dest.dimension());h.putLong("To",BlockPos.containing(s.safe).asLong());
        h.putLong("When",p.getServer().overworld().getGameTime());
        data.put("Journeys",h);
    }
    static void skip(ServerPlayer p,BlockPos pos,int slot){
        var s=ACTIVE.get(p.getUUID());
        if(s==null||s.phase!=Phase.TELEPORTING||s.skipped||s.slot!=slot
                ||!pos.equals(s.origin)||absence(p,s.circle,Phase.TELEPORTING)!=null)return;
        s.skipped=true;
        signal(p,s,RuneNet.STOP);
    }
    static boolean available(ServerPlayer p,Destinations.Point d){
        if(d==null||!Double.isFinite(d.x()+d.y()+d.z()))return false;
        var id=ResourceLocation.tryParse(d.dimension());
        var level=id==null?null:p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,id));
        return level!=null&&level.getWorldBorder().isWithinBounds(BlockPos.containing(d.x(),d.y(),d.z()))
            &&d.y()>level.getMinBuildHeight()&&d.y()<level.getMaxBuildHeight()-1;
    }
    private static void signal(ServerPlayer p,Session s,int phase){
        if(s.circle.getLevel() instanceof ServerLevel l)
            RuneNet.effect(p,l,Vec3.atBottomCenterOf(s.circle.getBlockPos()),phase==RuneNet.CAST||phase==RuneNet.UNBOUND_CAST?s.cut.event(phase):phase,phase==RuneNet.CHARGE?RitualRules.CHARGE:s.duration,s.slot,l.getGameTime()-((phase==RuneNet.REPLY||phase==RuneNet.FATAL_REPLY)?s.duration-s.ticks:0));
    }
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static void fail(ServerPlayer p,Session s,String reason){
        LOG.info("Travessia cancelada para {} no slot {} ({} ticks restantes): {}",p.getUUID(),s.slot,s.ticks,reason);
        signal(p,s,RuneNet.STOP);s.release();s.phase=Phase.WAITING_FOR_EXIT;
    }
    private static void advance(ServerPlayer p,Session s){
        if(s.anchored!=Permanence.worn(p)){
            fail(p,s,"equipamento alterado");return;
        }
        if(!s.dest.equals(Destinations.get(p,s.slot))||!available(p,s.dest)){
            fail(p,s,"vínculo indisponível");return;
        }
        int age=s.skipped?140:s.cut.serverPhase(s.duration-s.ticks,s.duration);
        BlockPos base=BlockPos.containing(s.dest.x(),s.dest.y(),s.dest.z());
        if(s.ticket==null){
            s.target=p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(s.dest.dimension())));
            if(s.target==null){fail(p,s,"dimensão indisponível");return;}
            LOG.info("TP {}: preparando destino",p.getUUID());
            s.ticket=new net.minecraft.world.level.ChunkPos(base);
            s.renewAt=s.target.getGameTime();
        }
        // Keep the destination loaded through server stalls and long configured cuts.
        if(s.ticket!=null&&s.target.getGameTime()>=s.renewAt){
            s.renewAt=s.target.getGameTime()+200;
            s.target.getChunkSource().addRegionTicket(VISIT,s.ticket,2,s.ticketId);
        }
        if(age>=66&&s.safe==null){
            if(s.target.getChunkSource().getChunkNow(s.ticket.x,s.ticket.z)==null){
                if(!s.waitForChunk())fail(p,s,"tempo de carregamento excedido");
                return;
            }
            Vec3 exact=new Vec3(s.dest.x(),s.dest.y(),s.dest.z());
            s.safe=validArrival(s.target,p,exact)?exact:groundBelow(s.target,p,exact);
            if(s.safe==null)s.safe=safe(s.target,p,base);
            if(s.safe==null){fail(p,s,"sem piso seguro no destino");return;}
            commit(p,s);
            int extra=TravelCut.extraTicks(s.result==TravelState.UNSTABLE_FAILURE,s.skipped,s.ticks);
            s.duration+=extra;
            s.ticks+=extra;
            LOG.info("TP {}: destino validado, {} ticks restantes",p.getUUID(),s.ticks);
            if(!s.skipped){
                RuneNet.effect(p,s.target,s.safe,RuneNet.ECHO,25,s.slot,s.target.getGameTime());
                signal(p,s,s.result==TravelState.UNSTABLE_FAILURE?RuneNet.FATAL_REPLY:RuneNet.REPLY);
            }
        }
        // Skipping only shortens presentation after the same destination checks.
        if(s.skipped&&s.safe!=null)s.ticks=1;
        if(!s.arrive())return;
        if(s.result==null||s.safe==null||!validArrival(s.target,p,s.safe)){
            fail(p,s,"chegada deixou de ser segura");return;
        }
        if(s.result==TravelState.UNSTABLE_FAILURE){collapse(p,s);return;}
        if(!p.teleportTo(s.target,s.safe.x,s.safe.y,s.safe.z,Set.of(),s.dest.yaw(),s.dest.pitch())){
            fail(p,s,"teleporte recusado");return;
        }
        if(!s.anchored){
            Study.data(p).remove(PENDING);
            Study.data(p).remove("PendingDistortion");
            if(s.result==TravelState.DISTORTED)Distortion.arrive(p,s.forced,s.skipped?10:Math.max(64,s.seal));
        }
        s.release();p.fallDistance=0;remember(p,s);
        LOG.info("TP {}: transferência concluída, início da chegada",p.getUUID());
        RuneNet.effect(p,s.target,s.safe,s.result==TravelState.DISTORTED?RuneNet.DISTORTED_ARRIVAL:s.cut.event(RuneNet.ARRIVE),
            s.skipped?10:s.result==TravelState.DISTORTED?Math.max(64,s.seal):s.seal,s.slot,s.target.getGameTime());
    }
    // Capture the writer before the ground check, including the last tick of a jump.
    static void completed(ServerPlayer p,CircleEntity circle){
        var pos=circle.getBlockPos();
        if(!RitualRules.central(p.getX()-pos.getX()-.5,p.getZ()-pos.getZ()-.5))return;
        UUID id=p.getUUID();
        Session current=ACTIVE.get(id);
        if(current!=null&&current.phase==Phase.TELEPORTING)return;
        Session blocked=new Session(circle,id);
        blocked.requireReentry();
        ACTIVE.put(id,blocked);
    }
    private static void step(ServerPlayer p){
        boolean drawing=Writing.drawing(p.getUUID());
        Writing.tick(p);
        var id=p.getUUID();
        Session s=ACTIVE.get(id);
        String reason=s==null?null:absence(p,s.circle,s.phase);
        if(reason!=null){
            if(s.phase==Phase.TELEPORTING)LOG.info("TP {} interrompido: {}",id,reason);
            ACTIVE.remove(id);
            if(s.phase!=Phase.WAITING_FOR_EXIT)signal(p,s,RuneNet.STOP);
            s.release();
            if(s.phase==Phase.MENU_OPEN||s.phase==Phase.TELEPORTING)RuneNet.cancel(p,s.circle.getBlockPos());
            s.exit();
            s=null;
        }
        if(s==null){
            var c=find(p);
            if(c==null)return;
            s=new Session(c,p.getUUID());
            ACTIVE.put(id,s);
            if(drawing||c.finishing()){
                s.requireReentry();
                return;
            }
            signal(p,s,RuneNet.CHARGE);
        }
        if(drawing&&s.phase==Phase.CHARGING){
            s.requireReentry();
            return;
        }
        var pos=s.circle.getBlockPos();
        if(s.charge())RuneNet.open(p,pos,false);
        else if(s.phase==Phase.TELEPORTING)advance(p,s);
    }
    public static void tick(ServerTickEvent.Post e){
        for(var p:List.copyOf(e.getServer().getPlayerList().getPlayers())){Distortion.tick(p);step(p);}
    }
    // A marker can be saved while flying. Only descend through clear, loaded cells.
    private static Vec3 groundBelow(ServerLevel level,ServerPlayer player,Vec3 exact){
        BlockPos base=BlockPos.containing(exact);
        int y=Presence.floorY(base.getY(),level.getMinBuildHeight(),candidate->{
            BlockPos cell=new BlockPos(base.getX(),candidate,base.getZ());
            if(!level.hasChunkAt(cell))return false;
            var state=level.getBlockState(cell);
            return !danger(state)&&state.getFluidState().isEmpty()&&state.getCollisionShape(level,cell).isEmpty();
        },candidate->validArrival(level,player,new Vec3(exact.x,candidate,exact.z)));
        return y==Integer.MIN_VALUE?null:new Vec3(exact.x,y,exact.z);
    }
    private static Vec3 safe(ServerLevel l,ServerPlayer p,BlockPos base){
        for(int ring=0;ring<=2;ring++)for(int dy:new int[]{0,1,-1,2,-2,3})for(int dx=-ring;dx<=ring;dx++)for(int dz=-ring;dz<=ring;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=ring)continue;
            BlockPos at=base.offset(dx,dy,dz);if(!l.hasChunkAt(at)||!l.getWorldBorder().isWithinBounds(at)||at.getY()<=l.getMinBuildHeight()||at.getY()>=l.getMaxBuildHeight()-1)continue;
            Vec3 v=Vec3.atBottomCenterOf(at);
            if(validArrival(l,p,v))return v;
        }
        return null;
    }
    private static boolean validArrival(ServerLevel l,ServerPlayer p,Vec3 v){
        BlockPos at=BlockPos.containing(v);
        if(!l.hasChunkAt(at)||!l.getWorldBorder().isWithinBounds(at)||at.getY()<=l.getMinBuildHeight()||at.getY()>=l.getMaxBuildHeight()-1)return false;
        if(!l.getBlockState(at.below()).isFaceSturdy(l,at.below(),net.minecraft.core.Direction.UP))return false;
        double radius=Math.max(.3,p.getBbWidth()*.5-1e-7);
        AABB box=new AABB(v.x-radius,v.y,v.z-radius,v.x+radius,v.y+Math.max(1.8,p.getBbHeight()),v.z+radius);
        if(box.maxY>l.getMaxBuildHeight())return false;
        // Include fractional positions and adjacent chunks without loading them synchronously.
        BlockPos lo=BlockPos.containing(box.minX,at.getY()-1,box.minZ);
        BlockPos hi=BlockPos.containing(Math.nextDown(box.maxX),Math.nextDown(box.maxY),Math.nextDown(box.maxZ));
        for(BlockPos cell:BlockPos.betweenClosed(lo,hi)){
            if(!l.hasChunkAt(cell)||!l.getWorldBorder().isWithinBounds(cell))return false;
            var state=l.getBlockState(cell);
            if(danger(state)||cell.getY()>=at.getY()&&!state.getFluidState().isEmpty())return false;
        }
        return l.noCollision(p,box);
    }
    private static boolean danger(net.minecraft.world.level.block.state.BlockState s){
        return s.is(Blocks.LAVA)||s.is(Blocks.FIRE)||s.is(Blocks.SOUL_FIRE)||s.is(Blocks.CACTUS)||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.CAMPFIRE)||s.is(Blocks.SOUL_CAMPFIRE)||s.is(Blocks.POWDER_SNOW)||s.is(Blocks.SWEET_BERRY_BUSH)||s.is(Blocks.WITHER_ROSE);
    }
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e){var id=e.getEntity().getUUID();Writing.clear(id);Study.clear(id);var s=ACTIVE.remove(id);
        if(s!=null){if(s.phase==Phase.TELEPORTING)LOG.info("TP {} interrompido: desconexão",id);s.release();if(e.getEntity() instanceof ServerPlayer p)signal(p,s,RuneNet.STOP);}}
    public static void stopped(ServerStoppedEvent e){ACTIVE.clear();Writing.stop();Study.stop();}
    public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("runas").requires(s->s.hasPermission(2))
            .then(Distortion.commands())
            .then(Commands.literal("kit").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(new ItemStack(Runas.CHISEL.get()));p.getInventory().placeItemBackInInventory(new ItemStack(Runas.BOOK.get()));p.getInventory().placeItemBackInInventory(new ItemStack(Runas.MARKER.get()));return 1;}))
            .then(Commands.literal("grimorio").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();if(!p.getMainHandItem().is(Runas.BOOK.get())&&!p.getOffhandItem().is(Runas.BOOK.get()))p.getInventory().placeItemBackInInventory(new ItemStack(Runas.BOOK.get()));Study.open(p);return 1;}))
            .then(Commands.literal("remover").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();CircleEntity ce=RitualItem.nearest(p.level(),p.blockPosition(),5);if(ce==null)return 0;p.level().removeBlock(ce.getBlockPos(),false);return 1;})));
    }
}
