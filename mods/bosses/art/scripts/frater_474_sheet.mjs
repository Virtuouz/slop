// Sheets of Frater 474: node frater_474_sheet.mjs <out folder> [name]. Names: see the bottom of the file.
import M from'./frater_474.mjs';
import Br,{STAGES as BRS}from'./frater_474_brother.mjs';
import{you,STAGES as YOUS}from'./frater_474_mirror.mjs';
import{scene,text,save,blit,player}from'./frater_474_lib.mjs';
const OUT=process.argv[2]+'/frater_',only=process.argv[3],P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[11,12,20],floor:[8,8,12]};
const want=k=>!only||only==k;
/** A model as the game shows it at a stage: without the bones that stage leaves out, and all on them. */
const staged=(m,rules,n)=>{const by=Object.fromEntries(m.bones.map(b=>[b.name,b])),off=b=>!!b&&(rules.some(([p,a,z=99])=>b.name.startsWith(p)&&(n<a||n>z))||off(by[b.parent])),
 v=Object.assign(Object.create(Object.getPrototypeOf(m)),m,{bones:m.bones.map(b=>off(b)?{...b,cubes:[]}:b)});return v};
/** A model moved to a place on the floor (and scaled), as its own thing with its own clock. */
const place=(m,[x,z],k=1)=>({tex:m.tex,glow:m.glow,tw:m.tw,set pose(v){m.pose=v},sample:(a,t)=>m.sample(a,t),quads:()=>m.quads().map(q=>({...q,p:q.p.map(p=>[p[0]*k+x,p[1]*k,p[2]*k+z])}))});
const mine=(which,slim,at,anim,t)=>you(which,slim).map(m=>({m:place(m,at,.9375),x:0,anim,t}));
const LATE_BROTHER=.8,LATE_YOU=1.4;
/** A moment of an animation that began at 0, for one who is `late` behind: before it starts he is as before it. */
const lag=(m,anim,t,late)=>{const s=t-late;if(s>=0||m.anims[anim].loop=='loop')return[anim,s];return anim=='appear'?['vanish',9]:anim=='spawn'?['spawn',0]:['watched',0]};
/** He and his two brothers, the brothers late. */
const three=(anim,t,late=true)=>{const[a,s]=lag(Br,anim,t,late?LATE_BROTHER:0),[b,u]=lag(you('a')[0],anim,t,late?LATE_YOU:0);
 return[{m:M,x:0,anim,t},{m:place(Br,[24,16]),x:0,anim:a,t:s},...mine('a',false,[-27,6],b,u)]};
function view(W,H,items,yaw,label,{scale=9,o=DAY,pitch=5,base=H-60,at=0}={}){const b=new Uint8ClampedArray(W*H*4);
 scene(b,W,H,items.map(i=>({...i,x:i.x+W/2/scale+at})),{yaw,pitch,scale,base,...o});text(b,W,label,W/2,H-28,3);return b}
/** A close picture with the point p (model units) in its middle. */
function near(W,H,p,yaw,scale,label,{o=DAY,anim='idle',t=1,m=M,items}={}){const a=yaw*Math.PI/180,b=new Uint8ClampedArray(W*H*4),x=W/2/scale-(Math.cos(a)*p[0]+Math.sin(a)*p[2]);
 scene(b,W,H,(items||[{m,x:0,anim,t}]).map(i=>({...i,x:i.x+x})),{yaw,pitch:0,scale,base:H/2+p[1]*scale,bg:o.bg,floor:o.bg,dark:o.dark});text(b,W,label,W/2,H-28,3);return b}
const grid=(file,cols,w,h,list)=>{const rows=Math.ceil(list.length/cols),o=new Uint8ClampedArray(cols*w*rows*h*4);list.forEach((b,i)=>blit(o,cols*w,b,w,i%cols*w,Math.floor(i/cols)*h));save(OUT+file,cols*w,rows*h,o)};
const VIEWS=[[212,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']];
/** 4 columns of one model; frames: [time, words]. */
const strip=(file,anim,frames,{w=520,h=620,scale=8.6,yaw=196,o=DAY,items,pitch}={})=>grid(file,4,w,h,frames.map(([t,l,y])=>view(w,h,items?items(t):[{m:M,x:0,anim,t}],y??yaw,l,{scale,o,pitch})));

if(want('sides'))grid('sides.png',2,900,720,VIEWS.map(([yaw,l],i)=>view(900,720,[{m:M,x:i==2?2:0,anim:'idle',t:1},{m:P,x:9-450/9.6}],yaw,l,{scale:9.6})));
if(want('close'))grid('close.png',3,700,900,[[180,'FRONT'],[215,'THREE QUARTER'],[145,'THE OTHER SIDE']].map(([yaw,l])=>near(700,900,[0,37,-4],yaw,22,l)));
if(want('night')){const b=new Uint8ClampedArray(900*950*4);scene(b,900,950,three('idle',2.7),{cam:{eye:[-24,27,-150],at:[0,28,4],fov:40},...NIGHT});text(b,900,'SEEN BY A PLAYER, NINE BLOCKS AWAY',450,920,3);
 grid('night.png',2,1000,950,[view(1000,950,three('idle',1),196,'NIGHT',{scale:10.5,o:NIGHT}),(()=>{const w=new Uint8ClampedArray(1000*950*4);for(let i=0;i<w.length;i+=4)w.set([...NIGHT.bg,255],i);blit(w,1000,b,900,50,0);return w})()])}
if(want('wrong')){const two=[...mine('a',false,[-11,0],'idle',5),...mine('b',true,[11,0],'idle',2)];
 grid('wrong.png',3,700,760,[near(700,760,[10,27,-10],176,27,'ONE HAND TOO MANY'),near(700,760,[0,42,-6],180,30,'EYES HERE, LIGHT THERE'),
  near(700,760,[0,18,-4],188,21,'OPEN, AND NO BODY'),near(700,760,[0,18,0],184,17,'ONE BROTHER IS YOU',{items:two}),
  near(700,760,[0,39,3],0,21,'HIS BACK IS TURNED, HIS FACE IS NOT',{anim:'behind',t:3,m:(()=>{const c=Object.create(M);c.bones=M.bones.filter(b=>!/^cord/.test(b.name));return c})()}),
  near(700,760,[0,43,-4],196,28,'LATE PHASE, THE CLOTH LIFTS',{anim:'phase',t:1.5,o:NIGHT})])}
if(want('brother'))grid('brother.png',4,500,720,[...VIEWS.map(([yaw,l])=>view(500,720,[{m:Br,x:0,anim:'idle',t:1}],yaw,l,{scale:10.5})),
 ...[[180,'NEXT TO A PLAYER'],[212,'THREE QUARTER']].map(([yaw,l])=>view(500,720,[{m:Br,x:5,anim:'idle',t:1},{m:P,x:-15}],yaw,l,{scale:9})),view(500,720,[{m:Br,x:0,anim:'idle',t:1}],196,'NIGHT',{scale:10.5,o:NIGHT}),near(500,720,[0,44,-4],196,26,'FACE',{m:Br})]);
if(want('mirror')){const list=[];for(const[w,slim,n]of[['a',false,'SKIN A, WIDE ARMS'],['b',true,'SKIN B, SLIM ARMS']]){
  for(const[yaw,l]of[[180,n],[218,'THREE QUARTER'],[270,'SIDE'],[0,'BACK']])list.push(view(500,720,mine(w,slim,[0,0],'idle',1.6),yaw,l,{scale:14}))}
 list.push(view(500,720,[...mine('a',false,[5,0],'idle',1),{m:P,x:-17}],180,'NEXT TO A PLAYER',{scale:11,at:6}),view(500,720,mine('a',false,[0,0],'idle',1),196,'NIGHT',{scale:14,o:NIGHT}),
  near(500,720,[0,26,0],180,42,'FACE, WIDE',{items:mine('a',false,[0,0],'idle',1)}),near(500,720,[0,26,0],180,42,'FACE, SLIM',{items:mine('b',true,[0,0],'idle',1)}));
 grid('mirror.png',4,500,720,list)}
if(want('idle')){const f=[[0,'0 S  AT REST'],[2.8,'2.8 S  THE LIGHT LOOKS ASIDE'],[4.5,'4.5 S  FINGERS CURL'],[6.5,'6.5 S  THE LIGHT COMES BACK'],[8.4,'8.4 S  THE CLOTH BREATHES IN'],[9.8,'9.8 S  STILL'],[10.35,'10.3 S  THE THIRD HAND'],[10.9,'10.9 S  TAKES HOLD AGAIN']];
 strip('idle.png','idle',f,{scale:9.6});
 grid('idle_close.png',4,520,620,f.map(([t,l])=>near(520,620,[2,33,-6],188,19,l,{t})))}
if(want('walk'))strip('walk.png','walk',[[0,'0 S'],[1,'1 S'],[2,'2 S'],[3,'3 S'],[0,'0 S  SIDE',270],[1,'1 S  SIDE',270],[2,'2 S  SIDE',270],[3,'3 S  SIDE',270]]);
if(want('vanish'))strip('vanish.png','vanish',[[0,'0 S'],[.12,'0.12 S  SMALL THINGS'],[.24,'0.24 S  ARMS'],[.34,'0.34 S  THE ROBE CLOSES'],[.42,'0.42 S  THE CORRIDOR STAYS'],[.49,'0.49 S  A FACE'],[.56,'0.56 S  THE CLOTH'],[.64,'0.64 S  THE RING']]);
if(want('appear'))strip('appear.png','appear',[[.04,'0.04 S'],[.12,'0.12 S  THE RING'],[.23,'0.23 S  A FACE'],[.29,'0.29 S  ALL OF HIM'],[.34,'0.34 S'],[.55,'0.55 S  CORDS'],[.75,'0.75 S  ONE HAND LATE'],[.9,'0.9 S']]);
const together=(file,anim,times)=>strip(file,anim,times.map(t=>[t,t+' S']),{w:640,h:520,scale:6.4,items:t=>three(anim,t)});
if(want('together')){together('together_vanish.png','vanish',[0,.4,.8,1.1,1.45,1.8,2,2.1]);together('together_appear.png','appear',[.1,.3,.9,1.1,1.5,1.7,2,2.4]);
 together('together_gesture.png','gesture',[.9,1.4,2.2,2.8,3.4,4.2,4.8,5.4]);
 strip('together_walk.png','walk',[0,1,2,3].map(t=>[t,t+' S']),{w:640,h:520,scale:6.4,yaw:205,items:t=>three('walk',t)})}
// struck: the two brothers at each step, and coming apart and back
const bro=(n,at=[0,0])=>({m:place(staged(Br,BRS,n),at),x:0}),you_=(n,which='a',slim=false,at=[0,0])=>you(which,slim).map(m=>({m:place(staged(m,YOUS,n),at,.9375),x:0}));
const one=(who,n,anim,t)=>who=='brother'?[{...bro(n),anim,t}]:you_(n,...(who=='slim'?['b',true]:['a',false])).map(i=>({...i,anim,t}));
const SIZE={brother:{w:500,h:720,scale:10.5},mirror:{w:500,h:560,scale:13},slim:{w:500,h:560,scale:13}};
const sheet=(file,who,frames)=>{const{w,h,scale}=SIZE[who];grid(file,4,w,h,frames.map(([n,anim,t,l,yaw=196,o=DAY])=>view(w,h,one(who,n,anim,t),yaw,l,{scale,o})))};
if(want('wounds'))for(const who of['brother','mirror','slim'])sheet('wounds_'+who+'.png',who,[[DAY,196,''],[NIGHT,188,', NIGHT']].flatMap(([o,yaw,l])=>[0,1,2,3].map(n=>[n,n?'idle_'+n:'idle',1,(n?n+(n>1?' BLOWS':' BLOW'):'WHOLE')+l,yaw,o])));
if(want('struck'))for(const who of['brother','mirror'])sheet('struck_'+who+'.png',who,[1,2,3].flatMap(n=>[0,.06,.2,.5].map(t=>[n,'hurt_'+n,t,'BLOW '+n+', '+t+' S'])));
if(want('break'))for(const who of['brother','mirror'])sheet('break_'+who+'.png',who,[0,.25,.45,.6,.75,.9,1.05,1.2].map(t=>[3,'break',t,'BREAKS, '+t+' S']));
if(want('return'))for(const who of['brother','mirror'])sheet('return_'+who+'.png',who,[.15,.35,.55,.75,.95,1.15,1.32,1.5].map(t=>[0,'return',t,'RETURNS, '+t+' S']));
// step 3
const times=(ts,words={})=>ts.map(t=>[t,t+' S'+(words[t]?'  '+words[t]:'')]);
if(want('spawn'))strip('spawn.png','spawn',times([.5,.8,1.1,1.5,1.75,2.05,2.3,2.5],{.5:'A DOOR',1.1:'A RING IN IT',1.75:'THE CLOTH',2.5:'THE THIRD HAND'}));
if(want('hurt'))grid('hurt.png',4,520,620,times([0,.08,.2,.4],{.08:'IT LOOKS THERE',.2:'THE HAND SLIPS'}).map(([t,l])=>near(520,620,[2,33,-6],188,17,l,{t,anim:'hurt'})));
if(want('hurt')){ // as a player ten blocks away sees it
 const far=(anim,t,l)=>{const b=new Uint8ClampedArray(520*620*4);scene(b,520,620,[{m:M,x:0,anim,t}],{cam:{eye:[0,27,-160],at:[0,30,0],fov:30},...DAY});text(b,520,l,260,592,3);return b};
 grid('hurt_far.png',4,520,620,[far('idle',0,'BEFORE'),far('hurt',.1,'HIT, TEN BLOCKS AWAY'),far('hurt',.32,'0.32 S'),far('hurt_1',.1,'HIT IN THE LATE PHASE')])}
if(want('weak')){strip('weak.png','weak',[[0,'FRONT',180],[1.5,'THREE QUARTER',215],[3,'SIDE',270],[4.5,'BACK',0]]);
 grid('weak_close.png',2,800,800,[near(800,800,[0,36,-6],180,20,'WEAK, THE RING BARE',{anim:'weak',t:1}),near(800,800,[0,36,-6],215,20,'WEAK',{anim:'weak',t:2.5})])}
if(want('phase')){strip('phase.png','phase',times([0,.45,.9,1.5],{.45:'DRAWN IN',.9:'IT LIFTS',1.5:'ONLY THE RING'}));
 strip('stage_1.png','idle_1',[[0,'STAGE 1  FRONT',180],[2.8,'THREE QUARTER',215],[1,'SIDE',270],[0,'BACK',0]],{h:700,scale:7})}
if(want('death')){const f=times([0,.5,1,1.4,1.9,2.4,2.65,3],{1:'EMPTY',1.9:'FACE UP',2.4:'STILL',3:'THE HAND HAS TAKEN HOLD'});
 strip('death.png','death',f,{pitch:0});
 strip('death_stage_1.png','death_1',times([0,.9,1.6,3]),{pitch:8,scale:7,h:700});
 grid('death_floor.png',2,900,640,[[196,'THE END, AS A PLAYER SEES IT',2.4],[196,'A MOMENT LATER',3]].map(([yaw,l,t])=>view(900,640,[{m:M,x:0,anim:'death',t}],yaw,l,{scale:10,pitch:32,base:640-300})))}
if(want('back'))grid('back.png',4,520,620,[['idle',0],['idle',6],['walk',1],['walk',3]].map(([anim,t])=>view(520,620,[{m:M,x:0,anim,t}],0,anim+' '+t+' S, THE BACK',{scale:8.6})));
if(want('step3_together')){together('together_spawn.png','spawn',[.8,1.6,2.1,2.5,2.9,3.3,3.6,3.9]);together('together_weak.png','weak',[0,1.5,3,4.5]);
 together('together_hurt.png','hurt',[.08,.9,1.5,2]);together('together_phase.png','phase',[.45,1.5,2.1,2.9]);strip('together_death.png','death',[0,.5,1,1.5,2,2.5,2.75,3].map(t=>[t,t+' S']),{w:640,h:520,scale:6.4,items:t=>three('death',t,false)})}
