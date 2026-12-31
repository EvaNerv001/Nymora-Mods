// Gera tridente_oceanico.bbmodel (voxels de 0,5 unidade, só faces externas) + textura 128x128 de água translúcida.
const fs=require("fs");const {encode}=require("./png.js");
const V=0.5;                         // tamanho do voxel (unidades do Blockbench)
const H=76;                          // 76 voxels = 38 unidades
const G=new Map();                   // "x,y,z" -> material
const key=(x,y,z)=>x+","+y+","+z;
function put(x,y,z,m){const k=key(x,y,z);const o=G.get(k);if(o===undefined||PRI[m]>PRI[o])G.set(k,m);}
const PRI={body:1,edge:2,spiral:3,foam:4,core:0};
// ---- distância de ponto a polilinha 2D
function segD(px,py,a,b){const dx=b[0]-a[0],dy=b[1]-a[1];let t=((px-a[0])*dx+(py-a[1])*dy)/(dx*dx+dy*dy);t=Math.max(0,Math.min(1,t));const x=a[0]+dx*t-px,y=a[1]+dy*t-py;return [Math.hypot(x,y),t];}
function polyD(px,py,P){let best=1e9,bt=0,acc=0,L=0;const lens=[];for(let i=0;i<P.length-1;i++){const l=Math.hypot(P[i+1][0]-P[i][0],P[i+1][1]-P[i][1]);lens.push(l);L+=l;}
 for(let i=0;i<P.length-1;i++){const [d,t]=segD(px,py,P[i],P[i+1]);if(d<best){best=d;bt=(acc+t*lens[i])/L;}acc+=lens[i];}return [best,bt];}
// ---- 1) ponteira em caracol (onda enrolada) y 0..7
for(let y=0;y<=8;y++)for(let x=-6;x<=6;x++)for(let z=-2;z<=1;z++){
  const cx=x+.5,cy=y+.5;
  const r=Math.hypot(cx-(-1.2),cy-3.4),an=Math.atan2(cy-3.4,cx+1.2);
  const spiralR=1.2+((an+Math.PI)/(2*Math.PI))*2.6;                  // caracol: raio cresce com o ângulo
  if(Math.abs(r-spiralR)<0.85&&z>=-1&&z<=0) put(x,y,z,y<2?"foam":"edge");
}
for(let y=5;y<=9;y++)for(let x=-2;x<=1;x++)for(let z=-2;z<=1;z++) if(Math.hypot(x+.5,z+.5)<2.3) put(x,y,z,"body");   // colar da ponteira
// ---- 2) cabo redondo y 8..48 com espiral de água correndo por fora
for(let y=8;y<=48;y++)for(let x=-3;x<=2;x++)for(let z=-3;z<=2;z++){
  const cx=x+.5,cz=z+.5,r=Math.hypot(cx,cz);
  const an=Math.atan2(cz,cx);let d=an-(y*0.42);d=((d%(2*Math.PI))+3*Math.PI)%(2*Math.PI)-Math.PI;   // fita em hélice
  if(r<=2.0) put(x,y,z,Math.abs(d)<0.75?"spiral":"body");
  else if(r<=2.95&&Math.abs(d)<0.55) put(x,y,z,"spiral");                                         // fita saltada (volume 3D)
}
// ---- 3) nó da guarda + volutas (caracóis) dos lados, y 44..54
for(let y=44;y<=53;y++)for(let x=-3;x<=2;x++)for(let z=-2;z<=1;z++){
  const w=y<47?1.9:y<51?2.9:2.2; if(Math.abs(x+.5)<=w&&Math.hypot(0,z+.5)<=1.6) put(x,y,z,y>=51?"edge":"body");
}
for(const s of [-1,1]) for(let y=40;y<=54;y++)for(let x=0;x<=10;x++)for(let z=-1;z<=0;z++){
  const cx=x+.5,cy=y+.5,ox=4.8,oy=47.5;                                 // voluta: caracol para baixo e para fora
  const r=Math.hypot(cx-ox,cy-oy),an=Math.atan2(cy-oy,cx-ox);
  const want=1.0+((Math.PI-an)/(2*Math.PI))*2.8;
  if(Math.abs(r-want)<0.75&&!(cy>oy+1.5&&cx<ox)) put(s*x-(s<0?1:0),y,z,"edge");
}
// ---- 4) dentes dos lados: chama curvando para fora e voltando para dentro, com farpa
const SIDE=[[3.4,49],[7,51],[10,54],[11.6,58],[12,63],[11.5,68],[10.8,72.5],[10.4,76]];
for(const s of [-1,1]) for(let y=46;y<=77;y++)for(let x=0;x<=16;x++)for(let z=-2;z<=1;z++){
  const [d,t]=polyD(x+.5,y+.5,SIDE);const rad=2.6-1.9*Math.pow(t,2);                // engrossa na base, afina na ponta
  const zr=Math.max(.6,rad*.8);
  if(d<=rad&&Math.abs(z+.5)<=zr) put(s*x-(s<0?1:0),y,z,t>.82?"foam":(d>rad-.7?"edge":"body"));
}
for(const s of [-1,1]) for(let y=57;y<=64;y++)for(let x=6;x<=12;x++)for(let z=-1;z<=0;z++){        // farpa curvando para dentro
  const [d,t]=polyD(x+.5,y+.5,[[11,58.5],[9.2,60.2],[7.6,62.8]]); if(d<=1.0-.45*t) put(s*x-(s<0?1:0),y,z,"edge");
}
// ---- 5) dente do meio: pescoço + ponta de lança em losango
for(let y=52;y<=77;y++)for(let x=-5;x<=4;x++)for(let z=-2;z<=1;z++){
  const cx=x+.5,cz=z+.5;let hw;
  if(y<59) hw=1.6; else if(y<64) hw=1.1+(y-59)*.48;                       // pescoço e base do losango abrindo
  else hw=Math.max(.35,3.5*(1-(y-64)/13)+.2);                               // losango afinando até a ponta
  const hz=Math.max(.5,Math.min(1.6,hw*.55));
  if(Math.abs(cx)<=hw&&Math.abs(cz)<=hz) put(x,y,z,y>=72?"foam":(Math.abs(cx)>hw-.8?"edge":"body"));
}
// ---- 6) gotinhas soltas perto das pontas
for(const [x,y,z] of [[-14,75,-1],[13,76,0],[-6,78,0],[5,78,-1],[16,70,-1],[-17,68,0],[-11,79,0]]) put(x,y,z,"foam");

// ================= TEXTURA: células 8x8 (16 x 16); cada material tem 16 tons
const MATS={core:[30,120,170,150],body:[55,168,215,150],edge:[115,215,238,165],spiral:[110,235,250,200],foam:[205,245,255,185]};
const MAT_ROW={body:0,edge:1,spiral:2,foam:3,core:4};
const W=128,img=Buffer.alloc(W*W*4);
for(const [m,row] of Object.entries(MAT_ROW)) for(let v=0;v<16;v++){
  const base=MATS[m];const k=v/15;                                      // 0 = fundo (mais escuro) .. 1 = topo/reflexo
  const col=[base[0]*(.78+.4*k),base[1]*(.86+.25*k),base[2]*(.92+.12*k)].map(c=>Math.min(255,Math.round(c)));
  const a=Math.min(255,Math.round(base[3]*(.92+.12*k)));
  const cx=(v%16)*8, cy=(row*2+Math.floor(v/16))*8;
  for(let y=0;y<8;y++)for(let x=0;x<8;x++){const i=((cy+y)*W+cx+x)*4;img[i]=col[0];img[i+1]=col[1];img[i+2]=col[2];img[i+3]=a;}
}
const png=encode(W,W,img);fs.writeFileSync("tridente_oceanico.png",png);
// ================= CUBOS (1 por voxel, só faces que dão para fora)
const DIRS={north:[0,0,-1],south:[0,0,1],east:[1,0,0],west:[-1,0,0],up:[0,1,0],down:[0,-1,0]};
function hash(x,y,z){let h=(x*73856093)^(y*19349663)^(z*83492791);h=(h^(h>>>13))*1274126177;return ((h^(h>>>16))>>>0)/4294967295;}
const els=[];const uuid=()=>"xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g,c=>{const r=Math.random()*16|0;return(c=="x"?r:(r&3|8)).toString(16)});
let faces=0;
// LEVE: junta voxels vizinhos do MESMO material e com as MESMAS faces expostas num cubo maior (no máx. 4x6x4 voxels).
// Como a exposição é igual em todos os voxels do bloco, nenhuma face interna aparece na transparência. O tom de cada face sai do centro do bloco.
const ORDER=Object.entries(DIRS);
function mask(x,y,z){let mk=0;ORDER.forEach(([n,d],i)=>{if(!G.has(key(x+d[0],y+d[1],z+d[2])))mk|=1<<i;});return mk;}
const MK=new Map();for(const k of G.keys()){const [x,y,z]=k.split(",").map(Number);MK.set(k,mask(x,y,z));}
const used=new Set();
const same=(x,y,z,m,mk)=>{const k=key(x,y,z);return !used.has(k)&&G.get(k)===m&&MK.get(k)===mk;};
const keys=[...G.keys()].map(k=>k.split(",").map(Number)).sort((p,q)=>p[1]-q[1]||p[0]-q[0]||p[2]-q[2]);
for(const [x,y,z] of keys){
  const k=key(x,y,z);if(used.has(k))continue;const m=G.get(k),mk=MK.get(k);
  if(mk===0){used.add(k);continue;}                                   // voxel todo escondido: nada a desenhar
  let sx=1,sy=1,sz=1;
  while(sy<6&&same(x,y+sy,z,m,mk))sy++;
  const okX=(nx)=>{for(let j=0;j<sy;j++)if(!same(nx,y+j,z,m,mk))return false;return true;};
  while(sx<4&&okX(x+sx))sx++;
  const okZ=(nz)=>{for(let i=0;i<sx;i++)for(let j=0;j<sy;j++)if(!same(x+i,y+j,nz,m,mk))return false;return true;};
  while(sz<4&&okZ(z+sz))sz++;
  for(let i=0;i<sx;i++)for(let j=0;j<sy;j++)for(let l=0;l<sz;l++)used.add(key(x+i,y+j,z+l));
  const cxv=x+sx/2,cyv=y+sy/2,f={};
  ORDER.forEach(([n,d],i)=>{
    if(!(mk&(1<<i))){f[n]={uv:[0,0,0,0],texture:null};return;}
    let t=cyv/H*.6+.15+(n==="up"?.25:n==="north"||n==="east"?.12:0)+(hash(x,y,z)-.5)*.18;
    const band=Math.sin((cxv*.6+cyv*.25)*0.9); if(band>.85) t+=.25;
    const v=Math.max(0,Math.min(15,Math.round(t*15)));
    const cx=(v%16)*8+3,cy=MAT_ROW[m]*16+3;
    f[n]={uv:[cx,cy,cx+2,cy+2],texture:0};faces++;
  });
  els.push({name:"agua_"+m,box_uv:false,rescale:false,locked:false,render_order:"default",allow_mirror_modeling:true,
    from:[x*V,y*V,z*V],to:[(x+sx)*V,(y+sy)*V,(z+sz)*V],autouv:0,color:m==="spiral"?2:m==="foam"?6:1,origin:[0,12,0],faces:f,type:"cube",uuid:uuid()});
}
const grp={name:"tridente",origin:[0,12,0],rotation:[0,0,0],color:0,uuid:uuid(),export:true,mirror_uv:false,isOpen:true,locked:false,visibility:true,autouv:0,children:els.map(e=>e.uuid)};
const bb={meta:{format_version:"4.10",model_format:"free",box_uv:false},name:"tridente_oceanico",model_identifier:"",visible_box:[1,1,0],variable_placeholders:"",variable_placeholder_buttons:[],
  timeline_setups:[],unhandled_root_fields:{},resolution:{width:128,height:128},elements:els,
  groups:[{name:grp.name,origin:grp.origin,rotation:grp.rotation,color:0,uuid:grp.uuid,export:true,mirror_uv:false,isOpen:true,locked:false,visibility:true,autouv:0}],
  outliner:[{uuid:grp.uuid,isOpen:true,children:grp.children}],
  textures:[{path:"",name:"tridente_oceanico.png",folder:"",namespace:"",id:"0",width:128,height:128,uv_width:128,uv_height:128,particle:false,layers_enabled:false,
    render_mode:"default",render_sides:"auto",frame_time:1,frame_order_type:"loop",frame_order:"",frame_interpolate:false,visible:true,internal:true,saved:true,
    uuid:uuid(),source:"data:image/png;base64,"+png.toString("base64")}],animations:[]};
fs.writeFileSync("tridente_oceanico.bbmodel",JSON.stringify(bb));
let ymin=1e9,ymax=-1e9;for(const e of els){ymin=Math.min(ymin,e.from[1]);ymax=Math.max(ymax,e.to[1]);}
console.log("voxels",G.size,"cubos",els.length,"faces",faces,"altura",ymin,"..",ymax,"KB",Math.round(fs.statSync("tridente_oceanico.bbmodel").size/1024));
