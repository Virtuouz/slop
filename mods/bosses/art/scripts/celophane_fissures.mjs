// What Celophane's drafts (#392) are set in: the breaking sky with a face behind it, three ideas for the fissures her
// fists come out of, and the End's main island at true size. All in pixels, 16 to a block.
import{add,sub,mul,unit,cross,lerp,mix,h2,rng}from'./celophane_lib.mjs';
import{hash,endStone,block}from'./celophane_draw.mjs';
import{fbm,ramp,INKY,DEEP,VIOLET,LILAC,PALE,COLD,WHITE,SUN,GOLD}from'./celophane_forms.mjs';
const FL=Math.floor,TAU=2*Math.PI;
/** A flat piece in space: middle, direction of its width and height, their lengths. col(x, y) from -1 to 1. Seen from both sides. */
export const pane=(mid,U,V,w,h,col)=>{U=unit(U);V=unit(V);const a=mul(U,w/2),b=mul(V,h/2),p=(x,y)=>add(mid,add(mul(a,x),mul(b,y)));return{both:true,n:cross(U,V),p:[p(-1,1),p(1,1),p(1,-1),p(-1,-1)],col:(u,v)=>col(u*2-1,1-v*2)}};
/** The night behind things: stars and a cloud, by place. gold: an earlier time, when it was all still light. */
export const beyond=(x,y,s=0,gold=0)=>{const n=h2(FL(x),FL(y)+s*17);if(n>.985)return[...(n>.994?SUN:COLD),1];let t=(fbm(x/26+s,y/26,s)-.5)*2.1+.36;t=FL(t*10)/10;
 const c=gold?ramp([[0,[70,34,92]],[.35,[150,84,120]],[.6,[236,170,96]],[.85,[255,232,170]],[1,WHITE]],t+.18):ramp([[0,[7,5,18]],[.4,[30,18,66]],[.7,[92,48,150]],[1,[180,110,220]]],t);return[...c,1]};

// ---- the sky, a pane with a hole
/** open: how wide the hole is torn, of 1. The same seed, so that the same hole only grows. */
export function brokenSky(R,{open=.5,seed=7,n=300,z=0,y=0}={}){const r=rng(seed),S=11,ang=[...Array(S)].map((_,i)=>(i+.7*(r()-.5))*TAU/S),img=new Int8Array(n*n),J=[];
 for(let i=0;i<S;i++)J.push([.16,.34,.52,.72,.95,1.25].map(k=>{const q=k*(.78+r()*.44),a=ang[i]+(r()-.5)*.16;return[q*Math.cos(a),q*Math.sin(a)]}));
 const jag=(a,b,dep=3)=>{let L=[a,b];let bend=Math.hypot(b[0]-a[0],b[1]-a[1])*.08;for(let d=0;d<dep;d++){const o=[L[0]];for(let i=1;i<L.length;i++){const[p,q]=[L[i-1],L[i]],l=Math.hypot(q[0]-p[0],q[1]-p[1])||1,f=(r()-.5)*2*bend;o.push([(p[0]+q[0])/2-(q[1]-p[1])/l*f,(p[1]+q[1])/2+(q[0]-p[0])/l*f],q)}L=o;bend/=2}return L};
 const poly=J.flatMap((q,i)=>{const at=j=>{const k=open*(1+((j*5)%7-3)*.09),p=J[j%S],l=Math.hypot(...p[2]);return mul(p[2],k*1.05/l)};return jag(at(i),at((i+1)%S)).slice(0,-1)});
 const inside=(x,y)=>{let c=false;for(let i=0,j=poly.length-1;i<poly.length;j=i++){const[a,b]=poly[i],[d,e]=poly[j];if(b>y!=e>y&&x<(d-a)*(y-b)/(e-b)+a)c=!c}return c};
 const put=(x,y,v)=>{const X=FL((x+1)/2*n),Y=FL((y+1)/2*n);if(X>=0&&Y>=0&&X<n&&Y<n)img[Y*n+X]=Math.max(img[Y*n+X],v)},line=(L,v)=>{for(let i=1;i<L.length;i++){const l=Math.hypot(L[i][0]-L[i-1][0],L[i][1]-L[i-1][1])*n;for(let s=0;s<=l;s++)put(...lerp(L[i-1],L[i],s/l),v)}};
 for(let i=0;i<S;i++){for(let k=0;k<5;k++)line(jag(J[i][k],J[i][k+1]),k<3?3:k<4?2:1);for(let k=1;k<5;k++)if(r()<1.15-.17*k)line(jag(J[i][k],J[(i+1)%S][k]),k<3?3:2);for(let h=0;h<4;h++){const f=J[i][1+FL(r()*4)],a=Math.atan2(f[1],f[0])+(r()<.5?-1:1)*.6,l=.05+r()*.12;line(jag(f,add(f,[Math.cos(a)*l,Math.sin(a)*l])),1)}}
 // the hole, and how far each pixel is from its edge
 const hole=new Int16Array(n*n);for(let j=0;j<n;j++)for(let i=0;i<n;i++)hole[j*n+i]=inside((i+.5)/n*2-1,(j+.5)/n*2-1)?99:0;
 for(let d=1;d<8;d++)for(let j=1;j<n-1;j++)for(let i=1;i<n-1;i++)if(hole[j*n+i]==99&&[1,-1,n,-n].some(o=>hole[j*n+i+o]==d-1))hole[j*n+i]=d;
 const cr=[null,[96,108,132],[150,166,190],[222,234,250]];
 const front=pane([0,y,z],[-1,0,0],[0,1,0],2*R,2*R,(u,v)=>{const k=Math.min(n-1,FL((v+1)/2*n))*n+Math.min(n-1,FL((u+1)/2*n)),h=hole[k];if(h)return h<3?[...WHITE,1]:h<5?[120,170,196,1]:h<7?[44,72,96,1]:null;return img[k]?[...cr[img[k]],1]:null});
 const back=pane([0,y,z+R*1.6],[-1,0,0],[0,1,0],4*R,4*R,(u,v)=>{const X=u*190,Y=v*190;return beyond(X,Y,3)});
 // only what is seen through the hole: hide the night outside of it
 const veil=pane([0,y,z-.1],[-1,0,0],[0,1,0],4*R,4*R,(u,v)=>{const a=u*2,b=v*2;if(Math.abs(a)<1&&Math.abs(b)<1){const k=Math.min(n-1,FL((b+1)/2*n))*n+Math.min(n-1,FL((a+1)/2*n));if(hole[k]||img[k])return null}const g=.9+h2(FL(u*150),FL(v*150))*.2;return[17*g,13*g,24*g,1]});
 const bits=[];for(let i=0;i<13;i++){const a=r()*TAU,q=open*(.75+r()*.5),c=[Math.cos(a)*q*R,y+Math.sin(a)*q*R-R*.1,z-R*(.05+r()*.12)],w=R*(.05+r()*.1),t=[r()-.5,r()-.5,r()-.5],s=i;bits.push(pane(c,add([1,0,0],t),add([0,1,0],[t[1],0,t[0]]),w,w*(1.2+r()),shard(s)))}
 return[veil,back,front,...bits]}
/** A splinter: a triangle of night with a bright edge. */
const shard=(s,tone=[52,30,98],edge=WHITE)=>(u,v)=>{const l=-.9+h2(s,1)*.8,t=h2(s,2)*1.2-.6;// corners: (l,-1), (1,-.4..), (t,1)
 const A=[l,-1],B=[1,-.6+h2(s,3)*.7],C=[t,1],e=(p,q)=>((q[0]-p[0])*(v-p[1])-(q[1]-p[1])*(u-p[0]))/Math.hypot(q[0]-p[0],q[1]-p[1]),d=Math.min(e(A,B),e(B,C),e(C,A));if(d<0)return null;return d<.09?[...edge,1]:d<.16?[...mix(edge,LILAC,.7),1]:[...(h2(FL(u*9)+s,FL(v*9))>.95?COLD:mix(tone,[24,14,52],(v+1)/2)),1]};

// ---- three fissures. at: where it hangs, t: 0 begins, 1 just before the fist, 2 the fist is through
/** 1. Space has slipped: the air is cut in upright slices, and each shows the view from somewhere else. */
export function slip(at,t){const q=[],N=9,W=20,H=[70,150,176][t],amp=[5,20,30][t];for(let i=0;i<N;i++){const c=i-(N-1)/2,near=1-Math.abs(c)/5,h=H*(.55+.45*near)*(.85+h2(i,1)*.3),off=(h2(i,5)-.5)*2*amp,gap=t==2?Math.sign(c)*Math.max(0,3-Math.abs(c))*7:0;if(t==0&&Math.abs(c)>2)continue;
  const x=c*W*(t==0?.7:1)+gap,z=(h2(i,7)-.5)*[4,30,46][t],hz=(h2(i,9)-.5)*1.3,s=i*3.7,mid=add(at,[x,off,z]),w=W*(t==0?.62:.94);
  q.push(pane(mid,[1,0,(h2(i,3)-.5)*[0,.3,.6][t]],[0,1,0],w,h,(u,v)=>{const X=u*w/2,Y=v*h/2,e=w/2-Math.abs(X),top=h/2-Math.abs(Y);if(top<h2(FL(X/3)+i,1)*7)return null;if(e<1.4)return[...(i%2?WHITE:PALE),1];if(e<3)return[...LILAC,1];
   // a horizon that is not where it belongs, under a sky with too much light in it
   if(v<hz-.02){const k=.75+hash(FL(X/3+s*9),FL(Y/3),2)*.4;return[150*k,150*k,112*k,1]}if(v<hz+.03)return[...SUN,1];const b=beyond(X*.7+s*31,Y*.7,i);return[...mix(b.slice(0,3),VIOLET,.45),1]}))}
 if(t==2)for(const[x,w,h,o]of[[-13,16,150,8],[2,14,176,-6],[16,15,140,14]])q.push(pane(add(at,[x,o,24]),[1,0,0],[0,1,0],w,h,(u,v)=>h/2*(1-Math.abs(v))<h2(FL(u*3),x)*9?null:[...mix(WHITE,Math.abs(v)>.5?LILAC:PALE,Math.abs(v)),1]));return q}
/** 2. A wound in time: a long tear, and in it the first morning of the stars, all gold. It is torn again and again beside itself. */
export function wound(at,t){const q=[],H=[96,150,176][t],W=[7,34,62][t],edge=(v,s)=>(Math.pow(Math.max(0,1-Math.abs(v)),.75))*(.72+.28*h2(FL(v*11+20),s))+.0,lean=[.28,1,0];
 const tear=(dx,dz,k,ghost)=>pane(add(at,[dx,0,dz]),[1,0,0],lean,W*2*k,H*k,(u,v)=>{const l=edge(v,1),r=edge(v,2),d=u<0?l+u:r-u;if(Math.abs(v)>.985)return null;const px=d*W*k;if(px<0)return null;
  if(ghost)return px<2.2&&h2(FL(v*40),dx)>.25?[...mix(PALE,LILAC,ghost),1]:null;if(px<2.6)return[...WHITE,1];if(px<5)return[...SUN,1];if(px<7)return[...GOLD,1];
  // stars drawn out to arcs, as if a night were seen in one look
  const X=u*W-14,Y=v*H/2-30,R=Math.hypot(X,Y),a=Math.atan2(Y,X),lane=FL(R/2.6),s=h2(lane,5),on=((a/TAU+s*3)%1+1)%1<.24+s*.3;if(on&&s>.5)return[...(s>.8?WHITE:SUN),1];return beyond(X*.9,Y*.9,5,1)});
 if(t)for(const[i,d]of[[1,.25],[-1,.35],[2,.6],[-2,.75]])q.push(tear(i*(W*.62+6),Math.abs(i)*9,1-Math.abs(i)*.13,d));q.push(tear(0,0,1,0));return q}
/** 3. A held breath: the sky has burst here a moment from now, and its splinters hang where time stopped. */
export function held(at,t,dir=[0,-.45,-.9]){const q=[],D=unit(dir),X=unit(cross([0,1,0],D)),Y=cross(D,X),N=[9,30,40][t];for(let i=0;i<N;i++){const a=i*2.399,ring=Math.sqrt((i+1)/N),r=[14,66,92][t]*(ring*.75+.25)+(t==2?16:0),out=[2,18,46][t]*(1.1-ring)*(.4+h2(i,3)),c=add(at,add(add(mul(X,Math.cos(a)*r),mul(Y,Math.sin(a)*r)),mul(D,out))),away=unit(add(add(mul(X,Math.cos(a)),mul(Y,Math.sin(a))),mul(D,.5+h2(i,6)))),s=[10,17,21][t]*(.6+h2(i,8)*.9);
  q.push(pane(c,add(cross(away,D),mul(X,.2)),away,s,s*(1.6+h2(i,9)*1.3),shard(i,i%3?[52,30,98]:[98,58,160],i%4?WHITE:SUN)))}
 const R=[12,22,46][t],saw=a=>{const v=((a/TAU*9+20)%1+1)%1;return Math.abs(v-.5)*2};q.push(pane(add(at,mul(D,-6)),X,Y,R*2,R*2,(u,v)=>{const d=Math.hypot(u,v),a=Math.atan2(v,u),k=FL((a/TAU+1)*9+.5),e=.5+.5*saw(a)*(.55+.45*h2(k,t));if(d>e)return null;if(d>e-.13)return[...WHITE,1];return t<2?[...mix(WHITE,LILAC,d),1]:beyond(u*40,v*40,8)}));return q}
/** Where it will strike: the ground glows in a ring that closes. */
export const mark=(at,r,t)=>[pane([at[0],.6,at[2]],[1,0,0],[0,0,1],r*2,r*2,(u,v)=>{const X=FL(u*r/2)*2/r,Y=FL(v*r/2)*2/r,d=Math.hypot(X,Y),a=Math.atan2(Y,X);if(d>1)return null;if(d>.9)return[...SUN,1];const k=Math.abs(((a/TAU*7+d*.6+Math.sin(d*9)*.12)%1+1)%1-.5);if(k<.05+.02*t&&d<.45+.3*t)return[...(d<.4?WHITE:PALE),1];return d<.3*t?[...LILAC,1]:null})];

// ==== the Wound, as chosen ====
/** Steps: 0 the first sign, 1 open, 2 the fist is through, 3 it closes. mid: its middle, U and V: its width and height, k: its size.
 *  Eleven to twelve blocks long from the first moment on, so that it is seen from 40 blocks. N points away from it, the ghosts stand off along it. */
export function tear(mid,t,{U=[1,0,0],V=[.24,1,0],k=1,seed=1}={}){const q=[],L=[186,196,206,176][t]*k,W=[13,36,62,8][t]*k,N=cross(unit(U),unit(V)),edge=(v,s)=>Math.pow(Math.max(0,1-Math.abs(v)),.8)*(.74+.26*h2(FL(v*13+20),s+seed));
 const one=(off,out,g,ghost)=>pane(add(mid,add(mul(unit(U),off),mul(N,-out))),U,V,W*2*g,L*g,(u,v)=>{const l=edge(v,1),r=edge(v,2),d=u<0?l+u:r-u,px=d*W*g/k;if(px<0||Math.abs(v)>.985)return null;
  if(ghost)return px<2.6&&h2(FL(v*40),off)>.2?[...mix(PALE,LILAC,ghost),1]:null;
  if(t==3){const s=h2(FL(v*26),seed);return s<.3?null:s>.8?[...WHITE,1]:px<3?[...GOLD,1]:[...SUN,1]}
  if(px<3)return[...WHITE,1];if(px<6)return[...SUN,1];if(px<8.5)return[...(t?GOLD:WHITE),1];if(t==0)return[...WHITE,1];
  const X=u*W/k-14,Y=v*L/2/k-30,R=Math.hypot(X,Y),a=Math.atan2(Y,X),lane=FL(R/2.6),s=h2(lane,5),on=((a/TAU+s*3)%1+1)%1<.24+s*.3;if(on&&s>.5)return[...(s>.8?WHITE:SUN),1];return beyond(X*.9,Y*.9,5,1)});
 const G=t==0?[[1,.45],[-1,.6]]:t==3?[[1,.8],[-1,.8]]:[[1,.25],[-1,.35],[2,.6],[-2,.75]];for(const[i,d]of G)q.push(one(i*(W*.62+(t==0?16:8)*k),-Math.abs(i)*9*k,1-Math.abs(i)*.13,d));q.push(one(0,0,1,0));
 // the first sign is a flash: a star of four rays, wider than the tear
 if(t==0)q.push(pane(add(mid,mul(N,2)),U,cross(N,unit(U)),150*k,150*k,(u,v)=>{const a=Math.abs(u),b=Math.abs(v),d=Math.sqrt(a)+Math.sqrt(b);return d>1.04?null:[...(d<.8?WHITE:d<.94?SUN:LILAC),1]}));
 return q}
/** What it does to the ground: gold light that falls from it, the ring that shuts, and a low curtain of light on the ring, which is seen from far where the ring itself is only a line. */
export function strike([X,,Z],r,t,{k=1,curtain=true}={}){const q=[],R=r*4.2,power=[.5,.75,.9,.22][t];
 q.push(pane([X,.35,Z],[1,0,0],[0,0,1],R*2,R*2,(u,v)=>{const d=Math.hypot(u,v);if(d>1)return null;const x=X+u*R,z=Z+v*R,a=power*Math.pow(1-d,1.7),e=FL(a*14+h2(FL(x/4),FL(z/4)))/14;return e<=0?null:[...mix(endStone(x,z),SUN,Math.min(1,e)),1]}));
 q.push(pane([X,.7,Z],[1,0,0],[0,0,1],r*2,r*2,(u,v)=>{const d=Math.hypot(u,v),a=Math.atan2(v,u);if(d>1)return null;if(t==3)return d>.9&&h2(FL(a*9),3)>.5?[...GOLD,1]:Math.abs(((a/TAU*7+d*.6)%1+1)%1-.5)<.04&&d<.7?[...DEEP,1]:null;
  if(d>.86)return[...(d>.95?WHITE:SUN),1];const shut=[.74,.42,0][t];if(Math.abs(d-shut)<.045)return[...WHITE,1];if(d>shut&&(FL(a/TAU*48+100)%2||d<shut+.12))return[...mix(LILAC,SUN,(d-shut)*.8),1];const c=Math.abs(((a/TAU*7+d*.6+Math.sin(d*9)*.12)%1+1)%1-.5);return c<.05&&d<shut?[...PALE,1]:null}));
 if(curtain&&t<3){const n=20,h=[22,34,16][t]*k;for(let i=0;i<n;i++){const a=(i+.5)/n*TAU,w=TAU*r/n*1.02;q.push(pane([X+Math.cos(a)*r,h/2,Z+Math.sin(a)*r],[-Math.sin(a),0,Math.cos(a)],[0,1,0],w,h,(u,v)=>{const y=(v+1)/2,s=h2(FL((u+1)*w/5)+i*9,FL(y*h/3));return y<.14?[...WHITE,1]:s>y*1.15+.12?[...mix(SUN,GOLD,y),1]:null}))}}
 return q}

// ---- the End's main island at true size
const edge=a=>97+7*Math.sin(a*3+1)+5*Math.sin(a*7+2)+3*Math.sin(a*13);
export const height=(x,z)=>{const r=Math.hypot(x,z)/edge(Math.atan2(z,x));return r>=1?null:Math.round((1-Math.pow(r,4)*1)*0+(-13*Math.pow(r,3.2))+(fbm(x/24+9,z/24,1)-.5)*7*Math.min(1,r*2.4))};
/** lost(x, z): true where the island is gone. In blocks: 0 is the ground at the middle. */
export function island({lost=()=>false,step=3,ground=true,towers=true}={}){const q=[],B=16,top=(x,z)=>lost(x,z)?null:height(x,z),deep=(x,z)=>{const r=Math.hypot(x,z)/edge(Math.atan2(z,x));return-16-34*Math.pow(1-r*r,.6)*(.75+fbm(x/16,z/16,7)*.6)};
 if(ground)for(let x=-117;x<117;x+=step)for(let z=-117;z<117;z+=step){const cx=x+step/2,cz=z+step/2,h=top(cx,cz);if(h==null)continue;const d=deep(cx,cz),p=(a,y,b)=>[a*B,y*B,b*B],s=step;
  q.push({n:[0,1,0],p:[p(x+s,h,z+s),p(x,h,z+s),p(x,h,z),p(x+s,h,z)],col:(u,v)=>endStone((x+s-u*s)*B,(z+s-v*s)*B)});
  q.push({n:[0,-1,0],p:[p(x+s,d,z),p(x,d,z),p(x,d,z+s),p(x+s,d,z+s)],col:(u,v)=>endStone((x+u*s)*B,(z+v*s)*B)});
  for(const[dx,dz,a,b,n]of[[0,-s,[x+s,z],[x,z],[0,0,-1]],[0,s,[x,z+s],[x+s,z+s],[0,0,1]],[s,0,[x+s,z+s],[x+s,z],[1,0,0]],[-s,0,[x,z],[x,z+s],[-1,0,0]]]){const o=top(cx+dx,cz+dz),wall=(hi,lo)=>{if(hi<=lo)return;q.push({n,p:[p(a[0],hi,a[1]),p(b[0],hi,b[1]),p(b[0],lo,b[1]),p(a[0],lo,a[1])],col:(u,v)=>endStone((a[0]+a[1]+u*s)*B,(hi-v*(hi-lo))*B)})};
   if(o==null)wall(h,d);else{wall(h,o);const od=deep(cx+dx,cz+dz);if(od>d)wall(od,d)}}}
 // the ten towers: 42 blocks from the middle, tops at y 76 to 103, over ground at about y 63
 const order=[4,8,1,6,0,9,3,7,2,5],ob=(x,y)=>{const n=hash(FL(x/2),FL(y/2),4);return n>.86?[58,38,88]:n>.4?[22,16,34]:[15,11,24]};
 if(towers)order.forEach((k,i)=>{const a=2*(-Math.PI+Math.PI/10*i),x=Math.floor(42*Math.cos(a)),z=Math.floor(42*Math.sin(a)),r=2+FL(k/3),t=13+k*3;if(lost(x,z))return;q.push(...block([(x-r)*B,-6*B,(z-r)*B],[(x+r+1)*B,t*B,(z+r+1)*B],ob))});
 if(ground&&!lost(0,0))q.push(...block([-3*B,-B,-3*B],[3*B,1*B,3*B],(x,y)=>{const n=hash(FL(x/2),FL(y/2),6);return[70+n*40,70+n*40,74+n*40]}),...block([-B/2,B,-B/2],[B/2,4*B,B/2],(x,y)=>{const n=hash(FL(x/2),FL(y/2),6);return[70+n*40,70+n*40,74+n*40]}));
 return q}
/** The side that breaks (x beyond rim(z)), on its way down: pieces that tilt and sink, each tower with the ground it stood on. */
export function falling(rim,B=16){const q=[],turn=(quads,c,rx,rz,drop)=>{const C=Math.cos,S=Math.sin,f=v=>{let[x,y,z]=v;[x,y]=[x*C(rz)-y*S(rz),x*S(rz)+y*C(rz)];[y,z]=[y*C(rx)-z*S(rx),y*S(rx)+z*C(rx)];return[x,y,z]};for(const k of quads)q.push({...k,n:f(k.n),p:k.p.map(p=>add(add(f(sub(p,c)),c),drop))})};
 const cut=[-125,-52,-14,22,58,125];for(let i=0;i<5;i++){const out=(x,z)=>!(x>rim(z)&&z+6*Math.sin(x/6)>=cut[i]&&z+6*Math.sin(x/6)<cut[i+1]),mid=[64*B,-8*B,(Math.max(-90,cut[i])+Math.min(90,cut[i+1]))/2*B],a=[.16,-.1,.13,-.15,.2][i],b=[-.3,-.42,-.55,-.4,-.25][i],d=[16,22,34,26,14][i];
  turn(island({lost:out,towers:false}),mid,a,b,[(9+i%2*7)*B,-d*B,[-9,-4,0,5,10][i]*B]);const T=island({lost:out,ground:false});if(T.length)turn(T,[44*B,0,mid[2]],a*.6-.1,b*.4-.38,[6*B,-d*.3*B,0])}
 // the break itself glows, gold at the top and violet farther down
 for(let z=-105;z<105;z+=3){const x=rim(z+1.5),h=height(x-2,z+1.5);if(h==null)continue;const X=(Math.ceil((x-1.5)/3)*3+.05)*B;q.push(pane([X,(h-6)*B,(z+1.5)*B],[0,0,1],[0,1,0],3*B,12*B,(u,v)=>{const y=(1-v)/2,n=h2(FL((u+1)*6)+z,FL(y*26));return n<y*1.05-.05?null:y<.1?[...WHITE,1]:[...(y<.45?mix(SUN,GOLD,y*2):mix(GOLD,VIOLET,(y-.45)*1.8)),1]}))}
 // what breaks off along the edge
 for(let i=0;i<46;i++){const z=-96+i*4.2,h=height(rim(z)+4,z);if(h==null)continue;const s=(1+h2(i,2)*3)*B,x=(rim(z)+1+h2(i,4)*9)*B,y=(h+(h2(i,5)-.35)*15)*B;q.push(...block([x,y,z*B],[x+s,y+s*.8,z*B+s],(X,Y)=>endStone(X+i*40,Y)))}
 return q}
