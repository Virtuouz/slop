// Morwenna, Bride of the Black Sun (#163, concept #81): the game model. A human woman first: a severe pale face, long
// black hair whose outer strands harden into thorn branches with lanterns, a fitted bodice and a wide gown that flows
// into a black pool from which the drowned reach up. A black sun stands behind her. About 6 blocks tall.
// node morwenna.mjs writes the game files under ../../src/main/resources/assets/slop_bosses and ../morwenna.bbmodel.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{Model,sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';
import{strut,hb,bar}from'./morwenna_lib.mjs';
import{animate}from'./morwenna_anims.mjs';

// ---- materials. Everything is drawn: folds, lead lines, hammered silver, growth lines of bone.
const R=Math.PI/180;
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
/** Black vestment cloth: deep folds, a torn hem, sometimes a row of old silver thread above it. */
export const robe=(trim=0)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4),torn=[...Array(w)].map(()=>h>5&&r()<.55?1+Math.floor(r()*3):0);
 return(x,y)=>{const fold=[[56,49,62],[35,30,41],[19,15,24],[29,25,35]][(x+o+(y>h*.6&&x%5==0?1:0))%4];let k=.9+g[y*w+x]*.2;if(y==0)k*=1.3;if(f=='down')k*=.55;
  if(f!='up'&&f!='down'&&y>=h-torn[x])k*=.35;if(trim&&h>8&&f!='up'&&f!='down'){const t=y-(h-6);if(t==0&&x%4!=3)return[138,136,142,0];if(t==2&&(x+o)%4==1)return[104,100,108,0]}return[...sh(fold,k),0]}};
/** Old silver: tarnished, lit along the top and left edge, dark below, with rivets. */
export const silver=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=mix([150,147,150],[96,92,100],g[y*w+x]);if(x==0||y==0)c=sh(c,1.2);if((w>2&&x==w-1)||(h>2&&y==h-1))c=sh(c,.66);
 else if((y%4==2)&&(w<3||x==1))c=sh(c,.62);if(f=='down')c=sh(c,.55);return[...c,0]}};
export const bone=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=mix([182,170,144],[134,122,100],g[y*w+x]);if((y+(x>w/2?1:0))%4==3)c=sh(c,.62);if(x==0&&w>1)c=sh(c,1.15);if(w>1&&x==w-1)c=sh(c,.68);if(f=='down')c=sh(c,.6);return[...c,0]}};
/** Black thorn wood: a pale ridge on one side, notches along it. */
export const thorn=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=x==0?[86,74,80]:[30,24,30];if((y+x*2)%5==0)c=sh(c,1.7);if((y+x)%7==3)c=sh(c,.5);if(x==0&&f!='up'&&f!='down')return[...sh(EDGE,y%5==4?.7:1),1];return[...sh(c,.85+g[y*w+x]*.3),0]}};
export const root=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=(x+Math.floor(y/3))%2?[58,46,44]:[24,19,22];if(g[y*w+x]>.93)c=[132,120,100];return[...sh(c,.85+g[y*w+x]*.3),0]}};
/** A skull face painted on the front, plain bone on the other sides. */
export const skull=(f,w,h,r)=>{const b=bone(f,w,h,r);if(f!='north')return b;return(x,y)=>{const u=Math.min(x,w-1-x);if((y==2||y==3)&&u>=1&&u<w/2-.5)return[12,8,12,0];if(y==h-3&&u>=w/2-1)return[30,20,20,0];
 if(y==h-1)return x%2?[40,30,30,0]:[190,180,152,0];return b(x,y)}};
const PANES=[[196,34,52],[142,18,44],[232,78,70],[108,14,52],[210,52,96]];
const LEAD=[20,14,20,0];
/** A lancet window: a pointed arch of old silver, mullions, and panes of red light. k: how strongly it burns. */
export const lancet=(k=1,frame=1)=>(f,w,h,r)=>{const s=silver(f,w,h,r),seed=Math.floor(r()*5),lum=noise(w,h,r);if(f!='north')return s;return(x,y)=>{const u=Math.min(x,w-1-x),arch=Math.max(0,Math.round(w/2-1-y));
 if(u<arch)return[...sh([30,24,32],1+(x%2)*.4),0];if(frame&&(u==arch||y==h-1))return s(x,y);const m=(w-1)/2;
 if(Math.abs(x-m)<.6&&w>4&&y>w/2)return LEAD;if(y%4==3)return LEAD;if((x+y)%4==0&&y<w/2+1)return LEAD;
 const c=PANES[(seed+Math.floor(y/4)*2+(x>m?1:0))%5];return[...sh(c,.75+lum[y*w+x]*.4),k]}};
/** A rose window: a silver wheel, spokes, red panes. */
export const rose=(k=1)=>(f,w,h,r)=>{const s=silver(f,w,h,r),g=noise(w,h,r);if(f!='north')return s;return(x,y)=>{const dx=x-(w-1)/2,dy=y-(h-1)/2,d=Math.hypot(dx,dy)/(w/2),a=(Math.atan2(dy,dx)/Math.PI+1)*4;
 if(d>1.08)return[22,17,24,0];if(d>.82)return s(x,y);if(d<.2)return[255,150,120,k];if(d>.42&&d<.55)return LEAD;if(Math.abs(a-Math.round(a))<.17)return LEAD;return[...sh(PANES[Math.round(a)%2?0:3],(d>.5?1:1.35)+g[y*w+x]*.2),k]}};
/** How far inside her pool a point of the ground is (model x and z): the union of three ragged ovals. Above 0 is water. */
const inPool=(x,z)=>Math.max(...[[0,0,47,34],[0,3,36,45],[-3,52,24,28]].map(([cx,cz,a,b])=>{const t=Math.atan2((z-cz)/b,(x-cx)/a);
 return 1+.05*Math.sin(t*7+cz)+.035*Math.sin(t*13+2)-Math.hypot((x-cx)/a,(z-cz)/b)}));
/** Black water: ripple lines, broken red reflections and a thin lit edge. Nothing outside the ragged shore. */
export const water=(f,w,h,r,c)=>{const g=noise(w,h,r);return(i,j)=>{if(f!='up')return[0,0,0,0,0];
 const x=c.from[0]+c.size[0]*(w-i-.5)/w,z=c.from[2]+c.size[2]*(h-j-.5)/h,k=inPool(x,z);if(k<0)return[0,0,0,0,0];
 const d=Math.hypot(x,z),n=g[j*w+i];let v=[12,10,16];if(k<.045)return n>.25?[92,40,58,0]:[40,26,40,0];
 if(Math.floor(d+Math.sin(Math.atan2(z,x)*5)*1.5)%7==0)v=[44,38,52];const col=Math.abs(x);
 if(((col>6&&col<9)||(col>17&&col<19)||col<1.5)&&z<0&&j%3!=0&&n>.3)return[...sh([128,24,44],.7+n*.5),0];
 if(n>.985)v=[110,104,120];return[...v,0]}};
/** A ring on the water, broken into arcs. */
const ripple=(f,w,h,r)=>{const g=noise(w,h,r);return(i,j)=>{if(f!='up')return[0,0,0,0,0];const dx=(i+.5-w/2)/(w/2),dy=(j+.5-h/2)/(h/2),d=Math.hypot(dx,dy),a=Math.atan2(dy,dx);
 if(Math.abs(d-.95)>.022||Math.sin(a*5+1)+Math.sin(a*11)>.6||g[j*w+i]<.12)return[0,0,0,0,0];return[104,70,96,0]}};
/** The black sun: a round disc. Its outer edge is a dull ash ring, which is what stays when the corona is out. */
const disc=(f,w,h,r)=>{const g=noise(w,h,r);return(i,j)=>{if(f!='north'&&f!='south')return[0,0,0,0,0];const d=Math.hypot(i+.5-w/2,j+.5-h/2)/(w/2),n=g[j*w+i];
 if(d>1)return[0,0,0,0,0];if(d>.93)return[...sh([66,44,58],.8+n*.4),0];return[...sh([13,9,15],.7+n*.7),0]}};
/** Its corona: a thin burning ring with short tongues. */
const corona=(f,w,h,r)=>{const g=noise(w,h,r);return(i,j)=>{if(f!='north'&&f!='south')return[0,0,0,0,0];const dx=i+.5-w/2,dy=j+.5-h/2,d=Math.hypot(dx,dy)/(w/2),a=Math.atan2(dy,dx),n=g[j*w+i];
 const tongue=Math.max(0,Math.sin(a*12))**6*.09+Math.max(0,Math.sin(a*7+2))**8*.06;
 if(d<.805||d>.9+tongue)return[0,0,0,0,0];return[...sh(d<.845?[255,150,126]:PANES[d>.9||n<.35?0:2],.85+n*.3),1]}};
const pale=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=mix([150,146,148],[108,104,112],g[y*w+x]);if(y==0)c=sh(c,1.2);if(y==h-1&&h>1)c=sh(c,.6);if((x+y*3)%11==0)c=sh(c,.7);if(f=='down')c=sh(c,.55);return[...c,0]}};
/** A head of the congregation: smooth, without a face. */
export const smooth=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let k=1.18-.5*y/h;if(x==0)k*=1.12;if(x==w-1)k*=.68;if(f=='up')k=1.25;if(f=='down')k=.5;return[...sh([136,130,134],k*(.95+g[y*w+x]*.1)),0]}};
/** The only light on her gown and her branches: a faint dark red along one edge of each fold, so that her outline can
 * be sensed against dark stone. A glowing pixel shows its own colour in any light, so the colour itself is the dimness. */
const EDGE=[112,22,36];
const rim=mat=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);if(v[3]||f=='down'||f=='up'||x!=0||(w==1&&f!='north'))return v;return[...sh(EDGE,y%9==8?.7:1),1]}};
/** For the sleeves, so that the movement of her arms can be read from far off: both edges and the hem. */
const rimAll=mat=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);if(v[3]||f=='down'||f=='up'||!(x==0||x==w-1||(y==h-1&&h>4)))return v;return[...sh(EDGE,y%9==8?.7:1),1]}};
/** The robes of the faithful: black wool with only a faint edge, so that they stay behind her. */
const cowl=(trim=0)=>rim(robe(trim),.16);
const black=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...sh([14,10,16],.7+g[y*w+x]*.8),0]};
const cord=(f,w,h,r)=>(x,y)=>[...((y+x)%3==0?[60,50,62]:[20,15,22]),0];
const flame=(f,w,h,r)=>(x,y)=>[...(y<h/2?[255,196,160]:[226,70,80]),1];
/** A lantern's glass when its light is out. */
const ash=(f,w,h,r)=>(x,y)=>[...(y<h/2?[58,30,38]:[34,14,22]),0];
/** A chain seen from a little way off: links with gaps in their shading. */
const links=(f,w,h,r)=>(x,y)=>[...(y%3==2?[70,66,74]:[142,138,146]),0,f!='up'&&f!='down'&&y%4==3?0:1];
/** The skin of the drowned: waterlogged, blue grey, darker toward the water. wet 0..1. */
export const corpse=(wet=0)=>(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const t=h>6?y/h:0;let c=mix([154,156,160],[104,112,124],g[y*w+x]);c=mix(c,[34,32,46],Math.min(.85,wet*(.3+t*.7)));if(x==0&&w>1)c=sh(c,1.12);if(w>2&&x==w-1)c=sh(c,.74);
 if((x*3+y)%13==0)c=sh(c,.7);if(f=='down')c=sh(c,.55);return[...c,0]}};

// ---- helpers
/** The wool of the faithful: worn black, a little greyer than her gown, so that each fold can be seen. */
export const wool=(f,w,h,r)=>{const b=robe()(f,w,h,r);return(x,y)=>{const v=b(x,y);return[...sh(v.slice(0,3),1.3),0]}};
export const hem=(f,w,h,r)=>{const b=wool(f,w,h,r);return(x,y)=>{const v=b(x,y);return f!='up'&&f!='down'&&h>3&&y==h-2?[68,60,68,0]:v}};
/** One kneeling figure. It faces the lady: the base bone is turned, and everything else is built facing -z. */
function faithful(m,n,[x,z],k,yaw){m.bone(n,'root',[x,0,z],[0,yaw,0]);
 const at=(dx,dy,dz)=>[x+dx*k,dy*k,z+dz*k],top=n+'_top',head=n+'_head';
 m.bone(top,n,at(0,6.5,1),[-24,0,0]).bone(head,top,at(0,13.4,-.2),[-10,0,0]);
 const c=(b,p,size,mat,rot)=>hb(m,b,at(...p),size.map(v=>v*k),mat,{rot,hd:1.5});
 /** A panel of cloth that falls from radius ra at height ya to radius rb at height yb. */
 const fall=(b,th,ra,ya,rb,yb,w,mat,cz=0)=>{const s=Math.sin(th*R),co=Math.cos(th*R),r=(ra+rb)/2,len=Math.hypot(rb-ra,ya-yb);
  c(b,[s*r,(ya+yb)/2,cz-co*r*.9],[w,len+.4,.8],mat,[Math.atan2(rb-ra,ya-yb)/R,-th,0])};
 // the knees and the lap, and the cloak that spreads from the hips over the water
 c(n,[0,2.2,.6],[7,4,6],wool);c(n,[0,5,1],[5.6,3,4.4],wool);
 for(const s of[-1,1])c(n,[s*2.2,1.6,-3.6],[3,2.8,4.2],wool,[0,s*9,0]);
 for(let t=40;t<=320;t+=28)fall(n,t,2.9,7.2,6.4+(t%3)*.5,.3,3.7,hem,.8);
 for(const t of[-17,17])fall(n,t,2.6,6.4,6,1.8,2.6,wool,.6);
 c(n,[0,.9,7.2],[6,1,3.6],wool,[0,8,0]);
 // the back, rounded, under a mantle that hangs from the shoulders
 c(top,[0,9.4,.6],[5.4,6.4,3.8],wool);c(top,[0,11,1.4],[6.2,4,3.2],wool);
 for(let t=75;t<=285;t+=30)fall(top,t,3.1,13.2,4.3+(t%4)*.25,5.2+(t%7)*.3,3,wool,.6);
 c(top,[0,12.6,.4],[8,1.8,4.2],wool);c(top,[0,13.8,.6],[5.8,1.2,3.6],wool);
 // arms: down to the elbows, then in to two hands held together before the breast
 for(const s of[-1,1]){const a=at(s*3.9,12.4,.2),b=at(s*4.3,8.6,-1.8),h=at(s*.9,10.2,-4.6);
  bar(m,top,a,b,2.1*k,wool,{hd:1.5});bar(m,top,b,h,1.8*k,hem,{hd:1.5});
  bar(m,top,at(s*.65,9.6,-4.7),at(s*.25,12.2,-5.2),1*k,corpse(.1),{hd:2,d:1.3*k})}
 // the head: a smooth pale face without features, deep in its hood
 c(head,[0,14,-.4],[2.2,2,2.2],smooth);c(head,[0,16.9,-1],[3.6,3,3.6],smooth);c(head,[0,16.6,-1.25],[2.6,4.8,3.4],smooth);c(head,[0,14.4,-1.1],[1.6,1,2.6],smooth);
 c(head,[0,19.8,0],[5.2,1.2,4.2],wool);c(head,[0,20.2,.3],[3.6,.8,3.4],wool);c(head,[0,19.6,-2.4],[4.8,.9,1],hem,[14,0,0]);
 for(const s of[-1,1]){c(head,[s*2.6,16.8,.1],[.9,5.2,3.8],wool,[0,0,s*4]);c(head,[s*2.35,18.4,-2],[1,2.4,1.2],hem,[0,0,s*24]);c(head,[s*2.7,13.9,0],[1.4,2.6,3.4],wool,[0,0,s*22])}
 c(head,[0,16.4,1.7],[5,6,1.4],wool);c(head,[0,15.2,2.6],[3.4,4,1],wool,[-12,0,0]);}
/** The three faithful stay part of her model until the mod has followers (#190). Then false leaves them out, with all
 * they did in her animations: as creatures of their own they are morwenna_nun.mjs. */
export const FAITHFUL=true;
/** Where the drowned hands are: x, z, height of the wrist, lean. */
export const HANDS=[[-18,-33,13,8],[2,-38,8,-6],[20,-31,15,-14],[-35,-20,11,20],[36,-17,10,-24],[-9,-28,7,-10],[30,44,10,-22]];
/** One drowned hand: a thin arm out of the water, a flat palm, four bent fingers and a thumb. */
function drowned(m,n,parent,[x,z,h,lean],i){m.bone(n,parent,[x,0,z]);const s=x<0?-1:1,top=[x+lean*.12,h,z-1],mid=[x+lean*.03,h*.5,z+.3];
 bar(m,n,[x,0,z],mid,3.2,corpse(.65),{hd:1,d:2.8});bar(m,n,mid,top,2.2,corpse(.35),{hd:1,d:2});
 const P=(u,v,d=0)=>[top[0]+u-v*lean*.008,top[1]+v,top[2]+d];
 hb(m,n,P(0,1.9),[4.4,3.8,1.7],corpse(.1),{hd:1,rot:[-8,0,-lean*.3]});
 for(const[k,[u,len]]of[[-1.65,3.4],[-.55,4.4],[.55,4.6],[1.65,3.8]].entries()){const a=P(u,3.4),b=P(u*1.45,3.4+len*.62,-1-(k+i)%3*.4),c=P(u*1.75,3.4+len,-2.6-(k+i)%2);
  bar(m,n,a,b,1,corpse(),{hd:1});bar(m,n,b,c,.8,corpse(),{hd:1})}
 bar(m,n,P(-s*2,1),P(-s*4.6,3,-1),1.2,corpse(),{hd:1});bar(m,n,P(-s*4.6,3,-1),P(-s*5,5.4,-2.4),.9,corpse(),{hd:1})}
const box=(m,b,c,s,mat,o)=>m.cube(b,c.map((v,i)=>v-s[i]/2),s,mat,o);
/** A slab of cloth on a ring around her: from radius ra at height ya to radius rb at height yb. th in degrees, 0 = front. */
function slab(m,bone_,th,ra,ya,rb,yb,w,mat,{t=1,cz=2,cx=0,squash=.72}={}){const s=Math.sin(th*R),c=Math.cos(th*R),k=Math.hypot(s,c*squash),r=(ra+rb)/2*k,len=Math.round(Math.hypot((rb-ra)*k,ya-yb));
 const tilt=Math.atan2((rb-ra)*k,ya-yb)/R,dir=Math.atan2(s,c*squash)/R;box(m,bone_,[cx+Math.sin(dir*R)*r,(ya+yb)/2,cz-Math.cos(dir*R)*r],[w,len,t],mat,{rot:[tilt,-dir,0]})}

/** slab(), on a bone of its own that is turned to face outward and stands on the hem: a turn about x then lays the
 * strip flatter, its top coming down and in. At rest it is exactly where slab() would put it. */
function strip(m,name,parent,th,ra,ya,rb,yb,w,mat,{t=1,cz=2,cx=0,squash=.72}={}){const s=Math.sin(th*R),c=Math.cos(th*R),k=Math.hypot(s,c*squash),r=(ra+rb)/2*k,
 len=Math.round(Math.hypot((rb-ra)*k,ya-yb)),tilt=Math.atan2((rb-ra)*k,ya-yb)/R,dir=Math.atan2(s,c*squash)/R;
 const hem=[cx+Math.sin(dir*R)*rb*k,yb,cz-Math.cos(dir*R)*rb*k];m.bone(name,parent,hem,[0,-dir,0]);
 box(m,name,[hem[0],(ya+yb)/2,hem[2]+rb*k-r],[w,len,t],mat,{rot:[tilt,0,0]})}

// ---- her skin and face, painted at three texels per unit. One picture of the face in head coordinates (x from the
// middle, y from the chin) is laid over all the boxes that build it, so the boxes give the profile and the paint stays whole.
// Her face, neck and hands give their own light. She lives in the Nether, which has no day, so the skin is painted at
// the brightness it is seen at, with its shading in the paint: LIGHT is that brightness, against SKIN fully lit.
const SKIN=[221,198,187];
let LIGHT=.55;
const skin=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let k=.97+g[y*w+x]*.05;if(f=='east'||f=='west')k*=.82;if(f=='down')k*=.6;if(f=='up')k*=.72;if(x==0&&w>2)k*=.88;if(f!='up'&&f!='down'){const t=y/h;k*=1.04-.16*t*t;if(w>2&&x==w-1)k*=.82}return[...sh(SKIN,k*LIGHT*.9),1]}};
const CHIN=84.6;
function facePaint(x,y){const a=Math.abs(x);let c=SKIN,lit=0;const to=(col,t)=>c=mix(c,col,Math.max(0,Math.min(1,t)));
 // planes of the face: temples, the soft hollow under the cheekbone, light on forehead and cheekbone
 if(a>3.2)to([160,128,132],(a-3.2)*.5);
 const hollow=Math.abs((y-4.6)+(a-3.4)*.8);if(a>2.3&&a<4.2&&hollow<.8)to([168,130,136],.3*(1-hollow/.8));
 if(a>2.2&&a<3.8&&y>5.6&&y<6.4)to([232,214,208],.35);if(a<1.6&&y>9.8&&y<11.4)to([236,222,214],.35);
 // eyes: large, set apart, under a dark lash line; heavy soft lids
 const ex=a-2.25,open=1-(ex/1.25)**2,flick=Math.max(0,ex-.5)*.22;
 if(Math.abs(ex)<1.5&&y>6.6&&y<8.7)to([152,116,130],.3);
 if(open>0){const lo=7.45-.55*Math.sqrt(open),hi=7.45+.45*Math.sqrt(open)+flick;
  if(y>=lo&&y<hi){c=[194,178,180];if(Math.abs(ex+.08)<.52){c=[172,32,46];lit=1}if(Math.abs(ex+.08)<.18&&y<7.6){c=[52,4,12];lit=0}}
  if(y>=hi-.05&&y<hi+.3)c=[30,16,24];if(y>=hi+.3&&y<hi+.62)to([124,88,108],.45);if(y>=lo-.25&&y<lo)to([124,88,96],.45)}
 if(ex>1&&ex<1.55&&Math.abs(y-(7.62+(ex-1)*.5))<.16)c=[40,22,30];
 // thin arched brows
 const by=8.95+.5*(1-((a-2.65)/1.7)**2);if(a>1.05&&a<4&&Math.abs(y-by)<.14)c=[64,44,48];
 // a short narrow nose: one soft shadow and its underside
 if(x>.25&&x<.7&&y>5.3&&y<7.8)to([158,124,126],.32);if(a<.25&&y>5.6&&y<7.6)to([236,222,214],.35);
 if(y>4.75&&y<5.15&&a<.65){to([146,108,112],.45);if(a>.25&&a<.55)to([100,66,74],.6)}
 // small calm lips, closed
 const mo=3.6;if(a<1.12&&y>=mo&&y<mo+.48-Math.max(0,a-.45)*.6)c=[112,54,66];
 if(a<.92&&y<mo&&y>mo-.58+Math.max(0,a-.4)*.75)c=[134,70,80];
 if(a<1&&Math.abs(y-mo)<.12)c=[84,40,52];
 if(a<.7&&y>2.4&&y<2.9)to([168,132,134],.3);
 // one thin dark tear line
 if(x<-2.15&&x>-2.38&&y<6.75&&y>4.6)to([52,24,36],y>5.3?.8:.5);
 // the light comes from before her and a little above: the paint darkens where her face turns away from it
 if(a>2.5)to([104,76,92],(a-2.5)*.24);if(y>10.8)to([112,86,100],(y-10.8)*.32);if(y<1.6)to([124,94,104],(1.6-y)*.3);
 if(a>1&&a<3.6&&y>8.3&&y<8.85&&!lit)to([150,116,128],.3);if(a<.8&&y>2&&y<2.45)to([130,98,108],.3);
 return[...(lit?c:sh(c,LIGHT)),1]}
const face=(f,w,h,r,c)=>{const g=noise(w,h,r),plain=skin(f,w,h,r);if(f!='north')return plain;const t=c.rotation[2]*R,cs=Math.cos(t),sn=Math.sin(t);return(i,j)=>{
 const px=c.from[0]+c.size[0]*(1-(i+.5)/w)-c.pivot[0],py=c.from[1]+c.size[1]*(1-(j+.5)/h)-c.pivot[1];
 const v=facePaint(c.pivot[0]+px*cs-py*sn,c.pivot[1]+px*sn+py*cs-CHIN);return[...sh(v.slice(0,3),.99+g[j*w+i]*.02),v[3]]}};
face.flush=true;
/** Her neck stands a shade darker than the face, darkest right under the jaw. */
const throat=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const t=f=='up'||f=='down'?0:y/h;let k=t<.3?.52:t<.45?.6:.71;if(f=='east'||f=='west')k*=.86;return[...sh(SKIN,k*LIGHT*1.12*(.98+g[y*w+x]*.04)),1]}};
/** The thin black veil, painted on its inner side, which lies against her hair until it comes forward: her features as a shadow through it. */
const gauze=(f,w,h,r,c)=>{const g=noise(w,h,r);return(i,j)=>{const fold=(i%4==0?1.5:i%4==2?.7:1)*(.9+g[j*w+i]*.2),base=sh([20,14,24],fold);if(f!='north')return[...base,0];
 const x=c.from[0]+c.size[0]*(1-(i+.5)/w),y=c.from[1]+c.size[1]*(1-(j+.5)/h)-CHIN;if(y<0||y>12.4||Math.abs(x)>4.3-Math.max(0,2.4-y))return[...base,0];
 const v=facePaint(x,y),eye=v[0]>150&&v[1]<60;if(eye)return[150,28,40,1];return[...mix(base,v.slice(0,3),.2),0]}};
/** Long black hair: fine strands with a violet-grey sheen that breaks, tips thinning out. */
const hair=(f,w,h,r)=>{const col=[...Array(w)].map(()=>r()),ph=[...Array(w)].map(()=>r()*9);return(x,y)=>{let c=mix([16,11,18],[40,29,44],col[x]);const t=Math.sin(y*.23+ph[x]*.3+x*.4);if(t>.82&&col[x]>.35)c=mix(c,[106,88,112],col[x]*.8);
 if(col[x]<.16)c=[8,5,10];return[...c,0]}};
/** The bodice: dark brocade with bone embroidery, mirrored about the breastbone: ribs that curl like vines. */
const bodice=(from,to)=>(f,w,h,r,c)=>{const base=robe()(f,w,h,r);if(f!='north')return base;return(i,j)=>{const a=Math.abs(c.from[0]+c.size[0]*(1-(i+.5)/w)-1),y=c.from[1]+c.size[1]*(1-(j+.5)/h);
 const rib=((y+a*a*.11+a*.15)%2.9+2.9)%2.9;if(a<.3)return[112,106,116,0];if(y>to-.6||y<from+.6)return[132,128,138,0];if(rib<.55&&a<6.2-(to-y)*.08)return[...sh([172,158,130],1-a*.05),0];
 if(rib<1&&a>2&&a<2.7)return[150,136,112,0];return sh(base(i,j).slice(0,3),.95).concat(0)}};
/** The underskirt that glows from within: red light through thin folds, strongest at the water. */
const ember=(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4);return(x,y)=>{const t=y/h,fold=[1.15,.85,.45,.7][(x+o)%4];let c=mix([58,8,22],[206,38,48],t*t);if((x+o)%4==0&&t>.55&&g[y*w+x]>.5)c=[238,92,70];
 const v=sh(c,fold*(.92+g[y*w+x]*.16));return[...v,f=='north'&&v[0]>62?1:0]}};

/** light: how bright her skin is, for comparing. */
export function build(light=.55){
LIGHT=light;
const m=new Model('morwenna',512,640,81);
m.bone('root',null,[0,0,0]).bone('pool','root',[0,0,0]);
box(m,'pool',[0,.3,17],[96,1,128],water);
for(let i=0;i<3;i++){m.bone('ripple_'+i,'pool',[0,1.4,2]);box(m,'ripple_'+i,[0,.9,2],[86,1,66],ripple)}
// ---- the gown: close at the waist, falling over the hips, and widening only toward the water. Open in front over the
// glowing underskirt. Her weight rests to one side, so the hips sit a little off the middle.
m.bone('body','root',[0,58,2]);
box(m,'body',[0,13,2],[18,26,12],robe());box(m,'body',[1,34,2],[11,20,7],robe());box(m,'body',[1.5,51,2],[9,18,6],robe());
const TIERS=[['skirt_top',10,0,4.6,61,9.5,40,7,1.6],['skirt_mid',12,0,9,43,14,20,8,1],['skirt_low',15,0,13,23,30,1,11,.3]];
for(const[name,n,off,ra,ya,rb,yb,w,cx]of TIERS){
 m.bone(name,'body',[cx,ya,2]);for(let i=0;i<n;i++){const th=off+i*360/n,front=Math.cos(th*R)>.88;if(front&&name!='skirt_top')continue;const mat=rim(robe(name=='skirt_low'?1:(i%2)));
  const far=rb*(.95+.1*((i*7)%5)/4),low=yb+(name=='skirt_low'?(i*5)%3:0),cloth=mat,o={t:1+(i%3==0),cx};
  if(name=='skirt_top')slab(m,name,th,ra,ya,far,low,w,cloth,o);else strip(m,name+'_'+i,name,th,ra,ya,far,low,w,cloth,o)}}
m.bone('rose','body',[1,34,-6]);
for(const[th,w,y0,r0,y1,r1]of[[0,7,45,8,22,12],[-11,5,24,12,1,25],[11,5,24,12,1,25],[0,7,23,11.5,1,24]])slab(m,'rose',th,r0,y0,r1,y1,w,ember,{cx:.8});
for(const s of[-1,1]){const p=[[1+s*2.5,58,-3],[1+s*4.5,44,-6],[1+s*5.5,22,-9],[s*10,2,-18.5]];p.slice(1).forEach((q,i)=>strut(m,'body',p[i],q,i<1?1:2,i==1?silver:bone))}
// skulls caught in the hem
for(const[i,[x,y,z,s,a]]of[[-15,7,-17,6,20],[16,7,-16,5,-24],[-23,5,-8,5,50],[22,5,-9,5,-52],[-23,4,12,5,110],[7,3,-21,4,-8]].entries())box(m,'skirt_low',[x,y,z],[s,s,s-1],skull,{rot:[0,a,(i%3-1)*9]});
m.bone('roots','root',[0,6,0]);
for(const[i,deg]of[28,66,108,-38,-78,-118].entries()){const a=deg*R,p=(r,y,j=0)=>[Math.sin(a+j)*r,y,2-Math.cos(a+j)*r*.8],k=34+(i*7)%9;
 strut(m,'roots',p(24,9),p(k,2.5,.06),3-(i%2),i%4==1?bone:root);strut(m,'roots',p(k,2.5,.06),p(k+9,.8,-.09),1,i%4==1?bone:root)}
// ---- behind her: the train that trails over the pool, with what it has dragged along
m.bone('train','root',[0,14,22]).bone('train_2','train',[0,4,38]).bone('train_3','train_2',[0,2,52]);
box(m,'train',[0,9,27],[20,2,18],rim(robe(1)),{rot:[26,0,0]});box(m,'train_2',[-2,3,44],[17,2,17],rim(robe()),{rot:[9,-8,0]});box(m,'train_3',[-5,1.6,58],[11,1,14],rim(robe(1)),{rot:[2,-18,0]});
for(const[n,x,z,w,d,a]of[['train',9,33,6,19,22],['train',-10,32,6,17,-28],['train_2',7,48,4,17,14],['train_3',-11,66,3,13,-34],['train_3',-1,67,4,10,8]])box(m,n,[x,1.4,z],[w,1,d],robe(),{rot:[0,a,0]});
for(const[i,[z,y]]of[[30,12],[35,8.4],[40,5.2],[46,4],[52,3.2],[58,2.8]].entries()){const n=i<2?'train':i<4?'train_2':'train_3',x=-i*1.1,k=1-i*.08,tilt=i<3?30:4;
 hb(m,n,[x,y,z],[3*k,2.4*k,3.4*k],bone,{rot:[tilt,-i*6,0]});hb(m,n,[x,y+1.8*k,z],[1,2.6*k,1.4],bone,{rot:[tilt-16,-i*6,0]});
 for(const s of[-1,1])hb(m,n,[x+s*2.4*k,y-.2,z+.4],[3*k,1,1],bone,{rot:[0,-i*6-s*14,-s*14]})}
box(m,'train_2',[9,4,45],[6,6,5],skull,{rot:[0,150,12]});box(m,'train_3',[-10,3,60],[5,5,4],skull,{rot:[0,-140,-18]});
// ---- the woman: a waist, a fitted bodice closed up to the throat, sloping shoulders
m.bone('chest','body',[1,60,2],[0,-7,2.5]);
hb(m,'chest',[1,61.5,1.6],[8.4,5,5.6],bodice(59,64),{hd:2});
hb(m,'chest',[1,66.5,1.4],[10.4,6,6.2],bodice(63.5,69.5),{hd:2});
hb(m,'chest',[1,73,1.2],[13.6,8,7],bodice(69,77),{hd:2});
hb(m,'chest',[1,78,1.4],[14.6,3,6],bodice(76.5,79.5),{hd:2});
for(const s of[-1,1]){hb(m,'chest',[1+s*5.6,79.8,1.6],[8.4,2.6,5.4],rim(robe()),{hd:2,rot:[0,0,-s*17]});hb(m,'chest',[1+s*9,77,1.6],[4.6,5,5.6],rim(robe(1)),{hd:2,rot:[0,0,s*14]});
 hb(m,'chest',[1+s*3.4,81.4,-.4],[4.6,.8,.8],silver,{hd:2,rot:[0,s*18,s*16]})}
hb(m,'chest',[1,60.2,1.6],[9.2,1.4,6.4],silver,{hd:2,rot:[0,0,-4]});
hb(m,'chest',[1,76,-2.7],[1.8,3,.8],lancet(1,0),{hd:3});
// ---- arms as in a blessing: open, a little lowered, palms to the front. Sleeves to the elbow, then bare forearms.
for(const[n,s,el,wr]of[['left',-1,[-17,62,.5],[-28,55,-4]],['right',1,[19,61.5,1],[29.5,51,-3]]]){
 const sh_=[1+s*9.5,77.5,1.6],W=(dx,dy,dz=0)=>[wr[0]+s*dx,wr[1]+dy,wr[2]+dz],mixp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
 m.bone('arm_'+n,'chest',sh_).bone('forearm_'+n,'arm_'+n,el).bone('hand_'+n,'forearm_'+n,wr).bone('sleeve_'+n,'forearm_'+n,el).bone('hand_'+n+'_fine','hand_'+n,wr);
 bar(m,'arm_'+n,sh_,mixp(sh_,el,.6),4.4,rim(robe()));bar(m,'arm_'+n,mixp(sh_,el,.5),el,3.6,rim(robe(1)));
 bar(m,'forearm_'+n,el,mixp(el,wr,.42),3,skin,{hd:3,d:2.8});bar(m,'forearm_'+n,mixp(el,wr,.38),mixp(el,wr,.72),2.6,skin,{hd:3,d:2.3});bar(m,'forearm_'+n,mixp(el,wr,.68),wr,2.1,skin,{hd:3,d:1.8});
 bar(m,'forearm_'+n,mixp(el,wr,.86),mixp(el,wr,.96),2.8,silver);
 // the open sleeve falls from the elbow, behind the forearm
 bar(m,'sleeve_'+n,mixp(sh_,el,.82),mixp(el,wr,.14),4.4,rimAll(robe(1)),{hd:1});
 for(const[t,w,h,z]of[[-.05,6,17,2.4],[.2,5,23,2],[.4,4,14,1.6]]){const p=mixp(el,wr,t);hb(m,'sleeve_'+n,[p[0],p[1]-h/2+.5,p[2]+z],[w,h,.8],rimAll(robe(t>.1?1:0)),{hd:1,rot:[0,0,s*(t-.2)*9]})}
 // the hand: palm, four fingers that rest a little curled, the thumb apart and above
 const d=[s*.86,-.51,0],up=[s*.51,.86,0],P=(l,o,z=0)=>wr.map((v,i)=>v+d[i]*l+up[i]*o+[0,0,z][i]);
 bar(m,'hand_'+n,P(0,0),P(3.6,0,-.3),3.3,skin,{hd:3,d:1.3});
 for(const[o,l,bend,spread]of[[1.25,4.4,-.9,.9],[.42,5,-1.1,.25],[-.42,4.6,-1.5,-.35],[-1.25,3.6,-1.8,-1.1]]){const a=P(3.3,o,-.3),b=P(3.3+l*.6,o+spread*.6,-.3+bend*.35),c=P(3.3+l,o+spread,-.3+bend*1.3);
  bar(m,'hand_'+n+'_fine',a,b,.85,skin,{hd:3});bar(m,'hand_'+n+'_fine',b,c,.65,skin,{hd:3})}
 bar(m,'hand_'+n+'_fine',P(.8,1.2,-.4),P(2.6,3,-1.2),1.1,skin,{hd:3});bar(m,'hand_'+n+'_fine',P(2.6,3,-1.2),P(4.4,3.4,-1.8),.8,skin,{hd:3});
 m.bone('muzzle_'+n,'hand_'+n,P(3.2,0,-2.4))}
// ---- head: forehead, eyes set back, cheekbones, a narrow jaw and chin, a slim nose. A little bowed and tilted.
m.bone('neck','chest',[1,79,2],[-3,0,-3]).bone('head','neck',[1,84,2],[-6,9,-7]);
hb(m,'neck',[1,83.1,1.8],[2.8,8.2,2.6],throat,{hd:3});
hb(m,'neck',[1,79.8,1.8],[4.8,1.8,4.4],silver,{hd:2});
const F=(y0,y1,w,z,d=2)=>hb(m,'head',[0,CHIN+(y0+y1)/2,z+d/2],[w,y1-y0,d],face,{hd:4});
// the face is painted about x=0; the finished head is moved over the neck at the end
F(9,12.4,8.2,-1.3,3);F(5,9,8.5,-1.38,3);F(.7,5.2,2,-1.36,2.6);
// the jaw: one straight line on each side from the cheekbone down to a small chin
for(const s of[-1,1])hb(m,'head',[s*1.56,CHIN+3.63,-1.34+(s<0?.01:0)+1.3],[2.6,5.36,2.6],face,{hd:4,rot:[0,0,-s*36.7]});
F(5.2,7.6,.7,-1.9,.7);F(5,5.8,1.05,-2.05,.9);
hb(m,'head',[0,CHIN+7.6,4.3],[9.4,11,5.4],hair,{hd:2});hb(m,'head',[0,CHIN+12.8,2.6],[8.6,1.8,7.6],hair,{hd:2});
// hair parted in the middle: two sweeps off the forehead, curtains beside the face
for(const s of[-1,1]){
 hb(m,'head',[s*2.5,CHIN+11.9,-1.5],[5.4,1.7,1],hair,{hd:3,rot:[0,0,-s*19]});hb(m,'head',[s*4.3,CHIN+10.2,-.6],[1.7,3.6,1.4],hair,{hd:3,rot:[0,0,-s*9]});
 hb(m,'head',[s*4.9,CHIN+6,3.4],[1.6,12,3],hair,{hd:2,rot:[0,0,s*2]});
 // long strands over the shoulders, down the front
 const n='hair_'+(s<0?'left':'right');m.bone(n,'head',[s*4.6,CHIN+9,1]).bone(n+'_2',n,[s*7,80,-1]);
 for(const[pts,w]of[[[[4.8,CHIN+8,2],[5.6,CHIN-1,.8],[7.6,79,-2.4],[7.8,70,-3.6],[6.8,62,-3.4]],3],[[[5,CHIN+7,3],[7.4,CHIN-2,2.4],[10.2,77,-1],[10.6,66,-1.6],[11.8+(s<0?1:0),57,-.8]],2.2],[[[4.6,CHIN+2,1.6],[4.8,81,-2.6],[5.2,73,-3.8],[4.4,67,-3.4]],1.4]]){
  const P=pts.map(([x,y,z])=>[x*s,y,z]);P.slice(1).forEach((q,i)=>bar(m,i<2?n:n+'_2',P[i],q,w*(1-i*.17),hair,{d:1}))}}
// two thin loose strands over the edge of forehead and cheeks, so that the face has no hard edge
for(const[s,p]of[[-1,[[1,12.4],[3.3,10.2],[3.9,7],[3.5,3.6],[4.2,.4]]],[1,[[1.6,12.3],[3.9,9.6],[4.1,6.4],[4.6,3],[4.1,-1]]]]){
 const P=p.map(([x,y],i)=>[x*s,CHIN+y,-1.75-(i==1||i==2?.25:0)]);P.slice(1).forEach((q,i)=>bar(m,'head',P[i],q,.42-i*.05,hair,{hd:3,d:.3}))}
m.bone('hair_back','head',[0,CHIN+8,6]).bone('hair_back_2','hair_back',[0,74,9]);
for(const[x,l,w]of[[-5,62,4],[-1.8,54,4.4],[1.8,58,4.4],[5,66,4]]){const a=[x*.8,CHIN+9,6],b=[x*1.6,79,8.4],c=[x*2,l,9.2+Math.abs(x)*.2];bar(m,'hair_back',a,b,w,hair,{d:1.6});bar(m,'hair_back_2',b,c,w*.8,hair,{d:1})}
// ---- the outer strands rise and harden into thorn branches: hair first, black wood after
m.bone('crown','head',[0,CHIN+11,3]).bone('crown_fine','crown',[0,CHIN+11,3]);
const tips={};
for(const s of[-1,1])for(const[i,[p,q,t]]of[[[9,103,3],[14,112,0],[13,120,1]],[[12,99,6],[22,106,9],[29,115,8]],[[13,94,3],[25,97,-1],[37,104,-2]],[[11,90,7],[21,88,11],[31,92,12]]].entries()){
 const a=[s*3.8,CHIN+11-i*2,4],P=p.map((v,k)=>k?v:v*s),Q=q.map((v,k)=>k?v:v*s+(i==1&&s>0?2:0)),T=t.map((v,k)=>k?v:v*s);if(s>0){Q[1]-=i%2*2;T[1]+=i==2?3:-(i%2)*3}
 bar(m,'crown',a,P,2,hair,{d:1.4});bar(m,'crown',P,Q,1.3,thorn);bar(m,'crown',Q,T,.8,thorn);tips[i+','+s]=Q;
 const tw=(o,d)=>bar(m,'crown_fine',o,o.map((v,k)=>v+d[k]),.6,thorn);tw(P,[s*1,7-i*2,-2]);tw(Q,[s*(5-i),4-i*3,2])}
// a slim circlet with fine silver spires, and one drop of red glass above the parting
hb(m,'crown',[0,CHIN+12.9,-.9],[8.4,.9,1],silver,{hd:3});
for(const[x,h]of[[-3.4,3],[-1.8,5],[0,8],[1.8,5],[3.4,3]])bar(m,'crown',[x,CHIN+13,-.8],[x*1.25,CHIN+13+h,-.4],.7,silver,{hd:3});
hb(m,'crown',[0,CHIN+12.2,-1.9],[1,2,.6],lancet(1,0),{hd:3});
// lanterns on chains from the branches. flame_<n> is the burning glass: scaled away, the dark glass inside it is left.
for(const[i,[k,l]]of[['1,-1',17],['2,-1',9],['3,-1',5],['1,1',8],['2,1',20],['3,1',12]].entries()){const[x,y,z]=tips[k],n='lantern_'+i,b=y-l-1;m.bone(n,'crown',[x,y,z]).bone('flame_'+i,n,[x,b,z]);
 hb(m,n,[x,y-l/2,z],[.8,l,.8],links,{hd:2});
 box(m,n,[x,b,z],[2,3,2],ash,{});m.bones.find(q=>q.name==n).cubes.at(-1).inflate=-.15;
 box(m,'flame_'+i,[x,b,z],[2,3,2],flame);box(m,n,[x,b+2,z],[3,1,3],silver,{rot:[0,45,0]});hb(m,n,[x,b-2,z],[1.6,.8,1.6],silver,{hd:2,rot:[0,45,0]})}
// a thin black veil. At rest it hangs behind her hair; in her protected state it comes forward before her face.
m.bone('veil','head',[0,CHIN+13,3.5]);
for(const[x,w,l]of[[-4.5,2,19],[-2.5,2,17],[0,3,18],[2.5,2,16.5],[4.5,2,20]])hb(m,'veil',[x,CHIN+13-l/2,9.4],[w,l,.3],gauze,{hd:3});
hb(m,'veil',[0,CHIN+13,9.4],[11,1,.6],silver,{hd:2});
// ---- the black sun, far behind her and tipped back. It is on the root, so that it can leave her.
m.bone('eclipse','root',[1,108,24],[16,0,0]);
box(m,'eclipse',[1,108,24],[36,36,1],disc);
m.bone('sun_corona','eclipse',[1,108,24]);box(m,'sun_corona',[1,108,23.2],[42,42,1],corona);
m.bone('muzzle_sun','eclipse',[1,108,21]);
m.bone('muzzle_mouth','head',[0,CHIN+3.4,-4]);
// ---- the drowned: hands that reach up out of the pool, each on a bone of its own
m.bone('hands','root',[0,0,0]);
HANDS.forEach((p,i)=>drowned(m,'drowned_'+i,'hands',p,i));
// ---- the faithful: people on their knees in the water, cloaked and hooded, bowed to her. Each bends at the waist
// (faithful_<n>_top) and again at the neck (faithful_<n>_head), so they can bow deeper or look up.
if(FAITHFUL)[[-42,-13,1],[-32,-31,.85],[40,-19,1.1]].forEach(([x,z,k],i)=>faithful(m,'faithful_'+i,[x,z],k,Math.atan2(x,z)/R));
for(const b of m.bones)for(const c of b.cubes)c.name=b.name;
animate(m);
m.pack();
// everything that hangs on the head moves one to the side, over the neck
const onHead=b=>b&&(b.name=='head'||onHead(m.bones.find(q=>q.name==b.parent)));
for(const b of m.bones.filter(onHead)){if(b.name!='head')b.pivot=[b.pivot[0]+1,b.pivot[1],b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0]+1,c.from[1],c.from[2]];c.pivot=[c.pivot[0]+1,c.pivot[1],c.pivot[2]]}}
return m}

/** The geo of the model, with room around it, so that the game does not stop drawing her at the edge of the screen. */
export function geo(m,width,height){const o=m.geo();Object.assign(o['minecraft:geometry'][0].description,{visible_bounds_width:width,visible_bounds_height:height,visible_bounds_offset:[0,height/2,0]});return o}
/** Some of her bones on their own, moved to the middle, sharing her texture: for a hand or a pool that comes up
 * somewhere else in the arena. list: [bone, new name, new parent, offset]. */
export function part(m,id,list){const P=Object.assign(Object.create(Model.prototype),{id,tw:m.tw,th:m.th,tex:m.tex,glow:m.glow,bones:[{name:'root',parent:null,pivot:[0,0,0],rotation:[0,0,0],cubes:[]}]});
 for(const[from,name,parent,off]of list){const b=m.bones.find(q=>q.name==from),mv=p=>p.map((v,i)=>v+off[i]);
  P.bones.push({name,parent,pivot:mv(b.pivot),rotation:b.rotation,cubes:b.cubes.map(c=>({...c,from:mv(c.from),pivot:mv(c.pivot)}))})}return P}
export function parts(m){const[x,z]=HANDS[2],hand=part(m,'morwenna_hand',[['ripple_0','ripple','root',[0,0,-2]],['drowned_2','hand','root',[-x,0,-z]]]);
 // the puddle around a single hand is the ring, small
 for(const c of hand.bones[1].cubes){c.from=[c.from[0]*.25,c.from[1],c.from[2]*.34];c.size=[22,1,22];c.from=[-11,c.from[1],-11];c.pivot=[0,c.pivot[1],0]}
 hand.bones[1].pivot=[0,hand.bones[1].pivot[1],0];
 const pool=part(m,'morwenna_pool',[['pool','pool','root',[0,0,0]],['ripple_0','ripple_0','pool',[0,0,0]],['ripple_1','ripple_1','pool',[0,0,0]],['ripple_2','ripple_2','pool',[0,0,0]]]);
 return{hand,pool}}

if(import.meta.url==pathToFileURL(process.argv[1]).href){
 const m=build(),assets=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 const w=(f,d)=>{fs.mkdirSync(assets+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(assets+f,typeof d==='string'&&!d.endsWith('\n')?d+'\n':d)};
 const{hand,pool}=parts(m);
 for(const[id,model,W,H]of[['morwenna',m,9,9],['morwenna_hand',hand,2,3],['morwenna_pool',pool,9,1]]){
  w(`geo/entity/${id}.geo.json`,JSON.stringify(geo(model,W,H)));
  const anims=Object.assign(Object.create(Model.prototype),model,{anims:model==m?m.anims:m.partAnims[id]});
  w(`animations/entity/${id}.animation.json`,JSON.stringify(anims.gecko()))}
 w('textures/entity/morwenna.png',png(m.tw,m.th,m.tex));w('textures/entity/morwenna_glowmask.png',png(m.tw,m.th,m.glow));
 fs.writeFileSync(new URL('../morwenna.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
