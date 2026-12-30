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
    private static final String KEY = "etherealms_imp";

    public static String name(int skin) { return skin==2 ? "Noxhar" : skin==1 ? "Marvin" : "Varkhan"; }
    public static String contractTitle(String value) {
        return value.replace("Contrato do Original","Contrato de Varkhan")
            .replace("Contrato do Cute","Contrato de Marvin").replace("Contrato do Shadow","Contrato de Noxhar");
    }

    static boolean pact(ServerPlayer player) {
        return read(player).getBoolean("cuteSuccession");
    }

    static void seal(ServerPlayer player) {
        CompoundTag data = read(player);
        data.put("boundGrimoire", data.getCompound("ritualBook"));
        data.remove("ritualBook");
        data.putBoolean("cuteSuccession", true);
        data.putInt("skin", 1);
        data.putBoolean("skinLocked", true);
        write(player, data);
    }

    static void learnContracts(ServerPlayer p, int fragments) {
        CompoundTag t = read(p);
        int old = t.getInt("profanePages");
        if ((fragments & ~old) == 0) return;
        t.putInt("profanePages", old | fragments);
        write(p, t);
    }

    public static int selected(ServerPlayer p) {
        if (!ProfaneContracts.installed()) return 0;
        CompoundTag t = read(p);
        // A escolha confirmada do Shadow em mundos anteriores continua valida.
        // Uma pagina avulsa nunca cria um vinculo.
        if (t.getBoolean("shadowSuccession") || (t.getInt("skin") == 2 && t.getBoolean("skinLocked"))) return 2;
        return t.getBoolean("cuteSuccession") ? 1 : 0;
    }

    public static CompoundTag read(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
    }
    static void write(ServerPlayer p, CompoundTag data) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.put(KEY, data);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }
    /** Trocar de raca encerra a invocacao sem desfazer o pacto. */
    public static void resetChoice(ServerPlayer p) {
        etherealms.races.race.SkillEffects.cancelImpPortal(p.getUUID());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new etherealms.races.network.DemonFxPacket(p.getId(), 0));   // portal cancelado: a pose termina junto
        ImpBond.purge(p);   // reset: nada de animação de sumir (era o que podia deixar o diabrete preso no chão)
        CompoundTag t = read(p);
        t.remove("offeredSkins");
        t.remove("stage");     // todo reset de raça devolve o diabrete ao estágio 1 (a próxima invocação já nasce como Diabrete)
        t.remove("xp");
        t.remove("upgrades");
        write(p, t);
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
