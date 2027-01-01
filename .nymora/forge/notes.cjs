// FORGE: monta a lista de novidades da versão (vai dentro do manifesto assinado e aparece no aviso do launcher).
// Fontes, nesta ordem: nota escrita por quem publicou; descrições de commits (menos os automáticos da sincronização);
// arquivos que mudaram desde a última versão publicada, agrupados por projeto.
//
// node forge/notes.cjs --repo <clone> --sha <commit> [--prev <commit publicado antes>] [--manual "linha 1; linha 2"] --out notes.json
const fs=require('node:fs'),p=require('node:path'),{execFileSync}=require('node:child_process')

const MAX_NOTES=20,MAX_LEN=160
const AUTO=/^(nexus:|recall:|merge |merge branch|merge remote|checkpoint)/i
const PROJECTS={Unificado:'Raças (Unificado)',Runas:'Runas',Eventos:'Eventos (Taberna)',Pack:'Configurações do pacote'}
const clean=s=>String(s).replace(/[\x00-\x1f\x7f]+/g,' ').replace(/\s+/g,' ').trim().slice(0,MAX_LEN)

function list(names,max=4){
 const u=[...new Set(names)]
 return u.slice(0,max).join(', ')+(u.length>max?` e mais ${u.length-max}`:'')
}

// Agrupa arquivos alterados por projeto: "Raças (Unificado): NagaDrive, NagaBody, GroundMotion e mais 3".
function fromFiles(paths){
 const by=new Map()
 for(const f of paths){
  const top=f.split('/')[0]
  if(!PROJECTS[top])continue
  if(/(^|\/)(build|run|\.gradle)\//.test(f))continue
  const name=p.basename(f).replace(/\.[^.]+$/,'')
  if(!by.has(top))by.set(top,{code:[],art:[],other:[]})
  const g=by.get(top)
  if(/\.java$/i.test(f))g.code.push(name)
  else if(/\.(png|bbmodel|geo\.json|animation\.json|ogg)$/i.test(f)||/\/(textures|models|animations|sounds)\//.test(f))g.art.push(name)
  else g.other.push(name)
 }
 const out=[]
 for(const [top,g] of by){
  const parts=[]
  if(g.code.length)parts.push('código: '+list(g.code))
  if(g.art.length)parts.push('modelos e texturas: '+list(g.art,3))
  if(!g.code.length&&!g.art.length&&g.other.length)parts.push('ajustes: '+list(g.other,3))
  out.push(clean(`${PROJECTS[top]} — ${parts.join('; ')}`))
 }
 return out
}

function build({repo,sha,prev,manual}){
 const git=args=>execFileSync('git',['-C',repo,...args],{encoding:'utf8',maxBuffer:64*1024*1024})
 const notes=[]
 for(const l of String(manual||'').split(/[;\n]/))if(clean(l))notes.push(clean(l))
 let range=null
 if(prev&&/^[0-9a-f]{40}$/.test(prev)&&prev!==sha){
  try{git(['merge-base','--is-ancestor',prev,sha]);range=`${prev}..${sha}`}catch{}
 }
 if(!range){
  if(!notes.length)notes.push('Primeira versão publicada pelo launcher.')
  return notes.slice(0,MAX_NOTES)
 }
 const subjects=git(['log','--no-merges','--format=%s',range]).split('\n').map(clean).filter(s=>s&&!AUTO.test(s))
 for(const s of [...new Set(subjects)].reverse())if(!notes.includes(s))notes.push(s)
 const files=git(['diff','--name-only',range]).split('\n').filter(Boolean)
 notes.push(...fromFiles(files))
 if(notes.length===0)notes.push('Ajustes internos, sem mudança visível.')
 return notes.slice(0,MAX_NOTES)
}

if(require.main===module){
 const arg=k=>{const i=process.argv.indexOf('--'+k);return i>0?process.argv[i+1]:undefined}
 const notes=build({repo:arg('repo')||'.',sha:arg('sha'),prev:arg('prev'),manual:arg('manual')||process.env.NYMORA_NOTES})
 fs.writeFileSync(arg('out')||'notes.json',JSON.stringify(notes,null,1)+'\n')
 console.log('Novidades:\n - '+notes.join('\n - '))
}
module.exports={build,fromFiles,MAX_NOTES,MAX_LEN}
