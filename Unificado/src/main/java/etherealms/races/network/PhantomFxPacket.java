package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: fases do Reflexo Fantasma. */
public record PhantomFxPacket(int entityId, int phase, int ticks, double x, double y, double z) implements CustomPacketPayload {
    public static final int START = 0, DODGE = 1, ARRIVE = 2, END = 3, PET = 4, CALL = 5;
    public static final Type<PhantomFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "phantom_fx"));
    public static final StreamCodec<ByteBuf, PhantomFxPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, PhantomFxPacket::entityId, ByteBufCodecs.VAR_INT, PhantomFxPacket::phase, ByteBufCodecs.VAR_INT, PhantomFxPacket::ticks,
        ByteBufCodecs.DOUBLE, PhantomFxPacket::x, ByteBufCodecs.DOUBLE, PhantomFxPacket::y, ByteBufCodecs.DOUBLE, PhantomFxPacket::z, PhantomFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(PhantomFxPacket p, IPayloadContext ctx) { etherealms.races.client.render.PhantomReflexFx.receive(p); }
}
