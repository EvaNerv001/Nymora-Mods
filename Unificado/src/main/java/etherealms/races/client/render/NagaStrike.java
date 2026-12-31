package etherealms.races.client.render;

/** Curvas em ticks. O servidor impulsiona em 4 e resolve o contato em 8. */
final class NagaStrike {
    private NagaStrike() {}
    static float ramp(float t,float start,float end) {
        float x=Math.clamp((t-start)/(end-start),0f,1f);
        return x*x*(3-2*x);
    }
    static float pulse(float t,float a,float b,float c,float d) {
        return ramp(t,a,b)-ramp(t,c,d);
    }

    static float wind(float t) { return pulse(t,0,3,3.5f,5.5f); }
    static float snap(float t) { return pulse(t,3.25f,5.9f,8,10.8f); }
    static float hop(float t) { return pulse(t,8,11.3f,11.3f,16); }
    static float land(float t) { return pulse(t,14,16.5f,16.5f,21); }
    static float pitch(float t) {
        return -.38f*wind(t)+1.12f*snap(t)-.47f*hop(t)+.37f*land(t)
            -.115f*pulse(t,17,20,20,24);
    }
    // Altura em pixels do modelo. Só a frente salta, preservando o contato da cauda.
    static float lift(float t) {
        return 2.2f*wind(t)+1.5f*snap(t)+8.6f*hop(t)-1.2f*land(t)
            +1.1f*pulse(t,17,20,20,24);
    }

    static float turn(float t) {
        return .52f*wind(t)-.08f*snap(t)-.83f*hop(t)+.32f*land(t);
    }

    static double wave(float t,double u) {
        // A extensão abre o S proximal, depois a ponta absorve a frenagem.
        float local=t-(float)(u*6);
        double coil=pulse(t-(float)(u*1.6),0,2.1f,2.8f,5.5f);
        double sweep=pulse(local,7,11,12,17);
        double settle=pulse(local,13,16,16,20);
        double opening=Math.sin(u*6.55+.19)*1.84*coil;
        double brake=Math.sin(u*5.55+.64)*1.56*sweep;
        double flick=Math.sin(u*7.8-.65)*.73*settle;
        return opening-brake+flick-.32*sweep*Math.sin(Math.PI*u);
    }
}
