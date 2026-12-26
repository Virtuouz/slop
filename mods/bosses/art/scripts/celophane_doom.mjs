// Celophane's Doom (#178): the dark light in her palms, the damage her hands take, and the clips of the cast.
// The bones beginning with `extra_` are only drawn when the fight shows them.
import{sub,add,mul,unit,lerp,ease,h2,angles,T,turn,frame}from'./celophane_lib.mjs';
import{path}from'./celophane_lightning.mjs';
import{flinch,LET_GO}from'./celophane_moves.mjs';

/** Seconds that DoomAttack knows too: the raise, a hand that gives way to a shot, one that falls, and both. */
export const RAISE=3,GIVE=1.3,DOWN=2.2,BROKEN=2.5;

/** The dark light in percent of its full size, after 0 to 4 hits. */
export const LIGHT=[1,.8,.62,.46,.32];
/** How many times its own size the dark light is while she casts. */
const GROWN=10.9;
/** Where its middle is from the palm, in the hand's own measure: over the fingers, in front of them. */
const ABOVE=[0,-12,-7.5];

/** What the fight shows and hides for a hand after so many hits. */
export function damage(side,hits){const show=[],hide=[],f=`finger`;
 if(hits>0){hide.push('light_'+side);if(hits<5)show.push(`extra_hurt${hits}_${side}`,`extra_hurt${hits}_${side}_arm`,`extra_light${hits}_${side}`)}
 if(hits>=2&&hits<5){hide.push(`${f}4_${side}_tip`);show.push(`extra_chip4_${side}`)}
 if(hits>=3&&hits<5){hide.push(`${f}2_${side}_tip`);show.push(`extra_chip2_${side}`)}
 if(hits>=4&&hits<5){hide.push(`${f}1_${side}_mid`,`thumb_${side}_tip`);show.push(`extra_chip1_${side}`)}
 if(hits>=5){hide.push(...[1,2,3,4].map(i=>f+i+'_'+side),'thumb_'+side,`knuckles_${side}_fine`,`hand_${side}_skin`);show.push(`extra_broken_${side}`,`extra_broken_${side}_arm`)}
 return{show,hide}}

/** Jagged lines from the wrist outward, in units on a face of W by H: the distance to the nearest of the first n. */
function cracks(seed,n,W,H){const seg=[];for(let i=0;i<n;i++){let x=W*h2(seed,i*3+1),y=i%2?H*h2(seed,i*3+2)*.4:H*(.6+h2(seed,i*3+2)*.4);const dir=i%2?1:-1;
  for(let k=0;k<4;k++){const nx=x+(h2(seed+k,i)-.5)*W*.7,ny=y+dir*H*(.1+h2(seed,i+k*7)*.16);seg.push([x,y,nx,ny,1-k*.18]);x=nx;y=ny}}
 return(px,py)=>{let best=1e9;for(const[ax,ay,bx,by,w]of seg){const dx=bx-ax,dy=by-ay,t=Math.max(0,Math.min(1,((px-ax)*dx+(py-ay)*dy)/(dx*dx+dy*dy||1)));best=Math.min(best,Math.hypot(px-ax-dx*t,py-ay-dy*t)/w)}return best}}
const starlight=(seed,hits)=>(f,W,H)=>{const d=cracks(seed+f.length*7+f.charCodeAt(0),f=='up'||f=='down'?0:1+hits,W,H),wide=.2+hits*.05;
 return(x,y)=>{const q=d(x,y);if(q<wide)return[...(q<wide*.55?[255,255,255]:[188,174,238]),1];if(q<wide+.34)return[58,40,96,0];
  // from the third hit pieces of the porcelain are gone, and stars show where they were
  if(hits>2&&h2(Math.floor(x*1.2)+seed,Math.floor(y*1.2)+f.length)>1.13-hits*.07)return h2(x*7,y*7)>.8?[222,234,255,1]:[30,18,60,.25];
  return[0,0,0,-1]}};
const dead=seed=>(f,W,H)=>{const d=cracks(seed+f.charCodeAt(0),4,W,H);return(x,y)=>{if(d(x,y)<.28)return[12,8,20,0];const n=h2(Math.floor(x*3)+seed,Math.floor(y*3));
 return[...(n>.9?[92,84,112]:[58+n*14,50+n*12,76+n*14]),0]}};
const chip=(f,W,H)=>(x,y)=>h2(Math.floor(x*3),Math.floor(y*3)+f.length)>.45?[255,255,255,1]:[188,174,238,1];
// a black heart, in a turning disk whose rim burns unevenly: white and thick on one side, ragged on the other.
// The two planes that are seen edge-on from in front are violet only, so no white line crosses the dark.
const orbCore=(f,W,H)=>(x,y)=>{const d=Math.max(Math.abs(x/W-.5),Math.abs(y/H-.5))*2;return d>.8?[46,20,88,.3]:[6,2,14,0]};
const ring=white=>(f,W,H)=>(x,y)=>{const u=x/W*2-1,v=y/H*2-1,d=Math.hypot(u,v),a=Math.atan2(v,u);
 const bright=.5+.5*Math.cos(a-2.4),inner=.74-.13*bright+.05*Math.sin(a*5+1)+.04*Math.sin(a*11),outer=1-.09*(1-bright)*(1+Math.sin(a*7+2))-.03*Math.sin(a*13);
 if(d>outer)return[0,0,0,-1];
 if(d>inner){const t=(d-inner)/(outer-inner),hot=bright+.35*Math.sin(a*3+d*14);return[...(hot>.55&&t<.8?(white?[255,255,255]:[196,160,255]):hot>.1?(white?[232,214,255]:[176,128,255]):[150,104,230]),1]}
 // thin arms winding into the dark
 return d>.55&&Math.sin(a*2+d*11)>.86?[150,104,230,.6]:[0,0,0,-1]};
const spark=(f,W,H)=>(x,y)=>Math.abs(x/W-.5)+Math.abs(y/H-.5)<.3?[255,255,255,1]:[214,190,255,1];
/** The sparks of the light after so many hits: one fewer with each. Their bones. */
export const sparks=(side,hits)=>Array.from({length:5-hits},(_,i)=>`spark_${side}_${hits}_${i}`);

export function doomParts(m,ARM){const bone=n=>m.bones.find(b=>b.name==n);
 const B=(n,p,piv)=>m.bone(n,p,piv),C=(b,[x,y,z],[w,h,d],mat,o)=>m.box(b,[x-w/2,y-h/2,z-d/2],[w,h,d],mat,o);
 for(const n of['left','right']){const A=ARM[n],s=A.s,palm=bone('knuckles_'+n+'_fine').pivot,at=(dx,dy,dz)=>[palm[0]+dx,palm[1]+dy,palm[2]+dz],mid=at(0,-4.4,0);
  // the dark light: the same ball once for every state, each sized by the clips
  B('orb_'+n,'hand_'+n,mid);
  for(const[i,name]of['light_'+n,...[1,2,3,4].map(h=>`extra_light${h}_${n}`)].entries()){B(name,'orb_'+n,mid);
   for(const size of[[3,2,2],[2,3,2],[2,2,3]])C(name,mid,size.map(v=>v/3),orbCore,{name:'orb',d:6,pivot:mid});
   for(const size of[[5,5,0],[5,0,5],[0,5,5]])C(name,mid,size.map(v=>v/3),ring(size[0]&&size[1]),{name:size[0]&&size[1]?'ring':'side_ring',d:20,pivot:mid,rot:size[1]?[0,0,0]:[18,0,12]});
   // sparks that the clips draw into it; they wait in its middle
   for(const b of sparks(n,i)){B(b,name,mid);C(b,mid,[1/3,1/3,1/3],spark,{name:'spark',d:6,pivot:mid,rot:[35,45,0]})}}
  // cracks over the palm and the wrist, and pieces drifting off
  for(let h=1;h<=4;h++){const name=`extra_hurt${h}_${n}`;B(name,'hand_'+n,palm);
   C(name,at(0,-4.6,0),[19/3,16/3,8/3],starlight(11+s,h),{name:'crack',d:3});C(name,at(0,-.9,0),[13/3,6/3,9/3],starlight(23+s,h),{name:'crack',d:3});
   for(let i=0;i<h*3;i++){const sz=i%3?1/3:2/3,a=h2(i,s+3)*6.28,r=4.5+h2(i,5)*3;C(name,at(Math.cos(a)*r,-4-Math.sin(a)*r,(h2(i,9)-.5)*7),[sz,sz,sz],chip,{name:'chip',d:3,rot:[30,45,i*20]})}
   const arm=name+'_arm',E=A.Ec,Lf=A.Lf,from=Lf*(.74-.1*h),len=Lf-.5-from;B(arm,'fore3_'+n,E);C(arm,[E[0],E[1]-from-len/2,E[2]],[13/3,len,13/3],starlight(37+s,h),{name:'crack',d:3})}
  // where a finger broke off
  for(const[k,b,len]of[[4,`finger4_${n}_mid`,7.8*.33],[2,`finger2_${n}_mid`,10.4*.33],[1,`finger1_${n}`,9.4*.42]]){const q=bone(b),name=`extra_chip${k}_${n}`,p=[q.pivot[0],q.pivot[1]-len,q.pivot[2]];B(name,b,p);
   C(name,[p[0],p[1]-.1,p[2]],[4/3,2/3,4/3],chip,{name:'break',d:3,rot:[0,45,20]})}
  // the fifth: dark and broken, the fingers hanging in pieces
  const br='extra_broken_'+n;B(br,'hand_'+n,palm);
  C(br,at(0,-3.6,0),[19/3,18/3,8/3],dead(51+s),{name:'dead',d:3});C(br,at(0,-.6,0),[12/3,6/3,9/3],dead(61+s),{name:'dead',d:3});
  for(const[i,[len,rz,rx]]of[[4.5,8,12],[2.5,-6,30],[6,3,18],[1.6,-14,8]].entries()){const x=s*(2.3-i*1.53),top=at(x,-6.4,0);C(br,[top[0],top[1]-len/2,top[2]],[5/3,len,5/3],dead(70+i),{name:'stump',d:3,pivot:top,rot:[rx,0,s*rz]});
   C(br,at(x+s*.3,-6.6-len-1.6-i%2,-1.2),[2/3,1,2/3],dead(80+i),{name:'shard',d:3,rot:[20,30,40*i]})}
  C(br,at(s*3.6,-3.5,-.5),[2,3,2],dead(90+s),{name:'stump',d:3,rot:[0,0,s*35]});
  const arm=br+'_arm',E=A.Ec,Lf=A.Lf;B(arm,'fore3_'+n,E);C(arm,[E[0],E[1]-Lf*.82,E[2]],[13/3,Lf*.36,13/3],dead(95+s),{name:'dead',d:3});
  C(arm,[E[0],E[1]-Lf*.62,E[2]],[14/3,2/3,14/3],starlight(5,4),{name:'break',d:3,rot:[8,20,6]})}}

// The raise: she bears the hole up from below, palm up. The right hand leads through the middle, the left one comes after it
// on a way of its own, farther out. Both end as cast() holds them.
const LIFT={
 heft:{arm:[.78,-.42,-.46],fore:[.2,-.16,-.97],hand:[.06,.1,-.99],palm:[-.12,.96,.1],curl:.36,first:.3,spread:.4,lift:.7},
 bearUp:{arm:[.88,.1,-.46],fore:[.32,.52,-.79],hand:[.14,.66,-.74],palm:[-.16,.62,.4],curl:.24,first:.2,spread:.5,lift:1},
 sweep:{arm:[.72,-.62,-.32],fore:[.6,-.6,-.53],hand:[.56,-.64,-.52],palm:[-.12,.78,-.62],curl:.36,first:.34,spread:.25,lift:.45},
 scoop:{arm:[.92,-.26,-.3],fore:[.74,.02,-.67],hand:[.6,.12,-.79],palm:[-.3,.95,0],curl:.34,first:.26,spread:.45,lift:.8},
 up:{arm:[.86,.34,-.38],fore:[.32,.9,-.34],hand:[.15,.96,-.24],palm:[0,.3,-1],curl:.14,first:.1,spread:.5,lift:.85}};

export function doomClips({m,ARM,CHAINS,set,R,mv_,sc,fingers,clip,bowPose,open,kit:{STAND,arm,put},style,RINGS}){
 const SIDES=[[-1,'left'],[1,'right']],Q={...LIFT,...style?.lift};
 const L=4,TAU=Math.PI*2,S=(t,a,b)=>ease((t-a)/(b-a));
 /** Every bone of the two lights: hidden, or each ball at its size. */
 const balls=n=>['light_'+n,...[1,2,3,4].map(h=>`extra_light${h}_${n}`)];
 /**
  * The cast. h.left and h.right each: up (0 as she stands, 1 raised), fall (0 raised, 1 hanging dead; or for upper arm, forearm
  * and hand each), give (how far a shot has pushed the same three back), light (0 none, 1 full) and burst. lean: to the side
  * that fell, if her body isn't as far as the arm. t: where in the breathing of the loop.
  */
 function cast(h,t,ts=t,lean=[h.left.fall,h.right.fall].map(f=>[f].flat()[0]).reduce((a,b)=>a-b)){const now={},w=Math.max(h.left.up,h.right.up),strain=Math.abs(lean),k=t/L*TAU,br=Math.sin(k),tr=Math.sin(k*28)*(.5+strain)*w;
  // toward the hole, and toward the hand that still casts
  R(now,'torso',[(-4-4*strain+br)*w,-5*lean,-7*lean+.3*tr]);R(now,'hips',[0,0,-2.5*lean]);R(now,'neck',[(5-3*strain)*w,0,-3*lean]);
  R(now,'head',[(12+1.2*br)*w-4*strain,-4*lean,-5*lean+.5*tr]);mv_(now,'float',[5*lean,(4+2*br)*w-3*strain,-3*w]);
  style?.cast(now,{w,lean,k},{R,sc});
  for(const[s,n]of SIDES){const q=h[n],A=ARM[n],fall=Array.isArray(q.fall)?q.fall:[q.fall,q.fall,q.fall],live=q.up*(1-Math.min(1,fall[0])),dir=(up,down,i)=>unit(lerp(up,down,fall[i]));
   const pull=br*.02+strain*.08,sh=tr*.008,[hx,hy,hz]=style?.hold(k,s)??[0,0,0];
   if(q.up>0){set(now,'arm_'+n,frame(dir([s*(.86+hx*.6),.34+pull*.6+hy,-.38-pull+hz*.6],[s*.2,-.97,.06],0),[0,0,-1]),q.up);
    set(now,'forearm_'+n,frame(dir([s*(.3+sh+hx),.9,-.34-pull+hz],[s*.07,-1,-.14],1),[0,0,-1]),q.up);
    set(now,'hand_'+n,frame(dir([s*(.14+sh+hx*1.5),.96,-.24-pull+hz*1.5],[-s*.08,-1,-.04],2),unit(lerp([0,.3,-1],[-s,0,-.4],Math.min(1,fall[2])))),q.up);
    fingers(now,n,(F,i,j)=>add(mul(sub(F.flat[j],F.rest[j]),live),F.names.length==2?[0,0,0]:[[5,11,12][j]*(live*(1+strain))+[8,14,12][j]*Math.min(1,fall[2]),0,0]));
    const sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],[s*.3,-1,.3]),q.up*(1-Math.min(1,fall[1])))}
   mv_(now,'shoulder_'+n,[0,2.2*live,0]);R(now,'shoulder_'+n,[0,0,s*4*live]);
   if(q.give){const[a,f,d,c]=q.give;mv_(now,'shoulder_'+n,[0,-1.6*a,1.4*a]);R(now,'arm_'+n,[11*a,0,-s*5*a]);R(now,'forearm_'+n,[13*f,0,-s*7*f]);R(now,'hand_'+n,[20*d,0,-s*9*d]);
    fingers(now,n,(F,i,j)=>F.names.length==2?null:[[10,16,10][j]*c,0,0])}
   // the light before her palm: in her hand it is too small to be seen
   const lit=q.light,size=lit>0?1+(GROWN-1)*lit*(1+.03*br):0,away=Math.min(1,lit*1.6);
   sc(now,'orb_'+n,+size.toFixed(3));mv_(now,'orb_'+n,ABOVE.map(v=>v*away));
   for(const[i,b]of balls(n).entries()){sc(now,b,LIGHT[i]);if(lit>0)R(now,b,[0,0,0]);
    // each spark winds in from outside the rim once a second and is gone in the dark
    for(const[j,s_]of sparks(n,i).entries()){const u=(ts+j/(5-i)+(s>0?.13:0))%1,a=j*2.4+u*2.2,r=1.2*(1-u*u)+.15;
     mv_(now,s_,lit>0?[Math.cos(a)*r,Math.sin(a)*r,-.3*(1-u)]:[0,0,0]);sc(now,s_,lit>0?+(.75*Math.sin(u*Math.PI)**.5).toFixed(3):0)}}
   if(q.burst!=null){sc(now,'glow_'+n,+(42*q.burst).toFixed(2));mv_(now,'glow_'+n,ABOVE)}else sc(now,'glow_'+n,1)}
  // hair, gown and rings are drawn after the hole
  for(const c of CHAINS){if(/^drape/.test(c.bones[0]))continue;c.bones.forEach((b,i)=>{const v=c.v[i],len=Math.hypot(...v),amt=(c.gown?.05:.13)*w*(1+i*.6)*(1+.12*Math.sin(k*2+(c.gown??+b.match(/\d+/)[0])));
    const d=unit(lerp(unit(v),[lean*.5,.3,-1],amt));m.pose=now;set(now,b,turn(v,d))})}
  for(const[i,r]of RINGS.entries()){R(now,r+'_tilt',[(-9+1.5*Math.sin(k+i))*w,0,-6*lean]);R(now,r,[0,0,(i==1?-1:1)*360*t/L*w])}
  return now}
 const hand=(o={})=>({up:1,fall:0,light:1,...o}),DOWNED={fall:1,light:0};
 const STATES={doom:{left:{},right:{}},doom_limp_left:{left:DOWNED,right:{}},doom_limp_right:{left:{},right:DOWNED}};
 const held=(state,t,o={},ts,lean)=>cast({left:hand({...STATES[state].left,...o.left}),right:hand({...STATES[state].right,...o.right})},t,ts,lean);
 const mix=(a,b,k)=>{const now={};for(const bone of new Set([...Object.keys(a),...Object.keys(b)])){const x=a[bone]??{},y=b[bone]??{};now[bone]={};
   for(const c of new Set([...Object.keys(x),...Object.keys(y)])){const rest=c=='s'?1:[0,0,0],p=x[c]??rest,q=y[c]??rest;
    now[bone][c]=c=='s'?p+(q-p)*k:p.map((v,i)=>{let to=q[i];if(c=='r')to+=360*Math.round((v-to)/360);return v+(to-v)*k})}}return now};
 const out={},FIRST=cast({left:hand(),right:hand()},0);

 // ---- the raise. The light grows once the hands are up
 {const begin=at=>[[0,'home'],[at,'home',0]];
 const way={right:arm('right',[...begin(.1),[.6,'sink'],[1.02,'low'],[1.5,Q.heft],[2.1,Q.bearUp],[2.75,Q.up,0],[RAISE,Q.up]]),
  left:arm('left',[...begin(.3),[.92,'sink'],[1.3,Q.sweep],[1.8,Q.scoop],[2.35,Q.bearUp],[2.95,Q.up,0],[RAISE+.1,Q.up]])};
 // while the one hand is ahead she turns a little after it
 const sway=path([[0,[0]],[.7,[-.35]],[1.7,[.7]],[2.4,[.25]],[RAISE,[0]]]);
 out.doom_start=clip(m,RAISE,'hold',t=>{const q={up:S(t,.35,2.8),light:S(t,1.3,RAISE)},now=cast({left:hand(q),right:hand({...q,light:S(t,1.05,2.8)})},0),w=sway(t)[0],late=sway(t-.15)[0],down=S(t,.1,.9)*(1-S(t,.9,2));
  // first she looks down to what she is about to lift
  R(now,'hips',[0,-2*w,0]);R(now,'torso',[0,-5*w,-2*late]);R(now,'neck',[-4*down,-3*late,0]);R(now,'head',[-5*down,-4*sway(t-.25)[0],0]);style?.raise(now,w,late,{R});
  const free=structuredClone(now);for(const[s,n]of SIDES){for(const b of[...['shoulder_','arm_','forearm_','hand_','drape_'].map(b=>b+n),...ARM[n].fingers.flatMap(F=>F.names)])free[b]=structuredClone(STAND[b]??{});put(free,s,n,way[n](t),way[n](t-.14))}
  return mix(free,now,S(t,2.1,RAISE))},30)}

 for(const s of Object.keys(STATES))out[s]=clip(m,L,'loop',t=>held(s,t),20);
 for(const[side,n]of SIDES){const other=n=='left'?'right':'left';
  // ---- struck, with both up and as the only one left: the arm gives way from the shoulder outward, the fingers close over
  // the pain, and it finds its way back. The game lays this over the cast, which goes on: only what moves is told
  const k=(t,d)=>{t-=d;return t<=0?0:t<.24?Math.sin(t/.24*Math.PI/2)**1.6:1-ease((t-.24)/(GIVE-.24-.02-d))};
  for(const[name,state]of[['doom_hit_'+n,'doom'],['doom_last_hit_'+n,'doom_limp_'+other]])out[name]=clip(m,GIVE,'once',t=>{const all=held(state,0,{[n]:{give:[k(t,0),k(t,.05),k(t,.1),k(t,.16)]}}),b=k(t,.06);
   R(all,'torso',[1.6*b,-side*2.6*b,side*-1.2*b]);R(all,'neck',[-2*b,side*-4*k(t,.1),0]);R(all,'head',[-5*k(t,.14),side*-9*k(t,.14),0]);
   const keep=[...['torso','neck','head'],...['shoulder_','arm_','forearm_','hand_'].map(b=>b+n),...ARM[n].fingers.flatMap(F=>F.names)];return Object.fromEntries(keep.map(b=>[b,all[b]]))},30);
  // ---- shot down: the light bursts, the shoulder gives, the arm falls elbow first, swings out and hangs. It pulls her after it
  const drop=(t,d)=>{const u=Math.max(0,(t-.14-d)/.78);return u<1?u*u*(1.25-.25*u):1-.1*Math.sin((u-1)*4.4)*Math.exp(-(u-1)*1.9)*(1-S(t,1.5,DOWN-.02))};
  const lost=t=>({fall:[drop(t,0),drop(t,.07),drop(t,.16)],light:t<.1?1+.5*t/.1:Math.max(0,1.5*(1-(t-.1)/.18)),give:[0,.05,.1,.16].map(d=>1.3*k(t,d)*(1-S(t,.25,.8))),burst:t<.12?t/.12:Math.max(0,1-ease((t-.12)/.4))});
  const sag=t=>{const u=S(t,.2,1.2);return u+.22*Math.sin(Math.PI*Math.min(1,Math.max(0,(t-.75)/1.35)))**2};
  const falling=t=>{const now=held('doom',0,{[n]:lost(t)},t,-side*sag(t)),b=S(t,.15,.8)*(1-S(t,.9,DOWN-.1));
   // her eyes go with it, and back to the hole
   R(now,'head',[-15*b,-side*9*b,0]);R(now,'neck',[-6*b,-side*4*b,0]);for(const r of RINGS)delete now[r];return now};
  out['doom_down_'+n]=clip(m,DOWN,'hold',falling,40);
  // the same while the light swells in her face or falls: it stays open
  out['doom_down_'+n+'_beam']=clip(m,DOWN,'hold',t=>{const now=beam(falling(t),1);return open(now,1)},40);
  out['doom_limp_'+n+'_beam_wait']=clip(m,L,'loop',t=>open(beam(held('doom_limp_'+n,t),1),1),20);
 }
 // ---- both gone. The hand that was struck last drags her down, into the first pose of the bow
 const BOW=bowPose(1,0);
 const collapse=(state,fresh)=>clip(m,BROKEN,'hold',t=>{if(t>=BROKEN-.001)return structuredClone(BOW);const o={};
   for(const[i,n]of fresh.entries()){const d=i*.16,f=e=>{const u=Math.max(0,Math.min(1.15,(t-.1-d-e)/.72));return Math.min(1.04,u*u)};
    o[n]={fall:[f(0),f(.06),f(.14)],light:t<.1?1+5*t:Math.max(0,1.5*(1-(t-.1)/.18)),burst:t<.12?t/.12:Math.max(0,1-ease((t-.12)/.4))}}
   // her hips give with the first arm, long before it hangs
   const from=held(state,0,o,t),b=S(t,.05,.5)*(1-S(t,.6,1.3));R(from,'hips',[-4*b,0,0]);R(from,'torso',[-7*b,0,0]);R(from,'head',[-12*b,0,0]);mv_(from,'float',[0,-7*S(t,.1,.9),0]);
   return mix(from,bowPose(S(t,.35,BROKEN),0),S(t,.45,1.75))},30);
 out.doom_broken=collapse('doom',['left','right']);out.doom_broken_left=collapse('doom_limp_right',['left']);out.doom_broken_right=collapse('doom_limp_left',['right']);
 // a hit on her body while she casts: only the head
 out.doom_hurt=clip(m,.9,'once',t=>{const k=flinch(t),base=held('doom',0);return{head:{r:add(base.head.r,[-4*k,8*k,-5*k])},neck:{r:add(base.neck.r,[0,3*k,-2*k])}}},40);

 // ---- the beam over each state: the head, face, body and rings; the arms stay as they are
 function beam(now,k,shake=0){R(now,'neck',[-6*k,0,shake*.6]);R(now,'head',[-12*k+shake,0,0]);R(now,'torso',[2*k,0,0]);
  for(const r of RINGS)sc(now,r+'_tilt',1+.12*k);for(const[,n]of SIDES)mv_(now,'eye_'+n,[0,-.35*k,0]);return now}
 // When the hands in the ground cast, only her face opens. Her arms stay where they rest.
 const standing=t=>{const now=structuredClone(STAND),breath=Math.sin(t/L*TAU);
  mv_(now,'float',[0,2*breath,0]);R(now,'torso',[.8*breath,0,0]);return now};
 for(const s of [...Object.keys(STATES),'ground']){
  const base=(t,ts=t)=>s=='ground'?standing(t):held(s,t,{},ts);
  if(s!='ground')out[s+'_face_open']=clip(m,2.5,'hold',t=>open(held(s,t),ease((t-.3)/2.1)),20);
  // the light takes nearly 6 seconds, and she breathes on until it falls
  out[s+'_beam_charge']=clip(m,2*L,'hold',t=>{const now=beam(base(t),S(t,.1,2.1));for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*(t<3?10*t*t:90+60*(t-3))]);return open(now,ease((t-.9)/1.9))},20);
  out[s+'_beam_fire']=clip(m,1,'loop',t=>{const now=beam(base(0,t),1,Math.sin(t*9*TAU)*1.1+Math.sin(t*13*TAU)*.6);R(now,'head',[4,0,0]);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*360*t]);return open(now,1)},20);
  out[s+'_beam_end']=clip(m,LET_GO,'hold',t=>open(beam(base(s=='ground'?t*L/LET_GO:t),1-S(t,.2,2.4)),1-S(t,.15,1.8)),20)}
 return out}
