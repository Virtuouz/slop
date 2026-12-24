// The Mother of Plagues (witch, Nether Star): a calm woman's upper body growing out of one swollen animal body
// that several beasts push out of. Its parts are shared with the other looks, see witch_family.mjs.
import{Model,stone,sh,mix}from'./kit.mjs';import{FACES}from'./lib.mjs';import{rim,cloth,strut,flame,jar,ground}from'./witch_lib.mjs';
const flat=(c,noise=.05,glow=0)=>(f,w,h,r)=>(x,y)=>[...sh(c,1-noise/2+r()*noise),glow];
/** Where a pixel of a cube lies, before the cube is turned. */
const at3=(f,w,h,cube)=>{const F=FACES[f].c;return(x,y)=>{const u=(x+.5)/w,v=(y+.5)/h;return cube.from.map((o,i)=>o+cube.size[i]*(F[0][i]*(1-u)*(1-v)+F[1][i]*u*(1-v)+F[2][i]*u*v+F[3][i]*(1-u)*v))}};
/** A tapering bar through several points. Only thick joints get a knot: few, larger boxes. */
const limb=(m,bone,pts,th,end,mat,name)=>{for(let i=1;i<pts.length;i++){const w=th+(end-th)*(i-1)/Math.max(1,pts.length-2);strut(m,bone,pts[i-1],pts[i],w,mat,name);
  if(i>1&&w>=8){const d=Math.round(w)+1;m.cube(bone,pts[i-1].map(v=>v-d/2),[d,d,d],mat,{name:name+'_knot',rot:[25,35,20]})}}};
let LAMP=null;
const setLamp=p=>{LAMP=p};
/** The lantern's light, painted on: a green cast and a little glow that falls off with distance. */
const lamp=(c,p)=>{if(!LAMP)return c;const k=Math.max(0,1-Math.hypot(p[0]-LAMP[0],p[1]-LAMP[1],p[2]-LAMP[2])/27);return[...mix(c.slice(0,3),[150,205,110],k*.22),Math.min(.7,c[3]+k*.75)]};
const lit=mat=>(f,w,h,r,cube)=>{const q=mat(f,w,h,r,cube),P=at3(f,w,h,cube);return(x,y)=>lamp(q(x,y),P(x,y))};
// ---- her: smooth, paler than the living, with a trace of glow so that her face stays at night
const SKIN=[212,199,192];
const skin=flat(SKIN,.02,.3);
const face=(f,w,h,r)=>(x,y)=>{let c=sh(SKIN,.995+r()*.01);if(f=='up'||(f=='east'||f=='west')&&y<=2)return[...sh([44,31,33],.9+r()*.2),.05];if(f=='north'){if(y==0)return[...sh([44,31,33],.9+r()*.2),.05];const e=Math.min(x,w-1-x);if(e==0&&(y<=1||y>=6))return[...sh([44,31,33],.9+r()*.2),.05]; // hair rounds the face off
  if(y==2&&(e==2||e==3))c=mix(SKIN,[112,88,86],.13);                     // fine, light brows
  if(y==5&&(e==2||e==3)||y==6&&e==1)c=[108,78,86];                        // closed lids: the lower edge alone, lower at the outer corner
  if(y==6&&(e==2||e==3))c=sh(SKIN,.95);                                   // and a faint shadow below
  if(x==5&&(y==5||y==6))c=sh(SKIN,.94);if((x==4||x==5)&&y==7)c=sh(SKIN,.9);} // the nose
 return[...c,.3]};
/** Below the cheeks: the mouth, its corners a little raised. */
const mouth=(f,w,h,r)=>(x,y)=>{let c=sh(SKIN,.995+r()*.01);if(f=='north'){const e=Math.min(x,w-1-x);if(y==0&&e==2)c=mix(SKIN,[160,108,112],.45);if(y==1&&e==3)c=[168,112,118];}return[...c,.3]};
const hair=(f,w,h,r)=>{const col=[...Array(w)].map(()=>.7+r()*.55);return(x,y)=>{const c=sh([44,31,33],col[x]*(y==0?1.25:1));return y==0&&f!='up'&&f!='down'?[...mix(c,[120,138,180],.3),.2]:[...c,.02]}};
const gownC=[166,160,144],hideC=[104,82,76];
const gown=rim(cloth(gownC,{rag:0}),.18,.09);
/** Moth wing: pale, with soft bands and one dim eye spot. */
const wing=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-h*.62);let c=mix([188,178,152],[128,114,96],Math.max(0,Math.sin(y*1.1+Math.abs(x-w/2)*.5))*.7);
 if(d<w*.2)c=[76,62,54];else if(d<w*.32)c=[214,202,166];if(x==0||x==w-1||y==h-1)c=sh(c,.7);return[...sh(c,.95+r()*.1),.05]};
const leaf=(f,w,h,r)=>(x,y)=>{let c=[104,114,78];if(x==Math.floor(w/2))c=sh(c,1.35);else if((y+Math.abs(x-Math.floor(w/2)))%3==0)c=sh(c,.82);return[...sh(c,.9+r()*.2),.03]};
// ---- the beast: ONE skin. What kind it is depends only on where on the body a pixel lies, so that
// bristle, wart, bare flesh and feather run into one another, and her gown runs into all of them
const h3=(x,y,z)=>{const v=Math.sin(x*12.9898+y*78.233+z*37.719)*43758.5453;return v-Math.floor(v)};
const ZONES=[ // centre, reach, two colours, kind
 [[-22,20,-4],30,[94,88,76],[66,63,55],'wart'],[[20,30,22],30,[86,80,78],[56,52,52],'bristle'],[[-16,26,30],26,[88,70,60],[58,46,42],'bristle'],
 [[0,6,6],30,[150,118,112],[112,86,84],'bare'],[[-4,44,30],18,[50,48,54],[32,30,38],'feather'],[[14,18,-6],24,[120,110,96],[88,80,68],'bare']];
const SORES=[[-20,32,4,7],[6,37,20,6],[-13,16,-15,6],[21,22,0,7],[-8,34,-9,4]];
function flesh(x,y,z){const n=h3(Math.floor(x),Math.floor(y),Math.floor(z)),big=h3(x>>2,y>>2,z>>2);let sum=0,c=[0,0,0],best,most=0;
 for(const Z of ZONES){const k=Math.pow(Math.max(0,1-Math.hypot(x-Z[0][0],y-Z[0][1],z-Z[0][2])/(Z[1]*1.7)),3)+1e-4,col=mix(Z[2],Z[3],n*.2+big*.45);c=c.map((v,i)=>v+col[i]*k);sum+=k;if(k>most)most=k,best=Z[4]}
 c=c.map(v=>v/sum);
 if(best=='wart'&&n>.95)c=sh(c,1.3);if(best=='bristle'&&h3(Math.floor(x),y>>2,Math.floor(z))>.75)c=sh(c,.74);
 if(best=='feather'&&(Math.floor(y+Math.abs(x%4-2))%3==0))c=sh(c,1.3);if(best=='bare'&&big>.82)c=sh(c,.84);
 if(Math.abs(Math.sin(x*.33+z*.21+Math.sin(y*.3)*2))<.07)c=mix(c,[96,66,72],.55);                 // veins
 for(const[a,b,d,s]of SORES){const e=Math.hypot(x-a,y-b,z-d);if(e<s*.45)c=[92,48,54];else if(e<s)c=mix([178,156,116],c,(e/s-.45)*1.2);else if(e<s*1.35)c=mix(c,[140,90,88],.5)}
 return c}
/** Big shapes whose upper edges carry a faint cold sheen. */
const SHEEN=new Set(['barrel','haunch','hump','skull','silk_top']);
/** Paints a cube by where each pixel is. */
const beastSkin=(f,w,h,r,cube)=>{const P=at3(f,w,h,cube);return(x,y)=>{const p=P(x,y);
  let c=flesh(...p);
  // gown above, hide below: the line wanders, folds of cloth go on as creases, and veins climb the hem
  const g=(p[1]-37-(h3(p[0]>>1,0,p[2]>>1)-.5)*7)/11-Math.max(0,Math.hypot(p[0]-4,p[2]+14)-10)/6;
  if(g>0){let cl=sh(gownC,((Math.floor(p[0]+100)%3==1)?1.1:Math.floor(p[0]+100)%3==2?.84:1)*(.93+r()*.12));
   if(Math.abs(Math.sin(p[0]*.8+Math.sin(p[1]*.35)*1.6))<.12&&g<1.3)cl=mix(cl,[112,72,80],Math.max(0,1-g*.7));c=mix(c,cl,Math.min(1,g))}
  else if(g>-.6&&Math.floor(p[0]+100)%3==2)c=sh(c,.8);
  if(y==0&&f!='up'&&f!='down'&&SHEEN.has(cube.name))return lamp([...mix(c,[136,156,200],.2),.2],p);
  return lamp([...sh(c,f=='down'?.6:1),g>.4?.07:.025],p)}};
const hide=beastSkin,limbSkin=beastSkin;
/** Skin lying in folds: wavy creases with a lighter lip above each. */
const folds=(f,w,h,r,cube)=>{const q=hide(f,w,h,r,cube);return(x,y)=>{const c=q(x,y),k=(y+Math.round(Math.sin(x*.7+w)*1.2)+40)%4;return[...sh(c.slice(0,3),k==0?.55:k==1?1.18:1),c[3]]}};
/** Half rotten: large dull patches where the skin has gone, darker at their edges. */
const rotten=(f,w,h,r,cube)=>{const q=hide(f,w,h,r,cube),P=at3(f,w,h,cube);return(x,y)=>{const c=q(x,y),p=P(x,y);c.splice(0,3,...mix(c.slice(0,3),[128,100,92],.45));
  const n=Math.sin(p[0]*.37+1)+Math.sin(p[1]*.45+p[2]*.2)+Math.sin(p[2]*.31+2);
  if(n>1.3)return[...mix(c.slice(0,3),[92,56,52],.85),c[3]];if(n>.95)return[...mix(c.slice(0,3),[140,128,96],.6),c[3]];return c}};
/** The goat's half is ash grey, so that it reads against the boar. */
const goat=(f,w,h,r,cube)=>{const q=hide(f,w,h,r,cube);return(x,y)=>{const c=q(x,y);return[...mix(c.slice(0,3),[170,164,148],.68),c[3]]}};
const pale=flat([196,186,170],.12,.22),cloud=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2);return[...sh(d<1.2?[150,160,160]:[196,200,190],.92+r()*.12),.2]};
const horn=rim(stone([150,138,112],[110,98,80]),.15,.05),hoof=stone([50,44,40],[30,26,24]),tooth=flat([170,156,124],.2,.08),maw=flat([30,12,16],.2),
 gum=flat([124,70,74],.2,.04),lid=flat([80,62,60],.1),feather=rim(cloth([48,44,52],{rag:1}),.35,.16),iron=stone([62,58,60],[100,72,48]),cord=stone([50,32,22],[84,56,34]);

/** A rounded lump: three boxes through each other, each tilted a little another way. */
function lump(m,bone,[x,y,z],[w,h,d],mat=hide,name='trunk',ry=0){const c=(s,rx,n,rz)=>{const q=s.map(v=>Math.max(1,Math.round(v)));m.cube(bone,[x-q[0]/2,y-q[1]/2,z-q[2]/2],q,mat,{name,rot:[rx,ry+n,rz]})};
 c([w,h*.64,d*.72],5,0,-6);c([w*.75,h,d*.62],-6,11,6);c([w*.68,h*.82,d],4,-10,-3)}
/** A leg through hip, joints and foot, with a foot of one kind. */
function leg(m,n,pts,th,foot,parent='body'){const b='leg_'+n;m.bone(b,parent,pts[0]);limb(m,b,pts,th,Math.max(3,th*.45),limbSkin,'leg');
 const[x,y,z]=pts.at(-1),c=(f,s,mt,o={})=>m.cube(b,[x+f[0],f[1],z+f[2]],s,mt,{name:'foot',...o});
 if(foot=='hoof'){for(const s of[-3.4,.4])c([s,0,-4],[3,5,6],hoof,{rot:[0,s<0?11:-11,0]});}
 else if(foot=='web'){for(const a of[-45,0,42]){const q=a*Math.PI/180;limb(m,b,[[x,2,z],[x+Math.sin(q)*13,1,z-Math.cos(q)*13]],3,2,limbSkin,'toe');c([Math.sin(q)*12-1.5,0,-Math.cos(q)*12-1.5],[3,2,3],limbSkin);}}
 else if(foot=='paw'){c([-5,0,-7],[10,5,9],limbSkin);for(const s of[-5,-1.5,2]){c([s,0,-10],[3,3,4],limbSkin);c([s+1,0,-11],[1,1,2],tooth);}}
 else if(foot=='talon'){for(const a of[-35,0,35,180]){const q=a*Math.PI/180;limb(m,b,[[x,3,z],[x+Math.sin(q)*9,1,z-Math.cos(q)*9]],2,1,horn,'toe');}}
 else c([-2,0,-2],[4,2,7],limbSkin,{rot:[0,25,0]});}
/** The three heads that came through whole. Each faces -Z before it is turned. */
function beast(m,kind,at,rot){const b='head_'+kind,[x,y,z]=at;m.bone(b,'body',at,rot);
 const c=(f,s,mt,name,o={})=>m.cube(b,[x+f[0],y+f[1],z+f[2]],s,mt,{name,...o,...(o.pivot?{pivot:[x+o.pivot[0],y+o.pivot[1],z+o.pivot[2]]}:{})});
 const P=(px,py,pz)=>[x+px,y+py,z+pz];
 if(kind=='hound'){ // its mouth is always open
  lump(m,b,P(0,1,1),[15,14,15],limbSkin,'skull');c([-4,0,-17],[8,6,13],limbSkin,'muzzle');c([-2,5,-18.5],[4,3,3],hoof,'nose');
  const o={rot:[-46,0,0],pivot:[0,-1,-4]};c([-3.5,-4,-18],[7,3,15],limbSkin,'jaw',o);c([-2.5,-1.4,-17],[5,1,13],gum,'tongue',o);c([-3.4,-2,-6],[7,4,3],maw,'throat');c([-3,-.6,-16],[6,1,12],maw,'palate');
  for(const s of[-3.6,2.6]){c([s,-2,-16.4],[1,3,1],tooth,'fang');c([s,-1.4,-16.6],[1,3,1],tooth,'fang',o);c([s,-1,-11],[1,1,1],tooth,'tooth');}
  for(const s of[-9,6])c([s,-7,-1],[3,13,7],limbSkin,'ear',{rot:[0,0,s<0?-16:10]});for(const s of[-7.8,6.8])c([s,3,-5],[1,2,3],maw,'blind_eye');}
 if(kind=='boar'){ // two heads and one eye between them; the boar's long muzzle below, the unfinished goat above
  lump(m,b,P(0,0,0),[19,17,16],rotten,'skull');
  c([-5.5,-7,-16],[11,8,10],rotten,'muzzle');c([-4,-8,-24],[8,6,9],rotten,'muzzle');c([-3,-9,-29],[6,5,6],rotten,'muzzle_tip');
  for(const s of[-2.4,1])c([s,-7,-29.4],[2,2,1],maw,'nostril');
  c([-4.2,-10,-24],[8,2,18],maw,'gap');c([-4,-13,-22],[8,3,17],rotten,'jaw',{rot:[-7,0,0],pivot:[0,-10,-5]});
  for(const k of[-22,-16])for(const s of[-4.4,3.4])c([s,-10,k],[1,2,1],tooth,'tooth');
  // tusks that don't match
  limb(m,b,[P(-4,-10,-20),P(-10,-8,-27),P(-12,1,-27),P(-9,6,-23)],3,1,horn,'tusk');limb(m,b,[P(4,-10,-18),P(8,-9,-21),P(9,-6,-22)],3,2,horn,'tusk_broken');
  // the eye both of them look out of
  c([-5.5,0,-11.5],[11,9,4],maw,'socket');c([-4,1,-13],[8,7,2],cloud,'eye');c([-5,7.5,-13.6],[10,2,3],rotten,'lid',{rot:[0,0,-8]});c([-5,-1,-13],[10,2,3],rotten,'lid_low',{rot:[0,0,6]});
  c([-9.8,0,-6],[1,1,6],lid,'shut_line',{rot:[0,0,12]});c([-13,3,0],[4,11,2],rotten,'ear',{rot:[25,0,48]});
  m.bone('head_goat','head_boar',P(2,6,-6));const G=(f,s,mt,name,o={})=>m.cube('head_goat',[x+f[0],y+f[1],z+f[2]],s,mt,{name,...o});
  lump(m,'head_goat',P(5,12,-6),[11,11,11],goat,'goat_brow');limb(m,'head_goat',[P(5,12,-9),P(9,14,-18),P(13,10,-26)],8,5,goat,'goat_face');
  G([11,7,-28],[5,4,4],goat,'goat_nose',{rot:[15,-22,0]});G([12,8,-28.6],[1,1,1],maw,'nostril');G([14,8,-28],[1,1,1],maw,'nostril');
  G([9,4,-23],[4,2,8],goat,'goat_jaw',{rot:[-16,-25,0]});G([10.5,-1,-23],[1,6,2],horn,'beard');
  G([9,13,-13],[4,1,1],maw,'shut_line',{rot:[0,-30,-14]});G([12,9,-7],[9,3,2],goat,'ear',{rot:[0,-20,-34]});
  limb(m,'head_goat',[P(7,16,-6),P(12,25,-2),P(19,25,4),P(21,17,4),P(18,13,-2)],5,2,horn,'horn');limb(m,'head_goat',[P(2,16,-5),P(-1,23,-1),P(-1,26,3)],4,2,horn,'horn');}
 if(kind=='toad'){ // lopsided, the mouth a little open with something pale in it
  lump(m,b,P(0,3,1),[26,13,18],folds,'skull');
  c([-12,-4,-12],[24,6,8],maw,'mouth');c([-12.5,2,-14],[25,3,9],folds,'lip',{rot:[0,0,3]});
  c([-11.5,-8,-14],[23,3,11],folds,'jaw',{rot:[-13,0,-4],pivot:[0,-5,-2]});c([-9,-8.5,-13],[18,1,9],gum,'gum',{rot:[-13,0,-4],pivot:[0,-5,-2]});
  // something pale: the round of a head, and fingers hooked over the lip from inside
  c([-4,-4,-13],[8,5,4],pale,'pale_thing',{rot:[0,0,14]});c([-2,-2,-13.6],[2,1,1],maw,'pale_hollow');c([1.6,-1.6,-13.6],[2,1,1],maw,'pale_hollow');
  for(const[q,k]of[[3.6,0],[5.8,1],[8,0]]){c([q,-5,-15],[1,2,4],pale,'pale_finger');c([q,-9-k,-15.6],[1,4+k,1],pale,'pale_finger',{rot:[8,0,0]});}
  for(const s of[-10,9])c([s,0,-13.6],[1,3,1],tooth,'tooth');
  for(const[yy,w]of[[-10,22],[-13,18],[-15.5,13]])c([-w/2,yy,-9],[w,3,11],folds,'throat_fold',{rot:[7,0,yy%2?4:-4]});
  // eyes at different heights
  lump(m,b,P(-9,10,-5),[9,9,9],folds,'eye_bulge');c([-12,9,-10.6],[5,3,1],flat([168,166,132],.1,.14),'eye');c([-11,10,-11],[3,1,1],maw,'slit');
  lump(m,b,P(12,1,-7),[7,7,7],folds,'eye_bulge');c([10,0,-11.4],[3,2,1],cloud,'eye');c([10,2,-11.8],[4,1,2],folds,'lid',{rot:[0,0,-14]});}}

/** Her: everything above the waist. at is the middle of the waist. */
function woman(m,[X,Y,Z]){
 m.bone('torso','body',[X,Y,Z]);const T=(f,s,mt,name,o={})=>m.cube('torso',[X+f[0],Y+f[1],Z+f[2]],s,mt,{name,...o});
 T([-4,-1,-3],[8,8,6],gown,'waist');T([-5,6,-3.5],[10,8,8],gown,'ribs');
 T([-5,-7,-3.5],[10,7,7],hide,'hips');T([-6.5,-12,-4.5],[13,7,9],hide,'hips_low');T([-9,-17,-6],[18,8,12],hide,'root');
 // folds that leave her waist and end as creases in the hide
 for(const[x,z,a,b]of[[-3,-3.5,-9,-10],[2,-3.5,6,-11],[-4.5,1,-13,3],[4.5,1,13,4]])limb(m,'torso',[[X+x,Y+1,Z+z],[X+(x+a)*.6,Y-8,Z+(z+b)*.6],[X+a,Y-17,Z+b]],2,4,hide,'fold');T([-6,13,-3.5],[12,7,8],gown,'chest');T([-5,19,-3],[10,2,7],gown,'shoulder_top');
 T([-3,20,-2.5],[6,3,6],gown,'collar');
 // a bodice of leaves that rises to the throat, and moth wings laid over it, the same on both sides
 for(const s of[-1,1]){for(const[x,y,w,h,a]of[[1.6,-3,4,8,8],[3.6,1,4,9,18],[.4,3,4,9,4],[2.6,7,4,8,26]])T([s*x-w/2,y,-4.2],[w,h,1],leaf,'leaf',{rot:[0,0,-s*a]});
  T([s*2-1.5,19,-4],[3,4,1],leaf,'collar_leaf',{rot:[0,0,-s*30]});
  // moth wings folded down her back like a cloak, the ends spreading on the hide
  for(const[x,y,w,h,a,z,t]of[[3.6,7,7,26,4,4.4,9],[6,9,5,22,11,5.2,14],[2.4,-10,6,16,9,9.5,32],[6.4,-9,5,15,18,10,34]])
   T([s*x-w/2,y-h/2,z],[w,h,1],wing,'wing_back',{rot:[-t,s*-20,-s*a]});}
 // neck and head, bowed a little. 'look' stays unturned for the game
 m.bone('neck','torso',[X,Y+21,Z]);const N=(f,s,mt,o={})=>m.cube('neck',[X+f[0],Y+f[1],Z+f[2]],s,mt,{name:'neck',...o});
 N([-2.5,20,-1.5],[5,3,5],skin);N([-2,22,-1.6],[4,8,4],skin,{rot:[-8,0,0]});
 m.bone('look','neck',[X,Y+28,Z]).bone('head','look',[X,Y+28,Z],[-9,0,0]);
 const H=(f,s,mt,name,o={})=>m.cube('head',[X+f[0],Y+27+f[1],Z+f[2]],s,mt,{name,...o});
 // face, a jaw that narrows softly, and a round skull behind them
 H([-5,5,-6],[10,8,7],face,'face');H([-4,3,-5.9],[8,2,7],mouth,'cheek');H([-3,2,-5.7],[6,1,6],skin,'jaw');H([-1.5,1.2,-5.4],[3,1,5],skin,'chin');
 H([-5,4,0],[10,9,4],hair,'skull');H([-4,3,3],[8,9,3],hair,'skull_back');
 // parted in the middle: two falls of hair that slope away from the parting
 for(const s of[-1,1]){H([s>0?.3:-6.3,11.4,-6.5],[6,2,11],hair,'hair_top',{rot:[0,0,-s*17],pivot:[X,Y+27+13,Z]});H([s>0?4.4:-6.4,6,-6.4],[2,6,7],hair,'hair_side',{rot:[0,0,-s*6]});H([s>0?4.6:-5.8,3,-2],[1,9,5],hair,'temple');}
 H([-4,10,1],[8,3,4],hair,'hair_round');
 // strands that taper: two over her shoulders, the others down her back
 const lock=(pts,w,end)=>limb(m,'head',pts.map(([x,y,z])=>[X+x,Y+27+y,Z+z]),w,end,hair,'hair_strand');
 H([-6,1,1.5],[12,11,4],hair,'hair_nape');H([-5.5,-9,3],[11,11,3],hair,'hair_back',{rot:[6,0,0]});
 lock([[-5.5,11,-1],[-6.5,0,-1],[-5.5,-8,-5],[-4,-16,-5.5]],4,1);lock([[5.5,11,-1],[6.5,-1,0],[6,-10,-4.5],[5,-19,-4.5]],4,1);
 lock([[-4,4,3],[-5,-8,5],[-7,-17,6],[-6,-27,7]],6,2);lock([[3,4,4],[3,-8,6],[4,-18,7],[2,-27,8]],6,2);
 // two strands have grown into the hide behind her
 lock([[3,8,4],[9,-6,9],[11,-20,17],[16,-31,24]],2,2);lock([[-3,9,4],[-11,-5,10],[-12,-22,16],[-19,-30,20]],2,2);
 // arms: long, slender, the gestures of a saint. The right hand holds out the lantern, the left is open
 const arm=(s,elbow,wrist)=>{const n=s>0?'right':'left',sh0=[X+s*6,Y+18,Z],E=[X+elbow[0],Y+elbow[1],Z+elbow[2]],W=[X+wrist[0],Y+wrist[1],Z+wrist[2]];
  m.bone('arm_'+n,'torso',sh0);limb(m,'arm_'+n,[sh0,E],4,4,gown,'sleeve');m.bone('forearm_'+n,'arm_'+n,E);limb(m,'forearm_'+n,[E,W],3,3,lit(gown),'forearm');
  m.cube('forearm_'+n,[W[0]-2,W[1]-2,W[2]-2],[4,3,4],leaf,{name:'cuff'});m.bone('hand_'+n,'forearm_'+n,W);return W};
 const R=arm(1,[9,4,-2],[8,3,-11]),L=arm(-1,[-9,5,-4],[-10,12,-13]);
 // left: the lantern is hung from two of her fingers
 m.cube('hand_left',[L[0]-1.5,L[1],L[2]-2],[3,4,2],lit(skin),{name:'palm'});
 for(const[i,l]of[[0,3],[1,4],[2,3]])m.cube('hand_left',[L[0]-1.5+i,L[1]+3.5,L[2]-2.4],[1,l,1],lit(skin),{name:'finger',rot:[-30,0,(i-1)*8]});
 // right: open, with a brew lying in it
 m.cube('hand_right',[R[0]-1.5,R[1]-4,R[2]-2],[3,4,2],skin,{name:'palm',rot:[24,0,0]});
 for(const[i,l]of[[0,4],[2,4]])m.cube('hand_right',[R[0]-1.5+i,R[1]-3.6-l,R[2]-2.6],[1,l,1],skin,{name:'finger',rot:[30,0,(i-1)*-7]});
 m.bone('vial','hand_right',[R[0],R[1]-4,R[2]-3]).cube('vial',[R[0]-1.5,R[1]-6,R[2]-5],[3,3,3],jar(.45),{name:'vial'});
 const p=[L[0],L[1]+2,L[2]-4];m.bone('staff','hand_left',p).bone('lantern','staff',p);
 const Lc=(f,s,mt,name,o={})=>m.cube('lantern',[p[0]+f[0],p[1]+f[1],p[2]+f[2]],s,mt,{name,...o});
 Lc([-.5,-14,-.5],[1,14,1],cord,'chain',{inflate:-.25});Lc([-3,-16,-3],[6,2,6],iron,'cap');Lc([-2,-23,-2],[4,7,4],flame(.95),'flame');Lc([-3,-25,-3],[6,2,6],iron,'base');
 for(const[x,z]of[[-2.8,-2.8],[1.8,1.8]])Lc([x,-23,z],[1,7,1],iron,'post');}

function chimera(){
 const m=new Model('witch_nether_star',512,512,41);m.bone('root',null,[0,0,0]).bone('body','root',[0,24,0]);
 setLamp([-13,39,-32]);
 const L=(c,s,name,ry,mat)=>lump(m,'body',c,s,mat||hide,name,ry),at=[4,45,-15];
 // one trunk, from under her back to the tail: swollen, humped, sagging in the middle
 L([4,29,-11],[25,22,22],'chest',8);L([1,32,1],[32,24,24],'fore',-6);L([-3,31,14],[36,26,23],'barrel',5);L([0,29,27],[29,22,21],'haunch',-12);L([3,23,36],[20,17,16],'rump',10);
 L([8,36,19],[18,16,17],'hump',24);L([-9,37,9],[17,15,16],'hump',-18);L([13,29,-7],[13,13,12],'shoulder',-35);
 L([-4,15,8],[26,13,20],'belly',7);L([-9,6,17],[21,11,18],'belly_drag',-14);L([5,14,0],[15,10,14],'belly',16);
 // folds of skin that run over the joins
 for(const pts of[[[-17,22,-4],[-16,38,-1],[-3,45,1],[13,41,-2],[18,26,1]],[[-16,26,25],[-10,39,28],[4,41,27],[15,26,27]]])limb(m,'body',pts,4,3,folds,'fold');
 // the two that share an eye, the toad, and the hound on its long neck
 limb(m,'body',[[-10,24,-8],[-17,19,-14]],17,15,folds,'neck');beast(m,'toad',[-20,19,-20],[0,26,-7]);
 limb(m,'body',[[10,35,18],[21,49,22],[30,54,13],[34,62,2],[34,62,-5]],11,6,hide,'neck');beast(m,'hound',[34,63,-9],[20,-22,18]);
 limb(m,'body',[[12,22,10],[25,19,0]],16,13,rotten,'neck');beast(m,'boar',[27,18,-6],[-4,-30,-6]);
 // the crow is no more than a wing, held up and broken in two places, with sky between its quills
 m.bone('wing_crow','body',[-8,40,27]);limb(m,'wing_crow',[[-8,38,27],[-16,64,30],[-19,69,32]],6,4,hide,'wing_bone');
 limb(m,'wing_crow',[[-18,66,32],[-23,61,43],[-24,62,46]],4,2,hide,'wing_bone');limb(m,'wing_crow',[[-23,61,45],[-26,45,49],[-25,37,53]],3,1,hide,'wing_bone');
 m.cube('wing_crow',[-20,67,30],[2,6,2],tooth,{name:'broken_bone',rot:[0,0,35]});
 for(const[x,y,z,l,a]of[[-12,53,29,16,-6],[-17,64,32,25,4],[-21,64,38,20,14],[-23,60,44,19,24],[-26,45,49,13,34]])m.cube('wing_crow',[x-1,y-l,z-1.5],[2,l,3],feather,{name:'quill',rot:[-a,0,-10]});
 // legs that don't match, one stretched out behind, and one that only comes along. The front two are today's
 // leg bones, so that they stand under root
 leg(m,'right',[[8,23,-7],[11,27,-22],[7,12,-25],[9,4,-28]],9,'hoof','root');leg(m,'left',[[-6,20,-7],[-6,25,-27],[-5,3,-31]],10,'web','root');
 leg(m,'mid_left',[[-13,24,22],[-29,33,20],[-30,3,11]],10,'paw');leg(m,'back_right',[[11,25,30],[20,40,40],[19,14,48],[22,4,59]],9,'hoof');
 leg(m,'drag',[[-8,15,32],[-18,5,37],[-20,3,46],[-15,2,54]],9,'drag');
 limb(m,'body',[[4,22,40],[10,11,46],[20,4,47],[28,3,38]],9,2,hide,'tail');
 woman(m,at);return m;}

export{chimera,limb,beast,lump,leg,flesh,hide,limbSkin,folds,rotten,goat,lit,setLamp,horn,hoof,tooth,maw,gum,lid,feather,iron,cord,pale,cloud,flat,h3,at3,lamp,face,skin,hair,SKIN};
