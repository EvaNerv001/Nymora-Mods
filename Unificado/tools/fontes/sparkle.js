// estrela de 4 pontas com brilho macio, 32x32, branca (a cor vem do vértice); fundo transparente (vai em render aditivo)
const fs=require("fs");const {encode}=require("./png.js");const N=32,px=Buffer.alloc(N*N*4);
for(let y=0;y<N;y++)for(let x=0;x<N;x++){const u=(x+.5)/N*2-1,v=(y+.5)/N*2-1,r=Math.hypot(u,v);
 const ray=Math.max(Math.exp(-Math.abs(u)*14)*Math.max(0,1-Math.abs(v)),Math.exp(-Math.abs(v)*14)*Math.max(0,1-Math.abs(u)));
 const diag=.35*Math.max(Math.exp(-Math.abs(u-v)*10),Math.exp(-Math.abs(u+v)*10))*Math.max(0,1-r*1.6);
 const core=Math.exp(-r*r*40), glow=.35*Math.exp(-r*r*6);
 const a=Math.min(1,ray+diag+core+glow);const i=(y*N+x)*4;const k=Math.round(255*a);px[i]=k;px[i+1]=k;px[i+2]=k;px[i+3]=k;}
fs.writeFileSync(process.argv[2],encode(N,N,px));console.log("ok");
