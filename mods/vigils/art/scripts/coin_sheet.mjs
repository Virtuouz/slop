import{Tracer,Canvas,catcher,tr,rot,sc,chain,OUT,NIGHT}from'./kit.mjs';import{obol,ember,solid,asIm}from'./items.mjs';import{player}from'../../../packs/art/scripts/people.mjs';import{moor}from'./world.mjs';
const c=new Canvas(2400,1500),slot=(x,y,z,im)=>{const s=im.w*z+z*4;c.rect(x,y,s,s,[70,70,76]).rect(x+z,y+z,s-2*z,s-2*z,[150,150,152]);c.put(im,x+2*z,y+2*z,z)};
c.text("THE FERRYMAN'S OBOL",620,34,6).text('THE EMBER',1800,34,6);
c.put(asIm(obol(32,0)),60,110,14).put(asIm(obol(32,1)),600,110,14);c.text('FRONT: COINS ON ITS EYES',284,570,3).text('BACK: OAR AND WATER',824,570,3);
[0,.35,.7,1.05].forEach((t,i)=>c.put(asIm(ember(32,t)),1290+i%2*262,100+(i/2|0)*250,8));c.text('THE COAL NEVER STANDS STILL',1552,612,3);
slot(1100,200,3,asIm(obol(32,0)));slot(1100,330,3,asIm(obol(16,0)));c.text('32',1240,240,3).text('16',1190,350,3);slot(1960,200,6,asIm(ember(32,.2)));slot(1960,440,6,asIm(ember(16,.2)));c.text('32 PIXELS',2270,300,3).text('16',2120,490,3);
const T=new Tracer(),p=player(),C=catcher(),W=moor();
/** what: sprite pair. The right hand holds it out. */
const shot=async(w,h,front,back,px,night,cam,o={})=>{const pose={arm_r:{r:[74,20,0]},head:{r:[-14,-18,0]},...o.pose},M=rot([0,0,0]),G=chain(p.matrix('arm_r',pose),tr(6,11.4,-2),rot(o.r||[-90,0,0]),tr(...(o.t||[0,3,0]))),s=solid(front,back,G,px,o.thick||2.4);
 const P=[0,0,0].map((_,i)=>G[i*4+3]);return T.draw(w,h,cam,{quads:[...(night?W.q:[C.q]),...p.quads(M,pose),...s.q],tex:[...(night?W.tex:[C.t]),p.texture(),...s.tex],lights:o.light?[{p:[P[0]-.5,P[1]+3,P[2]-2.5],c:[1.5,.72,.25],size:.7,range:90}]:night?[{p:[40,20,-50],c:[1.1,.6,.26],size:2,range:300}]:[],env:night?NIGHT:{sun:[.8,.9,-.9]}},3)};
const near={eye:[34,33,-46],to:[2.6,22.2,-7],fov:24},O=[obol(32,0),obol(32,1)],E=ember(32,.5);
const H={r:[80,180,0],t:[0,1.2,.6]},He={r:[80,180,0],t:[0,2,.6]};
c.put(await shot(580,760,O[0],O[1],.19,false,near,H),20,650).put(await shot(580,760,O[0],O[1],.19,true,near,H),610,650).put(await shot(580,760,E,E,.24,false,near,{...He,thick:5}),1210,650).put(await shot(580,760,E,E,.24,true,near,{...He,thick:5,light:1}),1800,650);
c.text('IN THE HAND, DAY',310,1430,4).text('NIGHT, NEAR A FIRE',900,1430,4).text('IN THE HAND, DAY',1500,1430,4).text('NIGHT',2090,1430,4);c.save(OUT+'/send/4-coin-and-ember.png');T.end();
