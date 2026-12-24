// Pictures of the detailed draft. Run in this folder; writes the model files and the sheets.
import{build,write}from'./scythe_woman.mjs';import{line,stack,beside,steve,scene,text,DAY,NIGHT}from'./scythe_woman_lib.mjs';
const OUT=process.env.OUT||'/tmp/claude-1000/s/583644040673/scratchpad/newbosses/out/';
const m=build(),P=steve();write(m);
const only=process.env.ONLY,want=n=>!only||only.split(',').includes(n);
const me=(n,t=0,stage=1,anim='idle')=>[m,n,anim,t,stage],one=(yaw,n,W=534,stage=1,o={})=>line([me(n,0,stage)],{yaw,W,H:620,scale:9.2,...DAY,...o});
if(want('main'))stack(OUT+'scythe_woman.png',1602,[beside(534,[one(215,'THREE QUARTER'),one(180,'FRONT'),one(270,'SIDE')]),
 beside(801,[one(20,'BACK',801),line([[P,'PLAYER'],me('2.9 BLOCKS')],{yaw:200,W:801,H:620,scale:9.2,...DAY})])]);
// head and upper body, large; and head and shoulders alone
const close=(yaw,dark,name,{S=24,W=800,H=640,y=36,stage=1}={})=>{const o=new Uint8ClampedArray(W*H*4);m.pose=m.sample('idle',0);
 const M=m.matrix(m.bones.find(b=>b.name=='head')),p=[0,y,-1],c=[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]),a=yaw*Math.PI/180;m.pose=null;
 scene(o,W,H,[{m,x:W/2/S-(Math.cos(a)*c[0]+Math.sin(a)*c[2]),anim:'idle',t:0,stage}],{yaw,pitch:0,scale:S,base:H/2+c[1]*S,...(dark?NIGHT:{floor:[92,98,108]})});text(o,W,name,W/2,14,2);return o};
if(want('close'))stack(OUT+'scythe_woman_close.png',1600,[beside(800,[close(180,0,'FRONT'),close(215,0,'THREE QUARTER')])]);
const head={S:38,W:560,H:640,y:41};
if(want('face'))stack(OUT+'scythe_woman_face.png',1680,[beside(560,[close(180,0,'FRONT',head),close(212,0,'THREE QUARTER',head),close(270,0,'SIDE',head)]),
 beside(560,[close(180,1,'NIGHT',head),close(180,0,'STAGE 2',{...head,stage:2}),close(180,0,'STAGE 3',{...head,stage:3})])]);
if(want('night'))stack(OUT+'scythe_woman_night.png',1600,[line([[P,'PLAYER'],me('STAGE 1'),me('STAGE 3',0,3)],{yaw:190,H:600,scale:7.6,...NIGHT}),
 line([me('THREE QUARTER',1.5),me('THE SLASH',.75,2,'slash')],{yaw:215,H:600,scale:7.6,...NIGHT})]);
if(want('growth'))stack(OUT+'scythe_woman_growth.png',1800,[[190,'FRONT'],[20,'BACK']].map(([yaw,v])=>beside(600,[1,2,3].map(n=>line([me('STAGE '+n,0,n)],{yaw,W:600,H:640,scale:7.8,label:n==1?v:undefined,...DAY})))));
if(want('moves')){const row=(anim,title,frames,yaw,scale=5.6,stage=1)=>beside(475,frames.map(([t,n,a=anim])=>line([me(n,t,stage,a)],{yaw,W:475,H:400,scale,pitch:9,...DAY})));
 stack(OUT+'scythe_woman_moves.png',1900,[row('run','RUN',[[0,'RUN 1'],[.14,'RUN 2'],[.28,'RUN 3'],[.42,'RUN 4']],265),
  row('dash','DASH',[[.3,'DASH: HELD'],[.62,'DASH: LEAVES'],[.75,'DASH: GLIDE'],[1.1,'DASH: STOPPED']],255,5.2),
  row('slash','SLASH',[[.3,'SLASH: HELD'],[.65,'SLASH: TURN'],[.75,'SLASH: TURN'],[1.1,'SLASH: DONE']],200),
  row('run','',[[.14,'STAGE 3: RUN'],[.75,'STAGE 3: GLIDE','dash'],[.3,'STAGE 3: HELD','dash'],[.75,'STAGE 3: TURN','slash']],140,4.4,3)]);}
if(want('idle'))stack(OUT+'scythe_woman_idle.png',1900,[line([0,1,2,3,4].map(i=>[m,(i*1.2).toFixed(1)+' S','idle',i*1.2]),{yaw:195,W:1900,H:420,scale:5.4,gap:4,...DAY})]);
