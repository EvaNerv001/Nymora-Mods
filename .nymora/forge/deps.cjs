// Baixa, do pack.lock.json, as bibliotecas que os mods usam para compilar (compileOnly ../mods/*.jar),
// conferindo tamanho e SHA-256. Uso: node forge/deps.cjs --lock pack.lock.json --out mods --match photon-,ldlib2-
const fs=require('node:fs'),p=require('node:path'),crypto=require('node:crypto')
const arg=k=>{const i=process.argv.indexOf('--'+k);return i>0?process.argv[i+1]:undefined}
;(async()=>{
 const lock=JSON.parse(fs.readFileSync(arg('lock'),'utf8')),out=arg('out'),match=(arg('match')||'').split(',').filter(Boolean)
 if(!out||!match.length)throw Error('Uso: --lock --out --match')
 fs.mkdirSync(out,{recursive:true})
 const list=lock.files.filter(f=>f.path.startsWith('mods/')&&match.some(m=>p.basename(f.path).startsWith(m)))
 if(list.length!==match.length)throw Error('Bibliotecas não encontradas no pack.lock: '+match.join(', '))
 for(const f of list){
  if(!/^https:\/\/(cdn\.modrinth\.com|github\.com)\//.test(f.url||''))throw Error('URL não permitida: '+f.url)
  const r=await fetch(f.url,{headers:{'User-Agent':'NymoraUnit-Forge'}})
  if(!r.ok)throw Error(`HTTP ${r.status}: ${f.url}`)
  const b=Buffer.from(await r.arrayBuffer())
  if(b.length!==f.size||crypto.createHash('sha256').update(b).digest('hex')!==f.sha)throw Error('Hash diferente: '+f.path)
  fs.writeFileSync(p.join(out,p.basename(f.path)),b)
  console.log('ok',p.basename(f.path))
 }
})().catch(e=>{console.error('FORGE deps: '+e.message);process.exit(1)})
