// The fever moth: concept model of a flying poison boss (issue 83). Model units, 16 to a block. It faces -Z.
// A tall moth woman, closed in chitin and fur, and her own grub body grown on as a tail that arches over her
// right shoulder and ends in a four-petal maw. `node fever_moth.mjs` writes the draft files;
// fever_moth_sheet.mjs draws the pictures.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{Cut,FACES,png,sh,mix,stone}from'./fever_moth_lib.mjs';
import{wave,R,P}from'./kit.mjs';

// ---- colors. SICK is bright and kept for the wing eyes, the palms and deep in the maw.
const INK=[20,13,23],PLUM=[50,30,54],BRUISE=[76,50,82],MAUVE=[118,94,116],SICK=[180,204,66],DULL=[104,104,66],OLIVE=[82,82,50],PALE=[196,186,154],
 FUR=[130,118,132],SKIN=[178,166,184],HOLE=null;
const hash=(x,y,s=0)=>{let n=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(s,69069)|0;n=Math.imul(n^n>>>13,1274126177);return((n^n>>>16)>>>0)/4294967296};

// ---- materials
/** Large smooth plates: a soft sheen across, one lit lip on top and a shadow under it. */
const chitin=base=>(f,w,h,r)=>(x,y)=>{let k=1.12-.24*(y/(h||1));const u=w>1?x/(w-1):.5;
 if(w>2){if(Math.abs(u-.32)<.18)k*=1.14;else if(x==0||x==w-1)k*=.82}if(h>3){if(y==0)k*=1.28;else if(y==h-1)k*=.6;else if(h>8&&y==(h>>1))k*=.74}
 if(f=='down')k*=.7;return[...sh(base,k*(.97+r()*.06)),0]};
/** Moth fur: short strands, pale tips. rag: the lower edge falls apart into single hairs. */
const fur=(base,{rag=1}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),len=[...Array(w)].map(()=>rag&&h>3?Math.floor(r()*r()*h*.7):0),col=[...Array(w)].map((_,i)=>i%2?.93:1.06);
 return(x,y)=>{if(f!='up'&&f!='down'&&y>=h-len[x])return HOLE;const s=hash(x,(y+x*2)/3,w*31+h);let k=col[x]*(.91+s*.18);if(f=='down')k*=.65;
  return[...sh(mix(base,PLUM,Math.min(.6,y/h*.7)),k),.07]}};
const pale=(base=PALE)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=mix(base,[120,96,80],g[y*w+x]*.18+y/h*.35);if(h>3&&y%4==3)c=sh(c,.82);if(x==0&&w>1)c=sh(c,1.08);if(x==w-1&&w>1)c=sh(c,.85);return[...c,0]}};
/** Paints by the place of each texel in the model, so that several boxes read as one surface. */
const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));
 if(c.rotation&&c.rotation[2]){const t=c.rotation[2]*Math.PI/180,x=p[0]-c.pivot[0],y=p[1]-c.pivot[1];p[0]=c.pivot[0]+x*Math.cos(t)-y*Math.sin(t);p[1]=c.pivot[1]+x*Math.sin(t)+y*Math.cos(t)}return fn(p[0],p[1],p[2],f,i,j)}};
const FLESH=[226,205,204],ASH=[164,140,126],DOWN=[228,221,208];
const skin=(k=1,glow=.14)=>(f,w,h,r)=>(x,y)=>{const e=w>3&&(x==0||x==w-1)?.9:1;return[...sh(FLESH,k*e*(.99+r()*.02)*(f=='down'?.72:1)),glow]};
/** Her face, four texels to the unit, 32 wide, from y 76.25 down to the chin at 64.5. A long narrow oval: high cheekbones,
 *  hollow cheeks, a straight slim nose, a narrow jaw to a small chin. Heavy lids half shut over dark irises with a
 *  yellow-green rim, a thin streak of fever under each cheekbone, one corner of the mouth drawn up, moth down at the
 *  temples. Painted by position, so that the boxes that build her read as one surface. */
const jawHalf=Y=>Y>69.25?4:Math.max(.9,1+3*(Y-64.5)/4.75);
const face=world((X,Y,Z,f)=>{const col=Math.max(0,Math.min(31,Math.floor((4-X)*4))),row=Math.floor((76.25-Y)*4),u=col<16?col:31-col,n=hash(col,row,5);
 let c=FLESH,g=.34;const to=(t,k)=>c=mix(c,t,k);
 if(u<2)c=sh(c,.87);else if(u<3)c=sh(c,.94);
 if(f=='north'||f=='up'){
  if(jawHalf(Y)-Math.abs(X)<.5&&row>28)c=sh(c,.9);                                  // the jaw line
  // light on the cheekbone, a streak of fever under it, the hollow below
  const bone=row-(26+(u-3)*.8);
  if(u>=3&&u<=8&&bone>=-2&&bone<0)to([242,226,220],.5);
  if(u>=3&&u<=8&&bone>=0&&bone<1)to([188,100,118],.42);
  if(u>=2&&u<=9&&bone>=1&&bone<5.5)to([156,120,134],.4-Math.abs(bone-2.5)*.07);
  // thin high brows
  const brow=u>=4&&u<=13?(u<6?17:u<10?16:17):-9;if(row==brow)c=[132,100,96];
  // long eyes under heavy lids, the outer corner a little raised
  if(u>=5&&u<=12){const tip=u==5,lash=tip?19:20;
   if(row>=17&&row<lash)to([170,126,146],row==17?.3:.55);
   if(row==lash)c=[46,26,40];
   if(row>lash&&row<=22&&u>=6&&!(row==22&&u==12)){
    if(u<7||u>11)c=[196,180,190];else if(u==7||u==11)return[170,192,62,.7];else{c=[30,15,28];g=.1}}
   if(row==23&&u>=7&&u<=11){if(u==8||u==10)return[150,170,66,.5];c=u==9?[52,30,42]:[182,150,162]}
   if(row==24&&u>=7&&u<=11)to([152,106,126],.45)}
  if(u==4&&row==18)c=[84,54,70];
  if(u>=13&&row>=19&&row<=22)c=sh(c,.96);
  // the nose: straight and slim, lit down its bridge, shaded down one side
  if((col==15||col==16)&&row>=19&&row<=28)to([244,230,224],.5);
  if(col==17&&row>=21&&row<=29)c=sh(c,.83);if(col==14&&row>=24&&row<=29)c=sh(c,.93);
  if(row==31&&(col==14||col==17))c=[142,100,106];if(row==31&&(col==15||col==16))c=sh(c,.86);if(row==32&&col>=14&&col<=17)c=sh(c,.92);
  // the mouth: fine lips, one corner drawn up too far
  if(row==35&&col>=13&&col<=18&&col!=15&&col!=16)c=[150,78,96];if(row==35&&(col==15||col==16))to([150,78,96],.45);
  if(row==36&&col>=12&&col<=19)c=col==12||col==19?[140,90,104]:[92,38,60];
  if(row==35&&col==20)c=[118,62,82];if(row==34&&col==21)to([118,62,82],.65);
  if(row==37&&col>=13&&col<=18)c=col==15?[204,132,140]:[172,94,112];if(row==38&&col>=14&&col<=17)to([172,100,116],.7);
  if(row==40&&u>=13)c=sh(c,.89);if(row>=43&&row<=44&&u>=14)to([240,224,218],.4)}
 else{if(row>26)c=sh(c,.9);if((f=='east'||f=='west')&&Z>-2.25+Math.max(0,70-Y)*.6&&Y>68.5)c=hairCol(Math.floor(Z*4)+60,.9+hash(Math.floor(Z*4),row,2)*.1)}
 // moth down at the temples
 if(u<4&&row>9&&row<23&&n>.62+u*.09)to(DOWN,.4);
 if(f=='east'||f=='west')c=sh(c,.92);if(f=='down')c=sh(c,.66);return[...c,g]});

/** Hair on the head: fine strands from the parting down, ash fawn, paler where the down is mixed in. */
const hairCol=(x,k)=>{const t=hash(x,3,17);return sh(t>.86?[214,204,190]:t>.6?[180,157,140]:t>.25?ASH:[132,110,104],k)};
const scalp=(f,w,h,r)=>(x,y)=>[...hairCol(x+(f=='north'?0:f=='south'?11:f=='east'?23:f=='west'?31:41),(y<2?1.1:1)*(f=='down'?.65:1)*(.97+r()*.06)),.07];
/** A fall of loose hair, see-through between the tips. reach(u): how far down the strand at u (0..1) goes. */
const fall=(reach=()=>1,seed=0)=>(f,w,h,r)=>(x,y)=>{const c=f=='south'?w-1-x:x,u=w>1?c/(w-1):.5,end=reach(u)*(.72+hash(c,seed,9)*.28)*h,s=y/h;
 if(y>=end||y>end*.62&&(c+seed)%3==1&&hash(c,seed,4)<.75||y>end*.8&&(c+seed)%2)return HOLE;
 const t=Math.max(0,(y/end-.6)/.4);return[...mix(hairCol(c+seed*7,(1.06-s*.22)*(.97+r()*.06)),DOWN,t*.6),.07+t*.12]};
/** The parted fringe, 38 by 30 texels: two curtains swept from a parting at column 15 down past the temples. */
const fringe=(f,w,h,r)=>(x,y)=>{const left=x<15,d=left?15-x:x-15,far=left?15:w-16,t=d/far,edge=4+Math.pow(t,1.6)*(left?19:16)+[0,2,1,3,0,1][(x*5)%6];
 if(y>edge)return HOLE;if(y<3&&(x<2||x>w-3))return HOLE;const s=Math.floor((x+(left?1:-1)*y*.5)/2.6),k=(y<2?1.1:1)-Math.max(0,y-edge+3)*.07+r()*.03;return[...sh([ASH,[186,166,148],[150,126,114],[206,194,180],[170,148,134]][((s%5)+5)%5],k),.09]};
/** The gown: wing silk in long panels, a dark fold here, a pale vein thread there. */
const silk=(base,{vein=1,lit=.13}={})=>(f,w,h,r)=>(x,y)=>{const k=[1.1,1.02,.92,.8,.96,1.06][(x+(f=='south'?2:0))%6]*(1.06-.16*y/(h||1))*(.98+r()*.04)*(f=='down'?.6:f=='up'?1.1:1);
 if(vein&&w>5&&f!='up'&&f!='down'&&(x+Math.floor(y/5))%9==4)return[...sh([150,128,136],k),lit];return[...sh(base,k),lit]};
/** Soft chitin: the close bodice and the greaves, lit lips on rounded plates. */
const shell=base=>(f,w,h,r)=>(x,y)=>{const p=(y+Math.round(Math.abs(x-(w-1)/2)*.4))%6,u=w>1?x/(w-1):.5;let k=[1.28,1.08,1,.96,.9,.7][p]*(Math.abs(u-.35)<.2?1.08:x==0||x==w-1?.84:1);
 return[...sh(base,k*(.98+r()*.04)*(f=='down'?.65:1)),.13]};
/** A strip of torn gown: ragged to its end, narrower as it falls. */
const strip=(base,seed)=>(f,w,h,r)=>(x,y)=>{const t=y/h,mid=(w-1)/2+Math.sin(t*5+seed)*w*.08,half=w/2*(1-t*t*.75)+.2;
 if(Math.abs(x-mid)>half-(hash(x,y,seed)>.7&&t>.3?1:0)||y>h-2-Math.floor(hash(x,seed,3)*h*.16))return HOLE;
 let k=[1.1,.98,.86,.98,1.08][x%5]*(1.04-t*.3)*(.97+r()*.06);if(Math.abs(x-mid)>half-1.2)return[...sh([150,124,140],.95-t*.3),.14];return[...sh(base,k),.12*(1-t*.6)]};
const glow=(base,k=1)=>(f,w,h,r)=>(x,y)=>[...sh(base,.7+r()*.45),k];
/** Belly of the grub: rolled rings of dirty bone. */
const belly=(f,w,h,r)=>(x,y)=>{let c=sh([128,112,88],[1.16,1.02,.9,.66][y%4]*(.96+r()*.08));if(x==0||x==w-1)c=sh(c,.75);return[...c,0]};
/** Back and flanks of the grub: dull olive plates with a dark ridge and a dark lower band. */
const grub=(f,w,h,r)=>(x,y)=>{let k=1.14-.34*(y/(h||1));if(y==0)k*=1.2;let c=OLIVE;if(y>=h-2)c=PLUM;else if(f=='south'&&Math.abs(x-(w-1)/2)<1.6)c=PLUM;else if(x==0||x==w-1)k*=.72;
 else if(x%5==2&&y%5==2)c=INK;return[...sh(c,k*(.95+r()*.1)),0]};
/** Swollen wet flesh bulging out between the plates: dark, with a few long wet highlights. */
const swell=(f,w,h,r)=>{const col=[...Array(w)].map(()=>r());return(x,y)=>{let k=[.8,1.15,1,.7,.55][Math.min(4,y)];if(x%3==0)k*=.72;
 const wet=y==1&&col[x]>.62&&f!='down';return[...sh(wet?[188,150,160]:[96,42,62],wet?1:k*(.95+r()*.1)),wet?.12:0]}};
/** Stinging hairs: a see-through comb of bristles with pale, lit tips. */
const bristle=(f,w,h,r)=>{const top=[...Array(w)].map((_,i)=>i%2?h:Math.floor(r()*h*.55));return(x,y)=>{if(y<top[x])return HOLE;const t=y-top[x];return t<2?[...sh(DULL,1.25),0]:[...sh(y>h-3?PLUM:PALE,.5+hash(x,y)*.25),0]}};
/** A feathered antenna: a stem with combed barbs, the whole a see-through leaf. side: which edge the stem runs on. */
const feather=(flip)=>(f,w,h,r)=>(x,y)=>{const X=(f=='north'?flip<0:flip>0)?x:w-1-x,t=1-y/(h-1),stem=1+t*t*(w-4),d=X-stem,
 wide=Math.sin(Math.min(1,t*.92+.08)*Math.PI)*w*.55+1;if(Math.abs(d)<.9)return[...sh(PALE,.78+t*.22),0];
 if(Math.abs(d)>wide||(y+Math.round(Math.abs(d)*.7))%3==2)return HOLE;return[...sh(mix(PALE,[112,96,78],Math.abs(d)/wide),.9+hash(x,y)*.15),0]};
const tooth=(f,w,h,r)=>(x,y)=>[...mix([206,196,166],[108,80,66],h>1?y/(h-1)*.9+r()*.1:r()*.5),0];
/** Deep in the maw: the one bright thing of the tail. */
const throat=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);if(d<.36)return[...sh(SICK,1.12),1];if(d<.55)return[...sh(SICK,.55),.6];return[...sh([92,28,48],Math.floor(d*5)%2?1.2:.8),0]};
const flesh=(f,w,h,r)=>(x,y)=>{let k=(y%4==0?1.3:y%4==3?.66:1)*(.95+r()*.1);if(x==(w>>1))k*=.7;return[...sh([134,46,62],k),.07]};

// ---- wings: flat see-through sheets, painted from one shape in the wing's own plane
const inside=(pts,x,y)=>{let k=false;for(let i=0,j=pts.length-1;i<pts.length;j=i++){const[a,b]=pts[i],[c,d]=pts[j];if(b>y!=d>y&&x<(c-a)*(y-b)/(d-b)+a)k=!k}return k};
const near=(x,y,[a,b],[c,d])=>{const t=Math.max(0,Math.min(1,((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1)));return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
const WINGS={
 fore:{z:6.6,split:22,out:[[0,-3],[6,7],[15,16],[29,24],[45,31],[54,32],[50,26],[53,21],[46,18],[50,10],[41,9],[42,1],[33,2],[31,-7],[23,-4],[17,-10],[10,-6],[3,-8]],
  veins:[[[0,0],[27,20],[52,31]],[[0,0],[24,12],[48,19]],[[0,0],[22,5],[47,9]],[[0,0],[18,-1],[31,-6]],[[0,-1],[9,-5],[17,-9]]],spot:[32,13,10.5],holes:[[46,26,1.8],[22,-9,2.2],[43,8,1.4]]},
 hind:{z:7.6,split:15,out:[[0,3],[13,6],[26,3],[34,-6],[29,-9],[32,-16],[23,-19],[23,-27],[28,-35],[34,-46],[29,-47],[22,-40],[17,-30],[14,-21],[7,-22],[5,-14],[0,-10]],
  veins:[[[0,0],[18,1],[32,-6]],[[0,0],[17,-7],[29,-15]],[[0,-2],[15,-22],[24,-37],[32,-46]],[[0,-3],[6,-13],[9,-20]]],spot:[19,-10,8.4],holes:[[27,-33,2],[9,-17,1.6]]},
 veil:{z:5.4,split:9,out:[[0,2],[9,0],[17,-7],[13,-9],[19,-18],[13,-16],[15,-27],[8,-18],[5,-21],[0,-8]],veins:[[[0,0],[10,-7],[17,-17]],[[0,0],[9,-13],[14,-25]]]}};
/** Color of one wing texel at (u outward, v up), or a hole. seed: the fraying differs from wing to wing. */
function scaleDust(W,u,v,seed){
 if(!inside(W.out,u,v))return HOLE;
 let edge=1e9;for(let i=1;i<W.out.length;i++)edge=Math.min(edge,near(u,v,W.out[i-1],W.out[i]));
 const n=hash(u*3,v*3,seed),torn=hash(u*3,v*3,seed+1),soft=hash(Math.floor(u/6),Math.floor(v/6),seed+7);
 for(const[a,b,q]of W.holes||[])if(Math.hypot(u-a,v-b)<q+n*.8-.4)return HOLE;
 if(u>9&&(edge<1&&torn>.4||edge<2&&torn>.9))return HOLE;
 let vein=1e9;for(const line of W.veins)for(let i=1;i<line.length;i++)vein=Math.min(vein,near(u,v,line[i-1],line[i]));
 if(W.spot){const[cx,cy,rad]=W.spot,q=Math.hypot(u-cx,(v-cy)*1.08)/rad;
  if(q<1.3){if(q<.32)return Math.hypot(u-cx+1.5,v-cy-1.8)<1.3?[236,244,200,.8]:[...INK,0];
   if(q<.6)return[...sh(SICK,.94+n*.1),.6];if(q<.82)return[...INK,0];if(q<1.02)return[...sh(PALE,.95+n*.08),.1];return[...sh(PLUM,.8),0]}}
 let k=.95+n*.1;
 if(edge<1.7)return[...sh(PALE,.62*k),0];
 const rr=Math.hypot(u,v*1.2)+(soft-.5)*2.5;
 let c=rr<11?PLUM:rr<27?MAUVE:rr<31?PLUM:rr<43?[100,90,86]:BRUISE;
 if(edge<5)c=PLUM;
 if(vein<.7&&u>3)c=sh(c,.68);else if(vein<1.6)k*=1.08;
 return[...sh(c,k),0]}
const wingMat=(W,s,sx,sy,seed)=>(f,w,h,r,c)=>(x,y)=>{const X=f=='north'?c.from[0]+w-1-x+.5:c.from[0]+x+.5,Y=c.from[1]+h-1-y+.5;return scaleDust(W,s*(X-sx),Y-sy,seed)};

// ---- building
const rad=Math.PI/180;
// The tail is posed by the path it should take: joints in model units, then the way the second head points.
const PATHS={
 rest:[[0,35,4],[2,31,16],[6,37,28],[11,50,33],[16,65,33],[21,80,29],[24,92,19],[25,98,5],[-.12,-.3,-.95]],
 look:[[0,35,4],[2,31,16],[6,37,28],[11,50,33],[16,65,33],[21,80,29],[26,92,19],[27,98,5],[.48,-.24,-.85]],
 coil:[[0,35,4],[4,30,15],[10,33,27],[15,44,35],[19,57,38],[23,72,35],[26,85,27],[26,92,14],[-.1,-.15,-.98]],
 bite:[[0,35,4],[5,32,16],[15,35,22],[24,43,16],[28,48,4],[27,47,-10],[23,42,-22],[18,36,-32],[-.35,-.35,-.87]],
 // drawn in behind her back while the wings are shut
 keep:[[0,35,4],[3,27,13],[11,29,19],[14,40,23],[7,50,24],[-5,50,23],[-11,40,21],[-4,33,19],[1,.3,0]]};
const sub=(a,b)=>a.map((v,i)=>v-b[i]),dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),unit=a=>{const l=Math.hypot(...a);return a.map(v=>v/l)},cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
/** Local rotations (ZYX, degrees) of the seven segments and the head. The back of the grub stays outward. */
function pose(path){const pts=path.slice(0,8),dirs=[...pts.slice(1).map((p,i)=>sub(p,pts[i])),path[8]];
 let back=[0,-1,0],P=[[1,0,0],[0,1,0],[0,0,1]];const rot=[],len=dirs.map(d=>Math.hypot(...d));
 for(const d of dirs){const y=unit(d);back=unit(sub(back,y.map(v=>v*dot(back,y))));const W=[cross(y,back),y,back];
  // W and P hold the columns of a rotation; local = parent transposed times world
  const M=(i,j)=>dot(P[i],W[j]),ry=Math.asin(Math.max(-1,Math.min(1,-M(2,0)))),rx=Math.atan2(M(2,1),M(2,2)),rz=Math.atan2(M(1,0),M(0,0));
  rot.push([rx/rad,ry/rad,rz/rad]);P=W}
 return{rot,len}}
/** Keyframe offsets from the resting tail to another path, per bone. */
const tailTo=name=>{const a=pose(PATHS.rest).rot,b=pose(PATHS[name]).rot;return a.map((r,i)=>r.map((v,k)=>+(((b[i][k]-v)%360+540)%360-180).toFixed(2)))};
const TAIL=['tail1','tail2','tail3','tail4','tail5','tail6','tail7','tail_head'];

const axis=(k,a)=>{const c=Math.cos(a*rad),s=Math.sin(a*rad);return k=='y'?[[c,0,-s],[0,1,0],[s,0,c]]:[[c,s,0],[-s,c,0],[0,0,1]]},  // columns
 times=(P,W)=>W.map(w=>[0,1,2].map(i=>P[0][i]*w[0]+P[1][i]*w[1]+P[2][i]*w[2])),back=P=>[0,1,2].map(i=>P.map(c=>c[i]));
const euler=W=>[Math.atan2(W[1][2],W[2][2])/rad,Math.asin(Math.max(-1,Math.min(1,-W[0][2])))/rad,Math.atan2(W[0][1],W[0][0])/rad];
/** A bar from a to b. */
function strut(m,bone,a,b,th,mat,name=bone){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.max(1,Math.round(l)),t=Math.max(1,Math.round(th));
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{name,rot:[Math.asin(d[2]/l)/rad,0,Math.atan2(-d[0],d[1])/rad]})}
/** A thorn: two bars, thick then thin, bending on the way. */
function thorn(m,bone,a,mid,tip,mat=pale(),th=2){strut(m,bone,a,mid,th,mat);strut(m,bone,mid,tip,1,mat)}

export function fever(){const m=new Cut('fever_moth',1024,512,83);
 const B=(n,p,pivot,rot)=>{m.bone(n,p,pivot,rot);return n},C=(b,from,size,mat,o)=>m.cube(b,from,size,mat,o);
 const limbm=chitin([44,28,48]),plate=chitin([58,36,62]),edge=chitin([78,54,80]);
 const gown=silk([142,108,134]),gown2=silk([112,80,110]),bodice=shell([124,88,114]),under=silk([82,56,86],{vein:0});
 /** A box centred on x and z, two texels to the unit. */
 const box=(b,x,y,z,s,mat,o={})=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,{px:2,...o});
 B('root',null,[0,0,0]);B('body','root',[0,36,0]);
 // hips, waist, ribs, shoulders: one closed, tailored line
 box('body',0,35,0,[10,5,6],gown);box('body',0,39,0,[9,4,5.5],gown);box('body',0,41.5,0,[8,2,5.5],shell([96,70,88]),{name:'sash'});
 B('waist','body',[0,42,0]);box('waist',0,42.5,0,[7,6,4.5],bodice);box('waist',0,46.5,0,[8,3,5],bodice);
 B('chest','waist',[0,49,0]);box('chest',0,49,0,[9,4,5.5],bodice);box('chest',0,52.5,0,[10,4,6],bodice);box('chest',0,56.5,0,[11,2.5,5],gown2);box('chest',0,59,0,[7,1,4],gown2);
 for(const s of[-1,1])C('chest',[s*4.5-2.5,57.5,-2],[5,2,4],gown2,{px:2,rot:[0,0,-s*17],pivot:[s*4.5,58.5,0],name:'slope'});
 C('chest',[-.5,44,-3.5],[1,15,.5],shell([170,148,140]),{px:2,name:'keel'});
 // the moth fur, a low stole on the shoulders and a band about the throat
 const tuft=(x,y,z,w,h,rx,rz,ry=0,bone='chest',name='collar',base=FUR)=>C(bone,[x-w/2,y-h,z-.5],[w,h,1],fur(base),{rot:[rx,ry,rz],pivot:[x,y,z],name,px:2});
 for(let i=0;i<12;i++){const a=(i+.5)/12*2*Math.PI,x=Math.sin(a),z=Math.cos(a),front=z<-.7;tuft(x*5.2,60.5,z*3.2,4,front?3:5,-z*42,x*42,a/rad,'chest','collar',mix(FUR,DOWN,.25))}
 box('chest',0,59.5,0,[4.5,1.5,4],fur(mix(FUR,DOWN,.5),{rag:0}),{name:'choker'});
 B('neck','chest',[0,60,0]);box('neck',0,59,0,[3,7,3],skin(.8,.16),{name:'throat'});
 // ---- head, tilted: forehead, eyes, cheeks, mouth and chin are boxes of their own, so that she has a profile
 B('head','neck',[0,65,0],[2,-7,9]);
 // one box for brow, eyes and cheekbones; below them one straight line on each side down to a small chin
 const skull=(x,y,w,h,z,d,o={})=>C('head',[x-w/2,y,z],[w,h,d],face,{px:4,name:'face',...o});
 skull(0,69.25,8,7,-4,5);skull(0,66,4,3.25,-3.99,3.5);skull(0,64.5,2,1.75,-3.98,2.5);
 for(const s of[-1,1]){const x=s*1.444,y=67.543;skull(x,y-2.875,2.5,5.75,-3.97+(s<0?.005:0),3.5,{rot:[0,0,-s*32.3],pivot:[x,y,-2.7]})}
 C('head',[-.375,68.75,-4.3],[.75,2.75,.5],face,{px:4,name:'nose',rot:[-9,0,0],pivot:[0,71.5,-4]});
 // hair: the skull's covering, the parted fringe, locks beside the cheeks, a long fall behind
 box('head',0,66.5,2.25,[9.5,10,4],scalp,{name:'hair'});box('head',0,73.5,.5,[10,3.5,7.5],scalp,{name:'hair'});box('head',0,77,.5,[8,1,6],scalp,{name:'hair'});box('head',0,78,.5,[5,.5,4.5],scalp,{name:'hair'});
 C('head',[-4.75,70,-4.75],[9.5,7.5,0],fringe,{px:4,name:'fringe'});
 for(const s of[-1,1]){
  C('head',[s*4.7,66,.25],[0,11,3.5],fall(u=>.75+u*.25,s+3),{px:2,name:'side',rot:[0,0,s*3],pivot:[s*4.9,77,0]});
  C('head',[s*5.3-1.25,56,-.5],[2.5,19,0],fall(()=>1,s+5),{px:2,name:'lock',rot:[-9,0,s*4],pivot:[s*4.6,75,-.5]});
  C('head',[s*5.4-2,51,.5],[4,25,0],fall(()=>1,s+8),{px:2,name:'lock',rot:[0,s*30,s*9],pivot:[s*4.5,75,1]});
  tuft(s*4.6,75.5,-.5,2,3,8,s*35,0,'head','temple_down',DOWN)}
 B('mane','head',[0,73,3]);
 C('mane',[-6,42,4.6],[12,33,0],fall(u=>.82+Math.sin(u*3.14)*.18,1),{px:2,rot:[7,0,0],pivot:[0,74,4]});
 for(const s of[-1,1]){C('mane',[s*4.5-4,45,3.6],[8,30,0],fall(()=>.95,s+12),{px:2,rot:[5,s*26,s*7],pivot:[s*4,74,3.5]});
  C('mane',[s*5-2.5,52,2],[5,23,0],fall(()=>1,s+15),{px:2,rot:[2,s*55,s*11],pivot:[s*4.5,74,2]})}
 // the proboscis, coiled away behind her lips until she breathes
 B('tongue_fine','head',[0,66.75,-1]);{const pt=[[0,67,-1],[0,67,-2.5],[0,68.5,-2.5],[0,68.5,-1],[0,67.8,-1]];for(let i=1;i<pt.length;i++)strut(m,'tongue_fine',pt[i-1],pt[i],1,limbm)}
 // a low crown of pale coral, and the antennae
 B('crown_fine','head',[0,77,0]);
 for(const s of[-1,1]){thorn(m,'crown_fine',[s*1.5,77,-2],[s*2.5,81,-3],[s*2,84,-2]);thorn(m,'crown_fine',[s*4,76,0],[s*6.5,79,0],[s*7,83,1],pale(),1)}
 for(const s of[-1,1]){const n=B(s<0?'antenna_right':'antenna_left','head',[s*3,77,0],[-10,0,-s*40]);
  C(n,[s<0?s*3-11:s*3-1,77,0],[12,20,0],feather(s),{name:'antenna'})}
 // ---- arms: sleeves of silk to the elbow, bare forearms, five fingers. One hand lifted as if to show what is on it,
 // the other let fall away from her side.
 const ARM={1:{a:[6,0,19],f:[24,0,-4],h:[8,-30,6]},[-1]:{a:[16,0,-12],f:[128,0,-40],h:[14,52,0]}};
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*6.75,P=ARM[s];
  const a=B('arm_'+side,'chest',[x,57.5,0],P.a);box(a,x,55,0,[3.5,3.5,3.5],gown,{name:'shoulder'});box(a,x,45.5,0,[2.5,10,2.5],gown);
  const f=B('forearm_'+side,a,[x,46,0],P.f);box(f,x,42,0,[2.5,4.5,2.5],gown2,{name:'cuff'});box(f,x,36,0,[2,6.5,2],skin(.99,.2),{name:'forearm'});box(f,x,34.5,0,[1.5,2,1.5],skin(.96,.2),{name:'wrist'});
  C(f,[x-3.5+s,28,1.5],[7,17,0],strip([150,116,142],s+2),{px:2,name:'sleeve_silk',rot:[-8,s*20,0],pivot:[x,45,1.5]});
  const h=B('hand_'+side,f,[x,34.75,0],P.h);box(h,x,32,0,[2.5,3,1],skin(1,.24),{name:'palm'});
  C(h,[x-.5,32.5,-.75],[1,1.5,.5],glow(SICK,.9),{px:2,name:'dust'});
  // four fingers, each a little more curled than the last, and the thumb on the side of her body's middle... away
  [[-.95,2.75,8],[-.3,3.25,13],[.35,3,19],[1,2.25,26]].forEach(([dx,l,c],i)=>C(h,[x+s*dx-.25,32.25-l,-.25],[.5,l,.5],skin(i%2?.95:1.02,.24),{px:4,name:'finger',rot:[c,0,s*dx*3],pivot:[x+s*dx,32.25,0]}));
  C(h,[x-s*1.6-.25,31.75,-.5],[.5,2.5,.75],skin(.97,.24),{px:4,name:'thumb',rot:[14,0,-s*30],pivot:[x-s*1.3,34,0]})}
 // ---- legs under the close gown: clearly a woman's to the knee, one bent; from the knee down they thin into shell
 // and end in long pale points
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*2.4,bent=s<0;
  const t=B('leg_'+side,'body',[x,37,0],[bent?30:7,0,bent?-2:1]);box(t,x,27,0,[5,11,5],gown);box(t,x,19,0,[4,9,4],gown);
  const k=B('shin_'+side,t,[x,20,0],[bent?-52:-9,0,0]);box(k,x,11,0,[3,10,3],under);box(k,x,3,0,[2.5,9,2.5],shell([84,58,86]),{name:'greave'});
  C(k,[x-2,8,-1.75],[4,13,0],strip([136,100,130],s+6),{px:2,name:'knee_silk',rot:[-4,0,0],pivot:[x,21,-1.75]});
  thorn(m,k,[x,19,-1.5],[x,22,-4],[x,27,-4.5],pale(),1);
  const ft=B('foot_'+side,k,[x,3,0],[bent?12:6,0,0]);box(ft,x,-2,0,[2,6,2],shell([110,88,96]),{name:'point'});thorn(m,ft,[x,-1.5,0],[x,-7,-.5],[x,-13,0],pale(),1);
  thorn(m,ft,[x+s*.6,1,.5],[x+s*1.6,-3,1.5],[x+s*1.2,-7,2],pale(),1)}
 // the gown below: long torn strips of wing silk from hips and thighs
 const tail3=(bone,x,y,z,w,h,rx,ry,rz,col,seed)=>C(bone,[x-w/2,y-h,z],[w,h,0],strip(col,seed),{px:2,name:'train',rot:[rx,ry,rz],pivot:[x,y,z]});
 B('shroud_front','body',[0,38,-3]);tail3('shroud_front',-.5,40,-3.4,4,24,9,0,1,[156,120,146],1);
 B('shroud_front2','shroud_front',[0,30,-3]);tail3('shroud_front2',1.5,34,-3.8,3,27,3,0,-5,[128,94,124],2);
 B('shroud_back','body',[0,38,3]);tail3('shroud_back',0,41,3.2,11,44,-13,0,0,[96,66,100],3);tail3('shroud_back',-3,39,3.6,7,37,-20,0,6,[132,98,128],4);tail3('shroud_back',3,39,3.6,7,40,-17,0,-6,[114,82,112],5);
 for(const s of[-1,1]){const n=B('shroud_'+(s<0?'right':'left'),'body',[s*5,39,0]);
  tail3(n,s*5,40,-1,6,32,0,s*62,-s*9,[132,98,128],6+s);tail3(n,s*4.5,39,2,7,42,-9,-s*56,-s*7,[102,72,104],9+s);tail3(n,s*3.4,38,-3,3,19,7,s*30,-s*11,[164,128,150],12+s)}
 // wings, three pairs
 const ROOT={fore:[3,54],hind:[3,48],veil:[3,42]},TILT={fore:4,hind:-4,veil:-6};
 let seed=1;for(const[kind,W]of Object.entries(WINGS))for(const s of[-1,1]){const side=s<0?'right':'left',sx=s*ROOT[kind][0],sy=ROOT[kind][1],
   u0=0,u1=Math.max(...W.out.map(p=>p[0])),v0=Math.min(...W.out.map(p=>p[1])),v1=Math.max(...W.out.map(p=>p[1])),mat=wingMat(W,s,sx,sy,seed+=11);
  const inner=B(`wing_${kind}_${side}`,kind=='veil'?'body':'chest',[sx,sy,W.z],[0,-s*(kind=='veil'?22:10),s*TILT[kind]]),outer=B(`wing_${kind}_tip_${side}`,inner,[sx+s*W.split,sy,W.z],[0,-s*8,0]);
  const sheet=(bone,a,b)=>C(bone,[s>0?sx+a:sx-b,sy+v0,W.z],[b-a,v1-v0,0],mat,{name:'wing'});sheet(inner,u0,W.split);sheet(outer,W.split,u1);
  if(kind!='veil'){// chitin spars along the upper edge
   const pts=(kind=='fore'?[[0,-1],[7,7],[15,15],[22,19],[30,24],[44,30],[53,31.5]]:[[0,2],[13,5],[25,2.5],[33,-5]]).map(([u,v])=>[sx+s*u,sy+v,W.z]);
   for(let i=1;i<pts.length;i++){const bone=Math.abs(pts[i][0]-sx)<=W.split+.5?inner:outer;strut(m,bone,pts[i-1],pts[i],kind=='fore'&&i<4?2:1,limbm,'spar')}}}
 // the tail: her own grub body. Built straight up from the small of the back, then bent bone by bone.
 const rest=pose(PATHS.rest);
 let parent='body',y=35;
 for(let i=0;i<7;i++){const n=`tail${i+1}`,L=rest.len[i],H=Math.round(L),w=[7,8,9,11,12,13,14][i],d=w-1;
  B(n,parent,[0,y,4],rest.rot[i]);parent=n;
  C(n,[-w/2,y+1,4-d/2],[w,H-1,d],grub,{name:'plate'});C(n,[-w/2+1,y,4-d/2-1.5],[w-2,H,2],belly,{name:'belly'});
  C(n,[-w/2-1,y+L-2,4-d/2-1],[w+2,5,d+2],swell,{name:'swell'});
  const h=B(`tail${i+1}_hair_fine`,n,[0,y+L/2,4+d/2]);
  C(h,[0,y,4+d/2-1],[0,H,5],(f,W,H,r)=>{const p=bristle(f,H,W,r);return(x,y)=>p(y,f=='east'?x:W-1-x)},{name:'crest'});
  if(i>2)for(const s of[-1,1])C(h,[s*(w/2+2)-3,y+H-9,4],[6,7,0],bristle,{name:'tuft',rot:[-12,0,-s*62]});
  y+=L}
 // the second head: blind, and a maw of four broad petals that hangs half open
 B('tail_head',parent,[0,y,4],rest.rot[7]);
 C('tail_head',[-9,y-1,-4],[18,14,15],grub,{name:'skull'});C('tail_head',[-6,y,-5.5],[12,11,2],belly,{name:'chin'});C('tail_head',[-10,y+4,-2],[20,6,14],swell,{name:'jowl'});
 for(const s of[-1,1]){C('tail_head',[s*11.5-3.5,y+2,4],[7,9,0],bristle,{name:'cheek_hair',rot:[0,0,-s*78]});thorn(m,'tail_head',[s*6,y+9,10],[s*11,y+12,15],[s*12,y+20,16])}
 B('throat','tail_head',[0,y+13,4]);C('throat',[-8,y+12,-3],[16,2,14],throat);
 for(let i=0;i<10;i++){const a=i/10*2*Math.PI,x=Math.sin(a),z=Math.cos(a);strut(m,'throat',[x*6,y+13.5,4+z*5.5],[x*3.8,y+18,4+z*3.4],1,tooth)}
 const petal=chitin([70,44,66]);
 for(const[name,dx,dz]of[['up',0,1],['down',0,-1],['left',1,0],['right',-1,0]]){const hx=dx*8,hz=dz*7,n=B('jaw_'+name,'tail_head',[hx,y+13,4+hz],[dz*26,0,-dx*26]);
  // a petal: a broad base, a narrower middle and a hooked tip, lined with raw flesh
  const slab=(off,y0,h,w,t,mat,nm)=>{const sx=dx?t:w,sz=dz?t:w,o=off+(dz?-1:0);C(n,[dx*o-sx/2,y0,4+dz*o-sz/2],[sx,h,sz],mat,{name:nm})};
  const W=dx?13:15;
  slab(7.6,y+12,9,W,2,petal,'petal');slab(6.4,y+20,7,W-4,2,petal,'petal_mid');slab(4.6,y+26,5,4,2,pale([158,142,112]),'petal_tip');
  slab(6.2,y+13,8,W-2,1,flesh,'gum');slab(5.2,y+20,6,W-6,1,flesh,'gum');
  for(let k=0;k<3;k++)for(const e of[-1,1]){const off=5.6-k*.7-(dz?1:0),wid=W/2-.8-k*1.6,a=[dx*off+(dz?e*wid:0),y+15+k*5,4+dz*off+(dx?e*wid:0)];
   strut(m,n,a,[a[0]-dx*3.6,a[1]+2,a[2]-dz*3.6],1,tooth)}}
 anims(m);m.pack();
 const flip=n=>n.replace(/left|right/,s=>s=='left'?'right':'left');
 for(const b of m.bones){b.name=flip(b.name);if(b.parent)b.parent=flip(b.parent)}
 for(const A of Object.values(m.anims))A.keys=Object.fromEntries(Object.entries(A.keys).map(([b,k])=>[flip(b),k]));
 // stand her so that the lowest foot hangs 8 units over the ground
 const low=Math.min(...m.quads().filter(q=>/foot|shin/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));
 for(const b of m.bones){const d=8-low;b.pivot=[b.pivot[0],b.pivot[1]+d,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+d,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+d,c.pivot[2]]}}
 return m}

// ---- rough animations: how she holds herself, the bite, and the shroud
function anims(m){
 const idle={},T=4,w=(amp,phase=0,n=1)=>R(wave(T,(s,c)=>{const a=Math.asin(s)*n+phase;return amp.map(v=>v*Math.sin(a))},12).map(([t],i)=>[t,...amp.map(v=>v*Math.sin(2*Math.PI*n*i/12+phase))]));
 idle.root=P([...Array(13)].map((_,i)=>[i*T/12,0,2.2*Math.sin(2*Math.PI*i/12),0]));
 for(const[s,side]of[[-1,'right'],[1,'left']]){
  idle[`wing_fore_${side}`]=w([0,-s*14,s*5],0,2);idle[`wing_fore_tip_${side}`]=w([0,-s*12,0],-.9,2);
  idle[`wing_hind_${side}`]=w([0,-s*11,s*3],-.6,2);idle[`wing_hind_tip_${side}`]=w([0,-s*10,0],-1.5,2);
  idle[`wing_veil_${side}`]=w([0,-s*8,0],-1.2,2);idle[`wing_veil_tip_${side}`]=w([0,-s*9,0],-2,2);
  idle['arm_'+side]=w([1.5,0,s*2],s);idle['forearm_'+side]=w([3,0,0],s+1);idle['leg_'+side]=w([3,0,0],s+2);idle['shin_'+side]=w([4,0,0],s+1.2);
  idle['antenna_'+side]=w([5,0,s*4],s,2);idle['shroud_'+side]=w([0,0,s*4],1)}
 for(let i=1;i<=7;i++)idle['tail'+i]=w([2.5,0,3],-i*.8);
 // the second head looks somewhere else than she does
 {const look=tailTo('look')[7],back=look.map(v=>-v*.8);idle.tail_head=R([[0,0,0,0],[.8,...look],[1.9,...look],[2.7,...back],[3.4,...back],[4,0,0,0]])}
 idle.head=R([[0,0,0,0],[1,4,14,5],[2.6,2,12,4],[3.2,0,-8,-3],[4,0,0,0]]);
 for(const[n,x,z]of[['up',1,0],['down',-1,0],['left',0,-1],['right',0,1]])idle['jaw_'+n]=R([[0,0,0,0],[1.2,x*14,0,z*14],[1.5,0,0,0],[2.6,x*9,0,z*9],[4,0,0,0]]);
 idle.shroud_front=w([5,0,0],0);idle.shroud_front2=w([8,0,0],-1);idle.shroud_back=w([-6,0,0],.5);
 // the bite: rear back, then the tail lunges forward past her side
 const S={length:1.8,loop:'once',keys:{}},K=S.keys,to=(b,back,hit)=>K[b]=R([[0,0,0,0],[.5,...back],[.85,...hit],[1.15,...hit],[1.8,0,0,0]]);
 {const c=tailTo('coil'),h=tailTo('bite');TAIL.forEach((n,i)=>to(n,c[i],h[i]))}
 for(const[n,x,z]of[['up',1,0],['down',-1,0],['left',0,-1],['right',0,1]])to('jaw_'+n,[x*10,0,z*10],[x*48,0,z*48]);
 to('chest',[-6,0,0],[14,0,0]);to('head',[-8,0,0],[-6,-12,0]);
 for(const[s,side]of[[-1,'right'],[1,'left']]){to('arm_'+side,[0,0,s*8],[-18,0,s*16]);to(`wing_fore_${side}`,[0,-s*22,s*8],[0,s*20,-s*6]);to(`wing_hind_${side}`,[0,-s*16,0],[0,s*16,0])}
 // the shroud: wings close round her, knees up, head bowed; only the tail keeps watch
 const Q={length:1,loop:'hold',keys:{}},close=(b,...v)=>Q.keys[b]=R([[0,0,0,0],[1,...v]]);
 for(const[s,side]of[[-1,'right'],[1,'left']]){
  // wings: flat panels before her. U: where the wing's length points, V: its width. x, y, z: where the root goes.
  // The fore pair crosses over in front at two depths, the hind pair lies behind it as an apron over the legs.
  const a=12*rad,out=[s*Math.cos(a),0,Math.sin(a)];
  for(const[kind,U,V,x,y,z,grow]of[['fore',[0,1,0],out,-s*2,20,s<0?-21:-16,1.15],['hind',[-s,0,0],[0,1,0],s*22,38,s<0?-9:-8,1.15],['veil',[0,-1,0],[-s,0,0],s*13,58,9,1]]){
   const inner=`wing_${kind}_${side}`,bone=m.bones.find(b=>b.name==inner),tip=m.bones.find(b=>b.name==`wing_${kind}_tip_${side}`);
   const X=U.map(v=>v*s),e=euler([X,V,cross(X,V)]).map((v,i)=>+(v-bone.rotation[i]).toFixed(2));close(inner,...e);close(tip.name,...tip.rotation.map(v=>-v));
   Q.keys[inner].p=[[0,[0,0,0]],[1,[x-bone.pivot[0],y-bone.pivot[1],z-bone.pivot[2]]]];Q.keys[inner].s=[[0,1],[1,grow]]}
  close('arm_'+side,s>0?-6:-20,0,-s*(s>0?19:-14));close('forearm_'+side,s>0?-24:-90,0,s>0?4:-34);close('leg_'+side,-18,0,-s*6);close('shin_'+side,30,0,0);close('antenna_'+side,80,0,s*30);
  Q.keys['antenna_'+side].s=[[0,1],[1,.3]];close('shroud_'+side,0,0,s*10)}
 close('head',20,0,0);close('neck',6,0,0);
 // she sinks into her own collar and draws her legs up, so that only the false face is left
 const move=(b,c,v)=>Q.keys[b]={...Q.keys[b],[c]:[[0,c=='s'?1:[0,0,0]],[1,v]]};
 move('neck','p',[0,-13,3]);move('crown_fine','s',.35);move('mane','s',.7);
 for(const side of['right','left']){move('leg_'+side,'p',[0,9,3]);move('leg_'+side,'s',.72)}
 tailTo('keep').forEach((v,i)=>close(TAIL[i],...v));Q.keys.tail1.s=[[0,1],[1,.5]];
 // the breath: the proboscis unrolls out of her mouth, head forward
 const V={length:1.6,loop:'once',keys:{}},v=(b,c,out)=>V.keys[b]={...V.keys[b],[c]:[[0,c=='s'?1:[0,0,0]],[.4,out],[1.2,out],[1.6,c=='s'?1:[0,0,0]]]};
 v('tongue_fine','p',[0,-1,-5]);v('tongue_fine','s',3);v('head','r',[-10,0,0]);v('neck','r',[14,0,0]);v('jaw_up','r',[30,0,0]);v('jaw_down','r',[-30,0,0]);v('jaw_left','r',[0,0,30]);v('jaw_right','r',[0,0,-30]);
 m.anims={breath:V,idle:{length:T,loop:'loop',keys:idle},tail_strike:S,cocoon:Q}}

if(import.meta.url==pathToFileURL(process.argv[1]).href){const m=fever(),dir=new URL('../drafts/new_bosses/fever_moth/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
 for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!m.bones.some(x=>x.name==b))throw Error(k+': '+b);for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${k} ${b} ${x[0]}`)})}
 const out=(f,d)=>fs.writeFileSync(dir+f,d);out('fever_moth.bbmodel',JSON.stringify(m.bbmodel()));out('fever_moth.geo.json',JSON.stringify(m.geo()));out('fever_moth.animation.json',JSON.stringify(m.gecko()));
 out('fever_moth.png',png(m.tw,m.th,m.tex));out('fever_moth_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
