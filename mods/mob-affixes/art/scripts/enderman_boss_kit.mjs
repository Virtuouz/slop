// What the two enderman bosses have over the smaller tiers: pale fingers that reach out of them, strands that hang,
// the warnings, the faint edge that keeps their outline at night, and the files the game reads.
import fs from'node:fs';import{png,rng}from'./lib.mjs';
import{strut,chain,pale,bonem,lining}from'./enderman_parts.mjs';

/** A small pale hand that has come out of somewhere it can't be: fingers [root, knuckle, tip] each. */
export function fingers(m,bone,list,name){list.forEach(([a,b,c],i)=>{const mat=pale(i%2?.58:.78,.34);chain(m,bone,[a,b],[2],mat,name+i,[2],.6);chain(m,bone,[b,c],[1],mat,name+'_tip'+i,[1],.6)})}
/** Wet strands that hang from a point, each in two pieces that don't quite line up. */
export function strands(m,bone,list){list.forEach(([x,y,z,len,dx=1,dz=0],i)=>{const k=[x+dx*.6,y-len*.55,z+dz];strut(m,bone,[x,y,z],k,1,1,lining,'strand_hang_'+i,.6);strut(m,bone,k,[x+dx*.2,y-len,z+dz*1.6],1,1,i%3?lining:bonem,'strand_end_'+i,.3)})}

// ---- warnings: light that belongs to nothing on the body. Solid or empty, torn toward its ends.
const torn=(col,seed)=>(f,w,h)=>{const r=rng(seed+w*31+h),g=[...Array(w*h)].map(()=>r());return(x,y)=>{const long=w>h?x:y,len=Math.max(w,h),t=Math.abs((long+.5)/len*2-1),across=w>h?Math.abs((y+.5)/h*2-1):Math.abs((x+.5)/w*2-1);
 if(len>6&&g[y*w+x]<t*t*.8)return[0,0,0,0,0];const c=across<.4&&t<.6?[244,226,255]:t<.75?col:col.map(v=>v*.6);return[...c,1]}};
export const HUES=[[150,90,245],[172,108,255],[198,140,255]];
/** A long splinter that stands in the air. */
const splinter=(m,b,[x,y,z],len,w,rz,col,i)=>m.cube(b,[x-w/2,y-len/2,z-w/2],[w,len,w],torn(col,i*7+len),{name:b,rot:[0,i*37%70-35,rz],pivot:[x,y,z]});
/**
 * Stage one, splinters round the body. Stage two, more and longer ones further up. Stage three, the eye opens: two
 * crossed glares in front of the chest, seen from 15 blocks and from under it.
 * ring: [x, y, z, length, width, lean] on the right; the left takes them a little lower and longer. eye: {y, z, w, h}.
 */
export function warnings(m,parent,{first,second,eye}){
 for(const[b,list,col]of[['warn_1',first,HUES[0]],['warn_2',second,HUES[1]]]){m.bone(b,parent,[0,eye.y,eye.z]);
  list.forEach(([x,y,z,len,w,lean],i)=>{splinter(m,b,[x,y,z],len,w,-lean,col,i);splinter(m,b,[-x-1,y-3,z+2],len+2,w,lean+6,col,i+9)})}
 m.bone('warn_3',parent,[0,eye.y,eye.z]);const{y,z,w,h}=eye;
 const bar=(W,H,dz,rot=0)=>m.cube('warn_3',[-W/2,y-H/2,z-dz],[W,H,1],torn(HUES[2],W*3+H),{name:'warn_3',rot:[0,0,rot],pivot:[0,y,z]});
 bar(w,6,1);bar(5,h,1.5);bar(Math.round(w*.7),3,.5,34);bar(Math.round(w*.7),3,.5,-34);
 m.cube('warn_3',[-7,y-7,z-2.5],[14,14,1],torn(HUES[2],5),{name:'warn_3',rot:[0,0,45],pivot:[0,y,z]})}
/** Claws that catch light before a sweep: one long splinter along each. */
export function clawLight(m,n,[x,y,z],len){const b='warn_claws_'+n;m.bone(b,'hand_'+n,[x,y,z]);
 for(const[i,dx]of[-4,0,4].entries())m.cube(b,[x+dx-1,y-len,z-3],[3,len+4,3],torn(HUES[1],i*5+len),{name:b,rot:[20,0,dx*3],pivot:[x,y,z]})}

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
   const[x,y]=px(i),k=((ty+y)*m.tw+tx+x)*4,c=r()<.15?color.map(v=>Math.min(255,v*1.4)):color;if(m.tex[k+3]){m.tex.set([...c,255],k);m.glow.set([...c,255],k)}}}}

/** The same edge down the sides of the long thin pieces, or the limbs are lost at night. */
export function rim(m,color,seed){const r=rng(seed);
 for(const c of m.bones.filter(b=>!b.name.startsWith('warn')).flatMap(b=>b.cubes)){const[w,h,d]=c.size;if(h<7||w>5||d>5)continue;const[u,v]=c.uv;
  // the last column of each side face, so it shows from in front, from behind and from either side
  for(const x of[d-1,d+w-1,2*d+w-1,2*d+2*w-1])for(let y=0,lit=true;y<h;y++){if(r()<.2)lit=r()<.75;const k=((v+d+y)*m.tw+u+x)*4;if(lit&&m.tex[k+3]){m.tex.set([...color,255],k);m.glow.set([...color,255],k)}}}}

export function writeLook(m,settings){solidGlow(m);edge(m,[150,130,210],.95,31,b=>b.startsWith('warn'));rim(m,[104,88,156],47);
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
