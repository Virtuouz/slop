// The Crimson Matriarch (Netherite) and the Thousandfold Maw (Nether Star) as the game draws them (#36): the two
// approved shapes, what lights up before an attack, the outline at night and the settings. See ../TIERS.md.
import fs from'node:fs';
import{png,rng}from'./lib.mjs';
import{sh}from'./kit.mjs';
import*as L from'./spider_lib.mjs';
import{matriarch,QUARTERS}from'./spider_matriarch.mjs';
import{maw}from'./spider_star.mjs';
import{check}from'./spider_boss_anims.mjs';
import*as QUEEN from'./spider_matriarch_moves.mjs';
import*as MAW from'./spider_maw_moves.mjs';

// ---- warnings. Sickly white and, on her, crimson: strong only before an attack.
const hot=(c)=>(f,w,h,r)=>(x,y)=>[...sh(c,.85+r()*.3),1];
const seamGlow=(f,w,h,r)=>(x,y)=>{const n=Math.min(w,h),a=w<=h?x:y;return[...sh(n>2&&(a==0||a==n-1)?[96,6,22]:[230,34,60],.85+r()*.25),1]};
const white=hot([222,255,214]),red=hot([232,34,62]),pale=hot([255,214,220]);
function warnMatriarch(m,{y0,z,turn,rest}){
 const B=(b,f,s,mat,o={})=>m.cube(b,f,s,mat,{name:b,...o});
 // the mouth she has behind the face: raw, ringed with teeth; it glows last
 const gum=(f,w,h,r)=>(x,y)=>{const d=Math.hypot((x-(w-1)/2)/(w/2),(y-(h-1)/2)/(h/2));return[...sh(d<.34?[14,5,9]:[116,24,40],.7+r()*.45),0]};
 m.bone('gape','head',[0,y0+13,z+2]);
 B('gape',[-8,y0+4,z+1.2],[16,18,1],gum,turn);
 m.bone('warn_maw','head',[0,y0+13,z+2]);
 B('warn_maw',[-8,y0+4,z+.7],[16,18,1],(f,w,h,r)=>(x,y)=>{const d=Math.hypot((x-(w-1)/2)/(w/2),(y-(h-1)/2)/(h/2));return f=='north'&&d>.28&&d<.74?[...sh([255,70,80],.8+r()*.35),1]:L.HOLE},turn);
 // the teeth round it, leaning back with the face so that none shows through while it is shut
 const c=Math.cos(14*Math.PI/180),n=Math.sin(14*Math.PI/180),py=y0+4,pz=z+3,tooth=(f,w,h,r)=>(x,y)=>[...sh([214,204,180],.85+r()*.2),0];
 for(let i=0;i<14;i++){const a=i/14*Math.PI*2,dy=y0+13+Math.cos(a)*6-py,dz=z+1.5-pz,p=[Math.sin(a)*5.6,py+dy*c-dz*n,pz+dy*n+dz*c];
  m.cube('gape',[p[0]-.5,p[1]-2,p[2]-.5],[1,4,1],tooth,{name:'tooth',rot:[0,0,-a*180/Math.PI]});}
 // the cuts along which the face will part; they travel with the quarters. First a narrow crack with a dim core,
 // then a bright core that runs out from the middle, then nearly white to the corners
 const crack=(f,w,h,r)=>(x,y)=>{const across=w<=h?x:y,n=Math.min(w,h),edge=n>2&&(across==0||across==n-1);return[...sh(edge?[96,6,22]:[206,30,56],.85+r()*.25),1]};
 const core=c=>(f,w,h,r)=>(x,y)=>[...sh(c,.9+r()*.2),1];
 for(const[n,sx,sy]of QUARTERS){const q=n.slice(5),b='warn_face_'+q,v=sy>0?y0+13:y0+2;m.bone(b,n,[0,y0+13,z]);
  B(b,[sx>0?0:-3,v,z-1.3],[3,11,1],crack,turn);B(b,[sx>0?0:-9,sy>0?y0+13:y0+10,z-1.35],[9,3,1],crack,turn);
  for(const[k,len,color]of[[2,6,[255,104,116]],[3,11,[255,222,224]]]){const c='warn_core'+k+'_'+q;m.bone(c,n,[0,y0+13,z]);
   B(c,[sx>0?1:-2,sy>0?y0+13:y0+13-len,z-1.5-k*.1],[1,len,1],core(color),turn);B(c,[sx>0?0:-Math.min(9,len),sy>0?y0+14:y0+11,z-1.55-k*.1],[Math.min(9,len),1,1],core(color),turn);}
  B(b,[sx>0?4:-8,y0+(sy>0?17:7),z-1.2],[4,1,1],white,turn);}
 // the seam down her back flares, then veins run from it down her flanks
 m.bone('warn_seam_1','abdomen',[0,23,10]).bone('warn_seam_2','abdomen',[0,20,28]);
 for(const[a,b]of[[[0,23.6,3],[1.5,23.8,11]],[[1.5,23.8,11],[-1.2,23.9,19]]])L.seg(m,'warn_seam_1',a,b,2,4,seamGlow,{name:'warn_seam_1'});
 for(const[a,b]of[[[-1.2,23.9,19],[1,23.6,27]],[[1,23.6,27],[0,20,31.5]],[[0,20,31.5],[0,13,39]]])L.seg(m,'warn_seam_2',a,b,2,3,seamGlow,{name:'warn_seam_2'});
 for(const[k,a0,a1]of[[2,[0,24.8,3],[0,24.9,19]],[3,[0,24.9,19],[0,24.6,30]]]){m.bone('warn_seam_core'+k,'abdomen',[0,23,a0[2]]);L.seg(m,'warn_seam_core'+k,a0,a1,1,1,hot([255,190,196]),{name:'core'});}
 for(const s of[1,-1])for(const[n,zz,x1,y1]of[[1,7,21,13],[1,15,22,10],[2,22,21,12],[2,29,16,11]]){
  const k=L.seg(m,'warn_seam_'+n,[0,23.6,zz],[s*x1*.8,22.6,zz+1.5],1,2,red,{name:'vein'});L.seg(m,'warn_seam_'+n,k,[s*(x1+.8),y1,zz+3],2,2,red,{name:'vein'});}
 // the blades: a bright edge along the shin and down to the claw
 for(const side of['right','left']){const b='warn_blade_'+side,l=rest['blade_'+side],up=p=>[p[0],p[1]+3,p[2]];
  m.bone(b,'blade_'+side+'_lower',l.knee);L.seg(m,b,up(l.knee),up(l.joint),1,1,white,{name:b});
  m.bone(b+'_tip','blade_'+side+'_foot',l.joint);L.seg(m,b+'_tip',[l.joint[0],l.joint[1]+1.5,l.joint[2]],l.foot,2,2,white,{name:b});}
}
function warnMaw(m,{C,low,FACES,rest}){
 // slash: the front legs' edges, pale and thick
 for(const side of['right','left']){const b='warn_blade_'+side,l=rest['blade_'+side],up=p=>[p[0],p[1]+2.5,p[2]];
  m.bone(b,'blade_'+side+'_lower',l.knee);L.seg(m,b,up(l.knee),up(l.joint),3,3,white,{name:b});
  m.bone(b+'_tip','blade_'+side+'_foot',l.joint);L.seg(m,b+'_tip',up(l.joint),l.foot,3,3,white,{name:b});}
 // spit: light gathering in the middle of the front, larger at each stage
 const mist=(holes)=>(f,w,h,r)=>(x,y)=>{const d=Math.hypot((x+.5)/w-.5,(y+.5)/h-.5);return d>.55||r()<holes?L.HOLE:[...sh(d<.2?[248,255,240]:[186,232,184],.9+r()*.2),1]};
 [[6,0],[11,.3],[16,.5]].forEach(([n,holes],i)=>{const b='warn_glow_'+(i+1),p=[0,C+1,-18-i*.5];m.bone(b,'head',p);
  for(const rot of[[0,0,0],[0,0,45],[45,45,0]])m.cube(b,p.map(v=>v-n/2),[n,n,n],mist(holes),{name:b,rot});});
 // the faces light one by one: empty sockets fill, and a rim round each shows its outline
 const lit=(f,w,h,r)=>(x,y)=>{if(f!='north')return L.HOLE;const dx=(x+.5-w/2)/(w/2),dy=(y+.5-h/2)/(h/2),d=dx**4+dy**4;
  const eye=Math.abs(Math.abs(x+.5-w/2)-w*.22)<1.6&&Math.abs(y+.5-h*.4)<1.4,mouth=Math.abs(x+.5-w/2)<w*.2&&Math.abs(y+.5-h*.76)<.6;
  return eye?[230,255,222,1]:mouth?[190,230,180,1]:d>.62&&d<1?[...sh([170,208,160],.85+r()*.3),1]:L.HOLE};
 FACES.forEach(([az,dy,rad,down,roll,W,H],i)=>{const a=az*Math.PI/180,p=[Math.sin(a)*rad,C+dy,-Math.cos(a)*rad],rot=[-down,-az,roll],b='warn_face_'+(i+1);
  m.bone(b,'face_'+(i+1),p);m.cube(b,[p[0]-W/2,p[1]-H/2,p[2]-3],[W,H,1],lit,{name:b,rot,pivot:p});});
 // the mouth, last: a ring round the lips, seen from the side, and the throat
 m.bone('warn_maw','head',[0,low,0]);
 for(let i=0;i<12;i++)m.cube('warn_maw',[-4,low+1,13.6],[8,2,1],white,{name:'warn_maw',rot:[0,i*30,0],pivot:[0,low+1,0]});
 m.cube('warn_maw',[-5,low+5.6,-5],[10,1,10],white,{name:'warn_maw'});
}
/** Dim cold light along the upper edges of whatever nothing lies over, so that the outline shows against a night sky.
 * As creeper's in #30 has it; the shared kit has none. Run on the packed model, at rest. */
function embers(m,color,cover,seed,skip){m.pose=null;const r=rng(seed),Q=m.quads().filter(q=>!skip(q.b)),top=new Map();
 const lerp=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),on=(q,u,v)=>lerp(lerp(q.p[0],q.p[1],u),lerp(q.p[3],q.p[2],u),v),cell=p=>Math.floor(p[0]/2)+','+Math.floor(p[2]/2);
 for(const q of Q){if(q.n[1]<.3)continue;const[,,w,h]=q.uv;for(let i=0;i<=w;i++)for(let j=0;j<=h;j++){const p=on(q,i/w,j/h),k=cell(p);if(!(top.get(k)>=p[1]))top.set(k,p[1])}}
 for(const q of Q){const[tx,ty,w,h]=q.uv;if(w<2||h<2||q.n[1]<-.3||q.n[1]>.75)continue;
  const edges=[[w,i=>[i,0],i=>[(i+.5)/w,0]],[h,i=>[w-1,i],i=>[1,(i+.5)/h]],[w,i=>[i,h-1],i=>[(i+.5)/w,1]],[h,i=>[0,i],i=>[0,(i+.5)/h]]];
  const height=([n,,at])=>on(q,...at(0))[1]+on(q,...at(n-1))[1],[n,px,at]=edges.reduce((a,b)=>height(b)>height(a)+.01?b:a);let lit=r()<cover;
  for(let i=0;i<n;i++){if(r()<.3)lit=r()<cover;if(!lit||on(q,...at(i))[1]<(top.get(cell(on(q,...at(i))))??-1e9)-2.5)continue;
   const[x,y]=px(i),k=((ty+y)*m.tw+tx+x)*4;if(m.tex[k+3]){m.tex.set([...color,255],k);m.glow.set([...color,255],k)}}}}

/** On her back end, where many lit edges would read as stripes: it has its one faint crest instead. */
const onSac=(m,name)=>{for(let b=m.bones.find(b=>b.name==name);b;b=m.bones.find(p=>p.name==b.parent))if(b.name=='abdomen')return true;return false};
/** Moonlight along the upper edges of the named parts, two pixels deep so that it still shows from 30 blocks. */
function moonlit(m,color,pick,deep=2){for(const b of m.bones)for(const c of b.cubes){if(!pick(c,b))continue;const[w,h,d]=c.size;
 for(let row=0;row<Math.min(deep,h);row++)for(let x=0;x<2*(w+d);x++){const k=((c.uv[1]+d+row)*m.tw+c.uv[0]+x)*4;if(!m.tex[k+3])continue;const v=color.map(n=>n*(row?.78:1)|0);m.tex.set([...v,255],k);m.glow.set([...v,255],k)}}}
export function boss(star){
 const m=star?maw(warnMaw):matriarch(warnMatriarch);
 L.solidGlow(m);embers(m,star?[150,160,180]:[164,134,150],.7,31,b=>/^(warn|shell|pod|wisps|shred)/.test(b)||!star&&onSac(m,b));
 if(!star){const brow=Math.max(...m.bones.filter(b=>b.name.startsWith('mask_upper')).flatMap(b=>b.cubes).map(c=>c.from[1]+c.size[1]));
  moonlit(m,[176,158,178],(c,b)=>c.name=='knee'||b.name.startsWith('mask_upper')&&c.name=='face'&&c.from[1]+c.size[1]>brow-4);
  // of the abdomen only the crest, as one faint line
  const sac=c=>c.name=='sac'||c.name=='sac_tail',crest=Math.max(...m.bones.find(b=>b.name=='abdomen').cubes.filter(sac).map(c=>c.from[1]+c.size[1]));
  moonlit(m,[112,100,116],(c,b)=>b.name=='abdomen'&&sac(c)&&c.from[1]+c.size[1]>crest-3,1);}
 // her cocoon has no light of its own, only a cold rim on its crown
 if(!star)moonlit(m,[146,136,120],(c,b)=>b.name=='pod_hoops'&&c.from[1]>=38,1);
 const g=star?MAW.mawMoves(m):QUEEN.matriarchMoves(m);m.check=()=>check(m,g);return m;}
const FACE=['warn_face_upper_right','warn_face_upper_left','warn_face_lower_right','warn_face_lower_left'];
const BLADES=['warn_blade_right','warn_blade_right_tip','warn_blade_left','warn_blade_left_tip'];
const CORE2=['upper_right','upper_left','lower_right','lower_left'].map(q=>'warn_core2_'+q),CORE3=CORE2.map(n=>n.replace('2','3'));
export function settings(star,m){
 const n=i=>'warn_face_'+i,quiet={cocoon_spin:[],cocoon_heal:[],cocoon_hatch:[],cocoon_torn:[],cocoon_rise:[],cocoon_burst:[]};
 const warnings=star?{default:[[n(1)],[n(2),n(5)],[n(3),n(4)],[n(6),n(7),n(8)],['warn_maw']],slash:[BLADES,['warn_maw']],
   silk_spit:[['warn_glow_1'],['warn_glow_2'],['warn_glow_3','warn_maw']],...quiet}
  :{default:[FACE,['warn_seam_1',...CORE2],['warn_seam_2','warn_seam_core2',...CORE3],['warn_maw','warn_seam_core3']],
   slash:[[...BLADES,...FACE],['warn_seam_1',...CORE2],['warn_maw','warn_seam_2','warn_seam_core2',...CORE3]],...quiet};
 return{size:star?4.2:2.6,shadow:star?3.5:2.2,hurt:{to_end:true},death:{red_ticks:10},own_recovery:['slash','web_pounce','silk_spit','silk_lash','ambush_drop','enrage'],speeds:Object.fromEntries(Object.entries(m.speeds).map(([k,v])=>[k,+v.toFixed(2)])),strikes:{...Object.fromEntries(Object.entries((star?MAW:QUEEN).TIMES).map(([k,v])=>[k,v[0]])),...(star?{spawn:MAW.ARRIVE}:{})},warnings,
  parts:star?{playing_cocoon:{show:['shell'],hide:[]}}
  // the server marks her as wrapped and how far it is broken; the two are never drawn together
  :{wrapped:{show:['pod'],hide:['body']},cocoon_split_1:{show:['pod_split_1'],hide:['pod_bands_a']},cocoon_split_2:{show:['pod_split_2'],hide:['pod_bands_b']},
   playing_cocoon_spin:{show:['wisps'],hide:[]},playing_cocoon_hatch:{show:['pod','shreds'],hide:[]},playing_cocoon_torn:{show:['shreds'],hide:[]},playing_cocoon_burst:{show:['shreds'],hide:[]}},...(star?{}:{tracking:{bone:'mask',yaw:18,pitch:10}})};}
export function writeLook(m,set){
 const names=new Set(m.bones.map(b=>b.name));
 for(const b of Object.values(set.warnings).flat(2))if(!names.has(b))throw Error(`${m.id}: no bone ${b}`);
 for(const[k,A]of Object.entries(m.anims))for(const b of Object.keys(A.keys))if(!names.has(b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
 const a='out/assets',put=(f,d)=>{fs.mkdirSync(f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(f,d)};
 put(`${a}/looks/spider/${m.id}.json`,JSON.stringify(set,null,2)+'\n');put(`${a}/geo/look/spider/${m.id}.geo.json`,JSON.stringify(m.geo()));
 // the strand is stretched along its length only, which the model's scale can't say
 const g=m.gecko();for(const A of Object.values(g.animations))for(const v of Object.values(A.bones.strand?.scale??{}))v.vector=[1,v.vector[1],1];
 put(`${a}/animations/look/spider/${m.id}.animation.json`,JSON.stringify(g));
 put(`${a}/textures/entity/look/spider/${m.id}.png`,png(m.tw,m.th,m.tex));put(`${a}/textures/entity/look/spider/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 put(`out/looks/spider/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 console.log(m.id,'cubes',m.bones.flatMap(b=>b.cubes).length,'tex',m.tw,m.th,'bounds',JSON.stringify(m.bounds()))}

if(process.argv[1]?.endsWith('spider_bosses.mjs'))for(const star of[false,true]){const m=boss(star);m.check();writeLook(m,settings(star,m))}
