// The brother in the robe: a shadow of Frater 474 with his folds, hood and sleeves, coming apart in strips and
// threads from the ground up. A model of its own, on the same bone names for the arms, so that the same `gesture`
// can be played on him later.
import fs from'node:fs';
import{Model,png,sh,h2,strut,at}from'./frater_474_lib.mjs';
import{out,seedOf,silk,wax,DIM,VOID,L,wave,GESTURE}from'./frater_474.mjs';
const NIGHT=[31,34,52],INK=[9,10,18];
/** Folded shadow cloth; `tear` eats it from below in upright strips of unequal length, down to single threads. */
const shade=({tear=0,k=1,inner}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length*5;return(x,y)=>{
 if(tear){const len=Math.floor(h*tear*(.25+.75*h2(x*7+s,3))),end=h-len;if(y>=end&&!(h2(x+s,11)<.34&&y<end+len*.8))return[0,0,0,-1]}
 if(f==inner)return[...VOID,0];
 const p=((x+Math.floor(Math.sin(y*.19+s)*1.2+.5)+s)%4+4)%4;let col=sh(NIGHT,[1.5,1.08,.62,.9][p]*k);if(h2(x*3+s,y>>1)<.12)col=sh(col,.75);
 if(p==0&&(y+s)%13<5&&h2(s,x)<.3)return[...sh(DIM,.55),.45];return out(col,f,.1)}};
const veil=(f,w,h,r,c)=>(x,y)=>{if(y>h-1-Math.floor(h2(x,5)*7))return[0,0,0,-1];if(f=='north'&&y>=4&&y<6&&(x==1||x==2||x==w-3||x==w-2))return[...VOID,0];
 return out(sh([70,76,94],[1.05,.92,1,.82][x%4]*(1-.45*y/h)),f,.2)};
const m=new Model('frater_474_brother',256,256,475);
const B=(n,p,v)=>m.bone(n,p,v),C=(b,p,s,mat,o)=>at(m,b,p,s,mat,o),S=(b,a,z,th,mat,name,dz)=>strut(m,b,a,z,th,mat,name,dz);
const lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)};
B('root',null,[0,0,0]);B('hips','root',[0,27,0]);
[36,66,97,128,160,200,232,263,294,324].forEach((a,i)=>{const dx=-Math.sin(a*Math.PI/180),dz=-Math.cos(a*Math.PI/180),sq=dz>0?.9:.7,P=(rad,y)=>[dx*rad,y,dz*rad*sq];
 const slab=(b,p,q,w,mat)=>{const h=Math.round(Math.hypot(...q.map((v,k)=>v-p[k])))+1;C(b,lerp(p,q,.5),[w,h,1],mat,{rot:[Math.atan2(Math.hypot(q[0],q[2])-Math.hypot(p[0],p[2]),p[1]-q[1])*180/Math.PI,a,0],name:'fold'})};
 B('skirt'+i,'hips',P(5.8,28));B('hem'+i,'skirt'+i,P(7.6,15));
 slab('skirt'+i,P(5.8,28),P(7.6,15),6,shade({k:i%2?.85:1,inner:'south'}));
 slab('hem'+i,P(7.6,15.5),P(10+i%3,1+(i*5)%4),6,shade({tear:.85,k:i%2?.85:1,inner:'south'}))});
B('torso','hips',[0,27,0]);C('torso',[0,33,0],[11,13,7],shade());C('torso',[0,28,0],[12,2,8],shade({k:.7}));
C('torso',[0,36.5,4],[15,9,2],shade({tear:.3,k:.9}),{rot:[-6,0,0],name:'mantle'});
for(const s of[-1,1]){C('torso',[s*7.4,38,0],[5,2,9],shade(),{rot:[0,0,s*-28],name:'mantle'});C('torso',[s*9,35,0],[1,7,8],shade({tear:.6}),{rot:[0,0,s*16],name:'mantle'});
 C('torso',[s*4.8,36,-4],[5,7,1],shade({tear:.4,k:.85}),{rot:[0,0,s*-12],name:'mantle'})}
// the hood: a real hollow, and the cloth set back inside it
B('head','torso',[0,41,0]);C('head',[0,45.5,4.6],[11,12,2],shade());C('head',[0,45,2.6],[9,11,1],shade({k:.3}),{name:'hollow'});
for(const s of[-1,1]){C('head',[s*5.2,45.5,-.4],[2,12,10],shade({inner:s<0?'east':'west'}),{rot:[0,0,s*4]});C('head',[s*3,52,-.4],[6,2,11],shade(),{rot:[0,0,s*-24]});
 S('head',[s*4.8,39,-5.6],[s*4.9,50.6,-5.6],1,shade({k:1.7}),'rim');S('head',[s*4.9,50.6,-5.6],[0,53.6,-6.2],1,shade({k:1.7}),'rim')}
S('head',[0,52,-1],[0,53,4],4,shade(),'peak',5);S('head',[0,53,4],[0,50,9],2,shade(),'peak',2);
C('head',[0,42,-2.5],[7,15,1],veil,{name:'veil'});
// arms and bell sleeves, on the same joints as his
const ARM={r:{Sh:[7,38,0],E:[13,30,-1],W:[11.5,35,-10]},l:{Sh:[-7,38,0],E:[-12.5,28.5,-2],W:[-10,27.5,-11]}};
for(const[n,A]of Object.entries(ARM)){const{Sh,E,W}=A,d=W.map((v,i)=>v-E[i]),yaw=Math.atan2(d[0],d[2])*180/Math.PI,side=nz([d[2],0,-d[0]]);
 B('arm_'+n,'torso',Sh);B('forearm_'+n,'arm_'+n,E);B('hand_'+n,'forearm_'+n,W);
 S('arm_'+n,Sh,lerp(Sh,E,1.1),4,shade(),'upper',5);S('forearm_'+n,E,W,3,shade({k:.7}),'fore',3);
 [[.2,8],[.52,13],[.84,18]].forEach(([t,D],i)=>{const p=lerp(E,W,t),off=2+i*1;
  for(const q of[-1,1]){const x=p.map((v,k)=>v+side[k]*off*q);x[1]=p[1]+2-D/2;C('forearm_'+n,x,[1,D,4],shade({tear:.45,inner:q>0?'west':'east'}),{rot:[0,yaw,0],name:'sleeve'})}
  C('forearm_'+n,[p[0],p[1]+2.3,p[2]],[Math.round(off*2),1,4],shade(),{rot:[0,yaw,0],name:'sleeve_top'})});
 const f=n=='r'?nz([0,1,-.25]):nz([.2,0,-1]),across=n=='r'?[1,0,0]:[1,0,.2];
 S('hand_'+n,W,W.map((v,i)=>v+f[i]*3),3,wax(.34),'palm',1);
 for(let i=0;i<3;i++){const base=W.map((v,k)=>v+f[k]*3+across[k]*(i-1)*1.2);S('hand_'+n,base,base.map((v,k)=>v+f[k]*(6-Math.abs(i-1))+across[k]*(i-1)*.7),1,wax(.36),'finger')}}
// loose threads that hang from him
[[-9,30,2],[9,29,3],[-13,22,-2],[13,24,-1],[-4,26,6],[5,24,7]].forEach(([x,y,z],i)=>{B('thread'+i,'hips',[x,y,z]);S('thread'+i,[x,y,z],[x*1.08,y-9-(i*5)%8,z+1],1,shade({tear:.3,k:1.3}),'thread')});

const idle={};for(let i=0;i<10;i++){idle['skirt'+i]={r:wave([1.5,0,1.5],2,i*.07)};idle['hem'+i]={r:wave([3,0,3],2,i*.07-.2)}}
for(let i=0;i<6;i++)idle['thread'+i]={r:wave([6,0,6],1,i*.17)};idle.root={p:wave([0,.6,0],1,.5)};
m.anims={idle:{length:L,loop:'loop',keys:idle},gesture:{length:4,loop:'once',keys:Object.fromEntries(Object.entries(GESTURE).filter(([b])=>m.bones.some(x=>x.name==b)))}};
m.pack();export default m;
const dir=new URL('../drafts/new_bosses/frater_474/',import.meta.url).pathname;
for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
for(const[n,d]of[['bbmodel',JSON.stringify(m.bbmodel())],['geo.json',JSON.stringify(m.geo())],['animation.json',JSON.stringify(m.gecko())],['png',png(m.tw,m.th,m.tex)]])fs.writeFileSync(dir+'frater_474_brother.'+n,d);
fs.writeFileSync(dir+'frater_474_brother_glowmask.png',png(m.tw,m.th,m.glow));
console.log('brother boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used);
