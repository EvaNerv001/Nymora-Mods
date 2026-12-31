package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Evolução do diabrete. Fica salva NO JOGADOR (sobrevive a morte, sumiço e relog). */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class ImpProgress {
    public static final double HEALTH = 30, DAMAGE = 3, SCALE = 1.0;
    /** Aparências: 0 = Original (padrão), 1 = Cute Imp, 2 = Shadow Imp. Salva no jogador; só visual. */
    public static final int SKINS = 3;
    private static final String KEY = "etherealms_imp";

    public static CompoundTag read(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
    }
    private static void write(ServerPlayer p, CompoundTag data) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.put(KEY, data);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }
    public static int skin(CompoundTag t) { return Math.max(0, Math.min(SKINS - 1, t.getInt("skin"))); }

    /** Aparência escolhida na hora de invocar (só visual). */
    /** PERMANENTE: a primeira escolha trava (NBT persistente do jogador, sobrevive a morte/relog/servidor). Quem já tinha uma aparência salva antes desta regra também fica travado nela. */
    public static boolean locked(CompoundTag t) { return t.getBoolean("skinLocked") || t.contains("skin"); }
    /** Troca de raça (Cristal de Renascimento ou /raca): desinvoca o diabrete e libera a escolha de novo e volta ao estágio 1 (xp zera). Almas e selos ficam. */
    public static void resetChoice(ServerPlayer p) {
        etherealms.races.race.SkillEffects.cancelImpPortal(p.getUUID());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new etherealms.races.network.DemonFxPacket(p.getId(), 0));   // portal cancelado: a pose termina junto
        ImpBond.purge(p);   // reset: nada de animação de sumir (era o que podia deixar o diabrete preso no chão)
        CompoundTag t = read(p);
        t.remove("skin");
        t.remove("skinLocked");
        t.remove("stage");     // todo reset de raça devolve o diabrete ao estágio 1 (a próxima invocação já nasce como Diabrete)
        t.remove("xp");
        t.remove("upgrades");
        write(p, t);
    }
    /** Devolve false (e não muda nada) se o jogador já escolheu: pedidos de outro modelo, vindos de cliente adulterado ou não, são ignorados. */
    public static boolean chooseSkin(ServerPlayer p, int skin) {
        CompoundTag t = read(p);
        if (locked(t)) return false;
        t.putInt("skin", Math.max(0, Math.min(SKINS - 1, skin)));
        t.putBoolean("skinLocked", true);
        write(p, t);
        return true;
    }

    /** Remove legacy progression while preserving the chosen familiar. */
    public static void clearLegacy(ServerPlayer p) {
        CompoundTag t = read(p);
        if (t.contains("stage") || t.contains("xp") || t.contains("upgrades")) {
            t.remove("stage"); t.remove("xp"); t.remove("upgrades"); write(p, t);
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Enemy)) return;
        var killer = e.getSource().getEntity();
        ServerPlayer p = null;
        if (killer instanceof UnholySummonEntity imp) p = imp.owner();
        else if (killer instanceof ServerPlayer sp && !sp.level().getEntitiesOfClass(UnholySummonEntity.class,
                sp.getBoundingBox().inflate(16), x -> x.ownedBy(sp.getUUID())).isEmpty()) p = sp;
        if (p == null) return;
        var owner = p;
        p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(24), x -> x.ownedBy(owner.getUUID())).forEach(UnholySummonEntity::cheer);
    }
    private ImpProgress() {}
}
