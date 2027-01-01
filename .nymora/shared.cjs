const fs=require('node:fs'),p=require('node:path'),crypto=require('node:crypto')
const folders=['mods','shaderpacks','resourcepacks']
const hash=buf=>crypto.createHash('sha256').update(buf).digest('hex')
const name='Nymora Unificado'
function safe(root,...parts){
 let file=root
 for(const part of parts){
 if(!part||/[\\/:*?"<>|]/.test(part)||/[. ]$/.test(part))throw Error('Nome de arquivo inválido')
 file=p.join(file,part)
 if(fs.existsSync(file)&&fs.lstatSync(file).isSymbolicLink())throw Error('Link bloqueado na pasta comum')
 }
 return file
}
function check(root){
 const meta=JSON.parse(fs.readFileSync(safe(root,'unit01.json'),'utf8'))
 if(meta.project!==name||meta.format!==1||meta.neo!=='21.1.266'||meta.mc!=='1.21.1')throw Error('Selecione a pasta Nymora Unificado que contém unit01.json')
 for(const f of [...folders,'Runas','Unificado'])if(!fs.statSync(safe(root,f)).isDirectory())throw Error('Aguarde o download de '+f)
}
function scan(root){
 check(root)
 const out={}
 function visit(parts,re){
 const dir=safe(root,...parts)
 for(const item of fs.readdirSync(dir,{withFileTypes:true})){
 const file=safe(dir,item.name)
 if(item.isDirectory()&&parts[0]==='config'){visit([...parts,item.name],re);continue}
 if(!item.isFile()||!re.test(item.name))continue
 if(/conflicted copy|cópia em conflito/i.test(item.name))throw Error('Resolva o conflito no OneDrive: '+item.name)
 const st=fs.statSync(file)
 out[[...parts,item.name].join('/')]=[st.size,st.mtimeMs]
 }
 }
 for(const f of folders)visit([f],f==='mods'?/\.jar(?:\.disabled)?$/i:/\.zip(?:\.txt)?$/i)
 visit(['config','nymora_runas'],/\.(txt|json|toml|png)$/i)
 const iris=fs.statSync(safe(root,'config','iris.properties'))
 out['config/iris.properties']=[iris.size,iris.mtimeMs]
 for(const prefix of ['etherealms_races-','nymora-runas-']){
 const matches=Object.keys(out).filter(x=>x.startsWith('mods/'+prefix)&&x.endsWith('.jar'))
 if(matches.length!==1)throw Error('Mantenha uma versão ativa de '+prefix+' na pasta compartilhada.')
 }
 return out
}
function mirror(root,dir,force=false){
 const inventory=scan(root),index=p.join(dir,'.unit-index.json')
 const prev=fs.existsSync(index)?JSON.parse(fs.readFileSync(index,'utf8')):{}
 const next={},pending=[],done=[]
 const batch=crypto.randomUUID()
 const tmp=p.join(dir,'.unit-stage',batch)
 const backup=p.join(dir,'.unit-history',batch)
 const changes=new Set([...Object.keys(inventory),...Object.keys(prev)])
 for(const key of changes){
 const parts=key.split('/'),dest=safe(dir,...parts),stat=inventory[key],old=prev[key]
 const current=fs.existsSync(dest)?fs.statSync(dest):null
 if(stat&&old&&current&&!force&&stat[0]===old.size&&stat[1]===old.time&&current.mtimeMs===old.local){next[key]=old;continue}
 let staged
 if(stat){
 const file=safe(root,...parts)
 const data=fs.readFileSync(file),digest=hash(data)
 if(data.length!==stat[0]||fs.statSync(file).mtimeMs!==stat[1])throw Error('Arquivo em atualização. Aguarde alguns segundos.')
 next[key]={size:stat[0],time:stat[1],hash:digest,local:current?.mtimeMs}
 if(current&&hash(fs.readFileSync(dest))===digest)continue
 if(/\.(jar|zip)$/i.test(key)&&!new(require('adm-zip'))(data).getEntries().length)throw Error('Pacote incompleto: '+key)
 staged=p.join(tmp,...parts)
 fs.mkdirSync(p.dirname(staged),{recursive:true})
 fs.writeFileSync(staged,data,{flag:'wx'})
 }
 if(current||staged)pending.push({key,dest,staged,prior:current?p.join(backup,...parts):null})
 }
 try{
 for(const item of pending){
 const {key,dest,prior,staged}=item
 fs.mkdirSync(p.dirname(dest),{recursive:true})
 if(prior){fs.mkdirSync(p.dirname(prior),{recursive:true});fs.renameSync(dest,prior)}
 done.push(item)
 if(staged){fs.renameSync(staged,dest);next[key].local=fs.statSync(dest).mtimeMs}
 }
 const json=JSON.stringify(next)
 if(json!==JSON.stringify(prev)){fs.writeFileSync(index+'.tmp',json);fs.renameSync(index+'.tmp',index)}
 }catch(e){
 for(const {dest,prior,staged} of done.reverse()){
 if(staged&&fs.existsSync(dest))fs.renameSync(dest,staged)
 if(prior)fs.renameSync(prior,dest)
 }
 throw e
 }
 return pending.length
}
function store(l){
 l.db.exec('CREATE TABLE IF NOT EXISTS unified(slot INTEGER PRIMARY KEY CHECK(slot=1),id TEXT,root TEXT)')
 function get(){return l.db.prepare('SELECT id,root FROM unified WHERE slot=1').get()}
 function bind(root){
 check(root)
 const prior=get()
 if(prior&&p.resolve(prior.root)!==p.resolve(root))throw Error('Desvincule a pasta anterior antes de trocar.')
 if(prior)return prior.id
 const id=l.save({name,mode:'MDK',compat:true,max:Math.min(6144,require('./local.cjs').memory),devName:'NymoraDev'})
 try{mirror(root,l.path(id),true)
 l.db.prepare('INSERT INTO unified VALUES(1,?,?)').run(id,root)
 return id
 }catch(err){l.db.prepare('DELETE FROM instances WHERE id=?').run(id);throw err}
 }
 return {get,bind,unbind:()=>l.db.exec('DELETE FROM unified')}
}
module.exports={store,mirror,safe,folders,scan,check,name}
