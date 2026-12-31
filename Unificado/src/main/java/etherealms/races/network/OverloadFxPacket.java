package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Servidor → clientes que veem o jogador: Sobrecarga Crítica do Celestial (Z segurado). Só visual.
 * mode 0 = começou (sub 0/1 = Variante D: D1 ou D2, alterna a cada uso) | mode 1 = soltou o Z (charge 0..100 = carga acumulada).
 * INTRO/CHARGE: tempos em ticks (ancoragem, carga máxima segurando), usados pelo servidor e pelo cliente (soltura automática).
 */
public record OverloadFxPacket(int entityId, int sub, int mode, int charge) implements CustomPacketPayload {
    public static final Type<OverloadFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "overload_fx"));
    public static final StreamCodec<ByteBuf, OverloadFxPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, OverloadFxPacket::entityId, ByteBufCodecs.VAR_INT, OverloadFxPacket::sub,
        ByteBufCodecs.VAR_INT, OverloadFxPacket::mode, ByteBufCodecs.VAR_INT, OverloadFxPacket::charge, OverloadFxPacket::new);
    public static final int INTRO = 30, CHARGE = 100;
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(OverloadFxPacket p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (p.mode() == 0) etherealms.races.client.render.CelestialOverload.start(p.entityId(), p.sub());
            else etherealms.races.client.render.CelestialOverload.release(p.entityId(), p.charge() / 100F);
        });
    }
}
