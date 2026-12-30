package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Qual diabrete é de cada jogador (salvo no jogador). O diabrete só deixa de existir se for desinvocado ou morrer.
 * Se está SEGUINDO e ficou para trás (teleporte, outra dimensão, área descarregada), é trazido de volta.
 * Qualquer cópia antiga que carregar depois se apaga sozinha, porque o registro aponta para outra.
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class ImpBond {
    private static final String KEY = "etherealms_imp_bond";

    private static CompoundTag kept(Player p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); }
    private static CompoundTag read(Player p) { return kept(p).getCompound(KEY); }
    private static void write(Player p, CompoundTag t) {
        CompoundTag k = kept(p);
        if (t == null) k.remove(KEY); else k.put(KEY, t);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, k);
    }
    public static boolean has(Player p) { return read(p).hasUUID("id"); }
    public static boolean isCurrent(Player p, UUID imp) { return has(p) && read(p).getUUID("id").equals(imp); }
    public static void bind(ServerPlayer p, UnholySummonEntity imp) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", imp.getUUID());
        t.putBoolean("stay", imp.staying());
        t.putFloat("health", imp.getHealth());
        write(p, t);
    }
    public static void release(ServerPlayer p, UUID imp) { if (isCurrent(p, imp)) write(p, null); }

    public static UnholySummonEntity find(ServerPlayer p) {
        if (!has(p)) return null;
        for (ServerLevel level : p.server.getAllLevels())
            if (level.getEntity(read(p).getUUID("id")) instanceof UnholySummonEntity imp && imp.isAlive()) return imp;
        return null;
    }
    /** RESET de raça: apaga NA HORA todo diabrete (e portal) deste jogador em qualquer mundo, inclusive cópias órfãs ou presas na animação de sumir. */
    public static void purge(ServerPlayer p) {
        write(p, null);
        for (ServerLevel level : p.server.getAllLevels()) {
            java.util.List<net.minecraft.world.entity.Entity> kill = new java.util.ArrayList<>();
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof UnholySummonEntity i && i.ownedBy(p.getUUID())) kill.add(e);
                else if (e instanceof UnholyPortalEntity po && po.ownedBy(p.getUUID())) kill.add(e);
            }
            for (var e : kill) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 0.3, e.getZ(), 10, 0.25, 0.2, 0.25, 0.02);
                e.discard();
            }
        }
    }
    /** Desinvocar: se ele estiver longe/descarregado, some quando a área carregar. */
    public static void dismiss(ServerPlayer p) {
        UnholySummonEntity imp = find(p);
        write(p, null);
        if (imp != null) imp.vanish();
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !p.isAlive() || !has(p)) return;
        if (!"demon".equals(ModData.race(p))) { dismiss(p); return; }            // deixou de ser demônio
        CompoundTag t = read(p);
        UnholySummonEntity imp = find(p);
        if (imp != null && !imp.leaving() && imp.skin() != ImpProgress.selected(p)) imp.refresh(p, false);
        if (t.getBoolean("stay")) return;                                        // parado: fica onde está, mesmo descarregado
        boolean lost = imp == null || imp.level() != p.level() || imp.distanceToSqr(p) > 32 * 32;
        int missing = lost ? t.getInt("missing") + 1 : 0;
        t.putInt("missing", missing);
        write(p, t);
        if (missing < 5 || p.isSpectator()) return;                              // espera 5 s (a área pode só estar carregando)
        if (imp != null && imp.level() == p.level()) { imp.teleportTo(p.getX(), p.getY(), p.getZ()); return; }
        UnholySummonEntity fresh = ModEntities.SUMMON.get().create(p.serverLevel());
        if (fresh == null) return;
        fresh.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0F);
        fresh.start(p.getUUID());
        fresh.skipEmerge();
        fresh.refresh(p, true);
        float health = imp != null ? imp.getHealth() : t.getFloat("health");
        if (health > 0F) fresh.setHealth(Math.min(health, fresh.getMaxHealth()));
        bind(p, fresh);                                                          // registra ANTES de entrar no mundo
        p.serverLevel().addFreshEntity(fresh);
        if (imp != null) imp.discard();
    }
    private ImpBond() {}
}
