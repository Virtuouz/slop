// Helpers of Bula's model: boxes placed by their two ends or their own axes, painters, and a camera with and
// without perspective that also reads finished .bbmodel files, for size pictures.
import fs from'node:fs';import zlib from'node:zlib';
import{Cut,FACES,png,text,stack,row}from'./ondine_lib.mjs';
export{Cut,FACES,png,text,stack,row};

// ---- vectors
export const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
export const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1)),mix3=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
/** Blockbench's Euler angles (Rz Ry Rx) of the turn that takes the x and y axes to ex and ey (made square to it). */
export function euler(ex,ey){const Y=unit(ey),X=unit(sub(ex,mul(Y,dot(ex,Y)))),Z=cross(X,Y),D=180/Math.PI,ry=Math.asin(Math.max(-1,Math.min(1,-X[2])));
 const r=Math.abs(X[2])<.9999?[Math.atan2(Y[2],Z[2]),ry,Math.atan2(X[1],X[0])]:[Math.atan2(-Z[1],Y[1]),ry,0];return r.map(v=>+(v*D).toFixed(2))}

/** The model, with boxes given by centre, axes and ends. Sizes are rounded to whole texels. */
export class Bula extends Cut{
 /** A box about a centre, its own x and y along ex and ey. */
 box(bone,c,size,mat,{ex=[1,0,0],ey=[0,1,0],px=1,name}={}){const s=size.map(v=>v?Math.max(1,Math.round(v*px))/px:0),from=c.map((v,i)=>+(v-s[i]/2).toFixed(3));
  return this.cube(bone,from,s,mat,{px:px*(this.fine||1),name,rot:euler(ex,ey),pivot:c.map(v=>+v.toFixed(3))})}
 /** A box from a to b, w across and d deep; side says where its x should point. */
 seg(bone,a,b,w,d,mat,{side=[1,0,0],over=0,px=1}={}){const y=sub(b,a);let ex=side;if(len(cross(ex,y))<1e-3*len(y))ex=[0,0,1];
  return this.box(bone,mix3(a,b,.5),[w,len(y)+over,d],mat,{ex,ey:y,px})}
 /** A run of boxes through points; widths from w0 to w1. */
 tube(bone,pts,w0,w1,mat,{px=1,flat=1,side,over=.6}={}){const n=pts.length-1;for(let i=0;i<n;i++){const w=w0+(w1-w0)*(n>1?i/(n-1):0);this.seg(bone,pts[i],pts[i+1],w,w*flat,mat,{px,over:w*over,side})}return this}
 /** A flat picture, both sides, facing the front unless turned. */
 card(bone,c,w,h,mat,{ex,ey,px=1}={}){return this.box(bone,c,[w,h,0],mat,{ex,ey,px})}
}
/** Points of a smooth curve through the given ones (Catmull-Rom), n to each stretch. */
export function curve(pts,n=3){const P=i=>pts[Math.max(0,Math.min(pts.length-1,i))],out=[];for(let i=0;i<pts.length-1;i++)for(let k=0;k<n;k++){const t=k/n;out.push([0,1,2].map(j=>{const[a,b,c,d]=[P(i-1)[j],P(i)[j],P(i+1)[j],P(i+2)[j]];return .5*(2*b+(c-a)*t+(2*a-5*b+4*c-d)*t*t+(3*b-a-3*c+d)*t*t*t)}))}out.push(pts.at(-1));return out}

// ---- painters: (face, width, height, random) -> (i, j) -> [r,g,b,glow] or null
export const hash=(x,y,s=0)=>{let h=Math.imul(x*374761393+y*668265263+s*1442695041|0,1274126177);return(((h^h>>>13)>>>0)%10000)/10000};
export const tone=(c,k)=>c.map(v=>Math.max(0,Math.min(255,Math.round(v*k))));
/** A painter from a function of (u, v, info): u to the viewer's right and v downward, both 0..1, as seen from the front. */
export const paint=fn=>(f,W,H,r)=>{const seed=r()*997|0;return(i,j)=>{const u=(i+.5)/W,v=(j+.5)/H;return fn(f=='south'?1-u:u,v,{f,i,j,W,H,seed,n:hash(i,j,seed)})}};
/** A plain worn surface: grain, a darker rim, the underside in shadow. */
export const worn=(base,{grain=.14,rim=.82,glow}={})=>paint((u,v,{f,i,j,W,H,n})=>{let k=1-grain/2+n*grain;if(W>3&&H>3&&(i==0||j==0||i==W-1||j==H-1))k*=rim;if(f=='down')k*=.8;return[...tone(base,k),glow]});
