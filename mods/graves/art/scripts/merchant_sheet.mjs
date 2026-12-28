// The merchants for the owner.   OUT=<folder> ONLY=line,close,sides node merchant_sheet.mjs     WRITE=1 also writes the .bbmodel drafts
import fs from'node:fs';import{render,canvas,blit,save,place,playerModel,PK,text,extent,view}from'./lib.mjs';import{scenery,seen}from'./world.mjs';import{washer}from'./washer.mjs';import{sorrow}from'./sorrow.mjs';import{lodger}from'./lodger.mjs';
const OUT=process.env.OUT||'./',want=n=>!process.env.ONLY||process.env.ONLY.split(',').includes(n),BG=[222,223,218];
// by night each of them is lit by the lamp it carries: the game can give an entity a light level of its own
const LAMP=[.44,.39,.35];
const M=[['A  WIDOW LYE',washer(),207],['B  SORROW',sorrow(),228],['C  THE LODGER',lodger(),206]].map(([n,m,yaw])=>{console.log(n,m.count,'boxes, contrast',m.contrast(),JSON.stringify(m.bounds()));if(process.env.WRITE)fs.writeFileSync(new URL(`../${m.id}.bbmodel`,import.meta.url),JSON.stringify(m.bbmodel()));return{n,m,yaw,q:(m.id=='sorrow'&&(m.pose={look:{r:[0,-26,0]}}),m.quads())}}),PL=place(playerModel().quads(),[0,0,0],0,PK);
/** Models beside each other on one ground at one scale; every one is turned by itself, so its light is its own. */
function line(items,H,s,{gap=60,mode='day',bg=BG}={}){let x=50;const L=items.map(([q,yaw,name])=>{const e=extent(q,yaw,7),w=Math.max((e[1]-e[0])*s,name?name.length*30:0),r={q,yaw,name,X:Math.round(x),w:Math.ceil(w),e};x+=w+gap;return r}),W=Math.ceil(x-gap+50),o=canvas(W,H,bg);
 for(const{q,yaw,name,X,w,e}of L){const pad=Math.floor(gap/2),pw=w+pad*2;blit(o,W,render(pw,H-90,{cam:{yaw,pitch:7,scale:s,ox:pw/2-(e[0]+e[1])/2*s,oy:H-130},solids:q,mode,bg,amb:mode=='night'?LAMP:undefined}),pw,X-pad,0);if(name)text(o,W,name,X+w/2,H-62,5,mode=='night'?[230,226,214]:undefined)}return[W,o]}
if(want('line')){const[W,o]=line([[PL,205,'PLAYER'],...M.map(k=>[k.q,k.yaw,k.n])],1000,12);save(OUT+'2-merchants.png',W,o)}
/** A view of one point, s pixels to the unit. */
const at=(k,p,yaw,pitch,s,W,H,mode='day')=>{const v=view(yaw,pitch)(p);return render(W,H,{cam:{yaw,pitch,scale:s,ox:W/2-v[0]*s,oy:H/2+v[1]*s},solids:k.q,floor:false,bg:BG,mode})};
if(want('close')){const[A,B,C]=M,W=720,H=640,g=20,T=[[[A,[0,34,-3],196,2,46,'HER FACE'],[A,[-9.5,30.5,-1],200,3,30,'AN EMPTY SLEEVE HOLDS ON'],[A,[18,25,4],200,4,21,'WASHED AND WAITING']],
 [[B,[2,36,-27],212,-4,40,'ITS MASTER\'S MASK'],[B,[2,34,-2],250,14,24,'THE EMPTY SADDLE'],[B,[0,48,9],232,6,14,'WHAT THE FALLEN LEFT']],[[C,[0,34.4,-5],192,2,40,'HIS FARE, UNPAID'],[C,[-7,19,-18],196,12,28,'WHAT WAS YOURS'],[C,[1,11,-4],182,8,27,'WHAT HE KEEPS']]];
 const TW=(W+g)*3+g,o=canvas(TW,(H+70)*3+g);T.forEach((r,j)=>r.forEach(([k,p,yaw,pitch,s,l],i)=>{const X=g+i*(W+g),Y=g+j*(H+70);blit(o,TW,at(k,p,yaw,pitch,s,W,H),W,X,Y);text(o,TW,l,X+W/2,Y+H+14,4)}));save(OUT+'3-merchants-close.png',TW,o)}
if(want('sides')){const[W1,o1]=line([[PL,0,'PLAYER'],...M.map(k=>[k.q,k.yaw-180-(k.m.id=='sorrow'?-10:0),'BACK'])],840,9.4),[W2,o2]=line([[PL,270,'PLAYER'],...M.map(k=>[k.q,270,'SIDE'])],840,9.4);
 const W=Math.max(W1,W2,1960),NW=Math.floor((W-80)/3),NH=640,o=canvas(W,840*2+NH+100);blit(o,W,o1,W1,(W-W1)>>1,0);blit(o,W,o2,W2,(W-W2)>>1,840);
 M.forEach((k,i)=>{const cam=seen(i==1?7.4:5.8,NH,{look:i==1?1.9:1.6}),solids=place(k.q,[0,0,0],k.yaw-180);blit(o,W,render(NW,NH,{cam,env:scenery(NW,NH,cam,'night'),mode:'night',solids,amb:LAMP}),NW,20+i*(NW+20),1690);text(o,W,'NIGHT: '+k.n.slice(3),20+i*(NW+20)+NW/2,1690+NH+24,4)});save(OUT+'4-merchants-back-side-night.png',W,o)}
