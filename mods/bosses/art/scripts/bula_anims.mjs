// Bula's animations, in model units (an eighth of a block in the game). Each clip plays alone and, unless it holds,
// ends where it started.
//  idle, walk               hovering: the arms breathe, the horses run, the clouds roll; drifting, he leans into it
//  staff_strike             the staff is raised and brought down ahead
//  throw                    five hands fling what they hold, which grows back
//  binding                  the golden ribbons lash out and the lower hands close
//  possess                  a cross of wood held out on high, its strings hanging, another hand plucking them
//  peel                     his surface breaks, from the globe outward: the change into his second worn state
//  hurt, phase, spawn       spawn: his pieces drift together about the globe, and he unfolds
//  weak_start, weak, weak_end, weak_hurt   he comes down and bows until his face and the globe are by the ground
//  death                    the glass breaks, the freed magician rises out of it and goes, and he comes apart in the air
// The bone "look" is never moved: the game turns it to the target.
import{clip}from'./celophane_anims.mjs';
import{add,sub,mul,dot,len,euler}from'./bula_lib.mjs';
import{attacks}from'./bula_attacks.mjs';

const ARMS=['right_1','right_2','right_3','right_4','left_1','left_2','left_3','left_4'],side=n=>n.startsWith('right')?1:-1;
const HELD={right_1:'solid',right_2:'moon',right_3:'blossom',left_1:'shell',left_2:'staff',left_3:'sun'};
/** His arms in the order in which a movement goes round them. */
const WHEEL=['right_4','right_3','right_2','right_1','left_1','left_2','left_3','left_4'];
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
  Pm(now,'body',1.4*w(1,.35),3.4*w(1),0);R(now,'body',-go*9+1.2*w(1,.2),1.4*w(1,.55),1.5*w(1,.45));
  // the head follows the body a while later, and leans to whatever it hears
  R(now,'head',1.6*w(1,-.05),0,2.6*w(1,.3)+1.2*w(2,.1));
  for(const[i,n]of ARMS.entries()){const s=side(n),ph=i*.137;R(now,'arm_'+n,1.6*w(1,ph)+go*6,0,s*1.6*w(1,ph+.25));R(now,'fore_'+n,2*w(1,ph+.4),0,s*1.2*w(2,ph));R(now,'hand_'+n,2.5*w(2,ph+.1),s*3*w(1,ph),0);
   // one after another, round the wheel of his arms, each is lifted from the shoulder, and its hand opens last
   const turn=WHEEL.indexOf(n)/8,lift=d=>Math.pow(.5+.5*Math.cos(TAU*(p-turn-d)),4)*(n=='left_2'?.4:n.endsWith('4')?.45:1);
   R(now,'arm_'+n,-3*lift(0),0,s*8*lift(0));R(now,'fore_'+n,-7*lift(.03),0,s*6*lift(.03));R(now,'hand_'+n,9*lift(.065),s*-7*lift(.065),s*6*lift(.065))}
  Pm(now,'solid',0,2.4*w(2),0);R(now,'solid',0,360*p,0);R(now,'moon',0,0,6*w(1,.3));R(now,'sun',0,0,360*p*(go?.5:1));R(now,'shell',0,14*w(1),0);R(now,'blossom',0,0,7*w(2));
  R(now,'veil',5*w(2)+go*16,0,2*w(1));R(now,'cape',-2*w(1,.3)+go*14,0,0);R(now,'ruff',1.2*w(2,.1),0,0);
  R(now,'halo',0,0,-360*p/6);Pm(now,'halo_shard',2*w(1),2.5*w(2,.2),0);R(now,'halo_shard',0,0,20*w(1));
  for(const[i,n]of['wing_right','wing_left'].entries())R(now,n,go*8,(i?-1:1)*(5*w(1,.1)+go*10),0);
  // the stolen one stirs and lays its hand to the glass
  Pm(now,'spirit',0,.5*w(2,.3),0);R(now,'spirit_head',5*w(1,.6),0,4*w(1));R(now,'spirit_arm',0,0,8*at(p,[0,0],[.35,0],[.5,1],[.65,0],[1,0]));R(now,'spirit_tail',0,0,6*w(2));Sc(now,'globe',1+.015*w(3));
  Sc(now,'eye',at((p*2)%1,[0,1],[.9,1],[.94,.05],[.98,1]));
  for(const[i,n]of horses.entries()){const k=go?L*.75:L*.5,q=p*k+i*.31;R(now,n,0,0,7*S(TAU*q));Pm(now,n,-go*1.5*S(TAU*q+1),2*S(TAU*q+1.6),0)}
  for(const[i,n]of clouds.entries()){Pm(now,n,go?6*S(TAU*(p*2+i*.29)):1.6*S(TAU*(p+i*.29)),.9*S(TAU*(p+i*.17)),go*2.5*S(TAU*(p*2+i*.11)));Sc(now,n,1+.05*S(TAU*(p*2+i*.23)))}
  for(const[i,n]of dangles.entries())R(now,n,go*18+4*w(1,i*.13),0,5*w(1,i*.21));
  for(const[i,n]of ribbons.entries())R(now,n,go*12+3*w(1,i*.3),go*6*w(2,i*.2),4*w(2,i*.27));
  for(const[i,n]of flowers.entries())R(now,n,4*w(2,i*.1),0,6*w(1,i*.19));
  for(const[i,n]of trinkets.entries())Pm(now,n,0,3*w(1,i*.33),0);
  for(const[s,n]of[[1,'right'],[-1,'left']]){R(now,'charm_'+n,go*20,0,5*w(1,s*.2+.2));R(now,'antler_'+n,0,0,s*.8*w(1,.5));
   R(now,'thigh_'+n,1.5*w(1,s*.2),0,0);R(now,'shin_'+n,3*w(1,s*.2+.2)-go*12,0,0);R(now,'foot_'+n,4*w(1,s*.2+.4)-go*14,0,0)}
  R(now,'wheel',0,0,-360*p*(go?2:.5));R(now,'imp',0,0,360*p);R(now,'spiral',0,0,-360*p);R(now,'blue_rings',0,360*p*.5,0);
  return now};
 const L=12,idle=t=>alive(t/L,L),W=8;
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
 // when the hands close, and the last pull at the strings
 out.binding.moment=1.15;out.possess.moment=2.1;
 // ---- struck
 // the game cuts it off after half a second
 out.hurt=clip(m,.5,'once',t=>{const now=idle(0),k=at(t,[0,0],[.12,1],[.5,0]),late=at(t,[.06,0],[.24,1],[.5,0]);R(now,'body',1.8*k,0,-.8*k);
  for(const n of ARMS)R(now,'fore_'+n,3*late,0,side(n)*2.5*late);R(now,'head',5*k,0,-3*k);R(now,'veil',24*late);R(now,'ruff',3*late);R(now,'spirit',0,0,9*late);Sc(now,'eye',1-.75*k);
  for(const n of dangles)R(now,n,9*late);for(const n of['right','left'])R(now,'charm_'+n,10*late);return now},30);
 out.phase=acted(1.5,'once',(now,t)=>{const k=at(t,[0,0],[.35,1],[1.1,1],[1.5,0]),r=S(t*42)*k;
  for(const[i,n]of ARMS.entries()){const s=side(n);R(now,'arm_'+n,14*k,0,s*(i%4<2?24:-12)*k+2.5*r);R(now,'hand_'+n,-20*k)}
  R(now,'body',9*k+1.2*r);R(now,'halo',0,0,-240*ease(t/1.5)*-1);Sc(now,'halo',1+.18*k);R(now,'veil',-20*k+8*r);
  for(const n of ribbons)Sc(now,n,1+.35*k);for(const n of horses)Pm(now,n,0,5*k,0);for(const n of clouds)Sc(now,n,1+.14*k);Sc(now,'eye',1+.25*k)});
 /** Drawn in about the globe, k from 0 to 1 for each arm by its place in the wheel; the shoulder leads, the hand follows. */
 const gathered=(now,k)=>{for(const n of ARMS){const s=side(n),i=WHEEL.indexOf(n),u=k(i,0),v=k(i,1),w=k(i,2),up=n.endsWith('1')||n.endsWith('2'),q=n=='left_2'?.35:1;
   R(now,'arm_'+n,(up?-16:-9)*u*q,0,s*(up?-15:-5)*u*q);R(now,'fore_'+n,-15*v*q,0,s*-9*v*q);R(now,'hand_'+n,-16*w*q,s*10*w*q,0)}};
 // ---- his surface breaks: he gathers himself about the globe, then opens arm by arm while the light runs out from it
 // (Bula.PEEL_FROM), hangs there open, and takes himself back
 out.peel=clip(m,8.7,'once',t=>{const now=idle(0),still=at(t,[0,0],[1.5,1],[2.05,1],[3.4,0]),light=at(t,[1.95,0],[3.7,1],[5.7,.92],[8.2,0]),shake=at(t,[1.2,0],[1.9,1],[2.6,.25],[5.4,.1],[6,0]);
  gathered(now,(i,part)=>at(t,[.1*part,0],[1.45+.12*part,1],[2.0+.09*i+.13*part,1],[3.3+.09*i+.13*part,0]));
  for(const n of ARMS){const s=side(n),i=WHEEL.indexOf(n),o=d=>at(t,[2.0+.11*i+d,0],[3.6+.11*i+d,1],[4.6+d,.9],[5.8+.07*i+d,.94],[7.7+.09*i+d*.8,0]),q=n=='left_2'?.45:n.endsWith('4')?.8:1;
   R(now,'arm_'+n,10*o(0)*q,0,s*21*o(0)*q);R(now,'fore_'+n,9*o(.14)*q,0,s*15*o(.14)*q);R(now,'hand_'+n,-17*o(.3)*q+3*S(t*2.1+i)*o(.3),s*-12*o(.3)*q,s*9*o(.3)*q)}
  R(now,'body',-7*still+8*light+.5*S(t*34)*shake,1.5*S(t*1.3)*light,.45*S(t*29)*shake);Pm(now,'body',0,-3*still+8*light,3*light);
  R(now,'head',-13*still+15*at(t,[2.1,0],[3.9,1],[5.1,.8],[6.3,0]),0,5*at(t,[4.2,0],[5.6,1],[7.8,0]));R(now,'ruff',6*light);R(now,'veil',-10*still+26*at(t,[2.3,0],[3.3,1],[5.8,.45],[7.9,0])+3*S(t*5)*light);
  Sc(now,'eye',at(t,[0,1],[1.3,.06],[2.3,.06],[3.3,1.35],[5.6,1.2],[7.4,1]));Sc(now,'globe',at(t,[0,1],[1.9,.93],[2.5,1.16],[4.6,1.06],[7.8,1]));
  R(now,'halo',0,0,-300*ease((t-1.4)/6.8));Sc(now,'halo',1+.09*light);R(now,'cape',14*at(t,[2.4,0],[4.1,1],[6,.6],[8.4,0]));
  for(const[i,n]of['wing_right','wing_left'].entries())R(now,n,-8*still,(i?-1:1)*(-10*still+24*at(t,[2.3,0],[4,1],[6,.8],[8.2,0])),0);
  for(const[i,n]of dangles.entries())R(now,n,15*at(t,[2.5+.05*i,0],[3.5+.05*i,1],[4.7,-.5],[6,.3],[7.5,0]),0,6*S(t*2.4+i)*light);
  for(const n of['right','left'])R(now,'charm_'+n,16*at(t,[2.4,0],[3.4,1],[4.6,-.5],[5.8,.25],[7.2,0]));
  for(const[i,n]of ribbons.entries()){R(now,n,-14*light,(i-1)*-9*light,5*S(t*1.9+i)*light);Sc(now,n,1+.12*light)}
  for(const[s,n]of[[1,'right'],[-1,'left']]){R(now,'thigh_'+n,3*still-5*light,s*-4*light,0);R(now,'shin_'+n,10*still-9*at(t,[2.5,0],[4.1,1],[6,.7],[8.3,0]));R(now,'foot_'+n,8*still-10*at(t,[2.8,0],[4.4,1],[6,.6],[8.5,0]))}
  for(const[i,n]of clouds.entries()){const P=bone(n).pivot;Pm(now,n,P[0]*(-.1*still+.2*light),1.5*S(t*1.7+i)*light,P[2]*(-.1*still+.2*light))}
  for(const[i,n]of horses.entries())Pm(now,n,0,(-3*still+7*light)+1.5*S(t*3+i)*light,-6*light);
  Pm(now,'spirit',0,1.5*light,0);R(now,'spirit_arm',0,0,24*at(t,[2.2,0],[3.4,1],[5.5,.6],[7.6,0]));return now},20);

 // ---- the arrival: his pieces drift together, the globe first (Bula.scattered), into a figure bent about it, which
 // then unfolds
 out.spawn=clip(m,4.2,'once',t=>{const now=idle(0),bent=at(t,[0,1],[2.3,1],[3.6,0]),open=at(t,[2.6,0],[3.5,1],[4.2,0]);
  gathered(now,(i,part)=>at(t,[0,1],[2.2+.06*i+.1*part,1],[3.4+.06*i+.1*part,0]));
  for(const n of ARMS){const s=side(n),i=WHEEL.indexOf(n),q=n=='left_2'?.4:1,o=at(t,[2.6+.05*i,0],[3.5+.03*i,1],[4.2,0]);R(now,'arm_'+n,0,0,s*9*o*q);R(now,'hand_'+n,-8*o*q)}
  R(now,'body',-13*bent+4*open);Pm(now,'body',0,-3*bent+3*open,0);R(now,'head',-20*bent+7*open);R(now,'veil',-12*bent+18*open);R(now,'ruff',5*open);
  Sc(now,'eye',at(t,[0,.04],[2.9,.04],[3.25,1.25],[3.9,1]));Sc(now,'globe',at(t,[0,.02],[.7,1.12],[1.5,1]));Sc(now,'spirit',at(t,[0,.02],[.4,.02],[1.3,1]));
  R(now,'halo',0,0,-220*(1-ease(t/4)));R(now,'cape',12*bent);for(const[i,n]of['wing_right','wing_left'].entries())R(now,n,0,(i?-1:1)*(-14*bent+12*open),0);
  for(const n of dangles)R(now,n,10*open);for(const n of['right','left']){R(now,'shin_'+n,14*bent-5*open);R(now,'foot_'+n,10*bent-6*open);R(now,'charm_'+n,9*open)}
  for(const[i,n]of clouds.entries()){const c=1-ease((t-.03*(i%9))/1.9),P=bone(n).pivot;Pm(now,n,P[0]*.7*c,-4*c,P[2]*.7*c)}
  for(const[i,n]of horses.entries()){const u=1-ease((t-1.5-.2*i)/1.6);Pm(now,n,26*u,-7*u,16*u)}return now},20);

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
 out.weak_start=clip(m,2.5,'hold',t=>{const now=bowed(Math.max(0,(t-.45)/2.05)),k=at(t,[0,0],[.4,1],[1.1,0]);R(now,'body',7*k,0,2*k);Pm(now,'body',0,4*k,0);R(now,'head',10*k);R(now,'veil',20*k);for(const n of ARMS)R(now,'hand_'+n,-14*k);return now},12);out.weak=clip(m,4,'loop',t=>bowed(1,t/2*TAU),8);out.weak_end=clip(m,2.2,'hold',t=>{const now=bowed(1-Math.min(1,t/1.9)),k=at(t,[1.2,0],[1.8,1],[2.2,0]);R(now,'body',3*k);R(now,'head',5*k);for(const n of ARMS)R(now,'arm_'+n,0,0,side(n)*6*k);return now},12);
 out.weak_hurt=(()=>{const down=bowed(1),keep=['head','veil','spirit','eye','ruff','globe'];return clip(m,.4,'once',t=>{const now={},k=at(t,[0,0],[.07,1],[.4,0]);
   for(const b of keep)if(down[b])now[b]=structuredClone(down[b]);R(now,'head',9*k,6*k,-5*k);R(now,'veil',18*k);R(now,'spirit',0,0,10*k);Sc(now,'eye',1-.6*k);Sc(now,'globe',1+.08*k);return now},30)})();

 // ---- the death: the glass breaks, the magician goes free, and what took him comes apart in the air (Bula.scattered)
 out.death=clip(m,3.4,'hold',t=>{const now=idle(0),slack=ease((t-.45)/1.5),struck=at(t,[0,0],[.35,1],[1.2,0]),u=(n,d)=>ease((t-.5-.07*WHEEL.indexOf(n)-d)/1.3);
  // he starts back, the arms fly from the globe, and then all strength leaves him, the head last
  R(now,'body',10*struck-16*slack,0,-3*slack);Pm(now,'body',0,3*struck-6*slack,2*struck);
  for(const n of ARMS){const s=side(n),q=n=='left_2'?.5:1;R(now,'arm_'+n,12*struck*q+10*u(n,0)*q,0,s*(17*struck-26*u(n,0))*q);R(now,'fore_'+n,10*struck*q+20*u(n,.12)*q,0,s*-14*u(n,.12)*q);R(now,'hand_'+n,-18*struck+30*u(n,.25))}
  R(now,'head',14*struck-26*ease((t-.9)/1.5),0,7*ease((t-.9)/1.5));Sc(now,'eye',at(t,[0,1],[.3,1.45],[1.1,1.1],[2,.05]));R(now,'veil',26*struck-8*slack);R(now,'cape',12*struck);
  for(const[i,n]of dangles.entries())R(now,n,14*at(t,[.1,0],[.6,1],[1.5,-.4],[2.4,0]),0,3*S(i+t*3));
  Sc(now,'glass',at(t,[0,1],[.3,1.06],[.6,1.5],[.8,0]));R(now,'halo',14*slack,0,-60*ease(t/3.4));Pm(now,'halo',0,-14*slack,0);
  for(const[i,n]of horses.entries()){const c=ease((t-.8-.12*i)/2.2),dir=bone(n).pivot[0]>0?1:-1;Pm(now,n,dir*50*c,8*S(Math.PI*c),-34*c)}
  // the freed one: out of the broken glass, grown to a person's height, upward, and gone in light
  const free=ease((t-.65)/1.1),rise=ease((t-1.3)/2),from=world({},'spirit');goTo(now,'spirit',add(from,[0,10*free+70*rise,-26*free]));face(now,'spirit',[Math.cos(rise*2.6),0,-Math.sin(rise*2.6)],[0,1,0]);
  const own=parentOf(now,'spirit').k;Sc(now,'spirit',(1+1.5*free)*(1-ease((t-2.95)/.42))/own);
  R(now,'spirit_arm',0,0,45*at(t,[1,0],[1.9,1]));R(now,'spirit_head',0,0,-18*free);R(now,'spirit_tail',26*S(t*5)*rise);return now},20);
 Object.assign(out,attacks({m,clip,bone,world,face,goTo,ground,R,Pm,Sc,at,ease,idle,ARMS,WHEEL,side,names}));
 for(const A of Object.values(out))for(const b of Object.keys(A.keys)){bone(b);if(b=='look')throw Error('look is the game\'s')}
 return out}
