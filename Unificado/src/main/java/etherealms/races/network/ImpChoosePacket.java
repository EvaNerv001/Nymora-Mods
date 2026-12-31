package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → jogador: abre a tela de escolha do diabrete. */
public record ImpChoosePacket(int slot) implements CustomPacketPayload {
    public static final Type<ImpChoosePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "imp_choose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpChoosePacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ImpChoosePacket::slot, ImpChoosePacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(ImpChoosePacket m, IPayloadContext ctx) {
        ctx.enqueueWork(() -> etherealms.races.client.ImpChooseScreen.show(m.slot()));
    }
}
