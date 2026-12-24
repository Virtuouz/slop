// The brother who is you. Two layers that move as one, on the same bone names and animations:
//  - frater_474_mirror(_slim).geo.json: the vanilla player's boxes and 64x64 skin layout, outer layer included. Its
//    texture is the skin of whoever looks. Nothing is drawn into it. What is wrong comes from bones: the legs are
//    scaled away and short cut boxes (upper half of the leg UVs) stand in, bands of the face and chest
//    stand off to the side (own boxes on the skin's UVs), and the head lies too far over.
//  - frater_474_mirror_overlay.geo.json: our own texture: night where each band has left, light in two eye holes,
//    threads where the shins should be.
// The renderer should scale him by 0.9375, as vanilla does a player. The test skins are our own.
import fs from'node:fs';
import{Model,FACES,png,sh,h2,strut,at,rng}from'./frater_474_lib.mjs';
import{out,seedOf,LIGHT,DIM,VOID,L,wave,strike}from'./frater_474.mjs';

// ---- the vanilla layout: name, box origin in model units, size, uv, uv of the outer layer, its inflate
const layout=slim=>{const a=slim?3:4;return[['head',[-4,24,-4],[8,8,8],[0,0],['hat',[32,0],.5],[0,24,0],'body'],
 ['body',[-4,12,-2],[8,12,4],[16,16],['jacket',[16,32],.25],[0,24,0],'waist'],
 ['rightArm',[4,12,-2],[a,12,4],[40,16],['rightSleeve',[40,32],.25],[5,22,0],'body'],
 ['leftArm',[-4-a,12,-2],[a,12,4],[32,48],['leftSleeve',[48,48],.25],[-5,22,0],'body'],
 ['rightLeg',[0,0,-2],[4,12,4],[0,16],['rightPants',[0,32],.25],[2,12,0],'root'],
 ['leftLeg',[-4,0,-2],[4,12,4],[16,48],['leftPants',[0,48],.25],[-2,12,0],'root']]};
const boxRects=([u,v],[w,h,d])=>Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,a,b]=F.r(w,h,d);return[f,[u+x,v+y,a,b]]}));
/** A part of each face of a box: the rows from `top`, `rows` high (sides), for the sides and caps of a cut box. */
const cut=(uv,size,top,rows)=>Object.fromEntries(Object.entries(boxRects(uv,size)).map(([f,[x,y,w,h]])=>[f,f=='up'||f=='down'?[x,y,w,h]:[x,y+top,w,rows]]));

// ---- our own test skins
const skin=({body,hair,shirt,trim,legs,boots,eye,long,band},slim)=>{const t=new Uint8ClampedArray(64*64*4),R=rng(band?9:4),
 paint=(uv,size,fn,only)=>{for(const[f,[x,y,w,h]]of Object.entries(boxRects(uv,size)))for(let j=0;j<h;j++)for(let i=0;i<w;i++){const c=fn(f,i,j,w,h);if(c)t.set([...sh(c,.92+R()*.14),255],((y+j)*64+x+i)*4)}};
 for(const[n,,size,uv,[,ouv]]of layout(slim)){
  if(n=='head'){paint(uv,size,(f,i,j)=>{if(f=='up'||f=='back'||f=='south')return hair;if(f=='down')return body;if(j<2+(f!='north'?long:0))return hair;if(f!='north')return body;
     if(j==2&&(i<1+long/2||i>6))return hair;if(j==4&&(i==1||i==6))return[236,232,224];if(j==4&&(i==2||i==5))return eye;if(j==3&&i>0&&i<7&&i!=3&&i!=4)return sh(hair,.8);if(j==6&&i>2&&i<5)return sh(body,.62);if(j==5&&i>2&&i<5)return sh(body,.86);return body});
   paint(ouv,size,(f,i,j)=>{if(band)return j==1&&f!='up'&&f!='down'?trim:null;if(f=='up')return sh(hair,1.12);if(f=='south'&&j<7)return sh(hair,1.1);if((f=='east'||f=='west')&&(j<2||(j<7&&i<3===(f=='west'))))return sh(hair,1.1);return f=='north'&&j<1?hair:null})}
  else if(n=='body'){paint(uv,size,(f,i,j)=>j==10?trim:j>10?legs:f=='north'&&Math.abs(i-3.5)<1&&j<3?body:shirt);paint(ouv,size,(f,i,j,w)=>(f=='north'&&Math.abs(i-j*.6-1)<1.2)||(f=='south'&&Math.abs(w-1-i-j*.6-1)<1.2)||j==0?trim:null)}
  else if(n.endsWith('Arm')){paint(uv,size,(f,i,j)=>f=='down'?body:j>8?body:j==8?trim:shirt);paint(ouv,size,(f,i,j)=>j<3&&f!='down'?sh(shirt,1.25):null)}
  else{paint(uv,size,(f,i,j)=>j>8||f=='down'?boots:legs);paint(ouv,size,(f,i,j)=>j==8||j==9?sh(boots,1.35):null)}}
 return t};
export const SKINS={a:{body:[196,148,120],hair:[142,62,40],shirt:[84,104,58],trim:[196,156,64],legs:[82,70,62],boots:[44,34,30],eye:[70,110,60],long:1},
 b:{body:[122,84,62],hair:[214,210,204],shirt:[150,74,48],trim:[214,196,160],legs:[58,52,76],boots:[96,70,44],eye:[60,44,32],long:0,band:1}};

// ---- the two layers
const bones=m=>{const B=(n,p,v)=>m.bone(n,p,v);B('root',null,[0,0,0]);B('waist','root',[0,12,0]);B('body','waist',[0,24,0]);B('head','body',[0,24,0]);return B};
/** Bands that have left their place: bone, part, uv of that part's front, its top row, the row inside it, front z. */
const SLICES=[['slice0','head',[8,8],32,2,-4.7],['slice1','head',[8,8],32,5,-4.7],['slice2','body',[20,20],24,3,-2.4]];
function mirror(slim,tex){const m=new Model('frater_474_mirror'+(slim?'_slim':''),64,64,1),B=bones(m),L_=layout(slim);
 const add=(b,from,size,faces,o={})=>{m.cube(b,from,size,null,o);const c=m.bones.find(q=>q.name==b).cubes.at(-1);c.faces=faces;c.uv=o.uv||[0,0];c.boxed=!!o.uv};
 for(const[n,from,size,uv,[on,ouv,inf],pivot,parent]of L_){if(!m.bones.some(b=>b.name==n))B(n,parent,pivot);add(n,from,size,boxRects(uv,size),{uv});B(on,n,pivot);add(on,from,size,boxRects(ouv,size),{uv:ouv,inflate:inf})}
 for(const[s,n,uv,ouv]of[[1,'right',[0,16],[0,32]],[-1,'left',[16,48],[0,48]]]){B(n+'Stump','root',[s*2,12,0]);const from=[s>0?0:-4,6,-2];
  add(n+'Stump',from,[4,6,4],cut(uv,[4,12,4],0,6),{});add(n+'Stump',from,[4,6,4],cut(ouv,[4,12,4],0,6),{inflate:.25})}
 // the bands
 SLICES.forEach(([n,on,[u,v],top,row,z])=>{B(n,on,[0,top-row-1,z]);const faces=Object.fromEntries(Object.keys(FACES).map(f=>[f,f=='north'||f=='south'?[u,v+row,8,2]:f=='up'||f=='down'?[u,v+row,8,1]:[u,v+row,1,2]]));
  add(n,[-4,top-row-2,z],[8,2,0],faces)});
 m.tex.set(tex);const q=Model.prototype.quads;m.quads=function(){const F=this.bones.flatMap(b=>b.cubes.flatMap(c=>Object.entries(FACES).filter(([,F])=>{const r=F.r(...c.size);return r[2]&&r[3]}).map(([f])=>c.faces[f])));return q.call(this).map((o,i)=>({...o,uv:F[i]}))};
 return m}
const per=faces=>Object.fromEntries(Object.entries(faces).map(([f,[x,y,w,h]])=>[f,f=='up'?{uv:[x+w,y+h],uv_size:[-w,-h]}:f=='down'?{uv:[x+w,y],uv_size:[-w,h]}:{uv:[x,y],uv_size:[w,h]}]));
function mirrorFiles(m){const geo=m.geo(),bb=m.bbmodel(),cs=m.bones.flatMap(b=>b.cubes);let i=0;for(const b of geo['minecraft:geometry'][0].bones)for(const q of b.cubes){const c=cs[i++];if(!c.boxed)q.uv=per(c.faces)}
 // Blockbench lists cubes in outliner order, so match them by their place
 for(const e of bb.elements){const c=cs.find(c=>e.from.every((v,k)=>v==c.from[k])&&e.inflate==c.inflate&&e.to.every((v,k)=>v==c.from[k]+c.size[k])&&!c.done&&!c.boxed);if(!c)continue;c.done=1;e.box_uv=false;
  for(const[f,[x,y,w,h]]of Object.entries(c.faces))e.faces[f].uv=f=='up'?[x+w,y+h,x,y]:f=='down'?[x+w,y,x,y+h]:[x,y,x+w,y+h]}
 bb.textures=bb.textures.slice(0,1);return{geo,bb}}

// our own layer
const night=(tear=0)=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length;return(x,y)=>{if(tear&&y>h*(1-tear*h2(x*5+s,2)))return[0,0,0,-1];return out(sh([22,24,38],[1.5,1,.7][(x+s)%3]),f,.12)}};
const gap=()=>()=>[...VOID,0];
/** A hole that goes in: a lid of shadow round it, black, and one thin glint far back. */
const hole=(f,w,h)=>(x,y)=>x==Math.floor(w*.6)&&y==Math.floor(h*.5)?[...LIGHT,1]:y==0||x==0||x==w-1?[34,22,24,0]:[...VOID,0];
function overlayModel(){const m=new Model('frater_474_mirror_overlay',128,128,2),B=bones(m),C=(b,p,s,mat,o)=>at(m,b,p,s,mat,o),S=(b,a,z,th,mat,name)=>strut(m,b,a,z,th,mat,name);
 // night where each band was, over the outer layer
 SLICES.forEach(([,on,,top,row])=>C(on,[0,top-row-1,on=='head'?-4.55:-2.3],[8,2,0],gap,{name:'gap'}));
 // two eye holes where his eyes were, a light in each
 for(const s of[-1,1]){C('head',[s*2,27.5,-4.62],[2,1,0],hole,{name:'eye'});m.bones.find(q=>q.name=='head').cubes.at(-1).px=4}
 for(const s of[-1,1]){B((s>0?'right':'left')+'Stump','root',[s*2,12,0]);for(let k=0;k<4;k++){const x=s*2+(k%2?1.2:-1.2),z=k<2?-1.2:1.2;
   S((s>0?'right':'left')+'Stump',[x,6,z],[x+s*(k-1.5)*.3,6-2.5-((k*3+s+5)%5)*.8,z],1,night(.5),'thread')}}
 m.pack();return m}

// ---- animations, shared by both layers
const gone={s:[[0,0],[L,0]]},tilt=(t=0)=>[0,0,33+t];
const still={rightLeg:gone,leftLeg:gone,
 head:{r:[[0,tilt()],[3,tilt()],[3.4,tilt(9)],[6,tilt(9)],[L,tilt()]],p:[[0,[0,.6,0]],[L,[0,.6,0]]]},
 // the bands lie a pixel out of true; the mouth creeps a second pixel and is suddenly back
 slice0:{p:[[0,[1,0,0]],[L,[1,0,0]]]},slice1:{p:[[0,[-1,0,0]],[1,[-1,0,0]],[5.5,[-2,0,0]],[5.55,[-1,0,0]],[L,[-1,0,0]]]},slice2:{p:[[0,[-1,0,0]],[L,[-1,0,0]]]},
 root:{p:wave([0,.8,0],1)},rightStump:{r:wave([3,0,2],1,.3)},leftStump:{r:wave([3,0,-2],1,.6)},rightArm:{r:wave([2,0,3],1)},leftArm:{r:wave([2,0,-3],1,.5)}};
// the same attack as his, on a player's joints
const gesture={rightLeg:gone,leftLeg:gone,head:{r:strike([0,0,33],[0,0,46]).map(([t,v])=>[t,t==0||t==4?tilt():v]),p:[[0,[0,.6,0]],[4,[0,.6,0]]]},
 rightArm:{r:strike([20,0,-6],[158,0,22])},leftArm:{r:strike([20,0,6],[92,0,-14])},body:{r:strike([8,0,0],[-7,0,0])},
 slice0:{p:strike([1,0,0],[2,0,0]).map(([t,v])=>[t,t==0||t==4?[1,0,0]:v])},slice1:{p:strike([-1,0,0],[-2,0,0]).map(([t,v])=>[t,t==0||t==4?[-1,0,0]:v])},slice2:{p:strike([-1,0,0],[-2,0,0]).map(([t,v])=>[t,t==0||t==4?[-1,0,0]:v])}};
export const ANIMS={idle:{length:L,loop:'loop',keys:still},gesture:{length:4,loop:'once',keys:gesture}};

const overlay=overlayModel();overlay.anims=ANIMS;
/** Both layers of him wearing a test skin. */
export function you(which,slim){const m=mirror(slim,skin(SKINS[which],slim));m.anims=ANIMS;return[m,overlay]}

const dir=new URL('../drafts/new_bosses/frater_474/',import.meta.url).pathname,write=(n,d)=>fs.writeFileSync(dir+n,d);
for(const[n,t]of Object.entries(SKINS))write('frater_474_testskin_'+n+'.png',png(64,64,skin(t,n=='b')));
for(const slim of[false,true]){const m=you(slim?'b':'a',slim)[0],{geo,bb}=mirrorFiles(m);write(m.id+'.geo.json',JSON.stringify(geo));write(m.id+'.bbmodel',JSON.stringify(bb))}
write('frater_474_mirror_overlay.geo.json',JSON.stringify(overlay.geo()));write('frater_474_mirror_overlay.bbmodel',JSON.stringify(overlay.bbmodel()));
write('frater_474_mirror_overlay.png',png(overlay.tw,overlay.th,overlay.tex));write('frater_474_mirror_overlay_glowmask.png',png(overlay.tw,overlay.th,overlay.glow));
write('frater_474_mirror.animation.json',JSON.stringify(overlay.gecko()));
console.log('mirror boxes',you('a')[0].bones.flatMap(b=>b.cubes).length,'+ overlay',overlay.bones.flatMap(b=>b.cubes).length);
