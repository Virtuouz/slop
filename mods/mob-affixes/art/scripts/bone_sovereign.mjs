import{Model,finish,cl,sh,mix,stone,stamp,wave,R,P,Sc}from'./kit.mjs';
// ---- materials: weathered bone, rotten crimson cloth, tarnished trim, one cold blue glow
const BLUE=[92,190,255],PALE=[215,244,255],DEEP=[36,92,190];
const bone=(tint=1)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=mix([178,170,150],[104,96,82],g[y*w+x]*.85);if(g[y*w+x]>.94)c=[72,66,56];if(y==h-1&&h>1)c=sh(c,.7);if(y==0&&h>2)c=sh(c,1.1);if(f=='down')c=sh(c,.62);return[...sh(c,tint),0]}};
const horn=stone([142,124,100],[78,64,52],{streak:.3});
const cloth=(trim=false)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map((_,x)=>(x%4<2?1.08:.8)+r()*.14);return(x,y)=>{
 if(trim&&y>=h-2&&h>3&&f!='up'&&f!='down')return[...sh([142,118,62],g[y*w+x]>.7?.62:y==h-2?1.05:.85),0];
 let c=sh([98,26,40],col[x]*(.82+g[y*w+x]*.3)*(1-.28*y/Math.max(1,h)));if(g[y*w+x]>.965)c=[28,10,16];if(f=='down')c=sh(c,.6);return[...c,0]}};
const trim=stone([158,134,72],[86,70,40]);
const iron=stone([76,70,66],[40,34,32]);
const wrap=stone([70,48,36],[34,22,18]);
const string=(f,w,h,r)=>(x,y)=>[...mix(PALE,BLUE,r()*.7),1];
const soul=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2+.01);return[...(d<.5?PALE:d<1?BLUE:DEEP),1]};
const face=(f,w,h,r)=>{const b=bone(1)(f,w,h,r);if(f!='north')return b;
 const rows=['........','.k....k.','kEekkeEk','kekkkkek','.kk..kk.','...kk...','........'];
 return(x,y)=>{const e=rows[y]?.[x];return e=='k'?[16,14,18,0]:e=='E'?[...PALE,1]:e=='e'?[...BLUE,1]:b(x,y)}};
const teeth=(f,w,h,r)=>(x,y)=>x%2?[30,26,26,0]:[...mix([198,188,160],[120,106,84],r()*.6),0];

const m=new Model('bone_sovereign',128,128,41);
m.bone('root',null,[0,0,0]).bone('body','root',[0,21,0]);
// ---- hips
m.cube('body',[-4,20,-2],[8,3,4],bone(.9),{name:'pelvis'}).cube('body',[-1,18.5,-1.5],[2,2,3],bone(.75),{name:'tailbone'})
 .cube('body',[-4.5,21.6,-2.5],[9,2,5],wrap,{name:'belt',inflate:-.15}).cube('body',[-1.5,21,-3.1],[3,3,1],trim,{name:'buckle'});
m.bone('tabard','body',[0,21.5,-2.6],[5,0,0]);
m.cube('tabard',[-2.5,13,-3.1],[5,8,1],cloth(true),{name:'tabard'}).cube('tabard',[-2.5,10,-3.1],[2,3,1],cloth(),{name:'tabard_rag',inflate:-.02}).cube('tabard',[1.5,11.5,-3.1],[1,2,1],cloth(),{name:'tabard_rag',inflate:-.02});
// ---- legs
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*3;
 m.bone('leg_'+n,'root',[x,20.5,0],[0,0,s*3]).cube('leg_'+n,[x-1,11,-1],[2,10,2],bone(),{name:'thigh'}).cube('leg_'+n,[x-1.5,19,-1.5],[3,2,3],bone(.85),{name:'hip_joint'});
 m.bone('shin_'+n,'leg_'+n,[x,11,0],[0,0,s*-2]).cube('shin_'+n,[x-1.5,9.8,-1.6],[3,2,3],bone(1.08),{name:'knee'}).cube('shin_'+n,[x-1,1,-1],[2,9,2],bone(.9),{name:'shin'})
  .cube('shin_'+n,[x-2,0,-4],[4,2,6],bone(.8),{name:'foot'});}
m.cube('shin_left',[1.5,3,-1.5],[3,3,3],iron,{name:'shackle'});
// ---- torso: spine, open ribcage, soul light
m.bone('torso','body',[0,22.5,0],[-3,0,0]);
for(let i=0;i<5;i++)m.cube('torso',[-1,22.6+i*2.1,.6],[2,2,2],bone(i%2?.82:1),{name:'vertebra'});
m.cube('torso',[-.5,23,2.2],[1,10,1],bone(.7),{name:'spine_ridge'});
[[30.6,5.5],[28,5.5],[25.6,4.5]].forEach(([y,hw],i)=>{for(const s of[-1,1]){const n=s<0?'right':'left',broken=i==2&&s>0,X=(a,w)=>s>0?a:-a-w;
 m.cube('torso',[X(.8,hw-1),y,1.2],[Math.ceil(hw-1),1,1],bone(.85),{name:'rib_back_'+n,inflate:.05});
 m.cube('torso',[X(hw-1,1),y-.3,broken?-1:-3.6],[1,1,broken?3:5],bone(),{name:'rib_side_'+n,inflate:.15,rot:[-5,0,0]});
 if(!broken)m.cube('torso',[X(1.2,Math.ceil(hw-2)),y-.8,-4],[Math.ceil(hw-2),1,1],bone(1.05),{name:'rib_front_'+n,inflate:.1,rot:[0,s*10,s*(8+i*4)]});}});
m.cube('torso',[-1,27,-4.3],[2,5,1],bone(.95),{name:'sternum',rot:[0,0,5]});
m.cube('torso',[-6,32,-1.5],[12,2,4],bone(),{name:'clavicle'});
m.bone('soul','torso',[0,28.5,-.8]);
m.cube('soul',[-1.5,27,-2.3],[3,3,3],soul,{name:'soul',rot:[0,0,45]}).cube('soul',[-1,30.4,-1],[1,1,1],soul,{name:'mote'}).cube('soul',[1,25.4,-1.6],[1,1,1],soul,{name:'mote'});
// ---- mantle: shoulders, collar, clasp
for(const s of[-1,1]){const n=s<0?'right':'left',X=(a,w)=>s>0?a:-a-w;
 m.bone('drape_'+n,'torso',[s*3,34.5,.5]);
 m.cube('drape_'+n,[X(2.5,6),33,-2.5],[6,2,7],cloth(),{name:'shoulder_cloth',rot:[0,0,s*-12],pivot:[s*3,34,0]})
  .cube('drape_'+n,[X(7.4,2),29.5+(s>0?1:0),-1.5],[2,s>0?3:4,6],cloth(true),{name:'shoulder_fall',rot:[0,0,s*6]});
 m.cube('torso',[X(1.6,3),33.4,-3.2],[3,3,1],cloth(true),{name:'lapel',rot:[0,0,s*-28]});
 m.cube('torso',[X(3,2),32,-3.8],[2,2,1],trim,{name:'clasp'});}
m.cube('torso',[-4,33,2.6],[8,4,2],cloth(true),{name:'high_collar',rot:[-12,0,0]});
m.cube('torso',[-3,31.6,-3.9],[6,1,1],iron,{name:'chain',rot:[0,0,-4],inflate:-.2});
// ---- cape: three columns, two joints each, ragged ends
const cape=(n,x,w,z,l1,l2,rags,yaw)=>{const top=33.6;m.bone('cape_'+n,'torso',[x+w/2,top,z],[-7,yaw,0]);m.cube('cape_'+n,[x,top-l1,z],[w,l1,1],cloth(),{name:'cape_'+n});
 m.bone('cape_'+n+'_low','cape_'+n,[x+w/2,top-l1,z+.5],[-3,0,0]).cube('cape_'+n+'_low',[x,top-l1-l2,z],[w,l2,1],cloth(true),{name:'cape_'+n+'_low',inflate:-.04});
 for(const[dx,wd,h]of rags)m.cube('cape_'+n+'_low',[x+dx,top-l1-l2-h,z],[wd,h,1],cloth(),{name:'rag',inflate:-.06});};
cape('mid',-3,6,3.9,13,10,[[0,2,4],[3,1,2],[4,2,3]],0);
cape('left',2.8,5,3.3,12,9,[[0,1,2],[2,2,5],[4,1,1]],12);
cape('right',-7.8,5,3.3,12,11,[[0,2,2],[2,1,4],[4,1,2]],-12);
// ---- neck and head
m.bone('neck','torso',[0,33,.5]).cube('neck',[-1,32.8,-.5],[2,4,2],bone(.8),{name:'neck'});
m.bone('look','neck',[0,36,0]).bone('head','look',[0,36,0]);
m.cube('head',[-4,37,-5],[8,7,8],face,{name:'skull'}).cube('head',[-3,35.8,-4.6],[6,2,4],teeth,{name:'upper_teeth',inflate:-.1});
m.bone('jaw','head',[0,37,0],[6,0,0]).cube('jaw',[-3,34,-4.5],[6,2,5],stamp(bone(.85),'north',['k.kk.k','......'],{k:[30,26,26,0]}),{name:'jaw'});
m.cube('head',[-4,43,-5],[8,2,8],trim,{name:'circlet',inflate:.25});
for(const[x,h]of[[-4.3,2],[-1,3],[2.3,2]])m.cube('head',[x,45,-5.3],[2,h,1],trim,{name:'circlet_point'});
m.cube('head',[-.5,43.6,-5.9],[1,1,1],string,{name:'circlet_gem'});
// branching antlers; the right one has a snapped beam
for(const s of[-1,1]){const n=s<0?'right':'left',b='antler_'+n;m.bone(b,'head',[s*3,43.5,0]);
 const seg=(a,z,len,ang,th,rx=0,name='antler')=>{const[x,y]=a;m.cube(b,[s*x-th/2,y,z-th/2],[th,len,th],horn,{name,pivot:[s*x,y,z],rot:[rx,0,-s*ang]});const q=ang*Math.PI/180,p=rx*Math.PI/180;return[x+Math.sin(q)*(len-.6),y+Math.cos(q)*Math.cos(p)*(len-.6)]};
 const a=seg([3,43.6],0,6,58,2);const c=seg(a,0,6,22,2);
 seg([a[0]-1,a[1]-.5],-.2,5,-12,1,18,'tine');seg(a,0,4,96,1,10,'tine');
 if(s>0){const d=seg(c,0,6,40,1);seg(c,.1,5,-14,1,-12,'tine');seg([c[0]+1.6,c[1]+2],.2,3,88,1,0,'tine');seg(d,0,3,8,1,8,'tine')}
 else{seg(c,0,3,-4,1,10,'tine');seg(c,.2,2,62,2,0,'snapped')}}
// ---- arms
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*7;
 m.bone('arm_'+n,'torso',[x-s*.5,32.5,.5],[2,0,s*9]).cube('arm_'+n,[x-1.5,31,-1],[3,3,3],bone(1.05),{name:'shoulder'}).cube('arm_'+n,[x-1,24.5,-.5],[2,7,2],bone(),{name:'upper_arm'});
 m.bone('forearm_'+n,'arm_'+n,[x,24.5,.5],[12,0,s*-3]).cube('forearm_'+n,[x-1.5,23.5,-1],[3,2,3],bone(.85),{name:'elbow'}).cube('forearm_'+n,[x-1,18,-.5],[2,6,2],bone(.92),{name:'forearm'})
  .cube('forearm_'+n,[x-1.5,19,-1],[3,3,3],s<0?iron:wrap,{name:'bracer',inflate:-.15}).cube('forearm_'+n,[x-1.5,15.5,-1],[3,3,3],bone(.8),{name:'hand'});
 if(s<0)for(const dx of[-1.4,.4])m.cube('forearm_right',[x+dx,13.6,-.8],[1,2,1],bone(1),{name:'finger'});}
// ---- bow: a spine with rib tips, gripped in the left hand
const H=[7,17,.5];
m.bone('bow','forearm_left',H,[-14,28,-6]);
m.cube('bow',[6,15,-.5],[2,4,2],wrap,{name:'grip',inflate:.3});
for(const s of[-1,1]){[[2.3,0],[4.6,.3],[6.9,1],[9.2,2.1],[11.4,3.4]].forEach(([d,dz],i)=>{const y=17+s*d-1,w=i<3?2:1.5;
  m.cube('bow',[6,y,-.5+dz],[2,2,2],bone(i%2?.86:1.08),{name:'bow_vertebra',rot:[s*i*7,0,0],inflate:i<2?.1:-.1});
  if(i<4)m.cube('bow',[6.5,y+.5,-2.5+dz],[1,1,2],bone(.75),{name:'bow_spur',rot:[s*(14+i*6),0,0]});});
 m.cube('bow',[6.5,s>0?29:2,4],[1,3,1],bone(1.15),{name:'bow_rib_tip',rot:[s*38,0,0],pivot:[7,17+s*12,4.5]});}
const NZ=5,HALF=14;
for(const s of[-1,1]){const n=s>0?'top':'bottom';m.bone('string_'+n,'bow',[7,17+s*HALF,.5+NZ]).cube('string_'+n,[6.5,s>0?17:3,NZ],[1,HALF,1],string,{name:'string',inflate:-.3});}
m.bone('arrow','bow',[7,17,.5+NZ]);
m.cube('arrow',[6.5,16.5,-12],[1,1,17],stamp(string,'none',[],{}),{name:'arrow_shaft',inflate:-.2}).cube('arrow',[6,16,-14],[2,2,3],soul,{name:'arrow_head',rot:[0,0,45]}).cube('arrow',[6.5,15,3],[1,4,2],cloth(),{name:'fletching',inflate:-.25});
m.pack();

// ---- arm solver: finds joint angles that put the hands (and the bow) where a pose needs them
const app=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
const B=n=>m.bones.find(b=>b.name==n);
const sub=(a,b)=>a.map((v,i)=>v-b[i]),add=(a,b)=>a.map((v,i)=>v+b[i]),len=a=>Math.hypot(...a),mul=(a,k)=>a.map(v=>v*k);
const D2R=Math.PI/180,pitched=a=>({up:[0,Math.cos(a*D2R),Math.sin(a*D2R)],back:[0,-Math.sin(a*D2R),Math.cos(a*D2R)]});
function descend(x,cost,step=40){let best=cost(x);for(;step>.25;step*=.6){let moved=1,it=0;while(moved&&it++<30){moved=0;for(let i=0;i<x.length;i++)for(const d of[step,-step]){const y=[...x];y[i]+=d;const c=cost(y);if(c<best-1e-6){best=c;x=y;moved=1;break}}}}return[x,best]}
function solve(x0,cost,tries){let[x,c]=descend(x0,cost);let seed=7;const rnd=()=>(seed=(seed*16807)%2147483647)/2147483647;
 for(let k=0;k<tries;k++){const[y,d]=descend(x0.map(()=>(rnd()-.5)*180),cost);if(d<c){x=y;c=d}}return[x,c]}
const posed=(base,side,a)=>({...base,['arm_'+side]:{r:a.slice(0,3)},['forearm_'+side]:{r:[a[3],a[4],0]}});
/** base: pose of body bones. L: {hand, up, back, elbow} in world space. Returns [angles(5), bow angles(3)] */
function solveLeft(base,L,prev){
 const c=a=>{m.pose=posed(base,'left',a);const hand=app(m.matrix(B('forearm_left')),H);let e=len(sub(hand,L.hand))**2;if(L.elbow)e+=.06*len(sub(app(m.matrix(B('arm_left')),[7,24.5,.5]),L.elbow))**2;
  return e+a.reduce((s,v)=>s+v*v,0)*2e-4+Math.max(0,-a[3]-10)**2*.05};
 const[a,err]=solve(prev?.a||[40,0,0,20,0],c,prev?0:14);
 const cb=b=>{m.pose={...posed(base,'left',a),bow:{r:b}};const M=m.matrix(B('bow'));return len(sub([M[1],M[5],M[9]],L.up))**2*100+len(sub([M[2],M[6],M[10]],L.back))**2*100+b.reduce((s,v)=>s+v*v,0)*1e-4};
 const[b]=solve(prev?.b||[0,0,0],cb,prev?0:14);
 m.pose={...posed(base,'left',a),bow:{r:b}};const M=m.matrix(B('bow'));const res={a,b,err,M,hand:app(M,H)};m.pose=null;return res}
function solveRight(base,target,elbow,prev){
 const c=a=>{m.pose=posed(base,'right',a);let e=len(sub(app(m.matrix(B('forearm_right')),[-7,16.5,.5]),target))**2;if(elbow)e+=.05*len(sub(app(m.matrix(B('arm_right')),[-7,24.5,.5]),elbow))**2;
  return e+a.reduce((s,v)=>s+v*v,0)*2e-4+Math.max(0,-a[3]-10)**2*.05};
 const[a,err]=solve(prev?.a||[40,0,0,60,0],c,prev?0:14);const miss=len(sub((m.pose=posed(base,'right',a),app(m.matrix(B('forearm_right')),[-7,16.5,.5])),target));m.pose=null;return{a,err,miss}}

// ---- animation building
const merge=(...o)=>{const r={};for(const a of o)for(const[b,ch]of Object.entries(a))r[b]={...r[b],...ch};return r};
const CAPES=['mid','left','right'];
const capeKeys=ks=>{const o={};for(const n of CAPES){const s=n=='left'?1:n=='right'?-1:0;
 o['cape_'+n]=R(ks.map(([t,back,out=0])=>[t,-back*(s?.85:1),0,s*out]));o['cape_'+n+'_low']=R(ks.map(([t,back,out=0])=>[t,-back*.7,0,s*out*.4]));}
 for(const s of[-1,1])o['drape_'+(s<0?'right':'left')]=R(ks.map(([t,back,out=0])=>[t,0,0,s*(out*1.5+back*.25)]));return o};
const noArrow=len=>({arrow:Sc([[0,0],[len,0]])});

// bow shots: raise, draw (solved densely so the right hand stays on the string), loose at the strike
function shot({length,strike,raise,full,elev,anchor,reach,yaw,lean,neck,hips,hold=.3,drop=1.2}){
 const up=pitched(elev),dir=[0,up.back[2]*0+Math.sin(elev*D2R),-Math.cos(elev*D2R)],DMAX=10;
 const hand=add(anchor,mul(dir,reach));
 const base=k=>({body:{p:[0,-drop*k,0]},torso:{r:[lean*k,yaw*k,0]},neck:{r:[neck*k,-yaw*k,0]},leg_left:{r:[hips*k,0,0]},leg_right:{r:[-hips*k,0,0]},shin_left:{r:[-hips*k*1.2,0,0]},shin_right:{r:[-4*k,0,0]}});
 const times=[raise],draw=8;for(let i=1;i<=draw;i++)times.push(raise+(full-raise)*i/draw);times.push(strike,strike+.07,strike+.3);if(hold>.3)times.push(strike+hold);
 const keys={},push=(b,c,t,v)=>{((keys[b]??={})[c]??=[]).push([+t.toFixed(4),v])};
 const zero=t=>{for(const b of['arm_left','forearm_left','arm_right','forearm_right','bow'])push(b,'r',t,[0,0,0])};
 zero(0);let pl,pr,maxe=[0,0];
 for(const t of times){const loose=t>strike+.001;const q=Math.min(1,Math.max(0,(t-raise)/(full-raise))),D=loose?0:DMAX*q*q*(3-2*q);
  const bs=base(1),kick=t>strike+.001?(t>strike+.1?.5:1):0;
  const L=solveLeft(bs,{hand:add(hand,mul(dir,kick*.8)),...pitched(elev-kick*9),elbow:null},pl);pl=L;
  const nock=add(L.hand,mul(pitched(elev).back,NZ+(loose?DMAX:D)));const tgt=loose?add(nock,[-3*kick,1*kick,2*kick]):nock;
  const Rr=solveRight(bs,tgt,add(tgt,[-9,3,-1]),pr);pr=Rr;maxe=[Math.max(maxe[0],L.err),Math.max(maxe[1],loose?0:Rr.miss)];
  push('arm_left','r',t,L.a.slice(0,3));push('forearm_left','r',t,[L.a[3],L.a[4],0]);push('bow','r',t,L.b);push('arm_right','r',t,Rr.a.slice(0,3));push('forearm_right','r',t,[Rr.a[3],Rr.a[4],0]);}
 zero(length);console.log('shot: left cost, right hand max distance from string',maxe.map(v=>v.toFixed(2)).join(' '));
 // body pose
 const env=[[0,0],[raise,1],[strike,1],[strike+hold,1],[length,0]];
 for(const b of Object.keys(base(1)))for(const c of Object.keys(base(1)[b]))keys[b]={...keys[b],[c]:env.map(([t,k])=>[t,base(k)[b][c]])};
 // string and arrow
 const st=[[0,0],[raise,0]];for(let i=1;i<=draw;i++){const q=i/draw;st.push([+(raise+(full-raise)*q).toFixed(4),DMAX*q*q*(3-2*q)])}
 st.push([strike,DMAX],[strike+.05,0],[strike+.1,1.6],[strike+.15,-.8],[strike+.2,0],[length,0]);
 for(const s of[-1,1]){const n='string_'+(s>0?'top':'bottom');keys[n]={r:st.map(([t,D])=>[t,[-s*Math.atan(D/HALF)/D2R,0,0]]),s:st.map(([t,D])=>[t,Math.hypot(D,HALF)/HALF])}}
 keys.arrow={s:[[0,0],[raise-.12,0],[raise,1],[strike,1],[strike+.03,0],[length,0]],p:st.filter(([t])=>t<=strike+.001).concat([[length,0]]).map(([t,D])=>[t,[0,0,D]])};
 return{length,loop:'once',keys:merge(keys,capeKeys([[0,0],[raise,7,3],[full,4,2],[strike,5,2],[strike+.12,20,7],[strike+.4,8,3],[length,0]]),
  {soul:{s:[[0,1],[raise,1.1],[full,1.35],[strike,1.5],[strike+.15,.7],[length,1]]},jaw:R([[0,0,0,0],[full,6,0,0],[strike,-4,0,0],[strike+.15,18,0,0],[length,0,0,0]])})}}

// royal guard: plants the bow, gathers, then throws the right hand up
function guard(){const length=2.8;
 const poses=[ // t, torso x, torso y, neck x, body y, left hand, right hand, right elbow
  [.55,-6,-8,-6,-1,[12,15.6,-6],[-9,22,-6],[-12,25,0]],
  [1.1,-16,-14,-16,-2.5,[12,15.6,-6],[2,28,-8],[-10,24,-3]],
  [1.7,-22,-18,-20,-3.5,[12,15.6,-6],[4,27,-7],[-9,23,-3]],
  [2.0,9,8,14,0,[12,15.6,-6],[-12,47,-6],[-12,37,-1]],
  [2.4,7,6,10,0,[12,15.6,-6],[-12,46,-5],[-12,36,-1]]];
 const keys={},push=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v]);
 const arms=['arm_left','forearm_left','arm_right','forearm_right','bow','body','torso','neck','leg_left','shin_left','leg_right','shin_right'];
 const rest=t=>{for(const b of arms)if(b!='body')push(b,'r',t,[0,0,0]);push('body','p',t,[0,0,0])};
 rest(0);let pl,pr;
 for(const[t,tx,ty,nx,by,lh,rh,re]of poses){const k=-by/3.5,base={body:{p:[0,by,0]},torso:{r:[tx,ty,0]},neck:{r:[nx,-ty*.8,0]},leg_left:{r:[k*18,0,0]},leg_right:{r:[k*18,0,0]},shin_left:{r:[-k*36,0,0]},shin_right:{r:[-k*36,0,0]}};
  const L=solveLeft(base,{hand:lh,...pitched(0),elbow:[13,24,-1]},pl);pl=L;const Rr=solveRight(base,rh,re,t==2?null:pr);pr=Rr;console.log('guard',t,L.err.toFixed(1),Rr.err.toFixed(1));
  for(const[b,v]of Object.entries(base))for(const[c,val]of Object.entries(v))push(b,c,t,val);
  push('arm_left','r',t,L.a.slice(0,3));push('forearm_left','r',t,[L.a[3],L.a[4],0]);push('bow','r',t,L.b);push('arm_right','r',t,Rr.a.slice(0,3));push('forearm_right','r',t,[Rr.a[3],Rr.a[4],0]);}
 rest(length);
 return{length,loop:'once',keys:merge(keys,capeKeys([[0,0],[.55,3],[1.7,-3,-3],[1.85,4,2],[2,46,24],[2.2,36,18],[2.4,40,20],[2.8,0]]),noArrow(length),
  {soul:{s:[[0,1],[1.1,.8],[1.7,.6],[2,1.6],[2.4,1.3],[2.8,1]]},jaw:R([[0,0,0,0],[1.7,-4,0,0],[2,30,0,0],[2.4,24,0,0],[2.8,0,0,0]]),head:R([[0,0,0,0],[1.7,-8,0,0],[2,8,0,0],[2.4,6,0,0],[2.8,0,0,0]])})}}

// death: the frame gives way, falls forward into a heap, bow clattering flat beside it
function death(){
 const fin={body:{p:[0,-16.5,3]},torso:{r:[-80,0,6]},neck:{r:[20,0,0]},leg_left:{r:[-91,0,14]},leg_right:{r:[-91,0,-10]},shin_left:{r:[0,0,0]},shin_right:{r:[0,0,0]}};
 const L=solveLeft(fin,{hand:[13,2.8,-9],up:[.25,0,-.97],back:[.97,0,.25],elbow:[13,2,-13]});const Rr=solveRight(fin,[-12,2.8,-22],[-12,2,-13]);console.log('death',L.err.toFixed(1),Rr.err.toFixed(1));
 const half={arm_left:L.a.slice(0,3).map(v=>v*.45),forearm_left:[L.a[3]*.5,L.a[4]*.5,0],arm_right:Rr.a.slice(0,3).map(v=>v*.45),forearm_right:[Rr.a[3]*.5,Rr.a[4]*.5,0],bow:L.b.map(v=>v*.5)};
 const full={arm_left:L.a.slice(0,3),forearm_left:[L.a[3],L.a[4],0],arm_right:Rr.a.slice(0,3),forearm_right:[Rr.a[3],Rr.a[4],0],bow:L.b};
 const keys={};for(const[b,v]of Object.entries(full))keys[b]={r:[[0,[0,0,0]],[.25,[0,0,0]],[.6,half[b]],[.85,v],[1,v]]};
 return{length:1,loop:'hold',keys:merge(keys,{
  body:P([[0,0,0,0],[.25,0,.5,1],[.55,0,-10,0],[.85,0,-17.5,3],[1,0,-17.5,3]]),
  torso:R([[0,0,0,0],[.25,18,0,0],[.55,-8,0,6],[.85,-82,0,6],[1,-80,0,6]]),
  neck:R([[0,0,0,0],[.25,14,0,0],[.55,-16,0,0],[.85,24,0,0],[1,20,0,0]]),
  head:R([[0,0,0,0],[.25,16,0,8],[.55,-20,0,-6],[.85,14,0,26],[1,12,0,30]]),
  jaw:R([[0,0,0,0],[.25,30,0,0],[.85,6,0,0],[1,20,0,0]]),
  leg_left:R([[0,0,0,0],[.25,0,0,0],[.55,60,0,8],[.85,-91,0,14],[1,-91,0,14]]),leg_right:R([[0,0,0,0],[.25,0,0,0],[.55,54,0,-6],[.85,-91,0,-10],[1,-91,0,-10]]),
  shin_left:R([[0,0,0,0],[.25,0,0,0],[.55,-62,0,0],[.85,0,0,0],[1,0,0,0]]),shin_right:R([[0,0,0,0],[.55,-55,0,0],[.85,0,0,0],[1,0,0,0]]),
  tabard:R([[0,0,0,0],[.55,48,0,0],[.85,-85,0,0],[1,-85,0,0]]),
  soul:{s:[[0,1],[.2,1.5],[.45,.7],[.6,1],[1,0]]}},
  Object.fromEntries(['leg_left','leg_right'].map(n=>[n,{p:[[0,[0,0,0]],[.25,[0,0,0]],[.55,[0,-6,0]],[.85,[0,-16.5,3]],[1,[0,-16.5,3]]]}])),
  capeKeys([[0,0],[.25,-4],[.55,30,12],[.85,6,10],[1,2,10]]),noArrow(1))}}

// soul lance: a low sniper's stance, drawn full by the lock and held dead still until the shot, then a hard recoil
function lance(){const strike=1.5,length=2.4;
 const a=shot({length,strike,raise:.4,full:1,elev:0,anchor:[.5,31,-3],reach:13,yaw:62,lean:-5,neck:-3,hips:20,drop:2.6});
 Object.assign(a.keys,capeKeys([[0,0],[.4,9,3],[1,3,1],[strike,4,1],[strike+.12,40,14],[strike+.45,18,7],[length,0]]));
 a.keys.soul={s:[[0,1],[.4,1.1],[1,1.7],[1.1,1.3],[strike,2.1],[strike+.2,.6],[length,1]]};
 a.keys.jaw=R([[0,0,0,0],[1,4,0,0],[strike,-4,0,0],[strike+.1,30,0,0],[strike+.4,18,0,0],[length,0,0,0]]);
 return a}

// poses given as where the two hands should be; the legs bend to match how far the body drops
function staged(length,poses,extra){
 const keys={},push=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v]);
 const arms=['arm_left','forearm_left','arm_right','forearm_right','bow','torso','neck','leg_left','shin_left','leg_right','shin_right'];
 const rest=t=>{for(const b of arms)push(b,'r',t,[0,0,0]);push('body','p',t,[0,0,0])};
 rest(0);let pl,pr;
 for(const{t,torso:[tx,ty],neck,drop=0,bend=0,bow,hand,elbow,out}of poses){
  const base={body:{p:[0,-drop,0]},torso:{r:[tx,ty,0]},neck:{r:[neck,-ty*.8,0]},leg_left:{r:[bend,0,0]},leg_right:{r:[bend,0,0]},shin_left:{r:[-bend*2,0,0]},shin_right:{r:[-bend*2,0,0]}};
  const L=solveLeft(base,{hand:bow,...pitched(0),elbow:out??[13,24,-1]},pl);pl=L;const Rr=solveRight(base,hand,elbow,pr);pr=Rr;console.log('staged',t,L.err.toFixed(1),Rr.miss.toFixed(1));
  for(const[b,v]of Object.entries(base))for(const[c,val]of Object.entries(v))push(b,c,t,val);
  push('arm_left','r',t,L.a.slice(0,3));push('forearm_left','r',t,[L.a[3],L.a[4],0]);push('bow','r',t,L.b);push('arm_right','r',t,Rr.a.slice(0,3));push('forearm_right','r',t,[Rr.a[3],Rr.a[4],0]);}
 rest(length);
 return{length,loop:'once',keys:merge(keys,noArrow(length),extra)}}

// bone prison: kneels and sinks its claw into the grave soil, then wrenches the ribs up out of it
function prison(){const low=(t,dx,dz)=>({t,torso:[-42,-12],neck:28,drop:7.5,bend:44,bow:[15,13,-4],hand:[-8+dx,6,-13+dz],elbow:[-12,18,-6],out:[14,20,0]});
 return staged(2.3,[
  {t:.3,torso:[8,-10],neck:-4,drop:.5,bend:6,bow:[13,17,-5],hand:[-9,40,-6],elbow:[-12,32,0]},
  low(.75,0,0),low(.95,.8,.6),low(1.1,-.8,-.6),low(1.25,.8,-.6),low(1.38,-.6,.5),
  {t:1.5,torso:[10,10],neck:8,drop:0,bend:2,bow:[15,20,-4],hand:[-9,48,-9],elbow:[-12,37,-3]},
  {t:1.65,torso:[12,12],neck:10,drop:0,bend:2,bow:[15,21,-4],hand:[-7,45,-10],elbow:[-12,35,-3]},
  {t:1.9,torso:[9,8],neck:7,drop:0,bend:2,bow:[15,20,-4],hand:[-7,44,-10],elbow:[-12,34,-3]}],
 merge(capeKeys([[0,0],[.3,6,3],[.75,30,16],[1.38,26,14],[1.5,-4,6],[1.65,34,18],[1.9,14,8],[2.3,0]]),
  {soul:{s:[[0,1],[.75,1.2],[1.38,1.8],[1.5,2],[1.8,1],[2.3,1]]},jaw:R([[0,0,0,0],[.75,4,0,0],[1.38,12,0,0],[1.5,30,0,0],[1.9,14,0,0],[2.3,0,0,0]])}))}

// enrage: folds over its hollow chest, then throws everything open and screams under the crown
function scream(){const open=(t,w)=>({t,torso:[20+w,w*.5],neck:14,drop:.6,bend:8,bow:[20,35+w*.3,-1],hand:[-20,36+w*.3,-2],elbow:[-15,32,2],out:[15,31,2]});
 return staged(1.8,[
  {t:.4,torso:[-20,6],neck:-12,drop:2.5,bend:18,bow:[11,21,-9],hand:[-2,27,-9],elbow:[-11,24,-3]},
  {t:.85,torso:[-32,-6],neck:-16,drop:4,bend:26,bow:[10,20,-9],hand:[-1,25,-9],elbow:[-11,22,-3]},
  open(1,0),open(1.12,3),open(1.2,-2),open(1.28,3),open(1.36,-2),open(1.44,1)],
 merge(capeKeys([[0,0],[.4,4],[.85,-4],[1,44,28],[1.2,36,22],[1.35,46,28],[1.5,34,20],[1.8,0]]),
  {soul:{s:[[0,1],[.4,.8],[.85,.5],[1,2.4],[1.2,1.8],[1.35,2.2],[1.8,1]]},jaw:R([[0,0,0,0],[.85,0,0,0],[1,40,0,0],[1.12,34,0,0],[1.2,42,0,0],[1.28,34,0,0],[1.36,42,0,0],[1.5,30,0,0],[1.8,0,0,0]]),
   head:R([[0,0,0,0],[.85,-14,0,0],[1,16,0,0],[1.12,14,7,3],[1.2,16,-7,-3],[1.28,14,6,3],[1.36,16,-6,-3],[1.5,12,0,0],[1.8,0,0,0]])}))}

// ---- unstrung: he falls apart, only the crowned skull is left, then the bones knit again
const fallen=death();
// Every bone of the heap at once: u is how far fallen, from 0 (standing) to 1 (the heap).
const at=u=>{m.anims={d:fallen};return m.sample('d',u)};
function knit(length,steps){ // steps: [time, how far fallen]
 const U=t=>{let i=steps.findIndex(k=>k[0]>t);if(i<0)return steps.at(-1)[1];if(!i)return steps[0][1];const[a,z]=[steps[i-1],steps[i]];return a[1]+(z[1]-a[1])*(t-a[0])/(z[0]-a[0])};
 const keys={},n=Math.round(length/.05);
 for(let i=0;i<=n;i++){const t=+(i*length/n).toFixed(4);for(const[b,ch]of Object.entries(at(U(t))))for(const[c,v]of Object.entries(ch))((keys[b]??={})[c]??=[]).push([t,v])}
 return{length,loop:'once',keys}}
function collapse(){const a=knit(1,[[0,0],[.15,0],[1,1]]);a.loop='hold';return a}
function rebuild(length,steps){const a=knit(length,steps),end=length;
 a.keys.head={r:[[0,[12,0,30]],[end*.8,[-10,0,-8]],[end,[0,0,0]]]};
 a.keys.soul={s:[[0,0],[end*.6,.4],[end*.92,2],[end,1]]};
 a.keys.jaw=R([[0,20,0,0],[end*.75,4,0,0],[end*.9,34,0,0],[end,0,0,0]]);return a}
// The game shrinks him to unstrung_height (0.3), so the skull is drawn far larger. Everything but
// the head hangs under "body", so that shrinks to nearly nothing and the head is scaled back up.
function skull(length,frames){ // frames: [time, height, tilt, nod, jaw]
 const tiny=.001,big=3.3,still=v=>[[0,v],[length,v]];
 const keys={body:{s:still(tiny),p:frames.map(([t,y])=>[t,[0,y-14,0]])},head:{s:still(big/tiny),r:frames.map(([t,,z,x])=>[t,[x,0,z]])},jaw:R(frames.map(([t,,,,j])=>[t,j,0,0])),
  antler_left:{s:still(.36)},antler_right:{s:still(.36)},leg_left:{s:still(0)},leg_right:{s:still(0)},soul:{s:still(0)},arrow:{s:still(0)}};
 return{length,loop:'loop',keys}}
const walkArm={arm_left:{r:wave(1,a=>[-a*8,0,0])},forearm_left:{r:wave(1,a=>[-a*3,0,0])},bow:{r:wave(1,a=>[a*11,0,0])},arm_right:{r:wave(1,a=>[a*22,0,0])},forearm_right:{r:wave(1,a=>[8+a*8,0,0]).map(([t,v])=>[t,v])}};
walkArm.forearm_right={r:wave(1,a=>[a*10,0,0])};
const legs={};for(const[n,s]of[['left',1],['right',-1]]){legs['leg_'+n]={r:wave(1,a=>[a*28*s,0,0])};legs['shin_'+n]={r:wave(1,(a,c)=>[-4-Math.max(0,c*s)*34+4*(1-Math.max(0,c*s))*0,0,0])}}
const swayCape=(T,amp,back,ph)=>{const o={};CAPES.forEach((n,i)=>{const w=(k,off)=>wave(T,(a,c)=>{const v=a*Math.cos(off)+c*Math.sin(off);return[-back*k-v*amp*k,0,v*amp*.35]});
 o['cape_'+n]={r:w(1,i*1.7+ph)};o['cape_'+n+'_low']={r:w(.9,i*1.7+ph-1.2)}});return o};
const unstrung={collapse:collapse(),
 rebuild:rebuild(1.5,[[0,1],[.45,1],[1.3,0],[1.5,0]]),
 rebuild_cracked:rebuild(4,[[0,1],[.6,1],[1.3,.4],[1.55,.92],[2.3,.3],[2.6,.85],[3.6,0],[4,0]]),
 unstrung:skull(.4,[[0,0,-9,-6,0],[.1,9,0,-12,28],[.2,13,9,-4,6],[.3,8,0,4,30],[.4,0,-9,-6,0]]),
 // panting between bursts, with chattering teeth: the moment to strike
 unstrung_rest:skull(.8,[[0,0,0,0,2],[.1,0,3,2,26],[.2,0,0,0,2],[.3,0,-3,2,24],[.4,1,0,-4,2],[.5,0,7,-8,26],[.6,0,9,-8,4],[.7,0,4,-4,22],[.8,0,0,0,2]])};
m.anims={...unstrung,
 idle:{length:3,loop:'loop',keys:merge(swayCape(3,2.6,1,0),noArrow(3),{torso:{r:wave(3,a=>[a*1.6,0,0])},neck:{r:wave(3,a=>[-a*1.6,0,0])},head:{r:wave(3,(a,c)=>[0,0,a*2.5])},jaw:{r:wave(3,a=>[3+a*3,0,0])},
  arm_left:{r:wave(3,a=>[0,0,a*1.5])},bow:{r:wave(3,a=>[0,0,-a*1.5])},arm_right:{r:wave(3,(a,c)=>[c*2,0,-a*2])},forearm_right:{r:wave(3,a=>[a*5,0,0])},soul:{s:wave(3,a=>1+a*.18)},tabard:{r:wave(3,a=>[a*2,0,0])}})},
 walk:{length:1,loop:'loop',keys:merge(legs,walkArm,swayCape(1,5,14,0),noArrow(1),{body:{p:wave(1,(a,c)=>[0,Math.abs(c)*.9-.8,0]),r:wave(1,a=>[0,a*4,0])},torso:{r:wave(1,(a,c)=>[-4,-a*6,0])},neck:{r:wave(1,a=>[3,a*2,0])},tabard:{r:wave(1,a=>[14+Math.abs(a)*16,0,0])},soul:{s:wave(1,a=>1+a*.12)}})},
 hurt:{length:.4,loop:'once',keys:merge(capeKeys([[0,0],[.1,-4,4],[.25,10,3],[.4,0]]),noArrow(.4),{torso:R([[0,0,0,0],[.1,13,0,7],[.4,0,0,0]]),neck:R([[0,0,0,0],[.1,6,0,0],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,10,-14,8],[.4,0,0,0]]),jaw:R([[0,0,0,0],[.1,22,0,0],[.4,0,0,0]]),
  arm_right:R([[0,0,0,0],[.1,-14,0,-18],[.4,0,0,0]]),arm_left:R([[0,0,0,0],[.1,-8,0,9],[.4,0,0,0]]),soul:{s:[[0,1],[.1,1.8],[.4,1]]}})},
 death:fallen,
 aimed_arrow:shot({length:1.8,strike:1,raise:.35,full:.88,elev:0,anchor:[.5,33.5,-3],reach:13,yaw:58,lean:1,neck:0,hips:9}),
 royal_guard:guard(),
 arrow_rain:shot({length:2.3,strike:1.5,raise:.55,full:1.3,elev:62,anchor:[5,31,-4],reach:13.5,yaw:36,lean:10,neck:8,hips:14}),
 soul_lance:lance(),
 bone_prison:prison(),
 enrage:scream()};
finish(m,{box:[11.5,38],strikes:{aimed_arrow:1,royal_guard:2,arrow_rain:1.5,soul_lance:1.5,bone_prison:1.5,enrage:1,collapse:1,rebuild:1.5,rebuild_cracked:4},scale:7.4,cy:24,frameScale:3.3});
// the arrow only exists during the shots (every animation scales it to 0 otherwise), so hide it in the rest preview too
m.pose={arrow:{s:0}};m.sheet('out/bone_sovereign.sheet.png',[[180,8],[215,12],[270,8],[0,10],[150,-8,{dark:1,bg:[14,15,20]}],[190,4,{scale:7.4*1.7,cy:24*1.45}]].map(([y,p,o])=>[y,p,{scale:7.4,cy:24,...o}]),480,480,3);m.pose=null;
