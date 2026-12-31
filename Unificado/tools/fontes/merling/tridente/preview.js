// Prévia do .bbmodel com transparência real: raio atravessa os voxels e mistura cada face externa (alpha da textura) sobre um fundo.
const fs=require("fs");const {decode,encode}=require("./png.js");
const b=JSON.parse(fs.readFileSync(process.argv[2]));const out=process.argv[3];
const t=decode(Buffer.from(b.textures[0].source.split(",")[1],"base64"));
const V=.5,G=new Map();const NAMES=["west","east","down","up","north","south"];
for(const e of b.elements){const x=Math.round(e.from[0]/V),y=Math.round(e.from[1]/V),z=Math.round(e.from[2]/V);G.set(x+","+y+","+z,e.faces);}
function texel(f){const [u0,v0]=f.uv;const i=((Math.floor(v0)+1)*t.w+Math.floor(u0)+1)*4;return [t.px[i],t.px[i+1],t.px[i+2],t.px[i+3]/255];}
const views=[[0,0,"frente"],[90,0,"lado"],[-35,-18,"3/4"]];
const S=8,W=60*S/1,Hh=46*S,img=Buffer.alloc(W*views.length*Hh*4);
const L=[.35,.8,-.45];
views.forEach(([yaw,pitch],vi)=>{const r=Math.PI/180,cy=Math.cos(yaw*r),sy=Math.sin(yaw*r),cp=Math.cos(pitch*r),sp=Math.sin(pitch*r);
 const fwd=[sy*cp,-sp,cy*cp],right=[cy,0,-sy],up=[sy*sp,cp,cy*sp];
 for(let py=0;py<Hh;py++)for(let px=0;px<W;px++){
  const sx=(px-W/2)/S*1.15,syy=(Hh*.5-py)/S*1.15+19.5;
  // fundo: "cena" com faixas (mostra o que fica atrás através da água)
  const band=((Math.floor((px+vi*7)/18)+Math.floor(py/18))&1);let col=py>Hh*.72?(band?[120,105,85]:[95,82,66]):(band?[60,90,130]:[40,70,110]);
  if((px>>2)%23===0) col=[220,120,60];                                 // postes laranja atrás (para ver a transparência)
  const ro=[0,1,2].map(i=>right[i]*sx+up[i]*(syy-19.5)+(-fwd[i])*40+[0,19.5,0][i]);
  // DDA na grade de voxels
  let p=ro.map(v=>v/V),d=fwd;const cell=p.map(Math.floor),step=d.map(v=>v>0?1:-1),tD=d.map(v=>Math.abs(1/(v||1e-9)));
  const tM=[0,1,2].map(i=>((d[i]>0?cell[i]+1-p[i]:p[i]-cell[i]))*tD[i]);
  const layers=[];let lastAxis=-1;
  for(let it=0;it<400;it++){
    const f=G.get(cell.join(","));
    if(f&&lastAxis>=0){const nm=NAMES[lastAxis*2+(step[lastAxis]>0?0:1)];const fc=f[nm];
      if(fc&&fc.texture!==null){const c=texel(fc);const n=[0,0,0];n[lastAxis]=-step[lastAxis];const sh=.62+.38*Math.max(0,n[0]*L[0]+n[1]*L[1]+n[2]*L[2]);layers.push([c[0]*sh,c[1]*sh,c[2]*sh,c[3]]);}}
    let a=tM[0]<tM[1]?(tM[0]<tM[2]?0:2):(tM[1]<tM[2]?1:2);cell[a]+=step[a];tM[a]+=tD[a];lastAxis=a;
  }
  // só a face de ENTRADA de cada voxel (de frente para a câmera); mistura de trás para frente
  for(let k=layers.length-1;k>=0;k--){const c=layers[k];col=col.map((v,i)=>v*(1-c[3])+c[i]*c[3]);}
  const o=(py*W*views.length+vi*W+px)*4;img[o]=col[0];img[o+1]=col[1];img[o+2]=col[2];img[o+3]=255;}
});
fs.writeFileSync(out,encode(W*views.length,Hh,img));console.log("ok",out);
