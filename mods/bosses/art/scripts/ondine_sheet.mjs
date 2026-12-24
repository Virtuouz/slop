// Pictures of Ondine, day, night, close, beside a player, a strip for each animation. usage: node ondine_sheet.mjs <output folder> [name of one picture]
import{ondine}from'./ondine.mjs';
import{scene,text,stack,row,player,view}from'./ondine_lib.mjs';
const dir=(process.argv[2]||'.')+'/',only=process.argv[3],P=player(),M=ondine(),C=ondine({vision:true});
const day={floor:[70,72,70]},night={dark:1,bg:[14,15,24],floor:[9,10,13]};
/** Models side by side on one ground line, fitted and labelled. items: [model, name, anim, t]. */
function panel(items,W,H,{label,yaw=180,pitch=5,scale,gap=10,...o}){const at=items.map(([m,name,anim,t])=>{m.pose=anim?m.sample(anim,t):null;const pts=m.quads().flatMap(q=>q.p.map(p=>view(yaw,pitch,p)));m.pose=null;
  const xs=pts.map(p=>p[0]),ys=pts.map(p=>p[1]);return{m,name,anim,t,x0:Math.min(...xs),x1:Math.max(...xs),y0:Math.min(0,...ys),y1:Math.max(...ys)}});
 const total=at.reduce((n,i)=>n+i.x1-i.x0+gap,-gap),top=Math.max(...at.map(i=>i.y1)),low=Math.min(...at.map(i=>i.y0));
 const k=scale||Math.min((W-30)/total,(H-70)/(top-low));let x=(W/k-total)/2;for(const i of at){i.x=x-i.x0;i.c=(x+(i.x1-i.x0)/2)*k;x+=i.x1-i.x0+gap}
 const b=new Uint8ClampedArray(W*H*4);scene(b,W,H,at,{yaw,pitch,scale:k,base:H-34+low*k,...o});for(const i of at)if(i.name)text(b,W,i.name,i.c,H-22,2);if(label)text(b,W,label,label.length*6+16,10,3);return{o:b,W}}
/** The same view for every frame: the model's own middle stays in the middle, the ground where it is. */
function frame(anim,t,W,H,{yaw,pitch=6,scale,label,m=M,at=[0,60,8],foot=70,...o}){const b=new Uint8ClampedArray(W*H*4),c=view(yaw,pitch,at),items=[{m,x:W/2/scale-c[0],anim,t}];
 scene(b,W,H,items,{yaw,pitch,scale,base:H-foot,...day,...o});text(b,W,label,label.length*6+16,10,3);return{o:b,W}}
const make=(name,W,rows)=>{if(!only||only==name){stack(dir+'ondine_'+name+'.png',W,rows());console.log(name)}};
const alone=(anim,t)=>[[M,'',anim,t]],both=(anim,t)=>[[P,'PLAYER'],[M,'ONDINE',anim,t]];

for(const[name,o]of[['sides',day],['night',night]])make(name,1900,()=>[
 row([panel(alone('idle',0),950,760,{yaw:180,scale:5,label:'FRONT, STANDING',...o}),panel(alone('idle',0),950,760,{yaw:215,pitch:8,scale:5,label:'THREE QUARTER',...o})]),
 row([panel(alone('idle',0),950,760,{yaw:90,scale:5,label:'HER RIGHT SIDE',...o}),panel(alone('idle',0),950,760,{yaw:270,scale:5,label:'HER LEFT SIDE',...o})]),
 row([panel(alone('idle',0),950,760,{yaw:0,scale:5,label:'BACK',...o}),panel(alone('idle',0),950,760,{yaw:145,pitch:22,scale:5,label:'FROM ABOVE',...o})])]);
make('player',1900,()=>[row([panel(both('idle',0),950,800,{yaw:180,scale:5.2,label:'STANDING, BY DAY',...day}),panel(both('hover',.6),950,800,{yaw:215,pitch:8,scale:5.2,label:'HOVERING, BY DAY',...day})]),
 row([panel(both('idle',0),950,800,{yaw:180,scale:5.2,label:'STANDING, AT NIGHT',...night}),panel(both('hover',.6),950,800,{yaw:215,pitch:8,scale:5.2,label:'HOVERING, AT NIGHT',...night})])]);

// close: the face, and the hands, the maw and a wing
const close=(n,dy,yaw,pitch,S,label,anim,at,W,H,o=M,bg=[92,98,108])=>{o.pose=anim?o.sample(anim,at):null;const bone=o.bones.find(b=>b.name==n),mx=o.matrix(bone),p=bone.pivot,q=[p[0],p[1]+dy,p[2]],c=[0,1,2].map(i=>mx[i*4]*q[0]+mx[i*4+1]*q[1]+mx[i*4+2]*q[2]+mx[i*4+3]);o.pose=null;
 const v=view(yaw,pitch,c),b=new Uint8ClampedArray(W*H*4);scene(b,W,H,[{m:o,x:W/2/S-v[0],anim,t:at}],{yaw,pitch,scale:S,base:H/2+v[1]*S,floor:bg,bg,dark:bg[0]<30});text(b,W,label,label.length*6+16,10,3);return{o:b,W}};
make('face',1920,()=>[row([close('head',4,180,0,27,'FRONT','idle',0,640,800),close('head',4,214,3,27,'THREE QUARTER','idle',0,640,800),close('head',4,268,0,27,'SIDE','idle',0,640,800)])]);
make('close',1800,()=>[row([close('head',-8,180,0,13,'FRONT','idle',0,900,700),close('head',-8,218,6,13,'THREE QUARTER','idle',0,900,700)]),
 row([close('tail_head',14,180,0,11,'THE OTHER MOUTH','pose_tail_bite',.5,900,700),close('tail_head',10,245,8,11,'SWALLOWING','pose_tail_swallow',.9,900,700)])]);
make('pale',1900,()=>[row([panel([[M,'REAL','idle',0],[C,'COPY','idle',0]],1900,760,{yaw:180,scale:5,gap:30,label:'BY DAY: A COPY IS PALER, AND ITS LOWER WING EYES ARE SHUT',...day})]),
 row([panel([[M,'REAL','idle',0],[C,'COPY','idle',0]],1900,760,{yaw:180,scale:5,gap:30,label:'AT NIGHT',...night})]),
 row([close('wing_hind_right',-4,180,0,11,'REAL: LOWER WING','idle',0,950,520,M),close('wing_hind_right',-4,180,0,11,'COPY: SHUT EYE','idle',0,950,520,C)])]);

// one strip for each animation, four frames
const strip=(name,anim,times,o,words)=>make(name,1920,()=>[row(times.map((t,i)=>frame(anim,t,480,620,{label:words[i],scale:4,...o})))]);
strip('idle','idle',[0,1.2,2.6,3.6],{yaw:200},['IDLE: STANDS','HEAD TILTS','TAIL LOOKS AWAY','TAIL SNAPS']);
strip('walk','walk',[0,.4,.8,1.2],{yaw:100},['WALK: RIGHT AHEAD','LEFT PASSES','LEFT AHEAD','RIGHT PASSES']);
strip('walk_legs','walk',[0,.4,.8,1.2],{yaw:100,scale:8,at:[0,25,0],foot:40},['LEGS: RIGHT AHEAD','LEFT PASSES','LEFT AHEAD','RIGHT PASSES']);
strip('walk_front','walk',[0,.4,.8,1.2],{yaw:195},['WALK, FRONT 1','2','3','4']);
strip('hover','hover',[0,.5,1,2.3],{yaw:205},['HOVER: WINGS OPEN','FRONT PAIR LEADS','THE OTHERS FOLLOW','TAIL ACROSS']);
strip('fly','fly',[0,.3,.6,.9],{yaw:100,scale:3.6},['FLY 1','FLY 2','FLY 3','FLY 4']);
strip('fly_front','fly',[0,.3,.6,.9],{yaw:215,pitch:8,scale:3.4,at:[12,62,10]},['FLY, FRONT 1','2','3','4']);
strip('takeoff','takeoff',[0,.4,.65,1.2],{yaw:130},['TAKE OFF: STANDS','SINKS, WINGS UP','BEATS','HOVERS']);
strip('land','land',[0,.4,.85,1.2],{yaw:130},['LAND: HOVERS','BRAKES','KNEES TAKE IT','STANDS']);
for(const[name,times,words,o]of[['pose_tail_bite',[0,.15,.3,.5],'BITE',{yaw:130,scale:3,at:[0,60,-25]}],['pose_tail_reach',[0,.15,.3,.5],'REACH',{yaw:100,scale:2.9,at:[0,60,-28]}],
  ['pose_tail_swallow',[.55,.8,1.05,1.3],'SWALLOW',{yaw:100,scale:4,at:[0,70,8]}],['pose_shroud',[0,.35,.7,1],'SHROUD',{yaw:190,scale:3.6}]])
 strip(name,name,times,o,times.map((_,i)=>words+' '+(i+1)));
strip('spawn','spawn',[.6,1.3,1.6,2.5],{yaw:200,scale:3.5},['ARRIVE: COCOON','BURSTS','WIDE OPEN','STANDS']);
strip('burst','spawn',[1.15,1.38,1.5,1.7],{yaw:185,scale:3.5},['COCOON','UPPER PAIR OPENS','THEN THE LOWER','BOTH OPEN']);
strip('hurt','hurt',[0,.05,.16,.4],{yaw:205,scale:4.2},['HURT: BEFORE','FLINCH','RECOILS','BACK']);
strip('weak','weak',[0,.9,1.8,2.55],{yaw:205,scale:4.2,at:[10,30,8]},['WEAK: DOWN','BREATHES IN','BREATHES OUT','SHUDDERS']);
strip('weak_side','weak',[0,.9,1.8,2.55],{yaw:100,scale:4,at:[0,30,8]},['WEAK, SIDE 1','2','3','4']);
strip('phase','phase',[.5,.72,.95,1.3],{yaw:195,scale:3.3},['CHANGE: DRAWS IN','UPPER PAIR FIRST','THEN THE LOWER','SETTLES']);
strip('death','death',[0,.55,1.1,1.5],{yaw:160,scale:3,at:[0,40,0]},['DEATH 0.0 S','0.55: SIGHS','1.1: EYES CLOSE','1.5: SINKS']);
strip('death_2','death',[1.9,2.25,2.6,3],{yaw:160,scale:3,at:[0,40,0]},['1.9: WINGS CRUMBLE','2.25','2.6: DOWN','3.0: HELD']);
strip('death_side','death',[1.1,1.9,2.4,3],{yaw:105,scale:3.4,at:[0,40,0]},['SIDE 1.1','1.9','2.4','3.0']);
make('death_weak',1900,()=>[row([panel(alone('weak',.9),950,560,{yaw:205,pitch:8,scale:5,label:'WEAK: ON HER KNEES',...day}),panel(alone('death',3),950,560,{yaw:205,pitch:8,scale:5,label:'DEAD',...day})]),
 row([panel(alone('weak',.9),950,560,{yaw:205,pitch:8,scale:5,label:'WEAK, AT NIGHT',...night}),panel(alone('death',3),950,560,{yaw:205,pitch:8,scale:5,label:'DEAD, AT NIGHT',...night})])]);
make('hurt_far',1920,()=>{const far=(anim,t,label)=>{const o=frame(anim,t,480,300,{yaw:200,scale:1.6,label,foot:20});return o};
 return[row([far('idle',0,'10 BLOCKS: STANDING'),far('hurt',.05,'HIT'),far('hover',0,'HOVERING'),far('hurt',.05,'HIT')])]});
