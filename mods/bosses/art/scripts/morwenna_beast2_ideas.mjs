// Third round for the beast of the eclipse (#354): the three bodies of the first round, without a single bone. What was bone
// is now eclipse matter: folded blades of black with a burning edge, tongues of corona along the back, light in the joints.
// node morwenna_beast_sheet.mjs <dir> a2 b2 c2 beast2_overview draws them.
import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{thorn}from'./morwenna.mjs';
import{Kit,Frame,RIM,reach,add,sub,mul,dot,cross,len,unit,lerp,veil,hot,ember,streamer,both}from'./morwenna_beast_ideas.mjs';

const NONE=[0,0,0,0,0],WHITE=[255,240,214],flat=f=>f=='up'||f=='down',noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
/** Blacks of the eclipse, from the deepest to a warm charcoal that still reads by day. */
export const tone=t=>mix([9,7,10],[66,49,56],t);
/** Black matter broken into flat facets: straight breaks across the face, every facet with a black of its own. */
export const facet=(f,w,h,r)=>{const base=r()*.45,s=(r()<.5?-1:1)*(.5+r()*1.2),at=h*(.2+r()*.6),t2=r()*.8,g=noise(w,h,r);return(x,y)=>{const d=y-at-(x-w/2)*s,k=d<0?base:t2;let c=tone(k*.8+.05);if(Math.abs(d)<.6)c=sh(c,1.7);return[...sh(c,.9+g[y*w+x]*.2),0]}};
/** Half of a folded blade. side: which way it lies from the fold; r0, r1: its width at the root and at the tip, of the whole
 * board; edge: how hot the outer edge burns; lit: a board of light itself, from red at the root to white at the tip. */
const half=(side,r0,r1,{edge=.7,lit=0,point=0,tn=.4,cap=0,full=0,metal=0}={})=>(f,w,h,r)=>{if(f!='north'&&f!='south')return()=>NONE;const g=noise(w,h,r),k=tn*(.35+r()*.8),br=h*r(),s=r()*2-1;
 return(i,j)=>{const x=(i+.5)/w,o=(f=='north')==(side>0)?1-x:x,v=(j+.5)/h,width=r1+(r0-r1)*(full?v**.55:v),d=(width-o)*w,n=g[j*w+i];if(d<0&&!(o*w<1&&width>0))return NONE;
  if(metal)return[...sh([112,110,118],(o*w<1?1.25:d<1.1?.6:.9)+n*.12),0];
  if(lit){const q=lit*(1-v)+(o<.35?.1:0);return[...(q>.72?WHITE:q>.5?RIM[0]:q>.28?RIM[1]:RIM[2]),1]}
  if(point&&v<point)return[...(v<point*.55?WHITE:RIM[0]),1];
  if(cap&&j<3+Math.floor(o*2.4))return j<Math.floor(o*2.4)?NONE:[...RIM[(j-Math.floor(o*2.4))+(n>.7?1:0)],1];
  if(d<1.15&&edge>0)return[...(n<edge*.25?RIM[0]:n<edge*.85?RIM[1]:n<edge*1.2?RIM[2]:RIM[3]),1];if(d<2.1&&w>4&&n<edge*.35)return[...RIM[3],1];
  let c=tone(k*(j-br-i*s<0?1:.45));if(o*w<1)c=sh(c,1.5);return[...sh(c,.9+n*.2),0]}};
/** The end of a thorn: dark red wood that glows out to its point. */
export const tip=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const t=(y+.5)/h+g[y*w+x]*.12;return t<.22?[...RIM[0],1]:t<.45?[...RIM[1],1]:t<.7?[...RIM[3],1]:[58,16,20,0]}};
/** Her gown without its pale silver thread. */
const gown=(f,w,h,r)=>{const v=veil()(f,w,h,r);return(x,y)=>{const c=v(x,y);return c[0]==132&&c[1]==128?[64,16,20,0]:c}};
/** A cleft full of fire: dark red at its sides, white only in the middle. */
export const cleft=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const d=Math.abs((x+.5)/w-.5)*2+Math.abs((y+.5)/h-.5)*.5+(g[y*w+x]-.5)*.2;return[...(d<.22?WHITE:d<.42?RIM[0]:d<.66?RIM[1]:d<.9?RIM[2]:RIM[3]),1]}};
/** The dull red inside of the sun. */
const deep=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const d=Math.hypot(x/w-.5,y/h-.5);return d<.3&&g[y*w+x]<.75?[...RIM[3],1]:[...(g[y*w+x]>.6?[96,18,18]:[60,12,14]),1]}};

export class Dark extends Kit{
 /** A folded blade along points, widths at each of them. front: where its fold looks. */
 ribbon(p,ws,front,{fold=28,edge=.7,lit=0,point=0,tn=.4,over=.25,hd=2,cap=0,full=0,metal=0}={}){for(let i=1;i<p.length;i++){const f=Frame.along(p[i-1],p[i],front),l=len(sub(p[i],p[i-1])),W=Math.max(ws[i-1],ws[i])/2,last=i==p.length-1;
  both(s=>this.box(f.turn(0,-s*fold,0),[s*(W/2-.22),l/2,0],[W,l+over*2,.5],half(s,ws[i-1]/2/W,ws[i]/2/W,{edge,lit,tn,point:last?point:0,cap:last&&cap,full,metal}),{hd}))}}
 /** A blade from a to b: narrow at the root, widest at at, pointed. */
 blade(a,b,w,front,{at=.42,root=.55,bend=[0,0,0],...o}={}){this.ribbon([a,add(lerp(a,b,at),bend),b],[w*root,w,0],front,o)}
 flesh(a,b,w0,w1,{n=2,k=1,front}={}){for(let i=0;i<n;i++){const w=w0+(w1-w0)*(i+.5)/n,p=lerp(a,b,i/n),q=lerp(a,b,(i+1)/n);this.bar(p,q,w,facet,{d:w*k,front,rim:2});const f=Frame.along(p,q,front).turn(0,45,0),l=len(sub(q,p));this.box(f,[0,l/2,0],[w*.8,l+.3,w*.8*Math.min(1.1,k)],facet,{rim:2})}}
 /** A tooth of light, red at the root. */
 fang(a,b,w,front){this.ribbon([a,b],[w,0],front,{fold:35,lit:1,hd:3,over:0,full:1})}
 /** Light that shows in a joint. */
 seam(p,dir,w){const f=Frame.along(p,add(p,dir),[0,0,-1]);this.box(f,[0,0,0],[w,1,w],ember)}
 cloth(a,b,w,front){const f=Frame.along(b,a,front),l=len(sub(b,a));this.box(f,[0,l/2,0],[w,l,1],gown)}
 /** Tongues of the corona along the back: black, burning at the edge, bent the way the wind of its own fire blows. */
 tongues(list){for(const[p,d,l,w,back,lean=0]of list){const u=unit(d),b=unit(back),e=add(add(p,mul(u,l*.8)),mul(b,l*.62)),m=add(add(p,mul(u,l*.45)),mul(b,l*.12)),side=unit(cross(u,b));this.ribbon([p,m,e],[w*.7,w,0],add(side,mul(u,lean)),{fold:18,edge:1,point:.3,tn:.3})}}
 hand(f,s,L,{curl=[10,25,30],spread=9,w=1.7,palm=7,thumb=1}={}){const P=L*.4;this.box(f,[0,P/2,0],[palm*.92,P,palm*.38],facet,{rim:1});this.blade(f.at(0,-1.5,palm*.22),f.at(0,P*1.15,palm*.3),palm*.95,f.z,{at:.5,edge:.5,root:.7});let far;
  const finger=(o,a,k,c)=>{let g=o;const ls=[.42,.33,.36].map(v=>v*L*k);for(let i=0;i<3;i++){g=g.turn(c[i]*a,0,0);const e=g.move(0,ls[i],0),t=w*(1.05-.14*i);if(i<2){this.bar(g.o,e.o,t,facet,{rim:2,front:mul(g.z,-1)});this.box(e,[0,0,0],[t*.9,.8,t*1.05],ember)}else this.ribbon([g.o,e.o],[t*1.7,0],g.z,{fold:38,edge:.9,point:.5,hd:3,full:1});g=e}return g.o};
  [-1.5,-.5,.5,1.5].forEach((i,n)=>{const e=finger(f.move(i*palm*.27,P,0).turn(0,0,-i*spread),1+(n%2?.12:-.05),[.86,1.04,1,.8][n],curl);if(n==1)far=e});if(thumb)finger(f.move(-s*palm*.45,P*.35,0).turn(0,-s*30,s*48),.8,.62,curl.map(v=>v*.8));return far}
 branch(a,d,l,w,side,{twig=1}={}){const u=unit(d),v=unit(side),b=add(add(a,mul(u,l*.45)),mul(v,l*.06)),c=add(add(a,mul(u,l*.78)),mul(v,-l*.02)),e=add(add(a,mul(u,l)),mul(v,l*.1));this.bar(a,b,w,thorn);this.bar(b,c,w*.75,thorn);this.bar(c,e,w*.5,tip,{hd:2});if(twig)this.bar(b,add(b,add(mul(u,l*.24),mul(v,l*.2))),w*.5,tip,{hd:2});return c}
 /** Her small silver crown. */
 crown(H,y,z,w){for(let i=-2;i<=2;i++)this.ribbon([H.at(i*w*.23,y+.2,z+Math.abs(i)*.7),H.at(i*w*.27,y+(i?i%2?3:2.4:5),z+.5+Math.abs(i)*.6)],[w*.27,0],H.dir([0,0,-1]),{metal:1,hd:3,fold:20});this.box(H,[0,y,z+.6],[w,.8,1.4],(f,w,h)=>()=>[...sh([112,110,118],f=='up'?1.1:.8),0])}
 end(){const m=this.done();return Object.assign(m,{slash:this.slash,face:this.face})}}

// ---- A, the stalker: long and low on four limbs. The black sun is the frill round its neck.
export function stalker2(pose='rest'){const k=new Dark('beast2_a',11),sw=pose=='swipe',weak=pose=='weak';
 const J=sw?{chest:[1,35,-8],hip:[0,27,26],neck:[2,40,-22],head:[4,38,-31],look:[8,-8,-4],flare:52,open:44}:weak?{chest:[-1,15,-6],hip:[1,24,25],neck:[1,15,-19],head:[4,12.5,-29],look:[10,14,16],flare:66,open:22}:{chest:[0,26,-8],hip:[0,33,25],neck:[0,30,-20],head:[0,29,-30],look:[8,0,0],flare:30,open:36};
 const mid=add(lerp(J.chest,J.hip,.5),[0,sw?2:-1,0]),down=[0,-1,0],up=[0,1,0];
 k.flesh(add(J.chest,[0,.5,-8]),add(J.chest,[0,1,7]),13,14,{k:1.2,front:down});k.flesh(add(J.chest,[0,1,6]),mid,12,7.5,{k:1.1,front:down,n:2});k.flesh(mid,J.hip,7,10,{k:1.15,front:down,n:2});k.flesh(J.hip,add(J.hip,[0,-1,8]),10,7,{n:1,front:down});
 k.flesh(add(J.chest,[0,1,-6]),J.neck,10,7.5,{k:1.1,n:1});k.flesh(J.neck,J.head,7.5,6.5,{n:1});
 // big plates lie along the body, from the shoulder back and from the hip forward, never across it
 both(s=>{k.blade(add(J.chest,[s*6.5,6,-9]),add(mid,[s*5,3,7]),10,[s,.5,0],{bend:[s*3,1,0],edge:.6});k.blade(add(J.chest,[s*6.5,-3,-8]),add(mid,[s*3.5,-3,2]),8.5,[s,-.35,0],{bend:[s*3,-1,0],edge:.8,tn:.6});k.blade(add(J.hip,[s*4,5,9]),add(mid,[s*4,3,-1]),8,[s,.6,0],{bend:[s*2.5,1,0],edge:.6,tn:.6})});
 // the train of her gown is its tail
 const tail=sw?[[0,28,35],[-5,33,47],[-13,34,58],[-22,29,67],[-31,22,72],[-38,17,75]]:weak?[[1,21,33],[4,12,43],[10,5,52],[18,4,60],[26,4,65],[32,3.5,72]]:[[0,34,34],[2,33,46],[5,26,57],[9,17,66],[13,10,75],[15,5,85]];
 for(let i=1;i<tail.length;i++){const w=6.6-i;k.bar(tail[i-1],tail[i],w,facet,{rim:2})}k.blade(tail[4],add(tail[5],sub(tail[5],tail[4])),4,up,{edge:1,point:.4});
 for(let i=0;i<tail.length-1;i++)both(s=>{const p=lerp(tail[i],tail[i+1],.35),l=13+(i*5%4)+(s>0?3:0);k.cloth(add(p,[s*2.4,-.5,0]),[p[0]+s*(6+i%2*2+(weak?5:0)),Math.max(1,p[1]-l),p[2]+9],4.6,[s,weak?1:0,-.2])});
 both(s=>{for(const[z,l]of[[-5,12],[1,15],[6,13]])k.cloth(add(J.hip,[s*6,1,z]),add(J.hip,[s*(8.5+l*.1),-l,z+5]),4.6,[s,0,0])});
 // the fire on its back leans towards the tail, tallest over the shoulders
 const bk=(p,q,t)=>lerp(p,q,t),A=add(J.chest,[0,8,-3]),B=add(mid,[0,5,0]),C=add(J.hip,[0,6,0]),z=weak?.5:1;
 k.tongues([[A,up,17*z,7,[0,0,1]],[add(A,[-3,-.6,5]),[-.35,1,0],14*z,6,[0,0,1]],[add(A,[3,-.6,8]),[.35,1,0],12*z,5.5,[0,0,1]],[bk(A,B,.8),[-.1,1,0],12*z,5.5,[0,0,1]],[bk(B,C,.35),[.2,1,0],10*z,5,[0,0,1]],[C,[-.15,1,0],13*z,6,[0,.1,1]],[add(J.hip,[0,4,7]),[.1,1,.2],10*z,5,[0,0,1]],[lerp(tail[1],tail[2],.1),[0,1,.1],8*z,4,[0,-.1,1]],[tail[2],[0,1,.3],7*z,3.6,[0,-.3,1]],[tail[3],[0,1,.4],6*z,3,[0,-.4,1]]]);
 const L1=21,L2=24;both(s=>{const arm=sw&&s==1,sh0=add(J.chest,[s*8,3,-5]),goal=arm?[47,46,-19]:sw?[-15,5,-22]:weak?[s*27,4,-18+s*5]:[s*15,5,-22-(s>0?5:0)],[e,h]=reach(sh0,goal,L1,L2,arm?[.4,1,.6]:weak?[s*.6,1,.9]:[s*.75,.35,1]),o=unit([s,0,.25]);
  k.flesh(sh0,e,8.5,5,{n:2,front:[0,0,-1]});k.flesh(e,h,5.2,3.2,{n:2});k.seam(e,sub(h,e),5.6);k.seam(h,sub(h,e),3.9);
  k.blade(add(add(J.chest,[s*5,7,-8]),[0,arm?3:0,0]),add(lerp(sh0,e,.95),mul(o,4)),9,o,{bend:mul(o,3),edge:.8,tn:.7});k.blade(add(e,mul(o,1)),add(lerp(e,h,.98),mul(o,2.4)),6,o,{bend:mul(o,2),edge:.8,tn:.6});
  const el=unit(sub(e,h));k.blade(add(e,mul(el,-5)),add(e,add(mul(el,11),[s*1.5,2,2])),4.5,o,{edge:1,point:.3});// the spur at the elbow
  k.blade(add(J.chest,[s*6,6,-5]),add(J.chest,[s*(arm?12:10),arm?19:15,8]),7.5,[s,.2,-.3],{edge:1,point:.18,tn:.6});// shoulder blade, literally
  const f=arm?Frame.along(h,add(h,[.85,.3,-.6]),[.35,-.3,-1]):Frame.along(h,add(h,[s*(weak?.5:.18),-.12,-1]),down),tp=k.hand(f,-s,arm?22:17.5,arm?{curl:[2,16,24],spread:15,palm:7.5,w:2.1}:{curl:weak?[-8,8,10]:[-20,24,22],spread:13,palm:6.5,w:2});if(arm)k.slash={o:[2,32,-14],tip:tp,sweep:138,w:9};
  if(!arm)for(const[t,l]of[[.15,13],[.5,10]]){const p=lerp(e,h,t);k.cloth(add(p,[s*.5,-1,1]),add(p,[s*2,-Math.max(1,Math.min(l,p[1]-1.5)),4]),4,[0,0,-1])}else for(const[t,l]of[[.05,15],[.35,18],[.65,14]]){const p=lerp(e,h,t);k.cloth(p,add(p,[4,-l*.75,l*.65]),4.6,[1,0,-.3])}
  const hp=add(J.hip,[s*5.5,-1,1]),foot=sw?[s*12,3,s>0?22:34]:weak?[s*(s>0?15:11),3,s>0?18:36]:[s*10,3,s>0?24:29],hock=add(foot,[0,10,9]),[kn]=reach(hp,hock,17,17,[s*(weak?.9:.5),.1,-1]);
  k.flesh(hp,kn,9,6,{n:2,k:1.15});k.flesh(kn,hock,5.6,3.4,{n:2});k.flesh(hock,foot,3.4,3,{n:1});k.seam(kn,sub(hock,kn),6.1);k.seam(hock,sub(foot,hock),3.9);k.blade(add(hp,[s*2.5,5,2]),add(kn,mul(o,3.4)),8.5,o,{bend:mul(o,2.6),edge:.8,tn:.6});k.blade(add(kn,mul(o,1)),add(hock,mul(o,2)),5,o,{edge:.7});k.blade(add(hock,[0,-4,-1]),add(hock,[0,6,6]),3.4,[s,0,0],{edge:1,point:.3});
  k.hand(Frame.along(add(foot,[0,-1,1]),add(foot,[s*.6,-1.8,-6]),down),-s,10.5,{curl:[-6,14,18],spread:12,palm:5,w:1.7,thumb:0})});
 // the frill: broad blades of the black sun, her thorns between them
 const fr=new Frame(lerp(J.neck,J.head,.45),[1,0,0]).turn(-J.look[0],J.look[1],J.look[2]);
 for(let i=-5;i<=5;i++){const g=fr.turn(0,0,-i*25.5).move(0,3.5,0).turn(J.flare+(weak?i*i%7*4-8:0),0,0),l=17.4-(Math.abs(i)%2)*.9-(Math.abs(i)>3?1.6:0);k.ribbon([g.at(0,0,0),g.at(0,l*.6,0),g.at(0,l,-.4)],[3.6,9.6,10.4],mul(g.z,-1),{fold:7,edge:.35,cap:1,tn:i%2?.85:.3});
  const q=g.move(0,0,1.4),L=[26,32,28,35,29,33,28,37,27,33,25][i+5],c=k.branch(q.at(0,2,0),q.dir([0,1,0]),L,2.2,q.dir([i<0?-1:1,0,.4]),{twig:i%2});if([-3,-1,2,4].includes(i))k.lamp(c,4+Math.abs(i),1)}
 const H=new Frame(J.head).turn(-J.look[0]-4,J.look[1],J.look[2]);k.face=H.at(0,-1,-7);demon(k,H,J.open);return k.end()}
/** A narrow black wedge with two lights, over a jaw that is too wide for it. */
function demon(k,H,open){k.box(H,[0,2.2,-1.5],[7.6,6.4,8],facet,{rim:1});k.box(H.move(0,3.4,-5).turn(-16,0,0),[0,-.6,-4],[5.4,3.8,8.5],facet,{rim:1});
 k.ribbon([H.at(0,3.6,-13.6),H.at(0,7,-5),H.at(0,10,7)],[2.6,8.4,0],H.dir([0,1,-.25]),{fold:32,edge:.55,tn:.8,point:.15});// brow and crest in one plane
 both(s=>{k.ribbon([H.at(s*1.6,4.4,-11.5),H.at(s*4.8,6.4,-4.5),H.at(s*9.5,10.5,6)],[1.6,4.6,0],H.dir([s,.8,-.2]),{edge:1,tn:.7,point:.2});// brows that sweep back
  k.bar(H.at(s*2.6,3.5,-10.2),H.at(s*4.5,5.1,-4.4),1.5,()=>()=>[...WHITE,1],{hd:2});k.bar(H.at(s*2.5,2.9,-10.2),H.at(s*4.4,4.2,-4.4),1.3,ember,{hd:2});
  k.ribbon([H.at(s*4,3,1),H.at(s*4.4,1.6,-5),H.at(s*2,.6,-12.6)],[4,3.6,1.2],H.dir([s,.1,-.2]),{edge:.6,tn:.6});// cheek
  [[-5,2.4],[-7.2,3.4],[-9.4,2.6],[-11.5,4.6]].forEach(([z,l],i)=>k.fang(H.at(s*(3.6-i*.6),.4,z),H.at(s*(3.5-i*.6),.4-l,z-.5),i==3?3.2:2.5,H.dir([s,0,-1])))});
 k.box(H,[0,-1.8,-2],[6.6,4.4,4],hot);k.box(H,[0,-4.4,-2.6],[5,2,3],ember);k.box(H,[0,.1,-6.5],[4.4,1,8],ember);
 // the jaw: two black blades that run wide and meet in a square chin, a dark red floor, teeth of light
 const W=H.move(0,-1.6,0).turn(-open,0,0),pt=(s,i)=>[[s*4.6,.6,0],[s*6.4,.2,-6.5],[s*4.6,-.2,-14],[s*1,-.4,-16.8]][i];both(s=>{const p=[0,1,2,3].map(i=>W.at(...pt(s,i)));for(let i=0;i<3;i++)k.bar(p[i],p[i+1],[2.4,2.6,2.6][i],facet,{d:[3.4,3.2,3.4][i],front:W.dir([s,0,0]),rim:1});
  k.ribbon([W.at(s*4.6,2,2.5),W.at(s*7.4,-.2,-6),W.at(s*4.4,-3.4,-17)],[3,5.4,0],W.dir([s,-.7,0]),{edge:1,tn:.7});
  [[0,.75,2.6],[1,.25,3.4],[1,.62,4.4],[2,.02,7.6],[2,.62,4.2]].forEach(([i,t,l])=>{const a=add(lerp(p[i],p[i+1],t),W.dir([0,1.2,0]));k.fang(a,add(a,W.dir([s*.5,l,-.6])),l>6?4:3.1,W.dir([s,0,-1]))})});
 k.box(W,[0,-1,-7.5],[8.4,1,13],deep);k.box(W,[0,-.3,-3],[4,.8,5],ember);k.crown(H,8.2,-5.4,5.6)}

// ---- B, the mourner: upright and stooped, with hands as long as a player. The black sun hangs in its torn open breast.
export function mourner2(pose='rest'){const k=new Dark('beast2_b',23),sw=pose=='swipe',weak=pose=='weak';
 const J=sw?{hip:[0,29,10],waist:[-1,41,9],hump:[-2,56,-1],neck:[-3,61,-11],head:[-4,61,-21],yaw:14,roll:8,mask:30}:weak?{hip:[0,18,12],waist:[0,28,13],hump:[1,42,3],neck:[2,45,-8],head:[3,40,-17],yaw:6,roll:16,mask:36}:{hip:[0,30,10],waist:[0,41,14],hump:[0,57,7],neck:[0,62,-4],head:[0,62,-14],yaw:0,roll:7,mask:14};
 const fwd=unit([Math.sin(-J.yaw*R),-.25,-1]),T=Frame.along(J.waist,J.hump,fwd);
 k.flesh(J.hip,J.waist,9,6.5,{n:2,front:fwd});k.flesh(J.waist,T.at(0,6,1),6,8,{n:1,front:fwd});
 k.box(T,[0,11,4.6],[15,16,3.2],facet,{rim:1});k.box(T,[0,10,2.7],[13,14,.8],deep);k.box(T,[0,19.4,1],[20,4.6,9],facet,{rim:1});both(s=>k.box(T,[s*7.6,11,1.4],[2.4,15,5],facet,{rim:1}));
 // the sun in its hollow. The breast has burst open round it like black petals
 const sun=T.at(0,9.4,-2.6);k.ball(sun,5.6,()=>()=>[5,3,4,0],{n:7});for(let i=0;i<18;i++){const l=[2.2,3.4,2,4,2.6,3][i%6],g=new Frame(sun,T.x,T.y,T.z).turn(0,0,i*20);k.box(g,[0,5.6,-2],[2.3,1.3,1],hot);k.box(g,[0,6+l/2,-1.8],[2.2,l,1],streamer)}
 [[22,13,6],[62,14,7],[105,16,7.4],[148,13,6.6],[-24,12,6],[-66,15,7.4],[-110,14,7],[-150,15,6.4]].forEach(([a,l,w],i)=>{const g=new Frame(T.at(0,9.4,0),T.x,T.y,T.z).turn(0,0,-a),u=weak?1.25:1;k.ribbon([g.at(0,6.6,1.5),g.at(0,9.2,-3.4),g.at((i%2?1:-1)*1.2,l*u,-6.5-i%3)],[w*.95,w,0],g.dir([0,.5,-.6]),{fold:20,edge:1,tn:.55})});
 const nk=J.neck;k.flesh(T.at(0,20,0),nk,8,6,{n:1});k.flesh(nk,J.head,6,5,{n:1});
 const z=weak?.55:1,bk=T.dir([0,-.9,.7]);
 k.tongues([[T.at(0,21,5),T.dir([0,1,.5]),17*z,8,bk],[T.at(-4,18,6),T.dir([-.4,.8,.6]),17*z,7,bk],[T.at(4,16,6),T.dir([.4,.8,.6]),15*z,7,bk],[T.at(0,11,6.4),T.dir([0,.6,1]),13*z,6,bk],[T.at(0,3,5),T.dir([.1,.5,1]),10*z,5,bk],[add(nk,[0,3,2]),T.dir([.1,1,.2]),9*z,4.6,T.dir([0,.1,1])]]);
 // her crown stands on the hump: thorns fanned behind the head where her sun was
 const C=new Frame(T.at(0,20,4),T.x,T.y,T.z).turn(sw?24:weak?44:26,0,0);[-86,-64,-44,-24,-6,12,31,50,71,90].forEach((a,i)=>{const g=C.turn(0,0,-a),L=[24,29,25,33,24,31,27,32,26,22][i],c=k.branch(g.at(0,2,0),g.dir([0,1,0]),L,2.6,g.dir([a<0?-1:1,0,.3]),{twig:i%3!=1});if([1,3,6,8].includes(i))k.lamp(c,5+i%4*2,1.1)});
 // the head: a black mask of flat planes, split from brow to chin over a burning mouth
 const H=new Frame(J.head).turn(sw?0:-10,J.yaw,J.roll);k.face=H.at(0,-2,-3);k.box(H,[0,-.6,.6],[7,11,6.4],facet,{rim:1});k.box(H,[0,-2,-2.8],[6.4,10.8,1.2],cleft);
 both(s=>{const g=H.move(s*4.5,0,-2.2).turn(0,s*-J.mask,s*J.mask*.4);k.box(g,[-s*1.9,3.4,-1.6],[3.9,4.6,2],facet,{hd:2,rim:1});k.box(g.turn(0,0,s*7),[-s*1.3,-2.8,-1.6],[2.9,7.6,1.8],facet,{hd:2,rim:1});
  k.ribbon([g.at(-s*3.6,1.4,-2.9),g.at(-s*1,3.8,-2.6),g.at(s*2.6,8.6,2)],[1,3.2,0],g.dir([s*.2,.3,-1]),{edge:1,tn:.9});k.bar(g.at(-s*3.3,.5,-2.9),g.at(-s*.3,2.1,-2.7),1.3,()=>()=>[...WHITE,1],{hd:2});
  k.ribbon([g.at(-s*.9,-1,-2.6),g.at(-s*.7,-5.6,-3.2),g.at(-s*1.6,-11.4,-3.8)],[2.4,3.2,0],g.dir([s*.35,0,-1]),{edge:.9,tn:.8});
  for(let i=0;i<2;i++)k.ribbon([g.at(-s*1.7,-1.6-i*3.4-(s>0?1.5:0),-2.5),g.at(-s*4.6,-3.6-i*3.4-(s>0?1.5:0),-3.1)],[3,0],g.dir([0,0,-1]),{edge:0,hd:3,tn:.5})});k.crown(H,6.2,-3.4,7.4);
 both(s=>{for(const[x,z,l]of[[4.6,-2,17],[5.4,1.6,21],[4.4,4.6,18]])k.cloth(H.at(s*x,5,z),add(H.at(s*(x+1.2),5-l,z),sw?[-4,2,6]:[0,0,1]),3.8,[s,0,z<0?-.6:.3])});
 for(const[x,l]of[[-7,30],[-3,38],[2,35],[6,28]]){const q=T.at(x*1.25,17-l,10);k.cloth(T.at(x,17,7.2),add([q[0],Math.max(2,q[1]),q[2]],[sw?-6:0,0,sw?14:9]),5,[0,0,1])}
 for(const[x,l]of[[-3.4,17],[0,23],[3.2,19]])k.cloth(add(J.hip,[x,2,-4.6]),add(J.hip,[x*1.2,Math.max(1-J.hip[1],2-l),sw?-1:-6]),4,[0,0,-1]);
 both(s=>{const back=weak&&s<0,hp=add(J.hip,[s*5,-1,0]),foot=sw?[s*(s>0?13:12),2.5,s>0?20:-8]:weak?(back?[-10,2.5,36]:[12,2.5,-3]):[s*9.5,2.5,s>0?4:8],hock=add(foot,back?[0,3,-3]:[0,9.5,8]),[kn]=reach(hp,hock,17,16,back?[-.4,-.8,-1]:[s*.6,.1,-1]),o=unit([s*.95,0,.25]);
  k.flesh(hp,kn,7.4,5,{n:2});k.flesh(kn,hock,4.8,3.2,{n:2});k.flesh(hock,foot,3.2,2.8,{n:1});k.seam(kn,sub(hock,kn),5.3);k.seam(hock,sub(foot,hock),3.7);k.blade(add(hp,[s*2,5,-1]),add(kn,mul(o,3)),7.4,add(o,[0,0,-.6]),{bend:mul(o,2),edge:.8,tn:.7});k.blade(add(kn,[0,3,-3]),add(hock,mul(o,1.6)),4.8,add(o,[0,0,-.8]),{edge:.8,tn:.5});
  k.hand(Frame.along(add(foot,[0,-.6,1]),add(foot,[s*.8,-1.2,back?6:-6]),[0,-1,0]),-s,11,{curl:[-6,14,18],spread:12,palm:5,w:1.7,thumb:0});
  for(const[z,l]of[[-4,15],[1,19],[5,17]])k.cloth(add(J.hip,[s*4.8,3,z]),add(J.hip,[s*7.5,3-l,z+(sw?6:2)]),4.6,[s,0,0]);
  const arm=sw&&s==1,sh0=T.at(s*11,19.5,0),goal=arm?[50,60,-19]:sw?[-29,33,10]:weak?[s*27,8,-16+s*3]:[s*25,33,-9+(s>0?-4:2)],[e,h]=reach(sh0,goal,25,25,arm?[.2,1,.7]:weak?[s*1,.7,.9]:[s*1,.1,.8]);
  k.flesh(sh0,e,5.8,3.8,{n:2});k.flesh(e,h,3.9,2.7,{n:2});k.seam(e,sub(h,e),4.4);k.seam(h,sub(h,e),3.4);const q=unit([s,.1,.3]);
  k.blade(add(sh0,[-s*5,2,1]),add(lerp(sh0,e,.9),mul(q,2)),9,add(q,[0,.8,-.3]),{bend:[s*1.5,3.4,0],edge:.8,tn:.8});k.blade(add(e,mul(q,.6)),add(h,mul(q,1.6)),5.4,add(q,[0,0,-.5]),{bend:mul(q,1.6),edge:.8,tn:.6});const el=unit(sub(e,h));k.blade(add(e,mul(el,-4)),add(e,mul(el,10)),4,q,{edge:1,point:.3});
  k.blade(add(sh0,[-s*3,1,1]),add(sh0,[s*5,11,6]),6.4,[-s*.3,.2,-1],{edge:1,point:.18,tn:.7});
  const f=arm?Frame.along(h,add(h,[.85,.2,-.65]),[.3,-.3,-1]):sw?Frame.along(h,add(h,[-.5,-.75,.2]),[.6,-.3,1]):weak?Frame.along(h,add(h,[s*.35,-.2,-1]),[0,-1,0]):Frame.along(h,add(h,[s*.3,-1,-.5]),[-s*.55,0,1]);
  const tp=k.hand(f,arm||weak?-s:s,25,{curl:arm?[-4,16,24]:weak?[-12,14,14]:[4,26,32],spread:arm?14:13,palm:9,w:2.4});if(arm)k.slash={o:[-2,42,-8],tip:tp,sweep:140,w:11};
  for(const[t,l]of[[0,20],[.25,23],[.5,17],[.75,11]]){const p=lerp(e,h,t),d=weak?Math.max(2,Math.min(l,p[1]-1)):l;k.cloth(add(p,[0,-1,1]),add(p,arm?[3,-l*.8,l*.55]:[s*1.5,-d,4]),4.6,arm?[1,0,-.2]:[0,0,-1])}});
 return k.end()}
const R=Math.PI/180;

// ---- C, the leaper: two long legs, a body like a bow, and a sickle of the eclipse for each hand. The small sun is its head.
export function leaper2(pose='rest'){const k=new Dark('beast2_c',37),sw=pose=='swipe',weak=pose=='weak';
 const J=sw?{hip:[0,37,10],chest:[1,48,-9],neck:[2,56,-20],head:[3,59,-31]}:weak?{hip:[0,22,13],chest:[0,28,-7],neck:[1,33,-16],head:[3,30,-27]}:{hip:[0,41,10],chest:[0,49,-9],neck:[0,59,-15],head:[0,64,-24]};
 const down=[0,-1,-.35],up=[0,1,0],mid=lerp(J.hip,J.chest,.5);
 k.flesh(J.hip,mid,8,6,{n:2,front:down});k.flesh(mid,add(J.chest,[0,1,-3]),7,11,{n:2,k:1.2,front:down});k.flesh(J.chest,add(J.chest,[0,2.5,-7]),12,9,{n:1,k:1.1,front:down});k.flesh(add(J.chest,[0,3,-5]),J.neck,7.5,5,{n:2});k.flesh(J.neck,lerp(J.neck,J.head,.6),5,4,{n:1});
 both(s=>{k.blade(add(J.chest,[s*5,5,-10]),add(mid,[s*4,3,5]),9,[s,.6,0],{bend:[s*3,1.5,0],edge:.7,tn:.7});k.blade(add(J.chest,[s*5,-2,-9]),add(mid,[s*2.5,-3,2]),7.5,[s,-.4,-.1],{bend:[s*3,-1.5,0],edge:.9,tn:.5})});
 const tail=sw?[[0,38,16],[-3,40,29],[-9,45,41],[-17,52,51],[-26,60,58]]:weak?[[0,21,20],[2,14,31],[6,7,42],[13,4,52],[22,4,60]]:[[0,41,16],[1,38,29],[3,33,41],[5,31,53],[7,34,64]];for(let i=1;i<tail.length;i++)k.bar(tail[i-1],tail[i],5.6-i*.9,facet,{rim:2});k.blade(tail[3],add(tail[4],sub(tail[4],tail[3])),4.4,up,{edge:1,point:.35});
 for(let i=0;i<tail.length-1;i++)both(s=>{const p=lerp(tail[i],tail[i+1],.4),l=Math.max(2,Math.min(p[1]-1,18-i*2+(s>0?3:0)));k.cloth(add(p,[s*2,0,0]),add(p,[s*(4+i%2*2+(weak?6:0)),-l,9]),4.8,[s,weak?1:0,0])});
 const z=weak?.5:1,N=add(J.neck,[0,2,2]),A=add(J.chest,[0,7,-2]),B=add(mid,[0,4.5,0]),D=add(J.hip,[0,4.5,3]),b=[0,-.1,1];
 k.tongues([[N,[0,1,.4],12*z,5,b],[A,up,18*z,7.4,b],[add(A,[-3,-1,5]),[-.4,1,0],15*z,6.4,b],[add(A,[3,-1,8]),[.4,1,0],13*z,6,b],[B,[0,1,0],12*z,5.4,b],[D,[-.1,1,.1],11*z,5,b],[tail[1],[.1,1,.1],9*z,4.4,b],[tail[2],[0,1,.2],8*z,4,b],[tail[3],[0,1,.2],6*z,3.4,b]]);
 // the head: the eclipse itself
 const H=new Frame(J.head).turn(sw?-6:weak?-24:-8,sw?-8:0,weak?22:0);k.face=J.head;k.ball(J.head,7.6,()=>()=>[6,4,6,0],{n:10});
 for(let i=0;i<20;i++){const g=H.turn(0,0,i*18),l=[3,5,2.5,4,7,3,4.5,3,6,3.5][i%10]*(weak?.6:1);k.box(g,[0,7.8+l/2,1],[2.6,l,1],streamer);k.box(g,[0,8,1],[3,1.6,1],i%3?ember:hot)}
 // no face: one burning slit, eye and mouth at once, with black fangs that close over it
 const gape=sw?3.4:weak?2.6:2.4,V=H.turn(0,0,14);for(let i=-5;i<=5;i++){const y=i*1.12,q=Math.sqrt(1-(y/7.6)**2)*7.6,w=gape*2*Math.cos(i/5.6*Math.PI/2)**.8;const c=Math.abs(i)<4?w*.3:0;if(c)k.box(V,[0,y,-q+.3],[c,1.3,1.8],hot);both(s=>{k.box(V,[s*(c/2+(w-c)/4),y,-q+.35],[(w-c)/2,1.3,1.6],()=>()=>[...RIM[1],1]);k.box(V,[s*(w/2+.35),y,-q+.2],[.8,1.3,1.7],()=>()=>[...RIM[3],1])})}
 both(s=>{for(const[y,l]of s>0?[[3,2.6],[-1.6,3]]:[[1,3],[-3.4,2.4]]){const q=Math.sqrt(1-(y/7.6)**2)*7.6,w=gape*Math.cos(y/6.3*Math.PI/2)**.8;k.ribbon([V.at(s*(w+.9),y+.3,-q-.5),V.at(s*(w+.4-l),y-1.2,-q-1.2)],[3.4,0],V.dir([0,0,-1]),{edge:0,hd:3,tn:.3})}
  // two crescents hold it, broken above and below: black, burning on the inside
  const p=[],ws=[1.6,3.6,4.6,5,4.4,3,0];for(let i=0;i<=6;i++){const a=(194-i*29)*R,r=11.6+i*.55;p.push(H.at(s*Math.sin(a)*r,Math.cos(a)*r,1.5+i*.2))}k.ribbon(p,ws,H.dir([0,0,-1]),{fold:24,edge:1,tn:.55,point:.3,over:.5});
  for(const[i,l]of[[2,8],[3,12],[4,14],[5,11]])k.branch(p[i],unit(sub(p[i],J.head)),l+(s>0?2:0),1.7,H.dir([0,1,0]),{twig:i==4});k.lamp(p[2],weak?3:5,.9);k.bar(J.neck,p[0],2,facet,{rim:2})});
 both(s=>{const hp=add(J.hip,[s*5,-1,1]),foot=sw?[s*10,2.6,s>0?26:-16]:weak?[s*13,2.6,s>0?2:12]:[s*8.5,2.6,s>0?-4:4],hock=add(foot,sw&&s>0?[0,14,11]:weak?[0,8,15]:[0,15.5,9]),[kn]=reach(hp,hock,21,22,weak?[s*.8,.45,-1]:[s*.4,.1,-1]),o=unit([s*.95,0,.3]);
  k.flesh(hp,kn,8.6,5,{n:2,k:1.2});k.flesh(kn,hock,5,3,{n:2});k.flesh(hock,foot,3,2.6,{n:1});k.seam(kn,sub(hock,kn),5.6);k.seam(hock,sub(foot,hock),3.6);k.blade(add(hp,[s*2,5,1]),add(kn,mul(o,3)),8.6,add(o,[0,0,-.3]),{bend:mul(o,2.6),edge:.8,tn:.7});k.blade(add(kn,mul(o,.8)),add(hock,mul(o,1.6)),5,o,{bend:mul(o,1.4),edge:.8,tn:.5});k.blade(add(hock,[0,-5,-1]),add(hock,[0,7,6]),3.6,[s,0,0],{edge:1,point:.3});
  k.hand(Frame.along(add(foot,[0,-.6,1]),add(foot,[s*.8,-1.2,-6]),[0,-1,0]),-s,13,{curl:[-6,14,18],spread:14,palm:5,w:1.9,thumb:0});
  for(const[z,l]of[[-4,15],[1,20],[6,17]])k.cloth(add(J.hip,[s*5,3,z]),add(J.hip,[s*8,3-l,z+(sw?7:3)]),4.8,[s,0,0]);
  const arm=sw&&s==1,sh0=add(J.chest,[s*7,2,-5]),goal=arm?[33,60,-16]:sw?[-24,42,2]:weak?[s*25,16,-10+s*4]:[s*21,43,-17+(s>0?-3:2)],[e,h]=reach(sh0,goal,17,18,arm?[.6,.2,1]:weak?[s*.6,1,.8]:[s*1,-.2,.7]);
  k.flesh(sh0,e,6,4,{n:2});k.flesh(e,h,4,3,{n:2});k.seam(e,sub(h,e),4.6);k.blade(add(sh0,[-s*3,3,0]),add(e,[s*2,0,1]),8,[s,.6,-.2],{bend:[s*2,2.5,0],edge:.8,tn:.8});k.blade(add(sh0,[-s*2,2,1]),add(sh0,[s*6,11,8]),5.6,[-s*.2,.3,-1],{edge:1,point:.2,tn:.6});k.blade(e,add(h,[s*1.4,0,1]),4.8,[s,0,-.3],{edge:.8});
  // the sickle: black and thick at the back, white-hot along the inside
  const g=arm?Frame.along(h,add(h,[1,.2,.1]),[0,-.1,-1]):sw?Frame.along(h,add(h,[-.6,-.6,.5]),[.4,-.3,-1]):weak?Frame.along(h,add(h,[s*.35,-.35,-1]),[-s*1,-.1,0]):Frame.along(h,add(h,[s*.25,-1,-.1]),[-s*.75,0,-.75]);
  const rad=22.5,p=[];for(let i=0;i<=9;i++){const a=(-28+i*17)*R;p.push(g.at(0,rad*(Math.sin(a)+.47),rad*(Math.cos(a)-Math.cos(28*R))))}
  const c=g.at(0,rad*.47,-rad*Math.cos(28*R)),W=[3.4,5.4,7,8,8.2,7.4,5.8,3.8,1.6];
  k.sickle(p,c,W);k.box(g,[0,0,0],[4.4,4,4.4],facet,{rim:1});k.seam(g.at(0,2.2,0),g.y,4);if(arm)k.tip=p[9];
  for(const[t,l]of[[0,13],[.4,16],[.75,11]]){const q=lerp(e,h,t),d=weak?Math.min(l,q[1]-1):l;k.cloth(q,add(q,arm?[3,-l*.8,l*.5]:[s*1,-d,3]),4,[s*.3,0,-1])}});
 if(sw)k.slash={o:[3,52,-10],tip:k.tip,sweep:140,w:10};return k.end()}
Dark.prototype.sickle=function(p,c,W){for(let i=0;i<9;i++){const w=W[i],a=p[i],b=p[i+1],inn=unit(sub(c,lerp(a,b,.5)));this.bar(a,b,1.5,facet,{d:w,front:inn,rim:2,over:.9});
 if(i<8){const o=mul(inn,-w*.25);this.bar(add(a,o),add(b,o),2.8,facet,{d:w*.45,front:inn,rim:2,over:.8})}
 const e=mul(inn,w*.5+.3);this.bar(add(a,e),add(b,e),.9,i>6?()=>()=>[...WHITE,1]:hot,{hd:1,d:1.3,front:inn,over:.5});if(i%3==1){const q=lerp(a,b,.5),o=mul(inn,-w*.4),t=unit(sub(a,b));this.blade(add(q,o),add(add(q,mul(inn,-w*.5-5)),mul(t,5)),3.4,unit(cross(t,inn)),{edge:1,point:.3})}}};
