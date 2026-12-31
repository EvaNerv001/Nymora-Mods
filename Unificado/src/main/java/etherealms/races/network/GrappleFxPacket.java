package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.GrappleState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: Gancho Mecânico disparado até (x,y,z) na face `face`, crava em `flight` ticks; flight = -1 = soltou. */
public record GrappleFxPacket(int entityId, double x, double y, double z, int face, int flight) implements CustomPacketPayload {
    public static final Type<GrappleFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "grapple_fx"));
    public static final StreamCodec<ByteBuf, GrappleFxPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GrappleFxPacket::entityId, ByteBufCodecs.DOUBLE, GrappleFxPacket::x, ByteBufCodecs.DOUBLE, GrappleFxPacket::y,
            ByteBufCodecs.DOUBLE, GrappleFxPacket::z, ByteBufCodecs.VAR_INT, GrappleFxPacket::face, ByteBufCodecs.VAR_INT, GrappleFxPacket::flight, GrappleFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(GrappleFxPacket p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> GrappleState.packet(p.entityId(), new Vec3(p.x(), p.y(), p.z()), p.face(), p.flight(), ctx.player().level().getGameTime()));
    }
}
