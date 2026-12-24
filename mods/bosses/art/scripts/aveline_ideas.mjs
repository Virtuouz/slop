// Three rough body plans for the scythe woman, few boxes and flat colours, next to a player.
import{Model,stone}from'../../../mob-affixes/art/scripts/kit.mjs';import{line,stack,beside,steve,DAY}from'./aveline_lib.mjs';
const OUT=process.env.OUT||'/tmp/claude-1000/s/583644040673/scratchpad/newbosses/out/';
const flat=c=>stone(c,c,{edge:.85});
const DARK=flat([58,46,46]),CLOTH=flat([120,112,112]),HAIR=flat([196,218,226]),WOOD=flat([120,94,72]),IRON=flat([52,52,60]),PALE=flat([214,212,206]),
 EYE=()=>()=>[255,140,30,1];
function rough(name,draw){const m=new Model(name,256,256,3);m.bone('root',null,[0,0,0]);
 /** A bar from a to b. */
 const bar=(a,b,t,mat)=>{const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.max(1,Math.round(l));
  m.cube('root',[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{rot:[Math.asin(d[2]/l)*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI]})};
 const path=(pts,t,mat,end=t)=>{for(let i=1;i<pts.length;i++)bar(pts[i-1],pts[i],Math.max(1,Math.round(t+(end-t)*(i-1)/Math.max(1,pts.length-2))),mat)};
 const box=(f,s,mat,o)=>m.cube('root',f,s,mat,o);
 const head=(x,y,z)=>{box([x-3,y,z-3],[6,7,6],PALE);box([x-3.5,y+1,z-3.6],[4,7,2],DARK);box([x-2,y+3,z-4],[2,1,1],EYE);box([x-3.5,y+6,z-3],[7,2,7],HAIR)};
 draw({bar,path,box,head});return m.pack()}
// A: an upright duelist, narrow, legs apart, the scythe resting on her shoulder, the tails falling and lifting
const A=rough('a',({path,box,head})=>{for(const s of[-1,1])path([[4*s,0,s],[3*s,11,-1],[2*s,21,0]],3,DARK);
 box([-4,20,-3],[8,5,6],DARK);box([-2.5,25,-2],[5,5,4],CLOTH);box([-5,29,-3],[10,6,6],DARK);head(0,35,0);
 for(const s of[-1,1])path([[2.5*s,24,3],[5*s,13,5],[6*s,3,7]],4,CLOTH,3);
 for(const s of[-1,1])path([[4*s,41,2],[12*s,37,5],[15*s,24,6],[15*s,13,8],[20*s,9,9],[27*s,14,10]],4,HAIR,2);
 path([[5,32,0],[11,26,-2],[7,26,-7]],2,DARK);path([[-5,32,0],[-9,25,-1],[-9,17,-3]],2,DARK);
 path([[5,14,-12],[9,36,-2],[15,58,7]],2,WOOD);path([[15,58,7],[11,62,0],[9,58,-9],[9,50,-13]],3,IRON,1)});
// B: a wader on long bent-back legs, the body far forward, the scythe dragged low behind, the tails arched over her back
const B=rough('b',({path,box,head})=>{for(const s of[-1,1])path([[5*s,0,1],[4*s,9,9],[4*s,18,-1],[2.5*s,25,7]],3,DARK);
 box([-4,23,3],[8,6,8],CLOTH);path([[0,27,7],[0,29,-3],[0,31,-9]],7,DARK,6);head(0,29,-13);
 for(const s of[-1,1])path([[3*s,29,9],[5*s,18,16],[4*s,6,20]],3,CLOTH,2);
 for(const s of[-1,1])path([[3*s,36,-10],[6*s,46,-2],[9*s,48,10],[11*s,43,21],[10*s,34,27],[12*s,27,33]],4,HAIR,2);
 path([[5,31,-7],[10,20,-3],[11,13,4]],2,DARK);path([[-5,31,-7],[-8,20,-14],[-7,9,-17]],2,DARK);
 path([[12,18,-14],[11,12,6],[10,4,30]],2,WOOD);path([[10,4,30],[10,12,33],[10,16,27],[10,13,21]],3,IRON,1)});
// C: a floating bell of shroud without legs, the scythe laid across behind her shoulders, the tails rising like smoke
const C=rough('c',({path,box,head})=>{box([-9,6,-6],[18,7,12],CLOTH);box([-7,13,-5],[14,8,10],CLOTH);box([-5,21,-4],[10,8,8],CLOTH);box([-6,29,-3],[12,6,6],DARK);
 for(const[x,z]of[[-7,-4],[-3,3],[1,-5],[6,1],[4,4],[-6,3]])path([[x,7,z],[x*1.15,1,z*1.2+2]],3,DARK);head(0,35,0);
 for(const s of[-1,1])path([[4*s,42,1],[9*s,48,3],[8*s,56,5],[13*s,62,6],[11*s,69,8]],4,HAIR,1);
 for(const s of[-1,1])path([[6*s,33,0],[13*s,31,2],[18*s,36,3]],2,DARK);
 path([[-24,31,4],[0,36,4],[26,41,4]],2,WOOD);path([[26,41,4],[27,35,-3],[24,27,-7],[18,23,-8]],3,IRON,1)});
const P=steve(),row=(yaw,o)=>line([[P,'PLAYER'],[A,'A  THE DUELIST'],[B,'B  THE WADER'],[C,'C  THE BELL']],{yaw,W:1600,H:520,scale:6,gap:9,...DAY,...o});
stack(OUT+'scythe_woman_ideas.png',1600,[row(205,{label:'THREE QUARTER'}),row(270,{label:'SIDE',gap:7,scale:5.8})]);
