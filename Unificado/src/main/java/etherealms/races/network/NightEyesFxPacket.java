package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.NightEyesState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: "o jogador N ativou a visão noturna" (clarão dos olhos + pose + brilho na tela). */
public record NightEyesFxPacket(int entityId) implements CustomPacketPayload {
    public static final Type<NightEyesFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "night_eyes_fx"));
    public static final StreamCodec<ByteBuf, NightEyesFxPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, NightEyesFxPacket::entityId, NightEyesFxPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(NightEyesFxPacket p, IPayloadContext ctx) { NightEyesState.start(p.entityId()); }
}
