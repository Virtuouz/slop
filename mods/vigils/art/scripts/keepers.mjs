// Three keepers of a fire. Built on a finer grid (26 cells to a block) and set into the world at SCALE.
import{Model,surf,over,cut,stamp,hex,noise,cl,mix,sm,lerp,tr,rot,sc,chain,app,pick}from'./kit.mjs';
export const SCALE=.625;
export const STONE=hex('#2a2826 #403d39 #58544d #726d64 #8e887c #aaa496 #c6bfb0'),ASH=hex('#121011 #1c191a #292526 #3a3535 #504a48'),COIN=hex('#4c4f56 #7b8088 #aeb4ba #e2e6e6');
const st=(b=.5,o={})=>surf(STONE,{base:b+.03,clump:.2,grain:.17,top:.2,low:.18,rim:.06,spots:[[.012,[126,130,98]]],...o});
const cloth=(b=.5,o={})=>surf(STONE,{base:b+.04,clump:.1,grain:.07,col:.46,top:.16,low:.22,spots:[[.01,[112,117,88]]],...o});
const soot=(mat,face,fn)=>over(mat,(x,y,w,h,f)=>[face].flat().includes(f)&&fn(x,y,w,h)>noise(x*1.7+5,y*1.3)?ASH[1+(x*5+y*3)%3]:undefined);
const inner=surf(ASH,{base:.35,clump:.5,grain:.3,top:0,low:0}),coal=(d=.45)=>over(surf(ASH,{base:.4,clump:.4,grain:.5}),(x,y,w,h,f,r)=>noise(x*.9+w,y*.9+h*3)>1-d?[255,130,40,1]:undefined);
const stick=over(surf(ASH,{base:.5,grain:.5,col:.4}),(x,y,w,h,f)=>noise(y*.7+x,h*2+x)>.72?[255,120,30,1]:undefined);
/** The face under the hood. eyes: coins, none or open. */
const face=(eyes)=>over(st(.62,{spots:[]}),(x,y,w,h,f)=>{if(f!='north')return;if(y==0)return STONE[1];if(y==3||y==2)if(x==1||x==w-2)return eyes=='open'&&y==3?[214,206,182,.55]:STONE[0];if((x==2||x==3)&&y>2&&y<6)return STONE[x==2?6:4];if(y==6&&x>0&&x<w-1)return STONE[1];if((x==0||x==w-1)&&y>4)return STONE[3]});
const aim=d=>{const l=Math.hypot(...d);return[Math.asin(cl(-d[2]/l,-1,1))*180/Math.PI,0,Math.atan2(d[0],-d[1])*180/Math.PI]};
const L1=9,L2=9;
/** Sleeves and hands, hung on free bones so that a hand goes where it is told. */
function arms(m,sh,o={}){m.sh=sh;for(const[s,k]of[['r',1],['l',-1]]){m.bone('up_'+s,'root').bone('fo_'+s,'root').bone('ha_'+s,'root').bone('fa_'+s,'ha_'+s,[0,-3.6,0]).bone('fb_'+s,'fa_'+s,[0,-6.4,0]);
  m.box('up_'+s,[-2,-L1-1,-2],[4,11,4],cloth(.52));m.box('fo_'+s,[-1.5,-L2+1,-1.5],[3,L2,3],cloth(.55));m.box('fo_'+s,[-2.5,-L2+.5,-1.8],[5,5,4],cloth(.62,{low:.35}));m.box('fo_'+s,[-1.6,-L2-3,1.15],[3,6,2],cloth(.42));
  const h=st(.72,{clump:.12,spots:[]});m.box('ha_'+s,[-2,-4,-1],[4,4,2],h);for(let i=0;i<4;i++){const l=[2,3,3,2][i];m.box('fa_'+s,[-2+i*1.02,-3.6-3,-.5],[1,3,1],h,{inf:-.03,rot:[0,0,(i-1.5)*3]});m.box('fb_'+s,[-2+i*1.02,-6.4-l,-.5],[1,l,1],h,{inf:-.06,rot:[0,0,(i-1.5)*3]})}m.box('ha_'+s,[k>0?-3:2,-4.4,-1],[1,4,1],h,{rot:[20,0,k*-28],pivot:[k*-2,-1,-.5]})}}
/** a pose for both arms. hands: {at:[x,y,z] of the right wrist, r: its angles, curl}. body: pose so far. */
function reach(m,pose,H){for(const[s,k]of[['r',1],['l',-1]]){const q=H['hand_'+s]||H,A=[q.at[0]*k,q.at[1],q.at[2]],S=m.at(m.shBone,[m.sh[0]*k,m.sh[1],m.sh[2]],pose);let D=A.map((v,i)=>v-S[i]),l=Math.hypot(...D);const R=Math.min(l,L1+L2-.1),u=D.map(v=>v/l),a=(R*R+L1*L1-L2*L2)/(2*R),h=Math.sqrt(Math.max(0,L1*L1-a*a));
  let hint=q.elbow||[1,-.6,.3];hint=[hint[0]*k,hint[1],hint[2]];const dt=hint.reduce((s,v,i)=>s+v*u[i],0);let n=hint.map((v,i)=>v-dt*u[i]);const nl=Math.hypot(...n)||1;n=n.map(v=>v/nl);const E=S.map((v,i)=>v+u[i]*a+n[i]*h),W=S.map((v,i)=>v+u[i]*R);
  pose['up_'+s]={p:S,r:aim(E.map((v,i)=>v-S[i]))};pose['fo_'+s]={p:E,r:aim(W.map((v,i)=>v-E[i]))};pose['ha_'+s]={p:W,r:[q.r[0],q.r[1]*k,q.r[2]*k]};pose['fa_'+s]={r:[q.curl[0],0,0]};pose['fb_'+s]={r:[q.curl[1],0,0]}}return pose}
const blend=(a,b,t)=>{if(typeof a=='number')return lerp(a,b,t);if(Array.isArray(a))return a.map((v,i)=>blend(v,b[i],t));const o={};for(const k in a)o[k]=k in b?blend(a[k],b[k],t):a[k];return o};
function slab(m,o={}){const t=(b)=>over(st(b,{rim:.12}),(x,y,w,h,f)=>f=='up'&&noise(x*.3+2,y*.3)>.7?STONE[1]:undefined);
 m.box('root',[-13,0,-8],[26,2,17],t(.4));m.box('root',[-9,0,-13],[17,2,26],t(.36));m.box('root',[-11.5,.02,-11],[22,2,22],t(.42),{rot:[0,3,0]});m.box('root',[-10,2,-11],[20,1,22],t(.52),{rot:[0,-2,0]});m.box('root',[-11.6,2,-6],[23,1,14],t(.48));
 for(const[x,z,w,d,r,h]of[[-14.4,-10,4,4,22,1],[10.6,-12.6,3,3,-16,2],[11.4,9.6,3,4,30,1],[-13,10,4,3,-24,2],[4,-15,3,2,12,1]])m.box('root',[x,0,z],[w,h,d],st(.4),{rot:[0,r,0]})}
function hood(m,p,eyes,{deep=false}={}){const[X,Y,Z]=p;m.bone('head','torso',[X,Y,Z+3]);const c=b=>cloth(b),q=(x,y,z,s,mat,o={})=>m.box('head',[X+x,Y+y,Z+z],s,mat,{...o,pivot:o.pv&&[X+o.pv[0],Y+o.pv[1],Z+o.pv[2]]});
 const black=k=>over(c(.5),(x,y,w,h,f)=>f==(k>0?'west':'east')?ASH[(x+y)%2+(deep?1:0)]:undefined);
 q(-4.5,0,3.4,[9,10,3],over(c(.42),(x,y,w,h,f)=>f=='north'?ASH[(x*3+y)%3]:undefined));q(-5.6,-.5,-2.6,[2,10,7],black(-1),{rot:[0,0,-7],pv:[-4.6,0,0]});q(3.6,-.5,-2.6,[2,10,7],black(1),{rot:[0,0,7],pv:[4.6,0,0]});
 q(-3.5,8.8,-3.2,[7,2,8],over(c(.62),(x,y,w,h,f)=>f=='down'?ASH[1]:undefined));for(const k of[1,-1])q(k*3.4-1.5,8.1,-2.9,[3,2,7],c(.55),{rot:[0,0,k*-38]});
 // the hem of the hood hangs over the brow
 q(-2.5,8.6,-4.4,[5,2,2],c(.8),{rot:[8,0,0]});for(const k of[1,-1]){q(k*3.5-1.5,7.7,-4.2,[3,2,2],c(.76),{rot:[6,0,k*-34]});q(k*5-1,.2,-3.8,[2,8,2],c(.7),{rot:[0,0,k*5]})}
 // and falls back in a point
 q(-2.5,8.7,3,[5,3,4],c(.5),{rot:[-18,0,0]});q(-1.5,7.4,6,[3,3,3],c(.45),{rot:[-40,0,5]});q(-1,5.4,7.6,[2,3,2],c(.4),{rot:[-24,0,7]});
 q(-6.5,-1.8,-3.4,[13,2,10],c(.46));q(-5,-.6,-4.2,[10,1,3],c(.66));if(eyes)q(-3,.2,-1.7,[6,8,4],face(eyes))}
export const KEEPERS={
 /** It bends over the flame and shields it with both hands. */
 hands(){const m=new Model('vigil_hands',41);m.bone('root').bone('torso','root',[0,9,7]).bone('ash','root');slab(m);
  m.box('root',[-9,3,2],[18,5,10],cloth(.42));m.box('root',[-8,7,3],[16,4,8],cloth(.5));for(const k of[1,-1]){m.box('root',[k*4.6-3.5,3,-3],[7,5,7],cloth(.56),{rot:[-10,k*-6,0]});m.box('root',[k*4-1.5,3,11],[3,2,3],st(.6))}m.box('root',[-10,3,5],[3,3,7],cloth(.38),{rot:[0,0,8]});m.box('root',[7,3,5],[3,3,7],cloth(.38),{rot:[0,0,-8]});
  m.box('torso',[-6,9,3],[12,9,8],cloth(.46));m.box('torso',[-7.5,16,3],[15,4,8],cloth(.58));m.box('torso',[-8,5,10],[16,14,2],cloth(.44),{rot:[-9,0,0]});m.box('torso',[-1.5,8,2.2],[3,9,1],cloth(.62));
  hood(m,[0,19,2],'coins');for(const x of[-2.4,.9])m.box('head',[x,23.4,.0],[2,2,1],over(surf(COIN,{base:.7,grain:.5}),(X,y,w,h,f)=>f=='north'?[...COIN[X==0&&y==0?3:X+y==2?1:2],.4]:undefined),{name:'obol',rot:[0,0,x>0?8:-6]});
  m.shBone='torso';arms(m,[7,17.5,6]);
  m.box('ash',[-6,3,-12],[12,1,10],coal(.42));m.box('ash',[-4,3.6,-10.5],[8,1,7],coal(.6));for(const[x,z,a,l]of[[-1,-8,25,10],[1,-7,80,11],[-2,-7,140,9]])m.box('ash',[x-l/2,4.4,z-.5],[l,1,1],stick,{rot:[0,a,6]});
  m.fire=[0,5,-7];m.states={open:{lean:[-20,0,0],head:[-14,0,0],H:{at:[8.6,6.4,-5.5],r:[84,14,-10],curl:[14,22],elbow:[1,.1,.5]},fire:1},
   closed:{lean:[-30,0,0],head:[-26,0,0],H:{at:[4.7,5.8,-11.2],r:[176,-34,10],curl:[24,38],elbow:[1,.1,-.1]},fire:.42},
   out:{lean:[-4,0,0],head:[30,0,0],H:{at:[7,8.2,-2.5],r:[72,6,-14],curl:[26,44],elbow:[1,0,.6]},fire:0}};
  m.stance=s=>reach(m,{torso:{r:s.lean},head:{r:s.head}},s.H);return m.pack()},
 /** Under this robe there are only ribs, and the fire behind them. */
 hollow(){const m=new Model('vigil_hollow',43);m.bone('root').bone('torso','root',[0,10,5]).bone('ash','root').bone('door_r','root',[4.5,19,-3.4]).bone('door_l','root',[-4.5,19,-3.4]);slab(m);
  const lin=f0=>over(cloth(.46),(x,y,w,h,f)=>f==f0?ASH[(noise(x*.6,y*.4)*4.4)|0]:undefined);
  m.box('root',[-7,3,7],[14,17,2],lin('north'));m.box('root',[-9,3,8.4],[18,7,3],cloth(.4));m.box('root',[-6,9,8.6],[12,9,2],cloth(.5),{rot:[6,0,0]});
  for(const k of[1,-1]){m.box('root',[k*7.4-1,3,-2],[2,16,10],lin(k>0?'west':'east'),{rot:[0,0,k*7]});m.box('root',[k*9.4-1,2.6,-1],[2,9,10],cloth(.42),{rot:[0,0,k*12]});m.box('root',[k*4-1.5,3,11],[3,2,3],st(.6));m.box('root',[k*7.4-2.5,3,-7.4],[5,4,6],cloth(.54),{rot:[-10,k*-28,0]});
   m.box('torso',[k*5.4-4,17.4,-2.4],[8,3,10],cloth(.58),{rot:[0,0,k*-22]});m.box('torso',[k*8.6-1.5,12.4,-1.4],[3,6,8],cloth(.5),{rot:[0,0,k*10]})}
  m.box('torso',[-5,19.6,-2.6],[10,3,10],cloth(.64));
  // ribs
  const rib=surf(STONE,{base:.3,grain:.3,clump:.2});m.box('root',[-1,5,5.6],[2,15,2],rib);m.box('root',[-.5,11,-2.4],[1,7,1],rib);for(let i=0;i<4;i++)for(const k of[1,-1]){const w=4+(i==1||i==2?1:0),y=16.6-i*2.5;m.box('root',[k>0?0:-w,y,-2.6],[w,1,1],rib,{rot:[0,0,k*-9]});m.box('root',[k*(w+.1)-.5,y-.8,-2.6],[1,1,8],rib,{rot:[-9,0,0]})}
  hood(m,[0,22,1],null,{deep:true});
  // the robe hangs from the collar and is held open, or shut
  for(const[s,k]of[['r',1],['l',-1]]){const x=k>0?-.4:-7.6;m.box('door_'+s,[x,4,-5],[8,15,2],cut(over(cloth(.6,{col:.6}),(X,y,w,h,f)=>f=='south'?ASH[1+(noise(X*.5,y*.4)*3|0)]:undefined),(X,y,w,h,f)=>f=='down'||h>8&&y>12+noise(X*.9+k*3,3)*3));m.box('door_'+s,[k>0?-.6:-.4,5.4,-5.4],[1,13,1],cloth(.8))}
  m.shBone='torso';arms(m,[8.8,17.4,1]);
  m.box('ash',[-6.5,3,-3],[13,2,9],coal(.5));m.box('ash',[-4.5,4.6,-1],[9,2,6],coal(.65));for(const[x,z,a,l]of[[0,2,20,10],[1,3,75,8]])m.box('ash',[x-l/2,6.4,z-.5],[l,1,1],stick,{rot:[0,a,10]});
  m.fire=[0,7,2.4];m.faceFire=[0,22.6,3];m.states={open:{lean:[-3,0,0],head:[-6,0,0],door:[40,-34],grip:-.6,H:{r:[118,-40,0],curl:[46,60],elbow:[1,-.3,.7]},fire:1},closed:{lean:[-7,0,0],head:[-20,0,0],door:[-2,0],grip:1.4,H:{r:[106,62,0],curl:[20,46],elbow:[1,-.5,.1]},fire:.55},
   out:{lean:[-2,0,0],head:[12,0,0],door:[30,-16],grip:-.4,H:{r:[100,-20,0],curl:[40,60],elbow:[1,-.4,.6]},fire:0}};
  m.stance=s=>{const p={torso:{r:s.lean},head:{r:s.head},door_r:{r:[0,s.door[1],s.door[0]]},door_l:{r:[0,-s.door[1],-s.door[0]]}},g=k=>{const q=m.at(k>0?'door_r':'door_l',[k*(1.2+s.grip),11.5+k*s.grip*.7,-6.6],p),n=[Math.sin(s.H.r[1]*-Math.PI/180),0,-Math.cos(s.H.r[1]*Math.PI/180)];return{...s.H,at:[q[0]*k-n[0]*4,q[1],q[2]-n[2]*4]}};return reach(m,p,{hand_r:g(1),hand_l:g(-1)})};return m.pack()},
 /** It carries the fire the way a traveler carries a pack. */
 burden(){const m=new Model('vigil_burden',47);m.bone('root').bone('torso','root',[0,8,8]).bone('basket','root',[0,14,3]).bone('ash','basket',[0,14,3]);slab(m);
  m.box('root',[-7.5,3,4],[15,7,9],cloth(.45));m.box('root',[-6.5,9,5],[13,3,7],cloth(.52));for(const k of[1,-1]){m.box('root',[k*6-3.5,3,-3],[7,5,10],cloth(.52),{rot:[0,k*-5,0]});m.box('root',[k*3.6-1.5,3,12.4],[3,3,3],st(.62))}m.box('root',[-9.5,3,6],[3,3,7],cloth(.36));m.box('root',[6.5,3,6],[3,3,7],cloth(.36));
  m.box('torso',[-6,6,-6],[12,6,14],cloth(.5));m.box('torso',[-7,8,-7.4],[14,4,6],cloth(.6));m.box('torso',[-6.5,5,-1],[13,4,8],cloth(.42));
  hood(m,[0,5,-10],'open');
  // staves tied into a basket
  const wood=surf(hex('#1b1412 #2a1f1a #3a2b23 #4c392d #604a3a'),{base:.5,col:.4,grain:.4});m.box('basket',[-5,13,-2],[10,2,10],wood);m.box('basket',[-6,12.2,-3],[12,1,12],wood);for(const z of[-3.4,8.4])m.box('basket',[-6.5,14,z],[13,1,1],wood);for(const x of[-6.4,5.4])m.box('basket',[x,14,-3],[1,1,12],wood);
  for(const k of[1,-1])m.box('root',[k*5.6-1,4,-3],[2,9,1],surf(ASH,{base:.8,grain:.4}),{rot:[14,0,k*5]});
  m.staves=[];for(let i=0;i<10;i++){const a=i/10*Math.PI*2+.3,x=Math.cos(a)*5.4,z=3+Math.sin(a)*5.4,n='stave'+i;m.bone(n,'basket',[x,13.5,z]);m.bone(n+'b',n,[x,20.5,z]);m.box(n,[x-.5,13.5,z-.5],[1,8,1],wood);m.box(n+'b',[x-.5,20.5,z-.5],[1,i%3?6:8,1],wood);if(i%2)m.box(n,[x-1,17.4,z-1],[2,1,2],surf(ASH,{base:.9,grain:.4}));m.staves.push([n,a,i])}
  m.box('ash',[-4.5,14.6,-1.5],[9,2,9],coal(.6));m.box('ash',[-3,16.2,0],[6,1,6],coal(.75));for(const[x,z,a,l]of[[0,3,30,8],[.5,3,100,8]])m.box('ash',[x-l/2,16.8,z-.5],[l,1,1],stick,{rot:[0,a,12]});
  m.shBone='torso';arms(m,[6.4,8.4,-4]);
  m.fire=[0,17,3];m.states={open:{lean:[-6,0,0],head:[-34,0,0],bend:[16,8],H:{at:[8.4,4.4,-13.5],r:[88,10,-8],curl:[8,16],elbow:[1,.7,.2]},fire:1},closed:{lean:[-6,0,0],head:[-40,0,0],bend:[-10,-24],H:{at:[4.6,12.4,-8.4],r:[60,74,30],curl:[34,34],elbow:[1,.2,-.8]},fire:.45},
   out:{lean:[-2,0,0],head:[22,20,-10],bend:[30,18],H:{at:[8.6,5,-12.6],r:[74,-16,0],curl:[-24,70],elbow:[1,.8,.2]},fire:0}};
  m.stance=s=>{const p={torso:{r:s.lean},head:{r:s.head}};for(const[n,a,i]of m.staves){const w=s.fire<.05?[1,1.8,.5,1,2.6,.7,1.2,.4,2.1,1][i]:1,t=q=>[Math.sin(a)*q,0,-Math.cos(a)*q];p[n]={r:t(s.bend[0]*w)};p[n+'b']={r:t(s.bend[1]*w)}}return reach(m,p,s.H)};return m.pack()}};
export const between=(m,a,b,t)=>blend(m.states[a],m.states[b],t);
const HEAT=[[20,17,18],[58,18,14],[122,30,14],[196,66,18],[242,128,34],[255,196,84]];
/** Coals glow and breathe. heat 0..1 */
export const coals=(m,t,heat)=>m.live((c,g,e)=>{if(g<.9)return;const n=noise(e.k%m.tw*.33+t*.35,(e.k/m.tw|0)*.4,Math.floor(t*0)),v=heat*(.35+.75*n+.12*Math.sin(t*5+e.k)),i=cl(v*6,0,5)|0;return[...HEAT[i],i?cl(.35+v*.8):0]});
