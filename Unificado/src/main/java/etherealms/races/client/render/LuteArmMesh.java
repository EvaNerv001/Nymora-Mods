package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Skin atlas coordinates of the ORIGINAL 12-pixel arm, sliced at its elbow.
 * No new texture, no UV repacking, no modification of the player's skin. */
final class LuteArmMesh {
    private final float[][] vertices;
    private final float[][] uv = new float[6][];
    private final boolean lower;
    private static final int[][] FACES = {
        {5,4,0,1}, {2,3,7,6}, {0,4,7,3}, {1,0,3,2}, {5,1,2,6}, {4,5,6,7}
    };
    private static final int[][] NORMALS = {
        {0,-1,0},{0,1,0},{-1,0,0},{0,0,-1},{1,0,0},{0,0,1}
    };

    LuteArmMesh(int w,int u,int v,boolean lower,float inflate) {
        this.lower=lower;
        float x0=-w/2F-inflate,x1=w/2F+inflate,z0=-2-inflate,z1=2+inflate;
        // Sleeve inflation is only applied to the original exterior ends.
        float y0=lower ? 0F : -inflate, y1=lower ? 6+inflate : 6F;
        vertices=new float[][]{{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},
                {x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
        int d=4, a=v+d+(lower?6:0), b=a+6;
        uv[0]=lower ? new float[]{u+d,a,u+d+w,a+1} : new float[]{u+d,v,u+d+w,v+d};
        uv[1]=lower ? new float[]{u+d+w,v+d,u+d+2*w,v} : new float[]{u+d,b-1,u+d+w,b};
        uv[2]=new float[]{u,a,u+d,b};
        uv[3]=new float[]{u+d,a,u+d+w,b};
        uv[4]=new float[]{u+d+w,a,u+2*d+w,b};
        uv[5]=new float[]{u+2*d+w,a,u+2*d+2*w,b};
    }

    void render(PoseStack stack, VertexConsumer out,int light,int overlay,org.joml.Quaternionf seam,float sx,float sy,float sz) {
        var pose=stack.last();
        for(int f=0;f<6;f++) {
            // No fake sleeve caps in the middle of the elbow.
            if((lower && f==0)||(!lower && f==1)) continue;
            float[] t=uv[f]; int[] n=NORMALS[f];
            for(int i=0;i<4;i++) {
                float[] p=vertices[FACES[f][i]];
                float x=p[0], y=p[1], z=p[2];
                if(y==(lower?0F:6F)) {
                    // Both halves share exactly the same ring, even on scaled dwarf arms.
                    var ring=new org.joml.Vector3f(x*sx,0,z*sz).rotate(seam);
                    x=ring.x/sx; y+=ring.y/sy; z=ring.z/sz;
                }
                out.addVertex(pose,x/16,y/16,z/16)
                    .setColor(-1).setUv((i==0||i==3?t[2]:t[0])/64F,(i<2?t[1]:t[3])/64F)
                    .setOverlay(overlay).setLight(light).setNormal(pose,n[0],n[1],n[2]);
            }
        }
    }
}
