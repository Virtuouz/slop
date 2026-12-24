// The pictures of the nuns' spells: the ball of the ember, the thread of the veil, and the marked circle of the
// chain. node nun_spells.mjs writes them under ../../src/main/resources/assets/slop_bosses/textures/effect.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';

const out=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
function picture(name,w,h,at){const p=Buffer.alloc(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)p.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL(name+'.png',out),png(w,h,p))}
const hash=(x,y)=>((x*73+y*151+x*y*31)%97)/97;

// All three in the colors of an eclipse, as her pillars are: black, white-gold, and the reds and oranges of the rim of
// her sun. They are told apart by shape and brightness: the ember is a small dark sun, the veil a bright line, the
// chain a ring of dull links.
const BLACK=[6,3,2],WHITE=[255,250,228],GOLD=[255,214,118],ORANGE=[255,138,38],SUN=[232,76,58],RED=[190,30,30],DEEP=[112,12,16];

// A small eclipse that flies: a black disk, its rim, and ragged tongues around it.
picture('ember_ball',12,12,(x,y)=>{const d=Math.hypot(x-5.5,y-5.5);
 if(d<2.4)return BLACK;if(d<3.5)return WHITE;const r=d+hash(x,y)*1.6;if(r<5)return ORANGE;if(r<6.2)return hash(y,x)<.5?SUN:RED;return hash(y,x)<.12&&r<7.4?DEEP:null});
// White-gold light in short stitches, the brightest of the three.
picture('veil_thread',16,4,(x,y)=>{const k=(x%8)/8;if(y==0||y==3)return x%8<2?GOLD:null;return k<.6?WHITE:GOLD});
// The circle: a thin bright rim round dull links, and black that fills it.
const R=8*2;
picture('grasp_ring',R*2,R*2,(x,y)=>{const dx=x-R+.5,dy=y-R+.5,d=Math.hypot(dx,dy),a=Math.floor((Math.atan2(dy,dx)/Math.PI+1)*14);
 if(d>R||d<R-4)return null;if(d>R-1.2)return GOLD;return a%2?(d>R-3?RED:null):DEEP});
picture('grasp_fill',R*2,R*2,(x,y)=>{const d=Math.hypot(x-R+.5,y-R+.5);if(d>R-3)return null;if(Math.floor(d+hash(x,y))%5==0)return DEEP;return hash(x,y)<.45?BLACK:null});
