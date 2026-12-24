// Step 1 pictures of the Nether Star shape, with a player at true size. Nothing below ground level is drawn.
import fs from'node:fs';
import{png}from'./lib.mjs';
import{scene,text,player}from'./skeleton_lib.mjs';
import{leviathan}from'./skeleton_leviathan.mjs';
const dir='../drafts/skeleton/',man=player(),m=leviathan();
const sil={bg:[200,200,200],floor:[176,176,176]};
const black=o=>{for(let i=0;i<o.length;i+=4){const is=v=>Math.abs(o[i]-v)<3&&Math.abs(o[i+1]-v)<3&&Math.abs(o[i+2]-v)<3;if(!is(200)&&!is(176))o[i]=o[i+1]=o[i+2]=18}return o};
/** One view, centered, with the player standing beside it on the same ground. */
function view(title,yaw,w,H,{scale=6,pitch=6,outline=0,base=H-110,alone=0,...o}={}){
 const a=yaw*Math.PI/180,span=q=>{const x=q.quads().flatMap(f=>f.p.filter(p=>p[1]>=0).map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]));return[Math.min(...x),Math.max(...x)]};
 const s=span(m),p=span(man),gap=alone?0:p[1]-p[0]+14,left=(w/scale-(s[1]-s[0])-gap)/2;
 const out=new Uint8ClampedArray(w*H*4);
 scene(out,w,H,[...alone?[]:[{m:man,x:left-p[0]}],{m,x:left+gap-s[0]}],{yaw,pitch,scale,base,clip:1,...(outline?sil:{}),...o});
 if(outline)black(out);text(out,w,title,w/2,14,3,outline?[30,30,30]:undefined);return{o:out,w,H}}
/** Rows of panels. */
function grid(file,rows){const W=Math.max(...rows.map(r=>r.reduce((n,p)=>n+p.w,0))),H=rows.reduce((n,r)=>n+r[0].H,0),o=new Uint8ClampedArray(W*H*4);let y=0;
 for(const r of rows){let x=0;for(const p of r){for(let j=0;j<p.H;j++)o.set(p.o.subarray(j*p.w*4,(j+1)*p.w*4),((y+j)*W+x)*4);x+=p.w}y+=r[0].H}fs.writeFileSync(file,png(W,H,o))}
grid(dir+'boss_shape.png',[[view('FRONT',180,900,760),view('THREE QUARTER',220,1100,760,{pitch:10})],
 [view('SIDE',90,1200,760),view('FROM ABOVE',220,800,760,{pitch:40,scale:4.6,base:540,floor:[92,98,108]})],
 [view('OUTLINE FRONT',180,560,560,{outline:1,scale:3.6}),view('OUTLINE SIDE',90,820,560,{outline:1,scale:4.1}),view('OUTLINE THREE QUARTER',220,620,560,{outline:1,scale:3.5,pitch:10})]]);
grid(dir+'boss_skull.png',[[view('SKULL FRONT',180,800,800,{scale:12,alone:1,base:760}),view('SKULL THREE QUARTER',218,800,800,{scale:12,alone:1,base:760,pitch:10})]]);
const night={dark:1,bg:[16,18,28],floor:[10,11,14]};
grid(dir+'boss_shape_night.png',[[view('NIGHT FRONT',180,900,760,night),view('NIGHT THREE QUARTER',220,1100,760,{pitch:10,...night})]]);
{const q=m.quads().flatMap(f=>f.p.filter(p=>p[1]>=0));for(const[i,n]of['width','height','length'].entries()){const v=q.map(p=>p[i]);console.log(n,(Math.min(...v)/16).toFixed(2),'to',(Math.max(...v)/16).toFixed(2),'=',((Math.max(...v)-Math.min(...v))/16).toFixed(2))}
 for(const b of['head','spine_0','spine_1','forearm_left','forearm_right']){const P=m.quads().filter(f=>f.b==b||b=='head'&&f.b=='jaw').flatMap(f=>f.p.filter(p=>p[1]>=0));const g=i=>[Math.min(...P.map(p=>p[i]))/16,Math.max(...P.map(p=>p[i]))/16].map(v=>v.toFixed(1));console.log(b,'x',g(0),'y',g(1),'z',g(2))}
 console.log('dig points',m.bones.filter(b=>b.name.startsWith('dig_')).length)}
