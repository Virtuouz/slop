// Pictures of Celophane's second and third form as the game gets them: node celophane_rig_sheet.mjs <out folder> [veil] [cosmos]
// sides: standing, from four sides and as an outline beside a player. clips: every kind of clip at its moments.
import{draw,label,compose,title,span}from'./celophane_draw.mjs';
import{FORMS}from'./celophane_rig.mjs';
import{player}from'./celophane_lib.mjs';
const out=process.argv[2],want=process.argv.slice(3).filter(w=>FORMS[w]),P=player(),rad=y=>y*Math.PI/180,HIDE=/^(extra_|light_|orb_|spark|mote|lids)/;
/** The model as it stands at a moment of a clip, over what never stops. */
function posed(m,clip,t,all=false){m.still={...m.sample('always',t%16),...m.sample(clip,t)};delete m._q;const o=Object.create(m);m.pose=m.still;o._q=m.quads().filter(q=>all||!/^extra_/.test(q.b)&&!(HIDE.test(q.b)&&!/^doom|death/.test(clip)));m.pose=null;return o}
const put=(m,yaw,x,o={})=>({m,at:[Math.cos(rad(yaw))*x,0,Math.sin(rad(yaw))*x],...o}),VIEWS=[['FRONT',180],['SIDE',270],['BACK',0],['THREE QUARTER',212]];
export const MOMENTS=[['idle',0],['lightning_lift_right',.4],['lightning_down_right',0],['lightning_rise_left',.8],['doom_start',1.5],['doom',1],['doom_limp_left',1],['beam_charge',5],['beam_fire',.3],['face_open',2.5],['phase',2.7],['hurt',.18],
 ['weak_start',1.3],['weak',0],['arm_in_left',1.2],['arm_held_left',0],['rise',1],['rise',2.3],['descend',.9],['descend',2.6],['false_death',2.5],['false_death',5.35],['false_death',5.75]];
for(const n of want.length?want:Object.keys(FORMS)){const m=FORMS[n](),W=900,H=800,k=1.05,cells=[[title(3600,`${n}: AS THE GAME GETS HER`,`${m.count()} BOXES. PLAYER 1.8 BLOCKS`),0,0]],stand=posed(m,'idle',0),body=o=>/^(thigh|shin|foot|tail|hips_skin|torso_skin|neck_skin|arm_|fore|hand|knuckles|finger|thumb|head_skin|face|nose)/.test(o);
 for(const[i,[l,yaw]]of VIEWS.entries()){const q=span([stand],yaw),mid=(q[0]+q[1])/2;cells.push([label(draw(W,H,[put(stand,yaw,-mid),put(P,yaw,q[0]-mid-6)],{yaw,scale:.95,base:H-40,pitch:4,env:'end'}),l),i*W,100]);
  cells.push([label(draw(W,H,[put(stand,yaw,0,{only:body})],{yaw,scale:k,base:H-40,pitch:0,env:'ink'}),'OUTLINE, '+l),i*W,100+H]);cells.push([label(draw(W,H,[put(stand,yaw,0,{only:body})],{yaw,scale:1.9,base:H+440,pitch:0}),'THE BODY ALONE, '+l),i*W,100+2*H])}
 compose(`${out}/rig_${n}.png`,3600,100+3*H,cells);
 const c=[],w=600,h=560;for(const[i,[clip,t]]of MOMENTS.entries()){const low=/^weak/.test(clip),high=/^(rise|descend)/.test(clip),yaw=212;c.push([label(draw(w,h,[put(posed(m,clip,t),yaw,0),put(P,yaw,-250)],{yaw,scale:low?.9:high?.5:.7,base:h-(low?120:30),pitch:low?12:4,env:'end'}),clip.replace(/_/g,' '),t+' S'),i%6*w,Math.floor(i/6)*h])}
 compose(`${out}/rig_${n}_clips.png`,3600,Math.ceil(MOMENTS.length/6)*h,c)}
