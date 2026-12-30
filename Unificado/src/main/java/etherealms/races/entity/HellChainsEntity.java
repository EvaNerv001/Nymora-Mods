package etherealms.races.entity;

import etherealms.races.race.HellChains;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/**
 * Correntes do Inferno (Z do Demônio): só o VISUAL e o estado sincronizado (alvo, nascimento, rompimento).
 * Quem prende o alvo é o servidor, em race/HellChains.java. Não é salva no mundo.
 * Os tempos abaixo batem com as durações das animações em scripts/gerar_hell_chains.py.
 */
public class HellChainsEntity extends Entity {
    /** ticks: fim do "emerge", captura (fim do "extend"), fim do "wrap". */
    public static final int EMERGE_END = 8, CAPTURE_AT = 15, WRAP_END = 24;
    /** Quanto tempo o alvo fica preso (70 ticks = 3,5 s) e duração do "break". */
    public static final int HOLD = 70, BREAK_AT = CAPTURE_AT + HOLD, BREAK_LEN = 16;

    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HellChainsEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(HellChainsEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> BROKE = SynchedEntityData.defineId(HellChainsEntity.class, EntityDataSerializers.LONG);

    /** CLIENTE: última posição e tamanho vistos do alvo (os fragmentos ficam onde a corrente rompeu). */
    public Vec3 seenAt;
    public float seenWidth = 0.6F, seenHeight = 1.95F, seenYaw, seenGround;
    public boolean seenHumanoid = true;

    public HellChainsEntity(EntityType<? extends HellChainsEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }
    public void start(LivingEntity target) {
        entityData.set(TARGET, target.getId());
        entityData.set(BORN, level().getGameTime());
    }
    public LivingEntity target() { return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity l ? l : null; }
    /** Idade em ticks (com fração). */
    public float age(float partial) { return Math.max(0F, level().getGameTime() - entityData.get(BORN) + partial); }
    public boolean broken() { return entityData.get(BROKE) >= 0L; }
    /** Idade em que rompeu, ou -1. */
    public float brokeAge() { return broken() ? entityData.get(BROKE) - entityData.get(BORN) : -1F; }
    /** Começa o rompimento. Devolve true só na primeira vez (partículas e som não duplicam). */
    public boolean shatter() {
        if (broken()) return false;
        entityData.set(BROKE, level().getGameTime());
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        long now = level().getGameTime();
        if (broken()) {
            if (now - entityData.get(BROKE) >= BREAK_LEN) discard();
        } else if (age(0F) > BREAK_AT + 5 || !HellChains.owns(this)) shatter();   // rede de segurança: nunca fica para sempre
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 64.0 * 64.0; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(TARGET, -1);
        b.define(BORN, 0L);
        b.define(BROKE, -1L);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
