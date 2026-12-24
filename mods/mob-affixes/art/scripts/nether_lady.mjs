// Concept model of the Lady of the Nether (key nether_lady): a mass in a drowned cathedral. She is more building than
// person: a black nave of cloth with lit lancet windows, a face of leaded red glass behind two bone shutters, a
// crown of thorns around a black sun, and a black pool out of which her congregation reaches.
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
/** A head of the congregation: smooth, no face, only two shallow hollows. */
const blank=(f,w,h,r)=>{const b=pale(f,w,h,r);return f!='north'?b:(x,y)=>y==3&&(x==1||x==w-2)?[44,38,48,0]:b(x,y)};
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
box(m,'pool',[0,.3,0],[92,1,64],water);box(m,'pool',[0,.25,0],[70,1,88],water);
// ---- the robe: three tiers that widen into the water. Nobody sees where she ends.
m.bone('body','root',[0,40,2]);
box(m,'body',[0,22,2],[18,44,12],robe());box(m,'body',[0,50,2],[14,16,9],robe());
for(const[name,n,off,ra,ya,rb,yb,w]of[['skirt_low',14,12,16,18,31,1,13],['skirt_mid',11,0,11,38,21,9,12],['skirt_top',9,20,7.5,58,13.5,30,10]]){
 m.bone(name,'body',[0,ya,2]);for(let i=0;i<n;i++){const th=off+i*360/n,front=Math.cos(th*R)>.9;slab(m,name,th,ra,ya,rb*(.94+.12*((i*7)%5)/4),front?yb+3:yb+(i*5)%4,w,robe(name=='skirt_low'?1:(i%2)),{t:1+(i%3==0)})}}
// the windows of the nave: a great lancet down the front and a smaller one to each side, set into the cloth
m.bone('windows','body',[0,44,-8]);
box(m,'windows',[0,35,-11.4],[9,30,2],lancet(.85),{rot:[13,0,0]});
for(const s of[-1,1]){box(m,'windows',[s*9,26,-12.4],[5,20,2],lancet(.6),{rot:[18,s*22,0]});
 box(m,'windows',[s*5.4,36,-11.6],[1,36,2],silver,{rot:[14,0,s*3]});box(m,'windows',[s*5.4,56,-7.4],[2,6,2],silver,{rot:[20,0,-s*14]})}
box(m,'windows',[0,18,-15.6],[13,2,3],silver);
// skulls caught in the hem and along the orphrey
for(const[i,[x,y,z,s,a]]of[[0,14,-18,8,0],[-13,9,-18,6,18],[13,11,-17,6,-22],[-23,6,-10,6,48],[23,5,-11,6,-52],[-7,52,-9.6,4,8],[7,52,-9.6,4,-8],[-27,4,8,6,100],[27,5,7,6,-104]].entries())
 box(m,i<3||i>6?'skirt_low':'windows',[x,y,z],[s,s,s-1],skull,{rot:[0,a,(i%3-1)*9]});
// roots that crawl out of the hem into the water
m.bone('roots','root',[0,6,0]);
for(let i=0;i<10;i++){const a=(i*36+18)*R,p=(r,y,j=0)=>[Math.sin(a+j)*r,y,2-Math.cos(a+j)*r*.8],k=34+(i*7)%9;
 strut(m,'roots',p(23,12),p(k,3,.06),3-(i%2),i%4==1?bone:root);strut(m,'roots',p(k,3,.06),p(k+9,.8,-.09),1,i%4==1?bone:root)}
// ---- chest: a rose window under a fan of ribs (the heart of the cathedral), and two small spires on the shoulders
m.bone('chest','body',[0,58,2]);
box(m,'chest',[0,61,2],[18,10,10],robe());box(m,'chest',[0,68,2],[22,4,9],robe(1));
m.bone('rose','chest',[0,60,-4]);box(m,'rose',[0,60,-4],[10,10,2],rose());
for(const s of[-1,1]){
 for(const[y,l]of[[66,12],[62,10],[57,8]]){strut(m,'chest',[s*2,y-4,-5.5],[s*(l-3),y-1,-4.5],1,bone);strut(m,'chest',[s*(l-3),y-1,-4.5],[s*l,y+5,-1],1,bone)}
 box(m,'chest',[s*10,73,3],[4,7,4],silver);box(m,'chest',[s*10,73,.6],[2,5,1],lancet(.7,0));box(m,'chest',[s*10,79,3],[2,5,2],silver,{rot:[0,45,0]});box(m,'chest',[s*10,83.5,3],[1,5,1],silver);
 // the high collar
 for(let i=0;i<3;i++)strut(m,'chest',[s*(3+i*2),68,6],[s*(8+i*4),84-i*4,8+i],2-(i>1),i%2?silver:thorn)}
// ---- arms: long, open, level. Black sleeves that hang like altar cloths; thin grey hands.
for(const[n,s]of[['left',-1],['right',1]]){
 const sh_=[s*11,66,2],el=[s*28,59,0],wr=[s*44,61,-5];
 m.bone('arm_'+n,'chest',sh_).bone('forearm_'+n,'arm_'+n,el).bone('hand_'+n,'forearm_'+n,wr).bone('sleeve_'+n,'forearm_'+n,el).bone('drape_'+n,'arm_'+n,sh_).bone('hand_'+n+'_fine','hand_'+n,wr);
 strut(m,'arm_'+n,sh_,el,5,robe());strut(m,'forearm_'+n,el,wr,4,robe());strut(m,'forearm_'+n,[s*40,60.5,-3.8],wr,5,silver);
 box(m,'drape_'+n,[s*17,55,2],[9,17,1],robe(1),{rot:[0,0,s*7]});box(m,'drape_'+n,[s*23,52,1],[6,16,1],robe(),{rot:[0,0,s*4]});
 for(const[x,y,w,h]of[[29,48,8,22],[35,51,7,16],[40,54,5,11]])box(m,'sleeve_'+n,[s*x,y,x>36?-3:x>30?-1.5:0],[w,h,1],robe(x<36?1:0),{rot:[0,0,s*(x-32)*.5]});
 box(m,'hand_'+n,[s*47,61,-5.8],[6,6,2],pale,{rot:[0,-s*8,s*8]});
 // four long fingers fanned outward, and the thumb raised in blessing
 for(const[i,[y,dy,l]]of[[63.5,7,8],[61.5,2,10],[60,-3.5,9],[58.5,-8.5,7]].entries()){const a=[s*49,y,-6],b=[s*(49+l*.8),y+dy*.55,-7.5],c=[s*(49+l*1.5),y+dy*(i<2?.75:1.15),-7];
  strut(m,'hand_'+n+'_fine',a,b,2,pale);strut(m,'hand_'+n+'_fine',b,c,1,pale)}
 strut(m,'hand_'+n+'_fine',[s*46,63,-6],[s*47,69,-9],2,pale);strut(m,'hand_'+n+'_fine',[s*47,69,-9],[s*46,73,-9],1,pale)}
// ---- head: a window where a face should be, behind two bone shutters
m.bone('neck','chest',[0,69,1]).bone('head','neck',[0,73,0]);
box(m,'neck',[0,72,1],[4,7,4],black);
box(m,'head',[0,82.5,1.5],[11,16,7],robe());box(m,'head',[0,82.5,-2.5],[11,16,2],lancet(.95));
m.bone('jaw','head',[0,76,0]);box(m,'jaw',[0,74.4,-2],[7,2,4],silver);
for(const[n,s]of[['left',-1],['right',1]]){m.bone('shutter_'+n,'head',[s*5.8,82,-4.6],[0,s*18,0]);
 box(m,'shutter_'+n,[s*8.8,81,-4.6],[6,13,1],bone);box(m,'shutter_'+n,[s*8.3,81,-5.2],[1,9,1],silver);box(m,'shutter_'+n,[s*7.8,88.5,-4.6],[3,4,1],bone,{rot:[0,0,s*24]});
 // black cords of hair that run down over the shoulders
 m.bone('hair_'+n,'head',[s*6,86,2]).bone('hair_'+n+'_2','hair_'+n,[s*11,70,0]);
 for(const[dx,z]of[[0,-1],[2.5,3]]){strut(m,'hair_'+n,[s*(5+dx*.4),86-dx,z],[s*(10+dx),71,z-2],2,cord);strut(m,'hair_'+n+'_2',[s*(10+dx),71,z-2],[s*(12+dx*1.6),50+dx*3,z-3.5],1,cord)}}
// ---- the crown: rays of thorn, horn and spire, as wide as a doorway, and lamps that hang from it
m.bone('crown','head',[0,88,3]).bone('crown_fine','crown',[0,88,3]);
box(m,'crown',[0,91,0],[13,3,8],silver);
for(const[x,h]of[[0,11],[-4.5,7],[4.5,7]]){box(m,'crown',[x,92+h/2,-2],[3,h,3],silver);box(m,'crown',[x,92+h*.55,-3.6],[1,Math.round(h*.6),1],lancet(.8,0));strut(m,'crown',[x,92+h,-2],[x,97+h,-2],1,thorn)}
const at=(a,r,z=4)=>[Math.sin(a*R)*r,86+Math.cos(a*R)*r,z];
for(const[i,[a,l,th]]of[[14,27,2],[29,21,2],[44,36,3],[60,23,2],[74,39,3],[89,22,2],[104,34,2],[121,24,2]].entries())for(const s of[-1,1]){
 const A=a*s,tip=at(A+s*4,l*1.16+(s>0&&i==3?4:0),4+(i%2)*2),mid=at(A,l*.62,4+(i%2));strut(m,'crown',at(A,7),mid,th,thorn);strut(m,'crown',mid,tip,th-1,i%3==1?silver:thorn);
 strut(m,'crown_fine',at(A,l*.45),at(A+s*13,l*.66,3),1,thorn);if(i%2==0)strut(m,'crown_fine',at(A,l*.7,4),at(A-s*8,l*.9,3),1,thorn)}
// two great horns of bone
for(const s of[-1,1]){const p=[[s*6,93,3],[s*18,96,2],[s*25,105,1],[s*22,115,0],[s*15,121,-1]];p.slice(1).forEach((q,i)=>strut(m,'crown',p[i],q,4-i*.8,bone))}
// the eclipse behind it all: a black sun with a thin burning rim
m.bone('eclipse','crown',[0,92,9]);
for(const a of[0,30,60])box(m,'eclipse',[0,92,9+a/300],[26,26,1],black,{rot:[0,0,a]});
for(let i=0;i<12;i++){const a=i*30*R;box(m,'eclipse',[Math.sin(a)*18,92+Math.cos(a)*18,8.6],[10,1,1],corona,{rot:[0,0,-i*30]})}
// lamps on chains
for(const[i,[x,y,z,l]]of[[-39,97,2,19],[-29,109,0,11],[-43,86,4,8],[43,93,2,21],[30,110,0,14],[40,84,4,9]].entries()){const n='lamp_'+i;m.bone(n,'crown',[x,y,z]);
 for(let k=0;k*4<l;k++)box(m,n,[x,y-2-k*4,z],[1,4,1],k%2?silver:thorn);const b=y-l-4;box(m,n,[x,b+2.5,z],[5,1,5],silver,{rot:[0,45,0]});box(m,n,[x,b,z],[3,4,3],flame);box(m,n,[x,b-2.5,z],[4,1,4],silver)}
// ---- the drowned: hands that reach up out of the pool, and the faceless congregation at its edge
[[-18,-33,13,8],[2,-38,9,-6],[20,-31,15,-14],[-35,-20,11,20],[36,-17,10,-24],[-9,-27,7,-10],[12,-24,6,12],[43,5,12,-30]].forEach(([x,z,h,lean],i)=>{
 const n='drowned_'+i;m.bone(n,'pool',[x,0,z]);const top=[x+lean*.12,h,z-1],s=x<0?-1:1;strut(m,n,[x,0,z],top,3,pale);box(m,n,[top[0],top[1]+2,top[2]],[5,4,2],pale,{rot:[0,0,-lean*.4]});
 for(const k of[-1,0,1])strut(m,n,[top[0]+k*1.8,h+3.5,z-1],[top[0]+k*3.6+lean*.05,h+8+(k?0:1.5),z-3-(i%2)],1,pale);strut(m,n,[top[0]-s*2,h+1,z-1],[top[0]-s*6,h+4,z-3],1,pale)});
[[-40,-22,34],[-44,-6,62],[40,-24,-34],[45,-7,-64]].forEach(([x,z,a],i)=>{const n='faithful_'+i;m.bone(n,'pool',[x,0,z],[0,a,0]);
 box(m,n,[x,2.5,z],[13,5,7],robe(1));box(m,n,[x,6,z],[4,3,4],pale);box(m,n,[x,10.5,z-.5],[7,8,7],blank,{rot:[-9,0,0]})});

// ---- idle: she does not breathe. The arms rise as at a blessing, the windows open, the drowned grasp.
const L=8,keys={},r=(b,x,y,z,ph=0,f=1)=>{keys[b]={...keys[b],r:wave(L,(s,c)=>{const v=Math.sin(Math.atan2(s,c)*f+ph);return[x*v,y*v,z*v]},16)}},p=(b,x,y,z,ph=0)=>{keys[b]={...keys[b],p:wave(L,(s,c)=>{const v=(s*Math.cos(ph)+c*Math.sin(ph));return[x*v,y*v,z*v]},16)}};
p('body',0,1.2,0);r('body',.8,1.5,0,1);r('chest',1,0,0,.6);r('head',3,4,3,1.4);r('neck',-2,0,0,1);r('jaw',5,0,0,2.4);r('crown',0,0,2.5,2.2);
keys.eclipse={s:wave(L,(s)=>1+.07*s)};keys.rose={s:wave(L,(s,c)=>1+.1*Math.max(0,s*c*2),16)};
for(const[n,s]of[['left',-1],['right',1]]){r('arm_'+n,0,0,s*5);r('forearm_'+n,0,0,s*4,-.8);r('hand_'+n,9,0,s*7,-1.6);r('sleeve_'+n,6,0,-s*6,-1.4);r('drape_'+n,4,0,-s*4,-.7);keys['shutter_'+n]={r:wave(L,(a,c)=>[0,s*154*((1-c)/2)**2,0],16)};r('hair_'+n,2,0,s*2,.4);r('hair_'+n+'_2',4,0,s*4,-.6)}
r('skirt_top',.6,0,.8,.3);r('skirt_mid',.8,0,1,-.5);r('skirt_low',.3,1.2,0,-1.2);
for(let i=0;i<6;i++)r('lamp_'+i,5,0,7,i*1.3);
for(let i=0;i<8;i++){p('drowned_'+i,0,3.2,0,i*1.9);r('drowned_'+i,9,0,7,i*2.3,1+(i%3==0))}
for(let i=0;i<4;i++)r('faithful_'+i,7,0,0,-i*.5);
m.anims={idle:{length:L,loop:'loop',keys}};
return m.pack()}

if(import.meta.url==pathToFileURL(process.argv[1]).href){
 const m=build(),dir=new URL('../drafts/new_bosses/nether_lady/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
 const w=(f,d)=>fs.writeFileSync(dir+m.id+f,d);
 w('.bbmodel',JSON.stringify(m.bbmodel()));w('.geo.json',JSON.stringify(m.geo()));w('.animation.json',JSON.stringify(m.gecko()));
 w('.png',png(m.tw,m.th,m.tex));w('_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
