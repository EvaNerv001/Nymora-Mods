package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Jogador → servidor: aparência escolhida. */
public record ImpSummonPacket(int slot, int skin) implements CustomPacketPayload {
    public static final Type<ImpSummonPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "imp_summon"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpSummonPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ImpSummonPacket::slot, ByteBufCodecs.VAR_INT, ImpSummonPacket::skin, ImpSummonPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(ImpSummonPacket m, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p)
                etherealms.races.race.SkillEffects.summonImp(p, m.slot(), m.skin());
        });
    }
}
