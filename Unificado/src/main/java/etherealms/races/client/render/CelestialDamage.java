package etherealms.races.client.render;

import etherealms.races.EtherealmsRaces;
import java.util.HashMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * DEGRADAÇÃO das armaduras robóticas do Celestial (modelos AL-01..AL-05). Tudo no cliente, a partir da VIDA do jogador
 * (vida é sincronizada para quem está vendo, então os outros jogadores também enxergam o estrago):
 *  - estágio 0..5: quanto mais vida perdida, mais rachaduras (texturas textures/celestial/dmg_N + glow_N desenhadas por cima do modelo);
 *    curar (Autorreparação, comida...) fecha as rachaduras de novo;
 *  - cada armadura estraga do seu jeito (textura + partículas + peças): Guardião enferruja e solta porcas, Cavaleiro perde o banho dourado,
 *    as penas do elmo e as lâminas das asas, Executor racha em magma e pinga lava, Sentinela solta faíscas e o halo falha, Protótipo vaza óleo,
 *    solta vapor e perde a asa incompleta;
 *  - FÍSICA: peças soltas (crista, asas, tabardo, panos, halo, chapa solta, antena...) são pêndulos com mola: balançam com o movimento,
 *    com o pulo/pouso e com os golpes, e ficam mais frouxas e caídas a cada estágio;
 *  - ROBÔ: a partir do estágio 3 a cabeça (e no 5 os braços) dá trancos de pane, com estalo elétrico; a cada golpe saem faíscas e pedaços de metal com gravidade.
 */
public final class CelestialDamage {
    public static final ResourceLocation[] DMG = new ResourceLocation[6], GLOW = new ResourceLocation[6];
    static {
        for (int i = 1; i <= 5; i++) {
            DMG[i] = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/celestial/dmg_" + i + ".png");
            GLOW[i] = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/celestial/glow_" + i + ".png");
        }
    }

    /** Tipo de física: METAL = peça rígida presa (só um tranco curto e firme), ASA = asa mecânica (varre para trás e cai com o estrago),
     *  PANO = tecido/placa pendurada (balança de verdade). */
    private static final int METAL = 0, WING = 1, CLOTH = 2;
    /** Rigidez, amortecimento, força dos trancos e ângulo máximo (graus, sem estrago) de cada tipo. */
    private static final float[][] KIND = {{.38F, .5F, 22F, 6F}, {.24F, .36F, 34F, 9F}, {.15F, .22F, 70F, 26F}};
    /** Peça solta: grupo no celestial.bbmodel, tipo, força (0..1), queda por estágio (graus X/Z), se vai presa na cabeça,
     *  e a dobradiça (px do Blockbench) onde ela está presa: null = o pivô do próprio grupo já é a dobradiça. */
    private record Loose(String bone, int kind, float swing, float droopX, float droopZ, boolean head, float[] hinge) {
        Loose(String bone, int kind, float swing, float droopX, float droopZ, boolean head) { this(bone, kind, swing, droopX, droopZ, head, null); }
    }
    /** Grupo e pivô original no modelo (para girar pela dobradiça em vez do centro). */
    private static final Map<String, float[]> PIVOT = Map.of("Crista_Solar", new float[]{0F, 34.65F, 1.7F}, "Halo_Mecanico", new float[]{0F, 34.8F, 5.7F});
    /** Peça que SE SOLTA num estágio: some do modelo e cai como sucata. Posição aproximada em px do modelo (x direita, y do pé, z frente negativa). */
    private record Drop(String bone, int stage, float x, float y, float z) {}
    private record Kit(Loose[] loose, Drop[] drops, String[] jitter) {}

    private static final Kit[] KITS = {
        new Kit(new Loose[]{ new Loose("Crista_Solar", METAL, .8F, -1.6F, 2.2F, true, new float[]{0F, 30.2F, 1.7F}), new Loose("Engrenagem_Elmo_D", METAL, .25F, 0F, -.8F, true), new Loose("Engrenagem_Elmo_E", METAL, .25F, 0F, .8F, true) },
                new Drop[]{ new Drop("Pistao_E", 4, -2.2F, 19.5F, 4.6F), new Drop("Pistao_D", 5, 2.2F, 19.5F, 4.6F) }, new String[]{}),
        new Kit(new Loose[]{ new Loose("Asas_Mecanicas_D", WING, .8F, 0F, -3.5F, false), new Loose("Asas_Mecanicas_E", WING, .8F, 0F, 3.5F, false), new Loose("Tabardo_Frente", CLOTH, 1F, -1.5F, 0F, false), new Loose("Tabardo_Costas", CLOTH, 1F, 1.5F, 0F, false) },
                new Drop[]{ new Drop("Pena_Elmo3_D", 2, 5.3F, 30F, 0F), new Drop("Pena_Elmo3_E", 2, -5.3F, 30F, 0F), new Drop("Pena_Elmo2_D", 3, 5.3F, 30F, 0F), new Drop("Pena_Elmo2_E", 3, -5.3F, 30F, 0F),
                            new Drop("Lamina4_D", 4, 6F, 23F, 5F), new Drop("Lamina4_E", 4, -6F, 23F, 5F), new Drop("Lamina3_D", 5, 7F, 24F, 5F), new Drop("Lamina3_E", 5, -7F, 24F, 5F), new Drop("Pena_Elmo1_D", 5, 5.3F, 30F, 0F) },
                new String[]{}),
        new Kit(new Loose[]{ new Loose("Pano_Frente", CLOTH, 1F, -1.5F, 0F, false), new Loose("Pano_Costas", CLOTH, 1F, 1.5F, 0F, false), new Loose("Lamina_Braco_D", METAL, .5F, 1.5F, -1F, false) },
                new Drop[]{ new Drop("Espinho2", 4, 8.6F, 25F, 1.3F), new Drop("Espinho1", 5, 8.1F, 25F, -1.7F) },
                new String[]{"Fragmento0", "Fragmento1", "Fragmento2", "Fragmento3", "Fragmento4"}),
        new Kit(new Loose[]{ new Loose("Halo_Mecanico", METAL, .9F, 1.5F, 2.2F, true, new float[]{0F, 30.6F, 5.7F}), new Loose("Painel_Frente", CLOTH, .7F, -1.2F, 0F, false), new Loose("Painel_Costas", CLOTH, .7F, 1.2F, 0F, false) },
                new Drop[]{ new Drop("Chamine_E", 5, -2.25F, 25F, 4.7F) }, new String[]{"Lume_D", "Lume_E"}),
        new Kit(new Loose[]{ new Loose("Chapa_Solta", CLOTH, 1.2F, -2F, 3F, false), new Loose("Elmo_Antena", METAL, 1F, 1.2F, -3F, true), new Loose("Asa_Incompleta", WING, .9F, 0F, -4F, false), new Loose("Manometro", METAL, .5F, 0F, 2.5F, false) },
                new Drop[]{ new Drop("Engrenagem_Ombro", 4, 8.7F, 22.3F, 0F), new Drop("Asa_Incompleta", 5, 3F, 21F, 5F) }, new String[]{"Pistao_Braco"})
    };

    private static final class St {
        float hp = -1F, dmg, shown;
        int stage, hitFlash;
        float[] ax = new float[6], az = new float[6], vx = new float[6], vz = new float[6], pax = new float[6], paz = new float[6];
        float[] ay = new float[6], vy = new float[6], pay = new float[6];          // asas: varrer para trás (giro em Y)
        float lastBodyYaw = Float.NaN, lastHeadYaw, lastPitch;
        Vec3 lastVel = Vec3.ZERO; boolean wasGround = true; float fallSpeed;
        int glitch; float gx, gy, gz, garm;
        int flick; long seed;
        int dropped;   // estágio mais alto cujas peças já caíram (para soltar sucata só uma vez)
    }
    private static final Map<Integer, St> S = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    /** Lado da asa pelo nome (_D = +x do modelo, _E = -x; a Asa_Incompleta fica em +x). */
    private static float PIVOT_X(Loose l) { return l.bone().endsWith("_E") ? -1F : 1F; }

    /** 0..1 de vida perdida (suavizado) -> estágio 0..5 com folga para não piscar entre dois estágios. */
    private static int stageOf(float d, int cur) {
        float[] up = {.10F, .27F, .44F, .61F, .78F};
        int s = 0; for (int i = 0; i < 5; i++) if (d >= up[i]) s = i + 1;
        if (s < cur && d > up[cur - 1] - .04F) return cur;   // histerese na cura
        return s;
    }
    public static int stage(AbstractClientPlayer p) { St s = S.get(p.getId()); return s == null ? 0 : s.stage; }
    /** 0..1 de estrago atual (suavizado). */
    public static float damage(AbstractClientPlayer p) { St s = S.get(p.getId()); return s == null ? 0F : s.dmg; }

    // ---------------------------------------------------------------- tick (física + partículas)
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { S.clear(); return; }
        if (mc.isPaused()) return;
        S.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof AbstractClientPlayer));
        for (AbstractClientPlayer p : mc.level.players()) {
            int model = RaceLayer.celestialModel(p);
            if (model == 0 || p.isSpectator()) { S.remove(p.getId()); continue; }
            if (mc.player != null && p.distanceToSqr(mc.player) > 64 * 64) continue;
            update(p, model - 1, S.computeIfAbsent(p.getId(), k -> { St st = new St(); st.seed = p.getId() * 31L; return st; }));
        }
    }

    private static void update(AbstractClientPlayer p, int m, St s) {
        if (CelestialOverload.active(p.getId())) { s.hp = p.getHealth(); return; }   // SOBRECARGA: a vida drenada pela carga não estraga a armadura nem solta faíscas/peças durante a animação
        RandomSource r = p.getRandom();
        float max = Math.max(1F, p.getMaxHealth()), hp = Mth.clamp(p.getHealth(), 0F, max);
        float target = 1F - hp / max;
        float hit = s.hp >= 0F && hp < s.hp ? (s.hp - hp) / max : 0F;   // fração da vida perdida neste tick
        s.hp = hp;
        s.dmg += (target - s.dmg) * (target > s.dmg ? .5F : .08F);      // estraga rápido, conserta devagar
        int before = s.stage;
        s.stage = stageOf(s.dmg, s.stage);
        if (s.stage < s.dropped) s.dropped = s.stage;                     // curou: as peças voltam (reparo)
        Kit kit = KITS[m];

        // ---- FÍSICA: aceleração do corpo no espaço do jogador -> pêndulos
        Vec3 vel = p.getDeltaMovement(), acc = vel.subtract(s.lastVel); s.lastVel = vel;
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        float af = (float) (acc.x * fx + acc.z * fz), as = (float) (acc.x * -fz + acc.z * fx);
        float av = (float) acc.y;
        boolean ground = p.onGround();
        float land = 0F;
        if (ground && !s.wasGround) land = Math.min(1.5F, s.fallSpeed * 2.2F);   // pouso: tranco para baixo
        s.fallSpeed = ground ? 0F : (float) Math.max(s.fallSpeed, -vel.y);
        s.wasGround = ground;
        // giro do corpo e da cabeça neste tick (peças presas na cabeça sentem o virar e o olhar para cima/baixo)
        float bodyYaw = p.yBodyRot, headYaw = p.getYHeadRot(), pitch = p.getXRot();
        if (Float.isNaN(s.lastBodyYaw)) { s.lastBodyYaw = bodyYaw; s.lastHeadYaw = headYaw; s.lastPitch = pitch; }
        float dBody = Mth.clamp(Mth.wrapDegrees(bodyYaw - s.lastBodyYaw), -30F, 30F), dHead = Mth.clamp(Mth.wrapDegrees(headYaw - s.lastHeadYaw), -30F, 30F), dPitch = Mth.clamp(pitch - s.lastPitch, -30F, 30F);
        s.lastBodyYaw = bodyYaw; s.lastHeadYaw = headYaw; s.lastPitch = pitch;
        for (int i = 0; i < kit.loose().length && i < 6; i++) {
            Loose l = kit.loose()[i]; float[] kp = KIND[l.kind()];
            s.pax[i] = s.ax[i]; s.paz[i] = s.az[i]; s.pay[i] = s.ay[i];
            float slack = 1F + s.stage * .3F;                               // a cada estágio a peça fica mais frouxa
            float k = kp[0] / slack, c = kp[1] / (1F + s.stage * .12F), push = kp[2] * l.swing(), lim = kp[3] * slack + s.stage * 1.5F;
            float tx = l.droopX() * s.stage, tz = l.droopZ() * s.stage;      // repouso: cada vez mais caída
            float turn = l.head() ? dHead : dBody, nod = l.head() ? dPitch : 0F;
            float side = l.kind() == WING ? Math.signum(PIVOT_X(l)) : 0F;
            float fx2, fz2, fy2 = 0F;
            if (l.kind() == WING) {                                          // asa: acelerar varre para trás, virar empurra, pousar faz a ponta cair e voltar
                fy2 = -side * (af * push * 1.2F + turn * .25F * l.swing());
                fz2 = -side * (land * 7F * l.swing() - av * push * .6F);
                fx2 = 0F;
            } else {
                fx2 = af * push + av * push * .35F + land * l.swing() * (l.kind() == CLOTH ? 8F : 3F) - nod * .3F * l.swing();
                fz2 = -as * push - turn * .22F * l.swing();
            }
            s.vx[i] += (tx - s.ax[i]) * k - s.vx[i] * c + fx2;
            s.vz[i] += (tz - s.az[i]) * k - s.vz[i] * c + fz2;
            s.vy[i] += (0F - s.ay[i]) * k - s.vy[i] * c + fy2;
            if (hit > 0F) { float kick = hit * (l.kind() == CLOTH ? 200F : 90F) * l.swing(); s.vx[i] += (r.nextFloat() - .5F) * kick; s.vz[i] += (r.nextFloat() - .5F) * kick; }
            if (s.stage >= 3 && r.nextFloat() < .015F * s.stage) { float tw = l.kind() == METAL ? 1.2F : 2.2F; s.vx[i] += (r.nextFloat() - .5F) * tw; s.vz[i] += (r.nextFloat() - .5F) * tw; }   // estalos de peça frouxa
            s.ax[i] = Mth.clamp(s.ax[i] + s.vx[i], tx - lim, tx + lim);
            s.az[i] = Mth.clamp(s.az[i] + s.vz[i], tz - lim, tz + lim);
            s.ay[i] = l.kind() == WING ? Mth.clamp(s.ay[i] + s.vy[i], -lim * 1.4F, lim * 1.4F) : 0F;
            if (s.ax[i] == tx - lim || s.ax[i] == tx + lim) s.vx[i] *= -.25F;   // bate no batente e volta um pouco (metal não atravessa)
            if (s.az[i] == tz - lim || s.az[i] == tz + lim) s.vz[i] *= -.25F;
        }

        // ---- ROBÔ EM PANE: trancos de cabeça (e braços no estágio 5)
        if (s.glitch > 0) s.glitch--;
        if (s.glitch == 0 && s.stage >= 3 && r.nextFloat() < .006F * (s.stage - 2) * (s.stage - 1)) s.glitch = 3 + r.nextInt(5);
        if (hit > .08F && s.stage >= 2) s.glitch = Math.max(s.glitch, 4);
        if (s.glitch > 0) {
            float g = 4F + s.stage * 3F;
            s.gx = (r.nextFloat() - .5F) * g; s.gy = (r.nextFloat() - .5F) * g * 1.6F; s.gz = (r.nextFloat() - .5F) * g * .6F;
            s.garm = s.stage >= 5 ? (r.nextFloat() - .5F) * 18F : 0F;
            if (s.glitch == 3 || r.nextFloat() < .15F) sound(p, SoundEvents.REDSTONE_TORCH_BURNOUT, .25F, 1.6F + r.nextFloat() * .4F);
        } else { s.gx = s.gy = s.gz = s.garm = 0F; }
        if (s.flick > 0) s.flick--; else if (s.stage >= 4 && r.nextFloat() < .03F * s.stage) s.flick = 2 + r.nextInt(4);
        if (s.hitFlash > 0) s.hitFlash--;

        // ---- GOLPE: faíscas + sucata com gravidade, proporcional ao dano
        if (hit > 0F) {
            s.hitFlash = 4;
            int n = 4 + (int) (hit * 60F);
            for (int i = 0; i < n; i++) {
                Vec3 at = onBody(p, r);
                Vec3 v = at.subtract(p.position().add(0, 1, 0)).normalize().scale(.12 + r.nextFloat() * .18).add(0, .12 + r.nextFloat() * .15, 0);
                p.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, v.x * 1.5, v.y, v.z * 1.5);
                if (i % 3 == 0) p.level().addParticle(scrap(m, r), at.x, at.y, at.z, v.x, v.y, v.z);
            }
            hitFx(p, m, r, hit);
            sound(p, SoundEvents.IRON_GOLEM_DAMAGE, .45F, 1.5F + r.nextFloat() * .3F);
            sound(p, SoundEvents.COPPER_GRATE_HIT, .6F, .8F + r.nextFloat() * .3F);
        }

        // ---- PEÇAS QUE SE SOLTAM (uma vez por estágio novo)
        if (s.stage > s.dropped) {
            for (Drop d : kit.drops()) if (d.stage() > s.dropped && d.stage() <= s.stage) {
                Vec3 at = model(p, d.x(), d.y(), d.z());
                for (int i = 0; i < 6; i++) p.level().addParticle(scrap(m, r), at.x, at.y, at.z, (r.nextFloat() - .5F) * .2F, .15F + r.nextFloat() * .1F, (r.nextFloat() - .5F) * .2F);
                for (int i = 0; i < 5; i++) p.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, (r.nextFloat() - .5F) * .3F, r.nextFloat() * .2F, (r.nextFloat() - .5F) * .3F);
                p.level().addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, .03, 0);
                sound(p, SoundEvents.CHAIN_BREAK, .7F, 1.2F); sound(p, SoundEvents.ITEM_BREAK, .5F, .7F);
            }
            s.dropped = s.stage;
        }

        // ---- ESTRAGO CONTÍNUO, único de cada armadura
        if (s.stage > 0) ambient(p, m, s, r);
        if (before != s.stage && s.stage > before && s.stage >= 3) sound(p, SoundEvents.BEACON_DEACTIVATE, .35F, 1.8F);
    }

    private static void ambient(AbstractClientPlayer p, int m, St s, RandomSource r) {
        int st = s.stage; float ch = .04F * st;
        var lv = p.level();
        switch (m) {
            case 0 -> {   // GUARDIÃO: faísca das rachaduras, porcas caindo, fumaça do núcleo de contenção
                if (r.nextFloat() < ch) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.ELECTRIC_SPARK, a.x, a.y, a.z, 0, -.02, 0); }
                if (st >= 2 && r.nextFloat() < ch * .35F) { Vec3 a = onBody(p, r); lv.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.IRON_NUGGET)), a.x, a.y, a.z, 0, 0, 0); }
                if (st >= 3 && r.nextFloat() < ch * .6F) { Vec3 a = model(p, 0, 20.3F, -4.2F); lv.addParticle(st >= 5 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, a.x, a.y, a.z, 0, .02, 0); }
                if (st >= 4 && r.nextFloat() < ch * .3F) { Vec3 a = onBody(p, r); lv.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.RAW_COPPER_BLOCK.defaultBlockState()), a.x, a.y, a.z, 0, 0, 0); }   // ferrugem esfarelando
            }
            case 1 -> {   // CAVALEIRO: lascas douradas caindo, núcleo arcano vazando
                if (r.nextFloat() < ch * .8F) { Vec3 a = onBody(p, r); lv.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GOLD_BLOCK.defaultBlockState()), a.x, a.y, a.z, 0, 0, 0); }
                if (st >= 3 && r.nextFloat() < ch * .7F) { Vec3 a = model(p, 0, 20.5F, -4F); lv.addParticle(ParticleTypes.WITCH, a.x, a.y, a.z, 0, .02, 0); }
                if (st >= 4 && r.nextFloat() < ch * .3F) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.ELECTRIC_SPARK, a.x, a.y, a.z, 0, 0, 0); }
            }
            case 2 -> {   // EXECUTOR: magma vazando pelas fendas, pingos de lava, chama no núcleo instável
                if (st >= 2 && r.nextFloat() < ch * .6F) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.DRIPPING_LAVA, a.x, a.y, a.z, 0, 0, 0); }
                if (r.nextFloat() < ch * .7F) { Vec3 a = model(p, (r.nextFloat() - .5F) * 3F, 18F + r.nextFloat() * 2F, -3.4F); lv.addParticle(ParticleTypes.SMALL_FLAME, a.x, a.y, a.z, 0, .01, 0); }
                if (st >= 3 && r.nextFloat() < ch * .5F) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.SMOKE, a.x, a.y, a.z, 0, .03, 0); }
                if (st >= 4 && r.nextFloat() < ch * .2F) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.LAVA, a.x, a.y, a.z, 0, 0, 0); sound(p, SoundEvents.LAVA_POP, .3F, 1.2F); }
            }
            case 3 -> {   // SENTINELA: arcos elétricos entre dois pontos do corpo, fumaça do reator dorsal
                if (r.nextFloat() < ch * .8F) {
                    Vec3 a = onBody(p, r), b = onBody(p, r);
                    for (int i = 0; i <= 6; i++) { Vec3 q = a.lerp(b, i / 6.0).add((r.nextFloat() - .5F) * .08F, (r.nextFloat() - .5F) * .08F, (r.nextFloat() - .5F) * .08F); lv.addParticle(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 0, 0, 0); }
                    if (r.nextFloat() < .3F) sound(p, SoundEvents.COPPER_BULB_TURN_ON, .25F, 1.6F + r.nextFloat() * .4F);
                }
                if (st >= 3 && r.nextFloat() < ch * .6F) { Vec3 a = model(p, (r.nextBoolean() ? 2.25F : -2.25F), 26F, 4.7F); lv.addParticle(ParticleTypes.SMOKE, a.x, a.y, a.z, 0, .04, 0); }
            }
            default -> {  // PROTÓTIPO: vazamento de óleo pingando, vapor da chaminé, parafusos saltando
                if (r.nextFloat() < ch * .7F) { Vec3 a = onBody(p, r); lv.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.BLACK_CONCRETE.defaultBlockState()), a.x, a.y, a.z, 0, 0, 0); }
                if (r.nextFloat() < ch * .8F) { Vec3 a = model(p, 1.2F, 24F, 3.9F); lv.addParticle(ParticleTypes.WHITE_SMOKE, a.x, a.y, a.z, (r.nextFloat() - .5F) * .02F, .05, (r.nextFloat() - .5F) * .02F); }
                if (st >= 3 && r.nextFloat() < ch * .25F) { Vec3 a = onBody(p, r); lv.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.IRON_NUGGET)), a.x, a.y, a.z, (r.nextFloat() - .5F) * .1F, .15F, (r.nextFloat() - .5F) * .1F); sound(p, SoundEvents.CHAIN_BREAK, .2F, 1.8F); }
                if (st >= 4 && r.nextFloat() < ch * .3F) { Vec3 a = onBody(p, r); lv.addParticle(ParticleTypes.ELECTRIC_SPARK, a.x, a.y, a.z, 0, 0, 0); }
            }
        }
    }

    private static void hitFx(AbstractClientPlayer p, int m, RandomSource r, float hit) {
        var lv = p.level(); int n = 2 + (int) (hit * 25F);
        for (int i = 0; i < n; i++) {
            Vec3 a = onBody(p, r);
            ParticleOptions o = switch (m) {
                case 0 -> new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.RAW_COPPER_BLOCK.defaultBlockState());
                case 1 -> new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GOLD_BLOCK.defaultBlockState());
                case 2 -> ParticleTypes.LAVA;
                case 3 -> ParticleTypes.ELECTRIC_SPARK;
                default -> ParticleTypes.WHITE_SMOKE;
            };
            lv.addParticle(o, a.x, a.y, a.z, (r.nextFloat() - .5F) * .1F, .05F, (r.nextFloat() - .5F) * .1F);
        }
        if (m == 2) sound(p, SoundEvents.FIRE_EXTINGUISH, .3F, 1.6F);
        if (m == 4) sound(p, SoundEvents.FIRE_EXTINGUISH, .35F, .9F);   // vapor escapando
    }

    private static ParticleOptions scrap(int m, RandomSource r) {
        var item = switch (m) { case 0 -> r.nextBoolean() ? Items.IRON_NUGGET : Items.GOLD_NUGGET; case 1 -> Items.GOLD_NUGGET; case 2 -> r.nextBoolean() ? Items.IRON_NUGGET : Items.NETHERITE_SCRAP;
            case 3 -> r.nextBoolean() ? Items.IRON_NUGGET : Items.PRISMARINE_SHARD; default -> r.nextBoolean() ? Items.IRON_NUGGET : Items.COPPER_INGOT; };
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(item));
    }

    // ---------------------------------------------------------------- pose (chamado pelo RaceLayer antes de desenhar)
    public static void pose(AbstractClientPlayer p, BbModel.Anim an, float pt) {
        int model = RaceLayer.celestialModel(p); if (model == 0) return;
        St s = S.get(p.getId()); if (s == null) return;
        Kit kit = KITS[model - 1];
        for (int i = 0; i < kit.loose().length && i < 6; i++) {
            Loose l = kit.loose()[i];
            float rx = Mth.lerp(pt, s.pax[i], s.ax[i]), ry = Mth.lerp(pt, s.pay[i], s.ay[i]), rz = Mth.lerp(pt, s.paz[i], s.az[i]);
            float ox = 0F, oy = 0F, oz = 0F;
            float[] hg = l.hinge(), pv = PIVOT.get(l.bone());
            if (hg != null && pv != null) {                                  // o modelo gira pelo pivô do grupo: corrige para girar pela dobradiça (base presa no elmo)
                Vector3f d = new Vector3f(pv[0] - hg[0], pv[1] - hg[1], pv[2] - hg[2]);
                Vector3f q = new Quaternionf().rotateZ(rz * Mth.DEG_TO_RAD).rotateY(ry * Mth.DEG_TO_RAD).rotateX(rx * Mth.DEG_TO_RAD).transform(new Vector3f(d));
                ox = q.x - d.x; oy = q.y - d.y; oz = q.z - d.z;
            }
            an.bone(l.bone(), rx, ry, rz, ox, oy, oz, 1F);
        }
        for (Drop d : kit.drops()) if (s.stage >= d.stage()) an.bone(d.bone(), 0F, 0F, 0F, 0F, 0F, 0F, 0F);   // soltou: some do corpo
        if (s.stage >= 2 && kit.jitter().length > 0) {                 // peças instáveis tremendo (fragmentos do Executor, luzes do Sentinela, pistão do Protótipo)
            long t = p.tickCount;
            for (int i = 0; i < kit.jitter().length; i++) {
                RandomSource j = RandomSource.create(s.seed + t * 7L + i * 131L);
                float a = .25F * s.stage;
                boolean off = model == 4 && s.flick > 0;                    // Sentinela: as luzes dos ombros apagam na falha
                an.bone(kit.jitter()[i], 0F, 0F, 0F, (j.nextFloat() - .5F) * a, (j.nextFloat() - .5F) * a, (j.nextFloat() - .5F) * a, off ? 0F : 1F);
            }
        }
        if (model == 4 && s.flick > 0 && s.stage >= 5) an.bone("Halo_Giro", 0F, 0F, 0F, 0F, 0F, 0F, 0F);   // Sentinela à beira do colapso: o halo pisca e some
        if (model == 2 && s.flick > 0) an.bone("Joia_Pulso", 0F, 0F, 0F, 0F, 0F, 0F, .4F);
        if (s.glitch > 0) {
            an.bone("Head", s.gx, s.gy, s.gz, 0F, 0F, 0F, 1F);
            if (s.garm != 0F) { an.bone("Right Arm", s.garm, 0F, s.garm * .4F, 0F, 0F, 0F, 1F); an.bone("Left Arm", -s.garm * .7F, 0F, 0F, 0F, 0F, 0F, 1F); }
        }
    }

    // ---------------------------------------------------------------- utilidades
    /** Ponto do modelo (px: x = direita, y = do pé, z = frente negativa) no mundo, girado com o corpo. */
    static Vec3 model(AbstractClientPlayer p, float x, float y, float z) { return p.position().add(local(p, x, y, z)); }
    /** O mesmo ponto, mas relativo aos pés do jogador (efeitos presos nele, como os do Photon). */
    static Vec3 local(AbstractClientPlayer p, float x, float y, float z) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = Mth.cos(yaw), rz = Mth.sin(yaw);
        float sneak = p.isCrouching() ? -.2F : 0F;
        return new Vec3(rx * x / 16.0 + fx * -z / 16.0, y / 16.0 + (y > 12 ? sneak : 0F), rz * x / 16.0 + fz * -z / 16.0);
    }
    /** Ponto aleatório na superfície aproximada da armadura (tronco, braços, pernas, cabeça). */
    static Vec3 onBody(AbstractClientPlayer p, RandomSource r) {
        float u = r.nextFloat();
        if (u < .4F) return model(p, (r.nextFloat() - .5F) * 9F, 12F + r.nextFloat() * 12F, r.nextBoolean() ? -3.8F : 3.8F);
        if (u < .65F) return model(p, (r.nextBoolean() ? 1 : -1) * (6.5F + r.nextFloat() * 1.5F), 12F + r.nextFloat() * 11F, (r.nextFloat() - .5F) * 5F);
        if (u < .9F) return model(p, (r.nextFloat() - .5F) * 8F, r.nextFloat() * 12F, (r.nextFloat() - .5F) * 6F);
        return model(p, (r.nextFloat() - .5F) * 9F, 24F + r.nextFloat() * 8F, (r.nextFloat() - .5F) * 9F);
    }
    private static void sound(AbstractClientPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playLocalSound(p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, vol, pitch, false);
    }
    public static void clear() { S.clear(); }
    private CelestialDamage() {}
}
