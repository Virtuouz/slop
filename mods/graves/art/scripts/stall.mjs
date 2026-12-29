// The screen on which Sorrow sells graves back: the pall from its own back, held by a girth of its saddle's leather, with the
// rider's mask on top.     node stall.mjs     writes art/game/textures/gui/sorrow.png
import fs from'node:fs';import{png,sh,mix,noise,hash,cl}from'./lib.mjs';import{mask,MW,MH,PALL_CLOTH as PALL,BRASS_THREAD as BRASS}from'./sorrow.mjs';
const W=512,H=256,o=new Uint8ClampedArray(W*H*4),fl=Math.floor;let seed=515;const r=()=>hash(seed++,7,3);
const put=(x,y,c,a=255)=>o.set([...c.map(v=>cl(v,0,255)),a],(y*W+x)*4),at=(x,y)=>[...o.subarray((y*W+x)*4,(y*W+x)*4+3)];
const box=(x,y,w,h,f)=>{for(let j=0;j<h;j++)for(let i=0;i<w;i++){const c=f(i,j);if(c)put(x+i,y+j,c)}};
export const PANEL={w:304,h:220,top:14,girth:16,hem:16};
const{w:PW,h:PH,top:T,girth:G,hem:HEM}=PANEL,RED=[112,54,38];
// ---------------------------------------------------------------- the pall, in folds, wet and torn at its lower end
const fold=[];while(fold.length<PW){const n=5+fl(r()*9),a=1.1+r()*.12,b=.76+r()*.1;for(let i=0;i<n;i++)fold.push(a+(b-a)*(i/(n-1))**1.4)}
const torn=[];let t=0;for(let i=0;i<PW;i++){if(i%3==0)t=r()*r()*(HEM-2);torn.push(fl(t+r()*2))}
box(0,T,PW,PH-T,(x,y)=>{const end=PH-T-torn[x];if(y>=end)return null;const bend=fl(noise(y*.05,9)*5);let q=.62*fold[(x+bend)%PW]*(.94+r()*.12);if(noise(x*.35,y*.07)>.76)q*=.86;q*=1-.3*cl((y-150)/60);if(y==end-1)q*=1.5;if(x==0||x==PW-1)q*=.6;return sh(PALL,q)});
// its woven border, with threads missing
const woven=(x,y,n,down)=>{for(let i=0;i<n;i++)for(let k=0;k<4;k++){const X=down?x+k:x+i,Y=down?y+i:y+k;if(o[(Y*W+X)*4+3]&&hash(i>>2,k,x+y)<.86)put(X,Y,(k==0||k==3||(i+k)%3==0)?sh(BRASS,.6+r()*.4):sh(PALL,.4))}};
woven(3,T+G,PH-T-G-HEM,true);woven(PW-7,T+G,PH-T-G-HEM,true);woven(3,PH-HEM-4,PW-6,false);
// ---------------------------------------------------------------- hollows sewn into it
const hollow=(x,y,w,h)=>{box(x-2,y-2,w+4,h+4,(i,j)=>{const e=i==0||j==0||i==w+3||j==h+3;if(e)return(i+j)%4<2?sh(BRASS,.62+r()*.2):null;return sh([22,19,24],i==1||j==1?.6:.92+r()*.16)})};
hollow(11,46,114,132);hollow(133,67,162,90);
box(133,67,162,90,(x,y)=>{const i=x%18,j=y%18;return i==0||j==0?[12,10,13]:i==17||j==17?[50,45,52]:sh([33,29,35],.94+r()*.12)});
// ---------------------------------------------------------------- the girth, stitched, with studs of brass
const skin=(w,h,k,base=RED)=>(x,y)=>{let q=k*(.86+r()*.2)*(.9+.2*noise(x*.12,y*.5,w));if(y==0||x==0)q*=1.35;if(y==h-1||x==w-1)q*=.5;if((y==2||y==h-3)&&x%5>1&&x>2&&x<w-3)return sh([172,146,108],.62*k+r()*.1);return sh(base,q)};
const stud=(x,y)=>{for(const[i,j,k]of[[0,0,1.6],[1,0,1.25],[0,1,1.1],[1,1,.7]])put(x+i,y+j,sh(BRASS,k));put(x+2,y+1,[24,16,14]);put(x+1,y+2,[24,16,14])};
box(0,T,PW,G,skin(PW,G,.72));for(const x of[3,PW-6])for(const y of[T+4,T+G-6])stud(x,y);
box(0,T+G,PW,1,x=>sh(at(x,T+G),.55));
// ---------------------------------------------------------------- parts: rows of the list, the button, the slider, the mask
const X=PW+4;let y=0;
for(const k of[0,.62,.95]){box(X,y,114,22,k?skin(114,22,k):(x,j)=>j==21&&x>3&&x<110&&x%4<2?sh(BRASS,.4):null);y+=22}
for(const[k,b]of[[.85,RED],[1.25,RED],[.5,[70,64,66]]]){box(X,y,92,20,skin(92,20,k,b));for(const x of[4,85])stud(X+x,y+9);if(k>1)box(X,y,92,20,(i,j)=>i==0||j==0||i==91||j==19?sh(BRASS,1.45):null);y+=20}
box(X,y,4,20,(i,j)=>sh(BRASS,(i==0||j==0?1.3:.8)*(.9+r()*.2)));y+=20;
{const m=mask('north',MW,MH,r);box(X,y,MW,MH,(i,j)=>{const c=m(i,j);return c&&c.slice(0,3)})}
const D=new URL('../game/textures/gui/',import.meta.url);fs.mkdirSync(D,{recursive:true});fs.writeFileSync(new URL('sorrow.png',D),png(W,H,o));console.log('mask at',X,y);
