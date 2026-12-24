// Celophane's Doom (#178): the dark light in her palms, the damage her hands take, and the clips of the cast.
// The bones beginning with `extra_` are only drawn when the fight shows them.
import{sub,add,mul,unit,lerp,ease,h2,angles,T,turn,frame}from'./celophane_lib.mjs';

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

export function doomClips({m,ARM,CHAINS,set,R,mv_,sc,fingers,clip,bowPose,open}){
 const SIDES=[[-1,'left'],[1,'right']];
 const RINGS=['ring1','ring2','ring3'];
 const L=4,TAU=Math.PI*2;
 const jolt=(t,a,len)=>t<a||t>a+len?0:Math.sin((t-a)/len*Math.PI);
 /** Every bone of the two lights: hidden, or each ball at its size. */
 const balls=n=>['light_'+n,...[1,2,3,4].map(h=>`extra_light${h}_${n}`)];
 /**
  * The cast. h.left and h.right each: up (0 as she stands, 1 raised), fall (0 raised, 1 hanging dead),
  * light (0 none, 1 full), hit (a flinch) and burst. t: where in the breathing of the loop.
  */
 function cast(h,t,ts=t){const now={},w=Math.max(h.left.up,h.right.up),lean=h.left.fall-h.right.fall,strain=Math.abs(lean),k=t/L*TAU,br=Math.sin(k),tr=Math.sin(k*28)*(.5+strain)*w;
  // toward the hole, and toward the hand that still casts
  R(now,'torso',[(-4-4*strain+br)*w,-5*lean,-7*lean+.3*tr]);R(now,'hips',[0,0,-2.5*lean]);R(now,'neck',[(5-3*strain)*w,0,-3*lean]);
  R(now,'head',[(12+1.2*br)*w-4*strain,-4*lean,-5*lean+.5*tr]);mv_(now,'float',[5*lean,(4+2*br)*w-3*strain,-3*w]);
  for(const[s,n]of SIDES){const q=h[n],A=ARM[n],live=q.up*(1-q.fall),dir=(up,down)=>unit(lerp(up,down,q.fall));
   const pull=br*.02+strain*.08,sh=tr*.008;
   if(q.up>0){set(now,'arm_'+n,frame(dir([s*.86,.34+pull*.6,-.38-pull],[s*.2,-.97,.06]),[0,0,-1]),q.up);
    set(now,'forearm_'+n,frame(dir([s*(.3+sh),.9,-.34-pull],[s*.07,-1,-.14]),[0,0,-1]),q.up);
    set(now,'hand_'+n,frame(dir([s*(.14+sh),.96,-.24-pull],[-s*.08,-1,-.04]),unit(lerp([0,.3,-1],[-s,0,-.4],q.fall))),q.up);
    fingers(now,n,(F,i,j)=>add(mul(sub(F.flat[j],F.rest[j]),live),F.names.length==2?[0,0,0]:[[5,11,12][j]*(live*(1+strain))+[8,14,12][j]*q.fall,0,0]));
    const sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],[s*.3,-1,.3]),q.up*(1-q.fall))}
   mv_(now,'shoulder_'+n,[0,2.2*live,0]);R(now,'shoulder_'+n,[0,0,s*4*live]);
   if(q.hit){R(now,'arm_'+n,[9*q.hit,0,-s*4*q.hit]);R(now,'forearm_'+n,[10*q.hit,0,-s*5*q.hit]);R(now,'hand_'+n,[16*q.hit,0,-s*8*q.hit]);R(now,'head',[-3*q.hit,-s*5*q.hit,0]);R(now,'torso',[2*q.hit,-s*3*q.hit,0])}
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
  for(const[i,r]of RINGS.entries()){R(now,r+'_tilt',[(-9+1.5*Math.sin(k+i))*w,0,-6*lean]);R(now,r,[0,0,(i==1?-1:1)*360*t/L*(t<L+.001?1:0)*w])}
  return now}
 const hand=(o={})=>({up:1,fall:0,light:1,hit:0,...o}),DOWNED={fall:1,light:0};
 const STATES={doom:{left:{},right:{}},doom_limp_left:{left:DOWNED,right:{}},doom_limp_right:{left:{},right:DOWNED}};
 const held=(state,t,o={},ts)=>cast({left:hand({...STATES[state].left,...o.left}),right:hand({...STATES[state].right,...o.right})},t,ts);
 const out={};
 // the raise: slow, and the light grows once the hands are up
 out.doom_start=clip(m,3,'hold',t=>{const q={up:ease(t/2.5),light:ease((t-1.2)/1.8)};return cast({left:hand(q),right:hand(q)},0)},20);
 for(const s of Object.keys(STATES))out[s]=clip(m,L,'loop',t=>held(s,t),20);
 for(const[,n]of SIDES){const other=n=='left'?'right':'left';
  // struck: with both up, and as the only one left
  for(const[name,state]of[['doom_hit_'+n,'doom'],['doom_last_hit_'+n,'doom_limp_'+other]])out[name]=clip(m,.5,'once',t=>held(state,0,{[n]:{hit:t<.08?t/.08:1-ease((t-.08)/.42)}}),40);
  // shot down: the light bursts, the arm falls, swings once and hangs
  const falling=t=>{const f=Math.max(0,Math.min(1,(t-.2)/.55));return f*f+(t>.75?-.07*Math.sin((t-.75)/.25*Math.PI):0)};
  const shot=(t,len=1)=>({fall:falling(t),light:t<.1?1+.5*t/.1:Math.max(0,1.5*(1-(t-.1)/.18)),hit:jolt(t,0,.3),burst:t<.12?t/.12:Math.max(0,1-ease((t-.12)/.4))});
  out['doom_down_'+n]=clip(m,1,'hold',t=>held('doom',0,{[n]:shot(t)}),40)}
 // both gone: she falls forward, into the first pose of the bow
 const mix=(a,b,k)=>{const now={};for(const bone of new Set([...Object.keys(a),...Object.keys(b)])){const x=a[bone]??{},y=b[bone]??{};now[bone]={};
   for(const c of new Set([...Object.keys(x),...Object.keys(y)])){const rest=c=='s'?1:[0,0,0],p=x[c]??rest,q=y[c]??rest;
    now[bone][c]=c=='s'?p+(q-p)*k:p.map((v,i)=>{let to=q[i];if(c=='r')to+=360*Math.round((v-to)/360);return v+(to-v)*k})}}return now};
 const BOW=bowPose(1,0);
 const collapse=(state,fresh)=>clip(m,2.5,'hold',t=>{if(t>=2.499)return structuredClone(BOW);const o={};
   for(const n of fresh){const f=Math.max(0,Math.min(1,(t-.15)/.6));o[n]={fall:f*f,light:t<.1?1+5*t:Math.max(0,1.5*(1-(t-.1)/.18)),hit:jolt(t,0,.3),burst:t<.12?t/.12:Math.max(0,1-ease((t-.12)/.4))}}
   const u=ease((t-.6)/1.9),from=held(state,0,o);return mix(from,bowPose(u,0),ease((t-.6)/1.1))},20);
 out.doom_broken=collapse('doom',['left','right']);out.doom_broken_left=collapse('doom_limp_right',['left']);out.doom_broken_right=collapse('doom_limp_left',['right']);
 // a hit on her body while she casts: only the head
 out.doom_hurt=clip(m,.4,'once',t=>{const k=t<.08?t/.08:1-ease((t-.08)/.32),base=held('doom',0);return{head:{r:add(base.head.r,[-4*k,8*k,-6*k])},neck:{r:add(base.neck.r,[0,3*k,-2*k])}}},40);
 // the beam over each state: the head, face, body and rings; the arms stay as they are
 function beam(now,k,shake=0){R(now,'neck',[-6*k,0,shake*.6]);R(now,'head',[-12*k+shake,0,0]);R(now,'torso',[2*k,0,0]);
  for(const r of RINGS)sc(now,r+'_tilt',1+.12*k);for(const[,n]of SIDES)mv_(now,'eye_'+n,[0,-.35*k,0]);return now}
 for(const s of Object.keys(STATES)){
  out[s+'_face_open']=clip(m,2.5,'hold',t=>open(held(s,t),ease((t-.3)/2.1)),20);
  out[s+'_beam_charge']=clip(m,3,'hold',t=>{const now=beam(held(s,t),ease(t/1.6),t>1.8?Math.sin(t*38)*(t-1.8)*.7:0);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*90*(t/3)**2]);return open(now,ease((t-.9)/1.9))},20);
  out[s+'_beam_fire']=clip(m,1,'loop',t=>{const now=beam(held(s,0,{},t),1,Math.sin(t*9*TAU)*1.1+Math.sin(t*13*TAU)*.6);R(now,'head',[4,0,0]);for(const[i,r]of RINGS.entries())R(now,r,[0,0,(i==1?-1:1)*360*t]);return open(now,1)},20);
  out[s+'_beam_end']=clip(m,1.5,'hold',t=>open(beam(held(s,t),1-ease((t-.3)/1.2)),1-ease(t/1.1)),20)}
 return out}
