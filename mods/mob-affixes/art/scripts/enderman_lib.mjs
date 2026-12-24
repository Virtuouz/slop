// Shared by the enderman looks: materials, the few shapes every look is made of, and export.
import fs from'node:fs';import{png,FACES}from'./lib.mjs';import{sh,mix}from'./kit.mjs';

export const V=[168,76,255],VD=[92,36,158],PALE=[226,220,255];
const D=Math.PI/180;
/** Tears the lower edge of the named cubes: see-through pixels of uneven depth on every side. Call after pack(). */
export function tear(m,names,depth=9){for(const c of m.bones.flatMap(b=>b.cubes).filter(c=>names.test(c.name))){const[w,h,d]=c.size;
 const cut=n=>{let v=m.r()*depth;return[...Array(n)].map((_,i)=>{v=Math.max(0,Math.min(depth,v+(m.r()-.5)*depth*.7));return Math.min(h-2,Math.round(i%7==3?v*.2:v))})},front=cut(w),side=cut(d);
 const clear=(x,y)=>{const k=(y*m.tw+x)*4;m.tex[k+3]=0;m.glow[k+3]=0};
 const face=(f,cols)=>{const[u,v,fw,fh]=FACES[f].r(w,h,d);for(let i=0;i<fw;i++)for(let j=fh-cols(i);j<fh;j++)clear(c.uv[0]+u+i,c.uv[1]+v+j)};
 face('north',i=>front[w-1-i]);face('south',i=>front[i]);face('east',i=>side[i]);face('west',i=>side[d-1-i]);
 const[u,v,fw,fh]=FACES.down.r(w,h,d);for(let i=0;i<fw;i++)for(let j=0;j<fh;j++)clear(c.uv[0]+u+i,c.uv[1]+v+j)}return m}
/** Paints pixels [x, y, color, glow] on the front (north) face. */
const dots=(base,list)=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);return f!='north'?b:(x,y)=>{const p=list.find(p=>p[0]==x&&p[1]==y);return p?[...p[2],p[3]]:b(x,y)}};
/** A night sky seen through a hole: dark violet, clouded, a few stars. density: stars per pixel. */
export const sky=(density=.04,dim=1)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=[r()*6,r()*6];return(x,y)=>{const n=.5+.5*Math.sin(x*.55+o[0]+Math.sin(y*.3))*Math.sin(y*.4+o[1]);
 if(g[y*w+x]<density)return[...(g[y*w+x]<density*.3?PALE:[150,120,230]),1];const c=mix([22,12,56],[86,44,156],n*n);return[...sh(c,dim*(.9+g[y*w+x]*.2)),.8*dim]}};
export const solid=(c,glow=0)=>()=>()=>[...c,glow];

/** Writes the .bbmodel to art/looks/enderman/ and the game files to out/. */
export function write(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 for(const b of m.bones)if(b.parent&&!m.bones.some(q=>q.name==b.parent))throw Error(m.id+' parent of '+b.name);
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/enderman',{recursive:true});
 fs.writeFileSync(`../looks/enderman/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));if(m.anims)fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
