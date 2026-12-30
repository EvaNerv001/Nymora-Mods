package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.CrystalConfig;
import etherealms.races.race.CrystalState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import org.joml.Vector3f;

/** Cristais 3D facetados presos aos ossos do jogador (seguem qualquer pose) e empurrados para fora conforme a armadura vestida. */
public final class CrystalLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/entity/crystal_white.png");
    // partes: 0 corpo, 1 braçoD, 2 braçoE, 3 pernaD, 4 pernaE
    // cada linha: região, parte, direção, base na superfície, comprimento, raio. Por região: grande, médio, pequeno, PLACA (crosta baixa e larga).
    private static final float[][] C = {
        {0,1, -.35F,-1,0,  -1.8F,-2,0,    4.5F,1.5F}, {0,1, -.8F,-1,.5F,  -3,-1,1,      3.2F,1.1F}, {0,1, -.3F,-1,-.6F,  -.6F,-2,-1.2F, 2.4F,.9F}, {0,1, 0,-1,0,   -1,-2,0,    .9F,2.3F},
        {1,2,  .35F,-1,0,   1.8F,-2,0,    4.5F,1.5F}, {1,2,  .8F,-1,.5F,   3,-1,1,      3.2F,1.1F}, {1,2,  .3F,-1,-.6F,   .6F,-2,-1.2F, 2.4F,.9F}, {1,2, 0,-1,0,    1,-2,0,    .9F,2.3F},
        // antebraços: lâminas deitadas para cima, rentes ao braço, + placa externa
        {2,1, -.45F,-1,0,  -3,6,0,        3.4F,1.1F}, {2,1, -.25F,-1,-.4F,-2.2F,6.5F,-2, 2.6F,.85F},{2,1, -.4F,-1,.4F,   -2.4F,5,2,     2.2F,.8F},  {2,1, -1,0,0,   -3,5.5F,0,  .8F,2.1F},
        {3,2,  .45F,-1,0,   3,6,0,        3.4F,1.1F}, {3,2,  .25F,-1,-.4F, 2.2F,6.5F,-2, 2.6F,.85F},{3,2,  .4F,-1,.4F,    2.4F,5,2,     2.2F,.8F},  {3,2, 1,0,0,     3,5.5F,0,  .8F,2.1F},
        // mãos: crosta sobre os nós dos dedos
        {4,1, -1,-.6F,-.3F, -3,9,-.8F,    1.5F,.7F},  {4,1, -1,-.5F,.3F,   -3,9,1,       1.1F,.6F}, {4,1, 0,-.5F,-1,     -1,9,-2,       1,.55F},    {4,1, -1,0,0,   -3,8.8F,0,  .6F,1.4F},
        {5,2,  1,-.6F,-.3F,  3,9,-.8F,    1.5F,.7F},  {5,2,  1,-.5F,.3F,    3,9,1,       1.1F,.6F}, {5,2,  0,-.5F,-1,      1,9,-2,       1,.55F},    {5,2, 1,0,0,     3,8.8F,0,  .6F,1.4F},
        {6,0, -.45F,-.7F,1, -2,3,2,       5,1.6F},    {6,0,  .45F,-.7F,1,   2,3,2,       5,1.6F},   {6,0, 0,-.5F,1,       0,7,2,        3.4F,1.2F}, {6,0, 0,0,1,     0,4.5F,2,  1.1F,3},
        {7,3, -.2F,-.5F,-1, -.2F,6,-2,    2.8F,1.2F}, {7,3, -1,-.8F,0,     -2,4,0,       2.4F,.9F}, {7,3, -1,-.7F,.3F,   -2,9,.5F,      1.8F,.75F}, {7,3, 0,0,-1,     0,6,-2,   .8F,1.8F},
        {8,4,  .2F,-.5F,-1,  .2F,6,-2,    2.8F,1.2F}, {8,4,  1,-.8F,0,      2,4,0,       2.4F,.9F}, {8,4,  1,-.7F,.3F,    2,9,.5F,      1.8F,.75F}, {8,4, 0,0,-1,     0,6,-2,   .8F,1.8F},
    };
    public CrystalLayer(PlayerRenderer p) { super(p); }

    @Override public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CrystalState.View v = CrystalState.get(p.getId());
        if (v == null || p.isInvisible()) return;
        var m = getParentModel();
        ModelPart[] parts = {m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(TEX));
        for (int i = 0; i < parts.length; i++) {
            ps.pushPose();
            parts[i].translateAndRotate(ps);
            drawPart(ps, vc, light, p, v, i);
            ps.popPose();
        }
    }

    /** 1ª pessoa: os cristais do braço acompanham a mão (aproximação da pose parada do braço). */
    public static void onArm(RenderArmEvent e) {
        var p = e.getPlayer();
        CrystalState.View v = CrystalState.get(p.getId());
        if (v == null || p.isInvisible()) return;
        boolean right = e.getArm() == HumanoidArm.RIGHT;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate((right ? -5F : 5F) / 16F, 2F / 16F, 0F);
        ps.mulPose(Axis.ZP.rotation(right ? .1F : -.1F));
        drawPart(ps, e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(TEX)), e.getPackedLight(), p, v, right ? 1 : 2);
        ps.popPose();
    }

    /** Quanto a superfície visível está acima da pele, em pixels (armadura vanilla: 1,0; calças: 0,5), mais o ajuste por mod. */
    private static float inflate(AbstractClientPlayer p, int part, float y) {
        EquipmentSlot[] slots = part < 3 ? new EquipmentSlot[]{EquipmentSlot.CHEST}
            : y > 6 ? new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS} : new EquipmentSlot[]{EquipmentSlot.LEGS};
        for (EquipmentSlot slot : slots) {
            ItemStack it = p.getItemBySlot(slot);
            if (it.isEmpty() || !(it.getItem() instanceof net.minecraft.world.item.ArmorItem)) continue;
            float f = slot == EquipmentSlot.LEGS ? .5F : 1F;
            String ns = BuiltInRegistries.ITEM.getKey(it.getItem()).getNamespace() + "=";
            for (String o : CrystalConfig.OFFSETS.get()) if (o.startsWith(ns)) f += Float.parseFloat(o.substring(ns.length()));
            return f;
        }
        return .25F;
    }

    /** Altura que resta de cada peça (0 = sumiu) por estágio: grande, médio, pequeno, placa. */
    private static final float[][] KEEP = { {1, 1, 1, 1}, {.68F, 1, 0, 1}, {.32F, 0, 0, .55F}, {0, 0, 0, 0} };

    private static void drawPart(PoseStack ps, VertexConsumer vc, int light, AbstractClientPlayer p, CrystalState.View v, int part) {
        long now = System.currentTimeMillis();
        float grow = Math.min(.65F, CrystalConfig.GROW.get().floatValue()), t = v.age(), glow = CrystalConfig.GLOW.get().floatValue();
        float fade = v.endAt == 0 ? 0 : Math.min(1, (now - v.endAt) / (CrystalConfig.FADE.get().floatValue() * 1000F));
        for (int n = 0; n < C.length; n++) {
            float[] c = C[n];
            if ((int) c[1] != part) continue;
            int region = (int) c[0], stage = v.stage(region), k = n % 4;
            float b = (now - v.brokeAt[region]) / (CrystalConfig.BREAK.get().floatValue() * 1000F);   // 0..1 logo após mudar de estágio
            float keep = KEEP[stage][k], before = stage == 0 ? keep : KEEP[stage - 1][k];
            boolean breaking = b < 1 && before > keep;
            if (keep <= 0 && !breaking) continue;
            float g = Math.min(1F, Math.max(0F, (t - grow * (.08F + (region == 6 ? 0 : region < 2 ? 1 : region < 6 ? 2 : 3) * .12F + (k == 3 ? 0 : k + 1) * .055F)) / (grow * .36F)));
            g = g * g * (3F - 2F * g);
            Vector3f dir = new Vector3f(c[2], c[3], c[4]).normalize();
            float inf = inflate(p, part, c[6]);
            Vector3f base = new Vector3f(c[5], c[6], c[7]);
            // Clamp the root to the actual local cuboid, then bury it along the face normal.
            float cx = part == 1 ? -1F : part == 2 ? 1F : 0F;
            float halfX = part == 0 ? 4F : (part < 3 && p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 1.5F : 2F);
            if (part < 3 && part != 0 && p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM) cx *= .5F;
            float minY = part == 1 || part == 2 ? -2F : 0F;
            float maxY = part == 1 || part == 2 ? 10F : 12F;
            base.x = Math.max(cx-halfX, Math.min(cx+halfX, base.x));
            base.y = Math.max(minY, Math.min(maxY, base.y));
            base.z = Math.max(-2F, Math.min(2F, base.z));
            Vector3f normal = new Vector3f();
            if (Math.abs(c[7]) >= 1.9F) { normal.z = Math.signum(c[7]); base.z = normal.z * 2F; }
            else if (part == 1 || part == 2) {
                if (c[6] <= -1.9F) { normal.y = -1F; base.y = minY; }
                else { normal.x = part == 1 ? -1F : 1F; base.x = cx + normal.x * halfX; }
            } else { normal.x = Math.signum(c[5]); base.x = cx + normal.x * halfX; }
            base.add(new Vector3f(normal).mul(inf - (k == 3 ? .65F : 1.15F)));
            Vector3f u = dir.cross(Math.abs(dir.y) < .9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0), new Vector3f()).normalize(), w = dir.cross(u, new Vector3f());
            if (g <= 0) {
                if (t > grow * .08F) crack(ps, vc, new Vector3f(base).add(new Vector3f(dir).mul(k == 3 ? .4F : .9F)), u, w, 1.8F, n);
                continue;
            }
            // brilho: irregular quando rachado
            float flick = stage == 0 ? 1 : .35F + .65F * Math.abs((float) Math.sin(now / (stage == 1 ? 130.0 : 70.0) + region * 2));
            int lit = LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * glow * flick * (1 - fade))), LightTexture.sky(light));
            Vector3f at = new Vector3f(base).add(dir.x * fade * 3, dir.y * fade * 3 + fade * fade * 9, dir.z * fade * 3);
            float size = g * (1 - fade * .7F), len = c[8] * size, rad = c[9] * (.4F + .6F * size);
            if (keep > 0) crystal(ps, vc, at, dir, u, w, len, rad, n, keep, stage, lit, 1 - fade);
            if (breaking && fade == 0) {                       // pedaços que se soltaram: voam, giram e caem
                for (int j = 0; j < 4; j++) {
                    float h = keep + (before - keep) * (j + .5F) / 4;
                    Vector3f side = new Vector3f(u).mul((float) Math.cos(j * 1.7F + n)).add(new Vector3f(w).mul((float) Math.sin(j * 1.7F + n)));
                    Vector3f pos = new Vector3f(base).add(new Vector3f(dir).mul(c[8] * h + b * 3)).add(new Vector3f(side).mul(b * 6)).add(0, -b * 3 + b * b * 11, 0);
                    Vector3f spin = new Vector3f(dir).rotateAxis(b * 9 + j, side.x, side.y, side.z);
                    crystal(ps, vc, pos, spin, u, w, c[9] * 1.4F * (1 - b * .5F), c[9] * .55F * (1 - b * .5F), n + j, 1, 0, lit, 1 - b);
                }
            }
        }
    }

    /** Prisma irregular de 5 lados. keep < 1 = ponta ARRANCADA (topo serrilhado); stage > 0 = rachaduras em zigue-zague nas faces. */
    private static void crystal(PoseStack ps, VertexConsumer vc, Vector3f base, Vector3f dir, Vector3f u, Vector3f w, float len, float rad, int seed, float keep, int stage, int light, float alpha) {
        Vector3f[] lo = new Vector3f[5], hi = new Vector3f[5];
        for (int i = 0; i < 5; i++) {
            float a = (float) (i * Math.PI * .4 + seed), j = .75F + .45F * Math.abs((float) Math.sin(seed * 7.3F + i * 3.1F));
            Vector3f off = new Vector3f(u).mul((float) Math.cos(a)).add(new Vector3f(w).mul((float) Math.sin(a))).mul(rad * j);
            float h = len * (.45F + .2F * j);
            if (keep < 1) h = len * keep * (i % 2 == 0 ? 1.25F : .6F);
            lo[i] = new Vector3f(base).add(off);
            hi[i] = new Vector3f(base).add(off.mul(.8F, new Vector3f())).add(new Vector3f(dir).mul(h));
        }
        Vector3f tip = new Vector3f(base).add(new Vector3f(dir).mul(keep < 1 ? len * keep * .55F : len)).add(new Vector3f(u).mul(rad * .25F));
        int al = (int) (240 * alpha) << 24;
        int[] col = {0x536ACB, 0x8879E8, 0x303B78, 0xA9D9FF, 0x6250A9};
        if (seed % 4 == 3) col = new int[]{0x34394E, 0x515A78, 0x24283A, 0x737D9D, 0x42475F};
        for (int i = 0; i < 5; i++) {
            int k = (i + 1) % 5, rgb = col[(i + seed) % 5];
            tri(ps, vc, lo[i], lo[k], hi[k], al | rgb, light);
            tri(ps, vc, lo[i], hi[k], hi[i], al | rgb, light);
            // topo quebrado mostra o miolo claro; ponta inteira é facetada
            tri(ps, vc, hi[i], hi[k], tip, al | (keep < 1 ? (i % 2 == 0 ? 0xD5F4FF : 0xA99BFF) : col[(i + seed + 3) % 5]), light);
        }
        if (stage > 0) for (int i = 0; i < 5; i += stage == 1 ? 2 : 1) {
            int k = (i + 1) % 5;
            Vector3f a = new Vector3f(lo[i]).lerp(lo[k], .5F), end = new Vector3f(hi[i]).lerp(hi[k], .5F);
            Vector3f mid = new Vector3f(a).lerp(end, .5F).lerp(hi[i], .45F);
            Vector3f out = new Vector3f(a).sub(base).normalize().mul(.08F);
            line(ps, vc, a.add(out), mid.add(out), .16F * stage, light);
            line(ps, vc, mid, end.add(out), .12F * stage, light);
        }
    }

    /** Rachadura: contorno escuro com núcleo incandescente (dois lados). */
    private static void line(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, float width, int light) {
        Vector3f d = new Vector3f(b).sub(a);
        Vector3f out = new Vector3f(a).add(b).normalize();
        Vector3f s = d.cross(Math.abs(d.y) < Math.abs(d.x) + Math.abs(d.z) ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0), out).normalize().mul(width);
        quad(ps, vc, a, b, s, 0xFF17152C, light);
        Vector3f lift = new Vector3f(s).cross(d).normalize().mul(.03F);
        for (float side : new float[]{1, -1})
            quad(ps, vc, new Vector3f(a).add(lift.x * side, lift.y * side, lift.z * side), new Vector3f(b).add(lift.x * side, lift.y * side, lift.z * side), new Vector3f(s).mul(.35F), 0xFFB9E9FF, 0xF000F0);
    }
    private static void quad(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, Vector3f s, int argb, int light) {
        Vector3f a1 = new Vector3f(a).add(s), a2 = new Vector3f(a).sub(s), b1 = new Vector3f(b).add(s), b2 = new Vector3f(b).sub(s);
        tri(ps, vc, a1, b1, b2, argb, light);
        tri(ps, vc, a1, b2, a2, argb, light);
    }
    /** Fissuras mágicas no corpo/armadura antes de o cristal brotar. */
    private static void crack(PoseStack ps, VertexConsumer vc, Vector3f c, Vector3f u, Vector3f w, float r, int seed) {
        for (int k = 0; k < 3; k++) {
            Vector3f e = new Vector3f(u).mul((float) Math.cos(k * 2.1F + seed)).add(new Vector3f(w).mul((float) Math.sin(k * 2.1F + seed))).mul(r).add(c);
            line(ps, vc, new Vector3f(c), e, .14F, 0xF000F0);
        }
    }

    private static void tri(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, Vector3f c, int argb, int light) {
        Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
        for (Vector3f q : new Vector3f[]{a, b, c, c})
            vc.addVertex(ps.last(), q.x / 16F, q.y / 16F, q.z / 16F).setColor(argb).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), n.x, n.y, n.z);
    }
}
