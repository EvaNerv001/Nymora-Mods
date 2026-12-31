package br.com.nymora.runas.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import java.util.*;

/** Bake the original cube faces once, splitting each side at the middle texel row.
 * Each half has its own end caps. No atlas or skin assumptions, including slim arms. */
public final class JointMesh implements VertexConsumer {
    private static final Map<ModelPart.Cube,JointMesh> CACHE=new WeakHashMap<>();
    private static final PoseStack IDENTITY=new PoseStack();
    private record V(float x,float y,float z,float u,float v,float nx,float ny,float nz){
        V cut(V other,float y){
            float f=(y-this.y)/(other.y-this.y);
            return new V(x,y,z,u+(other.u-u)*f,v+(other.v-v)*f,nx,ny,nz);
        }
        V cap(float y){return new V(x,y,z,u,v,nx,ny,nz);}
    }
    private final List<V> upper=new ArrayList<>(24),lower=new ArrayList<>(24);
    private final V[] face=new V[4];
    private final Vector3f normal=new Vector3f();
    private final float pivot;
    private int at;
    private JointMesh(ModelPart.Cube cube){
        pivot=(cube.minY+cube.maxY)/32;
        cube.compile(IDENTITY.last(),this,0,0,-1);
    }
    public static void render(ModelPart.Cube cube,PoseStack.Pose pose,VertexConsumer out,
                              int light,int overlay,int color,float angle){
        if(Math.abs(cube.maxY-cube.minY-12)>.01f){
            cube.compile(pose,out,light,overlay,color);return;
        }
        JointMesh mesh=CACHE.computeIfAbsent(cube,JointMesh::new);
        mesh.emit(mesh.upper,0,pose,out,light,overlay,color);
        mesh.emit(mesh.lower,angle,pose,out,light,overlay,color);
    }
    private void emit(List<V> vertices,float angle,PoseStack.Pose pose,VertexConsumer out,int light,int overlay,int color){
        float sn=(float)Math.sin(angle),cs=(float)Math.cos(angle);
        for(int i=0;i<vertices.size();i++){
            V p=vertices.get(i);
            float y=p.y-pivot;
            pose.transformNormal(p.nx,p.ny*cs-p.nz*sn,p.ny*sn+p.nz*cs,normal);
            pose.pose().transformPosition(p.x,pivot+y*cs-p.z*sn,y*sn+p.z*cs,position);
            out.addVertex(position.x,position.y,position.z,color,p.u,p.v,overlay,light,normal.x,normal.y,normal.z);
        }
    }
    private final Vector3f position=new Vector3f();
    @Override public void addVertex(float x,float y,float z,int color,float u,float v,int ov,int light,float nx,float ny,float nz){
        face[at++]=new V(x,y,z,u,v,nx,ny,nz);
        if(at!=4)return;
        at=0;
        for(int i=0;i<4;i++){
            V p=face[i];
            boolean top=p.y<pivot;
            if(Math.abs(ny)>.5f){
                upper.add(top?p:p.cap(pivot));
                lower.add(top?p.cap(pivot):p);
            }else{
                V q=face[(i+1)%4];
                if(p.y==q.y)q=face[(i+3)%4];
                V seam=p.cut(q,pivot);
                upper.add(top?p:seam);
                lower.add(top?seam:p);
            }
        }
    }
    // Cube.compile emits the packed overload. Support the chained path as well.
    private float x,y,z,u,v;
    public VertexConsumer addVertex(float x,float y,float z){this.x=x;this.y=y;this.z=z;return this;}
    public VertexConsumer setUv(float u,float v){this.u=u;this.v=v;return this;}
    public VertexConsumer setNormal(float a,float b,float c){addVertex(x,y,z,0,u,v,0,0,a,b,c);return this;}
    public VertexConsumer setColor(int r,int g,int b,int a){return this;}
    public VertexConsumer setUv1(int x,int y){return this;}
    public VertexConsumer setUv2(int x,int y){return this;}
}
