package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.entity.ImpBond;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Dono → servidor: apertou a tecla de interagir. O servidor acha o diabrete do jogador, confere a distância e escolhe a interação. */
public record ImpInteractPacket() implements CustomPacketPayload {
    public static final Type<ImpInteractPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "imp_interact"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpInteractPacket> CODEC = StreamCodec.unit(new ImpInteractPacket());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(ImpInteractPacket m, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            UnholySummonEntity imp = ImpBond.find(p);
            if (imp == null || !imp.isAlive()) return;
            if (p.distanceToSqr(imp) > 256) return;
            imp.interact(p);
        });
    }
}
