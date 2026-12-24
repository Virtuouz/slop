// Draws ../tier_outlines.png: a sketch of the outline of every family at every tier, at true sizes
// beside a player. It plans the shapes, so that no two families end up alike. Not game art.
import fs from'node:fs';import{png}from'./lib.mjs';
const CELL=[190,200],PX=24,PAD=70,GROUND=CELL[1]-14; // PX: pixels to a block
const TIERS=['leather','gold','iron','diamond','netherite','nether_star'];
const W=PAD+CELL[0]*6,H=CELL[1]*7;
const img=new Uint8ClampedArray(W*H*4);
for(let i=0;i<W*H;i++){const y=Math.floor(i/W),x=i%W,shade=(Math.floor(y/CELL[1])+Math.floor((x-PAD)/CELL[0]))&1?172:184;img.set([shade,shade+3,shade+10,255],i*4)}
const dot=(x,y,c=[22,20,26])=>{x|=0;y|=0;if(x>=0&&y>=0&&x<W&&y<H)img.set([...c,255],(y*W+x)*4)};
// Shapes are in blocks: x from the middle, y up from the ground.
let ox=0,oy=0,color;
const poly=pts=>{const p=pts.map(([x,y])=>[ox+x*PX,oy-y*PX]),ys=p.map(q=>q[1]);for(let y=Math.floor(Math.min(...ys));y<=Math.max(...ys);y++){const xs=[];p.forEach((a,i)=>{const b=p[(i+1)%p.length];if((a[1]>y+.5)!=(b[1]>y+.5))xs.push(a[0]+(y+.5-a[1])*(b[0]-a[0])/(b[1]-a[1]))});xs.sort((a,b)=>a-b);for(let i=0;i+1<xs.length;i+=2)for(let x=Math.round(xs[i]);x<Math.round(xs[i+1]);x++)dot(x,y,color)}};
const box=(x,y,w,h,lean=0)=>poly([[x-w/2,y],[x+w/2,y],[x+w/2+lean,y+h],[x-w/2+lean,y+h]]);
const line=(x1,y1,x2,y2,t)=>{const a=Math.atan2(y2-y1,x2-x1),dx=-Math.sin(a)*t/2,dy=Math.cos(a)*t/2;poly([[x1+dx,y1+dy],[x2+dx,y2+dy],[x2-dx,y2-dy],[x1-dx,y1-dy]])};
const disc=(x,y,r,sq=1)=>poly([...Array(24)].map((_,i)=>[x+Math.cos(i/24*2*Math.PI)*r,y+Math.sin(i/24*2*Math.PI)*r*sq]));
const pale=(x,y,r=.05)=>{const was=color;color=[222,214,190];disc(x,y,Math.max(r,1.3/PX));color=was};

// Each family draws itself h blocks tall, at tier t from 0 to 5.
const FAMILIES={
 // low to the ground, legs splayed, the head hung forward, chimneys on the back
 creeper(t,h){const k=h/(t<4?1:t==4?1.02:1.1);if(t<4){for(const s of[-1,1])box(s*.16*k,0,.2*k,.36*k);box(0,.32*k,.34*k,.78*k,.04*k);box(.06*k,1.1*k,.55*k,.5*k);
   if(t>=1)line(-.14*k,1*k,-.36*k,1.3*k,.1*k);if(t>=2){box(.28*k,.78*k,.34*k,.42*k,.1*k);box(.1*k,.93*k,.1*k,.08*k)}if(t>=3){for(const[x,y]of[[-.34,1.66],[-.16,1.8],[-.46,1.42]])line(-.1*k,.95*k,x*k,y*k,.11*k);for(const s of[-1,1])box(s*.32*k,0,.22*k,.42*k)}}
  else{for(const s of[-1,1]){line(s*.22*k,.45*k,s*.52*k,0,.19*k)}disc(-.05*k,.62*k,.42*k,.8);box(.3*k,.28*k,.5*k,.36*k);box(.3*k,.12*k,.42*k,.12*k);for(const[x,y]of t==4?[[-.38,1.12],[-.14,1.2],[.08,1.1]]:[[-.5,1.0],[-.34,1.14],[-.16,1.06],[.02,1.18],[.2,1.04],[.34,.98]])line(x*k*.7,.8*k,x*k,y*k,.1*k);if(t==5)disc(-.14*k,.86*k,.36*k,.62)}
  pale((t<4?.02:.2)*h/1.1,(t<4?1.36*h:.52*h/1.1),.045);pale((t<4?.2:.4)*h/1.1,(t<4?1.36*h:.52*h/1.1),.045)},
 // a slab: the gravestone on a bent back, one heavy arm on the ground
 zombie(t,h){const k=h/(t<4?1.95:t==4?2.1:2.2);if(t<5){const bend=[0,.05,.22,.2,.5][t];for(const s of[-1,1])box(s*.14*k,0,.2*k,(t<4?.75:.55)*k);box(bend*.5*k,.7*k,.5*k,.75*k,bend*k);disc((bend*1.4+.12)*k,1.55*k-bend*.5*k,.22*k);
   const sw=[.18,.2,.34,.34,.5][t];line((bend+.25)*k,1.35*k,(bend+.42)*k,.6*k,sw*.7*k);disc((bend+.44)*k,.55*k,sw*.5*k);
   const g=[[.3,.45],[.34,.5],[.55,.95],[.8,1.15],[1,1.25]][t];box((-.28+bend*.3)*k,(1-bend*.2)*k,g[0]*k,g[1]*k,-.1*k);
   if(t>=3){box(-.65*k,1.2*k,.18*k,.8*k,-.25*k);box(.02*k,1.3*k,.14*k,.6*k,.16*k)}if(t==4)box((bend+.35)*k,0,.3*k,.5*k);pale((bend*1.4+.22)*k,1.56*k-bend*.5*k)}
  else{disc(0,.95*k,.95*k,.75);box(0,0,1.7*k,.9*k,0);for(const[x,y,l]of[[-.62,1.5,-.2],[-.3,1.66,-.05],[.45,1.5,.22]]){line(x*k,y*k*.9,(x+l)*k,(y+.55)*k,.09*k);line((x+l-.17)*k,(y+.36)*k,(x+l+.2)*k,(y+.38)*k,.09*k)}box(.06*k,1.6*k,.4*k,.5*k);disc(.06*k,2.1*k,.2*k);color=[176,180,190];box(.5*k,.55*k,.42*k,.5*k);color=[22,20,26];disc(.5*k,.8*k,.16*k);pale(.45*k,.83*k);pale(.57*k,.83*k)}},
 // upright and thin: a long neck, antlers that widen with each tier, a mantle
 skeleton(t,h){const k=h/(t<3?2.5:t==3?2.6:t==4?2.8:3);for(const s of[-1,1]){if(t>=3){line(s*.12*k,1.05*k,s*.28*k,.55*k,.09*k);line(s*.28*k,.55*k,s*.16*k,0,.07*k)}else box(s*.11*k,0,.09*k,.95*k)}
  box(0,.95*k,.3*k,.66*k);line(0,1.55*k,.05*k,(t>=2?1.98:1.86)*k,.08*k);const hy=(t>=2?2.05:1.94)*k;if(t==3)box(.14*k,hy-.3*k,.26*k,.4*k,-.1*k);else box(.05*k,hy-.14*k,(t==5?.5:.27)*k,(t==5?.46:.28)*k);
  const a=[.38,.42,.5,.78,.95,1.25][t];for(const s of[-1,1]){line(.05*k,hy+.1*k,s*a*.7*k,hy+a*.45*k,.06*k);line(s*a*.7*k,hy+a*.45*k,s*a*k,hy+a*.3*k,.05*k);line(s*a*.45*k,hy+a*.32*k,s*a*.4*k,hy+a*.68*k,.045*k);if(t>=3)line(s*a*.8*k,hy+a*.4*k,s*a*.85*k,hy+a*.1*k,.035*k)}
  if(t==1)poly([[-.2*k,hy+.15*k],[.24*k,hy+.15*k],[.2*k,hy-.35*k],[-.16*k,hy-.3*k]]);
  if(t!=3)poly([[-.16*k,1.6*k],[.16*k,1.6*k],[(t>=4?.6:.3)*k,(t>=4?0:.6)*k],[-(t>=4?.6:.3)*k,(t>=4?0:.6)*k]]);
  for(const s of[-1,1])line(s*.17*k,1.55*k,s*(t>=2?.42:.34)*k,.85*k,.07*k);if(t>=2)for(const s of[-1,1])line(s*.12*k,1.25*k,-s*.14*k,1.12*k,.05*k);
  color=[96,92,100];line(-.45*k,.35*k,-.45*k,1.85*k,.025*k);color=[22,20,26];pale(0,hy+.02*k);pale(.13*k,hy+.02*k)},
 // wide and flat: the mask held up in front, legs like fingers
 spider(t,h){const wide=[1.4,1.55,1.9,2.6,3.6,5.9][t],w=wide/2,k=h;const n=t<4?3:4;
  disc(-.12*w,.55*k,.4*w,.72*k/(.4*w)*.6);for(let i=0;i<n;i++)for(const s of[-1,1]){const reach=w*(1-i*.17),knee=k*(t>=2&&i==0?1.05:.82-i*.04);line(s*.12*w,.45*k,s*reach*.66,knee,.07*w);line(s*reach*.66,knee,s*reach,0,.05*w)}
  const m=t>=4?.36:.3;color=[222,214,190];disc(.04*w,.5*k,m*k*.5,1.2);color=[22,20,26];for(const s of[-1,1])disc(.04*w+s*m*k*.17,.56*k,m*k*.08);
  if(t>=2){for(let i=0;i<t-1;i++)line((-.45+i*.28)*w,.7*k,(-.45+i*.28)*w,.22*k,.025*w),disc((-.45+i*.28)*w,.2*k,.07*w,1.7)}
  if(t>=3){color=[222,214,190];for(const[x,y]of[[-.22,.6],[.28,.7],[.26,.38],[-.2,.34],[-.36,.55],[.46,.55]].slice(0,t==3?3:t==4?4:6))disc(x*w,y*k,.1*k,1.2);color=[22,20,26]}
  if(t==4)poly([[-.2*w,.95*k],[.24*w,.95*k],[.4*w,.1*k],[.22*w,.55*k],[-.16*w,.6*k],[-.36*w,.1*k]]);if(t==5){color=[96,40,44];disc(.04*w,.5*k,.17*k);color=[22,20,26]}},
 // a tall narrow tear: arms to the ground, edges that fray
 enderman(t,h){const k=h/(t<5?2.9:3);if(t<5){for(const s of[-1,1])line(s*.1*k,1.55*k,s*(t==4?.26:.12)*k,0,.09*k);const bend=t==4?.2:0;box(bend*.4*k,1.45*k,.34*k,.82*k,bend*k);box(bend*1.3*k+(t==4?.08*k:0),(t==4?2.2:2.3)*k,(t==3?.26:.34)*k,(t==3?.55:.46)*k);
   const reach=[.95,.9,.12,.1,.05][t];for(const s of[-1,1]){line(s*.18*k+bend*k,2.2*k,s*.3*k+bend*k,1.5*k,.08*k);line(s*.3*k+bend*k,1.5*k,s*.4*k,reach*k,.065*k)}
   if(t>=1)for(const s of[-1,1])poly([[s*.14*k+bend*k,2.25*k],[s*(t==2?.66:.44)*k,(t==2?1.6:1.05)*k],[s*.12*k,1.5*k]]);
   if(t==2){color=[176,180,190];disc(.02*k,1.8*k,.09*k);color=[22,20,26]}if(t==3){color=[108,104,118];box(-.56*k,.3*k,.26*k,1.9*k,.06*k);disc(-.5*k,2.4*k,.16*k);color=[22,20,26]}
   if(t==4){color=[176,180,190];disc(.06*k,1.9*k,.14*k);color=[22,20,26];pale(.06*k,1.9*k,.08*k)}
   if(t==1||t==2){pale(.0,2.55*k,.03*k);pale(.11*k,2.55*k,.03*k)}else if(t!=4)line(.0,2.38*k,.02*k,2.72*k,.025*k)}
  else{poly([[0,3*k],[.34*k,2.62*k],[.3*k,2.3*k],[.62*k,1.9*k],[.5*k,.7*k],[.72*k,0],[.34*k,.3*k],[.16*k,0],[-.06*k,.34*k],[-.34*k,0],[-.4*k,.4*k],[-.7*k,.05*k],[-.5*k,.9*k],[-.6*k,1.9*k],[-.28*k,2.32*k],[-.32*k,2.64*k]]);for(const[x,y]of[[-.66,2.7],[-.4,3.0],[.42,2.98],[.68,2.66]])poly([[x*k,(y+.2)*k],[(x+.05)*k,y*k],[x*k,(y-.12)*k],[(x-.06)*k,y*k]]);for(const[x,y]of[[-.2,1.9],[.18,1.4],[-.05,.95],[.3,2.05],[-.32,1.25],[.05,2.5],[.24,.7]])pale(x*k,y*k,.02*k)}},
 // a cone with a crooked hood, a staff and lantern; in the end a grove
 witch(t,h){const k=h/(t<3?2.5:2.6);if(t<4){const hunch=t>=2?.22:0,wd=[.7,.66,.8,.7][t];poly([[-wd/2*k,0],[wd/2*k,0],[.18*k+hunch*k*.5,1.45*k],[-.2*k+hunch*k*.5,1.45*k]]);if(t>=2)disc(-.14*k,1.3*k,(t==2?.34:.3)*k);const x=hunch*k;disc(x,1.6*k,.22*k);poly([[x-.3*k,1.72*k],[x+.3*k,1.72*k],[x-.02*k,2.1*k],[x-.36*k,2.42*k],[x-.12*k,1.98*k]]);
    if(t>=2)for(const s of[-1,1])line(x,1.86*k,x+s*.36*k,2.2*k,.05*k);line(x+.5*k,0,x+.42*k,2.2*k,.055*k);box(x+.42*k,1.85*k,.18*k,.24*k);pale(x+.42*k,1.97*k,.06*k);
    if(t>=2)for(const c of[-.3,.0]){line(c*k,1.15*k,c*k,.72*k,.015*k);box(c*k,.56*k,.1*k,.18*k)}
    if(t==3){line(-.1*k,1.4*k,-.52*k,2.5*k,.13*k);line(-.36*k,2.05*k,-.7*k,2.2*k,.07*k);line(-.3*k,0,-.8*k,.03*k,.1*k);line(-.2*k,.25*k,-.62*k,0,.08*k)}pale(x+.02*k,1.62*k);pale(x+.14*k,1.62*k)}
  else{const roots=t==4?.62:.95;for(const x of[-1,-.55,.5,1])line(x*.1*k,.75*k,x*roots*k*.8,0,.13*k);poly([[-.34*k,.55*k],[.34*k,.55*k],[.14*k,1.7*k],[-.16*k,1.7*k]]);disc(0,1.82*k,.2*k);
   const branch=(x1,y1,x2,y2,w)=>{line(x1*k,y1*k,x2*k,y2*k,w*k);line(x2*k,y2*k,(x2+(x2-x1)*.35)*k,(y2+.02)*k,w*.55*k);line(x2*k,y2*k,x2*k,(y2+.26)*k,w*.5*k)};
   branch(-.05,1.7,-.6,2.15,.1);branch(.05,1.75,.55,2.2,.1);branch(0,1.95,-.15,2.34,.08);for(const x of[-.62,-.4,.42,.66])line(x*k,2.1*k,x*k,(1.55+Math.abs(x)*.2)*k,.015*k),box(x*k,(1.42+Math.abs(x)*.2)*k,.09*k,.13*k);
   if(t==5){for(const x of[-1.05,.98]){line(x*k,0,x*.82*k,1.7*k,.17*k);branch(x*.82,1.7,x*1.05,2.08,.08);branch(x*.82,1.45,x*.45,1.9,.06)}for(const[x,y]of[[-.9,1.6],[-.5,2.3],[.3,2.4],[.8,1.8],[1.05,1.2],[-.95,.9]])pale(x*k,y*k,.028*k)}pale(-.06*k,1.82*k);pale(.07*k,1.82*k)}},
 // a symmetrical figure in vestments under a ring; in the end an altar of steps
 evoker(t,h){const k=h/(t<4?2.45:2.6);if(t<5){const wd=[.66,.66,.66,.86,1.1][t];poly([[-wd/2*k,0],[wd/2*k,0],[.22*k,1.5*k],[-.22*k,1.5*k]]);disc(0,(t==3?1.55:1.68)*k,.2*k);const hy=[2.16,2.0,2.14,1.94,2.14][t]*k,r=[.24,.24,.3,.36,.46][t]*k;
    for(let i=0;i<24;i++){if(t==4&&i>2&&i<6)continue;const a=i/24*2*Math.PI,b=(i+1)/24*2*Math.PI,sq=t>=4?1:.4;line(Math.cos(a)*r,hy+Math.sin(a)*r*sq,Math.cos(b)*r,hy+Math.sin(b)*r*sq,.05*k);if(t>=2&&i%3==0)line(Math.cos(a)*r,hy+Math.sin(a)*r*sq,Math.cos(a)*r*1.35,hy+Math.sin(a)*r*sq*1.35,.035*k)}
    if(t==2)for(const s of[-1,1]){line(s*.2*k,1.4*k,s*.7*k,1.75*k,.11*k);line(s*.7*k,1.75*k,s*.72*k,2.35*k,.03*k)}else for(const s of[-1,1])line(s*.2*k,1.4*k,s*.16*k,.95*k,.12*k);
    box(0,.82*k,(t>=3?.56:.3)*k,.24*k);if(t>=3)for(const s of[-1,1])for(const y of t==3?[1.15]:[1.32,1.05,.8]){line(s*.2*k,1.35*k,s*.55*k,y*k,.07*k);disc(s*.57*k,y*k,.06*k)}pale(-.07*k,(t==3?1.55:1.68)*k,.03*k);pale(.07*k,(t==3?1.55:1.68)*k,.03*k)}
  else{for(const[y,w]of[[0,2],[.3,1.6],[.6,1.2],[.9,.8]])box(0,y*k,w*k,.3*k);disc(0,1.82*k,.52*k,1.1);for(const x of[-.92,-.72,.72,.92]){line(x*k,.3*k,x*k,(.95+(1-Math.abs(x))*.8)*k,.08*k);pale(x*k,(1.02+(1-Math.abs(x))*.8)*k,.04*k)}for(const s of[-1,1]){line(s*.62*k,.9*k,s*.34*k,1.45*k,.14*k);line(s*.36*k,2.3*k,s*.9*k,.9*k,.02*k)}box(0,2.36*k,.14*k,.22*k);color=[222,214,190];for(const s of[-1,1])line(s*.26*k,1.9*k,s*.08*k,1.9*k,.035*k);color=[22,20,26]}}
};
const HEIGHTS={creeper:[1.7,1.87,2.12,2.55,3.7,6],zombie:[1.95,2.15,2.44,2.93,4.3,6.6],skeleton:[2,2.19,2.49,2.99,4.4,6.8],spider:[.9,.99,1.17,1.44,2.3,3.8],enderman:[2.9,3.05,3.33,3.77,5.2,7.5],witch:[1.95,2.15,2.44,2.83,4.1,6.2],evoker:[1.95,2.15,2.44,2.83,4.1,6.2]};
Object.entries(FAMILIES).forEach(([name,draw],row)=>{
 // Heights are those of the hitbox; horns, hoods and halos reach a little over it.
 TIERS.forEach((_,t)=>{ox=PAD+CELL[0]*t+CELL[0]/2;oy=CELL[1]*row+GROUND;color=[22,20,26];const h=HEIGHTS[name][t];draw(t,name=='spider'?h:h*.93)});
 ox=PAD/2;oy=CELL[1]*row+GROUND;color=[86,110,150];for(const s of[-1,1])box(s*.12,0,.2,.72);box(0,.72,.5,.7);box(0,1.42,.46,.46);for(const s of[-1,1])box(s*.34,.72,.14,.7);
 for(let x=0;x<W;x++)dot(x,oy,[90,88,96]);
});
fs.writeFileSync('../tier_outlines.png',png(W,H,img));
