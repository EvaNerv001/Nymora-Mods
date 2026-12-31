package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes por perto: NUVEM do Pó de Fada (Z) no ponto (x,y,z), raio, duração em ticks. Só visual. */
public record CloudPacket(double x, double y, double z, float radius, int ticks) implements CustomPacketPayload {
    public static final Type<CloudPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "fae_cloud"));
    public static final StreamCodec<ByteBuf, CloudPacket> CODEC = StreamCodec.of(
        (b, p) -> { b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeFloat(p.radius); b.writeInt(p.ticks); },
        b -> new CloudPacket(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(CloudPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> etherealms.races.client.render.CloudFx.on(p)); }
}
