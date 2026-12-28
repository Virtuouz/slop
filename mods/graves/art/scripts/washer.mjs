// Widow Lye: she washes what the dead wore, and carries it on a yoke until somebody comes for it. 16 units are one block,
// she faces -Z, +X is her right. A grown woman, 2.3 blocks tall, 7.3 heads, covered from the neck to the ground.
import{Fig,plank,run,skirt,cloth,leather,wood,iron,mail,flesh,hair,gold,flat,lantern,helm,dim,cl,sh,mix,noise,hash}from'./stuff.mjs';
const SKIN=[218,204,194],DRESS=[74,86,96],LINEN=[196,192,178],HAIR=[122,112,100];
const ART=['','','','','','','...bbb......bbb...','..b............b..','..eeee......eeee..','..LLLL......LLLL..','..wtTw......wTtw..','...uuu......uuu...','........n.........','........n.........','.......non........','..................','..................','......lMMMMl......','.......mhhm.......','........ss........',''];
const KEY={b:[112,98,88],e:[190,164,158],L:[52,40,42],w:[226,224,218],t:[120,142,146],T:[52,66,72],u:[186,160,160],n:[196,172,162],o:[160,130,124],l:[172,136,132],M:[122,84,86],m:[178,142,136],h:[192,158,150],s:[188,166,156]};
const face=(f,w,h,r)=>(x,y)=>{if(f!='north')return[...dim(sh(SKIN,.86+r()*.06),f),0];const k=KEY[ART[y]?.[x]],side=Math.abs(x-8.5);return[...sh(k||SKIN,(side>7.5?.8:side>6.5?.91:1)*(y<6?.9:1)*(y>18?.92:1)*(k?1:.985+r()*.03)),k==KEY.t?.4:.12]};
export function washer(){const m=new Fig('widow_lye',512,512,11),B=(n,p,q)=>m.bone(n,p,q);
 B('root',null,[0,0,0]);B('hips','root',[0,20,0]);B('skirt','hips',[0,22,0]);B('chest','hips',[0,23,0]);B('look','chest',[0,31.6,0]);B('head','look',[0,31.6,0]);B('hair','head',[0,36,1]);B('yoke','chest',[0,32,3]);
 const WY=[0,15],wet=cloth(DRESS,{wy:WY,dark:.42}),hem=cloth(DRESS,{wy:WY,hem:7,dark:.42}),ap=cloth(LINEN,{wy:[2,16],hem:6,dark:.6,k:.55,glow:.14});
 // skirt: a narrow fall from the hips, wide and heavy with water at the ground
 skirt(m,'skirt',10,[2.6,2.1,23],[4.6,3.8,17.4],wet,{d:.9});skirt(m,'skirt',12,[4.3,3.6,18.8],[6,5.3,8.4],wet,{d:.8});skirt(m,'skirt',16,[5.4,4.8,11.5],[8.4,7.8,.1],hem,{d:.6,rag:1.2,train:4});skirt(m,'skirt',7,[4.6,4,12],[6.6,6,.8],cloth([44,50,58],{wet:.6}),{d:.5});
 for(const[x,l]of[[-1.9,5],[0,3.6],[1.9,4.6]]){plank(m,'skirt',[x*1.16,17.6,-4.9],[x*.78,22.9,-3],2.5,.5,cloth(LINEN,{k:.55,glow:.14}),{face:[x*.05,.15,-1]});plank(m,'skirt',[x*1.5,l,-7.5],[x*1.14,18,-4.95],2.8,.5,ap,{face:[x*.05,.3,-1]})}
 // body: waist well in, ribs, a soft chest, shoulders no wider than the hips
 const bod=cloth(DRESS,{k:.85});m.cube('hips',[-3.9,18.6,-2.7],[7.8,3,5.4],wet);m.cube('hips',[-2.8,21.2,-2.1],[5.6,2,4.2],bod);m.cube('chest',[-2.6,22.8,-1.9],[5.2,2.6,3.8],bod);m.cube('chest',[-3,25,-2.1],[6,2.4,4.2],bod);m.cube('chest',[-3.4,27,-2.2],[6.8,3.6,4.3],bod);m.cube('chest',[-2.9,26.7,-2.75],[5.8,2.4,1],bod,{rot:[-9,0,0]});m.cube('chest',[-2.6,30.3,-1.7],[5.2,1.1,3.5],bod);
 m.cube('hips',[-3,22.2,-3.3],[6,1.1,6],leather([96,72,54]));m.cube('hips',[-.7,22,-3.7],[1.4,1.5,.5],gold());
 // the linen over her shoulders, and two coins at the belt: fares nobody came to pay
 plank(m,'chest',[0,22.8,-2.6],[0,26.6,-2.95],3.4,.5,cloth(LINEN,{k:.55,glow:.14}),{face:[0,.05,-1]});plank(m,'chest',[0,26.4,-2.95],[0,30,-3.05],4.6,.5,cloth(LINEN,{k:.55,glow:.14}),{face:[0,.05,-1]});for(const s of[-1,1]){plank(m,'chest',[s*1.6,29.4,-2.95],[s*2.5,31.2,-1.2],1.4,.5,cloth(LINEN,{k:.5,glow:.14}),{face:[0,.6,-1]});plank(m,'chest',[s*4.1,28.3,.2],[s*1.7,31.2,.2],4.4,.6,cloth(LINEN,{k:.6,hem:3,glow:.14}),{face:[s,.9,0]})}plank(m,'chest',[0,24.8,2.5],[0,31.2,2.1],5.6,.45,cloth(LINEN,{k:.6,hem:6,glow:.14}),{face:[0,0,1]});
 run(m,'hips',[[2.6,22.2,-2.7],[2.9,20.2,-3.3],[2.7,18.4,-3.7]],.5,.4,leather());for(const[x,y]of[[2.2,17.2],[3.4,18]])m.cube('hips',[x-.8,y-.8,-4.3],[1.6,1.6,.4],gold([176,142,74]),{rot:[0,0,20]});
 m.cube('chest',[-1.05,30.9,-1],[2.1,1.7,2],flesh(sh(SKIN,.86)));m.cube('chest',[-1.5,30.7,-1.4],[3,.9,2.8],cloth([44,50,58]));
 // head: a narrow chin under a calm face; hair parted in the middle, wet and heavy, under a band of linen
 m.cube('head',[-2.25,32.2,-2.5],[4.5,5.25,4.6],face,{px:4});m.cube('head',[-1.2,31.95,-2.3],[2.4,.5,2.4],flesh(sh(SKIN,.9)),{px:4});const H=hair(HAIR,{hem:0}),L=hair(HAIR,{hem:7,tip:.62});
 m.cube('hair',[-2.6,36.6,-2.5],[5.2,1.4,5.4],H);m.cube('hair',[-2,37.8,-1.7],[4,.8,4],H);m.cube('hair',[-1.6,35.6,2.8],[3.2,2.6,1.2],H);m.cube('hair',[-2.7,33,-.8],[.7,4.4,3.7],H);m.cube('hair',[2,33,-.8],[.7,4.4,3.7],H);m.cube('hair',[-2.4,32.4,1.9],[4.8,5,1.2],H);
 for(const s of[-1,1]){plank(m,'hair',[s*2.7,35.75,-2.45],[s*.1,37.4,-2.7],1.1,.5,H,{face:[0,0,-1],over:.2});run(m,'hair',[[s*2.75,36.2,-2.2],[s*2.85,32.6,-2.4],[s*3.05,29,-3.1],[s*2.9,23.4,-3.5]],1.05,.8,i=>i>1?L:H,{thin:.8});run(m,'hair',[[s*2.6,34.4,-.2],[s*3.3,30.8,-.4],[s*3.7,27.4,-.6]],1.6,1.4,i=>i?L:H,{thin:.8})}
 for(const x of[-1.7,0,1.7])run(m,'hair',[[x,36,2.6],[x*1.3,30,3.1],[x*1.5,24,3.7],[x*1.35,17,4.3]],1.9,.8,i=>i>1?L:H,{face:[0,0,1],thin:.8});
 m.cube('hair',[-2.85,36.3,-2.95],[5.7,1.15,5.9],cloth(LINEN,{k:.6,glow:.14}));plank(m,'hair',[2.6,30.5,3.6],[1.2,36.6,3.1],1.5,.4,cloth(LINEN,{k:.6,hem:4,glow:.14}),{face:[0,0,1]});
 // arms: up, wrists laid over the pole, hands hanging, red and pale from the lye
 const raw=flesh([206,168,158],.2),Y=x=>34.4-Math.pow(Math.abs(x)/26,2)*4.4,Z=4.4;
 for(const s of[-1,1]){const n=s>0?'right':'left';B('arm_'+n,'chest',[s*3.6,29.6,0]);const E=[s*7.4,26.4,3.6],W=[s*9.4,Y(9)+.6,6.3];m.cube('arm_'+n,[s*3.9-1.3,28.3,-1.5],[2.6,2.5,3],bod);plank(m,'arm_'+n,E,[s*3.9,29.8,0],2.3,2.4,bod);plank(m,'arm_'+n,E,W,1.9,1.9,bod);plank(m,'arm_'+n,[s*7.1,25.3,3.2],[s*8.6,30.6,5.1],2.5,2.5,cloth(DRESS,{hem:0,k:.8}));m.cube('arm_'+n,[s*9.4-1.1,Y(9)+.7,2.6],[2.2,1.1,4.4],raw);
  for(let i=0;i<4;i++)plank(m,'arm_'+n,[s*9.4+(i-1.5)*.68,Y(9)-2.2+Math.abs(i-1.4)*.4,2.9],[s*9.4+(i-1.5)*.58,Y(9)+1.5,2.6],.5,.6,(f,w,h,r)=>(x,y)=>[...dim(mix([206,168,158],[70,84,96],cl((y-h*.55)/h*2.4)),f),0],{over:0})}
 // the yoke
 const pole=[-27,-18,-9,0,9,18,27].map(x=>[x,Y(x),Z]);pole.slice(1).forEach((p,i)=>plank(m,'yoke',p,pole[i],1.7,1.7,wood([112,88,66])));for(const x of[-22.5,-14,14,22.5])m.cube('yoke',[x-.7,Y(x)-1.1,Z-1.1],[1.4,2.2,2.2],leather([74,58,48]));for(const s of[-1,1])m.cube('yoke',[s*27.4-.8,Y(27)-1.2,Z-1.2],[1.6,2.4,2.4],iron([110,86,66]));
 // what hangs there keeps the shape of whoever wore it
 const hang=(name,x,drop,fn)=>{B(name,'yoke',[x,Y(x)-.8,Z]);const y=Y(x)-drop;plank(m,name,[x,y,Z],[x,Y(x)-.6,Z],.5,.5,iron([140,104,70]));fn(name,x,y)};
 const coat=(mat,sl,hemm,o={})=>(b,x,y)=>{const k=o.k||1;m.cube(b,[x-3.6*k,y-.8,Z-.4],[7.2*k,.8,.8],wood([112,88,66]));m.cube(b,[x-3.2*k,y-3.4*k,Z-1.7],[6.4*k,3.4*k,3.4],mat);m.cube(b,[x-1.3,y-.1,Z-1.3],[2.6,.7,2.6],(f,w,h,r,c)=>f=='up'?flat([14,14,18,0])():mat(f,w,h,r,c));m.cube(b,[x-2.7*k,y-8*k,Z-1.5],[5.4*k,4.9*k,3],mat);
  for(const[dx,dz,face]of[[-1.6,-1.6,-1],[1.6,-1.6,-1],[-1.6,1.6,1],[1.6,1.6,1]])plank(m,b,[x+dx*1.25*k,y-(o.long||15)*k,Z+dz*1.25],[x+dx*.9*k,y-7.6*k,Z+dz*.75],3.3*k,.6,hemm,{face:[0,0,face]});for(const s of[-1,1]){const A=o.arm?.[s]||[[s*4.6*k,-5.6*k,-.4],[s*4.7*k,-11*k,-1.6]];plank(m,b,[x+A[0][0],y+A[0][1],Z+A[0][2]],[x+s*3.2*k,y-.9,Z],2.5*k,2.5,sl);plank(m,b,[x+A[1][0],y+A[1][1],Z+A[1][2]],[x+A[0][0],y+A[0][1],Z+A[0][2]],2.2*k,2.2,sl)}};
 const red=[112,52,50],tan=[136,118,92];
 hang('hung_mail',14.4,3.2,coat(mail(),mail(),mail([116,118,128],8),{long:14.5}));
 // the wrong thing: one empty sleeve has laid itself round her arm
 hang('hung_coat',-14.6,3.2,coat(cloth(red,{k:.8}),cloth(red,{k:.8}),cloth(red,{wet:.7,hem:8,edge:[176,140,80]}),{long:18,arm:{1:[[5,-3.6,-3.6],[9.4,-1.6,-5]]}}));
 hang('hung_shirt',22,3,coat(cloth(tan,{k:.7}),cloth(tan,{k:.7}),cloth(tan,{wet:.6,hem:8,spot:[96,48,42]}),{k:.74,long:15}));
 hang('hung_helm',-21,4.6,(b,x,y)=>{helm(m,b,[x,y-6.4,Z],iron([136,138,148]),.95,{rot:[8,14,0]});plank(m,b,[x-1.4,y-12.5,Z+2],[x-.6,y-5.6,Z+2.2],2.6,.5,cloth(red,{hem:6}))});
 B('lamp','yoke',[-26,Y(26)-1,Z]);plank(m,'lamp',[-26,20.8,Z],[-26,Y(26)-.6,Z],.5,.5,iron([140,104,70]));lantern(m,'lamp',[-26,13.6,Z],1);
 return m.pack()}
