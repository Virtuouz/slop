// Netherite and Nether Star: the end of the shaman's road. The spirits she called are coming through her.
// Netherite: she no longer walks; beasts' limbs out of her own back carry her, and her feet hang.
// Nether Star: the Mother of Plagues (the shape is witch_chimera.mjs), dressed as the shaman she was.
import{sh,mix,wave}from'./kit.mjs';
import{FACES}from'./lib.mjs';
import{limb,strut,ground,shrink}from'./witch_lib.mjs';
import{soften,carve}from'./witch_detail.mjs';
import{chimera,flesh,hide,face as herFace,hair,h3,at3,lamp,setLamp}from'./witch_chimera.mjs';
import{shred,sack,bonep,horn,h2,out,eye,beadsBand,darkBeads,BEAD,bone,oldbone,IVORY,cord,wood,feather,feather2,nail,C,at,rig,robe,tatters,skull,animal,smooth,string,boneEnd,tuft,fist,lantern,vial}from'./witch_shaman.mjs';

const n1=shred([28,25,31],{thread:[72,62,66],band:[76,26,24]}),n2=shred([40,34,37],{thread:[82,70,64]}),n3=shred([19,19,26],{thread:[50,50,64]}),red=shred([68,22,23],{thread:[104,48,40]});
/** Raw beast: long sinews that wander, patches of matted fur, here and there bone that shows through. */
const raw=(f,w,h,r)=>{const fur=r()<.45,sin=new Map();for(let k=0;k<Math.ceil(w/1.6);k++){let x=Math.floor(r()*w),y=Math.floor(r()*h*.6),v=r()<.5?1.42:.56;for(let n=3+r()*h;n>0&&y<h;n--,y++){sin.set(y*w+x,v);if(r()<.28)x=Math.max(0,Math.min(w-1,x+(r()<.5?-1:1)))}}
 const bx=r()*w,by=r()*h,br=h>7&&r()<.4?1.2+r()*1.6:0;return(x,y)=>{let c=fur?[70,56,50]:[98,52,50],k=(sin.get(y*w+x)||1)*(.86+h2(x+w*3,y+h)*.28);
  if(br&&Math.hypot(x-bx,(y-by)*.6)<br)c=[170,154,124],k=.8+h2(y,x)*.35;if(x==0)k*=1.2;if(x==w-1&&w>2)k*=.72;return out(sh(c,k),f)}};
const paint=[[182,172,152],[92,30,28]];
/** Her signs painted on a hide: rings and strokes about a few places. */
const sign=(p,at)=>{for(const[x,y,z,s,kind]of at){const d=Math.hypot(p[0]-x,p[1]-y,p[2]-z);if(d>s)continue;const a=Math.atan2(p[1]-y,p[0]-x+p[2]-z);
 if(kind==0&&(Math.abs(d-s*.75)<.8||d<1.3))return paint[0];if(kind==1&&Math.abs(Math.sin(a*2))<.22&&d>1.5)return paint[1];if(kind==2&&Math.floor(p[1])%3==0&&Math.abs(p[0]-x)<s*.35)return paint[0]}return null};

// ================================================================ Netherite: she is carried
export function carried(anims){const m=rig('witch_netherite',{body:[0,38,2],torso:[0,42,2],neck:[0,54,-2],head:[0,55,-3],arm_left:[-7,52,0],forearm_left:[-14,50,-3],hand_left:[-14,57,-9],arm_right:[7,52,0],forearm_right:[9,41,-2],hand_right:[9.5,30,-4],
   leg_left:[-5,52,8],leg_right:[5,52,8],staff:[-14,57,-9],lantern:[-15,64,-14],skirt_front:[0,36,-3],skirt_back:[0,36,5],skirt_left:[-5,36,1],skirt_right:[5,36,1],hood_tip:[0,62,0],hood_tip2:[0,58,3],hood_tip3:[0,48,7],
   charm_bones:[-6,36,-5],charm_bottle:[6,36,-5],charm_doll:[6,60,-5],charm_horn:[-6,60,-5],charm_phial:[-4,50,7],vial:[9.5,27,-4.5]},61);
 m.bone('leg_back_right','root',[2,52,10]);m.bone('leg_back_left','body',[-3,42,9]);
 // she hangs: the chest thrust up, the hips slack under it
 at(m,'body',[0,37,2],[10,9,7],n3,{rot:[8,0,3]});at(m,'torso',[0,45,1],[11,11,8],n1,{rot:[-14,0,0]});at(m,'torso',[0,51,1],[15,5,9],n2,{name:'mantle',rot:[-16,0,-4]});
 for(let i=0;i<9;i++){const y=51-i*2.6,z=-6+Math.max(0,i-3)*.5;at(m,i<5?'torso':'skirt_front',[.3*Math.sin(i*2),y,z],[Math.max(3,7-(i>>1)),1,1],i%3?bone:oldbone,{name:'spine_bone',rot:[0,0,i%2?9:-7]})}
 // her robe falls from her in long torn strips, and ends far above the ground
 robe(m,{y:39,bottom:17,r0:5,r1:9,n:13,mats:[n1,n3,n2,n3,red],uneven:8,cz:2});
 tatters(m,{y:41,bottom:11,r0:6,r1:10,n:15,mats:[n3,n1,n3,red,n2],cz:2});
 // her own feet, wrapped, toes down, touching nothing
 const wrap=(f,w,h,r)=>(i,j)=>out((i+j*2)%5<2?[124,104,78]:(i+j*2)%5<4?[72,58,48]:[36,28,26],f);
 for(const[n,x,z,y]of[['skirt_left',-3,0,10],['skirt_right',2.5,3,12.5]]){limb(m,n,[[x,30,2],[x*1.15,20,z],[x*.9,y,z+2]],3,2,wrap,'dangling_shin');at(m,n,[x*.9,y-2.5,z+1.4],[2,5,3],wrap,{name:'dangling_foot',rot:[18,0,x*3]})}
 // head: fallen to one side, the white face, the mouth open
 const hr={pivot:[0,55,-3],rot:[-4,0,9]},H=(c,s,mat,name,b='head')=>at(m,b,c,s,mat,{name,...hr});
 H([0,59,-5.5],[11,12,6],paintFace(['kkkkkkkkk','kwwwwwwwk','wwwwwwwww','wkkkwkkkw','wsswwwssw','wwwwswwww','wwwmmmwww','wwmkkkmww','swwmmmwws','kswwwwwsk']),'face');
 H([0,66,-4],[13,3,8],n3,'wrap');H([0,59,-.5],[13,13,3],n3,'wrap_back');for(const s of[-1,1])H([s*6.8,57,-4],[2,14,5],s<0?n1:red,'side_cloth');
 H([0,66.8,-8],[13,3,2],beadsBand,'bead_band');for(const[x,y,s,l]of[[0,69.5,4,.9],[-4.5,68.5,3,0],[4.5,69,3,0]])H([x,y,-7],[s,s,2],eye(l),'spirit_eye','hood_tip');
 for(let i=0;i<10;i++){const x=-5.4+i*1.2;if(i>2&&i<7)continue;H([x,64.6-(i*5%3)/2,-9],[1,2+(i*5%3),1],i%2?bone:oldbone,'fringe','veil')}
 limb(m,'head',[[-5,64,-3],[-11,66,-1],[-13,62,0],[-12,57,-3]],3,1,horn([132,110,84]),'horn');limb(m,'head',[[3,65,-3],[5,70,-2],[10,72,0]],3,1,horn([132,110,84]),'horn');
 string(m,'charm_horn',[-10,62,-4],9,tuft(m,'charm_horn',feather2));string(m,'charm_doll',[4,56,-7],11,boneEnd(m,'charm_doll',4,-10));
 // where the spirits break out of her back: a knot of them, and the horned one looks over her head
 at(m,'torso',[0,50,8],[13,11,9],raw,{name:'growth',rot:[-18,10,6]});at(m,'torso',[-3,44,8],[8,9,7],raw,{name:'growth',rot:[8,-20,-12]});at(m,'torso',[4,55,8],[8,8,7],raw,{name:'growth',rot:[-30,24,20]});
 limb(m,'hood_tip2',[[2,53,9],[8,65,9],[10,72,4]],6,4,raw,'spirit_neck');animal(m,'hood_tip2',[10,72,1],{w:8,len:11,rot:[26,-14,14],horns:s=>[[s*4,3,1],[s*8,6,2],[s*9,11,1],[s*7,13,-2]]});
 limb(m,'torso',[[-5,49,9],[-13,53,9],[-18,49,4]],5,4,raw,'spirit_neck');animal(m,'torso',[-19,47,1],{w:7,len:6,rot:[30,34,-20],base:[152,132,104],fangs:true});
 skull(m,'torso',[10,48,9],1.2,[0,150,18],[164,144,108]);
 // the limbs that carry her, each of another beast: an elk, a bear, a great bird. Heavy at the shoulder, thin below
 const U=18,leg=(n,pts,w,mat)=>{for(let i=1;i<pts.length;i++)strut(m,n,pts[i-1],pts[i],w[i-1],mat,'spirit_leg');for(let i=1;i<pts.length-1;i++)at(m,n,pts[i],[w[i]+1,w[i]+2,w[i]+1],mat,{name:'joint',rot:[i*31-20,i*47,pts[i][0]>0?-18:23]})};
 const shag=(n,pts,w,mat,k)=>{for(let i=1;i<pts.length&&i<3;i++)for(let j=0;j<k;j++){const t=(j+.5)/k,q=pts[i-1].map((v,c)=>v+(pts[i][c]-v)*t),side=pts[i][0]>0?1:-1;at(m,n,[q[0]+side*(w[i-1]/2)*((j%2)*.5+.3),q[1]-4,q[2]+(j%3-1)*2],[2,6+(j*5%4),1],mat,{name:'tatter_hide',rot:[6,j*53,-side*(8+j*5)]})}};
 const elk=[[-5,52+U,9],[-17,63+U,3],[-21,42,-10],[-17,21,-5],[-20,3,-13]],ew=[10,8,5,4];leg('leg_left',elk,ew,fur([78,62,50],[88,42,38]));shag('leg_left',elk,ew,fur([58,46,38],null),4);
 for(const q of[-2,2])at(m,'leg_left',[-20+q,2.5,-14],[3,5,6],horn([52,44,36]),{name:'hoof',rot:[0,q*4,0]});skull(m,'leg_left',[-20,42,-13],.9,[0,20,-10]);
 const bear=[[5,52+U,9],[18,60+U,7],[24,37,6],[20,16,-7],[21,5,-9]],bw=[12,10,8,6];leg('leg_right',bear,bw,fur([38,30,30],[72,30,30]));shag('leg_right',bear,bw,fur([30,24,26],null),6);
 at(m,'leg_right',[21,3.5,-10],[10,6,9],fur([34,28,28],null),{name:'paw',rot:[0,-14,0]});for(const x of[-3.5,0,3.5])limb(m,'leg_right',[[21+x,4,-14],[21+x*1.3,3,-18],[21+x*1.5,.5,-19]],2,1,bone,'claw');
 const bird=[[2,52+U,10],[5,62+U,21],[8,34,27],[3,20,15],[4,3,21]],dw=[9,7,4,3];leg('leg_back_right',bird,dw,scales);shag('leg_back_right',bird,dw,feather,6);
 for(const a of[-40,5,45,180]){const q=a*Math.PI/180;limb(m,'leg_back_right',[[4,3,21],[4+Math.sin(q)*8,2,21-Math.cos(q)*8],[4+Math.sin(q)*10,.5,21-Math.cos(q)*10]],2,1,horn([132,112,82]),'talon')}
 // and one that came through unfinished
 limb(m,'leg_back_left',[[-3,42,9],[-11,36,14],[-13,27,11],[-10,24,6]],4,2,raw,'withered_limb');for(const d of[-1.5,1])limb(m,'leg_back_left',[[-10,24,6],[-10+d,20,4],[-9+d,19,2]],1,1,bone,'withered_claw');
 // cords and beads that bind the beasts to her
 for(const pts of[[[-6,52,-4],[-15,70,2]],[[6,52,-4],[16,68,6]],[[0,55,6],[4,70,18]],[[-5,45,-4],[-3,40,9],[-11,36,14]],[[6,46,-4],[9,40,6],[22,36,6]]])for(let i=1;i<pts.length;i++)strut(m,'torso',pts[i-1],pts[i],1,BEAD,'bead_cord');
 // arms: the left is held up stiff with the lantern, the right hangs
 const sl=(n,s,e,w)=>{limb(m,'arm_'+n,[[s*7,52,0],e],4,4,n2,'sleeve');limb(m,'forearm_'+n,[e,w],3,3,n1,'forearm');for(const[t,l,a]of[[0,11,5],[.35,9,11],[.7,6,16]]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,[p[0]+s*.6,p[1]-l/2,p[2]+1],[3,l,1],t>.3&&t<.5?red:n3,{name:'sleeve_fall',rot:[0,s*20,s*a]})}};
 sl('left',-1,[-14,50,-3],[-14,57,-9]);sl('right',1,[9.5,41,-2],[10,30.5,-4]);
 const skin=(f,w,h,r)=>(i,j)=>out(sh([158,128,110],h2(i,j)>.8?.75:1),f);at(m,'hand_right',[10,29,-4],[3,3,2],skin,{name:'palm'});for(let i=0;i<4;i++)limb(m,'hand_right',[[8.6+i,28,-4],[8.4+i*1.2,25-(i==1),-4.6],[8.2+i*1.3,22.5-(i==1),-4]],1,1,skin,'finger');
 lantern(m,[-14,57,-9],[[-12,42,-6],[-14,57,-9],[-15,67,-11],[-13,71,-14]],[-16,62,-17],1.1);
 vial(m,[10,24,-4.5]);
 at(m,'body',[0,37,2],[11,2,9],cord,{name:'belt',rot:[8,0,3]});
 string(m,'charm_bones',[-6,36,-5],10,(x,y,z)=>animal(m,'charm_bones',[x,y-4,z-1],{w:4,len:4,rot:[0,10,14]}));string(m,'charm_bottle',[6,36,-5],14,(x,y,z)=>skull(m,'charm_bottle',[x,y-2,z],.8,[0,-20,-12]));string(m,'charm_phial',[-4,45,10],16,boneEnd(m,'charm_phial',5,8));
 for(const b of m.bones)if(!b.name.startsWith('leg_')){b.pivot=[b.pivot[0],b.pivot[1]+U,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+U,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+U,c.pivot[2]]}}
 shrink(m,.8);jitter(m);ground(m.pack());
 m.anims={...anims};const len=1.8,step=(p,a,l)=>({r:wave(len,(s,c)=>[(s*Math.cos(p)+c*Math.sin(p))*a,0,0],16),p:wave(len,(s,c)=>[0,Math.max(0,c*Math.cos(p)-s*Math.sin(p))*l,0],16)});
 m.anims.idle={length:4,loop:'loop',keys:{body:{p:wave(4,a=>[0,a*1.2,0])},torso:{r:wave(4,(a,c)=>[a*3,0,c*2])},head:{r:wave(4,(a,c)=>[c*3,0,a*7])},skirt_left:{r:wave(4,a=>[a*6,0,0])},skirt_right:{r:wave(4,(a,c)=>[c*5,0,0])},skirt_front:{r:wave(4,a=>[a*3,0,0])},lantern:{r:wave(4,(a,c)=>[a*6,0,c*8])},hood_tip2:{r:wave(4,(a,c)=>[a*5,c*6,0])},forearm_right:{r:wave(4,(a,c)=>[c*7,0,0])}}};
 // she runs: the limbs pick their way quickly, one after another, and what hangs from them swings behind
 m.anims.walk={length:len,loop:'loop',keys:{leg_left:step(0,17,7),leg_right:step(2.1,17,7),leg_back_right:step(4.2,15,6),leg_back_left:{r:wave(len,(a,c)=>[a*14,0,c*6],16)},
   body:{r:wave(len,(a,c)=>[6+c*3,0,a*4],16)},torso:{r:wave(len,(a,c)=>[-c*4,0,-a*3],16)},head:{r:wave(len,(a,c)=>[c*6,0,a*8],16)},skirt_front:{r:wave(len,a=>[12+a*6,0,0],16)},skirt_back:{r:wave(len,a=>[18+a*8,0,0],16)},
   skirt_left:{r:wave(len,(a,c)=>[16+a*14,0,0],16)},skirt_right:{r:wave(len,(a,c)=>[16+c*14,0,0],16)},forearm_right:{r:wave(len,a=>[14+a*14,0,0],16)},lantern:{r:wave(len,(a,c)=>[c*12,0,a*14],16)},hood_tip2:{r:wave(len,(a,c)=>[c*8,0,a*5],16)}}};
 lift(m,'walk');return m}

/** Fur in locks over dark hide; torn open here and there down to the muscle. */
const fur=(base,flesh)=>(f,w,h,r)=>{const col=[...Array(w)].map(()=>.62+r()*.8),len=[...Array(w)].map(()=>4+Math.floor(r()*4)),tx=r()*w,ty=h*(.25+r()*.5),tr=flesh&&h>8&&r()<.45?1.4+r()*1.4:0;
 return(x,y)=>{if(tr){const d=Math.hypot(x-tx,(y-ty)*.45);if(d<tr)return out(sh(flesh,(x+Math.floor(y/3))%2?1.3:.8),f);if(d<tr+.8)return out(sh(base,1.6),f)}
  let k=col[x]*((y+x*5)%len[x]==0?.55:(y+x*5)%len[x]==1?1.25:1);if(x==0)k*=1.2;if(x==w-1&&w>2)k*=.7;return out(sh(base,k),f)}};
/** A bird's leg: rows of scales. */
const scales=(f,w,h,r)=>(x,y)=>{const k=y%3==0?.55:y%3==1?1.35:1;return out(sh([72,62,50],k*((x+(Math.floor(y/3)%2))%2?1.1:.85)*(.9+h2(x,y)*.2)),f)};
/** Her painted face, as on the lower tiers. */
const P={w:[212,204,186],s:[158,146,130],k:[30,20,24],o:[142,50,34],e:[236,232,214],m:[96,44,40]};
function paintFace(rows){return(f,w,h,r)=>(x,y)=>{if(f!='north')return out(sh([54,40,38],(x+y)%2?1.2:.75),f);const c=rows[y]?.[x]||'s';return[...P[c],c=='e'?.14:c=='w'?.05:0]}}
/** No two surfaces in one place. */
function jitter(m){let i=0;for(const b of m.bones)for(const c of b.cubes)c.inflate-=(i++*5%11)*.012}

/** Keeps the lowest foot on the ground through an animation. */
function lift(m,name){const A=m.anims[name],N=32;delete A.keys.root;
 const low=()=>Math.min(...m.quads().filter(q=>q.b.startsWith('leg_')&&q.b!='leg_drag'&&q.b!='leg_back_left').flatMap(q=>q.p.map(p=>p[1])));
 const keys=[...Array(N+1)].map((_,i)=>{const t=+(A.length*i/N).toFixed(4);m.pose=m.sample(name,t);return[t,[0,-low(),0]]});m.pose=null;A.keys.root={p:keys}}

// ================================================================ the rough second idea, for the owner
export function risen(){const m=rig('witch_idea_robe',{},71);m.bone('leg_back_right','root',[0,0,0]);
 robe(m,{y:46,bottom:19,r0:6,r1:15,n:17,mats:[n1,n3,n2,red],uneven:6,cz:1});at(m,'body',[0,45,1],[11,10,9],n3);at(m,'torso',[0,52,0],[17,7,9],n2);
 at(m,'head',[0,59,-3],[8,8,6],paintFace(['kkkkkkkk','kkkkkkkk','kkkkkkkk','kkkkkkkk','wwwwwwww','wwwsswww','wwmmmmww','sswwwwss']),{name:'face'});at(m,'head',[0,66,-2],[13,7,5],red);for(const[x,l]of[[-3,0],[2,.9]])at(m,'head',[x,66,-5.5],[3,3,1],eye(l),{name:'spirit_eye'});
 limb(m,'head',[[-6,68,-2],[-12,72,0],[-11,78,-2]],3,1,horn(),'horn');limb(m,'head',[[6,68,-2],[13,69,0],[14,63,-2]],3,1,horn(),'horn');
 for(const[n,pts]of[['leg_left',[[-5,28,0],[-14,22,-9],[-12,2,-7]]],['leg_right',[[5,28,0],[15,25,3],[13,2,-3]]],['leg_back_right',[[1,28,6],[4,16,19],[2,2,14]]]])limb(m,n,pts,7,3,raw,'spirit_leg');
 animal(m,'body',[-5,25,-14],{w:9,len:9,rot:[30,20,8]});animal(m,'body',[9,21,-9],{w:7,len:6,rot:[20,-40,-14],fangs:true});limb(m,'body',[[0,34,0],[-5,28,-12]],7,6,raw,'spirit_neck');limb(m,'body',[[3,32,0],[9,24,-8]],6,5,raw,'spirit_neck');
 limb(m,'arm_left',[[-7,52,0],[-17,50,-4],[-19,60,-8]],4,3,n1,'sleeve');lantern(m,[-19,60,-8],[[-18,46,-6],[-19,60,-8],[-20,69,-10]],[-23,63,-13],1.1);
 jitter(m);ground(m.pack());return m}

// ================================================================ Nether Star: the Mother of Plagues
/** The one hide under black cloth: dark and quiet, so that the heads stand out from it. */
const oneHide=(f,w,h,r,cube)=>{const P3=at3(f,w,h,cube);return(x,y)=>{const p=P3(x,y),n=h3(Math.floor(p[0]),Math.floor(p[1]/3),Math.floor(p[2]));
 const col=((Math.floor(p[0]*.7+p[2]*.5+Math.sin(p[1]*.3))%4)+4)%4,k=[1.28,1,.74,.96][col]*(.94+n*.12);let c=sh(mix(flesh(...p),[52,42,42],.72),.8*k);
 const g=(p[1]-31-(h3(p[0]>>1,0,p[2]>>1)-.5)*11)/13-Math.max(0,Math.hypot(p[0]-4,p[2]+12)-11)/9;
 if(g>0){c=mix(c,sh([32,28,34],k*1.1),Math.min(1,g*1.6));if(g<.25&&col<2)c=[82,28,28]}
 return lamp(out(c,f),p)}};
/** Olive scales in rows, a pale belly seam. */
const reptile=(f,w,h,r)=>(x,y)=>{const o=(Math.floor(y/2)%2),edge=y%2==1||(x+o)%3==0,k=edge?.62:(x+o)%3==1?1.3:1;return out(sh([74,84,52],k*(.92+h2(x+w,y+h)*.16)),f)};
/** Darkened, with her signs, for the heads that have their own skin. */
const marked=mat=>(f,w,h,r,cube)=>{const q=mat(f,w,h,r,cube),P3=at3(f,w,h,cube);return(x,y)=>{const v=q(x,y);if(v[3]>.5)return v;const p=P3(x,y),col=((Math.floor(p[0]+p[2])%3)+3)%3;return[...sh(v.slice(0,3),.86*[1.2,.95,.75][col]),v[3]]}};
export function mother(anims){const m=chimera();m.id='witch_nether_star';const get=n=>m.bones.find(b=>b.name==n),[X,Y,Z]=get('torso').pivot;
 // the pale leaves and moth wings are gone; her gown is the black robe
 for(const b of m.bones)b.cubes=b.cubes.filter(c=>!/leaf|wing_back|cuff/.test(c.name));
 for(const b of m.bones)for(const c of b.cubes){
  if(b.name.startsWith('hand_')&&/palm|finger/.test(c.name))c.mat=handSkin;
  else if(c.name=='face')c.mat=painted(c.mat);
  else if(b.name=='head'||b.name=='neck')continue;
  else if(/^(waist|ribs|chest|shoulder_top|collar|sleeve|forearm)$/.test(c.name))c.mat=soften(/waist|chest/.test(c.name)?n2:n1,.75);
  else if(c.mat===hide)c.mat=oneHide;
  else if(/hair|neck|hand_|palm|finger|vial|flame|eye|tooth|fang|maw|socket|gap|mouth|gum|tongue|throat|palate|slit|nostril|cap|base|post|chain|jaw$|chin/.test(c.name+(b.name.startsWith('hand')?'hand_':'')))continue;
  else if(b.name.startsWith('head_')||b.name.startsWith('leg_')||b.name=='body'||b.name=='wing_crow')c.mat=marked(c.mat)}
 for(const[n,par,pos]of[['skirt_front','body'],['skirt_back','body'],['skirt_left','body'],['skirt_right','body'],['veil','head'],['hood_tip','head'],['hood_tip2','hood_tip'],['hood_tip3','hood_tip2'],['charm_bones','body'],['charm_bottle','body'],['charm_doll','head'],['charm_horn','head'],['charm_phial','torso']])if(!get(n))m.bone(n,par,get(par).pivot);
 const T=(c,s,mat,name,o={})=>at(m,'torso',[X+c[0],Y+c[1],Z+c[2]],s,mat,{name,...o}),w=(x,y,z)=>[X+x,Y+y,Z+z];
 // the line of bones from her throat down into the beast
 for(let i=0;i<15;i++){const y=17-i*2.5,z=y>6?-5.2:-5.6-(6-y)*.36;T([.4*Math.sin(i*2),y,z],[Math.max(3,8-Math.abs(i-4)*.5)|0,1,1],i%3?bone:oldbone,'spine_bone',{rot:[0,0,i%2?9:-7]})}
 T([0,19,-4.6],[11,1,2],beadsBand,'collar_band');for(let i=0;i<9;i++)if(i!=4)T([-5+i*1.25,17-(i*5%3)/2,-5.2],[1,2+(i*5%3),1],bone,'collar_tooth',{rot:[0,0,(i-4)*5]});
 // a mantle of black cloth, and two beasts' skulls on her shoulders
 T([0,18,1],[17,4,9],soften(n3,.75),'mantle');animal(m,'torso',w(-10,18,0),{w:5,len:6,rot:[36,34,28],horns:s=>[[s*2,2,1],[s*4,5,1],[s*3,8,-1]]});animal(m,'torso',w(10,18,0),{w:6,len:4,rot:[34,-36,-22],base:[152,132,104],fangs:true});
 // her robe runs out over the hides in torn strips, with bones along their edges
 const strips=[[[-5,0,-3],[-12,-6,-10],[-19,-14,-14]],[[5,0,-3],[11,-5,-12],[16,-15,-17]],[[-4,4,4],[-10,-2,17],[-17,-8,31]],[[4,4,4],[9,0,19],[13,-7,33]],[[-2,-4,-5],[-3,-13,-12],[-8,-23,-15]]];
 strips.forEach((pts,i)=>{const q=pts.map(p=>w(...p));limb(m,'torso',q,4,2,soften(i%3==1?red:i%2?n1:n3,.75),'robe_strip');for(const t of[1,2]){const[x,y,z]=q[t];at(m,'torso',[x,y-2.5,z-.5],[1,4,1],bone,{name:'bone_drop',rot:[0,0,(i%2?1:-1)*12]});at(m,'torso',[x,y-4.5,z-.5],[2,1,1],oldbone,{name:'bone_drop'})}});
 robe(m,{y:Y+17,bottom:Y-3,r0:4.5,r1:8.5,n:9,mats:[soften(n3,.75),soften(n1,.75)],uneven:6,cz:Z+2,name:'back_robe'});
 // her headdress: the board of eyes, the horns, what she has tied to them
 const hy=Y+27,H=(c,s,mat,name,o={})=>at(m,'head',[X+c[0],hy+c[1],Z+c[2]],s,mat,{name,...o}),h=p=>[X+p[0],hy+p[1],Z+p[2]];
 H([0,15,-5],[12,2,3],beadsBand,'bead_band');H([0,17.5,-1],[12,4,4],red,'crown');H([0,21,-.5],[7,3,3],n2,'crown');
 for(const[x,y,s,l]of[[0,17.8,4,.9],[-4,17.5,2,0],[4,18,2,.6],[0,21.5,2,0]])H([x,y,-3.4],[s,s,1],eye(l),'spirit_eye');
 for(const x of[-6,-5,5,6])H([x,13-(Math.abs(x)==6?2:1.2),-6.8],[1,Math.abs(x)==6?4:2,1],bone,'fringe');
 const hm=horn([128,106,80]);limb(m,'head',[h([-5,17,0]),h([-12,18,1]),h([-18,21,1]),h([-18,26,0]),h([-15,28,-3])],3,1,hm,'horn');limb(m,'head',[h([5,17,0]),h([12,19,1]),h([18,18,1]),h([20,13,-1]),h([18,10,-4])],3,1,hm,'horn');
 string(m,'head',h([-15,19,0]),5,(x,y,z)=>skull(m,'head',[x,y-2,z],.75,[0,16,14]));string(m,'head',h([16,18,1]),8,tuft(m,'head',feather2));
 for(const s of[-1,1])string(m,'head',h([s*7.5,13,-3]),s<0?14:11,boneEnd(m,'head',3,s*8));
 // a high dark collar with a string of bone, so that the throat stays short under her chin
 at(m,'torso',[X,Y+23.5,Z-1],[8,5,7],soften(n3,.75),{name:'high_collar'});at(m,'torso',[X,Y+25.6,Z-4.6],[8,1,1],beadsBand,{name:'bead_choker'});
 // four beasts, each its own: the hound's open maw, the boar gone to a skull, the antlered goat, the reptile
 for(const b of m.bones)if(/^head_/.test(b.name))for(const c of b.cubes){if(/eye|tooth|fang|maw|socket|gap|gum|tongue|throat|palate|slit|nostril|pale|mouth$/.test(c.name))continue;
  if(/horn|beard/.test(c.name))c.mat=horn([150,130,98]);else c.mat=b.name=='head_toad'?reptile:fur(b.name=='head_hound'?[46,34,34]:b.name=='head_goat'?[96,90,84]:[66,50,44],null)}
 const lit=(f,w,h,r)=>(x,y)=>[70,150,60,.75],sk=get('head_boar').pivot.map((v,i)=>v+[-4,7,-20][i]),rot=[66,0,-8];animal(m,'head_boar',sk,{w:14,len:15,rot,fangs:true,base:[176,160,126]});
 for(const x of[-4.6,4.6])at(m,'head_boar',[sk[0]+x,sk[1]-1.1,sk[2]-4.6],[2,2,1],lit,{name:'socket_light',rot,pivot:sk});
 const g=get('head_goat').pivot,go=p=>p.map((v,i)=>v+g[i]);for(const pts of[[[2,8,0],[-6,20,-2],[-8,31,0]],[[-4,17,-1],[-12,22,-6]],[[-7,26,-1],[-1,32,-3]],[[9,8,0],[18,18,2],[19,30,1]],[[15,15,1],[24,19,-4]],[[19,24,2],[13,31,0]]])limb(m,'head_goat',pts.map(go),3,1,bonep([168,150,116]),'antler');
 // detail: creases in the hides
 for(const b of m.bones)if(/^(leg_|head_|body|wing)/.test(b.name))for(const c of b.cubes)if(!/eye|tooth|skull_horn|animal|antler|light|bead|bone|spine/.test(c.name))c.mat=carve(c.mat,.16);
 const hb=get('head'),own=/^(face|cheek|jaw|chin|skull|skull_back|hair_.*)$/,kept=hb.cubes.filter(c=>own.test(c.name)).map(c=>({c,size:[...c.size],mid:c.from.map((v,i)=>v+c.size[i]/2-hb.pivot[i]),pivot:c.pivot.map((v,i)=>v-hb.pivot[i])}));
 shrink(m,.88);
 for(const k of kept){k.c.size=k.size;k.c.from=k.mid.map((v,i)=>hb.pivot[i]+v-k.size[i]/2);k.c.pivot=k.pivot.map((v,i)=>hb.pivot[i]+v)}
 jitter(m);ground(m.pack());
 const len=2.6,step=(p,a,l,side=0)=>({r:wave(len,(s,c)=>[(s*Math.cos(p)+c*Math.sin(p))*a,0,side*s],20),p:wave(len,(s,c)=>[0,Math.max(0,c*Math.cos(p)-s*Math.sin(p))*l,0],20)});
 const body={r:wave(len,(a,c)=>[a*1.6+Math.max(0,c),0,c*3],20),p:wave(len,(a,c)=>[c*1.2,-Math.max(0,a)*2-Math.max(0,-c),0],20)};
 m.anims={...anims,idle:{length:5,loop:'loop',keys:{body:{p:wave(5,a=>[0,a*.7,0])},head:{r:wave(5,(a,c)=>[a*2,c*6,a*3])},head_hound:{r:wave(2.5,(a,c)=>[a*7,c*5,0]).concat(wave(2.5,(a,c)=>[a*7,c*5,0]).slice(1).map(([t,v])=>[t+2.5,v]))},
    head_toad:{r:wave(5,a=>[a*4,0,0])},head_boar:{r:wave(5,(a,c)=>[c*3,0,0])},wing_crow:{r:[[0,[0,0,0]],[3,[0,0,0]],[3.15,[0,0,14]],[3.3,[0,0,-4]],[3.6,[0,0,0]],[5,[0,0,0]]]},lantern:{r:wave(5,(a,c)=>[a*4,0,c*7])},arm_right:{r:wave(5,a=>[a*3,0,a*3])}}},
  walk:{length:len,loop:'loop',keys:{leg_left:step(0,14,6),leg_right:step(2.6,12,4),leg_mid_left:step(4.4,9,4,4),leg_back_right:step(1.2,8,5),leg_drag:{r:wave(len,(a,c)=>[0,Math.max(-.2,a)*14,0],20)},
    body,head_toad:{r:wave(len,(a,c)=>[c*7,0,a*4],20)},head_boar:{r:wave(len,(a,c)=>[-a*3,0,c*3],20)},head_hound:{r:wave(len,(a,c)=>[a*10,c*6,0],20)},wing_crow:{r:wave(len,(a,c)=>[a*5,0,c*9],20)},lantern:{r:wave(len,a=>[0,0,a*9],20)}}}};
 // her upper body stays where it was, whatever the beast does under it
 const tp=get('torso').pivot,B=get('body');
 const keep=[...Array(41)].map((_,i)=>{const t=+(len*i/40).toFixed(4);m.pose=m.sample('walk',t);const M=m.matrix(B),d=tp.map((v,k)=>v-M[k*4+3]),local=[0,1,2].map(k=>M[k]*d[0]+M[4+k]*d[1]+M[8+k]*d[2]);
  return[t,local.map((v,k)=>+(v-tp[k]).toFixed(3))]});m.pose=null;
 m.anims.walk.keys.torso={p:keep,r:body.r.map(([t,v])=>[t,v.map(q=>-q)])};
 lift(m,'walk');return m}
const handSkin=(f,w,h,r)=>(x,y)=>[...sh([168,142,124],y==0?1.12:x==w-1&&w>1?.7:.92+r()*.12),.08];
/** Her earlier face, with a red stroke down the brow and a white one on either cheek. */
const painted=mat=>(f,w,h,r,c)=>{const q=mat(f,w,h,r,c);return(x,y)=>{const v=q(x,y);if(f!='north')return v;const e=Math.min(x,w-1-x);
 if((x==4||x==5)&&y>=1&&y<=3)return[150,44,38,.25];if(y==6&&e==1||y==7&&(e==2||e==1))return[248,244,232,.34];return v}};
