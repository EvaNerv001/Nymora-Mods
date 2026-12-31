package br.com.nymora.events;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record TavernHudPayload(TavernHudSnapshot state) implements CustomPacketPayload {
    public static final Type<TavernHudPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("nymora_events","tavern_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf,TavernHudPayload> CODEC=StreamCodec.of(
        (b,p)->{var s=p.state();b.writeBoolean(s.active());for(int n:new int[]{s.playerScore(),s.npcScore(),s.playerDrinks(),s.npcDrinks(),s.charges(),s.card(),s.flags(),s.cups(),s.selected(),s.oracleIndex(),s.oracleValue(),s.phase(),s.difficulty(),s.hand()})b.writeVarInt(n);b.writeVarLong(s.deadline());b.writeVarInt(s.playerLimit());b.writeVarInt(s.npcLimit());b.writeVarInt(s.rule());b.writeUtf(s.challenge(),128);b.writeVarInt(s.rounds());},
        b->new TavernHudPayload(new TavernHudSnapshot(b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarLong(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(128),b.readVarInt())));
    private static volatile Consumer<TavernHudPayload> receiver=p->{};
    public static void setClientReceiver(Consumer<TavernHudPayload> c){receiver=c;}
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("6").playToClient(TYPE,CODEC,(p,ctx)->ctx.enqueueWork(()->receiver.accept(p)));
    }
}
