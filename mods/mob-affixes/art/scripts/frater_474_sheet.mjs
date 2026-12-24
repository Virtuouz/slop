// Sheets of Frater 474: node frater_474_sheet.mjs <out folder> [ideas|main|close|night|wrong]
import M from'./frater_474.mjs';
import{scene,text,save,blit,player}from'./frater_474_lib.mjs';
import{ideasSheet}from'./frater_474_ideas.mjs';
const OUT=process.argv[2]+'/',only=process.argv[3],P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[11,12,20],floor:[8,8,12]};
const want=k=>!only||only==k;
/** Without the shadow brothers, for the views where they would stand in front. */
const alone=()=>{const c=Object.create(M);c.bones=M.bones.filter(b=>!/^(brother|you)/.test(b.name));return c};
function panel(W,H,yaw,label,{scale=9,px=true,o=DAY,t=1,anim='idle',pitch=5,m=M,dx=0}={}){const b=new Uint8ClampedArray(W*H*4),base=H-60;
 const items=[{m,x:W/2/scale+dx,anim,t}];if(px)items.push({m:P,x:9});scene(b,W,H,items,{yaw,pitch,scale,base,...o});text(b,W,label,W/2,H-30,3);return b}
/** A close picture with the point p (model units) in its middle. */
function near(W,H,p,yaw,scale,label,{o=DAY,anim='idle',t=1,m=M}={}){const b=new Uint8ClampedArray(W*H*4),a=yaw*Math.PI/180;
 scene(b,W,H,[{m,x:W/2/scale-(Math.cos(a)*p[0]+Math.sin(a)*p[2]),anim,t}],{yaw,pitch:0,scale,base:H/2+p[1]*scale,bg:o.bg,floor:o.bg,dark:o.dark});text(b,W,label,W/2,H-28,3);return b}
if(want('ideas'))ideasSheet(OUT+'frater_474_ideas.png');
if(want('main')){const W=1800,H=1440,o=new Uint8ClampedArray(W*H*4);[[212,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']].forEach(([yaw,l],i)=>blit(o,W,panel(900,720,yaw,l,{scale:9.6,dx:i==2?2:0}),900,i%2*900,Math.floor(i/2)*720));save(OUT+'frater_474.png',W,H,o)}
if(want('close')){const W=1800,H=900,o=new Uint8ClampedArray(W*H*4);[[180,'FRONT'],[215,'THREE QUARTER']].forEach(([yaw,l],i)=>blit(o,W,near(900,900,[0,39,-4],yaw,25,l,{m:alone()}),900,i*900,0));save(OUT+'frater_474_close.png',W,H,o)}
if(want('night')){const W=1900,H=950,o=new Uint8ClampedArray(W*H*4);blit(o,W,panel(1000,950,200,'NIGHT',{scale:12,o:NIGHT}),1000,0,0);
 const b=new Uint8ClampedArray(900*950*4);scene(b,900,950,[{m:M,anim:'idle',t:6}],{cam:{eye:[-20,26,-135],at:[0,29,0],fov:36},...NIGHT});text(b,900,'SEEN BY A PLAYER, EIGHT BLOCKS AWAY',450,920,3);blit(o,W,b,900,1000,0);save(OUT+'frater_474_night.png',W,H,o)}
if(want('wrong')){const W=2100,H=1520,o=new Uint8ClampedArray(W*H*4),E=alone();
 const list=[near(700,760,[11,28,-9],182,22,'ONE HAND TOO MANY',{m:E}),near(700,760,[0,43,-6],180,38,'EYES HERE, LIGHT THERE',{m:E}),
  near(700,760,[0,15,-4],188,23,'OPEN, AND NO BODY',{m:E}),near(700,760,[-20,19,8],160,19,'ONE BROTHER IS YOU'),
  near(700,760,[0,39,3],0,21,'HIS BACK IS TURNED, HIS FACE IS NOT',{anim:'behind',t:3,m:(()=>{const c=Object.create(M);c.bones=E.bones.filter(b=>!/^cord/.test(b.name));return c})()}),near(700,760,[0,43,-4],196,28,'LATE PHASE, THE CLOTH LIFTS',{anim:'unveil',t:3,m:E,o:NIGHT})];
 list.forEach((b,i)=>blit(o,W,b,700,i%3*700,Math.floor(i/3)*760));save(OUT+'frater_474_wrong.png',W,H,o)}
