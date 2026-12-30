package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** Damped, torso-local leather sling. One independent chain per observed player. */
final class LuteStrap {
    private static final int LAST = 26;
    private final WeakHashMap<AbstractClientPlayer, Chain> chains = new WeakHashMap<>();

    private static final class Chain {
        final Vector3f[] guide = points(), pos = points(), before = points();
        final Vector3f delta = new Vector3f(), velocity = new Vector3f(), inertia = new Vector3f();
        final float[] rest = new float[LAST];
        final Vector3f[] widths=points();
        float time=-100, previousT, previousStep, previousPad;
        private static Vector3f[] points() {
            var points = new Vector3f[LAST+1];
            for(int i=0;i<=LAST;i++) points[i]=new Vector3f();
            return points;
        }

        void guide(LuteLayer.Fit fit,float t,Vector3f neck,Vector3f tail) {
            float w=fit.width()+.12F,d=fit.depth()+.12F,top=fit.top();
            float shoulder=-.81F*w;
            float angle=t*(float)Math.PI, c=(float)Math.cos(angle), s=(float)Math.sin(angle);
            guide[0].set(neck);
            guide[LAST].set(tail);
            for(int i=4;i<=22;i++) {
                float x,y,z;
                if(i<=8) {
                    x=shoulder; y=top; z=d*(6-i)/2;
                } else if(i<=18) {
                    float k=(i-8)*.1F;
                    x=shoulder+(w-shoulder)*k; y=top+(fit.waist()-top)*k; z=-d;
                } else {
                    x=w; y=fit.waist(); z=d*(i-20)/2;
                }
                // Rotate in normalized torso coordinates. The old z*cos(t)
                // collapsed all five shoulder samples halfway through the draw.
                float a=x/w*c-z/d*s, b=x/w*s+z/d*c;
                float scale=Math.max(.001F,Math.max(Math.abs(a),Math.abs(b)));
                if(i<=8) scale=Math.max(1,scale);
                guide[i].set(w*a/scale,y,d*b/scale);
            }
            for(int i=1;i<4;i++){
                guide[i].set(neck).lerp(guide[4],i*.25F);
                guide[LAST-i].set(tail).lerp(guide[22],i*.25F);
            }
            // Round changes of direction near the shoulder and waist.
            for(int i=4;i<=22;i+=2) guide[i].lerp(delta.set(guide[i-1]).lerp(guide[i+1],.5F),.27F);
            for(int i=1;i<LAST;i++) {
                Vector3f point=guide[i];
                if(point.y<top+.02F) continue;
                float scale=Math.max(Math.abs(point.x)/w,Math.abs(point.z)/d);
                if(scale<=.001F) point.x=-w;
                else if(scale<1) { point.x/=scale; point.z/=scale; }
            }
        }

        void step(AbstractClientPlayer p,LuteLayer.Fit fit,float t,float now) {
            float dt=now-time;
            if(dt==0 && t==previousT && previousPad==fit.depth()
                    && pos[0].distanceSquared(guide[0])<1e-6F) return;
            previousPad=fit.depth();
            boolean reset=dt<=0 || dt>3 || Math.abs(t-previousT)>.32F;
            time=now;
            previousT=t;
            // Interpolated players may not carry the server's velocity.
            float dxTick=(float)(p.getX()-p.xo), dzTick=(float)(p.getZ()-p.zo);
            float yaw=(float)Math.toRadians(p.yBodyRot);
            float side=(float)(dxTick*Math.cos(yaw)+dzTick*Math.sin(yaw));
            float forward=(float)(dzTick*Math.cos(yaw)-dxTick*Math.sin(yaw));
            float vertical=(float)(p.getY()-p.yo);
            if(reset || dxTick*dxTick+vertical*vertical+dzTick*dzTick>4) {
                velocity.set(side,vertical,forward);
                inertia.zero();
            }
            // Filter acceleration in torso space and retain it between game ticks.
            float response=reset?1:1-(float)Math.exp(-3.4F*dt);
            delta.set(side,vertical,forward).sub(velocity);
            velocity.fma(response,delta);
            if(delta.lengthSquared()>.36F) delta.normalize(.6F);
            inertia.lerp(delta,response);
            delta.set(inertia).mul(1.65F).add(0,.085F,0);
            int steps=reset ? 1 : Math.max(1,(int)Math.ceil(dt*2));
            float h=reset?0:dt/steps;
            float damping=(float)Math.exp(-1.85F*h);
            float follow=1-(float)Math.exp(-h*8), free=1-(float)Math.exp(-h*3.1F);
            float rescale=previousStep>0 ? Math.min(2,h/previousStep) : 1;
            previousStep=h;
            float tighten=reset?1:1-(float)Math.exp(-12F*dt);
            float relax=reset?1:1-(float)Math.exp(-5F*dt);
            for(int i=0;i<LAST;i++){
                boolean saddle=i>=4 && i<8;
                float target=guide[i].distance(guide[i+1])*(saddle?1F:1.008F);
                rest[i]=reset ? target : rest[i]+(target-rest[i])*(target>rest[i]?tighten:relax);
            }
            for(int sub=0;sub<steps;sub++){
                for(int i=0;i<=LAST;i++) {
                    Vector3f cur=pos[i], old=before[i];
                    if(reset || i==0 || i==LAST) { old.set(guide[i]); cur.set(old); continue; }
                    float vx=cur.x-old.x,vy=cur.y-old.y,vz=cur.z-old.z;
                    old.set(cur);
                    float drag=sub==0 ? damping*rescale : damping;
                    cur.add(vx*drag,vy*drag,vz*drag).fma(h*h,delta);
                    cur.lerp(guide[i],i>=4 && i<=22 ? follow : free);
                }
                for(int pass=0;pass<5;pass++){
                    for(int i=0;i<LAST;i++){
                        Vector3f a=pos[i],b=pos[i+1];
                        float len=Math.max(.001F,a.distance(b));
                        float rest=this.rest[i];
                        float k=(len-rest)/len*(i==0||i==LAST-1?.92F:.46F);
                        float x=(b.x-a.x)*k,y=(b.y-a.y)*k,z=(b.z-a.z)*k;
                        if(i!=0) a.add(x,y,z);
                        if(i+1!=LAST) b.sub(x,y,z);
                    }
                    for(int i=1;i<LAST;i++) {
                        Vector3f q=pos[i];
                        float dist=q.distance(guide[i]);
                        float slack=i>=4 && i<=8?.075F : i>8 && i<=22?.19F:.38F;
                        if(dist>slack) q.lerp(guide[i],1-slack/dist);
                        float w=fit.width(),d=fit.depth(),top=fit.top();
                        float dx=w-Math.abs(q.x),dz=d-Math.abs(q.z),dy=q.y-top;
                        if(dx<=0||dz<=0||dy<=0) continue;
                        if(dy<Math.min(dx,dz)) q.y=top;
                        else if(dx<dz) q.x=Math.copySign(w,q.x);
                        else q.z=Math.copySign(d,q.z);
                    }
                }
            }
        }
    }

    void render(PoseStack ps,VertexConsumer out,int light,AbstractClientPlayer p,LuteLayer.Fit fit,float t,float pt,
                Vector3f neck, Vector3f tail) {
        Chain chain=chains.computeIfAbsent(p,ignored->new Chain());
        chain.guide(fit,t,neck,tail);
        chain.step(p,fit,t,p.tickCount+pt);
        Vector3f lastWidth=new Vector3f(),width=new Vector3f(),tangent=new Vector3f(),normal=new Vector3f();
        var pose=ps.last();

        for(int i=0;i<=LAST;i++) {
            Vector3f point=chain.pos[i];
            tangent.set(chain.pos[Math.min(LAST,i+1)]).sub(chain.pos[Math.max(0,i-1)]);
            if(tangent.lengthSquared()<1e-6F) tangent.set(0,1,0);
            tangent.normalize();
            // Parallel transport the ribbon instead of switching normals at corners.
            if(i==0) {
                width.set(tangent).cross(0,-1,0);
                if(width.lengthSquared()<.001F) width.set(chain.widths[0]);
            } else width.set(lastWidth);
            width.fma(-width.dot(tangent),tangent);
            if(width.lengthSquared()<.001F) width.set(Math.abs(tangent.x)<.8F?1:0,Math.abs(tangent.x)<.8F?0:1,0)
                    .fma(-width.dot(tangent),tangent);
            if(width.dot(i==0?chain.widths[i]:lastWidth)<0) width.negate();
            width.normalize();
            if(i>=4 && i<=8) {
                normal.set(tangent).cross(0,-1,0);
                if(normal.lengthSquared()>.001F) {
                    if(normal.dot(width)<0) normal.negate();
                    width.lerp(normal.normalize(),.55F);
                }
            }
            width.fma(-width.dot(tangent),tangent);
            if(width.lengthSquared()<1e-6F) width.set(Math.abs(tangent.x)<.8F?1:0,Math.abs(tangent.x)<.8F?0:1,0)
                    .fma(-width.dot(tangent),tangent);
            width.normalize(.56F);
            chain.widths[i].set(width);
            normal.set(width).cross(tangent);
            if(normal.lengthSquared()<1e-6F) normal.set(0,1,0);
            normal.normalize();
            if(i>0) {
                var prev=chain.pos[i-1];
                edge(pose,out,light,prev,lastWidth,-1,i-1,normal);
                edge(pose,out,light,prev,lastWidth,1,i-1,normal);
                edge(pose,out,light,point,width,1,i,normal);
                edge(pose,out,light,point,width,-1,i,normal);
            }
            lastWidth.set(width);
        }
    }

    private static void edge(PoseStack.Pose pose,VertexConsumer out,int light,Vector3f p,Vector3f w,
                             int side,int i,Vector3f normal) {
        out.addVertex(pose,(p.x+side*w.x)/16,(p.y+side*w.y)/16,(p.z+side*w.z)/16)
                .setColor(-1).setUv((5+side*2.95F)/32,(2+24F*i/LAST)/32)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose,normal.x,normal.y,normal.z);
    }
}
