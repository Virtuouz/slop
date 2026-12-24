// DRAFT 3. The zombie's looks from Leather to Diamond: four dead, each of a different death and grave.
// Leather was dug up fresh in his shroud, Gold lay long under a tree, Iron drowned, Diamond carries a dead girl.
// Bone names are those of the gravelord model (+rider bones at Diamond). +X is the mob's right, -Z the front.
import{wave,Model}from'./kit.mjs';
import*as Z from'./zombie_lib.mjs';
import{animate,SETTINGS}from'./zombie_anim.mjs';
import fs from'node:fs';import{png}from'./lib.mjs';
const{skin,chest,cloth,bark,old_bone,hair,loam,rope,weed,rock,add,strut,path,crop,write,sh,mix}=Z;
const sides=[[1,'right'],[-1,'left']];
export const TIERS=['leather','gold','iron','diamond'];

// ---- faces, drawn pixel by pixel. . skin, l light, n lighter, s shade, k crease, d socket, e dull eye, g the last
// gleam, v blood settled, m mouth, o soil, t tooth, b bone, h hair, r lip, c closed lid
const INK={l:1.14,n:1.07,s:.76,k:.54,'.':1};
const drawn=(rows,base,{livid=[112,82,112],bone=[190,180,150]}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{const ch=rows[y]?.[x]||'.',v=b(x,y),col=v.slice(0,3);
 const flat={d:[30,24,22],e:[182,186,172],g:[132,188,128],m:[36,22,22],o:[74,54,36],t:[190,176,140],h:[52,38,28],r:[136,90,90],c:[84,64,62]}[ch];
 if(flat)return[...sh(flat,.92+r()*.16),ch=='g'?.28:0];if(ch=='v')return[...mix(col,livid,.6),0];if(ch=='b')return[...sh(bone,.9+r()*.15),0];return[...sh(col,INK[ch]??1),v[3]]}};

/** A head that is a skull, not a box: hollow temples under a narrower dome, a jutting brow and cheekbones, a narrow jaw. */
function skull(m,{x=0,y,z,w,h,d,face,side,nose=true}){const Hd=(n,f,s,mat,rot)=>add(m,'head',n,f,s,mat,rot),x0=x-w/2,z0=z-d*.75,jw=w-(w%2?4:2),top=h-6;
 Hd('dome',[x0+1,y+6,z0+.2],[w-2,top-1,d-.2],crop(face,w,h,1,1));
 Hd('crown',[x0+2,y+h-1,z0+1],[w-4,1,d-2],side);
 Hd('cheeks',[x0,y+3,z0],[w,3,d-1],crop(face,w,h,0,h-6));
 Hd('jaw',[x-jw/2,y,z0+.3],[jw,3,d-2],crop(face,w,h,(w-jw)/2,h-3));
 Hd('brow',[x0+.5,y+h-4,z0-.7],[w-1,1,2],side,[10,0,0]);
 for(const s of[-1,1]){Hd('cheekbone',[x+s*(w/2)-(s>0?1.4:-.4)-.0,y+3.4,z0-.5],[1,1,2],side,[0,s*16,s*14]);Hd('ear',[x+s*(w/2)-.5,y+h-6,z0+d*.55],[1,2,2],side,[0,0,s*8])}
 Hd('occiput',[x0+.5,y+3,z0+d-2],[w-1,h-6,3],side,[18,0,0]);
 if(nose)Hd('nose',[x-.5,y+h-7,z0-.7],[1,2,1],side);
 m.bone('gullet','head',[x,y+1,z0]).cube('gullet',[x-.5,y+1,z0+.4],[1,1,1],Z.dark,{name:'gullet'})}
/** Thin wet strands, each its own length: the points of one strand after another. */
const strands=(m,bone,list,mat,name='strand')=>{for(const[th,...pts]of list)path(m,bone,pts,th,mat,name)};
/** A hand with fingers, hanging from the wrist and curled. */
function fingers(m,bone,[x,y,z],mat,{s=1,len=[3,4,4],palm=true}={}){if(palm)add(m,bone,'palm',[x-1.5,y-2,z-1],[3,2,2],mat);
 for(const[i,l]of len.entries())strut(m,bone,[x-1.2+i*1.2,y-1.5,z-.4],[x-1.2+i*1.3+(i-1)*.2,y-1.5-l,z-1.6],1,mat,'finger');
 strut(m,bone,[x-s*1.4,y-.5,z-.5],[x-s*2,y-3,z-1.5],1,mat,'thumb')}
/** A leg in two parts that thins toward the ankle, a knot of a knee, a bare foot. */
function leg(m,s,n,{hip,x,thigh,shin,foot,tw=4,knee}){const k=Math.round(hip*.5);m.bone('leg_'+n,'root',[s*x,hip,0]).bone('shin_'+n,'leg_'+n,[s*x,k,0]);
 strut(m,'leg_'+n,[s*x,hip,0],[s*(x+.3),k-.5,-.6],tw,thigh,'thigh');
 add(m,'shin_'+n,'knee',[s*(x+.3)-1.5,k-1.5,-2],[3,3,3],knee||thigh);
 strut(m,'shin_'+n,[s*(x+.3),k,-.5],[s*(x+.1),1.5,.2],tw-1,shin,'shin');
 add(m,'shin_'+n,'foot',[s*x-1.5,0,-3],[3,2,5],foot,[0,-s*9,0]);
 for(let i=0;i<3;i++)add(m,'shin_'+n,'toe',[s*x-1.5+i*1.1,0,-4.4+(i==(s>0?0:2)?.6:0)],[1,1,2],foot,[0,-s*9,0])}
/** The bones every look has. */
function frame(m,{hip,lean,neck,shx,shy,elbow,wrist}){const[ny,nz]=neck;
 m.bone('torso','body',[0,hip+1,0],[lean,0,0]).bone('look','torso',[0,ny,nz]).bone('head','look',[0,ny,nz],[-lean,0,0]).bone('grave','torso',[0,shy-3,4]);
 for(const[s,n]of sides){const x=s*shx,el=elbow(s),wr=wrist(s);m.bone('arm_'+n,'torso',[x,shy,0]).bone('forearm_'+n,'arm_'+n,el).bone('item_'+n,'forearm_'+n,[wr[0],wr[1]-2,wr[2]]).bone('chain_'+n,'forearm_'+n,wr).bone('chain_'+n+'_2','chain_'+n,[wr[0],wr[1]-4,wr[2]])}}

// ======================================================================== Leather: dug up fresh, in a torn shroud
function leather(m){const tone=[172,166,154],bare=skin(tone,{low:.35}),linen=cloth([160,157,140],{folds:.3,band:0}),old=cloth([134,129,112],{rent:1,folds:.3,band:0,stain:[108,92,70]}),dirt=loam([78,58,38]),earthy=mat=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c),g=[...Array(w*h)].map(()=>r());return(x,y)=>{const v=p(x,y),k=g[Math.floor(y/2)*w+Math.floor(x/2)];return k>.9||y>h-2&&k>.6?[...mix(v.slice(0,3),[92,74,52],.5),0]:v}};
 const flesh=earthy(bare),ribs=earthy(chest(tone)),shr=earthy(linen),torn=earthy(old);
 const A=(b,n,f,s,mat,rot)=>add(m,b,n,f,s,mat,rot),hip=12,lean=-11;
 frame(m,{hip,lean,neck:[24,-1.5],shx:5.2,shy:21.5,elbow:s=>[s*6.6,15.5,0],wrist:s=>[s*7,9.5,-.6]});
 A('body','pelvis',[-3.5,11,-2],[7,3,4],flesh);A('body','hip_wrap',[-4,12,-2.5],[8,2,5],torn,[0,0,-7]);
 A('body','shroud_front',[-.5,4,-2.8],[4,9,1],shr,[5,0,-6]);A('body','shroud_front_rag',[-3.5,8,-2.6],[2,5,1],torn,[2,0,9]);A('body','shroud_side',[3.4,4,-1.5],[1,9,4],shr,[0,0,8]);
 A('torso','waist',[-2.5,13,-1.5],[5,4,3],ribs);A('torso','ribcage',[-4,16,-2.5],[8,6,5],ribs);A('torso','collar',[-5,21,-2],[10,2,4],flesh);
 strut(m,'torso',[0,22,-.5],[0,25,-1.5],3,flesh,'neck');
 // the shroud has been torn open: it hangs from one shoulder and falls away from the breast, the other shoulder is bare
 A('torso','shroud_shoulder',[2,21,-2.8],[4,2,6],shr,[0,0,-14]);A('torso','lapel',[2.2,13,-3.3],[3,9,1],shr,[0,0,-9]);A('torso','lapel_rag',[3.6,10,-3],[2,5,1],torn,[4,0,12]);
 A('torso','fallen_fold',[-5.5,13.5,-3],[6,2,1],torn,[0,0,-24]);
 A('grave','shroud_back',[-1,12,2.4],[6,11,1],shr,[9,0,-4]);A('grave','shroud_mid',[-3,5.5,4.2],[7,8,1],torn,[16,0,-7]);
 A('body','shroud_tail',[-3.5,1,6],[6,6,1],shr,[42,0,8]);A('body','shroud_drag',[-2.5,0,9],[4,1,6],torn,[0,18,0]);
 // slipped back off his head
 A('head','fold_back',[-3.5,22.5,2.4],[7,4,2],shr,[24,0,6]);A('head','fold_fall',[3.2,19,1],[2,6,2],torn,[0,0,10]);
 skull(m,{y:23,z:-1.5,w:7,h:10,d:7,side:bare,face:drawn([
  '.llllll','n.....s','.nnnnn.','kkk.kkk','sddnees','scesecs','vsn.nsv','.smmms.','vmoomov','.mooom.'],Z.pale)});
 A('head','soil_mouth',[-1,24.6,-7.4],[2,2,1],dirt,[0,0,12]);A('head','soil_lip',[.2,23.3,-7.1],[2,1,1],dirt,[0,0,-20]);
 A('head','jaw_tie',[-3.4,20,-6.4],[1,5,1],linen,[0,0,-14]);A('head','soil_brow',[1,32.3,-6],[3,1,3],dirt,[0,0,-8]);
 const h=hair([78,62,44]);strands(m,'head',[[1,[-2,32.6,-5],[-3.6,31,-6.4],[-3.9,27,-5.8]],[1,[1,33,-1],[3.8,31.4,0],[4.1,27,.4]],[1,[0,33,0],[-1,30,2.6],[-.4,23,3]],[1,[2,33,0],[2.4,29,2.6]]],h);
 for(const[s,n]of sides){const Ar='arm_'+n,Fo='forearm_'+n;
  strut(m,Ar,[s*5.2,21.5,0],[s*6.6,15.5,0],3,flesh,'upper_arm');A(Fo,'elbow',[s*6.6-1.5,14,-1.5],[3,3,3],flesh);strut(m,Fo,[s*6.6,15.5,0],[s*7,9.5,-.6],2,flesh,'forearm');
  fingers(m,Fo,[s*7,10,-.8],Z.pale,{s})}
 // what is left of one sleeve
 A('arm_right','sleeve',[4.2,17.5,-2],[4,5,4],shr,[0,0,16]);A('chain_left','sleeve_rag',[-8.4,5,-1],[1,6,2],torn,[0,0,-8]);
 leg(m,1,'right',{hip,x:2.4,thigh:shr,shin:flesh,foot:flesh,tw:4,knee:flesh});leg(m,-1,'left',{hip,x:2.4,thigh:flesh,shin:flesh,foot:flesh,tw:4,knee:old_bone()});
 A('torso','clod',[-5,22.4,-1],[3,2,3],dirt,[0,20,14]);A('torso','clod_small',[-2,19,-3.2],[2,2,1],dirt,[0,0,30]);A('body','clod_hip',[2,12.5,-3],[2,2,2],dirt,[20,10,0])}

// ======================================================================== Gold: long under a tree, its roots through him
function gold(m){const tone=[166,156,134],flesh=skin(tone,{livid:[92,70,66],vein:[70,58,44],low:.6}),ribs=chest(tone,{livid:[92,70,66],vein:[70,58,44]}),wd=bark([84,64,42]),rt=bark([104,82,54]),rags=cloth([64,66,50],{rent:2}),dirt=loam([66,50,34]),moss=loam([66,88,42]),bn=old_bone([184,170,128]);
 const A=(b,n,f,s,mat,rot)=>add(m,b,n,f,s,mat,rot),P=(b,pts,th,mat=rt)=>path(m,b,pts,th,mat,'root'),hip=12,lean=-22;
 frame(m,{hip,lean,neck:[24,-2],shx:5.4,shy:22,elbow:s=>s<0?[-8,15,0]:[6.8,16,0],wrist:s=>s<0?[-9,8,-2]:[7.2,10,-.6]});
 A('body','pelvis',[-3.5,11,-2],[7,3,4],flesh);A('body','rag_front',[-3,6,-2.8],[4,7,1],rags,[5,0,6]);A('body','rag_back',[-2,7,1.6],[5,6,1],rags,[-8,0,-5]);
 A('torso','waist',[-2.5,13,-1.5],[5,4,3],ribs);A('torso','ribcage',[-4.5,16,-2.5],[9,6,5],ribs);A('torso','collar',[-5.5,21,-2],[11,2,4],flesh);A('torso','rag_breast',[2.5,16,-3],[2,4,1],rags,[0,0,-12]);
 strut(m,'torso',[0,22,-.5],[0,25,-2],3,flesh,'neck');
 // thin roots that rose out of the ground he lay in: up his back and legs, and through him wherever there was a way
 // up from the earth behind him
 P('grave',[[5,.5,12],[3,8,8],[1,14,4],[2,21,4],[5,27,3]],[2,2,1.6,1]);P('grave',[[-7,.5,11],[-4,7,8],[-2,13,4],[-4,20,4],[-3,25,3]],[2,1.6,1.4,1]);P('grave',[[3,8,8],[8,4,10],[11,.5,9]],[1,1]);P('grave',[[-4,7,8],[-9,2,7]],[1]);
 // out through the ribs and back in
 P('torso',[[2,19,3],[2.6,18.6,-3.4],[0,17,-4],[-2.6,15.6,-3.4],[-4.8,13.5,-1],[-3,11,2.5]],[2,1.4,1.4,1,1]);P('torso',[[0,17,-4],[-2.6,19.6,-3.4],[-4.8,19,-1]],[1,1]);P('torso',[[2.6,18.6,-3.4],[4.6,15,-3],[4,12,-1]],[1,1]);
 // over one shoulder, and only there above the head
 P('grave',[[5,27,3],[6.6,28,0],[6,25,-2.4]],[1,1]);
 // the skull has worn through on one side, and a root has found the eye
 skull(m,{y:23,z:-2,w:7,h:10,d:7,side:flesh,face:drawn([
  '.llllbb','n...bbk','.nn.kbb','kkk.kbb','sddnddb','sesnddb','vs..dbb','.s.ssbk','ttmtttb','.mmmmk.'],skin([188,176,148],{low:0,livid:[110,90,74]}))});
 P('head',[[2,27,3],[3.6,30,0],[2.4,29,-6],[3,28.5,-8.6],[4.6,25,-8],[4,21,-7]],[1,1,1,1,1]);
 for(const[x,l]of[[-3.8,5],[-2.6,3],[-.6,2]])A('head','hair_old',[x,33-l,-6.8],[1,l,1],hair([92,74,50]),[0,0,-7]);
 A('torso','moss_shoulder',[3,22.4,-2.4],[3,1,4],moss,[0,0,-10]);A('grave','root_ball',[-3,0,9],[7,3,6],dirt,[0,26,0]);
 // both arms are a man's still; a root has threaded the left one
 for(const[s,el,wr]of[[1,[6.8,16,0],[7.2,10,-.6]],[-1,[-8,15,0],[-9,8,-2]]]){const n=s>0?'right':'left';strut(m,'arm_'+n,[s*5.4,22,0],el,3,flesh,'upper_arm');A('forearm_'+n,'elbow',[el[0]-1.5,el[1]-1.5,-1.5],[3,3,3],s>0?bn:flesh);strut(m,'forearm_'+n,el,wr,2,flesh,'forearm');fingers(m,'forearm_'+n,[wr[0],wr[1]+.4,wr[2]-.2],flesh,{s})}
 P('arm_left',[[-4,22,2],[-7.6,19,1.4],[-7,17,-1.8],[-8.6,15,-.6]],[1,1,1],wd);P('forearm_left',[[-8.6,15,-.6],[-7.4,12,-1.8],[-10,10,-1],[-8.6,7,-3],[-10.4,3,-3]],[1,1,1,1],wd);P('forearm_left',[[-10,10,-1],[-11.6,6,0]],[1],wd);
 leg(m,1,'right',{hip,x:2.6,thigh:rags,shin:flesh,foot:flesh,tw:4,knee:flesh});leg(m,-1,'left',{hip,x:2.6,thigh:flesh,shin:flesh,foot:flesh,tw:4,knee:bn});
 for(const[s,n]of sides){P('shin_'+n,[[s*3,.5,2.5],[s*4.6,3,-.6],[s*1.6,5,-2],[s*3.8,8,-1.4]],[1,1,1])}}

// ======================================================================== Iron: drowned, bloated and split
function iron(m){const tone=[120,142,132],lv=[98,78,118],flesh=skin(tone,{livid:lv,vein:[58,72,92],low:.75}),ribs=chest(tone,{livid:lv}),wet=cloth([54,66,66],{rent:2.2,stain:[36,48,36]}),shirt=cloth([88,92,76],{rent:1.8,stain:[46,62,44]}),black=hair([42,44,36]),rp=rope([138,118,82]);
 // the belly has split, and the ribs show in the dark of it
 const split=(f,w,h,r,c)=>{const b=flesh(f,w,h,r,c);if(f!='north')return b;const jag=[...Array(h)].map(()=>r());return(x,y)=>{const t=y/(h-1),mid=w*.72-t*w*.22+(jag[y]-.5)*1.6,open=y<1||y>h-2?0:.6+1.3*Math.sin(t*Math.PI)*(.6+jag[y]*.6),d=Math.abs(x-mid);
  if(d<open)return y==3&&x>mid-1?[150,138,112,0]:[44,20,24,0];if(open&&d<open+.9)return[...sh([150,122,128],.9+r()*.2),0];return b(x,y)}};
 const A=(b,n,f,s,mat,rot)=>add(m,b,n,f,s,mat,rot),hip=13,lean=-9;
 frame(m,{hip,lean,neck:[29,-2],shx:7,shy:27,elbow:s=>[s*(s<0?10.5:9.5),19.5,0],wrist:s=>[s*(s<0?11:10),12,-1]});
 A('body','pelvis',[-5,11,-3],[10,4,6],wet);A('body','rope_belt',[-5.6,14,-4],[11,1,8],rp,[0,0,-4]);A('body','clout',[-3,7,-3.6],[5,6,1],wet,[6,0,5]);A('body','clout_back',[-1,8,2.6],[5,5,1],shirt,[-8,0,-6]);
 A('torso','belly',[-6,14,-4.5],[12,9,9],flesh);A('torso','belly_swell',[-5,15,-6],[10,7,2],split);A('torso','flank_right',[4.6,15,-3],[3,7,6],flesh,[0,0,8]);A('torso','flank_left',[-7.4,14.5,-2.5],[2,6,5],flesh,[0,0,-10]);
 A('torso','ribcage',[-6,22,-3.5],[12,6,7],ribs);A('torso','shoulders',[-7,27,-2.5],[14,2,5],flesh);A('torso','hump',[-4,26,1],[8,4,4],flesh,[18,0,0]);
 A('torso','shirt_left',[-6.6,21,-4.2],[4,8,1],shirt,[0,0,-8]);A('torso','shirt_back',[-5,19,3.7],[9,9,1],shirt,[0,0,5]);A('torso','shirt_shoulder',[-7.6,27.6,-2.8],[5,2,6],shirt,[0,0,12]);
 strut(m,'torso',[0,27,-.5],[1,31,-2],5,flesh,'neck');
 skull(m,{x:1,y:28.5,z:-2,w:8,h:10,d:7,side:flesh,face:drawn([
  '.llllll.','n......n','.nn..nn.','skk..kks','seev.eev','sesv.ses','vvs..svv','vv.ss.vv','.mmmmmm.','vmtmmmv.'],skin(tone,{livid:lv,low:0}),{livid:lv}),nose:true});
 // long hair plastered wet to skull, face and shoulders
 A('head','scalp',[-2.6,38.4,-6.4],[7,1,7],black,[0,0,8]);
 strands(m,'head',[
  [1,[0,39,-6],[-2.6,37,-7.9],[-3,32,-8],[-3.8,29,-7.4]],[1,[1,39.4,-5],[-1,37.6,-8],[-.6,35,-8.2]],[1,[-1,39,-5],[-3.8,36,-6],[-4.2,29,-5],[-5.6,27,-4],[-6.4,22,-4.4]],
  [2,[-1,39,-3],[-4,35,-2],[-4.4,28,-1],[-6,27.6,1],[-6.2,19,2]],[1,[0,39,-1],[-3.6,34,1.6],[-4,24,3]],[2,[1,39,0],[0,33,2.4],[-.6,26,4],[0,17,5]],
  [1,[2,39,0],[3,31,2.6],[2.4,22,5]],[2,[4,39,-2],[5.6,35,-1],[6,29,0],[7.4,27,-1.6]],[1,[4,39.4,-5],[5.4,36,-7],[5.2,30,-6.4],[6,23,-5]],[1,[3,39.4,-6],[4,37,-8],[4.4,34,-8]],[1,[5,38,0],[6,30,3],[5,21,4.6]]],black,'hair');
 for(const[x,y,l]of[[-4.6,20,9]])A('head','weed_hair',[x,y,-8],[1,l,1],weed,[0,0,x>0?-10:6]);
 for(const pts of[[[-7,29,-3],[-7.8,24,-4.6],[-6.6,19,-5.4],[-7.4,15,-5]],[[6,28,-4],[6.8,25,-5],[5.8,22,-6.6]],[[2,26,4.6],[3,20,5.4],[1.6,13,6]],[[-4,22,5],[-5,16,5.6]]])path(m,'torso',pts,1,weed,'weed');
 // one arm and one leg swollen far past the other
 for(const[s,n]of sides){const big=s<0,el=[s*(big?10.5:9.5),19.5,0],wr=[s*(big?11:10),12,-1];
  strut(m,'arm_'+n,[s*7,27,0],el,big?5:3,flesh,'upper_arm');A('forearm_'+n,'elbow',[el[0]-2,el[1]-2,-2],[4,4,4],flesh);strut(m,'forearm_'+n,el,wr,big?5:3,big?Z.bruised:flesh,'forearm');
  if(big){A('forearm_left','swelling',[-14,12,-3],[6,6,6],Z.bruised,[14,20,-12]);A('forearm_left','fist',[-13,8,-3.5],[5,4,5],Z.bruised,[0,0,8]);for(let i=0;i<3;i++)A('forearm_left','stub',[-12.8+i*1.7,6,-3.6],[1,3,2],flesh,[10,0,(i-1)*-9])}
  else fingers(m,'forearm_right',[wr[0],wr[1]+.4,-1],flesh);
  path(m,'forearm_'+n,[[el[0]+s*2,el[1],-1.5],[el[0]+s*3,el[1]-5,-2.4],[el[0]+s*2.2,el[1]-9,-2]],1,weed,'weed_arm')}
 // the rope that did not let him come up, and the stone at the end of it
 A('forearm_left','rope_knot',[-13.6,11.4,-3.6],[6,1,6],rp,[0,0,10]);strut(m,'chain_left',[-13,12,0],[-15,6,3],1,rp,'rope');strut(m,'chain_left_2',[-15,6,3],[-16,3,9],1,rp,'rope_end');
 A('chain_left_2','stone',[-19,0,8],[6,5,6],rock,[0,24,6]);A('chain_left_2','stone_rope',[-19.4,2,9.6],[7,1,3],rp,[0,24,6]);
 leg(m,1,'right',{hip,x:3.2,thigh:wet,shin:flesh,foot:flesh,tw:4,knee:flesh});leg(m,-1,'left',{hip,x:3.8,thigh:flesh,shin:Z.bruised,foot:Z.bruised,tw:6,knee:Z.bruised})}

// ======================================================================== Diamond: tall and wasted, and he carries her
function diamond(m){const tone=[140,142,124],flesh=skin(tone,{livid:[108,88,108],low:.4}),ribs=chest(tone),coat=cloth([70,54,42],{rent:2,band:0}),trousers=cloth([62,58,50],{rent:1.4}),bn=old_bone();
 const gown=cloth([112,88,104],{band:0,rent:.25,stain:[86,68,64]}),gown2=cloth([92,72,90],{band:0,rent:.4,stain:[70,56,54]}),cream=cloth([196,184,158],{band:0,rent:0,hem:false,folds:.5}),hers=Z.paint(c=>{c.fill(()=>sh([200,182,166],.97+c.r()*.06))}),brown=Z.paint(c=>{const o=Math.floor(c.r()*3);c.fill((x,y)=>sh([62,40,32],[1,1.22,.84][(x+o+(y>3&&x%2?1:0))%3]))},{amp:.8,rimG:.1});
 const A=(b,n,f,s,mat,rot)=>add(m,b,n,f,s,mat,rot),S=(b,a,c,th,mat,n)=>strut(m,b,a,c,th,mat,n),hip=21,lean=-13;
 const elbow=s=>[s*9,29,-3],wrist=s=>[s*2.4,32,-7];
 frame(m,{hip,lean,neck:[41,-3],shx:7,shy:38,elbow,wrist});
 m.bone('rider','torso',[0,35,3]).bone('rider_head','rider',[6,40,0]).bone('rider_arm','rider',[0,37,5]).bone('rider_leg_right','rider',[4,25,5]).bone('rider_leg_left','rider',[-4,25,5]);
 // ---- him
 A('body','pelvis',[-4,19.5,-2],[8,3,4],trousers);A('body','cord',[-4.4,21.6,-2.4],[9,1,5],rope([130,112,80]),[0,0,5]);
 A('body','coat_front_right',[2,11,-3],[3,11,1],coat,[4,0,-7]);A('body','coat_front_left',[-5,14,-3],[2,8,1],coat,[3,0,8]);
 A('torso','waist',[-2,22,-1.5],[4,8,3],ribs);A('torso','ribcage',[-5,29,-3],[10,8,6],ribs);A('torso','collar',[-7,36.5,-2.5],[14,2,5],flesh);
 A('torso','coat_side_right',[3.6,27,-3.6],[3,11,5],coat,[0,0,-5]);A('torso','coat_side_left',[-6.6,27,-3.6],[3,11,5],coat,[0,0,5]);A('torso','coat_hang',[-6,20,-2],[2,9,3],coat,[0,0,-7]);
 S('torso',[0,38,-1],[-.6,43,-3.5],3,flesh,'neck');
 skull(m,{x:-.5,y:41,z:-3.5,w:6,h:12,d:7,side:flesh,face:drawn([
  '.llll.','n....n','......','.n..n.','kk..kk','dd.ndd','dg.nde','s.ss.s','kk..kk','ks..sk','.tmmt.','..kk..'],Z.pale)});
 A('head','thin_hair',[-3.8,48,-4],[1,5,5],hair([96,90,72]),[0,0,-4]);A('head','thin_hair_back',[-2.5,44,-1.4],[6,8,1],hair([96,90,72]),[8,0,0]);
 // his arms come up to his breast and hold her hands there
 for(const[s,n]of sides){const el=elbow(s),wr=wrist(s);S('arm_'+n,[s*7,38,0],el,3,s>0?coat:flesh,'upper_arm');A('forearm_'+n,'elbow',[el[0]-1.5,el[1]-1.5,el[2]-1.5],[3,3,3],s>0?coat:bn);
  S('forearm_'+n,el,wr,2,flesh,'forearm');A('forearm_'+n,'his_palm',[s>0?1:-3,29.6,-8.6],[2,3,2],flesh,[0,0,s*22]);
  for(let i=0;i<3;i++)S('forearm_'+n,[s*2,30+i*1.1,-8.6],[-s*.8,30.4+i*1.1,-9.4],1,flesh,'his_finger')}
 leg(m,1,'right',{hip,x:3,thigh:trousers,shin:trousers,foot:flesh,tw:4,knee:flesh});leg(m,-1,'left',{hip,x:3,thigh:trousers,shin:flesh,foot:flesh,tw:4,knee:bn});
 // ---- her: her arms about his neck, her cheek against it, her dress and her legs hanging
 A('rider','bodice',[-3.5,31,2.6],[7,8,4],gown,[9,0,0]);A('rider','waist',[-3,26,3.6],[6,6,4],gown2,[4,0,0]);A('rider','sash',[-3.3,28,3.3],[7,2,5],cream);
 A('rider','skirt_hip',[-4.5,22,3.4],[9,5,5],gown);A('rider','skirt',[-4,13,6],[8,10,2],gown2,[8,0,3]);A('rider','skirt_fall',[-1,9,6.6],[5,7,1],gown,[13,0,-5]);
 A('rider','shoulders',[-5,36.5,1.6],[10,3,4],gown,[0,0,-4]);
 for(const s of[-1,1]){const sh_=[s*4.4,38,3],over=[s*5,40.6,-2.6],down=[s*3.4,36,-6.4],hand=[s*1,33,-8];
  S('rider_arm',sh_,over,3,gown,'her_sleeve');S('rider_arm',over,down,2,gown,'her_sleeve');S('rider_arm',down,hand,2,hers,'her_wrist');A('rider_arm','cuff',[down[0]-1.5,down[1]-1,down[2]-1.5],[3,1,3],cream,[0,0,s*30]);
  A('rider_arm','her_hand',[s>0?-.2:-1.8,31.4,-9.2],[2,3,1],hers,[0,0,s*34])}
 // her head rests on his shoulder, turned in to his neck
 const pv=[7.5,42.5,-1.5],H=(n,f,s,mat)=>add(m,'rider_head',n,f,s,mat,[0,0,22],pv);
 H('her_face',[4.5,39,-5],[6,7,6],(f,w,h,r,c)=>{const b=hers(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{
  if(y==3&&(x==1||x==2||x==4||x==5))return[104,76,74,0];if(y==4&&x==3)return[180,160,148,0];if(y==5&&(x==2||x==3))return[152,108,106,0];
  if(x==0&&y>=1&&y<=3||x==5&&y<=1)return[166,158,156,0];return[204,188,172,0]}});
 H('her_scalp',[4.4,45.8,-4.6],[6,1,6],brown);H('her_nape',[4.6,39,1],[6,7,2],brown);H('her_side',[10.4,40,-3],[1,6,5],brown);
 // thin strands: over her brow and one cheek, over his shoulder and down his breast, down her own back
 strands(m,'rider_head',[
  [1,[7,47,-3],[5.4,45.8,-5.8],[4.4,43,-5.8]],[1,[8,47,-3],[10,44.6,-6],[10.6,40,-6],[8.6,35,-5.4],[6.8,27,-4.8]],
  [2,[9,46.6,-2],[11,43,-3],[10.6,37,-4],[9,31,-4.8],[9.4,26,-4.6]],[1,[10,45,0],[11.6,39,0],[11,31,-2],[11.4,24,-2]],
  [2,[7,46.6,1],[7,42,2.6],[4,36,7],[3,28,8]],[2,[8,46,1],[7,36,5],[6,30,8.4],[6.4,22,9]],[1,[5,46,0],[3,41,2.6],[0,34,7.6]]],brown,'her_hair');
 for(const[s,n]of sides){const L='rider_leg_'+n,hipH=[s*3,25,5],knee=[s*7,21,-.5],ankle=[s*7.6,9+(s>0?0:2),.6];
  S(L,hipH,knee,4,gown,'her_thigh');S(L,knee,ankle,3,gown2,'her_skirted_shin');A(L,'skirt_hem',[ankle[0]-2,ankle[1]-.5,ankle[2]-2],[4,2,4],gown);
  S(L,ankle,[ankle[0],ankle[1]-2.4,ankle[2]-.4],2,hers,'her_ankle');A(L,'her_foot',[ankle[0]-1,ankle[1]-4,ankle[2]-2],[2,2,3],hers,[24,0,0])}}

export function zombie(t){
 const m=new Model('zombie_'+TIERS[t],256,t==3?512:256,4242+t);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,[12,12,13,21][t],0]);
 [leather,gold,iron,diamond][t](m);
 Z.pack(m);return Z.solidGlow(animate(m,t))}

function save(file,data){fs.mkdirSync(file.replace(/[^/]*$/,''),{recursive:true});fs.writeFileSync(file,data)}
if(process.argv[1]?.endsWith('zombie_tiers.mjs')){fs.mkdirSync('out/looks',{recursive:true}); // install.sh copies it, and write() has already placed the .bbmodel
 for(const[t,tier]of TIERS.entries()){const m=zombie(t),a='out/assets/',id=m.id;write(m);
  save(`${a}looks/zombie/${id}.json`,JSON.stringify(SETTINGS[tier],null,2)+'\n');
  save(`${a}geo/look/zombie/${id}.geo.json`,JSON.stringify(m.geo()));save(`${a}animations/look/zombie/${id}.animation.json`,JSON.stringify(m.gecko()));
  save(`${a}textures/entity/look/zombie/${id}.png`,png(m.tw,m.th,m.tex));save(`${a}textures/entity/look/zombie/${id}_glowmask.png`,png(m.tw,m.th,m.glow))}}
