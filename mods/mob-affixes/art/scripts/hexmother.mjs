import{Model,finish,cl,sh,mix,bone,stone,stamp,wave,R,P,Sc,shake}from'./kit.mjs';
const GRN=[128,255,52],PALE=[222,255,150],DGRN=[48,150,30];
// cloth: folded, mouldy, with a tattered lower edge
const cloth=(base,{rag=1,patch=0}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map((_,i)=>(i%3==1?1.16:i%3==2?.82:1)*(.92+r()*.16)),
 torn=[...Array(w)].map(()=>rag&&h>4&&r()<.6?1+(r()<.4):0),px=Math.floor(r()*Math.max(1,w-3)),py=Math.floor(r()*Math.max(1,h-4));
 return(x,y)=>{let k=col[x]*(.86+g[y*w+x]*.28);if(y==0)k*=1.2;if(f=='down')k*=.55;let c=base;if(patch&&w>3&&h>5&&x>=px&&x<px+3&&y>=py&&y<py+3){c=[86,70,50];if(x==px||y==py)k*=.7}
  if(f!='up'&&f!='down'&&y>=h-torn[x])k*=.42;if(g[y*w+x]>.975)c=[62,74,42];return[...sh(c,k),0]}};
const robe=cloth([50,42,54],{patch:1}),robe2=cloth([64,56,46],{patch:1}),shawl=cloth([46,56,42]),dark=cloth([22,19,25],{rag:0}),hoodM=cloth([42,34,48],{rag:0});
const wood=stone([48,34,24],[92,68,44],{streak:.35}),iron=stone([52,48,50],[104,70,48],{edge:.7}),leather=stone([50,32,22],[84,56,34]),skin=stone([96,108,80],[128,136,102],{edge:.8});
const gauze=(f,w,h,r)=>(x,y)=>{let k=((x+y)%2?1.14:.82)*(.9+r()*.2);if(x%3==0)k*=.82;return[...sh([52,50,60],k),0]};
const veil=stamp(gauze,'north',['........','........','.ab..ba.','.dd..dd.','........'],{a:[...PALE,1],b:[...GRN,1],d:[...DGRN,.7]});
const flame=(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)*.65)/w;const c=d<.3?PALE:d<.75?GRN:DGRN;return[...(r()>.85?mix(c,DGRN,.5):c),1]};
const brew=(f,w,h,r)=>(x,y)=>y==0?[120,150,140,0]:[...(r()<.25?PALE:GRN),.95];
const glass=stone([66,80,70],[104,120,104]);
const m=new Model('hexmother',128,128,31);
m.bone('root',null,[0,0,0]).bone('body','root',[0,12,1]);
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*2.2;m.bone('leg_'+n,'root',[x,8,1]);
 m.cube('leg_'+n,[x-1,1,0],[2,8,2],dark,{name:'shin'}).cube('leg_'+n,[x-1.5,0,-4],[3,2,6],leather,{name:'shoe'}).cube('leg_'+n,[x-.5,1,-6],[1,1,2],leather,{name:'shoe_curl',rot:[20,0,0]});}
// hips and layered ragged skirts
m.cube('body',[-5,11,-3],[10,5,8],robe,{name:'hips'}).cube('body',[-5,14,-3],[10,2,8],leather,{name:'belt',inflate:.35}).cube('body',[-4,8,-2],[8,4,6],robe2,{name:'underskirt'});
m.bone('skirt_front','body',[0,13,-3],[13,0,0]).bone('skirt_back','body',[0,13,5],[-19,0,0]).bone('skirt_left','body',[5,13,1],[0,0,16]).bone('skirt_right','body',[-5,13,1],[0,0,-16]);
const F='skirt_front',B='skirt_back';
m.cube(F,[-5.4,3,-3.8],[3,10,1],robe).cube(F,[-2.4,4,-3.6],[4,9,1],robe2).cube(F,[1.6,1.4,-3.9],[4,12,1],robe).cube(F,[-4.6,8,-4.6],[5,6,1],shawl,{rot:[0,0,8]}).cube(F,[1,9.5,-4.8],[4,4,1],robe2,{rot:[0,0,-12]});
m.cube(B,[-5.6,1.4,4.6],[4,12,1],robe).cube(B,[-1.6,2.6,4.9],[3,11,1],robe2).cube(B,[1.4,1,4.5],[4,12,1],robe).cube(B,[-4,8,5.4],[8,6,1],shawl,{rot:[-4,0,-5]});
for(const s of[-1,1]){const n=s<0?'right':'left',K='skirt_'+n,X=(a)=>s>0?a:-a-1;
 m.cube(K,[X(4.6),2+(s<0?1:0),-3],[1,11-(s<0?1:0),4],s<0?robe2:robe).cube(K,[X(4.9),s<0?1.6:3,1],[1,s<0?11:10,4],s<0?robe:robe2).cube(K,[X(5.6),8,-2],[1,6,6],shawl,{rot:[0,0,s*6]});}
// bent torso with its hump and shawl
m.bone('torso','body',[0,15,1],[-27,0,0]);
m.cube('torso',[-4,13.6,-2],[8,7,6],robe,{name:'waist'}).cube('torso',[-5,19,-2.6],[10,7,7],robe,{name:'chest'})
 .cube('torso',[-5,21,3],[10,9,5],shawl,{name:'hump',rot:[-9,0,0]}).cube('torso',[-3,24,7],[7,7,3],robe,{name:'hump_top',rot:[-16,0,7]})
 .cube('torso',[-6.5,24,-3.4],[13,3,9],shawl,{name:'mantle'}).cube('torso',[-6.8,21,-3.8],[4,4,1],shawl,{name:'mantle_rag',rot:[0,0,8]}).cube('torso',[2.6,19,-3.9],[3,6,1],shawl,{name:'mantle_rag',rot:[0,0,-7]}).cube('torso',[-2,17,-2.9],[3,8,1],robe2,{name:'stole'});
// head
m.bone('neck','torso',[0,26,-2],[25,0,0]).cube('neck',[-2,25,-4],[4,3,4],skin);
m.bone('look','neck',[0,27,-3]).bone('head','look',[0,27,-3],[-3,0,4]);
m.cube('head',[-4,27,-7],[8,8,7],dark,{name:'face'})
 .cube('head',[-5,34,-7.4],[10,3,9],hoodM,{name:'hood_top'}).cube('head',[-5.6,26.5,-6],[2,9,7],hoodM,{name:'hood_side'}).cube('head',[3.6,26.5,-6],[2,9,7],hoodM,{name:'hood_side'}).cube('head',[-4,26,-.6],[8,9,3],hoodM,{name:'hood_back'})
 .cube('head',[-5.5,33.4,-8.6],[11,2,2],shawl,{name:'brim',rot:[0,0,-3]});
m.bone('veil','head',[0,34,-7.4],[0,0,0]).cube('veil',[-4,26,-8],[8,8,1],veil).cube('veil',[-3.6,23,-7.8],[2,3,1],gauze).cube('veil',[-.6,24,-7.8],[1,2,1],gauze).cube('veil',[1.4,21.6,-7.8],[2,5,1],gauze);
m.bone('hood_tip','head',[0,36.5,-2],[14,0,9]).cube('hood_tip',[-3,36,-5],[6,5,6],hoodM);
m.bone('hood_tip2','hood_tip',[0,40.5,-2],[24,0,16]).cube('hood_tip2',[-2,40,-4],[4,5,4],hoodM);
m.bone('hood_tip3','hood_tip2',[0,44.5,-2],[46,0,24]).cube('hood_tip3',[-1,44,-3],[2,5,2],hoodM).cube('hood_tip3',[-.5,48.5,-2.5],[1,2,1],shawl);
// horns: the right one whole, the left snapped off
m.cube('head',[-8,33,-4.5],[3,3,3],bone,{name:'horn_base'}).cube('head',[-10,34,-4],[2,6,2],bone,{name:'horn',rot:[0,0,18]}).cube('head',[-10.6,39,-3.5],[1,4,1],bone,{name:'horn_tip',rot:[-18,0,-4]})
 .cube('head',[5,33,-4.5],[3,3,3],bone,{name:'horn_base'}).cube('head',[6.8,34,-4],[2,4,2],bone,{name:'horn_broken',rot:[0,0,-34]});
// right arm and staff
const arm=(s,rx,rz,fx)=>{const n=s<0?'right':'left',x=s*6.5;m.bone('arm_'+n,'torso',[s*5.5,24.5,0],[rx,0,rz]).cube('arm_'+n,[x-1.5,18.5,-1.5],[3,7,3],robe,{name:'sleeve'});
 m.bone('forearm_'+n,'arm_'+n,[x,19,0],[fx,0,0]).cube('forearm_'+n,[x-1.5,13,-1.5],[3,7,3],robe,{name:'forearm',inflate:.1}).cube('forearm_'+n,[x-2,13,-2],[4,3,4],robe2,{name:'cuff'}).cube('forearm_'+n,[x-1+s,9,0],[2,5,2],shawl,{name:'cuff_rag'});
 m.bone('hand_'+n,'forearm_'+n,[x,13,0]).cube('hand_'+n,[x-1.5,10,-1.5],[3,3,3],skin,{name:'hand'});};
arm(-1,45,-20,42);arm(1,36,12,30);
for(const[dx,l]of[[-1.5,3],[0,4],[1.5,3]])m.cube('hand_left',[6.5+dx-.5,10.4-l,-1.6],[1,l,1],skin,{name:'claw',rot:[12,0,0]});
m.cube('hand_right',[-6.6,10.6,-2.2],[3,2,1],skin,{name:'fingers'});
m.bone('vial','hand_left',[6.5,11.5,0]).cube('vial',[5.5,10.5,-1],[2,2,2],brew,{name:'vial',inflate:-.2}).cube('vial',[6,12,-.5],[1,1,1],leather,{name:'cork',inflate:-.2});
const H=[-6.5,11.5,0],at=(x,y,z)=>[H[0]+x,H[1]+y,H[2]+z];
m.bone('staff','hand_right',H,[-58,0,17]);
m.cube('staff',at(-1,-12,-1),[2,13,2],wood,{name:'shaft_low',rot:[0,0,3]}).cube('staff',at(-1.3,.5,-1),[2,11,2],wood,{name:'shaft_mid',rot:[0,0,-6]}).cube('staff',at(-.8,11,-1),[2,11,2],wood,{name:'shaft_top',rot:[0,0,7]})
 .cube('staff',at(-2,9.5,-1.5),[3,3,3],wood,{name:'knot',rot:[0,20,30]}).cube('staff',at(-1.5,21,-1.5),[3,3,3],wood,{name:'head_knot',rot:[0,0,20]}).cube('staff',at(.4,23,-.5),[1,4,1],wood,{name:'twig',rot:[0,0,-35]})
 .cube('staff',at(-8,23,-.5),[8,2,1],iron,{name:'hook',rot:[0,0,-4]}).cube('staff',at(-8.6,21,-.5),[1,3,1],iron,{name:'hook_end'}).cube('staff',at(-1,-13,-1),[2,2,2],iron,{name:'ferrule',inflate:.3});
const L=at(-7,23,0),l=(x,y,z)=>[L[0]+x,L[1]+y,L[2]+z];
m.bone('lantern','staff',L,[0,0,-3]);
m.cube('lantern',l(-.5,-3,-.5),[1,3,1],iron,{name:'chain'}).cube('lantern',l(-2.5,-4,-2.5),[5,1,5],iron,{name:'cap'}).cube('lantern',l(-1.5,-5,-1.5),[3,1,3],iron,{name:'cap_lip',inflate:.4}).cube('lantern',l(-1.5,-9,-1.5),[3,4,3],flame,{name:'flame'}).cube('lantern',l(-2.5,-10,-2.5),[5,1,5],iron,{name:'base'});
for(const[x,z]of[[-2.1,-2.1],[1.1,-2.1],[-2.1,1.1],[1.1,1.1]])m.cube('lantern',l(x,-9,z),[1,5,1],iron,{name:'post'});
// hanging charms
const charm=(n,parent,p,len,rot=[0,0,0])=>{m.bone(n,parent,p,rot).cube(n,[p[0]-.5,p[1]-len,p[2]-.5],[1,len,1],leather,{name:'string',inflate:-.25});return(x,y,z)=>[p[0]+x,p[1]-len+y,p[2]+z]};
let c=charm('charm_bones','body',[-2.8,15,-5.4],5);
m.cube('charm_bones',c(-.5,-3.6,-.5),[1,4,1],bone,{rot:[0,0,28]}).cube('charm_bones',c(-.5,-3.6,-.3),[1,4,1],bone,{rot:[0,0,-28]}).cube('charm_bones',c(-1,-5,-1),[2,2,2],bone,{name:'tiny_skull'});
c=charm('charm_bottle','body',[3.6,15,-5.6],4);
m.cube('charm_bottle',c(-1.5,-4,-1.5),[3,4,3],brew,{name:'bottle'}).cube('charm_bottle',c(-.5,0,-.5),[1,1,1],leather,{name:'cork',inflate:.2});
c=charm('charm_doll','head',[8.6,35.4,-4],6,[2,0,-4]);
m.cube('charm_doll',c(-1.5,-3,-1),[3,3,2],stone([110,88,58],[150,124,84]),{name:'doll_head'}).cube('charm_doll',c(-1,-6,-.5),[2,3,1],robe2,{name:'doll_body'}).cube('charm_doll',c(-2.5,-4.6,-.5),[5,1,1],robe2,{name:'doll_arms',rot:[0,0,12]}).cube('charm_doll',c(-1,-8,-.4),[1,2,1],leather,{name:'doll_leg'}).cube('charm_doll',c(.2,-7.6,-.4),[1,2,1],leather,{name:'doll_leg',rot:[0,0,14]}).cube('charm_doll',c(-.5,-2,-1.7),[1,1,1],iron,{name:'pin'});
c=charm('charm_horn','head',[-9.4,35,-3],6,[2,0,-4]);
m.cube('charm_horn',c(-1,-2,-1),[2,2,2],bone,{name:'knuckle'}).cube('charm_horn',c(-.5,-5,-.5),[1,3,1],bone,{name:'fang',rot:[0,0,8]});
c=charm('charm_phial','torso',[-5.4,24.4,5],6,[27,0,0]);
m.cube('charm_phial',c(-1,-4,-1),[2,4,2],glass,{name:'phial'}).cube('charm_phial',c(-.5,0,-.5),[1,1,1],leather,{name:'cork'});
for(const b of m.bones)if(/^(neck|look|head|veil|hood|charm_horn|charm_doll)/.test(b.name)){b.pivot[2]-=2;for(const c of b.cubes){c.from=[c.from[0],c.from[1],c.from[2]-2];c.pivot=[c.pivot[0],c.pivot[1],c.pivot[2]-2]}}
m.pack();
// ---- animation
const CH=['charm_bones','charm_bottle','charm_doll','charm_horn','charm_phial'],SK=['skirt_front','skirt_back','skirt_left','skirt_right'];
const swayLoop=(len,amp)=>Object.fromEntries(CH.map((n,i)=>[n,{r:wave(len,(a,c)=>{const p=i*1.7,s=a*Math.cos(p)+c*Math.sin(p);return[s*amp,0,(c*Math.cos(p)-a*Math.sin(p))*amp*.7]})}]));
// charms swing after a jolt at time t
const jolt=(t,len,amp)=>Object.fromEntries(CH.map((n,i)=>{const s=i%2?1:-1,rest=len-t;return[n,R([[0,0,0,0],[t*.6,-amp*.3,0,s*amp*.2],[t,amp,0,s*amp*.5],[t+rest*.3,-amp*.7,0,-s*amp*.3],[t+rest*.55,amp*.4,0,s*amp*.15],[t+rest*.8,-amp*.15,0,0],[len,0,0,0]])]}));
// skirts flare outwards by a degrees
const flare=ks=>({skirt_front:R(ks.map(([t,a])=>[t,a,0,0])),skirt_back:R(ks.map(([t,a])=>[t,-a,0,0])),skirt_left:R(ks.map(([t,a])=>[t,0,0,a])),skirt_right:R(ks.map(([t,a])=>[t,0,0,-a]))});
m.anims={
 idle:{length:3,loop:'loop',keys:{torso:{r:wave(3,a=>[a*2,0,0])},body:{p:wave(3,a=>[0,a*.3,0])},head:{r:wave(3,(a,c)=>[-a*2,c*4,a*2])},hood_tip2:{r:wave(3,(a,c)=>[c*3,0,a*3])},hood_tip3:{r:wave(3,(a,c)=>[a*4,0,c*5])},veil:{r:wave(3,a=>[a*4-4,0,0])},
  arm_left:{r:wave(3,(a,c)=>[c*4,0,a*2])},forearm_left:{r:wave(1.5,a=>[a*3,0,0]).concat(wave(1.5,a=>[a*3,0,0]).slice(1).map(([t,v])=>[t+1.5,v]))},lantern:{r:wave(3,(a,c)=>[a*5,0,c*9])},...swayLoop(3,7)}},
 walk:{length:1,loop:'loop',keys:{leg_left:{r:wave(1,a=>[a*30,0,0]),p:wave(1,(a,c)=>[0,Math.max(0,c)*1.5,0])},leg_right:{r:wave(1,a=>[-a*30,0,0]),p:wave(1,(a,c)=>[0,Math.max(0,-c)*1.5,0])},
  body:{r:wave(1,a=>[0,a*4,a*4]),p:wave(1,(a,c)=>[0,Math.abs(c)*.8-.4,0])},torso:{r:wave(1,(a,c)=>[-4+Math.abs(a)*4,-a*5,-a*2])},head:{r:wave(1,(a,c)=>[-Math.abs(a)*4,a*3,a*4])},
  skirt_front:{r:wave(1,a=>[Math.abs(a)*12,0,a*4])},skirt_back:{r:wave(1,a=>[-Math.abs(a)*7,0,a*5])},skirt_left:{r:wave(1,a=>[a*8,0,Math.max(0,a)*5])},skirt_right:{r:wave(1,a=>[-a*8,0,Math.min(0,a)*5])},
  arm_left:{r:wave(1,a=>[-a*22,0,0])},arm_right:{r:wave(1,a=>[a*9,0,0])},staff:{r:wave(1,a=>[-a*9,0,0])},lantern:{r:wave(1,(a,c)=>[c*16,0,a*14])},hood_tip2:{r:wave(1,(a,c)=>[c*6,0,a*6])},veil:{r:wave(1,(a,c)=>[-Math.abs(a)*14,0,0])},...swayLoop(1,18)}},
 hurt:{length:.4,loop:'once',keys:{body:P([[0,0,0,0],[.1,0,-.8,1.8],[.4,0,0,0]]),torso:R([[0,0,0,0],[.1,17,8,7],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,13,-18,-10],[.4,0,0,0]]),arm_left:R([[0,0,0,0],[.1,-20,0,26],[.4,0,0,0]]),lantern:R([[0,0,0,0],[.1,28,0,-18],[.25,-16,0,8],[.4,0,0,0]]),veil:R([[0,0,0,0],[.1,-24,0,0],[.4,0,0,0]]),...jolt(.1,.4,24)}},
 death:{length:1,loop:'hold',keys:{body:P([[0,0,0,0],[.2,0,1,1],[.45,0,-4,0],[.7,0,-8.6,-1],[.82,0,-8,-1],[1,0,-8.8,-1]]),torso:R([[0,0,0,0],[.2,18,0,0],[.45,-10,0,6],[.7,-48,0,9],[.82,-44,0,9],[1,-52,0,10]]),
  head:R([[0,0,0,0],[.2,22,0,0],[.45,10,0,-8],[.7,14,10,-18],[1,20,14,-24]]),veil:R([[0,0,0,0],[.2,-20,0,0],[.7,70,0,0],[1,66,0,0]]),
  hood_tip:R([[0,0,0,0],[.2,-16,0,0],[.7,20,0,6],[1,16,0,8]]),...flare([[0,0],[.2,0],[.45,22],[.7,66],[.82,62],[1,70]]),
  leg_left:R([[0,0,0,0],[.45,0,0,0],[.7,-70,0,20],[1,-78,0,24]]),leg_right:R([[0,0,0,0],[.45,0,0,0],[.7,-66,0,-20],[1,-76,0,-24]]),
  arm_right:R([[0,0,0,0],[.2,30,0,-10],[.45,20,0,-30],[.7,82,0,-42],[1,92,0,-46]]),forearm_right:R([[0,0,0,0],[.7,-22,0,0],[1,-26,0,0]]),staff:R([[0,0,0,0],[.2,0,0,-6],[.45,-14,0,24],[.7,-78,0,66],[.82,-82,0,62],[1,-86,0,68]]),lantern:R([[0,0,0,0],[.45,10,0,-20],[.7,30,0,-60],[1,20,0,-52]]),
  arm_left:R([[0,0,0,0],[.2,-30,0,30],[.45,20,0,30],[.7,128,0,40],[1,138,0,46]]),forearm_left:R([[0,0,0,0],[.7,-6,0,0],[1,-10,0,0]]),
  ...Object.fromEntries(CH.map((n,i)=>[n,R([[0,0,0,0],[.2,-24,0,i%2?14:-14],[.45,20,0,0],[.7,50,0,(i%2?1:-1)*24],[1,56,0,(i%2?1:-1)*30]])]))}},
 // left hand digs into the robes, draws the vial, cocks back and throws
 potion_bolt:{length:1.45,loop:'once',keys:{body:P([[0,0,0,0],[.25,0,-1.2,0],[.62,0,.2,1.5],[.8,0,-1.5,-2],[.95,0,-1.5,-2],[1.45,0,0,0]]),
  torso:R([[0,0,0,0],[.25,-10,-22,0],[.4,-10,-24,0],[.62,20,34,6],[.72,16,26,4],[.8,-16,-24,-4],[.95,-20,-20,-3],[1.45,0,0,0]]),
  head:R([[0,0,0,0],[.25,-12,14,10],[.4,-12,16,10],[.62,-8,-22,0],[.8,14,14,0],[1.45,0,0,0]]),
  arm_left:R([[0,0,0,0],[.25,22,0,-42],[.4,24,0,-44],[.62,-112,0,44],[.72,-150,0,36],[.8,100,0,-4],[.95,62,0,-8],[1.45,0,0,0]]),
  forearm_left:R([[0,0,0,0],[.25,72,0,0],[.4,76,0,0],[.62,24,0,0],[.72,42,0,0],[.8,-20,0,0],[.95,-10,0,0],[1.45,0,0,0]]),
  vial:{p:[[0,[0,0,0]],[.4,[0,0,0]],[.55,[0,-3.4,-1]],[.79,[0,-3.4,-1]],[.8,[0,-5,-1]],[.86,[0,-15,-2]],[.9,[0,0,0]],[1.45,[0,0,0]]],s:[[0,1],[.4,1],[.55,2],[.62,2.2],[.8,2.2],[.86,1.4],[.9,1]]},
  arm_right:R([[0,0,0,0],[.62,-14,0,-10],[.8,14,0,-6],[1.45,0,0,0]]),lantern:R([[0,0,0,0],[.25,10,0,14],[.62,-16,0,-16],[.8,30,0,12],[1.05,-18,0,-8],[1.25,8,0,4],[1.45,0,0,0]]),
  veil:R([[0,0,0,0],[.62,6,0,0],[.8,-26,0,0],[1.45,0,0,0]]),...jolt(.8,1.45,30)}},
 // staff raised, turned in wide circles, then slammed down
 triple_hex:{length:2.8,loop:'once',keys:{
  body:P([[0,0,0,0],[.4,0,1,.5],[1.6,0,1.4,.5],[1.85,0,2.4,1],[2,0,-3,-1],[2.3,0,-3,-1],[2.8,0,0,0]]),
  torso:R([[0,0,0,0],[.4,18,0,0],...shake(.55,1.65,9,k=>[18+Math.sin(k*12.57)*5,Math.sin(k*12.57)*12,Math.cos(k*12.57)*8-8*(1-k)]),[1.85,32,0,0],[2,-26,0,0],[2.3,-22,0,0],[2.8,0,0,0]]),
  head:R([[0,0,0,0],[.4,10,0,0],...shake(.55,1.65,9,k=>[10,Math.sin(k*12.57)*-10,Math.sin(k*12.57)*12]),[1.85,18,0,0],[2,-6,0,0],[2.3,-8,0,0],[2.8,0,0,0]]),
  arm_right:R([[0,0,0,0],[.4,76,0,-30],...shake(.55,1.65,9,k=>[84+Math.cos(k*12.57)*16,0,-30+Math.sin(k*12.57)*22]),[1.85,120,0,-16],[2,6,0,-10],[2.3,8,0,-10],[2.8,0,0,0]]),
  forearm_right:R([[0,0,0,0],[.4,12,0,0],[1.85,22,0,0],[2,4,0,0],[2.3,4,0,0],[2.8,0,0,0]]),
  staff:R([[0,0,0,0],[.4,-84,0,0],...shake(.55,1.65,9,k=>[-88+Math.cos(k*12.57)*32,0,Math.sin(k*12.57)*42]),[1.85,-116,0,0],[2,10,0,0],[2.3,8,0,0],[2.8,0,0,0]]),
  lantern:R([[0,0,0,0],[.4,56,0,0],...shake(.55,1.65,9,k=>[56+Math.cos(k*12.57+2.2)*40,0,Math.sin(k*12.57+2.2)*50]),[1.85,80,0,0],[2,-34,0,0],[2.2,22,0,0],[2.45,-12,0,0],[2.8,0,0,0]]),
  arm_left:R([[0,0,0,0],[.4,20,0,56],[1.6,26,0,66],[1.85,40,0,80],[2,-24,0,40],[2.3,-20,0,36],[2.8,0,0,0]]),forearm_left:R([[0,0,0,0],[.4,40,0,0],[1.85,56,0,0],[2,0,0,0],[2.8,0,0,0]]),
  ...flare([[0,0],[.4,8],[1.0,16],[1.85,10],[2,30],[2.3,12],[2.8,0]]),veil:R([[0,0,0,0],[.6,-22,0,6],[1.1,-28,0,-6],[1.6,-22,0,6],[2,10,0,0],[2.2,-18,0,0],[2.8,0,0,0]]),
  hood_tip2:R([[0,0,0,0],[.6,0,0,18],[1.1,0,0,-18],[1.6,0,0,18],[2,26,0,0],[2.3,-8,0,0],[2.8,0,0,0]]),
  ...Object.fromEntries(CH.map((n,i)=>[n,R([[0,0,0,0],...shake(.4,1.7,9,(k,s)=>[Math.sin(k*12.57+i)*30,0,Math.cos(k*12.57+i)*30]),[2,44,0,(i%2?1:-1)*24],[2.25,-26,0,0],[2.5,14,0,0],[2.8,0,0,0]])]))}},
 // folds into its skirts and rises again
 smoke_step:{length:1.3,loop:'once',keys:{body:P([[0,0,0,0],[.22,0,2,0],[.5,0,-9,0],[.66,0,-9,0],[.95,0,.8,0],[1.3,0,0,0]]),
  torso:R([[0,0,0,0],[.22,20,0,0],[.5,-44,28,0],[.66,-44,32,0],[.95,8,0,0],[1.3,0,0,0]]),head:R([[0,0,0,0],[.22,8,0,0],[.5,6,-20,0],[.66,4,-20,0],[.95,8,0,0],[1.3,0,0,0]]),
  ...flare([[0,0],[.22,-7],[.5,66],[.66,66],[.95,12],[1.3,0]]),leg_left:R([[0,0,0,0],[.22,0,0,0],[.5,-76,0,14],[.66,-76,0,14],[.95,0,0,0]]),leg_right:R([[0,0,0,0],[.22,0,0,0],[.5,-76,0,-14],[.66,-76,0,-14],[.95,0,0,0]]),
  arm_left:R([[0,0,0,0],[.22,-20,0,50],[.5,46,0,-56],[.66,46,0,-56],[.95,0,0,24],[1.3,0,0,0]]),forearm_left:R([[0,0,0,0],[.5,80,0,0],[.66,80,0,0],[.95,0,0,0]]),
  arm_right:R([[0,0,0,0],[.22,30,0,-20],[.5,44,0,26],[.66,44,0,26],[.95,12,0,-10],[1.3,0,0,0]]),forearm_right:R([[0,0,0,0],[.5,34,0,0],[.66,34,0,0],[.95,0,0,0]]),staff:R([[0,0,0,0],[.5,-70,0,-24],[.66,-70,0,-24],[.95,0,0,0]]),
  lantern:R([[0,0,0,0],[.22,-20,0,0],[.5,46,0,10],[.66,10,0,-10],[.95,-14,0,4],[1.3,0,0,0]]),veil:R([[0,0,0,0],[.22,8,0,0],[.5,-40,0,0],[.66,-10,0,0],[1.3,0,0,0]]),hood_tip:R([[0,0,0,0],[.22,-12,0,0],[.5,30,0,0],[.66,20,0,0],[.95,-10,0,0],[1.3,0,0,0]]),...jolt(.5,1.3,40)}},
 // the lantern is drawn back over her shoulder, then thrust out ahead and held there, shaking
 lantern_ray:{length:6.2,loop:'once',keys:{
  body:P([[0,0,0,0],[.5,0,1,.8],[1.2,0,1.2,1.6],[1.5,0,-1.2,-1.5],[5.5,0,-1.2,-1.5],[6.2,0,0,0]]),
  torso:R([[0,0,0,0],[.5,20,-10,0],[1.2,28,-24,0],[1.35,30,-26,0],[1.5,-10,14,0],...shake(1.62,5.4,39,(k,s)=>[-8+s*1.2,14+s*.8,0]),[5.5,-8,14,0],[6.2,0,0,0]]),
  head:R([[0,0,0,0],[.5,6,6,0],[1.2,-8,22,8],[1.5,14,-12,0],...shake(1.62,5.4,39,(k,s)=>[14+s*2,-12,s*2]),[5.5,14,-12,0],[6.2,0,0,0]]),
  arm_right:R([[0,0,0,0],[.5,70,0,-26],[1.2,96,0,-34],[1.5,40,0,8],...shake(1.62,5.4,39,(k,s)=>[40+s*1.5,0,8]),[5.5,40,0,8],[6.2,0,0,0]]),
  forearm_right:R([[0,0,0,0],[.5,30,0,0],[1.2,54,0,0],[1.5,-8,0,0],[5.5,-8,0,0],[6.2,0,0,0]]),
  staff:R([[0,0,0,0],[.5,-50,60,0],[1.2,-72,96,0],[1.5,-24,-36,-90],[5.5,-24,-36,-90],[6.2,0,0,0]]),
  lantern:R([[0,0,0,0],[.5,30,0,0],[1.2,70,0,0],[1.5,-24,0,0],[1.75,14,0,0],...shake(1.9,5.4,36,(k,s)=>[s*5,0,s*7]),[5.5,0,0,0],[5.8,16,0,0],[6.2,0,0,0]]),
  arm_left:R([[0,0,0,0],[.5,30,0,40],[1.2,60,0,56],[1.5,-30,0,44],[5.5,-34,0,48],[6.2,0,0,0]]),forearm_left:R([[0,0,0,0],[.5,36,0,0],[1.2,50,0,0],[1.5,10,0,0],[5.5,10,0,0],[6.2,0,0,0]]),
  ...flare([[0,0],[1.2,6],[1.5,20],[1.9,10],[5.5,10],[6.2,0]]),
  veil:R([[0,0,0,0],[1.2,6,0,0],[1.5,-30,0,0],...shake(1.62,5.4,39,(k,s)=>[-22+s*8,0,s*4]),[5.5,-20,0,0],[6.2,0,0,0]]),
  hood_tip2:R([[0,0,0,0],[1.2,-18,0,0],[1.5,30,0,0],[2,16,0,4],[5.5,20,0,-4],[6.2,0,0,0]]),...jolt(1.5,6.2,28)}},
 // curls around her own arms, then flings them wide and the crows go up
 crow_swarm:{length:1.8,loop:'once',keys:{
  body:P([[0,0,0,0],[.35,0,-2.6,0],[.85,0,-3,0],[1,0,1.6,1],[1.3,0,1,1],[1.8,0,0,0]]),
  torso:R([[0,0,0,0],[.35,-24,0,0],...shake(.45,.85,7,(k,s)=>[-28-k*4,s*5,s*2]),[1,34,0,0],[1.3,28,0,0],[1.8,0,0,0]]),
  head:R([[0,0,0,0],[.35,-14,0,0],[.85,-20,0,10],[1,30,0,0],[1.3,24,0,-6],[1.8,0,0,0]]),
  arm_left:R([[0,0,0,0],[.35,40,0,-46],[.85,48,0,-54],[1,-34,0,100],[1.3,-32,0,92],[1.8,0,0,0]]),forearm_left:R([[0,0,0,0],[.35,70,0,0],[.85,82,0,0],[1,-12,0,0],[1.3,-6,0,0],[1.8,0,0,0]]),
  arm_right:R([[0,0,0,0],[.35,10,0,30],[.85,14,0,36],[1,10,0,-72],[1.3,8,0,-66],[1.8,0,0,0]]),forearm_right:R([[0,0,0,0],[.85,24,0,0],[1,-14,0,0],[1.8,0,0,0]]),
  staff:R([[0,0,0,0],[.35,6,0,0],[.85,8,0,0],[1,0,120,30],[1.3,0,110,28],[1.8,0,0,0]]),
  lantern:R([[0,0,0,0],[.35,-12,0,8],[.85,-6,0,-8],[1,50,0,30],[1.25,-20,0,-16],[1.5,8,0,6],[1.8,0,0,0]]),
  leg_left:R([[0,0,0,0],[.35,0,0,4],[1.8,0,0,0]]),
  ...flare([[0,0],[.35,-6],[.85,-8],[1,40],[1.3,20],[1.8,0]]),
  veil:R([[0,0,0,0],[.85,10,0,0],[1,-44,0,0],[1.2,-12,0,0],[1.45,-22,0,0],[1.8,0,0,0]]),hood_tip:R([[0,0,0,0],[.85,14,0,0],[1,-30,0,0],[1.3,8,0,0],[1.8,0,0,0]]),...jolt(1,1.8,42)}},
 // the weak state: she clutches herself round the dead lantern and scurries, bent nearly double
 reckoning:{length:1.2,loop:'loop',keys:{
  body:P(wave(1.2,(a,c)=>[0,-2.4+Math.abs(a)*.8,0]).map(([t,v])=>[t,...v])),
  torso:R(wave(1.2,(a,c)=>[-30+c*3,a*9,a*6]).map(([t,v])=>[t,...v])),
  head:R(wave(.6,(a,c)=>[18+c*4,a*16,a*8]).concat(wave(.6,(a,c)=>[18+c*4,a*16,a*8]).slice(1).map(([t,v])=>[t+.6,v])).map(([t,v])=>[t,...v])),
  arm_left:{r:wave(1.2,a=>[52+a*6,0,-50])},forearm_left:{r:wave(1.2,a=>[92+a*8,0,0])},
  arm_right:{r:wave(1.2,a=>[18-a*4,0,34])},forearm_right:{r:wave(1.2,a=>[58+a*5,0,0])},
  staff:{r:wave(1.2,a=>[-34+a*5,0,-22])},lantern:{r:wave(1.2,(a,c)=>[c*20,0,a*24])},
  leg_left:{r:wave(1.2,a=>[a*30,0,0]),p:wave(1.2,(a,c)=>[0,Math.max(0,c)*1.5,0])},leg_right:{r:wave(1.2,a=>[-a*30,0,0]),p:wave(1.2,(a,c)=>[0,Math.max(0,-c)*1.5,0])},
  skirt_front:{r:wave(1.2,a=>[10+Math.abs(a)*8,0,a*6])},skirt_back:{r:wave(1.2,a=>[-8-Math.abs(a)*6,0,a*7])},skirt_left:{r:wave(1.2,a=>[a*9,0,8])},skirt_right:{r:wave(1.2,a=>[-a*9,0,-8])},
  veil:{r:wave(.6,a=>[-20+a*10,0,0]).concat(wave(.6,a=>[-20+a*10,0,0]).slice(1).map(([t,v])=>[t+.6,v]))},hood_tip:{r:wave(1.2,(a,c)=>[12+c*4,0,a*10])},hood_tip2:{r:wave(1.2,(a,c)=>[18+c*6,0,a*16])},...swayLoop(1.2,26)}},
 // stands still, holds the lantern up before her face and coaxes it alight
 relight:{length:1.5,loop:'once',keys:{
  body:P([[0,0,0,0],[.35,0,-1.6,0],[.9,0,-1.6,0],[1.2,0,1.2,.5],[1.5,0,0,0]]),
  torso:R([[0,0,0,0],[.35,-14,0,0],[.9,-16,0,0],[1.2,16,0,0],[1.5,0,0,0]]),
  head:R([[0,0,0,0],[.35,4,-16,6],...shake(.5,1.05,6,(k,s)=>[4,-18+s*2,6+s*2]),[1.2,26,0,0],[1.5,0,0,0]]),
  arm_right:R([[0,0,0,0],[.35,84,0,20],[.9,92,0,20],[1.2,126,0,4],[1.5,0,0,0]]),forearm_right:R([[0,0,0,0],[.35,34,0,0],[.9,30,0,0],[1.2,6,0,0],[1.5,0,0,0]]),
  staff:R([[0,0,0,0],[.35,-70,0,-4],[.9,-76,0,-4],[1.2,-92,0,-8],[1.5,0,0,0]]),
  arm_left:R([[0,0,0,0],[.35,64,0,-34],...shake(.5,1.05,6,(k,s)=>[70+s*9,0,-36]),[1.2,-20,0,60],[1.5,0,0,0]]),forearm_left:R([[0,0,0,0],[.35,62,0,0],...shake(.5,1.05,6,(k,s)=>[58-s*10,0,0]),[1.2,0,0,0],[1.5,0,0,0]]),
  lantern:R([[0,0,0,0],[.35,40,0,10],[.9,8,0,-4],[1.2,44,0,0],[1.35,-18,0,0],[1.5,0,0,0]]),
  veil:R([[0,0,0,0],[.9,6,0,0],[1.2,-34,0,0],[1.5,0,0,0]]),...flare([[0,0],[.9,4],[1.2,30],[1.5,0]]),...jolt(1.2,1.5,24)}},
 // hunches, shudders, then throws her head back and cackles
 enrage:{length:1.8,loop:'once',keys:{
  body:P([[0,0,0,0],[.4,0,-3,0],[.85,0,-3.4,0],[1,0,1.8,1],...shake(1.08,1.45,8,(k,s)=>[0,1.6+s*.7,1]),[1.8,0,0,0]]),
  torso:R([[0,0,0,0],[.4,-26,0,0],...shake(.5,.85,7,(k,s)=>[-30,s*9,s*5]),[1,40,0,0],...shake(1.08,1.45,8,(k,s)=>[34+s*6,s*3,0]),[1.8,0,0,0]]),
  head:R([[0,0,0,0],[.4,-12,0,0],[.85,-18,0,-14],[1,38,0,10],...shake(1.08,1.45,8,(k,s)=>[34+s*9,0,10+s*5]),[1.8,0,0,0]]),
  arm_left:R([[0,0,0,0],[.4,56,0,-30],[.85,64,0,-34],[1,-28,0,118],...shake(1.08,1.45,8,(k,s)=>[-28+s*8,0,114]),[1.8,0,0,0]]),forearm_left:R([[0,0,0,0],[.4,76,0,0],[.85,88,0,0],[1,-6,0,0],[1.45,4,0,0],[1.8,0,0,0]]),
  arm_right:R([[0,0,0,0],[.4,14,0,20],[.85,16,0,24],[1,30,0,-94],[1.45,28,0,-90],[1.8,0,0,0]]),forearm_right:R([[0,0,0,0],[1,-12,0,0],[1.45,-8,0,0],[1.8,0,0,0]]),
  staff:R([[0,0,0,0],[.85,4,0,0],[1,-12,132,0],...shake(1.08,1.45,8,(k,s)=>[-12,132,s*12]),[1.8,0,0,0]]),
  lantern:R([[0,0,0,0],[.85,-10,0,0],[1,70,0,20],[1.2,-30,0,-30],[1.4,30,0,30],[1.6,-10,0,-10],[1.8,0,0,0]]),
  ...flare([[0,0],[.4,-7],[.85,-8],[1,44],[1.2,24],[1.35,34],[1.8,0]]),
  veil:R([[0,0,0,0],[.85,8,0,0],[1,-46,0,0],...shake(1.08,1.45,8,(k,s)=>[-26+s*14,0,s*6]),[1.8,0,0,0]]),hood_tip:R([[0,0,0,0],[.85,16,0,0],[1,-30,0,0],[1.3,-8,0,0],[1.8,0,0,0]]),...jolt(1,1.8,46)}}};
// keep the staff and lantern out of the ground: slide the staff up through the grip where needed
const under=(b,n)=>b==n||(b&&under(m.bones.find(q=>q.name==b).parent,n));
const low=n=>Math.min(...m.quads().filter(q=>under(q.b,n)).flatMap(q=>q.p.map(p=>p[1])));
for(const[k,A]of Object.entries(m.anims)){const N=Math.round(A.length/.05),keys=[];let any=false;
 for(let i=0;i<=N;i++){const t=+(A.length*i/N).toFixed(4);m.pose=m.sample(k,t);const d=Math.max(0,(k=='death'?.1:0)-low('staff')),M=m.matrix(m.bones.find(b=>b.name=='hand_right'));if(d>.05)any=true;keys.push([t,[M[4]*d,M[5]*d,M[6]*d]])}
 if(any)(A.keys.staff||={}).p=keys;m.pose=null;}
for(const[k,ts]of Object.entries({idle:[0],potion_bolt:[.8],triple_hex:[1,2],smoke_step:[.5],death:[1],walk:[.25]}))for(const t of ts){m.pose=m.sample(k,t);
 console.log(k,t,['staff','skirt_front','skirt_back','skirt_left','skirt_right','torso','head','arm_left','leg_left'].map(n=>n+':'+low(n).toFixed(1)).join(' '));m.pose=null}
// where the flame is while the ray burns, in blocks: ahead, up, to her right
for(const t of[1.5,3.5,5.5]){m.pose=m.sample('lantern_ray',t);const p=m.quads().filter(q=>q.b=='lantern').flatMap(q=>q.p),f=m.bones.find(b=>b.name=='lantern').cubes.find(c=>c.name=='flame'),M=m.matrix(m.bones.find(b=>b.name=='lantern')),c=f.from.map((v,i)=>v+f.size[i]/2),w=[0,1,2].map(i=>M[i]*c[0]+M[4+i]*c[1]+M[8+i]*c[2]+M[12+i]),x=[0,1,2].map(i=>M[i*4]*c[0]+M[i*4+1]*c[1]+M[i*4+2]*c[2]+M[i*4+3]);console.log('lantern',t,'cols',w.map(v=>+(v/16).toFixed(2)),'rows',x.map(v=>+(v/16).toFixed(2)));m.pose=null}
const own=n=>Math.min(...m.quads().filter(q=>q.b==n).flatMap(q=>q.p.map(p=>p[1])));for(const t of[.7,1]){m.pose=m.sample('death',t);console.log('death',t,m.bones.map(b=>[b.name,own(b.name)]).filter(a=>a[1]<-.5).map(([n,v])=>n+':'+v.toFixed(1)).join(' '))}
m.pose=m.sample('smoke_step',.5);console.log('smoke',m.bones.map(b=>[b.name,own(b.name)]).filter(a=>a[1]<-.5).map(([n,v])=>n+':'+v.toFixed(1)).join(' '));m.pose=null;
finish(m,{box:[11,36],strikes:{potion_bolt:.8,triple_hex:2,smoke_step:.5,lantern_ray:1.5,crow_swarm:1,relight:1.2,enrage:1},scale:8,cy:22,frameScale:3.5});
