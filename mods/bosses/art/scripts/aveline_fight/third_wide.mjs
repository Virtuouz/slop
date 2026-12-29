// The wide moves of her last stage. She is in the air and the scythe obeys her from afar: she sweeps
// low through them all and back across; it swings on her tether in a great bow over the whole field
// and back nearer to her; it circles her while she flies at them and tears with the claw. What comes
// after a turn is a stroke of its own, for somebody else if need be. Ticks, model units, she faces -Z.
import {curve,rad,ramp,window,add,mul,unit,cross,mix,frame,man} from './math.mjs';
import {ease} from '../aveline_anims.mjs';
import {bottom} from './third_steered.mjs';
import {figure} from './third_body.mjs';
import {loose} from './third_flight.mjs';
import {talons} from './second_moves.mjs';

const U=man.block,wrap=a=>a-360*Math.round(a/360),clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
const heading=d=>Math.atan2(-d[0],-d[1])/rad,ahead=y=>[-Math.sin(y*rad),-Math.cos(y*rad)],put=(p,y)=>[p[0],y,p[1]];
const from=(a,b)=>{const v=[b[0]-a[0],b[1]-a[1]],l=Math.hypot(...v);return l<1?[0,-1]:[v[0]/l,v[1]/l]},far=(a,b)=>Math.hypot(b[0]-a[0],b[1]-a[1]);
const on=(p,d,l)=>[p[0]+d[0]*l,p[1]+d[1]*l],near=(a,b)=>b+wrap(a-b);
const quiet=()=>0,calm={old:u=>5.7+.22*Math.sin(u*.13),shiver:quiet,settled:[-40,-30,9000,9001],turns:1};
const REST={spine:[-6,6,2, -7,5,1, -10,6,2, 18,-8,-3],haft:[12,24,-2,0,20],claw:[-13,28,-8,.5],wing:[14,1,4]};
const start=S=>[[-20,...S],[0,...S]];
const body=(S,{root,spine,haft,claw,wing,...more})=>figure({...calm,spread:quiet,flung:quiet,wind:quiet,...more,root:curve([...start(S),...root]),
 spine:curve([[0,...REST.spine],...spine]),haft:curve([[0,...REST.haft],...haft]),claw:curve([[0,...REST.claw],...claw]),wing:curve([[0,...REST.wing],...wing])});

// ------------------------------------------------------------------ low pass
/** Her line runs this far to the left of him: the middle of the blade is on her right. */
const SPIN=540,BESIDE=36,PAST=66,SPEED=19,LEAST=100;
function pass(S,P,R){
 const line=(o,p,least,side)=>{const d=from(o,p),q=[p[0]+d[1]*side,p[1]-d[0]*side];return {d,q,B:on(q,d,-Math.max(least,far(o,p)-30))}};
 const o=[S[0],S[2]],A=line(o,P,LEAST-4,BESIDE),B=A.B,h=near(heading(A.d),S[3]),g=9.2,e=on(A.q,A.d,PAST),e1=g+far(B,e)/SPEED,meets=g+far(B,A.q)/SPEED;
 // Up out of it, over on her back in the air, and down across her own swath.
 const o2=on(e,A.d,30),C=line(o2,R,LEAST,8),turnTo=h+((w=>w<0?w+360:w)(wrap(heading(C.d)-h))),g2=e1+7.3,b2=C.B,end=on(C.q,C.d,46),e2=g2+far(b2,end)/SPEED,meets2=g2+far(b2,C.q)/SPEED,out=e2+4.5;
 const low=1,lower=-5,after=on(end,C.d,40);
 const flat=(x,z,s)=>[-46,6*s,x, -15,5*s,2, -12,-12*s,z, 60,4*s,-3];
 return {out,ticks:out+12,turns:Math.round(e1+1),
  scene:body(S,{root:[[5,...put(mix(o,B,.6),S[1]+8),h-8],[7.4,...put(B,40),h-16],[g,...put(on(B,A.d,3),30),h-8],[g+2.6,...put(on(B,A.d,34),low+3),h],[meets,...put(A.q,low),h],[e1-1,...put(on(e,A.d,-14),low+3),h+4],
    [e1+1.6,...put(on(e,A.d,22),20),h+30],[e1+4.4,...put(o2,42),(h+turnTo)/2+8],[g2,...put(b2,46),turnTo-14],[g2+2.4,...put(on(b2,C.d,31),20),turnTo+70],[meets2,...put(C.q,lower),turnTo+SPIN*.6],[e2,...put(end,low+7),turnTo+SPIN-10],
    [e2+5,...put(after,28),turnTo+SPIN+25],[out+7,...put(on(after,C.d,8),24),turnTo+SPIN+40],[out+12,...put(on(after,C.d,8),24),turnTo+SPIN+45]],
   spine:[[3.4,4,-10,4, 6,-14,3, 8,-18,3, -8,30,-4],[7.4,14,-18,8, 10,-20,6, 12,-26,6, -26,54,-6],[g+1,-26,4,8, -10,4,4, -8,-8,4, 38,6,-4],[meets-1.5,...flat(8,6,1)],[meets+.8,-44,14,-4, -15,10,-4, -12,10,-6, 60,-20,4],[e1,-40,16,-12, -14,12,-8, -12,14,-8, 54,-24,6],
    [e1+3,-4,-10,-26, 0,-12,-10, 2,-18,-10, 6,34,10],[g2-.6,10,-20,10, 8,-20,6, 10,-26,6, -18,50,-6],[g2+1.2,-28,4,8, -10,4,4, -8,-8,4, 40,6,-4],[meets2-1.5,...flat(8,6,1)],[meets2+.8,-46,14,-4, -15,10,-4, -12,10,-6, 62,-20,4],[e2,-36,14,-10, -12,10,-6, -10,12,-6, 48,-20,4],[e2+5,-4,-6,-10, -2,-8,-4, 0,-12,-4, 6,20,4],[out+8,...REST.spine]],
   haft:[[3.4,16,30,6,-30,60],[7.4,17,36,10,-46,82],[g+1,17,30,2,-18,94],[g+3,16,26,-10,-6,98],[meets,16,25,-15,4,98],[e1,16,26,-12,14,96],[e1+3.4,16,34,4,-14,82],[g2-.6,17,36,10,-46,86],[g2+1.4,17,29,0,-14,96],[meets2-1,16,25,-14,2,99],[e2,16,26,-12,14,96],[e2+5,15,30,2,0,66],[out+8,...REST.haft]],
   claw:[[3.4,-14,36,-12,.8],[7.4,-10,44,-20,1],[g+1.5,-18,28,-20,1],[meets,-26,22,-10,1],[e1,-24,24,0,1],[e1+4,-12,44,-14,.8],[g2,-10,44,-20,1],[meets2,-26,22,-10,1],[e2,-22,26,0,1],[out+8,...REST.claw]],
   wing:[[5,40,6,0],[7.4,-24,-10,4],[g+2,50,14,-4],[meets,20,24,-6],[e1,-10,20,0],[e1+3,52,6,0],[g2-.6,-24,-8,4],[g2+2,50,14,-4],[meets2,20,24,-6],[e2,-10,16,0],[e2+4,48,8,0],[out+8,...REST.wing]],
   wind:u=>Math.max(window(u,3,6,g-1,g),window(u,e1+3,e1+5,g2-1,g2)),flung:u=>Math.max(window(u,g,g+2.5,e1,e1+3),window(u,g2,g2+2.5,e2,e2+5)),
   aim:{way:u=>{const q=u<e1-1?P:R;return [q[0],16,q[1]]},weight:u=>.8*Math.max(window(u,1.5,3.8,g,g+2),window(u,e1+1,e1+3.5,g2,g2+2))*.6}}),
  girth:62,starts:[g,g2],
  light:u=>({tail:curve([[g-1,0],[g+1.5,.3],[meets,.62],[e1,.5],[e1+3,.12],[g2-1,.04],[g2+1.5,.34],[meets2,.66],[e2,.5],[e2+4,.1],[e2+6,0]])(u)[0],heat:curve([[2,.1],[5,.7],[g-1,1],[e1,1],[e1+2.5,.6],[g2-1,1],[e2,1],[e2+6,.2]])(u)[0],pull:.4*window(u,4,6,g,g+2)}),
  hits:[['pass',g+.5,e1+1],['cross',g2+1.5,e2+1]]}}

// ------------------------------------------------------------------ pendulum
const WIDE=132,GAP=8*U;
function pendulum(S,F,R2){
 const o=[S[0],S[2]],C=on(F,from(o,F),-GAP),h=near(heading(from(C,F)),S[3]),R1=GAP-28,bow=[[12,25.5],[32.5,44]],out=51;
 // How far round: from her right over the front to her left, and home.
 const swing=u=>u<bow[1][0]-1?-WIDE+2*WIDE*pace(u,...bow[0]):WIDE-(2*WIDE+4)*pace(u,...bow[1]);
 function pace(u,a,b){const k=clamp((u-a)/(b-a),0,1);return .55*ease(k)+.45*k}
 const reach=curve([[6,20],[10,R1*.8],[13,R1],[25,R1],[28,R1*.8+R2*.2],[32,R2],[43,R2],[47,R2*.5]]);
 const free=(u,corners)=>{
  const s=swing(u),y=h+s,d=ahead(y),r=reach(u)[0],up=Math.abs(s)/WIDE,second=ramp(u,27,31),slope=mix([22+14*up**9],[26+10*up**9],second)[0]*rad*(1-2*up**9);
  // The point goes ahead of the shaft in the way it swings; at the end of the bow it turns over.
  const over=Math.PI*ramp(u,25.4,31.6),l=[d[1],-d[0]],top=[d[0]*Math.cos(slope),-Math.sin(slope),d[1]*Math.cos(slope)],side=[l[0],0,l[1]],lift=cross(side,top);
  const blade=add(mul(side,Math.cos(over)),mul(lift,Math.sin(over))),q=frame(top,mul(blade,-1)),floor=(u<28?5:10)+62*up**9+10*second*(1-second)*4,j=1.2*window(u,24,26,29,32);
  const p=on(C,d,r);return [p[0]+j*Math.sin(u*8),bottom([0,0,0,...q],corners,floor)+j*Math.cos(u*7),p[1],...q]};
 const lean=u=>swing(u)/WIDE,k=u=>window(u,10,13,42,47);
 const root=curve([[0,...S],[5,...put(mix(o,C,.35),S[1]+8),mix([S[3]],[h],.5)[0]],[9,...put(mix(o,C,.85),44),h-14],[12,...put(C,46),h-24],[18,...put(C,40),h],[26,...put(C,48),h+30],[32,...put(C,46),h+26],[38,...put(C,36),h],[44,...put(C,40),h-30],[49,...put(C,28),h-16],[out+12,...put(C,24),h-4]]);
 const f=body(S,{root:[],spine:[[4,4,14,-6, 6,14,-4, 8,20,-6, -8,-30,6],[8.4,8,28,-8, 8,22,-6, 10,30,-8, -14,-60,8],[10.4,-14,-22,8, -10,-16,6, -12,-22,8, 24,40,-6],[12.5,8,-24,10, 6,-18,8, 6,-24,8, 14,50,-6],[18.5,14,0,0, 8,0,0, 8,0,0, 4,0,0],[25,8,22,-12, 6,16,-8, 6,22,-10, 14,-40,8],
    [28.5,16,34,-10, 10,22,-6, 12,30,-8, 2,-64,8],[32,-10,26,-14, -8,18,-8, -10,24,-8, 26,-46,8],[38,12,0,2, 8,0,2, 8,0,2, 6,0,-2],[44,4,-24,12, 4,-18,8, 4,-24,8, 10,44,-6],[48,-6,-10,4, -4,-10,3, -6,-14,4, 14,24,-4],[out+8,...REST.spine]],
   haft:[[4,4,32,-18,-20,-50],[8.4,-2,40,-14,-60,-70],[10.2,15,36,-10,30,80],[13,18,38,-4,40,70],[26,12,44,-10,40,40],[29,14,40,4,50,60],[33,16,36,-8,50,70],[44,18,32,0,30,86],[49,17,28,-2,10,84],[out+8,...REST.haft]],
   claw:[[4,-16,34,2,.6],[8.4,-20,30,8,.8],[10.6,-2,40,-20,1],[13,4,40,-18,.7],[18.5,-14,38,-24,.6],[25,-28,38,-6,.7],[28.5,-26,44,6,.05],[32,-18,36,-20,.1],[38,-12,36,-24,.4],[44,2,40,-20,.8],[49,-10,34,-14,.8],[out+8,...REST.claw]],
   wing:[[5,46,8,0],[9,-24,-8,4],[12,50,10,-4],[18,20,4,0],[25,44,8,0],[29,-18,-8,4],[34,46,10,0],[42,16,4,0],[49,40,6,0],[out+8,...REST.wing]],
   spread:u=>window(u,8.8,9.6,48,49.4),flung:u=>Math.max(window(u,9,11,13,17),window(u,31,33,36,40)),wind:u=>window(u,4,7,8,9.5)+.8*window(u,26,28,31,33),shiver:(u,n)=>.7*window(u,25.5,27,30.5,32)*(Math.sin(u*9.7+n)+.6*Math.sin(u*15.1+n*2)),
   aim:{way:u=>{const p=on(C,ahead(h+swing(u)),reach(u)[0]+40);return [p[0],16,p[1]]},weight:u=>.62*window(u,11,14,45,48)}});
 // She hangs against its pull, as on a rope.
 const figure=u=>{const [d,p]=f(u),r=root(u),w=k(u),v=ahead(h+swing(u));return [d,[r[0]-v[0]*9*w,r[1],r[2]-v[1]*9*w,r[3]]]};
 return {out,ticks:out+12,scene:figure,gone:[9,49.4],fly:loose(free,[9,11.6],[45.5,49.4]),girth:u=>u<9?50:Math.max(46,reach(u)[0]+40),starts:[11.6,32],
  light:u=>({tail:curve([[8.6,0],[10,.25],[13,.4],[18.5,.8],[24,.6],[27,.12],[31.5,.05],[34,.45],[38,.8],[43,.6],[47,.2],[50,0]])(u)[0],heat:curve([[2,.1],[6,.7],[9,1],[24,1],[27,.6],[31,1],[44,1],[50,.2]])(u)[0],pull:Math.max(.55*window(u,9,11,24,26),window(u,26,28,42,46))}),
  hits:[['far_bow',11.8,26],['near_bow',32,45]]}}

// ------------------------------------------------------------------ halo
function halo(S,P,Q){
 const o=[S[0],S[2]],d1=from(o,P),c0=on(o,d1,-14),stop=30,c1=on(P,d1,-stop),h=near(heading(d1),S[3]),d2=from(c1,Q),c2=on(Q,d2,-stop),h2=near(heading(d2),h);
 const goes=[13.5,22.5],again=[28,36.5],out=47;
 const spin=u=>{const k=u-7;return k<0?0:k<8?k*k/16*(360/8.6):(4+k-8)*(360/8.6)},last=spin(44.5);
 // It comes into her hand on her right.
 const at_=u=>h+(h2-h)*ramp(u,24,42)-90+spin(u)-last;
 const reach=curve([[7,6],[12,5],[17,15],[38,15],[43,6]]);
 const root=curve([[0,...S],[5,...put(on(o,d1,-6),S[1]+4),h],[10,...put(c0,20),h-10],[goes[0],...put(on(c0,d1,4),8),h],[(goes[0]+goes[1])/2,...put(mix(c0,c1,.5),1),h+6],[goes[1],...put(c1,0),h+16],[25,...put(on(c1,d1,-10),6),h+8],[again[0],...put(on(c1,d2,-12),9),h2-12],[(again[0]+again[1])/2,...put(mix(c1,c2,.48),1),h2+4],[again[1],...put(c2,0),h2+16],[40,...put(on(c2,d2,-10),8),h2+8],[44.5,...put(on(c2,d2,-34),24),h2],[out+6,...put(on(c2,d2,-52),26),h2],[out+12,...put(on(c2,d2,-54),24),h2]]);
 const free=(u,corners)=>{
  const [x,y,z]=root(u),a=at_(u),d=ahead(a),l=[d[1],-d[0]],tip=(14*window(u,12,16,38,42)*Math.cos((a-h)*rad)+8*Math.sin(a*rad*2)*.3)*rad,top=[d[0]*Math.cos(tip),-Math.sin(tip),d[1]*Math.cos(tip)],q=frame(top,[-l[0],0,-l[1]]),r=reach(u)[0];
  const high=curve([[7,y+30],[11,y+30],[16,15],[38,15],[43,y+28]])(u)[0];
  return [x+d[0]*r,Math.max(high,bottom([0,0,0,...q],corners,2)),z+d[1]*r,...q]};
 const tear=(t,s)=>[[t-7,-16,-14,4, -8,-16,3, -8,-24,4, 28,44,-4],[t-2.6,-24,-22,4, -10,-20,3, -8,-30,4, 36,60,-4],[t,-34,20,-4, -16,14,-4, -16,22,-6, 60,-44,6],[t+2.4,-16,26,-6, -10,18,-6, -10,26,-8, 34,-56,8]];
 const flies=body(S,{root:[],
   spine:[[4,6,-14,6, 8,-14,4, 10,-20,4, -12,38,-4],[7,-6,24,-4, -4,18,-4, -4,24,-4, 8,-50,4],[10,10,0,0, 8,0,0, 10,0,0, -16,0,0],...tear(goes[1]),...tear(again[1]),[44.5,2,-8,-4, 2,-8,-3, 0,-12,-4, 6,20,4],[out+8,...REST.spine]],
   haft:[[4,17,34,6,-50,70],[6.4,16,40,-4,0,90],[8,8,44,-14,40,60],[12,16,40,2,30,60],[22,17,32,8,30,50],[38,16,32,4,30,60],[42.5,18,34,-2,10,86],[44.5,17,32,0,0,90],[47,16,29,4,-30,80],[out+8,...REST.haft]],
   claw:[[4,-14,36,-8,.6],[8,-20,42,-4,1],[11,-16,50,-6,1],...[goes[1],again[1]].flatMap(t=>[[t-6,-22,44,4,.8],[t-2.4,-26,46,6,1],[t-.2,-8,18,-32,.9],[t+1.6,8,14,-22,.6]]),[41,-16,34,-10,.8],[out+8,...REST.claw]],
   wing:[[5,40,6,0],[8,-20,-8,4],[12,40,10,0],[17,14,26,-6],[22,-26,6,0],[26,46,8,0],[31,14,26,-6],[36,-26,6,0],[40,48,8,0],[out+8,...REST.wing]],
   spread:u=>window(u,6.6,7.4,43,44.5),wind:u=>window(u,3,5,6,8),flung:u=>Math.max(window(u,7,9,10,13),window(u,14,17,22,25),window(u,28,31,36,40)),
   aim:{way:u=>{const p=u<24?P:Q;return [p[0],20,p[1]]},weight:u=>.55*Math.max(window(u,9,12,15,17),window(u,25,27.5,29,31))}});
 return {out,ticks:out+12,turns:24,scene:u=>[flies(u)[0],root(u)],gone:[7,44.5],fly:loose(free,[7,9.6],[40.5,44.5]),girth:58,starts:[8],
  light:u=>({tail:curve([[6.6,0],[9,.2],[14,.4],[18,.66],[37,.66],[42,.4],[45,.1],[47,0]])(u)[0],heat:curve([[2,.1],[6,.8],[9,1],[41,1],[47,.2]])(u)[0],pull:.55*window(u,8,11,39,43)}),
  hits:[['ring',12,40],['claw',goes[1]-2,goes[1]+1],['claw_again',again[1]-2,again[1]+1]]}}

/** Where she hovers between two moves. */
const HIGH=[0,24,0,0];
const quietly={foot:()=>null,tell:()=>({hands:{right:{grip:0},left:{}}})};
const named=(m,names,more={})=>({...quietly,...m,hits:m.hits.filter(([n])=>names[n]).map(([n,...blow])=>({name:n,blow,...names[n]})),...more});
const HE=[0,-8*U],swept=pass(HIGH,HE,HE),P=[0,-5.5*U],Q=[0,-8.1*U],circled=halo(HIGH,P,Q);
// Her body flies along with the blade, and whoever is in its way is hit as well.
const own=(name,blow)=>({name,blow,by:'body'});
export const TURNS={pass:swept.turns,halo:circled.turns};
const claws=t=>talons([[t-10,0],[t-6,.8],[t-3,1],[t+1.6,1],[t+5,0]],[[t-2.4,0],[t-1.2,.18],[t,.32],[t+1.6,.26],[t+4,0]],[t-2.4]);
const [first,again]=circled.hits.slice(1).map(h=>h[2]-1);
export const strokes={
 pass:(m=>({...m,hits:[...m.hits,own('body',m.hits[0].blow)]}))(named(swept,{pass:{}},{at:HE})),
 cross:(m=>({...m,hits:[...m.hits,own('body',m.hits[0].blow)]}))(named(swept,{cross:{}},{at:HE})),
 pendulum:named(pendulum(HIGH,HE,66),{far_bow:{},near_bow:{}},{at:HE}),
 bows:named(pendulum(HIGH,HE,38),{far_bow:{},near_bow:{}},{at:HE}),
 halo:named({...circled,hits:[['ring',12,circled.turns],circled.hits[1]]},{ring:{},claw:{by:'claw'}},{limbs:claws(first),at:P}),
 halo_again:named({...circled,hits:[['ring',circled.turns,40],circled.hits[2]]},{ring:{},claw_again:{by:'claw'}},{limbs:claws(again),at:Q})};
