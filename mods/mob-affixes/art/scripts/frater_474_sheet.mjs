// Sheets of Frater 474: node frater_474_sheet.mjs <out folder> [ideas|main|close|night|wrong|brothers|moves]
import M from'./frater_474.mjs';
import Br from'./frater_474_brother.mjs';
import{you}from'./frater_474_mirror.mjs';
import{scene,text,save,blit,player}from'./frater_474_lib.mjs';
import{ideasSheet}from'./frater_474_ideas.mjs';
const OUT=process.argv[2]+'/',only=process.argv[3],P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[11,12,20],floor:[8,8,12]};
const want=k=>!only||only==k;
/** A model moved to a place on the floor (and scaled), as its own thing with its own clock. */
const place=(m,[x,z],k=1)=>({tex:m.tex,glow:m.glow,tw:m.tw,set pose(v){m.pose=v},sample:(a,t)=>m.sample(a,t),quads:()=>m.quads().map(q=>({...q,p:q.p.map(p=>[p[0]*k+x,p[1]*k,p[2]*k+z])}))});
const mine=(which,slim,at,anim,t)=>you(which,slim).map(m=>({m:place(m,at,.9375),x:0,anim,t}));
/** He and his two brothers, `late` seconds behind him. */
const three=(anim,t,late=0,which='a')=>[{m:M,x:0,anim,t},{m:place(Br,[24,16]),x:0,anim:anim=='gesture'?anim:'idle',t:t-late},...mine(which,which=='b',[-27,6],anim=='gesture'?anim:'idle',t-late)];
function view(W,H,items,yaw,label,{scale=9,o=DAY,pitch=5,base=H-60,at=0}={}){const b=new Uint8ClampedArray(W*H*4);
 scene(b,W,H,items.map(i=>({...i,x:i.x+W/2/scale+at})),{yaw,pitch,scale,base,...o});text(b,W,label,W/2,H-28,3);return b}
/** A close picture with the point p (model units) in its middle. */
function near(W,H,p,yaw,scale,label,{o=DAY,anim='idle',t=1,m=M,items}={}){const a=yaw*Math.PI/180,b=new Uint8ClampedArray(W*H*4),x=W/2/scale-(Math.cos(a)*p[0]+Math.sin(a)*p[2]);
 scene(b,W,H,(items||[{m,x:0,anim,t}]).map(i=>({...i,x:i.x+x})),{yaw,pitch:0,scale,base:H/2+p[1]*scale,bg:o.bg,floor:o.bg,dark:o.dark});text(b,W,label,W/2,H-28,3);return b}
const grid=(file,cols,w,h,list)=>{const rows=Math.ceil(list.length/cols),o=new Uint8ClampedArray(cols*w*rows*h*4);list.forEach((b,i)=>blit(o,cols*w,b,w,i%cols*w,Math.floor(i/cols)*h));save(OUT+file,cols*w,rows*h,o)};
const VIEWS=[[212,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']];
if(want('ideas'))ideasSheet(OUT+'frater_474_ideas.png');
if(want('main'))grid('frater_474.png',2,900,720,VIEWS.map(([yaw,l],i)=>view(900,720,[{m:M,x:i==2?2:0,anim:'idle',t:1},{m:P,x:9-450/9.6}],yaw,l,{scale:9.6})));
if(want('close'))grid('frater_474_close.png',2,900,900,[[180,'FRONT'],[215,'THREE QUARTER']].map(([yaw,l])=>near(900,900,[0,39,-4],yaw,25,l)));
if(want('night')){const b=new Uint8ClampedArray(900*950*4);scene(b,900,950,three('idle',2.7),{cam:{eye:[-24,27,-150],at:[0,28,4],fov:40},...NIGHT});text(b,900,'SEEN BY A PLAYER, NINE BLOCKS AWAY',450,920,3);
 grid('frater_474_night.png',2,1000,950,[view(1000,950,three('idle',1),196,'NIGHT',{scale:10.5,o:NIGHT}),(()=>{const w=new Uint8ClampedArray(1000*950*4);for(let i=0;i<w.length;i+=4)w.set([...NIGHT.bg,255],i);blit(w,1000,b,900,50,0);return w})()])}
if(want('wrong')){const two=[...mine('a',false,[-11,0],'idle',5),...mine('b',true,[11,0],'idle',2)];
 grid('frater_474_wrong.png',3,700,760,[near(700,760,[10,27,-10],176,27,'ONE HAND TOO MANY'),near(700,760,[0,43,-6],180,38,'EYES HERE, LIGHT THERE'),
  near(700,760,[0,15,-4],188,23,'OPEN, AND NO BODY'),near(700,760,[0,18,0],184,17,'ONE BROTHER IS YOU',{items:two}),
  near(700,760,[0,39,3],0,21,'HIS BACK IS TURNED, HIS FACE IS NOT',{anim:'behind',t:3,m:(()=>{const c=Object.create(M);c.bones=M.bones.filter(b=>!/^cord/.test(b.name));return c})()}),
  near(700,760,[0,43,-4],196,28,'LATE PHASE, THE CLOTH LIFTS',{anim:'cloth_lift',t:3,o:NIGHT})])}
if(want('brothers')){
 grid('frater_474_brother.png',4,500,720,VIEWS.map(([yaw,l])=>view(500,720,[{m:Br,x:0,anim:'idle',t:1}],yaw,l,{scale:10.5})));
 const list=[];for(const[w,slim,n]of[['a',false,'SKIN A, WIDE ARMS'],['b',true,'SKIN B, SLIM ARMS']]){
  const plain=you(w,slim)[0],p=Object.create(plain);p.bones=plain.bones.filter(b=>!/^(slice|.*Stump)/.test(b.name));p.quads=plain.quads;
  list.push(view(500,720,[{m:place(p,[0,0],.9375),x:0}],196,'THE TEST '+n.split(',')[0],{scale:14}));
  for(const[yaw,l]of[[180,n],[218,'THREE QUARTER'],[270,'SIDE']])list.push(view(500,720,mine(w,slim,[0,0],'idle',1.6),yaw,l,{scale:14}))}
 grid('frater_474_mirror.png',4,500,720,list)}
if(want('moves')){const LATE=.8,f=(anim,times,label)=>times.map(t=>view(600,520,three(anim,t,LATE),196,label+' '+t+' S',{scale:6.2}));
 grid('frater_474_moves.png',4,600,520,[...f('gesture',[.9,1.4,2.2,3.4],'GESTURE'),...f('cloth_lift',[0,.8,1.6,3],'CLOTH LIFT')])}
