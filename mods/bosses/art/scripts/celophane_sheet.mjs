// Pictures of Celophane: node celophane_sheet.mjs <out folder> [sides night face player hands strips]
import M,{ARM}from'./celophane.mjs';
import{scene,text,save,blit,player,SIZE}from'./celophane_lib.mjs';
const OUT=process.argv[2]+'/celophane_',want=process.argv.slice(3),P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[12,12,24],floor:[9,9,13],stars:700};
const on=n=>!want.length||want.includes(n);
/** Where a point of a bone (its pivot by default) is in a pose. */
export function where(bone,anim,t,p){const b=M.bones.find(q=>q.name==bone);M.pose=anim?M.sample(anim,t):null;const X=M.matrix(b),v=p||b.pivot;M.pose=null;return[0,1,2].map(i=>X[i*4]*v[0]+X[i*4+1]*v[1]+X[i*4+2]*v[2]+X[i*4+3])}
function panel(W,H,label,items,o){const b=new Uint8ClampedArray(W*H*4);scene(b,W,H,items,{base:H-40,...o});if(label)text(b,W,label,W/2,H-24,3);return b}
/** A view with one point of the model in the middle. */
function close(W,H,label,pt,scale,{yaw=180,anim,t=0,items=[],...o}={}){const a=yaw*Math.PI/180,x=Math.cos(a)*pt[0]+Math.sin(a)*pt[2],z=-Math.sin(a)*pt[0]+Math.cos(a)*pt[2],p=(o.pitch||0)*Math.PI/180,y=Math.cos(p)*pt[1]-Math.sin(p)*z;
 return panel(W,H,label,[{m:M,anim,t},...items],{yaw,pitch:0,scale,cx:W/2-x*scale,base:H/2+y*scale,bg:DAY.bg,floor:DAY.floor,...o})}
function grid(file,W,H,cols,parts){const rows=Math.ceil(parts.length/cols),o=new Uint8ClampedArray(W*cols*H*rows*4);parts.forEach((p,i)=>blit(o,W*cols,p,W,i%cols*W,Math.floor(i/cols)*H));save(OUT+file,W*cols,H*rows,o)}
const SIDES=[[215,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']];
for(const[name,o]of[['sides',DAY],['night',NIGHT]])if(on(name))grid(name+'.png',800,800,4,SIDES.map(([yaw,l])=>{const a=yaw*Math.PI/180;return panel(800,800,l,[{m:M,anim:'idle',t:1,x:0},{m:P,x:-330,z:0}],{yaw,pitch:5,scale:.95,...o})}));
if(on('face')){const c=[0,where('muzzle','idle',1)[1]+12,where('muzzle','idle',1)[2]];
 grid('face.png',800,900,3,[close(800,900,'FACE',c,7,{anim:'idle',t:1}),close(800,900,'THREE QUARTER',c,7,{yaw:215,anim:'idle',t:1}),close(800,900,'SIDE',c,7,{yaw:270,anim:'idle',t:1}),
  close(800,900,'THE HALVES OPEN ALONG THE CRACK',c,7,{anim:'face_open',t:2.5}),close(800,900,'AT NIGHT',c,7,{anim:'idle',t:1,...NIGHT}),close(800,900,'SHE NOTICES YOU',c,7,{anim:'idle',t:9.5})])}
if(on('hands')){const h=n=>where('hand_'+n,'idle',1),tip=n=>where('finger2_'+n+'_mid','idle',1),mid=n=>h(n).map((v,i)=>(v+tip(n)[i])/2);
 const part=(n,l,o)=>close(700,700,l,mid(n),9,{anim:'idle',t:1,...o});
 // only the hand and its arm
 const only=n=>({hide:b=>!new RegExp(`^(hand|finger\\d|thumb|forearm|knuckles)_${n}(_|$)`).test(b)});
 const flat=n=>{const t=4;M.pose=M.sample('reach_'+n,t);const q=M.quads();M.pose=null;const p=where('hand_'+n,'reach_'+n,t),b=new Uint8ClampedArray(700*700*4),S=8;
  scene(b,700,700,[{m:M,quads:q}],{yaw:0,pitch:90,scale:S,cx:350-p[0]*S,base:350-(p[2]-22)*S,bg:DAY.floor,floor:DAY.floor,...only(n)});text(b,700,(n=='r'?'RIGHT':'LEFT')+' HAND FLAT, FROM ABOVE',350,676,3);return b};
 grid('hands.png',700,700,3,[part('r','RIGHT HAND, IDLE',{yaw:215,...only('r')}),part('r','RIGHT HAND, FRONT',only('r')),flat('r'),part('l','LEFT HAND, IDLE',{yaw:145,pitch:40,...only('l')}),part('l','LEFT HAND, FROM ABOVE',{yaw:180,pitch:70,...only('l')}),flat('l')])}
if(on('player')){const t=4,hand=where('finger2_r','reach_r',t),ground={bg:[30,24,42],floor:[120,122,92]};
 const pl={m:P,x:hand[0]-34,z:hand[2]+4};
 grid('reach.png',1200,800,2,[panel(1200,800,'RIGHT HAND DOWN, FROM THE FRONT',[{m:M,anim:'reach_r',t},pl],{yaw:180,pitch:10,scale:1.35,base:640,...DAY}),
  panel(1200,800,'FROM THE SIDE',[{m:M,anim:'reach_r',t},{...pl}],{yaw:270,pitch:6,scale:1.35,base:660,cx:560,...DAY}),
  (()=>{const b=new Uint8ClampedArray(1200*800*4),eye=[hand[0]-120,70,hand[2]-190];scene(b,1200,800,[{m:M,anim:'reach_r',t},{m:P,x:hand[0]-34,z:hand[2]-6}],{cam:{eye,at:[hand[0]+10,80,hand[2]+60],fov:70},...ground});text(b,1200,'AS ANOTHER PLAYER SEES IT',600,776,3);return b})(),
  close(1200,800,'THE HAND AND A PLAYER',[hand[0],28,hand[2]],4.6,{yaw:205,pitch:12,anim:'reach_r',t,items:[pl],floor:[70,72,70],bg:DAY.bg,base:600})]);
 // next to a player as she floats, and what that player sees of her from 25 blocks
 const a=panel(900,900,'NEXT TO A PLAYER, 40 BLOCKS TO THE CROWN',[{m:M,anim:'idle',t:1},{m:P,x:-220,z:-20}],{yaw:180,pitch:0,scale:1.15,...DAY});
 const eye=[0,25.9,-400],face=where('muzzle','idle',9.5);const b=new Uint8ClampedArray(900*900*4);scene(b,900,900,[{m:M,anim:'idle',t:9.5}],{cam:{eye,at:[0,face[1]-110,0],fov:70},...NIGHT});text(b,900,'FROM A PLAYER 25 BLOCKS IN FRONT',450,876,3);
 grid('player.png',900,900,2,[a,b])}
if(on('strips')){const strip=(name,times,o={})=>grid('strip_'+name+'.png',600,720,4,times.map(t=>panel(600,720,name.toUpperCase().replace('_',' ')+' '+t+' S',[{m:M,anim:name,t},...(o.items||[])],{yaw:200,pitch:6,scale:.86,...DAY,...o.o})));
 strip('idle',[0,2,4,6,8,9.5,12,14]);strip('move',[0,2,4,6],{o:{yaw:180}});
 for(const n of['r','l']){const h=where('hand_'+n,'reach_'+n,4);strip('reach_'+n,[0,.5,1,1.5,2,2.5,3,4],{items:[{m:P,x:h[0]+(n=='r'?-50:50),z:h[2]-20}],o:{yaw:n=='r'?215:145,pitch:12,scale:.82,base:600}})}
 const c=[0,where('muzzle','idle',0)[1]+10,where('muzzle','idle',0)[2]];
 grid('strip_face_open.png',600,720,4,[0,.8,1.6,2.5].map(t=>close(600,720,'FACE OPEN '+t+' S',c,5.5,{anim:'face_open',t})))}
