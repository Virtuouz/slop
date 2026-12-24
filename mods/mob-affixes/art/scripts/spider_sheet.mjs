// Draft pictures: all six looks and a player at true size, the faces, the Maw from underneath and lowered, climbing,
// and frames of the two bosses' idle and walk. scene() and look() in spider_lib draw both sides of every face.
import fs from'node:fs';
import{scene,look,text,stack,player}from'./spider_lib.mjs';
import{spider,TIERS}from'./spider_tiers.mjs';
import{matriarch}from'./spider_matriarch.mjs';
import{maw}from'./spider_star.mjs';
fs.mkdirSync('../drafts/spider',{recursive:true});
const dir='../drafts/spider/';
const only=(m,keep)=>Object.assign(Object.create(Object.getPrototypeOf(m)),m,{bones:m.bones.map(b=>keep(b)?b:{...b,cubes:[]})});
const shown=m=>only(m,b=>b.name!='wrap'&&!b.name.startsWith('shell')); // the weak state's and brood wrap's silk
const tiers=TIERS.map((_,t)=>shown(spider(t))),netherite=shown(matriarch()),star=shown(maw());
const all=[[player(),'PLAYER'],...tiers.map((m,i)=>[m,TIERS[i].toUpperCase()]),[netherite,'MATRIARCH'],[star,'THOUSANDFOLD MAW']];
const night={dark:1,bg:[16,18,28],floor:[10,11,14]},sil={bg:[200,200,200],floor:[200,200,200]};
const black=o=>{for(let i=0;i<o.length;i+=4)if(!(Math.abs(o[i]-200)<3&&Math.abs(o[i+1]-200)<3))o[i]=o[i+1]=o[i+2]=18;return o};
/** One row of models side by side at one scale. */
function row(W,title,list,view,{scale,anim,t=0,tall,isBlack}={}){
 const a=view.yaw*Math.PI/180,span=list.map(([m])=>{m.pose=m.anims?.[anim]?m.sample(anim,t):null;const xs=m.quads().flatMap(q=>q.p.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]));m.pose=null;return[Math.min(...xs),Math.max(...xs)]});
 const need=span.reduce((n,s)=>n+s[1]-s[0],0);scale??=(W-40)/(need+6*(list.length+1));const gap=(W/scale-need)/(list.length+1);
 let x=gap;const items=list.map(([m,name],i)=>{const wide=span[i][1]-span[i][0],ox=x-span[i][0],c=x+wide/2;x+=wide+gap;return{m,x:ox,name,c:c*scale,anim:m.anims?.[anim]?anim:null,t}});
 const H=Math.ceil((tall??130)*scale)+70,o=new Uint8ClampedArray(W*H*4);scene(o,W,H,items,{...view,scale,base:H-40});if(isBlack)black(o);
 const ink=isBlack?[20,20,20]:undefined;items.forEach(i=>text(o,W,i.name,i.c,H-24,2,ink));if(title)text(o,W,title,title.length*6+20,12,3,ink);return o}
const front={yaw:180},three={yaw:212,pitch:10};
stack(dir+'contact_sheet.png',2400,[row(2400,'FRONT',all,front),row(2400,'THREE QUARTER',all,three)]);
stack(dir+'contact_sheet_night.png',2400,[row(2400,'NIGHT FRONT',all,{...front,...night}),row(2400,'NIGHT THREE QUARTER',all,{...three,...night})]);
stack(dir+'contact_sheet_outline.png',2400,[row(2400,'OUTLINE FRONT',all,{...front,...sil},{isBlack:1}),row(2400,'OUTLINE THREE QUARTER',all,{...three,...sil},{isBlack:1})]);
// the four tiers large
stack(dir+'tiers_close.png',2000,[front,three,{yaw:90},{...three,...night}].map((v,i)=>row(2000,['FRONT','THREE QUARTER','SIDE','NIGHT'][i],all.slice(0,5),v,{tall:50,scale:6})));
// the faces from Iron up: only what is the face
{const W=2000,H=520,rows=[0,1].map(dark=>{const o=new Uint8ClampedArray(W*H*4),v=dark?night:{};
  const cells=[[only(tiers[2],b=>b.name=='mask'||b.name=='head'),'IRON',180],[only(tiers[3],b=>['mask','lips','head'].includes(b.name)),'DIAMOND',180],[only(netherite,b=>b.name=='mask'||b.name=='head'),'MATRIARCH',180],[only(star,b=>b.name=='abdomen'),'MAW FRONT',180],[only(star,b=>b.name=='abdomen'),'MAW RIGHT',270],[only(star,b=>b.name=='abdomen'),'MAW BACK',0]];
  cells.forEach(([m,name,yaw],i)=>{const w=i<5?333:W-333*5,s=i<3?[18,16,11.5][i]:7,sub=new Uint8ClampedArray(w*H*4),a=yaw*Math.PI/180,q=m.quads().flatMap(f=>f.p),mm=k=>{const v=q.map(k);return(Math.min(...v)+Math.max(...v))/2},cx=mm(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]),cy=mm(p=>p[1]);
   scene(sub,w,H,[{m,x:w/2/s-cx}],{yaw,pitch:0,scale:s,base:H/2+cy*s,floor:dark?night.bg:[92,98,108],...v});for(let y=0;y<H;y++)o.set(sub.subarray(y*w*4,(y+1)*w*4),(y*W+i*333)*4);text(o,W,name,i*333+w/2,H-24,2)});return o});
 stack(dir+'faces.png',W,rows);}
// the Maw: what a player sees from below, by day and by night, and lowered with its body at sword height
{const W=2000,H=900,rows=[0,1].map(dark=>{const o=new Uint8ClampedArray(W*H*4),v=dark?{dark:1,bg:[16,18,28]}:{};
  const cells=[[{eye:[0,26,0],target:[0,100,0],up:[0,0,-1]},'STRAIGHT UP FROM UNDER IT'],[{eye:[30,26,-62],target:[0,66,0],up:[0,1,0],floor:dark?[10,11,14]:[70,72,70]},'A FEW STEPS IN FRONT']];
  cells.forEach(([c,name],i)=>{const sub=new Uint8ClampedArray(1000*H*4);look(sub,1000,H,star,{...c,...v});for(let y=0;y<H;y++)o.set(sub.subarray(y*4000,(y+1)*4000),(y*W+i*1000)*4);text(o,W,name,i*1000+500,H-24,2)});return o});
 stack(dir+'maw_from_below.png',W,rows);}
stack(dir+'maw_lowered.png',2000,[row(2000,'LOWERED',[[player(),'PLAYER'],[star,'FRONT']],front,{anim:'lowered',scale:6,tall:100}),row(2000,'',[[player(),'PLAYER'],[star,'THREE QUARTER']],three,{anim:'lowered',scale:6,tall:100})]);
// on a wall: the wall is ahead of it, so this is seen from behind the player's shoulder
stack(dir+'climb.png',2400,[row(2400,'ON A WALL - THE FACE STAYS',all.slice(0,6),{yaw:0},{anim:'climb',tall:100}),row(2400,'FROM THE SIDE',all.slice(0,6),{yaw:90},{anim:'climb',tall:100})]);
// four frames of each boss
for(const[m,id,s,tall,ts]of[[netherite,'matriarch',5,62,{idle:[0,1.1,2.4,4.2],walk:[.1,.7,1.3,1.9]}],[star,'maw',3.6,130,{idle:[0,1.5,3.75,4.5],walk:[.5,2.5,4.5,6.5]}]])
 for(const k of['idle','walk'])stack(dir+`frames_${id}_${k}.png`,2400,[[0,1],[2,3]].map(pair=>{const H=Math.ceil(tall*s)+50,o=new Uint8ClampedArray(2400*H*4);
  pair.forEach((f,i)=>{const sub=new Uint8ClampedArray(1200*H*4),t=ts[k][f];scene(sub,1200,H,[{m,x:600/s,anim:k,t}],{yaw:215,pitch:14,scale:s,base:H-(id=='maw'?70:90)});for(let y=0;y<H;y++)o.set(sub.subarray(y*4800,(y+1)*4800),(y*2400+i*1200)*4);text(o,2400,`${k} ${t.toFixed(1)}s`,i*1200+600,H-22,2)});return o}));
// every joint bent once: each leg bone turned on its own, to see that nothing comes apart
{const bend=m=>{const keys={};m.bones.forEach((b,i)=>{if(/^(leg|blade)_|^jaw/.test(b.name))keys[b.name]={r:[[0,/_(lower|foot|tip)$/.test(b.name)?[0,0,b.name.includes('right')?-28:28]:[0,14,b.name.includes('right')?16:-16]]]}});m.anims={...m.anims,bend:{length:1,keys}};return m};
 const list=all.slice(1).map(([m,n])=>[bend(m),n]);stack(dir+'joints_bent.png',2400,[row(2400,'EVERY JOINT BENT',list,front,{anim:'bend',tall:140}),row(2400,'',list,three,{anim:'bend',tall:140})]);}
