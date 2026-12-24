// Sheets of the lady of the cosmos: node cosmos_lady_sheet.mjs <out folder>
import M from'./cosmos_lady.mjs';
import{scene,text,box,save,blit,player}from'./cosmos_lady_lib.mjs';
import{ideasSheet}from'./cosmos_lady_ideas.mjs';
const OUT=process.argv[2]+'/',P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[12,12,24],floor:[9,9,13],stars:700};
function panel(W,H,yaw,label,{scale=3,px=true,o={},t=1,pitch=5,dragon}={}){const b=new Uint8ClampedArray(W*H*4),base=H-44;
 const items=[{m:M,x:W/2/scale+(px?14:0),anim:'idle',t}];if(px)items.push({m:P,x:22});
 scene(b,W,H,items,{yaw,pitch,scale,base,...o});if(label)text(b,W,label,W/2,H-28,3);return b}
ideasSheet(OUT+'cosmos_lady_ideas.png');
{const W=2000,H=1520,o=new Uint8ClampedArray(W*H*4);[[215,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']].forEach(([yaw,l],i)=>blit(o,W,panel(1000,760,yaw,l,{o:DAY}),1000,i%2*1000,Math.floor(i/2)*760));save(OUT+'cosmos_lady.png',W,H,o)}
// head and upper body, and the face of the late phase
{const W=2400,H=900,o=new Uint8ClampedArray(W*H*4),S=8,cy=167;
 [[180,'FRONT','idle',1],[215,'THREE QUARTER','idle',1],[180,'LATE PHASE, THE CRACK OPENS','open',3]].forEach(([yaw,l,anim,t],i)=>{const b=new Uint8ClampedArray(800*900*4);scene(b,800,900,[{m:M,x:400/S,anim,t}],{yaw,pitch:2,scale:S,base:450+cy*S,bg:[92,98,108],floor:[92,98,108]});text(b,800,l,400,872,3);blit(o,W,b,800,i*800,0)});save(OUT+'cosmos_lady_close.png',W,H,o)}
// only head and shoulders
{const W=2400,H=900,o=new Uint8ClampedArray(W*H*4),S=15;
 [[180,'FRONT'],[222,'THREE QUARTER'],[270,'SIDE']].forEach(([yaw,l],i)=>{const b=new Uint8ClampedArray(800*900*4),h=M.matrix(M.bones.find(q=>q.name=='head')),p=[0,180,-4],c=[0,1,2].map(k=>h[k*4]*p[0]+h[k*4+1]*p[1]+h[k*4+2]*p[2]+h[k*4+3]),a=yaw*Math.PI/180;
  scene(b,800,900,[{m:M,x:400/S-(Math.cos(a)*c[0]+Math.sin(a)*c[2])}],{yaw,pitch:0,scale:S,base:430+c[1]*S,bg:[92,98,108],floor:[92,98,108]});text(b,800,l,400,872,3);blit(o,W,b,800,i*800,0)});save(OUT+'cosmos_lady_face.png',W,H,o)}
// night, and as a player on the ground sees her
{const W=2000,H=1100,o=new Uint8ClampedArray(W*H*4);blit(o,W,panel(1100,1100,212,'NIGHT',{scale:4.2,o:NIGHT}),1100,0,0);
 const b=new Uint8ClampedArray(900*1100*4);scene(b,900,1100,[{m:M,anim:'idle',t:9.5}],{cam:{eye:[-55,27,-250],at:[0,122,0],fov:58},...NIGHT});text(b,900,'FROM THE GROUND, WHEN SHE NOTICES YOU',450,1070,3);blit(o,W,b,900,1100,0);save(OUT+'cosmos_lady_night.png',W,H,o)}
// idle
{const W=2400,H=620,o=new Uint8ClampedArray(W*H*4);[0,4,9.5,13].forEach((t,i)=>blit(o,W,panel(600,620,195,'IDLE '+t+' S',{scale:2.3,px:false,t,o:DAY}),600,i*600,0));save(OUT+'cosmos_lady_idle.png',W,H,o)}
// next to the dragon's hit box
{const W=1600,H=760,scale=2.6,o=new Uint8ClampedArray(W*H*4),base=H-50;scene(o,W,H,[{m:P,x:30},{m:M,x:150,anim:'idle',t:1}],{yaw:180,pitch:0,scale,base,...DAY});
 const x=Math.round(290*scale)+40;box(o,W,x,base-Math.round(128*scale),x+Math.round(256*scale),base);
 text(o,W,'ENDER DRAGON, HIT BOX',x+333,base-190,2,[220,190,240]);text(o,W,'16 x 16 x 8 BLOCKS',x+333,base-165,2,[220,190,240]);text(o,W,'PLAYER',30*scale,H-30,2);text(o,W,'COSMOS LADY, 14 BLOCKS',150*scale,H-30,2);save(OUT+'cosmos_lady_scale.png',W,H,o)}
