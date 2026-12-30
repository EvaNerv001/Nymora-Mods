package etherealms.races.race;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.data.Profile;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Comandos de admin (nível 2): /raca resetar <jogador> (só raça e aparência) · /raca resetar_tudo <jogador> (personagem inteiro) · /raca definir <jogador> <raça> (troca só a raça). */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class RaceCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("raca").requires(s -> s.hasPermission(2))
            .then(Commands.literal("resetar").then(Commands.argument("jogador", EntityArgument.player())
                .executes(c -> softReset(c.getSource(), EntityArgument.getPlayer(c, "jogador")))))
            .then(Commands.literal("resetar_tudo").then(Commands.argument("jogador", EntityArgument.player())
                .executes(c -> reset(c.getSource(), EntityArgument.getPlayer(c, "jogador")))))
            .then(Commands.literal("definir").then(Commands.argument("jogador", EntityArgument.player())
                .then(Commands.argument("raca", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Races.ids(), b))
                    .executes(c -> set(c.getSource(), EntityArgument.getPlayer(c, "jogador"), StringArgumentType.getString(c, "raca")))))));
    }

    /** Renascer: apaga só a raça (nome, idade, profissão, história e assinatura ficam). O cliente reabre direto na escolha de raça + aparência. */
    public static void partialReset(ServerPlayer p) {
        p.setData(ModData.CUSTOM, p.getData(ModData.CUSTOM).withRace(""));
        RacePowers.refresh(p);
        etherealms.races.entity.ImpProgress.resetChoice(p);
    }
    private static int softReset(CommandSourceStack src, ServerPlayer p) {
        partialReset(p);
        src.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + " vai escolher raça e aparência de novo. (Para apagar tudo: /raca resetar_tudo)"), true);
        return 1;
    }
    private static int reset(CommandSourceStack src, ServerPlayer p) {
        p.setData(ModData.SIGNATURE, "");
        p.setData(ModData.PROFILE, Profile.EMPTY);
        p.setData(ModData.CUSTOM, Customization.Data.DEFAULT);                 // raça vazia = "não criado": a tela de criação abre de novo
        RacePowers.refresh(p);
        etherealms.races.entity.ImpProgress.resetChoice(p);
        src.sendSuccess(() -> Component.literal("Personagem de " + p.getGameProfile().getName() + " resetado."), true);
        return 1;
    }
    private static int set(CommandSourceStack src, ServerPlayer p, String race) {
        if (!Races.known(race)) { src.sendFailure(Component.literal("Raça desconhecida. Opções: " + String.join(", ", Races.ids()))); return 0; }
        p.setData(ModData.CUSTOM, p.getData(ModData.CUSTOM).withRace(race));
        RacePowers.refresh(p);
        etherealms.races.entity.ImpProgress.resetChoice(p);
        src.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + " agora é " + race + "."), true);
        return 1;
    }
    private RaceCommands() {}
}
