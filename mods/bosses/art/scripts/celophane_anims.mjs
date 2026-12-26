// Celophane's animations, made in concept units before the model is written at true size. She hardly moves from her
// place. Every clip plays alone and, unless it holds or vanishes, ends where she started.
//  idle, walk                       hovering; a slow drift (she never walks; the turn is the renderer's)
//  weak_start, weak, weak_end        she bows to the ground, breathes there with her face in reach, and rises
//  always                           what never stops, whatever else she does: her rings turn, the broken stones drift
//  lightning_*                      she conducts the lightning (celophane_lightning.mjs)
//  phase, beam_*, hurt, weak_hurt, arm_*  her other moves (celophane_moves.mjs)
//  spawn, face_open, farewell, death
//  doom*, bowed                     the cast with raised hands and what happens to it (celophane_doom.mjs)
import{doomClips}from'./celophane_doom.mjs';
import{lightningClips}from'./celophane_lightning.mjs';
import{moveClips}from'./celophane_moves.mjs';
import{passageClips}from'./celophane_passage.mjs';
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

/**
 * All her clips, for her model of today and, with a form, for those of her further forms (celophane_rig.mjs). form: bow(now,
 * u, b, tools), what else kneels or lies down when she bows, hips: how far they are
 * turned then; always: more keys by bone; style: how she moves (celophane_styles.mjs).
 *  rise, descend            up into the sky, and down out of it
 *  false_death              she closes her eyes and comes apart, as if that were all (not her first form)
 */
export function animate(m,{ARM,CHAINS,form}){
 const style=form?.style;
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
 const RINGS=m.bones.map(b=>b.name).filter(n=>/^ring\d$/.test(n)).sort(),TILTS=RINGS.map(r=>r+'_tilt');

 // ---- idle and move
 const L=16,wave=(a,cycles=1,ph=0,len=L,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(len*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
 const spin=(d,len)=>[[0,[0,0,0]],[len,[0,0,d]]];
 const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
 const idle={float:{p:wave([0,3,0],2)},torso:{r:wave([1,0,0],2,.1)},
  head:{r:notice([0,0,0],[-6,5,-4])},neck:{r:notice([0,0,0],[-3,3,0])},
  // the eyes move before the head does
  eye_left:{p:[[0,[0,0,0]],[3,[0,0,0]],[3.4,[-.5,0,0]],[5,[-.5,0,0]],[5.6,[.35,0,0]],[11,[.35,0,0]],[12,[0,0,0]],[L,[0,0,0]]]}};
 // the game plays these under every other clip, which is why no clip has to stop or start them
 const always={ring1:{r:spin(360,L)},ring2:{r:spin(-360,L)},ring3:{r:spin(360,L)},
  shard1:{p:wave([0,2,0],2,.3),r:wave([0,8,0],1)},shard2:{p:wave([0,3,0],2,.7),r:wave([0,-12,0],1)}};
 idle.eye_right=idle.eye_left;
 for(const[s,n]of SIDES){const ph=s<0?0:.3;Object.assign(idle,{['arm_'+n]:{r:wave([1.6,0,s*2.4],1,ph)},['forearm_'+n]:{r:wave([2.5,0,0],1,ph+.15)},['hand_'+n]:{r:wave([3,s*3,0],2,ph)},['drape_'+n]:{r:wave([3,0,s*3],1,ph+.4)}});
  ARM[n].fingers.forEach((f,i)=>f.names.forEach((b,j)=>idle[b]={r:wave([3+j,0,0],2,ph+i*.07+j*.09)}))}
 for(const k of strands){const h=k[1]=='hair',tip=!!k[3],ph=+k[2]*.13-(tip?.2:0);idle[k[0]]={r:wave(h?[tip?3:1.5,0,tip?5:2]:[tip?1:.4,0,tip?.8:.3],h?1:2,ph)}}
 Object.assign(idle,style?.idle(wave));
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
  for(const[bone,pitch,breathe]of[['hips',form?.hips??-38,0],['torso',-88,-.8],['neck',-96,1],['head',-2,.8]])set(now,bone,euler([pitch+breathe*b,0,0]),u);return now};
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
  form?.bow?.(now,u,b,{set,R,mv_,sc,at,P,m});
  return now}
 const weak_down=clip(m,2.5,'hold',t=>bowPose(ease(t/2.5)),10),weak=clip(m,4,'loop',t=>bowPose(1,t/2*2*Math.PI),10),weak_up=clip(m,2.5,'hold',t=>bowPose(ease(1-t/2.5)),10);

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

 // ---- the farewell, while she can't be hit: she closes her eyes, lays her hands on her breast and bows her head
 const still=(t,len=5)=>{const k=ease(t/2.2),close=ease((t-1.4)/1.1),now={};
  R(now,'torso',[-5*k,0,0]);R(now,'neck',[-7*k,0,0]);R(now,'head',[-13*k,0,4*k]);mv_(now,'float',[0,-10*ease(t/len),0]);
  if(k>0)for(const[s,n]of SIDES){const q=style?.stillArms??{arm:[-.05,-.9,-.42],fore:[-.8,.5,-.3],hand:[-.6,.8,.05],palm:[0,0,1]},o=v=>[s*v[0],v[1],v[2]];
   set(now,'arm_'+n,frame(o(q.arm),[0,0,-1]),k);set(now,'forearm_'+n,frame(o(q.fore),[0,0,-1]),k);set(now,'hand_'+n,frame(o(q.hand),o(q.palm)),k);
   fingers(now,n,(F,i,j)=>mul(sub(F.flat[j],F.rest[j]),k*.8))}
  style?.still(now,k,t,{R});
  // the lids come forward out of her head and slide down
  mv_(now,'lids',[0,2.4*(1-close),close>0?-6.95:0]);
  for(const[i,r]of RINGS.entries()){const f=ease((t-1.2-Math.min(i,2)*.5)/2.6);sc(now,r,1-.8*f);mv_(now,TILTS[i],[0,-48*f,0]);R(now,r,[0,0,(i==1?-1:1)*120*ease(t/len)])}
  return open(now,.2*ease((t-3.2)/1.8))};
 const farewell=clip(m,5,'hold',t=>still(t),10);

 // ---- death: in under a second the whole of her comes apart into stars, from the outside in; the light in her opened
 // face is the last to be seen, and goes out. Nothing shrinks as a whole.
 let apart;
 const death=(()=>{const end=(t=0)=>still(style?5+t:5),HEADPARTS=/^(head_skin|face_left|face_right|nose|lids|eye_left|eye_right)$/,LIGHT=/^(heart|spark|mote\d+)$|^(extra_|light_|spark_)/,GOES=.64;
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
  apart=t=>{const now=end(t);
   for(const q of info)sc(now,q.b.name,t<T_[q.b.name]?now[q.b.name]?.s??1:0);
   for(const b of m.bones)if(/^(extra_|light_|spark_)/.test(b.name))sc(now,b.name,0);
   for(const s of stars){const a=(t-s.t)/s.life,on=a>=0&&a<1;sc(now,s.b.name,on?(a<.6?1.6-a:Math.max(0,(1-a)*2.5)):0);
    mv_(now,s.b.name,sub(add(s.pt,mul(s.v,Math.max(0,Math.min(1,a))*s.life*1.6)),s.b.pivot))}
   open(now,.2+.8*ease(t/.45));
   // the light in her face: by itself once the face is gone, it flares once and goes out
   sc(now,'heart',t<GOES?1:0);
   if(t>=GOES){now.spark={p:[0,0,-6],s:t<.72?1+.35*ease((t-GOES)/.08):Math.max(0,1.35*(1-ease((t-.72)/.17)))}}
   return now};
  return clip(m,.9,'hold',apart,40)})();

 m.pose=null;
 const{clips:lightning,kit}=lightningClips({m,ARM,CHAINS,idle,G,set,R,mv_,sc,fingers,clip,style});
 m.pose=null;
 const moves=moveClips({m,ARM,CHAINS,kit,at,G,set,R,mv_,sc,clip,open,flare,bowPose,style,RINGS});
 m.pose=null;
 const doom=doomClips({m,ARM,CHAINS,set,R,mv_,sc,fingers,clip,bowPose,open,kit,style,RINGS});
 m.pose=null;
 Object.assign(always,form?.always);
 const passage=passageClips({m,kit,R,mv_,sc,clip,flare,still,apart,style,RINGS,first:!form});
 m.pose=null;
 // the bow without the way down into it, for after doom_broken
 const all={...doom,bowed:weak,always:{length:L,loop:'loop',keys:always},idle:{length:L,loop:'loop',keys:idle},walk:{length:M,loop:'loop',keys:move},weak_start:weak_down,weak,weak_end:weak_up,...moves,...lightning,spawn,face_open,farewell,death,...passage};
 // what comes after her lightning lets go of what she pointed at, and blends out of it. Flinches play on top of it
 for(const[k,c]of Object.entries(all))if(!/^(lightning|always)|hurt/.test(k))c.keys={...c.keys,aim_left:{p:[[0,[0,0,0]]]},aim_right:{p:[[0,[0,0,0]]]}};
 // the arm that rests during her lightning still has to be told so, or it would jump out of standing. Her head stays free
 for(const[k,c]of Object.entries(all))if(/^lightning/.test(k)&&k!='lightning_hurt')for(const[b,ch]of Object.entries(idle))if(!/^(head|eye)/.test(b))for(const x of Object.keys(ch)){
  if(!c.keys[b]?.[x])c.keys={...c.keys,[b]:{...c.keys[b],[x]:[[0,ch[x][0][1]]]}}}
 return all}
