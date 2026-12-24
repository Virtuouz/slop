// Concept model of the Lady of the Nether (key nether_lady): a mass in a drowned cathedral. A tall dark woman with an
// ash-grey face that two bone shutters can hide, narrow in neck, shoulders and waist, under a crown of thorns that
// reaches to every side around a black sun. Her robe runs into a black pool from which the drowned reach up.
// node nether_lady.mjs writes drafts/new_bosses/nether_lady/; node nether_lady_sheet.mjs <dir> draws the sheets.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{png}from'./lib.mjs';import{Model,sh,mix,wave}from'./kit.mjs';
import{strut}from'./nether_lady_lib.mjs';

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
export const thorn=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=x==0?[86,74,80]:[30,24,30];if((y+x*2)%5==0)c=sh(c,1.7);if((y+x)%7==3)c=sh(c,.5);return[...sh(c,.85+g[y*w+x]*.3),0]}};
export const root=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=(x+Math.floor(y/3))%2?[58,46,44]:[24,19,22];if(g[y*w+x]>.93)c=[132,120,100];return[...sh(c,.85+g[y*w+x]*.3),0]}};
/** A skull face painted on the front, plain bone on the other sides. */
export const skull=(f,w,h,r)=>{const b=bone(f,w,h,r);if(f!='north')return b;return(x,y)=>{const u=Math.min(x,w-1-x);if((y==2||y==3)&&u>=1&&u<w/2-.5)return[12,8,12,0];if(y==h-3&&u>=w/2-1)return[30,20,20,0];
 if(y==h-1)return x%2?[40,30,30,0]:[190,180,152,0];return b(x,y)}};
const PANES=[[196,34,52],[142,18,44],[232,78,70],[108,14,52],[210,52,96]];
const LEAD=[20,14,20,0];
/** A lancet window: a pointed arch of old silver, mullions, and panes of red light. k: how strongly it burns. */
export const lancet=(k=.8,frame=1)=>(f,w,h,r)=>{const s=silver(f,w,h,r),seed=Math.floor(r()*5),lum=noise(w,h,r);if(f!='north')return s;return(x,y)=>{const u=Math.min(x,w-1-x),arch=Math.max(0,Math.round(w/2-1-y));
 if(u<arch)return[...sh([30,24,32],1+(x%2)*.4),0];if(frame&&(u==arch||y==h-1))return s(x,y);const m=(w-1)/2;
 if(Math.abs(x-m)<.6&&w>4&&y>w/2)return LEAD;if(y%4==3)return LEAD;if((x+y)%4==0&&y<w/2+1)return LEAD;
 const c=PANES[(seed+Math.floor(y/4)*2+(x>m?1:0))%5];return[...sh(c,.75+lum[y*w+x]*.4),k]}};
/** A rose window: a silver wheel, spokes, red panes. */
export const rose=(k=.9)=>(f,w,h,r)=>{const s=silver(f,w,h,r),g=noise(w,h,r);if(f!='north')return s;return(x,y)=>{const dx=x-(w-1)/2,dy=y-(h-1)/2,d=Math.hypot(dx,dy)/(w/2),a=(Math.atan2(dy,dx)/Math.PI+1)*4;
 if(d>1.08)return[22,17,24,0];if(d>.82)return s(x,y);if(d<.2)return[255,150,120,k];if(d>.42&&d<.55)return LEAD;if(Math.abs(a-Math.round(a))<.17)return LEAD;return[...sh(PANES[Math.round(a)%2?0:3],(d>.5?1:1.35)+g[y*w+x]*.2),k]}};
/** Black water: ripple lines and broken red reflections of the windows. */
export const water=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{if(f!='up')return[10,8,12,0];const dx=x-w/2,dy=y-h/2,d=Math.hypot(dx,dy);
 let c=[12,10,16];if(Math.floor(d+Math.sin(Math.atan2(dy,dx)*5)*1.5)%7==0)c=[44,38,52];const col=Math.abs(dx);if(((col>6&&col<9)||(col>17&&col<19)||col<1.5)&&dy<0&&y%3!=0&&g[y*w+x]>.3)return[...sh([128,24,44],.7+g[y*w+x]*.5),.35];
 if(g[y*w+x]>.985)c=[110,104,120];return[...c,0]}};
const pale=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=mix([150,146,148],[108,104,112],g[y*w+x]);if(y==0)c=sh(c,1.2);if(y==h-1&&h>1)c=sh(c,.6);if((x+y*3)%11==0)c=sh(c,.7);if(f=='down')c=sh(c,.55);return[...c,0]}};
/** A head of the congregation: smooth, without a face. */
const smooth=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let k=1.18-.5*y/h;if(x==0)k*=1.12;if(x==w-1)k*=.68;if(f=='up')k=1.25;if(f=='down')k=.5;return[...sh([136,130,134],k*(.95+g[y*w+x]*.1)),0]}};
// ---- her face: long, ash grey, drawn pixel by pixel. #: black, e: eye dimly red from within, l: lit bone of the
// cheek, d: hollow, s: shadow of the brow.
const ASH=[158,150,154];
const FACE={'#':[14,8,14,0],e:[226,48,52,.85],r:[112,22,34,.5],l:[194,186,188,0],d:[92,82,94,0],s:[62,52,64,0]};
const face=rows=>(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const c=f=='north'&&FACE[rows[y]?.[x]];if(c)return c;let k=.95+g[y*w+x]*.09;if(f!='north')k*=.72;if(x==0||x==w-1)k*=.84;return[...sh(ASH,k),0]}};
const upper=face(['...........',
                  '....lll....',
                  '...........',
                  '.ssss.ssss.',
                  's###s.s###s',
                  '..er#.#re..',
                  '..#.....#..',
                  'll#.....#ll',
                  'd.#l...l#.d',
                  'dd#.....#dd',
                  'ddd.....ddd',
                  'dd.......dd']);
const lower=face(['d.......d',
                  'd..d.d..d',
                  '..#####..',
                  '...###...',
                  'd.......d']);
/** A tear in the cloth with red light behind it: ragged edges, a lead line or two still across it. */
const wound=(k=.85)=>(f,w,h,r)=>{const base=robe()(f,w,h,r),seed=Math.floor(r()*5);if(f!='north')return base;
 const mid=[],half=[];let m=(w-1)/2;for(let y=0;y<h;y++){const t=Math.sin((y+.5)/h*Math.PI);m=Math.max(1,Math.min(w-2,m+(r()-.5)*1.4));mid[y]=m;half[y]=t*w*.42+(r()-.5)*.9}
 return(x,y)=>{const d=Math.abs(x-mid[y])-half[y];if(d>.6)return base(x,y);if(d>-.2)return[10,5,10,0];if(y%5==3||(x+y)%7==0)return LEAD;
  return[...sh(PANES[(seed+Math.floor(y/3))%5],d<-1.2?1.15:.75),k]}};
/** A thin edge of red light along one side and the top, so that she does not vanish at night. */
const rim=(mat,glow=.45)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);if(v[3]||f=='down')return v;if(w==1||h==1)return f=='north'?[...mix(v.slice(0,3),[150,34,52],.16),glow*.6]:v;if(!(x==0||(y==0&&h>2&&w>2)))return v;return[...mix(v.slice(0,3),[150,34,52],.42),glow]}};
const black=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...sh([14,10,16],.7+g[y*w+x]*.8),0]};
const cord=(f,w,h,r)=>(x,y)=>[...((y+x)%3==0?[60,50,62]:[20,15,22]),0];
const corona=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...sh(PANES[g[y*w+x]>.6?2:0],.8+g[y*w+x]*.4),1]};
const flame=(f,w,h,r)=>(x,y)=>[...(y<h/2?[255,196,160]:[226,70,80]),1];

// ---- helpers
const box=(m,b,c,s,mat,o)=>m.cube(b,c.map((v,i)=>v-s[i]/2),s,mat,o);
/** A slab of cloth on a ring around her: from radius ra at height ya to radius rb at height yb. th in degrees, 0 = front. */
function slab(m,bone_,th,ra,ya,rb,yb,w,mat,{t=1,cz=2,squash=.72}={}){const s=Math.sin(th*R),c=Math.cos(th*R),k=Math.hypot(s,c*squash),r=(ra+rb)/2*k,len=Math.round(Math.hypot((rb-ra)*k,ya-yb));
 const tilt=Math.atan2((rb-ra)*k,ya-yb)/R,dir=Math.atan2(s,c*squash)/R;box(m,bone_,[Math.sin(dir*R)*r,(ya+yb)/2,cz-Math.cos(dir*R)*r],[w,len,t],mat,{rot:[tilt,-dir,0]})}

export function build(){
const m=new Model('nether_lady',512,512,81);
m.bone('root',null,[0,0,0]).bone('pool','root',[0,0,0]);
// the pool: two crossed slabs read as a round black mere
box(m,'pool',[0,.3,0],[92,1,64],water);box(m,'pool',[0,.25,0],[70,1,88],water);box(m,'pool',[-3,.2,54],[46,1,50],water);
// ---- the robe: three tiers that widen into the water from a narrow waist. Nobody sees where she ends.
m.bone('body','root',[0,40,2]);
box(m,'body',[0,15,2],[14,30,10],robe());box(m,'body',[0,38,2],[9,18,7],robe());
const TIERS=[['skirt_low',13,12,16,18,31,1,11],['skirt_mid',10,0,9,41,21,9,9],['skirt_top',8,22.5,4.5,49,12,27,6]];
for(const[name,n,off,ra,ya,rb,yb,w]of TIERS){
 m.bone(name,'body',[0,ya,2]);for(let i=0;i<n;i++){const th=off+i*360/n,front=Math.cos(th*R)>.9,mat=robe(name=='skirt_low'?1:(i%2));
  slab(m,name,th,ra,ya,rb*(.94+.12*((i*7)%5)/4),front?yb+3:yb+(i*5)%4,w,Math.cos(th*R)<.45?rim(mat):mat,{t:1+(i%3==0)})}}
// the windows have shrunk to wounds torn into the cloth, with the light behind them
for(const[tier,th,y,w,h,k]of[[1,3,31,7,15,.9],[0,-27,19,5,11,.75],[2,24,38,4,9,.7],[0,38,13,4,8,.6],[1,-44,23,3,7,.6]]){
 const[name,,,ra,ya,rb,yb]=TIERS[tier],at=v=>ra+(rb-ra)*(ya-v)/(ya-yb);slab(m,name,th,at(y+h/2)+1.6,y+h/2,at(y-h/2)+1.6,y-h/2,w,wound(k))}
// skulls caught in the hem
for(const[i,[x,y,z,s,a]]of[[1,14,-18,7,0],[-13,9,-18,5,18],[14,8,-17,5,-22],[-23,6,-10,6,48],[22,5,-11,5,-52],[-24,4,12,5,110]].entries())
 box(m,'skirt_low',[x,y,z],[s,s,s-1],skull,{rot:[0,a,(i%3-1)*9]});
// roots that crawl out of the hem into the water
m.bone('roots','root',[0,6,0]);
for(const[i,deg]of[20,62,104,-30,-74,-118].entries()){const a=deg*R,p=(r,y,j=0)=>[Math.sin(a+j)*r,y,2-Math.cos(a+j)*r*.8],k=33+(i*7)%9;
 strut(m,'roots',p(22,12),p(k,3,.06),3-(i%2),i%4==1?bone:root);strut(m,'roots',p(k,3,.06),p(k+9,.8,-.09),1,i%4==1?bone:root)}
// ---- behind her: a mantle from the shoulders and a train that trails far over the pool, with what it has dragged along
m.bone('mantle','body',[0,65,6]).bone('train','root',[0,14,22]).bone('train_2','train',[0,4,38]).bone('train_3','train_2',[0,2,52]);
for(const[x,w,ex,ey,ez]of[[0,9,1,13,25],[-5,5,-13,6,23],[5,5,11,18,21]]){strut(m,'mantle',[x,65,6],[x*1.6,42,15],w,rim(robe(1)));box(m,'mantle',[x*1.6,42,15],[w,3,w],robe());strut(m,'mantle',[x*1.6,42,15],[ex,ey,ez],w-1,rim(robe()))}
box(m,'train',[0,9,27],[20,2,18],rim(robe(1)),{rot:[26,0,0]});box(m,'train_2',[-2,3,44],[17,2,17],rim(robe()),{rot:[9,-8,0]});box(m,'train_3',[-5,1.6,58],[11,1,14],rim(robe(1)),{rot:[2,-18,0]});
for(const[n,x,z,w,d,a]of[['train',9,33,6,19,22],['train',-10,32,6,17,-28],['train_2',7,48,4,17,14],['train_3',-11,66,3,13,-34],['train_3',-1,67,4,10,8]])box(m,n,[x,1.4,z],[w,1,d],robe(),{rot:[0,a,0]});
// a spine and ribs that the train drags, and two skulls
for(let i=0;i<6;i++){const z=24+i*7,x=Math.sin(i*.9)*3-i*.8,y=Math.max(3,17-i*3.4),n=i<2?'train':i<4?'train_2':'train_3';box(m,n,[x,y,z],[3,3,4],bone,{rot:[i<4?22:0,-i*6,0]});
 if(i<4)for(const s of[-1,1]){strut(m,n,[x+s,y,z],[x+s*(9-i),y+2-i*.3,z+2],1,bone);strut(m,n,[x+s*(9-i),y+2-i*.3,z+2],[x+s*(12-i),1,z+4],1,bone)}}
box(m,'train_2',[9,4,45],[6,6,5],skull,{rot:[0,150,12]});box(m,'train_3',[-10,3,60],[5,5,4],skull,{rot:[0,-140,-18]});
for(const[n,a,b]of[['train',[7,8,30],[24,1,46]],['train_2',[-7,4,46],[-25,1,55]],['train_3',[-5,2,62],[6,.8,76]]])strut(m,n,a,b,2,root);
// ---- the figure: a waist, a narrow breast, narrow shoulders, covered up to the throat
m.bone('chest','body',[0,50,2]);
box(m,'chest',[0,49,2],[8,8,6],robe());box(m,'chest',[0,48,2],[9,2,7],silver,{rot:[0,0,5]});box(m,'chest',[0,56,2],[10,8,7],robe());box(m,'chest',[0,63,2],[13,7,7],rim(robe(1)));
m.bone('rose','chest',[0,58,-2]);box(m,'rose',[0,58,-2],[5,10,1],wound(1));
for(const s of[-1,1]){
 for(const[y,l]of[[65,7],[55,5]]){strut(m,'chest',[s,y-4,-2.5],[s*l,y,-2],1,bone);strut(m,'chest',[s*l,y,-2],[s*(l+1),y+4,1],1,bone)}
 for(let i=0;i<2;i++)strut(m,'chest',[s*(2+i*2),66,5],[s*(6+i*5),82-i*5+(s<0?3:0),9+i*2],2-i,i?silver:thorn)}
// ---- arms: thin, open, one raised higher than the other. Long sleeves that fall from them.
for(const[n,s,el,wr]of[['left',-1,[-22,63,0],[-37,73,-7]],['right',1,[23,56,0],[39,54,-5]]]){
 const sh_=[s*6,64,2],lerp=t=>el.map((v,i)=>v+(wr[i]-v)*t),W=(x,y,z)=>[wr[0]+s*x,wr[1]+y,wr[2]+z];
 m.bone('arm_'+n,'chest',sh_).bone('forearm_'+n,'arm_'+n,el).bone('hand_'+n,'forearm_'+n,wr).bone('sleeve_'+n,'forearm_'+n,el).bone('drape_'+n,'arm_'+n,sh_).bone('hand_'+n+'_fine','hand_'+n,wr);
 strut(m,'arm_'+n,sh_,el,3,rim(robe()));strut(m,'forearm_'+n,el,wr,2,rim(robe()));strut(m,'forearm_'+n,lerp(.8),wr,3,silver);
 box(m,'drape_'+n,[s*12,(sh_[1]+el[1])/2-5,2],[7,10,1],rim(robe(1)),{rot:[0,0,(el[1]-sh_[1])*s*1.5]});
 for(const[t,w,h,z]of[[.02,7,13,1],[.34,7,18,-.5],[.66,6,24,-2]]){const p=lerp(t);box(m,'sleeve_'+n,[p[0],p[1]-h/2+.5,p[2]+z*.6],[w,h,1],rim(robe(t>.5?1:0)),{rot:[0,0,s*(t-.3)*7]})}
 box(m,'hand_'+n,W(3,0,-.5),[4,5,2],rim(pale),{rot:[0,-s*8,s*8]});
 for(const[i,[y,dy,l]]of[[2.5,7,8],[.8,2,10],[-1,-3.5,9],[-2.5,-8,7]].entries()){const a=W(5,y,-1),b=W(5+l*.8,y+dy*.55,-2.5),c=W(5+l*1.5,y+dy*(i<2?.75:1.15),-2);
  strut(m,'hand_'+n+'_fine',a,b,1,rim(pale));strut(m,'hand_'+n+'_fine',b,c,1,rim(pale))}
 strut(m,'hand_'+n+'_fine',W(2,2,-1),W(3,8,-4),2,rim(pale));strut(m,'hand_'+n+'_fine',W(3,8,-4),W(2,12,-4),1,pale)}
// ---- head: a long ash-grey face, bowed and tilted, black hair, and two bone shutters that can hide it
m.bone('neck','chest',[0,66,1],[-4,0,2]).bone('head','neck',[0,73,0],[-7,5,7]);
box(m,'neck',[0,70.5,1],[3,9,3],black);box(m,'neck',[0,68,1],[4,2,4],silver);
box(m,'head',[0,83,2],[12,19,6],cord);
box(m,'head',[0,85,-1.5],[11,12,3],upper);
m.bone('jaw','head',[0,79,0]);box(m,'jaw',[0,76.5,-1.5],[9,5,3],lower);box(m,'jaw',[0,73,-1.4],[5,2,3],face([]));
box(m,'head',[0,82.5,-3.4],[1,6,1],face([]));
for(const s of[-1,1]){box(m,'head',[s*4.4,82.5,-3],[2,1,1],face([]),{rot:[0,0,s*28]});box(m,'head',[s*6.2,84,-.5],[2,15,4],cord,{rot:[0,0,s*3]})}
box(m,'head',[0,92,-2],[12,2,4],black);
// the stained glass is now a narrow ornament on her brow
box(m,'head',[0,95.5,-4],[3,8,1],lancet(.9));
for(const[n,s]of[['left',-1],['right',1]]){m.bone('shutter_'+n,'head',[s*6.8,82.5,-4.8],[0,s*24,0]);
 box(m,'shutter_'+n,[s*10.3,82.5,-4.8],[7,20,1],bone);box(m,'shutter_'+n,[s*9.8,82.5,-5.4],[1,14,1],silver);box(m,'shutter_'+n,[s*9.3,94,-4.8],[3,3,1],bone,{rot:[0,0,s*24]});
 m.bone('hair_'+n,'head',[s*5,87,2]).bone('hair_'+n+'_2','hair_'+n,[s*8,70,0]);
 for(const[dx,z]of[[0,-1],[2,4]]){strut(m,'hair_'+n,[s*(5+dx*.4),87-dx,z],[s*(8+dx),70,z-2],2,cord);strut(m,'hair_'+n+'_2',[s*(8+dx),70,z-2],[s*(8+dx*2),48+dx*4+(s<0?5:0),z-3],1,cord)}}
// ---- the crown: rays of thorn, horn and spire that reach to every side, forward and back
m.bone('crown','head',[0,91,3]).bone('crown_fine','crown',[0,91,3]);
box(m,'crown',[0,93.5,1],[13,3,9],silver);
for(const[x,h,z]of[[-4.5,8,-2],[4.5,5,-2],[0,10,4]]){box(m,'crown',[x,93+h/2,z],[2,h,2],silver);strut(m,'crown',[x,93+h,z],[x,98+h,z],1,thorn)}
const at=(a,r,z=4)=>[Math.sin(a*R)*r,87+Math.cos(a*R)*r,z],Z=[-13,15,-5,19,-10,13,-1,17],tips={};
for(const[i,[a,l,th]]of[[15,27,2],[31,20,2],[45,35,3],[61,22,2],[75,38,3],[91,21,2],[106,32,2],[123,23,2]].entries())for(const s of[-1,1]){
 const A=a*s+(s>0?5:0),z=Z[(i+(s>0?3:0))%8],tip=at(A+s*4,l*1.12+(s>0&&i==3?5:0),z),mid=at(A,l*.6,3+z*.35);tips[i+','+s]=tip;
 strut(m,'crown',at(A,7),mid,th,thorn);strut(m,'crown',mid,tip,th-1,i==1||i==5?silver:thorn);
 if(i%2==0)strut(m,'crown_fine',mid,at(A+s*14,l*.74,3+z*.8),1,thorn)}
for(const[x,y,z]of[[-13,101,27],[9,108,31],[17,92,24],[-5,113,22]])strut(m,'crown',[x*.2,92,5],[x,y,z],2,thorn);
// one great horn of bone; the other is broken, and its end hangs from the stump on a chain
{const p=[[-6,94,3],[-18,97,0],[-25,106,-4],[-22,116,-7],[-14,122,-9]];p.slice(1).forEach((q,i)=>strut(m,'crown',p[i],q,4-i*.8,bone));
 const q=[[6,94,3],[17,97,1],[22,103,-1]];q.slice(1).forEach((v,i)=>strut(m,'crown',q[i],v,4-i*.6,bone));strut(m,'crown',q[2],[21,107,-2],1,bone);strut(m,'crown',q[2],[25,105,0],1,bone)}
// the black sun: far behind her and tipped back
m.bone('eclipse','crown',[0,101,25],[18,19,0]);
for(const a of[0,30,60])box(m,'eclipse',[0,101,25+a/300],[26,26,1],black,{rot:[0,0,a]});
for(let i=0;i<12;i++){const a=i*30*R;box(m,'eclipse',[Math.sin(a)*18,101+Math.cos(a)*18,24.6],[10,1,1],corona,{rot:[0,0,-i*30]})}
// lamps on chains from the ends of the rays, none as high as another
for(const[i,[ray,l]]of[['2,-1',26],['4,-1',9],['6,-1',15],['2,1',7],['4,1',31],['6,1',18]].entries()){const[x,y,z]=tips[ray],n='lamp_'+i;m.bone(n,'crown',[x,y,z]);
 box(m,n,[x,y-l/2,z],[1,l,1],i%2?silver:thorn);const b=y-l-1;box(m,n,[x,b,z],[3,4,3],flame);box(m,n,[x,b+2.5,z],[5,1,5],silver,{rot:[0,45,0]})}
// ---- the drowned: hands that reach up out of the pool
[[-18,-33,13,8],[2,-38,9,-6],[20,-31,15,-14],[-35,-20,11,20],[36,-17,10,-24],[-9,-27,7,-10],[30,44,10,-22]].forEach(([x,z,h,lean],i)=>{
 const n='drowned_'+i;m.bone(n,'pool',[x,0,z]);const top=[x+lean*.12,h,z-1],s=x<0?-1:1;strut(m,n,[x,0,z],top,3,pale);box(m,n,[top[0],top[1]+2,top[2]],[5,4,2],pale,{rot:[0,0,-lean*.4]});
 for(const k of[-1,0,1])strut(m,n,[top[0]+k*1.8,h+3.5,z-1],[top[0]+k*3.6+lean*.05,h+8+(k?0:1.5),z-3-(i%2)],1,pale);strut(m,n,[top[0]-s*2,h+1,z-1],[top[0]-s*6,h+4,z-3],1,pale)});
// the faithful: three, hooded in water to the shoulders, smooth heads on thin necks, all leaning to her
[[-42,-15,1],[-33,-33,.85],[41,-21,1.1]].forEach(([x,z,k],i)=>{const n='faithful_'+i;m.bone(n,'pool',[x,0,z],[0,Math.atan2(x,z)/R,0]);
 const c=(dy,dz,size,mat,tilt)=>box(m,n,[x,dy*k,z+dz*k],size.map(v=>Math.round(v*k)),mat,{rot:[tilt,0,0]});
 c(2,0,[11,4,6],rim(robe(1)),-6);c(6,-.5,[6,5,4],rim(robe()),-12);c(10,-1.8,[2,5,2],smooth,-20);c(15,-3.8,[4,8,5],smooth,-24);c(19.5,-5,[3,2,4],smooth,-24)});

// ---- idle: she does not breathe. The arms rise as at a blessing, the windows open, the drowned grasp.
const L=8,keys={},r=(b,x,y,z,ph=0,f=1)=>{keys[b]={...keys[b],r:wave(L,(s,c)=>{const v=Math.sin(Math.atan2(s,c)*f+ph);return[x*v,y*v,z*v]},16)}},p=(b,x,y,z,ph=0)=>{keys[b]={...keys[b],p:wave(L,(s,c)=>{const v=(s*Math.cos(ph)+c*Math.sin(ph));return[x*v,y*v,z*v]},16)}};
p('body',0,1.2,0);r('body',.8,1.5,0,1);r('chest',1,0,0,.6);r('head',3,4,3,1.4);r('neck',-2,0,0,1);r('mantle',2,0,0,-.4);r('train_2',0,3,0,-1);r('train_3',0,6,0,-2);r('jaw',5,0,0,2.4);r('crown',0,0,2.5,2.2);
keys.eclipse={s:wave(L,(s)=>1+.07*s)};keys.rose={s:wave(L,(s,c)=>1+.1*Math.max(0,s*c*2),16)};
for(const[n,s]of[['left',-1],['right',1]]){r('arm_'+n,0,0,s*5);r('forearm_'+n,0,0,s*4,-.8);r('hand_'+n,9,0,s*7,-1.6);r('sleeve_'+n,6,0,-s*6,-1.4);r('drape_'+n,4,0,-s*4,-.7);r('shutter_'+n,0,s*7,0,0,2);r('hair_'+n,2,0,s*2,.4);r('hair_'+n+'_2',4,0,s*4,-.6)}
r('skirt_top',.6,0,.8,.3);r('skirt_mid',.8,0,1,-.5);r('skirt_low',.3,1.2,0,-1.2);
for(let i=0;i<6;i++)r('lamp_'+i,5,0,7,i*1.3);
for(let i=0;i<7;i++){p('drowned_'+i,0,3.2,0,i*1.9);r('drowned_'+i,9,0,7,i*2.3,1+(i%3==0))}
for(let i=0;i<3;i++)r('faithful_'+i,7,0,0,-i*.5);
// shut: her protected state. The shutters close over the face and she bows.
const shut={neck:{r:[[0,[-6,0,0]]]},shutter_left:{r:[[0,[0,-150,0]]]},shutter_right:{r:[[0,[0,150,0]]]}};
m.anims={idle:{length:L,loop:'loop',keys},shut:{length:1,loop:'loop',keys:shut}};
return m.pack()}

if(import.meta.url==pathToFileURL(process.argv[1]).href){
 const m=build(),dir=new URL('../drafts/new_bosses/nether_lady/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
 const w=(f,d)=>fs.writeFileSync(dir+m.id+f,d);
 w('.bbmodel',JSON.stringify(m.bbmodel()));w('.geo.json',JSON.stringify(m.geo()));w('.animation.json',JSON.stringify(m.gecko()));
 w('.png',png(m.tw,m.th,m.tex));w('_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
