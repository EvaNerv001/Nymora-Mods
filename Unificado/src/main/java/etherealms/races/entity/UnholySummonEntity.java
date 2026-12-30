package etherealms.races.entity;

import etherealms.races.race.SkillEffects;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** O diabrete: sai do portal, segue o dono (ou fica parado) e ataca os inimigos dele. Só some se for desinvocado ou morrer. */
public class UnholySummonEntity extends PathfinderMob {
    // ===== NÚMEROS PARA BALANCEAR (vida/dano/velocidade ficam em ModEntities) =====
    public static final int EMERGE = 40, VANISH = 40;         // surgir (2 s) e ser puxado de volta (2 s); animados em UnholyRenderers
    private static final int ATTACK_LEN = 16, ATTACK_HIT = 8, ATTACK_PAUSE = 6;
    private static final byte ATTACK_EVENT = 70;

    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);   // 0 original, 1 Cute Imp, 2 Shadow Imp (escolha do dono)
    private static final EntityDataAccessor<Long> LEAVING = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.LONG);   // -1 = não está indo embora
    private static final EntityDataAccessor<java.util.Optional<UUID>> OWNER_ID = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);     // interação atual (-1 = nenhuma)
    private static final EntityDataAccessor<Long> ACT_AT = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.LONG);
    // autonomia do Original (skin 0): comportamento atual, quando comecou e uma variavel (alvo da curiosidade / fase do pedido de atencao)
    private static final EntityDataAccessor<Integer> BEHAVIOR = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BEHAVIOR_AT = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> BEHAVIOR_VAR = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STAYING = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.BOOLEAN);
    private int castLeft;
    private static final byte CAST_EVENT = 71, SLASH_EVENT = 72, SPIT_EVENT = 73;
    // ===== SHADOW IMP (skin 2): menos dano direto que o Original; Wither pequeno e aleatório; ataques à distância =====
    public static final float SHADOW_DAMAGE = 0.75F;                          // multiplicador do dano base (Original = 1.0)
    private static final float[] WITHER_CHANCE = {0.10F, 0.14F, 0.18F};       // por golpe, por nível (nunca em todos)
    private static final int WITHER_TICKS = 60;                               // 3 s, nível I
    private static final int SLASH_COOLDOWN = 90, SPIT_COOLDOWN = 150;        // ticks
    private static final int SLASH_LEN = 22, SLASH_RELEASE = 11, SPIT_LEN = 34, SPIT_RELEASE = 19;   // casados com os clipes "slash" (1,0 s) e "spit" (1,6 s)
    private int slashWait = 50, spitWait = 90, shadowCast, shadowKind;
    private final java.util.List<Shot> shots = new java.util.ArrayList<>();
    /** CLIENTE: início do último corte / cuspe (tickCount). */
    public int slashStart = -1000, spitStart = -1000;
    /** Projétil simulado no servidor (só partículas + dano): sem entidade extra, então não precisa de pacote nem registro. kind 0 = corte sombrio, 1 = cuspe de fogo azul. */
    private static final class Shot { Vec3 pos, dir; int kind, life; final java.util.Set<Integer> hit = new java.util.HashSet<>(); Shot(Vec3 p, Vec3 d, int k) { pos = p; dir = d; kind = k; } }
    /** CLIENTE: início da última conjuração (cetro na boca). */
    public int castStart = -1000;
    private static final byte CUTE_RELEASE = 74, CUTE_CAST_STOP = 75;
    public int cuteRelease = -1000;
    private boolean leavingSound;
    private UUID owner;
    /** CLIENTE: quando começou o último golpe (tickCount). */
    public int attackStart = -1000;

    public UnholySummonEntity(EntityType<? extends UnholySummonEntity> type, Level level) { super(type, level); }

    public void start(UUID owner) {
        this.owner = owner; entityData.set(OWNER_ID, java.util.Optional.ofNullable(owner));
        entityData.set(BORN, level().getGameTime());
    }
    public float age(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(BORN) + partial); }
    public boolean ownedBy(UUID id) { return owner != null && owner.equals(id); }
    private boolean fighting() { return age(0F) >= EMERGE && !leaving(); }
    public boolean leaving() { return entityData.get(LEAVING) >= 0L; }
    public float leaveAge(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(LEAVING) + partial); }
    public boolean staying() { return entityData.get(STAYING); }

    // ---------------- interações (tecla do jogador): 0 carinho, 1 brincar, 2 assustar, 3 mimo (vem até o dono), 4/5 brincadeiras das evoluções do Cute Imp ----------------
    private static final float[][] ACT_LEN = {{2.4F, 2.2F, 1.4F, 2.4F}, {2.0F, 0.9F, 0.8F, 2.0F}, {3.24F, 2.97F, 1.89F, 3.24F}};   // segundos, por aparência (ver clipes dos modelos)
    public static final int ACT_BUMP = 6, ACT_INTIMIDATE = 7, ACT_CHALLENGE = 8, ACT_CHEER = 9, ACT_TOUCH = 10;
    public static final int ACT_PLAY = 11, ACT_PAW = 12, ACT_TRICK = 13, ACT_TICKLE = 14;
    public static float actLen(int skin, int act) {
        if (skin == 1 && act >= ACT_PLAY && act <= ACT_TICKLE)
            return switch (act) { case ACT_PLAY -> 2.4F; case ACT_PAW -> 3F; case ACT_TRICK -> 3.2F; default -> 3.6F; };
        return act == ACT_TOUCH ? 1.2F : skin == 2 && act == 0 ? 2.4F : act == ACT_BUMP ? 2.0F : act == ACT_INTIMIDATE ? 3.0F : act == ACT_CHALLENGE ? 2.4F : act == ACT_CHEER ? 2.6F : act >= 4 ? 3.5F : ACT_LEN[Math.max(0, Math.min(2, skin))][Math.max(0, act)]; }
    public int act() { return entityData.get(ACT); }
    public UUID ownerId() { return entityData.get(OWNER_ID).orElse(null); }
    public float actAge(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(ACT_AT) + partial) / 20F; }
    private int actIdx, approach, pendingAct, fxDone; private boolean coming; private long mimoReady;
    /** Medidas do punho no clipe "bump" do ORIGINAL, por forma (blocos): alcance à frente, altura e desvio lateral. Tiradas dos modelos. */
    public static final double[] FIST_REACH = {0.62, 1.49, 2.07}, FIST_HEIGHT = {0.60, 1.59, 2.40}, FIST_SIDE = {0.22, 0.79, 0.62};
    private static final int JUMP_TICKS = 14;
    private Vec3 jumpFrom, spot, partnerStart;
    private float partnerYaw, startYaw;
    private int approachTicks;
    private static final int ALIGNING = -2;
    public boolean pairedCute() {
        return skin() == 1 && isAlive() && !leaving() && (act() == ALIGNING || act() >= 0);
    }
    /** Servidor: o dono pediu a interação. O diabrete SALTA até a frente dele, de qualquer direção (mesmo parado ou atrás). */
    /** Interação padrão de cada aparência (como sempre): Original = toque, Cute = carinho, Shadow = risada. */
    public boolean interact(ServerPlayer p) { return interact(p, skin() == 0 ? ACT_BUMP : skin() == 2 ? ACT_INTIMIDATE : 0); }
    private static boolean allowed(int skin, int act) {
        return skin == 0 ? (act == 0 || act == 1 || act == 2 || act == ACT_BUMP || act == ACT_CHALLENGE || act == ACT_CHEER) : skin == 1 ? (act == 0 || act == ACT_PLAY || act == ACT_PAW || act == ACT_TICKLE) : skin == 2 && (act == ACT_INTIMIDATE || act == ACT_TOUCH || act == 0);
    }
    /** Interação ESCOLHIDA no menu radial (0 carinho, 1 brincar, 2 assustar, 6 toque, 8 desafiar, 9 comemorar). */
    public boolean interact(ServerPlayer p, int act) {
        if (!allowed(skin(), act)) return false;
        if (skin() == 1) {
            if (getTarget() != null && !getTarget().isAlive()) setTarget(null);
            if (!cuteCanInteract(p) || !onGround() || castLeft > 0) return false;
        }
        if (!fighting() || leaving() || getTarget() != null || act() >= 0 || coming || hurtTime > 0) return false;
        quiet = 0; if (mood() != CALM) setMood(CALM, 0);
        interruptGesture(); pendingAct = act;       // cada aparência tem a sua: toque / carinho / risada
        spot = spotFor(p, pendingAct);
        if (spot == null) { p.displayClientMessage(Component.literal("§cSem espaço para o diabrete chegar perto"), true); return false; }
        if (skin() == 1) {
            partnerStart = p.position();
            partnerYaw = p.getYRot();
            startYaw = getYRot();
            approachTicks = Math.clamp((int)Math.ceil(position().distanceTo(spot) * 5), 12, 32);
            entityData.set(ACT, ALIGNING);
        }
        jumpFrom = position(); coming = true; approach = 0; getNavigation().stop(); setNoGravity(true);
        playSound(SoundEvents.BAT_TAKEOFF, 0.6F, 1.2F);
        return true;
    }
    /** Ponto à frente do olhar do dono, na distância certa para o tamanho; se houver parede, tenta o lado em que o diabrete está. */
    private Vec3 spotFor(ServerPlayer p, int a) {
        if (skin() == 1) {
            Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
            double scale = p.getScale();
            double d = switch (a) {
                case ACT_PLAY -> 1.05 + .55 * scale;
                case ACT_PAW -> .46 + .63 * scale;
                case ACT_TICKLE -> .35 + .64 * scale;
                default -> .30 + .87 * scale;
            };
            Vec3 at = p.position().add(forward.scale(d));
            if (a == ACT_TICKLE) at = at.add(-.12 * forward.z, 0, .12 * forward.x);
            return supported(at) ? at : null;
        }
        int st = Math.min(2, stage());
        double d = a == ACT_BUMP ? FIST_REACH[st] + 0.6 : a == ACT_INTIMIDATE ? Math.max(1.3, getBbWidth() + 0.7) : a == ACT_CHALLENGE ? 2.0 : a == ACT_CHEER ? Math.max(1.4, getBbWidth() + 0.8) : Math.max(0.9, getBbWidth() * 0.5 + 0.55);
        Vec3 look = Vec3.directionFromRotation(0F, p.getYRot()), toImp = position().subtract(p.position()).multiply(1, 0, 1);
        for (Vec3 dir : new Vec3[]{look, toImp.lengthSqr() < 1.0E-4 ? look : toImp.normalize()}) {
            Vec3 right = new Vec3(-dir.z, 0, dir.x);
            Vec3 at = p.position().add(dir.scale(d)).add(right.scale(a == ACT_BUMP ? FIST_SIDE[st] + 0.15 : 0));
            if (level().noCollision(this, getBoundingBox().move(at.subtract(position())).deflate(0.05))) return at;
        }
        return null;
    }
    private boolean supported(Vec3 at) {
        var box = getBoundingBox().move(at.subtract(position())).deflate(.015);
        return level().noCollision(this, box) && !level().noCollision(this, box.move(0, -.055, 0));
    }

    private void face(ServerPlayer p) {
        if (skin() == 1) {
            float u = coming ? (float)approach / approachTicks : 1;
            float yaw = net.minecraft.util.Mth.rotLerp(u*u*(3-2*u), startYaw,
                partnerYaw + (pendingAct == ACT_TICKLE ? -90F : 180F));
            setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - getX()), p.getZ() - getZ()));
        if (act() == ACT_BUMP || pendingAct == ACT_BUMP) yaw = p.getYRot() + 180F;        // punhos alinhados
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private void endAct() {
        coming = false;
        setNoGravity(false);
        if (act() != -1) entityData.set(ACT, -1);
        if (skin() == 1) {
            approach = fxDone = quiet = 0;
            pendingAct = -1;
            jumpFrom = spot = partnerStart = null;
            nextGesture = Math.max(nextGesture, tickCount + 60);
        }
    }
    private void beginAct(int a) {
        entityData.set(ACT, a); entityData.set(ACT_AT, level().getGameTime()); fxDone = 0;
        getNavigation().stop(); if (a < ACT_BUMP) playSound(a == 2 ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, skin() == 1 ? 1.5F : skin() == 2 ? 0.7F : 1F);
    }
    private void cheerFx(ServerLevel sl, ServerPlayer p, float pitch) {
        playSound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8F, 1.0F + pitch);
        sl.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + getBbHeight() * 0.9, getZ(), 6, 0.3, 0.3, 0.3, 0.05); sl.sendParticles(ParticleTypes.FIREWORK, p.getX(), p.getY() + 2.0, p.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
    }
    // ---------------- autonomia do Diabrete Original (skin 0): ver ImpAutonomy ----------------
    private final ImpAutonomy brain = new ImpAutonomy(this);
    public int behavior() { return entityData.get(BEHAVIOR); }
    public int behaviorVar() { return entityData.get(BEHAVIOR_VAR); }
    public float behaviorAge(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(BEHAVIOR_AT) + partial) / 20F; }
    public static final int VICTORY = 20, ARCANE = 21, MISCHIEF = 22, YAWN = 23, PRIDE = 24;
    private static final int[] CUTE_COOLDOWN = {200, 840, 740, 1100, 960};
    private int[] cuteReady;
    private int victoryUntil, nextGesture = 70;

    private boolean cuteCanInteract(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && p.onGround() && !p.isShiftKeyDown()
            && !p.isPassenger() && !p.isSleeping() && !p.isUsingItem() && p.hurtTime == 0 && ownedBy(p.getUUID()) && level() == p.level()
            && isAlive() && !isInWater() && !isInLava() && !cuteFlying() && !isPassenger()
            && distanceToSqr(p) <= 36 && hasLineOfSight(p) && hurtTime == 0 && getTarget() == null;
    }

    @Override public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        if (skin() == 1) victoryUntil = tickCount + 120;
        return super.killedEntity(level, victim);
    }

    private void interruptGesture() {
        if (skin() != 1) brain.interrupt();
        else if (busy()) setBehavior(0, 0);
    }

    private void cuteGesture(ServerPlayer p) {
        boolean ready = p != null && p.isAlive() && peaceful() && mood() == CALM && onGround()
            && !cuteFlying() && !isPassenger() && !isInLava() && distanceToSqr(p) <= 36;
        if (busy()) {
            if (!ready || behaviorAge(0) >= behaviorLen(behavior())) setBehavior(0, 0);
            else getNavigation().stop();
            return;
        }
        if (!ready || !getNavigation().isDone() || getDeltaMovement().horizontalDistanceSqr() > .0025) return;
        if (cuteReady == null) cuteReady = new int[CUTE_COOLDOWN.length];
        int i = 0;
        if (tickCount > victoryUntil || tickCount < cuteReady[0]) {
            if (tickCount < nextGesture || quiet < 25) return;
            nextGesture = tickCount + 40;
            int start = random.nextInt(4);
            for (int j = 0; j < 4; j++) {
                i = 1 + (start + j) % 4;
                if (tickCount >= cuteReady[i]) break;
            }
            if (tickCount < cuteReady[i]) return;
        } else victoryUntil = 0;
        quiet = 0;
        cuteReady[i] = tickCount + CUTE_COOLDOWN[i];
        nextGesture = tickCount + 320 + random.nextInt(181);
        setBehavior(VICTORY + i, 0);
    }

    public static float behaviorLen(int b) {
        if (b >= VICTORY && b <= PRIDE)
            return switch (b) { case VICTORY, PRIDE -> 2.4F; case ARCANE -> 3.2F; case MISCHIEF -> 2.8F; default -> 3.6F; };
        return b > 0 && b < ImpAutonomy.COUNT ? ImpAutonomy.LEN[b] : 0F; }
    void setBehavior(int b, int var) { entityData.set(BEHAVIOR, b); entityData.set(BEHAVIOR_AT, level().getGameTime()); entityData.set(BEHAVIOR_VAR, var); }
    /** Em paz: sem alvo, sem interacao do jogador, sem dano recente e fora d'agua. */
    boolean peaceful() { return fighting() && getTarget() == null && act() < 0 && !coming && hurtTime == 0 && !isInWater() && !leaving(); }
    /** Enquanto um comportamento autonomo esta ativo, os goals de passeio/olhar se calam. */
    boolean busy() { return entityData.get(BEHAVIOR) != 0; }
    /** Soco no ar (treino): so o evento de ataque (clipe "attack") e o som; sem dano. */
    void swingFx() { level().broadcastEntityEvent(this, ATTACK_EVENT); playSound(SoundEvents.PLAYER_ATTACK_WEAK, 0.6F, 1.3F); }

    private void tickAct(ServerPlayer p, ServerLevel sl) {
        if (skin() == 1 && (coming || act() >= 0)) {
            if (!cuteCanInteract(p) || partnerStart == null || p.distanceToSqr(partnerStart) > .04
                    || Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() - partnerYaw)) > 55 || !supported(spot)) {
                endAct(); return;
            }
            if (coming) {
                double t = (double)++approach / approachTicks, u = t*t*(3-2*t);
                Vec3 from = jumpFrom.subtract(partnerStart), to = spot.subtract(partnerStart);
                // Contorna o dono mesmo quando o Cute vem de tras.
                double a = Math.atan2(from.x, from.z), turn = Math.atan2(to.x, to.z) - a;
                a += Math.atan2(Math.sin(turn), Math.cos(turn)) * u;
                double radius = from.horizontalDistance() * (1-u) + to.horizontalDistance() * u;
                Vec3 at = partnerStart.add(Math.sin(a)*radius, from.y*(1-u) + .42*Math.sin(Math.PI*t), Math.cos(a)*radius);
                if (!level().noCollision(this, getBoundingBox().deflate(.015).expandTowards(at.subtract(position())))) {
                    endAct(); return;
                }
                getNavigation().stop();
                setPos(at.x, at.y, at.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; face(p);
                if (approach >= approachTicks) { coming = false; beginAct(pendingAct); }
                return;
            }
        }
        if (coming) {                                                  // salto em arco até o ponto
            if (p == null || getTarget() != null || hurtTime > 0) { endAct(); return; }
            float k = Math.min(1F, ++approach / (float) JUMP_TICKS);
            Vec3 at = jumpFrom.lerp(spot, k).add(0, Math.sin(k * Math.PI) * 0.8, 0);
            setPos(at.x, at.y, at.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0F; face(p);
            if (k >= 1F) { coming = false; beginAct(pendingAct); }
            return;
        }
        int a = act(); if (a < 0) return;
        if (p == null || p.distanceToSqr(spot) > 16) { endAct(); return; }
        getNavigation().stop(); face(p);
        float age = actAge(0F);
        double hop = 0;                                                  // pulinho no toque: o punho sobe até a mão do jogador (contato em 0,85 s)
        if (a == ACT_BUMP) hop = Math.max(0, 1.15 - FIST_HEIGHT[Math.min(2, stage())]) * Math.sin(Math.PI * Math.max(0, Math.min(1, (age - 0.35F) / 1.0F)));
        setPos(spot.x, spot.y + hop, spot.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0F;
        float fxAt = a == ACT_BUMP ? 0.85F : 0.1F;                              // momento do "efeito": carinho/risada no início, toque no instante do contato (0,85 s)
        if ((a == 0 || a == ACT_BUMP || a == ACT_INTIMIDATE) && p != null && (fxDone & 1) == 0 && age >= fxAt) {
            fxDone |= 1;
            if (level().getGameTime() >= mimoReady) {                           // direto com o jogador: cura leve e regeneração (igual ao carinho antigo)
                mimoReady = level().getGameTime() + 600;
                p.heal(2F); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 80, 0));
            }
            if (a == 0) sl.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.8, p.getZ(), 6, 0.4, 0.3, 0.4, 0.02);
            if (a == ACT_BUMP) {                                                 // contato dos punhos: estalo + faíscas no ponto entre os dois
                double mx = (p.getX() + getX()) / 2, my = getY() + getBbHeight() * 0.55, mz = (p.getZ() + getZ()) / 2;
                playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6F, 1.7F); sl.sendParticles(ParticleTypes.CRIT, mx, my, mz, 10, 0.12, 0.12, 0.12, 0.2); sl.sendParticles(ParticleTypes.FLAME, mx, my, mz, 4, 0.08, 0.08, 0.08, 0.02);
            }
        }
        if (skin() == 1 && a == ACT_TICKLE && age >= .94F && (fxDone & 2) == 0) {
            fxDone |= 2;
            playSound(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, .36F, 1.55F);
        }
        if (a == ACT_INTIMIDATE && age >= .62f && (fxDone & 2) == 0) {
            fxDone |= 2;
            playSound(SoundEvents.WOLF_GROWL, .85f, .64f);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL,getX(),getEyeY(),getZ(),12,.25,.16,.25,.025);
        }
        if (a == ACT_TOUCH && age >= .18f && (fxDone & 2) == 0) {
            fxDone |= 2;
            playSound(SoundEvents.WARDEN_TENDRIL_CLICKS,.32f,1.22f);
        }
        if (a == 0 && tickCount % 8 == 0) sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + 0.2, getZ(), 1, 0.25, 0.1, 0.25, 0.0);
        if (a == 1 && (fxDone & 2) == 0 && age >= 0.25F) { fxDone |= 2; sl.sendParticles(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.3, getZ(), 2, 0.3, 0.1, 0.3, 0.4); playSound(SoundEvents.BAT_TAKEOFF, 0.6F, 1.5F); }   // BRINCAR
        if (a == 2 && (fxDone & 2) == 0 && age >= 0.45F) {                                                       // ASSUSTAR: no susto (0,45 s) um rosnado e uma nuvem de fumaça
            fxDone |= 2; playSound(SoundEvents.GHAST_SCREAM, 0.5F, 1.6F); sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() * 0.6, getZ(), 14, 0.4, 0.4, 0.4, 0.05);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_HURT, net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 1.3F);
        }
        if (a == ACT_CHALLENGE && p != null) {                                                                   // DESAFIAR: rosnado ao entrar na postura e outro no "venha"; brasas na boca
            if (age >= 0.35F && (fxDone & 2) == 0) { fxDone |= 2; playSound(SoundEvents.WOLF_GROWL, 0.9F, 0.7F); }
            if (age >= 1.3F && (fxDone & 4) == 0) { fxDone |= 4; playSound(SoundEvents.WOLF_GROWL, 0.7F, 0.9F); }
            if (tickCount % 5 == 0 && age > 0.3F && age < 2.0F) sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + getBbHeight() * 0.75, getZ(), 1, 0.15, 0.05, 0.15, 0.01);
        }
        if (a == ACT_CHEER && p != null) {                                                                       // COMEMORAR: som e faíscas em cada pulo (0,45 s e 1,25 s), também no jogador
            if (age >= 0.45F && (fxDone & 2) == 0) { fxDone |= 2; cheerFx(sl, p, 0.5F); }
            if (age >= 1.25F && (fxDone & 4) == 0) { fxDone |= 4; cheerFx(sl, p, 0.75F); }
        }
        if (age >= actLen(skin(), a) || getTarget() != null) endAct();
    }
    void skipEmerge() { entityData.set(BORN, level().getGameTime() - EMERGE); }
    ServerPlayer owner() {
        Player p = owner == null ? null : level().getPlayerByUUID(owner);
        return p instanceof ServerPlayer s && s.isAlive() ? s : null;
    }

    public int stage() { return 0; } // compatibility for first-form animation helpers
    private String stageName() { return ImpProgress.name(skin()); }
    public int skin() { return entityData.get(SKIN); }

    // ---------------- humor do Cute Imp (decidido no servidor, igual para todos os jogadores) ----------------
    public static final int CALM = 0, CURIOUS = 1, HAPPY = 2, SLEEPING = 3, SCARED = 4;
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.INT);
    private int moodLeft, quiet;
    private Vec3 ownerAt = Vec3.ZERO;
    /** CLIENTE: quando o humor atual começou (tickCount). */
    public int moodStart;
    public int mood() { return entityData.get(MOOD); }
    private void setMood(int mood, int ticks) { entityData.set(MOOD, mood); moodLeft = ticks; }
    public void cheer() { if (skin() == 1 && getTarget() == null && mood() != HAPPY) { quiet = 0; setMood(HAPPY, 40); } }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOOD.equals(key)) moodStart = tickCount;
    }
    private void updateMood(ServerPlayer p) {
        if (skin() != 1) return;
        if (coming || act() >= 0 || busy()) { quiet = 0; return; }
        boolean ownerStill = staying() || (p != null && p.position().distanceToSqr(ownerAt) < 0.0025);
        if (p != null) ownerAt = p.position();
        boolean peace = fighting() && getTarget() == null && onGround() && !isInWater() && (staying() || (p != null && distanceToSqr(p) < 36));
        quiet = peace && ownerStill ? quiet + 1 : 0;
        int m = mood();
        if (m == SLEEPING) { if (!peace || !ownerStill) setMood(CALM, 0); }
        else if (m != CALM) { if (--moodLeft <= 0 || (m != SCARED && getTarget() != null)) setMood(CALM, 0); }
        else if (quiet > (stage() >= 1 ? 900 : 300)) setMood(SLEEPING, 0);        // 15 s parado (45 s nas evoluções, para dar tempo das brincadeiras)
        else if (peace && getNavigation().isDone() && random.nextInt(240) == 0) setMood(CURIOUS, 50);
        if (mood() != CALM && mood() != SCARED) getNavigation().stop();
    }
    /** Só para o boneco da tela de escolha (cliente). */
    public void previewSkin(int skin) { entityData.set(SKIN, skin); }

    /** Aplica a forma e as melhorias salvas no dono. */
    public void refresh(ServerPlayer p, boolean heal) {
        int selected = ImpProgress.selected(p);
        ImpProgress.clearLegacy(p);
        entityData.set(STAGE, 0);
        entityData.set(SKIN, selected);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(ImpProgress.HEALTH);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ImpProgress.DAMAGE * (selected == 2 ? SHADOW_DAMAGE : 1.0));
        // Guerreiro Infernal (original): hitbox cresce junto com o modelo (que já nasce maior): ~1,2 -> ~2,5 -> ~3,1 blocos
        getAttribute(Attributes.SCALE).setBaseValue(ImpProgress.SCALE);
        if (heal) setHealth(getMaxHealth());
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer p && ownedBy(p.getUUID()) && fighting()) {
            if (p.isSecondaryUseActive()) toggleStay(p);                          // agachado + botão direito: parar / seguir
            else { cheer(); }
        }
        return InteractionResult.CONSUME;
    }

    private void toggleStay(ServerPlayer p) {
        entityData.set(STAYING, !staying());
        if (skin() == 1 && (coming || act() >= 0)) endAct();
        interruptGesture();
        setTarget(null);
        getNavigation().stop();
        quiet = 0;
        setMood(CALM, 0);
        ImpBond.bind(p, this);
        p.displayClientMessage(Component.literal(staying() ? "§cSeu diabrete vai ficar parado aqui" : "§cSeu diabrete voltou a te seguir"), true);
        playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, staying() ? 0.6F : 1.2F);
    }

    // A navegação em terra continua responsável por perseguir alvos sem linha de visão.
    private int flightTicks, nextLaunch, blockedTicks, strafe = 1;
    private boolean landing;
    public boolean cuteFlying() { return skin() == 1 && entityData.get(CUTE_AIR); }

    private void cancelCuteCast() {
        if (castLeft > 0) {
            if(!leaving())entityData.set(CAST_AT,-1L);
            level().broadcastEntityEvent(this, CUTE_CAST_STOP);
        }
        focus=null;
        stable=0;
        castLeft = 0;
    }

    private void groundCute() {
        cancelCuteCast();
        entityData.set(CUTE_AIR, false);
        nextLaunch = tickCount + 52;
        flightTicks = blockedTicks = 0;
        landing = false;
    }

    private boolean clearFlight(Vec3 v) {
        return level().noCollision(this, getBoundingBox().inflate(.33, 0, .33).expandTowards(v));
    }

    private void cuteFlight(ServerPlayer p) {
        LivingEntity target = getTarget();
        boolean combat = p != null && !staying() && fighting() && hostile(p,target);
        engaged=combat?Math.min(24,engaged+1):0;
        if (!combat) cancelCuteCast();
        if (coming || act() >= 0 || isInWater() || isInLava() || isPassenger()) {
            if (cuteFlying()) groundCute();
            return;
        }
        if (!cuteFlying()) {
            if (!combat || !onGround() || tickCount < nextLaunch || engaged<24 || !ready(p)
                    || distanceToSqr(target) > 196 || !hasLineOfSight(target)) return;
            if (!clearFlight(new Vec3(0, 2.1, 0))) { nextLaunch = tickCount + 24; return; }
            entityData.set(CUTE_AIR, true);
            strafe = (getId() & 1) == 0 ? 1 : -1;
        }
        getNavigation().stop();
        flightTicks++;
        // O movimento passa pela colisão vanilla no próximo tick, inclusive durante a descida.
        if (!combat || (flightTicks > 116 && castLeft == 0) || blockedTicks > 16 || (flightTicks > 7 && onGround())) landing = true;
        if (landing) {
            cancelCuteCast();
            if (onGround()) { groundCute(); return; }
            Vec3 v = getDeltaMovement();
            boolean near = !level().noCollision(this, getBoundingBox().move(0, -.4, 0));
            setDeltaMovement(v.x * .67, near ? -.085 : -.18, v.z * .67);
            return;
        }
        Vec3 delta = target.position().subtract(position());
        double range = delta.horizontalDistance();
        Vec3 forward = range < .01 ? new Vec3(0, 0, 1) : new Vec3(delta.x / range, 0, delta.z / range);
        double desired = 6.4;
        double rise = Math.clamp((delta.y + 2.1) * .21, -.13, .24);
        if (flightTicks < 7) rise = .24;
        if (rise > 0 && !clearFlight(new Vec3(0, rise + .32, 0))) rise = 0;
        double radial = Math.clamp((range - desired) * .095, -.19, .28);
        double side = (castLeft>0 ? 0 : Math.abs(range-desired)<1 ? .016 : .105) * strafe;
        Vec3 lateral = new Vec3(-forward.z * side, 0, forward.x * side);
        Vec3 steer = forward.scale(radial).add(0, rise, 0);
        Vec3 wish = steer.add(lateral);
        if (!clearFlight(wish.scale(3))) {
            wish = steer.subtract(lateral);
            if (clearFlight(wish.scale(3))) strafe = -strafe;
            else wish = lateral.scale(1.3).add(0, .09, 0);
        }
        Vec3 motion = getDeltaMovement().lerp(wish, .54);
        if (!clearFlight(motion.scale(2))) {
            motion = clearFlight(new Vec3(0, .36, 0)) ? new Vec3(0, .12, 0) : Vec3.ZERO;
            blockedTicks++;
        } else if (!hasLineOfSight(target)) blockedTicks++;
        else blockedTicks = 0;
        setDeltaMovement(motion);
        float yaw = (float)Math.toDegrees(Math.atan2(-forward.x, forward.z));
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    public static boolean marvinReturning(ServerPlayer p){return ImpProgress.read(p).getLong("marvinReturning")>clock(p);}
    public static final int CAST_TICKS=30, MARVIN_RECALL=32;
    private static final String ABYSS_READY="abyssFlameReady";
    private static final int ABYSS=2;
    private static final EntityDataAccessor<Long> CAST_AT=SynchedEntityData.defineId(UnholySummonEntity.class,EntityDataSerializers.LONG);
    private int engaged,stable;
    private LivingEntity focus;

    public float castAge(float pt){
        long start=entityData.get(CAST_AT);
        return start<0 ? 1000 : Math.max(0,level().getGameTime()-start+pt);
    }
    private static long clock(ServerPlayer player){return player.server.overworld().getGameTime();}
    private static boolean ready(ServerPlayer player){
        return clock(player)>=ImpProgress.read(player).getLong(ABYSS_READY);
    }
    private boolean hostile(ServerPlayer p,LivingEntity victim){
        if(!ok(p,victim) || victim==p || p.isAlliedTo(victim) || isAlliedTo(victim))return false;
        if(victim instanceof UnholySummonEntity pet){
            var master=pet.owner();
            if(master==null || master==p || p.isAlliedTo(master) || !p.canHarmPlayer(master))return false;
        }
        return true;
    }
    private static boolean wall(ServerLevel sl,LivingEntity source,Vec3 from,Vec3 to){
        return sl.clip(new net.minecraft.world.level.ClipContext(from,to,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,source))
            .getType()!=net.minecraft.world.phys.HitResult.Type.MISS;
    }

    // A magia usa o mesmo simulador de tiros dos familiares. O prazo pertence ao jogador.
    private void powers(ServerLevel sl, ServerPlayer p){
        LivingEntity target=getTarget();
        if(!cuteFlying() || landing || onGround() || flightTicks<8 || !hostile(p,target)
                || !hasLineOfSight(target) || !ready(p) || (focus!=null && focus!=target)){
            cancelCuteCast();
            return;
        }
        double range=target.position().subtract(position()).horizontalDistance();
        if(castLeft==0){
            if(range<5 || range>8 || Math.abs(getDeltaMovement().y)>.16 || getDeltaMovement().horizontalDistance()>.095){
                stable=0;
                return;
            }
            if(++stable<4)return;
            focus=target;
            castLeft=CAST_TICKS;
            entityData.set(CAST_AT,sl.getGameTime());
            level().broadcastEntityEvent(this,CAST_EVENT);
            playSound(SoundEvents.CHAIN_BREAK,.26F,1.65F);
            return;
        }
        if(range>12 || range<2){cancelCuteCast();landing=true;return;}
        getLookControl().setLookAt(target,35,35);
        if(castLeft==24)playSound(SoundEvents.BOOK_PAGE_TURN,.61F,.82F);
        if(castLeft==17)playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE,.38F,1.42F);
        if(castLeft>1){castLeft--;return;}
        Vec3 from=position().add(Vec3.directionFromRotation(0,yBodyRot).scale(.98*getScale())).add(0,1.05*getScale(),0);
        Vec3 aim=target.getBoundingBox().getCenter();
        if(wall(sl,this,getEyePosition(),from) || wall(sl,this,from,aim)){
            cancelCuteCast();landing=true;return;
        }
        shots.add(new Shot(from,aim.subtract(from).normalize(),ABYSS));
        var data=ImpProgress.read(p);
        data.putLong(ABYSS_READY,clock(p)+400L);
        ImpProgress.write(p,data);
        castLeft=stable=0;
        focus=null;
        landing=true;
        sl.broadcastEntityEvent(this,CUTE_RELEASE);
        playSound(SoundEvents.BLAZE_SHOOT,.83F,1.23F);
    }

    private static final net.minecraft.core.particles.DustParticleOptions PINK=dust(1,.17F,.62F,1.12F),
        BLOOD=dust(.83F,.014F,.08F,.86F),COAL=dust(.035F,.005F,.022F,.76F);
    private static net.minecraft.core.particles.DustParticleOptions dust(float r,float g,float b,float size){
        return new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(r,g,b),size);
    }
    private boolean abyssStep(ServerLevel sl,ServerPlayer p,Shot s){
        if(p==null || !p.isAlive() || ++s.life>24)return true;
        Vec3 next=s.pos.add(s.dir.scale(.69));
        var block=sl.clip(new net.minecraft.world.level.ClipContext(s.pos,next,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this));
        boolean hit=block.getType()!=net.minecraft.world.phys.HitResult.Type.MISS;
        Vec3 end=hit?block.getLocation():next;
        LivingEntity victim=null;
        for(var x:sl.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(s.pos,end).inflate(.16),v->hostile(p,v))){
            var bounds=x.getBoundingBox().inflate(.13);
            Vec3 contact=bounds.contains(s.pos)?s.pos:bounds.clip(s.pos,end).orElse(null);
            if(contact==null || wall(sl,this,contact,x.getBoundingBox().getCenter()))continue;
            end=contact;victim=x;hit=true;
        }
        Vec3 mid=s.pos.lerp(end,.5);
        sl.sendParticles(COAL,s.pos.x,s.pos.y,s.pos.z,hit?17:3,.11,.11,.11,.034);
        sl.sendParticles(BLOOD,mid.x,mid.y,mid.z,6,.085,.085,.085,.024);
        sl.sendParticles(PINK,end.x,end.y,end.z,hit?13:5,.059,.059,.059,hit?.13:.009);
        if(hit){
            sl.sendParticles(BLOOD,end.x,end.y,end.z,23,.15,.15,.15,.14);
            sl.playSound(null,end.x,end.y,end.z,SoundEvents.FIRECHARGE_USE,net.minecraft.sounds.SoundSource.HOSTILE,.66F,.78F);
            if(victim!=null && victim.hurt(damageSources().mobAttack(this),6F))victim.igniteForSeconds(3F);
        }
        s.pos=end;
        return hit;
    }

    // ---------------- Shadow Imp: corte de foice à distância (nível 2+) e cuspe de fogo azul (nível 3) ----------------
    private void wither(LivingEntity e, float bonus) {
        if (skin() != 2 || random.nextFloat() >= WITHER_CHANCE[Math.min(2, stage())] + bonus) return;
        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, WITHER_TICKS, 0), this);
        if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 10, 0.25, 0.3, 0.25, 0.02);
    }
    private void shadowPowers(ServerLevel sl, ServerPlayer p) {
        if (slashWait > 0) slashWait--;
        if (spitWait > 0) spitWait--;
        LivingEntity e = getTarget();
        if (shadowCast > 0) {                                                 // preparando / executando
            shadowCast--;
            if (e != null) getLookControl().setLookAt(e, 40F, 40F);
            int rel = shadowKind == 1 ? SLASH_LEN - SLASH_RELEASE : SPIT_LEN - SPIT_RELEASE;
            if (shadowCast == rel && e != null && e.isAlive()) {
                Vec3 from = shadowKind == 1 ? position().add(0, getBbHeight() * 0.6, 0) : getEyePosition().add(getLookAngle().scale(0.4 * getScale()));
                Vec3 dir = e.getBoundingBox().getCenter().subtract(from).normalize();
                shots.add(new Shot(from, dir, shadowKind == 1 ? 0 : 1));
                if (shadowKind == 1) sl.sendParticles(ModParticles.SHADOW_SLASH.get(), from.x, from.y, from.z, 0, dir.x, dir.y, dir.z, 1.1D);
                if (shadowKind == 1) {   // CORTE DAS CHAMAS NEGRAS: o arco nasce numa explosão de chama preta e violeta nas mãos
                    sl.sendParticles(ParticleTypes.SQUID_INK, from.x, from.y, from.z, 12, 0.3, 0.3, 0.3, 0.06);
                    sl.sendParticles(ParticleTypes.DRAGON_BREATH, from.x, from.y, from.z, 10, 0.25, 0.25, 0.25, 0.03);
                    sl.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 8, 0.2, 0.2, 0.2, 0.04);
                }   // sprite pixel art roxo voando (cliente move sozinho)
                playSound(shadowKind == 1 ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.BLAZE_SHOOT, 1.1F, shadowKind == 1 ? 0.5F : 0.6F);
            }
            return;
        }
        if (stage() < 1 || e == null || !ok(p, e) || !hasLineOfSight(e)) return;
        double d2 = distanceToSqr(e);
        if (stage() >= 2 && spitWait == 0 && d2 > 16 && d2 < 20 * 20) {         // cuspe azul: preparação (cabeça atrás, boca abre) + execução
            spitWait = SPIT_COOLDOWN; slashWait = Math.max(slashWait, 40); shadowCast = SPIT_LEN; shadowKind = 2;
            level().broadcastEntityEvent(this, SPIT_EVENT); playSound(SoundEvents.BLAZE_AMBIENT, 1F, 0.5F);
        } else if (slashWait == 0 && d2 > 9 && d2 < 16 * 16) {                   // corte de energia da foice
            slashWait = SLASH_COOLDOWN; shadowCast = SLASH_LEN; shadowKind = 1;
            level().broadcastEntityEvent(this, SLASH_EVENT);
        }
    }
    private void tickShots(ServerLevel sl, ServerPlayer p) {
        float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (var it = shots.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            if(s.kind==ABYSS){if(abyssStep(sl,p,s))it.remove();continue;}
            boolean slash = s.kind == 0;
            double speed = slash ? 1.1 : 0.8; int max = slash ? 15 : 26;
            Vec3 next = s.pos.add(s.dir.scale(speed)); boolean end = ++s.life > max;
            if (!sl.getBlockState(net.minecraft.core.BlockPos.containing(next)).getCollisionShape(sl, net.minecraft.core.BlockPos.containing(next)).isEmpty()) end = true;   // para na parede, sem quebrar nada
            s.pos = next;
            if (false) {   // (o visual do corte agora é a partícula ShadowSlashParticle)
                Vec3 side = new Vec3(-s.dir.z, 0, s.dir.x).normalize();
                for (int i = -4; i <= 4; i++) {
                    double k = i / 4.0, w = k * 1.3, h = (1 - k * k) * 0.45 - 0.15;
                    Vec3 q = s.pos.add(side.scale(w)).add(0, h + 0.1, 0).subtract(s.dir.scale(Math.abs(k) * 0.5));
                    sl.sendParticles(ParticleTypes.WITCH, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
                    if (i % 2 == 0) sl.sendParticles(ParticleTypes.SQUID_INK, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0.01);
                }
            } else if (slash) {   // CORTE DAS CHAMAS NEGRAS: rastro de chama preta (tinta + fumaça) com brilho violeta, acompanha o arco até o inimigo
                sl.sendParticles(ParticleTypes.SQUID_INK, s.pos.x, s.pos.y, s.pos.z, 3, 0.22, 0.22, 0.22, 0.02);
                sl.sendParticles(ParticleTypes.SMOKE, s.pos.x, s.pos.y, s.pos.z, 3, 0.2, 0.2, 0.2, 0.01);
                sl.sendParticles(ParticleTypes.DRAGON_BREATH, s.pos.x, s.pos.y, s.pos.z, 2, 0.15, 0.15, 0.15, 0.01);
            } else {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y, s.pos.z, 6, 0.18, 0.18, 0.18, 0.01);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y, s.pos.z, 2, 0.08, 0.08, 0.08, 0.06);
            }
            if (p != null) for (LivingEntity x : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(s.pos, s.pos).inflate(slash ? 1.2 : 0.8),
                    x -> x != this && SkillEffects.canTarget(p, x) && !s.hit.contains(x.getId()))) {
                s.hit.add(x.getId());
                x.hurt(damageSources().mobAttack(this), slash ? dmg * 0.9F : dmg * 1.15F);   // cuspe: um pouco mais, mas é o golpe raro do nível 3
                if (!slash) { x.igniteForSeconds(3F); sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y, s.pos.z, 40, 0.4, 0.4, 0.4, 0.08); end = true; }
                wither(x, slash ? 0F : 0.07F);
                if (slash) {
                    playSound(SoundEvents.PLAYER_ATTACK_CRIT, 0.8F, 0.6F);
                    double hx = x.getX(), hy = x.getY() + x.getBbHeight() * 0.6, hz = x.getZ();   // impacto: dois cortes cruzados + explosão de chama preta
                    for (int k = 0; k < 2; k++) { double ax = random.nextDouble() - .5, ay = random.nextDouble() - .5, az = random.nextDouble() - .5; sl.sendParticles(ModParticles.SHADOW_SLASH.get(), hx, hy, hz, 0, ax, ay, az, 0.18D); }
                    sl.sendParticles(ParticleTypes.SQUID_INK, hx, hy, hz, 18, 0.35, 0.4, 0.35, 0.08);
                    sl.sendParticles(ParticleTypes.DRAGON_BREATH, hx, hy, hz, 14, 0.3, 0.35, 0.3, 0.05);
                    sl.sendParticles(ParticleTypes.SMOKE, hx, hy, hz, 10, 0.3, 0.3, 0.3, 0.06);
                }
            }
            if (end) { if (!slash) { sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y, s.pos.z, 20, 0.3, 0.3, 0.3, 0.05); playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 0.8F, 0.7F); } it.remove(); }
        }
    }

    /** Começa a sumir agora (X apertado de novo). */
    private static final EntityDataAccessor<Float> RECALL_YAW = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> CUTE_AIR = SynchedEntityData.defineId(UnholySummonEntity.class, EntityDataSerializers.BOOLEAN);
    public float recallYaw() { return entityData.get(RECALL_YAW); }

    @Override protected void tickDeath() {
        if (skin()!=2) { super.tickDeath(); return; }
        ++deathTime;
        if (!level().isClientSide && !isRemoved()) {
            if (deathTime==10) playSound(SoundEvents.MUD_BREAK,.88f,.51f);
            if (deathTime>=40) remove(RemovalReason.KILLED);
        }
    }

    public void vanish() {
        if (skin()==2 && !leaving() && isAlive()) {
            ServerPlayer p=owner();
            entityData.set(RECALL_YAW,p==null ? yBodyRot : (float)Math.toDegrees(Math.atan2(getX()-p.getX(),p.getZ()-getZ())));
            endAct();
        }
        if (leaving()) return;
        entityData.set(LEAVING, level().getGameTime());
        if(skin()==1){
            cancelCuteCast();
            if(coming || act()>=0)endAct();
            var p=owner();
            if(p!=null){
                var data=ImpProgress.read(p);
                data.putLong("marvinReturning",clock(p)+MARVIN_RECALL);
                ImpProgress.write(p,data);
            }
        }
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && owner != null && getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer p) ImpBond.release(p, getUUID());
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("ImpOwner", owner);
        tag.putLong("ImpBorn", entityData.get(BORN));
        tag.putBoolean("ImpStay", staying());
        tag.putBoolean("ImpLeaving", leaving());
        tag.putInt("ImpSkin", skin());
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("ImpOwner") ? tag.getUUID("ImpOwner") : null; entityData.set(OWNER_ID, java.util.Optional.ofNullable(owner));
        entityData.set(BORN, tag.getLong("ImpBorn"));
        entityData.set(STAYING, tag.getBoolean("ImpStay"));
        entityData.set(LEAVING, tag.getBoolean("ImpLeaving") ? 0L : -1L);
        entityData.set(STAGE, 0);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(ImpProgress.HEALTH);
        getAttribute(Attributes.SCALE).setBaseValue(ImpProgress.SCALE);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ImpProgress.DAMAGE * (tag.getInt("ImpSkin") == 2 ? SHADOW_DAMAGE : 1.0));
        setHealth(Math.min(getHealth(), getMaxHealth()));
        entityData.set(SKIN, tag.getInt("ImpSkin"));
        if (skin() != 0 && !ProfaneContracts.installed()) {
            entityData.set(SKIN, 0);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ImpProgress.DAMAGE);
        }
        // A gravidade vanilla persiste no NBT, mas o salto do radial e temporario.
        if (tag.getInt("ImpSkin") == 1 && isNoGravity()) endAct();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(BORN, 0L);
        b.define(STAGE, 0);
        b.define(SKIN, 0);
        b.define(MOOD, 0);
        b.define(LEAVING, -1L);
        b.define(STAYING, false);
        b.define(ACT, -1);
        b.define(OWNER_ID, java.util.Optional.empty());
        b.define(RECALL_YAW, 0F);
        b.define(ACT_AT, 0L);
        b.define(BEHAVIOR, 0);
        b.define(BEHAVIOR_AT, 0L);
        b.define(BEHAVIOR_VAR, 0);
        b.define(CUTE_AIR, false);
        b.define(CAST_AT,-1L);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new StrikeGoal());
        goalSelector.addGoal(2, new FollowGoal());
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.7) { @Override public boolean canUse() { return fighting() && !staying() && !busy() && (skin() != 1 || (!coming && act() < 0 && mood() != SLEEPING)) && super.canUse(); } });
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6F) { @Override public boolean canUse() { return !busy() && super.canUse(); } @Override public boolean canContinueToUse() { return !busy() && super.canContinueToUse(); } });
        goalSelector.addGoal(5, new RandomLookAroundGoal(this) { @Override public boolean canUse() { return !busy() && super.canUse(); } @Override public boolean canContinueToUse() { return !busy() && super.canContinueToUse(); } });
    }

    // O rel?gio sincronizado da retirada tamb?m serve a quem come?ou a observar no meio dela.
    private void recallDust() {
        float age = leaveAge(0);
        if (age < 5 || age >= MARVIN_RECALL) return;
        double u = Math.clamp((age - 10) / (MARVIN_RECALL - 10), 0.0, 1.0);
        double top = 1.39 - 1.43 * u * u * (3 - 2 * u);
        for (int i = 0; i < 12; i++) {
            double angle = age * .37 + i * Math.PI / 6;
            boolean edge = age >= 10 && i % 2 == 0;
            double radius = edge ? random.nextDouble() * .47 : .52 - .29 * u;
            double x = Math.cos(angle) * radius, z = Math.sin(angle) * radius;
            double y = Math.max(.02, top) * (edge ? 1 : random.nextDouble());
            level().addParticle(edge && i % 4 == 0 ? BLOOD : COAL,
                getX() + x * getScale(), getY() + y * getScale(), getZ() + z * getScale(),
                x * .08, .025, z * .08);
        }
    }

    @Override public void aiStep() {
        if (level().isClientSide && skin() == 1 && leaving() && isAlive()) recallDust();
        super.aiStep();
        if (level().isClientSide && isAlive() && skin() == 2) {            // cuspe azul: chama se acumula na boca durante a preparação
            int c = tickCount - spitStart;
            if (c >= 6 && c <= SPIT_RELEASE + 2) {
                Vec3 m = position().add(Vec3.directionFromRotation(0F, yBodyRot).scale(0.35 * getScale())).add(0, getBbHeight() * 0.82, 0);
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, m.x, m.y, m.z, (random.nextDouble() - .5) * .04, .02, (random.nextDouble() - .5) * .04);
            }
        }
        if (level().isClientSide || !isAlive()) return;
        ServerLevel sl = (ServerLevel) level();
        ServerPlayer p = owner();
        if (tickCount % 5 == 1) {                                  // vida visível em cima da cabeça
            setCustomName(Component.literal(stageName() + " §c❤ " + (int) Math.ceil(getHealth()) + " / " + (int) getMaxHealth() + (staying() ? " §7[parado]" : "")));
            setCustomNameVisible(true);
        }
        if (!onGround() && getDeltaMovement().y < -0.12) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1).add(0, -0.12, 0));   // asas: plana
        // cópia que já foi desinvocada ou substituída enquanto estava longe: apaga sem alarde
        if (tickCount % 20 == 5 && !leaving() && age(0F) > EMERGE && owner != null
                && sl.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer o) {
            if (!ImpBond.isCurrent(o, getUUID())) { discard(); return; }
            ImpBond.bind(o, this);                                  // guarda a vida atual
        }
        if (leaving()) {
            if (cuteFlying()) groundCute();
            if (isNoGravity() || (skin() == 1 && act() >= 0)) endAct();
            setTarget(null);
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
            setCustomNameVisible(false);
            float t = leaveAge(0F), v = t / VANISH;
            if(skin()==1){
                if(!leavingSound){leavingSound=true;playSound(SoundEvents.BOOK_PAGE_TURN,.62F,.7F);}
                if(t==8)playSound(SoundEvents.CHAIN_HIT,.52F,1.72F);
                if(t==14)playSound(SoundEvents.FIRE_EXTINGUISH,.47F,.63F);
                if(!shots.isEmpty())tickShots(sl,p);
                if(t>=MARVIN_RECALL)discard();
                return;
            }
            if (skin()==2) {
                if (!leavingSound) { leavingSound=true; playSound(SoundEvents.ENDERMAN_TELEPORT,.52f,.64f); }
                if (t>=20) { playSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),.48f,1.5f); discard(); }
                else if (t>=4 && tickCount%2==0)
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+.75,getZ(),5,.37,.52,.37,.025);
                return;
            }
            if (!leavingSound) { leavingSound = true; playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1F, 0.5F); }
            if (v < 0.85F) for (int i = 0; i < 3; i++) {             // brasas em espiral sendo sugadas para o centro
                double an = tickCount * 0.5 + i * 2.1, r = 1.1 * (1.0 - v) + 0.15;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(an) * r, getY() + 0.1 + v * 1.2, getZ() + Math.sin(an) * r, 1, 0, 0, 0, 0);
            }
            if (t >= VANISH - 4) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2, getZ(), 8, 0.2, 0.1, 0.2, 0.03);
                sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.1, getZ(), 3, 0.2, 0.05, 0.2, 0.0);
            }
            if (t >= VANISH) { playSound(SoundEvents.FIRE_EXTINGUISH, 1F, 0.6F); discard(); }
            return;
        }
        if (skin()==2 && act()<0 && getTarget()==null && tickCount%400==0 && random.nextBoolean())
            playSound(random.nextBoolean()?SoundEvents.WOLF_GROWL:SoundEvents.HORSE_BREATHE,.24f,.58f+random.nextFloat()*.18f);
        updateMood(p);
        tickAct(p, sl);
        if (skin() == 0) brain.tick(p, sl);
        if (staying()) { setTarget(null); getNavigation().stop(); }
        else if (p != null && fighting()) {
            if (tickCount % 10 == 0 && (skin() == 1 || act() < 0 && !coming)) {
                setTarget(pick(p));
                if (skin() == 1 && getTarget() != null && (coming || act() >= 0)) endAct();
            }
            if (skin()==1) powers(sl,p);
            if (skin() == 2) shadowPowers(sl, p);
        }
        if (skin() == 1) {
            cuteFlight(p);
            cuteGesture(p);
        }
        if (!shots.isEmpty()) tickShots(sl, p);
    }

    /** Prioridade: quem o dono bateu, quem bateu no dono, quem bateu nela, depois o monstro mais próximo. */
    private LivingEntity pick(ServerPlayer p) {
        for (LivingEntity e : new LivingEntity[]{p.getLastHurtMob(), p.getLastHurtByMob(), getLastHurtByMob(), getTarget()})
            if (ok(p, e)) return e;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12, 5, 12), x -> x instanceof Enemy && ok(p, x))) {
            double d = distanceToSqr(e);
            if (d < bd && hasLineOfSight(e)) { bd = d; best = e; }
        }
        return best;
    }
    private boolean ok(ServerPlayer p, LivingEntity e) {
        return e != null && e != this && SkillEffects.canTarget(p, e) && p.distanceToSqr(e) < 24 * 24;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (age(0F) < EMERGE || leaving()) return false;                       // saindo / sumindo
            if (source.getEntity() != null && owner != null && owner.equals(source.getEntity().getUUID())) return false;   // o dono não machuca
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && skin() == 1) {
            if (coming || act() >= 0) endAct();
            interruptGesture();
            quiet = 0;
            setMood(SCARED, 16);
        }
        if (hit && !level().isClientSide && skin() == 0) brain.interrupt();
        return hit;
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean isPushable() { return age(0F) >= EMERGE && super.isPushable(); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) attackStart = tickCount;
        else if (id == CAST_EVENT) castStart = tickCount;
        else if (id == CUTE_CAST_STOP && skin() == 1) castStart = -1000;
        else if (id == CUTE_RELEASE && skin() == 1) cuteRelease = tickCount;
        else if (id == SLASH_EVENT) slashStart = tickCount;
        else if (id == SPIT_EVENT) spitStart = tickCount;
        else super.handleEntityEvent(id);
    }

    /** Persegue e golpeia: o dano cai no meio da animação "attack". */
    private final class StrikeGoal extends Goal {
        private int swing, pause;
        StrikeGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)); }
        @Override public boolean canUse() { return fighting() && !staying() && getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { swing = 0; pause = 0; getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity e = getTarget();
            if (e == null) return;
            getLookControl().setLookAt(e, 30F, 30F);
            if (cuteFlying()) { swing = 0; return; }
            if (castLeft > 0 || shadowCast > 0) { swing = 0; getNavigation().stop(); return; }      // conjurando: não bate ao mesmo tempo
            double reach = getBbWidth() * 0.5 + e.getBbWidth() * 0.5 + 1.4;
            boolean close = distanceToSqr(e) <= reach * reach && hasLineOfSight(e);
            if (swing > 0) {
                getNavigation().stop();
                swing++;
                ServerPlayer p = owner();
                if (swing == ATTACK_HIT && close && p != null && SkillEffects.canTarget(p, e)) {
                    e.hurt(damageSources().mobAttack(UnholySummonEntity.this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 0.6F); brain.onHit(e);
                    wither(e, 0F);
                }
                // Guerreiro Infernal (diabrete original, nível 2+): combo de dois socos; nível 3 ainda racha o chão ao redor
                if (skin() == 0 && stage() >= 1 && swing == ATTACK_HIT + 4 && close && p != null && SkillEffects.canTarget(p, e)) {
                    float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
                    e.hurt(damageSources().mobAttack(UnholySummonEntity.this), dmg * 0.8F);
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1F, 0.5F);
                    if (stage() >= 2 && level() instanceof ServerLevel sl) {
                        for (LivingEntity x : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3, 1, 3), x -> x != e && x instanceof Enemy && ok(p, x))) {
                            x.hurt(damageSources().mobAttack(UnholySummonEntity.this), dmg * 0.5F);
                            x.knockback(0.8, getX() - x.getX(), getZ() - x.getZ());
                        }
                        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.1, getZ(), 12, 1.2, 0.05, 1.2, 0.02);
                        playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.4F);
                    }
                }
                if (swing >= ATTACK_LEN) { swing = 0; pause = ATTACK_PAUSE; }
                return;
            }
            if (pause > 0) pause--;
            if (!close) getNavigation().moveTo(e, 1.35);
            else {
                getNavigation().stop();
                if (pause == 0) {
                    if (skin() == 1) nextLaunch = Math.max(nextLaunch, tickCount + ATTACK_LEN);
                    Vec3 d = e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.25); push(d.x, 0.22, d.z); swing = 1; level().broadcastEntityEvent(UnholySummonEntity.this, ATTACK_EVENT);
                }
            }
        }
    }

    /** Sem alvo: acompanha o dono (teleporta se ficar muito para trás). */
    private final class FollowGoal extends Goal {
        FollowGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE)); }
        @Override public boolean canUse() { ServerPlayer p = owner(); return !cuteFlying() && fighting() && !staying() && p != null && distanceToSqr(p) > 36; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            ServerPlayer p = owner();
            if (p == null) return;
            double d = distanceToSqr(p);
            if (d > 20 * 20) teleportTo(p.getX(), p.getY(), p.getZ());
            else if (d > 100 || p.getY() - getY() > 2) {             // longe ou lá em cima: voa até o dono
                getNavigation().stop();
                Vec3 v = p.position().add(0, 1.2, 0).subtract(position()).normalize().scale(0.32);
                setDeltaMovement(v);
                setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
                setYBodyRot(getYRot());
            } else getNavigation().moveTo(p, d > 64 ? 1.3 : 0.9);
        }
    }
}
