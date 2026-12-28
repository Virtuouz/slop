// Sorrow on one sheet for the owner.     OUT=<folder> node sorrow_sheet.mjs
import{m,pose}from'./sorrow_anims.mjs';import{render,canvas,blit,save,place,playerModel,PK,text,view}from'./lib.mjs';import{scenery,seen}from'./world.mjs';
const OUT=process.env.OUT||'./',BG=[222,223,218],PL=playerModel(),W=2200,o=canvas(W,2270,BG),B=70;pose('idle',0);const Q=m.quads();
const at=(q,p,yaw,pitch,s,w,h,shadow=true)=>{const v=view(yaw,pitch)(p);return render(w,h,{cam:{yaw,pitch,scale:s,ox:w/2-v[0]*s,oy:h/2+v[1]*s},solids:q,bg:BG,floor:shadow,mode:'day'})};
const put=(q,x,y,w,h,l)=>{blit(o,W,q,w,x,y);if(l)text(o,W,l,x+w/2,y+h+16,5)};
text(o,W,'SORROW, THE MERCHANT OF THE GRAVES',W/2,22,7);
// all four at one scale, 11 pixels to the unit
const by=(yaw,w,look)=>{const P=[0,31,look];return at(Q,P,yaw,5,10.6,w,740)};
put(at(place(PL.quads(),[0,0,0],20,PK),[0,31,0],180,5,10.6,300,740),10,B+20,300,740,'PLAYER');put(by(180,420,0),320,B+20,420,740,'FRONT');put(by(270,880,-6),740,B+20,880,740,'SIDE');put(by(18,540,0),1640,B+20,540,740,'BACK');
const y2=B+840;put(at(Q,[0,35.5,-27],188,-10,34,700,620,false),20,y2,700,620,'ITS RIDER\'S MASK');put(at(Q,[0,31,-1],236,22,24,700,620,false),750,y2,700,620,'HIS EMPTY SADDLE');put(at(Q,[-7,18,6],120,8,21,700,620,false),1480,y2,700,620,'NOT HIS BOOTS');
const y3=y2+700,cam=seen(6.4,590,{look:1.75,x:-.3}),a=[.44,.39,.35],G=(q,yaw,x)=>place(q,[x,0,14],yaw);pose('idle',0,.3);const night=q=>render(1075,590,{cam,env:scenery(1075,590,cam,'night'),mode:'night',amb:a,solids:q});
put(night([...G(m.quads(),42,-14),...place(PL.quads(),[34,0,10],20,PK)]),20,y3,1075,590,'NIGHT');pose('kneel_idle',2,.6);put(night([...G(m.quads(),42,-14),...place(PL.quads(),[34,0,10],20,PK)]),1105,y3,1075,590,'IT KNEELS TO OFFER');save(OUT+'sorrow.png',W,o);
