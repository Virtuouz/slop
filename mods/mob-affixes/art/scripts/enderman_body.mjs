// Moves the whole body of an enderman boss (#288). A clip says where the hips, chest, neck and head go and where hands
// and feet are in the world; elbows, knees and wrists follow from that, so that what stands on the ground stays there.
// The cloth is not drawn but swings: it hangs from the body, lags behind it and settles after it.
import{thin}from'./boss_kit.mjs';

// ---- vectors and turns (3 x 3, by rows)
const D=Math.PI/180;
export const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a.reduce((s,v,i)=>s+v*b[i],0);
const len=a=>Math.hypot(...a),unit=a=>{const l=len(a);return l<1e-9?[0,0,0]:mul(a,1/l)},cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x];
const lerp=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
const T=m=>[0,1,2].map(i=>m.map(r=>r[i])),on=(m,v)=>m.map(r=>dot(r,v)),times=(a,b)=>{const c=T(b);return a.map(r=>c.map(q=>dot(r,q)))};
const ONE=[[1,0,0],[0,1,0],[0,0,1]];
export const turn=([x,y,z])=>{const[a,b,c,d,e,f]=[Math.cos(x*D),Math.sin(x*D),Math.cos(y*D),Math.sin(y*D),Math.cos(z*D),Math.sin(z*D)];
 return times(times([[e,-f,0],[f,e,0],[0,0,1]],[[c,0,d],[0,1,0],[-d,0,c]]),[[1,0,0],[0,a,-b],[0,b,a]])};
/** The angles of a turn, by the way that is nearest to the last ones. */
function angles(m,was=[0,0,0]){const y=-Math.asin(clamp(m[2][0],-1,1)),x=Math.atan2(m[2][1],m[2][2]),z=Math.atan2(m[1][0],m[0][0]);
 const near=(v,w)=>v+360*Math.round((w-v)/360),two=[[x/D,y/D,z/D],[x/D+180,180-y/D,z/D+180]].map(a=>a.map((v,i)=>near(v,was[i])));
 const far=a=>a.reduce((s,v,i)=>s+Math.abs(v-was[i]),0);return far(two[0])<=far(two[1])+1e-6?two[0]:two[1]}
/** A frame along a direction, with its second axis toward the other one. */
const frame=(dir,side)=>{const a=unit(dir),b=unit(sub(side,mul(a,dot(side,a)))),c=cross(a,b);return T([a,b,c])};
const between=(from,to)=>{const a=unit(from),b=unit(to),v=cross(a,b),k=1/(1+Math.max(-.999,dot(a,b)));return T(ONE.map(e=>{const u=cross(v,e);return add(add(e,u),mul(cross(v,u),k))}))};
/** Part of the way from one turn to another. */
function blend(a,b,k){if(k<=0)return a;if(k>=1)return b;const d=times(b,T(a)),c=clamp((d[0][0]+d[1][1]+d[2][2]-1)/2,-1,1),w=Math.acos(c);if(w<1e-4)return a;
 const ax=unit([d[2][1]-d[1][2],d[0][2]-d[2][0],d[1][0]-d[0][1]]),C=Math.cos(w*k),S=Math.sin(w*k);
 const r=T(ONE.map(e=>add(add(mul(e,C),mul(cross(ax,e),S)),mul(ax,dot(ax,e)*(1-C)))));return times(r,a)}
const angleOf=m=>Math.acos(clamp((m[0][0]+m[1][1]+m[2][2]-1)/2,-1,1))/D;

// ---- curves
export const ease=u=>{u=clamp(u,0,1);return u*u*(3-2*u)};
/** From 0 at a to 1 at b and back to 0 at c, each way eased. */
export const swell=(t,a,b,c)=>ease((t-a)/(b-a))-ease((t-b)/(c-b));
/** A smooth curve through [time, value] keys that never overshoots. It rests where it turns and flows through the rest. */
function curve(ks,loop){const n=ks.length,t=ks.map(k=>k[0]),v=ks.map(k=>k[1]),dims=v[0].length;if(n==1)return()=>v[0];
 const h=t.slice(1).map((x,i)=>x-t[i]),m=v.map(()=>Array(dims).fill(0));
 for(let d=0;d<dims;d++){const s=h.map((x,i)=>(v[i+1][d]-v[i][d])/x);
  const at=(a,b,ha,hb)=>a*b<=0?0:3*(ha+hb)/((2*hb+ha)/a+(hb+2*ha)/b);
  for(let i=1;i<n-1;i++)m[i][d]=at(s[i-1],s[i],h[i-1],h[i]);
  if(loop)m[0][d]=m[n-1][d]=at(s[n-2],s[0],h[n-2],h[0])}
 return x=>{if(x<=t[0])return v[0];if(x>=t[n-1])return v[n-1];let i=1;while(t[i]<x)i++;const a=i-1,H=h[a],u=(x-t[a])/H,u2=u*u,u3=u2*u;
  return v[a].map((p,d)=>(2*u3-3*u2+1)*p+(u3-2*u2+u)*H*m[a][d]+(3*u2-2*u3)*v[i][d]+(u3-u2)*H*m[i][d])}}

const SIDES=[[1,'right'],[-1,'left']];
const point=(m,p)=>[0,1,2].map(i=>m[i*4]*p[0]+m[i*4+1]*p[1]+m[i*4+2]*p[2]+m[i*4+3]);

/**
 * m: the packed model. spec: palm, where each hand points at rest and where its palm looks; toe, how far in front of the
 * ankle the ground is touched; follow, how much a hand hangs from its forearm if a clip doesn't say; cloth, how fast it
 * swings, times a second, and how much of it hangs straight down whatever the body does; late, how long after the hips
 * each part sets off, in seconds.
 */
export function body(m,spec){
 const B=Object.fromEntries(m.bones.map(b=>[b.name,b])),P=n=>B[n].pivot;
 const drapes=m.bones.filter(b=>/^(mantle|waist)_/.test(b.name)&&b.cubes.length).map(b=>{const c=b.cubes.map(c=>c.from.map((v,i)=>v+c.size[i]/2)),mid=mul(c.reduce(add),1/c.length),d=sub(mid,b.pivot);
  return{name:b.name,parent:b.parent,pivot:b.pivot,rest:unit(d),long:len(d)*2,side:/side/.test(b.name),front:b.pivot[2]<=0,s:Math.sign(b.pivot[0])||0}});
 const limb=(a,b,c)=>{const A=P(a),E=P(b),W=P(c),axis=unit(sub(W,A)),v=sub(E,A);return{A,E,W,axis,a:len(v),b:len(sub(W,E)),pole:unit(sub(v,mul(axis,dot(v,axis))))}};
 const arms={},legs={};for(const[,n]of SIDES){arms[n]=limb('arm_'+n,'forearm_'+n,'hand_'+n);legs[n]=limb('leg_'+n,'shin_'+n,'foot_'+n)}
 const rest0=B.head.rotation,palm0=frame(...spec.palm);
 // the corners of what must stay above the ground
 m.pose=null;const corners={};
 for(const b of m.bones){if(/^(warn|heart|item|root)/.test(b.name))continue;const cubes=b.cubes;b.cubes=cubes.filter(c=>!/^(strand|shard|fray)/.test(c.name));
  if(b.cubes.length){const M=m.matrix(b),own=new Map(),all=m.bones.map(q=>[q,q.cubes]);for(const q of m.bones)if(q!=b)q.cubes=[];
   for(const q of m.quads())for(const v of q.p){const l=[0,1,2].map(i=>[0,1,2].reduce((s,j)=>s+M[j*4+i]*(v[j]-M[j*4+3]),0));own.set(l.map(x=>x.toFixed(2)).join(),l)}
   for(const[q,c]of all)q.cubes=c;corners[b.name]=[...own.values()]}
  b.cubes=cubes}
 const lowest=(names)=>{let low=1e9,where='';for(const n of names){const M=m.matrix(B[n]);for(const p of corners[n]){const y=M[4]*p[0]+M[5]*p[1]+M[6]*p[2]+M[7];if(y<low){low=y;where=n}}}return[low,where]};
 const floor=Math.min(0,lowest(Object.keys(corners).filter(n=>/^(foot|claws|thumb|hand)/.test(n)))[0]);

 const REST={sink:[0],hip:[0,0,0],hipR:[0,0,0],chest:[0,0,0],neck:[0,0,0],head:[0,0,0],gaze:[0,0,0,0],rift:[0],split:[0],eye:[1]};
 for(const[s,n]of SIDES){const k=n=='right'?'R':'L';Object.assign(REST,{['hand'+k]:arms[n].W,['palm'+k]:[...spec.palm[0],...spec.palm[1]],['hang'+k]:[spec.follow],['elbow'+k]:[0,0,0,0],['wrist'+k]:[0,0,0],
  ['foot'+k]:[0,0,0,0],['knee'+k]:[0,0,0,0],['sole'+k]:[0],['claws'+k]:[0],['thumb'+k]:[0]})}

 /** Every part of the body at one moment, from what a clip says. was: the angles of the moment before. */
 function solve(c,was,note){const o={},Rh=turn(c.hipR),hp=add(P('body'),c.hip),Rc=times(Rh,turn(c.chest));
  const atHip=p=>add(hp,on(Rh,sub(p,P('body')))),cp=atHip(P('torso')),atChest=p=>add(cp,on(Rc,sub(p,P('torso'))));
  const bone=(n,R,p)=>{const a=angles(R,was[n]);was[n]=a;o[n]=p?{r:a,p}:{r:a}};
  if(c.sink[0]||note.sunk){note.sunk=true;o.root={p:[0,c.sink[0],0]}}else o.root={p:[0,0,0]};o.body={p:c.hip,r:c.hipR};o.torso={r:c.chest};o.neck={r:c.neck};
  // gaze: how far the face is turned to look a way of its own, upright, whatever the neck does
  {const own=turn(add(rest0,c.head));let r=c.head;if(c.gaze[0]>1e-3){const a=angles(blend(own,times(T(times(Rc,turn(c.neck))),turn(c.gaze.slice(1))),c.gaze[0]),add(rest0,was.head??c.head));r=sub(a,rest0)}was.head=r;o.head={r}}
  // two bones from a joint to a place. The elbow lies toward hint; by itself, where it is at rest, and up and outward the
  // further the limb is from there, or it would flip over as the limb passes the direction it points in
  const hinge=(d,n)=>T([d,cross(n,d),n]);
  const two=(L,from,to,own,h,lift)=>{const v=sub(to,from),full=L.a+L.b-.05,d=clamp(len(v),Math.abs(L.a-L.b)+.5,full),ax=unit(v);if(len(v)-full>(note.short||0)){note.short=len(v)-full;note.at=note.t;note.limb=L}
   const away=Math.min(1,(1-dot(ax,L.axis))*2.5),hint=add(mul(add(own,mul(lift,away)),1-h[3]),mul(h.slice(0,3),h[3]));
   const along=(d*d+L.a*L.a-L.b*L.b)/(2*d),high=Math.sqrt(Math.max(0,L.a*L.a-along*along)),pole=unit(sub(hint,mul(ax,dot(hint,ax)))),n=cross(ax,pole),n0=cross(L.axis,L.pole),E=add(from,add(mul(ax,along),mul(pole,high)));
   const end=add(from,mul(ax,d));return[times(hinge(unit(sub(E,from)),n),T(hinge(unit(sub(L.E,L.A)),n0))),times(hinge(unit(sub(end,E)),n),T(hinge(unit(sub(L.W,L.E)),n0)))]};
  for(const[s,n]of SIDES){const k=n=='right'?'R':'L';
   {const L=legs[n],S=atHip(L.A),f=c['foot'+k],tip=[L.W[0],0,L.W[2]-spec.toe],up=turn([-f[3],0,0]),A=add(add(tip,[f[0],f[1],f[2]]),on(up,sub(L.W,tip)));
    const[U,V]=two(L,S,A,add(mul(on(Rh,L.pole),.4),mul(L.pole,.6)),c['knee'+k],[0,0,-.3]);bone('leg_'+n,times(T(Rh),U));bone('shin_'+n,times(T(U),V));bone('foot_'+n,times(T(V),blend(up,V,c['sole'+k][0])))}
   {const L=arms[n],S=atChest(L.A),[U,V]=two(L,S,c['hand'+k],add(mul(on(Rc,L.pole),.5),mul(L.pole,.5)),c['elbow'+k],[s*.7,.9,0]);bone('arm_'+n,times(T(Rc),U));bone('forearm_'+n,times(T(U),V));
    const q=c['palm'+k];let H=times(frame(q.slice(0,3),q.slice(3)),T(palm0));H=blend(H,times(V,turn(c['wrist'+k])),c['hang'+k][0]);
    // a wrist only bends so far
    let w=times(T(V),H);const bent=angleOf(w);if(bent>spec.wrist)w=blend(ONE,w,spec.wrist/bent);bone('hand_'+n,w)}
   o['claws_'+n]={r:[c['claws'+k][0],0,0]};o['thumb_'+n]={r:[-.6*c['thumb'+k][0],-.4*c['thumb'+k][0]*s,0]};
   o['rift_'+n]={p:[s*c.rift[0],0,0]};o['head_'+n]={p:[s*c.split[0],0,0]}}
  o.chest_eye={s:c.eye[0]};return{o,Rc,Rh,atChest,atHip}}

 /** The cloth over a whole clip: springs that hang from the body. Returns the angles at every step of 1/60 s. */
 function swing(frames,loop){const dt=1/60,sub4=4,out=Object.fromEntries(drapes.map(d=>[d.name,[]])),w=2*Math.PI*spec.cloth.pace,z=.32;
  for(const d of drapes){const rig=frames.map(f=>{const R=d.parent=='torso'?f.Rc:f.Rh,p=(d.parent=='torso'?f.atChest:f.atHip)(d.pivot);return{R,p,aim:unit(add(mul(on(R,d.rest),1-spec.cloth.hang),mul(d.rest,spec.cloth.hang)))}});
   const N=rig.length-1,local=(u,R)=>{const v=on(T(R),u);const a=angles(between(d.rest,v));let[x,,q]=a;
     const soft=(v,lo,hi)=>v>hi?hi+4*Math.tanh((v-hi)/12):v<lo?lo-4*Math.tanh((lo-v)/12):v;
     if(d.side)return[soft(x,-30,30),0,d.s*soft(d.s*q,-3,64)];return[d.front?soft(x,-3,62):-soft(-x,-3,72),0,soft(q,-22,22)]};
   let u=rig[0].aim,v=[0,0,0];const run=(from,to,put)=>{for(let i=from;i<=to;i++){const j=loop?((i%N)+N)%N:clamp(i,0,N),g=k=>rig[loop?((k%N)+N)%N:clamp(k,0,N)];
     const acc=mul(add(sub(g(i+1).p,mul(g(i).p,2)),g(i-1).p),1/dt/dt),a=len(acc),pull=mul(acc,Math.min(1,spec.cloth.most/(a+1e-6))*-.55/d.long);
     for(let s=0;s<sub4;s++){const aim=lerp(g(i-1).aim,g(i).aim,(s+1)/sub4),f=add(add(mul(sub(aim,u),w*w),mul(v,-2*z*w)),pull);v=add(v,mul(f,dt/sub4));u=unit(add(u,mul(v,dt/sub4)))}
     if(put)out[d.name][j]=local(u,g(j).R)}};
   if(loop){run(-3*N,-1);run(0,N-1,true);out[d.name][N]=out[d.name][0]}
   else{run(0,N,true);const a=local(rig[0].aim,rig[0].R),b=local(rig[N].aim,rig[N].R),ks=out[d.name];
    // it has come to rest by the time the clip ends, so the next one takes over without a jerk
    for(let i=0;i<=N;i++){const e=ease((N-i)*dt/.4),s=ease(i*dt/.1);ks[i]=lerp(lerp(b,ks[i],e),a,1-s)}}}
  return out}

 const LATE={hip:0,hipR:.2,chest:.5,neck:.8,head:1,gaze:1,split:.9,rift:.6,eye:.8,claws:.35,thumb:.35};
 const HANDS=[['R',['hand_right','claws_right','thumb_right']],['L',['hand_left','claws_left','thumb_left']]].map(([k,n])=>[k,n.filter(b=>corners[b])]).map(([k,n])=>[k,n,lowest(n)[0]]),HEAD=['head_right','head_left'];
 /**
  * A clip from poses. Each pose is {t, part: value}, and a part it leaves out goes on to the next pose that has it. from
  * and to: other poses than standing to begin and end in. The hips lead by the time spec.late, unless late says
  * otherwise, and everything that hangs on them comes after; hands and feet are where they are said to be, on time.
  * own(t, c): adds to it afterwards. extra(t): bones that only this body has.
  */
 function clip(length,poses,{loop='once',from,to,late=spec.late,own,steps,extra}={}){
  const cyclic=loop=='loop',tracks={};poses=[...poses].sort((a,b)=>a.t-b.t);
  for(const k of Object.keys(REST)){let ks=poses.filter(p=>p[k]!==undefined).map(p=>[p.t,[p[k]].flat()]);if(!ks.length)ks=[[0,from?.[k]!==undefined?[from[k]].flat():REST[k]]];
   if(!cyclic){if(ks[0][0]>0)ks.unshift([0,[from?.[k]??REST[k]].flat()]);if(ks.at(-1)[0]<length&&(to!==null))ks.push([length,[to?.[k]??REST[k]].flat()])}
   else if(ks.at(-1)[0]<length)ks.push([length,ks[0][1]]);
   tracks[k]=curve(ks,cyclic)}
  const at=t=>{const lead=cyclic?1:Math.min(1,t/.25)*Math.min(1,(length-t)/.25),c={};
   for(const k of Object.keys(REST)){const l=LATE[k]??LATE[k.replace(/[RL]$/,'')];let u=t;if(l!==undefined){u=t+(.5-l)*2*late*ease(lead);if(cyclic)u=((u%length)+length)%length}c[k]=tracks[k](u).slice()}
   own?.(t,c);return c};
  // knees that can't reach bring the hips down
  const reachable=c=>{for(let j=0;j<4;j++){let need=0;for(const[,n]of SIDES){const k=n=='right'?'R':'L',L=legs[n],R=turn(c.hipR),S=add(add(P('body'),c.hip),on(R,sub(L.A,P('body')))),f=c['foot'+k],tip=[L.W[0],0,L.W[2]-spec.toe],A=add(add(tip,f.slice(0,3)),on(turn([-f[3],0,0]),sub(L.W,tip)));
    const v=sub(S,A),full=L.a+L.b-.12,flat=Math.hypot(v[0],v[2]);if(len(v)>full&&flat<full)need=Math.max(need,v[1]-Math.sqrt(full*full-flat*flat))}if(need<1e-3)break;c.hip[1]-=need}return c};
  // fingers and chin touch the ground instead of going through it
  const settle=(c,was,note)=>{const old=structuredClone(was);let f;for(let j=0;j<9;j++){f=solve(c,j?Object.assign(was,structuredClone(old)):was,note);if(c.sink[0]<-1)break;m.pose=f.o;let ok=true;
    for(const[k,n,rest]of HANDS){const low=lowest(n)[0]-Math.min(rest,0);if(low<-.05){c['hand'+k][1]-=low;ok=false}}
    const chin=lowest(HEAD)[0];if(chin<.1){c.neck[0]+=(.4-chin)*1.1;ok=false}if(ok)break}m.pose=null;return f};
  const N=Math.round(length*60),grid=[...Array(N+1)].map((_,i)=>length*i/N),was={},note={},frames=[],keys={};
  for(const t of grid){note.t=+t.toFixed(2);const c=reachable(at(t));frames.push(settle(c,was,note))}
  if(extra)grid.forEach((t,i)=>Object.assign(frames[i].o,extra(t)));
  const cloth=swing(frames,cyclic);
  grid.forEach((t,i)=>{const o=frames[i].o;for(const d of drapes)o[d.name]={r:cloth[d.name][i]};
   // cloth lies on the ground instead of going through it
   m.pose=o;for(const d of drapes){for(let j=0;j<24&&o.root.p[1]>-1&&lowest([d.name])[0]<.2;j++){
     // the way that lifts it most, or on a body that lies on its side it would be pushed further down
     const r=o[d.name].r,ways=[[d.front?3:-3,0,0],[0,0,(d.s||1)*3],[0,0,-(d.s||1)*3],[d.front?-3:3,0,0]].map(w=>{o[d.name].r=add(r,w);return[lowest([d.name])[0]-(w[d.side?2:0]?0:.15),o[d.name].r]});o[d.name].r=ways.reduce((a,b)=>b[0]>a[0]+.02?b:a)[1]}}});
  // what the ground did to one moment is spread over its neighbours
  for(const d of drapes)for(let pass=0;pass<3;pass++){const r=frames.map(f=>f.o[d.name].r);frames.forEach((f,i)=>{if(cyclic||i&&i<N){const a=r[i?i-1:N-1],b=r[i<N?i+1:1];f.o[d.name].r=r[i].map((v,k)=>(a[k]+2*v+b[k])/4)}})}
  m.pose=null;
  grid.forEach((t,i)=>{for(const[b,ch]of Object.entries(frames[i].o))for(const[c,v]of Object.entries(ch))((keys[b]??={})[c]??=[]).push([+t.toFixed(4),c=='s'?+v.toFixed(4):v.map(x=>+x.toFixed(2))])});
  for(const[b,ch]of Object.entries(keys))for(const c of Object.keys(ch))ch[c]=thin(ch[c],c=='s'?.01:c=='p'?.06:/^(mantle|waist)/.test(b)?.9:/^(leg|shin|foot|arm|forearm|hand|body|torso)/.test(b)?.18:.5);
  if(note.short>.6)console.log(m.id,(note.limb==arms.right||note.limb==arms.left?'hand':'foot')+(note.limb.A[0]>0?'R':'L'),'falls short by',note.short.toFixed(1),'at',note.at,'of',length);
  return{length,loop,keys,...(steps&&{steps}),at:t=>reachable(at(t))}}

 /** Where a point of a bone is while the body is in a pose. */
 const where=(pose,n,p=P(n))=>{const c={...structuredClone(REST),...structuredClone(pose)};for(const k of['rift','split','eye','sink'])c[k]=[c[k]].flat();m.pose=solve(c,{},{}).o;const q=point(m.matrix(B[n]),p);m.pose=null;return q};
 return{clip,solve,where,REST,arms,legs,corners,lowest,floor,bones:B,point:(n,p=P(n))=>point(m.matrix(B[n]),p)}}
