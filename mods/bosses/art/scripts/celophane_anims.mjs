// Celophane's animations, made in concept units before the model is written at true size. She hardly moves from her
// place: idle is hair, rings, gaze, arms and lightning, move is a slow drift. reach_r and reach_l bring a hand flat to
// the ground, where swords can strike it.
import{h2,add,sub,mul,dot,unit,cross,lerp,ease,angles,euler,mm,T,mv,frame,turn}from'./celophane_lib.mjs';

export function animate(m,{ARM,CHAINS}){
 const L=16,wave=(a,cycles=1,ph=0,len=L,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(len*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
 const spin=(d,len)=>[[0,[0,0,0]],[len,[0,0,d]]];
 const flick=(len,seed,low,amp)=>[...Array(len*4+1)].map((_,i)=>[i/4,low+h2(i%(len*4),seed)*amp]);
 const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
 const strands=m.bones.map(b=>b.name.match(/^(hair|gown)(\d+)(_tip|_hem)?(_fine)?$/)).filter(Boolean);

 const idle={float:{p:wave([0,3,0],2)},torso:{r:wave([1,0,0],2,.1)},ring1:{r:spin(360,L)},ring2:{r:spin(-360,L)},ring3:{r:spin(360,L)},
  head:{r:notice([0,0,0],[-6,5,-4])},neck:{r:notice([0,0,0],[-3,3,0])},
  // the eyes move before the head does
  eye_r:{p:[[0,[0,0,0]],[3,[0,0,0]],[3.4,[-.5,0,0]],[5,[-.5,0,0]],[5.6,[.35,0,0]],[11,[.35,0,0]],[12,[0,0,0]],[L,[0,0,0]]]},
  shard1:{p:wave([0,2,0],2,.3),r:wave([0,8,0],1)},shard2:{p:wave([0,3,0],2,.7),r:wave([0,-12,0],1)},
  bolt_r:{s:flick(L,1,.98,.05).map(([t,v],i)=>[t,i%2?v:1])},bolt_l:{s:flick(L,2,.88,.24)}};
 idle.eye_l=idle.eye_r;
 for(const[s,n]of[[-1,'r'],[1,'l']]){const ph=s<0?0:.3;Object.assign(idle,{['arm_'+n]:{r:wave([1.6,0,s*2.4],1,ph)},['forearm_'+n]:{r:wave([2.5,0,0],1,ph+.15)},['hand_'+n]:{r:wave([3,s*3,0],2,ph)},['drape_'+n]:{r:wave([3,0,s*3],1,ph+.4)}});
  ARM[n].fingers.forEach((f,i)=>f.names.forEach((b,j)=>idle[b]={r:wave([3+j,0,0],2,ph+i*.07+j*.09)}))}
 for(const k of strands){const h=k[1]=='hair',tip=!!k[3],ph=+k[2]*.13-(tip?.2:0);idle[k[0]]={r:wave(h?[tip?3:1.5,0,tip?5:2]:[tip?1:.4,0,tip?.8:.3],h?1:2,ph)}}

 // move: she leans into a slow drift from side to side; hair and gown trail after her. The turn is the renderer's.
 const M=8,w=(a,c=1,ph=0)=>wave(a,c,ph,M);
 const move={float:{p:w([5,0,0]).map(([t,v])=>[t,[v[0],2*Math.sin(t/M*4*Math.PI),0]])},hips:{r:w([0,0,2.5],1,.2)},torso:{r:w([0,0,-3],1,.15)},neck:{r:w([0,0,2],1,.1)},
  ring1:{r:spin(180,M)},ring2:{r:spin(-180,M)},ring3:{r:spin(180,M)},shard1:{p:w([0,2,0],2,.3)},shard2:{p:w([0,3,0],2,.7)},
  bolt_r:{s:flick(M,3,.97,.06).map(([t,v],i)=>[t,i%2?v:1])},bolt_l:{s:flick(M,4,.88,.24)}};
 // ring turns must close: a ring has no seam, but its three worlds do
 for(const r of['ring1','ring2','ring3'])move[r]={r:w([0,0,14],1,r=='ring2'?.5:0)};
 for(const[s,n]of[[-1,'r'],[1,'l']]){Object.assign(move,{['arm_'+n]:{r:w([3,0,s*3],1,.3)},['forearm_'+n]:{r:w([4,0,0],1,.45)},['hand_'+n]:{r:w([4,s*4,0],1,.55)},['drape_'+n]:{r:w([0,0,7],1,-.2)}})}
 for(const k of strands){const h=k[1]=='hair',tip=!!k[3],ph=-.2-(tip?.15:0)+(+k[2]%3)*.02;move[k[0]]={r:w(h?[tip?2:1,0,tip?8:4]:[0,0,tip?5:2.5],1,ph)}}

 // ---- reach: she sinks and bows, her gown and hair pooling, and lays a hand on the ground in front of her
 const P=b=>m.bones.find(q=>q.name==b),at=(b,p)=>{const M=m.matrix(P(b));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const G=b=>{const M=m.matrix(P(b));return[0,1,2].map(i=>[M[i*4],M[i*4+1],M[i*4+2]])};
 const near=(a,prev)=>a.map((v,i)=>v+360*Math.round((prev[i]-v)/360));
 const REACH=3,HOLD=4,HAND=1.3;
 /** Shoulder, elbow, wrist: the two turns that put the wrist at `to`, the elbow bent toward `pole`. */
 function solve(A,n,to,pole){const S=at('shoulder_'+n,P('arm_'+n).pivot),d=sub(to,S),D=Math.max(Math.abs(A.Lu-A.Lf)+1,Math.min(A.Lu+A.Lf-.05,Math.hypot(...d))),e=unit(d),
   a=(A.Lu**2-A.Lf**2+D*D)/(2*D),h=Math.sqrt(Math.max(0,A.Lu**2-a*a)),q=unit(sub(pole,mul(e,dot(pole,e)))),E=add(add(S,mul(e,a)),mul(q,h)),W=add(S,mul(e,D));
  return[frame(sub(E,S),[0,0,-1]),frame(sub(W,E),[0,0,-1]),Math.hypot(...d)-(A.Lu+A.Lf)]}
 function pose(u,side,drop){const s=ARM[side].s,now={float:{p:[s*-4*u,-drop*u,-6*u]},hips:{r:[-22*u,0,0]},torso:{r:[-30*u,s*-12*u,s*4*u]},neck:{r:[20*u,0,0]},head:{r:[22*u,s*-4*u,0]},
   spire:{p:[0,-72*u,0]},shard1:{p:[0,-72*u,0]},shard2:{p:[0,-72*u,0]}};
  // the rings stay in the sky above her
  for(const r of['ring1_tilt','ring2_tilt','ring3_tilt'])now[r]={p:[0,drop*.8*u,0]};
  return now}
 /** How far the ground is from her shoulder's reach, in units: the smallest drop that lays the hand down. */
 const goal=side=>{const s=ARM[side].s;return[s*26,HAND,-66]};
 function dropFor(side){const A=ARM[side];for(let d=40;d<112;d++){m.pose=pose(1,side,d);if(solve(A,side,goal(side),[s(side),.3,.75])[2]<-1.5)return d}return 112}
 const s=side=>ARM[side].s;
 function reach(side){const drop=dropFor(side),keys={},last={};
  const push=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v.map?v.map(x=>+x.toFixed(2)):+v.toFixed(3)]);
  const turnTo=(b,t,G_,GP,now,w)=>{const rest=P(b).rotation;let r=sub(angles(mm(T(GP),G_)),rest);r=near(r,last[b]??[0,0,0]);last[b]=r;now[b]={r:mul(r,w)}};
  // where the wrists are while she floats
  m.pose=null;const W0=Object.fromEntries(['r','l'].map(n=>[n,at('hand_'+n,ARM[n].W)])),H0=Object.fromEntries(['r','l'].map(n=>[n,G('hand_'+n)]));
  for(let k=0;k<=REACH*10;k++){const t=k/10,u=ease(t/(REACH-.2)),blend=Math.min(1,u*3),now=pose(u,side,drop);m.pose=now;
   for(const n of['r','l']){const A=ARM[n],S=A.s,down=n==side;
    // the reaching hand comes down on an arc from the outside; the other is drawn back and held clear of the ground
    const to=down?add(lerp(W0[n],goal(n),u),[S*14*Math.sin(u*Math.PI),12*Math.sin(u*Math.PI),0]):lerp(W0[n],add(at('shoulder_'+n,P('arm_'+n).pivot),[S*36,-8,2]),u);
    const[g1,g2]=solve(A,n,to,[S,.3,.75]);
    turnTo('arm_'+n,t,g1,G('shoulder_'+n),now,blend);m.pose=now;
    turnTo('forearm_'+n,t,g2,G('arm_'+n),now,blend);m.pose=now;
    const f0=mv(H0[n],[0,-1,0]),p0=mv(H0[n],[0,0,-1]),f=down?lerp(f0,unit([S*.12,0,-1]),u):lerp(f0,unit([S*.6,-.2,-.7]),u),p=down?lerp(p0,[0,-1,0],u):lerp(p0,[-S*.6,.2,-.4],u);
    turnTo('hand_'+n,t,frame(f,p),G('forearm_'+n),now,blend);
    for(const F of A.fingers)F.names.forEach((b,j)=>{if(down)now[b]={r:mul(sub(F.flat[j],F.rest[j]),u)}})}
   // hair, gown and sleeves hang as they weigh, and lie out on the ground where they reach it
   for(const c of CHAINS){m.pose=now;c.bones.forEach((b,i)=>{m.pose=now;const bone=P(b),pivot=at(bone.parent,bone.pivot),v=c.v[i],len=Math.hypot(...v),d0=unit(v),low=Math.max(-1,Math.min(.15,(1.2+h2(c.v[0][0],i)-pivot[1])/len));
      let d=d0;if(d0[1]<low){let flat=[d0[0],0,d0[2]];const away=c.out??[pivot[0]||1,0,.6];flat=unit(add(flat,mul(away,.35)));
       // nothing of her train lies in front, where her hand is and the player stands
       if(flat[2]<-.3)flat=unit([flat[0]+(flat[0]<0?-1:1)*(-flat[2]),0,-.3]);
       d=add(mul(flat,Math.sqrt(1-low*low)),[0,low,0])}
      turnTo(b,t,turn(v,d),G(bone.parent),now,blend)})}
   now['bolt_r']={s:1-u};if(side=='l')now['bolt_l']={s:1-u};else now['bolt_l']={s:1};
   m.pose=null;for(const[b,ch]of Object.entries(now))for(const[c,v]of Object.entries(ch))push(b,c,t,v)}
  for(const ch of Object.values(keys))for(const c of Object.keys(ch))ch[c]=thin(ch[c],c=='s'?.005:.15);
  return{length:HOLD,loop:'hold',keys,drop}}

 const half=S=>({r:[[0,[0,0,0]],[.4,[0,0,0]],[2.4,[0,S*34,0]]],p:[[0,[0,0,0]],[.4,[S*.8,0,0]],[2.4,[S*3.5,0,0]]]});
 const out={idle:{length:L,loop:'loop',keys:idle},move:{length:M,loop:'loop',keys:move},face_open:{length:2.5,loop:'hold',keys:{face_r:half(-1),face_l:half(1)}},
  reach_r:reach('r'),reach_l:reach('l')};
 m.pose=null;return out}

/** Leaves out the samples that playing straight from the one before to a later one gives anyway. */
function thin(ks,tol){const near=(a,b)=>ks.slice(a+1,b).every(([t,v])=>{const k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),from=[ks[a][1]].flat(),to=[ks[b][1]].flat();return[v].flat().every((x,j)=>Math.abs(from[j]+(to[j]-from[j])*k-x)<=tol)});
 const out=[ks[0]];let a=0;for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;out.push(ks[a])}out.push(ks.at(-1));return out}
