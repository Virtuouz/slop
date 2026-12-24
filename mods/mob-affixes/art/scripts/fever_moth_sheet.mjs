// Pictures of the fever moth concept. usage: node fever_moth_sheet.mjs <output folder>
import{fever}from'./fever_moth.mjs';
import{ideas}from'./fever_moth_ideas.mjs';
import{scene,text,stack,row,player,view}from'./fever_moth_lib.mjs';
import{rng}from'./lib.mjs';
const dir=(process.argv[2]||'.')+'/',P=player(),M=fever();
const day={floor:[70,72,70]},night={dark:1,bg:[14,15,24],floor:[9,10,13]};
/** One view of a model (and the player), fitted and labelled. */
function panel(items,W,H,{label,yaw=180,pitch=5,scale,fit,gap=10,dust,...o}){const at=items.map(([m,name,anim,t])=>{m.pose=anim?m.sample(anim,t):null;const pts=m.quads().flatMap(q=>q.p.map(p=>view(yaw,pitch,p)));m.pose=null;
  const xs=pts.map(p=>p[0]),ys=pts.map(p=>p[1]);return{m,name,anim,t,x0:Math.min(...xs),x1:Math.max(...xs),y0:Math.min(0,...ys),y1:Math.max(...ys)}});
 const total=at.reduce((n,i)=>n+i.x1-i.x0+gap,-gap),top=Math.max(...at.map(i=>i.y1)),low=Math.min(...at.map(i=>i.y0));
 const k=scale||Math.min((W-30)/total,(H-70)/(top-low));let x=(W/k-total)/2;for(const i of at){i.x=x-i.x0;i.c=(x+(i.x1-i.x0)/2)*k;x+=i.x1-i.x0+gap}
 const b=new Uint8ClampedArray(W*H*4);scene(b,W,H,at,{yaw,pitch,scale:k,base:H-34+low*k,...o});if(dust)for(const i of at)if(i.m==M)fall(b,W,H,i,{yaw,pitch,k,base:H-34+low*k});for(const i of at)if(i.name)text(b,W,i.name,i.c,H-22,2);if(label)text(b,W,label,label.length*6+16,10,3);return{o:b,W}}
/** Dust shaken off the wings, faintly lit. In the game these are particles, not part of the model. */
function fall(o,W,H,i,{yaw,pitch,k,base}){const r=rng(7);M.pose=i.anim?M.sample(i.anim,i.t):null;const q=M.quads().filter(q=>/^wing_(fore|hind)/.test(q.b)&&q.uv[2]>6);M.pose=null;
 for(let n=0;n<420;n++){const f=q[Math.floor(r()*q.length)],a=r(),b=r(),p=[0,1,2].map(c=>f.p[0][c]+(f.p[1][c]-f.p[0][c])*a+(f.p[3][c]-f.p[0][c])*b),d=r()*r()*34;p[1]-=d;p[0]+=(r()-.5)*5;
  const v=view(yaw,pitch,p),x=Math.round((i.x+v[0])*k),y=Math.round(base-v[1]*k),al=(1-d/34)*(.25+r()*.45),c=r()<.3?[180,204,66]:[196,186,154],z=r()<.2?3:2;
  for(let X=x;X<x+z;X++)for(let Y=y;Y<y+z;Y++)if(X>=0&&Y>=0&&X<W&&Y<H-34){const t=(Y*W+X)*4;for(let c2=0;c2<3;c2++)o[t+c2]=o[t+c2]*(1-al)+c[c2]*al}}}
const both=(a,b)=>[[P,'PLAYER'],[M,'FEVER MOTH',a,b]],alone=(a,b)=>[[M,'',a,b]];
// the three ideas
{const I=ideas();const line=(yaw,pitch,label)=>row(I.map(([name,m],i)=>panel([[P,'PLAYER'],[m,name]],760,560,{yaw,pitch,scale:3.9,label:i?'':label,...day})));
 stack(dir+'fever_moth_ideas.png',2280,[line(215,8,'THREE QUARTER'),line(180,3,'FRONT'),line(90,3,'SIDE')])}
// the chosen one
const t=.3,sc=4.6;
stack(dir+'fever_moth.png',1900,[row([panel(both('idle',t),1150,720,{yaw:215,pitch:8,scale:sc,label:'THREE QUARTER',...day}),panel(alone('idle',t),750,720,{yaw:90,scale:sc,label:'SIDE',...day})]),
 row([panel(both('idle',t),1150,720,{yaw:180,scale:sc,label:'FRONT',...day}),panel(alone('idle',t),750,720,{yaw:0,scale:sc,label:'BACK',...day})])]);
stack(dir+'fever_moth_night.png',1900,[row([panel(both('idle',t),950,720,{yaw:180,scale:sc,label:'NIGHT FRONT',dust:1,...night}),panel(both('idle',1.4),950,720,{yaw:215,pitch:8,scale:sc,label:'NIGHT THREE QUARTER',dust:1,...night})])]);
stack(dir+'fever_moth_poses.png',2100,[row([panel(both('idle',t),800,700,{yaw:215,pitch:8,scale:4.1,label:'HOVERING',...day}),panel(alone('tail_strike',.95),700,700,{yaw:245,pitch:8,scale:4.1,label:'TAIL STRIKE',...day}),
 panel(alone('cocoon',1),600,700,{yaw:195,pitch:8,scale:4.1,label:'COCOON',...day})])]);
// close: her head and upper body, and the second head
{const bone=n=>M.bones.find(b=>b.name==n);
 const close=(n,dy,yaw,pitch,S,label,anim,at,W=700,H=700,o=M,bg=[92,98,108])=>{M.pose=anim?M.sample(anim,at):null;const mx=M.matrix(bone(n)),p=bone(n).pivot,q=[p[0],p[1]+dy,p[2]],c=[0,1,2].map(i=>mx[i*4]*q[0]+mx[i*4+1]*q[1]+mx[i*4+2]*q[2]+mx[i*4+3]);M.pose=null;
  const v=view(yaw,pitch,c),b=new Uint8ClampedArray(W*H*4);scene(b,W,H,[{m:o,x:W/2/S-v[0],anim,t:at}],{yaw,pitch,scale:S,base:H/2+v[1]*S,floor:bg,bg});text(b,W,label,label.length*6+16,10,3);return{o:b,W}};
 // the face: head and shoulders from three sides
 stack(dir+'fever_moth_face.png',1920,[row([close('head',4,180,0,27,'FRONT','idle',0,640,800),close('head',4,214,3,27,'THREE QUARTER','idle',0,640,800),close('head',4,268,0,27,'SIDE','idle',0,640,800)])]);
 stack(dir+'fever_moth_close.png',1400,[row([close('head',-8,180,0,13,'FRONT','idle',0),close('head',-8,218,6,13,'THREE QUARTER','idle',0)]),
  row([close('tail_head',12,180,0,12,'THE OTHER MOUTH','tail_strike',.95),close('tail_head',10,235,10,12,'OPENING','tail_strike',.95)])])}
