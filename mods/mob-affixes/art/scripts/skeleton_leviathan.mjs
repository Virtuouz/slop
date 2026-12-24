// DRAFT, step 1: the shape of the Ossuary Leviathan (#35). It swims in the ground as if earth were water: what shows is
// a forest of antlers, a long dead skull whose loose jaw drags in the earth, humps of bare ribs that arch up behind it
// and grow smaller, and two great hands that haul it along. The origin is at ground level, under the skull; what is
// below it is hidden. Its antlers are the bow. The dig_ bones mark where it breaks the ground, for the game's particles.
import{sh,mix}from'./kit.mjs';
import*as L from'./skeleton_lib.mjs';
const{bar,path,make,torn,write}=L;
const cloth=torn([52,30,42],{tear:.45,holes:.05});

// ---- quiet bone: broad, soft patches and no speckles. Soil stains are added afterwards, by height
// drawn like bone: growth lines along it, sutures that wander and fork, pits, a lit upper edge and a shaded under one
const calm=(light,dark,lit=.14)=>(f,w,h,r)=>{const g=[...Array(Math.ceil(w/3+1)*Math.ceil(h/4+1))].map(()=>r()),n=Math.ceil(w/3+1),line=new Set,edge=new Set;
 const run=(x,y,len,d)=>{for(let i=0;i<len&&y<h&&x>=0&&x<w;i++,y++){line.add(y*w+x);if(x+1<w)edge.add(y*w+x+1);if(r()<.5)x+=d;if(i==3&&r()<.6)run(x-d,y+1,len>>1,-d)}};
 for(let k=0;k<Math.floor(w*h/55);k++)run(Math.floor(r()*w),Math.floor(r()*h*.8),4+Math.floor(r()*h*.6),r()<.5?-1:1);
 const ridge=[...Array(w)].map((_,x)=>[1.09,1,.87,1.02][(x+(r()<.25?1:0))%4]);
 return(x,y)=>{let c=sh(mix(light,dark,g[(y>>2)*n+(x/3|0)]*.55),w>2?ridge[x]:1);if(y%5==4&&(x+(y>>2))%3)c=sh(c,.9);
  if(edge.has(y*w+x))c=sh(c,1.16);if(line.has(y*w+x))c=sh(c,.58);
  if(x==0&&w>3)c=sh(c,1.1);if(x==w-1&&w>3)c=sh(c,.8);if(y==0&&h>2)c=sh(c,1.1);if(y==h-1&&h>2)c=sh(c,.74);if(f=='down')c=sh(c,.62);return[...c,y==0&&f!='up'?lit:0]}};
const bone=calm([188,180,158],[152,142,120]),old=calm([152,142,120],[116,106,90]),deep=calm([112,103,88],[84,76,66]),horn=calm([124,106,84],[86,70,54],0);
const dark=(f,w,h,r)=>()=>[9,7,10,0];
/** The tip of the nose, with two long holes side by side. */
const nose=(f,w,h,r,c)=>{const b=bone(f,w,h,r,c);return f!='north'?b:(x,y)=>(x==1||x==w-2)&&y>=h-7&&y<h-2?[14,10,12,0]:b(x,y)};
const faint=(f,w,h,r)=>()=>[...sh(L.BLUE,.6),.3];

const tine=(m,bn,pts,th,name='antler')=>path(m,bn,pts,pts.slice(1).map((_,i)=>Math.max(1.4,th*(1-.85*i/pts.length))),horn,name);
/** A chain of bars that thins from one end to a point. */
const taper=(m,bn,pts,from,to,mat,name)=>path(m,bn,pts,pts.slice(1).map((_,i)=>from+(to-from)*i/(pts.length-2||1)),mat,name);

/** A rib: a broad curved blade that narrows all the way to a point. */
const rib=(m,bn,pts,th)=>path(m,bn,pts,pts.slice(1).map((_,i)=>{const k=1-i/(pts.length-2);return[Math.max(1.2,th*.62*k),Math.max(1.2,th*1.15*k)]}),old,'rib');
export function leviathan(){
 const m=make('skeleton_nether_star',512,9,.88),roll=15,dig=[];
 m.zoom={bones:['head','jaw','antler_left','antler_right','bow','string_top','string_bottom'],about:[0,0,-14],k:1.14};
 m.bone('root',null,[0,0,0]).bone('dive','root',[0,0,0]).bone('body','dive',[0,0,0]).bone('torso','body',[0,0,0]);
 // ---- neck: low, running back into the earth
 m.bone('neck','torso',[0,26,6]);path(m,'neck',[[5,-8,26],[4,22,12],[0,35,-6]],[7,7],deep,'neck');dig.push([4.6,0,21]);
 for(const[y,z,x]of[[17,16,5]])m.cube('neck',[x-6,y-3,z-3],[12,6,7],old,{name:'bead',rot:[-55,0,0]});
 // ---- the skull, on one side. Like any dead animal's it has no look: only holes
 m.bone('look','neck',[0,36,-6]).bone('head','look',[0,36,-6],[0,-6,roll]);
 const H=(f,s,mat,name,o={})=>m.cube('head',f,s,mat,{name,...o});
 // a solid block of bone, wider than the snout, drawing in a little toward the face
 H([-5,36,-21],[10,14,17],old,'cranium');H([-8,37,-7],[16,13,5],old,'occiput');
 H([-6,45,-23],[12,5,6],bone,'forehead',{rot:[18,0,0]});H([-5.5,36,-23],[11,9,5],bone,'face_root');
 // the sockets are hollows in its sides: brow above, cheek below, a bar behind, and darkness set back between them. Longer
 // than high and drooping at the back, so that from the front only their dark front edges show
 for(const s of[-1,1]){const c=[s*7,43,-13.5],o={pivot:c,rot:[11,s*15,0]},at=(x0,x1,y0,y1,z0,z1,mat,name)=>H([s>0?c[0]+x0:c[0]-x1,c[1]+y0,c[2]+z0],[x1-x0,y1-y0,z1-z0],mat,name,o);
  at(-2,3,3,7,-7.5,7.5,bone,'brow');at(-2,2.5,-7,-3,-7.5,7,bone,'cheek');at(-2,2,-3,3,-7.5,-5,bone,'orbit_front');at(-2,2,-3,3,4.5,7.5,bone,'orbit_bar');
  // the hollow's corners are worn round
  for(const[y,z]of[[2,-5],[2,3.5],[-3,3.5]])at(-2,1.5,y,y+1,z,z+1,old,'orbit_corner');
  // and the dark turns the front edge, so that a face-on look finds a narrow black line on each side, never a disc
  at(.5,2,-3,3,-8,-7.4,dark,'socket_edge');
  at(-2,-1.5,-3,3,-5,4.5,dark,'socket');
  // one faint cold point, deep in one of them
  if(s>0)at(-1.5,-.5,-.5,.5,1,2,faint,'ember');}
 // the snout: long and narrow, down to two nose holes
 const nodes=[[0,40,-20],[0,30,-31],[0,20,-43],[0,13,-53],[0,8,-62]];
 [[11,11],[8,9],[6,7],[7,6]].forEach(([w,d],i)=>bar(m,'head',nodes[i+1],nodes[i],[w,d],i==3?nose:bone,i==3?'muzzle':'snout'));
 // a real tooth row: small, even, worn, under each side of the upper jaw
 for(const s of[-1,1])for(let i=0;i<5;i++){const k=i/4,y=30-k*17,z=-27-k*21,x=s*(5.6-k*2);if(s>0&&i==3)continue;
  H([x-1,y-5.2,z-1],[2,i%3?4:3,2],bone,'tooth',{rot:[-38,0,0]});}
 // the lower jaw hangs loose and lies along the ground, whatever the head does
 m.bone('jaw','head',[0,34,-8],[0,0,-roll]);
 for(const s of[-1,1]){taper(m,'jaw',[[s*9,35,-7],[s*11.5,19,-13],[s*9,4,-24],[s*6,2,-42],[s*2,2.5,-60]],4.6,3,old,'jaw');
  for(let i=0;i<4;i++){const k=i/3,x=s*(7.8-k*4.6),z=-30-k*23;if(s<0&&i==1)continue;m.cube('jaw',[x-1,4,z-1],[2,i%2?3:4,2],bone,{name:'tooth'});}}
 // an old iron crown, grown into the bone
 H([-10,49,-17],[20,4,11],L.rust,'crown',{rot:[-8,0,8]});for(const[x,h]of[[-9,10],[-4.5,5],[0,12],[5,4],[8,8]])H([x,52.5,-17+Math.abs(x)*.1],[2,h,2],L.rust,'crown_point',{rot:[0,0,8-x*.6]});
 // ---- the antlers are the bow: two great beams sweep out and back, and a sinew runs from tip to tip behind the skull
 const tips={};
 for(const s of[-1,1]){const n=s>0?'left':'right',b='antler_'+n;m.bone(b,'head',[s*7,50,-11]);const P=p=>p.map(([x,y,z])=>[s*x,y,z]),u=s>0?0:-3;
  const main=P([[7,50,-11],[20,60,-9],[31,63,-3],[37,60+u,7],[39,54+u,18]]);tips[n]=main.at(-1);tine(m,b,main,7);
  tine(m,b,P([[19,59,-9],[18,73,-13],[23,84,-12],[21,95,-15]]),4,'tine');tine(m,b,P([[18,73,-13],[12,80,-12],[11,89,-9]]),2.6,'tine');
  tine(m,b,P([[31,63,-3],[35,75+u,-4],[32,86+u,-1]]),3.4,'tine');tine(m,b,P([[35,75+u,-4],[41,80+u,-5],[41,89+u,-3]]),2.2,'tine');
  tine(m,b,P([[37,60+u,7],[43,66+u,8],[43,75+u,10]]),2.6,'tine');}
 // bones of his court, caught in the rack
 // one old skull, half broken, caught with its face turned away
 {const o={pivot:[25,69,-6],rot:[18,146,34]};m.cube('antler_left',[21,66,-10],[8,6,8],deep,{name:'court_skull',...o});m.cube('antler_left',[21,72,-7],[4,2,5],deep,{name:'court_skull',...o});m.cube('antler_left',[25,63,-10],[3,3,5],deep,{name:'court_skull',...o});}
 bar(m,'antler_right',[-38,70,-2],[-27,83,-6],1.8,old,'caught_bone');
 for(const[i,[bn,x,y,z,l]]of[['antler_left',36,60,8,13],['antler_right',-37,57,7,15]].entries()){const n='charm_'+i;m.bone(n,bn,[x,y,z]).cube(n,[x-.5,y-l,z],[1,l,1],L.wrap,{name:'cord'}).cube(n,[x-1,y-l-10,z-.5],[2,10,2],old,{name:'hung_bone'});}
 const mid=[0,(tips.left[1]+tips.right[1])/2,tips.left[2]];m.bone('bow','head',mid);
 for(const[n,t]of[['top',tips.left],['bottom',tips.right]]){m.bone('string_'+n,'bow',t);bar(m,'string_'+n,t,mid,1.4,L.wrap,'string');}
 m.bone('arrow','bow',mid);
 // ---- the back: humps that rise out of the earth and go under again, each smaller than the last, winding in an S
 for(const[g,[x0,z0,dx,len,h,w,ribs]]of[[2,6,11,40,47,24,[.3,.66]],[11,52,5,28,33,19,[.3,.68]],[5,83,-9,20,22,14,[.5]],[-9,106,-13,13,10,9,[.5]]].entries()){
  const bn='spine_'+g,th=[6,4.8,3.6,2.6][g];m.bone(bn,'body',[x0,0,z0+len/2]);
  const at=k=>[x0+dx*k,Math.sin((.04+k*.92)*Math.PI)*(h+6)-6,z0+len*k],slope=k=>Math.atan(Math.cos((.04+k*.92)*Math.PI)*(h+6)*Math.PI*.92/len)*180/Math.PI;
  path(m,bn,[...Array(6)].map((_,i)=>at(i/5)),th*.55,deep,'spine');dig.push(at(.03),at(.97));
  // a clear row of large vertebrae along the top, with air between them, each with one thin spur
  const n=[6,5,4,3][g];for(let i=0;i<n;i++){const k=.12+i*.76/(n-1),[x,y,z]=at(k),p=slope(k)*Math.PI/180;if(y<2)continue;
   m.cube(bn,[x-th*1.2,y-th*.7,z-th*.6],[th*2.4,th*1.7,th*1.2],bone,{name:'vertebra',rot:[-slope(k),0,0]});
   const up=[9,8,6,4][g]*(1-Math.abs(k-.45)*.5),base=[x,y+th*.8*Math.cos(p),z-th*.8*Math.sin(p)];
   bar(m,bn,base,[x,base[1]+up,base[2]+up],1.6,old,'spur');}
  // few ribs, broad where they leave the spine, each one smooth curve ending in a point at the ground
  for(const k of ribs){const[x,y,z]=at(k),W=w*(1-Math.abs(k-.45)*.35);
   for(const s of[-1,1]){const short=!g&&k<.5?.5:1;rib(m,bn,[...Array(5)].map((_,i)=>{const t=i/4*short,q=t*Math.PI*.86;return[x+s*(th*.6+Math.sin(q)*W*(short<1?.55:1)),(y+2)*(1-t**1.7)-2,z+14*t*t]}),th*1.2);}}
  // one last shred of the mantle on the two great humps
  if(g<2){const[x,y,z]=at(.5),drop=Math.round(y*.55),nm=`shred_${g}`;m.bone(nm,bn,[x,y-3,z]);m.cube(nm,[x-4,y-3-drop,z],[8-g*2,drop,1],cloth,{name:'shred',rot:[0,68,0]});}}
 // ---- two hands that haul it along. The left lies flat and reaches on, the right has its fingers dug in to the second joint
 const limb=(s,wrist,elbow,under)=>{const n=s>0?'left':'right';
  m.bone('arm_'+n,'body',under);bar(m,'arm_'+n,under,elbow,8,deep,'upper_arm');m.bone('forearm_'+n,'arm_'+n,elbow);
  for(const o of[-3.2,3.2])bar(m,'forearm_'+n,[wrist[0]+o*.8,wrist[1],wrist[2]],[elbow[0]+o,elbow[1],elbow[2]],o*s>0?5:4,old,'forearm');
  m.cube('forearm_'+n,elbow.map(v=>v-3.5),[7,7,7],old,{name:'elbow'});
  m.cube('forearm_'+n,[wrist[0]-6,wrist[1]-3,wrist[2]-3],[12,6,7],old,{name:'wrist'});
  m.bone('item_'+n,'forearm_'+n,wrist);dig.push(under.map((v,k)=>v+(elbow[k]-v)*(-under[1]/(elbow[1]-under[1]))));return'forearm_'+n};
 /** A broad palm: four bones fanning from the wrist to the knuckles over a flat sheet of gristle. */
 const palm=(bn,wrist,knuckles)=>{knuckles.forEach((k,i)=>{const from=[wrist[0]+(i-1.5)*2.6,wrist[1],wrist[2]-2];bar(m,bn,from,k,[4.6,3],old,'palm');m.cube(bn,k.map(v=>v-2),[4,4,4],bone,{name:'knuckle'});});
  for(const[a,b,w]of[[0,.45,11],[.42,.8,19]]){const c=knuckles.reduce((s,k)=>s.map((v,j)=>v+k[j]/4),[0,0,0]),p=t=>wrist.map((v,j)=>v+(c[j]-v)*t-(j==1?1:0));bar(m,bn,p(b),p(a),[w,1.6],deep,'web');}};
 // the flat hand: fingers fanned and reaching on along the ground, turned a little outward
 {const s=1,w=[36,12,-20],bn=limb(s,w,[43,31,1],[33,-9,19]),kn=[-9,-2,5,12].map((dx,i)=>[w[0]+dx,4.5+[0,1,1,0][i],w[2]-[12,14,13,9][i]]);palm(bn,w,kn);
  [[-3,23],[1,28],[7,26],[13,18]].forEach(([dx,len],i)=>{const k=kn[i],one=[k[0]+dx*.45,5,k[2]-len*.45],two=[k[0]+dx*.8,2,k[2]-len*.75];taper(m,bn,[k,two,[k[0]+dx,.5,k[2]-len]],4,1.6,bone,'finger');});
  taper(m,bn,[[w[0]-5,w[1]-2,w[2]-1],[w[0]-9,5,w[2]-7],[w[0]-12,2,w[2]-15],[w[0]-11,.5,w[2]-22]],4.6,1.6,bone,'thumb');}
 // the hand that digs: tilted on its edge, the fingers spread and hooked like claws, their ends under the earth
 {const s=-1,w=[-36,26,0],bn=limb(s,w,[-45,37,21],[-35,-9,36]),kn=[-9,-3,3,9].map((dx,i)=>[w[0]+dx,[27,25,21,16][i],w[2]-[10,13,13,11][i]]);palm(bn,w,kn);
  kn.forEach((k,i)=>{const one=[k[0]+[-13,-7,2,9][i],k[1]-1,k[2]-9],two=[one[0]+[-3,-3,1,3][i],9,k[2]-15],end=[two[0]+[6,5,-3,-5][i],-6,two[2]+1];
   taper(m,bn,[k,one],4,4,bone,'finger');taper(m,bn,[one,two],3.4,3.4,bone,'finger');taper(m,bn,[two,[(two[0]*2+end[0])/3-(i<2?1.5:-1.5),2,two[2]-1],end],3,2.2,bone,'finger');});
  taper(m,bn,[[w[0]+6,w[1]-4,w[2]-1],[w[0]+11,19,w[2]-6],[w[0]+13,9,w[2]-12],[w[0]+11,-6,w[2]-13]],4.6,2,bone,'thumb');}
 m.bone('dig','body',[0,0,0]);dig.forEach((p,i)=>m.bone('dig_'+i,'dig',[p[0],0,p[2]]));
 for(const[n,p]of[['tabard','body'],['leg_left','root'],['shin_left','leg_left'],['leg_right','root'],['shin_right','leg_right'],['soul','torso'],['drape_left','torso'],['drape_right','torso'],['cape_mid','torso'],['cape_mid_low','cape_mid'],['cape_left','torso'],['cape_left_low','cape_left'],['cape_right','torso'],['cape_right_low','cape_right']])m.bone(n,p,[0,20,0]);
 // the origin, where the hitbox stands, is under the middle of the skull
 const dz=22,back=p=>[p[0],p[1],p[2]+dz];for(const b of m.bones){if(!['root','dive','body','dig'].includes(b.name))b.pivot=back(b.pivot);for(const c of b.cubes){c.from=back(c.from);c.pivot=back(c.pivot)}}
 m.pack();soil(m);L.rime(m,['antler','tine','vertebra']);swim(m);return m}
/** It swims: the humps rise and sink one after another, the hands pull in turn, and the jaw drags. */
function swim(m){const has=n=>m.bones.some(b=>b.name==n),N=16;
 const track=(len,fn)=>[...Array(N+1)].map((_,i)=>{const u=i/N;return[+(len*u).toFixed(4),fn(u*2*Math.PI).map(v=>+v.toFixed(3))]});
 const make=(len,a,walk)=>{const k={};
  for(let g=0;g<4;g++)k['spine_'+g]={p:track(len,t=>[walk?Math.sin(t-g*1.4)*1.5:0,Math.sin(t-g*1.4)*a*(5-g*.6),0])};
  // a hand lifts, reaches on, comes down and draws back, while the other is half a stroke away
  for(const[s,n]of[[1,'left'],[-1,'right']]){const off=s>0?0:Math.PI;
   k['arm_'+n]=walk?{p:track(len,t=>[0,Math.max(0,Math.sin(t+off))*7,-Math.cos(t+off)*7]),r:track(len,t=>[Math.max(0,Math.sin(t+off))*-7,0,0])}:{p:track(len,t=>[0,Math.max(0,Math.sin(t+off))**6*2.5,0])};}
  k.jaw={r:track(len,t=>[walk?2+Math.sin(t*2)*2:Math.sin(t)*1.5,walk?Math.sin(t)*3:0,0])};
  k.neck={p:track(len,t=>[0,Math.sin(t*(walk?2:1))*a*1.2,0])};
  k.head={r:track(len,t=>walk?[Math.sin(t*2+1)*2,Math.sin(t)*4,Math.sin(t)*3]:[0,0,Math.max(0,Math.sin(t))**3*14])};
  for(const n of['charm_0','charm_1'])if(has(n))k[n]={r:track(len,t=>[Math.sin(t+1)*(walk?9:3),0,0])};
  return{length:len,loop:'loop',keys:k}};
 m.anims={idle:make(6,.4,0),walk:make(3.2,1.5,1)}}
/** Stains the bone with earth, the more the nearer it is to the ground. */
function soil(m,top=30,earth=[60,48,36]){for(const{p,uv:[u,v,w,h]}of m.quads())for(let j=0;j<h;j++)for(let i=0;i<w;i++){const a=(i+.5)/w,b=(j+.5)/h,
  y=(p[0][1]*(1-a)+p[1][1]*a)*(1-b)+(p[3][1]*(1-a)+p[2][1]*a)*b,k=Math.min(1,Math.max(0,1-y/top))*.7,at=((v+j)*m.tw+u+i)*4;
  if(m.glow[at+3]>100||!k)continue;for(let c=0;c<3;c++)m.tex[at+c]=m.tex[at+c]*(1-k)+earth[c]*k;if(m.glow[at+3])for(let c=0;c<3;c++)m.glow[at+c]=m.tex[at+c]}}
if(process.argv[1].endsWith('skeleton_leviathan.mjs'))write(leviathan())
