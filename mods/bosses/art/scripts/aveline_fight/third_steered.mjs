// Four ways to steer the scythe without a hand on it. Each comes at the player from another
// side: from above, from behind, around her, and across from both sides.
// Ticks count from the release, positions are model units (16 to a block). She faces -Z,
// the player stands ten blocks away at (0,0,-160) unless told otherwise.
import {curve,rad,ramp,window,add,mul,dot,unit,cross,mix,frame,slerp} from './math.mjs';
import {figure} from './third_body.mjs';

const shift=(rows,by)=>rows.map(([t,...r])=>[t+by,...r]);
/** Turns made so far, from turns a tick. `whole` stretches it to end on full ones. */
export function wound(rows,end,whole){
 const rate=curve(rows),sum=[0];
 for(let i=0;i<end*24;i++)sum.push(sum[i]+rate((i+.5)/24)[0]/24);
 const k=whole?Math.max(1,Math.round(sum.at(-1)))/sum.at(-1):1;
 return u=>{
  const f=Math.max(0,Math.min(end,u))*24,i=Math.min(sum.length-2,Math.floor(f));
  return (sum[i]+(sum[i+1]-sum[i])*(f-i))*k}}
/** From the hand to the free path and back. The hand's own swing goes on a little. */
const between=(hand,free,out,back,end)=>u=>{
 const w=ramp(u,0,out)*(1-ramp(u,back,end)),f=free(u);
 if(w>=1)return f;
 const h=hand(u);
 return [...mix(h.slice(0,3),f.slice(0,3),w),...slerp(h.slice(3),f.slice(3),w)]};
/** Raises or lowers it so that its lowest corner is where told. */
export function bottom(pose,corners,y){
 const [a,b,c,d]=pose.slice(3),Y=[2*(a*b+c*d),1-2*(a*a+c*c),2*(b*c-a*d)];
 return y-Math.min(...corners.map(p=>dot(p,Y)))}

// Her catch, the same movement as after the throw: it shoves her back and turns her.
const caughtSpine=[[-6,-2,-10,-5, 0,-14,-4, 2,-18,-6, 0,28,8],[-2,-6,4,0, -6,2,0, -9,6,0, 14,-8,0],
 [0,-4,8,2, -4,8,2, -4,12,3, 8,-16,-3],[1.4,6,-14,-6, 6,-13,-5, 8,-13,-6, -8,18,8],
 [4,3,-26,-6, 2,-16,-4, 0,-17,-5, 4,42,8],[9,-6,-10,0, -5,-4,0, -8,-3,0, 14,16,-2],
 [15,-8,8,6, -10,7,4, -14,8,5, 24,-11,-10]];
const caughtRoot=[[-6,-13,22,-25,-6],[-2,-12,21,-27,2],[0,-12,22,-24,0],[2,-16,23,-7,-26],[5,-19,20,-2,-34],[10,-17,18,-3,-22],[15,-16,19,-2,-19]];
const caughtHaft=[[-4,11,33,-14,8,8],[0,10,35,-17,-16,8],[1.2,13,33,-10,74,14],[3,16,30,0,172,18],[6,15,25,2,236,20],[10,13,24,1,252,20],[15,12,23,-1,250,20]];
const caughtClaw=[[-2,-14,33,-10,.6],[0,-13,32,-14,.8],[3,-18,37,2,.9],[9,-14,28,-6,.4],[15,-13,22,-2,.1]];
const caughtWing=[[-6,15,-6,2],[0,12,0,0],[2,46,8,8],[7,20,4,6],[15,19,1,10]];

const still=()=>0;
const tremble=on=>(u,k)=>on(u)*(Math.sin(u*9.7+k)+.6*Math.sin(u*15.1+k*2));
function common(lead,caught,rest){
 return {settled:[-lead,-lead+4,caught+10,caught+15],shiver:still,
  old:u=>u<caught/2?5.45+.5*(u+lead)/27:8.33+.5*Math.max(0,Math.min(1,(u-caught+1)/16)),
  spread:u=>window(u,-.1,.8,caught-1.5,caught),
  flung:u=>window(u,-1.5,1,3,8)+window(u,caught,caught+1.6,caught+3,caught+8),
  wind:u=>window(u,-lead+3,-5,-3,0),...rest}}
const up=[0,1,0];

// ------------------------------------------------------------------ from above
// She throws it up over the player. It hangs there head down and starts to turn about
// its shaft, follows, stops following, and falls like a drill.
function fall(){
 const lead=14,caught=32;
 const root=curve([[-14,-22,22,-21,-14],[-9,-22,14,-14,-26],[-4,-21,15,-10,-34],[-1.5,-18,18,-14,-12],[0,-14,28,-18,2],
  [2,-12,30,-22,6],[6,-12,27,-24,2],[12.4,-12,30,-22,0],[14,-13,17,-30,4],[16,-13,15,-32,4],[22,-13,18,-30,2],...shift(caughtRoot,32)]);
 const place=curve([[0,6,96,-52],[3,3,124,-108],[6,0,122,-160],[9,0,117,-160],[12.2,0,121,-160],[12.9,0,122,-160],
  [13,0,0,-160],[23.5,0,0,-160],[25.2,1,22,-146],[27.2,5,54,-104],[29.5,10,62,-62],[32,12,58,-46]]);
 // It falls faster and faster until the floor stops it.
 const drop=u=>u<12.9||u>20?0:122*(1-Math.min(1,(u-12.9)/2.4)**1.6);
 const tip=curve([[0,.06],[5.5,.5],[24.5,.5],[31,1]]);
 const spin=wound([[0,0],[4,.01],[7,.04],[10,.09],[13,.24],[14,.38],[14.9,.38],[15.5,.12],[16.4,.02],[18,0],[22,0],[32,0]],32,true);
 return {lead,caught,girth:24,
  figure:figure(common(lead,caught,{root,
   spine:curve([[-14,-3,8,-8, -4,3,-3, -6,6,-2, 8,8,4],[-9,-10,-10,-4, -10,-12,-3, -12,-20,-6, 26,32,5],[-4,-14,-16,-4, -14,-16,-5, -16,-26,-9, 38,46,6],
    [-1.4,2,4,2, 2,-2,-2, 6,-8,-4, 14,18,2],[0,10,14,4, 12,8,3, 14,8,2, 10,-14,-2],[3,8,8,2, 9,6,3, 12,8,2, 14,-12,-2],[12.6,6,5,0, 8,4,1, 10,5,1, 12,-8,0],
    [14.4,-16,4,0, -14,6,2, -20,8,3, 20,-12,-3],[22,-8,4,0, -8,4,1, -12,6,2, 18,-9,-2],...shift(caughtSpine,32)]),
   haft:curve([[-14,13,29,-4,-14,24],[-9,16,27,6,-100,24],[-4,16,26,9,-150,18],[-2.4,16,27,8,-142,16],[-1,15,34,-6,-60,8],[0,11,47,-12,14,2],[1.5,8,50,-10,40,0],
    [6,14,34,-6,70,8],[13,15,34,-6,60,8],[15,12,27,-4,50,8],[26,11,31,-12,14,8],...shift(caughtHaft,32)]),
   claw:curve([[-14,-13,46,-3,.4],[-9,-17,30,-14,.9],[-3,-18,26,-12,1],[0,-16,44,-10,.8],...shift(caughtClaw,32)]),
   wing:curve([[-14,-5,2,0],[-4,-26,-10,4],[0,48,8,-4],[4,16,4,0],[12.4,34,8,0],[14.6,-20,0,0],[18,14,2,0],...shift(caughtWing,32)]),
   shiver:tremble(u=>window(u,14.8,15.3,17,20)),
   aim:{way:u=>place(u).map((v,i)=>i===1?v+(u>13&&u<25?25:0):v),weight:u=>window(u,.5,3.5,26,30),
    stir:u=>{const a=2*Math.PI*(spin(u)+.02*u),k=window(u,3.5,7,13,14)*(1-.6*ramp(u,9,13));return [Math.sin(a)*k,Math.cos(a)*k]}}})),
  fly:(hand,corners)=>{
   const free=u=>{
    // Head over first, then round the shaft.
    const a=2*Math.PI*tip(u)[0],s=2*Math.PI*spin(u);
    const turn=([x,y,z])=>[x*Math.cos(s)+z*Math.sin(s),y,z*Math.cos(s)-x*Math.sin(s)];
    const top=turn([0,Math.cos(a),-Math.sin(a)]),back=turn([0,Math.sin(a),Math.cos(a)]);
    const w=window(u,3,6,24,28);
    let at=add(place(u),mul(back,-9*w));
    if(u>12.9&&u<20)at[1]=drop(u)-9*w*back[1];
    const q=frame(top,back);
    // Deeper and deeper into the floor.
    const y=bottom([...at,...q],corners,-1-2.2*ramp(u,15,20)),k=u>13?1-ramp(u,27,29):0;
    at[1]+=k*Math.max(0,y-at[1]);
    const j=.35*window(u,8,12,13,13.5);
    // Stuck, the shaft swings like a struck tuning fork. Its foot stays where it is.
    const h=u>14.95&&u<24?.1*Math.min(1,(u-14.95)/.3)*Math.exp(-(u-14.95)*.4):0;
    const sway=[h*Math.sin(u*5.6),0,.6*h*Math.sin(u*4.7+1)];
    const lean=v=>unit(add(v,add(mul(sway,v[1]),[0,-dot(sway,v),0])));
    return [...add(at,[j*Math.sin(u*8.3)+sway[0]*28,0,j*Math.cos(u*7.1)+sway[2]*28]),...(h?frame(lean(top),lean(back)):q)]};
   return between(hand,free,2.6,27,caught)},
  light:u=>({tail:curve([[-2,0],[0,.2],[2.5,.35],[6,.12],[10,.34],[13,.7],[14.8,2.2],[15.3,1],[16,.5],[17.4,.3],[18.2,0],[24.3,0],[25.2,.3],[27,.6],[29.5,.5],[32,.4],[36,.25]])(u)[0],
   heat:curve([[-9,0],[-5,.75],[-3,.6],[0,1],[5,.55],[9,.75],[13,1],[19,1],[22.4,.6],[25,1],[32,1],[35,.7],[41,0]])(u)[0],
   open:u<13?0:2.4-1.95*ramp(u,14.3,15)+.33*ramp(u,20,24),fray:window(u,14.2,15.1,19,21),bite:window(u,14.8,15,16.4,18.6),pull:window(u,23,23.8,25.5,28),unwind:.5*ramp(u,25,28)}),
  mark:u=>window(u,4,8,15,16.6),
  spear:true,burst:true,struck:14.95,
  // The impact blows the light away.
  life:u=>u<14||u>24?0:7-4.6*ramp(u,14,15.4),
  passes:[14.8],}}

// ------------------------------------------------------------------ from behind
// It flies over the player and bites into the floor behind them. The strands from her claw
// go taut through where they stand. Then she rips it home.
const axes=n=>{const e=unit(add(up,mul(n,-n[1])));return [e,cross(e,n)]};
function hook(){
 const lead=14,caught=25;
 const place=curve([[0,6,84,-46],[2,6,122,-92],[4,8,116,-152],[6,9,64,-212],[7,10,0,-232],[16.6,10,0,-236],[17.4,10,0,-228],[18.4,10,0,-190],[19.4,10,0,-146],[20.4,10,0,-104],
  [21.4,9,0,-72],[22.6,9,34,-54],[25,10,62,-46]]);
 const over=curve([[0,.03],[2,.4],[5,1.1],[7,1.5],[16.6,1.53],[18,1.49],[20.8,1.52],[22.2,1.7],[25,2]]);
 const bank=curve([[0,0],[5,-6],[7,-14],[16.8,-16],[18.4,-40],[21,-38],[24,0]]);
 return {lead,caught,girth:32,
  figure:figure(common(lead,caught,{
   root:curve([[-14,-22,22,-21,-14],[-9,-22,25,-13,-22],[-3.4,-21,26,-8,-26],[0,-16,22,-26,6],[2,-13,17,-34,14],[7,-12,16,-38,6],[8.6,-13,19,-28,-4],[11.4,-15,21,-23,-14],[13.4,-13,18,-31,-2],[16,-11,14,-41,12],
    [17.2,-12,22,-26,-6],[18.6,-14,25,-12,-24],[21,-15,25,-10,-20],...shift(caughtRoot.slice(2),25)]),
   spine:curve([[-14,-3,8,-8, -4,3,-3, -6,6,-2, 8,8,4],[-9,6,-14,-3, 8,-14,-3, 10,-18,-5, -10,40,5],[-3.4,9,-20,-2, 12,-20,-4, 15,-28,-8, -20,54,6],[0,-10,20,5, -12,14,4, -10,14,4, 30,-36,-4],
    [2,-18,20,5, -18,16,5, -22,22,7, 48,-46,-6],[7,-16,14,3, -16,10,4, -22,18,6, 42,-30,-6],[8.6,-4,2,-2, -2,-4,-3, -4,-6,-4, 14,4,3],[11.4,2,-14,-6, 4,-14,-5, 6,-18,-7, -4,40,7],[13.4,-6,2,-1, -6,0,0, -8,2,1, 18,-2,0],[15.8,-20,18,5, -18,14,5, -24,24,8, 46,-44,-8],
    [17.2,2,-6,-4, 6,-10,-4, 10,-16,-6, 0,24,6],[18.8,10,-22,-7, 12,-18,-6, 16,-26,-8, -14,50,8],[21.5,2,-6,-2, 2,-6,-2, 2,-8,-2, 8,12,2],...shift(caughtSpine.slice(2),25)]),
   haft:curve([[-14,13,29,-4,-14,24],[-9,14,38,6,-60,14],[-3.4,14,42,10,-104,8],[-1.4,13,46,2,-60,4],[0,9,46,-12,12,2],[1.5,4,34,-19,80,-6],[4,6,27,-16,90,-4],[15,8,28,-14,70,2],[18,14,34,-4,30,8],[22,11,34,-14,8,8],...shift(caughtHaft.slice(1),25)]),
   claw:curve([[-14,-13,46,-3,.4],[-8,-10,39,-17,.8],[-2,-8,38,-21,1],[1,-17,32,4,.9],[5,-13,36,-20,.95],[7,-12,34,-21,1],[8.6,-14,34,-16,.1],[11.4,-20,37,-4,.05],[13.4,-14,32,-17,.3],[15.8,-8,31,-24,0],[17,-17,36,-8,0],[18.6,-22,38,6,0],[21,-17,35,-6,.6],...shift(caughtClaw.slice(1),25)]),
   wing:curve([[-14,-5,2,0],[-4,-24,-10,4],[1,44,10,-4],[6,22,4,0],[8.6,-8,-4,2],[11.4,-20,-8,4],[15.8,36,8,0],[17.4,-26,-6,2],[20,20,2,2],...shift(caughtWing.slice(1),25)]),
   shiver:tremble(u=>.6*window(u,9,13,16.4,17)),
   aim:{way:u=>add(place(u),[0,u>6&&u<22?22:0,0]),weight:u=>.85*window(u,1,3,6.6,8.2)}})),
  fly:(hand,corners)=>{
   const free=u=>{
    const l=bank(u)[0]*rad,a=2*Math.PI*over(u)[0],n=[Math.cos(l),Math.sin(l),0],[e,g]=axes(n);
    const top=add(mul(e,Math.cos(a)),mul(g,Math.sin(a))),q=frame(top,cross(n,top));
    const at=place(u),k=window(u,5.4,7,20.8,22.4);
    const y=bottom([...at,...q],corners,-2.6);
    at[1]+=(Math.max(at[1],y)-at[1])*ramp(u,3,6)*(1-ramp(u,22,24));
    if(k>=1)at[1]=y;
    const j=1.3*window(u,6.9,7.1,7.6,9.5)+.8*window(u,12,15.5,16.6,17);
    return [...add(at,[j*Math.sin(u*9.1),0,.7*j*Math.cos(u*8)]),...q]};
   return between(hand,free,2.4,22.4,caught)},
  light:u=>({tail:curve([[-2,0],[0,.25],[3,.45],[6,.5],[7.6,.25],[9.5,0],[16.6,0],[17.2,.4],[19,.85],[21.5,.95],[25,.8],[29,.2]])(u)[0],
   heat:curve([[-9,0],[-5,.75],[-3,.6],[0,1],[7,1],[9.5,.45],[13,.5],[16,1],[25,1],[28,.7],[34,0]])(u)[0],
   bite:Math.max(window(u,6.8,7,7.8,8.6),window(u,16.8,17.2,20.8,21.8)),pull:window(u,7.6,9.4,18.5,21),unwind:.25*ramp(u,21,24)}),
  drag:u=>u>12,starts:[16.8],
  passes:[19.1],}}

// ------------------------------------------------------------------ around her
// A hammer thrower: she turns with it, leans against its pull and lets it farther out
// with every round. It runs low, so one can jump it, or stay close to her, or get away.
function ring(){
 const lead=16,caught=31,turns=3,start=40,end=60;
 // Degrees round her: 0 at her right, 90 in front.
 const pace=wound([[0,.075],[4,.1],[25,.1],[31,.085]],caught,false),sum=pace(caught);
 const round=u=>u<0?start+u*27:start+(360*turns+end-start)*pace(u)/sum+(u>caught?(u-caught)*26*(1-.5*Math.min(1,(u-caught)/8)):0);
 const far=curve([[0,30],[4,39],[11,46],[16,53],[21,60],[25,60],[29,40],[31,32]]);
 const high=curve([[0,34],[3,17],[5,8],[24,8],[28,24],[31,38]]);
 const facing=u=>{
  // From her drawn-back stance into the turn, and out of it after the catch.
  const free=round(Math.min(u,caught)+.8)-90,after=360*turns-19;
  const rows=curve([[-16,-14],[-10,-44],[-4,-62],[0,-34],[2,-10]])(u)[0];
  return rows+(free-rows)*ramp(u,-1,3)+(after-free)*ramp(u,caught-1,caught+9)};
 const lean=u=>window(u,0,4,26,32);
 const root=u=>{
  const a=round(u+.4)*rad,k=lean(u);
  const [x,y,z]=curve([[-16,-22,22,-21],[-8,-20,20,-14],[0,-14,24,-14],[4,-6,27,-10],[16,-5,31,-9],[25,-6,28,-10],[31,-12,23,-12],[34,-16,21,-6],[46,-16,19,-2]])(u);
  return [x-Math.cos(a)*7*k,y+1.5*Math.sin(a*2)*k,z+Math.sin(a)*7*k,facing(u)]};
 return {lead,caught,girth:80,
  figure:figure(common(lead,caught,{root,turns,
   spine:curve([[-16,-3,8,-8, -4,3,-3, -6,6,-2, 8,8,4],[-9,-6,-16,-6, -6,-18,-4, -6,-26,-6, 14,50,6],[-4,-8,-22,-8, -8,-22,-5, -8,-32,-8, 20,64,8],[-1,-4,4,2, -2,-4,-2, 0,-12,-4, 8,24,3],[1.5,8,14,8, 6,12,5, 6,16,6, -18,-18,-6],
    [5,14,6,10, 10,8,6, 8,12,6, -58,-10,-6],[16,17,5,11, 12,8,7, 9,13,7, -64,-8,-6],[25,14,6,9, 10,8,5, 8,12,5, -58,-10,-5],[29,2,-4,2, 0,-4,0, 0,-6,0, 0,8,0],
    [31,-6,-8,-2, -4,-8,-2, -4,-8,-3, 10,16,3],[34,-9,-16,-5, -6,-12,-4, -8,-14,-5, 18,30,6],[41,-6,-4,0, -5,-2,0, -8,-1,0, 16,6,-2],[46,-8,8,6, -10,7,4, -14,8,5, 24,-11,-10]]),
   haft:curve([[-16,13,29,-4,-14,24],[-10,18,29,2,-30,70],[-4,17,27,8,-52,84],[-1.6,18,27,2,-20,86],[0,16,27,-9,36,86],[1.4,9,29,-17,84,86],[4,17,30,4,60,60],[16,19,33,7,60,60],[26,18,30,-2,50,70],[29.6,14,29,-14,60,84],[31,11,28,-17,80,86],
    [32.4,5,27,-16,118,84],[35,12,26,-10,150,60],[39,14,25,-2,214,30],[46,12,23,-1,250,20]]),
   claw:curve([[-16,-13,46,-3,.4],[-9,-4,34,-19,.8],[-3,6,32,-19,1],[1,-8,33,-20,.8],[4,-6,33,-22,.35],[11,-5,34,-22,.2],[25,-6,33,-22,.2],[29,-8,34,-20,.9],[31,-2,30,-19,.6],[35,-18,33,-4,.9],[41,-14,28,-6,.4],[46,-13,22,-2,.1]]),
   wing:curve([[-16,-5,2,0],[-4,-22,-10,4],[2,34,12,-4],[8,50,14,-4],[24,52,14,-4],[31,14,0,0],[34,40,8,8],[40,20,4,6],[46,19,1,10]]),
   flung:u=>window(u,-1,3,27,34)*1.1})),
  fly:(hand,corners)=>{
   const free=u=>{
    const a=round(u)*rad,e=[Math.cos(a),0,-Math.sin(a)],g=[-Math.sin(a),0,-Math.cos(a)];
    // It dips a little here and there, like a coin that is coming to rest.
    const dip=3.2*rad*Math.sin(a-u*.09)*window(u,3,6,24,28);
    const top=unit(add(e,[0,Math.sin(dip),0])),back=mul(g,-1),r=far(u)[0],c=root(u);
    const k=lean(u);
    const p=add(mul(e,r),[c[0]*(1-k),high(u)[0]+r*Math.sin(dip),c[2]*(1-k)-9*k]);
    const q=frame(top,back),y=bottom([...p,...q],corners,1.5);
    return [p[0],Math.max(p[1],y),p[2],...q]};
   return between(hand,free,3.4,26.5,caught)},
  light:u=>({tail:curve([[-2.5,0],[0,.2],[4,.42],[12,.62],[24,.7],[28,.62],[31,.45],[35,.2]])(u)[0],
   heat:curve([[-10,0],[-6,.75],[-3,.6],[0,1],[31,1],[34,.7],[40,0]])(u)[0],
   bite:0,pull:.75*window(u,1.5,4,26,29),unwind:.3*ramp(u,27,31)}),
  stands:80,passes:[11.4,20.9],}}

// ------------------------------------------------------------------ from both sides
// As if somebody unseen stood before the player: two wide cuts that cross, a breath between.
/** The planes of the two cuts, for whoever wants to cut like this elsewhere. */
export function shearing(by=[0,0,0]){
 const mid=curve([[0,8,34,-34],[4,10,50,-76],[8,6,56,-112],[10,4,56,-118],[13,0,55,-122],[16,-2,58,-118],[19.6,-2,57,-118],[23,0,55,-122],[26,4,50,-96],[29,9,46,-60],[32,11,44,-40]]);
 // Degrees from the player to her left.
 const swing=curve([[0,-50],[5,-112],[9.4,-132],[10,-132],[13.3,104],[15.4,126],[19.4,136],[20,136],[23.3,-100],[25,-118],[29,-70],[32,-20]]);
 const slope=curve([[0,0],[8,23],[13.6,23],[19,-23],[23.6,-23],[30,0]]);
 // How far each plane falls towards the player, who so sees the face of the cut.
 const fall=curve([[0,0],[7,45],[24,45],[30,0]]);
 const arm=u=>{
  const a=swing(u)[0]*rad,t=slope(u)[0]*rad,p=fall(u)[0]*rad;
  const side=[-Math.cos(t),-Math.sin(t),0],ahead=unit(add(mul([0,0,-1],Math.cos(p)),mul(cross(side,[0,0,-1]),Math.sin(p))));
  return [add(mul(ahead,Math.cos(a)),mul(side,Math.sin(a))),add(mul(side,Math.cos(a)),mul(ahead,-Math.sin(a)))]};
 return {mid:u=>add(mid(u),by),plane:arm,arm:u=>arm(u)[0],normal:u=>cross(...arm(u))}}
function shears(){
 const {mid,plane:arm}=shearing();
 const flip=u=>ramp(u,14.4,19)-ramp(u,25,30);
 const out=curve([[0,30],[6,38],[25,38],[32,28]]);
 const lead=14,caught=32;
 const way=u=>add(mid(u),mul(arm(u)[0],44));
 return {lead,caught,girth:68,
  figure:figure(common(lead,caught,{
   root:curve([[-14,-22,22,-21,-14],[-8,-21,23,-14,-30],[-3,-20,22,-11,-38],[0,-15,21,-24,-4],[3,-12,20,-27,2],[9.2,-10,24,-20,-16],[11.4,-14,19,-33,8],[14,-16,18,-31,20],[18.8,-17,24,-19,20],[21.4,-11,19,-33,-10],[24,-9,19,-30,-20],...shift(caughtRoot.slice(1),32)]),
   spine:curve([[-14,-3,8,-8, -4,3,-3, -6,6,-2, 8,8,4],[-8,0,-14,-5, 2,-16,-4, 2,-22,-6, 0,44,6],[-3,-2,-20,-6, 0,-22,-5, 2,-30,-8, 2,60,8],[0,-10,10,3, -10,8,3, -10,10,4, 24,-22,-4],
    [9,4,-10,-5, 4,-10,-4, 6,-14,-6, -4,30,6],[11.4,-14,8,4, -12,10,4, -16,14,6, 30,-20,-6],[14,-10,18,6, -8,16,5, -12,22,8, 22,-34,-8],[19,4,14,5, 4,12,4, 6,18,7, -4,-34,-8],[21.4,-14,-6,-4, -12,-8,-4, -16,-12,-6, 30,16,6],[24.4,-8,-16,-5, -8,-14,-4, -10,-18,-6, 20,34,6],...shift(caughtSpine.slice(1),32)]),
   haft:curve([[-14,13,29,-4,-14,24],[-8,18,34,2,-34,56],[-3,18,34,8,-58,66],[-1.4,18,33,2,-26,66],[0,14,32,-11,40,64],[1.5,7,30,-18,86,60],[5,14,31,-6,60,50],[13,15,29,2,50,50],[20,14,30,-4,50,50],[27,11,32,-13,16,16],...shift(caughtHaft.slice(1),32)]),
   claw:curve([[-14,-13,46,-3,.4],[-8,-8,38,-18,.8],[-2,-4,36,-20,1],[1,-15,33,-8,.9],[9,2,42,-18,.9],[10.4,-12,36,-22,.3],[13,-26,30,-6,.2],[19,-27,42,-4,.95],[20.4,-14,36,-21,.3],[23,2,28,-18,.2],[26,-12,34,-18,.8],...shift(caughtClaw,32)]),
   wing:curve([[-14,-5,2,0],[-3,-22,-10,4],[1,40,10,-4],[5,18,4,0],[9.4,-16,-8,2],[12,40,10,-4],[16,18,2,0],[19.4,-16,8,2],[22,40,-8,4],...shift(caughtWing,32)]),
   shiver:tremble(u=>.5*window(u,7,9,9.8,10.2)+.5*window(u,17.6,19,19.8,20.2)),
   aim:{way,weight:u=>.9*window(u,2,5,25,29)}})),
  fly:(hand,corners)=>{
   const free=u=>{
    const f=Math.PI*flip(u),[e,g]=arm(u);
    // The edge rolls over between the cuts, so that it always goes first.
    const blade=add(mul(g,Math.cos(f)),mul(cross(e,g),Math.sin(f)));
    const at=add(mid(u),mul(e,out(u)[0])),q=frame(e,mul(blade,-1));
    const y=bottom([...at,...q],corners,1);
    const j=.5*window(u,7,9,9.8,10.2)+.5*window(u,17.6,19,19.8,20.2);
    return [at[0]+j*Math.sin(u*9),Math.max(at[1],y)+j*Math.cos(u*8),at[2],...q]};
   return between(hand,free,4,26,caught)},
  light:u=>({tail:curve([[-2,0],[0,.2],[4,.2],[7,0],[9.8,0],[10.4,.4],[11.6,.5],[14,.46],[17.4,0],[19.8,0],[20.4,.4],[21.6,.5],[24,.46],[27,.34],[32,.5],[36,.2]])(u)[0],
   heat:curve([[-9,0],[-5,.75],[-3,.6],[0,1],[4,.6],[7,.65],[9.6,1],[14,1],[16.6,.6],[19.6,1],[32,1],[35,.7],[41,0]])(u)[0],
   bite:0,pull:Math.max(.7*window(u,7.8,8.8,10,11.4),.7*window(u,18,19,20,21.4),window(u,24,25,27,30)),unwind:.3*ramp(u,25,30)}),
  starts:[9.8,19.8],passes:[11.6,21.6],}}

export const steered={fall:fall(),hook:hook(),ring:ring(),shears:shears()};
for(const [name,m] of Object.entries(steered)){m.name=name;m.ticks=m.lead+m.caught+15}
