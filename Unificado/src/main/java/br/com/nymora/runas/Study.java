package br.com.nymora.runas;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.*;
import java.util.function.Consumer;

public final class Study {
    private static final String KEY="NymoraManuscript";
    public static final int OBSERVE=0,INK=1,TRY=2,PREPARE=3,SHARE=4,PLAY=5,END=6,READ=7;
    public record Action(int kind,int[] values) implements CustomPacketPayload {
        public static final Type<Action> TYPE=new Type<>(Runas.id("experiment"));
        static final StreamCodec<RegistryFriendlyByteBuf,Action> CODEC=StreamCodec.of((b,v)->{
            b.writeByte(v.kind);b.writeVarIntArray(v.values);
        },b->new Action(b.readUnsignedByte(),b.readVarIntArray(1027)));
        public Type<Action> type(){return TYPE;}
    }
    public record Journal(boolean open,int studying,int known,boolean found,boolean ready,int discovered,int token,int rune,int stroke,int progress,int pattern,long epoch,String note) implements CustomPacketPayload {
        public static final Type<Journal> TYPE=new Type<>(Runas.id("journal"));
        static final StreamCodec<RegistryFriendlyByteBuf,Journal> CODEC=StreamCodec.of((b,v)->{
            b.writeBoolean(v.open);b.writeVarInt(v.studying);b.writeVarInt(v.known);b.writeBoolean(v.found);b.writeBoolean(v.ready);b.writeInt(v.discovered);b.writeInt(v.token);b.writeInt(v.rune);b.writeInt(v.stroke);b.writeInt(v.progress);b.writeInt(v.pattern);b.writeLong(v.epoch);b.writeUtf(v.note);
        },b->new Journal(b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readLong(),b.readUtf()));
        public Type<Journal> type(){return TYPE;}
    }
    private static Consumer<Journal> receiver=v->{};
    public static void bind(Consumer<Journal> r){receiver=r;}
    static void register(PayloadRegistrar r){
        r.playToClient(Journal.TYPE,Journal.CODEC,(v,c)->c.enqueueWork(()->receiver.accept(v)));
        r.playToServer(Action.TYPE,Action.CODEC,(v,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer p&&p.isAlive()&&!p.isSpectator())handle(p,v);
        }));
    }
    static CompoundTag data(ServerPlayer p){
        var tag=p.getPersistentData();
        if(!tag.contains(KEY))tag.put(KEY,new CompoundTag());
        return tag.getCompound(KEY);
    }
    static void clonePlayer(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e){
        clear(e.getOriginal().getUUID());
        var old=e.getOriginal().getPersistentData();
        if(old.contains(KEY))e.getEntity().getPersistentData().put(KEY,old.getCompound(KEY).copy());
    }
    static boolean found(ServerPlayer p){
        var d=data(p);
        return Script.canWrite(d.getInt("Known"),d.getIntArray("Crossing"));
    }
    static boolean ready(ServerPlayer p){return data(p).getBoolean("Prepared")&&found(p);}
    public enum Knowledge { UNKNOWN, DISCOVERED, STUDYING, MASTERED }
    public enum Ritual { UNKNOWN, RESEARCHING, DISCOVERED, MASTERED }
    public static Knowledge state(Journal j,int id){
        int bit=1<<id;
        return (j.known&bit)!=0?Knowledge.MASTERED:(j.studying&bit)!=0?Knowledge.STUDYING:
            (j.discovered&bit)!=0?Knowledge.DISCOVERED:Knowledge.UNKNOWN;
    }
    public static Ritual ritual(Journal j){
        return j.ready?Ritual.MASTERED:j.found?Ritual.DISCOVERED:(j.discovered&64)!=0?Ritual.RESEARCHING:Ritual.UNKNOWN;
    }
    private static final class Session {
        int token,rune=-1,stroke,progress,pattern;
        long epoch,last=-1;
        final boolean assisted;
        Session(ServerPlayer p,int rune,boolean assist){
            this.rune=rune;assisted=assist;token=p.getRandom().nextInt(Integer.MAX_VALUE);
            epoch=p.level().getGameTime();
            pattern=p.getRandom().nextInt(256);
            if(rune==4)pattern=1+4*2+16*1;
        }
    }
    private static final Map<UUID,Session> sessions=new HashMap<>();
    static void clear(UUID id){sessions.remove(id);}
    static void stop(){sessions.clear();}
    static void open(ServerPlayer p){clear(p.getUUID());send(p,true,"");}
    private static void send(ServerPlayer p,boolean open,String note){
        var d=data(p);var s=sessions.get(p.getUUID());
        PacketDistributor.sendToPlayer(p,new Journal(open,d.getInt("Studying"),d.getInt("Known"),found(p),ready(p),
            d.getInt("Discovered"),s==null?0:s.token,s==null?-1:s.rune,s==null?0:s.stroke,
            s==null?0:s.progress,s==null?0:s.pattern,s==null?0:s.epoch,note));
    }
    private static void handle(ServerPlayer p,Action v){
        if(v.kind==END){clear(p.getUUID());return;}
        if(!p.getMainHandItem().is(Runas.BOOK.get())&&!p.getOffhandItem().is(Runas.BOOK.get()))return;
        var d=data(p);int[] a=v.values;
        int known=d.getInt("Known"),seen=d.getInt("Studying");
        long now=p.level().getGameTime();
        String note="";
        switch(v.kind){
            case READ,OBSERVE -> {
                if(a.length<1||a[0]<0||a[0]>=Script.COUNT)return;
                int bit=1<<a[0];
                d.putInt("Discovered",d.getInt("Discovered")|bit);
                if(v.kind==OBSERVE){
                    d.putInt("Studying",seen|bit);
                    sessions.put(p.getUUID(),new Session(p,a[0],a.length==2&&a[1]==1));
                }
            }
            case INK,PLAY -> {
                Session s=sessions.get(p.getUUID());
                if(s==null||a.length<3||a[0]!=s.token||a[1]!=s.stroke)return;
                int id=s.rune,n=Penmanship.SIGNS[id].paths().length;
                if(v.kind==INK){
                    if(s.stroke>=n||!Penmanship.validate(id,s.stroke,s.assisted,Arrays.copyOfRange(a,2,a.length)))return;
                    if(++s.stroke==n)s.epoch=now;
                }else{
                    if(s.stroke!=n)return;
                    if(s.last==now||now<=s.epoch){send(p,false,"Repita o toque.");return;}
                    s.last=now;
                    int k=a[2];boolean done=false;
                    switch(id){
                        case 0 -> done=Penmanship.validate(6,0,s.assisted,Arrays.copyOfRange(a,2,a.length));
                        case 1,2 -> {
                            if(k<0||k>=4||id==2&&(a.length!=4||a[3]!=(k+1+s.pattern%3)%4)){note="Procure o mesmo sinal.";break;}
                            s.progress|=1<<k;done=s.progress==15;
                        }
                        case 3 -> {
                            long beat=now-s.epoch;
                            if(a.length!=3||k<0||Math.abs(beat-k)>8||k<10||!aligned(k,s.progress,s.assisted)){
                                note="Alinhe as luzes.";break;
                            }
                            s.epoch=now;done=++s.progress==3;
                        }
                        case 4 -> {
                            if(k<0||k>2)return;
                            int shift=k*2;
                            s.pattern=(s.pattern&~(3<<shift))|((((s.pattern>>shift)+1)&3)<<shift);
                            done=s.pattern==0;
                        }
                        case 5 -> {
                            if(now-s.epoch<48||k<0||k>=4)return;
                            if(k==((s.pattern>>(2*s.progress))&3))done=++s.progress==4;
                            else {s.progress=0;s.epoch=now;note="Observe a sequência outra vez.";}
                        }
                    }
                    if(done){
                        d.putInt("Known",known|(1<<id));
                        clear(p.getUUID());
                    }
                }
            }
            case TRY -> {
                if(a.length>6)return;
                d.putInt("Discovered",d.getInt("Discovered")|64);
                var result=Script.simulate(a,known);
                note=result.note();
                if(result.success())d.putIntArray("Crossing",a);
            }
            case PREPARE -> {
                if(!found(p))return;
                d.putBoolean("Prepared",true);note="Página marcada. Use o livro na mão secundária.";
            }
            case SHARE -> {
                if(!found(p)||p.getCooldowns().isOnCooldown(Runas.BOOK.get()))return;
                p.getCooldowns().addCooldown(Runas.BOOK.get(),60);
                String[] names={"AER · Despertar","KAR · Contenção","LYN · Vínculo","VEY · Ressonância","THAR · Transposição","SEL · Selamento"};
                int[] order={0,1,2,3,4,5};
                for(int i=5;i>0;i--){int j=p.getRandom().nextInt(i+1);int t=order[i];order[i]=order[j];order[j]=t;}
                var shown=new StringBuilder(p.getGameProfile().getName()).append(" mostra os fundamentos da Travessia: ");
                for(int i=0;i<6;i++){if(i>0)shown.append(" · ");shown.append(names[order[i]]);}
                shown.append(". A ordem pertence a quem atravessa.");
                for(var other:p.serverLevel().players())if(other!=p&&other.distanceToSqr(p)<=64)
                    other.sendSystemMessage(Component.literal(shown.toString()));
                note="Você mostrou os fundamentos aos presentes. A ordem pertence a quem atravessa.";
            }
            default -> {return;}
        }
        send(p,false,note);
    }
    public static double phase(double ticks,int progress){return (ticks-36)*Math.PI*2/(48+progress*10);}
    public static boolean aligned(int ticks,int progress,boolean assist){return Math.cos(phase(ticks,progress))>=(assist?.38:.69);}
}
