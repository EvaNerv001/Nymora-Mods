package etherealms.races.race;

import etherealms.races.data.ModData;
import etherealms.races.entity.ModEntities;
import etherealms.races.entity.ImpProgress;
import etherealms.races.entity.UnholyPortalEntity;
import etherealms.races.entity.UnholySummonEntity;
import com.mojang.logging.LogUtils;
import etherealms.races.network.PounceFxPacket;
import etherealms.races.network.NagaBitePacket;
import etherealms.races.network.SkillCooldownPacket;
import org.slf4j.Logger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import etherealms.races.EtherealmsRaces;
import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * SERVIDOR: valida o uso (raça, slot, recarga) e executa a habilidade. Slot 0 (Z) = DANO, slot 1 (X) = UTILIDADE.
 * Os efeitos abaixo são BÁSICOS (valores simples para balancear depois): mude o número e pronto.
 */
public final class SkillEffects {
    /** Modo de teste Oni: 45 s de buff após 3,4 s de transformação; retirada de 1,2 s. */
    private static final int MASK_BUFF_TICKS = 45 * 20, MASK_ANIM_TICKS = 68, MASK_OFF_TICKS = 24;
    private static final Map<UUID, Long> MASK_REMOVAL = new HashMap<>();
    /** Máscara ativa por jogador: {início, fim} em game time. Fica no servidor, então continua contando mesmo se quem olha sair do alcance ou deslogar. */
    private static final Map<UUID, long[]> MASK = new HashMap<>();
    /** Ao entrar: se o jogador ainda tem os efeitos da máscara, retoma a máscara com o tempo que sobrou. */
    public static void restoreMask(ServerPlayer sp) {
        if (!"oni".equals(ModData.race(sp)) || MASK.containsKey(sp.getUUID())) return;
        MobEffectInstance e = sp.getEffect(MobEffects.DAMAGE_BOOST);
        if (e == null || e.getAmplifier() != 1 || e.getDuration() < 5 || e.getDuration() > MASK_BUFF_TICKS) return;
        long now = sp.level().getGameTime(), left = e.getDuration();
        MASK.put(sp.getUUID(), new long[]{now - (MASK_ANIM_TICKS + MASK_BUFF_TICKS - left), now + left});
    }
    public static void sendMask(ServerPlayer sp, ServerPlayer to) {
        long[] m = MASK.get(sp.getUUID()); if (m == null) return; long now = sp.level().getGameTime();
        int rem = (int) (m[1] - now); if (rem <= 0) return; rem += MASK_OFF_TICKS;
        PacketDistributor.sendToPlayer(to, new etherealms.races.network.MaskFxPacket(sp.getId(), rem, (int) (now - m[0])));
    }
    /** Tira a máscara agora: o cliente roda a retirada e, depois dela, a habilidade pode ser ativada de novo. */
    private static void dismissMask(ServerPlayer sp) {
        MASK.remove(sp.getUUID());
        long now = sp.level().getGameTime();
        MASK_REMOVAL.put(sp.getUUID(), now + MASK_OFF_TICKS);
        clearMaskEffect(sp, MobEffects.MOVEMENT_SLOWDOWN, 4);
        clearMaskEffect(sp, MobEffects.DAMAGE_RESISTANCE, 3);
        clearMaskEffect(sp, MobEffects.DAMAGE_RESISTANCE, 0);
        clearMaskEffect(sp, MobEffects.DAMAGE_BOOST, 1);
        clearMaskEffect(sp, MobEffects.MOVEMENT_SPEED, 0);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.MaskFxPacket(sp.getId(), MASK_OFF_TICKS, 1000));
    }
    private static void clearMaskEffect(ServerPlayer sp, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance current = sp.getEffect(effect);
        if (current != null && current.getAmplifier() == amplifier) sp.removeEffect(effect);
    }
    /** A cada 10 ticks: encerra a máscara se o tempo acabou ou se os efeitos sumiram (leite, morte). */
    public static void maskTick(net.minecraft.server.MinecraftServer srv) {
        if (MASK.isEmpty() || srv.getTickCount() % 10 != 0) return;
        for (var it = MASK.entrySet().iterator(); it.hasNext();) {
            var en = it.next(); ServerPlayer p = srv.getPlayerList().getPlayer(en.getKey()); if (p == null) continue;   // offline: o tempo segue, vale ao voltar
            long now = p.level().getGameTime(), st = en.getValue()[0], end = en.getValue()[1];
            boolean gone = now >= end || !p.isAlive() || (now > st + MASK_ANIM_TICKS + 20 && !p.hasEffect(MobEffects.DAMAGE_BOOST));
            if (gone) {
                it.remove();
                if (now >= end && p.isAlive()) { MASK_REMOVAL.put(p.getUUID(), end + MASK_OFF_TICKS); continue; }                                      // fim natural: o cliente já sabe e roda a animação de tirar sozinho
                if (p.isAlive()) MASK_REMOVAL.put(p.getUUID(), now + MASK_OFF_TICKS);
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new etherealms.races.network.MaskFxPacket(p.getId(), p.isAlive() ? MASK_OFF_TICKS : 0, 1000));   // efeito cortado (leite...): tira agora; morto: some
            }
        }
    }
    private static final Map<UUID, long[]> COOLDOWN = new HashMap<>();
    /** Sopro de Fogo do Draconato: ticks até o fogo sair (= BreathState.BLOW, 1,4 s) e o intervalo dos 3 pulsos de dano (total 6 de dano, como antes). */
    private static final int BREATH_WINDUP = 13, BREATH_PULSE = 6, BREATH_PULSES = 9;
    /** Estados temporários das habilidades (Marca, Emboscada, Morcego, Pele Serpentina/de Pedra, Guelras úmidas): "tipo"+UUID -> fim (game time). */
    private static final Map<String, Long> TIMERS = new HashMap<>();

    private static final Logger LOGGER = LogUtils.getLogger();
    /** LOGS TEMPORÁRIOS de depuração (prefixo [skill-debug]). Depois de achar a causa, apague os LOGGER.info/warn marcados com DEBUG. */
    private static final String TAG = "[etherealms_races][skill-debug] ";

    /** Esquece as recargas de um jogador (saiu do servidor) ou de todos (servidor parou): getGameTime() recomeça em outro mundo, então valores velhos travariam a habilidade por horas. */
    public static void forget(UUID id) { COOLDOWN.remove(id); MASK.remove(id); MASK_REMOVAL.remove(id); HellChains.forget(id); NinefoldRupture.forget(id); PhantomReflex.forget(id); UnholyPortalEntity up = UNHOLY.remove(id); if (up != null && !up.isRemoved()) up.discard(); TIMERS.keySet().removeIf(k -> k.endsWith(id.toString())); COCOONED.remove(id); BREATH_GEN.remove(id); BREATH_HELD.remove(id); TRIDENT_HELD.remove(id); TRIDENT_SHOT.remove(id); OVERLOAD_HELD.remove(id); OVERLOAD_BUSY.remove(id); OVERLOAD_SUB.remove(id); SONG.remove(id); }   // saiu do mundo: o tempo da máscara PARA (os efeitos também congelam); ao voltar, restoreMask retoma
    public static void clearAll() { COOLDOWN.clear(); MASK.clear(); MASK_REMOVAL.clear(); TIMERS.clear(); UNHOLY.clear(); HellChains.clearAll(); NinefoldRupture.clearAll(); PhantomReflex.clearAll(); COCOONED.clear(); BREATH_GEN.clear(); BREATH_HELD.clear(); TRIDENT_HELD.clear(); TRIDENT_SHOT.clear(); OVERLOAD_HELD.clear(); OVERLOAD_BUSY.clear(); OVERLOAD_SUB.clear(); SONG.clear(); clearLater(); }

    public static void use(ServerPlayer sp, int slot) {
        String who = sp.getGameProfile().getName();
        String race = ModData.race(sp);
        LOGGER.info(TAG + "SERVIDOR: use() recebido de {} (raça='{}', slot={})", who, race, slot);                       // DEBUG
        List<Skills.Skill> l = Skills.of(race);
        if (slot < 0 || slot >= l.size()) { LOGGER.info(TAG + "RECUSADO ({}): slot {} inexistente para a raça '{}' (habilidades: {})", who, slot, race, l.size()); return; }   // DEBUG
        if (!sp.isAlive()) { LOGGER.info(TAG + "RECUSADO ({}): jogador morto", who); return; }                           // DEBUG
        if (sp.isSpectator()) { LOGGER.info(TAG + "RECUSADO ({}): modo espectador", who); return; }                      // DEBUG
        if (cocooned(sp)) { sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§dVocê está dentro do Casulo Feérico"), true); return; }   // no casulo: sem habilidades
        Skills.Skill s = l.get(slot);
        // Só uma ação por tecla e tick. A duração dos efeitos continua independente da recarga.
        long time = now(sp);
        UUID user = sp.getUUID();
        if (on("input"+slot,user,time)) return;
        setT("input"+slot,user,1,time);
        if ("satyr".equals(race) && (on("ram",user,time) || PeakLeap.active(sp))) return;
        if (Skills.testing() && (on("casting:"+s.id(),user,time)
                || s.id().equals("war_cry") && (on("orc_prepare",user,time) || orcStance(sp)))) return;
        if (s.id().equals("oni_mask")) {                                       // apertar de novo tira a máscara, para o teste não esperar o buff acabar
            long[] m = MASK.get(sp.getUUID());
            long maskNow = sp.level().getGameTime();
            if (maskNow < MASK_REMOVAL.getOrDefault(sp.getUUID(), 0L) || (m != null && maskNow >= m[1] && maskNow < m[1] + MASK_OFF_TICKS)) return;
            MASK_REMOVAL.remove(sp.getUUID());
            if (m != null && sp.level().getGameTime() < m[1]) { dismissMask(sp); return; }
        }
        if (s.id().equals("unholy_portal")) {                                  // só um por vez: X de novo desinvoca
            if (etherealms.races.entity.DemonSuccession.active(sp) || (ImpProgress.selected(sp)==1 && etherealms.races.entity.UnholySummonEntity.marvinReturning(sp))) return;
            UnholyPortalEntity p = UNHOLY.get(sp.getUUID());
            if ((p != null && p.busy()) || etherealms.races.entity.ImpBond.has(sp)) { if (p != null && p.busy()) p.recall(); PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.DemonFxPacket(sp.getId(), 0)); etherealms.races.entity.ImpBond.dismiss(sp); UNHOLY.remove(sp.getUUID()); sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§7" + ImpProgress.name(ImpProgress.selected(sp)) + " desinvocado"), true); return; }
        }
        if (s.id().equals("ninefold_rupture") && NinefoldRupture.press(sp)) return;   // armada: o 2º Z dispara (sem passar pela recarga); concentrando: avisa
        if (s.id().equals("hell_chains") && HellChains.busy(sp.getUUID())) { sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Correntes já ativas"), true); return; }
        if (s.id().equals("phantom_reflex") && PhantomReflex.active(sp.getUUID())) { if (PhantomReflex.TEST_MODE) PhantomReflex.deactivate(sp); return; }
        if (s.id().equals("scale_armor")) { Crystals.use(sp, slot); return; }   // Cristalização Dracônica: duração e recarga próprias (config)
        long now = sp.level().getGameTime(), max = Skills.testing() ? 0 : (s.id().equals("forest_blessing") ? CrystalConfig.BLESS_COOLDOWN.get() : s.cooldown()) * 20L;
        long[] cd = COOLDOWN.computeIfAbsent(sp.getUUID(), k -> new long[Skills.MAX]);
        if (cd[slot] - now > max) { LOGGER.warn(TAG + "({}) recarga inválida (fim={} agora={}): relógio de outro mundo; zerando", who, cd[slot], now); cd[slot] = 0L; }   // DEBUG
        if (max > 0 && now < cd[slot]) {                                                  // ainda recarregando: avisa o cliente o tempo REAL que falta (HUD nunca fica dessincronizado)
            int rem = (int) (cd[slot] - now);
            LOGGER.info(TAG + "RECUSADO ({}): '{}' em recarga, faltam {} ticks", who, s.id(), rem);                      // DEBUG
            PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(slot, rem, (int) max));
            return;
        }
        if (s.id().equals("peak_leap")) {
            if (!PeakLeap.start(sp)) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.skill.peak_leap.ground"),true);
            return;
        }
        if (s.id().equals("tidal_wave") && !hasWater(sp)) {                              // Tridente de Água: sem água por perto não forma (e não gasta a recarga)
            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.skill.tidal_wave.nowater"), true);
            sfx(sp, SoundEvents.FIRE_EXTINGUISH, 0.4F, 1.8F); return;
        }
        if (s.id().equals("radiance") && OVERLOAD_BUSY.contains(sp.getUUID())) return;   // Sobrecarga já em andamento: apertar de novo não faz nada (e não mostra "Sem alvo")
        cd[slot] = now + max;
        boolean ok;
        try { ok = cast(sp, s.id()); }
        catch (RuntimeException ex) { cd[slot] = 0L; LOGGER.error(TAG + "ERRO executando '" + s.id() + "' (recarga devolvida)", ex); return; }
        if (!ok) { cd[slot] = 0L; if (!s.id().equals("forest_blessing")) sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Sem alvo na mira"), true); return; }   // sem alvo: não gasta a recarga
        if (Skills.testing()) {
            int duration = switch (s.id()) {
                case "ground_smash" -> 19;
                case "split" -> 22;
                case "heroic_strike" -> 8;
                case "cleave" -> 7;
                case "blood_drain" -> 13;
                default -> 0;
            };
            if (duration>0) setT("casting:"+s.id(),user,duration,time);
        }
        etherealms.races.race.traits.Traits.onSkill(sp);
        if (!s.id().equals("war_cry")) sp.level().playSound(null, sp.blockPosition(), (s.id().equals("headbutt") || slot == 0 && !s.id().equals("forest_blessing")) ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1F);
        if (max > 0) PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(slot, (int) max, (int) max));
        LOGGER.info(TAG + "EXECUTADO ({}): '{}' (recarga {} s)", who, s.id(), max / 20);                              // DEBUG
    }

    // ---------------- as habilidades ----------------
    static void peakLaunched(ServerPlayer sp) {
        int ticks = Skills.testing() ? 0 : CrystalConfig.PEAK_COOLDOWN.get()*20;
        COOLDOWN.computeIfAbsent(sp.getUUID(), k -> new long[Skills.MAX])[0] = sp.level().getGameTime()+ticks;
        if (ticks>0) PacketDistributor.sendToPlayer(sp,new SkillCooldownPacket(0,ticks,ticks));
        etherealms.races.race.traits.Traits.onSkill(sp);
        sp.level().playSound(null,sp.blockPosition(),SoundEvents.GOAT_LONG_JUMP,SoundSource.PLAYERS,1F,1F);
    }

    private static boolean cast(ServerPlayer sp, String id) {
        switch (id) {
            // ===== DANO =====
            case "forest_blessing" -> { if (!forestBlessing(sp)) return false; }
            case "heroic_strike" -> redstoneGrenade(sp);   // Humano Z: GRANADA DE REDSTONE (votação dez/2026; o antigo Golpe Heróico segue em heroicStrike, sem tecla)
            case "ninefold_rupture" -> { if (!NinefoldRupture.cast(sp)) return false; }
            case "foxfire" -> { if (!foxfire(sp)) return false; }
            case "dragon_breath" -> dragonBreath(sp);   // animação (pose, boca, fogo) no cliente; o dano cai em 3 pulsos DURANTE o sopro (BREATH_WINDUP)
            case "pixie_dust" -> pixieDust(sp);
            case "ground_smash" -> {   // animação começa já; o DANO só cai quando o kanabô bate no chão (SmashMotion.HIT = 0,93 s)
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.SmashFxPacket(sp.getId()));
                later(19, () -> { if (!sp.isAlive() || sp.hasDisconnected()) return; for (LivingEntity e : near(sp, 4.5)) { hit(sp, e, 6F); shove(sp, e, 0.8); } });
            }
            case "cleave" -> { if (!brutalThrow(sp)) return false; }   // Orc Z: ARREMESSO BRUTAL (aprovada; o golpe largo antigo segue em cleave)
            case "pounce" -> crossedClaws(sp);   // Felino Z: GARRAS CRUZADAS, dois cortes seguidos (votação dez/2026; o bote antigo segue em pounce)
            case "split" -> { if (!gooSplit(sp)) return false; }
            case "horn_charge" -> hornCharge(sp);
            case "radiance" -> { if (!criticalOverload(sp)) return false; }   // Celestial Z: SOBRECARGA CRÍTICA (segurar o Z carrega; soltar descarrega)
            case "blood_drain" -> { if (!bloodDrain(sp)) return false; }
            case "tidal_wave" -> oceanTrident(sp);   // Tritão Z: TRIDENTE OCEÂNICO (aprovada)
            case "venom_spit" -> { if (!venomBite(sp)) return false; }   // Nagá Z: BOTE VENENOSO (aprovada)
            case "headbutt" -> headbutt(sp);
            case "hell_chains" -> { if (!hellChains(sp)) return false; }
            case "forge_strike" -> mountainBreaker(sp);   // Anão Z: QUEBRA-MONTANHAS (aprovada)

            // ===== UTILIDADE =====
            case "astral_arrows" -> astralArrows(sp);
            case "second_wind" -> { if (!grapplingHook(sp)) return false; }   // Humano X: GANCHO MECÂNICO (sem superfície na mira = "Sem alvo")
            case "phantom_reflex" -> PhantomReflex.activate(sp);
            case "flutter" -> faeCocoon(sp);   // Fada X: CASULO FEÉRICO (aprovada)
            case "oni_mask" -> {   // MÁSCARA ONI: a animação toda (puxar, vestir, gritar) roda no cliente; aqui ficam o buff, a proteção durante a animação e o aviso aos clientes
                effect(sp, MobEffects.MOVEMENT_SLOWDOWN, MASK_ANIM_TICKS, 4); effect(sp, MobEffects.DAMAGE_RESISTANCE, MASK_ANIM_TICKS, 3);       // 3 s concentrado: quase parado e protegido enquanto veste a máscara
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.MaskFxPacket(sp.getId(), MASK_ANIM_TICKS + MASK_BUFF_TICKS + MASK_OFF_TICKS, 0));
                long t0 = sp.level().getGameTime(); MASK.put(sp.getUUID(), new long[]{t0, t0 + MASK_ANIM_TICKS + MASK_BUFF_TICKS});
                later(MASK_ANIM_TICKS, () -> { if (sp.isAlive() && MASK.containsKey(sp.getUUID()) && MASK.get(sp.getUUID())[0] == t0) { sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); sp.removeEffect(MobEffects.DAMAGE_RESISTANCE); effect(sp, MobEffects.DAMAGE_BOOST, MASK_BUFF_TICKS, 1); effect(sp, MobEffects.MOVEMENT_SPEED, MASK_BUFF_TICKS, 0); effect(sp, MobEffects.DAMAGE_RESISTANCE, MASK_BUFF_TICKS, 0); } });   // buffs começam após a transformação
            }
            case "war_cry" -> warCry(sp);
            case "night_eyes" -> acrobaticDodge(sp);   // Felino X: REFLEXO ACROBÁTICO (aprovada; a visão noturna antiga segue em nightEyes)
            case "bounce" -> bounce(sp);
            case "imitacao" -> { if (!Mimicry.cast(sp)) return false; }   // X do Slime: vira a criatura na mira (só aparência)
            case "healing_light" -> healingLight(sp);
            case "ascend" -> selfRepair(sp);   // Celestial X: AUTORREPARAÇÃO (empate na votação, decidido pelo responsável)
            case "bat_form" -> batForm(sp);
            case "aqua_breath" -> favorableCurrent(sp);   // Tritão X: CORRENTE FAVORÁVEL (votação dez/2026)
            case "coil" -> serpentSlide(sp);   // Nagá X: DESLIZAMENTO (votação dez/2026)
            case "pan_flute" -> mountainSong(sp);   // Sátiro X: CANÇÃO DA MONTANHA (agachado troca a melodia)
            case "unholy_portal" -> unholyPortal(sp);
            case "stone_skin" -> portableForge(sp);   // Anão X: FORJA PORTÁTIL (aprovada)
            default -> { }
        }
        return true;
    }

    // ---------------- ações atrasadas (servidor) ----------------
    private static final java.util.List<Object[]> LATER = new java.util.ArrayList<>();
    private static void later(int ticks, Runnable r) { synchronized (LATER) { LATER.add(new Object[]{ticks, r}); } }
    /** Chamado todo tick do servidor (RacePowers). */
    private static final java.util.List<Runnable> RUN = new java.util.ArrayList<>();
    public static void tickLater() {
        synchronized (LATER) { if (LATER.isEmpty()) return; }                     // nada agendado: não faz nada (antes criava uma lista todo tick)
        java.util.List<Runnable> run = RUN; run.clear();
        synchronized (LATER) { for (var it = LATER.iterator(); it.hasNext();) { Object[] a = it.next(); int t = (int) a[0] - 1; if (t <= 0) { run.add((Runnable) a[1]); it.remove(); } else a[0] = t; } }
        for (int i = 0, n = run.size(); i < n; i++) { try { run.get(i).run(); } catch (RuntimeException ex) { LOGGER.error("acao atrasada falhou", ex); } }
        run.clear();
    }
    public static void clearLater() { synchronized (LATER) { LATER.clear(); } }

    // ---------------- ferramentas ----------------
    /** Alvo válido: nunca você, mortos, armor stands, jogadores da mesma equipe / com PvP desligado, nem mascotes seus ou de aliados (lobos, gatos, papagaios, cavalos domados...). */
    public static boolean canTarget(ServerPlayer sp, LivingEntity e) { return valid(sp, e); }
    private static boolean valid(ServerPlayer sp, LivingEntity e) {
        if (e instanceof UnholySummonEntity u && u.ownedBy(sp.getUUID())) return false;   // sua própria invocação
        if (e == sp || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) return false;
        if (e.isAlliedTo(sp)) return false;
        if (e instanceof Player o && !sp.canHarmPlayer(o)) return false;
        if (e instanceof OwnableEntity oe) {
            Entity owner = oe.getOwner();
            if (sp.getUUID().equals(oe.getOwnerUUID()) || (owner != null && (owner == sp || owner.isAlliedTo(sp)))) return false;
        }
        return true;
    }
    /** Distância horizontal entre as bordas (ignora altura: pular não tira o alvo do alcance). */
    private static double gapH(ServerPlayer sp, LivingEntity e) { double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ(); return Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - e.getBbWidth() * 0.5 - sp.getBbWidth() * 0.5); }
    private static boolean vertOk(ServerPlayer sp, LivingEntity e) { return e.getBoundingBox().maxY >= sp.getY() - 2.5 && e.getBoundingBox().minY <= sp.getEyeY() + 2.5; }
    private static List<LivingEntity> near(ServerPlayer sp, double r) {
        return sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r + 1.5, 3.5, r + 1.5), e -> valid(sp, e) && vertOk(sp, e) && gapH(sp, e) <= r);
    }
    /** Cone no PLANO HORIZONTAL (a inclinação da mira e o pulo não contam); colado em você (<1 bloco) acerta mesmo de lado. */
    private static List<LivingEntity> cone(ServerPlayer sp, double r, double minDot) {
        Vec3 look = sp.getLookAngle(); double hl = Math.sqrt(look.x * look.x + look.z * look.z);
        Vec3 f = hl < 1e-3 ? Vec3.directionFromRotation(0F, sp.getYRot()) : new Vec3(look.x / hl, 0, look.z / hl);
        double md = Math.min(minDot, 0.8);                                     // cone mais generoso que o 3D antigo (0,93 ~ 21° era estreito demais)
        return near(sp, r).stream().filter(e -> {
            double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ(), d = Math.sqrt(dx * dx + dz * dz);
            if (d < 1e-4) return true;
            double dot = (dx * f.x + dz * f.z) / d;
            return dot >= md || (gapH(sp, e) < 1.0 && dot >= -0.2);
        }).toList();
    }
    /** O alvo mais próximo na mira (até "range" blocos). */
    private static LivingEntity aim(ServerPlayer sp, double range) {
        LivingEntity best = null; double bd = Double.MAX_VALUE;
        for (LivingEntity e : cone(sp, range, 0.8)) { double d = gapH(sp, e); if (d < bd) { bd = d; best = e; } }
        return best;
    }
    private static List<Player> allies(ServerPlayer sp, double r) { return alliesAt(sp, sp.position(), r); }   // inclui você; jogador INIMIGO (PvP ligado) não conta
    private static void hit(ServerPlayer sp, LivingEntity e, float dmg) { e.invulnerableTime = 0; etherealms.races.race.traits.Traits.skillDamage = true; try { e.hurt(sp.damageSources().playerAttack(sp), dmg); } finally { etherealms.races.race.traits.Traits.skillDamage = false; } }
    private static void shove(ServerPlayer sp, LivingEntity e, double force) { double k = etherealms.races.race.traits.Traits.pushScale(e); Vec3 d = e.position().subtract(sp.position()).multiply(1, 0, 1).normalize().scale(force * k); e.push(d.x, 0.3 * Math.min(1.0, k), d.z); e.hurtMarked = true; }
    /** Avanço horizontal pela direção do corpo (yaw): nunca vira zero/NaN ao olhar para cima ou para baixo. No chão sobe um pouco (tira o atrito); no ar mantém a altura. */
    private static void dash(ServerPlayer sp, double force) {
        Vec3 d = Vec3.directionFromRotation(0F, sp.getYRot());
        double up = sp.onGround() ? 0.32 : Math.max(0.1, sp.getDeltaMovement().y);
        sp.setDeltaMovement(d.x * force, up, d.z * force);
        sp.hurtMarked = true;                                                  // manda a velocidade nova ao cliente do próprio jogador
    }
    private static final double POUNCE_RANGE = 4.5;
    /** Alvo do bote, escolhido ANTES do avanço, em plano horizontal: distância entre as caixas <= 4,5 e dentro de ~40° da frente (mais folga quando colado), com linha de visão. Ignora a inclinação da mira. */
    private static final int POUNCE_MAX = 6;      // quantos inimigos o bote pode acertar de uma vez
    private static java.util.List<LivingEntity> pounceTargets(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle(); double hl = Math.sqrt(look.x * look.x + look.z * look.z);
        Vec3 f = hl < 1e-3 ? Vec3.directionFromRotation(0F, sp.getYRot()) : new Vec3(look.x / hl, 0, look.z / hl);
        java.util.List<java.util.Map.Entry<Double, LivingEntity>> found = new java.util.ArrayList<>();
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(POUNCE_RANGE + 1.5, 2.5, POUNCE_RANGE + 1.5), x -> valid(sp, x))) {
            double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ(), d = Math.sqrt(dx * dx + dz * dz);
            double gap = Math.max(0.0, d - e.getBbWidth() * 0.5 - sp.getBbWidth() * 0.5);
            if (gap > POUNCE_RANGE) continue;
            double dot = d < 1e-4 ? 1.0 : (dx * f.x + dz * f.z) / d;
            if (dot < (gap < 1.0 ? 0.3 : 0.77)) continue;
            if (e.getBoundingBox().maxY < sp.getY() - 2.5 || e.getBoundingBox().minY > sp.getEyeY() + 2.5) continue;
            if (!sp.hasLineOfSight(e)) continue;
            double score = gap + (1.0 - dot) * 3.0;
            found.add(java.util.Map.entry(score, e));
        }
        found.sort(java.util.Map.Entry.comparingByKey());                      // mais perto / mais na frente primeiro
        java.util.List<LivingEntity> out = new java.util.ArrayList<>();
        for (var en : found) { if (out.size() >= POUNCE_MAX) break; out.add(en.getValue()); }
        return out;
    }
    private static void pounce(ServerPlayer sp) {
        java.util.List<LivingEntity> ts = pounceTargets(sp);                   // 1) alvos (todos os que estão perto, na frente) antes de qualquer movimento
        dash(sp, 1.15);                                                        // 2) avanço (sempre: dá para errar)
        ServerLevel lv = (ServerLevel) sp.level();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new PounceFxPacket(sp.getId(), ts.stream().map(LivingEntity::getId).toList()));   // pose + garras SEMPRE; corte só nos alvos acertados
        lv.playSound(null, sp.blockPosition(), SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.7F, 1.35F);                           // feedback sonoro mesmo errando
        lv.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.1, sp.getZ(), 5, 0.25, 0.05, 0.25, 0.02);                  // poeira discreta
        LOGGER.info(TAG + "pounce: {} alvo(s) {}", ts.size(), ts.isEmpty() ? "(errou)" : ts.stream().map(x -> x.getName().getString() + " #" + x.getId()).toList());           // DEBUG
        for (LivingEntity t : ts) {                                            // 3) acerto em cada um
            hit(sp, t, 6F); shove(sp, t, 0.3);
            Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
            lv.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.2);
            lv.sendParticles(ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, 4, 0.25, 0.25, 0.25, 0.1);
        }
    }
    /** Z do Draconato: avisa os clientes (pose + boca + fogo sincronizados), fica concentrado (lento) e solta 3 pulsos de fogo em cone enquanto o sopro dura. */
    private static final Map<UUID, Integer> BREATH_GEN = new HashMap<>();
    private static final Set<UUID> BREATH_HELD = new HashSet<>();
    private static final int BREATH_MAX = (int) (etherealms.races.race.BreathState.MAX_SUSTAIN * 20) / BREATH_PULSE;   // pulsos no máximo (= barra de fôlego)
    /** O cliente avisa que apertou/soltou a tecla do sopro. */
    public static void setBreathHeld(ServerPlayer sp, boolean down) { if (down) BREATH_HELD.add(sp.getUUID()); else { BREATH_HELD.remove(sp.getUUID()); TRIDENT_HELD.remove(sp.getUUID()); OVERLOAD_HELD.remove(sp.getUUID()); } }   // soltar o Z: também arremessa o Tridente de Água
    private static final Set<UUID> TRIDENT_HELD = new HashSet<>();
    private static final Map<UUID, Long> TRIDENT_SHOT = new HashMap<>();
    /** CASULO FEÉRICO: quem está dentro fica PRESO — não anda, não pula, não bate, não quebra nem usa nada. uuid -> tick do fim. */
    private static final Map<UUID, Long> COCOONED = new HashMap<>();
    private static final net.minecraft.resources.ResourceLocation COCOON_LOCK = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(etherealms.races.EtherealmsRaces.ID, "cocoon_lock");
    private static boolean cocooned(net.minecraft.world.entity.Entity e) {
        if (e == null) return false;
        Long t = COCOONED.get(e.getUUID());
        return t != null && e.level().getGameTime() < t;
    }
    private static void cocoonLock(Player p, boolean on) {
        for (var a : List.of(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH)) {
            var inst = p.getAttribute(a); if (inst == null) continue;
            if (on) inst.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(COCOON_LOCK, -1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            else inst.removeModifier(COCOON_LOCK);
        }
    }
    public static void cocoonNoAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) { if (cocooned(e.getEntity())) e.setCanceled(true); }
    public static void cocoonNoBreak(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) { if (cocooned(e.getEntity())) e.setCanceled(true); }
    public static void cocoonNoUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) { if (cocooned(e.getEntity())) e.setCanceled(true); }
    public static void cocoonNoUseBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) { if (cocooned(e.getEntity())) e.setCanceled(true); }
    public static void cocoonNoHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {   // flecha/tridente atirado de dentro também não acerta
        var src = e.getSource().getEntity();
        if (src instanceof Player && cocooned(src)) e.setCanceled(true);
    }
    /** Tridente de Água nunca quebra bloco: mirando ou logo após atirar (1 s), quebrar bloco é cancelado. */
    public static void noTridentBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        UUID id = e.getPlayer().getUUID();
        Long t = TRIDENT_SHOT.get(id);
        if (TRIDENT_HELD.contains(id) || (t != null && e.getPlayer().level().getGameTime() - t < 20)) e.setCanceled(true);
        else if (t != null) TRIDENT_SHOT.remove(id);
    }
    private static void dragonBreath(ServerPlayer sp) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.BreathFxPacket(sp.getId(), 0));
        BREATH_HELD.add(sp.getUUID());                                                           // quem acabou de apertar está segurando até o cliente avisar que soltou
        int gen = BREATH_GEN.merge(sp.getUUID(), 1, Integer::sum);
        breathPulse(sp, gen, 0);
    }
    /** Pulso i do fogo: dano no jato inteiro + queima o caminho. Os 5 primeiros acontecem sempre (toque); depois só continua se a tecla está apertada e ainda há fôlego. */
    private static void breathPulse(ServerPlayer sp, int gen, int i) {
        later(i == 0 ? BREATH_WINDUP : BREATH_PULSE, () -> {
            UUID id = sp.getUUID();
            if (BREATH_GEN.getOrDefault(id, 0) != gen) return;                                    // outro sopro assumiu
            boolean alive = sp.isAlive() && !sp.hasDisconnected();
            if (alive) {
                // Movimento livre durante o sopro vulcanico.               // concentrado enquanto sopra
                float dmg = i < 5 ? 2.5F : 2.0F;
                for (LivingEntity e : flameHits(sp, etherealms.races.race.BreathState.RANGE)) { hit(sp, e, dmg); e.setRemainingFireTicks(100); }   // dano em TODO o comprimento do fogo
                if (i % 2 == 0) scorch(sp, etherealms.races.race.BreathState.RANGE);
            }
            if (alive && i + 1 < BREATH_MAX && (i + 1 < BREATH_PULSES || BREATH_HELD.contains(id))) { breathPulse(sp, gen, i + 1); return; }
            BREATH_HELD.remove(id);
            if (!sp.hasDisconnected()) PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.BreathFxPacket(sp.getId(), 1));   // acabou: o fogo apaga
        });
    }
    /** Queima o caminho do jato: mata plantas/neve, acende fogo no chão e em coisas inflamáveis e TROCA os blocos (madeira/árvores queimam, grama/terra -> terra queimada, pedregulho -> pedra -> pedra lisa, tijolos -> rachados, parede atingida em mancha 3x3). Respeita mobGriefing e proteção de spawn. */
    private static void scorch(ServerPlayer sp, double len) {
        if (!(sp.level() instanceof ServerLevel lv) || !lv.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) return;
        Vec3 eye = sp.getEyePosition(), look = sp.getLookAngle(); var r = sp.getRandom();
        var wall = lv.clip(new ClipContext(eye, eye.add(look.scale(len)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (wall.getType() != net.minecraft.world.phys.HitResult.Type.MISS) len = Math.min(len, wall.getLocation().distanceTo(eye) + .25);
        Set<net.minecraft.core.BlockPos> seen = new HashSet<>(); int budget = 14;
        if (wall.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && wall instanceof net.minecraft.world.phys.BlockHitResult bh) {   // PAREDE atingida: assa/queima o bloco e os vizinhos (mancha 3x3)
            net.minecraft.core.BlockPos c = bh.getBlockPos(); var face = bh.getDirection();
            for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) {
                net.minecraft.core.BlockPos at = face.getAxis() == net.minecraft.core.Direction.Axis.Y ? c.offset(u, 0, v) : face.getAxis() == net.minecraft.core.Direction.Axis.X ? c.offset(0, u, v) : c.offset(u, v, 0);
                var st = lv.getBlockState(at);
                if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity() || !seen.add(at) || !lv.mayInteract(sp, at)) continue;
                if ((u != 0 || v != 0) && r.nextInt(3) == 0) continue;                                // bordas da mancha irregulares
                if (burn(lv, at, st, r)) budget--;
            }
        }
        for (double d = 1.5; d <= len && budget > 0; d += 1.0) {
            double w = 0.3 + 0.1 * d;                                                             // o jato alarga com a distância
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(eye.add(look.scale(d)).add((r.nextDouble() - .5) * w * 2, (r.nextDouble() - .5) * w * 2, (r.nextDouble() - .5) * w * 2));
            for (int dn = 0; dn < 4; dn++) {                                                      // desce até achar o chão
                net.minecraft.core.BlockPos at = bp.below(dn); var st = lv.getBlockState(at);
                if (st.isAir()) continue;
                if (!st.getFluidState().isEmpty() || st.hasBlockEntity()) break;
                var obstruction = lv.clip(new ClipContext(eye, Vec3.atCenterOf(at), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
                if (obstruction.getType() != net.minecraft.world.phys.HitResult.Type.MISS && !obstruction.getBlockPos().equals(at)) break;
                if (!seen.add(at) || !lv.mayInteract(sp, at)) break;
                if (lv.mayInteract(sp, at.above()) && burn(lv, at, st, r)) budget--;
                break;
            }
        }
    }
    private static boolean burn(ServerLevel lv, net.minecraft.core.BlockPos at, net.minecraft.world.level.block.state.BlockState st, net.minecraft.util.RandomSource r) {
        var b = st.getBlock(); var up = at.above(); boolean changed = false;
        if (st.canBeReplaced() || st.is(net.minecraft.tags.BlockTags.SNOW) || b == net.minecraft.world.level.block.Blocks.SNOW) {                // plantas, neve fina: viram fogo / somem
            lv.setBlockAndUpdate(at, net.minecraft.world.level.block.BaseFireBlock.canBePlacedAt(lv, at, net.minecraft.core.Direction.UP) && st.getFlammability(lv, at, net.minecraft.core.Direction.UP) > 0 ? net.minecraft.world.level.block.BaseFireBlock.getState(lv, at) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            return true;
        }
        if (st.is(net.minecraft.tags.BlockTags.LOGS_THAT_BURN) || st.is(net.minecraft.tags.BlockTags.PLANKS) || st.is(net.minecraft.tags.BlockTags.LEAVES)
                || st.is(net.minecraft.tags.BlockTags.WOODEN_STAIRS) || st.is(net.minecraft.tags.BlockTags.WOODEN_SLABS) || st.is(net.minecraft.tags.BlockTags.WOODEN_FENCES)) {   // MADEIRA / ÁRVORE: queima até virar cinza (some sem drop e fica pegando fogo)
            lv.destroyBlock(at, false);
            if (net.minecraft.world.level.block.BaseFireBlock.canBePlacedAt(lv, at, net.minecraft.core.Direction.UP)) lv.setBlockAndUpdate(at, net.minecraft.world.level.block.BaseFireBlock.getState(lv, at));
            return true;
        }
        net.minecraft.world.level.block.state.BlockState to = null;
        if (b == net.minecraft.world.level.block.Blocks.GRASS_BLOCK || b == net.minecraft.world.level.block.Blocks.PODZOL || b == net.minecraft.world.level.block.Blocks.MYCELIUM || b == net.minecraft.world.level.block.Blocks.MOSS_BLOCK
                || b == net.minecraft.world.level.block.Blocks.DIRT || b == net.minecraft.world.level.block.Blocks.ROOTED_DIRT || b == net.minecraft.world.level.block.Blocks.DIRT_PATH) to = net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState();   // terra queimada
        else if (b == net.minecraft.world.level.block.Blocks.COBBLESTONE) to = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();        // assa o pedregulho (igual à fornalha)
        else if (b == net.minecraft.world.level.block.Blocks.STONE) to = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();       // e a pedra vira pedra lisa
        else if (b == net.minecraft.world.level.block.Blocks.STONE_BRICKS) { if (r.nextInt(3) == 0) to = net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS.defaultBlockState(); }
        else if (b == net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS) { if (r.nextInt(3) == 0) to = net.minecraft.world.level.block.Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(); }
        else if (b == net.minecraft.world.level.block.Blocks.ICE || b == net.minecraft.world.level.block.Blocks.PACKED_ICE) to = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
        else if (b == net.minecraft.world.level.block.Blocks.SNOW_BLOCK || b == net.minecraft.world.level.block.Blocks.POWDER_SNOW) to = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        if (to != null) { lv.setBlockAndUpdate(at, to); changed = true; }
        if (lv.getBlockState(up).isAir() && net.minecraft.world.level.block.BaseFireBlock.canBePlacedAt(lv, up, net.minecraft.core.Direction.UP) && (changed || st.getFlammability(lv, at, net.minecraft.core.Direction.UP) > 0 || r.nextInt(3) == 0)) {
            lv.setBlockAndUpdate(up, net.minecraft.world.level.block.BaseFireBlock.getState(lv, up)); changed = true;                                  // fogo em cima
        }
        return changed;
    }
    /** Quem está dentro do jato de fogo: tubo 3D que alarga com a distância, parado na primeira parede (igual ao que o cliente desenha). */
    private static List<LivingEntity> flameHits(ServerPlayer sp, double range) {
        Vec3 eye = sp.getEyePosition(), look = sp.getLookAngle();
        var wall = sp.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double len = wall.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? range : Math.min(range, wall.getLocation().distanceTo(eye) + 0.6);
        return sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(range + 1), e -> {
            if (!valid(sp, e)) return false;
            Vec3 c = e.getBoundingBox().getCenter().subtract(eye); double along = c.dot(look);
            if (along < -0.5 || along > len + e.getBbWidth() / 2) return false;
            return c.subtract(look.scale(along)).length() <= 0.8 + 0.14 * Math.max(0, along) + e.getBbWidth() / 2 + e.getBbHeight() / 4;
        });
    }
    private static final int NIGHT_EYES_TICKS = 2400;   // 2 minutos
    private static void nightEyes(ServerPlayer sp) {
        sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_EYES_TICKS, 0, false, false, true));   // sem redemoinhos de poção; ícone mantido
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.NightEyesFxPacket(sp.getId()));
        ServerLevel lv = (ServerLevel) sp.level();
        lv.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 1.5F);
        lv.playSound(null, sp.blockPosition(), SoundEvents.CAT_PURR, SoundSource.PLAYERS, 0.6F, 1.2F);
        Vec3 e = sp.getEyePosition().add(sp.getLookAngle().scale(0.4));
        Vec3 h = sp.getEyePosition();
        for (int i = 0; i < 16; i++) {                                           // anel de brilho que se abre em volta da cabeça
            double a = i * Math.PI / 8;
            lv.sendParticles(ParticleTypes.END_ROD, h.x, h.y, h.z, 0, Math.cos(a), 0.05, Math.sin(a), 0.12);
        }
        for (int i = 0; i < 6; i++) lv.sendParticles(ParticleTypes.GLOW, h.x, h.y + 0.1, h.z, 0, (i - 2.5) * 0.02, 0.5, (i % 2 - 0.5) * 0.04, 0.08);   // faíscas subindo
    }
    private static void lift(ServerPlayer sp, double up) { sp.setDeltaMovement(sp.getDeltaMovement().add(0, up, 0)); sp.hurtMarked = true; }
    private static void effect(LivingEntity p, Holder<MobEffect> e, int ticks, int amp) { p.addEffect(new MobEffectInstance(e, ticks, amp)); }
    private static void puff(ServerPlayer sp, ParticleOptions fx, int count) { Vec3 p = sp.getEyePosition().add(sp.getLookAngle().scale(1.5)); ((ServerLevel) sp.level()).sendParticles(fx, p.x, p.y - 0.3, p.z, count, 0.6, 0.4, 0.6, 0.05); }
    private static void beam(ServerPlayer sp, LivingEntity t, ParticleOptions fx) {
        Vec3 a = sp.getEyePosition().add(0, -0.2, 0), b = t.getEyePosition(); int steps = Math.max(2, (int) (a.distanceTo(b) * 2));
        for (int i = 1; i <= steps; i++) { Vec3 p = a.lerp(b, i / (double) steps); ((ServerLevel) sp.level()).sendParticles(fx, p.x, p.y, p.z, 1, 0, 0, 0, 0); }
    }
    // =====================================================================================================================
    //  v81 — HABILIDADES MAIS COMPLEXAS. Cada uma tem várias partes (combo, condição, efeito atrasado, área que dura...).
    //  NÃO alteradas: Oni (ground_smash, oni_mask), Draconato (dragon_breath, scale_armor) e o Salto Felino (pounce).
    //  Números (dano, tempo, raio) estão direto no código de cada método: mude e pronto.
    // =====================================================================================================================

    // ---------------- ferramentas das habilidades novas ----------------
    private static boolean live(ServerPlayer sp) { return sp.isAlive() && !sp.hasDisconnected(); }
    private static long now(ServerPlayer sp) { return sp.level().getGameTime(); }
    private static void setT(String kind, UUID id, int ticks, long now) { TIMERS.put(kind + id, now + ticks); }
    private static boolean on(String kind, UUID id, long now) {
        Long end = TIMERS.get(kind + id); if (end == null) return false;
        if (now >= end) { TIMERS.remove(kind + id); return false; }
        return true;
    }
    /** Chamado todo tick do servidor (RacePowers): a cada 30 s apaga os estados já vencidos. */
    public static void purgeTimers(net.minecraft.server.MinecraftServer srv) {
        if (TIMERS.isEmpty() || srv.getTickCount() % 600 != 0) return;
        long n = srv.overworld().getGameTime(); TIMERS.values().removeIf(t -> t < n);
    }
    /** As guelras do Tritão estão úmidas (Fôlego Aquático)? RacePowers usa isto para o ar não acabar em terra. */
    public static boolean hydrated(Player p) { return !TIMERS.isEmpty() && on("aqua", p.getUUID(), p.level().getGameTime()); }

    /** Frente do jogador no plano horizontal. */
    private static Vec3 fwd(ServerPlayer sp) {
        Vec3 l = sp.getLookAngle(); double h = Math.sqrt(l.x * l.x + l.z * l.z);
        return h < 1e-3 ? Vec3.directionFromRotation(0F, sp.getYRot()) : new Vec3(l.x / h, 0, l.z / h);
    }
    /** Inimigos válidos ao redor de um PONTO (não do jogador): círculo horizontal de raio r. */
    private static List<LivingEntity> around(ServerPlayer sp, Vec3 c, double r) {
        return sp.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r + 1.0, 2.5, r + 1.0),
            e -> valid(sp, e) && Math.hypot(e.getX() - c.x, e.getZ() - c.z) - e.getBbWidth() * 0.5 <= r);
    }
    /** Todos os seres válidos numa esfera de raio r (sem limite de altura). */
    private static List<LivingEntity> wide(ServerPlayer sp, double r) {
        return sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r), e -> valid(sp, e) && e.distanceToSqr(sp) <= r * r);
    }
    private static List<Player> alliesAt(ServerPlayer sp, Vec3 c, double r) {   // você + quem NÃO é inimigo (com PvP ligado, jogador inimigo não recebe cura/buff)
        return sp.level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(r), p -> p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(c) <= r * r && (p == sp || !valid(sp, p)));
    }
    /** Executa r(0..times-1) em first, first+every, ... ticks (cada execução deve checar live(sp)). */
    // Reaplicar em teste substitui a sequência de pulsos anterior sem bloquear a tecla.
    private static void repeatLatest(ServerPlayer sp, String skill, int first, int every, int times, java.util.function.IntConsumer r) {
        if (!Skills.testing()) { repeat(first,every,times,r); return; }
        String key="pulse:"+skill+sp.getUUID();
        long end=now(sp)+first+(times-1L)*every+1;
        TIMERS.put(key,end);
        repeat(first,every,times,i -> {
            if (TIMERS.getOrDefault(key,-1L)!=end || !live(sp)) return;
            if (i==times-1) TIMERS.remove(key);
            r.accept(i);
        });
    }
    private static void repeat(int first, int every, int times, java.util.function.IntConsumer r) {
        for (int i = 0; i < times; i++) { final int k = i; later(first + i * every, () -> r.accept(k)); }
    }
    /** Executa body(0), body(1)... a cada "every" ticks enquanto devolver true (para pousos, investidas, ondas...). */
    // A trava termina junto com a última iteração, mesmo se a ação parar antes do previsto.
    private static void actionLoop(ServerPlayer p, String skill, int every, java.util.function.IntPredicate body) {
        if (!Skills.testing()) { loop(every,body); return; }
        String key="casting:"+skill;
        UUID id=p.getUUID();
        setT(key,id,every+1,now(p));
        loop(every,i -> {
            if (!on(key,id,now(p))) return false;
            boolean more=body.test(i);
            if (more) setT(key,id,every+1,now(p));
            else TIMERS.remove(key+id);
            return more;
        });
    }
    private static void loop(int every, java.util.function.IntPredicate body) { loopStep(every, 0, body); }
    private static void loopStep(int every, int i, java.util.function.IntPredicate body) { later(every, () -> { if (body.test(i)) loopStep(every, i + 1, body); }); }
    /** Dano que não empurra tanto quanto um golpe (para efeitos em área que pulsam). */
    private static void dot(ServerPlayer sp, LivingEntity e, float dmg) { e.invulnerableTime = 0; etherealms.races.race.traits.Traits.skillDamage = true; try { e.hurt(sp.damageSources().indirectMagic(sp, sp), dmg); } finally { etherealms.races.race.traits.Traits.skillDamage = false; } }
    /** Remove todos os efeitos negativos; devolve quantos tirou. */
    private static int cleanse(LivingEntity e) {
        List<Holder<MobEffect>> bad = new ArrayList<>();
        for (MobEffectInstance m : e.getActiveEffects()) if (m.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) bad.add(m.getEffect());
        for (Holder<MobEffect> h : bad) e.removeEffect(h);
        return bad.size();
    }
    private static void ring(ServerPlayer sp, Vec3 c, double r, ParticleOptions fx, int n) {
        ServerLevel lv = (ServerLevel) sp.level();
        for (int i = 0; i < n; i++) { double a = i * 2 * Math.PI / n; lv.sendParticles(fx, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0); }
    }
    private static void burst(ServerPlayer sp, ParticleOptions fx, Vec3 p, int n, double spread, double speed) { ((ServerLevel) sp.level()).sendParticles(fx, p.x, p.y, p.z, n, spread, spread, spread, speed); }
    private static void beamTo(ServerPlayer sp, Vec3 b, ParticleOptions fx) {
        Vec3 a = sp.getEyePosition().add(0, -0.2, 0); int steps = Math.max(2, (int) (a.distanceTo(b) * 2));
        for (int i = 1; i <= steps; i++) { Vec3 p = a.lerp(b, i / (double) steps); ((ServerLevel) sp.level()).sendParticles(fx, p.x, p.y, p.z, 1, 0, 0, 0, 0); }
    }
    private static void sfx(ServerPlayer sp, SoundEvent s, float vol, float pitch) { sp.level().playSound(null, sp.blockPosition(), s, SoundSource.PLAYERS, vol, pitch); }
    /** Impulso para cima. O servidor não simula a física do jogador (guarda só o último valor que ELE mesmo pôs), então não reaproveita a velocidade horizontal antiga. */
    private static void launch(ServerPlayer sp, double y) { sp.setDeltaMovement(0, y, 0); sp.hurtMarked = true; }
    /** Cura que passa do máximo vira Absorção (até 3 corações). */
    private static void healOver(ServerPlayer sp, float amt) {
        float room = sp.getMaxHealth() - sp.getHealth(); sp.heal(amt);
        if (amt > room) sp.setAbsorptionAmount(Math.min(6F, sp.getAbsorptionAmount() + (amt - room)));
    }
    // ---------------- efeitos passivos das habilidades (chamado por RacePowers ao receber dano) ----------------
    /** Forma de Morcego (roubo de vida), Pele Serpentina (veneno) e Pele de Pedra (espinhos). */
    public static void modifyDamage(LivingIncomingDamageEvent e) {
        fairyAggro(e);
        if (TIMERS.isEmpty()) return;
        LivingEntity v = e.getEntity(); if (v.level().isClientSide) return;
        long now = v.level().getGameTime(); DamageSource src = e.getSource(); Entity atk = src.getEntity();
        if (v instanceof ServerPlayer cat && on("cat_dodge", cat.getUUID(), now) && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { e.setCanceled(true); return; }   // Reflexo Acrobático: no meio da esquiva o golpe passa
        if (v instanceof ServerPlayer orc && orcStance(orc) && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setAmount(e.getAmount() * .70F);
            if (!on("orc_hit", orc.getUUID(), now)) {
                setT("orc_hit", orc.getUUID(), 5, now);
                burst(orc, ParticleTypes.CRIT, orc.position().add(0,1.1,0), 12,.3,.15);
                sfx(orc, SoundEvents.SHIELD_BLOCK,.85F,.65F);
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(orc, new etherealms.races.network.ModNetwork.OrcFx(orc.getId(), 1));
            }
        }
        if (atk instanceof ServerPlayer a) {
            UUID id = a.getUUID();
            if (on("bat", id, now)) a.heal(Math.min(3F, e.getAmount() * 0.3F));                                      // Forma de Morcego: morde e rouba vida
        }
        if (v instanceof ServerPlayer p && atk instanceof LivingEntity l && src.getDirectEntity() == atk) {        // só golpes corpo a corpo
            if (on("coil", p.getUUID(), now)) l.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));         // Pele Serpentina
            if (on("stone", p.getUUID(), now) && !src.is(DamageTypes.THORNS)) l.hurt(p.damageSources().thorns(p), 3F);   // Pele de Pedra
        }
    }

    // ===================================================== ELFO =====================================================
    /** Bênção da Floresta: funciona em qualquer lugar. Na floresta, uma fadinha aparece e solta pequenas magias nos hostis e em quem você bate / te bate. */
    private static boolean forestBlessing(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        for (var old : lv.getEntities(etherealms.races.entity.ModEntities.FOREST_AURA.get(), a -> a.owner() == sp)) old.discard();
        int ticks = CrystalConfig.BLESS_DURATION.get() * 20;
        spawnAura(sp, sp, ticks);
        sfx(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.6F);
        sfx(sp, SoundEvents.AZALEA_LEAVES_BREAK, 1F, 0.8F);
        return true;
    }
    private static void spawnAura(ServerPlayer caster, Player who, int ticks) {
        var a = new etherealms.races.entity.ForestAuraEntity(etherealms.races.entity.ModEntities.FOREST_AURA.get(), caster.level());
        a.start(who, caster, ticks);
        caster.level().addFreshEntity(a);
        bless(who, Math.min(ticks, 25));
    }
    /** Um pulso por segundo: cura você e os aliados no alcance. O estado é um prazo (nunca soma bônus). */
    public static void blessingPulse(ServerPlayer caster, int left) {
        double r = CrystalConfig.BLESS_RANGE.get();
        ServerLevel lv = (ServerLevel) caster.level();
        for (Player p : alliesAt(caster, caster.position(), r)) {
            p.heal(CrystalConfig.BLESS_HEAL.get().floatValue());
            bless(p, Math.min(left, 25));
            if (p == caster) continue;
            var auras = lv.getEntities(etherealms.races.entity.ModEntities.FOREST_AURA.get(), a -> a.owner() == p);
            if (auras.isEmpty()) spawnAura(caster, p, Math.min(left, 30));
            else for (var a : auras) if (!a.isCaster()) a.extend(Math.min(left, 30));
        }
    }
    // ---- Fadinha da Floresta ----
    /** Guarda quem o elfo bateu primeiro ou quem bateu nele: é o alvo preferido da fada por 8 s. */
    private static void fairyAggro(LivingIncomingDamageEvent e) {
        if (etherealms.races.race.traits.Traits.skillDamage) return;                                   // a magia da própria fada não renova o alvo
        LivingEntity v = e.getEntity(); if (v.level().isClientSide) return;
        Entity atk = e.getSource().getEntity();
        if (atk instanceof ServerPlayer a && v != a && "elf".equals(etherealms.races.data.ModData.race(a))) fairyMark(a, v);
        if (v instanceof ServerPlayer p && atk instanceof LivingEntity l && l != p && "elf".equals(etherealms.races.data.ModData.race(p))) fairyMark(p, l);
    }
    private static void fairyMark(ServerPlayer elf, LivingEntity t) {
        elf.getPersistentData().putUUID("fairy_tgt", t.getUUID());
        elf.getPersistentData().putLong("fairy_tgt_t", elf.level().getGameTime());
    }
    /** Alvo da fada: o último que o elfo bateu / que bateu nele (8 s); sem ele, o hostil mais próximo (12 blocos, à vista). */
    public static LivingEntity fairyTarget(ServerPlayer sp) {
        var d = sp.getPersistentData();
        if (d.hasUUID("fairy_tgt") && now(sp) - d.getLong("fairy_tgt_t") <= 160 && sp.level() instanceof ServerLevel lv
            && lv.getEntity(d.getUUID("fairy_tgt")) instanceof LivingEntity l && valid(sp, l) && l.distanceToSqr(sp) <= 18.0 * 18.0) return l;
        LivingEntity best = null; double bd = Double.MAX_VALUE;
        for (LivingEntity m : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(12.0),
                x -> x instanceof net.minecraft.world.entity.monster.Enemy && valid(sp, x) && sp.hasLineOfSight(x))) {
            double dd = m.distanceToSqr(sp); if (dd < bd) { bd = dd; best = m; }
        }
        return best;
    }
    /** Pequena magia da fada: dano baixo (config) + brilho no alvo. */
    public static void fairyBolt(ServerPlayer sp, LivingEntity t) {
        dot(sp, t, CrystalConfig.FAIRY_DAMAGE.get().floatValue());
        ServerLevel lv = (ServerLevel) sp.level();
        Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
        lv.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 5, 0.18, 0.18, 0.18, 0.02);
        lv.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0);
        lv.playSound(null, t.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, 1.9F);
    }
    private static void bless(Player p, int ticks) { TIMERS.merge("bless" + p.getUUID(), p.level().getGameTime() + ticks, Math::max); }
    public static boolean blessed(Player p) { return on("bless", p.getUUID(), p.level().getGameTime()); }
    public static void unbless(UUID id) { TIMERS.remove("bless" + id); }

    /** Flechas Astrais: 5 flechas orbitam você (15 s) e disparam sozinhas nos inimigos. Mirando num ser (até 48 blocos), o X escolhe o alvo; sem mira, renova as 5. */
    private static void astralArrows(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        LivingEntity aimed = aimFar(sp, etherealms.races.entity.AstralArrowEntity.MARK_RANGE);
        var orbiting = lv.getEntities(etherealms.races.entity.ModEntities.ASTRAL_ARROW.get(), a -> a.owner() == sp && !a.launched());
        if (aimed == null) sp.getPersistentData().remove("astral_mark");
        else {
            sp.getPersistentData().putUUID("astral_mark", aimed.getUUID());
            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.skill.astral_arrows.mark", aimed.getDisplayName()), true);
            lv.sendParticles(sp, etherealms.races.entity.ModParticles.ASTRAL_LEAF.get(), true, aimed.getX(), aimed.getY() + aimed.getBbHeight() + 0.4, aimed.getZ(), 5, 0.3, 0.15, 0.3, 0);
            if (!orbiting.isEmpty()) return;                                  // só troca o alvo
        }
        for (var old : orbiting) old.discard();
        for (int i = 0; i < etherealms.races.entity.AstralArrowEntity.COUNT; i++) {
            var a = new etherealms.races.entity.AstralArrowEntity(etherealms.races.entity.ModEntities.ASTRAL_ARROW.get(), lv);
            a.start(sp, i); lv.addFreshEntity(a);
        }
        sp.getPersistentData().putLong("astral_next", now(sp) + 20);
        sfx(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 0.8F);
    }
    private static LivingEntity aimFar(ServerPlayer sp, double r) {
        Vec3 from = sp.getEyePosition(), to = from.add(sp.getLookAngle().scale(r));
        to = sp.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getLocation();   // não atravessa parede
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(sp.level(), sp, from, to, new AABB(from, to).inflate(1.0),
            x -> x instanceof LivingEntity l && valid(sp, l), 0.5F);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }
    /** 4 de dano até 12 blocos; cai até 50% em 48. Harmonia Silvestre (floresta): +20%. */
    public static void astralHit(ServerPlayer sp, LivingEntity e) {
        double near = etherealms.races.entity.AstralArrowEntity.RANGE, far = etherealms.races.entity.AstralArrowEntity.MARK_RANGE;
        double k = Math.max(0, Math.min(1, (sp.distanceTo(e) - near) / (far - near)));
        float dmg = (float) (4.0 * (1.0 - 0.5 * k));
        if (sp.getPersistentData().getBoolean("nym_natural")) dmg *= 1.2F;
        if (blessed(sp)) dmg *= 1F + CrystalConfig.BLESS_ARROW_BONUS.get().floatValue();
        dot(sp, e, dmg);
    }

    // ===================================================== HUMANO =====================================================
    /** Golpe Heróico: avanço + golpe + segundo golpe 0,4 s depois. Finalizador (alvo <35%): +6. Coragem (você <50%): +30% e cura 3. */
    private static boolean heroicStrike(ServerPlayer sp) {
        LivingEntity t = aim(sp, 4.5); if (t == null) return false;
        boolean brave = sp.getHealth() <= sp.getMaxHealth() * 0.5F, finisher = t.getHealth() <= t.getMaxHealth() * 0.35F;
        float d = 8F + (finisher ? 6F : 0F); if (brave) d *= 1.3F;
        dash(sp, 0.55); hit(sp, t, d); shove(sp, t, 0.6);
        if (brave) { sp.heal(3F); puff(sp, ParticleTypes.HEART, 4); }
        burst(sp, finisher ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT, t.position().add(0, t.getBbHeight() * 0.6, 0), 14, 0.3, 0.2);
        later(8, () -> {
            if (!live(sp) || !t.isAlive() || sp.distanceTo(t) > 6F) return;
            hit(sp, t, 5F); shove(sp, t, 0.4); burst(sp, ParticleTypes.SWEEP_ATTACK, t.position().add(0, t.getBbHeight() * 0.6, 0), 2, 0.2, 0);
        });
        return true;
    }
    /** Segundo Fôlego: tira efeitos negativos, cura de 2 a 6 corações (quanto mais ferido, mais), Absorção e Velocidade II por 5 s. */
    private static void secondWind(ServerPlayer sp) {
        int bad = cleanse(sp);
        float missing = 1F - sp.getHealth() / sp.getMaxHealth();
        sp.heal(4F + 8F * missing);
        effect(sp, MobEffects.ABSORPTION, 100, 0); effect(sp, MobEffects.MOVEMENT_SPEED, 100, 1);
        puff(sp, ParticleTypes.HEART, 5 + bad * 2); burst(sp, ParticleTypes.END_ROD, sp.position().add(0, 1, 0), 14, 0.4, 0.1);
    }

    // ===================================================== KITSUNE =====================================================
    /** Fogo-Fátuo: 3 chamas espirituais teleguiadas (uma a cada 0,25 s) nos inimigos mais próximos; alvo já em chamas sofre +50%. */
    private static boolean foxfire(ServerPlayer sp) {
        List<LivingEntity> c = new ArrayList<>(near(sp, 13)); if (c.isEmpty()) return false;
        c.sort(java.util.Comparator.comparingDouble((LivingEntity e) -> gapH(sp, e)));
        for (int i = 0; i < 3; i++) {
            final LivingEntity t = c.get(i % c.size());
            later(1 + i * 5, () -> {
                if (!live(sp) || !t.isAlive()) return;
                hit(sp, t, 3F + (t.isOnFire() ? 1.5F : 0F)); t.setRemainingFireTicks(80);
                beamTo(sp, t.getBoundingBox().getCenter(), ParticleTypes.FLAME);
                burst(sp, ParticleTypes.SOUL_FIRE_FLAME, t.position().add(0, t.getBbHeight() * 0.5, 0), 10, 0.3, 0.05);
                sfx(sp, SoundEvents.FIRECHARGE_USE, 0.6F, 1.4F);
            });
        }
        return true;
    }

    // ===================================================== FADA =====================================================
    /** Pó de Fada: nuvem 4 blocos à frente por 4 s. Explode (dano + brilho nos inimigos) e continua ferindo, enfraquecendo e atrasando. */
    private static void pixieDust(ServerPlayer sp) {
        final Vec3 c = sp.position().add(fwd(sp).scale(4)); final double R = 4.5;
        for (LivingEntity e : around(sp, c, R)) { dot(sp, e, 3F); effect(e, MobEffects.GLOWING, 120, 0); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1); }
        PacketDistributor.sendToPlayersNear((ServerLevel) sp.level(), null, c.x, c.y, c.z, 64, new etherealms.races.network.CloudPacket(c.x, c.y, c.z, (float) R, 85));   // nuvem de verdade
        sfx(sp, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.7F, 0.7F); sfx(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 1.6F);
        repeatLatest(sp,"pixieDust",15, 15, 5, i -> {
            if (!live(sp)) return;
            for (LivingEntity e : around(sp, c, R)) { dot(sp, e, 1.5F); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1); effect(e, MobEffects.WEAKNESS, 40, 0); }
            ring(sp, c, R, ParticleTypes.END_ROD, 24); burst(sp, ParticleTypes.GLOW, c.add(0, 1, 0), 12, R * 0.4, 0.02);
        });
    }
    /** Voo Ágil: salto + 5 batidas de asa que levam para a frente (agache para pousar). Você: Velocidade/Pulo; aliados por perto: queda suave. */
    private static void flutter(ServerPlayer sp) {
        lift(sp, 0.85); effect(sp, MobEffects.SLOW_FALLING, 200, 0); effect(sp, MobEffects.JUMP, 120, 1); effect(sp, MobEffects.MOVEMENT_SPEED, 120, 1);
        for (Player p : allies(sp, 4)) if (p != sp) { effect(p, MobEffects.SLOW_FALLING, 160, 0); effect(p, MobEffects.JUMP, 100, 1); }
        repeatLatest(sp,"flutter",8, 8, 5, i -> {
            if (!live(sp) || sp.onGround() || sp.isShiftKeyDown()) return;
            Vec3 f = fwd(sp);
            sp.setDeltaMovement(f.x * 0.45, 0.42, f.z * 0.45); sp.hurtMarked = true;
            burst(sp, ParticleTypes.END_ROD, sp.position().add(0, 0.8, 0), 10, 0.35, 0.05);
        });
    }

    // ===================================================== ORC =====================================================
    /** Golpe Brutal: arco largo na frente (+1,5 de dano por inimigo extra, até +4,5; cada inimigo te cura 0,75 coração) e meia-volta em 360° 0,35 s depois. */
    private static void cleave(ServerPlayer sp) {
        List<LivingEntity> front = cone(sp, 4, 0.3);
        float bonus = Math.min(4.5F, 1.5F * Math.max(0, front.size() - 1)), heal = 0F;
        for (LivingEntity e : front) { hit(sp, e, 8F + bonus); shove(sp, e, 0.5); heal += 1.5F; }
        if (heal > 0F) sp.heal(Math.min(heal, 6F));
        puff(sp, ParticleTypes.SWEEP_ATTACK, 4);
        later(7, () -> {
            if (!live(sp)) return;
            for (LivingEntity e : near(sp, 3.5)) { hit(sp, e, 5F); shove(sp, e, 0.7); }
            ring(sp, sp.position(), 3.0, ParticleTypes.SWEEP_ATTACK, 8); sfx(sp, SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 0.7F);
        });
    }
    // Postura Inabalável: 14 ticks de preparação, 160 ticks de proteção.
    public static boolean orcStance(Player p) { return on("orc_stance", p.getUUID(), p.level().getGameTime()); }
    private static void warCry(ServerPlayer sp) {
        setT("orc_prepare", sp.getUUID(), 14, now(sp));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.ModNetwork.OrcFx(sp.getId(), 0));
        sfx(sp, SoundEvents.RAVAGER_ROAR, 0.65F, 0.65F);
        later(14, () -> {
            if (!live(sp) || !"orc".equals(ModData.race(sp))) return;
            setT("orc_stance", sp.getUUID(), 160, now(sp));
            ServerLevel lv = (ServerLevel) sp.level();
            Vec3 center = sp.position();
            sfx(sp, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.65F);
            sfx(sp, SoundEvents.ANVIL_LAND, 0.55F, 0.75F);
            var ground = lv.getBlockState(sp.blockPosition().below());
            if (!ground.isAir()) lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), center.x, center.y + .12, center.z, 60, .8, .15, .8, .35);
            lv.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + .2, center.z, 1, 0, 0, 0, 0);
            sfx(sp, SoundEvents.WARDEN_SONIC_BOOM, 0.5F, 0.55F); sfx(sp, SoundEvents.DRAGON_FIREBALL_EXPLODE, 0.6F, 0.5F);
            final java.util.Set<LivingEntity> shocked = new java.util.HashSet<>();
            repeat(1, 1, 8, i -> {                                                  // ONDA DE CHOQUE: anel de terra que corre pelo chão
                if (!live(sp) || sp.level() != lv) return;
                double rad = 1.0 + i * 0.85, prev = rad - 0.85;
                int n = (int) (rad * 9);
                for (int k = 0; k < n; k++) {
                    double a = k * Math.PI * 2 / n, x = center.x + Math.cos(a) * rad, z = center.z + Math.sin(a) * rad;
                    var bp = net.minecraft.core.BlockPos.containing(x, center.y - 0.5, z);
                    for (int d = 0; d < 3 && lv.getBlockState(bp).isAir(); d++) bp = bp.below();          // segue o chão
                    var st = lv.getBlockState(bp); if (st.isAir()) continue;
                    double y = bp.getY() + 1.05;
                    lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), x, y, z, 3, .15, .05, .15, .3);
                    if (k % 2 == 0) lv.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, Math.cos(a) * .25, .05, Math.sin(a) * .25, 1);
                    if (k % 5 == 0) lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), x, y, z, 0, Math.cos(a) * .2, .9, Math.sin(a) * .2, 1);   // torrões voando
                }
                if (i % 2 == 0) lv.playSound(null, center.x, center.y, center.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1F, 0.5F);
                for (LivingEntity e : around(sp, center, rad + 0.6)) {
                    if (e == sp || shocked.contains(e)) continue;
                    double dist = Math.sqrt(e.distanceToSqr(center.x, e.getY(), center.z));
                    if (dist < prev - 0.6 || Math.abs(e.getY() - center.y) > 2.5) continue;
                    shocked.add(e);
                    hit(sp, e, (float) Math.max(3, 8 - i * 0.6));
                    Vec3 out = e.position().subtract(center).multiply(1, 0, 1); out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
                    double k2 = etherealms.races.race.traits.Traits.pushScale(e);
                    e.setDeltaMovement(out.x * 0.9 * k2, 0.55 * Math.max(0.3, k2), out.z * 0.9 * k2); e.hurtMarked = true;
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
                }
            });
            repeat(5, 5, 31, i -> {
                if (!live(sp) || !orcStance(sp)) return;
                Vec3 side = fwd(sp).yRot((float)Math.PI / 2).scale(.43);
                for (int sign : new int[]{-1,1}) burst(sp, ParticleTypes.CRIT, sp.position().add(side.scale(sign)).add(0,1.15,0), 2, .09, .025);
            });
            later(160, () -> { if (live(sp)) { burst(sp, ParticleTypes.CLOUD, sp.position().add(0,.2,0), 10,.35,.03); sfx(sp, SoundEvents.STONE_BREAK,.6F,.7F); } });
        });
    }

    // ===================================================== FELINO (só o Olhos Noturnos; o pounce não mudou) =====================================================
    /** Olhos Noturnos (parte nova): Velocidade I 8 s, Força I 8 s se estiver no escuro, e tudo num raio de 22 blocos brilha por 8 s (atravessa paredes). */
    private static void predatorSense(ServerPlayer sp) {
        effect(sp, MobEffects.MOVEMENT_SPEED, 160, 0);
        if (sp.level().getMaxLocalRawBrightness(sp.blockPosition()) < 8) effect(sp, MobEffects.DAMAGE_BOOST, 160, 0);
        for (LivingEntity e : wide(sp, 22)) effect(e, MobEffects.GLOWING, 160, 0);
    }

    // ===================================================== SLIME =====================================================
    /** Gosma: gruda no alvo (dano + lentidão); ~1 s depois se divide e explode em gotículas (dano, lentidão, lança para cima) e você reabsorve vida. */
    private static boolean gooSplit(ServerPlayer sp) {
        LivingEntity t = aim(sp, 11); if (t == null) return false;
        hit(sp, t, 4F); effect(t, MobEffects.MOVEMENT_SLOWDOWN, 70, 2); beamTo(sp, t.getBoundingBox().getCenter(), ParticleTypes.ITEM_SLIME);
        later(22, () -> {
            if (!live(sp)) return;
            Vec3 c = t.position(); float heal = 0F;
            for (LivingEntity e : around(sp, c, 3.2)) {
                dot(sp, e, 3F); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1); e.push(0, 0.45, 0); e.hurtMarked = true; heal += 1.5F;
            }
            if (heal > 0F) sp.heal(Math.min(heal, 4.5F));
            burst(sp, ParticleTypes.ITEM_SLIME, c.add(0, 0.8, 0), 40, 0.8, 0.15); ring(sp, c, 3.0, ParticleTypes.ITEM_SLIME, 24);
            sfx(sp, SoundEvents.SLIME_SQUISH, 1F, 0.8F);
        });
        return true;
    }
    /** Quicar: até 3 quicadas seguidas (cada uma mais baixa), sem dano de queda; cada pouso solta uma onda de gosma que fere, empurra e atrasa. */
    private static void bounce(ServerPlayer sp) {
        launch(sp, 1.1); puff(sp, ParticleTypes.ITEM_SLIME, 15); sfx(sp, SoundEvents.SLIME_JUMP, 1F, 0.9F);
        final int[] n = {0}, last = {0};
        actionLoop(sp,"bounce",1, i -> {
            if (!live(sp) || i > 140) return false;
            sp.fallDistance = 0F;                                                                                  // sem dano de queda
            if (i - last[0] < 6 || !sp.onGround()) return true;                                                    // recém-lançado: o servidor ainda vê o chão
            n[0]++; last[0] = i;
            for (LivingEntity e : near(sp, 3.5)) { hit(sp, e, 2.5F + n[0]); shove(sp, e, 0.8); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1); }
            ring(sp, sp.position(), 3.0, ParticleTypes.ITEM_SLIME, 24); sfx(sp, SoundEvents.SLIME_SQUISH, 1F, 1F);
            if (n[0] >= 3) return false;
            launch(sp, 1.0 - 0.2 * n[0]); return true;
        });
    }

    // ===================================================== UNICÓRNIO =====================================================
    /** Investida do Chifre: corre de cabeça baixa por 0,7 s com Resistência II; quem atravessar leva dano e é jogado para o alto (+4 se correu 5+ blocos). Para na parede. */
    private static void hornCharge(ServerPlayer sp) {
        effect(sp, MobEffects.DAMAGE_RESISTANCE, 20, 1); sfx(sp, SoundEvents.HORSE_GALLOP, 1F, 0.8F);
        final java.util.Set<Integer> done = new java.util.HashSet<>(); final Vec3 start = sp.position(); final double[] vy = {0.0};
        actionLoop(sp,"horn_charge",1, i -> {
            if (!live(sp) || i >= 14) return false;
            Vec3 d = Vec3.directionFromRotation(0F, sp.getYRot());
            vy[0] = sp.onGround() ? 0.0 : Math.max(-1.5, (vy[0] - 0.08) * 0.98);                                  // no ar, cai normalmente
            sp.setDeltaMovement(d.x * 1.0, vy[0], d.z * 1.0); sp.hurtMarked = true;
            float bonus = start.distanceTo(sp.position()) >= 5.0 ? 4F : 0F;
            for (LivingEntity e : around(sp, sp.position().add(d.scale(1.2)), 1.6)) {
                if (!done.add(e.getId())) continue;
                hit(sp, e, 6F + bonus); e.push(d.x * 1.1, 0.55, d.z * 1.1); e.hurtMarked = true;
                burst(sp, ParticleTypes.CRIT, e.position().add(0, e.getBbHeight() * 0.6, 0), 12, 0.3, 0.2);
            }
            burst(sp, ParticleTypes.END_ROD, sp.position().add(0, 1, 0), 3, 0.3, 0.02);
            return !(i > 2 && sp.horizontalCollision);
        });
    }
    /** Luz Curativa: cura 2,5 corações de aliados em 9 blocos (você incluso), tira efeitos negativos, dá Regeneração; o mais ferido recebe o dobro. */
    private static void healingLight(ServerPlayer sp) {
        List<Player> al = allies(sp, 9); Player worst = null;
        for (Player p : al) if (worst == null || p.getHealth() / p.getMaxHealth() < worst.getHealth() / worst.getMaxHealth()) worst = p;
        for (Player p : al) {
            cleanse(p); p.heal(5F); effect(p, MobEffects.REGENERATION, 80, 0);
            if (p != sp) beamTo(sp, p.getBoundingBox().getCenter(), ParticleTypes.END_ROD);
            burst(sp, ParticleTypes.HEART, p.position().add(0, 1.2, 0), 4, 0.3, 0.02);
        }
        if (worst != null) worst.heal(5F);
        ring(sp, sp.position(), 2.0, ParticleTypes.END_ROD, 20);
    }

    // ===================================================== CELESTIAL =====================================================
    /** Radiância: 3 pulsos de luz em ondas crescentes (4,5 / 6 / 7,5 blocos). Mortos-vivos: dano em dobro e pegam fogo. Outros: brilham; o 3º pulso cega e empurra. */
    private static void radiance(ServerPlayer sp) {
        final double[] rad = {4.5, 6.0, 7.5}; final float[] dmg = {3F, 3F, 6F};
        repeatLatest(sp,"radiance",0, 8, 3, i -> {
            if (!live(sp)) return;
            for (LivingEntity e : near(sp, rad[i])) {
                if (e instanceof Player) continue;
                boolean undead = e.getType().is(EntityTypeTags.UNDEAD);
                dot(sp, e, undead ? dmg[i] * 2F : dmg[i]); effect(e, MobEffects.GLOWING, 160, 0);
                if (undead) e.setRemainingFireTicks(100);
                if (i == 2) { effect(e, MobEffects.BLINDNESS, 60, 0); shove(sp, e, 0.9); }
            }
            ring(sp, sp.position(), rad[i], ParticleTypes.END_ROD, 40); burst(sp, ParticleTypes.END_ROD, sp.position().add(0, 1, 0), 20, rad[i] * 0.3, 0.1);
            sfx(sp, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, 0.8F + i * 0.3F);
        });
    }
    /** Ascensão: você e quem está a 4 blocos sobem aos céus (Levitação) e descem suave com Regeneração; ao pousar, uma onda sagrada fere e empurra. */
    private static void ascend(ServerPlayer sp) {
        for (Player p : allies(sp, 4)) { effect(p, MobEffects.LEVITATION, 40, 3); effect(p, MobEffects.SLOW_FALLING, 240, 0); effect(p, MobEffects.REGENERATION, 100, 0); }
        puff(sp, ParticleTypes.END_ROD, 25); ring(sp, sp.position(), 2.0, ParticleTypes.END_ROD, 20);
        actionLoop(sp,"ascend",2, i -> {
            if (!live(sp) || i > 120) return false;
            if (i < 20 || !sp.onGround()) return true;
            for (LivingEntity e : near(sp, 4.5)) { if (e instanceof Player) continue; hit(sp, e, e.getType().is(EntityTypeTags.UNDEAD) ? 8F : 4F); shove(sp, e, 0.9); }
            ring(sp, sp.position(), 4.0, ParticleTypes.END_ROD, 36); sfx(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 0.6F);
            return false;
        });
    }

    // ===================================================== VAMPIRO =====================================================
    /** Drenar Sangue: 3 sucções (a cada 0,3 s, alcance 9) que enfraquecem o alvo; cada uma cura 80% do dano (+2 de dano se o alvo <50%); sobra vira Absorção. */
    private static boolean bloodDrain(ServerPlayer sp) {
        LivingEntity t = aim(sp, 7); if (t == null) return false;
        effect(t, MobEffects.WEAKNESS, 80, 0);
        for (int k = 0; k < 3; k++) later(1 + k * 6, () -> {
            if (!live(sp) || !t.isAlive() || sp.distanceTo(t) > 9F) return;
            float d = 3F + (t.getHealth() <= t.getMaxHealth() * 0.5F ? 2F : 0F);
            hit(sp, t, d); healOver(sp, d * 0.8F);
            beamTo(sp, t.getBoundingBox().getCenter(), ParticleTypes.DAMAGE_INDICATOR);
            burst(sp, ParticleTypes.HEART, sp.position().add(0, 1.4, 0), 2, 0.3, 0.02);
        });
        return true;
    }
    /** Forma de Morcego: 6 s invisível, muito rápido, queda suave e visão noturna; monstros perdem o alvo; cada golpe seu rouba um pouco de vida. */
    private static void batForm(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        effect(sp, MobEffects.INVISIBILITY, 120, 0); effect(sp, MobEffects.MOVEMENT_SPEED, 120, 2); effect(sp, MobEffects.SLOW_FALLING, 120, 0); effect(sp, MobEffects.NIGHT_VISION, 140, 0);
        setT("bat", sp.getUUID(), 120, now(sp));
        for (Mob m : lv.getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(14), mm -> mm.getTarget() == sp)) m.setTarget(null);
        burst(sp, ParticleTypes.LARGE_SMOKE, sp.position().add(0, 1, 0), 30, 0.5, 0.1);
        repeatLatest(sp,"batForm",0, 6, 20, i -> { if (live(sp)) burst(sp, ParticleTypes.SMOKE, sp.position().add(0, 1, 0), 4, 0.3, 0.02); });
    }

    // ===================================================== TRITÃO =====================================================
    /** Maré: onda que avança 12 blocos em 0,4 s varrendo tudo: dano (+2 na água/chuva), apaga fogo, empurra para a frente e atrasa. */
    private static void tidalWave(ServerPlayer sp) {
        final Vec3 f = fwd(sp), origin = sp.position(); final java.util.Set<Integer> done = new java.util.HashSet<>();
        final boolean wet = sp.isInWaterOrRain(); ServerLevel lv = (ServerLevel) sp.level();
        sfx(sp, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1F, 0.8F);
        actionLoop(sp,"tidal_wave",1, i -> {
            if (!live(sp) || i >= 8) return false;
            Vec3 c = origin.add(f.scale(1.8 + i * 1.5));
            for (LivingEntity e : around(sp, c, 2.4)) {
                if (!done.add(e.getId())) continue;
                hit(sp, e, 5F + (wet || e.isInWaterOrRain() ? 2F : 0F)); e.clearFire();
                effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1); e.push(f.x * 1.1, 0.35, f.z * 1.1); e.hurtMarked = true;
            }
            for (int k = -3; k <= 3; k++) { Vec3 p = c.add(-f.z * k * 0.7, 0.4, f.x * k * 0.7); lv.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 6, 0.2, 0.4, 0.2, 0.1); lv.sendParticles(ParticleTypes.BUBBLE_POP, p.x, p.y + 0.3, p.z, 2, 0.2, 0.3, 0.2, 0.02); }
            return true;
        });
    }
    /** Fôlego Aquático: 1 min de respiração, Graça do Golfinho e Poder do Condutor; as guelras ficam úmidas (não secam em terra por 45 s); aliados ganham respiração; na água você se cura. */
    private static void aquaBreath(ServerPlayer sp) {
        sp.setAirSupply(sp.getMaxAirSupply()); setT("aqua", sp.getUUID(), 900, now(sp));
        effect(sp, MobEffects.WATER_BREATHING, 1200, 0); effect(sp, MobEffects.DOLPHINS_GRACE, 1200, 0); effect(sp, MobEffects.CONDUIT_POWER, 1200, 0);
        for (Player p : allies(sp, 6)) if (p != sp) { effect(p, MobEffects.WATER_BREATHING, 800, 0); p.setAirSupply(p.getMaxAirSupply()); }
        puff(sp, ParticleTypes.BUBBLE, 25); ring(sp, sp.position(), 2.5, ParticleTypes.BUBBLE_POP, 20);
        repeatLatest(sp,"aquaBreath",20, 20, 6, i -> { if (live(sp) && sp.isInWaterOrRain()) { sp.heal(1F); burst(sp, ParticleTypes.BUBBLE, sp.position().add(0, 1, 0), 6, 0.4, 0.02); } });
    }

    // ===================================================== NAGÁ =====================================================
    /** Z da Nagá. A colisão vanilla limita o avanço. A mordida exige contato após o impulso. */
    private static boolean venomBite(ServerPlayer sp) {
        if (!sp.onGround() || sp.isPassenger() || sp.isSwimming()) return false;
        LivingEntity t = cone(sp, 3.25, .8).stream()
            .filter(e -> sp.hasLineOfSight(e) && biteHeight(sp, e))
            .min(java.util.Comparator.comparingDouble(e -> gapH(sp, e))).orElse(null);
        if (t == null) return false;
        var level = sp.level();
        Vec3 start = sp.position();
        Vec3 dir = t.position().subtract(start).multiply(1, 0, 1).normalize();
        if (dir.lengthSqr() < .01) return false;
        venomFx(sp,sp,NagaBitePacket.CHARGE);
        later(4, () -> {
            if (!biteReady(sp, level) || !sp.onGround() || sp.distanceToSqr(start) > 4
                || t.level()!=level || !valid(sp,t) || !sp.hasLineOfSight(t)) return;
            if (t.position().subtract(sp.position()).dot(dir) <= 0) return;
            double speed = Math.clamp((gapH(sp,t)-.36)*.51, 0, 1.48);
            biteImpulse(sp, dir.scale(speed));
            venomFx(sp,sp,NagaBitePacket.DRIVE);
            later(4, () -> {
                if (!biteReady(sp, level) || sp.distanceToSqr(start)>36) return;
                if (t.level()==level && valid(sp,t) && biteHeight(sp,t) && gapH(sp,t)<=.92
                    && t.position().subtract(sp.position()).dot(dir)>0 && sp.hasLineOfSight(t)) {
                    biteHit(sp,t);
                }
                if (sp.onGround()) {
                    biteImpulse(sp,dir.scale(-.74));
                    later(8, () -> {
                        if (biteReady(sp,level) && sp.onGround())
                            venomFx(sp,sp,NagaBitePacket.LAND);
                    });
                }
            });
        });
        return true;
    }

    private static boolean biteReady(ServerPlayer sp, net.minecraft.world.level.Level level) {
        return sp.level()==level && sp.isAlive() && !sp.isRemoved() && !sp.isSpectator()
            && !sp.isPassenger() && !sp.isFallFlying() && !sp.isSwimming() && "naga".equals(ModData.race(sp));
    }

    private static boolean biteHeight(ServerPlayer sp, LivingEntity t) {
        return t.getBoundingBox().maxY >= sp.getY()+.25 && t.getY() <= sp.getEyeY()+.25;
    }

    private static void biteImpulse(ServerPlayer sp, Vec3 v) {
        sp.setDeltaMovement(v.x, sp.getDeltaMovement().y, v.z);
        sp.hurtMarked = true;
    }

    private static void venomFx(ServerPlayer sp, LivingEntity anchor, int phase) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,new NagaBitePacket(anchor.getId(),phase));
    }

    private static void biteHit(ServerPlayer sp, LivingEntity t) {
        boolean reactive = t.hasEffect(MobEffects.POISON);
        hit(sp, t, reactive ? 7F : 3F); effect(t, MobEffects.POISON, 120, reactive ? 2 : 1); effect(t, MobEffects.WEAKNESS, 100, 0);
        for (LivingEntity e : around(sp, t.position(), 3.0)) if (e != t && t.hasLineOfSight(e)) { effect(e, MobEffects.POISON, 80, 0); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 0); }
        // Lado local da mordida, fixo mesmo se o atacante ou a vítima girar depois.
        Vec3 from=sp.position().subtract(t.position());
        Vec3 front=Vec3.directionFromRotation(0,t.yBodyRot);
        double forward=from.dot(front),left=from.x*front.z-from.z*front.x;
        int face=Math.abs(forward)>=Math.abs(left)
            ? (forward>=0 ? NagaBitePacket.FANG : NagaBitePacket.FANG_BACK)
            : (left>=0 ? NagaBitePacket.FANG_LEFT : NagaBitePacket.FANG_RIGHT);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(t,new NagaBitePacket(t.getId(),face));
    }
    /** Pele Serpentina: troca de pele (tira efeitos negativos) e se enrola por 6 s: Resistência II e Regeneração II; inimigos colados são esmagados (dano + lentidão); quem te bater de perto é envenenado. */
    private static void coil(ServerPlayer sp) {
        cleanse(sp);
        effect(sp, MobEffects.DAMAGE_RESISTANCE, 120, 1); effect(sp, MobEffects.REGENERATION, 120, 1);
        setT("coil", sp.getUUID(), 120, now(sp));
        for (LivingEntity e : near(sp, 3.2)) { effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 3); effect(e, MobEffects.WEAKNESS, 60, 0); }
        puff(sp, ParticleTypes.ITEM_SLIME, 12);
        repeatLatest(sp,"coil",10, 20, 3, i -> {
            if (!live(sp)) return;
            for (LivingEntity e : near(sp, 3.2)) dot(sp, e, 2F);
            ring(sp, sp.position(), 2.5, ParticleTypes.ITEM_SLIME, 20);
        });
    }

    // ===================================================== SÁTIRO =====================================================
    /** Chifrada: avança (mais forte correndo) e atordoa o alvo (enjoo + lentidão); se ele bater numa parede ao ser jogado, leva +4 e fica preso. */
    private static void headbutt(ServerPlayer sp) {
        boolean run = sp.isSprinting();
        var level = sp.level();
        setT("ram",sp.getUUID(),17,now(sp));
        ramCue(sp,false);
        later(2, () -> {
            if (!ramValid(sp,level)) return;
            Vec3 forward=Vec3.directionFromRotation(0F,sp.getYRot());
            double speed=run ? 1.35 : 1.0;
            PeakLeap.dust(sp,5);
            var box=sp.getBoundingBox();
            double up=sp.onGround() ? .32 : Math.max(.1,sp.getDeltaMovement().y);
            Vec3 launch=forward.scale(speed).add(0,up,0);
            var first=RamSweep.first(sp,box,launch,forward);
            if (first!=null && first.fraction()*speed<=RamSweep.TOUCH) {
                ramStop(sp,first,run,forward,speed);
                return;
            }
            // Um alvo móvel pode sair da trajetória antes do primeiro passo.
            if (first!=null && first.target()==null) launch=launch.scale(first.fraction());
            PacketDistributor.sendToPlayer(sp,new etherealms.races.network.SatyrDashPacket(sp.getId(),2));
            sp.setDeltaMovement(launch);
            sp.hurtMarked=true;
            loop(1,new java.util.function.IntPredicate() {
                net.minecraft.world.phys.AABB previous=box;
                double travel=0, velocity=speed;
                @Override public boolean test(int tick) {
                    if (!ramValid(sp,level) || sp.isPassenger()) return false;
                    var current=sp.getBoundingBox();
                    Vec3 delta=new Vec3(current.minX-previous.minX,current.minY-previous.minY,current.minZ-previous.minZ);
                    double length=delta.horizontalDistance();
                    if (length>RamSweep.RANGE+1 || Math.abs(delta.y)>3) return false;
                    if (delta.dot(forward)<-.08) return false;
                    double remaining=RamSweep.RANGE-travel;
                    Vec3 step=length>remaining ? delta.scale(remaining/length) : delta;
                    var contact=RamSweep.first(sp,previous,step,forward);
                    // Confirmar somente o contato, inclusive quando o cliente parou na face do bloco.
                    if (contact==null && length<=remaining)
                        contact=RamSweep.first(sp,current,forward.scale(RamSweep.TOUCH),forward);
                    if (contact!=null) {
                        ramStop(sp,contact,run,forward,velocity);
                        return false;
                    }
                    travel+=length;
                    if (length>.08) velocity=Math.min(speed,length);
                    previous=current;
                    // Fim livre: deixar a gravidade e o atrito vanilla dissiparem o impulso.
                    return travel<RamSweep.RANGE && tick<10;
                }
            });
            later(9, () -> { if (ramValid(sp,level) && sp.onGround()) PeakLeap.dust(sp,4); });
        });
    }

    private static void ramStop(ServerPlayer sp, RamSweep.Contact contact, boolean run, Vec3 forward, double speed) {
        double strength=Math.clamp(speed,.25,1.35);
        double recoil=(contact.target()==null ? .19 : .15)*strength;
        // Substituir toda a velocidade horizontal. O impulso não se soma ao avanço restante.
        sp.setDeltaMovement(-forward.x*recoil,Math.min(0,sp.getDeltaMovement().y),-forward.z*recoil);
        sp.hurtMarked=true;
        ramCue(sp,true);
        PeakLeap.dust(sp,5);
        if (contact.target()!=null) ramImpact(sp,contact.target(),run,forward,strength);
        else {
            Vec3 pos=sp.position().add(forward.scale(.72)).add(0,1.15,0);
            burst(sp,ParticleTypes.CRIT,pos,3,.12,.04);
            sfx(sp,SoundEvents.STONE_HIT,.45F,.78F);
        }
    }

    private static boolean ramValid(ServerPlayer sp, net.minecraft.world.level.Level level) {
        return live(sp) && sp.level()==level && !sp.isSpectator() && "satyr".equals(ModData.race(sp))
                && on("ram",sp.getUUID(),now(sp));
    }

    private static void ramCue(ServerPlayer sp, boolean impact) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.SatyrDashPacket(sp.getId(),impact ? 1 : 0));
    }

    private static void ramImpact(ServerPlayer sp, LivingEntity t, boolean run, Vec3 forward, double speed) {
        hit(sp, t, 6F + (run ? 3F : 0F));
        double force = etherealms.races.race.traits.Traits.pushScale(t);
        double push=(.8+.8*speed)*force;
        t.push(forward.x*push,(.23+.15*speed)*Math.min(1,force),forward.z*push);
        t.hurtMarked = true;
        effect(t, MobEffects.CONFUSION, 60, 0); effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 3);
        burst(sp, ParticleTypes.CRIT, t.position().add(0, t.getBbHeight() * 0.6, 0), 5, .17, .09);
        final boolean[] slammed = {false};
        loop(2, i -> {
            if (i >= 5 || !t.isAlive() || !live(sp) || t.level()!=sp.level()) return false;
            if (!slammed[0] && t.horizontalCollision) {
                slammed[0] = true; hit(sp, t, 4F); effect(t, MobEffects.MOVEMENT_SLOWDOWN, 50, 4);
                burst(sp, ParticleTypes.CRIT, t.position().add(0, t.getBbHeight() * 0.5, 0), 4, .15, .06); sfx(sp, SoundEvents.ANVIL_LAND, 0.6F, 1.4F);
                return false;
            }
            return true;
        });
    }
    /** Flauta de Pã: melodia de 5 s. A cada segundo, aliados (10 blocos) se curam e ganham Velocidade; inimigos (9 blocos) ficam lentos e perdem o alvo. Acorde final: aliados ganham Pulo e Pressa; inimigos são empurrados e feridos. */
    private static void panFlute(ServerPlayer sp) {
        repeat(0, 20, 5, i -> {
            if (!live(sp)) return;
            List<Player> al = allies(sp, 10); List<LivingEntity> foes = near(sp, 9);
            for (Player p : al) { p.heal(1.5F); effect(p, MobEffects.MOVEMENT_SPEED, 60, 0); }
            for (LivingEntity e : foes) { effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1); if (e instanceof Mob m && e instanceof Enemy) m.setTarget(null); }
            if (i == 4) {
                for (Player p : al) { effect(p, MobEffects.JUMP, 200, 1); effect(p, MobEffects.DIG_SPEED, 200, 1); }
                for (LivingEntity e : foes) { dot(sp, e, 3F); shove(sp, e, 0.9); }
                ring(sp, sp.position(), 4.0, ParticleTypes.NOTE, 24);
            }
            puff(sp, ParticleTypes.NOTE, 8); sfx(sp, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1F, 0.7F + i * 0.15F);
        });
    }

    // ===================================================== DEMÔNIO =====================================================
    /** Correntes do Inferno (Z): prende o inimigo mais próximo na mira (até HellChains.RANGE blocos). Duração, imobilização e soltura ficam em HellChains. */
    private static boolean hellChains(ServerPlayer sp) {
        LivingEntity best = null; double bd = Double.MAX_VALUE;
        for (LivingEntity e : cone(sp, HellChains.RANGE, 0.8)) {
            double d = gapH(sp, e);
            if (d < bd && HellChains.canBind(sp, e)) { bd = d; best = e; }
        }
        if (best == null || !HellChains.bind(sp, best)) return false;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.DemonFxPacket(sp.getId(), 1));   // animação corporal (só visual)
        return true;
    }
    /** Portal Profano (X do Demônio): desenha um círculo ritual à frente e dele sobe um diabrete que luta ao seu lado. Um por jogador. */
    private static final Map<UUID, UnholyPortalEntity> UNHOLY = new HashMap<>();
    /** Cancela um portal que ainda está abrindo. */
    public static boolean hasImpPortal(UUID id) {
        UnholyPortalEntity portal = UNHOLY.get(id);
        return portal != null && portal.busy();
    }
    public static void cancelImpPortal(UUID id) { UnholyPortalEntity up = UNHOLY.remove(id); if (up != null && !up.isRemoved()) up.discard(); }
    private static void unholyPortal(ServerPlayer sp) {
        ServerLevel sl = (ServerLevel) sp.level();
        Vec3 f = Vec3.directionFromRotation(0F, sp.getYRot());
        Vec3 from = sp.position().add(0, 1, 0);
        // 3 blocos à frente; se houver parede, encosta antes dela
        int chosen = ImpProgress.selected(sp);
        boolean shadow = chosen == 2;
        double clearance = shadow ? etherealms.races.network.ShadowTestPacket.LANDING : 0;
        var wall = sl.clip(new ClipContext(from, from.add(f.scale(3 + clearance)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        Vec3 at = from.add(f.scale(Math.max(0.5, wall.getLocation().distanceTo(from) - 0.4 - clearance)));
        var ground = sl.clip(new ClipContext(at, at.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double y = ground.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? sp.getY() : ground.getLocation().y;
        UnholyPortalEntity portal = ModEntities.PORTAL.get().create(sl);
        if (portal == null) return;
        portal.moveTo(at.x, y, at.z, sp.getYRot() + 180F, 0F);   // de frente para quem invocou
        portal.start(sp, shadow);
        if (chosen == 1) portal.phase(etherealms.races.entity.DemonSuccession.MANIFEST);
        sl.addFreshEntity(portal);
        UNHOLY.put(sp.getUUID(), portal);
        if (shadow || chosen == 1) return; // The synced portal drives the Shadow gesture, sound and camera.
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.DemonFxPacket(sp.getId(), 2));   // animação corporal (só visual)
        sfx(sp, SoundEvents.WITHER_SPAWN, 0.4F, 1.6F);
    }

    // ===================================================== ANÃO =====================================================
    /** Golpe de Forja: marretada que quebra a defesa (tira Resistência e Absorção do alvo), incendeia e atordoa; +4 se o alvo já queimava; fagulhas ferem quem estiver ao redor. */
    private static boolean forgeStrike(ServerPlayer sp) {
        LivingEntity t = aim(sp, 4.5); if (t == null) return false;
        boolean hot = t.isOnFire();
        t.removeEffect(MobEffects.DAMAGE_RESISTANCE); t.setAbsorptionAmount(0F);
        hit(sp, t, 8F + (hot ? 4F : 0F)); t.setRemainingFireTicks(80); effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
        for (LivingEntity e : around(sp, t.position(), 2.8)) if (e != t) { hit(sp, e, 4F); e.setRemainingFireTicks(60); }
        burst(sp, ParticleTypes.LAVA, t.position().add(0, t.getBbHeight() * 0.5, 0), 10, 0.4, 0.1);
        burst(sp, ParticleTypes.CRIT, t.position().add(0, t.getBbHeight() * 0.6, 0), 16, 0.4, 0.25);
        sfx(sp, SoundEvents.ANVIL_USE, 0.8F, 1F);
        return true;
    }
    private static final ResourceLocation STONE_KB = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "stone_skin_kb");
    /** Pele de Pedra: 8 s de Resistência II, Absorção, imunidade a empurrão e lentidão leve; quem te bater de perto leva 1,5 coração de dano de volta. */
    private static void stoneSkin(ServerPlayer sp) {
        effect(sp, MobEffects.DAMAGE_RESISTANCE, 160, 1); sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 0, true, true, true)); effect(sp, MobEffects.ABSORPTION, 160, 0);
        AttributeInstance kb = sp.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) { kb.removeModifier(STONE_KB); kb.addTransientModifier(new AttributeModifier(STONE_KB, 1.0, AttributeModifier.Operation.ADD_VALUE)); }
        setT("stone", sp.getUUID(), 160, now(sp));
        long stoneEnd=now(sp)+160;
        later(160, () -> { if (TIMERS.getOrDefault("stone"+sp.getUUID(),0L)>stoneEnd) return; AttributeInstance a = sp.getAttribute(Attributes.KNOCKBACK_RESISTANCE); if (a != null) a.removeModifier(STONE_KB); });
        puff(sp, ParticleTypes.CRIT, 20); ring(sp, sp.position(), 1.5, ParticleTypes.CRIT, 16); sfx(sp, SoundEvents.STONE_PLACE, 1F, 0.6F);
    }

    // ============================== HABILIDADES DA VOTAÇÃO (dez/2026) — efeito real no lugar do antigo (ids mantidos: ícone, HUD e menu continuam ligados) ==============================
    private static final net.minecraft.core.particles.DustParticleOptions REDSTONE = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1F, 0.1F, 0.05F), 1.2F);

    /** HUMANO Z — GRANADA DE REDSTONE: arremessa uma granada (com gravidade) que explode ao bater num bloco/criatura ou em 1,5 s.
     *  Explosão ELÉTRICA (raio 4): 7 de dano no centro (cai até 3,5 na borda), empurra para longe e atrasa. NÃO quebra blocos. */
    /** GRANADA DE REDSTONE (Humano Z): voa (até 1,5 s); ao bater num bloco GRUDA nele, ao bater num bicho gruda no bicho; 1 s depois explode.
     *  Os clientes perto recebem a posição a cada tick (GrenadeFxPacket) e desenham a granada 3D (client/render/GrenadeFx), piscando no pavio. */
    private static int GRENADE_IDS = 0;
    private static final int GRENADE_FUSE = 20, GRENADE_AIR = 30;
    private static void grenadeFx(ServerLevel lv, int id, Vec3 p, int phase, float r) {
        PacketDistributor.sendToPlayersNear(lv, null, p.x, p.y, p.z, 96, new etherealms.races.network.GrenadeFxPacket(id, p.x, p.y, p.z, phase, r));
    }
    private static void redstoneGrenade(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        final int gid = ++GRENADE_IDS;
        final Vec3[] pos = {sp.getEyePosition().add(sp.getLookAngle().scale(0.6))};
        final Vec3[] vel = {sp.getLookAngle().scale(1.15).add(0, 0.18, 0).add(sp.getDeltaMovement().multiply(1, 0, 1))};
        final int[] landed = {-1};
        final LivingEntity[] stuck = {null};
        final Vec3[] off = {Vec3.ZERO};
        grenadeFx(lv, gid, pos[0], 0, 0F);
        sfx(sp, SoundEvents.SNOWBALL_THROW, 1F, 0.6F); sfx(sp, SoundEvents.TRIPWIRE_CLICK_ON, 1F, 1.6F);
        loop(1, i -> {
            if (sp.level() != lv) { grenadeFx(lv, gid, pos[0], 3, 0F); return false; }
            if (landed[0] < 0) {                                                       // voando
                Vec3 a = pos[0], b = a.add(vel[0]);
                var blockHit = lv.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
                Vec3 end = blockHit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? b : blockHit.getLocation();
                var mob = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(lv, sp, a, end, new AABB(a, end).inflate(0.4), e -> e instanceof LivingEntity l && valid(sp, l), 0.3F);
                if (mob != null && mob.getEntity() instanceof LivingEntity l) {          // grudou no bicho
                    stuck[0] = l; pos[0] = mob.getLocation(); off[0] = pos[0].subtract(l.position()); landed[0] = i;
                    lv.playSound(null, pos[0].x, pos[0].y, pos[0].z, SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.4F);
                } else if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {   // grudou no bloco
                    pos[0] = end.add(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal()).scale(0.13)); landed[0] = i;
                    lv.playSound(null, pos[0].x, pos[0].y, pos[0].z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 1.6F);
                } else if (i >= GRENADE_AIR) { grenadeBoom(sp, lv, end, gid); return false; }   // 1,5 s no ar sem bater: explode onde está
                else {
                    pos[0] = end; vel[0] = vel[0].scale(0.985).add(0, -0.055, 0);
                    if (i % 6 == 0) lv.playSound(null, end.x, end.y, end.z, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 0.5F, 2F);
                    grenadeFx(lv, gid, pos[0], 0, 0F);
                    return true;
                }
            }
            int f = i - landed[0];                                                     // pavio: 1 s parada, piscando cada vez mais rápido
            if (stuck[0] != null && stuck[0].isAlive() && stuck[0].level() == lv) pos[0] = stuck[0].position().add(off[0]);
            grenadeFx(lv, gid, pos[0], 1, f / (float) GRENADE_FUSE);
            if (f % (f < 10 ? 5 : f < 16 ? 3 : 2) == 0) lv.playSound(null, pos[0].x, pos[0].y, pos[0].z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.9F, 1.2F + f * 0.04F);
            if (f >= GRENADE_FUSE) { grenadeBoom(sp, lv, pos[0], gid); return false; }
            return true;
        });
    }
    private static void grenadeBoom(ServerPlayer sp, ServerLevel lv, Vec3 c, int gid) {
        final double R = 4.0;
        for (LivingEntity e : around(sp, c, R)) {
            double d = e.getBoundingBox().getCenter().distanceTo(c), k = Math.max(0, 1 - d / R);
            dot(sp, e, (float) (3.5 + 3.5 * k)); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 50, 1);
            Vec3 push = e.position().subtract(c).multiply(1, 0, 1); push = push.lengthSqr() < 1e-4 ? fwd(sp) : push.normalize();
            double f = (0.7 + 0.9 * k) * etherealms.races.race.traits.Traits.pushScale(e);
            e.setDeltaMovement(e.getDeltaMovement().add(push.x * f, 0.35 + 0.25 * k, push.z * f)); e.hurtMarked = true;
        }
        grenadeFx(lv, gid, c, 2, (float) R);   // explosão: Photon (clarão, faíscas, raios) + CelestialVfx.redstoneBlast (cúpula, anel, fumaça, pó)
        lv.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1F, 1.3F);
        lv.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** Mira que o cliente mandou junto do aperto (yaw, pitch): o servidor pode estar 1 tick atrasado na rotação. Só vale para o aperto seguinte. */
    private static final Map<UUID, float[]> AIM = new HashMap<>();
    public static void aim(ServerPlayer sp, float yaw, float pitch) { if (Float.isFinite(yaw) && Float.isFinite(pitch)) AIM.put(sp.getUUID(), new float[]{yaw, net.minecraft.util.Mth.clamp(pitch, -90F, 90F)}); }
    /** Direção para onde o jogador mira = o centro da tela (1ª pessoa e F5 de costas: a câmera fica na mesma reta do olhar). */
    private static Vec3 aimDir(ServerPlayer sp) {
        float[] a = AIM.remove(sp.getUUID());
        Vec3 look = sp.getLookAngle();
        if (a == null) return look;
        Vec3 d = Vec3.directionFromRotation(a[1], a[0]);
        return d.dot(look) > 0.5 ? d : look;          // proteção: mira muito diferente da do servidor = usa a do servidor
    }
    private static final Map<UUID, Integer> GRAPPLE_GEN = new HashMap<>();

    /** HUMANO X — GANCHO MECÂNICO: dispara um gancho até 24 blocos (GrappleState.RANGE) exatamente para onde a mira aponta.
     *  O gancho VOA até o ponto (GrappleState.SPEED blocos/tick), crava, e o cabo retrai PUXANDO você até lá (sem dano de queda).
     *  false = não havia superfície na mira. Agachar solta o cabo. Usar de novo troca o ponto. Visual: client/render/GrappleFx. */
    private static boolean grapplingHook(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        Vec3 eye = sp.getEyePosition();
        var hit = lv.clip(new ClipContext(eye, eye.add(aimDir(sp).scale(GrappleState.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return false;
        final UUID id = sp.getUUID();
        final int gen = GRAPPLE_GEN.merge(id, 1, Integer::sum);                     // um disparo novo cancela o anterior
        final Vec3 anchor = hit.getLocation();
        final Vec3 stand = anchor.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.6)).subtract(0, sp.getBbHeight() * 0.5, 0);   // onde o corpo para: encostado na superfície
        final int flight = Math.max(2, (int) Math.ceil(anchor.distanceTo(eye) / GrappleState.SPEED));     // ticks do gancho voando
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.GrappleFxPacket(sp.getId(), anchor.x, anchor.y, anchor.z, hit.getDirection().get3DDataValue(), flight));
        sfx(sp, SoundEvents.CROSSBOW_SHOOT, 1F, 0.8F); sfx(sp, SoundEvents.FISHING_BOBBER_THROW, 0.8F, 0.6F);
        loop(1, i -> {                                                               // i = 0 no tick seguinte ao disparo
            if (!Integer.valueOf(gen).equals(GRAPPLE_GEN.get(id))) return false;     // outro disparo assumiu
            int t = i + 1;
            if (!live(sp) || sp.level() != lv || t > flight + 50 || sp.isShiftKeyDown()) { grappleRelease(sp, id, gen); return false; }
            if (t < flight) return true;                                             // gancho ainda voando
            if (t == flight) {                                                       // cravou
                lv.playSound(null, anchor.x, anchor.y, anchor.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1F, 1.2F);
                lv.playSound(null, anchor.x, anchor.y, anchor.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7F, 1.4F);
                lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, lv.getBlockState(hit.getBlockPos())), anchor.x, anchor.y, anchor.z, 12, 0.15, 0.15, 0.15, 0.15);
                lv.sendParticles(ParticleTypes.CRIT, anchor.x, anchor.y, anchor.z, 8, 0.1, 0.1, 0.1, 0.2);
            }
            Vec3 to = stand.subtract(sp.position()); double d = to.length();
            if ((t - flight) % 5 == 0) sfx(sp, SoundEvents.CHAIN_STEP, 0.6F, 1.4F);
            sp.fallDistance = 0F;
            if (d < 1.2) { sp.setDeltaMovement(sp.getDeltaMovement().scale(0.2).add(0, 0.25, 0)); sp.hurtMarked = true; sfx(sp, SoundEvents.CHAIN_BREAK, 0.7F, 1.3F); grappleRelease(sp, id, gen); return false; }
            sp.setDeltaMovement(to.normalize().scale(Math.min(1.6, 0.6 + d * 0.15))); sp.hurtMarked = true;
            return true;
        });
        return true;
    }
    private static void grappleRelease(ServerPlayer sp, UUID id, int gen) {
        GRAPPLE_GEN.remove(id, gen);
        if (!sp.hasDisconnected()) PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.GrappleFxPacket(sp.getId(), 0, 0, 0, 0, -1));
    }

    /** FELINO Z — GARRAS CRUZADAS: passo curto à frente e DOIS cortes seguidos (direita e esquerda) em quem estiver na frente. */
    private static void crossedClaws(ServerPlayer sp) {
        java.util.List<LivingEntity> ts = pounceTargets(sp);
        dash(sp, 0.6);
        ServerLevel lv = (ServerLevel) sp.level();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new PounceFxPacket(sp.getId(), ts.stream().map(LivingEntity::getId).toList()));   // pose dos dois cortes + rasgos (já faz direita e esquerda)
        lv.playSound(null, sp.blockPosition(), SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.7F, 1.35F);
        for (int n = 0; n < 2; n++) {
            final int cut = n;
            later(2 + cut * 6, () -> {
                if (!live(sp)) return;
                sfx(sp, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, cut == 0 ? 1.3F : 1.1F);
                for (LivingEntity t : ts) {
                    if (!t.isAlive() || sp.distanceTo(t) > 5.5F) continue;
                    hit(sp, t, cut == 0 ? 4F : 5F); shove(sp, t, 0.15);
                    Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
                    lv.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                    lv.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.2);
                }
            });
        }
    }

    // ---------------- CELESTIAL Z — SOBRECARGA CRÍTICA (segurar) ----------------
    // Apertou: 1,5 s de ancoragem (Q1-Q3). Depois, ENQUANTO SEGURA o Z, a carga sobe (até 5 s) e consome vida, parando em meio coração
    // (na carga máxima você está com meio coração). Soltou (ou carga cheia): impact frame (Q7, 5 ticks) e a descarga.
    // A descarga NUNCA fere você (near() já exclui quem lança) e não quebra blocos (não é explosão de verdade: só dano, empurrão e efeitos).
    // Visual: client/render/CelestialOverload (pacote OverloadFxPacket). Especificação: docs/CELESTIAL_SOBRECARGA_ANIMACAO.md.
    private static final int OV_INTRO = etherealms.races.network.OverloadFxPacket.INTRO, OV_CHARGE = etherealms.races.network.OverloadFxPacket.CHARGE, OV_IMPACT = 5, OV_TAIL = 30;
    private static final Set<UUID> OVERLOAD_HELD = new HashSet<>(), OVERLOAD_BUSY = new HashSet<>();
    private static final Map<UUID, Integer> OVERLOAD_SUB = new HashMap<>();
    private static boolean criticalOverload(ServerPlayer sp) {
        UUID id = sp.getUUID();
        if (!OVERLOAD_BUSY.add(id)) return false;                                     // já está carregando/descarregando
        int sub = OVERLOAD_SUB.compute(id, (k, v) -> v == null ? 0 : v ^ 1);          // Variante D: alterna D1/D2 a cada uso
        OVERLOAD_HELD.add(id);                                                         // segurando até o cliente avisar que soltou
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.OverloadFxPacket(sp.getId(), sub, 0, 0));
        sfx(sp, SoundEvents.BEACON_POWER_SELECT, 1F, 1.6F); sfx(sp, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1F, 1.2F);
        final float[] hp0 = {sp.getHealth()}, charge = {0F};
        loop(1, i -> {                                                                 // i = tick desde o aperto (0, 1, 2...)
            int n = i + 1;
            if (!live(sp)) { OVERLOAD_BUSY.remove(id); OVERLOAD_HELD.remove(id); return false; }
            effect(sp, MobEffects.MOVEMENT_SLOWDOWN, 5, 2);                            // ancorado enquanto carrega
            if (n <= OV_INTRO) {                                                       // Q1-Q3: ancoragem (mesmo se já soltou)
                if (n % 10 == 0) sfx(sp, SoundEvents.BEACON_AMBIENT, .8F, 1.1F + n * .005F);
                if (n == OV_INTRO) hp0[0] = sp.getHealth();
                return true;
            }
            if (OVERLOAD_HELD.contains(id) && charge[0] < 1F) {
                float c = charge[0] = Math.min(1F, charge[0] + 1F / OV_CHARGE);
                float target = Math.max(1F, hp0[0] - (hp0[0] - 1F) * c);               // a vida desce junto com a carga, até meio coração (1)
                if (sp.getHealth() > target) sp.setHealth(target);
                if (n % 8 == 0) sfx(sp, SoundEvents.BEACON_AMBIENT, .9F, 1.2F + c * .8F);
                if (c < 1F) return true;
            }
            final float fc = charge[0];                                                // soltou o Z (ou carga cheia): impact frame e descarga
            OVERLOAD_HELD.remove(id);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.OverloadFxPacket(sp.getId(), sub, 1, Math.round(fc * 100F)));
            sfx(sp, SoundEvents.BEACON_POWER_SELECT, 1F, 2F);
            later(OV_IMPACT, () -> overloadDischarge(sp, fc));
            later(OV_IMPACT + OV_TAIL, () -> OVERLOAD_BUSY.remove(id));
            return false;
        });
        return true;
    }
    private static void overloadDischarge(ServerPlayer sp, float c) {
        if (!live(sp)) return;
        final double R = 4.5 + 3.5 * c;                                                // raio 4,5 → 8 blocos
        final float dmg = 8F + 16F * c;                                                // dano 8 → 24
        for (LivingEntity e : near(sp, R)) { dot(sp, e, dmg); shove(sp, e, .9 + .8 * c); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 3); effect(e, MobEffects.CONFUSION, 60, 0); }
        sfx(sp, SoundEvents.GENERIC_EXPLODE.value(), .8F, .8F + .3F * (1F - c)); sfx(sp, SoundEvents.FIRE_EXTINGUISH, .7F, .9F); sfx(sp, SoundEvents.BEACON_DEACTIVATE, .8F, 1.2F);
        effect(sp, MobEffects.MOVEMENT_SLOWDOWN, 80, 1); effect(sp, MobEffects.WEAKNESS, 80, 0);   // SUPERAQUECIMENTO
    }

    /** CELESTIAL X — AUTORREPARAÇÃO: os mecanismos restauram a estrutura metálica aos poucos: 1 coração por segundo durante 8 s (8 corações).
     *  Levar dano interrompe o reparo pela metade (só 1 vez): o reparo continua, mas mais lento. */
    private static void selfRepair(ServerPlayer sp) {
        sfx(sp, SoundEvents.IRON_GOLEM_REPAIR, 1F, 1.2F);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.RepairFxPacket(sp.getId()));   // núcleo abre e os drones consertam (só visual)
        final float[] lastHp = {sp.getHealth()}; final boolean[] slowed = {false};
        loop(5, i -> {
            if (!live(sp) || i >= 32) { if (live(sp)) sfx(sp, SoundEvents.BEACON_DEACTIVATE, 0.6F, 1.6F); return false; }
            if (sp.getHealth() < lastHp[0] - 0.01F) slowed[0] = true;                                     // levou dano: reparo pela metade
            if (!slowed[0] || i % 2 == 0) sp.heal(0.5F);
            lastHp[0] = sp.getHealth();
            return true;
        });
    }

    /** TRITÃO X — CORRENTE FAVORÁVEL: dentro da água, uma corrente te lança na direção da mira (bem rápido) e dá Graça do Golfinho por 8 s.
     *  Fora da água só avisa (não faz nada). */
    private static void favorableCurrent(ServerPlayer sp) {
        if (!sp.isInWater()) { sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Corrente Favorável só funciona dentro da água"), true); return; }
        effect(sp, MobEffects.DOLPHINS_GRACE, 160, 0);
        sp.setAirSupply(Math.min(sp.getMaxAirSupply(), sp.getAirSupply() + 60));
        sfx(sp, SoundEvents.TRIDENT_RIPTIDE_2.value(), 1F, 1.1F);
        loop(1, i -> {
            if (!live(sp) || i >= 12) return false;
            Vec3 look = sp.getLookAngle();
            double sp0 = sp.isInWater() ? 1.25 : 0.6;
            sp.setDeltaMovement(look.scale(sp0 * (1 - i / 16.0))); sp.hurtMarked = true;
            Vec3 p = sp.position().add(0, 0.5, 0);
            burst(sp, ParticleTypes.BUBBLE, p, 6, 0.3, 0.05);
            if (i % 2 == 0) burst(sp, ParticleTypes.NAUTILUS, p, 2, 0.3, 0.02);
            return sp.isInWater() || i < 3;
        });
    }

    /** NAGÁ X — DESLIZAMENTO: o corpo rente ao chão desliza rápido para a frente por ~0,7 s (cerca de 9 blocos);
     *  quem estiver no caminho é empurrado de lado e fica lento. */
    private static void serpentSlide(ServerPlayer sp) {
        sfx(sp, SoundEvents.SAND_STEP, 1F, 0.8F); sfx(sp, SoundEvents.SCAFFOLDING_BREAK, 0.6F, 0.7F);
        final Set<Integer> brushed = new HashSet<>();
        loop(1, i -> {
            if (!live(sp) || i >= 14) { if (live(sp)) effect(sp, MobEffects.MOVEMENT_SPEED, 40, 1); return false; }
            Vec3 f = fwd(sp);
            double v = 0.85 * (i < 10 ? 1 : (14 - i) / 4.0);
            sp.setDeltaMovement(f.x * v, Math.min(sp.getDeltaMovement().y, sp.onGround() ? 0 : -0.1), f.z * v); sp.hurtMarked = true;
            sp.fallDistance = 0F;
            var ground = sp.level().getBlockState(sp.blockPosition().below());
            if (!ground.isAir()) ((ServerLevel) sp.level()).sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), sp.getX(), sp.getY() + 0.1, sp.getZ(), 6, 0.3, 0.02, 0.3, 0.1);
            for (LivingEntity e : near(sp, 1.6)) {
                if (!brushed.add(e.getId())) continue;
                Vec3 side = f.yRot((float) Math.PI / 2); if (e.position().subtract(sp.position()).dot(side) < 0) side = side.scale(-1);
                double k = etherealms.races.race.traits.Traits.pushScale(e);
                e.setDeltaMovement(e.getDeltaMovement().add(side.x * 0.7 * k, 0.15, side.z * 0.7 * k)); e.hurtMarked = true;
                effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1);
            }
            return true;
        });
    }
    // ============================== LOTE 2: habilidades aprovadas sem votação (dez/2026) ==============================

    /** FADA X — CASULO FEÉRICO: envolve o aliado na mira (até 12 blocos) ou você mesmo num casulo de luz por 5 s:
     *  Resistência III, Regeneração II e Absorção. Dentro do casulo a pessoa fica quase parada. */
    private static void faeCocoon(ServerPlayer sp) {
        Player who = sp;
        Vec3 eye = sp.getEyePosition(), end = eye.add(sp.getLookAngle().scale(12));
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), x -> x instanceof Player pl && pl != sp && allies(sp, 13).contains(pl), 0.6F);
        if (hit != null && hit.getEntity() instanceof Player ally) who = ally;
        final Player t = who;
        for (var fx : List.of(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2, false, false, true), new net.minecraft.world.effect.MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false, true),
                new net.minecraft.world.effect.MobEffectInstance(MobEffects.ABSORPTION, 100, 1, false, false, true), new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 6, false, false, true))) t.addEffect(fx);   // sem partículas de poção
        if (t != sp) beamTo(sp, t.getBoundingBox().getCenter(), ParticleTypes.END_ROD);
        final long until = t.level().getGameTime() + 100; final Vec3 anchor = t.position();
        COCOONED.put(t.getUUID(), until); cocoonLock(t, true);
        loop(1, i -> {                                                                         // preso no lugar enquanto o casulo existe
            if (!t.isAlive() || t.isRemoved() || t.level().getGameTime() >= until || COCOONED.get(t.getUUID()) == null || COCOONED.get(t.getUUID()) != until) {
                if (COCOONED.get(t.getUUID()) != null && COCOONED.get(t.getUUID()) == until) COCOONED.remove(t.getUUID());
                cocoonLock(t, false); return false;
            }
            if (t.position().distanceToSqr(anchor.x, t.getY(), anchor.z) > .01) { t.teleportTo(anchor.x, t.getY(), anchor.z); }
            t.setDeltaMovement(0, Math.min(0, t.getDeltaMovement().y), 0); t.hurtMarked = true;
            // COLISÃO da flor (raio ~0,95, altura ~2,2): quem encosta é empurrado para fora
            for (var o : t.level().getEntities(t, new AABB(anchor.x - 1.1, anchor.y - .2, anchor.z - 1.1, anchor.x + 1.1, anchor.y + 2.3, anchor.z + 1.1),
                    x -> x instanceof LivingEntity && !x.isSpectator() && !x.noPhysics)) {
                double dx = o.getX() - anchor.x, dz = o.getZ() - anchor.z, d = Math.sqrt(dx * dx + dz * dz), need = .95 + o.getBbWidth() * .5;
                if (d >= need) continue;
                if (d < 1e-3) { dx = 1; dz = 0; d = 1; }
                double push = Math.min(.35, (need - d) * .6 + .05);
                o.setDeltaMovement(o.getDeltaMovement().x * .5 + dx / d * push, o.getDeltaMovement().y, o.getDeltaMovement().z * .5 + dz / d * push); o.hurtMarked = true;
            }
            return true;
        });
        sfx(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 1.5F); t.level().playSound(null, t.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        ServerLevel lv = (ServerLevel) sp.level();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(t, new etherealms.races.network.CocoonPacket(t.getId(), 100));   // flor de lótus (5 s)
    }

    /** ORC Z — ARREMESSO BRUTAL: agarra a criatura à frente (até 3,5 blocos), levanta acima da cabeça por 0,6 s e ARREMESSA na direção da mira.
     *  4 de dano ao agarrar; ao bater no chão/parede: mais 6 de dano. false = ninguém para agarrar. Chefes não são agarrados. */
    private static boolean brutalThrow(ServerPlayer sp) {
        LivingEntity t = aim(sp, 3.5);
        if (t == null || t.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return false;
        hit(sp, t, 4F);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.ModNetwork.OrcFx(sp.getId(), 2));   // animação: agarra, ergue e arremessa
        sfx(sp, SoundEvents.RAVAGER_ATTACK, 0.8F, 0.9F); sfx(sp, SoundEvents.PLAYER_ATTACK_STRONG, 1F, 0.6F);
        loop(1, i -> {
            if (!live(sp) || !t.isAlive() || t.level() != sp.level()) return false;
            if (i < 12) {                                                        // segue as mãos: na frente do peito -> acima da cabeça -> um pouco para trás (carga)
                Vec3 f = fwd(sp);
                double k = i < 2 ? 0 : Math.min(1, (i - 2) / 8.0), ease = k * k * (3 - 2 * k);
                double ahead = i >= 10 ? -0.25 : net.minecraft.util.Mth.lerp(ease, 0.95, 0.15), up = net.minecraft.util.Mth.lerp(ease, 0.9, sp.getBbHeight() + 0.25);
                Vec3 at = sp.position().add(f.scale(ahead)).add(0, up, 0);
                t.teleportTo(at.x, at.y, at.z); t.setDeltaMovement(Vec3.ZERO); t.hurtMarked = true; t.fallDistance = 0F;
                if (i == 0) burst(sp, ParticleTypes.CLOUD, sp.position().add(0, 0.2, 0), 10, 0.4, 0.05);
                if (i == 6) sfx(sp, SoundEvents.RAVAGER_STEP, 1F, 0.7F);                       // força
                if (i == 10) sfx(sp, SoundEvents.RAVAGER_ROAR, 0.5F, 1.2F);                    // carga
                return true;
            }
            ring(sp, sp.position(), 1.6, ParticleTypes.CLOUD, 14); sfx(sp, SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 0.55F);
            Vec3 dir = sp.getLookAngle();
            double k = etherealms.races.race.traits.Traits.pushScale(t);
            t.setDeltaMovement(dir.x * 1.9 * k, Math.max(0.35, dir.y * 1.9 + 0.35) * Math.max(0.3, k), dir.z * 1.9 * k); t.hurtMarked = true;
            sfx(sp, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1F, 0.6F);
            final boolean[] landed = {false};
            final java.util.Set<LivingEntity> struck = new java.util.HashSet<>();
            loop(1, j -> {                                                       // voo: quem estiver no caminho leva junto; quando bate, leva o impacto
                if (!t.isAlive() || j > 60 || landed[0]) return false;
                ServerLevel lv = (ServerLevel) t.level();
                for (LivingEntity o : lv.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(0.45).expandTowards(t.getDeltaMovement()),
                        o -> o != sp && o != t && o.isAlive() && !o.isSpectator() && !struck.contains(o))) {
                    struck.add(o);
                    if (live(sp)) hit(sp, o, 7F);                                // a criatura atingida
                    hit(sp, t, 3F);                                              // e quem foi jogado
                    Vec3 v = t.getDeltaMovement(); double k2 = etherealms.races.race.traits.Traits.pushScale(o);
                    o.setDeltaMovement(o.getDeltaMovement().add(v.x * 0.8 * k2, 0.4 * k2, v.z * 0.8 * k2)); o.hurtMarked = true;
                    t.setDeltaMovement(v.scale(0.6)); t.hurtMarked = true;      // perde força ao bater
                    lv.sendParticles(ParticleTypes.CRIT, o.getX(), o.getY() + o.getBbHeight() * .6, o.getZ(), 14, .3, .3, .3, .25);
                    lv.sendParticles(ParticleTypes.EXPLOSION, o.getX(), o.getY() + o.getBbHeight() * .5, o.getZ(), 1, 0, 0, 0, 0);
                    lv.playSound(null, o.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1F, 0.5F);
                    lv.playSound(null, o.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 0.6F, 0.6F);
                }
                if (j > 2 && (t.onGround() || t.horizontalCollision || t.verticalCollision)) {
                    landed[0] = true; t.fallDistance = 0F;
                    if (live(sp)) hit(sp, t, 6F);
                    for (LivingEntity o : around(sp, t.position(), 1.8)) if (o != t && o != sp && !struck.contains(o)) { hit(sp, o, 4F); o.push(0, 0.3, 0); o.hurtMarked = true; }
                    lv.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 0.3, t.getZ(), 1, 0, 0, 0, 0);
                    t.level().playSound(null, t.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 0.7F);
                    return false;
                }
                ((ServerLevel) t.level()).sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 0.3, t.getZ(), 1, 0.1, 0.1, 0.1, 0);
                return true;
            });
            return false;
        });
        return true;
    }

    /** FELINO X — REFLEXO ACROBÁTICO: esquiva lateral de ~4 blocos (para o lado mais livre / para longe do inimigo mais perto).
     *  Durante 0,4 s nenhum golpe te acerta; ao parar, ganha Velocidade por 2 s para se reposicionar. */
    private static void acrobaticDodge(ServerPlayer sp) {
        Vec3 f = fwd(sp), right = new Vec3(-f.z, 0, f.x);
        double side = sp.getRandom().nextBoolean() ? 1 : -1;
        List<LivingEntity> foes = near(sp, 8);
        if (!foes.isEmpty()) {
            LivingEntity c = foes.get(0); for (LivingEntity e : foes) if (e.distanceToSqr(sp) < c.distanceToSqr(sp)) c = e;
            side = c.position().subtract(sp.position()).dot(right) > 0 ? -1 : 1;   // pula para o lado oposto ao inimigo mais perto
        }
        Vec3 dir = right.scale(side);
        if (blockedAt(sp, dir)) dir = dir.scale(-1);                             // parede desse lado: vai para o outro
        setT("cat_dodge", sp.getUUID(), 8, now(sp));
        sp.setDeltaMovement(dir.x * 1.25, sp.onGround() ? 0.3 : sp.getDeltaMovement().y, dir.z * 1.25); sp.hurtMarked = true;
        sp.fallDistance = 0F;
        sfx(sp, SoundEvents.CAT_AMBIENT, 0.5F, 1.6F); sfx(sp, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1F, 1.4F);
        burst(sp, ParticleTypes.CLOUD, sp.position().add(0, 0.2, 0), 8, 0.3, 0.04);
        repeat(2, 2, 4, i -> { if (live(sp)) burst(sp, ParticleTypes.CRIT, sp.position().add(0, 1, 0), 3, 0.3, 0.05); });
        later(9, () -> { if (live(sp)) effect(sp, MobEffects.MOVEMENT_SPEED, 40, 1); });
    }
    private static boolean blockedAt(ServerPlayer sp, Vec3 dir) {
        Vec3 from = sp.position().add(0, 0.6, 0);
        return sp.level().clip(new ClipContext(from, from.add(dir.scale(2.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** TRITÃO Z — TRIDENTE OCEÂNICO: materializa um tridente de água e o arremessa em linha reta (até ~40 blocos).
     *  PERFURA: atravessa todas as criaturas no caminho (8 de dano em cada, +3 se estiver molhada) e só para num bloco. */
    /** Tem água para formar o Tridente de Água? Dentro da água, na chuva, com água a até 3 blocos, ou água no inventário (balde, garrafa, peixe no balde, esponja molhada). */
    static boolean hasWater(ServerPlayer sp) {
        if (sp.isInWaterRainOrBubble()) return true;
        net.minecraft.core.BlockPos c = sp.blockPosition();
        for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-3, -2, -3), c.offset(3, 2, 3)))
            if (sp.level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return true;
        var inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var st = inv.getItem(i); if (st.isEmpty()) continue;
            var it = st.getItem();
            if (it == net.minecraft.world.item.Items.WATER_BUCKET || it == net.minecraft.world.item.Items.WET_SPONGE || it instanceof net.minecraft.world.item.MobBucketItem) return true;
            if (it == net.minecraft.world.item.Items.POTION) {
                var pc = st.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                if (pc != null && pc.is(net.minecraft.world.item.alchemy.Potions.WATER)) return true;
            }
        }
        return false;
    }

    /** TRITÃO Z — TRIDENTE DE ÁGUA. SEGURAR o Z: a água em volta se junta na mão e vira um tridente (0,7 s), que fica na mão pingando enquanto você mira.
     *  SOLTAR o Z: arremessa em linha reta para onde está mirando (40 blocos), atravessando todas as criaturas (mais dano se estiverem molhadas).
     *  Soltou antes de terminar de formar: sai assim que fica pronto. Segurou 20 s: sai sozinho. Só funciona com água por perto (ver hasWater). */
    private static void oceanTrident(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        TRIDENT_HELD.add(sp.getUUID());                                       // segurando até o cliente avisar que soltou
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, etherealms.races.network.WaterTridentPacket.hold(sp.getId()));
        sfx(sp, SoundEvents.BUCKET_FILL, 0.8F, 1.3F); sfx(sp, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.8F, 1.4F);   // a água se juntando
        loop(1, i -> {
            if (sp.level() != lv || !sp.isAlive() || !"merling".equals(ModData.race(sp))) {
                TRIDENT_HELD.remove(sp.getUUID()); PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, etherealms.races.network.WaterTridentPacket.cancel(sp.getId())); return false; }
            if (TRIDENT_HELD.contains(sp.getUUID()) && i < 20 * 20) return true;   // mirando enquanto segura; soltou = arremessa NA HORA
            TRIDENT_HELD.remove(sp.getUUID()); TRIDENT_SHOT.put(sp.getUUID(), lv.getGameTime());
            throwTrident(sp, lv);
            return false;
        });
    }
    private static void throwTrident(ServerPlayer sp, ServerLevel lv) {
        final Vec3 start = sp.getEyePosition().add(sp.getLookAngle().scale(1.0));
        final Vec3 vel = sp.getLookAngle().scale(2.0);
        // caminho inteiro já calculado (blocos não mudam em 1 s): o cliente desenha o mesmo voo e sabe onde estoura
        Vec3 a0 = start; float len = 0F; boolean wall = false;
        for (int i = 0; i < 20; i++) {
            Vec3 b = a0.add(vel);
            var h = lv.clip(new ClipContext(a0, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
            if (h.getType() != net.minecraft.world.phys.HitResult.Type.MISS) { len += (float) a0.distanceTo(h.getLocation()); wall = true; break; }
            len += 2F; a0 = b;
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new etherealms.races.network.WaterTridentPacket(sp.getId(), 1, start.x, start.y, start.z, (float) vel.x, (float) vel.y, (float) vel.z, len, wall));
        sfx(sp, SoundEvents.TRIDENT_THROW.value(), 1F, 0.9F);
        final Vec3[] pos = {start};
        final Set<Integer> pierced = new HashSet<>();
        final float total = len;
        final float[] went = {0F};
        loop(1, i -> {
            if (sp.level() != lv || i > 21) return false;
            Vec3 a = pos[0];
            float step = Math.min(2F, total - went[0]);
            Vec3 end = a.add(vel.normalize().scale(step));
            for (Entity x : lv.getEntities(sp, new AABB(a, end).inflate(0.6), x -> x instanceof LivingEntity l && valid(sp, l))) {
                LivingEntity l = (LivingEntity) x;
                if (!pierced.add(l.getId()) || l.getBoundingBox().inflate(0.4).clip(a, end).isEmpty()) continue;
                if (live(sp)) hit(sp, l, l.isInWaterOrRain() ? 11F : 8F);
                l.setDeltaMovement(l.getDeltaMovement().add(vel.normalize().scale(0.4))); l.hurtMarked = true;
                lv.sendParticles(ParticleTypes.SPLASH, l.getX(), l.getY() + l.getBbHeight() * 0.6, l.getZ(), 25, 0.3, 0.3, 0.3, 0.2);
                lv.playSound(null, l.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1F, 1F);
            }
            went[0] += step; pos[0] = end;
            if (went[0] >= total - 1e-3F) { lv.playSound(null, end.x, end.y, end.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1F, 1F); return false; }
            return true;
        });
    }

    /** NAGÁ Z — BOTE VENENOSO: avança até a criatura na mira (até 7 blocos) e MORDE: 5 de dano e Veneno II por 6 s.
     *  false = nada na mira. */
    /** Bote Venenoso do Unificado do Mine (sem tecla: a Nagá usa a Investida Venenosa do Eva). */
    private static boolean venomBiteClassic(ServerPlayer sp) {
        LivingEntity t = aim(sp, 7); if (t == null) return false;
        Vec3 to = t.position().subtract(sp.position()); double d = to.length();
        Vec3 dir = to.multiply(1, 0, 1).normalize();
        sp.setDeltaMovement(dir.x * Math.min(1.6, 0.5 + d * 0.2), sp.onGround() ? 0.25 : sp.getDeltaMovement().y, dir.z * Math.min(1.6, 0.5 + d * 0.2)); sp.hurtMarked = true;
        sfx(sp, SoundEvents.SPIDER_AMBIENT, 0.6F, 1.6F);
        final boolean[] bit = {false};
        loop(1, i -> {
            if (!live(sp) || !t.isAlive() || i > 12 || bit[0]) return false;
            if (sp.distanceTo(t) > 2.4F && i < 10) return true;
            bit[0] = true;
            if (sp.distanceTo(t) > 3.5F) return false;                           // fugiu: errou a mordida
            hit(sp, t, 5F); effect(t, MobEffects.POISON, 120, 1);
            Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
            burst(sp, ParticleTypes.ITEM_SLIME, c, 14, 0.3, 0.1); burst(sp, ParticleTypes.CRIT, c, 8, 0.3, 0.15);
            sfx(sp, SoundEvents.EVOKER_FANGS_ATTACK, 0.9F, 1.3F);
            return false;
        });
        return true;
    }

    /** SÁTIRO X — CANÇÃO DA MONTANHA: AGACHADO + X troca a melodia (Cura → Mobilidade → Proteção); X toca a escolhida por 5 s para aliados a 10 blocos:
     *  Cura = Regeneração II + cura a cada segundo · Mobilidade = Velocidade II e Salto II · Proteção = Resistência I e Absorção. */
    private static final Map<UUID, Integer> SONG = new HashMap<>();
    private static final String[] SONG_NAME = {"Cura", "Mobilidade", "Proteção"};
    private static void mountainSong(ServerPlayer sp) {
        int m = SONG.getOrDefault(sp.getUUID(), 0);
        if (sp.isShiftKeyDown()) {
            m = (m + 1) % 3; SONG.put(sp.getUUID(), m);
            sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§aCanção da Montanha: §f" + SONG_NAME[m] + " §7(X para tocar)"), true);
            sfx(sp, SoundEvents.NOTE_BLOCK_FLUTE.value(), 0.8F, 0.8F + m * 0.3F);
            return;
        }
        final int mel = m;
        sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§aMelodia de " + SONG_NAME[mel]), true);
        final float[][] notes = {{0.8F, 1.0F, 1.2F, 1.0F, 1.33F}, {1.2F, 1.5F, 1.8F, 1.5F, 2.0F}, {0.6F, 0.7F, 0.6F, 0.8F, 0.9F}};
        repeat(0, 20, 5, i -> {
            if (!live(sp)) return;
            for (int n = 0; n < 2; n++) { final int nn = n; later(n * 10, () -> { if (live(sp)) sfx(sp, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1F, notes[mel][(i + nn) % 5]); }); }
            for (Player p : allies(sp, 10)) {
                switch (mel) {
                    case 0 -> { effect(p, MobEffects.REGENERATION, 40, 1); p.heal(1F); }
                    case 1 -> { effect(p, MobEffects.MOVEMENT_SPEED, 60, 1); effect(p, MobEffects.JUMP, 60, 1); }
                    default -> { effect(p, MobEffects.DAMAGE_RESISTANCE, 60, 0); if (i == 0) effect(p, MobEffects.ABSORPTION, 200, 0); }
                }
                burst(sp, mel == 0 ? ParticleTypes.HEART : mel == 1 ? ParticleTypes.CLOUD : ParticleTypes.ENCHANT, p.position().add(0, 1.2, 0), 3, 0.3, 0.05);
            }
            ring(sp, sp.position(), 3 + i, ParticleTypes.NOTE, 10 + i * 4);
        });
    }

    /** ANÃO Z — QUEBRA-MONTANHAS: golpe pesado no chão que solta uma ONDA DE IMPACTO em 3 anéis (2, 4 e 6 blocos):
     *  8 / 6 / 4 de dano, joga para cima e atrasa. NÃO quebra blocos. */
    private static void mountainBreaker(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        sfx(sp, SoundEvents.ANVIL_LAND, 0.9F, 0.5F); sfx(sp, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.6F);
        final Vec3 c = sp.position(); final double[] R = {2, 4, 6}; final float[] D = {8F, 6F, 4F};
        final Set<Integer> done = new HashSet<>();
        repeat(0, 4, 3, i -> {
            if (!live(sp) || sp.level() != lv) return;
            for (LivingEntity e : around(sp, c, R[i])) {
                if (!done.add(e.getId())) continue;
                if (e.getY() > c.y + 2.5) continue;                              // quem está no ar alto não sente a onda do chão
                hit(sp, e, D[i]); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 50, 2);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.55 * etherealms.races.race.traits.Traits.pushScale(e), 0)); e.hurtMarked = true;
            }
            int n = (int) (R[i] * 10);
            for (int k = 0; k < n; k++) {                                          // pedaços do chão saltando no anel
                double a = k * Math.PI * 2 / n;
                net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(c.x + Math.cos(a) * R[i], c.y - 0.5, c.z + Math.sin(a) * R[i]);
                var st = lv.getBlockState(bp);
                if (!st.isAir()) lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), bp.getX() + 0.5, c.y + 0.1, bp.getZ() + 0.5, 4, 0.2, 0.05, 0.2, 0.15);
            }
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1F, 0.6F + i * 0.15F);
        });
    }

    /** ANÃO X — FORJA PORTÁTIL: uma bigorna aparece à sua frente por 3 s; três marteladas restauram ~30% da durabilidade
     *  da armadura e dos itens nas mãos (seus e dos aliados a 4 blocos). A bigorna é só visual: some sozinha e não dá para pegar. */
    private static void portableForge(ServerPlayer sp) {
        ServerLevel lv = (ServerLevel) sp.level();
        Vec3 at = sp.position().add(fwd(sp).scale(1.3));
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", "minecraft:block_display");
        net.minecraft.nbt.CompoundTag bs = new net.minecraft.nbt.CompoundTag(); bs.putString("Name", "minecraft:anvil"); tag.put("block_state", bs);
        Entity anvil = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, lv, e -> { e.moveTo(Math.floor(at.x), Math.floor(sp.getY()), Math.floor(at.z), 0F, 0F); return e; });
        if (anvil != null) { anvil.addTag("etherealms_temp"); lv.addFreshEntity(anvil); }
        sfx(sp, SoundEvents.ANVIL_PLACE, 0.8F, 1.1F);
        final Vec3 top = new Vec3(Math.floor(at.x) + 0.5, Math.floor(sp.getY()) + 1.05, Math.floor(at.z) + 0.5);
        repeat(10, 15, 3, i -> {
            if (!live(sp)) return;
            lv.playSound(null, top.x, top.y, top.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.9F, 0.9F + i * 0.1F);
            lv.sendParticles(ParticleTypes.LAVA, top.x, top.y, top.z, 3, 0.1, 0.05, 0.1, 0);
            lv.sendParticles(ParticleTypes.CRIT, top.x, top.y, top.z, 12, 0.2, 0.1, 0.2, 0.3);
            for (Player p : allies(sp, 4)) {
                for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    var st = p.getItemBySlot(slot);
                    if (st.isEmpty() || !st.isDamageableItem() || st.getDamageValue() == 0) continue;
                    st.setDamageValue(Math.max(0, st.getDamageValue() - Math.max(1, (int) (st.getMaxDamage() * 0.10))));
                }
                burst(sp, ParticleTypes.WAX_ON, p.position().add(0, 1, 0), 4, 0.3, 0.05);
            }
        });
        later(60, () -> { if (anvil != null && anvil.isAlive()) { anvil.discard(); lv.sendParticles(ParticleTypes.POOF, top.x, top.y - 0.5, top.z, 8, 0.3, 0.3, 0.3, 0.02); } });
    }
    private SkillEffects() {}
}
