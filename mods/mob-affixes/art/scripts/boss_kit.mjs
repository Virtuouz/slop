// What the boss pairs share: parts that keep a body from looking like boxes, and animation where the body is
// posed first and the legs are then solved under it. See "Putting in a boss pair" in ../TIERS.md.
import{rng}from'./lib.mjs';
/** Clots of one or the other material over a block's surface, so that no side stays flat. */
export function lumps(m,bone,from,size,n,s,seed,[most,few]){const r=rng(seed);for(let i=0;i<n;i++){const d=s-1+Math.floor(r()*3),axis=Math.floor(r()*3),end=r()<.5?0:1;
 const p=from.map((v,k)=>v+(k==axis?end*size[k]:r()*size[k])-d/2);
 m.cube(bone,p.map(v=>Math.round(v*2)/2),[d,d-1,d],r()<.7?most:few,{name:'clot',rot:[r()*70-35,r()*70-35,r()*70-35]})}}
/** A bar from one point to another: ribs, sinews, struts. */
export function strut(m,bone,a,b,th,mat,name='rib'){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1;
 // a cube along y, turned onto the direction d: x first, then z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-th/2,mid[1]-h/2,mid[2]-th/2],[th,h,th],mat,{name,rot:[rx,0,rz]})}
/** A joint, so that no gap opens where a limb turns. */
export const knuckle=(m,bone,p,d,mat)=>m.cube(bone,p.map(v=>v-d/2),[d,d,d],mat,{name:'knuckle',rot:[45,0,12]});
const DEG=180/Math.PI,fix=v=>+v.toFixed(3);
export const ease=u=>u*u*(3-2*u);
/** A value through [time, value] points, easing in and out of each. */
export const track=(...ks)=>t=>{let i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1)[1];if(!i)return ks[0][1];
 const[a,x]=ks[i-1],[b,y]=ks[i];return x+(y-x)*ease((t-a)/(b-a))};
/** A tremble that grows from a to b, gone outside it. */
export const tremble=(t,a,b,hz=11)=>t<a||t>b?0:Math.sin(t*hz*2*Math.PI)*(.25+.75*(t-a)/(b-a));

/** Colours of a fire, from its dark edge to its core. */
export const EMBER_FIRE=[[110,15,8],[150,30,9],[196,54,10],[238,108,18],[255,188,46]];
/** The skin of one narrow tongue of flame: pointed at both ends so that it has no lower edge, dark at the root and the
 * rim, a small core low down, and a tip broken off above a gap. The rest of the cube is empty. */
export const tongueSkin=(ramp=EMBER_FIRE)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),phase=r()*6.3,bend=.5+r()*.7;
 return(x,y)=>{if(f!='north'&&f!='south')return[0,0,0,0,0];
  const t=(h-1-y)/Math.max(1,h-1),gap=Math.abs(t-.87)<.6/h+.012,
   wide=w/2*(t<.3?.3+.7*t/.3:Math.max(0,1-(t-.3)/.72)**.75),mid=w/2+Math.sin(t*6+phase)*bend*Math.min(1,t*1.6),
   off=Math.abs(x+.5-mid),n=g[y*w+x];
  if(gap||off>Math.max(.55,wide+(n-.5)*.7))return[0,0,0,0,0];
  // the colour reaches well up: the foot is inside the body, so the upper part is what shows
  const heat=(1-t*.65)*(1-off/Math.max(1,wide)*.7)+(n-.5)*.14;
  return[...ramp[t<.07||t>.86?0:heat>.6&&t<.6&&t>.1?4:heat>.42?3:heat>.26?2:t>.75?0:1],1]}};
/** One tongue of fire as a crossed pair of planes on a bone of its own at its root, which flicker() moves. Root it
 * inside the body. at: [x, y, z] of the root. size: [width, height] in pixels, 3 to 6 wide. Two cubes. */
export function tongue(m,parent,name,[x,y,z],[w,h],ramp){const n=(m.flames??=[]).length,yaw=(n*37)%90-20,lean=[(n*7)%13-6,(n*11)%17-8],skin=tongueSkin(ramp);
 m.bone(name,parent,[x,y,z]);m.flames.push(name);
 for(const[turn,less]of[[0,0],[90,3]])m.cube(name,[x-w/2,y,z-.5],[w,h-less,1],skin,{name,pivot:[x,y,z],rot:[lean[0],yaw+turn,lean[1]]})}
/** A fire at one place: count tongues of about this height around at, within spread pixels of it, the middle one tallest.
 * It hangs under its own bone, `name`, so that a warning can show or hide it whole. */
export function fire(m,parent,name,[x,y,z],{height,count=3,spread=8,width=5,ramp}){m.bone(name,parent,[x,y,z]);
 for(let i=0;i<count;i++){const a=i*2.4,d=i?spread*(.5+.5*((i*5)%7)/6):0;
  tongue(m,name,`${name}_${i}`,[Math.round(x+Math.cos(a)*d),y,Math.round(z+Math.sin(a)*d)],[width+(i%3==2?-1:i%3==0?1:0),Math.round(height*(i?.72+.2*((i*3)%5)/4:1))],ramp)}}
/** Each tongue grows, shrinks and sways at its own pace, a few times a second, in every animation the model has so far.
 * Call it after they are made. */
export function flicker(m){for(const a of Object.values(m.anims)){const len=a.length,N=Math.ceil(len*10-1e-6),times=[...Array(N+1)].map((_,i)=>fix(len*i/N));
  (m.flames??[]).forEach((b,i)=>{const whole=f=>Math.max(1,Math.round(f*len))/len*2*Math.PI,fast=whole(2.1+(i*.83)%1.9),slow=whole(1.3+(i*.47)%1.1),at=i*2.4;
   a.keys[b]={s:times.map(t=>[t,fix(1+.16*Math.sin(fast*t+at)+.07*Math.sin(slow*t))]),
    r:times.map(t=>[t,[fix(5*Math.sin(slow*t+at)),0,fix(7*Math.sin(fast*t*.5+at*2))]])}})}}
/** What each leg needs to be solved, from the model at rest. A leg is named by its upper bone, with a `_lower` and a
 * `_foot` bone under it. */
export function rig(m,names){m.pose=null;const Q=m.quads();
 return Object.fromEntries(names.map(l=>{const bone=n=>m.bones.find(b=>b.name==n),H=bone(l).pivot,K=bone(l+'_lower').pivot,A=bone(l+'_foot').pivot;
  const V=Q.filter(q=>q.b==l+'_foot').flatMap(q=>q.p),low=Math.min(...V.map(v=>v[1])),under=V.filter(v=>v[1]<low+1.5);
  const P=[0,1,2].map(i=>under.reduce((n,v)=>n+v[i],0)/under.length);P[1]=low;
  return[l,{H,K,A,P}]}))}
/** Turns of hip and knee about x, and the foot's turn back, that put the sole at rest plus [dy, dz]. */
function solve({H,K,A,P},off,[dy,dz]){
 const a=[K[1]-H[1],K[2]-H[2]],b=[A[1]-K[1],A[2]-K[2]],la=Math.hypot(...a),lb=Math.hypot(...b);
 const d=[A[1]+dy-H[1]-off[1],A[2]+dz-H[2]-off[2]];
 // never quite straight or folded, where the knee would snap
 const D=Math.max(Math.abs(la-lb)+2,Math.min(la+lb-.3,Math.hypot(...d)));
 const phi=v=>Math.atan2(v[1],v[0]),wrap=x=>Math.atan2(Math.sin(x),Math.cos(x));
 const b0=wrap(phi(b)-phi(a)),bend=Math.sign(b0||1)*Math.acos(Math.max(-1,Math.min(1,(D*D-la*la-lb*lb)/(2*la*lb))));
 const th=wrap(phi(d)-Math.atan2(lb*Math.sin(bend),la+lb*Math.cos(bend))-phi(a)),kn=bend-b0;
 return[th*DEG,kn*DEG,-(th+kn)*DEG]}

/** pose(t) gives {body, torso, neck, head: {r, p}, core, scale, feet: {leg: [dy, dz]}}; all optional. */
export function bake(m,legs,len,loop,pose){
 const N=Math.ceil(len*20-1e-6),times=[...Array(N+1)].map((_,i)=>fix(len*i/N)),keys={};
 const push=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v]);
 const low=()=>Math.min(...m.quads().filter(q=>q.b=='head'||q.b.startsWith('jaw')).flatMap(q=>q.p.map(p=>p[1])));
 for(const t of times){const P=pose(t),now={};
  for(const b of['body','torso','neck','head'].filter(n=>m.bones.some(x=>x.name==n)))now[b]={r:[...P[b]?.r??[0,0,0]],p:[...P[b]?.p??[0,0,0]]};
  if(P.scale!==undefined)now.torso.s=P.scale;
  m.pose=now;
  // the jaw may come down to the ground, never into it: the neck holds it up
  for(let i=0;now.neck&&i<30&&low()<0;i++)now.neck.r[0]+=1.5;
  const torso=m.matrix(m.bones.find(b=>b.name=='torso'));
  for(const b of Object.keys(now))for(const[c,v]of Object.entries(now[b]))push(b,c,t,c=='s'?fix(v):v.map(fix));
  if(P.core!==undefined)push('core','s',t,fix(P.core));
  for(const l of Object.keys(legs)){const g=legs[l],at=[0,1,2].map(i=>torso[i*4]*g.H[0]+torso[i*4+1]*g.H[1]+torso[i*4+2]*g.H[2]+torso[i*4+3]),off=at.map((v,i)=>v-g.H[i]);
   const[th,kn,ft]=solve(g,off,P.feet?.[l]??[0,0]);
   // a sway of the body shifts the weight over planted feet, which stay where they are
   push(l,'p',t,[off[0]-(P.body?.p?.[0]??0),off[1],off[2]].map(fix));push(l,'r',t,[fix(th),0,0]);push(l+'_lower','r',t,[fix(kn),0,0]);push(l+'_foot','r',t,[fix(ft),0,0]);}}
 m.pose=null;
 // a channel that never leaves rest is left out, so that it doesn't fight what plays on top
 for(const[b,ch]of Object.entries(keys))for(const[c,ks]of Object.entries(ch))
  if(ks.every(([,v])=>c=='s'?v==1:v.every(x=>Math.abs(x)<.01))&&(c=='s'))delete ch[c];
 for(const ch of Object.values(keys))for(const c of Object.keys(ch))ch[c]=thin(ch[c],c=='s'?.002:.1);
 return{length:len,loop,keys};
}

/** Leaves out the samples that playing straight from the one before to a later one gives anyway. */
export function thin(ks,tol){
 const near=(a,b)=>ks.slice(a+1,b).every(([t,v])=>{const k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),from=[ks[a][1]].flat(),to=[ks[b][1]].flat();
  return[v].flat().every((x,j)=>Math.abs(from[j]+(to[j]-from[j])*k-x)<=tol)});
 const out=[ks[0]];let a=0;
 for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;out.push(ks[a])}
 out.push(ks.at(-1));return out;
}


/** Dim embers along the upper edges of whatever nothing else lies over, so that the back and shoulders can be told
 * from a night sky by their outline. Run on the packed model, at rest. color: what glows. cover: share of the edge
 * pixels that do. skip(bone) leaves bones out. */
export function embers(m,color,cover,seed,skip=()=>false){m.pose=null;const r=rng(seed),Q=m.quads().filter(q=>!skip(q.b)),top=new Map();
 const lerp=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),on=(q,u,v)=>lerp(lerp(q.p[0],q.p[1],u),lerp(q.p[3],q.p[2],u),v),cell=p=>Math.floor(p[0]/2)+','+Math.floor(p[2]/2);
 for(const q of Q){if(q.n[1]<.3)continue;const[, ,w,h]=q.uv;for(let i=0;i<=w;i++)for(let j=0;j<=h;j++){const p=on(q,i/w,j/h),k=cell(p);if(!(top.get(k)>=p[1]))top.set(k,p[1])}}
 for(const q of Q){const[tx,ty,w,h]=q.uv;if(w<3||h<3||q.n[1]<-.3||q.n[1]>.75)continue;
  // the edge of this face that is highest in the world
  const edges=[[w,i=>[i,0],i=>[(i+.5)/w,0]],[h,i=>[w-1,i],i=>[1,(i+.5)/h]],[w,i=>[i,h-1],i=>[(i+.5)/w,1]],[h,i=>[0,i],i=>[0,(i+.5)/h]]];
  const height=([n,,at])=>on(q,...at(0))[1]+on(q,...at(n-1))[1],best=edges.reduce((a,b)=>height(b)>height(a)+.01?b:a);
  const[n,px,at]=best;let lit=r()<cover;
  for(let i=0;i<n;i++){if(r()<.35)lit=r()<cover;const p=on(q,...at(i));if(!lit||p[1]<(top.get(cell(p))??-1e9)-2.5)continue;
   // two pixels deep on faces large enough, so that the line still shows from far away
   const[x,y]=px(i),c=r()<.2?color.map(v=>Math.min(255,v*1.35)):color,inward=[w>5?x?x==w-1?-1:0:1:0,h>5?y?y==h-1?-1:0:1:0];
   for(const d of[0,1]){const k=((ty+y+d*inward[1])*m.tw+tx+x+d*inward[0])*4;if(m.tex[k+3]){const v=d?c.map(v=>v*.72):c;m.tex.set([...v,255],k);m.glow.set([...v,255],k)}}}}
 return m}
