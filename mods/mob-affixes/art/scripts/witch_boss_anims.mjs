// Animations of the two witch bosses (#38). Each frame the body is posed first and the legs are solved under it, so
// that the soles stay on the ground (boss_kit.mjs). What isn't made here plays as on today's model.
import{rig,bake,track,tremble,knuckle}from'./boss_kit.mjs';

/** Blocks per second the walks were made for, Netherite and Nether Star. */
export const SPEEDS=[1.8,2.6];
/** Seconds the Mother takes to arrive, as HexmotherMoves has it. */
export const ARRIVAL=3;
// The joints of each leg as the shape was built, and which of them are knee and ankle.
const LEGS=[{leg_left:[[[-5,70,9],[-17,81,3],[-21,42,-10],[-17,21,-5],[-20,3,-13]],2,3],
  leg_right:[[[5,70,9],[18,78,7],[24,37,6],[20,16,-7],[21,5,-9]],2,3],
  leg_back_right:[[[2,70,10],[5,80,21],[8,34,27],[3,20,15],[4,3,21]],2,3]},
 {leg_right:[[[8,23,-7],[11,27,-22],[7,12,-25],[9,4,-28]],1,2],leg_left:[[[-6,20,-7],[-6,25,-27],[-5,3,-31]],1,2],
  leg_mid_left:[[[-13,24,22],[-29,33,20],[-30,3,11]],1,2],leg_back_right:[[[11,25,30],[20,40,40],[19,14,48],[22,4,59]],1,2]}];
// how much the finished shape was shrunk, and where its body bone was before that and before it was set on the ground
const FIT=[[.8,56],[.88,24]];

const dist=(p,a,b)=>{const d=b.map((v,i)=>v-a[i]),k=Math.max(0,Math.min(1,p.reduce((n,v,i)=>n+(v-a[i])*d[i],0)/d.reduce((n,v)=>n+v*v,0)));
 return Math.hypot(...p.map((v,i)=>v-a[i]-d[i]*k))};
/** Gives each leg a lower part and a foot, so that it can bend. The boxes stay where they are. */
function joints(m,star){const[k,was]=FIT[+star],get=n=>m.bones.find(b=>b.name==n),dy=get('body').pivot[1]-was*k;
 for(const[name,[pts,knee,ankle]]of Object.entries(LEGS[+star])){const P=pts.map(p=>[p[0]*k,p[1]*k+dy,p[2]*k]),leg=get(name),cubes=leg.cubes;
  Object.assign(leg,{parent:'root',pivot:P[0],cubes:[]});m.bone(name+'_lower',name,P[knee]).bone(name+'_foot',name+'_lower',P[ankle]);
  for(const c of cubes){const mid=c.from.map((v,i)=>v+c.size[i]/2),seg=P.slice(1).map((b,i)=>dist(mid,P[i],b)),i=seg.indexOf(Math.min(...seg));
   const part=/hoof|paw|claw|talon|foot|toe/.test(c.name)||i>=ankle?'_foot':i>=knee?'_lower':'';get(name+part).cubes.push(c)}}
 return Object.keys(LEGS[+star])}

const point=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
/** p with p[0]*J[0] + p[1]*J[1] + p[2]*J[2] = d */
function solve3(J,d){const det=(a,b,c)=>a[0]*(b[1]*c[2]-b[2]*c[1])-b[0]*(a[1]*c[2]-a[2]*c[1])+c[0]*(a[1]*b[2]-a[2]*b[1]),D=det(...J);
 return[0,1,2].map(i=>det(...J.map((c,n)=>n==i?d:c))/D)}
// the turn that undoes an arm's roll and raise, so what hangs from its hand stays upright
function upright([x,,z],fore){const R=Math.PI/180,t=-(x+fore)*R,u=-z*R,ct=Math.cos(t),st=Math.sin(t),cu=Math.cos(u),su=Math.sin(u);
 return[Math.atan2(st*cu,ct),Math.asin(-st*su),Math.atan2(ct*su,cu)].map(v=>+(v/R).toFixed(2));}

export function animate(m,star){
 const names=joints(m,star),legs=rig(m,names),s=+star,A=m.anims;
 const zero=()=>[0,0,0],left=l=>/left/.test(l),front=l=>l=='leg_left'||l=='leg_right';
 /** body: t => {p, r}; feet: (leg, t) => [dy, dz]; more: keys of everything that isn't body or leg. */
 const move=(name,len,loop,body,feet,more={})=>{const made=bake(m,legs,len,loop,t=>({body:body(t),feet:Object.fromEntries(names.map(l=>[l,feet(l,t)]))}));
  delete made.keys.torso;delete made.keys.head;delete made.keys.neck;Object.assign(made.keys,more);A[name]=made};
 /** Keys of one bone sampled twenty times a second: r, p and s are t => value. */
 const keys=(len,{r,p,s:size})=>{const N=Math.ceil(len*20-1e-6),of=f=>[...Array(N+1)].map((_,i)=>{const t=+(len*i/N).toFixed(3);return[t,f(t)]});
  return{...r&&{r:of(t=>r(t).map(v=>+v.toFixed(2)))},...p&&{p:of(t=>p(t).map(v=>+v.toFixed(2)))},...size&&{s:of(t=>+size(t).toFixed(3))}}};
 const all=(len,bones)=>Object.fromEntries(Object.entries(bones).map(([b,v])=>[b,keys(len,v)]));
 const x=f=>({r:t=>[f(t),0,0]}),sin=(t,len,n=1,at=0)=>Math.sin((t/len*n+at)*2*Math.PI);
 const still=()=>[0,0];

 // ---- standing: a long stillness, then something turns all at once
 {const len=[6,8][s],snap=track([0,0],[len*.6,0],[len*.6+.1,1],[len*.85,1],[len*.85+.5,0]),breath=t=>sin(t,len,2);
  const head=t=>[breath(t)*2+snap(t)*[6,-4][s],snap(t)*[0,-9][s],snap(t)*[-22,11][s]];
  const more=all(len,s?{torso:{r:t=>[breath(t)*1.2,0,sin(t,len)*1.2]},head:{r:head},
     head_hound:{r:t=>[sin(t,len,3)*4+track([0,0],[2,0],[2.1,16],[2.3,-5],[2.6,0])(t),track([0,0],[2,0],[2.15,14],[3.4,14],[3.8,0])(t),0]},
     head_boar:x(t=>sin(t,len,2,.3)*3+track([0,0],[5.6,0],[5.7,-9],[6,0])(t)),head_toad:{r:t=>[sin(t,len,4,.6)*2.5,0,track([0,0],[7,0],[7.1,8],[7.5,0])(t)]},
     wing_crow:{r:t=>[0,0,track([0,0],[3.6,0],[3.72,16],[3.86,-5],[4.1,9],[4.4,0])(t)]},arm_right:{r:t=>[breath(t)*3,0,breath(t)*2]},arm_left:x(t=>sin(t,len,2,.2)*2),lantern:{r:t=>[sin(t,len,3)*4,0,sin(t,len,2)*7]},vial:{s:t=>1+Math.max(0,sin(t,len,4))*.15}}
   :{torso:{r:t=>[breath(t)*2.5,0,sin(t,len)*2]},head:{r:head},skirt_left:x(t=>sin(t,len,1,.1)*9),skirt_right:x(t=>sin(t,len,1,.55)*7),skirt_front:x(t=>breath(t)*3),
     lantern:{r:t=>[sin(t,len,3)*6,0,sin(t,len,2)*9]},hood_tip2:{r:t=>[sin(t,len,1,.3)*5,sin(t,len,2)*5,snap(t-.25)*8]},forearm_right:x(t=>sin(t,len,2,.4)*7),
     leg_back_left:{r:t=>[sin(t,len,3)*5+snap(t)*14,0,snap(t)*-10]}});
  move('idle',len,'loop',t=>({p:[0,breath(t)*[1,.7][s]-[1,.5][s],0],r:[0,0,sin(t,len)*[1,.5][s]]}),still,more);}

 // ---- walking: one limb at a time, and the weight comes down with a jolt as each lands
 const gait=(name,len,speed,hunch=0,extra={})=>{const duty=[.68,.72][s],v=speed*16,stride=v*duty*len,lift=[13,8][s];
  const offs=s?{leg_left:0,leg_back_right:.22,leg_right:.5,leg_mid_left:.73}:{leg_left:0,leg_back_right:.36,leg_right:.66};
  const foot=(l,t)=>{const w=((t/len-offs[l])%1+1)%1,swing=1-duty;
   if(w<swing){const k=w/swing;return[Math.sin(Math.PI*k)*lift,stride/2-stride*k*k*(3-2*k)]}return[0,-stride/2+v*(w-swing)*len]};
  const thud=t=>Math.max(...names.map(l=>{const since=((t/len-offs[l]-(1-duty))%1+1)%1*len;return since<.3?(since<.08?since/.08:1-(since-.08)/.22):0}));
  const sway=t=>names.reduce((n,l)=>{const w=((t/len-offs[l])%1+1)%1;return w<1-duty?n+(left(l)?1:-1)*Math.sin(Math.PI*w/(1-duty)):n},0);
  const body=t=>({p:[sway(t)*[2.5,1.5][s],-[3,1.5][s]-thud(t)*[4,2.5][s]-hunch*[4,2][s],0],r:[-thud(t)*[3,1.5][s]-hunch*[8,4][s],0,sway(t)*[3,1.5][s]]});
  const more=all(len,s?{torso:{r:t=>body(t).r.map(a=>-a*.8)},head:{r:t=>[thud(t)*4,0,-sway(t)*2]},
     head_toad:{r:t=>[sin(t,len,2)*7,0,sin(t,len)*4]},head_boar:{r:t=>[-thud(t)*8,0,sin(t,len)*3]},head_hound:{r:t=>[sin(t,len,2,.2)*9,sin(t,len)*7,0]},wing_crow:{r:t=>[thud(t)*8,0,sin(t,len)*9]},
     leg_drag:{r:t=>[0,Math.max(-.2,sin(t,len))*14,0]},arm_right:x(t=>sin(t,len,1,.1)*8),arm_left:x(t=>sin(t,len,1,.6)*4),lantern:{r:t=>[0,0,sin(t,len)*11]}}
   :{torso:{r:t=>[-thud(t-.1)*4,0,-sway(t-.1)*3]},head:{r:t=>[thud(t-.15)*7,0,sway(t-.2)*7]},skirt_front:x(t=>12+sin(t,len,1,.1)*8),skirt_back:x(t=>16+sin(t,len,1,.3)*9),
     skirt_left:x(t=>15+sin(t,len)*15),skirt_right:x(t=>15+sin(t,len,1,.5)*15),forearm_right:x(t=>14+sin(t,len,1,.2)*16),lantern:{r:t=>[sin(t,len,2,.3)*12,0,sin(t,len)*16]},
     hood_tip2:{r:t=>[sin(t,len,2,.5)*9,0,sin(t,len,1,.2)*6]},leg_back_left:{r:t=>[sin(t,len)*18,0,sin(t,len,1,.25)*8]}});
  move(name,len,'loop',body,foot,{...more,...all(len,extra)});
  A[name].steps=names.map(l=>+((((offs[l]+1-duty)%1)*len)).toFixed(3)).sort((a,b)=>a-b);};
 gait('walk',[1.6,1][s],SPEEDS[s]);
 // the weak state: sunk, with head and arms hanging and the lantern out, she drags herself away
 {const len=[1.2,.9][s],q=t=>sin(t,len,3);
  gait('reckoning',len,SPEEDS[s]*1.25,[3.2,4][s],{torso:{r:t=>[-[34,26][s]+q(t)*2,sin(t,len)*5,q(t)*3]},head:{r:t=>[-[46,40][s]+q(t)*3,sin(t,len)*8,14+q(t)*4]},
    arm_left:{r:t=>[[30,4][s]+q(t)*3,0,-4]},forearm_left:x(t=>-[30,40][s]+q(t)*4),arm_right:{r:t=>[[30,4][s]-q(t)*3,0,4]},forearm_right:x(t=>-[30,40][s]-q(t)*4),lantern:{r:t=>[q(t)*10,0,sin(t,len,2)*14]},
    lantern_light:{s:t=>0},
    ...s?{head_hound:{r:t=>[-46+q(t)*3,0,10],p:t=>[0,-7,0]},head_boar:{r:t=>[-40+q(t)*3,0,-8],p:t=>[0,-6,0]},head_toad:{r:t=>[-34-q(t)*3,0,6],p:t=>[0,-5,0]},head_goat:x(t=>-28),wing_crow:{r:t=>[-10,0,-46+q(t)*4]}}
      :{skirt_back:x(t=>30+q(t)*9),hood_tip2:{r:t=>[40+q(t)*6,0,q(t)*8]}}});
  delete A.reckoning.steps;}

 // ---- the thrown brew: the hand goes high up and back, the body with it, and whips through at 1.0
 {const len=1.6,back=track([0,0],[.55,1],[.86,1.15],[1,0],[1.6,0]),thrown=track([0,0],[.86,0],[1,1],[1.2,1],[1.6,0]),q=t=>tremble(t,.45,.88);
  const more=all(len,{arm_right:{r:t=>[back(t)*-[20,150][s]+thrown(t)*105+q(t)*4,0,back(t)*[128,-18][s]]},forearm_right:x(t=>back(t)*55-thrown(t)*18),
    vial:{s:t=>1+back(t)*1.6,p:t=>[0,t>=1&&t<1.3?-6:0,0]},
    torso:{r:t=>[back(t)*[12,16][s]-thrown(t)*[16,20][s],back(t)*-28+thrown(t)*24,q(t)*2]},head:{r:t=>[-back(t)*8+thrown(t)*12,back(t)*22-thrown(t)*16,0]},
    arm_left:x(t=>back(t)*30-thrown(t)*20),lantern:{r:t=>[-back(t)*30+thrown(t)*34,0,thrown(t)*14]},
    ...s?{head_hound:x(t=>back(t)*22-thrown(t)*24),head_boar:x(t=>back(t)*8-thrown(t)*14)}:{skirt_back:x(t=>thrown(t)*20),hood_tip2:{r:t=>[back(t)*-18+thrown(t)*30,0,0]}}});
  if(s){const up=track([0,0],[.4,1],[.88,1.06],[1,.45],[1.2,.3],[1.6,0]);
   Object.assign(more,all(len,{arm_right:{r:t=>[up(t)*130+q(t)*4-thrown(t)*40,0,-up(t)*20],s:t=>1+Math.min(1,up(t))*.75},forearm_right:x(t=>up(t)*12),
    vial:{s:t=>1+back(t)*2.2},head_hound:{r:t=>[back(t)*44-thrown(t)*30,0,0],p:t=>[0,back(t)*9-thrown(t)*3,0]},head_boar:{r:t=>[back(t)*20-thrown(t)*20,0,0],p:t=>[0,back(t)*6,0]}}));}
  // her fire stays upright while the hand goes back
  {const fore=new Map(more.forearm_right.r.map(([t,v])=>[t,v[0]])),turns=more.arm_right.r.map(([t,v])=>[t,upright(v,fore.get(t)??0)]);
   // no jump of a full turn from one key to the next
   turns.forEach(([,v],i)=>i&&v.forEach((a,j)=>v[j]=+(a-360*Math.round((a-turns[i-1][1][j])/360)).toFixed(2)));
   const up={r:turns};
   more.warn_hand_1=up;more.warn_hand_2=up;}
  move('potion_bolt',len,'once',t=>({p:[0,-back(t)*[4,2][s]-thrown(t)*[6,3][s],back(t)*5-thrown(t)*[9,6][s]],r:[back(t)*[7,4][s]-thrown(t)*[11,5][s],0,0]}),still,more);}

 // ---- three hexes at once: she rears up, shaking, ever higher, and comes down with all of it at 2.0
 {const len=2.9,up=track([0,0],[.45,.45],[1.2,.75],[1.75,1],[1.9,1.12],[2,0],[2.9,0]),down=track([0,0],[1.9,0],[2,1],[2.35,.9],[2.9,0]),q=t=>tremble(t,.4,1.88),hit=t=>tremble(t,2,2.35,13)*(t>2?1-(t-2)/.35:0);
  const feet=(l,t)=>front(l)?[up(t)*[24,13][s]*(left(l)?1:.85),up(t)*-[6,4][s]-down(t)*[5,4][s]]:[0,0];
  const more=all(len,{arm_right:{r:t=>[up(t)*-135+down(t)*45+q(t)*8,0,up(t)*-32]},forearm_right:x(t=>up(t)*20),
    arm_left:{r:t=>[up(t)*70-down(t)*10-q(t)*6,0,up(t)*24]},forearm_left:x(t=>up(t)*24),lantern:{r:t=>[-up(t)*62+down(t)*14+q(t)*16,0,q(t)*30+hit(t)*20]},
    torso:{r:t=>[up(t)*[14,10][s]-down(t)*[18,14][s],q(t)*7,q(t)*5]},head:{r:t=>[up(t)*26-down(t)*12,0,q(t)*9]},
    ...s?{head_hound:{r:t=>[up(t)*30-down(t)*30,q(t)*12,hit(t)*8]},head_boar:{r:t=>[up(t)*22-down(t)*18,0,q(t)*8]},head_toad:{r:t=>[up(t)*16-down(t)*12,0,-q(t)*9]},
       head_goat:x(t=>up(t)*16-down(t)*14),wing_crow:{r:t=>[up(t)*18-down(t)*30,0,up(t)*24+q(t)*9]},leg_drag:{r:t=>[0,q(t)*16,0]}}
     :{skirt_front:x(t=>up(t)*22-down(t)*14),skirt_left:x(t=>q(t)*26+up(t)*14),skirt_right:x(t=>-q(t)*26+up(t)*14),hood_tip2:{r:t=>[-up(t)*24+down(t)*34,0,q(t)*14]},
       leg_back_left:{r:t=>[up(t)*40+q(t)*18-down(t)*20,0,-up(t)*30]}}});
  if(s){const head=at=>track([0,0],[at,0],[at+.14,1.2],[at+.3,1],[1.88,1.08],[2,-.45],[2.4,-.3],[2.9,0]);
   const lift=(h,deg,rise,side=0)=>({r:t=>[h(t)*deg+q(t)*3,h(t)*side,0],p:t=>[0,h(t)*rise,0],s:t=>1+Math.max(0,h(t))*.18});
   const H=head(.05),B=head(.68),T=head(1.32);
   Object.assign(more,all(len,{head_hound:lift(H,42,14),head_boar:lift(B,50,20),head_toad:lift(T,48,22),
    arm_right:{r:t=>[up(t)*150+down(t)*-60+q(t)*6,0,-up(t)*40],s:t=>1+Math.min(1,up(t))*.3},arm_left:{r:t=>[up(t)*150+down(t)*-70-q(t)*6,0,up(t)*40],s:t=>1+Math.min(1,up(t))*.3}}));}
  move('triple_hex',len,'once',t=>({p:[q(t)*[1.6,1][s],up(t)*[9,5][s]-down(t)*[13,6][s]+hit(t)*2,up(t)*[7,4][s]-down(t)*[8,5][s]],r:[up(t)*[15,8][s]-down(t)*[10,6][s],0,q(t)*2+hit(t)*2]}),feet,more);}

 // ---- the ray: she draws the lantern in, then thrusts it out ahead and holds it there while it burns
 {const len=6.2,draw=track([0,0],[.6,.8],[1.3,1],[1.5,0],[6.2,0]),out=track([0,0],[1.35,0],[1.5,1],[5.5,1],[6.2,0]),q=t=>tremble(t,.4,1.45)+(t>1.5&&t<5.5?Math.sin(t*9*2*Math.PI)*.45:0);
  const more=all(len,{arm_left:{r:t=>[-draw(t)*40+out(t)*55+q(t)*3,draw(t)*30,-draw(t)*14]},forearm_left:x(t=>draw(t)*45+out(t)*8),
    lantern:{r:t=>[draw(t)*-8-out(t)*60+q(t)*5,0,q(t)*8]},arm_right:{r:t=>[draw(t)*20-out(t)*42,0,-out(t)*34-draw(t)*8]},
    torso:{r:t=>[draw(t)*14-out(t)*10,-draw(t)*20+out(t)*10+q(t),0]},head:{r:t=>[-draw(t)*10+out(t)*8,draw(t)*18-out(t)*8,q(t)*2]},
    ...s?{head_hound:{r:t=>[draw(t)*18-out(t)*26,0,q(t)*4]},head_boar:x(t=>-out(t)*12+q(t)*2),head_toad:x(t=>-out(t)*9),wing_crow:{r:t=>[0,0,draw(t)*16+out(t)*22+q(t)*4]}}
     :{skirt_back:x(t=>out(t)*24+q(t)*4),hood_tip2:{r:t=>[-draw(t)*16+out(t)*26+q(t)*5,0,0]},leg_back_left:{r:t=>[out(t)*26,0,-out(t)*16]}}});
  if(s){const high=track([0,0],[.5,.6],[1.3,1],[5.5,1],[6.2,0]),tip=t=>[high(t)*172+q(t)*2,0,high(t)*16];
   Object.assign(more,all(len,{arm_left:{r:tip,s:t=>1+high(t)*.45},forearm_left:x(t=>high(t)*6),lantern:{r:t=>[q(t)*4,0,q(t)*6],s:t=>1+high(t)*.5},
    // her fire stays upright while the lantern is turned over
    warn_lantern_1:{r:t=>tip(t).map(v=>-v)},warn_lantern_2:{r:t=>tip(t).map(v=>-v)},warn_lantern_3:{r:t=>tip(t).map(v=>-v)},
    wing_crow:{r:t=>[-high(t)*20,-high(t)*30,high(t)*48+q(t)*4],s:t=>1+high(t)*.75},head_hound:{r:t=>[high(t)*34,0,q(t)*4],p:t=>[0,high(t)*8,0]},head_boar:{r:t=>[high(t)*24,0,q(t)*3],p:t=>[0,high(t)*6,0]},head_toad:x(t=>high(t)*20)}));}
  move('lantern_ray',len,'once',t=>({p:[q(t)*.5,-draw(t)*[5,2][s]-out(t)*[5,2.5][s],draw(t)*[6,4][s]-out(t)*[6,4][s]],r:[draw(t)*[9,4][s]-out(t)*[7,3][s],0,q(t)*.6]}),
   (l,t)=>front(l)?[0,(left(l)?-1:1)*out(t)*[4,2][s]]:[0,0],more);}
 const front2=(amount,back=0)=>(l,t)=>front(l)?[amount(t)*(left(l)?1:.8)*[22,12][s],-amount(t)*back]:[0,0];

 // ---- smoke step: she folds down into herself and is gone, then springs up where she comes out
 {const len=1.3,low=track([0,0],[.22,-.25],[.5,1],[.66,1],[.9,-.3],[1.3,0]);
  move('smoke_step',len,'once',t=>({p:[0,-low(t)*[16,9][s],0],r:[-low(t)*[14,6][s],0,0]}),still,all(len,{torso:{r:t=>[-low(t)*34,low(t)*30,0]},head:{r:t=>[low(t)*14,-low(t)*24,0]},
    arm_left:{r:t=>[low(t)*70,0,low(t)*30]},arm_right:{r:t=>[low(t)*70,0,-low(t)*30]},forearm_left:x(t=>Math.max(0,low(t))*80),forearm_right:x(t=>Math.max(0,low(t))*60),lantern:{r:t=>[low(t)*40,0,low(t)*20]},
    ...s?{head_hound:x(t=>-low(t)*34),head_boar:x(t=>-low(t)*20),head_toad:x(t=>-low(t)*14),wing_crow:{r:t=>[0,0,-low(t)*30]}}:{skirt_front:x(t=>-low(t)*24),skirt_back:x(t=>low(t)*34),hood_tip2:{r:t=>[low(t)*40,0,0]}}}));}

 // ---- the crows: she hunches over them, shaking, and flings herself open
 {const len=1.8,in_=track([0,0],[.4,1],[.86,1.1],[1,0],[1.8,0]),out=track([0,0],[.86,0],[1,1],[1.3,.9],[1.8,0]),q=t=>tremble(t,.4,.9);
  move('crow_swarm',len,'once',t=>({p:[q(t),-in_(t)*[10,5][s]+out(t)*[4,3][s],0],r:[-in_(t)*[14,7][s]+out(t)*[12,8][s],0,q(t)*2]}),still,all(len,{
    torso:{r:t=>[-in_(t)*30+out(t)*22,q(t)*6,0]},head:{r:t=>[-in_(t)*16+out(t)*28,0,q(t)*8]},arm_left:{r:t=>[in_(t)*60+out(t)*40,in_(t)*30,out(t)*85]},arm_right:{r:t=>[in_(t)*60+out(t)*40,-in_(t)*30,-out(t)*85]},
    forearm_left:x(t=>in_(t)*90),forearm_right:x(t=>in_(t)*90),lantern:{r:t=>[-in_(t)*30+out(t)*40,0,q(t)*20]},
    ...s?{head_hound:x(t=>-in_(t)*20+out(t)*40),head_boar:x(t=>-in_(t)*14+out(t)*30),head_toad:x(t=>-in_(t)*10+out(t)*26),wing_crow:{r:t=>[0,0,-in_(t)*24+out(t)*45],s:t=>1+out(t)*.6}}
      :{skirt_front:x(t=>out(t)*30),skirt_left:x(t=>out(t)*30),skirt_right:x(t=>out(t)*30),hood_tip2:{r:t=>[-out(t)*30,0,q(t)*10]},leg_back_left:{r:t=>[out(t)*40,0,-out(t)*30]}}}));}

 // ---- enrage: up on her hind legs, everything spread, and down again screaming
 {const len=1.8,up=track([0,0],[.35,-.3],[.8,1],[.95,1.1],[1.05,-.2],[1.8,0]),q=t=>tremble(t,.5,1.7);
  move('enrage',len,'once',t=>({p:[q(t),up(t)*[11,7][s],up(t)*[8,5][s]],r:[up(t)*[18,10][s],0,q(t)*3]}),front2(t=>Math.max(0,up(t)),6),all(len,{
    torso:{r:t=>[up(t)*18,q(t)*8,q(t)*5]},head:{r:t=>[up(t)*30,0,q(t)*12]},arm_left:{r:t=>[up(t)*110,0,up(t)*50+q(t)*6]},arm_right:{r:t=>[up(t)*110,0,-up(t)*50-q(t)*6]},lantern:{r:t=>[q(t)*24,0,q(t)*36]},
    ...s?{head_hound:{r:t=>[up(t)*46,q(t)*14,0],p:t=>[0,Math.max(0,up(t))*10,0]},head_boar:{r:t=>[up(t)*40,0,q(t)*12],p:t=>[0,Math.max(0,up(t))*12,0]},head_toad:{r:t=>[up(t)*34,0,-q(t)*12],p:t=>[0,Math.max(0,up(t))*12,0]},wing_crow:{r:t=>[0,0,up(t)*46+q(t)*8],s:t=>1+Math.max(0,up(t))*.6}}
      :{skirt_left:x(t=>up(t)*26+q(t)*20),skirt_right:x(t=>up(t)*26-q(t)*20),hood_tip2:{r:t=>[-up(t)*30,0,q(t)*16]},leg_back_left:{r:t=>[up(t)*50,0,-up(t)*36]}}}));}

 // ---- relighting: she cradles the lantern to her face, breathes into it, and it flares
 {const len=1.5,near=track([0,0],[.35,1],[1.05,1],[1.2,0],[1.5,0]),flare=track([0,0],[1.05,0],[1.2,1],[1.3,.8],[1.5,0]),q=t=>tremble(t,.4,1.1);
  move('relight',len,'once',t=>({p:[q(t)*.6,-near(t)*[9,5][s]+flare(t)*[3,2][s],0],r:[-near(t)*[10,5][s]+flare(t)*[9,6][s],0,0]}),still,all(len,{
    torso:{r:t=>[-near(t)*16+flare(t)*14,near(t)*12,0]},head:{r:t=>[-near(t)*20+flare(t)*24,near(t)*14,q(t)*4]},arm_left:{r:t=>[near(t)*96+flare(t)*130,near(t)*34,near(t)*-6]},forearm_left:x(t=>near(t)*40),
    arm_right:{r:t=>[near(t)*80,-near(t)*40,0]},forearm_right:x(t=>near(t)*50+q(t)*8),lantern:{r:t=>[q(t)*12,0,q(t)*16],s:t=>1+flare(t)*.7},lantern_light:{s:t=>t<1.05?0:1},
    ...s?{head_hound:x(t=>-near(t)*18+flare(t)*30),head_boar:x(t=>-near(t)*10+flare(t)*18),wing_crow:{r:t=>[0,0,-near(t)*16+flare(t)*30]}}:{hood_tip2:{r:t=>[near(t)*20-flare(t)*30,0,0]}}}));}

 // ---- struck: a short flinch
 {const len=.4,hit=track([0,0],[.08,1],[.4,0]);
  move('hurt',len,'once',t=>({p:[0,-hit(t)*[3,2][s],hit(t)*[4,3][s]],r:[hit(t)*[8,4][s],0,hit(t)*[4,2][s]]}),still,all(len,{torso:{r:t=>[hit(t)*14,hit(t)*10,hit(t)*6]},head:{r:t=>[hit(t)*18,-hit(t)*20,-hit(t)*12]},
    arm_left:{r:t=>[hit(t)*26,0,hit(t)*18]},lantern:{r:t=>[hit(t)*30,0,-hit(t)*20]},...s?{head_hound:x(t=>hit(t)*18),head_boar:x(t=>-hit(t)*10),wing_crow:{r:t=>[0,0,hit(t)*20]}}:{hood_tip2:{r:t=>[-hit(t)*20,0,0]}}}));}

 // ---- death: the arms give way, she pitches onto her face, and the lantern drops out of her hand and goes dark
 {const len=.9,buckle=track([0,0],[.1,-.1],[.34,1],[.9,1]),fall=track([0,0],[.22,0],[.6,1.05],[.7,.95],[.9,1]),drop=[40,18][s],lie=t=>t<.2?0:1;
  move('death',len,'hold',t=>({p:[fall(t)*[6,3][s],-buckle(t)*drop*.3-fall(t)*drop*.7,-fall(t)*[8,4][s]],r:[-fall(t)*[34,12][s],0,fall(t)*[20,9][s]]}),still,all(len,{
    torso:{r:t=>[-buckle(t)*20-fall(t)*[54,56][s],0,fall(t)*12]},head:{r:t=>[-fall(t)*30,fall(t)*24,fall(t)*36]},
    arm_left:{r:t=>[buckle(t)*40,0,-buckle(t)*[64,50][s]]},forearm_left:x(t=>buckle(t)*50),arm_right:{r:t=>[buckle(t)*30,0,buckle(t)*[72,56][s]]},forearm_right:x(t=>buckle(t)*40),
    ...s?{head_hound:{r:t=>[-fall(t)*70,0,fall(t)*34],p:t=>[0,-fall(t)*16,0]},head_boar:{r:t=>[-fall(t)*40,0,-fall(t)*30],p:t=>[0,-fall(t)*8,0]},head_toad:x(t=>-fall(t)*30),wing_crow:{r:t=>[0,0,-fall(t)*70]}}
      :{skirt_front:x(t=>fall(t)*50),skirt_back:x(t=>-fall(t)*30),skirt_left:{r:t=>[0,0,fall(t)*40]},skirt_right:{r:t=>[0,0,-fall(t)*40]},hood_tip2:{r:t=>[fall(t)*-40,0,fall(t)*20]}}}));
  // the lantern: let go at .2, it falls beside her, bounces once and lies
  const K=A.death.keys,N=18,times=[...Array(N+1)].map((_,i)=>+(len*i/N).toFixed(3));
  K.lantern={r:times.map(t=>{const k=Math.max(0,Math.min(1,(t-.2)/.35));return[t,[k*20,0,k*[80,80][s]]]})};K.lantern_light={s:times.map(t=>[t,1-lie(t)])};
  const mid=m.bones.find(b=>b.name=='lantern_light').pivot,bone=m.bones.find(b=>b.name=='lantern');
  const at=(t,p)=>{m.pose=m.sample('death',t);m.pose.lantern={...m.pose.lantern,p};return point(m.matrix(bone),mid)};
  let from;K.lantern.p=times.map(t=>{if(t<=.2){from=at(t,[0,0,0]);return[t,[0,0,0]]}
   const u=t-.2,k=Math.min(1,u/.3),hop=u>.3&&u<.46?Math.sin((u-.3)/.16*Math.PI)*5:0,
    goal=[from[0]+k*[-20,-16][s],Math.max(4,from[1]-(from[1]-4)*k*k)+hop,from[2]-k*[14,12][s]];
   const o=at(t,[0,0,0]),J=[0,1,2].map(i=>at(t,[0,1,2].map(n=>+(n==i))).map((v,n)=>v-o[n]));
   return[t,solve3(J,goal.map((v,i)=>v-o[i])).map(v=>+v.toFixed(2))]});
  m.pose=null;}

 // ---- the Mother's arrival: the beast heaves itself up, its heads wake one by one, and then she unfolds
 if(s){const len=ARRIVAL,rise=track([0,1],[.3,1],[1.1,.55],[1.3,.6],[2,0],[3,0]),wake=at=>track([0,1],[at,1],[at+.3,-.35],[at+.55,0]),H=wake(1.1),B=wake(1.45),T=wake(1.8),
   fold=track([0,1],[1.9,1],[2.5,-.15],[3,0]),q=t=>tremble(t,.2,1.9);
  const head=h=>({r:t=>[-h(t)*45,0,q(t)*4],p:t=>[0,-h(t)*8,0]});
  move('spawn',len,'once',t=>({p:[q(t)*2,-rise(t)*30,0],r:[-rise(t)*5,0,q(t)*3]}),still,all(len,{torso:{r:t=>[-fold(t)*74,0,q(t)*2]},head:{r:t=>[-fold(t)*34,0,0]},
    arm_left:{r:t=>[fold(t)*62,0,0]},arm_right:{r:t=>[fold(t)*62,0,0]},forearm_left:x(t=>Math.max(0,fold(t))*70),forearm_right:x(t=>Math.max(0,fold(t))*70),
    head_hound:head(H),head_boar:head(B),head_toad:head(T),wing_crow:{r:t=>[0,0,-rise(t)*50+Math.max(0,.4-Math.abs(t-2.4))*110]}}));}
}
