package br.com.nymora.events;
public final class AtmosphereBudgetTest {
    public static void main(String[] args){
        if(AtmosphereBudget.interval(1)!=8 || AtmosphereBudget.interval(2)!=5 || AtmosphereBudget.interval(3)!=3)
            throw new AssertionError("Unexpected particle intervals");
        for(int detail=1;detail<=3;detail++){
            int interval=AtmosphereBudget.interval(detail);
            int maxAttempts=(105+interval-1)/interval;
            if(maxAttempts>35)throw new AssertionError("Particle budget exceeded");
        }
        System.out.println("AtmosphereBudget OK");
    }
}
