// Eight planted feet under a body that may lean, turn, roll and leave the ground. The body is posed first. Each leg
// is then solved in the world, so a foot stays where it stands whatever the body does. See spider_boss_anims.mjs.
const RAD=Math.PI/180,D=180/Math.PI;
export const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k);
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1));
const cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x],mix=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
// ---- 3 by 3 turns as rows, and 3 by 4 matrices as flat lists like the Model's
const transpose=M=>[0,1,2].map(i=>M.map(r=>r[i])),times=(A,B)=>A.map(r=>[0,1,2].map(j=>r[0]*B[0][j]+r[1]*B[1][j]+r[2]*B[2][j])),turn=(M,v)=>M.map(r=>dot(r,v));
export const rotation=([x,y,z])=>{const a=Math.cos(x*RAD),b=Math.sin(x*RAD),c=Math.cos(y*RAD),d=Math.sin(y*RAD),e=Math.cos(z*RAD),f=Math.sin(z*RAD);
 return[[e*c,e*d*b-f*a,e*d*a+f*b],[f*c,f*d*b+e*a,f*d*a-e*b],[-d,c*b,c*a]]};
/** The angles of a turn, in the way of writing them that lies nearest to the last ones: they are blended in between. */
function angles(M,last=[0,0,0]){const y=Math.asin(clamp(-M[2][0],-1,1))*D,one=[Math.atan2(M[2][1],M[2][2])*D,y,Math.atan2(M[1][0],M[0][0])*D],two=[one[0]+180,180-y,one[2]+180];
 const near=v=>v.map((a,i)=>a-360*Math.round((a-last[i])/360)),far=v=>v.reduce((n,a,i)=>n+Math.abs(a-last[i]),0),[a,b]=[near(one),near(two)];return far(a)<=far(b)?a:b}
const cat=(a,b)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<4;j++)r.push(a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0));return r};
const at=(m,v)=>[0,4,8].map(i=>m[i]*v[0]+m[i+1]*v[1]+m[i+2]*v[2]+m[i+3]);
/** A turn about a point that also moves by p, with a size of its own along each axis. */
const place=(pivot,p,r,s=1)=>{const R=rotation(r),S=Array.isArray(s)?s:[s,s,s],o=add(pivot,p),m=[];for(let i=0;i<3;i++){const row=R[i].map((v,j)=>v*S[j]);m.push(...row,o[i]-dot(row,pivot))}return m};
const linear=m=>[[m[0],m[1],m[2]],[m[4],m[5],m[6]],[m[8],m[9],m[10]]];
const back=(m,v)=>{const L=linear(m),k=dot(L[0],L[0]);return mul(turn(transpose(L),sub(v,[m[3],m[7],m[11]])),1/k)};

/** A value, or a list of them, through [time, value] points: never past them, and only resting where it turns back. */
export const flow=(...ks)=>{const n=ks.length,T=ks.map(k=>k[0]),many=Array.isArray(ks[0][1]),V=ks.map(k=>[k[1]].flat()),w=V[0].length;
 const slope=V.map((_,i)=>[...Array(w)].map((_,c)=>{if(!i||i==n-1)return 0;const a=(V[i][c]-V[i-1][c])/(T[i]-T[i-1]),b=(V[i+1][c]-V[i][c])/(T[i+1]-T[i]);return a*b<=0?0:2*a*b/(a+b)}));
 return t=>{let v;if(t<=T[0])v=V[0];else if(t>=T[n-1])v=V[n-1];else{const i=T.findIndex(x=>x>t)-1,h=T[i+1]-T[i],u=(t-T[i])/h,q=u*u,c=q*u;
   v=V[i].map((a,k)=>a*(2*c-3*q+1)+slope[i][k]*h*(c-2*q+u)+V[i+1][k]*(3*q-2*c)+slope[i+1][k]*h*(c-q))}return many?v:v[0]}};
export const ease=u=>(u=clamp(u,0,1),u*u*(3-2*u));

/** What stays out of the checks: light, silk that hangs down, and what is only shown now and then. */
const SOFT=/^(hair|strand|silk|thread|cocoon|curl|shell|arm|palm|finger|trapped|parcel|warn|core|vein|stake|hand)/,GONE=/^(pod|wisps|shred|shell|warn|gape$|cocoon_|hand)|_tip$/;

export function rig(m){
 const star=m.id.endsWith('star'),bones=new Map(m.bones.map(b=>[b.name,b])),legs=Object.keys(m.rest),isLeg=n=>legs.some(l=>n==l||n==l+'_lower'||n==l+'_foot');
 const seg=Object.fromEntries(legs.map(n=>{const l=m.rest[n],u=l.dir,P=p=>[dot(sub(p,l.hip),u),p[1]-l.hip[1]],[k,j,f]=[l.knee,l.joint,l.foot].map(P),ang=(a,b)=>Math.atan2(b[1]-a[1],b[0]-a[0]),L=(a,b)=>Math.hypot(b[0]-a[0],b[1]-a[1]);
  return[n,{L:[L([0,0],k),L(k,j),L(j,f)],A:[ang([0,0],k),ang(k,j),ang(j,f)],F0:transpose([u,[0,1,0],cross(u,[0,1,0])])}]}));
 /** Every bone's place for a pose, as the game draws it. */
 function world(pose){const W=new Map(),of=n=>{let w=W.get(n);if(w)return w;const b=bones.get(n),P=pose?.[n]??{};let s=P.s??1;if(n=='strand')s=[1,s,1];
   w=place(b.pivot,P.p??[0,0,0],add(b.rotation,P.r??[0,0,0]),s);if(b.parent)w=cat(of(b.parent),w);W.set(n,w);return w};for(const b of m.bones)of(b.name);return W}
 const corners=b=>b.cubes.flatMap(c=>{const M=place(c.pivot,[0,0,0],c.rotation);return[...Array(8)].map((_,i)=>at(M,c.from.map((v,k)=>i>>k&1?v+c.size[k]+c.inflate:v-c.inflate)))});
 const hard=m.bones.filter(b=>!isLeg(b.name)&&!GONE.test(b.name)).map(b=>[b.name,corners({cubes:b.cubes.filter(c=>!SOFT.test(c.name))})]).filter(b=>b[1].length);
 const inKnot=n=>{for(let b=bones.get(n);b;b=bones.get(b.parent))if(b.name=='lift')return true;return false},knotted=hard.filter(([n])=>inKnot(n));
 const lowest=(W,list=hard)=>{let y=1e9,who='';for(const[n,ps]of list){const w=W.get(n);for(const p of ps){const h=w[4]*p[0]+w[5]*p[1]+w[6]*p[2]+w[7];if(h<y){y=h;who=n}}}return[y,who]};

 /** One leg, to put its foot at T. tip bends the claw up from how it stands. up: which way the knee goes. */
 function solve(n,W,T,{tip=0,up=[0,1,0],s=1}){const l=m.rest[n],{L,A,F0}=seg[n],Bw=W.get('body'),B=linear(Bw),size=len([B[0][0],B[1][0],B[2][0]]),R=B.map(r=>mul(r,1/size));
  const H=at(Bw,l.hip),k=size*s,to=sub(T,H);up=unit(up);let e=sub(to,mul(up,dot(to,up)));const out=turn(R,l.dir);
  // straight over its hip a leg has no plane of its own: it keeps the one it stands in
  if(len(e)<1)e=sub(out,mul(up,dot(out,up)));e=unit(e);
  const x=dot(to,e)/k,y=dot(to,up)/k;let a3=A[2]+tip*RAD,J,d;const straight=Math.atan2(y,x),reach=L[0]+L[1]-.35;
  const joint=a=>[x-Math.cos(a)*L[2],y-Math.sin(a)*L[2]];J=joint(a3);d=Math.hypot(...J);
  // too far: the claw gives first, no more than it must
  let short=0;if(d>reach){let lo=0,hi=1;const w=Math.atan2(Math.sin(straight-a3),Math.cos(straight-a3));if(Math.hypot(...joint(straight))>reach)short=Math.hypot(...joint(straight))-reach;
   for(let i=0;i<30;i++){const q=(lo+hi)/2;Math.hypot(...joint(a3+w*q))>reach?lo=q:hi=q}a3+=w*hi;J=joint(a3);d=Math.min(reach,Math.hypot(...J))}
  d=Math.max(d,Math.abs(L[0]-L[1])+1);
  const a1=Math.atan2(J[1],J[0])+Math.acos(clamp((L[0]**2+d*d-L[1]**2)/(2*L[0]*d),-1,1)),K=[Math.cos(a1)*L[0],Math.sin(a1)*L[0]],a2=Math.atan2(J[1]-K[1],J[0]-K[0]);
  const F=transpose([e,up,cross(e,up)]),world_=(a,i)=>{const t=a-A[i],c=Math.cos(t),q=Math.sin(t);return times(times(F,[[c,-q,0],[q,c,0],[0,0,1]]),transpose(F0))};
  const W1=world_(a1,0),W2=world_(a2,1),W3=world_(a3,2);return{turns:[times(transpose(R),W1),times(transpose(W1),W2),times(transpose(W2),W3)],short}}

 const C=m.C,HUB=star?108+(m.C-86):0,STRAND=10;
 /** pose: {root, body: {p, r, s}, drop, knot: {p, r}, feet: {leg: {w, l, k, tip, up, s}}, bones}. A foot goes w from where it
  * stands, or, as far as k says, stays l from there on the body itself. knot: from where it hangs, in the world. */
 function resolve(P,last,name,t){const out={...P.bones};out.root={p:[0,0,0],r:[0,0,0],s:1,...P.root};out.body={p:[0,0,0],r:[0,0,0],...P.body};
  let W=world(out);
  if(!P.free){const[y]=lowest(W);if(!star&&P.lie!==undefined){out.root.p=add(out.root.p,[0,(.3-y)*P.lie+Math.max(0,.3-y)*(1-P.lie)+(P.lift??0),0]);W=world(out)}else if(!star&&y<.3){out.body.p=add(out.body.p,[0,.3-y,0]);W=world(out)}}
  if(star){const drop=P.drop??0,K=P.knot??{},lift=cat(W.get('body'),[1,0,0,0,0,1,0,-drop,0,0,1,0]),R=rotation(K.r??[0,0,0]),hangs=out.shell?['abdomen','head','shell']:['abdomen','head'];let c=add([0,C-drop,0],K.p??[0,0,0]);const M=v=>add(c,turn(R,sub(v,[0,C,0])));
   // the knot hangs: it doesn't lean with the hub
   const Lr=transpose(linear(lift)),r=times(Lr,R);
   const put=()=>{for(const b of hangs){const v=bones.get(b).pivot;out[b]={...out[b],p:sub(back(lift,M(v)),v),r:angles(r,last[b]?.r)}}};put();
   // it rests on the ground and doesn't sink in. The game lowers `lift`, so that has to be in the pose here
   const[y]=lowest(world({...out,lift:{p:[0,-drop,0]}}),knotted);if(y<.3){c=add(c,[0,.3-y,0]);put()}
   const d=sub(back(W.get('body'),M([0,HUB-STRAND,0])),[0,HUB,0]),L=len(d);out.strand={s:Math.max(.5,L/STRAND+Math.min(1,drop/10)*.25),r:[-Math.atan2(d[2],-d[1])*D,0,Math.asin(clamp(d[0]/L,-1,1))*D]};}
  const stand=again=>{const Bw=W.get('body');
  for(const n of legs){const f=P.feet?.[n]??{},l=m.rest[n],w=add(l.foot,f.w??[0,0,0]),T=mix(w,at(Bw,add(l.foot,f.l??[0,0,0])),f.k??0);
   if(!P.free)T[1]=Math.max(T[1],l.foot[1]+(f.k>0?30*f.k*Math.max(.03,1-f.k):0)); // a foot that changes from ground to body leaves it
   const up=mix([0,1,0],turn(linear(Bw),[0,1,0]),f.up??0),{turns,short}=solve(n,W,T,{tip:f.tip,up,s:f.s});
   if(short>.3&&!(f.k>0)&&!(f.w?.[1]>1))throw Error(`${m.id} ${name} ${t}: ${n} is ${short.toFixed(1)} too short`);
   ['','_lower','_foot'].forEach((q,i)=>{out[n+q]={r:angles(turns[i],last[n+q]?.r)};if(!i&&(f.s||P.scaled))out[n].s=f.s??1});}
   // lying down, she may roll over her legs, but they don't sink in
   if(P.lie!==undefined&&!again){const X=world(out),low=Math.min(...legs.flatMap(n=>joints(X,n).slice(1).map((q,i)=>q[1]-(P.feet?.[n]?.k>0?[3.4,2.6,.8][i]:-9))));if(low<0){out.root.p=add(out.root.p,[0,-low,0]);W=world(out);stand(true)}}};
  stand();return out}
 const thin=(ks,tol)=>{const near=(a,b)=>{for(let i=a+1;i<b;i++){const[t,v]=ks[i],k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),x=[ks[a][1]].flat(),y=[ks[b][1]].flat();if([v].flat().some((q,j)=>Math.abs(x[j]+(y[j]-x[j])*k-q)>tol))return false}return true};
  const o=[ks[0]];let a=0;for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;o.push(ks[a])}if(ks.length>1)o.push(ks.at(-1));return o};
 /** Samples a move into keys. always: what it must set back to rest because other moves use it. */
 function bake(name,length,loop,pose,{always=[],only}={}){const N=Math.ceil(length*(loop=='loop'?60:120)-1e-6),keys={};let last={};
  for(let i=0;i<=N;i++){const t=+(length*i/N).toFixed(4),P=only?{...pose(t).bones}:resolve(pose(t),last,name,t);last=P;
   if(!only)for(const b of always){P[b]={p:[0,0,0],r:[0,0,0],s:1,...P[b]}}
   for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){if(![v].flat().every(Number.isFinite))throw Error(`${m.id} ${name} ${b} ${c} ${t}`);((keys[b]??={})[c]??=[]).push([t,v])}}
  const leg=b=>isLeg(b);
  for(const[b,ch]of Object.entries(keys))for(const c of Object.keys(ch)){if(ch[c].length!=N+1)throw Error(`${m.id} ${name}: ${b} ${c} comes and goes`);ch[c]=thin(ch[c],c=='s'?.004:leg(b)||b=='body'||b=='root'?(star?.018:.03):c=='p'?.08:.2);
   if(ch[c].length==2&&JSON.stringify(ch[c][0][1])==JSON.stringify(ch[c][1][1]))ch[c].pop()}
  return{length,loop,keys}}

 // ---- checks, on the keys as the game plays them
 const shapes=m.bones.filter(b=>!GONE.test(b.name)&&!isLeg(b.name)).flatMap(b=>b.cubes.filter(c=>!SOFT.test(c.name)&&c.name!='gape'&&c.name!='tooth').map(c=>({b:b.name,name:c.name,M:place(c.pivot,[0,0,0],c.rotation),c})));
 /** How deep a point is inside the body's boxes, and which. */
 function inside(W,p,pad){let deep=0,who='';for(const{b,name,M,c}of shapes){const q=back(M,back(W.get(b),p)),d=Math.min(...q.map((v,i)=>Math.min(v-c.from[i],c.from[i]+c.size[i]-v)))+pad;if(d>deep){deep=d;who=name}}return[deep,who]}
 const between=(p1,q1,p2,q2)=>{const d1=sub(q1,p1),d2=sub(q2,p2),r=sub(p1,p2),a=dot(d1,d1),e=dot(d2,d2),f=dot(d2,r),c=dot(d1,r),b=dot(d1,d2),n=a*e-b*b;
  let s=n>1e-9?clamp((b*f-c*e)/n,0,1):0,t=(b*s+f)/e;if(t<0){t=0;s=clamp(-c/a,0,1)}else if(t>1){t=1;s=clamp((b-c)/a,0,1)}return len(sub(add(p1,mul(d1,s)),add(p2,mul(d2,t))))};
 const joints=(W,n)=>{const l=m.rest[n];return[at(W.get(n),l.hip),at(W.get(n+'_lower'),l.knee),at(W.get(n+'_foot'),l.joint),at(W.get(n+'_foot'),l.foot)]};
 /** speed: how fast the ground goes by, in units a second. drop: how far the game has the Maw's knot down. */
 function check(name,{speed=0,from=0,drop,body=true,rakes={}}={}){const A=m.anims[name],R={slide:0,floor:1e9,foot:1e9,cross:1e9,body:0},stood={};
  const quiet=[];let prev;
  for(let i=0;i<=A.length*120+1e-6;i++){const t=i/120,pose=m.sample(name,t);if(drop)pose.lift={p:[0,-drop(t),0]};const W=world(pose);if(t<from)continue;
   const J=Object.fromEntries(legs.map(n=>[n,joints(W,n)])),big=len([W.get('root')[0],W.get('root')[4],W.get('root')[8]]);
   for(const n of legs){const f=J[n][3],y=m.rest[n].foot[1];if(f[1]-y<R.foot){R.foot=f[1]-y;R.footAt=n+' '+t.toFixed(2)}
    const[rake,out]=rakes[n]??[1,0];if(t>=rake-.02&&t<=out+.02)delete stood[n];else if(f[1]<y+.06){const g=[f[0],f[2]-speed*t],s=stood[n]??=g,d=Math.hypot(g[0]-s[0],g[1]-s[1]);if(d>R.slide){R.slide=d;R.slideAt=n+' '+t.toFixed(2)}}else delete stood[n]}
   const low=lowest(W);if(low[0]<R.floor){R.floor=low[0];R.floorAt=low[1]+' '+t.toFixed(2)}
   if(i%4==0&&big>.95){for(let a=0;a<legs.length;a++)for(let b=a+1;b<legs.length;b++)for(let x=0;x<3;x++)for(let y=0;y<3;y++){if(x+y<2)continue;const d=between(J[legs[a]][x],J[legs[a]][x+1],J[legs[b]][y],J[legs[b]][y+1]);if(d<R.cross){R.cross=d;R.crossAt=`${legs[a]}.${x} ${legs[b]}.${y} ${t.toFixed(2)}`}}
    if(body)for(const n of legs)for(let x=1;x<3;x++)for(let u=x==1?.15:0;u<=1;u+=.1){const[d,who]=inside(W,mix(J[n][x],J[n][x+1],u),star?.6:1);if(d>R.body){R.body=d;R.bodyAt=`${n}.${x} ${who} ${t.toFixed(2)}`}}}
   const now=[...legs.flatMap(n=>[J[n][1],J[n][3]]),at(W.get('abdomen'),add(bones.get('abdomen').pivot,[0,8,20])),at(W.get('head'),add(bones.get('head').pivot,[0,8,-12]))];
   quiet.push(now);}
  // the quietest tenth of a second: nothing may stand dead still
  R.still=1e9;for(let i=0;i+12<quiet.length;i++){let far=0;for(let k=1;k<=12;k++)quiet[i].forEach((p,j)=>far=Math.max(far,len(sub(p,quiet[i+k][j]))));if(far<R.still){R.still=far;R.stillAt=(i/120+from).toFixed(2)}}
  return R}
 /** The farthest any corner of the body or a leg's joint jumps between two moves. */
 function join(a,t,b,u=0,down=0){const P=m.sample(a,t),Q=m.sample(b,u);if(star)P.lift=Q.lift={p:[0,-down,0]};const X=world(P),Y=world(Q);let far=0,who='';for(const[n,ps]of hard)for(const p of ps){const d=len(sub(at(X.get(n),p),at(Y.get(n),p)));if(d>far){far=d;who=n}}
  for(const n of legs)joints(X,n).forEach((p,i)=>{const d=len(sub(p,joints(Y,n)[i]));if(d>far){far=d;who=n+'.'+i}});
  for(const n of Object.keys(m.anims[a].keys))if(!GONE.test(n)&&!m.anims[b].keys[n])throw Error(`${m.id} ${b} leaves out ${n} of ${a}`);return[far,who]}
 return{bake,check,join,world,joints,lowest,legs,star,bones}}
