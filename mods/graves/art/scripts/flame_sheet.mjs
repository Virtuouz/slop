// The Flame, the mark of a grave, as pictures for the game. All of it moves inside three flat pictures: the flame, a halo
// behind it and the soot under it.     node flame_sheet.mjs writes them to ../game/textures/grave/ with grave.json beside them
import fs from'node:fs';import{realpathSync}from'node:fs';import{fileURLToPath}from'node:url';import{hash,noise,cl,sh,mix,png}from'./lib.mjs';
const fl=Math.floor,TAU=Math.PI*2,sm=(a,b,v)=>{const t=cl((v-a)/(b-a));return t*t*(3-2*t)};
export const W=32,H=64,COLS=16;
const ICE=[244,248,232],PALE=[196,218,192],COLD=[108,144,128],DEEP=[36,52,50],INK=[13,14,18],GOLD=[255,214,120],AMBER=[214,140,52],ASH=[118,116,114];
/** What can be seen: how many pictures, how many a second. `row` is its first row on the sheet. */
export const STATES={calm:{frames:16,fps:8,loop:true},uneasy:{frames:16,fps:10,loop:true},restless:{frames:16,fps:12,loop:true},ending:{frames:16,fps:15,loop:true},pop:{frames:16,fps:12},saved:{frames:44,fps:12}};
{let r=0;for(const s of Object.values(STATES)){s.row=r;r+=Math.ceil(s.frames/COLS)}}
export const ROWS=Object.values(STATES).reduce((n,s)=>n+Math.ceil(s.frames/COLS),0);
/** Tongues that hang from one round head and end in points below: [side, height of the point, width, own time]. */
const TONGUES=[[0,3,5.6,0],[-4.6,13,3.6,2.1],[4.4,10.5,3.9,4.4],[-2,8,3,1.2]];
/** How hot it is at a pixel; time t in seconds, R from 0 calm to 1 nearly over. */
const field=(x,Y,t,R,s)=>{const run=t*(10+R*16);let v=-9;for(const[i,[side,tip,wd,own]]of TONGUES.entries()){const beat=Math.sin(t*(2.3+R*7)+own),cut=R>.3&&noise(t*5,i*9)>.86-R*.24?7*R:0,low=tip+beat*(1.6+R*2.4)+cut+(s.short||0),top=33.5-Math.abs(side)*.75-R*2.5;if(Y<low||Y>top)continue;
  const k=(Y-low)/(top-low),w=(k<.68?wd*(.12+.88*Math.pow(k/.68,1.25)):wd*Math.sqrt(Math.max(0,1-((k-.68)/.32)**2)))*(1-(s.thin||0)),down=1-k,c=15.5+side*(.45+.75*down)*(1-(s.thin||0)*.7)+Math.sin(Y*.27+run*.32+own)*down*(1.5+R*2.6)+(noise(Y*.14,t*(1.4+R*5),i)-.5)*down*(2.5+R*5.5);v=Math.max(v,1-Math.abs(x-c)/Math.max(.45,w))}
 return v<-1?v:v+(noise(x*.38,(Y+run)*.3,2)-.5)*.8};
const shade=(v,gold=0,gray=0)=>{const G=(a,b)=>mix(mix(a,b,gold),ASH.map(q=>q*(a[1]/190+.18)),gray);if(v>.78)return[...G(ICE,[255,248,214]),.97];if(v>.46)return[...G(PALE,GOLD),.93];if(v>.22)return[...G(COLD,AMBER),.92];if(v>.02)return[...G(DEEP,[96,48,22]),.88];return v>-.3?[...INK,.5]:null};
const pic=()=>new Uint8ClampedArray(W*H*4),dot=(o,x,Y,c,n=1)=>{for(let i=0;i<n;i++)for(let j=0;j<n;j++){const X=Math.round(x)+i,y=H-1-Math.round(Y)-j;if(X<0||X>=W||y<0||y>=H)continue;const k=(y*W+X)*4,a=c[3]??1,b=o[k+3]/255,q=a+b*(1-a);for(let e=0;e<3;e++)o[k+e]=(c[e]*a+o[k+e]*b*(1-a))/q;o[k+3]=q*255}};
const fill=(o,fn)=>{for(let Y=0;Y<H;Y++)for(let x=0;x<W;x++){const c=fn(x,Y);if(c)dot(o,x,Y,c)}};
/** The flame that burns the wrong way up. It pours down, and its smoke sinks and creeps off over the ground. */
function burning(f,S,R){const o=pic(),T=S.frames/S.fps,t=f/S.fps,w=f/S.frames;
 for(let i=0;i<8;i++){const k=(w+i/8)%1,side=i%2?1:-1,x=15+side*(4+k*(9+hash(i,3)*4)),y=.5+Math.sin(k*3)*1.4;dot(o,x,y,[...INK,.5*Math.sin(k*Math.PI)],2)}
 // the last picture flows into the first: the flame of the next round fades in over that of this one
 fill(o,(x,Y)=>shade(field(x,Y,t+3,R,{})*(1-w)+field(x,Y,t+3-T,R,{})*w));
 const n=Math.round(5+R*9),speed=R>.5?2:1;for(let i=0;i<n;i++){const k=(w*speed+hash(i,8))%1,x=15.5+(hash(i,1)*2-1)*(6.5+R*4)*(1+k*.3),y=(8+hash(i,2)*18)*(1-k*k);dot(o,x,y,k<.4?ICE:k<.75?PALE:COLD,k<.5&&i%3==0?2:1)}return o}
/** It flares once, goes gray and falls as ash, straight down. */
function pop(f,S){const o=pic(),t=f/S.fps,u=f/S.frames,k=sm(.12,.42,u);if(u<.5)fill(o,(x,Y)=>{const c=shade(field(x,Y+k*k*10,t+9,1,{thin:u<.12?-.4*(u/.12):-.4+k*1.15,short:0}),0,sm(.06,.28,u));return c&&hash(x>>1,Y>>1,5)>k*1.15-.2?c:null});
 for(let i=0;i<54;i++){const at=t-.18-hash(i,1)*.3;if(at<0)continue;const y=(3+30*hash(i,2))-at*at*44-at*4,x=15.5+(hash(i,3)*2-1)*(8+at*3)+Math.sin(at*5+i),low=y<=.5,a=low?cl(1.5-(t-.5)*1.7):1;if(a>0)dot(o,x,Math.max(low?hash(i,5)*2:.5,y),[...sh(ASH,.55+hash(i,6)*.75),a],hash(i,4)>.62?2:1)}return o}
/** The same lamp that Sorrow carries. low: its foot, open: how far its floor is still away, slim: seen through a slit. */
function lamp(o,cx,low,swing,open,slim,t){const I=(k,x,y)=>sh(hash(x+40,y+40,7)>.88?[112,80,58]:[104,99,99],k*(.86+hash(x+9,y+9)*.3)),put=(x,y,c)=>{const X=cx+x*slim+swing*(1-y/24);dot(o,X,low+y,c)};if(slim<.12){for(let y=2;y<20;y++)dot(o,cx,low+y,y>4&&y<14?[255,236,170]:I(1,0,y));return}
 const row=(y,a,k)=>{for(let x=-a;x<=a;x++)put(x,y,I(x==-a?k*1.25:x==a?k*.65:k,x,y))};row(16,5,1.15);row(17,5,.8);row(18,3,1);row(19,3,.75);for(const x of[-1,1])for(let y=20;y<23;y++)put(x,y,I(1,x,y));put(0,23,I(1.1,0,23));for(let y=2;y<16;y++){put(-5,y,I(1.2,-5,y));put(5,y,I(.7,5,y))}
 if(open<1){const d=-Math.round(open*7);for(const[y,k]of[[1,1.1],[0,.75]])for(let x=-5;x<=5;x++)put(x,y+d,I(k,x,y))}}
/** The same fire as in Sorrow's lamp, w wide and h high, standing on y0. */
function upright(o,cx,y0,w,h,t){fill(o,(x,Y)=>{const v=(Y-y0+.5)/h;if(v<0||v>1.1)return null;const mid=cx+Math.sin(t*7+v*4.2)*v*w*.2,wide=w/2*Math.min(1,.62+v*1.7)*Math.max(0,1-Math.max(0,v-.28)/(.7+.1*Math.sin(t*13+1)))**.8+(noise(x*.5,(Y-t*26)*.3,4)-.5)*w*.16,q=1-Math.abs(x-mid)/Math.max(.01,wide);if(wide<.35||q<-.12)return null;if(q<0)return w>9?[96,48,22,.8]:null;return q>.52&&v<.6?[255,250,216]:q>.2&&v<.82?GOLD:AMBER})}
/** It is turned the right way up, is gold, and shuts into a lamp that lifts it out of the world. */
function saved(f,S){const o=pic(),t=f/S.fps,a=f/12,swing=a<2?0:Math.sin((a-2)*5)*2.2*Math.exp(-(a-2)*.7);
 if(a<.62){const g=sm(.05,.5,a);fill(o,(x,Y)=>shade(field(x,Y-sm(.3,.62,a)*4,t+5,0,{thin:sm(.3,.62,a)*.8,short:sm(.3,.62,a)*16}),g));}
 const rise=Math.round(sm(2.25,3.5,a)*37),slim=1-sm(3.15,3.55,a),k=sm(.55,.95,a),in_=sm(1.05,1.7,a),low=6+rise,base=a<1.7?8-2*0:low+2;
 if(a>=.55&&slim>.12)upright(o,15.5+swing*.7,a<1.9?mix([20],[8],sm(.55,1.1,a))[0]:low+2,(4+11*k-7.6*in_)*Math.max(.2,slim),(5+25*k-19*in_),t);
 if(a>=1&&slim>.01)lamp(o,15.5,a<1.75?low+Math.round((1-sm(1.1,1.72,a))*34):low,swing,1-sm(1.72,1.95,a),Math.min(slim,.05+sm(1,1.2,a)),t);
 for(let i=0;i<14;i++){const q=a*1.1-.5-hash(i,2)*1.5;if(q>0&&q<1)dot(o,15.5+(hash(i,1)*2-1)*11*(1-q*.6),4+q*40+hash(i,3)*10,mix([255,246,206],AMBER,q),q<.4&&i%3==0?2:1)}
 if(a>=1.95)for(let x=-4;x<=4;x++)if(rise<9)dot(o,15.5+x,0,[...GOLD,.35*(1-rise/9)]);return o}
export const frame=(name,f)=>{const S=STATES[name];return name=='pop'?pop(f,S):name=='saved'?saved(f,S):burning(f,S,{calm:0,uneasy:.34,restless:.67,ending:1}[name])};
// soot on the ground: calm, near the end, gold and shrinking; cold sparks crawl outward in it, inward when it is saved
export const SOOTS={calm:{row:0,frames:16,fps:8,loop:true},ending:{row:1,frames:16,fps:12,loop:true},saved:{row:2,frames:16,fps:12}},SW=36;
export const soot=(name,f)=>{const o=new Uint8ClampedArray(SW*SW*4),w=f/16,g=name=='saved'?sm(0,.3,w):0,R=name=='saved'?13*(1-sm(.15,.95,w)):13;for(let y=0;y<SW;y++)for(let x=0;x<SW;x++){const a=Math.atan2(y-17.5,x-17.5),d=Math.hypot(x-17.5,y-17.5),r=R*(.7+.5*noise(Math.cos(a)*2.4+4,Math.sin(a)*2.4+4));if(d>r||r<.6)continue;const arm=noise(Math.cos(a)*3+20,Math.sin(a)*3+20,d*.12),dir=name=='saved'?-1:1,k=((d*.5-dir*w*6*(name=='calm'?1:2)+fl(arm*9))%6+12)%6,c=arm>.56&&k<1?[...mix(d<r*.6?PALE:COLD,GOLD,g),.95]:[...INK,(.66-.4*d/r)*(noise(x*.6,y*.6)>.35?1:.6)];o.set([c[0],c[1],c[2],c[3]*255],(y*SW+x)*4)}return o};
export const halo=()=>{const o=new Uint8ClampedArray(4096);for(let y=0;y<32;y++)for(let x=0;x<32;x++){const k=fl(cl(1-Math.hypot(x-15.5,y-15.5)/16)*6)/6;o.set([255,255,255,k*k*255],(y*32+x)*4)}return o};
export const sheet=(names,make,w,h,rows)=>{const o=new Uint8ClampedArray(w*COLS*h*rows*4);for(const[n,S]of Object.entries(names))for(let f=0;f<S.frames;f++){const p=make(n,f),X=f%COLS*w,Y=(S.row+fl(f/COLS))*h;for(let y=0;y<h;y++)o.set(p.subarray(y*w*4,(y+1)*w*4),((Y+y)*w*COLS+X)*4)}return o};
if(process.argv[1]&&realpathSync(process.argv[1])==fileURLToPath(import.meta.url)){const D=new URL('../game/textures/grave/',import.meta.url);fs.mkdirSync(D,{recursive:true});const w=(n,W2,o)=>fs.writeFileSync(new URL(n,D),png(W2,o.length/4/W2,o));w('flame.png',W*COLS,sheet(STATES,frame,W,H,ROWS));w('soot.png',SW*COLS,sheet(SOOTS,soot,SW,SW,3));w('halo.png',32,halo());
 fs.writeFileSync(new URL('grave.json',D),JSON.stringify({pixels_per_block:16,flame:{file:'flame.png',width:W,height:H,columns:COLS,rows:ROWS,states:STATES},soot:{file:'soot.png',width:SW,height:SW,columns:COLS,rows:3,states:SOOTS},halo:{file:'halo.png',width:32,height:32,middle:22,size:44,alpha:.3,color:PALE,saved_color:GOLD}},null,2)+'\n');console.log(ROWS,'rows',Object.entries(STATES).map(([k,s])=>k+' '+(s.frames/s.fps).toFixed(2)+' s').join(', '))}
