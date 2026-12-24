// How strongly a face is drawn. soften: pulls a loud painter toward its own mean, so that the shape reads again.
// carve: draws creases, strands and lit lips into a quiet one. Glowing pixels are left alone.
export const soften=(mat,a)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c),all=[];for(let y=0;y<h;y++)for(let x=0;x<w;x++)all.push(p(x,y));
 const lit=all.filter(v=>!v[3]),mean=[0,1,2].map(i=>lit.reduce((n,v)=>n+v[i],0)/(lit.length||1));return(x,y)=>{const v=all[y*w+x];return v[3]?v:[...mean.map((m,i)=>Math.max(0,Math.min(255,m+(v[i]-m)*a))),0]}};
export const carve=(mat,amp)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c),cut=new Set();for(let k=0;k<Math.ceil(w*h/20);k++){let x=Math.floor(r()*w),y=Math.floor(r()*h);
  for(let n=3+r()*7;n>0&&y<h;n--,y++){cut.add(y*w+x);if(r()<.3)x=Math.max(0,Math.min(w-1,x+(r()<.5?-1:1)))}}
 const col=[...Array(w)].map((_,i)=>1+(i%2?amp*.2:-amp*.2)+(r()-.5)*amp*.3);
 return(x,y)=>{const v=p(x,y);if(v[3]>.3)return v;let k=col[x];if(cut.has(y*w+x))k*=1-amp;else if(x&&cut.has(y*w+x-1))k*=1+amp*.7;
  return[...v.slice(0,3).map(q=>Math.max(0,Math.min(255,q*k))),v[3]]}};
/** Draws every cube of a model again, except those that keep() names. */
export function redraw(m,how,keep){for(const b of m.bones)for(const c of b.cubes)if(!keep(c,b))c.mat=how(c.mat,c,b);return m}
