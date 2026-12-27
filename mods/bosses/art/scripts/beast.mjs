// The pictures of the moves of the eclipse's beast: the slash her scythes leave in the air, the pool she goes
// through, and her upright portal. All of them are black with a thin burning rim. node beast.mjs writes them into
// assets/slop_bosses/textures/effect.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';

const out=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
function picture(name,w,h,at){const p=Buffer.alloc(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)p.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL('beast_'+name+'.png',out),png(w,h,p))}
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
// Smooth noise along a line that closes after n steps.
const wave=(t,n,s)=>{const i=Math.floor(t),f=t-i,k=f*f*(3-2*f);return hash(((i%n)+n)%n,1,s)*(1-k)+hash((((i+1)%n)+n)%n,1,s)*k};
const BLACK=[6,3,2],WHITE=[255,250,228],GOLD=[255,214,118],ORANGE=[255,138,38],SUN=[232,76,58],RED=[190,30,30],DEEP=[112,12,16];

// From the edge of the blade, at the top, inward: the rim, then black that frays out in streaks along the cut.
picture('slash',64,16,(x,y)=>{
 if(y==0)return hash(x>>1,0)<.75?GOLD:ORANGE;if(y==1)return ORANGE;if(y==2)return hash(x>>1,2)<.6?SUN:RED;
 const t=(y-3)/12,streak=hash(x>>3,y,7)*.6+hash(x>>1,y,8)*.4;
 if(streak<t*.95)return null;return streak-t*.95<.07?(t<.6?RED:DEEP):BLACK});
// The pool from above, out to its edge: black, with a slow swirl of deep red in it and a ragged burning rim.
picture('pool',64,64,(x,y)=>{const dx=x-31.5,dy=y-31.5,r=Math.hypot(dx,dy),a=(Math.atan2(dy,dx)/Math.PI/2+1)%1;
 const edge=30.8-wave(a*20,20,3)*4-wave(a*56,56,5)*1.6,d=edge-r;
 if(d<0)return d>-1.6&&hash(x,y,9)<.4?RED:null;if(d<1)return GOLD;if(d<2.2)return ORANGE;if(d<3.6)return hash(x,y,4)<.6?SUN:RED;if(d<5)return hash(x,y,4)<.5?DEEP:BLACK;
 const swirl=(a*3+r/15)%1;return swirl<.09&&r>7&&hash(x>>1,y>>1,2)<.7?DEEP:BLACK});
// Upright: a tall tear, black inside.
picture('portal',32,64,(x,y)=>{const dx=(x-15.5)/15.5,dy=(y-31.5)/31.5,a=(Math.atan2(dy,dx)/Math.PI/2+1)%1;
 const r=Math.pow(Math.abs(dx),1.5)+Math.pow(Math.abs(dy),1.7),d=(.97-wave(a*18,18,3)*.16-wave(a*44,44,5)*.08-r)*15;
 if(d<0)return d>-1.2&&hash(x,y,9)<.35?RED:null;if(d<1)return GOLD;if(d<2.3)return ORANGE;if(d<3.6)return hash(x,y,4)<.6?SUN:RED;if(d<5)return hash(x,y,4)<.5?DEEP:BLACK;
 return hash(x,y>>2,2)<.05?DEEP:BLACK});
// A tongue of black fire, from the ground up: its rim burns and its heart is dark.
picture('flame',16,64,(x,y)=>{const up=(63-y)/63,sway=Math.sin(up*7)*1.6*up,half=(1-up)*6.4+.5+(hash(y>>2,3)-.5)*2*(1-up),d=half-Math.abs(x-7.5-sway);
 if(d<0)return null;if(d<1)return up>.75?RED:up>.45?SUN:ORANGE;if(d<2)return up>.6?DEEP:RED;return BLACK});
