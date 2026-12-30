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

/** Cliente → servidor: a tecla do Sopro de Fogo está apertada (true) ou foi solta (false). O servidor só sustenta o fogo enquanto estiver apertada e houver fôlego. */
public record BreathHoldPacket(boolean down) implements CustomPacketPayload {
    public static final Type<BreathHoldPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "breath_hold"));
    public static final StreamCodec<ByteBuf, BreathHoldPacket> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, BreathHoldPacket::down, BreathHoldPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(BreathHoldPacket p, IPayloadContext ctx) { if (ctx.player() instanceof ServerPlayer sp) SkillEffects.setBreathHeld(sp, p.down()); }
}
