// What moves Morwenna's last form: poses are given as places of hands and feet and turns of the spine, and this finds the
// turn of every bone. Limbs are bent by their lengths, so a planted foot stays where it is. The veil, lanterns, sleeves and skirt are not
// posed at all: they hang from the body as weights and follow it.
import{Frame,reach,add,sub,mul,dot,cross,len,unit,lerp}from'./morwenna_beast_ideas.mjs';

const R=Math.PI/180;
// ---- turns as three rows
const I=[[1,0,0],[0,1,0],[0,0,1]],mm=(a,b)=>a.map(r=>[0,1,2].map(j=>r[0]*b[0][j]+r[1]*b[1][j]+r[2]*b[2][j])),tr=a=>[0,1,2].map(i=>[a[0][i],a[1][i],a[2][i]]),mv=(a,v)=>a.map(r=>dot(r,v));
const about=(u,deg)=>{const a=deg*R,c=Math.cos(a),s=Math.sin(a),[x,y,z]=u,k=1-c;return[[c+x*x*k,x*y*k-z*s,x*z*k+y*s],[y*x*k+z*s,c+y*y*k,y*z*k-x*s],[z*x*k-y*s,z*y*k+x*s,c+z*z*k]]};
const turn=([x,y,z])=>mm(about([0,0,1],z),mm(about([0,1,0],y),about([1,0,0],x)));
const euler=m=>[Math.atan2(m[2][1],m[2][2])/R,-Math.asin(Math.max(-1,Math.min(1,m[2][0])))/R,Math.atan2(m[1][0],m[0][0])/R];
/** The same turn written with angles close to those before, so that nothing spins on its way. */
const near=(e,b)=>{const c=[e,[e[0]+180,180-e[1],e[2]+180]].map(q=>q.map((v,i)=>v-360*Math.round((v-b[i])/360))),d=q=>q.reduce((t,v,i)=>t+Math.abs(v-b[i]),0);return d(c[0])<=d(c[1])?c[0]:c[1]};
const basis=f=>tr([f.x,f.y,f.z]),align=(a,b)=>{const u=unit(a),v=unit(b),x=cross(u,v),l=len(x);return l<1e-6?I:about(mul(x,1/l),Math.atan2(l,dot(u,v))/R)};
/** A turn as four numbers, for going evenly from one to another. */
const quat=m=>{const t=m[0][0]+m[1][1]+m[2][2];let q;if(t>0){const s=Math.sqrt(t+1)*2;q=[s/4,(m[2][1]-m[1][2])/s,(m[0][2]-m[2][0])/s,(m[1][0]-m[0][1])/s]}
 else{const i=m[0][0]>m[1][1]&&m[0][0]>m[2][2]?0:m[1][1]>m[2][2]?1:2,j=(i+1)%3,k=(i+2)%3,s=Math.sqrt(1+m[i][i]-m[j][j]-m[k][k])*2;q=[(m[k][j]-m[j][k])/s,0,0,0];q[i+1]=s/4;q[j+1]=(m[j][i]+m[i][j])/s;q[k+1]=(m[k][i]+m[i][k])/s}return q};
const unquat=q=>{const l=Math.hypot(...q),[w,x,y,z]=q.map(v=>v/l);return[[1-2*(y*y+z*z),2*(x*y-w*z),2*(x*z+w*y)],[2*(x*y+w*z),1-2*(x*x+z*z),2*(y*z-w*x)],[2*(x*z-w*y),2*(y*z+w*x),1-2*(x*x+y*y)]]};
/** How a blade is held: where it points from the hand, and where its cutting edge looks. */
export const held=(way,edge)=>quat(basis(Frame.along([0,0,0],way,edge)));

// ---- curves
/** A curve through keys [time, numbers] that never overshoots them and stands still where two are alike. */
export function curve(keys){const n=keys.length,dim=keys[0][1].length;if(n==1)return()=>keys[0][1];
 const h=keys.slice(1).map((k,i)=>k[0]-keys[i][0]),D=h.map((d,i)=>keys[i+1][1].map((v,j)=>(v-keys[i][1][j])/d));
 const M=keys.map((_,i)=>[...Array(dim)].map((_,j)=>{if(!i||i==n-1)return 0;const a=D[i-1][j],b=D[i][j];return a*b<=0?0:3*(h[i-1]+h[i])/((2*h[i]+h[i-1])/a+(h[i]+2*h[i-1])/b)}));
 return t=>{let i=keys.findIndex(k=>k[0]>t);if(i<0)return keys[n-1][1];if(!i)return keys[0][1];i--;const u=(t-keys[i][0])/h[i],u2=u*u,u3=u2*u;
  return keys[i][1].map((v,j)=>v*(2*u3-3*u2+1)+M[i][j]*h[i]*(u3-2*u2+u)+keys[i+1][1][j]*(3*u2-2*u3)+M[i+1][j]*h[i]*(u3-u2))}}
/** How a snap runs, from 0 to 1 in a tenth of a second: a sharp start, a fifth too far, and still again after another tenth. */
const snapped=t=>t<=0?0:1-Math.exp(-16*t)*(Math.cos(31*t)+16/31*Math.sin(31*t));
/** Each target is snapped to: smooth in every picture, however fast. */
export function snaps(list){const zero=[].concat(list[0][1]).map(()=>0);return t=>{let v=zero,last=zero;for(const[at,to]of list){if(t<=at)break;const next=[].concat(to),k=snapped(t-at);v=v.map((x,i)=>x+(next[i]-last[i])*k);last=next}return v}}
/** From one side to the other and back in a round of L seconds, with a snap each time. -1 to 1 */
export const sway=(L,ph=0,f=1)=>t=>{const x=((t/L+ph)*f%1+1)%1*2,h=Math.floor(x);return(h?-1:1)*(2*snapped((x-h)*L/f/2)-1)};
/** A tremble that never quite stops, in a clip of L seconds. Each i trembles by itself. -1 to 1 */
export const tremble=(L,i)=>t=>{const w=f=>Math.sin((Math.round(f*L)*t/L+i*.37)*2*Math.PI);return w(8.3+i%3*.7)*.6+w(12.1+i%5*.45)*.4};
const HELD=['blade_right','blade_left'];
/** A pose at every moment from a few keys [time, {channel: value}]. Each channel has only the keys that name it; all of them
 * start in the pose from and end in to. late: channels that come a little before or after the others. */
export function posed(L,from,to,keys,late={}){const c={};for(const ch of Object.keys(from)){const ks=[[0,from[ch]],...keys.filter(([t,p])=>p[ch]&&t>0&&t<L).map(([t,p])=>[t+(late[ch]??0),p[ch]]).filter(([t])=>t<L-.01),[L,keys.find(([t,p])=>t==L&&p[ch])?.[1][ch]??to[ch]]];
  if(HELD.includes(ch))for(let i=1;i<ks.length;i++)if(ks[i][1].reduce((s,v,j)=>s+v*ks[i-1][1][j],0)<0)ks[i]=[ks[i][0],ks[i][1].map(v=>-v)];
  c[ch]=curve(ks)}
 return t=>Object.fromEntries(Object.entries(c).map(([ch,f])=>[ch,f(t)]))}

// ---- the body
const SIDES=['right','left'];
/** The turn of every bone in a pose, with the places the checks and the hair need. */
export function solve(G,P){const g={},at={},r={},put=(b,parent,m)=>{g[b]=m;r[b]=mm(tr(g[parent]??I),m)},from=(b,p,q)=>add(at[b],mv(g[b],sub(q,p)));
 at.hips=add(G.hips,P.hips);g.hips=turn(P.lean);r.hips=g.hips;
 let last='hips',pivot=G.hips;for(const[b,p]of[['waist',G.waist],['chest',G.ribs],['neck',G.neck],['head',G.head]]){at[b]=from(last,pivot,p);put(b,last,mm(g[last],turn(P[b])));last=b;pivot=p}
 for(const n of SIDES){const s=n=='right'?1:-1,A=G['arm_'+n],sh0=from('chest',G.ribs,A.shoulder),l1=len(sub(A.elbow,A.shoulder)),l2=len(sub(A.wrist,A.elbow)),[e,h]=reach(sh0,P['hand_'+n],l1,l2,P['elbow_'+n]);
  // a limb turns with the plane it bends in
  const limb=(a,b,c,x,y,z)=>{const rb=sub(b,lerp(a,c,.5)),pb=sub(y,lerp(x,z,.5));return[[sub(b,a),sub(y,x)],[sub(c,b),sub(z,y)]].map(([u,v])=>mm(basis(Frame.along([0,0,0],v,pb)),tr(basis(Frame.along([0,0,0],u,rb)))))};
  const[ga,gf]=limb(A.shoulder,A.elbow,A.wrist,sh0,e,h);put('arm_'+n,'chest',ga);put('forearm_'+n,'arm_'+n,gf);const gh=mm(unquat(P['blade_'+n]),tr(basis(A.grip)));put('hand_'+n,'forearm_'+n,gh);at['hand_'+n]=h;at['elbow_'+n]=e;at['shoulder_'+n]=sh0;
  at['blade_'+n]=A.blade.map(p=>add(h,mv(gh,sub(p,A.wrist))));at['edge_'+n]=mv(gh,mul(A.grip.z,-1));
  const B=G['leg_'+n],hp=from('hips',G.hips,B.hip),foot=turn([P['foot_'+n][3],P['foot_'+n][4],0]),want=add(P['foot_'+n].slice(0,3),mv(foot,sub(B.ankle,B.toe)));
  // As the heel folds up under the hip, keep the knee in the plane of travel.
  const axis=sub(want,hp),pole=P.stride==null?P['knee_'+n]:add(unit([0,-axis[2],axis[1]]),[s*.26,0,0]);
  const[kn,an]=reach(hp,want,len(sub(B.knee,B.hip)),len(sub(B.ankle,B.knee)),pole),[gt,gs]=limb(B.hip,B.knee,B.ankle,hp,kn,an);put('thigh_'+n,'hips',gt);put('shin_'+n,'thigh_'+n,gs);put('foot_'+n,'shin_'+n,foot);
  at['knee_'+n]=kn;at['ankle_'+n]=an;at['toe_'+n]=add(an,mv(foot,sub(B.toe,B.ankle)));at['hip_'+n]=hp;at['miss_'+n]=len(sub(want,an))}
 return{g,at,r,stride:P.stride,blast:P.blast}}

// ---- what hangs from it: bones, whom from, how stiff, how much it turns with what it hangs from
const HANGS=[['veil_right',3,'neck',62,.35],['veil_back',3,'neck',52,.35],['veil_left',3,'neck',58,.35],['hair_front',3,'neck',80,.4],['lantern_right',0,'head',55,0],['lantern_left',0,'head',48,0],
 ['sleeve_right',2,'forearm_right',60,.12],['sleeve_left',2,'forearm_left',54,.12],
 ...[['a',120,.7],['b',105,.6],['c',95,.55]].flatMap(([q,k,w])=>SIDES.map(n=>[`tier_${n}_${q}`,0,'hips',k,w])),['tier_back',0,'hips',90,.55],
 ...[['a',2,75,.45],['b',2,66,.4],['c',3,56,.3],['d',3,50,.25]].flatMap(([q,c,k,w])=>SIDES.map(n=>[`skirt_${n}_${q}`,c,'hips',k,w])),['skirt_back',3,'hips',46,.25]];
/** The point of a body part that its bone turns about, and the same in the pose at rest. */
const PIVOT={neck:['neck',G=>G.neck],head:['head',G=>G.head],hips:['hips',G=>G.hips],forearm_right:['elbow_right',G=>G.arm_right.elbow],forearm_left:['elbow_left',G=>G.arm_left.elbow]};
/** What cloth must stay outside of: limbs from one point to another, and how thick they are with some air. */
const LIMBS=SIDES.flatMap(n=>[['hip_'+n,'knee_'+n,4.6],['knee_'+n,'ankle_'+n,3.4],['ankle_'+n,'toe_'+n,2.6]]);
class Weights{
 constructor(G){this.G=G;this.all=HANGS.map(([name,n,on,k,with_])=>({name,on,k,with:with_,bones:n?[...Array(n)].map((_,i)=>name+'_'+(i+1)):[name],rest:G[n?name+'_1':name]}))}
 /** Moves by dt towards where a body in this state lets them hang. first: they hang still. */
 step(S,sink,wind,dt,first,rises=.1){const{g,at}=S,floor=1.2;
  for(const c of this.all){const[pin,base_]=PIVOT[c.on],base=base_(this.G),a=add(add(at[pin],mv(g[c.on],sub(c.rest[0],base))),sink);if(first){c.p=c.rest.map(q=>add(a,sub(q,c.rest[0])));c.v=c.p.map(()=>[0,0,0])}
   c.p[0]=a;for(let i=1;i<c.p.length;i++){const d=sub(c.rest[i],c.rest[i-1]),l=len(d),goal=add(c.p[i-1],lerp(d,mv(g[c.on],d),c.with)),k=c.k/(1+(i-1)*.25),old=c.p[i];
     const v=c.v[i],f=sub(add(mul(sub(goal,old),k),wind),mul(v,2*Math.sqrt(k)*.55));let q=add(old,mul(add(v,mul(f,dt)),dt));
     // not through her back, and not through the ground
     if(/^(hair|veil)/.test(c.name))for(const[x,y,w]of[['hips','chest',6.6],['chest','neck',5.4]]){const A=add(at[x],sink),B=add(at[y],sink),u=sub(B,A),t=Math.max(0,Math.min(1,dot(sub(q,A),u)/dot(u,u))),m=add(A,mul(u,t)),o=sub(q,m),e=len(o);if(e<w)q=add(m,mul(o,w/(e||1)))}
     // her legs push the strips of her skirt outward, at their ends as in their middle
     if(/^(skirt|tier)/.test(c.name)){const out=unit(mul(mv(g.hips,[c.rest[0][0]-this.G.hips[0],0,c.rest[0][2]-this.G.hips[2]]),1));for(const u of[.5,1])for(const[x,y,w]of LIMBS){const A=add(at[x],sink),B=add(at[y],sink),z=sub(B,A),s=lerp(c.p[i-1],q,u),t=Math.max(0,Math.min(1,dot(sub(s,A),z)/dot(z,z))),m=add(A,mul(z,t)),o=sub(s,m),e=len(o),inside=dot(o,out);
      if(e<w||inside<0&&e<w*1.6){const to=add(m,mul(unit(add(o,mul(out,w*(inside<0?2:.8)))),w));q=add(q,mul(sub(to,s),1/u))}}}
     // The knee catches the inside of the torn front. The free end kicks back against the step.
     if(S.stride!=null&&c.name.endsWith('_a')){
      const right=c.name.includes('right'),side=right?1:-1,knee=at[right?'knee_right':'knee_left'];
      const push=Math.max(0,at.hips[2]-knee[2]-6),open=Math.min(1,push/10);
      if(i==1){
       const tier=c.name.startsWith('tier'),dir=[side*(tier?6:5+5*open),-14+5*open,-2-push*(tier?.75:1.15)];
       q=add(a,dir)
      }else q=lerp(q,add(c.p[1],[side*5,-14,5+side*S.stride*8]),.7)
     }
     // Kneeling, the train lies in folds on the ground. Spread them out from the waist so a strip
     // trapped between knee and floor cannot flip back and forth.
     if(S.kneels&&c.name.startsWith('skirt')){
      const fold=Math.min(1,Math.max(0,(28-at.hips[1])/6)),y=Math.max(floor-c.p[i-1][1],d[1]);
      const away=unit([d[0],0,d[2]]),flat=mul(away,Math.sqrt(Math.max(0,l*l-y*y)));
      q=lerp(q,add(c.p[i-1],add(flat,[0,y,0])),fold)
     }
     // hair flies out to the side at most, unless she herself falls or rises out of a pool
     const up=c.name.startsWith('lantern')?.5:rises;q=add(c.p[i-1],mul(unit(sub(q,c.p[i-1])),l));if(q[1]-c.p[i-1][1]>up*l){const m=[q[0]-c.p[i-1][0],0,q[2]-c.p[i-1][2]],e=len(m)||1;q=add(c.p[i-1],add(mul(m,l*Math.sqrt(1-up*up)/e),[0,up*l,0]))}
     if(q[1]<floor&&sink[1]>-1){const y=floor-c.p[i-1][1],m=[q[0]-c.p[i-1][0],0,q[2]-c.p[i-1][2]],e=len(m)||1;q=add(c.p[i-1],add(mul(m,Math.sqrt(Math.max(0,l*l-y*y))/e),[0,y,0]))}
     c.v[i]=first?[0,0,0]:mul(sub(q,old),1/dt);c.p[i]=q}}}
 turns(S,r){for(const c of this.all){let m=S.g[c.on];c.bones.forEach((b,i)=>{const d=mv(m,sub(c.rest[i+1],c.rest[i]));
   let way=sub(c.p[i+1],c.p[i]);
   // The veil and the lock are sewn to the head. Keep them behind the face in its own axes as she bursts open.
   if(S.blast&&/^(veil|hair)/.test(b)){
    const side=c.name=='veil_back'?0:c.name=='veil_right'?1:-1;
    const out=c.name=='hair_front'?[.5,-.8,.35]:[side*(.18+.1*i),-.4-.22*i,.9-.13*i];
    way=lerp(way,mv(S.g.neck,mul(out,len(d))),S.blast*(.94-.12*i))
   }
   const n=mm(align(d,way),m);r[b]=mm(tr(m),n);m=n})}}}

const EXTRA={jaw:v=>({jaw:{p:[0,-2.9*v[0],-.5*v[0]],r:[-2.5*v[0],0,0]},throat:{s:[1+.08*v[0],1+.24*v[0],1],p:[0,-.3*v[0],-.3*v[0]]}}),thorns:v=>({thorns_right:{r:[v[0],0,-v[1]]},thorns_left:{r:[v[0],0,v[1]]}})};
const fix=v=>v.map(x=>{if(!Number.isFinite(x))throw Error('a pose without a number');return+x.toFixed(2)+0});
/** Leaves out keys that lie on the line between their neighbours, to within e. */
function thin(ks,e){const out=[ks[0]];let a=0;for(let i=2;i<=ks.length;i++){const fits=i<ks.length&&ks.slice(a+1,i).every(([t,v])=>{const u=(t-ks[a][0])/(ks[i][0]-ks[a][0]);return[].concat(v).every((x,j)=>Math.abs(x-([].concat(ks[a][1])[j]+([].concat(ks[i][1])[j]-[].concat(ks[a][1])[j])*u))<e)});if(!fits){out.push(ks[i-1]);a=i-1}}return out}
/** A clip from a pose at every moment. A repeated one is run through until what hangs swings as it did a round before. */
export function clip(G,L,loop,pose,{fps=20,rises=.1,kneels=false,home}={}){const n=Math.round(L*fps),keys={},sub_=fps>20?3:6,dt=1/fps/sub_,W=new Weights(G),state=t=>{const P=pose(t),S=solve(G,P);S.kneels=kneels;return[S,P]},last={},track=[];
 const run=t=>{const[S,P]=state(t);W.step(S,P.sink,P.wind,dt,0,rises)};
 {const[S,P]=state(0);W.step(S,P.sink,P.wind,dt,1);for(let i=0;i<fps*sub_*2;i++)W.step(S,P.sink,P.wind,dt)}
 if(loop=='loop')for(let k=0;k<2;k++)for(let i=0;i<n*sub_;i++)run(i*dt);
 // Complete the last substep of the warm-up before sampling the first frame.
 if(loop=='loop'&&(kneels||pose(0).stride!=null))run(0);
 const key=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v]);
 for(let i=0;i<=n;i++){const t=+(i/fps).toFixed(4),[S,P]=state(i==n&&loop=='loop'?0:t),r={...S.r};if(i)for(let q=1;q<=sub_;q++)run(Math.min(L,(i-1)/fps+q*dt)%(loop=='loop'?L:1e9));
  W.turns(S,r);
  // Let the loose ends find the next pose before the cut. Take the short way around, even after a spin.
  if(home&&t>L-.22){
   const u=(t-L+.22)/.22;
   for(const c of W.all)for(const b of c.bones){
    const a=quat(r[b]),z=quat(turn(home.keys[b].r[0][1])),sign=a.reduce((s,v,j)=>s+v*z[j],0)<0?-1:1;
    r[b]=unquat(lerp(a,mul(z,sign),u*u*(3-2*u)))
   }
  }
  for(const[b,m]of Object.entries(r)){const e=near(euler(m),last[b]??[0,0,0]);last[b]=e;key(b,'r',t,fix(e))}
  key('hips','p',t,fix(P.hips));key('root','p',t,fix(P.sink));
  for(const c of['jaw','thorns'])for(const[b,o]of Object.entries(EXTRA[c](P[c])))for(const[ch,v]of Object.entries(o))key(b,ch,t,ch=='s'?v.map(x=>+x.toFixed(3)):fix(v));
  track.push({t,S,P,hair:W.all.map(c=>c.p.slice())})}
 if(loop=='loop')for(const ch of Object.values(keys))for(const ks of Object.values(ch))ks[n]=[ks[n][0],[].concat(ks[n][1]).every((v,j)=>Math.abs(v-[].concat(ks[0][1])[j])<8)?ks[0][1]:ks[n][1]];
 const stepping=track[0].S.stride!=null;
 for(const[b,ch]of Object.entries(keys)){
  const rotation=stepping&&/^(hips|thigh|shin|foot)/.test(b)?.03:/^(veil|hair|lantern|sleeve|tier|skirt)/.test(b)?.7:.2;
  for(const c of Object.keys(ch))ch[c]=thin(ch[c],c=='r'?rotation:c=='p'?(stepping?.01:.06):.004)
 }
 return Object.defineProperty({length:L,loop,keys},'track',{value:track,enumerable:false})}

/** How near the blades come to her own body, how far a planted foot slides, how deep a blade goes into the ground. */
export function check(G,clip){const out={body:[99],reach:0,floor:0};for(const{t,S:{at},P}of clip.track){const limbs=[['hips','chest',5,'body'],['chest','neck',5,'chest'],['hip_right','knee_right',3,'thigh'],['knee_right','ankle_right',2,'shin'],['hip_left','knee_left',3,'thigh'],['knee_left','ankle_left',2,'shin']].map(([a,b,w,n])=>[at[a],at[b],w,n]);limbs.push([at.head,add(at.head,[0,8,0]),7,'head']);
  for(const n of SIDES){const B=at['blade_'+n],e=at['edge_'+n];for(let i=1;i<8;i++)for(const u of[0,.5])for(const o of[-3,0,3]){const q=add(lerp(B[i],B[i+1],u),mul(e,o));for(const[a,b,w,name]of limbs){const d=sub(b,a),k=Math.max(0,Math.min(1,dot(sub(q,a),d)/dot(d,d))),x=len(sub(q,add(a,mul(d,k))))-w;if(x<out.body[0])out.body=[+x.toFixed(1),t,n,name]}if(P.sink[1]>-1)out.floor=Math.min(out.floor,+q[1].toFixed(1))}
   if(at['miss_'+n]>out.reach)out.reach=+at['miss_'+n].toFixed(1)}}return out}
