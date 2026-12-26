// The shard of the sky that calls Celophane back: a splinter of the broken pane. One side is the blue day, the other
// the night behind it with its stars, and the broken edge is gold. node sky_shard.mjs [preview.png] writes the
// textures and the model into assets/slop_bosses, and a large picture of all of them if asked.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';
const ASSETS=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url);
const N=32,FRAMES=8;
const hex=s=>[1,3,5].map(i=>parseInt(s.slice(i,i+2),16));
// The night is that of the broken sky (SkyTextures).
const NIGHT=['#04020c','#090519','#120a2c','#1f0f45','#34155e','#571e70','#8a3680','#c05a8c'].map(hex);
const DAY=['#1c4fae','#2766c6','#3580d8','#4a9be6','#69b5ef','#92cff6','#bfe5fb','#e6f6ff'].map(hex);
const GOLD=['#6e3f14','#a8691f','#dc9e36','#f8d169','#fff2b8'].map(hex),WHITE=[255,255,255];
const BAYER=[[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]];
const mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),clamp=(v,a=0,b=1)=>Math.max(a,Math.min(b,v));
/** A color of the ramp, its steps dithered as in the sky. */
const ramp=(colors,t,x,y)=>{const v=clamp(t)*(colors.length-1),i=Math.floor(v);return colors[Math.min(colors.length-1,i+(v-i>(BAYER[y&3][x&3]+.5)/16?1:0))]};

// ---- the splinter: its outline, and the ridge between its two facets
const OUT=[[27,0],[28.2,6.5],[24.2,12.5],[25.8,18.5],[17.2,24.8],[14.6,28.2],[8,32],[8.8,25.4],[3.6,20.4],[8.4,14.6],[9.4,9.6],[18,7]];
const RIDGE=[[27,0],[19.5,11],[14.5,18.5],[8,32]];
const side=(p,a,b)=>(b[0]-a[0])*(p[1]-a[1])-(b[1]-a[1])*(p[0]-a[0]);
const inside=p=>{let c=false;for(let i=0,j=OUT.length-1;i<OUT.length;j=i++){const[a,b]=[OUT[i],OUT[j]];if(a[1]>p[1]!=b[1]>p[1]&&p[0]<(b[0]-a[0])*(p[1]-a[1])/(b[1]-a[1])+a[0])c=!c}return c};
const away=(p,a,b)=>{const d=[b[0]-a[0],b[1]-a[1]],t=clamp(((p[0]-a[0])*d[0]+(p[1]-a[1])*d[1])/(d[0]**2+d[1]**2));return Math.hypot(p[0]-a[0]-t*d[0],p[1]-a[1]-t*d[1])};
const mid=(x,y)=>[x+.5,y+.5];
const mask=[...Array(N)].map((_,y)=>[...Array(N)].map((_,x)=>inside(mid(x,y))));
const has=(x,y)=>!!mask[y]?.[x];
/** How many texels it is to the edge, 0 on the rim. */
const depth=[...Array(N)].map((_,y)=>[...Array(N)].map((_,x)=>{if(!has(x,y))return-1;for(let r=1;r<N;r++)for(let j=-r;j<=r;j++)for(let i=-r;i<=r;i++)if(Math.abs(i)+Math.abs(j)<=r&&!has(x+i,y+j))return r-1;return N}));
/** Which facet a texel lies on: the edge of the outline that is nearest, seen from the ridge. */
const facet=(x,y)=>{const p=mid(x,y);let best=0,least=1e9;OUT.forEach((a,i)=>{const d=away(p,a,OUT[(i+1)%OUT.length]);if(d<least){least=d;best=i}});return best};
/** Whether a texel is on the facet that catches the light. */
const lit=(x,y)=>{const p=mid(x,y);let d=1e9,s=0;RIDGE.forEach((b,i)=>{if(!i)return;const a=RIDGE[i-1],n=away(p,a,b);if(n<d-1e-6){d=n;s=side(p,a,b)}});return s>0};
/** The light comes from the upper left, as in all of the game's items. */
const light=i=>{const a=OUT[i],b=OUT[(i+1)%OUT.length],n=[b[1]-a[1],a[0]-b[0]],l=Math.hypot(...n);return(n[0]*-.6+n[1]*-.8)/l};
/** The edge: gold, brighter where the light falls. */
const rim=(x,y)=>GOLD[clamp(Math.round(2.3+light(facet(x,y))*1.8),1,4)];

// ---- what each side shows
const STARS=[[21,9,2,0],[25,4,1,3],[14,12,1,5],[11,19,2,4],[18,15,1,1],[7,20,1,6],[15,23,1,2],[22,17,1,7],[11,27,1,5],[16,10,1,2],[19,20,1,0],[11,14,1,6]];
const night=(x,y,f)=>{
 // violet light gathers along a band, as in the sky she comes from
 const band=Math.abs((x-16)*.75+(y-16)*.62-2+Math.sin(y*.55)*1.3),glow=clamp(1-band/7.5);
 let c=ramp(NIGHT,.1+glow*.62+(y/N)*.12+(lit(x,y)?.07:0),x,y);
 for(const[sx,sy,size,phase]of STARS){const d=Math.abs(x-sx)+Math.abs(y-sy),k=.5+.5*Math.cos((f/FRAMES+phase/8)*Math.PI*2);
  if(!d)c=mix(GOLD[3],WHITE,.35+.65*k);else if(size==2&&d==1)c=mix(c,GOLD[4],.35+.5*k);else if(size==2&&d==2&&(x==sx||y==sy))c=mix(c,GOLD[3],.4*k)}
 return c};
const puff=(x,y,cx,cy,rx,ry)=>1-Math.hypot((x-cx)/rx,(y-cy)/ry);
const day=(x,y)=>{
 let c=ramp(DAY,.06+(y/N)*.56+(lit(x,y)?.16:0),x,y);
 const cloud=Math.max(puff(x,y,13,20.5,4.5,2.2),puff(x,y,16.5,19,3.6,2.8),puff(x,y,20,20.8,4,1.8),puff(x,y,21.5,10.5,3.2,1.2),puff(x,y,19.8,9.7,2.2,1.4));
 if(cloud>.42)c=WHITE;else if(cloud>.12)c=DAY[7];else if(cloud>0)c=DAY[6];
 return c};
/** Glass over it: a bevel inside the rim, and one streak of light. */
const glass=(c,x,y)=>{const d=depth[y][x],l=light(facet(x,y));
 if(d==1)c=mix(c,l>0?WHITE:[10,6,30],Math.abs(l)*.42+.06);
 const s=x+y*.55;if(d>1&&s>18&&s<19.6)c=mix(c,WHITE,.3);
 return c};
const paint=(w,h,at)=>{const o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=at(x,y);if(c)o.set([...c,255],(y*w+x)*4)}return o};
const sideOf=show=>(x,y)=>{const f=Math.floor(y/N);y%=N;return!has(x,y)?null:depth[y][x]==0?rim(x,y):glass(show(x,y,f),x,y)};
// The icon can only show one side, so in it the day breaks open and lets the night through.
const TEAR=[[27,0],[21.5,7],[22,11],[15.5,15],[16.5,19.5],[11.5,23],[8,32]];
const tear=(x,y)=>{const p=mid(x,y);let d=1e9,s=0;TEAR.forEach((b,i)=>{if(!i)return;const a=TEAR[i-1],n=away(p,a,b);if(n<d-1e-6){d=n;s=Math.sign(side(p,a,b))}});return d*s};
const both=(x,y)=>{const f=Math.floor(y/N);y%=N;if(!has(x,y))return null;if(depth[y][x]==0)return rim(x,y);const t=tear(x,y);
 if(Math.abs(t)<.62)return GOLD[4];if(Math.abs(t)<1.25&&t<0)return GOLD[2];return glass(t>0?day(x,y):night(x,y,f),x,y)};

const image=(name,at,frames)=>{const url=new URL(`textures/item/${name}.png`,ASSETS),px=paint(N,N*frames,at);fs.writeFileSync(url,png(N,N*frames,px));
 const meta=new URL(url.href+'.mcmeta');if(frames>1)fs.writeFileSync(meta,JSON.stringify({animation:{frametime:5,interpolate:true}},null,2)+'\n');return px};
const pictures=[image('sky_shard_night',sideOf(night),FRAMES),image('sky_shard_day',sideOf(day),1),image('sky_shard',both,FRAMES)];

// ---- the model: rows of texels, thicker toward the middle, so that it is a piece of glass and not a card
const elements=[],T=16/N,r=v=>+v.toFixed(3);
for(const[least,half]of[[0,.35],[3,.75]])for(let y=0;y<N;y++)for(let x=0;x<N;x++){
 const in_=i=>(depth[y]?.[i]??-1)>=least;if(!in_(x)||in_(x-1))continue;let e=x;while(in_(e+1))e++;
 const free=j=>{for(let i=x;i<=e;i++)if((depth[j]?.[i]??-1)<least)return true;return false};
 const u0=r(x*T),u1=r((e+1)*T),v0=r(y*T),v1=r((y+1)*T);
 // each half in its own sky, so that no blue shows at the steps of the night
 for(const[look,out,from,to]of[['#night','south',8,8+half],['#day','north',8-half,8]]){
  const texture=look,faces={[out]:{uv:out=='south'?[u0,v0,u1,v1]:[u1,v0,u0,v1],texture},west:{uv:[u0,v0,r(u0+T),v1],texture},east:{uv:[r(u1-T),v0,u1,v1],texture}};
  if(free(y-1))faces.up={uv:[u0,v0,u1,v1],texture};if(free(y+1))faces.down={uv:[u0,v0,u1,v1],texture};
  elements.push({from:[u0,r(16-v1),r(from)],to:[u1,r(16-v0),r(to)],faces})}}
const hold=(rotation,translation,scale)=>({rotation,translation,scale:[scale,scale,scale]});
const model={gui_light:'front',textures:{night:'slop_bosses:item/sky_shard_night',day:'slop_bosses:item/sky_shard_day',particle:'slop_bosses:item/sky_shard_day'},
 display:{
  thirdperson_righthand:hold([0,-90,8],[0,5.5,1.5],.8),thirdperson_lefthand:hold([0,90,-8],[0,5.5,1.5],.8),
  firstperson_righthand:hold([0,-25,5],[-1.2,4.2,-1],.5),firstperson_lefthand:hold([0,-25,5],[-1.2,4.2,-1],.5),
  ground:hold([0,0,0],[0,3,0],.9),fixed:hold([0,180,0],[0,0,0],1),head:hold([0,180,0],[0,13,7],1)},
 elements};
// One line for each piece keeps the file readable.
const{elements:list,...rest}=model;
fs.writeFileSync(new URL('models/item/sky_shard_solid.json',ASSETS),JSON.stringify(rest,null,2).replace(/\n}$/,',\n  "elements": [\n'+list.map(e=>'    '+JSON.stringify(e)).join(',\n')+'\n  ]\n}\n'));
fs.writeFileSync(new URL('models/item/sky_shard.json',ASSETS),JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'slop_bosses:item/sky_shard'}},null,2)+'\n');

if(process.argv[2]){const Z=10,W=N*Z*3,o=paint(W,N*Z,(x,y)=>{const k=Math.floor(x/N/Z),i=(Math.floor(y/Z)*N+Math.floor(x/Z)%N)*4,p=pictures[k];return p[i+3]?[...p.slice(i,i+3)]:k==1?[139,139,139]:[58,54,66]});fs.writeFileSync(process.argv[2],png(W,N*Z,o))}
