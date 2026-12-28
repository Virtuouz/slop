import{Tracer,Canvas,catcher,tr,rot,chain,OUT,NIGHT}from'../../../vigils/art/scripts/kit.mjs';import{player,armor,wings,wingPose}from'./people.mjs';import{ORDER,build}from'./packs.mjs';import{moor,DUSK}from'../../../vigils/art/scripts/world.mjs';
const T=new Tracer(),p=player(),C=catcher(),ink=[30,30,34],mid=[92,92,96],N=6,CW=440,W=N*CW+40,X=i=>20+i*CW;
const LAB={leather:['LEATHER','THE SATCHEL'],copper:['COPPER','THE BEDROLL'],iron:['IRON','THE BUNDLE'],steel:['STEEL','THE SHRINE'],diamond:['DIAMOND LEVEL','THE SHELL'],netherite:['NETHERITE LEVEL','THE COFFIN']};
const packs=Object.fromEntries(ORDER.map(n=>[n,build(n)]));
async function icon(m){const W=32,L=m.id=='pack_leather',cam=L?{eye:[4.2,12.6,300],to:[4.2,12.6,0],ortho:8}:{eye:[0,18.4,300],to:[0,18.4,0],ortho:16},q=m.quads().filter(q=>q.o[2]>1.9),r=await T.draw(W,W,cam,{quads:q,tex:[m.texture()],env:{zen:[255,0,255],sun:[-.5,.8,.9],aoR:5}},1);const k=[0,1,2].map(i=>r.d[i]),a=new Uint8Array(W*W),d=r.d.slice();for(let i=0;i<W*W;i++)a[i]=[0,1,2].some(c=>Math.abs(r.d[i*3+c]-k[c])>6)?1:0;const b=a.slice();for(let y=0;y<W;y++)for(let x=0;x<W;x++)if(!a[y*W+x]&&[[1,0],[-1,0],[0,1],[0,-1]].some(([u,v])=>x+u>=0&&x+u<W&&y+v>=0&&y+v<W&&a[(y+v)*W+x+u])){b[y*W+x]=1;d.set([22,18,20],(y*W+x)*3)}return{w:W,h:W,d,a:b}}
// ---- 1
if(!process.argv[2]||process.argv[2]=='1'){const c=new Canvas(W,2250);c.text('SIX PACKS: WHAT IS INSIDE GROWS WITH THEM',W/2,30,7);
 for(const[i,n]of ORDER.entries()){const m=packs[n],s=async(y,w,h,o,to,ey)=>{const M=rot([0,y,0]);const sx=Math.abs(y)<90?2:-2;return T.draw(w,h,{eye:[sx,ey,300],to:[sx,to,0],ortho:o},{quads:[C.q,...p.quads(M),...m.quads(M)],tex:[C.t,p.texture(),m.texture()]},3)};
  c.put(await s(i?26:20,CW,760,25,17.6,75),X(i),110);c.text(LAB[n][0],X(i)+CW/2,885,4).text(LAB[n][1],X(i)+CW/2,928,3,mid).text(`${i+1} ROW${i?'S':''}`,X(i)+CW/2,962,3,mid);
  c.put(await s(205,CW,560,21.5,17.6,75),X(i),1000);const z=4,S=32*z+4*z,sx=X(i)+CW/2-S/2-30,sy=1650;c.rect(sx,sy,S,S,[70,70,76]).rect(sx+z,sy+z,S-2*z,S-2*z,[150,150,152]);const ic=await icon(m);c.put(ic,sx+2*z,sy+2*z,z);c.rect(sx+S+20,sy+S-36,36,36,[150,150,152]);c.put(ic,sx+S+22,sy+S-34,1)}
 c.text('FROM THE FRONT',W/2,1572,4).text('AS AN ITEM, 32 PIXELS, LARGE AND IN TRUE SIZE',W/2,1812,4);
 // fifteen blocks away, as large as on a screen 1080 pixels high
 const land=moor(3,{bare:true}),far=async env=>{const q=[...land.q],t=[...land.tex,p.texture()];ORDER.forEach((n,i)=>{const M=tr((i-2.5)*33,0,0);q.push(...p.quads(M),...packs[n].quads(M));t.push(packs[n].texture())});return T.draw(W/2-30,300,{eye:[0,26,240],to:[0,20,0],fov:2*Math.atan(Math.tan(35*Math.PI/180)*300/1080)*180/Math.PI},{quads:q,tex:t,env},3)};
 c.put(await far({...DUSK,sun:[-.6,.7,.7]}),20,1870).put(await far({...NIGHT,sun:[-.4,.6,.6]}),W/2+10,1870);c.text('15 BLOCKS AWAY, TRUE SIZE, DAY AND NIGHT',W/2,2195,4);c.save(OUT+'/send/1-packs.png')}
// ---- 2
if(!process.argv[2]||process.argv[2]=='2'){const c=new Canvas(W,2400),A=armor(),A2=armor({chest:false}),w=wings();c.text('WITH ARMOR AND WITH ELYTRA',W/2,30,7);
 for(const[i,n]of ORDER.entries()){const a=build(n,{g:1}),b=build(n,{d:1.6});const put=async(y,h,yaw,q,t,o=24,to=17.6,ey=75)=>c.put(await T.draw(CW,h,{eye:[2,ey,300],to:[2,to,0],ortho:o},{quads:[C.q,...q],tex:[C.t,p.texture(),...t]},3),X(i),y);
  const M=rot([0,26,0]);await put(100,700,26,[...p.quads(M),...A.quads(M),...a.quads(M)],[A.texture(),a.texture()]);
  await put(880,700,26,[...p.quads(M),...A2.quads(M),...w.quads(M,wingPose(0)),...b.quads(M)],[A2.texture(),w.texture(),b.texture()]);
  const F=chain(tr(0,16,0),rot([0,24,0]),rot([-62,0,0]),tr(0,-14,0)),fly={arm_r:{r:[-12,0,8]},arm_l:{r:[-12,0,-8]},leg_r:{r:[-6,0,3]},leg_l:{r:[-6,0,-3]},head:{r:[42,0,0]}};await put(1670,580,24,[...p.quads(F,fly),...A2.quads(F,fly),...w.quads(F,wingPose(1)),...b.quads(F)],[A2.texture(),w.texture(),b.texture()],24,21,190);c.text(LAB[n][0],X(i)+CW/2,2350,4)}
 c.text('FULL ARMOR',W/2,815,5).text('ELYTRA FOLDED: THE WINGS PART AROUND THE PACK',W/2,1600,5).text('ELYTRA OPEN, IN FLIGHT',W/2,2275,5);c.save(OUT+'/send/2-packs-with-armor-and-elytra.png')}
T.end();
