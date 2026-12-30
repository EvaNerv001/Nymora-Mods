package br.com.nymora.events.tavern;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Random;

/**
 * Authoritative, Minecraft-independent rules for one duel.
 * Never serialize the deck: only its public counts and a player's own peek.
 * All mutations are performed on the server thread.
 */
public final class TavernMatch {
    public static final int LIMIT = 12, MAX_MOVES = 28;
    public enum Side {
        PLAYER, DEMON;
        public Side other() { return this == PLAYER ? DEMON : PLAYER; }
        public String label() { return this == PLAYER ? "Você" : "Demônia"; }
    }
    public enum Cup {
        DEW("Orvalho lunar", 0), EMBER("Brasa violeta", 2), ABYSS("Néctar abissal", 4);
        public final String label;
        public final int power;
        Cup(String label, int power) { this.label = label; this.power = power; }
    }
    public enum Card {
        PEEK("Olho da noite"), WARD("Selo protetor"), DISCARD("Ruptura");
        public final String label;
        Card(String label) { this.label = label; }
    }
    public enum Action {
        SELF, OFFER, PEEK, WARD, DISCARD;
        public Card card() {
            return switch (this) {
                case PEEK -> Card.PEEK;
                case WARD -> Card.WARD;
                case DISCARD -> Card.DISCARD;
                default -> null;
            };
        }
    }
    public enum Cue { NONE, DEMON_SIP, DEMON_OFFER, DEMON_CARD }
    public enum Result { ACTIVE, PLAYER_WON, DEMON_WON, DRAW, ABANDONED }
    public record Counts(int dew, int ember, int abyss) {
        public int total() { return dew+ember+abyss; }
        public int harmful() { return ember+abyss; }
    }
    public record Transition(boolean accepted, String text) {}

    private static final class Participant {
        int curse;
        boolean ward;
        Cup peek;
        final EnumSet<Card> cards = EnumSet.allOf(Card.class);
    }

    private final Random random;
    private final ArrayDeque<Cup> tray = new ArrayDeque<>();
    private final EnumMap<Side, Participant> fighters = new EnumMap<>(Side.class);
    private Side turn = Side.PLAYER;
    private Result result = Result.ACTIVE;
    private int moves, rounds, revision;
    private boolean cardUsed;
    private Cue cue = Cue.NONE;

    public TavernMatch(Random random) {
        this.random = Objects.requireNonNull(random);
        for (Side s : Side.values()) fighters.put(s, new Participant());
        refill();
    }

    public Cue cue() { return cue; }
    public Side turn() { return turn; }
    public Result result() { return result; }
    public int moves() { return moves; }
    public int round() { return rounds; }
    public int revision() { return revision; }
    public int curse(Side side) { return fighters.get(side).curse; }
    public boolean ward(Side side) { return fighters.get(side).ward; }
    public Cup knownCup(Side side) { return fighters.get(side).peek; }
    public boolean hasCard(Side side, Card card) { return fighters.get(side).cards.contains(card); }
    public boolean cardUsed() { return cardUsed; }

    public Counts counts() {
        int dew = 0, ember = 0, abyss = 0;
        for (Cup cup : tray) switch (cup) {
            case DEW -> dew++;
            case EMBER -> ember++;
            case ABYSS -> abyss++;
        }
        return new Counts(dew, ember, abyss);
    }

    public boolean can(Side actor, Action action) {
        if (result != Result.ACTIVE || turn != actor || action == null) return false;
        Card card = action.card();
        Participant p = fighters.get(actor);
        if (card == null) return true;
        if (cardUsed || !p.cards.contains(card)) return false;
        return switch (card) {
            case PEEK -> p.peek == null && counts().total() > 1
                    && counts().dew() != counts().total()
                    && counts().ember() != counts().total()
                    && counts().abyss() != counts().total();
            case WARD -> !p.ward;
            case DISCARD -> true;
        };
    }

    public Transition act(Side actor, Action action) {
        if (!can(actor, action)) return new Transition(false, "Jogada indisponível.");
        revision++;
        cue = Cue.NONE;
        Participant p = fighters.get(actor);
        Card card = action.card();
        if (card != null) {
            if (actor == Side.DEMON) cue = Cue.DEMON_CARD;
            p.cards.remove(card);
            cardUsed = true;
            return switch (card) {
                case PEEK -> {
                    p.peek = tray.getFirst();
                    // Private result for the actor only; public transition never exposes it.
                    yield new Transition(true, actor.label() + " consultou o Olho da noite.");
                }
                case WARD -> {
                    p.ward = true;
                    yield new Transition(true, actor.label() + " ativou um Selo protetor.");
                }
                case DISCARD -> {
                    Cup removed = draw();
                    String text = actor.label() + " desfez " + removed.label + ".";
                    if (tray.isEmpty()) { refill(); text += " Nova bandeja!"; }
                    yield new Transition(true, text);
                }
            };
        }

        Side target = action == Action.SELF ? actor : actor.other();
        if (target == Side.DEMON) cue = Cue.DEMON_SIP;
        else if (actor == Side.DEMON) cue = Cue.DEMON_OFFER;
        Participant victim = fighters.get(target);
        Cup cup = draw();
        int gain = cup.power;
        boolean blocked = victim.ward && gain > 0;
        if (blocked) { gain = Math.max(0, gain-2); victim.ward = false; }
        victim.curse = Math.min(LIMIT, victim.curse+gain);
        moves++;
        String text = target.label() + " recebeu " + cup.label + " (+" + gain + " de maldição)"
                + (blocked ? " — selo consumido." : ".");
        if (victim.curse >= LIMIT) {
            result = target == Side.PLAYER ? Result.DEMON_WON : Result.PLAYER_WON;
        } else if (moves >= MAX_MOVES) {
            finishByScore();
        } else {
            if (tray.isEmpty()) { refill(); text += " Nova bandeja!"; }
            // A pure cup taken by the current actor grants an extra move.
            if (!(action == Action.SELF && cup == Cup.DEW)) turn = actor.other();
            else text += " Jogada extra!";
            cardUsed = false;
        }
        return new Transition(true, text);
    }

    /** AI only uses public composition, its own cards/ward and its own peek. */
    public Action demonAction() {
        if (result != Result.ACTIVE || turn != Side.DEMON) throw new IllegalStateException("Not demon turn");
        Counts c = counts();
        Cup known = knownCup(Side.DEMON);
        if (can(Side.DEMON, Action.WARD) && curse(Side.DEMON) >= 6 && c.harmful() > 0)
            return Action.WARD;
        if (can(Side.DEMON, Action.PEEK) && c.dew() > 0 && c.harmful() > 0)
            return Action.PEEK;
        if (known != null) return known == Cup.DEW ? Action.SELF : Action.OFFER;
        if (c.harmful() == 0) return Action.SELF;
        if (c.dew() == 0) return Action.OFFER;
        if (can(Side.DEMON, Action.DISCARD) && c.dew() >= c.harmful() && curse(Side.DEMON) >= 8)
            return Action.DISCARD;
        // Risk a pure cup only when the odds and current curse justify it.
        return c.dew() > c.harmful() && curse(Side.DEMON) <= 6 && random.nextInt(4) < 3
                ? Action.SELF : Action.OFFER;
    }

    public void finishByScore() {
        if (result != Result.ACTIVE) return;
        int comparison = Integer.compare(curse(Side.PLAYER), curse(Side.DEMON));
        result = comparison < 0 ? Result.PLAYER_WON : comparison > 0 ? Result.DEMON_WON : Result.DRAW;
        revision++;
    }
    public void abandon() {
        if (result == Result.ACTIVE) { result = Result.ABANDONED; revision++; }
    }

    private Cup draw() {
        for (Participant p : fighters.values()) p.peek = null;
        return tray.removeFirst();
    }
    private void refill() {
        if (!tray.isEmpty()) throw new IllegalStateException("Tray not empty");
        var cups = new ArrayList<>(java.util.List.of(Cup.DEW, Cup.DEW, Cup.EMBER, Cup.EMBER, Cup.ABYSS));
        Collections.shuffle(cups, random);
        tray.addAll(cups);
        rounds++;
    }
}
