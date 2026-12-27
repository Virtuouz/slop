// Charnel Titan. The hands are its feet. The hips pry the weight up,
// then the shoulder, then the fist. The other four dead are dragged last.
import {SPAN} from './zombie_centipede.mjs';
import {rig,straight,supports,sides,point,sub,add} from './zombie_rig.mjs';
import {clips,stride,chains,burden,sin,cos,rise,pulse,ring} from './zombie_motion.mjs';

function heave(c,lag) {
 const {name,t,a,walk,free,breathe}=c;
 const beat=(start,top,end)=>pulse(t-lag,start,top,end);
 if(walk)return (4.5+free)*sin(2*a-6*lag)-2;
 switch(name){
  case 'cleave': case 'unburdened_cleave':
   return -6*beat(0,.2,.53)+18*beat(.18,.84,1.05)-13*beat(.86,1.05,2.09);
  case 'raise_dead':
   return -9*beat(0,.43,1.2)+19*beat(.52,1.78,1.94)-12*beat(1.78,1.98,2.64);
  case 'chain_drag':
   return -6*beat(0,.3,.83)+12*beat(.29,1.19,1.44)-9*beat(1.23,1.47,2.28);
  case 'grasping_dead':return 7*beat(0,.39,.74)-12*beat(.39,1.15,1.45)+15*beat(1.21,1.47,2.18);
  case 'enrage':return 12*beat(0,.36,.55)+9*beat(.51,.69,.8)+18*beat(.75,1.02,1.68);
  case 'stone_falls':return -6*beat(0,.32,.68)+17*beat(.31,.98,1.27)-9*beat(1.02,1.27,1.78);
  case 'stone_lift':return -7*beat(0,.36,.78)+14*beat(.4,1.09,1.4);
  case 'hurt':return 13*beat(0,.32,.79)-6*beat(.38,.75,1.09);
  case 'death':return 11*beat(0,.62,1.23)-8*beat(.7,1.18,1.65)+4*beat(1.13,1.58,2.14)-19*rise(t-lag,1.68,2.16);
  default:return (3.7+free)*breathe(lag*4*sin(a/2)**2);
 }
}

function titanArm(r,c,n,s){
 const {name,t,walk}=c;
 const arm='arm_'+n,fore='forearm_'+n,palm='palm_'+n;
 const [y,z]=walk?stride(c,0,s):[0,0];
 const press=(start,top,end)=>pulse(t,start,top,end);
 let up=0,spread=0,reach=0,recover=0;
 if(name=='cleave'&&s>0||name=='unburdened_cleave'){
  up=press(s>0?.27:.46,.93,1.1);
  spread=press(.16,.69,1.1);
  reach=rise(t,.9,1.1)-rise(t,1.46+s*.055,2.07+s*.055);
  recover=press(1.36+s*.055,1.73+s*.055,2.13+s*.055);
 }else if(name=='raise_dead'){
  up=press(.55-s*.23,1.81,2);
  spread=press(.22,1.46,1.98);
  reach=rise(t,1.79,2)-rise(t,2.25,2.64);
  recover=press(2.16,2.44,2.73);
 }else if(name=='chain_drag'&&s<0){
  up=.84*press(.22,1.14,1.51)+.29*press(1.16,1.5,2.33)+.18*press(1.5,1.94,2.36);
  spread=press(.17,.99,1.58);
 }else if(name=='grasping_dead'){
  up=.21*press(.08,.42,.78)+.59*press(1.17+s*.04,1.51,2.26);
  reach=rise(t,.32,.61)-rise(t,1.32,1.58);
  recover=.68*press(.28,.55,.79);
  spread=.56*press(1.21,1.67,2.19);
 }else if(name=='enrage'){
  up=(s>0?.69*press(.09,.4,.55):.77*press(.25,.66,.8))
    +(.58+s*.08)*press(.76+s*.07,1.09,1.74);
  spread=press(.8,1.24,1.73);
 }else if(name=='stone_lift'){
  up=(s>0?.42:0)*press(.36,1.08,1.48);
  spread=press(.24,.96,1.37);
 }else if(name=='death'){
  up=(s>0?.5:.22)*press(.09,.7,1.21)+.14*press(1.22,1.6,2.18);
  reach=rise(t,s>0?.83:1.54,s>0?1.23:2.18);
 }
 const fold=c.dead?rise(t,1.86,2.94):0;
 const target=[s*(22+.28*y+reach*(c.dead?11:1)+3*fold),3.45+y+8*recover,-27+z-18*reach];
 r.reach(arm,fore,r.pivot(palm),target,[s*1.25,.6-1.6*fold,.84]);
 const pose=r.m.pose;
 // Release the planted hand continuously, even at full extension.
 const f=rise(up,0,.27);
 const offset=sub(target,point(r.matrix(fore),r.pivot(palm)));
 r.shift(arm,offset.map(d=>d*(1-f)));
 // Above the shoulder the hand describes a wide arc about the elbow.
 const turn=(b,to)=>pose[b].r=add(pose[b].r,sub(to,pose[b].r),f);
 const fan=name=='unburdened_cleave'?36:name=='enrage'?55:name=='raise_dead'?22:13;
 turn(arm,[-28*up,-s*7*spread,-s*(14*up+9*spread)]);
 turn(fore,[124*up,s*3,-s*fan*up]);
 r.world(palm,(name=='grasping_dead'?87:28)*up,s*26*spread*f);
 // The shroud and fingers follow the elbow. Leave the palm flat at contact.
 const low=Math.min(r.bottom(fore),r.bottom(palm));
 r.shift(arm,[0,Math.max(0,.32+Math.min(7,up*13)-low),0]);
}

function titanPose(r,c){
 const {t,a,walk,name,free,dead,echo,fade,breathe}=c;
 const P=r.m.pose={};
 const hip=heave(c,0),chest=heave(c,.062);
 let turn=walk?sin(a)*11:0,roll=walk?cos(a)*8:0;
 if(name=='cleave')turn=-16*pulse(t,0,.84,1.1)+11*pulse(t,.9,1.19,2.2);
 if(name=='unburdened_cleave')turn=11*pulse(t,.05,.63,1.13);
 if(name=='raise_dead')roll=10*pulse(t,.26,1.13,1.96);
 if(name=='grasping_dead')turn=-8*pulse(t,.4,1.18,1.62);
 if(name=='stone_lift')turn=14*pulse(t,.21,.91,1.48);
 if(name=='enrage')roll=9*(pulse(t,.2,.55,.8)-pulse(t,.55,.8,1.23));
 if(name=='chain_drag')turn=22*pulse(t,0,1.18,1.5)-19*pulse(t,1.18,1.53,2.39);
 if(name=='hurt')roll=13*pulse(t,0,.3,.91)-3*pulse(t,.4,.81,1.2);
 if(dead)roll=9*pulse(t,.34,1.19,1.83)-14*rise(t,1.67,2.24)-9*rise(t,2.36,3.27);
 const sink=dead?rise(t,1.63,2.24):0;
 const slump=dead?rise(t,2.21,3.32):0;
 const catchArm=dead?ring(t,1.18,.52)+ring(t,2.22,.56):0;
 const sway=sin(a)*fade;
 // Let the chin trail the load. Change sides only after the shoulder passes.
 const drag=(breathe(.72)+sin(.72)*fade)*sin(a/2)**2;
 const roar=name=='enrage'?pulse(t,.76,1.05,1.68):0;
 P.body={p:[.22*turn+(walk?3.6:2.5)*sway,.26*hip-3*sink-3*slump-2.1*echo()+catchArm,.34*hip-3*sink],
  r:[.18*hip,-.21*turn,.24*roll]};
 P.torso={r:[chest-4*free+echo(.055)*3+catchArm*3,turn+3*sway,roll-.29*turn+2.9*sway]};
 P.head={p:[0,4.7*slump,1.7*slump],r:[-.65*heave(c,.095)+12*roar+5*drag+15*sink+16*slump+5*free-5*echo(.13)+catchArm*6,
  -turn*.76+11*sway+32*slump-6*drag,8*free+5*breathe(0)+sink*24+16*slump-.68*roll]};
 const low=Math.min(r.bottom('body'),r.bottom('torso'),r.bottom('head'));
 if(low<.6)P.body.p[1]+=.6-low;
 for(const [n,s] of sides){
  P['leg_'+n]={r:[0,8*sway+s*19*sink,0],p:[0,0,hip*.15-6*sink]};
  P['shin_'+n]={r:[0,9*breathe(.6)+s*16*sink,0]};
  const leg='leg_'+n,shin='shin_'+n;
  P[leg].p[1]=.32-Math.min(r.bottom(leg),r.bottom(shin));
  titanArm(r,c,n,s);
 }
 for(let i=1;i<=4;i++){
  const b='dead_'+i,lag=i*.1,w=breathe(i*1.3),j=echo(.045*i)+.078*heave(c,lag*.4)*sin(a/2);
  P[b]={r:[-2*j,7*w,5*w+5*j],p:[0,0,i>2?3.6*sin(a-lag)*fade:0]};
  P[b].p[1]=.35-r.bottom(b);
  P[b+'_head']={r:[10*w+11*j-21*slump,16*breathe(i)+9*j,7*w+13*slump]};
  if(i<4)P['drag_'+i]={r:[-chest*.74+9*j,6*w,0]};
 }
 burden(r,c);
 chains(r,c);
 return P;
}
export function animateTitan(m){
 const r=rig(m);
 return clips(m,false,c=>titanPose(r,c));
}

// Grave of Nations. The dead take up the effort from the tail forward.
// A second, shorter wave returns from the blow and opens the legs.
function effort(c,t){
 const beat=(a,b,d)=>pulse(t,a,b,d);
 switch(c.name){
  case 'cleave':return -.36*beat(0,.27,.58)+beat(.24,.92,1.1)-beat(.92,1.1,2.18);
  case 'unburdened_cleave':return -.52*beat(0,.32,.64)+.68*beat(.3,.9,1.1)-.89*beat(.9,1.1,2.19);
  case 'raise_dead':return -.53*beat(0,.49,1.15)+.8*beat(.47,1.27,1.81)+1.12*beat(1.26,1.8,2)-beat(1.8,2,2.74);
  case 'grasping_dead':return .42*beat(0,.32,.8)-.94*beat(.35,1.09,1.51)+beat(1.22,1.51,2.3);
  case 'chain_drag':return -.38*beat(0,.37,.85)+.87*beat(.37,1.23,1.49)-.49*beat(1.22,1.51,2.4);
  case 'enrage':return -.32*beat(0,.24,.4)+.5*beat(.14,.39,.55)+.61*beat(.5,.68,.8)+1.1*beat(.72,1,1.8);
  case 'stone_falls':return -.35*beat(0,.41,.79)+1.08*beat(.44,.99,1.25)-.58*beat(1.04,1.25,1.79);
  case 'stone_lift':return -.71*beat(0,.48,1.12)+.85*beat(.57,1.13,1.5);
  case 'hurt':return .61*beat(0,.31,.74)-.32*beat(.35,.72,1.2);
  case 'spawn':return -1+rise(t,.51,1.66)+.74*beat(1.01,1.68,2.5);
  case 'death':return .88*beat(.04,.73,1.36)-.4*beat(.71,1.44,1.94)+.63*beat(1.31,1.98,2.46)-rise(t,2.07,2.64);
  default:return 0;
 }
}

// Time of the first crest at the tail, seconds between backs, rise, fall,
// height in model pixels. Enrage runs the other way, from the throat.
const surges={
 cleave:[.22,.071,.22,.28,15],
 unburdened_cleave:[.24,.066,.22,.24,13],
 chain_drag:[.36,.09,.36,.38,15],
 raise_dead:[.86,.096,.62,.27,16],
 grasping_dead:[.66,.084,.34,.24,13],
 enrage:[.38,.069,.18,.18,13],
 stone_falls:[.23,.079,.23,.3,17],
 stone_lift:[.29,.086,.29,.35,14]
};

function crest(name,i){
 const [start,delay]=surges[name];
 return start+(name=='enrage'?i-4:11-i)*delay;
}

function surge(c,i){
 const {name,t,hit,L,a}=c;
 if(c.walk){
  const phase=a+i*.63-1.15;
  return [.7+2.7*sin(phase)+.9*sin(phase*2),0];
 }
 const [,,up,down,height]=surges[name];
 const peak=crest(name,i);
 const lift=pulse(t,Math.max(0,peak-up),peak,peak+down);
 const press=pulse(t,Math.max(0,peak-up-.24),Math.max(.04,peak-up),peak);
 const recoil=hit+.16+Math.max(0,i-4)*(L-hit-.39)/7;
 // Lifting ends at the mark. Let the legs settle as the stone seats.
 const settle=1.15+.026*(i-4);
 const bounce=c.lift?.52*pulse(t,settle-.11,settle,L):
  pulse(t,recoil-.16,recoil,Math.min(L,recoil+.32));
 // Each pair sets down closer to the throat and waits for the
 // return wave to release it. Only move it lengthwise while airborne.
 const pull=name=='chain_drag'?-(i-3)*2.1*
  (rise(t,peak-.2,peak+.17)-rise(t,recoil-.1,recoil+.14)):0;
 return [height*(lift+.53*bounce)-2*press,pull];
}

// Meet at the midpoint between successive crests. The trail still owns
// the path bones. Tilt the flesh from one moving joint to the next.
function arch(r,c){
 if(!surges[c.name]&&!c.walk)return;
 const backs=[];
 for(let i=3;i<=12;i++)backs[i]=surge(c,i);
 for(let i=4;i<=11;i++){
  const h='husk_'+i,[y,z]=backs[i];
  const pitch=Math.atan2(backs[i-1][0]-backs[i+1][0],2*SPAN);
  const sway=c.breathe(-i*.61)*(.135+.052*c.free);
  r.m.pose[h]={p:[sway*3,y+SPAN/2*sin(pitch)+5.5*sway,z],
   r:[pitch*180/Math.PI+8*sway,sway*6,14*sway+(.5-i%2)*y]};
  r.m.pose[h].p[1]+=Math.max(0,.6-r.bottom(h));
 }
 return backs;
}

// Carry the front three segments on the first moving back.
function spine(r,c,wave,backs){
 let at=r.pivot('seg_4');
 if(backs)at=add(at,[0,(backs[3][0]+backs[4][0])/2,backs[4][1]]);
 for(let i=3;i>=1;i--){
  const n='seg_'+i,joint=r.pivot(n),d=sub(joint,r.pivot('seg_'+(i+1)));
  const w=wave(i);
  const collapse=c.dead?rise(c.t,2.12,2.79):c.born?1-rise(c.t,.28,1.46):0;
  // The back lifts the next vertebra before the neck unfolds.
  let bend=0;
  if(c.walk)bend=4*sin(c.a+i*.63-1.15);
  else if(surges[c.name]){
   const reverse=c.name=='enrage';
   const beat=crest(c.name,4)+(reverse?-1:1)*.06*(4-i);
   const phase=c.t-beat;
   const coil=reverse?pulse(phase,.04,.2,.31):pulse(phase,-.24,-.1,0);
   bend=(i==3?17:24)*(.45*pulse(phase,-.06,.05,.18)-coil);
  }
  const a=bend+w*(w<0?(i==1?26:32):10)-c.free*3-collapse*[0,27,23,2][i];
  const angle=a*Math.PI/180;
  at=add(at,[0,cos(angle)*d[1]-sin(angle)*d[2],sin(angle)*d[1]+cos(angle)*d[2]]);
  r.m.pose[n]={p:sub(at,joint),r:[a,0,0]};
 }
}

function crawl(r,c,foot,backs){
 const {up,name,tip,rest,s,i}=foot;
 const [y,z]=c.walk?stride(c,i,s,up):[0,0];
 const at=i*.036+.035*(s+1);
 const kick=c.dead?ring(c.t,2.48+at,.46):c.born?ring(c.t,.28+(11-i)*.09,.84):c.echo(at);
 const [height,pull]=backs?.[i]??[0,0];
 const push=backs&&!c.walk?Math.max(0,height):0;
 // Fold the knee high on the way up, extend it to meet the ground.
 const gather=rise(push,0,10);
 const tuck=(r.pivot(up)[2]-rest[2])*.32*gather;
 const target=[rest[0]-s*2*gather,.4+y+push+2.6*gather+(backs?0:(c.dead?5:8)*Math.max(0,kick)),
  rest[2]+z+pull+tuck];
 r.reach(up,name,tip,target,[s*1.1,1,rest[2]>r.pivot(up)[2]?-.45:.45]);
 // Roll onto the low edge of the hand, keeping its contact point planted.
 const end=point(r.matrix(name),tip);
 r.shift(up,[target[0]-end[0],target[1]-r.bottom(name),target[2]-end[2]]);
}

function gravePose(r,feet,c){
 const {name,t,a,L,walk,born,dead,free,breathe,echo,fade}=c;
 const P=r.m.pose={};
 const edge=rise(t,0,.25)*(1-rise(t,L-.38,L));
 const cleave=name.endsWith('cleave');
 const converge=cleave?pulse(t,.79,1.03,1.36):0;
 const wave=i=>{
  const pass=i*.042*edge*(name=='hurt'?-1:1)*(1-converge);
  const w=effort(c,t+pass);
  return w+.24*echo(i*.035)+(.135+.052*free)*breathe(-i*.61)
    +(walk?.24*sin(a*2+i*.85):0);
 };
 const backs=arch(r,c);
 if(!backs)for(let i=4;i<=11;i++){
  const h='husk_'+i,w=wave(i),fall=dead?rise(t,.34+(11-i)*.21,1.08+(11-i)*.21):
   born?1-rise(t,(11-i)*.11,.69+(11-i)*.11):0;
  const tilt=(i%2?1:-1)*fall;
  P[h]={p:[3*w+tilt*4,5.5*w-fall*7,0],r:[8*w,6*w,14*w+tilt*26]};
  P[h].p[1]+=Math.max(0,.6-r.bottom(h));
 }
 spine(r,c,wave,backs);
 const w=wave(0),coil=name=='chain_drag'?pulse(t,0,1.18,1.5)-pulse(t,1.22,1.52,2.4):0;
 const roll=dead?rise(t,2.12,2.79):born?1-rise(t,.28,1.46):0;
 const wilt=dead?rise(t,2.61,3.36):0;
 const flinch=name=='hurt'?pulse(t,0,.33,.91):0;
 const twist=name=='stone_lift'?pulse(t,.26,1.07,1.5):0;
 const turn=coil*28+(walk?9:6)*sin(a)*fade+18*flinch-15*twist;
 P.torso={r:[w*(w<0?24:12)-4*free+9*roll,turn,roll*10+sin(a)*4*fade-11*flinch]};
 P.head={r:[-18*effort(c,t-.09*edge)-3*breathe(0)+9*free+echo(.08)*10,
  -turn*.62+6*breathe(.55),roll*28+6*breathe(.92)+23*wilt]};
 for(const [n,s] of sides){
  for(const i of [1,2]){
   const b='seg_'+i+'_prayer_'+n;
   P[b]={r:[19*wave(i)+8*breathe(i+.45*s),0,s*15*w]};
   P[b+'_lower']={r:[-19*wave(i+1),s*6*breathe(1),0]};
  }
  const b=s>0?'seg_6_reach_right':'seg_9_reach_left';
  P[b]={r:[28*wave(s>0?6:9),14*breathe(s),s*10*w]};
  P[b+'_lower']={r:[16*breathe(s),s*13*echo(.25),7*breathe(1)]};
  const cast=s<0?coil+.37*pulse(t,1.53,1.94,2.36)*(name=='chain_drag'):0;
  const rake=name=='unburdened_cleave'?pulse(t,.28,.98,1.95):0;
  const toll=name=='enrage'?(s>0?pulse(t,.18,.55,.73):pulse(t,.46,.8,.96)):0;
  const wide=name=='raise_dead'?24:name=='enrage'?-7:name=='grasping_dead'?6:12;
  // Catch up in the downswing. Both hands must arrive on the damage tick.
  const lag=(.058+s*.044)*edge*(c.hit?1-rise(t,c.hit-.23,c.hit):1);
  const up=Math.max(0,effort(c,t-lag)),down=Math.min(0,w);
  const high=name=='hurt'?12:name=='stone_falls'?28:name=='stone_lift'?22:name=='grasping_dead'?23:name=='chain_drag'&&s>0?18:63;
  const pitch=high*up-(51+16*free)*down+(10+free*3)*breathe(s)+cast*21+roll*36-15*toll-(s>0?17:1)*wilt;
  P['arm_'+n]={r:[pitch,-s*5*up,s*(wide*up+23*rake+12*roll+10*twist+7*wilt)]};
  P['forearm_'+n]={r:[(name=='hurt'?5:name=='grasping_dead'?43:22)*up-26*down+roll*7+echo(.09)*8-6*breathe(.5*s)-5*flinch,0,s*(7*rake+5*roll+13*toll)]};
  // Open the shoulder just far enough for the fingertips to clear the floor.
  const arm=P['arm_'+n].r;
  // Finish the wide rake with both hands on the same beat.
  if(cleave)arm[0]-=(s>0?25:4)*pulse(t,.98,1.1,1.36);
  if(r.bottom('forearm_'+n)<.9){
   let low=arm[0],high=pitch+40;
   for(let i=0;i<12;i++){
    arm[0]=(low+high)/2;
    if(r.bottom('forearm_'+n)<.9)low=arm[0];
    else high=arm[0];
   }
   arm[0]=high;
  }
 }
 for(const foot of feet)crawl(r,c,foot,backs);
 burden(r,c);
 chains(r,c);
 return P;
}
export function animateCentipede(m){
 return straight(m,()=>{
  const r=rig(m),feet=supports(r,true);
  return clips(m,true,c=>gravePose(r,feet,c));
 });
}
