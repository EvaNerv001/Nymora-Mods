package etherealms.races.entity;

import etherealms.races.data.ModData;
import etherealms.races.race.CrystalConfig;
import etherealms.races.race.SkillEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Aura da Bênção da Floresta presa a um jogador. A do conjurador aplica os pulsos no servidor (e comanda a fadinha); a dos aliados é só visual. */
public class ForestAuraEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CASTER = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> EXC_AT = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.LONG);     // início da interação (tick do jogo)
    public static final float EXC_LEN = 4.2F;
    private static final EntityDataAccessor<Boolean> FAIRY_ON = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.BOOLEAN);   // fadinha visível (só na floresta)
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.INT);          // alvo da última magia
    private static final EntityDataAccessor<Integer> CASTS = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.INT);           // contador de magias
    private static final EntityDataAccessor<Integer> LEAF = SynchedEntityData.defineId(ForestAuraEntity.class, EntityDataSerializers.INT);          // tipo de folha (árvore ao redor)
    /** Duração do desaparecimento suave. */
    public static final int FADE = 20;
    /** CLIENTE: velocidade suavizada do dono. */
    public double sx, sz;
    /** CLIENTE: 0 = parado/andando (folhas aparecem), 1 = correndo (folhas voam para trás e somem). */
    public float run;
    /** CLIENTE: 0..1, aparecimento suave da fadinha. */
    public float fairyK;
    /** CLIENTE: ticks desde a última magia da fadinha. */
    public int castAge = 100;
    private int lastCasts;

    public ForestAuraEntity(EntityType<? extends ForestAuraEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }
    public void start(Player who, Player caster, int ticks) {
        entityData.set(OWNER, who.getId());
        entityData.set(CASTER, who == caster);
        entityData.set(LIFE, ticks);
        setPos(who.position());
    }
    /** Aliado continua no alcance: empurra o fim para a frente. */
    public void extend(int ticks) { entityData.set(LIFE, Math.max(entityData.get(LIFE), tickCount + ticks)); }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
    public boolean isCaster() { return entityData.get(CASTER); }
    public int life() { return entityData.get(LIFE); }
    public int leaf() { return entityData.get(LEAF); }
    public boolean fairyOn() { return entityData.get(FAIRY_ON); }
    public float exciteAge(float pt) { return (level().getGameTime() - entityData.get(EXC_AT) + pt) / 20F; }
    /** Servidor: a fadinha fica feliz e voa em círculos rápidos ao redor do dono por EXC_LEN s; ignora pedidos enquanto já está animada. */
    public boolean excite() {
        float a = exciteAge(0F);
        if (!isCaster() || !fairyOn() || (a >= 0F && a < EXC_LEN)) return false;
        entityData.set(EXC_AT, level().getGameTime());
        Entity o = owner();
        if (o != null && level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, o.getX(), o.getY() + 1.8, o.getZ(), 10, 0.5, 0.4, 0.5, 0.02);
            sl.playSound(null, o.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.7F);
        }
        return true;
    }
    public int targetId() { return entityData.get(TARGET); }

    @Override public void tick() {
        super.tick();
        Entity o = owner();
        if (o != null) setPos(o.position());
        if (level().isClientSide) {
            if (o != null) {
                double vx = o.getX() - o.xOld, vz = o.getZ() - o.zOld;
                sx += (vx - sx) * 0.15; sz += (vz - sz) * 0.15;
                boolean fast = o.isSprinting() || (o instanceof net.minecraft.world.entity.LivingEntity l && l.isFallFlying()) || Math.sqrt(vx * vx + vz * vz) > 0.27;
                run = Mth.clamp(run + (fast ? 0.035F : -0.022F), 0F, 1F);     // corre: somem aos poucos (~1,5 s); parou/andou: voltam aos poucos (~2,5 s)
            }
            fairyK += ((fairyOn() && isCaster() ? 1F : 0F) - fairyK) * 0.08F;
            int c = entityData.get(CASTS);
            if (c != lastCasts) { lastCasts = c; castAge = 0; } else if (castAge < 100) castAge++;
            return;
        }
        if (!(o instanceof ServerPlayer p) || !p.isAlive() || p.hasDisconnected() || p.isSpectator() || (isCaster() && !"elf".equals(ModData.race(p)))) {
            if (o instanceof Player gone) SkillEffects.unbless(gone.getUUID());
            discard();
            return;
        }
        int left = life() - tickCount;
        if (entityData.get(LEAF) != p.getPersistentData().getInt("nym_leaf")) entityData.set(LEAF, p.getPersistentData().getInt("nym_leaf"));
        if (isCaster() && left >= 0) {
            boolean forest = p.getPersistentData().getBoolean("nym_natural");                // fadinha só aparece na floresta
            if (forest != fairyOn()) entityData.set(FAIRY_ON, forest);
            if (forest && tickCount % CrystalConfig.FAIRY_INTERVAL.get() == 0) {
                LivingEntity t = SkillEffects.fairyTarget(p);
                if (t != null) { SkillEffects.fairyBolt(p, t); entityData.set(TARGET, t.getId()); entityData.set(CASTS, entityData.get(CASTS) + 1); }
            }
        } else if (fairyOn()) entityData.set(FAIRY_ON, false);
        if (isCaster() && left >= 0 && tickCount % 20 == 0) SkillEffects.blessingPulse(p, Math.max(1, left));   // 10 s = 10 pulsos
        if (left <= -FADE) discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 64.0 * 64.0; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(OWNER, -1);
        b.define(LIFE, 200);
        b.define(CASTER, false);
        b.define(FAIRY_ON, false);
        b.define(EXC_AT, -10000L);
        b.define(TARGET, -1);
        b.define(CASTS, 0);
        b.define(LEAF, 0);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
