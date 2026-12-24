// Aveline, Champion of the Ashen Throne: a fallen hero with a scythe (#162, concept #84). Run aveline_sheet.mjs.
// A woman first: a face at four texels to the unit, a body at two, a closed bodice with a long split coat-skirt; below
// the knee her legs run out into two points of dark horn. A growth spreads over her in three stages: the bones named
// growth_1*, growth_2* and growth_3* are shown one after another (stage 3 shows all three).
// 16 units are one block. She faces -Z, +X is her right. The scythe hangs on its own bone under the root, so that it
// can change hands, be thrown or be left standing; grip_right and grip_left mark where it sits in a fist.
import fs from'node:fs';import{png,FACES}from'../../../mob-affixes/art/scripts/lib.mjs';import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{Fine}from'./aveline_lib.mjs';import{anims}from'./aveline_anims.mjs';import{story}from'./aveline_story.mjs';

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
/** A glow of SOFT: her skin gives light of its own, at about two thirds of its colour, with the shading painted in. */
const SOFT=-1;
const skin=(k=1,drop=0)=>(f,w,h,r)=>(x,y)=>{const e=w>2&&(x==0||x==w-1)?.84:1,under=1-drop*Math.max(0,1-y/h*1.5);return[...sh([222,200,194],k*e*under*(.985+r()*.03)*(f=='down'?1.3:1)),SOFT]};
/** The cold light from inside: only at the throat, the ribs and one knee. */
const cold=()=>(x,y)=>[...sh(TEAL,y?.75:1),.9];
/** Burnt lacquer, like bark: nearly black, a warm gloss on the upper edge, a ragged lower edge. */
const lacquer=(f,w,h,r)=>{const torn=[...Array(w)].map(()=>Math.floor(r()*3)),seam=1+Math.floor(r()*Math.max(1,w-2));return(x,y)=>{
 if(f!='up'&&f!='down'&&h>4&&y>=h-torn[x])return null;let c=[36,28,32];if(y==0)c=[112,88,92];else if(y==1)c=[68,52,58];else if(x==seam&&y<h*.7)c=[62,46,48];return[...dim(sh(c,.95+r()*.1),f),0]}};
/** Horn that has grown onto the blade: dark at the root, a pale point, ridged. */
const bone_=(f,w,h,r)=>(x,y)=>{let c=x==0?[112,82,80]:[54,38,44];if(y<3&&w<=2)c=[190,164,150];return[...dim(c,f),0]};
const paleClaw=(f,w,h,r)=>(x,y)=>[...dim(sh(mix([66,46,48],[206,180,156],h>1?y/(h-1):1),x==0?1.08:.9),f),.1];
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
 return(x,y)=>{let k=col[x]*(f=='down'?.7:1);if(f=='up')k=col[x]*.82;let c=sh(HAIRC,k*(.98+r()*.04));if(k<.9)c=mix(c,HAIRD,.4);return[...c,glow]}};
/** The fringe, 24 by 20 texels: each lock [root x, root y, tip x, tip y, width]. Long over the overgrown half. */
const LOCKS=[[10,0,1,17,5],[9,0,3,9,4],[10,0,6,8,3],[11,0,14,11,4],[12,0,19.5,15,5],[13,0,21.5,19,4],[13,0,17,9,4.5],[17,0,19.5,11,4.5],[15,0,18.5,8,4],[3,0,0,19,4],[21,0,23.5,19,3.5]];
const fringe=()=>(x,y)=>{let best=null;for(const[i,[ax,ay,bx,by,wd]]of LOCKS.entries()){if(y>by)continue;const t=y/by,c=ax+(bx-ax)*t*t*.6+(bx-ax)*t*.4,half=wd/2*(1-t*t)+.3,u=(x+.5-c)/half;
  if(Math.abs(u)<=1){const k=(u<-.35?1.07:u>.45?.82:.97)*(i%2?.97:1.02);let col=sh(HAIRC,k);if(k<.9)col=mix(col,HAIRD,.35);if(t>.7)col=mix(col,[108,212,204],.55);best=[...col,.26]}}
 return best||(y<3?[...sh(HAIRC,.96+(x%3)*.03),.24]:null)};
const only=(side,mat)=>(f,...a)=>f==side?mat(f,...a):()=>null;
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

/** The ribbons in her hair, the colour of an old banner. */
const ribbon=(f,w,h,r)=>(x,y)=>[...dim(sh([138,44,54],(y==0?1.35:x==0?1.15:.9)*(.95+r()*.1)),f),0];
const ribbonEnd=(f,w,h,r)=>(x,y)=>y>h-3&&Math.abs(x-(w-1)/2)<(y-h+3)*.7?null:[...dim(sh([138,44,54],(x==0?1.2:.92)*(1-y/h*.25)),f),0];
// ---- what is left of her armor: dull, scratched plates with the crest of the throne she served: a crown, a solid band
// under three points. It mirrors left to right and nothing in it crosses; wear and cracks never take from its outline,
// as a worn crest with gaps reads as other signs from a few steps away.
const CREST={odd:['#..#..#','##.#.##','#######','#######'],even:['#..##..#','##.##.##','########','########']};
const steel=({crest,crack}={})=>(f,w,h,r)=>{const g=grid(w,h,r),scratch=[0,1,2].map(()=>[Math.floor(r()*w),Math.floor(r()*h)]),cx=Math.floor(w/2);
 const C=CREST[w%2?'odd':'even'],left=(w-C[0].length)>>1,top=Math.max(0,(h-C.length)>>1),gilt=(x,y)=>crest==f&&C[y-top]?.[x-left]=='#';
 return(x,y)=>{if(gilt(x,y))return[...dim(sh([184,146,76],g[y*w+x]<.8?1:.8),f),0];if(crack&&(f=='north'||f=='south'||f=='east'||f=='west')&&Math.abs(x-cx-((y>>1)%3-1))<.6&&w>2)return y%5==2?[255,128,34,.95]:[24,18,24,0];
  let c=sh([112,108,114],.86+g[y*w+x]*.2);if(g[y*w+x]>.9)c=[108,80,66];if(scratch.some(([a,b])=>x-a==y-b&&x-a>=0&&x-a<3))c=[176,172,176];
  if(y==0)c=sh(c,1.3);if(y==h-1||x==0||x==w-1)c=sh(c,.66);
  return[...dim(c,f),0]}};
const strap=(f,w,h,r)=>(x,y)=>[...dim(sh([74,54,48],(y==0?1.3:.95)+r()*.08),f),0];

// ---------------------------------------------------------------- her face, four texels to the unit
// As the viewer sees it: left of the picture is her right. 20 texels wide, from the hairline (y 45) to the chin.
const ART=['','','','','','','','',
 '...bbbb......bbbb...',
 '..b..............b..',
 '..LLLLL......LLLLL..',
 '.LLwTTwL....LwTTwLL.',
 '...wtqtw....wtqtw...',
 '...wtptw....wtptw...',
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
/** Her left eye as the growth leaves it, from the first stage on. */
const AMBER=ART.map((row,j)=>j>=11&&j<=13?row.slice(0,13)+row.slice(13).replace(/T/g,'B').replace(/t/g,'a'):'');
const cell=(X,Y)=>[cl(Math.floor((2.5-X)*4),0,19),cl(Math.floor((45+DY-Y)*4),0,24)];
const EYES=(col,row)=>row>=11&&row<=13&&(col>=4&&col<=6||col>=13&&col<=15);
const face=world((X,Y,Z,f)=>{const[col,row]=cell(X,Y);let ch=f=='north'?ART[row]?.[col]||'.':'.';let c=KEY[ch]||SKIN,g=SOFT;
 if(ch=='a'||ch=='A'||ch=='B')g=1;else if(ch=='t')g=.55;else if(ch=='q')g=.9;else{const side=Math.abs(col-9.5),lit=(row<7?.86:1)*(side>7.5?.82:side>6.5?.92:1)*(row>22?.84:1)*(row==8&&side<8?.96:1);c=sh(c,lit)}
 if(f=='east'||f=='west')c=sh(c,.92);if(f=='down')c=sh(c,1.3);if(f=='up')c=sh(c,.9);return[...c,g]});
/** The growth on her face, one layer per stage: a patch at the eye; jaw, cheek and temple; then her whole left half. */
const FACE_RUNS=[null,
 [[[17.5,9],[18,12],[17,15],[16,17]],[[18,11],[16.5,10],[14,9]],[[17,15],[14.5,15.5]]],
 [[[12,24],[15,21.5],[17.5,19],[18.5,15],[19,9],[17,5],[15,3]],[[17.5,19],[14,18],[13,16]],[[18.5,15],[15,16]],[[19,9],[14,7.5],[11.5,9]]],
 [[[10.5,24],[12,20],[11,17],[11.5,13]],[[13,16],[11,14],[9.5,11],[8,9],[6,6]],[[14,9],[11,5],[11.5,1]],[[14,19],[9,23],[6,24]]]];
const near=(x,y,[a,b],[c,d])=>{const t=cl(((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2||1),0,1);return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
const TAR=[34,24,32],HORNL=[112,76,76],CRACK=[255,128,34];
/** Mouth and cheek, up to a band along her jaw. The last form leaves them bare, so that her eyes, nose and mouth can be
 * read; what the two stages before it grow there is in bones of its own, which the last form does not show. */
const CHEEK=(col,row)=>row>=14&&col<(row==14?13:row<17?17:row<19?16:row<20?15:row<22?14:row<23?12:10);
const faceGrowth=(stage,cheek=false)=>world((X,Y,Z,f)=>{if(f=='up'||f=='down')return null;const[col,row]=cell(X,Y);if(CHEEK(col,row)!=cheek)return null;const iris=AMBER[row]?.[col];if(stage==1&&f=='north'&&col>=13&&(iris=='B'||iris=='a'))return[...KEY[iris],1];
 if(EYES(col,row)||X>1.4&&stage<3)return null;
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
const m=new Fine('aveline',1024,1024,84);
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
B('neck','chest',[0,36,0]);body('neck',0,35,0,[1.5,4.5,1.75],skin(.93,.22));

// ---- head
// the game turns head_look to whom she looks at; no animation moves it
B('head_look','neck',[0,39,0]);B('head','head_look',[0,39,0]);
const SLABS=[[4.5,42.75,2,-2.5],[4.75,41.25,1.5,-2.5],[4.5,40.25,1,-2.5],[3.5,39.5,.75,-2.5],[2.25,39,.5,-2.5],[1.25,38.75,.25,-2.5]];
const slab=(b,[w,y,h,z],mat,o)=>C(b,[-w/2,y,z],[w,h,.5-z],mat,{px:4,...o});
for(const q of SLABS)slab('head',q,face);
C('head',[-.25,40.75,-2.6],[.5,.75,.25],skin(1),{px:4,rot:[-9,0,0],pivot:[0,41.5,-2.5]});                          // a small nose
for(const n of[1,2,3]){B(`growth_${n}_face`,'head',[0,39,0]);for(const q of SLABS)slab(`growth_${n}_face`,q,faceGrowth(n),{inflate:.02+n*.02});
 if(n<3){B(`cheek_${n}`,`growth_${n}_face`,[0,39,0]);for(const q of SLABS)slab(`cheek_${n}`,q,faceGrowth(n,true),{inflate:.02+n*.02})}}
box('head',0,40.5,1.4,[5,4.5,3.5],scalp());box('head',0,39.5,1.5,[4,1,3],scalp());box('head',0,45,.1,[4.5,.5,4.5],scalp());box('head',0,45.5,.3,[3,.5,3],scalp());
box('head',0,44.5,-1.9,[5,1,1.5],scalp());
for(const s of[-1,1])C('head',[s*2.4-.25,40,0],[.5,5,2],scalp(),{inflate:.05});
C('head',[-3,40.5,-2.85],[6,5,0],only('north',fringe),{px:4,name:'fringe'});
for(const s of[-1,1]){C('head',[s*2.4-.25,40.75,-.9],[.5,1.25,.75],skin(.9),{px:4,name:'ear'});C('head',[s*2.7,37,-1.6],[0,8,1],only(s>0?'east':'west',locks((u,r)=>.6+r()*.4)),{name:'sideburn'});
 C('head',[s*2.7-.75,33,-2.45],[1.5,11.5,0],only('north',locks((u,r,i)=>i==1?1:.6+r()*.35)),{rot:[-4,0,s*3],pivot:[s*2.6,44.5,-2.55],name:'lock'});
 box('head',s*2.6,42.5,1.1,[1.5,2.5,2.5],scalp(),{name:'knot'});box('head',s*3.2,43.4,1,[.75,1.25,1],ribbon,{px:4,name:'ribbon'});
 for(const d of[-1,1]){C('head',[s*3.3-.25,43.6,1+d*1.2-1],[.5,1,2],ribbon,{px:4,name:'ribbon_loop',rot:[-d*24,0,0],pivot:[s*3.3,44.1,1]});
  C('head',[s*3.35-.25,40,1+d*.5-.5],[.5,3.5,1],ribbonEnd,{px:4,name:'ribbon_end',rot:[-d*11,0,s*7],pivot:[s*3.35,43.6,1]})}}
box('head',0,43.5,1.9,[5.5,1.5,2],scalp(),{rot:[-20,0,0]});box('head',0,45.25,-.6,[3.5,.5,2],scalp(),{rot:[8,0,0]});

// ---- arms: slim, a flared cuff, a small hand
for(const[side,s]of[['right',1],['left',-1]]){
 const x=3.4*s;
 B('arm_'+side,'chest',[x,34.25,0]);
 body('arm_'+side,x,33,0,[2,2,2.25],coat);body('arm_'+side,x,27.5,0,[1.5,6,1.75],cloth2([66,54,66]));
 B('forearm_'+side,'arm_'+side,[x,28,0]);
 body('forearm_'+side,x,24,0,[1.5,4.5,1.5],cloth2([64,52,64]));body('forearm_'+side,x,21.5,0,[2,3,2],cloth2([74,58,68],3));box('forearm_'+side,x,20,0,[1,1.5,1],skin(.92));
 B('hand_'+side,'forearm_'+side,[x,20.5,0]);
 const y=20.5,h=skin(1);
 C('hand_'+side,[x+(s>0?.75:-1.25),y-3.5,-1],[.5,3.5,2],h);
 B('f1_'+side,'hand_'+side,[x+s*.9,y-3.25,0]);B('f2_'+side,'f1_'+side,[x-s*1,y-3.25,0]);
 for(let i=0;i<4;i++){const z=-1+i*.5,l=[0,.5,.5,-.5][i];
  C('f1_'+side,[x-1,y-3.5,z],[2,.5,.5],skin(i%2?.9:1));C('f2_'+side,[x-s*1.1-.25,y-3.5,z],[.5,2+l,.5],skin(i%2?.88:.98))}
 B('thumb_'+side,'hand_'+side,[x+s*.9,y-.9,-.75]);C('thumb_'+side,[x-1,y-1.25,-1.25],[2,.5,.5],h);
 B('grip_'+side,'hand_'+side,[x,y-2.2,0]);
}
B('cast','chest',[0,32,-3]);
// ---- armor: no breastplate. One shoulder, both forearms and a hip. A set of bones for every stage, armor_N_*:
// whole, cracked and lifting, torn open, and only the remains.
for(const stage of[0,1,2,3]){
 const piece=(name,on,pivot)=>{const n=`armor_${stage}_${name}`;B(n,on,pivot);return(from,size,mat,o={})=>C(n,from,size,mat,{px:4,...o})};
 const out=[0,.35,1,0][stage],crack=stage==1||stage==2,plate=o=>steel({crack,...o});
 { // left shoulder
  const p=piece('pauldron','arm_left',[-3.4,34.25,0]),lift=out,tip=stage*9;
  if(stage<3){p([-5.3-lift*.6,35.1+lift*.5,-2],[3.25,1,4],plate(),{rot:[0,0,12+tip],pivot:[-3.4,35.5,0]});
   p([-6-lift,32.6+lift*.3,-2.1],[1,3,4.25],plate({crest:'west'}),{rot:[crack?stage*5:0,0,-9-tip],pivot:[-5.5,35.5,0]});
   p([-6.2-lift*1.5,31.2,-1.85],[1,1.5,3.75],plate(),{rot:[crack?-stage*8:0,0,-16-tip],pivot:[-5.7,32.75,0]});
   p([-4.6,32.4,-1.55],[2.5,.5,.25],strap)}
  else{p([-6.4,35,-1],[1,2.25,2.75],steel({crest:'west'}),{rot:[16,0,-44],pivot:[-5.5,35.5,0]});p([-4.6,32.4,-1.55],[2,.5,.25],strap,{rot:[0,0,24]})}}
 for(const s of[-1,1]){const side=s>0?'right':'left',x=3.4*s,far=s<0&&stage==2?1.7:out*.5;
  if(stage==3&&s<0)continue;
  const p=piece('guard_'+side,'forearm_'+side,[x,28,0]),at=(dx,y,z,w)=>[s>0?x+dx:x-dx-w,y,z];
  if(stage<3){p(at(.75+far,crack?24.2:21.75,-1.25,.75),[.75,crack?2.5:4.75,2.5],plate({crest:s<0?null:'east'}),{rot:[0,0,s*(crack?-stage*7:0)],pivot:[x+s*1,28,0]});
   if(crack)p(at(.75+far*1.3,21.4,-1.25,.75),[.75,2.25,2.5],plate(),{rot:[stage*6,0,s*stage*8],pivot:[x+s*1,21.5,0]});
   p([x-1.15,22,-1.15],[2.25,.75,2.25],strap);p([x-1.15,25.5,-1.15],[2.25,.5,2.25],strap)}
  else{p(at(.8,25,-.9,.75),[.75,2,1.75],steel(),{rot:[-12,0,s*-16],pivot:[x+s,27,0]});p([x-1.15,25.5,-1.15],[2.25,.5,2.25],strap)}}
 { // right hip
  const p=piece('tasset','hips',[0,23.5,0]);
  p([1.6,24.6,-1.75],[1,.75,3.25],strap);
  if(stage<3){p([3.3+out*.5,20.25,-2.25],[1,crack?4.5-stage*.5:4.5,4],plate({crest:'east'}),{rot:[0,0,13+stage*5],pivot:[3.3,25,0]});
   p([3.9+out*1.3,18.4-out*.5,-2],[.75,2.25,3.5],plate(),{rot:[stage*7,0,18+stage*9],pivot:[4,20.5,0]})}
  else p([3.6,21,-.75],[1,3.5,2.25],steel({crest:'east'}),{rot:[16,0,32],pivot:[3.6,25,0]})}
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
sc([.8,23,-2],[0,10,4],shroud([96,52,46]));
{const c=m.bones.find(b=>b.name=='scythe'),r=c.cubes.pop(),b=m.bones.find(b=>b.name=='scythe_rag_fine');r.name=b.name;b.cubes.push(r)}
B('scythe_edge','scythe',[gx,gy+35,gz-19]);B('scythe_point','scythe',[gx,gy+3,gz-20]);B('scythe_butt','scythe',[gx,gy-21,gz]);
// the growth takes the shaft and the head of the scythe
const sg=(...p)=>branch(3,'scythe',p.map(([x,y,z])=>[gx+x,gy+y,gz+z]),1);
for(const[y,a]of[[-8,0],[4,4]]){const r=k=>[Math.cos(a+k*1.6)*1.3,y+k*2,Math.sin(a+k*1.6)*1.3];sg(r(0),r(1),r(2),r(3))}
const hornY=(f,s,o={})=>C(G(3,'scythe'),[gx+f[0],gy+f[1],gz+f[2]],s,bone_,{...o,pivot:o.pivot&&[gx+o.pivot[0],gy+o.pivot[1],gz+o.pivot[2]]});
/** A length of horn blade in the plane of the head, from one [y,z] to the next. */
const jag=([y0,z0],[y1,z1],wd,th=1.5)=>{const dy=y1-y0,dz=z1-z0,l=Math.round((Math.hypot(dy,dz)+.8)*2)/2,a=Math.atan2(dz,dy)*180/Math.PI,my=(y0+y1)/2,mz=(z0+z1)/2;
 hornY([-th/2,my-l/2,mz-wd/2],[th,l,wd],{rot:[a,0,0],pivot:[0,my,mz]})};
jag([26,-23.5],[18,-25],4);jag([18,-25],[10,-23.5],3);jag([10,-23.5],[4,-19.5],1.5,1);       // the new, longer point
// one horn leaving the back of the blade and bending on with its sweep
for(const[wd,...p]of[[2.5,[37,-15],[39.5,-19.5],[38.5,-24]]])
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
m.pack();solidGlow(m);anims(m);story(m);return m}


/** GeckoLib cuts a glowing pixel out of the base texture and draws it from the mask alone, so a half-clear one leaves
 * a near hole. What was meant to glow (eyes, embers, the cold light, edges, the lower ends of her tails) becomes fully
 * solid in its own colour; the faint wash on skin and hair is dropped. */
function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4){if(g[i+3]==254)g[i+3]=255;else if(g[i+3]>=112){g.set(m.tex.subarray(i,i+3),i);g[i+3]=255}else g.fill(0,i,i+4)}}

/** The game gets her at four times the size, so that every box has whole sizes; her renderer draws at 1/K. */
export const K=4;
function scaled(m){const k=v=>v.map(x=>+(x*K).toFixed(4)),g=m.geo(),d=g['minecraft:geometry'][0].description;
 Object.assign(d,{visible_bounds_width:7,visible_bounds_height:5,visible_bounds_offset:[0,2,0]});
 for(const b of g['minecraft:geometry'][0].bones){b.pivot=k(b.pivot);for(const c of b.cubes){c.origin=k(c.origin);c.size=k(c.size);if(c.pivot)c.pivot=k(c.pivot);if(c.inflate)c.inflate=+(c.inflate*K).toFixed(4);
   if(c.size.some(v=>v%1))throw Error('size '+c.size)}}
 const a=m.gecko();for(const A of Object.values(a.animations))for(const ch of Object.values(A.bones))for(const q of Object.values(ch.position||{}))q.vector=k(q.vector);
 return{g,a}}
export function write(m){const art=new URL('../',import.meta.url),assets=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url),{g,a}=scaled(m);
 const f=(base,n,d)=>{const u=new URL(n,base);fs.mkdirSync(new URL('.',u),{recursive:true});fs.writeFileSync(u,n.endsWith('.json')?String(d).trimEnd()+'\n':d)};
 f(art,'aveline.bbmodel',JSON.stringify(m.bbmodel()));f(assets,'geo/entity/aveline.geo.json',JSON.stringify(g));f(assets,'animations/entity/aveline.animation.json',JSON.stringify(a));
 f(assets,'textures/entity/aveline.png',png(m.tw,m.th,m.tex));f(assets,'textures/entity/aveline_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture',m.tw+'x'+m.th,'rows used',m.used)}
