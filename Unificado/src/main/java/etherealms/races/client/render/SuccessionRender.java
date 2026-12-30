package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import etherealms.races.entity.UnholyPortalEntity;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static etherealms.races.entity.DemonSuccession.*;
import static etherealms.races.client.render.PentagramFx.*;

final class SuccessionRender {
    private static final float TAU=Mth.PI*2, SIZE=.68F/16;
    private static final int FULL=0xf000f0;
    private static final String CUTE="unholy_summon_cute";
    private static final Customization.Data NEUTRAL=new Customization.Data(0,-1,-1,0,-1,0,0,"",true,-1);
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/entity/crystal_white.png");
    private static ResourceLocation tex(String path) {
        return ResourceLocation.fromNamespaceAndPath("nymora_runas","textures/"+path+".png");
    }
    private static final ResourceLocation COVER=tex("item/grimoire_profane_front"),
        LEATHER=tex("item/grimoire_profane_leather"),PAPER=tex("item/grimoire_profane_paper"),SIGIL=tex("gui/profane/seal");
    private static final ResourceLocation[] LETTERS=java.util.stream.IntStream.rangeClosed('a','z')
        .mapToObj(i->tex("codex/demonic/letter_"+(char)i)).toArray(ResourceLocation[]::new);

    private static float ease(float t,float a,float b) {
        float v=Mth.clamp((t-a)/(b-a),0,1);
        return v*v*(3-2*v);
    }
    private static int ink(float alpha,float heat) {
        return (int)(255*Mth.clamp(alpha,0,1))<<24 | ((int)(103+152*heat)<<16) | 0x071f;
    }
    private static VertexConsumer pen(MultiBufferSource b) { return b.getBuffer(RenderType.entityTranslucentEmissive(WHITE)); }
    private static void vertex(VertexConsumer v,PoseStack.Pose p,float x,float y,float z,float u,float w,int c,int light) {
        v.addVertex(p,x,y,z).setColor(c).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,1,0);
    }
    private static void sheet(PoseStack ps,MultiBufferSource buf,ResourceLocation tex,float w,float h,float y,int c,int light) {
        var v=buf.getBuffer(RenderType.entityTranslucent(tex));
        var p=ps.last();
        vertex(v,p,-w,y,-h,0,0,c,light);vertex(v,p,-w,y,h,0,1,c,light);
        vertex(v,p,w,y,h,1,1,c,light);vertex(v,p,w,y,-h,1,0,c,light);
    }
    static void script(PoseStack ps,MultiBufferSource buf,String words,float r,float size,float spin,float alpha,float drawn,float split) {
        for(int i=0;i<words.length();i++) {
            char ch=words.charAt(i);
            float f=i/(float)words.length();
            if(ch==' ' || f>drawn)continue;
            float part=ease(split,.28F*(i%5)/4,.72F+.28F*(i%4)/3);
            if(part>=1)continue;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotation(spin+TAU*f));
            ps.translate(0,.019F+part*.12F,r+part*(.18F+.09F*(i%3)));
            ps.mulPose(Axis.ZP.rotation(part*(i%2==0?3:-3)));
            sheet(ps,buf,LETTERS[ch-'a'],size,size,0,ink(alpha*(1-part),.96F),FULL);
            ps.popPose();
        }
    }
    static void camera(UnholyPortalEntity e,net.minecraft.world.entity.player.Player owner){
        if(e.age(0)>=10)return;
        Vec3 center=e.position(),view=owner.position().subtract(center).multiply(1,0,1);
        double sign=e.getYRot()==0?1:-1;
        SummonCamera.start(e,e.caster(),e.born(),LENGTH,time->{
            float page=ease(time,67,144),birth=ease(time,164,210);
            float sweep=ease(time,207,266),land=ease(time,236,277),pact=ease(time,281,333);
            Vec3 establishing=view.normalize().yRot(1.14F-.69F*ease(time,0,110)).scale(4.2);
            Vec3 close=new Vec3(-.26*sign,0,.22*sign);
            Vec3 portrait=new Vec3(sign*(-.76+1.98*sweep),0,sign*(1.52+land*1.08));
            Vec3 offset=establishing.lerp(close,page).lerp(portrait,birth).lerp(view.normalize().yRot(1.24F).scale(3.6),pact);
            Vec3 focus=view.scale(.37*(1-page)+.24*pact).add(-sign*.205*page*(1-birth),
                .56-.495*page+birth*(.22+.35*ease(time,211,240)+.25*Mth.sin(3.14159F*land))+.22*pact,
                sign*land*(1-.4*pact));
            return new SummonCamera.Shot(center.add(offset).add(0,3.35-2.59*page+.14*birth+.43*land+.89*pact,0),
                center.add(focus));
        });
    }

    private static final ResourceLocation ARCANE=tex("item/page_arcane"),FRONT=tex("gui/profane/frontispiece");
    private static final ResourceLocation CONTRACT=ResourceLocation.fromNamespaceAndPath("nymora_runas","grimoires/profane.json");
    private static net.minecraft.server.packs.resources.ResourceManager reader;
    private static String title="",text="",note="";
    private static void readContract(){
        var manager=Minecraft.getInstance().getResourceManager();
        if(reader==manager)return;
        reader=manager;
        title=text=note="";
        try(var in=manager.openAsReader(CONTRACT)){
            for(var entry:com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("chapters")){
                var page=entry.getAsJsonObject();
                if(!page.has("fragment") || page.get("fragment").getAsInt()!=1)continue;
                title=etherealms.races.entity.ImpProgress.contractTitle(page.get("title").getAsString());
                text=page.get("text").getAsString();
                note=page.get("note").getAsString();
                break;
            }
        }catch(java.io.IOException | RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().warn("Contrato de Marvin indisponivel",failure);
        }
    }

    private static void words(PoseStack ps,MultiBufferSource buf,String line,float z,float size,int color){
        var font=Minecraft.getInstance().font;
        ps.pushPose();
        ps.translate(0,.003,z);
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.scale(size,size,size);
        int row=0;
        for(var part:font.split(net.minecraft.network.chat.Component.literal(line),(int)(.387F/size))){
            font.drawInBatch(part,-font.width(part)/2F,row,color,false,ps.last().pose(),buf,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,FULL);
            row+=11;
        }
        ps.popPose();
    }

    private static final String OATH="pacto arcano";
    private static void contract(PoseStack ps,MultiBufferSource buf,float t,int light){
        readContract();
        ps.pushPose();
        ps.translate(.24,.058,0);
        ps.mulPose(Axis.YP.rotationDegrees(180));
        words(ps,buf,title,-.274F,.0033F,0xff651118);
        float wake=ease(t,156,178),lift=ease(t,166,196);
        float pulse=.5F+.5F*Mth.sin(t*.47F);
        ps.pushPose();ps.translate(0,0,-.153);
        sheet(ps,buf,ARCANE,.071F,.071F,.002F,-1,light);
        if(wake>0)sheet(ps,buf,ARCANE,.072F,.072F,.004F,ink(wake*(.38F+.55F*pulse),1),FULL);
        ps.popPose();
        words(ps,buf,"PACTO ARCANO",-.011F,.00245F,0xff711021);
        words(ps,buf,text,.043F,.00225F,0xff412224);
        words(ps,buf,note,.129F,.00223F,0xff602328);
        for(int i=0;i<OATH.length();i++){
            char c=OATH.charAt(i);
            if(c==' ')continue;
            float u=ease(t,164+i*.74F,187+i*.74F),a=i*TAU/OATH.length()+.057F*t;
            ps.pushPose();
            ps.translate(Mth.lerp(u,(i-5.5F)*.029F,.24F+.23F*Mth.sin(a)),.005F+u*(.21F+.036F*Mth.sin(a*2)),
                         Mth.lerp(u,-.054F,.23F*Mth.cos(a)));
            ps.mulPose(Axis.YP.rotation(u*a));
            sheet(ps,buf,LETTERS[c-'a'],.014F+.02F*u,.014F+.02F*u,0,ink(1-ease(t,202,223),wake),FULL);
            ps.popPose();
        }
        ps.popPose();
        float power=lift*(1-ease(t,203,242));
        if(power>0){
            ps.pushPose();
            ps.translate(0,.07F+.32F*lift,0);
            ps.mulPose(Axis.YP.rotation(-t*.046F));
            sheet(ps,buf,FRONT,.157F,.157F,0,ink(power,1),FULL);
            script(ps,buf,OATH,.201F,.031F,-.019F*t,power,1,0);
            ps.popPose();
        }
        float r=ease(t,178,201)*(1-ease(t,251,275));
        if(r<=0)return;
        ps.pushPose();
        ps.translate(.2F*(1-r),.072F,0);
        for(int i=-9;i<=9;i++){
            float width=.38F*r*Mth.sqrt(1-i*i/90F);
            ps.pushPose();
            ps.translate(.009F*Mth.sin(.36F*t+i),0,i*.029F*r);
            sheet(ps,buf,WHITE,width+.025F*r,.0146F*r,0,ink(r,.65F+.31F*pulse),FULL);
            sheet(ps,buf,WHITE,width,.0146F*r,.001F,0xff0c030b,FULL);
            ps.popPose();
        }
        ps.popPose();
    }

    static void portal(UnholyPortalEntity e,float pt,PoseStack ps,MultiBufferSource buf,int light) {
        int phase=e.phase();
        float age=e.age(pt);
        boolean quick=phase==MANIFEST;
        float t=phase==AWAKEN?age:0;
        var owner=e.level().getEntity(e.caster());
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180-e.getYRot()));
        if(quick) {
            ps.pushPose();
            ps.translate(0,.76,.44);ps.mulPose(Axis.XP.rotationDegrees(-90));ps.scale(.64F,.64F,.64F);
            MarvinFx.seal(ps,buf,age,ease(age,0,6),ease(age,16,30));
            ps.popPose();
            if(age>4)emerge(ps,buf,age,true,light,0);
        } else {
            float fade=ease(t,286,356);
            ProfaneInk.draw(ps,buf,phase==WRITE?age:STROKES,ease(t,0,92),fade,light,t);
            var v=pen(buf);
            int candle=0;
            for(var socket:SOCKETS){
                int x=socket.getX(),z=socket.getZ();
                ps.pushPose();ps.translate(x,0,z);
                if(t>0){
                    float beat=t-4*candle++;
                    float glow=ease(beat,0,38)*(1-fade);
                    ps.pushPose();ps.translate(0,.36F,0);
                    float flicker=Mth.sin(age*.47F+x+z)+.38F*Mth.sin(beat*.94F);
                    flame(v,ps.last(),0,0,.094F,.29F+.048F*flicker,ink(glow,1));
                    flame(v,ps.last(),0,0,.039F,.2F+.024F*flicker,((int)(255*glow)<<24)|0xff975b);
                    ps.popPose();
                    float flow=ease(beat,27,100),decay=1-ease(t,120,183);
                    for(int j=0;j<26 && flow>0 && decay>0;j++){
                        float f=j/26F,g=(j+1)/26F;
                        if(f>=flow)break;
                        float h=Math.min(g,flow);
                        float bend=.12F*Mth.sin(f*Mth.PI),end=.12F*Mth.sin(h*Mth.PI);
                        line(v,ps.last(),-x*f+z*bend,-z*f-x*bend,-x*h+z*end,-z*h-x*end,.014F,.025F,
                            ink(decay*glow*(.56F+.43F*Mth.cos(f*17-beat*.27F)),1));
                    }
                }
                ps.popPose();
            }
            if(phase>=BOOK) {
                float turn=0;
                if(owner!=null && t>282){
                    double sign=e.getYRot()==0?1:-1;
                    turn=(float)Math.toDegrees(Math.atan2(sign*(owner.getX()-e.getX()),sign*(owner.getZ()-e.getZ())-1))*ease(t,282,325);
                }
                float rise=ease(t,313,347),open=ease(t,72,107)*(1-ease(t,288,312));
                float shake=.018F*ease(t,32,76)*(1-ease(t,78,107));
                ps.pushPose();
                ps.translate(0,0,-rise);
                ps.mulPose(Axis.YP.rotationDegrees(turn));
                ps.translate(shake*Mth.sin(t*2.2F)+.79F*rise,.006F+rise*(.864F+.048F*Mth.sin(t*.11F)),0);
                ps.mulPose(Axis.XP.rotationDegrees(26*rise));
                float scale=1-.39F*rise;ps.scale(scale,scale,scale);
                book(ps,buf,t,open,light,true,0);
                ps.popPose();
                if(t>=200)emerge(ps,buf,t,false,light,turn);
            }
        }
        ps.popPose();
    }

    private static void slab(PoseStack ps,MultiBufferSource buf,ResourceLocation face,float w,float h,float d,int light) {
        sheet(ps,buf,face,w,d,h,-1,light);
        sheet(ps,buf,face,w,d,-h,-1,light);
        ps.pushPose();
        ps.mulPose(Axis.ZP.rotationDegrees(90));
        for(int s=-1;s<=1;s+=2)sheet(ps,buf,face,h,d,w*s,-1,light);
        ps.popPose();
        ps.pushPose();
        ps.mulPose(Axis.XP.rotationDegrees(90));
        for(int s=-1;s<=1;s+=2)sheet(ps,buf,face,w,h,d*s,-1,light);
        ps.popPose();
    }

    private static void book(PoseStack ps,MultiBufferSource buf,float t,float open,int light) {
        book(ps,buf,t,open,light,false,0);
    }
    private static void book(PoseStack ps,MultiBufferSource buf,float t,float open,int light,boolean ritual,float unlock){
        ps.pushPose();
        ps.translate(-.24F*(1-open),.058F,0);
        slab(ps,buf,LEATHER,.028F,.057F,.34F,light);
        for(int side=0;side<2;side++){
            ps.pushPose();
            if(side==1)ps.mulPose(Axis.ZP.rotationDegrees(180*open));
            int sign=side*2-1;
            ps.translate(.24F,sign*.023F,0);
            slab(ps,buf,PAPER,.223F,.021F,.322F,light);
            ps.translate(0,sign*.032F,0);
            slab(ps,buf,LEATHER,.24F,.01F,.34F,light);
            if(side==1)sheet(ps,buf,COVER,.238F,.337F,.011F,-1,light);
            ps.popPose();
        }
        if(!ritual)MarvinFx.latch(ps,buf,unlock,light);
        if(!ritual && open>.01F)for(int i=0;i<3;i++){
            float f=(t*.044F+.045F*Mth.sin(.137F*t)+i/3F)%1;
            ps.pushPose();
            ps.mulPose(Axis.ZP.rotationDegrees(open*180*ease(f,0,1)));
            ps.translate(.23F,0,0);
            sheet(ps,buf,PAPER,.222F,.317F,0,-1,light);
            ps.popPose();
        }
        if(ritual && t>=97 && t<144){
            for(int i=0;i<5;i++){
                float start=97+i*(3+i),end=start+6+3*i;
                if(t<start || t>=end)continue;
                ps.pushPose();
                ps.mulPose(Axis.ZP.rotationDegrees(180*ease(t,start,end)));
                ps.translate(.23F,0,0);
                sheet(ps,buf,PAPER,.222F,.317F,.001F,-1,light);
                ps.popPose();
            }
        }
        ps.popPose();
        if(ritual && t>=143 && t<289)contract(ps,buf,t,FULL);
    }

    static void companion(UnholySummonEntity e,float pt,PoseStack ps,MultiBufferSource buf,int light) {
        ps.pushPose();
        ps.scale(1/.68F,1/.68F,1/.68F);
        ps.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(pt,e.yBodyRotO,e.yBodyRot)));
        orbitBook(e,pt,ps,buf,light,0);
        ps.popPose();
    }

    private static float bookHeight(float ticks){
        return .87F+.048F*Mth.sin(ticks*.11F);
    }

    private static void orbitBook(UnholySummonEntity e,float pt,PoseStack ps,MultiBufferSource buf,int light,float leave){
        if(!net.neoforged.fml.ModList.get().isLoaded("nymora_runas"))return;
        float t=e.tickCount+pt,age=e.castAge(pt)-leave;
        float front=ease(age,0,12)*(1-ease(age,39,49))*(1-ease(leave,0,11));
        float unlock=ease(age,1,6)*(1-ease(age,38,42))*(1-ease(leave,5,9));
        float open=ease(age,6,14)*(1-ease(age,31,38))*(1-ease(leave,0,5));
        ps.pushPose();
        ps.translate(.79F*(1-front),Mth.lerp(front,bookHeight(t),.696F),-.98F*front);
        ps.mulPose(Axis.XP.rotationDegrees(26*(1-front)));
        ps.scale(.61F,.61F,.61F);
        book(ps,buf,t,open,light,false,unlock);
        if(!e.leaving() && age<38){
            float glow=ease(age,12,18)*(1-ease(age,30,37));
            if(glow>0)for(int side=-1;side<=1;side+=2){
                ps.pushPose();
                ps.translate(.24*side,.107,0);
                script(ps,buf,"chama do abismo ",.153F,.044F,0,glow,1,0);
                ps.popPose();
            }
            MarvinFx.charge(ps,buf,age);
        }
        ps.popPose();
    }

    static void recall(UnholySummonEntity e,float pt,PoseStack ps,MultiBufferSource buf,int light){
        float t=e.leaveAge(pt),fold=ease(t,2,12);
        var model=RaceModels.namedModel("demon",CUTE);
        if(model==null || t>=UnholySummonEntity.MARVIN_RECALL)return;
        var a=BbModel.Anim.clip("idle",e.tickCount/20F,true);
        a.textureTicks=e.tickCount+pt;
        a.bone("head",10*fold,-7*fold,4*fold,0,0,0,1);
        for(int s=-1;s<=1;s+=2){
            String side=s>0?"left":"right";
            a.bone("wing_"+side,14*fold,-s*21*fold,-s*25*fold,0,0,0,1);
            a.bone("wing_fan_"+side,0,-s*23*fold,-s*16*fold,0,0,0,1);
            a.bone("ear_"+side,0,0,-s*13*fold,0,0,0,1);
        }
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(pt,e.yBodyRotO,e.yBodyRot)));
        ps.scale(e.getScale(),e.getScale(),e.getScale());
        ps.mulPose(Axis.XP.rotationDegrees(-90));
        var local=new PoseStack();
        local.mulPose(Axis.XP.rotationDegrees(90));
        float height=1.39F-1.43F*ease(t,10,UnholySummonEntity.MARVIN_RECALL);
        var body=buf.getBuffer(RenderType.entityCutoutNoCull(RaceModels.namedTex("demon",CUTE)));
        var slice=ShadowPassage.slice(ps.last(),body,height,n->0);
        local.pushPose();
        local.scale(-SIZE,SIZE,SIZE);
        model.render(local,slice,light,OverlayTexture.NO_OVERLAY,NEUTRAL,a);
        local.popPose();
        float cover=bookHeight(e.tickCount+pt)+.19F-.33F*ease(t,19,UnholySummonEntity.MARVIN_RECALL);
        MultiBufferSource clipped=type->ShadowPassage.slice(ps.last(),buf.getBuffer(type),cover,n->0);
        orbitBook(e,pt,local,clipped,light,t);
        ps.popPose();
    }

    private static double depth(String name,float t) {
        if(name.startsWith("fore") || name.startsWith("paw_front") || name.startsWith("front_toe"))return 0;
        if(name.startsWith("wing"))return 1.2*(1-ease(t,230,248));
        if(name.startsWith("thigh") || name.startsWith("shin") || name.startsWith("hind_toe") || name.startsWith("paw_hind"))
            return .66*(1-ease(t,228,251));
        if(name.startsWith("cute_tail") || name.startsWith("glow_flame")){
            int i=name.startsWith("cute_tail_")?name.charAt(10)-'0':9;
            return (i==9?1.6:1.1)*(1-ease(t,232+i*1.8F,246+i*1.8F));
        }
        if(name.startsWith("horn"))return 1.29*(1-ease(t,211,227));
        if(name.startsWith("head") || name.startsWith("cheek") || name.startsWith("ear") ||
           name.startsWith("eye") || name.startsWith("jaw") || name.startsWith("glow_forehead") || name.startsWith("brow"))
            return 1.12*(1-ease(t,207,222));
        return .9*(1-ease(t,210,226));
    }

    private static final float[] PAW_HEIGHT={0,.350F,.831F,1.435F,2.148F,2.956F,3.842F,4.789F,5.781F,6.799F,7.826F,8.843F,9.832F,10.775F,11.652F,12.448F,13.146F};
    private static final float[] PAW_EDGE={-9.932F,-10.915F,-11.840F,-12.688F,-13.445F,-14.096F,-14.631F,-15.042F,-15.323F,-15.469F,-15.478F,-15.350F,-15.084F,-14.685F,-14.159F,-13.515F,-12.766F};
    private static void emerge(PoseStack ps,MultiBufferSource buf,float t,boolean quick,int light,float turn){
        var model=RaceModels.namedModel("demon",CUTE);
        if(model==null)return;
        var a=BbModel.Anim.clip("idle",t/20,true);
        a.textureTicks=t;
        float lift=0,z=1.5F*(1-ease(t,4,26));
        if(quick){
            a.layer("wingbeat",t/20,ease(t,4,14)*(1-ease(t,19,29)),true);
            if(t>10){
                ps.pushPose();
                ps.translate(.79F,bookHeight(t-30),z);
                ps.mulPose(Axis.XP.rotationDegrees(26));
                float s=.61F*ease(t,10,21);
                ps.scale(s,s,s);
                book(ps,buf,t,0,light);
                ps.popPose();
            }
        } else {
            // The two pulls pause for the first look. Paw contact uses the bent rig's toe envelope.
            a.mix(ease(t,277,310));
            float pull=1-.38F*ease(t,209,221)-.62F*ease(t,228,248);
            float angle=119*pull,bend=15*Mth.sin(Mth.PI*angle/120);
            int index=(int)(angle/7.5F);
            float contact=Mth.lerp(angle/7.5F-index,PAW_HEIGHT[index],PAW_HEIGHT[index+1]);
            float edge=Mth.lerp(angle/7.5F-index,PAW_EDGE[index],PAW_EDGE[index+1]);
            float jump=Mth.clamp((t-250)/26,0,1);
            lift=.066F*(1-jump)-SIZE*contact-.27F*(1-ease(t,200,209))+1.69F*jump*(1-jump);
            z=Mth.lerp(ease(t,246,276),-.308F-SIZE*edge,-1);
            float glance=ease(t,215,222)-2*ease(t,222,231)+ease(t,231,240);
            float push=ease(t,229,240)*(1-ease(t,240,251));
            float leap=Mth.sin(Mth.PI*jump);
            float shake=ease(t,280,285)*(1-ease(t,293,300));
            float stretch=ease(t,294,306)*(1-ease(t,306,318));
            float joy=ease(t,310,323)*(1-ease(t,341,360));
            float tilt=shake*Mth.sin((t-280)*.91F);
            float wings=ease(t,228,244)*(1-ease(t,269,284));
            a.bone("body",3*leap-2*stretch,tilt*3,tilt*2,0,0,0,1);
            a.bone("neck",-7*push-9*stretch+5*leap,4*glance,0,0,-.95F*stretch,0,1);
            a.bone("head",7*glance-8*joy-5*push+3*leap,19*glance+tilt*17,
                7*glance+9*joy+4*tilt,0,0,0,1);
            a.bone("jaw",8*push+11*joy+5*stretch,0,0,0,0,0,1);
            for(int s=-1;s<=1;s+=2){
                String side=s==1?"left":"right";
                float first=s>0?0:2.3F;
                float settle=1-ease(t,201+first,209+first);
                float tuck=leap*(1-ease(t,265,274));
                float reach=stretch*(1+.13F*s);
                a.bone("foreleg_"+side,angle+.5F*bend+9*tuck+5*reach,0,s*8*pull,
                    0,-first*settle,0,1);
                a.bone("forearm_"+side,-bend-28*tuck-7*reach,0,0,0,0,0,1);
                a.bone("paw_front_"+side,-angle+.5F*bend+17*tuck+2*reach,0,0,0,0,0,1);
                a.bone("thigh_"+side,-14*tuck,0,0,0,0,0,1);
                a.bone("shin_"+side,27*tuck,0,0,0,0,0,1);
                a.bone("wing_"+side,-7*wings,s*9*wings,s*(16*wings+5*joy),0,0,0,1);
                a.bone("wing_fan_"+side,0,s*7*wings,s*(9*wings+6*tilt),0,0,0,1);
                float flick=shake*17*Mth.sin(t*.9F+s)+joy*(12+6*Mth.sin(t*.48F+s))+9*glance;
                a.bone("ear_"+side,5*push,s*5*glance,s*flick,0,0,0,1);
            }
            for(int i=1;i<=8;i++){
                float lag=t-i*.92F;
                a.bone("cute_tail_"+i,3*leap*Mth.sin(lag*.26F),
                    (joy*10+shake*5+leap*4)*Mth.sin(lag*.43F),0,0,0,i==1?-8*(1-ease(t,244,262)):0,1);
            }
            a.layer("wingbeat",Math.max(0,t-237)/20,.63F*ease(t,237,251)*(1-ease(t,267,280)),true);
            if(t>=275 && t<286)a.layer("land",(t-275)/20,1-ease(t,282,286),false);
        }
        ps.pushPose();
        PoseStack local=new PoseStack();
        if(!quick){
            ps.mulPose(Axis.XP.rotationDegrees(90));
            local.mulPose(Axis.XP.rotationDegrees(-90));
        }
        local.translate(0,lift,z);
        local.mulPose(Axis.YP.rotationDegrees(turn));
        local.scale(-SIZE,SIZE,SIZE);
        float plane=quick?.44F+1.1F*ease(t,17,28):-.063F+.064F*ease(t,249,273);
        var out=buf.getBuffer(RenderType.entityCutoutNoCull(RaceModels.namedTex("demon",CUTE),false));
        var clip=ShadowPassage.slice(ps.last(),out,plane,name->quick?0:depth(name,t));
        model.render(local,clip,light,OverlayTexture.NO_OVERLAY,NEUTRAL,a);
        ps.popPose();
    }
}
