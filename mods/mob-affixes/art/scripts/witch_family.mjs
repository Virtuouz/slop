// The witch's six looks. A shaman from Leather to Diamond (witch_shaman.mjs), carried by the spirits at Netherite (witch_bosses.mjs), the Mother
// of Plagues at Nether Star (witch_chimera.mjs). Every look keeps today's bone names, so that today's animations fit.
import fs from'node:fs';
import{Model}from'./kit.mjs';
import*as bosses from'./witch_bosses.mjs';
import*as shaman from'./witch_shaman.mjs';
import{write}from'./witch_lib.mjs';

// ---- today's model, taken from its own script so that it can't drift
const src=fs.readFileSync('hexmother.mjs','utf8');fs.mkdirSync('out',{recursive:true});
fs.writeFileSync('out/witch_base.mjs',src.slice(0,src.indexOf('for(const[k,ts]of')).replace(/from'\.\//g,"from'../").replace(/console\.log\(.*/g,'')+'export default m;\n');
const today=await import('./out/witch_base.mjs').then(q=>q.default);
/** A copy of today's model with its sides named as the game names them, drawn k times as large. */
function base(id,k=1){const m=new Model(id,256,256,51),flip=n=>n&&n.replace(/left|right/g,s=>s=='left'?'right':'left'),v=a=>a.map(q=>q*k);
 for(const b of today.bones){m.bone(flip(b.name),flip(b.parent),v(b.pivot),[...b.rotation]);
  for(const c of b.cubes){const size=c.size.map(q=>Math.max(1,Math.round(q*k))),mid=c.from.map((q,i)=>(q+c.size[i]/2)*k);
   m.bones.at(-1).cubes.push({...c,size,from:mid.map((q,i)=>q-size[i]/2),pivot:v(c.pivot),inflate:c.inflate*k,name:flip(c.name)})}}
 m.anims=Object.fromEntries(Object.entries(today.anims).map(([n,A])=>[n,{...A,keys:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[flip(b),ch.p?{...ch,p:ch.p.map(([t,p])=>[t,v(p)])}:ch]))}]));
 return m}
const get=(m,n)=>m.bones.find(b=>b.name==n);

// ---- Leather to Diamond: the shaman (witch_shaman.mjs), driven by today's animations
const ANIMS=base('witch_anims').anims;
export const gold=()=>shaman.gold(ANIMS),iron_hag=()=>shaman.iron(ANIMS),diamond=()=>shaman.diamond(ANIMS),leather=()=>shaman.leather(ANIMS);

// ---- Netherite and Nether Star: the spirits come through her (witch_bosses.mjs)
export const netherite=()=>bosses.carried(ANIMS),netherStar=()=>bosses.mother(ANIMS);

export const LOOKS=[['LEATHER',leather],['GOLD',gold],['IRON',iron_hag],['DIAMOND',diamond],['NETHERITE',netherite],['NETHER STAR',netherStar]];
// Leather to Diamond are written by witch_tiers.mjs, with their own animations
if(process.argv[1].endsWith('witch_family.mjs'))for(const[n,f]of LOOKS){const m=f();if(n.startsWith('NETHER'))write(m);
 const miss=today.bones.map(b=>b.name.replace(/left|right/g,s=>s=='left'?'right':'left')).filter(n=>!m.bones.some(b=>b.name==n));
 const added=m.bones.filter(b=>!today.bones.some(t=>t.name.replace(/left|right/g,s=>s=='left'?'right':'left')==b.name)).map(b=>b.name);
 const wrong=today.bones.filter(b=>{const f=s=>s&&s.replace(/left|right/g,q=>q=='left'?'right':'left'),x=get(m,f(b.name));return x&&x.parent!=f(b.parent)}).map(b=>b.name);
 console.log('  boxes',m.bones.flatMap(b=>b.cubes).length,'missing',miss.join(' ')||'none','| other parent',wrong.join(' ')||'none','| added',added.join(' ')||'none')}
