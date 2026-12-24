// The skins of the two creeper bosses (#30): the draft's colours, broken into plates, grain and bands, so
// that no block stays a flat field at the family's 16 pixels a block.
import{HOT,EMB,DEEP,sh,mix}from'./kit.mjs';

const grid=(w,h,r)=>[...Array(w*h)].map(()=>r());
/** Cracked crust: plates with a lit upper and a shaded lower edge, ash lying on top, soot running down the sides.
 * size: width of a plate in pixels. ember: share of the crack pixels that still glow, which is very few. */
export const crust=(base,{size=6,ember=0,ash=.0,depth=.5}={})=>(f,w,h,r)=>{
 const cols=Math.ceil(w/size)+2,rows=Math.ceil(h/size)+2;
 const seeds=[...Array(cols*rows)].map((_,i)=>[(i%cols-1+.15+r()*.7)*size,(Math.floor(i/cols)-1+.15+r()*.7)*size,.8+r()*.42]);
 const g=grid(w,h,r),run=[...Array(w)].map(()=>r()<.22?Math.floor(r()*h*.8):0);
 const cell=(x,y)=>{let a=1e9,b=1e9,at=0;const cx=Math.floor(x/size)+1,cy=Math.floor(y/size)+1;
  for(let j=cy-1;j<=cy+1;j++)for(let i=cx-1;i<=cx+1;i++){const s=seeds[j*cols+i];if(!s)continue;const d=Math.hypot(x-s[0],y-s[1]);if(d<a){b=a;a=d;at=j*cols+i}else if(d<b)b=d}return[at,b-a]};
 const all=[...Array(w*h)].map((_,i)=>cell(i%w+.5,Math.floor(i/w)+.5));
 return(x,y)=>{const i=y*w+x,[id,edge]=all[i],small=w<4||h<4;
  if(!small&&edge<.85){if(g[i]<ember&&y>h*.4)return[...mix(DEEP,EMB,g[i]/ember*.6),1];return[...sh(base,depth+g[i]*.14),0]}
  let k=seeds[id][2]*(.9+g[i]*.2);
  if(!small){if(y>0&&all[i-w][0]!=id)k*=1.3;else if(y<h-1&&all[i+w][0]!=id)k*=.78}
  let c=sh(base,k);
  if(f=='up'){if(g[i]<ash)c=mix(c,[128,120,112],.55)}else if(f!='down'){if(y<run[x])c=sh(c,.82);if(y<2&&g[i]<ash*2)c=mix(c,[128,120,112],.4)}
  if(y==0&&h>2)c=sh(c,1.14);if(y==h-1&&h>1)c=sh(c,.74);if(f=='down')c=sh(c,.62);
  return[...c,0]}};
/** Old burnt bone: grain along the longer side, dark pits, blackened ends. */
export const grain=(from,to,{char=.55}={})=>(f,w,h,r)=>{const tall=h>=w,n=tall?w:h,line=[...Array(n)].map(()=>r()),g=grid(w,h,r);
 return(x,y)=>{const i=y*w+x,at=tall?y/Math.max(1,h-1):x/Math.max(1,w-1),l=line[tall?x:y];
  let c=mix(from,to,l*.75+g[i]*.25);if(l>.8&&g[i]>.35)c=sh(c,.72);if(g[i]>.955)c=sh(c,.5);
  const end=Math.max(0,Math.abs(at-.5)*2-.55)/.45;c=mix(c,[38,32,32],end*char*(.6+g[i]*.6));
  if(f=='down')c=sh(c,.62);return[...c,0]}};
/** Forged iron gone dull: bands with rivets across the longer side, pitting and a little ash. */
export const banded=(base,{every=8}={})=>(f,w,h,r)=>{const g=grid(w,h,r),col=[...Array(w)].map(()=>r()),tall=h>=w,off=2+Math.floor(r()*3);
 return(x,y)=>{const i=y*w+x,a=tall?y:x,b=tall?x:y,at=(a+off)%every;
  let k=.82+g[i]*.3+(col[x]<.25?-.12:0);if(g[i]>.965)k*=.5;
  if(Math.min(w,h)>2&&at<2){k*=at?1.12:1.34;if(at==0&&b%4==1)k*=1.35}else if(at==2)k*=.66;
  let c=sh(base,k);if(f=='up'&&g[i]<.08)c=mix(c,[120,112,106],.5);if(f=='down')c=sh(c,.62);return[...c,0]}};
/** Fire inside: dark crust floating on it, hotter the lower it is. heat from 0 to 1. */
export const furnace=(heat=1)=>(f,w,h,r)=>{const g=grid(w,h,r),big=grid(Math.ceil(w/3)+1,Math.ceil(h/3)+1,r),bw=Math.ceil(w/3)+1;
 return(x,y)=>{const k=y/Math.max(1,h-1),n=g[y*w+x],m=big[Math.floor((y+n*1.6)/3)*bw+Math.floor((x+n*1.6)/3)]??n;
  let c=mix(DEEP,EMB,Math.min(1,k*m*1.9*heat));if(k>1.25-heat*.6&&m>.6&&n>.35)c=HOT;if(m<.3*(1.5-k))c=sh(DEEP,.4+n*.2);return[...c,1]}};
/** Flame: white at the foot, gone to red and torn into tongues with deep gaps between them. The torn part is empty. */
export const tongue=(f,w,h,r)=>{const g=grid(w,h,r),n=Math.max(1,Math.round(w/8)),
 peaks=[...Array(n)].map((_,i)=>[(i+.3+r()*.4)*w/n,n==1?0:(i%2?.18:0)+r()*.22]),
 top=[...Array(w)].map((_,x)=>Math.floor(h*Math.min(.88,Math.min(...peaks.map(([p,low])=>low+(w>2?Math.abs(x+.5-p)/(w/n)*.6:0)))+(x%2?.02:.14)*r())));
  return(x,y)=>{if(f=='down'||f=='up'||h>2&&y<top[x])return[0,0,0,0,0];
  const k=1-(y-top[x])/Math.max(1,h-1-top[x]),n=g[y*w+x];
  return[...k<.75?mix(HOT,EMB,Math.min(1,k/.75*(.35+n*.75))):mix(EMB,DEEP,(k-.75)/.25*.4+n*.15),1]}};
