package br.com.nymora.events.tavern;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static br.com.nymora.events.tavern.TavernMatch.*;

 /**
  * Isolated server-side sessions. The GUI receives safe clientbound snapshots;
  * all actions run through the existing authenticated commands. No world effects.
  */
public final class TavernService {
    private static final int AI_DELAY = 24, IDLE_LIMIT = 20*30, MATCH_LIMIT = 20*300,
            REPLAY_DELAY = 20*30, WIN_XP = 5;
    private final Map<UUID, Session> games = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private long ticks;

    private static final class Session {
        final TavernMatch match = new TavernMatch(new Random());
        final String token = UUID.randomUUID().toString();
        final ResourceKey<Level> dimension;
        final long started;
        long nextAction, idleDeadline;
        boolean graphical=true;
        String message="A Demônia aguarda sua primeira escolha.";
        Session(ServerPlayer player, long now) {
            dimension = player.level().dimension();
            started = now;
            idleDeadline = now+IDLE_LIMIT;
        }
    }

    public void registerCommands(RegisterCommandsEvent event) {
        RequiredArgumentBuilder<CommandSourceStack, Integer> revision =
                Commands.argument("versao", IntegerArgumentType.integer(0));
        for (Action action : Action.values()) {
            revision.then(Commands.literal(TavernView.commandName(action)).executes(ctx -> act(
                    ctx.getSource().getPlayerOrException(),
                    StringArgumentType.getString(ctx, "partida"),
                    IntegerArgumentType.getInteger(ctx, "versao"), action)));
        }
        revision.then(Commands.literal("sair").executes(ctx -> leaveClicked(
                ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "partida"),
                IntegerArgumentType.getInteger(ctx, "versao"))));
        event.getDispatcher().register(Commands.literal("taberna")
                .executes(c -> start(c.getSource().getPlayerOrException()))
                .then(Commands.literal("iniciar").executes(c -> start(c.getSource().getPlayerOrException())))
                .then(Commands.literal("status").executes(c -> status(c.getSource().getPlayerOrException(),true)))
                .then(Commands.literal("chat").executes(c -> status(c.getSource().getPlayerOrException(),false)))
                .then(Commands.literal("ajuda").executes(c -> help(c.getSource().getPlayerOrException())))
                .then(Commands.literal("sair").executes(c -> leave(c.getSource().getPlayerOrException())))
                .then(Commands.literal("acao")
                        .then(Commands.argument("partida", StringArgumentType.word()).then(revision))));
    }

    private int start(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            tell(player, "Você precisa estar vivo e fora do modo espectador.", ChatFormatting.RED);
            return 0;
        }
        UUID id = player.getUUID();
        Session existing = games.get(id);
        if (existing != null) { existing.graphical=true; render(player, existing, true); return 0; }
        long wait = cooldowns.getOrDefault(id, 0L)-ticks;
        if (wait > 0) {
            tell(player, "A mesa reabre em "+((wait+19)/20)+"s.", ChatFormatting.YELLOW);
            return 0;
        }
        Session s = new Session(player, ticks);
        games.put(id, s);
        tell(player, "TABERNA DA DEMÔNIA", ChatFormatting.LIGHT_PURPLE);
        tell(player, "Demônia: “Sente-se, viajante. Qual taça guarda a maldição?”", ChatFormatting.GOLD);
        help(player);
        render(player, s, true);
        return 1;
    }

    private int help(ServerPlayer player) {
        tell(player, "Cinco taças: 2 orvalhos (0), 2 brasas (+2) e 1 néctar (+4). A ordem é oculta.", ChatFormatting.GRAY);
        tell(player, "Receba ou ofereça a próxima taça. Tomar orvalho na própria vez dá outra jogada. Chegar a 12 de maldição perde.", ChatFormatting.GRAY);
        tell(player, "Olho: espie a próxima taça. Selo: reduz em 2 a próxima maldição. Ruptura: descarta a próxima taça. Cada carta é única; uma por jogada.", ChatFormatting.GRAY);
        tell(player, "Use a mesa gráfica ou /taberna chat para jogar pelo chat. Limite: 5 min ou 28 taças servidas; 30s sem jogar encerra sem prêmio.", ChatFormatting.GRAY);
        return 1;
    }

    private int status(ServerPlayer player, boolean graphical) {
        Session s = games.get(player.getUUID());
        if (s == null) {
            tell(player, "Nenhuma partida ativa. Use /taberna iniciar.", ChatFormatting.YELLOW);
            return 0;
        }
        s.graphical=graphical;
        render(player, s, graphical);
        return 1;
    }

    private int act(ServerPlayer player, String token, int revision, Action action) {
        Session s = games.get(player.getUUID());
        if (s == null || !s.token.equals(token) || s.match.revision() != revision
                || !validPlayer(player, s) || ticks >= s.idleDeadline || ticks-s.started >= MATCH_LIMIT) {
            tell(player, "Essa opção expirou. Use /taberna status.", ChatFormatting.YELLOW);
            return 0;
        }
        Transition step = s.match.act(Side.PLAYER, action);
        if (!step.accepted()) {
            tell(player, step.text(), ChatFormatting.RED);
            return 0;
        }
        s.message=step.text();
        if (!s.graphical) tell(player, step.text(), ChatFormatting.WHITE);
        afterAction(player, s);
        return 1;
    }

    private void afterAction(ServerPlayer player, Session s) {
        if (s.match.result() != Result.ACTIVE) { finish(player, s); return; }
        if (s.match.turn() == Side.DEMON) {
            s.nextAction = ticks+AI_DELAY;
            s.idleDeadline = Long.MAX_VALUE;
        } else {
            s.idleDeadline = ticks+IDLE_LIMIT;
        }
        render(player, s, false);
    }

    private int leaveClicked(ServerPlayer player, String token, int revision) {
        Session s = games.get(player.getUUID());
        if (s == null || !s.token.equals(token) || s.match.revision() != revision) {
            tell(player, "Essa opção expirou. Use /taberna status.", ChatFormatting.YELLOW);
            return 0;
        }
        return leave(player);
    }

    private int leave(ServerPlayer player) {
        Session s = games.get(player.getUUID());
        if (s == null) { tell(player, "Nenhuma partida ativa.", ChatFormatting.YELLOW); return 0; }
        s.match.abandon();
        finish(player, s);
        return 1;
    }

    public void tick(ServerTickEvent.Post event) {
        ticks++;
        if (ticks%200 == 0) cooldowns.entrySet().removeIf(e -> e.getValue() <= ticks);
        if (games.isEmpty()) return;
        // A copy permits finish() to remove the current match safely.
        for (UUID id : java.util.List.copyOf(games.keySet())) {
            Session s = games.get(id);
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player == null) { games.remove(id); continue; }
            if (!validPlayer(player, s)) {
                s.match.abandon();
                finish(player, s);
            } else if (ticks >= s.idleDeadline) {
                s.match.abandon();
                tell(player, "Tempo de jogada esgotado.", ChatFormatting.YELLOW);
                finish(player, s);
            } else if (ticks-s.started >= MATCH_LIMIT) {
                s.match.finishByScore();
                finish(player, s);
            } else if (s.match.turn() == Side.DEMON && ticks >= s.nextAction) {
                Transition step = s.match.act(Side.DEMON, s.match.demonAction());
                if (!step.accepted()) { // Fail closed; no endless AI loop or payout.
                    s.match.abandon();
                    finish(player, s);
                    continue;
                }
                s.message=step.text();
                if (!s.graphical) tell(player, step.text(), ChatFormatting.LIGHT_PURPLE);
                afterAction(player, s);
            } else if (s.graphical && ticks%20==0) {
                sendView(player,s,false);
            }
        }
    }

    private boolean validPlayer(ServerPlayer player, Session s) {
        return player.isAlive() && !player.isSpectator() && player.level().dimension().equals(s.dimension);
    }

    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        if (games.remove(id) != null) cooldowns.put(id, ticks+REPLAY_DELAY);
    }

    public void shutdown(ServerStoppedEvent event) {
        games.clear();
        cooldowns.clear();
        ticks = 0;
    }

    private void finish(ServerPlayer player, Session s) {
        // Remove before granting anything; stale clicks cannot grant twice.
        if (!games.remove(player.getUUID(), s)) return;
        cooldowns.put(player.getUUID(), ticks+REPLAY_DELAY);
        s.message=switch(s.match.result()) {
            case PLAYER_WON -> "Vitória! Você recebeu "+WIN_XP+" XP.";
            case DEMON_WON -> "Derrota! A Demônia venceu.";
            case DRAW -> "Empate.";
            case ABANDONED -> "Partida encerrada sem recompensa.";
            default -> "Partida encerrada.";
        };
        if (s.graphical) sendView(player,s,false);
        switch (s.match.result()) {
            case PLAYER_WON -> {
                player.giveExperiencePoints(WIN_XP);
                tell(player, "Vitória! A Demônia perdeu o duelo. Recompensa: "+WIN_XP+" XP.", ChatFormatting.GREEN);
            }
            case DEMON_WON -> tell(player, "Derrota! A Demônia venceu o duelo.", ChatFormatting.RED);
            case DRAW -> tell(player, "Empate. Nenhuma das duas maldições prevaleceu.", ChatFormatting.GOLD);
            case ABANDONED -> tell(player, "Partida encerrada sem recompensa.", ChatFormatting.GRAY);
            default -> throw new IllegalStateException("Cannot finish active game");
        }
        tell(player, "Placar: você "+s.match.curse(Side.PLAYER)+" | Demônia "+s.match.curse(Side.DEMON)
                +" — nova partida em 30s.", ChatFormatting.GRAY);
    }

    private void sendView(ServerPlayer player, Session s, boolean open) {
        int matchSeconds=(int)Math.max(0,(MATCH_LIMIT-(ticks-s.started)+19)/20);
        int turnSeconds=s.match.turn()==Side.PLAYER && s.match.result()==Result.ACTIVE
                ? (int)Math.max(0,(s.idleDeadline-ticks+19)/20) : 0;
        PacketDistributor.sendToPlayer(player,new TavernViewPayload(
                TavernView.capture(s.match,s.token,matchSeconds,turnSeconds,s.message),open));
    }

    private void render(ServerPlayer player, Session s, boolean open) {
        if (s.graphical) { sendView(player,s,open); return; }
        TavernMatch m = s.match;
        Counts c = m.counts();
        int remaining = (int)Math.max(0, (MATCH_LIMIT-(ticks-s.started)+19)/20);
        player.sendSystemMessage(Component.literal("── TABERNA • Bandeja "+m.round()+" ──")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("Você ").withStyle(ChatFormatting.AQUA)
                .append(meter(m.curse(Side.PLAYER)))
                .append(Component.literal("  "+m.curse(Side.PLAYER)+"/"+LIMIT
                        +(m.ward(Side.PLAYER)?" [Selo]":"")).withStyle(ChatFormatting.AQUA)));
        player.sendSystemMessage(Component.literal("Demônia ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(meter(m.curse(Side.DEMON)))
                .append(Component.literal("  "+m.curse(Side.DEMON)+"/"+LIMIT
                        +(m.ward(Side.DEMON)?" [Selo]":"")).withStyle(ChatFormatting.LIGHT_PURPLE)));
        tell(player, "Taças restantes: "+c.dew()+" Orvalho | "+c.ember()+" Brasa | "+c.abyss()+" Néctar"
                +"  •  "+m.moves()+"/"+MAX_MOVES+"  •  "+remaining+"s", ChatFormatting.GRAY);
        if (m.turn() == Side.PLAYER) {
            Cup known = m.knownCup(Side.PLAYER);
            if (known != null) tell(player, "Seu Olho revelou: "+known.label, ChatFormatting.GOLD);
            player.sendSystemMessage(Component.literal("Sua vez: ").withStyle(ChatFormatting.GOLD)
                    .append(control(s, Action.SELF, "Receber", ChatFormatting.AQUA))
                    .append(Component.literal("  "))
                    .append(control(s, Action.OFFER, "Oferecer", ChatFormatting.LIGHT_PURPLE)));
            MutableComponent cards = Component.literal("Cartas: ").withStyle(ChatFormatting.GRAY);
            cards.append(control(s, Action.PEEK, "Olho", ChatFormatting.GOLD));
            cards.append(Component.literal("  ")).append(control(s, Action.WARD, "Selo", ChatFormatting.GOLD));
            cards.append(Component.literal("  ")).append(control(s, Action.DISCARD, "Ruptura", ChatFormatting.GOLD));
            player.sendSystemMessage(cards);
        } else {
            tell(player, "A Demônia está decidindo...", ChatFormatting.DARK_PURPLE);
        }
        player.sendSystemMessage(link("Sair", "/taberna acao "+s.token+" "+m.revision()+" sair", ChatFormatting.GRAY));
    }

    private MutableComponent control(Session s, Action action, String label, ChatFormatting color) {
        Card card = action.card();
        if (card != null && !s.match.hasCard(Side.PLAYER, card))
            return Component.literal("["+label+" ✓]").withStyle(ChatFormatting.DARK_GRAY);
        if (!s.match.can(Side.PLAYER, action))
            return Component.literal("["+label+"]").withStyle(ChatFormatting.DARK_GRAY);
        return link(label, "/taberna acao "+s.token+" "+s.match.revision()+" "+TavernView.commandName(action), color);
    }
    private static MutableComponent link(String name, String cmd, ChatFormatting color) {
        return Component.literal("["+name+"]").withStyle(style -> style.withColor(color)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)));
    }
    private static MutableComponent meter(int amount) {
        return Component.literal("■".repeat(amount)).withStyle(ChatFormatting.RED)
                .append(Component.literal("□".repeat(LIMIT-amount)).withStyle(ChatFormatting.DARK_GRAY));
    }
    private static void tell(ServerPlayer player, String text, ChatFormatting color) {
        player.sendSystemMessage(Component.literal(text).withStyle(color));
    }
}
