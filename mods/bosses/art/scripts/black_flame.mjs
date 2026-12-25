// The textures of Morwenna's pillars: a total eclipse that burns. A black heart, a thin blinding rim where the
// black ends, and a corona around it that frays out in thin streamers. node black_flame.mjs [gold|red] writes them
// into assets/slop_bosses: the corona mostly white-gold, or mostly red-orange like the rim of her black sun.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const MOOD=process.argv[2]??'red';
// SUN and SALMON are the rim of her own sun.
const BLACK=[6,3,2],WHITE=[255,250,228],GOLD=[255,214,118],ORANGE=[255,138,38],SALMON=[255,150,112],SUN=[232,76,58],RED=[190,30,30],DEEP=[112,12,16];
// The corona from the heart outward: a color up to that share of the way out.
const CORONA=MOOD=='gold'?[[.34,WHITE],[.62,GOLD],[.82,ORANGE],[1.01,RED]]:[[.14,GOLD],[.36,ORANGE],[.5,SALMON],[.72,SUN],[.9,RED],[1.01,DEEP]];
const color=t=>(CORONA.find(([to])=>t<to)??CORONA.at(-1))[1];
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const image=(name,w,h,at)=>{const o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)o.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL('black_flame_'+name+'.png',OUT),png(w,h,o))};
// noise that repeats every w across and h down
const noise=(x,y,w,h,cw,ch,s)=>{const gx=w/cw,gy=h/ch,i=Math.floor(x/cw),j=Math.floor(y/ch),f=x/cw-i,g=y/ch-j,v=(a,b)=>hash(((a%gx)+gx)%gx,((b%gy)+gy)%gy,s);
 return(v(i,j)*(1-f)+v(i+1,j)*f)*(1-g)+(v(i,j+1)*(1-f)+v(i+1,j+1)*f)*g};
// The heart, repeating from top to bottom: black, with the rim down both ragged sides.
image('core',24,64,(x,y)=>{const inset=s=>Math.round(noise(0,y,4,64,4,8,s)*3+noise(0,y,4,64,4,2,s+1)*1.4-.6);
 const d=Math.min(x-inset(3),23-inset(7)-x);if(d<0)return null;if(d==0)return WHITE;if(d==1)return noise(x,y,24,64,4,4,9)>.55?WHITE:GOLD;
 return BLACK});
// The corona behind it, 40 wide of which the heart covers the middle 24 or so.
image('flame',40,64,(x,y)=>{const side=x<20?0:1,d=Math.abs(x-19.5),from=10.5,reach=14+noise(side*16,y,32,64,16,8,21)*5.5+noise(side*16,y,32,64,16,2,23)*1.5;
 if(d<from||d>reach)return null;const t=(d-from)/(reach-from),streak=noise(x,y,40,64,2,16,31);
 if(t>.45&&streak<.3+(t-.45)*.8)return null;return color(Math.max(0,Math.min(1,t+(.5-noise(x,y,40,64,4,8,41))*.35)))});
// A tongue of the crown: black inside the same rim, with a little of the corona around it.
image('tip',16,16,(x,y)=>{const up=(15-y)/15,half=7.8*Math.pow(1-up,.8)+(hash(x>>1,y>>1,5)-.5)*1.6,d=half-Math.abs(x-7.5);
 if(d<0)return null;if(d<1.1)return color(.4+up*.55);if(d<2.2)return up>.8?color(.3):WHITE;return BLACK});
// A streamer: long and thin, from the rim out into the dark.
image('streamer',4,24,(x,y)=>{const up=(23-y)/23,half=2*(1-up)+.45,d=Math.abs(x-1.5);if(d>half)return null;
 if(up>.6&&hash(0,y,17)<up-.45)return null;return color(Math.min(1,up*1.05+d*.12))});
// The warning: a small eclipse. A bright ring with short rays, and a dark disc inside it.
const rays=(x,y)=>{const dx=x-15.5,dy=y-15.5;return[Math.hypot(dx,dy),(Math.atan2(dy,dx)/Math.PI*8+16)%1,Math.floor((Math.atan2(dy,dx)/Math.PI*8+16))%16]};
const ring=(x,y)=>{const[r,a,k]=rays(x,y);if(r>15.9)return null;
 if(r>13.6)return r<14.6||Math.abs(a-.5)<.34-(r-14.6)*.2+(k%3==0?.14:0)?color(MOOD=='gold'?(r-13.6)/2.6+.3:(r-13.6)/2.6+.1):null;
 if(r>12.1)return WHITE;if(r>10.6)return BLACK;return(x+y)%2?null:BLACK};
image('ring',32,32,ring);
// The black that covers it as the time runs out.
image('fill',32,32,(x,y)=>{const r=Math.hypot(x-15.5,y-15.5);if(r>15.8)return null;return r>14?GOLD:BLACK});
// The last moment: the stone of a diamond ring, drawn over the mark and a little wider than it, so that it sits on the rim.
image('diamond',32,32,(x,y)=>{const dx=x-23,dy=y-8,r=Math.hypot(dx,dy);
 if(r<3.6||(Math.abs(dx)<1.5&&Math.abs(dy)<8.5-Math.abs(dx)*2)||(Math.abs(dy)<1.5&&Math.abs(dx)<8.5-Math.abs(dy)*2))return WHITE;
 return r<5?GOLD:null});
