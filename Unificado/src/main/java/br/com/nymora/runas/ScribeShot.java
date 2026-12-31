package br.com.nymora.runas;

import static br.com.nymora.runas.ScribeMotion.ramp;

/** Continuous local camera tracks. Every cue can overlap adjacent moves. */
public final class ScribeShot {
    public static float envelope(float t){return ramp(t,0,.103f)*(1-ramp(t,.90f,1));}
    public static float detail(float t){return ramp(t,.097f,.207f)*(1-ramp(t,.24f,.375f));}
    public static float reveal(float t){return ramp(t,.245f,.455f);}
    public static float distance(float t,float separation){
        return 3.44f-1.18f*detail(t)+(2.08f+.16f*separation)*reveal(t)+
            .47f*ramp(t,.49f,.685f)+1.03f*ramp(t,.762f,.895f);
    }
    public static float pitch(float t){
        return 21-5*detail(t)+29*reveal(t)-9*ramp(t,.5f,.697f)+8*ramp(t,.751f,.889f);
    }
    public static float bearing(float t){
        return 42+32*detail(t)+13*reveal(t)-27*ramp(t,.48f,.765f)+8*ramp(t,.79f,.907f);
    }
    public static float focus(float t){
        return .13f*(1-detail(t))+.61f*reveal(t)+.14f*ramp(t,.75f,.89f);
    }
    private ScribeShot(){}
}
