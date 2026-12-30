package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Flecha Astral (Elfo) e entidades do Demônio: Portal Profano (X) e Correntes do Inferno (Z). Nenhuma é salva no mundo: fechou o jogo, sumiu. */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> REG = DeferredRegister.create(Registries.ENTITY_TYPE, EtherealmsRaces.ID);

    public static final DeferredHolder<EntityType<?>, EntityType<UnholyPortalEntity>> PORTAL = REG.register("unholy_portal", () ->
        EntityType.Builder.<UnholyPortalEntity>of(UnholyPortalEntity::new, MobCategory.MISC)
            .sized(3.0F, 1.2F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(20).build("unholy_portal"));

    public static final DeferredHolder<EntityType<?>, EntityType<UnholySummonEntity>> SUMMON = REG.register("unholy_summon", () ->
        EntityType.Builder.<UnholySummonEntity>of(UnholySummonEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.3F).noSummon().fireImmune().clientTrackingRange(8).build("unholy_summon"));

    public static final DeferredHolder<EntityType<?>, EntityType<HellChainsEntity>> HELL_CHAINS = REG.register("hell_chains", () ->
        EntityType.Builder.<HellChainsEntity>of(HellChainsEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("hell_chains"));

    public static final DeferredHolder<EntityType<?>, EntityType<AstralArrowEntity>> ASTRAL_ARROW = REG.register("astral_arrow", () ->
        EntityType.Builder.<AstralArrowEntity>of(AstralArrowEntity::new, MobCategory.MISC)
            .sized(0.3F, 0.3F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("astral_arrow"));

    public static final DeferredHolder<EntityType<?>, EntityType<ForestAuraEntity>> FOREST_AURA = REG.register("forest_aura", () ->
        EntityType.Builder.<ForestAuraEntity>of(ForestAuraEntity::new, MobCategory.MISC)
            .sized(0.1F, 0.1F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(2).build("forest_aura"));

    public static final class Unicorn extends Mob {
        private Unicorn(EntityType<? extends Unicorn> type, net.minecraft.world.level.Level level) {
            super(type,level);
        }
    }

    private static DeferredHolder<EntityType<?>,EntityType<Unicorn>> unicorn(String id) {
        return REG.register(id, () -> EntityType.Builder.<Unicorn>of(Unicorn::new,MobCategory.CREATURE)
            .sized(.6f,1.95f).clientTrackingRange(8).build(id));
    }

    public static final DeferredHolder<EntityType<?>,EntityType<Unicorn>> UNICORN_NOBLE=unicorn("unicornio_nobre");
    public static final DeferredHolder<EntityType<?>,EntityType<Unicorn>> UNICORN_ARCANE=unicorn("unicornio_arcano");
    public static final DeferredHolder<EntityType<?>,EntityType<Unicorn>> UNICORN_DARK=unicorn("unicornio_sombrio");

    public static void register(IEventBus modBus) {
        REG.register(modBus);
        ModParticles.register(modBus);
        modBus.addListener(ModEntities::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent e) {
        var unicornAttributes=Mob.createMobAttributes().build();
        e.put(UNICORN_NOBLE.get(),unicornAttributes);
        e.put(UNICORN_ARCANE.get(),unicornAttributes);
        e.put(UNICORN_DARK.get(),unicornAttributes);
        e.put(SUMMON.get(), Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 30.0)
            .add(Attributes.ATTACK_DAMAGE, 3.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, 24.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.1)
            .build());
    }
    private ModEntities() {}
}
