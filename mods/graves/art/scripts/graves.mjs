// Three ideas for what marks a grave (#510). Each is a function of a state and a time and gives the quads to draw.
//   rest: calm   restless: near the end   pop: the items fall   save: somebody takes it away
// All three speak the same language: what pops goes grey and FALLS, what is saved turns gold and RISES or closes.
import{Fig,hash,noise,cl,sh,mix,place,playerModel,PK}from'./lib.mjs';
const fl=Math.floor,TAU=Math.PI*2,sm=(a,b,v)=>{const t=cl((v-a)/(b-a));return t*t*(3-2*t)};
const picture=(w,h,fn)=>{const d=new Uint8ClampedArray(w*h*4),g=new Float32Array(w*h);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const c=fn(x,y);if(!c)continue;d.set([c[0],c[1],c[2],255*(c[3]??1)],(y*w+x)*4);g[y*w+x]=c[4]??1}return{w,h,d,g}};
/** A standing picture that always turns to the viewer (seen from -Z), its lower middle at x, y, z. */
const stand=(tex,x,y,z,w,h,o={})=>({p:[[x+w/2,y+h,z],[x-w/2,y+h,z],[x-w/2,y,z],[x+w/2,y,z]],tex,...o});
const flat=(tex,r,y=.35,o={})=>({p:[[r,y,r],[-r,y,r],[-r,y,-r],[r,y,-r]],tex,back:4000,...o});
const ICE=[244,248,232],PALE=[196,218,192],COLD=[108,144,128],DEEP=[36,52,50],INK=[13,14,18],GOLD=[255,214,120],AMBER=[214,140,52],ASH=[118,116,114];
const HALO=picture(32,32,(x,y)=>{const d=Math.hypot(x-15.5,y-15.5)/16,k=fl(cl(1-d)*6)/6;return k?[255,255,255,k*k]:null});
const tint=(tex,c)=>({...tex,d:tex.d.map((v,i)=>i%4<3?c[i%4]:v)});
const halo=(x,y,z,r,c,a)=>stand(tint(HALO,c),x,y-r,z,r*2,r*2,{add:true,a});
const DOT=c=>picture(1,1,()=>c);
const speck=(x,y,z,s,c)=>stand(DOT(c),x,y-s/2,z,s,s);
// ---------------------------------------------------------------- what lay in the grave, own small pictures
const ICON={b:[70,214,206],B:[36,140,144],w:[176,244,238],h:[96,68,44],H:[64,44,30],i:[190,190,196],I:[122,122,132],g:[222,178,78],k:[36,34,40],r:[150,54,48]};
const icon=rows=>picture(rows[0].length,rows.length,(x,y)=>{const c=ICON[rows[y][x]];return c&&[...c,1,.25]});
const THINGS=[['.........bw','........bwB','.......bwB.','......bwB..','.....bwB...','.B..bwB....','.BBbwB.....','..BBB......','..hBBB.....','.hH..B.....','HH.........'],
 ['..iiiii..','.iwiiiiI.','iwiiiiiiI','iiiiiiiiI','iikkkkkiI','ik.....kI','ik.....kI','i.......I'],['...hh...','..h..h..','.hHHHHh.','hhhhhhhH','hhggghhH','hhgkghhH','hhhhhhHH','.HHHHHH.'],
 ['ii...ii','iiiiiiI','.iwiiI.','.iiiiI.','.iiiiI.','.iIiII.','.iiiII.'],['..ggg..','.gwggg.','.gkkkg.','.grrrg.','.gkkkg.','..ggg..']].map(icon);
/** The items a time after they were let go at height y0: they drop, hop once and lie there. */
function spill(t,y0=20){const out=[];THINGS.forEach((tex,i)=>{const at=t-i*.05;if(at<0)return;const a=i/5*TAU+.5,G=150;let y=y0+20*at-G*at*at/2,land=(20+Math.sqrt(400+2*G*y0))/G;if(at>land){const u=at-land;y=Math.max(0,24*u-G*u*u/2);if(u>.35)y=1+Math.sin(u*2.4+i)*.7}const s=Math.min(1,at*1.6),x=Math.cos(a)*15*s,z=Math.sin(a)*7*s-4;out.push(stand(tex,x,y+1,z,tex.w*.72,tex.h*.72))});return out}
/** Grey flakes that fall out of a shape. */
const flakes=(t,n,top,wide,col=ASH)=>[...Array(n)].flatMap((_,i)=>{const at=t-hash(i,1)*.35;if(at<0||at>1.5)return[];const y=top*(.25+.75*hash(i,2))-at*at*46-at*4,x=(hash(i,3)*2-1)*wide*(1+at*.5)+Math.sin(at*5+i)*1.4;return[speck(x,Math.max(.5,y),(hash(i,4)-.5)*wide,1+fl(hash(i,5)*2),[...sh(col,.6+hash(i,6)*.6),cl(1.6-at*1.1),.25])]});

// ================================================================ 1  the flame that burns the wrong way up
/** Three tongues that hang from one round head and end in points below: [side, where the point is, width, own time]. */
const TONGUES=[[0,3,5.6,0],[-4.6,13,3.6,2.1],[4.4,10.5,3.9,4.4],[-2,8,3,1.2]];
const POUR=(t,s)=>{const R=s.restless,up=s.flip;return picture(30,40,(x,Yp)=>{let Y=39-Yp;if(up)Y=36-Y;        // Y: height above the ground, in pixels; saved, it stands the right way up
 Y-=s.lift;const run=t*(10+R*16);let v=-9;
 for(const[i,[side,tip,wd,own]]of TONGUES.entries()){const beat=Math.sin(t*(2.3+R*7)+own),cut=R&&noise(t*5,i*9)>.62?7:0,low=tip+beat*(1.6+R*2.4)+cut+s.short,top=33.5-Math.abs(side)*.75-R*2.5;if(Y<low||Y>top)continue;
  const k=(Y-low)/(top-low),w=(k<.68?wd*(.12+.88*Math.pow(k/.68,1.25)):wd*Math.sqrt(Math.max(0,1-((k-.68)/.32)**2)))*(1-s.thin),down=1-k;
  const c=14.5+side*(.45+.75*down)+Math.sin(Y*.27+run*.32+own)*down*(1.5+R*2.6)+(noise(Y*.14,t*(1.4+R*5),i)-.5)*down*(2.5+R*8);v=Math.max(v,1-Math.abs(x-c)/Math.max(.45,w))}
 if(v<-1)return null;v+=(noise(x*.38,(Y+run)*.3,2)-.5)*.8;const G=(a,b)=>mix(a,b,s.gold);
 if(v>.78)return[...G(ICE,[255,248,214]),.97,1];if(v>.46)return[...G(PALE,GOLD),.93,1];if(v>.22)return[...G(COLD,AMBER),.9,.75];if(v>.02)return[...G(DEEP,[96,48,22]),.86,.25];return v>-.3?[...INK,.5,0]:null})};
/** The soot under it, with a few cold sparks that crawl outward. */
const SOOT=(t,s)=>picture(36,36,(x,y)=>{const a=Math.atan2(y-17.5,x-17.5),d=Math.hypot(x-17.5,y-17.5),r=s.r*(.7+.5*noise(Math.cos(a)*2.4+4,Math.sin(a)*2.4+4));if(d>r)return null;const arm=noise(a*4+20,d*.12,5),k=((d*.5-t*(1.6+s.restless*4)+fl(arm*9))%6+6)%6;
 if(arm>.63&&k<1)return[...mix(d<r*.6?PALE:COLD,GOLD,s.gold),.95,1];return[...INK,(.62-.4*d/r)*(noise(x*.6,y*.6)>.35?1:.6),0]});
export function flame(state,t,u=0){const trans=[],s={restless:0,thin:0,gold:0,short:0,flip:0,r:13,lift:0};let show=true;
 if(state=='restless')s.restless=1;
 if(state=='pop'){s.restless=1;if(u<.3)s.thin=-.45*sm(0,.3,u);else{const k=(u-.3)/.16;s.thin=cl(k)*.9;s.short=k*9;show=k<1;s.r=13+3*cl(k)}}
 if(state=='save'){s.flip=u>.14;s.gold=sm(0,.2,u);s.lift=0;s.thin=s.flip?sm(.45,.95,u)*.92:sm(0,.14,u)*.7;s.r=13*(1-sm(.1,.6,u));show=u<.97}
 const fly=state=='save'?sm(.4,1,u)*30:0;
 if(s.r>1)trans.push(flat(SOOT(t,s),18));
 if(show)trans.push(stand(POUR(t,s),0,.4+fly,0,30,40));
 const glow=state=='pop'?cl(1-(u-.3)*4):state=='save'?cl((1-u)*3):1,flick=state=='restless'?.55+.75*noise(t*11,1):1+.08*Math.sin(t*2);
 if(glow>0)trans.push(halo(0,22+fly,1,22,mix(PALE,GOLD,s.gold),.3*glow*flick));
 // drops of fire that let go of the edge, and smoke that sinks and creeps away over the ground
 const n=state=='restless'?14:state=='rest'?6:0;for(let i=0;i<n;i++){const L=state=='restless'?.7:1.5,k=(t/L+hash(i,8))%1,c=fl(t/L+hash(i,8)),x=(hash(i,c,1)*2-1)*(n>6?10:6.5),y=(8+hash(i,c,2)*18)*(1-k*k);trans.push(speck(x*(1+k*.3),y+.6,hash(i,c,3)*6-4,k<.6?1.5:1,[...(k<.4?ICE:k<.75?PALE:COLD),1]))}
 if(state!='pop'&&state!='save')for(let i=0;i<9;i++){const k=(t*.22+i/9)%1,a=hash(i,fl(t*.22+i/9),5)*TAU;trans.push(speck(Math.cos(a)*(8+k*18),1.2+k*2.5,Math.sin(a)*(5+k*9),2+k*2,[...INK,.42*Math.sin(k*Math.PI),0]))}
 if(state=='pop'){const T=u*2;if(T>.6){trans.push(...spill(T-.6,24),...flakes(T-.6,30,32,9))}}
 if(state=='save')for(let i=0;i<9;i++){const k=u*1.5-hash(i,2)*.5;if(k>0&&k<1)trans.push(speck((hash(i,1)*2-1)*8*(1-k),4+k*44+hash(i,3)*8,-3,1.5,[...mix([255,246,206],AMBER,k),1]))}
 return{solids:[],trans}}

// ================================================================ 2  the one who waits: the dead player, kneeling
function ghostModel(){const m=playerModel(),B=n=>m.bones.find(b=>b.name==n);for(const s of['r','l']){const leg=B('leg_'+s),c=leg.cubes[0],x=c.from[0];   // the legs get knees and the arms elbows; the skin stays where it was
  const cut=(c,up)=>({...c,from:[c.from[0],up?c.from[1]+6:c.from[1],c.from[2]],size:[4,6,4],uv:[c.uv[0],c.uv[1]+(up?0:6)],pivot:[...c.pivot]});leg.cubes=[cut(c,1)];m.bones.push({name:'shin_'+s,parent:'leg_'+s,pivot:[x+2,6,2],rotation:[0,0,0],cubes:[cut(c,0)]});
  const arm=B('arm_'+s),a=arm.cubes[0];arm.cubes=[cut(a,1)];m.bones.push({name:'fore_'+s,parent:'arm_'+s,pivot:[a.from[0]+2,18,2],rotation:[0,0,0],cubes:[cut(a,0)]})}
 const h=B('head').cubes[0],[X,Y]=[h.uv[0]+8,h.uv[1]+8];m.look={X,Y,was:m.tex.slice()};return m}
const G=ghostModel();
/** no: how far its face is gone, 0 to 1. */
const faceless=(m,no)=>{const{X,Y,was}=m.look;m.tex.set(was);for(let y=0;y<8;y++)for(let x=0;x<8;x++){const d=Math.hypot(x-3.5,(y-4.4)*.86);if(d<no*3.9)m.tex.set([...(d<no*3.2?[0,0,0]:[90,100,100]),255],((Y+y)*m.tw+X+x)*4)}};
const mixP=(a,b,k)=>Object.fromEntries([...new Set([...Object.keys(a),...Object.keys(b)])].map(n=>[n,{r:mix(a[n]?.r||[0,0,0],b[n]?.r||[0,0,0],k),p:mix(a[n]?.p||[0,0,0],b[n]?.p||[0,0,0],k)}]));
const KNEEL={root:{p:[0,-5.6,0]},leg_r:{r:[86,0,-5]},leg_l:{r:[86,0,5]},shin_r:{r:[-86,0,0]},shin_l:{r:[-86,0,0]},body:{r:[-14,0,0]},arm_r:{r:[24,0,-4]},arm_l:{r:[24,0,4]},fore_r:{r:[62,0,-22]},fore_l:{r:[62,0,22]},head:{r:[-44,0,0]}};
const UP={...KNEEL,body:{r:[4,0,0]},head:{r:[6,0,0]},arm_r:{r:[30,0,4]},arm_l:{r:[30,0,-4]},fore_r:{r:[40,0,-10]},fore_l:{r:[40,0,10]}};
const STAND={root:{p:[0,3,0]},head:{r:[14,0,0]},arm_r:{r:[8,0,5]},arm_l:{r:[158,0,8]},fore_l:{r:[6,0,0]}};
const WISP=(t,i,gold,dark)=>picture(5,22,(x,y)=>{const c=2+Math.sin(y*.45+t*2.6+i*2)*1.5*(1-y/26),v=1-Math.abs(x-c)/(.4+y*.045)-(noise(y*.35+t*3,i*5)>.62?1:0),k=cl(y/22+.12);return v>0?dark&&!gold?[...INK,.62*k,0]:[...mix(mix(ICE,GOLD,gold),COLD,1-k),.8*k,.9]:null});
export function spirit(state,t,u=0){const trans=[],R=state=='restless'||state=='pop'?1:0;let pose=mixP(KNEEL,{},0),no=0,gold=0,a=.86,dis=0,sink=0,yaw=24;
 const br=Math.sin(t*1.3);pose.body.r[0]+=br*1.2;pose.head.r[0]+=br*1.6;
 if(state=='restless'){const k=1;pose=mixP(KNEEL,UP,k);no=1;const j=fl(t*12);pose.head.r[2]+=noise(t*1.4,2)>.52?(hash(j,1)-.5)*20:0;pose.head.r[1]+=(noise(t*.9,3)-.5)*50;pose.body.r[2]+=(noise(t*4,4)-.5)*10;pose.arm_r.r[0]+=Math.sin(t*11)*9;pose.arm_l.r[0]+=Math.sin(t*11+2)*9;a=.62+.34*noise(t*10,6)}
 if(state=='pop'){pose=mixP(UP,KNEEL,sm(.05,.3,u));no=1;dis=sm(.18,.62,u);sink=sm(.2,.65,u)*9;pose.body.r[0]-=sm(.1,.5,u)*34}
 if(state=='save'){gold=sm(.05,.35,u);pose=mixP(KNEEL,STAND,sm(.16,.52,u));dis=0;a=.7;yaw=24-20*sm(.2,.5,u)}
 pose.root.p[1]-=sink;faceless(G,no);G.pose=pose;const lift=state=='save'?sm(.5,1,u)*22:0,fade=state=='save'?sm(.55,.95,u):0;
 const own=G.tex.slice(),ghost=place(G.quads().map(q=>({...q,T:{...q.T,d:own}})),[0,lift+.2,3],yaw,PK);G.pose=null;
 const tone=(c,P)=>{const l=(c[0]*.4+c[1]*.45+c[2]*.15)/255,b=mix([26,40,44],[232,246,234],l<.02?-.35:cl(l*2-.02));return [b[0]*(1+.12*gold),b[1]*(1-.08*gold),b[2]*(1-.42*gold)]};
 const alpha=P=>{const y=P[1]-lift,low=cl((y+1)/7)*.6+.4,cell=hash(fl(P[0]*1.07),fl(P[1]*1.07),fl(P[2]*1.07));if(dis&&cell<dis*1.25-y*.006)return 0;if(fade&&cell<fade*1.7-y*.022)return 0;return a*(state=='save'?low:cl(low+.1))};
 // cold smoke that leaves its back and shoulders, always upward
 const vis=state=='pop'?1-dis:1-fade;if(vis>.05)for(let i=0;i<5;i++)trans.push(stand(WISP(t*(1+R*2.2),i,gold,i%2),[-7,-3,1,5,8][i],lift+[13,20,22,19,12][i],6+i%2*2,4.4,20*(R?1.3:1)*(.8+.3*hash(i,2)),{a:vis*.85}));
 // the small light it keeps in its hands
 if(state!='pop'||u<.3){const f=R?1:0,c=mix(ICE,GOLD,gold),q=state=='save'?sm(.18,.52,u):0,[X,,Zz]=place([{p:[[-5.5*q,0,-8.2+q*4.5]],n:[0,0,1]}],[0,0,3],yaw)[0].p[0],Y=lift+(R?5.5:8.4)+q*28,r=(f?.35+noise(t*13,2)*.9:1+.1*Math.sin(t*3)),L=picture(7,9,(x,y)=>{const Yy=8-y,w=Yy<3?1.1+Yy*.5:(9-Yy)*.42,d=Math.abs(x-3-Math.sin(Yy*.9+t*7)*.35*Yy*.3)/w;return d<.55?[...mix([255,255,255],[255,248,216],gold),1]:d<1.15?[...c,.9]:null});
  trans.push(stand(L,X,Y,Zz-1.5,3.7*r,4.8*r),halo(X,Y+2,Zz-2,10,c,.3*r))}
 trans.push(halo(0,14+lift,8,21,mix(COLD,GOLD,gold),.26*vis));
 if(state=='pop'){const T=u*2;if(T>.42)trans.push(...flakes(T-.42,36,20,9,[176,190,196]));if(T>.62)trans.push(...spill(T-.62,12))}
 if(state=='save')for(let i=0;i<14;i++){const k=u*1.7-.55-hash(i,2)*.6;if(k>0&&k<1)trans.push(speck((hash(i,1)*2-1)*8,6+hash(i,3)*22+k*30,-2,1.3,[...mix([255,246,206],AMBER,k),1]))}
 return{solids:[],ghosts:[{quads:ghost,tone,alpha}],trans}}

// ================================================================ 3  a grave that stands: the hole itself, and a light at its far end
const soil=(f,w,h,r)=>(x,y)=>{const n=r();let c=n>.96?[128,118,102]:sh([88,66,50],.72+n*.5);if(y==0&&f!='down')c=sh(c,1.25);if(f=='down')c=sh(c,.6);return[...c,0]};
const rootM=(f,w,h,r)=>(x,y)=>[...sh([176,162,138],(.72+r()*.3)*(x?1:1.15)*(.7+.3*y/h)),.34];
const RIM=[];{const L=[[-8.6,0],[-9.4,6],[-9.2,12],[-9.8,18],[-9,24],[-7.4,30],[-3.6,33.4],[1.4,34],[5.8,32.4],[8.8,28],[9.7,21],[9,15],[9.6,9],[8.8,3],[5.4,-.4],[0,-1],[-5,-.6]];L.forEach(([x,y],i)=>RIM.push({x,y:y+3.4,s:3.4+hash(i,3)*1.8,z:hash(i,4)*1.6,q:i}))}
const RM=(()=>{const m=new Fig('grave',256,256,9);m.bone('root',null,[0,0,0]);RIM.forEach(({x,y,s,z},i)=>{m.bone('rim'+i,'root',[x,y,0]);const n=2+i%2;for(let k=0;k<n;k++){const a=s*(k?.62:1);m.cube('rim'+i,[x-a/2+(hash(i,k,1)-.5)*3*!!k,y-a/2+(hash(i,k,2)-.5)*5*!!k,-1.6+z-k*.9],[a,a*1.1,3.2],soil,{rot:[hash(i,k,5)*20-10,hash(i,k,6)*24-12,hash(i,k,7)*50-25]})}});
 // roots that hang the wrong way: up out of the earth, as if down were in there
 [[-7,33,-1.6,9],[-3.4,36,1.6,11],[1.6,37,-1.2,13],[6,35,2.2,9],[-9.5,24,-4,5],[10,27,4.4,6]].forEach(([x,y,dx,l],i)=>{m.bone('root'+i,'root',[x,y,0]);let p=[x,y,-.4];for(let k=0;k<3;k++){const n=[p[0]+dx/3+(hash(i,k,8)-.5)*2.6,p[1]+l/3,p[2]+(hash(i,k,9)-.5)*2];m.limb('root'+i,p,n,1.5-k*.4,1.5-k*.4,rootM);p=n}});return m.pack()})();
const inside=(x,y)=>{const w=y<17?8.6+y*.03:y<28?9:9*Math.sqrt(Math.max(0,1-((y-28)/7.6)**2));return Math.abs(x)<=w};   // the outline of the hole, y from its foot
/** Looking down into it: walls of earth in steps, each farther in and darker, and a light. near 0 far away, 1 at the mouth. */
const SHAFT=(t,s)=>picture(40,72,(px,py)=>{const x=(px-19.5)/2,y=(71.5-py)/2,open=s.open;if(y<s.floor||Math.abs(x)>9.6*open||!inside(x/Math.max(.02,open),y))return null;
 const lx=s.lx,ly=s.ly,r=s.r,d=Math.hypot(x-lx,(y-ly)*.9);if(s.lamp>.02){const f=1+.1*Math.sin(t*9)+.1*noise(t*8,3);if(d<r*.5*f)return[...mix([255,255,250],[255,248,214],s.gold),1,1];if(d<r*.8*f)return[...mix(PALE,GOLD,s.gold),1,1];if(d<r*f+.3)return[...mix(COLD,AMBER,s.gold),1,1]}
 let k=0;for(let i=1;i<8;i++){const q=Math.pow(.76,i);const jx=(hash(i,1)-.5)*.8,X=(x/open-jx-(lx*(1-q)))/q,Y=(y-17)/q+17-(ly-17)*(1-q)/q+(noise(x*.6,i*3)-.5)*1.2/q;if(inside(X,Y)&&Math.abs(X)<9.2)k=i;else break}
 const n=hash(px,py,k),g=n>.95?1.7:.75+n*.4,base=sh([64,50,42],Math.pow(.62,k)*g),near=cl(1-d/(5+r*2.6))*s.lamp,c=mix(base,mix([132,160,142],[214,142,62],s.gold),fl(near*near*6+n*.8)/6*(k<7?.72:.3));return[...c,1,cl(.25+near)]});
const HAND=(()=>{const m=new Fig('hand',64,64,3);m.bone('root',null,[0,0,0]);const s=(f,w,h,r)=>(x,y)=>[...sh([196,186,172],(.72+r()*.24)*(f=='down'?.7:1)*(y%3?1:.88)),.18];m.cube('root',[-1.8,0,-1],[3.6,4,1.8],s);[-1.5,-.5,.5,1.5].forEach((x,i)=>{const l=[4.4,5.4,5.2,4][i];m.limb('root',[x,3.6,-.4],[x*1.25,3.6+l*.55,-1],.95,1,s);m.limb('root',[x*1.25,3.6+l*.55,-1],[x*1.35,3.2+l*.75,-3],.85,.9,s)});m.limb('root',[1.6,1,-.6],[3.6,3,-2],1,1,s);m.limb('root',[0,-7,2],[0,.5,0],2.2,1.8,s);return m.pack()})();
export function grave(state,t,u=0){const trans=[],solids=[],R=state=='restless'?1:0,s={open:1,floor:0,lamp:1,lx:Math.sin(t*.8)*.5,ly:16+Math.sin(t*1.1)*.4,r:1.6,gold:0},pose={};let hand=null;
 RIM.forEach((_,i)=>pose['rim'+i]={p:[0,Math.sin(t*.9+i*1.7)*.35,0],r:[0,0,Math.sin(t*.7+i)*2]});for(let i=0;i<6;i++)pose['root'+i]={r:[0,0,Math.sin(t*1.1+i*1.3)*6+Math.sin(t*2.3+i)*2]};
 if(R){const k=.5+.5*cl(u);s.r=2+k*1.9+Math.sin(t*7)*.3;s.lx=Math.sin(t*5.2)*2.6;s.ly=17+Math.abs(Math.sin(t*5.2))*2.2-1;RIM.forEach((_,i)=>{pose['rim'+i].p=[(noise(t*14,i)-.5)*1.5,(noise(t*14,i+40)-.5)*1.5,0];pose['rim'+i].r=[0,0,(noise(t*9,i+80)-.5)*22]});for(let i=0;i<6;i++)pose['root'+i].r=[0,0,Math.sin(t*9+i*2)*16]}
 let show=true;
 if(state=='pop'){s.r=3.9+sm(0,.2,u)*7;s.lamp=u<.24?1:cl(1-(u-.24)*14);const T=Math.max(0,u*2-.5);RIM.forEach((q,i)=>{const at=Math.max(0,T-hash(i,2)*.22),y=q.y-at*at*85;pose['rim'+i]={p:[(hash(i,5)-.5)*at*18,Math.max(1.4,y)-q.y,-at*hash(i,6)*9],r:[at*100*(hash(i,7)-.5)*(y>1.4),0,at*160*(hash(i,8)-.5)*(y>1.4)],s:cl(1.9-T*1.05,.001,1)}});for(let i=0;i<6;i++)pose['root'+i]={p:[0,-85*Math.max(0,T-.05)**2,0],s:cl(1-T*2.4,.001,1)};s.open=1;s.floor=0;if(T>.0){const k=sm(0,.4,T);s.open=1-k*.35;s.fall=k*36}if(T>.4)show=false;
  if(u>.22)trans.push(...spill(u*2-.44,20),...flakes(T,30,34,10,[104,84,66]))}
 if(state=='save'){s.gold=sm(0,.12,u);s.r=1.6+sm(0,.3,u)*1.7;s.ly=17;s.lx=0;const c=sm(.42,.84,u);s.open=1-c;s.lamp=1;RIM.forEach((q,i)=>pose['rim'+i]={p:[-q.x*c,0,0],s:cl(1-sm(.74,.96,u),.001,1)});for(let i=0;i<6;i++){const x=[-7,-3.4,1.6,6,-9.5,10][i];pose['root'+i]={p:[-x*c,-sm(.4,.8,u)*9,0],s:cl(1-sm(.6,.85,u),.001,1)}}
  hand=sm(.18,.36,u)*(1-sm(.62,.8,u));if(u>.95)show=false}
 if(show){let tx=SHAFT(t,s);if(s.fall)tx=picture(40,72,(x,y)=>{const Y=y-fl(s.fall*2)-fl(hash(x>>1,5)*8);if(Y<0)return null;const k=(Y*40+x)*4;return tx.d[k+3]?[tx.d[k],tx.d[k+1],tx.d[k+2],1,tx.g[Y*40+x]]:null});trans.push(stand(tx,0,3,.4,20,36))}
 if(!(state=='save'&&u>.97)){RM.pose=pose;solids.push(...RM.quads());RM.pose=null}
 if(hand>.02){const e=1-s.open,x=9.4*(1-e)+1;HAND.pose={root:{r:[0,-24,86],p:[x+7-hand*6.5,20,-1.6]}};solids.push(...HAND.quads().map(q=>q));HAND.pose=null}
 if(s.lamp>.05&&show)trans.push(halo(s.lx,s.ly+3,-1,14+s.r*3.2,mix(PALE,GOLD,s.gold),(.2+s.r*.024)*s.lamp*cl(s.open*2)));
 // crumbs of earth: at rest they lift off the ground into its edge, near the end they rain from it
 if(state=='rest'||R)for(let i=0;i<10;i++){const L=R?.6:2.6,k=(t/L+hash(i,8))%1,c=fl(t/L+hash(i,8)),side=hash(i,c,1)>.5?1:-1,x=side*(8+hash(i,c,2)*(R?2:6*(1-k))),y=R?(6+hash(i,c,3)*26)*(1-k*k):k*(10+hash(i,c,3)*20);trans.push(speck(x,y+.6,-2,1+(i%3==0),[...sh([112,86,64],.7+hash(i,c,4)*.6),R?1:cl(k*4),.1]))}
 return{solids,trans}}
export const GRAVES=[['THE FLAME',flame],['THE ONE WHO WAITS',spirit],['THE STANDING GRAVE',grave]];
/** Everything of one grave, moved to a place and turned to the viewer. */
export const put=(g,[x,y,z],yaw=0)=>({solids:place(g.solids,[x,y,z],yaw),trans:place(g.trans.map(q=>({...q,n:[0,0,1]})),[x,y,z],yaw),ghosts:(g.ghosts||[]).map(h=>({...h,quads:place(h.quads,[x,y,z],yaw),alpha:P=>{const c=Math.cos(yaw*Math.PI/180),s=Math.sin(yaw*Math.PI/180),X=P[0]-x,Z=P[2]-z;return h.alpha([c*X-s*Z,P[1]-y,s*X+c*Z])}}))});
