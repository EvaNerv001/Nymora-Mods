package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes por perto: TRIDENTE DE ÁGUA do Tritão (Z). Só visual.
 *  mode 0 = começou a segurar (o tridente se forma na mão) | 1 = arremessou (início, direção, distância até bater, se bateu em bloco) | 2 = cancelou. */
public record WaterTridentPacket(int entity, int mode, double x, double y, double z, float dx, float dy, float dz, float len, boolean wall) implements CustomPacketPayload {
    public static final Type<WaterTridentPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "water_trident"));
    public static final StreamCodec<ByteBuf, WaterTridentPacket> CODEC = StreamCodec.of(
        (b, p) -> { b.writeInt(p.entity); b.writeByte(p.mode); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeFloat(p.dx); b.writeFloat(p.dy); b.writeFloat(p.dz); b.writeFloat(p.len); b.writeBoolean(p.wall); },
        b -> new WaterTridentPacket(b.readInt(), b.readByte(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean()));
    public static WaterTridentPacket hold(int id) { return new WaterTridentPacket(id, 0, 0, 0, 0, 0, 0, 0, 0, false); }
    public static WaterTridentPacket cancel(int id) { return new WaterTridentPacket(id, 2, 0, 0, 0, 0, 0, 0, 0, false); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(WaterTridentPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> etherealms.races.client.render.WaterTridentFx.on(p)); }
}
