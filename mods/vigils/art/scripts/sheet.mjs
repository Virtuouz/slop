import{Tracer,Canvas,tr,rot,OUT,NIGHT,BLOOD}from'./kit.mjs';import{KEEPERS}from'./keepers.mjs';import{vigil}from'./vigil.mjs';import{player}from'../../../packs/art/scripts/people.mjs';import{moor,DUSK}from'./world.mjs';
export const NAMES={hands:'1  THE CUPPED HANDS',hollow:'2  THE HOLLOW KEEPER',burden:'3  THE BURDEN'};
const T=new Tracer(),L=moor(),F=moor(3,{bare:true}),p=player(),CW=650,CH=600,W=4*CW+20,c=new Canvas(W,3*(CH+80)+490);let j=0;
['DAY, PUBLIC','NIGHT, PUBLIC','NIGHT, PRIVATE','BLOOD MOON: OUT'].forEach((s,i)=>c.text(s,20+i*CW+CW/2-10,30,5));
const all=[];for(const n in KEEPERS){const m=KEEPERS[n]();all.push(m);const y=90+j*(CH+80);for(const[i,[s,env]]of[['open',DUSK],['open',NIGHT],['closed',NIGHT],['out',BLOOD]].entries()){const eye=[12,25,-72],v=vigil(m,m.states[s],{t:2.3+i*1.7,eye}),M=tr(-25,0,7);
 c.put(await T.draw(CW-20,CH,{eye,to:[-6.5,13,0],fov:32},{quads:[...L.q,...v.q,...p.quads(M)],tex:[...L.tex,p.texture(),...v.tex],lights:v.lights,env},3),20+i*CW,y)}c.text(NAMES[n],W/2,y+CH+20,5);j++}
// how they look from afar at night
const y=90+3*(CH+80)+10;for(const[k,s]of['open','closed'].entries()){const eye=[0,26,-320],q=[...F.q],t=[...F.tex,p.texture()],li=[];all.forEach((m,i)=>{const v=vigil(m,m.states[s],{t:3.1,eye,at:[(1-i)*70-10,0,0]});q.push(...v.q);t.push(...v.tex);li.push(...v.lights)});q.push(...p.quads(tr(-105,0,0)));c.put(await T.draw(W/2-30,300,{eye,to:[-10,20,0],fov:2*Math.atan(Math.tan(35*Math.PI/180)*300/1080)*180/Math.PI},{quads:q,tex:t,lights:li,env:NIGHT},3),20+k*(W/2),y);c.text(s=='open'?'20 BLOCKS AWAY, PUBLIC':'20 BLOCKS AWAY, PRIVATE',20+k*(W/2)+W/4-15,y+325,5)}
c.save(OUT+'/send/3-campfires.png');T.end();
