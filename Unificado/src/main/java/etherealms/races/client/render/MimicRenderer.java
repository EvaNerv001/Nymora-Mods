package etherealms.races.client.render;

import etherealms.races.race.MimicState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * IMITAÇÃO do Slime (cliente): no lugar do jogador desenha uma CÓPIA da criatura imitada (entidade "boneco", fora do mundo),
 * seguindo posição, giro do corpo/cabeça, olhar e passos do jogador. O jogador (com armadura, itens, nome e camadas da raça) não é desenhado.
 */
public final class MimicRenderer {
    private static final class Doll {
        final MimicState.Look look; final LivingEntity body;
        boolean broken, wasGround = true; int aggro, lastSwing;
        Doll(MimicState.Look look, LivingEntity body) { this.look = look; this.body = body; }
        MimicState.Look look() { return look; } LivingEntity body() { return body; }
    }
    private static final Map<Integer, Doll> DOLLS = new HashMap<>();

    private static LivingEntity doll(AbstractClientPlayer p) {
        MimicState.Look look = MimicState.get(p.getId());
        if (look == null) { DOLLS.remove(p.getId()); return null; }
        Doll d = DOLLS.get(p.getId());
        if (d != null && d.look() == look) return d.body();
        LivingEntity body = null;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(look.type())).orElse(null);
        if (type != null && type.create(p.level()) instanceof LivingEntity le) {
            try { le.load(look.tag().copy()); } catch (RuntimeException ignored) {}   // variação (cor, profissão, tamanho...); se algo falhar, fica a versão padrão
            le.setCustomName(null);
            le.setNoGravity(true);
            le.setSilent(true);                                                       // só a aparência: sem sons próprios (o jogador já faz os dele)
            body = le;
        }
        DOLLS.put(p.getId(), new Doll(look, body));
        return body;
    }

    /** Antes de desenhar o jogador: se está imitando, desenha a criatura e cancela o jogador. */
    public static void preRender(RenderPlayerEvent.Pre e) {
        if (!MimicState.any() || !(e.getEntity() instanceof AbstractClientPlayer p)) return;
        LivingEntity b = doll(p);
        if (b == null) return;
        e.setCanceled(true);
        float pt = e.getPartialTick();
        sync(p, b);
        var r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(b);
        float yaw = net.minecraft.util.Mth.rotLerp(pt, p.yRotO, p.getYRot());
        r.render(b, yaw, pt, e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
    }
    private static void sync(Player p, LivingEntity b) {
        b.setPos(p.getX(), p.getY(), p.getZ());
        b.xo = p.xo; b.yo = p.yo; b.zo = p.zo; b.xOld = p.xOld; b.yOld = p.yOld; b.zOld = p.zOld;
        b.setYRot(p.getYRot()); b.yRotO = p.yRotO;
        b.setXRot(p.getXRot()); b.xRotO = p.xRotO;
        b.yBodyRot = p.yBodyRot; b.yBodyRotO = p.yBodyRotO;
        b.yHeadRot = p.yHeadRot; b.yHeadRotO = p.yHeadRotO;
        b.tickCount = p.tickCount;
        b.setOnGround(p.onGround());
        b.setInvisible(p.isInvisible());
        b.setShiftKeyDown(p.isShiftKeyDown());
        b.hurtTime = p.hurtTime; b.hurtDuration = p.hurtDuration; b.deathTime = p.deathTime;
    }

    /**
     * A cada tick o boneco VIVE como a criatura de verdade (roda o tick dela no cliente: animações de andar, voar, nadar, respirar,
     * bater asas, quicar, abanar o rabo, se debater fora d'água, partículas...), com a posição e o giro do jogador.
     * As ações do jogador viram as animações da criatura: atacar (braços, chifrada, golpe do golem/warden/ravager), pular (rã, cabra,
     * coelho, slime), agachar (sentar: lobo, gato, papagaio, raposa, camelo, panda; morcego pendurado; creeper inchando), escalar (aranha),
     * usar arco/besta (mira). Se alguma criatura der erro no tick, ela volta só a seguir os passos (sem travar o jogo).
     */
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) { DOLLS.clear(); return; }
        if (DOLLS.isEmpty()) return;
        DOLLS.entrySet().removeIf(en -> !(mc.level.getEntity(en.getKey()) instanceof Player) || MimicState.get(en.getKey()) == null);
        for (var en : DOLLS.entrySet()) {
            if (en.getValue().body() == null || !(mc.level.getEntity(en.getKey()) instanceof Player p)) continue;
            live(p, en.getValue());
        }
    }
    private static void live(Player p, Doll d) {
        LivingEntity b = d.body;
        b.setOldPosAndRot();
        b.xo = p.xo; b.yo = p.yo; b.zo = p.zo; b.xOld = p.xOld; b.yOld = p.yOld; b.zOld = p.zOld;
        b.setPos(p.getX(), p.getY(), p.getZ());
        b.setDeltaMovement(p.getDeltaMovement());
        b.setYRot(p.getYRot()); b.yRotO = p.yRotO; b.setXRot(p.getXRot()); b.xRotO = p.xRotO;
        b.yBodyRot = p.yBodyRot; b.yBodyRotO = p.yBodyRotO; b.yHeadRot = p.yHeadRot; b.yHeadRotO = p.yHeadRotO;
        boolean ground = p.onGround(), sneak = p.isShiftKeyDown() && ground, jumped = d.wasGround && !ground && p.getDeltaMovement().y > 0.05;
        b.setOnGround(ground);
        b.setSprinting(p.isSprinting());
        b.setShiftKeyDown(p.isShiftKeyDown());
        b.setSwimming(p.isSwimming());
        b.hurtTime = p.hurtTime; b.hurtDuration = p.hurtDuration;

        // atacar: golpe da criatura
        boolean swingStart = p.swinging && p.swingTime <= d.lastSwing && p.swingTime < 2;
        d.lastSwing = p.swinging ? p.swingTime : 99;
        if (swingStart) {
            b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            b.handleEntityEvent((byte) 4);                                         // golem de ferro, hoglin, zoglin, ravager, warden
            d.aggro = 30;
            if (b instanceof net.minecraft.world.entity.animal.PolarBear bear) bear.setStanding(true);
            if (b instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse) horse.standIfPossible();
        }
        if (d.aggro > 0) d.aggro--;
        boolean aiming = p.isUsingItem();
        if (b instanceof net.minecraft.world.entity.Mob mob) mob.setAggressive(d.aggro > 0 || aiming);   // zumbi de braços erguidos, esqueleto mirando...
        if (b instanceof net.minecraft.world.entity.monster.Ghast g) g.setCharging(d.aggro > 20 || aiming);
        if (b instanceof net.minecraft.world.entity.animal.PolarBear bear && d.aggro < 18) bear.setStanding(false);
        if (b instanceof net.minecraft.world.entity.monster.Pillager pl) pl.setChargingCrossbow(aiming);
        if (b instanceof net.minecraft.world.entity.monster.piglin.Piglin pg) pg.setChargingCrossbow(aiming);

        // pular
        if (jumped && b instanceof net.minecraft.world.entity.animal.Rabbit) b.handleEntityEvent((byte) 1);
        if (b instanceof net.minecraft.world.entity.animal.frog.Frog || b instanceof net.minecraft.world.entity.animal.goat.Goat) {
            net.minecraft.world.entity.Pose want = !ground && !p.isInWater() ? net.minecraft.world.entity.Pose.LONG_JUMPING : net.minecraft.world.entity.Pose.STANDING;
            if (b.getPose() != want) b.setPose(want);
        } else if (!(b instanceof net.minecraft.world.entity.animal.camel.Camel)) {
            net.minecraft.world.entity.Pose want = p.isCrouching() ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING;   // gato agachado etc.
            if (b.getPose() != want && (b.getPose() == net.minecraft.world.entity.Pose.STANDING || b.getPose() == net.minecraft.world.entity.Pose.CROUCHING)) b.setPose(want);
        }

        // agachar parado: sentar / pendurar / inchar
        if (b instanceof net.minecraft.world.entity.TamableAnimal tame) tame.setInSittingPose(sneak);
        if (b instanceof net.minecraft.world.entity.animal.Fox fox) fox.setSitting(sneak);
        if (b instanceof net.minecraft.world.entity.animal.Panda panda) panda.sit(sneak);
        if (b instanceof net.minecraft.world.entity.animal.camel.Camel camel) { if (sneak && !camel.isCamelSitting()) camel.sitDown(); else if (!sneak && camel.isCamelSitting()) camel.standUp(); }
        if (b instanceof net.minecraft.world.entity.ambient.Bat bat) bat.setResting(sneak);
        if (b instanceof net.minecraft.world.entity.monster.Creeper creeper) creeper.setSwellDir(p.isShiftKeyDown() ? 1 : -1);
        if (b instanceof net.minecraft.world.entity.monster.Spider spider) spider.setClimbing(p.onClimbable() || p.horizontalCollision);

        d.wasGround = ground;
        if (!d.broken) {
            try { b.tick(); }                                                        // a criatura anima sozinha, como no mundo
            catch (Throwable t) { d.broken = true; org.slf4j.LoggerFactory.getLogger("etherealms_races").warn("Imitação: {} não anima no cliente, usando só os passos", b.getType(), t); }
            b.setPos(p.getX(), p.getY(), p.getZ());                                  // o tick não pode tirar o boneco do lugar
            b.setDeltaMovement(p.getDeltaMovement());
        }
        if (d.broken) b.walkAnimation.update(p.walkAnimation.speed(), 1F);
        b.hurtTime = p.hurtTime;
    }
    public static void clear() { DOLLS.clear(); MimicState.clear(); }
    private MimicRenderer() {}
}
