// Stand-ins that show the tier looks working, until #23 and #30 make the real creepers. Each is the
// same simple body drawn at its own size, with one more thing on it than the tier below, and the
// bone names of walking_cataclysm so that the boss moves play on it.
import{Model,EMB,HOT,char,bone,slag,rust,core,throat,rim,eyes,R,P,Sc,wave,jaws,finishLook}from'./kit.mjs';

const TIERS=['leather','gold','iron','diamond','netherite','nether_star'];
const SIZES={leather:1,gold:1.1,iron:1.25,diamond:1.5,netherite:2.2,nether_star:3.5};

function creeper(tier){
 const t=TIERS.indexOf(tier),k=SIZES[tier],tex=k<1.4?128:k<2.5?256:512;
 const m=new Model('creeper_'+tier,tex,tex,7+t);
 // Positions grow with the size, and boxes keep whole pixels, so the detail stays as fine.
 const at=(...v)=>v.map(a=>a*k),px=(...v)=>v.map(a=>Math.max(1,Math.round(a*k)));
 const box=(b,[x,y,z],[w,h,d],mat,o={})=>{const s=px(w,h,d);m.cube(b,[x*k-s[0]/2,y*k,z*k-s[2]/2],s,mat,{name:o.name||b,rot:o.rot,pivot:o.rot?at(x,y,z):undefined,inflate:o.inflate})};
 const hide=rim(char(t<1?.3:.35+t*.04,t<1?[58,54,54]:[44,40,42])),iron=rim(rust([52,50,54],[96,50,30])),crust=rim(slag([56,48,46],t>2?.008:0));
 m.bone('root',null,[0,0,0]).bone('body','root',at(0,8,0)).bone('torso','body',at(0,9,0),[-6,0,0]);
 box('torso',[0,7,0],[8,13,5],hide);
 for(let i=0;i<3;i++)box('torso',[0,10+i*3,-2.6],[9,1,1],rim(bone),{name:'rib'});
 m.bone('core','torso',at(0,13,-1));box('core',[0,11,-1.4],[3,4,3],core);
 m.bone('neck','torso',at(0,20,0)).bone('look','neck',at(0,20,-1)).bone('head','look',at(0,20,-1));
 box('head',[0,20,-1.5],[9,7,8],eyes(hide,t==1?[12,9,10]:HOT,[[Math.round(1*k),Math.round(2*k)],[Math.round(6*k),Math.round(2*k)]],{size:Math.max(1,Math.round(2*k)),glow:t==1?0:1}));
 const open=t<2?0:14+t*4;
 for(const s of[-1,1]){const n=s>0?'jaw_right':'jaw_left';m.bone(n,'head',at(s*3,21,-1),[-open*.5,0,s*open*.4]);box(n,[s*2.2,18.5,-3],[4,2,6],hide)}
 for(const[fb,z]of[['front',-3],['back',3]])for(const s of[-1,1]){const n=`leg_${fb}_${s>0?'right':'left'}`,w=t>2?5:4;
  m.bone(n,'root',at(s*3,8,z));box(n,[s*(3+(t>2?.6:0)),3.5,z],[w,5,w],hide);
  m.bone(n+'_lower',n,at(s*3,4,z));box(n+'_lower',[s*(3+(t>2?1:0)),0,z*1.15],[w-(t==3&&s<0?2:1),4,w-1],hide)}
 // Each tier adds to the outline of the one before.
 if(t>=1){m.bone('ash_stub','torso',at(0,20,2));box('ash_stub',[-2,19,2.5],[2,4,2],crust,{rot:[22,0,10]})}
 if(t>=2){box('torso',[5,15,0],[5,7,6],crust,{name:'slag_side',rot:[0,0,-14]});box('torso',[5.5,20,.5],[4,4,4],crust,{name:'slag_top',rot:[8,20,-20]})}
 if(t>=3){for(const[n,x,h,z]of[['chimney_left',-3,8,3],['chimney_mid',0,11,4],['chimney_right',3,6,3.5]]){m.bone(n,'torso',at(x,18,z));box(n,[x,18,z],[3,h,3],iron,{rot:[14,0,-x*3]})}
  for(let i=0;i<4;i++)box('torso',[-3+i*2,8,-3.4],[1,11,1],iron,{name:'grate'})}
 if(t>=4){for(const s of[-1,1]){box('torso',[s*5,15,1],[4,6,7],crust,{name:'shoulder',rot:[0,0,s*-12]});box('torso',[s*5,20,2],[3,5,3],crust,{name:'shoulder_stack',rot:[18,0,s*-16]})}}
 if(t>=5){box('torso',[0,16,4],[10,7,6],crust,{name:'hill'});box('torso',[0,21,4],[6,4,4],crust,{name:'peak'});
  for(const[x,y,h]of[[-4,21,4],[3,22,6],[0,24,4],[-2,23,3]])box('torso',[x,y,6],[2,h,2],iron,{name:'stack',rot:[10,0,-x*4]});
  box('head',[0,17,-3],[11,2,7],rim(char(.6)),{name:'gate_jaw'})}
 // What comes on in stages before a move: a glow in the mouth, then on the back.
 const stage=(name,parent,p,s)=>{m.bone(name,parent,at(...p));box(name,p,s,throat);return name};
 const warnings=[stage('warn_mouth','head',[0,20.2,-3.6],[7,1,6])];
 warnings.push(stage('warn_chest','torso',[0,9,-3],[6,9,1]));
 if(t>=1)warnings.push(stage('warn_stub','ash_stub',[-2.9,23,3.6],[2,1,2]));
 if(t>=3){for(const[n,x,h,z]of[['chimney_left',-3,8,3],['chimney_right',3,6,3.5],['chimney_mid',0,11,4]])warnings.push(stage('warn_'+n,n,[x+x*.13,18+h-.3,z+h*.24],[2,2,2]))}
 m.bone('charge_marks','head',at(0,27,-1));for(const s of[-1,1])box('charge_marks',[s*3,26,-1],[1,2,1],(f,w,h,r)=>()=>[120,190,255,1]);
 m.pack();
 const stages=warnings.map(n=>[n]);
 // A placeholder never takes the place of a boss's own model.
 const settings={placeholder:true,size:k,warnings:{default:stages,fuse:stages},parts:{charged:{show:['charge_marks']}}};
 if(tier=='leather'){
  settings.strikes={cinder_spit:1,cinder_dash:1.5,lesser_fissure:1.5};
  const legs={};['leg_front_left','leg_front_right','leg_back_left','leg_back_right'].forEach((l,i)=>{const s=i==0||i==3?1:-1;legs[l]={r:wave(1,a=>[a*28*s,0,0])};legs[l+'_lower']={r:wave(1,(a,c)=>[-Math.max(0,c*s)*20,0,0])}});
  const move=(len,strike,lean,low=0)=>({length:len,loop:'once',keys:{body:P([[0,0,0,0],[strike*.8,0,low,2],[strike,0,low,-3],[len,0,0,0]]),torso:R([[0,0,0,0],[strike*.8,lean,0,0],[strike,-lean,0,0],[len,0,0,0]]),...jaws([[0,0],[strike*.8,-6],[strike,30],[len,0]])}});
  m.anims={
   idle:{length:3,loop:'loop',keys:{torso:{r:wave(3,a=>[a*1.5,0,0])},core:{s:wave(3,a=>1+Math.max(0,a)*.15)}}},
   walk:{length:1,loop:'loop',keys:{...legs,body:{r:wave(1,a=>[0,0,a*3])}}},
   attack:{length:.45,loop:'once',keys:{torso:R([[0,0,0,0],[.12,18,0,0],[.25,-22,0,0],[.45,0,0,0]]),...jaws([[0,0],[.12,28],[.25,-6],[.45,0]])}},
   hurt:{length:.4,loop:'once',keys:{torso:R([[0,0,0,0],[.1,10,0,8],[.4,0,0,0]])}},
   death:{length:1,loop:'hold',keys:{body:P([[0,0,0,0],[1,0,-7,0]]),torso:R([[0,0,0,0],[.3,18,0,0],[1,-55,0,12]]),core:Sc([[0,1],[.3,1.6],[1,.2]])}},
   swell:{length:1.5,loop:'hold',keys:{torso:R([[0,0,0,0],[1.5,14,0,0]]),core:Sc([[0,1],[1.5,2.2]]),...jaws([[0,0],[1.5,26]])}},
   cinder_spit:move(1.6,1,20),cinder_dash:move(2.2,1.5,14,-4),lesser_fissure:move(2.2,1.5,30,2)};
 }
 finishLook(m,{look:'creeper_'+tier,settings});
}
TIERS.forEach(creeper);
