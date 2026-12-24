// Picture helpers: down faces drawn properly, black outlines, and rows of panels.
import fs from'node:fs';
import{png}from'./lib.mjs';
/** lib.mjs lists the corners of down faces the wrong way round, which would hide them: turn them by their normal. */
export const fixed=m=>{const q=m.quads.bind(m);m.quads=()=>q().map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f});return m};
export const sil={bg:[200,200,200],floor:[176,176,176]};
export const night={dark:1,bg:[16,18,28],floor:[10,11,14]};
export const black=o=>{for(let i=0;i<o.length;i+=4){const is=v=>[0,1,2].every(k=>Math.abs(o[i+k]-v)<3);if(!is(200)&&!is(176))o[i]=o[i+1]=o[i+2]=18}return o};
/** Rows of panels {o, w, H}. */
export function grid(file,rows){const W=Math.max(...rows.map(r=>r.reduce((n,p)=>n+p.w,0))),H=rows.reduce((n,r)=>n+r[0].H,0),o=new Uint8ClampedArray(W*H*4);let y=0;
 for(const r of rows){let x=0;for(const p of r){for(let j=0;j<p.H;j++)o.set(p.o.subarray(j*p.w*4,(j+1)*p.w*4),((y+j)*W+x)*4);x+=p.w}y+=r[0].H}fs.writeFileSync(file,png(W,H,o))}
