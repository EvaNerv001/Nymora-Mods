package br.com.nymora.runas;
public class RitualRulesTest {
    private static void instability(){
        class Roll extends java.util.Random {
            int value,calls;
            @Override public int nextInt(int bound){
                check(bound==100,"cem viajantes");calls++;return value;
            }
        }
        Roll roll=new Roll();
        int deaths=0,distorted=0,normal=0;
        for(int mask=0;mask<32;mask++){
            boolean forced=TravelState.forceFirst((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0,(mask&16)!=0);
            check(forced==(mask==10),"primeira sem ancora");
        }
        for(var preset:DistortionPreset.values()){
            boolean[] occupied=new boolean[6];
            for(int i=0;i<6;i++){
                int slot=preset.destination(i);
                check(!occupied[slot],"membro duplicado");
                occupied[slot]=true;
            }
        }
        for(int fps:new int[]{60,90,144})for(var part:Reassembly.Part.values()){
            float last=0,swap=0;
            for(int i=0;i<=fps;i++){
                float u=(float)i/fps;
                float k=DistortionPreset.exchange(u,part.ordinal());
                check(k>=swap&&k-swap<.14f&&(u>.43f||k==0),"troca durante montagem");
                swap=k;
                float r=part.rupture(u,.5f,1);
                check(r>=last&&r-last<.08f,"continuidade da ruptura");
                last=r;
            }
            check(last==1&&swap==1,"fim dos efeitos");
        }
        check(RitualScore.FATAL.crossed(114,116,false).sound()==Chime.FRACTURE,"fratura");
        check(RitualScore.DIRECT.crossed(67,69,false).sound()==Chime.SEARCH_SHORT,"retorno sem colar");
        for(int limb=0;limb<6;limb++){
            check(DistortionPreset.alignment(.39f,limb)>.98f&&DistortionPreset.alignment(.48f,limb)<0,"tentativa de alinhamento");
            check(DistortionPreset.recoil(.68f,limb)==0&&DistortionPreset.recoil(1,limb)==0,"encaixe sem residuo");
            check(Math.abs(DistortionPreset.alignment(1,limb))<.00001f,"postura final");
        }
        check(DistortionPreset.suspension(0)==0&&DistortionPreset.suspension(1)==0,"suspensao");
        check(DistortionPreset.exchange(.5f)==0&&DistortionPreset.exchange(.81f)==1,"encaixe");

        for(int i=0;i<100;i++){
            roll.value=i;
            int before=roll.calls;
            check(TravelState.decide(true,true,1,null,roll)==TravelState.STABLE,"com bússola");
            check(TravelState.decide(false,false,1,null,roll)==TravelState.UNSTABLE_SUCCESS,"desativado");
            check(roll.calls==before,"sem sorteio");
            var outcome=TravelState.decide(false,true,.22,null,roll);
            if(outcome==TravelState.UNSTABLE_FAILURE)deaths++;
            if(outcome==TravelState.DISTORTED)distorted++;
            if(outcome==TravelState.UNSTABLE_SUCCESS)normal++;
            check(TravelState.decide(false,true,.22,outcome,roll)==outcome&&roll.calls==before+1,"reserva");
            check(TravelState.decide(false,true,0,null,roll)==TravelState.UNSTABLE_SUCCESS,"risco zero");
            check(TravelState.decide(false,true,1,null,roll)==TravelState.UNSTABLE_FAILURE,"risco total");
        }
        check(deaths==22&&distorted==2&&normal==76,"76/22/2");
        System.out.println("Dissonancia: 76/22/2, 32 estados e 6 presets OK");
        check(TravelState.losses(.42).equals("quarenta e dois"),"manuscrito");
        check(TravelState.losses(.125).equals("em média, 12,5"),"fracionado");
        var session=new Presence();
        for(int tick=0;tick<RitualRules.CHARGE;tick++)session.charge();
        check(session.beginTravel(80)&&!session.beginTravel(80),"sem reenvio");
        session.ticks=1;
        check(session.arrive()&&!session.arrive(),"termina uma vez");
    }
    private static void checkNecklace() throws java.io.IOException {
        try(var in=new java.io.DataInputStream(java.util.Objects.requireNonNull(
            RitualRulesTest.class.getResourceAsStream("/assets/nymora_runas/permanence.bin")))){
            in.readFloat();
            float pivot=-in.readFloat()/16;
            in.readFloat();
            float ax=in.readFloat(),ay=in.readFloat(),az=in.readFloat();
            int faces=in.readInt(),runes=0;
            boolean core=false;
            for(int i=0;i<faces;i++){
                int group=in.readUnsignedByte();
                in.readUnsignedByte();
                if(group>=3)runes|=1<<(group-3);
                for(int j=0;j<4;j++){
                    float x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
                    if(group==2&&Math.abs(x-ax)<.25&&Math.abs(y-ay)<.25&&Math.abs(z-az)<.15)core=true;
                    if(group!=0)continue;
                    float skin=-16*NecklaceFit.chainY(-y/16,pivot,false);
                    float armor=-16*NecklaceFit.chainY(-y/16,pivot,true);
                    check(skin>.25f||Math.abs(z)>2.25f,"corrente na segunda camada");
                    check(armor>1||Math.abs(z)*NecklaceFit.CHEST_DEPTH>3,"corrente no peitoral");
                }
            }
            check(core&&runes==63&&in.read()==-1,"cristal e seis ornamentos");
            check(NecklaceFit.chainY(pivot,pivot,true)==pivot,"pivo fixo");
        }
        for(int width:new int[]{3,4})for(int step:new int[]{8,4,3}){
            int count=0;
            for(int[] box:new int[][]{{8,8,8},{8,12,4},{width,12,4},{width,12,4},{4,12,4},{4,12,4}}){
                int x=Reassembly.cells(box[0]/64f,step),y=Reassembly.cells(box[1]/64f,step),z=Reassembly.cells(box[2]/64f,step);
                count+=4*(x*y+y*z+z*x);
            }
            check(count<=(step==8?160:step==4?320:512),"orcamento da skin");
        }
        System.out.println("Necklace: torso and skin budgets OK");
    }
    public static void main(String[] args) throws java.io.IOException {
        var active=new java.util.LinkedHashMap<Integer,Integer>();
        active.put(7,7);
        active.put(~7,~7);
        for(int i=10;i<1010;i++){
            EffectBudget.reserve(active,7);
            active.put(i,i);
            check(active.size()<=48&&active.containsKey(7)&&active.containsKey(~7),"prioridade do viajante");
        }
        EffectBudget.reserve(active,7);
        active.put(~1011,1);
        check(EffectBudget.reserve(active,7)==1,"descartar eco remoto primeiro");
        check(EffectBudget.secondaryDensity(26,0,0)==26&&EffectBudget.secondaryDensity(26,0,4)==6
            &&EffectBudget.secondaryDensity(26,625,1)==6&&EffectBudget.secondaryDensity(26,225,1)==11,"LOD");
        System.out.println("Effects: 1000 events and LOD OK");
        for(int duration:new int[]{20,80,400,1200}){
            for(int delay:new int[]{0,101,250,SpiritPath.LOAD_LIMIT}){
                Presence trip=new Presence();
                for(int n=0;n<RitualRules.CHARGE;n++)trip.charge();
                check(trip.beginTravel(duration),"início");
                int elapsed=duration/2;
                for(int n=0;n<elapsed;n++)check(!trip.arrive(),"antes da resposta");
                for(int n=0;n<delay;n++)check(trip.waitForChunk()&&trip.ticks==duration-elapsed,"espera congelada");
                for(int n=elapsed;n<duration;n++)check(trip.arrive()==(n==duration-1),"retomada");
                check(!trip.arrive(),"chegada única");
            }
        }
        Presence stalled=new Presence();
        stalled.phase=Presence.Phase.MENU_OPEN;
        stalled.beginTravel(80);
        for(int i=0;i<SpiritPath.LOAD_LIMIT;i++)check(stalled.waitForChunk(),"espera limitada");
        check(!stalled.waitForChunk()&&stalled.ticks==80,"timeout sem chegada");
        System.out.println("Travel: delayed chunks OK");
        check(Presence.floorY(66,-64,y->y>=63,y->y==63)==63,"slot 0 acima do piso");
        check(Presence.floorY(66,-64,y->y!=65,y->y==63)==Integer.MIN_VALUE,"nao atravessar obstaculo");
        check(Presence.floorY(66,-64,y->true,y->y==57)==Integer.MIN_VALUE,"queda limitada");
        for(int seconds:new int[]{5,10,15,20,30,60}){
            int total=seconds*20,cast=total-SpiritPath.arrivalTicks(total,80);
            for(int lag:new int[]{0,101,SpiritPath.loadBudget(cast)}){
                Presence trip=new Presence();
                for(int n=0;n<RitualRules.CHARGE;n++)trip.charge();
                check(trip.beginTravel(cast),"sessao longa");
                int n=0,hits=0;
                while(n*140/cast<66){check(!trip.arrive(),"aguardar destino");n++;}
                for(int k=0;k<lag;k++)check(trip.waitForChunk()&&trip.ticks==cast-n,"espera pelo mundo");
                check(SpiritPath.phase(n+lag,cast,false)==66,"cliente aguarda resposta");
                for(;n<cast;n++)if(trip.arrive())hits++;
                check(hits==1&&!trip.arrive()&&trip.ticks==0,"transferencia unica");
                check(SpiritPath.deadline(cast)>n+lag,"margem do cliente");
            }
        }
        System.out.println("Hotfix: 6 durations, 18 clocks and 3 floor checks OK");
        check(!RitualRules.inside(.75,0,0)&&!RitualRules.inside(0,0,-.75)
            &&!RitualRules.inside(2.4,0,0)&&!RitualRules.inside(0,0,3.1),"fora do quadrado V5");
        Presence entry=new Presence();
        check(Presence.positionAllowed(Presence.Phase.TELEPORTING,1.1,.7,0,false),"levitacao");
        check(!Presence.positionAllowed(Presence.Phase.CHARGING,0,.7,0,false),"altura");
        check(Presence.positionAllowed(Presence.Phase.WAITING_FOR_EXIT,0,1.2,0,false)
            &&!Presence.positionAllowed(Presence.Phase.WAITING_FOR_EXIT,.8,0,0,true),"salto nao e saida");
        entry.requireReentry();
        for(int i=0;i<60;i++)check(!entry.charge(),"conclusao dentro do centro");
        entry.exit();
        for(int i=0;i<79;i++)check(!entry.charge(),"passagem rapida");
        entry.exit();
        for(int i=0;i<80;i++)check(entry.charge()==(i==79),"oitenta ticks continuos");
        check(entry.beginTravel(2)&&!entry.arrive()&&entry.arrive()&&!entry.arrive(),"uma chegada");
        System.out.println("Square: entry and reentry OK");
        for(int layer=0;layer<14;layer++){
            float last=0;
            for(int frame=0;frame<=1000;frame++){
                float lit=SpiritPath.wakeStroke(layer,frame/10f);
                check(lit>=last&&lit<=1,"ordem da escrita V5");
                last=lit;
            }
            check(last==1&&SpiritPath.wakeStroke(layer,0)==0,"camada completa");
            if(layer>=8){
                int start=45+4*(layer-8);
                check(SpiritPath.wakeStroke(layer,start)==0&&SpiritPath.wakeStroke(layer,start+4)==1,"selo");
            }
        }
        for(int seconds:new int[]{5,10,15,20,30,60})for(TravelCut cut:TravelCut.values()){
            int motion=seconds*20-SpiritPath.arrivalTicks(seconds*20,80);
            int ticks=cut.castDuration(motion),wake=cut.shortTrip()?30:36;
            check(ticks==motion+wake&&cut.wake(wake)==100,"tempo do despertar");
            for(int delay:new int[]{0,SpiritPath.loadBudget(ticks)}){
                Presence trip=new Presence();
                for(int n=0;n<RitualRules.CHARGE;n++)trip.charge();
                check(trip.beginTravel(ticks),"início do despertar");
                boolean reply=false;
                for(int elapsed=0;elapsed<ticks;elapsed++){
                    if(elapsed<=wake)check(cut.serverPhase(elapsed,ticks)==0&&cut.motion(elapsed,ticks)==0,"sem levitação");
                    if(!reply&&cut.serverPhase(elapsed,ticks)>=66){
                        for(int k=0;k<delay;k++)check(trip.waitForChunk(),"espera por destino");
                        check(cut.motion(elapsed+delay,ticks)==66,"aguardar VEY");
                        reply=true;
                    }
                    check(trip.arrive()==(elapsed==ticks-1),"momento do TP");
                }
                check(reply&&!trip.arrive()&&SpiritPath.deadline(ticks)>ticks+delay,"uma travessia");
            }
        }
        System.out.println("Wake: 48 clocks, 14 masks OK");
        float[] levels={.25f,.4f,.55f,.65f,.75f,.8f};
        for(int n=0;n<levels.length;n++)
            check(Math.abs(SpiritPath.emission(n*16)-levels[n])<.0001f,"emissão por segundo");
        for(int n=80;n<500;n++)
            check(Math.abs(SpiritPath.emission(n)-.8f)<.0501f,"pulso do menu");
        for(int g=0;g<38;g++){
            float last=0;
            for(int n=0;n<=300;n++){
                float mix=SpiritPath.airborne(g,n/10f);
                check(mix>=last&&mix<=1,"transferência por letra");
                last=mix;
            }
            check(last==1&&SpiritPath.airborne(g,6)==0,"desprendimento");
        }
        System.out.println("Light: menu 80 ticks, 6 levels, 38 transfers OK");
        for(int fps:new int[]{60,90,144}){
            float previous=1;
            for(int i=0;i<=fps;i++){
                float u=(float)i/fps,scale=Reassembly.fragmentScale(u);
                check(scale>=0&&scale<=previous&&Reassembly.arc(u)<=1.00001f,"volume dos fragmentos");
                previous=scale;
            }
            check(previous==0&&Reassembly.compression(1)==1&&Reassembly.arc(1)==0,"convergência no tórax");
        }
        check(Reassembly.inspection(.6f)==0&&Reassembly.inspection(.81f)==1&&Reassembly.inspection(1)==0,"gesto de chegada");
        checkNecklace();
        ScribeTest.check();
        for(var mode:Presence.Journey.values()){
            int total=switch(mode){case FIRST->480;case NEW->280;case KNOWN->120;case RETURN->80;};
            int duration=total-SpiritPath.arrivalTicks(total,80);
            var cut=TravelCut.choose(mode,duration);
            check(cut.name().equals(mode.name()),"modalidade");
            for(int id:new int[]{1,2,7}){
                int code=cut.event(id);
                check((code&15)==id&&TravelCut.decode(code)==cut,"fase e modalidade");
            }
            for(int fps:new int[]{60,90,144}){
                int previous=0;
                for(int i=0;i<=duration*fps/20;i++){
                    float phase=2800f*i/(duration*fps);
                    int arrived=Convergence.absorbedGlyphCount(phase);
                    check(arrived>=previous&&arrived<=38,"contagem progressiva");
                    check(Convergence.energy(phase)>=0&&Convergence.energy(phase)<=1,"energia limitada");
                    previous=arrived;
                }
                check(previous==38&&Convergence.energy(140)==0,"convergencia completa");
            }
            for(int fps:new int[]{60,90,144}){
                float previous=0;
                for(int i=0;i<=fps*duration/20;i++){
                    float t=i*2800f/(fps*duration);
                    check(cut.lift(t)>=0&&cut.lift(t)<.52,"altura");
                    check(Math.abs(cut.frame(t)-previous)<.1,"curva de enquadramento");
                    previous=cut.frame(t);
                }
                check(cut.frame(140)==0&&cut.lift(140)==0,"retorno");
            }
            int elapsed=(duration*66+139)/140,left=duration-elapsed;
            for(int wait:new int[]{0,50,100}){
                float from=SpiritPath.phase(elapsed+wait,duration,false);
                check(from<=66,"aguarda destino");
                for(boolean fatal:new boolean[]{false,true}){
                    int extra=TravelCut.extraTicks(fatal,false,left);
                    int rest=duration+extra+wait-(elapsed+wait);
                    check(fatal?rest>=64:rest==left,"duracao do desfecho");
                    float slope=SpiritPath.tangent(elapsed+wait,duration,rest,from);
                    check(SpiritPath.resume(0,from,slope)==from&&SpiritPath.resume(1,from,slope)==140,"retomada");
                    check(TravelCut.extraTicks(fatal,true,left)==0,"pular sem prolongar");
                }
            }
        }
        System.out.println("Viagens: 4 modalidades OK");
        for(var score:RitualScore.values()){
            for(boolean anchored:new boolean[]{false,true}){
                int count=0,snaps=0;
                float previous=-1;
                for(int i=0;i<=1400;i++){
                    float now=switch(score){
                        case DEPART,BRIEF,DIRECT,FATAL->i/10f;
                        default->i/1400f;
                    };
                    var beat=score.crossed(previous,now,anchored);
                    check(score.crossed(now,now,anchored)==null,"silencio em espera");
                    previous=now;
                    if(beat==null)continue;
                    count++;
                    var sound=beat.sound();
                    if(!anchored)check(sound!=Chime.CORE&&sound!=Chime.ABSORB&&sound!=Chime.ABSORB_SHORT&&sound!=Chime.HEARTBEAT&&sound!=Chime.THREAD&&sound!=Chime.ANSWER,"sem bussola");
                    if(sound==Chime.SNAP)check(beat.at()==99+5*snaps++,"ordem de ruptura");
                    if(score==RitualScore.FATAL)check(sound!=Chime.RELEASE&&sound!=Chime.CROSS,"sem travessia fatal");
                }
                if(score==RitualScore.WRITE)check(count==9,"escrita completa");
                if(score==RitualScore.DISTORTION)check(count==4,"dissonancia");
                if(score==RitualScore.FATAL)check(snaps==0,"tres vinculos");
                if(score==RitualScore.DEPART)check(count==(anchored?5:4),"eventos da partida");
            }
        }
        check(RitualScore.WRITE.crossed(.20f,.22f,false).sound()==Chime.TOUCH,"ponta do pincel");
        check(RitualScore.DISTORTION.crossed(.78f,.80f,false).sound()==Chime.SHIFT,"encaixe");
        System.out.println("Audio: 8 sequencias OK");
        for(int n=0;n<=48;n++){
            var leaves=Folio.paginate("linha\n".repeat(n)+"@bussola\n---\n@titulo Âncora\n! Dissonância Corporal",java.util.List::of);
            int lines=0,icons=0;
            for(String leaf:leaves){
                String[] rows=leaf.split("\n",-1);
                int used=0;
                for(int row=0;row<rows.length;row++){
                    used+=Folio.height(rows[row]);
                    if(rows[row].equals("linha"))lines++;
                    if(rows[row].equals("@bussola"))icons++;
                }
                check(used<=Folio.USABLE,"margem do rodape");
            }
            check(lines==n&&icons==1&&leaves.getLast().equals("@titulo Âncora\n! Dissonância Corporal"),"paginas editaveis");
        }
        var headingPages=Folio.paginate("@passagem\n\n@titulo A fórmula\n"+"linha ".repeat(7),
            text->text.startsWith("linha")?java.util.Collections.nCopies(7,"linha"):java.util.List.of(text));
        check(headingPages.stream().noneMatch(leaf->leaf.lines().reduce((a,b)->b).orElse("").startsWith("@titulo ")),
            "título não fica isolado antes do texto");
        var noBlank=Folio.paginate("texto\n---\n---\noutro",java.util.List::of);
        check(noBlank.size()==2&&noBlank.stream().noneMatch(String::isBlank),"separadores vazios não criam folhas");
        var longText=Folio.paginate("! texto",s0->java.util.Collections.nCopies(25,s0));
        check(longText.size()==3&&longText.getLast().startsWith("! texto"),"paragrafo longo em carmesim");
        check(TravelState.losses(.22).equals("vinte e dois")&&TravelState.losses(TravelState.distortionChance(.22)).equals("dois"),"lore padrao");
        check(TravelState.distortionChance(0)==0&&TravelState.distortionChance(1)==0&&TravelState.distortionChance(.99)==.01,"limites da lore");
        System.out.println("Grimorio: paginacao e lore OK");
        for(int i=0;i<38;i++){
            int rank=CameraPath.contact(i);
            float t=Convergence.take(rank);
            check(Convergence.absorbedGlyphCount(t)==rank+1&&Convergence.pulseIntensity(t)>.99f,"absorção individual");
        }
        for(String tag:new String[]{"@circulo","@alfabeto1","@alfabeto2","@alfabeto3","@colar","@compasso","@fundamentos","@oficio","@inscricao","@passagem","@risco","@dissonante"}){
            var pages=Folio.paginate("a\n".repeat(11)+tag+"\n---\ntexto",java.util.List::of);
            check(pages.size()==3&&pages.get(1).startsWith(tag)&&pages.get(2).equals("texto"),"ilustração sem cortes");
        }
        String lore=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/nymora_runas/manuscrito.json"));
        String notes=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/nymora_runas/fundamentos.txt"))
            +java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/nymora_runas/catalisador.txt"));
        for(String leak:new String[]{"KAR pode retê-la","Só VEY pode","Falta SEL","AER desperta a essência. KAR","nascer, permanecer","Despertar →","Marque a fórmula no capítulo IX"})
            check(!lore.contains(leak)&&!notes.contains(leak),"grimorio sem gabarito");
        check(lore.contains("A ordem muda o resultado")&&notes.contains("NOVE CAUDAS ABREM O CAMINHO"),"lore essencial");
        System.out.println("Permanencia: 38 contatos, 4 ritmos, 3 taxas e 5 figuras OK");
        for(int duration:new int[]{200,400})for(int fps:new int[]{60,90,144}){
            for(boolean necklace:new boolean[]{true,false}){
                float pitch=18,zoom=0,drop=0;
                for(int frame=0;frame<=duration*fps/20;frame++){
                    float t=frame*2800f/(duration*fps);
                    float nextPitch=CameraPath.travelPitch(t,18);
                    float nextZoom=CameraPath.travelZoom(t,0);
                    float nextDrop=CameraPath.aimDrop(t,CameraPath.lift(t),necklace);
                    check(Math.abs(nextPitch-pitch)*fps<55,"trajetoria vertical");
                    check(Math.abs(nextZoom-zoom)*fps<8,"deslocamento");
                    check(Math.abs(nextDrop-drop)*fps<2,"alvo da camera");
                    pitch=nextPitch;zoom=nextZoom;drop=nextDrop;
                }
                check(pitch==18&&zoom==0&&drop==0,"devolucao da camera");
            }
        }
        System.out.println("Direcao: 2 duracoes, 2 equipamentos, 3 taxas OK");
        instability();
        for(int fps:new int[]{60,90,144}){
            float prev=0;
            for(int i=0;i<=7*fps;i++){
                float t=20f*i/fps;
                check(Rupture.snap(t,0)>=Rupture.snap(t,1)&&Rupture.snap(t,1)>=Rupture.snap(t,2),"ordem dos vinculos");
                check(Rupture.dissolve(t)==0||Rupture.snap(t,2)==1,"alma presa");
                check(Rupture.fall(t)>=prev&&Rupture.fall(t)<=1,"queda continua");
                check(t>66||Rupture.shot(t)==0,"aguarda resposta");
                prev=Rupture.fall(t);
            }
            check(prev==1&&Rupture.shot(140)==0&&Rupture.dissolve(140)==1,"fim da ruptura");
        }
        System.out.println("Ruptura: 60/90/144 OK");
        for(int fps:new int[]{60,90,144})for(int duration:new int[]{60,90,210,400}){
            float dt=20f/fps;
            for(int wait:new int[]{0,40}){
                float reply=duration*66f/140+wait;
                float from=SpiritPath.phase(reply,duration,false);
                float left=duration+wait-reply;
                float slope=SpiritPath.tangent(reply,duration,left,from);
                float previous=0;
                for(int i=0;i<=Math.ceil((duration+wait)/dt);i++){
                    float t=i*dt;
                    float phase=t<reply?SpiritPath.phase(t,duration,false):
                        SpiritPath.resume((t-reply)/left,from,slope);
                    check(phase>=previous-.0001f&&phase<=140.001f,"tempo monotono");
                    check(phase-previous<1.36f*140*dt/duration+.001f,"salto de fase");
                    if(t>=reply-wait&&t<reply)check(Math.abs(phase-66)<.001,"espera");
                    previous=phase;
                }
                check(Math.abs(previous-140)<.001,"prazo original");
            }
            for(int i=0;i<=fps;i++){
                float t=140f*i/fps;
                float a=CameraPath.travelYaw(t,179,-179,179);
                float b=CameraPath.travelYaw(t,179,-179,-181);
                check(Math.abs(CameraPath.shortest(a-b))<.001,"costura angular");
                check(CameraPath.lift(t)>=0&&CameraPath.lift(t)<.52,"levitacao");
            }
        }
        for(int fps:new int[]{60,90,144}){
            float prev=0;
            for(int i=0;i<=Math.ceil(fps*.3);i++){
                float blend=SpiritPath.smoother(i/(fps*.3f));
                check(blend>=prev&&blend<=1,"retorno ao pular");
                check(Math.abs(CameraPath.shortest(-179-179)*blend)<=2,"arco curto ao pular");
                prev=blend;
            }
            check(prev==1,"retorno completo");
        }
        for(int total:new int[]{20,80,120,280,480,1200}){
            int seal=SpiritPath.arrivalTicks(total,80);
            check(seal<=80&&total-seal>=12,"tempo de chegada");
            check(SpiritPath.phase(total-seal,total-seal,false)==66,"aguardar resposta");
        }
        for(var part:Reassembly.Part.values())for(float h:new float[]{0,.5f,1})for(float seed:new float[]{0,.99f}){
            float previous=1;
            for(int i=0;i<=144;i++){
                float v=part.scatter(1-i/144f,h,seed);
                check(v<=previous&&v>=0&&(i!=0||v==1),"reconstrucao continua");
                previous=v;
            }
            check(previous==0,"skin completa");
        }
        for(var part:Reassembly.Part.values())for(float h:new float[]{0,.5f,1})for(float seed:new float[]{0,1}){
            for(int fps:new int[]{60,90,144}){
                float last=0;
                for(int frame=0;frame<=fps;frame++){
                    float t=part.departure((float)frame/fps,h,seed);
                    check(t>=last && t-last<.09f,"continuidade da materia");
                    last=t;
                }
                check(last==1 && part.departure(0,h,seed)==0,"extremos da materia");
            }
        }
        check(Reassembly.Part.LEFT_LEG.departure(.45f,0,0)==1 &&
              Reassembly.Part.HEAD.departure(.45f,0,0)==0,"desmontagem dos pes antes da cabeca");
        check(Reassembly.part(10,60)==Reassembly.Part.LEFT_LEG&&Reassembly.part(50,61)==Reassembly.Part.LEFT_ARM,"camada externa");
        check(Reassembly.Part.RIGHT_LEG.scatter(.66f,0,0)==0&&Reassembly.Part.HEAD.scatter(.66f,0,0)==1,"pes antes da cabeca");
        for(int n=0;n<6;n++){
            float end=Convergence.take(((n+1)*38+5)/6-1);
            check(Convergence.ornament(end-.01f,n)==0&&Convergence.ornament(end+1.5f,n)==1
                &&Convergence.ornament(124,n)==0,"grupo do colar");
        }
        var hand=Reassembly.Part.RIGHT_ARM;
        check(hand.rupture(.15f,1,0)>hand.rupture(.21f,1,0),"tentativa de recomposicao");
        check(Reassembly.Part.BODY.departure(.36f,.5f,0)>0&&hand.departure(.36f,0,0)==0,"tronco antes dos bracos");
        for(int fps:new int[]{60,90,144})for(float sign:new float[]{-1,1})
            for(float weight:new float[]{.52f,1}){
                float start=sign*179,previous=start;
                for(int frame=0;frame<=fps*7;frame++){
                    float u=frame/(fps*7f);
                    float base=CameraPath.shortest(start+sign*2*u);
                    float target=CameraPath.travelYaw(140*u,start,start,base);
                    float yaw=CameraPath.blendYaw(start,base,target,weight);
                    check(Math.abs(yaw-previous)<4,"continuidade angular em 180 graus");
                    previous=yaw;
                }
                check(Math.abs(CameraPath.shortest(previous-sign*181))<.001f,"retorno da camera");
            }
        // Eye at 1.62, camera clearance .19. Narrow passages along three local axes.
        for(int axis:new int[]{0,45,90,-45,-90}){
            boolean clear=false;
            for(int i=0;i<CameraPath.PROBES;i++){
                double pitch=Math.toRadians(CameraPath.probePitch(i));
                double y=1.62+Math.sin(pitch)*4.2;
                double cross=Math.sin(Math.toRadians(CameraPath.probeYaw(i)-axis))*Math.cos(pitch)*4.2;
                if(y>.19&&y<1.81&&Math.abs(cross)<.31)clear=true;
            }
            check(clear,"camera em corredor baixo");
        }
        System.out.println("Camera: 5 corredores OK");
        check(Reassembly.shot(0)==0&&Reassembly.shot(1)==0,"camera de chegada");
        boolean[] seen=new boolean[38];
        for(int glyph=0;glyph<38;glyph++){
            int beat=CameraPath.contact(glyph);
            check(beat>=0&&beat<38&&!seen[beat],"contato unico");
            if(glyph!=0&&glyph!=23)check(beat>CameraPath.contact(glyph-1),"ordem da inscricao");
            seen[beat]=true;
        }
        for(int fps:new int[]{60,90,144})for(int delta:new int[]{-180,-60,0,60,180}){
            float prev=179;
            for(int i=0;i<=7*fps;i++){
                float t=i*20f/fps;
                float current=CameraPath.travelYaw(t,179,179+delta,179);
                check(Math.abs(current-prev)<155f/fps,"continuidade da viagem");
                check(CameraPath.travelZoom(t,4)>2.4f,"distancia de detalhe");
                prev=current;
            }
            check(prev==179,"retorno da viagem");
        }
        for(int fps:new int[]{24,60,144,240}){
            float last=179;
            for(int i=0;i<=fps*7;i++){
                float t=i*20f/fps;
                float yaw=CameraPath.travelYaw(t,179,-179,179);
                check(Math.abs(yaw-last)<145f/fps,"orbita");
                last=yaw;
            }
            check(last==179,"retorno");
        }
        for(float t:new float[]{0,140}){
            check(CameraPath.travelPitch(t,17)==17&&CameraPath.travelZoom(t,0)==0&&CameraPath.lift(t)==0,"camera");
        }
        for(int i=-1;i<=6;i++)check(RitualRules.slot(i)==(i>=0&&i<5),"slot "+i);
        check(RitualRules.finished(5)&&!RitualRules.finished(4)&&!RitualRules.finished(6),"conclusão");
        check(RitualRules.name("  Casa  ").equals("Casa"),"nome");
        check(RitualRules.name("a".repeat(50)).length()==32,"limite");
        check(RitualRules.name(null).isEmpty(),"nulo");
        check(String.join(" ",RitualRules.WORDS).equals("NOVE CAUDAS ABREM O CAMINHO"),"frase");
        check(RitualRules.inside(.74,0,.74)&&RitualRules.inside(0,.18,-.74),"borda");
        check(!RitualRules.inside(2.5,0,2.5)&&!RitualRules.inside(0,-.19,0),"fora");
        check(RitualRules.CHARGE==80,"tempos");
        check(Presence.choose(false,false,false,0,600)==Presence.Journey.FIRST,"primeira viagem");
        check(Presence.choose(true,false,false,10,600)==Presence.Journey.NEW,"novo destino");
        check(Presence.choose(true,true,false,10,600)==Presence.Journey.KNOWN,"destino conhecido");
        check(Presence.choose(true,false,true,600,600)==Presence.Journey.RETURN,"volta imediata");
        check(Presence.choose(true,true,true,601,600)==Presence.Journey.KNOWN,"volta expirada");
        check(Presence.choose(true,true,true,0,0)==Presence.Journey.KNOWN,"janela desligada");
        Presence a=new Presence(), b=new Presence();
        for(int i=0;i<79;i++)check(!a.charge(),"sem abertura antecipada");
        a.exit();
        check(!a.beginTravel(140)&&a.intensity()==0,"cancelamento");
        for(int i=0;i<79;i++)check(!a.charge(),"reinício");
        check(!b.charge()&&a.charge()&&b.intensity()==1,"jogadores independentes");
        a.close();
        for(int i=0;i<120;i++)check(!a.charge(),"aguardar saída");
        check(!a.beginTravel(140),"menu fechado");
        a.exit();
        for(int i=0;i<80;i++)check(a.charge()==(i==79),"reentrada");
        check(a.beginTravel(140)&&!a.beginTravel(140),"viagem única");
        for(int i=0;i<140;i++)check(a.arrive()==(i==139),"tempo de viagem");
        check(!a.arrive()&&!a.charge(),"fim de viagem");
        for(int duration:new int[]{24,32,70,140,211,560}){
            check(SpiritPath.phase(duration+100,duration,false)==66,"aguarda VEY");
            check(SpiritPath.phase(duration,duration,true)==140,"selo");
            for(int n=0;n<duration;n++)
                check(SpiritPath.phase(n,duration,false)<80,"sem abertura antes da resposta");
        }
        for(int fps:new int[]{24,30,60,90,144,240}){
            double dt=20.0/fps;
            for(double t=0;t<=160;t+=dt){
                float time=(float)t, next=(float)(t+dt);
                for(float start:new float[]{179,-179,0}){
                    float focus=start==0?178:-start;
                    double delta=CameraPath.yaw(next,start,focus,start)-CameraPath.yaw(time,start,focus,start);
                    check(Math.abs(delta)<31*dt,"yaw seam");
                }
                check(Math.abs(CameraPath.zoom(next,0)-CameraPath.zoom(time,0))<1.2*dt,"zoom");
                check(Math.abs(CameraPath.pitch(next,5)-CameraPath.pitch(time,5))<6*dt,"pitch");
            }
        }
        for(int mask=0;mask<63;mask++)check(!Script.simulate(Script.CROSSING,mask).success(),"conhecimento incompleto");
        for(int id=0;id<Penmanship.SIGNS.length;id++){
            int[][] paths=Penmanship.SIGNS[id].paths();
            for(int k=0;k<paths.length;k++){
                int[] path=paths[k],samples=new int[path.length/2];
                for(int n=0;n<samples.length;n++)samples[n]=Penmanship.pack(64+path[2*n]*8,64+path[2*n+1]*8);
                check(Penmanship.validate(id,k,false,samples),"traço "+id+"."+k);
                check(!Penmanship.validate(id,k,true,new int[]{samples[0]}),"soltar cedo");
                if(samples.length>2)check(!Penmanship.validate(id,k,false,new int[]{samples[0],samples[samples.length-1]}),"atalho");
                var trace=new Penmanship.Trace(id,k,false);
                check(!trace.add(0),"fora");
                check(trace.add(samples[0])&&!trace.add(0)&&trace.segment==0&&trace.length==0,"recuo");
            }
        }
        int count=0;
        for(int i=0;i<46656;i++){
            int[] order=new int[6];
            for(int k=i,n=0;n<6;k/=6,n++)order[n]=k%6;
            if(Script.simulate(order,63).success()){
                count++;check(java.util.Arrays.equals(order,Script.CROSSING),"ordem");
            }
        }
        check(count==1,"uma travessia");
        for(int i=0;i<6;i++){
            check(!Script.simulate(java.util.Arrays.copyOf(Script.CROSSING,i),63).success(),"fórmula incompleta");

        }
        System.out.println("OK: 46656 combinacoes, seis experimentos e conhecimento.");
        System.out.println("OK: ritual, nomes, presenca, jogadores, saida, viagem, camera e resposta.");
    }
    static void check(boolean value,String msg){if(!value)throw new AssertionError(msg);}
}
