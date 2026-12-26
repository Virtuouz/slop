// Celophane's second and third form for the game (#404). To write their geometry, textures and animations:
// node celophane_rig.mjs [veil] [cosmos]
// Both are her model of today (celophane.mjs) with another body on its bones: every bone that means the same keeps its
// name, so that her attacks, the lightning at her finger, the beam from her face and Doom's hands work on each of them, and
// every clip is made by the same scripts, with the same name and length. The looks are those of celophane_forms.mjs.
//  veil    the gown has come off her as light, half her face is the night sky, one knee is raised
//  cosmos  a face split in two among rings and rays, a body that flows, a disc of stars at her waist
// Bones that only these have: thigh_, shin_ and foot_ (veil), tail1 to 3, disc, ray1 to 14 and ring4 (cosmos), crown1 to 7
// (veil), wound (the star at her heart). To take one away in the game, hide it.
import fs from'node:fs';
import M,{ARM as OWN}from'./celophane.mjs';
import{SIZE,png,h2,add,sub,mul,unit,lerp,ease,euler,angles,mm,T,frame,turn}from'./celophane_lib.mjs';
import{KIT,goldOld,nebula,tower,spike,across,spline,ramp,WHITE,SUN,PALE,LILAC}from'./celophane_forms.mjs';
import{pointing}from'./celophane_lightning.mjs';
import{animate}from'./celophane_anims.mjs';
import{VEIL,COSMOS}from'./celophane_styles.mjs';
const{night,light,veil,ray,hair,negative,lit,seam,toned,lightHand,placed,h3,NEB,Form,CLEAR}=KIT,DEG=180/Math.PI,SIDES=[[-1,'left'],[1,'right']];
/** The violet that stands at her outline: darker than what is inside it, so that the steps between boxes don't show. */
const dusk=placed((p,f,x,y)=>{const n=h3(Math.floor(p[0]*1.3),Math.floor(p[1]*1.3),Math.floor(p[2]*1.3));return[...ramp(NEB,.4+n*.08),.5]});

class Rig extends Form{
 constructor(name,seed){super('celophane_'+name,seed);this.name=name;this.chains=[];this.arms={};
  // her own bones and boxes, back from pixels to the units she is drawn in
  this.bones=M.bones.filter(b=>!/^(hair|gown|spire_fine)/.test(b.name)).map(b=>({...b,pivot:mul(b.pivot,1/SIZE),rotation:[...b.rotation],
   cubes:/^(spire|shard|pool|ring|doom_star|drape|crown|city|band|filigree|(hips|torso|neck|arm_\w+)_skin|fore\d)/.test(b.name)?[]:b.cubes.map(c=>({...c,uv:undefined,from:mul(c.from,1/SIZE),size:mul(c.size,1/SIZE),pivot:mul(c.pivot,1/SIZE)}))}))}
 b(n){return this.bones.find(b=>b.name==n)}
 at(n,pivot,rotation){Object.assign(this.b(n),{pivot},rotation&&{rotation})}
 /** All bones on one, itself too. */
 under(n){const own=this.bones.filter(b=>b.name==n),out=[];while(own.length){const b=own.pop();out.push(b);own.push(...this.bones.filter(q=>q.parent==b.name))}return out}
 /** Moves a bone and all on it so that `from` lands on `to`, k times as large. */
 shift(n,from,to,k=1){const go=p=>add(to,mul(sub(p,from),k));for(const b of this.under(n)){b.pivot=go(b.pivot);for(const c of b.cubes){c.from=go(c.from);c.pivot=go(c.pivot);c.size=mul(c.size,k)}}}
 paint(n,fn){for(const c of this.b(n).cubes)c.mat=fn(c.mat,c)}
 /**
  * An arm in the direction it is drawn in, hanging straight down on its bones as hers does, so that every clip can pose it.
  * S, E, H: shoulder, elbow, wrist. f, p: where fingers point and palm looks. w: how wide it is at each. k: the hand's size.
  */
 limbs(n,{S,E,H,f,p,w:[wS,wE,wH],k=1,core,rim}){const s=n=='left'?-1:1,A0=OWN[n],Lu=Math.hypot(...sub(E,S)),Lf=Math.hypot(...sub(H,E)),Ec=[S[0],S[1]-Lu,S[2]],W=[Ec[0],Ec[1]-Lf,Ec[2]],G1=frame(sub(E,S),[0,0,-1]),G2=frame(sub(H,E),[0,0,-1]),G3=frame(f,p),W0=this.b('hand_'+n).pivot,E0=this.b('forearm_'+n).pivot;
  this.at('shoulder_'+n,S);this.at('arm_'+n,S,angles(G1));this.at('aim_'+n,Ec);this.at(`aim_${n}_at`,add(Ec,mul(pointing(s),100)));
  // what lies along the forearm goes to where it is at the wrist
  for(const i of[1,2,3]){const b='fore'+i+'_'+n;for(const q of this.under(b).slice(1))this.shift(q.name,W0,W);this.at(b,Ec)}
  this.at('forearm_'+n,Ec,angles(mm(T(G1),G2)));this.shift('hand_'+n,W0,W,k);this.at('hand_'+n,W,angles(mm(T(G2),G3)));
  this.limb(`arm_${n}_skin`,[[...S,wS],[S[0],S[1]-Lu*.5,S[2],(wS+wE)/2],[...Ec,wE]],3,core,rim);this.at(`arm_${n}_skin`,S);
  for(const i of[1,2,3]){const y=t=>[Ec[0],Ec[1]-Lf*t,Ec[2]],a=(i-1)/3,z=i/3,width=t=>wE+(wH-wE)*t+Math.sin(t*Math.PI)*.4;this.limb(`fore${i}_${n}`,[[...y(a),width(a)],[...y(z),width(z)]],i==1?2:1,core,rim)}
  this.c(`arm_${n}_skin`,Ec,[wE*.8,wE*.8,wE*.8],core,{rot:[45,0,0]});this.at('drape_'+n,Ec,angles(T(G1)));
  this.arms[n]={s,S,E,H,f:unit(f),Lu,Lf,Ec,W,palm:p,G1,G2,G3,tip:W,fingers:A0.fingers.map(F=>({...F,tip:F.tip*k}))}}
 /** Something that hangs and swings, in two lengths. from: where it is drawn from, for what sits on a turned bone. */
 hang(name,parent,pts,w,twist,n,mat,seed,{turn:tw=9,gown,fine=false}={}){const P=spline(pts,n),mid=Math.ceil(n/2),h=/^hair/.test(name),b1=name+(fine?'_fine':''),b2=name+(h?'_tip':'_hem')+(fine?'_fine':'');this.bone(b1,parent,P[0]);this.bone(b2,b1,P[mid]);
  for(let i=0;i<n;i++)this.ribbon(i<mid?b1:b2,P[i],P[i+1],across(sub(P[i+1],P[i]),twist+i*tw),w((i+.5)/n),mat(i/n,(i+1)/n,seed),'strand');
  const o=sub(P[n],P[0]);this.chains.push({bones:[b1,b2],v:[sub(P[mid],P[0]),sub(P[n],P[mid])],...(gown?{out:unit([o[0],0,o[2]]),gown,col:0}:{})})}
 /** What trails from an elbow. */
 trail(n,pts,w,twist,k,mat,seed){const A=this.arms[n],b='drape_'+n,P=spline(pts,k).map(p=>add(A.Ec,sub(p,A.E)));for(let i=0;i<k;i++)this.ribbon(b,P[i],P[i+1],across(sub(P[i+1],P[i]),twist+i*6),w((i+.5)/k),mat(i/k,(i+1)/k,seed),'drape');this.chains.push({bones:[b],v:[sub(P[k],P[0])],base:angles(T(A.G1))})}
 /** One of her rings: it lies in its own plane and turns about its middle. */
 orbit(n,mid,r,seg,tilt,stars,t=1.2,mat=goldOld){if(!this.b(n)){this.bone(n+'_tilt','float',mid);this.bone(n,n+'_tilt',mid)}
  this.at(n+'_tilt',mid,angles(mm(euler(tilt),euler([90,0,0]))));this.at(n,mid,[0,0,0]);const P=a=>add(mid,[Math.cos(a)*r,Math.sin(a)*r,0]);
  for(let i=0;i<seg;i++)this.bar(n,P(i/seg*2*Math.PI),P((i+1)/seg*2*Math.PI),t,mat,{d:1.5});
  stars.forEach(([a,s],i)=>{let b=n;if(n=='ring2'&&!i){b='doom_star';this.at(b,P(a))}this.star(b,P(a),s)})}
 /** Her outline as one line: layers from the bottom up, [y, width, depth, x, z], corners filled, each on the bone for its height. */
 trunk(P,n,bone,core,rim,fill=0,low=rim){const S=spline(P,n);for(let i=0;i<n;i++){const q=lerp(S[i],S[i+1],.5),h=S[i+1][0]-S[i][0]+.4,at=[q[3],q[0],q[4]],b=bone(q[0]);this.round(b,at,[q[1],h,q[2]],[0,0,0],core,q[0]<120?low:rim);if(q[0]<fill)this.c(b,at,[q[1]*.87,h-.1,q[2]*.87],rim)}}
 head_({left,right,apart=0,swing=0,k=1,turn,skull,drop=()=>false}){const at=this.b('head').pivot,keep=/^(head|face|eye|nose|lids|crack_line|muzzle|heart|spark$)/;
  for(const[s,n]of SIDES){const f=this.b('face_'+n),paint=s<0?left:right,on=this.under('face_'+n);for(const b of on){b.pivot=add(b.pivot,[s*apart,0,0]);for(const c of b.cubes){c.from=add(c.from,[s*apart,0,0]);c.pivot=add(c.pivot,[s*apart,0,0]);c.mat=paint(c.mat,c)}}f.rotation=[0,s*swing,0]}
  this.b('lids').cubes.forEach(c=>c.mat=(c.pivot[0]<0?left:right)(c.mat,c));this.paint('crack_line',seam);if(skull)this.paint('head_skin',skull);const sk=this.b('head_skin');sk.cubes=sk.cubes.filter(c=>!drop(c));
  if(k!=1)for(const b of this.under('head'))if(keep.test(b.name)){b.pivot=add(at,mul(sub(b.pivot,at),k));for(const c of b.cubes){c.from=add(at,mul(sub(c.from,at),k));c.pivot=add(at,mul(sub(c.pivot,at),k));c.size=mul(c.size,k)}}this.b('head').rotation=turn}
 count(){return this.bones.filter(b=>!/^(mote|extra_|light_|spark|glow_|lids)/.test(b.name)).reduce((n,b)=>n+b.cubes.length,0)}
 /** The clips, then true size. Bones without a box in them are only left where the game or a clip asks for them. */
 done(form){this.anims=animate(this,{ARM:this.arms,CHAINS:this.chains,form});
  const used=b=>this.under(b.name).some(q=>q.cubes.length)||/^(even_glow|smooth_joins|muzzle|look|aim_|crack_|hand_|drape_)/.test(b.name),gone=new Set(this.bones.filter(b=>!used(b)).map(b=>b.name));
  // a clip can be known by two names
  for(const A of new Set(Object.values(this.anims)))A.keys=Object.fromEntries(Object.entries(A.keys).filter(([b])=>!gone.has(b)));
  this.bones=this.bones.filter(b=>!gone.has(b.name));return this.finish().pack()}
 write(){const dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname,id=this.id;
  for(const A of Object.values(this.anims))for(const b of Object.keys(A.keys))if(!this.b(b))throw Error('no bone '+b);
  for(const b of this.bones)for(const c of b.cubes)if(c.size.some(v=>v!=Math.round(v)))throw Error('broken size '+b.name+' '+c.size);
  fs.writeFileSync(dir+`geo/entity/${id}.geo.json`,JSON.stringify(this.geo()));fs.writeFileSync(dir+`animations/entity/${id}.animation.json`,JSON.stringify(this.gecko()));
  fs.writeFileSync(dir+`textures/entity/${id}.png`,png(this.tw,this.th,this.tex));fs.writeFileSync(dir+`textures/entity/${id}_glowmask.png`,png(this.tw,this.th,this.glow));
  console.log(id,'bounds',JSON.stringify(this.bounds()),'boxes seen',this.count(),'in all',this.bones.flatMap(b=>b.cubes).length,'bones',this.bones.length,'texture rows',this.used)}}

/** The disc from above or below: from the inner edge at IN of its reach outward, thinning toward the front, where it is open. */
const IN=.47,crescent=R=>(f,W,H)=>{if(f!='up'&&f!='down')return()=>CLEAR;return(x,y)=>{const a=f=='down'?W/2-x:x-W/2,b=y-H/2,r=Math.hypot(a,b)/R;if(r>1||r<IN)return CLEAR;
  // 0 straight ahead, 1 behind her
  const th=Math.atan2(b,a),back=(1-Math.cos(Math.atan2(a,-b)))/2,full=Math.max(0,Math.min(1,(back-.2)/.35)),n=h2(Math.floor(a*1.5),Math.floor(b*1.5)),u=(r-IN)/(1-IN);if(full<=0||n>.35+full)return CLEAR;
  if(u<.035+.03*full)return[...(n>.7?SUN:ramp(GOLDS,.3+n*.6)),1];
  const arm=(Math.cos(2*(th-Math.log(r)*3.4))+1)/2,e=arm**1.5*(1.15-u)*full;if(e<.2+n*.2)return CLEAR;
  return[...(arm>.975&&u<.6?ramp(GOLDS,.35+n*.5):ramp(NEB,.36+Math.floor(e*5)/11)),1]}};
const GOLDS=[[0,[120,84,40]],[.5,[190,148,66]],[1,[236,200,116]]];
const loose=R=>(f,W,H)=>{if(f!='up'&&f!='down')return()=>CLEAR;return(x,y)=>{const a=f=='down'?W/2-x:x-W/2,b=y-H/2,r=Math.hypot(a,b)/R,n=h2(Math.floor(a*.8),Math.floor(b*.8)+77);return r>IN+.06&&r<1&&n>.982?[...(n>.995?SUN:n>.989?WHITE:LILAC),1]:CLEAR}};
const L=16,wave=(a,cycles=1,ph=0,n=12)=>[...Array(n*cycles+1)].map((_,i)=>[+(L*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*2*Math.PI))]);
const pulse=(a,cycles)=>[...Array(cycles*8+1)].map((_,i)=>[L*i/(cycles*8),+(1+a*Math.sin(i/8*2*Math.PI)).toFixed(3)]);
const wound=(m,b,P,w)=>{for(let i=0;i+1<P.length;i++)m.bar(b,P[i],P[i+1],w,(f,W)=>x=>[...(Math.abs(x/W-.5)<.3?WHITE:SUN),1],{dz:.8,over:.4})};
/** The shoulders, the same on both forms. */
const yoke=(m,core,rim)=>{for(const s of[-1,1])m.limb('torso_skin',[[s*4,157,0,7],[s*12,155.3,0,7.9],[s*18,152.4,0,7]],2,core,rim)};

export function veilForm(){const m=new Rig('veil',3),core=night({lift:.08}),rim=night({rim:true});
 m.at('hips',[0,106,.5],[0,0,2]);m.at('torso',[.2,127,-.8],[1,4,-3]);m.at('neck',[0,160,0],[-2,0,1]);m.at('neck_skin',[0,160,0]);m.at('torso_skin',[.2,127,-.8]);m.at('hips_skin',[0,106,.5]);
 // one line from waist over hip into the thigh: small steps, and slanted lengths along the outline
 m.trunk([[86,1.6,6,-.8,0],[90,8,11,-.4,.4],[95,20,15.6,.1,.9],[99.5,27,18.6,.4,1.4],[104.5,29.4,19.4,.5,1.6],[110,27,17.4,.7,1.3],[117,20.8,13.6,.7,.3],[125.5,14.4,10,.3,-.7],[133,14.2,9.7,-.2,-1.1],[140,17,11.2,-.4,-1],[147,20.2,12,-.4,-.6],[153,22,10,0,0],[158,13,8,0,.4],[160.5,7,6.5,0,.2]],24,y=>y<126?'hips_skin':'torso_skin',core,rim,0,dusk);
 for(const s of[-1,1]){const q=spline([[7.2,127,-.6],[9.6,119,.2],[13,111.5,1],[14.8,104.5,1.2],[14.6,98,.8]],7);for(let i=0;i<7;i++)m.bar('hips_skin',[s*(q[i][0]-1.5)+.5,q[i][1],q[i][2]],[s*(q[i+1][0]-1.5)+.5,q[i+1][1],q[i+1][2]],4,dusk,{dz:5+Math.sin((i+.5)/7*Math.PI)*6,over:.9})}
 m.limb('neck_skin',[[0,159,0,6],[0,166,-.4,5.4],[0,173,-1,5.8]],2,core,rim);yoke(m,core,rim);
 // legs: a bone each for thigh, shin and foot
 const legs={left:{hip:[-7.4,101,1],knee:[-6.8,70,-2.6],heel:[-3.8,28,4],T:[[-7.4,102,1,15.6],[-7.6,86,-.8,12.6],[-6.8,70,-2.6,8.8]],S:[[-6.8,70,-2.6,9],[-6.2,57,.4,8.6],[-4.8,42,3,5.4],[-3.8,28,4,3.6]],F:[[-3.8,28,4,3.8],[-3.6,20,1.6,3.8],[-3.4,11,.6,1.4]]},
  right:{hip:[8,101,.6],knee:[12.2,83,-24],heel:[4.4,45,-4],T:[[7.7,102,.8,15.4],[10.2,93.4,-11,12.6],[12.2,83,-24,8.8]],S:[[12.2,83,-24,8.8],[10.8,71,-17,8.6],[7.4,57,-9.4,5.4],[4.4,45,-4,3.6]],F:[[4.4,45,-4,3.8],[2.6,37,-5.8,3.8],[1,29,-7.8,1.4]]}};
 for(const[n,g]of Object.entries(legs)){m.bone('thigh_'+n,'hips',g.hip);m.bone('shin_'+n,'thigh_'+n,g.knee);m.bone('foot_'+n,'shin_'+n,g.heel);m.limb('thigh_'+n,g.T,5,core,rim);m.limb('shin_'+n,g.S,4,core,rim);m.limb('foot_'+n,g.F,2,core,rim)}
 m.limbs('right',{S:[15,155,0],E:[37,139,-7],H:[47,162,-19],f:[.12,.93,-.35],p:[-.5,-.2,-.85],w:[7.6,5.8,3.8],core,rim});m.limbs('left',{S:[-15,155,0],E:[-37,131,0],H:[-57,119,-14],f:[-.8,.16,-.58],p:[.1,.95,-.2],w:[7.6,5.8,3.8],core,rim});
 // the crack goes on from her face down to the star at her heart
 wound(m,'neck_skin',[[1.5,168,-4.2],[.6,163,-4]],.9);wound(m,'torso_skin',[[.6,162,-4],[1.6,158,-4.9],[.2,152,-5.8],[1,147,-6.4]],.9);wound(m,'torso_skin',[[.4,139,-6.4],[1.4,133,-6],[.2,128,-5.4]],.7);
 m.bone('wound','torso',[.6,144,-7]);m.star('wound',[.6,144,-7],11);
 m.ring('hips_skin',[.7,111,1.2],15.2,9,1.2,goldOld,[4,20,6],{to:.8,rz:10.6});
 const V=veil(),w=t=>6+t*13;let k=1,g=1;
 for(const[a,o,y]of[[-100,46,34],[-140,52,20],[-172,44,10],[156,56,16],[118,48,30]]){const A=a/DEG,x=-Math.sin(A),z=-Math.cos(A);m.hang('gown'+g,'hips',[[x*14.5,108,z*9.5+1.5],[x*17.5,93,z*13.5+2.5],[x*24,66,z*24+4],[x*o*.8,42,z*o*.75+8],[x*o*1.25,y,z*o*1.1+16]],w,a*-.35,4,V,k++*2.3,{turn:6,gown:g++})}
 m.hang('gown'+g,'hips',[[-1,110,-8.6],[-1.5,96,-11.4],[-.5,78,-10.5],[-3,60,-9],[-9,44,-5]],t=>7+t*3,0,4,veil(.8),17.1,{turn:5,gown:g});
 m.trail('left',[[-37,131,0],[-46,111,7],[-53,91,17],[-67,75,23]],t=>6+t*7,20,3,V,23);m.trail('right',[[37,139,-7],[46,121,3],[52,103,15],[66,91,25]],t=>6+t*7,-20,3,V,29);
 const Hr=hair();let h=1;for(const s of[-1,1]){const j=s<0?0:1,str=(p,w,t,n=4,o)=>m.hang('hair'+h++,'head',p,w,t,n,Hr,k++*1.7,o);
  str([[s*6,192,2],[s*13,188,8],[s*24,178+j*5,14],[s*38,180+j*4,18],[s*52,194+j*4,20]],t=>8-t*2,s*-25);str([[s*8,186,3],[s*14,172,8],[s*25,158-j*3,13],[s*40,152,17],[s*56,160-j*8,18]],t=>9-t*2,s*-15);
  str([[s*8,182,6],[s*12,164,13],[s*20,142,20],[s*34,124+j*6,24],[s*46,122+j*6,28]],t=>10-t*2,s*20);str([[s*5,184,9],[s*8,162,18],[s*13,136,28],[s*20,112+j*6,40],[s*22,98,56]],t=>11-t*2,s*55);
  str([[s*8.5,178,-5],[s*10.5,164,-7],[s*11.5,150,-9],[s*9,136,-11]],()=>4,s*12,2)}
 m.hang('hair'+h,'head',[[0,190,9],[1,166,19],[-3,138,28],[2,112,40],[-6,92,58]],t=>15-t*3,0,4,Hr,31);
 // the city that was her crown, broken loose: each tower hangs by itself
 const always={};[[-4,12,4,3,4],[-31,10,3.4,5,-10],[27,10,3.6,4,14],[-58,7,3,8,-24],[55,7,3,7,18],[-82,5,2.4,12,-50],[80,5,2.4,11,44]].forEach(([a,hh,ww,out,tip],i)=>{const A=a/DEG,b='crown'+(i+1),p=add([0,178,2],add(mul([Math.sin(A),Math.cos(A),0],23+out),[0,0,out*.4+3])),lean=-a+tip,l=lean/DEG,u=[-Math.sin(l),Math.cos(l),0],rot=[0,0,lean];
  m.bone(b,'crown',p);m.c(b,p,[ww,hh,ww],tower,{rot});m.c(b,add(p,mul(u,hh/2+hh*.22)),[ww*.7,hh*.45,ww*.7],spike,{rot});m.c(b,add(p,mul(u,hh*.95)),[.67,hh*.5,.67],goldOld,{rot});always[b]={p:wave([0,1+i*.12,0],2,i*.37),r:wave([0,5,2.4],1,i*.29)}});
 m.orbit('ring1',[0,166,26],66,18,[96,0,-14],[[.7,9],[2.9,9]]);m.orbit('ring2',[0,112,4],58,15,[14,0,-16],[[.7,9],[2.9,9]]);m.orbit('ring3',[0,52,8],34,10,[-10,0,12],[[.7,8],[2.9,8]]);
 m.head_({left:lit(),right:negative({glowCrack:1.6}),apart:.35,swing:3,turn:[-3,-5,5]});
 always.wound={s:pulse(.16,4)};
 // she goes down on both knees, and what is left of the gown lies round her
 const bow=(now,u,_,{set,at,m:q})=>{for(const[s,n]of SIDES){const g=legs[n],t=sub(g.knee,g.hip),l=sub(g.heel,g.knee),f=sub([g.F[2][0],g.F[2][1],g.F[2][2]],g.heel),blend=ease(u);q.pose=now;const hip=at('hips',g.hip),len=Math.hypot(...t),dy=Math.max(-1,Math.min(.6,(5.4-hip[1])/len)),h=Math.sqrt(1-dy*dy),d=unit([s*.62,0,-.78]);
   set(now,'thigh_'+n,turn(t,[d[0]*h,dy,d[2]*h]),blend);set(now,'shin_'+n,turn(l,[-s*.1,-.03,1]),blend);set(now,'foot_'+n,turn(f,[s*.05,-.06,1]),blend)}};
 return m.done({always,bow,hips:-108,style:VEIL})}

export function cosmosForm(){const m=new Rig('cosmos',11),core=nebula(),rim=nebula({rim:true});
 m.at('hips',[0,104,.6],[0,0,2]);m.at('torso',[.2,127,-.9],[1,3,-3]);m.at('neck',[0,160,0],[-2,0,1]);m.at('neck_skin',[0,160,0]);m.at('torso_skin',[.2,127,-.9]);m.at('hips_skin',[0,104,.6]);
 // from the hips on she is one length that hangs and bends back, in three parts
 const J1=[-.7,84,-1.6],J2=[-.8,60,-.6],J3=[2,31,7.4];m.bone('tail1','hips',J1);m.bone('tail2','tail1',J2);m.bone('tail3','tail2',J3);
 m.trunk([[58,14.8,14.6,-.8,-.4],[68,18.8,17.6,-1,-1.6],[78,24,20.2,-1,-1.8],[88,29.6,22,-.5,-.6],[96,32.8,22.6,0,1],[103,33,21.4,.5,2],[110,29.4,18.4,.8,1.5],[117,22.4,14,.8,.3],[126,15,10.2,.3,-.8],[133,14.4,10,-.2,-1.2],[140,17,11.6,-.4,-1.2],[147,20.4,12.8,-.4,-.9],[153,22.5,10.6,0,0],[158,13,8,0,.2],[160.5,7.4,6.6,0,.1]],23,y=>y<84?'tail1':y<126?'hips_skin':'torso_skin',core,rim,118);
 m.limb('tail2',[[...J3,6.6],[0,46,2.6,10.8],[-.8,61,-.6,15.4]],4,core,rim);m.limb('tail3',[[7,3,18,.8],[4.6,16,13,3.2],[...J3,6.8]],4,core,rim);m.limb('neck_skin',[[0,159,0,6.2],[0,166,-.3,5.6],[0,173,-.6,5.6]],2,core,rim);yoke(m,core,rim);
 for(const[y,rx,rz,t]of[[109,16,10.6,[3,0,-8]],[101,17.4,11.8,[3,0,9]]])m.ring('hips_skin',[.4,y,1.6],rx,12,1.5,light(WHITE,PALE),t,{rz,dz:1});
 const V=veil(.7);[[-13,-30,20],[4,8,12],[15,34,28]].forEach(([x,o,e],i)=>m.hang('gown'+(i+1),'hips',[[x,102,11],[x*1.25,84,19],[(x+o)*.62,62,27],[o,e+14,40]],t=>7+t*8,x*-1.4,4,V,(i+3)*3.1,{turn:5,gown:i+1}));
 // The disc of stars: arms of violet light with a thin gold line where they begin, well clear of her hips, and open in
 // front. That part only sways; the loose stars go all the way round
 const D=[0,95,0],R=62;m.bone('disc_tilt','hips',D,[17,0,-14]);m.bone('disc','disc_tilt',D);m.bone('disc_stars','disc_tilt',D);
 m.box('disc',[-R,95,-R],[2*R,0,2*R],crescent(R),{d:1.5*84/R});m.box('disc_stars',[-R,95.6,-R],[2*R,0,2*R],loose(R),{d:1.2*84/R});
 m.limbs('right',{S:[18,153,0],E:[40,137,-6],H:[52,163,-20],f:[.14,.94,-.3],p:[-.45,-.15,-.88],w:[7,5.5,4],k:1.3,core,rim});m.limbs('left',{S:[-18,153,0],E:[-40,132,-2],H:[-62,129,-18],f:[-.7,.22,-.66],p:[.15,.95,-.1],w:[7,5.5,4],k:1.3,core,rim});
 for(const[,n]of SIDES){for(const b of m.under('hand_'+n))if(!/^(extra_|light_|spark_|glow_|orb_)/.test(b.name))m.paint(b.name,lightHand);m.chains.push({bones:['drape_'+n],v:[[0,-20,5]],base:m.b('drape_'+n).rotation})}
 wound(m,'neck_skin',[[.6,169,-4],[-.2,163,-4.4]],1.3);wound(m,'torso_skin',[[-.2,163,-4.4],[1.2,157,-5],[.2,151,-6.6]],1.3);wound(m,'torso_skin',[[.6,141,-7.6],[-.4,134,-7],[1,128,-6.6]],.9);m.bone('wound','torso',[.4,147,-8.2]);m.star('wound',[.4,147,-8.2],15);
 // rays of unlike length that all lean one way, as if they turned; the tips of the long ones have broken off
 const always={},J=ray(WHITE,LILAC),TIP=()=>(f,W,H)=>f!='north'&&f!='south'?()=>CLEAR:(x,y)=>{const v=y/H,d=Math.abs(x-W/2)/(W/2);return d>(v<.3?v/.3:(1-v)/.7)?CLEAR:[...WHITE.map((q,i)=>q+(LILAC[i]-q)*v*.8),1]},head=[0,181,4];
 [[-6,58,10,1],[17,86,12,1],[37,44,12],[59,70,14,1],[80,36,18],[104,56,24,1],[131,38,30],[158,48,38],[-160,40,38],[-134,60,32,1],[-108,34,24],[-84,72,18,1],[-60,46,14],[-34,78,12,1]].forEach(([a,l,z,off],i)=>{const b='ray'+(i+1),at=(t,o)=>{const q=(a+o)/DEG;return add(head,[Math.sin(q)*l*t,Math.cos(q)*l*t,z*t*t])};m.bone(b,'head',head);
  m.strand(b,[at(.12,0),at(.5,3),at(off?.82:1,off?10:14)],t=>7.4-t*2,Math.abs(a)>90?0:-a*.2,2,J,i+1,0);if(off){const p=at(.87,12),q=at(1.08,19);m.ribbon(b,p,q,across(sub(q,p),a*-.2),3.4,TIP(),'strand')}
  always[b]={r:wave([0,0,3.4],1,i*.31),s:pulse(.05,1+i%3)}});
 m.orbit('ring2',[0,181,22],40,20,[93,0,0],[[.5,7],[1.7,11],[3.3,7],[5.1,11]]);m.orbit('ring3',[0,181,26],62,24,[97,0,-10],[],1.3);m.orbit('ring1',[1,99,0],74,24,[-9,0,17],[[.6,10],[3.1,10]],1.3);m.orbit('ring4',[3,48,4],36,13,[-14,0,-15],[[.6,10],[3.1,10]],1.3);
 m.head_({left:negative({glowCrack:1.2,base:-.02}),right:negative({glowCrack:1.2,base:-.02}),apart:2.1,swing:13,k:1.12,turn:[-4,0,2],skull:negative(),drop:c=>c.name!='face'});
 Object.assign(always,{disc:{r:wave([0,9,0],1)},disc_stars:{r:[[0,[0,0,0]],[L,[0,-180,0]]]},ring4:{r:[[0,[0,0,0]],[L,[0,0,-360]]]},wound:{s:pulse(.2,4)}});
 // she sinks onto her disc, which lies flat under her; what she has instead of legs runs out behind her along the ground
 const bow=(now,u,_,{set,R:R_,at,sc,m:q})=>{const k=ease(u);set(now,'disc_tilt',euler([3,0,-2]),k);for(const[b,from,to,y]of[['tail1',J1,J2,13],['tail2',J2,J3,8],['tail3',J3,[7,3,18],4]]){q.pose=now;const p=q.bones.find(x=>x.name==b),o=at(p.parent,from),v=sub(to,from),l=Math.hypot(...v),dy=Math.max(-.9,Math.min(.5,(y-o[1])/l)),h=Math.sqrt(1-dy*dy);set(now,b,turn(v,[(b=='tail3'?.5:b=='tail2'?.3:.1)*h,dy,h]),k)}
  for(let i=1;i<=14;i++)sc(now,'ray'+i,1-.45*k);(now.ring4_tilt??={}).p=[0,-14*u,0]};
 return m.done({always,bow,hips:-94,style:COSMOS})}

export const FORMS={veil:veilForm,cosmos:cosmosForm};
if(process.argv[1]?.endsWith('celophane_rig.mjs')){const want=process.argv.slice(2);for(const[n,f]of Object.entries(FORMS))if(!want.length||want.includes(n))f().write()}
