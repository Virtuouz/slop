// How the Crimson Matriarch moves (#287). A patient hunter and a queen: almost too still, one leg testing the ground,
// and then everything at once. Eight legs work one after another, like fingers on a keyboard, never on one beat.
import{tremble}from'./boss_kit.mjs';
import{QUARTERS}from'./spider_matriarch.mjs';
import{rig,flow,ease,add}from'./spider_rig.mjs';
const TAU=Math.PI*2,sin=Math.sin,cos=Math.cos;
/** Seconds to the strike, and to the end of the way back. The server has the same in SilkTyrantMoves. */
export const TIMES={slash:[.9,2.1],web_pounce:[1.5,3],silk_spit:[1,2.2],silk_lash:[1.5,4],ambush:[1.4,1.8],ambush_drop:[1.5,2.8],enrage:[1,2.3],
 cocoon_spin:[1.5,1.5],cocoon_heal:[.2,.7],cocoon_hatch:[1.2,1.2],cocoon_burst:[.1,1.5],cocoon_torn:[.4,1.6],cocoon_rise:[.6,1.4]};
export const DEATH=4.4;
/** She goes back 4 blocks in a second while she spins, for her designed size of 1.2. In model units. */
const BACKWARD=4/1.2*16*2.6;
// right to left as fingers would go, from the front
const R=['blade_right','leg_1_right','leg_2_right','leg_3_right'],LF=['blade_left','leg_1_left','leg_2_left','leg_3_left'];
const RIPPLE=['blade_right','leg_1_left','leg_2_right','leg_3_left','blade_left','leg_1_right','leg_2_left','leg_3_right'];

/** When a claw that has struck rakes on through the ground: seconds from the contact to where it runs out. Only there may
 * a foot on the ground slide, and there a trail belongs (#461). */
export const RAKES={slash:{blade_right:[.9,1.22],blade_left:[.94,1.28]},web_pounce:{blade_right:[2.1,2.38],blade_left:[2.12,2.4]}};
/** The way of one foot: [from, to, where, {h: arc, tip, hit}], each from where the last ended. */
export const way=(start,...ms)=>t=>{let p=[...start],tip=0;for(const[a,b,to,o={}]of ms){if(t<=a)break;const u=Math.min(1,(t-a)/(b-a)),e=o.run?1-(1-u)**o.run:o.hit?u**o.hit:ease(u),T=o.tip??0;
  p=p.map((v,i)=>v+(to[i]-v)*e+(i==1?(o.h??0)*sin(Math.PI*(o.hit?u**1.4:u)):0)+(o.arc?.[i]??0)*sin(Math.PI*u));tip=tip+(T-tip)*e+(o.bend??0)*sin(Math.PI*u)}return{w:p,tip}};
const O=[0,0,0];
/** The four quarters of the face: 0 shut, 1 wide open. */
const petals=(k,late=k)=>Object.fromEntries(QUARTERS.map(([n,sx,sy])=>{const v=sy>0?k:late;return[n,{p:[sx*4.5*v,sy*4.5*v,-3*v],r:[sy*34*v,-sx*34*v,sx*sy*-8*v]}]}));
const jaws=(a,b=a)=>({jaw_right:{r:[0,-8*a,10*a]},jaw_left:{r:[0,8*b,-10*b]}});
/** The brood under her skin, each in its own time. */
const brood=(t,deep=1,hz=.25)=>Object.fromEntries([...Array(7)].map((_,i)=>{const f=(i%3+1)*hz,ph=i*1.9,v=Math.max(0,sin(TAU*f*t+ph))**2;
 return['brood_'+(i+1),{s:1+v*.24*deep,p:[sin(TAU*hz*t+ph)*1.2*deep,v*2*deep,cos(TAU*hz*t+ph)*1.2*deep]}]}));
/** Her cocoon. grow: its size; face: how hard she presses out; lean: it rocks on its foot. */
const egg=({grow=0,tall=0,face=0,turn=0,lean=[0,0],side=[0,0]})=>({pod:{r:[lean[0],turn,lean[1]],s:1+grow},pod_face:{p:[side[0],side[1],-face*2.5],r:[0,0,face*7]},pod_skin:{s:1+tall}});
/** The torn pieces: flown out so far, fallen so far, and what is left of them. */
const shreds=(out,fall,left)=>Object.fromEntries([...Array(8)].map((_,k)=>{const a=(k*45+10)*Math.PI/180,y=k%2?33:17,o=out*(14+k%3*5)*1.6;
 return['shred_'+(k+1),{p:[sin(a)*o,out*(1.2-out)*34-fall*(y-3),-cos(a)*o],r:[out*(k%2?70:-55),out*40,out*(k%2?-40:65)],s:left}]}));
const map=(names,fn)=>Object.fromEntries(names.map((n,i)=>[n,fn(n,i)]));

export function matriarchMoves(m){
 const old=m.anims.climb,A=m.anims={},g=rig(m),L=m.rest,side=n=>n.endsWith('right')?1:-1,out=(n,k,y=0)=>[L[n].dir[0]*k,y,L[n].dir[2]*k];
 // a bone that one move turns must be put back by every other one
 const always=['body','root','head','abdomen','jaw_right','jaw_left','hand',...QUARTERS.map(q=>q[0]),...[...Array(7)].map((_,i)=>'brood_'+(i+1)),...g.legs];
 const alive=(pose,T,home)=>t=>{const P=pose(t),k=Math.min(1,t/.12,(T-t)/.12),b=P.bones,w=TAU*t/1.7;if(b?.abdomen?.r)b.abdomen.r=add(b.abdomen.r,[1.3*sin(w)*k,1.1*sin(w*.7+1)*k,0]);if(b?.head?.r)b.head.r=add(b.head.r,[.7*sin(w+2)*k,0,.8*sin(w*.8+.5)*k]);
  // the brood comes back to where it is as she stands
  if(b&&home){const q=Math.max(home==2?0:1-ease(t/.2),ease((t-T+.3)/.3)),B=brood(0,1);for(const n in B)if(b[n])b[n]={s:b[n].s+(B[n].s-b[n].s)*q,p:b[n].p.map((v,i)=>v+(B[n].p[i]-v)*q)}}return P};
 const make=(name,length,loop,pose)=>A[name]=g.bake(name,length,loop,loop=='once'?alive(pose,length,name=='cocoon_rise'?2:!/cocoon_(torn|heal|hatch)/.test(name)):pose,{always});
 const once=(name,pose,loop='once')=>make(name,TIMES[name][1],loop,pose);
 const steps=(ways)=>t=>map(g.legs,n=>ways[n]?ways[n](t):{w:O});
 // she never holds her breath: it goes on under every move, and is nothing where moves join
 const breath=(t,len)=>sin(TAU*t/2.4)*Math.min(1,t/.3,(len-t)/.3);

 // ---- standing. The front leg feels ahead and taps; behind, one leg shifts its weight
 const IDLE=8,feel=way(O,[2.9,3.7,[-3,15,-6],{tip:26}],[3.7,4.2,[-6,8,-12],{tip:14}],[4.2,4.35,[-6,0,-12],{hit:2}],[4.5,4.7,[-5,6,-13],{tip:12}],[4.7,4.8,[-5,0,-13],{hit:2}],[5,5.6,[-1,17,-9],{tip:32}],[5.6,6.3,[2,12,-5],{tip:20}],[6.3,6.7,O]);
 const shift=way(O,[1.1,1.35,[2,0,2],{h:5}],[7,7.3,O,{h:4}]);
 make('idle',IDLE,'loop',t=>{const lean=flow([0,0],[2.7,0],[3.7,1],[6.2,1],[7.2,0],[8,0])(t),cock=flow([0,0],[2.2,0],[3.1,1],[5.4,.8],[6.4,-.35],[7.4,0],[8,0])(t);
  return{body:{p:[-1.6*lean+.8*sin(TAU*t/4+.6),-1+1.1*cos(TAU*t/4),1.4*lean],r:[.8*sin(TAU*t/4),0,2*lean]},feet:steps({blade_right:feel,leg_2_left:shift})(t),
   bones:{...brood(t,1),abdomen:{s:1+.02*(1-cos(TAU*(t-.35)/4)),r:[-1.4*sin(TAU*(t-.4)/4),1.5*lean,0]},head:{r:[-3*lean,-4*cock,7*cock]},...jaws(flow([0,0],[3,0],[3.2,1],[3.6,.1],[5.1,.1],[5.25,.8],[5.7,0],[8,0])(t),flow([0,0],[3.1,0],[3.35,1],[3.7,0],[5.2,0],[5.4,.9],[5.8,0],[8,0])(t)),
    hand:{r:[18*flow([0,0],[5.8,0],[6.1,1],[6.4,0],[6.7,.8],[7.2,0],[8,0])(t),0,0]}}}});

 // ---- walking: a wave from the hind legs to the front along one side, then the other: eight even steps in one round.
 // Between the 2.5 blocks a second of her stroll and the 3.9 of her hunt
 const WL=1.07,S=34,duty=.6,PH={leg_3_right:0,leg_2_right:.125,leg_1_right:.25,blade_right:.375,leg_3_left:.5,leg_2_left:.625,leg_1_left:.75,blade_left:.875};
 const stride=(t,len,s,d,h,ph)=>map(g.legs,n=>{const u=((t/len-ph[n])%1+1)%1,air=1-d;if(u<air){const x=u/air;return{w:[side(n)*2*sin(Math.PI*x),h*sin(Math.PI*x)**.8,s/2-s*(x-sin(TAU*x)/TAU*.8)],tip:10*sin(Math.PI*x)}}return{w:[0,0,-s/2+s*(u-air)/d]}});
 const pace=(t)=>{const w=TAU*t/WL;return{body:{p:[1.8*sin(w+.6),-2.2+.7*cos(4*w),.8*sin(2*w)],r:[.9*sin(2*w+.8),2.4*sin(w),2.2*sin(w+.4)]},feet:stride(t,WL,S,duty,9,PH),
  bones:{...brood(t,.9,1/WL),abdomen:{p:[-1.6*sin(w-.3),.8*cos(4*w-1.2),0],r:[1.6*cos(2*w-.9),-5*sin(w-.5),-2.5*sin(w-.4)]},head:{r:[1.2*sin(2*w+2),-2.4*sin(w),-2*sin(w+.4)]},...jaws(.25+.25*sin(2*w),.25+.25*sin(2*w+1))}}};
 make('walk',WL,'loop',pace);A.walk.steps=[...Object.values(PH)].map(p=>+(((p+1-duty)%1)*WL).toFixed(3)).sort((a,b)=>a-b);
 m.speeds={walk:S/(duty*WL)/16,climb:S/(duty*WL)/16};

 // ---- slash: she sinks, then rises over her hind legs while four blades go up one by one, and rains them down
 const tail=(...ks)=>flow(...ks);
 {const T=TIMES.slash[1],pitch=tail([0,0],[.2,-7],[.62,31],[.79,34],[.93,-9],[1.12,-12],[1.45,3],[1.8,-1],[T,0]),lift=tail([0,0],[.2,-4],[.62,11],[.79,12],[.94,-5],[1.15,-4],[1.5,1],[T,0]),far=tail([0,0],[.22,4],[.62,9],[.79,11],[.94,-15],[1.15,-13],[1.6,-2],[T,0]),yaw=tail([0,0],[.62,-7],[.8,-9],[.95,8],[1.2,5],[1.7,0],[T,0]);
 const ways={blade_right:way(O,[.1,.52,[5,66,13],{tip:118}],[.52,.8,[9,72,21],{tip:130}],[.79,.9,[-28,0,-30],{hit:1.6,tip:14,arc:[17,13,-15]}],[.9,1.22,[-49,0,-17],{run:2.6}],[1.24,1.48,[-10,22,-26],{tip:34}],[1.48,1.74,O]),
  blade_left:way(O,[.2,.6,[-6,58,10],{tip:112}],[.6,.84,[-11,66,20],{tip:128}],[.83,.94,[27,0,-17],{hit:1.6,tip:14,arc:[-17,13,-14]}],[.94,1.28,[47,0,-3],{run:2.6}],[1.44,1.7,[10,20,-18],{tip:30}],[1.7,1.94,O]),
  leg_1_right:way(O,[.3,.68,[9,38,-6],{tip:78}],[.68,.92,[10,43,-3],{tip:88}],[.92,1.01,[-1,0,-15],{hit:1.8}],[1.38,1.66,O,{h:9}]),
  leg_1_left:way(O,[.4,.74,[-9,34,-6],{tip:74}],[.74,1,[-10,41,-3],{tip:88}],[1,1.09,[1,0,-13],{hit:1.8}],[1.54,1.82,O,{h:9}])};
 const open=tail([0,0],[.18,.25],[.35,.25],[.6,1],[1.05,1.1],[1.45,.35],[1.9,0],[T,0]);
 once('slash',t=>({body:{p:[tremble(t,.5,.8,9)*.5,lift(t)+.5*breath(t,T),far(t)],r:[pitch(t),yaw(t),-yaw(t)*.5]},feet:steps(ways)(t),
  bones:{...petals(open(t),open(t-.05)),...jaws(open(t),open(t-.04)),head:{r:[-.45*pitch(t-.05),0,yaw(t-.06)*.8]},abdomen:{r:[-.42*pitch(t-.13),-1.1*yaw(t-.12),0],s:1+.04*tail([0,0],[.7,1],[1,-.6],[1.4,.4],[T,0])(t)},...brood(t,1.3,1)}}));}

 // ---- pounce: flat on the ground, eight feet drawn in one after another, the back rocking; then she is in the air
 {const T=TIMES.web_pounce[1],y=tail([0,0],[.4,-3],[1,-5],[1.38,-6],[1.52,7],[1.75,12],[2.0,7],[2.12,-6],[2.28,-7],[2.55,1.5],[T,0]),z=tail([0,0],[.9,7],[1.38,12],[1.55,-9],[1.95,-8],[2.12,-3],[2.6,1],[T,0]),pitch=tail([0,0],[.5,-6],[1.3,-11],[1.42,-9],[1.58,24],[1.82,8],[2.04,-12],[2.18,-9],[2.45,5],[T,0]);
 const sway=t=>sin(TAU*1.6*t)*tail([0,0],[.7,0],[1.1,1],[1.4,1],[1.48,0],[T,0])(t);
 const ways=map(g.legs,n=>{const i=RIPPLE.indexOf(n),near=out(n,/leg_3/.test(n)?3:/leg_2/.test(n)?-5:-9),wide=out(n,9),front=/blade|leg_1/.test(n),b=n.startsWith('blade'),fly=add(out(n,b?4:10),[side(n)*(b?0:6),b?24:front?16:9,b?-15:front?-6:9]),k=.012*i;
  // the two blades are held up through the flight and come down with her, and pull what they have caught to her mouth
  if(b){const[at,end]=RAKES.web_pounce[n],s=side(n);return way(O,[.18+i*.11,.4+i*.11,near,{h:7}],[1.44,1.78,[s*8,58,-4],{tip:96}],[1.78,at-.13,[s*10,66,2],{tip:108}],[at-.13,at,[s*2,0,-22],{hit:1.6,tip:10,arc:[s*12,10,-12]}],[at,end,[s*-3,0,-3],{run:2.4}],[end+.12,end+.32,O,{h:6}])}
  return way(O,[.18+i*.11,.4+i*.11,near,{h:7}],[1.44+k*.6,1.64,add(out(n,front?2:-4),[0,front?16:10,front?-6:14]),{tip:front?34:-20}],[1.64,1.92,fly,{tip:b?60:front?35:10}],[1.92,2.05+k,wide,{hit:1.6}],[2.36+i*.065,2.54+i*.065,O,{h:6}])});
 const open=tail([0,0],[.18,.22],[.5,.25],[.65,.52],[1,.56],[1.15,1],[2.2,1.1],[2.6,.3],[T,0]);
 once('web_pounce',t=>({body:{p:[sway(t)*2.4,y(t)+.5*breath(t,T),z(t)],r:[pitch(t),sway(t)*3,-sway(t)*3]},feet:steps(ways)(t),
  bones:{...petals(open(t),open(t-.06)),...jaws(open(t)),head:{r:[-.7*pitch(t-.04),0,0]},abdomen:{r:[-.5*pitch(t-.12)-tail([0,0],[.6,9],[1.34,27],[1.52,-6],[1.8,4],[2.1,14],[2.26,-7],[2.45,5],[T,0])(t),-sway(t-.12)*9,0],s:1+.05*tail([0,0],[1.35,1],[1.6,-.4],[2.2,1],[2.6,0],[T,0])(t)},...brood(t,1.6,2)}}));}

 // ---- spit: she breathes in until her back stands up behind her, and heaves the whole of it forward
 {const T=TIMES.silk_spit[1],pitch=tail([0,0],[.3,8],[.78,25],[.9,26],[1.02,-13],[1.18,-15],[1.5,2],[1.8,0],[T,0]),y=tail([0,0],[.3,2],[.8,9],[.9,9],[1.03,-4],[1.2,-5],[1.6,0],[T,0]),z=tail([0,0],[.4,5],[.85,13],[1.02,-14],[1.2,-15],[1.65,-1],[T,0]),swell=tail([0,0],[.35,.3],[.85,1],[.95,1],[1.08,-.5],[1.4,.3],[T,0]);
 const ways={blade_right:way(O,[.12,.6,[13,30,6],{tip:62}],[.6,.88,[17,34,12],{tip:70}],[.88,1.02,[9,0,-10],{hit:1.6}],[1.3,1.52,[-14,27,3],{tip:26,h:4}],[1.52,1.72,[-19,15,5],{tip:18}],[1.72,1.96,O,{h:3}]),
  blade_left:way(O,[.24,.68,[-13,25,6],{tip:58}],[.68,.92,[-17,31,12],{tip:70}],[.92,1.06,[-9,0,-10],{hit:1.6}],[1.85,2.1,O,{h:7}]),
  leg_1_right:way(O,[.36,.58,out('leg_1_right',8),{h:7}],[1.4,1.66,O,{h:6}]),leg_1_left:way(O,[.48,.7,out('leg_1_left',8),{h:7}],[1.55,1.8,O,{h:6}]),leg_3_right:way(O,[.06,.26,out('leg_3_right',9),{h:6}],[1.66,1.88,O,{h:5}]),leg_3_left:way(O,[.16,.36,out('leg_3_left',9),{h:6}],[1.78,2,O,{h:5}])};
 const open=tail([0,0],[.3,.3],[.75,.7],[.97,1.15],[1.25,1.1],[1.5,.4],[1.9,0],[T,0]);
 once('silk_spit',t=>({body:{p:[tremble(t,.45,.92,9)*.7,y(t),z(t)],r:[pitch(t),0,0]},feet:steps(ways)(t),
  bones:{...petals(open(t),open(t-.05)),...jaws(open(t)*1.2),head:{r:[.25*pitch(t)-10*tail([0,0],[.93,0],[1.04,1],[1.3,.4],[1.6,0],[T,0])(t),6*tail([0,0],[1.3,0],[1.55,1],[1.85,0],[T,0])(t),5*tail([0,0],[1.25,0],[1.5,1],[1.7,-1],[2,0],[T,0])(t)]},abdomen:{r:[-1.15*pitch(t-.07)+10*tail([0,0],[.8,1],[1.1,-1],[1.5,0],[T,0])(t),0,0],s:1+.1*swell(t)},...brood(t,1.6,1.2)}}));}

 // ---- lash: the strand goes from blade to blade as thread goes from finger to finger, and her body turns after it
 {const T=TIMES.silk_lash[1],a=tail([0,0],[1.1,-1.03],[1.5,-1],[2.25,0],[3,1],[3.16,1.1],[3.75,0],[T,0]),yaw=t=>33*a(t-.03),set=tail([0,0],[.7,1],[3.05,1],[3.7,0],[T,0]);
 // where the strand is, 60 degrees to either side at most: a blade's end lies on it, low over the ground
 const on=(n,deg,far,h)=>{const r=deg*Math.PI/180;return[-sin(r)*far-L[n].foot[0],h,-cos(r)*far-L[n].foot[2]]};
 const sweep=t=>-60+120*Math.min(1,Math.max(0,(t-1.5)/1.5));
 const right=t=>{const reach=on('blade_right',Math.min(sweep(t),-5),58,7),k=ease((t-.25)/.85),off=ease((t-2.28)/.32),home=ease((t-2.62)/.4);let w=add(O,reach.map(v=>v*k));w[1]+=20*sin(Math.PI*Math.min(1,Math.max(0,(t-.25)/.85)));
  w=w.map((v,i)=>v+([14,50,14][i]-v)*off);w=w.map(v=>v*(1-home));return{w,tip:30*k*(1-off)+100*off*(1-home)}};
 const left=t=>{const k=ease((t-1.95)/.28),reach=on('blade_left',Math.max(sweep(t),5),58,7),ready=way(O,[.7,1.15,[-12,47,10],{tip:98}],[1.15,1.95,[-9,54,8],{tip:108}])(t),home=ease((t-3.12)/.42);
  let w=ready.w.map((v,i)=>v+(reach[i]-v)*k);w=w.map(v=>v*(1-home));w[1]+=9*sin(Math.PI*home);return{w,tip:(ready.tip+(30-ready.tip)*k)*(1-home)}};
 const ways={blade_right:right,blade_left:left,leg_1_right:way(O,[.5,.75,[4,0,7],{h:6}],[1.75,1.98,[-2,0,-6],{h:7}],[3.3,3.55,O,{h:5}]),leg_1_left:way(O,[.62,.87,[4,0,-6],{h:6}],[2.5,2.73,[-4,0,8],{h:7}],[3.45,3.7,O,{h:5}]),
  leg_2_right:way(O,[2.05,2.28,[7,0,-7],{h:6}],[3.4,3.62,O,{h:5}]),leg_2_left:way(O,[.35,.55,out('leg_2_left',7),{h:6}],[3.35,3.56,O,{h:5}]),leg_3_right:way(O,[.8,1.05,[6,0,3],{h:6}],[2.7,2.94,[-3,0,-4],{h:6}],[3.55,3.8,O,{h:5}]),leg_3_left:way(O,[.95,1.2,[5,0,-3],{h:6}],[2.32,2.55,[-6,0,3],{h:6}],[3.62,3.86,O,{h:5}])};
 once('silk_lash',t=>({body:{p:[-9*a(t),6*set(t)*(1-.55*Math.abs(a(t)))+.7*sin(TAU*1.1*t)*set(t),-3*set(t)],r:[9*set(t),yaw(t),11*a(t-.05)]},feet:steps(ways)(t),
  bones:{...petals(.72*set(t)+.12*set(t)*sin(TAU*1.4*t)),...jaws(set(t)),head:{r:[-5*set(t),13*a(t),-11*a(t-.08)]},abdomen:{r:[-10*set(t),-34*a(t-.16),-8*a(t-.12)]},...brood(t,1.4,1)}}));}

 // ---- ambush: she sinks and is still. One claw counts. Then she is gone up her thread
 {const T=TIMES.ambush[1],y=tail([0,0],[.5,-4],[1.2,-6],[1.3,-7.5],[1.42,12],[1.58,80],[1.8,190]),pitch=tail([0,0],[.6,-4],[1.28,-6],[1.44,26],[1.65,38],[T,42]);
 const tap=way(O,[.42,.6,[-2,8,-6],{tip:22}],[.6,.68,[-2,0,-6],{hit:2}],[.82,.96,[-2,6,-6],{tip:18}],[.96,1.03,[-2,0,-6],{hit:2}],[1.12,1.24,[-1,5,-5],{tip:16}],[1.24,1.3,[-1,0,-5],{hit:2}]);
 const ways=map(g.legs,n=>{const i=RIPPLE.indexOf(n),f=n=='blade_left'?tap:way(O,[1.02+i*.03,1.16+i*.03,out(n,-6),{h:3}]);const k=t=>ease((t-1.385-i*.012)/.2);
  return t=>{const a=f(t),q=k(t);return{w:a.w,l:add(out(n,-8),[side(n)*(i%2?0:5),-24-(i%3)*6,/leg_3/.test(n)?12:/blade/.test(n)?-6:2]),k:q,tip:a.tip*(1-q)+10*q,up:.4*q}}});
 const open=tail([0,0],[1.2,.06],[1.36,.55],[T,.9]);
 once('ambush',t=>({body:{p:[tremble(t,1.1,1.36,12)*.5,y(t)+.6*sin(TAU*t/1.3)*Math.min(1,t*3)*(t<1.3),3*tail([0,0],[1.3,1],[1.5,0],[T,0])(t)],r:[pitch(t),0,0]},feet:map(g.legs,n=>ways[n](t)),
  bones:{...petals(open(t)),...jaws(tail([0,0],[.55,.7],[.75,0],[.95,.7],[1.1,.1],[1.4,1],[T,1])(t)),head:{r:[2,-7*tail([0,0],[.3,0],[1,1],[1.25,1],[1.4,0],[T,0])(t),13*tail([0,0],[.3,0],[1.05,1],[1.28,1],[1.4,0],[T,0])(t)].map((v,i)=>i?v:v*Math.min(1,t*3))},abdomen:{r:[-.9*pitch(t-.08)+5*tail([0,0],[1.2,1],[1.45,0],[T,0])(t),0,0],s:1+.03*sin(TAU*t/1.3)},...brood(t,.7,1)}}),'hold');}
 // ---- the drop: legs gathered over her like a closed hand, which opens just above the ground
 {const T=TIMES.ambush_drop[1],fall=t=>{const u=Math.min(1,Math.max(0,(t-1.06)/.44));return 190*(1-u**1.7)},hit=tail([0,0],[1.47,0],[1.57,1],[1.74,.8],[2.05,-.18],[2.45,.05],[T,0]),pitch=tail([0,-16],[1.1,-16],[1.4,8],[1.5,-3],[1.62,-7],[1.95,4],[T,0]);
 const ways=map(g.legs,n=>{const i=RIPPLE.indexOf(n),wide=out(n,n.startsWith('blade')?9:12);return t=>{const land=1.5+.011*i,q=1-ease((t-1.22)/(land-1.22)),s=way(wide,[1.86+i*.085,2.06+i*.085,O,{h:7}])(t);
  return{w:[s.w[0],s.w[1]+(t<land?26*(1-((t-1.06)/(land-1.06))**3):0),s.w[2]],l:add(out(n,-8),[side(n)*6,28+(/leg_1/.test(n)?8:/leg_2/.test(n)?0:4),/leg_3/.test(n)?20:/blade/.test(n)?-6:/leg_1/.test(n)?2:14]),k:t<1.22?1:q,tip:s.tip+42*q,up:q}}});
 once('ambush_drop',t=>({free:t<1.42,body:{p:[0,(t<1.5?fall(t):0)-7*hit(t),0],r:[pitch(t),0,3*hit(t-.1)]},feet:map(g.legs,n=>ways[n](t)),
  bones:{...petals(tail([0,1],[1.6,1.15],[1.95,.7],[2.4,.1],[T,0])(t)),...jaws(tail([0,1],[1.7,1.2],[2,0],[2.15,.7],[2.4,0],[T,0])(t)),head:{r:[-.7*pitch(t)+9*hit(t-.05),0,0]},abdomen:{r:[-.8*pitch(t-.05)+tail([0,14],[1.45,16],[1.62,-9],[1.82,7],[2.1,-3],[T,0])(t),0,0],s:1+.09*hit(t-.05)},...brood(t,1+tail([0,.4],[1.5,.6],[1.7,1.6],[T,.2])(t),1)}}));}

 // ---- enraged: she stands up on her last four legs, the others open round her like a crown, and she screams
 {const T=TIMES.enrage[1],pitch=tail([0,0],[.2,-9],[.75,43],[1,49],[1.35,47],[1.6,-6],[1.8,-5],[T,0]),y=tail([0,0],[.2,-5],[.8,16],[1.35,18],[1.62,-5],[1.85,-1],[T,0]),z=tail([0,0],[.2,3],[.9,12],[1.35,12],[1.62,-5],[T,0]);
 const up=(n,a,b,d,to,tip)=>way(O,[a,a+.42,to,{tip}],[a+.42,1.05,add(to,[side(n)*2,3,1]),{tip:tip+8}],[1.05,b,add(to,[side(n)*5,6,3]),{tip:tip+14}],[b,b+.16,out(n,7),{hit:1.7}],[d,d+.2,O,{h:6}]);
 const ways={blade_right:up('blade_right',.16,1.4,1.86,[-4,84,16],138),blade_left:up('blade_left',.25,1.46,1.94,[4,80,16],134),leg_1_right:up('leg_1_right',.34,1.52,2.0,[14,58,-4],104),leg_1_left:up('leg_1_left',.43,1.58,2.08,[-14,55,-4],102)};
 const open=tail([0,0],[.4,.4],[.9,.6],[1.02,1.35],[1.4,1.25],[1.8,.3],[T,0]),cry=t=>tremble(t,.98,1.42,12);
 once('enrage',t=>({body:{p:[cry(t)*1.2,y(t),z(t)],r:[pitch(t),cry(t)*1.4,0]},feet:map(g.legs,n=>{const w=ways[n]?.(t)??{w:O};if(ways[n])w.w=add(w.w,[0,cry(t+g.legs.indexOf(n)*.03)*2.2,0]);return w}),
  bones:{...petals(open(t),open(t-.04)),...jaws(open(t)*1.2),head:{r:[-.62*pitch(t-.05)+16*tail([0,0],[.9,0],[1.04,1],[1.35,.8],[1.6,0],[T,0])(t),cry(t+.02)*4,cry(t+.05)*3]},abdomen:{r:[-.62*pitch(t-.12),cry(t-.05)*4,0],s:1+.09*tail([0,0],[.95,.6],[1.05,-.3],[1.3,1],[1.6,.2],[T,0])(t)},...brood(t,2,2)}}));}

 // ---- the cocoon. She scuttles back, folds her legs in one by one, and is wound over
 const SMALL=.48,fold=(n,k)=>({w:out(n,-17*k)}),fists=k=>map(g.legs,n=>fold(n,k));
 const UP=15,FIST=n=>({l:add(out(n,-19),[side(n)*3,-3,n.startsWith('blade')?-5:/leg_3/.test(n)?4:/leg_1/.test(n)?0:5]),k:1,up:1,tip:-40}),tucked=(s=SMALL)=>({root:{s,p:[0,UP,0]},body:{p:[0,-4,0]},scaled:1,feet:map(g.legs,FIST)});
 {const T=1.5,run=t=>ease(t/.16)*(1-ease((t-.86)/.14)),CY=.32,D2=.6;
 once('cocoon_spin',t=>{const k=ease((t-.9)/.5),s=1-(1-SMALL)*ease((t-.98)/.47),q=run(t),st=stride(t,CY,-BACKWARD*CY*D2*.62,D2,10,PH);
  const hung=ease((t-1.16)/.3);return{root:{s,p:[0,UP*hung,0]},scaled:1,body:{p:[tremble(t,.3,1.4,8)*1.2,-1.5*q-4*k,0],r:[7*q,4*sin(TAU*t/CY)*q,0]},feet:map(g.legs,(n,i)=>{const kk=ease((t-.86-i*.045)/.24),foot=add(L[n].foot,out(n,-17*kk)),hop=6*sin(Math.PI*Math.min(1,Math.max(0,(t-.86-i*.045)/.24)));return{w:foot.map((v,j)=>(j==1?hop:v*s-L[n].foot[j])+(st[n].w[j]*q)),...FIST(n),k:hung,up:hung,tip:-40*hung}}),
   bones:{...petals(0),...jaws(.6*q),head:{r:[-6*q,0,0]},abdomen:{r:[-8*q+6*k,-6*sin(TAU*t/CY-.7)*q,0]},...brood(t,.8,1),
    wisps_a:{s:flow([0,0],[.25,1.14],[1.45,1])(t),r:[0,200*ease(t/1.4),0]},wisps_b:{s:flow([0,0],[.15,0],[.5,1.12],[1.45,1])(t),r:[0,-230*ease(t/1.4),0]},...Object.fromEntries([...Array(9)].map((_,i)=>['wisps_row_'+i,{s:flow([0,0],[.6+i*.075,0],[.85+i*.075,1])(t)}]))}}},'hold');}
 const wound=(t,o,deep=.6,hz=1/3)=>({...tucked(),bones:{...egg(o),...brood(t,deep,hz)}});
 // it breathes slowly, and now and then she turns over inside
 make('cocoon',3,'loop',t=>wound(t,{grow:.032*sin(TAU*t/3),tall:.012*sin(TAU*t/3-.9),face:flow([0,0],[1.1,0],[1.5,1],[2,.25],[2.4,0],[3,0])(t),side:[1.2*flow([0,0],[1.2,0],[1.7,1],[2.3,-.4],[2.7,0],[3,0])(t),0],lean:[1.5*flow([0,0],[1.1,0],[1.5,1],[2.3,0],[3,0])(t),3*flow([0,0],[2.2,0],[2.4,1],[2.58,-.8],[2.78,.2],[3,0])(t)]}));
 make('cocoon_heal',.7,'once',t=>wound(t,{grow:flow([0,0],[.2,.14],[.42,-.02],[.7,0])(t),tall:flow([0,0],[.28,.05],[.7,0])(t)}));
 make('cocoon_frayed',.8,'loop',t=>wound(t,{grow:.03*sin(TAU*t/.4),tall:.02*sin(TAU*t/.4-1),face:.5+.5*sin(TAU*t/.8),side:[1.5*sin(TAU*t/.8),sin(TAU*t/.4)],lean:[2.5*sin(TAU*t/.4),3*sin(TAU*t/.8)]},1,1.25));
 /** A leg at its full size out of a body that is still small. */
 const breakOut=(n,w,k)=>({w,s:1+(1/SMALL-1)*k});
 // she pushes from inside, first one side, then the other; one leg comes through, feels, and finds the ground; a second
 const FIRST='blade_right',SECOND='leg_2_left',ready=w=>{const f=add(L[w].foot,FIST(w).l);return[f[0]*SMALL-L[w].foot[0],UP+(f[1]-4)*SMALL-L[w].foot[1],f[2]*SMALL-L[w].foot[2]]};
 const first=way(ready(FIRST),[.5,.62,[4,30,2],{tip:64}],[.62,.76,[-7,25,-6],{tip:44}],[.76,.9,[5,18,-4],{tip:34}],[.9,1.0,[0,0,-2],{hit:1.8}]),second=way(ready(SECOND),[.92,1.06,[-3,24,2],{tip:52}],[1.06,1.18,[-2,0,0],{hit:1.7}]);
 const hatching=t=>{const P=tucked();P.root.s=SMALL+.05*ease((t-.9)/.3);if(t>.48)P.feet[FIRST]={...FIST(FIRST),...first(t),k:1-ease((t-.48)/.12),up:1-ease((t-.48)/.12),s:1+(1/P.root.s-1)*ease((t-.48)/.12)};if(t>.9)P.feet[SECOND]={...FIST(SECOND),...second(t),k:1-ease((t-.9)/.12),up:1-ease((t-.9)/.12),s:1+(1/P.root.s-1)*ease((t-.9)/.12)};return P};
 once('cocoon_hatch',t=>{const P=hatching(t),b=flow([0,0],[.16,1],[.27,.1],[.42,1.2],[.52,.3],[.66,.8],[.82,.4],[1,1.3],[1.1,.8],[1.2,1.7])(t);
  P.bones={...egg({grow:.05*b+.03*ease(t/1.2),tall:.045*b,face:flow([0,0],[.16,.6],[.42,1.6],[.8,1],[1.2,2.4])(t),side:[2.4*flow([0,0],[.16,1],[.42,-1],[.7,.4],[1,-.6],[1.2,0])(t),flow([0,0],[.42,1],[.8,-1],[1.2,2])(t)],lean:[flow([0,0],[.2,-3],[.44,3],[.6,-7],[.95,-4],[1.2,-6])(t),flow([0,0],[.16,6],[.42,-7],[.58,8],[.8,4],[1,-7],[1.2,-3])(t)]}),
   ...brood(t,1.4,1.5),...shreds(.035*ease((t-.46)/.2),0,1)};return P},'hold');
 // the wall goes, and what was folded small stands up and up: legs first, the face last
 {const T=TIMES.cocoon_burst[1],s=flow([0,.53],[.08,.6],[.3,1.04],[.45,1],[T,1]),pitch=flow([0,0],[.1,-7],[.42,34],[.72,38],[.98,-6],[1.2,-2],[T,0]),y=flow([0,-4],[.1,-5],[.42,12],[.72,14],[1,-4],[1.22,0],[T,0]);
 const start=map(g.legs,n=>n==FIRST||n==SECOND?hatching(1.2).feet[n]:{w:ready(n)}),ways=map(g.legs,(n,i)=>{const at_=.02+RIPPLE.indexOf(n)*(/leg_3/.test(n)?.022:.045),front=/blade|leg_1/.test(n),b=n.startsWith('blade');return front?way(start[n].w,[at_,at_+.3,[side(n)*(b?3:13),b?70:48,b?12:-4],{tip:b?122:92}],[at_+.3,.74,[side(n)*(b?6:15),b?75:52,b?16:-3],{tip:b?130:98}],[.74+i*.035,.92+i*.035,out(n,8),{hit:1.7}],[1.12+i*.03,1.3+i*.03,O,{h:5}])
   :n==SECOND?way(start[n].w,[.3,.45,O,{h:6}]):way(start[n].w,[at_,at_+.12,add(ready(n).map(v=>v*.35),[side(n)*(/leg_3/.test(n)?16:6),12,0]),{tip:12}],[at_+.12,at_+.27,O,{hit:1.4}])});
 once('cocoon_burst',t=>({root:{s:s(t),p:[0,UP*(1-ease(t/.4)),0]},scaled:1,body:{p:[tremble(t,.35,.75,12)*1.2,y(t),6*flow([0,0],[.5,1],[.75,1],[1,-.6],[T,0])(t)],r:[pitch(t),0,0]},
  feet:map(g.legs,n=>{const w=ways[n](t),full=start[n].s?1/s(t):1,k=ease((t-.02)/.3);const q=1-ease((t-.02-RIPPLE.indexOf(n)*(/leg_3/.test(n)?.015:.03))/.17);return{...w,...(start[n].s?{}:{...FIST(n),k:q,up:q,tip:w.tip*(1-q)-40*q}),s:start[n].s?Math.max(1,Math.min(start[n].s,full+(1-full)*k)):1}}),
  bones:{...petals(flow([0,0],[.12,.2],[.45,1.3],[.8,1.2],[1.1,.3],[T,0])(t)),...jaws(flow([0,0],[.4,1.3],[.8,1.2],[1.1,0],[T,0])(t)),head:{r:[-.5*pitch(t-.04),tremble(t,.4,.8,12)*4,0]},abdomen:{r:[-.6*pitch(t-.1),0,0],s:1+.08*flow([0,0],[.35,1],[.7,.3],[.98,1],[T,0])(t)},...brood(t,2,2),
   ...shreds(flow([0,.035],[.22,.8],[.6,1.1],[T,1.15])(t),flow([0,0],[.18,0],[.6,1],[T,1])(t),flow([0,1],[.6,1],[1,0],[T,0])(t))}}));}

 // ---- torn out: she is flung over onto her back, comes down heavily, and her legs work at the air
 const over=(t,k)=>({up:k,k,tip:-22*k+16*k*sin(TAU*t)}),PAW=1.6;
 const paws=(t,k,deep=1)=>map(g.legs,(n,i)=>{const w=TAU*(t/PAW-RIPPLE.indexOf(n)/8),b=n.startsWith('blade');return{l:add(out(n,-12-5*cos(w)*deep),[0,-24+(b?3:0)+8*sin(w)*deep,4*cos(w)*deep+(/leg_1/.test(n)?-4:/leg_3/.test(n)?4:0)]),k,up:k,tip:k*(-26+20*sin(w)*deep)}});
 const lying=(t,k,roll,o={})=>({lie:k,root:{r:[0,0,roll],p:[0,0,0]},body:{p:[0,0,0],r:[0,0,0]},feet:paws(t,k,o.deep),bones:{head:{r:[14*k+5*k*sin(TAU*t/PAW),10*k*sin(TAU*t/PAW/2*2+.8),0]},abdomen:{r:[5*k*sin(TAU*t/PAW-.6),4*k*sin(TAU*t/PAW),0],s:1+.03*sin(TAU*t/PAW)*k},...jaws(k*(.5+.5*sin(TAU*2*t/PAW)),k*(.5+.5*sin(TAU*2*t/PAW+1.5))),...petals(.55*k+.12*k*sin(TAU*t/PAW)),...brood(t,1+.6*k,1/PAW)}});
 const BACK=172;
 make('cocoon_back',PAW,'loop',t=>lying(t,1,BACK+7*sin(TAU*t/PAW)));
 {const T=TIMES.cocoon_torn[1],roll=flow([0,0],[.08,-14],[.42,186],[.62,168],[.9,177],[1.2,170],[T,BACK]),hop=flow([0,0],[.2,24],[.41,0],[.52,5],[.63,0],[T,0]),s=flow([0,.5],[.2,1],[T,1]);
 once('cocoon_torn',t=>{const k=ease(t/.3),P=lying(t+PAW-T,k,roll(t),{deep:1+.35*flow([0,0],[.4,1],[1,.4],[T,0])(t)});P.lie=1;P.root.s=s(t);P.scaled=1;P.lift=hop(t)+UP*(1-ease(t/.2));for(const n of g.legs){const f=FIST(n),q=ease((t-.04)/.3);P.feet[n]={l:f.l.map((v,i)=>v+(P.feet[n].l[i]-v)*q),k:1,up:1,tip:f.tip+(P.feet[n].tip-f.tip)*q}}
  Object.assign(P.bones,shreds(flow([0,.035],[.3,.85],[.8,1.1],[T,1.15])(t),flow([0,0],[.2,0],[.7,1],[T,1])(t),flow([0,1],[.7,1],[1.2,0],[T,0])(t)),petals(flow([0,0],[.2,1.1],[.6,.8],[T,.55])(t)));return P});}
 // she rocks, swings herself over, and the legs that land first push for the rest
 {const T=TIMES.cocoon_rise[1],roll=flow([0,BACK],[.16,BACK+16],[.6,0],[.72,-9],[.95,4],[1.15,-1],[T,0]);
 once('cocoon_rise',t=>{const P=lying(t,1,roll(t)),k=i=>1-ease((t-.26-i*.035)/.3),down=flow([0,0],[.62,-5],[.8,-5],[1.1,1],[T,0])(t),left=1-ease((t-.2)/.5);P.lie=1-ease((t-.42)/.2);P.body={p:[0,down,0],r:[flow([0,0],[.6,0],[.75,-6],[1,4],[T,0])(t),0,0]};
  P.lift=6*sin(Math.PI*ease((t-.2)/.42));
  g.legs.forEach(n=>{const i=[...LF,...R].indexOf(n),q=k(i),f=P.feet[n],land=way(out(n,9),[.92+i*.045,1.08+i*.045,O,{h:5}])(t);P.feet[n]={...f,k:q,up:q,w:land.w,tip:f.tip*q}});
  P.bones.head.r=P.bones.head.r.map(v=>v*left);P.bones.abdomen={r:P.bones.abdomen.r.map(v=>v*left).map((v,i)=>v+(i?0:flow([0,0],[.6,0],[.78,7],[1,-4],[T,0])(t))),s:1+(P.bones.abdomen.s-1)*left};Object.assign(P.bones,petals(.55*left),jaws(.5*left));return P});}

 // ---- being hit: a shrug that starts at the shoulder and ends in the sac; standing, one leg gives and is set again
 const HURT=.95,jolt=flow([0,0],[.11,1],[.36,.25],[.6,-.22],[HURT,0]);
 const flinch=t=>({abdomen:{p:[0,-1.2*jolt(t-.1),1.5*jolt(t-.08)],r:[8*jolt(t-.09),-7*jolt(t-.1),-5*jolt(t-.07)],s:1-.04*jolt(t-.05)},head:{r:[9*jolt(t-.02),-9*jolt(t-.03),10*jolt(t-.02)]},...jaws(Math.max(0,jolt(t-.04)),Math.max(0,jolt(t-.09))),...petals(.3*Math.max(0,jolt(t-.03)))});
 make('hurt',HURT,'once',t=>({body:{p:[-4.5*jolt(t),-3.5*jolt(t-.03),5*jolt(t)],r:[7*jolt(t),4*jolt(t),-8*jolt(t-.02)]},feet:steps({leg_1_left:way(O,[.1,.3,[-5,0,3],{h:9}],[.6,.84,O,{h:5}]),blade_right:way(O,[.04,.22,[2,13,6],{tip:24}],[.22,.42,O,{hit:1.6}])})(t),bones:{...flinch(t),...brood(t,1.6,1/HURT)}}));
 // inside the cocoon it is the silk that gives
 Object.assign(A.hurt.keys,g.bake('hurt',HURT,'once',t=>{const k=flow([0,0],[.09,1],[.24,-.45],[.42,.2],[.7,0],[HURT,0])(t);return{bones:egg({grow:-.05*k,tall:-.02*k,face:k,lean:[7*k,3*k]})}},{only:1}).keys);

 // ---- dying. The scream; the legs fail one by one; she gets up once more; then she rolls over and they close, one
 // finger after another, and last the face shuts and is asleep
 {const T=DEATH,roll=flow([0,0],[1.5,0],[1.95,9],[2.5,150],[2.72,184],[2.95,171],[3.2,176],[T,176]),pitch=flow([0,0],[.18,-6],[.5,30],[.72,31],[.95,2],[1.12,-6],[1.5,11],[1.72,9],[1.95,-4],[T,0]),y=flow([0,0],[.5,9],[.72,9],[1,-7],[1.2,-7.5],[1.52,3],[1.72,2],[2,-7],[2.4,0],[T,0]);
 const curlAt=n=>2.35+RIPPLE.indexOf(n)*.085,FAIL={blade_left:.62,leg_1_left:.76,blade_right:.86,leg_1_right:1.0};
 const ways=map(g.legs,n=>{const f=FAIL[n],b=n.startsWith('blade');return f?way(O,[b?.1:.2,.5,[side(n)*(b?4:9),b?58:30,b?8:-5],{tip:b?104:66}],[f,f+.2,out(n,14),{hit:1.8}],[f+.62,f+.86,out(n,3),{h:6}]):way(O,[1.0+g.legs.indexOf(n)*.03,1.2+g.legs.indexOf(n)*.03,out(n,7),{h:3}])});
 make('death',T,'hold',t=>{const k=ease((t-1.95)/.5),shiver=tremble(t,2.75,3.28,7)*(t<3.28);return{lie:ease((t-1.95)/.2),lift:9*sin(Math.PI*ease((t-1.95)/.65)),root:{r:[0,0,roll(t)]},body:{p:[tremble(t,.42,.75,12)*1.5*(1-k),y(t)*(1-k),0],r:[pitch(t)*(1-k),0,-7*flow([0,0],[1,1],[1.5,.2],[1.95,1],[2.3,0],[T,0])(t)]},
   feet:map(g.legs,n=>{const c=ease((t-curlAt(n))/.42),b=n.startsWith('blade'),i=RIPPLE.indexOf(n),q=ease((t-2.02-i*.02)/.3),f=ways[n](t);return{w:f.w,l:add(out(n,-7-8*c),[side(n)*(b?-1:0)*c*2,-19-3*c+shiver*(i%3==1?2:.6),b?6*c:0]),k:q,up:q,tip:f.tip*(1-q)+q*(-10-62*c)}}),
   bones:{...petals(flow([0,0],[.2,.4],[.45,1.3],[.75,1.2],[1.1,.7],[2.4,.75],[3,.4],[3.45,0],[T,0])(t),flow([0,0],[.2,.4],[.48,1.3],[.78,1.2],[1.1,.8],[2.4,.75],[3.1,.4],[3.6,0],[T,0])(t)),...jaws(flow([0,0],[.45,1.3],[1,.3],[2.6,.8],[3.3,0],[T,0])(t)),head:{r:[-.5*pitch(t)*(1-k)+10*k,0,8*flow([0,0],[.9,0],[1.3,1],[2,0],[3.3,.8],[T,.8])(t)]},
    abdomen:{r:[-.6*pitch(t-.12)*(1-k)-2*k,0,0],s:1-.07*ease((t-2.6)/1)+.03*sin(TAU*t/1.1)*(1-ease((t-2.4)/1))},...brood(t,1.8*(1-ease((t-2.3)/1.2)),1),hand:{r:[20*flow([0,0],[2.8,0],[3.05,1],[3.3,0],[T,0])(t),0,0]}}}});}

 // up a wall: her feet against it, walking, and the face still upright, looking out from her back
 A.climb={length:WL,loop:'loop',keys:{...A.walk.keys,gape:{s:[[0,0]]},root:{r:[[0,[90,0,0]]],p:[[0,[0,46,-27]]],s:[[0,1]]},mask:old.keys.mask}};
 m.death=DEATH;return g}
