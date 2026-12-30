package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.pet.Pets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente → servidor: escolheu uma criatura na roda (menu V). O servidor revalida tudo (Pets.run). */
public record PetInteractPacket(String pet, String action) implements CustomPacketPayload {
    public static final Type<PetInteractPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "pet_interact"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PetInteractPacket> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, PetInteractPacket::pet, ByteBufCodecs.STRING_UTF8, PetInteractPacket::action, PetInteractPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(PetInteractPacket m, IPayloadContext ctx) {
        ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer sp && m.pet().length() < 64 && m.action().length() < 64) Pets.run(sp, m.pet(), m.action()); });
    }
}
