package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes por perto: CASULO FEÉRICO da Fada (X) envolveu a entidade por N ticks. Só visual. */
public record CocoonPacket(int entity, int ticks) implements CustomPacketPayload {
    public static final Type<CocoonPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "fae_cocoon"));
    public static final StreamCodec<ByteBuf, CocoonPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CocoonPacket::entity, ByteBufCodecs.VAR_INT, CocoonPacket::ticks, CocoonPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(CocoonPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> etherealms.races.client.render.CocoonFx.on(p.entity(), p.ticks())); }
}
