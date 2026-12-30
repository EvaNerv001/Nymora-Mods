package br.com.nymora.runas;

public final class Convergence {
    public static final int totalGlyphCount=38;
    public static float take(int rank){return 74+rank*(34f/37);}
    public static int absorbedGlyphCount(float t){
        int n=0;
        while(n<totalGlyphCount&&take(n)<=t)n++;
        return n;
    }
    public static float absorptionProgress(float t){return absorbedGlyphCount(t)/(float)totalGlyphCount;}
    public static float pulseIntensity(float t){
        int nearest=Math.clamp(Math.round((t-74)*37/34),0,37);
        return SpiritPath.smoother(1-Math.abs(t-take(nearest))/(nearest==37?3:.62f));
    }
    public static float ornament(float t,int index){
        int last=((index+1)*totalGlyphCount+5)/6-1;
        return SpiritPath.smoother((t-take(last))/1.45f)*(1-SpiritPath.smoother((t-111)/12));
    }
    public static float energy(float t){
        return Math.min(1,.19f*SpiritPath.smoother((t-40)/28)+.57f*absorptionProgress(t)+.32f*pulseIntensity(t))
            *(1-SpiritPath.smoother((t-111)/14));
    }
}
