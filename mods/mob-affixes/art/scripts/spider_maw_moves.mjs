// How the Thousandfold Maw moves (#287). Hunger that has outgrown its body: it heaves and swallows, and its weight,
// the knot of faces on its strand, always arrives after its legs do.
import{tremble}from'./boss_kit.mjs';
import{rig,flow,ease,add}from'./spider_rig.mjs';
import{way}from'./spider_matriarch_moves.mjs';
const TAU=Math.PI*2,sin=Math.sin,cos=Math.cos,O=[0,0,0];
/** Seconds to the strike, and to the end of the way back. The server has the same in SilkTyrantMoves. */
export const TIMES={slash:[1.1,2.6],web_pounce:[1.5,3],silk_spit:[1,2.2],silk_lash:[1.5,4],ambush:[1.4,1.8],ambush_drop:[1.5,2.8],enrage:[1,2.3],
 cocoon_spin:[1.5,1.5],cocoon_heal:[.2,.7],cocoon_hatch:[1.2,1.2],cocoon_burst:[.1,1.5],cocoon_torn:[.4,1.6],cocoon_rise:[.6,1.4]};
export const DEATH=4.8;
/** See the Matriarch's. */
export const RAKES={slash:{blade_right:[1.1,1.5],blade_left:[1.14,1.56]},web_pounce:{blade_right:[2.1,2.44],blade_left:[2.12,2.46]}};
/** How long she takes to arrive; SilkTyrantMoves says the same. */
export const ARRIVE=2.5;
/** The game lowers the knot by this much while she attacks or lies weak, half a second to get there. */
export const DROP=64;
const paid=t=>DROP*Math.min(1,Math.max(0,t)/.5),wound=t=>DROP*Math.max(0,1-Math.max(0,t)/.5);
/** How far the game has the knot down, seconds into a move. */
export const lowered=(name,t)=>/^(slash|web|silk_|ambush$|enrage|cocoon_spin)/.test(name)?paid(t):/^(ambush_drop|cocoon(_heal|_frayed|_hatch|_torn|_back)?$)/.test(name)?DROP:/^(reel|cocoon_burst|cocoon_rise)$/.test(name)?wound(t):0;
const BACKWARD=4/1.2*16*4.2;
const ORDER=['blade_right','leg_2_left','leg_1_right','leg_3_left','blade_left','leg_2_right','leg_1_left','leg_3_right'];
const map=(names,fn)=>Object.fromEntries(names.map((n,i)=>[n,fn(n,i)]));
/** The faces part. k: how far, for each of the eight; 0 as they hang, 1 spread from the middle of the front. */
const PART=[[-10,-7,-3],[11,2,-4],[4,-4,0],[0,-3,0],[-11,2,-4],[9,9,-4],[0,5,0],[-9,9,-4]];
const faces=k=>Object.fromEntries(PART.map(([x,y,z],i)=>{const v=typeof k=='function'?k(i):k;return['face_'+(i+1),{p:[x*v,y*v,z*v],r:[(y>0?14:-14)*v,-x*2*v,0]}]}));
const jaws=(a,b=a)=>({jaw_right:{r:[0,0,32*a]},jaw_left:{r:[0,0,-32*b]}});
/** A gulp that runs up through the faces, from the mouth to the hub. */
const gulp=(t,at,k=1)=>i=>{const u=(t-at-[0,.08,.05,.06,.09,.2,.24,.21][i])/.42;return u<=0||u>=1?0:k*sin(Math.PI*u)**2};
/** The two halves of the cocoon: how far apart, and how big. */
const shell=(apart,size=1,shake=0)=>({shell:{s:size},shell_right:{r:[0,shake*4,-apart*75],p:[apart*10+shake,0,0]},shell_left:{r:[0,-shake*4,apart*75],p:[-apart*10-shake,0,0]}});

export function mawMoves(m){
 const A=m.anims={},g=rig(m),L=m.rest,side=n=>n.endsWith('right')?1:-1,out=(n,k,y=0)=>[L[n].dir[0]*k,y,L[n].dir[2]*k];
 const always=['body','root','head','abdomen','strand','shell','shell_right','shell_left','jaw_right','jaw_left',...PART.map((_,i)=>'face_'+(i+1)),...g.legs];
 // what isn't said rests, and even at rest the faces breathe
 const full=(name,pose,T)=>t=>{const P=pose(t),k=T?Math.min(1,t/.12,(T-t)/.12):1;P.drop??=lowered(name,t);P.bones={...faces(0),...jaws(0),...shell(0),...P.bones};
  if(T)for(let i=1;i<9;i++){const f=P.bones['face_'+i];P.bones['face_'+i]={p:add(f.p,[0,.35*sin(TAU*t/1.4+i*1.7)*k,0]),r:add(f.r,[1.2*sin(TAU*t/1.7+i)*k,0,1.4*sin(TAU*t/2.1+i*2.3)*k])}}
  if(T){P.body={...P.body,p:add(P.body?.p??O,[.5*sin(TAU*t/1.9)*k,.5*sin(TAU*t/1.5)*k,0])};P.knot={...P.knot,p:add(P.knot?.p??O,[.7*sin(TAU*t/1.7+1)*k,.6*sin(TAU*t/1.3)*k,.6*sin(TAU*t/2.1)*k])}}return P};
 const make=(name,length,loop,pose)=>A[name]=g.bake(name,length,loop,full(name,pose,loop=='loop'?0:length),{always});
 const once=(name,pose,loop='once')=>make(name,TIMES[name][1],loop,pose);
 const steps=ways=>t=>map(g.legs,n=>ways[n]?ways[n](t):{w:O});
 // lowered, the mouth hangs just clear of the ground
 const LOW=10,low=t=>LOW*ease(t/.5);

 // ---- standing. The knot hangs, turns, and swallows; a leg feels for whoever is under it
 const feel=way(O,[4.3,5.0,[-5,34,-12],{tip:22}],[5.0,5.5,[4,22,-20],{tip:12}],[5.5,5.68,[4,0,-20],{hit:2}],[6.1,6.7,O,{h:20}]),shift=way(O,[1.5,1.9,[-5,0,-5],{h:12}],[7.1,7.5,O,{h:11}]);
 make('idle',8,'loop',t=>{const w=TAU*t/8,g1=gulp(t,2.2),g2=gulp(t,6.3,.7),sw=flow([0,0],[2,0],[2.2,1],[2.45,-1],[2.8,.3],[3.2,0],[8,0])(t);
  return{body:{p:[2*sin(w),-3+2.4*cos(2*w),0],r:[0,0,1.5*sin(w)]},knot:{p:[4.5*sin(w-.7),-4+3.6*cos(2*w-.8)-4*sw,2.5*sin(2*w-.4)],r:[2*sin(2*w-.6)-5*sw,9*sin(w-.5),3.5*sin(w-1)]},
   feet:steps({blade_right:feel,leg_3_left:shift})(t),bones:{...faces(i=>.12+.09*sin(2*w+i)+.75*(g1(i)+g2(i))),...jaws(flow([0,.1],[1.7,.1],[2.1,1],[2.35,0],[3,.1],[4.8,.1],[6.1,.9],[6.4,0],[7,.1],[8,.1])(t),flow([0,.1],[1.8,.1],[2.1,.9],[2.35,0],[3,.1],[4.9,.1],[6.15,.8],[6.4,0],[7,.1],[8,.1])(t))}}});

 // ---- walking: a wave of eight single legs, between the 2.5 blocks a second of its stroll and the 3.9 of its hunt. The knot is dragged along and swings through after each of them
 const WL=1.8,S=58,duty=.62;
 const stride=(t,len,s,d,h,ph)=>map(g.legs,n=>{const u=((t/len-ph(n))%1+1)%1,air=1-d;if(u<air){const x=u/air;return{w:[side(n)*3*sin(Math.PI*x),h*sin(Math.PI*x)**.8,s/2-s*(x-sin(TAU*x)/TAU*.8)],tip:12*sin(Math.PI*x)}}return{w:[0,0,-s/2+s*(u-air)/d]}});
 const phase=n=>ORDER.indexOf(n)/8;
 make('walk',WL,'loop',t=>{const w=TAU*t/WL;return{body:{p:[4*sin(w+.6),-5+1.8*cos(4*w),2*sin(2*w)],r:[2*sin(2*w),0,3*sin(w+.4)]},feet:stride(t,WL,S,duty,20,phase),
  knot:{p:[9*sin(w-.6),-7+3.4*cos(4*w-1.6),6+4.5*sin(2*w-1.2)],r:[-5+5*sin(2*w-1.6),7*sin(w-.9),-8*sin(w-1)]},bones:{...faces(i=>.12+.12*sin(2*w+i*.9)),...jaws(.3+.3*sin(2*w-1),.3+.3*sin(2*w-.3))}}});
 m.speeds={walk:S/(duty*WL)/16};
 // the game winds the strand up as a move ends
 make('reel',2,'loop',t=>{const k=1-ease(t/.5);return{knot:{p:[0,LOW*k,0]}}});

 // ---- slash: the hub heaves itself back and up, four front legs go up like scythes one after another, and fall in
 // turn; long after them the knot comes swinging through and snaps at what they pinned
 {const T=TIMES.slash[1],y=flow([0,0],[.24,-15],[.8,9],[1.0,11],[1.12,-18],[1.35,-20],[1.85,3],[T,0]),z=flow([0,0],[.24,-4],[.8,17],[1.0,20],[1.13,-20],[1.4,-17],[1.95,2],[T,0]),x=flow([0,0],[.5,-5],[1.0,6],[1.25,-5],[1.7,0],[T,0]);
 const ways={blade_right:way(O,[.12,.66,[30,104,-8],{tip:58}],[.66,1.0,[40,118,8],{tip:74}],[.98,1.1,[-34,0,-18],{hit:1.6,tip:8,arc:[34,22,-34]}],[1.1,1.5,[-66,0,2],{run:2.6}],[1.74,2.14,O,{h:34}]),
  blade_left:way(O,[.24,.76,[-28,96,-4],{tip:56}],[.76,1.04,[-38,110,10],{tip:72}],[1.02,1.14,[32,0,2],{hit:1.6,tip:8,arc:[-34,22,-32]}],[1.14,1.56,[62,0,20],{run:2.6}],[1.9,2.3,O,{h:34}]),
  leg_1_right:way(O,[.36,.86,[6,74,-16],{tip:48}],[.86,1.12,[8,84,-16],{tip:54}],[1.12,1.22,[-14,0,-28],{hit:1.8}],[2.05,2.4,O,{h:22}]),
  leg_1_left:way(O,[.48,.96,[-16,68,-10],{tip:46}],[.96,1.2,[-20,80,-6],{tip:54}],[1.2,1.3,[14,0,-24],{hit:1.8}],[2.18,2.52,O,{h:20}])};
 const kz=flow([0,0],[.3,-8],[.95,30],[1.12,26],[1.42,-34],[1.76,15],[2.12,-7],[T,0]),ky=flow([0,0],[.95,8],[1.18,0],[1.42,9],[1.6,0],[1.8,3],[2,0],[T,0]);
 once('slash',t=>({body:{p:[x(t),y(t),z(t)],r:[.6*z(t),0,x(t)]},feet:steps(ways)(t),knot:{p:[-x(t-.15),low(t)+ky(t),kz(t)],r:[-.9*kz(t-.06),0,1.5*x(t-.2)]},
  bones:{...faces(i=>flow([0,0],[.9,.5],[1.3,.9],[1.42,1.2],[1.52,-.1],[1.8,0],[T,0])(t-.012*i)+.7*gulp(t,1.62)(i)),...jaws(flow([0,0],[.5,.6],[1.0,.7],[1.38,1.5],[1.47,-.2],[1.75,.3],[T,0])(t))}}));}

 // ---- pounce: eight feet creep in, the hub sinks over the knot like a lid, and springs. The knot is torn along
 // behind, and comes down after the feet have
 {const T=TIMES.web_pounce[1],y=flow([0,0],[.35,-12],[1.05,-34],[1.4,-40],[1.56,20],[1.78,48],[1.98,30],[2.12,-22],[2.28,-31],[2.6,4],[T,0]),z=flow([0,0],[.9,10],[1.4,16],[1.6,-16],[2.0,-12],[2.2,-4],[T,0]),sway=t=>sin(TAU*1.3*t)*flow([0,0],[.6,0],[1.1,1],[1.38,1],[1.5,0],[T,0])(t);
 const ways=map(g.legs,n=>{const i=ORDER.indexOf(n),front=/blade|leg_1/.test(n),k=.01*i;
  if(n.startsWith('blade')){const[at,end]=RAKES.web_pounce[n],s=side(n);return way(O,[.14+i*.12,.42+i*.12,out(n,-9),{h:14}],[1.46,1.8,[s*14,92,-12],{tip:40}],[1.8,at-.14,[s*18,104,-4],{tip:52}],[at-.14,at,[s*6,0,-34],{hit:1.6,tip:6,arc:[s*24,18,-24]}],[at,end,[s*-4,0,-2],{run:2.4}],[end+.1,end+.36,O,{h:12}])}
  return way(O,[.14+i*.12,.42+i*.12,out(n,-9),{h:14}],[1.46+k*.5,1.66,add(out(n,-16),[0,34,front?-12:16]),{tip:front?14:-16}],[1.66,1.9,add(out(n,2),[0,40,front?-14:6]),{tip:front?26:0}],[1.9,2.06+k,out(n,15),{hit:1.6}],[2.36+i*.055,2.58+i*.055,O,{h:14}])});
 const ky=flow([0,0],[1.4,0],[1.58,4],[1.84,46],[2.02,36],[2.2,-2],[2.32,13],[2.46,-1],[T,0]),kz=flow([0,0],[1.35,10],[1.62,26],[1.9,10],[2.2,-16],[2.45,9],[2.7,-3],[T,0]);
 once('web_pounce',t=>({body:{p:[sway(t)*5,y(t),z(t)],r:[.7*z(t),0,-sway(t)*5]},feet:steps(ways)(t),knot:{p:[-sway(t-.12)*6,low(t)+ky(t),kz(t)],r:[-1.1*kz(t-.05),sway(t-.1)*14,sway(t-.1)*8]},
  bones:{...faces(i=>flow([0,0],[1.3,.5],[1.5,.2],[1.8,.9],[2.2,1.1],[2.45,.1],[T,0])(t-.01*i)),...jaws(flow([0,0],[.4,.3],[1.3,1.1],[1.5,.6],[1.9,1.4],[2.2,.2],[2.32,1],[2.6,0],[T,0])(t))}}));}

 // ---- spit: it retches, three times and each time deeper, and brings it up
 {const T=TIMES.silk_spit[1],heave=flow([0,0],[.16,.35],[.29,.05],[.45,.65],[.58,.2],[.82,1],[.93,1.05],[1.03,-1],[1.2,-1.05],[1.5,.35],[1.8,-.1],[T,0]);
 const ways={blade_right:way(O,[.1,.42,[20,26,6],{tip:22}],[.42,.6,[22,0,6],{hit:1.8}],[1.5,1.8,O,{h:16}]),blade_left:way(O,[.26,.62,[-20,26,6],{tip:22}],[.62,.8,[-22,0,6],{hit:1.8}],[1.64,1.94,O,{h:16}]),
  leg_1_right:way(O,[.66,.93,[14,52,-10],{tip:36}],[.93,1.03,[10,0,-16],{hit:1.8}],[1.78,2.04,O,{h:12}]),leg_1_left:way(O,[.7,.96,[-14,48,-10],{tip:36}],[.96,1.07,[-10,0,-16],{hit:1.8}],[1.88,2.14,O,{h:12}])};
 once('silk_spit',t=>{const h=heave(t),q=heave(t-.05);return{body:{p:[tremble(t,.6,.95,9)*1.5,h>0?-24*h:9*h,h>0?21*h:24*h],r:[14*h,0,0]},feet:steps(ways)(t),knot:{p:[tremble(t,.6,.97,11)*2,low(t)+10*Math.max(0,q)+20*Math.max(0,-h),q>0?34*q:50*q],r:[q>0?-30*q:-34*q,0,0]},
  bones:{...faces(i=>flow([0,0],[.18,.4],[.3,.1],[.48,.75],[.6,.25],[.9,1.1],[1.03,1.5],[1.25,1.2],[1.45,.1],[T,0])(t-.012*i)+.6*gulp(t,1.55)(i)),...jaws(flow([0,0],[.18,.5],[.3,0],[.48,.9],[.6,.1],[.9,1.2],[1.05,1.6],[1.3,1],[1.5,-.1],[1.7,.3],[T,0])(t))}}});}

 // ---- lash: the knot is drawn out to one side and swung round like a wrecking ball; the front legs step over it
 {const T=TIMES.silk_lash[1],sweep=flow([0,0],[.5,-24],[1.25,-74],[1.5,-68],[2.25,2],[3.0,68],[3.18,76],[3.6,-14],[3.85,5],[T,0]),far=flow([0,0],[.5,9],[1.3,52],[1.5,56],[3.0,58],[3.2,46],[3.5,-6],[3.8,3],[T,0]),lean=flow([0,0],[1.3,1],[1.6,.9],[3,-1],[3.25,-.9],[3.7,.15],[T,0]);
 const hop=(a,to,b)=>way(O,[a,a+.36,to,{h:52,bend:20}],[b,b+.3,O,{h:12}]);
 const ways={leg_1_right:hop(1.34,[4,0,6],3.4),blade_right:hop(1.76,[5,0,3],3.52),blade_left:hop(2.34,[-5,0,3],3.64),leg_1_left:hop(2.72,[-4,0,6],3.46),leg_3_left:way(O,[.5,.8,out('leg_3_left',9),{h:12}],[3.3,3.6,O,{h:12}]),leg_2_right:way(O,[2.05,2.35,out('leg_2_right',8),{h:12}],[3.6,3.9,O,{h:12}])};
 once('silk_lash',t=>{const a=sweep(t)*Math.PI/180,f=far(t),b=lean(t);return{body:{p:[-24*b,-15*ease(t/.9)*(1-ease((t-3.2)/.6)),8*Math.abs(b)],r:[0,0,-15*b]},feet:steps(ways)(t),
  knot:{p:[-sin(a)*f,low(t)+.14*f+tremble(t,.9,1.45,9)*1.2,-cos(a)*f*.8+f*.25],r:[.5*f*cos(a),.9*sweep(t-.04),-.7*f*sin(a)]},
  bones:{...faces(i=>flow([0,0],[1.2,.6],[1.6,1],[3.0,1],[3.3,.2],[T,0])(t)*(1+.2*sin(TAU*1.5*t+i))),...jaws(flow([0,0],[1.1,.8],[1.5,1.4],[3.0,1.3],[3.3,0],[T,0])(t))}}});}

 // ---- ambush: the legs come in one by one until it stands on a point; nothing but the mouth moves. Then the knot is
 // snatched up into the hub and all of it goes
 {const T=TIMES.ambush[1],up=flow([0,0],[1.34,0],[1.42,10],[1.56,95],[T,270]),y=flow([0,0],[.9,7],[1.24,5],[1.37,-16],[1.45,0],[T,0]);
 const ways=map(g.legs,n=>{const i=ORDER.indexOf(n),f=way(O,[.08+i*.105,.34+i*.105,out(n,-26),{h:16}]);return t=>{const a=f(t),k=ease((t-1.385-i*.01)/.2);return{...a,l:add(out(n,-42),[0,14+(i%3)*4,0]),k,up:.5*k}}});
 once('ambush',t=>{const u=up(t),snatch=ease((t-1.22)/.2);return{body:{p:[tremble(t,1.05,1.37,11)*1.2,y(t)+u,0]},feet:map(g.legs,n=>ways[n](t)),knot:{p:[0,low(t)+(lowered('ambush',t)-LOW-7)*snatch+u,0],r:[0,50*ease((t-.2)/1)+60*snatch,0]},
  bones:{...faces(i=>flow([0,0],[.9,.15],[1.2,.05],[1.35,.8],[T,.5])(t-.02*i)),...jaws(flow([0,0],[.5,.5],[.7,0],[.95,.6],[1.15,.1],[1.35,1.3],[T,1])(t),flow([0,0],[.55,.6],[.75,0],[1,.7],[1.2,.1],[1.35,1.3],[T,1])(t))}}},'hold');}
 // ---- the drop: the legs strike first, all round; the knot falls through them and hits the ground after
 {const T=TIMES.ambush_drop[1],fall=t=>{const u=Math.min(1,Math.max(0,(t-1.04)/.46));return 270*(1-u**1.7)},y=flow([0,0],[1.48,0],[1.62,-38],[1.76,-36],[2.2,3],[2.5,-2],[T,0]);
 const ky=flow([0,38],[1.3,38],[1.5,30],[1.6,-4],[1.72,15],[1.86,-3],[1.97,4],[2.07,0],[T,0]),kz=flow([0,0],[1.6,0],[1.8,-9],[2.1,7],[2.4,-2],[T,0]);
 const ways=map(g.legs,n=>{const i=ORDER.indexOf(n);return t=>{const land=1.5+.011*i,q=1-ease((t-1.2)/(land-1.2)),s=way(out(n,n.startsWith('blade')?8:14),[1.92+i*.075,2.18+i*.075,O,{h:15}])(t);return{w:[s.w[0],s.w[1]+(t<land?60*(1-Math.max(0,(t-1.04)/(land-1.04))**2.2):0),s.w[2]],l:add(out(n,-38),[0,20,0]),k:t<1.2?1:q,tip:s.tip,up:.5*q}}});
 once('ambush_drop',t=>({body:{p:[0,fall(t)+y(t),0],r:[0,0,3*kz(t)*.3]},feet:map(g.legs,n=>ways[n](t)),knot:{p:[kz(t)*.5,LOW+fall(t)+ky(t),kz(t)],r:[-kz(t),40*(1-ease((t-1.1)/.6)),kz(t)*.6]},
  bones:{...faces(i=>flow([0,.6],[1.5,.4],[1.64,1.5],[1.9,.5],[2.2,.2],[T,0])(t-.01*i)+.6*gulp(t,2.1)(i)),...jaws(flow([0,1],[1.6,1.6],[1.72,.4],[2,.9],[2.2,0],[T,0])(t))}}));}

 // ---- enraged: it hauls itself as high as it goes, whirls its faces and drums on the ground with four legs in turn
 {const T=TIMES.enrage[1],y=flow([0,0],[.2,-16],[.8,11],[1.4,9],[1.72,-12],[2,2],[T,0]),r=flow([0,0],[.4,5],[1.0,26],[1.45,24],[1.85,3],[T,0]),turn=t=>-760*ease((t-.35)/1.6);
 const drum=(n,i)=>{const a=.18+i*.09,b=1.0+i*.07,to=[side(n)*8,64-6*i,n.startsWith('blade')?-14:-6];return way(O,[a,a+.5,to,{tip:44}],[a+.5,b-.09,add(to,[0,8,2]),{tip:50}],[b-.09,b,out(n,4),{hit:1.8}],[b+.02,b+.19,add(out(n,4),[0,44,-4]),{tip:30}],[b+.24,b+.34,out(n,1),{hit:1.8}],[1.78+i*.07,2.0+i*.07,O,{h:14}])};
 const ways=map(['blade_right','leg_1_left','blade_left','leg_1_right'],drum);
 once('enrage',t=>{const a=turn(t)*Math.PI/180;return{body:{p:[-.35*r(t)*sin(a),y(t),-.35*r(t)*cos(a)+6*ease(t/.6)*(1-ease((t-1.6)/.5))]},feet:steps(ways)(t),knot:{p:[r(t)*sin(a),low(t)+.8*r(t),r(t)*cos(a)],r:[1.5*r(t)*cos(a),0,-1.5*r(t)*sin(a)]},
  bones:{...faces(i=>flow([0,0],[.9,.6],[1.02,1.7],[1.5,1.5],[1.9,.2],[T,0])(t-.012*i)),...jaws(flow([0,0],[.8,.6],[1.0,1.8],[1.5,1.6],[1.8,0],[T,0])(t))}}});}

 // ---- the cocoon. It runs backwards, stands over its knot and winds it in
 const TUCK=-22,SIT=-18,tucked=()=>map(g.legs,n=>({w:out(n,TUCK)}));
 {const CY=.44,D2=.56,run=t=>ease(t/.16)*(1-ease((t-.84)/.16));
 once('cocoon_spin',t=>{const q=run(t),st=stride(t,CY,-BACKWARD*CY*D2*.6,D2,22,phase),k=ease((t-.75)/.65);
  return{body:{p:[0,-6*q+SIT*k+tremble(t,.9,1.4,6)*1.5,4*q],r:[5*q,0,4*sin(TAU*t/CY)*q]},feet:map(g.legs,n=>{const i=ORDER.indexOf(n),f=way(O,[.88+i*.035,1.1+i*.035,out(n,TUCK),{h:14}])(t);return{w:add(f.w,st[n].w.map(v=>v*q)),tip:f.tip+(st[n].tip??0)*q}}),
   knot:{p:[4*sin(TAU*t/CY-.8)*q,low(t),-16*q+5*sin(Math.PI*Math.min(1,Math.max(0,(t-1)/.35)))],r:[-14*q,0,6*sin(TAU*t/CY-1)*q]},
   bones:{...faces(.3*q),...jaws(.5*q),...shell(.05*(1-ease((t-1)/.45)),flow([0,.25],[.5,.4],[1.45,1.03],[1.5,1])(t))}}},'hold');}
 const inside=(t,o={})=>({body:{p:[o.x??0,SIT+(o.y??0),0],r:[0,0,-(o.roll??0)*.4]},feet:tucked(),knot:{p:[o.x??0,LOW+(o.up??0),o.z??0],r:[o.pitch??0,o.yaw??0,o.roll??0]},bones:{...faces(o.face??0),...shell(o.apart??0,1+(o.big??0),o.shake??0)}});
 // it breathes in there, and swings on its strand; now and then something kicks
 make('cocoon',3,'loop',t=>{const w=TAU*t/3,kick=sin(Math.PI*Math.min(1,Math.max(0,(t-1.9)/.4)))**2;return inside(t,{big:.05*(.5-.5*cos(2*w))+.07*kick,x:6*sin(w)+3*kick,y:-3*(1-cos(w)),up:1.6-1.6*cos(w),roll:9*sin(w)-8*kick,yaw:5*sin(2*w)})});
 // with every gulp of life it swings
 make('cocoon_heal',.7,'once',t=>{const k=flow([0,0],[.2,1],[.44,-.15],[.7,0])(t);const q=flow([0,0],[.24,1],[.5,-.8],[.7,0])(t);return inside(t,{big:.17*k,y:-9*k,x:7*q,roll:13*q,yaw:-6*q})});
 make('cocoon_frayed',.8,'loop',t=>{const w=TAU*t/.8;return inside(t,{big:.03*sin(2*w),apart:.09+.03*sin(w),shake:sin(4*w)*.7,x:2.5*sin(w),roll:5*sin(w-.4),yaw:4*sin(2*w),face:.25+.2*sin(w),y:1.5*sin(2*w)})});
 // the faces press out from inside, the shell gives and closes again, gives further, and the legs set themselves
 const brace=map(g.legs,n=>{const i=ORDER.indexOf(n);return way(out(n,TUCK),[.18+i*.1,.38+i*.1,out(n,-6),{h:16}])});
 const strain=flow([0,.05],[.18,.8],[.32,.2],[.52,1.2],[.66,.4],[.86,1.7],[.98,1],[1.2,2.4]);
 const hatching=t=>{const k=strain(t),P=inside(t,{apart:.2*k,big:.05*k,shake:tremble(t,.1,1.2,7)*1.4,x:tremble(t,.1,1.2,3)*9,roll:tremble(t,.1,1.2,3.4)*16,pitch:-9*k,face:.45*k,y:-6*ease(t/1.2)-6*k});P.feet=map(g.legs,n=>brace[n](t));P.bones={...P.bones,...jaws(.5*k)};return P};
 once('cocoon_hatch',hatching,'hold');
 // the shell is flung off; the hub heaves up on one leg after another and hauls the knot after it, last of all
 {const T=TIMES.cocoon_burst[1],y=flow([0,SIT-20.4],[.1,-42],[.42,10],[.62,13],[.86,-10],[1.12,3],[T,0]),h=flow([0,LOW],[.16,2],[.34,8],[.78,70],[.98,56],[1.2,67],[T,DROP]),H=hatching(1.2),rz=flow([0,H.knot.r[2]],[.33,-12],[.74,14],[1.1,-6],[T,0]),bx=flow([0,H.body.p[0]],[.3,0],[T,0]),bz=flow([0,H.body.r[2]],[.3,-3.6],[.7,4.2],[1.05,-1.8],[T,0]),sx=flow([0,H.knot.p[0]],[.3,-6],[.7,7],[1.05,-3],[T,0]);
 once('cocoon_burst',t=>({body:{p:[bx(t),y(t),0],r:[0,0,bz(t)]},feet:map(g.legs,n=>way(out(n,-6),[.06+ORDER.indexOf(n)*.055,.3+ORDER.indexOf(n)*.055,O,{h:26}])(t)),knot:{p:[sx(t),h(t)-(DROP-lowered('cocoon_burst',t)),0],r:[flow([0,H.knot.r[0]],[.3,12],[.8,-12],[1.1,4],[T,0])(t),0,rz(t)]},
  bones:{...faces(i=>flow([0,1.08],[.16,1.8],[.6,1.3],[1,.3],[T,0])(t-.01*i)),...jaws(flow([0,1.2],[.14,1.7],[.6,1.3],[.9,0],[T,0])(t)),...shell(flow([0,.48],[.2,1.3],[.6,1.8],[T,1.8])(t),flow([0,1.12],[.2,1.15],[.42,.9],[.7,0],[T,0])(t))}}));}

 // ---- torn out: all eight legs give way outward, and the knot lies on its side beneath them and gasps
 const FLAT=-50,LIE={z:-13,pitch:24,roll:52},SPREAD=22,PAW=1.6;
 const lying=(t,k=1)=>{const w=TAU*t/PAW;return{body:{p:[3*k*sin(w),(FLAT+3*sin(w))*k,(16+2*sin(w+1))*k],r:[0,0,4*k*sin(w)]},feet:map(g.legs,n=>{const u=((t/PAW-ORDER.indexOf(n)/8)%1+1)%1,x=u<.3?u/.3:0;return{w:add(out(n,SPREAD*k),[side(n)*3*sin(Math.PI*x)*k,15*sin(Math.PI*x)*k,0]),tip:12*sin(Math.PI*x)*k}}),
  knot:{p:[2*k*sin(w-.5),0,LIE.z*k],r:[(LIE.pitch+5*sin(w))*k,6*k*sin(w+.6),(LIE.roll+6*sin(w-.3))*k]},bones:{...faces(i=>k*(.4+.35*sin(2*w-i*.7))),...jaws(k*(.7+.6*sin(2*w)),k*(.7+.6*sin(2*w-.8))),...shell(1.6,0)}}};
 make('cocoon_back',PAW,'loop',t=>lying(t));
 {const T=TIMES.cocoon_torn[1],y=flow([0,0],[.1,10],[.4,1.16],[.56,.84],[.74,1.06],[.95,1],[T,1]),roll=flow([0,0],[.1,-.3],[.42,1.25],[.62,.85],[.85,1.05],[T,1]);
 once('cocoon_torn',t=>{const P=lying(t+PAW-T),k=ease(t/.36),drop_=flow([0,SIT],[.1,SIT+12],[.4,FLAT-7],[.56,FLAT+6],[.76,FLAT-2],[1,FLAT],[T,FLAT])(t);P.body.p=[P.body.p[0]*k,drop_+(P.body.p[1]-FLAT)*k,P.body.p[2]*k];P.body.r=P.body.r.map(v=>v*k);
  P.feet=map(g.legs,n=>{const i=ORDER.indexOf(n),f=way(out(n,TUCK),[.02+i*.022,.24+i*.022,out(n,SPREAD),{h:18}])(t),q=ease((t-.5)/.4),paw=P.feet[n];return{w:f.w.map((v,j)=>v+(paw.w[j]-out(n,SPREAD)[j])*q),tip:f.tip+paw.tip*q}});
  const r=roll(t);P.knot={p:[P.knot.p[0]*k,LOW*(1-k)+12*sin(Math.PI*Math.min(1,t/.36)),P.knot.p[2]*k],r:P.knot.r.map((v,i)=>i==1?v*k:v*r)};
  P.bones={...P.bones,...faces(i=>flow([0,.1],[.12,1.6],[.5,1],[.9,.5],[T,.4])(t-.01*i)+ease((t-.6)/.8)*(P.bones['face_1']&&.35*sin(2*TAU*(t+PAW-T)/PAW-i*.7))),...shell(flow([0,.09],[.14,.7],[.4,1.2],[.6,1.6],[T,1.6])(t),flow([0,1],[.16,1.08],[.34,.7],[.52,0],[T,0])(t))};return P});}
 // the legs find their feet one after another and push; the hub comes up, then the strand draws tight
 {const T=TIMES.cocoon_rise[1],up=flow([0,0],[.16,-.08],[.62,.72],[.84,1.06],[1.05,.94],[T,1]),h=flow([0,LOW],[.3,LOW-2],[.55,14],[.95,71],[1.12,59],[T,DROP]);
 once('cocoon_rise',t=>{const P=lying(t),q=1-ease(t/.4),u=1-up(t),k=1-ease((t-.18)/.5);P.body={p:[P.body.p[0]*q,FLAT*u+3*sin(TAU*t/PAW)*q,(16+2*sin(TAU*t/PAW+1))*u],r:P.body.r.map(v=>v*q)};
  P.feet=map(g.legs,n=>{const i=ORDER.indexOf(n),paw=P.feet[n],f=way(out(n,SPREAD),[.12+i*.07,.38+i*.07,O,{h:16}])(t),e=1-ease(t/.16);return{w:f.w.map((v,j)=>v+(paw.w[j]-out(n,SPREAD)[j])*e),tip:f.tip+paw.tip*e}});
  P.knot={p:[P.knot.p[0]*k,h(t)-LOW*ease(1-t/.3)-(DROP-lowered('cocoon_rise',t)),P.knot.p[2]*k+7*flow([0,0],[.7,0],[.95,1],[1.2,-.5],[T,0])(t)],r:P.knot.r.map(v=>v*k)};P.bones={...faces(i=>k*(.4+.35*sin(2*TAU*t/PAW-i*.7))),...jaws(k*(.7+.6*sin(2*TAU*t/PAW)),k*(.7+.6*sin(2*TAU*t/PAW-.8))),...shell(1.6,0)};return P});}

 // ---- being hit: the hub gives a little; the knot swings on for a while
 const HURT=1.15,jolt=flow([0,0],[.13,1],[.42,-.55],[.74,.26],[HURT,0]);
 make('hurt',HURT,'once',t=>({body:{p:[-6*jolt(t),-16*Math.max(0,jolt(t)),13*flow([0,0],[.12,1],[.5,.2],[HURT,0])(t)],r:[-5*jolt(t),0,4*jolt(t)]},feet:steps({leg_1_left:way(O,[.12,.38,[-12,0,9],{h:20}],[.7,1.02,O,{h:12}]),blade_right:way(O,[.2,.46,[9,0,10],{h:24}],[.8,1.1,O,{h:13}])})(t),knot:{p:[-10*jolt(t-.04),0,30*jolt(t-.04)],r:[-34*jolt(t-.06),20*jolt(t-.1),12*jolt(t-.06)]},
  bones:{...faces(i=>1.1*Math.max(0,jolt(t-.04-.015*i))),...jaws(1.4*Math.max(0,jolt(t-.06)))}}));

 // ---- arriving: a heap on the ground. The legs open one by one, it gets up on them, and then hauls up its weight
 {const T=ARRIVE,CURL=70,y=flow([0,-58],[.5,-60],[1.0,-46],[1.7,-8],[1.95,8],[2.2,-3],[T,0]),h=flow([0,-54],[1.15,-54],[1.5,-44],[1.98,7],[2.2,-6],[T,0]);
 make('spawn',T,'once',t=>({drop:0,body:{p:[tremble(t,.2,1.2,5)*2,y(t),0]},feet:map(g.legs,n=>{const i=ORDER.indexOf(n);const f=way(out(n,-44),[.12+i*.14,.5+i*.14,out(n,4),{h:44,bend:20}],[1.6+i*.06,1.82+i*.06,O,{h:8}])(t);return{...f,tip:f.tip-CURL*(1-ease((t-.12-i*.14)/.34))}}),
  knot:{p:[tremble(t,.2,1.3,4)*3,h(t),5*flow([0,0],[1.6,0],[1.9,1],[2.2,-1],[T,0])(t)],r:[-8*flow([0,1],[1.2,1],[1.9,-1],[2.2,.6],[T,0])(t),50*(1-ease((t-.8)/1.2)),tremble(t,.2,1.4,4)*6]},
  bones:{...faces(i=>flow([0,0],[1.8,.1],[2.1,1.1],[2.35,.2],[T,0])(t-.012*i)),...jaws(flow([0,0],[1.8,.2],[2.1,1.5],[2.35,0],[T,0])(t))}}));}

 // ---- dying. A last convulsion; the strand lets go and the knot falls, first of all; then the legs, which have
 // nothing left to carry, slide out one by one. The last one feels about, the mouth swallows once more
 {const T=DEATH,y=flow([0,0],[.2,-10],[.55,12],[.8,10],[1.02,-14],[1.3,-10],[1.7,-26],[2.1,-34],[2.6,-58],[2.75,-55],[3.0,-68],[T,-69]),bz=flow([0,0],[1,0],[2.6,26],[T,28]),bx=flow([0,0],[1.2,0],[1.5,7],[1.9,-8],[2.4,5],[2.9,0],[T,0]);
 const ky=flow([0,0],[.55,12],[.76,9],[.98,-62],[1.1,-48],[1.24,-62],[1.34,-57],[1.44,-62],[T,-64]),kz=flow([0,0],[.55,8],[1,0],[1.6,-8],[2.2,-13],[T,-13]),roll=flow([0,0],[.98,0],[1.12,-10],[1.5,22],[2.1,40],[2.7,56],[2.95,50],[T,52]);
 const FALL={leg_2_left:1.22,blade_right:1.42,leg_3_right:1.62,leg_1_left:1.82,leg_1_right:2.0,leg_3_left:2.16,blade_left:2.3,leg_2_right:2.44};
 const ways=map(g.legs,n=>{const a=FALL[n],b=n=='blade_left';return way(O,...(n.startsWith('blade')?[[.12,.5,[side(n)*10,40,-6],{tip:26}],[.5,.74,O,{hit:1.6}]]:[]),[a,a+.4,out(n,n.startsWith('blade')?22:34),{h:9,tip:10}],[2.5+.05*ORDER.indexOf(n),2.8+.05*ORDER.indexOf(n),out(n,n.startsWith('blade')?36:/leg_3/.test(n)?62:/leg_1/.test(n)?46:50),{h:3,tip:46}],...(b?[[3.1,3.32,add(out(n,33),[0,24,0]),{tip:52}],[3.32,3.44,out(n,34),{hit:2,tip:46}],[3.55,3.7,add(out(n,34),[0,10,0]),{tip:50}],[3.7,3.82,out(n,36),{hit:2,tip:46}]]:[]))});
 make('death',T,'hold',t=>{const last=gulp(t,3.05,.9);return{body:{p:[bx(t)+tremble(t,.1,.8,9)*2.5,y(t),bz(t)],r:[-.4*bz(t),0,bx(t)]},feet:map(g.legs,n=>ways[n](t)),knot:{p:[tremble(t,.1,.8,11)*3,ky(t),kz(t)],r:[flow([0,0],[.5,-20],[.95,12],[1.6,16],[T,24])(t),8*sin(TAU*t/1.3)*(1-ease((t-.6)/.6)),roll(t)]},
   bones:{...faces(i=>flow([0,0],[.5,1.5],[.85,1.2],[1.02,1.6],[1.4,.5],[2.6,.35],[3.7,.18],[T,.15])(t-.012*i)+last(i)),...jaws(flow([0,0],[.5,1.7],[.9,1.2],[1.4,.4],[2.8,.3],[3.0,1.1],[3.3,-.1],[3.7,.35],[T,.35])(t))}}});}
 m.death=DEATH;return g}
