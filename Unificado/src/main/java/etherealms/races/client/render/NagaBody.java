package etherealms.races.client.render;

/** Player-relative positions, world axes (+X, +Y, -Z), in blocks. One update per game tick. */
final class NagaBody {
    interface Floor { double at(double x,double z); }
    interface Contact { double top(double x,double z,double width,double previous); }
    Contact terrain;
    interface Obstacle { boolean clear(double x,double y,double z,double ex,double ey,double ez,double radius); }
    Obstacle obstacle;
    boolean supported;
    private final double[] supportY,contactFloor,dropSpeed;
    final int n;
    final double[] x,y,z,oldX,oldY,oldZ,length,radius;
    private final double[] vx,vy,vz,ground,bearing;
    double rootX,rootY=-1,rootZ;
    final double[] waterline;
    private final double[] immersion;
    private boolean ready;
    private double glide, phase, idle, forward, drive, water, floatation, flying, air, sink;
    // Direção amostrada por distância percorrida, independente do FPS e da câmera.
    private final double[] pathYaw=new double[128];
    private int pathHead;
    private double pathRemainder,turnLoad,stepWeight,idleWeight;
    private int stillTicks;
    private double crawlPhase,crawlWeight,stairWeight;
    private final double[] arcAt;
    private static final double SAMPLE=.075;

    private double trailYaw(double distance) {
        double index=clamp((distance-pathRemainder)/SAMPLE,0,pathYaw.length-2);
        int i=(int)index;
        double a=pathYaw[(pathHead-i)&127],b=pathYaw[(pathHead-i-1)&127];
        return a+wrap(b-a)*(index-i);
    }

    private double lastX,lastY,lastZ,upDrag;
    private boolean wasFlying, wasAirborne;
    private double landing;
    private double previousDy, climb, releaseWeight, releaseStart;
    private int fallTicks;
    boolean interpolateFlight;
    private static final double LIMIT=.49;
    private double lipWeight;
    // Na descida, a base precisa dobrar para cima antes de alcançar a quina.
    double bendLimit(int i) {
        return LIMIT+.30*lipWeight*clamp((7-i)/3.0,0,1);
    }
    private static double clamp(double x,double lo,double hi) { return Math.max(lo,Math.min(x,hi)); }
    private static double wrap(double a) { return Math.atan2(Math.sin(a),Math.cos(a)); }

    NagaBody(int count) {
        n=count;
        arcAt=new double[n];
        supportY=new double[n+1];
        contactFloor=new double[n+1];
        dropSpeed=new double[n+1];
        waterline=new double[n+1]; immersion=new double[n+1];
        java.util.Arrays.fill(waterline,Double.NaN);
        x=new double[n+1]; y=new double[n+1]; z=new double[n+1];
        oldX=new double[n+1]; oldY=new double[n+1]; oldZ=new double[n+1];
        vx=new double[n+1]; vy=new double[n+1]; vz=new double[n+1];
        length=new double[n]; radius=new double[n]; bearing=new double[n]; ground=new double[n+1];
    }

    void step(double px,double py,double pz,double yaw,double unit,double hip,
              double dx,double dy,double dz,boolean fly,boolean wet,boolean airborne,
              double surface,boolean diving,double attack,Floor floor) {
        NagaTuning tuning=NagaTuning.current();
        boolean first=!ready || Math.abs(px-lastX)+Math.abs(py-lastY)+Math.abs(pz-lastZ)>8;
        boolean solid=terrain!=null && !fly && !wet;
        boolean continuous=solid && supported && !first;
        supported=solid;
        double deltaY=first?0:py-lastY;
        boolean released=wasFlying && !fly;
        if(first) {
            drive=glide=sink=air=upDrag=landing=0;
            java.util.Arrays.fill(immersion,0);
        }
        if(!first && (released || wasAirborne) && solid && !airborne) landing=1;
        else landing*=.61;
        // A downward velocity with flight still enabled is a controlled descent.
        boolean falling=airborne && !wet && !fly;
        boolean landingFromFlight=!first && !wet && !fly && !airborne && (released || fallTicks>0);
        double acceleration=first ? 0 : clamp(previousDy-dy,-.2,.2);
        previousDy=dy;
        if(first || wet || !falling) {
            fallTicks=0;
            releaseWeight=0;
        } else if(released || fallTicks>0) {
            if(released) releaseStart=flying;
            double duration=8-2*clamp(-dy,0,1)-clamp(acceleration*5,0,1);
            double progress=clamp(++fallTicks/duration,0,1);
            double remaining=releaseStart*(1-progress*progress*(3-2*progress));
            releaseWeight=released ? remaining : Math.min(releaseWeight,remaining);
        }
        interpolateFlight=!first && !wet && (fly || fallTicks>0 || landingFromFlight);
        if(first || wet || landingFromFlight) climb=0;
        double rising=fly ? clamp(dy/.32,0,1) : 0;
        climb+=(rising-climb)*(rising>climb?.31:.23);
        wasFlying=fly;
        wasAirborne=airborne;
        ready=true;
        lastX=px; lastY=py; lastZ=pz;
        double speed=Math.hypot(dx,dz), speed3=Math.hypot(speed,dy);
        double travel=speed>.006 ? Math.atan2(-dx,dz) : yaw;
        double effort=clamp((wet?speed3:speed)/.28,0,1);
        drive+=(effort-drive)*.36;
        water+=((wet?1:0)-water)*(first?1:.34);
        flying+=((fly?1:0)-flying)*(first?1:fly?.28:released?.68:.54);
        if(landingFromFlight) flying=0;
        air+=((airborne?1:0)-air)*(released?.66:airborne?.34:.58);
        floatation+=((wet && !diving?1:0)-floatation)*(first?1:.32);
        sink+=(clamp(-dy,-1,1)-sink)*.28;
        idle+=.065;
        phase+=.023+drive*.45+water*(.065+.085*drive)+.036*(1-drive)*(1-flying);
        if(first) forward=yaw;
        double oldForward=forward;
        boolean cruising=!fly && !wet && !airborne;
        // Turn through a reversal instead of interpolating antiparallel vectors through zero.
        // Keep a world-space heading at rest. Body yaw may follow a camera turn.
        // O recuo é de costas. A direção de deslocamento não deve inverter a espinha.
        if(bite>=0 && bite<18) forward+=clamp(wrap(yaw-forward),-.28,.28);
        else if(speed>.006) {
            double limit=cruising ? clamp(speed*1.08,.045,.21) : .24;
            forward+=clamp(wrap(travel-forward),-limit,limit);
        }
        turnLoad+=(clamp(Math.abs(wrap(forward-oldForward))/.075,0,1)-turnLoad)*.26;
        if(first || fly || wet) {
            java.util.Arrays.fill(pathYaw,forward);
            pathRemainder=0;
        } else if(speed>.006 && !(bite>=8 && bite<16)) {
            // O recuo comprime a espinha, sem gravar uma curva de 180 graus na trilha.
            pathRemainder+=Math.min(2,speed);
            while(pathRemainder>=SAMPLE) {
                pathRemainder-=SAMPLE;
                pathHead=(pathHead+1)&127;
                pathYaw[pathHead]=oldForward+wrap(forward-oldForward)*(1-pathRemainder/speed);
            }
        }
        // A onda no solo avança com a distância. A câmera e os ticks parados não empurram a ponta.
        double crawl=cruising && bite<0 ? clamp(speed/.16,0,1) : 0;
        crawlWeight+=(crawl-crawlWeight)*(crawl>crawlWeight?.32:.21);
        if(first) { crawlWeight=0; crawlPhase=0; }
        if(crawl>0) crawlPhase+=Math.min(speed,.38)*1.87;
        double arc=0;
        double h=hip*unit;
        glide+=(clamp(speed/.38,0,1)-glide)*.21;
        double aim=forward;
        double heading=aim;
        double gx=0,gz=0;
        double ascent=wet ? (1-Math.exp(-Math.max(0,dy-.006)*35))*clamp(dy/Math.max(.02,speed3)*1.5,0,1) : 0;
        upDrag+=(ascent-upDrag)*(ascent>upDrag?.46:.21);
        if(!wet || first || (diving && dy<0)) upDrag=ascent;
        for(int i=0;i<n;i++) {
            double u=(double)i/n;
            double route=aim;
            arcAt[i]=arc;
            if(cruising) {
                // Os primeiros elos descem da cintura. Só a projeção horizontal consome trajeto.
                // Suavizar as quinas das teclas sem cortar uma curva de raio constante.
                double sample=Math.max(0,arc-speed*(.36+1.12*u));
                route=trailYaw(sample);
                double window=Math.min(sample,.28+.34*u);
                if(window>.01) route+=.25*(wrap(trailYaw(sample-window)-route)+wrap(trailYaw(sample+window)-route));
                // Em voltas fechadas, a ponta prolonga a tangente em vez de fechar um anel.
                if(bite<0 && u>.57 && turnLoad>.001) {
                    double free=(u-.57)/.43;
                    double tangent=trailYaw(Math.max(0,sample-free*.94));
                    route+=wrap(tangent-route)*free*turnLoad*.74;
                }
                if(bite>=0) {
                    // Abrir a curva a partir da cintura e recuperar o caminho aos poucos.
                    float local=bite-(float)(u*4);
                    double align=NagaStrike.pulse(local,0,4,11,21)*(1-.52*u);
                    route+=wrap(aim-route)*align;
                }
            } else if(!first && i>3 && drive>.08 && flying<.5) {
                // The previous centreline is a spatial history of the turn.
                double path=Math.atan2(x[i+1]-dx-gx,z[i+1]+dz-gz);
                double history=bite>=0 ? 1-NagaStrike.pulse(bite,0,4,15,22) : 1;
                route+=clamp(wrap(path-route),-1.5,1.5)*drive*.72*history;
            }
            // Move the change of direction down the spine rather than yawing the chain as a unit.
            if(i>0 && !first && !cruising) route+=wrap(heading-route)*(.34+.42*u);
            if(first) bearing[i]=aim;
            double lag=.66-.40*u;
            bearing[i]+=clamp(wrap(route-bearing[i])*lag,-.37,.37);
            heading+=clamp(wrap(bearing[i]-heading),-.20,.20);
            bearing[i]=heading;
            double span=length[i]*unit*Math.min(1,i*.30);
            arc+=span;
            gx+=span*Math.sin(heading); gz+=span*Math.cos(heading);
        }
        // O bote ganha liberdade durante o impulso e devolve o peso ao chão no pouso.
        double strike=bite<0 ? 0 : NagaStrike.pulse(bite,0,4,14,24);
        boolean settling=continuous && stepWeight>.3 && !airborne && speed<.006 && Math.abs(deltaY)<.01 && bite<0;
        // Sample the displaced chain, then share support across the two sides of a ledge.
        double sx=0,sz=0;
        ground[0]=0;
        if(!solid) java.util.Arrays.fill(supportY,Double.NaN);

        for(int i=0;i<n;i++) {
            double offset=wave(i,attack,tuning);
            double span=length[i]*unit*Math.min(1,i*.30);
            sx+=span*Math.sin(bearing[i]+offset); sz+=span*Math.cos(bearing[i]+offset);
            if(solid) {
                int j=i+1;
                double prior=first ? Double.NaN : supportY[j];
                double width=radius[i]*unit*1.05+.035;
                double top=terrain.top(px+(first?sx:x[j]-dx),pz-(first?sz:z[j]+dz),width,prior);
                // Keep the measured contact separate from the smoothed descent.
                if(!Double.isFinite(top)) {
                    // A blocked probe is not a raised floor. Keep the last contact
                    // only up to the current player support; collision handles the wall.
                    top=Double.isFinite(prior) ? Math.min(prior,py) : py;
                }
                supportY[j]=top;
                // Apoio em coordenadas do mundo. A rampa entre elos não realimenta a
                // queda de cada elo, nem se desloca junto com o quadril ao descer.
                double prev=contactFloor[j];
                if(!continuous || !Double.isFinite(prior)) {
                    dropSpeed[j]=0;
                    contactFloor[j]=top;
                } else if(top<prev) {
                    double gap=prev-top;
                    dropSpeed[j]=Math.min(.24,dropSpeed[j]+tuning.gravity()+Math.min(speed,.32)*.16);
                    contactFloor[j]=prev-Math.min(dropSpeed[j],Math.min(gap,.52*gap+.025));
                    if(contactFloor[j]<=top+1e-5) dropSpeed[j]=0;
                } else {
                    dropSpeed[j]=0;
                    contactFloor[j]=speed<.04 && !airborne && Math.abs(deltaY)<.04
                        ? Math.min(top,prev+.11) : top;
                }
                ground[j]=contactFloor[j]-py;
            } else if((i&1)==1 || i==n-1) {
                double qx=first?sx:x[i+1];
                double qz=first?sz:z[i+1];
                ground[i+1]=floor==null ? -8 : floor.at(px+qx,pz-qz)-py;
                if(i>0 && (i&1)==1) ground[i]=(ground[i-1]+ground[i+1])*.5;
            }
        }
        // Limitar o desnível por elo. Uma subida mais íngreme deixa a barriga
        // ceder entre quinas sem esticar o esqueleto nem consultar mais blocos.
        double rise=solid ? tuning.rise()-(tuning.rise()-.76)*strike : .64;
        for(int i=n-1;i>=1;i--) ground[i]=Math.max(ground[i],ground[i+1]-length[i]*unit*rise);
        for(int i=2;i<=n;i++) ground[i]=Math.max(ground[i],ground[i-1]-length[i-1]*unit*.72);

        if(solid) {
            // Arredondar as duas transições do degrau. A média não rebaixa um ponto de contato.
            for(int pass=0;pass<2;pass++) {
                double left=ground[1];
                for(int j=2;j<n;j++) {
                    double mid=ground[j];
                    double blend=.5*mid+.25*(left+ground[j+1]);
                    ground[j]=Math.max(contactFloor[j]-py,blend);
                    left=mid;
                }
            }
        }

        // O degrau muda a altura, nunca a direção da trilha. Atenuar só a onda lateral.
        double relief=0;
        if(solid) {
            for(int j=1;j<=n;j++) relief=Math.max(relief,Math.abs(supportY[j]-py));
        }
        double stepTarget=clamp((relief-.08)/.36,0,1);
        stepWeight=first || !solid ? stepTarget
            : stepWeight+(stepTarget-stepWeight)*(stepTarget>stepWeight?.65:.20);
        stairWeight+=((relief>1.08?1:0)-stairWeight)*(first?1:.4);

        double lipTarget=solid ? clamp((ground[Math.min(n,5)]-.12)/.70,0,1) : 0;
        lipWeight=first || !solid ? lipTarget
            : Math.max(lipTarget,lipWeight*.72);
        lipWeight*=1-strike;

        // Dois segundos de repouso, com entrada gradual e saída rápida ao andar.
        boolean resting=solid && !airborne && bite<0 && attack<=0 && speed<.006
            && Math.abs(deltaY)<.01 && relief<.08;
        if(first || !resting) stillTicks=0;
        else if(stillTicks<tuning.delay()) stillTicks++;
        if(first || !solid || airborne || bite>=0) idleWeight=0;
        idleWeight+=((stillTicks>=tuning.delay()?1:0)-idleWeight)*(resting?.065:.35);

        double swing=1-tuning.sway()*stepWeight*(1-strike);
        // Verlet prediction with damped displacement. Project from the fixed pelvis outwards.
        double ax=0,ay=-1,az=0;
        double pvx=0,pvy=0,pvz=0;
        oldY[0]=y[0];
        y[0]=h;

        for(int i=0;i<n;i++) {
            int j=i+1;
            double u=(double)i/n, l=length[i]*unit;
            double a=bearing[i]+wave(i,attack,tuning)*swing;
            double support=ground[j]+radius[i]*unit+(solid?.012:0);
            double belly=support+.008+.022*drive*(1+Math.cos(2*(phase-i*.39)));
            if(bite>=0) {
                // O arco passa pela barriga depois do salto da cintura.
                belly+=unit*NagaStrike.arch(bite,u)*(1-immersion[j]);
            }
            double fall=air*clamp(sink*2,-1,1)*u;
            double slope=clamp((belly-y[i])/(l*1.65),-.74,.74);
            if(i<4) {
                double lip=solid ? clamp(ground[Math.min(n,i+4)]/.54,0,1) : 0;
                slope=Math.min(slope,-1+.19*i+lip*.91);
            }
            double hangingWeight=solid && dy<0 && supportY[j]>=py-.12 ? 0 : air;
            slope+=(fall*.84-.06-slope)*hangingWeight*.88;
            double waterSlope=clamp(-dy/Math.max(.035,speed3),-.94,.94)*drive;
            double buoyancy=clamp((surface-.52*radius[i]*unit-y[i])*2.3,-.72,.72);
            // Contact belongs to the segment, including when the player's feet are still dry.
            double line=waterline[j];
            double contact=0;
            if(Double.isFinite(line)) {
                double r=Math.max(.025,radius[i]*unit);
                contact=clamp((line-y[j]+r)/(1.45*r),0,1);
                buoyancy=clamp((line-.48*r-y[i])*2.3,-.72,.72);
            }
            immersion[j]+=(contact-immersion[j])*(contact>immersion[j]?.38:.22);
            double fluid=Math.max(water,immersion[j]);
            double lift=Math.max(floatation,immersion[j]*(1-water));
            double dragWeight=upDrag*(.96-.10*u);
            lift*=1-dragWeight;
            waterSlope+=(-.91+.18*u-waterSlope)*dragWeight;
            waterSlope+=(buoyancy-waterSlope)*lift;
            slope+=(waterSlope-slope)*fluid;
            double hanging=-Math.cos(.085+1.22*glide+.045*Math.sin(idle-i*.18)+.32*Math.max(0,sink));
            double flex=interpolateFlight ? climb*(1-immersion[j]) : 0;
            if(flex>0) {
                // Bend progressively along the trailing body even with no lateral input.
                double pulse=Math.sin(idle*2.6-i*.32);
                double angle=.22+.19*u+.14*pulse+.32*glide;
                hanging+=(-Math.cos(angle)-hanging)*flex*(1-.75*glide);
                a+=flex*(.14+.35*u)*Math.sin(idle*2.6-i*.32+.8);
            }
            if(fallTicks>0 && releaseWeight>0 && immersion[j]<.01) {
                // Blend angles: a linear blend of slopes snaps away from vertical.
                double clearance=clamp((y[i]-support)/(l*3),0,1);
                double keep=releaseWeight*clearance;
                double angle=Math.acos(clamp(slope,-1,1));
                slope=Math.cos(angle+(Math.acos(hanging)-angle)*keep);
            } else slope+=(hanging-slope)*flying*(1-immersion[j]);
            slope=clamp(slope,-1,1);
            double flat=Math.sqrt(Math.max(0,1-slope*slope));
            double tx=Math.sin(a)*flat,ty=slope,tz=Math.cos(a)*flat;
            double ox=x[j],oy=y[j],oz=z[j];
            if(!first) {
                double inertia=(.42+.22*u-.22*fluid)*(1-.58*landing);
                double spring=.64-.24*u+.09*fluid+.18*landing;
                spring-=flex*(.04+.09*u);
                inertia+=flex*.065*u;
                // Predict relative to the moving parent. Translation is already carried by the root.
                double rx=ox-oldX[i]+inertia*(vx[j]-pvx);
                double ry=oy-oldY[i]+inertia*(vy[j]-pvy);
                double rz=oz-oldZ[i]+inertia*(vz[j]-pvz);
                tx+=(rx/l-tx)*(1-spring);
                ty+=(ry/l-ty)*(1-spring);
                tz+=(rz/l-tz)*(1-spring);
                ty-=.045*(1-fluid)*(1-flying);
            }
            // Na escada, amortecer a rotação relativa antes de impor os limites geométricos.
            if(continuous && stairWeight>.001 && bite<0 && i>0 && (ground[j]>.06 || Math.abs(ground[i]-ground[j])>.004)) {
                double hold=.43*stairWeight*clamp(i/7.0,0,1);
                tx+=((ox-oldX[i])/l-tx)*hold;
                ty+=((oy-oldY[i])/l-ty)*hold;
                tz+=((oz-oldZ[i])/l-tz)*hold;
            }
            if(floor!=null && !airborne && !fly && !wet) ty=Math.max(ty,clamp((support-y[i])/l,-1,1));
            // Filtrar a direção antes de normalizar preserva o comprimento e a dobra máxima.
            if(settling && i>0) {
                double dx0=(ox-oldX[i])/l,dy0=(oy-oldY[i])/l,dz0=(oz-oldZ[i])/l;
                double w=.14;
                tx=dx0+w*(tx-dx0); ty=dy0+w*(ty-dy0); tz=dz0+w*(tz-dz0);
            }
            double mag=Math.sqrt(tx*tx+ty*ty+tz*tz);
            if(mag<1e-7) { tx=ax; ty=ay; tz=az; mag=1; }
            tx/=mag; ty/=mag; tz/=mag;
            if(i==0) { tx=rootX; ty=rootY; tz=rootZ; }
            if(i>0) {
                double dot=tx*ax+ty*ay+tz*az;
                double limit=bendLimit(i);
                if(solid && i>=5 && bite<0 && !airborne && Math.abs(ground[j]-ground[i])>.004
                    && y[i]+ty*l>=support-.01) limit=.41;
                if(dot<Math.cos(limit)) {
                    double k=Math.sin(limit)/Math.sqrt(Math.max(1e-12,1-dot*dot));
                    if(dot<-.999999) { tx=ax; ty=ay; tz=az; }
                    else {
                        tx=ax*Math.cos(limit)+(tx-dot*ax)*k;
                        ty=ay*Math.cos(limit)+(ty-dot*ay)*k;
                        tz=az*Math.cos(limit)+(tz-dot*az)*k;
                    }
                }
            }
            // Normalisation and the bend constraint can undo the pre-contact correction.
            // Project on the support plane while preserving the length and bend cone.
            if(solid && !settling && i>0 && y[i]+l*ty<support) {
                double up=clamp((support-y[i])/l,-1,1);
                double lateral=Math.sqrt(Math.max(0,1-up*up))/Math.max(1e-9,Math.hypot(tx,tz));
                if(Math.hypot(tx,tz)>1e-8 && lateral*(tx*ax+tz*az)+up*ay>=Math.cos(bendLimit(i))-1e-9) {
                    tx*=lateral; tz*=lateral; ty=up;
                }
            }
            // Search the bend cone in three dimensions, prioritizing the local floor.
            // A wall is not a reason to raise a grounded segment.
            if(obstacle!=null && i>0) {
                double r=Math.max(.012,radius[i]*unit*.85);
                boolean level=solid && bite<0 && Math.abs(ground[j]-ground[i])<.04;
                double maxY=level ? Math.max(y[i],support+.025) : Double.POSITIVE_INFINITY;
                boolean blocked=!obstacle.clear(x[i],y[i],z[i],x[i]+l*tx,y[i]+l*ty,z[i]+l*tz,r);
                if(blocked || y[i]+l*ty>maxY+1e-6) {
                    double best=Double.POSITIVE_INFINITY,bx=tx,by=ty,bz=tz;
                    double cone=bendLimit(i);
                    double hx=Math.hypot(ax,az);
                    double ux=hx>1e-8 ? az/hx : 1, uz=hx>1e-8 ? -ax/hx : 0;
                    double vx0=ay*uz,vy0=az*ux-ax*uz,vz0=-ay*ux;
                    for(int ring=0;ring<=5;ring++) {
                        double bend=cone*ring/5.0, c=Math.cos(bend), sn=Math.sin(bend);
                        int steps=ring==0?1:24;
                        for(int k=0;k<steps;k++) {
                            double angle=2*Math.PI*k/steps, ca=Math.cos(angle),sa=Math.sin(angle);
                            double cx=ax*c+sn*(ux*ca+vx0*sa);
                            double cy=ay*c+sn*vy0*sa;
                            double cz=az*c+sn*(uz*ca+vz0*sa);
                            double ey=y[i]+l*cy;
                            if(ey>maxY+1e-6) continue;
                            if(solid && i>=4 && ey<support-.025) continue;
                            double cost=1-(cx*tx+cy*ty+cz*tz);
                            if(cost>=best) continue;
                            if(!obstacle.clear(x[i],y[i],z[i],x[i]+l*cx,ey,z[i]+l*cz,r)) continue;
                            best=cost; bx=cx; by=cy; bz=cz;
                        }
                    }
                    if(Double.isFinite(best)) { tx=bx; ty=by; tz=bz; }
                    else if(level && y[i]+l*ty>maxY) {
                        // No feasible pose: keep the bend limit and prefer a downward tangent.
                        // The next tick can recover as the parent moves away from the wall.
                        double bend=Math.min(cone,Math.acos(clamp(-ay,-1,1)));
                        double c=Math.cos(bend),sn=Math.sin(bend);
                        tx=ax*c-vx0*sn; ty=ay*c-vy0*sn; tz=az*c-vz0*sn;
                    }
                }
            }
            ax=tx; ay=ty; az=tz;
            x[j]=x[i]+l*ax; y[j]=y[i]+l*ay; z[j]=z[i]+l*az;
            oldX[j]=first?x[j]:ox; oldY[j]=first?y[j]:oy; oldZ[j]=first?z[j]:oz;
            pvx=vx[j]; pvy=vy[j]; pvz=vz[j];
            vx[j]=x[j]-oldX[j]; vy[j]=y[j]-oldY[j]; vz[j]=z[j]-oldZ[j];
            if(solid && y[j]<=support+.018) vy[j]=Math.max(0,vy[j]+deltaY)-deltaY;
        }
        if(first) oldY[0]=h;
    }

    float bite=-1;
    private double wave(int i,double attack,NagaTuning tuning) {
        double swim= Math.max(water,Math.max(air,flying));
        double ground=(.065+.27*drive)*(1-.64*turnLoad);
        double amplitude=(ground+(.065+.55*drive-ground)*swim)*(1-.82*flying)*(1-.48*air);
        // Long low-amplitude waves at rest, with an independent finer tip motion.
        double u=(double)i/n;
        double rest=(1-drive)*(1-flying)*(.115*Math.sin(idle*.73-i*.23)
            +.095*u*u*Math.sin(idle*1.31-i*.48));
        double ordinary=rest+amplitude*Math.sin(phase-i*.39);
        if(crawlWeight>.001 && bite<0 && !interpolateFlight) {
            double phaseAt=crawlPhase-arcAt[i]*1.87;
            double muscle=(.18+.12*Math.sin(Math.PI*u)+.06*u)*Math.sin(phaseAt)
                +.055*Math.sin(2*phaseAt-.7)+.11*u*u*Math.sin(phaseAt-.95);
            ordinary+=(muscle-ordinary)*crawlWeight;
        }
        if(idleWeight>.001) {
            // Onda longa até a ponta, com uma segunda ondulação mais curta no extremo.
            double tail=clamp((u-.22)/.78,0,1);
            ordinary+=idleWeight*tuning.idle()*tail*(.32*Math.sin(idle*1.18-5.2*tail)
                +.14*tail*Math.sin(idle*1.93-8*tail));
        }
        if(bite>=0) ordinary=ordinary*(1-.87*NagaStrike.pulse(bite,0,3,16,25))+NagaStrike.wave(bite,u);
        return Math.min(1,i*.21)*(ordinary
            +.12*Math.sin(attack*Math.PI)*Math.sin(i*.31));
    }
}

