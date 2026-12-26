// Pictures of Celophane: node celophane_sheet.mjs <out folder> [sides night face player hands weak strike portal strips arm doom]
// The cracks drawn in these pictures are stand-ins: the sky effects draw the real ones.
import M from'./celophane.mjs';
import{damage}from'./celophane_doom.mjs';
import A,{CRACK}from'./celophane_arm.mjs';
import{Cel,scene,text,save,blit,player,unit,cross,add,mul}from'./celophane_lib.mjs';
const OUT=process.argv[2]+'/celophane_',want=process.argv.slice(3),P=player(),DAY={bg:[92,98,108],floor:[70,72,70]},NIGHT={dark:1,bg:[12,12,24],floor:[9,9,13],stars:700};
const on=n=>!want.length||want.includes(n);
export function where(bone,anim,t,m=M){const b=m.bones.find(q=>q.name==bone);m.pose=anim?m.sample(anim,t):null;const X=m.matrix(b),v=b.pivot;m.pose=null;return[0,1,2].map(i=>X[i*4]*v[0]+X[i*4+1]*v[1]+X[i*4+2]*v[2]+X[i*4+3])}
function panel(W,H,label,items,o){const b=new Uint8ClampedArray(W*H*4);scene(b,W,H,items,{base:H-40,...o});if(label)text(b,W,label,W/2,H-24,3);return b}
function close(W,H,label,pt,scale,{yaw=180,anim,t=0,items=[],m=M,...o}={}){const a=yaw*Math.PI/180,x=Math.cos(a)*pt[0]+Math.sin(a)*pt[2],z=-Math.sin(a)*pt[0]+Math.cos(a)*pt[2],p=(o.pitch||0)*Math.PI/180,y=Math.cos(p)*pt[1]-Math.sin(p)*z;
 return panel(W,H,label,[{m,anim,t},...items],{yaw,pitch:0,scale,cx:W/2-x*scale,base:H/2+y*scale,bg:DAY.bg,floor:DAY.floor,...o})}
function grid(file,W,H,cols,parts){const rows=Math.ceil(parts.length/cols),o=new Uint8ClampedArray(W*cols*H*rows*4);parts.forEach((p,i)=>blit(o,W*cols,p,W,i%cols*W,Math.floor(i/cols)*H));save(OUT+file,W*cols,H*rows,o)}
/** A jagged ring of light where a crack in the sky would be, facing along n. */
function crack(at,n,h=60,w=34){const c=new Cel('crack',64,64,1);c.bone('root',null,[0,0,0]);const white=()=>()=>[236,240,255,1];
 const u=unit(cross([0,1,0],n)),pts=[...Array(14)].map((_,i)=>{const a=i/14*2*Math.PI,r=i%2?1:.72;return add(at,add(mul(u,Math.sin(a)*w*r),[0,Math.cos(a)*h*r,0]))});
 pts.forEach((p,i)=>{const q=pts[(i+1)%14],v=q.map((x,k)=>x-p[k]),l=Math.hypot(...v),mid=p.map((x,k)=>(x+q[k])/2);
  c.box('root',[mid[0]-1,mid[1]-l/2,mid[2]-1],[2,l,2],white,{d:1,rot:[Math.asin(v[2]/l)*180/Math.PI,0,Math.atan2(-v[0],v[1])*180/Math.PI]})});
 // already in pixels
 for(const b of c.bones)for(const x of b.cubes){x.size=x.size.map(Math.round);x.d=3}return c.pack()}
const SIDES=[[215,'THREE QUARTER'],[180,'FRONT'],[270,'SIDE'],[0,'BACK']];
for(const[name,o]of[['sides',DAY],['night',NIGHT]])if(on(name))grid(name+'.png',800,800,4,SIDES.map(([yaw,l])=>panel(800,800,l,[{m:M,anim:'idle',t:1},{m:P,x:-330}],{yaw,pitch:5,scale:.95,...o})));
if(on('face')){const c=add(where('muzzle','idle',1),[0,12,0]),f=(l,o)=>close(800,900,l,c,7,{anim:'idle',t:1,...o});
 grid('face.png',800,900,4,[f('FACE'),f('THREE QUARTER',{yaw:215}),f('SIDE',{yaw:270}),f('AT NIGHT',NIGHT),f('SHE NOTICES YOU',{t:9.5}),f('OPENING',{anim:'face_open',t:1.4}),f('OPEN',{anim:'face_open',t:2.5}),close(800,900,'EYES CLOSED, FAREWELL',where('muzzle','farewell',3),7,{anim:'farewell',t:3})])}
if(on('hands')){const mid=n=>{const h=where('hand_'+n,'idle',1),t=where('finger2_'+n+'_mid','idle',1);return h.map((v,i)=>(v+t[i])/2)};
 const only=n=>({hide:b=>!new RegExp(`^(hand|finger\\d|thumb|fore\\d|knuckles)_${n}(_|$)`).test(b)});
 const part=(n,l,o)=>close(700,700,l,mid(n),9,{anim:'idle',t:1,...only(n),...o});
 const flat=n=>{const b=new Uint8ClampedArray(700*700*4),w=where('hand_'+n,'rest_'+n,0,A);scene(b,700,700,[{m:A,anim:'rest_'+n,t:0}],{yaw:0,pitch:90,scale:4.6,cx:350-w[0]*4.6,base:350-(w[2]-30)*4.6,bg:DAY.floor,floor:DAY.floor});text(b,700,n.toUpperCase()+' ARM THROUGH THE SKY, FROM ABOVE',350,676,2);return b};
 grid('hands.png',700,700,3,[part('left','HER LEFT, IDLE',{yaw:215}),part('left','HER LEFT, FRONT'),flat('left'),part('right','HER RIGHT, IDLE',{yaw:145,pitch:40}),part('right','HER RIGHT, FROM ABOVE',{pitch:70}),flat('right')])}
if(on('player')){const a=panel(900,900,'NEXT TO A PLAYER, 40 BLOCKS TO THE CROWN',[{m:M,anim:'idle',t:1},{m:P,x:-220,z:-20}],{yaw:180,pitch:0,scale:1.15,...DAY});
 const face=where('muzzle','idle',9.5),b=new Uint8ClampedArray(900*900*4);scene(b,900,900,[{m:M,anim:'idle',t:9.5}],{cam:{eye:[0,25.9,-400],at:[0,face[1]-110,0],fov:70},...NIGHT});text(b,900,'FROM A PLAYER 25 BLOCKS IN FRONT',450,876,3);grid('player.png',900,900,2,[a,b])}
if(on('weak')){const face=where('muzzle','weak',0),hand=where('finger2_right','weak',0),pl={m:P,x:hand[0]+26,z:hand[2]-10},W=(l,items,o)=>panel(1200,800,l,[{m:M,anim:'weak',t:0},...items],o);
 const eye=(l,e,at)=>{const b=new Uint8ClampedArray(1200*800*4);scene(b,1200,800,[{m:M,anim:'weak',t:0},pl],{cam:{eye:e,at,fov:70},bg:[30,24,42],floor:[120,122,92]});text(b,1200,l,600,776,3);return b};
 const top=()=>{const b=new Uint8ClampedArray(1200*800*4);scene(b,1200,800,[{m:M,anim:'weak',t:0},pl],{yaw:180,pitch:89,scale:1.25,cx:600,base:400,bg:[120,122,92],floor:[120,122,92]});
  // 30 blocks, for measure
  for(let x=600-300;x<600+300;x++)for(let k=0;k<3;k++)b.set([255,255,255,255],((30+k)*1200+x)*4);text(b,1200,'30 BLOCKS',600,42,3);text(b,1200,'FROM ABOVE',600,776,3);return b};
 grid('weak.png',1200,800,2,[W('THE WEAK STATE, FRONT',[pl],{yaw:180,pitch:8,scale:1.6,base:660,...DAY}),W('SIDE',[pl],{yaw:270,pitch:5,scale:1.6,base:660,cx:520,...DAY}),
  W('THREE QUARTER',[pl],{yaw:215,pitch:14,scale:1.6,base:620,...DAY}),top(),eye('AS A PLAYER IN FRONT SEES HER',[0,26,face[2]-260],[0,120,face[2]]),eye('FROM BESIDE HER HAND',[hand[0]+150,26,hand[2]-110],[0,100,face[2]+20])])}
/** A player before her chin with a sword, drawn to the game's measure: 1.9 blocks tall, about 2 blocks away. */
if(on('strike')){const b=M.bones.find(q=>q.name=='face_left');M.pose=M.sample('weak',0);const X=M.matrix(b);let lo=1e9;for(const c of b.cubes)for(let i=0;i<8;i++){const p=c.from.map((v,k)=>v+((i>>k)&1)*c.size[k]);lo=Math.min(lo,X[8]*p[0]+X[9]*p[1]+X[10]*p[2]+X[11])}M.pose=null;
 const sw=new Cel('sword',64,64,1),flat=c=>()=>()=>[...c,0];sw.bone('root',null,[0,0,0]);const box=(f,s,c)=>sw.box('root',f,s,flat(c),{d:3});
 box([-7,19,6],[2,2,6],[96,70,44]);box([-9,17,11],[6,6,2],[120,120,130]);box([-7,18,13],[2,4,24],[222,230,238]);sw.pack();
 const foe=[{m:P,z:lo-25},{m:sw,z:lo-25}],view=(label,o,hide)=>{const b=new Uint8ClampedArray(1000*800*4);scene(b,1000,800,[{m:M,anim:'weak',t:0,...(hide?{hide}:{})},...foe],{bg:DAY.bg,floor:[120,122,92],...o});text(b,1000,label,500,776,3);return b};
 const side=(yaw,scale,z)=>({yaw,pitch:0,scale,cx:500+z*scale,base:690});
 grid('strike.png',1000,800,2,[view('A PLAYER STRIKES HER CHIN - FROM THE FRONT',{cam:{eye:[0,70,lo-160],at:[0,48,lo],fov:60}}),view('FROM THE SIDE - HAIR AND SLEEVES LEFT OUT',side(270,6,lo-8),b=>/^(hair|drape)/.test(b)),
  view('FROM BESIDE THE PLAYER',{cam:{eye:[-130,50,lo-100],at:[0,42,lo+6],fov:62}}),view('THE WHOLE OF HER, FROM THE SIDE',side(270,2,20))])}
/** Her left arm in the crack beside her, and the same arm coming out above a player elsewhere. */
if(on('portal')){const mine=where('crack_left',null,0),n=[mine[0]-where('arm_left',null,0)[0],0,mine[2]-where('arm_left',null,0)[2]],her=crack(mine,n),theirs=crack(CRACK,[0,0,1],34,22);
 const at=[-520,0,-60],both=(l,a,t,at_,u)=>panel(1600,900,l,[{m:M,anim:a,t},{m:her},{m:A,anim:at_,t:u,x:at[0],z:at[2]},{m:theirs,x:at[0],z:at[2]},{m:P,x:at[0]+40,z:at[2]}],{yaw:196,pitch:8,scale:1.05,cx:600,base:820,...DAY});
 grid('portal.png',1600,900,2,[both('SHE PUTS HER LEFT ARM IN - IT COMES OUT ABOVE THE PLAYER','arm_in_left',1.9,'out_left',.8),both('STRIKE','arm_held_left',0,'strike_left',1.1),
  both('IT LIES THERE FOR 2 S AND CAN BE CUT','arm_held_left',0,'rest_left',.5),both('SHE TAKES IT BACK','arm_out_left',.5,'back_left',.6)])}
if(on('strips')){const strip=(name,times,o={},items=[])=>grid('strip_'+name+'.png',600,720,4,times.map(t=>panel(600,720,name.toUpperCase().replaceAll('_',' ')+' '+t+' S',[{m:M,anim:name,t},...items],{yaw:200,pitch:6,scale:.86,...DAY,...o})));
 strip('idle',[0,2,4,6,8,9.5,12,14]);strip('walk',[0,2,4,6],{yaw:180});
 const pl={m:P,x:120,z:-190};
 strip('weak_start',[0,.6,.9,1.2,1.5,1.8,2.1,2.5],{scale:.9,base:600},[pl]);strip('weak',[0,1,2,3],{yaw:215,scale:1.5,base:580},[pl]);strip('weak_end',[0,.5,.9,1.2,1.5,1.8,2.1,2.5],{scale:.9,base:600},[pl]);
 for(const n of['left','right']){const c=where('crack_'+n,null,0),o={yaw:180,pitch:4},r=[c[0]-where('arm_'+n,null,0)[0],0,c[2]-where('arm_'+n,null,0)[2]],ring={m:crack(c,r)};
  strip('arm_in_'+n,[0,.7,1.05,1.4,1.65,1.9,2.2,2.6],o,[ring]);strip('arm_held_'+n,[0,1,2,3],o,[ring]);strip('arm_out_'+n,[0,.4,.7,.95,1.3,1.7,2.1,2.6],o,[ring])}
 for(const n of['left','right'])for(const[part,times]of[['wave',[0,.4,.8,1.2,1.35,1.5]],['reach',[.4,.8,1.2,1.35,1.5]],['lift',[.2,.45,.65,.8]],['again',[.2,.45,.65,.8]],['down',[.3,.7,1.2,1.6,2.1]],['upbeat',[.4,.8,1.2,1.35,1.5]],['rise',[.2,.45,.65,.8]],['inward',[.2,.45,.65,.8]],['outward',[.2,.45,.65,.8]],['last_*_out',[.2,.45,.65,.8]],['last_*_in',[.2,.45,.65,.8]],['fade',[.3,.7,1.2,1.8,2.4,3]]])strip('lightning_'+(part.includes('*')?part.replace('*',n):part+'_'+n),times,{yaw:n=='left'?200:160});
 M.anims.lightning_over_held={length:.8,loop:'once',keys:{...M.anims.arm_held_left.keys,...M.anims.lightning_lift_right.keys}};
 strip('lightning_over_held',[0,.3,.55,.8],{yaw:180},[{m:crack(where('crack_left',null,0),[where('crack_left',null,0)[0]-where('arm_left',null,0)[0],0,where('crack_left',null,0)[2]-where('arm_left',null,0)[2]])}]);
 strip('spawn',[0,.4,.8,1.2,1.5,1.8,2.2,2.5],{scale:.55,base:670});
 // as the game plays it: over the bow
 M.anims.weak_hurt_over_weak={length:.9,loop:'once',keys:{...M.anims.weak.keys,...M.anims.weak_hurt.keys}};
 strip('weak_hurt_over_weak',[0,.1,.3,.9],{yaw:200,scale:2.2,base:520});
 strip('beam_charge',[0,.6,1.1,1.5,1.9,2.4,3,5],{yaw:195});strip('beam_fire',[0,.25,.5,.75],{yaw:215});strip('beam_end',[0,.8,1.6,2.8],{yaw:195});
 strip('hurt',[0,.1,.35,.9],{yaw:180});strip('phase',[0,1,1.6,2.1,2.4,2.8,3.6,4.5],{yaw:185});
 strip('farewell',[0,.8,1.6,2.4,3,3.6,4.3,5],{yaw:200});strip('death',[0,.15,.25,.35,.45,.55,.62,.66,.72,.78,.85,.9],{yaw:180,bg:[24,18,36],floor:[14,12,20]});
 for(const[name,times]of[['face_open',[0,.8,1.6,2.5]],['beam_charge_face',[1,1.6,2.2,3]],['hurt_face',[0,.15,.4,.9]],['farewell_face',[0,2,3,5]]]){const a=name.replace('_face','');
  grid('strip_'+name+'.png',600,720,4,times.map(t=>close(600,720,a.toUpperCase().replaceAll('_',' ')+' '+t+' S',add(where('muzzle',a,t),[0,8,0]),5.5,{anim:a,t})))}}
if(on('arm')){const ring=crack(CRACK,[0,0,1],34,22);
 for(const[name,times]of[['out',[0,.5,1,1.6]],['strike',[0,.6,1.2,1.45]],['rest',[0,.5,1,1.5]],['fist',[0,.95,1.5,2.7]],['back',[0,.55,1,1.4]]])for(const n of['left','right'])
  grid(`arm_${name}_${n}.png`,600,500,4,times.map(t=>panel(600,500,(name+' '+n+' '+t+' S').toUpperCase(),[{m:A,anim:name+'_'+n,t},{m:ring},{m:P,x:n=='left'?-40:40,z:-10}],{yaw:n=='left'?245:115,pitch:14,scale:2.5,cx:300,base:390,...DAY})))}
if(on('doom')){const hurt=(side,h)=>{const d=damage(side,h);return{show:d.show,off:d.hide}},both=(l,r)=>{const a=hurt('left',l),b=hurt('right',r);return{show:[...a.show,...b.show],off:[...a.off,...b.off]}};
 const front=(l,anim,t,o={},w=900,h=900)=>panel(w,h,l,[{m:M,anim,t},{m:P,x:-240}],{yaw:180,pitch:0,scale:.9,base:860,...DAY,...o});
 // a player on the ground, 40 blocks in front of her, looking up at her hands
 const eye=(l,anim,t,ex,o={})=>{const b=new Uint8ClampedArray(900*900*4);scene(b,900,900,[{m:M,anim,t}],{cam:{eye:[ex*16,25.9,-640],at:[0,400,0],fov:70},bg:[30,24,42],floor:[60,58,54],...o});text(b,900,l,450,876,3);return b};
 grid('doom.png',900,900,3,[front('DOOM - BOTH HANDS','doom',1),front('THREE QUARTER','doom',1,{yaw:215}),eye('FROM THE GROUND, 40 BLOCKS IN FRONT','doom',1,0),
  eye('FROM 25 BLOCKS TO ONE SIDE','doom',1,25),front('LEFT HAND SHOT DOWN','doom_limp_left',1,both(5,0)),front('RIGHT HAND SHOT DOWN','doom_limp_right',1,both(0,5)),
  eye('LEFT DOWN, FROM THE GROUND','doom_limp_left',1,0,both(5,0)),front('THE BEAM WITH ONE HAND DOWN','doom_limp_left_beam_fire',.25,both(5,0)),front('BOTH DOWN: SHE IS IN THE BOW','doom_broken',2.5,{...both(5,5),base:700,pitch:8})]);
 for(const n of['left','right']){const c=where('hand_'+n,'doom',1),tip=where('finger2_'+n,'doom',1),mid=c.map((v,i)=>v+(tip[i]-v)*.5),arm=where('fore3_'+n,'doom',1),at_=mid.map((v,i)=>v*.75+arm[i]*.25);
  grid(`damage_${n}.png`,600,700,6,[0,1,2,3,4,5].map(h=>close(600,700,h?h+(h>1?' HITS':' HIT'):'WHOLE',at_,5.5,{anim:'doom',t:1,bg:[52,46,70],hide:b=>!new RegExp(`(_${n})(_|$)|^mote_none`).test(b),...hurt(n,h)})))}
 const strip=(name,times,o={})=>grid('strip_'+name+'.png',600,720,4,times.map(t=>panel(600,720,name.toUpperCase().replaceAll('_',' ')+' '+t+' S',[{m:M,anim:name,t}],{yaw:195,pitch:4,scale:.82,base:690,...DAY,...o})));
 strip('doom_start',[0,.5,1,1.5,1.9,2.3,2.7,3]);strip('doom',[0,1,2,3]);strip('doom_limp_left',[0,1,2,3],both(5,0));strip('doom_limp_right',[0,1,2,3],both(0,5));
 for(const n of['left','right']){const o=n=='left'?'right':'left',b=(l,r)=>n=='left'?both(l,r):both(r,l);strip('doom_hit_'+n,[0,.15,.3,.8],b(1,0));strip('doom_last_hit_'+n,[0,.15,.3,.8],b(1,5));
  strip('doom_down_'+n,[0,.12,.4,.6,.8,1,1.4,2.2],b(4,0));strip('doom_broken_'+n,[0,.12,.4,.7,1,1.4,1.9,2.5],b(4,5))}
 strip('doom_broken',[0,.12,.4,.7,1,1.4,1.9,2.5],both(4,4));
 strip('doom_beam_charge',[0,1,2,6]);strip('doom_limp_left_beam_charge',[0,1,2,3],both(5,0));strip('doom_limp_right_beam_fire',[0,.25,.5,.75],both(0,5));strip('doom_limp_left_beam_end',[0,.8,1.6,2.8],both(5,0))}
