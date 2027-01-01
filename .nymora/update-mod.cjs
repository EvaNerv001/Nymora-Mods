const fs=require('node:fs'),p=require('node:path'),crypto=require('node:crypto')
const {spawn}=require('node:child_process')
const {safe}=require('./shared.cjs')
const Zip=require('adm-zip')
const sha=data=>crypto.createHash('sha256').update(data).digest('hex')
// Only the audited build scripts from this project may run. Use our own Gradle wrapper.
const scripts={
 'build.gradle':'911150e8a28496ff888dbf5718df7f8589ec92cf094a2f527e6b5936c701c6b0',
 'settings.gradle':'20baa095618be79399b5cf76c42826820404ff32f27e1056de8e19b924253f52',
 'gradle.properties':'549d6206ef7e210886ea2474693190ea06bde641ff9586a8fe21240c320574a5'
}
function current(root){
 const names=fs.readdirSync(safe(root,'mods')).filter(n=>/^etherealms_races-.*\.jar$/i.test(n))
 if(names.length!==1)throw Error('Mantenha um único JAR ativo do mod Raças.')
 const file=safe(root,'mods',names[0])
 return {file,hash:sha(fs.readFileSync(file))}
}
function verify(data){
 const jar=new Zip(data)
 const meta=jar.readAsText('META-INF/neoforge.mods.toml')
 if(!/^\s*modId\s*=\s*"etherealms_races"/m.test(meta)||!jar.getEntries().some(e=>e.entryName.startsWith('etherealms/races/')&&e.entryName.endsWith('.class')))throw Error('Escolha o JAR compilado de Raças Nymora para NeoForge.')
 for(const e of jar.getEntries())if(!e.isDirectory&&e.getData().length!==e.header.size)throw Error('JAR danificado.')
}
function replace(root,local,expected,data){
 verify(data)
 const digest=sha(data)
 const target=current(root)
 if(target.file!==expected.file||target.hash!==expected.hash)throw Error('Outra versão chegou durante a atualização. Confira os arquivos e tente novamente.')
 if(target.hash===digest)return 'Você já tem esta versão do mod.'
 const folder=safe(local,'.unit-history',crypto.randomUUID(),'mods')
 fs.mkdirSync(folder,{recursive:true})
 const backup=p.join(folder,p.basename(target.file))
 fs.copyFileSync(target.file,backup,fs.constants.COPYFILE_EXCL)
 const temp=target.file+'.'+crypto.randomUUID()+'.tmp'
 fs.writeFileSync(temp,data,{flag:'wx'})
 try{
 if(sha(fs.readFileSync(temp))!==digest||sha(fs.readFileSync(backup))!==expected.hash||current(root).hash!==expected.hash)throw Error('Conflito ao atualizar o JAR. Confira a pasta antes de repetir.')
 fs.renameSync(temp,target.file)
 }finally{if(fs.existsSync(temp))fs.unlinkSync(temp)}
 return 'Mod atualizado • '+digest.slice(0,10)
}
function snapshot(root,work){
 const state=crypto.createHash('sha256')
 function capture(parts){
 const source=safe(root,...parts)
 if(fs.statSync(source).isDirectory()){
 for(const f of fs.readdirSync(source).sort())capture([...parts,f])
 return
 }
 const data=fs.readFileSync(source)
 const expected=parts.length===2&&parts[0]==='Unificado'&&scripts[parts[1]]
 if(expected&&sha(data.toString().replaceAll('\r',''))!==expected)throw Error('A configuração Gradle mudou. Revise o projeto e use um JAR compilado manualmente.')
 state.update(JSON.stringify(parts)).update(sha(data))
 if(work){
 const file=p.join(work,...parts)
 fs.mkdirSync(p.dirname(file),{recursive:true})
 fs.writeFileSync(file,data,{flag:'wx'})
 }
 }
 for(const f of [...Object.keys(scripts),'src','modelos_bbmodel'])capture(['Unificado',f])
 const deps=fs.readdirSync(safe(root,'mods')).filter(f=>/^(photon|ldlib2)-.*\.jar$/i.test(f)).sort()
 if(deps.length!==2)throw Error('Confira Photon e LDLib2 em mods.')
 for(const f of deps)capture(['mods',f])
 return state.digest('hex')
}
async function build(i,root,local,log,completed=()=>{}){
 const original=current(root)
 const java=await require('./game.cjs').javaFor(i,local,null,true,log)
 const home=p.dirname(p.dirname(fs.realpathSync(java)))
 if(!fs.existsSync(p.join(home,'bin','javac.exe')))throw Error('Escolha um JDK 21 em Configuração.')
 const work=fs.mkdtempSync(p.join(require('os').tmpdir(),'unit-build-'))
 try{
 log('Copiando fontes do Unificado para compilação local…')
 const revision=snapshot(root,work)
 const cwd=p.join(work,'Unificado')
 const wrapper=p.join(require('./resources.cjs').resources(),'mdk','gradle','wrapper','gradle-wrapper.jar')
 const flags=['-cp',wrapper,'org.gradle.wrapper.GradleWrapperMain','--console=plain','--no-daemon','--no-configuration-cache']
 if(i.gradleOffline)flags.push('--offline')
 log('Compilando Raças com o JDK 21…')
 await new Promise((ok,fail)=>{
 const child=spawn(java,[...flags,'build'],{cwd,windowsHide:true,env:{...process.env,JAVA_HOME:home}})
 child.once('error',fail)
 for(const s of [child.stdout,child.stderr])s.on('data',buf=>log(buf.toString()))
 child.once('close',code=>code===0?ok():fail(Error('Compilação falhou. JAR anterior mantido. Veja o Console.')))
 })
 const built=fs.readFileSync(p.join(cwd,'build','libs',p.basename(original.file)))
 if(snapshot(root)!==revision)throw Error('Os fontes mudaram durante a compilação. Confira as alterações e compile novamente.')
 const message=replace(root,local,original,built)
 completed(built)
 return message
 }finally{
 fs.rmSync(work,{recursive:true,force:true,maxRetries:3})
 }
}
module.exports={build,current,replace,verify,snapshot}


