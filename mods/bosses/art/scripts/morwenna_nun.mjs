// Morwenna's three nuns (#190): her faithful as enemies of their own. One rig for all three; what tells them apart sits
// on bones that start with ember_, chain_ or veil_, and the game shows one of the three sets. They differ by where
// their light is and how they hold their arms, so that they can be told apart from far off.
// node morwenna_nun.mjs writes the game files and ../morwenna_nun.bbmodel.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{Model,sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';
import{hb,bar}from'./morwenna_lib.mjs';
import{wool,hem,smooth,corpse,geo}from'./morwenna.mjs';
import{loop,moves,W,O}from'./morwenna_anims.mjs';
export const VARIANTS=['ember','chain','veil'];
const K=1.1,R=Math.PI/180;
/** A light: two colours, the pale one on top. Every pixel glows fully. */
const light=(hi,lo)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>[...mix(hi,lo,Math.min(1,y/Math.max(1,h-1)*.8+g[y*w+x]*.35)),1]};
const coal=light([255,226,130],[232,82,24]),cold=light([236,248,255],[120,168,230]),thread=light([250,240,255],[182,150,236]);
const iron=(f,w,h,r)=>(x,y)=>[...((y+x)%3==0?[70,62,74]:[18,14,20]),0];
/** What is left of her light on a fallen cloak: dim and still. A glowing pixel shows its own colour, so dim is weak. */
const dim=(a,b,share=1)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const n=g[y*w+x];return n<share?[...mix(a,b,n/share),1]:[20,15,22,0]}};
/** The edge of a fallen cloak, a little lighter than its folds, so that it can be found on dark ground. */
const edge=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>[...sh([48,38,52],.8+g[y*w+x]*.4),1]};
/** The long veil: ash-pale gauze with darker folds, its lower edge torn. */
const veil=(f,w,h,r)=>{const torn=[...Array(w)].map(()=>Math.floor(r()*3));return(x,y)=>{const k=[1,.82,.66,.9][x%4];return[...sh([128,116,134],k*(f=='down'?.6:1)),0,y>=h-torn[x]?0:1]}};

export function build(){
 const m=new Model('morwenna_nun',256,256,190),at=(x,y,z)=>[x*K,y*K,z*K];
 const c=(b,p,size,mat,rot,hd=1.5)=>hb(m,b,at(...p),size.map(v=>v*K),mat,{rot,hd});
 const limb=(b,a,z,w,mat,d=w)=>bar(m,b,at(...a),at(...z),w*K,mat,{hd:1.5,d:d*K});
 const fall=(b,th,ra,ya,rb,yb,w,mat,cz=0)=>{const s=Math.sin(th*R),co=Math.cos(th*R),r=(ra+rb)/2,len=Math.hypot(rb-ra,ya-yb);
  c(b,[s*r,(ya+yb)/2,cz-co*r*.9],[w,len+.4,.8],mat,[Math.atan2(rb-ra,ya-yb)/R,-th,0])};
 m.bone('root',null,[0,0,0]).bone('hem','root',[0,0,0]).bone('train','root',at(0,1,6));
 // knees, lap and the cloak that spreads from the hips
 c('hem',[0,2.2,.6],[7,4,6],wool);c('hem',[0,5,1],[5.6,3,4.4],wool);
 for(const s of[-1,1])c('hem',[s*2.2,1.6,-3.6],[3,2.8,4.2],wool,[0,s*9,0]);
 for(let t=40;t<=320;t+=28)fall('hem',t,2.9,7.2,6.4+(t%3)*.5,.3,3.7,hem,.8);
 for(const t of[-17,17])fall('hem',t,2.6,6.4,6,1.8,2.6,wool,.6);
 c('train',[0,.8,8],[6,1,4.4],wool,[0,8,0]);c('train',[.6,.5,11],[4,.8,3.6],wool,[0,-12,0]);
 m.bone('top','root',at(0,6.5,1),[-14,0,0]).bone('head','top',at(0,13.4,-.2),[-6,0,0]).bone('face','head',at(0,16,-1));
 c('top',[0,9.4,.6],[5.4,6.4,3.8],wool);c('top',[0,11,1.4],[6.2,4,3.2],wool);
 for(let t=75;t<=285;t+=30)fall('top',t,3.1,13.2,4.3+(t%4)*.25,5.2+(t%7)*.3,3,wool,.6);
 c('top',[0,12.6,.4],[8,1.8,4.2],wool);c('top',[0,13.8,.6],[5.8,1.2,3.6],wool);
 c('face',[0,14,-.4],[2.2,2,2.2],smooth);c('face',[0,16.9,-1],[3.6,3,3.6],smooth);c('face',[0,16.6,-1.25],[2.6,4.8,3.4],smooth);c('face',[0,14.4,-1.1],[1.6,1,2.6],smooth);
 c('head',[0,19.8,0],[5.2,1.2,4.2],wool);c('head',[0,20.2,.3],[3.6,.8,3.4],wool);c('head',[0,19.6,-2.4],[4.8,.9,1],hem,[14,0,0]);
 for(const s of[-1,1]){c('head',[s*2.6,16.8,.1],[.9,5.2,3.8],wool,[0,0,s*4]);c('head',[s*2.35,18.4,-2],[1,2.4,1.2],hem,[0,0,s*24]);c('head',[s*2.7,13.9,0],[1.4,2.6,3.4],wool,[0,0,s*22])}
 c('head',[0,16.4,1.7],[5,6,1.4],wool);c('head',[0,15.2,2.6],[3.4,4,1],wool,[-12,0,0]);
 // ---- the three pairs of arms. Each set has its bone at the shoulders, its light and the point spells leave from.
 const arms=v=>m.bone(v+'_arms','top',at(0,12.4,.2));
 const pair=(v,elbow,hand,tip)=>{for(const s of[-1,1]){const a=[s*3.9,12.4,.2],b=[s*elbow[0],elbow[1],elbow[2]],h=[s*hand[0],hand[1],hand[2]];
   limb(v+'_arms',a,b,2.1,wool);limb(v+'_arms',b,h,1.8,hem);limb(v+'_arms',h,[s*tip[0],tip[1],tip[2]],1.1,corpse(.1),1.4)}};
 const lit=(v,pivot)=>{m.bone(v+'_light',v+'_arms',at(...pivot)).bone(v+'_muzzle',v+'_light',at(...pivot))};
 // Ember: elbows in, the hands a bowl low before her, a coal in it
 arms('ember');pair('ember',[4.2,8.4,-2.4],[1.9,8,-5.8],[.9,9.6,-7]);
 c('ember_arms',[0,7.6,-6.6],[3.4,1,2.6],corpse(.1));
 lit('ember',[0,10,-6.6]);c('ember_light',[0,9.7,-6.6],[2.8,2.4,2.6],coal,[0,45,0]);c('ember_light',[.2,11.5,-6.6],[1.4,1.8,1.4],coal,[0,20,8]);
 // Chain: elbows out, both fists clasped high before her brow, wound in black chain whose loop hangs to her lap
 arms('chain');pair('chain',[6.6,13.4,-2.8],[1.4,18.6,-5.6],[.4,21,-5.8]);
 for(const[y,w]of[[18.8,4.6],[20,4]])c('chain_arms',[0,y,-5.7],[w,.8,2.8],iron,[0,0,y>19?-9:11]);
 m.bone('chain_hang','chain_arms',at(0,18.4,-6));
 for(const s of[-1,1]){limb('chain_hang',[s*1.8,18.4,-6],[s*3.2,12,-7],.8,iron);limb('chain_hang',[s*3.2,12,-7],[0,8,-7.2],.8,iron)}
 lit('chain',[0,23.6,-5.8]);c('chain_light',[0,23.4,-5.8],[2.6,2.6,2.6],cold,[0,45,45]);
 // Veil: arms held wide, a thread of light stretched from hand to hand, and a long veil over her face
 arms('veil');pair('veil',[7,9.6,-1.6],[8.2,12.6,-4.6],[9,14.4,-5.2]);
  lit('veil',[0,13.8,-5.2]);const hang=x=>[x,14.3-2.8*(1-(x/9)**2),-5.2];for(let x=-9;x<9;x+=3)limb('veil_light',hang(x),hang(x+3),.45,thread);
 for(const s of[-1,1])c('veil_light',[s*9,14.4,-5.2],[1.1,1.1,1.1],thread,[0,45,45]);
 m.bone('veil_cloth','head',at(0,20.4,-1.6));
 c('veil_cloth',[0,17,-3.5],[5.8,7,.4],veil,[7,0,0]);c('veil_cloth',[0,11,-4.2],[5,5.6,.4],veil,[4,0,0]);c('veil_cloth',[0,20.6,-1.4],[5.8,.6,4.4],veil);
 for(const s of[-1,1])c('veil_cloth',[s*3,15.6,-2.2],[.5,9.6,2.6],veil,[0,0,s*4]);
 remains(m,c,limb);
 for(const b of m.bones)for(const q of b.cubes)q.name=b.name;
 animate(m);m.pack();return m}

// ---- what lies on the cloak when she has fallen (it has no size while she lives): a lighter hem, and something of hers.
function remains(m,c,limb){
 for(const n of['cloak_edge','ember_relic','chain_relic','veil_relic'])m.bone(n,'root',[0,0,0]);
 const ring=[...Array(12)].map((_,i)=>{const t=i/12*Math.PI*2;return[Math.sin(t)*(8.2+(i%3)*.4),.7+(i%2)*.3,1-Math.cos(t)*(i<3||i>9?6.6:8.2)]});
 ring.forEach((p,i)=>limb('cloak_edge',p,ring[(i+1)%12],.3,edge));
 // Ember: the coal, burnt down, and what broke off it
 const coalDim=dim([168,70,22],[70,20,10]);
 c('ember_relic',[.3,4.6,-1.6],[2.8,1.6,2.6],coalDim,[0,30,0]);c('ember_relic',[-.4,5.4,-1.2],[1.4,1,1.4],coalDim,[0,-10,12]);
 for(const[x,y,z]of[[2.8,4.2,-3],[-2.6,4.2,.2],[1.6,4.3,1.2]])c('ember_relic',[x,y,z],[.8,.7,.8],coalDim,[0,45,0]);
 // Chain: the prayer chain flung across it, a pale gleam on its links
 const gleam=dim([150,176,206],[82,104,140],.4);
 const run=[[-7.4,2.2,-4],[-3.6,4.4,-2.2],[0,4.9,-1],[3.4,4.5,1.4],[7.2,2.4,3]];
 run.slice(1).forEach((p,i)=>limb('chain_relic',run[i],p,1,gleam));
 for(const[a,z]of[[[0,4.9,-1],[2.6,4.3,-3.8]],[[2.6,4.3,-3.8],[-.4,3.9,-5.4]],[[-.4,3.9,-5.4],[-1.8,4.6,-2]]])limb('chain_relic',a,z,.8,gleam);
 c('chain_relic',[-1.8,4.8,-2],[1.4,1.4,1.4],gleam,[0,45,45]);
 // Veil: the long veil spread over it, and the thread, torn in two
 c('veil_relic',[0,4.5,0],[8.4,.5,9],veil,[0,12,0]);c('veil_relic',[1.4,3.6,-5.4],[5.6,.5,4],veil,[-22,-8,0]);
 const torn=dim([158,136,196],[104,86,146]);
 for(const run of[[[-8,3,-1],[-5,4.9,-2.6],[-2.2,5.1,-2]],[[1.4,5.1,.8],[4,4.9,.2],[5.4,4.4,2.6],[8,2.6,3]]])run.slice(1).forEach((p,i)=>limb('veil_relic',run[i],p,.45,torn));}

// ---- animations. Every set of arms is moved, shown or not.
const each=f=>Object.fromEntries(VARIANTS.flatMap(f)),all=v=>[v,v,v];
/** She prays on her knees: slow breath, the head rising a little, the chain swinging. */
function idle(){const L=4,v=(x,y,z,ph=0)=>t=>{const k=W(t,L,ph)-Math.sin(ph);return[x*k,y*k,z*k]};
 return loop(L,{top:{r:v(1.6,0,0)},head:{r:v(2.4,1.5,0,-.9)},...each(n=>[[n+'_arms',{r:v(2,0,0,-.5)}]]),chain_hang:{r:v(5,0,3,.8)},veil_cloth:{r:v(2,0,0,.6)}},24)}
/** She drags herself along on her knees, slow: a sway from side to side, the cloth hanging back. */
function walk(){const L=2,w=(t,ph=0,f=1)=>W(t,L,ph,f),r=(x,y,z,ax=0,ay=0,az=0,ph=0,f=1)=>({r:t=>[x+ax*w(t,ph,f),y+ay*w(t,ph,f),z+az*w(t,ph,f)]});
 return loop(L,{root:{p:t=>[.5*w(t),.35*Math.abs(w(t)),0]},top:r(-7,0,0,.5,3,3.5),head:r(5,0,0,0,-2,-2.5,-.8),hem:r(0,0,0,0,4,1.5,-.4),train:r(-2,0,0,0,9,0,-1.2),
  ...each(n=>[[n+'_arms',r(-3,0,0,2,0,1.5,-.6,2)]]),chain_hang:r(-12,0,0,4,0,6,-1.4,2),veil_cloth:r(-6,0,0,2,0,3,-1.2)},24)}
/** 1.2 s: she draws in, then lifts what she holds. Highest at 0.6 s: the spell leaves her there. */
function cast(){const L=1.2,k=(dip,high,y=0)=>[[0,O],[.25,dip],[.6,high],[.75,high],[L,O]],
  up=(high,y)=>({r:k([-10,0,0],[high,0,0]),p:[[0,O],[.25,[0,-.8,0]],[.6,[0,y,0]],[.75,[0,y,0]],[L,O]]}),
  grow=v=>({s:[[0,all(1)],[.25,all(.85)],[.6,all(v)],[.8,all(v*.9)],[L,all(1)]]});
 return moves(L,'once',{top:{r:k([-10,0,0],[13,0,0])},head:{r:k([-8,0,0],[17,0,0])},ember_arms:up(52,4),chain_arms:up(20,5),veil_arms:up(34,3.5),
  ember_light:grow(1.6),chain_light:grow(1.7),veil_light:grow(1.25),chain_hang:{r:k([8,0,0],[-24,0,0])},veil_cloth:{r:k([3,0,0],[-9,0,0])}})}
/** The Veil holds her thread: arms raised and forward, a slow sway. The light does not change. */
function castHold(){const L=2,w=(t,ph=0)=>W(t,L,ph);
 return loop(L,{top:{r:t=>[7+.8*w(t),0,1.4*w(t,-1)]},head:{r:t=>[6,0,2*w(t,-1.8)]},...each(n=>[[n+'_arms',{r:t=>[{ember:40,chain:14,veil:24}[n]+1.5*w(t,-.6),0,0],p:t=>[0,2.5+.4*w(t),0]}]]),
  chain_hang:{r:t=>[-18+4*w(t,-1),0,3*w(t)]},veil_cloth:{r:t=>[-5+2*w(t,-1.2),0,0]}},24)}
/** 0.4 s: thrown back. No light is touched. */
function hurt(){const L=.4,k=v=>({r:[[0,O],[.08,v],[.16,v.map(x=>x*.6)],[.28,v.map(x=>-x*.2)],[L,O]]});
 return moves(L,'once',{top:k([13,8,5]),head:k([9,18,11]),...each(n=>[[n+'_arms',k([-16,0,7])]]),chain_hang:k([20,0,10]),veil_cloth:k([14,0,8]),train:k([0,6,0])})}
/** The pose of an empty cloak on the ground, and how it got there: death, and revive the other way round. */
const DOWN={top:{p:[0,-5.4,0],r:[6,0,0],s:[1.16,.2,1.3]},head:{p:[0,-1,0],r:[-16,0,6],s:[1.05,.7,1.05]},hem:{s:[1.08,.42,1.08]},face:{s:all(0)},
 ...each(n=>[[n+'_arms',{s:all(0)}],[n+'_light',{s:all(0)}]]),chain_hang:{s:all(0)},veil_cloth:{p:[0,-1,0],r:[-14,0,0],s:[1,.5,1]},
 cloak_edge:{s:all(1)},...each(n=>[[n+'_relic',{s:all(1)}]])};
/** The bones of the fallen cloak have no size while she lives. */
const REMAINS=['cloak_edge',...VARIANTS.map(v=>v+'_relic')];
const rest=(c,b)=>c=='s'?all(REMAINS.includes(b)?0:1):O;
/** bones from the rest pose to DOWN: when(bone) gives the time span, via a pose on the way. */
function between(L,when,back,via={}){return Object.fromEntries(Object.entries(DOWN).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,v])=>{const[a,z]=when(b),V=via[b]?.[c],
 ks=back?[[0,v],[a,v],...(V?[[(a+z)/2,V]]:[]),[z,rest(c,b)],[L,rest(c,b)]]:[[0,rest(c,b)],[a,rest(c,b)],...(V?[[(a+z)/2,V]]:[]),[z,v],[L,v]];return[c,ks]}))]))}
/** 0.9 s: the light goes out, and she sinks together until only the cloak is left. */
const death=()=>{const b=between(.9,n=>REMAINS.includes(n)?[.6,.9]:/_light$/.test(n)?[.05,.45]:n=='face'?[.45,.7]:/_(arms|hang)$/.test(n)?[.35,.75]:n=='hem'?[.4,.85]:[.2,.85],false,
 {top:{r:[-28,0,0],s:[1,.85,1],p:[0,-1,0]},head:{r:[-22,0,8]}});return moves(.9,'hold',b)};
/** 1.5 s: the cloak fills from below, the hood rises, a face is in it, then arms, then her light. */
const revive=()=>{const L=1.5,b=between(L,n=>REMAINS.includes(n)?[.1,.5]:n=='hem'?[0,.45]:n=='top'?[.2,.95]:n=='head'?[.35,1.05]:n=='veil_cloth'?[.45,1.1]:n=='face'?[.85,1.05]:/_light$/.test(n)?[1.15,1.45]:[.8,1.2],true,
 {top:{s:[1.05,.6,1.1],r:[-30,0,0],p:[0,-3,0]},head:{r:[-30,0,0]}});return moves(L,'once',b)};
function animate(m){m.anims={idle:idle(),walk:walk(),cast:cast(),cast_hold:castHold(),hurt:hurt(),death:death(),revive:revive()};
 for(const[n,A]of Object.entries(m.anims))if(n!='death'&&n!='revive')for(const b of REMAINS)A.keys[b]={s:[[0,all(0)],[A.length,all(0)]]}}

if(import.meta.url==pathToFileURL(process.argv[1]).href){
 const m=build(),assets=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 const w=(f,d)=>{fs.mkdirSync(assets+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(assets+f,typeof d==='string'&&!d.endsWith('\n')?d+'\n':d)};
 w('geo/entity/morwenna_nun.geo.json',JSON.stringify(geo(m,2,2)));w('animations/entity/morwenna_nun.animation.json',JSON.stringify(m.gecko()));
 w('textures/entity/morwenna_nun.png',png(m.tw,m.th,m.tex));w('textures/entity/morwenna_nun_glowmask.png',png(m.tw,m.th,m.glow));
 fs.writeFileSync(new URL('../morwenna_nun.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
