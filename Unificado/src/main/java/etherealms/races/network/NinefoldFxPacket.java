package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Servidor → clientes que veem o jogador: fases da Ruptura das Nove Caudas (Z da Kitsune).
 * START = concentração | ARM = chamas armadas (ticks = quanto falta; x = 1 se acabou de acender, 0 se é só um jogador que passou a ver) |
 * FIRE = disparo (x/y/z = impacto, ticks = voo) | IMPACT = explosão (x/y/z) | CANCEL = tudo some.
 */
public record NinefoldFxPacket(int entityId, int phase, int ticks, double x, double y, double z) implements CustomPacketPayload {
    public static final int START = 0, ARM = 1, FIRE = 2, IMPACT = 3, CANCEL = 4;
    public static final Type<NinefoldFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "ninefold_fx"));
    public static final StreamCodec<ByteBuf, NinefoldFxPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, NinefoldFxPacket::entityId, ByteBufCodecs.VAR_INT, NinefoldFxPacket::phase, ByteBufCodecs.VAR_INT, NinefoldFxPacket::ticks,
        ByteBufCodecs.DOUBLE, NinefoldFxPacket::x, ByteBufCodecs.DOUBLE, NinefoldFxPacket::y, ByteBufCodecs.DOUBLE, NinefoldFxPacket::z, NinefoldFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(NinefoldFxPacket p, IPayloadContext ctx) { etherealms.races.client.render.NinefoldFx.receive(p); }
}
