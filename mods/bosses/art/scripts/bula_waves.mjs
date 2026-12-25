// The pictures of Bula's crescent, rings and horses (#231), made like those in bula_spells.mjs. node bula_waves.mjs
import{picture}from'./bula_spells.mjs';

const clamp=v=>Math.max(0,Math.min(1,v)),hash=(x,y,s=0)=>{let h=Math.imul(x,374761393)+Math.imul(y,668265263)+Math.imul(s,1103515245)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const step=(ramp,v)=>ramp[Math.max(0,Math.min(ramp.length-1,Math.floor(clamp(v)*ramp.length)))];
const MOON=[[58,66,104],[96,108,158],[146,160,204],[200,210,236],[240,244,255]],FIRE=[[116,34,12],[190,72,16],[236,132,34],[255,196,76],[255,236,160]],PALE=[[92,108,124],[132,150,166],[176,194,208],[214,226,234]];
// the blade of the crescent, its edge at the top: white there, then old, pitted silver, dark at its back
picture('blade',64,16,(x,y)=>{if(y<2)return MOON[4];const n=hash(x>>1,y>>1,3);return step(MOON,.86-y/15*.6+(n-.5)*.22-(n>.9?.25:0))});
// a flame wall, tileable from left to right: tongues of different height, dark at the foot
picture('fire',64,16,(x,y)=>{const up=15-y,t=k=>.5+.5*Math.sin((x/64*k)*Math.PI*2+k*k),high=5+6*t(5)*.6+5*t(11)*.5+2*hash(x>>1,0,7);return up>high?null:[...step(FIRE,1-up/high*.75+(hash(x>>1,y>>1,8)-.5)*.3),up>high-2?170:235]});
// mist on a lane, tileable both ways
picture('mist',32,32,(x,y)=>{const w=(a,b,p)=>Math.sin(((x*a+y*b)/32)*Math.PI*2+p),v=.5+.22*w(1,1,0)+.18*w(-1,2,1.7)+.14*w(3,-1,.6)+(hash(x>>1,y>>1,9)-.5)*.25;return[...step(PALE,v),Math.round(clamp(v)*5)*32]});
// the hide of a horse of the dead: pale and smoky, cracked here and there like old bone
picture('horse',16,16,(x,y)=>{const n=hash(x>>1,y>>1,11),m=hash(x,y,12);return step(PALE,.72+.22*(n-.5)+.16*(m-.5)-(n>.93?.4:0))});
// what is broken out of its side: ragged gaps between a few ribs, each of its own length, with cold light inside
picture('ribs',32,20,(x,y)=>{const gaps=[[4,2,15],[9,4,18],[15,3,12],[21,5,10]],LIGHT=[[20,40,52],[52,120,138],[150,226,236]];
 for(const[at,from,to]of gaps){const bend=at+Math.round((y-from)*.28)+(hash(at,y>>1,13)>.6?1:0),d=x-bend;if(y>=from&&y<=to&&d>=0&&d<(hash(at,y>>1,14)>.4?3:2))return d==0?LIGHT[0]:step(LIGHT,.35+.65*Math.sin((y-from)/(to-from)*Math.PI))}return null});
// a torn lock of mane or tail, its root at the top
picture('lock',8,32,(x,y)=>{const long=14+18*hash(x>>1,0,15);return y>long||hash(x,y>>2,16)<.12?null:step(PALE,.75-(hash(x>>1,0,17)-.3)*.5)});
// a puff of mist in whole steps
picture('puff',24,24,(x,y)=>{const r=Math.hypot(x-11.5,y-11.5)/12,v=clamp(1-r-.22*hash(x>>1,y>>1,18));return v<.06?null:[...step(PALE,.6+.4*v),Math.round(Math.min(1,v*1.5)*5)*48]});
