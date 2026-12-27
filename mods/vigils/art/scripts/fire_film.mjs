// node fire_film.mjs <hands|hollow|burden> <number> [time for one picture]
import fs from'node:fs';import{Tracer,Canvas,Film,tr,rot,OUT,NIGHT,BLOOD,envMix,sm,lerp,noise,cl}from'./kit.mjs';import{KEEPERS,between}from'./keepers.mjs';import{vigil}from'./vigil.mjs';import{player}from'../../../packs/art/scripts/people.mjs';import{moor,DUSK}from'./world.mjs';
const[,,name,num,only]=process.argv,NAME={hands:'1  THE CUPPED HANDS',hollow:'2  THE HOLLOW KEEPER',burden:'3  THE BURDEN'}[name];
const T=new Tracer(),L=moor(),p=player(),m=KEEPERS[name](),W=1280,H=640,LEN=19,FPS=24,film=only?null:new Film(`${OUT}/send/fire-${num}.mp4`,W,H+100,FPS,18);
const shot=async t=>{const c=new Canvas(W,H+100),a=t<3.2?0:sm(3,4.2,t),toC=sm(6.8,8,t),toO=sm(10,11,t),red=sm(12.2,13.4,t),dead=sm(13.1,13.8,t),up=sm(14.6,16.8,t);
 const env=t<5?envMix(DUSK,NIGHT,sm(2.6,4,t)):envMix(NIGHT,BLOOD,red),k=toC*(1-toO);let s=between(m,'open','closed',k);let fire=s.fire*(1-dead)*(1-.35*sm(12.6,13.1,t)*noise(t*9,3));if(up>0){s=between(m,'open','out',up)}else if(dead>0)s={...s,fire:.06};
 const g=cl(t/LEN),eye=[lerp(-20,26,sm(0,1,g)),lerp(24,20,g),lerp(-62,-56,g)],v=vigil(m,s,{t,eye,fire,heat:lerp(1,0,sm(13.2,15.5,t))*(.55+.45*cl(fire+.4)),fume:lerp(.55,1.1,dead)*(1-.75*sm(15.5,18,t))}),M=tr(-29,0,9);
 const head={head:{r:[lerp(-10,-4,g),lerp(-46,-50,g),0]}};c.put(await T.draw(W,H,{eye,to:[-7,14.5,0],fov:37},{quads:[...L.q,...v.q,...p.quads(M,head)],tex:[...L.tex,p.texture(),...v.tex],lights:v.lights,env}),0,0);
 c.text(NAME,40,H+36,4,[30,30,34],'l').text(t<3?'DAY, PUBLIC':t<7.2?'NIGHT, PUBLIC':t<10.4?'PRIVATE':t<12.4?'PUBLIC AGAIN':'BLOOD MOON: OUT',W-40,H+36,4,[30,30,34],'r');return c};
if(only){const ts=only.split(',').map(Number),c=new Canvas(W*2,(H+100)*Math.ceil(ts.length/2));for(const[i,t]of ts.entries())c.put(await shot(t),i%2*W,(i/2|0)*(H+100));c.save(`${OUT}/work/film-${name}.png`)}else{for(let i=0;i<LEN*FPS;i++)await film.add((await shot(i/FPS)).d);await film.end()}T.end();
