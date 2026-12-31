// Reproduce the approved painter's order to recover the owner of every visible UV pixel.
// Refuse stale contours if the artist changes the source texture. Never overwrite escamas.png.
const dir='src/main/resources/assets/etherealms_races/textures/entity/draconian/'
let owner=0
const ids=new Uint8Array(128*80)
const fs=require('fs'),z=require('zlib'),id=require('crypto').randomUUID
const W=128,H=80,b=Buffer.alloc(W*H*4)
function put(x,y,v,a){if(y<0||y>=48)return;let i=(y*W+((x+128)%128))*4;ids[i/4]=owner;b.set([v,v,v,a],i)}
for(let row=8;row>=0;row--)for(let j=0;j<16;j++){
 owner=1+row*16+j
 let cx=j*8+(row%2)*4,phase=cx*Math.PI/64
 let top=Math.round(4+3*Math.sin(phase*2+.3)+2*Math.sin(phase*3-1))
 let cy=top+row*7-4
 if(row===0&&Math.sin(phase*3)<-.22)continue
 let a=row===0?133:row===1?215:255
 for(let k=0;k<13;k++){
 let w=[4,4,4,4,4,4,4,4,3,3,2,1,0][k]
 for(let x=-w;x<=w;x++){
 let v=205+Math.round(8*Math.cos(phase*3+row)) + (x<0?20:-7)-Math.abs(x)*6+Math.min(k,6)*3
 if(x===-1||x===0)v+=18
 if(k>=7&&x===-w)v=247
 if(k>=7&&x===w)v=158
 if(k===12)v=146; if(k===7&&x===-2)v=255; if(k<5)v-=33
 put(cx+x,cy+k,Math.min(255,v),a)
 }
 }
}
function u(n){let b=Buffer.alloc(4);b.writeUInt32BE(n>>>0);return b}
function chunk(n,b){let v=Buffer.concat([Buffer.from(n),b]);return Buffer.concat([u(b.length),v,u(z.crc32(v))])}
function encode(){let rows=[];for(let i=0;i<H;i++)rows.push(Buffer.from([0]),b.subarray(i*512,i*512+512))
return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([u(W),u(H),Buffer.from([8,6,0,0,0])])),chunk('IDAT',z.deflateSync(Buffer.concat(rows))),chunk('IEND',Buffer.alloc(0))])
}
const ref=fs.readFileSync(dir+'escamas.png')
const pixels=z.inflateSync(ref.subarray(41,ref.length-16))
if(!pixels.equals(z.inflateSync(encode().subarray(41))))throw Error('UV mismatch')
console.log(new Set(ids).size-1,'individual scales')
for(let i=0;i<ids.length;i++){
 let n=ids[i]
 if(n)b.set([n,(n*113)%256,(n*71)%256,255],i*4)
}
fs.writeFileSync(dir+'scale_ids.png',encode())
