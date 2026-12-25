// Bula's animations, in model units (an eighth of a block in the game). Each clip plays alone and, unless it holds,
// ends where it started.
//  idle, walk               hovering: the arms breathe, the horses run, the clouds roll; drifting, he leans into it
//  staff_strike             the staff is raised and brought down ahead
//  throw                    five hands fling what they hold, which grows back
//  binding                  the golden ribbons lash out and the lower hands close
//  possess                  a cross of wood held out on high, its strings hanging, another hand plucking them
//  hurt, phase, spawn       spawn: the cloud gathers, he unfolds out of the globe
//  weak_start, weak, weak_end, weak_hurt   he comes down and bows until his face and the globe are by the ground
//  death                    the glass breaks, the freed magician rises out of it and goes, and he falls in on himself
// The bone "look" is never moved: the game turns it to the target.
import{clip}from'./celophane_anims.mjs';
import{add,sub,mul,dot,len,euler}from'./bula_lib.mjs';

const ARMS=['right_1','right_2','right_3','right_4','left_1','left_2','left_3','left_4'],side=n=>n.startsWith('right')?1:-1;
const HELD={right_1:'solid',right_2:'moon',right_3:'blossom',left_1:'shell',left_2:'staff',left_3:'sun'};
const ease=t=>{t=Math.max(0,Math.min(1,t));return t*t*(3-2*t)};
/** A value through the points [time, value], eased from each to the next. */
const at=(t,...k)=>{if(t<=k[0][0])return k[0][1];for(let i=1;i<k.length;i++)if(t<=k[i][0])return k[i-1][1]+(k[i][1]-k[i-1][1])*ease((t-k[i-1][0])/(k[i][0]-k[i-1][0]));return k.at(-1)[1]};
const S=Math.sin,TAU=Math.PI*2;
const add_=(now,b,c,v)=>{const o=now[b]??={};o[c]=c=='s'?(o[c]??1)*v:add(o[c]??[0,0,0],v)};
const R=(now,b,x,y=0,z=0)=>add_(now,b,'r',[x,y,z]),Pm=(now,b,x,y=0,z=0)=>add_(now,b,'p',[x,y,z]),Sc=(now,b,v)=>add_(now,b,'s',v);

export function animate(m){
 const bone=n=>{const b=m.bones.find(b=>b.name==n);if(!b)throw Error('no bone '+n);return b},names=m.bones.map(b=>b.name);
 const clouds=names.filter(n=>n.startsWith('cloud_')),horses=names.filter(n=>n.startsWith('horse_')),dangles=names.filter(n=>n.startsWith('dangle_')),
  flowers=names.filter(n=>n.startsWith('flower_')),ribbons=names.filter(n=>n.startsWith('ribbon_')),trinkets=names.filter(n=>n.startsWith('trinket_'));
 const apply=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
 const world=(now,n,v)=>{m.pose=now;const M=m.matrix(bone(n));m.pose=null;return apply(M,v??bone(n).pivot)};
 /** The parent's turn, without its scale, and what undoes its matrix. */
 const parentOf=(now,n)=>{const b=bone(n);m.pose=now;const M=b.parent?m.matrix(bone(b.parent)):[1,0,0,0,0,1,0,0,0,0,1,0];m.pose=null;
  const col=i=>[M[i],M[4+i],M[8+i]],k=len(col(0)),ax=[0,1,2].map(i=>mul(col(i),1/k));return{ax,k,inv:v=>{const d=sub(v,[M[3],M[7],M[11]]);return ax.map(a=>dot(a,d)/k)},turn:v=>ax.map(a=>dot(a,v)/k)}};
 /** Puts a bone's pivot at a place of the world, under its parent as posed now; w of the way from where it is. */
 const goTo=(now,n,W,w=1)=>{const b=bone(n),p=sub(parentOf(now,n).inv(W),b.pivot),had=now[n]?.p??[0,0,0];(now[n]??={}).p=add(had,mul(sub(p,had),w))};
 /** Gives a bone the turn with axes ex and ey in the world. */
 const face=(now,n,ex,ey,w=1)=>{const{ax}=parentOf(now,n),loc=v=>ax.map(a=>dot(a,v));(now[n]??={}).r=mul(euler(loc(ex),loc(ey)),w)};
 const under=n=>{const all=new Set([n]);for(let grew=true;grew;){grew=false;for(const b of m.bones)if(all.has(b.parent)&&!all.has(b.name)){all.add(b.name);grew=true}}return all};
 const UNDER=Object.fromEntries(names.map(n=>[n,under(n)]));
 // each bone's cube corners as made, so that a pose is measured without building every face
 let corners;const rest=()=>{if(corners)return corners;corners={};const R={};for(const n of names)R[n]=m.matrix(bone(n));
   for(const q of m.quads()){const M=R[q.b],set=corners[q.b]??=new Map();for(const p of q.p){const d=[p[0]-M[3],p[1]-M[7],p[2]-M[11]];set.set(p.map(v=>v.toFixed(2)).join(),[0,1,2].map(i=>M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2]))}}return corners};
 /** Lifts each of these bones until nothing on it is under the ground. */
 const ground=(now,list,floor=0,down=false)=>{const C=rest();for(const n of list){m.pose=now;let low=1e9;for(const b of UNDER[n])if(C[b]){const M=m.matrix(bone(b));for(const p of C[b].values())low=Math.min(low,M[4]*p[0]+M[5]*p[1]+M[6]*p[2]+M[7])}m.pose=null;
   if(low<floor||down&&low<1e9){const P=parentOf(now,n);Pm(now,n,...P.turn([0,floor-low,0]))}}};

 // ---- standing in the air
 /** p from 0 to 1 once a loop of L seconds; go: how hard he travels. */
 const alive=(p,L,go=0)=>{const now={},w=(k,ph=0)=>S(TAU*(p*k+ph));
  Pm(now,'body',0,2.2*w(1),0);R(now,'body',-go*9+.8*w(1,.2),0,.7*w(1,.45));
  for(const[i,n]of ARMS.entries()){const s=side(n),ph=i*.137;R(now,'arm_'+n,2.5*w(1,ph)+go*6,0,s*2.6*w(1,ph+.25));R(now,'fore_'+n,3*w(1,ph+.4),0,s*2*w(2,ph));R(now,'hand_'+n,4*w(2,ph+.1),s*5*w(1,ph),0)}
  Pm(now,'solid',0,2.4*w(2),0);R(now,'solid',0,360*p,0);R(now,'moon',0,0,6*w(1,.3));R(now,'sun',0,0,360*p*(go?.5:1));R(now,'shell',0,14*w(1),0);R(now,'blossom',0,0,7*w(2));
  R(now,'veil',5*w(2)+go*16,0,2*w(1));R(now,'cape',-2*w(1,.3)+go*14,0,0);R(now,'ruff',1.2*w(2,.1),0,0);
  R(now,'halo',0,0,-360*p/6);Pm(now,'halo_shard',2*w(1),2.5*w(2,.2),0);R(now,'halo_shard',0,0,20*w(1));
  for(const[i,n]of['wing_right','wing_left'].entries())R(now,n,go*8,(i?-1:1)*(5*w(1,.1)+go*10),0);
  // the stolen one stirs and lays its hand to the glass
  Pm(now,'spirit',0,.5*w(2,.3),0);R(now,'spirit_head',5*w(1,.6),0,4*w(1));R(now,'spirit_arm',0,0,8*at(p,[0,0],[.35,0],[.5,1],[.65,0],[1,0]));R(now,'spirit_tail',0,0,6*w(2));Sc(now,'globe',1+.015*w(3));
  Sc(now,'eye',at((p*2)%1,[0,1],[.9,1],[.94,.05],[.98,1]));
  for(const[i,n]of horses.entries()){const k=go?L*2:L,q=p*k+i*.31;R(now,n,0,0,7*S(TAU*q));Pm(now,n,-go*1.5*S(TAU*q+1),2*S(TAU*q+1.6),0)}
  for(const[i,n]of clouds.entries()){Pm(now,n,go?6*S(TAU*(p*2+i*.29)):1.6*S(TAU*(p+i*.29)),.9*S(TAU*(p+i*.17)),go*2.5*S(TAU*(p*2+i*.11)));Sc(now,n,1+.05*S(TAU*(p*2+i*.23)))}
  for(const[i,n]of dangles.entries())R(now,n,go*18+4*w(1,i*.13),0,5*w(1,i*.21));
  for(const[i,n]of ribbons.entries())R(now,n,go*12+3*w(1,i*.3),go*6*w(2,i*.2),4*w(2,i*.27));
  for(const[i,n]of flowers.entries())R(now,n,4*w(2,i*.1),0,6*w(1,i*.19));
  for(const[i,n]of trinkets.entries())Pm(now,n,0,3*w(1,i*.33),0);
  for(const[s,n]of[[1,'right'],[-1,'left']]){R(now,'charm_'+n,go*20,0,5*w(1,s*.2+.2));R(now,'antler_'+n,0,0,s*.8*w(1,.5));
   R(now,'thigh_'+n,1.5*w(1,s*.2),0,0);R(now,'shin_'+n,3*w(1,s*.2+.2)-go*12,0,0);R(now,'foot_'+n,4*w(1,s*.2+.4)-go*14,0,0)}
  R(now,'wheel',0,0,-360*p*(go?2:.5));R(now,'imp',0,0,360*p);R(now,'spiral',0,0,-360*p);R(now,'blue_rings',0,360*p*.5,0);
  return now};
 const L=8,idle=t=>alive(t/L,L),W=4;
 const out={idle:clip(m,L,'loop',idle,10),walk:clip(m,W,'loop',t=>alive(t/W,W,1),10)};
 /** A clip over the idle pose at its start, which it also ends on. */
 const acted=(length,loop,fn,rate=20)=>clip(m,length,loop,t=>{const now=idle(0),over=Math.min(1,t/.3,Math.max(0,(length-t)/.3));fn(now,t,over);return now},rate);

 // ---- the staff: up behind his head, then down and forward
 out.staff_strike=acted(1.8,'once',(now,t)=>{const up=at(t,[0,0],[.65,1],[.85,1],[1.05,0]),down=at(t,[.85,0],[1.05,1],[1.3,1],[1.8,0]);
  R(now,'arm_left_2',42*up-58*down,-18*down,-22*up+8*down);R(now,'fore_left_2',20*up-22*down);R(now,'hand_left_2',18*up-16*down);
  R(now,'body',5*up-13*down,9*up-12*down,0);Pm(now,'body',0,3*up-6*down,-6*down);
  for(const n of['right_1','right_2','right_3'])R(now,'arm_'+n,0,0,10*up+16*down);R(now,'veil',22*down);R(now,'cape',18*down);
  for(const n of dangles)R(now,n,24*at(t,[1,0],[1.2,1],[1.8,0]))});
 // ---- the throw: every full hand winds back and lets fly, together
 const THROW=[['right_1',0],['right_2',.06],['left_3',.12],['left_1',.18],['right_3',.24]];
 out.throw=acted(2.2,'once',(now,t)=>{for(const[n,d]of THROW){const s=side(n),back=at(t-d,[0,0],[.6,1],[.8,0]),fling=at(t-d,[.6,0],[.86,1],[1.2,.7],[1.7,0]);
    R(now,'arm_'+n,34*back-52*fling,s*(-10*fling),s*(14*back-6*fling));R(now,'fore_'+n,22*back-20*fling);R(now,'hand_'+n,26*back-34*fling);
    const h=HELD[n],fly=at(t-d,[.78,0],[1.35,1]),gone=t-d>1.35;
    // it leaves the hand, and another grows where it was
    if(!gone&&fly>0){const W0=world(now,h);goTo(now,h,add(W0,[s*14*fly,-10*fly+18*S(Math.PI*fly),-190*fly]));R(now,h,0,0,540*fly*s);Sc(now,h,1-.5*fly*fly)}
    if(gone)Sc(now,h,at(t-d,[1.36,0],[1.6,0],[2,1]))}
   const b=at(t,[0,0],[.6,1],[.9,-1],[1.6,0]);R(now,'body',5*b);Pm(now,'body',0,0,3*b)},30);
 // ---- the binding: the gold goes out from him, and the hands close on it
 out.binding=acted(2,'once',(now,t)=>{const k=at(t,[0,0],[.5,-.25],[.95,1],[1.35,1],[1.9,0]),q=Math.max(0,k),c=at(t,[.9,0],[1.15,1],[1.4,1],[1.8,0]);
  for(const[i,n]of ribbons.entries()){const s=i==0?1:i==1?-1:1,W0=world(now,n);R(now,n,-52*q,s*26*q,s*10*S(t*14+i)*q);Sc(now,n,1+.5*q);goTo(now,n,add(W0,[s*4*q,-2*q,-24*q]))}
  for(const n of['right_4','left_4']){const s=side(n);R(now,'arm_'+n,-44*k,s*-18*k,s*6*k);R(now,'fore_'+n,-22*k+14*c);R(now,'hand_'+n,-18*k+38*c,0,s*-14*c)}
  for(const n of['right_1','left_1','left_2'])R(now,'arm_'+n,-10*q,0,side(n)*-9*q);R(now,'body',-7*q);R(now,'veil',24*q)});
 // ---- possession: the cross goes up and out, and another hand plucks at it
 out.possess=acted(3.2,'once',(now,t)=>{const k=at(t,[0,0],[.6,1],[2.6,1],[3.2,0]),pull=k*at(t,[0,0],[.9,0],[1.1,1],[1.35,-.2],[1.6,1],[1.85,-.2],[2.1,1],[2.4,0],[3.2,0]);
  R(now,'arm_left_1',-34*k,24*k,6*k);R(now,'fore_left_1',-22*k+7*pull);R(now,'hand_left_1',-12*k+10*pull,0,9*pull);
  R(now,'arm_right_1',-52*k-12*pull,-30*k,-34*k);R(now,'fore_right_1',-20*k+16*pull);R(now,'hand_right_1',-28*k+40*pull);Sc(now,'solid',1-Math.min(1,k*2));
  Sc(now,'shell',1-Math.min(1,k*2));R(now,'body',-6*k+2*pull);R(now,'veil',14*k);
  const grow=at(t,[0,0],[.3,0],[1,1],[2.6,1],[3,0]);Sc(now,'extra_cross',Math.max(.02,Math.min(1,k*1.4)));Sc(now,'strings',Math.max(.02,grow));
  // held level before him, however the hand turns
  const C=bone('extra_cross').pivot,W0=world(now,'hand_left_1',C),want=add(W0,[14*k,8*k-6*pull,-14*k]);goTo(now,'extra_cross',want);face(now,'extra_cross',[1,0,.0],[.07*pull,1,0]);
  R(now,'strings',-20*k+9*pull,0,5*S(t*9)*k)},30);
 // ---- struck
 out.hurt=clip(m,.45,'once',t=>{const now=idle(0),k=at(t,[0,0],[.07,1],[.45,0]);R(now,'body',7*k,0,-3*k);Pm(now,'body',0,0,4*k);
  for(const n of ARMS)R(now,'arm_'+n,9*k,0,side(n)*7*k);R(now,'veil',26*k);R(now,'spirit',0,0,9*k);Sc(now,'eye',1-.7*k);
  for(const n of clouds)Sc(now,n,1-.06*k);return now},30);
 out.phase=acted(1.5,'once',(now,t)=>{const k=at(t,[0,0],[.35,1],[1.1,1],[1.5,0]),r=S(t*42)*k;
  for(const[i,n]of ARMS.entries()){const s=side(n);R(now,'arm_'+n,14*k,0,s*(i%4<2?24:-12)*k+2.5*r);R(now,'hand_'+n,-20*k)}
  R(now,'body',9*k+1.2*r);R(now,'halo',0,0,-240*ease(t/1.5)*-1);Sc(now,'halo',1+.18*k);R(now,'veil',-20*k+8*r);
  for(const n of ribbons)Sc(now,n,1+.35*k);for(const n of horses)Pm(now,n,0,5*k,0);for(const n of clouds)Sc(now,n,1+.14*k);Sc(now,'eye',1+.25*k)});
 // ---- the arrival: the cloud gathers, the globe lights, and he grows out of it
 // timed over 3.5 and played in 2.5, as long as an arrival takes
 out.spawn=clip(m,2.5,'once',time=>{const t=time*1.4;const now=idle(0),all=ease((t-2.6)/.9),g=at(t,[.5,0],[2.4,1]),mix=(n)=>{};
  for(const[i,n]of clouds.entries()){const c=ease((t-.02*(i%9))/1.1),W0=bone(n).pivot;Sc(now,n,Math.max(.02,c));Pm(now,n,W0[0]*1.4*(1-c),-4*(1-c),W0[2]*1.4*(1-c))}
  const hub=world({},'globe');
  // he grows from the globe outward
  const k=.04+.96*g;Sc(now,'body',k);Pm(now,'body',...mul(sub(hub,bone('body').pivot),1-k));
  Sc(now,'globe',at(t,[0,0],[.6,1/k*.9],[2.4,1],[3.5,1]));
  for(const[i,n]of ARMS.entries()){const s=side(n),u=1-ease((t-1.5-.08*i)/1);R(now,'arm_'+n,-30*u,s*-40*u,s*-28*u);R(now,'fore_'+n,-50*u);const h=HELD[n];if(h)Sc(now,h,Math.max(.02,ease((t-2.4-.08*i)/.4)))}
  R(now,'halo',0,0,-540*(1-ease((t-1)/2.3)));Sc(now,'halo',at(t,[0,0],[1.4,0],[2.6,1]));
  Sc(now,'eye',at(t,[0,0],[2.7,0],[2.85,1.3],[3.2,1]));R(now,'veil',-30*(1-all));
  for(const[i,n]of horses.entries()){const u=ease((t-1.8-.15*i)/.8);Sc(now,n,Math.max(.02,u));Pm(now,n,28*(1-u),-6*(1-u),18*(1-u))}
  for(const n of ribbons)Sc(now,n,Math.max(.02,ease((t-2.4)/.8)));return now},20);

 // ---- the weak state: he sinks until the cloud spreads on the ground, and bows until the globe and his face are by it
 const bowed=(u,breath=0,full=true)=>{const now=idle(0),e=ease(u),b=S(breath),lean=72+1.6*b;
  for(const n of ARMS)for(const p of['arm_','fore_','hand_'])delete now[p+n];
  R(now,'body',-lean*e);Pm(now,'body',0,(-37+1.2*b)*e,6*e);
  // the face stays turned to whoever stands before him
  R(now,'head',(86+2*b)*e);R(now,'ruff',34*e);R(now,'veil',-6*e+3*b*e);Sc(now,'eye',at(u,[0,1],[.5,.3],[1,.8])+.06*b*e);
  R(now,'halo',44*e);R(now,'cape',40*e+2*b*e);for(const n of['wing_right','wing_left'])R(now,n,34*e,(n=='wing_right'?-1:1)*22*e,0);
  for(const[s,n]of[[1,'right'],[-1,'left']]){const ex=[1,0,0];
   // the legs lie out on the ground to either side
   const hip=world(now,'thigh_'+n);face(now,'thigh_'+n,[Math.cos(.42*e),0,s*Math.sin(.42*e)],[0,1,0]);R(now,'shin_'+n,66*e,0,s*14*e);R(now,'foot_'+n,30*e)}
  for(const[i,n]of ARMS.entries()){const s=side(n),low=n.endsWith('4');R(now,'arm_'+n,(low?30:52)*e+1.5*b,s*(low?0:-12)*e,s*(n.endsWith('1')?-34:n.endsWith('2')?-20:low?2:-8)*e);R(now,'fore_'+n,(low?18:10)*e,0,s*(low?0:-12)*e);R(now,'hand_'+n,(low?20:8)*e)}
  if(now.staff)delete now.staff;R(now,'sun',0,0,0);Sc(now,'solid',1-.3*e);
  for(const[i,n]of clouds.entries()){const P=bone(n).pivot;Pm(now,n,P[0]*.22*e,-3*e,P[2]*.22*e+.6*b*e);Sc(now,n,1-.3*e)}
  for(const[i,n]of dangles.entries())R(now,n,62*e,0,0);
  for(const[i,n]of horses.entries()){R(now,n,0,0,(i%2?-1:1)*24*e);Pm(now,n,bone(n).pivot[0]*.35*e,-6*e,10*e)}
  if(u>0){// the staff drops and lies beside him, its star ahead
   const W0=world(now,'staff'),h=ease(u*1.2-.2);face(now,'staff',[1,0,0],[-.3*h,1-h*.985,-.95*h]);goTo(now,'staff',add(W0,mul(sub([-62,5,-30],W0),h)))}
  if(full&&u>0){for(const n of['thigh_right','thigh_left'])ground(now,[n],0,u==1);ground(now,ARMS.map(n=>'hand_'+n));ground(now,['staff','moon','sun','shell','blossom','solid','ribbon_right','ribbon_left','ribbon_low','wheel',...horses,...dangles,...flowers,'halo'])}
  return now};
 out.weak_start=clip(m,2,'hold',t=>bowed(t/2),10);out.weak=clip(m,4,'loop',t=>bowed(1,t/2*TAU),8);out.weak_end=clip(m,1.5,'hold',t=>bowed(1-t/1.5),10);
 out.weak_hurt=(()=>{const down=bowed(1),keep=['head','veil','spirit','eye','ruff','globe'];return clip(m,.4,'once',t=>{const now={},k=at(t,[0,0],[.07,1],[.4,0]);
   for(const b of keep)if(down[b])now[b]=structuredClone(down[b]);R(now,'head',9*k,6*k,-5*k);R(now,'veil',18*k);R(now,'spirit',0,0,10*k);Sc(now,'eye',1-.6*k);Sc(now,'globe',1+.08*k);return now},30)})();

 // ---- the death: the glass breaks, the magician goes free, and what took him falls in on itself
 out.death=clip(m,5,'hold',t=>{const now=idle(0),slack=ease((t-.3)/1.4),fall=ease((t-3.4)/1.5),shudder=at(t,[0,0],[.3,1],[1.2,0]);
  R(now,'body',-34*slack-28*fall+3*S(t*40)*shudder);Pm(now,'body',0,-14*slack-48*fall,0);
  for(const[i,n]of ARMS.entries()){const s=side(n),u=ease((t-.5-.12*i)/1);R(now,'arm_'+n,14*u,0,s*-30*u);R(now,'fore_'+n,26*u,0,s*-16*u);R(now,'hand_'+n,34*u)
   const h=HELD[n];if(h){const d=ease((t-.8-.14*i)/.9);if(d>0){const W0=world(now,h);goTo(now,h,[W0[0],W0[1]*(1-d*d)+4*d,W0[2]-8*d]);R(now,h,0,0,s*100*d)}}}
  R(now,'head',-22*slack);Sc(now,'eye',at(t,[0,1],[.2,1.5],[1.6,1.1],[2.6,.3],[3.2,0]));R(now,'veil',30*fall);
  // the glass swells and is gone
  Sc(now,'glass',at(t,[0,1],[.9,1.05],[1.15,1.5],[1.35,0]));
  R(now,'halo',60*fall,0,40*slack);Pm(now,'halo',0,-58*ease((t-2)/1.6),10*fall);
  for(const[i,n]of clouds.entries()){const c=ease((t-2.6-.05*(i%7))/2),P=bone(n).pivot;Pm(now,n,P[0]*.9*c,-3*c,P[2]*.9*c);Sc(now,n,1-.98*c)}
  for(const[i,n]of horses.entries()){const c=ease((t-1.4-.18*i)/1.6),dir=bone(n).pivot[0]>0?1:-1;Pm(now,n,dir*90*c,14*S(Math.PI*c),-40*c);R(now,n,0,0,dir*-20*c);Sc(now,n,1-ease((t-2.6-.18*i)/.8))}
  for(const n of ribbons){R(now,n,20*slack,0,30*fall);Sc(now,n,1-fall)}
  // it all grows small as it goes down
  const end=ease((t-4)/1);if(end>0){Sc(now,'body',1-.92*end);Pm(now,'body',...mul(sub([0,8,-20],bone('body').pivot),end*.6))}
  // the freed one: out of the broken glass, grown to a person's height, upward, and gone in light
  const free=ease((t-1.3)/1.5),rise=ease((t-2.6)/2),from=world({},'spirit'),to=add(from,[0,14*free+80*rise,-22*free]);
  goTo(now,'spirit',to);face(now,'spirit',[Math.cos(rise*4),0,-Math.sin(rise*4)],[0,1,0]);
  const own=parentOf(now,'spirit').k;Sc(now,'spirit',(1+1.5*free)*(1-ease((t-4.5)/.45))/own);
  R(now,'spirit_arm',0,0,45*at(t,[1.8,0],[2.6,1]));R(now,'spirit_head',0,0,-18*free);R(now,'spirit_tail',26*S(t*5)*rise,0,0);return now},20);
 for(const A of Object.values(out))for(const b of Object.keys(A.keys)){bone(b);if(b=='look')throw Error('look is the game\'s')}
 return out}
