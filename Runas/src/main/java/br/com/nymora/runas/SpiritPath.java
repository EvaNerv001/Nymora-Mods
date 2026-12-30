package br.com.nymora.runas;

/** Continuous interpolation and normalized phase clock. A reply is required to pass VEY. */
public final class SpiritPath {
    public static final int LOAD_LIMIT=400;
    public static int loadBudget(int castTicks){
        return Math.max(LOAD_LIMIT,castTicks/2);
    }
    // The server sends the actual duration of each segment, including any fatal extension.
    public static int deadline(int ticks){
        return ticks+loadBudget(ticks)+Math.max(40,ticks/10);
    }
    public static float wakeStroke(int layer,float t){
        if(layer>=8)return smoother((t-45-4*(layer-8))/4);
        return switch(layer){
            case 0 -> smoother(t/11);
            case 1 -> smoother((t-9)/7);
            case 6 -> Math.clamp((t-13)/12,0,1);
            case 7 -> Math.clamp((t-25)/8,0,1);
            case 2 -> smoother((t-30)/12);
            case 3 -> smoother((t-42)/3);
            case 4 -> smoother((t-45)/2);
            case 5 -> Math.clamp((t-45)/24,0,1);
            default -> 0;
        };
    }
    public static float emission(float tick){
        if(tick>=RitualRules.CHARGE)return .80f+.05f*(float)Math.sin((tick-RitualRules.CHARGE)*.07);
        return .25f+.15f*smoother(tick/16)+.15f*smoother((tick-16)/16)
            +.1f*smoother((tick-32)/16)+.1f*smoother((tick-48)/16)+.05f*smoother((tick-64)/16);
    }
    public static float airborne(int glyph,float t){
        return smoother((t-6-17*CameraPath.contact(glyph)/37f)/7);
    }
    private SpiritPath(){}
    public static double ease(double v){v=Math.clamp(v,0,1);return v*v*(3-2*v);}
    public static int arrivalTicks(int total,int limit){
        return Math.min(total-12,Math.min(limit,Math.max(10,total/4)));
    }
    public static float smoother(float x){
        double u=Math.clamp(x,0f,1f);
        return (float)(u*u*u*(10+u*(6*u-15)));
    }
    // A short Hermite brake reaches VEY with zero velocity, without moving its deadline.
    public static float phase(float elapsed,int duration,boolean reply){
        float t=Math.max(0,elapsed)*140/Math.max(1,duration);
        if(reply)return Math.min(140,t);
        if(t<=61)return t;
        if(t>=66)return 66;
        float u=(t-61)/5;
        return 61+5*u*(1+u*(1-u));
    }
    public static float resume(float u,float from,float slope){
        u=Math.clamp(u,0f,1f);
        // Cubic Hermite with unit exit tangent. Catch up only close to the response.
        float lead=Math.min(.16f,(140-from)/80);
        if(lead<=0||u>=lead)return from+(140-from)*u;
        float q=1-u/lead;
        return from+(140-from)*u*(1+(slope-1)*q*q);
    }
    public static float tangent(float frame,int duration,float remaining,float from){
        if(from>=66)return 0;
        float u=Math.clamp((frame*140/duration-61)/5,0f,1f);
        return Math.clamp((1+2*u-3*u*u)*140*remaining/(duration*(140-from)),0f,2f);
    }
}
