// Poses for the sheets: feet, hands and scythe are given as places, limbs are solved to reach them, cloth and hair hang
// in chains. The solver is the one from aveline_anims.mjs.
import fs from'node:fs';import{SIZE,shows}from'./model.mjs';
const src=fs.readFileSync(new URL('../../../scripts/aveline_anims.mjs',import.meta.url),'utf8');
const{poser,add,sub,mul,unit,perp,cross,basis}=new Function(src.slice(src.indexOf('const add='),src.indexOf('const ease='))+';return{poser,add,sub,mul,unit,perp,cross,basis}')();
const L=(n,f)=>[...Array(n)].map((_,i)=>f(i));
const chain=(m,p)=>m.bones.map(b=>b.name).filter(n=>new RegExp('^'+p+'_(\\d|tip)$').test(n));
export function pose(m,stage){const d=POSES[stage],R=poser(m),{set,reach,drape,at,bone,aim,orient,rotOf}=R;m.show=stage;
 set('hips','p',d.hips);set('hips','r',d.hipsR);for(const n of['waist','chest','neck','head'])if(d[n])set(n,'r',d[n]);
 for(const s of['right','left'])reach('leg_'+s,'shin_'+s,'tip_'+s,d.feet[s].at,d.feet[s].pole,-1);
 const u=unit(d.scythe.up),Z=mul(perp(d.scythe.blade,u),-1),g=d.scythe.at;set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1;
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,add(G,mul(cols[1],2.2)),h.pole,1)}orient('hand_'+s,cols)}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,h.pole,1);aim('hand_'+s,h.dir||fore,h.back||h.pole);const k=h.open??.8;set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k]);
   (h.claw||[]).forEach(([a,b],i)=>{set(`s23_claw_${i+1}a`,'r',a);set(`s23_claw_${i+1}b`,'r',b)})}}
 for(const[n,c]of Object.entries(d.cloth)){const N=chain(m,n);if(!N.length)throw Error('no chain '+n);drape(N,c.dirs||c,typeof c.back=='string'?rotOf(c.back)[2]:c.back||[0,0,1],c.floor??1)}
 drape(['scythe_rag_fine'],[d.flag||[.1,-1,.2]]);
 for(const[n,o]of Object.entries(d.pieces||{})){set(n,'p',o.p);set(n,'r',o.r||[0,0,0]);if(o.s)set(n,'s',o.s)}
 if(d.glove){const G=add(g,mul(u,d.glove)),Y=perp([.9,.35,.3],u);set('s3_glove','p',G);orient('s3_glove',[cross(Y,u),Y,u]);set('s3_glove','s',1.15)}
 if(d.drop)set('root','p',[0,-d.drop,0]);set('size','s',SIZE);const out=m.pose;m.pose=null;return out}
export const POSES={
 // the fencer's guard: side on, weight behind, blade high, both hands on the shaft
 1:{hips:[0,-.8,0],hipsR:[0,-20,0],waist:[1,5,0],chest:[-2,9,0],neck:[0,0,0],head:[0,8,2],
  feet:{right:{at:[4.2,.3,4.6],pole:[.4,0,-1]},left:{at:[-2.8,.3,-4.4],pole:[-.2,0,-1]}},
  scythe:{at:[-1.4,24,-8],up:[.62,.78,.18],blade:[-.75,.5,-.6]},hands:{right:{grip:13,pole:[1,-.3,.6]},left:{grip:0,pole:[-1,-.4,.3]}},flag:[.5,-1,.6],
  cloth:{banner:{dirs:L(4,i=>[-.05-.04*i,-1,.16+i*.09]),back:[0,0,1]},banner_right:{dirs:[[-.05,-1,.5],[-.15,-1,.7],[-.3,-.7,1],[-.4,-.25,1]],floor:4},banner_left:{dirs:[[-.3,-1,.5],[-.5,-1,.6],[-.8,-.6,.8],[-.9,-.2,.8]],floor:4},
   tail_right:{dirs:[[.75,-.6,.3],[.6,-1,.1],[.2,-1,0],[.12,-1,.05],[.2,-1,.15],[.3,-1,.25],[.4,-1,.3]],back:'head'},tail_left:{dirs:[[-.75,-.6,.3],[-.6,-1,.1],[-.25,-1,0],[-.25,-1,.05],[-.35,-1,.15],[-.5,-1,.25],[-.7,-1,.3]],back:'head'},
   shroud_right:L(4,i=>[.1,-1,.2+i*.07]),shroud_left:L(4,i=>[-.12,-1,.16+i*.07]),rag_right:L(3,i=>[.2,-1,.05]),rag_left:L(3,i=>[-.2,-1,.05]),front_right:L(3,i=>[.14,-1,-.1+i*.06]),front_left:L(3,i=>[-.16,-1,-.3+i*.08])}},
 // dragged low: the claw pulls her down to her left, the scythe trails with its head on the ground, the banner has slid
 // from the lost shoulder and shows its sign beside her
 2:{hips:[-1,-4.2,.5],hipsR:[-10,12,8],waist:[-13,2,8],chest:[-14,0,9],neck:[8,0,-6],head:[20,6,-12],
  feet:{right:{at:[6.4,.3,4],pole:[.5,0,-1]},left:{at:[-4.6,.3,-4.6],pole:[-.35,0,-1]}},
  scythe:{at:[8,18.2,-6],up:[.93,.02,.1],blade:[.1,-.75,-.75]},hands:{right:{grip:2,pole:[.9,.1,.8]},left:{at:[-14,19.6,-7.5],pole:[-.6,.6,.5],dir:[-.12,-1,-.15],back:[-.3,.1,1],
   claw:[[[24,0,14],[-34,0,-6]],[[12,0,3],[-26,0,0]],[[18,0,-7],[-34,0,4]],[[8,0,-18],[-26,0,10]],[[20,0,20],[-20,0,-20]]]}},flag:[.1,-1,.1],
  cloth:{banner:{dirs:[[1,.1,.25],[1,-.2,.15],[1,-.4,.1],[1,-.55,.1]],back:[0,.15,1]},banner_right:{dirs:[[1,-.5,.1],[1,-.35,.15],[1,-.1,.2],[1,.15,.2]],floor:3},banner_left:{dirs:[[1,-.8,.1],[1,-.8,.2],[1,-.5,.3],[1,-.1,.3]],floor:3},
   tail_right:{dirs:[[.4,-.4,.9],[-.1,-.8,1],[-.3,-1,.5],[-.25,-1,.2],[-.1,-1,.1],[0,-1,.2],[.1,-1,.3]],back:'head'},tail_left:{dirs:[[-.8,-.5,.4],[-.8,-.9,.6],[-.35,-1,.5],[-.3,-1,.3],[-.4,-1,.2],[-.6,-1,.2],[-.9,-.8,.2]],back:'head'},
   shroud_right:L(4,i=>[.2,-1,.4+i*.06]),shroud_left:L(4,i=>[-.12,-1,.4+i*.06]),rag_right:L(3,i=>[.3,-1,.1]),rag_left:L(3,i=>[-.25,-1,.1]),front_right:L(3,i=>[.2,-1,-.25+i*.08]),front_left:L(3,i=>[-.2,-1,-.35+i*.08])}},
 // hanging in the rising heat: legs trail, claw raised, the empty glove leads the scythe
 3:{drop:6,hips:[0,21,0],hipsR:[8,-10,-5],waist:[4,-3,-6],chest:[6,-2,-6],neck:[-4,0,3],head:[-10,2,9],
  feet:{right:{at:[3.4,21,5],pole:[.3,0,-1]},left:{at:[-1.8,25,4],pole:[-.35,.4,-1]}},
  scythe:{at:[23,31.4,-3],up:[.1,1,.05],blade:[-.9,.05,-.6]},glove:7,
  hands:{right:{at:[13.5,48,-6],pole:[.5,-1,.6],dir:[.75,.45,-.6],open:.25},left:{at:[-16,62,-4],pole:[-1,-.7,.5],dir:[-.45,1,-.35],back:[-.3,.2,1],claw:[[[-18,0,14],[52,0,-14]],[[-8,0,5],[58,0,0]],[[-12,0,-6],[50,0,8]],[[-4,0,-22],[54,0,12]],[[10,0,34],[40,0,-20]]]}},flag:[.3,-1,.5],
  cloth:{s3_sail:{dirs:[[.4,.6,1],[.5,1,.6],[.38,1,.1],[.2,1,-.15],[-.25,1,-.3],[-.55,.9,-.5],[-.9,.6,-.7]],back:[.2,.1,1],floor:-99},
   s3_shred_1:{dirs:[[1,.3,.7],[1,.5,.6],[.9,.9,.3],[.6,1,0],[.75,.8,-.2],[1,.5,-.3]],back:[.4,0,1],floor:-99},s3_shred_2:{dirs:[[-.6,.7,1],[-.7,1,.7],[-.3,1,.4],[0,1,.1],[-.2,1,-.2],[-.6,.9,-.3]],back:[-.5,0,1],floor:-99},s3_shred_3:{dirs:[[-1,-.1,.8],[-1,-.5,.5],[-.7,-1,.3],[-.8,-.8,.2]],floor:-99},s3_shred_4:{dirs:[[.5,-.6,.8],[.4,-1,.6],[.1,-1,.4],[.3,-1,.3]],floor:-99},
   tail_right:{dirs:[[.8,-.3,.5],[1,-.3,.4],[.9,-.6,.3],[.6,-1,.3],[.4,-1,.3],[.6,-.9,.4],[1,-.5,.4]],back:'head',floor:-99},tail_left:{dirs:[[-.8,-.3,.5],[-.9,-.7,.5],[-.6,-1,.5],[-.35,-1,.4],[-.35,-1,.3],[-.7,-.9,.3],[-1,-.4,.3]],back:'head',floor:-99},
   shroud_right:L(4,i=>[.1-i*.06,-1,.5+i*.05]),shroud_left:L(4,i=>[-.1,-1,.5+i*.05]),rag_left:L(3,i=>[-.25+i*.05,-1,.35])},
  pieces:{s3_ash_shoulder_left:{p:[-5,23,-1.5],r:[0,6,8]},s3_ash_shoulder_right:{p:[5,22,-1.5],r:[4,0,-10]},s3_ash_forearm_left:{p:[-7.5,20,-2],r:[-6,14,10]},
   s3_ash_hip_front_r:{p:[4.4,20,-4.5],r:[-6,-8,-6]},s3_ash_hip_side_r:{p:[6.6,20,0],r:[0,0,-8]},s3_ash_hip_front_l:{p:[-4.6,18.5,-4.5],r:[-8,10,8]},s3_ash_hip_side_l:{p:[-6.6,18.5,0],r:[0,0,10]},
   s3_ash_shin_right:{p:[5.6,14.5,-1],r:[6,-12,-5]},s3_ash_shin_left:{p:[-5.2,12.5,-2],r:[-5,14,7]}}}};
for(const n in POSES[3].pieces)POSES[3].pieces[n].s=1.15;for(let i=0;i<14;i++)POSES[3].pieces['s3_ash_flake_'+(i+1)]={p:[0,10+i*.8,0]};
/** The plain figure: arms a little away from the sides, nothing on her but coat, trousers and boots. */
export const PLAIN=m=>{m.pose={arm_right:{r:[0,-6,9]},arm_left:{r:[0,6,-9]},forearm_right:{r:[8,0,-3]},forearm_left:{r:[8,0,3]},size:{s:SIZE}};m.hide=n=>/plate|banner|scythe|shroud|rag_|front_|glove|ash|circlet|^s2_/.test(n)};
