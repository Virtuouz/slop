// Celophane's last form (#402): her third form 16 times as large, so that a pixel of it is a block of the game.
// node celophane_giant.mjs writes the mesh and its picture; with a folder it draws her hands there instead.
// Every bone lies as in the file with no turn of its own: arms and hands hang down along -Y with the palm to -Z, she
// looks to -Z, and her right is +X. The game poses all of them (client/giant/GiantBones). The hand is made like the one of
// celophane_fist.mjs (#403): the same bones and the same poses of the fingers, flat, at ease and shut.
import fs from'node:fs';
import M,{ARM}from'./celophane.mjs';
import{Cel,SIZE,FACES,png,mix,h2,add,sub,mul,unit}from'./celophane_lib.mjs';
import{KIT,nebula,spiral,ramp,LILAC,PALE,COLD,WHITE,SUN,VIOLET,DEEP}from'./celophane_forms.mjs';
import{FORMS}from'./celophane_rig.mjs';
const{NEB,placed,h3,CLEAR,Form}=KIT,FL=Math.floor,DEG=180/Math.PI,SIDES=[['right',1],['left',-1]];
// her arms, in the units she is drawn in, 3 blocks each: long enough that a fist reaches across the island
export const UPPER=31,FORE=38,HAND=1.35;
const TW=2048,TH=2048;

/** Skin of light, for hands that are seen from a few blocks away: painted by place, so that boxes run into each other. sides: where two fingers lie against each other it is dark. folds: fine shadows across, this many per unit. */
const shine=({dim=0,sides=false,folds=0}={})=>placed((p,f,x,y,W,H)=>{const n=KIT_fbm(p[0]*.42+3,p[1]*.13,p[2]*.42);
 if(folds&&Math.abs(p[1]*folds+n*.5)%1<.09)return[...ramp(NEB,.62+n*.2),.85];
 const e=Math.min(x,W-x),groove=sides?(f=='east'||f=='west'?.75:Math.max(0,1-e/.42)*.8):0;if(groove>.5)return[...ramp(NEB,.5+n*.2),.8];
 const t=.62+(n-.5)*1.7-dim-groove*.5+(f=='up'?.1:f=='down'?-.12:0);return[...mix([150,118,228],[250,244,255],Math.max(0,FL(t*9)/9)),1]});
const KIT_fbm=(x,y,z)=>{const c=(a,b,q)=>{const X=FL(a),Y=FL(b),Z=FL(q),s=t=>t*t*(3-2*t),u=s(a-X),v=s(b-Y),w=s(q-Z),l=(p,q,t)=>p+(q-p)*t;return l(l(l(h3(X,Y,Z),h3(X+1,Y,Z),u),l(h3(X,Y+1,Z),h3(X+1,Y+1,Z),u),v),l(l(h3(X,Y,Z+1),h3(X+1,Y,Z+1),u),l(h3(X,Y+1,Z+1),h3(X+1,Y+1,Z+1),u),v),w)};return .6*c(x,y,z)+.4*c(x*2.3+9,y*2.3,z*2.3)};
const nail=(f,W,H)=>(x,y)=>[...(Math.min(x,W-x,y,H-y)<.12?SUN:mix(WHITE,[255,240,214],y/H)),1];
const crease=(f,W,H)=>(x,y)=>[...mix(SUN,WHITE,.35+.3*Math.sin(x*3)),1];
const core=nebula(),rim=nebula({rim:true});

export function giant(){const m=new Form('celophane_giant',21);m.tw=TW;m.th=TH;m.tex=new Uint8ClampedArray(TW*TH*4);m.glow=new Uint8ClampedArray(TW*TH*4);m.bones=[];m.anims={};m.poses={};
 // what stays of her third form, whose parts are at true size already
 const C=FORMS.cosmos(),of=n=>C.bones.find(b=>b.name==n),late=[];
 const take=(from,to,parent,pivot=of(from).pivot,also=[])=>{m.bone(to,parent,[...pivot]);const b=m.bones.at(-1);late.push([b,[from,...also].flatMap(n=>of(n).cubes).map(c=>({...c,uv:undefined}))]);return b};
 take('hips_skin','body',null,of('hips').pivot,['tail1','tail2','tail3']);
 take('torso_skin','chest','body',of('torso').pivot,[]);take('wound','wound','chest');take('neck_skin','neck','chest');
 take('head_skin','head','neck');take('heart','heart','head');
 // The halves of her face stand together at a thin golden line, as in the sky (client/celophane/CelophaneFace).
 for(const[n,s]of SIDES){const b=take('face_'+n,'face_'+n,'head',add(of('face_'+n).pivot,[-s*8,0,0]));take('eye_'+n,'eye_'+n,'face_'+n,add(of('eye_'+n).pivot,[-s*8,0,0]));
  for(const[q,cs]of late.slice(-2))for(const c of cs){c.from=add(c.from,[-s*8,0,0]);c.pivot=add(c.pivot,[-s*8,0,0])}b.turned=-s*3;const e=late.at(-1),c=e[1][0];e[0].pivot=add(c.from,mul(c.size,.5))}
 {const nose=of('nose').cubes.map(c=>({...c,uv:undefined,from:add(c.from,[8,0,0]),pivot:add(c.pivot,[8,0,0])}));late.find(([b])=>b.name=='face_left')[1].push(...nose)}
 for(let i=1;i<=14;i++)take('ray'+i,'ray'+i,'head');
 for(const i of[2,3]){const b=take('ring'+i,'ring'+i,'neck');b.rest=[...of(`ring${i}_tilt`).rotation]}
 // arms: a rounded length each, bright where her outline is
 const S0=of('shoulder_right').pivot,wide=(b,at,[a,q,z],L,n,d)=>{m.bone(b[0],b[1],at);const u=mul(at,1/SIZE),P=t=>t<.5?a+(q-a)*(1-(1-2*t)**2):z+(q-z)*(1-(2*t-1)**2);
  for(let i=0;i<n;i++){const t=(i+.5)/n,h=L/n,w=P(t),y=u[1]-L*t,pick=x=>(f,W,H,r,c)=>(x.includes(f)?core:['up','down'].includes(f)?core:rim)(f,W,H,r,c);
   m.c(b[0],[u[0],y,u[2]],[w,h+.6,w*.68],pick(['east','west']),{d});m.c(b[0],[u[0],y,u[2]],[w*.68,h+.6,w],pick(['north','south']),{d})}};
 for(const[n,s]of SIDES){const S=[s*S0[0],S0[1],S0[2]],E=add(S,[0,-UPPER*SIZE,0]),W=add(E,[0,-FORE*SIZE,0]);
  wide(['upper_'+n,'chest'],S,[7.2,7.4,5.8],UPPER,6,2);wide(['fore_'+n,'upper_'+n],E,[5.8,7,4.4],FORE,9,5);m.c('fore_'+n,mul(E,1/SIZE),[4.8,4.8,4.8],core,{rot:[45,0,0]});
  // two bracelets of gold light above the wrist
  for(const y of[5,8.4])m.c('fore_'+n,[W[0]/SIZE,W[1]/SIZE+y,0],[5.6,y>6?.8:1.7,5.6],gold,{d:6});
  hand(m,n,s,W)}
 // to true size, without the rounding to whole pixels that GeckoLib needs
 for(const b of m.bones)for(const c of b.cubes)for(const k of['from','size','pivot'])c[k]=mul(c[k],SIZE);
 for(const[b,cs]of late)b.cubes.push(...cs);return m.pack()}
const gold=(f,W,H)=>(x,y)=>{const e=Math.min(y,H-y);return[...(e<.2?WHITE:mix([214,166,78],SUN,.4+.4*Math.sin(x*4))),1]};
/** The disc of stars she rises out of: bright round the middle of the island and thinning out into single stars. Drawn flat, 512 pixels wide. */
const DISC=512,flat=fn=>{const o=new Uint8ClampedArray(DISC*DISC*4);for(let y=0;y<DISC;y++)for(let x=0;x<DISC;x++){const c=fn(x+.5,y+.5);if(c[3]>0)o.set([c[0],c[1],c[2],255],(y*DISC+x)*4)}return o};
const disc=()=>{const q=spiral(210,2,2.5)('up',420,420);// calmer toward the middle, so that her face stays the brightest thing
 return flat((x,y)=>{const c=q(x*420/DISC,y*420/DISC),r=Math.hypot(x-DISC/2,y-DISC/2)/(DISC/2),k=Math.max(0,1-r/.55);return[...mix(c,mul(c,.5).map((v,i)=>v+[22,8,46][i]),k*.9+.1).slice(0,3),c[3]]})};
/** Loose stars that go the other way over it. */
const loose=()=>flat((x,y)=>{const r=Math.hypot(x-DISC/2,y-DISC/2)/(DISC/2),n=h2(x,y+5);return r>1||r<.2||n<.988+.008*r?CLEAR:[...(n>.998?SUN:n>.9965?WHITE:PALE),1]});

function hand(m,n,s,W){const A=ARM.right,from=b=>M.bones.find(q=>q.name==b),piv=from('hand_right').pivot,name='hand_'+n,K=HAND,at=v=>add(W,[s*v[0]*K,v[1]*K,v[2]*K]);
 // boxes are given in pixels of her own hand, whose wrist is the middle, and mirrored for the left one
 const u=v=>mul(v,1/SIZE),box=(b,mid,size,mat,{rot=[0,0,0],d=9,pivot,label}={})=>{const c=mul(at(mid),1/SIZE),z=mul(size,K/SIZE);m.box(b,[0,1,2].map(i=>c[i]-z[i]/2),z,mat,{rot:[rot[0],s*rot[1],s*rot[2]],d,name:label||b,...(pivot&&{pivot:mul(at(pivot),1/SIZE)})})};
 const bone=(b,parent,p)=>m.bone(b,parent,at(p));bone(name,'fore_'+n,[0,0,0]);
 const skin=shine(),soft=shine({dim:.05}),bright=shine({dim:-.12}),finger=shine({sides:true}),across=shine({dim:.2,folds:.28}),pad=shine({dim:.22,sides:true}),fold=shine({dim:.55});
 // the palm: a block with rounded corners, the heel of the hand, and the pad under the thumb
 box(name,[0,-11,0],[17,21,5.6],skin);box(name,[0,-11,0],[14.6,20,8],soft);box(name,[.3,-19,.2],[18.4,6,6.4],soft);box(name,[0,-1.6,0],[11.4,8,7.2],skin);
 box(name,[5.4,-8.6,-3.4],[6,12,4.6],bright,{rot:[0,0,14]});box(name,[-6,-9,-3],[4.6,13,4],soft);
 for(const[y,r]of[[-13.6,8],[-9.6,-12]])box(name,[-1,y,-4.25],[11.5,.55,.5],crease,{rot:[0,0,r]});
 box(name,[2.4,-9,-6],[.6,10,.5],crease,{rot:[0,0,20]});
 A.fingers.forEach((F,i)=>{const thumb=F.names.length==2;F.names.forEach((b,j)=>{const B=from(b),c=B.cubes[0],p=sub(B.pivot,piv),id=`finger${i}${j}_${n}`,flat=F.flat[j],ease=thumb?[[14,0,4],[14,0,0]][j]:[[22,38,26][j],0,0],shut=thumb?[[58,0,-10],[0,0,-78]][j]:[[82,95,68][j],0,0];
  bone(id,j?`finger${i}${j-1}_${n}`:name,p);m.poses[id]=[flat,add(flat,ease),shut].map(v=>[v[0],s*v[1],s*v[2]]);
  const mid=sub(add(c.from,mul(c.size,.5)),piv),[w,h,d]=c.size,last=j==F.names.length-1;
  // two boxes across each other make it round, a fold of light marks the joint, and the tip has a nail
  box(id,mid,[w,h,d*.74],thumb?across:finger);box(id,mid,[w*.74,h-.4,d],bright);if(!thumb)box(id,[mid[0],mid[1]+.3,mid[2]-d*.5-(j<2?.8:.3)],[w*.8,h*.86,j<2?1.8:.8],pad);
  if(j){const k=d*.8;box(id,p,[w*.92,k,k],bright,{rot:[45,0,0]});if(!thumb)for(const a of[22.5,67.5])box(id,p,[w*.8,k,k],bright,{rot:[a,0,0]})}
  if(last)box(id,[mid[0],mid[1]-h*.2,mid[2]+d*.5],[w*.56,h*.46,.7],nail)})});
 // the flesh that fingers press together: it fills a shut hand up to their skin, so that every gap is a groove and no
 // hole. The game lets it grow out of the palm as the hand shuts.
 bone('held_'+n,name,[0,-14,-1]);box('held_'+n,[0,-14.6,-6.6],[16.8,12.2,12],fold,{d:5});box('held_'+n,[0,-13.8,-6.4],[17.6,9.4,9.4],fold,{d:5});
 // the back: a swell, four knuckles in an arch, and tendons that run to them as seams of light
 for(const[i,x]of[6.9,2.3,-2.3,-6.9].entries()){const h=[3,4.1,3.4,1.6][i];box(name,[x,-20.2+[0,-.6,-.1,.9][i],h],[4,5.4,5.4],bright,{rot:[45,0,0]});
  const a=[x*.32,-2.4,4.6],z=[x,-17.4,h+3],v=sub(z,a),l=Math.hypot(...v);box(name,mul(add(a,z),.5),[1.1,l,1.1],crease,{rot:[Math.asin(v[2]/l)*DEG+180,0,Math.atan2(v[0],-v[1])*DEG]})}
 box(name,[.2,-11.6,3.6],[12.4,16,2.6],soft)}

/** For the game: each bone with its turning point and its faces, 4 corners of [x, y, z, u, v] from there and the way it looks. */
export function mesh(m){const r=v=>+v.toFixed(2)+0,seen=([u,v,w,h])=>{for(let y=v;y<v+h;y++)for(let x=u;x<u+w;x++)if(m.tex[(y*TW+x)*4+3])return true};
 return{texture:[TW,m.high],bones:m.bones.map(b=>{const only={...b,parent:null,pivot:[0,0,0],rotation:[0,0,0]},t=Object.assign(Object.create(Object.getPrototypeOf(m)),m,{bones:[only]});
  return{name:b.name,parent:b.parent??'',pivot:b.pivot.map(r),...(b.rest&&{rest:b.rest.map(r)}),...(b.turned&&{rest:[0,b.turned,0]}),...(m.poses[b.name]&&{poses:m.poses[b.name].map(p=>p.map(r))}),
   faces:t.quads().filter(q=>q.uv[2]&&q.uv[3]&&seen(q.uv)).map(({p,n,uv:[u,v,w,h]})=>[...n.map(r),...p.flatMap((c,i)=>[...sub(c,b.pivot).map(r),...[[u,v],[u+w,v],[u+w,v+h],[u,v+h]][i]])])}})}}
/** One picture: what glows in its own light, the rest a little darker, as the drawings have it. */
export function picture(m){const o=new Uint8ClampedArray(TW*m.high*4);for(let k=0;k<o.length;k+=4)if(m.tex[k+3])for(let i=0;i<4;i++)o[k+i]=i==3?255:m.glow[k+3]?m.glow[k+i]:m.tex[k+i]*.7;return o}
if(process.argv[1]?.endsWith('celophane_giant.mjs')){const m=giant();m.high=2**Math.ceil(Math.log2(m.used));console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used,'of',m.high);
 const dir=process.argv[2];if(dir){const{draw,label,compose}=await import('./celophane_draw.mjs'),W=800,H=600,cells=[];let i=0;const held=m.bones.find(b=>b.name=='held_right').cubes,w=m.bones.find(b=>b.name=='hand_right').pivot,on=b=>/_right$/.test(b)&&!/face|eye|upper/.test(b);
   for(const[k,l]of[[0,'FLAT'],[1,'AT EASE'],[2,'SHUT']]){m._q=null;m.still={};for(const[b,p]of Object.entries(m.poses))m.still[b]={r:p[k]};const hand=b=>m.bones.find(q=>q.name==b);hand('held_right').cubes=k==2?held:[];
    for(const[eye,name]of[[[10,-40,-130],'PALM'],[[60,20,120],'BACK'],[[120,-50,-40],'THUMB'],[[-60,-110,60],'FROM BELOW']])cells.push([label(draw(W,H,[{m,only:on,clip:false}],{env:'end',ground:false,cam:{eye:add(w,eye),at:add(w,[0,k==2?-20:-32,0]),fov:44}}),l+' '+name),(i%4)*W,FL(i/4)*H]),i++}
   compose(dir+'/giant_hand.png',3200,1800,cells)}
 else{const out=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname,s=JSON.stringify(mesh(m));fs.writeFileSync(out+'mesh/celophane_giant.json',s);fs.writeFileSync(out+'textures/entity/celophane_giant.png',png(TW,m.high,picture(m)));fs.writeFileSync(out+'textures/entity/celophane_disc.png',png(DISC,DISC,disc()));fs.writeFileSync(out+'textures/entity/celophane_disc_stars.png',png(DISC,DISC,loose()));console.log('bytes',s.length)}}
