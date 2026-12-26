// Sheets of the drafts for the eclipse beast. node morwenna_beast_sheet.mjs <dir> [overview|a|b|c...] draws the first round,
// with [essence_overview|1|2|3...] the second, with [beast2_overview|a2|b2|c2...] the third,
// with [beast4_overview|h1|h2|h3...] the fourth, with beast5 the fifth, with [beast6_overview|beast6_a|beast6_b|beast6_c...] the sixth.
// Flat views, so sizes are true. The burning outline is drawn as the game could draw it: every box of the black body once
// more, a little larger, inside out and at full light, so that only what stands out behind the body is seen.
import fs from'node:fs';
import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{Model,stone}from'../../../mob-affixes/art/scripts/kit.mjs';
import{build}from'./morwenna.mjs';import{RIM,stalker,mourner,leaper,slash}from'./morwenna_beast_ideas.mjs';
import{vessel,wound,cut}from'./morwenna_essence_ideas.mjs';import{stalker2,mourner2,leaper2}from'./morwenna_beast2_ideas.mjs';import{unveiled,gate}from'./morwenna_beast4_ideas.mjs';import{woman}from'./morwenna_beast6_ideas.mjs';
const RIMSIZE=.6,Q=2,RAD=Math.PI/180;
const hash=(x,y,s=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+s;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const turn=(a,p)=>{const[x,y,z]=p,c=Math.cos(a[1]*RAD),s=Math.sin(a[1]*RAD),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*RAD),S=Math.sin(a[0]*RAD);return[X,C*y-S*Z,S*y+C*Z]};
const block=(u,v,n)=>{const e=((u%16)+16)%16<.7||((v%16)+16)%16<.7;return n*(e?.86:1)};
const BG={day:{at:(u,v)=>v<0?[70,70,76].map(c=>c*(.94+hash(u/2,v/2)*.12)):[126-v*.16,136-v*.14,152-v*.1],lit:1.15},
 night:{at:(u,v)=>v<0?[14,12,17].map(c=>c*(.9+hash(u/2,v/2)*.2)):[17,16,25],lit:.26},
 // only the outline: everything black before a pale ground
 ink:{at:()=>[206,200,194],lit:1,ink:[14,12,14]},
 nether:{at:(u,v)=>{const n=hash(Math.floor(u/3),Math.floor(v/3),7)*.6+hash(Math.floor(u/9),Math.floor(v/9),8)*.4;if(v<0){const k=.7+n*.6;return[58*k,24*k,25*k]}return[52+n*10-v*.1,16+n*4,18+n*4]},lit:.5}};
function draw(W,H,items,{yaw=180,pitch=7,scale=5,base=H-40,env='day'}){const E=BG[env],w=W*Q,h=H*Q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*Q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(E.at((x/Q-W/2)/scale,(base-y/Q)/scale),(y*w+x)*3);const L=[.35,.8,.5],ln=Math.hypot(...L);
 const tri=(s,U,shade)=>{for(const t of[[0,1,2],[0,2,3]]){const[a,b,c]=t.map(i=>s[i]),[ua,ub,uc]=t.map(i=>U[i]),D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
  for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
   const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k]||e0*a[3]+e1*b[3]+e2*c[3]<-.05||e0*a[4]+e1*b[4]+e2*c[4]<0)continue;
   const v=shade(e0*ua[0]+e1*ub[0]+e2*uc[0],e0*ua[1]+e1*ub[1]+e2*uc[1]);if(!v)continue;z[k]=d;im.set(E.ink??v,k*3)}}};
 for(const{m,x:ox=0,anim,k:K=1}of items){const far=m.cut??1e9;m.pose=anim?m.sample(anim,0):null;const pr=v=>{const r=turn([pitch,yaw],K==1?v:v.map(t=>t*K));return[(ox+r[0])*scale*Q+w/2,gy-r[1]*scale*Q,r[2],v[1],far-v[2]]},cs=m.bones.flatMap(b=>b.cubes);
  m.quads().forEach(({p,n,uv},i)=>{const nv=turn([pitch,yaw],n),li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*E.lit,U=[[0,0],[1,0],[1,1],[0,1]];
   tri(p.map(pr),U,(a,b)=>{const o=((uv[1]+Math.min(uv[3]-1,Math.floor(b*uv[3])))*m.tw+uv[0]+Math.min(uv[2]-1,Math.floor(a*uv[2])))*4;if(m.tex[o+3]<128)return null;const G=m.glow[o+3]/255;return[0,1,2].map(j=>m.tex[o+j]*(li*(1-G)+G*1.05))});
   const c=cs[Math.floor(i/6)];if(!c.rim||(c.rim==2&&i%6>3))return;
   // the same face pushed out along all three axes of its box, wound the other way round
   const q=(Math.floor(i/6)*6),all=m._q??(m._q=m.quads()),mid=[0,1,2].map(j=>(all[q].p.reduce((t,v)=>t+v[j],0)+all[q+3].p.reduce((t,v)=>t+v[j],0))/8),ax=[all[q],all[q+1],all[q+4]].map(f=>{const l=Math.hypot(...f.n);return f.n.map(v=>v/l)});
   const big=p.map(v=>{const d=v.map((t,j)=>t-mid[j]);return v.map((t,j)=>t+ax.reduce((s,a)=>s+a[j]*Math.sign(d[0]*a[0]+d[1]*a[1]+d[2]*a[2])*RIMSIZE,0))});
   const e=(a,b)=>Math.hypot(...a.map((t,j)=>t-b[j])),lu=e(big[0],big[1]),lv=e(big[1],big[2]);
   tri([big[1],big[0],big[3],big[2]].map(pr),[U[1],U[0],U[3],U[2]],(a,b)=>{const g=hash(Math.floor(a*lu/1.5),Math.floor(b*lv/1.5),i);if(m.faint)return g>.62?RIM[3]:g>.5?RIM[2]:null;return RIM[g>.86?0:g>.5?1:g>.14?2:3]})});m.pose=null}
 const o=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<Q;a++)for(let b=0;b<Q;b++)s+=im[((y*Q+a)*w+x*Q+b)*3+i];o[k+i]=s/(Q*Q)}o[k+3]=255}return{w:W,h:H,b:o}}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 Z:7,1,2,4,7 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 -:0,0,7,0,0 ,:0,0,0,2,4'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
function text({w:W,b:o},s,x,y,size=5,col=[244,240,230]){s=s.toUpperCase();const L=s.length*4*size;if(x=='mid')x=Math.round((W-L)/2);if(x<0||x+L>W+size)throw Error('text cut off: '+s);
 for(let j=-size;j<6*size;j++)for(let i=-size;i<L;i++){const k=((y+j)*W+x+i)*4;if(x+i>=0&&x+i<W&&y+j>=0)for(let c=0;c<3;c++)o[k+c]*=.35}
 for(const ch of s){(FONT[ch]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++)o.set([...col,255],((y+j*size+a)*W+x+i*size+b)*4)});x+=4*size}}
/** Puts pictures on one sheet, each at its place. */
function compose(file,W,H,cells){const o=new Uint8ClampedArray(W*H*4);for(let i=0;i<o.length;i+=4)o.set([24,22,28,255],i);for(const[c,x,y]of cells)for(let j=0;j<c.h;j++)o.set(c.b.subarray(j*c.w*4,(j+1)*c.w*4),((y+j)*W+x)*4);fs.writeFileSync(file,png(W,H,o))}
const P=(()=>{const m=new Model('player',64,64,1),s=stone([186,148,120],[170,132,108]),t=stone([74,128,140],[60,110,124]),l=stone([64,70,120],[52,56,100]);m.bone('root',null,[0,0,0]);const c=(f,z,a)=>m.cube('root',f.map(v=>v*.9),z,a);
 c([-4,0,-2],[4,11,4],l);c([0,0,-2],[4,11,4],l);c([-4,11,-2],[8,11,4],t);c([-8,11,-2],[4,11,4],t);c([4,11,-2],[4,11,4],t);c([-4,22,-4],[8,8,8],s);return m.pack()})();
const dir=process.argv[2]+'/',only=process.argv.slice(3),FIRST=['overview','a','b','c'],want=n=>only.length?only.includes(n):FIRST.includes(n);
const D={a:['A - THE STALKER',stalker,'LONG AND LOW ON FOUR LIMBS'],b:['B - THE MOURNER',mourner,'UPRIGHT, STOOPED, HUGE HANDS'],c:['C - THE LEAPER',leaper,'TWO LEGS, SICKLE ARMS, THE ECLIPSE AS ITS HEAD']};
const size=m=>{const b=m.bounds(),f=i=>((b[i][1]-Math.max(i==1?0:-1e9,b[i][0]))/16).toFixed(1);return`${f(1)} BLOCKS TALL, ${f(0)} WIDE, ${f(2)} LONG`};
const made={};const get=(n,p)=>made[n+p]??(made[n+p]=D[n][1](p));
for(const n of['a','b','c'])if(want(n)||want('overview'))for(const p of['rest','swipe']){const m=get(n,p);console.log(n,p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rim',m.bones[0].cubes.filter(c=>c.rim).length,'rows',m.used)}
const across=(yaw,p)=>Math.cos(yaw*RAD)*p[0]+Math.sin(yaw*RAD)*p[2];
/** The thing in the middle of the picture, whatever side it is seen from, with a player on the left of it. */
const span=(m,yaw)=>{const X=m.quads().flatMap(q=>q.p.map(p=>across(yaw,p)));return[X.reduce((a,b)=>Math.min(a,b)),X.reduce((a,b)=>Math.max(a,b))]};
const cell=(W,H,label,m,o,{extra=[],gap=12,lab=5}={})=>{const all=[m,...extra].map(e=>span(e,o.yaw)),s=[Math.min(...all.map(a=>a[0])),Math.max(...all.map(a=>a[1]))],left=s[0]-(gap+15),x=-(left+s[1])/2,top=m.bounds()[1][1]*Math.cos(o.pitch*RAD)+Math.max(0,m.bounds()[2][1])*Math.sin(o.pitch*RAD),fit=Math.min(W/(s[1]-left+6),label&&/^(essence|beast2|beast4|beast6)/.test(m.id)&&o.base>100?(o.base-56)/top:99);if(o.scale>fit){console.log('smaller',label,fit.toFixed(2));o={...o,scale:fit}}const it=[{m,x},...extra.map(e=>({m:e,x}))];if(gap!=null)it.push({m:P,x:s[0]+x-gap-7});const c=draw(W,H,it,o);if(label)text(c,label,16,16,lab);return c};
for(const n of['a','b','c'])if(want(n)){const m=get(n,'rest'),s=get(n,'swipe'),sl=slash(s.slash),W=960,[H,A]={a:[520,620],b:[680,760],c:[610,760]}[n],N=720,o={scale:5.6,base:H-70,pitch:7},low={...o,yaw:205,base:N-90};
 const title=draw(W*3,120,[],{base:-1e6,env:'night',scale:1});text(title,`${D[n][0]} - ${D[n][2]}`,24,18,8);text(title,`${size(m)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 compose(`${dir}beast_${n}.png`,W*3,120+H+A+N+20,[[title,0,0],
  [cell(W,H,'FRONT',m,{...o,yaw:180}),0,120],[cell(W,H,'SIDE',m,{...o,yaw:270}),W,120],[cell(W,H,'BACK',m,{...o,yaw:0}),W*2,120],
  [cell(W,A,'THREE QUARTER',m,{...o,base:A-90,yaw:218,pitch:11}),0,130+H],[cell(W*2,A,'ATTACK - SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:24,scale:6,base:A-185},{extra:[sl],gap:10}),W,130+H],
  [cell(W,N,'NIGHT',m,{...low,env:'night'}),0,140+H+A],[cell(W,N,'NETHER',m,{...low,env:'nether'}),W,140+H+A],
  [draw2(m,s,sl,W,N),W*2,140+H+A]])}
function draw2(m,s,sl,W,H){const c=draw(W,H,[],{base:-1e6,env:'night'}),hh=(H-20)/2;const put=(d,x,y)=>{for(let j=0;j<d.h;j++)c.b.set(d.b.subarray(j*d.w*4,(j+1)*d.w*4),((y+j)*W+x)*4)};
 // one block 30 blocks away is about 26 pixels on a full HD screen
 put(cell(W/2-5,hh,'30 BLOCKS',m,{yaw:200,scale:1.6,base:hh-90,pitch:4},{lab:5}),0,0);put(cell(W/2-5,hh,'30, NIGHT',m,{yaw:200,scale:1.6,base:hh-90,pitch:4,env:'night'}),W/2+5,0);
 put(cell(W/2-5,hh,'SWIPE SIDE',s,{yaw:270,scale:2.6,base:hh-60,pitch:5},{extra:[sl],lab:5}),0,hh+20);put(cell(W/2-5,hh,'SWIPE TOP',s,{yaw:180,scale:1.8,base:hh-172,pitch:75},{extra:[sl],lab:5}),W/2+5,hh+20);return c}
if(want('overview')){const M=build(),W=3000,H=960,row=env=>{const yaw=208,gap=16,it=[],s=6;let x=0;const put=(m,anim,w)=>{const a=anim?[-56,60]:span(m,yaw);it.push({m,x:x-a[0],anim});const c=x+(a[1]-a[0])/2;x+=a[1]-a[0]+gap;return c};
  const mids=[['MORWENNA',put(M,'idle')],['PLAYER',put(P)],...['a','b','c'].map(n=>[D[n][0],put(get(n,'rest'))])];const tot=x-gap;it.forEach(i=>i.x-=tot/2);const c=draw(W,H,it,{yaw,pitch:7,scale:s,base:H-140,env});if(tot*s>W-40)throw Error('too wide '+tot*s);
  for(const[l,p]of mids){const X=W/2+(p-tot/2)*s;text(c,l,Math.round(X-l.length*12),H-60,6)}text(c,env=='day'?'DAY':'NIGHT',24,24,8);return c};
 const title=draw(W,120,[],{base:-1e6,env:'night',scale:1});text(title,'MORWENNA - THE ECLIPSE BEAST, THREE DRAFTS AT ONE SCALE',24,36,9);
 compose(dir+'beast_overview.png',W,120+H*2+10,[[title,0,0],[row('day'),0,120],[row('night'),0,130+H]])}

// ---- the second round: one idea, three ways to suggest a body
const E={1:['1 - THE VESSEL',vessel,'PLATES THAT FLOAT ROUND A CORE'],2:['2 - THE WOUND',wound,'DENSE HEAD, CHEST AND FOREARMS, THE REST TEARS AWAY'],3:['3 - THE CUT',cut,'SLICES HELD IN LINE BY LIGHT']},had={},ess=(n,p)=>had[n+p]??(had[n+p]=E[n][1](p));
const put=(c,d,x,y)=>{for(let j=0;j<d.h;j++)c.b.set(d.b.subarray(j*d.w*4,(j+1)*d.w*4),((y+j)*c.w+x)*4)};
/** A small picture at the true size of 30 blocks away, on a full HD screen. */
const far=(W,H,label,m,env,extra=[])=>cell(W,H,label,m,{yaw:205,scale:1.6,base:H-50,pitch:4,env},{lab:4,extra});
for(const n of['1','2','3'])if(want(n)){const r=ess(n,'rest'),s=ess(n,'swipe'),w=ess(n,'weak'),u=ess(n,'run'),sl=slash(s.slash);for(const[p,m]of[['rest',r],['swipe',s],['weak',w],['run',u]])console.log(n,p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rows',m.used);
 const W=720,H=760,o={scale:9.4,base:H-70,pitch:6},title=draw(W*4,120,[],{base:-1e6,env:'night',scale:1});text(title,`${E[n][0]} - ${E[n][2]}`,24,18,8);text(title,`${size(r)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 const jaw=(yaw,env,label)=>{const c=draw(W,H,[{m:r,x:-across(yaw,r.head)}],{yaw,pitch:0,scale:24,base:H*.44+r.head[1]*24,env});text(c,label,16,16,5);return c};
 const small=draw(W,H,[],{base:-1e6,env:'night'}),hw=W/2-4,hh=Math.floor((H-16)/3);[['30 BLOCKS',r,'day'],['RUNNING',u,'day'],['NIGHT',r,'night'],['NIGHT, RUN',u,'night'],['NETHER',r,'nether'],['SWIPE',s,'nether',[sl]]].forEach(([l,m,env,x],i)=>put(small,far(hw,hh,l,m,env,x),(i%2)*(hw+8),(i>>1)*(hh+8)));
 compose(`${dir}essence_${n}.png`,W*4,120+H*3+20,[[title,0,0],[cell(W,H,'FRONT',r,{...o,yaw:180}),0,120],[cell(W,H,'SIDE',r,{...o,yaw:270}),W,120],[cell(W,H,'BACK',r,{...o,yaw:0}),W*2,120],[cell(W,H,'THREE QUARTER',r,{...o,yaw:215,pitch:10}),W*3,120],
  [jaw(200,'day','THE JAW'),0,130+H],[jaw(255,'nether','THE JAW, SIDE'),W,130+H],[cell(W*2,H,'SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:20,scale:8.4,base:H-190},{extra:[sl]}),W*2,130+H],
  [cell(W,H,'WEAK STATE',w,{...o,yaw:210,pitch:10}),0,140+H*2],[cell(W,H,'NIGHT',r,{...o,yaw:205,env:'night'}),W,140+H*2],[cell(W,H,'NETHER',r,{...o,yaw:205,env:'nether'}),W*2,140+H*2],[small,W*3,140+H*2]])}
if(want('essence_overview')){const M=build(),W=2800,H=1000,row=env=>{const yaw=205,s=6.6,gap=26,it=[],mids=[];let x=0;for(const[l,m,anim]of[['MORWENNA',M,'idle'],['PLAYER',P],...['1','2','3'].map(n=>[E[n][0],ess(n,'rest')])]){const a=anim?[-56,60]:span(m,yaw);it.push({m,x:x-a[0],anim});mids.push([l,x+(a[1]-a[0])/2]);x+=a[1]-a[0]+gap}
  const tot=x-gap;it.forEach(i=>i.x-=tot/2);if(tot*s>W-40)throw Error('too wide '+tot*s);const c=draw(W,H,it,{yaw,pitch:7,scale:s,base:H-140,env});for(const[l,p]of mids)text(c,l,Math.round(W/2+(p-tot/2)*s-l.length*12),H-60,6);text(c,env.toUpperCase(),24,24,8);return c};
 const title=draw(W,120,[],{base:-1e6,env:'night',scale:1});text(title,'THE ECLIPSE ESSENCE - ONE IDEA, THREE WAYS TO SUGGEST A BODY',24,36,9);compose(dir+'essence_overview.png',W,120+H*3+20,[[title,0,0],[row('day'),0,120],[row('night'),0,130+H],[row('nether'),0,140+H*2]])}

// ---- the third round: the bodies of the first without their bones. In the weak state the burning outline breaks up
const B2={a:['A - THE STALKER',stalker2,'LONG AND LOW, THE SUN IS ITS FRILL'],b:['B - THE MOURNER',mourner2,'STOOPED, HUGE HANDS, THE SUN IN ITS BREAST'],c:['C - THE LEAPER',leaper2,'TWO LEGS, SICKLE ARMS, THE SUN IS ITS HEAD']},kept={},two=(n,p)=>kept[n+p]??(kept[n+p]=Object.assign(B2[n][1](p),{faint:p=='weak'}));
for(const n of['a','b','c'])if(want(n+'2')){const r=two(n,'rest'),s=two(n,'swipe'),w=two(n,'weak'),sl=slash(s.slash);for(const[p,m]of[['rest',r],['swipe',s],['weak',w]])console.log(n+'2',p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rim',m.bones[0].cubes.filter(c=>c.rim).length,'rows',m.used);
 const W=900,H=760,o={scale:7,base:H-100,pitch:7},title=draw(W*4,120,[],{base:-1e6,env:'night',scale:1});text(title,`${B2[n][0]} - ${B2[n][2]}`,24,18,8);text(title,`${size(r)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 const head=(yaw,env,label,k=17,pitch=4)=>{const f=turn([pitch,yaw],r.face),c=draw(W,H,[{m:r,x:-f[0]}],{yaw,pitch,scale:k,base:H*.5+f[1]*k,env});text(c,label,16,16,5);return c};
 const small=draw(W,H,[],{base:-1e6,env:'night'}),hw=W/2-4,hh=Math.floor((H-16)/3);[['30 BLOCKS',r,'day'],['SWIPE',s,'day',[sl]],['30, NIGHT',r,'night'],['SWIPE',s,'night',[sl]],['30, NETHER',r,'nether'],['SWIPE',s,'nether',[sl]]].forEach(([l,m,env,x],i)=>put(small,far(hw,hh,l,m,env,x),(i%2)*(hw+8),(i>>1)*(hh+8)));
 compose(`${dir}beast2_${n}.png`,W*4,120+H*3+20,[[title,0,0],[cell(W,H,'FRONT',r,{...o,yaw:180}),0,120],[cell(W,H,'SIDE',r,{...o,yaw:270}),W,120],[cell(W,H,'BACK',r,{...o,yaw:0}),W*2,120],[cell(W,H,'THREE QUARTER',r,{...o,yaw:218,pitch:11}),W*3,120],
  [head(196,'day','HEAD'),0,130+H],[head(245,'nether','HEAD, SIDE'),W,130+H],[cell(W*2,H,'SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:22,scale:6.4,base:H-200},{extra:[sl]}),W*2,130+H],
  [cell(W,H,'WEAK STATE',w,{...o,yaw:212,pitch:14,base:H-150}),0,140+H*2],[cell(W,H,'NIGHT',r,{...o,yaw:205,env:'night'}),W,140+H*2],[cell(W,H,'NETHER',r,{...o,yaw:205,env:'nether'}),W*2,140+H*2],[small,W*3,140+H*2]])}
if(want('beast2_overview')){const M=build(),yaw=208,s=5.6,H=940,it=[],mids=[];let x=0;const go=(l,m,{anim,k=1,gap=18}={})=>{const a=(anim?[-56,60]:span(m,yaw)).map(v=>v*k);it.push({m,x:x-a[0],anim,k});if(l)mids.push([l,x+(a[1]-a[0])/2,k]);x+=a[1]-a[0]+gap};
 go('MORWENNA',M,{anim:'idle'});go('PLAYER',P,{gap:26});for(const n of['a','b','c']){go(B2[n][0],two(n,'rest'),{gap:8});go('BEFORE',get(n,'rest'),{k:.45,gap:30})}const tot=x-30;it.forEach(i=>i.x-=tot/2);const W=Math.ceil(tot*s)+80;
 const row=env=>{const c=draw(W,H,it,{yaw,pitch:7,scale:s,base:H-150,env});for(const[l,p,k]of mids){const z=k<1?4:6;text(c,l,Math.round(W/2+(p-tot/2)*s-l.length*2*z),H-(k<1?90:60),z)}text(c,env.toUpperCase(),24,24,8);return c},title=draw(W,120,[],{base:-1e6,env:'night',scale:1});text(title,'THE ECLIPSE BEAST WITHOUT BONES - SMALL BESIDE EACH - THE FIRST ROUND',24,36,9);
 compose(dir+'beast2_overview.png',W,120+H*3+20,[[title,0,0],[row('day'),0,120],[row('night'),0,130+H],[row('nether'),0,140+H*2]])}

// ---- the fourth round: the leaper's body with her own face, and three ways for its jaw to open
const B4={1:['1 - THE SEAM','HER FACE IS WHOLE UNTIL IT TEARS'],2:['2 - THE GAPE','THE JAW ALWAYS HANGS, THE SUN IS IN ITS THROAT'],3:['3 - THE CRESCENT','THE JAW IS A SICKLE MOON UNDER HER FACE']},all4={},four=(n,p,open)=>all4[n+p+open]??(all4[n+p+open]=Object.assign(unveiled(+n,p,open),{faint:p=='weak',cut:p=='dash'?27:undefined}));
for(const n of['1','2','3'])if(want('h'+n)){const r=four(n,'rest',0),a=four(n,'rest',1),s=four(n,'swipe',1),u=four(n,'upper',1),d=four(n,'dash',1),w=four(n,'weak',.5);for(const[p,m]of Object.entries({rest:r,open:a,swipe:s,upper:u,dash:d,weak:w}))console.log('h'+n,p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rim',m.bones[0].cubes.filter(c=>c.rim).length,'rows',m.used);
 const W=900,H=760,o={scale:7.4,base:H-90,pitch:6},title=draw(W*4,120,[],{base:-1e6,env:'night',scale:1});text(title,`${B4[n][0]} - ${B4[n][1]}`,24,18,8);text(title,`${size(r)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 const at=(m,w,h,yaw,env,label,k,pitch=0,lift=.46,lab=5)=>{const f=turn([pitch,yaw],m.face),c=draw(w,h,[{m,x:-f[0]}],{yaw,pitch,scale:k,base:h*lift+f[1]*k,env});text(c,label,14,14,lab);return c};
 const small=draw(W,H,[],{base:-1e6,env:'night'}),hw=W/2-4,hh=Math.floor((H-16)/3);['day','night','nether'].forEach((env,i)=>{put(small,far(hw,hh,'30 BLOCKS',i==1?r:a,env),0,i*(hh+8));put(small,at(i==1?r:a,hw,hh,200,env,'8 BLOCKS',6,3,.45,4),hw+8,i*(hh+8))});
 const F=600,G=700;compose(`${dir}beast4_${n}.png`,W*4,120+G*1+H*3+30,[[title,0,0],...[[r,'day','RESTING'],[a,'day','OPEN']].flatMap(([m,env,l],i)=>[[180,'FRONT'],[222,'THREE QUARTER'],[270,'SIDE']].map(([yaw,v],j)=>[at(m,F,G,yaw,env,`${l}, ${v}`,19),(i*3+j)*F,120])),
  [cell(W,H,'FRONT',r,{...o,yaw:180}),0,130+G],[cell(W,H,'SIDE',r,{...o,yaw:270}),W,130+G],[cell(W,H,'BACK',r,{...o,yaw:0}),W*2,130+G],[cell(W,H,'THREE QUARTER',a,{...o,yaw:216,pitch:10}),W*3,130+G],
  [cell(W*2,H,'SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:20,base:H-190},{extra:[slash(s.slash)]}),0,140+G+H],[cell(W,H,'UPPERCUT OUT OF THE POOL',u,{...o,yaw:222,pitch:14,base:H-130},{extra:[slash(u.slash),gate('pool')]}),W*2,140+G+H],[cell(W,H,'DASH OUT OF THE PORTAL',d,{...o,yaw:218,pitch:20,base:H-150},{extra:[slash(d.slash),gate('portal')]}),W*3,140+G+H],
  [cell(W,H,'WEAK STATE',w,{...o,yaw:212,pitch:14,base:H-130}),0,150+G+H*2],[cell(W,H,'NIGHT',r,{...o,yaw:205,env:'night'}),W,150+G+H*2],[cell(W,H,'NETHER',a,{...o,yaw:205,env:'nether'}),W*2,150+G+H*2],[small,W*3,150+G+H*2]])}
if(want('beast4_overview')){const M=build(),yaw=205,s=6.1,H=980,row=(env,open,label)=>{const it=[],mids=[];let x=0;for(const[l,m,anim]of[['BRIDE',M,'idle'],['PLAYER',P],...['1','2','3'].map(n=>[B4[n][0],four(n,'rest',open)])]){const a=anim?[-56,60]:span(m,yaw);it.push({m,x:x-a[0],anim});mids.push([l,x+(a[1]-a[0])/2]);x+=a[1]-a[0]+30}const tot=x-30;it.forEach(i=>i.x-=tot/2);const W=3000;if(tot*s>W-40)throw Error('too wide '+tot*s);
 const c=draw(W,H,it,{yaw,pitch:6,scale:s,base:H-140,env});for(const[l,p]of mids)text(c,l,Math.round(W/2+(p-tot/2)*s-l.length*12),H-60,6);text(c,label,24,24,7);return c},title=draw(3000,120,[],{base:-1e6,env:'night',scale:1});text(title,'MORWENNA UNCHAINED - ONE BODY, THREE JAWS UNDER HER FACE',24,36,9);
 compose(dir+'beast4_overview.png',3000,120+H*3+20,[[title,0,0],[row('day',0,'DAY, RESTING'),0,120],[row('night',0,'NIGHT, RESTING'),0,130+H],[row('nether',1,'NETHER, JAWS OPEN'),0,140+H*2]])}

// ---- the fifth round: the chosen head, its jaw in line, more cracks, a profile
if(want('beast5')){const N=(p,open,strong=1)=>Object.assign(unveiled(4,p,open,strong),{faint:p=='weak',cut:p=='dash'?27:undefined}),old=four('2','rest',0),oldOpen=four('2','rest',1),r=N('rest',0),a=N('rest',1),quiet=N('rest',0,0),s=N('swipe',1),u=N('upper',1),d=N('dash',1),w=N('weak',.4);
 for(const[p,m]of Object.entries({rest:r,open:a,swipe:s,upper:u,dash:d,weak:w}))console.log('beast5',p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rim',m.bones[0].cubes.filter(c=>c.rim).length,'rows',m.used);
 const W=900,H=760,F=600,G=700,o={scale:7.4,base:H-90,pitch:6},title=draw(W*4,120,[],{base:-1e6,env:'night',scale:1});text(title,'THE GAPE - JAW IN LINE, CRACKS OF LIGHT, HER PROFILE',24,18,8);text(title,`${size(r)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 const at=(m,w,h,yaw,env,label,k,pitch=0,lift=.5,lab=5)=>{const p=m.id=='beast4_4'?m.face:r.face,f=turn([pitch,yaw],p),c=draw(w,h,[{m,x:-f[0]}],{yaw,pitch,scale:k,base:h*lift+f[1]*k,env});text(c,label,14,14,lab);return c};
 const small=draw(W,H,[],{base:-1e6,env:'night'}),hw=W/2-4,hh=Math.floor((H-16)/3);['day','night','nether'].forEach((env,i)=>{put(small,far(hw,hh,'30 BLOCKS',i==1?r:a,env),0,i*(hh+8));put(small,at(i==1?r:a,hw,hh,200,env,'8 BLOCKS',6,3,.5,4),hw+8,i*(hh+8))});
 const V=[[180,'FRONT'],[222,'THREE QUARTER'],[270,'SIDE']],Y=130+G*2;compose(dir+'beast5.png',W*4,Y+H*3+30,[[title,0,0],...[[old,'BEFORE'],[r,'NOW']].flatMap(([m,l],i)=>V.map(([yaw,v],j)=>[at(m,F,G,yaw,'day',`${l}, ${v}`,20),(i*3+j)*F,120])),
  [at(oldOpen,F,G,270,'day','BEFORE, OPEN, SIDE',20),0,130+G],...V.map(([yaw,v],j)=>[at(a,F,G,yaw,'day',`OPEN, ${v}`,20),(j+1)*F,130+G]),[at(quiet,F,G,190,'nether','CRACKS, QUIET',20),F*4,130+G],[at(r,F,G,190,'nether','CRACKS, STRONG',20),F*5,130+G],
  [cell(W,H,'FRONT',r,{...o,yaw:180}),0,Y+10],[cell(W,H,'SIDE',r,{...o,yaw:270}),W,Y+10],[cell(W,H,'BACK',r,{...o,yaw:0}),W*2,Y+10],[cell(W,H,'THREE QUARTER',a,{...o,yaw:216,pitch:10}),W*3,Y+10],
  [cell(W*2,H,'SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:20,base:H-190},{extra:[slash(s.slash)]}),0,Y+20+H],[cell(W,H,'UPPERCUT OUT OF THE POOL',u,{...o,yaw:212,pitch:14,base:H-130},{extra:[slash(u.slash),gate('pool')]}),W*2,Y+20+H],[cell(W,H,'DASH OUT OF THE PORTAL',d,{...o,yaw:218,pitch:20,base:H-150},{extra:[slash(d.slash),gate('portal')]}),W*3,Y+20+H],
  [cell(W,H,'WEAK STATE',w,{...o,yaw:212,pitch:14,base:H-130}),0,Y+30+H*2],[cell(W,H,'NIGHT',r,{...o,yaw:205,env:'night'}),W,Y+30+H*2],[cell(W,H,'NETHER',a,{...o,yaw:205,env:'nether'}),W*2,Y+30+H*2],[small,W*3,Y+30+H*2]])}

// ---- the sixth round: the woman in the body. The gown, the hands, and both
const B6={a:['A - THE GOWN','HER WEDDING DRESS HAS BURNED INTO HER'],b:['B - THE HANDS','THE SCYTHES GREW OUT OF THE ARMS OF A WOMAN'],c:['C - GOWN AND HANDS','THE DRESS FOR THE OUTLINE, THE HANDS UP CLOSE']},all6={},six=(n,p,open)=>all6[n+p+open]??(all6[n+p+open]=Object.assign(woman(n,p,open),{faint:p=='weak',cut:p=='dash'?27:undefined}));
/** A close up of a point of the model. */
const close=(m,p,w,h,yaw,env,label,k,pitch=0,lift=.5,lab=5)=>{const f=turn([pitch,yaw],p),c=draw(w,h,[{m,x:-f[0]}],{yaw,pitch,scale:k,base:h*lift+f[1]*k,env});text(c,label,14,14,lab);return c};
for(const n of['a','b','c'])if(want('beast6_'+n)){const r=six(n,'rest',.3),a=six(n,'rest',1),s=six(n,'swipe',1),u=six(n,'upper',1),d=six(n,'dash',1),w=six(n,'weak',.5),y=six(n,'pray',.3);
 for(const[p,m]of Object.entries({rest:r,swipe:s,upper:u,dash:d,weak:w,pray:y}))console.log('beast6_'+n,p,JSON.stringify(m.bounds()),'cubes',m.bones[0].cubes.length,'rim',m.bones[0].cubes.filter(c=>c.rim).length,'rows',m.used,p=='rest'?JSON.stringify(m.count):'');
 const W=900,H=780,G=760,o={scale:7.6,base:H-80,pitch:6},title=draw(W*4,120,[],{base:-1e6,env:'night',scale:1});text(title,`${B6[n][0]} - ${B6[n][1]}`,24,18,8);text(title,`${size(r)}. PLAYER 1.8`,24,78,5,[226,150,120]);
 const hand=i=>r.hands?.[i]??r.elbow[i],Y=130+H,small=draw(W,H,[],{base:-1e6,env:'night'}),hw=W/2-4,hh=Math.floor((H-16)/3);['day','night','nether'].forEach((env,i)=>{put(small,far(hw,hh,'30 BLOCKS',r,env),0,i*(hh+8));put(small,close(r,add3(r.face,[0,-14,0]),hw,hh,205,env,'10 BLOCKS',4.6,3,.5,4),hw+8,i*(hh+8))});
 compose(`${dir}beast6_${n}.png`,W*4,Y+G+10+H*3+30,[[title,0,0],[cell(W,H,'FRONT',r,{...o,yaw:180}),0,120],[cell(W,H,'SIDE',r,{...o,yaw:270}),W,120],[cell(W,H,'BACK',r,{...o,yaw:0}),W*2,120],[cell(W,H,'THREE QUARTER',r,{...o,yaw:216,pitch:10}),W*3,120],
  [close(r,r.chest,W,G,196,'day',n=='b'?'NECK AND WAIST':'BODICE',19,4),0,Y],[close(r,hand(0),W,G,205,'day',n=='a'?'SLEEVE AND BLADE':'HAND, THE BLADE BREAKS OUT',21,8,.4),W,Y],[close(r,hand(1),W,G,190,'day',n=='a'?'THE OTHER ARM':'HAND, FUSED TO THE BLADE',21,8,.4),W*2,Y],[close(r,r.face,W/2-4,G,180,'day','MOUTH',25),W*3,Y],[close(a,r.face,W/2-4,G,214,'nether','OPEN',25),W*3+W/2+4,Y],
  [cell(W*2-8,H,'STILL - THE SCYTHES FOLDED AS IF IN PRAYER',y,{...o,scale:9,yaw:192,pitch:8,base:H-90}),0,Y+G+10],[cell(W,H,'STILL, NIGHT',y,{...o,scale:9,yaw:222,pitch:8,env:'night'}),W*2,Y+G+10],[cell(W,H,'WEAK STATE',w,{...o,yaw:212,pitch:14,base:H-130}),W*3,Y+G+10],
  [cell(W*2-8,H,'SWIPE WITH ITS SLASH',s,{...o,yaw:200,pitch:20,base:H-190},{extra:[slash(s.slash)]}),0,Y+G+20+H],[cell(W,H,'UPPERCUT OUT OF THE POOL',u,{...o,yaw:212,pitch:14,base:H-130},{extra:[slash(u.slash),gate('pool')]}),W*2,Y+G+20+H],[cell(W,H,'DASH OUT OF THE PORTAL',d,{...o,yaw:218,pitch:20,base:H-150},{extra:[slash(d.slash),gate('portal')]}),W*3,Y+G+20+H],
  [cell(W,H,'NIGHT',r,{...o,yaw:205,env:'night'}),0,Y+G+30+H*2],[cell(W,H,'NETHER',a,{...o,yaw:205,env:'nether'}),W,Y+G+30+H*2],[cell(W,H,'OUTLINE',r,{...o,yaw:205,env:'ink'}),W*2,Y+G+30+H*2],[small,W*3,Y+G+30+H*2]])}
function add3(a,b){return a.map((v,i)=>v+b[i])}
if(want('beast6_overview')){const M=build(),old=Object.assign(unveiled(4,'rest',0)),s=5.7,H=800,W=3300,row=(env,yaw,label)=>{const it=[],mids=[];let x=0;for(const[l,m,anim]of[['BRIDE',M,'idle'],['PLAYER',P],['ROUND 5',old],...['a','b','c'].map(n=>[B6[n][0],six(n,'rest',.3)])]){const a=anim?[-54,54]:span(m,yaw);it.push({m,x:x-a[0],anim});mids.push([l,x+(a[1]-a[0])/2]);x+=a[1]-a[0]+18}const tot=x-18;it.forEach(i=>i.x-=tot/2);if(tot*s>W-20)throw Error('too wide '+tot*s);
 const c=draw(W,H,it,{yaw,pitch:6,scale:s,base:H-90,env});for(const[l,p]of mids)text(c,l,Math.round(W/2+(p-tot/2)*s-l.length*10),H-40,5);text(c,label,24,24,7);return c},title=draw(W,120,[],{base:-1e6,env:'night',scale:1});text(title,'MORWENNA UNCHAINED - THE WOMAN IN THE BODY, ONE SCALE',24,36,9);
 compose(dir+'beast6_overview.png',W,120+(H+10)*5,[[title,0,0],[row('day',180,'FRONT'),0,120],[row('day',213,'THREE QUARTER'),0,130+H],[row('day',0,'BACK'),0,140+H*2],[row('ink',180,'OUTLINE, FRONT'),0,150+H*3],[row('ink',213,'OUTLINE, THREE QUARTER'),0,160+H*4]])}
