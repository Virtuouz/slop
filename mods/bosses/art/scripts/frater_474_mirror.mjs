// The brother who is you. A vanilla player's boxes in the 64 x 64 skin layout, outer layer included, with what is
// wrong about him made from bones. One geo file for wide arms and one for slim ones, one animation file for both.
//
// Bones named over_torn_<n>_ are the rents of a brother struck n times: show them from stage n (entity/Frater.java).
// Each geo is drawn twice with two textures (see "Drawing the mirror brother" at the end of this comment):
//  1. with the skin of whoever looks: every bone whose name does not start with `over_`;
//  2. with textures/entity/frater_mirror_overlay.png (and its glowmask): only the bones whose names start with `over_`:
//     night where each band has left, a hole and a thin light where each eye was, threads where the shins should be.
// UVs are in a 64 x 64 space in both passes. The overlay image is 128 x 128, two texels to the unit.
//
// What takes the player's skin, as [u, v] of the usual box UV (w, h, d):
//   chest [16,16] (8,12,4), jacket [16,32], head [0,0] (8,8,8), hat [32,0],
//   arm_right [40,16] and sleeve_right [40,32], arm_left [32,48] and sleeve_left [48,48] (w 4, or 3 for slim),
//   stump_right and trouser_right: the upper 6 rows of the right leg [0,16] and its outer layer [0,32],
//   stump_left and trouser_left: the same of the left leg [16,48] and [0,48],
//   slice0, slice1: rows 2 and 5 from the top of the face, two rows each, from the front of the head [8,8],
//   slice2: rows 3 and 4 of the front of the body [20,20].
// The bands are copies: the whole face stays under them.
//
// Drawing the mirror brother: take the skin and the arm width from the viewing player (AbstractClientPlayer.getSkin(),
// which already gives the game's default skin and its width when no skin is loaded). WIDE: frater_mirror.geo.json,
// SLIM: frater_mirror_slim.geo.json. Draw the skin pass with a translucent entity render type, as players are.
// Hide hat, jacket, sleeve_* and trouser_* when the player has turned that layer off. Draw him at 0.9375, as vanilla
// does a player. To hide a bone without its children in GeckoLib: setHidden(true), then setChildrenHidden(false).
// node frater_474_mirror.mjs writes the game files.
import{realpathSync}from'node:fs';
import{fileURLToPath}from'node:url';
import{Model,FACES,png,sh,h2,strut,at,rng,ship,put,slit}from'./frater_474_lib.mjs';
import{seedOf,out,LIGHT,VOID,L,V,A_,ONE,NONE,GLIDE,wave,once,away,back,come,strike,SPAWN,HURT,WEAK,PHASE,FALL,DEATH,slow}from'./frater_474.mjs';

// ---- the vanilla layout: bone, box origin in model units, size, uv, outer bone, its uv, its inflate, pivot, parent
const layout=slim=>{const a=slim?3:4;return[['head',[-4,24,-4],[8,8,8],[0,0],['hat',[32,0],.5],[0,24,0],'look'],
 ['chest',[-4,12,-2],[8,12,4],[16,16],['jacket',[16,32],.25],[0,24,0],'body'],
 ['arm_right',[4,12,-2],[a,12,4],[40,16],['sleeve_right',[40,32],.25],[5,22,0],'body'],
 ['arm_left',[-4-a,12,-2],[a,12,4],[32,48],['sleeve_left',[48,48],.25],[-5,22,0],'body']]};
/** The legs, of which only the upper half is left. */
const LEGS=[[1,'right',[0,16],[0,32]],[-1,'left',[16,48],[0,48]]];
const boxRects=([u,v],[w,h,d])=>Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,a,b]=F.r(w,h,d);return[f,[u+x,v+y,a,b]]}));
/** A part of each face of a box: the rows from `top`, `rows` high (sides), for the sides and caps of a cut box. */
const cut=(uv,size,top,rows)=>Object.fromEntries(Object.entries(boxRects(uv,size)).map(([f,[x,y,w,h]])=>[f,f=='up'||f=='down'?[x,y,w,h]:[x,y+top,w,rows]]));

// ---- our own test skins
const skin=({body,hair,shirt,trim,legs,boots,eye,long,band},slim)=>{const t=new Uint8ClampedArray(64*64*4),R=rng(band?9:4),
 paint=(uv,size,fn,only)=>{for(const[f,[x,y,w,h]]of Object.entries(boxRects(uv,size)))for(let j=0;j<h;j++)for(let i=0;i<w;i++){const c=fn(f,i,j,w,h);if(c)t.set([...sh(c,.92+R()*.14),255],((y+j)*64+x+i)*4)}};
 for(const[n,,size,uv,[,ouv]]of[...layout(slim),...LEGS.map(([,n,uv,ouv])=>['leg_'+n,0,[4,12,4],uv,['',ouv]])]){
  if(n=='head'){paint(uv,size,(f,i,j)=>{if(f=='up'||f=='back'||f=='south')return hair;if(f=='down')return body;if(j<2+(f!='north'?long:0))return hair;if(f!='north')return body;
     if(j==2&&(i<1+long/2||i>6))return hair;if(j==4&&(i==1||i==6))return[236,232,224];if(j==4&&(i==2||i==5))return eye;if(j==3&&i>0&&i<7&&i!=3&&i!=4)return sh(hair,.8);if(j==6&&i>2&&i<5)return sh(body,.62);if(j==5&&i>2&&i<5)return sh(body,.86);return body});
   paint(ouv,size,(f,i,j)=>{if(band)return j==1&&f!='up'&&f!='down'?trim:null;if(f=='up')return sh(hair,1.12);if(f=='south'&&j<7)return sh(hair,1.1);if((f=='east'||f=='west')&&(j<2||(j<7&&i<3===(f=='west'))))return sh(hair,1.1);return f=='north'&&j<1?hair:null})}
  else if(n=='chest'){paint(uv,size,(f,i,j)=>j==10?trim:j>10?legs:f=='north'&&Math.abs(i-3.5)<1&&j<3?body:shirt);paint(ouv,size,(f,i,j,w)=>(f=='north'&&Math.abs(i-j*.6-1)<1.2)||(f=='south'&&Math.abs(w-1-i-j*.6-1)<1.2)||j==0?trim:null)}
  else if(n.startsWith('arm')){paint(uv,size,(f,i,j)=>f=='down'?body:j>8?body:j==8?trim:shirt);paint(ouv,size,(f,i,j)=>j<3&&f!='down'?sh(shirt,1.25):null)}
  else{paint(uv,size,(f,i,j)=>j>8||f=='down'?boots:legs);paint(ouv,size,(f,i,j)=>j==8||j==9?sh(boots,1.35):null)}}
 return t};
export const SKINS={a:{body:[196,148,120],hair:[142,62,40],shirt:[84,104,58],trim:[196,156,64],legs:[82,70,62],boots:[44,34,30],eye:[70,110,60],long:1},
 b:{body:[122,84,62],hair:[214,210,204],shirt:[150,74,48],trim:[214,196,160],legs:[58,52,76],boots:[96,70,44],eye:[60,44,32],long:0,band:1}};

// ---- our own layer, painted two texels to the uv unit
const night=(f,w,h,r,c)=>{const s=seedOf(c)+f.length;return(x,y)=>{if(f!='up'&&y>h*(1-.5*h2(x*5+s,2)))return[0,0,0,-1];return out(sh([22,24,38],[1.5,1,.7][((x>>1)+s)%3]),f)}};
const gap=()=>()=>[...VOID,0];
/** A hole that goes in: a lid of shadow round it, black, and one thin glint far back. */
const hole=(f,w,h)=>(x,y)=>x==Math.floor(w*.6)&&y==Math.floor(h*.5)?[...LIGHT,1]:y==0||x==0||x==w-1?[34,22,24,0]:[...VOID,0];
/** A rent: black with a dim frayed edge. */
const rent=seed=>(f,w,h)=>(x,y)=>{const d=Math.abs(x-(w-1)/2-Math.sin(y*.9+seed)*w*.18)/(w/2)+Math.abs(y-(h-1)/2)/(h/2)+(h2(x+seed,y)-.5)*.35;
 if(d>1.05)return[0,0,0,-1];return d>.72?[...sh([60,66,96],.9),0]:[...VOID,0]};
/** An arm that is turning to night from below: whole at the bottom, ragged toward the top, with skin between. */
const eaten=seed=>(f,w,h)=>(x,y)=>f=='up'?[0,0,0,-1]:f=='down'?[...VOID,0]:y<h*(.1+.45*h2(x+seed+f.length*7,3))?[0,0,0,-1]:[...sh([22,24,38],[1.4,.9,.6][(x+seed)%3]),0];
/** Bands that have left their place: bone, part, uv of that part's front, its top row, the row inside it, front z. */
const SLICES=[['slice0','head',[8,8],32,2,-4.7],['slice1','head',[8,8],32,5,-4.7],['slice2','body',[20,20],24,3,-2.4]];

/** Writes a face rectangle [x, y, w, h] as the geo files want it. */
const per=faces=>Object.fromEntries(Object.entries(faces).map(([f,[x,y,w,h]])=>[f,f=='up'?{uv:[x+w,y+h],uv_size:[-w,-h]}:f=='down'?{uv:[x+w,y],uv_size:[-w,h]}:{uv:[x,y],uv_size:[w,h]}]));
const shown=c=>Object.entries(FACES).filter(([,F])=>{const r=F.r(...c.size);return r[2]&&r[3]}).map(([f])=>f);

function build(slim){const m=new Model('frater_mirror'+(slim?'_slim':''),64,64,477),B=(n,p,v)=>m.bone(n,p,v);let count=0;
 B('root',null,[0,0,0]);B('waist','root',[0,12,0]);B('body','waist',[0,24,0]);B('look','body',[0,24,0]);
 const last=b=>m.bones.find(q=>q.name==b).cubes.at(-1);
 /** A cube that wears the skin: box UV when uv is given, else these rectangles. */
 const skin=(b,from,size,faces,uv,inflate=0)=>{m.cube(b,from,size,null,{inflate,name:b+'_'+count++});const c=last(b);c.faces=faces;c.uv=uv||per(faces);c.boxed=!!uv};
 for(const[n,from,size,uv,[on,ouv,inf],pivot,parent]of layout(slim)){B(n,parent,pivot);skin(n,from,size,boxRects(uv,size),uv);B(on,parent=='look'?n:parent=='body'&&n!='chest'?n:parent,pivot);skin(on,from,size,boxRects(ouv,size),ouv,inf)}
 for(const[s,n,uv,ouv]of LEGS){const from=[s>0?0:-4,6,-2];B('stump_'+n,'root',[s*2,12,0]);B('trouser_'+n,'stump_'+n,[s*2,12,0]);
  skin('stump_'+n,from,[4,6,4],cut(uv,[4,12,4],0,6));skin('trouser_'+n,from,[4,6,4],cut(ouv,[4,12,4],0,6),null,.25)}
 SLICES.forEach(([n,on,[u,v],top,row,z])=>{B(n,on,[0,top-row-1,z]);const faces=Object.fromEntries(Object.keys(FACES).map(f=>[f,f=='north'||f=='south'?[u,v+row,8,2]:f=='up'||f=='down'?[u,v+row,8,1]:[u,v+row,1,2]]));
  skin(n,[-4,top-row-2,z],[8,2,0],faces)});
 // our own parts
 const C=(b,p,s,mat)=>{at(m,b,p,s,mat,{name:b+'_'+count++})};
 B('over_face','head',[0,28,-4.55]);B('over_chest','body',[0,20,-2.3]);B('over_eyes','head',[0,28,-4.62]);
 SLICES.forEach(([,on,,top,row])=>C(on=='head'?'over_face':'over_chest',[0,top-row-1,on=='head'?-4.55:-2.3],[8,2,0],gap));
 for(const s of[-1,1]){C('over_eyes',[s*2,27.5,-4.62],[2,1,0],hole);last('over_eyes').px=4}
 for(const s of[-1,1]){const n='over_threads_'+(s>0?'right':'left');B(n,'stump_'+(s>0?'right':'left'),[s*2,6,0]);for(let k=0;k<4;k++){const x=s*2+(k%2?1.2:-1.2),z=k<2?-1.2:1.2;
   strut(m,n,[x,6,z],[x+s*(k-1.5)*.3,6-2.5-((k*3+s+5)%5)*.8,z],1,night,n+'_'+count++)}}
 // struck: rents in him, and in the end parts of him that are night. Both arm widths share one layout, so the boxes
 // over an arm are as wide as a wide one.
 const patch=(name,on,p,size,mat)=>{B(name,on,p);C(name,p,size,mat)},ax=s=>s*(slim?5.5:6);
 patch('over_torn_1_chest','body',[1,19.5,-2.4],[5,7,0],rent(1));patch('over_torn_1_face','head',[2.5,29.5,-4.75],[3,5,0],rent(2));
 patch('over_torn_1_arm','arm_right',[ax(1),19,-2.45],[3,5,0],rent(3));
 patch('over_torn_2_arm','arm_left',[ax(-1),15,0],[5,7,5],eaten(4));patch('over_torn_2_chest','body',[-2,15.5,-2.45],[4,7,0],rent(5));
 patch('over_torn_3_arm','arm_right',[ax(1),16,0],[5,9,5],eaten(6));patch('over_torn_3_face','head',[-2.5,28.5,-4.8],[4,8,0],rent(7));
 patch('over_torn_3_chest','body',[.5,17,-2.55],[6,9,0],rent(8));
 // one torn slit of light for each blow, to be counted from far off and in the dark: chest, then the left arm, then the
 // head. In front and behind.
 for(const[n,on,x,y,front,back,size,line]of[
  [1,'body',1,20,-3,2.4,[6,6],[[5.1,.9],[3.3,2.5],[2.8,3.9],[.9,5.1]]],
  [2,'arm_left',ax(-1),14,-3,3,[4,7],[[2.4,.7],[1.5,3],[2.5,4.1],[1.7,6.3]]],
  [3,'head',2,29,-5,4.7,[6,4],[[.7,.8],[2.6,1.7],[2.9,2.3],[5.3,3.2]]]]){const b='over_torn_'+n+'_light';B(b,on,[x,y,0]);
  for(const z of[front,back])C(b,[n==3&&z==back?0:n==3?1:x,n==3&&z==back?y-2:y,z],[...size,0],slit(LIGHT,line,.72))}
 // pack them into a layout of their own
 m.tex=new Uint8ClampedArray(128*128*4);m.glow=new Uint8ClampedArray(128*128*4);let x=0,y=0,row=0;
 for(const b of m.bones.filter(b=>b.name.startsWith('over_')))for(const c of b.cubes){const k=c.px||1,faces={};
  for(const f of shown(c)){const[, ,w,h]=FACES[f].r(...c.size).map(v=>v*(k>1?2:1));if(x+w>64){x=0;y+=row;row=0}if(y+h>64)throw Error('overlay full');faces[f]=[x,y,w,h];x+=w;row=Math.max(row,h);
   const p=c.mat(f,w*2,h*2,m.r,c);for(let j=0;j<h*2;j++)for(let i=0;i<w*2;i++){const[r,g,bl,gl]=p(i,j),at_=((faces[f][1]*2+j)*128+faces[f][0]*2+i)*4;if(gl<0)continue;m.tex.set([r,g,bl,255],at_);if(gl>=.3)m.glow.set([r,g,bl,255],at_)}}
  c.faces=faces;c.uv=per(faces);delete c.px}
 return m}
/** One of the two passes, to be drawn on its own: the bones of the pass keep their cubes, all others stay for the pose. */
function pass(m,over,tex,glow,size){const v=Object.assign(Object.create(Model.prototype),{id:m.id,tw:size,th:size,tex,glow,anims:m.anims,bones:m.bones.map(b=>({...b,cubes:b.name.startsWith('over_')==over?b.cubes:[]}))});
 v.quads=function(){const k=size/64,R=this.bones.flatMap(b=>b.cubes.flatMap(c=>shown(c).map(f=>c.faces[f].map(n=>n*k))));return Model.prototype.quads.call(this).map((q,i)=>({...q,uv:R[i]}))};return v}

// ---- animations: the same names and times as Frater's, to be played late
const tilt=(t=0)=>[0,0,33+t],still=v=>[[0,v],[L,v]];
const head=len=>({r:[[0,tilt()],[len,tilt()]],p:[[0,[0,.6,0]],[len,[0,.6,0]]]});
// the bands lie a pixel out of true
const slices=len=>({slice0:{p:[[0,[1,0,0]],[len,[1,0,0]]]},slice1:{p:[[0,[-1,0,0]],[len,[-1,0,0]]]},slice2:{p:[[0,[-1,0,0]],[len,[-1,0,0]]]}});
const idle={...slices(L),head:{r:once(L,tilt(),[3,tilt()],[3.4,tilt(9)],[9,tilt(9)],[9.4,tilt()]),p:still([0,.6,0])},
 // the mouth creeps a second pixel and is suddenly back
 slice1:{p:once(L,[-1,0,0],[6,[-1,0,0]],[10.5,[-2,0,0]],[10.55,[-1,0,0]])},
 root:{p:wave(L,[0,.6,0],2)},arm_right:{r:wave(L,[1,0,2],2)},arm_left:{r:wave(L,[1,0,-2],2,.5)},over_threads_right:{r:wave(L,[3,0,2],1,.3)},over_threads_left:{r:wave(L,[3,0,-2],1,.6)}};
const G=GLIDE.len,walk={...slices(G),head:head(G),root:{p:wave(G,[0,.3,0],1).map(([t,v])=>[t,[0,GLIDE.up+v[1],0]])},body:{r:[[0,[-4,0,0]],[G,[-4,0,0]]]},
 arm_right:{r:[[0,[-8,0,3]],[G,[-8,0,3]]]},arm_left:{r:[[0,[-8,0,-3]],[G,[-8,0,-3]]]},
 stump_right:{r:[[0,[-7,0,0]],[G,[-7,0,0]]]},stump_left:{r:[[0,[-7,0,0]],[G,[-7,0,0]]]},over_threads_right:{r:wave(G,[2,0,1],1,.3).map(([t,v])=>[t,[v[0]-14,0,v[2]]])},over_threads_left:{r:wave(G,[2,0,1],1,.6).map(([t,v])=>[t,[v[0]-14,0,v[2]]])}};
const watched={...slices(1),head:head(1)};
// gone and there again as he is, the head with your face the last to go and the first to come
const vanish={...slices(V),head:{...head(V),...away(.46,.66)}},appear={...slices(A_),head:{...head(A_),...back(.08,.2)}};
for(const n of['right','left']){vanish['over_threads_'+n]=away(0,.14);vanish['stump_'+n]=away(.08,.26);vanish['arm_'+n]=away(.1,.34);
 appear['stump_'+n]=back(.24,.34);appear['arm_'+n]=back(.24,.34);appear['over_threads_'+n]=back(.4,.6)}
vanish.over_chest=away(.18,.42);appear.over_chest=back(.24,.34);vanish.chest=away(.18,.42);vanish.jacket=away(.18,.42);vanish.slice2={...vanish.slice2,...away(.18,.42)};appear.chest=back(.24,.34);appear.jacket=back(.24,.34);appear.slice2={...appear.slice2,...back(.24,.34)};
// the same attack as his, on a player's joints
const bands=(x)=>strike([x,0,0],[2*x,0,0]).map(([t,v])=>[t,t==0||t==4?[x,0,0]:v]);
const gesture={head:{r:strike(tilt(),tilt(13)).map(([t,v])=>[t,t==0||t==4?tilt():v]),p:[[0,[0,.6,0]],[4,[0,.6,0]]]},
 arm_right:{r:strike([20,0,-6],[158,0,22])},arm_left:{r:strike([20,0,6],[92,0,-14])},body:{r:strike([8,0,0],[-7,0,0])},slice0:{p:bands(1)},slice1:{p:bands(-1)},slice2:{p:bands(-1)}};
// arrival: the threads, then the body, and your face last
const spawn={...slices(SPAWN),head:{...head(SPAWN),...come(SPAWN,2.05,2.4)}};
for(const n of['right','left']){spawn['over_threads_'+n]=come(SPAWN,.15,.7);spawn['stump_'+n]=come(SPAWN,.7,1.1);spawn['arm_'+n]=come(SPAWN,1.45,1.85)}
for(const b of['chest','jacket','over_chest'])spawn[b]=come(SPAWN,1.05,1.5);spawn.slice2={...spawn.slice2,...come(SPAWN,1.05,1.5)};
// hurt: the bands jump further out of true
const jump=x=>({p:[[0,[x,0,0]],[.05,[x*3,0,0]],[.25,[x*3,0,0]],[HURT,[x,0,0]]]}),hurt={slice0:jump(1),slice1:jump(-1),slice2:jump(-1)};
const hold=(len,v)=>[[0,v],[len,v]];
const weak={...slices(WEAK),head:{r:wave(WEAK,[1,0,0],1).map(([t,v])=>[t,[-18+v[0],0,44]]),p:hold(WEAK,[0,.6,0])},body:{r:hold(WEAK,[-14,0,0])},
 arm_right:{r:hold(WEAK,[14,0,3])},arm_left:{r:hold(WEAK,[14,0,-3])}};
// change of phase: the head goes slowly over to the other side and back
const phase={...slices(PHASE),head:{r:[[0,tilt()],[.25,tilt()],[.75,[0,0,-33]],[1,[0,0,-33]],[PHASE,tilt()]],p:hold(PHASE,[0,.6,0])}};
// death: it holds its head straight, everything that was wrong goes back into place, its eyes are yours. Then it is gone.
const mend=x=>[[0,x],[.12,x],[.42,[0,0,0]],[FALL,[0,0,0]]],gone=(a,b)=>({s:[[0,ONE],[a,ONE],[b,NONE],[FALL,NONE]]});
const death={head:{r:mend(tilt()),p:mend([0,.6,0]),...away(.76,.9,[.05,1.04,.3],FALL)},slice0:{p:mend([1,0,0]),...gone(.42,.45)},slice1:{p:mend([-1,0,0]),...gone(.42,.45)},slice2:{p:mend([-1,0,0]),...gone(.42,.45)},
 over_eyes:gone(.42,.45),over_face:gone(.42,.45),over_chest:gone(.42,.45)};
for(const n of['right','left']){death['over_threads_'+n]=gone(.3,.5);death['stump_'+n]=away(.7,.82,[.05,1,.3],FALL);death['arm_'+n]=away(.72,.86,[.05,1,.3],FALL)}
for(const b of['chest','jacket'])death[b]=away(.74,.88,[.05,1,.3],FALL);
// ---- struck: three blows, each leaving it lower and further out of true, then it comes apart for a while
const SLUMP=[0,1,2,3].map(n=>({'head.r':[[0,-5,-10,-18][n],0,[33,42,50,60][n]],'body.r':[[0,-5,-10,-17][n],0,[0,2,-3,4][n]],'waist.p':[0,[0,-.3,-.6,-1][n],0],
 'arm_right.r':[[0,4,10,18][n],0,0],'arm_left.r':[[0,3,8,14][n],0,0],'slice0.p':[[1,1.6,2.2,3][n],0,0],'slice1.p':[[-1,-1.6,-2.4,-3.2][n],0,0],'slice2.p':[[-1,-1.4,-2,-2.6][n],0,0]}));
const plus=(a,b)=>a.map((v,i)=>+(v+b[i]).toFixed(3));
/** Idle or walk at a stage: what differs from the whole brother's pose is added to every key. */
const posed=(keys,len,n)=>{const out={...keys};for(const[k,v]of Object.entries(SLUMP[n])){const[b,c]=k.split('.'),d=v.map((x,i)=>x-SLUMP[0][k][i]),ks=out[b]?.[c]??[[0,SLUMP[0][k]],[len,SLUMP[0][k]]];
  out[b]={...out[b],[c]:ks.map(([t,w])=>[t,plus(w,d)])}}return out};
const STRUCK=.5,BREAK=1.2,RETURN=1.5;
const blow=n=>{const o={},go=(k,knock,from=[0,0,0],to=from)=>{const[b,c]=k.split('.');(o[b]??={})[c]=[[0,from],[.06,plus(to,knock)],[.2,plus(to,knock.map(v=>v*.6))],[.34,plus(to,knock.map(v=>v*-.2))],[STRUCK,to]]};
 const s=n==2?-1:1,K={'head.r':[n*5,0,s*(8+n*6)],'body.r':[6+n*3,s*n*4,0],'waist.p':[0,0,.5+n*.5],'arm_right.r':[14+n*8,0,10*n],'arm_left.r':[10+n*6,0,-8*n],'slice0.p':[2+n,0,0],'slice1.p':[-2-n,0,0],'slice2.p':[s*(1+n),0,0]};
 for(const k in K)go(k,K[k],SLUMP[n-1][k],SLUMP[n][k]);go('head.p',[0,0,0],[0,.6,0]);go('root.p',[0,0,.8*n]);for(const d of['right','left'])go('over_threads_'+d+'.r',[14*n,0,6*n]);return o};
const drift=(a,b,from,p,end,len)=>({p:[[0,from],[a,from],[b,plus(from,p)],[len,plus(from,p)]],s:[[0,ONE],[a,ONE],...(end?[[+(b-.1).toFixed(3),end]]:[]),[b,NONE],[len,NONE]]});
// comes apart: the bands run out sideways, the arms slide off, the body closes to a line, your face last
const broken=(()=>{const o=posed(idle,BREAK,3),still=b=>{for(const c in o[b]??{})o[b][c]=[[0,o[b][c][0][1]],[BREAK,o[b][c][0][1]]]};for(const b in o)still(b);
 const at=b=>o[b]?.p?.[0][1]??[0,0,0],go=(b,a,z,p,end=[.02,1,1])=>o[b]={...o[b],...drift(a,z,at(b),p,end,BREAK)};
 go('slice0',.05,.4,[9,0,0],null);go('slice1',.1,.45,[-10,0,0],null);go('slice2',.15,.5,[8,0,0],null);
 go('arm_right',.15,.6,[7,-2,0]);go('arm_left',.25,.7,[-7,-5,0]);go('stump_right',.35,.75,[3,-5,0]);go('stump_left',.4,.8,[-4,-3,0]);
 go('body',.6,1,[3,0,0]);go('head',.75,1.1,[-4,1,0]);return o})();
const gone_={root:{s:[[0,NONE],[1,NONE]]}};
const gather=(a,b,p)=>({p:[[0,p],[a,p],[b,[0,0,0]],[RETURN,[0,0,0]]],s:[[0,NONE],[a,NONE],[+((a+b)/2).toFixed(3),[.05,1,1]],[b,ONE],[RETURN,ONE]]});
const returned={...slices(RETURN),head:{...head(RETURN),s:come(RETURN,1.1,1.4,[.05,1,1]).s},stump_right:gather(.2,.6,[4,-3,0]),stump_left:gather(.3,.7,[-4,-3,0]),
 body:gather(.45,.9,[3,0,0]),arm_right:gather(.7,1.1,[7,0,0]),arm_left:gather(.8,1.2,[-7,0,0])};
for(const d of['right','left'])returned['over_threads_'+d]=gather(.02,.35,[0,-5,0]);
/** Bones that only some stages show: [prefix, first, last]. The same is in the look's line in entity/Bosses. */
export const STAGES=[['over_torn_1_',1],['over_torn_2_',2],['over_torn_3_',3]];
// his rents go and come with the chest they are in, and in death mend with all the rest
for(const n of[1,2,3]){const b='over_torn_'+n+'_chest';for(const A of[vanish,appear,spawn])A[b]=A.over_chest}
for(const b of['1_chest','1_face','1_arm','2_arm','2_chest','3_arm','3_face','3_chest'])death['over_torn_'+b]=gone(.42,.45);
for(const n of[1,2,3])death['over_torn_'+n+'_light']=gone(.42,.45);
for(const A of[vanish,appear,spawn])A.over_torn_1_light=A.over_chest;
export const ANIMS={idle:{length:L,loop:'loop',keys:idle},watched:{length:1,loop:'loop',keys:watched},walk:{length:G,loop:'loop',keys:walk},
 vanish:{length:V,loop:'hold',keys:vanish},appear:{length:A_,loop:'once',keys:appear},gesture:{length:4,loop:'once',keys:gesture},
 spawn:{length:SPAWN,loop:'once',keys:spawn},hurt:{length:HURT,loop:'once',keys:hurt},weak:{length:WEAK,loop:'loop',keys:weak},phase:{length:PHASE,loop:'once',keys:phase},death:{length:DEATH,loop:'hold',keys:slow(death)},
 break:{length:BREAK,loop:'hold',keys:broken},gone:{length:1,loop:'loop',keys:gone_},return:{length:RETURN,loop:'once',keys:returned}};
for(const n of[1,2,3])Object.assign(ANIMS,{['idle_'+n]:{length:L,loop:'loop',keys:posed(idle,L,n)},['walk_'+n]:{length:G,loop:'loop',keys:posed(walk,G,n)},['hurt_'+n]:{length:STRUCK,loop:'once',keys:blow(n)}});

const wide=build(false),slim=build(true);wide.anims=slim.anims=ANIMS;
/** Both passes of him wearing a test skin. */
export function you(which,thin){const m=thin?slim:wide,s=skin(SKINS[which],thin);return[pass(m,false,s,new Uint8ClampedArray(64*64*4),64),pass(m,true,m.tex,m.glow,128)]}

/** The Blockbench file: the skin pass wears a test skin of our own, the rest our layer. */
function blockbench(m){const full=Object.assign(Object.create(Model.prototype),m,{tw:64,th:64}),bb=full.bbmodel(),cs=Object.fromEntries(m.bones.flatMap(b=>b.cubes.map(c=>[c.name,{...c,over:b.name.startsWith('over_')}])));
 for(const e of bb.elements){const c=cs[e.name];e.box_uv=false;delete e.uv_offset;for(const f of Object.keys(e.faces)){const r=c.faces[f];const[x,y,w,h]=r||[0,0,0,0];e.faces[f]={uv:f=='up'?[x+w,y+h,x,y]:f=='down'?[x+w,y,x,y+h]:[x,y,x+w,y+h],texture:r?(c.over?1:0):null}}}
 const tex=(name,px,size,i)=>({...bb.textures[0],name,id:String(i),uuid:bb.textures[0].uuid.slice(0,-1)+i,width:size,height:size,uv_width:64,uv_height:64,source:'data:image/png;base64,'+png(size,size,px).toString('base64')});
 bb.textures=[tex('test_skin.png',skin(SKINS[m==slim?'b':'a'],m==slim),64,0),tex('frater_mirror_overlay.png',m.tex,128,1)];bb.box_uv=false;bb.meta.box_uv=false;return bb}

if(realpathSync(process.argv[1])==fileURLToPath(import.meta.url)){
 for(const m of[wide,slim]){const tex=m.tex,glow=m.glow;const g=Object.assign(Object.create(Model.prototype),m,{bbmodel:()=>blockbench(m)});ship(g,{texture:false,anims:m==wide})}
 const A=new URL('../../src/main/resources/assets/slop_bosses/textures/entity/',import.meta.url).pathname;
 put(A+'frater_mirror_overlay.png',png(128,128,wide.tex));put(A+'frater_mirror_overlay_glowmask.png',png(128,128,wide.glow));
 console.log('mirror',wide.bones.flatMap(b=>b.cubes).length,'boxes')}
