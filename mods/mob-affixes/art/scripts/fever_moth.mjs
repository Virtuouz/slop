// The fever moth: concept model of a flying poison boss (issue 83). Model units, 16 to a block. It faces -Z.
// A tall moth woman, closed in chitin and fur, and her own grub body grown on as a tail that arches over her
// right shoulder and ends in a four-petal maw. `node fever_moth.mjs` writes the draft files;
// fever_moth_sheet.mjs draws the pictures.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{Cut,png,sh,mix,stone}from'./fever_moth_lib.mjs';
import{wave,R,P}from'./kit.mjs';

// ---- colors
const INK=[22,16,26],BRUISE=[78,42,94],PLUM=[122,62,128],SICK=[176,200,58],OLIVE=[104,112,46],DUST=[166,150,150],PALE=[214,204,168],
 FUR=[150,136,152],HOLE=null;
const hash=(x,y,s=0)=>{let n=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(s,69069)|0;n=Math.imul(n^n>>>13,1274126177);return((n^n>>>16)>>>0)/4294967296};

// ---- materials
/** Armor plates: bands with a lit upper lip and a dark gap under it, ridged down the middle. seam: poison in the gaps. */
const chitin=(base,{band=4,seam=0,ridge=1}={})=>(f,w,h,r)=>{const o=Math.floor(r()*band),g=[...Array(w*h)].map(()=>r());return(x,y)=>{const i=y*w+x,
 b=(y+o+(Math.abs(x-(w-1)/2)>w/4?1:0))%band;let k=.95+g[i]*.1;
 if(b==0&&h>2)k*=1.34;else if(b==band-1&&h>2){if(seam&&g[i]<seam)return[...sh(SICK,.75+g[i]),.55];k*=.68}
 if(ridge&&w>3){const c=Math.abs(x-(w-1)/2);if(c<.8)k*=1.12;else if(x==0||x==w-1)k*=.84}
 if(f=='down')k*=.7;return[...sh(base,k),0]}};
/** Moth fur: short strands, pale tips. rag: the lower edge falls apart into single hairs. */
const fur=(base,{rag=1}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),len=[...Array(w)].map(()=>rag&&h>3?Math.floor(r()*r()*h*.7):0),col=[...Array(w)].map((_,i)=>i%2?.93:1.06);
 return(x,y)=>{if(f!='up'&&f!='down'&&y>=h-len[x])return HOLE;const s=hash(x,(y+x*2)/3,w*31+h);let k=col[x]*(.91+s*.18);if(f=='down')k*=.65;
  return[...sh(mix(base,BRUISE,Math.min(.5,y/h*.6)),k),.09]}};
const pale=(base=PALE)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=mix(base,[120,96,80],g[y*w+x]*.18+y/h*.35);if(h>3&&y%4==3)c=sh(c,.82);if(x==0&&w>1)c=sh(c,1.08);if(x==w-1&&w>1)c=sh(c,.85);return[...c,0]}};
/** Compound eye: small facets, a dull sick light, a darker pupil area low on the inside. */
const eye=(f,w,h,r)=>(x,y)=>{if(f!='north'&&f!='east'&&f!='west')return[...sh(INK,1.6),0];if(x==1&&y==1&&f=='north')return[244,255,206,1];
 const q=y/(h-1||1),rim=y==h-1||(f=='north'&&(x==0||x==w-1)&&y!=1);if(rim)return[...sh(OLIVE,.45),.2];const c=q<.35?SICK:q<.7?[214,232,92]:OLIVE;return[...sh(c,(x+y)%2?1:.86),q<.7?.9:.5]};
const glow=(base,k=1)=>(f,w,h,r)=>(x,y)=>[...sh(base,.7+r()*.45),k];
/** Belly of the grub: rolled rings, sick green in the folds, with dark pores. */
const belly=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const b=y%4,i=y*w+x;let c=mix([166,150,106],[148,126,94],g[i]);c=sh(c,[1.18,1.04,.92,.7][b]);
 if(b==2&&(x%3==1))c=sh(c,.7);if(x==0||x==w-1)c=sh(c,.8);return[...c,0]}};
/** Back and flanks of the grub: purple-black rings, a broken yellow band and a row of breathing holes. */
const grub=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const i=y*w+x,b=y%5;let c=b==4?sh(mix(BRUISE,INK,.35),.95+g[i]*.1):sh(mix([118,122,52],[104,106,50],g[i]),[1.24,1.08,.96,.82][b]);
 if(f=='south'){const m=Math.abs(x-(w-1)/2);if(m<1.2&&b<4)c=sh(BRUISE,.9+g[i]*.3);else if(m>w/2-2.2&&b<2)c=sh(PLUM,.95)}
 if((f=='east'||f=='west')&&b==2&&x>1&&x<w-2&&x%4<2)return[...sh(x%4?SICK:PALE,.95),.6];
 return[...c,0]}};
/** Stinging hairs: a see-through comb of bristles with pale, lit tips. */
const bristle=(f,w,h,r)=>{const top=[...Array(w)].map((_,i)=>i%2?h:Math.floor(r()*h*.55));return(x,y)=>{if(y<top[x])return HOLE;const t=y-top[x];return t<2?[...sh(SICK,1.1),.45]:[...sh(y>h-3?[60,40,66]:PALE,.55+hash(x,y)*.4),0]}};
/** A feathered antenna: a stem with combed barbs, the whole a see-through leaf. side: which edge the stem runs on. */
const feather=(flip)=>(f,w,h,r)=>(x,y)=>{const X=(f=='north'?flip<0:flip>0)?x:w-1-x,t=1-y/(h-1),stem=1+t*t*(w-4),d=X-stem,
 wide=Math.sin(Math.min(1,t*.92+.08)*Math.PI)*w*.55+1;if(Math.abs(d)<.9)return[...sh(PALE,.8+t*.3),0];
 if(Math.abs(d)>wide||(y+Math.round(Math.abs(d)*.7))%3==2)return HOLE;return[...sh(Math.abs(d)>wide-1.6?SICK:mix(PALE,[134,110,86],Math.abs(d)/wide),.85+hash(x,y)*.25),Math.abs(d)>wide-1.6?.35:0]};
const tooth=(f,w,h,r)=>(x,y)=>[...mix([224,214,178],[112,84,66],h>1?y/(h-1)*.9+r()*.1:r()*.5),0];
const throat=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);if(d<.38)return[...sh(SICK,1.15),1];const ringed=Math.floor(d*4.5)%2;return ringed?[...sh([128,44,82],.8+r()*.4),0]:[...PALE,d<.7?.25:0]};
const flesh=(f,w,h,r)=>(x,y)=>{let k=(y%3==0?1.35:y%3==2?.6:1)*(.85+r()*.3);if(x%4==1)k*=.75;return[...sh([136,48,86],1+(k-1)*.55),y%3==2&&r()<.25?.6:0]};

// ---- wings: flat see-through sheets, painted from one shape in the wing's own plane
const inside=(pts,x,y)=>{let k=false;for(let i=0,j=pts.length-1;i<pts.length;j=i++){const[a,b]=pts[i],[c,d]=pts[j];if(b>y!=d>y&&x<(c-a)*(y-b)/(d-b)+a)k=!k}return k};
const near=(x,y,[a,b],[c,d])=>{const t=Math.max(0,Math.min(1,((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1)));return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
const WINGS={
 fore:{z:6.6,split:22,out:[[0,-3],[6,7],[15,16],[29,24],[45,31],[54,32],[50,26],[53,21],[46,18],[50,10],[41,9],[42,1],[33,2],[31,-7],[23,-4],[17,-10],[10,-6],[3,-8]],
  veins:[[[0,0],[27,20],[52,31]],[[0,0],[24,12],[48,19]],[[0,0],[22,5],[47,9]],[[0,0],[18,-1],[31,-6]],[[0,-1],[9,-5],[17,-9]]],spot:[33,13,8.6]},
 hind:{z:7.6,split:15,out:[[0,3],[13,6],[26,3],[34,-6],[29,-9],[32,-16],[23,-19],[23,-27],[28,-35],[34,-46],[29,-47],[22,-40],[17,-30],[14,-21],[7,-22],[5,-14],[0,-10]],
  veins:[[[0,0],[18,1],[32,-6]],[[0,0],[17,-7],[29,-15]],[[0,-2],[15,-22],[24,-37],[32,-46]],[[0,-3],[6,-13],[9,-20]]],spot:[18,-9,6.4]},
 veil:{z:5.4,split:9,out:[[0,2],[9,0],[17,-7],[13,-9],[19,-18],[13,-16],[15,-27],[8,-18],[5,-21],[0,-8]],veins:[[[0,0],[10,-7],[17,-17]],[[0,0],[9,-13],[14,-25]]]}};
/** Color of one wing texel at (u outward, v up), or a hole. seed: tears differ from wing to wing. */
function scaleDust(W,u,v,seed){
 if(!inside(W.out,u,v))return HOLE;
 let edge=1e9;for(let i=1;i<W.out.length;i++)edge=Math.min(edge,near(u,v,W.out[i-1],W.out[i]));
 const n=.5+(hash(u*3,v*3,seed)-.5)*.3,torn=hash(u*3,v*3,seed+1),coarse=hash(Math.floor(u/3),Math.floor(v/3),seed+7);
 // holes eaten out of the outer half, and a frayed rim
 if(u>16&&hash(Math.floor(u/2),Math.floor(v/2),seed+3)>.965)return HOLE;
 if(edge<1.1&&torn>.55&&u>9)return HOLE;
 let vein=1e9;for(const line of W.veins)for(let i=1;i<line.length;i++)vein=Math.min(vein,near(u,v,line[i-1],line[i]));
 if(W.spot){const[cx,cy,rad]=W.spot,d=Math.hypot(u-cx,(v-cy)*1.12)+(n-.5)*.7;
  if(d<rad){const q=d/rad;if(q<.3){return Math.hypot(u-cx+1.4,v-cy-1.6)<1.2?[240,250,190,1]:[...sh(INK,.7),0]}
   if(q<.56)return[...sh(SICK,.85+n*.35),.9];if(q<.72)return[...sh(INK,.9+n*.5),0];if(q<.88)return[...sh(PALE,.82+n*.25),.2];return[...sh(BRUISE,.6+n*.4),0]}}
 if(vein<.75)return[...sh(u<14?[46,26,50]:[58,34,62],.8+n*.4),0];
 if(edge<1.6)return[...sh(PALE,.7+n*.2),.14];
 if(edge<3.4){const dot=((Math.floor(u/3)+Math.floor(v/3))&3)==0;return[...sh(dot?SICK:[46,28,54],.85+n*.3),dot?.45:0]}
 // zigzag bands of dust, as on a night moth
 const rr=Math.hypot(u,v*1.25)+Math.abs(((u*.55+v*.9)%7+7)%7-3.5)*1.5+(coarse-.5)*3,band=Math.floor(rr/5.2)%5,
  c=[[112,84,112],[140,124,130],[90,70,98],[120,112,92],[104,90,106]][band];
 let k=.8+n*.4;const lip=(rr/5.2)%1;if(lip<.2)k*=.76;else if(lip>.82)k*=1.12;if(vein<1.7)k*=1.1;
 return[...sh(c,k),0]}
const wingMat=(W,s,sx,sy,seed)=>(f,w,h,r,c)=>(x,y)=>{const X=f=='north'?c.from[0]+w-1-x+.5:c.from[0]+x+.5,Y=c.from[1]+h-1-y+.5;return scaleDust(W,s*(X-sx),Y-sy,seed)};

// ---- building
const rad=Math.PI/180;
// The tail is posed by the path it should take: joints in model units, then the way the second head points.
const PATHS={
 rest:[[0,35,4],[4,31,15],[11,35,26],[19,46,31],[27,60,30],[32,74,24],[34,83,13],[34,86,0],[-.1,-.5,-.86]],
 look:[[0,35,4],[4,31,15],[11,35,26],[19,46,31],[27,60,30],[32,74,24],[35,83,13],[36,86,0],[.5,-.3,-.81]],
 coil:[[0,35,4],[4,31,15],[11,35,27],[18,47,34],[24,61,36],[28,76,32],[30,88,23],[30,94,11],[-.1,-.2,-.97]],
 bite:[[0,35,4],[5,32,16],[15,35,22],[24,43,16],[28,48,4],[27,47,-10],[23,42,-22],[18,36,-32],[-.35,-.35,-.87]],
 keep:[[0,35,4],[2,31,17],[4,40,28],[5,53,31],[6,67,29],[6,80,24],[5,89,13],[3,92,0],[-.06,-.62,-.78]]};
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
/** Keyframe offsets that hang a wing down (more at the tip) and turn it about her. */
function hang(m,inner,outer,s,droop1,droop2,wrap){const at=d=>times(axis('y',s*wrap),axis('z',-s*d)),W1=at(droop1);
 return[[inner,euler(W1)],[outer,euler(times(back(W1),at(droop2)))]].map(([n,e])=>[n,e.map((v,i)=>+(v-m.bones.find(b=>b.name==n).rotation[i]).toFixed(2))])}

/** A bar from a to b. */
function strut(m,bone,a,b,th,mat,name=bone){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.max(1,Math.round(l)),t=Math.max(1,Math.round(th));
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{name,rot:[Math.asin(d[2]/l)/rad,0,Math.atan2(-d[0],d[1])/rad]})}
/** A thorn: two bars, thick then thin, bending on the way. */
function thorn(m,bone,a,mid,tip,mat=pale(),th=2){strut(m,bone,a,mid,th,mat);strut(m,bone,mid,tip,1,mat)}

export function fever(){const m=new Cut('fever_moth',512,512,83);
 const B=(n,p,pivot,rot)=>{m.bone(n,p,pivot,rot);return n},C=(b,from,size,mat,o)=>m.cube(b,from,size,mat,o);
 const dark=chitin(mix(BRUISE,INK,.6),{seam:.4}),plate=chitin([50,28,64],{band:5,seam:.25}),limbm=chitin([42,30,52],{band:4,ridge:0}),edge=chitin([80,48,90],{band:3});
 B('root',null,[0,0,0]);B('body','root',[0,36,0]);
 // hips and abdomen: banded plates, no shape of a body under them
 C('body',[-6,31,-3],[12,6,8],plate);C('body',[-4,37,-3],[8,5,7],dark);
 // thorax: a carapace with a keel
 B('chest','body',[0,42,1]);C('chest',[-6,41,-4],[12,9,9],plate);C('chest',[-4,42,-5],[8,8,1],chitin([96,54,104],{band:3,seam:.5}));
 C('chest',[-1,41,-6],[2,9,2],edge);C('chest',[-3,48,-6],[6,3,2],glow(SICK,.7),{name:'gland'});
 // fur mantle and collar
 const tuft=(x,y,z,w,h,rx,rz,ry=0,name='collar')=>C('chest',[x-w/2,y-h,z-1],[w,h,2],fur(FUR),{rot:[rx,ry,rz],pivot:[x,y,z],name});
 for(let i=0;i<10;i++){const a=i/10*2*Math.PI+.31,x=Math.sin(a),z=Math.cos(a);tuft(x*6.5,54,z*5+.5,6,8,-z*32,x*32,a/rad)}
 for(let i=0;i<8;i++){const a=i/8*2*Math.PI,x=Math.sin(a),z=Math.cos(a);tuft(x*4,57,z*3.4+.5,4,6,-z*26,x*26,a/rad)}
 for(const s of[-1,1]){C('chest',[s*8-3.5,48,-3],[7,6,7],fur(mix(FUR,PALE,.18)),{rot:[0,0,-s*14]});
  thorn(m,'chest',[s*9,53,1],[s*13,58,3],[s*14,64,4]);thorn(m,'chest',[s*7,53,3],[s*9,59,6],[s*8,63,8])}
 // neck and head
 B('neck','chest',[0,52,0]);C('neck',[-2,51,-2],[4,5,4],limbm);
 B('head','neck',[0,56,0]);
 C('head',[-4,55,-4],[8,9,8],chitin([54,36,68],{band:4}));
 C('head',[-1,58,-5],[2,7,1],pale(),{name:'face_ridge'});C('head',[-3,62,-5],[6,2,1],pale([196,182,150]),{name:'brow'});
 for(const s of[-1,1]){C('head',[s*2.6-2,57,-5.6],[4,5,3],eye,{name:'eye',rot:[0,s*-16,s*14]});C('head',[s*4.2-1,54,-4],[2,5,3],pale([170,150,126]),{name:'cheek',rot:[0,0,-s*16]})}
 C('head',[-4,56,4],[8,9,2],fur(mix(FUR,BRUISE,.3),{rag:0}),{name:'nape'});
 // long pale fur that falls behind the shoulders like hair
 B('mane','head',[0,62,4]);C('mane',[-6,45,5],[12,18,1],fur(mix(FUR,PALE,.35)),{rot:[8,0,0]});
 for(const s of[-1,1])C('mane',[s*5-2,48,2],[4,15,3],fur(mix(FUR,PALE,.2)),{rot:[6,0,s*9]});
 // split jaw with the coiled tongue between
 B('jaw','head',[0,56,-3]);for(const s of[-1,1]){thorn(m,'jaw',[s*3,56,-4],[s*3,52,-6],[s*.6,50,-6],pale([190,168,130]))}
 B('tongue_fine','jaw',[0,55,-5]);{const pt=[[0,55,-5],[0,52,-6.5],[0,49.5,-7],[0,48,-6],[0,49,-4.8],[0,50,-5.5]];for(let i=1;i<pt.length;i++)strut(m,'tongue_fine',pt[i-1],pt[i],1,limbm)}
 // crown of pale coral, low between the antennae
 B('crown_fine','head',[0,64,0]);
 for(const s of[-1,1]){thorn(m,'crown_fine',[s*1,63,-2],[s*2,69,-3],[s*1.5,73,-2]);thorn(m,'crown_fine',[s*3,63,0],[s*6,68,0],[s*6.5,74,1]);
  strut(m,'crown_fine',[s*5,67,0],[s*9,69,-1],1,pale());thorn(m,'crown_fine',[s*3,62,3],[s*7,64,5],[s*10,68,7]);strut(m,'crown_fine',[s*2,68,-3],[s*4,71,-4],1,pale())}
 for(const s of[-1,1]){const n=B(s<0?'antenna_right':'antenna_left','head',[s*3,64,-1],[-8,0,-s*34]);
  C(n,[s<0?s*3-11:s*3-1,64,-1],[12,22,0],feather(s),{name:'antenna'})}
 // arms: thorned forearms, long claws with a dart held between them
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*9;
  const a=B('arm_'+side,'chest',[x,49,0],[14,0,s*30]);C(a,[x-2,39,-2],[4,11,4],limbm);C(a,[x-3,46,-3],[6,4,6],edge,{name:'pauldron',rot:[0,0,s*12]});
  thorn(m,a,[x+s*2,48,0],[x+s*6,49,1],[x+s*8,54,2]);
  const f=B('forearm_'+side,a,[x,39,0],[62,0,-s*8]);C(f,[x-2,28,-2],[4,12,4],chitin([50,34,62],{band:5,seam:.3}));C(f,[x-3,29,-3],[6,6,6],edge,{name:'cuff'});
  thorn(m,f,[x+s*2,36,1],[x+s*5,40,4],[x+s*5,45,5]);thorn(m,f,[x+s*2,32,1],[x+s*6,34,3],[x+s*7,39,4]);thorn(m,f,[x,35,2],[x,38,6],[x,43,8]);
  const h=B('hand_'+side,f,[x,28,0],[-16,0,0]);C(h,[x-2,24,-2],[4,4,3],limbm);
  for(let i=0;i<3;i++){const dx=(i-1)*2;thorn(m,h,[x+dx*.8,25,-1],[x+dx*1.7,20,-2],[x+dx*1.5,16,-4],pale(),1)}
  thorn(m,h,[x-s*2,27,-1],[x-s*4,24,-3],[x-s*3,21,-5],pale(),1);C(h,[x-1,19,-5],[2,5,2],glow(SICK,.95),{name:'dart',rot:[35,0,0]})}
 // legs: armored thighs, shins grown into blades; one knee drawn up
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*3.5,up=s<0?18:0;
  const t=B('leg_'+side,'body',[x,34,0],[30+up,0,s*5]);C(t,[x-3,21,-3],[6,14,6],plate);C(t,[x-3.5,29,-3.5],[7,4,7],fur(mix(FUR,BRUISE,.4)),{name:'thigh_fur'});
  const k=B('shin_'+side,t,[x,22,0],[-52-up,0,0]);C(k,[x-2,9,-2],[4,14,4],limbm);C(k,[x-2.5,13,-3],[5,9,3],edge,{name:'greave'});
  thorn(m,k,[x,22,-2],[x,25,-6],[x,30,-7]);thorn(m,k,[x+s*2,19,0],[x+s*4,15,2],[x+s*4,7,3]);thorn(m,k,[x,18,2],[x,15,6],[x,9,7]);
  const ft=B('foot_'+side,k,[x,9,0],[14,0,0]);C(ft,[x-1.5,3,-2],[3,7,3],edge);thorn(m,ft,[x,4,-1],[x,-1,-3],[x,-7,-3],pale(),2);thorn(m,ft,[x,6,1],[x,3,4],[x,0,5],pale(),1)}
 // shroud of dead wing scales from the hips
 const sash=(bone,x,y,z,w,h,rot,base)=>C(bone,[x-w/2,y-h,z],[w,h,0],(f,W,H,r)=>{const len=[...Array(W)].map(()=>Math.floor(r()*H*.4));return(i,j)=>{if(j>=H-len[i]||(j>H*.4&&hash(i,j/2,W+H)>.9))return HOLE;
   const b=(j+Math.abs(i-(W>>1)))%6;let k=(.95+hash(i,j,9)*.1)*[1.25,1.06,.98,.94,.86,.72][b];if(i==0||i==W-1)return[...sh(base,1.5),0];return[...sh(b==2&&hash(i,j,4)>.6?OLIVE:base,k),0]}},{rot,pivot:[x,y,z]});
 B('shroud_front','body',[0,36,-4]);sash('shroud_front',0,37,-4.2,8,13,[10,0,0],PLUM);B('shroud_front2','shroud_front',[0,24,-4]);sash('shroud_front2',0,25,-6.4,6,11,[4,0,0],BRUISE);
 B('shroud_back','body',[0,36,4]);sash('shroud_back',0,37,4.5,12,24,[-14,0,0],BRUISE);
 for(const s of[-1,1]){const n=B('shroud_'+(s<0?'right':'left'),'body',[s*6,36,0]);sash(n,s*6,37,-1,7,19,[0,90,0],PLUM);m.bones.at(-1).cubes.at(-1).rotation=[0,s*75,-s*14]}
 // wings, three pairs
 const ROOT={fore:[4,49],hind:[4,44],veil:[3,38]},TILT={fore:4,hind:-4,veil:-6};
 let seed=1;for(const[kind,W]of Object.entries(WINGS))for(const s of[-1,1]){const side=s<0?'right':'left',sx=s*ROOT[kind][0],sy=ROOT[kind][1],
   u0=0,u1=Math.max(...W.out.map(p=>p[0])),v0=Math.min(...W.out.map(p=>p[1])),v1=Math.max(...W.out.map(p=>p[1])),mat=wingMat(W,s,sx,sy,seed+=11);
  const inner=B(`wing_${kind}_${side}`,kind=='veil'?'body':'chest',[sx,sy,W.z],[0,-s*(kind=='veil'?22:10),s*TILT[kind]]),outer=B(`wing_${kind}_tip_${side}`,inner,[sx+s*W.split,sy,W.z],[0,-s*8,0]);
  const sheet=(bone,a,b)=>C(bone,[s>0?sx+a:sx-b,sy+v0,W.z],[b-a,v1-v0,0],mat,{name:'wing'});sheet(inner,u0,W.split);sheet(outer,W.split,u1);
  if(kind!='veil'){// chitin spars along the upper edge
   const pts=(kind=='fore'?[[0,-1],[7,7],[15,15],[22,19],[30,24],[44,30],[53,31.5]]:[[0,2],[13,5],[25,2.5],[33,-5]]).map(([u,v])=>[sx+s*u,sy+v,W.z]);
   for(let i=1;i<pts.length;i++){const bone=Math.abs(pts[i][0]-sx)<=W.split+.5?inner:outer;strut(m,bone,pts[i-1],pts[i],kind=='fore'&&i<4?2:1,limbm,'spar')}
   if(kind=='fore')thorn(m,outer,[sx+s*23,sy+19.5,W.z],[sx+s*24,sy+25,W.z-2],[sx+s*27,sy+29,W.z-3])}}
 // the tail: her own grub body. Built straight up from the small of the back, then bent bone by bone.
 const rest=pose(PATHS.rest);
 let parent='body',y=35;
 for(let i=0;i<7;i++){const n=`tail${i+1}`,L=rest.len[i],H=Math.round(L),w=[8,9,10,10,9,9,8][i],d=w-1;
  B(n,parent,[0,y,4],rest.rot[i]);parent=n;
  C(n,[-w/2,y-1,4-d/2],[w,H+2,d],grub,{name:'ring'});C(n,[-w/2+1,y,4-d/2-1.5],[w-2,H,2],belly,{name:'belly'});
  C(n,[-w/2-1,y+L-4,4-d/2+1],[w+2,3,d],chitin(mix(BRUISE,INK,.4),{band:3,seam:.5,ridge:0}),{name:'collar_ring'});
  const h=B(`tail${i+1}_hair_fine`,n,[0,y+L/2,4+d/2]);
  C(h,[0,y,4+d/2-1],[0,H,6],(f,W,H,r)=>{const p=bristle(f,H,W,r);return(x,y)=>p(y,f=='east'?x:W-1-x)},{name:'crest'});
  for(const s of[-1,1])C(h,[s*(w/2+3)-3,y+H-8,4],[6,7,0],bristle,{name:'tuft',rot:[-12,0,-s*62]})
  y+=L}
 // the second head: blind, two painted false eyes, and a maw of four petals
 B('tail_head',parent,[0,y,4],rest.rot[7]);
 C('tail_head',[-7,y-1,-2],[14,12,12],grub,{name:'skull'});C('tail_head',[-5,y,-3.5],[10,9,2],belly,{name:'chin'});C('tail_head',[-8,y+3,-1],[16,4,11],chitin(mix(BRUISE,INK,.4),{band:4,seam:.4}),{name:'hood'});
 const spot=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);if(d>1.12)return HOLE;if(d<.34)return Math.hypot(x-w*.32,y-h*.32)<1?[240,250,190,1]:[...INK,0];if(d<.62)return[...sh(SICK,.9+r()*.2),.85];return d<.85?[...INK,0]:[...PALE,.2]};
 C('tail_head',[-7,y+1,10.6],[6,7,0],spot,{name:'false_eye'});C('tail_head',[1,y+1,10.6],[6,7,0],spot,{name:'false_eye'});
 for(const s of[-1,1]){C('tail_head',[s*9.2-3.5,y+2,4],[7,8,0],bristle,{name:'cheek_hair',rot:[0,0,-s*78]});thorn(m,'tail_head',[s*5,y+8,9],[s*9,y+10,13],[s*10,y+17,14])}
 B('throat','tail_head',[0,y+11,4]);C('throat',[-6,y+10,-2],[12,2,12],throat);
 // inner ring of small teeth round the throat
 for(let i=0;i<10;i++){const a=i/10*2*Math.PI,x=Math.sin(a),z=Math.cos(a);strut(m,'throat',[x*4.6,y+11.5,4+z*4.6],[x*2.8,y+15,4+z*2.8],1,tooth)}
 const petal=chitin(mix(BRUISE,INK,.25),{band:4,seam:.35});
 for(const[name,dx,dz]of[['up',0,1],['down',0,-1],['left',1,0],['right',-1,0]]){const px=dx*6,pz=4+dz*6,n=B('jaw_'+name,'tail_head',[px,y+11,pz],[-dz*16,0,dx*-16]);
  const slab=(off,y0,h,w,mat,nm)=>{const sx=dx?3:w,sz=dz?3:w;C(n,[dx*off+(dx?-1.5:-w/2),y0,4+dz*off+(dz?-1.5:-w/2)],[sx,h,sz],mat,{name:nm})};
  slab(5.8,y+10,7,10,petal,'petal');slab(4.8,y+16,5,7,petal,'petal_mid');slab(3.4,y+20,4,3,pale([178,160,124]),'petal_tip');
  const inw=(off,y0,h,w)=>{const sx=dx?1:w,sz=dz?1:w;C(n,[dx*off+(dx?-.5:-w/2),y0,4+dz*off+(dz?-.5:-w/2)],[sx,h,sz],flesh,{name:'gum'})};inw(4,y+11,6,8);inw(3.1,y+16,4,5);
  // teeth along both edges, hooking inward
  for(let k=0;k<3;k++)for(const e of[-1,1]){const off=4.4-k*.7,wid=4.6-k*1.1,a=[dx*off+(dz?e*wid:0),y+12.5+k*4,4+dz*off+(dx?e*wid:0)];
   strut(m,n,a,[a[0]-dx*3.2,a[1]+1.6,a[2]-dz*3.2],1,tooth)}
  thorn(m,n,[dx*6.5,y+13,4+dz*6.5],[dx*11,y+15,4+dz*11],[dx*11.5,y+22,4+dz*11.5])}
 anims(m);m.pack();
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
  idle['arm_'+side]=w([3,0,s*3],s);idle['forearm_'+side]=w([5,0,0],s+1);idle['leg_'+side]=w([3,0,0],s+2);idle['shin_'+side]=w([4,0,0],s+1.2);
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
 for(const[s,side]of[[-1,'right'],[1,'left']]){to('arm_'+side,[0,0,s*16],[-28,0,s*26]);to(`wing_fore_${side}`,[0,-s*22,s*8],[0,s*20,-s*6]);to(`wing_hind_${side}`,[0,-s*16,0],[0,s*16,0])}
 // the shroud: wings close round her, knees up, head bowed; only the tail keeps watch
 const Q={length:1,loop:'hold',keys:{}},close=(b,...v)=>Q.keys[b]=R([[0,0,0,0],[1,...v]]);
 for(const[s,side]of[[-1,'right'],[1,'left']]){
  // each wing leaves its root, hangs down and is turned until its width lies across her front
  for(const[kind,droop1,droop2,wrap,off,grow]of[['fore',78,85,s<0?141:147,[12,16,-8],1.2],['hind',68,80,s<0?-46:-54,[9,-1,-9],1.15],['veil',66,88,92,[3,0,3],1]]){
   const inner=`wing_${kind}_${side}`;for(const[bone,v]of hang(m,inner,`wing_${kind}_tip_${side}`,s,droop1,droop2,wrap))close(bone,...v);
   Q.keys[inner].p=[[0,[0,0,0]],[1,[s*off[0],off[1],off[2]]]];Q.keys[inner].s=[[0,1],[1,grow]]}
  close('arm_'+side,-6,0,-s*30);close('forearm_'+side,-14,0,-s*30);close('leg_'+side,26,0,-s*4);close('shin_'+side,-34,0,0);close('antenna_'+side,42,0,s*24)}
 close('head',26,0,0);close('neck',8,0,0);close('chest',6,0,0);
 tailTo('keep').forEach((v,i)=>close(TAIL[i],...v));
 m.anims={idle:{length:T,loop:'loop',keys:idle},tail_strike:S,cocoon:Q}}

if(import.meta.url==pathToFileURL(process.argv[1]).href){const m=fever(),dir=new URL('../drafts/new_bosses/fever_moth/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
 for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!m.bones.some(x=>x.name==b))throw Error(k+': '+b);for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${k} ${b} ${x[0]}`)})}
 const out=(f,d)=>fs.writeFileSync(dir+f,d);out('fever_moth.bbmodel',JSON.stringify(m.bbmodel()));out('fever_moth.geo.json',JSON.stringify(m.geo()));out('fever_moth.animation.json',JSON.stringify(m.gecko()));
 out('fever_moth.png',png(m.tw,m.th,m.tex));out('fever_moth_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
