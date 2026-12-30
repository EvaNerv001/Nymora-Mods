package etherealms.races.entity;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;

/**
 * Autonomia do Diabrete ORIGINAL (skin == 0): decide, de vez em quando e por conta propria, o que fazer quando esta em paz.
 * O servidor so escolhe e sincroniza (UnholySummonEntity.BEHAVIOR / BEHAVIOR_AT / BEHAVIOR_VAR); o cliente desenha (UnholyRenderers).
 * NAO substitui nada: combate, seguir, comandos (ficar/voltar), interacao do jogador e nascimento continuam mandando e CANCELAM qualquer comportamento.
 *
 * Personalidade: 4 tracos (energia, sociabilidade, orgulho, curiosidade) derivados do UUID mudam os pesos, entao cada diabrete e um pouco diferente.
 * Intervalos variados + historico dos 3 ultimos + cooldown por comportamento evitam repeticao.
 */
final class ImpAutonomy {
    static final int NONE = 0, TRAIN = 1, REST = 2, CURIOUS = 3, PLAY = 4, PRIDE = 5, WATCH = 6, CELEBRATE = 7, ATTENTION = 8, COUNT = 9;
    /**
     * Liga/desliga cada comportamento. REST, PLAY e PRIDE dependem de clipes que o modelo do Original ainda nao tem
     * (REST: sit_in + sit (+ yawn) | PLAY: tail_play | PRIDE: pride) -> ficam DESLIGADOS ate voce criar os clipes no Blockbench; depois e so trocar para true.
     * CELEBRATE usa "celebrate" ou, enquanto nao existir, o "play" que ja existe. ATTENTION usa "beg_attention" ou, enquanto nao existir, o "play".
     */
    static final boolean[] ENABLED = {false, true, false, true, false, false, true, true, true};
    /** Duracao (segundos). Tem que bater com os clipes (REST/CELEBRATE/PRIDE/PLAY nao variam; os demais variam +-15%). */
    static final float[] LEN = {0F, 8F, 12F, 5F, 5F, 4F, 8F, 2.6F, 5F};
    private static final float[] BASE = {0F, 1.0F, 1.0F, 1.3F, 0.8F, 0.7F, 1.0F, 0F, 0.9F};
    private static final int[] COOL = {0, 1800, 2400, 1200, 1500, 1800, 900, 600, 2400};      // ticks (cooldown depois de cada um)

    private final UnholySummonEntity e;
    private final Random rnd = new Random();
    private boolean init;
    private float energy = 1F, social = 1F, pride = 1F, curious = 1F;
    private final long[] cdUntil = new long[COUNT];
    private final int[] hist = new int[3];
    private long nextAt, until, threatAt = -999L;
    private int phase, ticks, swings, maxSwings, aux, ownerStill, attentionFails;
    private double ox, oz;
    private boolean threat;
    private int combat, hits;
    private long lastCombat;
    private LivingEntity lastTarget;

    ImpAutonomy(UnholySummonEntity e) { this.e = e; }

    private void init() {
        init = true;
        UUID id = e.getUUID(); Random r = new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
        energy = 0.65F + r.nextFloat() * 0.7F; social = 0.65F + r.nextFloat() * 0.7F; pride = 0.65F + r.nextFloat() * 0.7F; curious = 0.65F + r.nextFloat() * 0.7F;
        nextAt = e.tickCount + 200 + rnd.nextInt(500);
    }

    /** Chamado pelo StrikeGoal a cada golpe que o diabrete acerta (conta participacao para Comemorar). */
    void onHit(LivingEntity t) { hits++; lastTarget = t; }

    /** Dano, comando (ficar/voltar) etc.: encerra o comportamento atual na hora. */
    void interrupt() { stop(); }

    void tick(ServerPlayer p, ServerLevel sl) {
        if (!e.isAlive()) return;
        if (!init) init();
        long now = e.tickCount;
        LivingEntity tg = e.getTarget();
        if (tg != null && tg.isAlive()) { combat++; lastCombat = now; lastTarget = tg; }
        if (p != null) {
            double dx = p.getX() - ox, dz = p.getZ() - oz; ox = p.getX(); oz = p.getZ();
            if (dx * dx + dz * dz < 0.0004D) ownerStill++; else ownerStill = 0;
        }
        boolean ownerBusy = p != null && (p.tickCount - p.getLastHurtByMobTimestamp() < 200 || p.tickCount - p.getLastHurtMobTimestamp() < 200);
        if (now - threatAt >= 20L) { threatAt = now; threat = hostileNear(sl, 12.0D); }
        int cur = e.behavior();

        // ---------------- comportamento em andamento ----------------
        if (cur != NONE) {
            if (cur == ATTENTION && e.act() >= 0) attentionFails = 0;               // o dono respondeu (tecla de interacao): nao insiste mais
            boolean abort = p == null || e.act() >= 0 || e.getTarget() != null || e.hurtTime > 0 || e.isInWater() || e.leaving() || threat || (ownerBusy && cur != CELEBRATE);
            if (!abort && !e.staying() && cur != ATTENTION && p.distanceToSqr(e) > 6.5D * 6.5D) abort = true;   // dono se afastou: o FollowGoal assume
            if (!abort && cur == REST && ownerStill < 20) abort = true;             // dono voltou a andar: levanta
            if (abort) { stop(); return; }
            if (now >= until) { boolean fail = cur == ATTENTION && phase == 1; stop(); if (fail) { attentionFails++; cdUntil[ATTENTION] += attentionFails * 1200L; } return; }
            run(cur, p, sl, now);
            return;
        }

        // ---------------- nenhum comportamento: gatilho (Comemorar) e sorteio ----------------
        if (p == null || !e.peaceful() || !e.onGround()) return;
        if (combat > 0 && e.getTarget() == null && now - lastCombat >= 10L) {            // acabou uma luta em que ele participou
            boolean kill = lastTarget != null && (!lastTarget.isAlive() || lastTarget.isRemoved());
            boolean ok = ENABLED[CELEBRATE] && combat >= 30 && hits > 0 && !threat && now - lastCombat < 100L && (kill || rnd.nextInt(100) < 35);
            combat = 0; hits = 0; lastTarget = null;
            if (ok && begin(CELEBRATE, p, sl, now)) return;
        }
        if (now < nextAt || now % 10L != 0L) return;
        double d2 = e.distanceToSqr(p);
        if (threat || ownerBusy || d2 > 20.0D * 20.0D || (!e.staying() && d2 > 6.0D * 6.0D && true)) { if (threat || ownerBusy) nextAt = now + 100L; return; }
        float[] w = new float[COUNT]; float sum = 0F;
        for (int b = 1; b < COUNT; b++) {
            if (!ENABLED[b] || b == CELEBRATE || now < cdUntil[b]) continue;
            float x = BASE[b] * trait(b) * context(b, p, sl, d2);
            if (b == hist[0]) x *= 0.25F; else if (b == hist[1] || b == hist[2]) x *= 0.6F;
            w[b] = Math.max(0F, x); sum += w[b];
        }
        if (sum <= 0F) { nextAt = now + 200L; return; }
        float r = rnd.nextFloat() * sum; int pick = 0;
        for (int b = 1; b < COUNT; b++) { if (w[b] <= 0F) continue; r -= w[b]; if (r <= 0F) { pick = b; break; } }
        if (pick == 0 || !begin(pick, p, sl, now)) { if (pick != 0) cdUntil[pick] = now + 600L; nextAt = now + 100L; }
    }

    private float trait(int b) {
        switch (b) {
            case TRAIN: case PLAY: return energy;
            case REST: return 1.8F - energy;
            case CURIOUS: return curious;
            case PRIDE: return pride;
            case ATTENTION: return social;
            default: return 1F;
        }
    }

    /** 0 = nao cabe agora. */
    private float context(int b, ServerPlayer p, ServerLevel sl, double d2) {
        boolean night = isNight(sl);
        switch (b) {
            case TRAIN: return 1F;
            case REST: return ownerStill > 400 || e.staying() ? (night ? 1.5F : 1F) : 0F;
            case CURIOUS: return curiousTarget(p, sl) != null ? 1F : 0F;
            case WATCH: return (e.staying() ? 2F : 1F) * (night ? 1.3F : 1F);
            case ATTENTION: return !e.staying() && ownerStill >= 600 ? 1F / (1F + attentionFails) : 0F;
            default: return 1F;
        }
    }

    private static boolean isNight(ServerLevel sl) { long t = sl.getDayTime() % 24000L; return t >= 13000L && t <= 23000L; }

    private boolean begin(int b, ServerPlayer p, ServerLevel sl, long now) {
        int var = 0; boolean varied = true;
        switch (b) {
            case CURIOUS: { LivingEntity t = curiousTarget(p, sl); if (t == null) return false; var = t.getId(); break; }
            case TRAIN: swings = 0; maxSwings = 3 + rnd.nextInt(3); ticks = 10 + rnd.nextInt(10); aux = rnd.nextInt(360); break;
            case WATCH: ticks = 0; aux = (int) e.yBodyRot; break;
            case ATTENTION: phase = 0; ticks = 0; varied = false; break;
            case REST: case PLAY: case PRIDE: case CELEBRATE: varied = false; break;
            default: break;
        }
        e.getNavigation().stop();
        float len = b == ATTENTION ? 10F : LEN[b];                               // ATTENTION: 10 s para chegar ao dono; o pedido (LEN) conta depois da chegada
        until = now + (long) (len * 20F * (varied ? 0.85F + rnd.nextFloat() * 0.3F : 1F));
        hist[2] = hist[1]; hist[1] = hist[0]; hist[0] = b;
        e.setBehavior(b, var);
        if (b == CELEBRATE) {
            e.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.8F, 1.4F);
            sl.sendParticles(ParticleTypes.FLAME, e.getX(), e.getY() + 1.0D, e.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.02D);
        }
        return true;
    }

    private void stop() {
        int c = e.behavior(); if (c == NONE) return;
        long now = e.tickCount;
        cdUntil[c] = now + (long) (COOL[c] * (0.8F + rnd.nextFloat() * 0.6F));
        e.setBehavior(NONE, 0);
        nextAt = now + (long) ((300 + rnd.nextInt(700)) * (0.7F + rnd.nextFloat() * 0.9F) / Math.max(0.6F, energy));   // 15-60 s, varia com a energia dele
    }

    private void run(int cur, ServerPlayer p, ServerLevel sl, long now) {
        if (cur != ATTENTION || phase == 1) e.getNavigation().stop();
        switch (cur) {
            case TRAIN: {                                                           // socos no ar: o clipe "attack" ja existe (evento de ataque), sem dano
                double a = Math.toRadians(aux);
                e.getLookControl().setLookAt(e.getX() - Math.sin(a) * 4.0D, e.getEyeY(), e.getZ() + Math.cos(a) * 4.0D);
                if (swings < maxSwings && --ticks <= 0) { e.swingFx(); swings++; ticks = 22 + rnd.nextInt(14); }
                break;
            }
            case CURIOUS: {                                                         // observa a criatura (a inclinacao de cabeca e do cliente)
                Entity t = sl.getEntity(e.behaviorVar());
                if (!(t instanceof LivingEntity lt) || !lt.isAlive() || lt.distanceToSqr(e) > 14.0D * 14.0D) { stop(); return; }
                e.getLookControl().setLookAt(lt, 30F, 30F);
                break;
            }
            case WATCH: {                                                           // vigilancia: varre os arredores em passos
                if (--ticks <= 0) { aux += rnd.nextInt(181) - 90; ticks = 35 + rnd.nextInt(30); }
                double a = Math.toRadians(aux);
                e.getLookControl().setLookAt(e.getX() - Math.sin(a) * 6.0D, e.getEyeY(), e.getZ() + Math.cos(a) * 6.0D);
                break;
            }
            case ATTENTION: {                                                       // vai ate o dono, olha para ele e pede atencao
                double d2 = e.distanceToSqr(p);
                if (phase == 0) {
                    if (d2 > 3.4D * 3.4D) { if (ticks++ % 10 == 0) e.getNavigation().moveTo(p, 1.0D); }
                    else { e.getNavigation().stop(); phase = 1; until = now + (long) (LEN[ATTENTION] * 20F); e.setBehavior(ATTENTION, 1); }
                } else e.getLookControl().setLookAt(p, 30F, 30F);
                break;
            }
            case CELEBRATE: e.getLookControl().setLookAt(p, 30F, 30F); break;
            default: break;                                                         // REST / PLAY / PRIDE: parado; o clipe e do cliente
        }
    }

    private boolean hostileNear(ServerLevel sl, double r) {
        return !sl.getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(r), m -> m != e && m.isAlive() && m instanceof Enemy && !(m instanceof UnholySummonEntity)).isEmpty();
    }

    /** Criatura nao hostil, visivel, a 1,5-8 blocos (nao e o dono nem outro diabrete). */
    private LivingEntity curiousTarget(ServerPlayer p, ServerLevel sl) {
        List<LivingEntity> l = sl.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(8.0D),
                x -> x != e && x != p && x.isAlive() && !(x instanceof Enemy) && !(x instanceof UnholySummonEntity) && !(x instanceof ArmorStand) && !x.isInvisible() && e.hasLineOfSight(x));
        LivingEntity best = null; double bd = 1.0E9D;
        for (LivingEntity x : l) { double d = x.distanceToSqr(e); if (d > 2.25D && d < bd) { bd = d; best = x; } }
        return best;
    }
}
