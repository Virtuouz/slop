import{Model,finish,cl,sh,mix,stamp,R,P,wave}from'./kit.mjs';
const G=[130,255,110],GD=[44,150,62];
// ---- materials
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
const flesh=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const b=g[Math.floor(y/2)*w+Math.floor(x/2)],a=g[y*w+x];let c=b>.86?[90,46,42]:b<.18?[86,96,66]:[108,116,82];c=sh(c,.9+a*.18);if(a>.96)c=[52,30,28];if(y==h-1&&h>1)c=sh(c,.72);if(f=='down')c=sh(c,.6);return[...c,0]}};
const plate=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const b=g[Math.floor(y/2)*w+Math.floor(x/2)],a=g[y*w+x];let c=b>.66?[124,66,38]:b>.42?[94,62,50]:[84,80,82];c=sh(c,.84+a*.28);
 if(y==0&&h>2)c=sh(c,1.32);else if(x==0||x==w-1)c=sh(c,.78);if(y==h-1&&h>1)c=sh(c,.62);if(w>3&&h>3&&(x==1||x==w-2)&&(y==1||y==h-2))c=[158,128,100];if(a>.97)c=[38,28,26];if(f=='down')c=sh(c,.6);return[...c,0]}};
const iron=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const a=g[y*w+x];let c=a>.68?[132,76,44]:sh([98,94,96],.75+a*.6);if(y==0)c=sh(c,1.25);if(f=='down')c=sh(c,.6);return[...c,0]}};
const rock=(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{const a=g[y*w+x],b=g[Math.floor(y/2)*w+Math.floor(x/2)];let c=mix([138,140,134],[96,100,98],b);c=sh(c,.9+a*.2);if(a>.93)c=[70,72,70];
 if(y>h*.7&&b>.55)c=sh([70,92,50],.8+a*.4);if(y==0&&h>1)c=sh(c,1.2);if(f!='north'&&f!='south'&&(f=='down'||y==h-1))c=sh(c,.75);return[...c,0]}};
const C={'#':[...G,1],'+':[...GD,.9],'k':[36,38,36,0]};
const engraved=(f,w,h,r,c)=>{const art=['..............','.kk..++++..kk.','..............','......##......','......##......','...########...','...########...','......##......','......##..k...','......##..k...','.........k....','.++.++.k+.++..','.......k......','.++++.k..+++..','.....kk.......','.....k........','..............'];
 let m=stamp(rock,'south',art,C);m=stamp(m,'north',['..............','.....k........','......##......','....######....','......##......','......##k.....','........k.....','.......k......','.......+......','......k.......','.....+........','.....k........'],C);return m(f,w,h,r,c)};
const seamed=rows=>stamp(flesh,'north',rows,C);
const face=(f,w,h,r,c)=>{const b=flesh(f,w,h,r,c);if(f!='north')return b;const p=['........','kkk..kkk','k##kk##k','k+#kk#+k','.kk..kk.','...kk...','.k....k.','kkkkkkkk'];
 return(x,y)=>C[p[y]?.[x]]||b(x,y)};
const maw=(f,w,h,r)=>(x,y)=>[...(y==0&&x%2==0?[176,166,132]:[30,22,20]),0];
const tooth=(f,w,h,r)=>(x,y)=>[...sh([184,172,134],.8+r()*.3),0];
const bone=(f,w,h,r)=>(x,y)=>[...sh([168,156,122],(y==h-1?.7:.85)+r()*.25),0];
const rag=(f,w,h,r)=>{const col=[...Array(w)].map(()=>r());return(x,y)=>[...sh([66,56,46],.7+col[x]*.5-(y>=h-2&&col[x]>.5?.3:0)),0]};
// ---- model
const m=new Model('gravelord',128,128,4242);
m.bone('root',null,[0,0,0]).bone('body','root',[0,14,0]);
m.cube('body',[-5,13,-3],[10,4,6],flesh,{name:'pelvis'}).cube('body',[-5.5,15,-3.5],[11,2,7],iron,{name:'belt',inflate:.1}).cube('body',[-1.5,14,-4.4],[3,3,1],plate,{name:'buckle'});
m.cube('body',[-4,9,-4],[4,6,1],rag,{name:'loincloth',rot:[5,0,3]}).cube('body',[1,11,3.2],[4,4,1],rag,{name:'cloth_back',rot:[-6,0,-5]}).cube('body',[4.6,11,-3],[1,5,5],plate,{name:'tasset',rot:[0,0,14]});
m.bone('torso','body',[0,16,0],[-8,0,0]);
m.cube('torso',[-4.5,16.5,-3],[9,6,6],seamed(['....##...','...+#+...','..+##....','...+##...','....#+...','...+.....']),{name:'gut'});
m.cube('torso',[-8,22,-4],[16,9,8],seamed(['................','.........+#.....','.........#+.....','..+.....+#......','..#+.....##.....','...##...##+.....','....+#.+#.......','......##+..+#...','......+#+.##+...']),{name:'chest'});
// breastplate: whole on its right, torn away on its left
m.cube('torso',[-8.4,23.5,-4.8],[7,7,1],plate,{name:'breastplate_right',rot:[0,0,-3]}).cube('torso',[3.6,27,-4.7],[5,4,1],plate,{name:'breastplate_left',rot:[0,0,9]});
for(const[y,w]of[[22.6,4],[24.6,5]])m.cube('torso',[1.2,y,-4.5],[w,1,1],bone,{name:'rib',rot:[0,0,7]});
m.cube('torso',[-5,18.5,-3.6],[5,3,1],plate,{name:'fauld',rot:[4,0,-6]}).cube('torso',[-7,30,-3],[14,2,7],plate,{name:'gorget',inflate:-.1});
m.cube('torso',[-7,23,3.6],[14,7,1],plate,{name:'backplate'}).cube('torso',[-2,17,2.6],[4,6,1],plate,{name:'back_lame'});
m.cube('torso',[-12.8,28,-3.5],[6,5,7],plate,{name:'pauldron_right',rot:[0,0,14]}).cube('torso',[-13.3,27,-4],[5,2,8],plate,{name:'pauldron_right_rim',rot:[0,0,24]});
m.cube('torso',[7,28.5,-3],[5,3,6],plate,{name:'pauldron_left',rot:[0,0,-20]}).cube('torso',[9.5,31,-1],[1,4,1],iron,{name:'pauldron_spike',rot:[0,0,-28]});
// strap chains over the chest, shoulder to hip
for(let i=0;i<9;i++){const x=-6.6+i*1.45,y=30-i*1.55;m.cube('torso',i%2?[x,y,-5.5]:[x+.25,y+.25,-5.9],i%2?[2,2,1]:[1,2,2],iron,{name:'strap_link',rot:[0,0,43]})}
// gravestone: its own bone, pivot between the gripping hands
const GP=[0,23,7];
m.bone('grave','torso',GP,[0,0,22]);
m.cube('grave',[-7,19,5.5],[14,17,3],engraved,{name:'slab'}).cube('grave',[-5,36,5.5],[10,2,3],rock,{name:'slab_top'}).cube('grave',[-3,38,5.5],[6,2,3],rock,{name:'slab_crown'}).cube('grave',[5,36,5.5],[2,1,3],rock,{name:'slab_chip'}).cube('grave',[-8,17,5],[16,2,4],rock,{name:'slab_foot'});
for(const x of[-7.5,6.5])m.cube('grave',[x,27,5],[1,2,4],iron,{name:'band'});
m.cube('grave',[-6.5,27,4.9],[13,1,1],iron,{name:'band_front'});
for(let i=0;i<7;i++)m.cube('grave',[-6.5+i*1.85,26.6+(i%2)*.3,8.4],i%2?[2,2,1]:[2,1,1],iron,{name:'band_link',rot:[0,0,i%2?8:-8]});
// head
m.bone('look','torso',[0,31,-2]).bone('head','look',[0,31,-2],[8,0,0]);
m.cube('head',[-4,31,-8],[8,8,8],face,{name:'skull'}).cube('head',[-3.5,29,-7.6],[7,2,6],maw,{name:'jaw',rot:[-9,0,7]});
for(const x of[-3,-1,2])m.cube('head',[x,30.6,-7.8],[1,1,1],tooth,{name:'fang'});
m.cube('head',[-4.5,37.6,-8.5],[9,1,9],iron,{name:'crown_band',inflate:-.05,rot:[0,0,-4]});
for(const[x,z,rx,rz,l]of[[-3.6,-7,14,22,4],[-.5,-7.6,22,-4,3],[2.8,-6,6,-28,4],[-3,-2,-18,16,5],[1.6,-2.4,-22,-12,4],[-.4,-4.6,-4,6,5]]){
 const piv=[x+.5,38,z+.5];m.cube('head',[x,38,z],[1,l,1],iron,{name:'nail',rot:[rx,0,rz],pivot:piv}).cube('head',[x-.5,38+l,z-.5],[2,1,2],iron,{name:'nail_head',rot:[rx,0,rz],pivot:piv})}
// arms
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*10.5;
 m.bone('arm_'+n,'torso',[x,28,0]).cube('arm_'+n,[x-2,20,-2],[4,9,4],flesh,{name:'upper_arm'});
 if(s>0)m.cube('arm_'+n,[x-2.5,23,-2.5],[5,3,5],plate,{name:'rerebrace'});else m.cube('arm_'+n,[x-2.5,21,-2.5],[5,1,5],iron,{name:'arm_wrap'});
 m.bone('forearm_'+n,'arm_'+n,[x,20,0]).cube('forearm_'+n,[x-2.5,13,-2.5],[5,7,5],s<0?plate:flesh,{name:'forearm'}).cube('forearm_'+n,[x-2,8,-2.5],[4,5,5],flesh,{name:'fist'}).cube('forearm_'+n,[x-3,13,-3],[6,2,6],iron,{name:'shackle',inflate:-.1});}
// chains: two segments each, the second looped back up at rest so it can pay out
const links=(b,x,y,z,n)=>{for(let i=0;i<n;i++)m.cube(b,i%2?[x-.5,y-3-i*2,z-1]:[x-1,y-3-i*2,z-.5],i%2?[1,3,2]:[2,3,1],iron,{name:'link'})};
const CH={};
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*13.6,c='chain_'+n;
 m.bone(c,'forearm_'+n,[x,14,0]);links(c,x,15,0,4);
 m.bone(c+'_2',c,[x,6,0],[0,0,s*165]);links(c+'_2',x,6.5,0,s<0?4:2);
 const e=s<0?-2:2;m.cube(c+'_2',[x-1.5,e,-1.5],[3,3,3],iron,{name:s<0?'weight':'cuff'});
 if(s<0){m.cube(c+'_2',[x-.5,-4,-1],[1,3,1],iron,{name:'hook'}).cube(c+'_2',[x-.5,-4,0],[1,1,2],iron,{name:'hook_barb'})}
 CH[n]=c;}
// legs
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*3.5,L='leg_'+n,S='shin_'+n;
 m.bone(L,'root',[x,14,0]).cube(L,[x-2.5,7,-2.5],[5,8,5],s<0?flesh:plate,{name:'thigh'});
 m.bone(S,L,[x,8,0]).cube(S,[x-2,2,-2],[4,6,4],s<0?plate:flesh,{name:'shin'}).cube(S,[x-2.5,0,-4],[5,3,7],plate,{name:'boot'}).cube(S,[x-1.5,6.5,-3.2],[3,3,1],s<0?plate:bone,{name:'knee'});}
// an effect part for two moves, scaled to nothing in every other animation. They come last so that the
// other parts keep their textures.
const glow=(f,w,h,r)=>(x,y)=>[...(y==0||x==0||x==w-1?GD:[190,255,170]),1];
m.bone('gullet','head',[0,30,-8]).cube('gullet',[-2.5,29,-8.4],[5,2,1],glow,{name:'gullet'});
m.pack();
// ---- animation solver
const D=Math.PI/180,T=a=>[[a[0],a[4],a[8]],[a[1],a[5],a[9]],[a[2],a[6],a[10]]];
const mm=(a,b)=>a.map(r=>[0,1,2].map(j=>r[0]*b[0][j]+r[1]*b[1][j]+r[2]*b[2][j]));
const rotm=([x,y,z])=>{const a=Math.cos(x*D),b=Math.sin(x*D),c=Math.cos(y*D),d=Math.sin(y*D),e=Math.cos(z*D),f=Math.sin(z*D);
 return mm(mm([[e,-f,0],[f,e,0],[0,0,1]],[[c,0,d],[0,1,0],[-d,0,c]]),[[1,0,0],[0,a,-b],[0,b,a]])};
const rm=M=>[[M[0],M[1],M[2]],[M[4],M[5],M[6]],[M[8],M[9],M[10]]],tp=a=>a[0].map((_,j)=>a.map(r=>r[j]));
const pt=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
const inv=(M,v)=>{const d=v.map((t,i)=>t-M[i*4+3]);return[0,1,2].map(j=>M[j]*d[0]+M[4+j]*d[1]+M[8+j]*d[2])};
const near=(a,p)=>a-360*Math.round((a-p)/360);
const euler=(Q,prev)=>{const y=Math.asin(Math.max(-1,Math.min(1,-Q[2][0])))/D,x=Math.atan2(Q[2][1],Q[2][2])/D,z=Math.atan2(Q[1][0],Q[0][0])/D;
 const c=[[x,y,z],[x+180,180-y,z+180]].map(v=>v.map((a,i)=>near(a,prev[i])));const d=v=>v.reduce((s,a,i)=>s+Math.abs(a-prev[i]),0);return d(c[0])<=d(c[1])?c[0]:c[1]};
const B=n=>m.bones.find(b=>b.name==n);
const lerp=(ks,t)=>{let i=ks.findIndex(k=>k[0]>t);const a=i<0?ks.at(-1):ks[Math.max(0,i-1)],z=i<0?a:ks[i],f=a===z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));return a.slice(1).map((v,k)=>v+(z[k+1]-v)*f)};
// two-bone arm reach: target in model space -> [shoulder x, shoulder z, elbow x]
function reach(n,target,prev){const s=n=='left'?1:-1,A=B('arm_'+n),F=B('forearm_'+n),hand=[s*10.5,10.5,0];
 const tip=([a,c,e])=>{m.pose.___=0;m.pose['arm_'+n]={r:[a,0,c]};m.pose['forearm_'+n]={r:[e,0,0]};return pt(m.matrix(F),hand)};
 const cost=v=>Math.hypot(...tip(v).map((t,i)=>t-target[i]))+.004*(Math.abs(v[0]-prev[0])+Math.abs(v[1]-prev[1])+Math.abs(v[2]-prev[2]))+(v[2]<0?-v[2]*.2:0)+Math.max(0,v[2]-140)*.2+Math.max(0,Math.abs(v[1])-50)*.2;
 let best=prev.slice(),bc=cost(best);for(let step=40;step>.4;step*=.6)for(let it=0;it<12;it++){let moved=0;for(let a=-1;a<=1;a++)for(let b=-1;b<=1;b++)for(let c=-1;c<=1;c++){const v=[best[0]+a*step,best[1]+b*step,best[2]+c*step],k=cost(v);if(k<bc-1e-6){bc=k;best=v;moved=1}}if(!moved)break}
 return best}
/** base: hand-keyed tracks. opt.grave: world path of the stone [t,x,y,z,rx,ry,rz,hold] (null pose = on the back). opt.chain: {bone: t => world direction or null (hang)}. */
function build(name,length,loop,base,opt={}){
 const n=Math.ceil(length/(opt.step||.05)),times=[...new Set([...Array(n+1)].map((_,i)=>+Math.min(length,i*length/n).toFixed(4)).concat(opt.at||[]))].sort((a,b)=>a-b);
 m.anims={[name]:{length,loop,keys:base}};const out={};const put=(b,c,t,v)=>(((out[b]||={})[c]||=[]).push([t,v.map(q=>+q.toFixed(2))]));
 const prev={grave:[0,0,0],right:[0,0,0],left:[0,0,0]};
 for(const t of times){const pose=m.sample(name,t);m.pose=pose;
  if(opt.grave){const rest=()=>{const M=m.matrix(B('grave'));return[...pt(M,GP),...euler(rm(M),[0,0,0])]};
   const restW=rest();const ks=opt.grave.map(k=>[k[0],...(k[1]===null?restW:k.slice(1,7))]);const v=lerp(ks,t),Mp=m.matrix(B('torso'));
   const o=inv(Mp,v.slice(0,3)).map((q,i)=>q-GP[i]),Ql=mm(tp(rm(Mp)),rotm(v.slice(3,6)));const e=euler(Ql,prev.grave.map((q,i)=>q+B('grave').rotation[i]));
   const r=e.map((q,i)=>q-B('grave').rotation[i]);prev.grave=r;pose.grave={r,p:o};put('grave','r',t,r);put('grave','p',t,o);
   const w=lerp(opt.hold,t)[0];const G_=m.matrix(B('grave'));
   for(const[s,nm]of[[-1,'right'],[1,'left']]){const target=pt(G_,[s*8.8,24,7]),base_=pose['arm_'+nm]?.r||[0,0,0],fb=pose['forearm_'+nm]?.r||[0,0,0];
    if(w<=0){put('arm_'+nm,'r',t,base_);put('forearm_'+nm,'r',t,fb);continue}
    const sol=reach(nm,target,prev[nm][3]?prev[nm]:[40,0,60]);prev[nm]=[...sol,1];
    const a=[sol[0]*w,0,sol[1]*w],f=[sol[2]*w,0,0];put('arm_'+nm,'r',t,a);put('forearm_'+nm,'r',t,f);pose['arm_'+nm]={r:a};pose['forearm_'+nm]={r:f}}
   m.pose=pose}
  for(const s of['right','left'])for(const seg of['','_2']){const bn=CH[s]+seg,b=B(bn),P_=tp(tp(rm(m.matrix(B(b.parent)))).map(norm));
   const spec=opt.chain?.[bn]?.(t);let Q;
   // turn as little as possible away from the pose the segment would follow its parent in
   const turn=d=>{const Qr=mm(P_,rotm(b.rotation)),from=Qr.map(r=>-r[1]);return mm(arc(from,d),Qr)};
   const floor=dir=>{const M=m.matrix(b),h=pt(M,b.pivot)[1]-1.5,len=9.5*(lerp(PAY,t)[0]*(bn.includes('right')?1:0)||1);if(dir[1]*len>=-h)return dir;const dy=-Math.max(h,0)/len,side=bn.includes('left')?1:-1;let hx=dir[0]+side*.15,hz=dir[2]-.25;const k=Math.sqrt(1-dy*dy)/(Math.hypot(hx,hz)||1);return[hx*k,dy,hz*k]};
   if(spec){const[d,w]=spec;const hang=hangDir(b,P_,opt,t),dir=norm(hang.map((h,i)=>h*(1-w)+d[i]*w));Q=turn(floor(dir))}else{let d=floor(hangDir(b,P_,opt,t));const low=seg?Math.max(0,Math.min(1,(7-pt(m.matrix(b),b.pivot)[1])/5)):0;if(low){const flat=[bn.includes('left')?.5:-.5,.05,.85];d=norm(d.map((q,i)=>q*(1-low)+flat[i]*low))}Q=turn(d)}
   const key=bn;prev[key]||=[0,0,0];const e=euler(mm(tp(P_),Q),prev[key].map((q,i)=>q+b.rotation[i]));const r=e.map((q,i)=>q-b.rotation[i]);prev[key]=r;pose[bn]={...pose[bn],r};put(bn,'r',t,r);m.pose=pose}
 }
 m.pose=null;const keys={...base};for(const[b,ch]of Object.entries(out))keys[b]={...keys[b],...ch};return{length,loop,keys}}
const norm=v=>{const l=Math.hypot(...v)||1;return v.map(q=>q/l)};
// shortest rotation taking direction a to direction d
const arc=(a,d)=>{const v=[a[1]*d[2]-a[2]*d[1],a[2]*d[0]-a[0]*d[2],a[0]*d[1]-a[1]*d[0]],c=a[0]*d[0]+a[1]*d[1]+a[2]*d[2];if(c<-.995){const u=norm([a[2],0,-a[0]]);return u.map((q,i)=>u.map((w,j)=>2*q*w-(i==j?1:0)))}
 const K=[[0,-v[2],v[1]],[v[2],0,-v[0]],[-v[1],v[0],0]],K2=mm(K,K);return K.map((r,i)=>r.map((q,j)=>(i==j?1:0)+q+K2[i][j]/(1+c)))};
// where a chain segment points when nothing drives it: segment 1 hangs, segment 2 keeps its loop
function hangDir(b,P_,opt,t){const loopDir=b.name.endsWith('_2'),s=b.name.includes('left')?1:-1,sway=opt.sway?.(t,b.name)||[0,0,0];
 if(opt.flat){const w=opt.flat(t);const d=loopDir?[s*.5,0,.85]:[s*.45,0,-.9];const h=loopDir?[s*.25,.96,0]:[0,-1,0];return norm(h.map((q,i)=>q*(1-w)+d[i]*w))}
 return loopDir?norm([s*.26+sway[0],.97,sway[2]]):norm([sway[0],-1,sway[2]])}
// ---- animations
const anims={};const PAY=[[0,1],[.35,1],[.6,1.35],[1.34,1.35],[1.5,1.5],[1.65,1.5],[2.1,1],[2.4,1]];
const S=2*Math.PI;
anims.idle=build('idle',3,'loop',{torso:{r:wave(3,a=>[a*2.2,0,0])},body:{p:wave(3,a=>[0,a*.25-.0,0])},head:{r:wave(3,(a,c)=>[-a*2,c*3,a*2])},arm_right:{r:wave(3,a=>[a*3,0,-4])},arm_left:{r:wave(3,a=>[a*3,0,4])},forearm_right:{r:wave(3,a=>[8+a*3,0,0])},forearm_left:{r:wave(3,a=>[8+a*3,0,0])}},
 {step:.125,sway:(t,n)=>{const a=Math.sin(t/3*S+(n.includes('left')?1.5:0)+(n.endsWith('_2')?.8:0));return[a*.07,0,Math.cos(t/3*S)*.06]}});
const leg=(ph)=>({r:wave(1.2,(a,c)=>[a*26*ph,0,0],12)}),shin=ph=>({r:wave(1.2,(a,c)=>[-Math.max(0,c*ph)*34,0,0],12)});
anims.walk=build('walk',1.2,'loop',{leg_left:leg(1),leg_right:leg(-1),shin_left:shin(1),shin_right:shin(-1),
 root:{p:wave(1.2,(a,c)=>[0,Math.abs(a)*.5+.9-.5*Math.abs(a),0],12)},body:{r:wave(1.2,a=>[0,a*5,a*3],12)},torso:{r:wave(1.2,(a,c)=>[-5+Math.abs(c)*3,-a*4,0],12)},head:{r:wave(1.2,(a,c)=>[3,0,-a*3],12)},
 arm_left:{r:wave(1.2,a=>[-a*20,0,5],12)},arm_right:{r:wave(1.2,a=>[a*20,0,-5],12)},forearm_left:{r:wave(1.2,a=>[14-a*8,0,0],12)},forearm_right:{r:wave(1.2,a=>[14+a*8,0,0],12)},grave:{r:wave(1.2,(a,c)=>[Math.abs(a)*3-1.5,0,a*3],12)}},
 {sway:(t,n)=>{const a=Math.sin(t/1.2*S-(n.includes('left')?0:Math.PI)-(n.endsWith('_2')?.9:0));return[0,0,a*(n.endsWith('_2')?.18:.3)]}});
anims.hurt=build('hurt',.4,'once',{torso:R([[0,0,0,0],[.1,10,7,5],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,14,-14,8],[.4,0,0,0]]),body:P([[0,0,0,0],[.1,0,-.5,1],[.4,0,0,0]]),arm_left:R([[0,0,0,0],[.1,-18,0,16],[.4,0,0,0]]),arm_right:R([[0,0,0,0],[.1,-12,0,-14],[.4,0,0,0]]),grave:R([[0,0,0,0],[.1,-5,0,-6],[.25,3,0,3],[.4,0,0,0]])},
 {sway:(t,n)=>{const k=Math.sin(Math.PI*t/.4);return[0,0,k*.35]}});
const down=[[0,0],[.3,0],[.75,.8],[1,1]];
anims.death=build('death',1,'hold',{
 body:{p:[[0,[0,0,0]],[.3,[0,-4,0]],[.5,[0,-6,0]],[.75,[0,-8.4,-2]],[.85,[0,-6.8,-2]],[1,[0,-8,-2]]],r:[[0,[0,0,0]],[.3,[8,0,0]],[.5,[-14,0,0]],[.75,[-78,0,0]],[1,[-80,0,0]]]},
 torso:R([[0,0,0,0],[.3,10,0,0],[.5,-8,4,0],[.75,0,0,0],[1,0,0,0]]),head:R([[0,0,0,0],[.3,24,0,8],[.5,4,0,10],[.75,44,14,16],[.85,34,20,16],[1,40,24,18]]),
 leg_left:{r:[[0,[0,0,0]],[.3,[38,0,0]],[.5,[20,0,0]],[.75,[-84,0,8]],[1,[-88,0,9]]],p:[[0,[0,0,0]],[.3,[0,-4,0]],[.5,[0,-6,0]],[.75,[0,-10.3,0]],[1,[0,-10.3,0]]]},
 leg_right:{r:[[0,[0,0,0]],[.3,[30,0,0]],[.5,[10,0,0]],[.75,[-86,0,-10]],[1,[-90,0,-12]]],p:[[0,[0,0,0]],[.3,[0,-3,0]],[.5,[0,-6,0]],[.75,[0,-10.3,0]],[1,[0,-10.3,0]]]},
 shin_left:R([[0,0,0,0],[.3,-80,0,0],[.5,-105,0,0],[.75,-6,0,0],[1,-2,0,0]]),shin_right:R([[0,0,0,0],[.3,-64,0,0],[.5,-95,0,0],[.75,-4,0,0],[1,0,0,0]]),
 arm_left:R([[0,0,0,0],[.3,-20,0,20],[.5,40,0,34],[.75,166,0,-22],[1,170,0,-28]]),arm_right:R([[0,0,0,0],[.3,-14,0,-18],[.5,30,0,-34],[.75,158,0,46],[1,160,0,54]]),
 forearm_left:R([[0,0,0,0],[.5,30,0,0],[1,8,0,0]]),forearm_right:R([[0,0,0,0],[.5,20,0,0],[1,0,0,0]]),
 grave:{p:[[0,[0,0,0]],[.7,[0,0,0]],[.82,[0,0,2.5]],[1,[-1,-1,0]]],r:[[0,[0,0,0]],[.7,[0,0,0]],[.82,[6,0,4]],[1,[0,0,14]]]}},
 {flat:t=>lerp(down,t)[0]});
// cleave: reach back, haul it over the head, smash the top into the ground in front
anims.cleave=build('cleave',1.45,'once',{
 body:P([[0,0,0,0],[.18,0,-1,0],[.4,0,.5,1],[.6,0,-4.5,-2],[.82,0,-4.5,-2],[1.1,0,-.5,0],[1.45,0,0,0]]),
 torso:R([[0,0,0,0],[.18,-6,-10,0],[.4,22,0,0],[.6,-40,0,0],[.7,-37,0,0],[.82,-39,0,0],[1.1,10,0,0],[1.45,0,0,0]]),
 head:R([[0,0,0,0],[.18,10,0,0],[.4,-12,0,0],[.6,30,0,0],[.82,30,0,0],[1.1,-4,0,0],[1.45,0,0,0]]),
 leg_left:R([[0,0,0,0],[.4,8,0,4],[.6,36,0,4],[.82,36,0,4],[1.45,0,0,0]]),shin_left:R([[0,0,0,0],[.4,-10,0,0],[.6,-54,0,0],[.82,-54,0,0],[1.45,0,0,0]]),
 leg_right:R([[0,0,0,0],[.4,4,0,-4],[.6,-16,0,-6],[.82,-16,0,-6],[1.45,0,0,0]]),shin_right:R([[0,0,0,0],[.6,-30,0,0],[.82,-30,0,0],[1.45,0,0,0]])},
 {step:.025,at:[.6],hold:[[0,0],[.2,1],[1.22,1],[1.45,0]],
  grave:[[0,null],[.18,-1,28,9,6,0,9],[.3,-.5,37,8,30,0,4],[.42,0,42,2,34,0,0],[.51,0,37,-7,-28,0,0],[.6,0,11,-13,-124,0,0],[.67,0,12.5,-13,-119,0,0],[.82,0,11.5,-13,-123,0,0],[1,0,27,-10,-50,0,0],[1.14,0,41,0,22,0,3],[1.28,-1,33,9,14,0,8],[1.45,null]],
  sway:(t)=>[0,0,lerp([[0,0],[.2,-.4],[.42,.8],[.55,.9],[.6,-.3],[.75,-.5],[.95,.1],[1.45,0]],t)[0]]});
// raise_dead: both fists into the earth, strain, then tear upwards
const shk=(a,b,k)=>[...Array(10)].map((_,i)=>{const u=i/9;return[+(a+(b-a)*u).toFixed(4),i%2?k:-k,u]});
const tremble=shk(.95,1.7,1.6);
anims.raise_dead=build('raise_dead',2.75,'once',{
 body:P([[0,0,0,0],[.45,0,1,1],[.75,0,-8,-1],[1.7,0,-8.6,-1],[2,0,1.6,1],[2.25,0,1,1],[2.75,0,0,0]]),
 torso:{r:[[0,[0,0,0]],[.45,[20,0,0]],[.75,[-54,0,0]],...tremble.map(([t,s,u])=>[t,[-54-u*5,0,s]]),[1.8,[-60,0,0]],[2,[26,0,0]],[2.25,[21,0,0]],[2.75,[0,0,0]]]},
 head:{r:[[0,[0,0,0]],[.45,[-14,0,0]],[.75,[36,0,0]],...tremble.map(([t,s,u])=>[t,[36+u*6,s*3,0]]),[1.8,[44,0,0]],[2,[22,0,0]],[2.25,[18,0,0]],[2.75,[0,0,0]]]},
 arm_left:R([[0,0,0,0],[.45,150,0,-24],[.75,104,0,6],[1.7,106,0,6],[1.8,100,0,4],[2,128,0,-46],[2.25,122,0,-42],[2.75,0,0,0]]),
 arm_right:R([[0,0,0,0],[.45,150,0,24],[.75,104,0,-6],[1.7,106,0,-6],[1.8,100,0,-4],[2,128,0,46],[2.25,122,0,42],[2.75,0,0,0]]),
 forearm_left:R([[0,0,0,0],[.45,24,0,0],[.75,10,0,0],[1.8,8,0,0],[2,18,0,0],[2.25,22,0,0],[2.75,0,0,0]]),forearm_right:R([[0,0,0,0],[.45,24,0,0],[.75,10,0,0],[1.8,8,0,0],[2,18,0,0],[2.25,22,0,0],[2.75,0,0,0]]),
 leg_left:R([[0,0,0,0],[.45,0,0,4],[.75,62,0,12],[1.75,64,0,12],[2,-4,0,7],[2.75,0,0,0]]),leg_right:R([[0,0,0,0],[.45,0,0,-4],[.75,62,0,-12],[1.75,64,0,-12],[2,-4,0,-7],[2.75,0,0,0]]),
 shin_left:R([[0,0,0,0],[.75,-112,0,0],[1.75,-116,0,0],[2,0,0,0],[2.75,0,0,0]]),shin_right:R([[0,0,0,0],[.75,-112,0,0],[1.75,-116,0,0],[2,0,0,0],[2.75,0,0,0]]),
 grave:{p:[[0,[0,0,0]],...tremble.map(([t,s,u])=>[t,[s*.25,0,0]]),[1.8,[0,0,0]],[2,[0,1.5,1]],[2.2,[0,-.5,0]],[2.75,[0,0,0]]]}},
 {at:[.75,2],sway:(t)=>[0,0,lerp([[0,0],[.45,-.3],[.75,.5],[1.1,0],[1.75,0],[2,-.6],[2.3,.4],[2.75,0]],t)[0]]});
// chain_drag: whirl the right chain overhead, fling it forward, haul it back
const spin=t=>{const u=Math.max(0,Math.min(1,(t-.35)/1.0));return Math.PI*2*(2.75*Math.pow(u,1.35))};
const W=[[0,0],[.3,0],[.55,1],[2,1],[2.4,0]];
const whip=(lag)=>t=>{const w=lerp(W,t)[0];if(!w)return null;let d;
 if(t<1.34){const a=spin(t-lag)-Math.PI*1.5;d=[Math.cos(a),lag?-.05:-.18,Math.sin(a)]}
 else{const f=lerp([[1.34,0],[1.5,1],[1.62,1],[1.8,2],[2.4,2]],t)[0],a=spin(1.34-lag)-Math.PI*1.5,from=[Math.cos(a),.2,Math.sin(a)],fwd=[.08,lag?-.3:-.2,-1],back=[-.25,-.8,-.55];
  d=f<=1?from.map((q,i)=>q*(1-f)+fwd[i]*f):fwd.map((q,i)=>q*(2-f)+back[i]*(f-1))}
 return[norm(d),w]};
anims.chain_drag=build('chain_drag',2.4,'once',{
 body:P([[0,0,0,0],[.35,0,-1,0],[1.3,0,-1,2],[1.5,0,-3,-3],[1.65,0,-3,-3],[1.85,0,-2,3],[2.4,0,0,0]]),
 torso:R([[0,0,0,0],[.35,8,-6,0],[.6,10,10,-4],[.85,6,-12,3],[1.1,12,12,-4],[1.32,20,-32,0],[1.5,-26,24,0],[1.65,-26,24,0],[1.85,18,-18,0],[2.4,0,0,0]]),
 head:R([[0,0,0,0],[.35,-6,6,0],[1.32,-8,30,0],[1.5,22,-18,0],[1.65,22,-18,0],[1.85,-10,14,0],[2.4,0,0,0]]),
 arm_right:R([[0,0,0,0],[.35,160,0,-16],[.6,168,0,-4],[.85,150,0,-22],[1.1,168,0,-4],[1.32,206,0,-24],[1.5,94,0,8],[1.65,90,0,8],[1.85,-34,0,-22],[2.4,0,0,0]]),
 forearm_right:R([[0,0,0,0],[.35,24,0,0],[1.1,24,0,0],[1.32,60,0,0],[1.5,0,0,0],[1.65,0,0,0],[1.85,80,0,0],[2.4,0,0,0]]),
 arm_left:R([[0,0,0,0],[.35,30,0,26],[1.32,62,0,20],[1.5,-40,0,30],[1.65,-40,0,30],[1.85,40,0,10],[2.4,0,0,0]]),forearm_left:R([[0,0,0,0],[.35,30,0,0],[1.5,20,0,0],[2.4,0,0,0]]),
 leg_left:R([[0,0,0,0],[.35,14,0,6],[1.3,12,0,6],[1.5,34,0,6],[1.65,34,0,6],[1.85,6,0,6],[2.4,0,0,0]]),shin_left:R([[0,0,0,0],[.35,-18,0,0],[1.5,-40,0,0],[1.65,-40,0,0],[2.4,0,0,0]]),
 leg_right:R([[0,0,0,0],[.35,-10,0,-6],[1.3,-10,0,-6],[1.5,-22,0,-6],[1.65,-22,0,-6],[1.85,18,0,-6],[2.4,0,0,0]]),shin_right:R([[0,0,0,0],[1.5,-10,0,0],[1.85,-28,0,0],[2.4,0,0,0]]),
 chain_right:{s:PAY}},
 {step:.025,at:[1.5],chain:{chain_right:whip(0),chain_right_2:whip(.06)},sway:(t,n)=>n.includes('left')?[0,0,Math.sin(t*7)*.15*lerp(W,t)[0]]:[0,0,0]});
// keys that tremble, and the same keys for both arms
const quake=(from,to,f)=>[...Array(17)].map((_,i)=>{const t=from+(to-from)*i/16;return[+t.toFixed(4),f(i%2?1:-1,i/16)]});
const both=(ks,z)=>({arm_left:R(ks.map(([t,x,o])=>[t,x,0,o])),arm_right:R(ks.map(([t,x,o])=>[t,x,0,-o]))});
const elbows=ks=>({forearm_left:R(ks.map(([t,x])=>[t,x,0,0])),forearm_right:R(ks.map(([t,x])=>[t,x,0,0]))});
// grasping_dead: claw low and strain as if gripping something under the ground, then wrench it up
anims.grasping_dead=build('grasping_dead',2.3,'once',{
 body:P([[0,0,0,0],[.45,0,-3,0],[1.36,0,-4.5,-1],[1.5,0,.5,1],[1.75,0,0,1],[2.3,0,0,0]]),
 torso:{r:[[0,[0,0,0]],[.45,[-30,0,0]],...quake(.6,1.32,(k,u)=>[-32-u*8,0,k*(1+u*2)]),[1.38,[-44,0,0]],[1.5,[20,0,0]],[1.75,[16,0,0]],[2.3,[0,0,0]]]},
 head:{r:[[0,[0,0,0]],[.45,[24,0,0]],...quake(.6,1.32,(k,u)=>[26+u*8,k*4,0]),[1.38,[36,0,0]],[1.5,[14,0,0]],[1.75,[10,0,0]],[2.3,[0,0,0]]]},
 ...both([[0,0,0],[.2,96,30],[.45,62,24],[1.32,54,18],[1.4,42,12],[1.5,152,30],[1.75,144,34],[2.3,0,0]]),
 ...elbows([[0,0],[.2,30],[.45,16],[1.32,22],[1.4,10],[1.5,62],[1.75,70],[2.3,0]]),
 gullet:{s:[[0,0],[1.4,0],[1.5,1],[1.85,0],[2.3,0]]},
 leg_left:R([[0,0,0,0],[.45,34,0,12],[1.38,42,0,14],[1.5,6,0,8],[1.75,6,0,8],[2.3,0,0,0]]),shin_left:R([[0,0,0,0],[.45,-52,0,0],[1.38,-66,0,0],[1.5,-6,0,0],[1.75,-6,0,0],[2.3,0,0,0]]),
 leg_right:R([[0,0,0,0],[.45,26,0,-12],[1.38,34,0,-14],[1.5,-6,0,-8],[1.75,-6,0,-8],[2.3,0,0,0]]),shin_right:R([[0,0,0,0],[.45,-48,0,0],[1.38,-62,0,0],[1.5,-4,0,0],[1.75,-4,0,0],[2.3,0,0,0]])},
 {at:[1.5],sway:(t)=>[0,0,lerp([[0,0],[.45,.25],[1.38,.2],[1.5,-.6],[1.8,.3],[2.3,0]],t)[0]]});
// enrage: plant the gravestone, beat it twice until it tolls, then roar
m.pose={};const knock=reach('left',[3,25,-11],[70,0,20]);m.pose=null;
const up=[168,0,8],hit=[knock[0],0,knock[1]],bend=knock[2],Z=[0,0,0];
const fist=(s,ks)=>R(ks.map(([t,v])=>[t,v[0],0,v[2]*s]));
anims.enrage=build('enrage',1.8,'once',{
 arm_left:fist(1,[[0,Z],[.42,Z],[.48,up],[.55,hit],[.62,hit],[.8,[130,0,30]],[.92,[175,0,20]],[1,[52,0,82]],[1.3,[56,0,78]],[1.42,Z],[1.8,Z]]),
 arm_right:fist(-1,[[0,Z],[.42,Z],[.6,[120,0,30]],[.72,up],[.8,hit],[.86,hit],[.92,[175,0,20]],[1,[52,0,82]],[1.3,[56,0,78]],[1.42,Z],[1.8,Z]]),
 forearm_left:R([[0,0,0,0],[.42,0,0,0],[.48,40,0,0],[.55,bend,0,0],[.62,bend,0,0],[.92,50,0,0],[1,28,0,0],[1.3,30,0,0],[1.42,0,0,0],[1.8,0,0,0]]),
 forearm_right:R([[0,0,0,0],[.42,0,0,0],[.72,40,0,0],[.8,bend,0,0],[.86,bend,0,0],[.92,50,0,0],[1,28,0,0],[1.3,30,0,0],[1.42,0,0,0],[1.8,0,0,0]]),
 torso:{r:[[0,[0,0,0]],[.36,[-10,0,0]],[.48,[2,12,0]],[.55,[-18,-10,0]],[.72,[2,-12,0]],[.8,[-18,10,0]],[.92,[-4,0,0]],[1,[22,0,0]],[1.08,[24,0,2]],[1.16,[22,0,-2]],[1.24,[24,0,2]],[1.32,[20,0,0]],[1.8,[0,0,0]]]},
 head:{r:[[0,[0,0,0]],[.48,[4,0,0]],[.55,[-10,0,0]],[.72,[6,0,0]],[.8,[-12,0,0]],[.92,[-14,0,0]],[1,[36,0,0]],[1.08,[40,8,0]],[1.16,[38,-8,0]],[1.24,[40,6,0]],[1.32,[30,0,0]],[1.8,[0,0,0]]]},
 gullet:{s:[[0,0],[.9,0],[1,1.6],[1.3,1.4],[1.45,0],[1.8,0]]},
 body:P([[0,0,0,0],[.36,0,-2,0],[.55,0,-3,0],[.72,0,-1.5,0],[.8,0,-3,0],[1,0,0,1],[1.3,0,0,1],[1.8,0,0,0]]),
 leg_left:R([[0,0,0,0],[.36,10,0,10],[1.3,10,0,12],[1.8,0,0,0]]),shin_left:R([[0,0,0,0],[.36,-24,0,0],[.92,-24,0,0],[1,-4,0,0],[1.8,0,0,0]]),
 leg_right:R([[0,0,0,0],[.36,6,0,-10],[1.3,6,0,-12],[1.8,0,0,0]]),shin_right:R([[0,0,0,0],[.36,-20,0,0],[.92,-20,0,0],[1,-4,0,0],[1.8,0,0,0]])},
 {step:.025,at:[.55,.8,1],hold:[[0,0],[.1,1],[.34,1],[.42,0],[1.42,0],[1.5,1],[1.66,1],[1.8,0]],
  grave:[[0,null],[.12,0,36,8,24,0,6],[.22,0,35,-4,-8,0,0],[.36,0,6,-12,0,0,0],[.55,0,6,-12,0,0,0],[.58,0,5,-12,-5,0,-5],[.66,0,6,-12,0,0,0],[.8,0,6,-12,0,0,0],[.83,0,5,-12,-5,0,5],[.91,0,6,-12,0,0,0],[1,0,6,-13,8,0,0],[1.4,0,6,-12,0,0,0],[1.52,0,35,-4,-8,0,0],[1.62,0,36,8,24,0,6],[1.8,null]],
  sway:(t)=>[0,0,lerp([[0,0],[.4,0],[.55,-.3],[.8,.3],[1,-.5],[1.2,.4],[1.45,-.2],[1.8,0]],t)[0]]});
// Unburdened: the gravestone leaves the model while the block display of it lies in the world
const gone={s:[[0,0]]},away=len=>({s:[[0,0],[len,0]]});
// stone_falls: the chains give, it staggers, and the stone topples off its back
anims.stone_falls=build('stone_falls',1.2,'once',{
 body:P([[0,0,0,0],[.3,0,-2,1],[.7,0,-3,2],[1,0,-.5,-2],[1.2,0,0,-1]]),
 torso:{r:[[0,[0,0,0]],[.15,[10,0,-6]],[.3,[12,0,7]],[.45,[16,0,-8]],[.6,[18,0,8]],[.75,[24,0,-4]],[1,[-18,0,0]],[1.2,[6,0,0]]]},
 head:{r:[[0,[0,0,0]],[.3,[16,8,0]],[.6,[24,-8,0]],[.75,[30,0,0]],[1,[-14,0,0]],[1.2,[10,0,0]]]},
 ...both([[0,0,0],[.3,40,30],[.75,60,44],[1,-24,20],[1.2,0,8]]),...elbows([[0,0],[.3,50],[.75,30],[1,16],[1.2,10]]),
 leg_left:R([[0,0,0,0],[.6,14,0,8],[1,22,0,8],[1.2,4,0,6]]),shin_left:R([[0,0,0,0],[.6,-24,0,0],[1,-30,0,0],[1.2,-6,0,0]]),
 leg_right:R([[0,0,0,0],[.6,-10,0,-8],[1,-14,0,-8],[1.2,0,0,-6]]),shin_right:R([[0,0,0,0],[.6,-24,0,0],[1,-20,0,0],[1.2,-6,0,0]]),
 grave:{s:[[0,1],[.99,1],[1,0],[1.2,0]]}},
 {step:.025,at:[1],hold:[[0,0],[1.2,0]],grave:[[0,null],[.45,0,24,8,-6,0,6],[.62,0,27,10,4,0,-9],[.75,0,29,12,26,0,4],[.9,0,16,18,30,0,0],[1,0,6,18,4,0,0],[1.2,0,6,18,0,0,0]],
  sway:(t)=>[0,0,lerp([[0,0],[.3,.3],[.6,-.4],[1,.5],[1.2,0]],t)[0]]});
// unburdened: upright and light on its feet, the shoulders rolled back
anims.unburdened=build('unburdened',1.4,'loop',{torso:{r:wave(1.4,a=>[8+a*3,0,0])},body:{p:wave(1.4,a=>[0,a*.6,0])},head:{r:wave(1.4,(a,c)=>[-10-a*2,c*4,0])},
 ...{arm_left:{r:wave(1.4,a=>[14+a*5,0,16])},arm_right:{r:wave(1.4,a=>[14+a*5,0,-16])},forearm_left:{r:wave(1.4,a=>[34+a*6,0,0])},forearm_right:{r:wave(1.4,a=>[34+a*6,0,0])}},
 leg_left:{r:wave(1.4,()=>[6,0,7])},shin_left:{r:wave(1.4,()=>[-14,0,0])},leg_right:{r:wave(1.4,()=>[-4,0,-7])},shin_right:{r:wave(1.4,()=>[-12,0,0])},grave:gone},
 {step:.1,sway:(t,n)=>[Math.sin(t/1.4*S+(n.includes('left')?1.5:0))*.12,0,0]});
const stride=(ph)=>({r:wave(.8,(a,c)=>[a*38*ph,0,0],12)}),knee=ph=>({r:wave(.8,(a,c)=>[-Math.max(0,c*ph)*52,0,0],12)});
anims.unburdened_walk=build('unburdened_walk',.8,'loop',{leg_left:stride(1),leg_right:stride(-1),shin_left:knee(1),shin_right:knee(-1),
 root:{p:wave(.8,a=>[0,Math.abs(a)*.9+.3,0],12)},body:{r:wave(.8,a=>[0,a*9,a*3],12)},torso:{r:wave(.8,(a,c)=>[-9+Math.abs(c)*3,-a*8,0],12)},head:{r:wave(.8,(a,c)=>[10,0,-a*3],12)},
 arm_left:{r:wave(.8,a=>[-a*48+8,0,10],12)},arm_right:{r:wave(.8,a=>[a*48+8,0,-10],12)},forearm_left:{r:wave(.8,a=>[46-a*14,0,0],12)},forearm_right:{r:wave(.8,a=>[46+a*14,0,0],12)},grave:gone},
 {sway:(t,n)=>[0,0,Math.sin(t/.8*S-(n.includes('left')?0:Math.PI))*.4]});
// unburdened_cleave: both fists over the head and down, timed like the cleave
anims.unburdened_cleave=build('unburdened_cleave',1.45,'once',{
 body:P([[0,0,0,0],[.18,0,-1,0],[.4,0,1,1],[.6,0,-4.5,-2],[.82,0,-4.5,-2],[1.1,0,-.5,0],[1.45,0,0,0]]),
 torso:R([[0,0,0,0],[.18,0,-10,0],[.42,30,0,0],[.6,-42,0,0],[.7,-38,0,0],[.82,-40,0,0],[1.1,8,0,0],[1.45,0,0,0]]),
 head:R([[0,0,0,0],[.4,-18,0,0],[.6,32,0,0],[.82,30,0,0],[1.45,0,0,0]]),
 ...both([[0,0,0],[.18,90,26],[.42,186,12],[.5,192,8],[.6,66,2],[.82,62,4],[1.1,26,12],[1.45,0,0]]),
 ...elbows([[0,0],[.18,40],[.42,50],[.6,8],[.82,12],[1.45,0]]),
 leg_left:R([[0,0,0,0],[.4,8,0,4],[.6,36,0,4],[.82,36,0,4],[1.45,0,0,0]]),shin_left:R([[0,0,0,0],[.4,-10,0,0],[.6,-54,0,0],[.82,-54,0,0],[1.45,0,0,0]]),
 leg_right:R([[0,0,0,0],[.4,4,0,-4],[.6,-16,0,-6],[.82,-16,0,-6],[1.45,0,0,0]]),shin_right:R([[0,0,0,0],[.6,-30,0,0],[.82,-30,0,0],[1.45,0,0,0]]),
 grave:away(1.45)},
 {step:.025,at:[.6],sway:(t)=>[0,0,lerp([[0,0],[.42,.6],[.6,-.4],[.95,.1],[1.45,0]],t)[0]]});
// stone_lift: its back to the fight, it stoops, grips the stone behind and heaves it up
const strain=shk(.5,1.3,3);
anims.stone_lift=build('stone_lift',1.5,'once',{
 body:P([[0,0,0,0],[.4,0,-6,-1],[1,0,-5,-1],[1.35,0,0,0],[1.5,0,-1,0]]),
 torso:{r:[[0,[6,0,0]],[.35,[-46,0,0]],...strain.map(([t,s,u])=>[t,[-46+u*26,0,s]]),[1.4,[2,0,0]],[1.5,[-6,0,0]]]},
 head:{r:[[0,[0,0,0]],[.35,[26,0,0]],[.9,[34,0,0]],[1.35,[8,0,0]],[1.5,[0,0,0]]]},
 ...both([[0,0,0],[.35,-46,26],[.8,-52,24],[1.2,-34,30],[1.5,0,6]]),...elbows([[0,0],[.35,26],[.8,44],[1.2,60],[1.5,10]]),
 leg_left:R([[0,0,0,0],[.4,40,0,12],[1,34,0,12],[1.5,4,0,6]]),shin_left:R([[0,0,0,0],[.4,-70,0,0],[1,-60,0,0],[1.5,-8,0,0]]),
 leg_right:R([[0,0,0,0],[.4,34,0,-12],[1,28,0,-12],[1.5,0,0,-6]]),shin_right:R([[0,0,0,0],[.4,-66,0,0],[1,-54,0,0],[1.5,-6,0,0]]),
 grave:away(1.5)},
 {step:.025,sway:(t)=>[0,0,lerp([[0,0],[.35,.2],[.8,-.3],[1.2,.3],[1.5,0]],t)[0]]});
// make loops and one-shots end exactly on their first pose (equivalent angles)
for(const[k,A]of Object.entries(anims)){if(k=='death'||k=='stone_falls'||k=='stone_lift')continue;for(const ch of Object.values(A.keys))for(const[c,ks]of Object.entries(ch)){if(c=='s')continue;const a=ks[0][1],z=ks.at(-1)[1];
 if(c=='r'&&z.some((v,i)=>Math.abs(v-a[i])>1)){const t=ks.at(-1)[0];ks[ks.length-1]=[+(t-.001).toFixed(4),z];ks.push([t,a])}else ks[ks.length-1]=[ks.at(-1)[0],a]}}
for(const A of Object.values(anims))for(const b of['gullet'])A.keys[b]||={s:[[0,0],[A.length,0]]};
m.anims=anims;
for(const k of Object.keys(anims)){const A=anims[k];let lo=1e9,at=0,end;for(let i=0;i<=40;i++){const t=A.length*i/40;m.pose=m.sample(k,t);const y=m.bounds()[1][0];if(y<lo){lo=y;at=t}if(i==40)end=m.bounds()}console.log(k,'minY',lo,'at',at.toFixed(2),k=='death'?JSON.stringify(end):'')}m.pose=null;
finish(m,{box:[11.5,37.4],strikes:{cleave:.6,stone_falls:1,stone_lift:1.5,unburdened_cleave:.6,raise_dead:2,chain_drag:1.5,grasping_dead:1.5,enrage:1},cy:21,scale:7.6,frameScale:3.6});
