// DRAFT for #39: the Sleeping God, a sleeping being that hangs from its broken halo by red threads.
import{Model,stone,stamp,wave}from'./kit.mjs';
import{rim,habit,orphrey,rusted,limb,HOTR,RED,sides,strut,packed,write,tie,follow,find,lowest}from'./evoker_lib.mjs';
/** Rounds a box by paint: each face darkens softly toward its sides and bottom. */
const soft=(c,g)=>(f,w,h,r)=>(x,y)=>{const u=w>1?x/(w-1)*2-1:0,v=h>1?y/(h-1)*2-1:0,k=(f=='down'?.74:1)*(1-.12*u**4-.05*v**4-.06*Math.max(0,v))*(.985+r()*.03);return[c[0]*k,c[1]*k,c[2]*k,f=='down'?0:g]};
const SKIN=[188,176,167],face_=soft(SKIN,.34),line=soft([112,90,92],.2),mouth=soft([158,134,132],.26),dried=soft([104,32,30],.3),veil=soft([104,92,100],.22);
/** A closed lid: swollen above, and one soft shadow that sags in the middle, as on a sleeper. */
const lid=(f,w,h,r)=>{const p=soft(SKIN,.34)(f,w,h,r);return(x,y)=>f=='north'&&y==h-1?[160,142,140,.26]:p(x,y)};
const lash=soft([78,58,66],.16);
/** Skin that has been stretched and has slept: tendons down it, creases across, and veins that run and branch. */
const drawn=(base,g,veins=1)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,x)=>[1.1,.92,1.02,.86][x%4]),cr=[...Array(h)].map(()=>r()<.2),vein=new Set();
 for(let n=0;n<Math.round(veins*w*h/30);n++){let x=Math.floor(r()*w),y=Math.floor(r()*h);for(let i=0;i<3+r()*h/2&&y<h;i++){vein.add(y*w+Math.max(0,Math.min(w-1,x)));y++;if(r()<.4)x+=r()<.5?-1:1}}
 return(x,y)=>{let k=col[x],c=base;if(vein.has(y*w+x)){c=[128,104,120];k=1}else if(cr[y]&&(x+y)%4)k*=.76;else if(cr[y-1])k*=1.1;if(y==0)k*=1.1;if(y==h-1&&h>2)k*=.8;if(f=='down')k*=.72;return[c[0]*k,c[1]*k,c[2]*k,f=='down'?0:g]}};
const skin=drawn([174,162,152],.34);
const lit_=(mat,g)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);return[v[0],v[1],v[2],Math.max(v[3],g)]}};
const cloth=(c,g)=>(f,w,h,r)=>(x,y)=>{const k=(f=='down'||f=='up'?.72:1)*(.97+r()*.06);return[c[0]*k,c[1]*k,c[2]*k,g]};
const robe=lit_(habit([80,58,72]),.18),robe2=lit_(habit([62,46,62]),.18),hemmed=lit_(habit([74,54,68],{trim:[150,116,70]}),.18),lit=lit_(orphrey([86,52,68],[176,140,88]),.34),warm=cloth([160,118,78],.76),haloLit=cloth([112,90,88],.42);
const gilt=lit_(rusted([160,124,68]),.25),iron=lit_(rusted([70,60,62]),.1),ironD=lit_(rusted([52,46,54]),.08),red=lit_(habit([120,26,32]),.3),
 gem=(f,w,h,r)=>(x,y)=>[...((x+y)%2?HOTR:RED),1];
const socket=soft([60,20,22],.5);

/** A limb or fold through points, its section changing from joint to joint. */
export function tube(m,bone,pts,secs,mat,name,o={}){for(let i=0;i<pts.length-1;i++){const a=pts[i],b=pts[i+1],v=b.map((x,k)=>x-a[k]),l=Math.hypot(...v)||1,e=b.map((x,k)=>x+v[k]/l*.6),s=secs[Math.min(i,secs.length-1)];
 strut(m,typeof bone=='function'?bone(a,b):bone,a,e,Array.isArray(s)?s:[s,s],mat,name,o)}}
const lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
/** A robe piece: a curve through points, narrowing along it. Below CUT it belongs to the hem bone, which can lie down. */
const CUT=47;
export function fold(m,bone,pts,widths,mat,{side,hem,o,cut=CUT}={}){const P=[],W=[];for(let i=0;i<pts.length-1;i++)for(const t of[0,.5]){P.push(lerp(pts[i],pts[i+1],t));W.push(Math.max(1,Math.round(widths[i]+(widths[i+1]-widths[i])*t)))}
 P.push(pts.at(-1));tube(m,hem?(a,b)=>(a[1]+b[1])/2<cut?hem:bone:bone,P,W.map(w=>side?[1,w]:[w,1]),mat,'robe',o);
 // the ends that hang lowest carry what is left of a worked hem
 if(hem&&W[0]>4)tube(m,hem,P.slice(-3),[side?[1,W.at(-3)+1]:[W.at(-3)+1,1]],hemmed,'hem_band',{inflate:-.3})}

/** An open hand, palm to the viewer. Every finger is a bone, to move as in a dream. */
function openHand(m,n,w,s){const hand='hand_'+n,d=[s*.33,-.944,0],side=[-d[1],d[0],0],at=(a,b,z=0)=>w.map((v,i)=>v+d[i]*a+side[i]*b+(i==2?z:0));
 m.cube(hand,[w[0]-1.5,w[1]-1.5,w[2]-1.5],[3,3,3],skin,{name:'wrist',inflate:-.2,rot:[0,0,s*18]});tube(m,hand,[w,at(5,0,-.4)],[[4,2]],skin,'palm');
 for(let i=0;i<4;i++){const k=i-1.5,len=[8,10,11,9][s<0?i:3-i],base=at(4.6,k*1.1,-.4),b=`finger_${i}_${n}`;m.bone(b,hand,base);tube(m,b,[base,at(4.5+len*.55,k*2,-.9),at(4.5+len,k*2.5,-2.8)],[[1,1]],skin,'finger')}
 tube(m,hand,[at(1,-s*1.8),at(4,-s*4.2,-1),at(7,-s*5,-2.4)],[[1,1]],skin,'thumb')}

/** The head: one large box for the face, the back of the skull and the jaw. Lids are bones. */
function head(m,P,rot){m.bone('look','torso',P).bone('head','look',P,rot);const[x,y,z]=P;
 const H=(dx,dy,dz,s,mat,name,o={},b='head')=>m.cube(b,[x+dx,y+dy,z+dz],s,mat,{name,...o});
 H(-3.5,-.5,-5.5,[7,10,9],face_,'skull');H(-4.5,.5,-5.2,[9,8,7],face_,'skull_side');H(-2.5,9,-3.8,[5,1,6],face_,'crown',{rot:[-5,0,0]});H(-4,1.5,1,[8,7,6],face_,'back_skull',{rot:[12,0,0],inflate:-.1});H(-3,2.5,6,[6,5,2],face_,'occiput',{rot:[12,0,0]});
 H(-2.5,-3,-5.2,[5,3,5],face_,'jaw',{inflate:.05});H(-1.5,-4,-5.25,[3,2,3],face_,'chin',{inflate:-.1});
 for(const s of[-1,1]){H(s*2.3-1.5,3.2,-5.4,[3,1,1],socket,'eye',{inflate:-.2});
  const b=s<0?'lid_left':'lid_right';m.bone(b,'head',[x+s*2.3,y+5.5,z-5.4]);H(s*2.3-2,2.8,-5.9,[4,3,1],lid,'lid',{inflate:-.22},b);
  tube(m,b,[[.7,3.6],[1.6,3.12],[3,3.12],[3.9,3.6]].map(([a,h])=>[x+s*a,y+h,z-5.95]),[[1,1]],lash,'lash',{inflate:-.34});}
 H(-.5,1.2,-6,[1,4,1],face_,'nose',{rot:[-5,0,0],inflate:-.05});H(-1,.8,-6.1,[2,1,1],face_,'nose_tip',{inflate:-.12});
 H(-1,-1.7,-5.4,[2,1,1],mouth,'mouth',{inflate:-.2});
 tube(m,'head',[[2.9,2.6,-6],[3.2,.8,-5.75],[2.6,-1,-5.55],[2.7,-3,-5.4]].map(p=>[x+p[0],y+p[1],z+p[2]]),[[1,1]],dried,'dried_line',{inflate:-.36});
 // a thin wet veil clings to the back of the skull
 H(-2.5,3,7.6,[5,5,1],veil,'veil');
 for(const[a,b,c,w]of[[[-2,8,7],[-4,-2,8],[-3,-10,8],3],[[1,7,7.5],[0,-5,9],[-1,-13,11],5]])fold(m,'head',[a,b,c].map(p=>[x+p[0],y+p[1],z+p[2]]),[w,w-1,1],veil);}

/** Scales the model before it is packed: boxes are resized in whole pixels, not stretched. */
function grow(m,k){const K=v=>v.map(x=>x*k);for(const b of m.bones){b.pivot=K(b.pivot);for(const c of b.cubes){const at=c.from.map((v,i)=>(v+c.size[i]/2)*k),size=c.size.map(v=>Math.max(1,Math.round(v*k)));
  c.from=at.map((v,i)=>v-size[i]/2);c.pivot=K(c.pivot);c.size=size;c.inflate*=k}}for(const t of m.ties)t.at=K(t.at);return m}
const HEAD=[3,91.5,-2],HALO=[0,82,13],R=24;
function build(tw,th){const m=new Model('evoker_nether_star',tw,th,411);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,56,0]).bone('torso','body',[0,58,0]);
 // the trunk leans back as if carried, all of it under cloth
 tube(m,'body',[[0,52,-1],[0,60,0]],[[10,7]],robe,'hips');tube(m,'torso',[[0,59,0],[0,66,2]],[[8,6]],robe2,'waist');
 tube(m,'torso',[[0,65,1.5],[0,72,3],[0,79,5]],[[11,8],[14,9]],robe,'chest');
 for(const[,s]of sides){tube(m,'torso',[[0,79,5],[s*6,81,5],[s*9.5,77,5]],[[5,7],[4,5]],robe,'shoulder');
  // the halo's light lies on the shoulders
  tube(m,'torso',[[s*2.5,82.6,2.6],[s*6.4,83.4,2.6],[s*10,79,3]],[[1,3],[1,3]],haloLit,'halo_light',{inflate:-.15});}
 // long folds that catch the light
 fold(m,'torso',[[-5,80,0],[-3.6,70,-2.6],[-3,59,-3.4]],[2,2,2],lit);fold(m,'torso',[[3,78,-.4],[2,66,-3.2],[2.5,58,-3.6]],[1,1,1],lit);
 // a worked collar, a dull red stone on the breast and cords that hang from it
 for(const[,q]of sides){tube(m,'torso',[[0,77,-.2],[q*4,80,.2],[q*7.5,81.6,2]],[[2,1]],gilt,'collar',{inflate:.1});tube(m,'torso',[[q*1,73,-2.6],[q*2.2,64,-4],[q*2,57,-4.6]],[[1,1]],red,'cord',{inflate:-.15})}
 m.cube('torso',[-2,72,-3.4],[4,4,1],gilt,{name:'brooch',rot:[0,0,45]}).cube('torso',[-1,73,-3.9],[2,2,1],gem,{name:'gem',rot:[0,0,45]});
 tube(m,'torso',[[0,79,5],[.3,85.5,3.5],[2.3,90.5,0]],[[3,3],[3,3]],skin,'neck');head(m,HEAD,[-15,0,-21]);
 // long narrow legs pressed together, the toes pointing down
 for(const[n,s]of sides){const b='leg_'+n,h=[s*2.6,54,0],k=[s*1.7,39,-2-s*.7],a=[s*1.3,26,1],sh='shin_'+n;
  m.bone(b,'root',h).bone(sh,b,k);tube(m,b,[h,k],[[4,4]],skin,'thigh');m.cube(sh,[k[0]-2,k[1]-2,k[2]-2.2],[4,4,4],skin,{name:'knee',rot:[20,0,45],inflate:-.3});
  tube(m,sh,[k,a],[[3,3]],skin,'shin');tube(m,sh,[a,[a[0],22,2],[a[0],18.5,4]],[[3,3],[2,2]],skin,'foot')}
 // the first pair hangs open, away from the body, bent at elbow and wrist, thinner toward the hand
 for(const[n,s]of sides){const sh=[s*9,77.5,5],e=[s*(s>0?19:18),63,5],w=[s*(s>0?21:20),49.5,s>0?-2:-4],a='arm_'+n,f='forearm_'+n;
  m.bone(a,'torso',sh);tube(m,a,[sh,lerp(sh,e,.5).map((v,i)=>v+[s*1.2,.6,0][i]),e],[[4,4],[3,3]],skin,'upper');tube(m,a,[sh,lerp(sh,e,.45)],[[5,5]],robe,'sleeve');
  m.bone(f,a,e);tube(m,f,[e,lerp(e,w,.45).map((v,i)=>v+[s*.8,0,-.6][i]),w],[[3,3],[2,2]],skin,'forearm');m.cube(f,[e[0]-2,e[1]-2,e[2]-2],[4,4,4],skin,{name:'elbow',rot:[0,0,45],inflate:-.4});
  m.bone('sleeve_'+n,f,e);fold(m,'sleeve_'+n,[e,[e[0]+s*1,e[1]-10,e[2]+2],[e[0],e[1]-17,e[2]+3.5],[e[0]-s*1.5,e[1]-22,e[2]+2]],[5,4,3,2],robe2);
  m.bone('hand_'+n,f,w);openHand(m,n,w,s)}
 // the second pair rises outside the head, elbows above the crown, and comes down to hold it
 const M=m.matrix(find(m,'head')),H=p=>{const q=HEAD.map((v,i)=>v+p[i]);return[0,1,2].map(i=>M[i*4]*q[0]+M[i*4+1]*q[1]+M[i*4+2]*q[2]+M[i*4+3])};
 for(const[n,s]of sides){const b='cradle_'+n,f='cradle_fore_'+n,sh=[s*7,76,9],bow=[s*(s>0?18:16),89,10],e=s>0?[21,105,7]:[-17.5,108,7],w=H([s*8,5.5,1]),mid=[e[0]*.88,(e[1]+w[1])/2+1.5,2.5];
  m.bone(b,'torso',sh);tube(m,b,[sh,bow,e],[[4,4],[3,3]],skin,'upper');
  m.bone(f,b,e);tube(m,f,[e,mid,w],[[3,3],[2,2]],skin,'forearm');tube(m,f,[lerp(mid,w,.62),lerp(mid,w,.86)],[[3,3]],red,'wrist_cord',{inflate:-.1});m.cube(f,[e[0]-2,e[1]-2,e[2]-2],[4,4,4],skin,{name:'elbow',rot:[0,0,45],inflate:-.35});
  m.cube(f,[w[0]-1.5,w[1]-1.5,w[2]-1.5],[3,3,3],skin,{name:'wrist',rot:[0,0,s*20],inflate:-.35});tube(m,f,[w,H([s*6,4.5,.5])],[[2,3]],skin,'palm');
  for(const[from,mid,tip]of[[[6,6,0],[6,9,-1.5],[4.4,11.4,-2.5]],[[6,5,-.5],[5.8,6.4,-4],[4.4,7.2,-6]],[[6,4,-.5],[5.8,2.8,-3.8],[4.4,1.6,-5.8]],[[5.8,3,0],[5,0,-2.5],[3.6,-2,-4.5]]])
   tube(m,f,[from,mid,tip].map(p=>H([s*p[0],p[1],p[2]])),[[1,1]],skin,'finger')}
 // ---- one long torn robe in a few wide curved pieces; the lower ends are bones of their own
 for(const[n,p]of[['front',[0,60,-4]],['back',[0,62,5]],['left',[-5,60,1]],['right',[5,60,1]]]){m.bone('skirt_'+n,'body',p);m.bone('hem_'+n,'skirt_'+n,[p[0],CUT,p[2]])}
 const F=(n,pts,w,mat,o={})=>fold(m,'skirt_'+n,pts,w,mat,{hem:'hem_'+n,...o});
 F('front',[[-.5,69,-1.8],[0,57,-4],[-2,46,-4.6],[-5,38,-3]],[11,11,8,5],robe);
 F('front',[[-4,66,-3],[-4.5,52,-5.2],[-7,40,-4.4],[-7.5,32,-1],[-5.5,29,2]],[3,4,3,3,2],robe2);
 F('front',[[2.5,66,-2.8],[2,53,-5],[0,44,-5.6],[-2,37,-4]],[1,1,1,1],lit);
 F('back',[[0,80,8.6],[-.5,64,7],[-1,48,6],[-2,37,9],[-2,31,13]],[13,11,10,7,4],robe2);
 F('back',[[-3,44,7],[-6,33,11],[-8,25,16],[-6,20,20],[-3,20,22]],[5,4,3,3,2],robe2);
 F('left',[[-5,64,1],[-6,50,1.5],[-7,40,3],[-6,33,6],[-4,31,8]],[6,7,4,3,2],robe2,{side:true});
 F('right',[[5,66,2],[5.5,53,2],[5,42,4],[7,33,8],[6,28,12],[4,29,13]],[8,7,5,4,3,2],robe,{side:true});
 // ---- the broken halo, wider than the shoulders
 const C=HALO,on=(a,r=R)=>[C[0]+r*Math.cos(a*Math.PI/180),C[1]+r*Math.sin(a*Math.PI/180),C[2]];m.bone('halo','torso',C);
 for(let i=0;i<24;i++)if(![3,4,14].includes(i)){tube(m,'halo',[on(i*15),on((i+1)*15)],[[2,2]],i%3?ironD:iron,'ring');tube(m,'halo',[on(i*15,R-1.2),on((i+1)*15,R-1.2)],[[1,1]],warm,'ring_edge',{inflate:-.12})}
 for(const[a,l]of[[22,7],[100,9],[152,6],[318,5]])tube(m,'halo',[on(a),on(a+2,R+l)],[[1,1]],iron,'prong');
 // ---- the threads it hangs by
 const wrist=n=>find(m,'hand_'+n).pivot;
 [[180,'hand_left',wrist('left')],[0,'hand_right',wrist('right')],[145,'torso',[-9,79,6]],[35,'torso',[9,79,6]],[92,'torso',[1,86,6]],[115,'head',[HEAD[0]-4,HEAD[1]+9,HEAD[2]+2]],[240,'shin_left',[-1.6,27,1]],[292,'shin_right',[1.6,27,1]]]
  .forEach(([a,b,p],i)=>tie(m,'thread_'+i,'halo',on(a),b,p));
 m.bone('stole_left','torso',[-5,79,0]).bone('stole_right','torso',[5,79,0]).bone('book','body',[0,56,-6]).bone('cover_left','book',[0,56,-6]).bone('cover_right','book',[0,56,-6]);
 for(let i=0;i<9;i++)m.bone('chain_'+i,'body',[0,50,-4]);
 return grow(m,1.1)}

// ---- animation. Rough: idle, walk (gliding) and the weak state of #10.
export const rest=(len,v)=>[[0,v],[len,v]];
/** A slow swing around a base: amp at phase (turns), `beats` times in the length. */
export const sway=(len,base,amp,phase=0,beats=1)=>[...Array(17)].map((_,i)=>{const a=Math.sin((i/16*beats+phase)*2*Math.PI);return[+(len*i/16).toFixed(4),base.map((v,k)=>v+amp[k]*a)]});
function idle(){const L=8,S=(...a)=>({r:sway(L,...a)}),k={root:{p:sway(L,[0,0,0],[0,2,0])},torso:S([0,0,0],[1.6,0,0],0,2),head:S([0,0,0],[1.5,0,1.5],.2),halo:{p:sway(L,[0,0,0],[0,-.8,0],0,2),r:sway(L,[0,0,0],[0,0,2])},
  skirt_front:S([0,0,0],[2,0,0],.1),skirt_back:S([0,0,0],[-2,0,0],.2),hem_back:S([0,0,0],[-4,0,0],.35),hem_front:S([0,0,0],[3,0,0],.3)};
 for(const[n,s]of sides){Object.assign(k,{['arm_'+n]:S([0,0,0],[0,0,s*2.5],s*.05),['forearm_'+n]:S([0,0,0],[4,0,s*2],.15),['hand_'+n]:S([0,0,0],[6,s*5,0],.25),
  ['cradle_fore_'+n]:S([0,0,0],[0,0,s*.8],.3),['leg_'+n]:S([0,0,0],[2,0,0],s*.08),['shin_'+n]:S([0,0,0],[-3,0,0],.1+s*.08),['sleeve_'+n]:S([0,0,0],[3,0,0],.3)});
  for(let i=0;i<4;i++)k[`finger_${i}_${n}`]=S([8,0,0],[14,0,0],i*.11+(s>0?.4:0),2);}
 return{length:L,loop:'loop',keys:k}}
function walk(){const L=3,S=(...a)=>({r:sway(L,...a)}),k={root:{p:sway(L,[0,0,0],[0,1.4,0])},torso:S([-9,0,0],[1.5,0,0],0),head:S([8,0,0],[1,0,0]),halo:S([4,0,0],[0,0,3]),
  skirt_front:S([-10,0,0],[2,0,0]),skirt_back:S([-9,0,0],[-3,0,0],.2),skirt_left:S([-6,0,0],[2,0,0],.1),skirt_right:S([-6,0,0],[2,0,0],.6),hem_front:S([-14,0,0],[5,0,0],.25),hem_back:S([-4,0,0],[-4,0,0],.4),hem_left:S([-6,0,0],[4,0,0],.3),hem_right:S([-6,0,0],[4,0,0],.8)};
 for(const[n,s]of sides)Object.assign(k,{['arm_'+n]:S([-14,0,s*3],[2,0,0],s*.1),['forearm_'+n]:S([-8,0,0],[3,0,0],.2),['sleeve_'+n]:S([12,0,0],[4,0,0],.35),
  ['leg_'+n]:S([-22,0,0],[3,0,0],s*.25),['shin_'+n]:S([-20,0,0],[5,0,0],s*.25+.2),['hand_'+n]:S([-6,0,0],[4,0,0],.3)});
 return{length:L,loop:'loop',keys:k}}
const HEM=.62;
/** Every hem of the pose swings out until it lies above the ground. */
export function layHems(m,anim,L){const keys=m.anims[anim].keys;
 for(const[n,axis,dir]of[['front',0,1],['back',0,-1],['left',2,-1],['right',2,1]]){const b='hem_'+n;if(!find(m,b))continue;let best=[-1e9,0];
  for(let a=0;a<=130;a+=2){const v=[0,0,0];v[axis]=a*dir;keys[b]={r:rest(L,v),s:rest(L,HEM)};m.pose=m.sample(anim,0);const y=lowest(m,q=>q==b);if(y>best[0])best=[y,a];if(y>=-.3){best=[y,a];break}}
  const v=[0,0,0];v[axis]=best[1]*dir;keys[b]={r:rest(L,v),s:rest(L,HEM)};}
 m.pose=null}
/** Blood Price: it sinks to its knees, bowed, with the arms pulled up by the threads. Solved so nothing sinks into the ground. */
function bloodPrice(m){const L=4,pose={torso:[-30,0,0],head:[-12,0,8],look:null,halo:[0,0,6]};delete pose.look;
 for(const[n,s]of sides)Object.assign(pose,{['leg_'+n]:[14,0,s*4],['shin_'+n]:[-102,0,0],['arm_'+n]:[14,0,s*104],['forearm_'+n]:[0,0,s*34],['hand_'+n]:[0,0,s*-30],['sleeve_'+n]:[0,0,s*-128]});
 const keys=Object.fromEntries(Object.entries(pose).map(([b,v])=>[b,{r:rest(L,v)}]));keys.root={p:rest(L,[0,0,0])};
 m.anims.blood_price={length:L,loop:'loop',keys};
 const now=()=>{m.pose=m.sample('blood_price',0)};now();const drop=lowest(m,b=>/^(leg_|shin_)/.test(b));keys.root.p=rest(L,[0,-drop,0]);
 layHems(m,'blood_price',L);
 for(const b of['torso','head','forearm_left','forearm_right']){const v=pose[b],a=b=='torso'?[2,0,0]:[1.5,0,0];keys[b]={r:sway(L,v,a,b=='head'?.2:0)}}}

export function hung(){const m=packed(build);return m}
/** The lowest part hangs a little over a block above the ground, and it gets its animations. */
export function afloat(m,low=18){const d=low-lowest(m,b=>!/^thread/.test(b));for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+d,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+d,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+d,c.pivot[2]]}}
 m.anims={idle:idle(),walk:walk()};bloodPrice(m);return follow(m)}
export const sleepingGod=()=>afloat(hung());
if(process.argv[1].endsWith('evoker_god.mjs'))write(sleepingGod());
