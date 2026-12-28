// The Grave of Nations (#34): the Nether Star zombie is a corpse centipede, a chain of joined dead who still move one by one.
// Flat segment bones seg_1 (front) to seg_11, each pivoted at its front joint, all joints SPAN apart, so that the game
// can lay them along a path. +X is the mob's right, -Z the front. 16 pixels are a block.
// The settings and the export are in zombie_bosses.mjs, the animations in zombie_boss_anims.mjs.
import{Model}from'./kit.mjs';
import*as Z from'./zombie_lib.mjs';
import*as F from'./zombie_flesh.mjs';
const{iron,add,strut,path,chain}=Z;
const rock=F.dim(Z.rock);
const{WAXY,ASHEN,GREY,DROWNED,EARTHY,TONES,RIBS,RIBS_D,RIBS_E,RIBS_P,head,writing,bone,linen,rags,gown,black,brown,grey,oldrope,sinew,split,sleeper,taper,wrap,strands}=F;
const sides=[[1,'right'],[-1,'left']];
export const SPAN=17.7;
const N=11,D=Math.PI/180;
const vert=bone,rib=bone;
/** The spine: where each segment's front joint is, and how it is pitched (rx: how steeply it runs down to the rear). */
const PITCH=[55,60,25,0,3,-2,2,0,3,2,5],YAW=[0,0,0,4,10,12,3,-10,-13,-6,4];
function spine(){const J=[[0,56,0]];for(let i=0;i<N;i++){const a=PITCH[i]*D,b=YAW[i]*D,[x,y,z]=J[i];J.push([x+SPAN*Math.cos(a)*Math.sin(b),y-SPAN*Math.sin(a),z+SPAN*Math.cos(a)*Math.cos(b)])}return J}
const TAPER=[1,1,1,1,.97,.94,.9,.86,.8,.73,.64];

export function centipede(){
 const m=new Model('zombie_nether_star',512,512,23),J=spine();
 m.bone('root',null,[0,0,0]).bone('body','root',[0,22,J[4][2]]);
 for(let i=0;i<N;i++)m.bone('seg_'+(i+1),'body',J[i],[PITCH[i],YAW[i],0]);
 /** World point -> the frame that segment i's cubes are built in, and back. In that frame +y is the back, +z rearward. */
 const local=(i,w)=>{const a=PITCH[i]*D,b=YAW[i]*D,d=w.map((v,k)=>v-J[i][k]),x=Math.cos(b)*d[0]-Math.sin(b)*d[2],z=Math.sin(b)*d[0]+Math.cos(b)*d[2];
  return[J[i][0]+x,J[i][1]+Math.cos(a)*d[1]+Math.sin(a)*z,J[i][2]-Math.sin(a)*d[1]+Math.cos(a)*z]};
 const world=(i,p)=>{const[x,y,z]=p.map((v,k)=>v-J[i][k]),a=PITCH[i]*D,b=YAW[i]*D,Y=Math.cos(a)*y-Math.sin(a)*z,Z_=Math.sin(a)*y+Math.cos(a)*z;return[J[i][0]+Math.cos(b)*x+Math.sin(b)*Z_,J[i][1]+Y,J[i][2]-Math.sin(b)*x+Math.cos(b)*Z_]};
 /** A limb from a point of the segment to a hand or foot somewhere in the world, bending outward. Two bones. */
 const limb=(i,name,from,to,{lower,arm=true,skin=WAXY,sleeve,bend=[0,6,0],th=3,l1=15,l2=17}={})=>{const a=world(i,from),d=to.map((v,k)=>v-a[k]),len=Math.hypot(...d),u=d.map(v=>v/len);
  const reach=Math.min(len,l1+l2-.5),t=(l1*l1-l2*l2+reach*reach)/(2*reach),h=Math.sqrt(Math.max(0,l1*l1-t*t));
  const dot=bend.reduce((n,v,k)=>n+v*u[k],0),p=bend.map((v,k)=>v-dot*u[k]),pl=Math.hypot(...p)||1,el=a.map((v,k)=>v+u[k]*t+p[k]/pl*h),end=a.map((v,k)=>v+u[k]*reach);
  const low=lower||name+'_lower';m.bone(name,'seg_'+(i+1),local(i,a));m.bone(low,name,local(i,el));
  const A=local(i,a),E=local(i,el),H=local(i,end);
  const whole=i<3,thick=Math.max(4,[7,6,8,6,7][(i*2+name.length)%5]-(i>8?1:0)),thin=4;
  if(whole)taper(m,name,A,E,th+5,th+2,skin,'limb');else strut(m,name,A,E,thick,skin,'limb');if(sleeve&&whole)add(m,name,'sleeve',A.map((v,k)=>v+(E[k]-v)*.22-(th+3)/2),[th+3,th+3,th+3],sleeve,[24,16,20]);
  if(whole){taper(m,low,E,H,th+2,th,skin,'limb',.4);add(m,low,'joint',E.map(v=>v-(th+1)/2),[th+1,th+1,th+1],skin,[35,25,30])}
  else{strut(m,low,E,H,thin,skin,'limb');add(m,low,arm?'elbow_knob':'knee',E.map(v=>v-2.5),[5,5,5],skin,[35,25,30]);
   // the muscle below the joint
   if(!arm)strut(m,low,E.map((v,k)=>v+(H[k]-v)*.08),E.map((v,k)=>v+(H[k]-v)*.55),5,skin,'muscle')}
  // the hand lies flat on what it holds; fingers spread forward. A foot drags its toes
  const down=end[1]<3,[ex,ey,ez]=end;
  if(arm){const P=local(i,[ex,ey+.5,ez-1]);add(m,low,'hand',[P[0]-2.5,P[1]-1.5,P[2]-2],[5,3,4],skin,[-PITCH[i],0,0],P);
   strut(m,low,local(i,[ex,ey+.4,ez-2]),local(i,[ex+1,down?.7:ey-5,ez-2-(down?6:4)]),2,bone,'finger')}
  else{const P=local(i,[ex,ey+1,ez-2]);add(m,low,'foot',[P[0]-2.5,P[1]-2,P[2]-3],[5,4,6],skin,[-PITCH[i],0,0],P);}};
 /** One of their heads, half sunk in its own body: a skull under skin, its face asleep. kind says who it was. */
 const lolling=(i,at,side,kind,rot)=>{const seg='seg_'+(i+1),O=J[i],p=[O[0]+at[0],O[1]+at[1],O[2]+at[2]],H=(n,f,sz,mat,r=rot)=>add(m,seg,n,f.map((v,k)=>p[k]+v*1.2),sz.map(v=>v*1.2),mat,r,p);
  const sk=TONES[(i*3)%5];if(i==99)strut(m,seg,[O[0]+side*2,O[1],O[2]+at[2]+2],p,4,sk,'neck');
  H('face',[-3.5,-4.5,-4.6],[7,9,5],sleeper(sk,{open:kind=='monk'||kind=='soldier'?1:0}));H('skull',[-4,-2,-2.6],[8,7,7],sk);
  const hairs=(mat,N_,len)=>{const n=2;for(let k=0;k<n;k++){const g=k%2?1:-1,z=-3.6+k*1.1;H('hair',[g*(4.1+(k%3)*.3)-.5,5-len-k%3*2,z],[1,len+k%3*2,1],mat,[rot[0]+k*3-6,rot[1],rot[2]+g*(k%3)*3]);}H('hair_top',[-3,4.6,-3.4],[6,1,5],mat)};
  if(kind=='woman')hairs(brown,6,11);else if(kind=='man')hairs(black,4,6);else if(kind=='child')hairs(grey,4,4);
  else if(kind=='shrouded'){H('hood',[-4.6,4,-4],[9,2,8],linen);}
  else if(kind=='monk')H('cowl',[-4.6,3.6,-2],[9,3,7],rags);
 };
 /** The line of spines on segment i, on top of the back at height t: one unbroken row from the shoulders to the tail. */
 const spines=(i,t,k)=>{const s='seg_'+(i+1),O=J[i];if(i<0)strut(m,s,[0,O[1]+t-1.5,O[2]-1],[(i%3-1)*.8,O[1]+t-1.5,O[2]+SPAN+1],2,sinew,'cord');
  const V=2;for(let v=0;v<V;v++){const z=O[2]+.6+v*SPAN/V+((i+v)%3-1)*.9,a=((i*3+v)%5)-2,h=Math.max(2,[4,2,3,3,5][(i+v*2)%5]*k),w=Math.max(2,3*k);add(m,s,'vertebra',[-w/2+a*.5,O[1]+t-1,z],[w,h,2+(i+v)%2],vert,[-22+a*5,a*9,a*7],[a*.5,O[1]+t,z+1.5])}};
 // ---- the trailing bodies: real torsos, one spine running into the next. No two are of a size; some lie on their
 // sides, and skin has stretched and torn between them
 const SAG=[0,0,0,1,-5,2,-3,1,-6,-2,0];
 const KIND=['soldier','shrouded','woman','monk','man'];
 const GIRTH=[1,1,1,1.18,.82,1.08,.78,1.14,.86,.94,.8],ROLL=[0,0,0,8,-74,16,96,-12,58,-104,30],SHIFT=[0,0,0,0,1.5,-1.5,2,-2,1,-1,0];
 for(let i=3;i<N;i++){const s='seg_'+(i+1),O=[J[i][0],J[i][1]+SAG[i],J[i][2]],k=TAPER[i]*GIRTH[i],sk=TONES[(i*3)%5],roll=ROLL[i],piv=[O[0],O[1],O[2]+9],side=i%2?1:-1,ribsOf=[RIBS_D,RIBS,RIBS_D,RIBS_P,RIBS_E][(i*3)%5];
  const B=(n,f,sz,mat,rot=[0,0,0])=>add(m,s,n,[O[0]+f[0]*k+SHIFT[i],O[1]+f[1]*k,O[2]+f[2]],[sz[0]*k,sz[1]*k,sz[2]],mat,[rot[0],rot[1],rot[2]+roll],piv);
  // one mass runs from joint to joint and into the next, with the chest and the hips of each body still to be told
  B('mass',[-6,-5.5,-1],[12,11,SPAN+3],split(sk,{n:1,glow:0}),[0,side*3,0]);
  B('ribcage',[-7.5,-6,-1],[15,13,10],i%2?ribsOf:sk,[-4,side*3,0]);
  B('belly',[-6,-9+(i%3),5],[12,9,11],[GREY,WAXY,GREY,DROWNED][i%4],[3,side*5,side*6]);
  B('hips',[-6.5,-4.5,11],[13,10,9],sk,[6,-side*4,side*8]);
  // skin drawn from one back to the next
  if(i%2)add(m,s,'drawn_skin',[O[0]+side*5*k-2,O[1]-6*k,O[2]+8],[4,10*k,SPAN-4],F.sinew,[0,side*5,side*8]);
  // what each was buried in, in tatters
  if(i==3)B('shroud',[-7.6,-6,8],[3,12,9],linen,[0,0,9]);if(i%3==1)B('shroud',[5,-7,2],[2,13,11],rags,[0,0,-12]);
  if(i==6){B('gown',[-6.6,-6,7],[13,11,10],gown,[0,0,5]);B('gown_fall',[-7,-14,9],[2,10,9],gown,[0,0,14]);}
  
  
  if(i==5)strands(m,s,[0,1].map(n=>{const g=n%2?1:-1;return[1,[O[0]+g,O[1]+6*k,O[2]+1+n*1.3],[O[0]+g*(7+n*.3)*k,O[1]+2,O[2]+2+n*1.8],[O[0]+g*(8+n*.4)*k,O[1]-6-n%3*2,O[2]+1+n*2.2]]}),i==5?black:brown);
  
 // six of them have kept their heads, turned out or up, each asleep its own way
  const who={3:'soldier',4:'woman',5:'shrouded',6:'man',8:'monk',9:'child'}[i];
  if(who){const up=i==5||i==8;lolling(i,[side*9.5*k,(up?6:2)+SAG[i],7],side,who,up?[52,-side*34,side*8]:[8+(i%3)*8,-side*(66+i*7%20),side*(6+i%4*5)]);}
  // its limbs are the chain's feet, and move as one wave: planted wide in groups, then one lifted
  for(const[sg,n]of sides){const phase=(i+(sg>0?0:2))%4,w=(dx,y,dz)=>{const p=world(i,[O[0],J[i][1],O[2]+dz]);return[p[0]+sg*dx*(.28+.66*TAPER[i]),y,p[2]+[0,3,-2,2,-3][(i+(sg>0?1:3))%5]]};
   const o=(z)=>[O[0]+sg*6*TAPER[i],J[i][1]-2,O[2]+z],opts={skin:sk,sleeve:(i+phase)%4==1?(i%2?linen:rags):undefined,th:i%3==0?3:i%3==1?2:3,low:[3,4,5,6,8,9].includes(i),l1:15*(.25+.75*TAPER[i]),l2:17*(.25+.75*TAPER[i])};
   if(phase==0)limb(i,`${s}_leg_${n}`,o(12),w(21,.9,-1),{...opts,arm:false,bend:[sg*3,opts.low?3:7,1]});
   else if(phase==1){limb(i,`${s}_arm_${n}`,o(3),w(22,.9,-5),{...opts,bend:[sg*3,opts.low?3:6,1]});if(sg>0?i%4<2:i>8)limb(i,`${s}_leg_${n}`,o(13),w(18,.9,21),{...opts,arm:false,bend:[sg*3,opts.low?3:7,-1]});}
   else if(phase==2)limb(i,`${s}_arm_${n}`,o(4),w(19,.9,18),{...opts,bend:[sg*3,opts.low?3:7,-1]});
   else limb(i,`${s}_arm_${n}`,o(4),w(20,.9,-11),{...opts,bend:[sg*3,opts.low?4:8,2]});}}
 // ---- the reared third: one long thin trunk of several chests run together, its lower arms folded as in prayer
 for(let i=0;i<3;i++){const s='seg_'+(i+1),O=J[i],sk=[GREY,DROWNED,WAXY][i],w=[10,9,11][i],d=[9,8,9][i];
  const B=(n,f,sz,mat,rot)=>add(m,s,n,[O[0]+f[0],O[1]+f[1],O[2]+f[2]],sz,mat,rot);
  B('chest',[-w/2-2,-d/2-1.5,-2],[w+4,d+3,12],[RIBS_P,split(DROWNED,{n:1}),RIBS][i],[0,[4,-6,3][i],[5,-8,10][i]]);
  B('belly',[-w/2-.5,-d/2-.5,7],[w+1,d+1,14],split(sk,{n:1}),[0,[-3,4,-2][i],[-4,6,-7][i]]);
  for(const g of[-1,1])strut(m,s,[g*(w/2),O[1]-1-g,O[2]+2],[g*4,O[1]-g,O[2]+SPAN+1],5,g>0?GREY:sk,'flank');
  if(i==1)for(const v of[0,1])strut(m,s,[1.5,O[1]-d/2-2,O[2]+3+v*4],[w/2+3,O[1]-d/2,O[2]+5+v*3.6],1,rib,'rib');
  if(i<1)for(const g of[-1,1]){const root=[g*(w/2-.5),O[1]-1,O[2]+3],elbow=[g*(w/2+4.5),O[1]-d/2-1,O[2]+13],hand=[g*1.5,O[1]-d/2-5,O[2]+7],name=`${s}_prayer_${g>0?'right':'left'}`;
   m.bone(name,s,root).bone(name+'_lower',name,elbow);strut(m,name,root,elbow,5,sk,'folded_arm');strut(m,name+'_lower',elbow,hand,4,sk,'folded_arm');
   add(m,name+'_lower','palm',[g>0?.2:-2.2,hand[1]-2,O[2]+1],[2,3,6],WAXY,[0,-g*6,0]);for(const v of[1])strut(m,name+'_lower',[g*1.2,hand[1]-1.6+v,O[2]+1],[g*.6,hand[1]-1+v,O[2]-5+v],1,WAXY,'finger')}
  if(i==1){const w0=world(1,[0,O[1]-d/2-7,O[2]+5]),H0=local(1,w0),up=(n,f,sz,mat)=>add(m,n,'praying_hand',[H0[0]+f[0],H0[1]+f[1],H0[2]+f[2]],sz,mat,[-PITCH[1],0,0],H0);
   for(const g of[-1,1]){const name=`${s}_prayer_${g>0?'right':'left'}`,root=[g*(w/2-.5),O[1]-1,O[2]+3],elbow=local(1,[g*11,w0[1]-9,w0[2]+5]),wrist=local(1,[g*1.6,w0[1]-3,w0[2]]);
    m.bone(name,s,root).bone(name+'_lower',name,elbow);taper(m,name,root,elbow,6,4,sk,'folded_arm');taper(m,name+'_lower',elbow,wrist,5,3,sk,'folded_arm');
    up(name+'_lower',[g>0?.2:-2.2,-3,-1.4],[2,5,3],WAXY);for(let v=0;v<2;v++)up(name+'_lower',[g>0?.2:-1.2,2,-1.8+v*2],[1,6-v%2,1],v==1?WAXY:GREY);}}
  if(i==2){B('shroud_wound',[-6.4,-5,9],[13,10,5],linen,[0,0,9]);B('hips',[-6,-5,13],[12,9,9],EARTHY,[0,0,-6]);B('shroud_fall',[5,-14,11],[2,11,8],linen,[0,0,-14]);}
  else if(i==0)B('torn_shroud',[[-6,3][i],-d/2-1.4,4],[3,1,14],linen,[0,[14,-18][i],0]);}
 for(const[sg,n]of sides)limb(2,`leg_${n}`,[J[2][0]+sg*5,J[2][1]-3,J[2][2]+15],[sg*17,.9,J[3][2]-(sg>0?11:2)],{lower:`shin_${n}`,arm:false,skin:GREY,sleeve:rags,bend:[sg*3,3,-2],th:4,l1:19,l2:20});
 for(const i of[1,5,8])spines(i,[4.6,4.2,4.8,6,6,6,6,6,6,6,6][i]*TAPER[i]+(i>2?[0,0,0,1,-5,2,-3,1,-6,-2,0][i]:0),TAPER[i]);
 // two of the bodies still reach up out of the back on their own
 for(const[i,sg,dx,h,dz]of[[5,1,13,19,-4],[8,-1,14,15,7]]){const O=J[i],side=sg>0?'right':'left';
  limb(i,`seg_${i+1}_reach_${side}`,[O[0]+sg*5,O[1]+2,O[2]+9],world(i,[O[0]+sg*dx,O[1]+h,O[2]+9+dz]),{skin:TONES[(i*3)%5],bend:[sg*5,0,4],l1:12,l2:14});}
 // ---- the gravestone, strapped high on the back over the spines: torn off, it bares them
 m.bone('grave','seg_1',[0,J[0][1]+6,J[0][2]+4]);
 {const[x,y,z]=J[0],P=[x,y+8,z],G=(n,f,sz,mat)=>add(m,'grave',n,[x+f[0],y+f[1],z+f[2]],sz,mat,[-4,0,5],P);
  G('slab',[-10,8,-9],[20,4,24],writing(rock,['up','east','west']));G('slab_shoulder',[-8,8,-13],[16,4,4],rock);G('slab_cap',[-4,8,-16],[8,4,3],rock);G('slab_foot',[-11,7,15],[22,5,4],rock);
  // the back has grown up over its edges, and cords have drawn themselves across it
  for(const[f,sz,mat]of[[[-12,5,-2],[5,7,10],ASHEN],[[7,5,6],[6,7,9],GREY],[[6,4,14],[6,8,5],split(Z.bruised,{n:1})]])add(m,'seg_1','grown',[x+f[0],y+f[1],z+f[2]],sz,mat,[-4,0,5],[x,y+8,z]);
  for(const dz of[8])path(m,'grave',[[x-11,y+8,z+dz],[x-6,y+13,z+dz+2],[x+4,y+12.6,z+dz-2],[x+11,y+7,z+dz]],[2,1,2],sinew,'sinew');
}
 // ---- the top of it, upright (the bone undoes the first segment's pitch, so these are world coordinates)
 m.bone('torso','seg_1',J[0],[-PITCH[0],0,0]);
 const[,Y,Z0]=J[0],C=[0,Y+9,Z0-5],hp=[0,Y+17,Z0-10];
 taper(m,'torso',[0,Y-3,Z0+2],C,11,14,split(ASHEN,{n:1,glow:1}),'breast');
 const T=(n,f,sz,mat,rot,p)=>add(m,'torso',n,[C[0]+f[0],C[1]+f[1],C[2]+f[2]],sz,mat,rot,p);
 T('chest',[-8,-6,-4],[16,13,11],RIBS,[30,0,0]);T('belly',[-6,-12,-1],[12,9,10],GREY,[22,0,6]);
 for(let v=0;v<2;v++)strut(m,'torso',[C[0]+1,C[1]-3+v*3.4,C[2]-7+v*1.7],[C[0]+7.6,C[1]-3+v*3.6,C[2]-4+v*1.6],1,rib,'rib');
 strut(m,'torso',[C[0]-1,C[1]+5,C[2]-4],[C[0]-10,C[1]+6,C[2]-1.6],2,rib,'collar_bone');
 for(const g of[-1,1])T('shoulder',[g*9-4.5,0,-4],[9,8,9],g>0?GREY:ASHEN,[15,g*14,g*24]);
 T('torn_shroud',[-8,-6,-7],[4,16,1],linen,[28,0,-34]);T('shroud_back',[-7,-8,6],[14,14,2],linen,[30,0,4]);
 taper(m,'torso',C,[hp[0],hp[1],hp[2]+2],10,8,ASHEN,'neck');for(const g of[-1,1])strut(m,'torso',[C[0]+g*8,C[1]+4,C[2]-1],[hp[0]+g*3,hp[1]-1,hp[2]+1],4,GREY,'neck_skin');
 m.bone('look','torso',hp).bone('head','look',hp,[0,0,7]);
 const H=(n,f,sz,mat,rot)=>add(m,'head',n,[hp[0]+f[0],hp[1]+f[1],hp[2]+f[2]],sz,mat,rot);
 head(m,'head',[hp[0],hp[1]-5,hp[2]-8],{w:12,h:18,side:WAXY,lids:true});
 // a face with bones under it: a hanging brow, jutting cheeks and jaw, and the eyes deep between them
 for(const g of[-1,1]){H('brow_ridge',[g*3.2-2.5,7,-10.4],[5,2,3],WAXY,[10,0,g*-14]);H('cheek_bone',[g*4.6-1.5,1,-9.8],[3,3,3],WAXY,[0,g*24,g*22]);
  H('cheek_hollow',[g*3.6-1.5,-2,-8.4],[3,3,1],F.dim(WAXY,.6));H('jaw_angle',[g*5-1,-4,-8],[2,4,4],WAXY,[0,g*12,g*-10])}
 H('brow_root',[-1,7,-9.6],[2,2,2],WAXY);H('jaw_point',[-2,-6,-10],[4,3,3],WAXY,[-8,0,0]);
 m.bone('gullet','head',[0,hp[1]-2,hp[2]-6]);add(m,'gullet','gullet',[hp[0]-1,hp[1]-2,hp[2]-6],[2,1,1],Z.dark);
  // long wet hair from the crown
 strands(m,'head',[[1,[-2,13.6,-4],[-6.2,10,-6.2],[-6,-2,-6]],[1,[-1,14,-1],[-6.4,11,-1],[-7.6,-6,-1]],[1,[0,14,2],[-5.4,10,5],[-4,-10,6]],
  [1,[1,14,0],[6.4,11,1],[8,-7,1]],[2,[0,14,4],[-1,10,8.6],[0,-10,9]]].map(([t,...p])=>[t,...p.map(q=>[hp[0]+q[0],hp[1]+q[1],hp[2]+q[2]])]),black);
 // ---- the topmost arms, the only pair that reaches out, and the chain
 for(const[s,n]of sides){const sh_=[s*11,C[1]+4,C[2]],el=[s*(s<0?22:20),C[1]+(s<0?-10:-6),C[2]-(s<0?7:11)],hand=s<0?[s*20,C[1]-28,C[2]-22]:[s*16,C[1]-19,C[2]-28];
  m.bone('arm_'+n,'torso',sh_).bone('forearm_'+n,'arm_'+n,el).bone('item_'+n,'forearm_'+n,hand);
  taper(m,'arm_'+n,sh_,el,10,7,s>0?GREY:ASHEN,'upper_arm');taper(m,'forearm_'+n,el,hand,8,4,s>0?ASHEN:DROWNED,'forearm',.55);add(m,'forearm_'+n,'elbow',el.map(v=>v-3.5),[7,7,7],GREY,[25,20,15]);
  add(m,'forearm_'+n,'palm',[hand[0]-2.5,hand[1]-2.5,hand[2]-1.5],[5,5,2],ASHEN,[-20,0,s*8]);
  for(const[k,l]of[[-2,10],[0,13],[2,11]])strut(m,'forearm_'+n,[hand[0]+k,hand[1]-1.5,hand[2]],[hand[0]+k*1.9,hand[1]-l,hand[2]-3-l*.2],1,bone,'finger');
  add(m,'forearm_'+n,'wrist_rope',el.map((v,k)=>v+(hand[k]-v)*.8-2),[4,3,4],oldrope,[20,s*30,s*14]);
  if(s>0)m.bone('chain_right','forearm_right',hand).bone('chain_right_2','chain_right',hand);
  if(s<0){const c=[hand[0]-2,hand[1]+3,hand[2]],a=[c[0]-3,6,c[2]+7],b=[c[0]-5,5,c[2]+22],e=[c[0]-2,5,c[2]+34];m.bone('chain_left','forearm_left',c).bone('chain_left_2','chain_left',a);
   chain(m,'chain_left',[c,a],2);chain(m,'chain_left_2',[a,b,e],2);add(m,'chain_left_2','weight',[e[0]-4,2,e[2]-2],[8,6,8],iron,[0,25,0])}}
 embers(m,J,hp,C);
 warnings(m,J,hp,C);
 husk(m);
 Z.pack(m);return m}

/** What hangs on each trailing segment goes into a bone of its own, which an animation may move: the game moves the
 * segment. For its death. */
function husk(m){for(let i=4;i<=11;i++){const seg='seg_'+i,at=m.bones.findIndex(b=>b.name==seg),name='husk_'+i,next='seg_'+(i+1);
  for(const b of m.bones)if(b.parent==seg&&b.name!=next)b.parent=name;
  m.bone(name,seg,m.bones[at].pivot);const h=m.bones.pop();h.cubes=m.bones[at].cubes;m.bones[at].cubes=[];m.bones.splice(at+1,0,h)}}
/** Green wounds along the whole length, so that its size shows at night. */
function embers(m,J,hp,C){const E=(b,p)=>F.onSkin(m,b,p,6);
 for(const[i,g]of[[4,1],[6,-1],[9,1],[11,-1]]){const O=J[i-1];E('seg_'+i,[g*7.8*Math.max(.75,TAPER[i-1]),O[1]+3,O[2]+6])}
 for(const g of[-1,1])E('torso',[C[0]+g*12.4,C[1]+5,C[2]-3]);
 for(const x of[-4,1])add(m,'head','eye',[hp[0]+x,hp[1]+4.5,hp[2]-8.2],[3,2,1],F.eye);}
/** The grave light climbs from the tail to the head: each segment's flanks and spine, the breast, the stone, the face. */
function warnings(m,J,hp,C){
 const light=(f,w,h,r)=>(x,y)=>[...Z.mix(Z.GREEND,Z.GREEN,.3+r()*.7),1];
 for(let i=3;i<N;i++){const b='warn_seg_'+(i+1),O=J[i],k=Math.max(.75,TAPER[i]),x=9.6*k,y=O[1];m.bone(b,'seg_'+(i+1),O);
  for(const g of[-1,1])for(const z of[2,7.5])path(m,b,[[g*x*.6,y+6*k,O[2]+z],[g*x,y+1,O[2]+z+2],[g*x*.8,y-5*k,O[2]+z+4]],2,light,'grave_light');
  strut(m,b,[0,y+8.6*k,O[2]+1],[0,y+8.6*k,O[2]+SPAN-2],2,light,'grave_light')}
 m.bone('warn_chest','torso',C);
 for(const g of[-1,1])for(let v=0;v<3;v++)strut(m,'warn_chest',[C[0]+g*.6,C[1]-5.6+v*3.4,C[2]-9+v*1.7],[C[0]+g*8.4,C[1]-4.4+v*3.6,C[2]-6+v*1.6],2,light,'grave_light');
 strut(m,'warn_chest',[0,C[1]-14,C[2]-3],[0,C[1]+4,C[2]-9],2,light,'grave_light');
 {const[x,y,z]=J[0],P=[x,y+8,z];m.bone('warn_grave','grave',P);const G=(f,sz)=>add(m,'warn_grave','grave_light',[x+f[0],y+f[1],z+f[2]],sz,light,[-4,0,5],P);
  G([-1.5,12,-9],[3,1,20]);G([-7,12,-4],[14,1,3]);for(const s of[-1,1])G([s*10-.5,9,-9],[1,2,24])}
 m.bone('warn_face','head',hp);
 for(const x of[-4.6,.6])add(m,'warn_face','grave_light',[hp[0]+x,hp[1]+4,hp[2]-8.4],[4,3,1],light);
 add(m,'warn_face','grave_light',[hp[0]-3,hp[1]-4,hp[2]-8.6],[6,4,1],light);
 // the chain it throws: the weight flies far out on it
 m.bone('chain_long','chain_left_2',m.bones.find(b=>b.name=='chain_left_2').pivot);
 {const e=m.bones.find(b=>b.name=='chain_left_2').pivot;chain(m,'chain_long',[e,[e[0]+2,e[1]-2,e[2]+22],[e[0]+1,e[1]-3,e[2]+44]],2)}}

