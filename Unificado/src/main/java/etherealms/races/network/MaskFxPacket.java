package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.MaskState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: "o jogador N vestiu a Máscara Oni, buff de X ticks" (liga pose, máscara na mão/rosto, rugido, ondas e tremor). */
public record MaskFxPacket(int entityId, int buffTicks, int elapsedTicks) implements CustomPacketPayload {
    public static final Type<MaskFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "mask_fx"));
    public static final StreamCodec<ByteBuf, MaskFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MaskFxPacket::entityId, ByteBufCodecs.VAR_INT, MaskFxPacket::buffTicks, ByteBufCodecs.VAR_INT, MaskFxPacket::elapsedTicks, MaskFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(MaskFxPacket p, IPayloadContext ctx) { MaskState.start(p.entityId(), p.buffTicks(), p.elapsedTicks()); }
}
