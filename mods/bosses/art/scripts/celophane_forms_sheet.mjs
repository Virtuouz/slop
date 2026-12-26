// The sheets for #392: node celophane_forms_sheet.mjs <dir> [overview form2 form3 sky_and_fists last]. Pictures only.
import{draw,still,span,text,label,compose,title,block}from'./celophane_draw.mjs';
import*as F from'./celophane_forms.mjs';import*as G from'./celophane_fissures.mjs';
import{player,add,sub,mul,mv,euler,T,h2}from'./celophane_lib.mjs';
const dir=process.argv[2]+'/',want=process.argv.slice(3),on=n=>!want.length||want.includes(n),P=player(),B=16;
// she as she is today, standing idle
const M=F.M;M.still=M.sample('idle',1);const today=b=>!/^(extra_|mote|pool)/.test(b);
const D={a2:['A - THE VEIL',F.veiled,'HER GOWN LEAVES HER AS LIGHT, UNDER IT IS THE NIGHT'],b2:['B - THE VESSEL',F.vessel,'HER OUTSIDE HAS BURST, THE LIGHT STANDS IN BROKEN GLASS'],a3:['A - THE ORRERY',F.orrery,'A FIGURE IN LENGTHS THAT NO LONGER TOUCH, RINGS HOLD IT TOGETHER'],b3:['B - THE GALAXY',F.galaxy,'THE GOWN IS A DISC OF STARS, HER HANDS HAVE LEFT HER']},had={},get=n=>had[n]??=D[n][1]();
const tall=m=>{let a=1e9,b=-1e9;for(const q of still(m))for(const p of q.p){a=Math.min(a,p[1]);b=Math.max(b,p[1])}return[(a/B).toFixed(1),(b/B).toFixed(1)]};
const across=(yaw,p)=>Math.cos(yaw*Math.PI/180)*p[0]+Math.sin(yaw*Math.PI/180)*p[2];
/** At x on the picture, whatever side it is seen from. */
const put=(m,yaw,x,o={})=>({m,at:[Math.cos(yaw*Math.PI/180)*x,0,Math.sin(yaw*Math.PI/180)*x],...o});

if(on('overview')){const cols=[['TODAY',M,{only:today}],['PLAYER',P,{}],...['a2','b2','a3','b3'].map(n=>[(n[1]=='2'?'2':'3')+n[0].toUpperCase(),get(n),{}])],W=3560,H=920,s=1.03,gap=60;
 const row=(name,yaw,env)=>{const it=[],mids=[];let x=0;for(const[l,m,o]of cols){const q=l=='TODAY'?[-255,255]:span([m],yaw);it.push([m,x-q[0],o]);mids.push([l,x+(q[1]-q[0])/2]);x+=q[1]-q[0]+gap}
  const tot=x-gap,k=Math.min(s,(W-40)/tot),c=draw(W,H,it.map(([m,x,o])=>put(m,yaw,x-tot/2,o)),{yaw,pitch:4,scale:k,base:H-66,env});for(const[l,x]of mids)text(c,l,W/2+(x-tot/2)*k-l.length*10,H-44,5);return label(c,name)};
 compose(dir+'overview.png',W,100+4*H+30,[[title(W,'CELOPHANE - WHAT SHE BECOMES','ONE SCALE. TODAY 40 BLOCKS TO THE CROWN, PLAYER 1.8. FORM 2 FROM 66 %, FORM 3 FROM 33 %'),0,0],...[['FRONT',180,'day'],['THREE QUARTER, THE END AT NIGHT',212,'end'],['OUTLINE, FRONT',180,'ink'],['OUTLINE, THREE QUARTER',212,'ink']].map((r,i)=>[row(...r),0,100+i*(H+10)])])}

for(const n of[2,3])if(on('form'+n)){const W=900,H=914,cells=[[title(3600,`CELOPHANE - ${n==2?'SECOND FORM, FROM 66 %':'THIRD FORM, FROM 33 %'}, TWO DIRECTIONS`,'PLAYER 1.8 BLOCKS. ALL OF IT GLOWS BY AN EMISSIVE TEXTURE, NOTHING HERE IS A PARTICLE'),0,0]];
 for(const[i,d]of['a','b'].entries()){const m=get(d+n),y=100+i*(100+H*2),[,name,sub]=[0,D[d+n][0],D[d+n][2]],[lo,hi]=tall(m);console.log(d+n,m.count(),'boxes, texture rows',m.used,'from',lo,'to',hi);
  const sc=H*.86/(hi*B),head=[m.bones.find(b=>b.name=='head').pivot[0]+(m.still.head.p[0]||0),181*3,-14];
  const v=(l,yaw,o={})=>{const q=span([m],yaw),k=Math.min(sc,(W-40)/(q[1]-q[0]+40)),mid=(q[0]+q[1])/2;return label(draw(W,H,[put(m,yaw,-mid),put(P,yaw,q[0]-mid-8)],{yaw,scale:k,base:H-50,pitch:4,...o}),l)};
  const near=(l,eye,o={},w=W/2)=>label(draw(w,H,[{m}],{env:'end',ground:false,cam:{eye:add(head,eye),at:head,fov:48},...o}),l);
  const eyes=(l,h,dist,x=0,o={})=>label(draw(W,h,[{m},{m:P,at:[x*B+40,0,-dist*B*.55],yaw:180}],{env:'end',cam:{eye:[x*B,26,-dist*B],at:[0,Math.min(+hi*B*.5,o.look??999),0],fov:70}}),l);
  const pair=(a,b)=>{const c=draw(W,H,[],{env:'end',ground:false});for(const[p,x,y]of[[a,0,0],[b,b.w<W?W/2:0,b.w<W?0:H-b.h]])for(let j=0;j<p.h;j++)c.b.set(p.b.subarray(j*p.w*4,(j+1)*p.w*4),((y+j)*W+x)*4);return c};
  cells.push([title(3600,name,`${sub}. ${m.count()} BOXES, ${hi} BLOCKS TO THE TOP, HANGS ${lo} ABOVE THE GROUND`,70+20),0,y],
   ...[['FRONT',180],['SIDE',270],['BACK',0],['THREE QUARTER',212]].map(([l,a],j)=>[v(l,a),j*W,y+90]),
   [pair(near('FACE',[14,-6,-165]),near('FROM THE SIDE',[-125,-20,-112])),0,y+90+H],
   [label(draw(W,H,[{m},{m:P,at:[150,0,-190],yaw:150}],{env:'end',cam:{eye:[-250,30,-430],at:[10,345,0],fov:63}}),'FLOATING, FROM CLOSE BELOW'),W,y+90+H],
   [v('NIGHT IN THE END',200,{env:'end'}),W*2,y+90+H],[pair(eyes('30 BLOCKS AWAY, WHOLE SCREEN',H/2-4,30,6),eyes('80 BLOCKS AWAY, WHOLE SCREEN',H/2-4,80,10)),W*3,y+90+H])}
 compose(dir+'form'+n+'.png',3600,90+2*(100+H*2)+10,cells)}

const HEADS=/^(head|skull|heart|face_|eye_|nose|lids|crack_line|muzzle)/;
if(on('sky_and_fists')){const cells=[[title(3800,'CELOPHANE - HER FACE IN THE CRACKED SKY, HER FIST, AND WHERE IT COMES FROM','THE HOLE GROWS EACH TIME SHE RETURNS. AS IN THE GAME, THE FACE IS HER MODEL, CUT OFF BY THE EDGES'),0,0]];let y=100;
 const sky=(l,m,open,only)=>{const R=400,K=.19*R/16*1.24,p=m.bones.find(b=>b.name=='head').pivot,a=[-p[0]*K,R-(p[1]+30)*K,-p[2]*K+215],heads=b=>HEADS.test(b)||/^(rays|hair|band_thin|crown|city_fine)/.test(b);
  return label(draw(760,760,[{quads:G.brokenSky(R,{open,z:0,y:R})},{m,k:K,at:a,only:b=>today(b)&&(only||heads)(b)&&!(m==M&&/^(band_thin|crown|city_fine)$/.test(b)),clip:false}],{env:'end',ground:false,cam:{eye:[0,R-330,-800],at:[0,R,0],fov:47}}),l)};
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

if(on('last')){
 const stars=(u,v)=>{const k=.9+h2(Math.floor(u/5),Math.floor(v/5))*.2,s=h2(Math.floor(u/2.6),Math.floor(v/2.6)+9);return s>.9975?[190,180,230]:s>.994?[92,80,130]:[17*k,13*k,24*k]},env={env:'end',ground:false,sky:stars};
 /** Her at k times her size: from places in blocks to her own units. */
 const giant=(k,at,lean,make)=>{const R=euler([lean,0,0]),ab=[0,108*3*k,0],U=(w,t)=>{const p=sub(w.map(v=>v*B),mul(at,B)),q=add(mv(T(R),sub(p,ab)),ab);return[...mul(q,1/(3*k)),...(t?[t]:[])]},V=v=>mv(T(R),v),m=make(U,V);return{m,k,at:mul(at,B),turn:R,about:ab,clip:false}};
 const HAND={right:1,left:-1};
 const arm=(U,V,n,[E,H],f,p,shut,k=1.15,w=[6.4,7.6,6,7.6,4.6])=>{const s=HAND[n],S=[s*17,154,0];const e=U(E),h=U(H);return{U:[[...S,w[0]],[...lerp3(S,e,.5),w[1]],[...e,w[2]]],L:[[...e,w[2]],[...lerp3(e,h,.4),w[3]],[...h,w[4]]],n:5,f:V(f),p:V(p),curl:Array.isArray(shut)?shut:Array(5).fill(shut),k}};
 const lerp3=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),soft=[.1,.18,.26,.32,.15];
 const beside=(o={})=>giant(16,[0,-442,190],o.lean??-4,(U,V)=>F.galaxy({hair:9,disc:62,tilt:[10,0,-6],turn:[o.look??-16,0,0],free:o.free??[],arms:{right:arm(U,V,'right',...(o.right??[[[92,40,120],[76,36,62]],[-.1,-.1,-1],[0,-1,0],soft])),left:arm(U,V,'left',...(o.left??[[[-92,40,120],[-76,36,62]],[.1,-.1,-1],[0,-1,0],soft]))}}));
 const above=()=>giant(9,[0,-152,142],-52,(U,V)=>F.galaxy({hair:9,disc:70,tilt:[0,0,0],turn:[4,0,0],free:[],arms:{right:arm(U,V,'right',[[104,70,70],[98,12,20]],[-.1,-.8,-.55],[-.9,-.2,0],soft),left:arm(U,V,'left',[[-104,70,70],[-98,12,20]],[.1,-.8,-.55],[.9,-.2,0],soft)}}));
 const around=()=>giant(30,[0,-940,330],-2,(U,V)=>F.galaxy({hair:9,disc:1,turn:[-12,0,0],free:[{n:'right',at:U([112,50,96]),f:V([-.25,.35,-.9]),p:V([-.8,-.55,0]),curl:soft,k:.8},{n:'left',at:U([-112,50,96]),f:V([.25,.35,-.9]),p:V([.8,-.55,0]),curl:soft,k:.8}],arms:{}}));
 const wide={quads:(()=>{const c=F.spiral(1,2,2.5)('up',2,2),R=250*B;return[{both:true,n:[0,1,0],p:[[R,-58*B,R],[-R,-58*B,R],[-R,-58*B,-R],[R,-58*B,-R]],col:(u,v)=>{const q=Math.floor;const s=F.spiral(210,2,2.5)('up',420,420)((q(u*420)+.5),(q(v*420)+.5));return s[3]<0?null:[s[0],s[1],s[2],1]}}]})(),clip:false};
 const land={quads:G.island(),clip:false,lit:.66},A=beside(),O=above(),C=around(),sheets=[['1 - BESIDE THE ISLAND',[A],'16 TIMES HER SIZE. HEAD, SHOULDERS, BOTH ARMS'],['2 - OVER THE ISLAND',[O],'9 TIMES HER SIZE. SHE BENDS OVER IT, HANDS ON THE RIM'],['3 - ROUND THE ISLAND',[C,wide],'30 TIMES HER SIZE. A FACE LIKE A RISING MOON, TWO FREE HANDS, HER DISC']];
 const cells=[[title(3800,'CELOPHANE - THE LAST FORM AT TRUE SIZE','THE MAIN ISLAND IS 200 BLOCKS WIDE. ITS TOWERS END AT Y 76 TO 103, 13 TO 40 BLOCKS OVER THE GROUND. SHE IS DRAWN IN THE THIRD FORM, B'),0,0]];let y=100;const W=1260,G0=10;
 sheets.forEach(([l,g,s],i)=>{const c=label(draw(W,1080,[land,...g,{m:M,only:today,at:[0,0,-62*B],yaw:0,lit:.7},{m:P,at:[0,0,-75*B],clip:false}],{...env,yaw:270,pitch:2,scale:.15,base:[600,600,640][i],cx:910}),l,s);
  text(c,'SIDE VIEW. TODAY SHE IS THE SMALL FIGURE ON THE ISLAND',12,1050,3,[196,176,240]);cells.push([c,i*(W+G0),y]);
  cells.push([label(draw(W,760,[land,...g],{...env,cam:{eye:[0,3.2*B,8*B],at:[0,[66,84,92][i]*B,[178,44,300][i]*B],fov:70}}),'FROM A PLAYER AT THE MIDDLE',['LOOKING UP 20 DEGREES','LOOKING UP 50 DEGREES','LOOKING UP 14 DEGREES'][i]),i*(W+G0),y+1090])});y+=1090+770;
 // the fist
 const lie=beside({lean:-24,look:4,right:[[[70,6,104],[62,4,-48]],[-.02,-.03,-1],[-1,0,0],1,1.35,[6,6.8,5.8,7,5]]}),up=beside({lean:-4,look:-12,right:[[[104,70,130],[70,112,72]],[-.1,.5,-.85],[-1,-.1,0],1,1.35,[6,6.8,5.8,7,5]]});
 const some=(x,z,yaw=180)=>({m:P,at:[x*B,(G.height(x,z)??0)*B,z*B],yaw,clip:false,lit:.66});
 cells.push([label(draw(1895,900,[land,lie,wide],{...env,cam:{eye:[165*B,125*B,-215*B],at:[8*B,22*B,34*B],fov:58}}),'THE FIST LIES ACROSS ONE SIDE','ABOUT 180 BLOCKS FROM ELBOW TO KNUCKLES, 20 HIGH'),0,y]);
 cells.push([label(draw(1895,900,[land,lie,wide,some(42,-38,90)],{...env,cam:{eye:[2*B,2.5*B,-74*B],at:[60*B,17*B,-34*B],fov:74}}),'FROM A PLAYER ABOUT 60 BLOCKS FROM THE FIST','ANOTHER PLAYER STANDS BESIDE THE WRIST'),1905,y]);y+=910;
 cells.push([label(draw(W,700,[land,up,wide,{quads:slam(),clip:false}],{...env,cam:{eye:[55*B,1.5*B,-62*B],at:[42*B,30*B,40*B],fov:88}}),'BEFORE IT FALLS, ABOUT 4 S','THE SIDE THAT WILL BREAK IS CRACKED IN GOLD'),0,y]);
 {const c=draw(W,700,[{...lie,only:b=>!/hand_left/.test(b)},some(47,-40,90),some(47,-10,90),some(47,20,90)],{...env,yaw:90,pitch:0,scale:.62,base:560,cx:W/2+120});const L=(h,s,col)=>{const Y=Math.round(560-(h+G.height(60,-20))*B*.62);for(let x=0;x<W;x++)if(x%12<8)for(let k=0;k<3;k++)c.b.set([...col,255],((Y+k)*W+x)*4);text(c,s,W-s.length*12-14,Y-22,3,col)};L(0,'GROUND',[150,150,120]);L(4.5,'REACH WITH A SWORD',[255,226,150]);label(c,'WHAT A PLAYER CAN HIT','LITTLE FINGER, HEEL OF THE HAND, WRIST, UNDERSIDE OF THE ARM');cells.push([c,W+G0,y])}
 cells.push([label(draw(W,700,[{quads:G.island({lost:(x,z)=>x>34+7*Math.sin(z/9)+4*Math.sin(z/3.7)}),clip:false,lit:.66},beside({lean:-6}),wide],{...env,cam:{eye:[165*B,125*B,-215*B],at:[8*B,22*B,34*B],fov:58}}),'AFTER THE FIRST BLOW','ONE SIDE IS GONE, THE SECOND FIST TAKES THE OTHER'),2*(W+G0),y]);y+=700;
 compose(dir+'last.png',3800,y,cells);
 /** The side that will break, marked on the ground. */
 function slam(){const q=[],s=3;for(let x=33;x<110;x+=s)for(let z=-105;z<105;z+=s){const h=G.height(x+1.5,z+1.5);if(h==null||x+1.5<34+7*Math.sin(z/9)+4*Math.sin(z/3.7))continue;q.push({both:true,n:[0,1,0],p:[[x+s,z+s],[x,z+s],[x,z],[x+s,z]].map(([a,b])=>[a*B,h*B+2,b*B]),col:(u,v)=>{const X=x+s-u*s,Z=z+s-v*s,e=X-(34+7*Math.sin(Z/9)+4*Math.sin(Z/3.7)),a=Math.sin(X*.31+Math.sin(Z*.21)*2),b=Math.sin(Z*.27+Math.sin(X*.23)*2.4);return e<1.6?[255,250,255,1]:Math.abs(a)<.09||Math.abs(b)<.08?[255,226,150,1]:null}})}return q}}
