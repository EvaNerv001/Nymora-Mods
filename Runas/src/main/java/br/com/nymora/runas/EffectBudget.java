package br.com.nymora.runas;

import java.util.Map;

/** Insertion order resolves ties. Echoes use the complemented player id. */
public final class EffectBudget {
    private EffectBudget(){}
    public static final int LIMIT=48;

    public static <T> T reserve(Map<Integer,T> active,int local){
        if(active.size()<LIMIT)return null;
        Integer remote=null;
        for(Integer key:active.keySet()){
            if(key==local||key==~local)continue;
            if(remote==null)remote=key;
            if(key<0){remote=key;break;}
        }
        return remote==null?null:active.remove(remote);
    }

    public static int secondaryDensity(int quality,double distanceSquared,int remoteIndex){
        if(remoteIndex>3||distanceSquared>24*24)return 6;
        return distanceSquared>14*14?Math.min(quality,11):quality;
    }
}
