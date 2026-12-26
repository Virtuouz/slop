// The tools the weathered looks of Bula are made with (bula_worn.mjs). They work on the finished boxes of bula.mjs:
// take some away, cut and turn others, then paint every box again from where each texel is in the world, so that wear
// runs on over neighbouring boxes instead of starting anew on each.
import{FACES,add,sub,mul,dot,cross,unit,len,euler,hash}from'./bula_lib.mjs';

const R=Math.PI/180,clamp=(v,a=0,b=1)=>Math.max(a,Math.min(b,v));
export const lum=c=>(c[0]*.3+c[1]*.59+c[2]*.11)/255;
export const blend=(a,b,t)=>a.map((v,i)=>Math.round(v+(b[i]-v)*t));
export{clamp};

// ---- noise in the world
const h3=(x,y,z,s=0)=>hash(x+z*57,y-z*131,s+z*17);
/** Smooth noise, 0..1. */
export function noise([x,y,z],s=0){const X=Math.floor(x),Y=Math.floor(y),Z=Math.floor(z),f=v=>v*v*(3-2*v),a=f(x-X),b=f(y-Y),c=f(z-Z);let n=0;
 for(let i=0;i<8;i++)n+=h3(X+(i&1),Y+(i>>1&1),Z+(i>>2),s)*(i&1?a:1-a)*(i&2?b:1-b)*(i&4?c:1-c);return n}
/** The cell of an irregular grid a point is in: its number, its middle, and how near the point is to a neighbour. */
export function cell(p,size,s=0){const q=p.map(v=>v/size),b=q.map(Math.floor);let d1=9,d2=9,at,id;
 for(let i=-1;i<2;i++)for(let j=-1;j<2;j++)for(let k=-1;k<2;k++){const c=[b[0]+i,b[1]+j,b[2]+k],m=c.map((v,n)=>v+.1+.8*h3(...c,s+n)),d=Math.hypot(m[0]-q[0],m[1]-q[1],m[2]-q[2]);if(d<d1){d2=d1;d1=d;at=m;id=c}else if(d<d2)d2=d}
 return{id:id.join(),rnd:h3(...id,s+5),rnd2:h3(...id,s+6),mid:at.map(v=>v*size),edge:(d2-d1)*size}}

// ---- a box's own axes
/** The three axes of a box as columns, from its Euler angles. */
export function axes([x,y,z]){const a=Math.cos(x*R),b=Math.sin(x*R),c=Math.cos(y*R),d=Math.sin(y*R),e=Math.cos(z*R),f=Math.sin(z*R);
 return[[e*c,f*c,-d],[e*d*b-f*a,f*d*b+e*a,c*b],[e*d*a+f*b,f*d*a-e*b,c*a]]}
export const middle=c=>{const A=axes(c.rotation),v=c.from.map((f,i)=>f+c.size[i]/2-c.pivot[i]);return add(c.pivot,add(add(mul(A[0],v[0]),mul(A[1],v[1])),mul(A[2],v[2])))};
const set=(c,mid,size=c.size)=>{c.from=mid.map((v,i)=>v-size[i]/2);c.pivot=[...mid];c.size=size};
/** Turns v about the axis by some degrees. */
export const spin=(v,axis,deg)=>{const a=deg*R,k=unit(axis);return add(add(mul(v,Math.cos(a)),mul(cross(k,v),Math.sin(a))),mul(k,dot(k,v)*(1-Math.cos(a))))};
export const move=(cs,d)=>{for(const c of[cs].flat())set(c,add(middle(c),d))};
export const turn=(cs,about,axis,deg)=>{for(const c of[cs].flat()){const A=axes(c.rotation),m=add(about,spin(sub(middle(c),about),axis,deg));c.rotation=euler(spin(A[0],axis,deg),spin(A[1],axis,deg));set(c,m)}};
/** Another size about the same middle, in whole texels. */
export const resize=(c,k)=>set(c,middle(c),c.size.map((v,i)=>v?Math.max(1,Math.round(v*k[i]*c.px))/c.px:0));
/** Keeps the part of a box between two shares of its height. */
export function crop(c,a,b){const A=axes(c.rotation),n=Math.max(1,Math.round(c.size[1]*(b-a)*c.px))/c.px,m=add(middle(c),mul(A[1],((a+b)/2-.5)*c.size[1]));set(c,m,[c.size[0],n,c.size[2]])}

/** All that a look needs to know of the model: bones by name, their boxes, ways to drop and to add some. */
export class Wear{
 constructor(m,P){this.m=m;this.P=P;this.awake=new Set}
 bones(re){return this.m.bones.filter(b=>re.test(b.name))}
 cubes(re){return this.bones(re).flatMap(b=>b.cubes)}
 /** Empties bones but leaves them there, so that whatever moves them still finds them. */
 empty(re){for(const b of this.bones(re))b.cubes=[]}
 drop(re,test){for(const b of this.bones(re))b.cubes=b.cubes.filter((c,i)=>!test(c,i,middle(c)))}
 /** Another box for a look, with a kind of its own. */
 box(bone,c,size,kind,o={}){this.m.box(bone,c,size,Object.assign(()=>()=>[128,128,128],{kind}),o);const q=this.m.bones.find(b=>b.name==bone).cubes.at(-1);q.added=true;Object.assign(q,o.set);return q}

 // ---- what is around a point
 fill(){const g=this.grid=new Map,k=(x,y,z)=>(x+128)*65536+(y+64)*256+z+128;this.key=k;
  for(const b of this.m.bones)for(const c of b.cubes){if(/^(globe|glass|spirit.*|extra_cross|strings)$/.test(b.name)||c.airy)continue;const A=axes(c.rotation),m=middle(c),n=c.size.map(v=>Math.max(1,Math.ceil(v)));
   for(let i=0;i<n[0];i++)for(let j=0;j<n[1];j++)for(let l=0;l<n[2];l++){const v=[i,j,l].map((q,t)=>((q+.5)/n[t]-.5)*c.size[t]),p=add(m,add(add(mul(A[0],v[0]),mul(A[1],v[1])),mul(A[2],v[2])));g.set(k(...p.map(q=>Math.floor(q/2))),b.name)}}}
 full(p){return this.grid.has(this.key(...p.map(q=>Math.floor(q/2))))}
 /** How open a place on a surface is: 1 free, 0 buried. */
 open(p,n){let s=0,w=0;for(const d of DIRS){const k=dot(d,n);if(k<.25)continue;for(const r of[3.4,7,13]){const q=k/r;w+=q;if(!this.full(add(p,mul(d,r))))s+=q}}return s/w}
 /** Light from a lamp of some reach that arrives at a surface, 0..1; what stands between throws a shadow. */
 light(p,n,lamp){const v=sub(lamp.at,p),d=len(v);if(d>lamp.reach)return 0;const u=mul(v,1/d),k=dot(u,n);if(k<=0)return 0;for(let t=3;t<d-lamp.r;t+=2)if(this.full(add(p,mul(u,t))))return 0;return(k*.7+.3)*(1-d/lamp.reach)**1.3*lamp.power}

 /** Paints every box again. dress(info) gives a texel's color from: t the pristine texel, s its brightness within its
  *  material 0..1, p the place, n the way it faces, o how open it lies, kind, bone, c the box, and i j W H f u v. */
 paint(dress){this.fill();const m=this.m,range=new Map,own=new Map;let id=0;
  const kindOf=(b,c)=>c.mat.kind||b.name.replace(/_?(right|left|\d+)$/,'');
  const rnd=s=>()=>{s=s+0x6d2b79f5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
  for(const b of m.bones)for(const c of b.cubes){const k=kindOf(b,c),seed=++id;own.set(c,{k,seed});if(c.added)continue;const l=range.get(k)||range.set(k,[]).get(k);
   for(const[f,F]of Object.entries(FACES)){const[,,w,h]=m.rect(c,F);if(!w||!h)continue;const q=c.mat(f,w,h,rnd(seed),c);for(let j=0;j<h;j+=2)for(let i=0;i<w;i+=2){const t=q(i,j);if(t)l.push(lum(t))}}}
  for(const[k,l]of range){l.sort((a,b)=>a-b);const a=l[l.length*.04|0]??0,b=l[l.length*.96|0]??1;range.set(k,[a,Math.max(.06,b-a)])}
  for(const b of m.bones){if(this.awake.has(b.name))continue;for(const c of b.cubes){const{k,seed}=own.get(c),old=c.mat,[lo,wide]=range.get(k)||[0,1],A=axes(c.rotation),mid=middle(c),at=q=>add(mid,add(add(mul(A[0],(q[0]-.5)*c.size[0]),mul(A[1],(q[1]-.5)*c.size[1])),mul(A[2],(q[2]-.5)*c.size[2])));
   c.mat=(f,W,H)=>{const base=old(f,W,H,rnd(seed),c),F=FACES[f],C=F.c.map(at);if(f=='down')[C[0],C[1],C[2],C[3]]=[C[1],C[0],C[3],C[2]];
    const n=add(add(mul(A[0],F.n[0]),mul(A[1],F.n[1])),mul(A[2],F.n[2])),ux=sub(C[1],C[0]),uy=sub(C[3],C[0]),card=c.size.includes(0);
    return(i,j)=>{const t=base(i,j);if(!t)return null;const u=(i+.5)/W,v=(j+.5)/H,p=add(C[0],add(mul(ux,u),mul(uy,v)));
     const N=m.fine,e=card||W<4*N||H<4*N?0:i<N||j<N?1:i>=W-N||j>=H-N?-1:0;
     return dress({t,s:c.added?.5:clamp((lum(t)-lo)/wide),p,n,o:this.open(p,n),kind:k,bone:b.name,c,i:i/N|0,j:j/N|0,W:W/N,H:H/N,f,u,v,e,seed,card})}}}}}
}
const DIRS=[];for(let i=-1;i<2;i++)for(let j=-1;j<2;j++)for(let k=-1;k<2;k++)if(i||j||k)DIRS.push(unit([i,j,k]));
