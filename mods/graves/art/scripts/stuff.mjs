// Materials and wares the three merchants share. A material is (face, w, h, random, cube) => (x, y) => [r, g, b, glow] or null.
import{Fig,FACES,cl,sh,mix,noise,hash}from'./lib.mjs';
const fl=Math.floor,D=Math.PI/180;
export const dim=(c,f)=>f=='down'?sh(c,.58):f=='up'?sh(c,1.12):c;
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],unit=v=>{const l=Math.hypot(...v)||1;return v.map(q=>q/l)},dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
/** A board from a to b (its texture runs from b, the top, to a) whose front looks toward `face`. */
export function plank(m,bone,a,b,w,d,mat,o={}){const v=b.map((q,i)=>q-a[i]),L=Math.hypot(...v),y=unit(v);let f=o.face||[0,0,-1];if(Math.abs(dot(unit(f),y))>.98)f=[0,1,.01];const k=dot(f,y),z=unit(f.map((q,i)=>-(q-k*y[i]))),x=cross(y,z);
 const by=Math.asin(cl(-x[2],-1,1)),ax=Math.atan2(y[2],z[2]),cz=Math.atan2(x[1],x[0]),c=a.map((q,i)=>(q+b[i])/2),H=L+(o.over??.5);return m.cube(bone,[c[0]-w/2,c[1]-H/2,c[2]-d/2],[w,H,d],mat,{...o,pivot:c,rot:[ax/D,by/D,cz/D]})}
/** A chain of boards through points, thinner to the end. */
export const run=(m,bone,P,w,d,mat,o={})=>P.slice(1).forEach((p,i)=>{const k=o.thin?1-(1-o.thin)*i/Math.max(1,P.length-2):1;plank(m,bone,p,P[i],w*k,d*k,typeof mat=='function'&&mat.length<2?mat(i):mat,o)});
/** Panels of cloth hanging all round: from an oval at y1 to a wider one at y0. */
export const skirt=(m,bone,n,[x1,z1,y1],[x0,z0,y0],mat,o={})=>{for(let i=0;i<n;i++){const a=(i+(o.turn??.5))/n*Math.PI*2,s=Math.sin(a),c=-Math.cos(a);if(o.skip?.(a))continue;const low=y0+(o.rag?hash(i,n)*o.rag:0),cx=o.cx||0,cz=o.cz||0,back=o.train?Math.max(0,c)**2*o.train:0;
 plank(m,bone,[cx+s*x0,low,cz+c*z0+back],[cx+s*x1,y1,cz+c*z1],2*Math.PI*Math.hypot(x0*c,z0*s)/n*1.13+.4,o.d||.7,mat,{face:[s/x0,.12,c/z0],over:.2})}};
/** Folds of uneven width, each lit on one side and dark in its hollow. */
const folds=(w,r)=>{const out=[];while(out.length<w){const n=2+fl(r()*3.4),a=1.12+r()*.24,b=.66+r()*.2;for(let i=0;i<n;i++)out.push(a+(b-a)*(i/(n-1))**1.3)}return out};
/** Cloth in long folds. wy: [low, high], heights between which it goes from soaked to dry. hem: how torn its lower end is, in
 * texels. edge: a woven border. */
export const cloth=(base,{wet=0,wy,hem=0,edge,glow=0,k=1,dark=.55,spot}={})=>(f,w,h,r,c)=>{const o=fl(r()*50),F=folds(w+4,r),torn=[];let t=0;for(let i=0;i<w;i++){if(i%2==0)t=r()*r()*hem;torn.push(fl(t+r()*hem*.18))}const g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{const end=h-torn[x];if(hem&&f!='up'&&y>=end)return null;if(hem&&f=='down')return null;const bend=noise(y*.09,o)*4|0;let q=1+(F[x+bend]-1)*k;q*=.92+g[y*w+x]*.16;if(noise(x*.5+o,y*.22)>.74)q*=.84;let col=sh(base,q);
  let v=0;if(wy){const Y=c.from[1]+c.size[1]*(1-(y+.5)/h);v=cl((wy[1]-Y)/(wy[1]-wy[0])+(noise(x*.5+o,Y*.3)-.5)*.35)}else if(wet&&h>4)v=cl((y/h-(1-wet))/wet+(noise(x*.5,o)-.5)*.5);if(v)col=sh(col,1-v*(1-dark));
  if(spot&&g[(y>>1)*w+(x>>1)]>.965)col=mix(col,spot,.6);if(edge&&f!='up'&&(end-y<5&&end-y>1))col=(end-y==2||end-y==4||(x+y)%3==0)?sh(edge,.62+g[y*w+x]*.4):sh(base,.62);if(hem&&end-y==1)col=sh(col,1.45);return[...dim(col,f),glow]}};
export const leather=(base=[84,58,42])=>(f,w,h,r)=>(x,y)=>{let k=.8+r()*.36;if(y==0)k*=1.35;if(y==h-1)k*=.62;if(y==2&&x%3==1&&h>5)return[...sh([150,124,88],.8),0];return[...dim(sh(base,k),f),0]};
export const wood=(base=[92,70,52],{glow=0,nail}={})=>(f,w,h,r)=>{const col=[...Array(Math.max(w,h))].map(()=>.74+r()*.52),knot=[r()*w,r()*h],along=h>=w;return(x,y)=>{const a=along?x:y,b=along?y:x;let k=col[a]*(.92+.16*noise(b*.4,a*3))*(noise(b*.16,a*1.7)>.74?.62:1);if(Math.hypot((x-knot[0])*1.5,(y-knot[1])*.7)<1.3&&w>4)k*=.5;if(x==0||x==w-1)k*=.72;if(y==0)k*=1.2;if(nail&&(y==2||y==h-3)&&(x==1||x==w-2))return[...nail,.1];return[...dim(sh(base,k),f),glow]}};
export const iron=(base=[128,130,140],{rust=.12,edge=0}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),s=[r()*w,r()*h];return(x,y)=>{const q=g[y*w+x];let c=sh(base,.78+q*.36);if(q>1-rust)c=[112,74,52];if(y==0||x==0)c=sh(c,1.32);if(y==h-1||x==w-1)c=sh(c,.6);if(Math.abs(x-s[0]-(y-s[1])*.5)<.5)c=sh(c,1.35);return[...dim(c,f),edge]}};
/** Rings of mail. */
export const mail=(base=[116,118,128],hem=0)=>(f,w,h,r)=>{const torn=[...Array(w)].map(()=>fl(r()*hem));return(x,y)=>{if(hem&&(f=='down'||f!='up'&&y>=h-torn[x]))return null;const k=(x+(y&1)*1)%2?1.2:.7;let c=sh(base,k*(.88+r()*.24));if(r()>.95)c=[104,70,52];return[...dim(c,f),0]}};
export const flesh=(base,k=.16)=>(f,w,h,r)=>(x,y)=>[...dim(sh(base,(x==0||x==w-1?.84:1.04)*(1-k/2+r()*k)),f),0];
export const hair=(base,{tip=.7,hem=5,glow=0}={})=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>[1.3,.85,1.08,.64,1.18,.9,.72][(i*3+fl(r()*2))%7]),end=[...Array(w)].map(()=>h-fl(r()*hem));return(x,y)=>f!='up'&&f!='down'&&y>=end[x]?null:[...dim(sh(base,col[x]*(.95+r()*.1)*(1-(1-tip)*y/h)),f),glow]};
export const gold=(c=[204,160,78])=>(f,w,h,r)=>(x,y)=>[...dim(sh(c,(x==0||y==0?1.25:.86)*(.86+r()*.28)),f),.12];
export const flat=c=>()=>()=>c;
/** A lantern of iron and horn with a flame of the gold that also takes a saved grave away. In the game the flame has to move. */
export function lantern(m,bone,[x,y,z],k=1){const I=iron([92,86,86],{rust:.2}),fire=(f,w,h,r)=>(i,j)=>{const u=Math.abs(i-(w-1)/2)/(w/2),v=1-j/(h-1||1),q=1-u-Math.max(0,v-.35)*.75+(r()-.5)*.2;return q>.55?[255,250,216,1]:q>.22?[255,214,120,1]:[206,124,46,.92]};
 m.cube(bone,[x-1.9*k,y-.6*k,z-1.9*k],[3.8*k,.8*k,3.8*k],I);m.cube(bone,[x-1.5*k,y+.2*k,z-1.5*k],[3*k,4.2*k,3*k],fire);for(const a of[-1,1])for(const b of[-1,1])m.cube(bone,[x+a*1.55*k-.3,y+.1*k,z+b*1.55*k-.3],[.6,4.3*k,.6],I);
 m.cube(bone,[x-1.9*k,y+4.3*k,z-1.9*k],[3.8*k,.8*k,3.8*k],I);m.cube(bone,[x-1.1*k,y+5.1*k,z-1.1*k],[2.2*k,1*k,2.2*k],I);m.cube(bone,[x-.3,y+6*k,z-1*k],[.6,1.6*k,2*k],I)}
/** A sword from the pommel p along direction v, in its scabbard or bare. */
export function sword(m,bone,p,v,L,mat,o={}){const u=unit(v),at=t=>p.map((q,i)=>q+u[i]*t),f=o.face||[0,0,-1],side=unit(cross(u,f)),hilt=L*.2;plank(m,bone,at(0),at(hilt),1,1,leather([70,46,36]),{face:f});plank(m,bone,at(hilt).map((q,i)=>q-side[i]*2.3),at(hilt).map((q,i)=>q+side[i]*2.3),.9,1.5,o.guard||iron([128,104,66]),{face:f});plank(m,bone,at(hilt+.3),at(L*.94),o.wide||1.7,o.wide?.5:.6,mat,{face:f});plank(m,bone,at(L*.92),at(L),1,.5,mat,{face:f});plank(m,bone,at(-.6),at(.2),1.5,1.5,o.guard||iron([128,104,66]),{face:f})}
const slot=(mat,on)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return f=='north'?(x,y)=>on(x/w,y/h)?[14,12,16,0]:b(x,y):b};
/** An empty helmet, looking toward -Z. */
export function helm(m,bone,[x,y,z],mat,k=1,o={}){const pv=o.pivot||[x,y+3*k,z],t={rot:o.rot,pivot:pv};m.cube(bone,[x-2.6*k,y,z-2.8*k],[5.2*k,5*k,5.6*k],slot(mat,(u,v)=>v>.34&&v<.5&&u>.1&&u<.9||v>=.5&&u>.42&&u<.58),t);m.cube(bone,[x-2*k,y+4.9*k,z-2.2*k],[4*k,1.1*k,4.4*k],mat,t);m.cube(bone,[x-.45,y+2.6*k,z-3.2*k],[.9,4*k,6.4*k],mat,t);m.cube(bone,[x-2.9*k,y-.4,z-3.1*k],[5.8*k,.9,6.2*k],mat,t)}
export{Fig,cl,sh,mix,noise,hash,FACES};
