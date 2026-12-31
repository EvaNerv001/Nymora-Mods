package etherealms.races.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registro de TODOS os pacotes do mod de raças (versão do protocolo "1"). Pacote novo: uma linha aqui. */
public final class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        var music=e.registrar("5");
        music.playBidirectional(BardPacket.TYPE, BardPacket.CODEC, BardPacket::handle);
        music.playToClient(BardRecital.TYPE, BardRecital.CODEC, (p,ctx)->ctx.enqueueWork(()->BardRecital.receive.accept(p)));
        music.playToClient(LutePacket.TYPE, LutePacket.CODEC, LutePacket::handle);
        r.playToClient(NagaBitePacket.TYPE, NagaBitePacket.CODEC, NagaBitePacket::handle);
        r.playToClient(NagaFlightPacket.TYPE, NagaFlightPacket.CODEC, NagaFlightPacket::handle);
        r.playToClient(ShadowTestPacket.TYPE, ShadowTestPacket.CODEC, ShadowTestPacket::handle);
        r.playToClient(OrcFx.TYPE, OrcFx.CODEC, (p, ctx) -> ctx.enqueueWork(() -> etherealms.races.race.SkillState.orcFx(p.id(), p.phase())));
        r.playToServer(BreathHoldPacket.TYPE, BreathHoldPacket.CODEC, BreathHoldPacket::handle);    // segurar o Sopro de Fogo
        r.playToServer(PeakReleasePacket.TYPE, PeakReleasePacket.CODEC, PeakReleasePacket::handle);
        r.playToServer(SkillPacket.TYPE, SkillPacket.CODEC, SkillPacket::handle);                  // usar habilidade (Z / X)
        r.playToClient(SkillCooldownPacket.TYPE, SkillCooldownPacket.CODEC, SkillCooldownPacket::handle);   // recarga da habilidade
        r.playToClient(NightEyesFxPacket.TYPE, NightEyesFxPacket.CODEC, NightEyesFxPacket::handle);   // visão noturna do felino (olhos brilhando)
        r.playToClient(PounceFxPacket.TYPE, PounceFxPacket.CODEC, PounceFxPacket::handle);
        r.playToClient(GrappleFxPacket.TYPE, GrappleFxPacket.CODEC, GrappleFxPacket::handle);
        r.playToClient(GrenadeFxPacket.TYPE, GrenadeFxPacket.CODEC, GrenadeFxPacket::handle);        // explosão vermelha da Granada de Redstone do Humano        // Gancho Mecânico do Humano (gancho voando, cravado, corda)          // bote do felino (animação + garras + corte)
        r.playToClient(MaskFxPacket.TYPE, MaskFxPacket.CODEC, MaskFxPacket::handle);                // Máscara Oni (pose + máscara + rugido + ondas + tremor)
        r.playToClient(PhantomFxPacket.TYPE, PhantomFxPacket.CODEC, PhantomFxPacket::handle);        // Reflexo Fantasma da Kitsune
        r.playToClient(WaterTridentPacket.TYPE, WaterTridentPacket.CODEC, WaterTridentPacket::handle);   // Tridente de Água do Tritão (Z)
        r.playToClient(CloudPacket.TYPE, CloudPacket.CODEC, CloudPacket::handle);                   // Nuvem do Pó de Fada (Z)
        r.playToClient(CocoonPacket.TYPE, CocoonPacket.CODEC, CocoonPacket::handle);                // Casulo Feérico da Fada (X)
        r.playToClient(RepairFxPacket.TYPE, RepairFxPacket.CODEC, RepairFxPacket::handle);          // Autorreparação do Celestial (núcleo abre + drones)
        r.playToClient(OverloadFxPacket.TYPE, OverloadFxPacket.CODEC, OverloadFxPacket::handle);      // Sobrecarga Crítica do Celestial (animação + Photon)
        r.playToClient(DemonFxPacket.TYPE, DemonFxPacket.CODEC, DemonFxPacket::handle);              // animação corporal das habilidades do Demônio
        r.playToClient(PeakLeapPacket.TYPE, PeakLeapPacket.CODEC, PeakLeapPacket::handle);
        r.playToClient(SatyrDashPacket.TYPE, SatyrDashPacket.CODEC, SatyrDashPacket::handle);
        r.playToClient(SmashFxPacket.TYPE, SmashFxPacket.CODEC, SmashFxPacket::handle);              // esmagar o chão do Oni
        r.playToClient(BreathFxPacket.TYPE, BreathFxPacket.CODEC, BreathFxPacket::handle);          // sopro de fogo do Draconato
        r.playToClient(MimicPacket.TYPE, MimicPacket.CODEC, MimicPacket::handle);                  // Imitação do Slime (aparência de criatura)
        r.playToClient(ScaleFxPacket.TYPE, ScaleFxPacket.CODEC, ScaleFxPacket::handle);              // armadura de escamas do Draconato
        r.playToClient(CrystalPacket.TYPE, CrystalPacket.CODEC, CrystalPacket::handle);          // Cristalização Dracônica
        r.playToClient(NinefoldFxPacket.TYPE, NinefoldFxPacket.CODEC, NinefoldFxPacket::handle);        // Ruptura das Nove Caudas (Z da Kitsune)
        r.playToServer(PetInteractPacket.TYPE, PetInteractPacket.CODEC, PetInteractPacket::handle);   // menu radial de criaturas
        r.playToServer(ImpInteractPacket.TYPE, ImpInteractPacket.CODEC, ImpInteractPacket::handle);   // tecla de interagir
        r.playToServer(CreatePacket.TYPE, CreatePacket.CODEC, CreatePacket::handle);          // cria o personagem (raça + aparência + ficha)
    }
    public record OrcFx(int id, int phase) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        public static final Type<OrcFx> TYPE = new Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(etherealms.races.EtherealmsRaces.ID, "orc_stance_fx"));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, OrcFx> CODEC = net.minecraft.network.codec.StreamCodec.composite(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, OrcFx::id, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, OrcFx::phase, OrcFx::new);
        @Override public Type<? extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> type() { return TYPE; }
    }
    private ModNetwork() {}
}
