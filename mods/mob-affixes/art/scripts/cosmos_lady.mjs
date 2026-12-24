// The lady of the cosmos, concept model, second pass: a calm moon-pale face, a body of night skin, a city for a
// crown, hair and veils that turn into sky, three thin orbits, and a broken spire that she hovers over.
// 16 units = 1 block, crown top about 14 blocks. Facing -Z. "r" is her right hand side (+X is her left), "l" her left.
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
/** The same skin on a turned limb: lit along one side, no rings at the joints. */
const limbSkin=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const n=h2(x+s,y+s*3);if(n>.984)return[...COLD,1];
 if(x==0&&w>1)return[...mix([60,46,110],[176,158,244],.7),.8];return out(sh([54,42,104],(x==w-1&&w>2?.82:1)*(.97+n*.06)),f,.08)}};
const gold=(glow=0)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const a=h>=w?y:x;if(h2(a+s,h>=w?x:y)>.9)return[255,232,170,Math.max(.7,glow)];return out(sh(GOLD,a%4==0?.84:a%4==2?1.14:1),f,glow)}};
const white=(f,w,h,r,c)=>(x,y)=>[...(h2(x,y+seedOf(c))>.7?[168,190,255]:COLD),1];
/** Lightning held still: a white heart and a violet skin. */
const bolt=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const e=w>1&&(x==0||x==w-1),n=h2(x+s,y);return e?[...(n>.5?LILAC:[180,160,255]),1]:[...(n>.8?[196,212,255]:[244,248,255]),1]}};
/** A hanging sheet: near black at the root, deep violet, a pale torn edge. Fully clear or fully solid.
 *  kind 'veil' falls in broad folds; 'neb' is hair, in long strands that part toward the ends. */
const STOPS=[[0,[15,10,31]],[.4,[38,24,76]],[.72,[70,48,128]],[1,[126,104,190]]];
const grad=t=>{let i=STOPS.findIndex(q=>q[0]>=t);i=i<1?(i<0?STOPS.length-1:1):i;const[a,p]=STOPS[i-1],[b,q]=STOPS[i];return mix(p,q,(t-a)/(b-a))};
const sheet=(kind,{fray=.3,holes=1,seed=1,taper=0}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+seed*7;
 if(f!='north'&&f!='south')return()=>[0,0,0,-1];
 const hs=[...Array(holes)].map((_,i)=>({x:w*(.2+h2(s,i)*.6),y:h*(.5+h2(s+1,i)*.3),a:1+h2(s+2,i)*w*.06,b:3+h2(s+3,i)*h*.07}));
 return(x0,y)=>{const x=f=='south'?w-1-x0:x0,t=y/h,n=h2(x+s*5,y+s*11);
  const end=h*(1-fray*(.45+.28*Math.sin(x*.5+s)+.17*Math.sin(x*1.3+s*2)+.1*h2(Math.floor(x/2),s)));
  if(y>end)return[0,0,0,-1];
  const half=w/2*(1-taper*t*t),mid=(w-1)/2+Math.sin(y*.06+s)*taper*2;
  if(taper&&Math.abs(x-mid)>half)return[0,0,0,-1];
  if(fray>.1){if(Math.abs(x-(w-1)/2)>w/2*Math.min(1,.4+t*3.5+.25*h2(x,s)))return[0,0,0,-1];
   const q=Math.floor((x+Math.sin(y*.08+s)*2)/4);if(t>.28+h2(q,s+2)*.5&&(((x+Math.floor(Math.sin(y*.08+s)*2))%4)+4)%4==0&&h2(q,s+4)<.7)return[0,0,0,-1]}
  for(const o of hs){const d=Math.hypot((x-o.x+Math.sin(y*.3)*1.2)/o.a,(y-o.y)/o.b);if(d<1)return[0,0,0,-1];if(d<1.3)return[...grad(Math.min(1,t+.25)),.3]}
  if(fray&&y>end-2)return[...[156,140,218],1];
  if(n>.993)return[...COLD,1];
  let col=grad(t*.9),k;
  if(kind=='neb'){const wv=x+Math.sin(y*.07+s)*3+Math.sin(y*.023+s*2)*5,st=((Math.floor(wv)%6)+6)%6;
   if(t>.62&&st==5&&h2(Math.floor(wv/6)+s,9)<t)return[0,0,0,-1];
   k=[1.14,1.06,.98,.92,.97,.9][st];if(st==0&&Math.sin(y*.11+Math.floor(wv/6)*2+s)>.5)return[...mix(col,LILAC,.45),.45]}
  else{k=1+.1*Math.sin(x*.75+s+Math.sin(y*.045+s)*2);if(x<1||x>w-2)return[...mix(col,LILAC,.3+t*.5),.8]}
  return[...sh(col,k),t>.7?.45:t>.4?.2:.08]}};
/** Falling light: broken threads. */
const rain=(seed=0)=>(f,w,h,r,c)=>{const s=seedOf(c)+seed;return(x,y)=>{if(f!='north'&&f!='south')return[0,0,0,-1];if(x%4!=1||h2(x,s)<.25)return[0,0,0,-1];const v=(y+Math.floor(h2(x+1,s)*40))%23;if(v>13||h2(x,Math.floor(y/3)+s)<.15)return[0,0,0,-1];return[...(v>10?COLD:v>5?LILAC:VIOLET),1]}};
/** The spire: courses of black stone, pilasters, tall lit windows. */
const masonry=(lit=.4)=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length*3;return(x,y)=>{
 const row=Math.floor(y/5),bx=(x+row%2*3)%7,col=x%8,win=Math.floor(x/8)+Math.floor(y/13)*31;
 if(w>5&&f!='up'&&f!='down'&&col>=3&&col<=4&&y%13>=4&&y%13<=10&&x<w-2&&y<h-2){if(h2(win,s)<lit*.8)return[...(y%13<6?[255,230,160]:[214,160,70]),1];return[6,4,14,0]}
 let k=y%5==0?1.25:y%5==4?.72:1;if(bx==0)k*=.76;if(col==0)k*=1.3;if(col==7)k*=.78;if(y<2)k*=1.35;if(x==0||x==w-1)k*=1.3;k*=.92+h2(Math.floor((x+row%2*3)/7),row+s)*.2;
 return out(sh([34,28,60],1+(k-1)*.6),f)}};
const star=(f,w,h,r,c)=>(x,y)=>{const d=Math.abs(x-(w-1)/2)/(w/2)+Math.abs(y-(h-1)/2)/(h/2);return d<.5?[255,255,255,1]:d<1.1?[196,208,255,1]:h2(x,y)>.5?[...VIOLET,1]:[...LILAC,1]};

// ---- the face: moonlight, painted across the slices of an oval
const faceSkin=world((x,y,z,f,i,j)=>{const u=Math.floor(Math.abs(x)),v=Math.floor(y);
 const d=Math.hypot((x+3)/15,(y-175)/21);let c=mix([214,200,244],[142,122,194],Math.max(0,(d-.25)*1.25));
 if(f!='north')return out(sh(c,f=='up'?.9:.8),'north',.65);
 const lit=(col,g=.78)=>[...col,g>.3?Math.max(g,.7):g];
 // the crack: one dark, thin line, closed
 if(u==0&&(x<0)==(h2(Math.floor(v/3),4)>.5))return lit([78,58,124],0);
 // brows, faint
 if(v==176&&u>=4&&u<=7||v==175&&(u==3||u==8))return lit(mix(c,[96,74,150],.55),.3);
 // half-closed eyes: a heavy lid, white from within under it, no pupil
 if(v==173&&u>=4&&u<=7)return lit(mix(c,[255,250,255],.25));
 if(v==172&&u>=4&&u<=7||v==171&&(u==3||u==8))return lit([72,52,118],0);
 if(v==171&&u>=4&&u<=7)return[255,255,255,1];
 if(v==170&&u>=4&&u<=7)return u==4||u==7?lit([190,196,255],1):[236,240,255,1];
 if(v==169&&u>=5&&u<=6)return lit([150,136,214],.6);
 // nose: a soft shadow on one side
 if(x>1&&x<2&&v>=165&&v<=170)return lit(mix(c,[130,110,184],.55),.4);
 if(v==164&&u<=1)return lit([134,112,182],.3);
 // a closed mouth
 if(v==161&&u<=2)return lit(u==2?[140,106,170]:[112,76,142],.25);
 if(v==160&&u<=1)return lit([170,136,200],.4);
 if(v==162&&u==1)return lit([160,130,196],.4);
 return lit(sh(c,.99+h2(Math.floor(x),v)*.025),.78)});

// ---- the rig
const m=new Model('cosmos_lady',1024,512,11);
const B=(n,p,piv,rot)=>m.bone(n,p,piv,rot);
B('root',null,[0,0,0]);B('spire','root',[0,0,0]);B('shard1','spire',[0,80,0]);B('shard2','spire',[0,92,0]);B('float','root',[0,112,0]);B('hips','float',[0,112,0]);B('torso','hips',[0,118,0]);
B('neck','torso',[0,144,0]);B('head','neck',[0,157,0],[3,0,0]);B('face_r','head',[-12,170,-3]);B('face_l','head',[12,170,-3]);B('nose_r','face_r',[0,168,-9]);
B('crown','head',[0,185,0]);B('city_fine','crown',[0,186,0]);
const ORBIT=[['ring1',[0,104,0],[76,0,15],40,18,1],['ring2',[0,142,8],[56,22,-30],56,24,-1],['ring3',[0,160,16],[-16,-34,8],68,28,1]];
for(const[n,p,rot]of ORBIT){B(n+'_tilt','float',p,rot);B(n,n+'_tilt',p)}
for(const[s,n]of[[-1,'r'],[1,'l']]){B('arm_'+n,'torso',[s*10,143,0]);const E=s<0?[-29,127,-3]:[25,120,-3],H=s<0?[-37,149,-19]:[31,119,-22];B('forearm_'+n,'arm_'+n,E);
 B('hand_'+n,'forearm_'+n,H);B('fingers_'+n+'_fine','hand_'+n,H);B('bolt_'+n,'hand_'+n,s<0?[-37,145,-27]:[32,128,-27]);
 B('lock_'+n,'head',[s*11,184,-3]);B('hair_'+n+'1','head',[s*9,184,5]);B('hair_'+n+'2','hair_'+n+'1',[s*30,142,12]);B('hair_'+n+'3','hair_'+n+'2',[s*49,111,16]);
 B('veil_s_'+n+'1','hips',[s*8,110,0]);B('veil_s_'+n+'2','veil_s_'+n+'1',[s*24,80,0]);B('mantle_'+n,'torso',[s*9,142,6]);
 B('stream_f_'+n,'hips',[s*10,112,-4],[38,0,0]);B('stream_f2_'+n,'stream_f_'+n,[s*10,72,-4],[20,0,0]);
 B('stream_b_'+n,'torso',[s*11,140,6],[-42,0,0]);B('stream_b2_'+n,'stream_b_'+n,[s*11,90,6],[-22,0,0])}
B('veil_b1','hips',[0,110,6]);B('veil_b2','veil_b1',[0,76,20]);B('hair_back1','head',[0,184,8]);B('hair_back2','hair_back1',[0,134,22]);B('light_fine','float',[0,100,0]);
const C=(b,p,sz,mat,o)=>at(m,b,p,sz,mat,o);
const S=(b,a,z,t,mat,name=b,dz)=>strut(m,b,a,z,t,mat,name,dz);
const hang=(b,[x,y,z],w,len,mat,rot=[0,0,0],name=b)=>m.cube(b,[x-w/2,y-len,z],[w,len,0],mat,{name,pivot:[x,y,z],rot});
/** A soft curve from a through the pull of b to c, in n pieces that taper. */
const curve=(bone,a,b,c,n,t0,t1,mat,name=bone)=>{const P=u=>a.map((v,i)=>(1-u)*(1-u)*v+2*u*(1-u)*b[i]+u*u*c[i]);for(let i=0;i<n;i++)S(bone,P(i/n),P((i+1)/n),t0+(t1-t0)*(n>1?i/(n-1):0),mat,name)};

// ---- the spire: thin and pointed, broken at the top, its pieces hanging in the air
const stone=masonry(.34);
C('spire',[0,5,0],[26,10,26],stone);C('spire',[0,18,0],[18,16,18],stone);C('spire',[0,36,0],[12,20,12],masonry(.5));C('spire',[0,54,0],[8,16,8],masonry(.6));C('spire',[0,66,0],[5,8,5],stone);
for(const[y,w]of[[11,22],[27,15],[47,10]])C('spire',[0,y,0],[w,2,w],night({plate:4,base:VIOLET,stars:0}),{rot:[0,45,0]});
for(const x of[-1,1])for(const z of[-1,1]){const y1=22+(x>0?8:0)+(z>0?5:0);C('spire',[x*12,y1/2,z*12],[4,y1,4],stone);S('spire',[x*12,y1,z*12],[x*11,y1+14,z*11],2,night({plate:4}));S('spire',[x*11,y1-4,z*11],[x*5,y1+14,z*5],1,stone)}
C('spire',[2,72,-1],[4,3,4],stone,{rot:[12,30,16]});
for(const[b,x,y,z,w,h,r]of[['shard1',-3,77,1,6,7,[14,20,-18]],['shard1',7,81,-4,3,5,[-20,40,30]],['shard1',-9,72,-5,3,3,[30,10,45]],['shard1',11,68,5,4,4,[20,50,20]],['shard1',-13,62,6,3,4,[40,0,25]],['shard2',1,88,0,4,9,[-8,35,12]],['shard2',-6,94,-2,2,3,[25,15,-35]],['shard2',6,97,3,2,4,[10,60,40]]])C(b,[x,y,z],[w,h,w],stone,{rot:r});
S('shard2',[1,93,0],[-1,103,0],1,gold(.3));

// ---- body: one smooth night surface, closed to the neck
for(const[b,y0,h,w,d]of[['hips',94,7,12,8],['hips',101,9,17,9],['hips',110,6,13,9],['torso',116,8,10,8],['torso',124,6,13,9],['torso',130,6,16,9],['torso',136,6,19,10],['torso',142,3,20,9]])C(b,[0,y0+h/2,0],[w,h,d],skin);
for(const s of[-1,1]){S('torso',[s*2,149,0],[s*11,143,0],5,limbSkin);S('torso',[s*8,143,0],[s*10,132,0],3,limbSkin)}
C('neck',[0,151,0],[6,16,6],skin);
// thin gold filigree at collar and belt
for(const s of[-1,1]){S('torso',[s*3.4,147,-3.6],[s*9,143,-5.4],1,gold(.3),'collar');S('torso',[s*9,143,-5.4],[0,135,-5.8],1,gold(.3),'collar');S('torso',[s*5,143,-5.2],[0,140,-5.6],1,gold(.3),'collar');
 S('hips',[s*6.5,116,-4.8],[0,113,-5.2],1,gold(.3),'belt');S('hips',[s*7,113,-4.8],[0,105,-5.6],1,gold(.3),'belt');S('hips',[s*6.5,116,-4.8],[s*6.5,116,4.8],1,gold(.3),'belt')}
C('torso',[0,135,-5.6],[3,3,1],star,{rot:[0,0,45]});C('hips',[0,104,-5.6],[2,2,1],star,{rot:[0,0,45]});

// ---- head: a large calm face in two halves, a star shut away behind it
for(const[y0,h,w,z]of[[156,3,8,-8],[159,3,14,-9],[162,3,18,-9],[165,4,22,-9],[169,8,24,-9],[177,4,22,-9],[181,3,20,-9],[184,3,16,-8]])for(const s of[-1,1])m.cube(s<0?'face_r':'face_l',[s<0?-w/2:0,y0,z],[w/2,h,-3-z],faceSkin,{name:'face'});
C('face_r',[0,167,-9.5],[2,4,1],faceSkin);
C('head',[0,171,-3],[9,18,1],star,{name:'heart'});
// hair: a dark cap and the fall at the back
const tress=sheet('neb',{seed:2,fray:0,holes:0});
C('head',[0,185,2],[22,5,13],tress);C('head',[0,172,3],[25,24,10],tress);C('head',[0,158,5],[17,8,7],tress);
for(const s of[-1,1])C('head',[s*13,174,-1],[3,24,9],tress);

// ---- crown: a city that sits on her head
const wall=masonry(.7),roof=night({plate:4,base:[60,42,112]});
C('crown',[0,185,-9],[23,4,3],wall);for(const s of[-1,1]){C('crown',[s*12.5,185,-4],[3,4,10],wall,{rot:[0,s*-12,0]});C('crown',[s*12,185,5],[3,4,10],wall,{rot:[0,s*24,0]})}
C('crown',[0,185,10],[18,4,3],wall);C('crown',[0,188,0],[26,2,19],night({plate:3,base:VIOLET}));C('crown',[0,187,-10],[25,1,2],gold(.3));C('crown',[0,183,-10],[23,1,2],gold(.3));
C('crown',[0,186,-11],[3,3,1],star,{rot:[0,0,45]});
function tower(b,x,z,h,w,rot=0){const y=189;C(b,[x,y+h/2,z],[w,h,w],wall,{rot:[0,rot,0],name:'tower'});const t=Math.max(1,w-2),k=Math.round(h*.4);
 C(b,[x,y+h+k/2,z],[t,k,t],roof,{rot:[0,rot+45,0]});S(b,[x,y+h+k,z],[x,y+h+k+Math.round(h*.45),z],1,gold(.4));}
tower('crown',0,1,19,6);tower('crown',-8,-3,13,5,14);tower('crown',8,-3,14,5,-12);
for(const[x,z,h,w]of[[-4,-6,7,3],[4,-6,6,3],[-11,2,8,4],[11,3,10,4],[-6,6,14,4],[6,7,11,4],[0,-7,4,3],[-12,-5,5,3],[12,-5,4,3]])tower('city_fine',x,z,h,w);
for(const[a,b]of[[[-8,200,-3],[0,204,1]],[[8,201,-3],[0,207,1]]])S('city_fine',a,b,1,gold(.3),'bridge');


// ---- three orbits, thin, each at its own tilt, with small worlds on them
ORBIT.forEach(([n,[cx,cy,cz],,r,seg],k)=>{const P=a=>[cx+Math.cos(a)*r,cy+Math.sin(a)*r,cz];for(let i=0;i<seg;i++)S(n,P(i/seg*2*Math.PI),P((i+1)/seg*2*Math.PI),1,gold(.6),'orbit');
 for(const[j,a]of[[0,35],[1,160],[2,275]]){const size=[3,5,2][(j+k)%3];C(n,P(a*Math.PI/180),[size,size,size],(j+k)%2?star:night({plate:3,base:VIOLET,stars:8}),{rot:[20,30,a],name:'world'})}});

// ---- arms: slim and soft, long fingers
for(const[s,n]of[[-1,'r'],[1,'l']]){const Sh=[s*10,142,0],E=s<0?[-29,127,-3]:[25,120,-3],H=s<0?[-37,149,-19]:[31,119,-22];
 curve('arm_'+n,Sh,[s*22,135,2],E,3,6,5,limbSkin);
 curve('forearm_'+n,E,s<0?[-37,130,-10]:[30,116,-10],H,3,5,3,limbSkin);
 const F='fingers_'+n+'_fine';
 if(s<0){ // raised: the wrist lifted, the fingers hang forward and down to the thread
  C('hand_r',[-37,151,-21],[5,7,3],limbSkin,{rot:[35,0,8]});
  for(let i=0;i<4;i++){const x=-40+i*2.1,l=[0,1,2,1][i];curve(F,[x,153,-22],[x-1+i*.3,160-l,-29-l],[x-(i==3?-1:1.5-i*.4),147+i*2.5-(i==3?0:l),-29-i*.8],3,2,1,limbSkin)}
  curve(F,[-34,149,-22],[-32,145,-27],[-37,145,-28],2,2,1,limbSkin)}
 else{ // low: palm up under the storm, the fingers curling softly upward
  C('hand_l',[31.5,118,-24],[6,3,7],limbSkin,{rot:[6,-6,0]});
  for(let i=0;i<4;i++){const x=29+i*2.1,l=[1,3,2,0][i];curve(F,[x,118,-27],[x+(i-1.5)*1.6,116,-35-l],[x+(i-1.5)*2.2,126+l,-35-l*.6],3,2,1,limbSkin)}
  curve(F,[28,118,-23],[22,119,-27],[24,126,-30],2,2,1,limbSkin)}
}
// lightning: a long thread from her right fingers to the ground, a small storm over her left palm
const chain=(b,pts,t)=>{for(let i=1;i<pts.length;i++)S(b,pts[i-1],pts[i],Array.isArray(t)?t[Math.min(i-1,t.length-1)]:t,bolt,b)};
chain('bolt_r',[[-37,145,-28],[-41,131,-27],[-36,122,-28],[-44,102,-25],[-39,94,-26],[-48,70,-23],[-43,62,-24],[-50,36,-21],[-45,30,-22],[-52,1,-20]],[2,2,2,2,2,2,1,1,1]);
for(const br of[[[-44,102,-25],[-51,94,-24],[-50,85,-25]],[[-48,70,-23],[-40,60,-23],[-41,50,-22]]])chain('bolt_r',br,1);
C('bolt_r',[-37,145,-28],[3,3,3],star,{rot:[45,45,0]});
C('bolt_l',[32,128,-29],[5,5,5],star,{rot:[45,45,0]});
for(const br of[[[32,128,-29],[28,132,-28],[29,139,-31],[24,143,-29]],[[32,128,-29],[37,132,-31],[36,139,-27],[42,144,-29]],[[32,128,-29],[33,136,-33],[31,142,-29],[34,150,-31]],[[32,128,-29],[37,124,-32],[40,126,-30]]])chain('bolt_l',br,1);

// ---- hair: long, from under the crown, turning into sky
const neb=(seed,fray=.3,holes=1,taper=0)=>sheet('neb',{seed,fray,holes,taper});
for(const[s,n]of[[-1,'r'],[1,'l']]){const k=s<0?0:20;
 hang('lock_'+n,[s*13.5,184,-6],6,58,neb(k+1,.2,0,.5),[5,s*-14,s*9]);
 hang('lock_'+n,[s*13,184,-2],9,74,neb(k+2,.25,0,.45),[2,s*-30,s*18]);
 hang('hair_'+n+'1',[s*11,185,6],15,52,neb(k+3,.14,0,.2),[-6,s*-8,s*27]);
 hang('hair_'+n+'2',[s*30,142,12],16,48,neb(k+4,.3,1,.45),[-10,0,s*30]);
 hang('hair_'+n+'3',[s*49,111,16],14,40,neb(k+5,.5,1,.6),[-12,0,s*58]);
 hang('hair_'+n+'2',[s*27,148,9],9,66,neb(k+6,.35,0,.6),[-8,0,s*10]);
 hang('hair_'+n+'1',[s*12,184,8],10,66,neb(k+7,.2,1,.4),[-12,0,s*40]);
}
hang('hair_back1',[0,184,9],30,58,neb(41,.06,0),[-16,0,0]);hang('hair_back2',[0,130,25],40,68,neb(42,.45,3,.35),[-14,0,0]);

// ---- veils: they leave the figure free, and reach far forward and back
const v=(seed,o={})=>sheet('veil',{seed,...o});
for(const[s,n]of[[-1,'r'],[1,'l']]){const k=s<0?0:30;
 hang('veil_s_'+n+'1',[s*8,110,-3],13,42,v(k+2,{fray:.3,taper:.3}),[14,s*-35,s*25]);
 hang('veil_s_'+n+'1',[s*9,110,1],18,46,v(k+3,{fray:.2}),[4,s*-80,s*28]);
 hang('veil_s_'+n+'2',[s*29,76,1],20,28,v(k+4,{fray:.55,holes:2,taper:.4}),[0,s*-75,s*30]);
 hang('veil_s_'+n+'1',[s*8,110,4],20,62,v(k+5,{fray:.35}),[-14,s*-135,s*22]);
 hang('mantle_'+n,[s*12,142,7],12,70,v(k+6,{fray:.45,holes:2,taper:.6}),[-16,0,s*27]);
 // streamers, edge-on to the front: they give her depth from the side
 hang('stream_f_'+n,[s*10,112,-4],10,44,v(k+7,{fray:.14,holes:1,taper:.3}),[0,90,0]);hang('stream_f2_'+n,[s*10,72,-4],11,34,v(k+8,{fray:.45,taper:.6}),[0,90,0]);
 hang('stream_b_'+n,[s*11,140,6],13,56,v(k+9,{fray:.14,holes:2,taper:.3}),[0,90,0]);hang('stream_b2_'+n,[s*11,90,6],14,48,v(k+10,{fray:.55,holes:2,taper:.7}),[0,90,0]);
}
hang('veil_b1',[0,111,7],26,40,v(80,{fray:.08,holes:0}),[-22,0,0]);hang('veil_b2',[0,74,23],38,34,v(81,{fray:.55,holes:3,taper:.3}),[-20,0,0]);
for(const[x,y,z,w,len,ry]of[[-20,92,2,12,66,20],[20,92,2,12,66,-20],[0,80,20,30,66,0]])hang('light_fine',[x,y,z],w,len,rain(x+w),[0,ry,0],'falling_light');

// ---- idle: she hovers, the orbits turn, and once she notices you. 'open' is for a late phase: the crack parts
const L=16,wave=(a,cycles=1,ph=0,n=16)=>[...Array(n*cycles+1)].map((_,i)=>[+(L*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
const turn=d=>[[0,[0,0,0]],[L,[0,0,d]]];
const notice=(rest,look)=>[[0,rest],[6,rest],[8,look],[11,look],[13.5,rest],[L,rest]];
const keys={float:{p:wave([0,3,0],2)},torso:{r:wave([1,0,0],2,.1)},ring1:{r:turn(360)},ring2:{r:turn(-360)},ring3:{r:turn(360)},
 head:{r:notice([0,0,0],[10,-9,7])},neck:{r:notice([0,0,0],[4,-4,0])},shard1:{p:wave([0,2,0],2,.3),r:wave([0,8,0],1)},shard2:{p:wave([0,3,0],2,.7),r:wave([0,-12,0],1)},
 hair_back1:{r:wave([3,0,0],1,.2)},hair_back2:{r:wave([6,0,0],1,.45)},veil_b1:{r:wave([2.5,0,0],2)},veil_b2:{r:wave([5,0,0],2,.25)},
 light_fine:{p:wave([0,-4,0],4)},bolt_r:{s:[...Array(65)].map((_,i)=>[i/4,i%2?.96+h2(i,1)*.09:1])},bolt_l:{s:[...Array(65)].map((_,i)=>[i/4,.85+h2(i,2)*.3])}};
for(const[s,n]of[[-1,'r'],[1,'l']]){const ph=s<0?0:.3;Object.assign(keys,{['arm_'+n]:{r:wave([1.5,0,s*2.5],1,ph)},['forearm_'+n]:{r:wave([3,0,0],1,ph+.15)},['hand_'+n]:{r:wave([4,s*3,0],2,ph)},['fingers_'+n+'_fine']:{r:wave([4,0,0],2,ph+.2)},
 ['lock_'+n]:{r:wave([2,0,s*2],2,ph)},['hair_'+n+'1']:{r:wave([0,0,s*4],1,ph)},['hair_'+n+'2']:{r:wave([0,0,s*6],1,ph-.2)},['hair_'+n+'3']:{r:wave([5,0,s*9],1,ph-.4)},['veil_s_'+n+'1']:{r:wave([1,0,s*2],2,ph)},['veil_s_'+n+'2']:{r:wave([2,0,s*5],2,ph-.25)},['mantle_'+n]:{r:wave([3,0,s*3],1,ph+.5)},
 ['stream_f_'+n]:{r:wave([4,0,0],1,ph)},['stream_f2_'+n]:{r:wave([8,0,0],1,ph-.25)},['stream_b_'+n]:{r:wave([4,0,0],1,ph+.5)},['stream_b2_'+n]:{r:wave([8,0,0],1,ph+.25)}})}
m.anims={idle:{length:L,loop:'loop',keys},open:{length:3,loop:'hold',keys:{face_r:{r:[[0,[0,0,0]],[1,[0,0,0]],[3,[0,-34,0]]],p:[[0,[0,0,0]],[1,[-.8,0,0]],[3,[-3,0,0]]]},face_l:{r:[[0,[0,0,0]],[1,[0,0,0]],[3,[0,34,0]]],p:[[0,[0,0,0]],[1,[.8,0,0]],[3,[3,0,0]]]}}}};

for(const b of m.bones)for(const c of b.cubes)if(c.size.some(v=>v!=Math.round(v)))throw Error('broken size '+b.name+' '+c.size);
export default m.pack();

const dir=new URL('../drafts/new_bosses/cosmos_lady/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
fs.writeFileSync(dir+'cosmos_lady.bbmodel',JSON.stringify(m.bbmodel()));fs.writeFileSync(dir+'cosmos_lady.geo.json',JSON.stringify(m.geo()));fs.writeFileSync(dir+'cosmos_lady.animation.json',JSON.stringify(m.gecko()));
fs.writeFileSync(dir+'cosmos_lady.png',png(m.tw,m.th,m.tex));fs.writeFileSync(dir+'cosmos_lady_glowmask.png',png(m.tw,m.th,m.glow));
console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
