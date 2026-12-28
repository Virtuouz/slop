// The wide moves of her second stage: two wills over one scythe, and whoever stands around them is
// in the way. The scythe is torn round and drags her along; she and her claw take one half each and
// then swap; the claw rakes the floor in a fan, and it breaks open along five furrows. Ticks, model
// units, she faces -Z.
import {curve,ramp,window,add,mul,unit,rad} from './math.mjs';
import {steps,turn} from './actor.mjs';
import {slit,chips} from './floor.mjs';
import {moved,passing} from './second_ways.mjs';
import {talons,lit,crack} from './second_moves.mjs';
import * as phrase from './second_phrase.mjs';

/** The scythe as she holds it: hand from her, round her (90 at her right), how far up, the roll. */
const held=track=>(t,[x,,z,yaw])=>{
 const [hx,hy,hz,a,e,r]=track(t),s=Math.sin(a*rad),c=Math.cos(a*rad),S=Math.sin(e*rad),C=Math.cos(e*rad);
 return {at:add([x,0,z],turn([hx,hy,hz],yaw)),up:turn([C*s,S,-C*c],yaw),blade:turn(add(mul([-c,0,-s],Math.cos(r*rad)),mul([-S*s,C,S*c],Math.sin(r*rad))),yaw)}};
/** Her feet on a way that turns: [when it lands, which, how long, how high]; each lands where she will need it. */
function trodden(root,rows,wide=1,own={right:[4.4,3],left:[-3.8,-3.5]}){
 const under=(t,s)=>{const r=root(t),p=turn([own[s][0]*wide,0,own[s][1]*wide],r[3]);return [r[0]+p[0],0,r[2]+p[2]]};
 return Object.fromEntries(['right','left'].map(s=>{const mine=rows.filter(r=>r[1]===s);
  return [s,steps([{at:0,to:under(0,s)},...mine.map(([at,,long,up=3],i)=>({at,for:long,up,to:under(i+1<mine.length?(at+mine[i+1][0]-mine[i+1][2])/2:at+1.5,s)}))])]}))}
const feet=(way,t)=>({right:{at:way.right(t),pole:[.4,0,-1]},left:{at:way.left(t),pole:[-.4,0,-1]}});
const REST=[-6,-4,7, -17,2,10, -19,6,11, 34,-6,-18],HAND=[8,19,-2.5,157,-20,0],CLAW=[-8.6,15.5,-4.5, -.1,-1,-.15];
const told=(root,spine,hand,claw,way,{hold=()=>0,grip=()=>-8,open=()=>.4,shake=()=>0})=>t=>{
 const r=root(t),s=spine(t),c=claw(t),j=shake(t);
 return {root:r,hipsR:s.slice(0,3),waist:s.slice(3,6),chest:s.slice(6,9).map((v,i)=>v+j*[.6,1.2,.4][i]*Math.sin(t*8.3+i)),head:s.slice(9),scythe:hand(t,r),
  hands:{right:{grip:0,pole:[1,-.35,.5]},left:{at:[c[0]+.8*j*Math.sin(t*8.1),c[1]+.8*j*Math.cos(t*6.7),c[2]],dir:unit(c.slice(3)),grip:grip(t),hold:hold(t),pole:[-1,-.2,.5],open:open(t)}},feet:feet(way,t)}};

// ------------------------------------------------------------------ dragged round
// The claw closes on the shaft and wrings it, until the blade lies the wrong way round. Then the
// scythe runs, and she hangs on it by one hand: once round her, low. She stems herself against it,
// the claw tears once more, and it goes round again, far out and at the height of a chest.
const dragged=(()=>{
 const middle=curve([[0,-1.6,-3,0,-4],[4,-2.4,-5,-1,6],[8,-3,-7,-3,14],[11.4,-3,-7,-3,16],[13,-1,-6,0,-8],[15,3,-5,3,-88],[17.4,5.6,-5.6,1,-206],[19.8,4,-6,-4,-318],[22,1,-7,-5,-376],[24.6,-1,-8.6,-4,-388],[28,-1.4,-8.4,-4,-380],[29.6,0,-6,-3,-412],[31.4,4,-3.6,-3,-512],[33.6,7,-3,-8,-648],[35.8,4,-4,-14,-752],[38.4,1,-6,-15,-788],[42,0,-5,-14,-782],[47,-1,-3.4,-13,-774],[56,-1.6,-3,-13,-772]]);
 const spine=curve([[0,...REST],[4,-12,-14,4,-18,-8,6,-18,-8,7,34,14,-10],[8,-18,-24,0,-18,-18,2,-16,-22,2,38,34,-2],[11.4,-18,-26,0,-18,-20,2,-16,-24,2,38,40,0],[13,-8,-24,-6,-8,-20,-6,-8,-26,-6,20,20,4],[15,8,-20,-10,2,-18,-10,0,-24,-10,8,-22,10],[19.8,6,-20,-12,2,-18,-12,0,-24,-12,8,-20,12],[22,-10,-20,-4,-10,-16,-4,-10,-20,-4,24,0,6],[24.6,-24,-18,4,-16,-16,4,-14,-20,4,42,26,-4],[28,-26,-20,4,-18,-18,4,-14,-24,4,44,32,-4],[29.6,-6,-26,-8,-4,-22,-8,-4,-28,-8,14,10,8],[31.4,14,-22,-16,6,-20,-13,4,-28,-12,-2,-30,16],[33.6,16,-22,-17,6,-20,-14,4,-28,-12,-4,-30,16],[35.8,0,-18,-8,0,-16,-8,0,-22,-8,14,-10,8],[38.4,-20,-10,6,-20,-8,6,-18,-10,8,42,14,-10],[42,-16,-7,7,-20,-2,9,-20,-2,10,40,2,-16],[47,-8,-4,7,-18,1,10,-19,5,11,35,-5,-18],[56,...REST]]);
 const hand=held(curve([[0,...HAND],[4,10,20,0,158,-17,20],[8,11.4,22,1,158,-13,130],[11.4,11.4,22,1,160,-13,180],[13,14,22,-1,146,-18,180],[15,16,21.5,-3,122,-22,180],[19.8,16,21.5,-3,116,-22,180],[22,13.4,22,-1,136,-16,180],[24.6,11.6,24,0,158,-9,180],[28,11.6,25,0,162,-7,180],[29.6,15,25,-2,146,-9,180],[31.4,18,25,-4,122,-10.5,180],[33.6,18,25,-5,108,-10.5,180],[35.8,14.6,23,-4,128,-14,180],[38.4,11,20.5,-2.6,150,-18,140],[42,9,19.4,-2.4,160,-20,60],[47,8,19,-2.5,157,-20,0],[56,...HAND]]));
 const claw=curve([[0,...CLAW],[13,-8,21,6,.4,-.6,.4],[15,-20,29,3,-.8,.2,.3],[19.8,-21,32,4,-.8,.4,.3],[22,-12,27,-4,-.3,-.2,-.6],[28.6,-8,23,2,.2,-.6,.2],[31,-21,34,4,-.8,.5,.3],[34,-22,35,3,-.8,.4,.2],[38.4,-12,20,-6,-.2,-.9,-.3],[44,...CLAW],[56,...CLAW]]);
 // It pulls her off her place, always to where it is just then: the second time far.
 const pulled=curve([[0,0],[12.4,0],[15,3],[20,3],[23,0],[28.4,0],[31,15],[34.4,17],[37.6,6],[41,0],[56,0]]),
  root=t=>{const r=middle(t),k=pulled(t)[0];if(!k)return r;const d=hand(t,[0,0,0,r[3]]).up,l=Math.hypot(d[0],d[2]);return [r[0]+d[0]/l*k,r[1],r[2]+d[2]/l*k,r[3]]};
 const way=trodden(root,[[6,'right',2.6,3],[10.6,'left',2.4,2],[14.4,'right',2,4],[16.2,'left',2,4],[18,'right',2,4],[19.8,'left',2,4],[21.8,'right',2,4],[24.4,'left',2.2,4],[29.8,'right',1.5,5],[31,'left',1.5,5],[32.2,'right',1.5,5],[33.4,'left',1.5,5],[34.6,'right',1.5,5],[35.8,'left',1.5,5],[37.2,'right',1.8,4],[39.4,'left',2.2,3],[44,'right',2.6,2]],1.25);
 const wring=t=>window(t,2.4,4.6,11.4,12.8),again=t=>window(t,21.8,23.8,28,29.4);
 return {ticks:56,root,tell:told(root,spine,hand,claw,way,{hold:t=>Math.max(wring(t),again(t)),grip:()=>4,open:t=>.4+.5*window(t,12.6,14.6,20,22)+.5*window(t,29.6,31,34,37),shake:t=>window(t,4,6,11,12.4)+1.3*window(t,23,25,28,29)})}})();

// ------------------------------------------------------------------ quarrel
// The blade comes to her, across the front from her right to her left. The claw will not wait: it
// tears round behind her at the same time. Both have swung to the wrong side, she turns about, and
// now the blade has the half behind and the claw the half before.
const quarrel=(()=>{
 const root=curve([[0,-1.6,-3,0,-4],[4,0,-5,1,-24],[9,2,-7,3,-48],[11.6,2,-7,2.6,-48],[13.2,1,-8.2,-1,-20],[14.6,0,-8.2,-4,14],[16,-1,-6.6,-4,42],[18,-1.6,-5.2,-2,60],[21,-1,-4.2,1,96],[24.4,1,-5,1,168],[28,2,-7,1,226],[30.6,2,-7,1,232],[32,1,-8.2,3,204],[33.4,0,-8.2,5,172],[34.8,-1,-6.6,5,144],[37,-1.4,-4.8,5,126],[41,-1.4,-4,6,140],[46,-1.6,-3.2,7,150],[54,-1.6,-3,7,152]]);
 const spine=curve([[0,...REST],[4,-10,-12,0,-12,-12,0,-12,-14,0,26,24,2],[9,-10,-18,-5,-10,-18,-6,-10,-22,-6,20,46,8],[11.6,-12,-18,-6,-12,-18,-6,-12,-24,-6,24,48,8],[13.2,-20,-6,-2,-16,-6,-2,-14,-8,-2,36,20,2],[14.6,-20,6,2,-14,8,2,-10,10,2,32,-16,-2],[16,-12,12,3,-8,14,3,-6,20,3,20,-36,-4],[18,-4,14,2,-2,16,2,0,24,2,4,-30,-4],[21,-2,10,2,0,14,2,2,20,2,0,10,0],[24.4,-6,12,2,-4,14,2,-2,20,2,8,-20,-4],[28,-8,14,3,-6,18,3,-4,24,3,12,-48,-6],[30.6,-10,14,3,-8,18,3,-6,24,3,16,-52,-6],[32,-18,4,0,-14,4,0,-12,6,0,32,-22,0],[33.4,-18,-8,-2,-14,-10,-2,-12,-12,-2,32,10,2],[34.8,-12,-14,-4,-10,-16,-4,-8,-22,-4,22,28,4],[37,-4,-12,-3,-4,-14,-3,-4,-18,-3,8,20,3],[41,-6,-8,3,-12,-5,5,-12,-4,6,24,4,-8],[46,-6,-4,6,-16,1,9,-18,4,10,33,-4,-16],[54,...REST]]);
 const hand=held(curve([[0,...HAND],[5,8,20,-3,134,-16,0],[11.6,7.4,20.4,-5,130,-13,0],[13.2,11,20,-10,84,-13,0],[14.6,8,20.6,-16,20,-12,0],[16,2.4,21.6,-16,-34,-10,0],[17.6,-1.6,23,-13,-70,-4,0],[20,-1,24.6,-10,-84,14,50],[24.4,.4,26,-8,-86,24,150],[29,.8,26,-7.5,-84,24,178],[30.8,2,25,-9,-72,17,180],[32,4.4,23,-14.6,-36,-2,180],[33.4,7,21.6,-16,16,-11,180],[34.8,10.4,20.6,-12,62,-13,180],[36.4,11.4,20,-7,92,-15,180],[39.4,10.4,20,-4,122,-18,160],[43,9,19.4,-3,148,-20,60],[47,...HAND],[54,...HAND]]));
 // Its way round her: so far to her left from straight ahead, how high, how far from her.
 const round=curve([[0,62,15.5,9.6],[4,60,20,14],[9,34,25,18],[13,34,26,20],[14.4,60,25,25],[15.8,104,23.5,28],[17.2,146,23,29],[18.6,180,24,28],[21,178,27,24],[26,176,30,24],[30.6,178,30,25],[32.4,168,25,28],[33.8,126,23,29],[35.2,82,22.6,28],[36.6,42,23,25],[39,40,20,18],[43,58,16.5,11],[47,62,15.5,9.6],[54,62,15.5,9.6]]),out=curve([[0,0],[4,.3],[9,.8],[14,1],[37,1],[41,.4],[46,0],[54,0]]);
 const claw=t=>{const [a,y,far]=round(t),k=out(t)[0],s=Math.sin(a*rad),c=Math.cos(a*rad);return [-far*s,y,-far*c,-.1*(1-k)-s*k,-1+.78*k,-.15*(1-k)-c*k]};
 const way=trodden(root,[[5,'right',2.6,3],[9.4,'left',2.4,2],[14.4,'left',2,3],[17.4,'right',2.2,4],[20.6,'left',2.4,4],[23,'right',2.2,4],[25.4,'left',2.2,4],[28,'right',2.2,3],[33.2,'right',2,3],[36,'left',2.2,4],[40,'right',2.6,3],[45,'left',2.4,2]],1.3);
 return {ticks:54,root,tell:told(root,spine,hand,claw,way,{open:t=>.4+.55*window(t,5,9,37,41),shake:t=>.8*window(t,7,9,12,13)+.9*window(t,22,25,30,31)})}})();

// ------------------------------------------------------------------ rake
// The claw goes up and comes down far out on her left. It does not let go of the floor: it rakes
// right across before her, she has to come round with it, and from each talon's place the stone
// breaks open and runs on outwards.
const PIVOT=[0,-15],FAN=[62,31,0,-31,-62],HIT=16.4,REACH=112,RUN=8.4;
const place=yaw=>{const p=turn([PIVOT[0],0,PIVOT[1]],yaw);return [PIVOT[0]-p[0],PIVOT[1]-p[2]+13,yaw]};
const clock=curve([[0,95],[1,96]]),talks=curve([[4,62],[7,64.6],[11,69],[13.6,70.8],[15,72],[HIT,73.4],[19,74.6],[23,76.4],[26,79],[30,84],[36,90],[42,95],[52,104]]);
const swing=curve([[0,0],[4,14],[9,62],[13.6,84],[HIT,72],[17.6,56],[19.2,20],[21,-24],[22.8,-60],[24.4,-74],[28,-72],[34,-66],[52,-64]]);
// The scythe is only carried: low behind her, out of the claw's way.
const carriedAlong=held(curve([[0,...HAND],[8,8.6,22,-1,146,-24,0],[13.6,8.4,22.4,-1,142,-25,0],[HIT,9,15.4,-6,146,-14,0],[23,9,15.6,-6,152,-14,0],[29,9,18,-4,157,-18,0],[34,...HAND],[52,...HAND]]));
const raked=(()=>{
 const base=t=>t<4?passing(moved(place(swing(t)[0]),phrase.tell(100)),moved(place(swing(t)[0]),phrase.tell(62)),ramp(t,0,4)):moved(place(swing(t)[0]),phrase.tell(talks(t)[0]));
 const root=t=>base(t).root;
 const own={right:[5,4],left:[-5,-6]},way=trodden(root,[[5,'left',2.6,3],[8.6,'right',2.6,3],[14.8,'left',2.6,6],[19.4,'right',2.2,3],[21.6,'left',2.2,4],[24,'right',2.2,3],[31,'left',2.8,3],[37,'right',2.6,2]],1,own);
 const tell=t=>{const T=base(t),k=window(t,14.6,HIT,23.4,26),l=T.hands.left;
  // On the floor all the way: from her, not from the room.
  l.there=0;const p=turn([-1,0,-20],0);l.at=[l.at[0]+(-4-l.at[0])*k,l.at[1]+(14.6-l.at[1])*k,l.at[2]+(-20-l.at[2])*k];l.dir=unit(add(mul(l.dir,1-k),mul([.05,-1,-.42],k)));l.open=l.open+(.95-l.open)*k;l.hold=0;
  T.root=[...T.root];T.scythe=carriedAlong(t,T.root);T.feet=feet(way,t);return T};
 return {ticks:52,root,tell}})();

// When the claw passes each way of the fan, that furrow begins to run.
const passed=FAN.map(a=>{let t=HIT;while(t<24&&swing(t)[0]-swing(HIT)[0]+72>a+10)t+=.05;return +t.toFixed(2)});
const fan=FAN.map((a,i)=>{const d=[-Math.sin(a*rad),-Math.cos(a*rad)],from=[PIVOT[0]+d[0]*34,PIVOT[1]+13+d[1]*34],to=[PIVOT[0]+d[0]*(34+REACH),PIVOT[1]+13+d[1]*(34+REACH)];return {from,to,when:passed[i],runs:RUN,d}});

const quiet={girth:62,foot:()=>null};
export const strokes={
 dragged:{...dragged,...quiet,starts:[12.4,28.4],sprays:[[14,20.6]],
  light:lit([[12.4,0],[14,.24],[17,.46],[20.6,.4],[23,.12],[25,0],[28.4,0],[30,.26],[33,.5],[35.6,.42],[38,.12],[40,0]],[[2,0],[6,.5],[11,1],[21,.8],[25,.8],[28,1],[36,1],[40,.4],[47,.1],[56,0]],()=>0),
  hits:[{name:'low',blow:[12.6,22]},{name:'wide',blow:[28.8,36.6]}]},
 quarrel:{...quarrel,...quiet,starts:[12,30.8],
  light:lit([[12,0],[13.4,.24],[15,.46],[16.8,.36],[18.6,.1],[20,0],[30.8,0],[32,.24],[33.6,.46],[35.2,.4],[37,.14],[39,0]],[[2,0],[7,.6],[11,1],[17,1],[21,.5],[26,.8],[30,1],[36,1],[40,.4],[47,.1],[54,0]],()=>0),
  limbs:talons([[4,0],[9,.8],[13,1],[19,1],[24,.6],[29,1],[37,1],[41,.4],[46,0]],[[13.4,0],[14.8,.18],[16.4,.32],[18.4,.26],[20.4,0],[31.4,0],[32.8,.18],[34.6,.32],[36.6,.26],[38.6,0]],[13.4]),
  hits:[{name:'blade_before',blow:[12.6,17.4]},{name:'claw_behind',blow:[14.2,18.8],by:'claw'},{name:'blade_behind',blow:[31,36]},{name:'claw_before',blow:[32,36.8],by:'claw'}]},
 raked:{...raked,...quiet,starts:[],
  light:lit([[0,0],[52,0]],[[2,0],[7,.3],[40,.2],[52,0]],t=>window(t,HIT-.2,HIT+.2,HIT+1,HIT+2.4)),
  limbs:talons([[3,0],[7,.8],[12,1],[24,1],[28,.4],[36,.1],[42,0]],[[14.6,0],[15.6,.2],[17,.3],[22,.34],[24,.2],[26,0]],[14.6]),
  breaks:[crack(HIT,HIT+5,.4,fan[0].from)],foot:t=>t>HIT&&t<30?fan[0].from:null,
  furrows:fan.map(f=>slit(f.from,f.to,f.when,RUN,3.4,20)),
  stones:fan.flatMap((f,i)=>[.04,.2,.36,.52,.68,.84,1].flatMap((k,j)=>chips(4,[f.from[0]+(f.to[0]-f.from[0])*k,f.from[1]+(f.to[1]-f.from[1])*k],f.when+RUN*k-.2,1.5,2.1,i*40+j*7))),
  hits:[// Her talons bend as they get to the floor, so what cuts is another shape from then on.
   {name:'claw',blow:[14.6,15.3],by:'claw'},{name:'rake',blow:[15.5,23.6],by:'claw'},...fan.map((f,i)=>({name:'furrow_'+(i+1),blow:[f.when,f.when+RUN+1.6],by:'furrow',furrow:f}))]}};
