package etherealms.races.client.render;

import etherealms.races.entity.UnholySummonEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;

/** Capa, fogo e almofada "vivos" do Cute Imp níveis 2 e 3. Só visual (cliente); o sorteio usa o id e o relógio do mundo. */
final class ImpLiving {
    private static final class State {
        float last = -1F, speed, speedV, lift, liftV, turn, turnV;
        int particleTick;
        float still;                       // há quanto tempo está parado (s)
        int act = -1; float g, p;          // brincadeira atual, força (0..1) e progresso (0..1)
    }
    private static final Map<Integer, State> STATES = etherealms.races.client.render.EntityMaps.track(new HashMap<>());

    static BbModel.Anim apply(UnholySummonEntity e, float pt, BbModel.Anim a) {
        if (STATES.size() > 128) STATES.clear();
        State s = STATES.computeIfAbsent(e.getId(), k -> new State());
        float t = ((e.level().getGameTime() % 72000L) + pt) / 20F + e.getId() * 1.37F;
        float now = (e.tickCount + pt) / 20F;
        float dt = s.last < 0F ? 0F : Mth.clamp(now - s.last, 0F, 0.05F);
        s.last = now;
        // molas: a capa atrasa, passa um pouco do ponto e volta (andar, correr, pular, cair, virar)
        float wantSpeed = Math.min(1F, e.walkAnimation.speed(pt));
        float wantLift = Mth.clamp((float) (e.getY() - e.yo) * 3F, -1F, 1F);
        float wantTurn = Mth.clamp(Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO) / 12F, -1F, 1F);
        s.speedV += ((wantSpeed - s.speed) * 55F - s.speedV * 7F) * dt; s.speed += s.speedV * dt;
        s.liftV += ((wantLift - s.lift) * 70F - s.liftV * 6F) * dt;     s.lift += s.liftV * dt;
        s.turnV += ((wantTurn - s.turn) * 45F - s.turnV * 6F) * dt;     s.turn += s.turnV * dt;

        float gust = 0.6F + 0.4F * Mth.sin(t * 0.47F) * Mth.sin(t * 0.29F + 2F);
        String[] cols = {"l", "m", "r"};
        for (int c = 0; c < 3; c++) for (int k = 0; k < 3; k++) {
            float depth = 0.55F + k * 0.35F;
            float wave = Mth.sin(t * (2.1F + s.speed * 4F) - k * 1.15F + c * 0.9F) * (2.5F + s.speed * 7F) * gust * depth;
            float back = (s.speed * 17F + Math.abs(s.lift) * 14F) * (k == 0 ? 1F : 0.6F);
            float rx = Math.min(1.5F, -back + wave - 2F * gust);                         // nunca entra no corpo
            float rz = s.turn * 9F * depth + Mth.sin(t * 1.3F - k * 0.8F + c * 2F) * 1.6F * depth;
            a.bone("cape_" + cols[c] + "_" + k, rx, 0F, rz, 0F, 0F, 0F, 1F);
        }
        boolean particles = e.tickCount != s.particleTick;
        s.particleTick = e.tickCount;

        pick(e, s, t, pt, dt);
        // UMA coisa de cada vez: na brincadeira ou conjurando, sai todo o resto (gestos, olhar, ataque) e o corpo fica neutro
        float cast = (e.tickCount - e.castStart + pt) / 20F;
        boolean casting = e.stage() >= 2 && cast >= 0F && cast < 1.5F;
        if (casting) s.act = -1;
        if (casting || s.act >= 0) a = BbModel.Anim.clip("idle", 0F, true);
        else a.drop("hop", "shuffle", "stretch");        // gestos do nível 1 que atravessam capuz, capa e travesseiro
        if (s.act >= 0) play(e, a, s);
        if (e.stage() == 1) wisp(e, a, t, particles, s);
        else {
            staff(e, a, t, pt, s);
            // flutuação mágica: tudo sobe e desce; a almofada balança um pouco atrasada
            float calm = e.mood() == UnholySummonEntity.SLEEPING ? 0.5F : 1F;
            a.bone("imp", 0F, 0F, 0F, 0F, 15F + (Mth.sin(t * 1.25F) * 1.6F + Mth.sin(t * 2.7F) * 0.35F) * calm, 0F, 1F);
            a.bone("cushion", Mth.sin(t * 1.1F + 1F) * 1.8F * calm - s.speed * 4F, Mth.sin(t * 0.5F) * 2F, Mth.sin(t * 0.85F) * 2.4F * calm + s.turn * 4F,
                    0F, Mth.sin(t * 1.25F - 0.9F) * 0.45F * calm, 0F, 1F + Mth.sin(t * 2.5F) * 0.012F);
            for (int i = 0; i < 4; i++) {                 // alças: arrastam ao andar, abrem ao virar, quicam ao subir/descer
                float side = i % 2 == 0 ? -1F : 1F;
                float rx = -s.speed * 38F + Mth.sin(t * 2.1F + i * 1.7F) * 8F + s.liftV * 2.5F;
                float rz = s.turn * 28F + side * (Mth.cos(t * 1.25F) * 7F + Math.abs(s.lift) * 25F) + Mth.sin(t * 1.6F + i) * 5F;
                a.bone("tassel_" + i, rx, 0F, rz, 0F, 0F, 0F, 1F);
                a.bone("tassel_" + i + "_end", rx * 0.6F + Mth.sin(t * 3F + i) * 6F, 0F, rz * 0.6F, 0F, 0F, 0F, 1F);
            }
            if (particles && e.tickCount % 4 == 0 && !UnholyRenderers.preview)
                e.level().addParticle(ParticleTypes.WITCH, e.getRandomX(0.9), e.getY() + 0.1, e.getRandomZ(0.9), 0, -0.02, 0);
        }
        return a;
    }

    /** Fogo errante do nível 2: a cada trecho sorteia ponto, raio, altura, sentido e velocidade; some e reaparece em outro lugar. */
    private static void wisp(UnholySummonEntity e, BbModel.Anim a, float t, boolean particles, State s) {
        float period = 3.4F, local = t % period;
        long step = (long) (t / period);
        java.util.Random r = new java.util.Random(step * 341873128712L + e.getId() * 132897987541L);
        float angle = r.nextFloat() * Mth.TWO_PI, spin = (0.5F + r.nextFloat() * 1.1F) * (r.nextBoolean() ? 1F : -1F);
        float radius = 15F + r.nextFloat() * 5F, height = 8F + r.nextFloat() * 17F, climb = (r.nextFloat() - 0.5F) * 3F;
        float an = angle + spin * local, rad = radius + Mth.sin(local * 1.9F + angle) * 1.6F;
        float x = Mth.cos(an) * rad, z = Mth.sin(an) * rad, y = height + climb * local + Mth.sin(t * 3.1F) * 0.8F;
        // inércia: ao correr o fogo fica para trás (+z), ao pular atrasa na altura, ao virar escorrega para o lado
        x += s.turn * 7F + s.speedV * Mth.sin(t * 7F) * 0.5F;
        z += s.speed * 12F;
        y += -s.lift * 6F + Mth.sin(t * 11F) * s.speed * 1.5F;
        float show = 0F;
        if (s.act == 0) {                  // brincando: o fogo vem para a frente e quica sobre as patas
            show = s.g;
            x = Mth.lerp(show, x, Mth.sin(s.p * Mth.TWO_PI * 2F) * 6F);
            y = Mth.lerp(show, y, 11F + Math.abs(Mth.sin(s.p * Mth.PI * 6F)) * 9F);
            z = Mth.lerp(show, z, -14F);
        }
        float fade = Mth.clamp(Math.min(local, period - local) / 0.45F, 0F, 1F);
        fade = Mth.lerp(show, fade * fade * (3F - 2F * fade), 1F);
        a.bone("wisp", 0F, 0F, Mth.sin(t * 2.2F) * 8F, x + 13F, y - 11.3F, z + 4F, Math.max(0.001F, fade));   // pivô do modelo: (-13, 11.3, -4)
        flame(a, "wisp", t, 1F, s.speed, s.turn);
        if (particles && fade > 0.5F && e.tickCount % 3 == 0 && !UnholyRenderers.preview) {
            // mesma conversão do desenho: x do modelo espelhado, frente = -Z
            float k = 0.85F * e.getScale() * 0.8F / 16F, yaw = e.yBodyRot * Mth.DEG_TO_RAD;
            double wx = x * Mth.cos(yaw) + z * Mth.sin(yaw), wz = x * Mth.sin(yaw) - z * Mth.cos(yaw);
            e.level().addParticle(ParticleTypes.SMALL_FLAME, e.getX() + wx * k, e.getY() + y * k, e.getZ() + wz * k, 0, 0.012, 0);
        }
    }

    /** Parado há um tempo: a cada janela de 9 s há chance de uma brincadeira (mesmo sorteio para todos os jogadores). */
    private static void pick(UnholySummonEntity e, State s, float t, float pt, float dt) {
        boolean quiet = !UnholyRenderers.preview && e.mood() == UnholySummonEntity.CALM && e.hurtTime == 0
                && e.walkAnimation.speed(pt) < 0.06F && e.tickCount - e.castStart > 40 && e.tickCount - e.attackStart > 30;
        s.still = quiet ? s.still + dt : 0F;
        float window = 9F, length = 3.5F, local = t % window - 2F;
        java.util.Random r = new java.util.Random((long) (t / window) * 7919L + e.getId() * 104729L);
        r.nextFloat();
        if (e.act() >= 4 && e.act() <= 5) {                                                      // brincadeira pedida pela tecla (4 = 1ª, 5 = 2ª da evolução)
            float el = e.actAge(pt);
            if (el < length) { s.act = e.act() - 4; s.p = el / length; float kk = Mth.clamp(Math.min(el, length - el) / 0.5F, 0F, 1F); s.g = kk * kk * (3F - 2F * kk); return; }
        }
        s.act = -1;
        if (local < 0F || local > length || s.still < local + 3F || r.nextFloat() > 0.65F) return;
        s.act = r.nextInt(2);
        s.p = local / length;                       // 0..1
        float k = Mth.clamp(Math.min(local, length - local) / 0.5F, 0F, 1F);   // entrada/saída suave
        s.g = k * k * (3F - 2F * k);
    }

    /** Nível 2: 0 = brinca com o fogo, 1 = pirueta. Nível 3: 0 = gira o cetro, 1 = escorrega do travesseiro e pula de volta. */
    private static void play(UnholySummonEntity e, BbModel.Anim a, State s) {
        float g = s.g, p = s.p;
        if (e.stage() == 1) {
            if (s.act == 0) {
                a.bone("head", Mth.abs(Mth.sin(p * Mth.PI * 6F)) * 14F * g - 4F * g, Mth.sin(p * Mth.TWO_PI * 2F) * 20F * g, 0F, 0F, 0F, 0F, 1F);
                for (String side : new String[]{"right", "left"})
                    a.bone(side + "_arm", (35F + Mth.sin(p * 38F + (side.equals("left") ? Mth.PI : 0F)) * 20F) * g, 0F, 0F, 0F, 0F, 0F, 1F);
            } else {
                // pirueta: pulinho, uma volta inteira, asas abertas e capa esvoaçando (cabeça e capuz não se mexem)
                float turn = Mth.clamp((p - 0.2F) / 0.6F, 0F, 1F);
                turn = turn * turn * (3F - 2F * turn);
                float jump = Mth.sin(turn * Mth.PI);
                a.bone("imp", 0F, turn * 360F, 0F, 0F, jump * 7F, 0F, 1F);
                a.bone("right_wing", 0F, 0F, -jump * 28F, 0F, 0F, 0F, 1F);
                a.bone("left_wing", 0F, 0F, jump * 28F, 0F, 0F, 0F, 1F);
                for (String col : new String[]{"l", "m", "r"})
                    for (int k = 0; k < 3; k++) a.bone("cape_" + col + "_" + k, -jump * (22F - k * 5F), 0F, 0F, 0F, 0F, 0F, 1F);
            }
        } else if (s.act == 0) {
            float spin = Mth.clamp((p - 0.15F) / 0.7F, 0F, 1F);
            spin = spin * spin * (3F - 2F * spin);
            a.bone("staff", 0F, 0F, spin * 1080F, 2F * g, 7F * g, -5F * g, 1F);             // três voltas no ar
            a.bone("head", 10F * g, 18F * g, Mth.sin(p * 20F) * 7F * g, 0F, 0F, 0F, 1F);
        } else {
            // o travesseiro "acorda": treme e balança como se tivesse vida; o diabrete se equilibra em cima (NÃO cai): asas batendo, corpo ondulando
            float amp = Mth.sin(Mth.clamp(p, 0F, 1F) * Mth.PI), q = amp * amp * (3F - 2F * amp);               // sobe e desce suave: começa e termina parado
            float shake = Mth.sin(p * 170F) * (3F + 9F * q) * q, sway = Mth.sin(p * 46F) * 10F * q;
            a.bone("body", 0F, 0F, -shake * 0.7F + sway * 0.4F, Mth.sin(p * 170F + 0.6F) * 1.2F * q, 0F, 0F, 1F);
            for (String part : new String[]{"right_leg", "left_leg"}) a.bone(part, 0F, 0F, -shake * 0.4F, Mth.sin(p * 170F + 0.6F) * 1.2F * q, 0F, 0F, 1F);
            a.bone("head", 0F, 0F, -sway * 0.6F, 0F, 0F, 0F, 1F);
            float fl = 24F * q * (0.6F + 0.4F * Mth.sin(p * 120F));
            a.bone("right_wing", 0F, 0F, -fl, 0F, 0F, 0F, 1F); a.bone("left_wing", 0F, 0F, fl, 0F, 0F, 0F, 1F);
            a.bone("cushion", Mth.sin(p * 150F) * 3F * q, 0F, shake, 0F, Mth.abs(Mth.sin(p * 85F)) * 1.2F * q, 0F, 1F + Mth.sin(p * 170F) * 0.03F * q);
        }
    }

    /** Cetro solto no ar. Ao lançar magia ele voa até a boca, atravessado, e solta o feitiço (aos 0,7 s). */
    private static void staff(UnholySummonEntity e, BbModel.Anim a, float t, float pt, State s) {
        float c = (e.tickCount - e.castStart + pt) / 20F;
        float k = c < 0F || c > 1.5F ? 0F : c < 0.45F ? c / 0.45F : c < 1.05F ? 1F : (1.5F - c) / 0.45F;
        k = k * k * (3F - 2F * k);
        float idle = 1F - k, burst = c > 0.65F && c < 0.95F ? 1F : 0F;
        a.bone("staff", -s.speed * 20F * idle, 0F, (Mth.sin(t * 1.4F) * 6F + s.turn * 14F) * idle + 90F * k,
                13F * k, (Mth.sin(t * 1.9F + 1F) * 1.4F - s.lift * 3F) * idle + 2.6F * k, s.speed * 4F * idle - 6F * k - burst, 1F);
        if (k > 0F) {
            a.bone("jaw", -22F * k, 0F, 0F, 0F, 0F, 0F, 1F);
            a.bone("head", 7F * k - burst * 12F, 0F, 0F, 0F, 0F, 0F, 1F);
        }
        flame(a, "staff_fire", t, 1F + burst * 0.9F, s.speed * idle, s.turn * idle);
        if (burst > 0F && !UnholyRenderers.preview) {
            float yaw = e.yBodyRot * Mth.DEG_TO_RAD;
            double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), h = e.getY() + 2.1;
            e.level().addParticle(ParticleTypes.FLAME, e.getX() + fx * 0.8, h, e.getZ() + fz * 0.8, fx * 0.25, 0, fz * 0.25);
        }
    }

    /** Línguas de fogo que tremem fora de compasso e faíscas que sobem e somem. */
    private static void flame(BbModel.Anim a, String name, float t, float power, float wind, float turn) {
        float surge = 1F + Mth.sin(t * 1.7F) * 0.08F + Mth.sin(t * 5.3F) * 0.05F;
        String[] parts = {"a", "b", "c"};
        for (int i = 0; i < 3; i++) {
            float f = Mth.sin(t * (9F + i * 3.7F)) * 0.07F + Mth.sin(t * (15.5F + i * 2.1F) + i) * 0.05F;
            a.bone(name + "_" + parts[i], Mth.sin(t * 6.1F + i) * 6F + wind * (30F + i * 12F), 0F, Mth.sin(t * 7.3F + i * 2F) * 8F + turn * 25F, 0F, f * 4F, wind * (i + 1) * 0.8F, (surge + f) * power);
        }
        for (int i = 0; i < 6; i++) {
            float p = (t * (0.7F + i * 0.13F) + i * 0.37F) % 1F;
            a.bone(name + "_spark" + i, 0F, p * 200F, 0F, Mth.sin(t * 3F + i * 2F) * 1.8F * p, p * 9F - 1F, Mth.cos(t * 2.6F + i) * 1.8F * p + wind * p * 14F, Math.max(0.001F, Mth.sin(p * Mth.PI)));
        }
    }
    private ImpLiving() {}
}
