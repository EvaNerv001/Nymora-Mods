package br.com.nymora.runas;

/** Camera curves use the same continuous tick coordinate as the spirit. */
public final class CameraPath {
    private static float smooth(float x){return SpiritPath.smoother(x);}
    private static float weight(float t){return smooth(Math.min(t/20,(160-t)/12));}
    public static float zoom(float t,float base){
        float target=5.85f-1.41f*smooth((t-48)/40)+1.68f*smooth((t-113)/26);
        return base+(target-base)*weight(t);
    }
    public static float pitch(float t,float start){
        return start+(31-12*smooth((t-65)/38)+14*smooth((t-130)/17)-start)*weight(t);
    }
    public static float yaw(float t,float initial,float focus,float current){
        // Choose one arc at the beginning. Re-wrapping every frame can reverse the camera mid-shot.
        float start=initial+shortest(current-initial);
        float target=initial+(float)Math.IEEEremainder(focus-initial,360)-8
            +20*smooth((t-17)/48)+30*smooth((t-89)/32)-48*smooth((t-121)/25);
        return start+(target-start)*weight(t);
    }

    public static float shortest(float degrees){
        return (float)Math.IEEEremainder(degrees,360);
    }
    // Independent tracks overlap. The camera eases into the chest shot before the first contact.
    /** Keep the view and the shot on the same angular branch, including reduced motion. */
    public static float blendYaw(float initial,float current,float target,float weight){
        float start=initial+shortest(current-initial);
        return start+weight*(target-start);
    }
    // Negative pitch puts the camera below eye level, clear of a two-block ceiling.
    public static final int PROBES=6;
    public static float probeYaw(int i){
        return switch(i){case 1->45;case 2->-45;case 3->90;case 4->-90;default->0;};
    }
    public static float probePitch(int i){return i==5?48:-6;}

    public static float travelWeight(float t){
        return smooth(t/27)*smooth((140-t)/24);
    }
    public static float detail(float t){
        return smooth((t-42)/33)*(1-smooth((t-99)/22));
    }
    public static float travelZoom(float t,float base){
        float radius=5.12f-1.17f*smooth((t-18)/37)-1.22f*detail(t)+.53f*smooth((t-102)/20);
        return base+(radius-base)*travelWeight(t);
    }
    public static float travelPitch(float t,float base){
        float elevation=24-31*smooth((t-17)/38)+10*detail(t)+9*smooth((t-103)/22);
        return base+(elevation-base)*travelWeight(t);
    }
    public static float travelYaw(float t,float initial,float focus,float current){
        float delta=shortest(focus-initial);
        float side=delta>0?-1:1;
        float quarter=Math.abs(delta)>100?124:44;
        float arc=quarter+(87-quarter)*smooth((t-14)/34)+56*smooth((t-38)/36);
        float start=initial+shortest(current-initial);
        float w=smooth(t/30)*smooth((140-t)/38);
        return start+(initial+delta+side*arc-start)*w;
    }
    public static float aimDrop(float t,float elevation,boolean equipped){
        float headroom=.77f-.34f*detail(t)+.33f*(1-smooth((t-16)/28));
        float hand=equipped?0:.16f*smooth((t-75)/13)*(1-smooth((t-90)/17));
        return (headroom-elevation+hand)*travelWeight(t);
    }
    /** Merge 23 outer and 15 inner glyphs in reading order, one contact per beat. */
    public static int contact(int glyph){
        int j=glyph-23;
        return glyph<23?glyph+(15*glyph+11)/23:j+(23*j+11)/15+1;
    }
    public static float lift(float t){
        return smooth((t-25)/54)*smooth((140-t)/27)*(.48f+.021f*(float)Math.sin(t*.11)+.009f*(float)Math.sin(t*.19+.7));
    }
}
