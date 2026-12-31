package etherealms.races.client.render;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.race.MaskState;
import etherealms.races.race.PounceState;
import etherealms.races.race.Races;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import java.util.Set;

/**
 * Desenha o modelo .bbmodel da raça em cada jogador (todos veem, pois o dado da raça é sincronizado pelo servidor).
 * O corpo normal fica invisível porque o mixin troca a skin por uma transparente (armadura, itens e nome continuam normais).
 * Em 1ª pessoa a mão usa uma skin lisa com a cor do braço do modelo.
 * A pose vem do próprio PlayerModel (já calculado pelo Minecraft antes das camadas): o modelo da raça nunca fica dessincronizado do jogador.
 */
public class RaceLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public RaceLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    /** true enquanto QUALQUER tela está sendo desenhada (ligado/desligado por ClientInit). */
    public static boolean SCREEN_PASS;
    private static final Set<String> NAMED = new HashSet<>();   // raças cujo nome já foi avisado ao RaceModels

    private static final class Phys {
        float aquatic; long aquaticTime;
        float satyrJumpStart = Float.NaN;
        int satyrTarget = -1;
        float satyrBlendStart;
        final float[] satyrWeights = new float[5], satyrFrom = new float[5];
        float x, z, vx, vz, ex, ez, evx, evz, jb, jv, lastVy, lastHurt; boolean hasVy; long last; final float[] w = new float[BbModel.K_N];
        float maskX, maskZ, maskVX, maskVZ, maskLastVy, maskLastFwd, maskLastSide; boolean maskInit; long maskTick = Long.MIN_VALUE; float oniFit, oniStart, oniTarget; long oniFitTime; float cordR, cordStart, cordTarget; long cordTime; float ty, tv, rate, lastYaw; boolean hasYaw; final float[] fx = new float[6];   // rabo: água, voo/nado, velocidade, vertical, ataque, montado
        // rabo: ângulo e velocidade da mola, velocidade de giro suavizada (°/s) e giro anterior
        final float[] th = new float[192], td = new float[192]; int hp;   // histórico do ângulo (e do dt de cada quadro): as juntas seguintes usam valores mais antigos = onda até a ponta
    }
    static final String[] SATYR_LOCOMOTION = {"idle", "walk", "run", "sneak_idle", "sneak_walk"};
    /** Crossfade de 6 ticks (300 ms), inclusive quando o jogador muda de direção de transição. */
    private static float satyrLocomotion(Phys ph, BbModel.Anim an, int target, float age) {
        if (ph.satyrTarget < 0 || age < ph.satyrBlendStart) {
            java.util.Arrays.fill(ph.satyrWeights, 0F);
            ph.satyrWeights[target] = 1F;
            System.arraycopy(ph.satyrWeights, 0, ph.satyrFrom, 0, 5);
            ph.satyrTarget = target;
            ph.satyrBlendStart = age;
        }
        float u = Mth.clamp((age - ph.satyrBlendStart) / 6F, 0F, 1F);
        u = u * u * (3F - 2F * u);
        for (int i = 0; i < 5; i++)
            ph.satyrWeights[i] = Mth.lerp(u, ph.satyrFrom[i], i == ph.satyrTarget ? 1F : 0F);
        if (target != ph.satyrTarget) {
            System.arraycopy(ph.satyrWeights, 0, ph.satyrFrom, 0, 5);
            ph.satyrTarget = target;
            ph.satyrBlendStart = age;
        }
        an.playOnPose(SATYR_LOCOMOTION[target], target == 3 ? 0F : age / 20F, true).mix(ph.satyrWeights[target]);
        for (int i = 0; i < 5; i++) {
            if (i != target && ph.satyrWeights[i] > 0F)
                an.layer(SATYR_LOCOMOTION[i], i == 3 ? 0F : age / 20F, ph.satyrWeights[i], true);
        }
        return 1F - ph.satyrWeights[0];
    }
    /** Ângulo do rabo de `delay` segundos atrás. */
    private static float tailAt(Phys ph, float delay) {
        int len = ph.th.length, i = (ph.hp - 1 + len) % len; float acc = 0F;
        for (int k = 0; k < len; k++) { if (acc >= delay) return ph.th[i]; acc += ph.td[i]; i = (i - 1 + len) % len; }
        return ph.th[i];
    }
    private static final Map<AbstractClientPlayer, Phys> PHYS = new WeakHashMap<>();

    /** Pose do jogador + física do cabelo/cauda: molas que reagem a andar, correr, pular, cair, nadar, elytra, virar a cabeça, olhar para cima/baixo e levar dano. */
    private BbModel.Anim animOf(AbstractClientPlayer p, float age, float amount, float pt) {
        Phys ph = PHYS.computeIfAbsent(p, k -> new Phys());
        long now = System.nanoTime();
        float dt = ph.last == 0L ? 0.016F : Math.min(0.05F, (now - ph.last) / 1.0e9F); ph.last = now;
        double yaw = Math.toRadians(Mth.lerp(pt, p.yBodyRotO, p.yBodyRot));
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        float fwd = (float) (dx * -Math.sin(yaw) + dz * Math.cos(yaw)) * 20F, side = (float) (-dx * Math.cos(yaw) - dz * Math.sin(yaw)) * 20F, vy = (float) (p.getY() - p.yo) * 20F;
        float swimA = p.getSwimAmount(pt), pitchDeg = Mth.lerp(pt, p.xRotO, p.getXRot());
        boolean swim = swimA > 0.1F, fly = p.isFallFlying(), ground = p.onGround(), ride = p.isPassenger();
        float stream = Mth.clamp(fwd * 0.12F + Math.max(0F, -vy) * 0.04F - Math.max(0F, vy) * 0.02F, -0.3F, 1.1F);   // vento: para trás ao correr, sobe ao cair
        float pitch = (float) Math.toRadians(pitchDeg), lean = 0F;
        if (swim) lean = swimA * (-90F - pitchDeg);
        else if (fly) { float f = p.getFallFlyingTicks() + pt; lean = Mth.clamp(f * f / 100F, 0F, 1F) * (-90F - pitchDeg); }
        // gravidade: cabeça olhando para cima/baixo e corpo inclinado (nado/elytra) não deixam a mecha presa na cabeça
        float tx = Mth.clamp(-stream + 0.6F * (float) Math.toRadians(lean) + (swim ? -0.25F : 0F), -1.35F, 0.3F);
        float tz = Mth.clamp(side * 0.1F + Mth.wrapDegrees(p.yHeadRot - p.yHeadRotO) * 0.015F, -0.6F, 0.6F);
        // brincos (grupos dangle_*): mola mais dura e menos amortecida que a do cabelo/cauda (leves e saltitantes). Alvo = vento + cabeça virando + passada.
        float yawKick = Mth.wrapDegrees(p.yHeadRot - p.yHeadRotO);
        float te = Mth.clamp(tx * 0.9F + (float) Math.sin(age * (p.isSprinting() ? 0.9F : 0.6F)) * 0.10F * Math.min(1F, amount), -1.1F, 0.35F);   // a passada balança de leve
        float tez = Mth.clamp(side * 0.12F + yawKick * 0.05F, -0.9F, 0.9F);
        boolean sleeping = p.isSleeping();
        if (sleeping) { tx = 0F; tz = 0F; te = 0F; tez = 0F; }   // deitado: sem vento nem passada (o dormir em si é tratado no BbModel: rabo enrola, brincos caem para trás)
        float dvy = ph.hasVy ? vy - ph.lastVy : 0F; ph.lastVy = vy; ph.hasVy = true;   // pulo/queda/pouso: cada tick em que a velocidade vertical muda dá um tranco nas molas
        if (Math.abs(dvy) > 0.01F && !sleeping) { float kick = Mth.clamp(dvy, -12F, 12F); ph.jv += kick * 0.7F; ph.evx -= Math.abs(kick) * 0.35F; }
        if (p.hurtTime > 0 && ph.lastHurt == 0F) { ph.vx -= 5F; ph.vz += (p.getRandom().nextFloat() - 0.5F) * 8F; ph.evx -= 8F; ph.evz += (p.getRandom().nextFloat() - 0.5F) * 10F; }
        ph.lastHurt = p.hurtTime;
        int n = Math.max(1, (int) Math.ceil(dt / 0.008F)); float h = dt / n;
        // V17: same damped spring integrator, separate heavier mask state.
        if ("oni".equals(ModData.race(p))) {
            long tick = p.level().getGameTime();
            if (!ph.maskInit || tick - ph.maskTick > 10 || tick < ph.maskTick) {
                ph.maskInit = true; ph.maskTick = tick;
                ph.maskLastVy = vy; ph.maskLastFwd = fwd; ph.maskLastSide = side;
                ph.maskX = ph.maskZ = ph.maskVX = ph.maskVZ = 0F;
            } else if (tick != ph.maskTick) {
                ph.maskVX += Mth.clamp((vy - ph.maskLastVy) * .24F - (fwd - ph.maskLastFwd) * .38F, -3.5F, 3.5F);
                ph.maskVZ += Mth.clamp((side - ph.maskLastSide) * .32F, -2F, 2F);
                ph.maskLastVy = vy; ph.maskLastFwd = fwd; ph.maskLastSide = side; ph.maskTick = tick;
            }
            float mx = sleeping ? 0F : Mth.clamp(-fwd * .045F + (ground ? 0F : Math.max(0F, -vy) * .035F), -.55F, .45F);
            float mz = sleeping ? 0F : Mth.clamp(side * .045F + Mth.wrapDegrees(p.yBodyRot - p.yBodyRotO) * .012F, -.4F, .4F);
            for (int i = 0; i < n; i++) {
                ph.maskVX += (-55F * (ph.maskX - mx) - 6.5F * ph.maskVX) * h; ph.maskX += ph.maskVX * h;
                ph.maskVZ += (-55F * (ph.maskZ - mz) - 6.5F * ph.maskVZ) * h; ph.maskZ += ph.maskVZ * h;
            }
            ph.maskX = Mth.clamp(ph.maskX, -.85F, .75F); ph.maskZ = Mth.clamp(ph.maskZ, -.55F, .55F);
        }

        for (int i = 0; i < n; i++) {
            ph.vx += (-55F * (ph.x - tx) - 6.5F * ph.vx) * h; ph.x += ph.vx * h;
            ph.vz += (-55F * (ph.z - tz) - 6.5F * ph.vz) * h; ph.z += ph.vz * h;
            ph.evx += (-140F * (ph.ex - te) - 5F * ph.evx) * h; ph.ex += ph.evx * h;       // ~1,9 Hz, bem menos amortecido que cabelo/cauda
            ph.evz += (-140F * (ph.ez - tez) - 5F * ph.evz) * h; ph.ez += ph.evz * h;
            ph.jv += (-90F * ph.jb - 4.5F * ph.jv) * h; ph.jb += ph.jv * h;                  // mola vertical do pulo/pouso (~1,5 Hz, bem saltitante)
        }
        ph.x = Mth.clamp(ph.x, -1.5F, 0.4F); ph.z = Mth.clamp(ph.z, -0.8F, 0.8F);
        ph.ex = Mth.clamp(ph.ex, -1.2F, 0.5F); ph.ez = Mth.clamp(ph.ez, -0.9F, 0.9F); ph.jb = Mth.clamp(ph.jb, -0.9F, 1.0F);
        boolean moving = amount > 0.05F && !swim && !fly && !ride, air = !ground && !swim && !fly && !p.isInWater();
        float[] t = new float[BbModel.K_N];
        t[BbModel.K_WALK] = moving && ground && !p.isSprinting() ? Math.min(1F, amount * 1.5F) : 0F;
        t[BbModel.K_RUN] = moving && ground && p.isSprinting() ? Math.min(1F, amount * 1.5F) : 0F;
        t[BbModel.K_JUMP] = air && vy > 1F ? 1F : 0F;
        t[BbModel.K_FALL] = air && vy <= 1F ? 1F : 0F;
        t[BbModel.K_SWIM] = swim ? 1F : 0F; t[BbModel.K_CROUCH] = p.isCrouching() ? 1F : 0F; t[BbModel.K_FLY] = fly ? 1F : 0F;
        t[BbModel.K_RIDE] = ride ? 1F : 0F; t[BbModel.K_SLEEP] = p.isSleeping() ? 1F : 0F;
        float k = Math.min(1F, dt * 8F);
        for (int i = 0; i < ph.w.length; i++) ph.w[i] += (t[i] - ph.w[i]) * k;                // troca suave entre animações
        // RABO (com animação própria, ex.: Draconato): virar para a direita joga o rabo para a esquerda e vice-versa, com inércia (mola), e a onda sobe da base até a ponta
        float yawNow = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);                         // o rabo sai do QUADRIL: segue o giro do corpo (não só da cabeça)
        if (!ph.hasYaw) { ph.lastYaw = yawNow; ph.hasYaw = true; }
        if (dt > 0.004F) { float raw = Mth.wrapDegrees(yawNow - ph.lastYaw) / dt; ph.lastYaw = yawNow; ph.rate += (raw - ph.rate) * Math.min(1F, dt * 14F); }
        float tu = Mth.clamp(-ph.rate * 0.0045F, -0.9F, 0.9F);                             // CORRIGIDO: o rabo fica para TRÁS do giro (antes ia para o mesmo lado)
        for (int i = 0; i < n; i++) { ph.tv += (-70F * (ph.ty - tu) - 7F * ph.tv) * h; ph.ty += ph.tv * h; }
        ph.ty = Mth.clamp(ph.ty, -1.1F, 1.1F);
        ph.th[ph.hp] = ph.ty; ph.td[ph.hp] = dt; ph.hp = (ph.hp + 1) % ph.th.length;
        float[] tailY = new float[12];
        for (int i = 0; i < tailY.length; i++) tailY[i] = tailAt(ph, i * 0.045F) * 0.13F;
        if ("demon".equals(ModData.race(p))) for (int i = 0; i < tailY.length; i++) tailY[i] += DemonMotion.tail(p.getId(), i);   // cauda participa das habilidades
        float dodge = PhantomReflexFx.dodgeWeight(p, pt);   // evasão: as nove caudas chicoteiam para um lado, em onda
        if (dodge > 0F) for (int i = 0; i < tailY.length; i++) tailY[i] += dodge * (0.08F + 0.012F * i);
        float speed = Mth.clamp((float) Math.sqrt(dx * dx + dz * dz + Math.pow(p.getY() - p.yo, 2)) * 20F / (fly ? 20F : 5F), 0F, 1F);
        float[] goal = { p.isInWater() ? 1F : 0F, swim || fly ? 1F : 0F, speed, Mth.clamp(vy / 8F, -1F, 1F), p.getAttackAnim(pt), ride ? 1F : 0F };
        for (int i = 0; i < goal.length; i++) ph.fx[i] += (goal[i] - ph.fx[i]) * Math.min(1F, dt * (i == 4 ? 20F : 6F));
        return BbModel.Anim.of(getParentModel(), age, amount).fx(ph.fx).phys(ph.x, ph.z, ph.w).dangle(ph.ex, ph.ez).maskSpring(ph.maskX, ph.maskZ).motion(ph.jb).tail(tailY).race(ModData.race(p)).fold("kitsune".equals(ModData.race(p)) ? etherealms.races.race.KitsuneTails.progress(p, p.level().getGameTime() + pt) : 0F).raise("kitsune".equals(ModData.race(p)) ? NinefoldFx.raise(p.getId(), p.level().getGameTime() + pt) : 0F);
    }

    /**
     * BOTE do felino: pose de avanço (tronco para frente, braços esticados com as garras, pernas em passada).
     * Chamado pelo PlayerModelMixin LOGO DEPOIS do setupAnim do jogo: assim a skin ORIGINAL do jogador (que já não é escondida) e as camadas do mod usam a mesma pose.
     */
    public static void applyPounce(AbstractClientPlayer p, PlayerModel<?> m) {
        String race = ModData.race(p);
        // x/z da cabeça e do tronco não são zerados pelo jogo e o modelo é compartilhado: sem isto um "+=" arranca a cabeça até reiniciar.
        m.head.x = 0F; m.head.z = 0F; m.body.x = 0F; m.body.z = 0F; m.hat.x = 0F; m.hat.z = 0F; m.jacket.x = 0F; m.jacket.z = 0F;
        // PlayerRenderer resets visibility for each player. Armor has its own model.
        String shown=PREVIEW!=null && p==Minecraft.getInstance().player ? PREVIEW.race() : race;
        if (("slime".equals(shown) || "celestial".equals(shown)) && dataOf(p)!=null) m.setAllVisible(false);
        if (("satyr".equals(shown) || "naga".equals(shown) || ("merling".equals(shown) && p.isInWater())) && !p.isInvisible() && dataOf(p)!=null) {
            m.leftLeg.visible=m.rightLeg.visible=m.leftPants.visible=m.rightPants.visible=false;
        }
        if ("merling".equals(shown) && p.isInWater() && dataOf(p) != null) {          // Tritão na água é SEREIA: braços quietos ao lado do corpo (sem braçadas), só um balanço leve
            float t = p.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            m.rightArm.xRot = Mth.sin(t * .09F) * .05F; m.rightArm.yRot = 0F; m.rightArm.zRot = .12F + Mth.sin(t * .07F) * .03F;
            m.leftArm.xRot = Mth.sin(t * .09F + 1.3F) * .05F; m.leftArm.yRot = 0F; m.leftArm.zRot = -.12F - Mth.sin(t * .07F + 1.3F) * .03F;
            m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
        }
        if (WaterTridentFx.holding(p.getId())) {                                  // Tridente de Água na mão: braço direito erguido, pronto para arremessar
            m.rightArm.xRot = m.rightArm.xRot * 0.5F - Mth.PI; m.rightArm.yRot = 0F; m.rightSleeve.copyFrom(m.rightArm);
        }
        ImpPet.apply(p, m);   // carinho no diabrete (todas as raças)
        ImpFriend.apply(p, m);   // toque / risada com o diabrete (todas as raças)
        GrappleFx.pose(p, m);    // Gancho Mecânico: braço principal aponta para o gancho
        m.head.zRot = 0F; m.body.zRot = 0F;   // o jogo NÃO zera o roll de cabeça/tronco a cada quadro: sem isto o "+=" das poses acumulava e a cabeça ficava torta depois
        if ("satyr".equals(race)) {
            float s = etherealms.races.race.SatyrDashState.elapsed(p.getId());
            float t = s>=0 ? s : PeakLeapMotion.time(p);
            if (t>=0) PeakLeapMotion.pose(m,t,p.getId(),s>=0);
            return;
        }
        if ("oni".equals(race)) {
            float z = etherealms.races.race.SmashState.elapsed(p.getId());
            if (z >= 0F && z <= SmashMotion.LEN) { SmashMotion.apply(m, z); return; }                                      // GRITO DE FÚRIA do Oni (skill "oni_mask"): pose no esqueleto do próprio jogador (ver MaskMotion)
            float r = etherealms.races.race.MaskState.elapsed(p.getId());
            if (r >= 0F) MaskMotion.apply(m, r);
            else { float o = etherealms.races.race.MaskState.takeoff(p.getId()); if (o >= 0F) MaskMotion.applyOff(m, o); }   // tirar a máscara
            return;
        }
        if ("kitsune".equals(race)) { PhantomReflexFx.pose(p, m); NinefoldFx.pose(p, m); return; }
        if ("draconian".equals(race)) {
            float b = etherealms.races.race.BreathState.elapsed(p.getId());
            if (b >= 0F) { DragonMotion.breath(m, b); return; }                                                        // SOPRO DE FOGO do Draconato (ver DragonMotion)
            var cv = etherealms.races.race.CrystalState.get(p.getId());
            float sc = cv == null || cv.endAt != 0 ? -1F : cv.age();
            if (sc >= 0F && sc < .65F) DragonMotion.scales(m, sc * (etherealms.races.race.ScaleState.GROW_LEN / .65F));              // gesto discreto enquanto as escamas crescem
            return;
        }
        if ("demon".equals(race)) {   // CORRENTES DO INFERNO / PORTAL PROFANO: corpo inteiro (ver DemonMotion)
            float d = etherealms.races.race.DemonState.elapsed(p.getId());
            if (d >= 0F) DemonMotion.apply(m, etherealms.races.race.DemonState.kind(p.getId()), d);
            return;
        }
        if ("celestial".equals(race)) { CelestialOverload.limbs(p, m); return; }   // SOBRECARGA CRÍTICA (Z segurado): corpo inteiro (ver CelestialOverload)
        if (!"feline".equals(race)) return;
        float s = PounceState.elapsed(p.getId());
        if (s >= 0F) PounceMotion.apply(m, s);   // corpo inteiro: agacha, salta, golpeia com a direita e depois com a esquerda, pousa (ver PounceMotion)
    }

    /** Raça do jogador (vem do dado sincronizado pelo servidor: vale para qualquer jogador). */
    static String raceOf(AbstractClientPlayer p) {
        String r = ModData.race(p);
        if (!r.isEmpty() && NAMED.add(r)) { Races.Race rr = Races.get(r); if (rr != null) RaceModels.name(r, Races.name(rr).getString()); }   // o nome mostrado também vale para achar a pasta do modelo
        return r;
    }

    private static final Map<ResourceLocation, Boolean> HAT_OPAQUE = new HashMap<>();
    /** Tritão na água: cauda ondula de cima para baixo (batida de golfinho), da base até a nadadeira. Parado/andando = devagar e suave; nadando rápido = mais rápido e mais forte. */
    private static final String[] MER_SEG = {"agua_cauda_1", "agua_cauda_2", "agua_cauda_3", "agua_cauda_4", "agua_cauda_5", "agua_cauda_caudal"};
    private static final float[] MER_AMP = {3F, 5F, 7F, 9F, 11F, 16F};   // graus: a ponta mexe mais que a base
    private static final String[] WINGS = {"Right_Wing_Upper", "Right_Wing_Lower", "Left_Wing_Upper", "Left_Wing_Lower"};
    private static final Map<Integer, float[]> FAIRY = etherealms.races.client.render.EntityMaps.track(new HashMap<>());   // id -> {fase, último tempo, para trás, amplitude, frequência, inclinação}
    private static final float[] FAIRY_OUT = new float[5];
    /** Asas da Fada: PARADA balançam devagar; ANDANDO vão um pouco para trás, CORRENDO mais; NO AR (voando/planando) batem rápido e forte.
     *  Tudo suavizado (sem tranco ao trocar). Devolve {batida de cima, batida de baixo, para trás, inclinação} em graus. */
    private static float[] fairyWings(AbstractClientPlayer p, float amount, float pt) {
        float[] s = FAIRY.computeIfAbsent(p.getId(), k -> new float[10]);   // + {para frente, fim do impulso, velocidade do último tick, último tick}
        float t = p.tickCount + pt, dt = s[1] == 0F ? 0F : Mth.clamp(t - s[1], 0F, 3F); s[1] = t;
        boolean glide = p.isFallFlying();
        if (glide && p.tickCount != (int) s[9]) {                                          // impulso do FOGUETE: o foguete fica preso no jogador enquanto empurra
            s[9] = p.tickCount;                                                            // (1 busca por tick, só planando: leve)
            if (!p.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, p.getBoundingBox().inflate(1.0)).isEmpty())
                s[7] = t + 8F;                                                             // bate forte enquanto o foguete empurra (+0,4 s)
        }
        boolean boost = glide && t < s[7];
        boolean air = !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isFallFlying();
        boolean flying = air && (p.getAbilities().flying || p.getDeltaMovement().y > -0.6);
        float walk = Mth.clamp(amount * 1.6F, 0F, 1F);
        // PLANANDO (elytra): asas bem abertas, em V, pontas para a frente (para a cabeça), batendo devagar e de leve.
        // FOGUETE: batidas fortes e rápidas, varrendo para trás.
        float back = boost ? 30F : glide ? 20F : flying ? 14F : p.isSprinting() ? 34F * walk : 18F * walk;   // para trás (planando = V)
        float amp = boost ? 42F : glide ? 14F : flying ? 34F : 5F + 3F * walk;
        float hz = boost ? 1.45F : glide ? .55F : flying ? .95F : .09F + .06F * walk;
        float tilt = boost ? 6F : glide ? 0F : flying ? 10F : p.isSprinting() ? 8F * walk : 3F * walk;
        float fwd = boost ? 0F : glide ? 18F : 0F;                                        // pontas para a frente
        float k = 1F - (float) Math.pow(.82, dt);
        s[2] += (back - s[2]) * k; s[3] += (amp - s[3]) * k; s[4] += (hz - s[4]) * k; s[5] += (tilt - s[5]) * k; s[6] += (fwd - s[6]) * k;
        s[0] += s[4] * dt;
        FAIRY_OUT[0] = Mth.sin(s[0]) * s[3]; FAIRY_OUT[1] = Mth.sin(s[0] - .55F) * s[3] * .85F; FAIRY_OUT[2] = s[2]; FAIRY_OUT[3] = s[5]; FAIRY_OUT[4] = s[6];
        if (FAIRY.size() > 64) FAIRY.keySet().removeIf(id -> id != p.getId() && (p.level().getEntity(id) == null));
        return FAIRY_OUT;
    }
    private static final Map<Integer, float[]> MER = etherealms.races.client.render.EntityMaps.track(new HashMap<>());   // id -> {fase, último tempo, velocidade suavizada, último tick, dobra alvo x6, dobra atual x6}
    private static final float[] MER_LEN = {4.8F, 6.4F, 6.4F, 6.2F, 5.8F, 6.5F};   // px: comprimento de cada segmento (pivô até o próximo; o último = nadadeira)
    /** COLISÃO da cauda: percorre os segmentos no mundo, da base até a ponta; o que entraria num bloco sólido dobra para trás (até deitar no chão). */
    private static void merlingCollide(AbstractClientPlayer p, float pt, float[] out) {
        var lv = p.level();
        float yaw = Mth.lerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);                                    // frente do corpo (as costas = -frente)
        float phi = p.getSwimAmount(pt) * (90F + p.getXRot()) * Mth.DEG_TO_RAD;         // nadando deitado: o corpo tomba para a frente
        double x = Mth.lerp(pt, p.xo, p.getX()), y = Mth.lerp(pt, p.yo, p.getY()), z = Mth.lerp(pt, p.zo, p.getZ());
        double hip = 12.0 / 16.0;
        x += fx * Math.sin(phi) * hip; z += fz * Math.sin(phi) * hip; y += Math.cos(phi) * hip;   // quadril (base da cauda)
        float acc = phi;                                                                  // ângulo a partir de "para baixo", para trás = positivo
        for (int i = 0; i < 6; i++) {
            float bend = 0F;
            for (; bend <= 110F; bend += 10F) {
                float th = acc + bend * Mth.DEG_TO_RAD;
                double len = MER_LEN[i] / 16.0, dx = -fx * Math.sin(th), dz = -fz * Math.sin(th), dy = -Math.cos(th);
                if (!solidAt(lv, x + dx * len, y + dy * len, z + dz * len) && !solidAt(lv, x + dx * len * .5, y + dy * len * .5, z + dz * len * .5)) break;
            }
            bend = Math.min(bend, 110F);
            if (acc / Mth.DEG_TO_RAD + bend > 105F) bend = Math.max(0F, 105F - acc / Mth.DEG_TO_RAD);   // no máximo deitada (um pouco para cima), nunca enrola
            out[i] = bend;
            acc += bend * Mth.DEG_TO_RAD;
            double len = MER_LEN[i] / 16.0;
            x += -fx * Math.sin(acc) * len; z += -fz * Math.sin(acc) * len; y += -Math.cos(acc) * len;
        }
    }
    private static boolean solidAt(net.minecraft.world.level.Level lv, double x, double y, double z) {
        net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(x, y, z);
        var sh = lv.getBlockState(bp).getCollisionShape(lv, bp);
        if (sh.isEmpty()) return false;
        double lx = x - bp.getX(), ly = y - bp.getY(), lz = z - bp.getZ();
        for (var b : sh.toAabbs()) if (lx >= b.minX && lx <= b.maxX && ly >= b.minY - .02 && ly <= b.maxY + .02 && lz >= b.minZ && lz <= b.maxZ) return true;
        return false;
    }
    private static void merlingTail(AbstractClientPlayer p, BbModel.Anim an, float pt) {
        float now = p.tickCount + pt;
        float[] st = MER.computeIfAbsent(p.getId(), k -> new float[16]);
        if (st[1] == 0F) st[1] = now;
        float dt = Mth.clamp(now - st[1], 0F, 3F); st[1] = now;
        var v = p.getDeltaMovement();
        float target = Mth.clamp((float) v.length() / 0.28F, 0F, 1F);                 // 0 = parado | 1 = nadando rápido
        st[2] += (target - st[2]) * Math.min(1F, dt * 0.15F);                            // acelera/desacelera aos poucos, sem tranco
        float s = st[2];
        float hz = 0.35F + 1.45F * s;                                                     // batidas por segundo
        st[0] = (st[0] + dt / 20F * hz * Mth.TWO_PI) % (Mth.TWO_PI * 64F);
        float amp = 0.55F + 0.7F * s;
        if (st[3] != p.tickCount) { st[3] = p.tickCount; float[] tg = new float[6]; merlingCollide(p, pt, tg); System.arraycopy(tg, 0, st, 4, 6); }   // 1 vez por tick
        float k = Math.min(1F, dt * 0.5F);                                                // dobra/desdobra suave (sem estalar)
        boolean touching = false;
        for (int i = 0; i < MER_SEG.length; i++) {
            st[10 + i] += (st[4 + i] - st[10 + i]) * k;
            if (st[4 + i] > 0F) touching = true;
            float wave = Mth.sin(st[0] - i * 0.78F) * MER_AMP[i] * amp * (touching ? 0.35F : 1F);   // encostada no chão: ondula menos
            an.bone(MER_SEG[i], wave - st[10 + i], 0F, 0F, 0F, 0F, 0F, 1F);              // negativo = para trás
        }
        if (MER.size() > 64) MER.keySet().removeIf(id -> p.level().getEntity(id) == null);
    }
    private static final float[] HIDE_BONE = {0F, 0F, 0F, 0F, 0F, 0F, 0F};   // escala 0 = osso escondido (só leitura)

    /**
     * Raio interno da corda: cabeça 4,0; camada hat 4,5 só se ela estiver ligada e opaca; capacete 5,0.
     * Folga de 0,02 para a face não brigar com a pele. O capacete vanilla usa deformação 1,0.
     */
    private static float oniCordInner(AbstractClientPlayer p) {
        float outer = 4.0F;
        if (p.isModelPartShown(PlayerModelPart.HAT) && hatOpaque(p)) outer = 4.5F;
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.isEmpty() && head.getItem() instanceof ArmorItem) outer = 5.0F;
        return outer + 0.02F;
    }

    private static boolean hatOpaque(AbstractClientPlayer p) {
        ResourceLocation id = p.getSkin().texture();
        Boolean known = HAT_OPAQUE.get(id);
        if (known != null) return known;
        Boolean read = readHat(id);
        if (read == null) return true;   // skin ainda ilegível: a corda fica por fora da hat, sem atravessar
        HAT_OPAQUE.put(id, read);
        return read;
    }

    private static Boolean readHat(ResourceLocation id) {
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isPresent()) try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) { return hatAlpha(img); }
        } catch (Exception ignored) {}
        try {
            String path = id.getPath();
            int slash = path.lastIndexOf('/');
            String hash = slash >= 0 ? path.substring(slash + 1) : path;
            if (hash.length() > 2) {
                Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("skins").resolve(hash.substring(0, 2)).resolve(hash);
                if (Files.isRegularFile(file)) try (InputStream in = Files.newInputStream(file); NativeImage img = NativeImage.read(in)) { return hatAlpha(img); }
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Camada hat da skin 64x64: topo e laterais em x 32..63, y 0..15. Skin 64x32 não tem hat. */
    private static boolean hatAlpha(NativeImage img) {
        if (img.getHeight() < 64 || img.getWidth() < 64) return false;
        for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) if ((img.getPixelRGBA(x, y) >>> 24) > 16) return true;
        return false;
    }

    /** Escolhas de cor/opções + a raça; null se a raça não tem modelo (skin normal). */
    /** Tela de criação: aparência ainda não salva que o boneco do jogador mostra (null = usa o dado real). Só vale para o jogador local e raças de acessório. */
    public static Customization.Data PREVIEW;
    public static boolean PREVIEW_NAGA;
    public static boolean nagaMenu(AbstractClientPlayer p) {
        return PREVIEW_NAGA && PREVIEW != null && "naga".equals(PREVIEW.race()) && p == Minecraft.getInstance().player;
    }

    public static boolean PREVIEW_MASK;   // só na tela de criação: mostra a máscara do Oni no rosto

    public static boolean shape(AbstractClientPlayer p,String id) {
        String shown=PREVIEW!=null && p==Minecraft.getInstance().player ? PREVIEW.race() : ModData.race(p);
        return id.equals(shown) && RaceModels.has(id);
    }

    // A prévia pode mostrar ambos os estados. No mundo a água é a única fonte da forma.
    public static float aquatic(AbstractClientPlayer p) {
        if (!shape(p,"merling") || dataOf(p)==null) return 0;
        if (PREVIEW!=null && p==Minecraft.getInstance().player) return PREVIEW.style()==2 ? 1F : 0F;
        Phys ph=PHYS.computeIfAbsent(p,k->new Phys());
        long now=System.nanoTime();
        float target=p.isInWaterOrBubble() ? 1F : 0F;
        float step=(now-ph.aquaticTime)/380_000_000F;
        ph.aquatic=ph.aquaticTime==0 ? target : Mth.approach(ph.aquatic,target,step);
        ph.aquaticTime=now;
        return ph.aquatic*ph.aquatic*(3-2*ph.aquatic);
    }

    private static boolean fixedShape(String id) { return "slime".equals(id) || "naga".equals(id); }

    /** Modelo do Celestial escolhido (1..5 = AL-01..AL-05); 0 = não é Celestial. Usado pelo colar para encaixar no peitoral certo. */
    public static int celestialModel(AbstractClientPlayer p) { Customization.Data d = dataOf(p); return d != null && "celestial".equals(d.race()) ? Math.max(1, Math.min(5, d.style())) : 0; }
    static Customization.Data dataOf(AbstractClientPlayer p) {
        if (PREVIEW != null && p == Minecraft.getInstance().player) return RaceModels.overlay(PREVIEW.race()) && RaceModels.has(PREVIEW.race()) && (PREVIEW.modSkin() || fixedShape(PREVIEW.race()) || "celestial".equals(PREVIEW.race())) ? PREVIEW : null;
        String race = raceOf(p);
        if (race.isEmpty() || !RaceModels.has(race)) return null;
        Customization.Data cd = p.getData(ModData.CUSTOM);
        if (fixedShape(race) || "celestial".equals(race)) return race.equals(cd.race()) ? cd : cd.withRace(race);
        if (RaceModels.overlay(race)) return cd.modSkin() ? cd : null;   // modelo de acessórios (orelhas/cauda): só aparece com "Skin do mod" ligada
        return cd.modSkin() ? cd : null;                     // skin do mod desligada => skin própria do jogador                    // raça não vazia => o dado existe e já traz essa raça (sem criar cópia a cada chamada)
    }

    public static boolean isDwarf(AbstractClientPlayer p) { Customization.Data d = dataOf(p); return d != null && SkinFit.uses(d.race()); }

    /** Chamado pelo mixin de getSkin: devolve a skin trocada ou null para deixar a original. */
    public static PlayerSkin override(AbstractClientPlayer p, PlayerSkin orig) {
        Customization.Data d = dataOf(p);
        if (etherealms.races.race.CrystalState.get(p.getId()) != null && "draconian".equals(ModData.race(p))
                && (PREVIEW == null || p != Minecraft.getInstance().player || "draconian".equals(PREVIEW.race()))) {
            var colors = d != null ? d : p.getData(ModData.CUSTOM);
            return HardenedSkin.apply(p, orig, colors.skin());
        }
        if (d != null && ("slime".equals(d.race()) || "celestial".equals(d.race())))
            return new PlayerSkin(RaceModels.blankSkin(), null, null, null, orig.model(), true);
        if (d == null || RaceModels.overlay(d.race())) return null;   // acessórios: skin original intacta (null = o mixin não mexe)
        Minecraft mc = Minecraft.getInstance();
        // Mão em 1ª pessoa = desenhada no passe do MUNDO (sólido: skin transparente ficaria PRETA). Dentro do passe de TELA (inventário E, criativo, ESC, criação...) o boneco é desenhado por nós: skin transparente.
        boolean hand = p == mc.player && !SCREEN_PASS && mc.options.getCameraType().isFirstPerson()
                && !BardRecitalFx.externalView();
        if (SkinFit.uses(d.race())) {
            SkinFit.ORIGINAL.put(p, orig);
            if (hand) return null;                       // 1ª pessoa do anão: a mão normal, com a skin do jogador
        }
        ResourceLocation tex = hand ? RaceModels.armSkin(d) : RaceModels.blankSkin();
        return new PlayerSkin(tex, null, orig.capeTexture(), orig.elytraTexture(), PlayerSkin.Model.WIDE, true);
    }

    /** 1ª pessoa: no lugar da mão do jogo, desenha o(s) braço(s) do MODELO da raça (mesma textura, cores e roupa escolhidas no menu). */
    public static void onArm(RenderArmEvent e) {
        AbstractClientPlayer p = e.getPlayer();
        Customization.Data d = dataOf(p);
        if (d == null || SkinFit.uses(d.race())) return;
        if ("slime".equals(d.race())) { e.setCanceled(true); return; }
        BbModel m = RaceModels.model(d);
        boolean right = e.getArm() == HumanoidArm.RIGHT, overlay = RaceModels.overlay(d.race()) && !"celestial".equals(d.race());
        if (m == null || (!overlay && !m.hasArm(right))) return;          // sem modelo/braço: fica a mão normal (com a cor do braço)
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        try {
            ps.translate(0F, 1.501F, 0F);                                // mesma conversão do corpo, mas no espaço da mão do jogo (sem o flip da entidade)
            ps.scale(1F / 16F, -1F / 16F, 1F / 16F);
            VertexConsumer vc = e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(RaceModels.tex(d)));
            if (!overlay || m.hasArm(right)) m.renderArm(ps, vc, e.getPackedLight(), OverlayTexture.NO_OVERLAY, d, right);   // acessório de braço (ex.: punho peludo do lince)
            float s = PounceState.elapsed(p.getId());
            if (s >= 0F) {                                               // bote em 1ª pessoa: garras na mão (modelo Feline_Pounce), crescendo/recolhendo no tempo da animação
                BbModel fx = RaceModels.fxModel(d.race());
                if (fx != null && fx.hasArm(right)) fx.renderArm(ps, e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(RaceModels.fxTex(d.race()))), e.getPackedLight(), OverlayTexture.NO_OVERLAY, d, right, BbModel.Anim.idle(0).at(s));
            }
            float sc = "draconian".equals(d.race()) ? etherealms.races.race.ScaleState.clock(p.getId()) : -1F;   // escamas 3D nas mãos/braços, crescendo da mão para o ombro
            if (sc > 0F) {
                BbModel fx = RaceModels.fxModel(d.race());
                if (fx != null && fx.hasArm(right)) fx.renderArm(ps, e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(RaceModels.fxTex(d.race()))), e.getPackedLight(), OverlayTexture.NO_OVERLAY, d, right, BbModel.Anim.idle(0).at(sc));
            }
            if (!overlay) e.setCanceled(true);                           // modelo de corpo inteiro troca a mão; acessório NÃO: a mão (e a skin) do jogador é a normal
        } catch (Exception ex) { RaceModels.fail(d.race(), ex); }
        finally { ps.popPose(); }
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float pt, float age, float headYaw, float headPitch) {
        Customization.Data d = dataOf(p);
        if (d == null || p.isInvisible()) return;
        BbModel m = RaceModels.model(d);
        if (m == null) return;
        // (o buffer do modelo só é pedido DEPOIS da camada de escamas: pedir outro RenderType invalida o buffer anterior e o modelo dava erro e sumia)
        // A boca da investida fica desativada. skill_presas.bbmodel segue editável.
        if ("celestial".equals(d.race()) && !SCREEN_PASS) CelestialRepair.render(ps, buf, light, p, getParentModel(), pt);
        if (!SCREEN_PASS && WaterTridentFx.holding(p.getId())) { ps.pushPose(); getParentModel().rightArm.translateAndRotate(ps); WaterTridentFx.renderInArm(ps, buf, p, pt); ps.popPose(); }   // Tridente de Água preso na mão (antes do buffer do modelo)   // drones da Autorreparação (antes do buffer do modelo)
        ResourceLocation body = "naga".equals(d.race()) ? NagaColors.texture(p.getUUID(), d, m) : RaceModels.tex(d);
        VertexConsumer vc = buf.getBuffer("slime".equals(d.race()) || "fairy".equals(d.race())
            ? RenderType.entityTranslucent(body) : RenderType.entityCutoutNoCull(body));
        ps.pushPose();
        try {
            if ("unicorn".equals(d.race())) {
                // Steve e Alex compartilham o pivô da cabeça em (0,24,0) no Blockbench.
                // A matriz vanilla já inclui posição, rotação e escala. Aplicá-la uma única vez.
                getParentModel().head.translateAndRotate(ps);
                ps.scale(1F/16F,-1F/16F,1F/16F);
                ps.translate(0F,-24F,0F);
                m.render(ps,vc,light,LivingEntityRenderer.getOverlayCoords(p,0F),d,BbModel.Anim.NONE);
                return;
            }
            ps.translate(0F, 1.501F, 0F);                 // pés do jogador
            ps.scale(1F / 16F, -1F / 16F, 1F / 16F);      // pixels do Blockbench (Y para cima); o Z fica igual ao do vanilla: frente (norte, -Z) = frente do jogador
            // menu de criação: o jogo fica pausado (tickCount parado) e a animação do rabo congelava; na prévia o relógio vem do tempo real (24000 é múltiplo de 40 = 2 s do ciclo)
            float aAge = PREVIEW != null && p == Minecraft.getInstance().player ? (float) ((System.currentTimeMillis() / 50.0) % 24000.0) : age;
            BbModel.Anim an = fixedShape(d.race()) ? null : animOf(p, aAge, amount, pt);
            boolean moving=amount>.06f && !p.isPassenger();
            float attack=p.getAttackAnim(pt);
            switch (d.race()) {
                case "satyr" -> {
                    // The overlay must follow the vanilla skin at head and hips.
                    // The BBModel owns only the articulated leg rotations and tail.
                    Phys ph = PHYS.get(p);
                    boolean vanillaPose = p.isInWater() || p.getSwimAmount(pt) > .1F
                        || p.isPassenger() || p.isFallFlying() || p.isSleeping()
                        || p.getAbilities().flying;
                    boolean jumping = !p.onGround() && !vanillaPose;
                    if (!jumping) ph.satyrJumpStart = Float.NaN;
                    else if (Float.isNaN(ph.satyrJumpStart) || aAge < ph.satyrJumpStart)
                        ph.satyrJumpStart = aAge;
                    if (vanillaPose) {
                        ph.satyrTarget = -1;
                        an.playOnPose("idle", aAge / 20F, true);
                    } else {
                        float customHip;
                        float dashTime = etherealms.races.race.SatyrDashState.elapsed(p.getId());
                        float leap = PeakLeapMotion.time(p);
                        if (dashTime >= 0F) {
                            int target = p.isCrouching() ? (moving ? 4 : 3) : !moving ? 0 : p.isSprinting() ? 2 : 1;
                            customHip = satyrLocomotion(ph, an, target, aAge);
                            float w = etherealms.races.race.SatyrDashState.weight(dashTime);
                            // Reweight the locomotion layers before adding the non-looping skill.
                            an.mix(ph.satyrWeights[target] * (1F-w));
                            for (int i=0; i<5; i++) if (i != target && ph.satyrWeights[i]>0F)
                                an.layer(SATYR_LOCOMOTION[i], i == 3 ? 0F : aAge/20F, ph.satyrWeights[i]*(1F-w), true);
                            an.layer(etherealms.races.race.SatyrDashState.clip(p.getId()), dashTime, w, false);
                            an.peakHead=true;
                            an.v[7]=an.v[8]=an.v[9]=0;
                            customHip = customHip*(1F-w)+w;
                        } else if (leap >= 0F) {
                            int target = !moving ? 0 : p.isSprinting() ? 2 : 1;
                            customHip = satyrLocomotion(ph,an,target,aAge);
                            float w = PeakLeapMotion.overlay(an,leap,ph.satyrWeights,target,aAge,p.getId());
                            customHip = customHip*(1-w)+w;
                        } else if (jumping || attack > 0F) {
                            ph.satyrTarget = -1;
                            an.playOnPose(jumping ? "jump" : "attack",
                                jumping ? Math.min(1F, (aAge - ph.satyrJumpStart) / 20F) : attack * .7F, false);
                            customHip = 1F;
                        } else {
                            int target = p.isCrouching() ? (moving ? 4 : 3)
                                : !moving ? 0 : p.isSprinting() ? 2 : 1;
                            customHip = satyrLocomotion(ph, an, target, aAge);
                        }
                        // Preserve crouch compensation and fade vanilla hip rotations with the custom clips.
                        if (p.isCrouching() && !jumping) {
                            for (int part = 4; part <= 5; part++) an.v[part * 6 + 1] -= 1.0F;
                        }
                        for (int part = 4; part <= 5; part++)
                            for (int axis = 3; axis < 6; axis++) an.v[part * 6 + axis] *= 1F - customHip;
                    }
                }
                case "celestial" -> {
                    an.playOnPose("acessorios_idle",aAge/20F,true);
                    an.robotHelmet=p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ArmorItem;
                    an.robotChest=p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem;
                    an.robotLegs=p.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof ArmorItem;
                    an.robotBoots=p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof ArmorItem;
                }
                case "merling" -> {
                    float wet=aquatic(p);
                    an.playOnPose("nadar",aAge/20F,true).mix(wet);
                    float swim=PREVIEW==null ? p.getSwimAmount(pt) : 0;
                    an.bone("tritao_forma_aquatica_agua",65F*swim,0,0,0,0,0,wet);
                    an.bone("terra_perna_dir",0,0,0,0,6*wet,0,1-wet);
                    an.bone("terra_perna_esq",0,0,0,0,6*wet,0,1-wet);
                }
                case "fairy" -> {
                    boolean fly=PREVIEW==null && !p.onGround() && !p.isPassenger();
                    float beat=(float)Math.sin(aAge*(fly?.64F:.16F))*(fly?24F:6F);
                    float lower=(float)Math.sin(aAge*(fly?.64F:.16F)-.38F)*(fly?18F:4F);
                    an.bone("Right_Wing_Upper",0,-beat,0,0,0,0,1);
                    an.bone("Left_Wing_Upper",0,beat,0,0,0,0,1);
                    an.bone("Right_Wing_Lower",0,-lower,0,0,0,0,1);
                    an.bone("Left_Wing_Lower",0,lower,0,0,0,0,1);
                }
                case "vampire" -> {
                    float beat=5F*(float)Math.sin(aAge*.14F);
                    an.bone("ears1_Right_Wing",0,-beat,0,0,0,0,1);
                    an.bone("ears1_Left_Wing",0,beat,0,0,0,0,1);
                }
                case "naga" -> an=nagaMenu(p) ? NagaMenuPose.of(m) : GroundMotion.tail(p,m,aAge,pt,attack,getParentModel(),ps);
                case "slime" -> an=GroundMotion.slime(p,aAge);
            }
            if ("fairy".equals(d.race())) {                                                  // asas: batendo / para trás ao andar; Casulo Feérico: dobram e se recolhem
                float fw = CocoonFx.fold(p.getId(), pt);
                float[] wgA = fairyWings(p, amount, pt);
                for (int wi = 0; wi < 4; wi++) {
                    String wg = WINGS[wi];
                    float sd = wi < 2 ? 1F : -1F, lo = (wi & 1) == 1 ? 1F : 0F, live = 1F - fw;
                    float flap = wgA[lo > 0 ? 1 : 0];                                          // a de baixo acompanha atrasada
                    float yr = (-wgA[2] - flap) * sd * live - 78F * fw * sd;                   // para trás (velocidade) + batida
                    float xr = (wgA[3] * (lo > 0 ? .6F : 1F)) * live - 20F * fw * (lo > 0 ? -1F : 1F);   // inclina um pouco ao correr/voar
                    float zr = wgA[4] * (lo > 0 ? .55F : 1F) * sd * live;                        // planando: pontas para a frente
                    an.bone(wg, xr, yr, zr, 0F, 0F, 0F, 1F - .82F * fw);
                }
            }
            int ov = LivingEntityRenderer.getOverlayCoords(p, 0F);
            boolean oni = "oni".equals(d.race());                                              // Máscara Oni: guardada na presilha da cintura / no rosto (só aparece com a skill ativa)
            if (oni) {
                an.oniSlim = p.getSkin().model() == PlayerSkin.Model.SLIM;
                Phys ph = PHYS.get(p);
                float target = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty() && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).isEmpty() ? 0F : 1F;
                long now = System.nanoTime();
                if (ph != null) {
                    if (ph.oniFitTime == 0L) { ph.oniFit = target; ph.oniStart = target; ph.oniTarget = target; ph.oniFitTime = now; }
                    if (target != ph.oniTarget) { ph.oniStart = ph.oniFit; ph.oniTarget = target; ph.oniFitTime = now; }
                    float u = Mth.clamp((now - ph.oniFitTime) / 225000000F, 0F, 1F);
                    ph.oniFit = Mth.lerp(u * u * (3F - 2F * u), ph.oniStart, ph.oniTarget);
                    an.oniArmor = ph.oniFit;
                } else an.oniArmor = target;
                an.oniLegArmor = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).isEmpty() ? 0F : 1F;
                float cordTarget = oniCordInner(p);
                if (ph != null) {
                    if (ph.cordTime == 0L) { ph.cordR = cordTarget; ph.cordStart = cordTarget; ph.cordTarget = cordTarget; ph.cordTime = now; }
                    if (cordTarget != ph.cordTarget) { ph.cordStart = ph.cordR; ph.cordTarget = cordTarget; ph.cordTime = now; }
                    float cu = Mth.clamp((now - ph.cordTime) / 280000000F, 0F, 1F);
                    ph.cordR = Mth.lerp(cu * cu * (3F - 2F * cu), ph.cordStart, ph.cordTarget);
                    an.cordInner = ph.cordR;
                } else an.cordInner = cordTarget;
            }
            if (oni) {
                float kar = MaskState.peek(p.getId()), off = MaskState.takeoff(p.getId());
                an.karGlow = kar < 0F ? .55F : kar < .34F ? .55F : kar < .58F ? Mth.lerp((kar-.34F)/.24F,.55F,2.1F) : kar < .86F ? 2.1F : kar < 1.58F ? Mth.lerp((kar-.86F)/.72F,2.1F,0F) : 0F;
                if (off >= .88F) an.karGlow = off < 1.04F ? Mth.lerp((off-.88F)/.16F,0F,1.8F) : Mth.lerp(Mth.clamp((off-1.04F)/.16F,0F,1F),1.8F,.55F);
            }
            boolean pm = oni && PREVIEW_MASK && p == Minecraft.getInstance().player;   // prévia da criação
            BbModel.cordOn = oni && (pm || MaskState.cordShown(p.getId()));
            BbModel.maskOn = oni && (pm || MaskState.worn(p.getId())); BbModel.maskOff = !oni || (!pm && MaskState.stored(p.getId()));
            boolean ks = "kitsune".equals(d.race()) && !SCREEN_PASS;                              // Kitsune: pontas das caudas (chamas 2D) + preparação da Ruptura das Nove Caudas
            BbModel.TIPS = ks ? NinefoldFx.tips(p.getId()) : null;
            boolean drac = "draconian".equals(d.race());
            BbModel.breathOn = drac && etherealms.races.race.BreathState.mouthOpen(p.getId());                    // boca aberta com fogo só enquanto sopra
            if (BbModel.breathOn) {
                float bs = etherealms.races.race.BreathState.elapsed(p.getId());
                float open = Math.max(0F, Math.min(1F, (bs - .54F) / .11F));
                float close = Math.max(0F, Math.min(1F, (2.05F - bs) / .20F));
                float jaw = open * close;
                jaw = jaw * jaw * (3F - 2F * jaw);
                an.bone("breathon_mouth", 0F, 0F, 0F, 0F, 0F, 0F, .35F + .65F * jaw);
                an.bone("breathon_jaw", -12F * jaw, 0F, 0F, 0F, 0F, 0F, 1F);
            }
            // The lute layer renders the original racial arm geometry at both IK joints.
            if (LuteLayer.replacesArms(p,getParentModel()) && an!=BbModel.Anim.NONE)
                an.luteHalf=-1;
            boolean cel = "celestial".equals(d.race());
            if (cel) { CelestialDamage.pose(p, an, pt); CelestialRepair.pose(p, an, pt); CelestialOverload.pose(p, an, pt); }
            boolean probe = cel && !SCREEN_PASS && CelestialOverload.active(p.getId());              // Sobrecarga: lê do modelo onde estão o núcleo e as frestas (efeitos presos nas peças de verdade)
            if (probe) CelestialVfx.beginProbe(p);
            m.render(ps, vc, cel ? CelestialOverload.light(p, pt, light) : light, ov, d, an);   // (Celestial: a armadura acende com o núcleo na Sobrecarga) pose = a do esqueleto do jogador (agachar, nadar, montar, atacar...)
            if (cel && an.hasGlow()) { VertexConsumer gv = buf.getBuffer(RenderType.eyes(body)); an.glowPass(true); m.render(ps, gv, 0xF000F0, ov, d, an); an.glowPass(false); }   // 2 passes aditivos = brilho forte   // núcleo e peças da Sobrecarga BRILHAM (aditivo: aparece de dia também)
            if (probe) CelestialVfx.endProbe();
            int cst = cel ? CelestialRepair.overlayStage(p, CelestialDamage.stage(p)) : 0;
            if (cst > 0) {
                int fixedParts = CelestialRepair.repaired(p); float[][] keep = new float[CelestialRepair.PART.length][];   // partes já consertadas pelos drones: sem rachadura
                for (int k = 0; k < keep.length; k++) if ((fixedParts >> k & 1) != 0) keep[k] = an.swapBone(CelestialRepair.PART[k], HIDE_BONE);                                                                      // rachaduras e estrago da armadura por cima (mesma pose e UV), brilho das fendas sem sombra
                m.render(ps, buf.getBuffer(RenderType.entityTranslucent(CelestialDamage.DMG[cst])), light, ov, d, an);
                m.render(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(CelestialDamage.GLOW[cst])), 0xF000F0, ov, d, an);
                for (int k = 0; k < keep.length; k++) if ((fixedParts >> k & 1) != 0) an.swapBone(CelestialRepair.PART[k], keep[k]);
            }
            if (ks) { KitsuneTailFx.afterModel(p, buf, pt, an.fold); BbModel.TIPS = null; NinefoldFx.afterModel(p, buf, pt); }   // pozinho do recolher; TIPS só some depois do pó; chamas da Ruptura intactas
            float ms = oni ? MaskState.elapsed(p.getId()) : -1F;
            if (oni && ms < 0F) { float to = MaskState.takeoff(p.getId()); if (to >= 0F) ms = MaskState.LEN + to; }   // tirar: continua o MESMO clipe (3,4 s em diante: a máscara sai do rosto, encolhe e volta à cintura)
            if (ms >= 0F) {
                BbModel fxm = RaceModels.fxModel(d.race());
                if (fxm != null) {
                    BbModel.Anim fa = an.at(ms);
                    MaskPath.hold(fa, getParentModel(), ms);
                    fxm.render(ps, buf.getBuffer(RenderType.entityTranslucent(RaceModels.fxTex(d.race()))), 0xF000F0, ov, d, fa);
                }
            }
            float sc = drac ? etherealms.races.race.ScaleState.clock(p.getId()) : -1F;   // ARMADURA DE ESCAMAS: escamas 3D (Draconian_Skill_Animations.bbmodel) crescendo/recolhendo uma a uma
            if (sc > 0F) {
                BbModel fxs = RaceModels.fxModel(d.race());
                if (fxs != null) fxs.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(RaceModels.fxTex(d.race()))), light, ov, d, an.at(sc));
            }
            float s = PounceState.elapsed(p.getId());   // BOTE: garras nas mãos + cortes à frente (modelo separado: Feline_Pounce.bbmodel)
            if (s >= 0F) {
                BbModel fx = RaceModels.fxModel(d.race());
                if (fx != null) fx.render(ps, buf.getBuffer(RenderType.entityTranslucent(RaceModels.fxTex(d.race()))), 0xF000F0, ov, d, an.at(s));
            }
        } catch (Exception ex) { RaceModels.fail(d.race(), ex); }   // erro: desliga o modelo (skin normal volta) em vez de derrubar o jogo
        finally { ps.popPose(); }
    }
}
