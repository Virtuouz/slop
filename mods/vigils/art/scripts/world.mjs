// A moor of our own to stand in: painted ground, steps of earth, dead trees, a broken wall.
import{Model,picture,surf,over,cut,hex,noise,rng,tr,rot,chain,pick,cl}from'./kit.mjs';
const G=hex('#23271c #2f3524 #3c442c #4a5335 #5b6340 #6d7250'),E=hex('#241c16 #33281f #44362a #574636 #6b5844'),B=hex('#17120f #241c18 #33291f #463829 #594a38'),R=hex('#2c2c2d #3d3d3e #505050 #656463 #7b7976');
const hill=(x,z)=>noise(x*.012+40,z*.012+7);
export function moor(seed=3,{bare=false,hole=null}={}){const r=rng(seed),q=[],tex=[],N=640,quad=(t,uv,o,a,b,f=0)=>q.push({t:t.id,uv,o,a,b,f});
 const path=(x,z)=>Math.abs(x-Math.sin(z*.012)*34)+noise(x*.09,z*.09)*22,g=picture(N,N,(x,y)=>{const X=x-N/2,Z=y-N/2,n=noise(x*.13,y*.13)*.5+noise(x*.5,y*.5)*.3+h(x,y)*.34-.07,p=path(X,Z)<24;if(hole&&Math.hypot(X-hole[0],Z-hole[1])<hole[2]+(noise(X*.3,Z*.3)-.5)*3)return;return p?pick(E,.1+n*.9):pick(G,n+(noise(x*.03,y*.03)-.5)*.5)});tex.push(g);quad(g,[0,0,N,N],[-N/2,0,-N/2],[N,0,0],[0,0,N]);
 const far=picture(256,256,(x,y)=>pick(G,.3+noise(x*.2,y*.2)*.4));tex.push(far);for(const[x,z,a,b]of[[-1600,-1600,3200,1282],[-1600,318,3200,1282],[-1600,-318,1282,636],[318,-318,1282,636]])quad(far,[0,0,a/12.5,b/12.5],[x,-.4,z],[a,0,0],[0,0,b]);
 // terraces
 const m=new Model('land',seed);m.bone('root');const side=over(surf(E,{base:.45,clump:.4,grain:.35}),(x,y,w,h,f)=>f=='up'?pick(G,.25+noise(x*.4+w,y*.4)*.6):f!='down'&&y<2+(x*7%3)?G[1+(x+y)%3]:undefined);
 const put=(x,z,w,h,d)=>(!bare||Math.abs(z)>180)&&m.box('root',[x,-1,z],[w,h+1,d],side);put(-176,96,64,16,48);put(-150,150,96,32,32);put(112,128,64,16,64);put(150,150,64,32,48);put(-208,-32,48,16,80);put(144,-64,64,16,96);put(-60,220,120,16,40);put(-190,-170,64,16,60);put(130,-190,70,16,50);
 const rock=surf(R,{base:.5,clump:.4,grain:.25,top:.2});for(let i=0;i<(bare?0:16);i++){const a=r()*6.28,d=60+r()*170,s=4+r()*9|0;m.box('root',[Math.cos(a)*d,-2,Math.sin(a)*d],[s+3,s,s+1],rock,{rot:[r()*20-10,r()*90,r()*20-10]})}
 // a broken wall
 for(const[x,z,w,h,a]of bare?[]:[[-74,58,16,26,4],[-56,60,16,14,-3],[-92,55,14,38,2],[62,74,14,34,-6],[80,72,16,18,3]])m.box('root',[x,-1,z],[w,h,8],over(rock,(X,y,ww,hh,f)=>f!='up'&&(y%6==0||(X+(y/6|0)*4)%9==0)?R[0]:undefined),{rot:[0,a,0]});m.box('root',[-900,0,900],[8,8,8],rock);m.pack();q.push(...m.quads());tex.push(m.texture());
 // dead trees
 const bark=surf(B,{base:.5,col:.6,grain:.3});let ti=0;for(const[x,z,s]of[[-118,40,1.1],[96,38,1],[-40,150,1.3],[60,170,1.2],[170,60,1.2],[-160,-70,1],[130,-90,1.1],[-96,-140,1.1],[70,-190,1.2],[-10,-230,1.3]].filter(p=>!bare||Math.abs(p[1])>140&&Math.abs(p[0])>50)){const t=new Model('tree'+ti,seed+ti++*7);t.bone('root');t.box('root',[-3,-2,-3],[6,34,6],bark,{rot:[3,0,-4]});t.bone('u','root',[0,30,0],[6,20,8]);t.box('u',[-2,28,-2],[4,26,4],bark);for(let i=0;i<7;i++){const n='b'+i;t.bone(n,'u',[0,30+i*3.4,0],[0,i*140+20*r(),0]);const l=12+r()*16|0;t.box(n,[-1,30+i*3.4,-1],[2,l,2],bark,{pivot:[0,30+i*3.4,0],rot:[52+r()*20,0,0]});const K=30+i*3.4+l*.45,Z=-l*.75;t.box(n,[-.5,K,Z],[1,10,1],bark,{rot:[-15+r()*40,0,r()*60-30]})}t.pack();q.push(...t.quads(chain(tr(x,0,z),rot([0,x*7,0]),[s,0,0,0,0,s,0,0,0,0,s,0])));tex.push(t.texture())}
 // tufts of dry grass
 const tufts=[0,1,2].map(k=>picture(12,9,(x,y)=>{const l=3+h(x*3+k*50,7)*7;return h(x+k*31,3)>.4&&8-y<l?G[cl(2+((9-y)/2|0)-(h(x,k)>.6?1:0),0,5)]:undefined}));tex.push(...tufts);for(let i=0;i<170;i++){const a=r()*6.28,d=26+Math.sqrt(r())*200,x=Math.cos(a)*d,z=Math.sin(a)*d;if(path(x,z)<30)continue;const t=tufts[i%3];for(const b of[a,a+1.57]){const c=Math.cos(b)*12,s=Math.sin(b)*12;q.push({t:t.id,uv:[0,0,12,9],o:[x-c/2,9,z-s/2],a:[c,0,s],b:[0,-9,0],f:1})}}
 return{q,tex}}
function h(x,y){let n=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)|0;n=Math.imul(n^n>>>13,1274126177);return((n^n>>>16)>>>0)/4294967296}
export const DUSK={sun:[.6,.7,-.7],sunC:[.62,.60,.54],sky:[.52,.55,.60],gnd:[.36,.35,.33],zen:[126,142,160],hor:[186,190,188],fog:[176,182,182],fogA:260,fogB:1000,flat:0,bloom:.18};
