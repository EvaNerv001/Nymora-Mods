package etherealms.races.entity;

import java.util.UUID;
import etherealms.races.data.ModData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Círculo ritualístico no chão: activation, idle, summoning (o diabrete sobe) e deactivation. Relógio do mundo, igual no servidor e no cliente. */
public class UnholyPortalEntity extends Entity {
    public static final int IDLE_AT = 60, SUMMON_AT = 64, CLOSE_AT = 104, END = 128;
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(UnholyPortalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(UnholyPortalEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> SHADOW = SynchedEntityData.defineId(UnholyPortalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> INTRO = SynchedEntityData.defineId(UnholyPortalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(UnholyPortalEntity.class, EntityDataSerializers.INT);
    private UUID owner;
    private UnholySummonEntity summon;
    private boolean summoned;

    public UnholyPortalEntity(EntityType<? extends UnholyPortalEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }
    public void start(ServerPlayer player, boolean shadow) {
        this.owner = player.getUUID();
        entityData.set(CASTER, player.getId());
        entityData.set(INTRO, shadow && SummonPresentation.SHADOW.first(player));
        entityData.set(SHADOW, shadow);
        entityData.set(BORN, level().getGameTime());
    }
    public int phase() { return entityData.get(PHASE); }
    public void phase(int stage) {
        entityData.set(BORN, level().getGameTime());
        entityData.set(PHASE, stage);
    }

    public boolean shadow() { return entityData.get(SHADOW); }
    public boolean intro() { return entityData.get(INTRO); }
    public int caster() { return entityData.get(CASTER); }
    public long born() { return entityData.get(BORN); }
    /** Idade em ticks (com fração). */
    public float age(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(BORN) + partial); }
    /** Ainda existe o portal ou a criatura dele? (só um por jogador) */
    public boolean busy() { return !isRemoved(); }   // o diabrete já invocado é acompanhado por ImpBond
    /** X de novo: fecha o círculo e manda o diabrete embora (com a animação). */
    public void recall() {
        if (summon != null) summon.vanish();
        discard();
    }
    public boolean ownedBy(UUID id) { return owner != null && owner.equals(id); }
    public void dismiss() {
        if (summon != null) summon.discard();
        discard();
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        float t = age(0F);
        ServerLevel sl = (ServerLevel) level();
        if (owner == null) { discard(); return; }
        if (phase() != 0) {
            DemonSuccession.tick(this, sl, owner);
            return;
        }
        if (shadow()) {
            if (!(sl.getPlayerByUUID(owner) instanceof net.minecraft.server.level.ServerPlayer p)
                    || !p.isAlive() || p.isSpectator()) {
                discard();
                return;
            }
            if (t >= SummonPresentation.SHADOW.duration(intro())) {
                // Recheck the bond at handoff: another companion may have returned during the cinematic.
                if (!summoned && "demon".equals(ModData.race(p)) && !ImpBond.has(p)
                        && ImpProgress.selected(p) == 2) {
                    summon(sl);
                    if (intro() && summon != null && !summon.isRemoved()) SummonPresentation.SHADOW.complete(p);
                }
                discard();
            }
            return;
        }
        if (t >= END) { discard(); return; }
        if (t < SUMMON_AT && tickCount % 2 == 0) {              // almas puxadas de fora para o centro enquanto o círculo é traçado
            double an = random.nextDouble() * Math.PI * 2, x = Math.cos(an) * 2.3, z = Math.sin(an) * 2.3;
            sl.sendParticles(ParticleTypes.SOUL, getX() + x, getY() + 0.15, getZ() + z, 0, -x, 0.1, -z, 0.07);
        }
        var floor = sl.getBlockState(blockPosition().below());
        if (t >= SUMMON_AT && t < SUMMON_AT + 32 && tickCount % 3 == 0 && !floor.isAir())   // o chão se rompe enquanto ele sobe
            sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), getX(), getY() + 0.1, getZ(), 10, 0.45, 0.05, 0.45, 0.08);
        if (t >= 44 && t < CLOSE_AT && tickCount % 4 == 0) sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 5, 0.6, 0.05, 0.6, 0.01);
        if (tickCount == 14 || tickCount == 24 || tickCount == 34) sl.playSound(null, blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2F, 0.7F + tickCount * 0.012F);
        if (tickCount == 44) sl.playSound(null, blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.6F);
        if (tickCount == 1) sl.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 0.8F, 0.6F);
        if (!summoned && t >= SUMMON_AT) summon(sl);
        if (tickCount == CLOSE_AT) sl.playSound(null, blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.25F, 1.8F);
    }

    private void summon(ServerLevel sl) {
        summoned = true;
        UnholySummonEntity s = ModEntities.SUMMON.get().create(sl);
        if (s != null) {
            float yaw = getYRot();
            s.moveTo(getX(), getY(), getZ(), yaw, 0F);          // centro do círculo: a animação "emerge" sobe do chão
            s.setYBodyRot(yaw);
            s.setYHeadRot(yaw);
            s.start(owner);
            if (shadow()) s.skipEmerge();
            if (sl.getPlayerByUUID(owner) instanceof net.minecraft.server.level.ServerPlayer p) s.refresh(p, true);
            if (sl.getPlayerByUUID(owner) instanceof net.minecraft.server.level.ServerPlayer o) ImpBond.bind(o, s);
            if (!sl.addFreshEntity(s) && shadow()) {
                if (sl.getPlayerByUUID(owner) instanceof net.minecraft.server.level.ServerPlayer p)
                    ImpBond.release(p, s.getUUID());
                return;
            }
            summon = s;
            if (shadow()) return;
            sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.1, getZ(), 14, 0.5, 0.05, 0.5, 0.0);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2, getZ(), 18, 0.5, 0.1, 0.5, 0.02);
            sl.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1F, 0.6F);
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(PHASE, 0);
        b.define(BORN, 0L);
        b.define(SHADOW, false);
        b.define(INTRO, false);
        b.define(CASTER, -1);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
