// Bula (#229), an angel who fell, who hovers and wanders. To write his geometry, textures, animations and
// ../bula.bbmodel: node bula.mjs
// Places are given as on a front picture of him, 740 wide and 1060 high, and a depth in units (less is nearer the
// front). The game draws him twice as large as made (see Bosses), so a unit is an eighth of a block and he is 20 blocks
// from the lowest cloud to the tips of his antlers, with two texels to the unit.
// +x is his own right hand, which someone in front of him sees on their left.
import fs from'node:fs';
import{animate}from'./bula_anims.mjs';
import{Bula,png,add,sub,mul,unit,cross,len,mix3,curve,paint,worn,tone,hash}from'./bula_lib.mjs';

const K=1052/160;
/** Picture place and depth to model units. */
const P=(x,y,z=0)=>[(370-x)/K,(1058-y)/K,z];
const U=px=>px/K;                                       // a length on the picture, in units
const mirror=x=>740-x;

// ---- colours: aged, a little dead
const C={bone:[212,203,184],pale:[186,180,170],black:[30,26,30],red:[112,24,30],redDeep:[70,14,22],fur:[196,192,184],gold:[166,130,58],goldDark:[104,78,36],
 white:[218,214,202],moss:[84,110,80],vein:[120,40,48],cloud:[164,170,188],horse:[226,220,206],iron:[34,32,38],ash:[104,98,98],wood:[112,82,52]};

// ---- painters; each has a kind, so that his worn looks (bula_worn.mjs) can tell what a box is made of
const kind=(k,p)=>Object.assign(p,{kind:k});
const skin=paint((u,v,{n,i,j,W,H})=>{let c=C.black;const x=(i+.5)/W;if(W>2&&Math.abs(x-.3)<.13)c=[60,54,66];else if(W>2&&Math.abs(x-.3)<.24)c=[44,39,49];if(W>2&&(i==0||i==W-1))c=[18,15,20];return tone(c,.92+n*.16)});
const joint=paint((u,v,{n,i,j,W,H})=>{const d=Math.hypot(u-.5,v-.5);if(d>.56)return null;return tone(Math.hypot(u-.36,v-.34)<.17?[62,56,68]:d>.43?[18,15,20]:C.black,.92+n*.16)});
/** The grey wound cloth of his upper limbs: dark and pale waves. */
const swirl=paint((u,v,{n,i,j,f,seed})=>{const a=(j+seed)*.95+Math.sin((i+seed)*.7)*1.7+Math.sin((i*.33+j*.21))*2;const s=Math.sin(a);
 return tone(s>.3?[206,202,194]:s>-.35?[134,130,130]:[62,56,62],.93+n*.14)});
const hand=paint((u,v,{n,i,j,W,H,f})=>{let c=[178,174,170];if(i==0||i==W-1)c=[128,124,128];if(f=='down')c=tone(c,.75);return tone(c,.93+n*.13)});
const nail=worn([186,160,92]);
const boneP=paint((u,v,{n,i,j,W,H,f})=>{let k=.92+n*.14;if(i==W-1||j==H-1)k*=.82;if(j%4==3&&n>.4)k*=.86;return tone(C.bone,k)});
const horn=paint((u,v,{n,j,i})=>tone((j%3==0)?[92,76,56]:[168,150,116],.9+n*.2));
const iron=paint((u,v,{n,i,W})=>n>.9||i==(W*.3|0)?[86,82,94]:tone(C.iron,.9+n*.2));
const gold=paint((u,v,{n,i,j,W,H})=>{let c=C.gold;if(n>.88)c=[214,182,104];else if(n<.2)c=C.goldDark;if(j==H-1&&H>2)c=C.goldDark;return tone(c,.94+n*.1)});
/** The great ring: bosses and dark gaps, like worked metal. */
/** The halo's gold, which holds a little light at night. */
const workedLit=(...a)=>{const p=worked(...a);return(i,j)=>{const c=p(i,j);return c&&[c[0],c[1],c[2],.5]}};
const worked=paint((u,v,{i,j,W,H,n})=>{const m=(j%8),e=Math.abs(i-(W-1)/2)/(W/2);if(m==0)return C.goldDark;if(m>2&&m<6&&e<.45)return n>.5?[196,166,92]:[146,108,50];return tone(C.gold,.82+n*.22-(e>.7?.18:0))});
const cord=paint((u,v,{i,j,n})=>tone((i+j)%2?[104,132,146]:[160,178,184],.9+n*.15));
const fur=paint((u,v,{n,i,j,W,H})=>{const k=hash(i*3,j,9);if((i==0||j==0||i==W-1||j==H-1)&&k<.3)return null;return tone(C.fur,.78+k*.3)});
const velvet=(edge=0)=>kind('velvet',paint((u,v,{n,i,j,seed})=>{const fold=Math.sin(u*19+Math.sin(v*6+seed)*1.6);return tone(fold>.55?[142,34,38]:fold>-.45?C.red:C.redDeep,.9+n*.2)}));
const dark=worn([42,24,32]);
const moss=paint((u,v,{n,i,j,seed})=>{const vein=Math.abs(Math.sin(u*13+Math.sin(v*9)*2.2))<.11&&hash(i,j,3)>.2;return vein?tone(C.vein,.9+n*.3):tone(n>.66?[118,146,108]:n>.3?C.moss:[58,84,60],.95)});
const cloud=paint((u,v,{n,i,j,W,H,seed,f})=>{const x=Math.abs(u-.5)*2,y=Math.abs(v-.5)*2;if(x*x+y*y>.9+hash(i>>1,j>>1,seed)*.55)return null;
 const curl=Math.sin(i*1.25+Math.sin(j*.9+seed)*2)+Math.sin(j*1.3+seed);return tone(curl>.6?[208,212,222]:curl<-.7?[118,122,146]:C.cloud,(f=='down'?1.14:1)*(.95+n*.08))});
const horseP=paint((u,v,{n,i,j,W,H,f})=>{let k=1.02-v*.22+n*.08;if(f=='down')k*=.66;if(f=='up')k*=1.08;if(i<2||i>W-3)k*=.82;
 // dapples, the muscle's shadow and strands of the coat
 const d=Math.sin(i*.55+Math.sin(j*.31)*2)+Math.sin(j*.47+i*.19);if(W>9&&d>1.25)k*=.86;if(j%3==0&&n>.72)k*=1.09;return tone(C.horse,k)});
/** A lower leg, whose far end is a dark hoof with a gold ring. */
const legP=paint((u,v,{n,f})=>v<.2||f=='up'?tone([50,38,40],.9+n*.3):v<.27?C.gold:tone(C.horse,.98-v*.25+n*.08));
const mane=paint((u,v,{n,i,j})=>{const l=.45+.55*hash(i>>1,0,5);if(v>l)return null;const s=hash(i,0,9);return tone(s>.75?[214,206,196]:s>.35?[158,146,140]:[108,96,98],1.05-v*.3+hash(i,j,2)*.12)});
const horseEye=paint((u,v)=>Math.hypot(u-.32,v-.3)<.2?[236,232,222]:[26,14,16]);
for(const[k,p]of Object.entries({skin,joint,swirl,hand,nail,boneP,horn,iron,gold,worked,workedLit,cord,fur,dark,moss,cloud,horseP,legP,horseEye,mane}))kind(k,p);

/** His sign: a broken ring with a feather falling through it; sx, sy from its middle, about 30 wide and 32 high. */
const sign=(sx,sy)=>{const mid=sx+Math.sin(sy*.2)*1.6;return Math.abs(Math.hypot(sx,sy)-9)<1.4&&!(sx>0&&sy<-2.5)||Math.abs(mid)<.9&&sy>-14&&sy<16||sy>-10&&sy<9&&Math.abs(mid)<5.4*(1-Math.abs(sy)/11)&&(((sy+Math.abs(mid))*.42)%1+1)%1<.56};

// ---- the model
/** look: changes the finished boxes and their painters before they are painted. */
export function bula({fine=2,look}={}){
 const m=new Bula('bula',1024*fine,1024*fine,229),B=(n,p,at)=>{m.bone(n,p,at?.map(v=>+v.toFixed(3))||[0,0,0]);return n};
 m.fine=fine;
 B('root',null);B('body','root',P(370,600,0));B('look','body',P(370,265,-2));

 const box=(b,x,y,z,w,h,d,mat,o)=>m.box(b,P(x,y,z),[w,h,d],mat,o);
 const path=(pts,z)=>pts.map(p=>P(p[0],p[1],p[2]??z));

 // ---- torso, neck, hips
 box('body',370,375,3,28,13,14,skin);box('body',370,455,3,22,13,12,skin);box('body',370,540,3,19,13,12,dark);box('body',370,625,3,30,12,14,dark);
 box('body',370,300,3,9,10,9,skin);
 // ---- the red mantle: two fronts open over a dark breast, gold strung down the opening
 for(const s of[1,-1]){const X=x=>s>0?x:mirror(x),b=B(s>0?'mantle_right':'mantle_left','body',P(X(320),340,0));
  m.seg(b,P(X(318),335,-6),P(X(330),520,-7.5),U(58),2,velvet(),{px:1});
  m.seg(b,P(X(330),505,-7.5),P(X(318),650,-12),U(66),2,velvet());
  box(b,X(296),343,0,11,7,13,velvet());box(b,X(281),362,1,7,7,11,velvet());
  m.tube(b,path([[X(347),335,-7.6],[X(352),440,-8],[X(356),520,-9],[X(346),615,-12.5]]),2.6,2.6,fur,{px:1,flat:.7});
  const beads=curve(path([[X(357),335,-8.4],[X(366),430,-9.2],[X(372),480,-10]]),3);for(let i=0;i<beads.length;i++)m.box(b,beads[i],[1.6,1.6,1.4],gold,{px:2,ex:[1,i%2?.6:-.6,0]});
  // the lobe lying over the thigh: velvet inside a thick rim of pale fur
  const lobe=[[332,548],[262,540],[188,556],[152,610],[168,682],[222,738],[292,742],[338,694],[352,612]];
  const inY=(x,y)=>{let c=false;for(let i=0,j=lobe.length-1;i<lobe.length;j=i++){const[xi,yi]=lobe[i],[xj,yj]=lobe[j];if((yi>y)!=(yj>y)&&x<(xj-xi)*(y-yi)/(yj-yi)+xi)c=!c}return c};
  const sheet=(ox,oy,shade)=>paint((u,v,{n,i,j,seed})=>{const x=152+(s>0?u:1-u)*200,y=540+v*202;if(!inY(x,y))return null;
   const fold=Math.sin((x*.075+Math.sin(y*.03)*2.4))+Math.sin((x+y)*.028)*.6;return tone(fold>.6?[146,34,40]:fold>-.5?C.red:C.redDeep,shade*(.9+n*.2))});
  m.card(b,P(X(252),641,-16.5),U(200),U(202),sheet(0,0,1),{px:2,ey:[0,1,.28]});
  m.card(b,P(X(252),645,-14),U(200),U(202),sheet(0,0,.6),{px:1,ey:[0,1,.2]});
  const rim=curve([...lobe.slice(1,8),lobe[7]].map(([x,y])=>P(X(x),y,-17.6+(y-641)/K*.28*-1)),2);
  for(let i=0;i<rim.length-1;i++)m.seg(b,rim[i],rim[i+1],2.6+hash(i,s,1),2.6,fur,{over:1.6});
  // the body of the mantle, swelling round his side from the open front to the cape behind
  const ring=(y,rx,rz,a)=>{const p=P(370,y,1);return[p[0]+s*Math.sin(a)*rx,p[1],p[2]-Math.cos(a)*rz]};
  const levels=[[336,13,10],[420,18,15],[505,20,17],[585,17,14]],angles=[1,1.5,2,2.45];
  for(let j=0;j<levels.length-1;j++)for(const a of angles){const[y0,x0,z0]=levels[j],[y1,x1,z1]=levels[j+1];
   m.seg(b,ring(y0,x0,z0,a),ring(y1,x1,z1,a),.58*(x0+x1)/2+1,1.6,velvet(),{over:1,side:[Math.cos(a),0,s*Math.sin(a)]})}
  for(const a of angles)m.seg(b,ring(587,17,14,a-.28),ring(587,17,14,a+.28),3,3,fur,{over:1.4})}
 // ---- the cape behind, to the clouds, with a hem of fur and a worked band
 const cape=B('cape','body',P(370,320,8));
 // nine folds of it, the outer ones curving forward about him, each with its own torn hem
 for(let i=0;i<9;i++){const k=i-4,a=Math.abs(k),x=(y)=>370+k*(17+18*Math.min(1,(y-318)/400)),z=y=>9+(y-318)/62-a*a*(.34+(y-318)/900)+(i%2)*1.1,end=852-a*16+(hash(i,1,8)-.5)*30,ys=[318+a*6,455,600,end];
  for(let j=0;j<3;j++){const A0=P(x(ys[j]),ys[j],z(ys[j])),A1=P(x(ys[j+1]),ys[j+1],z(ys[j+1]));m.seg(cape,A0,A1,U(19+17*Math.min(1,(ys[j+1]-318)/400)+3),1.4,velvet(),{over:.6,side:[1,0,k*.2]})}
  box(cape,x(end),end+6+hash(i,0,3)*7,z(end)+.2,4.6,3+2*hash(0,i,4),2.4,fur,{ex:[1,hash(i,0,6)*.4-.2,0]});
  box(cape,x(end-40),end-40,z(end-40)+1,2.6,2.6,1,gold,{px:2,ex:[1,1,0],ey:[-1,1,0]})}
 // his sign on his back: a shut eye with a falling feather beneath
 m.card(cape,P(370,492,18.2),U(150),U(190),paint((u,v)=>{const d=Math.hypot(u-.5,(v-.5));return d>.5?null:d>.455?C.gold:[30,14,20]}),{px:1,ey:[0,1,-.1]});
 m.card(cape,P(370,488,19.1),U(132),U(160),paint((u,v,{n})=>sign((u-.5)*26,(v-.5)*34)?tone([206,170,86],.85+n*.3):null),{px:2,ey:[0,1,-.1]});

 // ---- green growth over his lap, red-veined, and the golden belt about it
 const lap=B('lap','body',P(370,680,-6));
 box(lap,370,728,-6,40,17,10,moss);box(lap,370,790,-6,31,9,9,moss);box(lap,370,822,-6,19,5,7,moss);box(lap,370,690,-7,30,8,9,moss);
 const apron=paint((u,v,{n,i,j,seed})=>{const x=u*2-1,y=v*2-1;if(x*x*.95+Math.abs(y)**2.6>1+hash(i>>1,j>>1,5)*.12)return null;const vein=Math.abs(Math.sin(u*15+Math.sin(v*11)*2.4))<.1&&hash(i,j,3)>.15;return vein?tone(C.vein,.9+n*.3):tone(n>.66?[118,146,108]:n>.3?C.moss:[58,84,60],.95)});
 m.card(lap,P(370,752,-12),U(326),U(184),apron,{px:2});
 for(let i=0;i<10;i++){const u=hash(i,1,4),v=hash(i,2,4);box(lap,250+u*240,700+v*120-Math.abs(u-.5)*60,-12.6-hash(i,3,4),2+1.6*hash(i,4,4),2,1.4,moss,{ex:[1,hash(i,5,4)-.5,0]})}
 const belt=curve(path([[214,688,-9],[250,752,-13.5],[310,794,-15],[370,806,-15.4],[430,794,-15],[490,752,-13.5],[528,688,-9]]),2);
 for(let i=0;i<belt.length-1;i++)m.seg(lap,belt[i],belt[i+1],2.6,1.6,i%3?gold:worked,{over:.8,px:1});
 const holes=paint((u,v,{n,i,j})=>{if(Math.hypot(u-.5,v-.5)>.52)return null;return[[.28,.3,.11],[.62,.24,.08],[.5,.55,.14],[.22,.66,.07],[.75,.66,.11],[.45,.83,.07],[.78,.42,.06]].some(([a,b,r])=>Math.hypot(u-a,v-b)<r)?[128,90,40]:tone([204,168,92],.9+n*.2)});
 box(lap,420,862,-14,12,10,3,worn([190,154,82]));m.card(lap,P(420,862,-15.6),13,11,holes,{px:2});
 const gem=paint((u,v,{n})=>{const d=Math.hypot(u-.5,v-.5);if(d>.5)return null;return d>.4?C.goldDark:Math.hypot(u-.36,v-.34)<.11?[226,160,168,.5]:tone([112,26,48],1.2-d)});
 box(lap,362,772,-15.5,7,7,3,worn([86,20,38]));m.card(lap,P(362,772,-17.2),9,9,gem,{px:2});

 // ---- legs: seated on air, the knees wide and forward out of the mantle, the bare feet loose
 const LEG={right:[P(320,668,2),P(122,606,-30),P(156,930,-25)],left:[P(420,668,2),P(626,648,-26),P(574,906,-36)]};
 /** Toes and a sole from the ankle along the given way. */
 const foot=(b,ankle,way,across,big)=>{const Y=unit(way),X=unit(sub(across,mul(Y,across.reduce((n,v,i)=>n+v*Y[i],0)))),Z=unit(cross(X,Y)),at=(x,y,z=0)=>add(ankle,[0,1,2].map(i=>X[i]*x+Y[i]*y+Z[i]*z));
  m.box(b,at(0,3),[6.6,8,6],skin,{ex:X,ey:Y});m.box(b,at(0,9),[9.6,6,4.2],skin,{ex:X,ey:Y});
  for(let k=0;k<5;k++){const x=(k-2)*2.05*big,l=big>0?[5.4,5.8,5,4.4,3.6][k]:[3.6,4.4,5,5.8,5.4][k],a=at(x,11),e=at(x*1.12,11+l);
   m.seg(b,a,e,1.9,2.2,skin,{px:2,over:.8,side:X});m.box(b,at(x*1.12,11+l),[1.5,1.8,2.5],nail,{px:2,ex:X,ey:Y})}};
 for(const s of[1,-1]){const n=s>0?'right':'left',[hip,knee,ankle]=LEG[n];
  const th=B('thigh_'+n,'body',hip),sh=B('shin_'+n,th,knee),ft=B('foot_'+n,sh,ankle);
  m.seg(th,hip,mix3(hip,knee,.55),14,13.4,swirl,{over:4});m.seg(th,mix3(hip,knee,.5),knee,12.4,11.6,skin,{over:3});
  for(const t of[.34,.52,.7,.84]){const at=mix3(hip,knee,t),d=unit(sub(knee,hip));m.seg(th,sub(at,mul(d,1.1)),add(at,mul(d,1.1)),15.6-t*3.4,15-t*3.4,swirl,{px:1})}
  // the knee, rounded from every side
  for(const a of[.4,1.18]){m.box(th,knee,[12.4,12.4,9.4],joint,{ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0]});m.box(th,knee,[9,9.6,9.6],joint,{ey:[0,Math.cos(a),Math.sin(a)]})}
  const cuts=[[0,.24,10.8],[.21,.46,9.2],[.43,.68,7.6],[.65,.87,6],[.84,1,4.8]];for(const[a,b,w]of cuts)m.seg(sh,mix3(knee,ankle,a),mix3(knee,ankle,b),w,w,skin,{over:1.6});
  for(const[t,w]of[[.88,6.6],[.94,6.4]])m.seg(sh,mix3(knee,ankle,t),mix3(knee,ankle,t+.025),w,w,gold)}
 // his right foot rests on the cloud, his left hangs with the toes down
 foot('foot_right',LEG.right[2],[.12,-.55,-.82],[1,0,0],1);
 foot('foot_left',LEG.left[2],[.05,-.96,-.27],[1,0,.25],-1);

 // ---- the ruff: a deep collar of white pleats
 const ruff=B('ruff','body',P(370,285,0)),pleat=paint((u,v,{n,i,j,W,H})=>{const x=Math.abs(u-.5)*2;if(v>.86&&x*x+((v-.86)/.14)**2>1)return null;if(v<.08&&x>.7)return null;
  const k=x<.36&&v>.22&&v<.84?.4:x>.68?1.08:.86;return tone(C.white,k*(.95+n*.08))});
 const frill=paint((u,v,{n,i,j,f})=>{const k=j<1?.62:f=='down'?.55:(i%3==0?.66:1);return tone(C.white,k*(.93+n*.1))});
 const ring=(a,rx,rz,y0,y1)=>{const s=Math.sin(a),c=Math.cos(a),f=(c+1)/2;return P(370-s*rx*K,y0+(y1-y0)*f,1-c*rz*(c<0?1.25:1))};
 for(let i=0;i<34;i++){const a=i/34*Math.PI*2,out=ring(a,24,16,228,290),inn=ring(a,6,5,232,260),lift=i%2?1.6:-.4,ex=[Math.cos(a),0,Math.sin(a)];
  m.seg(ruff,add(inn,[0,lift*.4,0]),add(out,[0,lift,0]),3.8,2,frill,{side:ex,over:.5});
  m.card(ruff,add(out,[Math.sin(a)*.3,lift-4,-Math.cos(a)*.3]),4.6,10,pleat,{px:2,ex,ey:[0,1,0]})}
 for(let i=0;i<20;i++){const a=(i+.5)/20*Math.PI*2,out=ring(a,17,11,222,276);m.card(ruff,add(out,[0,-1.6,0]),5,7,pleat,{px:2,ex:[Math.cos(a),0,Math.sin(a)]})}

 // ---- the head: no face but one eye above a torn veil
 const head=B('head','look',P(370,262,-2));
 box(head,370,208,0,14,17,13,worn([150,140,130]));box(head,370,192,1.5,16,11,13,skin);box(head,370,160,1,12,5,11,skin);
 box(head,370,193,-6.6,17,10,2,worn([176,164,148]));
 const white=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,top=-(1-x*x)*.98,bot=(1-x*x)*.86;if(y<top||y>bot)return null;if(y<top+.2||y>bot-.14)return[24,16,20];return[...tone([222,214,196],(.84+(y-top)*.14)*(1-Math.abs(x)*.22)+n*.05),Math.abs(x)>.55&&n>.86?0:.6]});
 B('eye_white',head,P(370,192,-11));m.card('eye_white',P(370,192,-11),15,8.5,white,{px:4});
 const iris=paint((u,v,{n,i,j})=>{const x=u*2-1,y=v*2-1,d=Math.hypot(x,y);if(d>1||y<-.82)return null;if(d<.34)return[8,8,10];if(Math.hypot(x+.34,y+.36)<.17)return[240,244,232,1];
  if(d>.82)return[38,54,38,.7];const ray=Math.sin(Math.atan2(y,x)*17)>.2;return[...(ray?[150,170,108]:[104,132,86]),.75]});
 B('eye',head,P(370,193,-11.4));m.card('eye',P(370,193,-11.3),6,6,iris,{px:4});
 // heavy lids
 for(const[pts,w]of[[[[322,196],[340,178],[358,169],[374,168],[392,174],[408,184],[419,194]],2.4],[[[326,200],[346,211],[368,216],[390,212],[412,200]],1.5]])
  {const c=curve(path(pts,-11.6),2);for(let i=0;i<c.length-1;i++)m.seg(head,c[i],c[i+1],w,1.8,skin,{over:.7,px:2})}
 const brow=curve(path([[316,192],[332,170],[356,157],[384,157],[408,171],[424,190]],-9.6),2);for(let i=0;i<brow.length-1;i++)m.seg(head,brow[i],brow[i+1],2,2.4,worn([120,106,100]),{over:.8});
 // the torn veil, with his sign on it
 const veil=paint((u,v,{n,i,j,W})=>{const x=u*2-1,half=1-v*.42-Math.max(0,v-.55)*.5;if(Math.abs(x+Math.sin(v*5)*.06)>half-hash(3,j>>1,13)*.1)return null;
  // drawn up to the lids, and torn there too
  if(v<.19*(1-x*x)+hash(i>>1,7,14)*.035)return null;
  if(v>.72+hash(i>>1,0,11)*.28)return null;if(hash(i,j>>2,12)<.05&&v>.4)return null;
  if(sign(x*22,(v-.4)*58))return[54,20,30];const fold=Math.sin(x*11+Math.sin(v*4)*1.5);return tone(fold>.4?C.white:fold>-.5?[190,184,172]:[148,142,134],.93+n*.1)});
 B('veil',head,P(370,212,-9));m.card('veil',P(370,263,-15.8),U(106),U(122),veil,{px:3,ey:[0,1,.45]});
 m.card('veil',P(367,256,-14.4),U(86),U(106),veil,{px:2,ey:[0,1,.42]});
 const thread=paint((u,v,{n})=>tone([206,200,192],.85+n*.2));
 for(const[pts,w]of[[[[385,262,-18.2],[420,292,-15],[452,276,-16],[482,262,-15],[512,246,-13]],1.2],[[[378,286,-18.2],[410,318,-16],[444,316,-17],[476,292,-16],[508,296,-14]],1],
   [[[392,246,-17],[430,252,-14],[456,230,-14],[492,226,-12]],.8],[[[372,300,-18.2],[392,330,-15],[428,340,-16],[452,330,-16]],.8],[[[360,296,-18.2],[350,322,-15],[330,330,-15]],.8]])
  {const c=curve(path(pts),2);m.tube('veil',c,w,w*.5,thread,{px:2})}
 const bubble=paint((u,v)=>{const d=Math.hypot(u-.5,v-.5);return d>.5||d<.3?null:[214,200,204]});
 for(const[x,y,r]of[[466,250,3.5],[492,234,2.6],[505,268,3],[522,240,4],[447,300,2.4],[484,312,2.2],[520,288,2]])m.card('veil',P(x,y,-15),r,r,bubble,{px:2});

 // ---- antlers, ram horns, the long black horns
 for(const s of[1,-1]){const X=x=>s>0?x:mirror(x),n=s>0?'right':'left',A=B('antler_'+n,head,P(X(340),165,0));
  const t=(pts,w0,w1)=>m.tube(A,curve(path(pts.map(([x,y,z])=>[X(x),y,z])),2),w0,w1,boneP,{over:.35,px:2});
  t([[342,170,1],[306,156,5],[258,142,10],[214,114,9],[188,76,3],[180,40,-6],[188,12,-14]],4.4,1);
  t([[240,130,10],[226,98,16],[226,64,20],[238,34,19]],3,1);
  t([[286,150,7],[270,118,0],[264,82,-8],[272,52,-13],[290,34,-15]],3.1,1);
  t([[320,158,3],[314,126,9],[318,100,13],[332,82,14]],2.5,.9);
  const R=B('horn_'+n,head,P(X(335),195,0)),spiral=[[338,188,2],[318,172,8],[294,170,10]];for(let i=1;i<=10;i++){const a=-Math.PI/2-i*.63,r=38-i*2.85;spiral.push([280+Math.cos(a)*r,208+Math.sin(a)*r,9-i*2.4])}
  m.tube(R,path(spiral.map(([x,y,z])=>[X(x),y,z])),6.4,1.8,horn,{over:.6});
  const T=B('tusk_'+n,head,P(X(340),235,-6));m.tube(T,curve(path([[X(344),238,-8],[X(300),256,-13],[X(252),246,-13],[X(214),226,-7],[X(182),196,3]]),2),3.2,.8,iron,{over:.5});
  // strings from the antlers: a star and a little gilded mask
  const O=B('charm_'+n,A,P(X(226),105,7));
  for(const[x,y0,y1]of[[198,62,150],[226,70,196]])m.seg(O,P(X(x),y0,x<210?2:8),P(X(x),y1,x<210?2:8),.5,.5,cord,{px:2});
  const star=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,a=Math.atan2(x,-y),r=Math.hypot(x,y),k=Math.abs(((a/(Math.PI*2)*5)%1+1)%1-.5)*2;return r<.4+.6*k**1.6?tone([212,176,88],.85+n*.3):null});
  m.card(B('star_'+n,O,P(X(198),150,2)),P(X(198),160,2),5,5,star,{px:3});
  const mask=paint((u,v,{n,i,j})=>{if(Math.hypot((u-.5)*1.02,(v-.45)*.9)>.52)return null;const x=Math.abs(u-.5);if(v>.3&&v<.46&&x>.12&&x<.3)return[30,16,12];if(v>.66&&v<.76&&x<.2)return[80,28,24];if(x<.05&&v>.3&&v<.62)return[120,88,38];return tone(C.gold,.85+n*.35)});
  box(O,X(226),212,8,5,6,3,gold);m.card(O,P(X(226),212,6.2),6.4,7.6,mask,{px:3})}
 const chain=path([[198,62,2],[240,92,7],[300,112,-2],[370,120,-6],[440,112,-2],[500,92,7],[542,62,2]]);
 for(let i=0;i<chain.length-1;i++)m.seg(head,chain[i],chain[i+1],1.2,1.2,cord,{px:2,over:.6});

 // ---- on his brow: a circlet, a small pale head with many little arms, roses, green blades and a red orb
 const cr=B('crown',head,P(370,160,-4));
 for(let i=0;i<9;i++){const a=(i-4)*.33;box(cr,370-Math.sin(a)*52,160+(1-Math.cos(a))*40,-8.2*Math.cos(a)+1.4,3.4,2.4,2,gold,{px:2,ex:[Math.cos(a),0,Math.sin(a)]});if(i%2==0)box(cr,370-Math.sin(a)*52,151+(1-Math.cos(a))*40,-8*Math.cos(a)+1.4,1.6,3,1.4,gold,{px:2,ex:[1,1,0],ey:[-1,1,0]})}
 const doll=paint((u,v,{n,f})=>{if(f=='north'){const x=Math.abs(u-.5);if(v>.42&&v<.56&&x>.12&&x<.3)return[34,20,26];if(v>.74&&v<.82&&x<.14)return[120,70,70];if(u>.5+Math.sin(v*14)*.05)return tone([128,90,70],.9+n*.15);}return tone([214,198,182],.9+n*.14)});
 box(cr,370,140,-6,5,6,5,doll,{px:3});box(cr,370,152,-5.6,3,3,3,doll,{px:2});
 for(const[a,b,c]of[[[360,152],[345,146],[346,128]],[[380,152],[396,146],[394,128]],[[356,158],[332,162],[322,182]],[[384,158],[408,162],[418,182]]]){m.seg(cr,P(a[0],a[1],-7),P(b[0],b[1],-8),1.4,1.4,skin,{px:2,over:.5});m.seg(cr,P(b[0],b[1],-8),P(c[0],c[1],-8.4),1.2,1.2,a[0]<370?doll:skin,{px:2,over:.4})}
 const rose=(main,deep)=>paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y),a=Math.atan2(y,x);if(r>.92+.08*Math.cos(a*5))return null;const s=Math.sin(r*11-a*2);return tone(s>.25?main:deep,.9+n*.2)});
 for(const x of[322,418]){box(cr,x,156,-5,5,5,3,worn([96,22,38]),{ex:[1,.4,0]});m.card(cr,P(x,156,-6.8),8.5,8.5,rose([150,42,60],[84,16,34]),{px:3})}
 const blade=paint((u,v,{n,i})=>Math.abs(u-.5)>.5*Math.min(1,v*1.3)?null:tone(Math.abs(u-.5)<.12?[150,168,104]:[70,104,62],.9+n*.25));
 for(let i=0;i<7;i++){const a=(i-3)*.33,l=58-Math.abs(i-3)*6,b=[370-Math.sin(a)*-20,150],t=[b[0]+Math.sin(a)*l*1.2,150-Math.cos(a)*l];m.card(cr,P((b[0]+t[0])/2,(b[1]+t[1])/2,-1.5+(i%2)),3.4,U(l),blade,{px:2,ey:unit(sub(P(...t,0),P(...b,0)))})}
 const dome=worn([138,42,34],{grain:.2});box(cr,370,104,3,12,9,8,dome);box(cr,370,92,3,9,4,7,dome);box(cr,370,104,3,8,9,10,dome);
 m.seg(cr,P(370,128,-1.6),P(370,40,-1.6),1,1,gold,{px:2});for(const a of[0,.79,1.57,2.36])m.seg(cr,P(370-Math.cos(a)*40,93-Math.sin(a)*26,-2),P(370+Math.cos(a)*40,93+Math.sin(a)*26,-2),.7,.7,gold,{px:2});
 box(cr,370,93,-2.4,3,3,1,worn([92,132,148],{glow:.6}),{px:3,ex:[1,1,0],ey:[-1,1,0]});
 box(cr,370,54,-1.6,6,4,4,gold,{px:2});box(cr,370,43,-1.6,3,2,3,gold,{px:2});
 // a broken finial: a ring cracked open
 for(let i=1;i<8;i++){const a=i/8*Math.PI*2+Math.PI/2;box(cr,370-Math.cos(a)*11,27+Math.sin(a)*11,-1.6,1.5,1.5,1.5,gold,{px:2,ex:[Math.sin(a),-Math.cos(a),0]})}

 // ---- eight arms
 const sleeve=(b,a,c,w)=>{m.seg(b,a,mix3(a,c,.58),w,w,swirl,{over:3});const d=unit(sub(c,a));for(const t of[.3,.55]){const at=mix3(a,c,t);m.seg(b,sub(at,mul(d,.9)),add(at,mul(d,.9)),w+2.2-t,w+2-t,swirl)}};
 const bangle=(b,at,dir,r)=>{const d=unit(dir),e=unit(cross(d,[0,0,1])),f=unit(cross(d,e));for(let i=0;i<6;i++){const a=i/6*Math.PI*2,q=add(at,add(mul(e,Math.cos(a)*r),mul(f,Math.sin(a)*r)));m.box(b,q,[r*1.1,.7,.7],gold,{px:3,ex:add(mul(e,-Math.sin(a)),mul(f,Math.cos(a))),ey:d})}};
 /** A hand at the wrist: up is where the fingers point, side the way from the small finger to the thumb, curl how far each of
  *  thumb, pointer, middle, ring and small finger is bent toward the front of the palm. */
 function mkHand(b,wrist,up,side,curl,{spread=.12,front}={}){const Y=unit(up),X=unit(sub(side,mul(Y,side.reduce((n,v,i)=>n+v*Y[i],0))));let Z=front?unit(front):[0,0,-1];Z=unit(sub(Z,mul(Y,Z.reduce((n,v,i)=>n+v*Y[i],0))));
  const G=1.22,at=(x,y,z=0)=>add(wrist,add(mul(X,x*G),add(mul(Y,y*G),mul(Z,z*G))));
  m.box(b,at(0,3.3),[8.6,8.4,3.6],hand,{ex:X,ey:Y,px:1});m.box(b,at(0,.4),[6,4,3.4],hand,{ex:X,ey:Y});
  for(let k=0;k<4;k++){const x=2.6-k*1.75,l=[4.3,4.8,4.4,3.5][k],c=curl[k+1],a1=c*1.4,a2=a1+c*1.6,sp=(1.5-k)*spread;
   const d=a=>unit(add(add(mul(Y,Math.cos(a)),mul(Z,Math.sin(a))),mul(X,sp*Math.cos(a)))),p0=at(x,6.4),p1=add(p0,mul(d(a1),l*G)),p2=add(p1,mul(d(a2),l*.85*G));
   // a finger that is nearly straight is one piece
   if(c<.45)m.seg(b,p0,p2,1.9,2,hand,{px:2,over:.6,side:X});else{m.seg(b,p0,p1,2,2.1,hand,{px:2,over:.6,side:X});m.seg(b,p1,p2,1.7,1.8,hand,{px:2,over:.5,side:X})}}
  const c=curl[0],p0=at(3,1.8),p1=add(p0,mul(unit(add(add(mul(X,1-c*.6),mul(Y,.75)),mul(Z,c*.8))),3.6)),p2=add(p1,mul(unit(add(add(mul(X,.3-c*.9),mul(Y,1)),mul(Z,c*1.2))),3));
  m.seg(b,p0,p2,2.2,2.2,hand,{px:2,over:.8,side:X});return at}
 const arm=(name,S,E,W,h)=>{const up=B('arm_'+name,'body',S),fo=B('fore_'+name,up,E),ha=B('hand_'+name,fo,W);
  sleeve(up,S,E,9);m.box(fo,E,[6,6,6],swirl,{ex:[1,.6,0]});m.seg(fo,E,mix3(E,W,.5),5.4,5.4,skin,{over:2});m.seg(fo,mix3(E,W,.45),W,4.4,4.4,skin,{over:1});
  bangle(fo,mix3(E,W,.82),sub(W,E),4);return{at:mkHand(ha,W,h.up,h.side,h.curl,h),hand:ha}};
 // A: raised, open, the many-sided stone above it
 const A=arm('right_1',P(292,352,6),P(160,344,10),P(150,212,11),{up:[0,1,0],side:[1,0,0],curl:[0,0,0,0,0],spread:.03});
 // B: the moon
 const Bm=arm('right_2',P(290,398,0),P(168,402,-10),P(76,332,-19),{up:[.55,.83,0],side:[-.8,.6,0],curl:[.1,.3,.35,.4,.45]});
 // C: palm up, a little pale creature holding up a blossom in a glass
 const Cf=arm('right_3',P(296,448,3),P(184,532,5),P(104,506,-2),{up:[1,.2,-.2],side:[0,.1,-1],front:[0,1,0],curl:[.3,.25,.3,.35,.4]});
 // D: cupped beneath the globe
 const Dg=arm('right_4',P(306,500,-2),P(214,612,1),P(258,690,-17),{up:[-.75,-.2,-.5],side:[0,.6,-1],front:[.2,1,0],curl:[.2,.2,.25,.3,.35]});
 // left: pointing to heaven with the shell over the finger
 const Ap=arm('left_1',P(448,352,6),P(606,350,10),P(692,304,10),{up:[0,1,0],side:[1,0,0],curl:[.1,0,1,1,1],spread:.02});
 // the staff
 const Bs=arm('left_2',P(452,396,0),P(566,398,-12),P(588,262,-21),{up:[-1,.05,0],side:[0,1,0],front:[0,0,-1],curl:[.6,.95,.95,.95,.95],spread:0});
 // the sun
 const Cs=arm('left_3',P(444,456,3),P(560,578,4),P(642,588,-3),{up:[-1,.15,-.2],side:[0,0,-1],front:[0,1,0],curl:[.2,.3,.35,.4,.45]});
 const Dg2=arm('left_4',P(434,500,-2),P(526,612,1),P(482,690,-17),{up:[.75,-.2,-.5],side:[0,.6,-1],front:[-.2,1,0],curl:[.2,.2,.25,.3,.35]});

 // ---- what the hands hold, each on a bone of its own
 // the many-sided stone
 B('solid',A.hand,P(150,84,-2));const facet=k=>paint((u,v,{n,f})=>{const x=Math.abs(u-.5),y=Math.abs(v-.5);if(x+y>.82)return null;const l={up:1.12,north:.98,east:.82,west:.9,down:.66,south:.8}[f]*k;return tone([196,192,184],(x+y>.66||Math.abs(y-x*.5-.18)<.035?.74:1)*l)});
 for(const[ex,ey,k]of[[[1,0,0],[0,1,0],1],[[1,1,0],[-1,1,0],.93],[[1,0,1],[0,1,0],.86],[[0,1,1],[0,-1,1],1.05]])m.box('solid',P(150,84,-2),[7,7,7],facet(k),{ex,ey,px:2});
 // the moon with a face
 const mb=B('moon',Bm.hand,P(78,290,-12));
 const arc=[[140,188],[100,201],[68,226],[52,258],[52,288],[66,310],[94,322],[126,318],[154,302]],ac=arc.map(([x,y])=>P(x-14,y,-13)),wd=t=>1+7.6*Math.sin(Math.PI*Math.min(1,Math.max(0,t*.94+.03)))**1.1;
 const moonP=paint((u,v,{n,i,j})=>tone(n>.93?[150,146,142]:[206,202,188],.9+hash(i>>2,j>>2,7)*.14));
 for(let i=0;i<ac.length-1;i++)m.seg(mb,ac[i],ac[i+1],wd(i/(ac.length-1)),4.6,moonP,{over:1.8});
 const prof=[[138,183],[112,206],[104,224],[112,237],[101,244],[105,252],[130,274],[106,279],[114,286],[101,291],[112,297],[102,302],[116,312],[121,319],[150,301],[128,324],[86,329],[52,316],[35,290],[35,258],[50,224],[84,197]];
 const inside=(x,y,q)=>{let c=false;for(let i=0,j=q.length-1;i<q.length;j=i++){const[xi,yi]=q[i],[xj,yj]=q[j];if((yi>y)!=(yj>y)&&x<(xj-xi)*(y-yi)/(yj-yi)+xi)c=!c}return c};
 const line=(x,y,ax,ay,bx,by,w)=>{const dx=bx-ax,dy=by-ay,t=Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy)));return Math.hypot(x-ax-dx*t,y-ay-dy*t)<w};
 const profile=paint((u,v,{n,i,j})=>{const x=32+u*120,y=181+v*150;if(!inside(x,y,prof))return null;
  // the brow, a heavy lid over a sliver of eye, the wing of the nose, the lips, a hollow of the cheek
  if(line(x,y,80,237,106,237,2.4))return[104,96,92];if(line(x,y,83,247,100,249,2.2))return[76,64,66];if(line(x,y,88,251,98,252,1.8))return[40,30,34];if(line(x,y,84,243,100,243,2.6))return[236,232,214];
  if(line(x,y,101,267,108,275,2)||line(x,y,104,250,124,272,1.4))return[132,124,116];if(line(x,y,101,285,113,286,2.6)||line(x,y,103,296,111,296,2.2))return[132,72,74];if(line(x,y,93,291,108,291,1.3))return[66,44,48];
  if(line(x,y,74,268,86,296,1.6))return[158,152,142];
  // a faint light of its own along the back of it
  if(!inside(x-5,y,prof)||!inside(x-4,y+4,prof)||!inside(x-4,y-4,prof))return[...tone([136,144,146],.95+n*.08),.5];
  const near=!inside(x+4,y,prof);return tone(n>.94?[150,146,142]:[210,206,190],(near?1.12:.92)+hash(i>>2,j>>2,7)*.1)});
 for(const z of[-16,-10.4])m.card(mb,P(92,256,z),U(120),U(150),profile,{px:3});

 // the sun with a face
 const sn=B('sun',Cs.hand,P(644,510,-17));
 const rays=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y),a=Math.atan2(y,x),k=Math.round(a/(Math.PI/9)),long=k&1;
  if(r<.5)return null;const da=a-k*Math.PI/9-Math.sin(r*17)*.09*(long?0:1),w=long?.13*(1-(r-.5)/.5):.05;return Math.abs(da)<w&&r<(long?.98:.88)?!long&&r<.74?[...tone([150,112,48],.95+n*.1),.5]:tone(long?[200,152,62]:[170,128,58],.9+n*.3):null});
 m.card(sn,P(644,510,-16.5),U(150),U(150),rays,{px:2});
 const sunP=paint((u,v,{n,f})=>{const x=Math.abs(u-.5)*2,y=Math.abs(v-.5)*2;if(x*x+y*y>1.3)return null;return tone([188,148,64],.88+n*.22)});
 for(const[a,d]of[[0,4],[.79,3.4]])m.box(sn,P(644,510,-17),[9.5,9.5,d],sunP,{ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0],px:2});
 const face=paint((u,v,{n})=>{const X=u*38-19,y=v*38,x=Math.abs(X),r=Math.hypot(X,y-19);if(r>19)return null;
  const gold_=tone([200,162,76],1.08-Math.hypot(u-.42,v-.4)*.45+n*.07),cut=[104,66,30],deep=[62,36,20],high=[232,200,116];
  if(r>16.6)return[...tone([158,118,50],.9+n*.15),.5];if(r>15.4)return cut;
  // brows, the full upper lids, and under them what little is open
  const brow=10.2+((x-7)**2)*.07,lid=16+((x-7)**2)*.06;
  if(x>2&&x<12.5&&Math.abs(y-brow)<.8)return cut;
  if(x>3&&x<11.5){if(y>lid-3.2&&y<lid-1.9)return cut;if(y>=lid-1.9&&y<lid-.4)return high;if(y>=lid-.4&&y<lid+.8)return deep;if(y>=lid+.8&&y<lid+2&&Math.abs(x-7)<2.2)return Math.abs(x-7)<1?deep:[214,200,160];if(y>=lid+3&&y<lid+4&&x<10.5)return cut}
  // the long nose with its shaded side
  if(y>11&&y<24){if(X>.8&&X<2)return cut;if(X>-1.2&&X<=.8)return high}
  if(y>=23.4&&y<24.8&&x<3.6&&x>1)return deep;
  // the mouth, turned down a little, a full lower lip under it, and the chin
  const mouth=28+x*x*.035;if(x<6.5&&Math.abs(y-mouth)<.7)return deep;if(x<4.5&&y>mouth-2&&y<=mouth-.7)return[150,96,44];if(x<3.6&&y>mouth+.7&&y<mouth+2)return high;
  if(x<3&&Math.abs(y-33+x*x*.08)<.6)return cut;
  // engraved cheeks
  if(x>7&&x<13&&y>22&&y<29&&((x+y)|0)%3==0)return[150,108,46];return gold_});
 m.card(sn,P(644,510,-19.2),9.5,9.5,face,{px:4});
 // the shell, over the raised finger
 const sh=B('shell',Ap.hand,P(694,150,-3));
 const coil=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y),a=Math.atan2(y,x);if(r>.98)return null;const s=((Math.log(r+.06)*2.9-a/(Math.PI*2))%1+1)%1;return tone(s<.2?[44,70,60]:s<.6?[96,128,108]:[140,162,132],.9+n*.2)});
 for(const[a,d]of[[0,4],[.79,3.6]])m.box(sh,P(694,150,-3),[9,9,d],worn([92,122,104]),{ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0],px:2});
 m.card(sh,P(694,150,-5.4),11,11,coil,{px:3});m.card(sh,P(694,150,-.6),11,11,coil,{px:2});
 m.tube(sh,curve(path([[668,160,-3],[652,176,-4],[636,196,-5]]),3),3,1,worn([172,128,144]),{px:2});
 for(const[x,y,r]of[[628,210,3],[640,224,2],[618,222,2.4]])m.card(sh,P(x,y,-5),r,r,bubble,{px:2});
 // the blossom in glass, held up by a little pale creature
 const fw=B('blossom',Cf.hand,P(58,368,-18));
 const limb=(a,b,w=1.3)=>m.seg(fw,P(a[0],a[1],-18),P(b[0],b[1],-18),w,w,worn([184,166,138]),{px:2,over:.5});
 limb([60,424],[60,458],2.4);limb([60,458],[78,470]);limb([78,470],[74,494]);limb([60,458],[46,476]);limb([46,476],[52,496]);limb([60,430],[82,434]);limb([82,434],[86,414]);limb([60,430],[40,424]);limb([40,424],[38,404]);
 box(fw,60,372,-18,8,8,8,paint((u,v,{n,i,j})=>{const x=Math.abs(u-.5)*2,y=Math.abs(v-.5)*2;if(x*x+y*y>1.35)return null;return tone(hash(i>>1,j>>1,21)>.45?[178,78,104]:[124,40,70],.9+n*.3)}),{px:2});
 const glass=paint((u,v,{n})=>{const d=Math.hypot(u-.5,v-.5);if(d>.5)return null;if(d>.455)return[176,196,204];return Math.hypot(u-.3,v-.27)<.08||Math.abs(d-.4)<.022&&u<.45&&v<.45?[226,236,238]:null});
 for(const ex of[[1,0,0],[0,0,1],[.7,0,.7],[-.7,0,.7]])m.card(fw,P(60,372,-18),13,13,glass,{px:2,ex});
 // the staff and its star
 const st=B('staff',Bs.hand,P(604,262,-13));
 m.seg(st,P(597,1006,-14),P(604,640,-14),2,2,gold,{px:2,over:.4});m.seg(st,P(604,640,-14),P(611,150,-13),2,2,gold,{px:2,over:.4});
 for(const y of[960,700,420,330,200,170])box(st,600+(1000-y)*.013,y,-13.8,3.4,1.8,3.4,gold,{px:2});
 box(st,612,142,-13,5,7,5,gold);box(st,612,126,-13,7,4,6,gold);
 const boss=paint((u,v,{n})=>{const x=u-.5,y=v-.5,r=Math.hypot(x,y),a=Math.atan2(y,x);if(r>.5)return null;return Math.sin(r*24+a*3)>.2?[...tone([164,138,68],.95+n*.1),.5]:tone([124,100,46],.9+n*.25)});
 const whorl=B('staff_spiral',st,P(612,86,-13));
 for(const[a,d]of[[0,5],[.79,4.4]])m.box(whorl,P(612,86,-13),[11,11,d],gold,{ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0],px:2});
 m.card(whorl,P(612,86,-15.8),12,12,boss,{px:3});
 for(let i=0;i<7;i++){const a=i/7*Math.PI*2+Math.PI/2,q=r=>P(612-Math.cos(a)*r,86-Math.sin(a)*r,-13);m.seg(whorl,q(30),q(48),3.6,2.4,gold,{px:2});m.seg(whorl,q(47),q(64),1.6,1.4,gold,{px:2});m.box(whorl,q(67),[2,2,2],gold,{px:2,ex:[1,1,0],ey:[-1,1,0]})}

 const shift=(name,dz)=>{const b=m.bones.find(b=>b.name==name);b.pivot[2]+=dz;for(const c of b.cubes){c.from[2]+=dz;c.pivot[2]+=dz}for(const k of m.bones.filter(k=>k.parent==name))shift(k.name,dz)};
 for(const[n,dz]of[['solid',12],['moon',-9],['blossom',12],['shell',12],['staff',-9],['sun',12]])shift(n,dz);

 // ---- on his breast: the book, the great fish, the strings of skulls
 const bk=B('book','body',P(372,440,-13));
 const cover=paint((u,v,{n,i,j,W,H,f})=>{if(f!='north'&&f!='south')return tone([60,36,28],.9+n*.2);const x=Math.abs(u-.5),y=Math.abs(v-.5);if(x>.4&&y>.42)return C.gold;if(sign((u-.5)*44,(v-.5)*56))return tone(C.gold,1.05);return tone([70,40,30],(x>.34||y>.4?.75:.95)+n*.2)});
 m.box(bk,P(376,454,-15.6),[15,19,5],cover,{px:3,ex:[1,-.08,0],ey:[.08,1,0]});
 const page=paint((u,v,{n,i,j})=>tone(j%2&&u>.14&&u<.86&&hash(i>>1,j,31)>.45?[132,118,102]:[214,204,180],.94+n*.08));
 for(const[x,a]of[[350,.6],[358,.3],[368,.08],[382,-.2],[394,-.45],[404,-.72]])m.box(bk,P(x-a*9,372+a*a*16,-15.8),[.4,9,4.4],page,{px:3,ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0]});
 box(bk,376,394,-15.6,15,1.4,5,page,{px:2});
 const fish=B('fish','body',P(370,500,-17));
 const scale=paint((u,v,{n,i,j,f,W})=>{const up=f=='north'||f=='south';const k=f=='up'?1.15:f=='down'?.7:up&&u<.28?.6:up&&u>.72?1.3:1;const s=((i+(j>>1&1)*2)%4==0&&j%2==0);return tone([112,112,106],k*(s?1.28:1)*(.93+n*.14))});
 const spine=[[196,509],[232,504],[282,510],[332,522],[392,532],[450,522],[505,500],[548,480]],wid=[6,10,11.5,11,9.5,7,4.4,2.6];
 const sc=curve(path(spine,-18),2);for(let i=0;i<sc.length-1;i++){const t=i/(sc.length-1)*(wid.length-1),k=Math.floor(t),w=wid[k]+(wid[Math.min(wid.length-1,k+1)]-wid[k])*(t-k);m.seg(fish,sc[i],sc[i+1],w,w*.55,scale,{over:1.6,side:[0,1,0],px:2})}
 box(fish,194,512,-18,5,5,4,scale,{px:2,ex:[1,.2,0]});
 const eyeF=paint((u,v)=>{const d=Math.hypot(u-.5,v-.5);return d>.5?null:d<.22?[14,12,14]:d<.4?[206,188,128]:[52,50,48]});m.card(fish,P(226,496,-21.4),3.2,3.2,eyeF,{px:4});
 m.card(fish,P(196,522,-20.6),6,1,paint(()=>[52,38,42]),{px:3,ex:[1,-.3,0]});
 m.card(fish,P(248,510,-21.6),.8,8,paint(()=>[62,60,62]),{px:3,ex:[1,-.15,0]});
 const fin=paint((u,v,{n,i})=>{if(v>1-Math.abs(u-.5)*.4-hash(i,0,8)*.2)return null;return tone(i%2?[180,176,160]:[118,116,108],.9+n*.2)});
 for(const[x,y,w,h,a,z]of[[290,558,9,9,.6,-21],[344,566,8,8,.9,-20],[440,542,7,6,.4,-20],[330,488,16,5,3.14,-18],[420,492,12,5,3.3,-18]])m.card(fish,P(x,y,z),w,h,fin,{px:3,ex:[Math.cos(a),Math.sin(a),0],ey:[-Math.sin(a),Math.cos(a),0]});
 m.card(fish,P(576,470,-18),10,12,paint((u,v,{n,i,j})=>{const y=Math.abs(v-.5)*2;if(y>.25+u*.75||(u>.6&&y<(u-.6)*1.4))return null;return tone((j%3)?[186,180,160]:[110,108,100],.9+n*.2)}),{px:3,ex:[1,.35,0],ey:[-.35,1,0]});
 const skull=paint((u,v,{n,f,i,j})=>{let k=.93+n*.12;if(f=='north'){const x=Math.abs(u-.5);if(Math.hypot(x-.22,(v-.52)*1.05)<.15)return[26,18,22];if(v>.66&&v<.82&&x<.09-(.82-v)*.4)return[40,28,30];if(v>.9&&((u*7|0)%2))return[84,68,58];if((v<.12&&x>.34)||(v>.82&&x>.38))return null}return tone([206,198,180],f=='down'?k*.7:k)});
 const skulls=(n,pts,dz)=>{B(n,'body',P(...pts[0],-10));pts.forEach(([x,y],i)=>{const z=-10.5-dz[i],tilt=(x<370?-1:1)*(i%3-1)*.12;box(B(n.replace('skulls','skull')+'_'+(i+1),n,P(x,y+2,z)),x,y+5,z,5.4,6,4.6,skull,{px:3,ex:[1,tilt,0],ey:[-tilt,1,0]})})};
 const sk=[[276,366],[272,408],[278,450],[284,540],[300,580]],dz=[0,0,0,8,10];
 skulls('skulls_right',sk,dz);skulls('skulls_left',sk.map(([x,y])=>[mirror(x),y]),dz);

 // ---- the globe with the stolen spirit, on a pale flower
 const gl=B('globe','body',P(368,628,-24));
const sp=B('spirit',gl,P(368,628,-24)),gs=B('glass',gl,P(368,628,-24));
 const deep=paint((u,v,{n,i,j})=>{const d=Math.hypot(u-.5,v-.5);if(d>.47)return null;const sp_=hash(i,j,6)>.985;return[...tone(sp_?[150,120,90]:d<.27?[62,36,32]:d<.38?[44,22,28]:[28,15,24],.93+n*.14),.6]});
 m.card(gs,P(368,628,-18.4),U(102),U(102),deep,{px:2});
 {// the magician, curled and half turned to the viewer's left; f ahead of the figure, u up, s toward the viewer's right
  const C0=P(368,630,-24),fw=unit([.74,0,-.67]),sd=unit([-.67,0,-.74]),at=(f,u,q=0)=>add(C0,[fw[0]*f+sd[0]*q,u,fw[2]*f+sd[2]*q]);
  /** A colour that carries its own light and shade, since it is drawn without any. */
  const lit=(c,{stars,hem}={})=>paint((u,v,{f,n,i,j})=>{const k={up:1.14,north:1,east:.74,west:.86,down:.56,south:.7}[f]*(1.06-v*.18)*(.93+n*.12);
    if(stars&&hash(i,j,41)>.955)return[255,226,140,1];if(hem&&v>.86&&f!='up'&&f!='down')return[...tone([222,180,96],k),1];return[...tone(c,k),1]});
  const robe=[196,142,88],hoodC=[128,70,46],flesh=[255,232,196];
  const box3=(b,p,size,mat,{lean=0,px=4}={})=>{const c=Math.cos(lean),t=Math.sin(lean);m.box(b,p,size,mat,{ex:add(mul(fw,c),[0,-t,0]),ey:add(mul(fw,t),[0,c,0]),px})};
  const limb=(b,a,c,w,mat)=>m.seg(b,a,c,w,w,mat,{px:4,over:.6,side:fw});
  box3(sp,at(.6,-4.6),[6.6,2.8,5.4],lit(robe,{hem:1}));box3(sp,at(-.6,-2.4),[4.4,3,4.4],lit(robe),{lean:.12});
  box3(sp,at(-.3,.1),[3.8,3.4,3.8],lit(robe),{lean:.2});limb(sp,at(-.4,-3.6,2),at(3.6,-3,1.4),2,lit(robe,{hem:1}));
  const sh=B('spirit_head',sp,at(0,1.6));
  box3(sh,at(.8,3.3),[2.8,3.4,2.8],lit(flesh),{lean:.12});
  // the face: a shut eye, a brow, the nose and a mouth
  m.card(sh,at(2.32,3.2),2.9,3.4,paint((u,v,{n})=>{const x=Math.abs(u-.5);if(Math.hypot(x,(v-.48)*.95)>.52)return null;if(v>.3&&v<.36&&x>.12&&x<.34)return[120,72,46,1];if(v>.42&&v<.5&&x>.13&&x<.31)return[66,32,28,1];
    if(x<.07&&v>.44&&v<.66)return[214,170,132,1];if(v>.72&&v<.79&&x<.17)return[176,92,84,1];if(v>.52&&v<.68&&x>.22&&x<.36)return[246,190,160,1];return[...tone(flesh,1.02-v*.1+n*.04),1]}),{ex:mul(sd,-1),px:5});
  box3(sh,at(2.6,3),[.7,1,.6],lit(flesh));
  // the hood, the magician's own: starred, and torn
  box3(sh,at(.3,5.4),[4,1.2,3.8],lit(hoodC,{stars:1}));box3(sh,at(-1.2,3.6),[1.4,4.4,3.8],lit(hoodC,{stars:1}),{lean:.1});
  for(const q of[-1.85,1.85])box3(sh,at(.4,3.7,q),[3.2,4,.7],lit(hoodC,{stars:1}),{lean:.1});
  box3(sh,at(-2.2,6),[2,2,2],lit(hoodC,{stars:1}),{lean:-.7});box3(sh,at(-3.3,6.6),[1.6,1.2,1.2],lit(hoodC),{lean:-1.2});
  const rag=seed=>paint((u,v,{n,i})=>v>.35+.65*hash(i>>1,seed,3)?null:[...tone(hoodC,1.05-v*.35+n*.12),1]);
  m.card(sh,at(2.2,5,0),3.8,1.6,rag(1),{ex:mul(sd,-1),px:4});for(const q of[-2.1,2.1])m.card(sh,at(1.9,2.3,q),1.2,3.4,rag(q>0?2:3),{ex:mul(fw,-1),px:4});
  m.card(sp,at(-.2,1.2,2.1),4.4,3,rag(4),{ex:mul(fw,-1),px:4});m.card(sp,at(-.2,1.2,-2.1),4.4,3,rag(5),{ex:fw,px:4});
  // an arm raised, the hand flat against the glass
  const ar=B('spirit_arm',sp,at(.2,1,2.2));limb(ar,at(.2,.9,2.2),at(2.2,-1.5,2.6),1.6,lit(robe));limb(ar,at(2.2,-1.5,2.6),at(4.6,.8,2),1.4,lit(robe,{hem:1}));
  box3(ar,at(5,1.6,1.9),[.8,1.7,1.4],lit(flesh));for(const q of[-.5,0,.5])limb(ar,at(5.1,2.3,1.9+q),at(5.5+Math.abs(q)*.4,4.1-Math.abs(q),1.9+q*1.5),.5,lit(flesh));
  limb(sp,at(0,.9,-2.2),at(1.4,-1.8,-2.6),1.6,lit(robe));limb(sp,at(1.4,-1.8,-2.6),at(3.4,-2,-.8),1.3,lit(robe,{hem:1}));box3(sp,at(4,-1.8,-.4),[1.2,1,1.2],lit(flesh));
  // the torn train of the robe, curled under it
  const tl=B('spirit_tail',sp,at(-1,-5));for(const[f,q,w,seed]of[[-1.6,1.6,3.4,7],[-2.6,0,4,8],[-1.6,-1.6,3.4,9]])
    m.card(tl,at(f,-6.4,q),w,2.8,paint((u,v,{n,i})=>v>.3+.7*hash(i>>1,seed,3)?null:[...tone(robe,.95-v*.4+n*.1),1]),{ex:mul(sd,-1),px:4});
 }

 // the glass: a rim about, rings in three planes and glints
 const rimP=paint((u,v,{n})=>{const x=u-.5,y=v-.5,d=Math.hypot(x,y),a=Math.atan2(y,x);if(d>.5)return null;if(d>.468)return[190,214,226,.6];
  if(d>.34&&d<.43&&a>-2.8&&a<-1.9)return[244,250,250,.8];if(Math.hypot(x+.2,y+.3)<.035||Math.hypot(x-.27,y-.22)<.022)return[255,255,255,1];return null});
 for(const ex of[[1,0,0],[0,0,1]])m.card(gs,P(368,628,-24),U(116),U(116),rimP,{px:4,ex});
 m.card(gs,P(368,628,-24),U(116),U(116),rimP,{px:2,ex:[1,0,0],ey:[0,0,-1]});
 // the pale flower it rests in
 const fl=B('globe_flower','body',P(368,678,-24));
 const petal=paint((u,v,{n})=>Math.abs(u-.5)>.5*Math.sqrt(Math.max(0,1-(v*1.0-.45)**2*3.2))?null:tone(Math.abs(u-.5)<.08?[170,128,56]:[214,188,112],.8+(1-v)*.3+n*.1));
 for(const[R,n,y,tip,w]of[[10,16,686,702,3.8],[7,12,692,712,3.4]])for(let i=0;i<n;i++){const a=i/n*Math.PI*2+y,c=P(368,y,-24),o=add(c,[Math.cos(a)*R,(682-tip)/K,Math.sin(a)*R]),d=sub(o,add(c,[Math.cos(a)*2,0,Math.sin(a)*2]));
  m.box(fl,mix3(add(c,[Math.cos(a)*3,0,Math.sin(a)*3]),o,.5),[w,len(d),0],petal,{px:2,ex:[-Math.sin(a),0,Math.cos(a)],ey:d})}
 box(fl,368,690,-24,9,3,9,worn([150,108,48]));
 for(let i=-4;i<=4;i++){const a=i*.36,c=P(368+Math.sin(a)*42,682+Math.cos(a)*18,-29.4+Math.abs(i)*.5);m.card(fl,c,3.6,7,petal,{px:3,ex:[Math.cos(a),Math.sin(a)*.7,0],ey:[-Math.sin(a),Math.cos(a),0]})}

 // ---- flowers that grow out of him
 const flower=(name,x,y,z,r,{petals=8,main,deep,eye=[170,124,44],fat=.62,stem=true,from}={})=>{const b=B(name,'body',P(x,y,z));r*=1.14;
  const col=(X,Y,k,off,n)=>{const d=Math.hypot(X,Y),a=Math.atan2(Y,X)+off,w=Math.abs(Math.cos(a*petals/2)),edge=(1-fat)+fat*w**.45;if(d>edge)return null;
   // stamens about a dark heart, each petal veined, shaded from the root and tipped with light
   if(d<.26){if(d<.1)return tone([44,22,18],.85+n*.4);return Math.sin(a*11)>.35&&d>.16?[240,212,120,0]:tone(eye,.8+n*.4)}
   if(d>edge-.05)return tone(deep,.72*k);const vein=Math.abs(Math.sin(a*petals*1.5))<.16&&d<edge*.8;
   const c=main.map((q,i)=>deep[i]+(q-deep[i])*Math.max(0,Math.min(1,(d-.26)*2.2)));return tone(w<.45?deep:c,k*(vein?.78:d>edge-.17?1.2:1)*(.93+n*.13))};
  // a heart set back, and four sides of petals turned forward about it
  const ct=Math.cos(.66),st=Math.sin(.66),h=r*.56,leafOf=fn=>paint((u,v,{n})=>{const[X,Y]=fn(u,v);return col(X,Y,1,0,n)});
  m.card(b,P(x,y,z),U(r*1.3),U(r*1.3),paint((u,v,{n})=>col((u-.5)*1.3,(v-.5)*1.3,.72,Math.PI/petals,n)),{px:2});
  const c0=P(x,y,z),mid=U(r*.5),out=U(h)/2,cup=(dx,dy)=>add(c0,[dx*(mid+out*ct),dy*(mid+out*ct),-out*st]);
  m.card(b,cup(0,1),U(r*1.8),U(h),leafOf((u,v)=>[(u-.5)*1.8,-(1-v*.56)]),{px:2,ey:[0,ct,-st]});
  m.card(b,cup(0,-1),U(r*1.8),U(h),leafOf((u,v)=>[(u-.5)*1.8,.44+v*.56]),{px:2,ey:[0,ct,st]});
  m.card(b,cup(1,0),U(h),U(r*1.8),leafOf((u,v)=>[-(1-u*.56),(v-.5)*1.8]),{px:2,ex:[ct,0,-st]});
  m.card(b,cup(-1,0),U(h),U(r*1.8),leafOf((u,v)=>[.44+u*.56,(v-.5)*1.8]),{px:2,ex:[ct,0,st]});
  box(b,x,y,z-.7,U(r*.55),U(r*.55),1.6,worn(eye,{grain:.35}),{px:2,ex:[1,.4,0]});
  if(from){const c=curve(path([[from[0],from[1],z+6],[(x+from[0])/2,(y+from[1])/2+16,z+3],[x,y,z+1.6]]),2);m.tube(b,c,1.2,1,worn([74,96,54]),{px:2});
   const leaf=paint((u,v,{n})=>Math.abs(u-.5)>.5*Math.sin(Math.PI*v)**.8?null:tone(Math.abs(u-.5)<.07?[140,160,96]:[70,106,60],.9+n*.2));
   for(const[k,a]of[[2,.9],[3,-1]])m.card(b,add(c[k],[Math.sin(a)*3,Math.cos(a)*3,-.4]),3.4,8,leaf,{px:2,ex:[Math.cos(a),-Math.sin(a),0],ey:[Math.sin(a),Math.cos(a),0]})}};
 flower('flower_orange',240,352,-17,30,{petals:12,main:[198,96,38],deep:[140,48,24],fat:.6,from:[300,400]});
 flower('flower_yellow',250,462,-19,25,{petals:22,main:[196,154,48],deep:[150,108,30],fat:.28,eye:[180,136,40],from:[300,460]});
 flower('flower_rose',226,546,-23,25,{petals:5,main:[160,44,62],deep:[92,18,36],fat:.2,eye:[120,28,46],from:[300,540]});
 flower('flower_blue',238,602,-22,32,{petals:5,main:[82,128,146],deep:[44,80,108],fat:.45,from:[320,610]});
 flower('flower_white',482,598,-22,36,{petals:16,main:[216,210,196],deep:[164,158,150],fat:.55,from:[420,620]});
 flower('flower_cornflower',508,440,-16,30,{petals:20,main:[78,118,146],deep:[40,72,108],fat:.5,eye:[168,128,48],from:[450,480]});
 flower('flower_poppy',532,532,-19,27,{petals:5,main:[178,60,36],deep:[126,28,24],fat:.25,from:[440,540]});
 flower('flower_anemone',494,378,-12,19,{petals:7,main:[208,190,190],deep:[142,104,120],fat:.4,from:[470,400]});
 flower('flower_dahlia',224,286,-13,21,{petals:14,main:[128,34,56],deep:[80,16,36],fat:.3,eye:[96,20,40],from:[320,350]});
 flower('flower_pink',520,304,-13,19,{petals:5,main:[174,88,96],deep:[122,44,58],fat:.35,from:[450,350]});

 // ---- the golden ribbons that bind
 const rib=paint((u,v,{n,i,j})=>tone(Math.sin(j*.45+i*1.6)>.35?[214,180,92]:Math.sin(j*.45+i*1.6)>-.5?C.gold:C.goldDark,.92+n*.14));
 const ribbon=(name,pts)=>{B(name,'body',P(pts[0][0],pts[0][1],pts[0][2]));const c=curve(path(pts),2);for(let i=0;i<c.length-1;i++)m.seg(name,c[i],c[i+1],2.6+1.6*Math.abs(Math.sin(i*1.6)),.8,rib,{over:1,side:[Math.cos(i*.66),0,Math.sin(i*.66)]})};
 ribbon('ribbon_right',[[196,380,-10],[152,450,-17],[212,500,-21],[248,596,-22],[300,690,-19],[360,752,-19],[420,826,-19],[505,880,-24],[552,860,-24]]);
 ribbon('ribbon_left',[[556,460,-11],[600,540,-18],[556,610,-20],[572,676,-22],[630,724,-20],[688,740,-16],[724,700,-12]]);
 ribbon('ribbon_low',[[300,640,-18],[250,668,-20],[232,716,-21],[182,700,-22],[140,736,-24]]);

 // ---- the great ring behind him, broken: what is left of a halo
 const halo=B('halo','body',P(370,480,13)),shard=B('halo_shard',halo,P(620,250,12));
 const rc=(a,R,z=13)=>P(370+Math.cos(a)*R*1.02,482-Math.sin(a)*R,z);
 for(let i=0;i<36;i++){const a=i/36*Math.PI*2,b=(i+1)/36*Math.PI*2;if(i==4||i==5)continue;m.seg(halo,rc(a,338),rc(b,338),3.8,2.4,workedLit,{over:.9,side:sub(rc(a,370),rc(a,338))})}
 for(const[a,dr,t]of[[7.2,-4,1.9],[9,-34,.4]]){const A0=a/60*Math.PI*2,c=rc(A0,338+dr,12);m.seg(shard,add(c,[Math.cos(t)*3,Math.sin(t)*3,0]),sub(c,[Math.cos(t)*3,Math.sin(t)*3,0]),3.6,2.4,worked)}
 for(let i=2;i<58;i+=5)if(i<5||i>11){const c=rc(i/60*Math.PI*2,352);m.box(halo,c,[2,2,2],gold,{ex:[1,1,0],ey:[-1,1,0]})}

 // ---- what is left of his wings: two bare arms of bone behind, a few burnt feathers
 const feather=paint((u,v,{n,i,j,seed})=>{const x=Math.abs(u-.5)*2;if(x>Math.sin(Math.PI*Math.min(.97,v*.92+.03))**.6)return null;if(hash(i,j>>1,seed)<.12&&v>.45)return null;if(v>.75+hash(i,0,seed)*.3)return null;
  return tone(x<.14?[170,160,150]:v>.62?[46,36,36]:C.ash,.8+n*.3+((i+j)%3==0?.12:0))});
 for(const s of[1,-1]){const X=x=>s>0?x:mirror(x),W=B(s>0?'wing_right':'wing_left','body',P(X(320),350,9));
  const spar=curve(path([[X(322),352,9],[X(258),300,13],[X(196),318,17],[X(130),404,19],[X(94),486,20]]),2);m.tube(W,spar,5,1.6,worn([150,138,126]),{over:.4});
  m.seg(W,P(X(196),318,17),P(X(176),262,19),2.4,1.6,worn([150,138,126]));
  const F=(x,y,z,l,a,w=8)=>m.card(W,P(X(x),y+l*.45,z),w,U(l),feather,{px:2,ex:[Math.cos(a*s),Math.sin(a*s),0],ey:[-Math.sin(a*s),Math.cos(a*s),0]});
  F(246,318,13.6,150,-.12);F(214,314,15,220,-.3,9);F(190,336,16.6,190,-.16);F(162,366,17.6,250,-.34,9);F(140,398,18.4,170,-.2);F(118,436,19.4,220,-.42,8);F(98,484,20,140,-.3,6);F(182,268,19.4,90,.7,5)}

 // ---- small strong things: black clasps, a wheel, a red spiral, a little red man, rings of blue about his shin
 const clasp=B('clasps','body',P(370,790,-16));
 for(const[pts]of[[[[78,672],[62,706],[84,734],[128,748],[146,776]]],[[[176,796],[218,800],[238,830],[282,838]]],[[[282,842],[312,852],[318,884],[352,896]]],[[[520,904],[540,876],[576,872],[610,884]]],[[[640,900],[668,880],[716,882],[738,866]]],[[[470,858],[502,846],[514,822],[548,816]]]])
  {const c=curve(path(pts,-22),2);m.tube(clasp,c,3,1,iron,{over:.5,px:2});const e=c[0];m.box(clasp,e,[4,4.4,4],iron,{px:2,ex:[1,.5,0],ey:[-.5,1,0]})}
 const wh=B('wheel','shin_left',P(690,812,-22));
 const spokes=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y),a=Math.atan2(y,x);if(r>1||r<.8&&r>.18&&Math.abs(Math.sin(a*4))*r>.09)return null;return r<.18?tone(C.gold,.9+n*.2):tone(C.wood,(r>.9?.8:1.05)+n*.2)});
 for(const z of[-23.8,-22.2])m.card(wh,P(690,812,z),15,15,spokes,{px:3});
 const red=B('spiral','root',P(40,856,-24));const stripes=paint((u,v,{n})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y);if(r>.98)return null;return tone(Math.sin(r*13-Math.atan2(y,x))>0?[146,34,34]:[208,198,184],.9+n*.2)});
 m.box(red,P(40,856,-24),[9,9,5],worn([140,40,36]),{ex:[1,.4,0]});m.card(red,P(40,856,-26.8),12,12,stripes,{px:3});
 const imp=B('imp','shin_right',P(40,650,-26)),ir=worn([156,36,32]);box(imp,42,636,-26,3,3,3,ir,{px:2});
 for(const[a,b]of[[[44,646],[38,668]],[[44,648],[62,640]],[[44,648],[26,656]],[[38,668],[58,676]],[[38,668],[28,690]]])m.seg(imp,P(...a,-26),P(...b,-26),1.6,1.6,ir,{px:2,over:.5});
 const rg=B('blue_rings','shin_left',LEG.left[1]);for(let i=0;i<3;i++){const c=mix3(LEG.left[1],LEG.left[2],.2+i*.08),w=6.6-i*.6;for(let k=0;k<8;k++){const a=k/8*Math.PI*2;m.box(rg,add(c,[Math.cos(a)*w,Math.cos(a)*1.4,Math.sin(a)*w]),[w*.86,1.5,1],worn(i%2?[70,112,136]:[150,62,46]),{px:2,ex:[-Math.sin(a),0,Math.cos(a)]})}}
 for(const[x,y,z,r,main]of[[206,916,-31,6,[82,120,132]],[428,1024,-33,6,[132,52,60]],[552,1004,-30,5,[176,120,110]],[266,1040,-30,5,[104,112,66]]]){const b=B('trinket_'+x,'root',P(x,y,z));m.box(b,P(x,y,z),[r*.75,r*.75,r*.75],worn(main,{grain:.4}),{px:2,ex:[1,.6,.3],ey:[-.6,1,0]});
  m.card(b,P(x,y,z-r*.45),r,r,paint((u,v,{n})=>{const X=u*2-1,Y=v*2-1,d=Math.hypot(X,Y),a=Math.atan2(Y,X);return d>.55+.45*Math.abs(Math.cos(a*5))**6?null:tone(main,d<.3?.55:1.2)}),{px:3})}

 // ---- clouds that carry him
 let ci=0;const puff=(x,y,z,w)=>{const b=B('cloud_'+ci,'root',P(x,y,z)),r=k=>hash(ci,k,77)-.5;
  box(b,x,y,z,U(w*.9),U(w*.38),U(w*.7),cloud,{ex:[1,0,r(12)*.5]});box(b,x+r(1)*20,y-w*.12,z+r(2)*5,U(w*.62),U(w*.46),U(w*.56),cloud,{ex:[1,r(3)*.5,r(7)]});box(b,x+r(4)*40,y+w*.06,z+r(5)*9,U(w*.7),U(w*.28),U(w*.82),cloud,{ex:[1,r(6)*.4,r(9)]});ci++};
 // rows from front to back, each over the gaps of the one before
 for(const[z,y,w,xs]of[[-30,1028,110,[110,250,400,545]],[-16,1022,140,[40,180,330,480,620,715]],[0,1010,140,[75,190,560,685]],[15,990,140,[55,180,590,710]],[27,975,120,[140,290,450,585]]])for(const x of xs)puff(x,y+hash(x,z,3)*22-11,z,w);
 puff(104,958,6,110);puff(652,954,6,110);

// ---- under his seat, which a player below looks up into: a wheel of worked gold with his sign, roots of the
 // green growth, and things on strings
 const under=B('under','lap',P(370,830,0));
 const ringUnder=paint((u,v,{n,i,j})=>{const x=u*2-1,y=v*2-1,r=Math.hypot(x,y),a=Math.atan2(y,x);if(r>1)return null;if(r>.86)return tone(Math.sin(a*24)>.2?[206,170,90]:C.goldDark,.9+n*.2);
   if(r>.6)return Math.abs(Math.sin(a*6))<.09?tone(C.gold,.9+n*.2):Math.abs(r-.72)<.03?C.goldDark:null;
   if(sign(x*30,y*30))return[...tone([222,190,104],.9+n*.2),.5];return r>.54?C.goldDark:tone([70,16,26],.85+n*.3)});
 m.card(under,P(370,836,-1),U(250),U(180),ringUnder,{px:1,ex:[1,0,0],ey:[0,0,-1]});
 const root=paint((u,v,{n,i,j})=>tone(hash(i,0,61)>.72?C.vein:n>.6?[104,128,92]:[66,88,62],.85+n*.3));
 for(let i=0;i<11;i++){const a=i/11*Math.PI*2+.3,r=60+hash(i,1,62)*70,x=370+Math.cos(a)*r,z=Math.sin(a)*8-2,len_=60+hash(i,2,62)*90,y=806+hash(i,3,62)*20;
  const d=B('dangle_'+i,under,P(x,y,z));m.tube(d,curve(path([[x,y,z],[x+Math.cos(a)*14,y+len_*.45,z-1.5],[x+Math.cos(a)*4+10*(hash(i,4,62)-.5),y+len_*.75,z+1],[x+Math.cos(a)*16,y+len_,z]]),2),2.6,.7,root,{px:2,over:.6});
  const end=[x+Math.cos(a)*16,y+len_+8,z];
  if(i%4==0){box(d,end[0],end[1]+6,end[2],5,5.4,4.6,paint((u,v,{n,f})=>{if(f=='north'||f=='south'){const q=Math.abs(u-.5);if(Math.hypot(q-.22,(v-.5)*1.05)<.15)return[26,18,22];if(v>.72&&q<.08)return[40,28,30]}return tone([206,198,180],.93+n*.12)}),{px:3})}
  else if(i%4==1){box(d,end[0],end[1]+4,end[2],4,4.6,4,gold,{px:2,ex:[1,.2,0]});box(d,end[0],end[1]+22,end[2],2,2,2,worn([96,22,38]),{px:2})}
  else if(i%4==2){const own=B('star_under_'+((i-2)/4+1),d,P(end[0],end[1],end[2]));for(const ex of[[1,0,0],[0,0,1]])m.card(own,P(end[0],end[1]+4,end[2]),6,6,paint((u,v,{n})=>{const X=u*2-1,Y=v*2-1,A=Math.atan2(X,-Y),R=Math.hypot(X,Y),k=Math.abs(((A/(Math.PI*2)*5)%1+1)%1-.5)*2;return R<.4+.6*k**1.6?tone([212,176,88],.85+n*.3):null}),{px:3,ex})}
  else box(d,end[0],end[1],end[2],3.6,3.6,3.6,paint((u,v,{n})=>tone([150,42,60],.8+n*.4)),{px:2,ex:[1,1,0],ey:[-1,1,0]})}

 // ---- the cross of wood and its strings, which only show while he possesses someone
 const W0=P(692,304,10),cross_=B('extra_cross','hand_left_1',add(W0,[0,10,-4])),strings=B('strings',cross_,add(W0,[0,10,-4]));
 const wood=paint((u,v,{n,i,j})=>tone(j%5==0?[84,58,38]:C.wood,.85+n*.3)),at_=(x,y,z)=>add(W0,[x,10+y,-4+z]);
 m.box(cross_,at_(0,0,0),[26,2.4,2.4],wood,{px:2});m.box(cross_,at_(0,-.6,0),[2.4,2.4,18],wood,{px:2});m.box(cross_,at_(0,1,0),[4,4,4],gold,{px:2,ex:[1,1,0],ey:[-1,1,0]});
 const thread_=paint((u,v,{n,i,j})=>[...tone(j%7==0?[206,255,232]:[111,224,176],.9+n*.2),1]);
 for(const[x,z,l]of[[-12.4,0,96],[-6,0,74],[6,0,82],[12.4,0,104],[0,-8.4,90],[0,8.4,66]]){const top=at_(x,-1,z),mid=add(top,[x*.25,-l*.55,z*.25-5]),end=add(top,[x*.5,-l,z*.5-14]);
  m.seg(strings,top,mid,.7,.7,thread_,{px:2,over:.2});m.seg(strings,mid,end,.7,.7,thread_,{px:2,over:.2});m.box(strings,end,[2,2,2],thread_,{px:2,ex:[1,1,0],ey:[-1,1,0]})}

 // ---- pale horses that run out of the cloud
 const horse=(name,x,y,z,size,{turn=0,rear=.5,dir=1}={})=>{const b=B(name,'root',P(x,y,z)),c=P(x,y,z),ct=Math.cos(turn),st=Math.sin(turn),S=size;
  // its own measure: f ahead, u up, s aside
  const at=(f,u,s=0)=>add(c,[S*(dir*f*ct-s*st*dir),S*u,S*(-f*st-s*ct)]),sd=[-st*dir,0,-ct];
  const part=(a,b2,w,d,mat=horseP)=>m.seg(b,a,b2,w*S,d*S,mat,{side:sd,over:1*S,px:S<.9?2:1});
  part(at(-6,-1-rear),at(5,1+rear),7,7.6);part(at(-8,-1.6-rear),at(-3,-.4-rear),7.6,7.4);
  part(at(4,1+rear),at(7,8),4,5.6);part(at(6.6,7),at(9.4,12.4),3.2,4);part(at(9,13),at(13.6,9.4),3.6,4);part(at(13,9.8),at(16.2,6.6),2.4,2.6);
  for(const s of[-1.3,1.3]){if(s<0)part(at(9.4,13.6,s),at(8.6,17,s*1.3),.9,1.6);m.box(b,at(11.6,11.8,s*1.6),[1.6*S,1.6*S,.6*S],horseEye,{px:3,ex:sd})}
  m.box(b,at(16.6,6),[2.6*S,1.6*S,2.2*S],paint((u,v)=>v>.62?[120,34,40]:Math.abs(u-.5)>.22&&v<.4?[44,28,30]:[158,128,122]),{px:3,ex:sd});
  // a thin red ribbon from its mouth, streaming back
  m.card(b,at(8,5.2,-2.2),13*S,3*S,paint((u,v,{n})=>Math.abs(v-.5-Math.sin(u*9)*.28)>.14?null:tone([164,36,44],.9+n*.3)),{px:2,ex:unit(sub(at(16,6.4),at(2,4))),ey:[0,1,0]});
  m.card(b,at(4.4,9.4,0),14*S,5.6*S,mane,{px:2,ex:unit(sub(at(9,15),at(2,3))),ey:unit(sub(at(1,11),at(7,7)))});
  for(const[s,r]of[[-2.4,0],[2.4,1]]){const k1=at(7.6+r,-1.4+rear*3-r*1.6,s),k2=at(12-r*2.4,1.4+rear*2-r*4,s);part(at(4,rear,s),k1,2,2.4);part(k1,at(9.4-r*2,-6+rear*3,s),1.5,1.7,legP)
   ;part(at(-6,-2-rear,s),at(-8.6+r*3,-7,s),2.2,2.8);part(at(-8.6+r*3,-7,s),at(-12+r*5,-11,s),1.5,1.7,legP)}
  m.card(b,at(-12,-1.5,0),9*S,9*S,mane,{px:2,ex:unit(sub(at(-4,1),at(-10,-3))),ey:unit(sub(at(-9,2),at(-6,-3)))})};
 horse('horse_1',122,872,-30,1.2,{turn:.5,rear:3.4});
 horse('horse_2',262,944,-36,1.08,{turn:.75,rear:1.6});
 horse('horse_3',398,916,-28,1,{turn:.4,rear:3});
 horse('horse_4',508,986,-36,1.02,{turn:.7,rear:.8});
 horse('horse_5',632,930,-22,.98,{turn:.1,rear:2,dir:-1});
 look?.(m,P);
 bow(m,'head',[0,-1,-12],-28);
 // tells the renderer to draw his light as painted, on every side
 B('even_glow','root',[0,0,0]);
 if(!look)m.pack();return m}

/** Moves a bone with all on it, and turns it about its pivot. */
function bow(m,name,by,turn){const all=new Set([name]);for(let grew=true;grew;){grew=false;for(const b of m.bones)if(all.has(b.parent)&&!all.has(b.name)){all.add(b.name);grew=true}}
 const to=v=>v.map((x,i)=>+(x+by[i]).toFixed(3));for(const b of m.bones)if(all.has(b.name)){b.pivot=to(b.pivot);for(const c of b.cubes){c.from=to(c.from);c.pivot=to(c.pivot)}}
 m.bones.find(b=>b.name==name).rotation=[turn,0,0]}

/** What the game loads: the geometry, the animations, the texture and its glowing pixels. */
export function write(m){
 const dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;m.anims=animate(m);
 const geo=m.geo(),g=geo['minecraft:geometry'][0];Object.assign(g.description,{visible_bounds_width:24,visible_bounds_height:22,visible_bounds_offset:[0,10,0]});
 // a flat card is drawn from both sides by its front face alone, so that two faces never flicker in one place
 for(const b of g.bones)for(const c of b.cubes)if(c.size[2]==0)delete c.uv.south;
 for(const[d,f,v]of[['geo','bula.geo.json',JSON.stringify(geo)+'\n'],['animations','bula.animation.json',JSON.stringify(m.gecko())+'\n'],['textures','bula.png',png(m.tw,m.th,m.tex)],['textures','bula_glowmask.png',png(m.tw,m.th,m.glow)]]){
  fs.mkdirSync(dir+d+'/entity',{recursive:true});fs.writeFileSync(dir+d+'/entity/'+f,v)}
 // how long each clip is and when its blow falls, in ticks, for the attacks to go by
 const clips=Object.fromEntries(Object.entries(m.anims).map(([n,a])=>[n,{ticks:Math.round(a.length*20),...a.moment!=null&&{moment:Math.round(a.moment*20)}}]));
 fs.mkdirSync(dir+'clips',{recursive:true});fs.writeFileSync(dir+'clips/bula.json','{\n'+Object.entries(clips).map(([n,c])=>`  "${n}": ${JSON.stringify(c)}`).join(',\n')+'\n}\n')}

if(import.meta.url.endsWith(process.argv[1]?.split('/').pop())){const m=bula();write(m);
 fs.writeFileSync(new URL('../bula.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 const y=m.quads().flatMap(q=>q.p.map(p=>p));console.log('boxes',m.cubes().length,'bones',m.bones.length,'texture rows',m.used,'size',[0,1,2].map(i=>((Math.max(...y.map(p=>p[i]))-Math.min(...y.map(p=>p[i])))/8).toFixed(1)).join(' x '),'bottom',(Math.min(...y.map(p=>p[1]))/8).toFixed(2))}
