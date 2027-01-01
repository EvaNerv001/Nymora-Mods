const fs=require('fs'),p=require('path'),crypto=require('crypto'),Zip=require('adm-zip')
const {hash}=require('./release-format.cjs'),{safe}=require('./shared.cjs')
const MAX=256*1024*1024,types={mods:'.jar',shaderpacks:'.zip',resourcepacks:'.zip'}
function valid(file){
 const [dir,name,...more]=file.split('/')
 if(!Object.hasOwn(types,dir)||!name||more.length||name.length>180||/^[. ]|[\\:*?"<>|\x00-\x1f]|^(con|prn|aux|nul|com\d|lpt\d)\./i.test(name)||!name.toLowerCase().endsWith(types[dir])||/conflicted copy|cópia em conflito/i.test(name))throw Error('Nome inválido no pacote: '+file)
 return [dir,name]
}
function inspect(file,bytes){
 const [dir,name]=valid(file)
 if(!bytes.length||bytes.length>MAX)throw Error('Tamanho inválido: '+name)
 const z=new Zip(bytes),entries=z.getEntries()
 if(!entries.length||entries.length>100000||entries.some(e=>/^(?:\/|[a-z]:)|(?:^|\/)\.\.(?:\/|$)/i.test(e.entryName.replaceAll('\\','/'))))throw Error('Arquivo inválido: '+name)
 if(dir!=='mods')return file.toLowerCase()
 if(!entries.some(e=>/\.(class|jar)$|mods\.toml$|fabric\.mod\.json$/i.test(e.entryName)))throw Error('JAR sem conteúdo de mod: '+name)
 const meta=key=>{const e=z.getEntry(key);if(!e)return '';if(e.header.size>1048576)throw Error('Metadados inválidos');return z.readAsText(e)}
 let id=(meta('META-INF/neoforge.mods.toml')||meta('META-INF/mods.toml')).match(/^\s*modId\s*=\s*["']([\w.-]+)["']/m)?.[1]
 if(!id&&meta('fabric.mod.json'))id=JSON.parse(meta('fabric.mod.json')).id
 return id?'mod:'+id:'jar:'+name.toLowerCase().replace(/[-_]\d.*\.jar$/,'.jar')
}
function validate(files){
 if(!Array.isArray(files)||!files.length||files.length>2048)throw Error('Lista de arquivos inválida')
 let size=0;const seen=new Set()
 for(const f of files){
 valid(f.path)
 if(!Number.isSafeInteger(f.size)||f.size<=0||f.size>MAX||!/^[0-9a-f]{64}$/.test(f.sha)||seen.has(f.path.toLowerCase()))throw Error('Entrada inválida ou duplicada')
 seen.add(f.path.toLowerCase());size+=f.size
 }
 if(size>4*1024**3||!files.some(f=>f.path.startsWith('mods/')))throw Error('Pacote sem mods ou acima de 4 GB')
 return files
}
function scan(root){
 const files=[],ids=new Map()
 for(const [dir,ext] of Object.entries(types)){
 for(const name of fs.readdirSync(safe(root,dir)).sort()){
 if(!name.toLowerCase().endsWith(ext))continue
 const path=dir+'/'+name,src=safe(root,dir,name)
 if(!fs.statSync(src).isFile()||fs.statSync(src).size>MAX)throw Error('Confira '+name)
 const bytes=fs.readFileSync(src),id=inspect(path,bytes)
 if(ids.has(id))throw Error('Duas versões: '+ids.get(id)+' e '+name+'. Desative uma antes de publicar.')
 ids.set(id,name);files.push({path,size:bytes.length,sha:hash(bytes)})
 }}
 return validate(files)
}
function replace(root,dir,source,old,backup,expected){
 let name=p.basename(source)
 const key=dir+'/'+name
 valid(key)
 if(fs.statSync(source).size>MAX)throw Error('Limite por arquivo: 256 MB')
 const bytes=fs.readFileSync(source),id=inspect(key,bytes)
 if(expected&&hash(bytes)!==expected)throw Error('JAR alterado durante a revisão.')
 const matches=fs.readdirSync(safe(root,dir)).filter(n=>n.toLowerCase().endsWith(types[dir])&&(n.toLowerCase()===name.toLowerCase()||dir==='mods'&&inspect(dir+'/'+n,fs.readFileSync(safe(root,dir,n)))===id))
 if(!old&&matches.length===1)old=matches[0]
 if(matches.some(n=>n!==old))throw Error('Outra versão já existe. Revise a pasta.')
 if(old){
 valid(dir+'/'+old)
 if(dir==='mods'&&/^(nymora-runas-|etherealms_races-)/i.test(old)){
 if(inspect(dir+'/'+old,fs.readFileSync(safe(root,dir,old)))!==id)throw Error('Escolha outra versão do mesmo mod obrigatório.')
 const prefix=old.match(/^(nymora-runas-|etherealms_races-)/i)[0]
 if(!name.startsWith(prefix))name=old
 }
 }
 const dest=safe(root,dir,name),prev=old&&safe(root,dir,old)
 if(prev&&hash(fs.readFileSync(prev))===hash(bytes)&&name===old)return
 const temp=dest+'.'+crypto.randomUUID()+'.tmp'
 fs.writeFileSync(temp,bytes,{flag:'wx'})
 if(prev){
 const out=p.join(backup,crypto.randomUUID())
 fs.mkdirSync(out,{recursive:true});fs.copyFileSync(prev,p.join(out,old))
 }
 if(prev&&prev!==dest)fs.renameSync(prev,temp+'.prior')
 try{fs.renameSync(temp,dest)}catch(e){if(prev&&prev!==dest)fs.renameSync(temp+'.prior',prev);throw e}
 if(prev&&prev!==dest)fs.unlinkSync(temp+'.prior')
}
// Only manage the three pack categories. Retain displaced files until manually cleaned.
async function apply(root,files,get,ready,keepDisabled=false){
 validate(files)
 const batch=crypto.randomUUID(),stage=safe(root,'.pack-stage',batch),backup=safe(root,'.pack-backup',batch)
 const wanted=new Set(files.map(f=>f.path)),moves=[],done=[]
 const local=new Map()
 for(const [dir,ext] of Object.entries(types)){
 const base=safe(root,dir);fs.mkdirSync(base,{recursive:true})
 for(const name of fs.readdirSync(base)){
 if(!name.toLowerCase().endsWith(ext)&&!(!keepDisabled&&dir==='mods'&&/\.jar\.disabled$/i.test(name)))continue
 const file=dir+'/'+name,src=safe(root,dir,name)
 if(!fs.statSync(src).isFile())throw Error('Confira '+file)
 local.set(file,src)
 if(!wanted.has(file))moves.push({file,src})
 }}
 try{
 const ids=new Set()
 for(const f of files){
 const src=local.get(f.path)
 let bytes=src&&fs.readFileSync(src)
 const changed=!bytes||hash(bytes)!==f.sha
 if(changed)bytes=await get(f.sha,f.size)
 if(bytes.length!==f.size||hash(bytes)!==f.sha)throw Error('Download inválido: '+f.path)
 const id=inspect(f.path,bytes)
 if(ids.has(id))throw Error('Mod duplicado: '+id)
 ids.add(id)
 if(!changed)continue
 const staged=p.join(stage,f.path)
 fs.mkdirSync(p.dirname(staged),{recursive:true});fs.writeFileSync(staged,bytes)
 moves.push({file:f.path,src,staged})
 }
 if(!ready())throw Error('Aplicação adiada')
 for(const move of moves){
 const dest=safe(root,...move.file.split('/')),prior=p.join(backup,move.file)
 if(move.src){fs.mkdirSync(p.dirname(prior),{recursive:true});fs.renameSync(dest,prior)}
 done.push({dest,prior,move})
 if(move.staged)fs.renameSync(move.staged,dest)
 }
 return moves.length
 }catch(e){
 for(const {dest,prior,move} of done.reverse()){
 if(move.staged&&fs.existsSync(dest))fs.renameSync(dest,move.staged)
 if(move.src)fs.renameSync(prior,dest)
 }
 throw e
 }finally{fs.rmSync(stage,{recursive:true,force:true})}
}
module.exports={scan,inspect,apply,replace,validate,valid,types,MAX}

