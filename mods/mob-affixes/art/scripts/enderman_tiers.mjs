// The four looks of the enderman below the bosses: a thin body that gets more wrong with every tier, on the way to the Star-Eater.
import{Model,sh,mix,wave}from'./kit.mjs';
import{V,VD,PALE,sky,write,solid}from'./enderman_lib.mjs';
import{extras,joints,unsink,animate,register}from'./enderman_moves.mjs';
import{skin,cloth,lining,sheen,ribs,bonem,pale,tip,strut,chain,drape,fray,face,point,veins,burn,shard,HOT,HERALD_CLOTH}from'./enderman_parts.mjs';

export const TIERS=['leather','gold','iron','diamond'];
export const SIZE=[1,1.05,1.15,1.3];
export const SIDES=[[1,'right'],[-1,'left']];
// pixels: hip, shoulders and chin heights, half width of the shoulders, height of the head
const P=[{hip:22,sh:36,hy:39,sx:5,head:9},{hip:23,sh:37,hy:40,sx:5,head:9},{hip:24,sh:39,hy:42,sx:5.5,head:12},{hip:27,sh:42,hy:46,sx:6,head:13}];

function body(m,t){const{hip,sh:S,sx,hy}=P[t];
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hip,0]);
 m.cube('body',[-3,hip-1,-1.5],[6,3,3],skin,{name:'pelvis'});
 // legs: they thin out toward the ankle
 for(const[s,n]of SIDES){const h=[s*2.2,hip,0],k=[s*2.8,(hip+2)/2,-1],a=[s*2.6,1.5,.6];
  m.bone('leg_'+n,'body',h);chain(m,'leg_'+n,[h,k],[3],skin,'thigh_'+n,[3],1.2);
  m.bone('shin_'+n,'leg_'+n,k);chain(m,'shin_'+n,[k,a],[2],sheen,'shin_'+n,[2],1.2);
  m.cube('shin_'+n,[k[0]-1.5,k[1]-1.5,k[2]-(s>0?1.6:1.2)],[3,s>0?3:2,2],s>0?skin:bonem,{name:'knee_'+n,inflate:-.25});
  m.bone('foot_'+n,'shin_'+n,a);chain(m,'foot_'+n,[a,[s*2.9,.8,-3.5]],[2],skin,'foot_'+n,[2]);
  for(const d of[-.9,.9])strut(m,'foot_'+n,[s*2.9+d*.5,.7,-3],[s*2.9+d,.4,-6.5],1,1,tip,'toe_'+n)}
 // a waist that is a little too thin, under a narrow chest
 m.bone('torso','body',[0,hip+2,0]);
 const waist=hip+2+(S-hip)*.45;
 chain(m,'torso',[[0,hip,.3],[0,waist,.7]],[3],skin,'waist',[2],1.4);
 m.cube('torso',[-3,waist-1,-1.5],[6,Math.round((S-waist)*.55),3],ribs,{name:'ribs'});
 m.cube('torso',[-4,waist-1+Math.round((S-waist)*.55),-2],[8,Math.ceil((S-waist)*.45)+1,4],ribs,{name:'chest'});
 // hips, collar bones and the spine show through
 for(const[s]of SIDES){strut(m,'body',[s*2.4,hip+1.5,-.8],[s*4.4,hip+(s>0?3:2.4),-.4],2,2,s>0?bonem:skin,'hip_bone',.8);strut(m,'torso',[s*.6,S-1.4,-2.2],[s*(sx-.8),S-(s>0?.2:.8),-1.6],1,1,bonem,'collar_bone',.6)}
 for(const[i,u]of[.14,.42,.68,.9].entries())m.cube('torso',[-.5,hip+1+(S-hip-2)*u,1.2+(i>1?.8:0)],[1,2,2],bonem,{name:'vertebra',rot:[-20-i*6,0,i%2?9:-9]});
 for(const[s]of SIDES)strut(m,'torso',[0,S+.5,0],[s*sx,S-.8,0],3,3,sheen,'shoulder',1);
 chain(m,'torso',[[0,S,0],[0,hy+1,0]],[2],skin,'neck',[2],1);
 m.bone('look','torso',[0,hy,0]).bone('head','look',[0,hy,0]);
 m.bone('head_right','head',[.6,hy+.5,.5]).bone('head_left','head',[-.6,hy+.5,.5])}

/** An arm from shoulder to elbow to wrist, thinner toward the hand, and three long fingers that hang from it. */
function arm(m,t,s,{elbow,wrist,fingers=6,drag}){const n=s>0?'right':'left',{sh:S,sx}=P[t],a=[s*sx,S-1,0],e=[s*elbow[0],elbow[1],elbow[2]],w=[s*wrist[0],wrist[1],wrist[2]];
 m.bone('arm_'+n,'torso',a);chain(m,'arm_'+n,[a,e],[2],skin,'upper_arm_'+n,[2],1.2);
 m.bone('forearm_'+n,'arm_'+n,e);chain(m,'forearm_'+n,[e,w],[2],sheen,'forearm_'+n,[2],1.2);
 m.cube('forearm_'+n,[e[0]-1.5,e[1]-1.5,e[2]-1],[3,3,2],skin,{name:'elbow_'+n,inflate:-.25});
 if(s>0||t>1)strut(m,'forearm_'+n,[e[0],e[1],e[2]+.6],[e[0]+s*1.4,e[1]+(s>0?3.5:2),e[2]+2.4],1,1,tip,'elbow_spur_'+n,.6);
 m.bone('hand_'+n,'forearm_'+n,w);chain(m,'hand_'+n,[w,[w[0]+s*.2,w[1]-2.5,w[2]-.3]],[3],pale(.62,.22),'palm_'+n,[2]);
 [-1,0,1].forEach(i=>{const b=[w[0]+i*.9,w[1]-2,w[2]-.5],l=fingers-Math.abs(i)-(i>0?1:0);
  // a finger that reaches the ground bends and lies along it
  const c=drag?[b[0]+i*.6,.9,b[2]-1.5]:[b[0]+i*.5,b[1]-l*.65,b[2]-.8],d=drag?[b[0]+i*1.6,.5,b[2]-7+Math.abs(i)*2]:[c[0]-s*.2,b[1]-l,c[2]+1];
  chain(m,'hand_'+n,[b,c,d],[1,1],tip,'claw_'+n+i)});
 m.bone('item_'+n,'hand_'+n,[w[0],w[1]-2,w[2]-1])}

/** The thirteen strips of today's shroud. cuts: {name: [length, width, options]}; a missing name is a bare bone. */
function shroud(m,t,cuts){const{hip,sh:S,sx}=P[t],Y=S,H=hip+2,at={
  mantle_front_right:[sx-1.6,Y-.5,-2.6],mantle_front_left:[-(sx-1.4),Y-1,-2.6],mantle_back_right:[sx-2,Y+.5,2.6],mantle_back_mid:[-.3,Y-.5,2.8],mantle_back_left:[-(sx-2),Y+.8,2.6],
  mantle_side_right:[sx+.4,Y+.2,.3],mantle_side_left:[-(sx+.4),Y-.2,.3],waist_front_right:[2.2,H,-2.2],waist_front_left:[-2,H-1,-2.2],
  waist_back_right:[2,H,2.2],waist_back_left:[-2,H-.5,2.4],waist_side_right:[3.4,H-.5,0],waist_side_left:[-3.4,H,0]};
 for(const n in HERALD_CLOTH){const[len,w,o]=cuts[n]||[];drape(m,n,at[n],len,w,o)}}

// ---- heads. The two halves keep their bones on every tier, so the face can always open in anger.
const half=(s)=>s>0?'head_right':'head_left';
/** A rounded skull in two halves: a narrow chin, the head, a low crown. Heights may differ from side to side. */
function skull(m,hy,h,mat,{skew=[0,0],depth=7,name='half'}={}){for(const[s,n]of SIDES){const top=h-(s<0?skew[1]:skew[0]),b=(x,y,w,ht,z,d,nm)=>m.cube(half(s),[s>0?x:-x-w,hy+y,z],[w,ht,d],mat,{name:nm});
 b(0,0,3,2,-3.6,depth-2,'chin_'+n);b(0,2,4,top-3,-3.5,depth,name+'_'+n);b(0,top-1,3,1,-3,depth-1,'crown_'+n)}}
/** What is seen inside the head when it opens. */
const core=(m,hy,h)=>m.cube('head',[-1,hy+1,-2.4],[2,h-3,4],(f,w,h2,r)=>()=>{const v=r();return[...(v>.94?PALE:v>.7?V:v>.3?VD:[40,14,76]),v>.3?.9:.4]},{name:'void_core'});

const looks_=[
 // Leather: today's split face, only a little too thin
 (m,t)=>{const{hy}=P[t];body(m,t);core(m,hy,9);
  const mat=face({cx:0,y0:hy,height:9,tone:[66,58,76],glow:.06,cheeks:.6,holes:[[-2.2,4.9,1.25,1.5],[2.2,4.6,1.2,1.4]]});
  // the split: a narrow dim line of violet between the halves
  skull(m,hy,9,(f,w,h,r,c)=>{const p=mat(f,w,h,r,c),mid=Math.abs(c.from[0]+w/2)<2.1;return(x,y)=>{if(mid&&f=='north'){const X=c.from[0]+w-x-.5;if(Math.abs(X)<.8&&y>0)return[...(y%3==1?V:VD),.35]}return p(x,y)}},{skew:[0,1]});
  for(const[s,x]of[[1,2.2],[-1,-2.2]])point(m,half(s),[x,hy+4.8,-3.6],PALE,1);
  for(const[s]of SIDES)arm(m,t,s,{elbow:[7,S(t)-11,.6],wrist:[7.4,S(t)-21,-1]});
  shroud(m,t,{mantle_front_left:[12,4,{flare:1.4,drift:-1}],mantle_back_right:[14,7,{flare:3,drift:1.5}],mantle_back_left:[18,7,{flare:2.5,drift:-1.5}],
   mantle_side_right:[9,6,{flare:2}],mantle_side_left:[12,5,{flare:1.8}],waist_front_right:[9,5,{flare:1.2,drift:1}],
   waist_back_right:[13,6,{flare:2.6,drift:1}],waist_back_left:[16,6,{flare:2,drift:-1}],waist_side_left:[11,5,{flare:1.2}]})},
 // Gold: it wears a face that doesn't quite sit
 (m,t)=>{const{hy}=P[t];body(m,t);core(m,hy,9);
  skull(m,hy,9,skin);
  // the worn face: pale, slid down and turned, so that one of its own eyes looks over the edge
  const tone=[190,182,192];
  for(const[s,n]of SIDES){const mat=face({cx:.9,y0:hy-2,height:10,tone,glow:.3,holes:[[-.9,5,1.2,1.6],[2.7,4.7,1.15,1.5]]});
   m.cube(half(s),[s>0?.9:-2.6,hy-2,-4.7],[s>0?3:4,9,1],mat,{name:'mask_'+n,pivot:[.9,hy+3,-4.2],rot:[0,0,-11]});
   m.cube(half(s),[s>0?.9:-.6,hy+7,-4.7],[s>0?2:2,1,1],mat,{name:'mask_top_'+n,pivot:[.9,hy+3,-4.2],rot:[0,0,-11]})}
  point(m,'head_left',[-2.5,hy+7.3,-3.7]);point(m,'head_right',[3.1,hy+2.6,-4.9],[150,138,184],.6);
  for(const[s]of SIDES)arm(m,t,s,{elbow:[7,S(t)-12,.6],wrist:[7,S(t)-23,-1],fingers:7});
  // the shroud closes round it, up behind the head
  m.cube('torso',[-4,hy-3,2],[8,7,2],lining,{name:'cowl',rot:[-12,0,0],pivot:[0,hy-3,3]});m.cube('torso',[-3,hy+3,2.6],[6,3,2],cloth,{name:'cowl_top',rot:[12,0,4],pivot:[0,hy+3,3.6]});
  shroud(m,t,{mantle_front_right:[24,4,{flare:2,drift:1}],mantle_front_left:[28,4,{flare:1.6,drift:-1}],mantle_back_right:[31,8,{flare:4,drift:1}],mantle_back_left:[33,8,{flare:3.5,drift:-1}],
   mantle_side_right:[26,8,{flare:2.4}],mantle_side_left:[29,7,{flare:2}],waist_back_mid:[],waist_back_right:[19,7,{flare:2.4}],waist_back_left:[21,6,{flare:2}]})},
 // Iron: one arm is far too long, and the face has grown in, a little longer than a face is
 (m,t)=>{const{hy,sh:sy}=P[t];body(m,t);core(m,hy,11);
  for(const b of m.bones)if(b.name=='head')b.rotation=[0,17,-7];
  const y0=hy-1.5,mat=face({cx:0,y0,height:14,tone:[170,162,180],glow:.26,holes:[[-1.6,8.9,1.05,1.7],[1.65,7.2,1.05,1.8]]});
  // rows from the chin up: height, how many high, half width, front, depth
  for(const[s,n]of SIDES)[[0,1,2,-3.3,4],[1,1,2.3,-3.6,5],[2,2,2.5,-3.5,6],[4,2,2.6,-3.3,6],[6,4,3.4,-3.7,7],[10,2,3.2,-4,7],[12,1,2.7,-3.4,6],[13,1,2,-2.6,4]]
   .forEach(([y,h,w,z,d],i)=>m.cube(half(s),[s>0?w-4:-w,y0+y,z],[4,h,d],mat,{name:'face_'+n+i}));
  point(m,'head_left',[-1.6,y0+8.7,-3.9]);point(m,'head_right',[1.65,y0+7,-3.9],[150,138,184],.6);
  arm(m,t,-1,{elbow:[7.5,sy-12,.6],wrist:[7.8,sy-23,-1],fingers:7});
  // the long arm: it trails out to the side and the hand lies on the ground, palm up
  {const a=[P[t].sx,sy-1,0],e=[10,sy-19,1],w=[11.5,1.6,-1];
   m.bone('arm_right','torso',a);chain(m,'arm_right',[a,e],[2],skin,'upper_arm_right',[2],1.2);
   m.bone('forearm_right','arm_right',e);chain(m,'forearm_right',[e,w],[2],sheen,'forearm_right',[2],1.2);
   m.bone('hand_right','forearm_right',w);chain(m,'hand_right',[w,[12.6,1,-6]],[5],pale(.82,.36),'palm_right',[2],1);
   [[10.8,7],[12.8,9],[14.8,8]].forEach(([x,l],i)=>chain(m,'hand_right',[[x,1,-6],[x+(i-1)*.9,.8,-6-l*.65],[x+(i-1)*1.2,3.8,-6-l*.85]],[1,1],tip,'claw_right'+i,[1,1],.8));
   chain(m,'hand_right',[[10.5,1,-2.5],[7.6,.9,-4],[7,3.4,-6]],[2,1],tip,'thumb_right',[1,1],.8);
   m.bone('item_right','hand_right',[13,1.6,-5])}
  // the first of the night inside it: a narrow cut down the chest
  m.cube('torso',[-1,sy-10,-2.4],[2,8,1],sky(.14,1.15),{name:'wound'});
  for(const[s,n]of SIDES){const R='rift_'+n;m.bone(R,'torso',[s*2,sy-6,-2]);chain(m,R,[[s*1,sy-1,-2.4],[s*(s>0?2.8:2),sy-(s>0?5:7),-2.8],[s*.8,sy-11,-2.4]],[1,1],lining,'lip_'+n)}
  shroud(m,t,{mantle_front_right:[15,4,{flare:1.8,drift:1.5}],mantle_back_right:[26,9,{flare:5,drift:4}],mantle_back_left:[30,8,{flare:3,drift:1.5}],
   mantle_side_left:[21,7,{flare:1.6,drift:-1}],waist_back_right:[21,7,{flare:3,drift:3}],waist_side_left:[15,5,{flare:1.6}]})},
 // Diamond, the Faceless Omen: a smooth place where the face was, and hands from inside the shroud that hold it
 (m,t)=>{const{hy,sh:sy}=P[t];body(m,t);core(m,hy,14);
  const calm=face({cx:0,y0:hy,height:14,tone:[174,168,184],glow:.3,cheeks:0});
  for(const[s,n]of SIDES){const b=(x,y,w,h,z,d,nm)=>m.cube(half(s),[s>0?x:-x-w,hy+y,z],[w,h,d],calm,{name:nm+'_'+n});
   b(0,0,2,2,-3.6,5,'chin');b(0,2,3,3,-3.9,6,'jaw');b(0,5,4,6,-4,7,'half');b(0,11,3,2,-3.8,6,'brow');b(0,13,2,1,-3.4,5,'crown')}
  for(const[s]of SIDES)arm(m,t,s,{elbow:[8,sy-15,.8],wrist:[8.2,sy-29,-1],fingers:8});
  // the cloth parts on the chest, and two more arms come out and take the head
  m.cube('torso',[-2,sy-11,-2.6],[4,10,1],sky(.1,.9),{name:'wound'});
  for(const[s,n]of SIDES){const R='rift_'+n,low=s>0?.5:4.5,at=y=>hy+y+low,a=[s*1,sy-9,-2.4],e=[s*(s>0?5.2:4.6),sy-(s>0?3:5),-6],w=[s*6.2,at(.5),-4.6];
   m.bone(R,'torso',a);chain(m,R,[a,e],[3],cloth,'inner_arm_'+n,[3],1.6);chain(m,R,[e,w],[2],cloth,'inner_wrist_'+n,[2],1.2);
   m.bone('inner_hand_'+n,R,w);
   // palm along the edge of the face, four fingers side by side from it to the middle, the face bare between them
   // one hand takes the jaw from below, the other has the brow: the fingers go up over the face, none of them level
   const h=HANDS[s>0?0:1],p3=([x,y],z)=>[x,hy+y,z],B='inner_hand_'+n;
   chain(m,B,[w,p3(h.palm,-4.9)],[4],hand_,'inner_palm_'+n,[2],.6);
   chain(m,B,[p3(h.edge[0],-5.2),p3(h.edge[1],-5.3)],[1],grip_,'inner_edge_'+n,[1],.4);
   h.fingers.forEach(([root,knuckle,end],i)=>{const p=[p3(root,-5),p3(knuckle,-5.9-(i%2)*.3),p3(end,-4.8)],mat=i%2?hand2_:hand_;
    strut(m,B,p[0],p[1],1,1,mat,'inner_finger_'+n+i,.6);strut(m,B,p[1],p[2],1,1,mat,'inner_end_'+n+i,.5);
    m.cube(B,[p[1][0]-1,p[1][1]-1,p[1][2]-.7],[2,2,1],knuckle_,{name:'inner_knuckle_'+n+i,inflate:-.35});
    const d=p[2].map((q,k)=>q-p[1][k]),L=Math.hypot(...d);strut(m,B,p[2],p[2].map((q,k)=>q+d[k]/L*1.5),1,1,nail,'inner_nail_'+n+i,.2)});
   chain(m,B,[w,p3(h.thumb[0],-5),p3(h.thumb[1],-4.2)],[2,1],hand_,'inner_thumb_'+n,[2,1],.6)}
  shroud(m,t,{mantle_front_right:[31,4,{flare:1.6,drift:1}],mantle_front_left:[34,4,{flare:1.4,drift:-1}],mantle_back_right:[37,7,{flare:3,drift:1}],mantle_back_mid:[41,7,{flare:3.5,mat:lining}],mantle_back_left:[35,7,{flare:2.5,drift:-1}],
   mantle_side_right:[28,7,{flare:1.2}],mantle_side_left:[32,6,{flare:1}]})}];
// per hand: the palm's far end and dark edge, four fingers as [root, knuckle, end], the thumb. [x, height above the head's foot]
const HANDS=[{palm:[3.3,4.6],edge:[[6.6,1.6],[5.6,7]],fingers:[[[1.8,3.8],[.7,7],[1.2,9.6]],[[2.8,5],[2.6,9.8],[1.7,13]],[[4,5.8],[4.4,9.6],[3.6,12.4]],[[5,6],[5.9,8.4],[5.6,10.6]]],thumb:[[2.6,0],[.3,-.6]]},
 {palm:[-3.4,9.4],edge:[[-6.8,5.6],[-5.8,11.8]],fingers:[[[-1.9,8.8],[-.6,11.6],[.6,13.8]],[[-3,9.8],[-2.5,13.8],[-1,16.4]],[[-4.1,10.2],[-4.4,13.4],[-3.6,15.6]],[[-5.1,10],[-6.1,11.8],[-6,13.8]]],thumb:[[-4.6,3],[-2,1.4]]}];
const S=t=>P[t].sh,grip_=pale(.34,.12),/** The Omen's own hands, a dusky flesh that stands off the cold face: lit down the front, dark down the sides, so each finger keeps its line. */
 flesh=k=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let s=k*(.95+g[y*w+x]*.1);if(f=='east'||f=='west'||f=='down')s*=.38;else if(w>1&&(x==0||x==w-1))s*=.62;
  if(h>2&&y==h-1)s*=.6;return[...sh([158,128,142],s),.22*s]}},hand_=flesh(1),hand2_=flesh(.74),knuckle_=flesh(1.22),nail=(f,w,h,r)=>()=>[34,22,44,0];

export function enderman(t){const m=new Model('enderman_'+TIERS[t],128,256,41+t);looks_[t](m,t);
 adorn(m,t);m.bone('carried_block','body',[0,P[t].sh-14,-12]);m.pack();fray(m,6);paint(m,t);
 // added after the painting, so that the accepted pictures stay pixel for pixel
 extras(m,t,P[t]);joints(m,t,P[t]);unsink(m,t);
 fine(m);solidGlow(m);animate(m,t,P[t]);return m}

/** What can't be seen from 16 blocks goes into _fine bones, which the game leaves out from further away. They hang on
 * the bone the box was on, so they move with it. */
function fine(m){const tiny=/^(toe_|inner_nail_|inner_knuckle_|elbow_spur_|knee_|vertebra|collar_bone|hip_bone)/;
 for(const b of[...m.bones]){const cubes=b.cubes.filter(c=>tiny.test(c.name));if(!cubes.length)continue;b.cubes=b.cubes.filter(c=>!tiny.test(c.name));
  m.bone(b.name+'_fine',b.name,b.pivot);m.bones.at(-1).cubes=cubes}}
/** In the game a glow pixel has no strength: GeckoLib cuts it out of the texture and draws it as see-through as it is in
 * the mask, so anything in between is a hole in the model. Each pixel glows fully or, if it was meant to glow only
 * faintly, not at all, which also spares drawing its face twice. */
function solidGlow(m){const g=m.glow;for(let k=0;k<g.length;k+=4)if(g[k+3]<128)g.fill(0,k,k+4);else g[k+3]=255}

// ---- what grows with the tier: pieces that have come loose, cracks, and how much of the hem burns
function adorn(m,t){const{sh:S,sx,hy,hip}=P[t];
 if(t==1){shard(m,'head',[5.4,hy+9,0],[1,2,1],[20,0,-30]);shard(m,'torso',[-(sx+3.5),S+3,1],[2,2,1],[10,20,30],bonem)}
 if(t==2){shard(m,'head',[-5.5,hy+11,-1],[2,2,1],[0,20,35],pale(.8,.3));shard(m,'torso',[sx+4,S+2,0],[2,3,1],[20,0,-35]);shard(m,'torso',[-(sx+4),S-7,-2],[1,3,1],[0,0,25],bonem);shard(m,'torso',[4.5,S-4,-4.5],[1,1,1],[30,30,0],sky(.3,1.2))}
 if(t==3){for(const[x,y,z,w,h,rz,mat]of[[-6.5,hy+13,0,2,3,30,pale(.7,.3)],[5.8,hy+15,1,1,2,-40,pale(.7,.3)],[-1,hy+16.5,2,2,2,45,skin],[sx+4.5,S+1,1,2,3,-28,skin],[-(sx+4.5),S-4,0,1,3,22,bonem],[sx+3.5,S-13,-3,1,1,30,sky(.3,1.2)],[-(sx+3),S+5,-2,1,1,45,sky(.3,1.2)]])shard(m,'torso',[x,y,z],[w,h,1],[15,20,rz],mat)}}
function paint(m,t){const limbs=/^(upper_arm|forearm|thigh|shin|waist|neck|shoulder|inner_arm)/,around=['north','east','west'];
 // the light comes out of cracks: few on a Leather, over everything on the Omen
 veins(m,/^forearm_right/,{share:1,faces:['north']});
 veins(m,limbs,{share:[.05,.1,.16,.26][t],faces:around});
 if(t>0)veins(m,/^(ribs|chest)$/,{share:t>1?.8:.5,faces:['north'],min:3});
 if(t>1)veins(m,/^drape_\w+_top$/,{share:[0,0,.1,.22][t],faces:['north','south'],min:8});
 // faces: fine lines, and from Iron up one that glows out of a hollow
 veins(m,/^(face_|mask_|half|jaw|brow)/,{share:[0,.6,.22,.3][t],faces:['north'],glow:0,col:[[84,70,100],[84,70,100],[84,70,100]],min:2,branch:.2});
 if(t==0)veins(m,/^(half_|crown)/,{share:1,faces:['north','east','west'],min:2});
 if(t==2)veins(m,/^face_(right4|right3)/,{share:1,min:2});
 burn(m,/^drape_\w+_end$/,[.08,.14,.22,.34][t])}

export const looks=()=>TIERS.map((_,t)=>enderman(t));
if(process.argv[1]?.endsWith('enderman_tiers.mjs'))looks().forEach((m,t)=>{write(m);register(m,t,SIZE[t])});
