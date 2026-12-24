import{Model,finish,HOT,EMB,char,bone,tooth,root,core,throat,wave,jaws,R,P,Sc,shake}from'./kit.mjs';
const skull=(f,w,h,r)=>{const b=char(f=='north'?.35:1)(f,w,h,r);if(f!='north')return b;
 // hollow sloping eyes with an ember far inside
 const eye={'1,2':0,'2,2':0,'2,3':1,'1,3':0,'3,3':2,'3,4':0,'2,4':0,'8,2':0,'7,2':0,'7,3':1,'8,3':0,'6,3':2,'6,4':0,'7,4':0,'4,5':0,'5,5':0,'4,6':0,'5,6':0};
 return(x,y)=>{const e=eye[x+','+y];return e===undefined?b(x,y):e==0?[14,10,11,0]:e==1?[...HOT,1]:[...EMB,1]}};
const m=new Model('walking_cataclysm',128,128,77);
m.bone('root',null,[0,0,0]).bone('body','root',[0,11,1]);
m.cube('body',[-4,9,-2],[8,4,7],char(.8),{name:'pelvis'}).cube('body',[-2,7,-1],[4,2,4],root,{name:'pelvis_knot'});
m.bone('torso','body',[0,12,2.5],[-17,0,0]);
m.cube('torso',[-1.5,12,2.5],[3,13,3],bone,{name:'spine'});
for(let i=0;i<4;i++)m.cube('torso',[-.5,13+i*3,5],[1,2,2],bone,{name:'vertebra',rot:[-25,0,0]});
const lv=[[21.5,6],[18.5,6],[15.5,6],[12.8,5]];
lv.forEach(([y,hw],i)=>{for(const s of[-1,1]){const n=s<0?'right':'left',broken=(i==2&&s>0),X=(a,w)=>s>0?a:-a-w;
 m.cube('torso',[X(1,hw-1),y,3],[hw-1,2,1],bone,{name:`rib_${n}_back`,rot:[0,0,s*6],pivot:[0,y,3]});
 m.cube('torso',[X(hw-1,1),y-.6,-4],[1,2,broken?5:8].map((v,k)=>v),bone,{name:`rib_${n}_side`,rot:[8,0,0],pivot:[s*hw,y,4],...(broken?{}:{})});
 if(!broken)m.cube('torso',[X(hw-(i==3?3:4),i==3?3:4)-0,y-1.8,-5],[i==3?3:4,2,1],bone,{name:`rib_${n}_front`,rot:[0,s*34,s*(10+i*3)],pivot:[s*hw,y-1,-4]});}});
// broken left rib keeps only the rear half
const br=m.bones.find(b=>b.name=='torso').cubes.find(c=>c.name=='rib_left_side'&&c.size[2]==5);br.from[2]=-1;
m.bone('core','torso',[0,16.9,-.5]);
m.cube('core',[-2.5,14.4,-3],[5,5,5],core,{name:'core',rot:[45,0,35]}).cube('core',[-2,14.9,-2.5],[4,4,4],core,{name:'core_inner',rot:[0,45,45],inflate:.6});
m.cube('torso',[-.5,19.5,-1],[1,4,1],root,{name:'core_vein_top',rot:[0,0,12]}).cube('torso',[1.5,12,-1],[1,5,1],root,{name:'core_vein_low',rot:[0,0,-18]}).cube('torso',[-3,12,0],[1,5,1],root,{name:'core_vein_low',rot:[10,0,22]});
// shoulders and the burnt shell on its back
m.cube('torso',[-6,23,-2],[12,4,7],char(1.2),{name:'shoulders'}).cube('torso',[-8,22,-1],[3,4,5],char(1),{name:'shoulder_right',rot:[0,0,24]}).cube('torso',[5,22,-1],[3,4,5],char(1),{name:'shoulder_left',rot:[0,0,-18]});
m.cube('torso',[-5,18,4.6],[4,6,2],char(1.4),{name:'back_plate',rot:[6,-10,4]}).cube('torso',[1,17,4.6],[5,7,2],char(1.4),{name:'back_plate',rot:[8,12,-5]});
m.cube('torso',[-4.5,25,3],[2,6,2],char(.6),{name:'shard',rot:[38,0,14]}).cube('torso',[1.5,25,3.5],[2,7,2],char(.6),{name:'shard',rot:[46,0,-10]}).cube('torso',[-1,22,5],[2,6,2],char(.6),{name:'shard',rot:[62,0,4]});
m.bone('neck','torso',[0,25,-1],[-14,0,0]).cube('neck',[-2,23,-5],[4,4,5],char(1.5),{name:'neck'});
// 'look' stays still in every animation: the game turns it towards the target
m.bone('look','neck',[0,25,-4]).bone('head','look',[0,25,-4],[25,0,0]);
m.cube('head',[-5,24,-12],[10,7,9],skull,{name:'skull'}).cube('head',[-4,22.6,-11],[8,2,7],throat,{name:'throat',inflate:-.2});
m.cube('head',[-5.5,29,-12.6],[4,2,3],char(.3),{name:'brow_right',rot:[0,0,-16]}).cube('head',[1.5,29,-12.6],[4,2,3],char(.3),{name:'brow_left',rot:[0,0,16]});
m.cube('head',[-4.5,30,-9],[2,5,2],char(.4),{name:'horn',rot:[-34,0,16]}).cube('head',[2.5,30,-8],[2,4,2],char(.4),{name:'horn',rot:[-28,0,-20]}).cube('head',[-1,30,-6],[2,3,3],char(1.5),{name:'crest',rot:[-10,0,5]});
for(const[x,l]of[[-4.4,2],[-2.4,3],[1.4,3],[3.4,2]])m.cube('head',[x,24-l,-11.8],[1,l,1],tooth,{name:'tooth'});
for(const s of[-1,1]){const n=s<0?'right':'left';m.bone('jaw_'+n,'head',[s*3.5,24,-4],[-20,s*-9,s*26]);
 m.cube('jaw_'+n,[s>0?.6:-4.6,20.5,-12],[4,3,9],char(.9),{name:'jaw_'+n});m.cube('jaw_'+n,[s>0?1:-2,23,-11.8],[1,2,1],tooth,{name:'tooth'}).cube('jaw_'+n,[s>0?3.2:-4.2,23,-11.6],[1,3,1],tooth,{name:'tooth'}).cube('jaw_'+n,[s>0?3.4:-4.4,23,-8],[1,2,1],tooth,{name:'tooth'})}
for(const[fb,z,rx]of[['front',-1,24],['back',4,-24]])for(const s of[-1,1]){const n=`leg_${fb}_${s<0?'right':'left'}`,f=fb=='front'?-1:1,x=s*3;
 m.bone(n,'root',[x,11,z],[rx,0,s*24]).cube(n,[x-2,5,z-2],[4,7,4],root,{name:'thigh'}).cube(n,[x-1+s*1.2,6,z-2.6],[1,6,1],root,{name:'root_strand',rot:[0,0,s*10]});
 m.bone(n+'_lower',n,[x,5.5,z],[-rx*1.15,0,s*-27]).cube(n+'_lower',[x-1.5,-.4,z-1.5],[3,7,3],root,{name:'shin'});
 const L=n+'_lower',base=[x,.6,z];
 m.cube(L,[x-1,-.6,f<0?z-5.5:z+.5],[2,2,5],root,{name:'toe',rot:[f*6,s*-f*-18,0],pivot:base}).cube(L,[s>0?x+.5:x-5.5,-.6,z-1],[5,2,2],root,{name:'toe',rot:[0,s*f*12,s*-4],pivot:base}).cube(L,[x-.5-s*1.2,-.6,f<0?z-4.5:z+.5],[1,1,4],root,{name:'root_tip',rot:[0,s*-f*22,0],pivot:base});}
for(const b of m.bones)if(/^(look|head|jaw)/.test(b.name)){b.pivot[2]+=3;b.pivot[1]+=1;for(const c of b.cubes){c.from=[c.from[0],c.from[1]+1,c.from[2]+3];c.pivot=[c.pivot[0],c.pivot[1]+1,c.pivot[2]+3]}}
m.pack();
const LEGS=['leg_front_left','leg_front_right','leg_back_left','leg_back_right'];
const walk={};LEGS.forEach((l,i)=>{const s=i==0||i==3?1:-1;walk[l]={r:wave(1,a=>[a*24*s,0,0])};walk[l+'_lower']={r:wave(1,(a,c)=>[-a*10*s-Math.max(0,c*s)*16,0,0])}});
const splay=(ks)=>Object.fromEntries(LEGS.map(l=>[l,R(ks.map(([t,x,z])=>[t,l.includes('front')?x:-x,0,l.endsWith('left')?z:-z]))]));
const bend=(ks)=>Object.fromEntries(LEGS.map(l=>[l+'_lower',R(ks.map(([t,x,z])=>[t,l.includes('front')?x:-x,0,l.endsWith('left')?z:-z]))]));
m.anims={
 idle:{length:3,loop:'loop',keys:{torso:{r:wave(3,a=>[a*2,0,0])},head:{r:wave(3,(a,c)=>[-a*2,c*3,0])},core:{s:wave(1.5,a=>1+Math.max(0,a)*.12).concat(wave(1.5,a=>1+Math.max(0,a)*.12).slice(1).map(([t,v])=>[t+1.5,v]))},jaw_left:{r:wave(3,a=>[0,0,a*3])},jaw_right:{r:wave(3,a=>[0,0,-a*3])}}},
 walk:{length:1,loop:'loop',keys:{...walk,body:{r:wave(1,a=>[0,0,a*2.5]),p:wave(1,(a,c)=>[0,Math.abs(a)*.7-.4,0])},torso:{r:wave(1,(a,c)=>[-3+c*2,a*3,0])},head:{r:wave(1,(a,c)=>[-c*2,-a*3,0])},core:{s:wave(1,a=>1+Math.max(0,a)*.12)}}},
 hurt:{length:.4,loop:'once',keys:{torso:R([[0,0,0,0],[.1,9,0,9],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,12,-16,6],[.4,0,0,0]]),...jaws([[0,0],[.1,16],[.4,0]])}},
 death:{length:1,loop:'hold',keys:{body:P([[0,0,0,0],[.25,0,1,0],[.7,0,-7,0],[1,0,-7.5,0]]),torso:R([[0,0,0,0],[.25,22,0,0],[.7,-46,0,8],[1,-50,0,10]]),head:R([[0,0,0,0],[.25,24,0,0],[.7,-20,0,-10],[1,-26,0,-14]]),core:Sc([[0,1],[.25,1.7],[.45,.5],[1,.15]]),...splay([[0,0,0],[.25,0,0],[.7,34,34],[1,36,36]]),...bend([[0,0,0],[.25,0,0],[.7,-20,-22],[1,-20,-22]]),...jaws([[0,0],[.25,30],[1,12]])}},
 headbutt:{length:.95,loop:'once',keys:{body:P([[0,0,0,0],[.35,0,0,2],[.5,0,-1,-4],[.6,0,-1,-4],[.95,0,0,0]]),torso:R([[0,0,0,0],[.35,24,0,0],[.5,-30,0,0],[.6,-28,0,0],[.95,0,0,0]]),head:R([[0,0,0,0],[.35,18,0,0],[.5,-22,0,0],[.6,-20,0,0],[.95,0,0,0]]),leg_back_left:R([[0,0,0,0],[.35,0,0,0],[.5,-20,0,0],[.95,0,0,0]]),leg_back_right:R([[0,0,0,0],[.35,0,0,0],[.5,-20,0,0],[.95,0,0,0]]),...jaws([[0,0],[.35,24],[.5,-10],[.6,-10],[.95,0]])}},
 cataclysm:{length:3,loop:'once',keys:{body:P([[0,0,0,0],[.3,0,-2.5,0],[1.7,0,-1,0],[1.85,0,-3.5,0],[2,0,1.5,0],[2.3,0,-2.5,0],[2.6,0,-2.5,0],[3,0,0,0]]),
  torso:R([[0,0,0,0],[.3,-16,0,0],...shake(.45,1.7,14,(k,s)=>[-12+k*42,0,s*(1+k*2.5)]),[1.85,-22,0,0],[2,32,0,0],[2.3,-24,0,0],[2.6,-24,0,0],[3,0,0,0]]),
  head:R([[0,0,0,0],[.3,-14,0,0],...shake(.45,1.7,14,(k,s)=>[-8+k*34,s*(1+k*4),0]),[1.85,-20,0,0],[2,40,0,0],[2.3,-18,0,0],[2.6,-18,0,0],[3,0,0,0]]),
  core:Sc([[0,1],[.4,.9],[.7,1.25],[.9,1.1],[1.2,1.5],[1.35,1.35],[1.7,1.9],[1.85,1.2],[2,2.3],[2.3,.5],[2.6,.55],[3,1]]),...splay([[0,0,0],[.3,8,10],[1.7,8,10],[1.85,14,16],[2,0,2],[2.3,10,12],[2.6,10,12],[3,0,0]]),...bend([[0,0,0],[.3,-10,-12],[1.7,-9,-11],[1.85,-16,-19],[2,0,-2],[2.3,-12,-14],[2.6,-12,-14],[3,0,0]]),...jaws([[0,0],[.3,-6],[1.7,34],[1.85,10],[2,46],[2.3,12],[2.6,12],[3,0]])}},
 pulse:{length:1.8,loop:'once',keys:{torso:R([[0,0,0,0],[.3,-14,0,0],...shake(.45,1.3,10,(k,s)=>[-12+k*18,0,s*2]),[1.5,22,0,0],[1.8,0,0,0]]),head:R([[0,0,0,0],[.3,-12,0,0],[1.3,8,0,0],[1.5,26,0,0],[1.8,0,0,0]]),core:Sc([[0,.8],[.5,1.1],[.7,1],[1.3,1.5],[1.4,1.2],[1.5,1.8],[1.8,1]]),...jaws([[0,0],[1.3,16],[1.5,32],[1.8,0]])}},
 lunge:{length:2.5,loop:'once',keys:{body:{...P([[0,0,0,0],[.5,0,-4.5,3],[1.4,0,-5,4],[1.5,0,1,-2],[2,0,1,-2],[2.15,0,-4,0],[2.5,0,0,0]])},torso:R([[0,0,0,0],[.5,-10,0,0],...shake(.6,1.4,10,(k,s)=>[-10+k*4,0,s*1.6]),[1.5,-26,0,0],[2,-22,0,0],[2.15,-6,0,0],[2.5,0,0,0]]),head:R([[0,0,0,0],[.5,16,0,0],[1.4,20,0,0],[1.5,24,0,0],[2,22,0,0],[2.15,-8,0,0],[2.5,0,0,0]]),
  core:Sc([[0,1],[1.4,1.35],[1.5,1.6],[2,1.2],[2.5,1]]),...splay([[0,0,0],[.5,18,18],[1.4,20,20],[1.5,46,2],[2,42,2],[2.15,16,16],[2.5,0,0]]),...bend([[0,0,0],[.5,-24,-22],[1.4,-27,-24],[1.5,-8,0],[2,-8,0],[2.15,-20,-18],[2.5,0,0]]),...jaws([[0,0],[.5,6],[1.4,12],[1.5,30],[2,30],[2.15,-8],[2.5,0]])}}};
// The newer moves. Positive x leans back, and jaws open with positive values.
const stance=ks=>({...splay(ks.map(([t,x,z])=>[t,x,z])),...bend(ks.map(([t,x,z])=>[t,-x*1.2,-z*1.1]))});
// front legs on their own, for rearing up
const fore=(ks,low)=>({leg_front_left:R(ks.map(([t,x,z])=>[t,x,0,-z])),leg_front_right:R(ks.map(([t,x,z])=>[t,x,0,z])),leg_front_left_lower:R(low.map(([t,x,z])=>[t,x,0,-z])),leg_front_right_lower:R(low.map(([t,x,z])=>[t,x,0,z]))});
// rears back and drags in air until the ribs glow, then thrusts the split jaw out and holds it there
m.anims.magma_breath={length:4.3,loop:'once',keys:{
 body:P([[0,0,0,0],[.5,0,-1,2],[1.3,0,0,3],[1.5,0,-3,-2],[3.5,0,-3,-2],[4.3,0,0,0]]),
 torso:R([[0,0,0,0],[.5,20,0,0],[1.3,28,0,0],[1.5,-18,0,0],...shake(1.7,3.4,18,(k,s)=>[-17,Math.sin(k*Math.PI*2)*9,s*1.6]),[3.5,-17,0,0],[4.3,0,0,0]]),
 head:R([[0,0,0,0],[.5,14,0,0],[1.3,30,0,0],[1.5,-4,0,0],...shake(1.7,3.4,18,(k,s)=>[-2+s*2,Math.sin(k*Math.PI*2)*7,0]),[3.5,-2,0,0],[4.3,0,0,0]]),
 core:Sc([[0,1],[.4,1.1],[.6,.95],[1,1.5],[1.15,1.35],[1.4,1.7],[1.5,1.8],[2,1.5],[2.5,1.7],[3,1.5],[3.5,1.4],[3.8,.6],[4.3,1]]),
 ...stance([[0,0,0],[.5,6,8],[1.3,10,10],[1.5,18,16],[3.5,18,16],[4.3,0,0]]),
 ...jaws([[0,0],[.5,-6],[1.3,-10],[1.5,52],[1.9,46],[2.3,54],[2.7,46],[3.1,54],[3.5,46],[3.8,-8],[4.3,0]])}};
// gulps, then spits three times
m.anims.ember_spit={length:1.8,loop:'once',keys:{
 body:P([[0,0,0,0],[.6,0,-2,2],[.9,0,-1,3],[1,0,0,-2],[1.1,0,-1,1],[1.2,0,0,-2],[1.3,0,-1,1],[1.4,0,0,-2],[1.8,0,0,0]]),
 torso:R([[0,0,0,0],[.3,-14,0,0],[.6,12,0,0],[.9,24,0,0],[1,-24,0,0],[1.1,8,0,7],[1.2,-22,0,0],[1.3,8,0,-7],[1.4,-24,0,0],[1.8,0,0,0]]),
 head:R([[0,0,0,0],[.3,-18,0,0],[.6,10,0,0],[.9,32,0,0],[1,-6,0,0],[1.1,20,-10,0],[1.2,-4,-10,0],[1.3,20,10,0],[1.4,-6,10,0],[1.8,0,0,0]]),
 core:Sc([[0,1],[.3,1.4],[.5,1.1],[.8,1.7],[1,.8],[1.1,1.3],[1.2,.8],[1.3,1.3],[1.4,.7],[1.8,1]]),
 ...stance([[0,0,0],[.9,8,8],[1,12,10],[1.4,12,10],[1.8,0,0]]),
 ...jaws([[0,0],[.3,14],[.6,-8],[.9,-10],[1,44],[1.1,4],[1.2,44],[1.3,4],[1.4,48],[1.8,0]])}};
// rears onto its back legs and stamps the ground open
m.anims.fissure={length:2.5,loop:'once',keys:{
 body:P([[0,0,0,0],[.6,0,3,2],[1.3,0,5,3],[1.4,0,5,3],[1.5,0,-4.5,-3],[1.65,0,-3.5,-3],[2,0,-3.5,-2],[2.5,0,0,0]]),
 torso:R([[0,0,0,0],[.6,24,0,0],...shake(.7,1.35,8,(k,s)=>[30+k*10,0,s*2.5]),[1.4,42,0,0],[1.5,-34,0,0],[1.65,-28,0,0],[2,-24,0,0],[2.5,0,0,0]]),
 head:R([[0,0,0,0],[.6,10,0,0],[1.35,16,0,0],[1.5,-16,0,0],[1.65,4,0,0],[2,0,0,0],[2.5,0,0,0]]),
 core:Sc([[0,1],[.7,1.2],[1.35,1.7],[1.5,1.8],[1.8,1.1],[2.5,1]]),
 ...fore([[0,0,0],[.6,55,14],[1.35,72,18],[1.4,74,18],[1.5,26,16],[2,26,16],[2.5,0,0]],[[0,0,0],[.6,-40,-12],[1.35,-58,-16],[1.4,-60,-16],[1.5,-30,-16],[2,-30,-16],[2.5,0,0]]),
 leg_back_left:R([[0,0,0,0],[1.35,-20,0,-10],[1.5,-18,0,-18],[2,-16,0,-16],[2.5,0,0,0]]),leg_back_right:R([[0,0,0,0],[1.35,-20,0,10],[1.5,-18,0,18],[2,-16,0,16],[2.5,0,0,0]]),
 leg_back_left_lower:R([[0,0,0,0],[1.35,16,0,10],[1.5,20,0,20],[2,18,0,18],[2.5,0,0,0]]),leg_back_right_lower:R([[0,0,0,0],[1.35,16,0,-10],[1.5,20,0,-20],[2,18,0,-18],[2.5,0,0,0]]),
 ...jaws([[0,0],[.6,16],[1.35,30],[1.5,-12],[1.65,26],[2,14],[2.5,0]])}};
// curls in on the core, then throws itself open and roars
m.anims.enrage={length:1.8,loop:'once',keys:{
 body:P([[0,0,0,0],[.4,0,-3,1],[.85,0,-4.5,2],[1,0,2,-1],[1.5,0,1,-1],[1.8,0,0,0]]),
 torso:R([[0,0,0,0],[.4,-30,0,0],...shake(.5,.85,6,(k,s)=>[-38,0,s*3]),[1,30,0,0],...shake(1.1,1.5,8,(k,s)=>[30,s*5,s*4]),[1.8,0,0,0]]),
 head:R([[0,0,0,0],[.4,-20,0,0],[.85,-30,0,0],[1,38,0,0],...shake(1.1,1.5,8,(k,s)=>[36,s*14,s*6]),[1.8,0,0,0]]),
 core:Sc([[0,1],[.4,.8],[.85,.6],[1,2.2],[1.2,1.6],[1.35,2],[1.5,1.7],[1.8,1]]),
 ...stance([[0,0,0],[.4,14,14],[.85,16,18],[1,2,4],[1.5,4,6],[1.8,0,0]]),
 ...jaws([[0,0],[.85,-12],[1,60],[1.15,50],[1.3,62],[1.5,52],[1.8,0]])}};
// burnt out, over and over: it drags itself low to the ground, its core shrunk and dead, jaws hanging
const drag=(t,x,z)=>[t,x,0,z];
const crawlLeg=(side,front,phase)=>{const keys=[0,.6,1.2,1.8,2.4].map((t,i)=>{const lift=(i+phase)%4==0?1:0,swing=[14,5,-5,-14][(i+phase)%4];return drag(t,(front?24:-24)*.55+swing,side*(30-lift*8))});return keys};
const crawl=(front,left,phase)=>{const n=`leg_${front?'front':'back'}_${left?'left':'right'}`,s=left?-1:1,k=crawlLeg(s,front,phase);return{[n]:R(k),[n+'_lower']:R(k.map(([t,x,,z])=>[t,-x*.9,0,-z*1.1]))}};
m.anims.burnout={length:2.4,loop:'loop',keys:{
 body:{...P([[0,0,-6,1],[.6,.8,-6.8,0],[1.2,0,-6,1],[1.8,-.8,-6.8,0],[2.4,0,-6,1]]),...R([[0,0,0,3],[.6,0,4,0],[1.2,0,0,-3],[1.8,0,-4,0],[2.4,0,0,3]])},
 torso:R([[0,-38,0,6],[.6,-46,5,2],[1.2,-38,0,-6],[1.8,-46,-5,-2],[2.4,-38,0,6]]),
 head:R([[0,-6,0,-18],[.6,-20,8,-14],[1.2,-8,0,14],[1.8,-20,-8,18],[2.4,-6,0,-18]]),
 core:Sc([[0,.35],[.6,.28],[1.2,.35],[1.8,.28],[2.4,.35]]),
 ...crawl(true,true,0),...crawl(true,false,2),...crawl(false,true,3),...crawl(false,false,1),
 ...jaws([[0,30],[.6,36],[1.2,28],[1.8,36],[2.4,30]])}};
// the core catches: it snaps upright and throws itself open
m.anims.relight={length:1,loop:'once',keys:{
 body:P([[0,0,-6,1],[.25,0,2,-1],[.6,0,1,0],[1,0,0,0]]),
 torso:R([[0,-38,0,0],[.25,30,0,0],...shake(.35,.7,6,(k,s)=>[24-k*14,0,s*3]),[1,0,0,0]]),
 head:R([[0,-10,0,-14],[.25,36,0,0],[.6,20,0,0],[1,0,0,0]]),
 core:Sc([[0,.35],[.25,2.3],[.45,1.6],[.6,1.9],[1,1]]),
 ...stance([[0,30,30],[.25,0,4],[.6,6,8],[1,0,0]]),
 ...jaws([[0,30],[.25,60],[.6,44],[1,0]])}};
finish(m,{box:[11,31],strikes:{headbutt:.5,cataclysm:2,pulse:1.5,lunge:1.5,magma_breath:1.5,ember_spit:1,fissure:1.5,enrage:1,relight:.25}});
