package br.com.nymora.events;

import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;

/**
 * What a duel challenge may ask of the table. TabernaWorld implements it with the physical props,
 * the Demônia's gestures and the HUD; tests implement it headless. Every outcome still goes
 * through TabernaRules, so the server stays the authority.
 */
interface DuelStage {
    TabernaRules rules();
    Random random();
    /** Challenges completed so far in this duel (drives the gradual escalation). */
    int cycle();
    /** Demônia gesture/face cue: challenge, lean, bluff, truth, pact, caught, gloat, sulk, offer, sip. */
    void react(String cue);
    /** A short line in the player's action bar. */
    void say(String text);
    /**
     * Shows clickable placards on the table. Exactly one answer reaches {@code pick}: the player's
     * click, or {@code fallback} when the time runs out or the session closes.
     */
    void choose(List<String> options,int fallback,IntConsumer pick);
    /** Floats the given doses over the cups for {@code ticks} (values below 1 are not shown). */
    void showDoses(int[] doses,int ticks);
    /** Visible swap of two cups taking {@code ticks}; the rules swap their contents at the end. */
    void swap(int a,int b,int ticks);
    /** One-shot visual clue on a cup: "spike" (a real cheat), "feint" (a fake lean), "point" (she points). */
    void mark(int cup,String clue);
    /** A drink outside the cups (endurance, last chance): animation, the meter changes, then {@code done}. */
    void drink(int side,int amount,Runnable done);
    /** Runs later on the server tick. */
    void later(int ticks,Runnable run);
    /** Grants experience (the director already applied its per-duel budget). */
    void reward(int xp,String reason);
    /** Puts a card in the player's hand with its table animation. */
    void giveCard(TabernaRules.Card card);
    /** Called by a challenge when its interactive phase is over and normal play may resume. */
    void endPhase();
}
