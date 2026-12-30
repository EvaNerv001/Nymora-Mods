package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.SatyrDashState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sincroniza a animação visual da Chifrada. */
public record SatyrDashPacket(int entityId, int phase) implements CustomPacketPayload {
    public static final Type<SatyrDashPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "satyr_dash_fx"));
    public static final StreamCodec<ByteBuf, SatyrDashPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SatyrDashPacket::entityId, ByteBufCodecs.VAR_INT, SatyrDashPacket::phase, SatyrDashPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(SatyrDashPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> SatyrDashState.start(p.entityId(), p.phase())); }
}
