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
    static float snap(float t) { return pulse(t,3.5f,6.8f,8,11); }
    static float hop(float t) { return pulse(t,8,11.8f,11.8f,16); }
    static float land(float t) { return pulse(t,14,16.5f,16.5f,21); }
    static float pitch(float t) {
        return -.25f*wind(t)+.93f*snap(t)-.34f*hop(t)+.24f*land(t);
    }
    // Altura em pixels do modelo. Só a frente salta, preservando o contato da cauda.
    static float lift(float t) {
        return 1.05f*wind(t)-.65f*snap(t)+5.6f*hop(t)-1.65f*land(t);
    }

    static double wave(float t,double u) {
        // A extensão abre o S proximal, depois a ponta absorve a frenagem.
        float local=t-(float)(u*6);
        double coil=pulse(t-(float)(u*1.6),0,2.1f,2.8f,5.5f);
        double sweep=pulse(local,7,11,12,17);
        double settle=pulse(local,13,16,16,20);
        return Math.sin(u*6.2+.24)*(1.48*coil-1.22*sweep+.34*settle)
            -.26*sweep*Math.sin(Math.PI*u);
    }
}
