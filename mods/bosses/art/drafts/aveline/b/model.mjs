// Aveline, concept B: the Burnt Champion. build(stage) gives the draft model of stage 1, 2 or 3 (issue #505).
// 16 units are one block; she faces -Z, +X is her right. The main bones of aveline.mjs keep their names and nearly
// their places; the whole figure is then drawn 1.2 times larger by the bone `size`.
import{FACES}from'../../../../../mob-affixes/art/scripts/lib.mjs';import{Fine}from'../../../scripts/aveline_lib.mjs';
import*as P from'./paint.mjs';const{steel,quilt,leather,pale,growth,horn,hollow,strands,cloth,cl,mix,sh,wob,TEAL,EMBER,SOOT,SKIN}=P;
export const SIZE=1.2;
// ---- her face, four texels to the unit, drawn as one sees it (left is her right). Calm: the lids rest on the iris.
const ART=['','','','','','','','',
 '...bbbb......bbbb...',
 '..b....b....b....b..',
 '...eeee......eeee...',
 '..LLLLL......LLLLL..',
 '.L.wTtw......wtTw.L.',
 '...wtqw......wtqw...',
 '....uuu......uuu....',
 '.........n..........',
 '..rr.....n......rr..',
 '..rrr....n.....rrr..',
 '........nhho........',
 '.........oo.........',
 '....................',
 '.......dMMMMd.......',
 '........mmmm........',
 '.........ss.........','',''];
const KEY={'.':SKIN,s:[214,188,184],u:[212,182,186],n:[216,190,184],o:[176,140,140],b:[104,124,132],e:[212,182,180],L:[48,34,46],w:[240,240,238],q:[214,255,248],t:[84,206,194],T:[30,96,106],
 r:[236,198,192],d:[196,150,152],M:[154,84,92],m:[206,136,136],h:[240,214,206]};
const at3=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(...p,f)}};
// cracks on her left cheek, as in fired clay: only at the rim of the face
const LINE=[[19,12],[18,13],[18,14],[17,15],[17,16],[16,17],[16,18],[17,18],[18,19]],FCR=[[],[],LINE,[...LINE,[15,19],[15,20],[14,21],[14,22],[18,20],[18,21],[17,4],[17,5],[16,6],[16,7],[18,7],[1,17],[2,18],[2,19],[1,20]]];
const face=stage=>at3((X,Y,Z,f)=>{const col=cl(Math.floor((2.5-X)*4),0,19),row=cl(Math.floor((46-Y)*4),0,25),ch=f=='north'?ART[row]?.[col]||'.':'.';let c=KEY[ch],g=0;
 if(f=='north'&&FCR[stage].some(([a,b])=>a==col&&b==row))return row<16||row>18||col<9?[58,44,54,0]:[...TEAL,.9];
 if(ch=='q')g=.9;else if(ch=='t')g=.7;else if(ch=='T'&&stage==3){c=[50,170,160];g=.6}else if(ch=='.'){const side=Math.abs(col-9.5);c=sh(c,(row<7?.9:1)*(side>8.5?.84:side>7.5?.93:1)*(row>23?.88:1)*(col<9?1.015:.985))}
 if(f=='east'||f=='west')c=sh(c,.92);if(f=='down')c=sh(c,.8);return[...c,g]});

export function build(stage){
const m=new Fine('aveline_b_'+stage,1024,256,505+stage);m.stage=3;
const B=(n,p,v,r)=>m.bone(n,p,v,r),bone=n=>m.bones.find(b=>b.name==n),C=(b,f,s,mat,o)=>m.cube(b,f,s,mat,o);
const box=(b,x,y,z,s,mat,o)=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,o);           // centred on x and z, standing on y
/** A plate round its own middle, four texels to the unit; the thinnest side is its thickness. */
const plate=(b,mid,s,rot,o={})=>C(b,mid.map((v,i)=>v-s[i]/2),s,o.mat||steel(o),{px:4,rot,pivot:o.pivot||mid});
/** A bar from a to b with its height along it. */
const bar=(b,a,e,t,mat,o={})=>{const d=e.map((v,i)=>v-a[i]),l=Math.hypot(...d),q=a.map((v,i)=>(v+e[i])/2),H=Math.max(.5,Math.round((l+t*.35)*2)/2),T=o.deep||t;
 // painted top is the end e, so horn runs flipped
 C(b,[q[0]-t/2,q[1]-H/2,q[2]-T/2],[t,H,T],mat,{rot:[Math.asin(cl(d[2]/l,-1,1))*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI],...o})};
/** Growth through points, thinning to its end; the last stretch is horn. */
const root=(b,pts,t0,t1,seed=1,tip=true)=>pts.slice(1).forEach((p,i)=>{const n=pts.length-1,t=Math.max(.5,Math.round((t0+(t1-t0)*i/Math.max(1,n-1))*2)/2);bar(b,pts[i],p,t,tip&&i==n-1?horn(.2,1,{flip:true}):growth({seed:seed+i,light:.3,n:i%2?1:2}))});
const s1=stage==1,s2=stage==2,s3=stage==3;

B('size',null,[0,0,0]);B('root','size',[0,0,0]);B('hips','root',[0,24.5,0]);B('waist','hips',[0,27.5,0]);B('chest','waist',[0,31,0]);B('neck','chest',[0,37,0]);B('head_look','neck',[0,40,0]);B('head','head_look',[0,40,0]);
// ---------------------------------------------------------------- body
const q=o=>quilt([68,64,86],{step:4,...o});
if(!s3){
 box('hips',0,23.2,0,[6.5,2.5,4],q());box('hips',0,25.4,0,[5.5,2.5,3.5],q());
 box('waist',0,27,-.05,[4.5,3,3],q());box('waist',0,26.6,-.05,[5.5,1.5,3.75],leather());box('waist',.4,26.4,-2,[1.5,2,.5],pale(1.05),{px:4});box('waist',.4,26.9,-2.2,[.75,1,.25],leather([50,34,32]),{px:4});
 C('waist',[1.6,20.6,-2.3],[1,6.5,.5],leather([120,84,62]),{rot:[-3,0,7],pivot:[2,27,-2]});
 box('chest',0,29.6,-.05,[5,2,3.25],q());box('chest',0,31.2,-.1,[6,2,3.75],q());box('chest',0,33,-.15,[6.5,2,4],q());box('chest',0,34.8,0,[6.5,1.25,3.25],q());
 for(const s of[-1,1])C('chest',[s*2.3-1.75,35,-1.6],[3.5,1.5,3.25],q(),{rot:[0,0,-s*19]});
 // buttons of a closed coat, a little off the middle
 for(let i=0;i<5;i++)C('chest',[-.35,30.3+i*1.15,-2.3+(i<1?.3:0)],[.5,.25,.25],pale(),{px:4});
 // high collar: four boards that open a little toward the chin
 C('neck',[-2,36,-1.9],[4,2.75,.5],q({seed:2}),{rot:[9,0,0],pivot:[0,36,-1.6]});C('neck',[-2.25,36,1.5],[4.5,4,.5],q(),{rot:[-7,0,0],pivot:[0,36,1.7]});
 for(const s of[-1,1])C('neck',[s*2.1-.25,36,-1.75],[.5,3.5,3.5],q(),{rot:[0,0,-s*8],pivot:[s*2,36,0]});
 C('neck',[-2.1,38.55,-2.35],[4.25,.5,.5],leather([112,74,58]),{rot:[9,0,0],pivot:[0,38.5,-2]});
}else{
 // nothing of the coat is left: a burnt core, strands of growth round a light where her heart was
 box('hips',0,23.6,0,[4.5,2,3],growth({seed:3}));box('hips',0,25.2,0,[3.5,2.5,2.5],growth({seed:4}));
 box('waist',0,27,0,[2.5,4,2],growth({seed:5}));bar('waist',[1.6,26,-.6],[2,32,-.8],1,growth({seed:6}));bar('waist',[-1.7,26,.2],[-2.3,32,.2],1.5,growth({seed:7}));
 box('chest',0,31.6,-.3,[2.75,3.25,1.5],hollow,{px:4,rot:[0,0,6]});box('chest',0,34.3,0,[6.5,2,3.25],growth({seed:8,n:2}));for(const s of[-1,1])C('chest',[s*2.4-1.75,35,-1.4],[3.5,1.5,2.75],growth({seed:9+s}),{rot:[0,0,-s*17]});
 for(const s of[-1,1]){bar('chest',[s*3,35,-1.2],[s*3.1,31.8,-1.5],1.5,growth({seed:21+s}));bar('chest',[s*3.1,32,-1.5],[s*1.2,29.8,-1.3],1,growth({seed:24+s}));bar('chest',[s*2.6,34.8,-1.5],[s*1.3,33.4+s*.4,-1.9],1,growth({seed:31+s}));bar('chest',[s*2.8,34,1.4],[s*1.2,30,1.4],1.5,growth({seed:27+s}))}
 // one rag of the collar, still buttoned
 C('neck',[-2.1,36,-1.7],[4,2.5,.5],q({hem:.18}),{rot:[8,0,3],pivot:[0,36,-1.6]});C('neck',[-2,36,1.2],[4,3.5,.5],growth({seed:12}),{rot:[-7,0,0],pivot:[0,36,1.4]});root('neck',[[-1.8,36,.6],[-3,38.6,1],[-4.6,40.4,1.6],[-4.8,42.6,2]],1.5,.5,40);
}
box('neck',0,35.8,0,[2,4.6,2],(f,w,h)=>(x,y)=>s3&&y>h*.45?[...sh([52,45,58],1+.2*(x%2)),0]:[...sh(SKIN,.72+.12*(y/h)),0]);
// ---------------------------------------------------------------- head
for(const[w,y,h,z]of[[5,42.75,2.75,-2.5],[5,41.5,1.5,-2.5],[4.5,40.5,1.25,-2.5],[3.75,39.75,1,-2.5],[2.75,39.25,.75,-2.45],[1.75,39,.5,-2.4]])C('head',[-w/2,y,z],[w,h,3],face(stage),{px:4});
C('head',[-.25,41.35,-2.75],[.5,1.1,.5],at3((X,Y)=>[...sh(SKIN,Y<41.55?.86:1.02),0]),{px:4,rot:[-10,0,0],pivot:[0,42.4,-2.5]});
const H=(x,y,z,s,o={},r)=>box('head',x,y,z,s,strands({seed:Math.round(x*3+y+20),...o}),{px:2,...r});
H(0,41,1.6,[5.5,4.5,3.5]);H(0,40,2,[4.5,2,3]);H(0,45.2,.2,[5,1,5]);H(0,46,.5,[4,.75,3.75],{k:.08});H(0,44.8,2.2,[5,1.5,3.25]);
for(const s of[-1,1]){H(s*2.65,41.5,.2,[.75,4,2.5]);C('head',[s*2.45-.25,41.4,-1.1],[.5,1.25,.75],(f,w,h)=>(x,y)=>[...sh(SKIN,.88+.06*(y%2)),0],{px:4,name:'ear'})}
// parted fringe: two lifts of hair that leave the hairline and the brow open
for(const s of[-1,1]){C('head',[s>0?.25:-2.85,43.5,-2.95],[2.75,2.5,.5],strands({seed:4+s,fray:.7}),{px:4,rot:[0,0,s*17],pivot:[s*.3,45.9,-2.7]});
 C('head',[s*2.6-.6,34.5+(s>0?1.5:0),-2.6],[1.25,10.5-(s>0?1.5:0),.75],strands({seed:8+s,fray:.45,to:.95}),{px:4,rot:[-3,0,s*4],pivot:[s*2.5,45,-2.4],name:'lock'});
 C('head',[s*2.95-.35,37.5,-1.6],[.75,7.5,1.75],strands({seed:12+s,fray:.5}),{px:2,rot:[0,0,s*4],pivot:[s*2.8,45,-1],name:'lock'})}
// ---- the victor's circlet: leaves of the ash tree in pale steel, standing; on her left they are broken
const CB=(x,z,ang,h,w,lean,o={})=>C('head',[x-w/2,45.6,z-.25],[w,h,.25],steel({shape:'spire',ash:o.ash??0,n:o.n??0,seed:Math.round(h*7+ang),k:1.08,from:o.from||'up'}),{px:4,rot:[lean,ang,o.roll||0],pivot:[x,45.8,z],name:'circlet'});
const band=o=>steel({n:0,ash:.02,k:1.12,band:false,...o});
C('head',[-2.9,45,-3.05],[5.75,1,.5],band({seed:3}),{px:4,rot:[4,0,0],name:'circlet'});C('head',[2.65,45,-2.9],[.5,1,4.5],band({seed:4}),{px:4,name:'circlet'});C('head',[-3.15,45,-2.9],[.5,1,2.25],band({seed:5,ash:.5,from:'left'}),{px:4,name:'circlet'});
CB(0,-3,0,5.5,1.75,8);CB(1.6,-2.95,-9,4.25,1.5,9,{roll:-9});CB(2.85,-2,-58,3.75,1.5,8,{roll:-14});CB(3,0,-90,3,1.5,0,{roll:-18});
CB(-1.6,-2.95,9,s1?3.5:2,1.5,9,{roll:9,ash:s1?.3:.6,n:1});CB(-2.85,-1.9,58,1.5,1.25,8,{roll:14,ash:.6,n:1});
// ---- her hair is bound high at the back and falls like the plume of a helmet
B('plume_1','head',[0,46,2.8]);
if(!s3)box('plume_1',0,45.6,3,[2.75,1.5,2.5],leather([142,50,56]));
{const L=s3?[5,7,8,8,8,7]:[5,6,7,7,7,6],W=s3?[2.5,3.5,4.5,4.5,4,3]:[3,4,4.5,4.5,4,3],T=L.reduce((a,b)=>a+b);let y=46,d=0;L.forEach((l,i)=>{const n='plume_'+(i+1);if(i)B(n,'plume_'+i,[0,y,2.8]);const o=k=>strands({seed:i+k*3+3,from:d/T,to:(d+l)/T,fray:i==L.length-1?.95:i>2?(s3?.3:.12):0,dark:s3?.35:s2?.2:0,k:k?-.1:.04}),e=i?1:0;
  C(n,[-W[i]/2,y-l-.5,2.8-.75],[W[i],l+.5+e,1.5],o(0),{inflate:i%2*.06});C(n,[-W[i]/2+.6,y-l-1.5,2.8-1.5],[W[i]-1.2,l+1+e,3],o(1),{inflate:.02+i%2*.05});y-=l;d+=l})}
if(s2||s3){C('head',[-4.1,33,-2.2],[1.5,12.5,1],strands({seed:31,fray:.6,dark:.45}),{rot:[-6,0,-5],pivot:[-3,45,-2],name:'lock'})}

// ---------------------------------------------------------------- arms
for(const[side,s]of[['right',1],['left',-1]]){const x=4.1*s,L=s<0&&!s1,yF=L?28:29,yH=L?17.5:21.5;
 B('arm_'+side,'chest',[x,35.25,0]);B('forearm_'+side,'arm_'+side,[x,yF,0]);B('hand_'+side,'forearm_'+side,[x,yH,0]);B('grip_'+side,'hand_'+side,[x,yH-2.2,0]);
 if(L){// the claw arm: three strands of growth wound into one, swelling toward the wrist
  const g=(b,...a)=>root(b,...a);
  if(s2){box('arm_left',x,33,0,[4,4,4],growth({seed:61,n:3}),{rot:[0,20,-10]});box('arm_left',x-.2,28.5,0,[3.5,5.5,3.5],growth({seed:62,n:2,light:.4}),{rot:[0,-15,5]})}
  else{box('arm_left',x,32.5,0,[3,4.5,3],growth({seed:61,n:3}),{rot:[0,20,-10]});box('arm_left',x-.2,28,0,[2.5,5.5,2.5],growth({seed:62,n:2}),{rot:[0,-15,5]})}
  box('forearm_left',x,24.5,0,[4,4.5,4],growth({seed:63,n:3,light:.4}),{rot:[0,25,6]});box('forearm_left',x-.4,20.5,0,[5,5,4.5],growth({seed:64,n:4,light:.4}),{rot:[0,-12,-5]});box('forearm_left',x,17.5,0,[4.5,3.5,4],growth({seed:65,n:2}));
  g('forearm_left',[[x-1.5,27,1],[x-3.4,24,2],[x-3,19.5,2.4]],1.5,1.5,66,false);g('forearm_left',[[x-1.6,24,.8],[x-4.6,26,2],[x-6,30,3.4]],2,.5,67);g('forearm_left',[[x-2,20.5,1],[x-5,21.4,2],[x-7.4,24.6,3]],1.5,.5,68);
  g('arm_left',[[x-1,34.5,.6],[x-3.6,37.5,1.6],[x-4,41.5,2.4],[x-6.4,45,3.2]],2.5,.5,69);g('arm_left',[[x-.4,35,-.6],[x-1.4,38.6,-.4],[x-.8,42,.4]],1.5,.5,72);g('arm_left',[[x-1.6,32,1],[x-5,33.4,2],[x-7.4,36.6,3]],1.5,.5,75);
  // splinters of her great shoulder plate, grown fast in the bark
  plate('forearm_left',[x-2.3,22,-1.2],[.75,5,3.5],[8,24,-10],{seed:71,ash:.62,shape:'shard',n:2});plate('arm_left',[x-1.9,31.5,-1],[.75,4,3.25],[-8,16,-14],{seed:73,ash:.6,shape:'shard',n:2});
  // palm and four crooked fingers and a thumb, each on bones of its own
  box('hand_left',x,13.8,0,[5.5,4.5,3],growth({seed:80,n:3,light:.4}));
  [[2.1,-1,5,5,.1],[.6,-1.3,6.5,6,0],[-1.1,-1.2,6,6,-.12],[-2.7,-.8,5,5,-.3]].forEach(([dx,z,a,b,o],i)=>{const n='claw_'+(i+1);B(n+'a','hand_left',[x+dx,14.2,z]);bar(n+'a',[x+dx,14.6,z],[x+dx+o*a,14.2-a,z],2,growth({seed:81+i,light:.4}));
   B(n+'b',n+'a',[x+dx+o*a,14.2-a,z]);bar(n+'b',[x+dx+o*a+o*b*.4,14.2-a-b*.6,z],[x+dx+o*a,14.6-a,z],1.75,horn(.7,.05,{flip:false}));bar(n+'b',[x+dx+o*a+o*b*.1,14.2-a-b*1.25,z+.9],[x+dx+o*a+o*b*.4,14.6-a-b*.6,z],1,horn(1,.6));bar(n+'b',[x+dx+o*a-o*b*.2,14.2-a-b*1.6,z+1.8],[x+dx+o*a+o*b*.1,14.5-a-b*1.25,z+.9],.5,horn(1,.9));C(n+'b',[x+dx+o*a-1.05,13.3-a,z-1.15],[2,1.75,2.25],growth({seed:91+i}))});
  B('claw_5a','hand_left',[x+2.4,16,-1]);bar('claw_5a',[x+2.2,16.4,-1],[x+4.6,13,-2],1.5,growth({seed:99}));B('claw_5b','claw_5a',[x+4.6,13,-2]);bar('claw_5b',[x+4.2,8.8,-3],[x+4.6,13.2,-2],1,horn(1,.05));
  continue}
 if(!s3||s<0){box('arm_'+side,x,32.6,0,[3,3.5,3.25],q({across:true}));box('arm_'+side,x,28.6,0,[2.5,4.5,2.75],q({across:true}));
  box('forearm_'+side,x,24.5,0,[2.25,5,2.5],q({across:true}));box('forearm_'+side,x,21.3,0,[2,3.5,2],q({across:true}))}
 else{box('arm_right',x,32,0,[2.5,4,2.5],growth({seed:41,n:2}));box('arm_right',x,28.5,0,[2,4,2],growth({seed:42}));box('forearm_right',x,25,0,[2,4.5,2],growth({seed:43,n:2}),{rot:[0,20,3]});box('forearm_right',x,21,0,[1.5,4.5,1.5],growth({seed:44}));root('forearm_right',[[x+.6,28,1],[x+1.6,30.6,2.4],[x+1.4,33,3.4]],1,.5,45)}
 // hand: a palm and four fingers in two joints
 const y=yH,g=s3?horn(.1,.5):pale(.98),f2=s3?horn(.5,1):pale(1.02);
 C('hand_'+side,[x+(s>0?.5:-1.25),y-3.3,-1.1],[.75,3.5,2.25],g,{px:4});B('f1_'+side,'hand_'+side,[x+s*.9,y-3.1,0]);B('f2_'+side,'f1_'+side,[x-s*1,y-3.1,0]);
 for(let i=0;i<4;i++){const z=-1.1+i*.56,l=[.1,.5,.4,-.3][i]+(s3?1.6:0);C('f1_'+side,[x-1,y-3.5,z],[2,.5,.5],g,{px:4});C('f2_'+side,[x-s*1.1-.25,y-3.4,z],[.5,2+l,.5],s3?horn(.4,1,{flip:true}):f2,{px:4})}
 B('thumb_'+side,'hand_'+side,[x+s*.9,y-.9,-.75]);C('thumb_'+side,[x-1,y-1.3,-1.45],[2,.5,.5],g,{px:4})}

// ---------------------------------------------------------------- armor. Each piece hangs on a bone of its own, so that
// in stage 3 the same pieces can leave her. fire: how far the fire has come.
const vam=(b,x,s,y0,y1,fire,seed)=>{// forearm: a fluted tube of four boards that opens toward the elbow, with a pointed elbow plate
 const h=y0-y1,my=(y0+y1)/2;plate(b,[x+s*1.6,my,0],[.5,h,3.25],[0,0,s*4],{seed,ash:fire,n:2,band:true});plate(b,[x,my+.2,-1.7],[3,h-.4,.5],[-4,0,0],{seed:seed+1,ash:fire,n:1});plate(b,[x,my-.1,1.65],[3,h-.6,.5],[4,0,0],{seed:seed+2,ash:fire});plate(b,[x-s*1.5,my-.3,0],[.5,h-1,3],[0,0,-s*3],{seed:seed+3,ash:fire,n:0});
 plate(b,[x+s*1.9,y0+.9,.5],[.5,4.25,3.75],[-14,0,-s*13],{seed:seed+4,ash:fire*.8,shape:'horn'})};
const cuff=(b,x,s,y,fire,seed)=>{plate(b,[x+s*1.4,y,0],[.5,2.5,3],[0,0,s*12],{seed,ash:fire,shape:'scale'});plate(b,[x,y,-1.45],[2.75,2.25,.5],[-10,0,0],{seed:seed+1,ash:fire,n:0})};
/** Lames that lie round a shoulder like leaves, each a part of an arc: [angle from the top, breadth front to back, length]. */
const shell=(b,x,y,s,R,L,fire,seed,o={})=>L.forEach(([a,d,l,th=.5,...e],i)=>{const t=a*Math.PI/180,r=R-i*.12;plate(b,[x+s*r*Math.sin(t),y+r*Math.cos(t),0],[th,l,d],[0,0,s*(90-a)],{seed:seed+i,ash:fire*(.5+.35*i),shape:i==0?'full':'scale',n:i%2,...(o[i]||{})})});
const small=(b,x,s,y,fire)=>{// the lighter shoulder, her right
 shell(b,x-s*.2,y-1.6,s,3.7,[[14,4.5,3.4],[52,5.25,3.6],[88,5,3.75],[104,4.25,3.75]],fire,101,{2:{band:true}});
 for(const z of[-1,1])plate(b,[x+s*.7,y-.5,z*2.55],[4.5,4.75,.5],[-z*9,z*s*12,-s*10],{seed:105+z,ash:fire,shape:'cap',n:z<0?1:0});plate(b,[x-s*1.5,y+2.6,.1],[.5,2.75,4],[0,0,-s*14],{seed:109,ash:fire,shape:'wall',from:'up',n:0})};
const great=(b,x,s,y,fire,lift=0)=>{// the great guard of the tilt on her left: a wall beside the neck over a broad shell
 const q=x+s*lift;shell(b,q-s*.1,y-2,s,4.7+lift*.6,[[8,5.75,3.75],[57,7.25,6.25],[97,6.5,5],[106,5,5.5]],fire,111,{1:{sign:true,ash:fire*.3,n:0},2:{band:true},3:{shape:'point'}});
 for(const z of[-1,1])plate(b,[q+s*1.2,y-.9,z*(3.2+lift*.5)],[6,6.5,.5],[-z*9,z*s*13,-s*12],{seed:117+z,ash:fire*.9,shape:'cap',n:1});
 plate(b,[q-s*1.0,y+4.6+lift*2,.2],[.5,6.5,6],[-2,s*7,-s*15],{seed:121,ash:fire*.8,shape:'wall',from:'up',band:false,n:1});plate(b,[q-s*.2,y+3.3+lift*2,-2.7],[2.75,4,.5],[-8,-s*34,-s*14],{seed:122,ash:fire,shape:'wall',from:'up',n:0})};
const TAS=[// hip plates: [bone name, x, z, turn round her, width, length, how far it stands out, fire]
 ['front_r',1.9,-2.3,-16,4,11,17],['side_r',3.35,-.4,-72,5,12.5,21],['back_r',2.3,2.1,-150,4.5,11,17],['front_l',-1.9,-2.3,18,4,9.5,17],['side_l',-3.35,-.4,74,5,11.5,21],['back_l',-2.3,2.1,150,4,9,17]];
const tasset=(b,[,x,z,a,w,l,out],fire,seed)=>{// a leaf under a leaf
 const o={rot:[out,a,0],pivot:[x,25.6,z],px:4};C(b,[x-w/2,25.8-l*.55,z-.25],[w,l*.55,.5],steel({seed,ash:fire*.4,shape:'scale',n:0,band:true}),o);C(b,[x-w/2+.35,25.8-l,z+.1],[w-.7,l*.62,.5],steel({seed:seed+1,ash:fire*1.25,shape:'leaf',n:1}),{...o,rot:[out+3,a,0]})};
const greave=(b,x,s,fire,seed)=>{plate(b,[x,8,-1.6],[3,9,.5],[-4,0,0],{seed,ash:fire,n:1,shape:'taper'});plate(b,[x+s*1.35,8,0],[.5,8.5,3],[0,0,-s*4],{shape:'taper',seed:seed+1,ash:fire*1.1,n:1});plate(b,[x-s*1.35,8,0],[.5,8.5,3],[0,0,s*4],{shape:'taper',seed:seed+2,ash:fire,n:0});plate(b,[x,8.4,1.5],[2.75,8,.5],[4,0,0],{shape:'taper',seed:seed+3,ash:fire});
 plate(b,[x,14,-1.95],[2.75,4.75,.5],[-9,0,0],{seed:seed+4,ash:fire*.6,shape:'horn',n:0});plate(b,[x+s*1.6,13.6,-.3],[.5,2.75,2.5],[0,0,-s*10],{seed:seed+5,ash:fire*.7,shape:'scale',n:0})};
const spike=(b,x)=>{box(b,x,1.6,0,[2,3,2],pale(1),{px:4});box(b,x,.6,0,[1.25,2,1.25],pale(.95),{px:4});box(b,x,-.4,0,[.5,1.5,.5],pale(1.1),{px:4})};

// ---- legs
for(const[side,s]of[['right',1],['left',-1]]){const x=1.75*s;B('leg_'+side,'hips',[x,24.5,0]);B('shin_'+side,'leg_'+side,[x,13,0]);B('tip_'+side,'shin_'+side,[x,0,0]);
 const bare=s3||s2&&s<0;
 if(!s3){box('leg_'+side,x,18.4,0,[3.25,6.5,3.5],q({across:true}));box('leg_'+side,x,12.4,0,[2.5,6.5,2.75],q({across:true}));box('leg_'+side,x,17,0,[3.5,.75,3.75],leather([112,78,58]))}
 else{box('leg_'+side,x*1.05,17.5,0,[2.5,7.5,2.5],growth({seed:51+s,n:2}));box('leg_'+side,x,12.4,0,[2,6,2],growth({seed:54+s}));if(s>0)root('leg_'+side,[[x+.8,20,.6],[x+2.4,17.5,1.6],[x+2.2,13.6,2.4]],1,.5,57)}
 if(!bare){box('shin_'+side,x,4.4,0,[2.25,9.5,2.25],q({across:true}));B('plate_greave_'+side,'shin_'+side,[x,8,0]);greave('plate_greave_'+side,x,s,s2?.3:s<0?.1:.02,130+s*7);spike('shin_'+side,x)}
 else{box('shin_'+side,x,9.4,0,[2.5,4.25,2.5],growth({seed:56+s,n:2}));box('shin_'+side,x,5.4,0,[2,4.5,2],horn(0,.4));box('shin_'+side,x,2.4,0,[1.5,3.5,1.5],horn(.35,.7));box('shin_'+side,x,-.4,0,[.75,3.25,.75],horn(.7,1));
  root('shin_'+side,[[x+s*.8,11,0],[x+s*2.2,13,-1],[x+s*2.2,15.4,-1.6]],1,.5,58)}}

// ---- the dagged skirts of the coat: same strips as today, each a chain
const skirt=(name,x,z,parts,turn,burn)=>{let p='hips',y=25.5;parts.forEach(([w,h],i)=>{const n=name+'_'+(i+1),e=i==parts.length-1;B(n,p,[x,y,z]);C(n,[x-w/2,y-h-.5,z-.25],[w,h+1,.5],burn?growth({seed:140+i,ragged:e?.5:0}):q({hem:e?1.1:0,seed:i+x|0,step:4}),{rot:[0,turn,0],pivot:[x,y,z],inflate:i%2*-.05});p=n;y-=h})};
if(!s3){skirt('shroud_right',1.9,1.9,[[4,4],[4.5,4],[5,4],[5,3.5]],-14);skirt('shroud_left',-1.9,2,[[4,4],[4.5,4],[5,4],[5,3]],14,s2);skirt('rag_right',3,.2,[[3.5,4.5],[4,4.5],[4,4]],-80);skirt('rag_left',-3,.2,[[3.5,4.5],[4,4],[4,4]],80,s2);skirt('front_right',2.1,-1.8,[[2.5,4],[3,4],[3,4]],-14);skirt('front_left',-2.1,-1.9,[[2.5,4],[3,3.5],[3,3.5]],14,s2)}
else for(const[n,x,z,t]of[['shroud_right',1.4,1.4,0],['shroud_left',-1.4,1.4,0],['rag_left',-2.2,0,80]])skirt(n,x,z,n[0]=='s'?[[2.5,4],[2.5,4],[2,4],[1.5,4]]:[[2,4],[2,4],[1.5,3.5]],t,true);

const PB=(n,on,p)=>{B('plate_'+n,on,p);return'plate_'+n};
if(s1){great(PB('shoulder_left','arm_left',[-4.1,35.25,0]),-4.1,-1,35,.07);small(PB('shoulder_right','arm_right',[4.1,35.25,0]),4.1,1,35,.02);
 for(const[side,s]of[['right',1],['left',-1]]){const x=4.1*s;vam(PB('vambrace_'+side,'forearm_'+side,[x,29,0]),x,s,28.2,23,s<0?.09:.02,120+s*5);cuff('forearm_'+side,x,s,22,s<0?.1:.02,160+s)}
 TAS.forEach((t,i)=>{if(t[0]=='back_l')return;tasset(PB('hip_'+t[0],'hips',[t[1],25.5,t[2]]),t,[.02,.04,.06,.14,.24][i],170+i*3)})}
if(s2){small(PB('shoulder_right','arm_right',[4.1,35.25,0]),4.1,1,35,.3);vam(PB('vambrace_right','forearm_right',[4.1,29,0]),4.1,1,28.2,23,.3,125);cuff('forearm_right',4.1,1,22,.2,161);
 TAS.forEach((t,i)=>{if(i>2)return;tasset(PB('hip_'+t[0],'hips',[t[1],25.5,t[2]]),t,[.42,.3,.4][i],170+i*3)});
 // the growth breaks out where her left side was
 root('chest',[[-2.6,34,-2],[-1,32.4,-2.3],[-1.8,30,-2.1],[-.6,28,-1.9]],1.5,.5,201,false);root('chest',[[-3,33,-1.9],[-2.8,30.4,-2],[-2,28.4,-1.8]],1.5,1,205,false);root('hips',[[-2.6,26,-1.8],[-3.4,22,-2.8],[-3,17,-3]],1.5,.5,208);
 box('chest',-2.6,32,-.2,[2,4.5,4],growth({seed:211,n:3,light:.45}));box('hips',-2.6,22.8,0,[2.5,4,4.25],growth({seed:212,n:2}));root('chest',[[-2.8,35.6,1.6],[-4.6,39,3.6],[-4.4,43.4,4.6],[-6.2,46.6,5]],2,.5,214)}

// ---------------------------------------------------------------- the banner: one painted cloth on a shared upper part
// that forks into two long tails; the tails keep today's names of her hair, as they tell where she will go
const TOP=36.4,Z0=2.9;
const cloth1=(B_,name,X0,Y0,w,h,z,o={})=>C(name,[X0,o.top-h,z],[w,h+(o.over||0),0],cloth((u,v)=>[X0+w*u+(o.dx||0),Y0+(h+(o.over||0))*v-(o.over||0)],B_),{name:'banner',...o});
if(!s3){
 const half=Y=>Math.min(11.5,7.5+Y*.16),burn=s1?(X,Y)=>Math.max(Y-(36.5+X*.28)+(wob(X*.5,Y*.4,3)-.5)*7,3.1-Math.hypot((X+4.6)*1.1,(Y-25.5)*.7)-wob(X,Y,5)*1.4,2-Math.hypot(X-3.2,(Y-32)*.6)-wob(X,Y,6)):(X,Y)=>Math.max(Y-(33+X*.8)+(wob(X*.5,Y*.4,3)-.5)*9,-(X+6.4-Y*.16)+(wob(X*.6,Y*.5,8)-.5)*3,2.6-Math.hypot((X-1)*1.1,(Y-25.5)*.6)-wob(X,Y,5)*1.4);
 const def={half,burn,k:1.3,top:6.5};
 const U=[6,6,6,5];let y=TOP,d=0;U.forEach((l,i)=>{const n='banner_'+(i+1);B(n,i?'banner_'+i:'chest',[0,y,Z0]);const W=2*(7.5+(d+l)*.16);
  // three breadths, the outer ones drawn forward round her shoulders
  const c=7,o=(W-c)/2+.01,b=i?.75:0;for(const[x0,w,turn,pv]of[[-c/2,c,0,0],[-c/2-o,o,-20,-c/2],[c/2,o,20,c/2]])cloth1(def,n,x0,d,w,l,Z0,{top:y,over:b,rot:[0,turn,0],pivot:[pv,y,Z0],inflate:0});y-=l;d+=l});
 for(const[side,s]of[['right',1],['left',-1]]){let yy=y,dd=d;[5,5,5,5].forEach((l,i)=>{const n=`tail_${side}_${i+1}`,w=0;B(n,i?`tail_${side}_${i}`:'banner_4',[s*6,yy,Z0]);
   const inn=Y=>Math.max(-.5,(Y-24)*.17),D={...def,mid:Y=>s*(11.5+inn(Y))/2,half:Y=>(11.5-inn(Y))/2};
   cloth1(D,n,s>0?.3:-11.8,dd,11.5,l,Z0+.04*i,{top:yy,over:.75,rot:[0,s*7,0],pivot:[s*6,yy,Z0]});yy-=l;dd+=l});B(`tail_${side}_tip`,`tail_${side}_4`,[s*6,yy+1,Z0])}
 // two clasps with a strap between them hold it
 for(const s of[-1,1]){if(s<0&&s2)continue;plate('chest',[s*2.9,36.1,-1.7],[1.75,1.75,.5],[-18,0,-s*20],{seed:220+s,shape:'dome',ash:.02,n:0,k:1.1});C('chest',[s*2.9-1,35.9,-1.6],[2,.5,4.75],leather([142,50,56]),{rot:[4,0,-s*18]})}
}else{
 // what is left of it stands over her in the rising heat, in strips of unequal length: one broad piece with the sign,
 // the others in shreds
 const strip=(name,on,pv,w,L,X0,def,front=0)=>{let y=pv[1],d=0;L.forEach((l,i)=>{const n=`${name}_${i+1}`;B(n,i?`${name}_${i}`:on,[pv[0],y,pv[2]]);const wi=w,at=d,ov=w>9?3.5:1.2;C(n,[pv[0]-wi/2,y-l,pv[2]],[wi,l+(i?ov:0),0],cloth((u,v)=>[X0+(u-.5)*wi,at+(l+(i?ov:0))*v-(i?ov:0)],def),{name:'banner',inflate:i%2*.05});y-=l;d+=l})};
 const edge=(sd,l,w)=>(X,Y)=>Math.max(Math.abs(X)-(w/2-.2-wob(Y*.35,1,sd)*w*.16-Math.max(0,Y-l*.55)/(l*.45)*w*.42),Y-l+wob(X,2,sd)*3,1.6-Math.hypot((X-(sd%3-1)*w*.2)*1.2,(Y-l*(.55+sd%4*.08))*.5));
 {const w=Y=>10.5-Math.max(0,11-Y)*.42;strip('banner','chest',[2.4,36,Z0-.6],21,[7,8,8,8,8,8,7],0,{half:w,k:1.2,rise:31,sx:-.4,burn:(X,Y)=>Math.max(Y-(48-Math.abs(X-3)*1.1)+(wob(X*.5,Y*.3,3)-.5)*9,-(X+9.6-Math.max(0,Y-30)*.32)+(wob(1,Y*.28,8)-.5)*4,2.4-Math.hypot((X-5.5)*1.1,(Y-34)*.45)-wob(X,Y,5),1.8-Math.hypot(X+6,(Y-9)*.5)-wob(X,Y,9))})}
 strip('tail_right','chest',[4,35.6,Z0],7,[7,8,8,8,7,6],0,{half:()=>99,k:0,top:999,burn:edge(5,44,7)});
 strip('tail_left','chest',[-1.8,35.6,Z0],6.5,[6,7,7,7,6,6],0,{half:()=>99,k:0,top:999,burn:edge(8,39,6.5)});
 strip('shred_1','chest',[.6,35.8,Z0+.6],5,[7,7,7,7],0,{half:()=>99,k:0,top:999,burn:edge(10,28,5)});
 strip('shred_2','chest',[-3,35,Z0+.4],4.5,[6,6,6,5],0,{half:()=>99,k:0,top:999,burn:edge(13,23,4.5)});
 strip('shred_3','hips',[1.6,25,1.8],4,[6,6,6,5],0,{half:()=>99,k:0,top:999,burn:edge(16,23,4)});
 plate('chest',[2.9,36.1,-1.5],[1.75,1.75,.5],[-18,0,-20],{seed:221,shape:'dome',ash:.1,n:0,k:1.1});C('chest',[1.9,35.9,-1.4],[2,.5,4.75],leather([142,50,56]),{rot:[4,0,-18]});
 // ---- the knight she was: her armor hangs in the air in the old outline, each piece on its own bone round the hips
 const F=(n,p)=>{B('ash_'+n,'root',p);return'ash_'+n};
 great(F('shoulder_left',[-4.1,35,0]),-4.1,-1,35,.3,.7);small(F('shoulder_right',[4.1,35,0]),4.1,1,35,.27);
 vam(F('vambrace_left',[-4.1,26,0]),-4.1,-1,28.2,23,.32,115);
 TAS.forEach((t,i)=>{if(i==5||i==2)return;tasset(F('hip_'+t[0],[t[1],22,t[2]]),t,[.3,.22,.3,.34,.26][i],170+i*3)});
 greave(F('greave_right',[1.75,8,0]),1.75,1,.27,137);greave(F('greave_left',[-1.75,8,0]),-1.75,-1,.34,123);
 // the empty glove that still holds the scythe
 {const b=F('glove',[0,0,0]);vam(b,0,1,10.5,5.4,.2,125);cuff(b,0,1,4.2,.2,161);C(b,[.6,-.2,-1.25],[.75,3.75,2.5],pale(1),{px:4});for(let i=0;i<4;i++)C(b,[-1.2,-.6,-1.2+i*.62],[2.4,.75,.5],pale(1-.03*i),{px:4}),C(b,[-1.6,-.5,-1.2+i*.62],[.5,2,.5],pale(1.03),{px:4});C(b,[-1.2,1.6,-1.7],[2.2,.5,.5],pale(1),{px:4});box(b,0,8,0,[2,2,2],hollow,{px:2})}
 // loose flakes; in the game they rise slowly and turn, and new ones come from below
 for(let i=0;i<16;i++){const a=i*2.4,r=7+(i*5%9),y=4+i*3.4,p=[Math.cos(a)*r,y,Math.sin(a)*r*.7];plate(F('flake_'+(i+1),p),p,[1+(i%3)*.75,1.25+(i*3%4)*.5,.25],[i*37%90-45,i*71%180,i*53%120],{seed:300+i,ash:.55,n:0,shape:'shard'})}
}

// ---------------------------------------------------------------- the scythe, upright round its lower grip as today
const gx=11,gy=20,gz=-1;B('scythe','root',[gx,gy,gz]);const G=p=>[gx+p[0],gy+p[1],gz+p[2]];
const wood=(f,w,h,r)=>{const o=r()*9;return(x,y)=>{let k=[1.15,.92,.7][x%3];const n=(y+x*5+o)%17;let c=sh([112,88,76],k*(n<1?.6:1));if(((y*.5+Math.sin(x+y*.3)*3+o)%31)<9)c=sh([50,42,46],k*1.1);return[...sh(c,f=='down'?.6:1),0]}};
const cord=(f,w,h)=>(x,y)=>[...sh((y+(x>>1))%3?[146,54,58]:[100,36,42],(y+(x>>1))%3==1?1.2:.95),0];
const SH=[[0,-19,0],[.35,-9,-.5],[-.1,1,.1],[.1,12,.3],[-.4,22,-.35],[.25,31,.1],[0,38.5,0]];SH.slice(1).forEach((p,i)=>bar('scythe',G(SH[i]),G(p),i==5?2:1.5,wood));
// knots where branches were hacked off
bar('scythe',G([.2,6.5,.2]),G([1.8,8.2,.8]),1,wood);bar('scythe',G([-.2,25,-.2]),G([-1.6,27,.6]),1,wood);
C('scythe',G([-1.05,-2,-1]),[2,5,2],cord);C('scythe',G([-1.05,12.5,-.75]),[2,4.5,2],cord);C('scythe',G([-1.25,31,-1.25]),[2.5,3.5,2.5],cord);
bar('scythe',G([0,-25,0]),G([0,-18,0]),1,pale(.9));C('scythe',G([-1,-19,-1]),[2,1.5,2],pale(.8));
/** Blade: old iron, broken teeth, a bright whetted inner edge. inner says on which side of the box the edge lies. */
const iron=(seed,edge)=>(f,w,h,r,c)=>{const crk=w>4?cracksOf(w,h,seed):null;return(x,y)=>{if(f!='east'&&f!='west')return[...sh([92,92,104],f=='up'?1.2:.8),0];const u=f=='east'?w-1-x:x,d=edge>0?w-1-u:u,b=w-1-d;          // d: texels from the whetted edge
  const bite=Math.max(0,Math.floor((wob(y*.42,1,seed)-.45)*9));if(d<bite)return null;const e=d-bite;if(e==0)return[214,244,240,.75];if(e==1)return[196,206,206,0];if(e==2)return[110,122,136,0];
  let t=.95+.35*wob(x*.5,y*.16,seed+4)-.25*(e/w);if(b==0)t=1.7;else if(b==1)t=.6;let col=sh([88,86,100],t);if((y+u*2+seed*3)%19<2&&e>3)col=sh(col,1.5);const k=crk?.[y*w+x];if(k==2)return wob(y*.12,2,seed)>.42?[...TEAL,1]:[20,20,26,0];if(k==1)col=sh(col,.6);if(wob(x*.25,y*.2,seed+8)>.8)col=mix(col,[126,78,58],.6);return[...col,0]}};
const cracksOf=(w,h,seed)=>{const g=new Uint8Array(w*h);let x=w*.5;for(let y=0;y<h;y++){x+=(wob(y*.5,2,seed)-.5)*1.6;const X=cl(Math.round(x),3,w-4);g[y*w+X]=2;if(y%9==4)for(let k=1;k<4;k++){const Q=X+(y%2?k:-k),Y=y+k;if(Q>2&&Q<w-2&&Y<h)g[Y*w+Q]=1}}return g};
const BL=[[36.5,2.5,6],[39,-4,8],[39.2,-10.5,7.5],[36.6,-16.5,6.5],[32,-21,5],[26.5,-23.6,3.5],[21,-24.2,2]];
for(let i=1;i<BL.length;i++){const[y0,z0,w0]=BL[i-1],[y1,z1,w1]=BL[i],dy=y1-y0,dz=z1-z0,l=Math.hypot(dy,dz),w=Math.round((w0+w1))/2,h=Math.round((l+1.4)*2)/2,a=Math.atan2(dz,dy)*180/Math.PI,p=G([0,(y0+y1)/2,(z0+z1)/2]);C('scythe',[p[0]-.5,p[1]-h/2,p[2]-w/2],[1,h,w],iron(i+3,-1),{px:2,rot:[a,0,0],name:'blade'})}
// the spine: splinters of other blades set along the back
for(const[y,z,l,a]of[[42,-3,5,-28],[42.6,-9,4,-52],[40.4,-15.4,4.5,-74],[35.6,-20.8,3.5,-104]]){const p=G([0,y,z]);C('scythe',[p[0]-.25,p[1]-l/2,p[2]-1],[.5,l,2],horn(.5,1,{flip:true}),{rot:[a,0,0]})}
C('scythe',G([-.5,34,1.5]),[1,3,6.5],iron(12,1),{rot:[-28,0,0],pivot:G([0,36,1])});C('scythe',G([-1.5,34.5,-1.75]),[3,3.5,3.5],iron(13,1));
B('scythe_rag_fine','scythe',G([0,31.5,0]));C('scythe_rag_fine',G([.9,20.5,-1.75]),[0,11,3.5],(f,w,h)=>(x,y)=>{const l=h*(.55+.45*wob(x*.7,1,33));return y>=l?null:y>l-2?[...SOOT,0]:[...sh(P.MADDER[2+(x%3==1?1:0)],1-.25*(y/h)),0]});
B('scythe_edge','scythe',G([0,36,-19]));B('scythe_point','scythe',G([0,22,-24]));B('scythe_butt','scythe',G([0,-25,0]));
if(s3){root('scythe',[G([.8,2,.8]),G([1.4,6,-1]),G([-1.2,10,-1.2]),G([-1.4,14,1.2]),G([1.2,18,1.4]),G([1.4,22,-1])],1,.5,240)}
let k=0;for(const b of m.bones)for(const c of b.cubes)if(c.name!='banner')c.inflate=+(c.inflate+(k++%9)*.004).toFixed(3);
m.pack();const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]>=112){g.set(m.tex.subarray(i,i+3),i);g[i+3]=255}else g.fill(0,i,i+4);
return m}
