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

// A wall of flame that closes around: four moments of 64 by 64, one under the other. Each repeats sideways.
// Black tongues with the rim along their torn edge, the corona fraying out over it, and gaps of embers low down.
const W=64,H=64;
const top=(x,s)=>{const tongue=Math.abs((x/8+line(x,W,16,s)*1.5)%1-.5)*2;return 22+line(x,W,16,s+1)*17+tongue*13+line(x,W,2,s+2)*4};
image('black_flame_wall',W,H*4,(x,y)=>{const moment=Math.floor(y/H),up=H-1-y%H,s=100+moment*10,edge=top(x,s);
 let d=1e9;for(let i=-5;i<=5;i++){const e=top((x+i+W)%W,s)-up;d=Math.min(d,e>0?Math.hypot(i,0)+(e<4?e:99):d);if(e<=0)d=Math.min(d,Math.abs(i))}
 const over=up-edge;
 if(over<=0){const near=Math.min(edge-up,d);return near<1?WHITE:near<1.6?GOLD:near<2.7?ORANGE:near<3.7?SUN:up<3&&hash(x>>1,up,s)>.5?SUN:hash(x>>1,(y%H)>>2,s+4)>.985?RED:up>edge*.55?BLACK:hash(x>>1,(y%H)>>3,7)>.7?SOOT:BLACK}
 const reach=6+line(x,W,4,s+5)*9;if(over>reach)return null;const t=over/reach;return t>.4&&hash(x,(y%H)>>2,s+6)<t*.75?null:color(.14+t*.86)});

// The border of a mark: along it sideways, the burning side below. A white-hot line, rays out of it.
image('black_flame_border',32,8,(x,y)=>{const out=7-y;if(out<2)return out==0?ORANGE:WHITE;if(out<3)return GOLD;const long=3+Math.round((x%8==3||x%8==4)?4:line(x,32,2,51)*2.4);return out<=long?color((out-2)/5):null});
// What the time fills the mark with: the black of the pillars' marks, with cracks that glow.
image('black_flame_ground',32,32,(x,y)=>{const crack=Math.abs(Math.sin((x+line(y,32,4,61)*9)*Math.PI/16)+Math.sin((y+line(x,32,4,62)*9)*Math.PI/16));return crack<.07?SUN:crack<.15?DEEP:BLACK});

// A nun's health: 64 by 8 for the empty bar with its rim, and below it what is left.
image('nun_bar',64,16,(x,y)=>{if(y<8){const end=Math.min(x,63-x),side=Math.min(y,7-y);if(end+side<1)return null;if(side==0||end==0)return x%2?SUN:ORANGE;if(side==1||end==1)return DEEP;return BLACK}
 const r=y-8;return r<2||r>5?null:r==2?GOLD:r==5?SUN:ORANGE});
