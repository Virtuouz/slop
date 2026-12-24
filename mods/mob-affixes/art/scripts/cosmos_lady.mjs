// The lady of the cosmos, concept model, third pass: a human woman first. A serene face at twice the texel density,
// long silver hair that drifts as under water and turns into sky, a fitted night bodice with a high collar, a long
// see-through gown, open arms. She hovers over a broken spire, inside three orbits, with a city for a crown.
// 16 units = 1 block, about 14 blocks to the crown top. Facing -Z. "r" is her right hand side (+X is her left).
import fs from'node:fs';
import{Model,FACES,png,sh,mix,cl,h2,strut,at}from'./cosmos_lady_lib.mjs';

// ---- painters
const out=(c,f,g=0)=>[...sh(c,f=='down'?.6:f=='up'?1.1:1),g];
const seedOf=c=>Math.abs(c.from[0]*13.7+c.from[1]*3.1+c.from[2]*7.9+c.size[0])%97;
const DEEP=[34,22,62],VIOLET=[74,48,128],LILAC=[142,108,214],COLD=[222,234,255],GOLD=[190,148,66],RIM=[104,112,190];
/** Paints by the place of each texel in the model, so that several boxes read as one smooth surface. */
const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,i,j,w,h)}};
/** Night armor: overlapping plates with a lit upper edge and a dark seam, a ridge, and stars held inside. */
const night=({plate=9,base=[21,16,38],stars=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length;return(x,y)=>{
 const u=Math.abs(x-(w-1)/2),v=y+Math.floor(u*.6),p=((v%plate)+plate)%plate;let k=1.08-p/plate*.2,col=base;
 if(p==0){col=mix(base,RIM,.4);k=1}else if(p==plate-1)k=.79;
 if(w>7&&Math.abs(u-Math.floor(w*.3))<.6&&p>1)k*=1.25;if(w>4&&u<1&&p>1)k*=.8;
 if(x==0||y==0){k*=1.1;if(w>3&&p)col=mix(col,RIM,.45)}if(x==w-1||y==h-1)k*=.8;
 const n=h2(x+s*3,y+s);if(stars&&n>1-.006*stars&&p>1&&p<plate-1)return[...COLD,1];if(stars&&n<.012&&p>1)return[...LILAC,.7];
 return out(sh(col,k),f,p==0&&w>3?.22:0)}};
/** Her night skin: one dark surface, stars, a slow band of nebula, a faint light along the edges. */
const skin=world((x,y,z,f,i,j,w,h)=>{const X=Math.floor(x),Y=Math.floor(y),n=h2(X+Math.floor(z)*7,Y);
 if(n>.982)return[...COLD,1];
 const d1=y-(127+x*1.5+Math.sin(x*.35)*4),d2=y-(150-x*.9),band=Math.exp(-d1*d1/60)+.6*Math.exp(-d2*d2/24);
 let c=mix([46,36,94],[108,72,170],band*.85);c=mix(c,[60,104,170],Math.max(0,band-.6)*.8);
 if((f=='north'||f=='south')&&w>3&&(i==0||i==w-1))return[...mix(c,[170,152,240],.75),.85];
 return out(sh(c,.97+n*.06),f,band>.7?.55:.2)});
/** Her own skin, on forearms and hands: moonlight, soft across the width, so that a limb reads as round. */
const flesh=(f,w,h,r,c)=>(x,y)=>{const u=w>1?x/(w-1):.5;let k=1.04-.3*u*u+(u<.3?.05:0);if(f=='down')k*=.75;if(f=='up')k*=1.05;return[...sh([192,172,228],k),.5]};
/** The same round shading in night cloth: the close sleeves of her upper arms. */
const sleeve=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const u=w>1?x/(w-1):.5,n=h2(x+s,y+s*3);if(n>.985)return[...COLD,1];if(x==0&&w>2)return[150,132,222,.8];return[...sh([56,42,108],1.1-.45*u*u+n*.04),.15]}};

// ---- curves and ribbons
const sub=(a,b)=>a.map((v,i)=>v-b[i]),add=(a,b)=>a.map((v,i)=>v+b[i]),mul=(a,k)=>a.map(v=>v*k),unit=a=>mul(a,1/(Math.hypot(...a)||1)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
/** Points along a smooth curve through the control points. */
const spline=(P,n)=>[...Array(n+1)].map((_,k)=>{const t=k/n*(P.length-1),i=Math.min(P.length-2,Math.floor(t)),u=t-i,[a,b,c,d]=[P[Math.max(0,i-1)],P[i],P[i+1],P[Math.min(P.length-1,i+2)]];
 return b.map((_,j)=>.5*(2*b[j]+(c[j]-a[j])*u+(2*a[j]-5*b[j]+4*c[j]-d[j])*u*u+(3*b[j]-a[j]-3*c[j]+d[j])*u*u*u))});
/** A flat sheet from a to b, its width along u. Blockbench's Euler order is Z, Y, X. */
function ribbon(bone,a,b,u,w,mat,name=bone){const d=unit(sub(b,a)),l=Math.hypot(...sub(b,a));let X=unit(sub(u,mul(d,u.reduce((n,v,i)=>n+v*d[i],0))));const Y=mul(d,-1),Z=cross(X,Y),deg=180/Math.PI;
 const rot=[Math.atan2(Y[2],Z[2])*deg,Math.asin(-X[2])*deg,Math.atan2(X[1],X[0])*deg],len=Math.round(l)+1;
 m.cube(bone,[a[0]-w/2,a[1]-len,a[2]],[w,len,0],mat,{name,pivot:a,rot})}
/** Width direction of a strand: across the front at twist 0, running into depth at twist 90. */
const across=(d,twist)=>{d=unit(d);let a=unit(cross(d,[0,0,1]));if(a[0]<0)a=mul(a,-1);const b=unit(cross(d,a)),t=twist*Math.PI/180;return add(mul(a,Math.cos(t)),mul(b,Math.sin(t)))};

// ---- hair: silver at the head, lilac, violet, and at the ends a strip of starry sky
const HAIR=[[0,[232,224,250]],[.25,[196,178,238]],[.5,[138,112,200]],[.72,[70,48,132]],[1,[26,18,58]]];
const ramp=(S,t)=>{let i=S.findIndex(q=>q[0]>=t);i=i<1?(i<0?S.length-1:1):i;const[a,p]=S[i-1],[b,q]=S[i];return mix(p,q,(t-a)/(b-a))};
/** s0..s1: which stretch of the whole strand this sheet is. */
const hair=(s0,s1,seed)=>(f,w,h,r,c)=>{if(f!='north'&&f!='south')return()=>[0,0,0,-1];return(x0,y)=>{const x=f=='south'?w-1-x0:x0,t=s0+(s1-s0)*y/h,
 half=w/2*(t<.6?1-t*.15:Math.max(.15,.91-(t-.6)*1.8)),wave=Math.sin((t*9)+seed)*1.1,d=x+.5-w/2-wave*(t>.15);
 if(Math.abs(d)>half)return[0,0,0,-1];const lane=((Math.floor(x+wave*1.5+seed)%4)+4)%4,n=h2(x+seed*7,y+Math.floor(s0*50));
 if(lane==3&&t>.3&&h2(Math.floor((x+seed)/4),Math.floor(seed))<t)return[0,0,0,-1];
 if(t>.62&&n<(t-.62)*.9)return[0,0,0,-1];
 if(n>(t>.6?.95:.995))return[...COLD,1];
 const k=[1.07,1,.91,.96][lane];return[...sh(ramp(HAIR,t),k),t<.3?.55:t<.55?.35:.18]}};
// ---- the gown: near black at the waist, violet, a pale see-through hem that comes apart
const GOWN=[[0,[20,13,42]],[.4,[46,30,92]],[.7,[82,56,146]],[1,[160,140,216]]];
const gown=(s0,s1,seed,w0,w1,{sheer=1,lining=0}={})=>(f,w,h,r,c)=>{if(f!='north'&&f!='south')return()=>[0,0,0,-1];return(x0,y)=>{const x=f=='south'?w-1-x0:x0,v=y/h,t=s0+(s1-s0)*v,
 half=(w0+(w1-w0)*v)/2,d=x+.5-w/2,Y=y+Math.floor(s0*170),n=h2(x+seed*11,Y);
 if(Math.abs(d)>half)return[0,0,0,-1];
 const gone=t>.7&&n<(t-.7)*3.2||sheer&&t>.52&&x%3==0&&h2(Math.floor(x/3)+seed,Math.floor(Y/9))<(t-.45)*1.3;
 if(t>.66&&h2(x*3+seed,Y*7)>(lining?.992:.975))return[...(n>.5?COLD:[188,174,238]),1];
 if(gone)return[0,0,0,-1];if(n>.996)return[...COLD,1];
 const fold=Math.sin((d/half)*7+seed+Math.sin(t*5+seed)),col=ramp(GOWN,lining?t*.55:t);
 if(fold>.86&&t>.2)return[...mix(col,LILAC,.45),.45];return[...sh(col,1+fold*.2),t>.7?.4:.08]}};
const gold=(glow=0)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const a=h>=w?y:x;if(h2(a+s,h>=w?x:y)>.9)return[255,232,170,Math.max(.7,glow)];return out(sh(GOLD,a%4==0?.84:a%4==2?1.14:1),f,glow)}};
const white=(f,w,h,r,c)=>(x,y)=>[...(h2(x,y+seedOf(c))>.7?[168,190,255]:COLD),1];
/** Lightning held still: a white heart and a violet skin. */
const bolt=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const e=w>1&&(x==0||x==w-1),n=h2(x+s,y);return e?[...(n>.5?LILAC:[180,160,255]),1]:[...(n>.8?[196,212,255]:[244,248,255]),1]}};
/** Falling light: broken threads. */
const rain=(seed=0)=>(f,w,h,r,c)=>{const s=seedOf(c)+seed;return(x,y)=>{if(f!='north'&&f!='south')return[0,0,0,-1];if(x%4!=1||h2(x,s)<.25)return[0,0,0,-1];const v=(y+Math.floor(h2(x+1,s)*40))%23;if(v>13||h2(x,Math.floor(y/3)+s)<.15)return[0,0,0,-1];return[...(v>10?COLD:v>5?LILAC:VIOLET),1]}};
/** The spire: courses of black stone, pilasters, tall lit windows. */
const masonry=(lit=.4)=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length*3;return(x,y)=>{
 const row=Math.floor(y/5),bx=(x+row%2*3)%7,col=x%8,win=Math.floor(x/8)+Math.floor(y/13)*31;
 if(w>5&&f!='up'&&f!='down'&&col>=3&&col<=4&&y%13>=4&&y%13<=10&&x<w-2&&y<h-2){if(h2(win,s)<lit*.8)return[...(y%13<6?[255,230,160]:[214,160,70]),1];return[6,4,14,0]}
 let k=y%5==0?1.25:y%5==4?.72:1;if(bx==0)k*=.76;if(col==0)k*=1.3;if(col==7)k*=.78;if(y<2)k*=1.35;if(x==0||x==w-1)k*=1.3;k*=.92+h2(Math.floor((x+row%2*3)/7),row+s)*.2;
 return out(sh([34,28,60],1+(k-1)*.6),f)}};
const star=(f,w,h,r,c)=>(x,y)=>{const d=Math.abs(x-(w-1)/2)/(w/2)+Math.abs(y-(h-1)/2)/(h/2);return d<.5?[255,255,255,1]:d<1.1?[196,208,255,1]:h2(x,y)>.5?[...VIOLET,1]:[...LILAC,1]};


// ---- the face. Painted by place, two texels to the unit, so that the boxes of the profile read as one face.
const SKIN=[222,208,242],CRACK=2;
const faceSkin=world((x,y,z,f)=>{const u=Math.abs(x),n=h2(Math.floor(x*2),Math.floor(y*2));
 const d=Math.hypot((x+3)/13,(y-176)/19);let c=mix(SKIN,[160,140,206],Math.max(0,(d-.35)*1.1)),g=.78;
 if(y<170&&y>164&&u>4.5)c=mix(c,[168,142,206],Math.min(1,(u-4.5)/4)*.55);          // under the cheekbone
 if(y<172&&y>168&&u>3&&u<8)c=mix(c,[226,196,236],.35);                              // the cheek itself
 if(f=='east'||f=='west'){const put=col=>[...col,.75];                                 // the profile: brow, eye, the corner of the mouth
  if(Math.abs(x)<3)return[...sh(c,.95),.72];
  if(z<-6.5&&Math.abs(y-176)<.45)return put([132,108,174]);
  if(z<-7.5&&y>171.8&&y<173)return put([64,42,100]);if(z<-8&&y>170.6&&y<=171.8)return put([170,134,244]);
  if(z<-8&&Math.abs(y-162.9)<.4)return put([112,62,118]);
  return[...sh(c,.95),.72]}
 if(f!='north')return[...sh(c,f=='down'?.93:.98),.65];
 const put=(col,gl=g)=>[...col,gl];
 // the crack: one texel wide, past the middle of the mouth, from hairline to chin
 const wander=[0,0,.5,0,-.5,0,0,.5][((Math.floor(y/2.5)%8)+8)%8];if(Math.abs(x-CRACK+.25-wander*.7)<.3)return put([112,80,154],.2);
 // brows
 const bw=(u-4.6)/3.4;if(Math.abs(bw)<1){const by=175.4+1.1*(1-bw*bw)-.3*Math.max(0,bw);if(Math.abs(y-by)<.42)return put(mix(c,[104,82,146],.8-.3*Math.abs(bw)),.45)}
 // eyes: heavy lids half down, lashes, a pale violet iris
 const e=(u-5)/2.7;if(Math.abs(e)<1.25){const k=Math.max(0,1-e*e),up=171.6+1.25*k+.3*e,low=171.6-1.05*k+.2*e;
  if(Math.abs(e)<1){if(y<up-.35&&y>low){const ir=Math.hypot(u-4.9,y-172.1);if(ir<.55)return[96,62,168,.8];if(ir<1.45)return ir>1.05?[122,86,200,1]:[178,142,250,1];
     return put(y>up-1?[190,178,226]:[246,242,255],.95)}
   if(y<=up+.3&&y>=up-.4)return put([58,36,92],.1);
   if(y>up+.3&&y<up+1.5)return put(mix(c,[186,156,224],.6),.6);
   if(y>=up+1.5&&y<up+2)return put(mix(c,[128,102,172],.55),.45);
   if(y<=low&&y>low-.45)return put(mix(c,[118,88,160],.7),.4)}
  else if(e>0&&Math.abs(y-(171.6+.3*e+(e-1)*1.6))<.35)return put([58,36,92],.1)}        // the lashes run on
 // nose: a shadow along one side of the bridge, a light ridge, two nostrils
 if(y>166.5&&y<173.5&&x>.9&&x<1.8)return put(mix(c,[146,122,190],.55),.55);
 if(y>167&&y<174&&x<=0&&x>-.9)return put([230,216,246],.8);
 if(y>165.7&&y<166.6&&u>.4&&u<1.5)return put([122,94,162],.3);
 // full closed lips with a bow
 if(u<3.6){const s=u/3.6,line=162.9+.5*s*s-(u<.5?.15:0),upper=line+1.35*(1-s*s)-(u<.6?.35:0),lower=line-1.75*(1-s*s*s);
  if(Math.abs(y-line)<.26)return put([92,46,100],.2);
  if(y>line&&y<upper)return put(mix([146,82,146],[120,66,128],s),.45);
  if(y<line&&y>lower)return put(y<line-.5&&y>line-1.1&&u<1.6?[204,142,192]:[174,108,166],.55)}
 if(y>160.2&&y<161&&u<2.2)c=mix(c,[160,136,200],.45);                                 // shadow under the lip
 return[...sh(c,.995+n*.012),g]});

// ---- the rig. A slight curve: hips one way, shoulders the other, the head lowered and tipped.
const m=new Model('cosmos_lady',1024,1024,11),HEAD=.85,LIFT=10;
const B=(n,p,piv,rot)=>m.bone(n,p,piv,rot);
B('root',null,[0,0,0]);B('spire','root',[0,0,0]);B('shard1','spire',[0,58,0]);B('shard2','spire',[0,70,0]);B('float','root',[0,112,0]);
B('hips','float',[0,112,0],[0,0,3]);B('torso','hips',[0,114,0],[2,7,-6]);B('neck','torso',[0,151,0],[-4,0,2]);B('head','neck',[0,161,0],[-9,-5,7]);
B('face_r','head',[-10,172,-3]);B('face_l','head',[10,172,-3]);B('crown','head',[0,185,0]);B('city_fine','crown',[0,186,0]);
const ORBIT=[['ring1',[0,76,84],[68,0,10],66,18,1],['ring2',[0,150,46],[14,0,-18],72,18,-1],['ring3',[0,166,70],[62,0,-27],58,16,1]];
for(const[n,p,rot]of ORBIT){B(n+'_tilt','float',p,rot);B(n,n+'_tilt',p)}
const ARM={r:{S:[-15,146,0],E:[-33,121,1],H:[-49,129,-13]},l:{S:[15,146,0],E:[30,117,0],H:[47,112,-15]}};
for(const[s,n]of[[-1,'r'],[1,'l']]){const{S,E,H}=ARM[n];B('arm_'+n,'torso',S);B('forearm_'+n,'arm_'+n,E);B('hand_'+n,'forearm_'+n,H);B('fingers_'+n+'_fine','hand_'+n,H);
 B('bolt_'+n,'hand_'+n,H);B('drape_'+n,'arm_'+n,E)}
const C=(b,p,sz,mat,o)=>at(m,b,p,sz,mat,o);
const S=(b,a,z,t,mat,name=b,dz)=>strut(m,b,a,z,t,mat,name,dz);
const hang=(b,[x,y,z],w,len,mat,rot=[0,0,0],name=b)=>m.cube(b,[x-w/2,y-len,z],[w,len,0],mat,{name,pivot:[x,y,z],rot});

// ---- the spire: thin and pointed, broken at the top, its pieces hanging in the air
const stone=masonry(.34);
C('spire',[0,4,0],[24,8,24],stone);C('spire',[0,15,0],[16,14,16],stone);C('spire',[0,29,0],[10,14,10],masonry(.5));C('spire',[0,42,0],[6,12,6],masonry(.6));C('spire',[0,51,0],[4,6,4],stone);
for(const[y,w]of[[9,20],[22,13],[36,8]])C('spire',[0,y,0],[w,2,w],night({plate:4,base:VIOLET,stars:0}),{rot:[0,45,0]});
for(const x of[-1,1])for(const z of[-1,1]){const y1=18+(x>0?6:0)+(z>0?4:0);C('spire',[x*11,y1/2,z*11],[4,y1,4],stone);S('spire',[x*11,y1,z*11],[x*10,y1+11,z*10],2,night({plate:4}))}
for(const[b,x,y,z,w,h,r]of[['shard1',-3,57,1,5,6,[14,20,-18]],['shard1',7,59,-4,3,5,[-20,40,30]],['shard1',-10,51,-5,3,3,[30,10,45]],['shard1',11,47,5,4,4,[20,50,20]],['shard1',-13,42,6,3,4,[40,0,25]],['shard2',1,66,0,3,8,[-8,35,12]],['shard2',-6,71,-2,2,3,[25,15,-35]],['shard2',6,74,3,2,4,[10,60,40]]])C(b,[x,y,z],[w,h,w],stone,{rot:r});

// ---- the body under the gown: sloping shoulders, a fitted bodice, a waist
for(const[b,y0,h,w,d]of[['hips',92,8,18,10],['hips',100,7,15,9],['hips',107,7,11,8],['torso',113,7,13,8],['torso',120,7,16,9],['torso',127,7,20,10],['torso',134,8,23,11],['torso',142,5,26,10]])C(b,[0,y0+h/2,0],[w,h,d],skin);
for(const s of[-1,1]){S('torso',[s*3,152,0],[s*15,147,0],6,sleeve,'shoulder',8);C('torso',[s*13,144,0],[7,7,9],sleeve,{rot:[0,0,45]})}
// a slender round neck, and a high collar that stands behind it
for(const r of[0,45])C('neck',[0,155.5,-1],[6,11,6],flesh,{rot:[0,r,0]});
const velvet=night({plate:4,base:[34,24,66],stars:.5});
C('torso',[0,149.5,-.5],[10,5,10],velvet);C('torso',[0,152,-5.5],[10,1,1],gold(.4));
for(const s of[-1,1]){C('torso',[s*6,155,2],[1,9,7],velvet,{rot:[0,s*-12,s*-16]});S('torso',[s*5.5,152,-4],[s*9,161,4],1,gold(.4),'collar');S('torso',[s*9,161,4],[s*1,163,8],1,gold(.4),'collar')}
C('torso',[0,157,5],[11,10,1],velvet,{rot:[-10,0,0]});
// thin gold: a line down the bodice and a girdle
for(const s of[-1,1]){S('torso',[s*11,147,-5.6],[s*5,127,-5.6],1,gold(.35),'filigree');S('torso',[s*5,127,-5.6],[0,112,-4.8],1,gold(.35),'filigree');
 S('hips',[s*7,111,-4.6],[0,105,-6],1,gold(.35),'girdle')}
C('torso',[0,137,-6.4],[3,3,1],star,{rot:[0,0,45]});C('hips',[0,104,-6],[2,3,1],star,{rot:[0,0,45]});

// ---- head: forehead, brow, cheeks, nose, lips and chin, in two parts along the crack
const F=(b,x0,x1,y0,y1,z0,o={})=>{m.cube(b,[x0,y0,z0],[x1-x0,y1-y0,-3-z0],faceSkin,{name:'face',...o});m.bones.find(q=>q.name==b).cubes.at(-1).px=2};
for(const[y0,y1,w,z]of[[158,159,6,-8],[159,160,8,-8],[160,161,10,-8.5],[161,162,12,-8.5],[162,163,13,-9],[163,164.5,14,-9],[164.5,166,15,-9],[166,167.5,16,-9],[167.5,169,18,-9],[169,174.5,19,-9],[174.5,178,19,-9.5],[178,180,18,-9],[180,182,17,-9],[182,183.5,16,-8.5],[183.5,185,14,-8],[185,186.5,12,-7]]){F('face_r',-w/2,Math.min(w/2,CRACK),y0,y1,z);if(w/2>CRACK)F('face_l',CRACK,w/2,y0,y1,z)}
const bit=(b,from,size,o={})=>{m.cube(b,from,size,faceSkin,{name:'face',...o});m.bones.find(q=>q.name==b).cubes.at(-1).px=2};
bit('face_r',[-1,166,-10],[2,9.5,3],{pivot:[0,175.5,-9.5],rot:[11,0,0]});bit('face_r',[-1.5,166,-11.5],[3,2,2.5]);
bit('face_r',[-2.5,162.5,-9.5],[5,2,1]);bit('face_r',[-2,161,-9.5],[4,1.5,1]);bit('face_r',[-2,158,-8.5],[4,2.5,1]);
C('head',[0,172,-3.5],[9,20,1],star,{name:'heart'});
// behind jaw and cheek, so that the profile has no gap
bit('head',[-6.5,161,-3],[13,5,4]);bit('head',[-8,166,-3],[16,10,4]);
// the skull behind, silver: the root of the hair
const cap=hair(0,.12,3),solid=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const lane=(x+Math.floor(Math.sin(y*.25+s)*1.5)+400)%4;return[...sh(ramp(HAIR,.05+y/h*.25),[1.06,1,.91,.96][lane]),.45]}};
C('head',[0,187,0],[17,3,12],solid);C('head',[0,177,3],[21,18,12],solid);C('head',[0,165,5],[17,8,9],solid);
for(const s of[-1,1])C('head',[s*10,177,4],[2,14,8],solid);

// ---- hair: strands that fall, then drift apart as under water
let strandNo=0;
function strand(pts,w,twist,{bone='head',n=4,key}={}){const P=spline(pts,n),k=++strandNo,b1='hair'+k,b2='hair'+k+'_tip',mid=Math.ceil(n/2);B(b1,bone,P[0]);B(b2,b1,P[mid]);
 for(let i=0;i<n;i++)ribbon(i<mid?b1:b2,P[i],P[i+1],across(sub(P[i+1],P[i]),twist+i*9),w[i]??w.at(-1),hair(i/n,(i+1)/n,k*1.7),'hair')}
/** A point on the shrunken skull, under the rim of the crown. */
const hs=(x,y,z)=>[x*HEAD,161+(y-161)*HEAD,z*HEAD];
for(const s of[-1,1]){const d=s<0?0:1;
 // beside the face and over the shoulders
 strand([hs(s*7,184,0),hs(s*11,173,1),[s*11,156,-1],[s*16,136,-9],[s*14,112,-11]],[4,5,5,4],s*25);
 strand([hs(s*7,184,4),hs(s*11,172,6),[s*19,150,4],[s*27,130,2],[s*25+d*3,104,-2]],[6,8,7,6],s*-25);
 // out to the sides
 strand([hs(s*6,184,7),hs(s*11,173,9),[s*22,155-d*4,8],[s*39,142,4],[s*53,143-d*10,0]],[7,10,10,8],s*20);
 strand([hs(s*5,184,9),hs(s*10,170,12),[s*19,142,11],[s*34,116+d*6,8],[s*52,104+d*8,4],[s*62,108,0]],[7,10,11,9,7],s*-15,{n:5});
 // and behind, in depth
 strand([hs(s*4,184,10),hs(s*9,168,16),[s*12,138,20],[s*20,112,26],[s*24,86+d*10,38],[s*34,78,48]],[9,12,13,11,8],s*62,{n:5});
 strand([hs(s*6,182,8),hs(s*11,170,18),[s*19,154,34],[s*30,146,48],[s*36,152-d*12,62]],[8,10,9,7],s*80);
}
strand([hs(0,184,10),[-2,164,15],[1,136,20],[-4,108,24],[2,84,32],[-6,68,42]],[13,19,18,14,10],0,{n:5});

// ---- the hair on her head: full over the skull, parted where the crack runs, swept over the temples
const lock=hair(.2,.42,5),side=hair(.24,.5,9),dome=(f,w,h,r,c)=>{const q=solid(f,w,h,r,c);return(x,y)=>{const[R,G,B,g]=q(x,y);return[R*.86,G*.82,B*.93,g]}};
C('head',[0,183,2.5],[23,7,14],dome);C('head',[0,183,2.5],[19,7,18],dome);C('head',[0,187.5,2],[21,3,12],dome);C('head',[0,187.5,2],[17,3,16],dome);C('head',[0,189.5,2],[17,2,11],dome);C('head',[0,190.5,2],[12,2,8],dome);
C('head',[0,176,8],[19,22,7],dome);
for(const s of[-1,1]){const f=s<0?'face_r':'face_l',c=CRACK;
 C('head',[s*10.8,174,1.5],[3,19,12],dome);C(f,[s*10.6,178,-6],[2,11,5],side);
 // rows from the parting to the temple, each a little lower and further out
 S(f,[c+s*.6,189.5,-7],[s*7.5,186.5,-8.5],4,lock,'lock',4);S(f,[c+s*.6,187,-9],[s*8.5,182.5,-9.8],4,lock,'lock',3);
 S(f,[c+s*1.2,185.5,-10],[s*9.5,179,-10],3,lock,'lock',2);
 S(f,[s*8.5,184,-9.3],[s*11.2,174,-9],4,lock,'lock',3);S(f,[s*11,176,-9],[s*11.6,163,-7.5],3,side,'lock',3);
 S(f,[s*11.8,180,-5],[s*12.2,162,-4],4,side,'lock',3);
}
for(const s of[-1,1]){
 // two long locks in front of the shoulders, and a loose one
 strand([hs(s*11.3,167,-8),hs(s*12.2,156,-8),[s*12,141,-10],[s*10,124,-11],[s*12,106,-13]],[4,5,5,4,3],s*8,{n:5});
 strand([hs(s*11.8,176,-6),hs(s*14,162,-6),[s*17,147,-6],[s*18,130,-9]],[4,5,5,3],s*30);
}

// ---- crown: a city that stands in her hair, set back so that the hair shows in front of it and around it
const wall=masonry(.7),roof=night({plate:4,base:[60,42,112]}),UP=3.5,BACK=3;
C('crown',[0,186.5+UP,-5+BACK],[13,2,2],wall);for(const s of[-1,1])C('crown',[s*9,185.8+UP,0+BACK],[7,2,4],wall,{rot:[0,0,s*-14]});
C('crown',[0,187+UP,0+BACK],[13,2,8],night({plate:3,base:VIOLET}));
// a thin gold band lies in the hair and holds the star over the parting
for(const s of[-1,1]){S('crown',[0,187.5,-11.6],[s*9,189,-9.5],1,gold(.4),'band');S('crown',[s*9,189,-9.5],[s*11.5,189.5,0],1,gold(.4),'band')}
C('crown',[0,187.5,-12],[3,3,1],star,{rot:[0,0,45]});
function tower(b,x,z,h,w,rot=0){const y=189+UP-Math.abs(x)*.22;z+=BACK;const lean=x*-1.6;h=Math.round(h*.8);
 const top=(d)=>[x+Math.sin(-lean*Math.PI/180)*d,y+Math.cos(lean*Math.PI/180)*d,z],t=Math.max(1,w-2),k=Math.max(1,Math.round(h*.4));
 S(b,top(-1),top(h),w,wall,'tower');S(b,top(h),top(h+k),t,roof,'tower');S(b,top(h+k),top(h+k+Math.round(h*.5)),1,gold(.4))}
tower('crown',0,0,13,4);tower('crown',-4.5,.5,9,3);tower('crown',4.5,.5,10,3);tower('crown',-8.5,1.5,6,3);tower('crown',8.5,1.5,7,3);
for(const[x,z,h,w]of[[-2.4,-2.5,6,2],[2.4,-2.5,5,2],[-6.6,-1,5,2],[6.6,-1,4,2],[-10.5,2,3,2],[10.5,2,4,2],[-2.5,3.5,8,2],[2.5,3.5,9,2],[0,-4,3,2]])tower('city_fine',x,z,h,w);

// ---- orbits: wide of her face and body
ORBIT.forEach(([n,[cx,cy,cz],,r,seg],k)=>{const P=a=>[cx+Math.cos(a)*r,cy+Math.sin(a)*r,cz];for(let i=0;i<seg;i++)S(n,P(i/seg*2*Math.PI),P((i+1)/seg*2*Math.PI),1,gold(.6),'orbit');
 for(const[j,a]of[[0,35],[1,160],[2,275]]){const size=[3,5,2][(j+k)%3];C(n,P(a*Math.PI/180),[size,size,size],(j+k)%2?star:night({plate:3,base:VIOLET,stars:8}),{rot:[20,30,a],name:'world'})}});

// ---- arms: shoulder, elbow, forearm, wrist; slim hands with five fingers
for(const[s,n]of[[-1,'r'],[1,'l']]){const{S:Sh,E,H}=ARM[n],lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
 S('arm_'+n,Sh,lerp(Sh,E,.55),7,sleeve,'upper',7);S('arm_'+n,lerp(Sh,E,.5),E,6,sleeve,'upper',6);
 S('forearm_'+n,E,lerp(E,H,.5),5,flesh,'fore',5);S('forearm_'+n,lerp(E,H,.45),H,4,flesh,'fore',4);
 S('arm_'+n,lerp(Sh,E,.9),lerp(E,H,.1),7,night({plate:3,base:[40,28,78],stars:0}),'cuff',7);
 S('forearm_'+n,lerp(E,H,.84),lerp(E,H,.9),5,gold(.4),'bracelet',5);
 // the hand, in its own frame: f along the fingers, t toward the thumb, p out of the palm
 const f=unit(n=='r'?[-.45,.8,-.4]:[.75,.06,-.66]),p=n=='r'?unit(cross(f,[0,0,1])):[0,1,0],
  P=unit(sub(p,mul(f,p[0]*f[0]+p[1]*f[1]+p[2]*f[2]))),t=unit(n=='r'?cross(P,f):cross(P,f));
 const at3=(a,b,c=0)=>H.map((v,i)=>v+f[i]*a+t[i]*b+P[i]*c);
 S('hand_'+n,at3(0,0),at3(4,0),4,flesh,'palm',3);for(const b of[-1.5,1.5])S('hand_'+n,at3(2,b*.6),at3(7,b),3,flesh,'palm',2);
 for(let i=0;i<4;i++){const b=2.55-i*1.7,L=[9,10,9.5,7.5][i],curl=n=='r'?[.6,1.8,3,3.8][i]:[1,1.8,2.6,3.4][i];
  const a=at3(7,b),mid=at3(7+L*.55,b*1.18,curl*.35),end=at3(7+L*(.98-i*.02),b*1.28,curl);
  S('fingers_'+n+'_fine',a,mid,2,flesh,'finger',2);S('fingers_'+n+'_fine',mid,end,1,flesh,'finger',1)}
 const ta=at3(2,2.5),tb=at3(6,6,1.5),tc=at3(10,n=='r'?5:6.5,3.5);S('fingers_'+n+'_fine',ta,tb,2,flesh,'thumb',2);S('fingers_'+n+'_fine',tb,tc,1,flesh,'thumb',2);
 ARM[n].tip=at3(14,1.5,3);ARM[n].palm=at3(7,0,9);
 // an open sleeve of the same sheer cloth falls from the elbow
 const D=spline([E,[s*36,98,4],[s*41,76,10],[s*50,58,12]],2);for(let i=0;i<2;i++)ribbon('drape_'+n,D[i],D[i+1],across(sub(D[i+1],D[i]),s*20),14+i*3,gown(.2+i*.4,.6+i*.4,31+i+s,8+i*6,14+i*3),'drape');

}
// lightning: a long thread from between her right fingers to the ground, a small storm over her left palm
const chain=(b,pts,t)=>{for(let i=1;i<pts.length;i++)S(b,pts[i-1],pts[i],Array.isArray(t)?t[Math.min(i-1,t.length-1)]:t,bolt,b)};
{const a=ARM.r.tip,[x,y,z]=a;chain('bolt_r',[a,[x-4,y-14,z+1],[x+1,y-23,z],[x-7,y-46,z+2],[x-2,y-54,z],[x-11,y-80,z+2],[x-6,y-88,z+1],[x-13,y-112,z+3],[x-9,y-118,z+2],[x-15,-9,z+4]],[2,2,2,2,2,1,1,1,1]);
 chain('bolt_r',[[x-7,y-46,z+2],[x-14,y-54,z+2],[x-13,y-63,z]],1);chain('bolt_r',[[x-11,y-80,z+2],[x-3,y-90,z+1],[x-4,y-100,z+2]],1);C('bolt_r',a,[3,3,3],star,{rot:[45,45,0]})}
{const a=ARM.l.palm;C('bolt_l',a,[4,4,4],star,{rot:[45,45,0]});const o=(x,y,z)=>[a[0]+x,a[1]+y,a[2]+z];
 for(const br of[[a,o(-4,4,1),o(-3,11,-2),o(-8,15,0)],[a,o(5,4,-2),o(4,11,2),o(10,16,0)],[a,o(1,8,-4),o(-1,14,0),o(2,22,-2)],[a,o(5,-3,-3),o(8,-1,-1)]])chain('bolt_l',br,1)}

// ---- the gown: ten long folds round her in three curves, and a dark lining
function skirt(a,prof,width,seed,opt,sq=.8){const A=a*Math.PI/180,pt=([r,y])=>[-Math.sin(A)*r,y,-Math.cos(A)*r*(Math.cos(A)<0?sq+.4:sq)],u=unit([-Math.cos(A),0,Math.sin(A)*sq]),n=prof.length-1,name='gown'+seed,mid=Math.floor(n/2);
 B(name,'hips',pt(prof[0]));B(name+'_hem',name,pt(prof[mid]));
 for(let i=0;i<n;i++){const w0=width(prof[i][0]),w1=width(prof[i+1][0]);ribbon(i<mid?name:name+'_hem',pt(prof[i]),pt(prof[i+1]),u,Math.ceil(Math.max(w0,w1)),gown(i/n,(i+1)/n,seed,w0,w1,opt),'gown')}}
for(const[i,a]of[30,62,96,130,163,197,230,264,298,330].entries()){const back=Math.max(0,-Math.cos(a*Math.PI/180)),j=(i%3)*2;
 skirt(a,[[7,112],[11,88],[15+back*3,56],[23+back*8+(i%2)*2,22+j],[36+back*18+(i%2)*4,-10+(i%2)*3]],r=>r*.72+1,i+1)}
for(const[i,a]of[0,72,144,216,288].entries())skirt(a,a?[[6,108],[9,84],[12,58],[15,34]]:[[6,108],[9,94],[11,84],[12,76]],r=>r*1.2,20+i,{lining:1,sheer:0},.75);

// ---- idle: she hovers, the orbits turn, the hair drifts, and once she notices you. 'open' is for a late phase
const L=16,wave=(a,cycles=1,ph=0,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(L*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
const turn=d=>[[0,[0,0,0]],[L,[0,0,d]]];
const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
const keys={float:{p:wave([0,3,0],2)},torso:{r:wave([1,0,0],2,.1)},ring1:{r:turn(360)},ring2:{r:turn(-360)},ring3:{r:turn(360)},
 head:{r:notice([0,0,0],[-6,5,-4])},neck:{r:notice([0,0,0],[-3,3,0])},shard1:{p:wave([0,2,0],2,.3),r:wave([0,8,0],1)},shard2:{p:wave([0,3,0],2,.7),r:wave([0,-12,0],1)},
 bolt_r:{s:[...Array(65)].map((_,i)=>[i/4,i%2?.98+h2(i,1)*.05:1])},bolt_l:{s:[...Array(65)].map((_,i)=>[i/4,.88+h2(i,2)*.24])}};
for(const[s,n]of[[-1,'r'],[1,'l']]){const ph=s<0?0:.3;Object.assign(keys,{['arm_'+n]:{r:wave([1.2,0,s*2],1,ph)},['forearm_'+n]:{r:wave([2,0,0],1,ph+.15)},['hand_'+n]:{r:wave([3,s*3,0],2,ph)},['fingers_'+n+'_fine']:{r:wave([3,0,0],2,ph+.2)},['drape_'+n]:{r:wave([3,0,s*3],1,ph+.4)}})}
for(const b of m.bones){const k=b.name.match(/^(hair|gown)(\d+)(_tip|_hem)?$/);if(!k)continue;const h=k[1]=='hair',tip=!!k[3],ph=+k[2]*.13-(tip?.2:0);
 keys[b.name]={r:wave(h?[tip?3:1.5,0,tip?5:2]:[tip?1:.4,0,tip?.8:.3],h?1:2,ph)}}
const half=(s)=>({r:[[0,[0,0,0]],[1,[0,0,0]],[3,[0,s*34,0]]],p:[[0,[0,0,0]],[1,[s*.8,0,0]],[3,[s*3.5,0,0]]]});
m.anims={idle:{length:L,loop:'loop',keys},open:{length:3,loop:'hold',keys:{face_r:half(-1),face_l:half(1)}}};

for(const b of m.bones)for(const c of b.cubes)if(c.size.some(v=>Math.abs(v*(c.px||1)-Math.round(v*(c.px||1)))>1e-6))throw Error('broken size '+b.name+' '+c.size);
m.pack();
{const hs=p=>[p[0]*HEAD,161+(p[1]-161)*HEAD,p[2]*HEAD],up=p=>[p[0],p[1]+LIFT,p[2]];
 for(const b of m.bones){if(['head','face_r','face_l','crown','city_fine'].includes(b.name)){b.pivot=hs(b.pivot);for(const c of b.cubes){c.from=hs(c.from);c.pivot=hs(c.pivot);c.size=c.size.map(v=>v*HEAD);c.px=(c.px||1)/HEAD}}
  if(!/^(root|spire|shard)/.test(b.name)){b.pivot=up(b.pivot);for(const c of b.cubes){c.from=up(c.from);c.pivot=up(c.pivot)}}}}
export default m;

const dir=new URL('../drafts/new_bosses/cosmos_lady/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
fs.writeFileSync(dir+'cosmos_lady.bbmodel',JSON.stringify(m.bbmodel()));fs.writeFileSync(dir+'cosmos_lady.geo.json',JSON.stringify(m.geo()));fs.writeFileSync(dir+'cosmos_lady.animation.json',JSON.stringify(m.gecko()));
fs.writeFileSync(dir+'cosmos_lady.png',png(m.tw,m.th,m.tex));fs.writeFileSync(dir+'cosmos_lady_glowmask.png',png(m.tw,m.th,m.glow));
console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
