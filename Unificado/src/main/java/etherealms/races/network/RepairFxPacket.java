package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: o Celestial usou a Autorreparação (X). Abre o núcleo e solta os drones de reparo. Só visual. */
public record RepairFxPacket(int entityId) implements CustomPacketPayload {
    public static final Type<RepairFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "repair_fx"));
    public static final StreamCodec<ByteBuf, RepairFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, RepairFxPacket::entityId, RepairFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(RepairFxPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> etherealms.races.client.render.CelestialRepair.start(p.entityId())); }
}
