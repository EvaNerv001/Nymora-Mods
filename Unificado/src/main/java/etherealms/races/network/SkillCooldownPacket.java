package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.SkillState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → cliente: a habilidade do slot entrou em recarga por N ticks (o HUD mostra a contagem). */
public record SkillCooldownPacket(int slot, int ticks, int total) implements CustomPacketPayload {
    public static final Type<SkillCooldownPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "skill_cooldown"));
    public static final StreamCodec<ByteBuf, SkillCooldownPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SkillCooldownPacket::slot, ByteBufCodecs.VAR_INT, SkillCooldownPacket::ticks, ByteBufCodecs.VAR_INT, SkillCooldownPacket::total, SkillCooldownPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(SkillCooldownPacket p, IPayloadContext ctx) { SkillState.start(p.slot(), p.ticks(), p.total()); }
}
