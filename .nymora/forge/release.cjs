// FORGE: monta o pacote de uma versão a partir dos JARs compilados e do pack.lock.json, valida tudo e assina o manifesto v3.
// Roda no GitHub Actions (sem dependências além do Node e do adm-zip do launcher) e também localmente para teste.
//
// node forge/release.cjs --lock forge/pack.lock.json --built <pasta com Unificado/Runas/Eventos/build/libs>
//   --pack <pasta Pack/ do repositório> --channel experimental --sha <40 hex> --repo EvaNerv001/Nymora-Mods
//   --releases EvaNerv001/Nymora-Releases --tag exp-123 --out <pasta> [--offline <pasta com arquivos já baixados>]
// Chave privada Ed25519 (PEM) em NYMORA_SIGNING_KEY. Saída: <out>/assets/* e <out>/manifest.json
const fs=require('node:fs'),p=require('node:path'),crypto=require('node:crypto')
const root=p.join(__dirname,'..')
const {inspect}=require(p.join(root,'pack-files.cjs'))
const M=require(p.join(root,'forge-manifest.cjs'))
const Zip=require('adm-zip')

const arg=k=>{const i=process.argv.indexOf('--'+k);return i>0?process.argv[i+1]:undefined}
const need=k=>{const v=arg(k);if(!v)throw Error('Falta --'+k);return v}
const sha256=b=>crypto.createHash('sha256').update(b).digest('hex')
const assetName=(sha,path)=>sha.slice(0,24)+p.extname(path).toLowerCase()

// Confere que o JAR compilado é o mod esperado, para Minecraft 1.21.1 / NeoForge, sem caminhos perigosos.
function checkBuiltJar(file,bytes,modId){
 const id=inspect('mods/'+p.basename(file),bytes)
 if(id!=='mod:'+modId)throw Error(`${p.basename(file)}: modId ${id}, esperado ${modId}`)
 const toml=new Zip(bytes).readAsText('META-INF/neoforge.mods.toml').replace(/#[^\r\n]*/g,'')
 if(!/modId\s*=\s*"minecraft"[^[]*versionRange\s*=\s*"\[1\.21\.1[\],]/.test(toml))throw Error(p.basename(file)+': não declara Minecraft 1.21.1')
 if(!/modId\s*=\s*"neoforge"/.test(toml))throw Error(p.basename(file)+': não declara NeoForge')
}
function pickJar(dir,modId){
 const libs=p.join(dir,'build','libs')
 const jars=(fs.existsSync(libs)?fs.readdirSync(libs):[]).filter(n=>n.endsWith('.jar')&&!/-(sources|javadoc|dev|slim|tests|plain)\.jar$/i.test(n))
 if(jars.length!==1)throw Error(`${dir}: esperado 1 JAR em build/libs, encontrados ${jars.length}`)
 const f=p.join(libs,jars[0]),b=fs.readFileSync(f)
 checkBuiltJar(f,b,modId)
 return {name:jars[0],bytes:b}
}
async function download(url,expect,offline){
 const local=offline&&p.join(offline,expect.sha)
 // --offline é um cache local por hash; o que não estiver nele é baixado (e conferido).
 if(local&&fs.existsSync(local)){const b=fs.readFileSync(local);if(sha256(b)===expect.sha)return b}
 for(let i=0;i<3;i++){
  try{
   const r=await fetch(url,{headers:{'User-Agent':'NymoraUnit-Forge'},redirect:'follow'})
   if(!r.ok)throw Error('HTTP '+r.status)
   const b=Buffer.from(await r.arrayBuffer())
   if(b.length!==expect.size||sha256(b)!==expect.sha)throw Error('hash diferente do pack.lock')
   return b
  }catch(e){if(i===2)throw Error(`Falha ao baixar ${url}: ${e.message}`)}
 }
}

// Lê a chave privada do secret mesmo se foi colada sem quebras de linha, sem as linhas BEGIN/END ou com espaços a mais.
function privateKey(raw){
 const s=String(raw||'').trim()
 if(!s)throw Error('Falta NYMORA_SIGNING_KEY')
 try{return crypto.createPrivateKey(s)}catch{}
 const b64=s.replace(/-----(BEGIN|END)[A-Z ]*-----/g,'').replace(/[^A-Za-z0-9+/=]/g,'')
 try{return crypto.createPrivateKey({key:Buffer.from(b64,'base64'),format:'der',type:'pkcs8'})}
 catch{throw Error('NYMORA_SIGNING_KEY inválida: cole o conteúdo inteiro de nymora-signing-key.pem')}
}

async function main(){
 const lock=JSON.parse(fs.readFileSync(need('lock'),'utf8'))
 const built=need('built'),pack=arg('pack'),channel=need('channel'),sha=need('sha'),repo=need('repo'),releases=need('releases'),tag=need('tag'),out=need('out'),offline=arg('offline')
 const notes=arg('notes')?JSON.parse(fs.readFileSync(arg('notes'),'utf8')):undefined
 if(!/^[\w.-]+$/.test(tag))throw Error('Tag inválida')
 const priv=privateKey(process.env.NYMORA_SIGNING_KEY)
 const assets=p.join(out,'assets');fs.rmSync(out,{recursive:true,force:true});fs.mkdirSync(assets,{recursive:true})
 const base=`https://github.com/${releases}/releases/download/${tag}/`
 const files=[],log=[]
 for(const e of lock.files){
  let entry
  if(e.origin==='build'){
   const jar=pickJar(p.join(built,e.project),e.modId)
   const s=sha256(jar.bytes),path='mods/'+jar.name
   fs.writeFileSync(p.join(assets,assetName(s,path)),jar.bytes)
   entry={path,size:jar.bytes.length,sha:s,url:base+assetName(s,path),origin:'build',modId:e.modId}
   log.push(`compilado  ${path}`)
  }else if(e.origin==='pack'){
   const src=pack&&p.join(pack,...e.path.split('/'))
   const b=src&&fs.existsSync(src)?fs.readFileSync(src):await download(e.url||'',e,offline)
   const s=sha256(b)
   fs.writeFileSync(p.join(assets,assetName(s,e.path)),b)
   entry={path:e.path,size:b.length,sha:s,url:base+assetName(s,e.path),origin:'pack'}
   log.push(`pacote     ${e.path}`)
  }else{
   if(!e.url)throw Error(`${e.path}: origem ${e.origin} sem url no pack.lock (publique o binário fixado antes)`)
   const b=await download(e.url,e,offline)
   if(e.modId&&inspect(e.path,b)!=='mod:'+e.modId)throw Error(e.path+': modId não confere')
   entry={path:e.path,size:e.size,sha:e.sha,url:e.url,origin:e.origin,modId:e.modId}
   log.push(`${e.origin.padEnd(10)} ${e.path}`)
  }
  files.push(entry)
 }
 const now=new Date()
 const manifest=M.sign({format:M.FORMAT,product:M.PRODUCT,channel,revision:Math.floor(now.getTime()/1000),
  version:now.toISOString().slice(0,10).replaceAll('-','.')+'-'+sha.slice(0,8),source:{repo,sha},created:now.toISOString(),tag,files,notes},priv)
 M.verify(manifest,crypto.createPublicKey(priv),{channel})
 fs.writeFileSync(p.join(out,'manifest.json'),JSON.stringify(manifest,null,1)+'\n')
 console.log(log.join('\n'))
 console.log(`\nManifesto ${manifest.version} (${channel}, revisão ${manifest.revision}): ${files.length} arquivos, ${fs.readdirSync(assets).length} para enviar, chave ${manifest.key}`)
}

// Promoção: assina o manifesto experimental como oficial, sem recompilar nem trocar arquivos.
async function promote(){
 const src=JSON.parse(fs.readFileSync(need('manifest'),'utf8')),out=need('out')
 const priv=privateKey(process.env.NYMORA_SIGNING_KEY)
 const official=M.promote(src,crypto.createPublicKey(priv),priv,{revision:Math.floor(Date.now()/1000)})
 fs.mkdirSync(out,{recursive:true})
 fs.writeFileSync(p.join(out,'manifest.json'),JSON.stringify(official,null,1)+'\n')
 console.log(`Promovido ${src.version} para oficial (revisão ${official.revision})`)
}

if(require.main===module)(process.argv.includes('--promote')?promote():main()).catch(e=>{console.error('FORGE: '+e.message);process.exit(1)})
module.exports={checkBuiltJar,assetName,privateKey}
