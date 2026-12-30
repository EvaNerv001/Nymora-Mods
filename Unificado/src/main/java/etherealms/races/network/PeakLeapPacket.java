package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.PeakLeapState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sincroniza a animação visual do Salto dos Picos. */
public record PeakLeapPacket(int entityId, int cue, int power) implements CustomPacketPayload {
    public static final Type<PeakLeapPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "peak_leap_fx"));
    public static final StreamCodec<ByteBuf, PeakLeapPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PeakLeapPacket::entityId, ByteBufCodecs.VAR_INT, PeakLeapPacket::cue, ByteBufCodecs.VAR_INT, PeakLeapPacket::power, PeakLeapPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(PeakLeapPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> PeakLeapState.update(p.entityId(),p.cue(),p.power())); }
}
