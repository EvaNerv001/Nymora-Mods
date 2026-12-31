package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.SkillEffects;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente → servidor: "usei a habilidade do slot N" (0 = Z, 1 = X), com a mira (yaw/pitch) do cliente NO MOMENTO do aperto. O servidor valida raça e recarga. */
public record SkillPacket(int slot, float yaw, float pitch) implements CustomPacketPayload {
    public static final Type<SkillPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "skill"));
    public static final StreamCodec<ByteBuf, SkillPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SkillPacket::slot, ByteBufCodecs.FLOAT, SkillPacket::yaw, ByteBufCodecs.FLOAT, SkillPacket::pitch, SkillPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(SkillPacket p, IPayloadContext ctx) { if (ctx.player() instanceof ServerPlayer sp) { SkillEffects.aim(sp, p.yaw(), p.pitch()); SkillEffects.use(sp, p.slot()); } }
}
