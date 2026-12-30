package etherealms.races.race;
import etherealms.races.EtherealmsRaces;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Entrada/saída do jogador e efeitos das HABILIDADES ativas. As vantagens e desvantagens das raças ficam em race/traits/.
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class RacePowers {
    /** Remove os modificadores PERMANENTES do sistema antigo que ficaram salvos nos jogadores. Os novos são temporários. */
    public static void refresh(ServerPlayer p) {
        for (Holder<Attribute> a : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE,
                Attributes.FALL_DAMAGE_MULTIPLIER, Attributes.SUBMERGED_MINING_SPEED, Attributes.WATER_MOVEMENT_EFFICIENCY, Attributes.ARMOR)) {
            AttributeInstance i = p.getAttribute(a);
            if (i == null) continue;
            for (String old : List.of("arachnid_fragile", "avian_tailwind", "enderian_reach_block", "enderian_reach_entity", "feline_nine_lives",
                    "feline_acrobat", "merling_aqua_affinity", "merling_fins", "phantom_fragile", "shulk_natural_armor"))
                i.removeModifier(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, old));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) { refresh(p); SkillEffects.restoreMask(p); SkillEffects.sendMask(p, p); } }
    @SubscribeEvent public static void startTrack(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking e) {   // quem entra no alcance recebe o estado atual da máscara
        if (e.getTarget() instanceof ServerPlayer t && e.getEntity() instanceof ServerPlayer w) SkillEffects.sendMask(t, w);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) refresh(p); }


    @SubscribeEvent public static void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) { SkillEffects.tickLater(); HellChains.tick(); NinefoldRupture.tick(); PhantomReflex.tick(e.getServer()); SkillEffects.maskTick(e.getServer()); SkillEffects.purgeTimers(e.getServer()); }   // dano atrasado do Esmagar o Chão

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent e) {
        SkillEffects.modifyDamage(e);                                                       // Marca do Caçador, Emboscada, roubo de vida, espinhos... (habilidades)
    }
    private RacePowers() {}
}
