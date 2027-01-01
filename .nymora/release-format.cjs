const crypto=require('node:crypto')
const Zip=require('adm-zip')
const MAX=64*1024*1024
const PRODUCT='nymora/etherealms_races/1.21.1/neoforge-21.1.266/stable'
const hash=data=>crypto.createHash('sha256').update(data).digest('hex')
function validateJar(bytes){
 if(!bytes.length||bytes.length>MAX)throw Error('Tamanho do Unificado inválido')
 const jar=new Zip(bytes),entries=jar.getEntries()
 if(entries.length>25000||entries.reduce((total,e)=>total+e.header.size,0)>256*1024*1024)throw Error('JAR acima do limite')
 const meta=jar.readAsText('META-INF/neoforge.mods.toml')
 if(!/modId\s*=\s*"minecraft"[^[]*versionRange\s*=\s*"\[1\.21\.1\]"/.test(meta.replace(/#[^\r\n]*/g,'')))throw Error('O JAR precisa declarar Minecraft 1.21.1')
 if(!/modId\s*=\s*"neoforge"[^[]*versionRange\s*=\s*"\[21\.1\.266,\)"/.test(meta.replace(/#[^\r\n]*/g,'')))throw Error('O JAR precisa declarar NeoForge 21.1.266')
 if(!entries.some(e=>e.entryName.startsWith('etherealms/races/')&&e.entryName.endsWith('.class')&&e.getData().subarray(0,4).toString('hex')==='cafebabe'))throw Error('Classes de Raças ausentes')
 require('./update-mod.cjs').verify(bytes)
}
function canonical(m){
 return Buffer.from(JSON.stringify([m.product,m.revision,m.sha256,m.bytes]))
}
function signed(revision,bytes,key){
 const m={product:PRODUCT,revision,sha256:hash(bytes),bytes:bytes.length}
 return {...m,signature:crypto.sign(null,canonical(m),key).toString('base64')}
}
function verifyManifest(m,key){
 if(!m||m.product!==PRODUCT||!Number.isSafeInteger(m.revision)||m.revision<1||
 !Number.isSafeInteger(m.bytes)||m.bytes<1||m.bytes>MAX||typeof m.sha256!=='string'||
 !/^[0-9a-f]{64}$/.test(m.sha256)||typeof m.signature!=='string'||key.asymmetricKeyType!=='ed25519'||
 !crypto.verify(null,canonical(m),key,Buffer.from(m.signature,'base64')))throw Error('Manifesto ou assinatura inválida')
 return m
}
async function readLimited(stream,max){
 const chunks=[]
 let size=0
 for await(const chunk of stream){
 size+=chunk.length
 if(size>max)throw Error('Transferência acima do limite')
 chunks.push(chunk)
 }
 return Buffer.concat(chunks,size)
}
module.exports={MAX,PRODUCT,hash,validateJar,signed,verifyManifest,readLimited}
