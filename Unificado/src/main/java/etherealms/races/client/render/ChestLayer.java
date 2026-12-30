package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.race.RaceTraits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Peito do personagem FEMININO: duas cunhas coladas na frente do tronco, de uma ponta do tronco à outra (8 px = a largura inteira do tronco),
 * que usam a PRÓPRIA SKIN do jogador como textura (a faixa do peito do corpo e, por cima, a da camada da blusa/jaqueta),
 * então a roupa da skin continua no peito. As laterais NÃO usam textura inventada: pegam a faixa da LATERAL do tronco da skin (u16..20 / u28..32),
 * na mesma altura do peito, então a cor da lateral é a da roupa/pele do jogador (nunca preta).
 * Segue o tronco (agachar, bote, giro). Some com peitoral de armadura equipado. Ajuste o tamanho em W/H/D abaixo.
 */
public class ChestLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // px do modelo: largura de cada lado (2 x 4 = 8 = o tronco todo), altura, quanto sai do tronco (na base), onde começa (de cima), vão do meio
    private static final float W = 3.6F, H = 3.2F, D = 0.8F, Y0 = 2.0F, GAP = 0F;   // menor (era W4 H3.8 D1.3)
    public ChestLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    private static boolean female(AbstractClientPlayer p) {
        if (RaceLayer.PREVIEW != null && p == Minecraft.getInstance().player) return !"human".equals(RaceLayer.PREVIEW.race()) && RaceTraits.gender(RaceLayer.PREVIEW.race()) && RaceLayer.PREVIEW.gender() == 1 && !RaceLayer.PREVIEW.race().isEmpty();
        if (!p.hasData(ModData.CUSTOM)) return false;
        Customization.Data d = p.getData(ModData.CUSTOM);
        return !"human".equals(d.race()) && !d.race().isEmpty() && RaceTraits.gender(d.race()) && d.gender() == 1;
    }

    private static Customization.Data data(AbstractClientPlayer p) {
        if (RaceLayer.PREVIEW != null && p == Minecraft.getInstance().player) return RaceLayer.PREVIEW;
        return p.hasData(ModData.CUSTOM) ? p.getData(ModData.CUSTOM) : null;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float pt, float age, float headYaw, float headPitch) {
        if (p.isInvisible() || RaceLayer.shape(p,"slime") || RaceLayer.shape(p,"celestial") || SkinFit.uses(RaceLayer.raceOf(p)) || !female(p) || !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) return;
        var tex = p.getSkin().texture();
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(tex));
        int ov = LivingEntityRenderer.getOverlayCoords(p, 0F);
        BbModel cm = RaceModels.chestModel();                                  // peito.bbmodel (modelos_bbmodel/peito/): se existir, ele manda; textura = a skin do jogador
        Customization.Data d = data(p);
        if (cm != null && d != null) {
            ps.pushPose();
            try {
                ps.translate(0F, 1.501F, 0F);                                  // pés do jogador (igual ao RaceLayer)
                ps.scale(1F / 16F, -1F / 16F, 1F / 16F);                       // pixels do Blockbench (Y para cima)
                cm.render(ps, vc, light, ov, d, BbModel.Anim.of(getParentModel(), age, amount));
                return;
            } catch (Exception ex) { RaceModels.failChest(ex); }               // erro: desliga o arquivo e volta para o peito do código
            finally { ps.popPose(); }
        }
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);                       // espaço do tronco (blocos; Y para baixo; frente = -Z)
        box(ps, vc, light, ov, 0F, 20F, 20F);                               // pele/blusa do corpo (tronco: frente u20..28, v20..32; laterais u16..20 e u28..32)
        if (p.isModelPartShown(PlayerModelPart.JACKET)) box(ps, vc, light, ov, 0.2F, 20F, 36F);   // camada da blusa/jaqueta (mesmo desenho, 16 px abaixo: frente v36..48)
        ps.popPose();
    }

    /**
     * Dois "calços" (cunha: topo rente ao tronco, base reta saindo D px para a frente), juntos de uma ponta à outra do tronco.
     * infl = engorda (camada externa da blusa); u0/v0 = canto de cima-esquerda da FRENTE do tronco na skin 64x64 (a v da faixa do peito = v0 + y, igual ao tronco).
     */
    private static final float[][] PROFILE = {{0F, 0F}, {0.60F, 1F}, {1F, 0F}};   // perfil de lado, como no desenho: sai rente ao corpo, desce até a ponta (73% da altura) e volta ao corpo
    private static void box(PoseStack ps, VertexConsumer vc, int light, int ov, float infl, float u0, float v0) {
        float y0 = Y0 - infl, y1 = Y0 + H + infl, zb = -2F + 0.01F, dd = D + infl;
        int n = PROFILE.length;
        float[] y = new float[n], z = new float[n], dp = new float[n];
        for (int i = 0; i < n; i++) { y[i] = y0 + (y1 - y0) * PROFILE[i][0]; dp[i] = dd * PROFILE[i][1]; z[i] = -2F - dp[i] - (PROFILE[i][1] > 0F ? 0F : infl); }
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            float xa = left ? GAP : -GAP - W, xb = xa + W;
            float x0 = xa - (side == 0 ? infl : 0F), x1 = xb + (left ? infl : 0F);
            float uL = left ? u0 + (4F - W) : u0 + 4F, uR = uL + W;
            // frente: faixas que seguem a curva (cada faixa pega as linhas da skin na altura real)
            for (int i = 0; i < n - 1; i++) {
                float dy = y[i + 1] - y[i], dz = z[i + 1] - z[i], len = (float) Math.sqrt(dy * dy + dz * dz);
                float ny = dz / len, nz = -dy / len;
                quad(ps, vc, light, ov, x1, y[i], z[i], uL, v0 + y[i], x0, y[i], z[i], uR, v0 + y[i], x0, y[i + 1], z[i + 1], uR, v0 + y[i + 1], x1, y[i + 1], z[i + 1], uL, v0 + y[i + 1], 0, ny, nz);
            }
            // lateral de FORA: leque de triângulos do topo até a curva (pega a faixa da lateral do tronco)
            float ue = left ? u0 : u0 + 8F, sg = left ? -1F : 1F, sx = left ? x1 : x0;
            for (int i = 0; i < n - 1; i++)
                quad(ps, vc, light, ov, sx, y0, zb, ue, v0 + y0, sx, y[i], z[i], ue + sg * dp[i], v0 + y[i], sx, y[i + 1], z[i + 1], ue + sg * dp[i + 1], v0 + y[i + 1], sx, y[i + 1], z[i + 1], ue + sg * dp[i + 1], v0 + y[i + 1], left ? 1 : -1, 0, 0);
        }
    }
    /** Um quad com UV própria em cada vértice (triângulo = o 4º vértice repete o 3º). Coordenadas em px do modelo e da skin 64x64. */
    private static void quad(PoseStack ps, VertexConsumer vc, int light, int ov,
                             float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
                             float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv,
                             float nx, float ny, float nz) {
        PoseStack.Pose p = ps.last();
        float[][] c = {{ax, ay, az, au, av}, {bx, by, bz, bu, bv}, {cx, cy, cz, cu, cv}, {dx, dy, dz, du, dv}};
        for (float[] v : c) vc.addVertex(p, v[0] / 16F, v[1] / 16F, v[2] / 16F).setColor(-1).setUv(v[3] / 64F, v[4] / 64F).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
    }
}
