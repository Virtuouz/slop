// The Thousandfold Maw (Nether Star): a small knot of calm faces hung high between eight legs far too long and thin.
// The faces look down at whoever stands below; the mouth is underneath and is seen by looking up.
import{Model,stone,tooth,sh}from'./kit.mjs';
import{rng}from'./lib.mjs';
import*as L from'./spider_lib.mjs';

const D=180/Math.PI,sides=[[1,'right'],[-1,'left']];
const wood=L.rim(stone([100,92,88],[60,54,56],{streak:.4}),.55,.6),knot_=L.rim(stone([124,114,104],[74,66,64]),.3,.26);
const hideG=L.skinfold([124,106,106],{folds:1.8,veins:.8,vein:[84,36,60]}),gum=stone([104,40,52],[58,20,34]),gum2=stone([58,20,32],[30,10,20]),deep=stone([26,10,18],[14,6,10]);
// a maw lobe: skin outside, raw only where it faces in and down
const lip=(f,w,h,r,c)=>{const a=hideG(f,w,h,r,c),b=gum(f,w,h,r,c);return f=='north'?b:a};
const tip=(f,w,h,r,c)=>{const b=tooth(f,w,h,r,c);return(x,y)=>[...b(x,y).slice(0,3),.22]};
const hood=(f,w,h,r)=>{const b=L.silk([46,40,48])(f,w,h,r);if(f!='north'&&f!='south')return()=>L.HOLE;
 const top=[...Array(w)].map(()=>r()*3|0),bot=[...Array(w)].map(()=>r()*6|0);
 return(x,y)=>{const u=f=='south'?w-1-x:x,dx=(u+.5-w/2)/(w/2),dy=(y+.5-h/2)/(h/2);return dx*dx*dx*dx+dy*dy*dy*dy>.95+top[u]*.06||y<top[u]||y>h-1-bot[u]?L.HOLE:b(x,y)}};
const ember=(f,w,h,r)=>(x,y)=>{const e=x==0||y==0||x==w-1||y==h-1;return e?[92,30,44,.35]:[206,120,128,.8]};

/** Legs: azimuth from the front, then knee, second joint and foot as [distance from the middle, height]. No two alike. */
const LEGS=[['blade',26,[38,113],[60,62],[82,.6]],['leg_1',61,[46,107],[76,54],[89,.6]],['leg_2',107,[40,117],[70,64],[90,.6]],['leg_3',151,[44,104],[65,50],[84,.6]]];

/** The eight faces: azimuth, height over the knot's middle, distance out, tip downward, roll, size, and how it looks. */
const FACES=[
 [-6,-3,15,34,-4,14,19,{eyes:'open',mouth:.3}],
 [66,1,15,30,11,12,18,{tone:[174,170,168],mouth:.26,ey:.36,part:true}],
 [134,-4,15,36,-13,14,15,{tone:[190,170,156],ey:.4,mouth:.56,my:.74}],
 [216,0,14,30,7,13,18,{tone:[166,160,148],lines:true,mouth:.38}],
 [291,-2,15,36,-9,11,15,{tone:[202,194,182],ey:.52,mouth:.24,my:.8}],
 [34,16,11,18,-19,11,16,{tone:[182,176,164],smile:true,mouth:.42}],
 [176,15,11,20,15,12,16,{tone:[176,164,160],crack:5,mouth:.3}],
 [305,16,11,18,17,12,17,{tone:[196,184,166],ey:.46,part:true,mouth:.28}]];

export function maw(extra){
 const m=new Model('spider_nether_star',512,512,101),r=rng(23),R=(a,b)=>a+r()*(b-a);
 const{seg,silk,void_,strand,shroud,oldSilk,bone,lock,visage,porcelain}=L;
 const C=86,hub=108;   // middle of the knot; where the legs meet
 // lift: the game lowers it, and with it the knot; the legs and the top of the rope stay where they are
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hub,0]).bone('lift','body',[0,C,0]).bone('abdomen','lift',[0,C+4,0]);
 // ---- the legs: thin as dead branches, thinner toward the foot
 const rest={};
 for(const[base,az,k,j,f]of LEGS)for(const[s,n]of sides){
  const name=base=='blade'?'blade_'+n:`${base}_${n}`,a=(az+R(-6,6))/D,dir=[s*Math.sin(a),0,-Math.cos(a)],
   at=([d,y])=>[dir[0]*d,y,dir[2]*d],jit=R(-4,4),hip=at([3,hub]),knee=at([k[0]+R(-4,4),k[1]+jit]),joint=at([j[0]+R(-3,3),j[1]+R(-7,7)]),foot=at([f[0]+R(-3,2),f[1]]);
  const limbMat=L.limb([104,90,90],{glow:.55}),fold=L.skinfold([128,108,106],{folds:1.8,veins:.5,vein:[84,44,66],glow:.24}),fat=R(0,1)<.35?1:0;
  m.bone(name,'body',hip);L.living(m,name,hip,knee,4+fat,3,limbMat,{r,bow:2.2,hair:true});
  m.bone(name+'_lower',name,knee);L.knuckled(m,name+'_lower',knee,5+fat,fold,r,'knot');L.living(m,name+'_lower',knee,joint,3+fat,2,limbMat,{r,bow:1.6,hair:true});
  m.bone(name+'_foot',name+'_lower',joint);L.knuckled(m,name+'_foot',joint,3+fat,fold,r,'knot');
  {const mid=joint.map((v,i)=>v+(foot[i]-v)*R(.4,.6));mid[0]+=R(-1.5,1.5);mid[2]+=R(-1.5,1.5);const c=seg(m,name+'_foot',joint,mid,2,2,limbMat,{name:'limb'});seg(m,name+'_foot',c,foot,1,1,limbMat,{name:'claw'});}
  rest[name]={hip,knee,joint,foot,dir};}
 // ---- a twisted rope of silk down to the knot, five lengths over each other so that they draw apart and stay joined
 // one twisted strand from the hub into the knot. It is stretched as she lowers herself (spider_boss_anims)
 m.bone('strand','body',[0,hub,0]);
 for(let k=0;k<4;k++)m.cube('strand',[(k%2?.5:-.5)-1,hub-4-k*2,-1],[2,4,2],k%2?oldSilk:shroud,{name:'strand',rot:[0,k*28,0]});
 m.cube('body',[-4,hub-3,-4],[8,6,8],oldSilk,{name:'hub',rot:[30,45,20]});
 // ---- the clot the faces grow from: dark, so that each face stands out against it
 for(let i=0;i<13;i++){const u=i/12*1.55-.6,a=i*2.4,q=Math.sqrt(1-u*u),p=[Math.cos(a)*q*5,C+u*11+2,Math.sin(a)*q*5],w=R(11,15)|0;
  m.cube('abdomen',p.map(v=>v-w/2),[w,w-3,w],[silk([64,58,62]),silk([48,42,48]),silk([78,68,72])][i%3],{name:'clot',rot:[R(-35,35),R(0,90),R(-35,35)]});}
 const head=[0,C,0];m.bone('look','lift',head).bone('head','look',head);
 // ---- eight faces, every one tipped down toward whoever stands below
 for(const F of FACES){const[az,dy,rad,down,roll,W,H,o]=F;const a=az/D,p=[Math.sin(a)*rad,C+dy,-Math.cos(a)*rad],yaw=-az,rot=[-down,yaw,roll];
  const top=Math.round(H*.24),low=Math.round(H*.24),mid=H-top-low,x0=p[0]-W/2,y0=p[1]-H/2,z=p[2];
  const n_='face_'+(FACES.indexOf(F)+1);m.bone(n_,'abdomen',p);
  const P=(name,x,y,dz,w,h,d,mat)=>m.cube(n_,[x0+x,y0+y,z+dz],[w,h,d],mat,{name,rot,pivot:p});
  const worn=(ox,oy)=>L.stitched(W,H,ox,oy,visage(W,H,ox,oy,o),Math.abs(az)%3);
  P('face_brow',1,low+mid,-.6,W-2,top,3,worn(1,0));
  P('face',0,low,-1.5,W,mid,3,worn(0,top));
  P('face_chin',2,0,-.7,W-4,low,3,worn(2,top+mid));
  const nh=Math.round(H*.22);P('nose',W/2-1,H-Math.round(H*.77)+2,-2.5,2,nh,1,(f,w,h,rn,c)=>{const b=porcelain(f,w,h,rn,c),t=o.tone||[194,186,170];return(x,y)=>[...sh(t,f=='down'?.55:f=='north'?(x?.92:1.08):.7),y==h-1?0:.16]});
  P('face_hood',-2,-2,1.2,W+4,H+4,1,hood);
  L.curl(m,n_,[x0,y0,z-1.5],W,H,L.skinfold((o.tone||[194,186,170]).map(v=>v-8),{folds:1.5,veins:0}),r,{rot,pivot:p});}
 // ---- the maw: underneath. A ragged ring of skin lobes, raw inside, then rings going up into the dark
 const low=C-20,ring=(rad,y,n,h,d,mat,name,{off=0,tilt=0,jy=0,w=2}={})=>{for(let i=0;i<n;i++){const len=Math.round(2*Math.PI*rad/n)+w,dy=jy?R(-jy,jy):0,p=[0,y+dy,rad];
   m.cube('head',[-len/2,y+dy,rad-d/2],[len,h+(jy?(R(0,3)|0):0),d],mat,{name,rot:[tilt?-tilt+R(-9,9):0,(i/n+off)*360+(jy?R(-8,8):0),0],pivot:[0,y+dy,0]});}};
 m.cube('head',[-6,low+7,-6],[12,1,12],void_,{name:'throat'});
 m.cube('head',[-2,low+6.4,-2],[4,1,4],ember,{name:'gleam',rot:[0,45,0]});
 ring(12,low+2,11,3,4,lip,'lip',{jy:2.2,w:2});ring(9,low+3,10,3,3,gum,'gum',{off:.05});ring(7,low+4,8,4,3,gum2,'gullet',{off:.02});ring(4.5,low+5,6,2,3,deep,'gullet_deep');
 for(let i=0;i<13;i++){const a=(i*360/13+8+R(-7,7))/D,u=[Math.sin(a),Math.cos(a)],big=i%3==0,at=(d,y)=>[u[0]*d,y,u[1]*d],p=at(10,low+2.6),q=at(8.4,low+(big?-.6:.8));
  seg(m,'head',p,q,2,2,tip,{name:'tooth',extra:0});if(big)seg(m,'head',q,at(6.4,low-2),1,1,tip,{name:'tooth',extra:0});}
 for(let i=0;i<5;i++){const a=(i*72+40)/D;seg(m,'head',[Math.sin(a)*6,low+4,Math.cos(a)*6],[Math.sin(a)*3.6,low+2.6,Math.cos(a)*3.6],1,1,tip,{name:'tooth',extra:0});}
 for(const[s,n]of sides){const p=[s*13,low+6,-4];m.bone('jaw_'+n,'head',p);const k=seg(m,'jaw_'+n,p,[s*17,low-1,-8],2,2,knot_,{name:'mandible'});seg(m,'jaw_'+n,k,[s*14,low-9,-10],1,1,tooth,{name:'fang'});}
 // ---- hair: long waving locks that fall between the faces and never over the mouth
 const turn=([x,y,z],[a,b,c])=>{a/=D;b/=D;c/=D;[y,z]=[y*Math.cos(a)-z*Math.sin(a),y*Math.sin(a)+z*Math.cos(a)];[x,z]=[x*Math.cos(b)+z*Math.sin(b),-x*Math.sin(b)+z*Math.cos(b)];return[x*Math.cos(c)-y*Math.sin(c),x*Math.sin(c)+y*Math.cos(c),z]};
 const hair=(b,p,len,w,n,tone,out=1)=>{let a=p,ph=R(0,6);const az=Math.atan2(p[0],-p[2])*D,l=Math.round(len/n);
  for(let i=0;i<n;i++){const rot=[-[16,3,-9][i]*out+R(-6,6),-az+R(-14,14),R(-13,13)];m.cube(b,[a[0]-w/2,a[1]-l,a[2]-.5],[w,l,1],lock(ph+i*l/9,{end:i==n-1,tone}),{name:'hair',rot,pivot:a});
   const d=turn([0,-l+1,0],rot);a=a.map((v,k)=>v+d[k]);}};
 for(const[az,y,rad,len,w]of[[28,C+14,19,32,7],[99,C+12,20,36,8],[172,C+9,21,33,7],[252,C+15,19,37,8],[327,C+12,19,26,6],[-34,C+22,13,30,6],[137,C+22,13,40,7],[235,C+20,13,28,6]]){
  const a=az/D;hair('abdomen',[Math.sin(a)*rad,y,-Math.cos(a)*rad],len+R(-3,3),w,3,az%2?[92,80,80]:[134,128,126]);}
 // and a little off two of the knees, as moss hangs from dead branches
 for(const name of['leg_2_right','leg_3_left','blade_left']){const l=rest[name],p=l.knee.map((v,i)=>v+(l.joint[i]-v)*R(.15,.5));hair(name+'_lower',p,R(16,28),4,2,[150,148,146],.3);}
 // ---- cocoons caught in the hair, and the one who still reaches out
 const cocoon=(b,x,y,z,s,tilt)=>{m.bone(b,'abdomen',[x,y+12,z]);const o=name=>({name,rot:[0,0,tilt],pivot:[x,y+12,z]}),n=Math.round;
  m.cube(b,[x-.5,y,z-.5],[1,12,1],strand,o('thread'));let top=y;for(const[w,h,d,mat]of[[3,3,3,shroud],[5,5,4,shroud],[3,4,3,oldSilk]]){top-=n(h*s);m.cube(b,[x-n(w*s)/2,top,z-n(d*s)/2],[n(w*s),n(h*s),n(d*s)],mat,o('cocoon'));}};
 cocoon('cocoon_a',-21,C-16,8,1.2,7);cocoon('cocoon_b',18,C-24,14,.9,-8);cocoon('cocoon_torn',22,C-12,-4,.9,-13);
 m.bone('hand','cocoon_torn',[24,C-14,-5]).cube('hand',[24,C-22,-6],[1,8,1],bone,{name:'arm',rot:[0,0,28],pivot:[24,C-14,-5]});
 // ---- the weak state's cocoon: two halves round the knot, only shown while it wraps itself
 m.bone('shell','lift',[0,C,0]);
 for(const[s,n]of sides){const b='shell_'+n,X=(a,w)=>s>0?a:-a-w;m.bone(b,'shell',[s*22,C,0]);
  for(const[x,y,z,w,h,d,roll,yaw,k]of[[10,-14,-18,11,28,12,3,-24,1],[14,-18,-7,11,36,15,-2,0,0],[9,-14,7,11,29,12,4,23,1],[0,16,-12,15,9,24,15,0,0],[0,-27,-9,12,10,18,-18,0,1]])
   m.cube(b,[X(x,w),C+y,z],[w,h,d],L.wrap(k?[196,194,186]:[222,222,212]),{name:'shell_wrap',rot:[0,s*yaw,s*roll]});}
 // ---- stand it on the ground
 // claws that go on down into the ground: hidden on the flat, they still touch where it drops away
 for(const[name,l]of Object.entries(rest)){m.bone(name+'_tip',name+'_foot',l.foot);L.seg(m,name+'_tip',l.foot,[l.foot[0]+l.dir[0]*2,l.foot[1]-12,l.foot[2]+l.dir[2]*2],1,1,L.limb([104,90,90],{glow:.55}),{name:'stake'});}
 extra?.(m,{C,hub,low,rest,FACES});
 L.fit(m);const dy=-Math.min(...m.quads().filter(q=>/_foot$/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));
 for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}
 for(const l of Object.values(rest))for(const k of['hip','knee','joint','foot'])l[k]=[l[k][0],l[k][1]+dy,l[k][2]];
 m.rest=rest;m.C=C+dy;m.low=low+dy;animate(m);return m;
}

// ---- moving. A leg is solved so that its foot's end goes where asked: the hip swings, the two long joints bend.
const rotAxis=([x,y,z],t)=>{const c=Math.cos(t),s=Math.sin(t),k=1-c;return[[c+x*x*k,x*y*k-z*s,x*z*k+y*s],[y*x*k+z*s,c+y*y*k,y*z*k-x*s],[z*x*k-y*s,z*y*k+x*s,c+z*z*k]]};
const euler=M=>[Math.atan2(M[2][1],M[2][2])*D,Math.asin(Math.max(-1,Math.min(1,-M[2][0])))*D,Math.atan2(M[1][0],M[0][0])*D];
const mul=(A,B)=>A.map(r=>[0,1,2].map(j=>r[0]*B[0][j]+r[1]*B[1][j]+r[2]*B[2][j]));
/** move: how far the foot goes from where it stands. Returns the three rotations. */
export function reach(l,move){const{hip,knee,joint,foot,dir:u}=l,axis=[-u[2],0,u[0]],T=foot.map((v,i)=>v+move[i]);
 const yaw=Math.atan2(T[0]-hip[0],T[2]-hip[2])-Math.atan2(foot[0]-hip[0],foot[2]-hip[2]);
 const P=p=>[(p[0]-hip[0])*u[0]+(p[2]-hip[2])*u[2],p[1]],len=(a,b)=>Math.hypot(b[0]-a[0],b[1]-a[1]),ang=(a,b)=>Math.atan2(b[1]-a[1],b[0]-a[0]);
 const h=P(hip),k=P(knee),j=P(joint),f=P(foot),t=[Math.hypot(T[0]-hip[0],T[2]-hip[2]),T[1]];
 const l1=len(h,k),l2=len(k,j),l3=len(j,f),a3=ang(j,f),J=[t[0]-Math.cos(a3)*l3,t[1]-Math.sin(a3)*l3],d=len(h,J);
 if(d>l1+l2)throw Error('leg too short '+d+' '+(l1+l2));
 const a1=ang(h,J)+Math.acos(Math.max(-1,Math.min(1,(l1*l1+d*d-l2*l2)/(2*l1*d)))),K=[h[0]+Math.cos(a1)*l1,h[1]+Math.sin(a1)*l1],a2=ang(K,J);
 const t1=a1-ang(h,k),t2=a2-ang(k,j),t3=ang(J,t)-a3;
 return[euler(mul(rotAxis([0,1,0],yaw),rotAxis(axis,t1))),euler(rotAxis(axis,t2-t1)),euler(rotAxis(axis,t3-t2))];}
const ORDER=['blade_right','leg_2_left','leg_1_right','leg_3_left','blade_left','leg_2_right','leg_1_left','leg_3_right'];
function animate(m){
 const times=(len,n)=>[...Array(n+1)].map((_,i)=>+(len*i/n).toFixed(4)),TAU=Math.PI*2;
 const leg=(keys,name,ts,fn)=>{const A=ts.map(t=>[t,reach(m.rest[name],fn(t))]);['','_lower','_foot'].forEach((s,i)=>keys[name+s]={r:A.map(([t,v])=>[t,v[i]])})};
 // the knot hangs still and only swings a little; nothing that stands moves
 const hang=(keys,len,fn,n=16)=>{const ts=times(len,n);for(const b of['head','abdomen'])keys[b]={p:ts.map(t=>[t,fn(t)])};for(let k=1;k<8;k++)keys['rope_'+k]={p:ts.map(t=>[t,fn(t).map(v=>v*k/7)])};};
 // walk: eight seconds, one leg at a time, a second in the air and seven on the ground going back
 const walk={},S=20,len=8;
 ORDER.forEach((name,i)=>leg(walk,name,times(len,64),t=>{const x=((t-i)%len+len)%len;if(x<1){const e=(1-Math.cos(x*Math.PI))/2;return[0,Math.sin(x*Math.PI)*14,S/2-S*e]}return[0,0,-S/2+S*(x-1)/(len-1)]}));
 hang(walk,len,t=>[Math.sin(TAU*t/len)*1.2,Math.sin(TAU*t/len*2)*.6,0]);
 const idle={};
 hang(idle,6,t=>[0,-1.5+1.5*Math.cos(TAU*t/6),0],12);
 leg(idle,'blade_right',times(6,24),t=>{const u=t>3&&t<4.5?Math.sin((t-3)/1.5*Math.PI):0;return[0,u*9,-u*4]});
 for(const[s,n]of sides)idle['jaw_'+n]={r:[[0,[0,0,0]],[2,[0,0,s*7]],[2.6,[0,0,0]],[6,[0,0,0]]]};
 // lowered: the rope pays out until the mouth is at a player's knee and the faces at sword height
 const low={},drop=m.low-12;hang(low,1,()=>[0,-drop,0],1);
 for(const[s,n]of sides)low['jaw_'+n]={r:[[0,[0,0,s*28]]]};
 low.cocoon_a={r:[[0,[0,0,-42]]]};low.cocoon_b={r:[[0,[0,0,46]]]};low.cocoon_torn={r:[[0,[0,0,40]]]};
 m.drop=drop;m.anims={idle:{length:6,loop:'loop',keys:idle},walk:{length:len,loop:'loop',keys:walk},lowered:{length:1,loop:'hold',keys:low}};
}

if(process.argv[1]?.endsWith('spider_star.mjs')){
 const m=maw();L.write(m);
 const box=m.quads().filter(q=>!q.b.startsWith('shell')),b=[0,1,2].map(i=>{const v=box.flatMap(q=>q.p.map(p=>p[i]));return((Math.max(...v)-Math.min(...v))/16).toFixed(2)});
 console.log('w h d',b.join(' x '),'lip',(m.low/16).toFixed(2),'knot middle',(m.C/16).toFixed(2),'drop',m.drop,'boxes without shell',m.bones.filter(b=>!b.name.startsWith('shell')).reduce((n,b)=>n+b.cubes.length,0));
}
