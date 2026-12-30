package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.BreathState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: mode 0 = "começou o Sopro de Fogo" (pose, boca, fogo, sons); mode 1 = "parou de sustentar" (solta a tecla ou acabou o fôlego). */
public record BreathFxPacket(int entityId, int mode) implements CustomPacketPayload {
    public static final Type<BreathFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "breath_fx"));
    public static final StreamCodec<ByteBuf, BreathFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, BreathFxPacket::entityId, ByteBufCodecs.VAR_INT, BreathFxPacket::mode, BreathFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(BreathFxPacket p, IPayloadContext ctx) { if (p.mode() == 0) BreathState.start(p.entityId()); else BreathState.release(p.entityId()); }
}
