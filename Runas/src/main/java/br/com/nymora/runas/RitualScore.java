package br.com.nymora.runas;

import static br.com.nymora.runas.Chime.*;

/** Entries sharing the same beat are alternatives. Only the latest crossed beat can play. */
public enum RitualScore {
    WRITE(new Beat(0,PREPARE,.26f),new Beat(ScribeMotion.RIM,TOUCH,.46f),
        new Beat(.247f,STROKE,.39f),new Beat(ScribeMotion.GRID,STROKE,.33f,.86f),
        new Beat(ScribeMotion.SEALS,SEAL,.34f),new Beat(.585f,SEAL,.27f,1.19f),
        new Beat(ScribeMotion.LETTERS,STROKE,.34f,1.11f),new Beat(.741f,STROKE,.29f),
        new Beat(.866f,STROKE,.17f,.81f)),
    DEPART(new Beat(1,DAWN,.34f),new Beat(38,RISE,.25f),new Beat(68,ABSORB,.49f),
        new Beat(108,CORE,.47f),new Beat(119,RELEASE,.30f)),
    BRIEF(new Beat(1,SEAL,.36f),new Beat(68,ABSORB_SHORT,.47f),new Beat(108,CORE,.42f),new Beat(119,CROSS,.4f)),
    DIRECT(new Beat(1,TOUCH,.22f,.88f),new Beat(68,ABSORB_SHORT,.38f),new Beat(117,CROSS,.33f)),
    FATAL(new Beat(115,FRACTURE,.32f,.87f),new Beat(132,COLLAPSE,.46f,.92f)),
    ARRIVAL(new Beat(0,HOME,.41f),new Beat(.33f,GATHER,.23f,.93f),new Beat(.78f,SETTLE,.34f)),
    QUICK_RETURN(new Beat(0,GATHER,.24f,1.12f),new Beat(.68f,SETTLE,.31f)),
    DISTORTION(new Beat(0,SETTLE,.3f),new Beat(.26f,FRACTURE,.43f),new Beat(.55f,SHIFT,.39f),
        new Beat(.79f,SHIFT,.5f,.76f));

    public record Beat(float at,Chime sound,float volume,float pitch){
        Beat(float at,Chime sound,float volume){this(at,sound,volume,1);}
    }
    private final Beat[] beats;
    RitualScore(Beat... beats){this.beats=beats;}
    public Beat crossed(float previous,float now,boolean anchored){
        for(int i=beats.length-1;i>=0;i--){
            var beat=beats[i];
            if(beat.at>now)continue;
            if(beat.at<=previous)return null;
            if(!anchored){
                if(beat.sound==CORE)continue;
                if(beat.sound==ABSORB||beat.sound==ABSORB_SHORT)
                    return new Beat(beat.at,beat.sound==ABSORB?SEARCH:SEARCH_SHORT,beat.volume);
            }
            return beat;
        }
        return null;
    }
}
