// The pictures of Bula's attacks (#231). node bula_spells.mjs writes them under
// ../../src/main/resources/assets/slop_bosses/textures/effect/bula_*.png. Those that lie on the ground are laid over
// each block by itself (Paint.decal), so what is on them ends at 0.35 of their width from the middle.
import fs from'node:fs';
import{png}from'./bula_lib.mjs';

const out=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const clamp=v=>Math.max(0,Math.min(1,v)),hash=(x,y,s=0)=>{let h=Math.imul(x,374761393)+Math.imul(y,668265263)+Math.imul(s,1103515245)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
/** at gives [r,g,b] or [r,g,b,a], or nothing for an empty pixel. */
export function picture(name,w,h,at){const p=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)p.set([c[0],c[1],c[2],c[3]??255],(y*w+x)*4)}fs.writeFileSync(new URL('bula_'+name+'.png',out),png(w,h,p))}
/** The same for one on the ground: r from 0 in the middle to 1 at its edge, a the angle, d a pixel in shares of r. */
export const ground=(name,N,at)=>picture(name,N,N,(x,y)=>{const X=x+.5-N/2,Y=y+.5-N/2,r=Math.hypot(X,Y)/(N*.35);return r>1?null:at(r,Math.atan2(Y,X),x,y,1/(N*.35))});
const step=(ramp,v)=>ramp[Math.max(0,Math.min(ramp.length-1,Math.floor(v*ramp.length)))];
const TAU=Math.PI*2;
export const GOLD=[[92,50,14],[160,96,24],[224,154,48],[255,206,96],[255,240,186]];
export const GREEN=[[16,58,44],[34,112,72],[86,176,96],[150,226,130],[226,255,206]];

if(import.meta.url.endsWith(process.argv[1]?.split('/').pop())){
 // light, tinted by the game: a round glow in whole steps, streaks that run along a ray, and plain white
 picture('glow',32,32,(x,y)=>{const r=Math.hypot(x-15.5,y-15.5)/16,v=Math.round(clamp(1-r)**1.6*8)/8*255;return v?[v,v,v]:null});
 picture('streaks',16,64,(x,y)=>{const v=.42+.58*(hash(x,y>>4,1)*.5+hash(x,y>>3,2)*.5)*(hash(x,y>>2,3)>.2?1:.55),k=Math.round(v*6)/6*255;return[k,k,k]});
 picture('plain',4,4,()=>[255,255,255]);
 // the gaze: an iris, its pupil a slit
 ground('iris',96,(r,a,x,y,d)=>{const X=r*Math.cos(a),Y=r*Math.sin(a);if(Math.abs(X)<.17*(1-Math.min(1,Math.abs(Y)/.62)))return[4,18,12,235];
  if(r>.9)return[...GREEN[4],235];if(r>.8)return[...GREEN[0],150];const ray=hash(Math.floor((a+Math.PI)/TAU*40),0,4),v=.95-r*.75+.35*(ray-.5);return r<.66+ray*.14?[...step(GREEN,clamp(v)),215]:[...GREEN[0],110]});
 // the vortex: four arms of light that wind into the middle, and the rim of what will burst
 ground('spiral',256,(r,a,x,y,d)=>{if(r>1-2.6*d)return[...GOLD[4],245];if(r>1-5*d)return[...GOLD[1],200];
  const turn=((a/TAU*4+Math.log(r+.06)*2.1)%1+1)%1,wide=.3+.22*(1-r),n=hash(x>>1,y>>1,5);if(r<.07)return[...GOLD[4],255];
  if(turn<wide){const v=1-Math.abs(turn/wide-.45)*1.5;return v+n*.25<.2?null:[...step(GOLD,clamp(v*.95-r*.15+(n-.5)*.2)),225]}
  return n<.07?[...GOLD[1],170]:[30,16,8,70]});
}
