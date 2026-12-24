// The textures of Morwenna's pillars of black flame. node black_flame.mjs writes them into assets/slop_bosses.
// Black at the heart, violet around it and a pale edge, so that they don't pass for lava, fire or soul fire.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const BLACK=[14,6,20],DEEP=[48,14,66],VIOLET=[112,38,150],CRIMSON=[168,30,92],PALE=[226,206,255];
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const image=(name,w,h,at)=>{const o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)o.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL('black_flame_'+name+'.png',OUT),png(w,h,o))};
// noise that repeats every w across and h down
const noise=(x,y,w,h,cw,ch,s)=>{const gx=w/cw,gy=h/ch,i=Math.floor(x/cw),j=Math.floor(y/ch),f=x/cw-i,g=y/ch-j,v=(a,b)=>hash((a+gx)%gx,(b+gy)%gy,s);
 return(v(i,j)*(1-f)+v(i+1,j)*f)*(1-g)+(v(i,j+1)*(1-f)+v(i+1,j+1)*f)*g};
const flame=(x,y,s)=>noise(x,y,32,32,4,8,s)*.65+noise(x,y,32,32,2,4,s+1)*.35;
image('core',32,32,(x,y)=>{const n=flame(x,y,11);return n>.68?CRIMSON:n>.56?VIOLET:n>.4?DEEP:BLACK});
image('flame',32,32,(x,y)=>{const n=flame(x,y,23);return n>.72?PALE:n>.63?VIOLET:n>.55?DEEP:n>.51?BLACK:null});
// a tongue: wide below, a ragged point above
image('tip',16,16,(x,y)=>{const up=(15-y)/15,half=7.5*(1-up)+(hash(x>>1,y>>1,5)-.5)*3,d=Math.abs(x-7.5);if(d>half)return null;return d>half-1.6?PALE:d>half-3.2?VIOLET:up>.5?DEEP:BLACK});
// the warning: a ring with eight points of light turned inward, and a disc that grows inside it
image('ring',32,32,(x,y)=>{const dx=x-15.5,dy=y-15.5,r=Math.hypot(dx,dy),a=(Math.atan2(dy,dx)/Math.PI*4+8)%1;
 if(r>15.8)return null;if(r>14.4)return BLACK;if(r>12.8)return PALE;if(r>11.4)return CRIMSON;
 return r>8.5&&Math.abs(a-.5)<(r-8.5)*.07?PALE:null});
image('fill',32,32,(x,y)=>{const r=Math.hypot(x-15.5,y-15.5);if(r>15.8)return null;if(r>13.6)return VIOLET;return(x+y)%2?null:r>8?DEEP:BLACK});
