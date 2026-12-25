// Textures of the lightning bolts (src/main/java/.../bolt): the warning ring, the ring that closes on the middle
// and the bolt itself. The rings are solid or empty pixels, what glows fades at its edges.   node lightning.mjs
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const EDGE=[38,10,70],VIOLET=[146,76,232],PALE=[206,176,255],GOLD=[255,200,84],WHITE=[246,248,255];
const save=(name,W,H,colour)=>{const o=new Uint8Array(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const c=colour(x,y);if(c)o.set([c[0],c[1],c[2],c[3]??255],(y*W+x)*4)}fs.writeFileSync(new URL(name,OUT),png(W,H,o))};
const N=64,far=(x,y)=>Math.hypot(x+.5-N/2,y+.5-N/2)/(N/2);
// from the outside in: a dark edge against the pale ground, gold, violet, a dark edge again
save('lightning_ring.png',N,N,(x,y)=>{const d=far(x,y);return d>1?null:d>.93?EDGE:d>.85?GOLD:d>.75?VIOLET:d>.71?EDGE:
 // a small gold star marks the middle
 Math.min(Math.abs(x+.5-N/2),Math.abs(y+.5-N/2))<1.5&&d<.22?GOLD:null});
save('lightning_close.png',N,N,(x,y)=>{const d=far(x,y);return d>1?null:d>.9?EDGE:d>.8?PALE:d>.74?EDGE:null});
// the low edge that stands on the ring, so that it shows from the side too
save('lightning_rim.png',1,4,(x,y)=>[GOLD,GOLD,VIOLET,EDGE][y]);
// What follows glows: it is drawn see-through, so its edges are soft. Colours here have a fourth number.
const soft=(c,a)=>[...c,Math.round(a)];
// across the bolt: a violet edge that fades out, a thread of gold on each side and a thin white core
save('lightning_bolt.png',16,4,x=>[soft(VIOLET,35),soft(VIOLET,75),soft(VIOLET,120),soft(VIOLET,175),soft(VIOLET,225),soft(GOLD,235),soft(PALE,255),soft(WHITE,255),
 soft(WHITE,255),soft(PALE,255),soft(GOLD,235),soft(VIOLET,225),soft(VIOLET,175),soft(VIOLET,120),soft(VIOLET,75),soft(VIOLET,35)][x]);
// the burst of light where it lands
save('lightning_glow.png',32,32,(x,y)=>{const d=Math.hypot(x-15.5,y-15.5)/16;if(d>=1)return null;const k=(1-d)**2;return soft(d<.25?WHITE:d<.55?PALE:VIOLET,255*Math.min(1,k*2.2))});
// a splinter of a star: four points
save('lightning_spark.png',9,9,(x,y)=>{const dx=Math.abs(x-4),dy=Math.abs(y-4);return dx+dy<=1?soft(WHITE,255):!dx||!dy?soft(dx+dy<3?PALE:GOLD,255):null});
// the scorch: cracks of light that run out from the middle, on the ground only
const lit=new Map();let seed=7;const rnd=()=>(seed=(seed*16807)%2147483647)/2147483647;
for(let i=0;i<9;i++){let a=(i+rnd()*.6)/9*Math.PI*2,x=32,y=32;const long=18+rnd()*13;for(let r=0;r<long;r++){if(r%5==4)a+=(rnd()-.5)*1.1;x+=Math.cos(a);y+=Math.sin(a);
  const k=1-r/long;lit.set(`${Math.floor(x)},${Math.floor(y)}`,soft(k>.6?WHITE:k>.3?GOLD:VIOLET,90+165*k));if(k>.55)lit.set(`${Math.floor(x+1)},${Math.floor(y)}`,soft(PALE,200*k))}}
save('lightning_scorch.png',N,N,(x,y)=>{const d=far(x,y);return lit.get(`${x},${y}`)??(d<.22?soft(PALE,220*(1-d/.22)+35):null)});
