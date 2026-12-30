package br.com.nymora.events.tavern;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Clientbound only. Nothing about the hidden tray order crosses the network. */
public record TavernViewPayload(TavernView view, boolean open) implements CustomPacketPayload {
    public static final Type<TavernViewPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("nymora_events","tavern_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf,TavernViewPayload> CODEC = StreamCodec.of(
        (buf,payload) -> {
            TavernView v=payload.view();
            buf.writeBoolean(payload.open());
            buf.writeUtf(v.token(),36);
            buf.writeVarInt(v.revision()); buf.writeVarInt(v.round()); buf.writeVarInt(v.moves());
            buf.writeVarInt(v.playerCurse()); buf.writeVarInt(v.demonCurse());
            buf.writeBoolean(v.playerWard()); buf.writeBoolean(v.demonWard());
            buf.writeVarInt(v.dew()); buf.writeVarInt(v.ember()); buf.writeVarInt(v.abyss());
            buf.writeVarInt(v.knownCup()); buf.writeVarInt(v.actions()); buf.writeVarInt(v.cards());
            buf.writeVarInt(v.result()); buf.writeVarInt(v.cue()); buf.writeBoolean(v.playerTurn());
            buf.writeVarInt(v.matchSeconds()); buf.writeVarInt(v.turnSeconds());
            buf.writeUtf(v.message(),256);
        },
        buf -> {
            boolean open=buf.readBoolean();
            return new TavernViewPayload(new TavernView(buf.readUtf(36),
                buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),
                buf.readBoolean(),buf.readBoolean(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),
                buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readBoolean(),
                buf.readVarInt(),buf.readVarInt(),buf.readUtf(256)),open);
        });
    // The common class has no references to net.minecraft.client classes.
    // Only the physical client installs the receiver during construction.
    private static volatile Consumer<TavernViewPayload> receiver = ignored -> {};
    public static void setClientReceiver(Consumer<TavernViewPayload> target) { receiver=target; }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").playToClient(TYPE,CODEC,(p,ctx)->ctx.enqueueWork(()->receiver.accept(p)));
    }
}
