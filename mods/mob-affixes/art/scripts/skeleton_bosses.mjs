// The skeleton's two bosses (#35), in the shapes the owner approved: the Netherite master, whose own spine is the
// bow, and the Ossuary Leviathan that swims in the ground. This adds what the game needs to the shapes, the warning
// parts and a dim edge for the night, and writes both looks (./install.sh skeleton_bosses).
import{finishLook}from'./kit.mjs';
import{mix}from'./kit.mjs';
import*as L from'./skeleton_lib.mjs';
import{master,hooks as mageHooks,ROSE,HOT,CORE}from'./skeleton_mage.mjs';
import{leviathan,hooks as deepHooks}from'./skeleton_leviathan.mjs';
import{animate,SPEEDS}from'./skeleton_boss_anims.mjs';

/** Fire of the family's magic: bright at the root, torn and thin toward the tip. Every pixel full or empty. */
const flame=(hot,mid,pale)=>(f,w,h,r)=>{const cut=[...Array(w)].map((_,x)=>Math.floor(r()*h*.55*(Math.abs(x-(w-1)/2)/w+.45))),g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{if(y<cut[x]||g[y*w+x]<.3*(1-y/h))return[0,0,0,0,0];const k=y/Math.max(1,h-1),core=Math.abs(x-(w-1)/2)<w*.22&&k>.45;return[...(core?pale:mix(mid,hot,k)),1]}};
const rose=flame(HOT,ROSE,CORE),cold=flame([150,214,255],[52,120,214],[232,250,255]);
/** A tongue of it, two sheets crossed so that it has a body from every side, standing on `at`. */
function tongue(m,bone,[x,y,z],w,h,mat,tilt=0){const o={rot:[0,0,tilt],pivot:[x,y,z]};
 m.cube(bone,[x-w/2,y,z-.5],[w,h,1],mat,{name:bone,...o});m.cube(bone,[x-.5,y,z-w/2],[1,h,w],mat,{name:bone,...o})}
/** A star of light: three crossed plates. */
function star(m,bone,[x,y,z],d,mat){for(const[i,size]of[[d,d,1],[1,d,d],[d,1,d]].entries())m.cube(bone,[x-size[0]/2,y-size[1]/2,z-size[2]/2],size,mat,{name:bone,rot:[0,i*20,45]})}

// ---- the warnings come in three stages: the body, then the head, then the heart of the shot
mageHooks.build=m=>{const B=n=>m.bones.find(b=>b.name==n),mid=c=>c.from.map((v,i)=>v+c.size[i]/2);
 // one: flames stand up from the spurs along the back of the bow
 m.bone('warn_spine','torso',[...B('torso').pivot]);
 const spurs=['torso','neck'].flatMap(n=>B(n).cubes.filter(c=>c.name=='spur'));
 for(const[i,c]of spurs.entries())tongue(m,'warn_spine',mid(c),6+(i%2)*2,13+(i*5)%8,rose,(i%3-1)*14);
 // two: the skull takes fire, a crown of it over the brow and more out of the jaw
 const skull=B('head').cubes.find(c=>c.name=='skull'),[x,y,z]=mid(skull);
 m.bone('warn_skull','head',[x,y,z]);for(const[dx,h,dz]of[[-6,13,0],[-2,19,-2],[3,16,1],[7,11,-1]])tongue(m,'warn_skull',[x+dx,y+4,z+dz],5,h,rose,-dx*2);
 for(const s of[-1,1])m.cube('warn_skull',[x+s*3-1.5,y-1,z-6.2],[3,3,1],()=>()=>[...CORE,1],{name:'warn_skull'});
 // three: the heart behind the ribs bursts open, and a great arrow of light lies on the string
 m.bone('warn_heart','soul',[...B('soul').pivot]);star(m,'warn_heart',B('soul').pivot,19,rose);
 const nock=B('arrow').pivot,tip=mid(B('arrow').cubes.find(c=>c.name=='arrow_head'));
 m.bone('warn_arrow','arrow',[...nock]);L.bar(m,'warn_arrow',nock,tip,3,()=>()=>[...CORE,1],'warn_arrow');star(m,'warn_arrow',tip,11,rose)};
deepHooks.build=m=>{const B=n=>m.bones.find(b=>b.name==n),mid=c=>c.from.map((v,i)=>v+c.size[i]/2);
 // one and two: cold fire runs up one antler, then the other
 for(const n of['left','right']){const a='antler_'+n,b='warn_antler_'+n;m.bone(b,a,[...B(a).pivot]);
  for(const[i,c]of B(a).cubes.filter(c=>c.name=='tine'||c.name=='antler').entries())if(i%2==0){const p=mid(c);tongue(m,b,p,6+i%3,12+(i*7)%10,cold,(n=='left'?-1:1)*(i%4)*6)}}
 // three: the sockets fill, and the sinew between the antlers turns to light
 const skull=B('head').cubes.find(c=>c.name=='cranium'),[x,y,z]=mid(skull);
 m.bone('warn_skull','head',[x,y,z]);for(const s of[-1,1]){star(m,'warn_skull',[x+s*6.5,y+1,z-3],7,cold);tongue(m,'warn_skull',[x+s*5,y+6,z],6,16,cold,-s*18)}
 for(const n of['top','bottom']){const b='string_'+n,w='warn_'+b;m.bone(w,b,[...B(b).pivot]);const c=B(b).cubes[0];m.cube(w,c.from,c.size,cold,{name:w,pivot:c.pivot,rot:c.rotation,inflate:c.inflate+1})}
 // swimming, the whole of it stands above the ground; the game draws it this much sunk (bodies.ground_sink)
 for(const b of m.bones)if(!['root','dig'].includes(b.name)&&!b.name.startsWith('dig_')){b.pivot=[b.pivot[0],b.pivot[1]+SINK,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+SINK,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+SINK,c.pivot[2]]}}};
export const SINK=24;

/** In the game a glow pixel has no strength: it is full or nothing. The faint upper edge that shows the outline at
 * night becomes a dim glow of its own color; anything fainter is left out. */
function solidGlow(m){const g=m.glow;for(let k=0;k<g.length;k+=4){const a=g[k+3];
 if(a>190)g[k+3]=255;else if(a>=128){for(let i=0;i<3;i++)g[k+i]=Math.round(g[k+i]*.55);g[k+3]=255}else g.fill(0,k,k+4)}}

const WARNINGS={netherite:[['warn_spine'],['warn_skull'],['warn_heart','warn_arrow']],
 nether_star:[['warn_antler_left'],['warn_antler_right'],['warn_skull','warn_string_top','warn_string_bottom']]};
export function settings(star){return{size:star?3.4:2.2,shadow:star?2.6:1.5,speeds:{walk:SPEEDS[+star]},
 strikes:{aimed_arrow:1,arrow_rain:1.5,soul_lance:1.5},warnings:{default:WARNINGS[star?'nether_star':'netherite']},
 parts:{holding_bow:{show:['bow']}}}}
export function boss(star){const m=star?leviathan():master();
 // the outline at night: a dim edge on what faces the sky
 if(!star)L.rime(m,['spine','spur','brow','vertebra','shoulder','skull','page']);
 solidGlow(m);animate(m,star);return m}
if(process.argv[1].endsWith('skeleton_bosses.mjs'))for(const star of[false,true]){const m=boss(star);
 finishLook(m,{look:'skeleton_'+(star?'nether_star':'netherite'),settings:settings(star),swapped:true});}
