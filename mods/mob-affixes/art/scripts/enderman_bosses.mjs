// The Netherite boss, the Rift Colossus (the Nether Star form is in enderman_starved.mjs): folded over, as if it stood
// under a ceiling too low for it. The back arches up, the hands rest on the ground, and the face hangs below the shoulders.
import{Model,sh,mix}from'./kit.mjs';
import{V,VD,sky}from'./enderman_lib.mjs';
import{skin,cloth,lining,sheen,ribs,bonem,pale,tip,strut,chain,drape,fray,veins,burn,shard,HOT}from'./enderman_parts.mjs';
import{skull}from'./enderman_starved.mjs';
import{fingers,strands,warnings,clawLight,claws,crest,writeLook}from'./enderman_boss_kit.mjs';
import{colossusMoves,SETTINGS}from'./enderman_boss_moves.mjs';
import{starved}from'./enderman_starved.mjs';
const SIDES=[[1,'right'],[-1,'left']],lid=pale(.46,.16),lid_=pale(.34,.12),ridge=pale(.42,.14);

export function colossus(){const m=new Model('enderman_netherite',256,512,61);
 m.bone('root',null,[0,0,0]).bone('body','root',[0,45,12]);
 m.cube('body',[-5,43,9],[10,6,7],skin,{name:'pelvis'});
 // legs: the knees high and far out in front of the hips
 for(const[s,n]of SIDES){const h=[s*3.5,46,12],k=[s*9,34,-1],a=[s*7,16,15],c=[s*7.5,2,9];
  m.bone('leg_'+n,'body',h);chain(m,'leg_'+n,[h,k],[4],skin,'thigh_'+n,[4],2);
  m.bone('shin_'+n,'leg_'+n,k);chain(m,'shin_'+n,[k,a,c],[3,3],sheen,'shin_'+n,[3,3],1.6);
  m.bone('foot_'+n,'shin_'+n,c);chain(m,'foot_'+n,[c,[s*8,1,2]],[3],skin,'foot_'+n,[2]);
  for(const d of[-1.4,0,1.4])strut(m,'foot_'+n,[s*8+d*.6,1,2.5],[s*8+d*1.6,.5,-4+Math.abs(d)],1,1,tip,'toe_'+n)}
 // the back: up from the hips, over in a high arch and down again to the shoulders
 m.bone('torso','body',[0,46,12]);
 const spine=[[0,46,12],[0,56,13],[0,66,8],[0,72,-1],[0,70,-10],[0,64,-15]];
 chain(m,'torso',spine,[5,6,7,8,9],ribs,'spine',[5,5,6,6,6],2);
 // vertebrae press through the shroud along the arch, highest in the middle
 [[58,16,1,.45,1],[63,14,.9,.6,1],[68,11,.75,.75,2],[72,6,.4,.95,3],[74,1,0,1,3],[73,-5,-.35,.95,2],[71,-10,-.6,.8,2],[67,-14,-.8,.6,1]].forEach(([y,z,nz,ny,h],i)=>{
  const L=Math.hypot(ny,nz),on=t=>[(i%2?.5:-.5),y+ny/L*t,z+nz/L*t];
  strut(m,'torso',on(1.5),on(3+h*.7),3,3,ridge,'vertebra_'+i,.8);strut(m,'torso',on(2.8+h*.7),on(3.6+h),1,2,ridge,'spur_'+i,.3)});
 // ribs curve down and in under the arch, round what is inside
 for(const[s,n]of SIDES)[[[4,70,3],[9,66,3],[6,63,5]],[[5,69,-5],[10,65,-6],[6,59,-5]],[[6,71,-13],[10,63,-12],[5,55,-10]]].forEach((p,i)=>chain(m,'torso',p.map(([x,y,z])=>[s*x,y,z]),[2,1],bonem,'rib_'+n+i,[2,2],1.4));
 m.cube('torso',[-4,56,-6],[8,11,14],sky(.035,.75),{name:'rift_sky'});
 // the chest hangs from the shoulders, and its eye looks out from under them: shut to a slit
 m.cube('torso',[-7,52,-12],[14,13,7],ribs,{name:'breast',rot:[-10,0,0],pivot:[0,65,-9]}).cube('torso',[-5,48,-9],[10,4,5],ribs,{name:'breast_low',rot:[-18,0,0],pivot:[0,52,-7]});
 // behind the lids, the eye; shut, only a thin line of light shows where they meet
 const eye=(f,w,h,r)=>(x,y)=>{if(f!='north')return[16,11,26,0];const X=Math.abs(x+.5-w/2);return[...mix([206,184,250],[128,72,206],Math.max(0,1-X/3)),.85]};
 m.bone('chest_eye','torso',[0,57,-13]).cube('chest_eye',[-6,53,-13.6],[12,6,2],eye,{name:'chest_eye'});
 // the lids, on the bones that close the rift: two curved folds that meet along a line, each with a crease beyond it
 for(const[s,n]of SIDES){const R='rift_'+n;m.bone(R,'torso',[s*6,57,-15]);
  const curve=(ys,z,w,name,mat,d=2)=>chain(m,R,[[s*7.6,ys[0],z+.9],[s*3.9,ys[1],z],[s*-.3,ys[2],z-.2]],[w,w],mat,name,[d,d],1.2);
  curve([58,58,57.7],-15,4,'lid_top_'+n,lid);curve([56,54.2,53.7],-14.8,3,'lid_low_'+n,lid_);
  curve([58.5,62,62.6],-13.9,1,'crease_'+n,lid_,3);curve([55.8,51.6,50.8],-13.6,1,'bag_'+n,lid_,3)}
 // shoulders, and a neck that hangs down and out to one side, so that the eye stays in sight
 for(const[s,n]of SIDES)chain(m,'torso',[[0,67,-14],[s*10,63,-15]],[6],sheen,'shoulder_'+n,[6],2);
 m.bone('neck','torso',[0,66,-17]);
 const nk=[[0,66,-17],[7,61,-21],[9,51,-22],[7,45,-22]];
 chain(m,'neck',[...nk,[6.6,43,-25.5]],[5,4,4,4],skin,'neck',[5,4,4,4],1.8);
 // the face hangs upside down
 const at=nk.at(-1),hp=[at[0],at[1],at[2]];
 m.bone('look','neck',hp).bone('head','look',hp,[0,0,158]);
 skull(m,at[0],at[1]-3,at[2]);
 // knots of bone at knees and elbows
 for(const[s,n]of SIDES){m.cube('shin_'+n,[s*9-3,31,-4],[6,5,4],s>0?bonem:skin,{name:'knee_'+n,inflate:-.4,rot:[20,0,s*12],pivot:[s*9,34,-1]})}
 // arms: the elbows high and behind, the long hands flat on the ground
 for(const[s,n]of SIDES){const a=[s*10,63,-15],e=[s*(s>0?19:17),s>0?44:49,-3],w=[s*(s>0?15:13),5,s>0?-27:-22];
  m.bone('arm_'+n,'torso',a);chain(m,'arm_'+n,[a,e],[5],skin,'upper_arm_'+n,[5],2.4);
  m.bone('forearm_'+n,'arm_'+n,e);chain(m,'forearm_'+n,[e,[(e[0]+w[0])/2,(e[1]+w[1])/2+2,(e[2]+w[2])/2+1],w],[4,3],sheen,'forearm_'+n,[4,3],1.6);
  m.cube('forearm_'+n,[e[0]-3,e[1]-2,e[2]-1.5],[6,5,5],skin,{name:'elbow_'+n,inflate:-.5,rot:[0,0,s*25],pivot:e});
  strut(m,'forearm_'+n,[e[0],e[1]+1,e[2]+2],[e[0]+s*3,e[1]+(s>0?8:5),e[2]+5],2,2,tip,'elbow_spur_'+n,.6);
  m.bone('hand_'+n,'forearm_'+n,w);chain(m,'hand_'+n,[w,[w[0],2,w[2]-4]],[5],pale(.62,.22),'palm_'+n,[3],1);
  [[-2.4,11],[-.6,15],[1.4,13]].forEach(([d,l],i)=>{const b=[w[0]+d,1.5,w[2]-4],c=[b[0]+d*1.1,3,b[2]-l*.5],f=[b[0]+d*1.7,.5,b[2]-l];chain(m,'hand_'+n,[b,c,f],[2,1],tip,'claw_'+n+i,[2,1],1)});
  chain(m,'hand_'+n,[[w[0]-s*2,3,w[2]-1],[w[0]-s*6,1,w[2]-5],[w[0]-s*7,.5,w[2]-10]],[2,1],tip,'thumb_'+n,[2,1]);
  m.bone('item_'+n,'hand_'+n,[w[0],3,w[2]-5])}
 // the shroud hangs from the arch in long torn pieces
 const D=(n,x,y,z,len,w,o)=>drape(m,n,[x,y,z],len,w,o);
 for(const[s,n]of SIDES){D('mantle_back_'+n,s*4,69,6,s>0?42:50,9,{flare:10,drift:s*3});
  D('mantle_side_'+n,s*7,69,0,s>0?28:36,10,{flare:3,drift:2});
  D('mantle_front_'+n,s*8,66,-16,0,0);D('waist_front_'+n,s*3,45,9,0,0);
  D('waist_back_'+n,s*4,47,16,s>0?32:39,8,{flare:6,drift:s*2});
  D('waist_side_'+n,s*5,46,12,0,0)}
 D('mantle_back_mid',0,71,4,53,9,{flare:16,drift:-2,mat:lining});
 // pieces come loose and hang round the arch and the hanging head
 for(const[x,y,z,w,h,rz,mat]of[[-13,75,2,3,5,30,skin],[11,80,-6,2,4,-40,bonem],[-5,83,-4,2,2,45,ridge],[4,84,6,4,3,20,skin],[20,62,4,2,5,-25,skin],[-22,56,-10,2,3,35,bonem],[15,36,-24,2,2,45,sky(.3,1.2)],[-4,34,-22,1,1,30,sky(.3,1.2)],[1,29,-23,2,2,20,pale(.7,.3)]])shard(m,'torso',[x,y,z],[w,h,2],[20,15,rz],mat);
 m.bone('carried_block','body',[0,20,-24]);
 // small hands have hooked themselves over the edges of its chest from inside
 for(const[s,n]of SIDES)fingers(m,'torso',[0,1,2,3].map(i=>{const y=54+i*3.2+(s<0?1.4:0),out=i==1||i==2?1.5:0;return[[s*4.5,y,-10],[s*(7.6+out*.3),y+.6,-15.5-out*.4],[s*(5.4-out*.5),y-1.4,-15.8]]}),'inner_hand_'+n);
 strands(m,'torso',[[-9,58,-11,16,-2],[-5,50,-10,22,1],[3,49,-9,13,0],[8,55,-11,27,2],[-13,60,-6,30,-1],[12,62,-2,19,1],[0,69,8,24,0,3],[6,66,12,34,1,2]]);
 for(const[s,n]of SIDES){strands(m,'forearm_'+n,[[s*(s>0?18:16),s>0?36:40,-10,17,s],[s*15.5,24,-18,9,0]]);clawLight(m,n)}
 // shards out of the arch of the back and out of the ribs
 warnings(m,'torso',[[[0,73,-4],[0,1,.25],30,5],[[0,67,9],[0,.6,1],24,5],[[5,69,4],[.6,.8,.4],28,5],[[9,66,-6],[1,.55,0],30,5],[[9,61,-11],[1,0,-.35],24,4],[[6,57,-10],[.9,-.55,-.4],18,4],[[4,71,-12],[.35,1,-.35],22,4]]);
 m.pack();fray(m,8);paint(m);claws(m);m.anims=colossusMoves(m);return m}

/** The settings files of TIERS.md. The shards grow in three stages; a veil and a sweep light the claws instead, and
 * a pull lights the one hand that takes hold. */
export const settings=star=>{const both=['warn_claws_right','warn_claws_left'],{strikes,walk}=SETTINGS[star?'star':'colossus'],light=(stages)=>stages.map((s,i)=>star?[...s,'heart_'+(i+1)]:s);
 return{size:star?3.1:1.8,shadow:star?1.9:1.7,strikes,
 speeds:{walk:walk.walk.speed/16,run:walk.run.speed/16,sightless_walk:walk.walk.speed/16},tracking:{bone:'look',range:32,yaw:70,pitch:35},
 warnings:{default:light([['warn_1'],['warn_2'],['warn_3']]),swipe:light([both,['warn_1']]),veil:light([both,[],[]]),void_pull:light([['warn_claws_right'],[],[]]),eye_seals:[],eye_opens:[],spawn:[]},
 hurt:{to_end:true},death:{red_ticks:10},own_recovery:['void_gaze','rift_orbs','rift_orbs_enraged','enrage']}};

/** Cracks all over the body, the more the bigger the piece; the hems burn. */
function paint(m){const around=['north','east','west','south'],big=/^(spine|pelvis|breast|shoulder|neck|thigh)/;
 veins(m,big,{share:.5,faces:around,hot:.14});
 veins(m,/^(breast|spine|upper_arm|thigh)/,{share:.3,faces:around,min:6});
 veins(m,/^(upper_arm|forearm|shin)/,{share:.32,faces:around});
 veins(m,/^(lid_|crease_|bag_)/,{share:.55,glow:.5,min:2,col:[VD,V,[40,18,70]],hot:.05});
 veins(m,/^drape_\w+_top$/,{share:.3,faces:['north','south'],min:8});
 veins(m,/^(face_|skull_)/,{share:.3,glow:0,col:[[96,82,112],[96,82,112],[96,82,112]],min:1,branch:.3});
 burn(m,/^drape_\w+_end$/,.4)}

if(process.argv[1]?.endsWith('enderman_bosses.mjs'))for(const star of[false,true])writeLook(star?starved():colossus(),settings(star));
