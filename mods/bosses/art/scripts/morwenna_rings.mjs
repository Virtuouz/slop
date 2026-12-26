// The textures of Morwenna's rings of fire and of her nuns' health: the same eclipse as in black_flame.mjs, black with
// a blinding rim and a red-orange corona. node morwenna_rings.mjs writes them into assets/slop_bosses.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=new URL('../../src/main/resources/assets/slop_bosses/textures/effect/',import.meta.url);
const BLACK=[6,3,2],SOOT=[22,9,7],WHITE=[255,250,228],GOLD=[255,214,118],ORANGE=[255,138,38],SALMON=[255,150,112],SUN=[232,76,58],RED=[190,30,30],DEEP=[112,12,16];
const CORONA=[[.14,GOLD],[.36,ORANGE],[.5,SALMON],[.72,SUN],[.9,RED],[1.01,DEEP]];
const color=t=>(CORONA.find(([to])=>t<to)??CORONA.at(-1))[1];
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const image=(name,w,h,at)=>{const o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)o.set([...c,255],(y*w+x)*4)}fs.writeFileSync(new URL(name+'.png',OUT),png(w,h,o))};
// noise that repeats every w across
const line=(x,w,step,s)=>{const n=w/step,i=Math.floor(x/step),f=x/step-i,g=f*f*(3-2*f);return hash(((i%n)+n)%n,0,s)*(1-g)+hash((((i+1)%n)+n)%n,0,s)*g};

// A wall of flame that closes around: four moments of 96 by 88, one under the other. Each repeats sideways. As fine as
// her pillars, some 16 pixels a block. Out of a closed black body stand slim tongues that lean and curl, apart from each
// other, so that who is behind it still sees over and between them. The rim runs along every edge, the corona frays out
// over it, and the foot is torn: the lowest pixels are in the ground.
const W=96,H=88,TONGUES=13;
const body=(x,s)=>30+line(x,W,16,s)*9+line(x,W,4,s+1)*5;
const wall=moment=>{const s=100+moment*10,m=[...Array(W)].map(()=>new Uint8Array(H));
 for(let x=0;x<W;x++)for(let up=0;up<body(x,s);up++)m[x][up]=1;
 for(let i=0;i<TONGUES;i++){const at=(i+.5+(hash(i,1,s)-.5)*.7)*W/TONGUES,tall=46+Math.pow(hash(i,2,s),1.3)*33,wide=2.8+hash(i,3,s)*2.8,lean=(hash(i,4,s)-.5)*11,turn=hash(i,5,s)*6.3;
  for(let up=20;up<tall;up++){const t=(up-20)/(tall-20),mid=at+lean*t*t+Math.sin(turn+t*5)*1.9*t,half=wide*Math.pow(1-t,.62)*(1.25-.35*Math.sin(t*7+turn));
   for(let x=Math.round(mid-half);x<=mid+half;x++)m[((x%W)+W)%W][up]=1}}
 // How far it is to the nearest pixel of the other kind.
 const far=(x,up,kind)=>{let d=9;for(let i=-6;i<=6;i++)for(let j=-9;j<=6;j++){const y=up+j;if(y<0||y>=H)continue;if(m[((x+i)%W+W)%W][y]==kind)d=Math.min(d,Math.hypot(i,kind&&j<0?j*.6:j))}return d};
 return(x,up)=>{
  // The foot: torn, with single pixels and embers under it.
  const foot=6+line(x,W,12,s+12)*5+line(x,W,3,s+13)*6;
  if(up<foot&&hash(x,up,s+3)>.15+(up/foot)**2*.6)return hash(x,up,s+4)>.94?(hash(up,x,s)>.5?SUN:DEEP):null;
  if(up<foot+3&&hash(x>>1,up,s+5)>.95)return SUN;
  if(m[x][up]){const d=far(x,up,0);
   if(d<1.1)return up>50?GOLD:hash(x,up>>1,s+6)>.45?WHITE:GOLD;if(d<1.5)return ORANGE;if(d<2.3)return hash(x,up>>1,s+7)>.4?SUN:RED;
   return hash(x,up>>2,s+8)>.988?RED:hash(x>>1,up>>3,7)>.84?SOOT:BLACK}
  const d=far(x,up,1),reach=1.4+line(x,W,3,s+9)*3.6;
  if(d<=reach)return d>1.5&&hash(x,up>>2,s+10)<d*.16?null:color(.2+Math.min(.8,d/reach*.7));
  // Sparks over it.
  return up>40&&hash(x,up,s+11)>.992?(hash(up,x,s)>.5?SUN:RED):null}};
const moments=[0,1,2,3].map(wall);
image('black_flame_wall',W,H*4,(x,y)=>moments[Math.floor(y/H)](x,H-1-y%H));

// The ground under the flames, across the ring from top to bottom: black that frays out at both sides, and embers.
{const w=64,h=48,o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const side=Math.min(y,h-1-y)+.5,left=side/(5+line(x,w,8,71)*7+line(x,w,2,72)*3);
 const ash=Math.min(1,left)*(.8+.4*hash(x,y,73)),glows=hash(x,y,76)>(left<1?.96:.99)&&side>2;if(ash<.12&&!glows)continue;const crack=Math.abs(Math.sin((x+line(y,h,6,74)*11)*Math.PI/16)+Math.sin((y+line(x,w,8,75)*11)*Math.PI/12));
 o.set([...(glows?(hash(y,x,77)>.4?SUN:ORANGE):crack<.07?SUN:crack<.16?DEEP:BLACK),glows?255:Math.round(Math.min(1,ash)*6)*40],(y*w+x)*4)}
fs.writeFileSync(new URL('black_flame_scorch.png',OUT),png(w,h,o))}

// The border of a mark: along it sideways, the burning side below. A white-hot line, rays out of it.
image('black_flame_border',32,8,(x,y)=>{const out=7-y;if(out<2)return out==0?ORANGE:WHITE;if(out<3)return GOLD;const long=3+Math.round((x%8==3||x%8==4)?4:line(x,32,2,51)*2.4);return out<=long?color((out-2)/5):null});
// What the time fills the mark with: the black of the pillars' marks, with cracks that glow.
image('black_flame_ground',32,32,(x,y)=>{const crack=Math.abs(Math.sin((x+line(y,32,4,61)*9)*Math.PI/16)+Math.sin((y+line(x,32,4,62)*9)*Math.PI/16));return crack<.07?SUN:crack<.15?DEEP:BLACK});

// A nun's health: 32 by 5 for the empty bar with its rim, and below it what is left, inside of the rim.
image('nun_bar',32,10,(x,y)=>{if(y<5){const end=Math.min(x,31-x),side=Math.min(y,4-y);return end+side<1?null:side==0||end==0?SUN:BLACK}
 const r=y-5;return r<1||r>3?null:r==1?GOLD:r==3?SUN:ORANGE});
