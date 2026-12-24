import{Model,finish,sh,bone,stone,stamp,wave,R,P,Sc,shake}from'./kit.mjs';
const RED=[255,34,26],HOTR=[255,132,104],DRED=[150,10,16];
const cloth=(base,{rag=1,trim}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map((_,i)=>(i%3==1?1.18:i%3==2?.8:1)*(.92+r()*.16)),torn=[...Array(w)].map(()=>rag&&h>4&&r()<.55?1+(r()<.45):0);
 return(x,y)=>{let k=col[x]*(.86+g[y*w+x]*.28),c=base;if(y==0)k*=1.2;if(f=='down')k*=.55;if(trim&&f!='up'&&f!='down'&&(y==h-4||(f=='north'||f=='south')&&w>2&&(x==0||x==w-1))&&g[y*w+x]<.85)c=trim;
  if(f!='up'&&f!='down'&&y>=h-torn[x])k*=.4;return[...sh(c,k),0]}};
const chas=cloth([38,30,36],{trim:[94,78,56]}),alb=cloth([82,76,72]),shade=cloth([22,18,22],{rag:0}),collar=cloth([46,34,40],{rag:0,trim:[104,86,60]});
const skin=stone([118,118,116],[148,146,140],{edge:.8}),sunk=stone([66,64,68],[86,82,84]),iron=stone([50,46,50],[100,72,54],{edge:.7}),ironD=stone([38,36,40],[76,58,48]),leather=stone([56,28,26],[88,48,36]),paper=stone([168,150,118],[196,180,146],{edge:.85});
const G={R:[...HOTR,1],r:[...RED,1],d:[...DRED,.8]};
const S={k:[34,28,32,0],s:[76,72,76,0],h:[96,92,92,0],m:[74,44,48,0],t:[24,16,18,0],...G};
const face=stamp(skin,'north',['.......','hh...hh','sss.sss','skR.Rks','.ss.ss.','h.....h','h.....h','.tmtmt.','..k.k..'],S);
const runes=(rows)=>stamp(stamp(iron,'north',rows,G),'south',rows,G);
const stoleM=(n)=>stamp(cloth([112,88,52]),'north',n?['...','.k.','kkk','.k.','...','k.k','.k.','...','...','.d.','drd','.d.','...','...','...','k.k','.k.']:['...','kkk','..k','.kk','...','.k.','k.k','.k.','...','...','.d.','.r.','ddd','...','...','.k.','kkk'],S);
const page=(a)=>stamp(paper,'north',a?['......','.rr.r.','.r....','...rr.','.rrr..','....r.','.r.rr.','......']:['......','..rr..','.r..r.','.rRRr.','.r..r.','..rr..','...r..','......'],G);
const m=new Model('archsummoner',128,128,58);
m.bone('root',null,[0,0,0]).bone('body','root',[0,19,0]);
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*2;m.bone('leg_'+n,'root',[x,19,0]);
 m.cube('leg_'+n,[x-1,1,-1],[2,18,2],shade,{name:'shin'}).cube('leg_'+n,[x-1.5,0,-4],[3,2,5],leather,{name:'shoe'});}
m.cube('body',[-3.5,17,-2.5],[7,4,5],chas,{name:'hips'}).cube('body',[-3.5,19,-2.5],[7,2,5],leather,{name:'belt',inflate:.35}).cube('body',[-.5,19,-3.6],[2,2,1],iron,{name:'buckle'});
// long ragged vestments
m.bone('skirt_front','body',[0,19,-2.5],[5,0,0]).bone('skirt_back','body',[0,19,2.5],[-9,0,0]).bone('skirt_left','body',[3.5,19,0],[0,0,6]).bone('skirt_right','body',[-3.5,19,0],[0,0,-6]);
m.cube('skirt_front',[-4,2,-3.2],[8,17,1],alb,{name:'alb_front'}).cube('skirt_front',[-4.8,6,-3.6],[3,13,1],chas,{rot:[0,0,-3]}).cube('skirt_front',[1.8,4,-3.8],[3,15,1],chas,{rot:[0,0,3]});
m.cube('skirt_back',[-4.5,1,2.4],[9,18,1],chas,{name:'train'}).cube('skirt_back',[-3,8,3.2],[6,13,1],alb,{rot:[-3,0,4]});
for(const s of[-1,1]){const n=s<0?'right':'left',X=a=>s>0?a:-a-1;m.cube('skirt_'+n,[X(3.2),2+(s<0?2:0),-2.5],[1,17-(s<0?2:0),5],s<0?alb:chas,{name:'side'}).cube('skirt_'+n,[X(3.9),9,-1.5],[1,10,4],s<0?chas:alb,{name:'side_over',rot:[3,0,s*3]});}
// gaunt torso
m.bone('torso','body',[0,20,0]);
m.cube('torso',[-3,20,-2],[6,6,4],shade,{name:'waist'}).cube('torso',[-2.5,21,-2.4],[5,1,1],bone,{name:'waist_rib'}).cube('torso',[-2.5,23,-2.5],[5,1,1],bone,{name:'waist_rib'})
 .cube('torso',[-4.5,25,-2.5],[9,8,5],chas,{name:'chest'}).cube('torso',[-6.5,30,-3],[13,3,6],collar,{name:'mantle'}).cube('torso',[-7.5,32,-2],[3,3,4],ironD,{name:'pauldron',rot:[0,0,16]}).cube('torso',[-8.2,34,-.5],[1,4,1],ironD,{name:'pauldron_spike',rot:[0,0,28]})
 .cube('torso',[-5,32,2],[10,6,1],collar,{name:'collar_back',rot:[-12,0,0]}).cube('torso',[-5.6,32,-1],[1,4,4],collar,{name:'collar_side',rot:[0,0,12]}).cube('torso',[4.6,32,-1],[1,5,4],collar,{name:'collar_side',rot:[0,0,-12]})
 .cube('torso',[-1.5,27,-3.4],[3,3,1],runes(['.d.','drd','.d.']),{name:'clasp',rot:[0,0,45]});
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*3.3;m.bone('stole_'+n,'torso',[x,31,-3.3]);m.cube('stole_'+n,[x-1.5,s<0?8:14,-4.3],[3,s<0?23:17,1],stoleM(s<0),{name:'stole'}).cube('stole_'+n,[x-1,s<0?6:12,-4.2],[1,2,1],stoleM(0),{name:'fringe'});}
// head
m.cube('torso',[-1.5,32,-1.5],[3,3,3],sunk,{name:'neck'});
m.bone('look','torso',[0,34,-.5]).bone('head','look',[0,34,-.5]);
m.cube('head',[-3.5,34,-4],[7,9,7],face,{name:'face'}).cube('head',[-4,40,-4.6],[8,2,2],stone([80,78,82],[104,100,102]),{name:'brow'}).cube('head',[-.5,37,-4.8],[1,3,1],skin,{name:'nose'})
 .cube('head',[-4,37,-4.2],[1,2,3],skin,{name:'cheekbone'}).cube('head',[3,37,-4.2],[1,2,3],skin,{name:'cheekbone'}).cube('head',[-3.5,42,-4],[7,1,7],skin,{name:'scalp',inflate:.15}).cube('head',[-1,42.4,-3.2],[1,1,4],sunk,{name:'scar'});
// broken iron halo behind the head
const C=[0,39,4.6],RAD=9;m.bone('halo','torso',C);
for(let i=0;i<12;i++){if(i==1||i==7)continue;const a=i*30,q=a*Math.PI/180,bent=i==2?1.6:0,r=RAD+bent,x=C[0]+r*Math.cos(q),y=C[1]+r*Math.sin(q);
 m.cube('halo',[x-2.5,y-1,C[2]-.5+(i%2)*.12],[5,2,1],i%2?iron:runes(['.r.r.','r.R.r']),{name:'ring',rot:[0,0,a-90+(bent?22:0)]});}
for(const[a,l,w]of[[0,4,1],[52,3,1],[90,4,2],[128,3,1],[180,5,1],[240,3,1],[300,4,2],[330,2,1]]){const q=a*Math.PI/180,r=RAD+l/2+.5,x=C[0]+r*Math.cos(q),y=C[1]+r*Math.sin(q);
 m.cube('halo',[x-w/2,y-l/2,C[2]-.4],[w,l,1],w>1?runes(['..','r.','.r','r.','..','..']):ironD,{name:'prong',rot:[0,0,a-90]});}
// long arms
for(const s of[-1,1]){const n=s<0?'right':'left',x=s*7;m.bone('arm_'+n,'torso',[s*6,31,0],[0,0,s*6]).cube('arm_'+n,[x-1.5,24,-1.5],[3,8,3],chas,{name:'sleeve'});
 m.bone('forearm_'+n,'arm_'+n,[x,24.5,0],[8,0,0]).cube('forearm_'+n,[x-1.5,17,-1.5],[3,8,3],chas,{name:'forearm',inflate:.1}).cube('forearm_'+n,[x-2,16,-2.5],[4,4,5],collar,{name:'bell'}).cube('forearm_'+n,[x-1.5,11,1],[3,7,1],chas,{name:'sleeve_rag',rot:[-6,0,0]});
 m.bone('hand_'+n,'forearm_'+n,[x,16,0]).cube('hand_'+n,[x-1,13,-1],[2,3,2],skin,{name:'hand'});
 for(const[dz,l]of[[-1,3],[0,4],[1,3]])m.cube('hand_'+n,[x-.5,13-l,dz-.5],[1,l,1],skin,{name:'finger'});
 m.cube('hand_'+n,[x-s*1.6-.5,11.5,-1.5],[1,3,1],skin,{name:'thumb',rot:[0,0,s*-18]});}
// grimoire: built open (pages face -Z) around its spine, closed by the covers' rest rotation
const B=[11,14,-5];m.bone('book','body',B,[0,90,-4]);
for(const s of[1,-1]){const n=s>0?'left':'right',p=[B[0],B[1],B[2]-1];m.bone('cover_'+n,'book',p,[0,s*90,0]);const X=(a,w)=>B[0]+(s>0?a:-a-w);
 m.cube('cover_'+n,[X(0,7),9.5,B[2]],[7,10,1],leather,{name:'cover'}).cube('cover_'+n,[X(0,6),10,B[2]-1],[6,8,1],page(s>0),{name:'pages'})
  .cube('cover_'+n,[X(5.6,2),18,B[2]-.2],[2,2,1],iron,{name:'corner',inflate:.2}).cube('cover_'+n,[X(5.6,2),9,B[2]-.2],[2,2,1],iron,{name:'corner',inflate:.2});}
m.cube('book',[B[0]-2,9.5,B[2]-.95],[4,10,1],ironD,{name:'spine'});
// chain links from the belt to the foot of the book
const ANCHOR=[2.6,19.5,-4.6],N=9,sub=(a,b)=>a.map((v,i)=>v-b[i]);
const chainAt=(end)=>{const d=Math.hypot(...sub(end,ANCHOR)),sag=Math.max(1,(21-d)*.7);const at=f=>ANCHOR.map((v,i)=>v+(end[i]-v)*f-(i==1?4*sag*f*(1-f):0));
 return[...Array(N)].map((_,i)=>{const f=(i+.5)/N,p=at(f),t=sub(at(f+.04),at(f-.04)),l=Math.hypot(...t),[x,y,z]=t.map(v=>v/l);return{p,r:[Math.asin(z)*180/Math.PI,0,Math.atan2(-x,y)*180/Math.PI]}})};
const xf=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]),find=n=>m.bones.find(b=>b.name==n);
const FOOT=[B[0]-2,10,B[2]-.5],rest=chainAt(xf(m.matrix(find('book')),FOOT));
rest.forEach(({p,r},i)=>{m.bone('chain_'+i,'body',p,r).cube('chain_'+i,[p[0]-(i%2?.5:1),p[1]-1,p[2]-(i%2?1:.5)],i%2?[1,2,2]:[2,2,1],iron,{name:'link',inflate:-.15})});
m.pack();
// ---- animation
const SK=['skirt_front','skirt_back','skirt_left','skirt_right'];
const flare=ks=>({skirt_front:R(ks.map(([t,a])=>[t,a,0,0])),skirt_back:R(ks.map(([t,a])=>[t,-a,0,0])),skirt_left:R(ks.map(([t,a])=>[t,0,0,a])),skirt_right:R(ks.map(([t,a])=>[t,0,0,-a]))});
const both=ks=>({arm_left:R(ks.map(([t,x,y,z])=>[t,x,y,z])),arm_right:R(ks.map(([t,x,y,z])=>[t,x,-y,-z]))});
const fore=ks=>({forearm_left:R(ks.map(([t,x])=>[t,x,0,0])),forearm_right:R(ks.map(([t,x])=>[t,x,0,0]))});
// book floating open: [time, amount open 0..1, spine position, tilt]
const OPEN=[0,24,-11];
const book=ks=>({book:{p:ks.map(([t,o,at])=>[t,at?sub(at,B):[0,0,0]]),r:ks.map(([t,o,at,tilt=0])=>[t,[tilt,-90*Math.min(1,o*1.5),at?4*o:0]])},cover_left:R(ks.map(([t,o])=>[t,0,-78*o,0])),cover_right:R(ks.map(([t,o])=>[t,0,78*o,0]))});
const spin=(len,turns,n=8)=>[...Array(n+1)].map((_,i)=>[+(len*i/n).toFixed(4),[0,0,360*turns*i/n]]);
m.anims={
 idle:{length:4,loop:'loop',keys:{halo:{r:spin(4,1),p:wave(4,a=>[0,a*.6,0])},torso:{r:wave(4,a=>[a*1.5,0,0])},head:{r:wave(4,(a,c)=>[-a*2,0,c*3])},stole_left:{r:wave(4,a=>[a*3+3,0,0])},stole_right:{r:wave(4,(a,c)=>[c*2+3,0,0])},
  ...both([[0,0,0,0],[2,4,0,4],[4,0,0,0]]),forearm_left:{r:wave(4,a=>[a*3,0,0])},forearm_right:{r:wave(4,(a,c)=>[c*3-3,0,0])},skirt_back:{r:wave(4,a=>[a*2,0,0])},book:{r:wave(4,a=>[a*3,0,0])}}},
 walk:{length:1,loop:'loop',keys:{leg_left:{r:wave(1,a=>[a*19,0,0]),p:wave(1,(a,c)=>[0,Math.max(0,c)*1.2,0])},leg_right:{r:wave(1,a=>[-a*19,0,0]),p:wave(1,(a,c)=>[0,Math.max(0,-c)*1.2,0])},
  body:{p:wave(1,(a,c)=>[0,Math.abs(c)*.9-.45,0]),r:wave(1,a=>[0,a*4,a*2])},torso:{r:wave(1,(a,c)=>[-4,-a*5,-a])},head:{r:wave(1,a=>[3,a*2,0])},halo:{r:wave(1,(a,c)=>[0,0,a*8]),p:wave(1,(a,c)=>[0,-Math.abs(c)*.8,0])},
  ...flare([[0,3],[.25,12],[.5,3],[.75,12],[1,3]]),stole_left:{r:wave(1,a=>[10+Math.abs(a)*8,0,a*4])},stole_right:{r:wave(1,(a,c)=>[10+Math.abs(c)*8,0,a*4])},
  arm_left:{r:wave(1,a=>[-a*14,0,0])},arm_right:{r:wave(1,a=>[a*14,0,0])},book:{r:wave(1,(a,c)=>[c*12,0,-Math.abs(a)*8])}}},
 hurt:{length:.4,loop:'once',keys:{body:P([[0,0,0,0],[.1,0,-.6,1.5],[.4,0,0,0]]),torso:R([[0,0,0,0],[.1,12,10,5],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,14,-18,-12],[.4,0,0,0]]),halo:R([[0,0,0,0],[.1,14,0,-24],[.25,-6,0,10],[.4,0,0,0]]),
  ...both([[0,0,0,0],[.1,-14,0,22],[.4,0,0,0]]),stole_left:R([[0,0,0,0],[.1,22,0,0],[.4,0,0,0]]),stole_right:R([[0,0,0,0],[.1,16,0,0],[.4,0,0,0]]),book:R([[0,0,0,0],[.1,-26,0,-14],[.25,12,0,6],[.4,0,0,0]])}},
 death:{length:1,loop:'hold',keys:{body:P([[0,0,0,0],[.2,0,1,0],[.45,0,-7,0],[.7,0,-15.5,0],[.82,0,-14.6,0],[1,0,-15.5,0]]),torso:R([[0,0,0,0],[.2,16,0,0],[.45,-8,0,6],[.7,-70,0,10],[.82,-66,0,10],[1,-80,0,12]]),
  head:R([[0,0,0,0],[.2,26,0,0],[.45,-14,0,-8],[.7,4,14,-20],[1,8,22,-24]]),halo:{r:[[0,[0,0,0]],[.2,[0,0,8]],[.45,[28,0,-20]],[.7,[130,0,-50]],[.85,[158,0,-60]],[1,[170,0,-64]]],p:[[0,[0,0,0]],[.2,[0,3,0]],[.45,[0,2,2]],[.7,[-6,-6,6]],[1,[-8,-10,8]]]},
  ...flare([[0,0],[.2,-3],[.45,40],[.7,74],[.82,70],[1,78]]),leg_left:{r:[[0,[0,0,0]],[.2,[0,0,0]],[.45,[40,0,8]],[.7,[86,0,20]],[1,[88,0,22]]],p:[[0,[0,0,0]],[.2,[0,0,0]],[.45,[0,-4,0]],[.7,[0,-17,0]],[1,[0,-17.5,0]]]},leg_right:{r:[[0,[0,0,0]],[.2,[0,0,0]],[.45,[40,0,-8]],[.7,[86,0,-20]],[1,[88,0,-22]]],p:[[0,[0,0,0]],[.2,[0,0,0]],[.45,[0,-4,0]],[.7,[0,-17,0]],[1,[0,-17.5,0]]]},
  ...both([[0,0,0,0],[.2,-20,0,34],[.45,30,0,36],[.7,158,0,40],[1,172,0,52]]),...fore([[0,0],[.45,20],[.7,-6],[1,-8]]),stole_left:R([[0,0,0,0],[.45,4,0,6],[.7,-8,0,10],[1,-10,0,12]]),stole_right:R([[0,0,0,0],[.45,-6,0,-10],[.7,-18,0,-14],[1,-13,0,-16]]),
  ...book([[0,0],[.2,.1,[8,17,2]],[.45,.5,[11,13,-3],20],[.7,1,[12,2,-6],80],[.82,1,[12,3,-6],76],[1,1,[12,2,-6],88]])}},
 // raises the right hand, then brings it down to point ahead
 fang_line:{length:1.7,loop:'once',keys:{body:P([[0,0,0,0],[.6,0,.8,1],[.85,0,1,1.4],[1,0,-2,-2],[1.25,0,-2,-2],[1.7,0,0,0]]),torso:R([[0,0,0,0],[.3,6,-14,0],[.6,12,-22,0],[.85,14,-24,0],[1,-18,12,0],[1.25,-16,10,0],[1.7,0,0,0]]),
  head:R([[0,0,0,0],[.6,4,18,0],[.85,6,20,0],[1,6,-10,0],[1.25,4,-8,0],[1.7,0,0,0]]),
  arm_right:R([[0,0,0,0],[.3,110,0,-14],[.6,170,0,-12],[.85,184,0,-10],[.92,150,0,-4],[1,100,-6,8],[1.25,96,-6,8],[1.7,0,0,0]]),forearm_right:R([[0,0,0,0],[.6,20,0,0],[.85,34,0,0],[1,-10,0,0],[1.25,-8,0,0],[1.7,0,0,0]]),
  hand_right:R([[0,0,0,0],[.85,-20,0,0],[1,4,0,0],[1.7,0,0,0]]),arm_left:R([[0,0,0,0],[.6,-16,0,16],[1,-34,0,20],[1.25,-32,0,18],[1.7,0,0,0]]),
  halo:{r:[[0,[0,0,0]],[.6,[0,0,-30]],[.85,[0,0,-45]],[1,[0,0,90]],[1.25,[0,0,110]],[1.7,[0,0,0]]]},
  stole_left:R([[0,0,0,0],[.85,-4,0,0],[1,26,0,0],[1.3,10,0,0],[1.7,0,0,0]]),stole_right:R([[0,0,0,0],[.85,-4,0,0],[1,22,0,0],[1.3,8,0,0],[1.7,0,0,0]]),...flare([[0,0],[.85,0],[1.05,10],[1.7,0]]),
  leg_left:R([[0,0,0,0],[.85,0,0,0],[1,14,0,0],[1.25,14,0,0],[1.7,0,0,0]]),book:R([[0,0,0,0],[.6,-8,0,0],[1,24,0,0],[1.3,-10,0,0],[1.7,0,0,0]])}},
 // the book rises and opens, he lifts off the ground with arms spread, then throws them up
 dark_congregation:{length:3.4,loop:'once',keys:{root:P([[0,0,0,0],[.4,0,-.4,0],[1,0,2.5,0],[1.8,0,4.5,0],[2.3,0,5,0],[2.5,0,7,0],[2.8,0,6.4,0],[3.4,0,0,0]]),
  torso:R([[0,0,0,0],[.4,-12,0,0],[1,0,0,0],...shake(1.2,2.2,9,(k,s)=>[4+k*4,0,s*k*2.5]),[2.35,-10,0,0],[2.5,16,0,0],[2.8,12,0,0],[3.4,0,0,0]]),
  head:R([[0,0,0,0],[.4,-20,0,0],[1,-8,0,0],[2.2,6,0,0],[2.35,-12,0,0],[2.5,24,0,0],[2.8,20,0,0],[3.4,0,0,0]]),
  ...both([[0,0,0,0],[.4,30,0,-6],[1,12,0,50],[1.6,14,0,74],[2.2,18,0,92],[2.35,20,0,66],[2.5,8,0,158],[2.8,8,0,150],[3.4,0,0,0]]),...fore([[0,0],[.4,60],[1,24],[2.2,30],[2.35,56],[2.5,4],[2.8,8],[3.4,0]]),
  halo:{r:[[0,[0,0,0]],[.5,[0,0,30]],[1,[0,0,120]],[1.5,[0,0,300]],[2,[0,0,600]],[2.5,[0,0,1020]],[2.8,[0,0,1070]],[3.399,[0,0,1080]],[3.4,[0,0,0]]],p:[[0,[0,0,0]],[1,[0,1,0]],[2.2,[0,2,0]],[2.5,[0,4,0]],[2.8,[0,3,0]],[3.4,[0,0,0]]],s:[[0,1],[1,1.05],[2.2,1.15],[2.35,1.05],[2.5,1.35],[2.8,1.25],[3.4,1]]},
  ...book([[0,0],[.3,0,[9,17,0]],[.7,.3,[6,23,-10]],[1.1,1,OPEN,14],[1.7,1,[0,25,-11],18],[2.2,1,[0,24,-11],20],[2.35,1,[0,22,-11],10],[2.5,1,[0,28,-12],30],[2.8,1,[0,27,-12],26],[3.1,.3,[7,20,-7],6],[3.4,0]]),
  ...flare([[0,0],[1,8],[1.6,13],[2,9],[2.35,6],[2.5,26],[2.8,16],[3.4,0]]),stole_left:R([[0,0,0,0],[1,2,0,8],[1.6,4,0,4],[2.2,2,0,11],[2.5,-6,0,20],[2.8,-2,0,8],[3.4,0,0,0]]),stole_right:R([[0,0,0,0],[1,3,0,-5],[1.6,2,0,-10],[2.2,4,0,-6],[2.5,-6,0,-20],[2.8,-2,0,-8],[3.4,0,0,0]]),
  leg_left:R([[0,0,0,0],[1,-10,0,3],[2.2,-14,0,4],[2.5,-20,0,5],[3.4,0,0,0]]),leg_right:R([[0,0,0,0],[1,-4,0,-3],[2.2,-8,0,-4],[2.5,-12,0,-5],[3.4,0,0,0]])}},
 // the halo drops to the waist, spins, and bursts outward
 iron_halo:{length:1.8,loop:'once',keys:{halo:{r:[[0,[0,0,0]],[.25,[40,0,0]],[.45,[90,0,0]],[.65,[90,140,0]],[.8,[90,330,0]],[1,[90,660,0]],[1.2,[90,760,0]],[1.45,[60,720,0]],[1.799,[0,720,0]],[1.8,[0,0,0]]],
   p:[[0,[0,0,0]],[.25,[0,6,-4]],[.45,[0,-15,-4.6]],[.8,[0,-17,-4.6]],[1.2,[0,-17,-4.6]],[1.45,[0,-6,-2]],[1.8,[0,0,0]]],s:[[0,1],[.45,1.15],[.8,.9],[.88,1.1],[1,2.8],[1.2,2.8],[1.45,1.6],[1.8,1]]},
  body:P([[0,0,0,0],[.45,0,-.5,0],[.8,0,-1.5,0],[1,0,1,0],[1.25,0,.6,0],[1.8,0,0,0]]),torso:R([[0,0,0,0],[.25,10,0,0],[.45,-6,0,0],[.8,-18,0,0],[1,14,0,0],[1.25,11,0,0],[1.8,0,0,0]]),head:R([[0,0,0,0],[.45,-14,0,0],[.8,-22,0,0],[1,16,0,0],[1.25,14,0,0],[1.8,0,0,0]]),
  ...both([[0,0,0,0],[.25,150,0,20],[.45,70,0,46],[.8,62,0,-30],[1,14,0,104],[1.25,14,0,96],[1.8,0,0,0]]),...fore([[0,0],[.45,10],[.8,96],[1,0],[1.25,4],[1.8,0]]),
  ...flare([[0,0],[.45,4],[.8,-2],[1,30],[1.25,20],[1.8,0]]),stole_left:R([[0,0,0,0],[.8,-6,0,0],[1,36,0,8],[1.3,14,0,0],[1.8,0,0,0]]),stole_right:R([[0,0,0,0],[.8,-6,0,0],[1,32,0,-8],[1.3,12,0,0],[1.8,0,0,0]]),book:R([[0,0,0,0],[.8,6,0,0],[1,-12,0,-34],[1.25,0,0,-24],[1.5,0,0,8],[1.8,0,0,0]])}},
 // reads from the floating book while blood pours out of its pages
 crimson_verdict:{length:6.3,loop:'once',keys:{body:P([[0,0,0,0],[.5,0,.5,0],[1.3,0,1.2,.8],[1.5,0,.4,2],[1.75,0,.6,1.2],[5.5,0,.6,1.2],[6.3,0,0,0]]),
  torso:R([[0,0,0,0],[.5,8,0,0],[1.3,14,0,0],[1.5,-6,0,0],[1.6,10,0,0],...shake(1.8,5.3,30,(k,s)=>[5+s*1.5,0,s*1.5]),[5.5,5,0,0],[5.8,-10,0,0],[6.3,0,0,0]]),
  head:R([[0,0,0,0],[.5,-24,0,0],[1.3,-28,0,0],[1.5,10,0,0],[1.7,-6,0,0],[2.5,-8,0,3],[3.5,-6,0,-3],[4.5,-8,0,3],[5.5,-6,0,-3],[5.8,-18,0,0],[6.3,0,0,0]]),
  ...both([[0,0,0,0],[.5,36,0,8],[1,66,0,48],[1.35,58,0,70],[1.5,92,0,26],[1.65,84,0,32],...shake(1.85,5.35,24,(k,s)=>[82+s*4,0,32+s*3]),[5.5,80,0,32],[5.85,40,0,20],[6.3,0,0,0]]),
  ...fore([[0,0],[.5,56],[1.35,72],[1.5,8],[1.65,18],[5.5,18],[5.85,40],[6.3,0]]),
  halo:{r:[[0,[0,0,0]],[.5,[0,0,30]],[1.35,[0,0,200]],[1.5,[0,0,300]],[2.5,[0,0,780]],[3.5,[0,0,1260]],[4.5,[0,0,1740]],[5.5,[0,0,2220]],[6.299,[0,0,2520]],[6.3,[0,0,0]]],s:[[0,1],[1.35,1.05],[1.5,1.35],[1.75,1.18],[5.5,1.18],[6.3,1]]},
  ...book([[0,0],[.3,0,[9,17,0]],[.7,.5,[6,23,-9]],[1.1,1,OPEN,8],[1.35,1,[0,25,-9],4],[1.5,1,[0,24,-13],22],[1.7,1,OPEN,16],[2.4,1,[0,24.6,-11],14],[3,1,[0,23.6,-11],18],[3.6,1,[0,24.6,-11],14],[4.2,1,[0,23.6,-11],18],[4.8,1,[0,24.6,-11],14],[5.5,1,OPEN,16],[5.9,.3,[7,20,-7],6],[6.3,0]]),
  ...flare([[0,0],[1.35,5],[1.5,18],[2,11],[5.5,11],[6.3,0]]),stole_left:R([[0,0,0,0],[1.35,0,0,6],[1.5,28,0,8],[2,18,0,6],[2.7,22,0,5],[3.5,18,0,6],[4.5,22,0,5],[5.5,18,0,6],[6.3,0,0,0]]),stole_right:R([[0,0,0,0],[1.35,0,0,-6],[1.5,24,0,-8],[2,20,0,-6],[2.7,15,0,-5],[3.5,20,0,-6],[4.5,15,0,-5],[5.5,20,0,-6],[6.3,0,0,0]]),
  leg_left:R([[0,0,0,0],[1.35,0,0,0],[1.5,12,0,3],[5.5,12,0,3],[6.3,0,0,0]]),leg_right:R([[0,0,0,0],[1.35,0,0,0],[1.5,-8,0,-3],[5.5,-8,0,-3],[6.3,0,0,0]])}},
 // holds the book up in one hand and whips pages off it with the other, up to three times
 grimoire_pages:{length:2.5,loop:'once',keys:{body:P([[0,0,0,0],[.6,0,.4,.8],[1,0,-1,-1.5],[1.8,0,-1,-1.5],[2.5,0,0,0]]),
  torso:R([[0,0,0,0],[.6,6,-28,0],[.85,10,-36,0],[1,-14,24,0],[1.2,4,-24,0],[1.4,-14,26,0],[1.6,4,-20,0],[1.8,-15,28,0],[2.1,-6,12,0],[2.5,0,0,0]]),
  head:R([[0,0,0,0],[.6,-10,24,0],[.85,-8,30,0],[1,6,-18,0],[1.2,-4,18,0],[1.4,6,-20,0],[1.6,-4,14,0],[1.8,6,-20,0],[2.5,0,0,0]]),
  arm_right:R([[0,0,0,0],[.35,56,0,26],[.6,70,0,54],[.85,76,0,62],[1,96,0,-44],[1.2,70,0,50],[1.4,100,0,-48],[1.6,68,0,48],[1.8,102,0,-52],[2.1,60,0,-30],[2.5,0,0,0]]),
  forearm_right:R([[0,0,0,0],[.6,70,0,0],[.85,84,0,0],[1,0,0,0],[1.2,70,0,0],[1.4,0,0,0],[1.6,70,0,0],[1.8,0,0,0],[2.5,0,0,0]]),
  arm_left:R([[0,0,0,0],[.6,48,0,18],[1,52,0,30],[1.8,52,0,30],[2.5,0,0,0]]),forearm_left:R([[0,0,0,0],[.6,46,0,0],[1.8,40,0,0],[2.5,0,0,0]]),
  ...book([[0,0],[.3,0,[10,18,-2]],[.6,1,[5,23,-10],12],[.85,1,[4,24,-10],16],[1,1,[5,23,-11],4],[1.2,1,[4,24,-10],16],[1.4,1,[5,23,-11],4],[1.6,1,[4,24,-10],16],[1.8,1,[5,23,-11],4],[2.1,.6,[7,21,-8],8],[2.5,0]]),
  halo:{r:[[0,[0,0,0]],[.85,[0,0,-40]],[1,[0,0,60]],[1.4,[0,0,150]],[1.8,[0,0,240]],[2.5,[0,0,360]]]},
  ...flare([[0,0],[.85,0],[1,9],[1.2,3],[1.4,10],[1.6,3],[1.8,11],[2.5,0]]),stole_left:R([[0,0,0,0],[1,20,0,0],[1.2,6,0,0],[1.4,20,0,0],[1.6,6,0,0],[1.8,22,0,0],[2.5,0,0,0]]),stole_right:R([[0,0,0,0],[1,16,0,0],[1.4,18,0,0],[1.8,18,0,0],[2.5,0,0,0]]),
  leg_left:R([[0,0,0,0],[.85,0,0,0],[1,14,0,0],[1.8,14,0,0],[2.5,0,0,0]]),leg_right:R([[0,0,0,0],[.85,0,0,0],[1,-8,0,0],[1.8,-8,0,0],[2.5,0,0,0]])}},
 // rises with both arms and the book high overhead, then slams them down as the sigil erupts
 blood_sigil:{length:3,loop:'once',keys:{root:P([[0,0,0,0],[.5,0,.5,0],[1.2,0,3.5,0],[1.8,0,5,0],[2,0,0,0],[3,0,0,0]]),
  body:P([[0,0,0,0],[1.8,0,0,.5],[2,0,-3,-1.5],[2.45,0,-2.8,-1.5],[3,0,0,0]]),
  torso:R([[0,0,0,0],[.5,-8,0,0],[1.2,10,0,0],...shake(1.4,1.85,6,(k,s)=>[14+k*6,0,s*2.5]),[2,-34,0,0],[2.12,-28,0,0],[2.45,-30,0,0],[3,0,0,0]]),
  head:R([[0,0,0,0],[.5,-18,0,0],[1.2,20,0,0],[1.85,30,0,0],[2,-8,0,0],[2.45,-4,0,0],[3,0,0,0]]),
  ...both([[0,0,0,0],[.4,20,0,30],[.8,90,0,66],[1.3,150,0,42],[1.85,176,0,22],[2,44,0,30],[2.12,36,0,34],[2.45,40,0,32],[3,0,0,0]]),...fore([[0,0],[.8,30],[1.3,20],[1.85,44],[2,6],[2.45,8],[3,0]]),
  halo:{r:[[0,[0,0,0]],[.6,[0,0,40]],[1.2,[0,0,180]],[1.85,[0,0,600]],[2,[0,0,660]],[2.45,[0,0,700]],[2.999,[0,0,720]],[3,[0,0,0]]],p:[[0,[0,0,0]],[1.85,[0,4,0]],[2,[0,-3,0]],[2.45,[0,-2,0]],[3,[0,0,0]]],s:[[0,1],[1.85,1.3],[2,1],[3,1]]},
  ...book([[0,0],[.3,0,[9,17,0]],[.7,.5,[6,27,-9]],[1.2,1,[0,36,-9],30],[1.85,1,[0,40,-7],40],[2,1,[0,13,-13],70],[2.45,1,[0,14,-13],60],[2.75,.3,[7,17,-7],14],[3,0]]),
  ...flare([[0,0],[1.2,14],[1.85,20],[2,44],[2.25,26],[3,0]]),stole_left:R([[0,0,0,0],[1.2,8,0,10],[1.85,4,0,16],[2,46,0,6],[2.45,32,0,4],[3,0,0,0]]),stole_right:R([[0,0,0,0],[1.2,6,0,-10],[1.85,8,0,-16],[2,40,0,-6],[2.45,28,0,-4],[3,0,0,0]]),
  leg_left:R([[0,0,0,0],[1.2,-16,0,4],[1.85,-22,0,6],[2,30,0,3],[2.45,28,0,3],[3,0,0,0]]),leg_right:R([[0,0,0,0],[1.2,-8,0,-4],[1.85,-14,0,-6],[2,-20,0,-3],[2.45,-18,0,-3],[3,0,0,0]])}},
 // hunches over the book, then throws himself open with a toll while the halo flares
 enrage:{length:1.8,loop:'once',keys:{root:P([[0,0,0,0],[.8,0,0,0],[1,0,4,0],[1.35,0,4.5,0],[1.8,0,0,0]]),
  body:P([[0,0,0,0],[.5,0,-2.5,0],[.85,0,-2.8,0],[1,0,0,0],[1.8,0,0,0]]),
  torso:R([[0,0,0,0],[.3,-22,0,0],...shake(.45,.85,7,(k,s)=>[-28,s*5,s*3]),[1,22,0,0],...shake(1.1,1.4,6,(k,s)=>[18,s*4,s*4]),[1.8,0,0,0]]),
  head:R([[0,0,0,0],[.3,-26,0,0],[.6,-30,10,0],[.85,-32,-10,0],[1,34,0,0],[1.15,30,-10,6],[1.3,32,10,-6],[1.45,28,0,0],[1.8,0,0,0]]),
  ...both([[0,0,0,0],[.3,70,0,-28],[.85,76,0,-34],[1,30,0,112],[1.15,34,0,104],[1.4,30,0,108],[1.8,0,0,0]]),...fore([[0,0],[.3,80],[.85,96],[1,6],[1.4,10],[1.8,0]]),
  halo:{r:[[0,[0,0,0]],[.85,[0,0,-60]],[1,[0,0,120]],[1.4,[0,0,480]],[1.799,[0,0,720]],[1.8,[0,0,0]]],p:[[0,[0,0,0]],[.85,[0,-2,0]],[1,[0,3,0]],[1.4,[0,3,0]],[1.8,[0,0,0]]],s:[[0,1],[.85,.85],[1,1.7],[1.15,1.45],[1.3,1.6],[1.8,1]]},
  ...book([[0,0],[.3,0,[6,22,-7]],[.85,0,[4,23,-7]],[1,1,[0,36,-11],24],[1.1,.4,[0,37,-11],10],[1.2,1,[0,36,-11],30],[1.3,.4,[0,37,-11],12],[1.4,1,[0,36,-11],24],[1.65,.2,[7,22,-7],8],[1.8,0]]),
  ...flare([[0,0],[.85,-3],[1,38],[1.2,24],[1.35,30],[1.8,0]]),stole_left:R([[0,0,0,0],[.85,-8,0,0],[1,40,0,18],[1.2,24,0,10],[1.4,34,0,14],[1.8,0,0,0]]),stole_right:R([[0,0,0,0],[.85,-8,0,0],[1,36,0,-18],[1.2,28,0,-10],[1.4,30,0,-14],[1.8,0,0,0]]),
  leg_left:R([[0,0,0,0],[.85,6,0,0],[1,-18,0,8],[1.4,-14,0,7],[1.8,0,0,0]]),leg_right:R([[0,0,0,0],[.85,6,0,0],[1,-10,0,-8],[1.4,-8,0,-7],[1.8,0,0,0]])}}};
// on his knees: chains drag both arms up to the grimoire, which hangs open above him and shakes
{const DOWN=-13,AT=[0,54,-11];
 const kneel={body:[0,DOWN,0],leg:[-74,0,0],torso:[-10,0,0],head:[-10,0,9],arm:[28,0,128],fore:[18,0,0],hand:[-30,0,0],skirt:[52,74,56],stole:[10,0,0],book:[sub(AT,B),[32,-90,4]],cover:[0,-78,0],halo:[[0,-4,0],[14,0,0]]};
 // each panel pools on the ground by itself, so that the front one lies flatter than the train
 const skirts=ks=>{const[f,b,q]=kneel.skirt;return{skirt_front:R(ks.map(([t,k])=>[t,f*k,0,0])),skirt_back:R(ks.map(([t,k])=>[t,-b*k,0,0])),skirt_left:R(ks.map(([t,k])=>[t,0,0,q*k])),skirt_right:R(ks.map(([t,k])=>[t,0,0,-q*k]))}};
 const L=3,n=12,T=[...Array(n+1)].map((_,i)=>+(L*i/n).toFixed(4)),each=f=>T.map((t,i)=>[t,f(Math.sin(i/n*2*Math.PI),i%2?1:-1,i)]);
 const add=(v,w)=>v.map((x,i)=>x+w[i]),mirror=v=>[v[0],-v[1],-v[2]];
 const still=v=>[[0,v]],legs=side=>({r:still(kneel.leg),p:still([0,DOWN,0])});
 m.anims.blood_price={length:L,loop:'loop',keys:{body:{p:each((w,k,i)=>[0,DOWN+(i%n?w*.4:0),0])},leg_left:legs(),leg_right:legs(),
  torso:{r:each(w=>add(kneel.torso,[w*2,0,0]))},head:{r:still(kneel.head)},
  arm_left:{r:each((w,k,i)=>add(kneel.arm,[0,0,i%n?k*1.5:0]))},arm_right:{r:each((w,k,i)=>add(mirror(kneel.arm),[0,0,i%n?-k*1.5:0]))},
  forearm_left:{r:still(kneel.fore)},forearm_right:{r:still(kneel.fore)},hand_left:{r:still(kneel.hand)},hand_right:{r:still(kneel.hand)},
  ...skirts([[0,1]]),stole_left:{r:still(kneel.stole)},stole_right:{r:still(kneel.stole)},
  book:{p:each((w,k,i)=>add(kneel.book[0],[0,w,0])),r:each((w,k,i)=>add(kneel.book[1],[i%n?k*3:0,0,i%n?k*2:0]))},cover_left:{r:still(kneel.cover)},cover_right:{r:still(mirror(kneel.cover))},
  halo:{p:still(kneel.halo[0]),r:still(kneel.halo[1])}}};
 // the chains go slack, his arms fall, and he rises as the book comes down
 const Z=[0,0,0],go=(a,b=Z,c=b)=>[[0,a],[.3,a],[.6,c],[1.5,b]];
 m.anims.price_paid={length:1.5,loop:'once',keys:{body:{p:[[0,kneel.body],[.5,kneel.body],[1.1,[0,1,0]],[1.5,Z]]},
  leg_left:{r:[[0,kneel.leg],[.5,kneel.leg],[1.1,Z]],p:[[0,kneel.body],[.5,kneel.body],[1.1,Z]]},leg_right:{r:[[0,kneel.leg],[.5,kneel.leg],[1.1,Z]],p:[[0,kneel.body],[.5,kneel.body],[1.1,Z]]},
  torso:{r:[[0,kneel.torso],[.3,kneel.torso],[.6,[-28,0,0]],[1.1,[4,0,0]],[1.5,Z]]},head:{r:go(kneel.head,Z,[-24,0,0])},
  arm_left:{r:go(kneel.arm,Z,[12,0,16])},arm_right:{r:go(mirror(kneel.arm),Z,[12,0,-16])},forearm_left:{r:go(kneel.fore)},forearm_right:{r:go(kneel.fore)},hand_left:{r:go(kneel.hand)},hand_right:{r:go(kneel.hand)},
  ...skirts([[0,1],[.5,1],[1.1,.08],[1.5,0]]),stole_left:{r:go(kneel.stole)},stole_right:{r:go(kneel.stole)},
  book:{p:[[0,kneel.book[0]],[.3,kneel.book[0]],[.8,sub(OPEN,B)],[1.5,Z]],r:[[0,kneel.book[1]],[.3,kneel.book[1]],[.8,[10,-90,4]],[1.5,Z]]},cover_left:{r:[[0,kneel.cover],[.8,kneel.cover],[1.3,Z]]},cover_right:{r:[[0,mirror(kneel.cover)],[.8,mirror(kneel.cover)],[1.3,Z]]},
  halo:{p:[[0,kneel.halo[0]],[.5,kneel.halo[0]],[1.1,Z]],r:[[0,kneel.halo[1]],[.5,kneel.halo[1]],[1.1,Z]]}}};}
// in death the halo rolls off and lands flat beside him: place its centre in world space
{const A=m.anims.death,goal=[[.45,[-3,36,0]],[.7,[-11,14,-8]],[.85,[-13,1,-10]],[1,[-14,1,-10]]],keys=[[0,[0,0,0]],[.2,[0,3,0]]];
 for(const[t,w]of goal){m.pose=m.sample('death',t);const M=m.matrix(find('torso')),o=m.pose.halo.p,now=xf(m.matrix(find('halo')),C),d=sub(w,now);keys.push([t,[0,1,2].map(i=>o[i]+M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2])])}
 A.keys.halo.p=keys;m.pose=null;}
// keep halo and book above the floor, then lay the chain between belt and book in every pose
const under=(b,n)=>b==n||(b&&under(find(b).parent,n));
const low=n=>Math.min(...m.quads().filter(q=>under(q.b,n)).flatMap(q=>q.p.map(p=>p[1])));
for(const[k,A]of Object.entries(m.anims)){const n=Math.round(A.length/.05),times=[...Array(n+1)].map((_,i)=>+(A.length*i/n).toFixed(4));
 for(const b of['halo','book']){let any=false;const keys=times.map(t=>{m.pose=m.sample(k,t);const d=Math.max(0,(k=='death'?.1:0)-low(b)),M=m.matrix(find(find(b).parent));if(d>.05)any=true;const p=m.pose[b]?.p||[0,0,0];return[t,p.map((v,i)=>v+M[4+i]*d)]});if(any)(A.keys[b]||={}).p=keys;m.pose=null;}
 if(!A.keys.book&&!A.keys.body)continue;
 const tr=rest.map(()=>({p:[],r:[]}));let prev=rest.map(l=>l.r);
 for(const t of times){m.pose=m.sample(k,t);const Mb=m.matrix(find('body')),end=xf(m.matrix(find('book')),FOOT),d=sub(end,[Mb[3],Mb[7],Mb[11]]);
  // into the body's rest space
  const local=[0,1,2].map(i=>Mb[i]*d[0]+Mb[4+i]*d[1]+Mb[8+i]*d[2]);
  chainAt(local).forEach((l,i)=>{if(k=='death')l.p[1]=Math.max(l.p[1],1-(xf(Mb,l.p)[1]-l.p[1]));const r=l.r.map((v,j)=>v-360*Math.round((v-prev[i][j])/360));prev[i]=r;tr[i].p.push([t,sub(l.p,rest[i].p)]);tr[i].r.push([t,sub(r,rest[i].r)])})}
 tr.forEach((c,i)=>A.keys['chain_'+i]=c);m.pose=null;}
const own=n=>Math.min(...m.quads().filter(q=>q.b==n).flatMap(q=>q.p.map(p=>p[1])));for(const[k,t]of[['death',.45],['death',.7],['death',1],['walk',.25],['iron_halo',.8],['iron_halo',1],['iron_halo',.45]]){m.pose=m.sample(k,t);console.log(k,t,m.bones.map(b=>[b.name,own(b.name)]).filter(a=>a[1]<-.4).map(([n,v])=>n+':'+v.toFixed(1)).join(' '))}m.pose=null;
finish(m,{box:[12,39],strikes:{fang_line:1,dark_congregation:2.5,iron_halo:1,crimson_verdict:1.5,grimoire_pages:1,blood_sigil:2,price_paid:.3,enrage:1},scale:6.6,cy:26,frameScale:2.9});
