import{Model,finish,cl,sh,mix,wave,R,P,Sc,shake}from'./kit.mjs';
const V=[168,76,255],VH=[232,196,255],VD=[92,36,158],SKIN=[30,27,36];
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
// tight black skin: faint highlights so it never reads as flat black
const skin=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let k=.78+g[y*w+x]*.45;if(y==0&&h>1)k*=1.35;if(y==h-1&&h>2)k*=.75;if(f=='down')k*=.7;return[...sh(SKIN,k),0]}};
// ribs on the chest and flanks, vertebrae on the back
const ribs=(f,w,h,r)=>{const b=skin(f,w,h,r);return(x,y)=>{const m=(w-1)/2,d=Math.abs(x-m);
 if(f=='north'){const yy=y-(d>2?1:0);if(d<.6)return y%2?b(x,y):[78,70,84,0];if(yy%3==1&&yy<h-1)return[92,82,96,0];if(yy%3==2)return[14,12,19,0]}
 if(f=='south'){if(d<1.1)return y%3==2?[18,15,22,0]:[104,94,102,0];if((y+(d>2?1:0))%3==1)return[62,55,70,0]}
 if((f=='east'||f=='west')&&(y+Math.floor(x/2))%3==1)return[76,67,82,0];return b(x,y)}};
// thin glowing crack running down a limb
const cracked=(base,faces)=>(f,w,h,r)=>{const b=base(f,w,h,r),c=new Map();if(faces.includes(f)&&h>3){let x=Math.floor(r()*w);const a=1+Math.floor(r()*h*.3),z=h-1-Math.floor(r()*h*.3);for(let y=a;y<z;y++){c.set(y*w+x,(y-a)%7==3?VH:(y<a+3||y>z-4||(y-a)%3==0)?VD:V);if(r()<.25&&w>1)x=(x+1)%w}}
 return(x,y)=>{const e=c.get(y*w+x);return e?[...e,e==VD?.6:1]:b(x,y)}};
// torn cloth: vertical folds, violet burning hem
const cloth=(hem=true)=>(f,w,h,r)=>{const g=noise(w,h,r),col=[...Array(w)].map(()=>.7+r()*.55),tear=[...Array(w)].map(()=>Math.floor(r()*3));return(x,y)=>{
 if(hem&&h>2){const d=h-1-y;if(d==0)return tear[x]?[...V,1]:[...VH,1];if(d==1&&tear[x]==2)return[...VD,.8]}
 if(f=='down')return hem?[...V,1]:[26,18,36,0];if(w>2&&h>4&&x==0&&y>h*.45&&g[y*w+x]>.25)return[...VD,.7];let k=col[x]*(.85+g[y*w+x]*.3);return[...sh([58,44,76],k),0]}};
// half a head: smooth blank bone-dark face, raw violet inside the split
const half=(inner)=>(f,w,h,r)=>{const b=skin(f,w,h,r),g=noise(w,h,r);return(x,y)=>{
 if(f==inner){if(x==0||x==w-1||y==0)return[...VD,.7];const t=(x+y)%3==0&&(x<2||x>w-3);return t?[176,164,150,0]:[...(g[y*w+x]>.6?VH:V),1]}
 if(f=='north'){const e=inner=='west'?w-1-x:x; // e: distance from the split
  if(e==0&&y>0&&y<h-1)return[...V,1];if(e==1&&(y==2||y==5))return[...VD,.8];return[...sh([74,66,80],.8+g[y*w+x]*.3-(y>h-3?.2:0)),0]}
 return b(x,y)}};
const glowc=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...(g[y*w+x]>.65?VH:g[y*w+x]>.2?V:VD),1]};
const bonem=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...sh(mix([140,128,118],[84,74,76],g[y*w+x]),f=='down'?.6:1),0]};
const claw=(f,w,h,r)=>(x,y)=>{const t=h>1?y/(h-1):r();return[...mix([66,56,72],[186,172,160],t),0]};

const m=new Model('void_herald',128,128,41);
m.bone('root',null,[0,0,0]).bone('body','root',[0,26,0]);
m.cube('body',[-3.5,25,-2],[7,3,4],skin,{name:'pelvis'}).cube('body',[-4.5,26,-1.5],[2,3,3],bonem,{name:'hip_bone',rot:[0,0,20]}).cube('body',[2.5,26,-1.5],[2,3,3],skin,{name:'hip_bone',rot:[0,0,-20]});
m.bone('torso','body',[0,28,0],[-5,0,0]);
m.cube('torso',[-1.5,27,-1],[3,6,3],ribs,{name:'waist'}).cube('torso',[-3.5,32,-2.5],[7,6,5],ribs,{name:'ribcage'}).cube('torso',[-4.5,37,-2],[9,4,4],ribs,{name:'chest'});
m.cube('torso',[-6.5,38.5,-1.5],[13,2,3],skin,{name:'collar'});
for(const[y,z,a]of[[29,1.8,-18],[32,2.6,-24],[35,2.4,-30],[38,2,-36]])m.cube('torso',[-.5,y,z],[1,2,2],bonem,{name:'vertebra',rot:[a,0,0]});
m.cube('torso',[-1.5,40,-1.5],[3,4,3],skin,{name:'neck'});
m.bone('look','torso',[0,43,0]).bone('head','look',[0,43,0],[5,0,0]);
m.cube('head',[-1,43,-2.6],[2,8,5],glowc,{name:'void_core'});
m.cube('head',[-2,42.5,-2],[4,2,4],skin,{name:'head_base'});
m.bone('head_left','head',[.6,43.5,.5]).bone('head_right','head',[-.6,43.5,.5]);
m.cube('head_left',[.5,43,-4],[4,10,7],half('west'),{name:'half_left'}).cube('head_left',[4,48,-1],[1,4,4],skin,{name:'temple_left'}).cube('head_left',[2,52.5,-1],[2,3,2],skin,{name:'crown_spur',rot:[-14,0,-10]});
m.cube('head_right',[-4.5,43,-4],[4,8,7],half('east'),{name:'half_right'}).cube('head_right',[-4.5,51,-1],[2,2,4],half('east'),{name:'half_right_back'}).cube('head_right',[-5,45,0],[1,3,3],bonem,{name:'temple_right'});
// arms: longer than the legs, claws below the knees
for(const s of[1,-1]){const n=s>0?'left':'right',x=s*7,X=(a,w)=>s>0?a:-a-w,inner=s>0?'west':'east';
 m.bone('arm_'+n,'torso',[x,39.5,0],[-3,0,s*7]);
 m.cube('arm_'+n,[x-1.5,38,-1.5],[3,3,3],skin,{name:'shoulder_'+n,inflate:.15}).cube('arm_'+n,[x-1,27,-1],[2,12,2],cracked(skin,['north','east','west']),{name:'upper_arm_'+n});
 m.bone('forearm_'+n,'arm_'+n,[x,27,0],[12,0,s*-2]);
 m.cube('forearm_'+n,[x-1.5,25.5,-1],[3,3,3],skin,{name:'elbow_'+n,inflate:-.25}).cube('forearm_'+n,[x-1,15,-1],[2,12,2],cracked(skin,['north','east','west']),{name:'forearm_'+n}).cube('forearm_'+n,[x-1.5,15,-1.5],[3,5,3],cracked(skin,['north','east','west','south']),{name:'wrist_'+n});
 m.cube('forearm_'+n,[x-.5,26,1],[1,4,1],bonem,{name:'elbow_spur_'+n,rot:[-25,0,0]});
 m.bone('hand_'+n,'forearm_'+n,[x,15,0]);
 m.cube('hand_'+n,[x-2,12.5,-1],[4,3,2],skin,{name:'palm_'+n});
 const fingers=[[-2,-9,6],[-.5,0,8],[1,9,n=='left'?3:6]];
 fingers.forEach(([dx,a,l])=>{const fx=x+dx;m.cube('hand_'+n,[fx,12.8-l,-1],[1,l,1],claw,{name:'claw_'+n,rot:[8,0,a],pivot:[fx+.5,13,-.5]});if(l>4)m.cube('hand_'+n,[fx,12.8-l-1.6,-1.9],[1,3,1],claw,{name:'claw_tip_'+n,rot:[32,0,a],pivot:[fx+.5,13-l,-.5]})});
 m.cube('hand_'+n,[x-s*2.6-.5,9,-1.5],[1,5,1],claw,{name:'thumb_'+n,rot:[14,0,s*-20],pivot:[x-s*2,14,-1]});}
// thin legs
for(const s of[1,-1]){const n=s>0?'left':'right',x=s*2.4;
 m.bone('leg_'+n,'body',[x,26,0],[7,0,s*2]).cube('leg_'+n,[x-1.5,13,-1.5],[3,14,3],skin,{name:'thigh_'+n,inflate:-.2});
 m.bone('shin_'+n,'leg_'+n,[x,13.5,0],[-13,0,0]).cube('shin_'+n,[x-1,1,-1],[2,13,2],skin,{name:'shin_'+n}).cube('shin_'+n,[x-1,12,-2],[2,3,2],s>0?skin:bonem,{name:'knee_'+n});
 m.bone('foot_'+n,'shin_'+n,[x,1,0],[6,0,s*-2]).cube('foot_'+n,[x-1.5,0,-4],[3,2,5],skin,{name:'foot_'+n});
 for(const dx of[-1.5,.5])m.cube('foot_'+n,[x+dx,0,-6],[1,1,2],claw,{name:'toe_'+n,inflate:.01});}
// the shroud: separate strips floating clear of the body. [name, parent, x, top, z, width, length, yaw, tilt, tail]
const STRIPS=[
 ['mantle_front_left','torso',5.4,41.5,-4.6,4,8,-22,10,1],['mantle_front_right','torso',-5.8,40.8,-4.6,4,12,20,8,-1],
 ['mantle_back_left','torso',4.2,43,4.6,5,13,16,-13,-1],['mantle_back_mid','torso',-.2,42,5.6,4,9,0,-18,1],['mantle_back_right','torso',-4.6,43.5,4.6,5,17,-16,-11,1],
 ['mantle_side_left','torso',10.2,43.5,1,4,6,-40,14,1],['mantle_side_right','torso',-10.2,42.5,1,4,8,40,14,-1],
 ['waist_front_left','body',3.2,28.5,-4.6,4,11,-14,9,-1],['waist_front_right','body',-2.8,27.5,-4.6,3,7,12,11,1],
 ['waist_back_left','body',3.2,29,4.4,5,14,24,-12,1],['waist_back_right','body',-3.2,28.5,4.6,5,16,-22,-10,-1],
 ['waist_side_left','body',5.2,28,0,4,9,-90,9,1],['waist_side_right','body',-5.2,28.5,0,4,12,90,9,1]];
for(const[n,par,x,y,z,w,l,yaw,tilt,t]of STRIPS){m.bone(n,par,[x,y,z],[0,yaw,0]);
 // tilt the hem away from the body
 const b=m.bones.at(-1),out=par&&Math.abs(yaw)==90?(yaw<0?1:-1):0;
 const rx=out?0:(z<0?tilt:-Math.abs(tilt)*1),rz=out?out*tilt:0;b.rotation=out?[0,0,rz]:[rx,yaw,0];
 // side strips are thin in x, others thin in z
 if(out){m.cube(n,[x-.5,y-l,z-w/2],[1,l,w],cloth(false),{name:n}).cube(n,[x-.5,y-l-4,z+(t>0?-w/2:w/2-2)],[1,4,2],cloth(),{name:n+'_tail',inflate:-.02}).cube(n,[x-.5,y-l-2,z+(t>0?w/2-1:-w/2)],[1,2,1],cloth(),{name:n+'_rag',inflate:-.03})}
 else{const w2=Math.max(1,w-2);m.cube(n,[x-w/2,y-l,z-.5],[w,l,1],cloth(false),{name:n}).cube(n,[x+(t>0?-w/2:w/2-w2),y-l-4,z-.5],[w2,4,1],cloth(),{name:n+'_tail',inflate:-.02}).cube(n,[x+(t>0?w/2-1:-w/2),y-l-2,z-.5],[1,2,1],cloth(),{name:n+'_rag',inflate:-.03})}}
m.pack();

// ---- animation
const SN=STRIPS.map(s=>s[0]),info=Object.fromEntries(STRIPS.map(s=>{const[n,,x,,z,,,yaw]=s;const side=Math.abs(yaw)==90;return[n,{side,sx:Math.sign(x)||1,front:z<0}]}));
// flare: degrees the hem swings away from the body (negative wraps inward)
const flareRot=(n,a,b=0)=>{const i=info[n];return i.side?[b,0,i.sx*a]:[i.front?a:-a,0,b]};
const strips=(f)=>Object.fromEntries(SN.map((n,i)=>[n,f(n,i)]));
const sway=(len,amp,off=2.2,lift=0)=>strips((n,i)=>{const ph=i*2.4;return{r:wave(len,(a,c)=>{const v=a*Math.cos(ph)+c*Math.sin(ph);return flareRot(n,lift+v*amp,(a*Math.sin(ph)-c*Math.cos(ph))*amp*.5)},12),p:wave(len,(a,c)=>[0,(a*Math.cos(ph+1)+c*Math.sin(ph+1))*off*.35,0],12)}});
const fl=(ks)=>strips((n,i)=>({r:ks.map(([t,a])=>[t,flareRot(n,a,t&&a?((i%2)*2-1)*a*.12:0)])}));
const head=(ks)=>({head_left:{r:ks.map(([t,a])=>[t,[0,a*.25,-a]]),p:ks.map(([t,a])=>[t,[a*.07,0,0]])},head_right:{r:ks.map(([t,a])=>[t,[0,-a*.25,a]]),p:ks.map(([t,a])=>[t,[-a*.07,0,0]])}});
const both=(part,ks)=>({[part+'_left']:R(ks),[part+'_right']:R(ks.map(([t,x,y,z])=>[t,x,-y,-z]))});
// knees bend and the pelvis drops by exactly as much, so the feet stay planted
// thigh and shin are 12.5 long and already slightly bent at rest (+7 and -6 degrees)
const drop=a=>{const c=v=>Math.cos(v*Math.PI/180);return 12.5*(c(7)-c(7+a)+c(6)-c(6+a))};
const bend=(d)=>{let lo=0,hi=90;for(let i=0;i<30;i++){const k=(lo+hi)/2;if(drop(k)<d)lo=k;else hi=k}return lo};
const crouch=(ks,z=0)=>{const o={body:{p:ks.map(([t,d])=>[t,[0,-d,z*d]])}};for(const n of['left','right'])for(const[b,f]of[['leg_',1],['shin_',-2],['foot_',1]])o[b+n]={r:ks.map(([t,d])=>[t,[f*bend(Math.max(0,d)),0,0]])};return o};
const w=(f,n=8)=>wave(1,f,n);
const leg=(s)=>{const o={},n=s>0?'left':'right';o['leg_'+n]={r:w((a,c)=>[a*s*24,0,0])};o['shin_'+n]={r:w((a,c)=>[-Math.max(0,c*s)*34,0,0])};o['foot_'+n]={r:w((a,c)=>[-a*s*24+Math.max(0,c*s)*34,0,0])};return o};
m.anims={
 idle:{length:3.2,loop:'loop',keys:{...sway(3.2,6,3),torso:{r:wave(3.2,a=>[a*2,0,0])},head:{r:wave(3.2,(a,c)=>[-a*2,0,c*3])},
  ...head([[0,2],[.8,3],[1.6,2],[1.9,10],[2,4],[2.1,9],[2.5,2],[3.2,2]]),
  arm_left:{r:wave(3.2,(a,c)=>[c*2,0,a*2])},arm_right:{r:wave(3.2,(a,c)=>[-c*2,0,-a*2])},hand_left:{r:wave(3.2,a=>[a*9,0,0])},hand_right:{r:wave(3.2,(a,c)=>[c*9,0,0])}}},
 walk:{length:1,loop:'loop',keys:{...sway(1,7,2,12),...leg(1),...leg(-1),body:{p:w(a=>[0,-a*a*2,0],16)},
  torso:{r:w((a,c)=>[-8-Math.abs(c)*3,a*6,0])},head:{r:w((a,c)=>[5,-a*6,0])},
  arm_left:{r:w(a=>[-a*18,0,3])},arm_right:{r:w(a=>[a*18,0,-3])},forearm_left:{r:w((a,c)=>[6-c*8,0,0])},forearm_right:{r:w((a,c)=>[6+c*8,0,0])}}},
 hurt:{length:.4,loop:'once',keys:{torso:R([[0,0,0,0],[.1,13,9,0],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,14,-12,8],[.4,0,0,0]]),...head([[0,0],[.1,16],[.4,0]]),...both('arm',[[0,0,0,0],[.1,-14,0,18],[.4,0,0,0]]),...fl([[0,0],[.12,22],[.4,0]])}},
 death:{length:1,loop:'hold',keys:{
  body:P([[0,0,0,0],[.2,0,1,0],[.45,0,-6,0],[.6,0,-12,0],[.72,0,-18,-4],[.85,0,-23,-5],[1,0,-23,-5]]),
  torso:R([[0,0,0,0],[.2,18,0,0],[.45,-6,0,4],[.7,-45,0,3],[.85,-84,0,0],[.92,-80,0,0],[1,-83,0,0]]),
  head:R([[0,0,0,0],[.2,28,0,0],[.45,-20,0,10],[.7,-5,0,6],[.85,6,8,0],[1,0,10,0]]),
  ...head([[0,0],[.2,30],[.45,8],[.85,34],[1,28]]),
  ...both('arm',[[0,0,0,0],[.2,-20,0,45],[.45,42,0,24],[.7,112,0,10],[.85,172,0,-26],[1,174,0,-30]]),
  ...both('forearm',[[0,0,0,0],[.2,30,0,0],[.45,55,0,0],[.7,28,0,0],[.85,-6,0,0],[1,-10,0,0]]),
  ...both('hand',[[0,0,0,0],[.45,30,0,0],[.7,20,0,0],[1,-8,0,0]]),
  // knees hit the ground first, then the hips travel forward until the legs lie flat behind
  ...both('leg',[[0,0,0,0],[.2,0,0,0],[.45,28,0,3],[.6,-6,0,4],[.72,-60,0,6],[.85,-90,0,8],[1,-90,0,8]]),
  ...both('shin',[[0,0,0,0],[.2,0,0,0],[.45,-60,0,0],[.6,-72,0,0],[.72,-18,0,0],[.85,10,0,0],[1,10,0,0]]),
  ...both('foot',[[0,0,0,0],[.45,26,0,0],[.6,-90,0,0],[.72,-90,0,0],[.85,-88,0,0],[1,-88,0,0]]),
  ...strips((n,i)=>{const s=info[n],up=n.startsWith('mantle'),k=(i%3)-1;
   // strips sink onto the body and the floor around it
   const end=s.side?[0,0,s.sx*(up?-14:80)]:[up?(s.front?0:-4):(s.front?86:-86),0,k*8];
   const ep=s.side?[up?-s.sx*2:0,0,0]:[0,0,up?(s.front?4.2:n=='mantle_back_mid'?-5:-2.5):0];
   return{r:[[0,[0,0,0]],[.25,flareRot(n,24)],[.6,flareRot(n,26,k*8)],[1,end]],p:[[0,[0,0,0]],[.5,[0,1,0]],[1,ep]]}})}},
 swipe:{length:1.15,loop:'once',keys:{...crouch([[0,0],[.3,3],[.42,4],[.5,6],[.7,6],[1.15,0]]),
  torso:R([[0,0,0,0],[.3,-6,-34,-5],[.42,-10,-36,-5],[.5,-28,8,2],[.62,-30,34,5],[.75,-26,36,4],[1.15,0,0,0]]),
  head:R([[0,0,0,0],[.3,0,28,0],[.42,4,30,0],[.5,18,-8,0],[.7,16,-28,0],[1.15,0,0,0]]),
  arm_left:R([[0,0,0,0],[.15,45,-60,5],[.3,86,-112,-7],[.42,92,-118,-7],[.46,82,-68,-7],[.5,70,-8,-7],[.62,62,48,-7],[.75,52,58,-7],[1.15,0,0,0]]),
  forearm_left:R([[0,0,0,0],[.3,18,0,0],[.42,26,0,0],[.5,-6,0,2],[.75,8,0,0],[1.15,0,0,0]]),
  hand_left:R([[0,0,0,0],[.42,-25,0,0],[.5,14,0,0],[.75,20,0,0],[1.15,0,0,0]]),
  arm_right:R([[0,0,0,0],[.42,26,0,-22],[.5,-24,0,-30],[.75,-34,0,-24],[1.15,0,0,0]]),forearm_right:R([[0,0,0,0],[.42,30,0,0],[.75,10,0,0],[1.15,0,0,0]]),
  ...head([[0,0],[.42,7],[.5,14],[.75,8],[1.15,0]]),...fl([[0,0],[.3,10],[.5,28],[.7,20],[.9,-4],[1.15,0]])}},
 veil:{length:2.3,loop:'once',keys:{
  root:{s:[[0,1],[.3,1.02],[.6,.9],[1,.7],[1.25,.6],[1.36,.58],[1.45,.95],[1.5,1.1],[1.65,1.08],[2,1],[2.3,1]]},
  ...crouch([[0,0],[.5,5],[1,9],[1.36,10],[1.45,2],[1.5,7],[1.75,7],[2.3,0]]),
  torso:R([[0,0,0,0],[.4,-16,0,0],[.9,-30,0,0],...shake(1,1.3,7,(k,s)=>[-34,s*3,s*2]),[1.36,-36,0,0],[1.43,14,0,0],[1.5,-26,0,0],[1.7,-24,0,0],[2.3,0,0,0]]),
  head:R([[0,0,0,0],[.9,-22,0,0],[1.36,-28,0,0],[1.43,22,0,0],[1.5,24,0,0],[1.75,20,0,0],[2.3,0,0,0]]),
  ...both('arm',[[0,0,0,0],[.25,30,0,30],[.7,24,0,-12],[1.36,22,0,-14],[1.43,150,0,42],[1.5,72,0,8],[1.6,48,0,2],[1.8,46,0,4],[2.3,0,0,0]]),
  ...both('forearm',[[0,0,0,0],[.7,92,0,44],[1.36,98,0,50],[1.43,15,0,0],[1.5,6,0,0],[1.8,12,0,0],[2.3,0,0,0]]),
  ...both('hand',[[0,0,0,0],[.7,30,0,-10],[1.36,30,0,-10],[1.43,-35,0,0],[1.5,28,0,0],[1.8,22,0,0],[2.3,0,0,0]]),
  ...head([[0,0],[1,0],[1.36,0],[1.45,22],[1.5,28],[1.8,16],[2.3,0]]),
  ...strips((n,i)=>{const s=info[n],inx=s.side?-s.sx*4:0,inz=s.side?0:(s.front?2.4:-2.4),k=(i%2)*2-1;const at=(a,q,b=0)=>[flareRot(n,a,b),[inx*q,0,inz*q]];
    const ks=[[0,at(0,0)],[.25,at(18,0)],[.7,at(-8,.7,k*10)],[1,at(-10,1,k*22)],[1.36,at(-10,1,k*30)],[1.45,at(30,-.3)],[1.5,at(62,-.6,k*8)],[1.75,at(36,0)],[2.05,at(-6,0)],[2.3,at(0,0)]];
    return{r:ks.map(([t,v])=>[t,v[0]]),p:ks.map(([t,v])=>[t,v[1]])}})}},
 void_pull:{length:2.3,loop:'once',keys:{...crouch([[0,0],[.45,3],[1.3,4],[1.5,6],[1.75,6],[2.3,0]]),
  torso:R([[0,0,0,0],[.45,-18,0,0],...shake(.6,1.3,10,(k,s)=>[-20-k*5,s*(1+k*2),s*k*2]),[1.4,-27,0,0],[1.5,12,0,0],[1.75,10,0,0],[2.3,0,0,0]]),
  head:R([[0,0,0,0],[.45,16,0,0],[1.4,24,0,0],[1.5,-8,0,0],[1.75,-6,0,0],[2.3,0,0,0]]),
  ...head([[0,0],[.25,14],[.5,32],[.9,36],[1.3,40],[1.4,42],[1.5,34],[1.75,26],[2.05,4],[2.3,0]]),
  ...both('arm',[[0,0,0,0],[.5,52,0,-6],[.9,58,0,-10],[1.3,64,0,-12],[1.4,150,0,10],[1.5,62,0,26],[1.75,58,0,28],[2.3,0,0,0]]),
  ...both('forearm',[[0,0,0,0],[.5,64,0,36],[1.3,70,0,40],[1.4,40,0,10],[1.5,6,0,0],[1.75,10,0,0],[2.3,0,0,0]]),
  ...both('hand',[[0,0,0,0],[.5,-30,0,18],...shake(.65,1.3,8,(k,s)=>[-30+s*10,0,18+k*8]),[1.4,-20,0,0],[1.5,45,0,-18],[1.75,40,0,-15],[2.3,0,0,0]]),
  ...strips((n,i)=>{const s=info[n],ph=(i%3)*3;return{r:[[0,flareRot(n,0)],[.5,flareRot(n,s.front?26:8)],[.85,flareRot(n,(s.front?36:4)+ph)],[1.1,flareRot(n,(s.front?28:10)-ph)],[1.4,flareRot(n,(s.front?42:4)+ph)],[1.5,flareRot(n,s.front?-4:40)],[1.8,flareRot(n,s.front?10:12)],[2.3,flareRot(n,0)]]}})}},
 // the head splits wide and stays open while the ray burns (2 s)
 void_gaze:{length:4.2,loop:'once',keys:{...crouch([[0,0],[.6,2],[1.3,4],[1.5,6],[3.5,6],[4.2,0]]),
  torso:R([[0,0,0,0],[.5,8,0,0],[1.2,14,0,0],[1.38,16,0,0],[1.5,-16,0,0],...shake(1.65,3.5,20,(k,s)=>[-16,s*1.2,s]),[4.2,0,0,0]]),
  head:R([[0,0,0,0],[.6,-20,0,0],[1.2,-26,0,0],[1.38,-24,0,0],[1.5,12,0,0],...shake(1.65,3.5,20,(k,s)=>[12,s*1.5,s*1.5]),[4.2,0,0,0]]),
  ...head([[0,0],[.5,6],[1,14],[1.35,18],[1.5,46],[1.7,40],[2.1,44],[2.5,40],[2.9,44],[3.3,40],[3.5,42],[3.9,8],[4.2,0]]),
  ...both('arm',[[0,0,0,0],[.6,20,0,22],[1.3,34,0,30],[1.5,-20,0,38],...shake(1.65,3.5,14,(k,s)=>[-22,0,38+s*2]),[4.2,0,0,0]]),
  ...both('forearm',[[0,0,0,0],[.6,50,0,0],[1.3,70,0,0],[1.5,25,0,0],[3.5,25,0,0],[4.2,0,0,0]]),
  ...both('hand',[[0,0,0,0],[1.3,30,0,0],[1.5,-35,0,12],[3.5,-35,0,12],[4.2,0,0,0]]),
  ...strips((n,i)=>{const s=info[n],back=s.front?0:1,hi=back?30:10;
    return{r:[[0,flareRot(n,0)],[.8,flareRot(n,-6)],[1.3,flareRot(n,-10)],[1.5,flareRot(n,hi+14)],...shake(1.7,3.5,12,(k,q)=>[flareRot(n,hi+(i%2?q:-q)*7)]),[4.2,flareRot(n,0)]]}})}},
 // hands drag two tears open behind the shoulders, then beckon the orbs out
 rift_orbs:{length:3,loop:'once',keys:{...crouch([[0,0],[.6,3],[1,5],[2.4,4],[3,0]]),
  torso:R([[0,0,0,0],[.35,-18,0,0],[.75,-4,0,0],[.9,10,0,0],[1,-14,0,0],[1.35,-6,0,0],[1.7,-12,0,0],[2,-6,0,0],[2.4,-12,0,0],[3,0,0,0]]),
  head:R([[0,0,0,0],[.35,16,0,0],[.9,-14,0,0],[1,10,0,0],[2.4,8,0,0],[3,0,0,0]]),
  ...head([[0,0],[.5,8],[.9,16],[1,30],[1.35,18],[1.7,28],[2,18],[2.4,28],[3,0]]),
  ...both('arm',[[0,0,0,0],[.35,50,0,6],[.6,30,0,88],[.9,-10,0,108],[1,66,0,44],[1.35,56,0,56],[1.7,70,0,46],[2,56,0,56],[2.4,70,0,46],[3,0,0,0]]),
  ...both('forearm',[[0,0,0,0],[.35,80,0,30],[.6,20,0,30],[.9,40,0,42],[1,4,0,0],[1.35,30,0,0],[1.7,4,0,0],[2,30,0,0],[2.4,4,0,0],[3,0,0,0]]),
  ...both('hand',[[0,0,0,0],[.6,-30,0,10],[.9,-45,0,18],[1,30,0,0],[1.35,-20,0,0],[1.7,30,0,0],[2,-20,0,0],[2.4,30,0,0],[3,0,0,0]]),
  ...fl([[0,0],[.6,14],[.9,18],[1,34],[1.35,16],[1.7,28],[2,16],[2.4,28],[2.7,6],[3,0]])}},
 // curls up, then bursts open in a scream
 enrage:{length:1.8,loop:'once',keys:{...crouch([[0,0],[.5,8],[.88,11],[1,2],[1.45,2],[1.8,0]]),
  torso:R([[0,0,0,0],[.4,-34,0,0],...shake(.5,.88,6,(k,s)=>[-42-k*6,s*4,s*3]),[1,22,0,0],...shake(1.1,1.45,7,(k,s)=>[20,s*3,s*2.5]),[1.8,0,0,0]]),
  head:R([[0,0,0,0],[.5,-20,0,0],[.88,-28,0,0],[1,26,0,0],...shake(1.1,1.45,7,(k,s)=>[24,s*6,s*6]),[1.8,0,0,0]]),
  ...head([[0,0],[.5,2],[.88,4],[1,56],[1.15,46],[1.25,56],[1.35,46],[1.45,52],[1.8,0]]),
  ...both('arm',[[0,0,0,0],[.5,78,0,-14],[.88,88,0,-18],[1,-6,0,96],...shake(1.1,1.45,7,(k,s)=>[-6+s*4,0,92+s*5]),[1.8,0,0,0]]),
  ...both('forearm',[[0,0,0,0],[.5,90,0,34],[.88,100,0,40],[1,8,0,14],[1.45,8,0,14],[1.8,0,0,0]]),
  ...both('hand',[[0,0,0,0],[.88,30,0,-10],[1,-45,0,20],[1.45,-45,0,20],[1.8,0,0,0]]),
  ...fl([[0,0],[.5,-8],[.88,-10],[1,52],[1.1,40],[1.2,54],[1.3,42],[1.45,48],[1.8,0]])}}};
// ---- sightless: the eye is torn and clamped shut, so it gropes ahead with bowed head
// the halves of the head close over the core. turn: how far each jaws open again, in degrees
const sealed=(ks)=>({head_left:{r:ks.map(([t,q,a=0])=>[t,[0,0,-a]]),p:ks.map(([t,q,a=0])=>[t,[-q*.5+a*.07,0,0]])},head_right:{r:ks.map(([t,q,a=0])=>[t,[0,0,a]]),p:ks.map(([t,q,a=0])=>[t,[q*.5-a*.07,0,0]])}});
// the pose it keeps while blind: hunched, head hung, both arms out in front
const GROPE={torso:[-20,0,0],head:[34,0,0],arm:[62,6,10],forearm:[26,0,0],hand:[-18,0,8]};
const feel=(len,side)=>wave(len,(a,c)=>side>0?[GROPE.arm[0]+a*14,GROPE.arm[1]+c*16,GROPE.arm[2]]:[GROPE.arm[0]-a*14,-GROPE.arm[1]+c*16,-GROPE.arm[2]],12);
const grope=(len)=>({arm_left:{r:feel(len,1)},arm_right:{r:feel(len,-1)},
 forearm_left:{r:wave(len,(a,c)=>[GROPE.forearm[0]+c*12,0,0],12)},forearm_right:{r:wave(len,(a,c)=>[GROPE.forearm[0]-c*12,0,0],12)},
 hand_left:{r:wave(len,(a,c)=>[GROPE.hand[0]+c*14,0,GROPE.hand[2]],12)},hand_right:{r:wave(len,(a,c)=>[GROPE.hand[0]-c*14,0,-GROPE.hand[2]],12)}});
const shut=sealed([[0,1]]);
m.anims.sightless={length:2.4,loop:'loop',keys:{...sway(2.4,4,2),...shut,...grope(2.4),...crouch([[0,4],[2.4,4]]),
 torso:{r:wave(2.4,(a,c)=>[GROPE.torso[0]+a*2,c*5,0],12)},
 // it cocks its head to listen
 head:{r:wave(2.4,(a,c)=>[GROPE.head[0],c*16,a*14],12)}}};

m.anims.sightless_walk={length:1,loop:'loop',keys:{...sway(1,7,2,10),...shut,...grope(1),...leg(1),...leg(-1),body:{p:w(a=>[0,-a*a*2,0],16)},
 torso:{r:w((a,c)=>[GROPE.torso[0]-Math.abs(c)*3,a*7,0],12)},head:{r:w((a,c)=>[GROPE.head[0],-a*7,c*8],12)}}};
m.anims.eye_seals={length:.8,loop:'hold',keys:{...crouch([[0,0],[.4,1],[.8,4]]),
 ...sealed([[0,0],[.15,0,40],[.3,0,34],[.4,1.15],[.55,.95],[.8,1]]),
 torso:R([[0,0,0,0],[.2,20,0,0],[.4,-34,0,0],[.8,...GROPE.torso]]),
 head:R([[0,0,0,0],[.2,28,0,0],[.4,40,0,-12],[.55,30,0,10],[.8,...GROPE.head]]),
 // it claws at its own face
 ...both('arm',[[0,0,0,0],[.2,40,0,40],[.4,128,0,-20],[.55,118,0,-14],[.8,...GROPE.arm]]),
 ...both('forearm',[[0,0,0,0],[.2,40,0,0],[.4,96,0,46],[.55,90,0,40],[.8,...GROPE.forearm]]),
 ...both('hand',[[0,0,0,0],[.4,30,0,0],[.8,...GROPE.hand]]),
 ...fl([[0,0],[.2,20],[.4,34],[.6,8],[.8,0]])}};
m.anims.eye_opens={length:1,loop:'hold',keys:{...crouch([[0,4],[.5,5],[.8,0],[1,0]]),
 ...sealed([[0,1],[.3,.9,3],[.45,1],[.65,.5,8],[.8,0,42],[.9,0,30],[1,0,6]]),
 torso:R([[0,...GROPE.torso],[.6,-32,0,0],[.8,12,0,0],[1,0,0,0]]),
 head:R([[0,...GROPE.head],[.6,40,0,0],[.8,-14,0,0],[1,0,0,0]]),
 ...both('arm',[[0,...GROPE.arm],[.5,30,0,6],[.8,-12,0,46],[1,0,0,0]]),
 ...both('forearm',[[0,...GROPE.forearm],[.5,70,0,20],[.8,8,0,0],[1,0,0,0]]),
 ...both('hand',[[0,...GROPE.hand],[.8,-30,0,16],[1,0,0,0]]),
 ...fl([[0,0],[.6,-6],[.8,36],[1,0]])}};
if(process.env.DIAG){for(const[a,t]of[['death',.6],['death',.85],['idle',0],['walk',.25],['swipe',.5],['veil',1.36],['veil',1.5],['void_pull',1.5],['death',.45],['death',.7],['death',1]]){m.pose=m.sample(a,t);const q=m.quads(),mins={};for(const x of q)for(const p of x.p)mins[x.b]=Math.min(mins[x.b]??99,p[1]);console.log(a,t,'low',Object.entries(mins).filter(e=>a=='death'?(e[1]<-.6||e[1]>8):e[1]<-.3).map(([k,v])=>k+':'+v.toFixed(1)).join(' '),'feet',mins.foot_left.toFixed(1),mins.foot_right.toFixed(1),'claw',mins.hand_left.toFixed(1),mins.hand_right.toFixed(1),JSON.stringify(m.bounds()))}m.pose=null}
finish(m,{box:[10.6,51],strikes:{swipe:.5,veil:1.5,void_pull:1.5,void_gaze:1.5,rift_orbs:1,enrage:1,eye_seals:.4,eye_opens:.8},frameScale:3.1,cy:26,scale:6.6});
