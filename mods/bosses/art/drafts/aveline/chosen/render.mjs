// Pictures of several models side by side at true scale: straight view without perspective, sun with a cast shadow.
import fs from'node:fs';import zlib from'node:zlib';import{Model}from'../../../../../mob-affixes/art/scripts/lib.mjs';
const D=Math.PI/180;
export const unpng=b=>{let w,h,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),c=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=c.readUInt32BE(0);h=c.readUInt32BE(4)}if(t=='IDAT')d.push(c);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)o.set(r.subarray(y*(w*4+1)+1,(y+1)*(w*4+1)),y*w*4);return o};
/** A model back from its .bbmodel. */
export function load(f){const d=JSON.parse(fs.readFileSync(f)),m=new Model(d.name,d.resolution.width,d.resolution.height,1),E={};for(const e of d.elements)(E[e.uuid]??=[]).push(e);
 const go=(b,p)=>{m.bone(b.name,p,b.origin,b.rotation);const me=m.bones.at(-1);for(const c of b.children)if(typeof c=='string'){const q=E[c],e=q.length>1?q.shift():q[0];
   me.cubes.push({name:e.name,from:e.from,size:e.to.map((v,i)=>Math.round((v-e.from[i])*1e4)/1e4),pivot:e.origin,rotation:e.rotation||[0,0,0],inflate:e.inflate||0,uv:e.uv_offset})}else go(c,b.name)};
 d.outliner.forEach(b=>go(b,null));[m.tex,m.glow]=d.textures.map(t=>unpng(Buffer.from(t.source.split(',')[1],'base64')));return m}
const view=(yaw,pitch)=>{const c=Math.cos(yaw*D),s=Math.sin(yaw*D),C=Math.cos(pitch*D),S=Math.sin(pitch*D);return([x,y,z])=>{const X=c*x+s*z,Z=-s*x+c*z;return[X,C*y-S*Z,S*y+C*Z]}};
export const extent=(m,yaw,pitch)=>{const V=view(yaw,pitch),P=m.quads().flatMap(q=>q.p.map(V));return[Math.min(...P.map(p=>p[0])),Math.max(...P.map(p=>p[0])),Math.min(...P.map(p=>p[1])),Math.max(...P.map(p=>p[1]))]};
/** items: {m, x, y} with x, y the screen place of the model's origin in pixels. mode: day, night or black. */
export function scene(W,H,items,{yaw=215,pitch=8,scale=4,mode='day',bg=mode=='night'?[13,14,20]:[214,214,210],floor=true}={}){
 const q=2,w=W*q,h=H*q,im=new Float32Array(w*h*3);for(let i=0;i<w*h;i++)im.set(bg,i*3);
 const V=view(yaw,pitch),sun=view(yaw+38,52),s1=1.1;
 for(const{m,x:ox,y:oy,s:own=scale}of items){const sc=own*q,Q=m.quads(),z=new Float32Array(w*h).fill(-1e9);
  // the sun's own depth picture
  const N=900,sm=new Float32Array(N*N).fill(-1e9),all=Q.flatMap(f=>f.p.map(sun)),lo=[0,1].map(i=>Math.min(...all.map(p=>p[i]))),k0=Math.min(3,(N-4)/Math.max(...[0,1].map(i=>Math.max(...all.map(p=>p[i]))-lo[i])));
  const sp=p=>{const r=sun(p);return[(r[0]-lo[0])*k0+2,(r[1]-lo[1])*k0+2,r[2]]};
  const tri=(a,b,c,ww,hh,both,fn)=>{let d=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(d)<1e-6||!both&&d<0)return;
   for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(hh-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(ww-1,Math.max(a[0],b[0],c[0]));x++){
    const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/d,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/d,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;fn(y*ww+x,e0,e1,e2)}};
  const U=[[0,0],[1,0],[1,1],[0,1]],T=[[0,1,2],[0,2,3]];
  if(mode=='day')for(const{p,uv}of Q){const s=p.map(sp);for(const t of T){const[a,b,c]=t.map(i=>s[i]),u=t.map(i=>U[i]);tri(a,b,c,N,N,true,(k,e0,e1,e2)=>{const tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0);if(m.tex[(ty*m.tw+tx)*4+3]<128)return;const d=e0*a[2]+e1*b[2]+e2*c[2];if(d>sm[k])sm[k]=d})}}
  const lit=P=>{const r=sp(P),x=r[0]|0,y=r[1]|0;let n=0;for(const[i,j]of[[0,0],[1,0],[0,1],[-1,0],[0,-1]]){const X=x+i,Y=y+j;if(X<0||Y<0||X>=N||Y>=N||sm[Y*N+X]<r[2]+s1)n++}return n/5};
  if(mode=='day'&&floor){// shadow on the ground
   const C=Math.cos(yaw*D),S=Math.sin(yaw*D),SP=Math.sin(pitch*D),B=m.bounds(),R=Math.max(...B.flat().map(Math.abs))*2+10;
   for(let y=0;y<h;y++){const vy=(oy*q-y)/sc,Z=-vy/SP;if(Math.abs(Z)>R)continue;for(let x=0;x<w;x++){const X=(x-ox*q)/sc;if(Math.abs(X)>R)continue;const P=[C*X-S*Z,.05,S*X+C*Z];const l=lit(P);if(l<1){const k=(y*w+x)*3;for(let i=0;i<3;i++)im[k+i]*=.74+.26*l}}}}
  for(const{p,n,uv}of Q){if(V(n)[2]<=0)continue;const s=p.map(v=>{const r=V(v);return[ox*q+r[0]*sc,oy*q-r[1]*sc,r[2]]}),nv=sun(n)[2],up=n[1];
   for(const t of T){let[a,b,c]=t.map(i=>s[i]),u=t.map(i=>U[i]);
    tri(a,b,c,w,h,true,(k,e0,e1,e2)=>{const d=e0*a[2]+e1*b[2]+e2*c[2];if(d<=z[k])return;const tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0),o=(ty*m.tw+tx)*4;if(m.tex[o+3]<128)return;z[k]=d;
     if(mode=='black'){im[k*3]=im[k*3+1]=im[k*3+2]=16;return}
     const G=m.glow[o+3]>127?1:0;let L=.6+.12*up;if(mode=='night')L=.17+.05*up;else if(nv>0){const P=t.map(i=>p[i]);L+=.46*nv*lit([0,1,2].map(i=>e0*P[0][i]+e1*P[1][i]+e2*P[2][i]+n[i]*.4))}
     for(let i=0;i<3;i++)im[k*3+i]=G?m.glow[o+i]:m.tex[o+i]*L})}}}
 const o=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/4}o[k+3]=255}return o}
