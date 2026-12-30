package br.com.nymora.events;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
public record EventPayload(Timeline.Snapshot snapshot) implements CustomPacketPayload {
    public static final Type<EventPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("nymora_events","state"));
    public static final StreamCodec<RegistryFriendlyByteBuf,EventPayload> CODEC=StreamCodec.of(
        (buf,p)->{var s=p.snapshot(); buf.writeVarInt(s.mode());buf.writeVarInt(s.age());buf.writeVarInt(s.hold());buf.writeVarInt(s.exitAge());buf.writeVarInt(s.stoppedAge());},
        buf->new EventPayload(new Timeline.Snapshot(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt())));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("2").playToClient(TYPE,CODEC,(p,ctx)->ctx.enqueueWork(()->ClientEventState.accept(p.snapshot())));
    }
}
