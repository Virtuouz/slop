// Morwenna's last form (#393): the beast of the eclipse that was inside her, on the bones the game moves. The look is the
// one the owner chose in the sixth round (#354), "the hands": the scythes grew out of the arms of a woman.
// `node morwenna_beast.mjs` writes the finished files into the mod's assets and morwenna_beast.bbmodel beside the scripts.
// morwenna_beast_anims.mjs moves her. Model units, 16 to a block. She faces -z and +x is her right.
//
// Every bone stands along the axes of the world while she is at rest, so a turn of a bone is a turn away from this pose.
import fs from'node:fs';import{pathToFileURL}from'node:url';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{hb}from'./morwenna_lib.mjs';import{geo,hair,thorn}from'./morwenna.mjs';
import{Frame,RIM,reach,add,sub,mul,cross,len,unit,lerp,hot,ember,both}from'./morwenna_beast_ideas.mjs';
import{facet,tip}from'./morwenna_beast2_ideas.mjs';import{Bride,face,TEAR,BREAKS}from'./morwenna_beast4_ideas.mjs';
import{animate}from'./morwenna_beast_anims.mjs';

const R=Math.PI/180,WHITE=[255,240,214],NONE=[0,0,0,0,0],noise=(w,h,r)=>[...Array(w*h)].map(()=>r()),flat=f=>f=='up'||f=='down';
export const side=s=>s>0?'right':'left';
/** How she stands. Points of the body, feet and hands; the limbs between them follow from their lengths. */
export const REST={hip:[0,34,9],waist:[0,40.4,7.4],chest:[.6,51.4,.8],head:[0,72.4,-9.6],turn:[-2,7,-12],foot:[[6,3,-9],[-6,3,7]],heel:[[0,4.4,4],[0,4.4,5]],leg:[18.6,18.6],pole:.16,
 hand:[[21,42.5,-17],[-24,48,-14]],arm:[[-.35,.5],[-.1,.5]],blade:[[[.3,-1,-.15],[-.7,-.1,-.75]],[[-.62,-.55,-.2],[.55,-.75,-.35]]]};
/** How far the burning outline stands off the body. */
const EDGE=.6;
/** Texels of the patch that all outlines take their light from. */
const PATCH=[48,48];

/** Her skin, the same charcoal as her face, with cracks that lead to the blade. burn 0 to 1. */
const skin=(burn=.3)=>(f,w,h,r)=>{const g=noise(w,h,r),a=r()*w,s=(r()-.5)*.9,on=r()<burn;return(x,y)=>{const d=Math.abs(x+.5-a-s*(y-h/2)-Math.sin(y*.9)*.7);if(on&&h>5&&!flat(f)&&d<.55)return[...RIM[g[y*w+x]>.4?0:1],1];
 const k=(f=='north'||f=='up'?1:.84)*(.93+g[y*w+x]*.1);return[...sh([102,84,90],k),1]}};
/** What is left of her gown at the hips: charred strips with a torn edge that still burns. */
const rag=(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4),torn=[...Array(w)].map((_,x)=>Math.floor(r()*10+(x%5<2?5:0)));
 return(x,y)=>{if(flat(f))return[20,14,18,0];const left=h-1-torn[x]-y;if(left<0)return NONE;if(left<1)return[...(g[y*w+x]>.6?RIM[1]:RIM[2]),1];if(x==0||x==w-1)return[...sh(RIM[y>h*.6?2:3],y%13>10?.6:1),1];if(left<2)return[92,24,22,1];
  return[...sh(mix([9,7,10],[66,49,56],[.78,.42,.12,.3][((x>>1)+o)%4]),(y==0?1.3:1)*(.88+g[y*w+x]*.22)),0]}};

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
 /** Her hand at the root of the blade. f: at the wrist, y towards the fingers, x out of the back of the hand. On her right
  * the blade tears out of the palm; on her left the fingers have grown into its back. */
 herHand(f,s,path){const n=side(s),rings=()=>()=>[176,172,182,0];this.bar(f.at(0,-1,0),f.at(0,4.6,0),4.6,skin(.6),{d:1.9,front:f.x,hd:2});this.box(f,[0,4.6,0],[2.8,.8,3.2],ember);this.rig['fold_'+n]=f.z;
  const finger=(name,a,b,c,w,ring)=>{this.bone(name,'hand_'+n,a).bar(a,b,w,skin(0),{hd:2,d:w,front:f.x});if(ring)this.box(Frame.along(a,b,f.x),[0,len(sub(b,a))*.5,0],[1.7,.8,1.7],rings,{hd:2});
   this.bone(name+'_tip',name,b).bar(b,c,w*.8,skin(s<0&&name!='thumb_left'?1:0),{hd:2,d:w*.82,front:f.x});this.on('hand_'+n)};
  [-1.65,-.55,.55,1.65].forEach((q,i)=>{const l=[6,7.4,7,5.2][i],a=f.at(.3,4.2,q);let b,c;
   if(s<0){const u=lerp(path[0],path[1],.75),e=lerp(path[1],path[2],i*.25);b=add(u,f.dir([1.5,0,q*1.15]));c=add(e,f.dir([1.1,0,q*1.3]))}
   else{b=f.at(2.2,4.2+l*.42,q*1.9);c=f.at(3.6+(i%2),4.2+l*.82,q*2.7)}
   finger(`finger_${n}_${i+1}`,a,b,c,1.15,i==2&&s>0)});
  finger('thumb_'+n,f.at(.2,1.2,-2.2),f.at(1.2,4.4,-4.4),f.at(1.8,6.8,-4.6),1.2)}
 /** Hair along points, one bone for each piece. */
 strand(names,parent,all){const pts=all[0].p;names.forEach((n,i)=>{this.bone(n,i?names[i-1]:parent,pts[i]);for(const{p,w}of all)i<names.length-1?this.bar(p[i],p[i+1],w,hair,{d:1.3,rim:2}):this.ribbon([p[i],p[i+1]],[w*1.1,0],[0,0,p[i+1][2]>REST.waist[2]?1:-1],{edge:.4,tn:.3,full:1})});this.rig[names[0]]=pts}
}

export function build(){const k=new Beast('morwenna_beast',61),J=REST,G=k.rig;k.cracks=[TEAR,...BREAKS];k.wild=1;
 const F=[0,0,-1],T=Frame.along(J.waist,J.chest,[0,-.2,-1]),L=len(sub(J.chest,J.waist)),C=T.move(0,L,0),H=new Frame(J.head).turn(...J.turn),ribs=T.at(0,4.6,0);
 // a model with this bone has all its light even: the outline burns alike on every side
 k.bone('even_glow','root',[0,0,0]);
 // ---- the narrow waist and the fitted body, with the cleft of light down the breast
 k.bone('hips','root',J.hip).flesh(J.hip,J.waist,9.4,6.4,{n:1,front:F});
 k.bone('waist','hips',J.waist).flesh(T.at(0,-.5,0),T.at(0,6,0),6.2,8,{n:1,k:.85,front:F});
 k.bone('flinch_body','waist',ribs).bone('chest','flinch_body',ribs).flesh(T.at(0,5,0),C.at(0,3.4,0),10.4,10.8,{n:1,k:.66,front:F});
 both(s=>{k.blade(C.at(s*5.4,3.6,-3.2),T.at(s*1,-2.5,-3.4),6.4,T.dir([s*.35,.1,-1]),{bend:T.dir([s*.9,0,-1.3]),edge:.6,tn:.7});k.blade(C.at(s*5.6,2.4,1.6),T.at(s*3,-3,1.6),6,T.dir([s,0,.3]),{bend:T.dir([s*.8,0,0]),edge:.4,tn:.5});k.box(C.turn(0,0,-s*21),[s*5.2,3.6,.2],[6.6,2.2,4.8],facet,{hd:2,rim:1})});
 const cr=[C.at(.5,2,-4.9),C.at(-.6,-2.4,-5.3),C.at(.4,-6,-4.9),C.at(0,-10,-4)];for(let i=1;i<4;i++)k.bar(cr[i-1],cr[i],.9-i*.12,i==1?()=>()=>[...WHITE,1]:hot,{hd:2,d:.6});
 // ---- a long bare neck, and the head. The bone look is turned by the game towards whom she hunts
 const nk=C.at(0,2,.6),nh=k.pt(H,0,4,4.6);k.bone('flinch','chest',nk).bone('neck','flinch',nk).bar(nk,nh,3.4,skin(1),{hd:2,rim:2,front:F});
 k.bone('look','neck',nh).bone('head','look',nh);k.bone('throat','head',k.pt(H,0,5,-.35)).bone('jaw','head',k.pt(H,0,5.2,1)).on('head');
 head(k,H);
 // ---- long loose hair: down her back to the knees, and over one shoulder
 const down=(x,l,w)=>({w,p:[k.pt(H,x*.8,6,6.4),C.at(x*1.25,1,7),C.at(x*1.4+Math.sin(l)*1.1,1-l*.42,8.6),C.at(x*1.55,1-l*.76,9),C.at(x*1.4,1-l*1.12,8.4)]}),chain=(n,c)=>[...Array(c)].map((_,i)=>n+'_'+(i+1));
 k.strand(chain('hair_right',4),'head',[down(3.4,27,3.4),down(.8,34,3.8)]);k.strand(chain('hair_left',4),'head',[down(-4.8,22,3.4),down(-2.2,31,3.8)]);
 k.strand(chain('hair_front',3),'head',[[5.4,3.4,0],[4,5.4,-6]].map(([x,z,l])=>({w:3,p:[k.pt(H,5,6,3.4),C.at(x+1,4,-4.4),C.at(x,-5,-6-z*.1),C.at(x-.6,-14+l,-5.6)]})));
 both(s=>{const n=side(s),i=s>0?0:1;
  // ---- the rags at her hips
  for(const[name,x,z,l]of[['cloth_',5,0,13],['cloth_back_',2.6,5,25]]){const a=add(J.hip,[s*x,2,z]),b=add(a,[s*2.2,-l,z*.5]);k.bone(name+n,'hips',a).drape(a,b,4.6,[s,0,z*.25],rag);G[name+n]=[a,b]}
  // ---- long tapering legs, on the tips of her toes as in her dance
  const hp=add(J.hip,[s*3.6,-1,0]),foot=J.foot[i],[kn,an]=reach(hp,add(foot,J.heel[i]),...J.leg,[s*J.pole,.15,-1]),toe=unit([s*.12,-.75,-.62]),o=unit([s*.5,0,-.8]),ball=add(an,mul(toe,6.5)),end=add(ball,mul(unit([s*.1,-.5,-.85]),4.6)),mid=lerp(hp,kn,.45),calf=lerp(kn,an,.36);
  k.bone('thigh_'+n,'hips',hp).flesh(hp,mid,6.4,5.2,{n:1});k.bar(mid,kn,3.7,facet,{rim:2,d:4});k.blade(add(hp,add(mul(o,1.7),[s*.6,1.5,0])),add(kn,mul(o,1.6)),4.4,o,{bend:mul(o,.9),edge:.7,tn:.7});
  k.bone('shin_'+n,'thigh_'+n,kn).bar(kn,calf,3.6,facet,{rim:2,d:4});k.bar(calf,an,2.4,facet,{rim:2,d:2.6});k.seam(kn,sub(an,kn),3.9);k.blade(add(kn,add(mul(unit(sub(hp,kn)),2),mul(o,1.2))),add(an,mul(o,.7)),3.2,o,{bend:mul(o,.6),edge:.7,tn:.6});
  k.bone('foot_'+n,'shin_'+n,an).bar(an,ball,2.3,facet,{rim:2,d:2.6});k.bone('toes_'+n,'foot_'+n,ball).ribbon([ball,end],[3.4,0],[0,1,-.6],{fold:30,edge:.9,point:.35,hd:3,full:1});
  // ---- arms: black above, her own skin from the elbow down
  const sh0=C.at(s*7.2,2.2,0),[e,h]=reach(sh0,J.hand[i],16,16,[s,...J.arm[i]]),g=Frame.along(h,add(h,J.blade[i][0]),J.blade[i][1]);
  k.bone('arm_'+n,'chest',sh0).flesh(sh0,e,4.4,3.2,{n:1});k.blade(add(sh0,[s*1.2,1,0]),add(e,[s*1,0,-.4]),4,unit([s,.2,-.3]),{edge:.7,tn:.6});
  k.bone('forearm_'+n,'arm_'+n,e).bar(e,lerp(e,h,.55),3.2,skin(.6),{hd:2,d:2.9});k.bar(lerp(e,h,.5),h,2.5,skin(1),{hd:2,d:2.2});
  const rad=22.5,b=g.move(0,2.6,0),p=[];for(let q=0;q<=8;q++){const a=(-28+q*19)*R;p.push(b.at(0,rad*(Math.sin(a)+.47),rad*(Math.cos(a)-Math.cos(28*R))))}
  k.bone('hand_'+n,'forearm_'+n,h);const f=g.x[2]<0?1:-1;k.herHand(new Frame(g.at(f*1.1,-.6,0),mul(g.x,f),g.y,mul(g.z,f)),s,p);k.scythe(p,b.at(0,rad*.47,-rad*Math.cos(28*R)),n);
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
 w('geo/entity/morwenna_beast.geo.json',JSON.stringify(geo(m,14,10)));w('animations/entity/morwenna_beast.animation.json',JSON.stringify(m.gecko()));
 w('textures/entity/morwenna_beast.png',png(m.tw,m.th,m.tex));w('textures/entity/morwenna_beast_glowmask.png',png(m.tw,m.th,m.glow));
 fs.writeFileSync(new URL('../morwenna_beast.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'outlines',m.shells.length,'bones',m.bones.length,'rows',m.used)}
