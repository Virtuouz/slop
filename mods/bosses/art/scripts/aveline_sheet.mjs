// Writes Aveline's game files and pictures of them. Run with node; OUT says where the pictures go and ONLY which
// (main, stages, night, face, player, armor, a kind such as hurt, or one animation such as dash_0).
import fs from'node:fs';import{build,write}from'./aveline.mjs';import{stages}from'./aveline_story.mjs';import{line,stack,beside,steve,scene,text,DAY,NIGHT}from'./aveline_lib.mjs';
const OUT=process.env.OUT||'/tmp/claude-1000/s/583644040673/scratchpad/newbosses/game/';fs.mkdirSync(OUT,{recursive:true});
const m=build(),P=steve();write(m);
// Preview the flinch over her guard as the second controller does in game.
const sample=m.sample.bind(m);
m.sample=(name,t)=>name.startsWith('hurt_')?{...sample('idle_'+name.at(-1),t),...sample(name,t)}:sample(name,t);
const only=process.env.ONLY?.split(','),want=(...n)=>!only||n.some(x=>only.includes(x));
const out=(name,W,panels)=>stack(OUT+'aveline_'+name+'.png',W,panels);
const me=(label,stage,anim='idle_'+stage,t=0)=>[m,label,anim,t,stage];
const panel=(item,yaw,{W=475,H=480,scale=6.4,label,...o}={})=>line([item],{yaw,W,H,scale,label,...DAY,...o});
const NAME=['STAGE 0  THE KNIGHT','STAGE 1','STAGE 2','STAGE 3  FALLEN'];
if(want('main'))for(const s of[0,3])out('sides_stage'+s,1900,[[[180,'FRONT'],[215,'THREE QUARTER'],[270,'HER LEFT'],[90,'HER RIGHT']],[[0,'BACK'],[325,'BACK THREE QUARTER'],[145,'OTHER THREE QUARTER'],[235,'THREE QUARTER LOW']]].map((row,j)=>beside(475,row.map(([yaw,n],i)=>panel(me(n,s),yaw,{label:j==0&&i==0?NAME[s]:undefined,pitch:j==1&&i==3?-12:7,H:520,scale:s?5.6:6.6})))));
if(want('stages'))out('stages',1900,[[200,'FRONT'],[265,'SIDE']].map(([yaw,v])=>beside(475,[0,1,2,3].map(s=>panel(me(NAME[s],s),yaw,{label:s?undefined:v,H:520,scale:6.6})))));
if(want('player'))out('player',1900,[line([[P,'PLAYER'],...[0,1,2,3].map(s=>me(NAME[s],s))],{yaw:200,W:1900,H:520,scale:5.6,gap:6,...DAY})]);
if(want('night'))out('night',1900,[line([[P,'PLAYER'],...[0,1,2,3].map(s=>me(NAME[s],s))],{yaw:195,W:1900,H:520,scale:5.6,gap:6,...NIGHT}),line([[P,'PLAYER'],...[0,1,2,3].map(s=>me(NAME[s],s,'run_'+s,.1))],{yaw:250,W:1900,H:520,scale:5,gap:4,...NIGHT})]);
/** Head and shoulders, large. */
const close=(yaw,name,{S=34,W=475,H=560,y=41,stage=0,dark=0}={})=>{const o=new Uint8ClampedArray(W*H*4);m.stage=stage;m.pose=m.sample('idle_'+stage,0);
 const M=m.matrix(m.bones.find(b=>b.name=='head')),p=[0,y,-1],c=[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]),a=yaw*Math.PI/180;m.pose=null;
 scene(o,W,H,[{m,x:W/2/S-(Math.cos(a)*c[0]+Math.sin(a)*c[2]),anim:'idle_'+stage,t:0,stage}],{yaw,pitch:0,scale:S,base:H/2+c[1]*S,...(dark?NIGHT:{floor:[92,98,108]})});text(o,W,name,W/2,14,2);return o};
if(want('face'))out('face',1900,[beside(475,[close(180,'FRONT'),close(212,'THREE QUARTER'),close(270,'SIDE'),close(180,'NIGHT',{dark:1})]),beside(475,[0,1,2,3].map(s=>close(180,NAME[s],{stage:s})))]);
// her armor, from the front and from her left, with nothing in front of it
if(want('armor')){const bare=Object.create(m);bare.bones=m.bones.map(b=>/^(scythe|tail|clean_hair|growth_\d_(hair|scythe|wing))/.test(b.name)?{...b,cubes:[]}:b);
 const view=(s,yaw,name)=>{const o=new Uint8ClampedArray(475*520*4);bare.stage=s;bare.pose=bare.sample('idle_0',0);scene(o,475,520,[{m:bare,x:475/2/13,anim:'idle_0',t:0,stage:s}],{yaw,pitch:6,scale:13,base:520+13*13,floor:[92,98,108]});bare.pose=null;text(o,475,name,237,14,2);return o};
 out('armor',1900,[[195,'FRONT'],[250,'HER LEFT'],[130,'HER RIGHT']].map(([yaw,v])=>beside(475,[0,1,2,3].map(s=>view(s,yaw,NAME[s]+'  '+v)))))}
// one strip for each animation
const FRAMES={idle:len=>[0,.25,.5,.75].map((p,i)=>[p*len,(p*len).toFixed(1)+' S']),walk:len=>[[0,'LEFT PASSES'],[.25,'LEFT DOWN'],[.5,'RIGHT PASSES'],[.75,'RIGHT DOWN']].map(([p,n])=>[p*len,n]),run:len=>[0,.15,.3,.42].map((p,i)=>[p*len,'STRIDE '+(i+1)]),
 dash:()=>[[.22,'TAILS WARN'],[.5,'HELD'],[.75,'GLIDE'],[1.2,'STOPPED']],turn:()=>[[.3,'TAILS WARN'],[.55,'LEAVES'],[.7,'ROUND'],[1.15,'DONE']]};
const YAW={idle:200,walk:232,run:262,dash:245,turn:200};
const STORY={arrival:[[0,'KNEELS'],[1.2,'LOOKS UP'],[1.8,'RISES'],[2.5,'ON GUARD']],
 change_0_1:[[0,'BEFORE'],[.55,'HER EYE'],[1.2,'SLIPS'],[2.5,'AFTER']],change_1_2:[[.35,'DRAGGED'],[.95,'DOWN'],[1.7,'TRIES TO STAND'],[2.5,'CANNOT']],
 change_2_3:[[0,'BEFORE'],[1,'BENT BACK'],[1.55,'ON THE CLAW'],[2.5,'FALLEN']],death:[[0,'0.0'],[.2,'STRUCK 0.2'],[.6,'REELS 0.6'],[.9,'IT LETS GO 0.9'],[1.35,'HERSELF 1.35'],[1.85,'GOES DOWN 1.85'],[2.45,'BOWS 2.45'],[3,'HELD 3.0']],
 hurt:[[0,'BEFORE'],[.1,'HIT'],[.25,'HELD'],[.45,'BACK']],weak:[[0,'LOW'],[.33,'BREATH OUT'],[.65,'BREATH IN'],[1,'LOW']],
 weak_start:[[0,'ON GUARD'],[.25,'YIELDS'],[.62,'BRACES'],[1,'LOW']],weak_end:[[0,'LOW'],[.35,'PUSHES UP'],[.7,'RISES'],[1,'ON GUARD']]};
const TITLE={arrival:'ARRIVAL',death:'DEATH',change_0_1:'CHANGE 0 TO 1',change_1_2:'CHANGE 1 TO 2',change_2_3:'CHANGE 2 TO 3'};
// her story: several frames of one stage, or of two while she changes
for(const[name,A]of Object.entries(m.anims)){const kind=name.startsWith('change')?'change':name.split('_')[0];if(!['arrival','death','change','hurt','weak'].includes(kind)||!want(name,kind))continue;
 const[s,from]=stages(name),transition=/^weak_(start|end)_/.test(name),story=transition?name.slice(0,-2):kind;
 const frames=STORY[name]??STORY[story].map(([t,l])=>[kind=='weak'?t*A.length/(transition?1:2):t,l]);
 const rows=[];for(let r=0;r<frames.length;r+=4)rows.push(frames.slice(r,r+4));
 out(name,1900,rows.map((row,r)=>beside(475,row.map(([t,label],i)=>{m.from=from;const p=panel(me(label,s,name,t),/^(arrival|death|weak_[01]|hurt_0|change_0_1)$/.test(name)?160:212,{H:500,scale:6.2,pitch:9,label:i||r?undefined:TITLE[name]??kind.toUpperCase()+' - '+NAME[s]});m.from=undefined;return p}))))}
for(const[name,A]of Object.entries(m.anims)){const[kind,s]=name.split('_');if(!FRAMES[kind]||!want(name,kind))continue;
 out(name,1900,[beside(475,FRAMES[kind](A.length).map(([t,label],i)=>panel(me(label,+s,name,t),YAW[kind],{H:460,scale:6.2,pitch:9,label:i?undefined:kind.toUpperCase()+' - '+NAME[+s]})))])}
