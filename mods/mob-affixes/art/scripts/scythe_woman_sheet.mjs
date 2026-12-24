// Pictures of the detailed draft. Run in this folder; writes the model files and the sheets.
import{build,write}from'./scythe_woman.mjs';import{line,stack,beside,steve,scene,text,DAY,NIGHT}from'./scythe_woman_lib.mjs';
const OUT=process.env.OUT||'/tmp/claude-1000/s/583644040673/scratchpad/newbosses/out/';
const m=build(),P=steve();write(m);
const b=k=>{m.pose=m.sample(k,0);const r=m.bounds();m.pose=null;return r};
console.log('idle bounds',JSON.stringify(b('idle')));
const me=(n,t=0)=>[m,n,'idle',t],one=(yaw,n,o={})=>line([me(n)],{yaw,W:534,H:620,scale:9.2,...DAY,...o});
stack(OUT+'scythe_woman.png',1602,[beside(534,[one(215,'THREE QUARTER'),one(180,'FRONT'),one(270,'SIDE')]),
 beside(801,[line([me('BACK')],{yaw:20,W:801,H:620,scale:9.2,...DAY}),line([[P,'PLAYER'],me('2.9 BLOCKS')],{yaw:200,W:801,H:620,scale:9.2,...DAY})])]);
// head and upper body, large; and head and shoulders alone
const close=(yaw,dark,name,{S=24,W=800,H=640,y=35}={})=>{const o=new Uint8ClampedArray(W*H*4);m.pose=m.sample('idle',0);
 const M=m.matrix(m.bones.find(b=>b.name=='head')),p=[0,y,-1],c=[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]),a=yaw*Math.PI/180;m.pose=null;
 scene(o,W,H,[{m,x:W/2/S-(Math.cos(a)*c[0]+Math.sin(a)*c[2]),anim:'idle',t:0}],{yaw,pitch:0,scale:S,base:H/2+c[1]*S,...(dark?NIGHT:{floor:[92,98,108]})});text(o,W,name,W/2,14,2);return o};
stack(OUT+'scythe_woman_close.png',1600,[beside(800,[close(180,0,'FRONT'),close(215,0,'THREE QUARTER')])]);
const headOnly={S:38,W:560,H:640,y:40};
stack(OUT+'scythe_woman_face.png',1680,[beside(560,[close(180,0,'FRONT',headOnly),close(212,0,'THREE QUARTER',headOnly),close(270,0,'SIDE',headOnly)]),
 beside(560,[close(180,1,'NIGHT',headOnly),close(212,1,'NIGHT',headOnly),close(148,0,'OTHER SIDE',headOnly)])]);
stack(OUT+'scythe_woman_night.png',1600,[line([[P,'PLAYER'],me('FRONT')],{yaw:180,H:600,scale:9.2,...NIGHT}),line([me('THREE QUARTER',1),[m,'THE SWING','pose_swing']],{yaw:215,H:600,scale:9.2,...NIGHT})]);
const pz=(k,n,yaw,W)=>line([[m,n,k,0]],{yaw,pitch:12,W,H:620,scale:8.4,...DAY});
stack(OUT+'scythe_woman_poses.png',1900,[line([[P,'PLAYER'],me('WAITING'),[m,'THE WIDE SWING','pose_swing'],[m,'LOW AFTER A STRIKE','pose_low']],{yaw:188,pitch:9,W:1900,H:620,scale:6.3,gap:4,...DAY}),
 line([me('WAITING'),[m,'THE WIDE SWING','pose_swing'],[m,'LOW AFTER A STRIKE','pose_low']],{yaw:150,pitch:22,W:1900,H:620,scale:6.8,gap:6,foot:110,...DAY})]);
stack(OUT+'scythe_woman_idle.png',1900,[180,215].map(yaw=>line([0,1,2,3,4].map(i=>[m,(i*1.2).toFixed(1)+' S','idle',i*1.2]),{yaw,W:1900,H:420,scale:5.4,gap:4,...DAY})));
