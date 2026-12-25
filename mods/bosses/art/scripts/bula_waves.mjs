// The pictures of Bula's crescent, rings and horses (#231), made like those in bula_spells.mjs. node bula_waves.mjs
import{picture}from'./bula_spells.mjs';

const clamp=v=>Math.max(0,Math.min(1,v)),hash=(x,y,s=0)=>{let h=Math.imul(x,374761393)+Math.imul(y,668265263)+Math.imul(s,1103515245)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const step=(ramp,v)=>ramp[Math.max(0,Math.min(ramp.length-1,Math.floor(clamp(v)*ramp.length)))];
const MOON=[[58,66,104],[96,108,158],[146,160,204],[200,210,236],[240,244,255]],FIRE=[[116,34,12],[190,72,16],[236,132,34],[255,196,76],[255,236,160]],PALE=[[92,108,124],[132,150,166],[176,194,208],[214,226,234]];
// the crescent: old, pitted silver, its outer edge bright
picture('crescent',48,48,(x,y)=>{const X=(x-23.5)/24,Y=(y-23.5)/24,r=Math.hypot(X,Y),inner=Math.hypot(X-.42,Y);if(r>1||inner<.78)return null;const edge=clamp((r-.8)/.2),n=hash(x>>1,y>>1,3);return step(MOON,.35+.55*edge+(n-.5)*.35-(n>.88?.3:0))});
// a flame wall, tileable from left to right: tongues of different height, dark at the foot
picture('fire',64,16,(x,y)=>{const up=15-y,t=k=>.5+.5*Math.sin((x/64*k)*Math.PI*2+k*k),high=5+6*t(5)*.6+5*t(11)*.5+2*hash(x>>1,0,7);return up>high?null:[...step(FIRE,1-up/high*.75+(hash(x>>1,y>>1,8)-.5)*.3),up>high-2?170:235]});
// mist on a lane, tileable both ways
picture('mist',32,32,(x,y)=>{const w=(a,b,p)=>Math.sin(((x*a+y*b)/32)*Math.PI*2+p),v=.5+.22*w(1,1,0)+.18*w(-1,2,1.7)+.14*w(3,-1,.6)+(hash(x>>1,y>>1,9)-.5)*.25;return[...step(PALE,v),Math.round(clamp(v)*5)*32]});
// a horse's skin, with ribs that show through
picture('horse',16,16,(x,y)=>{const n=hash(x,y,11);return step(PALE,.55+.3*(n-.5)-(x%4==0&&y>3&&y<12?.4:0)-y/15*.25)});
