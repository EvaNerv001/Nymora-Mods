const fs=require('node:fs');
const m=JSON.parse(fs.readFileSync(process.argv[2]||'art/nymora_tavern_demon_v04.bbmodel'));
const dir='src/main/resources/assets/nymora_events/';
m.textures.forEach((t,i)=>fs.writeFileSync(dir+'textures/gui/tavern/v04_'+i+'.png',Buffer.from(t.source.split(',')[1],'base64')));
const byId=new Map([...m.groups,...m.elements].map(e=>[e.uuid,e]));
// Corner bits select max X, Y, Z. Each face starts at the top left of its UV rectangle.
const corners={north:[3,2,0,1],south:[6,7,5,4],west:[2,6,4,0],east:[7,3,1,5],up:[2,3,7,6],down:[4,5,1,0]};
function bone(node){
    const {name,origin,rotation}=byId.get(node.uuid);
    const children=[], cubes=[];
    for(const id of node.children){
        if(typeof id!=='string'){children.push(bone(id));continue}
        const c=byId.get(id);
        if(c.type!=='cube')continue;
        const vertices=[];
        for(const [side,f] of Object.entries(c.faces)){
            if(f.texture==null)continue;
            if(f.rotation||c.inflate)throw Error(c.name);
            corners[side].forEach((bits,i)=>{
                const xyz=c.from.map((v,j)=>bits&(1<<j)?c.to[j]:v);
                vertices.push(...xyz,f.uv[i===1||i===2?2:0]/128,f.uv[i>=2?3:1]/128);
            });
        }
        if(new Set(Object.values(c.faces).map(f=>f.texture)).size!==1)throw Error(c.name);
        cubes.push({origin:c.origin,rotation:c.rotation||[0,0,0],texture:c.faces.north.texture,vertices});
    }
    return {name,origin,rotation,children,cubes};
}
const clips={};
for(const a of m.animations){
    const tracks={};
    for(const b of Object.values(a.animators)){
        if(!b.keyframes)continue;
        const channels=tracks[b.name]={};
        for(const k of b.keyframes){
            const {x,y,z}=k.data_points[0];
            (channels[k.channel]??=[]).push({time:k.time,smooth:k.interpolation==='catmullrom',value:[+x,+y,+z]});
        }
        for(const keys of Object.values(channels))keys.sort((a,b)=>a.time-b.time);
    }
    clips[a.name.slice(10)]={length:a.length,tracks};
}
fs.writeFileSync(dir+'demon_v04.json',JSON.stringify({roots:m.outliner.map(bone),clips}));
