// Her arm through the sky: the forearm and hand of each side, in her texture, for the attack that comes out of a crack
// above the players while she puts that arm into the crack beside her. node celophane_arm.mjs writes it.
// Its origin is the spot that is struck; the arm comes from a crack 4 blocks up and behind, fingers toward -Z.
// The bone `crack` sits there. Each animation shows one side and hides the other.
import fs from'node:fs';
import M,{ARM}from'./celophane.mjs';
import{Cel,SIZE,unit,add,sub,mul,lerp,ease,frame,angles,mm,T}from'./celophane_lib.mjs';
import{clip}from'./celophane_anims.mjs';

export const arm=new Cel('celophane_arm',M.tw,M.th,1);arm.tex=M.tex;arm.glow=M.glow;
export const CRACK=[0,64,54];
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
/** dir: of the forearm. f, p: the hand's fingers and palm. curl: 0 open, 1 a fist. q: how much is still in the crack. */
function pose(n,{dir=FLAT,f=[0,0,-1],p=[0,-1,0],curl=0,q=0,twitch=0}){const A=ARM[n],s=A.s,now={};
 for(const o of['left','right'])if(o!=n)now['arm_'+o]={s:0};
 const Ga=frame(dir,[0,-1,0]),Gh=frame(f,p);
 now['arm_'+n]={r:angles(Ga),p:mul(dir,-q),s:q>=LEN?0:1};
 now['hand_'+n]={r:angles(mm(T(Ga),Gh))};
 A.fingers.forEach((F,i)=>F.names.forEach((b,j)=>{const thumb=F.names.length==2,shut=thumb?[[18,0,s*14],[36,0,-s*20]][j]:[[82,0,0],[95,0,0],[68,0,0]][j],open=F.flat[j],
   to=lerp(open,shut,curl);now[b]={r:add(sub(to,F.rest[j]),[twitch*Math.sin(i*2.1+j)*(j?7:4),0,0])}}));
 for(const[b,from]of SKINS[n])now[b]={s:from<q?0:1};
 return now}
const mix=(a,b,u)=>unit(lerp(a,b,u)),into=u=>u*u*u;
const clips={};
for(const n of['left','right']){const at=o=>pose(n,o),poise={dir:POISE,f:[0,-.22,-1]};
 clips['out_'+n]=clip(arm,.8,'hold',t=>at({...poise,q:LEN*(1-ease(t/.65)),curl:.35*(1-ease((t-.3)/.5))}),40);
 clips['strike_'+n]=clip(arm,.6,'hold',t=>{if(t<.2){const u=ease(t/.2);return at({dir:mix(POISE,HIGH,u),f:mix(unit(poise.f),[0,.25,-1],u)})}
   const u=into(Math.min(1,(t-.2)/.14)),b=t>.34&&t<.5?Math.sin((t-.34)/.16*Math.PI)*.07:0;return at({dir:mix(mix(HIGH,FLAT,u),POISE,b),f:mix([0,.25,-1],[0,0,-1],u)})},40);
 clips['rest_'+n]=clip(arm,2,'loop',t=>{const k=t/2*2*Math.PI;return at({twitch:Math.max(0,Math.sin(k*2))*.8,dir:mix(FLAT,POISE,.012*(1-Math.cos(k)))})});
 clips['fist_'+n]=clip(arm,1.5,'hold',t=>{const up=ease(t/.45),down=into(Math.min(1,Math.max(0,(t-.75)/.13))),open=ease((t-1.2)/.3);
   const dir=t<.75?mix(FLAT,HIGH,up):mix(mix(HIGH,FIST,down),FLAT,open);
   const clear=Math.sin(Math.PI*Math.min(1,Math.max(0,(t-1.15)/.35)));
   return at({dir:mix(dir,HIGH,.45*clear),f:t<.75?mix([0,0,-1],[0,.1,-1],up):[0,0,-1],curl:ease((t-.2)/.3)*(1-open)})},40);
 clips['back_'+n]=clip(arm,.9,'hold',t=>{const u=ease(t/.3);return at({dir:mix(FLAT,POISE,u),f:mix([0,0,-1],unit(poise.f),u),q:LEN*ease((t-.3)/.55),curl:.3*u})},40)}
arm.anims=clips;arm.pose=null;
export default arm;
export function write(){const dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 for(const A of Object.values(arm.anims))for(const b of Object.keys(A.keys))if(!arm.bones.some(x=>x.name==b))throw Error('no bone '+b);
 fs.writeFileSync(dir+'geo/entity/celophane_arm.geo.json',JSON.stringify(arm.geo()));fs.writeFileSync(dir+'animations/entity/celophane_arm.animation.json',JSON.stringify(arm.gecko()));
 console.log('arm: boxes',arm.bones.flatMap(b=>b.cubes).length,'bones',arm.bones.length)}
if(process.argv[1]?.endsWith('celophane_arm.mjs'))write();
