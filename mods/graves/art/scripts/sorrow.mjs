// Sorrow, the merchant of the graves: a war horse whose rider fell. It wears his death mask and gathers what the fallen leave,
// looking for what was his. Nothing is ever put on the empty saddle. It faces -Z, +X is its right; the back is 1.9 blocks high.
import{Fig,plank,run,skirt,cloth,leather,wood,iron,hair,flat,helm,dim,cl,sh,mix,noise,hash}from'./stuff.mjs';
const HIDE=[70,65,66],PALL=[57,53,60],BRASS=[126,112,86];
const hide=(k=1,sock)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=r()*9;return(x,y)=>{let q=k*(.8+g[y*w+x]*.3)*(noise(x*.5+o,y*.18)>.6?1.28:1)*(x%4==1?.86:1);let c=sh(HIDE,q);if(sock&&y>h*sock)c=mix(c,[150,142,132],.6);if(x==0||x==w-1)c=sh(c,.8);return[...dim(c,f),0]}};
/** A gaunt barrel: ribs show. */
const ribs=(f,w,h,r)=>{const b=hide()(f,w,h,r);return(x,y)=>{const c=b(x,y);if(f=='east'||f=='west'){const k=(x+(y>>3))%4;return[...sh(c.slice(0,3),k==0?1.4:k==2?.66:1),0]}return c}};
export const PALL_CLOTH=PALL,BRASS_THREAD=BRASS;
export const MW=26,MH=34,mask=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());if(f!='north')return()=>null;return(X,Y)=>{let x=X*22/26,y=Y*30/34;const u=(X-12.5)*22/26,a=Math.abs(u),wide=y<5?6+y*1.05:y<17?11:11-(y-17)*.58;if(a>wide)return null;let c=[222,216,200],k=1.03-a*.017;
 if(a>wide-1)k*=.72;const yy=y;y=Math.floor(y);const eye=0;if(y==9&&a>2.5&&a<8.5||y==8&&a>4&&a<7.6)k*=.82;if(y==10&&a>2.6&&a<8.2)k*=.76;if(y==12&&a>3&&a<8){c=[92,78,72];k=1}else if(y==11&&a>3.4&&a<7.4)k*=.92;else if(y==13&&a>4&&a<7.4)k*=.86;
 if(a<1.2&&y>9&&y<19)k*=u>0?.84:1.06;if(y==19&&a<2.8)k*=.66;if(y==22&&a<4.2){c=[128,98,90];k=1}else if((y==21||y==23)&&a<3.2)k*=.84;if(y>14&&y<20&&a>7)k*=.85;
 const crack=6.5+Math.sin(y*1.1)*1.2-y*.12;if(y<13&&Math.abs(u-crack)<.55||y>=13&&y<19&&Math.abs(u-crack-1)<.5)return[96,86,78,.1];if(g[Y*w+X]>.975)k*=.84;return[...sh(c,k),.2]}};
/** What burns in the lamp: six pictures of one flame, as boxes a texel thick that take turns. */
const FIRE=6,fire=i=>(f,w,h)=>f!='north'&&f!='south'?()=>null:(x,y)=>{const v=(h-.5-y)/h,a=i/FIRE*Math.PI*2,mid=(w-1)/2+Math.sin(a+v*4.2)*v*1.5,wide=(w/2-.2)*Math.min(1,.62+v*1.7)*Math.max(0,1-Math.max(0,v-.28)/(.66+.12*Math.sin(a*2+1)))**.8,q=1-Math.abs(x-mid)/Math.max(.01,wide);
 if(q<0||wide<.35)return null;return q>.52&&v<.6?[255,250,216,1]:q>.2&&v<.82?[255,214,120,1]:[214,140,52,1]};
/** The lamp that carries saved flames away. Horn panes would hide the flame, so it is open between its bars. */
function lamp(m,x,y,z){const I=iron([92,88,88],{rust:.12}),c=(p,q)=>m.cube('lamp',p,q,I);c([x-2.2,y-.6,z-2.2],[4.4,1,4.4]);c([x-1.2,y+.4,z-1.2],[2.4,.6,2.4]);for(const a of[-1,1])for(const b of[-1,1])c([x+a*1.85-.3,y+.4,z+b*1.85-.3],[.6,5.6,.6]);
 c([x-2.2,y+5.8,z-2.2],[4.4,.9,4.4]);c([x-1.4,y+6.7,z-1.4],[2.8,1,2.8]);c([x-.3,y+7.7,z-.9],[.6,2,1.8]);
 m.bone('flame','lamp',[x,y+1,z]);for(let i=0;i<FIRE;i++){m.bone('flame_'+i,'flame',[x,y+1,z]);for(const r of[45,-45])m.cube('flame_'+i,[x-1.75,y+1,z-.25],[3.5,5,.5],fire(i),{rot:[0,r,0]})}}
/** Rest places of its legs, right ones: hip, knee, fetlock, hoof. */
export const LEGS={front:[[3.3,25,-11.5],[3.4,12.6,-12.3],[3.4,4.4,-11.8],[3.4,1.6,-12.8]],back:[[3.6,25,10.8],[3.7,13.4,13.4],[3.7,4.6,12],[3.7,1.6,11]]};
export const LAMP=[0,59.4,-31];
export function sorrow(){const m=new Fig('sorrow',512,512,23),B=(n,p,q,r)=>m.bone(n,p,q,r),H=hide(),S=[-1,1],side=s=>s>0?'right':'left';
 B('root',null,[0,0,0]);B('body','root',[0,26,0]);for(const[n,z]of[['front',-10],['middle',0],['rear',10]])B(n,'body',[0,28,z]);
 B('neck','body',[0,29,-13]);B('neck_top','neck',[0,36.5,-18.5]);B('look','neck_top',[0,41,-20]);B('head','look',[0,41,-20]);B('tail','rear',[0,30.5,15.4]);B('tail_end','tail',[0,20,18.4]);
 m.cube('front',[-4.8,20.4,-11],[9.6,10,7],ribs);m.cube('front',[-4.4,20.6,-15],[8.8,10.6,4.6],H);m.cube('front',[-2.6,29.8,-13.4],[5.2,2,9.4],H);
 m.cube('middle',[-4.8,20.4,-4.2],[9.6,10,7.4],ribs);m.cube('middle',[-4.4,21.6,2.6],[8.8,9,3],ribs);m.cube('middle',[-2.6,29.8,-4.2],[5.2,2,9.4],H);
 m.cube('rear',[-4.4,21.6,4.8],[8.8,9,3.2],ribs);m.cube('rear',[-5.1,21,7],[10.2,10.4,8.6],H);m.cube('rear',[-2.6,29.8,5],[5.2,2,9],H);m.cube('rear',[-3.6,24,14.8],[7.2,6.4,1.6],H);
 for(const s of S)for(const[e,P]of Object.entries(LEGS)){const[p,k,f,h]=P.map(v=>[v[0]*s,v[1],v[2]]),n=`leg_${e}_${side(s)}`;B(n,'body',p);B(n+'_lower',n,k);B(n+'_hoof',n+'_lower',f);
  plank(m,n,k,p,3.6,e=='back'?5.4:4.6,H,{face:[0,0,-1]});m.cube(n+'_lower',[k[0]-1.5,k[1]-1.4,k[2]-1.7],[3,3,3.4],hide(1.25));plank(m,n+'_lower',f,k,2,2.3,hide(.95,.6));
  m.cube(n+'_hoof',[f[0]-1.4,f[1]-1.1,f[2]-1.5],[2.8,2.2,3],hide(1,.1));plank(m,n+'_hoof',h,f,2.1,2.3,hide(1,.1));m.cube(n+'_hoof',[h[0]-1.8,0,h[2]-2.4],[3.6,2.2,4.2],(q,w,H2,r)=>(x,y)=>[...dim(sh([58,52,50],(.7+r()*.5)*(y?1:1.5)),q),0]);
  for(const o of S)plank(m,n+'_hoof',[f[0]+o*1.4,h[1]-.4,f[2]+.9],[f[0]+o*1,f[1]+1.6,f[2]+.7],1.6,1.6,hair([138,132,126],{hem:3}))}
 // neck, bowed; long head
 plank(m,'neck',[0,26.5,-12.5],[0,34.5,-17],6,8.4,H,{face:[0,.5,-1]});plank(m,'neck',[0,33,-16.4],[0,38,-19.3],4.9,7,H,{face:[0,.5,-1]});plank(m,'neck_top',[0,36,-18.2],[0,42.6,-22.2],4.3,6.1,H,{face:[0,.5,-1]});
 const t=(a,b)=>[0,41.4-a*.86+b*.42,-22.6-a*.5-b*.8],F=[0,.42,-.8];plank(m,'head',t(5,0),t(-1.4,0),5.2,5.4,H,{face:F});plank(m,'head',t(11.4,.3),t(4.4,.4),4,4.2,H,{face:F});plank(m,'head',t(13.4,.2),t(11,.2),4.4,4.4,hide(.72),{face:F});plank(m,'head',t(11,-2.2),t(2,-2.8),3,1.6,hide(.8),{face:F});
 for(const s of S){B('ear_'+side(s),'head',[s*1.7,42.8,-20.8]);m.cube('ear_'+side(s),[s*1.7-.6,42.6,-21.6],[1.2,3.6,1.7],hide(1.1),{rot:[14,0,-s*14]});plank(m,'head',[s*2.8,38.9,-23.8],[s*2.7,41.2,-22.6],.5,1.6,flat([20,16,18,0]),{face:F})}
 // his face, tied over its own with strips of the pall
 B('mask','head',t(5,3));{const a=t(10.2,3),b=t(1.7,3);plank(m,'mask',a,b,MW/4,.5,mask,{face:F,over:0,px:4});plank(m,'mask',t(10.4,2.3),t(1.6,2.3),5,1,leather([62,54,50]),{face:F})}
 const strip=cloth(PALL,{k:.7});for(const q of[4,8.4])for(const s of S)plank(m,'mask',t(q,-2.6).map((v,i)=>i?v:s*2.95),t(q-.6,2.8).map((v,i)=>i?v:s*2.75),1.2,.4,strip,{face:[s,0,0]});plank(m,'mask',[-2.4,41.2,-19.4],[2.4,41.2,-19.4],1.2,.4,strip,{face:[0,1,1]});run(m,'mask',[[2.9,37,-21.4],[4,33,-20.8],[3.8,28.8,-21.2]],1.3,.4,i=>i?cloth(PALL,{hem:6}):strip,{face:[1,0,0]});
 const M=hair([100,96,95],{hem:8,tip:.6});for(let i=0;i<7;i++){const y=43.4-i*1.9,z=-20.4+i*1.15,s=i%2?1:-1,b=i<3?'neck_top':'neck';plank(m,b,[s*(3.6+hash(i,2)),y-9-hash(i,3)*4,z+1.4],[s*.5,y+.5,z],2.6,.7,M,{face:[s,.2,0]});if(i<5)plank(m,b,[-s*3.4,y-6-hash(i,5)*3,z+1.2],[-s*.4,y+.5,z],2.4,.7,M,{face:[-s,.2,0]})}plank(m,'head',[1.2,38.6,-25.6],[.4,44,-22.2],1.4,.6,M);
 for(const[x,l]of[[-1.2,1],[.2,.4],[1.4,2.4]])for(const[b,P,h]of[['tail',[[x*.5,31,15.4],[x*1.1,26,18.2],[x*1.2,19,18.6]],0],['tail_end',[[x*1.2,20,18.4],[x*1.7,l,19.8]],10]])run(m,b,P,2.2,1.9,hair([100,96,95],{hem:h,tip:h?.55:1}),{face:[0,0,1]});
 // the pall: funeral cloth, once fine, faded to ash, in heavy panels down both sides
 const top=cloth(PALL,{k:.8}),low=cloth(PALL,{wet:.45,hem:5,edge:BRASS,dark:.62,k:.8});for(const[n,z,d]of[['front',-10.6,6.8],['middle',-4,8.6],['rear',4.4,10.8]])m.cube(n,[-5.5,30.6,z],[11,1,d],top);
 for(const s of S){for(const[n,z]of[['front',-9.4],['middle',.1],['rear',9.6]])B(`pall_${n}_${side(s)}`,n,[s*5.4,31,z]);
  for(let i=0;i<8;i++){const n=`pall_${i<3?'front':i<5?'middle':'rear'}_${side(s)}`,z=-13.2+i*3.8,b=s*(5.7+(i==7?.4:i==0?-.7:0));plank(m,n,[b+s*.9,22,z],[b-s*.4,31.4,z],4.1,.6,top,{face:[s,.1,0]});plank(m,n,[b+s*(1.3+hash(i,s)*.7),10.8+hash(i,s,2)*3.2-(i==3?1.5:0),z],[b+s*.9,22.4,z],4.1,.6,low,{face:[s,.1,0]})}
  B('pall_breast_'+side(s),'front',[s*2.4,30,-15.4]);for(const i of[0,1])plank(m,'pall_breast_'+side(s),[s*(1.5+i*3),15.4+hash(i,7,s)*2.4,-17],[s*(1.3+i*2.5),30,-15.5],3.2,.6,low,{face:[0,.1,-1]})}
 B('pall_back','rear',[0,31,16]);for(let i=0;i<3;i++)plank(m,'pall_back',[(i-1)*4,13+hash(i,8)*2,17.2],[(i-1)*3.4,31,16],4,.6,low,{face:[0,.1,1]});
 // the empty saddle, polished: the one thing that is cared for, and the only warm color it has
 const saddle=(f,w,h,r)=>(x,y)=>{let k=.92+r()*.12,c=[104,56,38];if(f=='up'||f=='north'||f=='south'){const u=Math.abs(x-(w-1)/2)/(w/2);k*=1.18-u*.34;k*=1+.42*Math.exp(-(u*u)*4)*Math.exp(-(((y+.5)/h-(f=='up'?.45:.18))**2)*14)}if(y==h-1)k*=.66;if(x==0||x==w-1)k*=.74;return[...dim(sh(c,k),f),0]};
 B('saddle','middle',[0,31.6,-3]);const D=(p,q,o)=>m.cube('saddle',p,q,saddle,o);D([-3.4,31.6,-7],[6.8,1.4,8]);D([-3,32.6,-7.6],[6,3.4,1.5],{rot:[-12,0,0]});D([-3.4,32.6,.2],[6.8,4.2,1.5],{rot:[14,0,0]});m.cube('saddle',[-.8,35.6,-8.2],[1.6,1.4,1.4],iron([150,138,112],{rust:0}));for(const s of S)plank(m,'saddle',[s*7.7,20.4,-3],[s*5.2,32.2,-3],3.8,.6,saddle,{face:[s,0,0]});
 // boots of two different men stand in its stirrups, turned backward, as for a rider who is dead
 for(const[s,c,tall]of[[1,[58,54,54],8.6],[-1,[98,82,64],5.6]]){const n='stirrup_'+side(s),x=s*8,L=leather(c),I=iron([118,118,124]);B(n,'middle',[s*7,19,-3]);plank(m,n,[x,10.4,-3],[s*7.2,19,-3],.7,.5,leather());m.cube(n,[x-1.7,8.6,-4],[3.4,.6,2],I);for(const o of S)m.cube(n,[x+o*1.7-.25,8.6,-3.4],[.5,2.6,.8],I);
  m.cube(n,[x-1.4,9.2,-4.6],[2.8,2.4,6],L);m.cube(n,[x-1.45,9,-4.8],[2.9,.6,6.4],leather([38,34,34]));m.cube(n,[x-1.5,11.4,-4.7],[3,tall-3,3.2],(f,w,h,r)=>{const b=L(f,w,h,r);return f=='up'?()=>[14,12,14,0]:b});m.cube(n,[x-1.7,8+tall,-4.9],[3.4,1,3.6],(f,w,h,r)=>f=='up'?(i,j)=>i&&j&&i<w-1&&j<h-1?[14,12,14,0]:[...sh(c,1.2),0]:leather(sh(c,1.15))(f,w,h,r))}
 // of the fallen, a little: a cloak rolled behind the saddle, three swords, one helmet, half a shield
 B('load','rear',[0,32,7]);const roll=(c,y,z,w,d)=>{m.cube('load',[-w/2,y,z],[w,d,d],cloth(c,{k:.8}),{rot:[8,0,0]});for(const x of[-w/2+2,w/2-3])m.cube('load',[x,y-.3,z-.3],[1,d+.6,d+.6],leather([66,54,46]),{rot:[8,0,0]})};roll([84,84,88],31.6,3.2,12.4,4.2);roll([98,90,78],31.5,7.8,10.6,3.4);
// a blade is flat, light along its edges and dark in its groove, and it runs to a point
 const blade=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const q=g[y*w+x],e=w>2&&(x==0||x==w-1),groove=w>=5&&x==(w-1)/2;let c=sh([126,131,140],.9+q*.16);if(e)c=sh([188,193,200],.92+q*.12);if(groove)c=sh([58,61,70],.9+q*.2);if(!e&&q>.965)c=[112,74,52];return[...dim(c,f),0]}};
 const bare=(p,v,L,wide,guard,grip)=>{const l=Math.hypot(...v),u=v.map(q=>q/l),at=t=>p.map((q,i)=>q+u[i]*t),f=[1,.05,0],o={face:f},up=[0,-u[2],u[1]].map(q=>q),n=Math.hypot(...up),side=up.map(q=>q/n),G=iron(guard),across=(t,k)=>at(t).map((q,i)=>q+side[i]*k);
  plank(m,'load',at(-.9),at(.3),1.6,1.6,G,o);plank(m,'load',at(.3),at(3.4),1,1,leather(grip),o);plank(m,'load',across(3.6,-2.6),across(3.6,2.6),1,1.4,G,o);
  const e={...o,over:0};plank(m,'load',at(4),at(L-4),wide,.4,blade,e);plank(m,'load',at(L-4),at(L-1.5),wide-1,.4,blade,e);plank(m,'load',at(L-1.5),at(L),.8,.4,blade,e)};plank(m,'load',[8.9,22.6,8.6],[8.5,34.4,9.4],1.4,.5,leather([66,54,46]),{face:[1,0,0]});
 bare([8.3,34,15.6],[.02,-.14,-1],18.5,2.5,[112,104,88],[70,46,36]);bare([8.05,30.2,14.6],[.02,-.27,-1],15.5,2.5,[96,98,106],[44,44,50]);bare([7.9,26.4,13],[.02,-.42,-1],16.5,2.5,[126,102,64],[84,66,44]);
 for(const z of[11.4,4])plank(m,'load',[8.1,z>9?23.6:20.6,z],[6.3,32,z],1,2,leather([66,54,46]),{face:[1,0,0]});
 for(let i=-2;i<=2;i++){const h=9.4-i*i*1.1,cut=i>0?2.6*i:0;m.cube('load',[-8.55,29-h/2,8+i*1.9-.95],[.9,h-cut,1.95],(f,w,hh,r,q)=>{const b=wood([92,84,76])(f,w,hh,r,q);return(x,y)=>!cut&&y<2||y>hh-3||i==-2?[...sh([104,104,110],.8+r()*.4),0]:b(x,y)})}m.cube('load',[-9.3,27.7,6.7],[1.4,2.6,2.6],iron([112,112,118]));
 B('helmet','load',[-7,31.5,14.6]);plank(m,'helmet',[-8.4,24,14.6],[-6.8,31.8,14.6],.5,.5,leather());helm(m,'helmet',[-8.8,18.4,14.6],iron([112,112,120],{rust:.07}),.8,{rot:[6,70,0]});
 // the lamp hangs from a bent rod, well ahead of its brow
 const R=iron([84,80,82],{rust:.1});B('rod','body',[5.4,31,6]);B('rod_front','body',[2.6,60,-12]);run(m,'rod',[[6.2,29,6.4],[5.8,44,4.6],[5,53,-1],[3.6,58.6,-8],[2.2,60.6,-15]],1,1,R,{face:[1,0,0]});run(m,'rod_front',[[2.2,60.6,-15],[.8,61,-23],[0,60,-31]],.9,.9,R,{face:[1,0,0]});B('lamp','body',LAMP);plank(m,'lamp',[0,57.6,-31],[0,60,-31],.5,.5,R);lamp(m,0,48,-31);
 m.pack();
 // GeckoLib takes what glows out of the ordinary picture, so a faint glow would be a hole: only the fire shines
 for(let i=3;i<m.glow.length;i+=4)if(m.glow[i]<200)m.glow.fill(0,i-3,i+1);else m.glow[i]=255;return m}
export const FLAMES=FIRE;
