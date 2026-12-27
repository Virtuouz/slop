// Second round for the beast of the eclipse (#354): not an animal but an essence that has taken a person's shape. The body
// is never drawn whole. All three are the same tense figure, built as a rough angular mesh, whose planes are then set apart,
// left out or cut to slats, so that the eye has to close it. No bones, nothing round but the eclipse itself.
// A plane is a thin box with a picture cut to the plane's outline: black outside, the light of the corona on the inside.
import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{rng}from'../../../mob-affixes/art/scripts/lib.mjs';
import{Kit,Frame,RIM,reach,add,sub,mul,dot,cross,len,unit,lerp}from'./morwenna_beast_ideas.mjs';

const WHITE=[255,240,214],HOT=[255,206,142],NONE=[0,0,0,0,0];
/** Light by heat: 1 is the white core, 0 the last dark red of the corona. */
const burn=h=>h>.86?WHITE:h>.66?HOT:h>.46?RIM[1]:h>.24?RIM[2]:h>.06?RIM[3]:[82,13,16];
const inside=(out,x,y)=>{let k=false;for(let i=0,j=out.length-1;i<out.length;j=i++){const[a,b]=out[i],[e,d]=out[j];if(b>y!=d>y&&x<(e-a)*(y-b)/(d-b)+a)k=!k}return k};
/** A plane of essence, cut to an outline (0..1 both ways). heat: the light on its inner side; ember: how much of its edge burns. */
const plane=(out,{heat=.4,ember=.12,front=null,fade=0,vein=0,tooth=0}={})=>(f,w,h,r)=>{if(f!='north'&&f!='south')return()=>NONE;const tone=r(),slant=r()*3-1.5,seed=r()*9;
 const at=(i,j)=>inside(out,f=='north'?1-(i+.5)/w:(i+.5)/w,1-(j+.5)/h),g=[...Array(w*h)].map(()=>r());
 return(i,j)=>{if(!at(i,j))return NONE;const n=g[j*w+i];if(fade&&n<fade*(1-(j+.5)/h))return NONE;const edge=!at(i,j+1)||!at(i+1,j),top=!at(i,j-1);
  const X=Math.abs((i+.5)/w-.5),Y=Math.abs((j+.5)/h-.5),lit=k=>[...burn(k+.1-Math.max(X,Y*.8)*.62+(n-.5)*.07),1];
  if(tooth){const y=(j+.5)/h;return[...burn(.98-y*.66+(n-.5)*.08),1]}if(front!=null)return lit(f=='south'?heat:front);if(f=='south'&&(!vein||(X<vein&&!edge&&!top)))return lit(heat);
  if(edge&&Math.sin(i*.9+j*.7+seed)>1-ember*4)return[...burn(.5+n*.2),1];
  let c=mix([13,9,12],[43,29,33],tone*tone);if(Math.floor(j+i*slant+seed*7)%6==0)c=sh(c,1.45);if(top)c=sh(c,1.8);return[...sh(c,.85+n*.3),0]}};
const light=heat=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>[...burn(heat+(g[y*w+x]-.5)*.1),1]};

class Essence extends Kit{
 constructor(id,seed,k){super(id,seed);this.k=k;this.q=rng(seed*7)}
 /** Units of the figure, made larger or smaller about the ground. */
 box(f,c,s,mat,o){super.box(new Frame(mul(f.o,this.k),f.x,f.y,f.z),mul(c,this.k),mul(s,this.k),mat,o)}
 /** One plane through three or more points. shrink: towards its middle, out: moved off along its outer side. */
 poly(p,away,{shrink=1,out=0,tumble=0,shift=[0,0,0],...o}={}){const m=mul(p.reduce(add),1/p.length);let n=unit(cross(sub(p[1],p[0]),sub(p[2],p[0])));if(dot(n,sub(m,away))<0)n=mul(n,-1);
  let e=[0,0,0];p.forEach((v,i)=>{const d=sub(p[(i+1)%p.length],v);if(len(d)>len(e))e=d});e=unit(sub(e,mul(n,dot(e,n))));if(e[1]<0)e=mul(e,-1);const z=mul(n,-1);let f=new Frame(add(add(m,mul(n,out)),shift),cross(e,z),e,z);
  const L=p.map(v=>{const d=mul(sub(v,m),shrink);return[dot(d,f.x),dot(d,f.y)]}),x0=Math.min(...L.map(v=>v[0])),x1=Math.max(...L.map(v=>v[0])),y0=Math.min(...L.map(v=>v[1])),y1=Math.max(...L.map(v=>v[1]));if(x1-x0<.4||y1-y0<.4)return;
  const t=()=>(this.q()-.5)*2*tumble;f=f.turn(t(),t(),t());this.box(f,[(x0+x1)/2,(y0+y1)/2,0],[x1-x0,y1-y0,.35],plane(L.map(([x,y])=>[(x-x0)/(x1-x0),(y-y0)/(y1-y0)]),o),{hd:2})}
 /** A sliver that has come loose. */
 sliver(p,d,l,w,o={}){const u=unit(d),s=unit(cross(u,[this.q()-.5,this.q()-.5,this.q()-.5]));this.poly([add(p,mul(u,-l*.35)),add(p,mul(s,w)),add(p,mul(u,l*.65)),add(p,mul(s,-w*.7))],add(p,cross(u,s)),{ember:.2,...o})}
 line(a,b,w,heat){this.bar(a,b,w,light(heat),{hd:1})}}

// ---- the figure: a stretched person, all joints given. Lengths stay the same in every pose.
const POSE={
 rest:{pel:[0,32,2],waist:[0,37,1.4],chest:[0,46.5,-1.5],neck:[0,54,-4.6],yaw:0,lean:14,head:[4,0,0],jaw:46,hand:[[17,25,-8],[-16,28,-12]],foot:[[7.5,0,7],[-7,0,-6]],palm:[[.25,-1,-.35],[-.2,-1,-.5]],spread:15,curl:16},
 swipe:{pel:[0,26,2],waist:[.6,30.8,.4],chest:[1.4,39.6,-4.4],neck:[1,46.6,-9],yaw:-34,lean:24,head:[-6,16,6],jaw:60,hand:[[31,49,-12],[-17,30,9]],foot:[[10,0,20],[-9,0,-13]],palm:[[.9,.2,-.35],[-.6,-.5,.5]],spread:20,curl:9},
 weak:{pel:[0,18,4],waist:[0,22.8,2.6],chest:[.6,31.4,-3],neck:[1.6,37.6,-8.4],yaw:6,lean:38,head:[-34,10,12],jaw:46,hand:[[13,9,-13],[-17,11,-2]],foot:[[8,0,19],[-7,0,-9]],palm:[[.1,-.7,-.8],[-.4,-1,-.2]],spread:12,curl:26},
 run:{pel:[0,29,2],waist:[0,33.6,-.4],chest:[0,41.4,-6.4],neck:[0,47.4,-12],yaw:16,lean:36,head:[14,0,0],jaw:42,hand:[[14,31,15],[-13,35,-23]],foot:[[5,9,24],[-4,0,-15]],palm:[[.2,-.3,1],[-.1,-.2,-1]],spread:12,curl:12}};
const both=fn=>[1,-1].forEach((s,i)=>fn(s,i));
/** The figure as planes: {p, away, part, t: 0 at the trunk to 1 at the end}. Lines are the middle of each part. */
function figure(pose){const J=POSE[pose],planes=[],lines=[],T=new Frame(J.chest).turn(-J.lean,J.yaw,0),P=new Frame(J.pel).turn(0,J.yaw*.3,0),W=Frame.along(J.waist,J.chest,T.dir([0,0,-1]));
 const ring=(f,y,w,d)=>[[0,-d],[w,-d*.4],[w*.72,d*.7],[0,d],[-w*.72,d*.7],[-w,-d*.4]].map(([x,z])=>f.at(x,y,z)),dia=(f,y,w,d)=>[[0,-d],[w,0],[0,d],[-w,0]].map(([x,z])=>f.at(x,y,z));
 const skin=(part,rings,t0=0,t1=0)=>{const mids=rings.map(r=>mul(r.reduce(add),1/r.length));for(let i=1;i<rings.length;i++)for(let j=0;j<rings[0].length;j++){const k=(j+1)%rings[0].length,away=lerp(mids[i-1],mids[i],.5);planes.push({p:[rings[i-1][j],rings[i-1][k],rings[i][k],rings[i][j]],away,part,side:j,t:t0+(t1-t0)*(i-.5)/(rings.length-1)})}lines.push({part,pts:mids,rings,t0,t1})};
 skin('hip',[ring(P,-3.6,2.2,1.8),ring(P,.4,4.6,3),ring(W,-.4,2.4,1.9)],.45,.25);skin('chest',[ring(W,0,2.3,1.9),ring(T,-3.4,5.2,3.6),ring(T,2.2,8.6,4.2),ring(T,5,3.6,2.4)],.15,0);
 skin('neck',[dia(Frame.along(T.at(0,4,-.6),J.neck,T.dir([0,0,-1])),0,2.2,2),dia(Frame.along(T.at(0,4,-.6),J.neck,T.dir([0,0,-1])),len(sub(J.neck,T.at(0,4,-.6))),1.7,1.7)]);
 planes.splice(0,planes.length,...planes.filter(p=>p.part!='neck'||p.side==1||p.side==2));
 const hands=[];both((s,i)=>{const sh0=T.at(s*9,2.4,0),[e,h]=reach(sh0,J.hand[i],15,16.5,pose=='swipe'&&s>0?[.3,.6,1]:[s*.9,.1,1]),A=Frame.along(sh0,e,[0,0,-1]),B=Frame.along(e,h,[0,0,-1]);
  skin('upper'+s,[dia(A,-1.4,1.9,1.9),dia(A,3.6,2.6,2.5),dia(A,14.6,1.2,1.2)],.25,.5);skin('fore'+s,[dia(B,-.8,1.3,1.5),dia(B,4.4,2.6,2.6),dia(B,16.2,1,1)],.5,.75);
  // a shoulder like a blade
  planes.push({p:[T.at(s*4.5,5.2,-2.4),T.at(s*13,7.4,5),T.at(s*8,1,-3.4)],away:T.at(s*7,1,2),part:'shoulder',t:.1},{p:[T.at(s*4.5,5.2,3),T.at(s*13,7.4,5),T.at(s*8,1,3.6)],away:T.at(s*7,1,0),part:'shoulder',t:.1},{p:[T.at(s*4.5,5.2,-2.4),T.at(s*13,7.4,5),T.at(s*4.5,5.2,3)],away:T.at(s*7,1,0),part:'shoulder',t:.1});
  const H=Frame.along(h,add(h,J.palm[i]),[-s*.3,0,1]);hands.push(H);planes.push({p:[H.at(-1.5,0,0),H.at(1.5,0,0),H.at(2.2,4,0),H.at(-2.2,4,0)],away:H.at(0,2,-3),part:'hand'+s,t:.8});
  [-1.5,-.5,.5,1.5].forEach((x,n)=>{const F=H.move(x*1.25,3.8,0).turn(J.curl,0,-x*J.spread),l=[8,10.5,10,7.5][n],G=F.move(0,l*.45,0).turn(J.curl,0,0);planes.push({p:[F.at(-.75,0,0),F.at(.75,0,0),F.at(.95,l*.45,0),F.at(-.95,l*.45,0)],away:F.at(0,2,-3),part:'finger'+s,t:.86},{p:[G.at(-.95,.4,0),G.at(.95,.4,0),G.at(0,l*.62,0)],away:G.at(0,2,-3),part:'finger'+s,t:.96});if(n==1)hands[i].tip=G.at(0,l*.6,0)});
  const F=H.move(-s*1.8,.8,0).turn(J.curl,0,s*42);planes.push({p:[F.at(-.8,0,0),F.at(.8,0,0),F.at(0,6.4,0)],away:F.at(0,2,-3),part:'finger'+s,t:.9});
  // legs end in points: it stands on the tips of two blades
  const hp=P.at(s*3.1,-1.6,0),ank=add(J.foot[i],[0,5.4,1.6]),[kn,an]=reach(hp,ank,15.6,15.6,[s*.4,.1,-1]),C=Frame.along(hp,kn,[0,0,-1]),D=Frame.along(kn,an,[0,0,-1]),tip=add(J.foot[i],[s*.5,.3,-3.6]);
  skin('thigh'+s,[dia(C,-1,2.5,2.4),dia(C,4.4,3.2,3.1),dia(C,15.4,1.5,1.5)],.3,.55);skin('shin'+s,[dia(D,-1,1.8,2.1),dia(D,4.4,2.2,2.4),dia(D,15.4,.9,1)],.55,.8);
  planes.push({p:[add(an,[-1.1,.4,-.4]),add(an,[1.1,.4,-.4]),tip],away:add(an,[0,-3,3]),part:'foot',t:.92},{p:[add(an,[s*.9,.6,1]),add(an,[s*.4,-4.6,1.4]),tip],away:add(an,[-s*3,0,0]),part:'foot',t:.92},{p:[add(an,[-s*.9,.6,1]),add(an,[-s*.4,-4.6,1.4]),tip],away:add(an,[s*3,0,0]),part:'foot',t:.95})});
 const N=new Frame(J.neck).turn(-J.lean*.25+J.head[0],J.yaw*.35+J.head[1],J.head[2]);return{J,T,P,W,N,planes,lines,hands}}

/** The head, the same idea in all three: planes without a face, two slits of light, and a lower jaw far too large, hung open.
 * style: how each plane is set (options of poly). */
function head(k,N,open,style,{teeth=HOT,slack=0}={}){const m=[0,4,0],P=(...p)=>p.map(v=>N.at(...v)),away=N.at(...m),put=(p,o={})=>k.poly(P(...p),away,{...style,...o,...(style.split&&p[0]==T?{shift:N.dir([style.split,style.split*.62+.3,.2])}:{})});
 const T=[0,11.4,6.4],B=[0,7.6,-5.4],LIP=[0,2.6,-6.2];both(s=>{const te=[s*3.9,8.4,2.4],br=[s*3.9,7.4,-2.8],ch=[s*3.1,2.7,-4],hi=[s*3.8,2.8,1.8],ba=[0,4.4,5];
  put([T,B,br]);put([T,br,te]);put([br,B,LIP,ch]);put([te,br,ch,hi]);put([T,te,ba]);put([te,hi,ba]);
  // an eye: a slit that rises outward, a little proud of the plane it lies in
  k.line(N.at(s*1.2,5.2,-5.75),N.at(s*3.1,6.1,-4.6),s>0?.62:.5,1);
  // upper teeth: black points before the light
  for(let i=0;i<3;i++){const a=lerp(LIP,ch,i/3),b=lerp(LIP,ch,(i+1)/3),c=add(lerp(a,b,.5),[0,-[3,4.6,2.8][i],.2]);k.poly(P(a,b,c),N.at(0,1,0),{ember:.05,heat:.6})}
  for(let i=0;i<3;i++){const a=lerp(ch,hi,i/3.4),b=lerp(ch,hi,(i+.9)/3.4);k.poly(P(a,b,add(lerp(a,b,.5),[0,-[2.6,2,1.4][i],0])),N.at(0,1,0),{ember:.05,heat:.6})}});
 // the jaw turns about the ears
 const W=N.move(0,2.4,1.2).turn(-open,slack*8,slack*14),Q=(...p)=>p.map(v=>W.at(...v)),in_=W.at(0,-1,-4),jaw=(p,o={})=>k.poly(Q(...p),in_,{...style,heat:.1,...o}),chins=s=>[[s*1.1,-.8,-12.6],[s*.9,-5,-10]];
 both(s=>{const[chin,cb]=chins(s),h=[s*4.5,.4,.4],c=[s*5.7,.2,-7],b=[s*3.6,-4.4,-5.2];jaw([h,c,b],{ember:.3});jaw([c,chin,cb,b],{ember:.3});jaw([h,b,[0,-3.4,-1]],{});
  // lower teeth of light, the long ones at the corners
  const row=[[h,c,.36,.66,1.9],[h,c,.7,1,2.8],[c,chin,-.04,.36,6.6],[c,chin,.4,.66,3],[c,chin,.66,1,5]];for(const[p,q,u,v,l]of row){const a=lerp(p,q,u),e=lerp(p,q,v);k.poly(Q(a,e,add(lerp(a,e,.5),[s*.4,l,-.4])),W.at(0,2,-5),{tooth:1,ember:0})}
  // the torn corner of the mouth: strands of light from the cheek to the jaw
  const up=N.at(s*3.4,2.2,-2.6),dn=W.at(s*3.8,.2,-4.2);for(let i=0;i<3;i++){const a=lerp(up,N.at(s*3.6,2.3,1),i/3),b=lerp(dn,W.at(s*3.8,.2,0),i/3);k.line(a,b,[.4,.6,.8][i],[.16,.26,.36][i])}});
 // light from inside: the throat, and the floor of the jaw
 k.poly([N.at(-3.6,2.8,-.2),N.at(3.6,2.8,-.2),W.at(3.8,-1.6,-1.6),W.at(-3.8,-1.6,-1.6)],N.at(0,0,8),{heat:.7,front:.9,ember:0});k.poly(Q([-4,-1.4,-1.5],[4,-1.4,-1.5],[4.6,-1.6,-6.6],[0,-2.8,-10.4],[-4.6,-1.6,-6.6]),W.at(0,-6,-5),{heat:.1,front:.06});
 return W}
/** The small eclipse itself: a black disk before a ring of light, always seen whole from the front and the back. */
function eclipse(k,f,r){const disk=(q0,q1,h)=>(ff,w,hh,rr)=>(i,j)=>{if(ff!='north'&&ff!='south')return NONE;const x=(i+.5)/w*2-1,y=(j+.5)/hh*2-1,d=Math.hypot(x,y),a=Math.atan2(y,x);const o=q1+(h?Math.max(0,Math.sin(a*5+1))**4*.2:0);return d<q0||d>o?NONE:h?[...burn(1.05-(d-q0)*2.1),1]:[5,3,4,0]};
 k.box(f,[0,0,0],[r*2.9,r*2.9,.4],disk(.55,.8,1),{hd:2});for(const z of[-.5,.5])k.box(f,[0,0,z],[r*2.9,r*2.9,.2],disk(0,.6,0),{hd:2})}

// ---- 1, the vessel: plates that float round a core and never close
export function vessel(pose='rest'){const k=new Essence('essence_1',41,.95),F=figure(pose),weak=pose=='weak';const q=k.q;
 // only broken threads of light run through the limbs; the breast is open, and the eclipse hangs in it
 for(const L of F.lines)if(L.part!='chest'&&L.part!='neck')for(let i=1;i<L.pts.length;i++){const a=L.pts[i-1],b=L.pts[i];k.line(lerp(a,b,.12),lerp(a,b,weak?.4:.8),(.85-L.t0*.4)*(L.part=='hip'?1.6:1),weak?.2:.5-L.t0*.35)}
 for(const p of F.planes){const far=p.t,small=/finger|hand|foot/.test(p.part),big=/chest|shoulder/.test(p.part);if(p.part=='chest'&&p.t<.09&&p.t>.03&&(p.side==0||p.side==5))continue;const slip=weak?[(q()-.5)*1.2,-q()*(.6+far*2),(q()-.5)*1.2]:[0,0,0];
  const o={shrink:(small?.94:.9-far*.08)-(weak?.05:0),out:(small?0:.7+q()*.9+(big?.4:0))*(weak?1.9:1),tumble:(small?2:6)*(weak?2:1),heat:.72-far*.55,ember:.08,shift:slip,...(small?TIP:far>.2?{vein:.24}:{})};
  if(p.p.length==4&&/chest|hip/.test(p.part)){const c=.3+q()*.4,[a,b,d,e]=p.p,m=lerp(a,b,c),n=lerp(e,d,1-c);k.poly([a,m,n,e],p.away,o);k.poly([m,b,d,n],p.away,{...o,out:o.out+.7})}
  else if(p.p.length==4&&!small){const[a,b,d,e]=p.p,c=q()*.3;k.poly(q()<.5?[lerp(a,e,c),b,d,e]:[a,lerp(b,d,c),d,e],p.away,o)}else k.poly(p.p,p.away,o)}
 eclipse(k,new Frame(F.T.at(0,-.6,-3.4),F.T.x,F.T.y,F.T.z),weak?2.2:3.3);
 head(k,F.N,F.J.jaw,{shrink:weak?.84:.9,out:weak?.9:.55,tumble:weak?9:3,heat:.62},{slack:weak?1:0});
 // what comes loose drifts back and up from the shoulders, elbows and heels
 for(let i=0;i<26;i++){const p=F.planes[Math.floor(q()*F.planes.length)],m=mul(p.p.reduce(add),1/p.p.length),d=weak?[(q()-.5)*7,-q()*m[1]*.8,(q()-.5)*7]:[(q()-.5)*4,1+q()*5,2+q()*7];k.sliver(add(m,d),[q()-.5,1,.6],1.6+q()*2.4,.5+q()*.5,{heat:.5})}
 return done(k,F)}
// ---- 2, the wound: head, chest and forearms are dense and black; everything between tears away into slivers
/** For hands and feet, which are single planes: only a vein of light on the back. */
const TIP={vein:.17,heat:.45};
export function wound(pose='rest'){const k=new Essence('essence_2',59,.95),F=figure(pose),weak=pose=='weak',q=k.q;
 const dense=p=>/chest|shoulder|fore|hand|neck/.test(p),flow=(m,t)=>add(mul([0,.35,1],t*5),mul(sub(m,F.J.pel),t*.05));
 for(const p of F.planes){const m=mul(p.p.reduce(add),1/p.p.length);
  if(dense(p.part)||/finger/.test(p.part)){k.poly(p.p,p.away,{shrink:weak?.84:1.0,out:weak?.6+q()*.8:0,tumble:weak?9:0,heat:.6,ember:/chest|fore/.test(p.part)?.1:.04,shift:weak?[0,-q()*2,0]:[0,0,0],...(/hand|finger/.test(p.part)?TIP:{})});continue}
  if(p.part=='foot'){k.poly(p.p,p.away,{shrink:.9,ember:.15,...TIP});continue}
  // long slivers that keep the line of the limb: the front ones stay, the ones behind blow back
  const back=p.side==2||(p.part=='hip'&&p.side>1&&p.side<4),[a,b,d,e]=p.p;for(let i=0;i<2;i++){if(q()<(p.t-.3)*.42)continue;const u=i/2+.05,v=(i+1)/2-.05-p.t*.08,s=back?.75:.12,sh0=mul(flow(m,s*(.5+q()*.8)),weak?.3:1),cut=q()*.3;
   k.poly([lerp(lerp(a,b,u),lerp(e,d,u),cut),lerp(lerp(a,b,v),lerp(e,d,v),q()*.12),lerp(lerp(a,b,(u+v)/2),lerp(e,d,(u+v)/2),1.12)],p.away,{shrink:weak?.8:.98,tumble:weak?10:back?10:3,ember:.1,heat:.4,vein:.26,shift:weak?add(sh0,[0,-q()*4,0]):sh0})}}
 for(const L of F.lines)if(!dense(L.part))for(let i=1;i<L.pts.length;i++)k.line(L.pts[i-1],lerp(L.pts[i-1],L.pts[i],weak?.5:.9),.7,.3);
 // cracks in the breast: one white wound, from the collar to the waist
 const w=[[.4,4.4,-3.2],[-1.6,1.8,-4.7],[1,-.4,-4.5],[-.8,-3,-4.1],[.5,-6.4,-3]].map(v=>F.T.at(...v));for(let i=1;i<w.length;i++)k.line(w[i-1],w[i],weak?2.2:1.2-(i*.12),.95);
 head(k,F.N,F.J.jaw,{shrink:weak?.86:1,out:weak?.8:0,tumble:weak?9:0,heat:.7},{slack:weak?1:0});
 // her veil: from the crown of the head and the shoulders it streams back in long blades, wider apart the farther they are
 const back=weak?[0,-1,.35]:pose=='rest'?[0,-.42,1]:[0,.12,1];for(let r=0;r<4;r++)for(let i=-3;i<=3;i++){if(q()<r*.13)continue;const o=add(F.N.at(i*1.5,10-Math.abs(i)*1.7,3.4),add(mul(back,r*6.4),[i*r*1.15,-r*r*.5,0]));k.sliver(o,add(back,[i*.07,(q()-.5)*.16,0]),9-r*1.3,1.5-r*.28,{heat:.45,ember:.14+r*.05,tumble:r*5})}
 both(s=>{for(let r=0;r<4;r++)k.sliver(add(F.T.at(s*(12+r),5.4,3),mul(back,r*5)),add(back,[s*.15,.1,0]),8-r*1.4,1.3-r*.22,{heat:.45,ember:.2})});
 return done(k,F)}
// ---- 3, the cut: a black figure cut through by one and the same slant. The pieces have slid along the cuts, some are
// gone, and light stands in every gap
export function cut(pose='rest'){const k=new Essence('essence_3',73,.95),F=figure(pose),weak=pose=='weak',q=k.q,N=unit([.86,1,.12]);
 for(const L of F.lines){if(L.part=='neck')continue;const S=L.rings[0].length,first=L.pts[0],last=L.pts.at(-1),d=unit(sub(last,first)),chest=/chest/.test(L.part),n=unit(add(mul(dot(d,N)<0?mul(N,-1):N,chest?2.6:1.05),mul(d,chest?.4:1))),val=p=>dot(p,n);
  const lines=[...Array(S)].map((_,j)=>L.rings.map(g=>g[j])),lo=Math.min(...L.rings[0].map(val)),hi=Math.max(...L.rings.at(-1).map(val)),marks=chest?[.41,.68]:/hip/.test(L.part)?[.42]:/shin|fore/.test(L.part)?[.27,.52,.78]:[.36,.7];
  /** Where a line of the skin meets a cut, and the corners it passes on the way. */
  const meet=(l,c)=>{if(c<=val(l[0]))return l[0];for(let i=1;i<l.length;i++)if(val(l[i])>=c)return lerp(l[i-1],l[i],(c-val(l[i-1]))/(val(l[i])-val(l[i-1])||1));return l.at(-1)},pass=(l,a,b)=>l.slice(1,-1).filter(p=>val(p)>a+.3&&val(p)<b-.3);
  const cuts=[-.02,...marks.map(m=>m+(q()-.5)*.08),1.02].map(m=>lo+(hi-lo)*m),side=unit(cross(n,F.T.z)),gap=weak?1.3:chest?.55:.5;
  for(let c=1;c<cuts.length;c++){const a=cuts[c-1]+(c>1?gap:0),b=cuts[c]-(c<cuts.length-1?gap:0),t=L.t0+(L.t1-L.t0)*(c-.5)/(cuts.length-1),slide=mul(side,((c%2?1:-1)*(chest?1.1:.35+t*1.1)+(q()-.5)*.6)*(weak?2.6:1)),shift=weak?add(slide,[0,-q()*2.4,0]):slide,heat=.72-t*.45;
   const top=lines.map(l=>meet(l,a)),bot=lines.map(l=>meet(l,b)),mid=mul([...top,...bot].reduce(add),1/S/2);
   // one piece of an arm and one of a leg are missing: only the light still holds their place
   if((L.part=='upper-1'&&c==2)||(L.part=='shin1'&&c==2)||(L.part=='fore1'&&c==3&&weak)){for(let i=0;i<7;i++)k.sliver(add(mid,[(q()-.5)*4.5,(q()-.5)*5,q()*5-.5]),add(d,[(q()-.5)*.5,0,.2]),2.2+q()*2.2,.6+q()*.5,{heat:.4,vein:.3});continue}
   for(let j=0;j<S;j++){const e=(j+1)%S;k.poly([top[j],...pass(lines[j],a,b),bot[j],bot[e],...pass(lines[e],a,b).reverse(),top[e]],mid,{shift,shrink:1,heat:.5,ember:.05,tumble:weak?4:0})}
   if(c>1)k.poly(top,mid,{shift,heat,front:heat,shrink:.96});if(c<cuts.length-1)k.poly(bot,mid,{shift,heat,front:heat,shrink:.96})}
  k.line(first,lerp(first,last,weak?.6:1),(chest?1.6:.7-L.t0*.2)*(weak?.6:1),chest?.8:.3)}
 for(const p of F.planes)if(/shoulder|hand|finger|foot/.test(p.part))k.poly(p.p,p.away,{shrink:weak?.84:.96,out:weak?.6:.1,tumble:weak?9:0,ember:.08,heat:.4,shift:weak?[0,-q()*2,0]:[0,0,0],...(p.part=='shoulder'?{}:TIP)});
 head(k,F.N,F.J.jaw,{shrink:weak?.86:.99,out:weak?.7:.05,tumble:weak?7:0,heat:.65,split:weak?2.6:1.3},{slack:weak?1:0});
 // a corona of straight rays behind the head, broken where the moon would stand before it
 const C=F.N.move(0,6,6.5);for(let i=0;i<17;i++){const a=-128+i*16,l=[9,5,13,6,10,4,15,7,11][i%9],g=C.turn(0,0,-a),r0=8.4;if(i==4||i==11||weak&&i%3)continue;k.poly([g.at(-.75,r0,0),g.at(.75,r0,0),g.at(0,r0+l,1.5)],g.at(0,r0,6),{heat:.55,front:i%2?.42:.62,shift:weak?[0,-4,0]:[0,0,0]})}
 return done(k,F)}
const done=(k,F)=>{const m=k.done();return Object.assign(m,{head:mul(F.N.at(0,0,-4),k.k),slash:{o:mul(F.T.at(0,2,0),k.k),tip:mul(F.hands[0].tip,k.k),sweep:132,w:7}})};
