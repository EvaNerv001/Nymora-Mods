// tufo de nuvem 128x128: redondo e macio, chega a ZERO antes da borda (nada de quadrado aparecendo), miolo cheio com leve textura de algodão
const fs=require("fs");const {encode}=require("./png.js");
const N=128,px=Buffer.alloc(N*N*4);
function h(x,y){let n=Math.sin(x*127.1+y*311.7)*43758.5453;return n-Math.floor(n)}
function noise(x,y){const ix=Math.floor(x),iy=Math.floor(y),fx=x-ix,fy=y-iy,s=t=>t*t*(3-2*t);
 const a=h(ix,iy),b=h(ix+1,iy),c=h(ix,iy+1),d=h(ix+1,iy+1);return a+(b-a)*s(fx)+(c-a)*s(fy)+(a-b-c+d)*s(fx)*s(fy)}
function fbm(x,y){let v=0,a=.5,f=1;for(let i=0;i<5;i++){v+=a*noise(x*f,y*f);f*=2;a*=.5}return v}
const ss=(e0,e1,x)=>{let t=Math.max(0,Math.min(1,(x-e0)/(e1-e0)));return t*t*(3-2*t)};
for(let y=0;y<N;y++)for(let x=0;x<N;x++){
 const u=(x+.5)/N*2-1,v=(y+.5)/N*2-1,r=Math.hypot(u,v),n=fbm(u*3+7,v*3+3);
 const edge=.62+.28*(n-.5);                                     // borda ondulada de tufo
 let a=1-ss(edge-.32,edge+.08,r);                               // macio
 a*=1-ss(.86,.98,r);                                            // garante zero antes da borda do quadrado
  a*=.93+.07*n;                                                  // textura de algodão
 const shade=Math.max(0,Math.min(1,.86+.14*(-v)+.08*(n-.5)));   // topo do tufo mais claro
 const k=Math.round(255*shade),i=(y*N+x)*4;px[i]=k;px[i+1]=k;px[i+2]=k;px[i+3]=Math.round(255*Math.max(0,Math.min(1,a)));
}
fs.writeFileSync(process.argv[2],encode(N,N,px));
const pm=Buffer.from(px);for(let i=0;i<N*N;i++){const a=pm[i*4+3]/255;pm[i*4]=Math.round(pm[i*4]*a);pm[i*4+1]=Math.round(pm[i*4+1]*a);pm[i*4+2]=Math.round(pm[i*4+2]*a);}
if(process.argv[3])fs.writeFileSync(process.argv[3],encode(N,N,pm));console.log("ok");
