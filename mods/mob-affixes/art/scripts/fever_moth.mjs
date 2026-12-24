// The fever moth: concept model of a flying poison boss (issue 83). Model units, 16 to a block. It faces -Z.
// A tall moth woman, closed in chitin and fur, and her own grub body grown on as a tail that arches over her
// right shoulder and ends in a four-petal maw. `node fever_moth.mjs` writes the draft files;
// fever_moth_sheet.mjs draws the pictures.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{Cut,png,sh,mix,stone}from'./fever_moth_lib.mjs';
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
/** Her face, two texels to the unit: 16 wide, 24 high. Oval above, narrow at the chin, everything else clear. */
const HALF=[6,7,8,8,8,8,8,8,8,8,8,8,7,7,7,6,6,5,5,4,4,3,2,2];
// the eye, outer corner high: for each column from the outer side (u 1) to the nose (u 6), its first and last row
const EYE={1:[8,10],2:[8,11],3:[9,12],4:[9,13],5:[10,13],6:[11,12]};
const face=(f,w,h,r)=>(x,y)=>{if(Math.abs(x-7.5)>=HALF[y])return HOLE;
 const u=x<8?x:15-x,e=EYE[u],n=r();
 if(e&&y>=e[0]&&y<=e[1]){ // wholly dark, a dim lilac shimmer along the lower edge
  if(y==e[1])return u>=3&&u<=5?[112,86,138,.45]:[70,50,92,.25];return y==e[0]?[12,7,16,0]:[22,13,28,0]}
 let c=SKIN,g=.1;const d=Math.abs(x-7.5)/HALF[y];c=sh(c,1.06-d*d*.24-Math.max(0,y-16)*.012);
 if(e){if(y==e[0]-1)c=[92,70,100];else if(y==e[0]-2)c=mix(c,[126,100,132],.75);       // the heavy lid
  else if(y==e[1]+1)c=mix(c,[132,96,134],.6)}                                          // fever under the eye
 if(y>=14&&y<=17&&u>=y-13&&u<=y-12)c=sh(c,.8);                                         // under the cheekbone
 if(x==8&&y>=11&&y<=16||x==7&&y==16)c=sh(c,.82);                                       // the nose, one shadow
 if(y==19&&x>=6&&x<=9)return[94,58,84,.08];                                            // the mouth
 if(y==20&&x>=7&&x<=8)c=sh(c,.9);
 // thin cracks: one up from the left temple, one up from the right jaw
 if([[3,7],[3,6],[4,5],[4,4],[5,3],[5,5],[11,19],[12,18],[12,17],[13,16],[13,15],[12,14]].some(([a,b])=>a==x&&b==y))c=mix(c,[62,42,80],.78);
 return[...sh(c,.99+n*.02),g]};
/** Hair over the face: a parted fringe and loose strands falling past the edges. 22 wide, 32 high. */
const locks=(f,w,h,r)=>{const col=[...Array(w)].map(()=>.8+r()*.45),len=[...Array(w)].map(()=>19+Math.floor(r()*13));return(x,y)=>{const dx=Math.abs(x-10.5),part=x<12?12-x:x-11;
 if(y<9&&(dx/11.2)**2+((9-y)/9.6)**2>1)return HOLE;
 let on=y<3+part*.75+(x%3==0?1:0)&&y<12;                                               // the fringe
 if(dx>=7)on=y<len[x]||on;                                                             // the falls at the sides
 if(dx>=8&&y>15&&x%3==1)on=false;                                                      // that part into strands
 if(x==4&&y>=8&&y<23||x==18&&y>=9&&y<18)on=true;                                       // two stray ones
 if(!on)return HOLE;const c=sh(PLUM,col[x]*(y>len[x]-4?.75:1));return[...(col[x]>1.14&&y%9<5?mix(c,MAUVE,.5):c),0]}};
const tress=(f,w,h,r)=>{const len=[...Array(w)].map(()=>Math.floor(r()*h*.45)),col=[...Array(w)].map(()=>.75+r()*.5);return(x,y)=>y>=h-len[x]||y>h*.55&&x%2?HOLE:[...sh(PLUM,col[x]),0]};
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

export function fever(){const m=new Cut('fever_moth',512,512,83);
 const B=(n,p,pivot,rot)=>{m.bone(n,p,pivot,rot);return n},C=(b,from,size,mat,o)=>m.cube(b,from,size,mat,o);
 const limbm=chitin([44,28,48]),plate=chitin([58,36,62]),edge=chitin([78,54,80]);
 B('root',null,[0,0,0]);B('body','root',[0,36,0]);
 C('body',[-4.5,31,-3],[9,7,6],plate);C('body',[-3,37,-2.5],[6,6,5],limbm);
 B('chest','body',[0,42,1]);C('chest',[-4.5,42,-3.5],[9,11,7],plate);C('chest',[-1,43,-4.5],[2,9,1],edge,{name:'keel'});
 const tuft=(x,y,z,w,h,rx,rz,ry=0,bone='chest',name='collar',base=FUR)=>C(bone,[x-w/2,y-h,z-1],[w,h,2],fur(base),{rot:[rx,ry,rz],pivot:[x,y,z],name});
 for(let i=0;i<10;i++){const a=i/10*2*Math.PI+.31,x=Math.sin(a),z=Math.cos(a);tuft(x*5,55,z*4+.5,6,8,-z*36,x*36,a/rad)}
 for(let i=0;i<6;i++){const a=i/6*2*Math.PI+.52,x=Math.sin(a),z=Math.cos(a);tuft(x*2.6,56.5,z*2.4+.3,4,4,-z*30,x*30,a/rad,'chest','ruff',mix(FUR,PALE,.25))}
 for(let i=0;i<8;i++){const a=i/8*2*Math.PI,x=Math.sin(a),z=Math.cos(a);tuft(x*4.6,36,z*3.4,5,6,-z*22,x*22,a/rad,'body','hip_fur',mix(FUR,PLUM,.4))}
 for(const s of[-1,1])thorn(m,'chest',[s*6,53,2],[s*11,59,4],[s*11,67,6]);
 // a long slender neck out of the collar
 B('neck','chest',[0,53,0]);C('neck',[-1.5,52,-1.5],[3,10,3],chitin(sh(SKIN,.7)));
 // her face: narrow, on a plane of finer pixels, hair over its edges so that the head is not a box
 B('head','neck',[0,61,0]);
 const dim=(k=1)=>(f,w,h,r)=>(x,y)=>[...sh(PLUM,k*(x%2?.86:1.05)),0],fine=(b,from,size,mat,name)=>{C(b,from,size,mat,{name});m.bones.find(q=>q.name==b).cubes.at(-1).px=2};
 C('head',[-3.5,64,-4],[7,10,7],dim(.8),{name:'skull'});C('head',[-2,62,-3.8],[4,2,5],chitin(sh(SKIN,.6)),{name:'jaw_base'});
 C('head',[-4,73,-3.5],[8,2,7],dim(),{name:'cap'});C('head',[-3,74.5,-3],[6,1,6],dim(1.1),{name:'cap_top'});
 fine('head',[-4,62,-4.15],[8,12,0],face,'face');
 fine('head',[-5.5,60,-4.6],[11,16,0],locks,'fringe');
 for(const s of[-1,1]){C('head',[s*4.2,59,-3.5],[0,15,5],tress,{name:'tress',rot:[0,s*10,s*5]});C('head',[s*4.6,62,0],[0,12,4],tress,{name:'tress',rot:[0,-s*14,s*11]});
  C('head',[s*3.4-1.5,57,2.2],[3,16,1],tress,{name:'tress_back',rot:[5,0,s*8]})}
 B('mane','head',[0,73,3]);C('mane',[-6,50,4],[12,23,1],fur(mix(FUR,PALE,.3)),{rot:[9,0,0]});
 for(const s of[-1,1])C('mane',[s*5-2,54,1],[4,20,3],fur(mix(FUR,PALE,.12)),{rot:[6,0,s*7]});
 // the proboscis, coiled away behind her mouth until she breathes
 B('tongue_fine','head',[0,63,-1]);{const pt=[[0,63,-1],[0,63,-3],[0,65,-3],[0,65,-1.5],[0,64,-1.5]];for(let i=1;i<pt.length;i++)strut(m,'tongue_fine',pt[i-1],pt[i],1,limbm)}
 B('crown_fine','head',[0,74,0]);
 for(const s of[-1,1]){thorn(m,'crown_fine',[s*1.5,74,-2],[s*2.5,80,-3],[s*2,84,-2]);thorn(m,'crown_fine',[s*4,73,0],[s*7,78,0],[s*7.5,84,1]);thorn(m,'crown_fine',[s*3,73,3],[s*7,75,5],[s*10,79,7])}
 for(const s of[-1,1]){const n=B(s<0?'antenna_right':'antenna_left','head',[s*3,74,-1],[-8,0,-s*36]);
  C(n,[s<0?s*3-11:s*3-1,74,-1],[12,22,0],feather(s),{name:'antenna'})}
 // arms: long and thin, two long thorns, fur at the wrists, a dart in each palm
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*7;
  const a=B('arm_'+side,'chest',[x,50,0],[12,0,s*28]);C(a,[x-1.5,37,-1.5],[3,14,3],limbm);C(a,[x-2.5,47,-2.5],[5,4,5],edge,{name:'pauldron',rot:[0,0,s*12]});
  const f=B('forearm_'+side,a,[x,37,0],[58,0,-s*8]);C(f,[x-1.5,23,-1.5],[3,15,3],chitin([58,38,62]));
  thorn(m,f,[x+s,34,1],[x+s*4,39,5],[x+s*4,50,6]);thorn(m,f,[x+s,29,1],[x+s*4,32,5],[x+s*6,41,7]);
  for(let i=0;i<4;i++){const q=i*Math.PI/2;tuft(x+Math.sin(q)*1.6,27,Math.cos(q)*1.6,4,4,-Math.cos(q)*20,Math.sin(q)*20,q/rad,f,'wrist_fur',mix(FUR,PALE,.2))}
  const h=B('hand_'+side,f,[x,23,0],[-14,0,0]);C(h,[x-1.5,19,-1.5],[3,4,2],limbm);
  for(let i=0;i<3;i++){const dx=(i-1)*1.6;thorn(m,h,[x+dx*.7,19.5,-.5],[x+dx*1.7,14,-1.5],[x+dx*1.4,10,-3.5],pale(),1)}
  thorn(m,h,[x-s*1.5,22,-1],[x-s*3.5,19,-2.5],[x-s*2.5,16,-4],pale(),1);C(h,[x-1,19.5,-2.5],[2,3,1],glow(SICK,.9),{name:'palm'})}
 // legs: long, smooth plates, a blade from knee and heel; one knee drawn up
 for(const s of[-1,1]){const side=s<0?'right':'left',x=s*3,up=s<0?18:0;
  const t=B('leg_'+side,'body',[x,34,0],[28+up,0,s*5]);C(t,[x-2,17,-2],[4,18,4],plate);
  const k=B('shin_'+side,t,[x,18,0],[-50-up,0,0]);C(k,[x-1.5,0,-1.5],[3,19,3],limbm);C(k,[x-2,4,-2.5],[4,13,2],edge,{name:'greave'});
  thorn(m,k,[x,18,-2],[x,22,-7],[x,31,-8]);thorn(m,k,[x+s,9,1],[x+s*2,7,6],[x+s*3,-4,8]);
  const ft=B('foot_'+side,k,[x,0,0],[14,0,0]);C(ft,[x-1,-6,-1.5],[2,7,3],edge);thorn(m,ft,[x,-5,-.5],[x,-10,-2.5],[x,-17,-2.5],pale(),2)}
 // shroud of dead wing scales from the hips
 const sash=(bone,x,y,z,w,h,rot,base)=>C(bone,[x-w/2,y-h,z],[w,h,0],(f,W,H,r)=>{const len=[...Array(W)].map(()=>Math.floor(r()*H*.4));return(i,j)=>{if(j>=H-len[i]||(j>H*.4&&hash(i,j/2,W+H)>.9))return HOLE;
   const b=(j+Math.abs(i-(W>>1)))%6;let k=(.95+hash(i,j,9)*.1)*[1.25,1.06,.98,.94,.86,.72][b];if(i==0||i==W-1)return[...sh(base,1.5),0];return[...sh(base,k),0]}},{rot,pivot:[x,y,z]});
 B('shroud_front','body',[0,36,-4]);sash('shroud_front',0,37,-4,7,15,[10,0,0],BRUISE);B('shroud_front2','shroud_front',[0,22,-4]);sash('shroud_front2',0,23,-6.6,5,14,[4,0,0],PLUM);
 B('shroud_back','body',[0,36,4]);sash('shroud_back',0,37,4,10,30,[-14,0,0],PLUM);
 for(const s of[-1,1]){const n=B('shroud_'+(s<0?'right':'left'),'body',[s*5,36,0]);sash(n,s*5,37,-1,7,24,[0,90,0],BRUISE);m.bones.at(-1).cubes.at(-1).rotation=[0,s*75,-s*14]}
 // wings, three pairs
 const ROOT={fore:[3,49],hind:[3,44],veil:[3,38]},TILT={fore:4,hind:-4,veil:-6};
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
  // wings: flat panels before her. U: where the wing's length points, V: its width. x, y, z: where the root goes.
  // The fore pair crosses over in front at two depths, the hind pair lies behind it as an apron over the legs.
  const a=12*rad,out=[s*Math.cos(a),0,Math.sin(a)];
  for(const[kind,U,V,x,y,z,grow]of[['fore',[0,1,0],out,-s*2,20,s<0?-21:-16,1.15],['hind',[-s,0,0],[0,1,0],s*22,38,s<0?-9:-8,1.15],['veil',[0,-1,0],[-s,0,0],s*13,58,9,1]]){
   const inner=`wing_${kind}_${side}`,bone=m.bones.find(b=>b.name==inner),tip=m.bones.find(b=>b.name==`wing_${kind}_tip_${side}`);
   const X=U.map(v=>v*s),e=euler([X,V,cross(X,V)]).map((v,i)=>+(v-bone.rotation[i]).toFixed(2));close(inner,...e);close(tip.name,...tip.rotation.map(v=>-v));
   Q.keys[inner].p=[[0,[0,0,0]],[1,[x-bone.pivot[0],y-bone.pivot[1],z-bone.pivot[2]]]];Q.keys[inner].s=[[0,1],[1,grow]]}
  close('arm_'+side,-10,0,-s*28);close('forearm_'+side,-40,0,-s*6);close('leg_'+side,-18,0,-s*6);close('shin_'+side,30,0,0);close('antenna_'+side,80,0,s*30);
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
