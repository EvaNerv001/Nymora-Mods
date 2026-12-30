package etherealms.races.network;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.data.Profile;
import etherealms.races.data.Signature;
import etherealms.races.race.RacePowers;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente → servidor: cria o personagem (ficha + assinatura + raça e aparência) de uma vez. O servidor valida tudo. */
public record CreatePacket(Profile profile, String signature, Customization.Data data) implements CustomPacketPayload {
    public static final Type<CreatePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "create"));
    public static final StreamCodec<ByteBuf, CreatePacket> CODEC = StreamCodec.composite(
        Profile.STREAM_CODEC, CreatePacket::profile,
        ByteBufCodecs.stringUtf8(Signature.MAX_TEXT), CreatePacket::signature,
        Customization.Data.STREAM_CODEC, CreatePacket::data,
        CreatePacket::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Roda no servidor (registrado em ModNetwork). */
    static void handle(CreatePacket p, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer sp)) return;
        if (ModData.created(sp)) return;                                        // já criou: não troca por pacote (use /raca resetar)
        if (!p.profile().valid() || !p.data().valid() || p.data().race().isEmpty() || !Signature.valid(p.signature())) return;   // inválido: ignora
        sp.setData(ModData.PROFILE, p.profile());
        sp.setData(ModData.SIGNATURE, p.signature());
        sp.setData(ModData.CUSTOM, p.data());                                   // por último: é ele que marca "criado" e sincroniza a raça
        etherealms.races.item.ModItems.grantBardLute(sp);
        RacePowers.refresh(sp);                                                 // (o Cartão de ID, se o mod de Economia estiver instalado, se entrega sozinho)
    }
}
