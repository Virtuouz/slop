// The sheets for #392: node celophane_forms_sheet.mjs <dir> [overview form2 form3 sky_and_fists last round2_overview round2_form3 round2_giant round2_wound]. Pictures only.
import{draw,still,span,text,label,compose,title,block}from'./celophane_draw.mjs';
import*as F from'./celophane_forms.mjs';import*as G from'./celophane_fissures.mjs';
import{player,add,sub,mul,mv,euler,T,h2}from'./celophane_lib.mjs';
const dir=process.argv[2]+'/',want=process.argv.slice(3),on=n=>want.length?want.includes(n):!n.startsWith('round2'),P=player(),B=16;
// she as she is today, standing idle
const M=F.M;M.still=M.sample('idle',1);const today=b=>!/^(extra_|mote|pool)/.test(b);
const D={a2:['A - THE VEIL',F.veiled,'HER GOWN LEAVES HER AS LIGHT, UNDER IT IS THE NIGHT'],b2:['B - THE VESSEL',F.vessel,'HER OUTSIDE HAS BURST, THE LIGHT STANDS IN BROKEN GLASS'],a3:['A - THE ORRERY',F.orrery,'A FIGURE IN LENGTHS THAT NO LONGER TOUCH, RINGS HOLD IT TOGETHER'],b3:['B - THE GALAXY',F.galaxy,'THE GOWN IS A DISC OF STARS, HER HANDS HAVE LEFT HER'],new:['',F.third]},had={},hands=()=>had.hands??=F.third({free:F.FREE}),get=n=>had[n]??=D[n][1]();
const tall=m=>{let a=1e9,b=-1e9;for(const q of still(m))for(const p of q.p){a=Math.min(a,p[1]);b=Math.max(b,p[1])}return[(a/B).toFixed(1),(b/B).toFixed(1)]};
const across=(yaw,p)=>Math.cos(yaw*Math.PI/180)*p[0]+Math.sin(yaw*Math.PI/180)*p[2];
/** At x on the picture, whatever side it is seen from. */
const put=(m,yaw,x,o={})=>({m,at:[Math.cos(yaw*Math.PI/180)*x,0,Math.sin(yaw*Math.PI/180)*x],...o});

/** One figure from all sides, near, floating, at night and far away: two rows of four. */
const W0=900,H0=914;function sides(m,name,sub,y){const W=W0,H=H0,[lo,hi]=tall(m);console.log(name,m.count(),'boxes, texture rows',m.used,'from',lo,'to',hi);
  const sc=H*.86/(hi*B),head=[m.bones.find(b=>b.name=='head').pivot[0]+(m.still.head.p[0]||0),181*3,-14];
  const v=(l,yaw,o={})=>{const q=span([m],yaw),k=Math.min(sc,(W-40)/(q[1]-q[0]+40)),mid=(q[0]+q[1])/2;return label(draw(W,H,[put(m,yaw,-mid),put(P,yaw,q[0]-mid-8)],{yaw,scale:k,base:H-50,pitch:4,...o}),l)};
  const near=(l,eye,o={},w=W/2)=>label(draw(w,H,[{m}],{env:'end',ground:false,cam:{eye:add(head,eye),at:head,fov:48},...o}),l);
  const eyes=(l,h,dist,x=0,o={})=>label(draw(W,h,[{m},{m:P,at:[x*B+40,0,-dist*B*.55],yaw:180}],{env:'end',cam:{eye:[x*B,26,-dist*B],at:[0,Math.min(+hi*B*.5,o.look??999),0],fov:70}}),l);
  const pair=(a,b)=>{const c=draw(W,H,[],{env:'end',ground:false});for(const[p,x,y]of[[a,0,0],[b,b.w<W?W/2:0,b.w<W?0:H-b.h]])for(let j=0;j<p.h;j++)c.b.set(p.b.subarray(j*p.w*4,(j+1)*p.w*4),((y+j)*W+x)*4);return c};
  return[[title(3600,name,`${sub}. ${m.count()} BOXES, ${hi} BLOCKS TO THE TOP, HANGS ${lo} ABOVE THE GROUND`,70+20),0,y],
   ...[['FRONT',180],['SIDE',270],['BACK',0],['THREE QUARTER',212]].map(([l,a],j)=>[v(l,a),j*W,y+90]),
   [pair(near('FACE',[14,-6,-165]),near('FROM THE SIDE',[-125,-20,-112])),0,y+90+H],
   [label(draw(W,H,[{m},{m:P,at:[150,0,-190],yaw:150}],{env:'end',cam:{eye:[-250,30,-430],at:[10,345,0],fov:63}}),'FLOATING, FROM CLOSE BELOW'),W,y+90+H],
   [v('NIGHT IN THE END',200,{env:'end'}),W*2,y+90+H],[pair(eyes('30 BLOCKS AWAY, WHOLE SCREEN',H/2-4,30,6),eyes('80 BLOCKS AWAY, WHOLE SCREEN',H/2-4,80,10)),W*3,y+90+H]]}

/** Rows of all forms at one scale. */
function rowsOf(file,cols,H,s,t,sub,list){const W=3560,gap=60;
 const row=(name,yaw,env)=>{const it=[],mids=[];let x=0;for(const[l,m,o]of cols){const q=l=='TODAY'?[-255,255]:span([m],yaw);it.push([m,x-q[0],o]);mids.push([l,x+(q[1]-q[0])/2]);x+=q[1]-q[0]+gap}
  const tot=x-gap,k=Math.min(s,(W-40)/tot),c=draw(W,H,it.map(([m,x,o])=>put(m,yaw,x-tot/2,o)),{yaw,pitch:4,scale:k,base:H-66,env});for(const[l,x]of mids)text(c,l,W/2+(x-tot/2)*k-l.length*10,H-44,5);return label(c,name)};
 compose(dir+file,W,100+list.length*(H+10)-10,[[title(W,t,sub),0,0],...list.map((r,i)=>[row(...r),0,100+i*(H+10)])])}
if(on('overview'))rowsOf('overview.png',[['TODAY',M,{only:today}],['PLAYER',P,{}],...['a2','b2','a3','b3'].map(n=>[n[1]+n[0].toUpperCase(),get(n),{}])],920,1.03,'CELOPHANE - WHAT SHE BECOMES','ONE SCALE. TODAY 40 BLOCKS TO THE CROWN, PLAYER 1.8. FORM 2 FROM 66 %, FORM 3 FROM 33 %',[['FRONT',180,'day'],['THREE QUARTER, THE END AT NIGHT',212,'end'],['OUTLINE, FRONT',180,'ink'],['OUTLINE, THREE QUARTER',212,'ink']]);
if(on('round2_overview'))rowsOf('round2_overview.png',[['TODAY',M,{only:today}],['PLAYER',P,{}],['FORM 2',get('a2'),{}],['FORM 3, FREE HANDS',hands(),{}],['WITHOUT THEM',get('new'),{}]],760,.86,'CELOPHANE - ROUND 2, WHAT SHE BECOMES','ONE SCALE, PLAYER 1.8. FORM 3 HAS HEAD AND RINGS OF 3A, BODY AND DISC OF 3B',[['FRONT, THE END AT NIGHT',180,'end'],['THREE QUARTER',212,'end'],['OUTLINE, FRONT',180,'ink'],['OUTLINE, SIDE',270,'ink'],['OUTLINE, THREE QUARTER',212,'ink']]);

for(const n of[2,3])if(on('form'+n)){const W=900,H=914,cells=[[title(3600,`CELOPHANE - ${n==2?'SECOND FORM, FROM 66 %':'THIRD FORM, FROM 33 %'}, TWO DIRECTIONS`,'PLAYER 1.8 BLOCKS. ALL OF IT GLOWS BY AN EMISSIVE TEXTURE, NOTHING HERE IS A PARTICLE'),0,0]];
 for(const[i,d]of['a','b'].entries()){const m=get(d+n),y=100+i*(100+H*2),[,name,sub]=[0,D[d+n][0],D[d+n][2]];cells.push(...sides(m,name,sub,y))}
 compose(dir+'form'+n+'.png',3600,90+2*(100+H*2)+10,cells)}

const HEADS=/^(head|skull|heart|face_|eye_|nose|lids|crack_line|muzzle)/;
const sky=(l,m,open,only)=>{const R=400,K=.19*R/16*1.24,p=m.bones.find(b=>b.name=='head').pivot,a=[-p[0]*K,R-(p[1]+30)*K,-p[2]*K+215],heads=b=>HEADS.test(b)||/^(rays|hair|band_thin|crown|city_fine)/.test(b);
  return label(draw(760,760,[{quads:G.brokenSky(R,{open,z:0,y:R})},{m,k:K,at:a,only:b=>today(b)&&(only||heads)(b)&&!(m==M&&/^(band_thin|crown|city_fine)$/.test(b)),clip:false}],{env:'end',ground:false,cam:{eye:[0,R-330,-800],at:[0,R,0],fov:47}}),l)};
if(on('sky_and_fists')){const cells=[[title(3800,'CELOPHANE - HER FACE IN THE CRACKED SKY, HER FIST, AND WHERE IT COMES FROM','THE HOLE GROWS EACH TIME SHE RETURNS. AS IN THE GAME, THE FACE IS HER MODEL, CUT OFF BY THE EDGES'),0,0]];let y=100;
 for(const[i,q]of[['TODAY',M,.52],['FORM 2, A',get('a2'),.62],['FORM 2, B',get('b2'),.62],['FORM 3, A',get('a3'),.74],['FORM 3, B',get('b3'),.74]].entries())cells.push([sky(...q),i*760,y]);y+=770;
 const d=[0,-.5,-.87],pal=[0,-.87,.5],H=(l,m,sub)=>label(draw(760,480,[{m,clip:false},{m:P,at:[-62,-42,10],yaw:150,clip:false}],{env:'end',ground:false,lit:.6,cam:{eye:[-105,-6,-150],at:[-12,2,0],fov:36}}),l,sub);
 for(const[i,q]of[['TODAY, AN OPEN HAND',F.fist('today',{dir:d,palm:pal,shut:.12})],['UNTIL 66 %, THE SAME HAND SHUT',F.fist('today',{dir:d,palm:pal})],['FORM 2',F.fist('night',{dir:d,palm:pal})],['FORM 3',F.fist('light',{dir:d,palm:pal})]].entries())cells.push([H(...q),i*760,y]);
 {const f=F.fist('light',{dir:d,palm:pal});cells.push([label(draw(760,480,[{m:f,clip:false,only:b=>b!='x'},{m:P,at:[-62,-42,10],yaw:150,clip:false}],{env:'ink',ground:false,cam:{eye:[-105,-6,-150],at:[-12,2,0],fov:36}}),'OUTLINE'),4*760,y])}y+=490;
 const at=[0,122,70],arms=[F.fist('today',{len:25}),F.fist('night',{len:25}),F.fist('light',{len:25})];
 for(const[j,[k,l,sub]]of[['slip','1 - THE SLIP','SPACE CUT IN SLICES, EACH SHOWS ANOTHER PLACE'],['wound','2 - THE WOUND','THE FIRST MORNING OF THE STARS SHOWS THROUGH'],['held','3 - THE HELD BREATH','THE BLOW HAS HAPPENED, TIME HAS NOT CAUGHT UP']].entries()){
  const it=t=>[{quads:G.mark([0,0,-10],56,t)},{quads:G[k](at,t)},...(t==2?[{m:arms[j],k:1.5,at:[0,44,-4]}]:[])],pl={m:P,at:[-92,0,-60],yaw:180},HH=780;
  const c=(t,L,...r)=>label(draw(950,HH,[...it(t),pl],{env:'end',cam:{eye:[-140,74,-290],at:[-8,88,20],fov:52}}),L,...r);
  // as a player sees it who stands 12 blocks away, and one 40 blocks away
  const e=(dist,h)=>draw(950,h,it(1),{env:'end',cam:{eye:[60,26,-dist*B],at:[0,90,40],fov:70}}),far=label(e(12,HH/2-4),'0.4 S BEFORE, 12 BLOCKS AWAY'),ff=label(e(40,HH/2-4),'40 BLOCKS AWAY');
  cells.push([c(0,l,sub,'1.2 S BEFORE'),0,y],[c(1,'0.4 S BEFORE'),950,y],[c(2,'THE FIST'),1900,y],[far,2850,y],[ff,2850,y+HH/2+4]);y+=HH+10}
 compose(dir+'sky_and_fists.png',3800,y,cells)}

if(on('round2_form3')){const W=W0,H=H0,m=hands(),y=100+90+2*H,only=b=>/^(body|head|skull|face|nose|hand)/.test(b),a=F.veiled({plain:1}),b=F.third({plain:1}),k=H*.86/(tall(m)[1]*B);
 const two=(l,yaw,env)=>label(draw(W,H,[put(a,yaw,-150,{only}),put(b,yaw,150,{only})],{yaw,scale:k,base:H-50,pitch:4,env}),l,'LEFT FORM 2, RIGHT FORM 3. NO HAIR, RINGS, VEILS OR DISC'),n=get('new'),q=span([n],200);
 console.log('without free hands',n.count());
 compose(dir+'round2_form3.png',3600,y+H,[[title(3600,'CELOPHANE - ROUND 2, THE THIRD FORM','PLAYER 1.8 BLOCKS. ALL OF IT GLOWS BY AN EMISSIVE TEXTURE, NOTHING HERE IS A PARTICLE'),0,0],...sides(m,'HEAD AND RINGS OF 3A, BODY OF 3B',`WITH THE FOUR FREE HANDS. WITHOUT THEM ${n.count()} BOXES`,100),
  [two('THE BODY ALONE, FRONT',180,'ink'),0,y],[two('SIDE',270,'ink'),W,y],[two('THREE QUARTER',212,'ink'),2*W,y],[label(draw(W,H,[put(n,200,-(q[0]+q[1])/2)],{yaw:200,scale:k,base:H-50,pitch:4,env:'end'}),'WITHOUT THE FREE HANDS'),3*W,y]])}

if(on('last')||on('round2_giant')){const again=on('round2_giant');
 const stars=(u,v)=>{const k=.9+h2(Math.floor(u/5),Math.floor(v/5))*.2,s=h2(Math.floor(u/2.6),Math.floor(v/2.6)+9);return s>.9975?[190,180,230]:s>.994?[92,80,130]:[17*k,13*k,24*k]},env={env:'end',ground:false,sky:stars};
 /** Her at k times her size: from places in blocks to her own units. */
 const giant=(k,at,lean,make)=>{const R=euler([lean,0,0]),ab=[0,108*3*k,0],U=(w,t)=>{const p=sub(w.map(v=>v*B),mul(at,B)),q=add(mv(T(R),sub(p,ab)),ab);return[...mul(q,1/(3*k)),...(t?[t]:[])]},V=v=>mv(T(R),v),m=make(U,V);return{m,k,at:mul(at,B),turn:R,about:ab,clip:false}};
 const HAND={right:1,left:-1};
 const arm=(U,V,n,[E,H],f,p,shut,k=1.15,w=[6.4,7.6,6,7.6,4.6])=>{const s=HAND[n],S=[s*17,154,0];const e=U(E),h=U(H);return{U:[[...S,w[0]],[...lerp3(S,e,.5),w[1]],[...e,w[2]]],L:[[...e,w[2]],[...lerp3(e,h,.4),w[3]],[...h,w[4]]],n:5,f:V(f),p:V(p),curl:Array.isArray(shut)?shut:Array(5).fill(shut),k}};
 const lerp3=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),soft=[.1,.18,.26,.32,.15];
 const beside=(o={})=>giant(16,[0,-442,190],o.lean??-4,(U,V)=>(again?F.third:F.galaxy)({hair:9,disc:again?1:62,bare:again,tilt:[10,0,-6],turn:[o.look??-16,0,0],free:o.free??[],arms:{right:arm(U,V,'right',...(o.right??[[[92,40,120],[76,36,62]],[-.1,-.1,-1],[0,-1,0],soft])),left:arm(U,V,'left',...(o.left??[[[-92,40,120],[-76,36,62]],[.1,-.1,-1],[0,-1,0],soft]))}}));
 const above=()=>giant(9,[0,-152,142],-52,(U,V)=>F.galaxy({hair:9,disc:70,tilt:[0,0,0],turn:[4,0,0],free:[],arms:{right:arm(U,V,'right',[[104,70,70],[98,12,20]],[-.1,-.8,-.55],[-.9,-.2,0],soft),left:arm(U,V,'left',[[-104,70,70],[-98,12,20]],[.1,-.8,-.55],[.9,-.2,0],soft)}}));
 const around=()=>giant(30,[0,-940,330],-2,(U,V)=>F.galaxy({hair:9,disc:1,turn:[-12,0,0],free:[{n:'right',at:U([112,50,96]),f:V([-.25,.35,-.9]),p:V([-.8,-.55,0]),curl:soft,k:.8},{n:'left',at:U([-112,50,96]),f:V([.25,.35,-.9]),p:V([.8,-.55,0]),curl:soft,k:.8}],arms:{}}));
 const wide={quads:(()=>{const c=F.spiral(1,2,2.5)('up',2,2),R=250*B;return[{both:true,n:[0,1,0],p:[[R,-58*B,R],[-R,-58*B,R],[-R,-58*B,-R],[R,-58*B,-R]],col:(u,v)=>{const q=Math.floor;const s=F.spiral(210,2,2.5)('up',420,420)((q(u*420)+.5),(q(v*420)+.5));return s[3]<0?null:[s[0],s[1],s[2],1]}}]})(),clip:false};
 const land={quads:G.island(),clip:false,lit:.66},A=beside(),O=above(),C=around(),sheets=[['1 - BESIDE THE ISLAND',[A],'16 TIMES HER SIZE. HEAD, SHOULDERS, BOTH ARMS'],['2 - OVER THE ISLAND',[O],'9 TIMES HER SIZE. SHE BENDS OVER IT, HANDS ON THE RIM'],['3 - ROUND THE ISLAND',[C,wide],'30 TIMES HER SIZE. A FACE LIKE A RISING MOON, TWO FREE HANDS, HER DISC']];
 const lie=beside({lean:-24,look:4,right:[[[70,6,104],[62,4,-48]],[-.02,-.03,-1],[-1,0,0],1,1.35,[6,6.8,5.8,7,5]]}),up=beside({lean:-4,look:-12,right:[[[104,70,130],[70,112,72]],[-.1,.5,-.85],[-1,-.1,0],1,1.35,[6,6.8,5.8,7,5]]});
 const some=(x,z,yaw=180)=>({m:P,at:[x*B,(G.height(x,z)??0)*B,z*B],yaw,clip:false,lit:.66});
 if(on('last')){const cells=[[title(3800,'CELOPHANE - THE LAST FORM AT TRUE SIZE','THE MAIN ISLAND IS 200 BLOCKS WIDE. ITS TOWERS END AT Y 76 TO 103, 13 TO 40 BLOCKS OVER THE GROUND. SHE IS DRAWN IN THE THIRD FORM, B'),0,0]];let y=100;const W=1260,G0=10;
 sheets.forEach(([l,g,s],i)=>{const c=label(draw(W,1080,[land,...g,{m:M,only:today,at:[0,0,-62*B],yaw:0,lit:.7},{m:P,at:[0,0,-75*B],clip:false}],{...env,yaw:270,pitch:2,scale:.15,base:[600,600,640][i],cx:910}),l,s);
  text(c,'SIDE VIEW. TODAY SHE IS THE SMALL FIGURE ON THE ISLAND',12,1050,3,[196,176,240]);cells.push([c,i*(W+G0),y]);
  cells.push([label(draw(W,760,[land,...g],{...env,cam:{eye:[0,3.2*B,8*B],at:[0,[66,84,92][i]*B,[178,44,300][i]*B],fov:70}}),'FROM A PLAYER AT THE MIDDLE',['LOOKING UP 20 DEGREES','LOOKING UP 50 DEGREES','LOOKING UP 14 DEGREES'][i]),i*(W+G0),y+1090])});y+=1090+770;
 // the fist
 cells.push([label(draw(1895,900,[land,lie,wide],{...env,cam:{eye:[165*B,125*B,-215*B],at:[8*B,22*B,34*B],fov:58}}),'THE FIST LIES ACROSS ONE SIDE','ABOUT 180 BLOCKS FROM ELBOW TO KNUCKLES, 20 HIGH'),0,y]);
 cells.push([label(draw(1895,900,[land,lie,wide,some(42,-38,90)],{...env,cam:{eye:[2*B,2.5*B,-74*B],at:[60*B,17*B,-34*B],fov:74}}),'FROM A PLAYER ABOUT 60 BLOCKS FROM THE FIST','ANOTHER PLAYER STANDS BESIDE THE WRIST'),1905,y]);y+=910;
 cells.push([label(draw(W,700,[land,up,wide,{quads:slam(),clip:false}],{...env,cam:{eye:[55*B,1.5*B,-62*B],at:[42*B,30*B,40*B],fov:88}}),'BEFORE IT FALLS, ABOUT 4 S','THE SIDE THAT WILL BREAK IS CRACKED IN GOLD'),0,y]);
 {const c=draw(W,700,[{...lie,only:b=>!/hand_left/.test(b)},some(47,-40,90),some(47,-10,90),some(47,20,90)],{...env,yaw:90,pitch:0,scale:.62,base:560,cx:W/2+120});const L=(h,s,col)=>{const Y=Math.round(560-(h+G.height(60,-20))*B*.62);for(let x=0;x<W;x++)if(x%12<8)for(let k=0;k<3;k++)c.b.set([...col,255],((Y+k)*W+x)*4);text(c,s,W-s.length*12-14,Y-22,3,col)};L(0,'GROUND',[150,150,120]);L(4.5,'REACH WITH A SWORD',[255,226,150]);label(c,'WHAT A PLAYER CAN HIT','LITTLE FINGER, HEEL OF THE HAND, WRIST, UNDERSIDE OF THE ARM');cells.push([c,W+G0,y])}
 cells.push([label(draw(W,700,[{quads:G.island({lost:(x,z)=>x>34+7*Math.sin(z/9)+4*Math.sin(z/3.7)}),clip:false,lit:.66},beside({lean:-6}),wide],{...env,cam:{eye:[165*B,125*B,-215*B],at:[8*B,22*B,34*B],fov:58}}),'AFTER THE FIRST BLOW','ONE SIDE IS GONE, THE SECOND FIST TAKES THE OTHER'),2*(W+G0),y]);y+=700;
 compose(dir+'last.png',3800,y,cells)}
 if(again){const n3=get('new'),W=1260,cells=[[title(3800,'CELOPHANE - ROUND 2, THE THIRD FORM FOLLOWED THROUGH','HER FACE IN THE CRACKED SKY, HER FIST, AND THE GIANT BESIDE THE ISLAND, 16 TIMES HER SIZE'),0,0]];let y=100;
  for(const[i,a]of[['TODAY',M,.52],['FORM 2',get('a2'),.62],['FORM 3',n3,.74]].entries())cells.push([sky(...a),i*770,y]);
  const F3=F.fist('light',{len:25}),F2=F.fist('night',{len:25}),F1=F.fist('today',{len:25});
  cells.push([label(draw(1480,760,[{m:F3,clip:false},{m:P,at:[-66,-46,10],yaw:150,clip:false}],{env:'end',ground:false,cam:{eye:[-96,64,-130],at:[-10,0,-4],fov:40}}),'THE FIST IN FORM 3, FROM ABOVE THE KNUCKLES'),2310,y]);y+=770;
  for(const[i,[l,f,eye,env]]of[['UNTIL 66 %',F1,[60,70,-110],'end'],['FORM 2',F2,[60,70,-110],'end'],['FORM 3, THE BACK',F3,[60,70,-110],'end'],['FROM THE FRONT, AS IT COMES',F3,[-30,-46,-140],'end'],['OUTLINE',F3,[-105,-6,-150],'ink']].entries())cells.push([label(draw(752,560,[{m:f,clip:false}],{env,ground:false,cam:{eye,at:[0,-2,-2],fov:36}}),l),i*762,y]);y+=570;
  const rim=z=>34+7*Math.sin(z/9)+4*Math.sin(z/3.7),rest={quads:G.island({lost:(x,z)=>x>rim(z)}),clip:false,lit:.66},fall={quads:G.falling(rim),clip:false,lit:1.05},HH=820,view=(items,cam,...l)=>label(draw(1895,HH,items,{...env,...cam}),...l),air={cam:{eye:[165*B,125*B,-215*B],at:[8*B,24*B,34*B],fov:52}};
  cells.push([view([land,A,wide,{m:M,only:today,at:[0,0,-62*B],yaw:0,lit:.7}],{yaw:270,pitch:2,scale:.14,base:570,cx:1130},'BESIDE THE ISLAND, 16 TIMES HER SIZE','SIDE VIEW. TODAY SHE IS THE SMALL FIGURE ON THE ISLAND. MY SUGGESTION, NOT DECIDED, HER DISC OF STARS LIES UNDER IT'),0,y]);
  cells.push([view([land,A,wide],{cam:{eye:[0,3.2*B,8*B],at:[0,66*B,178*B],fov:66}},'FROM A PLAYER AT THE MIDDLE','LOOKING UP 20 DEGREES'),1905,y]);y+=HH+10;
  cells.push([view([land,lie,wide],air,'THE FIST LIES ACROSS ONE SIDE'),0,y]);
  cells.push([view([land,lie,wide,some(42,-38,90)],{cam:{eye:[2*B,2.5*B,-74*B],at:[60*B,20*B,-34*B],fov:70}},'FROM A PLAYER ABOUT 60 BLOCKS FROM THE FIST','ANOTHER PLAYER STANDS BESIDE THE WRIST'),1905,y]);y+=HH+10;
  cells.push([view([rest,fall,lie,wide],{cam:{eye:[30*B,105*B,-175*B],at:[34*B,14*B,20*B],fov:58}},'THE SIDE BREAKS','THE TOWER FALLS WITH THE GROUND IT STOOD ON'),0,y]);
  cells.push([view([rest,fall,lie,wide,some(24,-4,90)],{cam:{eye:[4*B,5*B,-22*B],at:[46*B,9*B,6*B],fov:74}},'FROM A PLAYER ON THE SIDE THAT HOLDS'),1905,y]);y+=HH;
  compose(dir+'round2_giant.png',3800,y,cells)}
 /** The side that will break, marked on the ground. */
 function slam(){const q=[],s=3;for(let x=33;x<110;x+=s)for(let z=-105;z<105;z+=s){const h=G.height(x+1.5,z+1.5);if(h==null||x+1.5<34+7*Math.sin(z/9)+4*Math.sin(z/3.7))continue;q.push({both:true,n:[0,1,0],p:[[x+s,z+s],[x,z+s],[x,z],[x+s,z]].map(([a,b])=>[a*B,h*B+2,b*B]),col:(u,v)=>{const X=x+s-u*s,Z=z+s-v*s,e=X-(34+7*Math.sin(Z/9)+4*Math.sin(Z/3.7)),a=Math.sin(X*.31+Math.sin(Z*.21)*2),b=Math.sin(Z*.27+Math.sin(X*.23)*2.4);return e<1.6?[255,250,255,1]:Math.abs(a)<.09||Math.abs(b)<.08?[255,226,150,1]:null}})}return q}}

// The Wound as chosen: its four steps near and from 40 blocks, its three sizes, and the one that lies in the ground.
if(on('round2_wound')){const cells=[[title(3800,'CELOPHANE - ROUND 2, THE WOUND','THE GOLD IS THE FIRST MORNING OF THE STARS. THE RING ON THE GROUND SHUTS UNTIL THE FIST FALLS'),0,0]];let y=100;const W=950,G4=W;
 const F2=F.fist('night',{len:25}),F3=F.fist('light',{len:44,dir:[.04,.985,-.16],palm:[0,-.16,-.985]}),O3=F.fist('light',{len:44,shut:.42,dir:[.04,.985,-.16],palm:[0,-.16,-.985]});
 const when=['1.2 S BEFORE','0.4 S BEFORE','THE FIST','0.6 S AFTER'],what=['A FLASH, AND A TEAR 12 BLOCKS LONG','IT STANDS OPEN, THE RING IS HALF SHUT','THE RING IS SHUT','IT CLOSES IN GOLD EMBERS, THEN NOTHING IS LEFT'],at=[0,150,70];
 const one=(t,p=[0,0,0],k=1,m=F2)=>[{quads:G.strike(add(p,[0,0,-10]),64*k,t,{k})},{quads:G.tear(add(p,mul(at,k)),t,{k})},...(t==2?[{m,k:1.7*k,at:add(p,[0,50*k,-4])}]:[])];
 for(const t of[0,1,2,3])cells.push([label(draw(W,820,[...one(t),{m:P,at:[-112,0,-60],yaw:180}],{env:'end',cam:{eye:[-150,74,-330],at:[-6,112,20],fov:52}}),`${t+1} - ${when[t]}`,what[t]),t*G4,y]);y+=830;
 for(const t of[0,1,2,3])cells.push([label(draw(W,534,one(t),{env:'end',cam:{eye:[60,26,-40*B],at:[0,110,40],fov:70}}),'FROM 40 BLOCKS AWAY, WHOLE SCREEN'),t*G4,y]);y+=544;
 // three sizes
 const w3=1260,h3=900;cells.push([label(draw(w3,h3,[...one(2),{m:P,at:[-112,0,-60],yaw:180}],{env:'end',cam:{eye:[-90,28,-420],at:[0,150,40],fov:66}}),'A NORMAL FIST','THE WOUND 12 BLOCKS LONG, THE RING 8 WIDE'),0,y]);
 {const spots=[[-330,-60,1.5,2],[-140,130,1.9,2],[260,-20,1.6,1],[480,330,1.9,2],[-560,330,1.8,1],[90,560,2,0],[-260,620,2,2]],R=800,SK=.19*R/16*1.24,m=get('a2'),hp=m.bones.find(b=>b.name=='head').pivot,cy=1750,cz=1500;
  const it=[{quads:G.brokenSky(R,{open:.62,z:cz,y:cy}).map(q=>({...q,p:q.p.map(v=>v[2]>cz+9?[v[0],Math.max(v[1],1000),v[2]]:v)})),clip:false},{m,k:SK,at:[-hp[0]*SK,cy-(hp[1]+30)*SK,cz+R*.54-hp[2]*SK],only:b=>HEADS.test(b),clip:false}];
  for(const[x,z,k,t]of spots){const h=[250,300,330,300,350,380,340][spots.findIndex(q=>q[0]==x)];it.push({quads:G.strike([x,0,z-40],64*k*.8,t,{k})},{quads:G.tear([x,h,z+90],t,{k,V:[.24+(x>0?-.5:0),1,0],seed:Math.abs(x)})});if(t==2)it.push({m:F2,k:1.7*k,at:[x,h-150*k*.62,z+20]})}
  it.push({m:P,at:[-150,0,-330],yaw:180},{m:P,at:[90,0,-380],yaw:200});cells.push([label(draw(w3,h3,it,{env:'end',cam:{eye:[-20,40,-760],at:[0,500,300],fov:84}}),'THE BARRAGE OUT OF THE SKY AT 66 %','1.5 TO 2 TIMES AS LARGE, SEVERAL AT ONCE, EACH AT ITS OWN STEP'),w3+10,y])}
 const flat=(t,p,k=1.5)=>[{quads:G.strike([p[0],0,p[2]],76*k,Math.min(t,3),{k:1.3,curtain:t!=3})},{quads:G.tear([p[0],1.6,p[2]],Math.min(t,3),{U:[1,0,.1],V:[.35,0,1],k,seed:p[0]+3}).map(q=>({...q,p:q.p.map(v=>[v[0],1.6+Math.min(3,Math.max(0,v[1]-1.6)*.1),v[2]])}))}];
 const up=(p,m,k=2.6,h=235)=>({m,k,at:[p[0],h,p[2]]});
 {const it=[];for(const[x,z,m]of[[0,60,O3],[-330,260,F3],[350,330,O3],[60,640,F3]])it.push(...flat(2,[x,0,z]),up([x,0,z],m));it.push({m:P,at:[-130,0,-90],yaw:180},{m:P,at:[170,0,40],yaw:90});cells.push([label(draw(w3,h3,it,{env:'end',cam:{eye:[-170,150,-560],at:[10,130,150],fov:66}}),'THE HANDS OUT OF THE GROUND AT 33 %','THE WOUND LIES FLAT IN THE GROUND, 18 BLOCKS LONG'),2*(w3+10),y])}y+=h3+10;
 for(const[i,[l,s,t,m]]of[['1 - THE GROUND TEARS','1.2 S BEFORE',0],['2 - IT STANDS OPEN','0.4 S BEFORE',1],['3 - THE FIST PUNCHES UP','',2,F3],['4 - IT OPENS AND CASTS DOOM','10 HITS BRING IT DOWN',2,O3]].entries())cells.push([label(draw(W,640,[...flat(t,[0,0,40]),...(m?[up([0,0,40],m)]:[]),{m:P,at:[-150,0,-70],yaw:180}],{env:'end',cam:{eye:[-240,130,-560],at:[0,185,40],fov:60}}),l,s),i*G4,y]);y+=640;
 compose(dir+'round2_wound.png',3800,y,cells)}
