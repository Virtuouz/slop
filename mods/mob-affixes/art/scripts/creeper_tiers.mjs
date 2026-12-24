// The creeper's looks from Leather to Diamond (#23). One skeleton, and each tier changes it further.
// Writes the files TIERS.md names to out/ (install.sh creeper_tiers copies them).
// Same bone names as walking_cataclysm. +X is the mob's right. The jaws are never animated: they hang open and still.
import{Model,char,bone,tooth,root,core,stone}from'./kit.mjs';
import{rim,bank,coldSlag,iron,soot,fire,relic,face,ground,writeLook}from'./creeper_lib.mjs';
import{animate,WALK_SPEEDS}from'./creeper_anims.mjs';
const sides=[[1,'right'],[-1,'left']];
export const TIERS=['leather','gold','iron','diamond'];
const H0=11; // height of the kiln's grate

// a burnt bone jaw, a shade paler than the hide, so that it reads against the body
const mandible=rim(stone([102,90,80],[58,50,46]),.2,.1);
const zap=()=>()=>[150,200,255,1]; // a charged creeper's sparks
/** Moves the small boxes to their own bones, which the game may leave out at a distance. */
const SMALL=/^(vertebra|toe|burnt_teeth|burnt_finger|jaw_hinge)$/;
function fine(m){for(const b of[...m.bones]){const small=b.cubes.filter(c=>SMALL.test(c.name));if(!small.length)continue;
  b.cubes=b.cubes.filter(c=>!small.includes(c));m.bone(b.name+'_fine',b.name,[...b.pivot]);m.bones.at(-1).cubes.push(...small);}
 return m}
export function creeper(t){
 const single=t>0; // Leather keeps today's split jaw; from Gold up one slack jaw hangs
 const gold=t==1,husk=t==2,kiln=t==3;
 const m=new Model('creeper_'+TIERS[t],kiln?256:128,kiln?256:t==2?192:128,77+t);
 const base=[[52,47,47],[45,41,42],[46,41,41],[40,36,38]][t],skin=[[52,47,47],[45,41,42],[78,68,62],[40,36,38]][t],k=t<2?.36:.24,g=t<2?.24:.14;
 const hide=rim(bank(char([.35,.15,.3,.2][t],base),[.45,.3,.6,.6][t]),k,g),mask=rim(char(0,skin),k,g); // the face has no cracks
 const wood=rim(bank(root,[.35,.15,.4,.5][t]),k,g),bn=rim(bone,.15,t<2?.14:.06),slag=coldSlag;
 // ---- measures: Gold is tall and starved, Iron broad and heavy
 const hip=[8,11,9,11][t],len=[9,11,13,16][t],hx=[2.5,2,3.5,7][t],top=hip+len;
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hip,1]);
 m.cube('body',kiln?[-7,hip-3,-4]:husk?[-4,hip-2,-2]:[-2,hip-1,-1],kiln?[14,5,11]:husk?[9,4,7]:[4,3,4],kiln?iron:hide,{name:'pelvis'});
 m.bone('torso','body',[0,hip,2],[[-12,-10,-14,-7][t],0,[2,-4,-8,-3][t]]);
 const T=(f,s,mat,name,o={})=>m.cube('torso',f,s,mat,{name,...o});
 // ---- spine
 if(gold){ // the back arches up and over, higher than the head, with nothing left on it
  [[hip,1],[hip+3,2.5],[hip+6,4],[hip+9,5],[top+1,4.6],[top+3.4,3],[top+4.2,.5]].forEach(([y,z],i)=>{
   T([-1,y,z],[2,3,2],bn,'spine',{rot:[[18,22,16,0,-24,-58,-78][i],0,0]});if(i>1)T([-.5,y+1,z+2],[1,1,i==4?3:2],bn,'vertebra',{rot:[-20,0,0]});});
 }else{T([-1,hip,2],[2,len,2],wood,'spine');for(let i=0;i<2;i++)T([-.5,hip+2+i*3,3.5],[1,2,2],bn,'vertebra',{rot:[-25,0,0]});}
 for(const[s,n]of sides)m.bone('ribs_'+n,'torso',[s,top-4,3]);
 const rw=[5,4,7,9][t];
 if(!kiln)for(let i=0;i<(gold?4:3);i++)for(const[s,n]of sides){
  const y=top-3-i*(gold?2.6:3)+(s>0?0:-.7),w=rw-[0,0,1,2][i],caved=gold&&s>0&&i>0&&i<3,broken=!gold&&i==1&&s>0;
  const R=(f,sz,nm,o)=>m.cube('ribs_'+n,f,sz,bn,{name:`rib_${n}_${nm}`,...o}),X=(a,l)=>s>0?a:-a-l,W=caved?w-2:w;
  R([X(1,W-1),y,2],[W-1,1,1],'back',{rot:[0,0,s*(gold?-14:7)],pivot:[s,y,2]});
  const dy=gold?-(W-2)*.25:0;
  R([X(W-1,1),y-.4+dy,broken?0:-3],[1,1,broken?3:6],'side',{rot:[gold?14:7,0,0],pivot:[s*W,y+dy,2]});
  if(!broken&&!(gold&&i==3))R([X(W-3,2),y-1.6+dy,-3.4],[2,1,1],'front',{rot:[0,s*30,s*(14+i*6)],pivot:[s*W,y-.8+dy,-3]});}
 // ---- what is left of the hide
 if(t==0){T([-3,hip+1,1.5],[5,3,3],hide,'belly_hide');}
 if(husk){T([-6,top-6,0],[9,7,5],hide,'chest_hide',{rot:[0,0,5]});T([-5,hip+1,0],[7,6,5],hide,'belly_hide');T([-7.5,top-9,1],[3,6,4],hide,'side_hide',{rot:[0,0,-10]});}
 if(gold){T([-1,hip+1,1],[2,2,2],soot,'gut');T([-rw,top-8,2.6],[1,5,1],hide,'hide_shred',{rot:[18,0,-6]});}
 // ---- core
 const cy=kiln?hip+7:t==0?top-4:top-4.5;
 m.bone('core','torso',[0,cy,-.5]);
 if(!kiln){const c=[4,1,3][t];m.cube('core',[-c/2,cy-c/2,-.5-c/2],[c,c,c],bank(core,[.6,.6,.9][t],[.7,.6,.8][t]),{name:'core',rot:[45,0,35]});
  T([-.5,cy+1,-.5],[1,4,1],wood,'core_vein_top',{rot:[0,0,14]});T([.5,cy-5,0],[1,5,1],wood,'core_vein_low',{rot:[0,0,-20]});}
 // ---- shoulders, never level
 if(t==0){T([-4.5,top-1,-1],[9,2,5],hide,'shoulders',{rot:[0,0,4]});
  T([-5.5,top-2.5,0],[2,3,3],hide,'shoulder_left',{rot:[0,0,24]});T([3.5,top-1.5,0],[2,3,3],hide,'shoulder_right',{rot:[0,0,-18]});
  T([-3.5,top-4,3.6],[3,5,2],hide,'back_plate',{rot:[6,-10,4]});T([1,top-5,3.6],[3,6,2],hide,'back_plate',{rot:[8,12,-5]});
  T([-3,top+.5,3],[2,4,2],hide,'shard',{rot:[38,0,14]});T([1.5,top+.5,3.5],[2,5,2],hide,'shard',{rot:[46,0,-10]});}
 if(gold){ // two bare blades, one lifted far higher
  T([-5,top-1,2],[1,6,3],bn,'blade_left',{rot:[10,0,22]});T([3.5,top-3,2],[1,4,3],bn,'blade_right',{rot:[10,0,-10]});
  T([-4,top-.5,0],[8,1,1],bn,'collar',{rot:[0,0,9]});}
 if(husk){T([-7,top-2,-1],[13,4,7],hide,'shoulders',{rot:[0,0,-5]});T([-8.5,top-4,0],[4,4,5],hide,'shoulder_left',{rot:[0,0,28]});
  m.bone('slag','torso',[4,top,1]);const S=(f,s,o={})=>m.cube('slag',f,s,slag,{name:'slag',...o});
  S([2,top-4,-2],[9,8,9],{rot:[0,12,-12]});S([5,top+2,0],[8,7,7],{rot:[8,-14,20]});S([8,top+7,1],[5,7,5],{rot:[-8,22,-14]});
  S([8,top-8,-1],[5,7,6],{rot:[0,0,14]});S([10,top-12,0],[3,5,3],{rot:[0,20,8]});S([0,top-5,5],[5,4,3],{rot:[14,-30,10]});
  m.cube('slag',[5,top+.5,-3.2],[1,3,1],fire,{name:'slag_seam',rot:[0,0,-35]});}
 // ---- Diamond: the body is a kiln with a grate for a ribcage
 if(kiln){const w=11,yb=hip+1,H=H0;
  T([-w,yb-2,-4],[2*w,3,13],iron,'kiln_floor');T([-w,yb+H,-5],[2*w,4,14],iron,'kiln_lintel');
  for(const[s]of sides){T([s>0?w-3:-w,yb+1,-4],[3,H-1,13],iron,'kiln_wall');T([s>0?w-1:-w-1,yb+3,-2],[2,7,8],slag,'kiln_buttress',{rot:[0,0,s*7]});}
  T([-w+3,yb+1,7],[2*w-6,H-1,2],iron,'kiln_back');T([-w+3,yb+1,4],[2*w-6,H-1,2],fire,'fire_wall');
  T([-w+3,yb+1,-2],[2*w-6,1,6],fire,'coals');
  // few, thin bars, so that what is behind them reads. One has burst outwards
  m.bone('core_shell','torso',[0,yb+H,-5]);for(const[x,h,a]of[[-5.5,H,0],[3.5,H,2]])m.cube('core_shell',[x,yb+H-h,-5.6],[1,h,1],iron,{name:'grate',rot:[0,0,a]});
  T([7,yb+H-4,-5.6],[1,4,1],iron,'grate',{rot:[0,0,-6]});T([7.5,yb,-7],[1,5,1],iron,'grate',{rot:[30,0,-30]});
  m.bone('remains','torso',[0,yb+5,-4]);
  // a burnt skull, pale with ash, and a black hand spread against the fire
  m.cube('remains',[-4.5,yb+3.5,-4],[7,5,3],face(relic,{spark:0,pit:2}),{name:'burnt_skull',rot:[0,0,14]});
  m.cube('remains',[-3.5,yb+1.6,-4],[5,2,2],relic,{name:'burnt_jaw',rot:[0,0,8]});
  for(const x of[-2.6,-1,.6])m.cube('remains',[x,yb+3.2,-4.3],[1,1,1],soot,{name:'burnt_teeth',rot:[0,0,14]});
  m.cube('remains',[5,yb+1,-3.6],[2,5,1],soot,{name:'burnt_arm',rot:[0,0,-6]});m.cube('remains',[4.5,yb+5,-3.6],[3,2,1],soot,{name:'burnt_palm'});
  for(const[x,y,h,a]of[[4.5,6.6,3,16],[5.8,7,3,-2],[7,6.6,2,-24],[3.8,5.4,2,52]])m.cube('remains',[x,yb+y,-3.6],[1,h,1],soot,{name:'burnt_finger',rot:[0,0,a]});
  // broken chimneys of slag on its back
  m.bone('slag','torso',[0,yb+H+4,3]);
  const chim=(x,z,s,h,a,br)=>{const y=yb+H+2,o={rot:a,pivot:[x+s/2,y,z+s/2]};
   m.cube('slag',[x,y,z],[s,h,s],slag,{name:'chimney',...o});m.cube('slag',[x-.5,y+h-3,z-.5],[s+1,2,s+1],iron,{name:'chimney_band',...o});
   m.cube('slag',[x,y+h,z],[br,3,s],slag,{name:'chimney_break',...o});m.cube('slag',[x+1,y+h-.6,z+1],[s-2,1,s-2],bank(fire,.7),{name:'chimney_mouth',...o});};
  chim(3,1,6,14,[-8,0,-12],2);chim(-7,4,5,9,[-16,0,14],1);chim(-2,6,4,5,[-30,0,3],2);
  T([5,yb+H+1,-4],[8,5,8],slag,'slag_shoulder',{rot:[0,14,-12]});T([-9,yb+H+2,-1],[6,3,7],slag,'slag_shoulder',{rot:[0,0,14]});}
 // ---- neck and head, hung low. 'look' stays still: the game turns it
 const nl=[4,6,6,5][t],ny=kiln?hip+1+H0+8:[top+1.5,top+2,top-2][t],nz=kiln?-1:gold?-.5:0,nx=[0,0,-3,-10][t];
 m.bone('neck','torso',[nx,ny,nz],[[8,-42,-30,-4][t],0,[0,5,-4,0][t]]);
 m.cube('neck',[nx-(kiln?2:1),ny-1,nz-nl],kiln?[4,4,nl+1]:[2,2,nl+1],kiln?iron:wood,{name:'neck'});
 const[hw,hh,hd]=[[8,6,7],[6,6,6],[7,6,7],[10,8,8]][t];
 const hy=ny+(kiln?1:-1),hz=nz-nl+1;
 m.bone('look','neck',[nx,hy,hz]).bone('head','look',[nx,hy,hz],[[6,30,26,12][t],0,[-4,13,9,5][t]]);
 const H=(f,s,mat,name,o={})=>m.cube('head',[f[0]+nx,f[1],f[2]],s,mat,{name,...o,...(o.pivot?{pivot:[o.pivot[0]+nx,o.pivot[1],o.pivot[2]]}:{})});
 const fz=hz-hd+1.5,fy=hy-1;
 H([-hw/2,fy,fz],[hw,hh,hd],face(mask,{spark:1,glow:[.65,.55,.8,1][t],pit:2}),'skull');
 H([-hw/2-.3,fy+hh-1.4,fz-.4],[3,1,2],hide,'brow_left',{rot:[0,0,-12]});if(!husk)H([hw/2-2.7,fy+hh-1.8,fz-.4],[3,1,2],hide,'brow_right',{rot:[0,0,18]});
 H([-hw/2+.5,fy+hh-.5,fz+2.5],[t?1:2,[4,1,2,3][t],2],hide,'horn',{rot:[-34,0,16]});
 if(t==0)H([hw/2-2.5,fy+hh-.5,fz+3],[2,3,2],hide,'horn',{rot:[-28,0,-20]});
 if(husk)H([hw/2-2.5,fy+1,fz-.8],[3,hh,4],slag,'slag_mask',{rot:[0,0,-9]});
 // few teeth, none alike
 for(const[x,l]of[[[.6,2],[2.6,1],[5,2],[6.6,1]],[[.3,1],[3.4,3]],[[1,2],[2.8,1]],[[.6,3],[3,1],[6.4,2],[8.2,1]]][t])H([-hw/2+x,fy-l+.2,fz+.3],[1,l,1],tooth,'tooth');
 // ---- jaws. Split, as today's model has them, or one slack jaw
 const jl=[6,8,8,7][t],jw=single?hw/2-(kiln?0:.5):3;
 for(const[s,n]of sides){
  const piv=[nx+s*(hw/2-(single?.5:1)),fy,fz+hd-2];
  const rot=single?[[0,-58,-52,-46][t],0,[0,3,-5,3][t]]:[-28,s*-9,s*24];
  m.bone('jaw_'+n,'head',piv,rot);
  const J=(f,sz,mat,name,o={})=>m.cube('jaw_'+n,[f[0]+nx,f[1],f[2]],sz,mat,{name,...o});
  const y=fy-(kiln?3:2),z=fz+hd-2-jl;
  const lip=gold?hide:mandible; // Gold's ribs are pale already, so its jaw stays dark against them
  if(single){ // two halves that turn as one: thin sides and a chin, and nothing between them
   const w=Math.ceil(hw/2),o=s>0?w-1:-w,h=kiln?3:2;
   J([o,y,z+1],[1,h,jl-1],lip,'jaw_'+n);J([s>0?0:-w,y-.2,z],[w,h,2],lip,'chin');J([o,y+1,z+jl-2],[1,3,2],lip,'jaw_hinge');
   for(const[x,l]of s>0?[[w-1,2],[1,1]]:[[-w,1],[-2,3]])J([x,y+h-.2,z+.3],[1,kiln?l+1:l,1],tooth,'tooth');}
  else{J([s>0?hw/2-jw+.3:-hw/2-.3,y,z],[jw,2,jl],hide,'jaw_'+n);J([s>0?hw/2-jw+.3:-hw/2-.3,y+1,z+jl-2],[jw,2,2],wood,'jaw_hinge');
   for(const[i,h]of s>0?[[0,2],[3,1]]:[[0,1],[2,2]])J([s>0?hw/2-.7:-hw/2-.3,y+2,z+.2+i*1.3],[1,h,1],tooth,'tooth');}}
 // ---- what only shows now and then: warnings in stages, the charge, and the body after its first blast
 const glow=(b,parent,f,sz,o={})=>{if(!m.bones.some(x=>x.name==b))m.bone(b,parent,[f[0]+sz[0]/2,f[1],f[2]+sz[2]/2]);m.cube(b,f,sz,fire,{name:b,...o})};
 H([-hw/2+1.5,fy-.8,fz+1],[hw-3,1,3],bank(soot,0),'gullet');
 glow('warn_throat','head',[nx-hw/2+1,fy-1.4,fz+.8],[hw-2,1,3],{inflate:.15});
 if(kiln){const yb=hip+1;
  glow('warn_core','torso',[-7.5,yb+1,-4.8],[15,2,1]);for(const x of[-7.5,6.5])glow('warn_core','torso',[x,yb+3,-4.8],[1,5,1]);
  for(const[n,x,z,sz,h,a]of[['right',3,1,6,14,[-8,0,-12]],['mid',-2,6,4,5,[-30,0,3]],['left',-7,4,5,9,[-16,0,14]]]){const y=yb+H0+2;
   glow('warn_chimney_'+n,'slag',[x+.5,y+h-.3,z+.5],[sz-1,2,sz-1],{rot:a,pivot:[x+sz/2,y,z+sz/2]});}}
 else{const w=[4,3,5][t];glow('warn_core','torso',[-w/2,cy-3.4,-3.2],[w,1,1]);glow('warn_core','torso',[-w/2-1,cy-1.5,-3],[1,3,1]);glow('warn_core','torso',[w/2,cy-1.5,-3],[1,3,1]);
  if(husk){glow('warn_back','slag',[7,top+9,0],[4,2,4],{rot:[-8,22,-14],pivot:[10,top+10,4]});glow('warn_back','slag',[6,top+3,-1],[1,6,1],{rot:[0,0,-30]});}
  else for(const[x,y]of[[-2.5,top-1],[1.5,top-2]])glow('warn_back','torso',[x,y,3.6],[1,4,1],{rot:[10,0,x*6]});}
 m.bone('charge_marks','head',[nx,fy+hh,fz+3]);for(const[x,h,a]of[[-hw/2-.5,3,30],[0,2,-12],[hw/2-.5,4,-34]])m.cube('charge_marks',[nx+x,fy+hh+.6,fz+2],[1,h,1],zap,{name:'spark',rot:[0,0,a]});
 m.bone('charge_back','torso',[0,top,3]);for(const[x,y,a]of kiln?[[-12,top+1,40],[11,top-3,-35],[-13,hip+4,70]]:[[-rw-1.5,top-3,40],[rw+.5,top-1,-35],[-rw,hip+2,70]])m.cube('charge_back',[x,y,1],[1,4,1],zap,{name:'spark',rot:[0,0,a]});
 // second_fuse: what closed over the fire is gone after the first blast
 m.bone('core_cracked','torso',[0,cy,-2]);
 const crack=(f,sz,mat,rz,o={})=>m.cube('core_cracked',f,sz,mat,{name:'crack',rot:[o.rx||0,0,rz]});
 if(kiln){for(const[x,y,l,rz,rx]of[[-7,hip+9,6,38,-50],[5,hip+3,7,-52,-35],[1,hip+11,5,70,-60],[-4,hip+1,5,-20,40]])crack([x,y,-9],[1,l,1],iron,rz,{rx});
  for(const[x,y,l,rz]of[[-9,hip+13,5,35],[8.5,hip+6,6,-18],[2,hip+14,4,-60],[-9.5,hip+2,5,-30]])crack([x,y,-6.2],[1,l,1],fire,rz);}
 else{m.bone('core_shell','torso',[0,top-3,-2]);const w=[4,3,6][t];
  m.cube('core_shell',[-w/2,top-2,-3.6],[w,1,1],bn,{name:'breast_bone',rot:[0,0,6]});m.cube('core_shell',[-.5,top-7,-3.8],[1,5,1],bn,{name:'breast_bone'});
  for(const[x,y,l,rz]of[[-3.5,cy-1,5,42],[2.5,cy-3,4,-50],[-1,cy+1,4,-22]])crack([x,y,-3.4],[1,l,1],fire,rz);}
 // ---- legs
 for(const[fb,z0,rx]of[['front',-1,22],['back',4,-22]])for(const[s,n]of sides){
  const name=`leg_${fb}_${n}`,f=fb=='front'?-1:1,z=kiln?(f<0?-3:8):z0,x=s*(kiln?9:hx);
  const th=kiln?({front_right:9,front_left:6,back_right:6,back_left:8})[fb+'_'+n]:husk?(f<0&&s>0?6:4):gold?1.5:t?2:3;
  const knee=hip*(gold?.55:.5),splay=kiln?12:18,bend=kiln?.6:1;
  m.bone(name,'root',[x,hip,z],[rx*bend,0,s*splay]);
  m.cube(name,[x-th/2,knee-1,z-th/2],gold?[2,Math.ceil(hip-knee)+2,2]:[th,Math.ceil(hip-knee)+2,th],kiln?iron:wood,{name:'thigh'});
  if(t==0)m.cube(name,[x-1+s,knee,z-2],[1,5,1],wood,{name:'root_strand',rot:[0,0,s*10]});
  m.bone(name+'_lower',name,[x,knee,z],[-rx*bend*1.1,0,s*-splay*1.05]);
  const L=name+'_lower',sh=gold?1:Math.max(2,th-1);
  // an ankle, so that the sole can stay flat on the ground in the walk
  const F=name+'_foot';
  // the shin starts inside the foot, not at the ground, so that its corners stay above it when it tilts
  const up=kiln?3:husk?(f<0&&s>0?2:1):t?0:.5;
  m.bone(F,L,[x,Math.max(.5,up),z]);
  m.cube(L,[x-sh/2,up,z-sh/2],[sh,Math.ceil(knee)+1,sh],kiln?slag:wood,{name:'shin'});
  if(kiln){m.cube(F,[x-th/2-.5,0,z-th/2-(f<0?1.5:0)],[th+1,3,th+2],slag,{name:'foot'});m.cube(name,[x-th/2-.5,knee-1,z-th/2-.5],[th+1,3,th+1],slag,{name:'knee'});}
  else{const base=[x,.5,z];
   m.cube(F,[x-.5,0,f<0?z-4:z+.5],[1,1,4],wood,{name:'toe',rot:[0,s*-f*-18,0],pivot:base});m.cube(F,[s>0?x+.5:x-3.5,0,z-.5],[3,1,1],wood,{name:'toe',rot:[0,s*f*12,0],pivot:base});
   if(husk&&f<0&&s>0)m.cube(F,[x-3.5,0,z-3.5],[7,4,7],slag,{name:'slag_boot',rot:[0,14,0]});}}
 ground(m.pack());animate(m,t);return fine(m);
}

const WARN=['warn_core','warn_throat','warn_back'],CHIM=['warn_core','warn_throat','warn_chimney_right','warn_chimney_mid','warn_chimney_left'];
/** The settings file of TIERS.md. Stages come on in this order over a wind-up, or over the fuse. */
export function settings(t){
 const all=t==3?CHIM:WARN,order=(...ix)=>ix.map(i=>[all[i]]),stages=all.map(n=>[n]);
 const warnings={default:stages,fuse:t==3?order(0,2,3,4,1):order(0,2,1),cinder_spit:t==3?order(0,2,3,4,1):order(0,2,1),cinder_dash:t==3?order(2,3,4,0,1):order(2,0,1),lesser_fissure:stages};
 return{size:[1,1.1,1.25,1.5][t],speeds:{walk:WALK_SPEEDS[t]},strikes:{cinder_spit:1,cinder_dash:1.5,lesser_fissure:1.5},warnings,
  parts:{charged:{show:['charge_marks','charge_back']},second_fuse_used:{hide:['core_shell'],show:['core_cracked']},burnt_out:{show:['core_cracked'],hide:['core_shell']}}};
}
if(process.argv[1].endsWith('creeper_tiers.mjs'))TIERS.forEach((_,t)=>writeLook(creeper(t),settings(t)));
