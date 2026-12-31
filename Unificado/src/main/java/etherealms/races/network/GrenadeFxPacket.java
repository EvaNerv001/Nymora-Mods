package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes perto: Granada de Redstone (Z do Humano) número id em (x,y,z).
 *  phase 0 = voando, 1 = grudada no pavio (r = 0..1 do pavio), 2 = explodiu (r = raio), 3 = sumiu. Desenho: client/render/GrenadeFx. */
public record GrenadeFxPacket(int id, double x, double y, double z, int phase, float r) implements CustomPacketPayload {
    public static final Type<GrenadeFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "grenade_fx"));
    public static final StreamCodec<ByteBuf, GrenadeFxPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GrenadeFxPacket::id, ByteBufCodecs.DOUBLE, GrenadeFxPacket::x, ByteBufCodecs.DOUBLE, GrenadeFxPacket::y, ByteBufCodecs.DOUBLE, GrenadeFxPacket::z,
            ByteBufCodecs.VAR_INT, GrenadeFxPacket::phase, ByteBufCodecs.FLOAT, GrenadeFxPacket::r, GrenadeFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(GrenadeFxPacket p, IPayloadContext ctx) {   // só roda no cliente (pacote servidor → cliente)
        ctx.enqueueWork(() -> etherealms.races.client.render.GrenadeFx.packet(p.id(), new Vec3(p.x(), p.y(), p.z()), p.phase(), p.r()));
    }
}
