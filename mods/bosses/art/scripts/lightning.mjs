// Textures of the lightning bolts (src/main/java/.../bolt): the warning ring, the ring that closes on the middle
// and the bolt itself. Only solid or empty pixels.   node lightning.mjs
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const EDGE=[38,10,70],VIOLET=[146,76,232],PALE=[206,176,255],GOLD=[255,200,84],WHITE=[246,248,255];
const save=(name,W,H,colour)=>{const o=new Uint8Array(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const c=colour(x,y);if(c)o.set([...c,255],(y*W+x)*4)}fs.writeFileSync(new URL(name,OUT),png(W,H,o))};
const N=64,far=(x,y)=>Math.hypot(x+.5-N/2,y+.5-N/2)/(N/2);
// from the outside in: a dark edge against the pale ground, gold, violet, a dark edge again
save('lightning_ring.png',N,N,(x,y)=>{const d=far(x,y);return d>1?null:d>.93?EDGE:d>.85?GOLD:d>.75?VIOLET:d>.71?EDGE:
 // a small gold star marks the middle
 Math.min(Math.abs(x+.5-N/2),Math.abs(y+.5-N/2))<1.5&&d<.22?GOLD:null});
save('lightning_close.png',N,N,(x,y)=>{const d=far(x,y);return d>1?null:d>.9?EDGE:d>.8?PALE:d>.74?EDGE:null});
const ACROSS=[EDGE,VIOLET,VIOLET,PALE,WHITE,WHITE,WHITE,WHITE,PALE,VIOLET,VIOLET,EDGE];
save('lightning_bolt.png',ACROSS.length,4,x=>ACROSS[x]);
