package etherealms.races.client.render;

import etherealms.races.data.ModData;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Corpo gelatinoso do SLIME (cliente, só visual). Escala o jogador INTEIRO (gosma + item na mão + armadura + acessórios, que agora moram dentro dela):
 *  - CAIR: AMASSA (achata e alarga, mais forte quanto maior a queda) · PULAR: ESTICA para cima e afina · depois balança de volta ao normal.
 *  - DANO: amassa com o golpe e TREME como gelatina (balança de um lado para o outro, cada vez menos). O vermelho do dano vem do jogo.
 * squish < 0 = amassado · squish > 0 = esticado · escala: largura 1/(1+s), altura 1+s (volume ~constante). wob = tremida lateral (x cresce, z encolhe e vice-versa).
 */
public final class SlimeSquish {
    private static final class S { float squish, oSquish, target; boolean wasOnGround = true; double vy; int lastHurt; float hurtAge = -1F, wob, oWob; }
    private static final Map<Integer, S> BY = etherealms.races.client.render.EntityMaps.track(new HashMap<>());
    private static final Set<Integer> PUSHED = etherealms.races.client.render.EntityMaps.trackSet(new HashSet<>());

    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) { if (mc.level == null) BY.clear(); return; }
        Set<Integer> seen = new HashSet<>();
        for (Player p : mc.level.players()) {
            if (!"slime".equals(ModData.race(p))) continue;
            seen.add(p.getId());
            S s = BY.computeIfAbsent(p.getId(), k -> new S());
            boolean ground = p.onGround();
            if (ground && !s.wasOnGround) s.target = -Mth.clamp(0.15F + (float) -s.vy * 0.45F, 0.15F, 0.5F);   // POUSOU: amassa (queda maior = mais achatado)
            else if (!ground && s.wasOnGround && p.getY() - p.yo > 0.05) s.target = 0.6F;                        // PULOU: estica para cima
            if (p.hurtTime > s.lastHurt) { s.target = Math.min(s.target, -0.4F); s.hurtAge = 0F; }              // LEVOU DANO: amassa e começa a tremer
            s.lastHurt = p.hurtTime;
            s.oSquish = s.squish;
            s.squish += (s.target - s.squish) * 0.5F;
            s.target *= 0.6F;
            s.oWob = s.wob;
            if (s.hurtAge >= 0F) {
                s.wob = Mth.sin(s.hurtAge * 1.9F) * 0.28F * (float) Math.exp(-s.hurtAge * 0.22F);
                if (++s.hurtAge > 18F) { s.hurtAge = -1F; s.wob = 0F; }
            }
            s.wasOnGround = ground;
            s.vy = p.getY() - p.yo;
        }
        BY.keySet().retainAll(seen);
    }

    public static void preRender(RenderPlayerEvent.Pre e) {
        S s = BY.get(e.getEntity().getId());
        if (s == null) return;
        float pt = e.getPartialTick();
        float v = Mth.lerp(pt, s.oSquish, s.squish), w = Mth.lerp(pt, s.oWob, s.wob);
        if (Math.abs(v) < 0.005F && Math.abs(w) < 0.005F) return;
        float k = 1F / (1F + v), h = 1F + v;
        e.getPoseStack().pushPose();
        e.getPoseStack().scale(k * (1F + w), h * (1F - Math.abs(w) * 0.3F), k * (1F - w));   // origem no pé: achata/estica/treme a partir do chão
        PUSHED.add(e.getEntity().getId());
    }
    public static void postRender(RenderPlayerEvent.Post e) {
        if (PUSHED.remove(e.getEntity().getId())) e.getPoseStack().popPose();
    }
    private SlimeSquish() {}
}
