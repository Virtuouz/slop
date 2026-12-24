// Round 3. The skeleton's line from Leather to Netherite: one person's fall. A student of archery and magic, who keeps
// the braid, the mustard scarf, the satchel and the ring all the way down, while the rose magic takes more of them at
// every step, until the master's own spine is the bow. Front is -Z. As in today's model the script calls +X (the bow
// side) "left"; write() swaps the names. Names kept from today's bone_sovereign, empty where a look has nothing there.
import{wave,sh,mix}from'./kit.mjs';
import{rng}from'./lib.mjs';
import*as L from'./skeleton_lib.mjs';
const{bar,path,make,ground}=L;
export const ROSE=[142,20,86],HOT=[176,44,112],PLUM=[50,5,38],CORE=[255,158,208];
export const TIERS=['leather','gold','iron','diamond','netherite'];
const S=[[1,'left'],[-1,'right']];

// ---- painters. Everything here is drawn: folds, strands, seams, cracks. The seed comes from the cube, not from luck.
const R=c=>rng(Math.round(c.from[0]*31+c.from[1]*11+c.from[2]*17+c.size[0]*5+c.size[1])+77);
const out=(c,f,y,g=0)=>[...(f=='down'?sh(c,.6):c),g||(y==0&&f!='up'&&f!='down'?.1:0)];
/** Cloth: folds running down, a stitched patch now and then, a worked hem, a ragged edge if wanted. */
export const cloth=(base,{patch=1,hem,ragged=0}={})=>(f,w,h,r,c)=>{const q=R(c),k=[...Array(w)].map((_,x)=>[1.13,.99,.86,1.04][(x+(q()<.3?1:0))%4]),
 p=patch&&w>3&&h>4?{x:Math.floor(q()*(w-2)),y:1+Math.floor(q()*(h-4)),w:3,h:3}:null,cut=[...Array(w)].map((_,x)=>ragged?Math.floor(q()*ragged*(x%2?1:.4)):0);
 return(x,y)=>{if(ragged&&f!='up'&&f!='down'&&y>=h-cut[x])return[0,0,0,0,0];let col=sh(base,k[x]*(1-.14*y/h));
  if(y%5==3&&(x+y)%3==0)col=sh(col,.8);
  if(p&&x>=p.x&&x<p.x+p.w&&y>=p.y&&y<p.y+p.h)col=sh(mix(base,[150,126,92],.35),(x-p.x)%2?.93:1.07);
  if(p&&y==p.y-1&&x>=p.x&&x<p.x+p.w)col=x%2?mix(base,[150,134,106],.55):sh(base,.65);
  if(y>h*.6&&(x*5+y*3+w)%7<2)col=mix(col,[58,44,30],.45);if(h>3&&y==h-2&&hem)col=x%3?mix(hem,base,.25):sh(hem,.7);if(y==h-1&&h>2)col=sh(col,.74);if(y==0)col=sh(col,1.14);return out(col,f,y)}};
/** Leather: a pale worn edge, stitches inside it, creases. */
export const leather=base=>(f,w,h,r,c)=>{const q=R(c),cr=[...Array(3)].map(()=>[Math.floor(q()*w),Math.floor(q()*h)]);
 return(x,y)=>{let col=sh(base,(x+(y>>2))%3==0?.9:(x%3==1?1.07:1));const ex=x==0||x==w-1,ey=y==0||y==h-1;
  if(w>3&&h>3&&((x==1||x==w-2)&&y%2==0||(y==1||y==h-2)&&x%2==0))col=mix(col,[214,188,140],.5);
  if(ex&&w>2)col=sh(col,x?.74:1.18);if(ey&&h>2)col=sh(col,y?.74:1.2);
  for(const[a,b]of cr)if(Math.abs(y-b-((x-a)>>1))==0&&Math.abs(x-a)<3)col=sh(base,.68);return out(col,f,y)}};
/** Hair and cord: strands, with a gloss line. */
export const hair=(base,grey=0)=>(f,w,h,r,c)=>{const q=R(c),k=[...Array(w)].map((_,x)=>x%2?.9+q()*.06:1.04+q()*.08),g=[...Array(w)].map(()=>q()<grey);
 return(x,y)=>{let col=sh(g[x]?mix(base,[176,166,162],.45):base,k[x]);if((y+x*2)%7==2)col=sh(col,1.18);if(y%5==4&&h>4)col=sh(col,.7);return out(col,f,y)}};
/** Skin: shaded sides, a few veins, and whatever runs up it (ink, runes). */
export const skin=(base,{veins=1,ink=0,runes=0,vein=[112,86,128]}={})=>(f,w,h,r,c)=>{const q=R(c),line=new Set;
 for(let n=0;n<veins;n++){let x=Math.floor(q()*w);for(let y=Math.floor(q()*h*.4);y<h;y++){line.add(y*w+x);if(q()<.45)x=Math.max(0,Math.min(w-1,x+(q()<.5?-1:1)))}}
 return(x,y)=>{let col=sh(base,x==0?1.09:x==w-1?.82:(x%2?.96:1.02));if(line.has(y*w+x))col=mix(col,vein,.62);
  if(ink&&y>=h-ink&&(x+y)%2==0)col=[30,24,44];if(ink&&y>=h-2)col=x%2?[36,30,52]:[48,38,62];
  if(runes&&f!='up'&&f!='down'){const at=(w>>1)+((y>>2)%2?-1:0);if(x==Math.max(0,at)&&y%4<2)return[...(y%4==1?HOT:ROSE),.85];if(x==at+1&&y%5==2)return[...PLUM,.5]}
  return out(col,f,y)}};
/** Bone: light ridge, dark hollow, cracks that run and fork, stained joints. seep: rose in the cracks. */
export const boneM=(base,{seep=0}={})=>(f,w,h,r,c)=>{const q=R(c),crack=new Map;
 const run=(x,y,n,d)=>{for(let i=0;i<n&&y<h;i++,y++){if(x<0||x>=w)return;crack.set(y*w+x,i<n*.55);if(q()<.5)x+=d;if(i==2&&q()<.6)run(x-d,y+1,n>>1,-d)}};
 for(let n=0;w>2&&n<1+Math.floor(w*h/90);n++)run(Math.floor(q()*w),Math.floor(q()*h*.6),3+Math.floor(q()*h*.7),q()<.5?-1:1);
 return(x,y)=>{if(crack.has(y*w+x))return seep&&crack.get(y*w+x)&&(y&1)?[...ROSE,.9]:out(sh(base,.62),f,y);
  let col=sh(base,w>2?(x==0?1.07:x==w-1?.83:(x%3==2?.93:1.02)):(x?.93:1.04));
  if((y==0||y==h-1)&&h>3)col=mix(col,[104,82,56],.45);if(y%4==2&&w>2&&x%2)col=sh(col,.9);if(y==0)col=sh(col,1.1);return out(col,f,y)}};
export const wood=(base,{runes=0}={})=>(f,w,h,r,c)=>{const q=R(c);return(x,y)=>{let col=sh(base,(x%2?.86:1.12)*((y+x*3)%9<2?.84:1));
  if(runes&&x==0&&y%4==1&&f!='up')return[...ROSE,.8];if(y==0)col=sh(col,1.3);return out(col,f,y)}};
/** A loose page: pale, torn at one corner, written over in ink, a few letters burning. */
export const page=(f,w,h,r,c)=>{const q=R(c),len=[...Array(h)].map(()=>w-1-Math.floor(q()*3)),cut=[...Array(w)].map((_,x)=>(x*3+c.size[0]+Math.floor(q()*2))%3);
 return(x,y)=>{if(w<3||h<3)return[196,182,146,.3];if(y>=h-cut[x])return[0,0,0,0,0];if(y%2&&y<h-2&&x>0&&x<len[y])return[160,138,112,.2];
  return[...(y>=h-cut[x]-1?[172,154,116]:x==0?[210,196,158]:[198,183,146]),.28]}};
export const ribbon=(f,w,h,r,c)=>(x,y)=>[...((y*3+x)%7<2?PLUM:(y*3+x)%11==5?HOT:ROSE),.85];
/** Magic where flesh was: twisting veins, deep wine, open between them near the end. */
export const wisp=(fade=1)=>(f,w,h,r,c)=>{const q=R(c),ph=q()*6;return(x,y)=>{const s=Math.sin(y*.9+x*1.7+ph),k=y/Math.max(1,h-1);
 if(fade&&k>.55&&(x+y*2+(q()<.5?1:0))%3==0)return[0,0,0,0,0];return s>-.3?[...ROSE,.8]:[...mix(ROSE,PLUM,.6),.55]}};
/** A heart or a shot: dark, with one small bright point. */
export const heart=(f,w,h,r,c)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);return d<.3?[...CORE,1]:d<.75?[...HOT,.9]:[...((x+y)%3?ROSE:PLUM),.7]};
/** A stretched sinew of light: dim, uneven, with knots. */
export const string=(f,w,h,r,c)=>{const q=R(c),g=[...Array(h)].map(()=>q());return(x,y)=>[...(g[y]<.12?PLUM:g[y]>.93?HOT:ROSE),.9]};
export const metal=(f,w,h,r,c)=>(x,y)=>{const e=x==0||y==0,d=x==w-1||y==h-1;return[...(e?[240,212,132]:d?[92,68,30]:(x+y)%2?[178,142,66]:[140,108,48]),e?.18:0]};
export const dark=(f,w,h)=>()=>[10,7,12,0];

const COL={hair:[66,40,32],scarf:[132,104,56],tunic:[66,66,74],vest:[88,62,44],trousers:[64,54,46],boots:[72,52,40],satchel:[100,74,48],wood:[124,92,62]};
const SKIN=[[176,148,132],[158,150,128],[140,124,120],[140,116,122]];
export const BONE=[206,194,164],OLD=[164,146,114],GRIM=[122,104,88];

// ---- the head. kind of face: 0 living, 1 sick (bone shows through), 2 half bone, 3 and 4 skull
const skullFront=(base,{glow=ROSE,size=1}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;const ey=Math.floor(h*.32),mid=(w-1)/2;
 return(x,y)=>{const u=Math.abs(x-mid);
  if(y>=ey-1&&y<ey&&u>=.5&&u<=mid)return[...BONE,.12];if(y>=ey&&y<ey+2+size&&u>=.9&&u<=2.6+size*.4)return x<mid&&y==ey+1&&u<2.2?[...CORE,1]:x>mid&&y==ey+1&&u<2.2?[...ROSE,.9]:[12,6,14,0];
  if(y==ey+3+size&&u<.9)return[24,14,20,0];if(y==h-1)return x%2?[232,222,190,0]:[30,18,24,0];if(y==h-2&&u>2.4)return[96,80,62,0];return b(x,y)}};
function face(kind){const sk=SKIN[Math.min(kind,2)];return(f,w,h,r,c)=>{const b=skin(sk,{veins:kind})(f,w,h,r,c);
 if(f!='north')return(x,y)=>y<2||(f!='down'&&f!='up'&&x<2&&y<h-2)?hair(COL.hair,kind*.12)(f,w,h,r,c)(x,y):f=='up'?hair(COL.hair,kind*.12)(f,w,h,r,c)(x,y):b(x,y);
 const rows=[['hhhhhh','hssssh','kkssks'.slice(0,4)+'kk','kossok','sksnks','dkmmkd','ksssdk'],
  ['hhshsh','hsooss','kkBBkk','kgkkgk','BksnkB','dkttkd','kdBBdk'],
  ['BBhhhh','BBBshh','KKKskk','KgKsok','BKBsks','tttmmd','kBBsdk']][kind],
  M={h:sh(COL.hair,1.1),s:sk,o:[190,180,166],n:sh(sk,.68),m:[104,58,58],d:sh(sk,.64),k:sh(sk,.4),g:[...CORE,1],t:[196,186,156],B:BONE,K:[18,8,18]};
 return(x,y)=>{const ch=rows[y]?.[x],v=M[ch];if(!v)return b(x,y);return v.length>3?v:[...v,ch=='o'?.2:0]}}}
function head(m,t,at,sk){const[x,y,z]=at,H=(f,s,mat,name,o={})=>m.cube('head',f,s,mat,{name,...o}),hr=hair(COL.hair,[0,.2,.4,.6,.7][t]);
 if(t<3){H([x-3,y,z-4],[6,7,6],face(t),'skull');H([x-3,y+6,z-4],[6,2,6],hr,'hair_top',{inflate:.15});H([x-3.4,y+1,z-1],[1,6,3],hr,'hair_side');if(t<2)H([x+2.4,y+1,z-1],[1,6,3],hr,'hair_side');
  H([x-3,y+1,z+1.6],[6,6,1],hr,'hair_back');H([x-.4,y+5.4,z-4.5],[3,1,1],hr,'fringe',{rot:[0,0,-14]});}
 else{H([x-3.5,y,z-4],[7,7,7],skullFront(boneM(sk),{size:1}),'skull');H([x-3.5,y+6.4,z-4.2],[4,1,7],hr,'hair_top');H([x-4,y+2,z-1],[1,5,4],hr,'hair_side');H([x-2,y+2,z+2.6],[5,5,1],hr,'hair_back');
  m.cube('jaw',[x-2.5,y-2.6,z-3.6],[5,2,4],boneM(sk),{name:'jaw',rot:[14,0,0]});H([x-.5,y+6.6,z-4.3],[1,1,4],ribbon,'fissure');}
 m.bone('braid','head',[x-2,y+2,z+3]);}
/** The braid, tied with the same cord at every tier: a chain of plaits with a knot and a tail. */
function braid(m,bn,pts,grey){pts.slice(1).forEach((p,i)=>bar(m,bn,pts[i],p,i%2?2.6:2,hair(COL.hair,grey),'braid'));const a=pts.at(-1),b=pts.at(-2),d=a.map((v,i)=>v+(v-b[i])*.45);
 m.cube(bn,[a[0]-1.5,a[1]-1,a[2]-1.5],[3,2,3],cloth(COL.scarf,{patch:0}),{name:'braid_tie'});bar(m,bn,a,d,1.4,hair(COL.hair,grey),'braid_tail')}
function scarf(m,y,z,w,t,tail){m.cube('torso',[-w/2,y,z-w/2+.5],[w,3,w],cloth(COL.scarf,{patch:0,hem:[240,206,110]}),{name:'scarf'});
 m.cube('torso',[-w/2+.6,y-1,z-w/2-.2],[w-2,2,1],cloth(COL.scarf,{patch:0}),{name:'scarf_fold',rot:[0,0,9]});
 m.bone('drape_right','torso',[-2,y+1,z+w/2]);path(m,'drape_right',tail,[[3,1],[3,1],[2,1]],cloth(COL.scarf,{patch:0,hem:[240,206,110]}),'scarf_tail');}
/** The satchel on the hip: flap, buckle, strap across the chest, and pages that stick out more at every tier. */
function satchel(m,x,y,z,t,shoulder){const C=(f,s,mat,name,o={})=>m.cube('body',f,s,mat,{name,...o});
 C([x-3,y-5,z-2.5],[3,5,5],leather(COL.satchel),'satchel');C([x-3.4,y-2,z-2.8],[4,2,6],leather(sh(COL.satchel,.72)),'satchel_flap',{rot:[0,0,-5]});C([x-3.8,y-2.6,z-.5],[1,2,1],metal,'buckle');
 for(let i=0;i<[1,2,2,4][t];i++)C([x-2.8+(i%2)*.6,y-.6+(i%3)*.4,z-2.2+i*1.2],[2,3,1],page,'satchel_page',{rot:[i*7-8,0,i*13-14]});
 bar(m,'torso',[x-.8,y-1,z-2.6],shoulder,[1.4,1],leather(sh(COL.satchel,.85)),'strap');}
const ring=(m,bn,p)=>m.cube(bn,[p[0]-1.5,p[1],p[2]-1.5],[3,1,3],metal,{name:'ring',inflate:-.15});

/** The bow in the bow hand, upright, its nock five pixels behind the grip. kind: 0 plain ash, 1 runed, 2 mended with bone. */
function bow(m,parent,G,kind,half){m.bone('bow',parent,G,[-6,22,0]);const B=(f,s,mat,name,o={})=>m.cube('bow',f,s,mat,{name,...o});
 const curve=u=>[G[0],G[1]+u*half,G[2]+Math.abs(u)**2*5];
 B([G[0]-1.5,G[1]-2.5,G[2]-1.5],[3,5,3],leather(COL.boots),'grip',{inflate:-.2});
 for(const s of[-1,1]){[.34,.68,1].forEach((u,i)=>bar(m,'bow',curve(s*(u-.34)),curve(s*u),[2.4,2,1.6][i],kind==2&&(i==1&&s>0||i==0&&s<0)?boneM(BONE,{seep:1}):wood(COL.wood,{runes:kind==1&&i<2}),'limb'));
  const tip=curve(s);bar(m,'bow',tip,[tip[0],tip[1]+s*2,tip[2]-1.4],1.4,boneM(OLD),'bow_tip');}
 if(kind==2){for(const s of[-1,1])bar(m,'bow',curve(s*.5),[G[0],G[1]+s*half*.62,G[2]-3],1,boneM(BONE),'splint');B([G[0]-1,G[1]+half*.36,G[2]-.3],[2,2,2],ribbon,'mend',{inflate:.2});}
 const NZ=5;for(const s of[-1,1]){const n=s>0?'top':'bottom';m.bone('string_'+n,'bow',[G[0],G[1]+s*half,G[2]+NZ]).cube('string_'+n,[G[0]-.5,G[1]+(s>0?0:-half),G[2]+NZ-.5],[1,half,1],kind?string:(f,w,h)=>(x,y)=>[...(y%3?[170,160,138]:[124,112,92]),.1],{name:'string',inflate:-.34});}
 m.bone('arrow','bow',[G[0],G[1],G[2]+NZ]);const A=(f,s,mat,name,o={})=>m.cube('arrow',f,s,mat,{name,...o});
 A([G[0]-.5,G[1]-.5,G[2]-9],[1,1,14],wood([188,160,116]),'arrow_shaft',{inflate:-.1});A([G[0]-1,G[1]-1,G[2]-12],[2,2,3],kind?heart:boneM([190,190,200]),'arrow_head',{rot:[0,0,45]});if(kind)A([G[0]-.5,G[1]-.5,G[2]-13],[1,1,1],()=>()=>[...CORE,1],'arrow_point');
 A([G[0]-.5,G[1]-2,G[2]+2],[1,4,3],cloth(kind?[104,30,68]:[140,132,116],{patch:0}),'fletching',{inflate:-.25});m.d={bow:half};m.NZ=NZ;}

// ---- Leather, Gold, Iron: a young archer who studies, one who sickens, one half gone. They stand on their own feet.
function walker(t){const m=make('skeleton_'+TIERS[t],256,61+t,[.8,.81,.82][t]),hipY=15,lean=[7,16,12][t],sy=24,skinM=skin(SKIN[t],{veins:t}),sk=BONE;
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hipY,0]);
 const C=(b,f,s,mat,name,o={})=>m.cube(b,f,s,mat,{name,...o});
 C('body',[-2.5,hipY-1,-1.5],[5,2,3],cloth(COL.trousers),'pelvis');C('body',[-2.5,hipY+.5,-2],[5,1,4],leather(COL.boots),'belt');
 if(t==2)C('body',[1.2,hipY-1.4,-1.9],[3,3,3],boneM(sk),'hip_bone',{rot:[0,0,24]});
 m.bone('tabard','body',[0,hipY,-1.8]);C('tabard',[t==2?-2.5:-2,hipY-5,-2.2],[t==2?3:4,6,1],cloth(COL.tunic,{ragged:2.4+t}),'tunic_skirt');
 for(const[s,n]of S){const x=s*1.7,knee=[s*2,8,[-.8,-2.4,-1.2][t]],boneLeg=t==2&&s>0;
  m.bone('leg_'+n,'root',[x,hipY,0]);bar(m,'leg_'+n,[x,hipY,0],knee,boneLeg?1.5:2.2,boneLeg?boneM(sk,{seep:1}):cloth(COL.trousers,{patch:s<0?1:0,ragged:s<0&&t?3:0}),'thigh');
  m.bone('shin_'+n,'leg_'+n,knee);
  if(boneLeg){bar(m,'shin_'+n,knee,[s*2.3,1,.6],1.3,boneM(sk,{seep:1}),'shin');C('shin_'+n,[knee[0]-1,7,knee[2]-1],[2,2,2],boneM(OLD),'knee');bar(m,'shin_'+n,[s*3,8,knee[2]],[s*2.2,2,1],.6,wisp(0),'seep');
   for(const dx of[-.8,.6])bar(m,'shin_'+n,[s*2.3,1,.6],[s*2.3+dx*1.6,.4,-2.8],.9,boneM(sk),'toe');}
  else{bar(m,'shin_'+n,knee,[s*2.2,2,.5],1.8,skin(sh(SKIN[t],.8),{veins:t}),'shin');bar(m,'shin_'+n,[s*2.2,4.6,.3],[s*2.2,1,.5],2.6,leather(COL.boots),'boot_shaft');C('shin_'+n,[s*2.2-1.5,0,-2.8],[3,2,5],leather(sh(COL.boots,.85)),'boot');}}
 m.bone('torso','body',[0,hipY+1,0],[-lean,0,0]);
 // a narrow chest on a thinner waist
 const coat=cloth(COL.tunic,{ragged:t+1});
 if(t<2){C('torso',[-1.5,hipY+.5,-1],[3,5,2],skinM,'waist');C('torso',[-3,hipY+4,-2],[6,6,4],coat,'chest');C('torso',[-3.3,hipY+3,-2.4],[2,7,1],leather(COL.vest),'vest');C('torso',[1.3,hipY+4,-2.4],[2,6,1],leather(COL.vest),'vest');
  if(t==1){C('torso',[-3.5,hipY+6,.2],[7,6,4],cloth([98,86,80],{ragged:5}),'hump',{rot:[-20,0,0]});C('torso',[-2.5,hipY+9,1.8],[5,4,4],cloth([86,74,70],{ragged:2}),'hump_top',{rot:[-34,0,4]});
   for(let i=0;i<3;i++)C('torso',[-.5,hipY+7+i*2.6,4.6-i*.3+(i==1?.8:0)],[1,2,2],boneM(OLD),'spine_knob',{rot:[-30,0,0]});}}
 else{C('torso',[-3,hipY+4,-2],[3,6,4],coat,'chest');C('torso',[-3.3,hipY+3,-2.4],[2,7,1],leather(COL.vest),'vest');
  // the whole bow side is bare: ribs, spine, a shoulder blade, and magic where the flesh was
  for(let i=0;i<4;i++){const y=hipY+3.6+i*1.9;path(m,'torso',[[.4,y+.6,-2.2],[3,y+.4,-1.8],[3.6,y-.6,1]],[.9,.8],boneM(sk,{seep:i==1}),'rib_left');}
  for(let i=0;i<6;i++)C('torso',[-.5,hipY+.4+i*1.6,0],[2,1,2],boneM(i%2?sk:OLD),'vertebra');
  C('torso',[1,hipY+8,.6],[3,3,1],boneM(sk),'blade');C('torso',[.6,hipY+10,-1],[4,1,2],boneM(sk),'clavicle');C('torso',[.6,hipY+4,-.6],[2,5,1],wisp(1),'inner');}
 m.bone('soul','torso',[1.6,hipY+7,-1.4]);if(t==2)C('soul',[.9,hipY+6,-1.8],[2,2,2],heart,'soul',{rot:[0,0,45]});
 // the long thin neck, pushed forward
 const nk=[0,sy+4.5,[-1.6,-3.4,-2.4][t]];
 bar(m,'torso',[0,sy-.5,0],nk,t==2?1.4:1.8,t==2?boneM(sk):skin(SKIN[t],{veins:1}),'neck_bone');
 scarf(m,sy-1,0,4,t,[[-1.6,sy,2],[-3,sy-4,3.6],[-2.6,sy-9-t*2,3],[-3.8,sy-12-t*2,4]]);
 satchel(m,-2.4,hipY+1,0,t,[2.6,sy-1,-2.2]);
 bar(m,'torso',[-2.4,hipY+3,3.2],[2.4,sy,3.4],[2,2],leather(sh(COL.boots,.9)),'quiver');
 for(let i=0;i<3;i++){bar(m,'torso',[1.2+i*.6,sy-1,3.2+i*.3],[2.6+i*1.2,sy+3.6-i*.4,3.6+i*.3],.7,wood(COL.wood),'shaft');C('torso',[2.2+i*1.2,sy+2.6-i*.4,3.2+i*.3],[1,2,1],cloth(t?[104,30,68]:[150,142,124],{patch:0}),'flight',{rot:[0,0,-22],inflate:-.1});}
 m.bone('neck','torso',[0,sy,0]).bone('look','neck',nk).bone('head','look',nk,[[5,4,9][t],0,[4,12,-9][t]]).bone('jaw','head',[0,nk[1]+1,nk[2]]);
 for(const[s,n]of S)m.bone('antler_'+n,'head',[s*2,nk[1]+7,nk[2]]);
 head(m,t,[0,nk[1]-.6,nk[2]+.6],sk);
 braid(m,'braid',[[-2,nk[1]+3,nk[2]+3],[-3.8,nk[1],nk[2]+1.6],[-3.6,sy-1,-2.4],[-2.8,sy-4,-3],[-2.4,sy-6.5,-3.2]],[0,.15,.35][t]);
 const wrist={};
 for(const[s,n]of S){const bowArm=s>0,out=bowArm?[0,4,2.2][t]:0,sx=s*3.8,sh_=[sx,sy-1.4,0],el=[sx+s*(1+out),sy-8.4+(bowArm&&t==1?1.4:0),1],hd=[sx+s*(1.2+out*1.5),sy-15.4+(bowArm&&t==1?1:0),-1.6];wrist[n]=hd;
  m.bone('arm_'+n,'torso',sh_);
  if(t==2&&bowArm){C('arm_'+n,[sx-1,sy-2.4,-1],[2,2,2],boneM(sk),'shoulder');bar(m,'arm_'+n,sh_,el,1.3,boneM(sk,{seep:1}),'upper_arm');bar(m,'arm_'+n,[sx+1,sy-2,.8],[el[0]-.8,el[1],el[2]-.8],.6,wisp(0),'seep');}
  else{bar(m,'arm_'+n,sh_,el,1.6,skin(SKIN[t],{runes:t==1&&bowArm?1:0}),'upper_arm');C('arm_'+n,[sx-1.5,sy-4,-1.5],[3,4,3],cloth(COL.tunic,{ragged:3}),'sleeve',{rot:[0,0,s*8]});}
  m.bone('forearm_'+n,'arm_'+n,el);
  if(t==2&&bowArm){for(const d of[-.6,.6])bar(m,'forearm_'+n,[el[0]+d,el[1],el[2]],[hd[0]+d*.5,hd[1],hd[2]],.9,boneM(sk,{seep:d>0}),'forearm');C('forearm_'+n,[el[0]-1,el[1]-1,el[2]-1],[2,2,2],boneM(OLD),'elbow');
   path(m,'forearm_'+n,[[el[0]+1.6,el[1],el[2]],[el[0]-.4,el[1]-3,el[2]-1.6],[hd[0]+1.2,hd[1]+1,hd[2]]],[.6,.6],ribbon,'seep');}
  else{bar(m,'forearm_'+n,el,hd,t==1&&bowArm?2.6:1.6,skin(t==1&&bowArm?sh(SKIN[t],.72):SKIN[t],{veins:t,ink:t==0?3:2,runes:bowArm?1:0}),'forearm');
   if(t<2&&!bowArm)C('forearm_'+n,[el[0]-1,el[1]-1,el[2]-1],[2,2,2],cloth(COL.tunic,{patch:0}),'cuff',{inflate:.2});}
  // what has grown out of the sick arm: knots and crooked quills, with the runes running through them
  if(t==1&&bowArm){const at=(k)=>el.map((v,i)=>v+(hd[i]-v)*k),dk=skin([92,78,82],{runes:1,veins:2,vein:PLUM});
   for(const[k,dx,dz,sz,a]of[[.05,1.4,.4,3,30],[.35,1.6,-.6,2,-20],[.6,1.2,.8,3,45],[.2,-.4,1.6,2,10]]){const p=at(k);C('forearm_'+n,[p[0]+dx-sz/2,p[1]-sz/2,p[2]+dz-sz/2],[sz,sz,sz],dk,'growth',{rot:[a,a/2,a]});}
   for(const[k,to]of[[.1,[4.4,2.6,1]],[.45,[4,-1,-1]],[.3,[2.6,1.6,3.6]]]){const p=at(k);bar(m,'forearm_'+n,p,p.map((v,i)=>v+to[i]),.8,boneM(GRIM),'quill');}
   C('arm_'+n,[sx+1,sy-5,-1],[2,2,2],dk,'growth',{rot:[20,10,35]});}
  C('forearm_'+n,[hd[0]-1,hd[1]-1.6,hd[2]-1],[2,2,2],t==2&&bowArm?boneM(sk):skin(SKIN[t],{veins:0,ink:t?1:2}),'hand');
  for(const d of[-.6,.6])bar(m,'forearm_'+n,[hd[0]+d,hd[1]-1,hd[2]],[hd[0]+d*1.4,hd[1]-3.4,hd[2]-.6],.7,t==2&&bowArm?boneM(sk):skin(SKIN[t],{veins:0,ink:3}),'finger');
  if(s<0)ring(m,'forearm_'+n,[hd[0],hd[1]-1.4,hd[2]]);
  m.bone('item_'+n,'forearm_'+n,hd);}
 bow(m,'forearm_left',[wrist.left[0],wrist.left[1]-.6,wrist.left[2]-.4],t,[11.5,12.5,13][t]);
 m.wrist=wrist;return finishOne(m,t)}

// ---- Diamond: more magic than body. No bow: two bare hands shape the shot, over pages and shards of bone that circle.
function caster(){const t=3,m=make('skeleton_diamond',256,64,.9),sk=BONE,hipY=17,sy=29;
 const C=(b,f,s,mat,name,o={})=>m.cube(b,f,s,mat,{name,...o});
 m.bone('root',null,[0,0,0]).bone('body','root',[0,hipY,0]);
 C('body',[-3.5,hipY-1,-2],[7,3,4],boneM(sk),'pelvis');C('body',[-4,hipY+1,-2.5],[8,2,5],leather(COL.boots),'belt');C('body',[-1,hipY+1,-3],[2,2,1],metal,'belt_buckle');
 m.bone('tabard','body',[0,hipY+1,-2.4]);C('tabard',[-3.5,hipY-6,-2.8],[5,7,1],cloth(COL.tunic,{hem:COL.scarf,ragged:5}),'tunic_skirt');
 // one leg is still bone and boot, toes hanging; the other ends in the magic that replaced it
 m.bone('leg_left','root',[2.2,hipY,0]);path(m,'leg_left',[[2.2,hipY,0],[3.4,11,-2]],1.8,boneM(sk,{seep:1}),'thigh');m.bone('shin_left','leg_left',[3.4,11,-2]);
 path(m,'shin_left',[[3.4,11,-2],[2.6,5,.6]],1.6,boneM(sk),'shin');C('shin_left',[2,9.6,-3.4],[3,3,3],boneM(OLD),'knee');C('shin_left',[.8,2,-1.2],[4,4,4],leather(COL.boots),'boot',{rot:[28,0,0]});
 m.bone('leg_right','root',[-2.2,hipY,0]);bar(m,'leg_right',[-2.2,hipY,0],[-3.6,11,.6],2,boneM(sk,{seep:1}),'thigh');m.bone('shin_right','leg_right',[-3.6,11,.6]);
 path(m,'shin_right',[[-3.6,11.5,.6],[-2.4,6,2.6],[-3.8,1.6,5],[-2,1,8]],[[4,3],[3,2],[1.6,1.6]],wisp(1),'trail');
 path(m,'leg_right',[[0,hipY-1,0],[-1,9,1.8],[1.2,4,4]],[[3,2],[1.6,1.6]],wisp(1),'trail');
 m.bone('torso','body',[0,hipY+1,0],[-4,0,0]);
 for(let i=0;i<6;i++)C('torso',[-1,hipY+1+i*2,.6],[2,2,3],boneM(i%2?sk:OLD),'vertebra');
 for(let i=0;i<3;i++){const y=hipY+5+i*2.8;for(const[s,n]of S){if(s<0)continue;path(m,'torso',[[s*.8,y+1,2],[s*(5-i*.1),y,.6],[s*4,y-1,-3],[s*.8,y-1.6,-3.6]],[1.4,1.2,1],boneM(sk),'rib_'+n)}}
 const coat=cloth(COL.tunic,{hem:COL.scarf,ragged:3});C('torso',[-5,hipY+4,-3.6],[4,10,2],coat,'coat_front');C('torso',[-5.4,hipY+3,-1.6],[2,11,4],coat,'coat_side');C('torso',[-5,hipY+2,1.6],[7,12,2],coat,'coat_back');C('torso',[-4.4,hipY+6,-4.1],[2,7,1],leather(COL.vest),'vest');
 m.bone('soul','torso',[0,hipY+8.6,-.6]);C('soul',[-1.5,hipY+7.1,-2.4],[3,3,3],heart,'soul',{rot:[0,0,45]});
 scarf(m,sy,0,7,t,[[-2,sy+1,3],[-6,sy+2,5],[-11,sy-1,6],[-14,sy+2,7]]);C('torso',[-1.5,sy,-1],[3,5,3],boneM(sk),'neck_bone');
 satchel(m,-4,hipY+2,0,3,[3.4,sy-1,-2.4]);
 // the broken halves of the old bow, tied across the back
 for(const s of[-1])path(m,'torso',[[s*1,sy-5,4.4],[s*6,sy+1+s*2,5],[s*9,sy+7+s*2,4]],[1.8,1.4],wood(COL.wood,{runes:1}),'broken_bow');
 m.bone('neck','torso',[0,sy+1,0]).bone('look','neck',[0,sy+4,0]).bone('head','look',[0,sy+4,-.5],[5,0,8]).bone('jaw','head',[0,sy+5,0]);
 for(const[s,n]of S)m.bone('antler_'+n,'head',[s*2,sy+11,0]);
 head(m,t,[0,sy+4,0],sk);
 // the braid and the scarf float
 braid(m,'braid',[[-2,sy+7,3],[-5,sy+4.4,5],[-8.4,sy+4,7],[-10.6,sy+1,9],[-13.6,sy+1.6,10]],.4);
 const wrist={};
 for(const[s,n]of S){const sh_=[s*5.4,sy-1,0],el=[s*11,sy-8,-2],hd=[s*8.4,sy-4,-11];wrist[n]=hd;
  m.bone('arm_'+n,'torso',sh_);bar(m,'arm_'+n,sh_,el,1.6,boneM(sk,{seep:n=='left'}),'upper_arm');C('arm_'+n,[s*5.4-2,sy-3,-2],[4,4,4],cloth(COL.tunic,{ragged:3,hem:COL.scarf}),'sleeve');
  m.bone('forearm_'+n,'arm_'+n,el);for(const d of[-.8,.8])bar(m,'forearm_'+n,[el[0],el[1]+d,el[2]],[hd[0],hd[1]+d*.6,hd[2]],1.1,boneM(d>0?sk:OLD),'forearm');
  C('forearm_'+n,[el[0]-1.5,el[1]-1.5,el[2]-1.5],[3,3,3],boneM(OLD),'elbow');C('forearm_'+n,[hd[0]-1.5,hd[1]-1.5,hd[2]-1.5],[3,3,3],boneM(sk),'hand');
  for(let i=0;i<3;i++){const a=[hd[0]-s*.5,hd[1]+(i-1)*1.4,hd[2]-1],b=[hd[0]-s*2.4,hd[1]+(i-1)*3,hd[2]-3.4+Math.abs(i-1)];bar(m,'forearm_'+n,a,b,1,boneM(sk),'finger');}
  if(s<0)ring(m,'forearm_'+n,[hd[0]-1,hd[1]-1,hd[2]-.6]);m.bone('item_'+n,'forearm_'+n,hd);}
 // the shot between the hands: the game's bolt leaves from here (bow and string bones stay, with nothing but the bolt)
 const G=[0,sy-4,-14];m.bone('bow','torso',G).bone('string_top','bow',G).bone('string_bottom','bow',G).bone('arrow','bow',G);
 C('arrow',[-1,G[1]-1,G[2]-1],[2,2,2],heart,'bolt',{rot:[45,0,45]});
 for(const[dx,dy]of[[1,1],[-1,-1]])bar(m,'arrow',[dx,G[1]+dy,G[2]],[dx*2.6,G[1]+dy*2,G[2]+1],.6,ribbon,'spark');
 // what circles
 m.bone('orbit','body',[0,sy-5,0]);
 for(const[i,[a,rad,y]]of[[-100,17,sy+2],[-45,16,sy+9],[40,17,sy+4],[105,18,sy+8]].entries()){const x=Math.sin(a*Math.PI/180)*rad,z=Math.cos(a*Math.PI/180)*rad,n='orbit_'+i;m.bone(n,'orbit',[x,y,z]);
  C(n,[x-3.5,y-4.5,z-.5],[7,9,1],page,'page',{rot:[(i%2?1:-1)*12,a+180,(i*29)%30-15]});}
 m.wrist=wrist;return finishOne(m,t)}

// ---- Netherite: the master is the bow. His spine arches from the ground to his own hanging skull, strung with magic.
/** The plane of the great bow: u runs forward and to the bow side, so that the curve shows from the front too. */
// The string, the face and the reaching arms are on the side he faces, the bow of his spine behind them.
const BEND=-124;
export function master(){const m=make('skeleton_netherite',512,65),t=4,sk=OLD;
 // (u forward along the bow's plane, y up, v sideways)
 const P=(u,y,v=0)=>{const d=[Math.sin(BEND*Math.PI/180),-Math.cos(BEND*Math.PI/180)],p=[-d[1],d[0]];return[d[0]*u+p[0]*v,y,d[1]*u+p[1]*v]};
 const C=(b,at,s,mat,name,o={})=>m.cube(b,at.map((v,i)=>v-s[i]/2),s,mat,{name,...o}),yaw=-BEND;
 m.bone('root',null,[0,0,0]).bone('body','root',P(8,36));
 // the spine, lower limb to upper limb: the line of the bow
 const spine=[[-10,19],[2,24],[11,32],[16,42],[16,50],[14,57],[9,65],[2,72],[-6,77],[-12,78]];
 const bone_=boneM(sk),bright=boneM(BONE);
 m.bone('torso','body',P(12,42)).bone('neck','torso',P(3,70));
 spine.slice(1).forEach((p,i)=>{const a=spine[i],b=i<3?'body':i<7?'torso':'neck',th=[6.4,7.6,9,10,9,8,7,6,5][i];
  bar(m,b,P(...a),P(...p),th,i%2?bright:boneM([182,168,138]),'spine');
  for(const k of[.5]){const u=a[0]+(p[0]-a[0])*k,y=a[1]+(p[1]-a[1])*k,du=p[0]-a[0],dy=p[1]-a[1],l=Math.hypot(du,dy),out=[dy/l,-du/l];
   // the spurs along the back of the bow, longest at the middle
   const h=[3,4,5,6,7,6,5,4,3][i];bar(m,b,P(u+out[0]*th*.35,y+out[1]*th*.35),P(u+out[0]*(th*.4+h),y+out[1]*(th*.4+h)+(y-42)*-.04),[2.4,2],boneM(GRIM),'spur');
   C(b,P(u,y),[th+1.6,2,th+1.6],boneM(OLD),'vertebra',{rot:[0,yaw,0]});}});
 // magic holds the pieces: a seam of light up the inner side of the curve
 spine.slice(1).forEach((p,i)=>{const a=spine[i];bar(m,i<3?'body':i<7?'torso':'neck',P(a[0]-[6.4,7.6,9,10,9,8,7,6,5][i]*.6,a[1]),P(p[0]-[6.4,7.6,9,10,9,8,7,6,5][Math.min(8,i+1)]*.6,p[1]),1.2,ribbon,'seam');});
 // ribs grow out of the middle of the bow and close on nothing: a cage around the burning grip
 for(let i=0;i<5;i++){const y=39+i*5.4,u=[13,15,15,13,10][i],w=7+[1,3,3.6,2.4,0][i];
  for(const[s,n]of S){if(i==4&&s<0)continue;path(m,'torso',[P(u,y,s*3.6),P(u-4,y+1,s*w),P(u-9,y-2,s*(w-1)),P(u-12+i,y-4.6,s*(w*.42))],[2,1.8,1.3],boneM(i%2?OLD:GRIM),'rib_'+n);}}
 m.bone('soul','torso',P(4,47));C('soul',P(4,47),[7,7,7],heart,'soul',{rot:[45,yaw,45]});
 for(const[u,y,v]of[[13,56,0],[-6,42,-9]])bar(m,'soul',P(4,47),P(u,y,v),1.2,ribbon,'vein');
 // what is left of his tunic hangs from the ribs, and the scarf from the neck
 m.bone('tabard','torso',P(2,38));for(const[i,[u,v,l,w]]of[[-4,-6,19,5]].entries())C('tabard',P(u,37-l/2,v),[w,l,1],cloth(COL.tunic,{hem:COL.scarf,ragged:8}),'rag',{rot:[i*4-4,yaw+i*24-20,i*5-5]});
 const cloak=cloth(sh(COL.tunic,.9),{hem:COL.scarf,ragged:6});
 m.bone('cape_mid','torso',P(17,58));C('cape_mid',P(20.5,47),[2,24,11],cloak,'cape_mid',{rot:[5,yaw+65,9]});m.bone('cape_mid_low','cape_mid',P(21,36));C('cape_mid_low',P(21.5,27),[1,19,9],cloak,'cape_mid_low',{rot:[-7,yaw+48,17]});
 for(const n of['left','right']){m.bone('cape_'+n,'torso',P(17,58));m.bone('cape_'+n+'_low','cape_'+n,P(21,36));}
 C('neck',P(1,70),[8,3,8],cloth(COL.scarf,{patch:0,hem:[240,206,110]}),'scarf',{rot:[20,yaw,0]});
 m.bone('drape_right','neck',P(2,70,-5));path(m,'drape_right',[P(1,70,-5),P(2,58,-9),P(-2,47,-12),P(0,38,-13)],[[5,1],[4,1],[3,1]],cloth(COL.scarf,{patch:0,hem:[240,206,110],ragged:4}),'scarf_tail');
 // ---- the skull hangs from the upper tip and looks down at whoever it aims at
 const hd=P(-12,70);m.bone('look','neck',P(-8,78)).bone('head','look',P(-8,78),[0,-18,-13]).bone('jaw','head',[hd[0],hd[1]+1,hd[2]]);
 for(const[s,n]of S)m.bone('antler_'+n,'head',[hd[0]+s*5,hd[1]+9,hd[2]]);
 const[x,y,z]=hd,H=(f,s,mat,name,o={})=>m.cube('head',f,s,mat,{name,...o}),skm=boneM(BONE,{seep:1});
 bar(m,'head',P(-8,78),[x,y+9,z+2],5,bone_,'nape');
 H([x-6,y,z-6],[12,11,11],skullFront(skm,{size:2}),'skull');H([x-6.5,y+7,z-7],[13,2,3],boneM(BONE),'brow',{rot:[-10,0,0]});H([x-7,y+2,z-4],[2,4,6],boneM(sk),'cheek');H([x+5,y+2,z-4],[2,4,6],boneM(sk),'cheek');
 H([x-.5,y+8,z-7.3],[1,4,1],ribbon,'fissure',{rot:[0,0,14]});H([x-1,y+10.4,z-5],[2,1,9],ribbon,'fissure');
 // his hair still grows from it, and the braid still has its cord
 const hr=hair(COL.hair,.75);H([x+1,y+10,z-5],[6,2,10],hr,'hair_top');H([x+6,y+1,z-3],[1,10,8],hr,'hair_side');H([x-5,y+2,z+5],[10,9,1],hr,'hair_back');
 m.bone('braid','head',[x-4,y+9,z+3]);braid(m,'braid',[[x-3,y+9,z+3],[x-9,y+7,z+2],[x-11,y-1,z],[x-10,y-10,z-1],[x-11,y-18,z],[x-10,y-25,z-1]],.75);
 // the jaw has dropped much too far
 for(const s of[-1,1])path(m,'jaw',[[x+s*5,y+2,z],[x+s*4.4,y-5,z-3],[x+s*2,y-10,z-7]],[1.8,1.6],boneM(BONE),'jaw');C('jaw',[x,y-10,z-7.6],[6,2,2],boneM(BONE),'chin');
 for(let i=0;i<4;i++)C('jaw',[x-2.2+i*1.5,y-8.4,z-7.6],[1,2+i%2,1],boneM(BONE),'tooth');
 for(let i=0;i<3;i++)bar(m,'jaw',[x-2+i*2,y-1,z-4],[x-3+i*3,y-10,z-6],.8,ribbon,'breath');
 // ---- his legs are the lower tip: broken, crossed out, standing on the points of the bones
 const feet={left:[[-7,21],[-2,13,9],[-13,6,7],[-8,.8,10]],right:[[-7,21],[-15,17,-7],[-10,8,-8],[-17,.8,-7]]};
 for(const[s,n]of S){const p=feet[n].map(a=>P(...a));const lower='leg_'+n+'_lower',foot='leg_'+n+'_foot';
  m.bone('leg_'+n,'root',p[0]);path(m,'leg_'+n,[p[0],p[1]],4,bone_,'thigh');m.bone(lower,'leg_'+n,p[1]);path(m,lower,[p[1],p[2]],3,boneM(sk,{seep:1}),'shin');
  m.bone(foot,lower,p[2]);path(m,foot,[p[2],p[3]],2.2,boneM(sk,{seep:1}),'shin');
  C(lower,p[1],[5,5,5],boneM(BONE),'knee',{rot:[20,yaw,20]});for(const[du,dv]of[[5,-2],[3,4],[-4,1]])bar(m,foot,[p[3][0],p[3][1]+1.4,p[3][2]],P(feet[n][3][0]+du,.6,feet[n][3][2]+dv),1.4,boneM(BONE),'toe');}
 C('body',P(-7,21),[10,7,9],boneM(BONE),'pelvis',{rot:[0,yaw,24]});C('body',P(-6,24),[11,3,10],leather(COL.boots),'belt',{rot:[0,yaw,24]});
 // the satchel, grown fat with pages, spilling down to the ground
 const sa=P(-3,14,-7);C('body',sa,[11,12,9],leather(COL.satchel),'satchel',{rot:[0,yaw,8]});C('body',[sa[0],sa[1]+4.6,sa[2]],[12,5,10],leather(sh(COL.satchel,.72)),'satchel_flap',{rot:[0,yaw,8]});C('body',P(2,17,-11),[3,3,1],metal,'buckle',{rot:[0,yaw,0]});
 bar(m,'body',P(-6,22,-3),[sa[0],sa[1]+5,sa[2]],[2,1],leather(COL.satchel),'strap');
 for(let i=0;i<9;i++)C('body',P(-3+Math.sin(i*2.1)*4,20-i*2.2,-9-(i%3)),[5,6,1],page,'satchel_page',{rot:[i*11-30,yaw+i*37,i*23%60-30]});
 // ---- the string: from the top of the arch to between the feet, pure magic
 const top=P(-9,75),bot=P(-10,7),nock=P(-16,45);
 const arm=(n,parts,hand,fingers)=>{const[sh_,el,wr]=parts;m.bone('arm_'+n,'torso',sh_);path(m,'arm_'+n,[sh_,el],3.6,bone_,'upper_arm');C('arm_'+n,sh_,[6,6,6],boneM(BONE),'shoulder',{rot:[0,yaw,45]});
  m.bone('forearm_'+n,'arm_'+n,el);const side=P(0,0,1.6);for(const d of[-1,1])bar(m,'forearm_'+n,el.map((v,i)=>v+side[i]*d),wr.map((v,i)=>v+side[i]*d*.5),2,d>0?bright:boneM(sk),'forearm');C('forearm_'+n,el,[5,5,5],boneM(sk,{seep:1}),'elbow',{rot:[30,yaw,0]});
  path(m,'forearm_'+n,[[el[0],el[1]+3,el[2]],[(el[0]+wr[0])/2,(el[1]+wr[1])/2-3,(el[2]+wr[2])/2],[wr[0],wr[1]+2,wr[2]]],[1,1],ribbon,'seep');
  C('forearm_'+n,wr,[5,5,4],boneM(BONE),'hand',{rot:[0,yaw,0]});for(const f of fingers)path(m,'forearm_'+n,[wr,...f],[1.6,1],boneM(BONE),'finger');m.bone('item_'+n,'forearm_'+n,wr);};
 // bow arm: grown from the ribs, holding his own spine out before him by the burning grip
 arm('left',[P(10,55,7),P(-3,57,17),P(6,45,6)],0,[-3,0,3].map(d=>[P(12,46+d,4),P(14,45+d,-1)]));
 // draw arm: far too long, reaching back over the shoulder of the bow to the string
 arm('right',[P(10,58,-7),P(-25,62,-19),P(-17,45,-2)],0,[-3,0,3].map(d=>[P(-14,45+d,0),P(-16,45+d*.6,3)]));
 ring(m,'forearm_right',P(-15,47,0));
 m.bone('bow','torso',P(10,45));
 for(const[n,end]of[['top',top],['bottom',bot]]){m.bone('string_'+n,'bow',end);const at=(k,d)=>end.map((v,i)=>v+(nock[i]-v)*k+(i==0?d:0));
  path(m,'string_'+n,[end,at(.34,.7),at(.68,-.5),nock],.7,string,'string');path(m,'string_'+n,[at(.08,0),at(.34,-.6),at(.68,.6),at(.95,0)],.45,string,'string_strand');
  for(const[k,dy,d]of[[.22,3,1.6],[.5,-3,-1.4],[.8,2,1]]){const a=at(k,0),b=at(k+.09,d);bar(m,'string_'+n,a,[b[0],b[1]+dy*.5,b[2]],.35,string,'fray');}}
 m.bone('arrow','bow',nock);bar(m,'arrow',P(8,46),P(-40,45),1.6,wood([196,168,120],{runes:1}),'arrow_shaft');
 for(const[i,[u,w]]of[[-41,7],[-44,5],[-47,3],[-49,1]].entries())C('arrow',P(u,45),[w,w,3],heart,i?'arrow_barb':'arrow_head',{rot:[0,yaw,0]});
 for(const d of[-1,1])bar(m,'arrow',P(2,45.8+d*.5),P(8,46+d*4),[1,2],cloth(ROSE,{patch:0}),'fletching');
 // pages and shards still circle him, slowly
 m.bone('orbit','body',P(0,50));
 for(const[i,[u,y,v]]of[[16,70,-14],[-18,30,13],[22,24,10],[-6,84,12],[18,82,6]].entries()){const n='orbit_'+i;m.bone(n,'orbit',P(u,y,v));C(n,P(u,y,v),[5,7,1],page,'page',{rot:[i*13-20,i*71,i*31%50-25]});}
 return finishOne(m,t)}

function finishOne(m,t){
 // every bone of today's model exists, empty where this look has nothing there
 const need=[['drape_left','torso'],['drape_right','torso'],...['mid','left','right'].flatMap(n=>[['cape_'+n,'torso'],['cape_'+n+'_low','cape_'+n]])];
 for(const[n,p]of need)if(!m.bones.some(b=>b.name==n))m.bone(n,p,[0,20,3]);
 hooks.build?.(m,t);m.pack();
 // those who walk stand on their feet: the bow in the hand doesn't count
 if(t<3){const low=Math.min(...m.quads().filter(q=>/^shin_/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));
  for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]-low,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]-low,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]-low,c.pivot[2]]}}}
 else ground(m);if(t<4)animate(m,t);return m}
/** The animation script adds its hidden bones here, before the texture is packed. */
export const hooks={};
/** Idle and walk. Small on purpose: the draw and the casts belong to the game. */
function animate(m,t){const has=b=>m.bones.some(x=>x.name==b),only=k=>Object.fromEntries(Object.entries(k).filter(([b])=>has(b)));
 const len=[4,5,4.5,4,7][t],w=(f,n=8)=>({r:wave(len,f,n)});
 const idle={torso:w(s=>[s*[1.2,1.8,2,1,.8][t],0,0]),head:w((s,c)=>[s*2,0,[2,4,6,5,4][t]*c*c-2]),drape_right:w(s=>[s*4,0,s*2]),tabard:w(s=>[s*2,0,0]),braid:w((s,c)=>[c*3,0,s*3]),soul:{s:wave(len,s=>1+s*.14)},
  cape_mid:w(s=>[s*3,0,0]),cape_left:w((s,c)=>[c*3,0,0]),cape_right:w(s=>[-s*3,0,0]),jaw:w(s=>[t==4?s*6:0,0,0])};
 if(t>=3){idle.root={p:wave(len,s=>[0,t==3?2+s*1.4:0,0])};idle.orbit={r:[[0,[0,0,0]],[len/2,[0,180,0]],[len,[0,360,0]]]};
  for(let i=0;i<5;i++)idle['orbit_'+i]={p:wave(len,(s,c)=>[0,(i%2?s:c)*2,0])};}
 if(t==3){idle.arrow={s:wave(len,s=>1+s*.2)};idle.forearm_left=w(s=>[s*4,0,0]);idle.forearm_right=w(s=>[s*4,0,0]);}
 const wl=[1.1,1.5,1.7,2,3.2][t],v=f=>({r:wave(wl,f)}),a=[30,20,18,8,7][t];
 const walk={leg_left:v(s=>[s*a,0,0]),leg_right:v(s=>[(t==3?s:-s)*a*(t==2?.6:1),0,0]),shin_left:v((s,c)=>[-Math.max(0,c)*a*.9,0,0]),shin_right:v((s,c)=>[-Math.max(0,-c)*a*(t==2?.4:.9),0,0]),
  torso:v((s,c)=>[c*c*2,s*[5,3,3,2,3][t],t==2?s*4:0]),arm_right:v(s=>[s*a*.6,0,0]),tabard:v(s=>[6+s*4,0,0]),drape_right:v(s=>[12+s*6,0,0]),braid:v(s=>[8+s*5,0,0]),
  cape_mid:v(s=>[10+s*4,0,0]),cape_left:v(s=>[10-s*4,0,0]),cape_right:v(s=>[10+s*3,0,0]),jaw:v(s=>[t==4?s*5:0,0,0])};
 if(t<3)walk.arm_left=v(s=>[-s*a*.3,0,0]);
 if(t==3){walk.root={p:wave(wl,s=>[0,2+s*.8,0])};walk.orbit=idle.orbit&&{r:[[0,[0,0,0]],[wl/2,[0,180,0]],[wl,[0,360,0]]]};}
 m.anims={idle:{length:len,loop:'loop',keys:only(idle)},walk:{length:wl,loop:'loop',keys:only(walk)}};
 if(t<3||t==4){const feet=new Set(m.bones.filter(b=>/^shin_/.test(b.name)).map(b=>b.name)),N=24,low=()=>Math.min(...m.quads().filter(q=>feet.has(q.b)).flatMap(q=>q.p.map(p=>p[1])));
  const lift=[...Array(N+1)].map((_,i)=>{const s=+(wl*i/N).toFixed(4);m.pose=m.sample('walk',s);return[s,[0,-low(),0]]});m.pose=null;m.anims.walk.keys.root={p:lift};}}
export const skeleton=t=>t<3?walker(t):t==3?caster():master();
// Leather to Diamond are written by skeleton_tiers.mjs, the Netherite master by skeleton_bosses.mjs.
