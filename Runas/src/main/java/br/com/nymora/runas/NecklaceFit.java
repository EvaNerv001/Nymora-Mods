package br.com.nymora.runas;

/** Torso coordinates in blocks, Y down. Keep the pendant joint fixed. */
public final class NecklaceFit {
    private NecklaceFit(){}
    public static final float CHEST_DEPTH=1.34f;
    public static float chainY(float y,float pivotY,boolean armored){
        float lift=(armored?1.06f:.31f)/16;
        return y-lift*SpiritPath.smoother((pivotY-y)/pivotY);
    }
}
