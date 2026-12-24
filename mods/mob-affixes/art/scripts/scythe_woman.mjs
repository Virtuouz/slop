// Concept model: the pale woman with the scythe, a fast duelist. Draft only, nothing in the game.
// A woman first: a face at four texels to the unit, a body at two, a closed bodice with a long split coat-skirt; below
// the knee her legs run out into two points of dark horn. A growth spreads over her in three stages: the bones named
// growth_1*, growth_2* and growth_3* are shown one after another (stage 3 shows all three).
// 16 units are one block. She faces -Z, +X is her right. The scythe hangs on its own bone under the root, so that it
// can change hands, be thrown or be left standing; grip_right and grip_left mark where it sits in a fist.
import fs from'node:fs';import{png,FACES}from'./lib.mjs';import{sh,mix}from'./kit.mjs';import{Fine}from'./scythe_woman_lib.mjs';

// ---------------------------------------------------------------- materials
const TEAL=[92,226,204],EMBER=[255,128,32];
const grid=(w,h,r)=>[...Array(w*h)].map(()=>r());
const dim=(c,f)=>f=='down'?sh(c,.6):c;
const cl=(v,a,b)=>Math.max(a,Math.min(b,v));
/** Paints by the place of each texel in the model, so that several boxes read as one surface. */
const EDGE=[108,170,182,.62],VEIN=[196,92,40,.6];
const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,i,j,w,h,c)}};
/** Her coat: dark, fitted, a closing seam down the front, two dart seams, a soft light on the middle. */
const coat=world((x,y,z,f,i,j,w)=>{let c=[60,51,59];const a=Math.abs(x);c=sh(c,1.1-cl(a/5,0,1)*.28);
 if(f=='north'){if(x>-.1&&x<.45)c=[104,90,92];else if(x>=.45&&x<.95)c=[34,28,34];else if(Math.abs(a-(1.2+Math.abs(y-29)*.13))<.25)c=sh(c,.68)}
 if(f=='south'&&a<.3)c=sh(c,.68);if(f=='up')c=sh(c,1.3);if(f=='down')c=sh(c,.6);
 if(f=='north'||f=='south'){if((i==0||i==w-1)&&a>1.2)return[...EDGE];if(Math.abs(x-1.1*Math.sin(y*.8)+.9)<.2&&Math.floor(y*2)%9<6)return[...VEIN]}
 return[...sh(c,1+((Math.floor(x*2)*7+Math.floor(y*2)*3+Math.floor(z*2))%5-2)*.012),0]});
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
/** Horn that has grown onto the blade: dark at the root, a pale point, ridged. */
const bone_=(f,w,h,r)=>(x,y)=>{let c=x==0?[112,82,80]:[54,38,44];if(y<3&&w<=2)c=[190,164,150];return[...dim(c,f),0]};
const paleClaw=(f,w,h,r)=>(x,y)=>[...dim(sh(y<h*.45?[206,180,156]:[150,116,96],x==0?1.08:.9),f),.14];
/** Fine thorns. */
const thorn=(f,w,h,r)=>(x,y)=>[...dim(mix([134,112,100],[36,28,32],h>1?Math.min(1,y/(h-1)*1.6):0),f),0];
/** The torn coat tails: long folds, soot to the hem, and a hem that is really in rags. */
const tails=(base,hem)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>[1.16,1.05,.86,.74,.9,1.02][i%6]),torn=[];let t=0;for(let i=0;i<w;i++){if(i%2==0)t=Math.floor(r()*r()*h*.6);torn.push(t+Math.floor(r()*3))}
 const vein=1+Math.floor(r()*Math.max(1,w-2));
 return(x,y)=>{if(hem&&y>=h-torn[x])return null;if((f=='east'||f=='west')&&hem)return null;
 if(hem&&y==h-torn[x]-1&&(f=='north'||f=='south'))return[...EDGE];if((f=='north'||f=='south')&&w>2&&x==vein+((y>>2)%2)&&y%11<7&&y>h*.3)return[...VEIN];let c=sh(base,col[x]*(.97+r()*.06));if(y>h*.6)c=mix(c,[30,24,28],(y/h-.6)*hem*1.6);return[...dim(c,f),0]}};
const wood=(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>i%3==1?1.14:i%3==2?.84:1),sy=r()*h;return(x,y)=>{let c=sh([148,122,98],col[x]*(.95+r()*.1));
 if((y+x*3)%13==0)c=sh(c,.74);if(Math.abs(y-sy)<4)c=mix(c,[96,32,28],.65);return[...dim(c,f),0]}};
const cord=(f,w,h,r)=>(x,y)=>[...sh((y+x/2|0)%3?[66,46,38]:[40,30,28],.95+r()*.1),0];
/** Black iron, a little rusted, with a thin cold edge that still shows at night. */
const iron=(edge=1)=>(f,w,h,r)=>{const g=grid(w,h,r);return(x,y)=>{let c=sh([66,66,76],(x<2?1.28:.96)+g[y*w+x]*.1);if(g[y*w+x]>.94)c=[88,62,52];
 if((f=='east'||f=='west')&&edge){const u=Math.abs(x-(f=='east'?w-1:0));if((edge>0?u:w-1-u)<2)return g[y*w+x]>.08?[168,200,214,.45]:[110,76,66,0]}return[...dim(c,f),0]}};
const shroud=(base)=>tails(base,1);
/** Hair on the head: fine strands that run from the top down, pale blue-green with a faint light of their own. */
const HAIRC=[190,228,228],HAIRD=[104,168,178];
const scalp=(glow=.24)=>(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>[1.05,.93,1,.85,1.08,.97,.8][(i*3+Math.floor(r()*2))%7]);
 return(x,y)=>{let k=col[x]*(f=='down'?.7:1);if(f=='up')k=col[x]*1.04;let c=sh(HAIRC,k*(.98+r()*.04));if(k<.9)c=mix(c,HAIRD,.4);return[...c,glow]}};
/** The fringe, 24 by 20 texels: each lock [root x, root y, tip x, tip y, width]. Long over the overgrown half. */
const LOCKS=[[10,0,1,17,5],[9,0,3,9,4],[10,0,6,8,3],[11,0,14,11,4],[12,0,19.5,15,5],[13,0,21.5,19,4],[3,0,0,19,4],[21,0,23.5,19,3.5]];
const fringe=()=>(x,y)=>{let best=null;for(const[i,[ax,ay,bx,by,wd]]of LOCKS.entries()){if(y>by)continue;const t=y/by,c=ax+(bx-ax)*t*t*.6+(bx-ax)*t*.4,half=wd/2*(1-t*t)+.3,u=(x+.5-c)/half;
  if(Math.abs(u)<=1){const k=(u<-.35?1.07:u>.45?.82:.97)*(i%2?.97:1.02);let col=sh(HAIRC,k);if(k<.9)col=mix(col,HAIRD,.35);if(t>.7)col=mix(col,[108,212,204],.55);best=[...col,.26]}}
 return best||(y<3?[...sh(HAIRC,.96+(x%3)*.03),.24]:null)};
const locks=end=>(f,w,h,r)=>{const L=[...Array(w)].map((_,i)=>end(w>1?i/(w-1):.5,r,i)*h),col=[...Array(w)].map((_,i)=>[1.05,.9,1,.82,1.09,.95][(i*5+1)%6]);
 return(x,y)=>{if(y>=L[x])return null;const low=y>L[x]-h*.22;let c=sh(HAIRC,col[x]*(.97+r()*.06));if(col[x]<.92)c=mix(c,HAIRD,.4);if(low)c=mix(c,[96,210,200],.6);return[...c,low?.45:.26]}};
/** One long tail, painted as one piece over all its segments. from/to: where this segment lies along the tail.
 * dark: the same strands, taken by the growth. */
const HAIR=[...Array(40)].map((_,i)=>{const k=Math.sin(i*91.7)*43758.5453;return k-Math.floor(k)});
const strands=(from,to,length,side,dark)=>(f,w,h,r)=>(x,y)=>{const s=(from+(to-from)*(y+.5)/h)/length,c=(f=='south'||f=='west'?w-1-x:x)+(f=='east'||f=='west'?11:0)+(side<0?5:0),n=HAIR[c%40],m=HAIR[(c*7+3)%40];
 const mid=(w-1)/2,u=Math.abs(x-mid)/(mid||1);
 if(s>1-u*.34-n*.3)return null;                                           // every strand has its own end; the outer ones stop first
 if(s>.64&&(c%3==1&&n<.7||s>.82&&c%2))return null;                        // they part toward the tip
 if(s>.42&&c%5==2&&m<.4)return null;
 const k=[1.05,.92,1,.82,1.09,.96,.87][(c*3+(c>>2))%7];
 if(dark){if(s>.72+n*.2)return null;const vein=c%7==3&&((y>>1)+c)%5<2;return vein&&(y>>3)%3==1?[232,112,36,.85]:[...sh([44,30,42],k*(c%4==0?1.7:1)),0]}
 let col=sh(HAIRC,k*(.98+r()*.04));if(k<.9)col=mix(col,HAIRD,.45);const t=cl((s-.4)/.55,0,1);col=mix(col,[84,208,198],t*.9);return[...col,.24+t*.4]};

// ---------------------------------------------------------------- her face, four texels to the unit
// As the viewer sees it: left of the picture is her right. 20 texels wide, from the hairline (y 45) to the chin.
const ART=['','','','','','','','',
 '...bbbb......bbbb...',
 '..b..............b..',
 '..LLLLL......LLLLL..',
 '.LLwTTwL....LwBBwLL.',
 '...wtqtw....waqaw...',
 '...wtptw....wapaw...',
 '....uuu......uuu....',
 '..rr.....n......rr..',
 '..rr.....n......rr..',
 '.........no.........',
 '....................',
 '........llll........',
 '.......MMMMMM.......',
 '........mhhm........',
 '.........ss.........','',''];
const SKIN=[232,216,212],KEY={'.':SKIN,s:[214,194,196],u:[198,172,184],n:[206,184,184],o:[150,118,128],b:[122,128,140],L:[40,26,38],w:[242,240,240],
 q:[250,255,255],t:[88,200,190],T:[36,104,112],p:[18,16,24],B:[190,96,20],A:[255,214,110],a:[248,152,32],r:[230,192,194],l:[174,96,112],M:[112,54,72],m:[190,110,122],h:[218,150,154]};
const cell=(X,Y)=>[cl(Math.floor((2.5-X)*4),0,19),cl(Math.floor((45+DY-Y)*4),0,24)];
const EYES=(col,row)=>row>=11&&row<=13&&(col>=4&&col<=6||col>=13&&col<=15);
const face=world((X,Y,Z,f)=>{const[col,row]=cell(X,Y);let ch=f=='north'?ART[row]?.[col]||'.':'.';let c=KEY[ch]||SKIN,g=.42;
 if(ch=='a'||ch=='A'||ch=='B')g=1;else if(ch=='t')g=.55;else if(ch=='q')g=.9;else if(ch=='.'){if(Math.abs(col-9.5)>7.5||row>22)c=mix(c,KEY.s,.7)}
 if(f=='east'||f=='west')c=sh(c,.92);if(f=='down')c=sh(c,.74);return[...c,g]});
/** The growth on her face, one layer per stage: a patch at the eye; jaw, cheek and temple; then her whole left half. */
const FACE_RUNS=[null,
 [[[17.5,9],[18,12],[17,15],[16,17]],[[18,11],[16.5,10],[14,9]],[[17,15],[14.5,15.5]]],
 [[[12,24],[15,21.5],[17.5,19],[18.5,15],[19,9],[17,5],[15,3]],[[17.5,19],[14,18],[13,16]],[[18.5,15],[15,16]],[[19,9],[14,7.5],[11.5,9]]],
 [[[10.5,24],[12,20],[11,17],[11.5,13]],[[13,16],[11,14],[9.5,11],[8,9],[6,6]],[[14,9],[11,5],[11.5,1]],[[14,19],[9,23],[6,24]]]];
const near=(x,y,[a,b],[c,d])=>{const t=cl(((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1),0,1);return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
const TAR=[34,24,32],HORNL=[112,76,76],CRACK=[255,128,34];
const faceGrowth=stage=>world((X,Y,Z,f)=>{const[col,row]=cell(X,Y);if(EYES(col,row)||X>1.4&&stage<3)return null;
 let d=9;for(const line of FACE_RUNS[stage])for(let k=1;k<line.length;k++)d=Math.min(d,near(col+.5,row+.5,line[k-1],line[k]));
 // the last stage fills her left half, ragged toward the middle
 const solid=stage==3&&X<-.55-((row*7)%5)*.12&&!(row>=19&&row<=21&&col<14);
 if(!solid&&d>(stage==1?1.15:1.05))return null;const n=(col*13+row*7+stage*5)%17;
 if(d<.55&&n<3&&f=='north')return[...CRACK,.95];if(!solid&&d>.75)return[...HORNL,0];return[...(n<6?[62,44,52]:TAR),0]});
/** Burnt root and tar in thin branching runs over her body, one set per stage, in the model's own front plane.
 * A run is [points..., width at the start]; it thins to its end. */
const RUNS=[null,
 [[[-2.5,35.5],[-1.2,34],[-1.6,32],[-.4,31],1.1],[[-3,35],[-4,33],[-3,31],[-3.8,29],.9],[[-2.5,35.5],[-.6,35.8],[.2,36.6],.7],[[-1.6,32],[-2.8,31],[-2.6,29.5],.6]],
 [[[-3.8,29],[-2.8,27],[-4,24.5],[-3,22.5],[-3.8,20],.9],[[-4,33],[-2.5,32],[-4,28],.6],[[-.4,31],[-1.4,29],[-.2,27],[-1.6,24.5],[-.8,22],1],[[-1.4,29],[-2.6,27],[-2.2,24],.7],[[.2,36.6],[-.6,38],[-.2,39],.6],[[-1.2,34],[.4,33],[1,31.5],.7]],
 [[[1,31.5],[.4,29],[1.8,27],[.8,24],[2.4,21],.9],[[-.2,27],[1.4,26],[2.6,24],.7],[[.4,33],[2,34],[3,33],.8],[[-1.6,24.5],[-3.2,22],[-2,18],[-3.6,15],1],[[-.8,22],[.2,19],[-1,16],.8],[[-2.6,29.5],[-1,28],[-2.4,26],.9],[[-3,35],[-1.8,33],[-3,30],[-1.2,28],1.2],[[1,31.5],[3,29],[3.8,26],[3,23],.7]]];
const runsAt=(u,y,stages)=>{let d=9,w=0;for(const i of stages)for(const run of RUNS[i]){const pts=run.slice(0,-1),wd=run.at(-1);for(let k=1;k<pts.length;k++){const e=near(u,y,pts[k-1],pts[k]),here=wd*(1-.6*(k-1)/(pts.length-1));if(e/here<d){d=e/here;w=here}}}return d};
const veins=stage=>world((x,y,z,f,i,j)=>{const u=f=='east'||f=='west'?x+z*.7:x,v=y-DY,d=runsAt(u+Math.sin(v*2.3)*.22,v,[stage]);if(d>.82)return null;
 const n=(Math.floor(u*4)*5+Math.floor(v*2)*11)%13;if(d<.28&&n<2)return[...CRACK,.9];if(d>.55)return[...HORNL,.06];return[...TAR,0]});
/** The same stuff where it stands off her: twisted, black, a warm edge, a glowing split now and then. */
const root=(f,w,h,r)=>{const g=grid(w,h,r);return(x,y)=>{const i=y*w+x;if(g[i]>.965&&w>1)return[...CRACK,.85];return[...dim(sh(x==0?HORNL:TAR,.85+g[i]*.3),f),0]}};
/** Thick bark of burnt root and horn: ridges that twist round the limb, a thin ember vein here and there. */
const bark=world((x,y,z,f)=>{const t=Math.floor(((x+z)*1.3+Math.sin(y*.8+x)*1.4)),k=((t%4)+4)%4;let c=k==0?[92,62,66]:k==1?[58,40,48]:TAR;
 if(k==2&&((Math.floor(x*2)*5+Math.floor(y*2)*3+Math.floor(z*2))%47+47)%47<2)return[...CRACK,.8];if(f=='down')c=sh(c,.65);if(f=='up')c=sh(c,1.2);return[...c,0]});
/** The same bark with its outer edges rubbed to pale bone-brown, so that the claw arm reads against dark hair. */
const paleEdge=(f,w,h,r,c)=>{const under=bark(f,w,h,r,c);return(x,y)=>(f=='north'||f=='south')&&(x<2||x>=w-2)?[...sh([168,132,108],(x==0||x==w-1?1.12:.86)*(y%5==0?.8:1)),.12]:under(x,y)};
/** Cloth drowned in tar: heavy runs, a lit fold, a ragged lower edge with drips. */
const tarred=end=>(f,w,h,r)=>{const cut=[...Array(w)].map((_,i)=>end?Math.floor(r()*r()*h*.55)+(i%3==1?0:2):0),v=Math.floor(r()*w),col=[...Array(w)].map((_,i)=>[1.5,1.1,.85,1,.75,1.25][(i+v)%6]);
 return(x,y)=>{if(f=='up'||f=='down')return end?null:[...TAR,0];if(y>=h-cut[x])return null;if(x==v&&(y+v)%29<3)return[...CRACK,.75];
  if(end&&y==h-cut[x]-1&&x%2)return[...EDGE];return[...sh([44,30,40],col[x]*(.95+r()*.1)),0]}};
/** Skin of tar stretched between the limbs of the wing: folds, a torn lower edge, a few holes, a thin ember vein. */
const membrane=(f,w,h,r)=>{const cut=[...Array(w)].map((_,i)=>Math.floor(r()*h*.18)+(i%4==3?Math.floor(h*.22):0)),o=Math.floor(r()*7),v=2+Math.floor(r()*Math.max(1,w-4)),hx=Math.floor(r()*w),hy=Math.floor(h*(.55+r()*.2));
 return(x,y)=>{if(y>=h-cut[x]||Math.hypot(x-hx,(y-hy)*.6)<1.8)return null;if(x==v+((y>>2)%3-1)&&y>2&&y<h*.45)return[...CRACK,.7];
  const k=(x+o+(y>>3))%7;let c=k==0?[96,64,70]:k<3?[62,40,50]:k<5?[46,30,40]:[34,23,32];if(y>=h-cut[x]-2)c=[112,62,58];return[...c,y>=h-cut[x]-1?.18:0]}};
const rag=(f,w,h,r)=>{const cut=[...Array(w)].map((_,i)=>h*(.35+.65*r())*(i%3==2?.6:1));return(x,y)=>y>cut[x]||(x*3+y)%11==0?null:(x+(y>>2))%9==4?[190,80,30,.6]:[...sh([42,28,38],1+(x%3)*.12),0]};
/** Dark horn: her legs below the knee. A long lit ridge down the front, fine growth rings. */
const horn=world((x,y,z,f)=>{const a=Math.abs(x)-1.5;let c=[78,58,68];if(f=='north'&&Math.abs(a)<.3)c=[186,156,158];else if(f=='east'||f=='west')c=[98,74,82];
 if(Math.floor(y*2)%5==0)c=sh(c,.72);if(y<4)c=mix(c,[204,184,170],(4-y)/4);if(f=='down')c=sh(c,.6);return[...c,0]});

// ---------------------------------------------------------------- rig
const DY=1;
export function build(){
const m=new Fine('scythe_woman',1024,1024,84);
const B=(n,p,v)=>m.bone(n,p,v),C=(b,f,s,mat,o)=>m.cube(b,f,s,mat,o);
/** A box centred on x and z. */
const box=(b,x,y,z,s,mat,o)=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,o);
/** Boxes of her body over which the growth runs. */
const covered=[],body=(b,x,y,z,s,mat,o)=>{box(b,x,y,z,s,mat,o);covered.push(m.bones.find(q=>q.name==b).cubes.at(-1))};
B('root',null,[0,0,0]);B('hips','root',[0,23.5,0]);
body('hips',0,23,0,[4,2,3],coat);body('hips',0,24.5,0,[3.5,2,2.75],coat);
B('waist','hips',[0,26.5,0]);
body('waist',0,26,0,[3,4,2.5],coat);box('waist',0,26,0,[3.5,1,3],leather([66,46,48]));box('waist',0,26,-1.6,[1,1,.5],leather([134,108,96]));
B('chest','waist',[0,30,0]);
body('chest',0,29.5,0,[3.5,2,2.75],coat);body('chest',0,31,0,[4.5,2.5,3.25],coat);body('chest',0,33,0,[5,2,3],coat);
body('chest',0,34.5,0,[5.5,.5,2.5],coat);for(const s of[-1,1])C('chest',[s*1.9-1.25,34.6,-1.25],[2.5,1,2.5],coat,{rot:[0,0,-s*20]});       // sloping shoulders
C('chest',[-.25,34.75,-1.75],[.5,.5,.5],cold);C('chest',[.5,31.5,-1.9],[1,.5,.5],cold);                                   // throat, ribs
for(const s of[-1,1])C('chest',[s*1.1-.25,35.25,-1],[.5,2,2.25],coat,{rot:[0,0,-s*16],pivot:[s*1.1,35.25,0]});box('chest',0,35.25,1.25,[2.5,2.25,.5],coat);  // collar
C('chest',[-2,32.6,-1.85],[2.5,.5,.5],leather([78,60,70]),{rot:[0,0,-34]});C('chest',[-.5,32.6,-1.9],[2.5,.5,.5],leather([78,60,70]),{rot:[0,0,34]});   // crossed neckline
B('neck','chest',[0,36,0]);body('neck',0,35,0,[1.5,4.5,1.75],skin(.95,.2));

// ---- head
B('head','neck',[0,39,0]);
const SLABS=[[4.5,42.75,2,-2.5],[4.75,41.25,1.5,-2.25],[4.5,40.25,1,-2.5],[3.5,39.5,.75,-2.25],[2.25,39,.5,-2.25],[1.25,38.75,.25,-2]];
const slab=(b,[w,y,h,z],mat,o)=>C(b,[-w/2,y,z],[w,h,.5-z],mat,{px:4,...o});
for(const q of SLABS)slab('head',q,face);
C('head',[-.25,40.75,-2.6],[.5,.75,.25],skin(.99,.3),{px:4,rot:[-9,0,0],pivot:[0,41.5,-2.5]});                          // a small nose
for(const n of[1,2,3]){B(`growth_${n}_face`,'head',[0,39,0]);for(const q of SLABS)slab(`growth_${n}_face`,q,faceGrowth(n),{inflate:.02+n*.02})}
box('head',0,40.5,1.4,[5,4.5,3.5],scalp());box('head',0,39.5,1.5,[4,1,3],scalp());box('head',0,45,.1,[4.5,.5,4.5],scalp());box('head',0,45.5,.3,[3,.5,3],scalp());
box('head',0,44.5,-1.9,[5,1,1.5],scalp());
for(const s of[-1,1])C('head',[s*2.4-.25,40,0],[.5,5,2],scalp(),{inflate:.05});
C('head',[-3,40.5,-2.85],[6,5,0],fringe,{px:4,name:'fringe'});
for(const s of[-1,1]){C('head',[s*2.4-.25,40.75,-.9],[.5,1.25,.75],skin(.9,.3),{px:4,name:'ear'});C('head',[s*2.7,37,-1.6],[0,8,1],locks((u,r)=>.6+r()*.4),{name:'sideburn'});
 C('head',[s*2.7-.75,33,-2.45],[1.5,11.5,0],locks((u,r,i)=>i==1?1:.6+r()*.35),{rot:[-4,0,s*3],pivot:[s*2.6,44.5,-2.55],name:'lock'});
 box('head',s*2.75,43.5,1,[1.5,2,2],leather([44,30,40]))}

// ---- arms: slim, a flared cuff, a small hand
for(const[side,s]of[['right',1],['left',-1]]){
 const x=3.4*s;
 B('arm_'+side,'chest',[x,34.25,0]);
 body('arm_'+side,x,33,0,[2,2,2.25],coat);body('arm_'+side,x,27.5,0,[1.5,6,1.75],cloth2([66,54,66]));
 B('forearm_'+side,'arm_'+side,[x,28,0]);
 body('forearm_'+side,x,24,0,[1.5,4.5,1.5],cloth2([64,52,64]));body('forearm_'+side,x,21.5,0,[2,3,2],cloth2([74,58,68],3));box('forearm_'+side,x,20,0,[1,1.5,1],skin(.95,.2));
 B('hand_'+side,'forearm_'+side,[x,20.5,0]);
 const y=20.5,h=skin(1,.22);
 C('hand_'+side,[x+(s>0?.75:-1.25),y-3.5,-1],[.5,3.5,2],h);
 B('f1_'+side,'hand_'+side,[x+s*.9,y-3.25,0]);B('f2_'+side,'f1_'+side,[x-s*1,y-3.25,0]);
 for(let i=0;i<4;i++){const z=-1+i*.5,l=[0,.5,.5,-.5][i];
  C('f1_'+side,[x-1,y-3.5,z],[2,.5,.5],skin(i%2?.9:1,.22));C('f2_'+side,[x-s*1.1-.25,y-3.5,z],[.5,2+l,.5],skin(i%2?.88:.98,.22))}
 B('thumb_'+side,'hand_'+side,[x+s*.9,y-.9,-.75]);C('thumb_'+side,[x-1,y-1.25,-1.25],[2,.5,.5],h);
 B('grip_'+side,'hand_'+side,[x,y-2.2,0]);
}
// ---- the split coat-skirt: long panels behind, at the sides and at both front edges
const chain=(name,x,y,z,parts,base,side)=>{let p='hips',top=y;parts.forEach(([w,h],i)=>{const n=name+'_'+(i+1),end=i==parts.length-1;B(n,p,[x,top,z]);
 C(n,[x-w/2,top-h-.5,z-.25],[w,h+1,.5],tails(base,end?1:0),{inflate:i%2?-.05:0});
 if(side)C(n,[x+side*w/2-.25,top-h-.5,z-.25-w*.5],[.5,h+1,w],tails(base,end?1:0));p=n;top-=h})};
chain('shroud_right',1.2,25.5,1.7,[[2.5,4.5],[3,4.5],[3.5,4],[3.5,4]],[74,56,72]);
chain('shroud_left',-1.2,25.5,1.9,[[2.5,4.5],[3,4.5],[3.5,4],[3.5,3.5]],[62,48,64]);
chain('rag_right',2.3,25.5,.6,[[1.5,5],[2,5],[2,4.5]],[80,62,76],1);
chain('rag_left',-2.3,25.5,.8,[[1.5,5],[2,5],[2,4]],[58,44,58],-1);
chain('front_right',2.3,25.5,-1.4,[[1,4],[1.5,4],[1.5,3.5]],[90,70,82]);
chain('front_left',-2.3,25.5,-1.5,[[1,4],[1.5,3.5],[1,3.5]],[78,60,74]);
// ---- two heavy tails of hair tied high at the sides of her head
const LEN=[4,5,7,8,8,7,6],WIDE=[2.5,4.5,6,6.5,6,5,3.5],total=LEN.reduce((a,b)=>a+b);
for(const[side,s]of[['right',1],['left',-1]]){
 const x=3*s,y=44.5,z=1;let p='head',top=y,at=0;
 LEN.forEach((h,i)=>{const n=i<6?`tail_${side}_${i+1}`:`tail_${side}_tip`;B(n,p,[x,top,z]);const over=i?1.5:0,w=WIDE[i];
  const layer=(dark,bone,extra)=>{const q=k=>strands(at-over,at+h+1,total+1,k,dark);
   C(bone,[x-w/2,top-h-1,z],[w,h+1+over,0],q(s),{name:'hair',inflate:(i%2?.06:.02)+extra});
   C(bone,[x,top-h-1,z-(w-1)/2],[0,h+1+over,w-1],q(s),{name:'hair_side',rot:[0,s*(i%2?16:-12),0],pivot:[x,top,z],inflate:extra});
   if(i>0&&i<6)C(bone,[x-w/2+.5,top-h-1,z+.8],[w-1,h+1+over,0],q(-s),{name:'hair_back',rot:[0,s*28,0],pivot:[x,top,z],inflate:extra});
   if(i>0&&i<5)C(bone,[x-w/2+.5,top-h-1,z-.8],[w-1,h+1+over,0],q(-s),{name:'hair_front',rot:[0,-s*28,0],pivot:[x,top,z],inflate:extra})};
  if(s<0){const c=`clean_hair_${i+1}`;B(c,n,[x,top,z]);layer(false,c,0);B(`growth_2_hair_${i+1}`,n,[x,top,z]);layer(true,`growth_2_hair_${i+1}`,0)}else layer(false,n,0);
  p=n;top-=h;at+=h});
}
// ---- the growth over her body: flat runs on the clothes first
const bone=n=>m.bones.find(q=>q.name==n);
for(const n of[1,2,3])for(const c of covered){const b=c.name,[x,y,z]=c.from,[w,h,d]=c.size;
 let hit=false;for(let i=0;i<=4&&!hit;i++)for(let j=0;j<=4;j++){const px=x+w*i/4,py=y+h*j/4;if(runsAt(px,py,[n])<1.1||runsAt(px+z*.7,py,[n])<1.1||runsAt(px+(z+d)*.7,py,[n])<1.1){hit=true;break}}
 if(!hit)continue;const g=`growth_${n}_${b}`;if(!bone(g))B(g,b,[...bone(b).pivot]);C(g,[...c.from],[...c.size],veins(n),{inflate:.04+n*.03,rot:[...c.rotation],pivot:[...c.pivot]})}
/** ... and where it stands off her: a crooked run of bars from point to point, thinning to a thorn. */
const branch=(stage,on,pts,th=1,mat=root)=>{const g=`growth_${stage}_${on}`;if(!bone(g))B(g,on,[...bone(on).pivot]);
 for(let i=1;i<pts.length;i++){const a=pts[i-1],b=pts[i],d=b.map((v,k)=>v-a[k]),l=Math.hypot(...d),mid=a.map((v,k)=>(v+b[k])/2),H=Math.round((l+.4)*2)/2,t=Math.max(.5,Math.round(th*(1-(i-1)/(pts.length-.6))*2)/2);
  C(g,[mid[0]-t/2,mid[1]-H/2,mid[2]-t/2],[t,H,t],mat,{rot:[Math.asin(d[2]/l)*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI]})}};
// stage 1: a few hooks at the left shoulder and temple
branch(1,'arm_left',[[-4.2,34.5,0],[-5.2,36,.4],[-5,37.8,.8]],1);branch(1,'arm_left',[[-4,33.5,.8],[-5.6,34.2,1.6],[-6.6,35.6,2]],1);
branch(1,'chest',[[-2.2,35,1],[-3.2,36.8,1.8],[-2.8,38,2.4]],1);branch(1,'head',[[-2.3,42,-1],[-3.4,43.2,-.4],[-3.2,44.8,.4]],.5);
// stage 2: her left arm in a thick sleeve of root, ending in long claws; then down over hip, skirt and leg
const G=(stage,on)=>{const g=`growth_${stage}_${on}`;if(!bone(g))B(g,on,[...bone(on).pivot]);return g};
const lump=(stage,on,x,y,z,sz,a=0,mat=bark)=>C(G(stage,on),[x-sz[0]/2,y-sz[1]/2,z-sz[2]/2],sz,mat,{rot:[0,a*2,a]});
lump(2,'arm_left',-3.9,33,0,[3.5,4.5,3.5],-8);lump(2,'arm_left',-3.8,29.5,0,[3,4,3],6);
lump(2,'forearm_left',-4,26,0,[3.5,4.5,3.5],-7,paleEdge);lump(2,'forearm_left',-4.2,22.5,0,[4.5,4.5,4.5],5,paleEdge);lump(2,'hand_left',-3.9,19.5,0,[3.5,3,3.5],-5,paleEdge);
branch(2,'arm_left',[[-5,33,.5],[-7.6,33.5,1.4],[-8.4,36.5,2]],2);branch(2,'forearm_left',[[-5,26,.5],[-7.8,25,1.4],[-10,27.5,2]],2);
branch(2,'forearm_left',[[-5.5,22,1],[-7.6,19.5,2],[-7.4,15.5,2.6]],1.5);
for(const[dx,dz,l]of[[-2.2,-.8,8],[-.6,-1.6,10],[1,-.4,7]])branch(2,'hand_left',[[-3.9+dx*.6,19,dz],[-4.8+dx*2,19-l*.6,dz*1.6]],2,paleClaw),branch(2,'hand_left',[[-4.8+dx*2,19-l*.6,dz*1.6],[-3.4+dx*1.7,18-l*1.15,dz*1.6-1.6]],1,paleClaw);
branch(2,'neck',[[-1,36,.2],[-1.4,38,.8],[-2.2,39.6,1.2]],.5);branch(2,'head',[[-2.4,44,0],[-3.8,46.2,.6],[-3.4,48,1.4]],1);
/** Tar over one strip of the skirt. */
const drown=(stage,name,n,grow=1)=>{for(let i=1;i<=n;i++){const b=bone(name+'_'+i),c=b.cubes[0],[x,y,z]=c.from,[w,h]=c.size;
 C(G(stage,b.name),[x-grow/2,y,z-.45],[w+grow,h,1.5],tarred(i==n?1:0))}};
drown(2,'front_left',3,1.5);drown(2,'rag_left',3,1);
lump(2,'hips',-2.4,23.5,-.2,[3,4,4],12);branch(2,'hips',[[-2.6,24,-1],[-4.8,22,-1.6],[-6,18,-1.8]],2);
// stage 3: the gown and the other leg too
drown(3,'front_right',3,1.5);drown(3,'rag_right',3,1.5);drown(3,'shroud_left',4,1.5);drown(3,'shroud_right',4,1);
lump(3,'hips',1.6,23.5,0,[3.5,4,4],-12);lump(3,'waist',-.8,27.5,0,[4,4,3.5],9);
// ---- the wing: heavy curved limbs of burnt root from the shoulder blade, torn skins of tar hung between them
B('growth_3_wing','chest',[-1.5,33,2]);
/** A curved, tapering limb through three points. */
const limb=(a,b,c,n,t0,t1)=>{const at=t=>a.map((v,i)=>(1-t)*(1-t)*v+2*(1-t)*t*b[i]+t*t*c[i]);
 for(let k=0;k<n;k++){const p=at(k/n),q=at((k+1)/n),d=q.map((v,i)=>v-p[i]),l=Math.hypot(...d),mid=p.map((v,i)=>(v+q[i])/2),t=Math.max(.5,Math.round((t0+(t1-t0)*k/(n-1||1))*2)/2),H=Math.round((l+t*.45)*2)/2;
  C('growth_3_wing',[mid[0]-t/2,mid[1]-H/2,mid[2]-t/2],[t,H,t],bark,{rot:[Math.asin(d[2]/l)*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI]})}return at};
const top=limb([-1.5,34,2],[-7,57,5],[-25,51,7],7,5,1.5),
 mid=limb([-2,32,2.5],[-13,43,6.5],[-27,32,8],6,4,1),
 low=limb([-2,30,2.5],[-11,31,7],[-16,17,8.5],5,3,1);
limb(top(1),[-31,48,7.5],[-31,39,8],3,1.5,.5);limb(mid(1),[-30,27,8.4],[-28,20,8.6],2,1,.5);limb(top(.5),[-13,60,5.5],[-19,62,6],2,2,.5);limb(top(.8),[-25,58,7],[-30,59,7.5],2,1.5,.5);
/** Strips of skin from a limb down, overlapping like torn layers. */
const skins=(edge,from,to,n,drop,z)=>{for(let k=0;k<n;k++){const t=from+(to-from)*(k+.5)/n,p=edge(t),w=Math.round((Math.abs(edge(to)[0]-edge(from)[0])/n+1.6)*2)/2,h=Math.round(drop(k/(n-1||1))*2)/2;
 C('growth_3_wing',[p[0]-w/2,p[1]-h,p[2]+z+(k%2)*.35],[w,h,0],membrane,{rot:[0,0,(k-n/2)*-4],pivot:[p[0],p[1],p[2]+z]})}};
skins(top,.08,.98,8,u=>13+Math.sin(u*Math.PI)*5-u*3,.6);skins(mid,.08,.95,6,u=>12-u*5,.2);skins(low,.1,.9,4,u=>9-u*3,-.3);skins(top,.05,.55,4,u=>8+u*2,-.8);
branch(3,'head',[[-1.6,45,.6],[-2.6,48,1.2],[-4.6,49.6,2]],1);branch(3,'head',[[-2.5,40.5,-.6],[-4.2,40,-.4],[-5.4,41.6,0]],.5);
branch(3,'arm_right',[[4,33.5,.8],[5.2,35,1.6],[5,36.8,2.2]],.5);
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
// the growth takes the shaft and the head of the scythe
const sg=(...p)=>branch(3,'scythe',p.map(([x,y,z])=>[gx+x,gy+y,gz+z]),1);
for(const[y,a]of[[-8,0],[4,4],[20,1]]){const r=k=>[Math.cos(a+k*1.6)*1.3,y+k*2,Math.sin(a+k*1.6)*1.3];sg(r(0),r(1),r(2),r(3))}
const hornY=(f,s,o={})=>C(G(3,'scythe'),[gx+f[0],gy+f[1],gz+f[2]],s,bone_,{...o,pivot:o.pivot&&[gx+o.pivot[0],gy+o.pivot[1],gz+o.pivot[2]]});
/** A length of horn blade in the plane of the head, from one [y,z] to the next. */
const jag=([y0,z0],[y1,z1],wd,th=1.5)=>{const dy=y1-y0,dz=z1-z0,l=Math.round((Math.hypot(dy,dz)+.8)*2)/2,a=Math.atan2(dz,dy)*180/Math.PI,my=(y0+y1)/2,mz=(z0+z1)/2;
 hornY([-th/2,my-l/2,mz-wd/2],[th,l,wd],{rot:[a,0,0],pivot:[0,my,mz]})};
jag([26,-23.5],[18,-25],4);jag([18,-25],[10,-23.5],3);jag([10,-23.5],[4,-19.5],1.5,1);       // the new, longer point
// three horns, no two alike, each leaving the back of the blade and bending on with its sweep
for(const[wd,...p]of[[3.5,[38.5,-4],[43,-7.5],[45,-13],[44,-19]],[2.5,[37,-15],[39.5,-19.5],[38.5,-24],[35.5,-26.5]],[2,[29,-23],[28.5,-27],[24.5,-29]]])
 for(let k=1;k<p.length;k++){const t=1-(k-1)/(p.length-1);jag(p[k-1],p[k],Math.max(1,Math.round(wd*t*2)/2),k==1?1.5:1)}
// everything above the hips stands one higher; then the legs
for(const b of m.bones)if(b.name!='root'){b.pivot=[b.pivot[0],b.pivot[1]+DY,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+DY,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+DY,c.pivot[2]]}}
for(const[side,s]of[['right',1],['left',-1]]){
 const x=1.5*s,dark=cloth2([54,44,54],7);
 B('leg_'+side,'hips',[x,24.5,0]);
 box('leg_'+side,x,18.5,0,[2.5,6.5,2.5],dark);box('leg_'+side,x,12.5,0,[2,6.5,2],dark);
 B('shin_'+side,'leg_'+side,[x,13,0]);
 // one long point of horn from the knee to the ground
 box('shin_'+side,x,10.5,0,[2.5,3,2.5],horn);box('shin_'+side,x,7,0,[2,4,2],horn);box('shin_'+side,x,4,0,[1.5,3.5,1.5],horn);box('shin_'+side,x,1.75,0,[1,2.75,1],horn);box('shin_'+side,x,0,0,[.5,2,.5],horn);
 C('shin_'+side,[x-.5,12,-1.75],[1,3,.5],horn,{rot:[-16,0,0],pivot:[x,12,-1.5]});C('shin_'+side,[x+s*1.1-.25,9,0],[.5,3,.5],horn,{rot:[0,0,-s*18],pivot:[x+s*1,9,0]});
 if(s>0)C('shin_right',[x-.5,12,-1.9],[1,.5,.5],cold);
 B('tip_'+side,'shin_'+side,[x,0,0]);
}
// the growth takes her legs
lump(2,'leg_left',-1.9,20,0,[3.5,5,3.5],7);lump(2,'leg_left',-1.6,15,0,[3,5.5,3],-6);lump(2,'shin_left',-1.6,10,0,[3.5,5,3.5],8);lump(2,'shin_left',-1.5,5,0,[2.5,5.5,2.5],-6);
branch(2,'shin_left',[[-2.5,11,0],[-4.6,8,.6],[-5,3,1]],1.5);
lump(3,'leg_right',1.9,18,0,[3.5,6,3.5],-6);lump(3,'shin_right',1.6,10,0,[3.5,5,3.5],-7);lump(3,'shin_right',1.5,5,0,[2.5,5.5,2.5],6);
branch(3,'shin_right',[[2.4,10,0],[5,7,.8],[5.4,1,1.4]],1.5);branch(3,'shin_left',[[-2,7,.8],[-3.4,3,3.4],[-3.6,0,5]],1.5);
// no two faces in one plane
let k=0;for(const b of m.bones)for(const c of b.cubes)if(c.px<4)c.inflate=+(c.inflate+(k++%11)*.004).toFixed(3);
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
const CHAINS={sr:['shroud_right',4],sl:['shroud_left',4],rr:['rag_right',3],rl:['rag_left',3],fr:['front_right',3],fl:['front_left',3]};
/** Poses the whole body from a description. Angles of spine and head are plain bone rotations; a foot is the place of
 * the tip of a leg. */
function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient}=R;
 set('hips','p',d.hips);set('hips','r',d.hipsR);set('waist','r',d.waist);set('chest','r',d.chest);set('head','r',d.head);set('growth_3_wing','r',d.wing||[0,0,0]);
 for(const s of['right','left']){const f=d.feet[s];reach('leg_'+s,'shin_'+s,'tip_'+s,f.at,f.pole,-1)}
 const u=unit(d.scythe.up),Z=mul(perp(d.scythe.blade,u),-1),g=d.scythe.at;
 set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1,pole=h.pole;
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;
   for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);const wrist=add(G,mul(cols[1],2.2));fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,wrist,pole,1)}
   orient('hand_'+s,cols);for(const n of['f1_','f2_','thumb_'])set(n+s,'r',[0,0,0])}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,pole,1);aim('hand_'+s,h.dir||fore,pole);const k=h.open??.8;set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k])}}
 for(const s of['right','left'])drape(tail(s),d.tails[s],d.tails.face);
 for(const[k,[n,c]]of Object.entries(CHAINS))drape(seq(n,c),d.cloth[k]);
 drape(['scythe_rag_fine'],d.cloth.flag,[0,0,1]);
 const out=m.pose;m.pose=null;return out}

const S=Math.sin,C_=Math.cos,TAU=Math.PI*2;
const list=(n,f)=>[...Array(n)].map((_,i)=>f(i));
/** Coat and hair hanging at rest; w(i) is a slow wave that runs down a chain. */
const hang=(w,a=1)=>({
 tails:{face:[0,.15,1],
  right:list(7,i=>[[.55,-.25,.75],[.22,-.95,.6],[.02+w(i,.05),-1,.4+w(i,.07,1.6)],[-.14+w(i,.09),-1,.25+w(i,.1,1.6)],[-.28+w(i,.14),-.95,.25+w(i,.12,1.6)],[-.45+w(i,.22),-.8,.3+w(i,.14,1.6)],[-.68+w(i,.3),-.5,.35+w(i,.18,1.6)]][i]),
  left:list(7,i=>[[-.6,-.2,.75],[-.42,-.9,.5],[-.34+w(i,.06,2),-1,.3+w(i,.07,4)],[-.45+w(i,.1,2),-1,.2+w(i,.1,4)],[-.65+w(i,.15,2),-.8,.2+w(i,.12,4)],[-.88+w(i,.22,2),-.55,.25+w(i,.14,4)],[-1+w(i,.3,2),-.15+w(i,.15),.3]][i])},
 cloth:{sr:list(4,i=>[.1+i*.03+w(i,.05),-1,.14+i*.07+w(i,.07)*a]),sl:list(4,i=>[-.14-i*.05+w(i,.06,1),-1,.16+i*.08+w(i,.08,1)]),
  rr:list(3,i=>[.2+i*.04+w(i,.06),-1,w(i,.07)]),rl:list(3,i=>[-.26-i*.07+w(i,.07,2),-1,.05+w(i,.08,2)]),
  fr:list(3,i=>[.14+i*.04+w(i,.04),-1,-.14+i*.05+w(i,.05)]),fl:list(3,i=>[-.18-i*.05+w(i,.04,1),-1,-.12+i*.05+w(i,.05,1)]),flag:[[w(0,.12),-1,.25]]}});
/** Coat and hair thrown: every piece blends from hanging toward the direction d(i). */
const blown=(dh,dc,k=1)=>{const h=hang(()=>0),mixd=(a,i)=>a.map((v,j)=>v+(dh(i)[j]-v)*Math.min(1,k));
 return{tails:{face:[0,1,.2],right:h.tails.right.map(mixd),left:h.tails.left.map((a,i)=>a.map((v,j)=>v+([-1,1,1][j]*dh(i)[j]-v)*Math.min(1,k)))},
  cloth:{...Object.fromEntries(Object.entries(h.cloth).map(([n,c])=>[n,c.map((a,i)=>{const s=/r$/.test(n)&&n!='flag'?(n[0]=='s'||n[0]=='r'||n[0]=='f'?1:1):1,t=dc(i,n);return a.map((v,j)=>v+(t[j]-v)*Math.min(1,k))})]))}}};
/** Waiting: she stands on the two points, one a little ahead, and shifts her weight from one to the other. */
const idle=p=>{const a=p*TAU,b=S(a),w=(i,k=1,o=0)=>S(a*2-i*.85+o)*k;
 return{wing:[b*2,S(a*2)*3,b*2],hips:[b*1.1,-.7+Math.abs(b)*.35,0],hipsR:[0,-10,-b*6],waist:[1,4,b*4.5],chest:[-2-S(a*2)*1.2,10,b*3],head:[3+S(a*2),-14+S(a+1)*4,-9-b*4],
  feet:{right:{at:[2.4,Math.max(0,-b)*1.3,1.2],pole:[.1,0,-1]},left:{at:[-2.3,Math.max(0,b)*1.3,-3.2],pole:[-.35,0,-1]}},
  scythe:{at:[7,23.5+S(a*2)*.3,-.6],up:[.42,-.36,.83],blade:[.8,.25,-.4]},
  hands:{right:{grip:0,pole:[.7,0,1]},left:{at:[-8.2,22.5+S(a*2)*.35,-1.8+S(a+.6)*.5],pole:[-.6,0,1],open:.75+S(a+1)*.2}},
  ...hang(w),tails:{...hang(w).tails,left:hang(w).tails.left.map((v,i)=>i>1?[v[0],v[1],v[2]+.3]:v)}}};
/** Running: low and long on the points, the scythe dragging behind her, hair and coat streaming. p is one cycle. */
const run=p=>{const a=p*TAU,leg=(o,x)=>{const q=(p+o)%1,st=q<.5,u=st?q*2:(q-.5)*2;return{at:[x,st?0:S(u*Math.PI)*7,st?-10+20*u:10-20*u],pole:[x*.1,.2,-1]}};
 const wave=i=>[.12*S(a*2-i),.16*S(a*2-i*.9),0];
 return{wing:[38+S(a*2)*6,34+S(a*2)*5,4],hips:[0,-4.6-C_(a*2)*.9,0],hipsR:[-8,S(a)*9,0],waist:[-16,-S(a)*7,0],chest:[-14,-S(a)*9,0],head:[30,S(a)*4,-4],
  feet:{right:leg(0,1.6),left:leg(.5,-1.6)},
  scythe:{at:[7.5,18+S(a*2)*.6,3],up:[.22,-.2,.95],blade:[.85,0,-.2]},
  hands:{right:{grip:0,pole:[.8,.2,.8]},left:{at:[-6.5-S(a),24+C_(a)*2,-6+S(a)*4],pole:[-1,-.2,.6],open:.4}},
  ...blown(i=>[[.5,.2,1],[.35,.1,1],[.3+wave(i)[0],wave(i)[1],1],[.25+wave(i)[0],wave(i)[1],1],[.2+wave(i)[0],-.08+wave(i)[1],1],[.2+wave(i)[0],-.15+wave(i)[1],1],[.2+wave(i)[0],-.2+wave(i)[1],1]][i],
   (i,n)=>n=='flag'?[0,-.4,1]:n[0]=='f'?[0,-1,.35+i*.2]:[n.endsWith('r')||n=='rr'?.2:-.2,-.75+i*.18,.8+.1*S(a*2-i)],.95)}};
/** The dash: she draws back and holds, then stabs forward in one glide and stops on a single point. */
const DASH={
 ready:{wing:[0,-8,-4],hips:[0,-7,3],hipsR:[-4,-24,0],waist:[-10,-10,0],chest:[-12,-16,0],head:[26,44,-8],
  feet:{right:{at:[4,0,11],pole:[.4,.2,-1]},left:{at:[-2,0,-5],pole:[-.4,.1,-1]}},
  scythe:{at:[6.5,21,7],up:[.3,.1,.95],blade:[1,.1,-.3]},hands:{right:{grip:0,pole:[1,-.2,.5]},left:{at:[-4,27,-8],pole:[-1,-.6,.2],open:.3}},...hang(()=>0),
  tails:{...hang(()=>0).tails,right:hang(()=>0).tails.right.map((v,i)=>i>3?[v[0]-.2,v[1]*.55,v[2]+.35]:v)}},
 glide:{wing:[52,44,6],hips:[0,-6.5,-4],hipsR:[-26,10,0],waist:[-22,4,0],chest:[-16,6,0],head:[54,-14,0],
  feet:{right:{at:[1.5,3,16],pole:[.1,-.2,-1]},left:{at:[-1.5,7,14],pole:[-.1,-.2,-1]}},
  scythe:{at:[3.5,24,-14],up:[0,.02,-1],blade:[1,-.1,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{grip:-13,pole:[-1,-.2,.6]}},
  ...blown(i=>[[.45,.25,1],[.3,.1,1],[.22,.04,1],[.18,0,1],[.14,0,1],[.12,-.03,1],[.1,-.05,1]][i],(i,n)=>[n.endsWith('r')||n=='rr'?.15:-.15,-.4+i*.1,1])},
 stop:{wing:[6,6,-10],hips:[-1,-3.5,-3],hipsR:[-10,22,-4],waist:[-8,8,3],chest:[-6,12,4],head:[14,-30,-8],
  feet:{right:{at:[7,8,12],pole:[.4,.6,-1]},left:{at:[-.5,0,-5],pole:[-.2,0,-1]}},
  scythe:{at:[1,26,-13],up:[-.35,.06,-.94],blade:[.94,-.1,-.34]},hands:{right:{grip:0,pole:[1,-.6,.4]},left:{grip:-12,pole:[-1,-.4,.5]}},
  ...blown(i=>[[.6,.4,-.2],[.6,.1,-.7],[.55,-.1,-.85],[.45,-.3,-.85],[.3,-.55,-.8],[.2,-.75,-.65],[.1,-.9,-.5]][i],(i,n)=>[n.endsWith('r')||n=='rr'?.4:-.4,-1+i*.1,-.5],.85)}};
/** The slash: she winds up with her back half turned and holds, then turns once on the left point with her whole
 * weight behind the blade. The turn itself is the root's. */
const spinTails=(i,k)=>[[.9,.35,.2],[.95,.1,.35],[1,-.02,.5*k],[.9,-.08,.75*k],[.75,-.14,.9*k],[.6,-.2,1*k],[.45,-.25,1.1*k]][i];
const SLASH={
 ready:{wing:[0,4,0],hips:[0,-4,0],hipsR:[0,-30,0],waist:[-4,-20,0],chest:[-4,-28,0],head:[6,62,-6],
  feet:{right:{at:[4.5,0,7],pole:[.5,0,-1]},left:{at:[-.3,0,-1],pole:[-.3,0,-1]}},
  scythe:{at:[5,28,6],up:[.62,.3,.72],blade:[.7,-.1,-.7]},hands:{right:{grip:2,pole:[1,-.7,.4]},left:{grip:-9,pole:[-.4,-1,-.4]}},...hang(()=>0)},
 spin:{wing:[16,30,8],hips:[0,-4.5,0],hipsR:[-8,6,-6],waist:[-6,6,4],chest:[-10,8,5],head:[12,-16,-8],
  feet:{right:{at:[11,6,6],pole:[.6,.6,-.6]},left:{at:[-.2,0,0],pole:[-.4,0,-1]}},
  scythe:{at:[7,27,-6],up:[.9,-.06,-.43],blade:[-.4,-.15,-.9]},hands:{right:{grip:6,pole:[.8,-1,.2]},left:{grip:-6,pole:[-1,-.6,.4]}},
  ...blown(i=>spinTails(i,1),(i,n)=>[n.endsWith('r')||n=='rr'?1:-1,-.55+i*.12,.5])},
 end:{wing:[8,-6,-4],hips:[0,-5,-1],hipsR:[-4,30,-3],waist:[-8,18,2],chest:[-8,26,3],head:[14,-52,-10],
  feet:{right:{at:[9,0,6],pole:[.6,0,-.8]},left:{at:[-.5,0,-3],pole:[-.4,0,-1]}},
  scythe:{at:[-3,24,-9],up:[-.9,-.12,-.4],blade:[.4,-.1,-.9]},hands:{left:{grip:6,pole:[-1,-.6,.4]},right:{grip:-6,pole:[.6,-1,-.2]}},
  ...blown(i=>[[-.6,.35,.5],[-.8,.05,.4],[-.95,-.1,.15],[-.9,-.25,-.15],[-.75,-.4,-.4],[-.55,-.55,-.55],[-.35,-.7,-.6]][i],(i,n)=>[-.6,-.8+i*.12,.25],.9)}};
/** Between two descriptions. */
const between=(a,b,k)=>typeof a=='number'?a+(b-a)*k:Array.isArray(a)?a.map((v,i)=>between(v,b[i],k)):
 Object.fromEntries(Object.keys({...a,...b}).map(n=>[n,n in a&&n in b?between(a[n],b[n],k):(k<.5?a:b)[n]??a[n]??b[n]]));
/** Both hands keep the kind of hold of the first description. */
const tween=(a,b,k)=>{const d=between(a,b,k);for(const s of['right','left']){const h=(k<.5?a:b).hands[s];if((a.hands[s].grip===undefined)!=(b.hands[s].grip===undefined))d.hands[s]=h}return d};
const ease=k=>k*k*(3-2*k);

/** frames: [time, description, yaw of the whole figure in degrees]. */
function keys(m,frames,length,loop){const k={};let prev={};
 for(const[t,d,yaw]of frames){const P=pose(m,d);if(yaw!==undefined)P.root={r:[0,yaw,0]};for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const w=c=='r'&&last&&b!='root'?v.map((a,i)=>a-360*Math.round((a-last[i])/360)):v;prev[b+c]=w;((k[b]??={})[c]??=[]).push([+t.toFixed(4),w.map(x=>+x.toFixed(2))])}}
 return{length,loop,keys:k}}
/** A move through held poses: [time, pose, yaw], resampled twenty times a second. */
function move(m,marks){const end=marks.at(-1)[0],n=Math.round(end*20);
 return keys(m,list(n+1,i=>{const t=end*i/n,j=Math.max(1,marks.findIndex(q=>q[0]>=t-1e-6)),[t0,a,y0]=marks[j-1],[t1,b,y1]=marks[j],k=ease(Math.max(0,Math.min(1,(t-t0)/(t1-t0||1))));
  return[t,tween(a,b,k),y0===undefined?undefined:y0+(y1-y0)*k]}),end,'hold')}
function anims(m){const I=idle(0);
 m.anims={idle:keys(m,list(25,i=>[6*i/24,idle(i/24)]),6,'loop'),
  run:keys(m,list(17,i=>[.56*i/16,run((i/16)%1)]),.56,'loop'),
  // drawn back and held from .2 to .55; the glide takes .35 s (the game moves her 6 blocks meanwhile)
  dash:move(m,[[0,DASH.ready],[.55,DASH.ready],[.65,DASH.glide],[.85,DASH.glide],[.9,DASH.stop],[1.4,DASH.stop]]),
  slash:move(m,[[0,SLASH.ready,-60],[.5,SLASH.ready,-70],[.65,SLASH.spin,60],[.75,SLASH.spin,210],[.85,SLASH.end,360],[1.4,SLASH.end,360]])}}

export function write(m){const dir=new URL('../drafts/new_bosses/scythe_woman/',import.meta.url);fs.mkdirSync(dir,{recursive:true});
 const f=(n,d)=>fs.writeFileSync(new URL(n,dir),d);f('scythe_woman.bbmodel',JSON.stringify(m.bbmodel()));f('scythe_woman.geo.json',JSON.stringify(m.geo()));
 f('scythe_woman.animation.json',JSON.stringify(m.gecko()));f('scythe_woman.png',png(m.tw,m.th,m.tex));f('scythe_woman_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used)}
