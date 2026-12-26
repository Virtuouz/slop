// Three drafts for the beast of the eclipse that is left when Morwenna has died as herself (#354). Drafts for pictures,
// not game models: each is built from joints, so that a pose is a second set of joints with limbs of the same length.
// node morwenna_beast_sheet.mjs <dir> draws them.
import{Model,sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';
import{hb}from'./morwenna_lib.mjs';import{silver,thorn}from'./morwenna.mjs';

// ---- vectors and frames. A frame is an origin and three axes; its front is -z, as for every boss.
const R=Math.PI/180;
export const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
export const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1)),lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
export class Frame{
 constructor(o,x=[1,0,0],y=[0,1,0],z=[0,0,1]){Object.assign(this,{o,x,y,z})}
 dir(v){return add(add(mul(this.x,v[0]),mul(this.y,v[1])),mul(this.z,v[2]))}
 at(...v){return add(this.o,this.dir(v))}
 move(...v){return new Frame(this.at(...v),this.x,this.y,this.z)}
 /** Turned about its own axes: first z, then y, then x innermost, like a bone. */
 turn(a=0,b=0,c=0){const[ca,sa,cb,sb,cc,sc]=[a,b,c].flatMap(v=>[Math.cos(v*R),Math.sin(v*R)]);
  return new Frame(this.o,this.dir([cc*cb,sc*cb,-sb]),this.dir([cc*sb*sa-sc*ca,sc*sb*sa+cc*ca,cb*sa]),this.dir([cc*sb*ca+sc*sa,sc*sb*ca-cc*sa,cb*ca]))}
 euler(){const{x,y,z}=this;return[Math.atan2(y[2],z[2])/R,-Math.asin(Math.max(-1,Math.min(1,x[2])))/R,Math.atan2(x[1],x[0])/R]}
 /** y runs from a to b, and the front looks towards the hint as far as it can. */
 static along(a,b,front=[0,0,-1]){const y=unit(sub(b,a));let f=sub(front,mul(y,dot(front,y)));if(len(f)<.01)f=sub([0,1,.1],mul(y,dot([0,1,.1],y)));const z=mul(unit(f),-1);return new Frame(a,cross(y,z),y,z)}}
/** The middle joint of a limb of two parts with fixed lengths, bent towards the pole. Too far a goal is brought closer. */
export function reach(a,goal,l1,l2,pole){let d=len(sub(goal,a));const y=unit(sub(goal,a));d=Math.min(d,(l1+l2)*.995);const end=add(a,mul(y,d)),k=(l1*l1-l2*l2+d*d)/(2*d),h=Math.sqrt(Math.max(0,l1*l1-k*k));
 const p=sub(pole,mul(y,dot(pole,y)));return[add(add(a,mul(y,k)),mul(unit(p),h)),end]}

// ---- materials
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r()),NONE=[0,0,0,0,0],flat=f=>f=='up'||f=='down';
/** The rim of her sun, from the hot inner edge outward. */
export const RIM=[[255,176,120],[250,104,62],[222,64,44],[158,28,24]];
/** Eclipse: black as the disk, in long strands like her hair and veil, with a few cracks through which the sun shows. */
export const night=(cracks=.35)=>(f,w,h,r)=>{const g=noise(w,h,r),col=[...Array(w)].map(()=>r()),lit=new Set();
 if(!flat(f)&&w>3&&h>6&&r()<cracks){let x=1+Math.floor(r()*(w-2)),y=Math.floor(r()*h*.4);const n=4+r()*h*.5;for(let i=0;i<n&&y<h;i++){lit.add(y*w+x);y++;if(r()<.45)x=Math.max(0,Math.min(w-1,x+(r()<.5?-1:1)))}}
 return(x,y)=>{const i=y*w+x;if(lit.has(i))return[...(g[i]>.6?RIM[1]:g[i]>.25?RIM[2]:RIM[3]),1];
  let c=mix([9,6,8],[24,16,20],col[x]);if((y+Math.floor(col[x]*7))%7==0)c=sh(c,1.7);if(g[i]>.93)c=[44,27,30];if(lit.has(i-1)||lit.has(i+1))c=[58,16,14];return[...c,0]}};
/** Old bone worn outside: a groove along it, pale worn ends, stains and hairline cracks. */
const bone=(f,w,h,r)=>{const g=noise(w,h,r),off=Math.floor(r()*5),cr=r()<.5?Math.floor(r()*h):-9;return(x,y)=>{const t=h>1?y/(h-1):.5,end=Math.abs(t-.5)*2;let c=mix([176,160,128],[206,194,164],end**3);c=mix(c,[122,104,80],g[y*w+x]*.55);
 if(w>2&&x==w>>1&&end<.8)c=sh(c,.6);if(w>2&&!flat(f)&&x==w-1&&(y+off)%7>1)return[118,52,36,1];if(w>1&&x==w-1)c=sh(c,.66);if(x==0&&w>1)c=sh(c,1.12);if((y+off)%6==5&&g[y*w+x]>.35)c=sh(c,.62);if(Math.abs(y-cr-(x%2))<.5)c=[52,38,32];if(f=='down')c=sh(c,.6);return[...c,0]}};
/** A tooth or claw: dark at the root, old silver at the point, which is where y starts. */
const claw=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const t=h>1?y/(h-1):0;let c=mix([222,220,218],[96,84,76],Math.min(1,t*1.1));c=sh(c,.85+g[y*w+x]*.25);if(w>1&&x==w-1)c=sh(c,.7);return[...c,0]}};
/** Her veil and gown, torn to strips: folds, a silver thread, a burning hem with holes. y runs down the strip. */
export const veil=(up=0)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4),torn=[...Array(w)].map(()=>Math.floor(r()*Math.min(8,h*.4)));return(x,j)=>{const y=up?h-1-j:j;if(f==(up?'up':'down'))return NONE;if(flat(f))return[20,13,18,0];const e=h-1-torn[x]-y;if(e<0)return NONE;
 if(e==0)return[...RIM[g[j*w+x]>.5?2:3],1];if(e==1&&g[j*w+x]>.6)return[...RIM[3],1];if(h>8&&y==Math.floor(h*.55)&&x%3!=1)return[132,128,132,0];if((x==0||x==w-1)&&g[j*w+x]>.62)return[112,22,24,1];
 return[...sh([[34,25,31],[20,13,18],[12,8,11],[26,18,24]][(x+o)%4],.8+g[j*w+x]*.4),0]}};
/** A slat of the sun that has grown on her: black, with the corona burning along the outer edge (the top). */
const slat=(f,w,h,r)=>{const n=night(.5)(f,w,h,r),g=noise(w,h,r),top=[...Array(w)].map((_,i)=>Math.floor(r()*2.6));return(x,y)=>{const d=y-top[x];if(d<0)return f=='up'?[...RIM[1],1]:NONE;if(d<1)return[...RIM[g[y*w+x]>.5?1:0],1];if(d<2)return[...RIM[2],1];if(d<3&&g[y*w+x]>.5)return[...RIM[3],1];return n(x,y)}};
export const hot=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...(g[y*w+x]>.75?RIM[1]:g[y*w+x]>.2?[255,214,160]:[255,238,208]),1]};
export const ember=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...(g[y*w+x]>.6?RIM[1]:g[y*w+x]>.25?RIM[2]:RIM[3]),1]};
/** A streamer of the corona: a thin tongue that frays towards its end (the top). Seen from both flat sides only. */
export const streamer=(f,w,h,r)=>{const g=noise(w,h,r),bend=r()*6;return(x,y)=>{if(f!='north'&&f!='south')return NONE;const up=1-y/h,mid=(w-1)/2+Math.sin(up*3+bend)*w*.16,d=Math.abs(x-mid),half=w*.5*(1-up)**.8;if(d>half||(up>.55&&g[y*w+x]<up-.45))return NONE;
 return[...(up<.2?RIM[0]:up<.5?RIM[1]:up<.75?RIM[2]:RIM[3]),1]}};

// ---- a kit that places boxes by frames. rim: the box belongs to the black body and gets the burning outline.
export class Kit{
 constructor(id,seed){this.m=new Model(id,1024,1024,seed);this.m.bone('root',null,[0,0,0])}
 box(f,c,s,mat,{hd=1,rim=0}={}){hb(this.m,'root',f.at(...c),s,mat,{hd,rot:f.euler()});this.m.bones[0].cubes.at(-1).rim=rim}
 bar(a,b,w,mat,{d=w,front,hd=1,rim=0,over=.3}={}){const f=Frame.along(a,b,front),l=len(sub(b,a));this.box(f,[0,l/2,0],[w,l+over*2,d],mat,{hd,rim});return f}
 /** Black flesh that tapers from w0 to w1, in n parts. */
 flesh(a,b,w0,w1,{n=2,k=1,front,mat=night()}={}){for(let i=0;i<n;i++){const w=w0+(w1-w0)*(i+.5)/n;this.bar(lerp(a,b,i/n),lerp(a,b,(i+1)/n),w,mat,{d:w*k,front,rim:2})}}
 /** A long bone lying over a limb: thin shaft and thick ends, held off the flesh by out. */
 long(a,b,w,out,{front}={}){const p=add(a,out),q=add(b,out),l=len(sub(q,p));this.bar(p,q,w,bone,{hd:2,front});for(const[e,t,s]of[[p,q,1.6],[q,p,1.45]]){const u=unit(sub(t,e));this.bar(add(e,mul(u,-.6)),add(e,mul(u,Math.min(2.6,l*.18))),w*s,bone,{hd:2,front})}}
 /** Ribs around a body from a to b, open towards the belly. rx, rz: how far out; from the back at 0 to 180 below. */
 ribs(a,b,n,rx,rz,{front,sweep=5,to=t=>150,w=1.7,skip=[]}={}){const f=Frame.along(a,b,front),l=len(sub(b,a));
  for(let i=0;i<n;i++)for(const s of[-1,1]){if(skip.includes(i*s))continue;const t=n>1?i/(n-1):0,end=to(t)-(s>0?i*7%11:i*5%13),pts=[];for(let k=0;k<=4;k++){const g=8+(end-8)*k/4;pts.push(f.at(s*Math.sin(g*R)*rx(t),t*l-sweep*Math.sin(k/4*2.4),Math.cos(g*R)*rz(t)))}
   for(let k=0;k<4;k++)this.bar(pts[k],pts[k+1],w*(k==3?.75:1),k==3?claw:bone,{hd:2,front:f.dir([0,1,0]),d:w*1.3})}}
 /** Vertebrae along a line of points, each with a spine that leans back. up: which way the spines point. */
 spine(pts,gap,up,{size=3,tall=()=>5,lean=.5}={}){let left=0,i=0;for(let k=1;k<pts.length;k++){const a=pts[k-1],b=pts[k],l=len(sub(b,a)),u=unit(sub(b,a));for(let t=left;t<l;t+=gap){const p=add(a,mul(u,t)),n=unit(sub(up(p),mul(u,dot(up(p),u)))),f=Frame.along(p,add(p,u),mul(n,-1)),z=typeof size=='function'?size(i):size;
   this.box(f,[0,0,0],[z,gap*.62,z],bone,{hd:2});for(const s of[-1,1])this.box(f,[s*z*.75,0,-.2],[z*.7,1.1,1.1],bone,{hd:2});const h=tall(i);if(h>0)this.bar(add(p,mul(n,z*.4)),add(add(p,mul(n,h)),mul(u,h*lean)),1.3,i%3==1?bone:claw,{hd:2});i++}left=(left-l)%gap;if(left<0)left+=gap}}
 /** One of her long hands, grown. f: at the wrist, y towards the fingers, the palm looks along the front. curl in degrees. */
 hand(f,s,L,{curl=[10,25,30],spread=9,w=1.7,palm=7,glove=1,thumb=1}={}){const P=L*.42;
  this.box(f,[0,P/2,0],[palm,P,palm*.38],night(.6),{rim:1});this.box(f,[0,-.4,0],[palm*.62,2.4,palm*.52],bone,{hd:2});
  let far;const finger=(o,a,k,c)=>{let g=o;const ls=[.42,.33,.3].map(v=>v*L*k);for(let i=0;i<3;i++){g=g.turn(c[i]*a,0,0);const e=g.move(0,ls[i],0),t=w*(1-.13*i);
    this.bar(g.o,e.o,i==2?t*.8:t,i==2?claw:night(0),{rim:i<2?2:0,front:mul(g.z,-1),hd:i==2?2:1});
    if(glove&&i<2){const z=mul(g.z,t*.5+.55);this.bar(add(g.o,z),add(e.o,z),t*.72,bone,{hd:2,front:mul(g.z,-1),d:1})}
    this.box(g,[0,0,.5],[t*1.15,1.5,t*1.15],bone,{hd:2});g=e}return g.o};
  [-1.5,-.5,.5,1.5].forEach((i,n)=>{const x=i*palm*.27;if(glove)this.bar(f.at(x*.55,0,palm*.24),f.at(x,P,palm*.24),1.3,bone,{hd:2,front:f.dir([0,0,-1])});const e=finger(f.move(x,P,0).turn(0,0,-i*spread),1+(n%2?.12:-.05),[.86,1.04,1,.8][n],curl);if(n==1)far=e});
  if(thumb)finger(f.move(-s*palm*.45,P*.35,0).turn(0,-s*30,s*48),.8,.62,curl.map(v=>v*.8));return far}
 /** A ball of slices, like everything round in this world. */
 ball(c,r,mat,{n=8,rim=1}={}){for(let i=0;i<n;i++){const y=(i+.5)/n*2-1,q=Math.sqrt(1-y*y)*r,h=2*r/n,f=new Frame(c);for(const[a,b]of[[1,.42],[.8,.76],[.42,1]])this.box(f,[0,y*r,0],[2*q*a,h,2*q*b],mat,{rim:rim&&2})}}
 /** A torn strip of cloth from a down to b. */
 cloth(a,b,w,front){const f=Frame.along(b,a,front),l=len(sub(b,a));this.box(f,[0,l/2,0],[w,l,1],veil(),{})}
 /** One of the lights of her nuns, on a short chain. */
 lamp(p,drop,s=1){const f=new Frame(p);this.bar(p,f.at(0,-drop,0),.7,silver,{hd:2});this.box(f,[0,-drop-.4*s,0],[3.4*s,1*s,3.4*s],silver,{hd:2});this.box(f,[0,-drop-2.4*s,0],[2.4*s,3.4*s,2.4*s],hot,{hd:1});this.box(f,[0,-drop-4.4*s,0],[2.8*s,.8*s,2.8*s],silver,{hd:2})}
 /** A crooked branch of her crown. */
 branch(a,d,l,w,side,{twig=1}={}){const u=unit(d),v=unit(side),b=add(add(a,mul(u,l*.45)),mul(v,l*.06)),c=add(add(a,mul(u,l*.78)),mul(v,-l*.02)),e=add(add(a,mul(u,l)),mul(v,l*.1));this.bar(a,b,w,thorn);this.bar(b,c,w*.75,thorn);this.bar(c,e,w*.55,claw,{hd:2});if(twig)this.bar(b,add(b,add(mul(u,l*.24),mul(v,l*.2))),w*.55,thorn);return c}
 streamers(list){for(const[p,d,w,l]of list){const f=Frame.along(p,add(p,d),[0,0,-1]);for(const a of[0,90])this.box(f.turn(0,a,0),[0,l/2,0],[w,l,.6],streamer,{hd:1.6})}}
 done(){return this.m.pack()}}
export const both=fn=>[-1,1].forEach(fn);

// ---- A, the stalker: long and low on four limbs. The black sun is a frill of slats round its neck, with her crown as rays.
export function stalker(pose='rest'){const k=new Kit('beast_a',11),sw=pose=='swipe';
 // chest, hip, head: the back drops to the chest and rises to the hips, ready to leap
 const J=sw?{chest:[1,35,-8],hip:[0,27,26],neck:[2,40,-22],head:[4,37,-31],look:[8,-8,-4],flare:52,open:34}:{chest:[0,26,-8],hip:[0,33,25],neck:[0,29,-20],head:[0,27,-31],look:[10,0,0],flare:30,open:16};
 const mid=add(lerp(J.chest,J.hip,.5),[0,sw?2:-1,0]),down=[0,-1,0];
 k.flesh(add(J.chest,[0,.5,-8]),add(J.chest,[0,1,7]),13,14,{k:1.25,front:down});k.flesh(add(J.chest,[0,1,6]),mid,12,8,{k:1.1,front:down,n:2});k.flesh(mid,J.hip,7.5,10,{k:1.15,front:down,n:2});k.flesh(J.hip,add(J.hip,[0,-1,8]),10,7,{n:1,front:down});
 k.flesh(add(J.chest,[0,1,-6]),J.neck,10,7.5,{k:1.1,n:1});k.flesh(J.neck,J.head,7.5,6.5,{n:1});
 k.ribs(add(J.chest,[0,1,-9]),mid,6,t=>9.4-3.4*t*t,t=>11.4-4*t,{front:down,sweep:-4,to:t=>158-52*t,w:1.8});
 const back=[add(J.neck,[0,5,2]),add(J.chest,[0,10.5,0]),add(mid,[0,6.6,0]),add(J.hip,[0,7,0]),add(J.hip,[0,3.5,9])];
 k.spine(back,4.4,()=>[0,1,0],{size:3,tall:i=>[3,5,8,9,8,6,5,4,4,5,5,4,3,3][i]??3,lean:.7});
 // the train of her gown is its tail: vertebrae, and torn cloth on both sides
 const tail=sw?[[0,28,35],[-5,33,47],[-13,34,58],[-22,29,67],[-31,22,72],[-38,17,75]]:[[0,34,34],[2,33,46],[5,26,57],[9,17,66],[13,10,75],[15,5,85]];
 for(let i=1;i<tail.length;i++)k.bar(tail[i-1],tail[i],6.4-i,night(.2),{rim:2});k.spine(tail,4.6,()=>[0,1,0],{size:i=>3-i*.12,tall:i=>4-i*.2,lean:.8});
 for(let i=0;i<tail.length-1;i++)both(s=>{const p=lerp(tail[i],tail[i+1],.35);k.cloth(add(p,[s*2.4,-.5,0]),[p[0]+s*(6+i%2*2),Math.max(2,p[1]-13-(i*5%4)-(s>0?3:0)),p[2]+9],4.6,[s,0,-.2])});
 both(s=>{// gown strips at the hips
  for(const[z,l]of[[-5,12],[1,15],[6,13]])k.cloth(add(J.hip,[s*6,1,z]),add(J.hip,[s*(8.5+l*.1),-l,z+5]),4.6,[s,0,0])});
 // forelimbs, longer than the hind ones: these swipe. Shoulder blades stand above the back like a cat's
 const L1=21,L2=24;both(s=>{const arm=sw&&s==1,sh0=add(J.chest,[s*8,3,-5]);
  const goal=arm?[47,46,-19]:sw?[-15,5,-22]:[s*15,5,-22-(s>0?5:0)],[e,h]=reach(sh0,goal,L1,L2,arm?[.4,1,.6]:[s*.75,.35,1]);
  k.flesh(sh0,e,8.5,5,{n:3,front:[0,0,-1]});k.flesh(e,h,5.2,3.2,{n:3});const o=unit([s,0,.25]);k.long(lerp(sh0,e,.1),e,2,mul(o,3.8));k.long(e,h,1.5,mul(o,3.2));k.long(lerp(e,h,.06),lerp(e,h,.94),1.2,add(mul(o,2.1),[0,1.6,1.6]));
  k.bar(e,add(e,add(mul(unit(sub(e,h)),7),[s*1,1,2])),2.2,claw,{hd:2});// the spur at the elbow
  const b=add(J.chest,[s*6.5,10,-3]);k.bar(add(sh0,[0,1,0]),add(b,[-s*1,arm?6:4,3]),5.6,bone,{hd:2,d:1.6,front:[s,0,0]});k.bar(add(b,[-s*1,arm?5:3,2]),add(b,[-s*2,arm?9:7,7]),3,claw,{hd:2,d:1.4,front:[s,0,0]});
  const f=arm?Frame.along(h,add(h,[.85,.3,-.6]),[.35,-.3,-1]):Frame.along(h,add(h,[s*.18,-.12,-1]),down);const tip=k.hand(f,-s,arm?21:17,arm?{curl:[2,16,24],spread:15,palm:7.5,w:2}:{curl:[-20,24,22],spread:13,palm:6.5,w:1.9});if(arm)k.slash={o:[2,32,-14],tip,sweep:138,w:9};
  if(!arm)for(const[t,l]of[[.15,13],[.5,10]]){const p=lerp(e,h,t);k.cloth(add(p,[s*.5,-1,1]),add(p,[s*2,-Math.min(l,p[1]-1.5),4]),4,[0,0,-1])}
  else for(const[t,l]of[[.05,15],[.35,18],[.65,14]]){const p=lerp(e,h,t);k.cloth(p,add(p,[4,-l*.75,l*.65]),4.6,[1,0,-.3])}
  // hind limbs, folded under it
  const hp=add(J.hip,[s*5.5,-1,1]),foot=sw?[s*12,3,s>0?22:34]:[s*10,3,s>0?24:29],hock=add(foot,[s*0,10,9]),[kn]=reach(hp,hock,17,17,[s*.5,.1,-1]);
  k.flesh(hp,kn,9,6,{n:2,k:1.15});k.flesh(kn,hock,5.6,3.4,{n:2});k.flesh(hock,foot,3.4,3,{n:1});k.long(lerp(hp,kn,.1),kn,2,mul(o,4));k.long(kn,hock,1.5,mul(o,3));k.bar(hock,add(hock,[0,3,4]),1.8,claw,{hd:2});
  k.hand(Frame.along(add(foot,[0,-1,1]),add(foot,[s*.6,-1.8,-6]),down),-s,10.5,{curl:[-6,14,18],spread:12,palm:5,w:1.6,thumb:0})});
 // the frill: slats of the black sun, her thorn branches between them
 const N=Frame.along(J.neck,J.head,[0,-1,0]),fr=new Frame(lerp(J.neck,J.head,.55),[1,0,0]).turn(-(J.look[0]),J.look[1],J.look[2]);
 for(let i=-5;i<=5;i++){const g=fr.turn(0,0,-i*25.5).move(0,3.5,0).turn(J.flare,0,0),l=17-(Math.abs(i)%2)*1.2-(Math.abs(i)>3?2:0);k.box(g,[0,l*.27,.3],[5.4,l*.55,1.6],night(.2),{rim:1});k.box(g,[0,l*.68,0],[9.2,l*.66,1],slat,{rim:0});
  const q=g.move(0,0,1.4);if(i%1==0){const L=[25,31,27,34,28,30,27,36,26,32,24][i+5],c=k.branch(q.at(0,2,0),q.dir([0,1,0]),L,2.2,q.dir([i<0?-1:1,0,.4]),{twig:i%2});if(i==-3||i==2||i==4||i==-1)k.lamp(c,4+Math.abs(i),1)}}
 // the head: a long muzzle in a mask of bone, light in the eyes and behind the teeth
 const H=new Frame(J.head).turn(-J.look[0]-4,J.look[1],J.look[2]);beastHead(k,H,J.open);
 k.streamers([[add(J.chest,[0,12,8]),[0,1,.9],4,11],[add(mid,[0,8,4]),[.2,1,1],3,9],[add(J.hip,[0,8,3]),[-.2,1,.8],4,10]]);
 return Object.assign(k.done(),{slash:k.slash})}
function beastHead(k,H,open){k.box(H,[0,1,-3],[7.6,7,9],night(.2),{rim:1});k.box(H,[0,.6,-11],[5,4,9],night(0),{rim:1});
 k.box(H,[0,5,-2.5],[8.6,2.6,9],bone,{hd:2});k.box(H,[0,6.4,-1],[5,1.4,7],bone,{hd:2});// brow and crown
 k.box(H.move(0,4,-6.5).turn(-12,0,0),[0,0,-5],[5.4,2.6,11],bone,{hd:2});k.box(H,[0,1.9,-17],[3.6,2.4,3.6],bone,{hd:2});both(s=>{
  k.box(H,[s*4.3,2.6,-2.2],[1.2,3.4,6.6],bone,{hd:2});k.box(H,[s*3.5,2.7,-7.7],[2.5,1.9,1.9],hot);k.box(H.move(s*3.2,4.5,-6.6).turn(0,0,s*20),[0,0,0],[4,1.2,3.2],bone,{hd:2});// eye under a heavy brow
  k.box(H,[s*1.3,2.8,-18.9],[.9,1,.5],night(0));k.bar(H.at(s*4.2,1,-1),H.at(s*2.6,.4,-10),1.5,bone,{hd:2});
  for(let i=0;i<6;i++)k.bar(H.at(s*(2.7-i*.12),-.2,-7.2-i*2),H.at(s*(2.7-i*.1),i==4?-4.6:i%2?-2.4:-3.1,-7.4-i*2),i==4?1.3:1,claw,{hd:2})});
 k.box(H,[0,-1,-8.5],[4,1.2,9],hot);const W=H.move(0,-2,-1).turn(-open,0,0);k.box(W,[0,-1.4,-7],[4.6,1.4,13],night(0),{rim:1});k.box(W,[0,-.4,-7],[3.4,1,11],ember);both(s=>{k.bar(W.at(s*3.8,.8,0),W.at(s*2.2,-1.2,-14.5),1.8,bone,{hd:2});for(let i=0;i<5;i++)k.bar(W.at(s*(3-i*.2),-.6,-5-i*2.2),W.at(s*(3-i*.2),i==4?3:1.4,-5-i*2.2),1,claw,{hd:2})});k.bar(W.at(-2.2,-1.3,-14.4),W.at(2.2,-1.3,-14.4),1.8,bone,{hd:2});
 // her silver crown, grown into the brow
 for(let i=-2;i<=2;i++)k.bar(H.at(i*1.8,6,-5.5+Math.abs(i)*.8),H.at(i*2.5,11.5-Math.abs(i)*1.4,-4.5),.9,silver,{hd:2});k.box(H,[0,6.4,-6],[7.6,1.1,1.6],silver,{hd:2})}

// ---- B, the mourner: upright and stooped, gaunt, with hands as long as a player. The black sun hangs in its open ribs.
export function mourner(pose='rest'){const k=new Kit('beast_b',23),sw=pose=='swipe';
 const J=sw?{hip:[0,29,10],waist:[-1,41,9],hump:[-2,56,-1],neck:[-3,61,-11],head:[-4,61,-21],yaw:14,roll:8,mask:30}:{hip:[0,30,10],waist:[0,41,14],hump:[0,57,7],neck:[0,62,-4],head:[0,62,-14],yaw:0,roll:7,mask:10};
 const fwd=unit([Math.sin(-J.yaw*R)*1,-.25,-1]),T=Frame.along(J.waist,J.hump,fwd);
 k.flesh(J.hip,J.waist,9,6.5,{n:2,front:fwd});k.flesh(J.waist,T.at(0,6,1),6,8,{n:1,front:fwd});
 // the chest is a hollow: a back wall and shoulders, no front
 k.box(T,[0,12,4.5],[15,14,3.4],night(.8),{rim:1});k.box(T,[0,19,1],[20,5,9],night(.5),{rim:1});both(s=>k.box(T,[s*7.2,12,2],[2.6,13,4],night(.4),{rim:1}));
 const sun=T.at(0,8,-3);k.ball(sun,5.9,night(0),{n:7});for(let i=0;i<18;i++){const l=[2.4,3.6,2,4.4,2.6,3][i%6],g=new Frame(sun,T.x,T.y,T.z).turn(0,0,i*20);k.box(g,[0,5.9,-2.4],[2.4,1.4,1],hot);k.box(g,[0,6.4+l/2,-2.2],[2.3,l,1],streamer)}
 k.ribs(T.at(0,1,-1),T.at(0,18,-1),6,t=>8.4+2*Math.sin(t*3),t=>7.6+1.8*t,{front:fwd,sweep:4,to:t=>128+16*t,w:1.35});
 const nk=J.neck;k.flesh(T.at(0,20,0),nk,8,6,{n:1});k.flesh(nk,J.head,6,5,{n:1});
 k.spine([add(J.hip,[0,-1,5]),add(J.waist,[0,0,4.6]),T.at(0,12,7.6),T.at(0,21,6),add(nk,[0,4,3]),add(J.head,[0,5,3])],4.3,p=>p[1]>54?[0,1,.35]:[0,.15,1],{size:3.1,tall:i=>[2,3,3,4,6,8,10,11,10,8,6,4,3,3][i]??3,lean:.25});
 // her crown stands on the hump: thorn branches fanned behind the head where her sun was
 const C=new Frame(T.at(0,20,4),T.x,T.y,T.z).turn(sw?24:26,0,0);[-86,-64,-44,-24,-6,12,31,50,71,90].forEach((a,i)=>{const g=C.turn(0,0,-a),L=[24,29,25,33,24,31,27,32,26,22][i],c=k.branch(g.at(0,2,0),g.dir([0,1,0]),L,2.6,g.dir([a<0?-1:1,0,.3]),{twig:i%3!=1});if([1,3,6,8].includes(i))k.lamp(c,5+i%4*2,1.1)});
 // the head: a smooth mask without a face, like her nuns, split from brow to chin over a burning mouth
 const H=new Frame(J.head).turn(sw?0:-10,J.yaw,J.roll);k.box(H,[0,-1,0],[7,11,7],night(0),{rim:1});k.box(H,[0,-1.6,-3.4],[3.4,10,1.2],hot);
 both(s=>{const g=H.move(s*3.6,0,-2.6).turn(0,s*-J.mask,s*J.mask*.45);k.box(g,[-s*1.7,2.6,-2],[3.5,5,2.2],mask,{hd:2});k.box(g,[-s*1.8,-2.2,-2.1],[3.1,5.6,2],mask,{hd:2});k.box(g,[-s*1.5,-6,-1.8],[2,3,1.6],mask,{hd:2});k.box(g,[-s*1.75,1.3,-3.1],[2,1.1,.6],hot,{hd:1});
  for(let i=0;i<5;i++)k.bar(g.at(-s*.6,-1.2-i*1.4,-2.7),g.at(-s*(3.1+(i%2)*.6),-1.4-i*1.4,-3.2),.8,claw,{hd:2})});
 for(let i=-2;i<=2;i++)k.bar(H.at(i*1.7,5,-3.4+Math.abs(i)*.6),H.at(i*2.6,11.5-Math.abs(i)*1.5,-3),1,silver,{hd:2});k.box(H,[0,5,-3],[8,1.3,1.8],silver,{hd:2});
 // her veil hangs from the crown on both sides of the mask and down the back
 both(s=>{for(const[x,z,l]of[[4.6,-2,17],[5.4,1.6,21],[4.4,4.6,18]])k.cloth(H.at(s*x,5,z),add(H.at(s*(x+1.2),5-l,z),sw?[-4,2,6]:[0,0,1]),3.8,[s,0,z<0?-.6:.3])});
 for(const[x,l]of[[-7,30],[-3,38],[2,35],[6,28]])k.cloth(T.at(x,17,8.2),add(T.at(x*1.25,17-l,10),[sw?-6:0,0,sw?14:9]),5,[0,0,1]);
 for(const[x,l]of[[-3.4,17],[0,23],[3.2,19]])k.cloth(add(J.hip,[x,2,-4.6]),add(J.hip,[x*1.2,2-l,sw?-1:-6]),4,[0,0,-1]);
 // legs: short, bent like springs
 both(s=>{const hp=add(J.hip,[s*5,-1,0]),foot=sw?[s*(s>0?13:12),2.5,s>0?20:-8]:[s*9.5,2.5,s>0?4:8],hock=add(foot,[0,9.5,8]),[kn]=reach(hp,hock,17,16,[s*.6,.1,-1]),o=[s*.95,0,.25];
  k.flesh(hp,kn,7.4,5,{n:2});k.flesh(kn,hock,4.8,3.2,{n:2});k.flesh(hock,foot,3.2,2.8,{n:1});k.long(lerp(hp,kn,.12),kn,1.9,mul(o,3.5));k.long(kn,hock,1.4,mul(o,2.8));
  k.hand(Frame.along(add(foot,[0,-.6,1]),add(foot,[s*.8,-1.2,-6]),[0,-1,0]),-s,11,{curl:[-6,14,18],spread:12,palm:5,w:1.6,thumb:0});
  for(const[z,l]of[[-4,15],[1,19],[5,17]])k.cloth(add(J.hip,[s*4.8,3,z]),add(J.hip,[s*7.5,3-l,z+(sw?6:2)]),4.6,[s,0,0]);
  // arms: they reach the ground. The skeleton of the hand lies outside the hand
  const arm=sw&&s==1,sh0=T.at(s*11,19.5,0),goal=arm?[50,60,-19]:sw?[-29,33,10]:[s*25,33,-9+(s>0?-4:2)],[e,h]=reach(sh0,goal,25,25,arm?[.2,1,.7]:[s*1,.1,.8]);
  k.flesh(sh0,e,5.8,3.8,{n:3});k.flesh(e,h,3.9,2.7,{n:3});const q=mul(unit([s,0,.4]),3);k.long(lerp(sh0,e,.08),e,2,q);k.long(e,h,1.5,mul(q,.9));k.long(lerp(e,h,.05),lerp(e,h,.95),1.2,[0,arm?2:0,2.4]);k.bar(add(sh0,[-s*2,1,1]),add(sh0,[s*4,5,2]),5,bone,{hd:2,d:5});k.bar(e,add(e,mul(unit(sub(e,h)),6)),2,claw,{hd:2});
  const f=arm?Frame.along(h,add(h,[.85,.2,-.65]),[.3,-.3,-1]):sw?Frame.along(h,add(h,[-.5,-.75,.2]),[.6,-.3,1]):Frame.along(h,add(h,[s*.3,-1,-.5]),[-s*.55,0,1]);
  const tip=k.hand(f,arm?-s:s,25,{curl:arm?[-4,16,24]:[4,26,32],spread:arm?14:13,palm:9,w:2.2});if(arm)k.slash={o:[-2,42,-8],tip,sweep:140,w:11};
  // her wide sleeves
  for(const[t,l]of[[.0,20],[.25,23],[.5,17],[.75,11]]){const p=lerp(e,h,t);k.cloth(add(p,[0,-1,1]),add(p,arm?[3,-l*.8,l*.55]:[s*1.5,-l,4]),4.6,arm?[1,0,-.2]:[0,0,-1])}});
 return Object.assign(k.done(),{slash:k.slash})}
const mask=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let c=mix([198,190,176],[160,150,136],g[y*w+x]*.6);if((x*3+y*2)%13==0)c=sh(c,.72);if(x==w-1||y==h-1)c=sh(c,.72);if(flat(f))c=sh(c,.7);return[...c,0]}};

// ---- C, the leaper: two long legs, a body like a bow, and a sickle of bone for each hand. The small eclipse from the pool is its head.
export function leaper(pose='rest'){const k=new Kit('beast_c',37),sw=pose=='swipe';
 const J=sw?{hip:[0,37,10],chest:[1,48,-9],neck:[2,56,-20],head:[3,59,-31]}:{hip:[0,41,10],chest:[0,49,-9],neck:[0,59,-15],head:[0,64,-24]};
 const down=[0,-1,-.35],mid=lerp(J.hip,J.chest,.5);
 k.flesh(J.hip,mid,8,6,{n:2,front:down});k.flesh(mid,add(J.chest,[0,1,-3]),7,11,{n:2,k:1.2,front:down});k.flesh(J.chest,add(J.chest,[0,2.5,-7]),12,9,{n:1,k:1.1,front:down});k.flesh(add(J.chest,[0,3,-5]),J.neck,7.5,5,{n:2});k.flesh(J.neck,lerp(J.neck,J.head,.6),5,4,{n:1});
 k.ribs(add(J.chest,[0,3,-7]),add(mid,[0,0,1]),5,t=>8.2-2.6*t,t=>9.2-2.6*t,{front:down,sweep:-4,to:t=>155-40*t,w:1.7});
 // her train is the tail that balances it
 const tail=sw?[[0,38,16],[-3,40,29],[-9,45,41],[-17,52,51],[-26,60,58]]:[[0,41,16],[1,38,29],[3,33,41],[5,31,53],[7,34,64]];for(let i=1;i<tail.length;i++)k.bar(tail[i-1],tail[i],5.6-i*.9,night(.2),{rim:2});
 k.spine([add(J.neck,[0,3,3]),add(J.chest,[0,9,0]),add(mid,[0,6,0]),add(J.hip,[0,5.5,3]),...tail.slice(1)],4.4,()=>[0,1,.1],{size:i=>i<9?2.9:2.4,tall:i=>[4,7,10,11,9,7,5,4,4,4,4,4,4,3,3,3,3][i]??3,lean:.7});
 for(let i=0;i<tail.length-1;i++)both(s=>{const p=lerp(tail[i],tail[i+1],.4);k.cloth(add(p,[s*2,0,0]),add(p,[s*(4+i%2*2),-(18-i*2+(s>0?3:0)),9]),4.8,[s,0,0])});
 // the head: the eclipse itself, held between two horns
 const H=new Frame(J.head).turn(sw?-6:-8,sw?-8:0,0);k.ball(J.head,7.6,night(0),{n:10});
 for(let i=0;i<20;i++){const g=H.turn(0,0,i*18),l=[3,5,2.5,4,7,3,4.5,3,6,3.5][i%10];k.box(g,[0,7.8+l/2,1],[2.6,l,1],streamer);k.box(g,[0,8,1],[3,1.6,1],ember)}
 // no face: the disk is split by one burning slit, an eye and a mouth at once. It gapes when it strikes
 const gape=sw?3.1:1.35,S=H.turn(0,0,14);for(let i=-5;i<=5;i++){const y=i*1.12,q=Math.sqrt(1-(y/7.6)**2)*7.6,w=gape*2*Math.cos(i/5.6*Math.PI/2)**.8;k.box(S,[(i%2)*.35,y,-q+.35],[w,1.3,1.6],hot);
  both(s=>{const x=(i%2)*.35+s*(w/2+.35);k.box(S,[x,y,-q+.2],[.8,1.3,1.7],ember);if((i+(s>0?1:0))%2==0&&Math.abs(i)<5)k.bar(S.at(x+s*.5,y,-q-.3),S.at(x-s*Math.min(w*.62,2.2),y-.5,-q-1.1),.9,claw,{hd:2})})}
 both(s=>{const p=[];for(let i=0;i<=7;i++){const a=(200-i*27)*R;p.push(H.at(s*Math.sin(a)*(11.8+i*.35),-Math.cos(a)*-(11.8+i*.55)*1,1.5+i*.1))}for(let i=0;i<7;i++)k.bar(p[i],p[i+1],[2.6,3.2,3.2,2.8,2.4,1.9,1.3][i],i<5?bone:claw,{hd:2,front:H.dir([0,0,-1])});
  for(const[i,l]of[[2,8],[3,12],[4,14],[5,11]]){const o=unit(sub(p[i],J.head));k.branch(p[i],o,l+(s>0?2:0),1.6,H.dir([0,1,0]),{twig:i==4})}k.lamp(p[2],5,.9);
  k.bar(J.neck,p[0],2,bone,{hd:2})});
 both(s=>{const hp=add(J.hip,[s*5,-1,1]),foot=sw?[s*10,2.6,s>0?26:-16]:[s*8.5,2.6,s>0?-4:4],hock=add(foot,sw&&s>0?[0,14,11]:[0,15.5,9]),[kn]=reach(hp,hock,21,22,[s*.4,.1,-1]),o=[s*.95,0,.3];
  k.flesh(hp,kn,8.6,5,{n:3,k:1.2});k.flesh(kn,hock,5,3,{n:3});k.flesh(hock,foot,3,2.6,{n:2});k.long(lerp(hp,kn,.1),kn,2,mul(o,4));k.long(kn,hock,1.5,mul(o,2.9));k.long(hock,foot,1.3,[0,0,2.1]);k.bar(hock,add(hock,[0,4,4]),1.9,claw,{hd:2});
  k.hand(Frame.along(add(foot,[0,-.6,1]),add(foot,[s*.8,-1.2,-6]),[0,-1,0]),-s,13,{curl:[-6,14,18],spread:14,palm:5,w:1.8,thumb:0});
  for(const[z,l]of[[-4,15],[1,20],[6,17]])k.cloth(add(J.hip,[s*5,3,z]),add(J.hip,[s*8,3-l,z+(sw?7:3)]),4.8,[s,0,0]);
  // arms that end in crescents. Brought together, the two close to a ring round the player
  const arm=sw&&s==1,sh0=add(J.chest,[s*7,2,-5]),goal=arm?[33,60,-16]:sw?[-24,42,2]:[s*21,43,-17+(s>0?-3:2)],[e,h]=reach(sh0,goal,17,18,arm?[.6,.2,1]:[s*1,-.2,.7]);
  k.flesh(sh0,e,6,4,{n:2});k.flesh(e,h,4,3,{n:2});k.long(sh0,e,1.8,[s*2.8,0,1]);k.long(e,h,1.4,[s*2.2,0,1.4]);k.bar(add(sh0,[-s*2,2,1]),add(sh0,[s*3,5.5,2]),4.6,bone,{hd:2,d:4});
  // the sickle: x outward, y down the blade, then hooked forward and in
  const g=arm?Frame.along(h,add(h,[1,.2,.1]),[0,-.1,-1]):sw?Frame.along(h,add(h,[-.6,-.6,.5]),[.4,-.3,-1]):Frame.along(h,add(h,[s*.25,-1,-.1]),[-s*.75,0,-.75]);
  const rad=22.5,p=[];for(let i=0;i<=9;i++){const a=(-28+i*17)*R;p.push([g.at(0,rad*(Math.sin(a)+.47),-rad*(Math.cos(28*R)*-1+Math.cos(a))*-1),a])}
  for(let i=0;i<9;i++){const w=[3.4,5,6.4,7.4,7.6,6.8,5.2,3.2,1.3][i],a=p[i][0],b=p[i+1][0],c=g.at(0,rad*.47,-rad*Math.cos(28*R)),inn=unit(sub(c,lerp(a,b,.5)));k.bar(a,b,1.4,night(.1),{d:w,front:inn,rim:2,over:.9});
   const out=mul(inn,-w*.5-.3);k.bar(add(a,out),add(b,out),2.4,i>6?claw:bone,{hd:2,d:2,front:inn,over:.6});const ed=mul(inn,w*.5+.2);if(i>0)k.bar(add(a,ed),add(b,ed),.9,i%4==2?ember:silver,{hd:2,d:1.4,front:inn,over:.4})}
  k.box(g,[0,0,0],[4,4,4],bone,{hd:2});for(const t of[-1,1])k.bar(g.at(t*1.6,0,0),g.at(t*1.9,7,-2.5),1.1,bone,{hd:2});if(arm)k.tip=p[9][0];// what is left of her fingers, closed round it
  for(const[t,l]of[[.0,13],[.4,16],[.75,11]]){const q=lerp(e,h,t);k.cloth(q,add(q,arm?[3,-l*.8,l*.5]:[s*1,-l,3]),4,[s*.3,0,-1])}});
 if(sw)k.slash={o:[3,52,-10],tip:k.tip,sweep:140,w:10};
 k.streamers([[add(J.chest,[0,10,4]),[0,1,1],4,10],[add(mid,[0,7,2]),[.2,1,1],3,8]]);
 return Object.assign(k.done(),{slash:k.slash})}

/** The slash a swipe leaves: a flat crescent, black with a burning rim, from the claws back across the front of the beast.
 * o: the middle it turns about, tip: where the claws are now, sweep: degrees, w: widest. */
export function slash({o,tip,sweep,w}){const k=new Kit('slash',5),n=30,r=len(sub(tip,o)),x=unit(sub(tip,o)),fwd=[-.2,-.34,-1],y=unit(sub(fwd,mul(x,dot(fwd,x)))),up=unit(cross(y,x));
 const at=(t,q)=>{const a=(1-t)*sweep*R;return add(o,add(mul(x,Math.cos(a)*q),mul(y,Math.sin(a)*q)))},core=()=>()=>[5,3,4,0];
 for(let i=0;i<n;i++){const t=(i+.5)/n,v=w*Math.sin(Math.PI*t**1.7)**.85+.5,a=at(i/n,r),b=at((i+1)/n,r),out=unit(sub(at(t,r),o)),off=q=>mul(out,q),line=(q,W,mat,d)=>k.bar(add(a,off(q)),add(b,off(q)),W,mat,{d,front:up,over:.5});
  line(-v/2,v,core,1);line(.5,1.5,hot,1.2);line(1.7,1.2,ember,1);line(-v-.4,1,ember,1)}
 return k.done()}
