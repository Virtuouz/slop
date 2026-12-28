// The graves for the owner: day, night and cave from 5 blocks, each with the view from 30 blocks; then the states, then twenty at once.
import{render,canvas,blit,save,place,playerModel,PK,text,noise}from'./lib.mjs';import{scenery,seen}from'./world.mjs';import{GRAVES,put}from'./graves.mjs';
const OUT=process.env.OUT||'./',want=n=>!process.env.ONLY||process.env.ONLY.split(',').includes(n),INKY=[28,28,30],P=(x,z,y=-20)=>place(playerModel().quads(),[x,0,z],y,PK);
const shot=(W,H,cam,m,G,players)=>render(W,H,{cam,env:scenery(W,H,cam,m),mode:m,...G,solids:[...G.solids,...players]});
if(want('graves')){const W=640,H=470,FH=170,g=24,L=150,TW=W*3+g*4,RH=H+FH+90,o=canvas(TW,L+RH*3+10);text(o,TW,'WHAT MARKS A GRAVE',TW/2,26,7);['DAY','NIGHT','CAVE'].forEach((n,i)=>text(o,TW,n,g+i*(W+g)+W/2,100,5));
 GRAVES.forEach(([n,f],j)=>['day','night','cave'].forEach((m,i)=>{const X=g+i*(W+g),Y=L+j*RH,G=put(f('rest',2.2+j,0),[8,0,0]);
  blit(o,TW,shot(W,H,seen(5,H,{look:1.15}),m,G,[...P(-28,6,-28)]),W,X,Y);
  const fg=put(f('rest',2.2+j,0),[8,0,0]);blit(o,TW,shot(W,FH,seen(30,FH,{look:1.5}),m,fg,P(-28,0)),W,X,Y+H+6);
  if(i==1)text(o,TW,`${j+1}  ${n}`,TW/2,Y+H+FH+24,6)
  if(!i){text(o,TW,'5 BLOCKS',X+70,Y+12,2,[250,250,245]);text(o,TW,'30 BLOCKS',X+76,Y+H+16,2,[250,250,245])}}));save(OUT+'1-graves.png',TW,o)}
if(want('states')){const W=430,H=500,g=20,TW=(W+g)*6+g,RH=H+80,o=canvas(TW,90+RH*3);const S=[['rest',0,'night','AT REST'],['restless',.7,'night','NEAR THE END'],['pop',.3,'day','POPS'],['pop',.62,'day','ITEMS FALL'],['save',.32,'night','SAVED'],['save',.62,'night','TAKEN AWAY']];
 text(o,TW,'THE FOUR STATES',TW/2,24,6);GRAVES.forEach(([n,f],j)=>S.forEach(([s,u,m,l],i)=>{const X=g+i*(W+g),Y=90+j*RH;blit(o,TW,shot(W,H,seen(4.6,H,{look:1.2}),m,put(f(s,3+u*2,u),[0,0,0]),[]),W,X,Y);text(o,TW,l,X+W/2,Y+H+16,4)}));save(OUT+'1b-grave-states.png',TW,o)}
if(want('twenty')){const W=900,H=520,o=canvas(W*3+60,H+90);let line=[];GRAVES.forEach(([n,f],j)=>{const all={solids:[],trans:[],ghosts:[]};for(let i=0;i<20;i++){const G=put(f(i%4==3?'restless':'rest',i*1.7,.3),[((i%5)-2)*38+(noise(i*3,1)-.5)*20,0,Math.floor(i/5)*62+10]);for(const k in all)all[k].push(...G[k])}
  line.push(`${n}: ${Math.round((all.solids.length+all.ghosts.reduce((q,h)=>q+h.quads.length,0))/20)} model quads, ${Math.round(all.trans.length/20)} pictures each`);const t=performance.now();blit(o,W*3+60,shot(W,H,{...seen(7,H,{look:1})},'night',all,P(-64,-20)),W,15+j*(W+15),10);text(o,W*3+60,n,15+j*(W+15)+W/2,H+36,5)});save(OUT+'twenty.png',W*3+60,o);console.log(line.join('\n'))}
