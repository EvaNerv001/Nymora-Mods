package etherealms.races.entity;

import etherealms.races.data.ModData;
import etherealms.races.race.SkillEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Flecha Astral (X do Elfo): orbita o dono e dispara sozinha no inimigo próximo. Alvo e dano são do servidor; não é salva no mundo. */
public class AstralArrowEntity extends Entity {
    public static final int COUNT = 5;
    private static final int LIFE = 300, ARM = 20, INTERVAL = 10, FLIGHT_MAX = 60, WINDUP = 5;   // ticks
    public static final double RANGE = 12.0, MARK_RANGE = 48.0;
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(AstralArrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(AstralArrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(AstralArrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BLESSED = SynchedEntityData.defineId(AstralArrowEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LEAF = SynchedEntityData.defineId(AstralArrowEntity.class, EntityDataSerializers.INT);
    private int flying;

    public AstralArrowEntity(EntityType<? extends AstralArrowEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }
    public void start(ServerPlayer owner, int slot) {
        entityData.set(OWNER, owner.getId());
        entityData.set(SLOT, slot);
        setPos(orbit(owner.position(), owner.getYRot(), level().getGameTime()));
    }
    public int leaf() { return entityData.get(LEAF); }
    public boolean blessed() { return entityData.get(BLESSED); }
    public int slot() { return entityData.get(SLOT); }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
    public LivingEntity target() { return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity l ? l : null; }
    public boolean launched() { return entityData.get(TARGET) >= 0; }
    /** Anel VERTICAL em volta do tronco e da cabeça, um pouco atrás das costas (mesma conta no servidor e no desenho). */
    public Vec3 orbit(Vec3 feet, float yaw, float time) {
        double a = time * 0.07 + slot() * Math.PI * 2 / COUNT, r = 1.0 + Math.sin(time * 0.09) * 0.05, y = Math.toRadians(yaw);
        double side = Math.cos(a) * 0.8 * r, up = 1.5 + Math.sin(a) * 0.75 * r;
        Vec3 fwd = new Vec3(-Math.sin(y), 0, Math.cos(y)), right = new Vec3(-Math.cos(y), 0, -Math.sin(y));
        return feet.add(right.scale(side)).add(fwd.scale(-0.65)).add(0, up, 0);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {                                          // folhas e brilho: cada cliente cria os seus
            Entity o = owner();
            if (o == null) return;
            Vec3 at = launched() ? position() : orbit(o.position(), o.getYRot(), level().getGameTime());
            // com a Bênção (Z) ativa a flecha em órbita não solta folhas (pesado); só no lançamento
            if ((launched() || !blessed()) && random.nextInt(launched() ? 3 : 40) == 0) level().addParticle(ModParticles.ASTRAL_LEAF.get(), at.x, at.y, at.z, leaf(), 0, 0);
            return;
        }
        if (!(owner() instanceof ServerPlayer sp) || !sp.isAlive() || sp.hasDisconnected() || sp.isSpectator() || !"elf".equals(ModData.race(sp))) { discard(); return; }
        entityData.set(BLESSED, SkillEffects.blessed(sp));
        if (entityData.get(LEAF) != sp.getPersistentData().getInt("nym_leaf")) entityData.set(LEAF, sp.getPersistentData().getInt("nym_leaf"));
        if (launched()) { fly(sp); return; }
        if (tickCount > LIFE) { discard(); return; }
        setPos(orbit(sp.position(), sp.getYRot(), level().getGameTime()));
        if (tickCount < ARM || tickCount % 2 != 0) return;
        long now = level().getGameTime(), next = sp.getPersistentData().getLong("astral_next");
        if (next > now && next - now <= INTERVAL) return;                    // uma flecha por vez
        LivingEntity best = marked(sp);                                      // alvo escolhido tem prioridade
        if (best == null) for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(RANGE), e -> hostile(sp, e)))
            if (e.distanceToSqr(sp) <= RANGE * RANGE && (best == null || e.distanceToSqr(sp) < best.distanceToSqr(sp)) && clear(position(), center(e))) best = e;
        if (best == null) return;
        entityData.set(TARGET, best.getId());
        sp.getPersistentData().putLong("astral_next", now + INTERVAL);
        playSound(SoundEvents.ARROW_SHOOT, 0.7F, 1.5F);
    }
    /** Só inimigos: monstros, quem está atacando você e quem você acabou de acertar ou levar golpe. Animais e aliados ficam de fora. */
    private static boolean hostile(ServerPlayer sp, LivingEntity e) {
        if (!SkillEffects.canTarget(sp, e)) return false;
        if (e == sp.getLastHurtByMob() || e == sp.getLastHurtMob()) return true;
        if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == sp) return true;
        return e instanceof Enemy && !(e instanceof NeutralMob) && !(e instanceof Player);
    }
    private LivingEntity marked(ServerPlayer sp) {
        if (!sp.getPersistentData().hasUUID("astral_mark")) return null;
        return ((ServerLevel) level()).getEntity(sp.getPersistentData().getUUID("astral_mark")) instanceof LivingEntity l
            && SkillEffects.canTarget(sp, l) && l.distanceToSqr(sp) <= MARK_RANGE * MARK_RANGE && clear(position(), center(l)) ? l : null;
    }
    private static Vec3 center(Entity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }
    private boolean clear(Vec3 from, Vec3 to) { return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS; }
    private void fly(ServerPlayer sp) {
        LivingEntity t = target();
        if (t == null || !t.isAlive() || ++flying > FLIGHT_MAX) { discard(); return; }
        if (flying <= WINDUP) return;                                        // mira antes de disparar
        double speed = Math.min(2.0, 0.6 + (flying - WINDUP) * 0.25);        // acelera
        Vec3 to = center(t), d = to.subtract(position());
        Vec3 flat = new Vec3(to.x - sp.getX(), 0, to.z - sp.getZ()).normalize();
        Vec3 rel = new Vec3(getX() - sp.getX(), 0, getZ() - sp.getZ());
        Vec3 over = sp.position().add(flat).add(0, 2.7, 0);                  // ainda atrás: sobe por cima da cabeça, sem atravessar o corpo
        boolean detour = rel.length() < 2.0 && rel.dot(flat) < 0.6 && clear(position(), over);
        if (detour) d = over.subtract(position());
        Vec3 step = d.length() <= speed ? position().add(d) : position().add(d.normalize().scale(speed));
        if (!clear(position(), step)) { discard(); return; }                 // bateu na parede
        setPos(step);
        if (detour || d.length() > speed) return;
        if (SkillEffects.canTarget(sp, t)) SkillEffects.astralHit(sp, t);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 1.4F);
        discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 64.0 * 64.0; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(OWNER, -1);
        b.define(SLOT, 0);
        b.define(TARGET, -1);
        b.define(BLESSED, false);
        b.define(LEAF, 0);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
