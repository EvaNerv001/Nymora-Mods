package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Anão: Resistência Ancestral, Centro de Gravidade, Espaços Baixos / Baixa Estatura, Passos Curtos, Maldição Persistente. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class DwarfTraits implements RacePassive {
    private static final List<Holder<MobEffect>> BODY = List.of(MobEffects.LEVITATION, MobEffects.CONFUSION, MobEffects.MOVEMENT_SLOWDOWN,
        MobEffects.WEAKNESS, MobEffects.DIG_SLOWDOWN, MobEffects.POISON);
    /** Efeitos recém-aplicados que serão encurtados no próximo tick (não dá para mudar dentro do próprio evento). */
    private static final List<Object[]> PENDING = new ArrayList<>();
    private static boolean shortening;

    @Override public float knockback() { return 0.35F; }
    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, "dwarf_anchor", 0.65);
        Traits.add(p, Attributes.BLOCK_INTERACTION_RANGE, "dwarf_arm_block", -0.5);
        Traits.add(p, Attributes.ENTITY_INTERACTION_RANGE, "dwarf_arm_entity", -0.4);
        boolean low = Traits.lowCeiling(p);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "dwarf_gait", low ? 0.12 : -0.08);            // passos curtos; em passagens baixas fica à vontade
        Traits.add(p, Attributes.SNEAKING_SPEED, "dwarf_sneak", low ? 0.3 : 0);
    }
    @Override public void fast(ServerPlayer p) {
        if (PENDING.isEmpty()) return;
        PENDING.removeIf(o -> ((ServerPlayer) o[0]).isRemoved());
        for (var it = PENDING.iterator(); it.hasNext();) {
            Object[] o = it.next();
            if (o[0] != p) continue;
            it.remove();
            MobEffectInstance m = p.getEffect(((MobEffectInstance) o[1]).getEffect());
            if (m == null || m.isInfiniteDuration()) continue;
            shortening = true;
            p.removeEffect(m.getEffect());
            p.addEffect(new MobEffectInstance(m.getEffect(), m.getDuration() / 2, m.getAmplifier(), m.isAmbient(), m.isVisible(), m.showIcon()));
            shortening = false;
        }
    }
    @SubscribeEvent
    public static void added(MobEffectEvent.Added e) {
        if (shortening || !(e.getEntity() instanceof ServerPlayer p) || !Traits.is(p, "dwarf")) return;
        MobEffectInstance m = e.getEffectInstance();
        // efeitos curtos (renovados o tempo todo por condições) ficam como estão
        if (BODY.contains(m.getEffect()) && !m.isAmbient() && m.getDuration() > 40) PENDING.add(new Object[]{p, m});
    }
    @SubscribeEvent
    public static void curse(MobEffectEvent.Remove e) {                                       // leite não tira maldições
        if (e.getCure() != EffectCures.MILK || !Traits.is(e.getEntity(), "dwarf") || e.getEffectInstance() == null) return;
        if (e.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.setCanceled(true);
    }
    @SubscribeEvent
    public static void left(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { PENDING.removeIf(o -> o[0] == e.getEntity()); }
}
