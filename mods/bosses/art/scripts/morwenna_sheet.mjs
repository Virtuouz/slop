// Sheets of Morwenna's model. node morwenna_sheet.mjs <dir> [name...] writes <dir>/morwenna_<name>.png. Flat views without
// perspective, so sizes are true. A stand-in for the game's renderer: empty pixels are cut out, the glow mask is drawn at
// full light, and whatever goes under the ground is hidden.
import fs from'node:fs';
import{png,rng}from'../../../mob-affixes/art/scripts/lib.mjs';import{Model,stone}from'../../../mob-affixes/art/scripts/kit.mjs';
import'./morwenna_lib.mjs';import{build,parts}from'./morwenna.mjs';import{build as buildNun,VARIANTS}from'./morwenna_nun.mjs';

const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
// backgrounds: (u, v) in units from the middle of the ground line, v up; lit: how bright the model is, tint: air between
const BG={
 day:{at:(u,v)=>v<0?[62,62,68]:[92,96,108],lit:1.15},
 night:{at:(u,v)=>v<0?[9,8,12]:[16,14,22],lit:.24},
 stone:{at:(u,v)=>{const bx=Math.floor((u+(Math.floor(v/16)&1)*8)/16),by=Math.floor(v/16),n=hash(Math.floor(u/2),Math.floor(v),3),edge=((u+(by&1)*8)%16+16)%16<1||((v%16)+16)%16<1;
   const k=(edge?.6:.85+hash(bx,by)*.3)*(.88+n*.24)*(v<0?.75:1);return[44*k,43*k,50*k]},lit:.42},
 fog:{at:(u,v)=>{const n=hash(Math.floor(u/6),Math.floor(v/6),9)*.5+hash(Math.floor(u/14),Math.floor(v/14),5)*.5,t=Math.max(0,Math.min(1,v/130));
   const c=v<0?[58,20,20]:lerp([150,44,34],[70,16,18],t);return c.map(x=>x*(.9+n*.2))},lit:.7,tint:[[120,34,30],.2]},
 nether:{at:(u,v)=>{const n=hash(Math.floor(u/3),Math.floor(v/3),7)*.6+hash(Math.floor(u/9),Math.floor(v/9),8)*.4;if(v<0){const k=.7+n*.6;return[48*k,20*k,22*k]}return[34+n*8,10+n*3,14+n*3]},lit:.45},
 lava:{at:(u,v)=>{if(v<0){const k=.8+hash(Math.floor(u/4),Math.floor(v/4),4)*.4;return[62*k,26*k,24*k]}
   const n=(hash(Math.floor(u/9),Math.floor(v/4),1)+hash(Math.floor(u/4),Math.floor(v/3),2))/2;return n>.68?[255,206,74]:n>.44?[240,128,24]:n>.26?[206,82,14]:[150,44,10]},lit:.55},
};
/** Draws {m, x, anim, t, pose} entries standing on one ground line. */
function draw(o,W,H,items,{yaw=180,pitch=6,scale=5,base=H-40,env='day'}={}){
 const E=BG[env],q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(E.at((x/q-W/2)/scale,(base-y/q)/scale),(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox=0,anim,t,pose}of items){m.pose=anim?m.sample(anim,t):pose??null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q+w/2,gy-r[1]*scale*q,r[2],v[1]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*E.lit;
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k]||e0*a[3]+e1*b[3]+e2*c[3]<-.01)continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;if(m.tex[u+3]<128)continue;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++){let v=m.tex[u+i]*(li*(1-G)+G*1.05);if(E.tint)v+=(E.tint[0][i]-v)*E.tint[1]*(1-G);im[k*3+i]=v}}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 Z:7,1,2,4,7 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 -:0,0,7,0,0 ,:0,0,0,2,4 _:0,0,0,0,7'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
function text(o,W,s,x,y,size=2,col=[240,236,226]){for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}

const M=build();
/** A player, 1.8 blocks (28.8 units) tall. */
const P=(()=>{const m=new Model('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f.map(v=>v*.9),s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);
 // the model's own colours, packed plainly: every cube is box UV here
 return m.pack()})();
/** A panel. at: unit offset that lands in the middle of the picture. */
const panel=(W,H,label,items,o={})=>{const b=new Uint8ClampedArray(W*H*4);draw(b,W,H,items,o);if(label)text(b,W,label,12,10,3);return{w:W,h:H,b}};
function grid(file,cols,cells){const{w,h}=cells[0],rows=Math.ceil(cells.length/cols),o=new Uint8ClampedArray(w*cols*h*rows*4);for(let i=3;i<o.length;i+=4)o[i]=255;
 cells.forEach(({b},i)=>{for(let y=0;y<h;y++)o.set(b.subarray(y*w*4,(y+1)*w*4),((Math.floor(i/cols)*h+y)*w*cols+(i%cols)*w)*4)});fs.writeFileSync(file,png(w*cols,h*rows,o))}
const R=Math.PI/180,across=(yaw,p)=>Math.cos(yaw*R)*p[0]+Math.sin(yaw*R)*p[2];
/** Her and a player beside her, whole. */
const pair=(W,H,label,o,extra={},px=62)=>{const yaw=o.yaw??180,c=across(yaw,[0,0,o.cz??0]);return panel(W,H,label,[{m:M,x:-c+10,...extra},{m:P,x:-px}],o)};
/** A close view of one place, given in model units. */
const view=(W,H,label,target,o,extra={},m=M)=>{const{yaw=180,scale=12}=o;return panel(W,H,label,[{m,x:-across(yaw,target),...extra}],{pitch:0,...o,yaw,scale,base:H/2+target[1]*scale})};

const dir=process.argv[2]+'/morwenna_',old=process.env.BEFORE,only=process.argv.slice(3),want=n=>!only.length||only.includes(n);
const full={scale:5,base:700};
if(want('sides'))grid(dir+'sides.png',2,[[180,'FRONT',0],[215,'THREE QUARTER',0],[270,'LEFT SIDE',17],[90,'RIGHT SIDE',17],[0,'BACK',0],[145,'THREE QUARTER, OTHER SIDE',0]].map(([yaw,label,cz])=>pair(940,750,label+' - BY DAY',{...full,yaw,pitch:8,cz},{anim:'idle',t:0},78)));
if(want('night'))grid(dir+'night.png',3,[[180,'FRONT'],[215,'THREE QUARTER'],[0,'BACK']].map(([yaw,label])=>pair(760,750,label+' - AT NIGHT',{...full,yaw,pitch:8,env:'night'},{anim:'idle',t:0},60)));
if(want('backgrounds'))grid(dir+'backgrounds.png',3,[['stone','DARK STONE'],['fog','RED FOG'],['lava','LAVA']].flatMap(([env,label])=>[pair(760,750,label,{...full,yaw:200,pitch:6,env},{anim:'idle',t:0},60)]));
if(want('far'))grid(dir+'far.png',5,['day','night','stone','fog','lava'].map(env=>pair(360,330,env,{scale:2,base:300,yaw:200,pitch:6,env},{anim:'idle',t:0},60)));
if(want('face'))grid(dir+'face.png',3,[view(640,720,'FRONT',[1,89,0],{scale:21},{anim:'idle',t:0}),view(640,720,'THREE QUARTER',[1,89,0],{yaw:215,scale:21},{anim:'idle',t:0}),view(640,720,'RED FOG',[1,89,0],{yaw:160,scale:21,env:'fog'},{anim:'idle',t:0})]);
if(want('close'))grid(dir+'close.png',2,[view(900,760,'FRONT',[0,72,0],{scale:11}),view(900,760,'THREE QUARTER',[0,72,0],{yaw:215,pitch:6,scale:11}),view(900,760,'HEM, HANDS AND FAITHFUL',[-12,13,-20],{yaw:200,pitch:14,scale:11}),view(900,760,'TRAIN',[0,16,40],{yaw:305,pitch:22,scale:9.5})]);
// parts that go out, move away or appear on their own
if(want('parts')){const off=Object.fromEntries([...Array(6)].map((_,i)=>['flame_'+i,{s:0}]));
 const half=Object.fromEntries([...Array(6)].filter((_,i)=>i%2).map((_,i)=>['flame_'+(i*2+1),{s:0}]));
 const c=(label,pose,env='stone')=>pair(720,750,label,{...full,yaw:190,pitch:6,env},{pose},58);
 grid(dir+'parts.png',3,[c('ALL LIT',null),c('THREE LANTERNS OUT',half),c('LANTERNS AND SUN OUT',{...off,sun_corona:{s:0}}),
  c('SUN HAS LEFT HER',{eclipse:{p:[-44,-42,-34],s:.85}}),c('SUN GROWN',{eclipse:{s:1.4,p:[0,-2,4]}}),c('VEILED',{neck:{r:[-6,0,0]},veil:{p:[0,0,-11.8]}})]);}
if(want('loose')){const{hand,pool}=parts(M);
 const cell=(label,m,anim,t,env='stone')=>view(500,500,label,[0,12,0],{yaw:200,pitch:20,scale:11,env},anim?{anim,t}:{},m);
 hand.anims=M.partAnims.morwenna_hand;pool.anims=M.partAnims.morwenna_pool;
 grid(dir+'loose.png',4,[cell('HAND RISES 1',hand,'rise',.15),cell('HAND RISES 2',hand,'rise',.7),cell('HAND GRASPS',hand,'idle',1.3),cell('HAND SINKS',hand,'sink',.55),
  view(500,500,'POOL ALONE',[0,0,17],{yaw:180,pitch:89,scale:3.6,env:'stone'},{anim:'idle',t:1},pool),view(500,500,'POOL, GAME CAMERA',[0,6,17],{yaw:200,pitch:30,scale:3.6,env:'stone'},{anim:'idle',t:3},pool),
  view(500,500,'SUN ALONE',[1,108,24],{scale:9,env:'stone'},{},onlyBones(['eclipse','sun_corona'])),view(500,500,'SUN OUT',[1,108,24],{scale:9,env:'stone'},{pose:{sun_corona:{s:0}}},onlyBones(['eclipse','sun_corona']))]);}
function onlyBones(names,m=M){return Object.assign(Object.create(Object.getPrototypeOf(m)),m,{bones:m.bones.map(b=>names.includes(b.name)?b:{...b,cubes:[]})})}
const strip=(name,label,n,yaw,env='day')=>{const L=M.anims[name].length;return[...Array(n)].map((_,i)=>{const t=i*L/n;return pair(560,590,`${label} ${t.toFixed(1)} S`,{scale:3.9,base:550,yaw,pitch:9,env,cz:yaw==270?17:0},{anim:name,t},70)})};
// before and after: BEFORE=<the scripts folder of the earlier state>
if(want('fixes')&&old){const B=(await import(old+'/morwenna.mjs')).build();
 const two=(label,W,H,fn)=>[fn(B,label+' - BEFORE'),fn(M,label+' - AFTER')];
 const kneel=(yaw)=>(m,label)=>view(700,640,label,[-42,11,-13],{yaw,pitch:10,scale:26},{},onlyBones(m===M?['faithful_0','faithful_0_top','faithful_0_head']:['faithful_0'],m));
 grid(dir+'fixes_kneeling.png',2,[...two('FROM THE FRONT',0,0,kneel(287)),...two('THREE QUARTER',0,0,kneel(245)),...two('SIDE',0,0,kneel(197))]);
 const whole=(env,yaw)=>(m,label)=>panel(700,720,label,[{m,x:8,anim:'idle',t:0},{m:P,x:-58}],{scale:4.8,base:680,yaw,pitch:7,env});
 grid(dir+'fixes_dark.png',2,[...two('DARK STONE',0,0,whole('stone',195)),...two('AT NIGHT',0,0,whole('night',195)),...two('BY DAY',0,0,whole('day',195))]);
 const glide=(t,yaw)=>(m,label)=>panel(640,680,label,[{m,x:0,anim:'walk',t}],{scale:4.4,base:640,yaw,pitch:6});
 grid(dir+'fixes_glide.png',4,[...two('1.5 S',0,0,glide(1.5,180)),...two('4.5 S',0,0,glide(4.5,180))]);}
if(want('idle'))grid(dir+'idle.png',4,strip('idle','IDLE',8,200));
if(want('walk'))grid(dir+'walk.png',4,[...strip('walk','GLIDING',8,215),...strip('walk','FROM THE SIDE',8,270),...strip('walk','FROM THE FRONT',8,180)]);
// what happens once, and the weak state: eight moments of each
const moments=(name,label,times,env='day',yaw=205,extra={})=>times.map(t=>pair(620,640,`${label} ${t.toFixed(2)} S`,{scale:4,base:600,yaw,pitch:9,env},{anim:name,t},72));
if(want('spawn'))grid(dir+'spawn.png',4,moments('spawn','ARRIVAL',[0,.45,.95,1.3,1.6,1.9,2.15,2.5]));
if(want('hurt'))grid(dir+'hurt.png',4,moments('hurt','HURT',[0,.1,.2,.34]));
if(want('weak'))grid(dir+'weak.png',4,[...moments('weak','WEAK',[0,1,2,3],'day',180),...moments('weak','WEAK',[0,1,2,3],'day',235),...moments('weak','WEAK ON STONE',[0,1,2,3],'stone',180)]);
if(want('weak'))grid(dir+'weak_moves.png',4,[...moments('weak_start','GOING DOWN',[0,.35,.65,1],'day',205),...moments('weak_end','GETTING UP',[0,.5,.9,1.2],'day',205)]);
// what a player standing 3 blocks before her sees of her while she kneels, and beside her for height
if(want('weak'))grid(dir+'weak_reach.png',2,[pair(900,640,'FRONT, A PLAYER IN REACH',{scale:8,base:600,yaw:180,pitch:4,env:'day'},{anim:'weak',t:0},38),
 pair(900,640,'SIDE, A PLAYER IN REACH',{scale:8,base:600,yaw:270,pitch:4,env:'day'},{anim:'weak',t:0},42),
 pair(900,640,'THREE QUARTER',{scale:8,base:600,yaw:220,pitch:12,env:'day'},{anim:'weak',t:0},48),pair(900,640,'OTHER SIDE',{scale:8,base:600,yaw:90,pitch:4,env:'day'},{anim:'weak',t:0},46)]);
if(want('phase'))grid(dir+'phase.png',4,moments('phase','CHANGE OF PHASE',[0,.5,.9,1.15,1.35,1.6,1.9,2.4],'fog'));
if(want('death'))grid(dir+'death.png',4,moments('death','DEATH',[0,.4,.8,1.2,1.6,2,2.35,2.55,2.7,2.85,2.95,3]));
// her skin at three brightnesses
if(want('skin')){const levels=[[.42,'DIMMER 0.42'],[.55,'CHOSEN 0.55'],[.7,'BRIGHTER 0.70']],models=levels.map(([k])=>build(k)),envs=[['stone','DARK STONE'],['fog','RED FOG'],['lava','LAVA']];
 grid(dir+'skin.png',3,envs.flatMap(([env,en])=>models.map((m,i)=>view(600,560,`${levels[i][1]} - ${en}`,[1,86,0],{yaw:190,scale:13,env},{anim:'idle',t:0},m))));
 grid(dir+'skin_far.png',3,envs.flatMap(([env,en])=>models.map((m,i)=>panel(600,520,`${levels[i][1]} - ${en}`,[{m,x:0,anim:'idle',t:0}],{scale:3.8,base:500,yaw:190,pitch:6,env}))));}
// from 10 blocks: rest and the height of the blow
if(want('hurt'))grid(dir+'hurt_far.png',4,[['idle',0,'AT REST'],['hurt',.1,'HURT 0.10 S'],['hurt',.2,'HURT 0.20 S'],['hurt',.34,'HURT 0.34 S']].map(([a,t,l])=>pair(480,540,l,{scale:3.4,base:510,yaw:190,pitch:6,env:'stone'},{anim:a,t},60)));
if(want('hurt'))grid(dir+'hurt_kneeling.png',4,moments('weak_hurt','HURT KNEELING',[0,.1,.2,.34],'stone',190));
// the teleport: down here, up there
if(want('teleport')){grid(dir+'teleport.png',4,[...moments('sink','SINK',[0,.2,.35,.45,.55,.65,.72,.8]),...moments('rise','RISE',[0,.15,.3,.45,.6,.7,.85,1])]);
 const two=(env,label)=>[pair(700,640,`SINK 0.40 S - ${label}`,{scale:4,base:600,yaw:205,pitch:9,env},{anim:'sink',t:.4},72),pair(700,640,`DEATH 1.20 S - ${label}`,{scale:4,base:600,yaw:205,pitch:9,env},{anim:'death',t:1.2},72)];
 grid(dir+'sink_death.png',2,[...two('day','BY DAY'),...two('stone','DARK STONE')]);}
// the dance, and two plain shapes where the game will raise its pillars
if(want('dance')){const eight=[0,.2,.4,.6,.8,1,1.2,1.4],at=(t,label,yaw,extra=[],env='day')=>panel(620,640,label,[{m:M,x:across(yaw,[0,0,0])+(yaw==270?-12:8),anim:'dance',t},{m:P,x:-72},...extra],{scale:4,base:600,yaw,pitch:9,env});
 grid(dir+'dance.png',4,eight.map(t=>at(t,`DANCE ${t.toFixed(1)} S`,180)));
 grid(dir+'dance_side.png',4,eight.map(t=>at(t,`FROM THE SIDE ${t.toFixed(1)} S`,270)));
 const flame=(()=>{const m=new Model('pillar',64,64,1),o=stone([255,128,32],[226,70,20]),i=stone([255,214,96],[255,170,48]);m.bone('root',null,[0,0,0]);
  m.cube('root',[-5,0,-5],[10,34,10],o);m.cube('root',[-3,34,-3],[6,14,6],o);m.cube('root',[-2,2,-6],[4,26,1],i);m.pack();for(let k=3;k<m.glow.length;k+=4)m.glow[k]=255;return m})();
 // a pillar breaks out at the highest point of its hand and dies down again
 const pillar=(t,start,x)=>{const age=(t-start+1.6)%1.6,h=age<.15?age/.15:age<.7?1:Math.max(0,1-(age-.7)/.35);if(!h)return[];
  const f=Object.assign(Object.create(Object.getPrototypeOf(flame)),flame,{anims:{up:{length:2,loop:'loop',keys:{root:{s:[[0,h]]}}}}});return[{m:f,x,anim:'up',t:0}]};
 grid(dir+'dance_pillars.png',4,[.4,.5,.7,1,1.2,1.3,1.5,.2].map(t=>at(t,`PILLARS ${t.toFixed(1)} S`,180,[...pillar(t,.4,62),...pillar(t,1.2,-46)],'stone')));
 grid(dir+'dance_joins.png',4,[...moments('dance_start','INTO THE DANCE',[0,.35,.6,1],'day',190),...moments('dance_end','OUT OF IT',[0,.42,.8,1.2],'day',190)]);}
// the three nuns, and Morwenna raising one
if(want('nuns')||want('revive')||want('fallen')){const N=buildNun(),of=v=>onlyBones(N.bones.map(b=>b.name).filter(n=>!VARIANTS.some(o=>o!=v&&n.startsWith(o+'_'))),N),nun=Object.fromEntries(VARIANTS.map(v=>[v,of(v)]));
 const NAMES={ember:'EMBER',chain:'CHAIN',veil:'VEIL'};
 if(want('nuns')){const row=(W,H,label,o,anim='idle',t=0)=>panel(W,H,label,[{m:P,x:-38},...VARIANTS.map((v,i)=>({m:nun[v],x:-14+i*24,anim,t}))],o);
  grid(dir+'nuns.png',2,[row(960,520,'EMBER, CHAIN, VEIL',{scale:10,base:470,yaw:180,pitch:6,env:'nether'}),row(960,520,'THREE QUARTER',{scale:10,base:470,yaw:215,pitch:8,env:'nether'}),
   row(960,520,'BY DAY',{scale:10,base:470,yaw:180,pitch:6,env:'day'}),row(960,520,'FROM THE SIDE',{scale:10,base:470,yaw:270,pitch:6,env:'day'})]);
  grid(dir+'nuns_far.png',3,[['nether','15 BLOCKS'],['night','15 BLOCKS, NIGHT'],['stone','15 BLOCKS, STONE']].map(([env,l])=>row(360,200,l,{scale:2.2,base:170,yaw:190,pitch:6,env})));
  const each=(anim,label,times,env='nether')=>VARIANTS.flatMap(v=>times.map(t=>panel(420,380,`${NAMES[v]} ${label} ${t.toFixed(2)}`,[{m:nun[v],x:0,anim,t}],{scale:9,base:340,yaw:215,pitch:10,env})));
  grid(dir+'nuns_cast.png',5,each('cast','CAST',[0,.25,.45,.6,1]));
  grid(dir+'nuns_death.png',5,each('death','DEATH',[0,.25,.45,.65,.9]));
  grid(dir+'nuns_revive.png',5,each('revive','REVIVE',[0,.45,.8,1.1,1.5]));
  grid(dir+'nuns_moves.png',4,[...each('walk','WALK',[0,.5]),...each('cast_hold','HOLD',[0]),...each('hurt','HURT',[.08])]);}
 // the three fallen, beside one who still kneels
 if(want('fallen')){const row=(W,H,label,o)=>panel(W,H,label,[{m:P,x:-50},{m:nun.ember,x:-27,anim:'idle',t:0},...VARIANTS.map((v,i)=>({m:nun[v],x:-3+i*23,anim:'death',t:.9}))],o);
  grid(dir+'nuns_fallen.png',1,[row(1100,320,'LIVING, THEN FALLEN: EMBER, CHAIN, VEIL',{scale:10,base:270,yaw:195,pitch:18,env:'nether'}),row(1100,320,'15 BLOCKS',{scale:2.4,base:220,yaw:190,pitch:12,env:'nether'}),row(1100,320,'15 BLOCKS, NIGHT',{scale:2.4,base:220,yaw:190,pitch:12,env:'night'})]);}
 if(want('revive')){
  // model space: she faces -z. The fallen cloak lies before her, the other two beside it.
  const put=(m,anim,t,x,z,turn=0)=>({m,x:0,pose:{...m.sample(anim,t),root:{...m.sample(anim,t).root,p:[x,0,z],r:[0,turn,0]}}});
  const scene=(label,a,t,na,nt,o={})=>panel(760,660,label,[{m:M,x:0,anim:a,t},put(nun.chain,na,nt,2,-70),put(nun.ember,'idle',0,-50,-44,-30),put(nun.veil,'cast_hold',0,50,-42,34),{m:P,x:-74}],{scale:4.3,base:500,yaw:207,pitch:17,env:'nether',...o});
  grid(dir+'revive.png',4,[scene('CLOAK AT HER FEET','idle',0,'death',.9),scene('STOOPS 0.30','revive_start',.3,'death',.9),scene('STOOPED 0.60','revive_start',.6,'death',.9),scene('DRAWS 0.60','revive',.6,'death',.9),
   scene('DRAWS 1.20','revive',1.2,'death',.9),scene('HEAVE 0.30','revive_end',.3,'revive',.45),scene('HEAVE 0.45','revive_end',.45,'revive',1.1),scene('RISEN','idle',0,'idle',0)]);
  grid(dir+'revive_side.png',4,[['idle',0],['revive_start',.6],['revive',1.2],['revive_end',.3]].map(([a,t])=>panel(620,640,`${a.toUpperCase()} ${t.toFixed(2)}`,[{m:M,x:0,anim:a,t}],{scale:4,base:600,yaw:270,pitch:6,env:'day'})));}}
