// Sorrow: a war horse whose rider fell. It wears his death mask and gathers what the fallen leave, looking for what was
// his. Nothing is ever put on the empty saddle. It faces -Z, +X is its right; the back is 1.7 blocks high.
import{Fig,plank,run,skirt,cloth,leather,wood,iron,mail,hair,gold,flat,lantern,helm,sword,dim,cl,sh,mix,noise,hash}from'./stuff.mjs';
const HIDE=[74,66,66],PALL=[70,56,74],BRASS=[164,132,78];
const hide=(k=1,sock)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=r()*9;return(x,y)=>{let q=k*(.8+g[y*w+x]*.3)*(noise(x*.5+o,y*.18)>.6?1.28:1)*(x%4==1?.86:1);let c=sh(HIDE,q);if(sock&&y>h*sock)c=mix(c,[150,142,132],.6);if(x==0||x==w-1)c=sh(c,.8);return[...dim(c,f),0]}};
/** A gaunt barrel: ribs show. */
const ribs=(f,w,h,r)=>{const b=hide()(f,w,h,r);return(x,y)=>{const c=b(x,y);if(f=='east'||f=='west'){const k=(x+(y>>3))%4;return[...sh(c.slice(0,3),k==0?1.4:k==2?.66:1),0]}return c}};
const MW=26,MH=34,mask=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());if(f!='north')return()=>null;return(X,Y)=>{let x=X*22/26,y=Y*30/34;const u=(X-12.5)*22/26,a=Math.abs(u),wide=y<5?6+y*1.05:y<17?11:11-(y-17)*.58;if(a>wide)return null;let c=[222,216,200],k=1.03-a*.017;
 if(a>wide-1)k*=.72;const yy=y;y=Math.floor(y);const eye=0;if(y==9&&a>2.5&&a<8.5||y==8&&a>4&&a<7.6)k*=.82;if(y==10&&a>2.6&&a<8.2)k*=.76;if(y==12&&a>3&&a<8){c=[92,78,72];k=1}else if(y==11&&a>3.4&&a<7.4)k*=.92;else if(y==13&&a>4&&a<7.4)k*=.86;
 if(a<1.2&&y>9&&y<19)k*=u>0?.84:1.06;if(y==19&&a<2.8)k*=.66;if(y==22&&a<4.2){c=[128,98,90];k=1}else if((y==21||y==23)&&a<3.2)k*=.84;if(y>14&&y<20&&a>7)k*=.85;
 const crack=6.5+Math.sin(y*1.1)*1.2-y*.12;if(y<13&&Math.abs(u-crack)<.55||y>=13&&y<19&&Math.abs(u-crack-1)<.5)return[96,86,78,.1];if(g[Y*w+X]>.975)k*=.84;return[...sh(c,k),.2]}};
export function horse(){const m=new Fig('sorrow',512,512,23),B=(n,p,q,r)=>m.bone(n,p,q,r);
 B('root',null,[0,0,0]);B('body','root',[0,26,0]);B('neck','body',[0,29,-13]);B('look','neck',[0,41,-20]);B('head','look',[0,41,-20]);B('tail','body',[0,29,15]);B('load','body',[0,33,8]);
 const H=hide();
 m.cube('body',[-4.8,20.4,-11],[9.6,10,14],ribs);m.cube('body',[-4.4,21.6,2.6],[8.8,9,5],ribs);m.cube('body',[-5.1,21,7],[10.2,10.4,8.6],H);m.cube('body',[-4.4,20.6,-15],[8.8,10.6,4.6],H);m.cube('body',[-2.6,29.8,-13.4],[5.2,2,27],H);m.cube('body',[-3.6,24,14.8],[7.2,6.4,1.6],H);
 // four thin legs: joints wider than the bone, the near fore a little ahead, one hind foot resting
 const leg=(n,x,z,P)=>{B(n,'body',[x,22,z]);const[k,f,h]=P;plank(m,n,k,[x,24.5,z],3.4,4.4,H,{face:[0,0,-1]});m.cube(n,[k[0]-1.5,k[1]-1.4,k[2]-1.7],[3,3,3.4],hide(1.25));plank(m,n,f,k,2,2.2,hide(.95,.55));m.cube(n,[f[0]-1.4,f[1]-1,f[2]-1.5],[2.8,2,3],hide(1,.1));plank(m,n,h,f,2,2.2,hide(1,.1));m.cube(n,[h[0]-1.8,0,h[2]-2.4],[3.6,2.2,4.2],(q,w,H2,r)=>(x2,y)=>[...dim(sh([62,54,50],(.7+r()*.5)*(y?1:1.5)),q),0]);
  for(const s of[-1,1])plank(m,n,[f[0]+s*1.4,h[1]-.4,f[2]+.8],[f[0]+s*1,f[1]+2.4,f[2]+.6],1.6,1.6,hair([150,140,128],{hem:3}))};
 leg('leg_front_right',3.2,-11.5,[[3.4,12.4,-13.4],[3.4,4.4,-13.6],[3.4,1.6,-14.6]]);leg('leg_front_left',-3.2,-11.5,[[-3.4,12.4,-12],[-3.4,4.4,-11.6],[-3.4,1.6,-12.4]]);leg('leg_back_right',3.6,10.5,[[3.7,13,13.4],[3.7,4.6,12.2],[3.7,1.6,11.2]]);leg('leg_back_left',-3.6,10.5,[[-3.7,13.4,12],[-3.7,5,9],[-3.7,2,8.4]]);
 // neck, bowed; long head
 plank(m,'neck',[0,26.5,-12.5],[0,34.5,-17],6,8.4,H,{face:[0,.5,-1]});plank(m,'neck',[0,33,-16.4],[0,39.5,-20.2],4.8,6.8,H,{face:[0,.5,-1]});plank(m,'neck',[0,38.4,-19.6],[0,42.6,-22.2],4.2,6,H,{face:[0,.5,-1]});
 const t=(a,b)=>[0,41.4-a*.86+b*.42,-22.6-a*.5-b*.8];plank(m,'head',t(5,0),t(-1.4,0),5.2,5.4,H,{face:[0,.42,-.8]});plank(m,'head',t(11.4,.3),t(4.4,.4),4,4.2,H,{face:[0,.42,-.8]});plank(m,'head',t(13.4,.2),t(11,.2),4.4,4.4,hide(.72),{face:[0,.42,-.8]});plank(m,'head',t(11,-2.2),t(2,-2.8),3,1.6,hide(.8),{face:[0,.42,-.8]});
 for(const s of[-1,1]){m.cube('head',[s*1.7-.6,42.6,-21.6],[1.2,3.6,1.7],hide(1.1),{rot:[14,0,-s*14]});plank(m,'head',[s*2.8,38.9,-23.8],[s*2.7,41.2,-22.6],.5,1.6,flat([20,16,18,0]),{face:[0,.42,-.8]})}
 // his face, tied over its own with strips of the pall
 B('mask','head',t(5,3));{const a=t(10.2,3),b=t(1.7,3);plank(m,'mask',a,b,MW/4,.5,mask,{face:[0,.42,-.8],over:0,px:4});plank(m,'mask',t(10.4,2.3),t(1.6,2.3),5,1,leather([70,52,46]),{face:[0,.42,-.8]})}
 const strip=cloth(PALL,{k:.7});for(const q of[4,8.4])for(const s of[-1,1])plank(m,'mask',t(q,-2.6).map((v,i)=>i?v:s*2.95),t(q-.6,2.8).map((v,i)=>i?v:s*2.75),1.2,.4,strip,{face:[s,0,0]});plank(m,'mask',[-2.4,41.2,-19.4],[2.4,41.2,-19.4],1.2,.4,strip,{face:[0,1,1]});run(m,'mask',[[2.9,37,-21.4],[4,33,-20.8],[3.8,28.8,-21.2]],1.3,.4,i=>i?cloth(PALL,{hem:6}):strip,{face:[1,0,0]});
 const M=hair([110,102,98],{hem:8,tip:.6});for(let i=0;i<7;i++){const y=43.4-i*1.9,z=-20.4+i*1.15,s=i%2?1:-1;plank(m,'neck',[s*(3.6+hash(i,2)),y-9-hash(i,3)*4,z+1.4],[s*.5,y+.5,z],2.6,.7,M,{face:[s,.2,0]});if(i<5)plank(m,'neck',[-s*3.4,y-6-hash(i,5)*3,z+1.2],[-s*.4,y+.5,z],2.4,.7,M,{face:[-s,.2,0]})}plank(m,'head',[1.2,37.4,-26.2],[.4,44,-22.2],1.6,.6,M);plank(m,'head',[-1.4,39,-25.6],[-.4,44,-22.2],1.6,.6,M);
 for(const[x,l]of[[-1.2,1],[.2,0],[1.4,2.4]])run(m,'tail',[[x*.5,31,15.4],[x*1.1,26,18.2],[x*1.3,14,18.8],[x*1.7,l,19.8]],2.2,1.9,i=>i>1?hair([110,102,98],{hem:9,tip:.55}):hair([110,102,98],{hem:0}),{face:[0,0,1]});
 // the pall: funeral cloth, once fine, in heavy panels down both sides
 const top=cloth(PALL,{k:.9}),low=cloth(PALL,{wet:.5,hem:9,edge:BRASS});m.cube('body',[-5.5,30.6,-10.6],[11,1,25.6],top);
 for(const s of[-1,1])for(let i=0;i<8;i++){const z=-13.2+i*3.8,b=s*(5.7+(i==7?.4:i==0?-.7:0));plank(m,'body',[b+s*.9,22,z],[b-s*.4,31.4,z],4.1,.6,top,{face:[s,.1,0]});plank(m,'body',[b+s*(1.3+hash(i,s)*.7),10.4+hash(i,s,2)*3.4-(i==3?1.5:0),z],[b+s*.9,22.4,z],4.1,.6,low,{face:[s,.1,0]})}
 for(let i=0;i<3;i++){plank(m,'body',[(i-1)*3.9,13+hash(i,7)*2,-16.7],[(i-1)*3.2,30,-15.4],4,.6,low,{face:[0,.1,-1]});plank(m,'body',[(i-1)*4,13+hash(i,8)*2,17.2],[(i-1)*3.4,31,16],4,.6,low,{face:[0,.1,1]})}
 // the empty saddle, polished: the one thing that is cared for
 const S=leather([96,58,40]);m.cube('body',[-3.4,31.6,-7],[6.8,1.4,8],S);m.cube('body',[-3,32.6,-7.6],[6,3.4,1.5],S,{rot:[-12,0,0]});m.cube('body',[-3.4,32.6,.2],[6.8,4.2,1.5],S,{rot:[14,0,0]});m.cube('body',[-.8,35.6,-8.2],[1.6,1.4,1.4],gold(BRASS));for(const s of[-1,1]){plank(m,'body',[s*6.9,18.6,-3],[s*4.6,32,-3],3.6,.6,S,{face:[s,0,0]});plank(m,'body',[s*7.5,13,-3],[s*7.2,19,-3],.7,.5,leather());m.cube('body',[s*7.5-1.3,12.2,-4],[2.6,.7,2],iron());m.cube('body',[s*7.5-1.3,12.8,-3.3],[.5,2.2,.6],iron());m.cube('body',[s*7.5+.8,12.8,-3.3],[.5,2.2,.6],iron())}
 // the load behind it: a chest, rolled cloaks, shields, a sheaf of blades that stands up like a crest
 const W=wood([102,76,54],{nail:[176,140,76]});m.cube('load',[-6.4,31.4,4.6],[12.8,8,9],W);m.cube('load',[-6.8,39,4.2],[13.6,1.7,9.8],W);for(const x of[-4.4,3.2])m.cube('load',[x,31.2,4],[1.3,9.8,10.2],iron([96,90,92]));
 [[41.8,-3.6,[98,52,50]],[41.8,.4,[80,84,72]],[41.8,4.2,[124,110,88]],[44.6,-1.7,[74,82,94]],[44.6,2.2,[92,78,72]]].forEach(([y,x,c],i)=>{m.cube('load',[x-1.8,y-1.3,3.4+hash(i,1)],[3.7,3.3,11],cloth(c,{k:.75}),{rot:[0,0,hash(i,4)*30]});m.cube('load',[x-1.95,y-1.5,6.4],[4,3.7,1],leather(),{rot:[0,0,hash(i,4)*30]})});
 const blade=iron([150,156,170],{rust:.08,edge:.1});for(const[x,z,dx,dz,L]of[[-3.4,10,-.5,.35,25],[-1,8,-.16,.12,29],[1.6,9,.2,.3,27],[3.8,8,.5,.05,23],[.4,11,.02,.62,24]])sword(m,'load',[x+dx*L*.72,40+L*.72,z+dz*L*.72],[-dx,-1,-dz],L*.8,blade,{face:[.35,0,-1]});
 run(m,'load',[[-2.4,40,12],[-3.6,54,15],[-4.4,66,17]],1,1,wood());plank(m,'load',[-4.5,54,17.6],[-4.3,65.4,17],6.6,.5,cloth([104,50,48],{hem:9,edge:BRASS}),{face:[.5,0,-1]});
 const shield=(s,y,z,c)=>{for(let i=-2;i<=2;i++){const h=9.4-i*i*1.1;m.cube('load',[s*8.1-.45,y-h/2,z+i*1.9-.95],[.9,h,1.95],(f,w,hh,r,q)=>{const b=wood(c)(f,w,hh,r,q);return(x,yy)=>yy<2||yy>hh-3||Math.abs(i)==2?[...sh([120,120,128],.8+r()*.4),0]:b(x,yy)})}m.cube('load',[s*8.6-.7,y-1.3,z-1.3],[1.4,2.6,2.6],iron())};shield(1,30,9.4,[108,56,50]);shield(-1,30,9.4,[72,84,92]);
 // helmets hang along its flanks on cords
 for(const[s,z,y,c,k]of[[1,2.6,20.5,[140,142,152],.8],[-1,2.4,19.6,[150,124,80],.8],[1,14.4,17.5,[96,92,98],.72],[-1,14.4,18,[140,142,152],.75]]){plank(m,'load',[s*8.6,y+5,z],[s*6.6,32,z],.4,.4,leather());helm(m,'load',[s*8.8,y,z],iron(c),k,{rot:[6,-s*70,0]})}
 // a lamp on a bent rod over its brow
 run(m,'load',[[0,36,2],[0,52,-6],[0,59.5,-15],[0,59.5,-26]],.9,.9,iron([86,78,78]),{face:[1,0,0]});plank(m,'load',[0,56.4,-26],[0,59.6,-26],.5,.5,iron());B('lamp','load',[0,59,-26]);lantern(m,'lamp',[0,48.6,-26],1);
 return m.pack()}
