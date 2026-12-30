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
        (b,p)->{var s=p.state();b.writeBoolean(s.active());for(int n:new int[]{s.playerScore(),s.npcScore(),s.playerDrinks(),s.npcDrinks(),s.charges(),s.card(),s.flags(),s.cups(),s.selected(),s.oracleIndex(),s.oracleValue(),s.phase(),s.difficulty()})b.writeVarInt(n);},
        b->new TavernHudPayload(new TavernHudSnapshot(b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt())));
    private static volatile Consumer<TavernHudPayload> receiver=p->{};
    public static void setClientReceiver(Consumer<TavernHudPayload> c){receiver=c;}
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(p,ctx)->ctx.enqueueWork(()->receiver.accept(p)));
    }
}
