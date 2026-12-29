// How Sorrow moves. Its language: it looks for somebody. Slow and heavy, never startled, and without a sound.
// Every move is baked: a clip says where the body, the head and the hooves are, the legs follow by themselves, so a hoof that
// stands stays where it is, and what hangs swings by its own weight.     node sorrow_anims.mjs writes all files of the game
import fs from'node:fs';import{realpathSync}from'node:fs';import{fileURLToPath}from'node:url';import{sorrow,LEGS,LAMP,FLAMES}from'./sorrow.mjs';import{mul,turn,tr,app,cl,png,noise}from'./lib.mjs';
const PI=Math.PI,D=PI/180,ez=t=>{t=cl(t);return t*t*(3-2*t)},ez5=t=>{t=cl(t);return t*t*t*(t*(6*t-15)+10)},lerp=(a,b,t)=>a+(b-a)*t;
/** A value that goes softly from key to key, resting at each. */
const K=(t,ks,e=ez)=>{let i=ks.findIndex(k=>k[0]>t);if(i==0)return ks[0][1];if(i<0)return ks.at(-1)[1];const[a,b]=[ks[i-1],ks[i]];return lerp(a[1],b[1],e((t-a[0])/(b[0]-a[0])))};
const bump=(t,a,b)=>t<=a||t>=b?0:Math.sin((t-a)/(b-a)*PI)**2;
export const m=sorrow();
const bone=n=>m.bones.find(b=>b.name==n),NAMES=[['front','right'],['front','left'],['back','right'],['back','left']],LEG=NAMES.map(([e,s])=>{const k=s=='right'?1:-1,P=LEGS[e].map(v=>[v[0]*k,v[1],v[2]]),[h,n,f]=P,a=[n,f].map((v,i)=>v.map((q,j)=>q-P[i][j])),len=a.map(v=>Math.hypot(v[1],v[2])),th=a.map(v=>Math.atan2(v[2],-v[1]));return{name:`leg_${e}_${s}`,back:e=='back',h,f,toe:[P[3][0],0,P[3][2]-2.4],len,th}});
const inv=q=>{const r=[0,1,2].flatMap(i=>[q[i],q[4+i],q[8+i],0]);for(let i=0;i<3;i++)r[i*4+3]=-(r[i*4]*q[3]+r[i*4+1]*q[7]+r[i*4+2]*q[11]);return r},euler=q=>[Math.atan2(q[9],q[10])/D,Math.asin(cl(-q[8],-1,1))/D,Math.atan2(q[4],q[0])/D],about=(p,r)=>mul(mul(tr(p),turn(r)),tr(p.map(v=>-v)));
/** By how much a leg was too short at worst, in units. */
export const short={};
/** A shoulder glides up under the pall while its leg bears weight, or else every knee would stay bent. The angles of a leg whose hoof is at q: {x, z, y, yaw, pitch}, moved from where it rests; pitch turns it about its toe. */
function solve(L,B,q,clip){const G=mul(tr([q.x,q.y,q.z]),turn([0,q.yaw,0])),W=mul(G,about(L.toe,[q.pitch,0,0])),f=app(mul(inv(B),W),L.f),d=f.map((v,i)=>v-L.h[i]),dx=d[0]-(L.f[0]-L.h[0]),reach=L.len[0]+L.len[1]-.05,up1=(q.stiff??1)*cl(Math.sqrt(Math.max(0,reach**2-d[2]**2-dx*dx))+d[1],0,1.3);d[1]-=up1;const down=Math.hypot(dx,d[1]),rz=Math.atan2(dx,-d[1]),[a,b]=L.len,R=Math.hypot(down,d[2]),r=Math.min(R,(a+b)*.9995);if(R-r>.02)short[clip]=Math.max(short[clip]||0,R-r);
 const at=Math.atan2(d[2],down),k=Math.acos(cl((a*a+r*r-b*b)/(2*a*r),-1,1)),t1=at+(L.back?k:-k),kn=[Math.sin(t1)*a,Math.cos(t1)*a],t2=Math.atan2(Math.sin(at)*r-kn[0],Math.cos(at)*r-kn[1]),r1=-(t1-L.th[0])/D,r2=-(t2-L.th[1])/D-r1,up=[r1,0,rz/D],lo=[r2,0,0];
 const P=mul(mul(mul(B,tr([0,up1,0])),about(L.h,up)),about(LEGS[L.back?'back':'front'][1].map((v,i)=>i?v:v*Math.sign(L.h[0])),lo));return[up,lo,euler(mul(inv(P),W)),up1]}
// ---------------------------------------------------------------- steps
const DUTY=.7,STRIDE=17,ORDER=[.25,.75,0,.5];   // near hind, near fore, far hind, far fore: at least two hooves always stand
/** Hooves of a walk along path(u) = {x, z, yaw}, u counting its strides. With `end` it starts and ends standing. */
function steps(u,path,end,lift=1){return LEG.map((L,i)=>{const o=ORDER[i],rest=p=>{const c=Math.cos(p.yaw*D),s=Math.sin(p.yaw*D),[x,,z]=L.toe;return{x:p.x+c*x+s*z,z:p.z-s*x+c*z,yaw:p.yaw}},stand=n=>{const a=n+o,b=a+DUTY;return end&&a<=0?rest(path(0)):end&&b+1-DUTY>end?rest(path(end)):rest(path(a+DUTY/2))};
  const n=Math.floor(u-o),last=end&&n+o+1>end,first=end&&n+o+DUTY<=0,s=first?cl(u/(n+o+1)):(u-o-n-DUTY)/(1-DUTY);   // the leg that would be in the air at the start takes its step from the ground
  let P,y=0,pitch=0,stiff=1;const A=stand(n);
  if(s<=0||last){P=A;const k=(u-o-n)/DUTY;stiff=end&&n+o<=0?1:ez(k/.14);if(!last&&!first){pitch=-24*ez((k-.76)/.24);stiff*=1-ez((k-.84)/.16)}}else{const Z=stand(n+1),e=ez(s),far=Math.min(1,Math.hypot(Z.x-A.x,Z.z-A.z)/9+.25);P={x:lerp(A.x,Z.x,e),z:lerp(A.z,Z.z,e),yaw:lerp(A.yaw,Z.yaw,e)};y=Math.sin(PI*s)**1.3*(L.back?1.7:3)*lift*far;stiff=first?1-ez(s/.3):0;pitch=K(s,[[0,first?0:-24],[.32,-46],[.8,7],[1,0]])*(s<.05?1:Math.max(far,1-s*4))}
  // from the place of the toe back to the movement of the whole hoof
  const c=Math.cos(P.yaw*D),q=Math.sin(P.yaw*D),[x,,z]=L.toe;return{x:P.x-c*x-q*z,z:P.z+q*x-c*z,y,yaw:P.yaw,pitch,stiff}})}
const STAND=()=>LEG.map(()=>({x:0,y:0,z:0,yaw:0,pitch:0}));
/** What the body does for its steps: a slow nod before each fore hoof, hips and shoulders that sink in turn. */
const gait=(u,w)=>{const a=u*2*PI;return{y:w*(-.75+.3*Math.cos(2*a+.6)),roll:w*1.5*Math.sin(a+.5),pitch:w*.5*Math.sin(2*a),yaw:w*1.2*Math.cos(a),neck:w*(-5+3.4*Math.sin(2*a+1.9)),head:w*(1.5-2.6*Math.sin(2*a+1.1)),x:w*.55*Math.sin(a+.5)}};
const breath=(t,T)=>{const p=(t/T)%1;return p<.42?ez(p/.42):1-ez((p-.42)/.5)};
/** Its ears and neck when nothing else is asked of them. */
const base=(t,T=5)=>{const b=breath(t,T);return{root:{x:0,z:0,yaw:0},body:{p:[0,.16*b,0],r:[0,0,0]},neck:[.9*b,0,0],top:[.5*b,0,0],head:[-1.1*b,0,0],ears:[[0,0,0],[0,0,0]],feet:STAND(),b,flame:1,fold:null}};
const add=(s,g)=>{s.body.p[0]+=g.x;s.body.p[1]+=g.y;s.body.r[0]+=g.pitch;s.body.r[1]+=g.yaw;s.body.r[2]+=g.roll;s.neck[0]+=g.neck;s.neck[1]-=g.yaw;s.head[0]+=g.head;s.head[2]-=g.roll*.7;return s};
// ---------------------------------------------------------------- the clips: time => pose
const WALK=1.9,C={};
C.idle={length:12,loop:'loop',at:t=>{const s=base(t,4),w=K(t,[[0,0],[3.4,0],[5.2,1],[9.2,1],[11,0]]),l=bump(t,3.3,4.5),r=bump(t,9.5,10.9);
  // it takes its weight off one hind leg, stands so for four breaths, and gives it back
  s.body.p[0]+=.8*w-.5*l+.35*r;s.body.r[2]+=-1.7*w;s.body.r[1]+=.8*w;s.body.p[1]-=.25*w;s.feet[3]={x:.2*w,z:-1.2*w,y:1.6*(l+r),yaw:0,pitch:-34*w-8*(l+r)};
  // an ear hears something, and then the head goes there a little: nobody
  s.ears[1]=[-6*bump(t,1.5,2.3),-46*(K(t,[[1.2,0],[1.45,1],[2.9,1],[3.3,0]])),0];s.ears[0]=[-10*(bump(t,7,7.3)+bump(t,7.35,7.65)),30*K(t,[[6.9,0],[7.1,1],[8.4,1],[8.8,0]]),0];
  const h=K(t,[[1.9,0],[3.1,1],[4.4,1],[6,0]]),g=K(t,[[7.2,0],[8.3,1],[8.9,1],[10.6,0]]);s.neck[1]+=5*h-3*g;s.top[1]+=4*h-2*g;s.head[1]+=7*h-4*g;s.head[2]+=-3*h;s.neck[0]-=2*g;s.head[0]-=2*g;return s}};
C.walk={length:WALK,loop:'loop',at:t=>{const u=t/WALK,s=add(base(t,WALK),gait(u,1)),z=-STRIDE*u;s.feet=steps(u,v=>({x:0,z:-STRIDE*v,yaw:0})).map(f=>({...f,z:f.z-z}));return s}};
// a slit in the air through which it steps, at z = EDGE behind the place where it will stand
const EDGE=26,FAR=EDGE+28.2;
C.arrive=(()=>{const n=FAR/STRIDE,T0=2.3,V=2.05,end=n+.95,L=T0+end*V+.5,at=u=>FAR*(1-cl(u<.35?u*u/.7/n*1.06:(u-.175)/n*1.06));
  // first only the lamp, held out into the world; it waits and listens, and then comes the rest
  const out=t=>10.5*(1-ez((t-.1)/1.5)),U=t=>cl((t-T0)/V,0,end),z=t=>at(U(t));return{length:+L.toFixed(1),loop:'once',at:t=>{const u=U(t),w=ez(u/.5)*(1-ez((u-n+.1)/.7)),s=add(base(t),gait(u,w));s.root.z=z(t)+out(t);s.feet=steps(u,v=>({x:0,z:at(v),yaw:0}),end).map(f=>({...f,z:f.z+out(t)}));s.fold={z:EDGE,side:1};s.flame=K(t,[[0,0],[.3,.25],[1.5,1]]);
   s.neck[0]-=5*(1-ez((t-4.4)/2))-4*bump(t,L-2.2,L);s.ears=[0,1].map(()=>[-8*(1-ez((t-L+2)/1.4)),0,0]);return s}}})();
// one knee on the ground, the other leg stretched out before it, the empty saddle laid open to whoever stands there
const DOWN={r:[-21,0,0],p:[0,-10.6,3.4]};
const low=(s,k,t)=>{const a=ez5(cl(k)),lead=ez5(cl(k*1.25)),late=ez5(cl(k*1.25-.25));s.body.r=s.body.r.map((v,i)=>v+DOWN.r[i]*a);s.body.p=s.body.p.map((v,i)=>v+DOWN.p[i]*a);
  s.feet[1]={x:-.6*lead,z:-11.5*lead,y:2.4*Math.sin(PI*lead),yaw:0,pitch:6*lead-20*Math.sin(PI*lead)};s.feet[0]={x:.3*a,z:12.2*late,y:1.2*Math.sin(PI*late)+1.7*late,yaw:0,pitch:-98*late};
  s.neck[0]+=lerp(-14*bump(k,0,1.5),4,a);s.top[0]+=8*a;s.head[0]+=15*a-10*bump(k,.1,1.1);s.fall=a;return s};
const KN=2.8;C.kneel={length:KN,loop:'hold',at:t=>low(base(t,5.6),(t-.15)/2.3,t)};
C.kneel_idle={length:6,loop:'loop',at:t=>{const s=low(base(t,6),1);s.ears[1]=[-6,-34*K(t,[[2,0],[2.25,1],[3.6,1],[4.1,0]]),0];s.head[1]+=-3*bump(t,2,5.4);return s}};
// something changed hands: a bow of the head to the ground, and the lamp burns higher for a moment
C.trade={length:2.4,loop:'once',at:t=>{const s=low(base(t,2.4),1),k=K(t,[[0,0],[.75,1],[1.15,1],[2.2,0]]);s.neck[0]-=20*k;s.top[0]-=7*k;s.head[0]-=11*k;s.body.p[1]-=.5*k;s.ears=[0,1].map(i=>[-22*k,0,0]);s.flame=1+.42*bump(t,.5,2.2);return s}};
C.rise={length:2.6,loop:'once',at:t=>{const s=low(base(t,5.2),1-(t-.1)/2.2);s.neck[0]-=9*bump(t,.2,1.7);return s}};
// it smells your hand, knows it is not his, and its face turns away
C.smell={length:7,loop:'once',at:t=>{const s=base(t,7),k=K(t,[[.2,0],[1.7,1],[4,1],[5.3,0]]),sn=(bump(t,1.9,2.3)+bump(t,2.45,2.85)+bump(t,3,3.55)*1.3),a=K(t,[[4,0],[5.3,1],[5.7,1],[7,0]]);
  s.body.p[2]-=2.2*k;s.body.p[1]-=.7*k;s.body.r[0]-=2.5*k;s.neck[0]+=-27*k-1.5*sn;s.top[0]+=-4*k;s.head[0]+=17*k+4.5*sn;s.ears=[0,1].map(i=>[K(t,[[.2,0],[1.2,-20],[3.5,-20],[4.4,24],[6,24],[7,0]]),0,0]);
  s.neck[1]+=20*a;s.top[1]+=9*a;s.head[1]+=22*a;s.neck[0]-=9*a;s.head[0]-=12*a;s.head[2]-=5*a;return s}};
// it turns from you and walks out of the world, the lamp first
C.leave=(()=>{const turnU=2.7,walk=FAR+2,n=walk/STRIDE,end=turnU+n+.3,V=1.95,YAW=165,path=u=>{const y=YAW*ez(cl(u/turnU)),d=u<turnU-.6?0:(u=>{const q=u-turnU+.6;return Math.min(walk+6,q<.6?q*q/1.2*STRIDE:(q-.3)*STRIDE)})(u);return{x:-Math.sin(YAW*D)*d,z:-Math.cos(YAW*D)*d,yaw:y,d}},L=11.8;
  return{length:+L.toFixed(1),loop:'hold',at:t=>{const u=Math.max(0,(t-.3)/V),p=path(u),w=ez(u/.4),s=add(base(t),gait(u,w)),h=K(t,[[0,0],[1,1],[3.4,1],[5.4,0]]);s.root={...p};s.feet=steps(u,path,99);s.fold={z:-EDGE-11+p.d,side:-1};s.neck[1]+=20*h;s.top[1]+=8*h;s.head[1]+=12*h;s.neck[0]-=6;s.neck[0]+=6*(1-w);return s}}})();
// a blow. It feels like heels. It looks round whether he is back in the saddle, and he isn't
C.hurt={length:4.4,loop:'once',at:t=>{const s=base(t,4.4),j=bump(t,0,.34),k=K(t,[[.12,0],[1.15,1],[2.5,1],[4.3,0]]),l=K(t,[[1.7,0],[2.6,1],[3.2,1],[4.4,0]]);s.body.p[1]-=.7*j;s.body.r[2]+=1.4*j;s.neck[0]+=3*j;s.body.r[1]+=4*k;s.neck[1]+=34*k;s.top[1]+=33*k;s.head[1]+=40*k;s.neck[0]+=5*k-9*l;s.top[0]+=0;s.head[0]+=-2*k-12*l;s.head[2]+=4*k;
  s.ears=[0,1].map(i=>[K(t,[[0,0],[.12,20],[.4,-16],[1.6,-16],[2.5,22],[3.4,22],[4.4,0]]),0,0]);return s}};
// ---------------------------------------------------------------- what follows by itself
/** Something that hangs from P(t), a point of the world, by a line of l units: its lean along x and z, with the swing of its own weight. */
function hang(T,loop,P,l,damp){const H=1/240,g=150,n=Math.round(T/H),runs=loop?5:1,o=[];let a=[0,0],v=[0,0];const q=i=>P(loop?((i%n)+n)%n*H:cl(i*H,0,T));for(let r=0;r<runs;r++)for(let i=0;i<n;i++){const A=q(i-6),B=q(i),Z=q(i+6);for(const k of[0,1]){const c=k*2;let acc=(A[c]-2*B[c]+Z[c])/(36*H*H);if(loop&&i<8||i>n-8)acc=0;acc=cl(acc,-260,260);v[k]+=(-g/l*Math.sin(a[k])-acc/l*Math.cos(a[k])-damp*v[k])*H;a[k]+=v[k]*H}if(r==runs-1&&i%4==0)o.push([a[0]/D,a[1]/D])}return t=>{const x=cl(t*60,0,o.length-1.001),i=Math.floor(x),f=x-i,z=o[Math.min(i+1,o.length-1)];return[lerp(o[i][0],z[0],f),lerp(o[i][1],z[1],f)]}}
const FOLDS={lamp:[-33.6,-28.4],rod_front:[-34,-15],rod:[-15,7],neck:[-28.5,-10],leg_front_right:[-15.4,-8.6],leg_front_left:[-15.4,-8.6],front:[-17.6,-3.8],middle:[-9,5.6],leg_back_right:[8,16],leg_back_left:[8,16],rear:[3,21]};
function bake(name){const c=C[name],n=Math.round(c.length*20),loop=c.loop=='loop',{length:T}=c,body=s=>({root:{p:[s.root.x,0,s.root.z],r:[0,s.root.yaw,0]},body:{p:s.body.p,r:s.body.r}});
 const M=(b,s)=>{m.pose=body(s);return m.matrix(bone(b))},world=(b,p)=>{const memo=new Map();return t=>{const k=Math.round(t*240);if(!memo.has(k))memo.set(k,app(M(b,c.at(t)),p));return memo.get(k)}};
 // in the world, x and z; then seen from the body, which may have turned
 const swing={lamp:hang(T,loop,world('body',LAMP),11,1.5),tail:hang(T,loop,world('body',[0,30,15]),15,3.2),stirrup:hang(T,loop,world('body',[0,19,-3]),9,1.8),helmet:hang(T,loop,world('body',[-7,31,14]),11,1.6)},keys={},put=(b,ch,t,v)=>((keys[b]??={})[ch]??=[]).push([+t.toFixed(4),v]);
 for(let i=0;i<=n;i++){const t=i/20,s=c.at(loop&&i==n?0:t),q=body(s),B=M('body',s),fade=loop?1:1-ez((t-T+.7)/.7)*(c.loop=='once'),tilt=s.body.r,yaw=s.root.yaw*D;const lean=k=>{const[x,z]=swing[k](loop&&i==n?0:t),a=[Math.cos(yaw)*x-Math.sin(yaw)*z,Math.sin(yaw)*x+Math.cos(yaw)*z];return[-a[1]*fade,0,a[0]*fade]};
  const R=(b,r)=>put(b,'r',t,r),plumb=(k,f=1)=>{const l=lean(k);return[(l[0]-tilt[0])*f,0,(l[2]-tilt[2])*f]};
  put('root','p',t,q.root.p);R('root',q.root.r);put('body','p',t,q.body.p);R('body',q.body.r);R('neck',s.neck);R('neck_top',s.top);R('head',s.head);R('ear_right',s.ears[0]);R('ear_left',s.ears[1]);
  R('lamp',plumb('lamp'));R('tail',plumb('tail',.62));R('tail_end',lean('tail').map(v=>v*.8));for(const e of['right','left'])R('stirrup_'+e,plumb('stirrup',.9));R('helmet',plumb('helmet',.85));const sway=lean('stirrup');
  s.feet.forEach((f,k)=>{const L=LEG[k],[a,b,h,y]=solve(L,B,f,name);L.up=y;R(L.name,a);R(L.name+'_lower',b);R(L.name+'_hoof',h);L.now=a});
  // heavy cloth gives way to a leg and lags behind the body
  const press=k=>{const L=LEG[k],r=LEG[k].now[0];return r};
  for(const[e,k]of[['right',0],['left',1]]){R('pall_breast_'+e,[Math.max(-4,cl(press(k)*.72,-3,52))+sway[0]*.3,0,0]);const out=e=='right'?1:-1;for(const p of['front','middle','rear'])R(`pall_${p}_${e}`,[sway[0]*(p=='middle'?.45:.32)-tilt[0]*.25,0,sway[2]*.35+out*(p=='front'?.35:.2)*(1+Math.sin((t/T*(loop?1:0)+(p=='rear'?.3:0))*2*PI))-tilt[2]*.5])}
  R('pall_back',[Math.min(4,sway[0]*.4-Math.max(0,-Math.min(press(2),press(3)))*.55)+-tilt[0]*.3,0,0]);
  const fl=s.flame;put('flame','s',t,[lerp(.72,1,cl(fl,0,1.6)),fl,lerp(.72,1,cl(fl,0,1.6))].map(v=>fl<.02?.001:v));
  for(const[b,[a,z]]of Object.entries(FOLDS)){let k=1;const f=s.fold;if(f)k=f.side>0?(f.z-s.root.z-a)/(z-a):(z-f.z)/(z-a);k=cl(k);const hold=f&&f.side<0?z:a,pz=bone(b).pivot[2],w=b.startsWith('rod')?1:ez(k/.22),br=/^(front|middle|rear)$/.test(b)?1+.012*(s.b??0):1;put(b,'s',t,k<=0?[.001,.001,.001]:[Math.max(.001,w)*br,1,Math.max(.001,k)]);put(b,'p',t,[0,LEG.find(l=>l.name==b)?.up||0,(hold-pz)*(1-k)])}
  // on its knee the cloth gathers on the ground
  for(const e of['right','left'])for(const[p,q]of[['front',.36],['middle',.16]])put(`pall_${p}_${e}`,'s',t,[1,1-q*(s.fall||0),1]);for(const e of['right','left'])put('stirrup_'+e,'p',t,[0,2.7*(s.fall||0),0])}
 m.pose=null;
 // straight stretches need no keys of their own
 const slim=(ks,e)=>{const keep=[0],go=(a,b)=>{let w=0,j=-1;for(let i=a+1;i<b;i++){const f=(ks[i][0]-ks[a][0])/(ks[b][0]-ks[a][0]),d=Math.max(...ks[i][1].map((v,k)=>Math.abs(v-lerp(ks[a][1][k],ks[b][1][k],f))));if(d>w){w=d;j=i}}if(w>e){go(a,j);keep.push(j);go(j,b)}};go(0,ks.length-1);keep.push(ks.length-1);return keep.map(i=>[ks[i][0],ks[i][1].map(v=>+v.toFixed(3)+0)])};
 for(const[b,ch]of Object.entries(keys))for(const k in ch)ch[k]=slim(ch[k],k=='s'?.004:/leg_/.test(b)?.12:k=='p'?.03:.1);
 return{length:T,loop:c.loop,keys}}
m.anims=Object.fromEntries(Object.keys(C).map(k=>[k,bake(k)]));
// The flame in its lamp never rests: a clip of its own that runs beside every other one and touches nothing else.
{const T=.12,L=T*FLAMES*3,keys={};for(let i=0;i<FLAMES;i++){const ks=[];for(let r=0;r<3;r++){const a=(r*FLAMES+i)*T,b=a+T;if(a>0)ks.push([a-.001,[.001,.001,.001]]);const k=[.92+.16*noise(i*3.1,r*1.7),.86+.3*noise(r*2.3,i*1.9),1];k[2]=k[0];ks.push([a,k],[b-.001,k]);if(b<L-.01)ks.push([b,[.001,.001,.001]])}if(ks[0][0]>0)ks.unshift([0,[.001,.001,.001]]);if(ks.at(-1)[0]<L-.01)ks.push([L,[.001,.001,.001]]);keys['flame_'+i]={s:ks.map(([t,v])=>[+t.toFixed(4),v.map(x=>+x.toFixed(3))])}}m.anims.lamp={length:+L.toFixed(2),loop:'loop',keys}}
/** How it looks t seconds into a clip, with its flame. */
export const pose=(name,t,clock=t)=>{const A=m.anims[name],L=A.length;m.pose={...m.sample(name,A.loop=='loop'?t%L:Math.min(t,L)),...m.sample('lamp',clock%m.anims.lamp.length)};return m};
m.hide=n=>/^flame_\d/.test(n)&&(m.pose?.[n]?.s?.[1]??(n=='flame_0'?1:0))<.1;
export const SPEED=STRIDE/16/WALK;
/** How far a hoof that stands slides at worst, in units, and how deep one sinks into the ground: looked at 120 times a second. */
export function slide(name){const A=m.anims[name],o={slides:0,sinks:0};for(const L of LEG){let at=null;for(let i=0;i<=A.length*120;i++){const t=i/120;m.pose=m.sample(name,Math.min(t,A.length-1e-4));if((m.pose[L.name]?.s?.[2]??1)<.99){at=null;continue}const p=app(m.matrix(bone(L.name+'_hoof')),L.toe);if(name=='walk')p[2]-=SPEED*16*t;o.sinks=Math.max(o.sinks,-p[1]);if(p[1]>.12){at=null;continue}at??=p;o.slides=Math.max(o.slides,Math.hypot(p[0]-at[0],p[2]-at[2]))}}m.pose=null;return o}
if(process.argv[1]&&realpathSync(process.argv[1])==fileURLToPath(import.meta.url)){const G=new URL('../game/',import.meta.url),w=(f,d)=>fs.writeFileSync(new URL(f,G),d);for(const d of['geo/entity/','animations/entity/','textures/entity/'])fs.mkdirSync(new URL(d,G),{recursive:true});m.pose=null;
 w('geo/entity/sorrow.geo.json',JSON.stringify(m.geo())+'\n');w('animations/entity/sorrow.animation.json',JSON.stringify(m.gecko())+'\n');w('textures/entity/sorrow.png',png(m.tw,m.th,m.tex));w('textures/entity/sorrow_glowmask.png',png(m.tw,m.th,m.glow));fs.writeFileSync(new URL('../sorrow.bbmodel',import.meta.url),JSON.stringify(m.bbmodel()));
 console.log(m.count,'boxes, contrast',m.contrast(),'walks',SPEED.toFixed(3),'blocks a second. Legs too short by',short);for(const[k,a]of Object.entries(m.anims))console.log(k,a.length,a.loop,Object.values(a.keys).flatMap(c=>Object.values(c)).reduce((n,k)=>n+k.length,0),'keys',k=='lamp'?'':JSON.stringify(slide(k),(q,v)=>typeof v=='number'?+v.toFixed(2):v))}
