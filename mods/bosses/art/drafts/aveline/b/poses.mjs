// Poses for the sheets: feet, hands and scythe are given as places, limbs are solved to reach them, cloth hangs in
// chains. The solver is the one from aveline_anims.mjs.
import fs from'node:fs';import{SIZE}from'./model.mjs';
const src=fs.readFileSync(new URL('../../../scripts/aveline_anims.mjs',import.meta.url),'utf8');
const body=src.slice(src.indexOf('const add='),src.indexOf('const ease='));
const{poser,add,sub,mul,unit,perp,cross,basis}=new Function(body+';return{poser,add,sub,mul,unit,perp,cross,basis}')();
const seq=(p,n,o='')=>[...Array(n)].map((_,i)=>p+(i+1)+o),chain=(m,p)=>m.bones.map(b=>b.name).filter(n=>new RegExp('^'+p+'_\\d$').test(n));
export function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient,rotOf}=R;
 set('hips','p',d.hips);for(const n of['waist','chest','neck','head'])if(d[n])set(n,'r',d[n]);set('hips','r',d.hipsR);
 for(const s of['right','left'])reach('leg_'+s,'shin_'+s,'tip_'+s,[d.feet[s].at[0],d.feet[s].at[1]+.5,d.feet[s].at[2]],d.feet[s].pole,-1);
 const u=unit(d.scythe.up),Z=mul(perp(d.scythe.blade,u),-1),g=d.scythe.at;set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1;
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,add(G,mul(cols[1],2.2)),h.pole,1)}orient('hand_'+s,cols)}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,h.pole,1);aim('hand_'+s,h.dir||fore,h.back||h.pole);const k=h.open??.8;if(bone('f1_'+s)){set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k])}
   (h.claw||[]).forEach(([a,b],i)=>{set(`claw_${i+1}a`,'r',a);set(`claw_${i+1}b`,'r',b)})}}
 for(const[n,c]of Object.entries(d.cloth)){const N=chain(m,n);if(N.length)drape(N,c.dirs||c,c.back||[0,0,1],c.floor??2.4)}
 if(m.bones.some(b=>b.name=='scythe_rag_fine'))drape(['scythe_rag_fine'],[d.flag||[.1,-1,.2]]);
 for(const[n,o]of Object.entries(d.pieces||{}))if(bone(n)){set(n,'p',o.p);set(n,'r',o.r||[0,0,0]);if(o.s)set(n,'s',o.s)}
 if(d.glove){const G=add(g,mul(u,d.glove)),Y=perp([.9,.35,.3],u);set('ash_glove','p',G);orient('ash_glove',[cross(Y,u),Y,u].map((c,i)=>c));set('ash_glove','s',1.15)}
 if(d.drop)set('root','p',[0,-d.drop,0]);for(const n in m.pose)if(/^ash_(?!flake|glove)/.test(n))set(n,'s',1.18);set('size','s',SIZE);const out=m.pose;m.pose=null;return out}
const S=Math.sin,L=(n,f)=>[...Array(n)].map((_,i)=>f(i));
export const POSES={
 // the fencer's guard: side on, weight behind, blade high behind her, both hands on the shaft
 1:{hips:[0,-1.1,0],hipsR:[0,-22,0],waist:[2,6,0],chest:[-1,8,0],neck:[0,0,0],head:[2,8,2],
  feet:{right:{at:[3.6,0,4.6],pole:[.45,0,-1]},left:{at:[-2.4,0,-5],pole:[-.25,0,-1]}},
  scythe:{at:[-1.4,24,-8],up:[.62,.78,.18],blade:[-.75,.5,-.6]},hands:{right:{grip:13,pole:[1,-.3,.6]},left:{grip:0,pole:[-1,-.4,.3]}},flag:[.5,-1,.6],
  cloth:{banner:{dirs:L(4,i=>[-.06-.05*i,-1,.14+i*.09]),back:[0,0,1]},tail_right:{dirs:[[-.05,-1,.45],[-.2,-1,.6],[-.45,-.8,.8],[-.7,-.4,.9]]},tail_left:{dirs:[[-.35,-1,.4],[-.6,-1,.5],[-.95,-.7,.5],[-1.1,-.25,.5]]},
   plume:{dirs:[[-.15,.5,1],[-.35,-.6,.7],[-.4,-1,.25],[-.25,-1,.05],[-.3,-1,.15],[-.6,-.9,.35]],back:[0,1,-.6]},
   shroud_right:L(4,i=>[.16,-1,.24+i*.08]),shroud_left:L(4,i=>[-.16,-1,.2+i*.08]),rag_right:L(3,i=>[.42-i*.06,-1,.05]),rag_left:L(3,i=>[-.42+i*.05,-1,.05]),front_right:L(3,i=>[.2,-1,-.22+i*.08]),front_left:L(3,i=>[-.24,-1,-.36+i*.1])}},
 // dragged low: the claw pulls her down to her left, the scythe trails with its head on the ground
 2:{hips:[-1,-4.4,.5],hipsR:[-10,14,9],waist:[-14,2,9],chest:[-16,2,10],neck:[8,0,-6],head:[24,6,-14],
  feet:{right:{at:[6,0,4],pole:[.5,0,-1]},left:{at:[-4.2,0,-4.6],pole:[-.35,0,-1]}},
  scythe:{at:[6.5,21,-4],up:[.9,-.05,.34],blade:[.2,-.8,-.6]},hands:{right:{grip:5,pole:[.7,.2,.9]},left:{at:[-14,18,-7.5],pole:[-.6,.6,.5],dir:[-.12,-1,-.15],back:[-.3,.1,1],
   claw:[[[24,0,14],[-34,0,-6]],[[12,0,3],[-26,0,0]],[[18,0,-7],[-34,0,4]],[[8,0,-18],[-26,0,10]],[[20,0,20],[-20,0,-20]]]}},flag:[.1,-1,.1],
  cloth:{banner:{dirs:[[.3,-.75,.6],[.7,-.9,.4],[.9,-.8,.3],[1,-.55,.25]],back:[-.1,.2,1]},tail_right:{dirs:[[1,-.35,.3],[1,-.2,.3],[1,.05,.3],[1,.3,.2]]},tail_left:{dirs:[[1,-.8,.4],[1,-.5,.5],[1,-.1,.5],[1,0,.5]]},
   plume:{dirs:[[-.3,-.1,1],[-.4,-.8,.5],[-.35,-1,.1],[-.3,-1,.05],[-.35,-1,.1],[-.6,-1,.1]],back:[0,1,-.3]},
   shroud_right:L(4,i=>[.3,-1,.4+i*.08]),shroud_left:L(4,i=>[-.1,-1,.4+i*.08]),rag_right:L(3,i=>[.5-i*.06,-1,.1]),rag_left:L(3,i=>[-.35,-1,.1]),front_right:L(3,i=>[.25,-1,-.3+i*.1]),front_left:L(3,i=>[-.24,-1,-.4+i*.1])}},
 // hanging in the rising heat: legs trail, claw raised, the empty glove leads the scythe
 3:{drop:6,hips:[0,21,0],hipsR:[8,-8,-4],waist:[6,-3,-5],chest:[8,-4,-5],neck:[-4,0,3],head:[-14,2,9],
  feet:{right:{at:[2.6,17,8],pole:[.3,0,-1]},left:{at:[-1.6,24,5.5],pole:[-.35,.4,-1]}},
  scythe:{at:[23,30,-3],up:[.1,1,.05],blade:[-.9,.05,-.6]},glove:7,
  hands:{right:{at:[13.5,48,-6],pole:[.5,-1,.6],dir:[.75,.45,-.6],open:.25},left:{at:[-19,63,-4],pole:[-1,-.7,.5],dir:[-.45,1,-.35],back:[-.3,.2,1],claw:[[[-18,0,14],[52,0,-14]],[[-8,0,5],[58,0,0]],[[-12,0,-6],[50,0,8]],[[-4,0,-22],[54,0,12]],[[10,0,34],[40,0,-20]]]}},flag:[.3,-1,.5],
  cloth:{banner:{dirs:[[.45,.7,.8],[.5,1,.35],[.38,1,.1],[.2,1,0],[-.25,1,-.05],[-.55,.9,-.1],[-.9,.6,-.1]],back:[.15,.1,1],floor:-99},
   tail_right:{dirs:[[1,.35,.6],[1,.55,.3],[.9,.9,.1],[.6,1,0],[.75,.8,-.1],[1,.5,-.1]],back:[.2,0,1],floor:-99},tail_left:{dirs:[[-.4,.9,.8],[-.5,1,.4],[-.2,1,.2],[.1,1,.1],[-.1,1,0],[-.5,.9,0]],back:[0,0,1],floor:-99},
   shred_1:{dirs:[[.1,1,.9],[.1,1,.5],[.3,1,.2],[.2,1,0]],back:[0,0,1],floor:-99},shred_2:{dirs:[[-1,-.1,.8],[-1,-.5,.5],[-.7,-1,.3],[-.8,-.8,.2]],back:[0,0,1],floor:-99},shred_3:{dirs:[[.5,-.6,.8],[.4,-1,.6],[.1,-1,.4],[.3,-1,.3]],back:[0,0,1],floor:-99},
   plume:{dirs:[[-.1,1,.8],[-.3,1,.5],[-.6,.8,.3],[-.75,.5,.2],[-.55,.75,.1],[-.2,1,0]],back:[0,.3,1],floor:-99},
   shroud_right:L(4,i=>[.2-i*.08,-1,.5+i*.05]),shroud_left:L(4,i=>[-.1,-1,.5+i*.05]),rag_right:L(3,i=>[.5-i*.1,-1,.4]),rag_left:L(3,i=>[-.45+i*.1,-1,.3]),front_right:L(3,i=>[.1,-1,.05+i*.1]),front_left:L(3,i=>[-.15,-1,-.1+i*.1])},
  pieces:{ash_shoulder_left:{p:[-5.5,23.5,-1],r:[0,6,10]},ash_shoulder_right:{p:[5.5,21.5,-1],r:[4,0,-12]},ash_vambrace_left:{p:[-7,18,-2],r:[-10,20,18]},
   ash_hip_front_r:{p:[4.4,19,-5],r:[-8,-10,-8]},ash_hip_side_r:{p:[8.5,20,0],r:[0,0,-10]},ash_hip_front_l:{p:[-4.6,17.5,-5],r:[-10,12,10]},ash_hip_side_l:{p:[-8.5,18.5,0],r:[0,0,14]},
   ash_greave_right:{p:[7,14,-1],r:[8,-14,-6]},ash_greave_left:{p:[-6.4,11.5,-2],r:[-6,16,9]}}}};
for(let i=0;i<16;i++)POSES[3].pieces['ash_flake_'+(i+1)]={p:[0,10+i*.8,0]};
