// The creeper's two bosses (#30): the Bloodfire Behemoth (Netherite) and the World-Ender (Nether Star), in the
// shapes the owner approved. Writes their looks to out/ (install.sh creeper_bosses copies them).
// +X is the mob's right. The jaws are never animated: they hang open and still.
import{Model,tooth}from'./kit.mjs';
import{strut,knuckle,lumps as clots,embers}from'./boss_kit.mjs';
import{rim,bank,face,ground,writeLook,soot,fire}from'./creeper_lib.mjs';
import{crust,grain,banded,furnace,tongue}from'./creeper_boss_skin.mjs';
import{animate,SPEEDS}from'./creeper_boss_anims.mjs';
const hide=rim(crust([46,41,42],{ember:.012,ash:.05}),.14,0),coldSlag=rim(crust([51,46,46],{size:7,ash:.1,ember:.006}),.15,0),
 iron=rim(banded([52,48,51]),.15,0),relic=rim(grain([90,80,71],[50,43,40]),.12,0);
function make(id,seed){const m=new Model(id,512,id.endsWith('star')?512:256,seed);m.bone('root',null,[0,0,0]);return m}
const lumps=(m,bone,from,size,n,s,seed)=>clots(m,bone,from,size,n,s,seed,[coldSlag,iron]);
/** Flames over a chimney's mouth, shown as a warning. They lean with the stack. */
function plume(m,n,x,y,z,s,h,o){m.bone('warn_chimney_'+n,'torso',[x+s/2,y+h,z+s/2]);const b='warn_chimney_'+n,T=(f,sz)=>m.cube(b,f,sz,tongue,{name:b,...o});
 // two sheets of flame crossed over the mouth, high enough to be seen past the shoulders
 const w=s+1,mid=s/2,high=Math.round(s*2.4);
 T([x+mid-w/2,y+h-.5,z+mid-.5],[w,high,1]);T([x+mid-.5,y+h-.5,z+mid-w/2],[1,high,w]);}
/** The fire that bursts out of the chest and the back, three sizes that come on one after another: the warning seen
 * from furthest. Each is crossed sheets, so that it has a body from every side. chest and back: [y, z, sizes]. */
function blaze(m,chest,back){for(let i=0;i<3;i++){const b='warn_fire_'+(i+1);m.bone(b,'torso',[0,chest.y,chest.z]);
  const T=(f,s,o={})=>m.cube(b,f,s,tongue,{name:b,...o}),[w,h]=chest.sizes[i],[d,tall]=back.sizes[i];
  T([-w/2,chest.y,chest.z-i*.5],[w,h,1]);
  for(const s of[-1,1])T([s*w*.3-w*.2,chest.y-2,chest.z+1],[Math.round(w*.4),Math.round(h*.75),1],{rot:[0,s*50,s*-8]});
  T([-.5,back.y,back.z-d/2],[1,tall,d]);
  for(const s of[-1,1])T([s*w*.25-.5,back.y-3,back.z-d*.3],[1,Math.round(tall*.7),Math.round(d*.7)],{rot:[0,s*28,s*14]});
  T([-w*.3,back.y-2,back.z+d*.2],[Math.round(w*.6),Math.round(tall*.8),1]);}}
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
 m.cube('core',[-9,27,-5],[18,14,3],furnace(.75));m.cube('core',[-5,30,-9],[8,7,4],face(relic,{spark:0,pit:3}),{rot:[0,0,22]});
 for(const[x,z]of[[-9,-11],[-4.5,-13],[3,-13],[8,-11]])strut(m,'torso',[x*1.1,42,-10],[x*.85,26,z],2,iron,'grate');
 strut(m,'torso',[-13,42,-10],[0,44,-14],4,coldSlag,'brow');strut(m,'torso',[0,44,-14],[13,41,-10],4,coldSlag,'brow');
 strut(m,'torso',[-10,26,-11],[11,25,-11],3,coldSlag,'sill');
 // chimneys, raked back
 let stack=0;
 for(const[x,z,s,h,a]of[[2,5,8,15,-30],[-10,14,6,11,-40],[0,27,5,7,-52]]){const y=44-(z-5)*.6,o={rot:[a,0,x>0?-7:8],pivot:[x+s/2,y,z+s/2]};T([x,y,z],[s,h,s],coldSlag,o);T([x-1,y+h-4,z-1],[s+2,2,s+2],iron,o);T([x,y+h,z],[2,3,s],coldSlag,o);T([x+1,y+h-.5,z+1],[s-2,1,s-2],bank(fire,.6),o);
  plume(m,++stack,x,y,z,s,h,o);}
 // head: hung low on a long neck under the chest, silent
 for(const s of[-1,1])strut(m,'neck',[s*3,28,-10],[s*3,21,-24],3,relic,'neck_cord');strut(m,'neck',[0,32,-10],[0,24,-22],6,hide,'neck');
 m.cube('head',[-7,14,-32],[14,11,12],face(hide,{glow:.9,pit:3}));
 m.cube('head',[-9,23,-31],[7,3,8],coldSlag,{rot:[0,12,-14]});m.cube('head',[2,22,-32],[7,3,8],coldSlag,{rot:[0,-10,18]});
 for(const[x,l]of[[-6,4],[-2,2],[4,5]])m.cube('head',[x,14-l,-31],[2,l,2],tooth);
 // one slack jaw, hanging crooked: two halves that share their turn, joined at the chin
 m.bone('jaw_left','head',[0,15,-22],[-33,0,-5]).bone('jaw_right','head',[0,15,-22],[-33,0,-5]);
 m.cube('jaw_right',[-7,9.5,-36],[14,3,3],hide,{name:'chin'});
 for(const s of[-1,1]){const j='jaw_'+(s>0?'right':'left');m.cube(j,[s>0?2:-7,10,-35],[5,3,15],hide);for(const[i,h]of s>0?[[0,5],[2,2],[4,3]]:[[0,3],[3,4]])m.cube(j,[s>0?5:-7,13,-34+i*3],[2,h,2],tooth);}
 // forelimbs: elbows high and wide, hands planted far out. Two bones and a sinew each, with clots at the joints
 for(const s of[-1,1]){const n=s>0?'right':'left',k=s>0?1:.82;
  const f='leg_front_'+n;m.bone(f,'root',[s*17,42,-2]).bone(f+'_lower',f,[s*29,26,2]);
  knuckle(m,f,[s*17,43,-2],Math.round(8*k),coldSlag);knuckle(m,f,[s*29,26,2],Math.round(7*k),iron);
  strut(m,f,[s*17,44,-2],[s*30,27,3],Math.round(8*k),coldSlag,'upper_arm');strut(m,f,[s*16,37,-5],[s*28,24,-1],3,relic);strut(m,f,[s*20,45,5],[s*32,29,8],2,relic);
  lumps(m,f,[s*29-4,23,-1],[8,8,8],3,4,30+s);
  strut(m,f+'_lower',[s*30,27,2],[s*31,4,-15],Math.round(7*k),iron,'forearm');strut(m,f+'_lower',[s*35,26,3],[s*34,5,-13],3,relic);
  lumps(m,f+'_lower',[s*30-3,6,-14],[6,10,6],3,4,40+s);
  const F=f+'_foot';m.bone(F,f+'_lower',[s*31,4,-15]);
  m.cube(F,[s*30-5,0,-22],[10,5,11],coldSlag,{rot:[0,s*-14,0]});for(const i of[0,1,2])strut(m,F,[s*(27+i*3),3,-20],[s*(24+i*6),1,-31+i],3,relic,'claw');
  const b='leg_back_'+n;m.bone(b,'root',[s*11,24,28]).bone(b+'_lower',b,[s*23,30,22]);
  knuckle(m,b,[s*11,24,28],Math.round(8*k),coldSlag);knuckle(m,b,[s*23,30,21],Math.round(7*k),iron);
  strut(m,b,[s*9,24,30],[s*23,31,19],Math.round(8*k),coldSlag,'haunch');lumps(m,b,[s*22-4,26,17],[8,8,8],3,4,50+s);
  strut(m,b+'_lower',[s*23,30,20],[s*22,3,27],5,iron,'hind_shin');strut(m,b+'_lower',[s*26,28,23],[s*25,3,30],2,relic);
  m.bone(b+'_foot',b+'_lower',[s*22,3,27]);m.cube(b+'_foot',[s*22-5,0,14],[9,4,15],coldSlag,{rot:[0,s*-16,0]});}
 // ---- warnings, in the order of the family: the mouth, the ribs, the chimneys. The fuse starts at the core
 m.bone('warn_core','torso',[0,34,-6]).bone('warn_ribs','torso',[0,34,-4]).bone('warn_mouth','head',[0,15,-28]);
 m.cube('warn_core',[-8,28,-6],[16,12,1],furnace(1),{name:'warn_core'});
 for(const[z,y,w,low]of[[-8,44,17,27],[2,45,19,24],[12,42,17,22]])ribs(m,'warn_ribs',[[3,y-2.5,z-.5],[w-1,y-6,z+.5],[w-1,(y+low)/2-3,z+2],[w-6,low+1,z+3]],2,tongue);
 m.cube('warn_mouth',[-5,13,-31.5],[10,3,7],furnace(1),{name:'warn_mouth'});m.cube('warn_mouth',[-4,9,-30],[8,4,1],tongue,{name:'warn_mouth'});
 for(const x of[-6,4])m.cube('warn_mouth',[x,13.2,-33],[2,1,1],furnace(1),{name:'warn_mouth'});
 m.bone('warn_jaw','jaw_right',[0,13,-28]);m.cube('warn_jaw',[-6,11,-36.6],[12,2,1],furnace(1),{name:'warn_jaw'});m.cube('warn_jaw',[-5,12.6,-34],[10,1,9],furnace(1),{name:'warn_jaw'});
 blaze(m,{y:25,z:-15,sizes:[[14,18],[26,34],[38,52]]},{y:41,z:12,sizes:[[18,12],[30,28],[42,46]]});
 return glowing(ground(m.pack()))}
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
 m.cube('core',[-9,34,2],[18,16,3],furnace(.75),{rot:[0,0,6]});m.cube('core',[-4,48,2],[9,13,3],furnace(.75),{rot:[0,0,-14]});
 for(const[y,x]of[[65,24],[55,26],[45,24]])ribs(m,'torso',[[14,y+5,14],[x,y+2,2],[x-7,y-1,-9],[4,y-4,-11]],4,relic);
 // shoulders: two uneven heaps of slag over the ends of the cage
 for(const[s,y,d]of[[1,62,22],[-1,66,26]]){T([s*29-d/2,y,-8],[d,18,22],coldSlag,{rot:[10,s*18,s*-22]});T([s*34-7,y+10,-2],[14,12,14],iron,{rot:[-14,s*30,s*-34]});lumps(m,'torso',[s*29-d/2,y,-8],[d,22,22],7,7,60+s);}
 // the stacks on its back: one great leaning one, the rest broken
 let stack=0;
 for(const[x,y,z,s,h,a,c]of[[-17,64,20,11,24,-28,16],[10,66,18,8,14,-34,-20],[9,56,30,7,13,-44,-10],[14,48,34,6,11,-52,-22]]){const o={rot:[a,0,c],pivot:[x+s/2,y,z+s/2]};T([x,y,z],[s,h,s],iron,o);T([x-1,y+h-6,z-1],[s+2,3,s+2],coldSlag,o);T([x,y+h,z],[3,6,s],iron,o);T([x+s-3,y+h,z+s-3],[3,3,3],coldSlag,o);T([x+2,y+h-.5,z+2],[s-4,1,s-4],bank(fire,.7),o);
  plume(m,++stack,x,y,z,s,h,o);}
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
  knuckle(m,f,[s*30,68,0],Math.round(13*k),coldSlag);knuckle(m,f,[s*48,37,8],Math.round(12*k),iron);
  strut(m,f,[s*30,70,0],[s*49,37,8],Math.round(14*k),coldSlag,'upper_arm');
  lumps(m,f,[s*47-6,33,2],[12,12,12],6,6,90+s);
  strut(m,f+'_lower',[s*49,38,7],[s*47,7,-16],Math.round(12*k),iron,'forearm');
  lumps(m,f+'_lower',[s*47-5,10,-10],[10,16,10],5,6,100+s);
  const F=f+'_foot';m.bone(F,f+'_lower',[s*47,7,-16]);
  m.cube(F,[s*47-9,0,-28],[18,9,18],coldSlag,{rot:[0,s*-12,0]});for(const i of[0,1,2])strut(m,F,[s*(41+i*6),5,-26],[s*(39+i*9),2,-40+i*2],5,relic,'claw');
  const b='leg_back_'+n;m.bone(b,'root',[s*12,28,40]).bone(b+'_lower',b,[s*30,34,34]);
  knuckle(m,b,[s*12,29,40],12,coldSlag);knuckle(m,b,[s*30,34,32],11,iron);
  strut(m,b,[s*10,28,42],[s*31,35,30],13,coldSlag,'haunch');lumps(m,b,[s*29-6,29,26],[12,12,12],3,6,110+s);
  strut(m,b+'_lower',[s*31,34,31],[s*29,5,40],9,iron,'hind_shin');
  m.bone(b+'_foot',b+'_lower',[s*29,5,40]);m.cube(b+'_foot',[s*29-7,0,26],[14,6,20],coldSlag,{rot:[0,s*-18,0]});}
 // ---- warnings: the mouth, the ribs, the chimneys one by one
 m.bone('warn_core','torso',[0,45,1]).bone('warn_ribs','torso',[0,55,-4]).bone('warn_mouth','head',[0,22,-36]);
 m.cube('warn_core',[-8,35,1],[16,14,1],furnace(1),{name:'warn_core',rot:[0,0,6]});m.cube('warn_core',[-4,49,1],[8,12,1],furnace(1),{name:'warn_core',rot:[0,0,-14]});
 for(const[y,x]of[[65,24],[55,26],[45,24]])ribs(m,'warn_ribs',[[14,y+2,13],[x-2.5,y-1,2],[x-9.5,y-4,-9],[5,y-7,-10]],2,tongue);
 m.cube('warn_mouth',[-12,16,-36.5],[24,13,1],furnace(1),{name:'warn_mouth'});m.cube('warn_mouth',[-9,28,-47],[18,1,11],furnace(1),{name:'warn_mouth'});
 // embers along both lips, in front of the teeth, where they are seen from low down
 m.cube('warn_mouth',[-14,27.5,-53.6],[28,2,1],furnace(1),{name:'warn_mouth'});
 m.bone('warn_jaw','jaw',[0,10,-55]);m.cube('warn_jaw',[-19,7,-59.8],[38,2,1],furnace(1),{name:'warn_jaw',rot:[0,0,3]});m.cube('warn_jaw',[-18,9.4,-57.5],[36,1,6],furnace(1),{name:'warn_jaw',rot:[0,0,3]});
 blaze(m,{y:42,z:-13,sizes:[[22,28],[38,50],[54,72]]},{y:56,z:18,sizes:[[30,22],[46,44],[60,66]]});
 return glowing(ground(m.pack()))}
/** The night outline: dim embers on the upper edges, none on the parts that are fire or a warning already. */
const glowing=m=>embers(m,[168,88,44],.72,31,b=>b.startsWith('warn')||b=='core');
const stacks=(from,to)=>[...Array(to-from)].map((_,i)=>'warn_chimney_'+(from+i+1));
/** The settings file of TIERS.md. Three stages, the chest and back fire larger at each; a fuse climbs to the jaw. */
export function settings(star){
 const n=star?4:3,half=Math.ceil(n/2),
  warn=[['warn_mouth','warn_jaw','warn_fire_1'],['warn_ribs','warn_fire_2',...stacks(0,half)],['warn_fire_3',...stacks(half,n)]],
  fuse=[['warn_core','warn_fire_1'],['warn_ribs','warn_fire_2',...stacks(0,half)],['warn_fire_3',...stacks(half,n),'warn_mouth','warn_jaw']];
 return{size:star?3.5:2.2,shadow:star?3.2:2,speeds:{walk:SPEEDS[+star]},strikes:{cataclysm:2,pulse:1.5,magma_breath:1.5,fissure:1.5,lunge:1.5,ember_spit:1,headbutt:.5,enrage:1,relight:1.25,spawn:2.5},
  warnings:{default:warn,fuse,cataclysm:fuse,pulse:fuse,
  // a blow and the catching of its fire aren't made of fire
  headbutt:[['warn_mouth','warn_jaw']],relight:fuse,spawn:[[],['warn_mouth','warn_jaw'],['warn_fire_1','warn_fire_2','warn_fire_3']]},parts:{}};
}
export const boss=star=>{const m=star?worldEnder():behemoth();animate(m,star);return m};
if(process.argv[1].endsWith('creeper_bosses.mjs'))for(const star of[false,true])writeLook(boss(star),settings(star));
