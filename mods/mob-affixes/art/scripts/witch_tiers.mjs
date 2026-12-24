// The witch's looks from Leather to Diamond with their animations, and their settings, in the layout of TIERS.md.
// The shapes are witch_shaman.mjs; here parts that move on their own get their own bones, and every move is made.
// Netherite and Nether Star are still drafts (witch_family.mjs) and are not registered.
// With a folder as an argument it also draws frame strips of every animation there.
import fs from'node:fs';
import{Model,png}from'./lib.mjs';
import{scene,text,stack}from'./witch_lib.mjs';
import{LOOKS}from'./witch_family.mjs';
/** In the game a glow pixel has no strength: GeckoLib cuts it out of the texture and draws it as see-through as it is in
 * the mask. So each pixel glows fully, or not at all if it was too faint to be seen. */
function solidGlow(m){const g=m.glow;for(let k=0;k<g.length;k+=4)if(g[k+3]<128)g.fill(0,k,k+4);else g[k+3]=255}
const SIZE={leather:1,gold:1.1,iron:1.25,diamond:1.45};
const get=(m,n)=>m.bones.find(b=>b.name==n),mid=c=>c.from.map((v,i)=>v+c.size[i]/2),sin=t=>Math.sin(t*Math.PI*2),cos=t=>Math.cos(t*Math.PI*2);
const at4=(M,p)=>[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]);

// ---------------- bones for the parts that move on their own
function split(m,from,name,pivot,test){const b=get(m,from),take=b.cubes.filter(test);if(!take.length)throw Error(`${m.id}: nothing for ${name}`);b.cubes=b.cubes.filter(c=>!take.includes(c));m.bone(name,from,pivot||mid(take[0]));get(m,name).cubes=take}
/** One small glowing cube, painted into the free rows under the packed texture. */
function ember(m,bone,from,rot=[0,0,0],pivot){const u=m.free.x,v=m.used;m.free.x+=4;for(let y=0;y<2;y++)for(let x=0;x<4;x++){const k=((v+y)*m.tw+u+x)*4,c=(x+y)%2?[222,255,150]:[128,255,52];m.tex.set([...c,255],k);m.glow.set([...c,255],k)}
 m.cube(bone,from,[1,1,1],null,{name:'ember',rot,pivot:pivot||from.map(v=>v+.5)});get(m,bone).cubes.at(-1).uv=[u,v]}
function rigParts(m,tier){
 for(const s of['left','right'])m.bone('item_'+s,'hand_'+s,get(m,'hand_'+s).pivot.map((v,i)=>v+[0,-1,0][i]));
 // Her potion goes where the model's own vial is, which the arm carries to her mouth. The game draws an item a
 // pixel above and three in front of this bone.
 get(m,'item_right').pivot=mid(get(m,'vial').cubes[0]).map((v,i)=>v+[0,-1,3][i]);
 m.free={x:0};
 if(tier=='gold'){const h=get(m,'hand_right').pivot;
  split(m,'hand_right','drum',h,c=>/drum|feather/.test(c.name));split(m,'hand_right','beater',h,c=>/beater/.test(c.name));}
 if(tier=='iron'){const side=s=>c=>/^animal_/.test(c.name)&&Math.sign(mid(c)[0])==s;
  for(const[n,s]of[['left',-1],['right',1]]){const first=get(m,'torso').cubes.find(c=>c.name=='animal_skull'&&Math.sign(mid(c)[0])==s);split(m,'torso','skull_'+n,first.pivot,side(s));
   const socks=get(m,'skull_'+n).cubes.filter(c=>c.name=='animal_socket');m.bone('curse_glow_'+n,'skull_'+n,first.pivot);
   for(const c of socks){const p=mid(c);ember(m,'curse_glow_'+n,[p[0]-.5,p[1]-.5,p[2]-1.1],c.rotation,c.pivot)}}}
 if(tier=='diamond'){let i=0;for(const from of['head','hood_tip'])for(const c of[...get(m,from).cubes].filter(c=>c.name=='spirit_eye'))split(m,from,'eye_'+ ++i,mid(c),q=>q===c);
  const skulls=get(m,'torso').cubes.filter(c=>c.name=='skull'&&c.size[1]>=3&&c.size[0]>=4&&c.size[2]>=4);
  for(const n of['left','right']){const s=n=='left'?-1:1,c=skulls.filter(q=>Math.sign(mid(q)[0])==s).sort((a,b)=>b.size[0]-a.size[0])[0];m.bone('curse_glow_'+n,'torso',c.pivot);
   const p=mid(c);for(const dx of[-1.6,.6])ember(m,'curse_glow_'+n,[p[0]+dx,p[1]-.3,c.from[2]-.6],c.rotation,c.pivot)}}
 // the lantern hangs from the top of its chain, so that it swings there
 const chain=get(m,'lantern').cubes.find(c=>c.name=='chain');get(m,'lantern').pivot=mid(chain).map((v,i)=>v+(i==1?chain.size[1]/2:0));}

// ---------------- cloth that folds, lights that go out, and what is left out at a distance
const D2R=Math.PI/180,mul3=(A,B)=>[0,1,2].flatMap(r=>[0,1,2].map(c=>A[r*3]*B[c]+A[r*3+1]*B[3+c]+A[r*3+2]*B[6+c])),tr=A=>[A[0],A[3],A[6],A[1],A[4],A[7],A[2],A[5],A[8]],rot3=M=>[M[0],M[1],M[2],M[4],M[5],M[6],M[8],M[9],M[10]];
const euler=M=>[Math.atan2(M[7],M[8]),Math.asin(Math.max(-1,Math.min(1,-M[6]))),Math.atan2(M[3],M[0])].map(v=>v/D2R);
/** A turn about a level axis that swings what hangs down out toward (x,z). */
const swing=(x,z,a)=>{const n=[-z,0,x],c=Math.cos(a*D2R),s=Math.sin(a*D2R),K=[0,-n[2],n[1],n[2],0,-n[0],-n[1],n[0],0];return[0,1,2].flatMap(r=>[0,1,2].map(k=>(r==k?c:0)+s*K[r*3+k]+(1-c)*n[r]*n[k]))};
const CLOTH=/torn_strip|^robe$|cloak|strand|cape|tatter|^rag$|sleeve_fall|wing_sleeve/;
/** The hanging cloth, cut into a ring of bones around her, so that each piece can lie down on its own. */
function folds(m){let n=0;for(const from of['skirt_front','skirt_back','skirt_left','skirt_right','body','torso','arm_left','arm_right','forearm_left','forearm_right']){const b=get(m,from),g={};for(const c of b.cubes.filter(c=>CLOTH.test(c.name))){const p=mid(c);(g[Math.floor((Math.atan2(p[0],p[2])/D2R+195)/30)%12]||=[]).push(c)}
 for(const list of Object.values(g)){const x=list.reduce((s,c)=>s+mid(c)[0],0)/list.length,z=list.reduce((s,c)=>s+mid(c)[2],0)/list.length;split(m,from,'fold_'+ ++n,[x,Math.max(...list.map(c=>c.from[1]+c.size[1])),z],c=>list.includes(c))}}}
const glows=(m,c)=>{const[w,h,d]=c.size.map(Math.ceil);for(let y=c.uv[1];y<c.uv[1]+d+h&&y<m.th;y++)for(let x=c.uv[0];x<c.uv[0]+2*(w+d)&&x<m.tw;x++)if(m.glow[(y*m.tw+x)*4+3]&&m.glow[(y*m.tw+x)*4+1]>90)return true;return false};
/** Every glowing cube but her own eyes gets a bone, so that it can go out. */
function lights(m){let n=0;for(const b of[...m.bones]){if(/^(eye|curse_glow)_/.test(b.name))continue;for(const c of b.cubes.filter(c=>!/ember|face|vial|cork|^post|^cap|^base|spirit/.test(c.name)&&glows(m,c)))split(m,b.name,'light_'+ ++n,mid(c),q=>q===c)}}
const KEEP=/face|spirit|flame|^torso$|^body$|mantle|^sleeve$|forearm|^shin|^foot|palm|^staff|headdress|animal_skull|crown|^skull|ember|drum_animal|beater|vial|chain|^cap|^base|^post|tail|^robe$|bundle|hump|hair_cloth|side_cloth|^horn|animal_horn|wrap|headband|collar|spine_bone|hook|^lantern|^drum/;
/** How much of each cube is seen from all round, in pixels, pale pixels counting for more. */
function seen(m){const Q=m.quads(),n=Q.length/6,score=Array(n).fill(0),S=2,W=300,H=240;
 const tone=m.bones.flatMap(b=>b.cubes).map(c=>{const[w,h,d]=c.size.map(Math.ceil);let s=0,k=0;for(let y=c.uv[1];y<c.uv[1]+d+h&&y<m.th;y++)for(let x=c.uv[0];x<c.uv[0]+2*(w+d)&&x<m.tw;x++){const i=(y*m.tw+x)*4;if(m.tex[i+3]){s+=m.tex[i]+m.tex[i+1]+m.tex[i+2];k++}}return k?s/k/765:0});
 for(let v=0;v<8;v++){const a=v*Math.PI/4,C=Math.cos(a),Sn=Math.sin(a),Z=new Float32Array(W*H).fill(-1e9),id=new Int16Array(W*H).fill(-1);
  Q.forEach((q,i)=>{const P=q.p.map(([x,y,z])=>[(x*C+z*Sn)*S+W/2,H-20-y*S,x*Sn-z*C]);for(const t of[[0,1,2],[0,2,3]]){const[A,B,D]=t.map(j=>P[j]),den=(B[1]-D[1])*(A[0]-D[0])+(D[0]-B[0])*(A[1]-D[1]);if(Math.abs(den)<1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(A[1],B[1],D[1])));y<Math.min(H,Math.ceil(Math.max(A[1],B[1],D[1])));y++)for(let x=Math.max(0,Math.floor(Math.min(A[0],B[0],D[0])));x<Math.min(W,Math.ceil(Math.max(A[0],B[0],D[0])));x++){
     const l1=((B[1]-D[1])*(x+.5-D[0])+(D[0]-B[0])*(y+.5-D[1]))/den,l2=((D[1]-A[1])*(x+.5-D[0])+(A[0]-D[0])*(y+.5-D[1]))/den,l3=1-l1-l2;if(l1<0||l2<0||l3<0)continue;const z=l1*A[2]+l2*B[2]+l3*D[2],k=y*W+x;if(z>Z[k]){Z[k]=z;id[k]=i/6|0}}}});
  for(const i of id)if(i>=0)score[i]+=.25+tone[i]}
 return score}
/** The trimmings that are seen least go to bones the game leaves out at a distance, until few enough cubes are left. */
export function fine(m,most){const all=m.bones.flatMap(b=>b.cubes.map(c=>({b,c}))),score=seen(m);all.forEach((e,i)=>e.s=score[i]);
 const pick=all.filter(({b,c})=>!KEEP.test(c.name)&&!(c.name=='animal_socket'&&c.size[0]>1)&&!/^(eye|light|curse_glow)_|lantern/.test(b.name)).sort((a,z)=>a.s-z.s).slice(0,Math.max(0,all.length-most));
 for(const{b,c}of pick){const n=b.name+'_fine';if(!get(m,n))m.bone(n,b.name,b.pivot);get(m,n).cubes.push(c);b.cubes=b.cubes.filter(q=>q!==c)}}
export const BUDGET={leather:96,gold:96,iron:146,diamond:146};

// ---------------- poses. A move is a function of the time; it is sampled 20 times a second
/** Keyed values with an ease between them: [[t, ...values]]. */
const key=(t,ks)=>{let i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1).slice(1);if(i==0)return ks[0].slice(1);const a=ks[i-1],b=ks[i];let f=(t-a[0])/(b[0]-a[0]);f=f*f*(3-2*f);return a.slice(1).map((v,k)=>v+(b[k+1]-v)*f)};
const one=(t,ks)=>key(t,ks)[0];
/** A short jerk about time c. */
const tic=(t,c,w=.09)=>Math.exp(-(((t-c)/w)**2));
function bake(m,len,loop,pose){const N=Math.max(2,Math.round(len*20)),all=[...Array(N+1)].map((_,i)=>{const t=+(len*i/N).toFixed(4);return[t,pose(i==N&&loop=='loop'?0:t)]}),keys={};
 for(const b of m.bones)for(const c of['r','p','s']){const ks=all.map(([t,p])=>[t,p[b.name]?.[c]??(c=='s'?1:[0,0,0])]);
  if(ks.some(([,v])=>c=='s'?Math.abs(v-1)>1e-3:v.some(q=>Math.abs(q)>1e-3)))(keys[b.name]||={})[c]=ks.map(([t,v])=>[t,c=='s'?+v.toFixed(3):v.map(q=>+q.toFixed(3))])}
 return{length:len,loop,keys}}
/** The angles of the upper and lower arm (or of one bone) that bring a point of it to a target. */
function reach(m,bones,point,target,range=[-150,150]){let best=[...Array(bones.length*2)].fill(0),bd=1e9;
 const d=a=>{m.pose=Object.fromEntries(bones.map((n,i)=>[n,{r:[a[i*2],0,a[i*2+1]]}]));const p=at4(m.matrix(get(m,bones.at(-1))),point);return Math.hypot(...p.map((v,i)=>v-target[i]))+a.reduce((s,v)=>s+Math.abs(v),0)*.004};
 for(const step of[30,12,5,2,1])for(let pass=0;pass<4;pass++)for(let i=0;i<best.length;i++)for(const s of[-step,step]){const a=[...best];a[i]=Math.max(range[0],Math.min(range[1],a[i]+s));const v=d(a);if(v<bd-1e-6){bd=v;best=a}}
 m.pose=null;return best}
/** The lantern has weight: it lags behind the hand that carries it and swings on. */
function pendulum(m,name){const A=m.anims[name],dt=1/60,L=get(m,'lantern'),staff=get(m,'staff'),N=Math.round(A.length/dt),cycles=A.loop=='loop'?4:1;
 const where=t=>{m.pose=m.sample(name,t);const p=at4(m.matrix(staff),L.pivot);m.pose=null;return p},P=[...Array(N+1)].map((_,i)=>where(i*dt));
 let a=[0,0],v=[0,0];const rec=[];
 for(let c=0;c<cycles;c++)for(let i=0;i<N;i++){const p=j=>P[A.loop=='loop'?((j%N)+N)%N:Math.max(0,Math.min(N,j))],acc=[0,2].map(k=>Math.max(-500,Math.min(500,(p(i+3)[k]-2*p(i)[k]+p(i-3)[k])/(9*dt*dt))));
  // about x a push along z, about z a push along x
  const g=[acc[1]*.55,-acc[0]*.55];for(const k of[0,1]){v[k]+=(-55*a[k]-3.2*v[k]+g[k])*dt;a[k]=Math.max(-55,Math.min(55,a[k]+v[k]*dt))}if(c==cycles-1)rec.push([...a])}
 rec.push(A.loop=='loop'?rec[0]:rec.at(-1));
 const keys=[],n=Math.round(A.length*20);
 for(let i=0;i<=n;i++){const t=+(A.length*i/n).toFixed(4),[ax,az]=rec[Math.min(N,Math.round(t/dt))];m.pose=m.sample(name,t);delete m.pose.lantern;const R=m.matrix(staff);m.pose=null;
  const C=Math.PI/180,cx=Math.cos(ax*C),sx=Math.sin(ax*C),cz=Math.cos(az*C),sz=Math.sin(az*C),D=[cz,-sz*cx,sz*sx,sz,cz*cx,-cz*sx,0,sx,cx];
  // local = parent turned back, then the swing as the world sees it
  const M=[];for(let r=0;r<3;r++)for(let c=0;c<3;c++)M.push(R[r]*D[c]+R[4+r]*D[3+c]+R[8+r]*D[6+c]);
  keys.push([t,[Math.atan2(M[7],M[8]),Math.asin(Math.max(-1,Math.min(1,-M[6]))),Math.atan2(M[3],M[0])].map(q=>+(q/C).toFixed(2))])}
 (A.keys.lantern||={}).r=keys}
const under=(m,b,top)=>b==top||(!!b&&under(m,get(m,b).parent,top));
/** Where the stick or the lantern would go into the ground, it is tipped in the fist; the fist keeps its place on it. */
function clearStick(m,name){const A=m.anims[name],n=Math.round(A.length*20),had=A.keys.staff?.r,T=[...Array(n+1)].map((_,i)=>+(A.length*i/n).toFixed(4));delete A.keys.staff?.p;
 const base=T.map(t=>m.sample(name,t)),low=(i,axis,a)=>{const r=base[i].staff?.r||[0,0,0];m.pose={...base[i],staff:{r:r.map((v,k)=>v+(k==axis[0]?a*axis[1]:0))}};const v=Math.min(...m.quads().filter(q=>under(m,q.b,'staff')).flatMap(q=>q.p.map(p=>p[1])));m.pose=null;return v};
 const bad=T.map((_,i)=>i).filter(i=>low(i,[0,1],0)<-.2);if(!bad.length)return;
 const need=(i,axis)=>{for(let a=0;a<=130;a+=3)if(low(i,axis,a)>=-.2)return a;return 999};
 let best,score=1e9;for(const axis of[[0,1],[0,-1],[2,1],[2,-1]]){const N=bad.map(i=>need(i,axis)),v=Math.max(...N)*100+N.reduce((a,b)=>a+b,0);if(v<score){score=v;best=[axis,N]}}
 const[axis,N]=best,raw=T.map(()=>0);bad.forEach((i,k)=>raw[i]=Math.min(130,N[k]));
 const wrap=j=>A.loop=='loop'?((j%n)+n)%n:Math.max(0,Math.min(n,j)),wide=raw.map((_,i)=>Math.max(...[-4,-3,-2,-1,0,1,2,3,4].map(d=>raw[wrap(i+d)]))),soft=wide.map((_,i)=>[-3,-2,-1,0,1,2,3].reduce((s,d)=>s+wide[wrap(i+d)],0)/7);
 (A.keys.staff||={}).r=T.map((t,i)=>[t,(base[i].staff?.r||[0,0,0]).map((v,k)=>+(v+(k==axis[0]?soft[i]*axis[1]:0)).toFixed(2))])}
/** A hem that reaches the ground is pushed up, so that the robe piles there. */
function heap(m,name){const A=m.anims[name],n=Math.round(A.length*20);for(const b of['skirt_front','skirt_back','skirt_left','skirt_right','charm_bones','charm_bottle','charm_phial','charm_doll','charm_horn','forearm_left','forearm_right','drum']){if(!get(m,b))continue;const keys=[];let any=false;
 for(let i=0;i<=n;i++){const t=+(A.length*i/n).toFixed(4);m.pose=m.sample(name,t);const low=Math.min(...m.quads().filter(q=>under(m,q.b,b)).flatMap(q=>q.p.map(p=>p[1]))),had=m.pose[b]?.p||[0,0,0],M=m.matrix(get(m,get(m,b).parent)),d=Math.max(0,-low-.4)/(M[4]**2+M[5]**2+M[6]**2);m.pose=null;if(d>.05)any=true;keys.push([t,had.map((v,k)=>+(v+M[4+k]*d).toFixed(2))])}
 if(any)(A.keys[b]||={}).p=keys}}
/** Something that hangs from a strap stays where it is while the hand it belongs to is busy elsewhere. */
function hang(m,name,bone){const A=m.anims[name],n=Math.round(A.length*20),b=get(m,bone),P=[],R=[];
 for(let i=0;i<=n;i++){const t=+(A.length*i/n).toFixed(4);m.pose=m.sample(name,t);delete m.pose[bone];const H=m.matrix(get(m,b.parent)),T=m.matrix(get(m,'torso'));m.pose=null;
  // where the pivot goes with the torso, seen from the hand
  const w=at4(T,b.pivot).map((v,k)=>v-H[k*4+3]),local=[0,1,2].map(k=>H[k]*w[0]+H[4+k]*w[1]+H[8+k]*w[2]);P.push([t,local.map((v,k)=>+(v-b.pivot[k]).toFixed(2))]);
  const M=[];for(let r=0;r<3;r++)for(let c=0;c<3;c++)M.push(H[r]*T[c]+H[4+r]*T[4+c]+H[8+r]*T[8+c]);const C=Math.PI/180;
  R.push([t,[Math.atan2(M[7],M[8]),Math.asin(Math.max(-1,Math.min(1,-M[6]))),Math.atan2(M[3],M[0])].map(q=>+(q/C).toFixed(2))])}
 A.keys[bone]={p:P,r:R}}
/** The hem, the strips and the hanging sleeves stream out behind her, in waves that run back as fast as she moves. */
function stream(m,name,V){const A=m.anims[name],n=Math.round(A.length*20),F=m.bones.filter(b=>/^fold_/.test(b.name));
 for(const b of F){const x=b.pivot[0],z=b.pivot[2],back=Math.max(0,Math.min(1,(z+7)/14)),side=Math.min(1,Math.abs(x)/9),most=5+back*30+side*9,keys=[];
  for(let i=0;i<=n;i++){const t=A.length*i/n,wave=Math.sin((t/A.length-z/(V*A.length)+x*.013)*Math.PI*4),a=most+wave*(3+back*7);m.pose=m.sample(name,t);const Q=rot3(m.matrix(get(m,b.parent)));m.pose=null;
   keys.push([+t.toFixed(4),euler(mul3(tr(Q),mul3(swing(0,1,a),Q))).map(v=>+v.toFixed(2))])}
  (A.keys[b.name]||={}).r=keys}}
/** The point the staff stands on, at rest. */
export function tipOf(m){m.pose=null;const P=m.quads().filter(q=>q.b=='staff').flatMap(q=>q.p),y=Math.min(...P.map(p=>p[1])),low=P.filter(p=>p[1]<y+.4);return[0,1,2].map(i=>low.reduce((s,p)=>s+p[i],0)/low.length)}
/** The foot of the staff stands still on the ground from `from` to `to` while she goes past it, then is swung ahead again. */
function plant(m,name,V,from,to){const A=m.anims[name],n=Math.round(A.length*20),grip=get(m,'staff').pivot,tip=tipOf(m),len=grip[1]-tip[1],tz=tip[2]-grip[2],reachR=Math.hypot(len,tz),r=[],p=[];
 const span=V*(to-from),tipZ=t=>t>=from&&t<=to?V*(t-from)-span/2:(()=>{const f=((t-to+A.length)%A.length)/(A.length-(to-from)),k=f*f*(3-2*f);return span/2-span*k})();
 for(let i=0;i<=n;i++){const t=+(A.length*i/n).toFixed(4),u=i==n?0:t,held=u>=from&&u<=to,up=held?0:Math.sin(Math.PI*((u-to+A.length)%A.length)/(A.length-(to-from)))*4;
  m.pose=m.sample(name,t);const H=rot3(m.matrix(get(m,'hand_left'))),hand=at4(m.matrix(get(m,'hand_left')),grip),M=m.matrix(get(m,'torso'));m.pose=null;
  const a=(Math.asin(Math.max(-.75,Math.min(.75,(grip[2]+tz+tipZ(u)-hand[2])/reachR)))-Math.atan2(tz,len))/D2R,turn=s=>[1,0,0,0,Math.cos(s*D2R),-Math.sin(s*D2R),0,Math.sin(s*D2R),Math.cos(s*D2R)];
  // which way the turn goes: the tip hangs below the hand
  const want=turn(-a),rv=euler(mul3(tr(H),want)).map(v=>+v.toFixed(2));r.push([t,rv]);
  m.pose={...m.sample(name,t),staff:{r:rv}};const low=Math.min(...m.quads().filter(q=>q.b=='staff'||q.b=='staff_fine').flatMap(q=>q.p.map(q=>q[1])));m.pose=null;
  const d=(up-low)/(M[4]**2+M[5]**2+M[6]**2);p.push([t,[M[4]*d,M[5]*d,M[6]*d].map(v=>+v.toFixed(2))])}
 (A.keys.staff||={}).r=r;(A.keys.arm_left||={}).p=p}
/** She sinks straight down into her robe; the cloth lies down a beat late, the skulls and the headdress
 * settle on top, and last the lights go out. All before the game takes the dead mob away. */
function death(m){// the game removes her after 1 s, and the change to this takes two ticks
 const L=.9,n=18,min=(f)=>Math.min(...m.quads().filter(q=>f(q.b)).flatMap(q=>q.p.map(p=>p[1]))),ease=(t,a,b)=>{const f=Math.max(0,Math.min(1,(t-a)/(b-a)));return f*f*(3-2*f)};
 m.pose=null;const own=b=>{const c=get(m,b).cubes;return c.length?Math.min(...c.map(c=>c.from[1])):99};
 const drop=Math.max(2,own('body')-1),extra=Math.max(0,Math.min(...['torso','charm_phial'].map(own))-drop-1);
 const F=m.bones.filter(b=>/^fold_/.test(b.name)).map((b,i)=>{const d=Math.hypot(b.pivot[0],b.pivot[2])||1;return{b,x:b.pivot[0]/d,z:b.pivot[2]/d,low:Math.min(...b.cubes.map(c=>c.from[1])),late:(i*7%10)/100,lay:.15+(i*3%5)*.25}});
 const keys={},put=(t,b,c,v)=>((keys[b]||={})[c]||=[]).push([+(t*L).toFixed(4),v]);
 for(let i=0;i<=n;i++){const t=+(i/n).toFixed(4),sag=ease(t,0,.45),head=ease(t,.12,.62),out=ease(t,.08,.55),end=ease(t,.82,1);
  const P={body:{p:[0,-drop*sag,0]},torso:{p:[0,-extra*sag,0],r:[-14*sag,0,6*head]},head:{r:[-20*head+9*Math.sin(Math.PI*ease(t,.55,.85)),10*head,-14*head],p:[0,(drop+extra)*.12*(sag-head),0]},
   leg_left:{s:1-.97*ease(t,.05,.3)},leg_right:{s:1-.97*ease(t,.08,.34)},arm_left:{r:[26*out,0,-16*out]},arm_right:{r:[(own('hand_right')>40?-70:34)*out,0,20*out]},forearm_left:{r:[24*out,0,0]},forearm_right:{r:[30*out,0,0]},
   veil:{r:[18*head,0,8*head]},hood_tip2:{r:[18*head,0,14*head]},hood_tip3:{r:[22*head,0,0]},skull_left:{r:[-24*head,30*head,34*head],p:[0,6*(sag-head),0]},skull_right:{r:[-16*head,-40*head,-38*head],p:[0,7*(sag-head),0]},
   charm_doll:{r:[40*out,0,-40*out]},charm_horn:{r:[40*out,0,40*out]},charm_bones:{r:[70*out,0,20*out]},charm_bottle:{r:[70*out,0,-24*out]},charm_phial:{r:[60*out,0,-20*out]},drum:{r:[60*out,0,30*out]}};
  for(const b of m.bones)if(/^(light|eye|curse_glow)_/.test(b.name))P[b.name]={s:1-.98*(/^eye_/.test(b.name)?ease(t,.55+(+b.name.slice(4)*7%11)*.03,.65+(+b.name.slice(4)*7%11)*.03):end)};
  // parents come first in the list, so each is placed before what hangs from it
  const lift=(b,d)=>{const M=m.matrix(get(m,get(m,b).parent)),had=P[b]?.p||[0,0,0];(P[b]||={}).p=had.map((v,k)=>v+M[4+k]*d)};
  m.pose=P;
  // the stick falls sideways with the hand that holds it and ends lying flat
  const H=rot3(m.matrix(get(m,'hand_left'))),fall=ease(t,.1,.6),want=mul3(swing(1,0,90*fall),[1,0,0,0,1,0,0,0,1]);P.staff={r:euler(mul3(tr(H),want)).map(v=>v*Math.min(1,fall*3))};P.lantern={r:[0,0,0]};
  for(const f of F){const k=ease(t,.16+f.late,.66+f.late);m.pose=P;const Q=rot3(m.matrix(get(m,f.b.parent)));P[f.b.name]={r:euler(mul3(tr(Q),mul3(swing(f.x,f.z,86*k),Q)))};const at=min(b=>b==f.b.name),to=f.low*(1-k)+f.lay*k;lift(f.b.name,to-at)}
  for(const b of m.bones){if(b.name=='root'||/^(fold|leg|light|eye|curse)_/.test(b.name))continue;const arm=/^arm_/.test(b.name);if(/^(forearm|hand|item|vial|staff|lantern|drum|beater)/.test(b.name))continue;
   m.pose=P;const low=min(q=>arm?under(m,q,b.name):q==b.name);if(low<0)lift(b.name,-low)}
  m.pose=null;
  for(const[b,c]of Object.entries(P))if(get(m,b))for(const[k,v]of Object.entries(c))put(t,b,k,k=='s'?+v.toFixed(3):v.map(q=>+q.toFixed(3)))}
 m.anims.death={length:L,loop:'hold',keys}}
/** Keeps the lower foot on the ground. */
function stand(m,name){const A=m.anims[name],n=Math.round(A.length*20);const keys=[];
 for(let i=0;i<=n;i++){const t=+(A.length*i/n).toFixed(4);m.pose=m.sample(name,t);const low=Math.min(...m.quads().filter(q=>/^leg_/.test(q.b)).flatMap(q=>q.p.map(p=>p[1]))),had=m.pose.root?.p||[0,0,0];m.pose=null;keys.push([t,[had[0],+(had[1]-low).toFixed(2),had[2]]])}
 (A.keys.root||={}).p=keys}

// ---------------- the moves
function animate(m,tier){
 const face=get(m,'head').cubes.find(c=>c.name=='face'),mouth=[0,face.from[1]+face.size[1]*.25,face.from[2]-1.2],vialP=mid(get(m,'vial').cubes[0]);
 // to the mouth: the arm carries the vial there
 const[ax,az,fx,fz]=reach(m,['arm_right','forearm_right'],vialP,mouth);
 const eyes=m.bones.filter(b=>/^eye_/.test(b.name)).map(b=>b.name),skulls=tier=='iron';
 /** Parts every move shares: the skulls follow her head late, each in its own time; the eyes blink in turn. */
 const own=(t,len,head,p)=>{if(skulls){for(const[n,late,k]of[['skull_left',.32,.9],['skull_right',.55,-.7]]){const h=head((t-late+len*4)%len);p[n]={r:[h[0]*.5+tic(t,len*(n=='skull_left'?.21:.68))*11,h[1]*k*1.1,h[2]*.6]}}p.veil={r:head((t-.14+len)%len).map(v=>v*.35)}}
  eyes.forEach((n,i)=>{const c=(len*((i*5%eyes.length)+.5))/eyes.length;p[n]={s:1-.93*Math.max(tic(t,c,.14),tic(t,(c+len*.5)%len,.07)*(i%3==0))}});return p};
 /** idle, walk and the like are built from this: the head alone decides what the skulls do later. */
 const loop=(len,f)=>bake(m,len,'loop',t=>{const p=f(t);const head=u=>f(u).head?.r||[0,0,0];return own(t,len,head,p)});
 const A={};
 // --- standing
 A.idle={
  leather:()=>loop(5.2,t=>{const u=t/5.2,look=key(t,[[0,0,0],[1.1,0,0],[1.35,6,20],[2.2,4,22],[2.45,-4,-22],[3.3,-4,-24],[3.9,0,0]]);
   return{torso:{r:[-3+sin(u*2)*2.2,0,sin(u)*1.5]},head:{r:[look[0],look[1],tic(t,4.4)*9]},arm_right:{r:[3+sin(u*2+.2)*2,0,2]},forearm_right:{r:[tic(t,4.45,.07)*22-tic(t,4.6,.07)*16,0,tic(t,4.52,.07)*14]},hood_tip2:{r:[0,0,sin(u*3)*5]},hood_tip3:{r:[0,0,sin(u*3-.15)*8]},charm_doll:{r:[sin(u*3)*5,0,sin(u*2)*9]},charm_horn:{r:[sin(u*2+.3)*6,0,sin(u*3+.1)*7]},charm_bones:{r:[0,0,sin(u*3+.5)*8]},charm_bottle:{r:[0,0,sin(u*2+.7)*6]}}}),
  gold:()=>loop(4.8,t=>{const beat=[.2,1.4,2.55,3.95],hit=beat.reduce((s,b)=>Math.max(s,tic(t,b,.1)),0),u=t/4.8;
   return{body:{p:[0,-hit*.6,0]},torso:{r:[-hit*2.5,0,sin(u)*3]},head:{r:[-hit*9,sin(u)*6,sin(u*2)*5]},veil:{r:[hit*14,0,0]},...drumming(hit),skirt_front:{r:[sin(u*2)*3,0,0]},charm_bones:{r:[hit*9,0,sin(u*3)*7]},charm_doll:{r:[0,0,sin(u*2)*8]},charm_horn:{r:[0,0,sin(u*2+.4)*8]},charm_bottle:{r:[hit*7,0,0]},charm_phial:{r:[hit*6,0,0]}}}),
  iron:()=>loop(5.6,t=>{const u=t/5.6,look=key(t,[[0,0,0],[.9,0,0],[1.1,2,24],[2.3,2,24],[2.55,-8,-18],[3.6,-8,-18],[4.3,10,0],[5,0,0]]);
   return{torso:{r:[sin(u*2)*2,0,0]},head:{r:[look[0],look[1],0]},arm_right:{r:[sin(u*2+.25)*3,0,2]},hood_tip:{r:[0,0,sin(u*2)*4]},hood_tip2:{r:[0,0,sin(u*3)*4]},charm_horn:{r:[sin(u*2)*5,0,0]},charm_doll:{r:[sin(u*3+.2)*6,0,0]},charm_phial:{r:[0,0,sin(u*2+.6)*6]},charm_bones:{r:[0,0,sin(u*3)*6]},charm_bottle:{r:[0,0,sin(u*3+.4)*6]}}}),
  diamond:()=>loop(6.4,t=>{const u=t/6.4;
   return{body:{p:[0,sin(u)*.8,0]},torso:{r:[sin(u+.2)*2,sin(u)*3,0]},head:{r:[sin(u*2)*2,sin(u+.3)*7,sin(u)*3]},arm_left:{r:[sin(u)*3,0,sin(u*2)*2]},arm_right:{r:[sin(u+.5)*4,0,sin(u+.3)*4]},forearm_right:{r:[0,0,sin(u*2+.1)*5]},hand_right:{r:[sin(u*4)*7,0,tic(t,4.1,.2)*20]},
    skirt_front:{r:[sin(u)*2,0,0]},skirt_left:{r:[0,0,sin(u+.3)*2.5]},skirt_right:{r:[0,0,-sin(u+.6)*2.5]},charm_horn:{r:[0,0,sin(u*2)*6]},charm_doll:{r:[0,0,sin(u*2+.3)*6]},charm_bones:{r:[sin(u*2)*4,0,0]},charm_bottle:{r:[sin(u*2+.5)*4,0,0]},charm_phial:{r:[0,0,sin(u+.8)*5]}}})}[tier]();
 function drumming(hit){const[dx,dz]=beaterHit;return{arm_right:{r:[6-hit*3,0,3]},beater:{r:[dx*hit-10*(1-hit),0,dz*hit]},drum:{r:[0,0,-hit*4]}}}
 // --- walking: made for the speed she really has; the foot on the ground goes back at exactly that speed
 const V=WALK[tier]*16;
 /** One leg at a time u of the loop. plants: [from, seconds] of each time it is on the ground. */
 const foot=(leg,t,len,plants,high)=>{const c=get(m,leg).cubes.find(c=>c.name=='foot'),rest=mid(c).map((v,i)=>i==1?c.from[1]:v),H=get(m,leg).pivot[1];
  const list=[...plants.map(([a,d])=>[a-len,d]),...plants,...plants.map(([a,d])=>[a+len,d])];let z,lift=0;const on=list.find(([a,d])=>t>=a&&t<=a+d);
  if(on)z=V*(t-on[0]-on[1]/2);else{const i=list.findIndex(([a])=>a>t),[a0,d0]=list[i-1],[a1,d1]=list[i],f=(t-a0-d0)/(a1-a0-d0),from=V*d0/2,to=-V*d1/2;z=from+(to-from)*f*f*(3-2*f);lift=Math.sin(f*Math.PI)*high}
  const turn=Math.asin(Math.max(-.62,Math.min(.62,z*.6/H)))/D2R,at=r=>{m.pose={[leg]:{r:[r,0,0]}};const q=at4(m.matrix(get(m,leg)),rest);m.pose=null;return q};
  const r=(at(10)[2]>at(0)[2]?1:-1)*turn;m.pose={[leg]:{r:[r,0,0]}};const low=Math.min(...m.quads().filter(q=>q.b==leg).flatMap(q=>q.p.map(p=>p[1]))),now=at4(m.matrix(get(m,leg)),rest)[2];m.pose=null;
  return{z,pose:{r:[r,0,0],p:[0,lift-low,rest[2]+z-now]}}};
 /** Both legs, and the skirt that the leading foot kicks forward and the trailing one drags out. */
 const legs=(t,len,left,right,high=[2.2,1.6])=>{const a=foot('leg_left',t,len,left,high[0]),b=foot('leg_right',t,len,right,high[1]),front=Math.max(0,-a.z,-b.z),back=Math.max(0,a.z,b.z);
  return{leg_left:a.pose,leg_right:b.pose,skirt_front:{r:[5+front*2.4,0,0]},skirt_back:{r:[-7-back*2.2,0,0]},skirt_left:{r:[-a.z*1.5,0,3]},skirt_right:{r:[-b.z*1.5,0,-3]}}};
 const near=(t,c,len,w)=>Math.max(tic(t,c,w),tic(t,c-len,w),tic(t,c+len,w));
 A.walk={
  // quick, short and uneven: she favours the right foot and keeps looking to the side
  leather:()=>loop(.8,t=>{const u=t/.8,limp=near(t,.46,.8,.09),step=near(t,.04,.8,.07);return{...legs(t,.8,[[0,.44]],[[.42,.4]]),body:{p:[0,-limp*1.1-step*.3,0],r:[0,sin(u)*6,sin(u)*4]},torso:{r:[-17-limp*9,-sin(u)*6,-sin(u)*4]},
    head:{r:[13+limp*8,one(t,[[0,8],[.2,28],[.42,24],[.55,-16],[.8,8]]),-sin(u)*6]},arm_left:{r:[-sin(u)*7,0,0]},arm_right:{r:[12+sin(u+.1)*22,0,6]},forearm_right:{r:[14+limp*14,0,0]},
    hood_tip2:{r:[22,0,sin(u)*10]},hood_tip3:{r:[20,0,sin(u-.15)*15]},charm_doll:{r:[18+16*sin(u*2),0,0]},charm_horn:{r:[18+16*sin(u*2-.2),0,0]},charm_bones:{r:[20+18*sin(u*2-.35),0,0]},charm_bottle:{r:[18+14*sin(u*2-.5),0,0]},charm_phial:{r:[14+12*sin(u*2-.1),0,0]}}}),
  // two strides to the loop, the second one hurried; the drum strikes with the feet and the last stroke falls late
  gold:()=>loop(1.75,t=>{const beats=[0,.46,.92,1.48],hit=Math.max(...beats.map(b=>near(t,b,1.75,.07))),u=t<.92?t/.92:1+(t-.92)/.83;
    return{...legs(t,1.75,[[0,.49],[.92,.45]],[[.47,.47],[1.34,.43]],[2.6,1.8]),body:{p:[0,-hit*.9,0],r:[0,0,sin(u)*4]},torso:{r:[-10-hit*5,sin(u)*8,-sin(u)*4]},head:{r:[5-hit*13,0,sin(t/1.75)*10+near(t,1.48,1.75,.09)*14]},veil:{r:[10+hit*18,0,0]},...drumming(hit),arm_left:{r:[sin(u)*9,0,0]},
    charm_bones:{r:[16+hit*22,0,0]},charm_bottle:{r:[14+hit*18,0,0]},charm_doll:{r:[14+hit*14,0,sin(u)*8]},charm_horn:{r:[14+hit*14,0,sin(u)*8]},charm_phial:{r:[10-hit*16,0,0]},hood_tip2:{r:[18+hit*8,0,0]},hood_tip3:{r:[20+hit*12,0,0]}}}),
  // every second step her weight goes onto the staff (planted by plant() below); the head lags and swings round
  iron:()=>loop(1,t=>{const on=near(t,.24,1,.17),other=near(t,.72,1,.09);return{...legs(t,1,[[0,.53]],[[.5,.54]],[2.4,1.5]),body:{p:[0,-on*1.5-other*.4,0],r:[0,0,on*4]},torso:{r:[-9-on*9,on*9-4,on*9-other*3]},head:{r:[3+on*7,one(t,[[0,0],[.3,18],[.55,14],[.7,-16],[.92,-12],[1,0]]),-on*9]},
    arm_right:{r:[10+sin(t+.55)*20,0,7]},forearm_right:{r:[10+other*14,0,0]},hood_tip2:{r:[20,0,sin(t)*9]},hood_tip3:{r:[18,0,sin(t-.2)*12]},charm_horn:{r:[16+13*sin(t*2),0,0]},charm_doll:{r:[16+13*sin(t*2-.2),0,0]},charm_bones:{r:[18+15*sin(t*2-.3),0,0]},charm_bottle:{r:[16+12*sin(t*2-.45),0,0]},charm_phial:{r:[12+10*sin(t*2-.1),0,0]}}}),
  // no steps: she is carried, upright above, and everything that hangs is left behind her
  diamond:()=>loop(1.2,t=>{const u=t/1.2,surge=sin(u)+sin(u*2+.15)*.4;return{leg_left:{s:.05,p:[0,4,0]},leg_right:{s:.05,p:[0,4,0]},body:{p:[0,.6+surge*.5,-surge*.5],r:[-4,0,0]},torso:{r:[-7-surge*1.5,sin(u)*2,0]},head:{r:[9+surge,-sin(u)*4,sin(u+.3)*3]},
    arm_left:{r:[-9-surge*3,0,0]},arm_right:{r:[-14+surge*4,0,6]},hand_right:{r:[sin(u*2)*12,0,0]},skirt_front:{r:[-5+sin(u*2)*2,0,0]},skirt_back:{r:[-20-sin(u*2-.2)*5,0,0]},
    hood_tip2:{r:[30+sin(u*2-.3)*7,0,sin(u-.3)*5]},hood_tip3:{r:[34+sin(u*2-.55)*11,0,sin(u-.45)*8]},charm_horn:{r:[30+9*sin(u*2-.2),0,0]},charm_doll:{r:[30+9*sin(u*2-.35),0,0]},charm_bones:{r:[36+9*sin(u*2-.3),0,0]},charm_bottle:{r:[36+9*sin(u*2-.5),0,0]},charm_phial:{r:[28+8*sin(u*2-.6),0,0]}}})}[tier]();
 // --- once: the throw, the flinch, the end
 const once=(len,f,loopKind='once')=>bake(m,len,loopKind,t=>{const p=f(t);return own2(t,len,p,u=>f(u).head?.r||[0,0,0])});
 function own2(t,len,p,head){if(skulls){for(const[n,late,k]of[['skull_left',.12,.8],['skull_right',.22,-.8]]){const h=head(Math.max(0,t-late));p[n]={r:[h[0]*.5,h[1]*k,h[2]*.8]}}p.veil??={r:head(Math.max(0,t-.08)).map(v=>v*.35)}}return p}
 // the throw lets go at 0.45
 A.attack=once(1,t=>{const arm=key(t,[[0,0,0],[.28,tier=='diamond'?25:-60,22],[.45,tier=='diamond'?-35:105,tier=='diamond'?12:-6],[.62,tier=='diamond'?-55:70,tier=='diamond'?12:-8],[1,0,0]]),fore=one(t,[[0,0],[.28,75],[.45,8],[.62,0],[1,0]]),tw=one(t,[[0,0],[.28,-22],[.45,24],[.62,18],[1,0]]);
  const p={arm_right:{r:[arm[0],0,arm[1]]},forearm_right:{r:[fore,0,0]},torso:{r:[one(t,[[0,0],[.28,9],[.45,-13],[.62,-10],[1,0]]),tw,0]},head:{r:[one(t,[[0,0],[.45,6],[1,0]]),-tw*.8,0]},vial:{s:t<.43?1:t<.8?.01:one(t,[[.8,.01],[.95,1]])},body:{p:[0,0,one(t,[[0,0],[.28,.8],[.45,-1.4],[1,0]])]}};
  for(const e of eyes)p[e]={s:1};return p});
 A.drink=bake(m,1.2,'loop',t=>{const g=sin(t/1.2*2),gulp=tic(t,.35)+tic(t,.95);
  const p={veil:{r:[skulls?24:0,0,0],p:[0,skulls?3:0,0]},arm_right:{r:[ax,0,az]},forearm_right:{r:[fx,0,fz]},hand_right:{r:[g*4+gulp*6,0,0]},head:{r:[7+gulp*7,0,g*3]},torso:{r:[2+gulp*2.5,0,0]},charm_doll:{r:[g*4,0,0]},charm_horn:{r:[g*4,0,0]}};
  if(skulls){p.skull_left={r:[0,14+g*5,6]};p.skull_right={r:[0,-12-g*5,-5]}}eyes.forEach((e,i)=>p[e]={s:i%2?.12:1-gulp*.9});return p});
 A.hurt=once(.45,t=>{const k=one(t,[[0,0],[.08,1],[.2,.55],[.45,0]]),j=sin(t*6)*k;
  const p={body:{p:[0,-k*.6,k*1.6]},torso:{r:[13*k,j*9,6*k]},head:{r:[16*k,-14*k,-12*k+j*6]},arm_right:{r:[-12*k,0,26*k]},forearm_right:{r:[30*k,0,0]},arm_left:{r:[-7*k,0,-9*k]},skirt_front:{r:[9*k,0,0]},veil:{r:[-20*k,0,0]},charm_doll:{r:[30*k,0,j*20]},charm_horn:{r:[30*k,0,-j*20]},charm_bones:{r:[28*k,0,j*18]},charm_bottle:{r:[22*k,0,-j*16]},drum:{r:[0,0,j*20]},beater:{r:[20*k,0,0]}};
  eyes.forEach(e=>p[e]={s:1-.9*k});return p});
 // --- abilities
 if(tier=='iron'||tier=='diamond'){
  // the circle: her hand claws up, shaking, then is pushed down toward the ground at the strike (1.5)
  A.lesser_hex=once(2.1,t=>{const up=one(t,[[0,0],[.5,.6],[1.32,1],[1.5,-.55],[1.75,-.5],[2.1,0]]),sh=t<1.4?sin(t*7)*Math.min(1,t)*3:0,w=one(t,[[0,0],[.6,1],[1.7,1],[2.1,0]]),u=Math.max(0,up),d=Math.max(0,-up);
   const p={torso:{r:[9*u-20*d,sh,0]},body:{p:[0,u*.8-d*2.2,0]},head:{r:[12*u-10*d,0,sh*1.4+14*u]},arm_right:{r:[(tier=='diamond'?-20:95)*u+(tier=='diamond'?-85:45)*d,0,(tier=='diamond'?18:26)*u]},forearm_right:{r:[(tier=='diamond'?-12:45)*u,0,sh*2]},hand_right:{r:[30*u-20*d,0,sh*5]},arm_left:{r:[52*u,0,-14*w]},staff:{r:[-38*u,0,0]},veil:{r:[14*u,0,sh*2]},skirt_front:{r:[-5*u+14*d,0,0]},skirt_back:{r:[5*u-14*d,0,0]},
    charm_horn:{r:[22*u,0,sh*4]},charm_doll:{r:[22*u,0,-sh*4]},charm_bones:{r:[-18*u,0,sh*4]},charm_bottle:{r:[-18*u,0,-sh*4]}};
   if(skulls){p.skull_left={r:[16*u-22*d,30*(1-d)*w,18*u]};p.skull_right={r:[20*u-24*d,-30*(1-d)*w,-18*u]}}
   eyes.forEach((e,i)=>p[e]={s:t<1.45?one(t,[[.1+i*.1,.04],[.2+i*.1,1.25]]):1.3-d*.3});if(t<.1)eyes.forEach(e=>p[e]={s:one(t,[[0,1],[.1,.04]])});return p});}
 if(tier=='diamond'){
  // the thread: the lantern is held out to the victim and she pulls on it, drink by drink; strike 1.5, held to 3.5
  A.lantern_thread=once(4.1,t=>{const out=one(t,[[0,0],[1.2,-.18],[1.5,1],[3.5,1],[4.1,0]]),pull=[2,2.5,3,3.5].reduce((s,c)=>s+tic(t,c,.11),0),sh=t>1.5&&t<3.5?sin(t*9)*1.6:0,c=Math.max(0,out);
   const p={torso:{r:[-12*out+8*pull,-10*out,0]},head:{r:[-6*out+9*pull,8*out,13*c]},arm_left:{r:[46*out-14*pull,0,16*c]},forearm_left:{r:[18*out,0,0]},staff:{r:[-34*out+10*pull,0,sh]},arm_right:{r:[-20*c-10*pull,0,30*c]},hand_right:{r:[24*pull,0,sh*5]},body:{p:[0,0,-1.6*out+1.4*pull]},
    skirt_back:{r:[-10*c,0,0]},skirt_front:{r:[6*c,0,0]},veil:{r:[sh*3,0,0]}};
   eyes.forEach((e,i)=>p[e]={s:t<1.5?one(t,[[0,1],[.3,.04],[.55+i*.08,.04],[.7+i*.08,1]]):1.2-pull*.75});return p});
  // ash: she sinks into her own robe until only the headdress is left, and rises somewhere else; strike 0.5
  A.ash_step=once(1,t=>{const k=one(t,[[0,0],[.42,1],[.56,1],[1,0]]),r=sin(t*5)*k;
   const p={body:{p:[0,-19*k,0]},torso:{r:[-22*k,40*k,r*4],s:1-.22*k},head:{r:[-24*k,-18*k,0]},arm_left:{r:[-20*k,0,62*k]},arm_right:{r:[-20*k,0,-62*k]},forearm_left:{r:[40*k,0,0]},forearm_right:{r:[40*k,0,0]},staff:{r:[0,0,18*k]},
    skirt_front:{r:[-48*k,0,0]},skirt_back:{r:[48*k,0,0]},skirt_left:{r:[0,0,-52*k]},skirt_right:{r:[0,0,52*k]},leg_left:{r:[72*k,0,0]},leg_right:{r:[72*k,0,0]}};
   eyes.forEach((e,i)=>p[e]={s:one(t,[[0,1],[.1+i*.025,.04],[.62+i*.025,.04],[.75+i*.025,1]])});return p});}
 m.anims=A;
 if(tier=='diamond')stream(m,'walk',V);if(tier=='iron')plant(m,'walk',V,.02,.46);
 for(const n of Object.keys(A)){if(n=='idle')stand(m,n);if(tier=='gold'&&(n=='drink'||n=='attack'))hang(m,n,'drum');heap(m,n);const own=tier=='iron'&&n=='walk';if(!own)clearStick(m,n);pendulum(m,n);if(!own)clearStick(m,n)}
 death(m)
}
let beaterHit=[0,0];
/** Blocks a second each walk is made for; a witch moves at about 2.7 and the game scales by at most 2. */
export const WALK={leather:2.2,gold:2.3,iron:2.3,diamond:2.5};
export function build(tier){const m=LOOKS.find(([n])=>n==tier.toUpperCase())[1]();rigParts(m,tier);solidGlow(m);
 if(tier=='gold'){const head=get(m,'beater').cubes.find(c=>c.name=='beater_head'),drum=get(m,'drum').cubes.find(c=>/drum_animal/.test(c.name));const a=reach(m,['beater'],mid(head),mid(drum).map((v,i)=>v+[-3,2,-3][i]),[-160,160]);beaterHit=a}
 folds(m);lights(m);animate(m,tier);fine(m,BUDGET[tier]);return m}

// ---------------- files, as install.sh copies them
export const SETTINGS=tier=>{const s={size:SIZE[tier],speeds:{walk:WALK[tier]},strikes:{attack:.45},tracking:{bone:'look',range:8,yaw:40,pitch:25}};
 // the model's own brew makes way for the potion the game draws in her hand
 s.parts=Object.fromEntries(['potion','splash_potion','lingering_potion'].map(i=>['holding_'+i,{hide:['vial']}]));
 if(tier=='iron'||tier=='diamond'){s.strikes.lesser_hex=1.5;s.parts.curse_touch={show:['curse_glow_left','curse_glow_right']}}
 if(tier=='diamond')Object.assign(s.strikes,{lantern_thread:1.5,ash_step:.5});return s};
function write(m,tier){const look='witch_'+tier,files={[`assets/looks/witch/${look}.json`]:JSON.stringify(SETTINGS(tier),null,2)+'\n',[`assets/geo/look/witch/${look}.geo.json`]:JSON.stringify(m.geo())+'\n',
  [`assets/textures/entity/look/witch/${look}.png`]:png(m.tw,m.th,m.tex),[`assets/textures/entity/look/witch/${look}_glowmask.png`]:png(m.tw,m.th,m.glow),[`assets/animations/look/witch/${look}.animation.json`]:JSON.stringify(m.gecko())+'\n',[`looks/witch/${look}.bbmodel`]:JSON.stringify(m.bbmodel())};
 for(const[f,d]of Object.entries(files)){fs.mkdirSync('out/'+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync('out/'+f,d)}
 fs.mkdirSync('../looks/witch',{recursive:true});fs.writeFileSync(`../looks/witch/${look}.bbmodel`,files[`looks/witch/${look}.bbmodel`]);fs.writeFileSync(`../looks/witch/${look}.json`,files[`assets/looks/witch/${look}.json`]);
 for(const[n,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys))if(b=='look'||!get(m,b)||Object.values(ch).flat().some(k=>[k[1]].flat().some(v=>!Number.isFinite(v))))throw Error(`${look} ${n} ${b}`);
 const near=m.bones.flatMap(b=>b.cubes).length,far=m.bones.filter(b=>!/_fine$/.test(b.name)).flatMap(b=>b.cubes).length;
 console.log(look,'cubes',near,'without fine',far,'bones',m.bones.length,'animations',Object.keys(m.anims).join(' '))}

// ---------------- frame strips
function strips(m,tier,dir){fs.mkdirSync(dir,{recursive:true});
 const quads=Model.prototype.quads;const fix=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
 m.quads=fix;const N=7,W=250,S={leather:4.6,gold:3.8,iron:3.5,diamond:2.8}[tier],H=Math.round({leather:52,gold:64,iron:68,diamond:90}[tier]*S);
 for(const[n,A]of Object.entries(m.anims)){const times=[...Array(N)].map((_,i)=>n=='attack'?[0,.15,.28,.38,.45,.62,.85][i]:+(A.length*i/(A.loop=='loop'?N:N-1)).toFixed(3));
  const rows=[[270,0],[215,8]].map(([yaw,pitch])=>{const o=new Uint8ClampedArray(W*N*H*4);times.forEach((t,i)=>{const c=new Uint8ClampedArray(W*H*4);scene(c,W,H,[{m,x:W/2/S,anim:n,t}],{yaw,pitch,scale:S,base:H-24,floor:[70,72,70]});text(c,W,`${n} ${t.toFixed(2)}`,W/2,H-18,2);
    for(let y=0;y<H;y++)o.set(c.subarray(y*W*4,(y+1)*W*4),(y*W*N+i*W)*4)});return o});
  stack(`${dir}/${tier}_${n}.png`,W*N,rows)}}
if(process.argv[1].endsWith('witch_tiers.mjs'))for(const t of Object.keys(SIZE)){const m=build(t);write(m,t);if(process.argv[2])strips(m,t,process.argv[2])}
