// Her arm through the sky: the forearm and hand of each side, in her texture, for the attack that comes out of a crack
// above the players while she puts that arm into the crack beside her. Every form has its own, made of its own model:
// node celophane_arm.mjs [arm] [veil] [cosmos] writes them.
// Its origin is the spot that is struck; the arm comes from a crack 4 blocks up and behind, fingers toward -Z.
// The bone `crack` sits there. Each animation shows one side and hides the other.
import fs from'node:fs';
import FIRST,{ARM as OWN}from'./celophane.mjs';
import{FORMS}from'./celophane_rig.mjs';
import{Cel,SIZE,unit,add,sub,mul,lerp,ease,frame,angles,mm,T}from'./celophane_lib.mjs';
import{clip}from'./celophane_anims.mjs';
import{path}from'./celophane_lightning.mjs';

/** Seconds: her palm meets the ground at HIT of strike, and at FIST of fist. For whoever builds the attack. */
export const HIT=1.45,FIST_HIT=1.5;

export const CRACK=[0,64,54];
export function armOf(M,ARM,id){
const arm=new Cel(id,M.tw,M.th,1);arm.tex=M.tex;arm.glow=M.glow;
const P=b=>M.bones.find(q=>q.name==b),bone=(name,parent,pivot,rotation=[0,0,0])=>(arm.bone(name,parent,pivot,rotation),arm.bones.at(-1));
bone('root',null,[0,0,0]);bone('even_glow','root',[0,0,0]);bone('crack','root',CRACK);
const SKINS={};
for(const n of['left','right']){const elbow=P('forearm_'+n).pivot,off=sub(CRACK,elbow),wrist=P('hand_'+n).pivot,Lf=elbow[1]-wrist[1];
 const moved=c=>({...c,from:add(c.from,off),pivot:add(c.pivot,off)});
 bone('arm_'+n,'root',CRACK);const skins=SKINS[n]=[];
 /** A joint, and under it the bone with its boxes: only that one is switched off, so what is farther out stays. */
 const copy=(src,name,parent,rotation,from)=>{bone(name,parent,add(P(src).pivot,off),rotation);const s=bone(name+'_skin',name,add(P(src).pivot,off));s.cubes=(P(src+'_skin')??P(src)).cubes.map(moved);skins.push([name+'_skin',from])};
 for(const i of[1,2,3])copy(`fore${i}_${n}`,`fore${i}_${n}`,'arm_'+n,[0,0,0],Lf*(2*i-1)/6);
 copy('hand_'+n,'hand_'+n,'arm_'+n,[0,0,0],Lf+10);
 copy(`knuckles_${n}_fine`,`knuckles_${n}_fine`,'hand_'+n,[0,0,0],Lf+22);
 for(const F of ARM[n].fingers)F.names.forEach((b,j)=>copy(b,b,j?F.names[j-1]:'hand_'+n,F.rest[j],Lf+(F.names.length==2?9+j*13:26+j*10)))}

// ---- animations, in pixels
const LEN=170,dirTo=a=>unit(a),FLAT=unit(sub([0,14,8],CRACK)),POISE=unit([0,-.28,-.96]),HIGH=unit([0,.02,-1]),FIST=unit(sub([0,21,2],CRACK));
/** The bend of each joint of a finger that is at ease, which close from the tips, and of one in a fist. */
const EASE=[22,38,26],SHUT=[82,95,68];
/**
 * dir: of the forearm. f, p: the hand's fingers and palm. curl: of each finger, thumb last, 0 straight, 1 at ease and 2 a fist.
 * q: how much is still in the crack.
 */
function pose(n,{dir,f,p=[0,-1,0],curl,q=0}){const A=ARM[n],s=A.s,now={};
 for(const o of['left','right'])if(o!=n)now['arm_'+o]={s:0};
 const Ga=frame(dir,[0,-1,0]),Gh=frame(f,p);
 now['arm_'+n]={r:angles(Ga),p:mul(dir,-q),s:q>=LEN?0:1};
 now['hand_'+n]={r:angles(mm(T(Ga),Gh))};
 A.fingers.forEach((F,i)=>F.names.forEach((b,j)=>{const thumb=F.names.length==2,c=curl[thumb?4:i],half=Math.min(1,c),more=Math.max(0,c-1);
   const bend=thumb?lerp([half*14,0,s*half*4],[[18,0,s*14],[36,0,-s*20]][j],more):[lerp([EASE[j]*half],[SHUT[j]],more)[0],0,0];
   now[b]={r:add(sub(F.flat[j],F.rest[j]),bend)}}));
 for(const[b,from]of SKINS[n])now[b]={s:from<q?0:1};
 return now}
const mix=(a,b,u)=>unit(lerp(a,b,u)),S=(t,a,b)=>ease((t-a)/(b-a));
const clips={},same=c=>[c,c,c,c,c];
/** What it is told by, as numbers by time: forearm, fingers, five curls, how much is in the crack. [time, pose, 0 to rest there] */
const way=ks=>{const w=path(ks.map(([t,o,v])=>[t,[...unit(o.dir),...unit(o.f),...o.curl,o.q??0],v]));return t=>{const a=w(t);return{dir:unit(a.slice(0,3)),f:unit(a.slice(3,6)),curl:a.slice(6,11).map(c=>Math.max(0,c)),q:Math.max(0,a[11])}}};
const LIE={dir:FLAT,f:[0,0,-1],curl:same(0)},HOVER={dir:POISE,f:[0,-.34,-.94],curl:[.35,.5,.6,.7,.4]};
for(const n of['left','right']){const at=o=>pose(n,o);
 // out: the fingertips come first and feel for the air, then the arm slides after them and the hand opens, first finger first
 const out=way([[0,{...HOVER,f:[0,-.05,-1],curl:[.7,1,1.15,1.25,.9],q:LEN},0],[.45,{...HOVER,f:[0,-.12,-1],curl:[.7,1,1.15,1.25,.9],q:LEN-58}],[1.05,{...HOVER,f:[0,-.5,-.86],curl:[.2,.45,.75,.95,.4],q:26}],[1.6,HOVER,0]]);
 clips['out_'+n]=clip(arm,1.6,'hold',t=>at(out(t)),40);
 // strike: the wrist lifts and the hand hangs from it, it waits, and falls with all its weight
 const up=way([[0,HOVER,0],[.5,{dir:mix(POISE,HIGH,.55),f:[0,-.62,-.78],curl:[.7,.85,.95,1,.7]}],[.95,{dir:HIGH,f:[0,-.12,-.99],curl:[.4,.5,.6,.7,.5]}],[1.2,{dir:unit([0,.045,-1]),f:[0,.16,-.98],curl:[.12,.16,.2,.24,.2]},0]]),TOP=up(1.2);
 clips['strike_'+n]=clip(arm,2.2,'hold',t=>{if(t<=1.2)return at(up(t));
  const u=Math.min(1,(t-1.2)/(HIT-1.2)),fall=u*u*(1.6-.6*u),v=Math.max(0,t-HIT),back=t>HIT?Math.sin(Math.min(1,v/.34)*Math.PI)*.05:0;
  // the hand is dragged behind the wrist and slaps down just as it lands. The fingers bounce, the little one last
  const lag=Math.sin(Math.PI*u)*.35,f=unit(add(lerp(TOP.f,LIE.f,fall),[0,lag+back*1.2,0]));
  return at({dir:mix(mix(TOP.dir,FLAT,fall),POISE,back),f,curl:TOP.curl.map((c,i)=>c*(1-u)+(v>0?-.3*Math.sin(Math.min(1,Math.max(0,v-.03-.035*i)/.42)*Math.PI):0))})},40);
 // rest: it lies there, and its fingers lift and tap down once, little finger first
 clips['rest_'+n]=clip(arm,2,'loop',t=>at({...LIE,dir:mix(FLAT,POISE,.012*(1-Math.cos(t*Math.PI))),curl:[.36,.24,.12,0,.5].map(d=>-.45*Math.sin(Math.PI*Math.min(1,Math.max(0,(t-.45-d)/.6)))**2)}));
 // fist: it rises off its palm, closes from the little finger on, hammers down once, and opens where it lies
 const lift=way([[0,LIE,0],[.45,{dir:mix(FLAT,HIGH,.5),f:[0,-.2,-.98],curl:[.5,.75,1,1.2,.45]}],[.95,{dir:HIGH,f:[0,-.05,-1],curl:[1.75,1.9,2,2,1.7]}],[1.25,{dir:unit([0,.045,-1]),f:[0,.1,-1],curl:same(2)},0]]),TOPF=lift(1.25);
 clips['fist_'+n]=clip(arm,2.7,'hold',t=>{if(t<=1.25)return at(lift(t));const u=Math.min(1,(t-1.25)/(FIST_HIT-1.25)),fall=u*u*(1.6-.6*u),v=t-FIST_HIT;
  if(v<=0)return at({dir:mix(TOPF.dir,FIST,fall),f:mix(TOPF.f,[0,0,-1],fall),curl:same(2)});
  // it lifts as it opens, so that the fingers have room beneath it
  const clear=Math.sin(Math.PI*S(v,.2,1.18))*.38+Math.sin(Math.min(1,v/.26)*Math.PI)*.04,open=S(v,.3,1.15);
  return at({dir:mix(mix(FIST,FLAT,open),HIGH,clear),f:[0,-.12*clear,-1],curl:[0,.05,.1,.15,.03].map(d=>2*(1-S(v,.25+d,.95+d)))})},40);
 // back: the wrist goes first, the fingers trail over the ground and are drawn in last
 const home=way([[0,LIE,0],[.55,{dir:mix(FLAT,POISE,.7),f:[0,-.36,-.93],curl:[.3,.36,.44,.52,.4],q:4}],[1.2,{dir:POISE,f:[0,-.2,-.98],curl:[.8,.95,1.05,1.15,.8],q:90}],[1.7,{dir:POISE,f:[0,-.12,-.99],curl:[.8,1,1.1,1.2,.9],q:LEN}]]);
 clips['back_'+n]=clip(arm,1.7,'hold',t=>at(home(t)),40)}
arm.anims=clips;arm.pose=null;return arm}

const arm=armOf(FIRST,OWN,'celophane_arm');
export default arm;
export function write(arm){const dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 for(const A of Object.values(arm.anims))for(const b of Object.keys(A.keys))if(!arm.bones.some(x=>x.name==b))throw Error('no bone '+b);
 fs.writeFileSync(dir+'geo/entity/'+arm.id+'.geo.json',JSON.stringify(arm.geo()));fs.writeFileSync(dir+'animations/entity/'+arm.id+'.animation.json',JSON.stringify(arm.gecko()));
 console.log(arm.id+': boxes',arm.bones.flatMap(b=>b.cubes).length,'bones',arm.bones.length)}
if(process.argv[1]?.endsWith('celophane_arm.mjs')){const want=process.argv.slice(2),on=n=>!want.length||want.includes(n);if(on('arm'))write(arm);
 for(const[n,f]of Object.entries(FORMS))if(on(n)){const m=f();write(armOf(m,m.arms,`celophane_${n}_arm`))}}
