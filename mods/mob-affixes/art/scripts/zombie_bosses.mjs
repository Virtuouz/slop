// The zombie's two bosses (#34). This file holds the Charnel Titan: one huge, long-armed dead man who walks on his hands, his gravestone chained to his
// back, and the dead he drags behind him, two of them half grown into his legs. +X is the mob's right, -Z the front.
// Bone names are those of today's model, plus dead_1..4, the drag chains and the warn_ parts. The Grave of Nations is
// in zombie_centipede.mjs, the animations in zombie_boss_anims.mjs. ./install.sh zombie_bosses writes both looks.
import fs from'node:fs';
import{Model}from'./kit.mjs';
import{png}from'./lib.mjs';
import*as Z from'./zombie_lib.mjs';
import*as F from'./zombie_flesh.mjs';
import{animateTitan,animateCentipede,SPEEDS}from'./zombie_boss_anims.mjs';
import{centipede}from'./zombie_centipede.mjs';
const{iron,rock,bone,green,add,strut,path,chain,stone,write}=Z;
/** The grave light that climbs him before he strikes. */
const light=(f,w,h,r)=>(x,y)=>[...Z.mix(Z.GREEND,Z.GREEN,.3+r()*.7),1];
const{WAXY,ASHEN,GREY,DROWNED,EARTHY,RIBS,RIBS_D,RIBS_P,QUIET,hollow,head,writing,linen,rags,gown,black,brown,grey,oldrope,sinew,split,sleeper,taper,wrap,strands}=F;
const sides=[[1,'right'],[-1,'left']],D=Math.PI/180;
const SHOULDER=[11,35,-7],ELBOW=[24,45,3],HAND=[20,3,-25];

export function titan(){
 const m=new Model('zombie_netherite',512,256,7),C=(b,n,f,sz,mat,rot,p)=>add(m,b,n,f,sz,mat,rot,p);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,19,10]).bone('torso','body',[0,21,9]);
 // ---- a starved trunk, pitched forward from the hips to a great chest, the skin split along the flanks
 C('body','pelvis',[-7,14,5],[14,9,10],ASHEN,[-10,0,6]);C('body','haunch',[1,15,7],[8,9,9],GREY,[-16,10,-8]);C('body','grave_cloth',[-7,6,4],[8,10,1],linen,[12,0,5]);
 taper(m,'torso',[0,20,9],[1,31,-3],10,13,split(ASHEN,{n:2,glow:1}),'waist');
 C('torso','chest',[-11,25,-13],[22,14,14],split(RIBS,{n:1}),[-22,3,0]);C('torso','side_right',[7,24,-11],[7,12,11],GREY,[-18,0,12]);C('torso','side_left',[-13,26,-10],[6,11,10],WAXY,[-26,0,-9]);
 for(let v=0;v<2;v++)for(const g of[-1,1])path(m,'torso',[[g*2,26+v*3.6,-15.6-v*.8],[g*8,27+v*3.4,-15-v*.7],[g*12.4,25+v*3.8,-10-v]],1,bone,'rib');
 // ---- quiet skin over the back, and in it three of the dead that can still be told apart
 C('torso','hide',[-8,34,-12],[16,8,15],QUIET,[-24,3,0]);C('torso','hide',[-11,33,-7],[9,7,12],QUIET,[-32,14,16]);C('torso','hide',[3,34,-5],[8,6,11],QUIET,[-15,-18,-14]);C('torso','hide_low',[-7,29,4],[14,8,9],QUIET,[-42,-4,6]);
 // a rib cage, open and dark inside, root-brown
 C('torso','cage_dark',[-17,35,-7],[8,9,11],hollow(.4),[-20,8,22]);C('torso','cage_back',[-14,33,-6],[9,7,10],EARTHY,[-22,10,26]);
 for(let v=0;v<4;v++){const z=-7+v*3.6,k=v==3?.8:1;path(m,'torso',[[-8,45.5-v*1.6,z],[-8-6*k,48-v*1.8,z],[-8-11*k,43-v*1.6,z+.4],[-8-10*k,36-v*1.2,z+1]],[2,2,1],bone,'sunk_rib')}

 // a drowned man's back, bent over him: the long row of the spine, both blades, his head hanging
 C('torso','sunk_back',[6,37,-9],[11,8,10],split(DROWNED,{n:1}),[-22,-14,-24]);C('torso','sunk_loins',[8,33,0],[8,8,9],DROWNED,[-46,-10,-22]);
 for(let v=0;v<6;v++)C('torso','sunk_spine',[10.4+v*.1,[46,47.4,46.6,44.6,41.6,38.4][v],-10+v*3],[3,3,2],bone,[-18-v*9,v%2?12:-8,-24]);
 for(const g of[-1,1])C('torso','sunk_blade',[11.5+g*4-2,43-g*2.5,-6],[4,2,6],DROWNED,[-30,g*20,-24+g*16]);
 C('torso','sunk_head',[13,39,-17],[6,7,6],DROWNED,[34,-18,-20]);strands(m,'torso',[[1,[15,46,-13],[19,42,-17],[18.6,33,-18]],[1,[14,46,-12],[12,43,-18],[12,36,-19]]],black);
 taper(m,'torso',[15,42,-5],[20,34,-9],4,3,DROWNED,'sunk_arm');strut(m,'torso',[20,34,-9],[19,25,-14],2,DROWNED,'sunk_arm');
 // a face half under the skin, waxy
 {const f=(n,p,s,mat,a=[0,0,0])=>C('torso',n,[-9+p[0],43+p[1],-15+p[2]],s,mat,[a[0]-8,a[1]+16,a[2]-14],[-9,43,-13]);
  f('sunk_face',[-4,-5,0],[8,10,3],WAXY);f('sunk_brow',[-4.5,2,-1.4],[9,2,2],WAXY,[14,0,0]);f('sunk_nose',[-1,-2,-1.2],[2,4,2],WAXY,[-12,0,0]);
  for(const g of[-1,1]){f('sunk_socket',[g*2.3-1.5,0,-.4],[3,2,1],hollow(.45));f('sunk_cheek',[g*3-1,-2,-.8],[2,2,2],WAXY,[0,g*16,g*18])}
  f('sunk_mouth',[-2,-4,-.4],[4,1,1],hollow());f('sunk_over',[-5,4.6,-.4],[9,2,4],GREY,[-16,0,12]);f('sunk_under',[-5,-7,.4],[10,3,4],QUIET,[20,0,-4]);}
 strands(m,'torso',[[1,[-10,49,-15],[-15,45,-17],[-15,36,-17]],[1,[-8,49,-14],[-4,46,-17],[-3.6,38,-18]]],black);
 // torn shroud over all of it
 C('torso','shroud_over',[-4,42.6,-8],[8,1,9],linen,[-24,12,8]);C('torso','shroud_hang',[-13,30,-14],[5,11,1],linen,[-20,0,-14]);C('torso','shroud_tail',[8,28,5],[5,13,1],rags,[-30,0,18]);
 // ---- the gravestone chained to his back, and the flesh that has grown up round it
 m.bone('grave','torso',[0,36,4]);
 stone(m,'grave',0,31,5,16,21,4,{rot:[14,0,7]});m.bones.find(b=>b.name=='grave').cubes.find(c=>c.name=='slab').mat=writing(rock,['north','south']);C('grave','slab_foot',[-10,29,4],[20,4,7],rock,[14,0,7]);
 for(const[n,f,s,mat,a]of[['grown',[-11,28,2],[9,9,8],ASHEN,[14,20,24]],['grown',[3,29,3],[8,7,8],split(GREY,{n:1}),[10,-18,-16]],['grown',[5,32,9],[5,11,4],ASHEN,[18,0,-8]]])C('grave',n,f,s,mat,a);
 path(m,'grave',[[-9,33,10],[-4,42,13],[3,40,12.6],[9,45,12]],[2,1,1],sinew,'sinew');path(m,'grave',[[-8,44,12],[0,34,11.6],[10,33,10]],1,sinew,'sinew');
 for(const[a,b]of[[[-8,44,8],[11,28,-13]],[[8,44,8],[-11,28,-13]],[[-12,30,-13],[12,30,-13]]]){chain(m,'torso',[a,b],2.6);
  // the links have cut in: skin stands up in a ridge along each side of them
  for(const k of[2.2])strut(m,'torso',a.map((v,i)=>v+(b[i]-v)*.2+(i==1?k:i==2?1:0)),a.map((v,i)=>v+(b[i]-v)*.8+(i==1?k:i==2?1:0)),2,WAXY,'weal')}
 // ---- the head hangs low and forward between the arms: the same still face the chain will one day wear
 const hp=[0,25,-20];taper(m,'torso',[0,32,-11],[0,29,-19],9,7,ASHEN,'neck');for(const g of[-1,1])strut(m,'torso',[g*6,33,-11],[g*2,24,-18],2,sinew,'neck_cord');
 m.bone('look','torso',hp).bone('head','look',hp,[0,0,-6]);
 head(m,'head',[hp[0],hp[1]-7,hp[2]-9],{w:12,h:17,side:WAXY,askew:17});
 // thin hair, what is left of it
 strands(m,'head',[[1,[-2,29,-26],[-7,27,-28],[-7,18,-27]],[1,[-1,29,-22],[-6.6,26,-21],[-8.6,15,-22]],[1,[2,29,-25],[7,25,-27],[7.6,20,-26]],[1,[1,29,-21],[5,25,-17],[6.6,14,-17]],],grey);
 m.bone('gullet','head',[0,23,-28]);C('gullet','gullet',[-1,22,-27.6],[2,1,1],Z.dark);
 // ---- the arms: longer than the man, elbows high over his back, the palms planted
 for(const[s,n]of sides){const at=p=>[s*p[0],p[1],p[2]],A='arm_'+n,F='forearm_'+n,sh=at(SHOULDER),el=at(ELBOW),hd=at(HAND);
  m.bone(A,'torso',sh).bone(F,A,el).bone('item_'+n,F,hd).bone('palm_'+n,F,hd);
  const along=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),tone=s>0?ASHEN:WAXY,
   part=(bn,a,b,n,list)=>{for(const[t0,t1,th,off,mat]of list){const o=[s*off[0],off[1],off[2]];strut(m,bn,along(a,b,t0).map((v,i)=>v+o[i]),along(a,b,t1).map((v,i)=>v+o[i]),th,mat,n)}};
  {const dir=el.map((v,i)=>v-sh[i]),len=Math.hypot(...dir),u=dir.map(v=>v/len),f=[0,.35,-1],k=f.reduce((n,v,i)=>n+v*u[i],0),nr=f.map((v,i)=>v-k*u[i]),n=nr.map(v=>v/Math.hypot(...nr)),
    wd=[u[1]*n[2]-u[2]*n[1],u[2]*n[0]-u[0]*n[2],u[0]*n[1]-u[1]*n[0]],P=(q,o,w=0)=>along(sh,el,q).map((v,i)=>v+n[i]*o+wd[i]*w),L=(q,o,size,mat,rot,name)=>C(A,name,P(q,o).map((v,i)=>v-size[i]/2),size,mat,rot);
   strut(m,A,P(0,0),P(.38,.6),8,tone,'upper_arm');strut(m,A,P(.3,-2.6),P(.86,-2),5,tone,'upper_arm');
   strut(m,A,P(.3,1),P(.84,1.6),7,split(tone,{n:1,long:true,glow:s>0?1:0}),'torn_muscle');
   strut(m,A,P(.78,.3),P(1,0),6,tone,'upper_arm');
   L(.16,2,[9,8,8],tone,[28,s*24,s*38],'shoulder_muscle');L(.6,-3.6,[7,7,6],GREY,[-20,s*18,-s*26],'muscle');
   C(A,'hanging_skin',P(.5,0,0).map((v,i)=>v+[s*2.5,-11,-1][i]),[1,9,6],s>0?WAXY:ASHEN,[12,s*20,s*24]);}
  C(A,'shoulder',[sh[0]-5,sh[1]-4,sh[2]-5],[10,9,10],GREY,[18,s*14,s*20]);
  // the elbow has worn through to the bone
  C(A,'elbow',[el[0]+s*1.5-2.5,el[1]-1,el[2]-1],[5,5,5],bone,[38,28,24]);if(s<0)C(A,'elbow_skin',[el[0]-s*1-3.5,el[1]-4,el[2]-3],[6,6,6],GREY,[24,s*20,s*30]);
  // the forearm: swollen thick in the middle, split along its length, thin at the wrist
  const sw=s>0?DROWNED:GREY;
  part(F,el,hd,'forearm',[[0,.26,6,[0,0,0],tone],[.66,.84,6,[.4,0,0],tone],[.8,1,4,[0,0,0],tone]]);
  {const dir=hd.map((v,i)=>v-el[i]),len=Math.hypot(...dir),u=dir.map(v=>v/len),f=[0,.2,-1],k=f.reduce((n,v,i)=>n+v*u[i],0),nr=f.map((v,i)=>v-k*u[i]),n=nr.map(v=>v/Math.hypot(...nr)),
    wd=[u[1]*n[2]-u[2]*n[1],u[2]*n[0]-u[0]*n[2],u[0]*n[1]-u[1]*n[0]],P=(q,o,w=0)=>along(el,hd,q).map((v,i)=>v+n[i]*o+wd[i]*w),skin=s>0?GREY:DROWNED;
   for(const g of[-1,1])path(m,F,[P(.18,1,g*1.8),P(.4+g*.04,2.6+g*.6,g*(4.6+g*s*.5)),P(.68,.8,g*1.6)],g*s>0?5:4,g>0?skin:tone,'torn_muscle');
   strut(m,F,P(.2,-.5),P(.66,-.5),4,hollow(s<0?.95:0),'wound');strut(m,F,P(.28,1.4),P(.6,1.4),1,bone,'wound_bone');
   strut(m,F,P(.18,-3),P(.52,-3.6),7,tone,'forearm');
   C(F,'swelling',P(.56,-1.6,-s*3).map(v=>v-3.5),[7,8,7],skin,[24,s*32,-s*18]);}
  // old rope and sinew that have grown into it, and what is left of a shroud
  wrap(m,F,along(el,hd,.72),along(el,hd,.9),2.8,1.5,oldrope,'rope',4,s);wrap(m,F,along(el,hd,.18),along(el,hd,.5),6,.5,sinew,'sinew',5,2);
  C(F,'shroud',along(el,hd,.14).map((v,i)=>v+[s*4.4,-8,0][i]),[1,11,6],linen,[0,0,s*16]);
  C('palm_'+n,'palm',[hd[0]-5,0,hd[2]-5],[10,4,9],tone,[0,-s*12,0]);C('palm_'+n,'heel',[hd[0]-4,1,hd[2]-1],[8,6,7],GREY,[12,-s*8,s*6]);
  for(const[k,l]of[[-4,9],[0,11],[4,8]]){const a=[hd[0]+k,2.6,hd[2]-4],j=[hd[0]+k*1.5,3.6,hd[2]-5-l*.55],t=[hd[0]+k*1.8,1.6,hd[2]-5-l];
   strut(m,'palm_'+n,a,j,3,tone,'finger');strut(m,'palm_'+n,j,t,2,s>0?WAXY:GREY,'finger_end')}
  strut(m,'palm_'+n,[hd[0]-s*4,2.4,hd[2]+1],[hd[0]-s*9,1.6,hd[2]-5],2,tone,'thumb');
  const w=[hd[0]+s*3,9,hd[2]+3],C1='chain_'+n;m.bone(C1,F,w).bone(C1+'_2',C1,[w[0]+s*3,5,w[2]+6]);
  wrap(m,F,[hd[0]-s*.6,8.6,hd[2]+1.6],[hd[0],5,hd[2]],3,1,oldrope,'wrist_rope',4);C(F,'chain_wound',[w[0]-2,w[1]-2,w[2]-2],[4,4,4],split(GREY,{n:1}),[20,30,10]);chain(m,C1,[w,[w[0]+s*3,5,w[2]+6]],2.2);chain(m,C1+'_2',[[w[0]+s*3,5,w[2]+6],[w[0]+s*5,4,w[2]+17]],2.2)}
 // ---- his legs are of no use: they trail
 for(const[s,n]of sides){const hip=[s*5,18,11],knee=[s*9,5,21],foot=[s*11,3,37];
  m.bone('leg_'+n,'root',hip).bone('shin_'+n,'leg_'+n,knee);
  taper(m,'leg_'+n,hip,knee,8,5,GREY,'thigh');C('leg_'+n,'knee',[knee[0]-3,knee[1]-2,knee[2]-3],[6,6,6],ASHEN,[30,s*20,0]);taper(m,'shin_'+n,knee,foot,5,3,s>0?ASHEN:DROWNED,'shin',.45);
  C('shin_'+n,'foot',[foot[0]-2,0,foot[2]-1],[4,3,7],GREY,[0,s*14,0]);for(let k=0;k<3;k++)C('shin_'+n,'toe',[foot[0]-2.4+k*1.7+s*1.4,0,foot[2]+5+(k==1?1:0)],[1,1,3],WAXY,[0,s*(14+k*6),0])}
 /** One of the dead: chest, head and arms, from the waist where it is joined or torn. yaw turns it, the face stays its own. */
 const dead=(id,parent,[x,y,z],{yaw=0,rise=0,garb,sk=WAXY,jaw=1,hair,reach=[1,1]})=>{const b='dead_'+id;m.bone(b,parent,[x,y,z],[0,yaw,0]);
  const P=(f)=>[x+f[0],y+f[1],z+f[2]],mid=[0,rise,-11];
  taper(m,b,P([0,0,0]),P([0,rise*.7,-7]),5,7,split(sk,{n:1}),'dead_waist');C(b,'dead_ribs',P([-5,rise-4,-13]),[10,8,8],split([RIBS_D,RIBS_D,RIBS_P,RIBS][id%4],{n:1}),[-6,0,x>0?10:-12]);
  C(b,'dead_shoulder',P([(id%2?1:-1)*5-2.5,rise,-13]),[5,5,5],sk,[10,16,id%2?24:-24]);
    const h=P([1,rise+2,-15]);m.bone(b+'_head',b,h);const G=(n,f,sz,mat,rot)=>add(m,b+'_head',n,[h[0]+f[0],h[1]+f[1],h[2]+f[2]],sz,mat,rot),tilt=[-8,0,id%2?14:-12];
  G('dead_face',[-3.5,-3,-6],[7,9,6],sleeper(sk,{open:jaw>1}),tilt);G('dead_skull',[-4,-1,-4],[8,7,7],sk,tilt);G('dead_brow',[-4,3,-6.6],[8,1,2],sk,tilt);
  if(hair)strands(m,b+'_head',[0,1].map(k=>{const g=k%2?1:-1,a=[h[0]+g*(k*.5),h[1]+6,h[2]-3+k*.6];return[1,a,[h[0]+g*(4.6+k*.2),h[1]+3,h[2]-5+k*1.6],[h[0]+g*(5+k*.4),h[1]-4-k,h[2]-4+k*1.5]]}),hair);
  for(const[s,on]of[[-1,reach[0]],[1,reach[1]]]){if(!on)continue;const sh=P([s*6,rise,-11]),el=[x+s*10,Math.max(3,y+rise-3),z-13],hd=[x+s*7,1.5,z-21];
   strut(m,b,sh,el,3,sk,'dead_arm');strut(m,b,el,hd,2,sk,'dead_arm');C(b,'dead_hand',[hd[0]-1.5,0,hd[2]-1.5],[3,2,3],sk);strut(m,b,[hd[0],1.2,hd[2]-1],[hd[0]+x/9,.8,hd[2]-5],2,sk,'dead_finger')}};
 // two of them have grown into his legs; two more come behind on the chain
 dead(1,'shin_right',[13,5,33],{yaw:-48,rise:11,garb:rags,sk:EARTHY,jaw:2,hair:black,reach:[0,1]});
 dead(2,'shin_left',[-13,5,29],{yaw:62,rise:9,garb:gown,sk:DROWNED,jaw:0,hair:brown,reach:[1,0]});
 dead(3,'root',[5,5,53],{yaw:-6,rise:2,garb:linen,sk:GREY,jaw:2});
 dead(4,'root',[-17,5,49],{yaw:14,rise:1,garb:rags,sk:WAXY,jaw:1,reach:[1,0]});
 for(const[n,a,b,c]of[[1,[6,34,9],[9,12,28],[11,12,27]],[2,[-6,34,9],[-10,3,34],[-17,8,39]],[3,[1,32,10],[2,4,33],[5,10,42]]]){
  m.bone('drag_'+n,'grave',a);chain(m,'drag_'+n,[a,b,c],2.4)}
 warnings(m);
 Z.pack(m);return m}

/** Chains pull tight one after another, then the grave light: the arms' wounds, the chest, the stone, the face. */
function warnings(m){
 const W=(name,parent,pivot)=>{m.bone(name,parent,pivot);return name},
  line=(b,pts,th)=>path(m,b,pts,th,light,'grave_light');
 // forearms: the long wounds down their fronts
 for(const[s,n]of sides){const el=[s*ELBOW[0],ELBOW[1],ELBOW[2]],hd=[s*HAND[0],HAND[1],HAND[2]],P=(q,o,dx=0)=>el.map((v,i)=>v+(hd[i]-v)*q+[s*dx,o*.45,-o][i]);
  const b=W('warn_arm_'+n,'forearm_'+n,el);line(b,[P(.1,4.6,-1),P(.3,6.4,1),P(.45,6,-.5),P(.62,6.2,1.2),P(.82,4.4)],2.2);line(b,[P(.3,6.4,1),P(.4,5,4.4),P(.52,4,5)],1.4)}
 // the chains over chest and back, and the split skin between them
 const c=W('warn_chest','torso',[0,32,-10]);
 for(const[a,z]of[[[-12,30,-15.6],[12,30,-15.6]],[[9,44,8],[-12,27,-14.6]],[[-9,44,8],[12,27,-14.6]]])line(c,[a,z],1.4);
 line(c,[[-9,37,-17.4],[-7,32,-17],[-9.6,28,-15.6],[-7.6,24,-14]],2);line(c,[[8,38,-16.6],[10.4,33,-16],[8,29,-15.6],[10,25,-13]],2);line(c,[[-1,26,-17],[1.5,22,-12],[0,18,-6]],2.4);
 // the writing on the stone, blazing: a cross on both faces that stands out over his shoulders
 const g=W('warn_grave','grave',[0,36,4]),o={rot:[14,0,7],pivot:[0,31,7]};
 for(const z of[4.4,8.6]){add(m,g,'grave_light',[-1.5,37,z],[3,13,1],light,o.rot,o.pivot);add(m,g,'grave_light',[-6,44,z],[12,3,1],light,o.rot,o.pivot);
  for(const y of[34,31.6])add(m,g,'grave_light',[-5,y,z],[10,1,1],light,o.rot,o.pivot)}
 add(m,g,'grave_light',[-6,52,6],[12,1,2],light,o.rot,o.pivot);
 // last the face: the eyes and the whole mouth
 const hp=[0,25,-20],f=W('warn_face','head',hp);
 for(const x of[-4.6,.6])add(m,f,'grave_light',[x,27,-29.4],[4,3,1],light);
 add(m,f,'grave_light',[-3,19,-29.6],[6,4,1],light);add(m,f,'grave_light',[-.5,23,-29.8],[1,3,1],light);
 // the chain he throws is longer than the one that hangs from him: only shown then
 const w=[-23,9,-22],cl=m.bones.find(b=>b.name=='chain_left_2');m.bone('chain_long','chain_left_2',cl.pivot);
 chain(m,'chain_long',[[w[0]-5,4,w[2]+17],[w[0]-11,3,w[2]+40],[w[0]-17,3,w[2]+63]],2.4)}

// ---- the looks
const STAGES={netherite:[['warn_arm_left','warn_arm_right'],['warn_chest'],['warn_grave'],['warn_face']],
 nether_star:[['warn_seg_11','warn_seg_10','warn_seg_9'],['warn_seg_8','warn_seg_7','warn_seg_6'],['warn_seg_5','warn_seg_4'],['warn_chest','warn_grave'],['warn_face']]};
/** A paler, colder edge on whatever faces the sky, so that the outline can be told from the night. */
function nightEdge(m){m.pose=null;const done=new Set();
 for(const{uv:[u,v,w,h],n}of m.quads()){const up=n[1]>.5;if(n[1]<-.5||done.has(u+','+v))continue;done.add(u+','+v);
  for(let y=0;y<(up?h:1);y++)for(let x=0;x<w;x++){const i=((v+y)*m.tw+u+x)*4;if(m.glow[i+3])continue;
   const k=up?(x==0||y==0||x==w-1||y==h-1?.45:.18):.4;[196,212,232].forEach((c,j)=>m.tex[i+j]=Math.round(m.tex[i+j]+(c-m.tex[i+j])*k))}}
 return m}
/** The settings file of TIERS.md. */
export const settings=tier=>({size:tier=='netherite'?2.2:3.4,shadow:tier=='netherite'?2:2.2,speeds:{walk:tier=='netherite'?SPEEDS.titan:SPEEDS.centipede},
 tracking:{yaw:90},strikes:{cleave:.6,raise_dead:2,chain_drag:1.5},warnings:{default:STAGES[tier]},parts:{playing_chain_drag:{show:['chain_long']}}});
export const boss=tier=>nightEdge(Z.solidGlow(Z.ground(tier=='netherite'?animateTitan(titan()):animateCentipede(centipede()))));

function save(file,data){fs.mkdirSync(file.replace(/[^/]*$/,''),{recursive:true});fs.writeFileSync(file,data)}
if(process.argv[1]?.endsWith('zombie_bosses.mjs')){fs.mkdirSync('out/looks',{recursive:true}); // install.sh copies it, and write() places the .bbmodel
 for(const tier of['netherite','nether_star']){const m=boss(tier),id=m.id,a='out/assets/',S=settings(tier),names=new Set(m.bones.map(b=>b.name));
  for(const b of[...S.warnings.default.flat(),...Object.values(S.parts).flatMap(p=>p.show??[])])if(!names.has(b))throw Error(`${id}: no bone ${b}`);
  write(m);save(`${a}looks/zombie/${id}.json`,JSON.stringify(S,null,2)+'\n');
  save(`${a}geo/look/zombie/${id}.geo.json`,JSON.stringify(m.geo()));save(`${a}animations/look/zombie/${id}.animation.json`,JSON.stringify(m.gecko()));
  save(`${a}textures/entity/look/zombie/${id}.png`,png(m.tw,m.th,m.tex));save(`${a}textures/entity/look/zombie/${id}_glowmask.png`,png(m.tw,m.th,m.glow))}}
