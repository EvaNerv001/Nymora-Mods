package br.com.nymora.events;
/** Max one spawn attempt per interval, plus occasional secondary spore in higher tiers. */
public final class AtmosphereBudget {
    private AtmosphereBudget(){}
    public static int interval(int detail){return switch(detail){case 3->3;case 2->5;default->8;};}
}
