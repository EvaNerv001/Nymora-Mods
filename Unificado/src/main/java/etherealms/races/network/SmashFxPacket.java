package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.SmashState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: "o jogador N deu o Esmagar o Chão" (liga a pose, a rachadura, os destroços e o tremor). */
public record SmashFxPacket(int entityId) implements CustomPacketPayload {
    public static final Type<SmashFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "smash_fx"));
    public static final StreamCodec<ByteBuf, SmashFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SmashFxPacket::entityId, SmashFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(SmashFxPacket p, IPayloadContext ctx) { SmashState.start(p.entityId()); }
}
