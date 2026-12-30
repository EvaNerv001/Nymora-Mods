package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.ScaleState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: "o jogador N ativou a Armadura de Escamas (buff de X ticks, começou há Y ticks)". Y > 0 = quem acabou de passar a ver o jogador. */
public record ScaleFxPacket(int entityId, int buffTicks, int ageTicks) implements CustomPacketPayload {
    public static final Type<ScaleFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "scale_fx"));
    public static final StreamCodec<ByteBuf, ScaleFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ScaleFxPacket::entityId, ByteBufCodecs.VAR_INT, ScaleFxPacket::buffTicks,
        ByteBufCodecs.VAR_INT, ScaleFxPacket::ageTicks, ScaleFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(ScaleFxPacket p, IPayloadContext ctx) { ScaleState.start(p.entityId(), p.buffTicks(), p.ageTicks()); }
}
