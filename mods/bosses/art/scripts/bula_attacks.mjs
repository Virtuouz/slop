// The clips of Bula's attacks (#231), used by bula_anims.mjs. He is a book hung with stolen things: to attack he turns a
// page. The other arms fold away one after another round the wheel, the arm with the instrument is what is left, and
// lifts it slowly. The blow is quick, its echo is held, and the arms come back in the order in which they went.
// The moment of a clip, in seconds, is when its blow falls. The attacks read it from assets/slop_bosses/clips/bula.json.
//  gaze_open, gaze, gaze_close   the arms draw apart before the eye like a curtain, and he bends to look (GazeAttack)
//  severance, severance_wait, severance_catch   1.9 s: the crescent leaves the hand; 0.4 s: it is back in it (SeveranceAttack)
//  judgment, judgment_wait, judgment_pulse, judgment_end   the sun is held up; 0.4 s of each pulse: a ring goes out (JudgmentAttack)
//  cavalcade                     1.9 s: the horses are let go, and come out of the cloud anew at the end (CavalcadeAttack)
//  vortex                        the staff held out before him, its star ever faster; 4.0 s: he brings it down (VortexAttack)
import{add,sub,mul,dot,cross,unit}from'./bula_lib.mjs';
import{late}from'./bula_attacks_late.mjs';

export function attacks({m,clip,bone,world,face,goTo,ground,R,Pm,Sc,at,ease,idle,ARMS,WHEEL,side,names}){
 const S=Math.sin,TAU=Math.PI*2,out={},starts=q=>names.filter(n=>n.startsWith(q));
 const horses=starts('horse_'),dangles=starts('dangle_'),ribbons=starts('ribbon_'),clouds=starts('cloud_'),flowers=starts('flower_');
 const spin=(v,axis,a)=>{const c=Math.cos(a),s=S(a);return add(add(mul(v,c),mul(cross(axis,v),s)),mul(axis,dot(axis,v)*(1-c)))};
 /** Turns a bone, a share w of the way, until what leads from it to a point on it (its child) goes along dir. */
 const aim=(now,n,child,dir,w=1)=>{if(w<=0)return;const o=world(now,n),P=bone(n).pivot,v=unit(sub(world(now,n,child?bone(child).pivot:add(P,[0,10,0])),o)),d=unit(dir),axis=cross(v,d),l=Math.hypot(...axis);if(l<1e-5)return;
  const a=Math.atan2(l,dot(v,d))*w,u=mul(axis,1/l),ax=k=>unit(sub(world(now,n,add(P,k)),o));face(now,n,spin(ax([1,0,0]),u,a),spin(ax([0,1,0]),u,a))};
 /** An arm by the directions of its upper arm, forearm and hand; w for each, so that the hand comes last. x is outward. */
 const arm=(now,n,[u,f,h],[wu,wf=wu,wh=wf])=>{const s=side(n),x=v=>[v[0]*s,v[1],v[2]];aim(now,'arm_'+n,'fore_'+n,x(u),wu);aim(now,'fore_'+n,'hand_'+n,x(f),wf);if(h)aim(now,'hand_'+n,null,x(h),wh)};
 // folded away: behind him, close, the hand hanging. The lowest pair holds the globe and only draws in
 const FOLD={1:[[.75,-.1,.65],[.25,.9,.35],[.1,.9,.4]],2:[[.8,-.35,.5],[.5,.75,.4],[.3,.8,.5]],3:[[.7,-.6,.4],[.6,-.1,.75],[.4,.3,.85]]};
 /**
  * Turns the page: the other arms fold away from t0 on, the nearest to the used one first, and come back from t1 on.
  * How far they go is much; those in keep are left alone.
  */
 const page=(now,t,used,t0,t1,{much=.8,keep=[],gap=.1}={})=>{const from=WHEEL.indexOf(used);for(const n of ARMS){if(n==used||keep.includes(n))continue;const d=from<0?Math.min(WHEEL.indexOf(n),7-WHEEL.indexOf(n)):Math.abs(WHEEL.indexOf(n)-from),k=q=>much*at(t,[t0+gap*d+q,0],[t0+gap*d+q+.75,1],[t1+gap*d+q,1],[t1+gap*d+q+.9,0]);
   if(n.endsWith('4')){R(now,'arm_'+n,5*k(0),0,side(n)*-4*k(0));R(now,'hand_'+n,-9*k(.2));continue}
   arm(now,n,FOLD[n.slice(-1)],[k(0),k(.1),k(.22)])}};
 /** What hangs on him follows a movement of his body, late. b: how far he leans forward, in degrees, by time. */
 const trail=(now,t,b,k=1)=>{const v=d=>(b(t-d)-b(t-d-.12))/.12*k;R(now,'cape',.10*v(.1));R(now,'veil',.22*v(.15));R(now,'ruff',.05*v(.08));for(const[i,n]of dangles.entries())R(now,n,.16*v(.2+.03*(i%5)));for(const n of['right','left'])R(now,'charm_'+n,.16*v(.22));
  for(const n of['wing_right','wing_left'])R(now,n,.07*v(.12));for(const[i,n]of flowers.entries())R(now,n,.07*v(.1+.02*(i%5)));for(const n of['right','left']){R(now,'shin_'+n,.06*v(.18));R(now,'foot_'+n,.08*v(.28))}};
 const act=(length,loop,fn,rate=20)=>clip(m,length,loop,t=>{const now=idle(0);fn(now,t);return now},rate);

 // ---- the gaze. Nothing holds the eye, so all make room for it: the arms draw apart from the middle outward
 const APART={1:[[.9,.5,.1],[.55,.95,-.15],[.7,.8,-.4]],2:[[1,.12,.05],[.95,.45,-.25],[.9,.5,-.6]],3:[[1,-.35,0],[1,.05,-.3],[.9,.2,-.7]]};
 const looking=(now,k,t,hold=1)=>{for(const n of ARMS){const d=.09*Math.min(WHEEL.indexOf(n),7-WHEEL.indexOf(n)),q=n=='left_2'?.75:1;if(n.endsWith('4')){R(now,'arm_'+n,-7*k(d+.3),0,side(n)*7*k(d+.3));continue}
    arm(now,n,APART[n.slice(-1)],[.85*q*k(.27-d),.8*q*k(.37-d),.75*q*k(.52-d)])}
   const b=k(0);R(now,'body',-9*b);Pm(now,'body',0,-3*b,-7*b);R(now,'head',-7*k(.15));Pm(now,'head',0,0,-3*k(.15));R(now,'ruff',9*k(.2));Sc(now,'ruff',1+.05*k(.25));Pm(now,'veil',0,-2*k(.3),0);R(now,'veil',14*k(.3));
   Sc(now,'eye',1+.42*k(.45));R(now,'halo',0,0,-40*k(.1));Sc(now,'halo',1+.07*k(.35));for(const n of ribbons)R(now,n,-8*k(.3));
   for(const[i,n]of['wing_right','wing_left'].entries())R(now,n,0,(i?-1:1)*18*k(.3),0);for(const n of['right','left']){R(now,'shin_'+n,-7*k(.3));R(now,'foot_'+n,-6*k(.4))}};
 out.gaze_open=act(2,'hold',(now,t)=>{// he shuts it first, as one does before looking hard
  looking(now,d=>at(t-d*.9,[.25,0],[1.45,1]),t);const shut=at(t,[0,0],[.35,1],[.85,1],[1.35,0]);Sc(now,'eye',1-.93*shut);R(now,'head',7*at(t,[0,0],[.5,1],[1.2,0]));R(now,'body',4*at(t,[0,0],[.45,1],[1.1,0]));trail(now,t,u=>-9*at(u,[.25,0],[1.45,1]))});
 out.gaze=act(3,'loop',(now,t)=>{looking(now,()=>1,t);const w=(k,p=0)=>S(TAU*(t/3*k+p))-S(TAU*p);R(now,'body',.7*w(1),0,.5*w(1,.2));Sc(now,'eye',1+.03*w(5));for(const[i,n]of ARMS.entries()){R(now,'fore_'+n,1.4*w(1,i*.13));R(now,'hand_'+n,2.4*w(1,i*.13+.15))}
  R(now,'veil',3*w(2));for(const[i,n]of dangles.entries())R(now,n,3*w(1,i*.11));R(now,'halo',0,0,.8*w(1))},12);
 out.gaze_close=act(1.7,'once',(now,t)=>{looking(now,d=>1-at(t-d*.9,[.12,0],[1.2,1]),t);Sc(now,'eye',1-.9*at(t,[0,0],[.16,1],[.4,1],[.8,0]));R(now,'head',9*at(t,[0,0],[.3,1],[1.2,0]));R(now,'body',3*at(t,[.1,0],[.6,1],[1.5,0]));trail(now,t,u=>-9+9*at(u,[.12,0],[1.2,1]))});

 // ---- the vortex. The staff goes up beside his head, is held out over the ones below, and struck down at 4.0 s
 out.vortex=act(5.8,'once',(now,t)=>{const k=(a,b,c=4.75,d=5.6)=>at(t,[a,0],[b,1],[c,1],[d,0]),strike=at(t,[3.72,0],[3.98,1],[4.6,1],[5.5,0]),back=at(t,[3.2,0],[3.7,1],[3.92,0]),n='left_2',will=at(t,[1.4,0],[3.7,1],[3.95,0]);
  page(now,t,n,.05,4.35,{keep:['right_1','left_1']});
  // the two raised hands close slowly over what he draws in, and are flung open by the burst
  for(const q of['right_1','left_1']){arm(now,q,[[.75,.45,-.35],[.1,.85,-.75],[-.45,.7,-.8]],[.9*k(.4,1.5),.85*k(.5,1.7),.8*will]);const o=at(t,[3.9,0],[4.12,1],[4.6,.85],[5.4,0]);R(now,'hand_'+q,-30*o,0,side(q)*16*o);R(now,'fore_'+q,12*o,0,side(q)*14*o)}
  const lean=u=>5*at(u,[.1,0],[1.3,1],[3.2,.4],[3.72,1.5],[3.98,-3],[4.6,-2.6],[5.6,0]);
  R(now,'body',lean(t),8*k(.1,1.3,3.7,4.0)-6*strike,-3*k(.1,1.3,3.7,4.0));Pm(now,'body',0,3*back-7*strike,-6*strike);R(now,'head',-6*will-8*strike);trail(now,t,lean);
  arm(now,n,[[.55,.35-.6*strike+.5*back,-.8],[.25,.75-1.3*strike+.4*back,-.75]],[k(.2,1.2),k(.32,1.4)]);
  // the staff itself stays upright in the hand, leans back for the blow, and comes down star first
  const h=k(.3,1.35);if(h>0){const tip=unit([.06,1,.12+.5*back-1.15*strike]);aimStaff(now,tip,h);Pm(now,'staff',0,7*h-6*strike,0)}
  const e=Math.max(0,Math.min(t,4)-.3);R(now,'staff_spiral',0,0,-(20*e+46*e*e+(t>4?390*(1-Math.exp(-(t-4)*1.6))/1.6:0)));Sc(now,'staff_spiral',1+.3*will+.35*at(t,[3.9,0],[4.02,1],[4.5,0]));
  Sc(now,'eye',1-.35*will+.3*at(t,[3.95,0],[4.05,1],[4.7,0]));R(now,'halo',0,0,-120*ease(t/5.8)*0-24*will);for(const[i,q]of ribbons.entries())R(now,q,-10*will+16*strike,0,(i-1)*5*will);
  for(const q of clouds){const P=bone(q).pivot,c=-.12*will+.14*strike;Pm(now,q,P[0]*c,0,P[2]*c)}for(const q of horses)Pm(now,q,0,-2*will+4*strike,0)},24);

 // ---- the crescent. The arm draws it far back past his shoulder, he turns with it, and lets it go flat and fast
 const crescent=(now,back,out)=>{arm(now,'right_2',[[.95-.75*out,.35-.5*out,.75*back-1.1*out],[.8-.5*out,.7-.75*out,.5*back-1.2*out],[.6-.3*out,.75-.9*out,.4*back-1.1*out]],[Math.max(back,out)])};
 const gone=(now,k)=>Sc(now,'moon',Math.max(.001,1-k));
 const watching=(now,k)=>{R(now,'head',-7*k);R(now,'body',-5*k,-9*k,2*k);Pm(now,'body',0,-2*k,-4*k)};
 out.severance=act(2.6,'hold',(now,t)=>{const back=at(t,[.25,0],[1.65,1],[1.74,1],[1.9,0]),go=at(t,[1.74,0],[1.9,1]),fall=at(t,[1.9,0],[2.5,1]);page(now,t,'right_2',.05,99,{much:.7});
  crescent(now,back,go);R(now,'body',3*back,24*back,-4*back);R(now,'head',0,-14*back);R(now,'body',-8*go*(1-fall),-14*go*(1-fall));watching(now,fall);gone(now,at(t,[1.88,0],[1.93,1]));
  R(now,'cape',0,-9*back+10*go*(1-fall));for(const q of ribbons)R(now,q,0,0,8*back-12*go*(1-fall));trail(now,t,u=>3*at(u,[.25,0],[1.65,1],[1.9,-3],[2.5,-1.7]))},24);
 out.severance_wait=act(3,'loop',(now,t)=>{page(now,9,'right_2',0,99,{much:.7});crescent(now,0,1);watching(now,1);gone(now,1);const w=(k,p=0)=>S(TAU*(t/3*k+p))-S(TAU*p);R(now,'hand_right_2',3*w(1,.2));R(now,'fore_right_2',1.5*w(1));for(const[i,n]of dangles.entries())R(now,n,2*w(1,i*.13))},12);
 // he catches it without looking hard: the arm gives with it, and carries it home
 out.severance_catch=act(2.4,'once',(now,t)=>{const back=at(t,[.4,0],[.75,.75],[1.05,.75],[2.1,0]),out1=at(t,[.36,1],[.75,0]);const u=t-1.0;page(now,u+9,'right_2',0,9,{much:.7});
  crescent(now,back,out1);watching(now,at(t,[.4,1],[1.3,0]));R(now,'body',2*back,16*back);gone(now,at(t,[.38,1],[.43,0]));trail(now,t,q=>4*at(q,[.4,0],[.75,1],[2.1,0]))},24);

 // ---- the sun. Held up over his head like a judge's sign; each ring is one short thrust of it
 const raised=(now,k,push=0)=>{arm(now,'left_3',[[.5,.95+.4*push,-.75],[.05,1,-.45-.2*push],[0,1,-.35]],[k(0),k(.12),k(.25)]);const b=k(.05);R(now,'body',4*b-6*push,-5*b);Pm(now,'body',0,3*b+4*push,0);R(now,'head',5*b-8*push);Sc(now,'sun',1+.35*b+.4*push);
  R(now,'halo',0,0,16*b+22*push);R(now,'ruff',5*push);for(const n of flowers)R(now,n,-6*push);for(const q of clouds){const P=bone(q).pivot;Pm(now,q,P[0]*.1*push,-2*push,P[2]*.1*push)}};
 out.judgment=act(1.5,'hold',(now,t)=>{page(now,t,'left_3',.05,99,{much:.75});raised(now,d=>at(t-d,[.2,0],[1.2,1]));trail(now,t,u=>4*at(u,[.2,0],[1.2,1]))});
 out.judgment_wait=act(2,'loop',(now,t)=>{page(now,9,'left_3',0,99,{much:.75});raised(now,()=>1);const w=(k,p=0)=>S(TAU*(t/2*k+p))-S(TAU*p);Sc(now,'sun',1+.04*w(2));R(now,'hand_left_3',2*w(1));for(const[i,n]of dangles.entries())R(now,n,2*w(1,i*.13))},12);
 out.judgment_pulse=act(1,'once',(now,t)=>{page(now,9,'left_3',0,99,{much:.75});const p=at(t,[0,0],[.28,-.55],[.4,1],[.55,1],[1,0]);raised(now,()=>1,p);trail(now,t,u=>-6*at(u,[0,0],[.28,-.55],[.4,1],[.55,1],[1,0]))},24);
 out.judgment_end=act(2,'once',(now,t)=>{page(now,t+9,'left_3',0,9.05,{much:.75});raised(now,d=>1-at(t-.25+d,[.15,0],[1.4,1]));trail(now,t,u=>4-4*at(u,[.2,0],[1.4,1]))});

 // ---- the horses. The lowest hands draw them in like reins, he leans back, and lets go
 out.cavalcade=act(6.2,'once',(now,t)=>{const rein=at(t,[.2,0],[1.55,1],[1.72,1],[1.9,0]),go=at(t,[1.72,0],[1.9,1],[2.7,1],[4,0]);page(now,t,null,.05,3.1,{much:.8});
  R(now,'body',9*rein-11*go,0,0);Pm(now,'body',0,4*rein-6*go,6*rein-8*go);R(now,'head',-6*rein-4*go);trail(now,t,u=>at(u,[.2,0],[1.55,9],[1.72,9],[1.9,-11],[2.7,-11],[4,0]));
  for(const n of['right','left']){R(now,'arm_'+n+'_4',-8*rein+13*go);R(now,'fore_'+n+'_4',-7*rein+12*go);R(now,'shin_'+n,8*rein-9*go);R(now,'foot_'+n,6*rein-8*go)}
  for(const[i,n]of horses.entries()){const d=.05*(i*2%5),q=at(t-d,[.35,0],[1.5,1],[1.7,1]),run=at(t-d,[1.68,0],[1.98,1]),home=at(t-d,[4.5,0],[5.7,1]);
   if(t-d<3.2){const paw=q*S(TAU*2.2*(t-d))*(t<1.7?1:0);R(now,n,24*q*(1-run)+5*paw-10*run);Pm(now,n,0,7*q*(1-run),-46*run);Sc(now,n,Math.max(.001,1-at(run,[.55,0],[1,1])))}
   else{Pm(now,n,0,-14*(1-home),6*(1-home));R(now,n,12*(1-home));Sc(now,n,Math.max(.001,at(home,[0,0],[.35,.75],[1,1])))}}
  for(const q of clouds){const P=bone(q).pivot,c=.1*rein-.1*go;Pm(now,q,P[0]*c,3*rein-3*go,-8*go)}},24);
 function aimStaff(now,tip,w){const o=world(now,'staff'),P=bone('staff').pivot,v=unit(sub(world(now,'staff',add(P,[0,10,0])),o)),axis=cross(v,tip),l=Math.hypot(...axis);if(l<1e-5)return;const a=Math.atan2(l,dot(v,tip))*w,u=mul(axis,1/l),ax=k=>unit(sub(world(now,'staff',add(P,k)),o));face(now,'staff',spin(ax([1,0,0]),u,a),spin(ax([0,1,0]),u,a))}
 Object.assign(out,late({bone,R,Pm,Sc,at,arm,page,trail,act,S,TAU,side,names,ARMS,ribbons,flowers,clouds,dangles,world,face,ground,aimStaff}));
 // when each blow falls, in seconds
 for(const[n,at]of Object.entries({gaze_open:2,severance:1.9,severance_catch:.4,judgment_pulse:.4,cavalcade:1.9,vortex:4,procession:1.6,garden:1.9,firmament:1.9,hand_raise:2,hand_sweep:1.9})){if(!out[n])throw Error('no clip '+n);out[n].moment=at}
 return out}
