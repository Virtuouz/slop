// The traveler everybody is measured against, with armor and wings of our own.
import{Model,surf,over,cut,stamp,hex,pick,noise}from'../../../vigils/art/scripts/kit.mjs';
export const SKIN=hex('#8a5a44 #a26c50 #b67d5e #c48b6a #d09a78'),HAIR=hex('#1d1513 #2a1d19 #38271f #463128 #57402f'),WOOL=hex('#3b352c #4c4436 #5d5441 #6e644d #7f7459'),PANT=hex('#22222a #2c2c36 #373741 #42424d #4e4e59'),LEA=hex('#2f1d14 #452c1d #5f3f29 #7a5337 #956a47 #b08659');
export const IRON=hex('#33343a #4b4d54 #676a71 #858890 #a5a8ae #c6c8ca');
const skin=surf(SKIN,{base:.6,clump:.2,grain:.25}),hair=surf(HAIR,{base:.5,col:.7,grain:.3,clump:.2}),wool=surf(WOOL,{base:.5,col:.35,grain:.35}),pant=surf(PANT,{base:.45,col:.3,grain:.3}),lea=surf(LEA,{base:.4,grain:.35});
const head=over(skin,(x,y,w,h,f)=>{const H=()=>HAIR[1+((x*7+y*3)%3)];if(f=='up')return H();if(f=='down')return;if(f=='south')return y<7?H():undefined;if(f!='north')return(y<3||(f=='east'?x<5:x>2)&&y<6)?H():undefined;if(y<2||y==2&&(x<2||x>5))return H();
 if(y==4)return x==1||x==6?[226,224,214]:x==2||x==5?[52,66,72]:undefined;if(y==3&&(x==1||x==6))return SKIN[0];if(y==6&&x>2&&x<5)return[146,84,72]});
const shirt=over(wool,(x,y,w,h,f)=>{if(f=='north'&&y<2&&x>2&&x<5)return SKIN[2-y%2];if(y==10&&f!='up'&&f!='down')return LEA[(x+1)%3];if(y==11&&f!='up'&&f!='down')return PANT[1+x%2]});
const sleeve=over(wool,(x,y,w,h,f)=>f=='down'||h>8&&y>8?SKIN[1+(x*3+y)%3]:h>8&&y==8?LEA[1+x%2]:undefined);
const leg=over(pant,(x,y,w,h,f)=>f=='down'||h>8&&y>8?LEA[(x+y*2)%3]:undefined);
export const bodyBones=m=>{m.bone('root').bone('body','root',[0,24,0]).bone('head','root',[0,24,0]).bone('arm_r','root',[5,22,0]).bone('arm_l','root',[-5,22,0]).bone('leg_r','root',[2,12,0]).bone('leg_l','root',[-2,12,0]);return m};
export const player=()=>{const m=bodyBones(new Model('traveler',5));m.box('body',[-4,12,-2],[8,12,4],shirt).box('head',[-4,24,-4],[8,8,8],head).box('arm_r',[4,12,-2],[4,12,4],sleeve).box('arm_l',[-8,12,-2],[4,12,4],sleeve).box('leg_r',[0,0,-2],[4,12,4],leg).box('leg_l',[-4,0,-2],[4,12,4],leg);return m.pack()};
/** Plate armor, worn a pixel outside the body. */
export const armor=({chest=true}={})=>{const m=bodyBones(new Model('plate',9)),P=surf(IRON,{base:.62,clump:.25,grain:.2,top:.25,low:.35,rim:.12}),dark=IRON[0];
 const plate=over(P,(x,y,w,h,f)=>f=='north'&&(x==3||x==4)&&y>1&&y<9?IRON[x==3?5:2]:f=='south'&&(y==4||y==8)?dark:y==h-1&&h>8?LEA[2]:undefined);
 const helm=over(cut(P,(x,y,w,h,f)=>f=='down'||f=='north'&&y>2&&(x>2&&x<5||y==4&&x>0&&x<7)),(x,y,w,h,f)=>f=='north'&&y==3?IRON[1]:f=='up'&&(x==3||x==4)?IRON[5]:undefined);
 m.box('head',[-4,24,-4],[8,8,8],helm,{inf:1});if(chest)m.box('body',[-4,12,-2],[8,12,4],plate,{inf:1});
 if(chest)for(const[s,x]of[['r',4],['l',-8]]){m.box('arm_'+s,[x,12,-2],[4,12,4],cut(P,(X,y,w,h,f)=>f!='up'&&f!='down'&&(y>4&&y<7)||f=='down'),{inf:.9});m.box('arm_'+s,[x-(s=='l'?1.6:-.6)+0,21.5,-3],[5,3,6],P)}
 for(const[s,x]of[['r',0],['l',-4]])m.box('leg_'+s,[x,0,-2],[4,12,4],over(P,(X,y,w,h,f)=>f!='up'&&f!='down'&&(y==5||y==6)?dark:undefined),{inf:.55});return m.pack()};
/** Wings of our own: torn grey skin on dark ribs. open 0 folded to 1 spread. */
export const wings=()=>{const m=bodyBones(new Model('wings',13)),W=hex('#2a2833 #393644 #4b4757 #605b6b #787283 #938d9b');
 for(const[s,k]of[['r',1],['l',-1]]){m.bone('wing_'+s,'body',[k*3.5,24,3]);const c=surf(W,{base:.45,col:.45,grain:.25,clump:.3,top:.3});m.box('wing_'+s,[k>0?-1:-9,4,2.5],[10,20,1],cut(over(c,(x,y,w,h,f)=>{const X=(f=='north'?k<0:k>0)?x:w-1-x;return(X==0||X==4&&y>2||X==8&&y>1||y==0)&&w>2?W[5]:undefined}),(x,y,w,h,f)=>{if(w<2||h<2)return f=='down';const X=(f=='north'?k<0:k>0)?x:w-1-x,low=[17,18,20,19,20,16,18,17,19,14][X];return y>=low||y==11&&X==6||y==12&&(X==6||X==5)}))}return m.pack()};
export const wingPose=(o=0)=>({wing_r:{r:[15+o*5,0,18+o*52],s:1+o*.0},wing_l:{r:[15+o*5,0,-18-o*52]}});
