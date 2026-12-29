// The Ferryman's Obol and the ember, as pictures of 32 or 16 pixels and as things one can hold.
import{picture,noise,cl,hex,pick,app,mix,sm}from'./kit.mjs';import{STONE,ASH}from'./keepers.mjs';
export const SILVER=hex('#17181c #2b2d34 #464a53 #686d77 #8f959e #b7bcc2 #dfe2e2');
const near=(X,Y,x,y)=>Math.hypot(X-x,Y-y);
/** side 0: a hooded face with coins on its eyes. side 1: an oar over water. */
export const obol=(size=32,side=0,t=0)=>{const s=size/32,c=size/2-.5,small=size<32;return picture(size,size,(i,j)=>{const X=(i-c)/s,Y=(j-c)/s,a=Math.atan2(Y,X),d=Math.hypot(X,Y);
 // struck by hand: not round, and somebody has bitten a piece out of it
 const R=13.6+(noise(a*1.7+9,side)-.5)*1.6,bx=side?-9.6:9.6;if(d>R||near(X,Y,bx,10.8)<3.1)return;const lit=-(X+Y)/(d||1)*.71;let v;
 if(d>R-1.15||near(X,Y,bx,10.8)<4.2)v=.12+.1*lit;else if(d>R-3)v=.68+lit*.3;else if(d>R-4)v=.26-lit*.12;
 else if(!side){v=.40;const hood=Math.hypot(X/7.6,(Y+.2)/9.2),f=Math.hypot(X/5.2,(Y-1)/7.8),e=Math.min(near(X,Y,2.6,-.4),near(X,Y,-2.6,-.4)),ex=X>0?2.6:-2.6;
  if(hood<1&&Y<8)v=.62+lit*.16;if(hood<1&&hood>.86)v=.2;if(hood<.86&&Y>1)v=.24;if(f<1.0)v=.14;if(f<.86)v=.52-X*.02;if(e<2.35)v=.16;if(e<1.75)v=.95-((X-ex)+(Y+.4))*.07;if(Math.abs(X)<.6&&Y>1.2&&Y<3.4)v=.72;if(Math.abs(Y-5)<.5&&Math.abs(X)<1.1)v=.1;if(f<.86&&Y>6)v=.34}
 else{v=.38;const p=X+(Y+3)*.36,blade=Y>-9.4&&Y<-2.6,on=blade?Math.abs(p)<2.5-(Y<-8?1:0):Math.abs(p)<.9&&Y<=2.6;const edge=blade?Math.abs(p)<3.4&&Y>-10.2:Math.abs(p)<1.9&&Y<=2.6;if(edge&&Y<2.6)v=.14;if(on)v=.8-p*.09-(blade&&Math.abs(p)<.4?.35:0);for(const[k,y0]of[[0,3.2],[1.7,5.9],[3.1,8.4]]){const w=Y-y0-Math.sin(X*.9+k+t*2.4)*.8;if(Math.abs(w)<.6&&d<9.4)v=.78;else if(w>0&&w<1.5&&d<9.4)v=.18}}
 v+=(noise(i*.8+side*5,j*.8)-.5)*(small?.08:.16);const q=pick(SILVER,v),old=noise(X*.3+3,Y*.3+side*9);return old>.62&&v<.75&&(side||Math.hypot(X/8,(Y+.2)/9.6)>1)?mix(q,[62,86,78],.4):[...q]})};
export const HEAT=hex('#1c1210 #4a1710 #8f2611 #d85a16 #ff9a34 #ffd77a #fff3c8');
/** A coal in the broken fingers of a keeper. part: only the 'hand' or the 'coal'. heat(x,y): its color by itself, for a loop. */
export const coalHeat=(x,y,lump,t)=>{const n=noise(x*.42+t*.7,y*.42-t*.9)*.62+noise(x*.9,y*.9+t*.6)*.38;return(1-lump/9)*.72+n*.62-.24+.05*Math.sin(t*4.2)};
export const ember=(size=32,t=0,part='all',heat)=>{const s=32/size;const F=[[[10,24],[5.6,18],[6.4,11.5],[9.6,8]],[[22,24],[26.2,18],[25.4,11],[21.6,7.4]],[[15,24],[14.4,19],[16.6,14.6]],[[19,25],[20.4,20],[19.8,16.4]]];
 const seg=(x,y,a,b)=>{const dx=b[0]-a[0],dy=b[1]-a[1],k=cl(((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy));return[Math.hypot(x-a[0]-dx*k,y-a[1]-dy*k),k]};
 return picture(size,size,(i,j)=>{const x=(i+.5)*s,y=(j+.5)*s;const st=(v)=>[...pick(STONE,v+(noise(i*.7,j*.7)-.5)*.35)];
  const finger=(f,w)=>{let b=null;for(let k=0;k+1<f.length;k++){const[d,u]=seg(x,y,f[k],f[k+1]);if(d<w&&(!b||d<b[0]))b=[d,k,u]}if(!b)return;const lit=cl(1-Math.hypot(x-16,y-14)/13);const joint=b[2]>.86&&b[1]<f.length-2;const c=st(joint?.25:.72-b[0]/w*.42);return[...mix(c,[255,150,60],part=='hand'?lit*.12:lit*.35)]};
  for(const f of F.slice(2)){const q=finger(f,1.75);if(q)return part=='coal'?undefined:part=='hand'?[q[0],q[1],q[2],0,1,5]:q}
  const lump=Math.hypot(x-16,(y-14.2)*1.08)+(noise(Math.atan2(y-14,x-16)*1.6+7,2)-.5)*3.4;if(lump<7){if(part=='hand')return;if(heat)return heat(x,y,lump);const v=coalHeat(x,y,lump,t),k=cl(v*7,0,6)|0;return[...HEAT[k],k>1?cl(.5+k*.1):0]}
  if(part=='coal')return;
  for(const f of F.slice(0,2)){const q=finger(f,1.9);if(q)return q}
  if(y>22&&y<27&&Math.abs(x-16)<7.4-(y-22)*.35)return st(.62-(y-22)*.05-(x-10)*.012);if(y>=27&&Math.abs(x-16)<4.6&&y<30.4+noise(x*.8,1)*2-1)return st(y>29?.85:.36);return})};
/** A flat picture made solid. at: matrix, px: size of a pixel, back: another picture for the far side. */
export function solid(front,back,at,px,thick=1.2){const w=front.w,h=front.h,P=(x,y,z)=>app(at,[(x-w/2)*px,(h/2-y)*px,z*px]),q=[],D=(p,a)=>a.map((v,i)=>v-p[i]);const add=(t,uv,o,a,b)=>q.push({t:t.id,uv,o,a:D(o,a),b:D(o,b),f:0});
 const z=thick/2;add(front,[0,0,w,h],P(0,0,z),P(w,0,z),P(0,h,z));add(back,[0,0,w,h],P(w,0,-z),P(0,0,-z),P(w,h,-z));const on=(x,y)=>x>=0&&y>=0&&x<w&&y<h&&front.c[(y*w+x)*4+3]>100;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)if(on(x,y)){const uv=[x,y,1,1];if(!on(x+1,y))add(front,uv,P(x+1,y,z),P(x+1,y,-z),P(x+1,y+1,z));if(!on(x-1,y))add(front,uv,P(x,y,-z),P(x,y,z),P(x,y+1,-z));if(!on(x,y-1))add(front,uv,P(x,y,-z),P(x+1,y,-z),P(x,y,z));if(!on(x,y+1))add(front,uv,P(x,y+1,z),P(x+1,y+1,z),P(x,y+1,-z))}return{q,tex:[front,back]}}
export const asIm=t=>{const d=new Uint8ClampedArray(t.w*t.h*3),a=new Uint8Array(t.w*t.h);for(let i=0;i<a.length;i++){a[i]=t.c[i*4+3]>100;for(let k=0;k<3;k++)d[i*3+k]=t.c[i*4+k]}return{w:t.w,h:t.h,d,a}};
