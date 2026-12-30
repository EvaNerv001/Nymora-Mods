package br.com.nymora.runas;

import java.util.random.RandomGenerator;

public enum TravelState {
    STABLE, UNSTABLE_SUCCESS, UNSTABLE_FAILURE, DISTORTED;

    static boolean forceFirst(boolean anchored,boolean enabled,boolean reserved,boolean test,boolean completed){
        return !anchored&&enabled&&!reserved&&test&&!completed;
    }

    // A stored outcome belongs to the player, never to a client request or a slot.
    static TravelState decide(boolean anchored,boolean enabled,double chance,TravelState pending,RandomGenerator rng){
        if(anchored)return STABLE;
        if(!enabled)return UNSTABLE_SUCCESS;
        if(pending!=null&&pending!=STABLE)return pending;
        if(chance<0||chance>1||!Double.isFinite(chance))throw new IllegalArgumentException("chance");
        int hundredths=(int)Math.round(chance*100);
        double roll=chance==hundredths/100.0?rng.nextInt(100)/100.0:rng.nextDouble();
        if(roll<chance)return UNSTABLE_FAILURE;
        return chance>0&&roll>=.98?DISTORTED:UNSTABLE_SUCCESS;
    }

    static double distortionChance(double chance){
        return chance<=0?0:java.math.BigDecimal.ONE.subtract(java.math.BigDecimal.valueOf(chance))
            .min(java.math.BigDecimal.valueOf(.02)).max(java.math.BigDecimal.ZERO).doubleValue();
    }
    static String losses(double chance){
        if(chance==.22)return "vinte e dois";
        if(chance==.02)return "dois";
        if(chance==.42)return "quarenta e dois";
        if(chance==0)return "nenhum";
        if(chance==1)return "todos";
        var n=java.math.BigDecimal.valueOf(chance).movePointRight(2).stripTrailingZeros();
        return (n.scale()>0?"em média, ":"")+n.toPlainString().replace('.',',');
    }
}