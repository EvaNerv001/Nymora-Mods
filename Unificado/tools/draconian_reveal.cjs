const fs=require('fs'),z=require('zlib')
const out='src/main/resources/assets/etherealms_races/textures/entity/draconian/'
function smooth(x){let q=Math.max(0,Math.min(1,x));return q*q*(3-2*q)}
// Neutral reveal field. The future renderer multiplies mask RGB by Data.skin() before blending.
function reveal(x,y,t){
let u=x/8,v=y/8,h=-1,l=x,start=1,fade=1
for(let side of [0,1]){
let U=side?32:40,V=side?52:20
if(u>=U&&u<U+16-2*t&&v>=V&&v<V+12){
l=Math.floor((u-U)*128/(16-2*t))+side*39
let q=(l+t*21)*Math.PI/64
h=y-8*V
let wave=6*Math.sin(q*2+.07*h)+3*Math.cos(q*5-.04*h)+2*Math.sin(q*3)

fade=smooth((h-3+wave*.72)/11)
}
if(u>=U+4&&u<U+12-2*t&&v>=V-4&&v<V){h=16+y%28;fade=u<U+8-t?.34:1}
if(u>=(side?16:0)&&u<(side?32:16)&&v>=(side?58:26)&&v<(side?62:30)){
h=y-8*(side?58:26);let w=5*Math.sin(x*.1+side+t)+3*Math.sin(x*.24)
fade=smooth((h+w)/10)
}}
if(u>=22&&u<26&&v>=20&&v<22){h=y-158;fade=smooth((17-h+3*Math.cos(x*.4))/9)}
let face=u>=8&&u<16&&v>=8&&v<16
if(face){
let dx=Math.min(x-64,127-x),dy=y-64,sg=u<12?1:-1
let edge=5+9*Math.exp(-(((dy-45)/7)**2))+12*Math.exp(-(((dy-61)/5)**2))+4*Math.exp(-(((dy-21)/6)**2))+2*Math.sin(dy*.31+sg+t)
h=dy+8;l=x+18
fade=.91*smooth((edge-dx+2)/5)*smooth((dy-12-sg*4)/8)
}
if(h<0)return
// Smooth local fronts from independent, staggered nuclei around the UV circumference.
let ax=l%128,ay=h,phase=t*17+Math.floor(y/128)*11
function front(seed){
let best=1
for(let j=0;j<15;j++){
let dx=Math.abs(ax-(j*43.7+phase+seed*17)%128);dx=Math.min(dx,128-dx)
let dy=ay-(j*27.9+phase*2+seed*11)%96
best=Math.min(best,Math.hypot(dx*.86,dy)*.022+.025*((j*7+seed)%6))
}
return Math.max(0,Math.min(.66,best-.09+.043*Math.sin(.31*ax+.17*ay+seed)+.026*Math.cos(ay*.45-ax*.19)+(face?.055:0)))
}
start=front(0)
let release=.74*start+.26*front(2)
if(h>=48)h=20+(h-20)%28
let m=4*(h*128+l%128)
return [m/4,fade,start,release]
}
let data=Buffer.alloc(2*512*512*5)
for(let t=0;t<2;t++)for(let y=0;y<512;y++)for(let x=0;x<512;x++){
 let field=reveal(x,y,t)
 if(!field)continue
 let [index,fade,start,end]=field,i=((t*512+y)*512+x)*5
 data.writeUInt16BE(index,i)
 data[i+2]=Math.round(255*fade)
 data[i+3]=Math.round(255*start)
 data[i+4]=Math.round(255*end)
}
fs.writeFileSync(out+'reveal.bin.gz',z.gzipSync(data,{level:9}))
