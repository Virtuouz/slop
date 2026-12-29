// node ember_item.mjs. Writes the ember (items.mjs) as the game reads it: the hand, the coal in five strengths, each a
// loop of frames, the coal gone cold, and the models that choose between them.
import fs from'node:fs';import{png,noise,cl,hex}from'./kit.mjs';import{ember,coalHeat,HEAT}from'./items.mjs';
const RES=new URL('../../src/main/resources/assets/slop_vigils/',import.meta.url).pathname,TEX=RES+'textures/item/ember/',S=32,FRAMES=16,MILLIS=110,LOOP=FRAMES*MILLIS/1000,LEVELS=5;
for(const d of[TEX,RES+'models/item/ember',RES+'moving/item/ember',RES+'textures/particle'])fs.mkdirSync(d,{recursive:true});
fs.writeFileSync(RES+'textures/particle/spark.png',png(4,4,new Uint8ClampedArray(64).fill(255)));
// round towards the middle, in pixels
const lumpDepth=(x,y)=>Math.max(3,Math.round(7-Math.hypot(x-16,y-14.2)*.6));
const save=(name,pics,depth)=>{const h=S*pics.length,c=new Uint8ClampedArray(S*h*4),d=new Uint8ClampedArray(S*h*4);pics.forEach((p,n)=>{for(let i=0;i<S*S;i++){if(p.c[i*4+3]<100)continue;const k=(n*S*S+i)*4,g=32*depth(i%S+.5,(i/S|0)+.5);c.set([p.c[i*4],p.c[i*4+1],p.c[i*4+2],p.g[i]?254:255],k);d.set([g,g,g,255],k)}});
 fs.writeFileSync(TEX+name+'.png',png(S,h,c));fs.writeFileSync(TEX+name+'_depth.png',png(S,h,d))};
const front=(x,y)=>y<24&&Math.abs(x-17)<4.5;
save('hand',[ember(S,0,'hand')],(x,y)=>front(x,y)?7:y>22?6:4);
const paint=k=>[...HEAT[k],k>1?1:0];
for(let l=1;l<=LEVELS;l++){const life=l/LEVELS;save('coal_'+l,[...Array(FRAMES)].map((_,f)=>{const t=f/FRAMES*LOOP,w=f/FRAMES;
 return ember(S,0,'coal',(x,y,lump)=>{const v=coalHeat(x,y,lump,t+LOOP)*(1-w)+coalHeat(x,y,lump,t)*w;return paint(cl((v*(.62+.38*life)-.13*(1-life))*7,0,6)|0)})}),lumpDepth)}
const ASH=hex('#141213 #1f1c1d #2d2a2a #3f3b3a #56514e #6e6863');
{const hand=ember(S,0,'hand'),coal=ember(S,0,'coal',(x,y,lump)=>[...ASH[cl(((1-lump/9)*.5+noise(x*.55,y*.55+3)*.6-.05)*6,0,5)|0],0]);for(let i=0;i<S*S;i++)if(coal.c[i*4+3])hand.c.set(coal.c.subarray(i*4,i*4+4),i*4);const on=coal.c;save('cold',[hand],(x,y)=>on[((y|0)*S+(x|0))*4+3]?lumpDepth(x,y):front(x,y)?7:y>22?6:4)}
const json=(f,o)=>fs.writeFileSync(RES+f+'.json',JSON.stringify(o,null,2)+'\n'),id='slop_vigils:item/ember/';
const hold=(r,t,s)=>({rotation:r,translation:t,scale:[s,s,s]});
// Upright and facing out, wherever the hand is.
const held={firstperson_righthand:hold([0,-12,0],[-1.5,3.6,0],.5),firstperson_lefthand:hold([0,-12,0],[-1.5,3.6,0],.5),thirdperson_righthand:hold([90,0,0],[0,1.5,-2],.5),thirdperson_lefthand:hold([90,0,0],[0,1.5,-2],.5)};
const moving=(name,level,millis)=>json('moving/item/ember/'+name,{still:id+'hand',loops:[{frames:id+'coal_'+level,millis}]});
json('models/item/ember',{parent:'minecraft:item/generated',textures:{layer0:id+'cold'},display:held,overrides:[...[...Array(LEVELS)].map((_,i)=>({predicate:{'slop_vigils:glow':i?i/LEVELS:1e-6},model:id+(i+1)})),{predicate:{'slop_vigils:breath':1},model:id+'breath'}]});
for(let l=1;l<=LEVELS;l++){json('models/item/ember/'+l,{parent:'minecraft:item/generated',textures:{layer0:id+'hand'},display:held});moving(l,l,MILLIS)}
// Before the mouth. The game moves nothing in one's own view then, so the model does.
json('models/item/ember/breath',{parent:'minecraft:item/generated',textures:{layer0:id+'hand'},display:{...held,firstperson_righthand:hold([0,0,0],[0,-3,-8],.3),firstperson_lefthand:hold([0,0,0],[0,-3,-8],.3),thirdperson_righthand:hold([0,180,0],[0,3,1],.5),thirdperson_lefthand:hold([0,180,0],[0,3,1],.5)}});moving('breath',LEVELS,60);
