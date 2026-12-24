// The Nether Star form, the Star-Eater: tall, starved and too still.
import{Model,sh,mix,wave}from'./kit.mjs';
import{V,VD,sky,write,solid}from'./enderman_lib.mjs';
import{skin,cloth,lining,sheen,ribs,bonem,pale,tip,strut,chain,drape,fray,veins,burn,shard,HERALD_CLOTH}from'./enderman_parts.mjs';

/** Wet strands, soft, with a rare glint. */
const hair=(f,w,h,r)=>(x,y)=>r()<.08?[84,78,112,.2]:[...sh([46,38,60],.85+r()*.3),0];
/** The skin of the two hands that hold the wound shut: paler than the shroud, dimmer than what hangs below. */
/** The back of a hand by shading alone: three tendons that fan from the wrist into three knuckles. t0: where this piece begins. */
const back=(t0,span)=>(f,w,h,r,c)=>{const b=grip(f,w,h,r,c);return f!='north'&&f!='south'?b:(x,y)=>{const v=b(x,y),t=t0+span*(y+.5)/h,u=(x+.5)/w-.5,
 near=Math.min(...[-.32,0,.32].map(k=>Math.abs(u-k*(.45+.55*t))*w));
 let k=near<.6?1.2:near<1.4?.82:.95;if(t>.8)k=near<.8?1.4:.7;else if(t>.68&&near<.9)k=.68;
 return[...sh(v.slice(0,3),k),v[3]*k]}};
const grip=pale(.7,.3),ridge=pale(.8,.34);

// The head in profile, chin to crown: height, front and back (z from the neck end, forward is negative), half width.
const PROFILE=[[0,-7,-4.2,1.6],[1.5,-7.3,-3,2.1],[3.5,-6.5,-2.2,2.7],[5.5,-5.7,-1,2.8],[7.5,-5.6,0,3],[9.5,-6.9,1,3.8],[11.5,-6.6,2,3.8],[13.5,-6.7,2.7,3.85],
 [15.5,-8.4,3,4],[17,-7.9,3,4],[19,-7.1,2.6,3.75],[20.5,-6.2,1.8,3.2],[21.5,-5,.6,2.2],[22,-4.4,0,1.7]];
const at=(Y,k)=>{let i=1;while(i<PROFILE.length-1&&PROFILE[i][0]<Y)i++;const a=PROFILE[i-1],b=PROFILE[i],t=Math.max(0,Math.min(1,(Y-a[0])/(b[0]-a[0])));return a[k]+(b[k]-a[k])*t};
const F=Y=>at(Y,1),B=Y=>at(Y,2),W=Y=>at(Y,3);
// The hollows: per row of the face, where the hole begins (beside the nose) and ends (at the rim). Not alike.
const HOLLOW={'-1':{10:[1,2.75],11:[.55,3],12:[.45,3.1],13:[.6,3],14:[1.15,2.65]},1:{9:[1.35,2.65],10:[.9,2.95],11:[.75,3],12:[.9,2.9],13:[1.4,2.55]}};
const EYE={'-1':[-1.85,12.5],1:[1.9,11.7]};
const near=(X,Y)=>{const[cx,cy]=EYE[X<0?'-1':1];return((X-cx)/1.6)**2+((Y-cy)/2.7)**2};
/** The face: without a mouth, only soft shadow; black inside the hollows, and pale running out into black toward the back. */
const visage=(x,y0,z)=>(f,w,h,r,c)=>{const soft=(X,Y,cx,cy,rx,ry)=>Math.exp(-(((X-cx)/rx)**2+((Y-cy)/ry)**2));
 return(i,j)=>{const Y=(f=='up'?c.from[1]+c.size[1]:f=='down'?c.from[1]:c.from[1]+h-j-.5)-y0,
  X=(f=='north'||f=='up'||f=='down'?c.from[0]+w-i-.5:f=='east'?c.from[0]+c.size[0]:f=='west'?c.from[0]:c.from[0]+i+.5)-x,
  Z=f=='east'?c.from[2]+w-i-.5:f=='west'?c.from[2]+i+.5:f=='up'||f=='down'?c.from[2]+c.size[2]-j-.5:c.from[2],deep=Z-z-F(Y),
  side=f=='east'||f=='west',inner=side&&Math.abs(X)<W(Y)-.3;
  if(f=='south')return[24,20,32,0];
  if(inner||(f=='north'&&deep>1.5)||((f=='up'||f=='down')&&deep>.6&&near(X,Y)<1.5))return[7,4,12,0];
  let k;
  if(f=='north'||((f=='up'||f=='down')&&deep<1)){k=1.02-.3*Math.min(1,(Math.abs(X)/4.4)**3);
   k+=.12*soft(X,Y,0,10.5,.8,3.4)+.07*soft(X,Y,0,18,3,2.4);                       // bridge and forehead
   k-=.34*soft(X,Y,-2.8,6.5,1.2,2.8)+.38*soft(X,Y,2.8,6.2,1.2,3);                 // sunken cheeks
   k-=.24*soft(X,Y,0,6,1.6,1)+.18*soft(X,Y,0,-.5,4,2);                            // under the nose, the long jaw
   k*=1-.55*Math.exp(-Math.max(0,near(X,Y)-.7)*1.5)}                              // the soft edge of the hollows
  else k=.82;
  if(f=='down')k*=1.18;if(f=='up')k*=.86;                                       // ledges read as the face they belong to
  let col=sh([182,174,190],k),glow=.34*Math.max(0,k);
  if(deep>1){const t=Math.min(1,(deep-1)/5.5);col=mix(col,[24,20,32],t);glow*=1-t}
  return[...col,glow]}};

/** The long face, halved on the two head bones; (x, y0) is the chin and z the end of the neck. */
export function skull(m,x,y0,z){
 m.bone('head_right','head',m.bones.find(b=>b.name=='head').pivot).bone('head_left','head',m.bones.find(b=>b.name=='head').pivot);
 const face=visage(x,y0,z);
 // slices one pixel high, each placed freely, so that the profile and the outline are curves and not plates
 for(const[s,b]of[[1,'head_right'],[-1,'head_left']])for(let k=0;k<22;k++){const Y=k+.5,f=F(Y),back=B(Y),w=W(Y),hole=HOLLOW[s][k];
  const slab=(from,to,z0,depth,name)=>m.cube(b,[s>0?x+from:x-to,y0+k,z+z0],[to-from,1,depth],face,{name:name+'_'+k});
  if(hole){slab(hole[0]-2,hole[0],f,4,'bridge');slab(w-1,w,f,4,'rim');if(w-1>hole[1]+.1)slab(hole[1],hole[1]+1,f,4,'rim_in');
   const n=Math.max(2,Math.round(back-f-3));slab(w-4,w,f+3,n,'deep')}
  else{const n=Math.max(2,Math.ceil((back-f)/2));slab(w-4,w,f,n,'face');slab(w-4,w,back-n,n,'skull')}}
 for(const[s,b,c,g]of[[-1,'head_left',[222,214,246],.92],[1,'head_right',[150,138,184],.6]]){const[px,py]=EYE[s];
  m.cube(b,[x+px-.5,y0+py-.5,z+F(py)+2.3],[1,1,1],solid(c,g),{name:'point',inflate:-.22})}
 // four thin wet strands lying on the head: each point is [height, how far across, how far back on a side]
 const front=(Y,X)=>[x+X,y0+Y,z+F(Y)-.22],flank=(Y,s,back)=>[x+s*(W(Y)+.2),y0+Y,z+F(Y)+back],top=(X,back)=>[x+X,y0+22.15,z+back];
 const edge=(Y,s,in_)=>front(Y,s*(W(Y)-in_));
 [[top(.9,-3),front(20.4,2.1),edge(18,1,.6),edge(15.8,1,.55),edge(13,1,.4),edge(10.5,1,.5),edge(8,1,.7)],
  [top(-.5,-3.4),front(20.5,-.9),front(18.6,-.2),front(16.4,.6)],
  [top(-1,-1),flank(20,-1,2.6),flank(17,-1,2),flank(13.5,-1,2.6),flank(10,-1,1.6),flank(6.5,-1,.9)]].forEach((pts,i)=>{for(let j=1;j<pts.length;j++){
   strut(m,'head',pts[j-1],pts[j],1,1,hair,'strand_'+i+'_'+j,1.4);m.bones.find(q=>q.name=='head').cubes.at(-1).inflate=-.39}});
}

export function starved(){
 const m=new Model('enderman_nether_star',256,512,71);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,62,0]);
 m.cube('body',[-4,59,-2],[8,5,5],skin,{name:'pelvis'});
 // legs: thin, and with one joint more than a leg has
 for(const[s,n]of[[1,'right'],[-1,'left']]){const hip=[s*3,61,0],a=[s*4.5,37,-4],b=[s*3.5,30,3],c=[s*4.5,3,0];
  m.bone('leg_'+n,'body',hip);chain(m,'leg_'+n,[hip,a],[3],skin,'thigh_'+n);
  m.bone('shin_'+n,'leg_'+n,a);chain(m,'shin_'+n,[a,b,c],[3,2],sheen,'shin_'+n);
  m.bone('foot_'+n,'shin_'+n,c);chain(m,'foot_'+n,[c,[s*5,1,-7]],[2],skin,'foot_'+n);
  for(const k of[-1,0,1])strut(m,'foot_'+n,[s*5+k,1,-6],[s*5+k*2.4,.5,-12+Math.abs(k)*2],1,1,tip,'toe_'+n)}
 // the trunk: a starved waist and a narrow chest, leaning toward whoever it looks at
 m.bone('torso','body',[0,62,0]);
 const spine=[[0,62,2],[0,74,3.5],[0,88,2],[0,101,-3]];
 chain(m,'torso',spine,[4,5,6],ribs,'spine',[3,4,4]);
 // the flanks of the chest beside the night: ribs, bowed, not two alike
 for(const[s,n]of[[1,'right'],[-1,'left']])[99,93,87,80].forEach((y,i)=>chain(m,'torso',[[s*1.5,y+2,2.5],[s*(5.4+(i==1)*.6-(i==3)),y,0],[s*4,y-3-(s>0?1:0),-2.8]],[1,1],bonem,'side_rib_'+n+i,[2,1],.8));
 spine.slice(1,3).forEach((p,i)=>m.cube('torso',[-1,p[1]-1,p[2]+1],[2,2,2],bonem,{name:'knot_'+i,rot:[35,0,0]}));
 for(const k of[1,-1])chain(m,'torso',[[0,103,-4],[k*4,101,-4],[k*6.5,97,-4]],[4,3],sheen,'shoulder_'+(k>0?'right':'left'));
 // what is inside: night, and one eye that looks back
 m.cube('torso',[-4,70,-2.6],[8,28,1],sky(.05,.9),{name:'sky'});m.cube('torso',[-3,66,-2.4],[6,4,1],sky(.04,.6),{name:'sky_low'});
 const eye=(f,w,h,r)=>{const art=['..####..','.#oooo#.','#oo##oo#','ooV##Voo','#ooVVoo#','.#oooo#.','..####..'];return(x,y)=>{if(f!='north')return[20,12,36,.1];
  const c=art[y]?.[x];if(y==3&&x==2)return[255,255,255,1];if(c=='o'){const k=1-.11*Math.abs(x-3.5)-(y<3?.3:0);return[...sh([214,204,226],k),.6*k]}
  if(c=='V')return[...VD,.7];if(c=='#'&&y>0&&y<6&&x>1&&x<6)return[6,3,14,0];return c=='#'?[44,30,66,.15]:[8,5,18,0]}};
 m.bone('chest_eye','torso',[0,83,-3]).cube('chest_eye',[-4,79,-4.2],[8,7,1],eye,{name:'chest_eye'});
 // two hands hold the wound shut: at each flank the back of a hand, and from it two long fingers, knuckles bent outward
 for(const[s,n]of[[1,'right'],[-1,'left']]){const R='rift_'+n,[lo,hi]=s>0?[85.6,98]:[73,92],mid=(lo+hi)/2;
  const P=(x,y,z)=>[s*x,y,z-(s<0?.4:0)];
  m.bone(R,'torso',P(8,mid,-4));
  strut(m,R,P(5,mid-9,4),P(10.5,mid-9,-4),4,4,cloth,'sleeve_'+n,1);
  // the back of the hand: narrow at the wrist, broad at the knuckles, three sinews over it
  // the back of the hand: narrow at the wrist, broad at the knuckles
  [[P(10.6,mid-11,-5),P(10.4,mid-5,-5.8),3],[P(10.4,mid-5,-5.8),P(9.8,mid+2,-6.2),5],[P(9.8,mid+2,-6.2),P(9,hi+1.5,-6)  ,7]].forEach(([a,b,w],i)=>strut(m,R,a,b,w,3,back(i/3,1/3),'back_'+n+i,.5));
  // the thumb, down along the flank
  chain(m,R,[P(11,mid-7,-6),P(10,lo-9,-8),P(6.5,lo-13,-7)],[3,2],grip,'thumb_'+n,[2,2]);
  [hi,lo].forEach((y,i)=>{const F='finger_'+n+'_'+i,at=[P(8,y,-7.4),P(4.6,y+1.4,-11),P(.2,y-.2,-10.4-i*.2),P(-4.2,y-3.6,-8)];
   m.bone(F,R,at[0]);
   m.cube(F,[at[0][0]-2,at[0][1]-2,at[0][2]-1.6],[4,4,3],ridge,{name:'knuckle_'+n+i+'0',inflate:-.35});
   chain(m,F,at,[3,3,2],grip,'phalanx_'+n+i,[3,2,2],1.2);
   [[at[1],3],[at[2],2]].forEach(([p,a],k)=>m.cube(F,[p[0]-a/2,p[1]-a/2,p[2]-a/2-.3],[a,a,a],ridge,{name:'knuckle_'+n+i+(k+1),pivot:p,rot:[0,0,s*(k?24:-18)]}));
   const v=at[3].map((q,a)=>q-at[2][a]),L=Math.hypot(...v),on=t=>at[3].map((q,a)=>q+v[a]/L*t);
   strut(m,F,at[3],on(3),2,1,ridge,'nail_'+n+i,.6);strut(m,F,on(2.8),on(5.4),1,1,pale(1),'tip_'+n+i,.3)})}
 // the cloth: long behind, down to the hips, so that legs and arms can be told apart
 const D=(n,x,y,z,len,w,o)=>drape(m,n,[x,y,z],len,w,o);
 for(const[s,n]of[[1,'right'],[-1,'left']]){
  D('mantle_back_'+n,s*4,101,4,s>0?44:49,7,{flare:5,drift:s*1.5});
  D('mantle_side_'+n,s*8,96,2,s>0?30:36,5,{flare:2.5});
  D('mantle_front_'+n,s*5.5,103,-3,s>0?9:12,3,{flare:2,drift:s*2,parts:2});
  D('waist_front_'+n,s*3,63,-2.5,s>0?11:8,3,{flare:.8,drift:s,parts:2});
  D('waist_back_'+n,s*3,64,3.5,s>0?15:19,4,{flare:2,drift:s,parts:2});
  D('waist_side_'+n,s*4.6,63,0,s>0?9:13,3,{flare:1,parts:2})}
 D('mantle_back_mid',0,99,5,38,6,{flare:5,drift:-1,mat:lining});
 // arms: down to the ground, with an elbow too many
 for(const[s,n]of[[1,'right'],[-1,'left']]){const sh_=[s*6.5,98,-4],el=[s*10.5,68+s,2],mid=[s*10,39,-4],wr=[s*11,26+s*2,-8];
  m.bone('arm_'+n,'torso',sh_);chain(m,'arm_'+n,[sh_,el],[3],skin,'upper_arm_'+n);
  m.bone('forearm_'+n,'arm_'+n,el);chain(m,'forearm_'+n,[el,mid,wr],[2,2],sheen,'forearm_'+n);
  m.bone('hand_'+n,'forearm_'+n,wr);chain(m,'hand_'+n,[wr,[s*11.3,19+s*2,-9]],[3],pale(),'palm_'+n,[2]);
  [[-1.8,-1,15],[0,.3,19],[1.8,1.2,16],[3,3,9]].forEach(([dx,spread,len],i)=>{const a=[s*(10.8+dx*.4),20+s*2,-9],b=[a[0]+s*spread*.2,a[1]-len*.62,-10],c=[b[0]-s*.5,a[1]-len,-8];
   chain(m,'hand_'+n,[a,b,c],[1,1],tip,'claw_'+n+i)});}
 // the neck: far too long
 m.bone('neck','torso',[0,101,-3]);
 const nk=[[0,101,-4],[-1,110,-6],[-1.5,118,-10],[0,124,-14],[2.5,127,-17]];
 chain(m,'neck',nk,[4,3,3,3],skin,'neck');
 // the head, laid over to one side: a person's face drawn out to twice its length
 const[x,y,z]=nk.at(-1),y0=y-4,hp=[x,y,z];
 m.bone('look','neck',hp).bone('head','look',hp,[-6,0,-30]);
 skull(m,x,y0,z);
 // knees, the second joints and elbows stand out
 for(const[s,n]of[[1,'right'],[-1,'left']]){m.cube('shin_'+n,[s*4.5-2,35,-6],[4,4,3],skin,{name:'knee_'+n,inflate:-.4,rot:[15,0,s*10],pivot:[s*4.5,37,-4]});
  strut(m,'shin_'+n,[s*3.5,30,4],[s*4.4,s>0?35:33,7],1,1,tip,'hock_spur_'+n,.6);
  strut(m,'forearm_'+n,[s*10.5,68+s,3],[s*13,s>0?76:73,6],1,1,tip,'elbow_spur_'+n,.6)}
 // small pieces in the air beside it
 for(const[x,y0_,z_,w,h,rz,mat]of[[-9,121,-10,2,3,30,skin],[9,124,-12,1,2,-40,bonem],[-12,108,-4,2,4,25,skin],[13,101,-2,2,2,45,sky(.3,1.2)],[-13,86,-6,1,3,-20,bonem],[8,135,-16,2,2,20,pale(.7,.3)],[-6,56,-9,1,1,45,sky(.3,1.2)]])shard(m,'torso',[x,y0_,z_],[w,h,1],[15,20,rz],mat);
 m.bone('item_right','hand_right',[11.3,18,-9]).bone('item_left','hand_left',[-11.3,18,-9]).bone('carried_block','body',[0,66,-12]);
 m.pack();fray(m,7);
 const around=['north','east','west','south'];
 veins(m,/^(spine|shoulder|neck|pelvis)/,{share:.6,faces:around,hot:.14});
 veins(m,/^(thigh|shin|upper_arm|forearm)/,{share:.3,faces:around});
 veins(m,/^(sleeve|foot)_/,{share:.5,faces:around,min:3});
 veins(m,/^drape_\w+_top$/,{share:.3,faces:['north','south'],min:8});
 burn(m,/^drape_\w+_end$/,.4);
 m.anims=moves(m);return m}

/** Idle: it stands perfectly still; only the head tilts, very slowly, and the fingers tighten.
 * Walk: long, soundless steps, and the head stays level. */
function moves(m){const il=12,idle={head:{r:[[0,[0,0,0]],[1.5,[0,0,0]],[7,[2,0,13]],[9.5,[2,0,13]],[12,[0,0,0]]]}};
 for(const[s,n]of[[1,'right'],[-1,'left']])for(const i of[0,1])idle['finger_'+n+'_'+i]={r:[[0,[0,0,0]],[3+i+(s<0?.6:0),[0,0,0]],[6+i,[0,s*4,s*(i?-6:6)]],[9+i*.5,[0,s*4,s*(i?-6:6)]],[12,[0,0,0]]]};
 const L=3.2,N=16,wv=f=>[...Array(N+1)].map((_,i)=>{const u=i/N*2*Math.PI;return[+(L*i/N).toFixed(4),f(Math.sin(u),Math.cos(u))]});
 const walk={torso:{r:wv((a,c)=>[0,a*3,0])},head:{r:wv(a=>[0,-a*3,0])}};
 for(const[s,n]of[[1,'right'],[-1,'left']]){walk['leg_'+n]={r:wv(a=>[a*s*19,0,0])};walk['shin_'+n]={r:wv((a,c)=>[-Math.max(0,c*s)*30,0,0])};
  walk['foot_'+n]={r:wv((a,c)=>[-a*s*19+Math.max(0,c*s)*30,0,0])};walk['arm_'+n]={r:wv(a=>[-a*s*6,0,0])};
  for(const k of['mantle_back_','waist_back_','mantle_side_'])walk[k+n]={r:wv((a,c)=>[-6-c*s*3,0,0])}}
 walk.mantle_back_mid={r:wv((a,c)=>[-7-Math.abs(a)*3,0,0])};
 m.anims={idle:{length:il,loop:'loop',keys:idle},walk:{length:L,loop:'loop',keys:walk}};
 // the lower foot stays on the ground; the neck takes the rise back out of the head
 const low=()=>Math.min(...m.quads().filter(q=>q.b.startsWith('foot_')).flatMap(q=>q.p.map(v=>v[1])));
 m.pose=null;const rest=low(),dy=[...Array(N+1)].map((_,i)=>{const t=+(L*i/N).toFixed(4);m.pose=m.sample('walk',t);return[t,+(rest-low()).toFixed(2)]});m.pose=null;
 const mean=dy.reduce((n,k)=>n+k[1],0)/dy.length;
 walk.root={p:dy.map(([t,v])=>[t,[0,v,0]])};walk.neck={p:dy.map(([t,v])=>[t,[0,+(mean-v).toFixed(2),0]])};
 return m.anims}

if(process.argv[1]?.endsWith('enderman_starved.mjs'))write(starved());
