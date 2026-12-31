const zlib=require("zlib");
function decode(buf){let p=8,w,h,ct,bd,idat=[];while(p<buf.length){const len=buf.readUInt32BE(p),type=buf.toString('ascii',p+4,p+8),d=buf.subarray(p+8,p+8+len);
 if(type==='IHDR'){w=d.readUInt32BE(0);h=d.readUInt32BE(4);bd=d[8];ct=d[9];if(d[12])throw 'interlaced'}else if(type==='IDAT')idat.push(d);p+=12+len;}
 if(bd!==8||(ct!==6&&ct!==2))throw 'formato '+bd+'/'+ct;const bpp=ct===6?4:3,raw=zlib.inflateSync(Buffer.concat(idat)),st=w*bpp,px=Buffer.alloc(w*h*4);let prev=Buffer.alloc(st);
 for(let y=0;y<h;y++){const f=raw[y*(st+1)],line=Buffer.from(raw.subarray(y*(st+1)+1,(y+1)*(st+1)));
  for(let i=0;i<st;i++){const a=i>=bpp?line[i-bpp]:0,b=prev[i],c=i>=bpp?prev[i-bpp]:0;let v=line[i];
   if(f===1)v+=a;else if(f===2)v+=b;else if(f===3)v+=(a+b)>>1;else if(f===4){const pp=a+b-c,pa=Math.abs(pp-a),pb=Math.abs(pp-b),pc=Math.abs(pp-c);v+=(pa<=pb&&pa<=pc)?a:(pb<=pc?b:c);}line[i]=v&255;}
  for(let x=0;x<w;x++){const o=(y*w+x)*4;px[o]=line[x*bpp];px[o+1]=line[x*bpp+1];px[o+2]=line[x*bpp+2];px[o+3]=bpp===4?line[x*bpp+3]:255;}prev=line;}
 return {w,h,px};}
function crc(b){let c,t=[];for(let n=0;n<256;n++){c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;t[n]=c>>>0}let r=0xffffffff;for(const x of b)r=t[(r^x)&255]^(r>>>8);return (r^0xffffffff)>>>0}
function chunk(type,d){const l=Buffer.alloc(4);l.writeUInt32BE(d.length);const td=Buffer.concat([Buffer.from(type),d]);const c=Buffer.alloc(4);c.writeUInt32BE(crc(td));return Buffer.concat([l,td,c])}
function encode(w,h,px){const raw=Buffer.alloc((w*4+1)*h);for(let y=0;y<h;y++){raw[y*(w*4+1)]=0;px.copy(raw,y*(w*4+1)+1,y*w*4,(y+1)*w*4)}
 const ih=Buffer.alloc(13);ih.writeUInt32BE(w,0);ih.writeUInt32BE(h,4);ih[8]=8;ih[9]=6;
 return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',ih),chunk('IDAT',zlib.deflateSync(raw,{level:9})),chunk('IEND',Buffer.alloc(0))]);}
function half(im){const w=im.w>>1,h=im.h>>1,o=Buffer.alloc(w*h*4);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){let r=0,g=0,b=0,a=0,n=0;for(const[dx,dy]of[[0,0],[1,0],[0,1],[1,1]]){const i=((y*2+dy)*im.w+x*2+dx)*4,al=im.px[i+3];a+=al;if(al>0){r+=im.px[i]*al;g+=im.px[i+1]*al;b+=im.px[i+2]*al;n+=al}}
  const q=(y*w+x)*4;if(n>0){o[q]=Math.round(r/n);o[q+1]=Math.round(g/n);o[q+2]=Math.round(b/n)}o[q+3]=a/4>=128?255:0; /* alfa 0 ou 255: sem bordas meio transparentes */}
 return {w,h,px:o};}
module.exports={decode,encode,half};
