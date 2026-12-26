// Morwenna's last form (#393): the beast of the eclipse that was inside her, on the bones the game moves. The look is the
// one the owner chose from the sixth round (#354), "the gown": her wedding gown, burned into her. Her skirt, sleeves and veil
// hang in strips, each a bone or a chain of them.
// `node morwenna_beast.mjs` writes the finished files into the mod's assets and morwenna_beast.bbmodel beside the scripts.
// morwenna_beast_anims.mjs moves her. Model units, 16 to a block. She faces -z and +x is her right.
//
// Every bone stands along the axes of the world while she is at rest, so a turn of a bone is a turn away from this pose.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{hb}from'./morwenna_lib.mjs';import{geo,hair,thorn}from'./morwenna.mjs';
import{Frame,RIM,reach,add,sub,mul,cross,len,unit,lerp,hot,both}from'./morwenna_beast_ideas.mjs';
import{facet,tip,tone}from'./morwenna_beast2_ideas.mjs';import{Bride,face,metal,TEAR,BREAKS}from'./morwenna_beast4_ideas.mjs';
import{animate}from'./morwenna_beast_anims.mjs';
import{checkMovement}from'./morwenna_beast_checks.mjs';

const R=Math.PI/180,WHITE=[255,240,214],SILVER=[118,114,122],NONE=[0,0,0,0,0],noise=(w,h,r)=>[...Array(w*h)].map(()=>r()),flat=f=>f=='up'||f=='down';
export const side=s=>s>0?'right':'left';
/** How she stands. Points of the body, feet and hands; the limbs between them follow from their lengths. */
export const REST={hip:[0,34,9],waist:[0,40.4,7.4],chest:[.6,51.4,.8],head:[0,72.4,-9.6],turn:[-2,7,-12],foot:[[6,3,-9],[-6,3,7]],heel:[[0,4.4,4],[0,4.4,5]],leg:[18.6,18.6],pole:.16,
 hand:[[21,42.5,-17],[-24,48,-14]],arm:[[-.35,.5],[-.1,.5]],blade:[[[.3,-1,-.15],[-.7,-.1,-.75]],[[-.62,-.55,-.2],[.55,-.75,-.35]]]};
/** The strips of her skirt: at which angle from her front, and the name of the bone or the chain. */
export const SKIRT={short:[...['a','b','c'].flatMap((q,i)=>[1,-1].map(s=>[s*[50,88,130][i],`tier_${side(s)}_${q}`])),[180,'tier_back']],
 long:[...['a','b','c','d'].flatMap((q,i)=>[1,-1].map(s=>[s*[62,94,126,156][i],`skirt_${side(s)}_${q}`])),[180,'skirt_back']]};
/** How far the burning outline stands off the body. */
const EDGE=.6;
/** Texels of the patch that all outlines take their light from. */
const PATCH=[48,48];

/** The cloth of her gown, charred: deep folds, the row of old silver thread from the bride's hem, and below it a torn edge that
 * still burns. hem: how much of it is torn; thread: with the silver row. */
const dress=(hem=3,thread=1)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4),torn=[...Array(w)].map((_,x)=>hem?Math.floor(r()*hem*2+(x%5<2?hem:0)):0);
 return(x,y)=>{if(flat(f))return hem?NONE:[...tone(.2),0];const left=h-1-torn[x]-y;if(hem&&left<0)return NONE;if(hem&&left<1)return[...(g[y*w+x]>.6?RIM[1]:RIM[2]),1];if(hem&&(x==0||x==w-1))return[...sh(RIM[y>h*.6?2:3],y%13>10?.6:1),1];if(hem&&left<2)return[92,24,22,1];
  if(thread&&h>9&&h-y>>1==hem+5&&x%7<5)return[...sh(SILVER,.75+g[y*w+x]*.2),0];return[...sh(tone([.78,.42,.12,.3][((x>>1)+o)%4]),(y==0?1.3:1)*(.88+g[y*w+x]*.22)),0]}};
/** The bodice: closed up to the throat, two seams that follow the waist, and a lacing in front through which the fire shows. */
const bodice=(y0,lace=1)=>(f,w,h,r,c)=>{const base=dress(0,0)(f,w,h,r),g=noise(w,h,r);return(i,j)=>{if(f!='north'){const v=base(i,j);return f=='south'||flat(f)||j?v:[...sh(SILVER,.6),0]}
  const x=c.size[0]*(1-(i+.5)/w)-c.size[0]/2,a=Math.abs(x),y=y0+c.size[1]*(1-(j+.5)/h),n=g[j*w+i],z=((y/2.1)%1+1)%1,s=Math.abs(z*2-1);
  if(lace&&a<1.5){if(Math.abs(s-a/1.5)<.2)return[...sh(SILVER,.95),0];if(a<.95)return[...(a<.35?(n>.5?RIM[0]:RIM[1]):RIM[3]),1]}if(lace&&a<1.95)return[...sh(SILVER,a<1.7?.8:.5),0];
  const line=c.size[0]*.33+Math.abs(z-.5)*.2;if(Math.abs(a-line)<.22)return[126,34,32,1];const v=(x*x*.05+y*.55+Math.sin(a*1.7)*.6)%2.4;return Math.abs(v-1.2)<.16&&a>2.3?[...sh([86,64,70],.9+n*.3),0]:[...sh(tone(.42+(a<line?.2:0)),.88+n*.24),0]}};
/** What is left of her veil: thin dark gauze with holes burned into it. burn: how far the holes reach up. */
const gauze=(burn=.3,end=1)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*3),holes=[...Array(5)].map(()=>[r()*w,h*(1-r()*burn*1.6),1+r()*w*.17]),torn=[...Array(w)].map(()=>end?Math.floor(r()*h*.16):0);
 return(x,y)=>{if(flat(f))return NONE;const left=h-1-torn[x]-y;if(left<0)return NONE;if(end&&left<1)return[...RIM[2],1];if(burn)for(const[a,b,q]of holes){const d=Math.hypot(x+.5-a,(y+.5-b)*.7);if(d<q)return NONE;if(d<q+.7)return[...RIM[g[y*w+x]>.5?2:3],1]}
  const e=x==0||x==w-1;return[...sh([58,46,50],(e?1.35:[1,.72,.86][(x+o)%3])*(.9+g[y*w+x]*.16)),0]}};

class Beast extends Bride{
 constructor(id,seed){super(id,seed);this.rig={};Object.assign(this.m,{tw:512,th:512,tex:new Uint8ClampedArray(512*512*4),glow:new Uint8ClampedArray(512*512*4)});this.m.bones=[];this.bone('root',null,[0,0,0])}
 /** A bone at a point; what is built next belongs to it. */
 bone(name,parent,p){this.m.bone(name,parent,p);return this.on(name)}
 on(name){this.at=name;return this}
 box(f,c,s,mat,{hd=1,rim=0}={}){hb(this.m,this.at,f.at(...c),s,mat,{hd,rot:f.euler()});this.m.bones.find(b=>b.name==this.at).cubes.at(-1).rim=rim}
 drape(a,b,w,front,mat,hd=2){const f=Frame.along(b,a,front),l=len(sub(b,a));this.box(f,[0,l/2,0],[w,l,.8],mat,{hd})}
 /** Her hair on the head: a cap, partings, and the thin silver crown. The thorns are bones of their own. */
 locks(H){const p=(x,y,z)=>this.pt(H,x,y,z),head=this.at;
  this.part(H,0,7.8,4.5,9.4,10.6,5.2,hair,{rim:1});this.part(H,0,12.8,2.6,8.8,1.8,7.6,hair,{rim:1});
  both(s=>{this.part(H,s*2.5,11.9,-1.5,5.4,1.7,1,hair,{hd:3,rot:-s*19});this.part(H,s*4.5,11.1,.6,1.7,2.6,1.4,hair,{hd:3,rot:-s*9});this.part(H,s*5,6.4,4.4,1.7,12,2.6,hair,{rim:1,rot:s*2});
   const L=[[1,12.4],[1,10],[1,6.8],[1,4.6]].map(([,y],i)=>p(s*(4.7+(i==3?.25:0)),y-.3*i,2.4+i*.3));for(let i=1;i<4;i++)this.bar(L[i-1],L[i],.55,hair,{hd:3,d:.4});
   this.bone('thorns_'+side(s),head,p(s*3.8,9.4,4));
   for(const[i,[u,v,w]]of[[[8,18,3],[14,26,1],[13,33,2]],[[11,14,6],[20,20,8],[27,28,7]],[[12,9,6],[21,10,6],[29,15,6]]].entries()){
    const A=p(s*3.8,11-i*1.8,4),U=p(s*u[0]*.9,u[1]*.92,u[2]),V=p(s*v[0]*.86,v[1]*.82,v[2]),Z=p(s*w[0]*.84,w[1]*.79,w[2]);
    this.bar(A,U,2.3,hair,{d:1.8,rim:2});this.bar(U,V,1.6,thorn);this.bar(V,Z,1,tip,{hd:2});this.bar(U,add(U,H.dir([s*1.5,8-i*2,-2])),.9,tip,{hd:2});
    if(i==1){const l=s<0?10:7;this.bone('lantern_'+side(s),'thorns_'+side(s),V).lamp(V,l,.95);this.on('thorns_'+side(s));this.rig['lantern_'+side(s)]=[V,add(V,[0,-l-3,0])]}}
   this.on(head)});
  this.part(H,0,12.95,-1.1,8.6,.9,1,(f,w,h)=>x=>[...sh([122,119,127],f=='up'?1.15:x==0?1.1:.82),0]);
  for(const[x,h]of[[-3.4,3],[-1.8,5],[0,8],[1.8,5],[3.4,3]])this.bar(p(x,13.2,-1),p(x*1.22,13+h,-.6),.8,(f,w,h)=>x=>[...sh([122,119,127],f=='up'?1.15:x==0?1.1:.82),0],{hd:2});
  this.part(H,0,12.2,-2.05,.7,1.5,.6,()=>()=>[176,34,42,1],{hd:3})}
 /** The blade of one arm in two bones: the root in the palm, and from its middle on the blade. */
 scythe(p,c,n){const W=[3.6,5.8,7.4,8.2,8,6.8,4.8,2.2];this.bone('scythe_'+n,'hand_'+n,p[0]);
  for(let i=0;i<8;i++){if(i==4)this.bone(`scythe_${n}_blade`,'scythe_'+n,p[4]);const w=W[i],a=p[i],b=p[i+1],f=unit(sub(c,lerp(a,b,.5))),e=mul(f,w*.5+.3);
   this.bar(a,b,1.6,facet,{d:w,front:f,rim:2,over:.9});this.bar(add(a,e),add(b,e),.9,i>5?()=>()=>[...WHITE,1]:hot,{hd:1,d:1.4,front:f,over:.5});
   if(i<7){const o=mul(f,-w*.24);this.bar(add(a,o),add(b,o),2.8,facet,{d:w*.45,front:f,over:.8})}
   if(i==2||i==5){const q=add(lerp(a,b,.5),mul(f,-w*.4)),t=unit(sub(a,b));this.blade(q,add(add(q,mul(f,-6)),mul(t,5)),3.6,unit(cross(t,f)),{edge:1,point:.3})}}}
 /** Something that hangs from a bone in a chain, one bone for each piece between two points. draw(i, a, b) draws a piece. */
 chain(name,parent,p,draw){const n=p.length-1,names=n>1?p.slice(1).map((_,i)=>name+'_'+(i+1)):[name];names.forEach((b,i)=>{this.bone(b,i?names[i-1]:parent,p[i]);draw(i,p[i],p[i+1])});this.rig[names[0]]=p}
 /** One lock of her hair. */
 lock(name,parent,p,w){this.chain(name,parent,p,(i,a,b)=>i<p.length-2?this.bar(a,b,w,hair,{d:1.3,rim:2}):this.ribbon([a,b],[w*1.1,0],[0,0,-1],{edge:.4,tn:.3,full:1}))}
}

export function build(){const k=new Beast('morwenna_beast',61),J=REST,G=k.rig;k.cracks=[TEAR,...BREAKS];k.wild=1;
 const F=[0,0,-1],T=Frame.along(J.waist,J.chest,[0,-.2,-1]),L=len(sub(J.chest,J.waist)),C=T.move(0,L,0),H=new Frame(J.head).turn(...J.turn),ribs=T.at(0,4.6,0);
 // a model with this bone has all its light even: the outline burns alike on every side
 k.bone('even_glow','root',[0,0,0]);
 // ---- the narrow waist and the bodice, through whose lacing the fire shows
 k.bone('hips','root',J.hip).flesh(J.hip,J.waist,9.4,6.4,{n:1,front:F});
 const lace=(y,h,w,d,open=1)=>k.box(T,[0,y+h/2,0],[w,h,d],bodice(y,open),{hd:3,rim:2});
 k.blade(T.at(0,-.6,-3),T.at(0,-9,-4.4),7,F,{at:.2,root:.9,edge:.8,tn:.5});
 k.bone('waist','hips',J.waist);lace(-1.6,5.4,6.4,5.6);lace(3.4,5,8.2,6.2);
 k.bone('flinch_body','waist',ribs).bone('chest','flinch_body',ribs);lace(8,L-5.5,10.8,7);lace(L+2,2.6,11.4,6.2,0);
 both(s=>k.box(C.turn(0,0,-s*19),[s*5.4,3.6,.2],[7,2.4,5.6],dress(0,0),{hd:2,rim:1}));
 // ---- a long neck in the high collar of the gown, and the head. The bone look is turned by the game towards whom she hunts
 const nk=C.at(0,2,.6),nh=k.pt(H,0,4,4.6);k.bone('flinch','chest',nk).bone('neck','flinch',nk).bar(nk,nh,3.4,facet,{rim:2,front:F});
 {const N=Frame.along(nk,nh,F);k.box(N,[0,3.4,0],[5.4,4.6,5.4],bodice(0,0),{hd:3,rim:1});k.box(N,[0,5.8,0],[5.9,.7,5.9],metal,{hd:2})}
 k.bone('look','neck',nh).bone('head','look',nh);k.bone('throat','head',k.pt(H,0,5,-.35)).bone('jaw','head',k.pt(H,0,5.2,1)).on('head');
 head(k,H);
 // cloth from under her jaw down to the breast, so that no sky shows between the head and the collar. It turns with the
 // head, and two pieces of a standing collar beside it with the neck
 k.on('head').drape(k.pt(H,0,3,3),C.at(0,.6,-3.4),8.4,F,dress(0,0));
 k.on('neck');both(s=>k.drape(add(lerp(nk,nh,.86),[s*3.4,0,-1.6]),C.at(s*4.2,1.4,-2.2),4.6,[s*.7,0,-1],dress(0,0)));
 // ---- the veil down her back in three parts, full of burned holes, and one lock over her shoulder
 for(const[name,cols]of[['veil_right',[[5,21,4.6],[2.6,25,4.8]]],['veil_back',[[0,31,5]]],['veil_left',[[-5,19,4.6],[-2.6,27,4.8]]]]){const P=cols.map(([x,l,w])=>{const c=C.at(x*.62,6,6.6-Math.abs(x)*.3),d=C.at(x*1.05,2.5-l,9.6);return{x,w,p:[k.pt(H,x*.8,12.9,3),k.pt(H,x*1.12,8.5,8.4-Math.abs(x)*.25),c,lerp(c,d,.45),d]}}),way=x=>[x*.12,.2,1];
  k.on('head');for(const{x,w,p}of P)k.drape(p[0],p[1],w,[x*.12,1.2,1],gauze(0,0));
  // the bones run along the middle of the part
  const mid=P[0].p.slice(1).map((_,i)=>mul(P.reduce((s,q)=>add(s,q.p[i+1]),[0,0,0]),1/P.length));
  k.chain(name,'head',mid,i=>{for(const{x,w,p}of P)k.drape(p[i+1],p[i+2],w*[.9,1,1.08][i],way(x),gauze([.1,.2,.34][i],i==2?1:0))})}
 k.lock('hair_front','head',[k.pt(H,5,6,3.4),C.at(6,4,-4.4),C.at(5,-5,-6.5),C.at(4.4,-17,-5.6)],3);
 // ---- the skirt in two tiers as on the bride, a short one over the hips and a long one to the ground, open before the legs
 {const W=add(J.waist,[0,-.6,.6]),at=(th,r,drop)=>{const a=th*R;return[W[0]+Math.sin(a)*r,Math.max(1+Math.abs(th)%7*.08,W[1]-drop),W[2]-Math.cos(a)*r*.9]},out=th=>[Math.sin(th*R),.25,-Math.cos(th*R)];
  for(const[th,name]of SKIRT.short)k.chain(name,'hips',[at(th,3,0),at(th,9.4,12+Math.abs(th)%5)],(i,a,b)=>k.drape(a,b,8.4,out(th),dress(3,1)));
  for(const[th,name]of SKIRT.long){const b=Math.abs(th),e=J.waist[1]-4+b%9*.3,p=[at(th,8,9),at(th,12.6,9+(e-9)*.5),at(th,16.5+b*.02,e)];
   if(b>125){const l=b>170?22:b>150?17:11;p.push(add(p[2],[Math.sin(th*R)*l*.7,-.3,l]))}
   k.chain(name,'hips',p,(i,a,c)=>k.drape(a,c,10,i==2?[0,1,0]:out(th),i==0?dress(0,0):i==1?dress(b>125?0:5,b<=125):dress(6,1)))}}
 both(s=>{const n=side(s),i=s>0?0:1;
  // ---- long tapering legs, on the tips of her toes as in her dance
  const hp=add(J.hip,[s*3.6,-1,0]),foot=J.foot[i],[kn,an]=reach(hp,add(foot,J.heel[i]),...J.leg,[s*J.pole,.15,-1]),toe=unit([s*.12,-.75,-.62]),o=unit([s*.5,0,-.8]),ball=add(an,mul(toe,6.5)),end=add(ball,mul(unit([s*.1,-.5,-.85]),4.6)),mid=lerp(hp,kn,.45),calf=lerp(kn,an,.36);
  k.bone('thigh_'+n,'hips',hp).flesh(hp,mid,6.4,5.2,{n:1});k.bar(mid,kn,3.7,facet,{rim:2,d:4});k.blade(add(hp,add(mul(o,1.7),[s*.6,1.5,0])),add(kn,mul(o,1.6)),4.4,o,{bend:mul(o,.9),edge:.7,tn:.7});
  k.bone('shin_'+n,'thigh_'+n,kn).bar(kn,calf,3.6,facet,{rim:2,d:4});k.bar(calf,an,2.4,facet,{rim:2,d:2.6});k.seam(kn,sub(an,kn),3.9);k.blade(add(kn,add(mul(unit(sub(hp,kn)),2),mul(o,1.2))),add(an,mul(o,.7)),3.2,o,{bend:mul(o,.6),edge:.7,tn:.6});
  k.bone('foot_'+n,'shin_'+n,an).bar(an,ball,2.3,facet,{rim:2,d:2.6});k.bone('toes_'+n,'foot_'+n,ball).ribbon([ball,end],[3.4,0],[0,1,-.6],{fold:30,edge:.9,point:.35,hd:3,full:1});
  // ---- arms: sleeves down to the elbow and torn open there, black glass below
  const sh0=C.at(s*7.2,2.2,0),[e,h]=reach(sh0,J.hand[i],16,16,[s,...J.arm[i]]),g=Frame.along(h,add(h,J.blade[i][0]),J.blade[i][1]);
  k.bone('arm_'+n,'chest',sh0).bar(sh0,lerp(sh0,e,.86),4.3,dress(0,0),{rim:2,hd:2});k.bar(lerp(sh0,e,.74),add(e,mul(unit(sub(e,sh0)),1.4)),4.9,dress(2,0),{rim:2,hd:2});
  k.bone('forearm_'+n,'arm_'+n,e).flesh(e,h,3.6,2.6,{n:1});k.seam(e,unit(sub(h,e)),3.8);k.blade(add(e,[s*1.2,0,-.6]),add(h,[s*.8,0,-.6]),3.8,unit([s,.2,-.4]),{edge:.8,tn:.6});
  k.chain('sleeve_'+n,'forearm_'+n,[e,add(e,[s*.4,-11,1]),add(e,[s*.9,-23,.8])],q=>{for(const[t,l,w,z]of[[-.28,11,4.4,1],[-.04,19,5.4,1.4],[.16,23,5,.6],[.34,14,3.8,.2]]){const a=add(t<0?lerp(e,sh0,-t):lerp(e,h,t),[0,-1,z]),b=add(a,[s*1.2,-l,0]),long=l>15;
   if(long||!q)k.drape(q?lerp(a,b,.5):a,q||!long?b:lerp(a,b,.5),w,[s*.55,0,-1],dress(q||!long?5:0,0))}});
  const rad=22.5,b=g.move(0,2.6,0),p=[];for(let q=0;q<=8;q++){const a=(-28+q*19)*R;p.push(b.at(0,rad*(Math.sin(a)+.47),rad*(Math.cos(a)-Math.cos(28*R))))}
  k.bone('hand_'+n,'forearm_'+n,h).box(g,[0,1,0],[3.8,5,3.8],facet,{rim:1});k.scythe(p,b.at(0,rad*.47,-rad*Math.cos(28*R)),n);
  Object.assign(G,{['leg_'+n]:{hip:hp,knee:kn,ankle:an,ball,toe:end},['arm_'+n]:{shoulder:sh0,elbow:e,wrist:h,grip:g,blade:p}})});
 const m=k.m;Object.assign(G,{hips:J.hip,waist:J.waist,ribs,chest:C.o,neck:nk,head:nh,face:k.pt(H,0,7,0)});m.rig=G;
 for(const b of m.bones)for(const c of b.cubes)c.name=b.name;
 m.pack();outline(m);animate(m);return m}

/** Her head, whose lower half belongs to the jaw and whose sun to the throat. */
function head(k,H){const box=k.shard.bind(k),low=k.pt(H,0,3.2,0)[1];
 // the teeth know from their direction whether they stand in the jaw; the rest of the jaw from its place
 k.shard=(a,b,w,f)=>{k.on(b[1]>a[1]?'jaw':'head');box(a,b,w,f);k.on('head')};
 const bar=k.bar.bind(k),ribbon=k.ribbon.bind(k),part=k.part.bind(k),locks=k.locks.bind(k);let inner=0;
 k.locks=(...a)=>{inner=1;locks(...a);inner=0};
 const moved=(name,fn)=>inner||k.at!='head'?fn():(k.on(name),fn(),k.on('head'));
 k.bar=(a,b,w,mat,o={})=>moved(mat==facet?'jaw':'head',()=>bar(a,b,w,mat,o));
 k.ribbon=(p,...o)=>moved('jaw',()=>ribbon(p,...o));
 k.part=(F,x,y,z,w,h,d,mat,o={})=>moved(!inner&&w==8.2&&d==1?'throat':!inner&&w==6.6?'jaw':'head',()=>part(F,x,y,z,w,h,d,mat,o));
 face(k,H,null,5,.3,{});for(const n of['shard','bar','ribbon','part','locks'])delete k[n]}

/** The burning outline: each black box once more, a little larger and turned inside out, so that only its far side is seen.
 * The game draws light without the backs of faces, which is all it takes. They share one patch of texture. */
function outline(m){const r=m.r,[W,H]=PATCH,y0=m.used;if(y0+H>m.th)throw Error('no room for the outline');m.used+=H;
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const g=r(),i=((y0+y)*m.tw+x)*4,c=[...RIM[g>.86?0:g>.5?1:g>.14?2:3],255];m.tex.set(c,i);m.glow.set(c,i)}
 m.shells=m.bones.flatMap(b=>b.cubes.filter(c=>c.rim).map(c=>{const q=c.inflate+EDGE,from=c.from.map(v=>v-q),size=c.size.map(v=>v+2*q),[w,h,d]=size;
  const uv=Object.fromEntries(Object.entries({north:[w,h],south:[w,h],east:[d,h],west:[d,h],up:[w,d],down:[w,d]}).filter(([f])=>c.rim!=2||!flat(f)).map(([f,s])=>{const[u,v]=s.map((t,i)=>Math.max(1,Math.min([W,H][i],Math.round(t/1.5))));return[f,[Math.floor(r()*(W-u+1)),y0+Math.floor(r()*(H-v+1)),u,v]]}));
  return{bone:b.name,from,size,pivot:c.pivot,rot:c.rotation,uv}}));
 const own=m.geo.bind(m);m.geo=()=>{const o=own(),n=v=>+v.toFixed(3)+0;for(const s of m.shells)o['minecraft:geometry'][0].bones.find(b=>b.name==s.bone).cubes.push(
  // a negative width turns a box inside out
  {origin:[n(-s.from[0]),n(s.from[1]),n(s.from[2])],size:[n(-s.size[0]),n(s.size[1]),n(s.size[2])],pivot:[n(-s.pivot[0]),n(s.pivot[1]),n(s.pivot[2])],rotation:[n(-s.rot[0]),n(-s.rot[1]),n(s.rot[2])],uv:Object.fromEntries(Object.entries(s.uv).map(([f,[x,y,w,h]])=>[f,{uv:[x,y],uv_size:[w,h]}]))});return o};
 const quads=m.quads.bind(m);m.quads=()=>{const out=quads(),keep=m.bones;
  // drawn as plain boxes on the same bones, then wound the other way round
  m.bones=keep.map(b=>({...b,cubes:m.shells.filter(s=>s.bone==b.name).map(s=>({from:s.from,size:s.size,pivot:s.pivot,rotation:s.rot,inflate:0,uv:[0,0],vis:1,hd:1,shell:s}))}));const box=quads();m.bones=keep;
  const list=m.bones.flatMap(b=>m.shells.filter(s=>s.bone==b.name)),names=['north','east','west','south','up','down'];
  box.forEach((q,i)=>{const uv=list[Math.floor(i/6)].uv[names[i%6]];if(uv)out.push({p:[q.p[1],q.p[0],q.p[3],q.p[2]],n:q.n.map(v=>-v),uv,b:q.b})});return out};
 const bb=m.bbmodel.bind(m);m.bbmodel=()=>{const o=bb();const find=(l,n)=>{for(const q of l){if(typeof q=='string')continue;if(q.name==n)return q;const r=find(q.children,n);if(r)return r}};
  m.shells.forEach((s,i)=>{const uuid=`00000000-0000-4000-a000-${String(i).padStart(12,'0')}`,[x,y,z]=s.from,[w,h,d]=s.size;o.elements.push({name:'outline',box_uv:false,type:'cube',uuid,from:[x+w,y,z],to:[x,y+h,z+d],autouv:0,origin:s.pivot,rotation:s.rot,faces:Object.fromEntries(Object.entries(s.uv).map(([f,[a,b,c,e]])=>[f,{uv:[a,b,a+c,b+e],texture:0}]))});find(o.outliner,s.bone).children.push(uuid)});return o}}

if(process.argv[1]&&import.meta.url==pathToFileURL(process.argv[1]).href){
 const m=build(),assets=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname,w=(f,d)=>fs.writeFileSync(assets+f,typeof d=='string'?d+'\n':d);
 checkMovement(m);
 w('geo/entity/morwenna_beast.geo.json',JSON.stringify(geo(m,14,10)));w('animations/entity/morwenna_beast.animation.json',JSON.stringify(m.gecko()));
 w('textures/entity/morwenna_beast.png',png(m.tw,m.th,m.tex));w('textures/entity/morwenna_beast_glowmask.png',png(m.tw,m.th,m.glow));
 fs.writeFileSync(new URL('../morwenna_beast.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'outlines',m.shells.length,'bones',m.bones.length,'rows',m.used)}
