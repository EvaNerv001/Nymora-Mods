package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.PeakLeap;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;


public record PeakReleasePacket(boolean abort) implements CustomPacketPayload {
    public static final Type<PeakReleasePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "peak_release"));
    public static final StreamCodec<ByteBuf, PeakReleasePacket> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, PeakReleasePacket::abort, PeakReleasePacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(PeakReleasePacket p, IPayloadContext ctx) { if (ctx.player() instanceof ServerPlayer sp) PeakLeap.release(sp, p.abort()); }
}
