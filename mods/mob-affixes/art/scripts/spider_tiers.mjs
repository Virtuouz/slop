// The spider's looks from Leather to Diamond: something that wears a face to be let in. One body, each tier changes it
// further. Bone names are those of silk_tyrant. The mask is its own bone and is held still against everything else.
import fs from'node:fs';
import{Model,sh,stone}from'./kit.mjs';
import{animate,SETTINGS}from'./spider_anims.mjs';
import{rng}from'./lib.mjs';
import*as L from'./spider_lib.mjs';
const sides=[[1,'right'],[-1,'left']];
export const TIERS=['leather','gold','iron','diamond'];

const skinTone=L.hide([168,150,144],{veins:1.6,vein:[112,70,82]});
// Two people's faces, drawn pixel by pixel. ' ' torn away, r raw edge, T thread of silk, h the hole it drags on, . skin,
// l lit, s shade, d deep shadow, k black, p and P the lips
const PERSON=[
 ['    r   r   ','  rlllllllr ',' TTsllllshTT',' .sssllsss.r',' .dkkslskkd ','r.dkkslskkd ',' ..ss.ls.ss ','TTh...ls.hTT',
  '  ...dsdd...','r..s....s.. ',' ..dkkkkkd. ',' Th.sPPs.hT ','  .sllll.r  ','    r   r   '],null,
 ['    r   rr   ','  rllllllllr ',' r.lllllll.  ','TTh.......hTT',' .sssslssss.r',' .ddds.sddd. ','r.lll.ls.lll ',' .kkk.ls.kkk ',
  '  s.k.ls.k.s ','TTh...ls..hTT','r....ddsdd.. ',' .....s......',' .s.kppppk..r','r.h.sPPPPs.h ','  Tr.lll..T  ','    r   r    ']];
const skinned=(rows,tone,W)=>(ox,oy)=>(f,w,h,r)=>(x,y)=>{const X=x+ox,Y=y+oy,c=(rows[Y]||'')[X]||' ',n=Math.sin(X*12.9+Y*78.2)*43758.5,q=n-Math.floor(n);
 if(f!='north')return c==' '?L.HOLE:[...sh(tone,.55),0];
 if(c==' ')return L.HOLE;
 const side=Math.abs(X-(W-1)/2)/(W/2),k=(1.04-side*side*.3)*(.97+q*.06),skin=m_=>[...sh(tone,k*m_),.26*(1-side*.5)];
 return c=='T'?[232,232,218,.45]:c=='h'?[86,44,52,0]:c=='r'?[...sh([132,82,76],.85+q*.3),.05]:c=='k'?[30,16,22,0]
  :c=='p'?[...sh([148,84,86],k),.1]:c=='P'?[...sh([190,128,122],k),.2]:skin(c=='l'?1.14:c=='s'?.8:c=='d'?.55:1)};
// skin with nothing on it: smooth, faintly shaded. What presses through it is built on top
const blank=(W,H)=>(ox,oy)=>(f,w,h,r)=>(x,y)=>{const X=x+ox,Y=y+oy,side=Math.abs(X-(W-1)/2)/(W/2),k=(1.06-side*side*.34)*(Y>H-4?.93:1);return f!='north'?[...sh([194,168,156],.6),0]:[...sh([194,168,156],k),.24]};
// a dome under the skin: lit above, the gleam just off its middle, its own shadow below
const DOME=[[[188,164,152,.2],[222,202,188,.3],[186,160,148,.2]],[[208,188,174,.26],[232,244,220,.65],[164,136,132,.12]],[[158,132,128,.1],[128,98,100,0],[146,118,116,.06]]];
const bulge=(f)=>(x,y)=>f=='north'?DOME[y][x]:[...sh([190,162,150],f=='up'?1:.7),0];

export function spider(t){
 const m=new Model('spider_'+TIERS[t],128,128,40+t);
 const{seg,knob,face,chitin,joint,flesh,knuckle,wet,strand,shroud,oldSilk,bone,skull,fang,blade}=L;
 const hy=[8,9,11,14][t]; // height of the hips
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hy,0]);
 // ---- thorax: low and wide, ridged skin over chitin
 const tw=[10,10,12,16][t],th=[5,5,6,8][t],td=[9,10,11,14][t],r=rng(60+t),R=(a,b)=>a+r()*(b-a);
 const back=L.stretched([[92,82,84],[112,102,102],[136,122,122],[152,136,134]][t],{vein:[62,40,56],veins:.8});
 L.blob(m,'body',[0,hy-.5,0],[tw,th+1,td],back,r,'thorax');
 // ---- abdomen: pale and sagging, higher with each tier so that it shows over the mask
 const aw=[12,14,17,26][t],ah=[9,11,13,19][t],ad=[11,12,14,20][t],az=td/2-1,ay=hy-[3,2,1,1][t];
 m.bone('abdomen','body',[0,hy+1,az],[-[7,11,15,10][t],0,0]);
 const skin=L.stretched([[158,146,142],[168,152,146],[174,148,146],[184,154,150]][t],{vein:[104,58,98],veins:[.8,.9,1.1,1.2][t]});
 L.blob(m,'abdomen',[0,hy-2,az+1],[Math.round(tw*.55),th+1,7],back,r,'waist');
 L.sac(m,'abdomen',[0,ay+ah*.52,az+ad*.55+1],[aw,ah+1,ad],skin,'abdomen');
 m.cube('abdomen',[-1,ay+2,az+ad+1.5],[2,3,3],joint,{name:'spinneret',rot:[22,8,0]});
 // eggs seen through the skin
 m.cube('abdomen',[aw*.18,ay+ah*.35,az+ad+1],[2,2,1],L.hide([150,140,130],{eggs:2}),{name:'egg'});
 L.sag(m,'abdomen',[-aw/2,ay+ah*.8,az+3],[aw/2-1,ay+ah*.55,az+ad],3,r,{name:'strand',hang:1});
 // ---- head: the dark real one, and the face worn in front of it
 const[hw,hh,hd]=[[9,7,5],[9,8,5],[11,9,6],[13,11,7]][t],hz=-td/2,y0=hy-4;
 m.bone('look','body',[0,hy,hz]).bone('head','look',[0,hy,hz]);
 m.cube('head',[-3,hy-2,hz-2],[6,5,4],flesh,{name:'neck'});
 const realEyes=(mat,pts)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return f!='north'?b:(x,y)=>pts.some(p=>p[0]==x&&p[1]==y)?[...L.GLOW,.8]:b(x,y)};
 m.cube('head',[-hw/2,y0+1,hz-hd],[hw,hh,hd],realEyes(t>1?skinTone:flesh,t==0||t>1?[]:[[0,2],[hw-1,2]]),{name:'skull_under'});
 const[W,H]=[[12,14],[12,13],[13,16],[16,20]][t],mz=hz-hd-2,my=y0-[0,1,2,2][t];
 m.bone('mask','head',[0,my+H/2,mz+1]).bone('mask_hold','mask',[0,my+H/2,mz+1]);
 const top=Math.round(H*.24),low=Math.round(H*.26),mid=H-top-low;
 // three plates, so that there is a brow and a chin
 const plates=(paint,lips='mask_hold')=>{const P=(b,x,y,w,h,dz,name)=>m.cube(b,[-W/2+x,my+y,mz+dz],[w,h,2],paint(x,H-y-h),{name});
  P('mask_hold',1,low+mid,W-2,top,.3,'mask_brow');P('mask_hold',0,low,W,mid,0,'mask_face');P(lips,W>=12?2:1,0,W-(W>=12?4:2),low,.3,'mask_chin');};
 const skinEdge=L.skinfold([[170,160,148],[190,180,164],[176,152,142],[190,164,152]][t],{folds:1.4,veins:0});
 // the nose stands out from it
 const nose=(tone,y,h)=>m.cube('mask_hold',[-1,y,mz-.8],[2,h,1],(f)=>(x,y_)=>[...sh(tone,f=='north'?(x?.84:1.1):y_==h-1?.6:.8),.2],{name:'nose',inflate:-.15});
 if(t==0){plates(skinned(PERSON[0],[194,160,142],W));nose([194,160,142],my+H-9,4);}
 else if(t==1){plates(blank(W,H)); // nothing on it, and eyes under it
  [[-5,8],[1,9],[-2,6],[2,5],[-5,3],[-1,2],[2,1]].forEach(([x,y],i)=>{m.bone('bulge_'+i,'mask_hold',[x+1.5,my+y+1.5,mz]);m.cube('bulge_'+i,[x,my+y,mz-.6],[3,3,1],bulge,{name:'bulge'});});}
 else if(t==2){plates(skinned(PERSON[2],[178,148,130],W));nose([178,148,130],my+H-11,5);}
 else{ // a face that breathes: the lips part over something dark and close again
  m.bone('lips','mask_hold',[0,my+low,mz+1]);
  plates((ox,oy)=>L.stitched(W,H,ox,oy,L.visage(W,H,ox,oy,{eyes:'shut',mouth:.4,my:.76,tone:[202,176,162],ey:.4,lines:true}),1),'lips');
  m.cube('mask_hold',[-W/2+3,my+low-3,mz+1.2],[W-6,4,1],wet,{name:'behind'});
  const nh=Math.round(H*.2);m.cube('mask_hold',[-1,my+low+2,mz-1],[2,nh,1],L.porcelain,{name:'nose'});}
 if(t==3)L.curl(m,'mask_hold',[-W/2,my,mz],W,H,skinEdge,r);
 // lids that open late: the eyes wait inside the face until then
 if(t!=1)for(const[s,n]of sides){const[dx,y,w]=t==0?[1.5,my+H-6,2]:t==2?[2.5,my+H-8,3]:[3,my+H-10,3],x=s>0?dx:-dx-w;
  m.bone('lid_'+n,'mask_hold',[x+w/2,y+1,mz+1]);m.cube('lid_'+n,[x,y,mz+.4],[w,2,1],(f)=>(u,v)=>f!='north'?[14,8,14,0]:u==(w>2?1:0)&&v==1?[232,244,222,.85]:u==(w>2?1:0)&&v==0?[96,110,96,.2]:[18,10,18,0],{name:'eye'});}
 // coarse stitches of silk that drag its rim out and back
 if(t==0||t==2)for(const[s,y,dy]of[[-1,.82,2],[1,.78,1.5],[-1,.48,0],[1,.46,.5],[-1,.16,-1.5],[1,.2,-2]]){const p=[s*(W/2-2),my+H*y,mz-.4];seg(m,'mask_hold',p,[s*(W/2+.8),p[1]+dy*.6,mz+1],1,1,strand,{name:'stitch',extra:0});}
 // silk that ties the face on
 const tie=(a,b,n='tie')=>L.sag(m,'head',a,b,n=='halo'?5:1.2+t*.3,r,{name:n,hang:0});
 if(t<2)for(const s of[1,-1]){tie([s*(W/2-.5),my+H-2,mz+1],[s*(hw/2+.6),y0+hh+1.5,hz-1]);
  if(t>0)tie([s*(W/2-.3),my+3,mz+1],[s*(hw/2+.8),y0+hh-1,hz-.5]);
  if(t==1||t==3)tie([s*(W/2-2),my+H-.5,mz+.6],[s*2,y0+hh+2,hz+2]);}
 if(t==1)for(const s of[1,-1]){tie([s*(W/2-.5),my+H-1,mz+1],[s*14,26,-9],'halo');}
 for(const[s,n]of sides){const x=s*(hw/2-1);m.bone('jaw_'+n,'head',[x,y0+2,hz-hd+1]);
  const j=[x+s*1.5,y0-[1,1,2,2][t],hz-hd];seg(m,'jaw_'+n,[x,y0+2,hz-hd+1],j,3,3,joint,{name:'mandible'});seg(m,'jaw_'+n,j,[x-s*.5,Math.max(1,y0-[4,4,6,7][t]),hz-hd-1],1,2,fang,{name:'fang'});}
 // ---- six legs: each its own length and thickness, bent, knuckled and hairy. Longer and paler with each tier
 const k=[1,1.18,1.42,1.72][t],ky=[14,26,28,36][t],[w0,w1,w2,w3]=[[3,3,2,1],[3,2,2,1],[3,2,2,1],[3,2,1,1]][t];
 const tone=[[118,102,100],[140,122,118],[166,146,140],[186,166,156]][t],legMat=L.limb(tone),fold=L.skinfold(tone.map(v=>v-10),{folds:1.5,veins:.2,vein:[104,70,82]});
 const hurt=[['leg_2_left'],['leg_3_right'],['leg_1_left'],['leg_2_right']][t][0];
 [t<2?[-2,13,-6,17.5,-8,20,-10]:[-2,11,-7,15,-9,17,-11],[1,12,1,16,2,18,3],[4,10,8,13,12,15,15]].forEach(([z,kx,kz,ax,az_,fx,fz],i)=>{for(const[s,n]of sides){
  const name=`leg_${i+1}_${n}`,hip=[s*(tw/2-1),hy-.5,z*k],knee=[s*kx*k+s*R(-1,1.6),ky-(i==1?0:1)+R(-2.5,2)*k,kz*k+R(-1,1)],ank=[s*ax*k+s*R(-1,1),ky*.42+R(-1.5,2),az_*k],fat=s>0?0:i==1?1:0;
  m.bone(name,'body',hip);const a=L.living(m,name,hip,knee,w0+fat,w1,legMat,{r,hair:true});
  m.bone(name+'_lower',name,a);L.knuckled(m,name+'_lower',a,w1+2,fold,r);
  if(name==hurt){ // broken off and wound up in silk: it is carried, not stood on
   const end=a.map((v,j)=>v+(ank[j]-v)*.72),e=L.living(m,name+'_lower',a,end,w1,w2,legMat,{r,bow:1});
   m.bone(name+'_foot',name+'_lower',e);L.knuckled(m,name+'_foot',e,w2+2,L.silk([182,178,168]),r,'stump');
   for(let j=0;j<2;j++)m.cube(name+'_foot',[e[0]-1.5+j,e[1]-6-j*2,e[2]-.5],[3,6+j*2,1],L.lock(j*2,{end:true,n:2}),{name:'drip',rot:[0,j*70-30,0],pivot:e});}
  else{const b=L.living(m,name+'_lower',a,ank,w1,w2,legMat,{r,bow:1.1,name:'shin',hair:true});
   m.bone(name+'_foot',name+'_lower',b);L.knuckled(m,name+'_foot',b,w2+1,fold,r,'ankle');
   const foot=[s*fx*k+R(-1,1),.6,fz*k+R(-1.5,1.5)],mid=b.map((v,j)=>v+(foot[j]-v)*.6);mid[0]+=s*1.4;
   const c=seg(m,name+'_foot',b,mid,w2,w2,legMat,{name:'tarsus'});seg(m,name+'_foot',c,foot,w3,w3,L.limb([80,60,62]),{name:'claw'});}}});
 // ---- the front pair: hooked feelers at first, later long fingers feeling ahead
 for(const[s,n]of sides){const name='blade_'+n,sh0=[s*(tw/2-2),hy+1,-td/2+1];m.bone(name,'body',sh0);
  if(t<2){const el=[s*[14,18][t],[17,29][t],[-7,-10][t]],mid=[s*[15,19][t],[10,16][t],[-12,-16][t]],end=[s*[13,16][t],[3,3][t],[-15,-18][t]];
   const e=L.living(m,name,sh0,el,3,3,legMat,{r});m.bone(name+'_lower',name,e);L.knuckled(m,name+'_lower',e,5,fold,r,'elbow');
   const w=L.living(m,name+'_lower',e,mid,[4,3][t],3,L.skinfold([168,148,140],{folds:1.6,vein:[96,54,70]}),{r,bow:1,name:'blade',hair:true});
   const x=seg(m,name+'_lower',w,end,2,2,legMat,{name:'blade_point'});seg(m,name+'_lower',x,[end[0]-s*2.5,end[1]-1.5,end[2]-.5],1,1,bone,{name:'hook',extra:0});}
  else{const f=t==2?1:1.32,pt=p=>[s*p[0]*f+R(-.8,.8),p[1]*f+R(-1,1),p[2]*f];
   const e=L.living(m,name,sh0,pt([16,21,-9]),3,2,legMat,{r,hair:true});m.bone(name+'_lower',name,e);L.knuckled(m,name+'_lower',e,4,fold,r,'elbow');
   const w=seg(m,name+'_lower',e,pt([17,14,-18]),2,2,legMat,{name:'finger_a'});m.bone(name+'_tip',name+'_lower',w);L.knuckled(m,name+'_tip',w,3,fold,r);
   const x=seg(m,name+'_tip',w,pt([15,7,-22]),2,2,fold,{name:'finger_b'});L.knuckled(m,name+'_tip',x,2,fold,r);
   const y=seg(m,name+'_tip',x,pt([11,2.5,-21]),1,1,legMat,{name:'finger_c'});seg(m,name+'_tip',y,pt([8,.6,-18]),1,1,bone,{name:'nail',extra:0});}}
 cocoons(m,t,{aw,ah,ad,az,ay});
  // the boss weak state's bones, so that every look has today's names. Empty: these tiers are never wound in
 m.bone('shell',null,[0,0,5]).bone('shell_right','shell',[14,0,5]).bone('shell_left','shell',[-14,0,5]);
 if(t>1)gather(m,{ad,az,ay});
 if(t==3)diamond(m,{aw,ah,ad,az,ay,W,H,my,mz});
 L.ground(L.fit(m));L.solidGlow(m);fine(m);m.worst=animate(m,t);return m;
}

/** Small detail that the game may leave out at a distance goes on bones of its own, named ..._fine. */
function fine(m){for(const b of[...m.bones]){const small=b.cubes.filter(c=>/^(hair|stitch|drip|strand|tie|halo|egg|curl)$/.test(c.name));if(!small.length)continue;
 b.cubes=b.cubes.filter(c=>!small.includes(c));m.bone(b.name+'_fine',b.name,[...b.pivot]);m.bones.at(-1).cubes=small;}}

/** A small wrapped body hanging by a thread: head, shoulders, hips and feet. */
function body(m,b,x,y,z,s,tilt){const{strand,shroud,oldSilk}=L,o=n=>({name:n,rot:[(n.length*7)%11-5,(n.length*13)%23-11,tilt+(n.length*5)%9-4],pivot:[x,y,z]}),n=Math.round;
 m.cube(b,[x-.5,y-1,z-.5],[1,4,1],strand,o('thread'));
 let top=y-1;const part=(w,h,d,mat,name)=>{top-=h;m.cube(b,[x-w/2,top,z-d/2],[w,h,d],mat,o(name));};
 part(n(3*s),n(3*s),n(3*s),shroud,'cocoon_head');part(n(2*s),1,n(2*s),oldSilk,'cocoon_neck');part(n(5*s),n(3*s),n(3*s),shroud,'cocoon_chest');
 part(n(4*s),n(3*s),n(3*s),oldSilk,'cocoon_hips');part(n(3*s),n(3*s),n(2*s),shroud,'cocoon_legs');part(n(2*s),n(2*s),n(2*s),oldSilk,'cocoon_feet');}

function cocoons(m,t,{aw,ah,ad,az,ay}){const{shroud,oldSilk,strand,skull,bone,silk}=L,top=ay+ah;
 m.bone('cocoon_a','abdomen',[-aw/2+1,top,az+ad-3]);m.bone('cocoon_b','abdomen',[aw/2,top-2,az+ad-2]);
 m.bone('cocoon_torn','abdomen',[1,top+2,az+5]);
 if(t<2){ // small spun parcels
  const s=t?1.25:1;
  const par=(b,x,y,z,w,h,d,rot)=>{m.cube(b,[x,y,z],[w,h,d],shroud,{name:'cocoon',rot});m.cube(b,[x+.5,y+.5,z-1],[w-1,h-1,d+2],oldSilk,{name:'cocoon_tail',rot,pivot:[x+w/2,y+h/2,z+d/2]});};
  par('cocoon_a',-aw/2-1,top,az+ad-6,4,4,Math.round(5*s),[-16,20,14]);
  par('cocoon_b',aw/2-1,top-6,az+ad-3,4,Math.round(5*s),4,[10,-14,14]);
  if(t)par('cocoon_b',aw/2-3,top+1,az+4,3,3,6,[12,-20,-8]);
 }else{ const s=t==2?1:1.3,f=t==2?1:1.32;
  for(const[b,x,y,z,k,tilt]of[['cocoon_a',-26,23,-12,1.15,9],['cocoon_b',25,20,-9,1,-12]]){const p=[x*f,y*f,z*f],B=m.bones.find(q=>q.name==b);B.pivot=[p[0]*.2,top+2,az+4];
   m.bone(b+'_body',b,[p[0],p[1]+2,p[2]]);body(m,b+'_body',...p,s*k,tilt);
   L.sag(m,b,[p[0],p[1]+2,p[2]],[p[0]*.2,top+2,az+4],4,rng(90+t),{name:'thread',hang:1});}}
 // the torn one, with whoever is inside still reaching out
 const T='cocoon_torn',y=top+(t==3?.5:1.5),z=az+(t==3?11:5);
 {m.cube(T,[-2,y,z-1],[6,2,6],shroud,{name:'shell_floor'});m.cube(T,[-2,y+2,z+3],[6,3,2],shroud,{name:'shell_end',rot:[-14,0,0]});
  m.cube(T,[-3,y+1,z],[1,3,4],oldSilk,{name:'flap',rot:[0,0,26]});m.cube(T,[4,y+1,z],[1,2,4],oldSilk,{name:'flap',rot:[0,0,-36]});
  m.cube(T,[-.5,y+1,z],[3,3,3],skull,{name:'trapped_skull',rot:[-8,-18,12]});
  const wrist=L.seg(m,T,[3,y+2,z+1],[6,y+[6,7,8,7][t],z-1],1,1,bone,{name:'arm'});
  m.bone('hand',T,wrist);m.cube('hand',[wrist[0]-1.5,wrist[1]-.5,wrist[2]-1],[3,2,2],bone,{name:'palm',rot:[0,0,-20]});
  for(const[dx,l,r]of[[-1.5,2,20],[-.3,3,0],[1,2,-24]])m.cube('hand',[wrist[0]+dx,wrist[1]+1,wrist[2]-.5],[1,l,1],bone,{name:'finger',rot:[-12,0,r]});}
}

function gather(m,{ad,az,ay}){const{lock}=L;
 // silk that gathers at the back end before a move: hidden until the wind-up
 for(const[n,w,h,y]of[['silk_a',4,7,0],['silk_b',8,11,1]]){m.bone(n,'abdomen',[0,ay+2,az+ad+2]);for(const a of[25,-40])m.cube(n,[-w/2,ay+2+y-h,az+ad+(n=='silk_a'?2.5:3.5)],[w,h,1],lock(w+a,{end:true,n:3}),{name:'gather',rot:[14,a,0],pivot:[0,ay+2,az+ad+3]});}
}

// Diamond: a shroud over a veined body, and the faces of others, all of them turned to you
function diamond(m,{aw,ah,ad,az,ay,W,H,my,mz}){const{seg,shroud,oldSilk,strand,face,flesh}=L,top=ay+ah;
 m.bone('shroud','abdomen',[0,top+4,az+6]);
 // the ridge the cloth hangs from
 seg(m,'shroud',[-aw/2-1,top+2,az+7],[-3,top+7,az+5],3,3,oldSilk,{name:'ridge'});seg(m,'shroud',[-3,top+7,az+5],[6,top+5,az+8],3,4,shroud,{name:'ridge'});seg(m,'shroud',[6,top+5,az+8],[aw/2+2,top,az+9],3,3,oldSilk,{name:'ridge'});
 // falls of silk: each bends twice and none is like the next
 const fall=(s,z,y,out,end,w,mat)=>{const x=s*(aw/2-3);const a=seg(m,'shroud',[x,y,z],[s*(aw/2+out),y-4,z+1],1,w,mat,{name:'fall'});
  const b=seg(m,'shroud',a,[a[0]+s*2.5,(a[1]+end)/2,a[2]+2],1,w-1,mat,{name:'fall'});seg(m,'shroud',b,[b[0]+s*.5,end,b[2]+3],1,Math.max(1,w-3),mat,{name:'fall'});};
 fall(-1,az+5,top+3,2,7,5,shroud);fall(-1,az+14,top+1,4,3,4,oldSilk);
 fall(1,az+7,top+3,3,10,4,oldSilk);fall(1,az+15,top,2,2,6,shroud);
 // the one line it goes up: hidden except while it does
 m.bone('dragline','abdomen',[0,ay+3,az+ad+2]);m.cube('dragline',[-.5,ay+3,az+ad+1.5],[1,56,1],L.thread,{name:'dragline'});
 // what is left of the wrap once it has been torn: hidden until then. It lies flat on the sac's widest side
 // and back faces (see sac), thinned so that it hugs them
  m.bone('rags','abdomen',[0,ay+ah,az+ad*.55]);
  {const n=Math.round,H=ah+1,cy=ay+ah*.52+n(H*-.06),cz=az+ad*.55+1,rag=(x,y,z,w,h,rot)=>m.cube('rags',[x-w/2,y-h,z-.5],[w,h,1],L.lock(Math.abs(x+w),{end:true,n:3}),{name:'rags',rot,pivot:[x,y,z],inflate:-.3});
   for(const[s,dz,w]of[[-1,-.08,.4],[1,.12,.34]])rag(s*(aw/2+.25),cy+n(H*.5)/2,cz+n(ad*.02)+ad*dz,n(ad*w),n(H*.5),[0,90,0]);
   for(const[x,w,h,a]of[[-.14,.24,.54,7],[.15,.18,.4,-8]])rag(aw*x,cy+n(H*.54)/2,cz+ad/2+.25,Math.max(3,n(aw*w)),n(H*h),[0,0,a]);}
 // the wrap of brood_wrap: hidden except while it heals
 m.bone('wrap','body',[0,14,0]);
 const r=rng(9),R=(a,b)=>a+r()*(b-a);
 // broad torn sheets wound round an egg shape, each at its own slant
 for(let k=0;k<10;k++){const a=k/10*360+R(-9,9),w=17+(R(0,5)|0),h=27+(R(0,8)|0),p=[0,2,3];
  m.cube('wrap',[-w/2,2+(k%3),3-19],[w,h,1],L.gauze(k%2?[190,190,184]:[160,156,154],.55),{name:'wrap',rot:[R(6,16),a,R(-12,12)],pivot:p});}
 m.cube('wrap',[-8,30,-5],[16,1,16],L.gauze([190,190,184],.5),{name:'wrap',rot:[4,20,-6]});
}

/** The model, and the files the game will read once it is registered: see art/TIERS.md of the looks system (#22). */
function emit(m,t){L.write(m);const dir=k=>{const d='out/assets/'+k;fs.mkdirSync(d,{recursive:true});return d},id=m.id;
 fs.writeFileSync(dir('looks/spider')+`/${id}.json`,JSON.stringify(SETTINGS[t],null,2)+'\n');fs.copyFileSync(`out/${id}.geo.json`,dir('geo/look/spider')+`/${id}.geo.json`);
 for(const f of[`${id}.png`,`${id}_glowmask.png`])fs.copyFileSync('out/'+f,dir('textures/entity/look/spider')+'/'+f);
 fs.copyFileSync(`out/${id}.animation.json`,dir('animations/look/spider')+`/${id}.animation.json`);}
if(process.argv[1]?.endsWith('spider_tiers.mjs'))TIERS.forEach((_,t)=>emit(spider(t),t));
