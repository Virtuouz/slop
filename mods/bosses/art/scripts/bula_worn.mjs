// Bula as our world has worn him down (#229). He comes from another plane, and what isn't of ours doesn't last here:
// color is draining out of him (faded), and later he flakes off our reality and the light of his own plane shows
// through (peeling). To write the model the game draws him with: node bula_worn.mjs
//
// The model holds the boxes of both states and, for his nine instruments, a further set with the color and light they
// have when they wake. wear/bula_worn.json says of each box when it is drawn; WornParts.java reads it:
//   {heart: the middle of the change,
//    instruments: [{name, wakes: its bones, bones: [[bone, r, g, b, radius, x, y, z]]}],    a glow about each of these
//    bones: {bone: [[kind, from, to, turn...]]}}                           a line for each box, in the model's order
// kind: 0 faded, 1 peeling, 2 a flake that has come off, 3 awake while faded, 4 awake while peeling, 5 always.
// 8 is added for a box with light of its own. from, to: when the change reaches the lower and the upper end of the box,
// 0..1, or for an awake one when the waking does. turn: dx dy dz qx qy qz qw, where it was before the change (kinds 1
// and 2) or will be once awake (the others).
import fs from'node:fs';
import{png,add,sub,mul,unit,dot,len,hash,tone,cross}from'./bula_lib.mjs';
import{Wear,noise,cell,blend,clamp,lum,middle,axes,move,turn,resize,crop,spin}from'./bula_wear.mjs';
import{bula}from'./bula.mjs';

/** How far our world has worn him while he wanders: 0 as he fell, 1 ash through and through. Everything below follows
 *  from this one number. To compare another level under a name of its own: node bula_worn.mjs .7 bula_worn_70 */
export const WORN=.5;

const TEAL=[111,224,176];
const step=(ramp,s)=>ramp[Math.max(0,Math.min(ramp.length-1,Math.floor(s*ramp.length)))];
/** Kinds of the model's materials, put together as far as they wear alike. */
const GROUP={skin:'skin',joint:'skin',head:'skin',iron:'skin',clasps:'skin',velvet:'cloth',mantle:'cloth',cape:'cloth',dark:'cloth',swirl:'wound',fur:'fur',mane:'fur',hand:'hand',nail:'gold',boneP:'bone',horn:'bone',wing:'feather',
 gold:'gold',worked:'gold',workedLit:'gold',cord:'gold',ribbon:'gold',ribbon_low:'gold',charm:'star',star:'star',star_under:'star',moss:'moss',lap:'moss',dangle:'moss',under:'gold',cloud:'cloud',horseP:'horse',horse:'horse',legP:'horse',horseEye:'pit',ruff:'white',veil:'white',
 crown:'moss',solid:'stone',shell:'stone',blossom:'stone',moon:'moon',sun:'sun',staff:'sun',staff_spiral:'sun',book:'book',fish:'fish',skull_right:'skull',skull_left:'skull',wheel:'gold',eye:'eye',eye_white:'eye',glass:'glass',spirit:'spirit',spirit_head:'spirit',spirit_arm:'spirit',spirit_tail:'spirit',
 globe_flower:'petal',halo:'gold',halo_shard:'gold'};
const group=(k,bone)=>GROUP[k]||(k.startsWith('flower')?'flower':k);
const CLUTTER=/^(spiral|imp|blue_rings|trinket_\d+)$/,OWN=/^(extra_cross|strings)$/;
/** Where the change begins, and how far from there it ends. */
const HEART=P=>P(368,628,-24),REACH=118;

// ---- his instruments
/** order: when, from 0 to 1, the waking reaches a point of a bone; c is the middle of the bone's boxes. */
const up=(p,b)=>(p[1]-b.lo[1])/(b.hi[1]-b.lo[1]),out=(p,b,r)=>len(sub(p,b.mid))/r;
const INSTRUMENTS=[
 {name:'eye',bones:/^eye(_white)?$/,order:(p,b)=>.75*Math.abs(p[1]-b.mid[1])/4.3,aura:{eye:[[150,226,130],15]}},
 {name:'staff',bones:/^staff(_spiral)?$/,order:(p,b)=>b.name=='staff'?.8*up(p,b):.7+.3*out(p,b,10),aura:{staff_spiral:[[236,186,84],19]}},
 {name:'moon',bones:/^moon$/,order:up,aura:{moon:[[130,150,236],19]}},
 {name:'sun',bones:/^sun$/,order:(p,b)=>out(p,b,11),aura:{sun:[[255,184,70],22]}},
 {name:'horses',bones:/^horse_\d$/,order:(p,b)=>.13*(b.name.slice(-1)-1)+.48*(1-up(p,b)),aura:{horse:[[176,206,232],15]}},
 {name:'skulls',bones:/^(skull_(right|left)_\d|dangle_[048])$/,order:(p,b)=>b.name[0]=='d'?.8:.17*(b.name.slice(-1)-1)+.1*(b.name[6]=='l'),aura:{skull:[[200,84,24],6],dangle:[[200,84,24],5]}},
 {name:'flowers',bones:/^flower_/,order:(p,b)=>.6*hash(b.name.length,b.name.charCodeAt(8),3)+.4*out(p,b,6),aura:{orange:[[240,120,40],9],yellow:[[240,190,60],8],rose:[[232,60,90],8],blue:[[90,170,220],9],white:[[224,216,196],10],cornflower:[[80,150,220],9],poppy:[[240,84,40],8],anemone:[[230,170,190],7],dahlia:[[210,50,96],7],pink:[[236,112,132],7]}},
 {name:'stars',bones:/^star_(right|left|under_\d)$/,order:(p,b)=>b.name.startsWith('star_under')?.5+.12*b.name.slice(-1):b.name=='star_left'?.25:0,aura:{star:[[255,206,96],9]}},
 {name:'hands',bones:/^hand_(right|left)_1$/,order:up,aura:{hand:[[240,214,160],14]}}];
const instrument=n=>INSTRUMENTS.findIndex(i=>i.bones.test(n));
/** An instrument's box awake: its first color, with more light in it than anything asleep. */
function woken(name,x,W,H){const{u,v,f,t,kind}=x,c=t.slice(0,3),bright=(k,to=[255,255,255],w=0)=>[...blend(c.map(q=>Math.min(255,q*k)),to,w),1];
 if(name=='eye')return bright(1.2);
 if(name=='moon'){const l=lum(c);return[...blend([30,34,104],[240,244,255],clamp((l-.3)/.55)**1.7),1]}
 if(name=='horses'){if(kind=='horseEye')return[120,220,255,1];if(kind=='legP'&&v<.27)return bright(1.7);return[...blend([58,78,112],[216,220,222],clamp((lum(c)-.3)/.68)**1.5),1]}
 // a light in the sockets, whatever is dark in a skull's face
 if(name=='skulls')return lum(c)<.2?[255,Math.round(150+60*(1-v)),70,1]:[...blend([84,34,22],[214,168,124],clamp((lum(c)-.25)/.65)**1.5),1];
 if(name=='hands'){if(f=='north'||f=='south'){const crack=Math.abs(Math.sin(x.p[0]*.9+Math.sin(x.p[1]*.8)*1.7))<.13;if(crack)return[255,196,86,1]}return[...blend([112,96,84],[222,208,186],clamp(lum(c)*2.2-.9)),1]}
 return lum(c)>.72?bright(.92):bright(name=='flowers'?1.35:1.2)}

// ---- what both states share
/** Small bright things gone, the lamps, the spirit in one color, and all the shape he has lost. */
function start(m,P,L){const w=new Wear(m,P),since=l=>L>=l;w.level=L;for(const b of m.bones)b.cubes.forEach((c,i)=>{c.n=i;c.src=b.name+' '+i;c.first={at:middle(c),A:axes(c.rotation)}});
 for(const b of m.bones)if(OWN.test(b.name))w.awake.add(b.name);
 if(since(.65))w.empty(CLUTTER);if(since(.25))w.drop(/^veil$/,c=>c.size[2]==0&&c.size[0]<5);     // the bubbles
 if(since(.65))w.drop(/^lap$/,(c,i,p)=>len(sub(p,P(420,862,p[2])))<2||len(sub(p,P(362,772,p[2])))<2);  // the cheese and the gem
 w.globe={at:P(368,628,-26),r:12,reach:since(.9)?96:46+34*L,power:1.2*(.62+.38*L)};w.eye={at:P(370,193,-17),r:7,reach:32,power:since(.9)?.7:0};
 // antlers and ring broken off, a tooth here and there gone from the ruff
 w.drop(/^antler_left$/,({n})=>since(.65)&&n>8&&n<12||since(.4)&&n>15&&n<18);w.drop(/^antler_right$/,({n})=>since(.9)&&n>15&&n<18||since(.65)&&n>22&&n<26);
 w.drop(/^halo$/,({n})=>since(.9)?[6,7,8,17,18,24,25,26].includes(n)||n>33&&n%3==0:since(.65)?[7,17,18,25].includes(n)||n>33&&n%5==0:since(.4)&&n==7);
 w.drop(/^ruff$/,({n})=>hash(n,1,40)<(n<68?n%2&&.34:.2)*L);
 for(const[i,c]of w.cubes(/^ruff$/).entries())if(c.size[2]==0){const h=hash(i,2,40);move(c,[0,-h*2.2*L,0]);turn(c,middle(c),[0,0,1],(h-.5)*26*L)}
 if(since(.9))w.drop(/^cloud_/,(c,i,p)=>Math.abs(p[0])>33);
 if(since(.9))w.drop(/^ribbon_low$/,()=>true);if(since(.65))w.drop(/^crown$/,(c,i,p)=>p[1]>P(0,40)[1]&&c.size[0]<2.5);
 // flowers hang their heads, the petals fallen in, until they wake
 for(const b of w.bones(/^flower_/)){const c=b.pivot,k=hash(b.name.length,c[1]|0,41),head=b.cubes.slice(0,6);turn(head,c,[0,0,1],(k-.5)*40*L);turn(head,c,[1,0,0],(-14-k*12)*L);move(head,[0,-L,0]);
  for(const q of head.slice(1,5))turn(q,c,cross(axes(head[0].rotation)[2],sub(middle(q),c)),-13*L);for(const q of head)q.opens=true}
 // the fish eaten to its ribs between head and tail
 if(since(.65)){const f=w.bones(/^fish$/)[0].cubes,sc=f.slice(0,14);for(let i=4;i<12;i++){const c=sc[i],p=middle(c),l=c.size[0];resize(c,[.2,1,.5]);
  for(const s of[-.25,.25])for(const up of[1,-1]){const h=l*(up>0?.34:.5);w.box('fish',add(p,[s*5,up*h*.62,up>0?.6:-1.2]),[.9,h,.9],'fish',{px:2,ex:[1,.25*up,0],ey:[-.22*up,up,0]})}}
 w.drop(/^fish$/,({n})=>n>17&&n<22&&n%2==0)}
 // the horses starved: thin bellies, thin legs
 const starve=k=>k.map(v=>1-(1-v)*L);for(const b of w.bones(/^horse_/))b.cubes.forEach((c,i)=>{if(i==0)resize(c,starve([.8,1,.72]));else if(i==1)resize(c,starve([.92,1,.86]));else if(i==2||i==3)resize(c,starve([.82,1,.7]));else if(i>14)resize(c,starve([c.size[2]?.8:1,1,.8]))});
 // rags hanging from arms, thighs, ruff and cape
 const rag=(bone,x,y,z,l,wd,sway=0)=>w.box(bone,P(x+sway*l*2,y+l*3.3,z),[wd,l,0],'rag',{px:2,ex:[1,hash(x,y,5)*.3-.15,hash(x,y,6)-.5],ey:[sway,1,0]});
 for(const[b,x0,y0,x1,y1,z,l,n]of[['arm_right_1',200,350,270,372,3,15,4],['arm_right_2',178,414,250,420,-4,17,4],['arm_right_3',196,540,270,500,2,14,3],['arm_left_1',480,366,590,366,4,15,5],['arm_left_2',500,412,560,420,-6,18,3],['arm_left_3',470,490,548,590,1,13,3],
  ['thigh_right',150,660,300,700,-16,19,5],['thigh_left',440,700,590,690,-14,19,5],['ruff',262,300,478,300,-13,11,6],['wing_right',120,470,230,480,17,30,5],['wing_left',510,480,620,470,17,30,5]])
  for(let i=0;i<n;i++){if(!since(.2))break;const t=(i+.5)/n,h=hash(x0,i,42);rag(b,x0+(x1-x0)*t+h*10-5,y0+(y1-y0)*t,z,l*(.7+h*1.1)*(.3+.7*L),2.6+h*3,(h-.5)*.24)}
 for(const b of m.bones)b.cubes.forEach((c,i)=>{c.src??=b.name+' +'+i});
 return w}
/** Cloth, hair and feathers end in tatters: whether this texel is gone. */
function torn(x,g,big,L){const{p,n,s,o,v}=x;
 if((g=='cloth'||x.kind=='rag')&&n[1]<.6){const str=noise([p[0]/2.2,p[1]/26,p[2]/2.2],4),low=x.kind=='velvet'?0:x.kind=='rag'?clamp(v*1.5-.35):clamp((v-.45)*1.7);if(str<low*.62*(.25+.75*L))return true;if(x.kind=='velvet'&&str<.2*L&&big<.42)return true}
 if(g=='feather'&&x.card&&noise([p[0]/2.2,p[1]/26,p[2]/2.2],4)<clamp(v*1.2-.2)*.62*L)return true;if(g=='fur'&&x.kind!='mane'&&big<.4*L&&o>.5&&x.seed%3)return true;
 if(g=='cloud'&&big<.34*L)return true;
 if(g=='flower'&&x.card&&noise(mul(p,1/3),6)<.17*L)return true;if(g=='white'&&x.card&&noise([p[0]/1.6,p[1]/9,p[2]],7)<clamp(v*.9-.3)*L)return true;
 return(g=='gold'||g=='star')&&!x.card&&noise(mul(p,1/3),8)<.16*L&&o>.6&&x.kind.startsWith('worked')}
/** Light that reaches a texel; the inner edge of the great ring always holds a little, so that his outline shows at night. */
const lit=(w,x)=>x.kind.startsWith('worked')&&x.bone=='halo'&&Math.hypot(x.p[0],x.p[1]-87.6)<50.6?.45:Math.max(w.light(x.p,x.n,w.globe),w.light(x.p,x.n,w.eye));
/** The base color under so much teal light. */
function shine(c,l,cut=.13){if(l<cut)return c;const k=l>.62?1:l>.42?.62:l>.27?.36:.19,b=lum(c);return[...TEAL.map((v,i)=>Math.min(255,c[i]*.35*k+v*k*(.3+b*.9))),1]}
/** The faint edge of his own light on antlers and staff, by which he can be told at night. */
const rimmed=x=>(/^antler/.test(x.bone)||/^staff/.test(x.bone))&&(x.f=='north'||x.f=='south')&&(x.card?false:x.i==0||x.j==0&&x.bone=='staff_spiral');
const rim=(c,x)=>[...blend(c,[74,168,134],.5).map(v=>v*(.62+.22*hash(x.j>>2,x.seed,9))),1];
/** The eye half shut, a dull light under the lid. */
function eye(x,{lid=.46,skin,white,iris}){const big=x.W>40;                                   // the white is the wide card
 if(x.f=='south')return null;if(big){const curve=lid-.1*Math.cos((x.u-.5)*3);if(x.v<curve)return x.v>curve-.07?skin[0]:skin[x.v>curve-.2?2:1];return step(white,x.s*.9*(x.v<curve+.12?.5:1))}
 if(x.v<(lid-.5)*8.5/6+.5-.06)return null;const l=lum(x.t);return l<.06?[6,12,12]:[...step(iris,x.s),1]}
/** The eye while it is still his: green, the lid a little heavy, the white gone to ivory. */
function openEye(x,L){if(x.f=='south')return null;const big=x.W>40;if(big){const curve=.42*L-.1*Math.cos((x.u-.5)*3);if(x.v<curve)return x.v>curve-.06?[34,30,36]:[20,17,22]}else if(x.v<(.42*L-.5)*8.5/6+.44)return null;
 const c=x.t.slice(0,3).map((v,i)=>v*(big?[.94,.88,.74][i]:.92));return big||lum(c)<.2?c:[...c.map(v=>v*.8),1]}
/** The moon without its specks. */
const calmMoon=x=>{const l=lum(x.t);return x.kind!='moon'?x.s:x.t[2]>x.t[0]?.35:l>.48?.8:x.s};
const spirit=(x,ramp)=>[...step(ramp,Math.pow(lum(x.t),.8)),1];
const GHOST=[[7,24,25],[14,52,48],[30,98,84],[66,160,130],[122,226,182],[206,255,232]];
/** A sleeping flower keeps a breath of its own color and lies a little lighter than what is behind it. */
const pressed=(c,x)=>{const g=lum(x.t)*255,hue=x.t.slice(0,3).map(v=>g+(v-g)*.62);return blend(c.map(v=>Math.min(255,v*1.12+8)),hue.map(v=>v*.86),.42)};

// ---------------------------------------------------------------------------------------------- faded
const ASH={skin:[[9,8,11],[17,15,19],[29,26,31],[48,44,48]],cloth:[[12,9,13],[23,17,23],[37,28,34],[58,46,50]],wound:[[20,18,21],[42,38,40],[70,65,64],[102,95,88]],fur:[[40,36,36],[76,70,66],[112,104,95],[146,137,122]],
 hand:[[44,40,40],[84,77,72],[126,117,106],[164,154,138]],bone:[[46,40,36],[90,81,70],[140,129,110],[186,174,150]],feather:[[13,11,14],[26,23,27],[46,41,44],[82,75,72]],gold:[[17,14,13],[36,30,24],[62,52,37],[94,80,54]],
 star:[[30,26,22],[70,60,44],[112,98,70],[146,130,96]],moss:[[13,12,12],[24,22,21],[38,34,31],[58,52,46]],cloud:[[13,12,16],[23,22,28],[37,36,43],[55,53,60]],horse:[[38,34,34],[82,75,68],[128,119,105],[170,159,140]],pit:[[16,13,14],[24,19,20]],
 white:[[34,31,33],[74,68,66],[118,110,102],[160,150,136]],stone:[[30,28,30],[58,54,54],[88,82,79],[118,110,104]],moon:[[40,37,38],[88,82,78],[136,128,118],[176,167,152]],sun:[[30,25,20],[66,55,38],[104,88,60],[142,124,88]],
 book:[[14,11,12],[27,21,20],[44,35,30],[88,76,54]],fish:[[18,17,20],[38,36,38],[66,62,61],[104,98,92]],skull:[[24,19,20],[80,72,64],[134,124,106],[178,166,142]],petal:[[26,22,20],[54,47,39],[86,76,60],[118,106,84]],flower:[[24,18,18],[62,50,45],[108,92,77],[150,133,111]]};
/** What a material is worth while it holds out: what our light has done to its color (a factor for red, green and blue),
 *  and how early it gives in to ash compared with the others. White goes to ivory, red to dark wine, gold dulls. */
const HOLD={skin:[[.86,.8,.92],1],cloth:[[.88,.5,.62],.85],wound:[[.8,.72,.62],1],fur:[[.92,.84,.68],1],hand:[[.92,.84,.7],.7],bone:[[.88,.78,.6],.9],feather:[[.66,.6,.66],1.2],gold:[[.7,.6,.44],1],star:[[.8,.7,.5],.6],moss:[[.8,.88,.62],1],cloud:[[.5,.5,.62],1],
 horse:[[.93,.85,.71],.6],pit:[[.4,.4,.4],1],white:[[.93,.86,.73],.7],stone:[[.74,.7,.66],1],moon:[[.93,.87,.75],.5],sun:[[.84,.72,.46],.4],book:[[.8,.68,.58],.8],fish:[[.7,.76,.8],.8],skull:[[.88,.78,.6],.7],petal:[[.95,.86,.66],.6],flower:[[1,.9,.84],.3]};
/** The value below which a share of the world's noise lies, so that a level says how much is worn. */
const below=s=>s<=0?-1:s>=1?2:.5+.15*4.91*(s**.14-(1-s)**.14);
/** The first color of a texel, as far as it has held out at a level below 1; null where only ash is left. */
function held(x,g,big,L){const[tint,early]=HOLD[g]||HOLD[{rag:'cloth'}[x.kind]]||HOLD.stone,{p,o,v}=x,own=INSTRUMENTS.findIndex(i=>i.bones.test(x.bone))>=0,a=clamp(L/.6,0,1.25),worn=x.e>0&&o>.45;
 // cloth goes from the hem up, gold dulls in its corners and stays bright where hands and wind rub it
 const at=.62*big+.38*noise(mul(p,1/3.2),21)+(g=='cloth'?(.45-v)*.3*(x.H>8?1:0):/^(gold|sun|star)$/.test(g)?(worn?.4:(o-.6)*.35):x.e>0?-.05:0);
 if(at<below(L**1.5*early))return null;
 let c=x.c.added?x.kind=='rag'?[118,26,34]:x.t.slice(0,3):x.t.slice(0,3);const grey=lum(c)*255,gild=/^(gold|sun|star)$/.test(g)&&worn,hue=(own?.24:.06)*a+clamp(L-.5)*(own?.7:1.1);
 c=c.map((q,i)=>(q+(grey-q)*hue)*(1+(tint[i]-1)*a*(gild?.25+clamp(L-.5)*1.6:1)));
 // asleep, an instrument lies a step darker than when it wakes
 const shade=1+a*((.7+.5*o+(big-.5)*.5-(p[2]>6?.12:0)+(x.e<0?-.1:0)+(gild?.14:0))*(own?.86:1)-1);return c.map(q=>Math.min(255,Math.round(q*Math.round(shade*9)/54)*6))}
/** A few fine cracks that let his own light out, and more that don't. */
function crackedAt(x,g,L){if(L<.2||x.card||/^(look|head)/.test(x.bone)||!/^(skin|hand|horse|moon|stone|bone|skull)$/.test(g))return 0;const q=cell(x.p,13,31);return q.edge>.34||q.rnd>L**1.5*1.15?0:q.rnd2<.3&&!/^(horse|moon|skull)$/.test(g)?2:1}
const FLAT=g=>g=='moss'?.1:/^(gold|cloud|fur)$/.test(g)?.2:g=='fish'?.45:g=='horse'||g=='bone'||g=='hand'?.45:.8;
const faded=L=>(m,P)=>{const w=start(m,P,L);
 w.paint(x=>{const g=group(x.kind,x.bone),{p,n,o,j,f}=x;
  if(g=='spirit')return spirit(x,GHOST);if(g=='glass')return x.s>.9?[...TEAL,1]:[58,84,76];if(g=='eye')return L<.9?openEye(x,L):eye(x,{skin:ASH.skin.slice(1),white:ASH.white,iris:[[14,48,42],[34,96,80],[62,146,116]]});
  const big=noise(mul(p,1/9),3);if(torn(x,g,big,L))return null;
  if(L<1){const l=lit(w,x)*(x.bone=='halo'?.6:1),crack=crackedAt(x,g,L),c=held(x,g,big,L);if(crack==2)return[...step(LIGHT,.35+.6*x.o),1];if(crack)return blend(x.t.slice(0,3).map(v=>v*.45),[24,20,22],.4);if(c)return l<.2&&rimmed(x)?rim(c,x):shine(c,l,.2)}
  const ramp=ASH[g]||ASH[{rag:'cloth'}[x.kind]]||ASH.stone,flat=FLAT(g);
  let k=(flat*calmMoon(x)+(1-flat)*.62)*(.35+.75*o)+(big-.5)*.5;if(x.e>0&&big>.42)k+=.24;if(x.e<0)k-=.16;if(p[2]>6)k-=.12;
  // ribs through the hide
  if(g=='horse'&&x.W>4&&x.H>8&&n[1]<.7){const a=(x.seed+j)%4;if(a==0)k-=.42;if(a==1)k+=.1}
  let c=step(ramp,clamp(k,0,.999));if(g=='flower'&&x.card)c=pressed(c,x);const l=lit(w,x);
  return l<.13&&rimmed(x)?rim(c,x):shine(c,l)})};

// ---------------------------------------------------------------------------------------------- peeling
const HUSK={...ASH,skin:[[12,11,15],[23,21,27],[38,35,42],[58,54,60]],cloth:[[24,12,16],[44,20,25],[66,30,34],[90,46,46]],hand:[[60,56,56],[104,97,92],[146,138,128],[182,173,160]],white:[[50,47,50],[98,92,90],[146,138,130],[188,179,166]],
 cloud:[[34,34,42],[56,56,66],[82,82,92],[110,109,118]],gold:[[30,24,18],[60,49,32],[96,80,50],[130,112,72]],moss:[[20,20,20],[34,35,32],[54,54,48],[78,76,66]],fish:[[26,26,30],[52,51,54],[84,82,82],[122,118,112]]};
const LIGHT=[[8,34,33],[14,60,54],[28,104,88],[62,164,132],[104,216,170]];
const AWAY=unit([-.8,.62,.1]);
const peeling=L=>(m,P)=>{const w=start(m,P,L);
 const much=p=>.36-p[0]/50*.66+(p[1]-80)/80*.12+(noise(mul(p,1/24),11)-.5)*.75;
 const calm=/^(eye|look|head|veil|sun|moon|skull|horse_|staff|globe|glass|spirit|charm|star|dangle|book|hand_|flower|extra_cross|strings)/;
 const SIZE=10,off=(p,bone,thin)=>{const q=cell(p,SIZE,12);q.off=q.rnd<clamp((much(q.mid)-.42)*1.5)*(calm.test(bone)?.12:thin?.2:.95);return q};
 const thin=(c,bone)=>Math.min(...c.size)<4.6&&!/^(cape|mantle)/.test(bone);
 // whole pieces are missing; what they carried hangs on in the air
 const gaps=[[648,328,10,6],[600,776,-31,9],[156,282,11,4.5],[607,452,-22,6],[168,790,-29,4]].map(([x,y,z,r])=>({at:P(x,y,z),r}));
 for(const b of m.bones){if(/^(halo|horse|cloud|cape|wing|flower|globe|glass|spirit|ribbon|sun|moon|look|head|eye|veil|extra_cross|strings|staff_spiral)/.test(b.name))continue;b.cubes=b.cubes.flatMap(c=>{for(const g of gaps){const A=axes(c.rotation),p=middle(c),d=sub(g.at,p),y=dot(d,A[1]),side=len(sub(d,mul(A[1],y)));if(side>g.r+2)continue;
   const a=.5+(y-g.r)/c.size[1],e=.5+(y+g.r)/c.size[1];if(a>=1||e<=0)continue;const out=[];for(const[q,r]of[[0,a],[e,1]])if(r-q>.02&&(r-q)*c.size[1]>.6){const k={...c,from:[...c.from],size:[...c.size],pivot:[...c.pivot],rotation:[...c.rotation]};crop(k,q,r);k.first={at:middle(k),A:axes(k.rotation)};out.push(k)}return out}return[c]})}
 const drift=(c,d,deg)=>{move(c,d);turn(c,middle(c),[0,0,1],deg);c.drifts=true};
 for(const c of w.cubes(/^halo$/)){const i=c.n;if(i>33)continue;const k=i<4?1-i*.12:i<11?1-(i-4)*.13:0;if(k>0){const p=middle(c);drift(c,mul(unit([p[0],p[1]-88,-2]),k*7*hash(i,0,50)),(hash(i,1,50)-.5)*70*k)}}w.drop(/^halo$/,({n})=>[1,5,12].includes(n));
 for(const c of w.cubes(/^antler_left$/)){const i=c.n,t=i<12?i-6:i<17?i-14:i<21?i-19:-1;if(t>0)drift(c,mul(AWAY,t*1.7),t*7)}
 w.drop(/^horse_5$/,c=>c.size[1]&&(c.n==0||c.n>16));w.drop(/^ruff$/,(c,i,p)=>p[0]<-13&&hash(c.n??i,3,50)<.45);w.drop(/^wing_left$/,({n})=>n>8&&n%2);
 // the plates that have come off: each hole's own piece, near it or already carried away
 const holes=new Map;for(const b of m.bones){if(/^(globe|glass|spirit|eye|veil|extra_cross|strings)/.test(b.name))continue;for(const c of b.cubes){if(c.size.includes(0))continue;const A=axes(c.rotation),p=middle(c);
  for(const a of[0,1,2])for(const e of[1,-1]){const n=mul(A[a],e),[q,r]=[0,1,2].filter(t=>t!=a);if(n[2]>.5)continue;for(let y=1;y<c.size[q];y+=2.5)for(let z=1;z<c.size[r];z+=2.5){const t=add(add(add(p,mul(n,c.size[a]/2)),mul(A[q],y-c.size[q]/2)),mul(A[r],z-c.size[r]/2)),k=off(t,b.name,thin(c,b.name));if(!k.off)continue;
   const h=holes.get(k.id)||holes.set(k.id,{n:[0,0,0],p:[0,0,0],c:0,k,b:b.name,kind:c.mat.kind||b.name,w:Math.max(3,[...c.size].sort((a,b)=>b-a)[1]*1.1)}).get(k.id);h.n=add(h.n,n);h.p=add(h.p,t);h.c++}}}}
 // none may hide what the players have to watch
 const show=[[370,193,-11,11],[644,510,-10,12],[612,86,-20,11],[92,256,-20,14],[368,628,-24,12],[372,450,-16,9]].map(([x,y,z,d])=>[P(x,y,z),d]);
 w.fill();for(const h of holes.values()){if(h.c<4)continue;const p=mul(h.p,1/h.c),n=unit(h.n),k=h.k,far=k.rnd2;if(h.b.startsWith('cloud')&&k.rnd<.3)continue;if(w.open(add(p,n),n)<.55)continue;
  const d=far<.45?1.6+far*4:6+(far-.45)**1.5*70*clamp(much(p)),at=add(add(p,mul(n,far<.45?d:4)),mul(AWAY,far<.45?d*.5:d)),s=Math.min(h.w,far<.45?SIZE*.7:SIZE*(.78-far*.45)),side=Math.abs(n[1])>.8?[1,0,0]:cross([0,1,0],n),tip=(far<.45?26:90)*(k.rnd+.3);
  if(show.some(([a,d])=>Math.hypot(at[0]-a[0],at[1]-a[1])<d&&at[2]<a[2]+6))continue;let ex=unit(side),ey=unit(cross(n,ex));const first={at:p,A:[ex,ey,cross(ex,ey)]},ax=unit([k.rnd-.5,far-.3,.5]);ex=spin(ex,ax,tip);ey=spin(ey,ax,tip);w.box(h.b,at,[s*(.8+k.rnd*.6),s,.5],h.kind,{ex,ey,px:2,set:{plate:true,first}});
  // splinters of it, drawn out along the way it went
  for(let i=0;far>.3&&i<2;i++){const e=hash(h.c,i,51),q=add(at,add(mul(AWAY,(i+1)*(6+e*5)),[0,(e-.5)*9,(hash(i,h.c,52)-.5)*8]));if(q[1]<4||show.some(([a,d])=>Math.hypot(q[0]-a[0],q[1]-a[1])<d&&q[2]<a[2]+6))continue;w.box(h.b,q,[s*(.7-i*.2),s*(.62-i*.16),.5],h.kind,{px:2,ex:spin(ex,n,i*50+20),ey:spin(ey,n,i*50+20),set:{plate:true,first}})}}
 const shineThrough=p=>{const l=1.02-Math.hypot(p[0]+8,(p[1]-96)*.8)/72+(noise(mul(p,1/13),14)-.5)*.5;return[...step(LIGHT,clamp(l,0,.999)),1]};
 w.paint(x=>{const g=group(x.kind,x.bone),{p,n,s,o,j}=x;
  if(g=='spirit')return spirit(x,GHOST);if(g=='glass')return x.s>.9?[...TEAL,1]:[58,84,76];if(g=='eye')return L<.9?openEye(x,L*.6):x.f=='south'?null:x.W>40?step(HUSK.white,x.s*.85):lum(x.t)<.06?[5,16,15]:[...step([[16,54,48],[38,108,88],[70,160,128]],x.s),1];
  const big=noise(mul(p,1/9),3),ramp=HUSK[g]||HUSK[{rag:'cloth'}[x.kind]]||HUSK.stone;if(!x.c.plate&&torn(x,g,big,L))return null;let inner=false,crack=false;
  if(!x.c.plate){for(const q of gaps)if(len(sub(p,q.at))<q.r+2.6&&!/^(cape|wing|mantle|halo)/.test(x.bone)){if(x.f=='up'||x.f=='down'||len(sub(p,q.at))<q.r+1+noise(mul(p,1/2),15)*1.6)inner=true}
   const k=off(p,x.bone,thin(x.c,x.bone));if(k.off&&(!x.card||g!='star')){if(k.edge<.9)return[8,9,11];inner=true}else crack=k.edge<.42&&much(p)>.36}
  if(inner)return shineThrough(p);if(crack)return ramp[0];
  // what still clings to him has faded further by then
  const c0=L<1&&held(x,g,big,Math.min(.95,L+.12));if(c0){const l=lit(w,x);return l<.24&&rimmed(x)?rim(c0,x):shine(c0,l,.24)}
  const flat=FLAT(g);let k=(flat*calmMoon(x)+(1-flat)*.62)*(.4+.7*o)+(big-.5)*.4;if(x.e>0)k+=.2;if(x.e<0)k-=.16;if(p[2]>6)k-=.14;if(x.c.plate)k+=.16;
  if(g=='horse'&&x.W>4&&x.H>8&&n[1]<.7){const a=(x.seed+j)%4;if(a==0)k-=.42;if(a==1)k+=.1}
  let c=step(ramp,clamp(k,0,.999));if(g=='flower'&&x.card)c=pressed(c,x);const l=lit(w,x);
  return l<.24&&rimmed(x)?rim(c,x):shine(c,l,.24)})};
/** The boxes of the instruments with the colors they wake in. */
const awake=state=>(m,P)=>{const old=new Map;for(const b of m.bones)for(const c of b.cubes)old.set(b.name+' '+b.cubes.indexOf(c),c.mat);
 state(m,P);for(const b of m.bones){const i=instrument(b.name);if(i<0){b.cubes=[];continue}for(const c of b.cubes){const first=old.get(c.src);if(!first||c.plate){c.skip=true;continue}const kind=first.kind||b.name,seed=hash(c.n,b.name.length,71)*9999|0;
  c.mat=(f,W,H,r)=>{const A=axes(c.rotation),q=first(f,W,H,r,c),mid=middle(c);return(a,z)=>{const t=q(a,z);if(!t)return null;const u=(a+.5)/W,v=(z+.5)/H,p=add(mid,add(mul(A[0],(.5-u)*(c.size[0]||c.size[2])),mul(A[1],(.5-v)*c.size[1])));return woken(INSTRUMENTS[i].name,{u,v,f,t,kind,p,seed,H},W,H)}}}
  b.cubes=b.cubes.filter(c=>!c.skip)}};
export const STATES={faded,peeling};

// ---- both states in one model
/** The turn, as a quaternion, that takes the axes A to B. */
function quaternion(A,B){const r=(i,j)=>A.reduce((n,a,k)=>n+B[k][i]*a[j],0),w=Math.sqrt(Math.max(0,1+r(0,0)+r(1,1)+r(2,2)))/2;
 if(w>.02)return[(r(2,1)-r(1,2))/4/w,(r(0,2)-r(2,0))/4/w,(r(1,0)-r(0,1))/4/w,w];
 const x=Math.sqrt(Math.max(0,1+r(0,0)-r(1,1)-r(2,2)))/2,y=Math.sqrt(Math.max(0,1-r(0,0)+r(1,1)-r(2,2)))/2,z=Math.sqrt(Math.max(0,1-r(0,0)-r(1,1)+r(2,2)))/2;return x>=y&&x>=z?[x,r(1,0)/2/x,r(2,0)/2/x,0]:y>=z?[r(1,0)/2/y,y,r(2,1)/2/y,0]:[r(2,0)/2/z,r(2,1)/2/z,z,0]}
const short=(v,n=3)=>+v.toFixed(n)+0;
export function worn(L=WORN){const build=look=>{let P_;const m=bula({look:(m,P)=>{P_=P;look(m,P)}});m.P=P_;return m};
 const T=build(faded(L)),B=build(peeling(L)),TA=build(awake(faded(L))),BA=build(awake(peeling(L))),heart=HEART(T.P);
 const when=p=>clamp(.04+.86*len(sub(p,heart))/REACH+(noise(mul(p,1/7),77)-.5)*.3);
 const parts={heart:heart.map(v=>short(v,2)),instruments:INSTRUMENTS.map(({name})=>({name,wakes:[],bones:[]})),bones:{}},m=build(()=>{});m.id='bula_worn';m.tw=2048;m.th=4096;m.tex=new Uint8ClampedArray(m.tw*m.th*4);m.glow=new Uint8ClampedArray(m.tw*m.th*4);
 const last=c=>{const A=axes(c.rotation),p=middle(c);return[-1,1].map(e=>add(p,mul(A[1],e*c.size[1]/2)))};
 const turnTo=(c,{at,A},shift)=>{const d=sub(add(at,shift),middle(c)),q=quaternion(axes(c.rotation),A);return[...d.map(v=>short(v,2)),...q.map(v=>short(v))]};
 for(const b of m.bones){const of=M=>M.bones.find(q=>q.name==b.name).cubes,i=instrument(b.name),lines=parts.bones[b.name]=[];
  const same=OWN.test(b.name)||/^(glass|spirit)/.test(b.name),shift=/^(head|eye|eye_white|veil|antler|horn|tusk|charm|star_right|star_left|crown)/.test(b.name)?[0,-1,-12]:[0,0,0];
  const box={name:b.name};if(i>=0&&of(TA).length){const all=of(TA).flatMap(c=>last({...c,...(c.opens?{}:{})}));box.lo=[0,1,2].map(k=>Math.min(...all.map(p=>p[k])));box.hi=[0,1,2].map(k=>Math.max(...all.map(p=>p[k])));box.mid=mul(add(box.lo,box.hi),.5);
   parts.instruments[i].wakes.push(b.name);const a=Object.entries(INSTRUMENTS[i].aura).find(([k])=>k.length>3&&b.name.includes(k)||b.name==k);if(a)parts.instruments[i].bones.push([b.name,...a[1][0],a[1][1],...box.mid.map(v=>short(v,2))])}
  b.cubes=[];const put=(c,kind,times,move)=>{b.cubes.push(c);c.line=lines.length;lines.push([kind,...times.map(v=>short(v)),...(move||[])])};
  if(same){for(const c of of(T))put(c,5,[0,0]);continue}
  for(const c of of(T))put(c,0,last(c).map(when),c.opens&&turnTo(c,c.first,shift));
  for(const c of of(B))c.plate?put(c,2,[0,1].map(()=>when(c.first.at)),turnTo(c,c.first,shift)):put(c,1,last(c).map(when),c.drifts?turnTo(c,c.first,shift):c.opens&&turnTo(c,c.first,shift));
  if(i>=0)for(const[M,kind]of[[TA,3],[BA,4]])for(const c of of(M))put(c,kind,last(c).map(p=>clamp(INSTRUMENTS[i].order(p,box))),c.opens&&turnTo(c,c.first,shift))}
 m.pack();
 // no more of the texture than is used
 const rows=m.th=Math.ceil(m.used/64)*64;m.tex=m.tex.subarray(0,m.tw*rows*4);m.glow=m.glow.subarray(0,m.tw*rows*4);
 // which boxes hold any light, so that the others aren't drawn a second time
 for(const b of m.bones)for(const c of b.cubes){const[x,y]=c.uv,W=2*(c.size[0]+c.size[2])*c.px,H=(c.size[1]+c.size[2])*c.px;let any=false;for(let j=0;j<H&&!any;j++)for(let i=0;i<W&&!any;i++)any=m.glow[((y+j)*m.tw+x+i)*4+3]>0;if(any)parts.bones[b.name][c.line][0]+=8}
 const count=[0,0,0,0,0,0];for(const l of Object.values(parts.bones).flat())count[l[0]&7]++;
 return{m,parts,count,T}}

/** A round glow in steps, whole texels. */
function aura(){const N=48,o=new Uint8ClampedArray(N*N*4);for(let y=0;y<N;y++)for(let x=0;x<N;x++){const X=x+.5-N/2,Y=y+.5-N/2,r=Math.hypot(X,Y)/(N/2),a=Math.atan2(Y,X),ray=.5+.5*Math.cos(a*8),v=clamp(1-r)**1.7*(.72+.28*ray*(r>.3?1:0)+(r<=.3?.28:0))*(.35+.65*clamp(r/.42)),k=Math.round(v*9)/9*200;o.set([k,k,k,255],(y*N+x)*4)}return[N,N,o]}

/** Coarser steps of color, finer in the dark. Nobody sees them, and the files are a third smaller. */
const coarse=t=>t.map((v,i)=>i%4==3?v:t[i-i%4+3]?Math.min(255,v<48?Math.round(v/6)*6:Math.round(v/12)*12):0);

if(import.meta.url.endsWith(process.argv[1]?.split('/').pop())){const level=+(process.argv[2]??WORN),name=process.argv[3]||'bula_worn',{m,parts,count,T}=worn(level),dir=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname;
 const geo=m.geo();Object.assign(geo['minecraft:geometry'][0].description,{visible_bounds_width:24,visible_bounds_height:22,visible_bounds_offset:[0,10,0]});for(const b of geo['minecraft:geometry'][0].bones)for(const c of b.cubes)if(c.size[2]==0)delete c.uv.south;
 for(const[d,f,v]of[['geo/entity',name+'.geo.json',JSON.stringify(geo)+'\n'],['wear',name+'.json',JSON.stringify(parts)+'\n'],['textures/entity',name+'.png',png(m.tw,m.th,coarse(m.tex))],['textures/entity',name+'_light.png',png(m.tw,m.th,coarse(m.glow))],['textures/entity','bula_aura.png',png(...aura())]]){fs.mkdirSync(dir+d,{recursive:true});fs.writeFileSync(dir+d+'/'+f,v)}
 if(name=='bula_worn'){T.pack();T.id=name;T.tex=coarse(T.tex);T.glow=coarse(T.glow);fs.writeFileSync(new URL('../bula_worn.bbmodel',import.meta.url),JSON.stringify(T.bbmodel()))}
 console.log('boxes',m.cubes().length,'by kind',count.join(' '),'texture rows',m.used)}
