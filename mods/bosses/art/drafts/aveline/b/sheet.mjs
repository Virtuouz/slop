import fs from'node:fs';import{png}from'../../../../../mob-affixes/art/scripts/lib.mjs';import{scene,extent}from'./render.mjs';import{build}from'./model.mjs';import{pose,POSES}from'./poses.mjs';
const[,,st='1',yaw='155',sc='8',mode='day',pitch='6',crop]=process.argv,items=[];
for(const s of st.split(',')){const m=build(+s);m.pose=pose(m,POSES[s]);const e=extent(m,+yaw,+pitch);items.push({m,e});console.log(s,'boxes',m.bones.flatMap(b=>b.cubes).length,'rows',m.used,m.bounds().map(b=>b.join('..')).join(' | '))}
let x=20;for(const i of items){i.x=x-i.e[0]*sc;x+=(i.e[1]-i.e[0])*sc+30}
const top=Math.max(...items.map(i=>i.e[3]))*sc+15,low=Math.max(4,...items.map(i=>-i.e[2]))*sc,W=Math.ceil(x),H=Math.ceil(top+low+10);items.forEach(i=>i.y=top);
const im=scene(W,H,items,{yaw:+yaw,pitch:+pitch,scale:+sc,mode});
if(crop){const[a,b,w,h]=crop.split(',').map(Number),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)o.set(im.subarray(((y+b)*W+a)*4,((y+b)*W+a+w)*4),y*w*4);fs.writeFileSync('/tmp/claude-1000/s/583644040673/scratchpad/t.png',png(w,h,o))}
else fs.writeFileSync('/tmp/claude-1000/s/583644040673/scratchpad/t.png',png(W,H,im));console.log(W,H);
