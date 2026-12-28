// Face and hair of concept A, unchanged: large calm eyes, parted hair, two long bound tails. Painters as in paint.mjs.
import{FACES}from'../../../../../mob-affixes/art/scripts/lib.mjs';import{sh,mix}from'../../../../../mob-affixes/art/scripts/kit.mjs';
export{sh,mix};
export const TEAL=[104,240,216],EMBER=[255,132,40];
export const cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v));
const h3=(x,y,z)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(z|0,1440662683);h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
/** Smooth noise in space, 0..1. */
export const noise=(x,y,z)=>{const X=Math.floor(x),Y=Math.floor(y),Z=Math.floor(z),s=t=>t*t*(3-2*t),a=s(x-X),b=s(y-Y),c=s(z-Z);let v=0;
 for(let i=0;i<8;i++)v+=h3(X+(i&1),Y+(i>>1&1),Z+(i>>2))*(i&1?a:1-a)*(i&2?b:1-b)*(i&4?c:1-c);return v};
/** Paints by the place of each texel in the model at rest, so that several boxes read as one surface. */
export const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,i,j,w,h)}};
const SOFT=-1,SKIN=[238,216,206];
export const skin=(k=1,g=0)=>(f,w,h,r)=>(x,y)=>{const e=w>2&&(x==0||x==w-1)?.86:1;return[...sh([232,206,196],k*e*(.985+r()*.03)),g]};
const ART=[
'....................','....................','....................','....................','....................','....................','....................',
'...bbb........bbb...',
'..b..bb......bb..b..',
'....................',
'...LLLL......LLLL...',
'..LLTTw......wTTLL..',
'...wtqw......wqtw...',
'...uwtw......wtwu...',
'....uuu......uuu....',
'..r................r',
'..rrr....nn....rrr..',
'...r....n..n....r...',
'.........oo.........',
'....................',
'.........ll.........',
'.......lMMMMl.......',
'........mhhm........',
'.........ss.........','....................','....................','....................'];
const KEY={'.':SKIN,s:[212,184,176],u:[214,184,182],n:[220,192,182],o:[176,138,134],b:[134,146,152],L:[62,52,66],w:[240,238,238],q:[240,255,252],t:[92,196,186],T:[40,112,118],
 r:[238,200,192],l:[214,170,166],M:[164,98,102],m:[196,132,130],h:[220,164,158]};
/** stage 2: a thin crack of teal from the temple; stage 3: her left eye is lit through, the crack reaches the jaw. */
const CRACKS=[null,[],[[19,5],[18,7],[18,9],[17,10]],[[17,1],[17,3],[16,5],[17,7],[16,9],[18,14],[17,16],[18,18],[16,20],[17,22]]];
const near=(x,y,[a,b],[c,d])=>{const t=cl(((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1));return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
export const face=stage=>world((X,Y,Z,f)=>{const col=cl(Math.floor((2.5-X)*4),0,19),row=cl(Math.floor((46.5-Y)*4),0,26);let ch=f=='north'?ART[row]?.[col]||'.':'.',c=KEY[ch],g=SOFT;
 if(stage==3&&col>=13&&(ch=='t'||ch=='T'||ch=='q'))return[...TEAL,1];
 if(ch=='t')g=.6;else if(ch=='.'||ch=='r'||ch=='s'){const side=Math.abs(col-9.5);let k=(row<6?.94:1)*(side>8.5?.8:side>7.5?.9:side>6?.97:1)*(row>24?.86:1);if(col>10)k*=.97;c=sh(c,k)}
 if(f=='north'&&CRACKS[stage]?.length&&!'LwtTq'.includes(ch)){const P=CRACKS[stage];let d=9;for(let i=1;i<P.length;i++)d=Math.min(d,near(col+.5,row+.5,P[i-1],P[i]));if(d<.5)return[...(stage==3?TEAL:[52,42,48]),stage==3?1:0];if(d<1.2)c=mix(c,[86,68,72],.45)}
 if(f=='east'||f=='west')c=sh(c,.86);if(f=='down')c=sh(c,.8);return[...c,g]});

// ---- hair
export const HAIR=[176,228,224],HAIRD=[92,164,172];
const S=[...Array(64)].map((_,i)=>{const k=Math.sin(i*91.7)*43758.5453;return k-Math.floor(k)});
const strand=(i,k=1)=>{const v=[1.05,.94,1.02,.86,1.07,.97,.9][(i*3+(i>>2))%7];let c=sh(HAIR,v*k);if(v<.92)c=mix(c,HAIRD,.36);return c};
export const scalp=world((x,y,z,f,i,j,w)=>{const u=f=='north'||f=='south'||f=='up'?Math.floor(x*2+40):Math.floor(z*2+40);let k=1.02;if(f=='down')k=.66;if(f=='south')k=.9;if(f=='up'){k=1.08;if(Math.abs(x-.4)<.3)return[...sh(HAIRD,.7),0]}if(y>45&&y<46&&(f=='south'||f=='east'||f=='west'))k*=1.12;return[...strand(u,k*(.97+noise(x,y*.7,z)*.08)),0]});
/** Parted in the middle and drawn back to both sides: her forehead stays free. 24 by 32 texels. */
export const curtain=(f,w,h,r)=>f!='north'?()=>null:(x,y)=>{const d=x+.5-11,u=Math.abs(d)/(d<0?11:13),edge=y<4&&(x<4-y||x>19+y)?-1:2+Math.pow(u,2.1)*24+(S[x]-.5)*2.4*u;if(y>edge||(y>h-4&&S[x+9]<(y-h+4)*.3))return null;if(Math.abs(d)<.6&&y<3)return[...sh(HAIRD,.7),0];
 const s=Math.floor(u*10-(y/h)*2.4+30);let c=strand(s+(d<0?0:3),y>edge-1.2?.8:1);return[...c,0]};
export const lock=(seed=0)=>(f,w,h,r)=>(x,y)=>{const e=h*(.62+S[(x*5+seed)%60]*.38);if(y>=e)return null;let c=strand(x+seed);const t=y/h;if(t>.55)c=mix(c,[96,216,204],(t-.55)*1.1);return[...c,y>e-3?.5:0]};
/** One long tail painted as one piece over its segments; at..to of its whole length. dark: 0..1, taken by the throne. */
export const tail=(at,to,len,seed,dark=0)=>(f,w,h,r)=>(x,y)=>{const s=(at+(to-at)*(y+.5)/h)/len,u=Math.abs(x-(w-1)/2)/((w-1)/2||1),c=(x*1+seed+(f=='east'?11:f=='south'?w-1-x+4-x:0)+64)%40,n=S[c];
 if(f=='up'||f=='down')return null;if(s>1-u*.3-n*.26)return null;if(s>.7&&c%3==1&&n<.7)return null;
 const ed=dark+n*.2;if(dark&&s<ed+.03)return s>ed?[128,112,112,0]:[...sh([70,58,66],[1.25,.9,1,.82,1.12][c%5]),0];
 let k=strand(c);const t=cl((s-.4)/.55);k=mix(k,[84,214,202],t*.75);return[...k,t>.72&&c%2?.6:0]};
export const wrap=(f,w,h,r)=>(x,y)=>[...sh([124,48,56],(y%2?.8:1.25)*(.95+r()*.1)),0];
