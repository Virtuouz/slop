// Celophane's animations, made in concept units before the model is written at true size. She hardly moves from her
// place. Every clip plays alone and, unless it holds or vanishes, ends where she started.
//  idle, walk                       hovering; a slow drift (she never walks; the turn is the renderer's)
//  weak_start, weak, weak_end        she bows to the ground, breathes there with her face in reach, and rises
//  arm_in_*, arm_held_*, arm_out_*  one arm into a crack beside her, up to the elbow (celophane_arm comes out above)
//  weak_hurt                        a hit while she is down
//  lightning_left, lightning_right   a quick strike: one hand up, light between the fingers, snapped down
//  spawn, beam_charge, beam_fire, beam_end, face_open, hurt, phase, farewell, death
//  doom*, bowed                     the cast with raised hands and what happens to it (celophane_doom.mjs)
import{doomClips}from'./celophane_doom.mjs';
import{h2,add,sub,mul,dot,unit,cross,lerp,ease,angles,euler,mm,T,mv,frame,turn}from'./celophane_lib.mjs';

/** Leaves out the samples that playing straight from the one before to a later one gives anyway. */
export function thin(ks,tol){const near=(a,b)=>ks.slice(a+1,b).every(([t,v])=>{const k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),from=[ks[a][1]].flat(),to=[ks[b][1]].flat();return[v].flat().every((x,j)=>Math.abs(from[j]+(to[j]-from[j])*k-x)<=tol)});
 const out=[ks[0]];let a=0;for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;out.push(ks[a])}if(ks.length>1)out.push(ks.at(-1));return out}
/** Samples pose(t, prev) -> {bone: {r|p|s}} into keys. */
export function clip(m,len,loop,pose,rate=20){const N=Math.ceil(len*rate-1e-6),keys={},times=[...Array(N+1)].map((_,i)=>+(len*i/N).toFixed(4)),poses=times.map(pose),all={};
 for(const now of poses)for(const[b,ch]of Object.entries(now))for(const c of Object.keys(ch))(all[b]??=new Set()).add(c);
 // a channel a pose leaves out is at rest there
 for(const[b,cs]of Object.entries(all))for(const c of cs){let last=[0,0,0];(keys[b]??={})[c]=poses.map((now,i)=>{let x=now[b]?.[c]??(c=='s'?1:[0,0,0]);
   if(c=='r')x=last=x.map((a,k)=>a+360*Math.round((last[k]-a)/360));return[times[i],Array.isArray(x)?x.map(q=>+q.toFixed(2)):+x.toFixed(3)]})}
 m.pose=null;
 for(const[b,ch]of Object.entries(keys))for(const c of Object.keys(ch)){const loose=/^spark_/.test(b);ch[c]=thin(ch[c],c=='s'?loose?.08:.005:c=='p'?loose?.25:.1:.25);
  // a channel that never leaves rest is left out
  if(ch[c].every(([,v])=>c=='s'?v==1:v.every(x=>Math.abs(x)<.02)))delete ch[c]}
 for(const b of Object.keys(keys))if(!Object.keys(keys[b]).length)delete keys[b];
 return{length:len,loop,keys}}
/** The turn about an axis. */
const spinAbout=(axis,deg)=>{const[x,y,z]=unit(axis),c=Math.cos(deg*Math.PI/180),s=Math.sin(deg*Math.PI/180),C=1-c;
 return[[c+x*x*C,x*y*C-z*s,x*z*C+y*s],[y*x*C+z*s,c+y*y*C,y*z*C-x*s],[z*x*C-y*s,z*y*C+x*s,c+z*z*C]]};
const slerp=(a,b,u)=>{const w=Math.acos(Math.max(-1,Math.min(1,dot(a,b))));return w<1e-3?b:add(mul(a,Math.sin((1-u)*w)/Math.sin(w)),mul(b,Math.sin(u*w)/Math.sin(w)))};

export function animate(m,{ARM,CHAINS}){
 const SIDES=[[-1,'left'],[1,'right']];
 const P=b=>m.bones.find(q=>q.name==b),at=(b,p)=>{const M=m.matrix(P(b));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const G=b=>{const M=m.matrix(P(b));return[0,1,2].map(i=>[M[i*4],M[i*4+1],M[i*4+2]])};
 /** The turn keys that give bone b the orientation G_, under its parent as posed now. */
 const toward=(b,G_)=>sub(angles(mm(T(G(P(b).parent)),G_)),P(b).rotation).map(a=>a-360*Math.round(a/360));
 /** Sets bone b, a share w of the way from rest to the orientation G_. */
 const set=(now,b,G_,w=1)=>{m.pose=now;(now[b]??={}).r=mul(toward(b,G_),w)};
 const R=(now,b,v)=>{(now[b]??={}).r=add(now[b]?.r??[0,0,0],v)},mv_=(now,b,v)=>{(now[b]??={}).p=add(now[b]?.p??[0,0,0],v)},sc=(now,b,v)=>{(now[b]??={}).s=v};
 const fingers=(now,n,fn)=>ARM[n].fingers.forEach((F,i)=>F.names.forEach((b,j)=>{const v=fn(F,i,j,F.names.length);if(v)R(now,b,v)}));
 const strands=m.bones.map(b=>b.name.match(/^(hair)(\d+)(_tip)?(_fine)?$/)||b.name.match(/^(gown)(\d+)[abc]?(_hem|_s2)?()$/)).filter(Boolean);
 const RINGS=['ring1','ring2','ring3'],TILTS=RINGS.map(r=>r+'_tilt');

 // ---- where the two cracks beside her sit: an upper arm's length out from each shoulder
 m.pose=null;
 const CRACK={};for(const[s,n]of SIDES){const A=ARM[n],S=at('shoulder_'+n,P('arm_'+n).pivot),dir=unit([s*.9,0,-.45]);CRACK[n]={S,dir,C:add(S,mul(dir,A.Lu))};P('crack_'+n).pivot=CRACK[n].C}

 // ---- idle and move
 const L=16,wave=(a,cycles=1,ph=0,len=L,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(len*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
 const spin=(d,len)=>[[0,[0,0,0]],[len,[0,0,d]]];
 const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
 const idle={float:{p:wave([0,3,0],2)},torso:{r:wave([1,0,0],2,.1)},ring1:{r:spin(360,L)},ring2:{r:spin(-360,L)},ring3:{r:spin(360,L)},
  head:{r:notice([0,0,0],[-6,5,-4])},neck:{r:notice([0,0,0],[-3,3,0])},
  // the eyes move before the head does
  eye_left:{p:[[0,[0,0,0]],[3,[0,0,0]],[3.4,[-.5,0,0]],[5,[-.5,0,0]],[5.6,[.35,0,0]],[11,[.35,0,0]],[12,[0,0,0]],[L,[0,0,0]]]},
  shard1:{p:wave([0,2,0],2,.3),r:wave([0,8,0],1)},shard2:{p:wave([0,3,0],2,.7),r:wave([0,-12,0],1)},};
 idle.eye_right=idle.eye_left;
 for(const[s,n]of SIDES){const ph=s<0?0:.3;Object.assign(idle,{['arm_'+n]:{r:wave([1.6,0,s*2.4],1,ph)},['forearm_'+n]:{r:wave([2.5,0,0],1,ph+.15)},['hand_'+n]:{r:wave([3,s*3,0],2,ph)},['drape_'+n]:{r:wave([3,0,s*3],1,ph+.4)}});
  ARM[n].fingers.forEach((f,i)=>f.names.forEach((b,j)=>idle[b]={r:wave([3+j,0,0],2,ph+i*.07+j*.09)}))}
 for(const k of strands){const h=k[1]=='hair',tip=!!k[3],ph=+k[2]*.13-(tip?.2:0);idle[k[0]]={r:wave(h?[tip?3:1.5,0,tip?5:2]:[tip?1:.4,0,tip?.8:.3],h?1:2,ph)}}
 const M=8,w=(a,c=1,ph=0)=>wave(a,c,ph,M);
 const move={float:{p:w([5,0,0]).map(([t,v])=>[t,[v[0],2*Math.sin(t/M*4*Math.PI),0]])},hips:{r:w([0,0,2.5],1,.2)},torso:{r:w([0,0,-3],1,.15)},neck:{r:w([0,0,2],1,.1)},
  shard1:{p:w([0,2,0],2,.3)},shard2:{p:w([0,3,0],2,.7)}};
 for(const r of RINGS)move[r]={r:w([0,0,14],1,r=='ring2'?.5:0)};
 for(const[s,n]of SIDES)Object.assign(move,{['arm_'+n]:{r:w([3,0,s*3],1,.3)},['forearm_'+n]:{r:w([4,0,0],1,.45)},['hand_'+n]:{r:w([4,s*4,0],1,.55)},['drape_'+n]:{r:w([0,0,7],1,-.2)}});
 for(const k of strands){const h=k[1]=='hair',tip=!!k[3],ph=-.2-(tip?.15:0)+(+k[2]%3)*.02;move[k[0]]={r:w(h?[tip?2:1,0,tip?8:4]:[0,0,tip?5:2.5],1,ph)}}

 // ---- cloth and hair lying as they weigh: down to the ground, then swirled round her instead of running on outward
 const headX=()=>at('head',P('head').pivot)[0];
 function lay(now,c,w,center){c.bones.forEach((b,i)=>{m.pose=now;const bone=P(b),pivot=at(bone.parent,bone.pivot),v=c.v[i],len=Math.hypot(...v),isHair=/^hair/.test(b);
   if(c.gown){const out=c.out[2]<-.3*Math.hypot(c.out[0],c.out[2])?unit([Math.sign(c.out[0]||c.col||1),0,-.25]):c.out,flat=add(out,mul([out[2],0,-out[0]],.18*c.col));
    // the first length falls like a bell, the second runs out along the ground, fanning a little
    const floor=i?1.5+h2(c.gown,c.col)*2.5:6+c.col*c.col*2,dy=Math.max(-1,Math.min(.2,(floor-pivot[1])/len)),h=Math.sqrt(1-dy*dy),f=unit(flat),d=[f[0]*h,dy,f[2]*h];
    set(now,b,mm(spinAbout(d,c.col*9),turn(v,d)),w);return}
   // hair and sleeves: straight down, parted away from her face, then along the ground without running far
   const side=Math.sign(v[0]+(pivot[0]-headX())*3)||0;
   const want=unit(isHair?[side*(.5+.1*i),-1,side?.12:.6]:[side*.5,-1,.65]),floor=1+h2(c.v[0][0],i)*3,dy=Math.max(-1,Math.min(.35,Math.max(want[1],(floor-pivot[1])/len))),h=Math.sqrt(1-dy*dy),a=Math.atan2(want[0],want[2]);
   let d;for(let k=0;k<=18;k++){const q=a-(side||1)*k*10*Math.PI/180;d=[Math.sin(q)*h,dy,Math.cos(q)*h];const end=add(pivot,mul(d,len));if(Math.hypot(end[0]-center[0],end[2]-center[2])<=60+i*14)break}
   set(now,b,turn(v,d),w)})}
 const layAll=(now,w,center)=>{for(const c of CHAINS)lay(now,c,w,center)};

 // ---- the weak state: down on her forearms, chest near the ground, her head stretched forward between her hands,
 // her face upright to the players with the chin a little over one block up, where a sword reaches it
 const UNIT=16/3,CHIN=[0,168.6,-7.4],CHIN_Y=1.25*UNIT;
 const bodyPose=(u,b)=>{const now={float:{p:[0,0,0]}};
  for(const[bone,pitch,breathe]of[['hips',-38,0],['torso',-88,-.8],['neck',-96,1],['head',-2,.8]])set(now,bone,euler([pitch+breathe*b,0,0]),u);return now};
 /** How far she has to come down, in units, for the chin to be at its height. */
 const DOWN=(()=>{const now=bodyPose(1,0);m.pose=now;const y=at('head',CHIN)[1];return CHIN_Y-y})();
 /** Where elbows and wrists end: forearms flat on the ground beside her face. */
 const REST={};for(const[s,n]of SIDES){const A=ARM[n],now=bodyPose(1,0);now.float.p=[0,DOWN,0];m.pose=now;const S=at('shoulder_'+n,P('arm_'+n).pivot),dy=6.5-S[1],flat=Math.sqrt(A.Lu**2-dy*dy),a=unit([s*.62,0,.78]);
  const E=[S[0]+a[0]*flat,6.5,S[2]+a[2]*flat];REST[n]={S,E,W:add(E,mul(unit([s*.04,-.04,-1]),A.Lf))}}
 function bowPose(u,breath=0){const b=Math.sin(breath),now=bodyPose(u,b);now.float.p=[0,DOWN*u+.5*b*u,0];
  // the ruin sinks into the ground under her, and rises again with her
  Object.assign(now,{spire:{p:[0,-72*u,0]},shard1:{p:[0,-72*u,0]},shard2:{p:[0,-72*u,0]}});
  for(const t of TILTS)now[t]={p:[0,-DOWN*.8*u,0]};
  now.pool={p:[0,14*ease(Math.min(1,u*1.3))+.5*b*u,0]};
  const blend=Math.min(1,u*2.5);
  for(const[s,n]of SIDES){const A=ARM[n],R_=REST[n];now['shoulder_'+n]={p:[0,1.3*Math.sin(breath-.4)*u,0]};
   m.pose=null;const W0=at('hand_'+n,A.W),H0=G('hand_'+n);
   m.pose=now;const S=at('shoulder_'+n,P('arm_'+n).pivot),to=add(lerp(W0,R_.W,u),mul([s*14,10,0],Math.sin(u*Math.PI)));
   const d=sub(to,S),D=Math.max(Math.abs(A.Lu-A.Lf)+1,Math.min(A.Lu+A.Lf-.05,Math.hypot(...d))),e=unit(d),a=(A.Lu**2-A.Lf**2+D*D)/(2*D),h=Math.sqrt(Math.max(0,A.Lu**2-a*a));
   const pole=unit(lerp([-s*.1,.1,1],sub(R_.E,R_.S),u)),q=unit(sub(pole,mul(e,dot(pole,e)))),E=add(add(S,mul(e,a)),mul(q,h)),W=add(S,mul(e,D));
   set(now,'arm_'+n,frame(sub(E,S),[0,0,-1]),blend);set(now,'forearm_'+n,frame(sub(W,E),[0,-1,0]),blend);
   const f0=mv(H0,[0,-1,0]),p0=mv(H0,[0,0,-1]);set(now,'hand_'+n,frame(lerp(f0,unit([-s*.05,-.05,-1]),u),lerp(p0,[0,-1,0],u)),blend);
   fingers(now,n,(F,i,j)=>mul(sub(F.flat[j],F.rest[j]),u*.9))}
  m.pose=now;const c=at('hips',P('hips').pivot);layAll(now,ease(Math.min(1,u*1.5)),c);
  // the outer lengths of the gown go under the pooled cloth, which carries on where they end
  if(u>.7)for(const k of CHAINS)if(k.bones.length==4)sc(now,k.bones[2],0);
  return now}
 const weak_down=clip(m,2.5,'hold',t=>bowPose(ease(t/2.5)),10),weak=clip(m,4,'loop',t=>bowPose(1,t/2*2*Math.PI),10),weak_up=clip(m,2.5,'hold',t=>bowPose(ease(1-t/2.5)),10);

 const jolt=(t,at_,len)=>t<at_||t>at_+len?0:Math.sin((t-at_)/len*Math.PI);
 // a hit while she is down: only the head and what hangs from it, over the bow as it is
 const weak_hurt=(()=>{const down=bowPose(1,0),keep=['neck','head','shoulder_left','shoulder_right',...strands.map(c=>c[0]).filter(b=>/^hair/.test(b))];m.pose=null;
  return clip(m,.4,'once',t=>{const k=t<.08?t/.08:1-ease((t-.08)/.32),now={};for(const b of keep)if(down[b])now[b]=structuredClone(down[b]);
   R(now,'head',[5*k,6*k,-4*k]);R(now,'neck',[2*k,2*k,-1.5*k]);for(const[s,n]of SIDES)mv_(now,'shoulder_'+n,[0,1.6*k,0]);
   for(const c of strands)if(c[1]=='hair')R(now,c[0],[3*jolt(t,.04,.36),0,0]);return now},40)})();

 // ---- an arm into the crack beside her. u: 0 with her fingertips at the crack, 1 with her elbow in it
 /** What of the arm is beyond the crack: each part, and how far from the elbow it begins. */
 const parts=n=>{const A=ARM[n],H=A.Lf;return[['fore1_'+n,1.5],['fore2_'+n,H/3],['fore3_'+n,H*2/3],['hand_'+n,H+1],...A.fingers.flatMap(F=>F.names.map((b,j)=>[b,H+(F.names.length==2?3+j*4:7+j*3.4)]))]};
 function portal(n,u,ready,held=0){const A=ARM[n],{S,dir,C}=CRACK[n],s=A.s,now={};
  const low=unit(add(mul(dir,Math.cos(80*Math.PI/180)),mul([0,-1,.12],Math.sin(80*Math.PI/180)))),d=unit(slerp(low,dir,ease(u))),E=add(S,mul(d,A.Lu));
  const rest=sub(C,E),len=Math.hypot(...rest),f=len>3?unit(rest):dir;
  set(now,'arm_'+n,frame(d,[0,0,-1]),ready);set(now,'forearm_'+n,frame(f,[0,-1,0]),ready);set(now,'hand_'+n,frame(f,[0,-1,0]),ready);
  fingers(now,n,(F,i,j)=>mul(sub(F.flat[j],F.rest[j]),ready));
  for(const[b,from]of parts(n))if(from>len)sc(now,b,0);
  if(len<A.Lf+1)for(const[b]of parts(n))sc(now,b,0);
  // she turns her face to the side she reaches from
  R(now,'neck',[0,-s*4*ready,0]);R(now,'head',[-3*ready,-s*7*ready+held,0]);R(now,'torso',[0,-s*5*ease(u)*ready,0]);
  const sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],[-s*.55,-1,.15]),ready);
  return now}
 const arms={};for(const[,n]of SIDES){
  arms['arm_in_'+n]=clip(m,1.4,'hold',t=>portal(n,Math.max(0,(t-.6)/.8),ease(t/.6)));
  arms['arm_held_'+n]=clip(m,2,'loop',t=>{const k=t/2*2*Math.PI,now=portal(n,1,1,2*Math.sin(k));R(now,'torso',[1.2*Math.sin(k),0,0]);return now},10);
  arms['arm_out_'+n]=clip(m,1.2,'hold',t=>portal(n,1-Math.min(1,t/.7),1-ease((t-.7)/.5)))}
 // the torso's turn would carry the elbow off the crack: that is why it stays small

 // ---- lightning: a hand rises, the fingers spread, light gathers between them, and she snaps the hand down
 const zaps={};for(const[s,n]of SIDES){const sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);
  zaps['lightning_'+n]=clip(m,.76,'once',T=>{
   // the light takes its time. The hand comes down at 0.5 s: a player sees it a few ticks late, just before the bolt
   const t=T<.25?T:T<.48?.25+(T-.25)*.27/.23:.52+(T-.48);const w=ease(t/.22)*(1-ease((t-.62)/.18)),hit=ease((t-.52)/.08),now={},go=(b,up,down)=>set(now,b,frame(unit(lerp(up[0],down[0],hit)),unit(lerp(up[1],down[1],hit))),w);
   const tremble=t>.25&&t<.52?Math.sin(t*70)*.03:0;
   // high and out to the side, above her shoulder and clear of her hair
   go('arm_'+n,[[s*.85,.42,-.32],[0,0,-1]],[[s*.45,-.4,-.8],[0,0,-1]]);
   go('forearm_'+n,[[s*.22+tremble,.97,-.15],[0,0,-1]],[[s*.1,-.45,-.9],[0,-1,0]]);
   go('hand_'+n,[[s*.1,1,-.1+tremble],[0,0,-1]],[[s*.05,-.65,-.76],[0,-1,-.2]]);
   fingers(now,n,(F,i,j)=>{const thumb=F.names.length==2,apart=j?[0,0,0]:[0,0,s*(thumb?14:[9,3,-3,-10][i])];return mul(add(sub(F.flat[j],F.rest[j]),add(apart,thumb?[0,0,0]:[[14,24,18][j]*(1-hit),0,0])),w)});
   m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],[s*.35,-1,.2]),w);
   // the light between her fingers: it swells, and leaves her hand as she snaps it down
   const g=ease((t-.1)/.28);sc(now,'glow_'+n,t<.14||t>.58?0:+(g*30*(1+.18*Math.sin(t*90))).toFixed(2));mv_(now,'glow_'+n,[0,-9*w,-5*w]);
   return now},40)}

 // ---- arrival: down from the hole, her hair and gown streaming up, rings and ruin last
 const flare=(now,w,up=.55,skirt=up)=>{if(w<=0)return;for(const c of CHAINS)c.bones.forEach((b,i)=>{const v=c.v[i],len=Math.hypot(...v),d0=unit(v),out=unit(c.out??[v[0],0,v[2]||1]),d=unit(lerp(d0,add(mul(out,c.gown>19?.2:.8),[0,c.gown?skirt:up,0]),Math.min(1,w*(c.gown?.75:1)*(.7+.3*i))));set(now,b,turn(v,d))})};
 const arms_=(now,w,lift,spread,fwd=0)=>{if(w<=0)return;for(const[s,n]of SIDES){set(now,'arm_'+n,frame([s*spread,lift-.6,-fwd-.1],[0,0,-1]),w);set(now,'forearm_'+n,frame([s*spread,lift-.1,-fwd-.45],[0,0,-1]),w);
   set(now,'hand_'+n,frame([s*spread,lift+.15,-fwd-.6],[-s*.2,.3,-1]),w);fingers(now,n,(F,i,j)=>mul(sub(F.flat[j],F.rest[j]),w))}};
 const spawn=clip(m,2.5,'hold',T=>{const t=T*1.12,fall=1-(1-Math.min(1,t/2.1))**3,now={float:{p:[0,130*(1-fall),0]}};
  const sp=ease((t-1.4)/1.2);for(const b of['spire','shard1','shard2'])now[b]={p:[0,-74*(1-sp),0]};
  for(const[i,r]of RINGS.entries()){const k=ease((t-1.5-i*.2)/.8);sc(now,r,k);R(now,r,[0,0,(1-k)*(i==1?-220:220)])}
  R(now,'head',[-16*(1-ease((t-1.9)/.7)),0,0]);R(now,'neck',[-8*(1-ease((t-1.9)/.7)),0,0]);
  arms_(now,1-ease((t-1.6)/1),.45,.75);
  flare(now,(1-ease((t-1.7)/1))-.12*Math.sin(Math.max(0,t-2.1)*8)*(t>2.1&&t<2.7?1:0),.7,-.75);return now});

 // ---- the face opens along the crack
 function open(now,u,wide=1){if(u<=0)return now;sc(now,'crack_line',u>.03?0:1);
  for(const[s,n]of SIDES){R(now,'face_'+n,[0,s*34*u*wide,0]);mv_(now,'face_'+n,[s*(.8*Math.min(1,u*4)+2.7*u)*wide,0,0])}
  // the nose stands out from its half and would swing over the light
  mv_(now,'nose',[-4.6*u*wide,0,1.6*u*wide]);return now}
 const face_open=clip(m,2.5,'hold',t=>open({},ease((t-.3)/2.1)));

 // ---- the beam: she draws herself up, her face opens, and holds it on the target
 function beam(k,shake=0){const now={};R(now,'neck',[-5*k,0,shake*.6]);R(now,'head',[-7*k+shake,0,0]);R(now,'torso',[3*k,0,0]);mv_(now,'float',[0,7*k,3*k]);
  arms_(now,k,.55,.8,-.25);flare(now,.3*k+.012*shake,.35);
  for(const t of TILTS)sc(now,t,1+.12*k);
  for(const[,n]of SIDES)mv_(now,'eye_'+n,[0,-.35*k,0]);return now}
 const beam_charge=clip(m,3,'hold',t=>{const k=ease(t/1.6),now=beam(k,t>1.8?Math.sin(t*38)*(t-1.8)*.7:0);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*90*(t/3)**2]);return open(now,ease((t-.9)/1.9))});
 const beam_fire=clip(m,1,'loop',t=>{const now=beam(1,Math.sin(t*9*2*Math.PI)*1.1+Math.sin(t*13*2*Math.PI)*.6);R(now,'head',[4,0,0]);mv_(now,'float',[0,0,4]);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*360*t]);return open(now,1)});
 const beam_end=clip(m,1.5,'hold',t=>{const k=1-ease((t-.3)/1.2),now=beam(k);return open(now,1-ease(t/1.1))});

 // ---- hurt: her head is struck aside, light shows at the crack for a moment
 const hurt=clip(m,.5,'once',t=>{const k=t<.1?t/.1:1-ease((t-.1)/.4),now={};R(now,'head',[9*k,11*k,-9*k]);R(now,'neck',[4*k,4*k,-3*k]);R(now,'torso',[6*k,-4*k,0]);mv_(now,'float',[0,-2*k,5*k]);
  for(const[s,n]of SIDES){R(now,'shoulder_'+n,[0,0,s*5*k]);R(now,'arm_'+n,[-10*k,0,s*9*k]);R(now,'forearm_'+n,[14*jolt(t,.05,.4),0,0]);R(now,'hand_'+n,[-18*jolt(t,.05,.45),0,0])}
  for(const c of strands)R(now,c[0],[(c[1]=='hair'?7:2)*jolt(t,.05,.45),0,0]);
  return now});

 // ---- the change of phase: she folds in, then throws herself open
 const phase=clip(m,2.8,'hold',t=>{const inw=ease(t/.8)*(1-ease((t-1)/.25)),out=ease((t-1)/.25)*(1-ease((t-1.9)/.9)),now={};
  R(now,'torso',[-14*inw+8*out,0,0]);R(now,'neck',[-9*inw+6*out,0,0]);R(now,'head',[-15*inw+14*out,0,0]);mv_(now,'float',[0,-9*inw+10*out,0]);
  if(inw>0)for(const[s,n]of SIDES){set(now,'arm_'+n,frame([-s*.15,-.8,-.55],[0,0,-1]),inw);set(now,'forearm_'+n,frame([-s*.75,.55,-.35],[0,0,-1]),inw);set(now,'hand_'+n,frame([-s*.55,.83,0],[0,0,1]),inw)}
  else arms_(now,out,.65,.95);
  flare(now,.55*out,.45);
  for(const r of TILTS)sc(now,r,1-.18*inw+.3*out);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*360*ease((t-.9)/1.9)]);
  return open(now,.45*out)});

 // ---- the farewell, while she can't be hit: she closes her eyes, lays her hands on her breast and bows her head
 const still=(t,len=5)=>{const k=ease(t/2.2),close=ease((t-1.4)/1.1),now={};
  R(now,'torso',[-5*k,0,0]);R(now,'neck',[-7*k,0,0]);R(now,'head',[-13*k,0,4*k]);mv_(now,'float',[0,-10*ease(t/len),0]);
  if(k>0)for(const[s,n]of SIDES){set(now,'arm_'+n,frame([-s*.05,-.9,-.42],[0,0,-1]),k);set(now,'forearm_'+n,frame([-s*.8,.5,-.3],[0,0,-1]),k);set(now,'hand_'+n,frame([-s*.6,.8,.05],[0,0,1]),k);
   fingers(now,n,(F,i,j)=>mul(sub(F.flat[j],F.rest[j]),k*.8))}
  // the lids come forward out of her head and slide down
  mv_(now,'lids',[0,2.4*(1-close),close>0?-6.95:0]);
  for(const[i,r]of RINGS.entries()){const f=ease((t-1.2-i*.5)/2.6);sc(now,r,1-.8*f);mv_(now,TILTS[i],[0,-48*f,0]);R(now,r,[0,0,(i==1?-1:1)*120*ease(t/len)])}
  return open(now,.2*ease((t-3.2)/1.8))};
 const farewell=clip(m,5,'hold',t=>still(t),10);

 // ---- death: in under a second the whole of her comes apart into stars, from the outside in; the light in her opened
 // face is the last to be seen, and goes out. Nothing shrinks as a whole.
 const death=(()=>{const end=()=>still(5),HEADPARTS=/^(head_skin|face_left|face_right|nose|lids|eye_left|eye_right)$/,LIGHT=/^(heart|spark|mote\d+)$|^(extra_|light_|spark_)/,GOES=.64;
  const world=(b,p)=>{const M_=m.matrix(b);return[0,1,2].map(i=>M_[i*4]*p[0]+M_[i*4+1]*p[1]+M_[i*4+2]*p[2]+M_[i*4+3])};
  const parts=m.bones.filter(b=>b.cubes.length&&!LIGHT.test(b.name)&&b.name!='pool'&&b.name!='crack_line');
  m.pose=end();const face=world(P('heart'),P('heart').pivot);
  const places=b=>b.cubes.map(c=>world(b,add(c.from,mul(c.size,.5))));
  const info=parts.map(b=>{const pts=places(b),mid=mul(pts.reduce(add),1/pts.length);return{b,pts,d:Math.hypot(...sub(mid,face))}}),far=Math.max(...info.map(q=>q.d));
  const T_={};for(const q of info)T_[q.b.name]=HEADPARTS.test(q.b.name)?GOES:+(.06+.5*(1-q.d/far)+.04*h2(q.b.name.length,q.pts.length)).toFixed(3);
  // what carries something else waits for it
  for(let again=true;again;){again=false;for(const q of info)for(let p=q.b.parent;p;p=P(p).parent)if(T_[p]!=null&&T_[p]<T_[q.b.name]){T_[p]=T_[q.b.name];again=true}}
  // one star for every so many boxes, spread over all of her
  const all=info.filter(q=>q.d>3).flatMap(q=>q.pts.map(pt=>({pt,t:T_[q.b.name]}))).sort((a,b)=>a.t-b.t),motes=m.bones.filter(b=>/^mote/.test(b.name));
  const stars=motes.map((b,i)=>{const{pt,t}=all[Math.floor((i+.5)/motes.length*all.length)],away=unit(add(sub(pt,face),[(h2(i,1)-.5)*30,h2(i,2)*20,(h2(i,3)-.5)*30]));
   return{b,pt,t,v:add(mul(away,26+h2(i,4)*26),[0,16,0]),life:Math.min(.2+h2(i,5)*.12,.8-t)}});
  m.pose=null;
  return clip(m,.9,'hold',t=>{const now=end();
   for(const q of info)sc(now,q.b.name,t<T_[q.b.name]?1:0);
   for(const b of m.bones)if(/^(extra_|light_|spark_)/.test(b.name))sc(now,b.name,0);
   for(const s of stars){const a=(t-s.t)/s.life,on=a>=0&&a<1;sc(now,s.b.name,on?(a<.6?1.6-a:Math.max(0,(1-a)*2.5)):0);
    mv_(now,s.b.name,sub(add(s.pt,mul(s.v,Math.max(0,Math.min(1,a))*s.life*1.6)),s.b.pivot))}
   open(now,.2+.8*ease(t/.45));
   // the light in her face: by itself once the face is gone, it flares once and goes out
   sc(now,'heart',t<GOES?1:0);
   if(t>=GOES){now.spark={p:[0,0,-6],s:t<.72?1+.35*ease((t-GOES)/.08):Math.max(0,1.35*(1-ease((t-.72)/.17)))}}
   return now},40)})();

 m.pose=null;
 const doom=doomClips({m,ARM,CHAINS,set,R,mv_,sc,fingers,clip,bowPose,open});
 m.pose=null;
 // the bow without the way down into it, for after doom_broken
 return{...doom,bowed:weak,idle:{length:L,loop:'loop',keys:idle},walk:{length:M,loop:'loop',keys:move},weak_start:weak_down,weak,weak_end:weak_up,weak_hurt,...arms,...zaps,spawn,face_open,beam_charge,beam_fire,beam_end,hurt,phase,farewell,death}}
