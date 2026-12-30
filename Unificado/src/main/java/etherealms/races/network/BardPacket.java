package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.item.BardScore;
import etherealms.races.item.BardRules;
import io.netty.buffer.ByteBuf;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import static etherealms.races.item.BardScore.*;

public record BardPacket(int op,int id,int index,int a,long payload,String chart) implements CustomPacketPayload {
    public BardPacket(int op,int id,int index,int a,int b) { this(op,id,index,a,b,0); }
    public BardPacket(int op,int id,int index,int a,int b,int ms) {
        this(op,id,index,a,((long)ms<<32)|Integer.toUnsignedLong(b),"");
    }
    public int b() { return (int)payload; }
    public BardScore score() {
        return BardScore.parse(chart,secondary(index)>=0,a,b());
    }
    public static final int START=0, PREP=1, CLICK=2, STOP=3, READY=4, RUN=5, RESULT=6, FEEDBACK=7;
    public static final Type<BardPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"bard_performance"));
    public static final StreamCodec<ByteBuf,BardPacket> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,BardPacket::op,ByteBufCodecs.VAR_INT,BardPacket::id,
            ByteBufCodecs.VAR_INT,BardPacket::index,ByteBufCodecs.VAR_INT,BardPacket::a,
            ByteBufCodecs.VAR_LONG,BardPacket::payload,ByteBufCodecs.stringUtf8(BardScore.MAX_TEXT),BardPacket::chart,BardPacket::new);
    public static Consumer<BardPacket> receive=ignored->{};
    @Override public Type<BardPacket> type() { return TYPE; }

    private static final WeakHashMap<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Integer> starts=new WeakHashMap<>();
    private static final class Session {
        final int id,skill,born;
        final BardScore score;
        final BardRules rules;
        final ResourceLocation dimension;
        static final int JITTER_MS=125;
        static final int RECEIPT_GRACE_MS=JITTER_MS+FRAME_GRACE_MS;
        long begin,finalBeat;
        BardRecital recital;
        BardRules.Reward reward;
        final java.util.BitSet used=new java.util.BitSet();
        int prepared,hits,points,lastInput=-1;
        int elapsed() { return (int)(net.minecraft.Util.getMillis()-begin); }
        void resolve(ServerPlayer p,int i,int grade) {
            if(used.get(i)) return;
            used.set(i);
            if(grade!=MISS) { hits++; sound(p,i,true); }
            points+=grade;
            send(p,FEEDBACK,i,grade,points);
        }
        Session(ServerPlayer p,int skill,BardScore score,BardRules rules) {
            this.rules=rules;
            this.id=p.getRandom().nextInt(Integer.MAX_VALUE-1)+1;
            this.skill=skill; this.score=score; born=p.tickCount;
            dimension=p.level().dimension().location();
        }
        void send(ServerPlayer p,int op,int index,int a,int b) {
            PacketDistributor.sendToPlayer(p,new BardPacket(op,id,index,a,b));
        }
        void sound(ServerPlayer p,int i,boolean predicted) {
            PacketDistributor.sendToPlayersNear(p.serverLevel(),predicted?p:null,p.getX(),p.getY(),p.getZ(),32,
                    new LutePacket(p.getId(),score.note(i),score.gate(i),score.recording(),i));
        }
        boolean valid(ServerPlayer p) {
            return LutePacket.ready(p) && dimension.equals(p.level().dimension().location()) && (prepared==score.count() || p.tickCount-born<Math.max(600,score.count()*30));
        }
    }

    public static void handle(BardPacket msg,IPayloadContext context) {
        context.enqueueWork(()->{
            if(context.player() instanceof ServerPlayer p) msg.input(p);
            else receive.accept(msg);
        });
    }

    private void input(ServerPlayer p) {
        if(!LutePacket.ready(p)) return;
        if(op==START && index>=0 && index<IDS.length) {
            if(!available(p) || p.tickCount-starts.getOrDefault(p,-20)<10) {
                PacketDistributor.sendToPlayer(p,new BardPacket(STOP,0,0,0,0));
                return;
            }
            starts.put(p,p.tickCount);
            var path=ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"bard/"+IDS[index]+".txt");
            var resources=p.serverLevel().getServer().getResourceManager();
            try(var in=resources.openAsReader(path);
                var settings=resources.openAsReader(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"bard/balance.properties"))) {
                BardRules rules=BardRules.read(settings,IDS[index]);
                boolean advanced=secondary(index)>=0;
                BardScore score=BardScore.parse(in.readLine(),advanced,advanced?rules.advancedDuration():rules.duration(),
                        advanced?rules.advancedWindow():rules.normalWindow());
                Session s=new Session(p,index,score,rules);
                sessions.put(p,s);
                PacketDistributor.sendToPlayer(p,new BardPacket(READY,s.id,index,
                        score.duration(),(long)score.window(),score.source()));
            } catch(java.io.IOException | IllegalArgumentException ex) {
                PacketDistributor.sendToPlayer(p,new BardPacket(STOP,0,0,0,0));
            }
            return;
        }
        Session s=sessions.get(p);
        if(s==null || s.recital!=null || s.id!=id || !s.valid(p)) return;
        if(op==STOP) { sessions.remove(p); return; }
        if(index<0 || index>=s.score.count()) return;
        if(op==PREP && s.prepared==index && s.lastInput!=p.tickCount) {
            s.lastInput=p.tickCount;
            if(a!=s.score.course(index)) { s.send(p,PREP,index,0,0); return; }
            s.sound(p,index,false);
            if(++s.prepared==s.score.count()) {
                // Start relative to receipt. Allow bounded round trip time on the server.
                s.begin=net.minecraft.Util.getMillis()+Math.clamp(p.connection.latency(),0,300);
                s.send(p,RUN,0,0,0);
            } else s.send(p,PREP,s.prepared,1,0);
        } else if(op==CLICK && s.prepared==s.score.count() && !s.used.get(index)) {
            // Input time includes sub-tick precision. Bound it by the server's receipt
            // time after RTT compensation; late packets cannot replay a previous beat.
            int millis=(int)(payload>>>32);
            int elapsed=s.elapsed();
            if(!s.score.live(millis,index) || elapsed>=s.score.closes(index)+Session.RECEIPT_GRACE_MS) return;
            int delay=elapsed-millis;
            int grade=delay>=-Session.JITTER_MS && delay<=Session.RECEIPT_GRACE_MS
                    ? s.score.grade(millis,index,id,Float.intBitsToFloat(a),Float.intBitsToFloat(b())) : MISS;
            s.resolve(p,index,grade);
        }
    }

    private static final String COOLDOWN=EtherealmsRaces.ID+".bard.ready";
    public static boolean available(ServerPlayer p) {
        return !sessions.containsKey(p) && p.level().getGameTime()>=p.getPersistentData()
                .getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getLong(COOLDOWN);
    }

    public static void tick(ServerPlayer p) {
        Session s=sessions.get(p);
        if(s==null) return;
        if(!s.valid(p)) {
            sessions.remove(p);
            if(s.recital!=null) s.recital.finish(p,java.util.List.of(),true);
            else s.send(p,STOP,0,0,0);
            return;
        }
        if(s.recital!=null) {
            if(p.level().getGameTime()>=s.finalBeat) {
                sessions.remove(p);
                complete(p,s);
            }
            return;
        }
        if(s.prepared<s.score.count()) return;
        int elapsed=s.elapsed();
        for(int i=0;i<s.score.count() && elapsed>=s.score.closes(i)+Session.RECEIPT_GRACE_MS;i++)
            s.resolve(p,i,MISS);
        // An adjacent attack may still be in flight when the final one arrives.
        if(elapsed<s.score.duration() || s.used.cardinality()<s.score.count()) return;
        s.reward=s.rules.reward(secondary(s.skill)>=0,s.points,s.score.maximumPoints(),p.getRandom().nextBoolean());
        s.send(p,RESULT,s.points,s.reward.first(),s.reward.second());
        if(s.reward.first()+s.reward.second()==0) {
            sessions.remove(p);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event(p,s));
            return;
        }
        s.recital=BardRecital.begin(event(p,s),s.skill);
        float[] beats=etherealms.races.item.BardPhrase.of(s.score,s.recital.tier(),s.recital.debut()).beats();
        s.finalBeat=s.recital.start()+Math.round(beats[beats.length-1]);
    }

    private static BardPerformanceEvent event(ServerPlayer p,Session s) {
        return s.points==s.score.maximumPoints()
                ? new BardPerformanceEvent.Perfect(p,IDS[s.skill],s.score,s.reward)
                : new BardPerformanceEvent(p,IDS[s.skill],s.score,s.hits,s.points,s.reward);
    }

    private static void complete(ServerPlayer p,Session s) {
        int first=primary(s.skill),second=secondary(s.skill);
        var reward=s.reward;
        var affected=new java.util.ArrayList<Integer>();
        if(s.rules.cooldownTicks()>0) {
            var data=p.getPersistentData();
            String key=net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
            var history=data.getCompound(key);
            history.putLong(COOLDOWN,p.level().getGameTime()+s.rules.cooldownTicks());
            data.put(key,history);
        }
        int radius=s.rules.radius();
        for(ServerPlayer ally:p.serverLevel().players()) {
            if(ally.isSpectator() || !ally.isAlive() || p.distanceToSqr(ally)>radius*radius) continue;
            if(ally!=p && !ally.isAlliedTo(p) && p.canHarmPlayer(ally)) continue;
            boolean granted=apply(p,ally,first,reward.first(),s.rules.effectTicks());
            granted |= apply(p,ally,second,reward.second(),s.rules.effectTicks());
            if(granted && ally!=p && affected.size()<256) affected.add(ally.getId());
        }
        s.recital.finish(p,affected,false);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event(p,s));
    }

    private static boolean apply(ServerPlayer p,ServerPlayer ally,int type,int rank,int ticks) {
        if(rank==0) return false;
        var effect=switch(type) {
            case 0 -> MobEffects.DAMAGE_BOOST;
            case 1 -> MobEffects.DAMAGE_RESISTANCE;
            default -> MobEffects.REGENERATION;
        };
        // Multiple performers cannot extend or queue the same or a weaker effect.
        var existing=ally.getEffect(effect);
        if(existing!=null && existing.getAmplifier()>=rank-1) return false;
        return ally.addEffect(new MobEffectInstance(effect,ticks,rank-1),p);
    }
}
