// The skeleton's two bosses (#35), in the shapes the owner approved: the Netherite master, whose own spine is the
// bow, and the Ossuary Leviathan that swims in the ground. This adds what the game needs to the shapes, the warning
// parts and a dim edge for the night, and writes both looks (./install.sh skeleton_bosses).
import{finishLook}from'./kit.mjs';
import{mix}from'./kit.mjs';
import*as L from'./skeleton_lib.mjs';
import{master,hooks as mageHooks,ROSE,HOT,CORE}from'./skeleton_mage.mjs';
import{leviathan,hooks as deepHooks}from'./skeleton_leviathan.mjs';
import{animate,SPEEDS}from'./skeleton_boss_anims.mjs';

/** Fire of the family's magic: a bright core, the body color round it and a dark torn edge. Every pixel full or
 * empty. */
const flame=(core,mid,edge)=>(f,w,h,r)=>{const cut=[...Array(w)].map((_,x)=>Math.floor(h*.75*Math.abs(x-(w-1)/2)/w*1.6+r()*h*.22));
 return(x,y)=>{if(y<cut[x])return[0,0,0,0,0];const side=Math.abs(x-(w-1)/2)/(w/2),deep=(y-cut[x])/h;
  return[...(side>.6||deep<.14?edge:side<.3&&deep>.4?core:mid),1]}};
const rose=flame(CORE,HOT,[62,4,40]),cold=flame([232,250,255],[84,160,240],[22,48,120]);
/** A flame with a body: a sheet each way round a bright heart, standing on `at`. */
function tongue(m,bone,[x,y,z],w,h,mat,tilt=0){const o={rot:[0,0,tilt],pivot:[x,y,z]};
 m.cube(bone,[x-w/2,y,z-.5],[w,h,1],mat,{name:bone,...o});m.cube(bone,[x-.5,y,z-w/2],[1,h,w],mat,{name:bone,...o});
 const k=Math.max(2,Math.round(w*.4));m.cube(bone,[x-k/2,y,z-k/2],[k,Math.round(h*.4),k],mat,{name:bone,...o})}
/** A star of light: three crossed plates. */
function star(m,bone,[x,y,z],d,mat){for(const[i,size]of[[d,d,1],[1,d,d],[d,1,d]].entries())m.cube(bone,[x-size[0]/2,y-size[1]/2,z-size[2]/2],size,mat,{name:bone,rot:[0,i*20,45]})}

// ---- the warnings come in stages: the body, then the head, then the heart of the shot
export const FLAMES=[],LANCE={from:null,tip:null};
mageHooks.build=m=>{const B=n=>m.bones.find(b=>b.name==n),mid=c=>c.from.map((v,i)=>v+c.size[i]/2);
 const fire=(name,parent,at,w,h,tilt)=>{m.bone(name,parent,[...at]);tongue(m,name,at,w,h,rose,tilt);FLAMES.push(name)};
 // one: a few flames on the back of the bow, small at first. They grow as the shot comes
 const spurs=['torso','neck'].flatMap(n=>B(n).cubes.filter(c=>c.name=='spur').map(c=>[n,c]));
 for(const[i,[n,c]]of spurs.filter((_,i)=>i%2==1).entries())fire('warn_spine_'+i,n,mid(c),7+i,12+i*3,(i%2?1:-1)*9);
 // two: the skull takes fire
 const skull=B('head').cubes.find(c=>c.name=='skull'),[x,y,z]=mid(skull);
 fire('warn_skull_0','head',[x-3,y+5,z],6,14,12);fire('warn_skull_1','head',[x+3,y+5,z+1],7,19,-10);
 m.bone('warn_eyes','head',[x,y,z]);for(const s of[-1,1])m.cube('warn_eyes',[x+s*3-1.5,y-1,z-6.2],[3,3,1],()=>()=>[...CORE,1],{name:'warn_eyes'});
 // three: the heart behind the ribs bursts open, and the arrow on the string turns to light
 m.bone('warn_heart','soul',[...B('soul').pivot]);star(m,'warn_heart',B('soul').pivot,15,rose);
 const nock=B('arrow').pivot,tip=mid(B('arrow').cubes.find(c=>c.name=='arrow_head'));
 m.bone('warn_arrow','arrow',[...nock]);L.bar(m,'warn_arrow',nock,tip,3,()=>()=>[...CORE,1],'warn_arrow');star(m,'warn_arrow',tip,11,rose);
 // the soul lance is another thing: a spear of his own rib, drawn out of his chest
 const heart=B('soul').pivot,dir=tip.map((v,i)=>v-nock[i]),l=Math.hypot(...dir),d=dir.map(v=>v/l),on=k=>heart.map((v,i)=>v+d[i]*k);
 const white=()=>(a,b)=>[244,232,214,1],glow=()=>()=>[...CORE,1];
 m.bone('warn_lance','bow',[...heart]);L.bar(m,'warn_lance',on(-30),on(34),3.4,white,'warn_lance');
 for(const[k,w]of[[35,9],[39,7],[43,5],[47,3]]){const p=on(k);m.cube('warn_lance',p.map(v=>v-w/2),[w,w,w],k<40?glow:white,{name:'warn_lance',rot:[0,45,45],pivot:p})}
 for(const k of[-16,2,20])star(m,'warn_lance',on(k),9,rose);
 m.bone('warn_lance_fire','warn_lance',[...heart]);for(const k of[-22,-6,12,28])tongue(m,'warn_lance_fire',on(k),6,13,rose,0);
 m.bone('warn_lance_star','warn_lance',on(40));star(m,'warn_lance_star',on(40),19,rose);
 LANCE.from=heart;LANCE.tip=on(47)};
deepHooks.build=m=>{const B=n=>m.bones.find(b=>b.name==n),mid=c=>c.from.map((v,i)=>v+c.size[i]/2);
 // one and two: cold fire runs up one antler, then the other
 for(const n of['left','right']){const a='antler_'+n,b='warn_antler_'+n;m.bone(b,a,[...B(a).pivot]);
  for(const[i,c]of B(a).cubes.filter(c=>c.name=='tine'||c.name=='antler').entries())if(i%2==0){const p=mid(c);tongue(m,b,p,6+i%3,12+(i*7)%10,cold,(n=='left'?-1:1)*(i%4)*6)}}
 // three: the sockets fill, and the sinew between the antlers turns to light
 const skull=B('head').cubes.find(c=>c.name=='cranium'),[x,y,z]=mid(skull);
 m.bone('warn_skull','head',[x,y,z]);for(const s of[-1,1]){star(m,'warn_skull',[x+s*6.5,y+1,z-3],7,cold);tongue(m,'warn_skull',[x+s*5,y+6,z],6,16,cold,-s*18)}
 // What is built from places already on the model has to undo the Leviathan's smaller drawing (make's k).
 const K=.88,un=p=>p.map(v=>v/K);
 for(const n of['top','bottom']){const b='string_'+n,w='warn_'+b;m.bone(w,b,un(B(b).pivot));const c=B(b).cubes[0],long=c.size.indexOf(Math.max(...c.size));
  // a solid bar of light round the sinew, thick enough to read from the side
  const size=c.size.map((v,i)=>(i==long?v:3)/K);
  m.cube(w,c.from.map((v,i)=>(v+c.size[i]/2)/K-size[i]/2),size,()=>()=>[190,235,255,1],{name:w,pivot:un(c.pivot),rot:c.rotation})}
 // a glow where the arrow sits on the sinew, for the lance: it comes early and is as big as the skull
 {const at=un(B('arrow').pivot);m.bone('warn_nock','arrow',at);star(m,'warn_nock',at,25,cold);star(m,'warn_nock',at,13,()=>()=>[232,250,255,1]);
  for(const[w,h,tilt]of[[15,34,6],[11,25,-32],[11,23,38]])tongue(m,'warn_nock',at,w,h,cold,tilt)}
 // the soul lance is another thing: the jaws open and light climbs the spine, hump by hump, into the antlers
 for(let g=0;g<4;g++){const n='spine_'+g,w='warn_hump_'+g;m.bone(w,n,[...B(n).pivot]);
  for(const[i,c]of B(n).cubes.filter(c=>c.name=='vertebra').entries())if(i%2==0){const p=mid(c);star(m,w,[p[0],p[1]+c.size[1]/2+2,p[2]],9-g,cold);tongue(m,w,[p[0],p[1]+c.size[1]/2,p[2]],7-g,15-g*2,cold)}}
 m.bone('warn_maw','jaw',[...B('jaw').pivot]);for(const[k,w]of[[.35,9],[.62,12]]){const j=B('jaw').pivot;star(m,'warn_maw',[j[0],j[1]-22*k,j[2]-44*k],w,cold)}
 // swimming, the whole of it stands above the ground; the game draws it this much sunk (bodies.ground_sink)
 for(const b of m.bones)if(!['root','dig'].includes(b.name)&&!b.name.startsWith('dig_')){b.pivot=[b.pivot[0],b.pivot[1]+SINK,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+SINK,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+SINK,c.pivot[2]]}}};
export const SINK=24;

/** In the game a glow pixel has no strength: it is full or nothing. The faint upper edge that shows the outline at
 * night becomes a dim glow of its own color; anything fainter is left out. */
function solidGlow(m,dim){const g=m.glow;for(let k=0;k<g.length;k+=4){const a=g[k+3];
 if(a>190)g[k+3]=255;else if(a>=128){for(let i=0;i<3;i++)g[k+i]=Math.round(g[k+i]*dim);g[k+3]=255}else g.fill(0,k,k+4)}}

/** The long upper edges of the snout would glow as one white ruled line: dimmer there, and in pieces. */
function breakEdge(m,names){const boxes=m.bones.flatMap(b=>b.cubes).filter(c=>names.includes(c.name)).map(c=>[c.uv[0],c.uv[1],2*(c.size[0]+c.size[2]),c.size[1]+c.size[2]]);
 const done=new Set();for(const[x,y,w,h]of boxes)for(let v=y;v<y+h;v++)for(let u=x;u<x+w;u++){const at=(v*m.tw+u)*4;if(done.has(at)||!m.glow[at+3])continue;done.add(at);
  // gaps of uneven length along either way the face may run
  if((u*5+v*3+(u>>2)*7)%11<6)m.glow.fill(0,at,at+4);else for(let i=0;i<3;i++)m.glow[at+i]=Math.round(m.glow[at+i]*.4)}}

const skulls=['warn_skull_0','warn_skull_1','warn_eyes'];
const warnings=spines=>({netherite:{default:[spines,skulls,['warn_heart','warn_arrow']],soul_lance:[['warn_lance'],['warn_lance_fire',...spines],['warn_lance_star',...skulls]]},
 nether_star:{default:[['warn_antler_left'],['warn_antler_right'],['warn_skull','warn_string_top','warn_string_bottom']],
  soul_lance:[['warn_hump_3','warn_hump_2'],['warn_hump_1','warn_hump_0','warn_maw','warn_nock','warn_string_top','warn_string_bottom'],['warn_antler_left','warn_antler_right','warn_skull']]}});
export function settings(star){return{size:star?3.4:2.2,shadow:star?2.6:1.5,speeds:{walk:SPEEDS[+star]},
 strikes:{aimed_arrow:1,royal_guard:2,arrow_rain:1.5,soul_lance:1.5,bone_prison:1.5,enrage:1,collapse:1,rebuild:1.5,rebuild_cracked:4,...(star&&{spawn:2.5})},warnings:warnings(FLAMES.filter(n=>n.startsWith('warn_spine')))[star?'nether_star':'netherite'],
 parts:{holding_bow:{show:['bow']}},
 // the reaction to a hit moves the whole body
 hurt:{to_end:true},death:{red_ticks:10}}}
/** The bones the skull hangs from keep their cubes in bones of their own, so that all of a body can go and leave
 * the skull: scaling a bone takes its children with it. */
function leaves(m){for(const n of['body','dive','torso','neck','look']){const b=m.bones.find(b=>b.name==n);if(!b?.cubes.length)continue;
 m.bone(n+'_mass',n,[...b.pivot]);m.bones.find(b=>b.name==n+'_mass').cubes=b.cubes.splice(0)}}
export function boss(star){const m=star?leviathan():master();
 // the outline at night: a dim edge on what faces the sky
 L.rime(m,star?['antler','tine','vertebra','cranium','brow','snout','muzzle','cheek']:['spine','spur','brow','vertebra','shoulder','skull','page']);
 solidGlow(m,star?.8:.55);if(star)breakEdge(m,['snout','muzzle']);leaves(m);animate(m,star,{FLAMES,LANCE});check(m);return m}

/** Whatever shoots has its face, and the arrow on its string, turned to what it shoots at: straight ahead, which in
 * a model is toward -z. Read from the posed model just before the shot leaves. */
export function check(m){const at=(n,p)=>{const M=m.matrix(m.bones.find(b=>b.name==n));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const off=(v,where)=>{const a=Math.acos(-v[2]/Math.hypot(v[0],v[2]))*180/Math.PI;if(!(a<14))throw Error(`${m.id}: ${where} is ${a.toFixed()} degrees off the target`)};
 for(const[move,strike]of[['idle',.05],['walk',.75],['aimed_arrow',1],['arrow_rain',1.5],['soul_lance',1.5]]){m.pose=m.sample(move,strike-.05);
  const skull=m.bones.find(b=>b.name=='head').pivot,face=at('head',[skull[0],skull[1],skull[2]-10]).map((v,i)=>v-at('head',skull)[i]);
  off(face,move+' face');
  if(m.id.endsWith('star')){m.pose=null;continue}
  const arrow=m.bones.find(b=>b.name=='arrow'),head=arrow.cubes.find(c=>c.name=='arrow_head'),mid=head.from.map((v,i)=>v+head.size[i]/2);
  if(move!='soul_lance')off(at('arrow',mid).map((v,i)=>v-at('arrow',arrow.pivot)[i]),move+' arrow');
  m.pose=null}}
if(process.argv[1].endsWith('skeleton_bosses.mjs'))for(const star of[false,true]){const m=boss(star);
 finishLook(m,{look:'skeleton_'+(star?'nether_star':'netherite'),settings:settings(star),swapped:true});}
