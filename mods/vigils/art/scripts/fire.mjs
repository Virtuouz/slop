// Fire, sparks and smoke. Everything is a function of the time, so nothing ever stands still.
import{picture,stand,plane,noise,cl,mix,rng,hex,texId}from'./kit.mjs';
const C=hex('#fff6d0 #ffd873 #ffa033 #e85f16 #a82a10 #5a1410');
const tongue=(t,s,w,h,p)=>picture(w,h,(x,Y)=>{const y=h-1-Y,H=h*(.6+.4*p)*(.8+.3*noise(t*3.1,s)),k=y/H;if(k>1)return;
 const c=w/2+Math.sin(k*3.4-t*6.5+s*2)*k*w*.13+(noise(k*2.2-t*2.4,s*7)-.5)*k*w*.6,W=w*.5*Math.pow(1-k,.8)*(.6+.7*noise(s*3,y*.2-t*4.6))*Math.min(1,(y+2)/4);
 let v=1-Math.abs(x+.5-c)/Math.max(.6,W);const lick=noise(x*.42+s*9,y*.17-t*5.4);if(k>.45&&lick<(k-.3)*.75)return;v+=(lick-.5)*.5;if(v<0)return;const q=v*1.15-k*.75;const i=q>.62?0:q>.36?1:q>.1?2:q>-.16?3:q>-.36?4:5;return[...C[i],1,i>4?.6:.98]});
export const dot=picture(1,1,()=>[255,255,255,1,1]),puff=picture(1,1,()=>[255,255,255,0,1]);
/** p: foot of the fire in the world. px: size of a pixel. power 0..1 */
export function flame(t,p,eye,power,{px=.625,w=13,h=24,seed=1,spread=1}={}){const q=[],tex=[];if(power<=.02)return{q,tex};const n=[[0,0,1,1],[-.30,.10,.62,.66],[.30,.05,.58,.72],[.04,-.2,.7,.5]];
 n.forEach(([x,z,a,b],i)=>{const W=Math.max(3,Math.round(w*a*(.55+.45*power))),H=Math.max(4,Math.round(h*b*(.3+.7*power))),T=tongue(t+i*3.7,seed+i,W,H,power);tex.push(T);const dx=eye[0]-p[0],dz=eye[2]-p[2],l=Math.hypot(dx,dz)||1,off=[.6,1.4,1.9,2.4][i]*spread;const rx=dz/l,rz=-dx/l,s=x*w*px*spread*(.55+.45*power);q.push(stand(T,[p[0]+rx*s+dx/l*off,p[1]-px,p[2]+rz*s+dz/l*off],W*px,H*px,eye))});return{q,tex}}
export function sparks(t,p,eye,n,{seed=5,rise=26,spread=5,size=.5,life=1.7,from=0,out=0}={}){const q=[];for(let i=0;i<n;i++){const r=rng(seed*991+i*37),ph=r()*life,k=Math.floor((t+ph)/life),u=(t+ph)/life-k,s=rng(seed*7+i*131+k*17);if(t-u*life<from-ph*.0&&from)continue;const a=s()*6.28,d=s()*spread*(.4+u*.8+out*u*2),x=p[0]+Math.cos(a)*d+Math.sin(t*3+i)*1.2*u,z=p[2]+Math.sin(a)*d,y=p[1]+rise*(.3+.9*s())*u;
 const c=u<.3?C[1]:u<.6?C[2]:u<.85?C[3]:C[4],z2=size*(u<.8?1:.6);q.push({...stand(dot,[x,y,z],z2,z2,eye),tint:c.map(v=>v/255)})}return{q,tex:[dot]}}
export function smoke(t,p,eye,n,{seed=9,rise=44,size=2.2,al=.34,life=3.4,c=[.4,.39,.4],spread=1.4,drift=5}={}){const q=[];for(let i=0;i<n;i++){const u=((t/life+i/n)%1),k=Math.floor(t/life+i/n),s=rng(seed+i*13+k*101),x=p[0]+(s()-.5)*spread*2+Math.sin(u*5+i*.7+t*.4)*drift*u*.6+drift*u*u,z=p[2]+(s()-.5)*spread*2+Math.cos(u*4+i)*2*u,S=size*(.6+u*1.3)*(.7+s()*.6);q.push({...stand(puff,[x,p[1]+rise*Math.pow(u,.85),z],S,S,eye),tint:c,al:al*Math.min(1,u*7)*(1-u)*(.7+.5*s())})}
 // far ones first so that they lie over each other correctly is the tracer's work
 return{q,tex:[puff]}}
/** The light a fire gives, never steady. */
export const glow=(t,p,power,{c=[2.05,1.12,.48],range=250,size=1.4,seed=1}={})=>{const f=(.8+.28*noise(t*7,seed)+.12*noise(t*19,seed+3))*power;return power>.02?[{p:[p[0]+(noise(t*6,seed+8)-.5)*1.6,p[1]+(noise(t*5,seed+9)-.5)*1.2,p[2]+(noise(t*6.6,seed+4)-.5)*1.6],c:c.map(v=>v*f),size,range:range*(.55+.45*power)}]:[]};
/** One keeper with its fire, ready for the renderer. st: a stance (see keepers.mjs). M: where it stands. */
