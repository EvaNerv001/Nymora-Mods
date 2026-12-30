package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.PounceState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: "o jogador N deu o bote no alvo T (-1 = sem alvo)" (liga a animação de avanço, as garras e o corte). */
public record PounceFxPacket(int entityId, java.util.List<Integer> targets) implements CustomPacketPayload {
    public static final Type<PounceFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "pounce_fx"));
    public static final StreamCodec<ByteBuf, PounceFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PounceFxPacket::entityId, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), PounceFxPacket::targets, PounceFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(PounceFxPacket p, IPayloadContext ctx) { PounceState.start(p.entityId(), p.targets()); }
}
