// The brother in the robe: a shadow of Frater 474 with his folds, hood and sleeves, coming apart in strips and
// threads from the ground up. A model of its own, on the same bone and animation names as far as he has them, to be
// played late. A stage is the number of blows he has taken: whole_<n>_, torn_<n>_ and veil_ bones are shown by
// stage (entity/Frater.java). node frater_474_brother.mjs writes the game files (name: frater_brother).
import{realpathSync}from'node:fs';
import{fileURLToPath}from'node:url';
import{Model,sh,h2,strut,at,ship,slit}from'./frater_474_lib.mjs';
import{out,seedOf,wax,LIGHT,DIM,VOID,L,V,A_,ONE,NONE,GLIDE,wave,once,away,back,come,GESTURE,SPAWN,HURT,WEAK,PHASE,FALL,DEATH,slow}from'./frater_474.mjs';
const NIGHT=[31,34,52],INK=[9,10,18];
/** Folded shadow cloth; `tear` eats it from below in upright strips of unequal length, down to single threads. */
const shade=({tear=0,k=1,inner}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length*5;return(x,y)=>{
 if(tear&&f=='down')return[0,0,0,-1];
 if(tear){const len=Math.floor(h*tear*(.25+.75*h2(x*7+s,3))),end=h-len;if(y>=end&&!(h2(x+s,11)<.34&&y<end+len*.8))return[0,0,0,-1]}
 if(f==inner)return[...VOID,0];
 const p=((x+Math.floor(Math.sin(y*.19+s)*1.2+.5)+s)%4+4)%4;let col=sh(NIGHT,[1.5,1.08,.62,.9][p]*k);if(h2(x*3+s,y>>1)<.12)col=sh(col,.75);
 if(p==0&&(y+s)%13<5&&h2(s,x)<.3)return[...sh(DIM,.55),.45];return out(col,f,.1)}};
const veil=(f,w,h,r,c)=>(x,y)=>{if(y>h-1-Math.floor(h2(x,5)*7))return[0,0,0,-1];if(f=='north'&&y>=4&&y<6&&(x==1||x==2||x==w-3||x==w-2))return[13,34,40,1];
 return out(sh([70,76,94],[1.05,.92,1,.82][x%4]*(1-.45*y/h)),f,.2)};
/** The veil after `bite` blows too many: slashed, ragged higher up, and in the end one eye. */
const worn=bite=>(f,w,h,r,c)=>{const p=veil(f,w,h,r,c);return(x,y)=>{if(!bite)return p(x,y);
 if(y>h-1-Math.floor(h2(x,9)*(3+bite*2))||x==(bite>1?4:2)&&y>(bite>1?5:7)||bite>1&&x==1&&y>5||bite>1&&x>3&&y<3&&h2(x,y)<.6)return[0,0,0,-1];
 const q=p(x,y);return bite>1&&q[3]==1&&x>w/2?[...INK,0]:q}};
const m=new Model('frater_474_brother',256,128,475);
const B=(n,p,v)=>m.bone(n,p,v),C=(b,p,s,mat,o)=>at(m,b,p,s,mat,o),S=(b,a,z,th,mat,name,dz)=>strut(m,b,a,z,th,mat,name,dz);
const lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)};
B('root',null,[0,0,0]);B('hips','root',[0,27,0]);
const LOST=[[0,7,9],[1,5],[3,4,8]];
[36,66,97,128,160,200,232,263,294,324].forEach((a,i)=>{const dx=-Math.sin(a*Math.PI/180),dz=-Math.cos(a*Math.PI/180),sq=dz>0?.9:.7,P=(rad,y)=>[dx*rad,y,dz*rad*sq];
 const slab=(b,p,q,w,mat)=>{const h=Math.round(Math.hypot(...q.map((v,k)=>v-p[k])))+1;C(b,lerp(p,q,.5),[w,h,1],mat,{rot:[Math.atan2(Math.hypot(q[0],q[2])-Math.hypot(p[0],p[2]),p[1]-q[1])*180/Math.PI,a,0],name:'fold'})};
 B('skirt'+i,'hips',P(5.8,28));B('hem'+i,'skirt'+i,P(7.6,15));
 slab('skirt'+i,P(5.8,28),P(7.6,15),6,shade({k:i%2?.85:1,inner:'south'}));
 const n=LOST.findIndex(l=>l.includes(i))+1,on=n?B('whole_'+n+'_hem'+i,'hem'+i,P(7.6,15))&&'whole_'+n+'_hem'+i:'hem'+i;
 slab(on,P(7.6,15.5),P(10+i%3,1+(i*5)%4),6,shade({tear:.85,k:i%2?.85:1,inner:'south'}));
 // where a length is gone, one thread of it stays
 if(n){B('torn_'+n+'_hem'+i,'hem'+i,P(7.6,15));S('torn_'+n+'_hem'+i,P(7.6,15.5),P(9+i%2,3+(i*3)%7),1,shade({tear:.2,k:1.5}),'torn_hem'+i)}});
B('torso','root',[0,27,0]);B('mantle','torso',[0,39,0]);C('torso',[0,33,0],[11,13,7],shade());C('torso',[0,28,0],[12,2,8],shade({k:.7}));
C('mantle',[0,36.5,4],[15,9,2],shade({tear:.3,k:.9}),{rot:[-6,0,0],name:'mantle'});
B('whole_1_flap','mantle',[9,38,0]);B('torn_1_flap','mantle',[9,38,0]);C('torn_1_flap',[9,36.5,0],[1,4,7],shade({tear:.95,k:1.4}),{rot:[0,0,16],name:'torn_flap'});
for(const s of[-1,1]){C('mantle',[s*7.4,38,0],[5,2,9],shade(),{rot:[0,0,s*-28],name:'mantle'});C(s>0?'whole_1_flap':'mantle',[s*9,35,0],[1,7,8],shade({tear:.6}),{rot:[0,0,s*16],name:'mantle'});
 C('mantle',[s*4.8,36,-4],[5,7,1],shade({tear:.4,k:.85}),{rot:[0,0,s*-12],name:'mantle'})}
// the hood: a real hollow, and the cloth set back inside it
B('look','torso',[0,41,0]);B('head','look',[0,41,0]);C('head',[0,45.5,4.6],[11,12,2],shade());C('head',[0,45,2.6],[9,11,1],shade({k:.3}),{name:'hollow'});
B('whole_3_hood','head',[0,45,0]);B('torn_3_hood','head',[0,45,0]);
C('torn_3_hood',[5.2,49,-.4],[2,5,10],shade({tear:.9,inner:'west'}),{rot:[0,0,4],name:'torn_hood'});S('torn_3_hood',[4.9,50.6,-5.6],[5.6,45,-5.4],1,shade({k:1.7}),'torn_rim');
for(const s of[-1,1]){const on=s>0?'whole_3_hood':'head';C(on,[s*5.2,45.5,-.4],[2,12,10],shade({inner:s<0?'east':'west'}),{rot:[0,0,s*4]});C('head',[s*3,52,-.4],[6,2,11],shade(),{rot:[0,0,s*-24]});
 S(on,[s*4.8,39,-5.6],[s*4.9,50.6,-5.6],1,shade({k:1.7}),'rim');S('head',[s*4.9,50.6,-5.6],[0,53.6,-6.2],1,shade({k:1.7}),'rim')}
S('head',[0,52,-1],[0,53,4],4,shade(),'peak',5);S('head',[0,53,4],[0,50,8],3,shade(),'peak',4);S('head',[0,50.5,7.5],[0,43,7],2,shade(),'peak',2);
B('cloth','head',[0,49.5,-2.5]);
for(const[n,h,bite]of[['veil_full',15,0],['veil_mid',13,1],['veil_last',11,2]]){B(n,'cloth',[0,49.5,-2.5]);C(n,[0,49.5-h/2,-2.5],[7,h,1],worn(bite),{name:n})}
// arms and bell sleeves, on the same joints as his
const ARM={right:{Sh:[7,38,0],E:[13,30,-1],W:[11.5,35,-10]},left:{Sh:[-7,38,0],E:[-12.5,28.5,-2],W:[-10,27.5,-11]}};
for(const[n,A]of Object.entries(ARM)){const{Sh,E,W}=A,d=W.map((v,i)=>v-E[i]),yaw=Math.atan2(d[0],d[2])*180/Math.PI,side=nz([d[2],0,-d[0]]);
 B('arm_'+n,'torso',Sh);B('forearm_'+n,'arm_'+n,E);B('hand_'+n,'forearm_'+n,W);
 S('arm_'+n,Sh,lerp(Sh,E,1.1),4,shade(),'upper',5);S('forearm_'+n,E,W,3,shade({k:.7}),'fore',3);
 [[.2,8],[.52,13],[.84,18]].forEach(([t,D],i)=>{const p=lerp(E,W,t),off=2+i*1;
  const lost=i?(n=='left'?1:2):0,on=lost?'whole_'+lost+'_sleeve_'+n+i:'forearm_'+n;
  if(lost){B(on,'forearm_'+n,E);const t='torn_'+lost+'_sleeve_'+n+i;B(t,'forearm_'+n,E);S(t,[p[0],p[1]+1,p[2]],[p[0]+side[0],p[1]-6-i*2,p[2]+side[2]],1,shade({tear:.2,k:1.5}),t)}
  for(const q of[-1,1]){const x=p.map((v,k)=>v+side[k]*off*q);x[1]=p[1]+2-D/2;C(on,x,[1,D,4],shade({tear:.45,inner:q>0?'west':'east'}),{rot:[0,yaw,0],name:'sleeve'})}
  C(on,[p[0],p[1]+2.3,p[2]],[Math.round(off*2),1,4],shade(),{rot:[0,yaw,0],name:'sleeve_top'})});
 const f=n=='right'?nz([0,1,-.25]):nz([.2,0,-1]),across=n=='right'?[1,0,0]:[1,0,.2];
 const hand=n=='right'?B('whole_3_hand','hand_right',W)&&'whole_3_hand':'hand_left';S(hand,W,W.map((v,i)=>v+f[i]*3),3,wax(.34),'palm',1);
 for(let i=0;i<3;i++){const base=W.map((v,k)=>v+f[k]*3+across[k]*(i-1)*1.2);S(hand,base,base.map((v,k)=>v+f[k]*(6-Math.abs(i-1))+across[k]*(i-1)*.7),1,wax(.36),'finger')}}
// a rent in the chest, frayed at its edge
const rent=(f,w,h)=>(x,y)=>{const d=Math.abs(x-(w-1)/2-Math.sin(y*.9)*.6)/(w/2)+Math.abs(y-(h-1)/2)/(h/2);return d>1.2?[0,0,0,-1]:d>.75?[...sh(NIGHT,2.1),0]:[...VOID,0]};
B('torn_1_chest','torso',[0,33,0]);C('torn_1_chest',[-2,34,-3.6],[6,9,0],rent,{name:'rent'});
// One torn slit of light for each blow, to be counted from far off and in the dark: a long one across the chest, a steep
// one low in the robe on the other side, a short jagged one in the hood. Front and back; arms and sleeves cover the sides.
for(const[n,on,x,y,front,back,size,line]of[
 [1,'torso',-2,34,-4.7,5.7,[8,8],[[1,1.2],[3.4,2.7],[4.3,4.8],[7,6.9]]],
 [2,'hips',5,14,-6.5,8,[5,10],[[3.1,.9],[2.2,3.6],[2.9,5.6],[1.9,9.1]]],
 [3,'head',2.5,49,-6.8,6.2,[6,5],[[.8,3.9],[2.5,2.4],[3,2.8],[5.3,1]]]]){const b='torn_'+n+'_light';B(b,on,[x,y,0]);
 // the one behind the hood sits lower, or the bowed head would show it over its own top
 for(const z of[front,back]){C(b,[n==3&&z==back?0:x,n==3&&z==back?y-4:y,z],[...size,0],slit(LIGHT,line,.72),{name:'tear'});m.bones.find(q=>q.name==b).cubes.at(-1).px=3}}
B('torn_2_chest','torso',[0,33,0]);C('torn_2_chest',[1.5,33,-3.6],[5,8,0],rent,{name:'rent'});B('torn_3_chest','torso',[0,33,0]);C('torn_3_chest',[-2.5,31,-3.7],[4,9,0],rent,{name:'rent'});
// loose threads that hang from him
[[-6,28,2],[6,28,2],[-6,28,-2],[6,28,-2],[-3,28,4],[3,28,4]].forEach(([x,y,z],i)=>{B('thread'+i,'hips',[x,y,z]);S('thread'+i,[x,y,z],[x*1.5,y-13-(i*5)%8,z*1.8],1,shade({tear:.3,k:1.3}),'thread')});

const idle={};idle.root={p:wave(L,[0,.6,0],1,.5)};
for(let i=0;i<10;i++){idle['skirt'+i]={r:wave(L,[.8,0,.8],2,i*.07)};idle['hem'+i]={r:wave(L,[2,0,2],2,i*.07-.2)}}
for(let i=0;i<6;i++)idle['thread'+i]={r:wave(L,[3,0,3],1,i*.17)};
const walk={root:{p:wave(GLIDE.len,[0,.3,0],1).map(([t,v])=>[t,[0,GLIDE.up+v[1],0]])},torso:{r:[[0,[-4,0,0]],[GLIDE.len,[-4,0,0]]]}};
for(let i=0;i<10;i++){walk['skirt'+i]={r:wave(GLIDE.len,[.8,0,.4],1,i*.08).map(([t,v])=>[t,[v[0]-4,0,v[2]]])};walk['hem'+i]={r:wave(GLIDE.len,[2,0,1],1,i*.08-.2).map(([t,v])=>[t,[v[0]-6,0,v[2]]])}}
for(let i=0;i<6;i++)walk['thread'+i]={r:wave(GLIDE.len,[3,0,2],1,i*.17).map(([t,v])=>[t,[v[0]-9,0,v[2]]])};
const watched={root:{p:[[0,[0,0,0]],[1,[0,0,0]]]}};
// gone and there again as he is, but from the threads up, the empty face last
const vanish={},appear={};
for(let i=0;i<6;i++){vanish['thread'+i]=away(0,.16,[.2,.6,.2]);appear['thread'+i]=back(.36,.6,[.2,.6,.2])}
vanish.hips=away(.08,.38);vanish.mantle=away(.18,.44);vanish.arm_left=away(.14,.4);vanish.arm_right=away(.14,.4);vanish.torso=away(.44,.68);
appear.torso=back(.1,.22);for(const b of['mantle','arm_left','arm_right','hips'])appear[b]=back(.24,.36);
// ---- struck: three blows, each leaving him lower and more torn, then he comes apart for a while
const SLUMP=[0,1,2,3].map(n=>({'torso.r':[[0,-7,-12,-18][n],0,[0,2,-3,4][n]],'torso.p':[0,[0,-1,-2,-3.5][n],0],'head.r':[[0,-5,-10,-20][n],0,[0,5,-7,14][n]],
 'arm_right.r':[[0,-3,-9,-18][n],0,0],'arm_left.r':[[0,-2,-6,-14][n],0,0],'forearm_left.r':[[0,0,-10,-24][n],0,0]}));
const plus=(a,b)=>a.map((v,i)=>+(v+b[i]).toFixed(3));
const posed=(keys,len,n)=>{const out={...keys};for(const[k,v]of Object.entries(SLUMP[n])){const[b,c]=k.split('.'),ks=out[b]?.[c]??[[0,[0,0,0]],[len,[0,0,0]]];out[b]={...out[b],[c]:ks.map(([t,w])=>[t,plus(w,v)])}}return out};
export const STRUCK=.5,BREAK=1.2,RETURN=1.5;
/** One blow on the way from stage n-1's pose to stage n's: what was asked of each part, over that. */
const blow=n=>{const o={},go=(k,knock,from=[0,0,0],to=from)=>{const[b,c]=k.split('.');(o[b]??={})[c]=[[0,from],[.06,plus(to,knock)],[.2,plus(to,knock.map(v=>v*.6))],[.34,plus(to,knock.map(v=>v*-.2))],[STRUCK,to]]};
 const K={'torso.r':[5+n*3,n*4*(n==2?-1:1),0],'torso.p':[0,0,1+n],'head.r':[n*5,0,(n==2?-1:1)*(6+n*5)],'arm_right.r':[14+n*6,0,8*n],'arm_left.r':[10+n*4,0,-6*n],'forearm_left.r':[0,0,0]};
 for(const k in K)go(k,K[k],SLUMP[n-1][k],SLUMP[n][k]);
 go('root.p',[0,n>2?-3:0,1.5*n]);for(let i=0;i<10;i++){go('skirt'+i+'.r',[4*n,0,(i%2?2:-2)*n]);go('hem'+i+'.r',[7*n,0,(i%3-1)*4*n])}
 for(let i=0;i<6;i++)go('thread'+i+'.r',[14*n,0,(i%2?8:-8)*n]);go('cloth.r',[-8-n*6,0,(n==2?-3:3)*n]);return o};
// comes apart: the lengths of the robe swing out and go thin, the body slides one way and the head the other, the veil last
const drift=(a,b,p,end,len=BREAK)=>({p:[[0,[0,0,0]],[a,[0,0,0]],[b,p],[len,p]],s:[[0,ONE],[a,ONE],...(end?[[+(b-.1).toFixed(3),end]]:[]),[b,NONE],[len,NONE]]});
const broken=(()=>{const o=posed({},BREAK,3),add=(b,v)=>o[b]={...o[b],...v},slide=(b,a,z,p,end)=>{const d=drift(a,z,p,end),base=o[b]?.p?.[0][1]??[0,0,0];add(b,{p:d.p.map(([t,v])=>[t,plus(base,v)]),s:d.s})};
 for(let i=0;i<10;i++){const a=i*36*Math.PI/180;add('skirt'+i,{r:[[0,[0,0,0]],[.3,[Math.cos(a)*30,0,Math.sin(a)*30]],[BREAK,[Math.cos(a)*30,0,Math.sin(a)*30]]]});slide('skirt'+i,.1+(i*7%10)*.03,.55+(i*7%10)*.03,[-Math.sin(a)*7,-4,-Math.cos(a)*7],[.1,1,.1])}
 slide('mantle',.15,.6,[-6,1,2]);slide('arm_right',.2,.65,[7,-3,0]);slide('arm_left',.25,.7,[-7,-6,0]);slide('torso',.55,.95,[4,2,0],[.05,1,1]);
 slide('head',.65,1.05,[-7,1,0],[1,.05,1]);for(let i=0;i<6;i++)add('thread'+i,drift(.3+i*.05,.7+i*.05,[0,-14,0]));return o})();
const gone={root:{s:[[0,NONE],[1,NONE]]}};
// back: threads first, then the pieces slide together from where they went, the face last
const gather=(a,b,p,from=[.1,1,.1])=>({p:[[0,p],[a,p],[b,[0,0,0]],[RETURN,[0,0,0]]],s:[[0,NONE],[a,NONE],[round3((a+b)/2),from],[b,ONE],[RETURN,ONE]]});
function round3(v){return+v.toFixed(3)}
const returned={};for(let i=0;i<6;i++)returned['thread'+i]=gather(.02+i*.03,.35+i*.03,[0,-10,0],[.2,.6,.2]);
for(let i=0;i<10;i++){const a=i*36*Math.PI/180;returned['skirt'+i]=gather(.25+(i*3%10)*.03,.7+(i*3%10)*.03,[-Math.sin(a)*6,0,-Math.cos(a)*6])}
returned.torso=gather(.5,.9,[4,0,0],[.05,1,1]);returned.mantle=gather(.75,1.05,[-5,0,0]);returned.arm_right=gather(.85,1.15,[6,0,0]);returned.arm_left=gather(.9,1.2,[-6,0,0]);returned.head=gather(1.1,1.42,[0,4,0],[1,.05,1]);
broken.torn_2_light=drift(.3,.55,[0,0,0]);returned.torn_2_light=come(RETURN,.55,.8,[.2,.6,.2]);
/** Bones that only some stages show: [prefix, first, last]. The same is in the look's line in entity/Bosses. */
export const STAGES=[['whole_1_',0,0],['whole_2_',0,1],['whole_3_',0,2],['torn_1_',1],['torn_2_',2],['torn_3_',3],['veil_full',0,0],['veil_mid',1,2],['veil_last',3]];
const has=A=>Object.fromEntries(Object.entries(A).filter(([b])=>m.bones.some(x=>x.name==b)));
m.anims={idle:{length:L,loop:'loop',keys:idle},watched:{length:1,loop:'loop',keys:watched},walk:{length:GLIDE.len,loop:'loop',keys:walk},
 vanish:{length:V,loop:'hold',keys:vanish},appear:{length:A_,loop:'once',keys:appear},gesture:{length:4,loop:'once',keys:has(GESTURE)}};

// arrival from the threads up; hurt in the veil alone; weak, hanging lower; the veil drawn in at a change of phase;
// in death the strips settle and the veil stays standing a moment longer than what it hung in
const hold=(len,v)=>[[0,v],[len,v]],spawn={},weak={},death={};
for(let i=0;i<6;i++)spawn['thread'+i]=come(SPAWN,.1+i*.05,.7+i*.05,[.2,.6,.2]);
spawn.hips=come(SPAWN,.6,1.5);spawn.mantle=come(SPAWN,1.4,1.9);spawn.arm_left=come(SPAWN,1.7,2.15);spawn.arm_right=come(SPAWN,1.8,2.25);spawn.torso=come(SPAWN,1.1,1.6);spawn.cloth=come(SPAWN,2.2,SPAWN,[1,.6,1]);
const hurt={cloth:{r:[[0,[0,0,0]],[.1,[-11,0,0]],[.25,[5,0,0]],[HURT,[0,0,0]]]}};
weak.torso={r:hold(WEAK,[-12,0,0]),p:hold(WEAK,[0,-2,0])};weak.head={r:wave(WEAK,[1,0,0],1).map(([t,v])=>[t,[-20+v[0],0,8]])};
weak.arm_right={r:hold(WEAK,[-40,0,-8])};weak.arm_left={r:hold(WEAK,[-24,0,6])};weak.forearm_right={r:hold(WEAK,[-60,0,0])};weak.forearm_left={r:hold(WEAK,[-30,0,0])};
const phase={cloth:{r:[[0,[0,0,0]],[.2,[0,0,0]],[.45,[-9,0,0]],[1,[-9,0,0]],[PHASE,[0,0,0]]]},head:{r:[[0,[0,0,0]],[.6,[0,0,0]],[1.1,[0,0,-14]],[PHASE,[0,0,0]]]}};
const sink=(a,b,dy,k)=>({p:[[0,[0,0,0]],[a,[0,0,0]],[b,[0,dy,0]],[FALL,[0,dy,0]]],s:[[0,ONE],[a,ONE],[b,k],[FALL,k]]});
death.hips=sink(.1,.55,-24,[1.1,.1,1.1]);death.torso=sink(.16,.6,-27,[1,.12,1]);
for(let i=0;i<6;i++)death['thread'+i]=away(.1,.4,[.2,.6,.2],FALL);
death.arm_left=away(.12,.45,[.3,.6,.3],FALL);death.arm_right=away(.12,.45,[.3,.6,.3],FALL);death.mantle=away(.15,.5,[1,.3,1],FALL);
// the torso sinks, the head is under it: held up against that so that the face stays where it was
death.head={s:[[0,ONE],[.16,ONE],[.6,[1,8,1]],[.78,[.05,8,1]],[FALL,NONE]],p:[[0,[0,0,0]],[.16,[0,0,0]],[.6,[0,13,0]],[FALL,[0,13,0]]]};
Object.assign(m.anims,{spawn:{length:SPAWN,loop:'once',keys:spawn},hurt:{length:HURT,loop:'once',keys:hurt},weak:{length:WEAK,loop:'loop',keys:weak},
 phase:{length:PHASE,loop:'once',keys:phase},death:{length:DEATH,loop:'hold',keys:slow(death)}});
for(const n of[1,2,3])Object.assign(m.anims,{['idle_'+n]:{length:L,loop:'loop',keys:posed(idle,L,n)},['walk_'+n]:{length:GLIDE.len,loop:'loop',keys:posed(walk,GLIDE.len,n)},['hurt_'+n]:{length:STRUCK,loop:'once',keys:blow(n)}});
// in death the torso sinks with the head on it: the head is held where it was and at its own height at every moment,
// then left standing, thins and is gone
{const D=m.anims.death.keys,y=(ks,t)=>{const i=ks.findIndex(k=>k[0]>t),[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]];return a===z?a[1][1]:a[1][1]+(z[1][1]-a[1][1])*(t-a[0])/(z[0]-a[0])},
  s=[],p=[];for(let t=0;t<1.65;t+=.1){const k=+t.toFixed(2),sy=y(D.torso.s,k),py=y(D.torso.p,k);s.push([k,[1,+(1/sy).toFixed(3),1]]);p.push([k,[0,+((14-py-14*sy)/sy).toFixed(2),0]])}
 const end=s.at(-1)[1],at=p.at(-1)[1];D.head={s:[...s,[1.7,end],[2.5,[.05,end[1],1]],[2.85,NONE],[DEATH,NONE]],p:[...p,[DEATH,at]]}}
Object.assign(m.anims,{break:{length:BREAK,loop:'hold',keys:broken},gone:{length:1,loop:'loop',keys:gone},return:{length:RETURN,loop:'once',keys:returned}});
m.pack();m.id='frater_brother';
export default m;
if(realpathSync(process.argv[1])==fileURLToPath(import.meta.url))ship(m);
