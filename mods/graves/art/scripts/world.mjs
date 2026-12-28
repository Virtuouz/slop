// A small piece of world to judge the graves in: a meadow by day and night, and a cave. Blocks and pixels are our own.
import{hash,noise,cl,sh,mix,view}from'./lib.mjs';
const fl=Math.floor,D=Math.PI/180;
const tex=(s,fn)=>{const d=new Float32Array(768);for(let y=0;y<16;y++)for(let x=0;x<16;x++)d.set(fn(x,y,hash(x,y,s),hash(x>>1,y>>1,s+9)),(y*16+x)*3);return d};
const earth=(x,y,g,b)=>g>.93?[118,108,96]:sh([112,82,58],.78+g*.24+b*.16);
const TEX={grass:tex(1,(x,y,g,b)=>sh([98,122,62],.74+g*.3+b*.2)),earth:tex(2,earth),side:tex(3,(x,y,g,b)=>y<2+fl(hash(x,1,5)*3)?sh([98,122,62],.74+g*.4):earth(x,y,g,b)),
 stone:tex(4,(x,y,g,b)=>{const c=noise(x*.35,y*.7,3);return sh([122,122,124],(c>.62?1.08:c<.36?.8:.95)*(.94+g*.1))}),slate:tex(5,(x,y,g,b)=>{const c=noise(x*.3,y*.8,8);return sh([78,78,86],(c>.6?1.15:c<.38?.72:.94)*(.92+g*.14))}),
 log:tex(6,(x,y,g)=>sh([86,68,48],[.7,1,1.1,.85,1.05,.72,.95,1.12][x%8]*(.9+g*.2))),leaf:tex(7,(x,y,g,b)=>sh([62,88,44],.5+g*.5+b*.3))};
const TREES=[[-9,15],[7,19],[14,30],[-16,31],[-4,40],[22,42],[3,48],[-26,44],[11,44]];
const meadow={h:(x,z)=>z<11&&Math.abs(x)<9||z<34&&Math.abs(x)<4?0:fl(noise(x*.09+40,z*.09,2)*4.2-1.2+Math.max(0,z-30)*.05),
 at(x,y,z){const h=this.h(x,z);if(y<h)return y==h-1?'grass':y>h-4?'earth':'stone';if(y>h+9)return 0;for(const[a,b]of TREES){const g=this.h(a,b),X=Math.abs(x-a),Z=Math.abs(z-b);if(!X&&!Z&&y<g+5)return'log';const Y=y-g;if(Y>2&&Y<7&&(Y<5?X<3&&Z<3&&(X+Z<4||hash(x,y,z)>.5):X<2&&Z<2&&X+Z<(Y==6?2:3)))return'leaf'}return 0}};
const cave={at(x,y,z){if(y<0)return hash(x,y,z)>.6||z>12?'slate':'stone';const n=noise(x*.3,y*.3,z*.3)*2.2,far=Math.max(0,z-8)*.03,w=4.6+Math.sin(z*.35)*1.1+n-1,t=4.3+Math.sin(z*.27+2)*.7+n-1-far;if(y==0&&Math.abs(x)>2&&hash(x,3,z)>.8&&Math.abs(x)<5)return'stone';return Math.abs(x+Math.sin(z*.16)*1.4*Math.min(1,z/14))<w&&y<t&&z<38?0:(y+fl(n*2))%3?'stone':'slate'}};
const cache=new Map();
/** The world seen by a camera, at twice the picture's size. mode: day, night, cave. */
export function scenery(W,H,cam,mode){const key=JSON.stringify([W,H,cam,mode]);if(cache.has(key))return cache.get(key);
 const w=W*2,h=H*2,im=new Float32Array(w*h*3),zb=new Float32Array(w*h).fill(-1),pos=new Float32Array(w*h*3),up=new Uint8Array(w*h),B=mode=='cave'?cave:meadow,f=h/2/Math.tan(cam.fov/2*D),sun=[215,48];
 const V=view(cam.yaw,cam.pitch),R=[[1,0,0],[0,1,0],[0,0,1]].map(V),SV=view(...sun),S=[[1,0,0],[0,1,0],[0,0,1]].map(e=>SV(e)[2]);
 const memo=new Map(),at=(x,y,z)=>{const k=(x+200)*160000+(y+100)*400+z+100;let b=memo.get(k);if(b===undefined)memo.set(k,b=B.at(x,y,z));return b};
 const cast=(o,d,max)=>{let[x,y,z]=o.map(fl);const st=d.map(Math.sign),dt=d.map(v=>Math.abs(1/(v||1e-9))),tm=o.map((v,i)=>((d[i]>0?fl(v)+1-v:v-fl(v)))*dt[i]);let ax=0,t=0;const c=[x,y,z];for(let i=0;i<150;i++){ax=tm[0]<tm[1]?(tm[0]<tm[2]?0:2):tm[1]<tm[2]?1:2;t=tm[ax];if(t>max)return null;c[ax]+=st[ax];tm[ax]+=dt[ax];const b=at(...c);if(b)return{t,ax,s:st[ax],c,b}}return null};
 const eye=cam.eye.map(v=>v/16),TORCH=[cam.eye[0]/16+1.4,2,cam.eye[2]/16+1.5];
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const i=y*w+x,v=[(x+.5-w/2)/f,(h/2-y-.5)/f,-1],d=[0,1,2].map(k=>R[k][0]*v[0]+R[k][1]*v[1]+R[k][2]*v[2]),L=Math.hypot(...d),e=d[1]/L;
  let sky=mode=='day'?mix([196,208,214],[122,156,196],cl(e*2.2)):mode=='night'?mix([22,26,40],[9,11,20],cl(e*2.5)):[5,5,7];if(mode=='night'&&hash(fl(Math.atan2(d[0],d[2])*230),fl(e*230),4)>.9985)sky=[150,155,170];
  const q=cast(eye,d,64);if(!q){im.set(sky,i*3);continue}
  const p=eye.map((v,k)=>v+d[k]*q.t),a=(q.ax+1)%3,b=(q.ax+2)%3,u=p.map(v=>v-fl(v)),face=q.ax==1?(q.s<0?1:.5):q.ax==0?.64:.82;
  const T=TEX[q.b=='grass'&&q.ax!=1?'side':q.b=='grass'&&q.s>0?'earth':q.b],tx=fl((q.ax==0?u[2]:u[0])*16)&15,ty=fl((q.ax==1?u[2]:1-u[1])*16)&15;let c=[...T.subarray((ty*16+tx)*3,(ty*16+tx)*3+3)];
  // darker in the corners, like smooth lighting
  let ao=1;const n=[...q.c];n[q.ax]-=q.s;for(const[k,s]of[[a,1],[a,-1],[b,1],[b,-1]]){const m=[...n];m[k]+=s;if(at(...m)){const t=s>0?u[k]:1-u[k];ao*=1-.36*Math.max(0,t-.15)}}
  let l;if(mode=='day'){let lit=q.ax==1&&q.s<0||S[q.ax]*-q.s>0;if(lit){const o=p.map((v,k)=>v+(k==q.ax?-q.s*.01:0));if(cast(o,S,18))lit=0}l=sh([1,1,1],face*ao*(lit?1:.66)/1)}
  else if(mode=='night')l=[.17,.19,.27].map(v=>v*face*ao);else{const t=cl(1-Math.hypot(...p.map((v,k)=>v-TORCH[k]))/15);l=[.05,.05,.06].map((v,k)=>(v+t*t*[.74,.62,.46][k])*face*ao)}
  c=c.map((v,k)=>v*l[k]);const fog=mode=='cave'?cl((q.t-14)/22)*.7:cl((q.t*L-26)/42)*.8;im.set(mix(c,sky,fog),i*3);zb[i]=1000/(q.t*16);pos.set(p.map(v=>v*16),i*3);up[i]=mode=='day'?1:0}
 const r={im,z:zb,pos,up,sun};cache.set(key,r);return r}
/** A camera as a player sees it on a 1080 pixel high screen at field of view 70, cut to H pixels, `far` blocks away. */
export const seen=(far,H,o={})=>{const fov=2*Math.atan(H/1080*Math.tan(35*D))/D,look=o.look??1,x=o.x??0,dy=1.62-look;return{eye:[x*16,1.62*16,-far*16],yaw:180,pitch:Math.atan2(dy,far)/D,fov}};
