package etherealms.races.pet;

import etherealms.races.network.PhantomFxPacket;
import etherealms.races.race.PhantomReflex;
import net.minecraft.server.level.ServerPlayer;

/**
 * ESPAÇO RESERVADO para a interação animada da Kitsune (a animação nova encaixa aqui, sem mexer na roda).
 * Chamado pelo servidor quando o jogador escolhe uma ação da Mini Kitsune na roda (ver Pets, pet "mini_kitsune").
 *   - Hoje: "pet" dispara a fase PET do Reflexo Fantasma (PhantomReflex.interact), que o cliente já anima em PhantomReflexFx.
 *   - Para a nova animação: troque/estenda o case abaixo (por ex. enviar outra fase em PhantomFxPacket) e trate essa fase em
 *     client/render/PhantomReflexFx (raposa) e client/render/ImpPet (pose do jogador). Para ações novas: acrescente-as em Pets.
 */
public final class KitsuneInteraction {
    public static void run(ServerPlayer sp, String actionId) {
        switch (actionId) {
            case "pet" -> PhantomReflex.interact(sp, PhantomFxPacket.PET);
            default -> { /* TODO: novas interações da Kitsune */ }
        }
    }
    private KitsuneInteraction() {}
}
