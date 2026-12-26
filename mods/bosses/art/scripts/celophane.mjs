// Celophane, She Who Outlived the Stars. To write her geometry, textures and animations:
// node celophane.mjs
// A serene woman, long silver hair that drifts as under water and turns into sky, a fitted night bodice with a high
// collar, a long see-through gown, open arms. She hovers over a broken spire inside three orbits, with a city for a
// crown. Authored in concept units, written at 40 blocks to the crown. Facing -Z. "r" is her right hand side (+X is
// her left). Bones ending in _fine are hidden beyond 48 blocks, in _thin beyond 96.
import fs from'node:fs';
import{Cel,SIZE,FACES,png,sh,mix,h2,add,sub,mul,dot,unit,cross,lerp,ease,euler,angles,mm,T,mv,frame,turn}from'./celophane_lib.mjs';
import{pointing}from'./celophane_lightning.mjs';
import{doomParts}from'./celophane_doom.mjs';

// ---- painters: (face, width, height in units, random, box as authored) => (x, y in units) => [r, g, b, glow]
const FL=Math.floor,out=(c,f,g=0)=>[...sh(c,f=='down'?.6:f=='up'?1.1:1),g];
const seedOf=c=>Math.abs(c.from[0]*13.7+c.from[1]*3.1+c.from[2]*7.9+c.size[0])%97;
const DEEP=[34,22,62],VIOLET=[74,48,128],LILAC=[142,108,214],COLD=[222,234,255],GOLD=[190,148,66],RIM=[104,112,190];
/** The place inside a unit cell that a star fills. */
const dotAt=(x,y)=>Math.abs(x%1-.5)+Math.abs(y%1-.5)<.72;
/** Paints by the place of each texel in the model, so that several boxes read as one smooth surface. */
const world=fn=>(f,W,H,r,c)=>{const q=FACES[f].c;return(x,y)=>{const a=x/W,b=y/H,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,x,y,W,H)}};
/** Night armor: overlapping plates with a lit upper edge and a dark seam, a ridge, and stars held inside. */
const night=({plate=9,base=[21,16,38],stars=1}={})=>(f,W,H,r,c)=>{const s=seedOf(c)+f.length;return(x,y)=>{
 const u=Math.abs(x-W/2),v=y+u*.6,p=((v%plate)+plate)%plate;let k=1.08-p/plate*.2,col=base;
 if(p<.67){col=mix(base,RIM,.4);k=1}else if(p>plate-.67)k=.79;
 if(W>7&&Math.abs(u-W*.3)<.35&&p>1)k*=1.25;if(W>4&&u<.7&&p>1)k*=.8;
 if(x<.67||y<.67){k*=1.1;if(W>3&&p>=.67)col=mix(col,RIM,.45)}if(x>W-.67||y>H-.67)k*=.8;
 const n=h2(FL(x)+s*3,FL(y)+s);if(stars&&n>1-.006*stars&&p>1&&p<plate-1&&dotAt(x,y))return[...COLD,1];if(stars&&n<.012&&p>1&&dotAt(x,y))return[...LILAC,.7];
 return out(sh(col,k*(.98+h2(FL(x*2),FL(y*2))*.04)),f,p<.67&&W>3?.22:0)}};
/** Her night skin: one dark surface, stars, a slow band of nebula, a faint light along the edges. */
const skin=world((x,y,z,f,i,j,W)=>{const X=FL(x),Y=FL(y),n=h2(X+FL(z)*7,Y);
 if(n>.982&&dotAt(i,j))return[...COLD,1];
 const d1=y-(127+x*1.5+Math.sin(x*.35)*4),d2=y-(150-x*.9),band=Math.exp(-d1*d1/60)+.6*Math.exp(-d2*d2/24);
 let c=mix([46,36,94],[108,72,170],band*.85);c=mix(c,[60,104,170],Math.max(0,band-.6)*.8);
 if((f=='north'||f=='south')&&W>3&&(i<.5||i>W-.5))return[...mix(c,[170,152,240],.75),.85];
 return out(sh(c,.97+h2(FL(x*2),FL(y*2))*.06),f,band>.7?.55:.2)});
/** Her own skin, on forearms and hands: moonlight, soft across the width, so that a limb reads as round. It glows,
 *  so the shading of its sides is painted in. */
const flesh=(f,W,H)=>(x,y)=>{const u=x/W;let k=1.04-.3*u*u+(u<.3?.05:0);k*=f=='down'?.72:f=='up'?1.05:f=='north'?1:f=='south'?.93:.86;
 if(y<.34)k*=.9;return[...sh([192,172,228],k),.5]};
/** The last joint of a finger: a nail on the back of the hand. */
const nail=(f,W,H,r,c)=>{const q=flesh(f,W,H,r,c);return(x,y)=>f=='south'&&y>H*.3&&y<H-.2&&x>W*.18&&x<W*.82?[...(y>H-.8?[238,232,255]:[214,190,240]),.6]:q(x,y)};
const sleeve=(f,W,H,r,c)=>{const s=seedOf(c);return(x,y)=>{const u=x/W,n=h2(FL(x)+s,FL(y)+s*3);if(n>.985&&dotAt(x,y))return[...COLD,1];if(x<.67&&W>2)return[150,132,222,.8];
 const fold=Math.sin(y*1.3+u*4+s)>.9?.88:1;return[...sh([56,42,108],(1.1-.45*u*u+h2(FL(x*2),FL(y*2))*.04)*fold),.15]}};

// ---- curves and ribbons
/** Points along a smooth curve through the control points. */
const spline=(P,n)=>[...Array(n+1)].map((_,k)=>{const t=k/n*(P.length-1),i=Math.min(P.length-2,Math.floor(t)),u=t-i,[a,b,c,d]=[P[Math.max(0,i-1)],P[i],P[i+1],P[Math.min(P.length-1,i+2)]];
 return b.map((_,j)=>.5*(2*b[j]+(c[j]-a[j])*u+(2*a[j]-5*b[j]+4*c[j]-d[j])*u*u+(3*b[j]-a[j]-3*c[j]+d[j])*u*u*u))});
/** A flat sheet from a to b, its width along u. Blockbench's Euler order is Z, Y, X. */
function ribbon(bone,a,b,u,w,mat,name=bone){const d=unit(sub(b,a)),l=Math.hypot(...sub(b,a));let X=unit(sub(u,mul(d,dot(u,d))));const Y=mul(d,-1),Z=cross(X,Y),deg=180/Math.PI;
 const rot=[Math.atan2(Y[2],Z[2])*deg,Math.asin(-X[2])*deg,Math.atan2(X[1],X[0])*deg],len=l+.7;
 m.box(bone,[a[0]-w/2,a[1]-len,a[2]],[w,len,0],mat,{name,pivot:a,rot,d:1.5})}
const across=(d,twist)=>{d=unit(d);let a=unit(cross(d,[0,0,1]));if(a[0]<0)a=mul(a,-1);const b=unit(cross(d,a)),t=twist*Math.PI/180;return add(mul(a,Math.cos(t)),mul(b,Math.sin(t)))};

// ---- hair: silver at the head, lilac, violet, and at the ends a strip of starry sky
const HAIR=[[0,[232,224,250]],[.25,[196,178,238]],[.5,[138,112,200]],[.72,[70,48,132]],[1,[26,18,58]]];
const ramp=(S,t)=>{let i=S.findIndex(q=>q[0]>=t);i=i<1?(i<0?S.length-1:1):i;const[a,p]=S[i-1],[b,q]=S[i];return mix(p,q,(t-a)/(b-a))};
const hair=(s0,s1,seed)=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>[0,0,0,-1];return(x0,y)=>{const x=f=='south'?W-x0:x0,t=s0+(s1-s0)*y/H,
 half=W/2*(t<.6?1-t*.15:Math.max(.15,.91-(t-.6)*1.8)),wave=Math.sin((t*9)+seed)*1.1,d=x-W/2-wave*(t>.15);
 if(Math.abs(d)>half)return[0,0,0,-1];const at=x+wave*1.5+seed,lane=((FL(at)%4)+4)%4,n=h2(FL(x+seed*7),FL(y+s0*50));
 if(lane==3&&t>.3&&h2(FL((x+seed)/4),FL(seed))<t)return[0,0,0,-1];
 if(t>.62&&h2(FL(x*1.5)+seed*3,FL(y*1.5))<(t-.62)*.9)return[0,0,0,-1];
 if(n>(t>.6?.95:.995)&&dotAt(x,y))return[...COLD,1];
 // single hairs inside each lock
 const k=[1.07,1,.91,.96][lane]*(.96+h2(FL(at*1.5),FL(seed*9))*.08);return[...sh(ramp(HAIR,t),k),t<.3?.55:t<.55?.35:.18]}};
// ---- the gown: near black at the waist, violet, a pale see-through hem that comes apart
const GOWN=[[0,[20,13,42]],[.4,[46,30,92]],[.7,[82,56,146]],[1,[160,140,216]]];
const gown=(s0,s1,seed,w0,w1,{sheer=1,lining=0}={})=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>[0,0,0,-1];return(x0,y)=>{const x=f=='south'?W-x0:x0,v=y/H,t=s0+(s1-s0)*v,
 half=(w0+(w1-w0)*v)/2,d=x-W/2,Y=y+s0*170,n=h2(FL(x+seed*11),FL(Y));
 if(Math.abs(d)>half)return[0,0,0,-1];
 const gone=t>.7&&n<(t-.7)*3.2||sheer&&t>.52&&FL(x)%3==0&&h2(FL(x/3)+seed,FL(Y/9))<(t-.45)*1.3;
 if(t>.66&&h2(FL(x*1.5)*3+seed,FL(Y*1.5)*7)>(lining?.992:.975))return[...(n>.5?COLD:[188,174,238]),1];
 if(gone)return[0,0,0,-1];if(n>.996&&dotAt(x,y))return[...COLD,1];
 const fold=Math.sin((d/half)*7+seed+Math.sin(t*5+seed)),col=ramp(GOWN,lining?t*.55:t),thread=.97+h2(FL(x*1.5),seed)*.06;
 if(fold>.86&&t>.2)return[...mix(col,LILAC,.45),.45];// the hem takes up its light thread by thread, without an edge
 return[...sh(col,(1+fold*.2)*thread),h2(FL(x*1.5)+seed,FL(Y/2))<(t-.55)*2.4?.4:.08]}};
const gold=(glow=0)=>(f,W,H,r,c)=>{const s=seedOf(c);return(x,y)=>{const a=H>=W?y:x,b=H>=W?x:y;if(h2(FL(a)+s,FL(b))>.9&&dotAt(x,y))return[255,232,170,Math.max(.7,glow)];
 return out(sh(GOLD,a%4<.6?.78:a%4>1.6&&a%4<2.6?1.14:1),f,glow)}};
/** Lightning held still: a white heart and a violet skin. */
/** The crown's city: courses of black stone, pilasters, tall lit windows. */
const city=(lit=.7)=>(f,W,H,r,c)=>{const s=seedOf(c)+f.length*3;return(x,y)=>{
 const row=FL(y/3),bx=(x+row%2*2)%4,col=x%6,win=FL(x/6)+FL(y/9)*31;
 if(W>3&&f!='up'&&f!='down'&&col>=2&&col<3.6&&y%9>=2&&y%9<=6&&x<W-.8&&y<H-1){if(h2(win,s)<lit*.8)return[...(y%9<3.4?[255,230,160]:[214,160,70]),1];return[6,4,14,0]}
 let k=y%3<.4?1.3:y%3>2.6?.72:1;if(bx<.4)k*=.76;if(col<.5)k*=1.3;if(y<.7)k*=1.35;if(x<.4||x>W-.4)k*=1.3;k*=.92+h2(FL((x+row%2*2)/4),row+s)*.2;
 return out(sh([34,28,60],1+(k-1)*.6),f)}};
/** The spire's stone: blocks in courses with mortar between them, a lit upper edge, chips and cracks. */
const ashlar=(tone=1)=>(f,W,H,r,c)=>{const s=FL(seedOf(c))+f.length*3;return(x,y)=>{
 if(f=='up'||f=='down'){const e=x<.7||y<.7||x>W-.7||y>H-.7;return out(sh([44,38,76],(e?1.3:.95+h2(FL(x/3),FL(y/3)+s)*.12)*tone),f)}
 const C=2.67,L=5.33,row=FL(y/C),xx=x+(row%2)*L/2+h2(row,s)*1.3,n=h2(FL(xx/L)+s,row),px=xx%L,py=y%C;
 let k=.9+n*.24;
 if(py<.34||px<.34)k=.55;else if(py<.7)k*=1.3;else if(py>C-.34)k*=.8;else if(px<.7)k*=1.14;
 if(n>.86&&px+py<1.7)k=.62;                                                   // a corner broken off
 if(n<.09&&Math.abs(px-L/2-(py-C/2)*.8+Math.sin(py*3)*.3)<.2)k=.55;         // a crack
 k*=.96+h2(FL(x*3),FL(y*3)+s)*.08;if(x<.34||x>W-.34)k*=1.25;
 return out(sh([38,32,66],k*tone),f)}};
const glass=(f,W,H,r,c)=>(x,y)=>{if(f!='north'&&f!='south'&&f!='east'&&f!='west')return[20,16,36,0];
 const top=Math.abs(x-W/2)>W/2*Math.min(1,.35+y/2);if(top)return[34,28,60,0];if(Math.abs(x-W/2)<.22||Math.abs(y%3-1.8)<.2)return[60,40,30,0];return[...(y<H*.4?[255,230,160]:[214,160,70]),1]};
const star=(f,W,H)=>(x,y)=>{const d=Math.abs(x-W/2)/(W/2)+Math.abs(y-H/2)/(H/2);return d<.5?[255,255,255,1]:d<1.1?[196,208,255,1]:h2(FL(x*1.5),FL(y*1.5))>.5?[...VIOLET,1]:[...LILAC,1]};

// ---- the face. Painted by place, so that the boxes of the profile read as one face. The irises are their own planes.
const SKIN=[222,208,242],CRACK=2;
/** The open part of an eye at u from the middle of the face: its upper and lower lid. */
const lids=u=>{const e=(u-5)/2.7,k=Math.max(0,1-e*e);return[e,171.6+1.25*k+.3*e,171.6-1.05*k+.2*e]};
const faceSkin=world((x,y,z,f)=>{const u=Math.abs(x),n=h2(Math.floor(x*2),Math.floor(y*2));
 const d=Math.hypot((x+3)/13,(y-176)/19);let c=mix(SKIN,[160,140,206],Math.max(0,(d-.35)*1.1)),g=.78;
 if(y<170&&y>164&&u>4.5)c=mix(c,[168,142,206],Math.min(1,(u-4.5)/4)*.55);          // under the cheekbone
 if(y<172&&y>168&&u>3&&u<8)c=mix(c,[226,196,236],.35);                              // the cheek itself
 if(f=='east'||f=='west'){const put=col=>[...col,.75];                                 // the profile: brow, eye, the corner of the mouth
  if(Math.abs(x)<3)return[...sh(c,.93),.72];
  if(z<-6.5&&Math.abs(y-176)<.45)return put([132,108,174]);
  if(z<-7.5&&y>171.8&&y<173)return put([64,42,100]);if(z<-8&&y>170.6&&y<=171.8)return put([170,134,244]);
  if(z<-8&&Math.abs(y-162.9)<.4)return put([112,62,118]);
  return[...sh(c,.9),.72]}
 if(f!='north')return[...sh(c,f=='down'?.84:.95),.65];
 const put=(col,gl=g)=>[...col,gl];
 // the crack: past the middle of the mouth, from hairline to chin
 const bw=(u-4.6)/3.4;if(Math.abs(bw)<1){const by=175.4+1.1*(1-bw*bw)-.3*Math.max(0,bw);if(Math.abs(y-by)<.42)return put(mix(c,[104,82,146],.8-.3*Math.abs(bw)),.45)}
 // eyes: heavy lids half down, lashes
 const[e,up,low]=lids(u);if(Math.abs(e)<1.25){
  if(Math.abs(e)<1){if(y<up-.35&&y>low)return put(y>up-1?[190,178,226]:[246,242,255],.95);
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
const crackSkin=world((x,y,z,f)=>{const wander=.5*Math.sin(y*.83)*Math.sin(y*.29+1);return f=='north'&&Math.abs(x-CRACK+.25-wander*.7)<.3?[112,80,154,.2]:[0,0,0,-1]});
/** An upper lid drawn down over the eye, its lashes on the lower edge. */
const lid=world((x,y,z,f)=>{if(f!='north')return[0,0,0,-1];const[e,up,low]=lids(Math.abs(x));if(Math.abs(e)>1.05||y<low-.4||y>up+1.6)return[0,0,0,-1];
 return y<low+.3?[58,36,92,.1]:[...mix(SKIN,[176,150,218],y>up?.5:.25),.7]});
const iris=world((x,y,z,f)=>{const u=Math.abs(x),[e,up,low]=lids(u),ir=Math.hypot(u-4.9,y-172.1);
 if(f!='north'||Math.abs(e)>=1||y>=up-.35||y<=low||ir>=1.45)return[0,0,0,-1];
 if(Math.hypot(u-4.6,y-172.5)<.3)return[240,234,255,1];
 return ir<.55?[96,62,168,.8]:ir>1.05?[122,86,200,1]:[178,142,250,1]});

// ---- the rig
export const m=new Cel('celophane',1024,1024,11);const HEAD=.85,LIFT=10;
const B=(n,p,piv,rot)=>m.bone(n,p,piv,rot);
const C=(b,[x,y,z],[w,h,d],mat,o)=>m.box(b,[x-w/2,y-h/2,z-d/2],[w,h,d],mat,o);
/** A bar from one point to another. */
function S(b,a,z,th,mat,name=b,dz,d){const v=sub(z,a),l=Math.hypot(...v),mid=lerp(a,z,.5),t=th,h=l+.7,tz=dz??t;
 C(b,mid,[t,h,tz],mat,{name,rot:[Math.asin(v[2]/l)*180/Math.PI,0,Math.atan2(-v[0],v[1])*180/Math.PI],d})}
B('root',null,[0,0,0]);B('even_glow','root',[0,0,0]); // tells the renderer to draw her light as painted, on every side
B('smooth_joins','root',[0,0,0]); // and to bend each clip into the next
B('spire','root',[0,0,0]);B('spire_fine','spire',[0,0,0]);B('shard1','spire',[0,58,0]);B('shard2','spire',[0,70,0]);B('float','root',[0,112,0]);
B('hips','float',[0,112,0],[0,0,3]);B('torso','hips',[0,114,0],[2,7,-6]);B('filigree_fine','torso',[0,114,0]);B('neck','torso',[0,151,0],[-4,0,2]);
// look: what the renderer turns toward the target she watches
B('look','neck',[0,161,0]);B('head','look',[0,161,0],[-9,-5,7]);
B('face_left','head',[-10,172,-3]);B('face_right','head',[10,172,-3]);B('eye_left','face_left',[-5,172,-9]);B('eye_right','face_right',[5,172,-9]);
// the nose rides on its half, and is drawn aside when the face opens; lids wait inside the head until her eyes close
B('nose','face_left',[0,170,-9]);B('lids','head',[0,173,-2.6]);B('crack_line','head',[CRACK,172,-9]);
// where the beam leaves her, behind the crack
B('muzzle','head',[CRACK,168,-10]);B('crown','head',[0,185,0]);B('city_fine','crown',[0,186,0]);B('band_thin','crown',[0,188,0]);
const ORBIT=[['ring1',[0,76,84],[68,0,10],66,26,1],['ring2',[0,150,46],[14,0,-18],72,30,-1],['ring3',[0,166,70],[62,0,-27],58,24,1]];
for(const[n,p,rot]of ORBIT){B(n+'_tilt','float',p,rot);B(n,n+'_tilt',p)}

// ---- the spire: thin and pointed, broken at the top, its pieces hanging in the air
const stone=ashlar(),trim=ashlar(1.25),dark=ashlar(.8);
for(const[y,h,w]of[[4,8,24],[15,14,16],[29,14,10],[42,12,6],[50,4,4]])C('spire',[0,y,0],[w,h,w],stone,{d:2});
// a cornice on every step
for(const[y,w]of[[8.6,25.4],[22.6,17.4],[36.6,11.4],[48.3,7.2]]){C('spire',[0,y,0],[w,1.4,w],trim);C('spire',[0,y-1.3,0],[w-1,1.2,w-1],dark)}
C('spire',[0,.8,0],[29,1.6,29],dark);
// a stump of the broken top
for(const[x,z,h]of[[-1,-1,5],[1,0,3],[0,1,6.5],[1.3,-1.3,2]])C('spire',[x,52+h/2,z],[1.7,h,1.7],stone);
const faces4=(fn)=>{for(let k=0;k<4;k++){const a=k*90,A=a*Math.PI/180;fn((x,y,z)=>[x*Math.cos(A)+z*Math.sin(A),y,-x*Math.sin(A)+z*Math.cos(A)],a,k)}};
faces4((at,a,k)=>{const o={rot:[0,a,0]};
 // a tall arched window on the two lower storeys, in a frame that stands out
 for(const[y,h,w,z]of[[13.5,7.5,3.2,-8],[29,7,2.2,-5]]){
  C('spire',at(0,y,z-.1),[w,h,.6],glass,{...o,d:3});
  for(const s of[-1,1])C('spire',at(s*(w/2+.6),y-.2,z-.3),[1.2,h,1],trim,o);
  C('spire',at(0,y+h/2+.5,z-.4),[w+3,1.2,1.4],trim,o);C('spire',at(0,y+h/2+1.6,z-.2),[w,1,1],trim,o);C('spire',at(0,y-h/2-.5,z-.6),[w+2.6,1,1.8],trim,o)}
 // a buttress at the middle of each side of the foot, with a sloped cap
 C('spire',at(-6,5,-13),[3,10,3],stone,o);C('spire',at(6,5,-13),[3,10,3],stone,o);
 for(const s of[-6,6]){C('spire_fine',at(s,10.6,-12.8),[3.4,1.2,3.4],trim,o);C('spire_fine',at(s,12,-12.4),[2,1.8,2],stone,{rot:[0,a+45,0]})}
 // corner piers, broken at different heights
 const y1=17+[0,6,10,4][k];C('spire',at(-11.5,y1/2,-11.5),[4,y1,4],stone,o);C('spire',at(-11.5,y1+1,-11.5),[4.8,1.2,4.8],trim,o);
 C('spire_fine',at(-11.5,y1+3,-11.5),[2.2,3,2.2],stone,{rot:[0,a+45,0]});if(k%2)S('spire',at(-11,y1-2,-11),at(-6,y1+8,-6),1.8,trim,'flyer');
 // merlons along the first cornice, some gone
 for(const[i,x]of[-9,-3,3,9].entries())if((i+k*3)%5)C('spire_fine',at(x,10.4,-12),[2.4,2.2,1.4],stone,o);
 // what has fallen lies at the foot
 for(const[x,z,w,h,d,r]of[[[-7,-18,5,3,4,20],[2,-20,3,2,3,-35],[9,-17,4,4,3,55]],[[-3,-19,6,3,3,-15],[8,-21,2,2,2,40]],[[-9,-17,3,4,4,65],[4,-18,4,2,5,10],[11,-22,2,3,2,-50]],[[0,-18,5,2,3,30],[-10,-21,3,2,2,-20]]][k])
  C('spire_fine',at(x,h/2*.8,z),[w,h,d],k%2?dark:stone,{rot:[0,a+r,(r%3)*6]})});
for(const[b,x,y,z,w,h,r]of[['shard1',-3,61,1,5,6,[14,20,-18]],['shard1',7,62,-4,3,5,[-20,40,30]],['shard1',-10,53,-5,3,3,[30,10,45]],['shard1',11,49,5,4,4,[20,50,20]],['shard1',-13,42,6,3,4,[40,0,25]],['shard2',1,69,0,3,8,[-8,35,12]],['shard2',-6,73,-2,2,3,[25,15,-35]],['shard2',6,76,3,2,4,[10,60,40]]]){
 C(b,[x,y,z],[w,h,w],stone,{rot:r});C(b,[x,y+h/2,z],[w+.8,1,w+.8],trim,{rot:r})}

// ---- the body under the gown: sloping shoulders, a fitted bodice, a waist
for(const[b,y0,h,w,d]of[['hips',92,8,18,10],['hips',100,7,15,9],['hips',107,7,11,8],['torso',113,7,13,8],['torso',120,7,16,9],['torso',127,7,20,10],['torso',134,8,23,11],['torso',142,5,26,10]])C(b,[0,y0+h/2,0],[w,h,d],skin);
for(const s of[-1,1]){S('torso',[s*3,152,0],[s*15,147,0],6,sleeve,'shoulder',8);C('torso',[s*13,144,0],[7,7,9],sleeve,{rot:[0,0,45]})}
for(const r of[0,45])C('neck',[0,155.5,-1],[6,11,6],flesh,{rot:[0,r,0],d:3});
const velvet=night({plate:4,base:[34,24,66],stars:.5});
C('torso',[0,149.5,-.5],[10,5,10],velvet);C('torso',[0,152,-5.5],[10,1,1],gold(.4));
for(const s of[-1,1]){C('torso',[s*6,155,2],[1,9,7],velvet,{rot:[0,s*-12,s*-16]});S('torso',[s*5.5,152,-4],[s*9,161,4],1,gold(.4),'collar');S('torso',[s*9,161,4],[s*1,163,8],1,gold(.4),'collar')}
C('torso',[0,157,5],[11,10,1],velvet,{rot:[-10,0,0]});
for(const s of[-1,1]){S('torso',[s*11,147,-5.6],[s*5,127,-5.6],1,gold(.4),'filigree');S('torso',[s*5,127,-5.6],[0,112,-4.8],1,gold(.4),'filigree');
 S('hips',[s*7,111,-4.6],[0,105,-6],1,gold(.4),'girdle');
 S('filigree_fine',[s*10.5,143,-5.8],[s*4,139,-6.2],.67,gold(.4));S('filigree_fine',[s*8,135,-5.9],[s*2,130,-6],.67,gold(.4));S('filigree_fine',[s*5,121,-4.9],[s*1,117,-5],.67,gold(.4))}
C('torso',[0,137,-6.4],[3,3,1],star,{rot:[0,0,45],d:3});C('hips',[0,104,-6],[2,3,1],star,{rot:[0,0,45],d:3});

// ---- head: forehead, brow, cheeks, nose, lips and chin, in two parts along the crack
const bit=(b,from,size,o={})=>m.box(b,from,size,faceSkin,{name:'face',d:3,...o});
/** A box of the face that may cross the crack: cut there, each part on its half. */
const half=(x0,x1,y0,y1,z0,z1)=>{if(x0<CRACK)bit('face_left',[x0,y0,z0],[Math.min(x1,CRACK)-x0,y1-y0,z1-z0]);if(x1>CRACK){const a=Math.max(x0,CRACK);bit('face_right',[a,y0,z0],[x1-a,y1-y0,z1-z0])}};
for(const[y0,y1,w,z]of[[158,159,6,-8],[159,160,8,-8],[160,161,10,-8.5],[161,162,12,-8.5],[162,163,13,-9],[163,164.5,14,-9],[164.5,166,15,-9],[166,167.5,16,-9],[167.5,169,18,-9],[169,174.5,19,-9],[174.5,178,19,-9.5],[178,180,18,-9],[180,182,17,-9],[182,183.5,16,-8.5],[183.5,185,14,-8],[185,186.5,12,-7]])half(-w/2,w/2,y0,y1,z,-3);
bit('nose',[-1,166,-10],[2,9.5,3],{pivot:[0,175.5,-9.5],rot:[11,0,0]});bit('nose',[-1.5,166,-11.5],[3,2,2.5]);
bit('face_left',[-2.5,162.5,-9.5],[4.5,2,1]);bit('face_left',[-2,161,-9.5],[4,1.5,1]);bit('face_left',[-2,158,-8.5],[4,2.5,1]);
// relief, so that the face holds when it is seen from far below: nose wings, lips, brow, the upper lids
bit('nose',[-2.2,166,-10.4],[4.1,1.2,1.4]);half(-2.6,2.6,162.9,163.9,-9.9,-9);half(-2.2,2.2,161.4,162.7,-9.9,-9);half(-2,2,158.4,159.8,-8.9,-8);
for(const[f,s]of[['face_left',-1],['face_right',1]]){
 for(const[x0,x1,y]of[[2.4,4,173],[4,6,173.4],[6,7.6,172.9]])bit(f,[s<0?-x1:x0,y,-9.6],[x1-x0,1.1,.7]);
 for(const[x0,x1,y]of[[2,4.6,176],[4.6,7,175.8],[7,8.6,175]])bit(f,[s<0?-x1:x0,y,-9.9],[x1-x0,1,.8]);
 m.box('eye_'+f.slice(5),[s*4.9-1.5,170.6,-9.2],[3,3,0],iris,{name:'iris',d:3})}
for(const[y0,y1,z]of[[158.4,159.8,-8.9],[159.8,160,-8],[160,161.4,-8.5],[161.4,163.9,-9.9],[163.9,164.5,-9],[164.5,169,-9],[169,174.5,-9],[174.5,178,-9.5],[178,182,-9],[182,183.5,-8.5],[183.5,185,-8],[185,186.5,-7]])
 m.box('crack_line',[CRACK-1,y0,z-.12],[1.6,y1-y0,0],crackSkin,{name:'crack',d:3});
for(const s of[-1,1])m.box('lids',[s*5-3,169.6,-2.6],[6,5,0],lid,{name:'lid',d:3});
C('head',[0,172,-3.5],[9,20,1],star,{name:'heart'});
bit('head',[-6.5,161,-3],[13,5,4]);bit('head',[-8,166,-3],[16,10,4]);
// the skull behind, silver: the root of the hair
const solid=(f,W,H,r,c)=>{const s=seedOf(c);return(x,y)=>{const at=x+Math.sin(y*.25+s)*1.5+400,lane=FL(at)%4,fine=.96+h2(FL(at*2),FL(s))*.08;return[...sh(ramp(HAIR,.05+y/H*.25),[1.06,1,.91,.96][lane]*fine),.45]}};
C('head',[0,187,0],[17,3,12],solid);C('head',[0,177,3],[21,18,12],solid);C('head',[0,165,5],[17,8,9],solid);
for(const s of[-1,1])C('head',[s*10,177,4],[2,14,8],solid);

// ---- hair: strands that fall, then drift apart as under water
let strandNo=0;export const CHAINS=[];
function strand(pts,w,twist,{bone='head',n=4,fine=false}={}){const P=spline(pts,n),k=++strandNo,end=fine?'_fine':'',b1='hair'+k+end,b2='hair'+k+'_tip'+end,mid=Math.ceil(n/2);B(b1,bone,P[0]);B(b2,b1,P[mid]);
 CHAINS.push({bones:[b1,b2],v:[sub(P[mid],P[0]),sub(P[n],P[mid])]});
 for(let i=0;i<n;i++)ribbon(i<mid?b1:b2,P[i],P[i+1],across(sub(P[i+1],P[i]),twist+i*9),w[i]??w.at(-1),hair(i/n,(i+1)/n,k*1.7),'hair')}
const hs=(x,y,z)=>[x*HEAD,161+(y-161)*HEAD,z*HEAD];
for(const s of[-1,1]){const d=s<0?0:1;
 strand([hs(s*7,184,0),hs(s*11,173,1),[s*11,156,-1],[s*16,136,-9],[s*14,112,-11]],[4,5,5,4],s*25);
 strand([hs(s*7,184,4),hs(s*11,172,6),[s*19,150,4],[s*27,130,2],[s*25+d*3,104,-2]],[6,8,7,6],s*-25);
 strand([hs(s*6,184,7),hs(s*11,173,9),[s*22,155-d*4,8],[s*39,142,4],[s*53,143-d*10,0]],[7,10,10,8],s*20);
 strand([hs(s*5,184,9),hs(s*10,170,12),[s*19,142,11],[s*34,116+d*6,8],[s*52,104+d*8,4],[s*62,108,0]],[7,10,11,9,7],s*-15,{n:5});
 strand([hs(s*4,184,10),hs(s*9,168,16),[s*12,138,20],[s*20,112,26],[s*24,86+d*10,38],[s*34,78,48]],[9,12,13,11,8],s*62,{n:5});
 strand([hs(s*6,182,8),hs(s*11,170,18),[s*19,154,34],[s*30,146,48],[s*36,152-d*12,62]],[8,10,9,7],s*80);
 // thinner locks between them
 strand([hs(s*6.5,184,2),hs(s*11.5,171,4),[s*15,150,1],[s*21,130,-4],[s*19,110,-7]],[2,3,3,2],s*40,{fine:true});
 strand([hs(s*5.5,184,8),hs(s*10.5,170,15),[s*16,150,22],[s*27,126,27],[s*31,104,30]],[3,4,4,3],s*5,{fine:true});
 strand([hs(s*6,184,6),hs(s*11,174,8),[s*24,162,12],[s*36,156,16],[s*47,158,14]],[2,3,3,2],s*-40,{fine:true});
}
strand([hs(0,184,10),[-2,164,15],[1,136,20],[-4,108,24],[2,84,32],[-6,68,42]],[13,19,18,14,10],0,{n:5});

// ---- the hair on her head: full over the skull, parted where the crack runs, swept over the temples
const lock=hair(.2,.42,5),side=hair(.24,.5,9),dome=(f,W,H,r,c)=>{const q=solid(f,W,H,r,c);return(x,y)=>{const[R,G,Bl,g]=q(x,y);return[R*.86,G*.82,Bl*.93,g]}};
for(const[p,sz]of[[[0,183,2.5],[23,7,14]],[[0,183,2.5],[19,7,18]],[[0,187.5,2],[21,3,12]],[[0,187.5,2],[17,3,16]],[[0,189.5,2],[17,2,11]],[[0,190.5,2],[12,2,8]],[[0,176,8],[19,22,7]]])C('head',p,sz,dome);
for(const s of[-1,1]){const f=s<0?'face_left':'face_right',c=CRACK;
 C('head',[s*10.8,174,1.5],[3,19,12],dome);C(f,[s*10.6,178,-6],[2,11,5],side);
 S(f,[c+s*.6,189.5,-7],[s*7.5,186.5,-8.5],4,lock,'lock',4);S(f,[c+s*.6,187,-9],[s*8.5,182.5,-9.8],4,lock,'lock',3);
 S(f,[c+s*1.2,185.5,-10],[s*9.5,179,-10],3,lock,'lock',2);
 S(f,[s*8.5,184,-9.3],[s*11.2,174,-9],4,lock,'lock',3);S(f,[s*11,176,-9],[s*11.6,163,-7.5],3,side,'lock',3);
 S(f,[s*11.8,180,-5],[s*12.2,162,-4],4,side,'lock',3);
}
for(const s of[-1,1]){
 strand([hs(s*11.3,167,-8),hs(s*12.2,156,-8),[s*12,141,-10],[s*10,124,-11],[s*12,106,-13]],[4,5,5,4,3],s*8,{n:5});
 strand([hs(s*11.8,176,-6),hs(s*14,162,-6),[s*17,147,-6],[s*18,130,-9]],[4,5,5,3],s*30);
}

// ---- crown: a city that stands in her hair, set back so that the hair shows in front of it and around it
const wall=city(.7),roof=night({plate:4,base:[60,42,112]}),UP=3.5,BACK=3;
C('crown',[0,186.5+UP,-5+BACK],[13,2,2],wall);for(const s of[-1,1])C('crown',[s*9,185.8+UP,0+BACK],[7,2,4],wall,{rot:[0,0,s*-14]});
C('crown',[0,187+UP,0+BACK],[13,2,8],night({plate:3,base:VIOLET}));
for(const s of[-1,1]){S('band_thin',[0,187.5,-11.6],[s*9,189,-9.5],1,gold(.4),'band');S('band_thin',[s*9,189,-9.5],[s*11.5,189.5,0],1,gold(.4),'band')}
C('crown',[0,187.5,-12],[3,3,1],star,{rot:[0,0,45],d:3});
function tower(b,x,z,h,w){const y=189+UP-Math.abs(x)*.22;z+=BACK;const lean=x*-1.6;h=Math.round(h*.8);
 const top=d=>[x+Math.sin(-lean*Math.PI/180)*d,y+Math.cos(lean*Math.PI/180)*d,z],t=Math.max(1,w-2),k=Math.max(1,Math.round(h*.4));
 S(b,top(-1),top(h),w,wall,'tower');S(b,top(h),top(h+k),t,roof,'tower');S(b,top(h+k),top(h+k+Math.round(h*.5)),.67,gold(.4));
 // a ledge under the roof
 if(w>2)S(b,top(h-.6),top(h),w+.7,night({plate:2,base:VIOLET,stars:0}),'tower')}
tower('crown',0,0,13,4);tower('crown',-4.5,.5,9,3);tower('crown',4.5,.5,10,3);tower('crown',-8.5,1.5,6,3);tower('crown',8.5,1.5,7,3);
for(const[x,z,h,w]of[[-2.4,-2.5,6,2],[2.4,-2.5,5,2],[-6.6,-1,5,2],[6.6,-1,4,2],[-10.5,2,3,2],[10.5,2,4,2],[-2.5,3.5,8,2],[2.5,3.5,9,2],[0,-4,3,2]])tower('city_fine',x,z,h,w);
for(const[x,z,h]of[[-1.8,.5,9],[1.8,.5,8],[-6.5,1.5,4],[6.5,1.5,5]])S('city_fine',[x,192,z+BACK],[x*1.1,192+h,z+BACK],.67,roof,'spike');

// ---- orbits: wide of her face and body
ORBIT.forEach(([n,[cx,cy,cz],,r,seg],k)=>{const P=a=>[cx+Math.cos(a)*r,cy+Math.sin(a)*r,cz];for(let i=0;i<seg;i++)S(n,P(i/seg*2*Math.PI),P((i+1)/seg*2*Math.PI),1,gold(.6),'orbit',undefined,1.5);
 for(const[j,a]of[[0,35],[1,160],[2,275]]){const size=[3,5,2][(j+k)%3];
  // one star is a bone of its own: it goes out when Doom is about to open
  const on=n=='ring2'&&j==0?'doom_star':n;if(on!=n)B(on,n,P(a*Math.PI/180));C(on,P(a*Math.PI/180),[size,size,size],(j+k)%2?star:night({plate:3,base:VIOLET,stars:8}),{rot:[20,30,a],name:'world'})}});

// ---- arms. Built hanging straight down from shoulder, elbow and wrist, and turned into place by the bones, so that
// every joint can be posed. The left hand mirrors the right one, its fingers spread.
export const ARM={left:{s:-1,S:[-15,146,0],E:[-28,118,2],H:[-35,95,-8],f:unit([-.14,-.9,-.42])},right:{s:1,S:[15,146,0],E:[29,119,1],H:[38,98,-11],f:unit([.2,-.84,-.5])}};
const R0=euler([0,0,0]);
for(const n of['left','right']){const A=ARM[n],{s,S:Sh,E,H,f}=A,tx=s,sh_='shoulder_'+n,aim='aim_'+n,arm='arm_'+n,fore='forearm_'+n,hand='hand_'+n;
 const Lu=Math.hypot(...sub(E,Sh)),Lf=Math.hypot(...sub(H,E)),Ec=[Sh[0],Sh[1]-Lu,Sh[2]],W=[Ec[0],Ec[1]-Lf,Ec[2]];
 const in_=[-s,0,-.7],palm=unit(sub(in_,mul(f,in_.reduce((q,v,i)=>q+v*f[i],0))));
 const G1=frame(sub(E,Sh),[0,0,-1]),G2=frame(sub(H,E),[0,0,-1]),G3=frame(f,palm);
 Object.assign(A,{Lu,Lf,Ec,W,palm,G1,G2,G3,fingers:[]});
 B(sh_,'torso',Sh);
 // the game turns the forearm here, to point at a place; and where it points without that
 B(arm,sh_,Sh,angles(G1));B(aim,arm,Ec);B(aim+'_at','root',add(Ec,mul(pointing(s),100)));B(fore,aim,Ec,angles(mm(T(G1),G2)));
 // the forearm in three lengths, each of which can be switched off as it goes into a crack in the sky
 for(const i of[1,2,3])B(`fore${i}_${n}`,fore,Ec);B(hand,fore,W,angles(mm(T(G2),G3)));B('knuckles_'+n+'_fine',hand,W);
 const down=(b,p,from,to,w,d,mat,name,D)=>C(b,[p[0],p[1]-(from+to)/2,p[2]],[w,to-from,d],mat,{name,d:D});
 down(arm,Sh,0,Lu*.55,7,7,sleeve,'upper');down(arm,Sh,Lu*.5,Lu+.5,6,6,sleeve,'upper');
 const f1=`fore1_${n}`,f2=`fore2_${n}`,f3=`fore3_${n}`;
 down(f1,Ec,-.5,Lf/3+.2,5,5,flesh,'fore',3);down(f2,Ec,Lf/3,Lf*.52,5,5,flesh,'fore',3);down(f2,Ec,Lf*.45,Lf*2/3+.2,3.7,3.7,flesh,'fore',3);down(f3,Ec,Lf*2/3,Lf+.3,3.7,3.7,flesh,'fore',3);
 const cuff=night({plate:3,base:[40,28,78],stars:0});down(arm,Sh,Lu*.88,Lu+.6,7,7,cuff,'cuff');down(f1,Ec,-.6,Lf*.12,6.7,6.7,cuff,'cuff');
 C(arm,Ec,[5.4,5.4,5.4],cuff,{name:'elbow',rot:[45,0,0]});C(arm,Sh,[6,6,6],sleeve,{name:'joint',rot:[45,0,45]});
 down(f3,Ec,Lf*.83,Lf*.91,4.6,4.6,gold(.4),'bracelet',3);
 // the palm
 down(hand,W,-.6,2.4,3.7,2.6,flesh,'palm',3);down(hand,W,2,7.2,6,2.1,flesh,'palm',3);
 const spread=n=='left'?[5,2,-2,-6]:[6,1,-3,-8],curls=n=='left'?[[8,12,10],[13,17,12],[17,21,14],[21,25,16]]:[[6,10,8],[10,15,11],[14,19,13],[19,23,15]];
 for(let i=0;i<4;i++){const L=[9.4,10.4,9.8,7.8][i],x=tx*(2.3-i*1.53),base=[W[0]+x,W[1]-6.8,W[2]],lens=[L*.42,L*.33,L*.27],w=[1.5,1.3,1];
  const names=['','_mid','_tip'].map(e=>`finger${i+1}_${n}${e}`),rest=[[curls[i][0],0,tx*spread[i]],[curls[i][1],0,0],[curls[i][2],0,0]];
  let p=base;names.forEach((b,j)=>{B(b,j?names[j-1]:hand,p,rest[j]);down(b,p,-.15,lens[j]+.15,w[j],w[j],j==2?nail:flesh,'finger',3);p=[p[0],p[1]-lens[j],p[2]]});
  C('knuckles_'+n+'_fine',[base[0],base[1]+.2,base[2]+.3],[1.7,1.7,1.9],flesh,{name:'knuckle',d:3});
  A.fingers.push({names,rest,tip:lens[2],flat:[[0,0,tx*spread[i]],[0,0,0],[0,0,0]]})}
 {const base=[W[0]+tx*2.2,W[1]-1.8,W[2]-.3],a='thumb_'+n,b=a+'_tip',rest=[[n=='left'?20:16,0,tx*(n=='left'?26:30)],[n=='left'?18:14,0,tx*-12]];
  B(a,hand,base,rest[0]);down(a,base,-.3,4.8,2.1,2,flesh,'thumb',3);const p=[base[0],base[1]-4.6,base[2]];B(b,a,p,rest[1]);down(b,p,-.2,4.2,1.5,1.4,nail,'thumb',3);
  A.fingers.push({names:[a,b],rest,flat:[[0,0,tx*40],[0,0,tx*-8]]})}
 // what hangs from the arm or plays at the fingers is authored as it looks, and turned back by the bone's rest turn
 B('drape_'+n,arm,Ec,angles(T(G1)));
 A.tip=[W[0],W[1],W[2]];
 const D=spline([E,[s*36,98,4],[s*41,76,10],[s*50,58,12]],2).map(p=>add(Ec,sub(p,E)));for(let i=0;i<2;i++)ribbon('drape_'+n,D[i],D[i+1],across(sub(D[i+1],D[i]),s*20),14+i*3,gown(.2+i*.4,.6+i*.4,31+i+s,8+i*6,14+i*3),'drape');
 CHAINS.push({bones:['drape_'+n],v:[sub(D[2],D[0])],base:angles(T(G1))})}
// a light for her lightning, waiting inside each palm; the `lightning` clips bring it out between her fingers
const spark_=(f,W,H,r,c)=>()=>[...(f=='up'||f=='north'?[255,255,255]:f=='down'||f=='south'?COLD:[222,230,255]),1];
for(const n of['left','right']){const A=ARM[n],p=[A.W[0],A.W[1]-4,A.W[2]];B('glow_'+n,'hand_'+n,p);
 for(const rot of[[0,0,0],[45,45,0],[0,45,45]])m.box('glow_'+n,p.map(v=>v-1/6),[1/3,1/3,1/3],spark_,{name:'glow',d:3,pivot:p,rot})}

// ---- Doom's dark light in her palms, and the damage her hands take
doomParts(m,ARM);

// ---- the gown: ten long folds round her in three curves, and a dark lining
function skirt(a,prof,width,seed,opt,sq=.8,cols=1){const A=a*Math.PI/180,pt=([r,y])=>[-Math.sin(A)*r,y,-Math.cos(A)*r*(Math.cos(A)<0?sq+.4:sq)],u=unit([-Math.cos(A),0,Math.sin(A)*sq]),n=prof.length-1,mid=Math.floor(n/2);
 for(let j=0;j<cols;j++){const name='gown'+seed+(cols>1?'abc'[j]:''),bones=[],v=[];
  /** The width direction of one length, and where this column's middle lies along it. */
  const off=i=>{const d=unit(sub(pt(prof[i+1]),pt(prof[i])));return mul(unit(sub(u,mul(d,dot(u,d)))),(j-(cols-1)/2)*Math.ceil(Math.max(width(prof[i][0]),width(prof[i+1][0])))/cols)};
  for(let i=0;i<n;i++){const w0=width(prof[i][0]),w1=width(prof[i+1][0]),W=Math.ceil(Math.max(w0,w1))/cols,o=off(i),a0=add(pt(prof[i]),o),a1=add(pt(prof[i+1]),o);
   // one bone to a length in the outer folds, two bones to the whole of a lining
   const bone=cols>1?(i?name+'_s'+i:name):(i<mid?name:name+'_hem');
   if(!bones.includes(bone)){B(bone,bones.at(-1)??'hips',a0);bones.push(bone);v.push(cols>1?sub(a1,a0):i?sub(pt(prof[n]),pt(prof[mid])):sub(pt(prof[mid]),pt(prof[0])))}
   const whole=gown(i/n,(i+1)/n,seed,w0,w1,opt),part=(f,w,h,r,c)=>{const q=whole(f,w*cols,h,r,c),k=f=='north'?cols-1-j:j;return(x,y)=>q(x+k*w,y)};
   ribbon(bone,a0,a1,u,W,cols>1?part:whole,'gown')}
  CHAINS.push({bones,v,out:[-Math.sin(A),0,-Math.cos(A)],gown:seed,col:cols>1?j-1:0})}}
for(const[i,a]of[30,62,96,130,163,197,230,264,298,330].entries()){const back=Math.max(0,-Math.cos(a*Math.PI/180)),j=(i%3)*2;
 skirt(a,[[7,112],[11,88],[15+back*3,56],[23+back*8+(i%2)*2,22+j],[36+back*18+(i%2)*4,-10+(i%2)*3]],r=>r*.72+1,i+1,{},.8,3)}
for(const[i,a]of[0,72,144,216,288].entries())skirt(a,a?[[6,108],[9,84],[12,58],[15,34]]:[[6,108],[9,94],[11,84],[12,76]],r=>r*1.2,20+i,{lining:1,sheer:0},.75);

// ---- the gown lying on the ground: a ring of pleated cloth, waiting under the floor until she bows onto it
B('pool','root',[0,0,0]);const DEEP_DOWN=14;
const PLEATS=22,FAR=80;
for(let i=0;i<PLEATS;i++){const a=i/PLEATS*360,far=FAR-h2(i,7)*4,near=6,w=2*far*Math.tan(Math.PI/PLEATS)*1.35,len=far-near,y=2.2-DEEP_DOWN+(i%2)*1.6+h2(i,3)*.6,
 cloth=(f,W,H)=>(x,v)=>{if(f!='up')return[0,0,0,-1];const lx=W/2-x,r=near+H-v,th=a*Math.PI/180+Math.atan2(lx,r),t=Math.hypot(lx,r)/FAR,n=h2(FL(lx*1.5)+i*17,FL(r*1.5));
  // ragged at the sides and the hem, and coming apart into light as the hanging gown does
  if(Math.abs(lx)>Math.min(W/2,r*Math.tan(Math.PI/PLEATS)*1.35)-h2(i,FL(r/3))*1.4)return[0,0,0,-1];if(t>.93||t>.68&&h2(FL(lx)+i*5,FL(r))<(t-.68)*3.6)return[0,0,0,-1];
  if(t>.6&&n>.975)return[...(n>.988?COLD:[188,174,238]),1];if(n>.996&&dotAt(lx+40,r))return[...COLD,1];
  const fold=Math.sin(th*31+Math.sin(r*.13+i)*1.8)+.5*Math.sin(th*67+r*.09),col=ramp(GOWN,.08+t*.85);
  if(fold>.95)return[...mix(col,LILAC,.45),.4];return[...sh(col,.96+fold*.17),h2(FL(lx*1.5),FL(r/2)+i)<(t-.62)*2.4?.4:.08]};
 m.box('pool',[-w/2,y,near],[w,0,len],cloth,{name:'pleat',d:1.2,pivot:[0,y,0],rot:angles(mm(euler([0,a,0]),euler([4,0,(i%2?1:-1)*(5+h2(i,9)*5)])))})}

// ---- her death: the light of the opened face by itself, and the stars she comes apart into (under the floor until then)
B('spark','head',[0,172,-2.4]);
m.box('spark',[-5,162,-2.4],[10,20,0],(f,W,H)=>(x,y)=>{const d=Math.abs(x-W/2+.5)/(W/2)+Math.abs(y-H/2+.5)/(H/2);return d>1?[0,0,0,-1]:[...(d<.45?[255,255,255]:d<.75?COLD:[188,174,238]),1]},{name:'spark',d:3});
export const MOTES=64,MOTE_AT=-40;
for(let i=1;i<=MOTES;i++){B('mote'+i,'root',[0,MOTE_AT,0]);const s=i%3?5:7,h=(s-1)/2,point=(f,W,H)=>(x,y)=>{const u=Math.abs(x-W/2+.5)/(W/2),v=Math.abs(y-H/2+.5)/(H/2);return Math.sqrt(u)+Math.sqrt(v)>1.25?[0,0,0,-1]:[...(u+v<.4?[255,255,255]:COLD),1]};
 m.box('mote'+i,[-s/2,MOTE_AT-s/2,0],[s,s,0],point,{name:'mote',d:2});m.box('mote'+i,[0,MOTE_AT-s/2,-s/2],[0,s,s],point,{name:'mote',d:2})}

// ---- the head's parts to their size, then the whole of her up off the ground
const HEADS=['head','face_left','face_right','eye_left','eye_right','nose','lids','crack_line','muzzle','crown','city_fine','band_thin','spark'];
for(const b of m.bones){if(HEADS.includes(b.name)){b.pivot=hs(...b.pivot);for(const c of b.cubes){c.from=hs(...c.from);c.pivot=hs(...c.pivot);c.size=c.size.map(v=>v*HEAD)}}
 if(!/^(root|spire|shard|pool|mote)/.test(b.name)){const up=p=>[p[0],p[1]+LIFT,p[2]];b.pivot=up(b.pivot);for(const c of b.cubes){c.from=up(c.from);c.pivot=up(c.pivot)}}}

// bones that carry others keep their boxes in a child of their own, so that each can go alone when she comes apart
{const own=(name,parent,cubes)=>{B(name,parent,m.bones.find(b=>b.name==parent).pivot);m.bones.at(-1).cubes=cubes},of=n=>m.bones.find(b=>b.name==n);
 own('heart','head',of('head').cubes.filter(c=>c.name=='heart'));of('head').cubes=of('head').cubes.filter(c=>c.name!='heart');
 for(const n of['hips','torso','neck','head','arm_left','arm_right','hand_left','hand_right']){own(n+'_skin',n,of(n).cubes);of(n).cubes=[]}}

B('crack_left','root',[-1,0,0]);B('crack_right','root',[1,0,0]);
const{animate}=await import('./celophane_anims.mjs');
m.anims=animate(m,{ARM,CHAINS});
export default m.finish().pack();

export function write(){const dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 for(const d of['geo/entity','animations/entity','textures/entity'])fs.mkdirSync(dir+d,{recursive:true});
 for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
 for(const b of m.bones)for(const c of b.cubes)if(c.size.some(v=>v!=Math.round(v)))throw Error('broken size '+b.name+' '+c.size);
 fs.writeFileSync(dir+'geo/entity/celophane.geo.json',JSON.stringify(m.geo()));fs.writeFileSync(dir+'animations/entity/celophane.animation.json',JSON.stringify(m.gecko()));
 fs.writeFileSync(dir+'textures/entity/celophane.png',png(m.tw,m.th,m.tex));fs.writeFileSync(dir+'textures/entity/celophane_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used,'texels',m.texels)}

if(process.argv[1]&&import.meta.url.endsWith(process.argv[1].split('/').pop()))write();
