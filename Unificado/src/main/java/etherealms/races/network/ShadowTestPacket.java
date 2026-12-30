package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.client.render.ShadowRiftPreview;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ShadowTestPacket(int owner, long start, double x, double floor, double z, float yaw)
        implements CustomPacketPayload {
    public static final int DURATION = etherealms.races.entity.SummonPresentation.SHADOW.introTicks();
    public static final float SCALE = 1.275f / 16;
    public static final float LANDING = 17 * SCALE;
    public static final Type<ShadowTestPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "shadow_summon_test"));
    public static final StreamCodec<ByteBuf, ShadowTestPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ShadowTestPacket::owner, ByteBufCodecs.VAR_LONG, ShadowTestPacket::start,
        ByteBufCodecs.DOUBLE, ShadowTestPacket::x, ByteBufCodecs.DOUBLE, ShadowTestPacket::floor,
        ByteBufCodecs.DOUBLE, ShadowTestPacket::z, ByteBufCodecs.FLOAT, ShadowTestPacket::yaw, ShadowTestPacket::new);

    @Override public Type<ShadowTestPacket> type() { return TYPE; }

    static void handle(ShadowTestPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ShadowRiftPreview.receive(packet));
    }
}
