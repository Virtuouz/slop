// Concept model: the pale woman with the scythe, a fast duelist. Draft only, nothing in the game.
// A woman first: a face at four texels to the unit, a body at two, a fitted coat, trousers and boots.
// 16 units are one block. She faces -Z, +X is her right. The scythe hangs on its own bone under the root, so that it
// can change hands, be thrown or be left standing; grip_right and grip_left mark where it sits in a fist.
import fs from'node:fs';import{png,FACES}from'./lib.mjs';import{sh,mix}from'./kit.mjs';import{Fine}from'./scythe_woman_lib.mjs';

// ---------------------------------------------------------------- materials
const TEAL=[92,226,204],EMBER=[255,128,32];
const grid=(w,h,r)=>[...Array(w*h)].map(()=>r());
const dim=(c,f)=>f=='down'?sh(c,.6):c;
const cl=(v,a,b)=>Math.max(a,Math.min(b,v));
/** Paints by the place of each texel in the model, so that several boxes read as one surface. */
const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,i,j,w,h,c)}};
/** Her coat: dark, fitted, a closing seam down the front, two dart seams, a soft light on the middle. */
const coat=world((x,y,z,f)=>{let c=[60,51,59];const a=Math.abs(x);c=sh(c,1.1-cl(a/5,0,1)*.28);
 if(f=='north'){if(x>-.1&&x<.45)c=[104,90,92];else if(x>=.45&&x<.95)c=[34,28,34];else if(Math.abs(a-(1.2+Math.abs(y-29)*.13))<.25)c=sh(c,.68)}
 if(f=='south'&&a<.3)c=sh(c,.68);if(f=='up')c=sh(c,1.3);if(f=='down')c=sh(c,.6);return[...sh(c,1+((Math.floor(x*2)*7+Math.floor(y*2)*3+Math.floor(z*2))%5-2)*.012),0]});
/** Sleeves and trousers: smooth cloth with a soft fold here and there. */
const cloth2=(base,fold=5)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>{const u=w>1?i/(w-1):.5;return 1.12-Math.abs(u-.4)*.34}),o=Math.floor(r()*fold);
 return(x,y)=>{let k=col[x];if((y+o+(x>>1))%fold==0)k*=.84;if(f=='down')k*=.6;if(f=='up')k*=1.2;return[...sh(base,k*(.98+r()*.04)),0]}};
/** Old leather: boots, belt, bracer. A lit lip on top, a stitched line under it. */
const leather=(base=[52,40,40])=>(f,w,h,r)=>(x,y)=>{let k=1.08-.2*(y/h);if(y==0)k*=1.55;if(y==2&&x%3&&h>4)k*=1.3;if(x==0||x==w-1)k*=.78;return[...dim(sh(base,k*(.96+r()*.08)),f),0]};
const skin=(k=1,glow=.08)=>(f,w,h,r)=>(x,y)=>{const e=w>2&&(x==0||x==w-1)?.87:1;return[...dim(sh([214,196,192],k*e*(.985+r()*.03)),f),glow]};
/** The cold light from inside: only at the throat, the ribs and one knee. */
const cold=()=>(x,y)=>[...sh(TEAL,y?.75:1),.9];
/** Burnt lacquer, like bark: nearly black, a warm gloss on the upper edge, a ragged lower edge. */
const lacquer=(f,w,h,r)=>{const torn=[...Array(w)].map(()=>Math.floor(r()*3)),seam=1+Math.floor(r()*Math.max(1,w-2));return(x,y)=>{
 if(f!='up'&&f!='down'&&h>4&&y>=h-torn[x])return null;let c=[36,28,32];if(y==0)c=[112,88,92];else if(y==1)c=[68,52,58];else if(x==seam&&y<h*.7)c=[62,46,48];return[...dim(sh(c,.95+r()*.1),f),0]}};
/** Fine thorns. */
const thorn=(f,w,h,r)=>(x,y)=>[...dim(mix([134,112,100],[36,28,32],h>1?Math.min(1,y/(h-1)*1.6):0),f),0];
/** The torn coat tails: long folds, soot to the hem, and a hem that is really in rags. */
const tails=(base,hem)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>[1.16,1.05,.86,.74,.9,1.02][i%6]),torn=[];let t=0;for(let i=0;i<w;i++){if(i%2==0)t=Math.floor(r()*r()*h*.6);torn.push(t+Math.floor(r()*3))}
 return(x,y)=>{if(hem&&y>=h-torn[x])return null;if((f=='east'||f=='west')&&hem)return null;let c=sh(base,col[x]*(.97+r()*.06));if(y>h*.6)c=mix(c,[30,24,28],(y/h-.6)*hem*1.6);return[...dim(c,f),0]}};
const wood=(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>i%3==1?1.14:i%3==2?.84:1),sy=r()*h;return(x,y)=>{let c=sh([148,122,98],col[x]*(.95+r()*.1));
 if((y+x*3)%13==0)c=sh(c,.74);if(Math.abs(y-sy)<4)c=mix(c,[96,32,28],.65);return[...dim(c,f),0]}};
const cord=(f,w,h,r)=>(x,y)=>[...sh((y+x/2|0)%3?[66,46,38]:[40,30,28],.95+r()*.1),0];
/** Black iron, a little rusted, with a thin cold edge that still shows at night. */
const iron=(edge=1)=>(f,w,h,r)=>{const g=grid(w,h,r);return(x,y)=>{let c=sh([66,66,76],(x<2?1.28:.96)+g[y*w+x]*.1);if(g[y*w+x]>.94)c=[88,62,52];
 if((f=='east'||f=='west')&&edge){const u=Math.abs(x-(f=='east'?w-1:0));if((edge>0?u:w-1-u)<2)return g[y*w+x]>.08?[168,200,214,.45]:[110,76,66,0]}return[...dim(c,f),0]}};
const shroud=(base)=>tails(base,1);
/** Hair on the head: fine strands that run from the top down. */
const scalp=(glow=.08)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>[1.04,.93,1,.86,1.07,.97,.8][(i*3+Math.floor(r()*2))%7]);
 return(x,y)=>{let k=col[x]*(f=='down'?.6:1);if(f=='up')k=col[x]*1.04;else if(y<2)k*=1.06;let c=sh([206,220,228],k*(.98+r()*.04));if(k<.9)c=mix(c,[122,150,170],.3);return[...c,glow]}};
/** The fringe, 24 by 20 texels. Each lock: [root x, root y, tip x, tip y, width at the root]. */
const LOCKS=[[10,0,1,15,6],[9,0,4,10,4],[11,0,8,8,3.5],[13,0,19,9,5],[15,0,22.5,16,5],[3,0,0,19,4],[21,0,23.5,19,4]];
const fringe=()=>(x,y)=>{let best=null;for(const[i,[ax,ay,bx,by,wd]]of LOCKS.entries()){if(y>by)continue;const t=y/by,c=ax+(bx-ax)*t*t*.6+(bx-ax)*t*.4,half=wd/2*(1-t*t)+.3,u=(x+.5-c)/half;
  if(Math.abs(u)<=1){const k=(u<-.35?1.07:u>.45?.8:.96)*(i%2?.97:1.02);let col=sh([210,224,231],k);if(k<.9)col=mix(col,[118,148,168],.3);if(t>.75)col=mix(col,[132,198,198],.5);best=[...col,.12]}}
 return best||(y<3?[...sh([206,220,228],.96+(x%3)*.03),.1]:null)};
/** Loose locks and fringe, see-through between the strands. end(u, r): where the strand at u (0..1) ends, 0..1 of the height. */
const locks=end=>(f,w,h,r)=>{const L=[...Array(w)].map((_,i)=>end(w>1?i/(w-1):.5,r,i)*h),col=[...Array(w)].map((_,i)=>[1.05,.9,1,.82,1.09,.95][(i*5+1)%6]);
 return(x,y)=>{if(y>=L[x])return null;const low=y>L[x]-h*.18;let c=sh([208,222,230],col[x]*(.97+r()*.06));if(col[x]<.92)c=mix(c,[118,148,168],.35);if(low)c=mix(c,[128,198,198],.5);return[...c,.1]}};
/** One long tail, painted as one piece over all its segments. from/to: where this segment lies along the tail. */
const HAIR=[...Array(40)].map((_,i)=>{const k=Math.sin(i*91.7)*43758.5453;return k-Math.floor(k)});
const strands=(from,to,length,side)=>(f,w,h,r)=>(x,y)=>{const s=(from+(to-from)*(y+.5)/h)/length,c=(f=='south'||f=='west'?w-1-x:x)+(f=='east'||f=='west'?11:0)+(side<0?5:0),n=HAIR[c%40],m=HAIR[(c*7+3)%40];
 const mid=(w-1)/2,u=Math.abs(x-mid)/(mid||1);
 if(s>1-u*.38-n*.34)return null;                                          // every strand has its own end; the outer ones stop first
 if(s>.52&&(c%3==1&&n<.8||s>.74&&c%2))return null;                        // they part toward the tip
 if(s>.3&&c%5==2&&m<.45)return null;
 const k=[1.04,.9,1,.8,1.08,.95,.87][(c*3+(c>>2))%7];let col=sh([206,221,230],k*(.98+r()*.04));if(k<.9)col=mix(col,[112,146,166],.35);
 const t=cl((s-.45)/.5,0,1);col=mix(col,[104,196,192],t*.85);return[...col,.08+t*t*.45]};

// ---------------------------------------------------------------- her face, four texels to the unit
// As the viewer sees it: left of the picture is her right. 20 texels wide, from the hairline (y 45) to the chin.
const ART=['','','','','','','',
 '....................','..bbbbb......bbbbb..','......bb....bb......','...ssss......ssss...','..LLLLLL....LLLLLL..',
 '...wtpTw....wApaw...','...swTTs....saaas...','...uuuus..n.suuuu...','....uu....n.........','..........n.........',
 '.s.......n.n.....s..','.ss.....o..o....ss..','..ss....lllll...s...','...s...MMMMMM..s....','.......mmhhmm.......',
 '........ssss........','....................','....................'];
const SKIN=[228,212,205],KEY={'.':SKIN,s:[212,193,192],u:[190,162,174],n:[188,166,168],o:[138,108,116],b:[112,100,112],L:[46,32,40],w:[238,236,234],
 t:[84,188,180],T:[40,112,116],p:[20,16,22],A:[255,214,110],a:[240,146,30],l:[150,86,96],M:[96,50,62],m:[174,108,114],h:[198,138,140]};
/** The crust: a thin dark vein from the jaw over her left cheek to the eye, and one branch under it. */
const CRUST=[[[12.5,24],[15,21.5],[17.5,19],[18.6,16],[18.4,12.5],[17.6,10],[16,7]],[[18.4,15],[16,15.6],[14.5,17]],[[17.5,19],[15.5,18.6]]];
const near=(x,y,[a,b],[c,d])=>{const t=cl(((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1),0,1);return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
const face=world((X,Y,Z,f)=>{const col=cl(Math.floor((2.5-X)*4),0,19),row=cl(Math.floor((45-Y)*4),0,24);
 let d=9;for(const[i,line]of CRUST.entries())for(let k=1;k<line.length;k++)d=Math.min(d,near(col+.5,row+.5,line[k-1],line[k])+(i?.35:0));
 const eye=row>=11&&row<=13&&col>=12&&col<=16;
 if(!eye&&X<0&&(d<.95||f=='west'&&Y<41.5)){const n=(col*13+row*7)%19;return n==0&&f=='north'?[196,92,34,.6]:n<5?[64,46,52,0]:[40,29,36,0]}
 let ch=f=='north'?ART[row]?.[col]||'.':'.';let c=KEY[ch]||SKIN,g=.38;
 if(ch=='A'||ch=='a')g=1;else if(ch=='t')g=.45;else if(ch=='.'){const side=Math.abs(col-9.5);if(side>7.5)c=mix(c,KEY.s,.8);if(row>22)c=mix(c,KEY.s,.6);}
 if(!eye&&d<1.9&&X<0)c=mix(c,[134,104,116],.55);
 if(f=='east'||f=='west')c=sh(c,.9);if(f=='up')c=sh(c,.96);if(f=='down')c=sh(c,.72);return[...c,g]});

// ---------------------------------------------------------------- rig
export function build(){
const m=new Fine('scythe_woman',1024,512,84);
const B=(n,p,v)=>m.bone(n,p,v),C=(b,f,s,mat,o)=>m.cube(b,f,s,mat,o);
/** A box centred on x and z. */
const box=(b,x,y,z,s,mat,o)=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,o);
/** A fine thorn in two pieces, bending on to its tip. */
const hook=(b,x,y,z,[l1,l2],[rx,,rz],[bx,,bz])=>{C(b,[x-.5,y,z-.5],[1,l1,1],thorn,{rot:[rx,0,rz],pivot:[x,y,z],inflate:-.25});
 const a=rx*Math.PI/180,c=rz*Math.PI/180,k=l1-.3,q=[x-Math.sin(c)*Math.cos(a)*k,y+Math.cos(c)*Math.cos(a)*k,z+Math.sin(a)*k];C(b,[q[0]-.25,q[1],q[2]-.25],[.5,l2,.5],thorn,{rot:[rx+bx,0,rz+bz],pivot:q})};
B('root',null,[0,0,0]);B('hips','root',[0,23.5,0]);
box('hips',0,22.5,0,[5.5,3,3.5],coat);box('hips',0,24.5,0,[5,3,3.5],coat);
B('waist','hips',[0,26.5,0]);
box('waist',0,26,0,[4.5,5,3],coat);box('waist',0,26.5,0,[5,1,3.5],leather([66,46,40]));box('waist',0,26.5,-1.8,[1,1,.5],leather([120,92,70]));
B('chest','waist',[0,30.5,0]);
box('chest',0,30,0,[5.5,3,3.5],coat);box('chest',0,32.5,0,[6.5,3,4],coat);box('chest',0,35,0,[7.5,1,3.5],coat);box('chest',0,36,0,[5,.5,3],coat);
C('chest',[-.25,36,-1.75],[.5,.5,.5],cold);C('chest',[1,31.5,-2],[1.5,.5,.5],cold);                                      // throat, ribs
// a high collar, open at the front so that chin and throat are free
for(const s of[-1,1]){C('chest',[s*1.6-.25,36,-1.25],[.5,3,3],coat,{rot:[0,0,-s*12],pivot:[s*1.6,36,0]});C('chest',[s*1.5-.5,34.5,-2.25],[1,2.5,.5],coat,{rot:[0,0,-s*24]})}
box('chest',0,36,1.5,[3.5,3,.5],coat);
B('neck','chest',[0,36.5,0]);box('neck',0,36,0,[2,3.5,2],skin(.95,.1));

// ---- head
B('head','neck',[0,39,0]);
const slab=(w,y,h,z)=>C('head',[-w/2,y,z],[w,h,.5-z],face,{px:4});
slab(5,42.75,2.25,-2.5);slab(5,41.25,1.5,-2.25);slab(4.5,40.25,1,-2.5);slab(3.5,39.5,.75,-2.25);slab(2,39,.5,-2.25);slab(1.5,38.75,.25,-2);
C('head',[-.25,40.5,-2.75],[.5,1.25,.5],skin(.97,.14),{px:4,rot:[-9,0,0],pivot:[0,41.75,-2.5]});                        // nose
box('head',0,40.5,1.5,[5.5,4.5,3.5],scalp());box('head',0,39.5,1.6,[4.5,1,3],scalp());box('head',0,45,.2,[5,.5,5],scalp());box('head',0,45.5,.4,[3.5,.5,3.5],scalp());
box('head',0,44.5,-1.9,[5.5,1,1.5],scalp());
for(const s of[-1,1])C('head',[s*2.6-.25,40,0],[.5,5,2],scalp(),{inflate:.05});
// the long fringe: five locks swept away from a parting, each running out to a point; the eyes stay free
C('head',[-3,40.5,-2.85],[6,5,0],fringe,{px:4,name:'fringe'});
for(const s of[-1,1]){C('head',[s*2.6-.25,40.75,-.9],[.5,1.25,.75],skin(.9,.14),{px:4,name:'ear'});C('head',[s*2.95,38,-1.6],[0,7,1],locks((u,r)=>.6+r()*.4),{name:'sideburn'})}
for(const s of[-1,1]){                                                                                                    // loose strands that frame the face
 C('head',[s*2.95-.5,34,-2.45],[1,10.5,0],locks((u,r)=>.55+r()*.45),{rot:[-4,0,s*4],pivot:[s*2.75,44.5,-2.55],name:'lock'});
 box('head',s*2,43,3,[1.5,1.5,1.5],cord)}

// ---- arms
for(const[side,s]of[['right',1],['left',-1]]){
 const x=4.4*s;
 B('arm_'+side,'chest',[x,35,0]);
 box('arm_'+side,x,33.5,0,[2.5,2.5,3],coat);box('arm_'+side,x,27.5,0,[2,7,2.5],cloth2([60,51,59]));box('arm_'+side,x,27,0,[2,1.5,2],cloth2([56,47,55]));
 B('forearm_'+side,'arm_'+side,[x,28,0]);
 box('forearm_'+side,x,23.5,0,[2,5,2],cloth2([58,49,57]));box('forearm_'+side,x,21,0,[1.5,3,2],leather());box('forearm_'+side,x,20,0,[1,1.5,1.5],skin(.95));
 // the hand: palm outside the shaft, four fingers under it and up its far side, the thumb over it
 B('hand_'+side,'forearm_'+side,[x,20.5,0]);
 const y=20.5,h=skin(1,.1);
 C('hand_'+side,[x+(s>0?.5:-1.5),y-3.5,-1.25],[1,4,2.5],leather([46,34,36]));
 B('f1_'+side,'hand_'+side,[x+s*.9,y-3.25,0]);B('f2_'+side,'f1_'+side,[x-s*1,y-3.25,0]);
 for(let i=0;i<4;i++){const z=-1.25+i*.65,l=[0,.5,.5,-.5][i];
  C('f1_'+side,[x+(s>0?-1:-1),y-3.5,z],[2,.5,.5],skin(i%2?.92:1,.1));C('f2_'+side,[x-s*1.1-.25,y-3.5,z],[.5,2+l,.5],skin(i%2?.9:.98,.1))}
 B('thumb_'+side,'hand_'+side,[x+s*.9,y-.9,-1]);C('thumb_'+side,[x+(s>0?-1:-1),y-1.25,-1.5],[2,.5,1],h);
 B('grip_'+side,'hand_'+side,[x,y-2.2,0]);
}
// ---- the growth: thin lacquer plates lying close along the left shoulder and arm, a few fine thorns at their ends
B('pauldron_left','chest',[-4,35,0]);
C('pauldron_left',[-5.5,36,-1.75],[3,.5,3.5],lacquer,{rot:[0,0,14]});C('pauldron_left',[-6.25,35,-1.75],[2.5,.5,3.5],lacquer,{rot:[0,0,40]});
C('pauldron_left',[-6,33.5,-2],[.5,2.5,4],lacquer,{rot:[0,0,8]});C('pauldron_left',[-4.5,33.5,-2.25],[2.5,2.5,.5],lacquer,{rot:[0,0,16]});C('pauldron_left',[-3.75,35.5,-2.25],[2,1.5,.5],lacquer,{rot:[0,0,-24]});
hook('pauldron_left',-5.6,36,.5,[3,2.5],[20,0,40],[12,0,-34]);hook('pauldron_left',-4.8,36.3,1.2,[2.5,2],[40,0,16],[20,0,-20]);
for(const[y,z]of[[31.5,0],[29.5,.25],[27.5,0]])C('arm_left',[-5.9,y,-1.5+z],[.5,3,3],lacquer,{rot:[0,0,-7]});
for(const[y,w]of[[25.5,3],[23.5,2.5],[21.5,2]])C('forearm_left',[-5.75,y,-1.25],[.5,3,w],lacquer,{rot:[0,0,-8]});
C('forearm_left',[-5.4,23,-1.5],[2,4,.5],lacquer,{rot:[0,0,6]});
hook('arm_left',-5.6,29,.8,[2,1.5],[30,0,52],[10,0,-30]);hook('forearm_left',-5.5,25,.8,[2,1.5],[36,0,44],[14,0,-28]);hook('forearm_left',-5.4,23,.9,[2,1.5],[52,0,36],[10,0,-20]);

// ---- legs: trousers into tall boots
for(const[side,s]of[['right',1],['left',-1]]){
 const x=1.6*s,dark=cloth2([50,42,48],7);
 B('leg_'+side,'hips',[x,23.5,0]);
 box('leg_'+side,x,18,0,[3,6.5,3],dark);box('leg_'+side,x,12,0,[2.5,6.5,2.5],dark);
 B('shin_'+side,'leg_'+side,[x,12.5,0]);
 box('shin_'+side,x,11,0,[2,2.5,2],dark);box('shin_'+side,x,6,.1,[2.5,5.5,2.5],leather());box('shin_'+side,x,1.5,0,[2,5,2],leather());box('shin_'+side,x,10.5,0,[3,1,3],leather([74,54,46]));
 if(s>0)C('shin_right',[x-.5,12,-1.5],[1,.5,.5],cold);
 B('foot_'+side,'shin_'+side,[x,2,0]);
 box('foot_'+side,x,0,-1,[2.5,1.5,4],leather([46,36,36]));box('foot_'+side,x,.5,.2,[2.5,2,2.5],leather());box('foot_'+side,x,0,-3.3,[1.5,1,1],leather([46,36,36]));
}
// ---- the torn coat tails from the hips: they lie against the back and sides, the front stays open
const chain=(name,parent,x,y,z,parts,base)=>{let p=parent,top=y;parts.forEach(([w,h],i)=>{const n=name+'_'+(i+1),end=i==parts.length-1;B(n,p,[x,top,z]);
 C(n,[x-w/2,top-h-.5,z-.25],[w,h+1,.5],tails(base,end?1:0),{inflate:i%2?-.06:0});p=n;top-=h})};
chain('shroud_right','hips',1.5,26.5,1.9,[[3.5,6],[4,6],[4,6],[3.5,5]],[66,52,60]);
chain('shroud_left','hips',-1.5,26.5,2.1,[[3.5,6],[4,6],[3.5,6],[3,5]],[56,44,52]);
chain('rag_right','hips',3.2,26.5,.8,[[2.5,6],[2.5,6],[2.5,6]],[70,56,62]);
chain('rag_left','hips',-3.2,26.5,1,[[2.5,6],[2.5,7],[2,6]],[50,40,48]);
chain('tabard','hips',2.2,26.5,-1.9,[[2,4],[1.5,5]],[84,66,70]);
// ---- two long tails of hair, tied high at the back of the head and close to it, painted as one fall each
const LEN=[3,5,6,7,7,7,6],WIDE=[2.5,3.5,4.5,5,5,4.5,4],total=LEN.reduce((a,b)=>a+b);
for(const[side,s]of[['right',1],['left',-1]]){
 const x=2.4*s,y=43.6,z=3.2;let p='head',top=y,at=0;
 LEN.forEach((h,i)=>{const n=i<6?`tail_${side}_${i+1}`:`tail_${side}_tip`;B(n,p,[x,top,z]);const over=i?1.5:0,w=WIDE[i];
  const paint=strands(at-over,at+h+1,total+1,s);
  C(n,[x-w/2,top-h-1,z],[w,h+1+over,0],paint,{name:'hair'});
  if(i<6)C(n,[x,top-h-1,z-(w-1)/2],[0,h+1+over,w-1],paint,{name:'hair_side',rot:[0,s*(i%2?16:-10),0],pivot:[x,top,z]});
  if(i>0&&i<5)C(n,[x-w/2+.5,top-h-1,z+.6],[w-1,h+1+over,0],strands(at-over,at+h+1,total+1,-s),{name:'hair_back',rot:[0,s*24,0],pivot:[x,top,z]});
  p=n;top-=h;at+=h});
}
// the scythe, built upright around its lower grip
const gx=11,gy=19,gz=-1;
B('scythe','root',[gx,gy,gz]);
const sc=(f,s,mat,o={})=>C('scythe',[gx+f[0],gy+f[1],gz+f[2]],s,mat,{...o,pivot:o.pivot&&[gx+o.pivot[0],gy+o.pivot[1],gz+o.pivot[2]]});
// a crooked bough: each length leans its own way
sc([-.75,-15,-.75],[1.5,13,1.5],wood,{rot:[-3,0,2]});sc([-.75,-3,-.75],[1.5,12,1.5],wood);sc([-.75,8,-.5],[1.5,12,1.5],wood,{rot:[3,0,-2]});
sc([-.75,19,-.2],[1.5,12,1.5],wood,{rot:[-2,0,1]});sc([-.75,30,-.6],[1.5,8,1.5],wood,{rot:[2,0,0]});
sc([-1,-2,-1],[2,5,2],cord);sc([-1,13,-.8],[2,4,2],cord);sc([-.5,5,.6],[1,1,3],wood,{rot:[18,0,0]});            // two grips and a peg
sc([-1.5,34,-1.5],[3,4,3],iron(0));sc([-1.5,31,-1.3],[3,2,3],cord);
sc([-.5,-21,-.5],[1,6,1],iron(0));sc([-1,-16,-1],[2,2,2],iron(0));                                              // butt spike
// the head: a long jaw of black iron that bends down to a hook, toothed on the inside
const blade=[[36.5,-1,7],[38,-7,7],[37.5,-13,6],[35,-18,5],[30.5,-22,4],[24,-23.5,2]];
for(let i=1;i<blade.length;i++){const[y0,z0,wd]=blade[i-1],[y1,z1]=blade[i],dy=y1-y0,dz=z1-z0,len=Math.round(Math.hypot(dy,dz))+1,a=Math.atan2(dz,dy)*180/Math.PI,my=(y0+y1)/2,mz=(z0+z1)/2;
 // turned so that its height runs along the curve; its depth then lies across it, the edge on the inner side
 sc([-.5,my-len/2,mz-wd/2],[1,len,wd],iron(i%2?1:1),{rot:[a,0,0],pivot:[0,my,mz]});}
for(const[i,f,l]of[[1,.45,4],[2,.25,3],[2,.8,4],[3,.5,3],[4,.4,3]]){const[y0,z0,w0]=blade[i-1],[y1,z1]=blade[i],d=Math.hypot(y1-y0,z1-z0),uy=(y1-y0)/d,uz=(z1-z0)/d;
 let ny=-uz,nz=uy;if(ny*(24-y0)+nz*(-8-z0)<0){ny=-ny;nz=-nz}const y=y0+(y1-y0)*f+ny*(w0/2-1),z=z0+(z1-z0)*f+nz*(w0/2-1),a=Math.atan2(nz+uz*.6,ny+uy*.6)*180/Math.PI;
 sc([-.5,y,z-.5],[1,l,1],iron(0),{rot:[a,0,0],pivot:[0,y,z]});}
sc([-.5,37,.5],[1,3,6],iron(1),{rot:[-24,0,0],pivot:[0,38,1]});sc([-.5,35.5,3.5],[1,2,4],iron(0),{rot:[34,0,0],pivot:[0,37,4]});   // back hook

B('scythe_rag_fine','scythe',[gx,gy+32,gz]);
sc([.6,24,-.5],[1,8,2],shroud([96,52,46],{soot:1,hem:1}));m.bones.at(-1);
{const c=m.bones.find(b=>b.name=='scythe'),r=c.cubes.pop(),b=m.bones.find(b=>b.name=='scythe_rag_fine');r.name=b.name;b.cubes.push(r)}
m.pack();anims(m);return m}

// ---------------------------------------------------------------- posing
const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),
 len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],perp=(v,axis)=>unit(sub(v,mul(axis,dot(v,axis))));
/** Rotation from two of its columns: where the bone's own up and back should point. */
const basis=(y,back)=>{const Y=unit(y),Z=perp(back,Y),X=cross(Y,Z);return[X,Y,Z]};          // columns
function poser(m){
 const bone=n=>m.bones.find(b=>b.name==n),P={};m.pose=P;
 const rotOf=n=>{const M=m.matrix(bone(n));return[0,1,2].map(j=>[M[j],M[4+j],M[8+j]])};
 const at=(n,p)=>{const M=m.matrix(bone(n));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const set=(n,k,v)=>{(P[n]??={})[k]=v};
 /** Turns a bone so that its world rotation becomes the given columns. */
 const orient=(n,cols)=>{const R=rotOf(bone(n).parent),L=cols.map(c=>R.map(a=>dot(a,c)));   // L[j][i]
  const y=Math.asin(Math.max(-1,Math.min(1,-L[0][2]))),x=Math.atan2(L[1][2],L[2][2]),z=Math.atan2(L[0][1],L[0][0]),D=180/Math.PI;set(n,'r',[x*D,y*D,z*D])};
 const aim=(n,dir,back=[0,0,1])=>orient(n,basis(mul(dir,-1),back));                 // the bone hangs along dir
 /** Two bones reaching for a point; knee or elbow goes toward pole. */
 const reach=(up,low,end,target,pole,flip)=>{const s=at(bone(up).parent,bone(up).pivot),a=len(sub(bone(low).pivot,bone(up).pivot)),b=len(sub(bone(end).pivot,bone(low).pivot));
  let d=sub(target,s),l=Math.min(a+b-.05,Math.max(Math.abs(a-b)+.05,len(d)));d=unit(d);const k=(a*a-b*b+l*l)/(2*l),h=Math.sqrt(Math.max(0,a*a-k*k)),q=perp(pole,d),
   e=add(s,add(mul(d,k),mul(q,h))),t=add(s,mul(d,l)),back=mul(q,flip);aim(up,unit(sub(e,s)),back);aim(low,unit(sub(t,e)),back);return unit(sub(t,e))};
 /** A chain: every segment gets a wished direction; it slides along the ground instead of going through it. */
 const drape=(names,dirs,back=[0,0,1],floor=.6)=>{names.forEach((n,i)=>{const b=bone(n),kid=bone(names[i+1]),l=kid?len(sub(kid.pivot,b.pivot)):Math.max(...b.cubes.map(c=>b.pivot[1]-c.from[1]));
  let d=unit(typeof dirs=='function'?dirs(i):dirs[i]??dirs.at(-1));const p=at(b.parent,b.pivot);
  if(p[1]+d[1]*l<floor){const dy=Math.max(-1,Math.min(.9,(floor-p[1])/l)),flat=unit([d[0],0,d[2]||.01]);d=add(mul(flat,Math.sqrt(1-dy*dy)),[0,dy,0])}
  aim(n,d,back)})};
 return{P,set,aim,orient,reach,drape,at,bone,rotOf}}

const seq=(p,n)=>[...Array(n)].map((_,i)=>p+'_'+(i+1));
const tail=s=>[...seq('tail_'+s,6),'tail_'+s+'_tip'];
/** Poses the whole body from a description. Angles of spine and head are plain bone rotations. */
function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient}=R;
 set('hips','p',d.hips);set('hips','r',d.hipsR);set('waist','r',d.waist);set('chest','r',d.chest);set('head','r',d.head);set('jaw','r',d.jaw||[0,0,0]);
 for(const s of['right','left']){const f=d.feet[s];reach('leg_'+s,'shin_'+s,'foot_'+s,f.at,f.pole||[s=='right'?.15:-.15,0,-1],-1);
  const a=(f.pitch||0)*Math.PI/180,yw=(f.yaw||0)*Math.PI/180,fw=[-Math.sin(yw),0,-Math.cos(yw)];
  orient('foot_'+s,basis([fw[0]*Math.sin(a),Math.cos(a),fw[2]*Math.sin(a)],[-fw[0]*Math.cos(a),Math.sin(a),-fw[2]*Math.cos(a)]))}
 // the scythe: where the lower grip is, where the shaft runs, where the blade points
 const u=unit(d.scythe.up),fwd=perp(d.scythe.blade,u),Z=mul(fwd,-1),g=d.scythe.at;
 set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1,pole=h.pole||[sx*.7,-.2,1];
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;
   for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);const wrist=add(G,mul(cols[1],2.2));fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,wrist,pole,1)}
   orient('hand_'+s,cols);for(const n of['f1_','f2_','thumb_'])set(n+s,'r',[0,0,0])}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,pole,1);aim('hand_'+s,h.dir||fore,pole);const k=h.open??1;set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k])}}
 for(const s of['right','left'])drape(tail(s),d.tails[s],d.tails.face||[0,.2,1]);
 for(const[n,k]of[['shroud_right','sr'],['shroud_left','sl']])drape(seq(n,4),d.cloth[k]);
 drape(seq('tabard',2),d.cloth.tab,[0,0,1]);drape(seq('rag_right',3),d.cloth.rr);drape(seq('rag_left',3),d.cloth.rl);
 drape(['scythe_rag_fine'],d.cloth.flag||[[0,-1,0]],[0,0,1]);
 const out=m.pose;m.pose=null;return out}

const S=Math.sin,TAU=Math.PI*2;
/** Waiting: her weight on the right leg, the left one loose, shoulders turned against the hips, the head tilted; the scythe
 * hangs low from her right hand and trails behind her. p runs 0..1 through one slow breath; the hair drifts. */
const idle=p=>{const a=p*TAU,b=S(a),w=(i,k=1,o=0)=>S(a-i*.85+o)*k;
 return{hips:[1.3,-.5+b*.2,0],hipsR:[0,-8,-6],waist:[1+b*.5,4,4],chest:[-1-b*1.4,10,5],head:[4+b*.8,-14+S(a+1)*3,-11+S(a)*1.5],jaw:[0,0,0],
  feet:{right:{at:[1.8,2,.8],yaw:-12},left:{at:[-3.6,2,-3.4],yaw:30,pole:[-.45,0,-1]}},
  scythe:{at:[8.2,22+b*.3,-.6],up:[.42,-.36,.83],blade:[.8,.25,-.4]},
  hands:{right:{grip:0,pole:[.7,0,1]},left:{at:[-6,20.6+b*.35,-1.6+S(a+.6)*.4],pole:[-.6,0,1],open:.8+S(a+1)*.12}},
  tails:{face:[0,.1,1],
   right:i=>[[.2,-.45,.87],[.45,-.95,.45],[.3+w(i,.06),-1,.25+w(i,.08,1.6)],[.04+w(i,.1),-1,.06+w(i,.1,1.6)],[-.04+w(i,.16),-1,.08+w(i,.14,1.6)],[.14+w(i,.24),-1,.2+w(i,.18,1.6)],[.34+w(i,.34),-.85,.32+w(i,.22,1.6)]][i],
   left:i=>[[-.2,-.45,.87],[-.45,-.95,.45],[-.28+w(i,.06,2.4),-1,.28+w(i,.08,4)],[-.02+w(i,.1,2.4),-1,.1+w(i,.1,4)],[.06+w(i,.16,2.4),-1,.1+w(i,.14,4)],[-.14+w(i,.24,2.4),-1,.22+w(i,.18,4)],[-.34+w(i,.34,2.4),-.85,.34+w(i,.22,4)]][i]},
  cloth:{sr:i=>[[.08,-1,.14],[.12,-1,.2+w(i,.06)],[.16+w(i,.05),-1,.3+w(i,.1)],[.24+w(i,.08),-.85,.45+w(i,.15)]][i],
   sl:i=>[[-.08,-1,.16],[-.14,-1,.24+w(i,.07,1)],[-.24+w(i,.08,1),-1,.36+w(i,.12,1)],[-.4+w(i,.12,1),-.85,.5+w(i,.17,1)]][i],
   tab:i=>[[.05,-1,-.14],[.08+w(i,.05),-1,-.04+w(i,.08)]][i],
   rr:i=>[[.2,-1,0],[.18+w(i,.07),-1,.08],[.26+w(i,.12),-1,.2]][i],rl:i=>[[-.22,-1,0],[-.2+w(i,.06),-1,.1],[-.32+w(i,.12),-1,.24]][i],flag:[[w(0,.12),-1,.25]]}}};
/** The wide swing: a long step, both hands on the shaft, the blade coming round low in front. Her tails are thrown the other way. */
const swing={hips:[0,-4.5,-2],hipsR:[0,26,-4],waist:[-8,14,3],chest:[-12,22,6],head:[9,-44,-6],jaw:[10,0,0],
 feet:{right:{at:[6.5,2,7],yaw:-60,pitch:14},left:{at:[-6,2,-8.5],yaw:32,pole:[-.45,0,-1]}},
 scythe:{at:[-2.5,27,-7.5],up:[-.93,.02,-.36],blade:[.3,-.16,-.94]},
 hands:{left:{grip:13,pole:[-1,-.6,.5]},right:{grip:-2,pole:[.6,-1,-.1]}},
 tails:{face:[0,.6,1],
  right:i=>[[1,.45,.25],[1,.2,.15],[.95,-.05,.1],[.9,-.25,-.15],[.75,-.3,-.45],[.5,-.2,-.8],[.2,.1,-1]][i],
  left:i=>[[.2,.7,.75],[.55,.35,.8],[.8,.05,.6],[.9,-.2,.4],[.95,-.35,.15],[.9,-.45,-.2],[.7,-.4,-.55]][i]},
 cloth:{sr:[[.3,-1,.3],[.6,-.7,.4],[.85,-.4,.3],[.95,-.15,.05]],sl:[[.1,-1,.5],[.45,-.6,.65],[.8,-.3,.5]],tab:[[.2,-1,-.1],[.45,-.9,.05],[.7,-.6,.15]],
  rr:[[.7,-.75,.1],[.9,-.45,.1]],rl:[[.1,-1,.35],[.4,-.85,.4],[.7,-.6,.35]],flag:[[.6,-.3,.7]]}};
/** Low after a strike: sunk onto the left heel, the right leg stretched far out, the scythe trailing behind in the left hand, face raised. */
const low={hips:[1,-13.5,0],hipsR:[3,-6,-4],waist:[-14,-2,4],chest:[-10,-2,5],head:[40,8,-6],jaw:[6,0,0],
 feet:{right:{at:[22,2,1],yaw:-70,pole:[.1,1,-.4]},left:{at:[-4,2,-5],yaw:24,pole:[-.8,.3,-.8]}},
 scythe:{at:[-11,10,10],up:[-.93,-.05,.36],blade:[-.3,-.2,-.93]},
 hands:{left:{grip:0,pole:[-.6,.8,-.1]},right:{at:[10,5,-10],dir:[.25,-.75,-.6],pole:[1,.6,.2],curl:[-20,0,8]}},
 tails:{face:[0,1,.3],
  right:i=>[[1,.45,.3],[1,-.1,.35],[.8,-.6,.35],[.7,-.7,.25],[.85,-.5,.05],[1,-.25,-.2],[.9,0,-.45]][i],
  left:i=>[[-.6,.7,.4],[-.7,.25,.65],[-.6,-.35,.7],[-.45,-.7,.55],[-.5,-.6,.6],[-.75,-.3,.55],[-.9,0,.4]][i]},
 cloth:{sr:[[.3,-.8,.5],[.5,-.6,.65],[.7,-.35,.65],[.85,-.2,.5]],sl:[[-.2,-.8,.6],[-.3,-.5,.8],[-.3,-.25,.9],[-.2,-.1,1]],tab:[[0,-1,-.45],[-.1,-.6,-.8]],
  rr:[[.7,-.7,.1],[.9,-.4,.2],[1,-.15,.3]],rl:[[-.5,-.8,.3],[-.6,-.5,.65],[-.6,-.25,.75]],flag:[[0,-1,.3]]}};

function keys(m,frames,length,loop){const k={};let prev={};
 for(const[t,d]of frames){const P=pose(m,d);for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const w=c=='r'&&last?v.map((a,i)=>a-360*Math.round((a-last[i])/360)):v;prev[b+c]=w;((k[b]??={})[c]??=[]).push([+t.toFixed(4),w.map(x=>+x.toFixed(2))])}}
 return{length,loop,keys:k}}
function anims(m){m.anims={idle:keys(m,[...Array(17)].map((_,i)=>[6*i/16,idle(i/16)]),6,'loop'),
 pose_swing:keys(m,[[0,swing]],1,'hold'),pose_low:keys(m,[[0,low]],1,'hold')}}

export function write(m){const dir=new URL('../drafts/new_bosses/scythe_woman/',import.meta.url);fs.mkdirSync(dir,{recursive:true});
 const f=(n,d)=>fs.writeFileSync(new URL(n,dir),d);f('scythe_woman.bbmodel',JSON.stringify(m.bbmodel()));f('scythe_woman.geo.json',JSON.stringify(m.geo()));
 f('scythe_woman.animation.json',JSON.stringify(m.gecko()));f('scythe_woman.png',png(m.tw,m.th,m.tex));f('scythe_woman_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used)}
