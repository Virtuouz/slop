// Six packs. Whatever is inside grows with them.
import{Model,surf,over,cut,stamp,hex,pick,noise}from'../../../vigils/art/scripts/kit.mjs';
import{bodyBones,LEA,IRON}from'./people.mjs';
export const COP=hex('#4a2418 #74381f #9c4f2b #c06a3a #db8a55 #f0b482'),VERD=hex('#2c4f48 #3f6e63 #5b9082 #82b3a2'),LINEN=hex('#6d6350 #857a63 #9d9177 #b4a88c #c9bea2 #dcd3ba'),RED=hex('#36100f #511817 #6f2320 #8d322b #a84a3d'),STEEL=hex('#1f2632 #333d4d #4c596c #6b7a8f #93a2b5 #c5d0dc'),DARKW=hex('#19120f #241a15 #33251d #443227 #574234'),PALE=hex('#77706c #928a83 #aaa29a #c0b8ae #d3cbc0'),HAIR=hex('#0d0b0e #17141a #221e27 #302b36 #433d4a'),SHELL=hex('#6b5a4a #8c7862 #ab977e #c6b49a #dccdb4 #efe5d2'),GEM=hex('#0f4a55 #1a7480 #2aa3a8 #58d0cb #a4f0e6 #e6fffa'),NETH=hex('#1a1720 #26222e #34303d #474151 #5e576a #7d758a'),GOLD=hex('#4f3615 #7a5722 #a67c34 #cfa352 #ecca80'),BLACK=[7,6,9];
const leather=(b=.45)=>surf(LEA,{base:b,clump:.3,grain:.62,top:.22,low:.25,rim:.06}),hide=surf(LEA.slice(0,5),{base:.45,grain:.7}),linen=surf(LINEN,{base:.55,row:.3,grain:.12,clump:.15}),dark=()=>()=>()=>BLACK;
const metal=(R,b=.55)=>surf(R,{base:b,clump:.28,grain:R==STEEL||R==NETH?.42:.2,top:.28,low:.3,rim:.12});
const pale=surf(PALE,{base:.55,grain:.25,clump:.2}),nail=surf(HAIR,{base:.7,grain:.2}),lock=cut(surf(HAIR,{base:.45,col:.6,grain:.2,clump:.1}),(x,y,w,h,f)=>f=='down'||h>3&&f!='up'&&y>=h-1-[2,0,3,1,2][x%5]);
/** Two straps over the shoulders. g: how far armor pushes them out. d: how far the pack hangs behind the back. */
const straps=(m,g,d,mat=hide,x=[2.5,-4.5])=>{const e=g?1:0,dd=Math.max(1,Math.round(d));for(const X of x){m.box('body',[X,13,-3-e],[2,12+e,1],mat);m.box('body',[X,24+e*.999,-3-e+.01],[2,1,5+2*e+dd],mat)}};
const start=(id,seed,g,d)=>{const m=bodyBones(new Model(id,seed));m.bone('pack','body',[0,24,2]);m.back=2.05+(g?1:0)+d;return m};
export const PACKS={
 leather({g=0,d=0}={}){const m=start('pack_leather',3,g,d),z=m.back,e=g?1:0;
  // one strap across the back and the chest
  m.box('body',[-1,9,2.02+e],[2,19,1],hide,{rot:[0,0,38],pivot:[0,18,2]});m.box('body',[-1,9,-3.02-e],[2,19,1],hide,{rot:[0,0,38],pivot:[0,18,-2]});m.box('body',[-7-e*.3,23.6+e,-3-e],[3,1,6+2*e],hide,{rot:[0,0,38]});
  m.bone('bag','pack',[4,16,z],[0,0,-5]);m.box('bag',[0,8,z],[8,7,4],leather(.38));m.box('bag',[-.5,11,z-.4],[9,5,5],over(leather(.62),(x,y,w,h,f)=>f=='south'&&y==h-1&&x%3!=1?LINEN[x%3?4:3]:f!='up'&&f!='down'&&y==h-2?LEA[0]:undefined));
  // sewn shut with one long thread, and a tooth to hold it
  m.box('bag',[5.6,9.4,z+4.3],[1,3,1],over(surf(SHELL,{base:.75,grain:.2}),(x,y,w,h)=>y==h-1&&h>1?SHELL[1]:undefined),{name:'tooth'});m.box('bag',[5,12,z+4.5],[2,1,1],hide);
  m.box('bag',[8,8,z+1],[1,5,2],hide);m.box('bag',[1,5,z+1.5],[1,3,1],linen);m.box('bag',[6,6,z+2],[1,2,1],linen);m.box('bag',[0,7.4,z+.5],[8,1,3],hide);return m},
 copper({g=0,d=0}={}){const m=start('pack_copper',7,g,d),z=m.back;straps(m,g,d);
  m.box('pack',[-4,10,z],[8,9,5],leather(.42));m.box('pack',[-4.5,14,z-.2],[9,5,6],over(leather(.6),(x,y,w,h,f)=>y==h-1&&f!='up'?LEA[1]:undefined));
  for(const x of[-5,3])for(const y of[9.5,11.5])m.box('pack',[x+(y>10?.5:0),y,z+4.2],[y>10?1:2,2,1],metal(COP,.62));m.box('pack',[-1.5,12.5,z+5.4],[3,3,1],stamp(metal(COP,.65),'south',['...','.#.','.#.'],{'#':BLACK}));
  // the roll, tied the way one swaddles
  m.bone('roll','pack',[0,21,z+2],[0,0,4]);const wrap=over(linen,(x,y,w,h,f)=>{if(w>8&&f!='east'&&f!='west'){const k=(x+(f=='up'||f=='down'?0:y))%6;if(k==0)return LINEN[1]}});
  m.box('roll',[-9,20,z+1],[18,3,6],wrap);m.box('roll',[-9.2,18.5,z+2],[18,6,4],wrap);m.box('roll',[-8.5,19,z+1.5],[17,5,5],wrap);
  for(const x of[-6.5,-.75,5])m.box('roll',[x,18.2,z+.8],[1,7,7],over(hide,(x2,y,w,h,f)=>y==3&&f=='south'?COP[4]:undefined),{inf:-.1});
  m.box('roll',[8.6,20.3,z+3],[3,2,2],lock,{rot:[0,0,-30]});m.box('roll',[10,15.4,z+3],[2,5,1],lock,{rot:[0,0,6]});m.box('roll',[9.6,16.2,z+4],[1,5,1],lock,{rot:[8,0,-4]});
  // a cup, green on one side
  m.bone('cup','pack',[-6,17,z+3],[0,0,3]);m.box('cup',[-6.5,14.5,z+3],[1,3,1],hide);m.box('cup',[-8,10.5,z+1.5],[4,4,4],over(metal(COP,.6),(x,y,w,h,f)=>f=='up'?BLACK:y>1&&noise(x*.7+9,y*.6)>.55?VERD[1+(x+y)%3]:undefined));return m},
 iron({g=0,d=0}={}){const m=start('pack_iron',11,g,d),z=m.back;straps(m,g,d);const wood=surf(DARKW,{base:.6,col:.5,grain:.3,clump:.2}),fe=metal(IRON,.6);
  // a carrying frame, taller than the one who carries it
  for(const k of[1,-1]){m.box('pack',[k*5.5-.5,6,z],[1,21,1],wood);m.box('pack',[k*6-.5,26.5,z+.7],[1,8,1],wood,{rot:[8,0,-k*8]});m.box('pack',[k*6.8-1,33.4,z+1.2],[2,2,2],fe);m.box('pack',[k*5.5-1,5,z-.5],[2,3,2],fe);m.box('pack',[k*5.5-1,22,z-.5],[2,1,2],fe)}
  m.box('pack',[-6,30,z+2.4],[12,1,1],wood);m.box('pack',[-6,26.5,z+1.6],[12,1,1],fe);m.box('pack',[-5,7.5,z],[10,1,6],wood);m.box('pack',[-6,6.9,z+5.3],[12,1,1],fe);
  // the bundle: knees drawn up, head bowed
  const w2=over(surf(LINEN,{base:.5,row:.5,grain:.25,clump:.3,top:.15,low:.3}),(x,y,w,h,f)=>w>4&&h>4&&(x+y*2)%9==0?LINEN[0]:undefined);
  m.box('pack',[-4,8.5,z+1],[8,14,4],w2);m.box('pack',[-3,20.5,z+2.2],[6,5,5],w2,{rot:[24,0,5]});m.box('pack',[-4.2,13.5,z+3.6],[4,5,5],w2,{rot:[-24,4,2]});m.box('pack',[.3,13,z+3.6],[4,5,5],w2,{rot:[-24,-4,-2]});m.box('pack',[-3.5,8.5,z+4],[3,6,3],w2);m.box('pack',[.6,8.5,z+4],[3,6,3],w2);
  for(const[y,dz]of[[10.5,7.3],[19.6,6.6]])m.box('pack',[-5,y,z+.5],[10,1,Math.round(dz)],fe);m.box('pack',[-1,18.8,z+7],[2,3,1],stamp(metal(IRON,.75),'south',['..','#.','#.'],{'#':BLACK}));
  // bells that have no tongue
  for(const[x,y,q]of[[-4.5,29,1],[4,29,2]]){m.bone('bell'+q,'pack',[x+.5,y+1,z+3],[0,0,q*5-5]);m.box('bell'+q,[x,y-1,z+2.5],[1,2,1],hide);m.box('bell'+q,[x-1+.5-.5,y-3.5,z+1.5],[3,3,3],cut(over(fe,(X,Y,w,h,f)=>Y==h-1&&f!='up'?IRON[5]:undefined),(X,Y,w,h,f)=>f=='down'&&X==1&&Y==1))}return m},
 steel({g=0,d=0}={}){const m=start('pack_steel',17,g,d),z=m.back;straps(m,g,d);const st=metal(STEEL,.6),wd=surf(DARKW,{base:.5,col:.6,grain:.3}),Z=z;
  m.box('pack',[-5,9,Z],[10,13,2],wd);m.box('pack',[-5,9,Z+2],[1,13,5],wd);m.box('pack',[4,9,Z+2],[1,13,5],wd);m.box('pack',[-4,9,Z+2],[8,13,1],dark());m.box('pack',[-6,7,Z-.2],[12,2,8],st);m.box('pack',[-6.5,6,Z+.3],[13,1,7],metal(STEEL,.35));m.box('pack',[-6,21.5,Z-.2],[12,1,8],st);
  // corner posts with points
  for(const k of[1,-1]){m.box('pack',[k*5.5-1,9,Z+5.7],[2,13,2],st);m.box('pack',[k*5.5-1,22,Z+5.7],[2,2,2],metal(STEEL,.75));m.box('pack',[k*5.5-.5,24,Z+6.2],[1,3,1],st)}
  // the roof
  for(const k of[1,-1])m.box('pack',[k>0?-.5:-8.5,29,Z+2.6],[9,1,6],over(metal(STEEL,.5),(x,y,w,h,f)=>f=='up'&&((x+(y>>1)*2)%4==0||y%2==0&&(x+y)%3==0)?STEEL[1]:undefined),{pivot:[0,30,Z+5],rot:[0,0,-k*50]});
  m.box('pack',[-4,22.4,Z+3.4],[8,3,4],wd);m.box('pack',[-2,25.4,Z+3.4],[4,3,4],wd);m.box('pack',[-1,24.3,Z+7.1],[2,2,1],stamp(metal(GOLD,.6),'south',['.#','#.'],{'#':GOLD[0]}));m.box('pack',[-.5,29.5,Z+5],[1,5,1],metal(STEEL,.7));m.box('pack',[-1,30.6,Z+4.5],[2,1,2],metal(STEEL,.85));
  // two doors; the left one is not quite shut
  const door=k=>over(surf(DARKW,{base:.75,col:.4,grain:.3,top:.2,low:.3,rim:-.3}),(x,y,w,h,f)=>{if(f!='south')return;if(y==1||y==h-2)return STEEL[3+x%2];if(y>2&&y<7&&x>0&&x<w-1)return x%2?STEEL[2]:BLACK});
  m.bone('door_l','pack',[-4,15,Z+7],[0,-48,0]);m.box('door_l',[-4,9.2,Z+6.1],[4,12,1],door(-1));m.box('pack',[0,9.2,Z+6.1],[4,12,1],door(1));
  m.box('pack',[2.2,10.6,Z+7.1],[2,2,1],surf(RED,{base:.8,grain:.4}));m.box('pack',[2.7,8.6,Z+7.05],[1,2,1],linen);
  // four fingers from inside, on the edge of the shut door
  for(let i=0;i<4;i++){const o=[.2,.7,.5,-.3][i];m.box('pack',[-1.4,17.6-i*1.35,Z+6.6],[3,1,1],surf(PALE,{base:.95,grain:.1}),{rot:[0,0,i*3-5],inf:.04});m.box('pack',[.85+o,17.45-i*1.42,Z+7.0],[1,1,1],surf(PALE,{base:.15,grain:.2}),{rot:[0,0,i*3-5],inf:-.04})}return m},
 diamond({g=0,d=0}={}){const m=start('pack_diamond',23,g,d),z=m.back;straps(m,g,d);
  // two halves of a shell, hinged below, a finger wide open
  const rib=(b,i)=>cut(over(surf(SHELL,{base:b,row:.12,grain:.2,clump:.12,rim:-.26,top:.3}),(x,y,w,h,f,r)=>{if(h<9||f=='up'||f=='down')return;const e=w>2&&(x==0||x==w-1);if(y==5||y==10)return SHELL[e?1:b>.5?3:1];if(y>h-4)return SHELL[e?0:1]}),(x,y,w,h,f)=>h>8&&w>2&&y==0&&(x==0||x==w-1));
  m.bone('back','pack',[0,9,z]);m.bone('lid','pack',[0,9,z+3],[9,0,0]);
  for(let i=0;i<7;i++){const a=(i-3)*15,len=17-Math.abs(i-3)*.7|0;m.box('back',[-2,9,z+.3+Math.abs(i-3)*.12],[4,len,1],rib(.3),{pivot:[0,8,z],rot:[0,0,-a]});m.box('lid',[-2,9,z+3+(3-Math.abs(i-3))*.55],[4,len,2],rib(.8),{pivot:[0,8,z+3],rot:[0,0,-a]})}
  m.box('pack',[-3,7,z],[6,3,6],leather(.4));m.box('pack',[-2,6.5,z+5.3],[4,4,1],metal(GOLD,.55));m.box('pack',[-1,7.5,z+6],[2,2,1],surf(GEM,{base:.65,grain:.5}));
  m.box('pack',[-4,10,z+1.5],[8,5,2],dark());m.box('pack',[-7,15,z+1.5],[14,6,2],dark());
  // crystal has settled on it like barnacles
  const gem=surf(GEM,{base:.5,grain:.3,clump:.3,top:.3});for(const[x,y,s,h,r]of[[-7.5,18,2,4,28],[-9,16,2,3,48],[-6,20.5,1,3,14],[-8.5,20,1,3,40],[-4.5,18.5,1,2,10],[6.5,13.6,2,3,-52],[8,16,1,3,-40],[2.5,22,1,3,-12]])m.box('lid',[x,y,z+6-Math.abs(x)*.22],[s,h,s],gem,{rot:[14,0,r]});
  // hair, a great deal of it
  m.bone('hair','pack',[7,19,z+2.5]);const H=(x,y,w,h,r,q=0)=>m.box('hair',[x,y,z+2.2+q],[w,h,1],lock,{pivot:[x,y+h,z+2],rot:[r[0],0,r[1]]});H(8,5,3,15,[-4,8]);H(9.5,8,2,12,[-6,12],1);H(6.6,4,2,12,[-8,4],1.2);H(-10.6,6,3,13,[-4,-7]);H(3.1,5.5,2,17,[1,3],6.6);H(4.6,9,2,14,[2,7],6.2);H(-9.4,11,2,8,[-3,-8]);H(-10.4,12.5,1,6,[-3,-10],.6);return m},
 netherite({g=0,d=0}={}){const m=start('pack_netherite',29,g,d),z=m.back+2.6;const ne=metal(NETH,.45),lidm=over(surf(NETH,{base:.45,col:.45,grain:.5,clump:.3}),(x,y,w,h,f)=>f=='south'&&h>5&&y%11==9?NETH[0]:undefined),trim=metal(GOLD,.45);
  m.box('pack',[-4,11,m.back],[8,12,3],hide);
  // the box: nine courses, then rails along the slanting sides
  for(const[w,y,h]of[[8,3,4],[10,7,6],[12,13,6],[14,19,8],[12,27,3],[10,30,2],[8,32,1]])m.box('pack',[-w/2,y,z],[w,h,5],ne);
  const rail=(x0,y0,x1,y1,zz,mat,s=1)=>{const L=Math.round(Math.hypot(x1-x0,y1-y0)),a=Math.atan2(x1-x0,y1-y0)*180/Math.PI;m.box('pack',[x0-s/2,y0,zz],[s,L,s>1?6:1],mat,{pivot:[x0,y0,zz],rot:[0,0,-a]})};
  for(const k of[1,-1]){rail(k*4,2.6,k*7.4,25,z-.3,ne,2);rail(k*7.4,24.6,k*4.2,33.2,z-.3,ne,2);rail(k*3.6,3.6,k*6.4,25,z+5.6,trim);rail(k*6.4,25,k*3.5,32.2,z+5.6,trim)}
  m.box('pack',[-5,33,z-.2],[10,1,6],ne);m.box('pack',[-5,2,z-.2],[10,1,6],ne);
  m.box('pack',[-3,4,z+5],[6,8,1],lidm);m.box('pack',[-4,12,z+5],[8,8,1],lidm);m.box('pack',[-5,20,z+5],[10,8,1],over(lidm,(x,y,w,h,f)=>f=='south'&&y==2&&x>2&&x<7?BLACK:f=='south'&&(y==1||y==3)&&x>2&&x<7?GOLD[2]:undefined));m.box('pack',[-3,28,z+5],[6,4,1],lidm);
  // somebody carved the one who carries it
  const ca=metal(GOLD,.3);m.box('pack',[-1.5,15.2,z+5.8],[3,3,1],stamp(ca,'south',['...','.#.','.#.'],{'#':BLACK}));m.box('pack',[-2,12.2,z+5.6],[4,3,1],ca);m.box('pack',[-3,10.2,z+5.7],[6,2,1],ca);m.box('pack',[-1,12.6,z+6.1],[2,1,1],metal(GOLD,.8));
  for(const[x,y]of[[-4.6,8],[3.6,8],[-6.1,17],[5.1,17],[-5.3,28.5],[4.3,28.5]])m.box('pack',[x,y,z+6],[1,1,1],metal(GOLD,.85));
  // it has no straps. It holds on.
  const e=g?1:0;for(const k of[1,-1]){const X=k*3.9,F=-3.1-e,arm=over(pale,(x,y,w,h,f)=>x==1&&(y+w)%5==1?PALE[0]:undefined);
   m.box('body',[X-1,24.05+e,F+.2],[2,2,Math.round(z-F)],arm,{rot:[0,0,0]});m.box('body',[X-1.5,24+e,z-1],[3,3,2],ne);m.box('body',[X-1,18.6,F-.4],[2,7+e,2],arm,{pivot:[X,25,F],rot:[0,0,k*-10]});
   const hx=X-k*1.1;m.box('body',[hx-1.5,16.3,F-.5],[3,3,1],pale);for(let i=0;i<4;i++)m.box('body',[hx-2+i*1.05,[13.4,12.8,13.1,14][k>0?i:3-i],F-.4],[1,4,1],over(pale,(x,y,w,h)=>h>2&&y==h-1?HAIR[3]:undefined),{inf:-.08,rot:[0,0,(i-1.5)*5]});m.box('body',[hx-k*1.9-.5,15.6,F-.5],[1,3,1],pale,{rot:[0,0,k*-38],inf:-.06})}return m}};
export const ORDER=['leather','copper','iron','steel','diamond','netherite'];
export const build=(n,o)=>PACKS[n](o).pack();
