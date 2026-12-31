// node tools/bardo/import-lute.cjs <folder containing licensed OGG files and provenance.json>
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const src = process.argv[2];
assert(src, 'Informe o diretório das amostras.');
const assets = path.resolve(__dirname, '../../src/main/resources/assets/etherealms_races');
const target = path.join(assets, 'sounds/lute');
const manifest = path.join(assets, 'sounds.json');
const credits = fs.readFileSync(path.join(src, 'provenance.json'), 'utf8');
const meta = JSON.parse(credits);
for (const field of ['author','source','license','changes']) assert(meta[field]?.trim(), field);
assert.equal(meta.redistributionVerified, true, 'Confirme os direitos de redistribuição.');
const names = fs.readdirSync(src).filter(n => n.toLowerCase().endsWith('.ogg'));
const bank = new Map();
for (const name of names) {
    assert(/^s[0-5]_f([0-9]|1[0-2])\.ogg$/.test(name), name);
    const bytes = fs.readFileSync(path.join(src, name));
    const head = bytes.indexOf(Buffer.from('\x01vorbis'));
    assert(bytes.toString('ascii',0,4)==='OggS' && head>=0 && bytes[head+11]===1, name+' requer Vorbis mono');
    bank.set(name.slice(0,-4),bytes);
}
for (let s=0;s<6;s++) for(let f=0;f<=12;f++) {
    assert([0,1,-1,2,-2].some(d=>bank.has('s'+s+'_f'+(f+d))), 'Sem cobertura para s'+s+'_f'+f);
}
const sounds = fs.existsSync(manifest) ? JSON.parse(fs.readFileSync(manifest,'utf8')) : {};
for (const id of Object.keys(sounds)) if (/^lute\.s[0-5]_f\d+$/.test(id)) delete sounds[id];
fs.mkdirSync(target,{recursive:true});
for (const [id,data] of bank) {
    fs.writeFileSync(path.join(target,id+'.ogg'), data);
    sounds['lute.'+id] = {sounds:['etherealms_races:lute/'+id]};
}
fs.writeFileSync(path.join(target,'provenance.json'), credits);
fs.writeFileSync(manifest,JSON.stringify(sounds,null,2)+'\n');
console.log(bank.size+' OGG registrados, 78 posições cobertas.');
