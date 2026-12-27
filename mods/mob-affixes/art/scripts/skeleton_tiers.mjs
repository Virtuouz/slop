// The animations of the accepted looks, Leather to Diamond, and their export for the game. The story shows in how he
// moves: Leather careful and practiced, Gold feverish and shaking, Iron one side alive and one side hanging, Diamond
// gliding with hands that are never still. Run: ./install.sh skeleton_tiers, or node skeleton_tiers.mjs [folder for the frame strips]
import fs from'node:fs';import{png}from'./lib.mjs';
import*as L from'./skeleton_lib.mjs';
import{fixed,grid}from'./skeleton_view.mjs';
import{skeleton,hooks,TIERS}from'./skeleton_mage.mjs';
const{sin,cos,PI,min,max,hypot,atan2,acos}=Math,DEG=180/PI;
const clamp=(v,a=0,b=1)=>min(b,max(a,v)),ease=v=>{v=clamp(v);return v*v*(3-2*v)},ramp=(t,a,b)=>ease((t-a)/(b-a)),pulse=(t,a,b,c,d)=>ramp(t,a,b)*(1-ramp(t,c,d));
const wav=(t,len,n=1,ph=0)=>sin(2*PI*(n*t/len+ph));

// ---- what only the game needs: hands of their own, flesh that can drop off, and small runes that warn
const rune=()=>()=>()=>[222,52,136,1];
hooks.build=(m,t)=>{if(t>3)return;const B=n=>m.bones.find(b=>b.name==n),sub=(name,parent,pivot,pick)=>{const p=B(parent),mine=p.cubes.filter(pick);p.cubes=p.cubes.filter(c=>!pick(c));m.bones.push({name,parent,pivot:[...pivot],rotation:[0,0,0],cubes:mine});return mine};
 /** A bright rune: three crossed bars that stick out of a cube on every side, or stand before a face (front). Hidden except while a spell winds up. */
 const mark=(name,parent,on,n=1,size=6,front=0)=>{const c=B(parent).cubes.find(c=>c.name==on)||B(parent).cubes[0],cubes=[];
  for(let i=0;i<n;i++){const at=[c.from[0]+c.size[0]/2+(i%2?1:-1)*(n>1),c.from[1]+c.size[1]*(i+.5)/n,c.from[2]+(front?-1.2:c.size[2]/2)];
   for(let axis=0;axis<3;axis++){const sz=[0,1,2].map(k=>k==axis?size:1);cubes.push({name,from:at.map((v,k)=>v-sz[k]/2),size:sz,mat:rune(),pivot:at,rotation:[0,0,45],inflate:axis*.02-.05})}}
  m.bones.push({name,parent,pivot:[...B(parent).pivot],rotation:[0,0,0],cubes})};
 if(t<3){const h=B('item_left').pivot;sub('fingers_left','forearm_left',h,c=>c.name=='finger');}
 if(t==2){mark('warn_hand','forearm_left','hand',1,7);mark('warn_arm','arm_left','upper_arm',2,5);mark('warn_eye','head','skull',1,3.6,1);}
 if(t==3){mark('warn_hands','forearm_left','forearm',2,5.5);mark('warn_hands_other','forearm_right','forearm',2,5.5);mark('warn_brow','head','skull',2,3,1);
  for(const s of['left','right']){const h=B('item_'+s).pivot;sub('hand_'+s,'forearm_'+s,h,c=>['hand','finger','ring'].includes(c.name));}
  { // the splinter he has broken off, in the throwing hand, sharp end up and forward
   const h=B('item_left').pivot,bone=()=>()=>[216,206,180,0],tip=()=>()=>[240,235,218,0],cube=(y,z,w,l,mat)=>({name:'shard',from:[h[0]-w/2,h[1]+y,h[2]+z-w/2],size:[w,l,w],mat,pivot:[...h],rotation:[35,0,0],inflate:0,late:true});
   m.bones.push({name:'shard',parent:'hand_left',pivot:[...h],rotation:[0,0,0],cubes:[cube(-3.5,0,2,4,bone),cube(.5,0,2,4,bone),cube(4.5,0,1,3,tip)]});}
  sub('flesh_1','torso',B('torso').pivot,c=>['coat_front','vest'].includes(c.name));
  for(const s of['left','right'])sub('flesh_2_'+s,'arm_'+s,B('arm_'+s).pivot,c=>c.name=='sleeve');
  sub('flesh_3','tabard',B('tabard').pivot,c=>c.name=='tunic_skirt');sub('flesh_3_side','torso',B('torso').pivot,c=>c.name=='coat_side');sub('flesh_4','torso',B('torso').pivot,c=>c.name=='coat_back');}};

// ---- geometry taken from the finished model
const app=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]),dist=(a,b)=>hypot(...a.map((v,i)=>v-b[i]));
const lowest=(m,pose,pick=()=>1)=>{m.pose=pose;let low=1e9;for(const q of m.quads())if(pick(q.b))for(const p of q.p)low=min(low,p[1]);m.pose=null;return low};
function rig(m){const B=n=>m.bones.find(b=>b.name==n),legs={};
 for(const n of['left','right']){const hip=B('leg_'+n).pivot,knee=B('shin_'+n).pivot,pts=m.quads().filter(q=>q.b=='shin_'+n).flatMap(q=>q.p),y=min(...pts.map(p=>p[1])),sole=pts.filter(p=>p[1]<y+1);
  const foot=[hip[0],y,sole.reduce((a,p)=>a+p[2],0)/sole.length];legs[n]={hip,knee,foot}}
 return{B,legs}}
/** Turns thigh and shin, about x only, so that the sole of this leg comes to (y, z), with the knee forward. */
function reach({hip,knee,foot},y,z,dy=0,dz=0){const a=[knee[1]-hip[1],knee[2]-hip[2]],b=[foot[1]-knee[1],foot[2]-knee[2]],la=hypot(...a),lb=hypot(...b),d=[y-(hip[1]+dy),z-(hip[2]+dz)],
 ld=clamp(hypot(...d),Math.abs(la-lb)+.01,(la+lb)-.01),phi=v=>atan2(v[1],v[0]),bend=acos(clamp((la*la+ld*ld-lb*lb)/(2*la*ld),-1,1)),mid=phi(d);
 // the knee goes to the front, which is -z
 const A=[mid-bend,mid+bend].sort((p,q)=>sin(p)-sin(q))[0],na=[cos(A)*la,sin(A)*la],dk=hypot(...d),t=[d[0]*ld/dk-na[0],d[1]*ld/dk-na[1]];
 const wrap=v=>((v+PI)%(2*PI)+2*PI)%(2*PI)-PI,leg=wrap(A-phi(a)),shin=wrap(phi(t)-phi(b)-leg);return[leg*DEG,shin*DEG]}

/** Adds parts of a pose together. */
function add(o,bone,ch,v){const b=o[bone]??={};if(ch=='s'){b.s=(b.s??1)*v;return}b[ch]=(b[ch]||[0,0,0]).map((x,i)=>x+v[i])}
const R=(o,b,x=0,y=0,z=0)=>add(o,b,'r',[x,y,z]),P=(o,b,x=0,y=0,z=0)=>add(o,b,'p',[x,y,z]),S=(o,b,s)=>add(o,b,'s',s);
/** An animation from a function of time: sampled, and written as keys. ground: lift whatever would go under it. */
function anim(m,length,fn,{loop='loop',fps=20,ground=0,carry=1,clear=0,after}={}){const n=max(2,Math.round(length*fps)),frames=[];
 for(let i=0;i<=n;i++){const t=+(length*i/n).toFixed(4),o={};fn(o,loop=='loop'&&i==n?0:t);
  // how the bow is carried: forearm up and the bow slanted, clear of the ground
  if(carry){const w=typeof carry=='function'?carry(t):1;R(o,'forearm_left',68*w);R(o,'bow',8*w);}
  if(ground){const w=ramp(t,1.3,1.85),low=lowest(m,o,b=>!/^(orbit|string|arrow|bow|warn)/.test(b)&&!(w>.5&&/^(braid|drape)/.test(b)));if(low<0)P(o,'root',0,-low,0);else if(w)P(o,'root',0,-low*w,0)}
  // the lower tip may only just touch: lift the forearm as far as that takes
  if(typeof clear=='function'?clear(t):clear){const bow=d=>lowest(m,{...o,forearm_left:{...o.forearm_left,r:(o.forearm_left?.r||[0,0,0]).map((v,i)=>i?v:v+d)}},b=>/^(bow|string)/.test(b));
   if(bow(0)<.1){let a=0,b=60;for(let k=0;k<12;k++){const c=(a+b)/2;bow(c)<.1?a=c:b=c}R(o,'forearm_left',b)}}
  after?.(o,t);frames.push([t,o])}
 const keys={};for(const[,o]of frames)for(const[b,ch]of Object.entries(o))if(m.bones.some(x=>x.name==b))for(const c of Object.keys(ch))(keys[b]??={})[c]??=[];
 for(const[t,o]of frames)for(const[b,ch]of Object.entries(keys))for(const c of Object.keys(ch))ch[c].push([t,c=='s'?+(o[b]?.s??1).toFixed(3):(o[b]?.[c]||[0,0,0]).map(v=>+v.toFixed(2))]);
 // drop channels that never move off their rest
 for(const[b,ch]of Object.entries(keys)){for(const[c,ks]of Object.entries(ch))if(ks.every(([,v])=>c=='s'?v==1:v.every(x=>!x)))delete ch[c];if(!Object.keys(ch).length)delete keys[b]}
 return{length,loop:loop=='once'?'once':loop,keys}}

/** What hangs and drifts: scarf, braid, skirt, and on Diamond the pages. Every part has its own beat. */
function cloth(o,t,len,amp=1,back=0){R(o,'tabard',back+wav(t,len,1)*2*amp);R(o,'drape_right',back*1.4+wav(t,len,1,.2)*4*amp,0,wav(t,len,1,.4)*2*amp);R(o,'braid',back*.6+wav(t,len,1,.55)*3*amp,0,wav(t,len,1,.1)*3*amp);}
function pages(o,m,t,len,turns=1,drop=0){if(!m.bones.some(b=>b.name=='orbit'))return;R(o,'orbit',0,360*turns*t/len,0);
 for(let i=0;i<4;i++){P(o,'orbit_'+i,0,wav(t,len,i%2?2:3,i*.27)*1.6,0);R(o,'orbit_'+i,wav(t,len,2,i*.4)*9,0,wav(t,len,1,i*.3)*7);}}
/** Small fast tremor that never repeats evenly: two beats that don't agree. */
const shake=(t,len,ph,f=1)=>(wav(t,len,Math.round(len*7*f),ph)*.65+wav(t,len,Math.round(len*11*f),ph*1.7)*.35);

// ---- walking. Feet are planted: in stance a sole goes back at exactly the speed the mob goes forward.
/** stances: for one foot, [start, length] as shares of the cycle. Returns [z, lift] at share u. */
function step(u,stances,v,len){const n=stances.length;for(let i=0;i<n;i++){const[a,d]=stances[i],at=((u-a)%1+1)%1,half=v*d*len/2;if(at<=d)return[-half+v*len*at,0,half];}
 for(let i=0;i<n;i++){const[a,d]=stances[i],[b,e]=stances[(i+1)%n],from=a+d,gap=((b-from)%1+1)%1||1,at=((u-from)%1+1)%1;if(at<gap){const k=at/gap;return[v*d*len/2+(-v*e*len/2-v*d*len/2)*ease(k),sin(PI*k),0]}}return[0,0,0]}
function legs(o,r,u,len,v,list,lift,dy,dz=0){for(const[n,l]of Object.entries(list)){const g=r.legs[n],[z,up]=step(u,l.stances,v*l.speed??v,len),[a,b]=reach(g,g.foot[1]+up*lift*(l.lift??1),g.foot[2]+z,dy,dz);R(o,'leg_'+n,a);R(o,'shin_'+n,b);P(o,'leg_'+n,0,dy,dz);}P(o,'body',0,dy,dz)}

/** Puts a foot without an ankle down. It tips as its shin does, so whichever corner is then lowest stays where the ground
 * has it, and the foot rolls instead of sliding or going under. z: along the way. up: off the ground. out: degrees to the side. */
function plant(o,m,r,n,z,up,dy,out=0){const g=r.legs[n],leg='leg_'+n,shin='shin_'+n,top=g.hip[1]+dy,soles=[...new Map(m.quads().filter(q=>q.b==shin).flatMap(q=>q.p).filter(p=>p[1]<g.foot[1]+1).map(p=>[p.join(),p])).values()];
 let foot=g.foot,best,low=1e9;for(let i=0;i<8;i++){const[a,b]=reach({...g,foot},top-(top-foot[1]-up)/cos(out/DEG),foot[2]+z,dy),turns={[leg]:{r:[a,0,out],p:[0,dy,0]},[shin]:{r:[b,0,0]}};
  m.pose=turns;const M=m.matrix(r.B(shin)),at=soles.map(p=>app(M,p)[1]),y=min(...at),next=soles[at.indexOf(y)];m.pose=null;
  if(i&&Math.abs(y-g.foot[1]-up)<Math.abs(low-g.foot[1]-up)||!i){best=turns;low=y}if(next==foot)break;foot=next}
 R(o,leg,...best[leg].r);P(o,leg,0,dy);R(o,shin,...best[shin].r)}

// ---- the draw: a solved pose, as the bow is drawn in vanilla. A full draw takes 20 ticks.
function descend(x,cost,step=40){let best=cost(x);for(;step>.3;step*=.6){let moved=1,it=0;while(moved&&it++<30){moved=0;for(let i=0;i<x.length;i++)for(const d of[step,-step]){const y=[...x];y[i]+=d;const c=cost(y);if(c<best-1e-6){best=c;x=y;moved=1;break}}}}return[x,best]}
function solve(n,cost){let[x,c]=descend(Array(n).fill(0),cost);let seed=7;const rnd=()=>(seed=(seed*16807)%2147483647)/2147483647;
 for(let k=0;k<14;k++){const[y,d]=descend(Array.from({length:n},()=>(rnd()-.5)*180),cost);if(d<c){x=y;c=d}}return x}
/** The angles of a full draw. up: degrees the arrow points above level. */
function drawn(m,up=0){const{B}=rig(m),half=B('string_top').pivot[1]-B('bow').pivot[1],NZ=B('arrow').pivot[2]-B('bow').pivot[2],D=half*.55,yaw=50;
 const base={torso:{r:[up*.6,yaw,0]},neck:{r:[0,-yaw,0]},head:{r:[0,0,10]}};
 const sh=(n)=>{m.pose=base;const p=app(m.matrix(B('arm_'+n)),B('arm_'+n).pivot);m.pose=null;return p};
 const S0=sh('left'),reachLen=dist(B('forearm_left').pivot,B('arm_left').pivot)+dist(B('bow').pivot,B('forearm_left').pivot),ru=up/DEG;
 const target=[S0[0]*.35,S0[1]+.5+sin(ru)*reachLen*.85,S0[2]-cos(ru)*reachLen*.85],G=B('bow').pivot;
 const posed=(n,a)=>({...base,['arm_'+n]:{r:a.slice(0,3)},['forearm_'+n]:{r:[a[3],a[4],0]}});
 const a=solve(5,a=>{m.pose=posed('left',a);return dist(app(m.matrix(B('forearm_left')),G),target)**2+a.reduce((s,v)=>s+v*v,0)*2e-3});
 base.arm_left={r:a.slice(0,3)};base.forearm_left={r:[a[3],a[4],0]};
 const fwd=[0,sin(ru),-cos(ru)],top=[0,cos(ru),sin(ru)];
 const b=solve(3,b=>{m.pose={...base,bow:{r:b}};const M=m.matrix(B('bow'));return dist([M[1],M[5],M[9]],top)**2*100+dist([-M[2],-M[6],-M[10]],fwd)**2*100});
 base.bow={r:b};m.pose=base;const nock=app(m.matrix(B('bow')),[G[0],G[1],G[2]+NZ+D]),hand=B('item_right').pivot;
 const r=solve(5,a=>{m.pose=posed('right',a);const e=app(m.matrix(B('forearm_right')),B('forearm_right').pivot);return dist(app(m.matrix(B('forearm_right')),hand),nock)**2+.03*dist(e,[nock[0]-6,nock[1],nock[2]+2])**2});
 m.pose=null;base.arm_right={r:r.slice(0,3)};base.forearm_right={r:[r[3],r[4],0]};return{base,D,half}}
/** Puts the draw on a pose. raise: how far the bow is up (0 to 1). pull: how far the string is back. */
function draw(o,d,raise,pull,trem=0){for(const[b,v]of Object.entries(d.base)){const k=/right/.test(b)?ease(raise*.4+pull*.6):ease(raise);R(o,b,...v.r.map(x=>x*k));}
 const D=d.D*pull;P(o,'arrow',0,0,D);for(const s of[1,-1]){const n=s>0?'top':'bottom';R(o,'string_'+n,-s*atan2(D,d.half)*DEG);S(o,'string_'+n,hypot(D,d.half)/d.half);}
 if(trem){R(o,'forearm_left',trem*.7,trem);R(o,'head',0,0,trem*1.4);}}

// ---- the bow hand in death. First the fingers open and the bow slides out and lies down; then the arm falls.
const OPEN=[.72,.74,.82],DROP=[1,1.02,1.14];
function letGo(m,t){const{B}=rig(m),bow=B('bow'),fore=B('forearm_left'),open=OPEN[t],drop=DROP[t];
 const world=(o,b)=>{m.pose=o;const M=m.matrix(b);m.pose=null;return M},col=(M,j)=>[M[j],M[4+j],M[8+j]],unit=v=>v.map(x=>x/(hypot(...v)||1));
 let held,flat,last=[0,0,0];
 return{
  // he holds it out, the fingers open, and only when the bow has gone does the arm fall and lie along him
  arm(o,u){const w=ramp(u,.2,.6),fall=clamp((u-drop)/.2)**2;
   for(const b of['arm_left','forearm_left'])if(o[b]?.r)o[b]={...o[b],r:o[b].r.map(x=>x*(1-w))};
   // lying on that side, the arm slides out from under him, so that it doesn't prop him up
   R(o,'arm_left',30*w*(1-fall),0,[0,-60,-20][t]*ramp(u,drop+.2,1.7));
   R(o,'fingers_left',-75*ramp(u,open,open+.1));},
  bow(o,u){if(u<open)return;
   if(!held){const M=world(o,bow),p=app(M,bow.pivot),y=unit([M[1],0,M[9]]),x=[0,M[4]<0?-1:1,0],z=[x[1]*y[2]-x[2]*y[1],x[2]*y[0]-x[0]*y[2],x[0]*y[1]-x[1]*y[0]];
    held={p,c:[0,1,2].map(j=>col(M,j))};flat=[x,y,z];}
   const k=ramp(u,open,open+.28),aim=held.c.map((c,j)=>unit(c.map((v,i)=>v+(flat[j][i]-v)*k)));
   const turned=r=>({...o,bow:{r}}),cost=r=>{const M=world(turned(r),bow);return aim.reduce((a,c,j)=>a+dist(col(M,j),c)**2,0)};
   last=descend(u<open+.04?o.bow?.r||last:last,cost,20)[0];o.bow={r:[...last]};
   // where the pivot should be: sliding a little forward out of the hand, and down to the floor
   const M=world(o,bow),now=app(M,bow.pivot),low=lowest(m,o,b=>/^(bow|string)/.test(b)),floor=now[1]-low+.1,fall=clamp((u-open)/.28)**2;
   const to=[held.p[0]+k*1.5,held.p[1]+(floor-held.p[1])*fall,held.p[2]-k*1.5];to[1]=max(to[1],floor);
   const P0=world(o,fore),d=to.map((v,i)=>v-now[i]);o.bow.p=[0,1,2].map(j=>col(P0,j).reduce((a,v,i)=>a+v*d[i],0));
  }};}

// ---- the four of them
function animate(m,t){const anim3=(mm,len,fn,o={})=>anim(mm,len,fn,{...o,carry:t<3?o.carry??1:0}),r=rig(m),A={},speed=40/[.98,1.1,1.16,1.27][t];
 const has=b=>m.bones.some(x=>x.name==b);
 // at rest
 A.idle=anim3(m,[6,3,5,4][t],(o,u)=>{const len=[6,3,5,4][t];
  if(t==0){ // he stands easy, shifts his weight, and tries the string with two fingers
   const shift=pulse(u,.6,1.1,1.9,2.4)-pulse(u,2.4,2.9,3.5,4),test=pulse(u,4,4.5,5.1,5.6),pluck=pulse(u,4.72,4.8,4.82,5);
   R(o,'torso',wav(u,len,2)*1.2,shift*3,shift*1.5);R(o,'head',0,0,shift*4+test*5);R(o,'arm_left',test*24,0,test*3);R(o,'forearm_left',test*34);R(o,'arm_right',test*46,test*-22);R(o,'forearm_right',test*40+pluck*-9,test*-16);
   S(o,'string_top',1+pluck*.04*(wav(u,.12)>0?1:-1));cloth(o,u,len);}
  if(t==1){ // fever: a tremor that never stops, and one fit of coughing
   const fit=pulse(u,1.7,1.85,2.3,2.7),hack=fit*max(0,wav(u,.32));
   R(o,'torso',-fit*9-hack*7+shake(u,len,0)*.9,0,shake(u,len,.3)*.8);R(o,'neck',hack*-8);R(o,'head',-hack*10,0,shake(u,len,.8)*3+shake(u,len,.15)*2);
   R(o,'arm_left',shake(u,len,.2)*2,0,shake(u,len,.5)*1.5);R(o,'forearm_left',shake(u,len,.7,1.3)*4);R(o,'arm_right',fit*52,fit*-26,shake(u,len,.9)*1.5);R(o,'forearm_right',fit*62+shake(u,len,.4)*3,fit*-20);cloth(o,u,len,1.5);}
  if(t==2){ // the living side breathes; the dead one hangs and swings after it, and now and then the head drops over
   const br=wav(u,len,2),drop=pulse(u,2.6,2.75,3.4,4.1);
   R(o,'torso',br*1.6,0,-2-drop*4);R(o,'arm_right',br*3,0,br*-1.5);R(o,'forearm_right',5+br*4);R(o,'head',0,0,-drop*26+pulse(u,3.4,3.45,3.5,3.65)*10);R(o,'neck',0,0,-drop*7);
   R(o,'arm_left',wav(u,len,1,.6)*5,0,4+wav(u,len,1,.35)*3);R(o,'forearm_left',wav(u,len,1,.82)*9);R(o,'shin_left',0,0,0);cloth(o,u,len,.7);}
  if(t==3){ // he hangs in the air; his hands go on working at something
   const b=wav(u,len,1);P(o,'root',0,1+b*1.1);R(o,'torso',b*1.5,wav(u,len,1,.25)*1.5);R(o,'head',0,0,wav(u,len,2,.3)*3);
   for(const[n,s]of[['left',1],['right',-1]]){const ph=s>0?0:.37;R(o,'arm_'+n,wav(u,len,2,ph)*5,s*wav(u,len,3,ph)*4);R(o,'forearm_'+n,wav(u,len,3,ph+.2)*9,s*wav(u,len,2,ph+.4)*11);
    R(o,'hand_'+n,wav(u,len,5,ph)*16,s*wav(u,len,4,ph+.3)*14,s*wav(u,len,3,ph+.6)*26);R(o,'leg_'+n,4+wav(u,len,1,ph+.1)*3);R(o,'shin_'+n,8+wav(u,len,1,ph+.3)*5);}
   S(o,'arrow',1+wav(u,len,4)*.14);R(o,'arrow',0,0,360*u/len);cloth(o,u,len,1.3,6);pages(o,m,u,len,.5);}
 },{clear:t<3});
 // walking and running after someone
 const wl=[.84,.9,.92,2][t];
 A.walk=anim3(m,wl,(o,u)=>{const p=u/wl;
  if(t==0){ // quiet, careful steps, the second a little shorter; the bow held ready and level
   legs(o,r,p,wl,speed,{left:{stances:[[0,.3],[.52,.27]],speed:1},right:{stances:[[.26,.29],[.77,.26]],speed:1}},2.6,-1.7-Math.abs(wav(u,wl,2))*.4);
   R(o,'torso',-6,wav(u,wl,2)*4);R(o,'neck',4);R(o,'head',2,-wav(u,wl,2)*4,0);R(o,'arm_left',16+wav(u,wl,2,.2)*4,0,4);R(o,'forearm_left',8);R(o,'arm_right',-wav(u,wl,2)*14+8);R(o,'forearm_right',18);cloth(o,u,wl/2,1,9);}
  if(t==1){ // he lurches: a long step, a short one, a catch of the foot, and shakes all the way
   legs(o,r,p,wl,speed,{left:{stances:[[0,.34],[.58,.2]],speed:1},right:{stances:[[.3,.22],[.72,.3]],speed:1,lift:.6}},2.6,-2-Math.abs(wav(u,wl,2,.1))*.8);
   R(o,'torso',-9+wav(u,wl,2,.15)*5+shake(u,wl,0),wav(u,wl,1)*7,wav(u,wl,1,.2)*6);R(o,'head',8+shake(u,wl,.2)*4,shake(u,wl,.5)*5,wav(u,wl,1,.45)*11);R(o,'arm_left',14+shake(u,wl,.3)*3,0,8+wav(u,wl,1,.6)*7);R(o,'forearm_left',6+shake(u,wl,.7)*5);
   R(o,'arm_right',30+wav(u,wl,2,.3)*16,wav(u,wl,1)*-8);R(o,'forearm_right',34+shake(u,wl,.9)*4);cloth(o,u,wl/2,1.6,11);}
  if(t==2){ // the living leg strides, the dead one is swung round stiff and lands late; the bow arm hangs
   // while it is off the ground he stands up on the living one and throws it out to the side, nearly straight
   const heave=wav(u,wl,2,.05),dy=-1-max(0,wav(u,wl,2,.37))*2,put=(n,stances,lift,out)=>{const[z,up]=step(p,stances,40,wl);plant(o,m,r,n,z,lift*up,dy,out*up)};
   put('right',[[0,.34],[.5,.34]],3,0);put('left',[[.36,.16],[.86,.16]],2.2,38);P(o,'body',0,dy);
   R(o,'torso',-7+heave*4,-heave*8,-4+heave*5);R(o,'neck',0,0,-heave*5);R(o,'head',4,heave*6,-9+wav(u,wl,2,.3)*10);
   R(o,'arm_right',wav(u,wl,2,.5)*28+10,0,-4);R(o,'forearm_right',24+wav(u,wl,2,.6)*14);R(o,'arm_left',24+wav(u,wl,2,.82)*9,0,7+heave*3);R(o,'forearm_left',8+wav(u,wl,2,.98)*11);cloth(o,u,wl/2,1.2,8);}
  if(t==3){ // no steps at all: he glides, leaning into it, what is left of his legs trailing behind
   const b=wav(u,wl,1);P(o,'root',0,1.6+b*.9);R(o,'torso',-13+b*1.5,wav(u,wl,1,.3)*4);R(o,'neck',8);R(o,'head',4,wav(u,wl,1,.6)*4,0);
   for(const[n,s]of[['left',1],['right',-1]]){const ph=s>0?0:.41;R(o,'leg_'+n,22+wav(u,wl,1,ph)*7);R(o,'shin_'+n,24+wav(u,wl,1,ph+.25)*11);R(o,'arm_'+n,-10+wav(u,wl,2,ph)*6,s*wav(u,wl,1,ph)*5);R(o,'forearm_'+n,wav(u,wl,3,ph)*10,s*wav(u,wl,2,ph+.3)*10);
    R(o,'hand_'+n,wav(u,wl,3,ph)*18,s*wav(u,wl,2,ph+.2)*14,s*wav(u,wl,4,ph)*22);}
   R(o,'arrow',0,0,360*u/wl);cloth(o,u,wl/2,1.5,18);pages(o,m,u,wl,.25);}
 },{clear:t<3,fps:t==2?50:20});
 // the vanilla swing: with the main hand, which holds the bow
 A.attack=anim3(m,.7,(o,u)=>{const wind=pulse(u,0,.18,.22,.34),hit=pulse(u,.2,.3,.4,.7);
  R(o,'torso',wind*6-hit*14,-wind*22+hit*24,t==2?-hit*6:0);R(o,'arm_left',wind*84+hit*62,-hit*26,wind*34);R(o,'forearm_left',wind*46+hit*12);R(o,'arm_right',-wind*16+hit*-24,0,hit*-16);R(o,'head',hit*7,wind*14-hit*14,t==1?hit*12:0);
  if(t==3){for(const n of['left','right'])R(o,'hand_'+n,hit*-44+wind*30,0,0);S(o,'arrow',1+hit*.8);pages(o,m,u,.7,0);}},{loop:'once',fps:30,carry:t<3});
 A.hurt=anim3(m,.4,(o,u)=>{const k=pulse(u,0,.07,.1,.4),side=[1,1,-1,1][t];
  R(o,'torso',k*[10,16,8,9][t],k*9*side,k*[3,7,-12,4][t]);R(o,'neck',k*7);R(o,'head',k*[12,20,9,14][t],-k*14*side,k*[0,14,-28,6][t]);R(o,'arm_left',-k*14,0,k*[12,18,30,20][t]);R(o,'arm_right',-k*18,0,-k*14);
  R(o,'drape_right',k*16);R(o,'braid',k*14);if(t==1)R(o,'forearm_left',k*shake(u,.4,.2)*18);if(t==3){P(o,'root',0,-k*1.5,k*2.5);for(let i=0;i<4;i++)P(o,'orbit_'+i,0,-k*3*(i%2?1:-.4),0);}},{loop:'once',fps:30,carry:t<3});
 // on a spider or another mount: the legs forward and apart, as the vanilla skeleton sits
 A.ride=anim3(m,1,o=>{for(const[n,s]of[['left',1],['right',-1]]){R(o,'leg_'+n,78,-s*24);R(o,'shin_'+n,-72);}},{carry:0});
 // dying
 const release=t<3&&letGo(m,t);
 A.death=anim3(m,2,(o,u)=>{const g=r.legs;
  const knees=(a,dy,dz)=>{for(const n of['left','right']){const[x,y]=reach(g[n],g[n].foot[1],g[n].foot[2]+(n=='left'?3:5)*a,dy,dz);R(o,'leg_'+n,x);R(o,'shin_'+n,y);P(o,'leg_'+n,0,dy,dz);}P(o,'body',0,dy,dz)};
  if(t==0){ // the knees go first; he reaches for the satchel, and lies down on his face
   const k=ramp(u,.15,.8),f=ramp(u,.95,1.6);knees(k,-7*k,-1*k);R(o,'torso',-22*k-12*f);R(o,'head',-14*k+26*f,f*30);R(o,'arm_right',k*34-f*20,-k*30);R(o,'forearm_right',k*40,-k*20);R(o,'arm_left',k*10+f*130,0,f*16);R(o,'forearm_left',k*24);R(o,'root',-90*f,0,f*6);R(o,'braid',f*40);R(o,'drape_right',f*50);R(o,'tabard',k*20);}
  if(t==1){ // the fever takes him: a fit, and over onto his side
   const fit=1-ramp(u,.7,1),k=ramp(u,.55,1),f=ramp(u,1,1.55),j=shake(u,2,0,1.4)*fit;knees(k,-5.5*k,0);
   R(o,'torso',-10*k+j*9+pulse(u,.1,.3,.5,.7)*20,j*8,j*7);R(o,'head',j*16+22*pulse(u,.1,.3,.6,.8),shake(u,2,.4,1.4)*fit*16,j*12-f*20);R(o,'arm_left',j*22+40*f,0,fit*24+f*50);R(o,'forearm_left',j*30+20*k);R(o,'arm_right',40*pulse(u,.1,.35,.7,1)+j*18,0,-f*20);R(o,'forearm_right',50*k+j*24);R(o,'root',-4*f,0,-90*f);R(o,'drape_right',f*30);}
  if(t==2){ // the dead side gives way; the living one holds a moment longer
   const d=ramp(u,.1,.45),l=ramp(u,.8,1.25),f=ramp(u,1.25,1.75);
   for(const[n,k]of[['left',d],['right',l]]){const[x,y]=reach(g[n],g[n].foot[1],g[n].foot[2]+3*k,-6.5*max(d*.55,k),0);R(o,'leg_'+n,x);R(o,'shin_'+n,y);P(o,'leg_'+n,0,-6.5*max(d*.55,k),0);}P(o,'body',0,-6.5*max(d*.55,l),0);
   R(o,'torso',-8*d-16*f,0,-18*d+8*l);R(o,'head',-10*f,0,-34*d-10*f);R(o,'arm_left',0,0,26*d+20*f);R(o,'forearm_left',20*d);R(o,'arm_right',58*pulse(u,.45,.75,.9,1.25)+20*f,0,-30*pulse(u,.45,.75,1,1.4));R(o,'forearm_right',40*pulse(u,.45,.75,.9,1.25));R(o,'root',-8*f,0,-88*f);R(o,'braid',f*20,0,f*30);}
  if(t==3){ // the magic lets go: the pages fall, then he does
   const flare=pulse(u,0,.3,.4,.6),go=ramp(u,.5,.95),f=ramp(u,.95,1.6);
   P(o,'root',0,flare*3+(1-go)*1);R(o,'torso',flare*16-go*20,0,flare*shake(u,2,0)*4);R(o,'head',flare*30-go*34,0,go*18);
   for(const[n,s]of[['left',1],['right',-1]]){R(o,'arm_'+n,flare*60*(1-go)-go*6,0,s*(flare*40+go*8));R(o,'forearm_'+n,flare*30+go*14);R(o,'hand_'+n,go*-30,0,s*flare*40);R(o,'leg_'+n,go*34);R(o,'shin_'+n,-go*60);}
   R(o,'root',-88*f,0,f*8);for(const n of['left','right']){R(o,'arm_'+n,-62*f);R(o,'forearm_'+n,-24*f);}S(o,'arrow',max(.01,1+flare*1.4-go*1.6));
   for(let i=0;i<4;i++){const k=ramp(u,.45+i*.12,.95+i*.12),b=r.B('orbit_'+i).pivot;P(o,'orbit_'+i,0,-b[1]*.7*k*k,0);R(o,'orbit_'+i,k*(i%2?88:-88),0,k*20);S(o,'orbit_'+i,1-.99*ramp(k,.45,.95));}}
  // the knees come out straight as he topples, and the bow slips from him
  if(t<3){const f=ramp(u,[1.05,1.1,1.35][t],[1.65,1.6,1.8][t]);for(const b of['leg_left','leg_right','shin_left','shin_right','body'])for(const c of['r','p'])if(o[b]?.[c])o[b][c]=o[b][c].map(v=>v*(1-f*.9));
   // the arms and head settle along the body, so that nothing props him up
   for(const b of['arm_left','arm_right','forearm_left','forearm_right','head','torso'])if(o[b]?.r)o[b].r=o[b].r.map(v=>v*(1-f*.85));release.arm(o,u);}
 },{loop:'hold_on_last_frame',fps:30,ground:1,carry:t<3&&(u=>1-ramp(u,DROP[t],DROP[t]+.2)),clear:u=>t<3&&u<OPEN[t],after:release.bow});
 // ---- the shot
 if(t<3){const d=drawn(m);
  A.draw_bow=anim3(m,1,(o,u)=>{const raise=ramp(u,0,.35),pull=ramp(u,.22,.95);
   draw(o,d,raise,pull,t==1?shake(u,1,0,1.6)*2.6*pull:t==2?shake(u,1,.3)*.5*pull:0);
   if(t==0)R(o,'head',0,0,pulse(u,.5,.8,2,3)*6);if(t==2){R(o,'head',0,0,-14*raise);R(o,'torso',0,0,-6*pull);}},{loop:'hold_on_last_frame',fps:30,clear:1,carry:u=>1-ramp(u,0,.35)});}
 else // Diamond has no bow (#87): he snaps a splinter off himself, takes it back over his shoulder and throws it.
  // It leaves his hand at 1.0, when the arm comes through, and the arm follows it down
  A.bone_throw=anim3(m,1.4,(o,u)=>{const back=ramp(u,0,.6)*(1-ramp(u,.8,.98)),fling=ramp(u,.8,1)*(1-ramp(u,1.12,1.4)),tr=shake(u,1.4,.3)*pulse(u,.3,.5,.75,.85);
   R(o,'torso',back*8-fling*14,-back*26+fling*24);R(o,'head',-back*6+fling*8,back*22-fling*18);
   R(o,'arm_left',back*150+fling*62+tr*4,-back*8-fling*14,back*24);R(o,'forearm_left',back*62+fling*8);R(o,'hand_left',-back*30+fling*-35);
   R(o,'arm_right',back*46+fling*-24,0,-back*18-fling*14);R(o,'forearm_right',back*18);R(o,'drape_right',back*-8+fling*22);R(o,'braid',fling*20);
   S(o,'shard',u<.98?.4+.6*ramp(u,0,.35):.01);},{loop:'once',fps:30,carry:0});
 // ---- abilities (#16)
 if(t==2){const hi=drawn(m,52);
  // rune_arrow, strikes at 1.6: a quick draw upward, the arrow leaves at 0.5 and hangs; he holds it there with his
  // dead arm, goes rigid as it locks at 1.1, and throws it down
  A.rune_arrow=anim3(m,2.1,(o,u)=>{const down=ramp(u,.55,.85),raise=ramp(u,0,.2)*(1-down),pull=ramp(u,.1,.42)*(1-ramp(u,.5,.54)),hold=pulse(u,.55,.85,1.6,1.75),lock=ramp(u,1.1,1.2),fling=pulse(u,1.52,1.62,1.72,2.05);
   draw(o,hi,raise,pull);const tr=shake(u,2.1,0)*(1-lock)*hold;
   R(o,'arm_left',hold*138+fling*48,0,hold*14);R(o,'forearm_left',hold*22+tr*9,tr*9);R(o,'torso',hold*9-fling*22,fling*18);R(o,'head',hold*24+tr*5-fling*30,0,hold*-8);R(o,'arm_right',-hold*12,0,-hold*30);R(o,'forearm_right',hold*24);
   S(o,'arrow',u>.5&&u<1.75?.01:1);R(o,'drape_right',hold*-12+fling*26);R(o,'braid',fling*24);},{loop:'once',fps:30,carry:u=>1-ramp(u,0,.2)*(1-ramp(u,1.42,1.62))});
  // unsteady_magic: the enchantment goes off in his hands
  A.unsteady_magic=anim3(m,1.5,(o,u)=>{const b=pulse(u,0,.1,.3,.8),s=pulse(u,.3,.5,1,1.5),j=shake(u,1.5,0,1.3)*(b+s*.5);
   R(o,'torso',b*26-s*18,j*8,j*7-s*8);R(o,'neck',b*8);R(o,'head',b*34-s*16+j*8,j*12,-s*22);R(o,'arm_left',b*62+s*24,0,b*66+s*10);R(o,'forearm_left',b*30+s*14+j*22);R(o,'arm_right',b*50+s*44,-s*20,-b*70);R(o,'forearm_right',b*24+s*60);
   S(o,'arrow',u<1.1?.01:1);R(o,'drape_right',b*34);R(o,'braid',b*30);
   for(const n of['left','right']){const g=r.legs[n],back=(n=='left'?6:2)*pulse(u,.05,.3,1,1.4),[x,y]=reach(g,g.foot[1],g.foot[2]+back,-2.4*(b+s*.7),back*.4);R(o,'leg_'+n,x);R(o,'shin_'+n,y);P(o,'leg_'+n,0,-2.4*(b+s*.7),back*.4);P(o,'body',0,-1.2*(b+s*.7),back*.2);}},{loop:'once',fps:30});}
 if(t==3){
  // rune_circle, strikes at 1.5: the hands gather, open wide as he rises and the pages race, hold, and close
  A.rune_circle=anim3(m,2.2,(o,u)=>{const gather=pulse(u,0,.3,.4,.7),open=pulse(u,.4,1,1.42,1.56),shut=pulse(u,1.4,1.5,1.85,2.2),rise=pulse(u,.3,1.1,1.6,2.2);
   P(o,'root',0,1+rise*5-shut*1.5);R(o,'torso',open*14-shut*20);R(o,'head',open*20-shut*26,0,open*shake(u,2.2,0)*3);
   for(const[n,s]of[['left',1],['right',-1]]){R(o,'arm_'+n,gather*24+open*72+shut*54,s*(gather*16-open*26+shut*22),s*(open*62-shut*6));R(o,'forearm_'+n,open*24+shut*20,s*(gather*34-open*10+shut*30));
    R(o,'hand_'+n,wav(u,.22,1,s*.2)*16*(1-shut)-shut*46,s*wav(u,.3)*12,s*(open*44-shut*20));R(o,'leg_'+n,4+rise*14);R(o,'shin_'+n,8+rise*16);}
   S(o,'arrow',1+gather*.8+open*1.6-shut*.6);R(o,'arrow',0,0,u*520);R(o,'orbit',0,720*ramp(u,.2,2.2),0);P(o,'orbit',0,open*6-shut*4,0);for(let i=0;i<4;i++)P(o,'orbit_'+i,0,wav(u,.5,1,i*.25)*1.4*open,0);cloth(o,u,.7,1+open*2,-rise*14);},{loop:'once',fps:30,carry:0});}
 m.anims=A;return m}

// ---- settings, and the files where the looks system (#22) wants them
const SIZE=[1,1,1.08,1.18];
// The walks were made for this many blocks a second.
const settings=t=>({size:SIZE[t],speeds:{walk:2.5},shadow:+(SIZE[t]*.45).toFixed(2),tracking:{bone:'look',range:16,yaw:70,pitch:40},
 strikes:t==2?{rune_arrow:1.6,unsteady_magic:1.5}:t==3?{rune_circle:1.5,bone_throw:1}:undefined,
 warnings:t==2?{rune_arrow:[['warn_hand'],['warn_arm'],['warn_eye']]}:t==3?{rune_circle:[['warn_brow'],['warn_hands','warn_hands_other']]}:undefined,
 parts:{holding_bow:{show:['bow']},...(t==3?{playing_bone_throw:{show:['shard']},flesh_price_1:{hide:['flesh_1']},flesh_price_2:{hide:['flesh_1','flesh_2_left','flesh_2_right']},flesh_price_3:{hide:['flesh_1','flesh_2_left','flesh_2_right','flesh_3','flesh_3_side']},flesh_price_4:{hide:['flesh_1','flesh_2_left','flesh_2_right','flesh_3','flesh_3_side','flesh_4']}}:{})},
});
export const look=t=>animate(skeleton(t),t);

/** In the game a glow pixel has no strength: GeckoLib cuts it out of the texture and draws it as see-through as it is in
 * the glow picture, so anything in between is a hole in the model. Each pixel glows fully or, if it was too faint to
 * tell at night, not at all. */
function solidGlow(m){const g=m.glow;for(let k=0;k<g.length;k+=4)if(g[k+3]<128)g.fill(0,k,k+4);else g[k+3]=255}
/** The game takes a dead mob away after a second, so the fall is played this much faster than it was drawn. */
function hurry(A,k){A.length*=k;for(const ch of Object.values(A.keys))for(const ks of Object.values(ch))for(const key of ks)key[0]=+(key[0]*k).toFixed(4)}

if(process.argv[1].endsWith('skeleton_tiers.mjs')){const strips=process.argv[2];
 for(let t=0;t<4;t++){const m=look(t),id='skeleton_'+TIERS[t],set=settings(t);
  hurry(m.anims.death,.45);solidGlow(m);L.write(m);
  const copy=(from,to)=>{fs.mkdirSync('out/'+to.slice(0,to.lastIndexOf('/')),{recursive:true});fs.copyFileSync(from,'out/'+to)};
  copy(`../looks/skeleton/${id}.bbmodel`,`looks/skeleton/${id}.bbmodel`);
  copy(`out/${id}.geo.json`,`assets/geo/look/skeleton/${id}.geo.json`);copy(`out/${id}.animation.json`,`assets/animations/look/skeleton/${id}.animation.json`);
  for(const f of[id+'.png',id+'_glowmask.png'])copy('out/'+f,'assets/textures/entity/look/skeleton/'+f);
  fs.mkdirSync('out/assets/looks/skeleton',{recursive:true});fs.writeFileSync(`out/assets/looks/skeleton/${id}.json`,JSON.stringify(set,null,2)+'\n');
  if(strips)pictures(m,t,strips,set);}}

/** Eight frames of every animation, from the side and three-quarter. */
function pictures(m,t,dir,set){fixed(m);fs.mkdirSync(dir,{recursive:true});
 const hidden=new Set(Object.values(set.warnings??{}).flat(2)),all=m.bones,W=210,H=230;
 const strip=(name,yaw)=>[...Array(8)].map((_,i)=>{const A=m.anims[name],u=A.loop=='loop'?A.length*i/8:A.length*i/7,pose=m.sample(name,u),o=new Uint8ClampedArray(W*H*4);
  m.bones=all.map(b=>hidden.has(b.name)&&!(set.warnings[name]&&set.warnings[name].slice(0,1+Math.floor(u/(set.strikes[name])*set.warnings[name].length)).flat().includes(b.name)&&u<=set.strikes[name])?{...b,cubes:[]}:b);
  // the flipped names: write() has swapped them
  L.scene(o,W,H,[{m,pose,x:W/2/4.2}],{yaw,pitch:yaw==90?3:8,scale:4.2,base:H-26});m.bones=all;
  if(i==0)L.text(o,W,name.replace('_','-').toUpperCase(),W/2,6,2);L.text(o,W,String(i+1),W/2,H-16,2);return{o,w:W,H}});
 const names=Object.keys(m.anims),sheet=(file,list)=>grid(`${dir}/${file}`,list.flatMap(n=>[strip(n,90),strip(n,215)]));
 sheet(`${TIERS[t]}_moving.png`,names.filter(n=>/idle|walk|attack|draw/.test(n)));sheet(`${TIERS[t]}_rest.png`,names.filter(n=>!/idle|walk|attack|draw/.test(n)));}
