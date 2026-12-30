package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Demônio: Afinidade Profana, Resistência Infernal, Presença Sobrenatural / Instabilidade Sobrenatural, Rejeição Social. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class DemonTraits implements RacePassive {
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) { return Traits.arcane(s) ? a * 1.15F : a; }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) {
        if (Traits.magic(s) && !Traits.running(p, "flux_cd")) {                               // magia atrapalha: fraqueza 5 s, no máximo a cada 15 s
            Traits.start(p, "flux_cd", 300);
            Traits.effect(p, MobEffects.WEAKNESS, 100, 0);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.trait.demon_flux"), true);
        }
        return Traits.fire(s) ? a * 0.5F : a;
    }
    @Override public boolean denies(MobEffectInstance e) { return e.getEffect().equals(MobEffects.WITHER); }
    @Override public void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0 || p.isShiftKeyDown()) return;                              // agachado: os animais não fogem
        for (Animal a : p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(4))) {
            if (a instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame()) continue;
            if (a.isPassenger() || a.isVehicle() || a.isLeashed()) continue;
            var away = DefaultRandomPos.getPosAway((PathfinderMob) a, 10, 5, p.position());
            if (away != null) a.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
        }
    }
    /** Criaturas infernais não atacam primeiro. */
    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof Player p) || !Traits.is(p, "demon") || !(e.getEntity() instanceof Mob m)) return;
        if ((m instanceof AbstractPiglin || m instanceof ZombifiedPiglin || m instanceof Blaze || m instanceof WitherSkeleton) && m.getLastHurtByMob() != p) e.setCanceled(true);
    }
    @SubscribeEvent
    public static void summon(LivingIncomingDamageEvent e) {                                  // invocação do Portal Profano +25%
        if (!(e.getSource().getEntity() instanceof UnholySummonEntity u)) return;
        for (Player p : u.level().players()) if (Traits.is(p, "demon") && u.ownedBy(p.getUUID())) { e.setAmount(e.getAmount() * 1.25F); return; }
    }
}
