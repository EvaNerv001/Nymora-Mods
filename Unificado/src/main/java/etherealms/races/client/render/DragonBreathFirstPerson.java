package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.client.render.MaskMotion.Curve;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.race.BreathState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * SOPRO DE FOGO em PRIMEIRA PESSOA. O jogo não mostra o corpo na 1ª pessoa, então desenhamos os DOIS braços no espaço da câmera
 * na mesma linha do tempo de DragonMotion/BreathState: mãos sobem e se juntam diante do peito (acumulando fogo), abrem de repente
 * e ficam abertas para os lados, baixas, enquanto o fogo sai (partículas em DragonFxRenderer); depois voltam ao repouso.
 * Se a Armadura de Escamas está ativa, as escamas dos braços acompanham essas mãos.
 * Espaço = o do modelo do jogador (Y para baixo, frente = -Z), origem na altura dos olhos (igual a MaskFirstPerson / SmashFirstPerson).
 */
public final class DragonBreathFirstPerson {
    private static final float E = BreathState.LEN;
    //                                  t:  0      .55     1.20    1.32    1.40    1.70    2.60    fim
    private static final Curve RX = new Curve(0.0000F, -1.00F, 0.2553F, -1.45F, 0.5572F, -1.65F, 0.6128F, -1.00F, 0.6500F, -.60F, 0.9500F, -.55F, 1.8500F, -.70F, E, -1.00F);   // xRot (neg = frente/cima)
    private static final Curve RY = new Curve(0.0000F, .15F, 0.2553F, .50F, 0.5572F, .62F, 0.6128F, -.20F, 0.6500F, -.55F, 0.9500F, -.60F, 1.8500F, -.40F, E, .15F);              // giro para o centro (neg = para fora)
    private static final Curve DN = new Curve(0.0000F, 0, 0.2553F, -1F, 0.5572F, -2F, 0.6128F, 2F, 0.6500F, 4F, 1.8500F, 4F, E, 0);                                              // descer (px)
    private static final Curve BK = new Curve(0.0000F, 0, 0.2553F, -1F, 0.5572F, -2F, 0.6128F, 1F, 0.6500F, 2F, 1.8500F, 1F, E, 0);                                              // recuo (px; negativo = avança)
    private static float smooth(float x) { x = Math.max(0F, Math.min(1F, x)); return x * x * (3F - 2F * x); }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }

    public static void onHand(RenderHandEvent e) {
        // V2: preserve vanilla first-person hands and held items.
    }

    private static void arm(ModelPart a, ModelPart sleeve, float x, float xr, float yaw, float down, float back, PoseStack ps, VertexConsumer vc, int light) {
        a.setPos(x, 2F + down, back); a.xRot = xr; a.yRot = yaw; a.zRot = 0F; a.visible = true;
        sleeve.copyFrom(a); sleeve.visible = true;
        a.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
    }
    private DragonBreathFirstPerson() {}
}
