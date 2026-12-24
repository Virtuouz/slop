// The pictures of the nuns' spells: the ball of the ember, the thread of the veil, and the marked circle of the
// chain. node nun_spells.mjs writes them under ../../src/main/resources/assets/slop_bosses/textures/effect.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';

const out=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
function picture(name,w,h,at){const p=Buffer.alloc(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)p.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL(name+'.png',out),png(w,h,p))}
const hash=(x,y)=>((x*73+y*151+x*y*31)%97)/97;

// A coal with a hot heart and ragged tongues around it.
picture('ember_ball',12,12,(x,y)=>{const d=Math.hypot(x-5.5,y-5.5)+hash(x,y)*1.6;
 if(d<2)return[255,226,150];if(d<3.4)return[246,140,44];if(d<4.6)return hash(y,x)<.5?[176,50,22]:[62,26,26];if(d<6)return hash(y,x)<.3?[120,30,18]:null;return null});
// Pale light in short stitches.
picture('veil_thread',16,4,(x,y)=>{const k=(x%8)/8;if(y==0||y==3)return x%8<2?[150,170,196]:null;return k<.6?[226,236,250]:[168,188,214]});
// The circle: a cold pale rim of chain links, and water that fills it.
const R=8*2;
picture('grasp_ring',R*2,R*2,(x,y)=>{const dx=x-R+.5,dy=y-R+.5,d=Math.hypot(dx,dy),a=Math.floor((Math.atan2(dy,dx)/Math.PI+1)*14);
 if(d>R||d<R-4)return null;if(d>R-1.2)return[214,226,236];return a%2?(d>R-3?[128,142,158]:null):[78,88,104]});
picture('grasp_fill',R*2,R*2,(x,y)=>{const d=Math.hypot(x-R+.5,y-R+.5);if(d>R-3)return null;if(Math.floor(d+hash(x,y))%5==0)return[104,128,146];return hash(x,y)<.45?[26,34,48]:null});
