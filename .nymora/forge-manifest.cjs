// Manifesto v3 do pacote oficial: lista assinada (Ed25519) de todos os arquivos que o jogador recebe.
// Usado pelo FORGE (GitHub Actions, para assinar) e pelo PULSE (launcher, para verificar).
const crypto=require('node:crypto')

const FORMAT=3
const PRODUCT='nymora-unificado/1.21.1/neoforge-21.1.266'
const CHANNELS=['experimental','official']
// Só estes hosts podem servir arquivos do pacote.
const HOSTS=['github.com','cdn.modrinth.com']

// Caminhos permitidos no pacote do jogador. Nunca saves/, nunca fora da instância.
const RULES=[[/^mods\/[^/]+\.jar$/i],[/^(shaderpacks|resourcepacks)\/[^/]+\.(zip|txt)$/i],[/^config\/(?:[^/]+\/){0,3}[^/]+\.(properties|txt|json|json5|toml|cfg|snbt)$/i]]
const MAX_FILE=256*1024*1024,MAX_TOTAL=4*1024**3
function validPath(path){
 if(typeof path!=='string'||path.length>240||!RULES.some(([r])=>r.test(path)))throw Error('Caminho não permitido: '+path)
 for(const part of path.split('/'))if(!part||part.length>180||/^[. ]|[. ]$|[\\:*?"<>|\x00-\x1f]|^(con|prn|aux|nul|com\d|lpt\d)(\.|$)/i.test(part)||/conflicted copy|cópia em conflito/i.test(part))throw Error('Nome inválido: '+path)
 return path
}
function validate(files){
 if(!Array.isArray(files)||!files.length||files.length>2048)throw Error('Lista de arquivos inválida')
 let total=0;const seen=new Set()
 for(const f of files){
  validPath(f.path)
  if(!Number.isSafeInteger(f.size)||f.size<=0||f.size>MAX_FILE||!/^[0-9a-f]{64}$/.test(f.sha)||seen.has(f.path.toLowerCase()))throw Error('Entrada inválida ou duplicada: '+f.path)
  seen.add(f.path.toLowerCase());total+=f.size
 }
 if(total>MAX_TOTAL||!files.some(f=>f.path.startsWith('mods/')))throw Error('Pacote sem mods ou acima de 4 GB')
 return files
}

// JSON canônico: chaves ordenadas, sem espaços; a assinatura cobre tudo menos o campo sig.
function canonical(v){
 if(Array.isArray(v))return '['+v.map(canonical).join(',')+']'
 if(v&&typeof v==='object')return '{'+Object.keys(v).filter(k=>v[k]!==undefined).sort().map(k=>JSON.stringify(k)+':'+canonical(v[k])).join(',')+'}'
 return JSON.stringify(v)
}
const body=m=>{const {sig,...rest}=m;return rest}
const keyId=pub=>crypto.createHash('sha256').update(pub.export({type:'spki',format:'der'})).digest('hex').slice(0,16)

function check(m){
 const fail=msg=>{throw Error('Manifesto inválido: '+msg)}
 if(!m||typeof m!=='object')fail('vazio')
 if(m.format!==FORMAT)fail('formato')
 if(m.product!==PRODUCT)fail('produto')
 if(!CHANNELS.includes(m.channel))fail('canal')
 if(!Number.isSafeInteger(m.revision)||m.revision<1)fail('revisão')
 if(typeof m.version!=='string'||!/^[\w.+-]{1,64}$/.test(m.version))fail('versão')
 if(!m.source||!/^[\w.-]+\/[\w.-]+$/.test(m.source.repo||'')||!/^[0-9a-f]{40}$/.test(m.source.sha||''))fail('origem')
 if(typeof m.created!=='string'||Number.isNaN(Date.parse(m.created)))fail('data')
 validate(m.files)
 if(m.notes!==undefined&&(!Array.isArray(m.notes)||m.notes.length>20||m.notes.some(n=>typeof n!=='string'||!n||n.length>160||/[\x00-\x1f\x7f]/.test(n))))fail('novidades')
 const ids=new Set()
 for(const f of m.files){
  let u
  try{u=new URL(f.url)}catch{fail('url '+f.path)}
  if(u.protocol!=='https:'||!HOSTS.includes(u.hostname)||u.username||u.password)fail('host não permitido '+f.path)
  if(!['build','modrinth','pinned','pack'].includes(f.origin))fail('origem do arquivo '+f.path)
  if(f.modId!==undefined){
   if(!/^[a-z][a-z0-9_]{1,63}$/.test(f.modId))fail('modId '+f.path)
   if(ids.has(f.modId))fail('mod duplicado '+f.modId)
   ids.add(f.modId)
  }
 }
 return m
}

function sign(m,privateKey){
 check(m)
 const pub=crypto.createPublicKey(privateKey)
 const out={...body(m),key:keyId(pub)}
 return {...out,sig:crypto.sign(null,Buffer.from(canonical(out)),privateKey).toString('base64')}
}

// Verifica assinatura, estrutura e proteção contra downgrade.
function verify(m,publicKey,{channel,minRevision=0}={}){
 if(typeof m?.sig!=='string')throw Error('Manifesto sem assinatura')
 const key=typeof publicKey==='string'?crypto.createPublicKey(publicKey):publicKey
 if(key.asymmetricKeyType!=='ed25519')throw Error('Chave pública inválida')
 if(m.key!==keyId(key))throw Error('Manifesto assinado por outra chave')
 if(!crypto.verify(null,Buffer.from(canonical(body(m))),key,Buffer.from(m.sig,'base64')))throw Error('Assinatura do manifesto inválida')
 check(m)
 if(channel&&m.channel!==channel)throw Error('Manifesto de outro canal')
 if(m.revision<minRevision)throw Error('Versão mais antiga que a instalada (bloqueado)')
 return m
}

// Promoção experimental => oficial: mesmos arquivos e hashes, só muda canal (e revisão), sem recompilar.
function promote(m,publicKey,privateKey,{revision}={}){
 verify(m,publicKey,{channel:'experimental'})
 return sign({...body(m),key:undefined,channel:'official',revision:revision||m.revision,promotedFrom:m.version},privateKey)
}

module.exports={validPath,validate,FORMAT,PRODUCT,CHANNELS,HOSTS,canonical,check,sign,verify,promote,keyId}
