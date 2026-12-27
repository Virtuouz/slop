// Writes the models and the sheets of concept B. node sheets.mjs [1 2 3 4]
import fs from'node:fs';import{png,FACES as FACE}from'../../../../../mob-affixes/art/scripts/lib.mjs';import{scene,extent,load}from'./render.mjs';import{steve,text}from'../../../scripts/aveline_lib.mjs';import{build as today}from'../../../scripts/aveline.mjs';import{build}from'./model.mjs';import{pose,POSES}from'./poses.mjs';
const OUT='/home/dev/slop-work/scratch/avre/b/',HERE=new URL('./',import.meta.url),want=process.argv.slice(2),W_=n=>!want.length||want.includes(n);
const BG=[222,222,218],DARK=[32,32,36],S={};for(const s of[1,2,3]){const m=build(s);m.anims={};fs.writeFileSync(new URL(`aveline_b_${s}.bbmodel`,HERE),JSON.stringify(m.bbmodel()));fs.writeFileSync(new URL(`aveline_b_${s}.png`,HERE),png(m.tw,m.th,m.tex));m.pose=pose(m,POSES[s]);S[s]=m}
const man=steve(),mor=load(new URL('../../../morwenna.bbmodel',import.meta.url).pathname);
const canvas=(W,H,bg=BG)=>{const b=new Uint8ClampedArray(W*H*4);for(let i=0;i<W*H;i++)b.set([...bg,255],i*4);return b};
const put=(b,W,im,w,h,x,y)=>{for(let r=0;r<h;r++)b.set(im.subarray(r*w*4,(r+1)*w*4),((y+r)*W+x)*4)};
/** Figures on one ground line at true scale. */
const row=(items,{yaw=160,pitch=5,s=8,gap=40,foot=90,mode='day',label=4,W,H,top=30}={})=>{const it=items.map(([m,name,Y=yaw])=>({m,name,Y,e:extent(m,Y,pitch)}));const groups=[];let x=30;
 for(const i of it){const w=Math.max((i.e[1]-i.e[0])*s,(i.name?.length||0)*label*4+10);i.x=x+w/2-(i.e[0]+i.e[1])/2*s;i.c=x+w/2;x+=w+gap}
 const w=W||Math.ceil(x-gap+130),h=H||Math.ceil(Math.max(...it.map(i=>i.e[3]))*s+foot+top),dx=(w-(x-gap+30))/2,bg=mode=='night'?[13,14,20]:BG,b=canvas(w,h,bg);
 // figures seen from different sides are drawn one after another
 for(const i of it){const l=Math.max(0,Math.floor(i.x+dx+i.e[0]*s-60)),r=Math.min(w,Math.ceil(i.x+dx+i.e[1]*s+160)),im=scene(r-l,h,[{m:i.m,x:i.x+dx-l,y:h-foot}],{yaw:i.Y,pitch,scale:s,mode,bg});
  for(let y=0;y<h;y++)for(let c=0;c<r-l;c++){const k=(y*(r-l)+c)*4;if(Math.abs(im[k]-bg[0])+Math.abs(im[k+1]-bg[1])+Math.abs(im[k+2]-bg[2])>2)b.set(im.subarray(k,k+4),(y*w+l+c)*4)}
  if(i.name)text(b,w,i.name,i.c+dx,h-38,label,mode=='night'?[225,222,210]:DARK)}return{b,w,h}};
const save=(f,p)=>{const w=Math.max(...p.map(q=>q.w)),h=p.reduce((n,q)=>n+q.h,0),b=canvas(w,h);let y=0;for(const q of p){if(q.w<w){const bg=[...q.b.subarray(0,3)];for(let r=0;r<q.h;r++)for(let c=0;c<w;c++)b.set([...bg,255],((y+r)*w+c)*4)}put(b,w,q.b,q.w,q.h,(w-q.w)>>1,y);y+=q.h}fs.writeFileSync(OUT+f,png(w,h,b));console.log(f,w,h)};
const N=['','STAGE 1','STAGE 2','STAGE 3'];
if(W_('1'))save('1-stages.png',[row([[man,'PLAYER'],[S[1],N[1]],[S[2],N[2]],[S[3],N[3]]],{s:9})]);
/** A square close-up round a point of a bone. */
const close=(m,bone,p,yaw,s,w,h,name,pitch=2)=>{const M=m.matrix(m.bones.find(b=>b.name==bone)),q=[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]),a=yaw*Math.PI/180,P=pitch*Math.PI/180,X=Math.cos(a)*q[0]+Math.sin(a)*q[2],Z=-Math.sin(a)*q[0]+Math.cos(a)*q[2],Y=Math.cos(P)*q[1]-Math.sin(P)*Z;
 const b=scene(w,h,[{m,x:w/2-X*s,y:h/2+Y*s-20}],{yaw,pitch,scale:s,bg:BG,floor:false});for(let y=h-60;y<h;y++)for(let x=0;x<w;x++)b.set([...BG,255],(y*w+x)*4);text(b,w,name,w/2,h-42,5,DARK);return{b,w,h}};
const beside=L=>{const w=L.reduce((n,q)=>n+q.w,0),h=Math.max(...L.map(q=>q.h)),b=canvas(w,h);let x=0;for(const q of L){put(b,w,q.b,q.w,q.h,x,0);x+=q.w}return{b,w,h}};
if(W_('2'))save('2-close.png',[beside([1,2,3].map(s=>close(S[s],'head',[0,39.5,0],[0,163,160,162][s],25,760,1000,N[s]))),beside([close(S[1],'scythe',[11,49,-11],197,17,1140,700,'SCYTHE HEAD',0),close(S[1],'banner_3',[0,23.4,3],345,17,1140,700,'BANNER AND SIGN',0)])]);
if(W_('3'))save('3-back-side-night.png',[row([1,2,3].map(s=>[S[s],N[s]+' BACK',345]),{s:7}),row([1,2,3].map(s=>[S[s],N[s]+' HER LEFT',95]),{s:7}),row([1,2,3].map(s=>[S[s],N[s]+' NIGHT',160]),{s:7,mode:'night'})]);
const old=today();old.stage=0;old.pose=old.sample('idle_0',0);const old3=Object.assign(Object.create(old),{stage:3});old3.pose=old.sample('idle_3',0);
if(W_('4')){const L=[[man,'PLAYER'],[old,'TODAY FIRST'],[S[1],'NEW STAGE 1'],[old3,'TODAY LAST'],[S[3],'NEW STAGE 3'],[mor,'MORWENNA']];save('4-old-new.png',[row(L,{s:6,label:3}),row(L,{s:2.4,mode:'black',label:3})])}
if(W_('m'))for(const s of[1,2,3]){const m=S[s],h=Math.max(...m.quads().filter(q=>/^head$/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));m.pose={size:{s:1.2}};console.log(s,'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'crest at rest',(Math.max(...m.quads().filter(q=>q.b=='head').flatMap(q=>q.p.map(p=>p[1])))/16).toFixed(2),'in pose',(h/16).toFixed(2))}

if(W_('m'))for(const s of[1,2,3]){const m=S[s];m.pose=pose(m,POSES[s]);const low={};for(const f of m.quads())for(const p of f.p)low[f.b]=Math.min(low[f.b]??99,p[1]);
 let n=0,d=0,g=0,all=0;for(const b of m.bones)for(const c of b.cubes){if(/^head/.test(b.name))continue;const{x,y,w,h}=(([a,b_,w,h])=>({x:c.uv[0]+a,y:c.uv[1]+b_,w,h}))(m.rect(c,FACE.north));for(let j=0;j<h;j++)for(let i=0;i<w;i++){const k=((y+j)*m.tw+x+i)*4;if(!m.tex[k+3])continue;all++;if(m.glow[k+3])g++;if(i+1<w&&m.tex[k+7]){n++;d+=[0,1,2].reduce((q,e)=>q+Math.abs(m.tex[k+e]-m.tex[k+4+e]),0)/3}}}
 console.log(s,'contrast',(d/n).toFixed(1),'glow %',(100*g/all).toFixed(1),'rows',m.used,'under ground',Object.entries(low).filter(([,v])=>v<-.8).map(([k,v])=>k+' '+v.toFixed(1)).join(', '))}
