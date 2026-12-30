package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

// Somente servidor → leitor. Não há pedido de desbloqueio enviado pela interface.
public record GrimoirePacket(String book, int pages, int found) implements CustomPacketPayload {
    public static final Type<GrimoirePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "grimoire_read"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrimoirePacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, GrimoirePacket::book, ByteBufCodecs.VAR_INT, GrimoirePacket::pages,
        ByteBufCodecs.VAR_INT, GrimoirePacket::found, GrimoirePacket::new);
    @Override public Type<GrimoirePacket> type() { return TYPE; }
    public static void handle(GrimoirePacket packet, IPayloadContext ctx) {
        // PROVISÓRIO: a GrimoireScreen ainda não existe no projeto. Quando criar, volte a linha:
        // ctx.enqueueWork(() -> etherealms.races.client.GrimoireScreen.open(packet));
    }
}
