package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.MimicPacket;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * IMITAÇÃO (X do Slime) — só a APARÊNCIA da criatura (tipo + variação: cor da ovelha, profissão do aldeão, tamanho do slime...).
 * Vida, hitbox, ataques, voo e poderes continuam os do jogador.
 *   1) SALVAR: mate uma criatura comum (não chefe) e aperte X em até SAVE_WINDOW (5 s). Só existe 1 forma salva: salvar outra apaga a anterior.
 *   2) TRANSFORMAR: X (sem nada para salvar) vira a forma salva por no máximo DURATION (30 s). X de novo volta ao normal antes.
 *   3) RECARGA: depois de voltar ao normal, espera COOLDOWN para transformar de novo (hoje 0 = fase de teste; o pedido final é 10 s).
 * A forma salva fica nos dados persistentes do jogador (sobrevive a sair do mundo). O cliente desenha a criatura (client/render/MimicRenderer).
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class Mimicry {
    public static final int SAVE_WINDOW = 5 * 20;    // 5 s depois de matar para apertar X e salvar
    public static final int DURATION = 30 * 20;      // 30 s transformado no máximo
    public static final int COOLDOWN = 0 * 20;       // FASE DE TESTE: sem recarga. Final: 10 * 20 (10 s depois de voltar ao normal)
    private static final String KEY = EtherealmsRaces.ID + ":mimic_form";
    private record Form(String type, CompoundTag look) {}
    private record Pending(Form form, long until) {}
    private static final Map<UUID, Form> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> END = new HashMap<>(), READY = new HashMap<>();
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final net.minecraft.core.particles.DustParticleOptions GEL_DARK = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.30F, 0.74F, 0.72F), 1.4F);    // azul-esverdeado do corpo
    private static final net.minecraft.core.particles.DustParticleOptions GEL_LIGHT = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.62F, 0.93F, 0.90F), 1.0F);   // brilho claro do gel

    /** Sempre "fez algo" (salvou, transformou, desfez ou avisou), então nunca aparece "Sem alvo na mira". */
    public static boolean cast(ServerPlayer sp) {
        UUID id = sp.getUUID(); long now = sp.level().getGameTime();
        Pending p = PENDING.remove(id);
        if (p != null && now <= p.until()) {                                        // 1) salvar a criatura que acabou de morrer
            Form old = saved(sp);
            save(sp, p.form());
            poof(sp, false);
            sp.displayClientMessage(Component.literal("§aForma salva: ").append(name(p.form())).append(Component.literal(old != null && !old.type().equals(p.form().type()) ? " §7(substituiu " : "")).append(old != null && !old.type().equals(p.form().type()) ? name(old).copy().append(")") : Component.empty()), true);
            return true;
        }
        if (ACTIVE.containsKey(id)) { finish(sp, true); return true; }               // 2) já transformado: volta ao normal
        Form f = saved(sp);
        if (f == null) { sp.displayClientMessage(Component.literal("§7Mate uma criatura e aperte X em até 5 s para salvar a forma dela"), true); return true; }
        long ready = READY.getOrDefault(id, 0L);
        if (now < ready) { sp.displayClientMessage(Component.literal("§7Imitação recarregando: " + ((ready - now + 19) / 20) + " s"), true); return true; }
        ACTIVE.put(id, f); END.put(id, now + DURATION);                             // 3) transformar
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new MimicPacket(sp.getId(), f.type(), f.look()));
        poof(sp, true);
        sp.displayClientMessage(Component.literal("§aImitação: ").append(name(f)).append(Component.literal(" §7(30 s · X volta ao normal)")), true);
        return true;
    }

    /** Matou uma criatura comum: abre a janela de 5 s para salvar. */
    @SubscribeEvent public static void kill(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        if (e.getEntity() instanceof ServerPlayer dead) { finish(dead, false); PENDING.remove(dead.getUUID()); return; }
        if (!(e.getSource().getEntity() instanceof ServerPlayer sp) || !"slime".equals(ModData.race(sp))) return;
        if (!(e.getEntity() instanceof Mob m) || m.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return;
        CompoundTag look = m.saveWithoutId(new CompoundTag());
        for (String k : new String[]{"UUID", "Passengers", "leash", "Leash", "Brain", "Pos", "Motion", "Rotation", "ActiveEffects", "active_effects", "HandItems", "ArmorItems", "Inventory", "Offers", "Gossips", "CustomName", "Attributes", "attributes", "Health", "DeathTime", "HurtTime", "Fire"}) look.remove(k);
        Form f = new Form(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString(), look);
        PENDING.put(sp.getUUID(), new Pending(f, sp.level().getGameTime() + SAVE_WINDOW));
        sp.displayClientMessage(Component.literal("§eAperte X em 5 s para salvar a forma: ").append(name(f)), true);
    }

    private static Component name(Form f) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(f.type())).map(t -> (Component) t.getDescription()).orElse(Component.literal(f.type()));
    }
    private static Form saved(ServerPlayer sp) {
        CompoundTag t = sp.getPersistentData().getCompound(KEY);
        return t.contains("type") ? new Form(t.getString("type"), t.getCompound("look")) : null;
    }
    private static void save(ServerPlayer sp, Form f) {
        CompoundTag t = new CompoundTag(); t.putString("type", f.type()); t.put("look", f.look().copy());
        sp.getPersistentData().put(KEY, t);
    }
    private static void finish(ServerPlayer sp, boolean fx) {
        UUID id = sp.getUUID();
        END.remove(id);
        if (ACTIVE.remove(id) == null) return;
        READY.put(id, sp.level().getGameTime() + COOLDOWN);
        if (sp.hasDisconnected()) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new MimicPacket(sp.getId(), "", new CompoundTag()));
        if (fx) { poof(sp, false); sp.displayClientMessage(Component.literal("§7Voltou à forma normal"), true); }
    }
    private static void poof(ServerPlayer sp, boolean big) {
        ServerLevel lv = (ServerLevel) sp.level();
        // gosma AZUL, da cor do corpo do slime (nada de verde do slime do jogo nem fumaça branca): pedacinhos de gel + gotas + brilho
        double x = sp.getX(), y = sp.getY() + 0.8, z = sp.getZ();
        lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()), x, y, z, big ? 30 : 12, 0.45, 0.5, 0.45, 0.12);
        lv.sendParticles(GEL_DARK, x, y, z, big ? 26 : 10, 0.5, 0.55, 0.5, 0);
        lv.sendParticles(GEL_LIGHT, x, y, z, big ? 18 : 8, 0.45, 0.5, 0.45, 0);
        if (big) lv.sendParticles(ParticleTypes.BUBBLE_POP, x, y, z, 10, 0.5, 0.5, 0.5, 0.05);
        lv.playSound(null, sp.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.2F, big ? 0.7F : 1.3F);
        if (big) lv.playSound(null, sp.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || sp.tickCount % 5 != 0 || !ACTIVE.containsKey(sp.getUUID())) return;
        if (sp.level().getGameTime() >= END.getOrDefault(sp.getUUID(), 0L) || !"slime".equals(ModData.race(sp))) finish(sp, true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { UUID id = e.getEntity().getUUID(); ACTIVE.remove(id); END.remove(id); PENDING.remove(id); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && ACTIVE.get(sp.getUUID()) instanceof Form f) PacketDistributor.sendToPlayer(sp, new MimicPacket(sp.getId(), f.type(), f.look()));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {   // quem chega perto depois também vê a criatura
        if (e.getTarget() instanceof ServerPlayer t && e.getEntity() instanceof ServerPlayer v && ACTIVE.get(t.getUUID()) instanceof Form f) PacketDistributor.sendToPlayer(v, new MimicPacket(t.getId(), f.type(), f.look()));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { ACTIVE.clear(); END.clear(); READY.clear(); PENDING.clear(); }
    private Mimicry() {}
}
