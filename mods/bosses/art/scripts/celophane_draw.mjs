// Draws the drafts of Celophane's further forms (#392): flat views at one scale, views through a player's eyes, the End
// with its island at true size, black outlines. World coordinates are pixels, 16 to a block, y = 0 is the ground.
import fs from'node:fs';
import{Cel,png,rng,h2,add,sub,mul,dot,cross,unit,euler,mv,mix}from'./celophane_lib.mjs';
const Q=2,RAD=Math.PI/180,FL=Math.floor;
export const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(s|0,1442695041);h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
/** End stone, seen from far or near. */
export const endStone=(x,z)=>{const X=FL(x/16),Z=FL(z/16),k=.9+hash(X,Z,3)*.13+(hash(FL(x/2),FL(z/2),5)-.5)*.13;return[104*k,105*k,80*k]};
const grid=(u,v,s)=>.9+hash(FL(u),FL(v),s)*.2;
/** sky: by the direction of a look, or by picture pixels in flat views. */
export const ENV={day:{lit:1.15,sky:(u,v,H)=>[92+v/H*26,98+v/H*24,110+v/H*20],floor:()=>[70,72,70]},
 end:{lit:.34,sky:(u,v)=>{const k=grid(u/5,v/5,9);return[17*k,13*k,24*k]},floor:endStone},
 ink:{lit:1,sky:()=>[206,200,194],floor:()=>[206,200,194],ink:[14,12,18]}};
const turned=(v,yaw,pitch=0)=>{const c=Math.cos(yaw*RAD),s=Math.sin(yaw*RAD),X=c*v[0]+s*v[2],Z=-s*v[0]+c*v[2];if(!pitch)return[X,v[1],Z];const C=Math.cos(pitch*RAD),S=Math.sin(pitch*RAD);return[X,C*v[1]-S*Z,S*v[1]+C*Z]};
/** The faces of a model in its still pose, worked out once. */
export const still=m=>{if(!m._q){m.pose=m.still||null;m._q=m.quads();m.pose=null}return m._q};
export const span=(ms,yaw)=>{let a=1e9,b=-1e9;for(const m of ms)for(const q of still(m))for(const p of q.p){const x=turned(p,yaw)[0];a=Math.min(a,x);b=Math.max(b,x)}return[a,b]};
/** items: {m, at, yaw, k, turn(3x3), only(bone)} or {quads:[{p, n, col(u,v), glow}]}.
 *  Flat: yaw, pitch, scale in picture pixels to a model pixel, base = the ground's line, cx. Else cam {eye, at, fov}. */
export function draw(W,H,items,{env='day',yaw=180,pitch=5,scale=1,base=H-40,cx=W/2,cam,ground=true,far=2600,lit,sky}={}){
 const E={...ENV[env],...(lit?{lit}:{}),...(sky?{sky}:{})},w=W*Q,h=H*Q,zb=new Float32Array(w*h).fill(-1e30),im=new Float32Array(w*h*3);let see,nsee;
 if(cam){const fw=unit(sub(cam.at,cam.eye)),rt=unit(cross(fw,cam.up||[0,1,0])),up=cross(rt,fw),f=h/2/Math.tan(cam.fov*RAD/2);
  see=v=>{const d=sub(v,cam.eye),k=dot(d,fw);return[w/2+dot(d,rt)/k*f,h/2-dot(d,up)/k*f,1/k,1/k,k]};nsee=n=>[dot(n,rt),dot(n,up),-dot(n,fw)];
  for(let y=0;y<h;y++)for(let x=0;x<w;x++){const a=(x+.5-w/2)/f,b=(h/2-y-.5)/f,d=[0,1,2].map(i=>fw[i]+rt[i]*a+up[i]*b),k=y*w+x,l=Math.hypot(...d);
   const yy=Math.atan2(d[0],d[2])/RAD,pp=Math.asin(d[1]/l)/RAD;im.set(E.sky(yy*8,pp*8,720,yy,pp),k*3);
   if(ground&&d[1]<0){const t=-cam.eye[1]/d[1];if(t<far){im.set(E.floor(cam.eye[0]+d[0]*t,cam.eye[2]+d[2]*t),k*3);zb[k]=1/t}}}}
 else{const gy=base*Q;see=v=>{const r=turned(v,yaw,pitch);return[cx*Q+r[0]*scale*Q,gy-r[1]*scale*Q,r[2],1,1]};nsee=n=>turned(n,yaw,pitch);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(ground&&y>=gy?E.floor((x-cx*Q)/scale/Q,(y-gy)/scale/Q*4):E.sky(x/Q,y/Q,H,0,0),(y*w+x)*3)}
 const L=[.35,.8,.5],ln=Math.hypot(...L),U=[[0,0],[1,0],[1,1],[0,1]];
 for(const it of items){const{m,at=[0,0,0],yaw:own=0,k:K=1,turn,only,clip=true}=it,o0=it.about||[0,0,0];
  const place=v=>{let r=K==1?v:mul(v,K);if(turn)r=add(mv(turn,sub(r,o0)),o0);if(own)r=turned(r,own);return add(r,at)};
  for(const q of it.quads||still(m)){if(only&&!only(q.b))continue;let P=q.p.map(place),s=P.map(see),UV=U;
   // what lies behind the eye is cut off
   if(cam&&s.some(v=>v[4]<4)){if(s.every(v=>v[4]<4))continue;const A=[],V=[];P.forEach((p,i)=>{const j=(i+1)%P.length,a=s[i][4]-4,b=s[j][4]-4;if(a>=0){A.push(p);V.push(U[i])}if(a<0!=b<0){const t=a/(a-b);A.push(p.map((x,k)=>x+(P[j][k]-x)*t));V.push(U[i].map((x,k)=>x+(U[j][k]-x)*t))}});P=A;UV=V;s=P.map(see);if(P.length<3)continue}
   let n=q.n;if(turn)n=mv(turn,n);if(own)n=turned(n,own);n=nsee(n);const nl=Math.hypot(...n)||1,li=(.5+.5*Math.max(0,dot(n,L)/ln/nl))*(it.lit??E.lit),uv=q.uv;
   for(let T=1;T+1<P.length;T++){const tri=[0,T,T+1],[a,b,c]=tri.map(i=>s[i]),[ua,ub,uc]=tri.map(i=>UV[i]),[ya,yb,yc]=tri.map(i=>P[i][1]);let D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(q.both?Math.abs(D)<=1e-6:D<=1e-6)continue;
    const y0=Math.max(0,FL(Math.min(a[1],b[1],c[1]))),y1=Math.min(h-1,Math.ceil(Math.max(a[1],b[1],c[1]))),x0=Math.max(0,FL(Math.min(a[0],b[0],c[0]))),x1=Math.min(w-1,Math.ceil(Math.max(a[0],b[0],c[0])));
    for(let y=y0;y<=y1;y++)for(let x=x0;x<=x1;x++){const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<-1e-4||e1<-1e-4||e2<-1e-4)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=zb[k])continue;const A=e0*a[3],B=e1*b[3],C=e2*c[3],sum=A+B+C;
     if(clip&&(A*ya+B*yb+C*yc)/sum<-.5)continue;const u=(A*ua[0]+B*ub[0]+C*uc[0])/sum,v=(A*ua[1]+B*ub[1]+C*uc[1])/sum;
     if(q.col){const c3=q.col(u,v);if(!c3)continue;zb[k]=d;if(E.ink){im.set(E.ink,k*3);continue}const g=c3[3]?1:li;for(let i=0;i<3;i++)im[k*3+i]=c3[i]*g;continue}
     const o=((uv[1]+Math.max(0,Math.min(uv[3]-1,FL(v*uv[3]))))*m.tw+uv[0]+Math.max(0,Math.min(uv[2]-1,FL(u*uv[2]))))*4;if(!m.tex[o+3])continue;zb[k]=d;
     if(E.ink){im.set(E.ink,k*3);continue}const G=m.glow[o+3];for(let i=0;i<3;i++)im[k*3+i]=G?m.glow[o+i]:m.tex[o+i]*li}}}}
 const o=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<Q;a++)for(let b=0;b<Q;b++)s+=im[((y*Q+a)*w+x*Q+b)*3+i];o[k+i]=s/(Q*Q)}o[k+3]=255}return{w:W,h:H,b:o}}
/** A picture that is painted pixel by pixel. */
export const paint=(W,H,fn)=>{const o=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++)o.set([...fn(x,y).slice(0,3),255],(y*W+x)*4);return{w:W,h:H,b:o}};
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 Z:7,1,2,4,7 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 ,:0,0,0,2,4 -:0,0,7,0,0 %:5,1,2,4,5 /:1,1,2,4,4'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text({w:W,h:H,b:o},s,x,y,size=4,col=[244,240,230]){s=s.toUpperCase();const L=s.length*4*size;if(x=='mid')x=Math.round((W-L)/2);if(x<0||x+L>W+size)throw Error('text cut off: '+s);y=Math.round(y);x=Math.round(x);
 for(let j=-size;j<6*size;j++)for(let i=-size;i<L;i++){const k=((y+j)*W+x+i)*4;if(x+i>=0&&x+i<W&&y+j>=0&&y+j<H)for(let c=0;c<3;c++)o[k+c]*=.3}
 for(const ch of s){(FONT[ch]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++)if(y+j*size+a<H)o.set([...col,255],((y+j*size+a)*W+x+i*size+b)*4)});x+=4*size}}
export const label=(c,...ls)=>{ls=ls.filter(Boolean);ls.forEach((l,i)=>text(c,l,12,12+i*26,i?3:4,i?[196,176,240]:undefined));return c};
/** Puts pictures on one sheet, each at its place. */
export function compose(file,W,H,cells){if(W>=4000||H>=4000)throw Error('too large '+W+' '+H);const o=new Uint8ClampedArray(W*H*4);for(let i=0;i<o.length;i+=4)o.set([24,22,28,255],i);
 for(const[c,x,y]of cells){if(x+c.w>W||y+c.h>H)throw Error('off the sheet '+[x,y,c.w,c.h]);for(let j=0;j<c.h;j++)o.set(c.b.subarray(j*c.w*4,(j+1)*c.w*4),((y+j)*W+x)*4)}fs.writeFileSync(file,png(W,H,o))}
export const title=(W,s,sub,H=100)=>{const c=paint(W,H,()=>[13,11,18]);text(c,s,20,16,7);if(sub)text(c,sub,20,66,4,[196,176,240]);return c};
/** A block of plain color, from corner to corner. col(x, y on the face in pixels, face) */
export function block(a,b,col){const C=(x,y,z)=>[x?b[0]:a[0],y?b[1]:a[1],z?b[2]:a[2]],[X,Y,Z]=sub(b,a);
 return[[[0,0,-1],[[1,1,0],[0,1,0],[0,0,0],[1,0,0]],X,Y,0],[[1,0,0],[[1,1,1],[1,1,0],[1,0,0],[1,0,1]],Z,Y,1],[[-1,0,0],[[0,1,0],[0,1,1],[0,0,1],[0,0,0]],Z,Y,2],[[0,0,1],[[0,1,1],[1,1,1],[1,0,1],[0,0,1]],X,Y,3],[[0,1,0],[[1,1,1],[0,1,1],[0,1,0],[1,1,0]],X,Z,4],[[0,-1,0],[[1,0,0],[0,0,0],[0,0,1],[1,0,1]],X,Z,5]]
  .map(([n,c,w,h,f])=>({n,p:c.map(v=>C(...v)),col:(u,v)=>col(u*w,v*h,f)}))}
export{rng,h2};
