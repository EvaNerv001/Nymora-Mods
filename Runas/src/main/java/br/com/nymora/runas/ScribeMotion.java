package br.com.nymora.runas;

/** One score in normalized server time, shared by both hands, the nib and the camera. */
public final class ScribeMotion {
    public static final float RIM=.214f, INNER=.324f, GRID=.407f, SEALS=.525f, LETTERS=.623f,
        LAST=.833f, FINISH=.875f;
    public static float ramp(float t,float a,float b){return SpiritPath.smoother((t-a)/(b-a));}
    public static float kneel(float t){return ramp(t,.027f,.179f)*(1-ramp(t,.851f,.988f));}
    public static float consult(float t){return ramp(t,.075f,.15f)*(1-ramp(t,.163f,.231f));}
    public static float weight(float t){return ramp(t,0,.10f)*(1-ramp(t,.899f,1));}
    private static float sin(double v){return (float)Math.sin(v);}
    public static float shin(float k){return k*1.565f;}
    public static float thigh(float k){return .19f*k+.49f*sin(Math.PI*k);}
    public static float hip(float k){
        return (float)(24-6*Math.cos(thigh(k))-6*Math.cos(shin(k))-2.19*Math.sin(shin(k)));
    }
    public static float support(float k){
        return -(float)Math.acos(Math.clamp((18-hip(k))/6,-1f,1f));
    }
    public static float sweep(float t){
        float outer=sin(6.283*ramp(t,RIM,INNER));
        float inner=sin(-6.283*ramp(t,INNER,GRID));
        float grid=sin(12.566*ramp(t,GRID,SEALS));
        float seals=sin(37.699*(t-SEALS)/(LETTERS-SEALS))*ramp(t,SEALS,SEALS+.009f)*(1-ramp(t,LETTERS-.009f,LETTERS));
        float script=ramp(t,LETTERS,LETTERS+.018f)*(1-ramp(t,LAST-.012f,LAST));
        return outer+.75f*inner+.57f*grid+.16f*seals+
            script*(.29f*sin(89*t)+.12f*sin(218*t))+.65f*sin(Math.PI*ramp(t,LAST,FINISH));
    }
    public static float reach(float t){
        return ramp(t,.164f,RIM)*(1-ramp(t,LAST+.01f,.9f));
    }
    public static float flick(float t){
        float u=(t-SEALS)/(LETTERS-SEALS);
        float stamps=t>SEALS&&t<LETTERS?sin(Math.PI*6*u):0;
        float lift=0;
        for(float breakAt:BREAKS)lift+=ramp(t,breakAt-.008f,breakAt)*(1-ramp(t,breakAt,breakAt+.008f));
        return .24f*lift-.07f*stamps*stamps+.28f*ramp(t,.832f,.873f)*(1-ramp(t,.88f,.948f));
    }
    private static final float[] BREAKS={INNER,GRID,SEALS,LETTERS,.75f};
    private ScribeMotion(){}
}
