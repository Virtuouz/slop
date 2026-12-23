import{Model,finish,sh,mix,wave,R,P,Sc,shake,stone}from'./kit.mjs';
const GLOW=[232,255,226],PALE=[176,214,170];
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
// pale sagging hide with grey veins
const hide=(base=[128,126,122])=>(f,w,h,r)=>{const g=noise(w,h,r),vein=new Set();for(let k=0;k<Math.round(w*h/50);k++){let x=r()*w|0,y=r()*h|0;for(let s=0;s<6;s++){vein.add(x+','+y);if(r()<.5)x+=r()<.5?-1:1;else y++}}
 return(x,y)=>{let k=.8+g[y*w+x]*.3;if(y==0&&h>2)k*=1.14;if(y==h-1&&h>1)k*=.74;if(f=='down')k*=.66;return[...sh(vein.has(x+','+y)?[92,86,92]:base,k),0]}};
// hide with clutches of eggs glowing under the skin. rows: fraction of the face height from which they appear
const eggs=(from=.5,n=1)=>(f,w,h,r)=>{const b=hide()(f,w,h,r),E=new Map();const set=(x,y,v)=>{if(x>=0&&y>=0&&x<w&&y<h)E.set(x+','+y,v)};
 const count=Math.max(2,Math.round(w*h*(1-from)/17*n));for(let k=0;k<count;k++){const x=r()*(w-1)|0,y=Math.min(h-2,(from*h+r()*(h*(1-from)-1))|0);
  for(const[a,c]of[[-1,0],[-1,1],[2,0],[2,1],[0,-1],[1,-1],[0,2],[1,2]])if(!E.has((x+a)+','+(y+c)))set(x+a,y+c,[104,128,104,.2]);
  set(x,y,[...GLOW,1]);set(x+1,y,[...PALE,.9]);set(x,y+1,[...PALE,.9]);set(x+1,y+1,[140,176,136,.7])}
 return(x,y)=>E.get(x+','+y)||b(x,y)};
const flesh=stone([48,46,50],[76,70,72]);
const chitin=stone([66,64,66],[108,104,102],{streak:.18});
const joint=stone([44,42,46],[70,66,68]);
const tip=stone([40,36,38],[64,58,58]);
const silk=(f,w,h,r)=>{const g=noise(w,h,r),o=r()*3|0;return(x,y)=>{let k=.84+g[y*w+x]*.24;if((x+y*2+o)%5==0)k*=1.18;if((y*2-x+o+30)%6==0)k*=.72;if(f=='down')k*=.68;return[...sh([166,166,162],k),0]}};
const bone=stone([120,108,88],[170,158,132]);
const skull=(f,w,h,r)=>{const b=bone(f,w,h,r);return f!='north'?b:(x,y)=>(y==1&&(x==0||x==1||x==3))||(y==2&&(x==0||x==3))?[22,18,18,0]:y==3&&x%2?[50,42,36,0]:b(x,y)};
const porcelain=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{let k=.9+g[y*w+x]*.14;if(y==h-1)k*=.8;if(f!='north')k*=.78;return[...sh([180,174,160],k),0]}};
// the mask: K hole, g eye burning far inside, d crack, s shadow
const K=[16,12,16,0],COL={K,g:[...GLOW,1],d:[72,62,60,0],s:[128,118,108,0]};
const FACE=['....d.....',
            '.gK.d..Kg.',
            '....dd....',
            'sKKs..sKKs',
            'KKgK..KgKK',
            'sKKs..sKKs',
            '.gs.ss..K.',
            'K...ss...d',
            '..dd...dgK',
            '..KdKKdK..'];
const mask=(ox,oy)=>(f,w,h,r,c)=>{const b=porcelain(f,w,h,r,c);return f!='north'?b:(x,y)=>COL[FACE[y+oy]?.[x+ox]]||b(x,y)};
const under=(f,w,h,r)=>{const b=flesh(f,w,h,r);return f!='north'?b:(x,y)=>(x>=w-4&&x<=w-3&&y>=h-4&&y<=h-3)?[...GLOW,1]:(x==w-2&&y==h-1)?[...PALE,1]:b(x,y)};
const fang=stone([86,62,52],[132,108,86]);
const blade=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const side=f=='north'||f=='south';let c=[104,100,98];if(side&&y==h-1)c=[186,184,174];else if(side&&y==0)c=[58,52,54];if(f=='down')c=[180,178,168];if(g[y*w+x]>.9)c=[96,70,58];return[...sh(c,.88+g[y*w+x]*.2),0]}};

const m=new Model('silk_tyrant',128,128,31);
m.bone('root',null,[0,0,0]).bone('body','root',[0,9,0]);
m.cube('body',[-5,7,-6],[10,6,11],chitin,{name:'thorax'}).cube('body',[-4,13,-4],[8,2,7],hide([108,106,104]),{name:'thorax_hump'}).cube('body',[-3,6,-4],[6,1,8],flesh,{name:'sternum'});
m.cube('body',[-1,14,-2],[2,2,2],bone,{name:'spur',rot:[-20,0,14]}).cube('body',[-1,13,2],[2,3,2],bone,{name:'spur',rot:[30,0,-10]});

m.bone('abdomen','body',[0,11,4],[-9,0,0]);
m.cube('abdomen',[-3,9,3],[6,5,4],joint,{name:'waist'});
m.cube('abdomen',[-7,6,6],[14,12,13],eggs(.55,.85),{name:'abdomen'});
m.cube('abdomen',[-5,18,8],[10,2,9],hide(),{name:'abdomen_top'}).cube('abdomen',[-5,8,19],[10,8,2],eggs(.2,.6),{name:'abdomen_back'});
m.cube('abdomen',[-8,7,9],[1,7,8],eggs(.3,.9),{name:'bulge_left'}).cube('abdomen',[7,8,8],[1,6,7],eggs(.3,.9),{name:'bulge_right'});
m.cube('abdomen',[-4,4.6,9],[8,2,8],eggs(0,1),{name:'egg_sac'});
m.cube('abdomen',[-1,11,20.6],[2,3,2],joint,{name:'spinneret'});
// silk strands holding the cocoons on
m.cube('abdomen',[-7.3,18.1,12],[14,1,1],silk,{name:'strand',rot:[0,24,3]});

// whole cocoons
m.bone('cocoon_a','abdomen',[-4,18,14]).cube('cocoon_a',[-7,18,11],[5,5,8],silk,{name:'cocoon',rot:[-18,22,16]}).cube('cocoon_a',[-6,19,18],[3,3,3],silk,{name:'cocoon_tail',rot:[-28,22,16]});
m.bone('cocoon_b','abdomen',[7,15,17]).cube('cocoon_b',[6,9,14],[4,8,4],silk,{name:'cocoon',rot:[10,-14,14]}).cube('cocoon_b',[7,7,15],[2,2,2],silk,{name:'cocoon_tail',rot:[10,-14,14]});
// the torn one: split shell with a skull looking out and a hand reaching
const T='cocoon_torn';m.bone(T,'abdomen',[3,20,11]);
m.cube(T,[0,19,8],[7,2,8],silk,{name:'shell_floor'}).cube(T,[0,21,14],[7,4,3],silk,{name:'shell_end',rot:[-14,0,0]}).cube(T,[-1,20.5,9],[2,4,6],silk,{name:'flap',rot:[0,0,24],pivot:[0,21,12]}).cube(T,[6.5,20.5,10],[2,3,5],silk,{name:'flap',rot:[0,0,-38],pivot:[7,21,12]});
m.cube(T,[1.5,21,9],[4,4,4],skull,{name:'trapped_skull',rot:[-8,-18,12]});
m.cube(T,[6,22,7],[1,6,1],bone,{name:'arm',rot:[-24,0,-30],pivot:[6.5,22,7.5]});
m.bone('hand',T,[9,26.6,5.4]).cube('hand',[8,26,4],[3,2,2],bone,{name:'palm',rot:[0,0,-20]});
for(const[x,l,z]of[[7.8,3,-22],[9,4,0],[10.2,3,24]])m.cube('hand',[x,27.5,4.5],[1,l,1],bone,{name:'finger',rot:[-18,0,-z],pivot:[x+.5,27.5,5]});

m.bone('look','body',[0,11,-6]).bone('head','look',[0,11,-6]);
m.cube('head',[-3,9,-9],[6,5,4],flesh,{name:'neck'});
m.cube('head',[-4.5,8.5,-12],[9,9,5],under,{name:'skull_under'});
m.cube('head',[-5,13,-13.5],[10,5,2],mask(0,0),{name:'mask_upper'});
m.cube('head',[-1,8,-13.5],[6,5,2],mask(0,5),{name:'mask_lower'});
m.cube('head',[-4.6,8.2,-13.3],[2,2,1],mask(7,8),{name:'mask_shard',rot:[0,0,-22]});
m.cube('head',[2,17.6,-13],[3,3,2],porcelain,{name:'mask_crest',rot:[0,0,-18]}).cube('head',[-5.2,17.6,-13],[2,2,2],porcelain,{name:'mask_crest',rot:[0,0,26]});
for(const s of[-1,1]){const n=s>0?'left':'right',X=(a,w)=>s>0?a:-a-w;
 m.bone('jaw_'+n,'head',[s*3,10,-11]);
 m.cube('jaw_'+n,[X(3.2,3),5,-13],[3,6,3],joint,{name:'mandible',rot:[10,0,s*16],pivot:[s*3,10,-11.5]});
 m.cube('jaw_'+n,[X(3.4,2),3.4,-13.6],[2,3,2],fang,{name:'fang',rot:[14,0,s*-24],pivot:[s*3.5,6,-12.5]});
 m.cube('jaw_'+n,[X(2.2,1),6,-13.2],[1,2,1],bone,{name:'jaw_tooth'});}

// ---- limbs: every segment is a bar aimed from one joint to the next
const D=180/Math.PI;
const seg=(bone,a,b,h,d,mat,s,o={})=>{const v=b.map((t,i)=>t-a[i]),len=Math.round(Math.hypot(...v)),u=v.map(t=>t/Math.hypot(...v));
 const yaw=Math.asin(-s*u[2])*D,roll=Math.atan2(s*u[1],s*u[0])*D,ex=o.extra??1;
 m.cube(bone,[s>0?a[0]-ex:a[0]-len,a[1]-h/2,a[2]-d/2],[len+ex,h,d],mat,{name:o.name||bone,rot:[0,yaw,roll],pivot:a});
 return a.map((t,i)=>+(t+u[i]*len).toFixed(2))};
const LEGS=[];
for(const s of[1,-1])[[-2,[13,15,-6],[17.5,7,-9],[20,.6,-10]],[1,[14,16,2],[19,8,3],[21,.6,4]],[4,[12,15,8],[16,8,13],[18,.6,16]]].forEach(([z,k,a,f],i)=>{
 const n=`leg_${i+1}_${s>0?'left':'right'}`,x=v=>[v[0]*s,v[1],v[2]],hip=[s*4,9.5,z];LEGS.push({n,s,i});
 m.bone(n,'body',hip);const knee=seg(n,hip,x(k),3,3,chitin,s);
 m.bone(n+'_lower',n,knee);m.cube(n+'_lower',knee.map(v=>v-2),[4,4,4],joint,{name:'knee',inflate:-.3});const ank=seg(n+'_lower',knee,x(a),2,2,chitin,s,{name:'shin'});
 m.bone(n+'_foot',n+'_lower',ank);seg(n+'_foot',ank,x(f),1,1,tip,s,{name:'tarsus',extra:1});});
for(const s of[1,-1]){const n='blade_'+(s>0?'left':'right'),sh0=[s*4,11,-5],el=[s*(s>0?11:10),s>0?21:20,-9];
 m.bone(n,'body',sh0);const elbow=seg(n,sh0,el,3,3,chitin,s);
 m.bone(n+'_lower',n,elbow);m.cube(n+'_lower',elbow.map(v=>v-2),[4,4,4],joint,{name:'elbow',inflate:-.2});
 const mid=seg(n+'_lower',elbow,[s*11,13,-18],5,2,blade,s,{name:'blade'});
 seg(n+'_lower',mid,[s*8.5,4,-21],3,1,blade,s,{name:'blade_point'});
 m.cube(n+'_lower',[elbow[0]-.5,elbow[1]+1,elbow[2]-1],[1,4,2],bone,{name:'elbow_hook',rot:[26,0,s*-14],pivot:elbow});}
m.pack();

// ---- animation helpers: solve each hip so the feet stay planted
const low=b=>Math.min(...m.quads().filter(q=>q.b==b+'_foot').flatMap(q=>q.p.map(p=>p[1])));
const footY=Object.fromEntries(LEGS.map(l=>[l.n,low(l.n)]));
/** pose: bone -> {r,p}. Returns the hip roll (z) that puts each foot back at its rest height (+lift). */
const plant=(pose,extra={})=>Object.fromEntries(LEGS.map(({n,s})=>{const e=extra[n]||{},yaw=e.y||0,knee=e.k||0;let lo=-75,hi=75;
 for(let i=0;i<22;i++){const a=(lo+hi)/2;m.pose={...pose,[n]:{r:[0,yaw,a*s]},[n+'_lower']:{r:[0,0,knee*s]}};if(low(n)>footY[n]+(e.lift||0))hi=a;else lo=a}
 m.pose=null;return[n,[0,yaw,+(lo*s).toFixed(2)]]}));
/** frames: [time, {p, r, legs:{name:{y,k,lift}}, ab}] -> keys for body and all legs with planted feet. */
const stance=(frames,legFn=()=>({}))=>{const K={body:{p:[],r:[]}};for(const{n}of LEGS){K[n]={r:[]};K[n+'_lower']={r:[]}}
 for(const[t,p=[0,0,0],r=[0,0,0]]of frames){const ex=legFn(t),h=plant({body:{p,r}},ex);K.body.p.push([t,p]);K.body.r.push([t,r]);for(const{n,s}of LEGS){K[n].r.push([t,h[n]]);K[n+'_lower'].r.push([t,[0,0,(ex[n]?.k||0)*s]])}}return K};
const both=(a,ks,mirror=true)=>Object.fromEntries(['left','right'].map(side=>[a.replace('*',side),R(ks.map(([t,x,y=0,z=0])=>[t,x,side=='left'||!mirror?y:-y,side=='left'||!mirror?z:-z]))]));
const blades=(u,l)=>({...both('blade_*',u),...both('blade_*_lower',l)});
const jaws=ks=>both('jaw_*',ks.map(([t,x,z])=>[t,x,0,z]));
const every=(len,n)=>[...Array(n+1)].map((_,i)=>+(len*i/n).toFixed(4));
const TAU=Math.PI*2;
// two alternating tripods: a leg is off the ground while it swings forward
const gait=t=>Object.fromEntries(LEGS.map(({n,s,i})=>{const grp=((i%2==0)==(s>0))?1:-1,a=t*TAU;return[n,{y:s*grp*Math.sin(a)*17,lift:Math.max(0,grp*Math.cos(a))*3.2,k:Math.max(0,grp*Math.cos(a))*14}]}));
const sweep=(y,k=0,lift=0)=>Object.fromEntries(LEGS.map(({n,s,i})=>[n,{y:s*y[i],k:Array.isArray(k)?k[i]:k,lift:Array.isArray(lift)?lift[i]:lift}]));
const lerpFn=ks=>t=>{let i=ks.findIndex(k=>k[0]>t);const[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]],f=a===z?0:(t-a[0])/(z[0]-a[0]);
 return Object.fromEntries(LEGS.map(({n})=>[n,Object.fromEntries(['y','k','lift'].map(c=>[c,(a[1][n]?.[c]||0)*(1-f)+(z[1][n]?.[c]||0)*f]))]))};
const NONE={};

// bend each forearm so the blade tip stops at a given height instead of going through the floor
const reach=(K,marks)=>{for(const side of['left','right'])for(const[t,y]of marks){const f='blade_'+side+'_lower',ks=K[f].r,k=ks.find(k=>Math.abs(k[0]-t)<1e-6);if(!k)throw Error('no key '+t);
 const at=v=>Object.fromEntries(Object.entries(K).map(([b,ch])=>{m.anims={a:{keys:{[b]:ch}}};return[b,m.sample('a',t)[b]]}));
 let lo=-70,hi=110;const pose=at();for(let i=0;i<22;i++){const a=(lo+hi)/2;m.pose={...pose,[f]:{r:[a,k[1][1],k[1][2]]}};if(Math.min(...m.quads().filter(q=>q.b==f).flatMap(q=>q.p.map(p=>p[1])))>y)hi=a;else lo=a}
 m.pose=null;k[1]=[+hi.toFixed(2),k[1][1],k[1][2]]}};
const A={
idle:{length:3,loop:'loop',keys:{...stance(every(3,8).map(t=>[t,[0,-.6*(1-Math.cos(t/3*TAU))/2*1.4,0]])),
 abdomen:{s:wave(3,a=>1+Math.max(0,a)*.04),r:wave(3,a=>[-a*2,0,0])},head:{r:wave(3,(a,c)=>[a*2,c*4-4*(1-Math.abs(a))*0,a*5])},
 cocoon_a:{r:wave(3,(a,c)=>[a*4,0,a*3])},cocoon_b:{r:wave(3,a=>[-a*5,0,a*6])},cocoon_torn:{r:wave(3,a=>[0,0,a*2])},hand:{r:R([[0,0,0,0],[1.2,0,0,0],[1.35,24,0,8],[1.5,-6,0,0],[1.65,18,0,4],[1.9,0,0,0],[3,0,0,0]]).r},
 ...blades(wave(3,a=>[a*5,0,0]).map(([t,v])=>[t,...v]),wave(3,a=>[a*7,0,0]).map(([t,v])=>[t,...v])),
 ...jaws([[0,0,0],[.5,0,0],[.65,-6,14],[.8,0,0],[.95,-6,14],[1.1,0,0],[3,0,0]])}},
walk:{length:1,loop:'loop',keys:{...stance(every(1,16).map(t=>[t,[0,Math.abs(Math.sin(t*TAU))*.7-.5,0],[0,Math.sin(t*TAU)*3,0]]),gait),
 abdomen:{r:wave(1,(a,c)=>[c*3,-a*5,0])},head:{r:wave(1,a=>[0,-a*3,0])},cocoon_a:{r:wave(1,(a,c)=>[c*7,0,a*8])},cocoon_b:{r:wave(1,(a,c)=>[-a*9,0,c*9])},cocoon_torn:{r:wave(1,(a,c)=>[c*4,0,a*4])},hand:{r:wave(1,(a,c)=>[c*14,0,a*10])},
 ...blades(wave(1,a=>[a*4,0,0]).map(([t,v])=>[t,...v]),wave(1,(a,c)=>[c*6,0,0]).map(([t,v])=>[t,...v]))}},
hurt:{length:.4,loop:'once',keys:{...stance([[0],[.1,[0,-2,2.5],[9,0,6]],[.22,[0,-1,1.5],[5,0,3]],[.4]]),head:R([[0,0,0,0],[.1,18,-14,12],[.4,0,0,0]]),abdomen:R([[0,0,0,0],[.1,-10,0,-5],[.4,0,0,0]]),
 ...blades([[0,0],[.1,20,0,10],[.4,0]],[[0,0],[.1,24],[.4,0]]),...jaws([[0,0,0],[.1,-12,26],[.4,0,0]])}},
death:{length:1,loop:'hold',keys:{...stance([[0],[.15,[0,1,1],[12,0,0]],[.3,[0,.5,1],[14,0,-6]],[.45,[0,-2,0],[4,0,6]],[.6,[0,-3.4,0],[2,0,10]],[.72,[0,-3.9,0],[3,0,9]],[.85,[0,-3.6,0],[2,0,10]],[1,[0,-3.9,0],[3,0,10]]],
  lerpFn([[0,NONE],[.3,sweep([6,0,-6])],[.6,sweep([18,-6,-20],-12)],[1,sweep([26,-10,-28],-16)]])),
 head:R([[0,0,0,0],[.15,26,0,0],[.45,6,10,8],[.6,4,14,16],[.72,12,14,14],[1,8,16,18]]),
 abdomen:R([[0,0,0,0],[.3,-8,0,0],[.6,-4,0,4],[.72,0,0,4],[1,0,0,4]]),
 cocoon_a:R([[0,0,0,0],[.45,0,0,0],[.65,20,0,28],[.8,12,0,18],[1,14,0,20]]),cocoon_b:R([[0,0,0,0],[.6,0,0,0],[.75,-26,0,22],[1,-20,0,16]]),hand:R([[0,0,0,0],[.3,30,0,0],[.6,-10,0,0],[.75,-55,0,-30],[1,-60,0,-34]]),
 ...blades([[0,0],[.15,30,0,0],[.3,36,0,8],[.6,-26,8,-14],[.72,-20,8,-12],[1,-30,10,-16]],[[0,0],[.15,45],[.3,50],[.6,6],[.72,0],[1,-2]]),
 ...jaws([[0,0,0],[.15,-16,34],[.6,36,30],[1,30,14]])}},
slash:{length:1.15,loop:'once',keys:{...stance([[0],[.18,[0,0,1.5],[10,0,0]],[.36,[0,.6,2.5],[16,0,0]],[.42,[0,.6,2],[15,0,0]],[.5,[0,-2,-4],[-9,0,0]],[.65,[0,-2,-4],[-8,0,0]],[.9,[0,-.8,-1.5],[-2,0,0]],[1.15]]),
 ...blades([[0,0],[.18,26,0,8],[.36,48,-6,16],[.42,50,-6,16],[.5,-42,8,-6],[.65,-40,10,-8],[.9,-14,4,0],[1.15,0]],[[0,0],[.18,40],[.36,78],[.42,84],[.5,4],[.65,0],[.9,8],[1.15,0]]),
 head:R([[0,0,0,0],[.36,16,0,0],[.42,18,0,0],[.5,-14,0,0],[.65,-12,0,0],[1.15,0,0,0]]),abdomen:R([[0,0,0,0],[.36,8,0,0],[.5,-14,0,0],[.65,-12,0,0],[1.15,0,0,0]]),
 cocoon_a:R([[0,0,0,0],[.36,8,0,0],[.55,-16,0,0],[.8,8,0,0],[1.15,0,0,0]]),hand:R([[0,0,0,0],[.36,20,0,0],[.55,-26,0,0],[.8,14,0,0],[1.15,0,0,0]]),
 ...jaws([[0,0,0],[.36,-10,24],[.5,50,16],[.65,46,16],[1.15,0,0]])}},
web_pounce:{length:2.5,loop:'once',keys:(()=>{
 const body=[[0],[.2,[0,-1.8,1],[-3,0,0]],[.45,[0,-3.6,2.5],[-7,0,0]],...shake(.55,1.3,9,(k,s)=>[[s*.4,-3.6-k*.6,2.5+k*.8],[-7,0,s*1.2]]),[1.38,[0,-4.2,3.6],[-9,0,0]],[1.5,[0,4,-7],[16,0,0]],[1.75,[0,7,-9],[5,0,0]],[1.95,[0,4,-8],[-7,0,0]],[2.1,[0,-4,-4],[-4,0,0]],[2.25,[0,-3.2,-3],[0,0,0]],[2.5]];
 const K=stance(body,lerpFn([[0,NONE],[.45,sweep([-6,0,6],10)],[1.38,sweep([-8,0,8],12)],[1.5,sweep([-30,-28,-18],[-20,-26,-30],[3,2,0])],[1.75,sweep([-10,-16,-24],[10,4,-20],[7,8,7])],[1.95,sweep([16,4,-8],[-8,-4,0],[3,3,4])],[2.1,sweep([12,0,-8],6)],[2.5,NONE]]));
 return{...K,
 abdomen:R([[0,0,0,0],[.45,-24,0,0],...shake(.55,1.3,9,(k,s)=>[-25-k*7,s*(4+k*4),0]),[1.38,-34,0,0],[1.5,6,0,0],[1.75,-6,0,0],[1.95,-16,0,0],[2.1,8,0,0],[2.25,4,0,0],[2.5,0,0,0]]),
 head:R([[0,0,0,0],[.45,8,0,0],[1.38,12,0,0],[1.5,4,0,0],[1.95,-6,0,0],[2.1,-10,0,0],[2.5,0,0,0]]),
 ...blades([[0,0],[.45,4,-10,20],[1.38,8,-12,24],[1.5,-18,4,0],[1.75,14,0,10],[1.95,28,0,12],[2.1,-36,8,0],[2.25,-32,8,0],[2.5,0]],[[0,0],[.45,-6],[1.38,-4],[1.5,52],[1.75,66],[1.95,70],[2.1,2],[2.25,2],[2.5,0]]),
 cocoon_a:R([[0,0,0,0],[.45,-6,0,0],...shake(.55,1.3,9,(k,s)=>[-6,0,s*(6+k*7)]),[1.5,26,0,0],[1.95,-14,0,0],[2.1,22,0,0],[2.5,0,0,0]]),
 cocoon_b:R([[0,0,0,0],...shake(.55,1.3,9,(k,s)=>[0,0,-s*(6+k*8)]),[1.5,30,0,0],[1.95,-18,0,0],[2.1,24,0,0],[2.5,0,0,0]]),
 hand:R([[0,0,0,0],...shake(.55,1.3,9,(k,s)=>[s*14,0,0]),[1.5,36,0,0],[1.95,-20,0,0],[2.1,30,0,0],[2.5,0,0,0]]),
 ...jaws([[0,0,0],[.45,14,10],[1.38,24,16],[1.5,-18,30],[1.95,-14,28],[2.1,48,20],[2.25,24,10],[2.5,0,0]])}})()},
silk_spit:{length:1.7,loop:'once',keys:{...stance([[0],[.3,[0,0,2],[10,0,0]],[.6,[0,.5,3],[17,0,0]],[.88,[0,.8,3.5],[19,0,0]],[1,[0,-1.2,-3.5],[-8,0,0]],[1.15,[0,-1.2,-2.5],[-6,0,0]],[1.35,[0,-.5,-1],[-2,0,0]],[1.7]]),
 head:R([[0,0,0,0],[.3,22,0,0],[.6,40,0,6],[.75,42,0,-6],[.88,48,0,0],[1,-16,0,0],[1.15,-10,0,0],[1.7,0,0,0]]),
 head_dummy:undefined,
 abdomen:R([[0,0,0,0],[.6,-4,0,0],[.88,2,0,0],[1,-18,0,0],[1.15,-12,0,0],[1.7,0,0,0]]),
 ...blades([[0,0],[.3,4,-10,18],[.88,8,-18,32],[1,-4,-14,26],[1.15,-4,-10,18],[1.7,0]],[[0,0],[.3,10],[.88,14],[1,4],[1.7,0]]),
 cocoon_a:R([[0,0,0,0],[.88,12,0,0],[1.05,-20,0,0],[1.3,9,0,0],[1.7,0,0,0]]),hand:R([[0,0,0,0],[.88,18,0,0],[1.05,-28,0,0],[1.3,12,0,0],[1.7,0,0,0]]),
 ...jaws([[0,0,0],[.3,-10,16],[.6,-22,32],[.75,-18,24],[.88,-30,42],[1,-34,48],[1.15,-24,36],[1.7,0,0]])}}};
delete A.silk_spit.keys.head_dummy;
reach(A.death.keys,[[.6,.3],[.72,.3],[1,.2]]);
reach(A.slash.keys,[[.5,.2],[.65,.2],[.9,3]]);
reach(A.web_pounce.keys,[[2.1,.3],[2.25,.3]]);
// ---- the later moves
// the whip: rears up with a strand drawn between the blades, snaps down and drags it across from its right to its left
const LASH=[1.5,1.7,1.9,2.1,2.3,2.5,2.7,2.9,3], turnAt=t=>Math.max(-1,Math.min(1,(t-1.5)/1.5*2-1));
A.silk_lash={length:3.6,loop:'once',keys:{...stance([[0],[.3,[0,.5,2],[9,-8,0]],[.7,[0,1.5,3],[18,-14,0]],[1.1,[0,2,3.5],[22,-18,0]],[1.38,[0,2.2,4],[24,-20,0]],...LASH.map(t=>[t,[turnAt(t)*-2,-1.6,-3],[-8,turnAt(t)*17,turnAt(t)*-4]]),[3.3,[0,-.6,-1],[-2,6,0]],[3.6]],
  lerpFn([[0,NONE],[.7,sweep([-12,0,4],10,[4,0,0])],[1.38,sweep([-16,-2,6],14,[6,0,0])],[1.5,sweep([10,4,-6],8)],[3,sweep([10,4,-6],8)],[3.6,NONE]])),
 head:R([[0,0,0,0],[.7,20,-20,0],[1.38,28,-30,8],...LASH.map(t=>[t,-10,turnAt(t)*30,turnAt(t)*-8]),[3.3,-4,10,0],[3.6,0,0,0]]),
 abdomen:R([[0,0,0,0],[.7,-22,0,0],[1.38,-32,0,0],[1.5,-6,0,0],...LASH.slice(1).map(t=>[t,-8,turnAt(t)*-12,0]),[3.6,0,0,0]]),
 ...both('blade_*',[[0,0],[.7,34,-20,4],[1.38,44,-26,0],[1.5,-4,-12,22],[2.25,-4,0,24],[3,-4,12,22],[3.3,-2,5,10],[3.6,0]],false),
 ...both('blade_*_lower',[[0,0],[.7,40],[1.38,52],[1.5,6],[3,6],[3.6,0]]),
 cocoon_a:R([[0,0,0,0],[1.38,10,0,0],[1.55,-22,0,0],[1.8,10,0,0],[2.2,-4,0,8],[2.8,4,0,-8],[3.6,0,0,0]]),
 cocoon_b:R([[0,0,0,0],[1.38,8,0,0],[1.6,-24,0,10],[1.9,8,0,-8],[2.4,0,0,10],[2.9,0,0,-10],[3.6,0,0,0]]),
 hand:R([[0,0,0,0],[1.38,24,0,0],[1.6,-34,0,0],[1.9,16,0,0],[2.4,-8,0,0],[3.6,0,0,0]]),
 ...jaws([[0,0,0],[.7,-8,14],[1.38,-16,26],[1.5,40,30],[3,30,24],[3.6,0,0]])}};
// the spray: the head goes up, the jaws spread and the sac pumps, then everything snaps forward
A.venom_volley={length:1.8,loop:'once',keys:{...stance([[0],[.25,[0,0,1.5],[7,0,0]],[.55,[0,.8,2.5],[13,0,0]],...shake(.65,.9,6,(k,s)=>[[s*.6,1,3+k],[15+k*3,0,s*2]]),[1,[0,-2,-4],[-13,0,0]],[1.12,[0,-1.4,-1],[-6,0,0]],[1.24,[0,-2,-3],[-10,0,0]],[1.45,[0,-.8,-1],[-4,0,0]],[1.8]],
  lerpFn([[0,NONE],[.55,sweep([-6,0,4],6)],[1,sweep([14,4,-8],10)],[1.3,sweep([12,3,-6],8)],[1.8,NONE]])),
 head:R([[0,0,0,0],[.25,16,0,0],[.55,34,0,0],...shake(.65,.9,6,(k,s)=>[36+k*8,s*10,s*7]),[1,-8,0,0],[1.12,12,0,0],[1.24,-6,0,0],[1.8,0,0,0]]),
 abdomen:{r:R([[0,0,0,0],[.55,-14,0,0],[.9,-20,0,0],[1,-30,0,0],[1.15,-12,0,0],[1.3,-18,0,0],[1.8,0,0,0]]).r,s:Sc([[0,1],[.35,1.1],[.5,1.02],[.65,1.16],[.8,1.06],[.92,1.24],[1,.9],[1.15,1.05],[1.4,1],[1.8,1]]).s},
 ...blades([[0,0],[.55,10,-24,30],[.9,12,-28,36],[1,-12,-30,30],[1.25,-8,-22,24],[1.8,0]],[[0,0],[.55,18],[.9,22],[1,2],[1.8,0]]),
 cocoon_a:R([[0,0,0,0],[.9,10,0,0],[1.05,-18,0,0],[1.3,8,0,0],[1.8,0,0,0]]),cocoon_b:R([[0,0,0,0],[.9,8,0,6],[1.05,-20,0,-8],[1.3,8,0,4],[1.8,0,0,0]]),hand:R([[0,0,0,0],[.9,16,0,0],[1.05,-30,0,0],[1.3,12,0,0],[1.8,0,0,0]]),
 ...jaws([[0,0,0],[.25,-10,20],[.55,-20,44],[.9,-24,52],[1,-34,60],[1.12,-6,30],[1.24,-28,52],[1.45,-10,20],[1.8,0,0]])}};
// the brood: hunkers down while the cocoons swell and writhe, then they burst
const BURST=(s0=1)=>Sc([[0,1],[.4,1.04],[.6,1.14],[.75,1.05],[.95,1.2],[1.1,1.1],[1.3,1.28],[1.45,1.16],[1.62,1.36],[1.75,1.26],[1.9,1.42*s0],[2,.45],[2.2,.5],[2.6,.75],[3,1]]).s;
const writhe=(amp,side)=>R([[0,0,0,0],...shake(.4,1.9,16,(k,s)=>[s*amp*(.3+k*.7),0,side*s*amp*(.3+k)]),[2,side*-18,0,side*24],[2.3,side*10,0,side*-10],[3,0,0,0]]).r;
A.broodburst={length:3,loop:'once',keys:{...stance([[0],[.3,[0,-1.5,0],[-3,0,0]],[.6,[0,-3,1],[-7,0,0]],...shake(.75,1.8,11,(k,s)=>[[s*(.3+k*.7),-3.2-k*.6,1+k],[-8-k*3,s*k*3,s*(1+k*2)]]),[1.92,[0,-4.2,2.5],[-13,0,0]],[2,[0,1.2,-1.5],[9,0,0]],[2.15,[0,-2.5,0],[-6,0,0]],[2.35,[0,-1.2,0],[-2,0,0]],[3]],
  lerpFn([[0,NONE],[.6,sweep([4,0,-4],8)],[1.92,sweep([8,0,-8],14)],[2,sweep([-10,0,10],-14)],[2.35,sweep([-4,0,4],0)],[3,NONE]])),
 head:R([[0,0,0,0],[.6,-8,0,0],...shake(.75,1.8,8,(k,s)=>[-10-k*6,s*(3+k*9),0]),[1.92,-20,0,0],[2,30,0,0],[2.2,20,0,10],[2.5,8,0,-8],[3,0,0,0]]),
 abdomen:{r:R([[0,0,0,0],[.6,-10,0,0],...shake(.75,1.8,11,(k,s)=>[-12-k*10,s*(2+k*7),s*k*6]),[1.92,-26,0,0],[2,10,0,0],[2.15,-12,0,0],[2.35,4,0,0],[3,0,0,0]]).r,s:Sc([[0,1],[.9,1.04],[1.1,1],[1.4,1.08],[1.6,1.03],[1.9,1.16],[2,.94],[2.2,1.03],[3,1]]).s},
 cocoon_a:{r:writhe(12,1),s:BURST()},cocoon_b:{r:writhe(14,-1),s:BURST(1.03)},cocoon_torn:{r:writhe(7,1),s:Sc([[0,1],[1.3,1.1],[1.62,1.14],[1.9,1.24],[2,.7],[2.5,.85],[3,1]]).s},
 hand:R([[0,0,0,0],...shake(.4,1.9,12,(k,s)=>[s*(10+k*28),0,s*k*14]),[2,-60,0,0],[2.25,30,0,0],[2.55,-14,0,0],[3,0,0,0]]),
 ...blades([[0,0],[.6,-10,10,10],[1.9,-14,14,14],[2,26,-6,26],[2.3,8,0,10],[3,0]],[[0,0],[.6,16],[1.9,24],[2,44],[2.3,16],[3,0]]),
 ...jaws([[0,0,0],[.6,8,0],[1.9,14,0],[2,-24,44],[2.3,-14,26],[3,0,0]])}};
// the shriek: rears onto its back legs, blades wide
A.enrage={length:1.8,loop:'once',keys:{...stance([[0],[.2,[0,-2.5,1],[-6,0,0]],[.45,[0,0,3],[14,0,0]],[.7,[0,2.5,4],[24,0,0]],[.9,[0,3,4.5],[28,0,0]],[1,[0,2.4,1],[20,0,0]],...shake(1.08,1.45,6,(k,s)=>[[s*.8,2.4,1],[21,0,s*2.5]]),[1.62,[0,.5,.5],[5,0,0]],[1.8]],
  lerpFn([[0,NONE],[.45,sweep([-8,0,6],6)],[.7,sweep([-26,-4,8],[-6,8,8],[9,0,0])],[1,sweep([-34,-6,10],[-14,10,10],[11,0,0])],[1.45,sweep([-32,-6,10],[-12,10,10],[10,0,0])],[1.8,NONE]])),
 head:R([[0,0,0,0],[.2,-14,0,0],[.7,20,0,0],[.9,26,0,0],[1,-6,0,0],...shake(1.08,1.45,6,(k,s)=>[-4,s*14,s*9]),[1.8,0,0,0]]),
 abdomen:R([[0,0,0,0],[.7,-22,0,0],[1,-30,0,0],...shake(1.08,1.45,6,(k,s)=>[-28,s*7,0]),[1.8,0,0,0]]),
 ...blades([[0,0],[.2,-8,16,0],[.7,36,-10,26],[.9,40,-14,30],[1,22,-34,48],[1.45,24,-32,46],[1.8,0]],[[0,0],[.2,20],[.7,50],[.9,56],[1,24],[1.45,26],[1.8,0]]),
 cocoon_a:R([[0,0,0,0],[.7,10,0,0],...shake(1,1.5,8,(k,s)=>[s*12,0,s*16]),[1.8,0,0,0]]),cocoon_b:R([[0,0,0,0],...shake(1,1.5,8,(k,s)=>[0,0,-s*20]),[1.8,0,0,0]]),
 hand:R([[0,0,0,0],[.7,30,0,0],...shake(1,1.5,8,(k,s)=>[s*34,0,0]),[1.8,0,0,0]]),
 ...jaws([[0,0,0],[.2,10,0],[.7,-14,30],[1,-36,62],[1.45,-30,54],[1.8,0,0]])}};
reach(A.silk_lash.keys,[[1.5,3],[3,3]]);
reach(A.venom_volley.keys,[[1,1]]);
m.anims=A;
finish(m,{box:[26.9,17.3],strikes:{slash:.5,web_pounce:1.5,silk_spit:1,silk_lash:1.5,venom_volley:1,broodburst:2,enrage:1},scale:8.4,cy:12});
