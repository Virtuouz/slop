// The evoker from Leather to Iron leads up to today's boss, which is the Diamond tier.
// The same habit, gold band, gem, halo and chained book, each poorer and less finished the lower the tier.
import{Model,stone,stamp,wave}from'./kit.mjs';
import{RED,HOTR,DRY,GOLD,cold,habit,orphrey,waxen,rusted,hide,hidebound,leaf,flame,sides,ring,ray,strut,limb,chain,packed,glowing,banner,find}from'./evoker_lib.mjs';
import{rigLow,animate,fine,STRIKES}from'./evoker_anims.mjs';
import fs from'node:fs';
import{png}from'./lib.mjs';
export const TIERS=['leather','gold','iron'];
const shade=habit([30,24,32],{rag:0}),alb=habit([86,80,76]),skin=hide([140,134,130]),sunk=hide([78,70,72]),iron=rusted([64,56,58]),ironD=rusted([48,44,48]),
 leather=hidebound(),paper=leaf,wax=waxen(),flesh=hide([124,88,84]);
// gold band: none, then patched in, then nearly whole
const CLOTH=[{},{},{trim:[118,94,60]}].map(o=>({vest:habit([52,42,52],o),vest2:habit([66,54,58],o),collar:habit([58,40,46],{rag:0,...o})}));
//            legs  shoulders  chest  head        arm, forearm  arm pivot
const DIM=[{hip:13,sy:24,cw:9,hw:7,hh:8,ua:7,fa:7,sw:6},{hip:15,sy:27,cw:9,hw:7,hh:8,ua:8,fa:9,sw:6},
 {hip:18,sy:31,cw:9,hw:7,hh:8,ua:10,fa:10,sw:6},{hip:18,sy:35,cw:13,hw:7,hh:8,ua:12,fa:12,sw:9}];
const C={s:[104,94,90,0],k:[22,14,18,0],m:[82,50,52,0],l:[120,108,104,0],d:[...DRY,0],t:[206,196,170,0],h:[62,38,34,0],R:[...HOTR,.9],r:[...RED,.6]};
// closed lids, a long nose, a small straight mouth
const FACES=[
 ['.......','.......','ss...ss','.kk.kk.','.kr.lk.','s.....s','..mmm..','.......'],
 ['..d.d..','..d.d..','ssd..ss','.kk.kk.','.ll.ll.','sd...ds','.dmmm..','.......'],
 ['.......','.......','sssssss','.......','.......','s.h.h.s','.mmmmm.','..h.h..'],
 ['.......','.d.....','ss...ss','.kk....','.ll....','s...d.s','..mmm..','.......']];

/** A cover: dark along the spine, rubbed pale toward the fore edge and corners, a few long scratches. */
const bookcover=side=>(f,w,h,r)=>{const scr=new Set();for(let n=0;n<2;n++){let x=1+Math.floor(r()*Math.max(1,w-2)),y=1+Math.floor(r()*Math.max(1,h-3));for(let i=0;i<3&&x<w-1;i++){scr.add(y*w+x);x++;y+=i%2}}
 return(x,y)=>{if(f!='north'&&f!='south')return[...[62,30,26].map(v=>v*(y==0?1.3:1)),0];
  const fore=(f=='north')==(side>0)?x:w-1-x,spine=w-1-fore,edge=x==0||y==0||x==w-1||y==h-1;
  let c=[84,38,30];if(spine<1)c=[44,22,20];else if(spine==1)c=[112,56,40];else if(edge)c=[52,26,22];else if(scr.has(y*w+x))c=[132,84,60];else if(fore<2&&y>h*.3&&y<h*.75)c=[102,54,40];
  return[...c,0]}};
export function evoker(t){const m=glowing(packed((tw,th)=>build(t,tw,th)));banner(m,16,[8,8,10][t],[8,15,8][t]);animate(m,t);fine(m);return m}
function build(t,tw,th){
 const{vest,vest2,collar}=CLOTH[t],gold=t==1,zealot=t==2,hier=false,D=DIM[t],{hip,sy,cw,hw,hh,ua,fa,sw}=D,hcw=cw/2;
 const m=new Model('evoker_'+TIERS[t],tw,th,29+t);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hip,0]);
 const B_=(f,s,mat,name,o={})=>m.cube('body',f,s,mat,{name,...o});
 for(const[n,s]of sides){const x=s*2;m.bone('leg_'+n,'root',[x,hip,0]).cube('leg_'+n,[x-1,1,-1],[2,hip-1,2],shade,{name:'shin'}).cube('leg_'+n,[x-1.5,0,-4],[3,2,5],leather,{name:'shoe'});}
 const fw=hier?14:t==0?8:7;
 B_([-hcw+1,hip-2,-2.5],[cw-2,4,5],vest,'hips');B_([-hcw+1,hip,-2.5],[cw-2,2,5],leather,'belt',{inflate:.35});
 // ---- vestments: panels of uneven length, then loose strips over them
 m.bone('skirt_front','body',[0,hip,-2.5],[5,0,0]).bone('skirt_back','body',[0,hip,2.5],[-9-t,0,0]).bone('skirt_right','body',[fw/2,hip,0],[0,0,6]).bone('skirt_left','body',[-fw/2,hip,0],[0,0,-6]);
 m.cube('skirt_front',[-fw/2,2,-3.1],[fw,hip-2,1],alb,{name:'alb_front'});
 m.cube('skirt_front',[-fw/2-.8,4,-3.6],[3,hip-4,1],vest,{rot:[0,0,-4]}).cube('skirt_front',[fw/2-2,2,-3.8],[3,hip-2,1],vest,{rot:[0,0,3]});
 m.cube('skirt_back',[-fw/2-.5,[1,0,0,0][t],2.4],[fw+1,hip-[1,0,0,0][t],1],vest,{name:'train'});
 m.cube('skirt_back',[-fw/2+1,hip*.4|0,3.2],[fw-3,(hip*.6)|0,1],vest2,{rot:[-3,0,4]});
 if(t>0)for(const[x,w,l,a,mat]of[[-5,5,2+t,14,vest],[-1,4,4+t,-4,vest2],[2,3,1+t,-22,vest]])strut(m,'skirt_back',[x+w/2,hip*.45,3],[x+w/2+a/8,1.5,5+l],[w,1],mat,'trail');
 for(const[n,s]of sides){const x=s*(fw/2-.3);m.cube('skirt_'+n,[x-.5,s<0?3:1,-2.5],[1,hip-(s<0?3:1),5],s<0?vest2:vest,{name:'side'});
  m.cube('skirt_'+n,[x+s*.7-.5,hip*.45|0,-1.5],[1,hip*.55|0,4],s<0?vest:vest2,{name:'side_over',rot:[3,0,s*4]});}
 for(const[x,z,l,a,mat]of[[-3.2,-3.9,7,-9,vest2],[.6,-4.1,5,4,vest],[3.4,-3.7,9,13,vest],[-fw/2-.6,-1,8,-15,vest],[fw/2+.6,1.5,6,17,vest2],[-2,3.9,11,-7,vest]])
  strut(m,x<-fw/2?'skirt_left':x>fw/2?'skirt_right':z<0?'skirt_front':'skirt_back',[x,hip-2,z],[x+Math.sin(a*Math.PI/180)*l,hip-2-l,z+(z<0?-.6:.6)],[x<0?2:1,1],mat,'shred');
 // ---- torso
 const lean=[-4,-20,9,-13][t],nod=[-11,9,20,0][t];
 m.bone('torso','body',[0,hip+1,0],[lean,0,0]);
 const T=(f,s,mat,name,o={})=>m.cube('torso',f,s,mat,{name,...o});
 T([-3,hip+1,-2],[6,sy-hip-7,4],shade,'waist');
 T([-hcw,sy-7,-2.5],[cw,7,5],vest,'chest');
 if(t)T([-hcw+1,sy-6,1.5],[cw-2,7,2+(t==2?1:0)],vest2,'back_fold',{rot:[10,0,0]});
 T([-hcw-2,sy-2,-3],[cw+4,3,6],collar,'mantle');
 T([-hcw-.6,sy,-1],[1,3+t,4],collar,'collar_side',{rot:[0,0,13]});T([hcw-.4,sy,-1],[1,4,4],collar,'collar_side',{rot:[0,0,-11]});
 T([-hcw+.5,sy,2],[cw-1,4,1],collar,'collar_back',{rot:[-14,0,0]});
 for(const y of[hip+2,hip+4])T([-2.5,y,-2.4],[5,1,1],skin,'waist_rib');
 B_([-.5,hip,-3.7],[2,2,1],t?rusted([124,100,58]):iron,'buckle');
 if(t==2){T([-hcw-3,sy,-2],[3,3,4],ironD,'pauldron',{rot:[0,0,16]});T([-hcw-3.6,sy+2,-.5],[1,4,1],ironD,'pauldron_spike',{rot:[0,0,28]});}
 if(t)for(const s of[-1,1])T([s*(hcw+1)-.5,sy-4-t,-3.1],[1,3+t,1],orphrey([70,48,40]),'mantle_tassel');
 m.bone('ward','torso',[0,sy-4,-3]).cube('ward',[-1.5,sy-5.5,-3.3],[3,3,1],stamp(t?rusted([120,96,58]):iron,'north',['.d.','dRd','.d.'].map(r=>t?r:r.replace('R','k')),C),{name:'ward',rot:[0,0,45]});
 for(const[n,s]of sides){const x=s*(hcw-1.4),l=(s<0?sy-hip+6:sy-hip)+[0,0,0,0][t];m.bone('stole_'+n,'torso',[x,sy-1,-3.2],[hier?0:-lean,0,0]);
  m.cube('stole_'+n,[x-1.5,sy-1-l,-3.9],[3,l,1],orphrey(t?[84,62,44]:[76,60,52],t?GOLD:[120,104,80],{done:[[.3,.45],[.6,1],[1,.75]][t][s<0?0:1],lit:t==2&&s<0}),{name:'stole'});
  m.cube('stole_'+n,[x-1+(s<0?0:1),sy-3-l,-3.8],[1,2,1],collar,{name:'fringe'});}
 // ---- head: the neck bone stays put, the head sits on it
 const ly=hier?sy-2:sy+1,hz=hier?-9:-.5;
 if(hier)strut(m,'torso',[0,sy-1,0],[0,ly+2,hz+1],[4,4],sunk,'neck');else T([-1.5,sy,-1.5],[3,ly-sy+2,3],sunk,'neck');
 m.bone('look','torso',[0,ly,hz]).bone('head','look',[0,ly,hz],[nod,0,0]);
 const H=(f,s,mat,name,o={})=>m.cube('head',f,s,mat,{name,...o});
 // the head is bowed on the last tier, on a bone of its own so that looking around keeps the bow
 const hf=hz-3.5;
 H([-hw/2,ly,hf],[hw,hh,6],stamp(hide([140,134,130],.3),'north',FACES[t],C),'face');
 H([-.5,ly+2,hf-.8],[1,3,1],skin,'nose');H([-hw/2-.5,ly+5,hf-.5],[hw+1,1,1],sunk,'brow');
 H([-hw/2,ly+hh-1,hf],[hw,1,6],skin,'scalp',{inflate:.2});
 for(const s of[-1,1])H([s*(hw/2)-.5,ly+2,hf-.2],[1,2,3],skin,'cheekbone');
 // a hood that falls behind the head and leaves the face bare
 if(!hier){H([-hw/2-1,ly+1,hz+2],[hw+2,hh,2],vest2,'hood_back');
  H([-hw/2-1,ly,hz-1],[1,hh-1,3],vest2,'hood_side',{rot:[0,0,-4]});H([hw/2,ly+1,hz-1],[1,hh-2,3],vest2,'hood_side',{rot:[0,0,5]});}
 else H([-hw/2-1,ly+1,hz+2.5],[hw+2,hh,1],shade,'cowl');
 if(zealot){const band=stamp(habit([150,132,100],{rag:0}),'north',['........','.dk.kd..','..k..k..'],C);H([-hw/2-.5,ly+3,hf-.4],[hw+1,3,1],band,'blindfold',{rot:[0,0,-3]});
  for(const s of[-1,1])H([s*(hw/2+.3)-.5,ly+3,hf],[1,3,6],orphrey([150,132,100],[80,50,40]),'blindfold_side');
  m.bone('tail_left','head',[-hw/2,ly+4,hz]).bone('tail_right','head',[hw/2,ly+4,hz]);
  limb(m,'tail_left',[-hw/2-.5,ly+4,hz-1],[-hw/2-3,ly-9,hz-2.5],[2,1],orphrey([150,132,100],[96,40,36]),'tail');limb(m,'tail_right',[hw/2+.5,ly+4,hz],[hw/2+1.5,ly-6,hz-1],[2,1],orphrey([150,132,100],[96,40,36]),'tail');}
 if(hier){H([-hw/2-.4,ly+3,hf-.4],[5,3,1],script(),'blindfold',{rot:[0,0,9]});H([2,ly+5,hf-.3],[2,4,1],flesh,'graft',{rot:[0,0,-14]});
  H([hw/2-1,ly+hh-1,hf+1],[2,4,4],paper,'graft_page',{rot:[0,0,-28]});}
 // ---- halo
 if(t==0){const c=[0,ly+4.5,4];m.bone('halo','torso',c);ring(m,'halo',c,7,12,{t:1,skip:[1,7],bent:2});
  for(const[a,l]of[[90,3],[180,2],[300,2]])ray(m,'halo',c,a,7,l,1,1,ironD);}
 if(gold){ // slipped down: it rests on the crown and hangs past one cheek
  const c=[2,ly+1.5,1.2];m.bone('halo','torso',c);ring(m,'halo',c,7.6,12,{t:2,d:2,skip:[7]});
  ray(m,'halo',c,113,3.5,5,1,1,ironD,'barb');ray(m,'halo',c,20,8,3,1,1,ironD);ray(m,'halo',c,-35,8,2,1,1,ironD);
  H([-.5,ly+hh-.6,hf-.25],[2,2,1],stone(DRY,[50,10,12]),'wound');H([.5,ly+1,hf-.15],[1,3,1],stone(DRY,[50,10,12]),'run');}
 if(zealot){const c=[0,ly+4,4.2];m.bone('halo','torso',c);ring(m,'halo',c,6.5,14,{t:1,d:1,mat:ironD});for(const a of[35,140]){const q=a*Math.PI/180;m.cube('halo',[c[0]+6.5*Math.cos(q)-1,c[1]+6.5*Math.sin(q)-1,c[2]-.8],[2,2,1],stamp(ironD,'north',['.r','R.'],C),{name:'rune',rot:[0,0,a]});}
  [8,4,6,3,9,5,4,7,3,6,4,8,3,5].forEach((l,i)=>{const a=90+i*360/14+(i%3-1)*5;ray(m,'halo',c,a,5.5,l+1,1,1,iron,'nail');ray(m,'halo',c,a,5,1,2,2,ironD,'nail_head')});}
 if(hier){const c=[0,sy+2,0];m.bone('halo','torso',c,[-9,0,4]);ring(m,'halo',c,11.5,16,{t:3,d:3,skip:[3]});ring(m,'halo',[c[0],c[1],c[2]+1.6],9,12,{t:1,d:1,mat:ironD,skip:[2,3,8]});
  for(const[a,l]of[[90,5],[135,3],[180,4],[0,3],[225,2],[315,6]])ray(m,'halo',c,a,12,l,2,2,ironD,'weight');
  T([-4,sy-1,0],[8,3,4],iron,'yoke');}
 // ---- the boss's burning ring, begun: one rune at Leather, a few at Gold
 if(t<2){const hc=find(m,'halo').pivot,R=t?7.6:7;for(const d of t?[75,150,215]:[52]){const q=d*Math.PI/180;m.cube('halo',[hc[0]+R*Math.cos(q)-1,hc[1]+R*Math.sin(q)-1,hc[2]-1.4],[2,2,1],stamp(ironD,'north',['.r','R.'],C),{name:'rune',rot:[0,0,d]});}}
 if(t==0){ // a novice's own things: a knotted cord for a girdle, a strip of cape, a stub of candle at the belt
  B_([-hcw+.6,hip+.4,-3.1],[cw-1,1,1],orphrey([120,100,70],[176,150,104]),'girdle_cord',{rot:[0,0,4]});
  for(const[x,l]of[[1,8],[2.6,5]]){B_([x,hip-l,-4.2],[1,l,1],orphrey([120,100,70],[176,150,104]),'girdle_cord');B_([x-.5,hip-l-2,-4.4],[2,2,2],hidebound([110,88,60]),'knot',{rot:[0,0,45]});}
  m.cube('torso',[-hcw-2,sy-7,-3.2],[3,6,1],habit([96,34,34]),{name:'cape_scrap',rot:[0,0,-8]});
  B_([-hcw-.4,hip-1,-3],[1,4,1],wax,'belt_candle');B_([-hcw-.4,hip+3,-3],[1,1,1],flame,'flame');}
 // ---- arms
 const rz=[6,6,38,15][t],rx=-lean;
 for(const[n,s]of sides){const x=s*sw,top=sy-1,el=top-ua,wr=el-fa,bare=gold&&s>0;
  m.bone('arm_'+n,'torso',[s*(sw-1),top,0],[rx,0,s*rz]);
  if(bare){m.cube('arm_'+n,[x-1.5,top-3,-1.5],[3,4,3],vest,{name:'sleeve',inflate:.2}).cube('arm_'+n,[x-1,el,-1],[2,ua-3,2],skin,{name:'bare_arm'});}
  else m.cube('arm_'+n,[x-1.5,el,-1.5],[3,ua+1,3],vest,{name:'sleeve'});
  if(zealot){const down=(a,l,z,w,mat)=>strut(m,'arm_'+n,[x,el+a,z],[x-s*.62*l,el+a-.79*l,z],[w,1],mat,'drape');down(1,9,.5,3,vest2);down(4,7,1.6,2,vest);}
  m.bone('forearm_'+n,'arm_'+n,[x,el+.5,0],[zealot?0:hier?12:6,0,zealot?s*132:0]);
  if(bare){const cut=stamp(skin,'north',['..','dd','..','..','dd','..','.d','dd'],C);m.cube('forearm_'+n,[x-1,wr,-1],[2,fa+1,2],cut,{name:'forearm'});
   for(const y of[wr+1,wr+4])m.cube('forearm_'+n,[x-1,y,-1],[2,1,2],leather,{name:'binding',inflate:.3});}
  else{m.cube('forearm_'+n,[x-1.5,wr+1,-1.5],[3,fa,3],vest,{name:'forearm',inflate:.1});m.cube('forearm_'+n,[x-2,wr,-2.5],[4,3,5],collar,{name:'cuff'});
   if(!zealot)m.cube('forearm_'+n,[x-1.5,wr-4,1],[3,6,1],vest,{name:'sleeve_rag',rot:[-6,0,0]});
   if(zealot)m.cube('forearm_'+n,[x-2,wr+1,-2],[4,2,4],iron,{name:'shackle',inflate:.2});}
  if(hier)m.cube('forearm_'+n,[x-2,wr+3,-2],[4,4,4],s<0?flesh:script(),{name:'growth',rot:[0,s*20,s*6]});
  m.bone('hand_'+n,'forearm_'+n,[x,wr,0]);
  const hm=gold||hier?stamp(skin,'north',['..','dd','.d'],C):skin;
  m.cube('hand_'+n,[x-1,wr-3,-1],[2,3,2],hm,{name:'hand'});
  for(const[dz,l]of[[-1,3],[0,4],[1,3]])m.cube('hand_'+n,[x-.5,wr-3-l,dz-.5],[1,l,1],skin,{name:'finger'});
  m.cube('hand_'+n,[x-s*1.6-.5,wr-4.5,-1.5],[1,3,1],skin,{name:'thumb',rot:[0,0,s*-18]});
  if(gold&&s>0)for(const[dx,dz,l]of[[-1,-1,4],[1,0,5],[0,1,3]]){strut(m,'hand_'+n,[x+dx*.5,wr-2,dz],[x+dx*1.2,wr-2-l,dz*1.3],[1,1],leather,'cord');
   m.cube('hand_'+n,[x+dx*1.2-1,wr-3-l,dz*1.3-1],[2,2,2],ironD,{name:'knot',rot:[0,0,45]});}}
 // ---- what each tier carries
 if(gold)if(gold){ // single candles with room between them: tallow, a black wick, a small flame
  const tallow=waxen([124,94,46]),wick=()=>()=>[18,12,10,0];
  const stub=(bone,x,y,z,h,lit,a=0)=>{const o={rot:[0,0,a],pivot:[x,y,z]};
   m.cube(bone,[x-1,y,z-1],[2,h,2],tallow,{name:'candle',inflate:-.15,...o}).cube(bone,[x-.5,y+h-.2,z-.5],[1,1,1],wick,{name:'wick',inflate:-.3,...o});
   if(lit)m.cube(bone,[x-.5,y+h+.5,z-.5],[1,1,1],flame,{name:'flame',inflate:-.15,...o});};
  for(const[x,z,h,lit,a]of[[-7.4,-.5,6,1,9],[-4.6,1.8,3,0,2],[4.8,1.6,4,1,-3],[7.4,-.8,2,0,-10],[-1.8,3.4,4,0,4],[2.4,3.2,7,1,-4]])stub('torso',x,sy+1,z,h,lit,a);
  const c=[2,ly+1.5,1.2];
  for(const[a,h,lit]of[[24,3,0],[66,5,1],[112,2,0],[154,4,1]]){const q=a*Math.PI/180;stub('halo',c[0]+7.6*Math.cos(q),c[1]+7.6*Math.sin(q)+.4,c[2],h,lit,(a-90)*.12);}
  // thin runs: from the crown down the brow and one cheek, and down the shoulders
  for(const[x,y,l]of[[-2.8,ly+hh,4],[1.9,ly+hh,2],[-hw/2+.2,ly+hh-1,6]])H([x-.5,y-l,hf-.25],[1,l,1],tallow,'wax_run',{inflate:-.28});
  for(const[x,l,z]of[[-6.4,8,-3.3],[-4.6,4,-3.4],[4.6,6,-3.3],[6.2,10,-3.1],[-4.8,9,3],[3.6,6,3]])
   T([x-.5,sy+1-l,z],[1,l,1],tallow,'wax_run',{inflate:-.2}).cube('torso',[x-.5,sy+.4-l,z],[1,1,1],tallow,{name:'wax_bead',inflate:.05});}
 if(zealot){const M=b=>m.matrix(m.bones.find(q=>q.name==b)),at=(M,p)=>[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]);
  for(const[n,s]of sides){const q=at(M('hand_'+n),[s*sw,sy-1-ua-fa+1,0]),R=M('torso'),d=[q[0]-R[3],q[1]-R[7],q[2]-R[11]],w=[0,1,2].map(i=>R[i]*d[0]+R[4+i]*d[1]+R[8+i]*d[2]);m.bone('bind_'+n,'torso',[0,ly+4,4]);
   chain(m,'bind_'+n,[s*4,ly+9,4],w,{sag:.8,step:2.2});chain(m,'bind_'+n,w,[s*(hcw-.5),hip+2,-3],{sag:2.2,step:2.4});}}
 // ---- the chained book, built open around its spine and closed by the covers' rest turn
 const[bw,bh]=[[5,7],[5,7],[6,8],[10,12]][t],B=[[8.5,11.5,-3],[9,13,-3],[9,17,-4],[11,20,-4]][t];
 m.bone('book','body',B,[0,90,-4]);
 const y0=B[1]-bh/2;
 for(const[n,s]of sides){const p=[B[0],B[1],B[2]-1];m.bone('cover_'+n,'book',p,[0,s*90,0]);const X=(a,w)=>B[0]+(s>0?a:-a-w);
  m.cube('cover_'+n,[X(0,bw),y0,B[2]],[bw,bh,1],bookcover(s),{name:'cover'}).cube('cover_'+n,[X(0,bw-1),y0+.5,B[2]-1],[bw-1,bh-1,1],paper,{name:'pages'});
  for(const y of[y0-.5,y0+bh-1.5])m.cube('cover_'+n,[X(bw-1.6,2),y,B[2]-.2],[2,2,1],iron,{name:'corner',inflate:.2});}
 m.cube('cover_left',[B[0]-bw-.2,y0+(bh>>1)-.5,B[2]-1.5],[2,1,3],rusted([132,104,58]),{name:'clasp',inflate:.1});
 m.cube('book',[B[0]-1.5,y0,B[2]-.95],[3,bh,1],ironD,{name:'spine'});
 const anchor=[2.6,hip+1,-3.4],foot=[B[0]-1,y0+1,B[2]-.5];
 if(hier){m.bone('leaf','book',[B[0],B[1],B[2]-1.6],[0,90,0]).cube('leaf',[B[0],y0+1,B[2]-2.2],[bw-2,bh-2,1],script(paper,{lit:0}),{name:'leaf'});}
 // the chain is nine bones, as on the boss: links hang between the belt and the book
 const at=(a,b,f)=>a.map((v,i)=>v+(b[i]-v)*f-(i==1?(t==3?10:8)*f*(1-f):0));
 const link=(a,b,i)=>{const f=(i+.5)/9,p=at(a,b,f),q=at(a,b,f+.05),r=at(a,b,f-.05),v=q.map((x,k)=>x-r[k]),l=Math.hypot(...v),[x,y,z]=v.map(k=>k/l);return{p,r:[Math.asin(z)*180/Math.PI,0,Math.atan2(-x,y)*180/Math.PI]}};
 const rest=[...Array(9)].map((_,i)=>link(anchor,foot,i));
 rest.forEach(({p,r},i)=>m.bone('chain_'+i,'body',p,r).cube('chain_'+i,[p[0]-(i%2?.5:1),p[1]-1,p[2]-(i%2?1:.5)],i%2?[1,2,2]:[2,2,1],iron,{name:'link',inflate:-.1}));
 m.anims=anims(t,D,B,{rest,link,anchor,bh});
 rigLow(m,t,{...D,iron});
 return m}

function anims(t,D,B,{rest,link,anchor,bh}){
 const hier=t==3,R=ks=>({r:ks.map(([a,...v])=>[a,v])}),sub=(a,b)=>a.map((v,i)=>v-b[i]);
 // Stillness: nothing but cloth and iron for four seconds, then one sudden movement, held, and slowly taken back.
 const L=6,snap=[[0,0,0,0],[4,0,0,0],[4.1,...[[0,0,13],[0,14,-12],[12,0,-15],[10,-22,16]][t]],[5.2,...[[0,0,13],[0,14,-12],[12,0,-15],[10,-22,16]][t]],[5.8,0,0,0],[L,0,0,0]];
 const idle={head:R(snap),stole_left:{r:wave(L,a=>[a*2+1,0,0])},stole_right:{r:wave(L,(a,c)=>[c+1,0,0])},skirt_back:{r:wave(L,a=>[a*1.2,0,0])}};
 if(t==0)idle.halo={r:[[0,[0,0,0]],[4,[0,0,24]],[4.1,[0,0,-6]],[5.2,[0,0,-6]],[L,[0,0,0]]]};
 if(t==1)Object.assign(idle,{arm_right:R([[0,0,0,0],[4.3,0,0,0],[4.42,-10,0,9],[4.6,0,0,0],[L,0,0,0]]),hand_right:R([[0,0,0,0],[4.3,0,0,0],[4.42,30,0,0],[4.8,0,0,0],[L,0,0,0]])});
 if(t==2)Object.assign(idle,{hand_left:R([[0,0,0,0],[4,0,0,0],[4.1,-28,0,0],[5.2,-28,0,0],[5.8,0,0,0],[L,0,0,0]]),hand_right:R([[0,0,0,0],[4,0,0,0],[4.1,-28,0,0],[5.2,-28,0,0],[5.8,0,0,0],[L,0,0,0]]),
  tail_left:{r:wave(L,a=>[0,0,a*3])},tail_right:{r:wave(L,(a,c)=>[0,0,c*3])}});
 const open=(T,dz=0)=>sub([0,D.hip+1,-15+dz],B);
 if(hier){const k=[0,L];Object.assign(idle,{book:{p:k.map(a=>[a,open(a)]),r:k.map(a=>[a,[0,-90,4]])},cover_left:{r:k.map(a=>[a,[0,62,0]])},cover_right:{r:k.map(a=>[a,[0,-62,0]])},
  // one leaf turned very slowly, the next all at once
  leaf:{r:[[0,[0,-18,0]],[3.9,[0,-52,0]],[4.05,[0,-160,0]],[5,[0,-160,0]],[L,[0,-18,0]]]},
  extra_0_left:R([[0,0,0,0],[2.5,0,0,0],[3.9,0,6,0],[4.05,0,-14,-6],[5,0,-14,-6],[L,0,0,0]])});}
 // Gliding steps under a head that stays level: the slower and larger, the less the upper body moves.
 const W=[1,1.4,1.6,2.2][t],sw=[18,14,9,13][t],bob=[.5,.4,.2,1][t];
 const walk={leg_left:{r:wave(W,a=>[a*sw,0,0]),p:wave(W,(a,c)=>[0,Math.max(0,c),0])},leg_right:{r:wave(W,a=>[-a*sw,0,0]),p:wave(W,(a,c)=>[0,Math.max(0,-c),0])},
  body:{p:wave(W,(a,c)=>[0,Math.abs(c)*bob-bob/2,0]),r:wave(W,a=>[0,a*[3,2,1,3][t],a*[1,1,0,3][t]])},head:{r:wave(W,a=>[0,-a*[3,2,1,3][t],-a*[1,1,0,3][t]])},
  skirt_front:{r:wave(W,a=>[Math.abs(a)*sw*.6,0,0])},skirt_back:{r:wave(W,a=>[-Math.abs(a)*sw*.4,0,0])},
  stole_left:{r:wave(W,a=>[5+Math.abs(a)*6,0,a*2])},stole_right:{r:wave(W,(a,c)=>[5+Math.abs(c)*6,0,a*2])}};
 if(t<2)Object.assign(walk,{arm_left:{r:wave(W,a=>[-a*[10,4][t],0,0])},arm_right:{r:wave(W,a=>[a*[10,4][t],0,0])},book:{r:wave(W,(a,c)=>[c*8,0,-Math.abs(a)*6])}});
 if(t==0)walk.halo={r:wave(W,a=>[0,0,a*7])};
 if(t==2)Object.assign(walk,{tail_left:{r:wave(W,a=>[9,0,a*5])},tail_right:{r:wave(W,a=>[9,0,a*5])},halo:{p:wave(W,(a,c)=>[0,-Math.abs(c)*.4,0])}});
 if(hier){const k=[...Array(9)].map((_,i)=>+(W*i/8).toFixed(4));Object.assign(walk,{book:{p:k.map((a,i)=>[a,open(a,i%4==2?.6:0)]),r:k.map(a=>[a,[0,-90,4]])},cover_left:idle.cover_left&&{r:[[0,[0,62,0]],[W,[0,62,0]]]},cover_right:{r:[[0,[0,-62,0]],[W,[0,-62,0]]]},
  leaf:{r:wave(W,a=>[0,-40+a*20,0])},arm_left:{r:wave(W,a=>[-a*5,0,0])},arm_right:{r:wave(W,a=>[a*5,0,0])},halo:{r:wave(W,a=>[Math.abs(a)*3,0,a*3])}});}
 // lay the chain to wherever the book is
 const chainKeys=(keys,len)=>{if(!keys.book)return;const n=12,times=[...Array(n+1)].map((_,i)=>+(len*i/n).toFixed(4));
  const links=rest.map(()=>({p:[],r:[]}));let prev=rest.map(l=>l.r);
  for(const a of times){const p=hier?open(a).map((v,i)=>v+B[i]):B;
   const foot=hier?[p[0]-1,p[1]-bh/2+1,p[2]-1]:[p[0]-1,p[1]-bh/2+1+Math.sin(a/len*2*Math.PI)*.4,p[2]-.5];
   rest.forEach((q,i)=>{const l=link(anchor,foot,i),r=l.r.map((v,k)=>v-360*Math.round((v-prev[i][k])/360));prev[i]=r;links[i].p.push([a,sub(l.p,q.p)]);links[i].r.push([a,sub(r,q.r)])})}
  links.forEach((c,i)=>keys['chain_'+i]=c)};
 chainKeys(idle,L);chainKeys(walk,W);
 return{idle:{length:L,loop:'loop',keys:idle},walk:{length:W,loop:'loop',keys:walk}}}

/** The raised arms of a spell, as a still pose for the sheets: not an animation of the game. */
export function castPose(t){const lift=[152,146,160,150][t],have=[6,6,38,15][t],o={};
 for(const[n,s]of sides){o['arm_'+n]={r:[[0,[t==3?-6:t==1?-20:0,0,s*(lift-have)]]]};o['forearm_'+n]={r:[[0,[t==3?-16:-6,0,t==2?-s*128:0]]]};}
 if(t==1)o.torso={r:[[0,[16,0,0]]]}; // the bowed back straightens to cast
 return{length:1,loop:'hold',keys:o}}

// ---- the game files of Leather to Diamond, for `./install.sh evoker_tiers`. The bosses have their own.
const pick=(...n)=>Object.fromEntries(n.map(k=>[k,STRIKES[k]])),warnings={default:[['warn_halo'],['warn_eyes']]},burst={show:['burst']};
// speeds: the blocks a second each walk was made for, at that size
const SETTINGS={leather:{size:1,speeds:{walk:1.9}},gold:{size:1.1,speeds:{walk:1.73}},
 iron:{size:1.25,speeds:{walk:1.66},strikes:pick('fang_cross','rusted_halo'),warnings,parts:{playing_rusted_halo:burst}},
 diamond:{size:1.45,speeds:{walk:1.55},strikes:pick('single_verdict'),warnings,parts:{blood_ward:{show:['ward_threads']},playing_rusted_halo:burst}}};
function save(file,data){fs.mkdirSync(file.replace(/[^/]*$/,''),{recursive:true});fs.writeFileSync(file,data)}
if(process.argv[1].endsWith('evoker_tiers.mjs')){const{diamond,diamondAnimations}=await import('./evoker_diamond.mjs');
 for(const[tier,settings]of Object.entries(SETTINGS)){const id='evoker_'+tier,made=tier=='diamond'?diamond():null,m=made?made.m:evoker(TIERS.indexOf(tier)),a='out/assets/';
  save(`${a}looks/evoker/${id}.json`,JSON.stringify(settings,null,2)+'\n');
  save(`${a}geo/look/evoker/${id}.geo.json`,JSON.stringify(m.geo()));
  save(`${a}animations/look/evoker/${id}.animation.json`,JSON.stringify(made?diamondAnimations(made):m.gecko()));
  save(`${a}textures/entity/look/evoker/${id}.png`,png(m.tw,m.th,m.tex));save(`${a}textures/entity/look/evoker/${id}_glowmask.png`,png(m.tw,m.th,m.glow));
  save(`out/looks/evoker/${id}.bbmodel`,JSON.stringify(made?made.d:m.bbmodel()));
  console.log(id,'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length)}}
