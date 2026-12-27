// Films Sorrow and the Flame in the real game before there is any code for them: a resource pack puts Sorrow into the place of
// another boss and shows the pictures of the flame on item displays.     node game_film.mjs <run/shots folder> <steps file>
import fs from'node:fs';import{m,SPEED}from'./sorrow_anims.mjs';import{png}from'./lib.mjs';import*as F from'./flame_sheet.mjs';
const[,,RUN,STEPS]=process.argv,P=RUN+'/resourcepacks/graves_art/',w=(f,d)=>{fs.mkdirSync((P+f).replace(/[^/]*$/,''),{recursive:true});fs.writeFileSync(P+f,typeof d=='string'||Buffer.isBuffer(d)?d:JSON.stringify(d))};
w('pack.mcmeta',{pack:{pack_format:34,description:'Drafts of Slop Graves'}});
// ---------------------------------------------------------------- Sorrow, as if it were the boss Frater
const at='assets/slop_bosses/',known=JSON.parse(fs.readFileSync(new URL('../../../bosses/src/main/resources/assets/slop_bosses/animations/entity/frater.animation.json',import.meta.url)));
{const lamp=m.anims.lamp,real=m.anims,all={};const loop=A=>{const L=lamp.length,keys={...A.keys};for(const[b,c]of Object.entries(lamp.keys)){const ks=[];for(let r=0;r*L<A.length;r++)for(const[t,v]of c.s)if(t+r*L<=A.length&&!(r&&t==0))ks.push([t+r*L,v]);ks.push([A.length,c.s[0][1]]);keys[b]={s:ks}}return{...A,keys}};
 for(const[k,A]of Object.entries(real))if(k!='lamp')all[k]=loop(A);for(const k of Object.keys(known.animations))all[k]??=all.idle;m.anims=all;const g=m.gecko();m.anims=real;w(at+'animations/entity/frater.animation.json',g)}
m.pose=null;w(at+'geo/entity/frater.geo.json',m.geo());w(at+'textures/entity/frater.png',png(m.tw,m.th,m.tex));w(at+'textures/entity/frater_glowmask.png',png(m.tw,m.th,m.glow));
// ---------------------------------------------------------------- the flame, one model for each picture
const over=[],number={},item=(id,W,H,px,el)=>{w(`assets/slop_graves/textures/item/${id}.png`,png(W,H,px));w(`assets/slop_graves/models/item/${id}.json`,{textures:{t:'slop_graves:item/'+id,particle:'slop_graves:item/'+id},elements:[el]});number[id]=over.length+1;over.push({predicate:{custom_model_data:over.length+1},model:'slop_graves:item/'+id})};
const board=h=>({from:[0,0,8],to:[16,h,8],shade:false,faces:{north:{uv:[0,0,16,16],texture:'#t'},south:{uv:[0,0,16,16],texture:'#t'}}}),lying={from:[0,0,0],to:[16,0,16],shade:false,faces:{up:{uv:[0,0,16,16],texture:'#t'}}};
for(const[n,S]of Object.entries(F.STATES))for(let f=0;f<S.frames;f++)item(`${n}_${f}`,F.W,F.H,F.frame(n,f),board(32));
for(const[n,S]of Object.entries(F.SOOTS))for(let f=0;f<S.frames;f++)item(`soot_${n}_${f}`,F.SW,F.SW,F.soot(n,f),lying);
for(const[n,c]of[['pale',[196,218,192]],['gold',[255,214,120]]])item('halo_'+n,32,32,F.halo().map((v,i)=>i%4<3?c[i%4]:v*.3),board(16));
item('nothing',1,1,new Uint8ClampedArray(4),board(16));w('assets/minecraft/models/item/feather.json',{parent:'minecraft:item/generated',textures:{layer0:'minecraft:item/feather'},overrides:over});
// ---------------------------------------------------------------- what happens in the films
const Y=-60,out=[];let T=1;const say=(s,wait=0)=>{out.push(`${T} ${s}`);T+=wait},B='@e[type=slop_bosses:boss,limit=1,sort=nearest]';
const boss=process.env.BOSS||'@e[tag=sorrow,limit=1]';
for(const s of['gamerule sendCommandFeedback false','gamerule doMobSpawning false','gamerule doMobLoot false','gamerule doDaylightCycle false','gamerule doEntityDrops false','weather clear','time set 6000','gamemode spectator @a','hud off','steady','gui 1 960 720'])say(s,1);
say(`tp @a 0.5 ${Y+6} 40.5 180 0`,5);say('pack graves_art on',160);
const display=(tag,id,x,y,z,s,bill)=>`summon item_display ${x} ${y} ${z} {Tags:["fl","${tag}"],billboard:"${bill}",brightness:{sky:15,block:15},view_range:4f,transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[${s}f,${s}f,${s}f]},item:{id:"minecraft:feather",count:1,components:{"minecraft:custom_model_data":${number[id]}}}}`;
const flameAt=(x,z)=>{say(display('body','calm_0',x,Y+1,z,2,'vertical'));say(display('soot','soot_calm_0',x,Y+1.155,z,2.25,'fixed'));say(display('halo','halo_pale',x,Y+22/16,z,2.75,'center'))};
const show=(tag,id,t)=>out.push(`${t} data modify entity @e[tag=${tag},limit=1] item.components."minecraft:custom_model_data" set value ${number[id]}`);
/** Plays a state on the displays for so many ticks; the game shows 20 ticks a second. */
const run=(name,ticks,from)=>{const S=F.STATES[name],G=F.SOOTS[name=='saved'?'saved':name=='calm'||name=='uneasy'?'calm':'ending'],gn=name=='saved'?'saved':name=='calm'||name=='uneasy'?'calm':'ending';let l=-1,q=-1;for(let i=0;i<ticks;i++){const k=Math.floor(i*S.fps/20),f=S.loop?k%S.frames:k,g=Math.floor(i*G.fps/20*(name=='saved'?.5:1)),h=G.loop?g%16:g;if(f!=l)show('body',f<S.frames?`${name}_${f}`:'nothing',from+i);if(h!=q&&name!='pop')show('soot',h<16?`soot_${gn}_${h}`:'nothing',from+i);l=f;q=h}};
const WANT=(process.env.WANT||'sorrow,flame').split(',');
if(WANT.includes('sorrow')){say(`execute positioned 0.5 ${Y} 0.5 rotated 180 0 run slop_bosses spawn frater ~ ~ ~`,30);say(`tag @e[type=!player,limit=1,sort=nearest] add sorrow`,1);say(`data merge entity ${boss} {NoAI:1b,Silent:1b}`,1);say(`tp ${boss} 0.5 ${Y} 0.5 180 0`,40);say('other 3.2 0.6 190 wide',2);
 const clip=(file,name,ticks,view,time='6000',loop=false,before=0)=>{say(`time set ${time}`);say(`setblock 0 ${Y+3} -2 ${time=='6000'?'air':'light[level=11]'}`);say(`view ${view}`,6);say('tick rate 5',3);out.push(`${T+before} execute positioned 0.5 ${Y} 0.5 run slop_bosses play ${name} ${loop}`);out.push(`${T} film ${file} ${ticks}`);T+=ticks+1;say('tick rate 20',2)};
 const three=`-3.4 ${Y+2.1} -5.2 0.4 ${Y+1.75} 0.2`;
 const L=k=>Math.ceil(m.anims[k].length*20);
 clip('idle','idle',240,three,'6000',true);
 clip('arrive','arrive',L('arrive')+16,`-3.6 ${Y+2} -6.4 0.6 ${Y+1.8} 1`,'13000');
 clip('kneel','kneel',L('kneel')+2,three);clip('kneel_idle','kneel_idle',70,three,'6000',true);clip('trade','trade',L('trade'),three);clip('rise','rise',L('rise')+6,three);
 clip('smell','smell',L('smell')+6,`-4.6 ${Y+1.9} -3.2 0.5 ${Y+1.6} -0.9`);clip('hurt','hurt',L('hurt')+6,`-4 ${Y+2.4} -4.6 0.4 ${Y+1.7} 0`);
 clip('leave','leave',L('leave')+6,`-3.6 ${Y+2.2} -5.6 0.5 ${Y+1.6} 1.6`,'13000');
 // the walk covers ground, so it is moved each tick at its own speed, past a striped floor
 for(let z=-8;z<12;z++)say(`fill -3 ${Y-1} ${z} 3 ${Y-1} ${z} ${z&1?'stone':'andesite'}`);say('slop_bosses play walk true');say(`tp ${boss} 0.5 ${Y} 5.5 180 0`,30);say(`view -5.6 ${Y+1.5} -0.2 0.5 ${Y+1.6} -0.2`);say('time set 6000',6);say('tick rate 5',3);say('slop_bosses play walk true');out.push(`${T} film walk 340`);for(let i=0;i<=340;i++)out.push(`${T+i} tp ${boss} 0.5 ${Y} ${(5.5-SPEED*i/20).toFixed(4)} 180 0`);T+=342;say('tick rate 20',5);say(`kill ${boss}`,30)}
if(WANT.includes('flame'))for(const[n,time]of[['night','14500'],['day','6000']]){say(`time set ${time}`,2);say(`tp @a 0.5 ${Y+2} -8.5 0 0`,3);if(n=='night'&&!WANT.includes('sorrow'))say('other -1.8 0.4 200 wide',1);flameAt(.5,.5);say(`view 0.1 ${Y+1.62} -4.1 0.1 ${Y+1.25} 0.5`,20);say('tick rate 5',3);const S=T,plan=[['calm',80],['uneasy',48],['ending',54],['pop',30]];out.push(`${T} film flame_${n} 340`);let t=T;for(const[k,d]of plan){run(k,d,t);t+=d}
  show('halo','nothing',t-26);show('soot','nothing',t-12);['diamond_sword','iron_helmet','leather','bread','clock'].forEach((id,i)=>out.push(`${t-22} summon item ${(.5+Math.cos(i*1.26+.5)*.25).toFixed(2)} ${Y+1.3} ${(.5+Math.sin(i*1.26+.5)*.2).toFixed(2)} {PickupDelay:32767,Motion:[${(Math.cos(i*1.26+.5)*.09).toFixed(3)},0.12,${(Math.sin(i*1.26+.5)*.05).toFixed(3)}],Item:{id:"minecraft:${id}",count:1}}`));
  t+=14;out.push(`${t-1} kill @e[type=item]`);show('halo','halo_pale',t);run('calm',30,t);t+=30;run('saved',84,t);show('halo','halo_gold',t+8);show('halo','nothing',t+62);T=S+342;say('tick rate 20',4);say('kill @e[tag=fl]',10)}
fs.writeFileSync(STEPS,out.map((s,i)=>[+s.split(' ')[0],i,s]).sort((a,b)=>a[0]-b[0]||a[1]-b[1]).map(q=>q[2]).join(';\n'));console.log(T,'ticks',over.length,'pictures');
