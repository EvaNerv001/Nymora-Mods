package br.com.nymora.runas;

/** Continuous phase coordinates, activated only by a fatal server reply. */
public final class Rupture {
    private Rupture(){}
    public static float ramp(float t,float a,float b){return SpiritPath.smoother((t-a)/(b-a));}
    public static float release(float t){return ramp(t,78,102);}
    public static float reach(float t){return ramp(t,85,104)*(1-ramp(t,111,124));}
    public static float snap(float t,int link){return ramp(t,97+link*5,102+link*5);}
    public static float pull(float t){return ramp(t,111,125);}
    public static float dissolve(float t){return ramp(t,114,126);}
    public static float fall(float t){return ramp(t,117,131);}
    public static float shot(float t){return ramp(t,67,87)*(1-ramp(t,127,140));}
    public static float drop(float t){return .35f+.84f*fall(t);}
}
