package br.com.nymora.runas;

/** Slots in Reassembly.Part order. Transforms affect the render model only. */
public enum DistortionPreset {
    HEAD_DISPLACED(0,1,2,3,4,5),
    ARM_LEG_SWAP(3,4,2,0,1,5),
    INVERTED_TORSO(0,1,2,3,4,5),
    BACKWARD_LIMBS(0,1,2,3,4,5),
    HEAD_LEG_SWAP(5,1,2,3,4,0),
    CHAOTIC_RECONSTRUCTION(4,5,2,1,0,3);

    private final int[] slots;
    DistortionPreset(int... slots){this.slots=slots;}
    public int destination(int index){return slots[index];}
    public static float exchange(float u){return SpiritPath.smoother((u-.53f)/.27f);}
    // Each pair separates before the next crosses the torso.
    private static float delay(int limb){
        return switch(limb){
            case 0,4 -> 0;
            case 1,3 -> .026f;
            case 2 -> .044f;
            default -> .06f;
        };
    }
    public static float exchange(float u,int limb){
        return SpiritPath.smoother((u-.49f-delay(limb))/.25f);
    }
    // The first correction briefly overshoots the original socket.
    public static float alignment(float u,int limb){
        float t=u-.006f*(limb%3);
        return SpiritPath.smoother((t-.26f)/.12f)
            -1.12f*SpiritPath.smoother((t-.39f)/.085f)
            +.12f*SpiritPath.smoother((t-.475f)/.045f);
    }
    public static float recoil(float u,int limb){
        float t=u-(.74f+delay(limb));
        return SpiritPath.smoother((t+.035f)/.055f)*(1-SpiritPath.smoother((t-.02f)/.075f));
    }
    public static float suspension(float u){
        return SpiritPath.smoother((u-.21f)/.18f)*(1-SpiritPath.smoother((u-.40f)/.12f))
             +.57f*SpiritPath.smoother((u-.48f)/.07f)*(1-exchange(u));
    }
}
