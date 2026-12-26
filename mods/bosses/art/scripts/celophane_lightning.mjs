// Celophane's lightning (#184, #278). Elegance is the theme of all she does: she offers the strike, she doesn't throw it.
// The hand sinks, gathers low before her and is carried out and up in an arc, palm up, like a conductor's who invites a
// section to play. The wrist leads, the fingers unroll last, and the first opens towards the place as the lightning
// falls. The ring appears as the hand passes its lowest point, so the lift is the warning.
//  one hand, <n> being the one that lifts
//   lightning_wave_<n>, lightning_reach_<n>   out of standing down to the low point; reach gathers from farther across her
//   lightning_lift_<n>                        from there up to the strike
//   lightning_again_<n>                       from a strike round to the low point: for short pauses
//   lightning_down_<n>                        the hand floats on, turns over and sinks home
//  both hands: <n> shapes the phrase and calls every strike, the other one keeps the beat in a low eight lying on its side
//   lightning_upbeat_<n>, lightning_rise_<n>  as wave and lift, while the other hand takes up the beat
//   lightning_inward_<n>, lightning_outward_<n>   from a strike to the next, before her and out beside her in turns
//   lightning_last_<n>_out, _in               the last and widest lift, after one that ended outside or inside
//   lightning_fade_<n>                        both hands float on and sink home, slowly
//  lightning_hurt          a hit meanwhile: only her head
// No hand ever stops, so no clip may end in a pose that stands still. Each is a piece of a longer curve instead, and
// clips that meet are the same curve on both sides of the seam: place and speed go through.
// How far down to point depends on who stands where: the game turns the arm (aim_<n>) from the point made here to the
// place at the elbow, as far as aim_<n>'s height says, 1 being all of it.
import{SIZE,add,sub,mul,unit,lerp,ease,dot,frame,turn,T}from'./celophane_lib.mjs';

/** Seconds: from strike to strike, the way to the first ring, and the ways home. LightningStrikes knows them. */
export const BEAT=.8,RAISE=1.5,DOWN=2.1,FADE=3.6;
const S=(t,a,b)=>ease((t-a)/(b-a));
const bell=(t,a,b,c,d)=>S(t,a,b)*(1-S(t,c,d));
/** How fast it goes through a value, a seconds after one and b seconds before another. */
const through=(from,x,to,a,b)=>x.map((_,c)=>{const p=(x[c]-from[c])/a,q=(to[c]-x[c])/b;return(p*b+q*a)/(a+b)});
/** Goes through [time, value] by smooth curves, faster where the way is longer. A third entry 0 has it rest there, or is
 *  the speed it has there. */
export const path=ks=>{const v=ks.map((k,i)=>Array.isArray(k[2])?k[2]:!i||i==ks.length-1||k[2]===0?k[1].map(()=>0):through(ks[i-1][1],k[1],ks[i+1][1],k[0]-ks[i-1][0],ks[i+1][0]-k[0]));
 return t=>{if(t<=ks[0][0])return ks[0][1];if(t>=ks.at(-1)[0])return ks.at(-1)[1];const i=ks.findIndex(k=>k[0]>t)-1,[a,p]=ks[i],[b,q]=ks[i+1],L=b-a,u=(t-a)/L;
  return p.map((x,c)=>x*(1+2*u)*(1-u)**2+v[i][c]*L*u*(1-u)**2+q[c]*u*u*(3-2*u)+v[i+1][c]*L*u*u*(u-1))}};

// ---- the poses of an arm: where upper arm, forearm and hand point and where the palm looks, for a hand on the side s:
// out, up, back. curl: how far the fingers are closed, first: how far the first one is, spread, and how far the shoulder
// is lifted. The elbow floats: it is never the farthest out, and never straight
const POINT_AT=[.36,-.56,-.75];
const POSES={
 // breathing in, the hand sinks and hangs from the wrist
 sink:{arm:[.42,-.88,-.16],fore:[.02,-.97,-.24],hand:[-.12,-.98,.1],palm:[-.85,.1,-.5],curl:.34,first:.3,spread:.2,lift:.5},
 // the lowest point: gathered before her, the hand trailing after the wrist
 low:{arm:[.5,-.84,-.24],fore:[-.34,-.72,-.6],hand:[-.62,-.6,-.42],palm:[-.35,.72,-.6],curl:.42,first:.46,spread:.15,lift:.15},
 // the same from farther across her
 across:{arm:[.36,-.88,-.34],fore:[-.68,-.5,-.54],hand:[-.86,-.32,-.36],palm:[-.1,.85,-.5],curl:.42,first:.46,spread:.15,lift:.1},
 // on the way up: the forearm is carried out, the hand hangs back
 swing:{arm:[.74,-.6,-.32],fore:[.12,-.62,-.77],hand:[-.12,-.7,-.7],palm:[-.12,.72,-.68],curl:.5,first:.6,spread:.3,lift:.6},
 // beyond the strike, which is in round() below: the hand is open and floats on
 float:{arm:[.92,-.24,-.32],fore:[.76,-.1,-.64],hand:[.82,.06,-.57],palm:[-.2,.95,-.2],curl:.22,first:.06,spread:.8,lift:1.05},
 // and turns over at the top, the wrist first
 over:{arm:[.84,-.44,-.32],fore:[.8,-.26,-.54],hand:[.84,-.34,-.42],palm:[-.66,-.4,-.62],curl:.26,first:.16,spread:.6,lift:.7},
 // down along the same curve, the hand trailing above the wrist
 fall:{arm:[.62,-.74,-.26],fore:[.42,-.72,-.55],hand:[.46,-.42,-.78],palm:[-.3,-.86,.1],curl:.24,first:.16,spread:.4,lift:.3},
 dip2:{arm:[.7,-.6,-.38],fore:[.06,-.58,-.81],hand:[-.16,-.6,-.78],palm:[-.16,.78,-.6],curl:.48,first:.55,spread:.3,lift:.5},
 // the last one: gathered deeper, lifted wider
 deep:{arm:[.68,-.64,-.36],fore:[.02,-.64,-.77],hand:[-.22,-.66,-.72],palm:[-.2,.74,-.6],curl:.48,first:.55,spread:.25,lift:.4},
 wide:{arm:[.92,-.12,-.37],fore:[.5,-.3,-.81],hand:[.52,-.06,-.85],palm:[-.14,.98,-.12],curl:.44,first:0,spread:.6,lift:1.3},
 widest:{arm:[.95,-.04,-.31],fore:[.84,.14,-.52],hand:[.86,.32,-.4],palm:[-.36,.88,.2],curl:.14,first:.04,spread:1,lift:1.45},
 turned:{arm:[.91,-.26,-.32],fore:[.88,-.04,-.47],hand:[.92,-.14,-.36],palm:[-.6,-.45,-.66],curl:.2,first:.12,spread:.7,lift:1},
 // meanwhile the hand of the beat opens low at her side, and goes with it
 give:{arm:[.5,-.8,-.33],fore:[.2,-.46,-.86],hand:[.2,-.34,-.92],palm:[-.3,.9,-.3],curl:.32,first:.22,spread:.45,lift:.35},
 given:{arm:[.56,-.76,-.33],fore:[.36,-.4,-.84],hand:[.38,-.2,-.9],palm:[-.35,.92,-.06],curl:.24,first:.14,spread:.6,lift:.45},
 givenOver:{arm:[.54,-.78,-.31],fore:[.4,-.56,-.72],hand:[.44,-.5,-.74],palm:[-.75,-.2,-.5],curl:.26,first:.18,spread:.45,lift:.3}};
/** Where clips meet: whatever comes before or after, the arm goes through these as if between two others, so many seconds
 *  away. So all curves through them touch. */
const VIA={low:['sink',.6,'swing',.44],wide:['dip2',.38,'widest',.7]};
/**
 * The hand that calls the strikes, in a row: one round a beat, out and up to the strike, over and in, down and through the
 * low. It never turns back on its way, so it never stops. Every other round is nearer to her. At a strike the open hand is
 * offered, the first finger to the place, the others half closed. All strikes of all clips go through this curve.
 */
const round=t=>{const A0=-.8,a=A0+2*Math.PI*t/BEAT,c=Math.cos(a),y=Math.sin(a),near=(1-Math.cos(Math.PI*t/BEAT))/2,open=Math.cos(a-A0);
 return[...unit([.8+.08*c-.08*near,-.41+.11*y-.14*near,-.38]),0,0,-1,...unit([.24+.27*c-.04*near,-.26+.19*y,-.82]),0,.75,-1,
  ...unit([.2+.33*c-.05*near,-.04+.23*y,-.88]),...unit([-.24+.16*c,.95,-.12+.3*y]),.29-.27*open,.44+.06*open,.42+.06*open,.4+.06*open,.38,.42+.12*open,.75+.25*open-.2*near,0]};

/** style: how one of her further forms does it (celophane_styles.mjs). */
export function lightningClips({m,ARM,CHAINS,idle,G,set,R,mv_,sc,fingers,clip,style}){
 const POSE={...POSES,...style?.poses},ROW=style?.round?t=>style.round(round(t),(1-Math.cos(2*Math.PI*t/BEAT))/2):round;
 const SIDES=[[-1,'left'],[1,'right']],JOINTS=['arm','forearm','hand'];
 const strands=CHAINS.filter(c=>!/^drape/.test(c.bones[0])).flatMap(c=>c.bones.map((b,i)=>({b,i,hair:!c.gown,k:+b.match(/\d+/)[0]})));
 // standing is the pose idle begins with, so that the way there and back shows no seam
 const STAND={};for(const[b,ch]of Object.entries(idle))STAND[b]=Object.fromEntries(Object.entries(ch).map(([c,ks])=>[c,ks[0][1]]));
 // that pose in the same words as the others
 m.pose=structuredClone(STAND);const HOME={};
 for(const[s,n]of SIDES){const g=JOINTS.map(j=>T(G(j+'_'+n))),out=v=>[v[0]*s,v[1],v[2]];
  HOME[n]={arm:out(mul(g[0][1],-1)),fore:out(mul(g[1][1],-1)),hand:out(mul(g[2][1],-1)),palm:out(mul(g[2][2],-1)),up:[mul(g[0][2],-1),mul(g[1][2],-1)].map(out),curl:0,first:0,spread:0,lift:0,home:1}}
 m.pose=null;
 /** A pose as numbers, part by part. The palm sides of the upper parts look ahead and up, as she stands. */
 const PARTS=[q=>[...unit(q.arm),...unit(q.up?.[0]??[0,0,-1])],q=>[...unit(q.fore),...unit(q.up?.[1]??[0,.75,-1])],q=>[...unit(q.hand),...unit(q.palm)],
  q=>[q.first],q=>[q.curl],q=>[q.curl*.96],q=>[q.curl*.92],q=>[q.curl*.8],q=>[q.spread],q=>[q.lift],q=>[q.home??0]];
 const ROUND=[[0,6],[6,12],[12,18],...[18,19,20,21,22,23,24,25].map(i=>[i,i+1])].map(([a,b])=>[...Array(b-a)].map((_,i)=>a+i));
 // How much earlier than the hand each part is: a wave from the shoulder outward. The fingers unroll from the last to
 // the first, which opens with the strike
 const EARLY=[.13,.06,0,0,.05,.1,.15,.08,.05,.18,.1],LEAD=.18;
 /** An arm that goes through poses, [time, pose, 0 to rest there]: numbers by time. A pose is a name, one like those above, or a
  *  number: a moment of round(). */
 const arm=(n,ks)=>{const fs=PARTS.map((f,i)=>{const at=q=>f(q=='home'?HOME[n]:typeof q=='object'?q:POSE[q]),p=path(ks.map(([t,q,r])=>{if(typeof q=='number'){const cut=u=>ROUND[i].map(j=>ROW(u)[j]);return[t,cut(q),cut(q+.005).map((x,j)=>(x-cut(q-.005)[j])*100)]}const w=VIA[q];return[t,at(q),w?through(at(w[0]),at(q),at(w[2]),w[1],w[3]):r]}));return t=>p(t+EARLY[i])});return t=>fs.flatMap(f=>f(t))};
 const mix=(a,b,w)=>a.map((x,i)=>x+(b[i]-x)*w);
 /** Follows a until the one time and b from the other on. */
 const over=(a,b,from,to)=>t=>t<=from?a(t):t>=to?b(t):mix(a(t),b(t),S(t,from,to));
 const later=(f,by)=>t=>f(t+by);

 /** Sets an arm, as arm() tells it, with its fingers and sleeve. before: the same a moment ago, which the sleeve follows. */
 function put(now,s,n,A,before){
  const side=v=>unit([v[0]*s,v[1],v[2]]),[first,c2,c3,c4,cThumb,spread,lift,home]=A.slice(18);
  mv_(now,'shoulder_'+n,[0,2.6*lift,-1.2*lift]);R(now,'shoulder_'+n,[0,0,s*4*lift]);
  JOINTS.forEach((j,i)=>set(now,j+'_'+n,frame(side(A.slice(i*6,i*6+3)),side(A.slice(i*6+3,i*6+6)))));
  fingers(now,n,(F,i,j)=>{const thumb=F.names.length==2,c=Math.max(0,thumb?cThumb:[first,c2,c3,c4][i]),open=1-home;
   // straight, and from there closed, from the tips on as a hand at ease does
   const bend=thumb?[c*30,0,-s*c*30]:[[62,84,52][j]*c,0,0],fan=thumb?[0,0,s*8*spread]:j?[0,0,0]:[0,0,s*[7,2.5,-2.5,-8][i]*spread];
   return mul(add(sub(F.flat[j],F.rest[j]),add(bend,fan)),open)});
  // the sleeve hangs from the elbow and swings after it
  const swing=(A[1]-before[1])*1.6,out=(A[0]-before[0])*1.2,sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);
  m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],unit([s*(.3-out),-1-Math.min(0,swing),.24+.3*Math.sqrt(swing*swing+.01)-.03])));
  now['drape_'+n].r=lerp(STAND['drape_'+n]?.r??[0,0,0],now['drape_'+n].r,ease((1-home)*1.2))}

 /**
  * One clip. hands: for each side the arm, by the clip's time, or nothing for one that rests. body: how far she leans to
  * a side (-1 left, 1 right), how far she has breathed in and risen, and how low she looks. aim, light: for the hand n.
  */
 function make(len,hands,body,n0,aim,light,rate=40){
  // what answers late has to be home with the rest
  const rests=body(len).every(v=>Math.abs(v)<1e-6),late=t=>rests?Math.min(1,(len-t)/.6):1;
  return clip(m,len,'hold',t=>{const now=structuredClone(STAND),[w,up]=body(t),at=d=>body(t-d);
   // breath and chest come first, her head follows the hand softly
   mv_(now,'float',[0,3.4*up,0]);R(now,'hips',[0,-2*w,0]);R(now,'torso',[1.6*up,-4.5*at(.04)[0],-1.8*at(.08)[0]]);
   R(now,'neck',[-6*at(.1)[2],-5*at(.14)[0],-2.2*at(.14)[0]]);
   style?.body(now,d=>at(d*late(t)),{R,mv_,sc});
   for(const[s,n]of SIDES){
    if(!hands[n]){const b=at(.12)[1];mv_(now,'shoulder_'+n,[0,1.1*up,0]);R(now,'arm_'+n,[-1.6*b,0,s*2*b]);R(now,'forearm_'+n,[-2.4*at(.2)[1],0,0]);R(now,'hand_'+n,[2*at(.28)[1],0,0]);continue}
    put(now,s,n,hands[n](t),hands[n](t-.14));
    const mine=n==n0;mv_(now,'aim_'+n,[0,(mine?aim(t):0)/SIZE,0]);
    // the light sits at the tip of the first finger
    const size=mine?light(t):0;sc(now,'glow_'+n,+(size*(1+.08*Math.sin(t*41))).toFixed(2));
    if(size){m.pose=now;const tip=ARM[n].fingers[0].names[2],b=m.bones.find(q=>q.name==tip),h=m.bones.find(q=>q.name=='hand_'+n),g=m.bones.find(q=>q.name=='glow_'+n),l=ARM[n].fingers[0].tip,
      M=m.matrix(b),H=m.matrix(h),app=(X,v)=>[0,1,2].map(i=>X[i*4]*v[0]+X[i*4+1]*v[1]+X[i*4+2]*v[2]+X[i*4+3]),
      at=app(M,add(b.pivot,[0,-l-2-size*.2,0])),o=app(H,h.pivot),d=sub(at,o),Q=[0,1,2].map(i=>dot([H[i],H[4+i],H[8+i]],d));
     mv_(now,'glow_'+n,sub(add(h.pivot,Q),g.pivot))}}
   // hair, gown and rings answer last, and settle
   for(const{b,i,hair,k}of strands){const[l0,u0]=at(hair?.12+i*.07+(k%3)*.02:.08+i*.05+(k%3)*.02),l=w-l0,bob=up-u0;R(now,b,hair?[-(3.5+3.5*i)*bob,0,(5+5*i)*l]:[0,0,(1.6+1.6*i)*l])}
   ['ring1','ring2','ring3'].forEach((r,i)=>R(now,r+'_tilt',[1.4*at(.14+i*.05)[1],0,1.8*at(.18+i*.05)[0]]));
   return now},rate)}

 // ---- the light: a glint with the ring, carried up, and a flash as it strikes. t from the strike
 const LIT=12,FLASH=12,aimIn=t=>S(t,-.45,0),aimOut=t=>1-S(t,0,.45);
 const lit=t=>t<=0?6*S(t,-BEAT,-BEAT+.18)+(LIT-6)*S(t,-.5,-.1)+FLASH*S(t,-.08,0):(LIT+FLASH)*(1-S(t,0,.24));

 const C={},FROM=-RAISE-BEAT,B2=2*BEAT;
 for(const[s,n]of SIDES){const o=n=='left'?'right':'left';
  // All curves count from a strike.
  const start=[[FROM,'home'],[FROM+LEAD,'home',0]];
  const home=t=>[[t-.1,'home',0],[t,'home']];
  const ending=[[0,0],[.15,.15],[.5,'float'],[.88,'over'],[1.36,'fall'],...home(DOWN)];
  // ---- one strike by one hand
  const single=arm(n,[...start,[-1.4,'sink'],[-BEAT,'low'],[-.36,'swing'],...ending]);
  const BODY=[[FROM,[0,0,0]],[-1.72,[-.12*s,.62,.05]],[-.9,[-.3*s,.12,.75]],[-.36,[.2*s,.5,.6]],[0,[.72*s,.95,.35]],[.5,[.8*s,1.1,.12]],[1.15,[.45*s,.4,.1]],[DOWN,[0,0,0]]];
  const breath=path(BODY);
  // in her further forms the other hand answers
  const answer=style&&arm(o,[...start,...style.free,...home(DOWN)]);
  const one=(name,len,from,a,b=breath)=>C[name+'_'+n]=make(len,{[n]:later(a,from),...(answer&&{[o]:later(answer,from)})},later(b,from),n,t=>t+from<0?aimIn(t+from):aimOut(t+from),t=>lit(t+from));
  const reach=arm(n,[...start,[-1.72,'sink'],[-1.16,'across'],[-BEAT,'low'],[-.36,'swing'],...ending]);
  one('wave',RAISE,FROM,single);one('reach',RAISE,FROM,reach);one('lift',BEAT,-BEAT,single);one('down',DOWN,0,single);
  // from a strike to the next ring: it begins as going home does and ends as a wave does
  const again=arm(n,[[0,0],[.15,.15],[.3,.3],[.8,'low'],[1.24,'swing'],[1.6,0]]),sway=path([[-.4,[.2*s,.5,.6]],[0,[.72*s,.95,.35]],[.3,[.5*s,.8,.4]],[.72,[-.25*s,.15,.75]],[1.24,[.2*s,.5,.6]],[1.6,[.72*s,.95,.35]]]);
  C['again_'+n]=make(BEAT,{[n]:over(single,again,0,.15),...(answer&&{[o]:over(answer,later(answer,-B2),.05,.6)})},over(over(breath,sway,0,.4),later(breath,-B2),.3,.62),n,aimOut,lit);

  // ---- a row. The other hand's wrist draws a lying eight, up through the middle and down outside, at its lowest and
  // softest with each strike. It never stops
  const eight=t=>{const at=(d,k=1)=>{const a=Math.PI*(.75+(t+d)/BEAT);return[Math.sin(a)*k,Math.sin(2*a)*k]},[ax]=at(.13),[x,y]=at(.06),[hx,hy]=at(-.04);
   const f=unit([.04+.42*x,-.56+.18*y,-.8]),h=unit([.02+.6*hx,-.5+.34*hy,-.82]),p=[-.35*hx-.2,-.93,.2];
   const v=[...unit([.56+.07*ax,-.78,-.28+.05*ax]),0,0,-1,...f,...unit([0,.75,-1]),...h,...unit(p),.18,.3,.36,.42,.3,.35,.35+.12*x,0];return style?.eight?style.eight(v):v};
  // out of standing into it: rising late and low, while the leading hand sinks
  const rests=arm(o,[[FROM,'home'],[9,'home']]),begin=over(rests,eight,-2,-.3);
  const loop=t=>EARLY.flatMap((e,i)=>{const v=ROW(t+e);return ROUND[i].map(j=>v[j])});
  const flow=path([-B2,0,B2].flatMap(p=>[[p,[.72*s,.95,.35]],[p+.44,[.1*s,.45,.6]],[p+BEAT,[.2*s,.85,.4]],[p+BEAT+.44,[-.1*s,.4,.6]]]));
  const final=[[.7,'widest'],[1.4,'turned'],[2.3,'fall'],...home(FADE)],lastBy=(...ks)=>arm(n,[...ks.map(([t,q])=>[t-BEAT,q]),[0,'wide'],...final]);
  const last={out:lastBy([0,0],[.15,.15],[.29,.29],[.48,'deep']),in:lastBy([0,BEAT],[.15,BEAT+.15],[.29,BEAT+.29],[.48,'deep'])};
  const lastBody=path([[-1.2,[.2*s,.8,.4]],[-.45,[-.42*s,.1,.8]],[0,[.8*s,1.15,.25]],[.75,[1*s,1.6,-.15]],[1.7,[.6*s,.8,0]],[2.6,[.15*s,.15,.12]],[FADE,[0,0,0]]]);
  const gives=arm(o,[[-1.2,'dip2'],[-.42,'dip2'],[.08,'give'],[.7,'given'],[1.35,'givenOver'],[2.05,'fall'],...home(FADE)]);
  const two=(name,len,a,b,body,aim,light)=>C[name]=make(len,{[n]:a,[o]:b},body,n,aim,light);
  two('upbeat_'+n,RAISE,later(single,FROM),later(begin,FROM),later(breath,FROM),t=>aimIn(t+FROM),t=>lit(t+FROM));
  two('rise_'+n,BEAT,later(single,-BEAT),later(begin,-BEAT),later(breath,-BEAT),t=>aimIn(t-BEAT),t=>lit(t-BEAT));
  // The first strike comes by the single lift, so all that meet at an outer strike follow that curve there.
  const between=[t=>Math.min(1,aimOut(t)+aimIn(t-BEAT)),t=>Math.max(lit(t),lit(t-BEAT))];
  two('inward_'+n,BEAT,over(single,loop,0,.15),eight,over(breath,flow,0,.5),...between);
  two('outward_'+n,BEAT,later(loop,BEAT),later(eight,BEAT),over(later(flow,BEAT),later(breath,-BEAT),.2,BEAT-.1),...between);
  for(const[from,a,b,at]of[['out',single,breath,0],['in',later(loop,BEAT),later(flow,BEAT),BEAT]])
   two(`last_${n}_${from}`,BEAT,over(a,later(last[from],-BEAT),0,.15),over(later(eight,at),later(gives,-BEAT),.1,style?.62:BEAT),over(b,later(lastBody,-BEAT),0,.6),...between);
  two('fade_'+n,FADE,last.out,gives,lastBody,aimOut,lit)}
 const clips=Object.fromEntries(Object.entries(C).map(([k,v])=>['lightning_'+k,v]));
 // the other clips leave her head alone, so that this one can go on top
 clips.lightning_hurt=clip(m,.4,'once',t=>{const k=t<.08?t/.08:1-ease((t-.08)/.32);return{head:{r:[-4*k,7*k,-5*k]}}},40);
 return{clips,kit:{STAND,arm,put,strands,POSE}}}
/** Where the finger points in the clips, from the elbow, for the hand on side s. */
export const pointing=s=>unit([s*POINT_AT[0],POINT_AT[1],POINT_AT[2]]);
