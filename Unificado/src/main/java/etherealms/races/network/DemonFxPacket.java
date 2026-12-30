package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.DemonState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: liga (kind 1 = Correntes, 2 = Portal) ou cancela (0) a animação corporal do Demônio. Só visual. */
public record DemonFxPacket(int entityId, int kind) implements CustomPacketPayload {
    public static final Type<DemonFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "demon_fx"));
    public static final StreamCodec<ByteBuf, DemonFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, DemonFxPacket::entityId, ByteBufCodecs.VAR_INT, DemonFxPacket::kind, DemonFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(DemonFxPacket p, IPayloadContext ctx) { DemonState.start(p.entityId(), p.kind()); }
}
