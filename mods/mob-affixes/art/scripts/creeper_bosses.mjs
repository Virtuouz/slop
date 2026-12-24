// DRAFT, rough blocks: shape and main colours only, to judge where the ladder is heading (#30).
import{Model,char,tooth}from'./kit.mjs';
import{rng}from'./lib.mjs';
import{rim,bank,rawSlag,rawIron,charred,soot,fire,face,ground,write}from'./creeper_lib.mjs';
const hide=rim(bank(char(.05,[44,39,41]),.5),.14,0),coldSlag=rim(rawSlag,.15,.05),iron=rim(rawIron,.15,.05),relic=rim(charred,.12,.04);
function make(id,seed){const m=new Model(id,512,512,seed);m.bone('root',null,[0,0,0]);return m}
/** Clots of slag over a block's surface, so that no side stays flat. */
function lumps(m,bone,from,size,n,s,seed){const r=rng(seed);for(let i=0;i<n;i++){const d=s-1+Math.floor(r()*3),axis=Math.floor(r()*3),end=r()<.5?0:1;
 const p=from.map((v,k)=>v+(k==axis?end*size[k]:r()*size[k])-d/2);
 m.cube(bone,p.map(v=>Math.round(v*2)/2),[d,d-1,d],r()<.7?coldSlag:iron,{name:'clot',rot:[r()*70-35,r()*70-35,r()*70-35]})}}
/** A bar from one point to another: ribs, sinews, struts. */
function strut(m,bone,a,b,th,mat,name='rib'){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1;
 // a cube along y, turned onto the direction d: x first, then z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-th/2,mid[1]-h/2,mid[2]-th/2],[th,h,th],mat,{name,rot:[rx,0,rz]})}
/** A curved rib through a list of points, on both sides. */
const ribs=(m,bone,pts,th,mat)=>{for(const s of[-1,1])for(let i=1;i<pts.length;i++)strut(m,bone,[s*pts[i-1][0],pts[i-1][1],pts[i-1][2]],[s*pts[i][0],pts[i][1],pts[i][2]],th,mat)};
export function behemoth(){const m=make('creeper_netherite',5);
 m.bone('body','root',[0,22,10]).bone('torso','body',[0,26,10]).bone('core','torso',[0,32,-9]).bone('neck','torso',[0,26,-14]).bone('look','neck',[0,22,-18]).bone('head','look',[0,22,-18],[6,0,0]);
 const T=(f,s,mat,o={})=>m.cube('torso',f,s,mat,o);
 // a thin, dark gut and a spine that runs down to the hips. The ribs and clots make the body around it
 T([-7,18,22],[14,12,22],iron,{rot:[-14,0,0]});T([-6,13,42],[12,9,10],coldSlag,{rot:[-20,8,4]});
 T([-10,26,2],[20,16,22],hide,{rot:[-12,0,0]});
 const spine=[[0,40,-14],[0,47,-4],[0,46,7],[0,41,18],[0,35,29],[0,28,40],[0,21,50]];
 for(let i=1;i<spine.length;i++)strut(m,'torso',spine[i-1],spine[i],5,coldSlag,'spine');
 for(const[i,p]of spine.entries())T([-1.5,p[1]+1,p[2]-1.5],[3,6-Math.floor(i/2),3],relic,{name:'vertebra',rot:[-24-i*5,0,i%2?8:-6]});
 for(const[z,y,w,low]of[[-8,44,17,27],[2,45,19,24],[12,42,17,22],[22,37,14,20],[32,31,11,18]])ribs(m,'torso',[[2,y,z],[w,y-5,z+1],[w+1,(y+low)/2-3,z+3],[w-5,low,z+4]],3,relic);
 // shoulders: rounded heaps, not slabs
 for(const s of[-1,1]){T([s*13-6,37,-11],[12,10,14],coldSlag,{rot:[14,s*20,s*-24]});lumps(m,'torso',[s*14-6,36,-10],[12,12,16],4,5,20+s);}
 lumps(m,'torso',[-9,38,-4],[18,7,30],5,5,4);lumps(m,'torso',[-8,16,22],[16,12,24],4,5,7);
 // the chest: a kiln mouth between the shoulders, a dead shape in it, crooked bars before it
 m.cube('core',[-9,27,-5],[18,14,3],fire);m.cube('core',[-5,30,-9],[8,7,4],face(relic,{spark:0,pit:3}),{rot:[0,0,22]});
 for(const[x,z]of[[-9,-11],[-4.5,-13],[3,-13],[8,-11]])strut(m,'torso',[x*1.1,42,-10],[x*.85,26,z],2,iron,'grate');
 strut(m,'torso',[-13,42,-10],[0,44,-14],4,coldSlag,'brow');strut(m,'torso',[0,44,-14],[13,41,-10],4,coldSlag,'brow');
 strut(m,'torso',[-10,26,-11],[11,25,-11],3,coldSlag,'sill');
 // chimneys, raked back
 for(const[x,z,s,h,a]of[[2,5,8,15,-30],[-10,14,6,11,-40],[0,27,5,7,-52]]){const y=44-(z-5)*.6,o={rot:[a,0,x>0?-7:8],pivot:[x+s/2,y,z+s/2]};T([x,y,z],[s,h,s],coldSlag,o);T([x-1,y+h-4,z-1],[s+2,2,s+2],iron,o);T([x,y+h,z],[2,3,s],coldSlag,o);T([x+1,y+h-.5,z+1],[s-2,1,s-2],bank(fire,.6),o);}
 // head: hung low on a long neck under the chest, silent
 for(const s of[-1,1])strut(m,'neck',[s*3,28,-10],[s*3,21,-24],3,relic,'neck_cord');strut(m,'neck',[0,32,-10],[0,24,-22],6,hide,'neck');
 m.cube('head',[-7,14,-32],[14,11,12],face(hide,{glow:.9,pit:3}));
 m.cube('head',[-9,23,-31],[7,3,8],coldSlag,{rot:[0,12,-14]});m.cube('head',[2,22,-32],[7,3,8],coldSlag,{rot:[0,-10,18]});
 for(const[x,l]of[[-6,4],[-2,2],[4,5]])m.cube('head',[x,14-l,-31],[2,l,2],tooth);
 m.bone('jaw_left','head',[-5,15,-22],[-30,8,-14]).bone('jaw_right','head',[5,15,-22],[-36,-8,12]);
 for(const s of[-1,1]){const j='jaw_'+(s>0?'right':'left');m.cube(j,[s>0?2:-7,10,-35],[5,3,15],hide);for(const[i,h]of s>0?[[0,5],[2,2],[4,3]]:[[0,3],[3,4]])m.cube(j,[s>0?5:-7,13,-34+i*3],[2,h,2],tooth);}
 // forelimbs: elbows high and wide, hands planted far out. Two bones and a sinew each, with clots at the joints
 for(const s of[-1,1]){const n=s>0?'right':'left',k=s>0?1:.82;
  const f='leg_front_'+n;m.bone(f,'root',[s*17,42,-2]).bone(f+'_lower',f,[s*29,26,2]);
  strut(m,f,[s*17,44,-2],[s*30,27,3],Math.round(8*k),coldSlag,'upper_arm');strut(m,f,[s*16,37,-5],[s*28,24,-1],3,relic);strut(m,f,[s*20,45,5],[s*32,29,8],2,relic);
  lumps(m,f,[s*29-4,23,-1],[8,8,8],3,4,30+s);
  strut(m,f+'_lower',[s*30,27,2],[s*31,4,-15],Math.round(7*k),iron,'forearm');strut(m,f+'_lower',[s*35,26,3],[s*34,5,-13],3,relic);
  lumps(m,f+'_lower',[s*30-3,6,-14],[6,10,6],3,4,40+s);
  m.cube(f+'_lower',[s*30-5,0,-22],[10,5,11],coldSlag,{rot:[0,s*-14,0]});for(const i of[0,1,2])strut(m,f+'_lower',[s*(27+i*3),3,-20],[s*(24+i*6),1,-31+i],3,relic,'claw');
  const b='leg_back_'+n;m.bone(b,'root',[s*11,24,28]).bone(b+'_lower',b,[s*23,30,22]);
  strut(m,b,[s*9,24,30],[s*23,31,19],Math.round(8*k),coldSlag,'haunch');lumps(m,b,[s*22-4,26,17],[8,8,8],3,4,50+s);
  strut(m,b+'_lower',[s*23,30,20],[s*22,3,27],5,iron,'hind_shin');strut(m,b+'_lower',[s*26,28,23],[s*25,3,30],2,relic);
  m.cube(b+'_lower',[s*22-5,0,14],[9,4,15],coldSlag,{rot:[0,s*-16,0]});}
 return ground(m.pack())}
export function worldEnder(){const m=make('creeper_nether_star',9);
 m.bone('body','root',[0,30,24]).bone('torso','body',[0,34,24]).bone('core','torso',[0,46,0]).bone('neck','torso',[0,58,-6]).bone('look','neck',[0,44,-30]).bone('head','look',[0,44,-30],[4,0,3]);
 const T=(f,s,mat,o={})=>m.cube('torso',f,s,mat,o);
 // hips low, a great spine climbing to shoulders higher than the head; it dips again behind the fire, so nothing stands over the head
 const spine=[[0,24,46],[0,40,36],[0,54,28],[0,55,20],[0,47,14]];
 for(let i=1;i<spine.length;i++)strut(m,'torso',spine[i-1],spine[i],[11,13,13,10][i-1],coldSlag,'spine');
 for(const[i,p]of spine.entries())if(i&&i<3)T([-3,p[1]+3,p[2]],[5,9-i,5],relic,{name:'vertebra',rot:[-40+i*7,0,i%2?10:-8]});
 T([-14,26,26],[28,20,20],hide,{rot:[-34,6,0]});T([-10,16,38],[20,16,16],iron,{rot:[-18,-12,6]});lumps(m,'torso',[-15,18,24],[30,28,30],8,8,2);
 // the ribcage: the fire stands in the open chest, and three pairs of ribs close around it from the back,
 // each pair a step lower, with clear gaps between them
 for(const[x,y,w,h,a]of[[-16,30,14,26,9],[-6,32,13,33,-4],[5,29,12,30,-11]])m.cube('core',[x,y,5],[w,h,4],bank(fire,.5),{rot:[0,0,a]});
 m.cube('core',[-9,34,2],[18,16,3],fire,{rot:[0,0,6]});m.cube('core',[-4,48,2],[9,13,3],fire,{rot:[0,0,-14]});
 for(const[y,x]of[[65,24],[55,26],[45,24]])ribs(m,'torso',[[14,y+5,14],[x,y+2,2],[x-7,y-1,-9],[4,y-4,-11]],4,relic);
 // shoulders: two uneven heaps of slag over the ends of the cage
 for(const[s,y,d]of[[1,62,22],[-1,66,26]]){T([s*29-d/2,y,-8],[d,18,22],coldSlag,{rot:[10,s*18,s*-22]});T([s*34-7,y+10,-2],[14,12,14],iron,{rot:[-14,s*30,s*-34]});lumps(m,'torso',[s*29-d/2,y,-8],[d,22,22],7,7,60+s);}
 // the stacks on its back: one great leaning one, the rest broken
 for(const[x,y,z,s,h,a,c]of[[-17,64,20,11,24,-28,16],[10,66,18,8,14,-34,-20],[9,56,30,7,13,-44,-10],[14,48,34,6,11,-52,-22]]){const o={rot:[a,0,c],pivot:[x+s/2,y,z+s/2]};T([x,y,z],[s,h,s],iron,o);T([x-1,y+h-6,z-1],[s+2,3,s+2],coldSlag,o);T([x,y+h,z],[3,6,s],iron,o);T([x+s-3,y+h,z+s-3],[3,3,3],coldSlag,o);T([x+2,y+h-.5,z+2],[s-4,1,s-4],bank(fire,.7),o);}
 // seams where the fire climbs
 for(const[a,b]of[[[24,24,28],[17,44,30]],[[17,44,30],[21,52,22]],[[-20,20,36],[-15,38,40]],[[-15,38,40],[-20,50,30]],[[4,34,46],[-3,50,42]],[[-3,50,42],[3,66,33]]])strut(m,'torso',a,b,2,bank(fire,.7),'fissure');
 // the neck: thick, visible, reaching down and out from between the shoulders
 const neck=[[0,44,10],[0,40,-12],[0,39,-31]];
 for(let i=1;i<neck.length;i++)strut(m,'neck',neck[i-1],neck[i],[11,9][i-1],hide,'neck');
 // the head: long and low browed, two sparks in deep pits, not a sound
 m.cube('head',[-16,28,-53],[32,19,22],face(hide,{glow:1,pit:4}));
 m.cube('head',[-18,44,-52],[18,5,17],coldSlag,{rot:[0,8,-9]});m.cube('head',[1,43,-54],[17,5,18],coldSlag,{rot:[0,-6,14]});
 
 for(const[z,half,low,top]of[[-44,13,10,29],[-39,9,14,30],[-35,6,19,31]]){for(const s of[-1,1])strut(m,'head',[s*(half+1),top,z],[s*half,low+2,z],4,soot,'gullet');strut(m,'head',[-half,low+2,z],[half,low,z],4,soot,'gullet');
  for(const x of[-half+3,half-4])m.cube('head',[x,low+1,z-1],[2,3+(x>0?2:0),2],tooth,{name:'inner_tooth'});}
 m.cube('head',[-7,16,-33],[14,13,2],soot,{name:'maw'});m.cube('head',[-4,18,-34.5],[9,6,2],bank(fire,.5),{name:'maw_fire',rot:[0,0,24]});m.cube('head',[-2,20,-35],[4,3,2],fire,{name:'maw_fire',rot:[0,0,-18]});
 for(const[x,h,w]of[[-12,9,4],[-6,4,2],[-2,6,3],[5,3,2],[8,11,4]])m.cube('head',[x,29-h,-51],[w,h,w],tooth);
 // one slack jaw, wide as a gate: a post from each corner of the head and a single jawbone across the bottom,
 // hanging a little crooked and almost dragging
 m.bone('jaw','head',[0,33,-34]);
 for(const s of[-1,1]){const y=s>0?7:5;
  strut(m,'jaw',[s*15,36,-36],[s*19,19,-45],7,hide,'jaw_post');strut(m,'jaw',[s*19,20,-45],[s*17,y,-54],7,hide,'jaw_post');}
 m.cube('jaw',[-21,2,-59],[42,8,9],hide,{name:'chin',rot:[0,0,3]});
 for(const[x,h]of[[-14,7],[-9,10],[-4,4],[3,8],[9,5],[13,9]])m.cube('jaw',[x,9+Math.round(x*.05),-58],[3,h,3],tooth);
 // forelimbs like buttresses, elbows out, fists planted in front
 for(const s of[-1,1]){const n=s>0?'right':'left',k=s>0?1:1.15;
  const f='leg_front_'+n;m.bone(f,'root',[s*30,66,0]).bone(f+'_lower',f,[s*48,36,8]);
  strut(m,f,[s*30,70,0],[s*49,37,8],Math.round(14*k),coldSlag,'upper_arm');
  lumps(m,f,[s*47-6,33,2],[12,12,12],6,6,90+s);
  strut(m,f+'_lower',[s*49,38,7],[s*47,7,-16],Math.round(12*k),iron,'forearm');
  lumps(m,f+'_lower',[s*47-5,10,-10],[10,16,10],5,6,100+s);
  m.cube(f+'_lower',[s*47-9,0,-28],[18,9,18],coldSlag,{rot:[0,s*-12,0]});for(const i of[0,1,2])strut(m,f+'_lower',[s*(41+i*6),5,-26],[s*(39+i*9),2,-40+i*2],5,relic,'claw');
  const b='leg_back_'+n;m.bone(b,'root',[s*12,28,40]).bone(b+'_lower',b,[s*30,34,34]);
  strut(m,b,[s*10,28,42],[s*31,35,30],13,coldSlag,'haunch');lumps(m,b,[s*29-6,29,26],[12,12,12],3,6,110+s);
  strut(m,b+'_lower',[s*31,34,31],[s*29,5,40],9,iron,'hind_shin');m.cube(b+'_lower',[s*29-7,0,26],[14,6,20],coldSlag,{rot:[0,s*-18,0]});}
 return ground(m.pack())}
if(process.argv[1].endsWith('creeper_bosses.mjs'))[behemoth(),worldEnder()].forEach(write);
