// The evoker's two bosses (#39), in the shapes the owner approved. Writes their looks to out/ (install.sh
// evoker_bosses copies them). The Netherite one, the Crimson Pontiff: a tall bell of a robe,
// a red blindfold, a broken wheel and many hands that hold the open book. Bone names of archsummoner, so that
// its moves play on it, and shins of its own so that it can kneel in Blood Price. +X is the boss's right.
import{Model,stamp}from'./kit.mjs';
import{moonlit,arcs,ember,core,flame,HOTR,RED,GOLD,pale,cold,habit,orphrey,waxen,rusted,hide,hidebound,leaf,limb,sides,ray,strut,chain,packed,write,find,lowest,point}from'./evoker_lib.mjs';
import{sleepingGod,rest,sway}from'./evoker_god.mjs';
import{animate}from'./evoker_boss_anims.mjs';
import{writeBoss}from'./evoker_boss_write.mjs';
const gown=habit([54,42,54],{trim:[128,100,58]}),gown2=habit([70,56,68]),gownD=habit([40,30,42]),frock=habit([96,86,82],{trim:[120,40,36]}),
 gilt=rusted([158,122,64]),iron=rusted([64,56,60]),ironD=rusted([50,44,50]),leather=hidebound(),wax=waxen(),
 flesh=hide([146,138,132]),marble=hide([174,166,156],.08),red=habit([128,26,28],{rag:0}),redT=habit([120,24,26],{trim:GOLD}),
 wheel=rusted([40,36,40]),wheelD=rusted([32,30,34]),cape=habit([58,32,40],{trim:[112,88,52]});

/** A hand of jointed fingers from its wrist, pointing down, curling toward the front. */
function hand(m,b,[x,y,z],side,{w=4,long=[4,6,5,4],curl=14,mat=marble}={}){
 m.cube(b,[x-w/2,y-4,z-1],[w,4,2],mat,{name:'palm'});m.cube(b,[x-w/2-.2,y-1.2,z-1.2],[w,1,2],flesh,{name:'wrist_fold',inflate:.25});
 long.forEach((l,i)=>{const fx=x+(side>0?w/2-1-i:-w/2+i),a=Math.ceil(l*.55),j=[fx,y-4,z];
  m.cube(b,[fx,y-4-a,z-.8],[1,a,1],mat,{name:'finger',rot:[curl*.5+i*2,0,(i-1.5)*-3*side],pivot:j});
  const q=(curl*.5+i*2)*Math.PI/180,k=[fx,y-4-a*Math.cos(q),z-a*Math.sin(q)];
  m.cube(b,[fx,k[1]-(l-a)-.2,k[2]-.8],[1,l-a+1,1],flesh,{name:'finger_tip',inflate:-.12,rot:[curl*1.6+i*3,0,0],pivot:[fx,k[1],k[2]]})});
 strut(m,b,[x-side*w/2,y-1,z-.5],[x-side*(w/2+2),y-4,z-1.5],[2,2],mat,'thumb');strut(m,b,[x-side*(w/2+2),y-4,z-1.5],[x-side*(w/2+1.6),y-6.4,z-2.6],[1,1],flesh,'thumb_tip')}

export function pontiff(){const m=packed(build);m.anims={};bloodPrice(m);return m}
function build(tw,th){const m=new Model('evoker_netherite',tw,th,211);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,22,0]);
 for(const[n,s]of sides){const x=s*5;m.bone('leg_'+n,'root',[x,22,0]).cube('leg_'+n,[x-2.5,11,-3],[5,11,6],gownD,{name:'thigh'});
  m.bone('shin_'+n,'leg_'+n,[x,11,-1]).cube('shin_'+n,[x-2,1,-2.5],[4,10,5],gownD,{name:'shin'}).cube('shin_'+n,[x-2.5,0,-5],[5,3,8],leather,{name:'shoe'});}
 // ---- the robe: a heavy bell of folds, each its own width, ridge over hollow
 m.bone('skirt_front','body',[0,23,-5]).bone('skirt_back','body',[0,23,5]).bone('skirt_right','body',[8,23,0]).bone('skirt_left','body',[-8,23,0]);
 for(const[x,w,h,a,d,mat]of[[-12,5,21,-8,0,gown],[-8,4,22,-4,1.2,gown2],[-4.6,3,23,-1,.2,gownD],[-2,5,21,0,1,frock],[2.6,3,23,2,.1,gownD],[5.2,4,22,4,1.3,gown2],[8,5,20,8,0,gown]]){
  m.cube('skirt_front',[x,24-h,-6.6-d],[w,h,2],mat,{name:'fold',rot:[5,0,a*.6],pivot:[x+w/2,23,-5]});
  if(w>3)m.cube('skirt_front',[x+1,24-h+1,-7.4-d],[1,h-5,1],mat==frock?red:gown2,{name:'ridge',rot:[5,0,a*.6],pivot:[x+w/2,23,-5]});}
 for(const[x,l,a]of[[-10,9,-12],[-5.5,6,-3],[3.6,7,4],[9,11,13]])m.cube('skirt_front',[x,22-l,-9],[2,l,1],x<0?red:gownD,{name:'tatter',rot:[9,0,a],pivot:[x+1,22,-7]});
 m.cube('skirt_back',[-11,2,3.4],[22,21,3],gown,{name:'back',rot:[-6,0,0]}).cube('skirt_back',[-8,1,6],[7,17,3],gown2,{name:'back_fold',rot:[-12,0,4]}).cube('skirt_back',[1,2,6],[8,15,3],gownD,{name:'back_fold',rot:[-14,0,-5]})
  .cube('skirt_back',[-6,0,9],[11,6,5],gown,{name:'train',rot:[-16,6,0]}).cube('skirt_back',[-4,0,13],[7,3,7],gownD,{name:'train_foot',rot:[0,11,0]});
 if(1)for(const[x,w,h,z,d,mat,a]of[[-10,7,13,4.5,5,gownD,-5],[-4,9,10,6,6,gown2,3],[3.5,6,15,4,6,gown,6],[-8,6,7,8,5,gown,-9],[1,8,6,9,5,gownD,8]])
  m.cube('skirt_back',[x,1,z],[w,h,d],mat,{name:'heap',rot:[-7,a,a*.5]});
 for(const[n,s]of sides)for(const[z,w,h,mat,a]of[[-5.5,4,22,gown,10],[-1.5,3,23,gownD,7],[1.5,4,20,gown2,11]])
  m.cube('skirt_'+n,[s*10-(s<0?0:2),23-h+(s<0?0:1),z],[2,h-(s<0?0:1),w],mat,{name:'side',rot:[0,0,s*a],pivot:[s*9,23,z]});
 for(const[n,s]of sides)for(const[z,w,h,t,mat,a]of[[-6,6,16,3,gown2,4],[-2,5,19,4,gown,13],[2.5,4,14,3,gownD,6]])
  m.cube('skirt_'+n,[s*9.5-t/2,23-h,z],[t,h,w],mat,{name:'side_fold',rot:[0,0,s*a],pivot:[s*9,23,z]});
 m.cube('body',[-8,21,-5],[16,6,10],gownD,{name:'hips'}).cube('body',[-9,24,-6],[18,2,12],gilt,{name:'girdle'}).cube('body',[-2,23,-7],[4,4,1],stamp(gilt,'north',['.kk.','kRrk','krrk','.kk.'],{k:[40,30,26,0],R:[...HOTR,1],r:[...RED,.9]}),{name:'girdle_gem'});
 for(const[x,l]of[[-6.5,8],[-5,11],[5.4,6]]){strut(m,'body',[x,24,-6.6],[x+x*.06,24-l,-8.2],[1,1],gilt,'cord');m.cube('body',[x+x*.06-1,21-l,-9.2],[2,3,2],red,{name:'tassel'});}
 // ---- the trunk
 m.bone('torso','body',[0,26,0],[-7,0,0]);const T=(f,s,mat,name,o={})=>m.cube('torso',f,s,mat,{name,...o});
 T([-6,25,-4],[12,10,8],gown2,'waist');for(const y of[27,30,33])T([-6.5,y,-4.5],[13,1,9],y==30?gilt:gownD,'sash',{rot:[0,0,y==30?-3:2]});
 T([-9,34,-5],[18,12,11],gown,'chest');for(const[x,w]of[[-8.5,2],[-5,1],[4.5,1],[7,2]])T([x,35,-6],[w,10,1],gown2,'chest_fold',{rot:[0,0,x*.9]});
 for(const[y,z,w]of[[29,4,10],[35,6,14],[41,7,12]])T([-w/2,y,z],[w,8,3],y==35?gown:gown2,'back_slab',{rot:[-8,0,0]});T([-7,37,3],[14,11,6],gown2,'hump',{rot:[-14,0,0]});
 for(const[n,s]of sides){const x=s*4.5;m.bone('stole_'+n,'torso',[x,44,-6]);const b='stole_'+n,l=s<0?22:17;
  m.cube(b,[x-2,44-l,-7.2],[4,l,1],orphrey([96,34,32],[176,140,78],{lit:1}),{name:'stole'});
  for(const[dx,n2]of[[-2,3],[0,2],[1,4]])m.cube(b,[x+dx,44-l-n2,-7.1],[1,n2,1],gilt,{name:'fringe'});}
 T([-3,40,-6.6],[6,6,1],stamp(gilt,'north',['..kk..','.k..k.','k.Rr.k','k.rr.k','.k..k.','..kk..'],{k:[44,32,28,0],R:[...HOTR,1],r:[...RED,.9]}),'clasp',{rot:[0,0,45],inflate:-.4});
 // shoulders: never level, with embroidered capes and wax that has run from them
 T([-15,43,-5],[10,6,11],gown,'shoulder',{rot:[0,0,14]});T([6,44,-5],[9,5,11],gown,'shoulder',{rot:[0,0,-9]});
 T([-16,47,-5.6],[11,2,12],gilt,'shoulder_trim',{rot:[0,0,14]});T([6,48,-5.6],[10,2,12],gilt,'shoulder_trim',{rot:[0,0,-9]});
 T([-15,40,-6],[8,5,1],cape,'cape',{rot:[0,0,13]});T([8,41,-6],[7,4,1],cape,'cape',{rot:[0,0,-9]});
 for(const[x,y,l]of[[-14,41,9],[-11.5,42,5],[-9,44,3],[9,45,4],[12,44,8]]){T([x,y-l,-6.4],[1,l,1],wax,'wax_run');T([x-.5,y-l-1,-6.5],[2,2,1],wax,'wax_bead');}
 for(const[x,z,h,lit]of[[-14,0,5,1],[-12,2,3,0],[-10.5,-1,2,0],[11,1,4,1],[13,-1,2,0]]){const y=x<0?49.5:49.6;T([x-1,y,z-1],[2,h,2],wax,'candle',{rot:[0,0,x<0?9:-6]});
  if(lit)T([x-.5,y+h,z-.5],[1,2,1],(f,w,h2,r)=>(a,b)=>[...(b?RED:HOTR),1],'flame');}
 for(const[a,b,sag]of[[[-9,45,-6],[8,35,-6.4],3],[[9,46,-6],[-7,33,-6.2],5]])chain(m,'torso',a,b,{sag,step:2.6});
 limb(m,'torso',[0,45,0],[0,52,-4],[6,5],flesh,'neck');for(const s of[-1,1])strut(m,'torso',[s*4,45,-2],[s*1.5,52,-5],[1,1],flesh,'tendon');
 T([-9,44,-1],[18,7,2],cape,'collar_back',{rot:[-14,0,0]});
 // ---- the head
 m.bone('look','torso',[0,51,-3]).bone('head','look',[0,51,-3]);const H=(f,s,mat,name,o={})=>m.cube('head',f,s,mat,{name,...o});
 const face=pale(stamp(marble,'north',['.........','.........','.........','.........','.........','.ss...ss.','s.......s','.........','..kkkkk..','..lmlml..','.........','.........'],{s:[112,100,98,0],k:[58,38,40,0],m:[92,70,70,0],l:[140,126,122,0]}),.3);
 H([-4.5,50,-9],[9,12,9],face,'face');H([-.5,53,-10],[1,5,1],marble,'nose');for(const s of[-1,1])H([s*4-1,53,-9.5],[2,3,2],flesh,'cheekbone',{rot:[0,0,s*12]});H([-2,49,-8.6],[4,2,3],flesh,'chin');
 H([-5,57,-9.6],[10,3,10],stamp(habit([130,24,28],{rag:0}),'north',['..........','.dk.kk.kd.','..........'],{d:[84,14,18,0],k:[216,166,96,.5]}),'blindfold',{rot:[0,0,-3]});
 H([-5.5,50,-2],[11,14,4],gown2,'veil');H([-6.5,48,-3],[2,13,5],gown,'veil_side',{rot:[0,0,-6]});H([4.5,49,-3],[2,13,5],gown,'veil_side',{rot:[0,0,7]});
 H([-5.5,61.5,-9],[11,1,9],gownD,'veil_edge',{inflate:.2});H([-4,62,-8],[8,3,7],gilt,'crown');
 for(const[x,h,a]of[[-3.5,5,11],[-1.6,3,4],[.4,4,-3],[2.4,2,-10]])H([x,65,-7],[1,h,1],gilt,'crown_tooth',{rot:[0,0,a]});H([-1,63,-8.6],[2,2,1],(f,w,h,r)=>()=>[...HOTR,1],'crown_gem',{rot:[0,0,45]});
 limb(m,'head',[4,56,-7],[8,39,-10],[2,1],red,'tail');limb(m,'head',[4.4,56,-5],[10,44,-7],[1,1],red,'tail');
 // ---- the broken wheel: bent, uneven, bound with rags
 const c=[3,55,8];m.bone('halo','torso',c,[0,0,-9]);
 const P=(a,r)=>[c[0]+r*Math.cos(a*Math.PI/180),c[1]+r*Math.sin(a*Math.PI/180),c[2]];
 const arc=(angles,R,j,s,mat)=>angles.slice(1).forEach((b,i)=>{const a=angles[i];if(b-a<40)strut(m,'halo',P(a,R+j[i%j.length]),P(b+1.5,R+j[(i+1)%j.length]),[s[i%s.length],s[i%s.length]],mat,'ring')});
 arc([108,128,151,172,196,214,240,262,283,305,330,352,372,396,420,442],19,[0,1.1,-.6,.4,1.6,-.3],[3,2,3,2,2],wheel);
 arc([0,22,50,71,98,124,150,200,228,246,270,296,318,344,360],12.5,[0,-.8,.7,.2],[1,2,1],wheelD);
 for(const[a,r,k]of[[96,17,6],[142,18,-7],[197,18,5],[240,18,-5],[292,18,8],[341,18,-6],[36,10,9],[63,7,0]]){const mid=P(a+k,r*.55);limb(m,'halo',P(a,3),mid,[2,2],wheelD,'spoke');strut(m,'halo',mid,P(a,r),[1,1],wheel,'spoke');}
 // two rags are left on it
 for(const a of[196,396]){const p=P(a,19.4);m.cube('halo',[p[0]-2,p[1]-2,p[2]-2],[4,4,4],cape,{name:'binding',rot:[0,0,a]});m.cube('halo',[p[0]-1,p[1]-8,p[2]-.5],[1,6,1],cape,{name:'rag'});}
 for(const a of[118,214,262,318,420])ray(m,'halo',c,a,19.5,a%3+3,1,1,wheel,'stud');
 m.cube('halo',[c[0]-3,c[1]-3,c[2]-2],[6,6,4],wheelD,{name:'hub',rot:[0,0,30]});m.cube('halo',[c[0]-1.5,c[1]-1.5,c[2]-3],[3,3,1],(f,w,h,r)=>(x,y)=>[...(x==1&&y==1?HOTR:RED),.9],{name:'hub_gem',rot:[0,0,45]});
 // ---- the great arms hang free: they are the ones that rise for a spell
 for(const[n,s]of sides){const x=s*15;m.bone('arm_'+n,'torso',[s*12,45,1],[4,0,s*9]).cube('arm_'+n,[x-3,35,-2],[6,11,7],gown,{name:'sleeve'}).cube('arm_'+n,[x-2.5,29,-1.5],[5,7,6],gown2,{name:'sleeve_low',rot:[0,0,s*3]});
  m.bone('forearm_'+n,'arm_'+n,[x,29,1],[10,0,0]);limb(m,'forearm_'+n,[x,30,1],[x,15,0],[4,3],flesh,'forearm');
  m.cube('forearm_'+n,[x-3.5,23,-2.5],[7,7,7],gown,{name:'bell'}).cube('forearm_'+n,[x-4,17,-3],[8,7,8],gown2,{name:'bell_mouth'}).cube('forearm_'+n,[x-4.5,16,-3.5],[9,2,9],gilt,{name:'cuff'});
  m.cube('forearm_'+n,[x-2,3,4],[3,15,1],red,{name:'rag',rot:[-8,0,s*4]}).cube('forearm_'+n,[x+.6,8,4.4],[1,10,1],gownD,{name:'rag',rot:[-8,0,-s*6]});
  m.bone('hand_'+n,'forearm_'+n,[x,15,0]);hand(m,'hand_'+n,[x,15,0],s,{w:5,long:s<0?[6,8,9,7,5]:[5,7,8,6],curl:8});}
 // ---- the chained book and three pairs of thin arms that hold it open
 m.bone('book','body',[0,31,-15]);for(const[n,s]of sides){const X=(a,w)=>s>0?a:-a-w;m.bone('cover_'+n,'book',[0,31,-13],[0,s*18,0]);
  m.cube('cover_'+n,[X(0,11),24,-14],[11,15,2],leather,{name:'cover'}).cube('cover_'+n,[X(0,10),25,-15],[10,13,1],stamp(leaf,'north',s<0?['..........','..........','...rrr....','..r...r...','..r.R.r...','..r...r...','...rrr....']:['..........','..........','..........','....r.....','...rRr....','....r.....','....r.....','..rrrrr...'],{r:[120,20,20,.3],R:[...HOTR,.9]}),{name:'pages'});
  for(const y of[23.5,37])m.cube('cover_'+n,[X(9,3),y,-14.4],[3,3,2],gilt,{name:'corner',inflate:.2});
  m.cube('cover_'+n,[X(3,1),18,-15.2],[1,9,1],red,{name:'ribbon'});}
 m.cube('book',[-2,24,-14.5],[4,15,3],ironD,{name:'spine'});
 for(const[n,s]of sides)for(const[i,[a,e,h]]of[[[8,43,-4],[20,41,-8],[11.5,37,-15]],[[7,38,-4],[s<0?19:17,30,-9],[11.5,30,-16]],[[6,32,-3],[14,19,-7],[s<0?8:6,23.5,-15]]].entries()){
  const b=`extra_${i}_${n}`,Q=p=>[s*p[0],p[1],p[2]];m.bone(b,'body',Q(a));limb(m,b,Q(a),Q(e),[3,2],flesh,'extra_arm');limb(m,b,Q(e),Q(h),[2,2],marble,'extra_forearm');
  m.cube(b,[s*e[0]-1.5,e[1]-1.5,e[2]-1.5],[3,3,3],flesh,{name:'elbow',rot:[20,0,40]});m.cube(b,[s*a[0]-2.5,a[1]-4,a[2]-1.5],[5,6,4],gown2,{name:'extra_sleeve',rot:[0,0,s*(30+i*8)]});
  // fingers laid over the edge of the cover, each bent once
  const[hx,hy,hz]=Q(h);m.cube(b,[hx-1.5,hy-2,hz-1],[3,4,2],marble,{name:'extra_hand'});
  [1.6,0,-1.6].forEach((dy,j)=>{strut(m,b,[hx,hy+dy,hz-.6],[hx-s*3,hy+dy*1.25+.3,hz-1.6-j*.1],[1,1],marble,'extra_finger');strut(m,b,[hx-s*3,hy+dy*1.25+.3,hz-1.6-j*.1],[hx-s*(5.4-j*.5),hy+dy*1.3-.6,hz-.8],[1,1],flesh,'extra_tip')});}
 // nine links from the girdle to the foot of the book, as on the boss
 warnings(m,(a,r)=>[3+r*Math.cos(a*Math.PI/180),55+r*Math.sin(a*Math.PI/180),8]);
 arcs(m,'halo','warn_wheel',8,9);
 moonlit(m,/^halo/,/^(shoulder|shoulder_trim|veil|veil_edge|veil_side|crown|crown_tooth|sleeve|sleeve_low|extra_sleeve|bell|bell_mouth|cuff|back_slab|hump|collar_back|train|back)$/,{k:.6,a:.8,tone:[104,114,152],ring:[138,150,192]});
 const L=links([4,25,-7],[2,24,-14]);L.forEach(({p,r},i)=>m.bone('chain_'+i,'body',p,r).cube('chain_'+i,[p[0]-(i%2?.5:1.5),p[1]-1.5,p[2]-(i%2?1.5:.5)],i%2?[1,3,3]:[3,3,1],iron,{name:'link',inflate:-.1}));
 return m}

/** What lights up before a blow: the wheel, then the candles and the open book, and last the eyes. */
function warnings(m,P){
 m.bone('warn_wheel','halo',[3,55,8]);
 const arc=(angles,R)=>angles.slice(1).forEach((b,i)=>strut(m,'warn_wheel',P(angles[i],R),P(b,R),[2,4],ember,'warn'));
 arc([108,128,151,172,196,214,240],19);arc([262,283,305,330,352,372,396,420,442],19);arc([22,50,71,98,124],12.5);
 // the bright heart that runs round the wheel
 m.bone('warn_ring','halo',[3,55,8]);
 for(const a of[118,298])strut(m,'warn_ring',P(a,19),P(a+24,19),[3,5],core,'warn');
 m.bone('warn_candles','torso',[0,52,0]);
 for(const[x,z,h]of[[-14,0,5],[-12,2,3],[-10.5,-1,2],[11,1,4],[13,-1,2]]){const y=(x<0?49.5:49.6)+h;
  m.cube('warn_candles',[x-1.5,y,z-1.5],[3,5,3],flame,{name:'warn'}).cube('warn_candles',[x-.5,y+5,z-.5],[1,4,1],flame,{name:'warn'});}
 m.bone('warn_book','book',[0,31,-15]);
 for(const[x,y,w,h]of[[-9,30,18,2],[-1,25,2,13],[-7,35,14,1],[-6,26,12,1]])m.cube('warn_book',[x,y,-17],[w,h,1],ember,{name:'warn'});
 m.bone('warn_eyes','head',[0,57,-10]);
 for(const x of[-4,1])m.cube('warn_eyes',[x,56,-11],[3,2,1],flame,{name:'warn'});
 m.cube('warn_eyes',[-5,58,-10.4],[10,1,1],ember,{name:'warn'}).cube('warn_eyes',[-2,62,-10],[4,4,2],flame,{name:'warn',rot:[0,0,45]});}

/** Positions and turns of the nine links of a sagging chain from a to b. */
function links(a,b,sag=4){const at=f=>a.map((v,i)=>v+(b[i]-v)*f-(i==1?4*sag*f*(1-f):0));
 return[...Array(9)].map((_,i)=>{const f=(i+.5)/9,p=at(f),v=at(f+.04).map((q,k)=>q-at(f-.04)[k]),l=Math.hypot(...v),[x,y,z]=v.map(k=>k/l);return{p,r:[Math.asin(z)*180/Math.PI,0,Math.atan2(-x,y)*180/Math.PI]}})}

/** Blood Price: it kneels, bowed, its arms drawn up and out, and the chained book stands open in the air over it,
 * turned down toward it. The thin arms have let go and fold away; the chain runs from the girdle up to the book. */
function bloodPrice(m){const L=4,pose={torso:[-24,0,0],head:[-20,0,6],halo:[14,0,0],skirt_front:[34,0,0],skirt_back:[-22,0,0],skirt_left:[0,0,-22],skirt_right:[0,0,22]};
 for(const[n,s]of sides){Object.assign(pose,{['leg_'+n]:[30,0,s*5],['shin_'+n]:[-104,0,0],['arm_'+n]:[20,0,s*42],['forearm_'+n]:[24,0,s*18],['hand_'+n]:[0,0,s*-24]});
  for(let i=0;i<3;i++)pose[`extra_${i}_${n}`]=[-8,s*(14+i*6),s*-(8+i*9)];
  pose['cover_'+n]=[0,s*14,0];}
 const keys=Object.fromEntries(Object.entries(pose).map(([b,v])=>[b,{r:rest(L,v)}]));keys.root={p:rest(L,[0,0,0])};m.anims.blood_price={length:L,loop:'loop',keys};
 const now=()=>{m.pose=m.sample('blood_price',0)},W=(b,p)=>{now();return point(m.matrix(find(m,b)),p)};
 now();keys.root.p=rest(L,[0,-lowest(m,b=>/^(leg_|shin_)/.test(b)),0]);
 // the robe opens a little and settles: each panel shortens until it stays above the ground
 for(const[b,v]of[['skirt_front',[6,0,0]],['skirt_back',[5,0,0]],['skirt_left',[0,0,-20]],['skirt_right',[0,0,20]]])for(let k=100;k>=40;k-=2){keys[b]={r:rest(L,v),s:rest(L,k/100)};now();if(lowest(m,q=>q==b)>-.5)break}
 // the book: straight over the head, pages down
 const head=W('head',[0,66,-4]),bp=find(m,'book').pivot,to=[0,head[1]+13,head[2]+1];
 keys.book={p:rest(L,[0,0,0]),r:rest(L,[-68,0,0])};const q=W('book',bp);keys.book.p=rest(L,to.map((v,i)=>v-q[i]));
 // the chain, in the body's own space, from the girdle around the back of the head to the foot of the book
 now();const B=m.matrix(find(m,'body')),o=[B[3],B[7],B[11]],local=p=>[0,1,2].map(i=>B[i]*(p[0]-o[0])+B[4+i]*(p[1]-o[1])+B[8+i]*(p[2]-o[2]));
 const end=local(W('book',[0,24,-13]));
 links([8,25,-6],end.map((v,i)=>v+[3,0,0][i]),-1.5).forEach(({p,r},i)=>{const c=find(m,'chain_'+i),k=1+Math.hypot(...end.map((v,j)=>v-[8,25,-6][j]))/60;
  keys['chain_'+i]={p:rest(L,p.map((v,j)=>v-c.pivot[j])),r:rest(L,r.map((v,j)=>v-c.rotation[j])),s:rest(L,+k.toFixed(2))}});
 m.pose=null;
 for(const[b,a]of[['torso',[1.5,0,0]],['head',[2,0,1.5]]])keys[b]={r:sway(L,pose[b],a,b=='head'?.25:0)};
 keys.book.r=sway(L,[-68,0,0],[2,0,4]);}


/** The settings file of TIERS.md. The eyes come last, as the whole family's warnings do. */
function settings(star){
 const n=(p,from=0,to=8)=>[...Array(to-from)].map((_,i)=>p+(from+i)),ring=star?'warn_halo_':'warn_wheel_';
 const warn=star?[n('warn_thread_'),['warn_ring',...n(ring)],['warn_eyes']]:[['warn_ring',...n(ring)],['warn_candles','warn_book'],['warn_eyes']];
 // the halo of the Iron Halo leaves its threads dark, and lights half after half
 const halo=[['warn_ring',...n(ring,0,4)],[...n(ring,4,8),...(star?[]:['warn_candles','warn_book'])],['warn_eyes']];
 return{size:star?3.2:2.1,shadow:star?1.8:2,speeds:{walk:star?1.6:1.4},
  strikes:{iron_halo:1,crimson_verdict:1.5,blood_sigil:2,fang_line:1,dark_congregation:2.5,grimoire_pages:1,enrage:1,price_paid:.3,spawn:2.5},
  warnings:{default:warn,iron_halo:halo,spawn:[[],[],['warn_eyes']]},parts:{}};
}
export const boss=star=>{const m=star?sleepingGod():pontiff();animate(m,star);return m};
if(process.argv[1].endsWith('evoker_bosses.mjs'))for(const star of[false,true])writeBoss(boss(star),settings(star));
