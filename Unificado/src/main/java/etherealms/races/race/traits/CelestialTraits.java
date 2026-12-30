package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Celestial: Estrutura Metálica, Resistência a Contaminantes, Metabolismo Artificial / Núcleo Instável, Manutenção Energética.
 * A BARRA DE FOME mostra a energia do núcleo (0-100). Recarga: sol, bloco de redstone por perto, ou agachar + usar pó de redstone no ar.
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class CelestialTraits implements RacePassive {
    private static float energy(ServerPlayer p) { var d = Traits.data(p); return d.contains("nym_energy") ? d.getFloat("nym_energy") : 100F; }
    private static void energy(ServerPlayer p, float v) { Traits.data(p).putFloat("nym_energy", Math.max(0F, Math.min(100F, v))); }
    @Override public void tick(ServerPlayer p) {
        boolean unstable = Traits.running(p, "unstable");
        Traits.status(p, "celestial_unstable", unstable);
        Traits.add(p, Attributes.ARMOR, "celestial_metal", unstable ? 0 : 4);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "celestial_glitch", unstable ? -0.15 : 0);
        float e = energy(p);
        if (!p.isCreative()) {
            e -= p.isSprinting() ? 0.056F : 0.028F;                                           // cheio -> vazio em ~30 min parado
            if (p.level().isDay() && p.level().canSeeSky(p.blockPosition().above()) && !p.level().isRainingAt(p.blockPosition().above())) e += 0.12F;
            if (p.tickCount % 40 == 0 && !Traits.scan(p, 2, 1, s -> s.is(Blocks.REDSTONE_BLOCK)).isEmpty()) e += 4F;
            energy(p, e);
        }
        var food = p.getFoodData();
        food.setFoodLevel(Math.max(1, (int) Math.ceil(energy(p) / 5F)));                      // nunca 0: sem morrer de fome
        food.setSaturation(0F);
        boolean empty = energy(p) <= 5F;
        Traits.status(p, "celestial_empty", empty);
        if (empty) { Traits.effect(p, MobEffects.MOVEMENT_SLOWDOWN, 40, 1); Traits.effect(p, MobEffects.WEAKNESS, 40, 0); }
    }
    @Override public boolean denies(MobEffectInstance e) { return e.getEffect().equals(MobEffects.POISON) || e.getEffect().equals(MobEffects.HUNGER); }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) {
        if (Traits.magic(s) && !Traits.running(p, "unstable_cd")) { Traits.start(p, "unstable", 160); Traits.start(p, "unstable_cd", 400); }
        return a;
    }
    @SubscribeEvent
    public static void noFood(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start e) {   // não come: só maçã dourada e mel (pelos efeitos)
        var item = e.getItem();
        if (!Traits.is(e.getEntity(), "celestial") || !item.has(net.minecraft.core.component.DataComponents.FOOD)
                || item.is(Items.GOLDEN_APPLE) || item.is(Items.ENCHANTED_GOLDEN_APPLE) || item.is(Items.HONEY_BOTTLE)) return;
        e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("etherealms.trait.celestial_food"), true);
    }
    @SubscribeEvent
    public static void recharge(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Traits.is(p, "celestial") || !p.isShiftKeyDown() || !e.getItemStack().is(Items.REDSTONE) || energy(p) >= 99F) return;
        energy(p, energy(p) + 20F);
        if (!p.isCreative()) e.getItemStack().shrink(1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.5, 0.3, 0.1);
        p.displayClientMessage(Component.translatable("etherealms.trait.celestial_charge", (int) energy(p)), true);
    }
}
