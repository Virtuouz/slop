// Aveline's materials: pale steel that burns to ash, quilted cloth, the banner, and what grows on her. A painter is (face, w, h, rng, cube) => (x, y) => [r, g, b, glow] or null for a hole.
import{FACES,rng}from'../../../mob-affixes/art/scripts/lib.mjs';
export const cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),sh=(c,k)=>c.map(v=>v*k);
/** RIM is the colour of texels along the banner's burned edge. It gives no light by itself: a pass of its own
 * lets a dull glow wander through them. */
export const TEAL=[92,230,208],RIM=[84,44,37],SOOT=[34,29,34];
const hash=(x,y,s)=>{let t=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(s|0,1442695041)|0;t=Math.imul(t^t>>>13,1274126177);return((t^t>>>16)>>>0)/4294967296};
/** Smooth waves without a grid, for ragged outlines. */
export const wob=(x,y,s)=>{const X=Math.floor(x),Y=Math.floor(y),u=x-X,v=y-Y,k=t=>t*t*(3-2*t),a=k(u),b=k(v);return(hash(X,Y,s)*(1-a)+hash(X+1,Y,s)*a)*(1-b)+(hash(X,Y+1,s)*(1-a)+hash(X+1,Y+1,s)*a)*b};
const ramp=(R,t)=>{t=cl(t)*(R.length-1);const i=Math.min(R.length-2,Math.floor(t));return mix(R[i],R[i+1],t-i)};
/** Branching cracks from the rim inward: 0 none, 1 thin end, 2 main run, in a w by h grid. */
const cracks=(w,h,seed,n)=>{const g=new Uint8Array(w*h),r=rng(seed*977+13),put=(x,y,v)=>{x|=0;y|=0;if(x>=0&&y>=0&&x<w&&y<h)g[y*w+x]=Math.max(g[y*w+x],v)};
 const run=(x,y,a,l,v,deep)=>{let bend=0;for(let k=0;k<l;k++){put(x,y,k<l*.55?v:1);if(k%4==0)bend=(r()-.5)*1.5;x+=Math.cos(a+bend)*.9;y+=Math.sin(a+bend)*.9;if(deep&&k>3&&r()<.16)run(x,y,a+(r()<.5?-1:1)*(.7+r()*.5),l*.45*(.5+r()*.6),1,deep-1)}};
 for(let i=0;i<n;i++){const side=Math.floor(r()*4),x=side==1?w-1:side==3?0:r()*w,y=side==0?0:side==2?h-1:r()*h;run(x,y,Math.atan2(h*(.3+r()*.4)-y,w*(.3+r()*.4)-x),Math.max(w,h)*(.55+r()*.5),2,2)}return g};
// ---- pale steel: warm light on top, cool blue-violet shade below, never plain gray
const STEEL=[[62,70,92],[98,112,136],[146,160,176],[192,200,202],[224,222,210],[250,246,230]],TINT=[[214,182,120],[168,112,128],[96,92,150],[70,104,140]],ASH=[[128,120,119],[156,148,144],[182,174,168],[110,102,104]];
/** Outline of a plate as (u, v) in 0..1, v downward. */
export const SHAPE={full:()=>true,leaf:(u,v)=>Math.abs(u-.5)<.5*Math.min(1,Math.sqrt(cl((1-v)*2.1)))+.02&&(v>.12||Math.abs(u-.5)<.3+v*1.7),
 dome:(u,v)=>v>.3||Math.hypot((u-.5)/.5,(v-.3)/.34)<1.02,spire:(u,v)=>Math.abs(u-.5)<Math.min(.5*Math.sqrt(cl(v*1.55+.03)),.34+.9*(1-v)),taper:(u,v)=>Math.abs(u-.5)<.5*(1-.42*v),cap:(u,v)=>Math.hypot((u-.5)/.52,(v-.55)/.57)<1,wall:(u,v)=>v>.5*Math.pow(Math.abs(u-.42)/.58,2.2),
 scale:(u,v)=>v<.55||Math.abs(u-.5)<.5*Math.sqrt(cl((1-v)/.45))+.03,
 horn:(u,v)=>u>.5-(.5*(v*1.1+.12))-.12*(1-v)&&u<.5+(.5*(v*1.1+.05)),wing:(u,v)=>v>.55*(u*u)&&v<1-.35*(1-u)*(1-u),
 point:(u,v)=>Math.abs(u-.5)<.5*cl((1-v)*1.5+.06),shard:(u,v)=>v>.25*u+.1*Math.sin(u*11)&&v<.98-.5*Math.abs(u-.35)&&u>.04+.2*Math.max(0,v-.5)};
/** seed; ash: how much has burned, 0 to 1; from: where the fire ate in ('down','up','left','right'); shape; band: an
 * etched row of ash leaves; n: number of cracks; glow: teal light in the cracks. */
export const steel=({seed=1,ash=.12,from='down',shape='full',band=false,n=1,glow=.5,k=1,sign=false}={})=>(f,w,h,r,c)=>{
 const S=SHAPE[shape],thin=c.size.indexOf(Math.min(...c.size)),main={0:['east','west'],1:['up','down'],2:['north','south']}[thin].includes(f);
 const inn=(x,y)=>x>=0&&y>=0&&x<w&&y<h&&S((x+.5)/w,(y+.5)/h);
 if(!main){// the narrow sides follow the outline: nothing where the corner is cut away
  const wide=f=='up'||f=='down';return(x,y)=>{const u=wide?(w>1&&w>=h?(x+.5)/w:(y+.5)/h):f=='east'||f=='west'||w<=h?.0:.5,v=wide?(f=='up'?.02:.98):(y+.5)/h,ok=wide?S(u,v):S(.01,v)||S(.99,v);if(!ok||shape=='shard'||f=='down'&&/scale|leaf|point|cap|taper/.test(shape)||f=='up'&&/spire|dome|cap|wall|horn/.test(shape))return null;const W=c.size[thin==0?2:0]*4,H_=c.size[thin==1?2:1]*4,us=wide?u:.5,p={down:v,up:1-v,left:1-us,right:us,all:.5}[from];if((p+(wob((wide?us*W:(f=='east'||f=='north'?W:0))*.2,v*H_*.2,seed)-.5)*.62-(1-ash*1.12))*Math.max(W,H_)>5)return null;const b=f=='up'?1.12:f=='down'?.5:.8;return[...sh(ash>.6?[150,142,138]:[206,206,200],b*k),0]}}
 const crk=n?cracks(w,h,seed+(f.charCodeAt(0)&7),w*h<260?0:1):new Uint8Array(w*h),back=f=='south'&&0;
 const g=(x,y)=>{const u=(x+.5)/w,v=(y+.5)/h,p={down:v,up:1-v,left:1-u,right:u,all:.5}[from];return p+(wob(x*.2,y*.2,seed)-.5)*.62+(wob(x*.5,y*.5,seed+5)-.5)*.045};
 return(x,y)=>{if(!inn(x,y))return null;const u=(x+.5)/w,v=(y+.5)/h,q=(g(x,y)-(1-ash*1.12))*Math.max(w,h);          // q: texels past the burnt line
  let rim=9;for(let d=1;d<4&&rim==9;d++)if(!inn(x-d,y)||!inn(x+d,y)||!inn(x,y-d)||!inn(x,y+d))rim=d;
  if(q>9)return null;
  if(q>7.8)return[...(wob(x*.25,y*.25,seed+2)>.62?RIM:SOOT),0];
  if(q>6)return[...sh(SOOT,1.25+.25*((x+y)%2)),0];
  const ck=crk[y*w+x];
  if(ck==2)return glow&&wob(x*.13,y*.13,seed+3)>1-glow*.75?[...TEAL,.95]:[34,34,46,0];
  if(q>0){// ash: thin gray layers that lift one over the other
   const lay=q<2?2:q<4.5?1:0;return[...sh(ASH[lay],k*(1.04-v*.1)*(rim==1?1.12:1)),0]}
  // fluted steel: soft ridges that run together at the top
  const fl=Math.sin((u-.5)*(5.5+v*3.5)*Math.PI/1.15+Math.PI/2);let t=.86-.30*v+.06*fl-.16*Math.abs(u-.42);
  if(rim==1)t=v<.5||u<.2?1:.74;else if(rim==2)t-=.2;else if(band&&(rim==3||y==h-5||y==4)){}
  let col=ramp(STEEL,t*k);
  if(band){const row=y-Math.round(h*.16);if(row>=0&&row<4&&rim>2)col=ramp(STEEL,row==0||row==3?.3:x%4==1&&row==1||x%4==3&&row==2?.42:.95)}
  if(sign&&main){const s=signAt((x-w/2)/1+8.5,(y-3));if(s)col=s==2?[150,52,54]:[94,54,62]}
  if(q>-3)col=mix(col,TINT[q>-1.5?0:2],.3);                                  // colours that heat leaves in steel
  if(ck==1)col=sh(col,.52);else if(x>0&&crk[y*w+x-1]==2)col=mix(col,[255,252,240],.5);
  if(f=='down')col=sh(col,.6);return[...col,0]}};

// ---- the sign of her realm: the high seat of the ashen throne, empty, one post burned shorter, an ember where the
// ruler should sit. 17 wide, 20 tall.
export const SIGN=[
 '....##...........',
 '...####......#...',
 '....##..###..##..',
 '....##.#####.##..',
 '....####...####..',
 '....##.......##..',
 '....##...o...##..',
 '....##..oo...##..',
 '....##..ooo..##..',
 '....##.ooooo.##..',
 '....##.oo.oo.##..',
 '....##..ooo..##..',
 '.#####.......####',
 '.#####.......####',
 '.##.##.......#.##',
 '.################',
 '.################',
 '..###.........##.',
 '..##..........##.',
 '.####........####'];
export const signAt=(x,y)=>{const c=SIGN[Math.floor(y)]?.[Math.floor(x)];return c=='#'?1:c=='o'?2:0};
/** The banner as one painted cloth. X across in units from its middle (- is her left), Y down in units; B: {w0,w1,len,
 * burn(X,Y) in units past the fire line, fork}. */
export const MADDER=[[58,18,30],[92,26,38],[132,38,46],[166,56,56],[192,84,72]];
export const cloth=(at,B)=>(f,w,h,r,c)=>(x,y)=>{if(f!='north'&&f!='south')return null;const i=f=='north'?w-1-x:x,[X,Y]=at((i+.5)/w,(y+.5)/h);  // seen from either side it is one cloth
 const half=B.half(Y);if(Math.abs(X-(B.mid?.(Y)||0))>half)return null;const q=B.burn(X,Y);if(q>0)return null;
 if(q>-.55)return wob(X*.8,Y*.8,7)>.55?[...RIM,0]:[...SOOT,0];if(q>-1.7)return[...sh(SOOT,1+((x+y)%2)*.12),0];
 const e=half-Math.abs(X-(B.mid?.(Y)||0)),fold=Math.sin(X*1.05+Math.sin(Y*.13)*1.6)*.5+Math.sin(X*.43+1+Y*.05)*.5;let t=.56+.26*fold-(f=='north'?.1:0)+(y%2?.025:0);let col=ramp(MADDER,t);
 if(e<.6)col=ramp([[120,104,92],[206,192,168],[232,222,200]],t);else if(e<1.15)col=sh(col,.62);else if(e<1.65)col=ramp([[104,90,82],[186,170,148],[214,202,180]],t);
 const s=signAt(((X-(B.sx||0))*(f=='north'?-1:1))*B.k+8.5,(B.rise?B.rise-Y:Y-B.top)*B.k);                                       // always the right way round
 if(s==1)col=ramp([[128,112,100],[222,210,186],[246,238,216]],t+.18);if(s==2)return[...ramp([[120,74,44],[190,128,70],[226,176,106]],t+.12),0];
 if(q>-5)col=mix(col,[48,28,30],cl((q+5)/3.3)*.85);return[...col,0]};

// ---- cloth, leather, growth, skin, hair
/** Quilted dark cloth: channels with a sewn line between them and a lit back on each. */
export const quilt=(base=[66,62,84],{across=false,step=5,hem=0,seed=1}={})=>(f,w,h,r,c)=>{const cut=[...Array(w)].map((_,i)=>hem?Math.abs(((i+seed)%8)-3.5)*hem+wob(i*.6,3,seed)*hem*2:0);
 return(x,y)=>{if(f=='up')return[...sh(base,1.25),0];if(f=='down')return[...sh(base,.5),0];if(y>=h-cut[x])return null;
  const a=across?y:f=='south'||f=='west'?w-1-x:x,b=across?x:y,m=((a+(across?0:(w%step>>1)))%step+step)%step;let k=[.7,.94,1.2,1.1,.9][Math.floor(m*5/step)];if(m==0&&b%4==1)k=1.2;
  if(!across)k*=1.1-Math.abs((x+.5)/w-.45)*.45;else k*=1.12-Math.abs((x+.5)/w-.4)*.5;k*=1.04-.1*y/h;if(hem&&y>=h-cut[x]-1)return[...sh([150,136,140],1),0];
  let col=sh(base,k);if(hem&&y>h*.55)col=mix(col,SOOT,(y/h-.55)*1.3);return[...col,0]}};
export const leather=(base=[104,72,56])=>(f,w,h)=>(x,y)=>{let k=1.12-.3*y/h;if(y==0)k=1.45;else if(y==h-1)k=.6;else if(h>3&&y==1&&x%3==0)k=1.75;if(f=='down')k*=.6;return[...sh(base,k),0]};
export const pale=(k=1)=>(f,w,h)=>(x,y)=>[...sh(ramp(STEEL,.9-.4*(y/h)-(x==w-1&&w>2?.25:0)+(y==0?.2:0)),k*(f=='down'?.6:1)),0];
/** Black growth: ridges that twist up the limb like bark, a gray lit back, thin branching splits with cold light. */
export const growth=({seed=1,light=.3,ragged=0,n=1}={})=>(f,w,h,r,c)=>{const crk=w>3&&h>5?cracks(w,h,seed+f.charCodeAt(0),n):null,cut=[...Array(w)].map((_,i)=>ragged?wob(i*.8,1,seed)*h*ragged:0);
 return(x,y)=>{if(ragged&&y>=h-cut[x])return null;const t=(((x+y*.42+Math.sin(y*.5+seed)*1.6)%6)+6)%6;let col=t<1?[88,80,98]:t<2?[68,60,78]:t<4?[48,42,56]:[34,30,40];
  col=sh(col,1.1-Math.abs((x+.5)/w-.38)*.5);const k=crk?.[y*w+x];if(k==2)return wob(x*.12,y*.12,seed)>1-light?[...mix(TEAL,[210,255,246],(x+y)%3?0:.35),1]:[14,12,18,0];if(k==1&&t<4)col=sh(col,.55);
  if(f=='up')col=sh(col,1.25);if(f=='down')col=sh(col,.62);return[...col,0]}};
/** Horn: dark at the root, bone-pale at the point (down), with a long lit ridge and growth rings. */
export const horn=(a=0,b=1,{flip=false}={})=>(f,w,h)=>(x,y)=>{const v=flip?1-(y+.5)/h:(y+.5)/h,t=a+(b-a)*v;let col=mix([44,37,50],[214,200,186],cl(t*1.35-.3));if(x==0||w>2&&x==1)col=mix(col,[236,226,214],.32);if(x==w-1&&w>1)col=sh(col,.7);if((y+(x>>1))%5==0)col=sh(col,.74);if(f=='down')col=sh(col,.6);return[...col,0]};
/** Burnt out: only light. */
export const hollow=(f,w,h)=>(x,y)=>{const e=Math.hypot((x+.5)/w-.5,((y+.5)/h-.5)*.9)*2;if(Math.abs(x-w*.5-Math.sin(y*1.1)*1.2)<.6&&y>h*.45&&e<.8)return[...SOOT,0];return[...mix([228,255,250],[44,150,142],cl(e*1.05)),1]};
/** An outline of her body: rows of [height, half breadth, depth to the front, depth to the back]. */
export const outline=K=>y=>{let i=K.findIndex(k=>k[0]>=y);if(i<=0)return(i<0?K.at(-1):K[0]).slice(1);const a=K[i-1],b=K[i],t=(y-a[0])/(b[0]-a[0]),s=t*t*(3-2*t)*.5+t*.5;return[1,2,3].map(j=>a[j]+(b[j]-a[j])*s)};
const place=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(...p,f)}};
/** Cloth sewn to a figure: its channels follow the outline and draw together at the waist. cx: the middle of the limb.
 * kind: coat, sleeve, trousers, boot or growth. */
export const fitted=(O,kind,cx=0)=>place((x,y,z,f)=>{const[hw,fr,bk]=O(y),X=(x-cx)/hw,Z=z<0?z/fr:z/bk,a=Math.atan2(X,-Z),side=Math.abs(a)/Math.PI;   // a runs round her from the front
 let k=1.2-side*.45+(X>0?.05:-.05);if(f=='up')k*=1.1;if(f=='down')k*=.6;
 if(kind=='growth'){const t=(((a*1.45+Math.sin(y*.22+a)*.75+y*.05)%2)+2)%2,c=t<.28?[92,84,104]:t<1.15?[64,57,76]:[51,45,61];
  // a long light down the front of each limb and dark flanks: her figure is read from these, not from single strands
  return[...sh(c,k*(Math.abs(a+.35)<.42?1.22:side>.42&&side<.62?.74:1)),0]}
 if(kind=='boot')return[...sh([84,68,72],k*(((y%3)+3)%3<.5?.82:1)),0];
 let c=kind=='trousers'?[60,56,74]:[70,66,88];
 if(kind=='coat'){const n=9,u=(((a/Math.PI*n+.5)%1)+1)%1;k*=u<.14?(Math.floor(y*2)%4==0?.95:.7):u<.5?1.1:.98;if(f=='north'&&Math.abs(x-cx-.25)<.26){const b=(y-29.5)/1.5;if(b>0&&b<4.4&&b%1<.34)return[214,212,204,0];k*=.62}}
 else{const v=((y*.5+Math.abs(a)*.12)%1+1)%1;k*=v<.2?.78:v<.55?1.1:1}
 return[...sh(c,k),0]});
export const SKIN=[238,220,212];
export const HAIR=[[58,104,120],[92,150,162],[142,198,200],[184,224,220],[220,246,240]];
/** Strands that run down; end 0..1 how much of the lower part frays away; from/to: place along the whole lock. */
export const strands=({seed=1,fray=0,from=0,to=1,glow=0,k=0,dark=0}={})=>(f,w,h)=>{const col=[...Array(w)].map((_,i)=>[.74,.54,.64,.86,.38,.68,.54,.78,.32][(i*4+seed+(f.charCodeAt(0)))%9]),len=[...Array(w)].map((_,i)=>h*(1-fray*(.15+.85*hash(i,1,seed))*(i%3==1?1:.6)-fray*Math.abs((i+.5)/w-.5)*.6));
 return(x,y)=>{if(f=='up'||f=='down'){return fray?null:[...ramp(HAIR,f=='up'?.66+.1*(x%3):.2),0]}if(y>=len[x])return null;const s=from+(to-from)*(y+.5)/h,sway=Math.round(Math.sin(y*.16+seed)*.8),i=cl(x+sway,0,w-1);
  let t=col[i]+k-.12*Math.abs((x+.5)/w-.45)*2;if(y<2&&!from)t-=.2;let c=ramp(HAIR,t);if(dark&&s>1-dark+hash(i,4,seed)*.25)c=(i%4==1)&&(y>>2)%3==1?TEAL:mix([40,34,48],[92,86,106],t);else if(s>.7)c=mix(c,[60,206,196],(s-.7)*1.6);return[...c,0]}};

/** Four fingers on one box: grooves between them, and each as long as a finger is (len 0..1 of the box). */
export const fingers=(base,len=[1,1,1,1])=>(f,w,h,r,c)=>{const m=base(f,w,h,r,c),flat=f=='up'||f=='down';return(x,y)=>{
 if(f=='north'||f=='south'){const l=len[f=='north'?0:3];return y>=h*l?null:m(x,y)}
 const q=(flat?(f=='up'?h-1-y:y):f=='east'?w-1-x:x)/(flat?h:w)*4,i=Math.min(3,Math.floor(q));if(!flat&&y>=h*len[i])return null;const[R,G,B,g]=m(x,y);
 return[...sh([R,G,B],q-i<.26&&i?.55:q-i>.7?.88:1.04),g]}};
