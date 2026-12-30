package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;

/** Vantagens e desvantagens de UMA raça. Tudo roda no servidor (menos breakSpeed, que o jogo calcula nos dois lados). */
public interface RacePassive {
    /** A cada 10 ticks (0,5 s): condições de ambiente, atributos, percepção. */
    default void tick(ServerPlayer p) {}
    /** Todo tick: só para o que não pode esperar. */
    default void fast(ServerPlayer p) {}
    default float incoming(ServerPlayer p, DamageSource src, float amount) { return amount; }
    default float outgoing(ServerPlayer p, LivingEntity target, DamageSource src, float amount) { return amount; }
    /** Multiplicador de empurrão recebido. */
    default float knockback() { return 1F; }
    default float breakSpeed(Player p) { return 1F; }
    /** true = o efeito não pega nesta raça. */
    default boolean denies(MobEffectInstance effect) { return false; }
    /** Depois de usar uma habilidade (Z/X). */
    default void onSkill(ServerPlayer p) {}
}
