package br.com.nymora.runas;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

public final class RuneNet {
    private static Consumer<Menu> menuReceiver=p->{};
    private static Consumer<Cinematic> cinemaReceiver=p->{};
    public static void bind(Consumer<Menu> menu,Consumer<Cinematic> cinema){menuReceiver=menu;cinemaReceiver=cinema;}
    /** One-shot acknowledgement. The durable state lives only on the book. */
    public record Restored(int pages,int bit) implements CustomPacketPayload {
        public static final Type<Restored> TYPE=new Type<>(Runas.id("profane_restored"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Restored> CODEC=StreamCodec.of(
                (b,p)->{b.writeVarInt(p.pages);b.writeVarInt(p.bit);},
                b->new Restored(b.readVarInt(),b.readVarInt()));
        @Override public Type<Restored> type(){return TYPE;}
    }
    public record Link(String name,String dimension,BlockPos pos,boolean valid){}
    public record Anchor(String dimension,double x,double y,double z){}
    private static Consumer<Anchors> anchors=p->{};
    public static void bindAnchors(Consumer<Anchors> receiver){anchors=receiver;}
    public record Anchors(List<Anchor> points) implements CustomPacketPayload {
        static final Type<Anchors> TYPE=new Type<>(Runas.id("anchors"));
        static final StreamCodec<RegistryFriendlyByteBuf,Anchors> CODEC=StreamCodec.of((b,p)->{
            b.writeVarInt(p.points.size());
            for(Anchor a:p.points){b.writeUtf(a.dimension,128);b.writeDouble(a.x);b.writeDouble(a.y);b.writeDouble(a.z);}
        },b->{
            int n=b.readVarInt();
            if(n<0||n>5)throw new IllegalArgumentException("Invalid anchor count");
            List<Anchor> points=new ArrayList<>(n);
            for(int i=0;i<n;i++)points.add(new Anchor(b.readUtf(128),b.readDouble(),b.readDouble(),b.readDouble()));
            return new Anchors(List.copyOf(points));
        });
        @Override public Type<Anchors> type(){return TYPE;}
    }
    static void syncAnchors(ServerPlayer p){
        PacketDistributor.sendToPlayer(p,new Anchors(List.of()));
    }
    public record Menu(BlockPos circle,boolean marker,List<Link> links) implements CustomPacketPayload {
        public static final Type<Menu> TYPE=new Type<>(Runas.id("menu"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Menu> CODEC=StreamCodec.of((b,p)->{
            b.writeBlockPos(p.circle);b.writeBoolean(p.marker);
            for(Link l:p.links){
                b.writeUtf(l.name,32);b.writeUtf(l.dimension);b.writeBlockPos(l.pos);b.writeBoolean(l.valid);
            }
        },b->{
            BlockPos pos=b.readBlockPos();boolean m=b.readBoolean();
            List<Link> links=new ArrayList<>();
            for(int i=0;i<5;i++)links.add(new Link(b.readUtf(32),b.readUtf(),b.readBlockPos(),b.readBoolean()));
            return new Menu(pos,m,links);
        });
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Action(BlockPos circle,int action,int slot,String name) implements CustomPacketPayload {
        public static final Type<Action> TYPE=new Type<>(Runas.id("action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Action> CODEC=StreamCodec.of((b,p)->{b.writeBlockPos(p.circle);b.writeVarInt(p.action);b.writeVarInt(p.slot);b.writeUtf(p.name,32);},b->new Action(b.readBlockPos(),b.readVarInt(),b.readVarInt(),b.readUtf(32)));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Cinematic(BlockPos center,int duration) implements CustomPacketPayload {
        public static final Type<Cinematic> TYPE=new Type<>(Runas.id("cinematic"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Cinematic> CODEC=StreamCodec.of((b,p)->{b.writeBlockPos(p.center);b.writeVarInt(p.duration);},b->new Cinematic(b.readBlockPos(),b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static Consumer<Body> bodies=p->{};
    public static void bindBody(Consumer<Body> receiver){bodies=receiver;}
    public record Body(UUID player,String preset) implements CustomPacketPayload {
        static final Type<Body> TYPE=new Type<>(Runas.id("body"));
        static final StreamCodec<RegistryFriendlyByteBuf,Body> CODEC=StreamCodec.of((b,v)->{
            b.writeUUID(v.player);b.writeUtf(v.preset,48);
        },b->new Body(b.readUUID(),b.readUtf(48)));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static Consumer<Fx> fxReceiver=fx->{};
    public static void bindFx(Consumer<Fx> receiver){fxReceiver=receiver;}
    public record Fx(int player,String dimension,double x,double y,double z,int event,int duration,int slot,long start) implements CustomPacketPayload {
        public TravelCut cut(){return TravelCut.decode(event);}
        public int kind(){return event&15;}
        public int phase(){return switch(kind()){
            case DISTORTED_ARRIVAL->ARRIVE;
            case UNBOUND_CAST->CAST;
            case FATAL_REPLY->REPLY;
            default->kind();
        };}
        public static final Type<Fx> TYPE=new Type<>(Runas.id("ascension"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Fx> CODEC=StreamCodec.of((b,v)->{
            b.writeVarInt(v.player);b.writeUtf(v.dimension);b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);b.writeByte(v.event);b.writeVarInt(v.duration);b.writeVarInt(v.slot);b.writeLong(v.start);
        },b->new Fx(b.readVarInt(),b.readUtf(),b.readDouble(),b.readDouble(),b.readDouble(),b.readByte(),b.readVarInt(),b.readVarInt(),b.readLong()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static final int STOP=0,CAST=1,ARRIVE=2,REPLY=3,ECHO=4,WRITE=5,CHARGE=6,UNBOUND_CAST=7,FATAL_REPLY=8,DISTORTED_ARRIVAL=9;
    static void effect(ServerPlayer p,net.minecraft.server.level.ServerLevel level,net.minecraft.world.phys.Vec3 pos,int phase,int duration,int slot,long start){
        var fx=new Fx(p.getId(),level.dimension().location().toString(),pos.x,pos.y,pos.z,phase,duration,slot,start);
        PacketDistributor.sendToPlayersNear(level,null,pos.x,pos.y,pos.z,48,fx);
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("7");
        Study.register(r);
        r.playToClient(Anchors.TYPE,Anchors.CODEC,(p,c)->c.enqueueWork(()->anchors.accept(p)));
        r.playToClient(Restored.TYPE,Restored.CODEC,(p,c)->c.enqueueWork(()->GrimoireVolume.confirmed(p.pages,p.bit)));
        r.playToClient(Body.TYPE,Body.CODEC,(p,c)->c.enqueueWork(()->bodies.accept(p)));
        r.playToClient(Fx.TYPE,Fx.CODEC,(p,c)->c.enqueueWork(()->fxReceiver.accept(p)));
        r.playToClient(Menu.TYPE,Menu.CODEC,(p,c)->c.enqueueWork(()->menuReceiver.accept(p)));
        r.playToClient(Cinematic.TYPE,Cinematic.CODEC,(p,c)->c.enqueueWork(()->cinemaReceiver.accept(p)));
        r.playToServer(Action.TYPE,Action.CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer sp)handle(sp,p);}));
    }
    public static void cancel(ServerPlayer p,BlockPos pos){
        PacketDistributor.sendToPlayer(p,new Cinematic(pos,0));
    }
    public static void open(ServerPlayer p,BlockPos pos,boolean marker){
        List<Link> links=new ArrayList<>();
        for(int i=0;i<5;i++){
            var d=Destinations.get(p,i);
            links.add(d==null?new Link("","",BlockPos.ZERO,false):
                new Link(d.name(),d.dimension(),BlockPos.containing(d.x(),d.y(),d.z()),Travel.available(p,d)));
        }
        PacketDistributor.sendToPlayer(p,new Menu(pos,marker,links));
    }
    static void handle(ServerPlayer p,Action a){
        if(!RitualRules.slot(a.slot)||!p.isAlive())return;
        if(a.action==5){Travel.skip(p,a.circle,a.slot);return;}
        if(a.action==4){Travel.close(p,a.circle);return;}
        if(a.action==2){Travel.begin(p,a.circle,a.slot);return;}
        if(!p.getMainHandItem().is(Runas.MARKER.get())&&!p.getOffhandItem().is(Runas.MARKER.get()))return;
        switch(a.action){
            case 0 -> {
                if(!Travel.hasCompass(p))return;
                Destinations.save(p,a.slot,a.name);
                var d=Destinations.get(p,a.slot);
                if(d!=null)PacketDistributor.sendToPlayer(p,new Anchors(List.of(
                    new Anchor(d.dimension(),d.x(),d.y(),d.z()))));
            }
            case 1 -> Destinations.remove(p,a.slot);
            case 3 -> Destinations.rename(p,a.slot,a.name);
            default -> {return;}
        }
        if(a.action==1)syncAnchors(p);
        open(p,BlockPos.ZERO,true);
    }
}
