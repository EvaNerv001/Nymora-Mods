// node tools/bardo/import-midi.mjs arquivo.mid march [trilha=1] [canal=1]
// Saída: uma linha para data/etherealms_races/bard/<id>.txt. Não altera assets.
// SMF 0/1, PPQ, melodia isolada. Trilha e canal começam em 1. Não transpõe nem recorta.
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

function check(ok, message) {
    if (!ok) throw new Error(message);
}

export function convert(data, id, track=1, channel=1) {
    let p=0, end=data.length;
    function take(n) {
        check(n>=0 && p+n<=end, 'MIDI truncado');
        const result=data.subarray(p,p+n);
        p+=n;
        return result;
    }
    function variable() {
        let value=0;
        for(let n=0;n<4;n++) {
            const b=take(1)[0];
            value=value*128+(b&127);
            if(b<128) return value;
        }
        throw new Error('Valor MIDI inválido');
    }
    check(take(4).toString()==='MThd','Cabeçalho MIDI ausente');
    const header=take(take(4).readUInt32BE());
    const tracks=header.readUInt16BE(2), ppq=header.readUInt16BE(4);
    check(header.readUInt16BE()<=1 && ppq>0 && ppq<32768,'Use MIDI 0/1 com pulsos por semínima');
    check(Number.isInteger(track)&&track>=1&&track<=tracks&&Number.isInteger(channel)&&channel>=1&&channel<=16,'Trilha ou canal inválido');
    const events=[];
    for(let t=1;t<=tracks;t++) {
        end=data.length;
        check(take(4).toString()==='MTrk','Trilha inválida');
        const size=take(4).readUInt32BE();
        check(p+size<=end,'Trilha truncada');
        end=p+size;
        let tick=0, status=0;
        while(p<end) {
            tick+=variable();
            if(data[p]>=128) status=take(1)[0];
            if(status===255) {
                const kind=take(1)[0], bytes=take(variable());
                if(kind===81) {
                    check(bytes.length===3 && bytes.readUIntBE(0,3)>0,'Tempo inválido');
                    events.push({tick,tempo:bytes.readUIntBE(0,3)});
                }
                status=0;
            } else if(status===240 || status===247) {
                take(variable()); status=0;
            } else {
                check(status>=128 && status<240,'Status MIDI inválido');
                const cmd=status>>4, bytes=take(cmd===12||cmd===13?1:2);
                if(t!==track || (status&15)!==channel-1) continue;
                if(cmd===8 || cmd===9) events.push({tick,key:bytes[0],on:cmd===9&&bytes[1]>0});
                if(cmd===14 || (cmd===11&&bytes[0]===64&&bytes[1]>=64))
                    throw new Error('Converta bends e pedal em notas explícitas antes de importar');
            }
        }
    }
    const notes=[], open=[43,48,53,57,62,67];
    let tick=0, time=0, tempo=500000, active=null;
    for(const e of events.sort((a,b)=>a.tick-b.tick || Number(!!a.on)-Number(!!b.on))) {
        time+=(e.tick-tick)*tempo/ppq/1000;
        tick=e.tick;
        if(e.tempo) { tempo=e.tempo; continue; }
        if(e.on) {
            check(!active,'Isole uma linha sem acordes ou sobreposições');
            check(e.key>=43 && e.key<=79,'Nota fora de G2–G5: '+e.key);
            const course=open.findLastIndex(x=>x<=e.key);
            active={start:Math.round(time),key:e.key,course:course+1,fret:e.key-open[course]};
        } else {
            check(active?.key===e.key,'Fim de nota sem ataque correspondente');
            active.length=Math.round(time)-active.start;
            check(active.length>0 && active.length<=60000,'Duração inválida');
            notes.push(active); active=null;
        }
    }
    check(!active,'Última nota sem encerramento');
    const skill=['march','hymn','life','rebirth','war','requiem'].indexOf(id);
    check(skill>=0,'ID de melodia desconhecido');
    const advanced=skill>=3;
    check(advanced?notes.length>=16&&notes.length<=20:notes.length>=10&&notes.length<=12,
        'Ataques encontrados: '+notes.length+'. Selecione '+(advanced?'16–20':'10–12')+' na trilha e no canal corretos');
    const first=notes[0].start, span=notes.at(-1).start-first;
    check(span>0 && span<=60000,'Trecho maior que 60 segundos ou sem intervalo');
    let previous=-Infinity;
    return 'v2 '+notes.map(n=>{
        const start=n.start-first;
        const beat=Math.floor(start*(advanced?5322:4480)/span);
        check(beat-previous>=(advanced?150:195),'Ataques próximos demais no tempo de jogo em '+start+' ms');
        previous=beat;
        return [start,n.length,n.course,n.fret].join(':');
    }).join(' ');
}

if(process.argv[1] && import.meta.url===pathToFileURL(process.argv[1]).href) {
    const [, ,file,id,track='1',channel='1']=process.argv;
    try {
        check(file && id,'Uso: node tools/bardo/import-midi.mjs arquivo.mid march [trilha] [canal]');
        console.log(convert(readFileSync(file),id,Number(track),Number(channel)));
    } catch(error) {
        console.error(error.message);
        process.exitCode=1;
    }
}
