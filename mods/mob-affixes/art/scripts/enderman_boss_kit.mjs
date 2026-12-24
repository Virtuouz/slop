// What the two enderman bosses have over the smaller tiers: pale fingers that reach out of them, strands that hang,
// the warnings, the faint edge that keeps their outline at night, and the files the game reads.
import fs from'node:fs';import{png,rng}from'./lib.mjs';
import{strut,chain,pale,bonem,lining}from'./enderman_parts.mjs';

/** A small pale hand that has come out of somewhere it can't be: fingers [root, knuckle, tip] each. */
export function fingers(m,bone,list,name){list.forEach(([a,b,c],i)=>{const mat=pale(i%2?.58:.78,.34);chain(m,bone,[a,b],[2],mat,name+i,[2],.6);chain(m,bone,[b,c],[1],mat,name+'_tip'+i,[1],.6)})}
/** Wet strands that hang from a point, each in two pieces that don't quite line up. */
export function strands(m,bone,list){list.forEach(([x,y,z,len,dx=1,dz=0],i)=>{const k=[x+dx*.6,y-len*.55,z+dz];strut(m,bone,[x,y,z],k,1,1,lining,'strand_hang_'+i,.6);strut(m,bone,k,[x+dx*.2,y-len,z+dz*1.6],1,1,i%3?lining:bonem,'strand_end_'+i,.3)})}

// ---- warnings: shards that grow out of the spine and ribs. A dark edge round a bright core, and solid or empty.
const DARK=[34,10,66],MID=[132,76,224],CORE=[240,224,255];
const spike=(f,w,h)=>(x,y)=>{if(f=='up'||f=='down')return[...MID,1];if(w>2&&(x==0||x==w-1))return[...DARK,.3];return[...(w>3&&(x==1||x==w-2)?MID:CORE),1]};
/**
 * Each spike: [root on the body, direction, length, width], on the right; the left gets its own, a little lower and
 * longer, unless the spike is on the middle line. It grows in three stages: warn_1 a stub at the root, warn_2 as much
 * again, warn_3 the tip.
 */
export function warnings(m,parent,spikes){
 for(const b of['warn_1','warn_2','warn_3'])m.bone(b,parent,[0,0,0]);
 spikes.flatMap(([p,d,len,w])=>p[0]==0?[[p,d,len,w]]:[[p,d,len,w],[[-p[0],p[1]-2,p[2]+1],[-d[0],d[1],d[2]],len+3,w]]).forEach(([p,d,len,w],i)=>{
  const L=Math.hypot(...d),on=t=>p.map((v,k)=>v+d[k]/L*len*t);
  [[-.06,.34,w],[.32,.64,Math.max(3,w-2)],[.62,.84,2],[.82,1,1]].forEach(([a,b,wide],j)=>strut(m,'warn_'+Math.min(3,j+1),on(a),on(b),wide,wide,spike,'shard_'+i+'_'+j,.4))})}
/** Claws that catch light before a blow: a thin skin of light over each one. */
export function clawLight(m,n){const b='warn_claws_'+n,hand=m.bones.find(q=>q.name=='hand_'+n);m.bone(b,'hand_'+n,hand.pivot);
 for(const c of hand.cubes.filter(c=>/^(claw|thumb)_.*_1$/.test(c.name)))m.cube(b,c.from,c.size,glint,{name:b,pivot:c.pivot,rot:c.rotation,inflate:c.inflate+.3})}
const glint=()=>(x,y)=>[...CORE,1];
/** The star it swallowed: a small steady light that is always there, and longer rays with each warning. */
export function heart(m,parent,[x,y,z]){const pale=(f,w,h)=>(i,j)=>[255,246,222,1],soft=(f,w,h)=>(i,j)=>{const t=Math.abs(w>h?(i+.5)/w*2-1:(j+.5)/h*2-1);return t<.5?[255,244,218,1]:[216,196,255,1]};
 const rays=(bone,len,dz,turn=0)=>{for(const[W,H]of[[len,1],[1,len]])m.cube(bone,[x-W/2,y-H/2,z-dz],[W,H,1],soft,{name:'ray',rot:[0,0,turn],pivot:[x,y,z]})};
 for(const b of['heart_1','heart_2','heart_3'])m.bone(b,parent,[x,y,z]);
 m.bone('heart',parent,[x,y,z]).cube('heart',[x-1.5,y-1.5,z-.5],[3,3,1],pale,{name:'heart'});rays('heart',5,.4);
 for(const[b,len,turn,dz]of[['heart_1',11,0,.6],['heart_2',17,45,.8],['heart_3',29,0,1]]){rays(b,len,dz,turn);if(b=='heart_3')rays(b,21,dz+.2,45)}}

// ---- finishing
/** A glow pixel is fully there or not at all: GeckoLib cuts it out of the texture as the mask says. */
export function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<128)g.fill(0,i,i+4);else g[i+3]=255}
/** A dim cold line along the upper edges of whatever nothing else lies over, so that back and head can be told from
 * a night sky. color: what stays lit. cover: the share of the edge. skip(bone) leaves bones out. */
export function edge(m,color,cover,seed,skip=()=>false){m.pose=null;const r=rng(seed),Q=m.quads().filter(q=>!skip(q.b)),top=new Map();
 const lerp=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),on=(q,u,v)=>lerp(lerp(q.p[0],q.p[1],u),lerp(q.p[3],q.p[2],u),v),cell=p=>Math.floor(p[0]/2)+','+Math.floor(p[2]/2);
 for(const q of Q){if(q.n[1]<.3)continue;const[,,w,h]=q.uv;for(let i=0;i<=w;i++)for(let j=0;j<=h;j++){const p=on(q,i/w,j/h),k=cell(p);if(!(top.get(k)>=p[1]))top.set(k,p[1])}}
 for(const q of Q){const[tx,ty,w,h]=q.uv;if(w<2||h<2||Math.abs(q.n[1])>.75)continue;
  // the edge of this face that is highest in the world
  const edges=[[w,i=>[i,0],i=>[(i+.5)/w,0]],[h,i=>[w-1,i],i=>[1,(i+.5)/h]],[w,i=>[i,h-1],i=>[(i+.5)/w,1]],[h,i=>[0,i],i=>[0,(i+.5)/h]]];
  const height=([n,,at])=>on(q,...at(0))[1]+on(q,...at(n-1))[1],[n,px,at]=edges.reduce((a,b)=>height(b)>height(a)+.01?b:a);let lit=r()<cover;
  for(let i=0;i<n;i++){if(r()<.25)lit=r()<cover;const p=on(q,...at(i));if(!lit||p[1]<(top.get(cell(p))??-1e9)-3)continue;
   const[x,y]=px(i),k=((ty+y)*m.tw+tx+x)*4,c=r()<.15?color.map(v=>Math.min(255,Math.round(v*1.25))):color;if(m.tex[k+3]){m.tex.set([...c,255],k);m.glow.set([...c,255],k)}}}}

/** The same edge down the sides of the long thin pieces, or the limbs are lost at night. */
export function rim(m,color,seed){const r=rng(seed);
 for(const c of m.bones.filter(b=>!b.name.startsWith('warn')).flatMap(b=>b.cubes)){const[w,h,d]=c.size;if(h<7||w>5||d>5)continue;const[u,v]=c.uv;
  // the last column of each side face, so it shows from in front, from behind and from either side
  for(const x of[d-1,d+w-1,2*d+w-1,2*d+2*w-1])for(let y=0,lit=true;y<h;y++){if(r()<.2)lit=r()<.75;const k=((v+d+y)*m.tw+u+x)*4;if(lit&&m.tex[k+3]){m.tex.set([...color,255],k);m.glow.set([...color,255],k)}}}}

/** A lighter edge on top of the pieces whose names match, to tell them from the sky. */
export function crest(m,match,color,seed){const all=new Map(m.bones.map(b=>[b,b.cubes]));for(const b of m.bones)b.cubes=b.cubes.filter(c=>match.test(c.name));
 edge(m,color,1,seed);for(const[b,c]of all)b.cubes=c}
/** Brow and jaw: the outermost column of the face on either side goes paler and keeps a little light. Nothing inside
 * the outline changes. */
export function faceEdge(m){for(const[s,n]of[[1,'right'],[-1,'left']])for(const c of m.bones.find(b=>b.name=='head_'+n).cubes){
 const k=/^(rim|face)_(\d+)$/.exec(c.name);if(!k||!(+k[2]<5||+k[2]>13))continue;const[w,h,d]=c.size,[u,v]=c.uv,x=s>0?0:w-1;
 for(let y=0;y<h;y++){const i=((v+d+y)*m.tw+u+d+x)*4;if(!m.tex[i+3])continue;const col=[0,1,2].map(q=>Math.round(m.tex[i+q]*.3+[212,206,236][q]*.7));m.tex.set([...col,255],i);m.glow.set([...col.map(q=>Math.round(q*.62)),255],i)}}}
/** The skull's outline from the side and from behind: two pixels down the back of each side, the two outer columns
 * seen from behind, and one along the front profile. Dim. */
export function backEdge(m,color){for(const[s,n]of[[1,'right'],[-1,'left']])for(const c of m.bones.find(b=>b.name=='head_'+n).cubes){
 const back=/^(skull|deep)_/.test(c.name),front=/^(rim|face)_\d/.test(c.name);if(!back&&!front)continue;const[w,h,d]=c.size,[u,v]=c.uv;
 // the outer side face, its columns counted from the back; then the face behind
 const side=k=>s>0?k:d+w+d-1-k,columns=back?[side(0),side(1),2*d+w+(s>0?w-1:0),2*d+w+(s>0?w-2:1)]:[side(d-1)];
 for(let y=0;y<h;y++)for(const x of columns){const i=((v+d+y)*m.tw+u+x)*4;if(!m.tex[i+3])continue;m.tex.set([...color,255],i);m.glow.set([...color,255],i)}}}
/** Gives each hand's claws a bone of their own, so that they can close. */
export function claws(m){for(const n of['right','left']){const hand=m.bones.find(b=>b.name=='hand_'+n),p=hand.pivot,
 thumb=c=>/^thumb_/.test(c.name)||c.name.startsWith('claw_'+n+'3'),all=hand.cubes.filter(c=>/^(claw|thumb)_/.test(c.name));
 hand.cubes=hand.cubes.filter(c=>!all.includes(c));
 for(const[b,mine]of[['claws_'+n,all.filter(c=>!thumb(c))],['thumb_'+n,all.filter(thumb)]]){const at=mine[0].pivot;m.bone(b,'hand_'+n,[p[0],at[1],at[2]]);m.bones.at(-1).cubes=mine}
 const glint=m.bones.find(b=>b.name=='warn_claws_'+n);if(glint)glint.parent='claws_'+n}}
export function writeLook(m,settings){solidGlow(m);// A glowing pixel replaces the one under it and is as bright by day as by night, so these are kept dark:
 // by day they sit in the skin, and only the night around them brings them out.
 edge(m,[92,78,140],.95,31,b=>/^(warn|heart)/.test(b));rim(m,[68,56,108],47);
 const names=new Set(m.bones.map(b=>b.name));
 for(const b of Object.values(settings.warnings).flat(2))if(!names.has(b))throw Error(`${m.id}: no bone ${b}`);
 for(const k of Object.keys(settings.strikes))if(!m.anims[k])throw Error(`${m.id}: no animation ${k}`);
 for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!names.has(b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 for(const[f,data]of[[`assets/looks/enderman/${m.id}.json`,JSON.stringify(settings,null,2)+'\n'],[`assets/geo/look/enderman/${m.id}.geo.json`,JSON.stringify(m.geo())],
  [`assets/textures/entity/look/enderman/${m.id}.png`,png(m.tw,m.th,m.tex)],[`assets/textures/entity/look/enderman/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow)],
  [`assets/animations/look/enderman/${m.id}.animation.json`,JSON.stringify(m.gecko())],[`looks/enderman/${m.id}.bbmodel`,JSON.stringify(m.bbmodel())]]){
  fs.mkdirSync('out/'+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync('out/'+f,data)}
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used+'/'+m.th)}
