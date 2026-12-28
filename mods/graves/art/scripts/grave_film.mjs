// The preview films: day on the left, night on the right, and the four states one after another.
//   node grave_film.mjs <idea 1-3> <folder for frames> [part] [parts]      then ffmpeg, see grave_film.sh
import fs from'node:fs';import{render,canvas,blit,png,place,playerModel,PK,text}from'./lib.mjs';import{scenery,seen}from'./world.mjs';import{GRAVES,put}from'./graves.mjs';
const[,,idea,dir,part='0',parts='1']=process.argv,W=640,H=640,F=30,LEN=8,[name,g]=GRAVES[idea-1],P=place(playerModel().quads(),[-30,0,10],-28,PK);
const STATE=[['rest',2,'1  AT REST'],['restless',2,'2  NEAR THE END'],['pop',2,'3  POPS: THE ITEMS FALL'],['save',2,'4  SAVED: SOMEBODY TAKES IT']];
fs.mkdirSync(dir,{recursive:true});for(let i=+part;i<F*LEN;i+=+parts){const t=i/F,k=Math.floor(t/2),u=(t-k*2)/2,o=canvas(W*2,H+80);const G=put(g(STATE[k][0],t+1,u),[4,0,0]);
 ['day','night'].forEach((m,j)=>{const cam=seen(4.4,H,{look:1.15,x:-.35});blit(o,W*2,render(W,H,{cam,env:scenery(W,H,cam,m),mode:m,...G,solids:[...G.solids,...P]}),W,j*W,80)});
 for(let y=80;y<H+80;y++)for(const x of[W-2,W-1,W,W+1])o.set([222,223,218,255],(y*W*2+x)*4);text(o,W*2,STATE[k][2],W,24,5);fs.writeFileSync(`${dir}/${String(i).padStart(4,'0')}.png`,png(W*2,H+80,o))}
