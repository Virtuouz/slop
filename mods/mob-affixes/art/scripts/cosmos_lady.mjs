// The lady of the cosmos, concept model: a whole upright woman of night-dark armor above a black spire, a city for a
// crown, three gold rings behind her, hair and veils like nebulas. 16 units = 1 block, crown top about 14 blocks, ring tips 15.
// Facing -Z. "r" is her right hand side (+X is her left), "l" her left.
import fs from'node:fs';
import{Model,png,sh,mix,cl,h2,strut,at}from'./cosmos_lady_lib.mjs';

// ---- painters
const out=(c,f,g=0)=>[...sh(c,f=='down'?.6:f=='up'?1.14:1),g];
const seedOf=c=>Math.abs(c.from[0]*13.7+c.from[1]*3.1+c.from[2]*7.9+c.size[0])%97;
const DEEP=[34,22,62],INK=[21,16,38],RIM=[104,112,190],VIOLET=[74,48,128],LILAC=[142,108,214],COLD=[222,234,255],GOLD=[190,148,66];
/** Night armor: overlapping plates with a lit upper edge and a dark seam, a ridge, and stars held inside. */
const night=({plate=9,base=INK,stars=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length;return(x,y)=>{
 const u=Math.abs(x-(w-1)/2),v=y+Math.floor(u*.6),p=((v%plate)+plate)%plate;let k=1.08-p/plate*.2,col=base;
 if(p==0){col=mix(base,RIM,.4);k=1}else if(p==plate-1)k=.79;
 if(w>7&&Math.abs(u-Math.floor(w*.3))<.6&&p>1)k*=1.25;if(w>4&&u<1&&p>1)k*=.8;
 if(x==0||y==0){k*=1.1;if(w>3&&p)col=mix(col,RIM,.45)}if(x==w-1||y==h-1)k*=.8;
 const n=h2(x+s*3,y+s);if(stars&&n>1-.006*stars&&p>1&&p<plate-1)return[...COLD,1];if(stars&&n<.012&&p>1)return[...LILAC,.7];
 return out(sh(col,k),f,p==0&&w>3?.22:0)}};
/** Gold: hammered bands with a bright rim. glow: a faint light of its own. */
const gold=(glow=0)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const long=h>=w,a=long?y:x,b=long?x:y,t=long?w:h;let k=a%6==0?.74:a%6==1?1.24:(a+b)%2?1.04:.95;if(t>1&&b==0)k*=1.15;if(t>2&&b==t-1)k*=.76;
 if(h2(a+s,b)>.93)return[255,228,150,Math.max(.7,glow)];return out(sh(GOLD,k),f,glow)}};
const white=(f,w,h,r,c)=>(x,y)=>[...(h2(x,y+seedOf(c))>.7?[168,190,255]:(x==0||x==w-1)&&w>1?[196,212,255]:COLD),1];
/** Lightning held still: a white heart and a violet skin. */
const bolt=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const e=w>1&&(x==0||x==w-1),n=h2(x+s,y);return e?[...(n>.5?LILAC:[180,160,255]),1]:[...(n>.8?[196,212,255]:[244,248,255]),1]}};
/** A hanging sheet: long folds, torn holes, and an end that comes apart into specks. Fully clear or fully solid.
 *  kind 'veil' falls in folds; 'neb' is hair, drawn in flowing strands with clouds in them. */
const sheet=(kind,{tone=0,fray=.34,holes=5,seed=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+seed*7;
 if(f!='north'&&f!='south')return()=>[0,0,0,-1];
 const hs=[...Array(holes)].map((_,i)=>({x:h2(s,i)*w,y:h*(.3+h2(s+1,i)*.62),a:1+h2(s+2,i)*w*.09,b:3+h2(s+3,i)*h*.1}));
 const tongue=x=>{const q=Math.floor(x/3),a=h2(q,s),b=h2(x,s+5);return h*(1-fray*(a*a*.9+b*.22))};
 return(x0,y)=>{const x=f=='south'?w-1-x0:x0,t=y/h,n=h2(x+s*5,y+s*11);
  if(y>tongue(x))return n>.975&&y<tongue(x)+h*.1?[...COLD,1]:[0,0,0,-1];
  if(t>.7&&n<(t-.7)*1.3&&h2(Math.floor(x/2)+s,Math.floor(y/2))<.55)return[0,0,0,-1];
  for(const o of hs){const d=Math.hypot((x-o.x+Math.sin(y*.35)*1.6)/o.a,(y-o.y)/o.b);if(d<1)return[0,0,0,-1];if(d<1.35)return[...LILAC,.55]}
  const edge=x<1||x>w-2;if(edge&&h2(Math.floor(y/4),s+x)<.3)return[0,0,0,-1];
  if(kind=='neb'){const wave=x+Math.sin(y*.09+s)*4+Math.sin(y*.031+s*2)*7,strand=((Math.floor(wave)%7)+7)%7,cloud=Math.sin(x*.19+y*.047+s)+Math.sin(x*.07-y*.11+s*3)+h2(Math.floor(x/3),Math.floor(y/5)+s)*.9;
   if(t>.45&&strand==6&&h2(Math.floor(wave/7)+s,9)<t)return[0,0,0,-1];
   let col=mix(VIOLET,LILAC,.35+(cloud-.6)*.45);col=mix(col,DEEP,(t-.55)*.9);let k=[1.05,1.01,.98,.95,.98,1.02,.98][strand];
   if(n>.996)return[...COLD,1];if(cloud>2.1&&strand<2)return[...COLD,.8];
   return[...sh(col,k),strand<2&&cloud>1.2?.45:.12]}
  const fold=x+Math.floor(Math.sin(y*.05+s)*2.4),q=(((fold+s)%9)+9)%9|0,k=[1.13,1.07,1,.94,.9,.89,.93,.99,1.05][q];let col=mix(tone?VIOLET:[52,34,96],[104,76,170],t-.1);
  if(f=='south')col=sh(col,.8);
  if(n>.998)return[...COLD,1];if(y<3)return out(sh(GOLD,y==1?1.2:.7),f,.15);
  if(t>.6&&q==0)return[...mix(col,LILAC,.6),.4];return[...sh(col,k),0]}};
/** Falling light: broken threads. */
const rain=(seed=0)=>(f,w,h,r,c)=>{const s=seedOf(c)+seed;return(x,y)=>{if(f!='north'&&f!='south')return[0,0,0,-1];if(x%4!=1||h2(x,s)<.25)return[0,0,0,-1];const v=(y+Math.floor(h2(x+1,s)*40))%23;if(v>13||h2(x,Math.floor(y/3)+s)<.15)return[0,0,0,-1];return[...(v>10?COLD:v>5?LILAC:VIOLET),1]}};
/** The spire: courses of black stone, pilasters, tall lit windows. */
const masonry=(lit=.4)=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length*3;return(x,y)=>{
 const row=Math.floor(y/5),bx=(x+row%2*3)%7,col=x%8,win=Math.floor(x/8)+Math.floor(y/13)*31;
 if(w>5&&f!='up'&&f!='down'&&col>=3&&col<=4&&y%13>=4&&y%13<=10&&x<w-2&&y<h-2){if(h2(win,s)<lit*.8)return[...(y%13<6?[255,230,160]:[214,160,70]),1];return[6,4,14,0]}
 let k=y%5==0?1.25:y%5==4?.72:1;if(bx==0)k*=.76;if(col==0)k*=1.3;if(col==7)k*=.78;if(y<2)k*=1.35;if(x==0||x==w-1)k*=1.3;k*=.92+h2(Math.floor((x+row%2*3)/7),row+s)*.2;
 return out(sh([34,28,60],1+(k-1)*.6),f)}};
/** Her face plate. half: -1 her right, 1 her left, seen with the seam between them. */
const faceHalf=half=>(f,w,h,r,c)=>{const base=night({plate:30,base:[26,20,46],stars:.3})(f,w,h,r,c);if(f!='north')return base;
 return(x,y)=>{// x=0 is at +X
  const u=half>0?x:w-1-x; // u: distance in from the outer edge
  if(u==w-1)return y>1&&y<h-1?[...GOLD,.45]:sh(GOLD,.6).concat(0);
  if(y==5&&u>=2&&u<=w-3)return[...sh(GOLD,u==2?.8:1.25),.2];
  if(y==7&&u>=2&&u<=w-3)return[10,6,20,0];
  if((y==8||y==9)&&u>=1&&u<=w-3)return[...COLD,1];
  if(y==10&&u>=2&&u<=w-4)return[130,150,235,1];
  if(y==11&&u>=2&&u<=w-3)return[60,44,104,0];
  if(u==w-3&&y>=12&&y<=13)return[...sh(DEEP,1.9),0];
  if(y==14&&u>=w-4)return[9,5,18,0];
  if(y==15&&u>=w-4)return[...sh(VIOLET,1.25),0];
  if(u==1&&y>8&&y<15)return[...sh(VIOLET,1.1),0];
  if(u==0)return[...LILAC,.25];
  const k=1.15-u*.04-(y>12?(y-12)*.06:0)+(y==3?.35:0);return[...sh([44,32,80],k),0]}};
const star=(f,w,h,r,c)=>(x,y)=>{const d=Math.abs(x-(w-1)/2)/(w/2)+Math.abs(y-(h-1)/2)/(h/2);return d<.5?[255,255,255,1]:d<1.1?[196,208,255,1]:h2(x,y)>.5?[...VIOLET,1]:[...LILAC,1]};

// ---- the rig
const m=new Model('cosmos_lady',1024,512,11);
const B=(n,p,piv,rot)=>m.bone(n,p,piv,rot);
B('root',null,[0,0,0]);B('spire','root',[0,0,0]);B('float','root',[0,112,0]);B('hips','float',[0,112,0]);B('torso','hips',[0,120,0]);
B('neck','torso',[0,151,0]);B('head','neck',[0,157,0],[1,0,0]);B('face_r','head',[-8,168,-7]);B('face_l','head',[8,168,-7]);
B('crown','head',[0,176,0]);B('city_fine','crown',[0,180,0]);B('pendants_fine','crown',[0,177,0]);
B('halo','torso',[0,166,16]);B('ring1','halo',[0,166,13]);B('ring2','halo',[0,166,17]);B('ring3','halo',[0,166,22]);
for(const[s,n]of[[-1,'r'],[1,'l']]){B('arm_'+n,'torso',[s*15,145,0]);B('forearm_'+n,'arm_'+n,[s*29,123,0]);const H=s<0?[-44,146,-18]:[41,116,-22];
 B('hand_'+n,'forearm_'+n,H);B('fingers_'+n+'_fine','hand_'+n,H);B('bolt_'+n,'hand_'+n,s<0?[-44,143,-25]:[41,126,-27]);
 B('hair_'+n+'1','head',[s*8,172,6]);B('hair_'+n+'2','hair_'+n+'1',[s*34,158,10]);B('hair_'+n+'3','hair_'+n+'2',[s*54,132,12]);
 B('veil_f_'+n,'hips',[s*9,112,-8]);B('veil_s_'+n+'1','hips',[s*13,113,0]);B('veil_s_'+n+'2','veil_s_'+n+'1',[s*25,74,0]);B('mantle_'+n,'torso',[s*14,149,5])}
B('veil_b1','hips',[0,112,9]);B('veil_b2','veil_b1',[0,70,22]);B('hair_back1','head',[0,172,8]);B('hair_back2','hair_back1',[0,126,16]);B('light_fine','float',[0,112,0]);
const C=(b,p,s,mat,o)=>at(m,b,p,s,mat,o);
const S=(b,a,z,t,mat,name=b,dz)=>strut(m,b,a,z,t,mat,name,dz);
/** A flat sheet hanging from the middle of its top edge. */
const hang=(b,[x,y,z],w,len,mat,rot=[0,0,0],name=b)=>m.cube(b,[x-w/2,y-len,z],[w,len,0],mat,{name,pivot:[x,y,z],rot});

// ---- the spire: a tower that ends in a needle inside her skirts
const stone=masonry(.34);
C('spire',[0,6,0],[48,12,48],stone);C('spire',[0,21,0],[34,18,34],stone);C('spire',[0,43,0],[24,28,24],masonry(.45));C('spire',[0,69,0],[16,24,16],masonry(.5));C('spire',[0,89,0],[10,18,10],stone);C('spire',[0,106,0],[5,18,5],night({plate:6}));
for(const[y,w]of[[13,40],[31,29],[58,20],[82,13]])C('spire',[0,y,0],[w,2,w],night({plate:4,base:VIOLET,stars:0}));
for(const x of[-1,1])for(const z of[-1,1]){for(const[d,y0,y1,t]of[[21,10,44,7],[14,28,74,5],[9,56,98,3]]){C('spire',[x*d,(y0+y1)/2,z*d],[t,y1-y0,t],stone);C('spire',[x*d,y1+4,z*d],[t-2,8,t-2],night({plate:4}))}
 S('spire',[x*22,12,z*22],[x*11,46,z*11],3,stone)}
for(const[x,z]of[[0,-1],[0,1],[-1,0],[1,0]]){C('spire',[x*17,20,z*17],[x?3:10,18,z?3:10],stone);}

// ---- hips and torso: closed armor, a long tabard, no shaping
C('hips',[0,108,0],[22,10,14],night({plate:5}));C('hips',[0,114,0],[25,4,16],gold());C('hips',[0,100,0],[15,10,11],night());
for(const s of[-1,1])C('hips',[s*12,104,0],[5,18,15],night({plate:6}),{rot:[0,0,s*14]});
C('hips',[0,86,-9.5],[10,48,1],sheet('veil',{tone:1,fray:.22,holes:0,seed:3}),{rot:[5,0,0]});
C('torso',[0,124,0],[17,18,11],night({plate:4}));C('torso',[0,139,0],[26,14,14],night({plate:8}));C('torso',[0,148,0],[31,6,13],night({plate:6,base:[30,22,56]}));
C('torso',[0,134,-7.5],[10,30,1],night({plate:7,base:[26,18,54],stars:2.5}));
for(const s of[-1,1]){S('torso',[s*5,149,-7.6],[s*1.5,121,-8.4],1,gold(.3));S('torso',[s*13,146,-7.4],[s*7,121,-7],1,gold());
 C('torso',[s*16,149,0],[13,6,17],night({plate:3,base:[40,28,76]}),{rot:[0,0,s*-20]});C('torso',[s*20,153,0],[9,3,13],gold(),{rot:[0,0,s*-28]});
 S('torso',[s*19,152,0],[s*25,167,2],3,night({plate:4}));S('torso',[s*22,151,3],[s*31,161,6],2,night({plate:4}));
 S('torso',[s*11,150,5],[s*14,166,8],3,night({plate:5}),'collar',2)}
C('torso',[0,142,-8.6],[5,5,2],star,{rot:[0,0,45]});
C('torso',[0,154,5],[18,12,2],night({plate:4}),{rot:[-12,0,0]});
C('neck',[0,155,0],[7,10,7],night({plate:3}));C('neck',[0,153,0],[10,2,10],gold());

// ---- head: a night face in two halves, a star behind the seam, an eclipse about it
C('head',[0,167,1],[17,20,11],night({plate:7}));C('head',[0,168,-4.6],[9,13,1],star);
C('face_r',[-4,167,-6],[8,19,3],faceHalf(-1));C('face_l',[4,167,-6],[8,19,3],faceHalf(1));
C('face_r',[-3,156,-5],[5,4,3],night({plate:5}),{rot:[0,0,22]});C('face_l',[3,156,-5],[5,4,3],night({plate:5}),{rot:[0,0,-22]});
for(const s of[-1,1]){C('head',[s*9.5,166,-2],[3,20,7],night({plate:5}));S('head',[s*10,158,-4],[s*9,146,-7],1,gold(.3));C('head',[s*9,144,-7],[3,3,3],star,{rot:[0,0,45]})}
for(let i=0;i<12;i++){const p=j=>{const a=j/12*2*Math.PI;return[Math.cos(a)*14,167+Math.sin(a)*15,3]};S('head',p(i),p(i+1),1.6,white,'corona')}

// ---- crown: a city on a wide brim
C('crown',[0,177.5,0],[30,3,30],night({plate:3,base:VIOLET}));C('crown',[0,178.5,0],[36,2,36],gold(),{rot:[0,45,0]});C('crown',[0,181,0],[28,3,28],night({plate:3}),{rot:[0,45,0]});
const roof=night({plate:4,base:[60,42,112]});
function tower(b,x,z,y,w,h,rot=0){C(b,[x,y+h/2,z],[w,h,w],masonry(.6),{rot:[0,rot,0],name:'tower'});C(b,[x,y+h+1,z],[w+2,2,w+2],gold(),{rot:[0,rot,0]});
 const t=Math.max(1,w-3);C(b,[x,y+h+2+h*.14,z],[t,Math.round(h*.28),t],roof,{rot:[0,rot+45,0]});S(b,[x,y+h+2+h*.28,z],[x,y+h+4+h*.55,z],1,gold(.4))}
tower('crown',0,2,180,10,22);tower('crown',-11,-2,180,8,14,12);tower('crown',11,-2,180,8,16,-10);
for(const[x,z,w,h]of[[-6,-11,5,8],[6,-11,5,6],[-17,2,6,9],[17,3,6,11],[-9,11,6,13],[9,12,5,10],[0,-14,4,4]])tower('city_fine',x,z,180,w,h);
for(const[a,b]of[[[-11,192,-2],[0,196,0]],[[11,194,-2],[0,199,0]]])S('city_fine',a,b,1.5,gold(.3),'bridge');
for(let i=0;i<5;i++){const a=(i+.5)/5*2*Math.PI,x=Math.cos(a)*21,z=Math.sin(a)*21,l=5+(i*7)%9;S('pendants_fine',[x,177,z],[x,177-l,z],1,gold(.2));C('pendants_fine',[x,175.5-l,z],[2,3,2],star,{rot:[0,45,0]})}

// ---- three rings, turning, with beads that are small worlds
function ring(b,r,n,t,z){for(let i=0;i<n;i++){const p=j=>{const a=j/n*2*Math.PI;return[Math.cos(a)*r,166+Math.sin(a)*r,z]};S(b,p(i),p(i+1),t,gold(.55),'ring')}}
ring('ring1',34,16,2,13);ring('ring2',47,18,1.5,17);ring('ring3',60,22,2,22);
for(const[b,r,z,list]of[['ring1',34,13,[0,130,235]],['ring2',47,17,[55,160,290]],['ring3',60,22,[20,90,200,315]]])for(const a of list){const q=a*Math.PI/180,p=[Math.cos(q)*r,166+Math.sin(q)*r,z];C(b,p,[5,5,5],a%2?star:night({plate:3,base:VIOLET,stars:8}),{rot:[20,30,a]})}
for(let i=0;i<8;i++){const q=i/8*2*Math.PI,p=r=>[Math.cos(q)*r,166+Math.sin(q)*r,22];S('ring3',p(60),p(i%2?66:73),1,gold(.5),'spoke')}

// ---- arms: sleeves of plate, long open sleeves of veil, great thin hands
for(const[s,n]of[[-1,'r'],[1,'l']]){const E=[s*29,123,0],H=s<0?[-44,146,-18]:[41,116,-22];
 S('arm_'+n,[s*15,146,0],E,8,night({plate:6}),'upper');C('arm_'+n,E,[10,10,10],night({plate:3,base:VIOLET}),{rot:[20,30,45]});
 S('forearm_'+n,E,H,7,night({plate:5}),'fore');S('forearm_'+n,E.map((v,i)=>v+(H[i]-v)*.62),E.map((v,i)=>v+(H[i]-v)*.9),10,night({plate:3,base:[36,26,66]}),'cuff');
 S('forearm_'+n,E,[s*38,113,6],2,night({plate:4}),'elbow_spike');
 hang('forearm_'+n,[s*33,127,-3],13,s<0?40:34,sheet('veil',{seed:4+s,fray:.5}),[6,s*-24,s*-6],'sleeve');
 hang('arm_'+n,[s*23,136,4],11,40,sheet('veil',{seed:9+s,tone:1,fray:.5}),[-6,s*18,s*4],'sleeve');
 const up=s<0,c=[H[0],H[1]+(up?1:0),H[2]-3];C('hand_'+n,c,[10,up?11:4,up?4:11],night({plate:4,base:[28,20,50]}));C('hand_'+n,[c[0],c[1]+(up?0:2.5),c[2]-(up?2.5:0)],[4,4,1],star,{rot:up?[0,0,45]:[90,45,0]});
 const F='fingers_'+n+'_fine',claw=night({plate:5,base:[40,32,70],stars:0});
 for(let i=0;i<4;i++){const x=c[0]+(i-1.5)*3*-s,len=[9,11,10,8][i];
  // raised hand: fingers curve up and forward; low hand: palm up, fingers out and then curled
  const a=up?[x,c[1]+5,c[2]]:[x,c[1],c[2]-5],b=up?[x-s*(i-1.5)*1.2,c[1]+5+len,c[2]-2]:[x-s*(i-1.5)*1.2,c[1]+1,c[2]-5-len],d=up?[b[0],b[1]+len*.4,c[2]-9]:[b[0],c[1]+9,b[2]-4];
  S(F,a,b,2,claw);S(F,b,d,1.3,claw)}
 const t0=[c[0]-s*5,c[1]-(up?1:0),c[2]+(up?0:1)],t1=up?[t0[0]-s*6,t0[1]+6,t0[2]-5]:[t0[0]-s*6,t0[1]+4,t0[2]-4];S(F,t0,t1,2.4,claw);S(F,t1,[t1[0]-s*-1,t1[1]+6,t1[2]-3],1.4,claw);
}
// lightning: her right hand lets a long thread fall to the ground, her left cups a small storm
const chain=(b,pts,t,mat=bolt,name=b)=>{for(let i=1;i<pts.length;i++)S(b,pts[i-1],pts[i],Array.isArray(t)?t[Math.min(i-1,t.length-1)]:t,mat,name)};
chain('bolt_r',[[-44,155,-27],[-47,143,-26],[-42,134,-27],[-50,116,-25],[-45,108,-27],[-54,86,-24],[-49,78,-26],[-57,52,-22],[-52,46,-24],[-59,20,-22],[-55,12,-23],[-60,1,-22]],[3,3,3,3,3,2,2,2,2,1,1]);
for(const br of[[[-50,116,-25],[-58,108,-24],[-57,99,-26]],[[-54,86,-24],[-45,74,-25],[-47,64,-23]],[[-57,52,-22],[-66,44,-22],[-65,33,-21]],[[-44,155,-27],[-52,160,-24],[-51,168,-24]]])chain('bolt_r',br,1);
C('bolt_r',[-44,155,-27],[5,5,5],star,{rot:[45,45,0]});
C('bolt_l',[41,127,-27],[6,6,6],star,{rot:[45,45,0]});
for(const br of[[[41,127,-27],[36,131,-26],[37,139,-29],[31,143,-28]],[[41,127,-27],[47,130,-30],[46,137,-26],[53,143,-28],[52,149,-26]],[[41,127,-27],[42,135,-31],[39,142,-27],[43,152,-30]],[[41,127,-27],[35,121,-31],[35,117,-30]],[[41,127,-27],[48,121,-31],[47,116,-27]]])chain('bolt_l',br,[2,1,1,1]);

// ---- hair: nebulas that drift out from under the crown and come apart
const neb=(seed,fray=.3,holes=4)=>sheet('neb',{seed,fray,holes});
for(const[s,n]of[[-1,'r'],[1,'l']]){const k=s<0?0:20;
 // bone 1: out from the head; 2: falling; 3: the thinning ends
 hang('hair_'+n+'1',[s*7,175,7],19,36,neb(k+1,.08,1),[-4,0,s*55]);
 hang('hair_'+n+'1',[s*9,170,3],9,44,neb(k+2,.3,2),[8,s*-10,s*28]);
 hang('hair_'+n+'2',[s*32,159,9],26,40,neb(k+3,.22,3),[-4,0,s*40]);
 hang('hair_'+n+'3',[s*52,136,11],30,46,neb(k+4,.55,6),[-4,0,s*24]);
 hang('hair_'+n+'2',[s*30,162,12],14,56,neb(k+5,.55,5),[-6,0,s*74]);
 hang('hair_'+n+'1',[s*10,164,6],8,52,neb(k+6,.4,2),[4,0,s*10]);
}
hang('hair_back1',[0,174,9],36,54,neb(41,.12,3),[-10,0,0]);hang('hair_back2',[0,126,17],54,60,neb(42,.55,9),[-9,0,0]);

// ---- veils: layered torn sheets round the spire, parted in front
const v=(seed,o={})=>sheet('veil',{seed,...o});
for(const[s,n]of[[-1,'r'],[1,'l']]){
 hang('veil_f_'+n,[s*11,113,-8],14,68,v(20+s,{tone:1,fray:.45}),[16,s*-12,s*13]);
 hang('veil_f_'+n,[s*14,112,-7],10,50,v(22+s,{fray:.6}),[20,s*-35,s*26]);
 hang('veil_s_'+n+'1',[s*13,114,0],22,46,v(24+s,{fray:.1,holes:2}),[0,s*-90,s*17]);
 hang('veil_s_'+n+'2',[s*26,72,0],30,52,v(26+s,{fray:.55,holes:7}),[0,s*-90,s*14]);
 hang('veil_s_'+n+'1',[s*12,113,-3],22,66,v(28+s,{tone:1,fray:.4}),[12,s*-48,s*19]);
 hang('veil_s_'+n+'1',[s*13,113,5],26,76,v(30+s,{fray:.5,holes:6}),[10,s*-132,s*20]);
 hang('mantle_'+n,[s*17,151,6],22,62,v(32+s,{tone:1,fray:.45,holes:6}),[-8,0,s*22]);
 hang('mantle_'+n,[s*12,150,8],20,88,v(34+s,{fray:.4,holes:7}),[-11,0,s*9]);
}
hang('veil_b1',[0,113,9],34,46,v(40,{fray:.08,holes:2}),[-18,0,0]);hang('veil_b2',[0,72,23],60,58,v(41,{fray:.5,holes:10,tone:1}),[-12,0,0]);
hang('veil_b1',[0,112,11],22,86,v(43,{fray:.35}),[-28,0,0]);
for(const[x,y,z,w,len,ry]of[[-30,110,-4,16,100,14],[30,110,-4,16,100,-14],[0,96,24,40,94,0],[-19,70,-16,12,66,35],[19,70,-16,12,66,-35]])hang('light_fine',[x,y,z],w,len,rain(x+w),[0,ry,0],'falling_light');

// ---- a rough idle: she hangs still, the rings turn, and once she notices you
const L=16,wave=(a,cycles=1,ph=0,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(L*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
const turn=d=>[[0,[0,0,0]],[L,[0,0,d]]];
const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
const keys={float:{p:wave([0,3,0],2)},torso:{r:wave([1.2,0,0],2,.1)},ring1:{r:turn(360)},ring2:{r:turn(-360)},ring3:{r:turn(360/4)},
 head:{r:notice([0,0,0],[13,-12,5])},neck:{r:notice([0,0,0],[4,-5,0])},face_r:{r:notice([0,0,0],[0,24,0])},face_l:{r:notice([0,0,0],[0,-24,0])},
 pendants_fine:{r:wave([0,3,0],2)},hair_back1:{r:wave([3,0,0],1,.2)},hair_back2:{r:wave([6,0,0],1,.45)},veil_b1:{r:wave([2.5,0,0],2)},veil_b2:{r:wave([5,0,0],2,.25)},
 light_fine:{p:wave([0,-4,0],4)},bolt_r:{s:[...Array(65)].map((_,i)=>[i/4,i%2?.94+h2(i,1)*.14:1])},bolt_l:{s:[...Array(65)].map((_,i)=>[i/4,.85+h2(i,2)*.3])}};
for(const[s,n]of[[-1,'r'],[1,'l']]){const ph=s<0?0:.3;Object.assign(keys,{['arm_'+n]:{r:wave([1.5,0,s*3],1,ph)},['forearm_'+n]:{r:wave([4,0,0],1,ph+.15)},['hand_'+n]:{r:wave([5,s*4,0],2,ph)},['fingers_'+n+'_fine']:{r:wave([6,0,0],2,ph+.2)},
 ['hair_'+n+'1']:{r:wave([0,0,s*4],1,ph)},['hair_'+n+'2']:{r:wave([0,0,s*6],1,ph-.2)},['hair_'+n+'3']:{r:wave([5,0,s*9],1,ph-.4)},['veil_f_'+n]:{r:wave([2,0,s*2],2,ph)},['veil_s_'+n+'1']:{r:wave([1,0,s*2],2,ph)},['veil_s_'+n+'2']:{r:wave([2,0,s*4],2,ph-.25)},['mantle_'+n]:{r:wave([3,0,s*2],1,ph+.5)}})}
m.anims={idle:{length:L,loop:'loop',keys}};
for(const b of m.bones){const k=b.name=='crown'?b:null;if(k)for(const o of m.bones)if(['crown','city_fine','pendants_fine'].includes(o.name)){o.pivot=[o.pivot[0],o.pivot[1]+5,o.pivot[2]];for(const c of o.cubes){c.from=[c.from[0],c.from[1]+5,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+5,c.pivot[2]]}}}
export default m.pack();

const dir=new URL('../drafts/new_bosses/cosmos_lady/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
for(const b of Object.keys(keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
fs.writeFileSync(dir+'cosmos_lady.bbmodel',JSON.stringify(m.bbmodel()));fs.writeFileSync(dir+'cosmos_lady.geo.json',JSON.stringify(m.geo()));fs.writeFileSync(dir+'cosmos_lady.animation.json',JSON.stringify(m.gecko()));
fs.writeFileSync(dir+'cosmos_lady.png',png(m.tw,m.th,m.tex));fs.writeFileSync(dir+'cosmos_lady_glowmask.png',png(m.tw,m.th,m.glow));
console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
