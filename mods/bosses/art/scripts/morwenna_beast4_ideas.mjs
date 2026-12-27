// Fourth round for the beast of the eclipse (#354): the leaper's body, more human, with Morwenna's own face over the jaw of a
// demon. The face is the paint of her game model, turned to black and cracked by light, laid over the same boxes.
// node morwenna_beast_sheet.mjs <dir> h1 h2 h3 beast4_overview draws it.
import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{facePaint,hair,thorn}from'./morwenna.mjs';
import{Kit,Frame,RIM,reach,add,sub,mul,cross,len,unit,lerp,hot,ember,both}from'./morwenna_beast_ideas.mjs';
import{Dark,facet,tone,tip}from'./morwenna_beast2_ideas.mjs';

const R=Math.PI/180,NONE=[0,0,0,0,0],WHITE=[255,240,214],noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
/** How large her head is against that of the bride, so that the face can be read from ten blocks. */
const Q=1.36;
// ---- her face, turned
const near=(x,y,[a,b],[c,d])=>{const t=Math.max(0,Math.min(1,((x-a)*(c-a)+(y-b)*(d-b))/((c-a)**2+(d-b)**2)));return Math.hypot(x-a-(c-a)*t,y-b-(d-b)*t)};
/** Cracks in head coordinates: her tear line first, now a line of fire, then breaks that climb from the jaw. */
const CRACKS=[[[-2.25,6.7],[-2.3,5.6],[-2.05,4.5],[-2.5,3.2]],[[3.9,4.4],[3.1,5.3],[3.35,6.2],[2.95,6.5]],[[1.5,12.4],[1.95,11.2],[1.5,10.5],[2.1,9.6]],[[-4.1,10.4],[-3.3,9.9],[-3.5,9.4]]];
/** The fifth round: more of them, unlike left and right, all running towards the jaw. The first few are the quiet choice. */
export const TEAR=[[-2.25,6.7],[-2.3,5.7],[-2.05,4.9],[-2.35,3.6]],BREAKS=[[[1.1,12.4],[1.75,11.3],[1.4,10.5],[2.3,9.2],[2.45,8.5]],[[4.3,7.5],[3.6,6.5],[3.85,5.8],[3.1,5],[3.2,4.2]],[[-4.3,6.3],[-3.55,5.9],[-3.3,4.9]],[[-4.2,10.6],[-3.4,9.9],[-3.65,9.3]],
 [[1.75,11.3],[2.6,11.5],[3.2,11.2]],[[3.6,6.5],[2.9,6.1],[2.6,6.2]],[[1.2,3.5],[1.55,4.3],[1.35,4.9],[1.7,5.5]],[[-3.55,5.9],[-3.1,6.3]],[[-1.2,3.6],[-1.45,4.4]]],
 // on the sides of her head: how far behind the front, and the height
 SIDES={east:[[[0,7.5],[.7,8.3],[1.4,8],[2.2,9.2]],[[0,5.7],[.8,5.2],[1.2,4.2]]],west:[[[0,6.3],[.9,6.9],[1.5,6.3],[2.3,6.8]],[[0,10.6],[.8,9.9],[1.3,10.3]]]};
/** The light of a crack at a point: a hot thin core in a dull red edge, fading towards its end. */
const glow=(x,y,list)=>{let best;for(const c of list)for(let i=1;i<c.length;i++){const q=near(x,y,c[i-1],c[i]),k=q<.08?0:q<.16?2:q<.26?3:9;if(k<9&&!(best<=k))best=k}return best==0?[...RIM[0],1]:best==2?[...RIM[1],1]:best==3?[104,28,24,1]:null};
/** Where the face tears: along her lips, then up to the ears in a jagged line. */
const seam=x=>{const a=Math.abs(x),z=Math.abs(((a*1.5+(x<0?.45:0))%2)-1);return a<1?3.6:3.6+(a-1)*.55+(z-.5)*.45};
/** Her face at a point. part: 0 all of it, 1 above the tear, -1 below it. torn: how far the tear glows. */
function visage(x,y,part,torn,list){const d=y-seam(x);if(part&&d*part<0)return NONE;const v=facePaint(x,y),L=(v[0]+v[1]+v[2])/765/.55;
 if(v[0]>150&&v[1]<60)return[...(y>7.5?WHITE:[255,206,142]),1];if(v[0]<56&&v[1]<8)return[...RIM[1],1];if(v[0]-v[1]>24&&y<4.3&&Math.abs(x)<1.2)return[...(L<.3?[34,8,12]:[92,26,32]),1];
 const ex=Math.abs(x)-2.25,open=1-(ex/1.25)**2;if(open>0&&y>=7.45-.55*Math.sqrt(open)&&y<7.45+.45*Math.sqrt(open)+Math.max(0,ex-.5)*.22&&L>.5)return[24,10,12,1];
 if(list){const g=glow(x,y,list);if(g)return g}else for(const c of CRACKS)for(let i=1;i<c.length;i++){const q=near(x,y,c[i-1],c[i]);if(q<.13)return[...RIM[i==1?0:1],1];if(q<.3)return[96,30,24,1]}
 if(torn&&Math.abs(d)<.2*torn&&Math.abs(x)>1)return[...RIM[torn>1?1:3],1];if(torn>1&&Math.abs(d)<.45)return[...RIM[3],1];
 const t=Math.max(0,Math.min(1,(L-.22)/.6));return[...mix([13,8,12],[108,89,95],t**1.7),1]}
/** The paint for one box of the face, given by its middle, size and turn in head coordinates. */
const skin=(cx,cy,w,h,rot,part,torn,list)=>(f,tw,th,r)=>{const g=noise(tw,th,r),c=Math.cos(rot*R),s=Math.sin(rot*R);return(i,j)=>{if(f=='up'||f=='down')return part==1?NONE:[...tone(.3),1];
 const v=(.5-(j+.5)/th)*h,u=f=='north'?(.5-(i+.5)/tw)*w:f=='west'||f=='east'?(f=='east'?.5:-.5)*w*(rot?1:1):0,x=cx+u*c-v*s,y=cy+u*s+v*c;if(f!='north'){if(part&&(y-seam(x))*part<0)return NONE;const dp=f=='east'?tw-1-i:i;if(list&&w>8){const g=glow((dp+.5)/tw*3,y,SIDES[f]??[]);if(g)return g;const b=.62+.42*Math.exp(-dp*.35);if(!(y>7.05&&y<8.5&&dp<6))return[...sh([100,82,88],b*(.94+((i*7+j*3)%5)*.02)),1]}if(w>8&&y>7.05&&y<7.95&&dp<3)return[...(dp<1?WHITE:RIM[1]),1];if(w>8&&y>7.95&&y<8.5&&dp<6)return[20,12,16,1];if(part&&torn&&Math.abs(y-seam(x))<.3)return[...RIM[torn>1?1:3],1];return[...sh([74,59,65],(.8+g[j*tw+i]*.15)*(y<4.4?.7:y>9?.8:1)),1]}
 const p=visage(x,y,part,torn,list);return p.length>4?p:[...sh(p.slice(0,3),.97+g[j*tw+i]*.06),p[3]]}};
/** Her black sun as a picture on a board: disk, white-hot edge, streamers. The far side stays dark, so that it tells front from back. */
const sun=(front='north')=>(f,w,h,r)=>{const g=noise(w,h,r),ray=[...Array(40)].map(()=>r());return(x,y)=>{const back=f=={north:'south',up:'down'}[front];if(f!=front&&!back)return NONE;const X=(x+.5)/w*2-1,Y=(y+.5)/h*2-1,d=Math.hypot(X,Y),a=Math.floor((Math.atan2(Y,X)/Math.PI+1)*20)%40,n=g[y*w+x];
 if(d<.74)return[...sh([9,6,9],.8+n*.6),0];if(d<.8)return back?[...RIM[3],1]:[...(n>.5?WHITE:RIM[0]),1];const e=.84+ray[a]**2*.17;if(d<e)return[...(back?[70,14,16]:d<.84?RIM[1]:n>.45?RIM[2]:RIM[3]),1];return NONE}};
/** The inside of the mouth: near black at the edge, dark red, white-hot deep in the throat. eclipse: the sun sits in it. */
const maw=(eclipse=0)=>(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{if(f!='north')return[34,8,10,1];const X=((x+.5)/w-.5)*2,Y=((y+.5)/h-.52)*2,d=Math.hypot(X*(eclipse?w/h:1),Y)+(g[y*w+x]-.5)*.1;
 if(eclipse)return d<.42?[6,4,6,0]:d<.54?[...WHITE,1]:d<.66?[...RIM[1],1]:d<.85?[...RIM[3],1]:[52,10,12,1];return[...(d<.13?WHITE:d<.22?RIM[0]:d<.32?RIM[1]:d<.46?RIM[3]:d<.7?[96,18,18]:[46,10,13]),1]}};
export const metal=(f,w,h,r)=>(x,y)=>[...sh([122,119,127],f=='up'?1.15:x==0?1.1:.82),0];

/** The throat of the chosen head: a whole sun in the dark, so that the teeth stand out around it. */
const gullet=R0=>(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>{if(f!='north')return[34,8,10,1];const d=Math.hypot(((x+.5)/w-.5)*8.2,((y+.5)/h-.5)*8.2*h/w)+(g[y*w+x]-.5)*.16-R0;return d<0?[4,2,5,0]:d<.38?[...WHITE,1]:d<.56?[...RIM[1],1]:d<.75?[...RIM[3],1]:[...mix([46,10,13],[12,4,7],Math.min(1,(d-.75)/1.1)),1]}};
/** A tooth of the chosen head: one clear wedge, dark red at the root and white-hot at the tip, one half redder. */
const fang=side=>(f,w,h)=>f!='north'&&f!='south'?()=>NONE:(i,j)=>{const x=(i+.5)/w,o=(f=='north')==(side>0)?1-x:x,v=(j+.5)/h;if((v**.95-o)*w<0&&o*w>=1)return NONE;return[...(side>0?v<.72?WHITE:v<.86?RIM[1]:RIM[3]:v<.3?WHITE:v<.62?RIM[0]:v<.8?RIM[1]:RIM[3]),1]};
/** The wilder teeth: the same wedge but narrow, with a dark root and one half redder, so that every one stands alone. */
const wildFang=side=>(f,w,h)=>f!='north'&&f!='south'?()=>NONE:(i,j)=>{const x=(i+.5)/w,o=(f=='north')==(side>0)?1-x:x,v=(j+.5)/h;if((v**1.15-o)*w<0&&o*w>=1)return NONE;return side>0?[...(v<.6?WHITE:v<.76?RIM[0]:v<.88?RIM[3]:[52,12,14]),1]:[...(v<.2?WHITE:v<.55?RIM[1]:v<.76?RIM[3]:[44,12,14]),1]};
const tusk=side=>(f,w,h)=>f!='north'&&f!='south'?()=>NONE:(i,j)=>{const x=(i+.5)/w,o=(f=='north')==(side>0)?1-x:x,v=(j+.5)/h,d=(v**.7-o)*w;return d<0&&o*w>=1?NONE:v<.3?[...WHITE,1]:d<1.1?[...(v<.7?WHITE:RIM[0]),1]:v<.42?[...RIM[1],1]:[...tone(o*w<1?.3:.08),0]};
export class Bride extends Dark{
 /** Head coordinates of her model (x, height over the chin, depth) in the frame of this head. */
 pt(H,x,y,z){return H.at(x*Q,(y-6)*Q,(z-2)*Q)}
 part(H,x,y,z,w,h,d,mat,{rot=0,hd=2,rim=0}={}){this.box(new Frame(this.pt(H,x,y,z),H.x,H.y,H.z).turn(0,0,rot),[0,0,0],[w*Q,h*Q,d*Q],mat,{hd,rim})}
 skinPart(H,x,y,z,w,h,d,rot,part,torn){this.part(H,x,y,z,w,h,d,skin(x,y,w,h,rot,part,torn,this.cracks),{rot,hd:this.cracks?5:3})}
 /** A shard of a tooth: black, with white-hot edges. */
 shard(a,b,w,front){const f=Frame.along(a,b,front),l=len(sub(b,a));both(s=>this.box(f.turn(0,-s*32,0),[s*(w/4-.1),l/2,0],[w/2,l,.5],(this.wild?wildFang:this.cracks?fang:tusk)(s),{hd:3}))}
 upper(H,torn,part){this.skinPart(H,0,10.7,.2,8.2,3.4,3,0,0,0);this.skinPart(H,0,7,.12,8.5,4,3,0,0,0);this.skinPart(H,0,2.95,-.06,2,4.5,2.6,0,part,torn);both(s=>this.skinPart(H,s*1.56,3.63,-.04+(s<0?.01:0),2.6,5.36,2.6,-s*36.7,part,torn));
  if(!this.cracks){this.skinPart(H,0,6.4,-1.75,.7,2.4,1.1,0,0,0);this.skinPart(H,0,5.45,-1.95,1.05,.9,1.6,0,0,0);return}
  // a profile: brow, a nose that rises from it in three steps, the upper lip, cheekbones
  for(const[y,h,w,z]of[[8,.8,.6,-1.65],[7.35,.7,.65,-1.9],[6.75,.7,.7,-2.15],[6.15,.7,.85,-2.4],[5.5,.75,1.15,-2.65],[5.05,.35,.8,-2.2],[4.35,.7,1.9,-1.8],[3.9,.4,1.6,-2]])this.skinPart(H,0,y,z/2-.2,w,h,-z-.4,0,0,0);
  both(s=>{this.skinPart(H,s*2.3,9,-1,2.9,.75,1.4,s*3,0,0);this.skinPart(H,s*3.05,5.85,-.95,1.9,1,1.3,-s*8,0,0)})}
 /** Her hair, parted in the middle and falling back, with the thin crown and the thorns. */
 locks(H,T,{wild=0,lamps=1,back=1,fall=[-1,1]}={}){this.part(H,0,7.8,4.5,9.4,10.6,5.2,hair,{rim:1});this.part(H,0,12.8,2.6,8.8,1.8,7.6,hair,{rim:1});
  both(s=>{this.part(H,s*2.5,11.9,-1.5,5.4,1.7,1,hair,{hd:3,rot:-s*19});this.part(H,s*(this.cracks?4.5:4.3),this.cracks?11.1:10.2,this.cracks?.6:-.6,1.7,this.cracks?2.6:3.6,1.4,hair,{hd:3,rot:-s*9});this.part(H,s*5,6.4,4.4,1.7,12,2.6,hair,{rim:1,rot:s*2});
   // long locks: one before the shoulder, two that stream behind
   const p=(x,y,z)=>this.pt(H,x,y,z),a=T.at(s*8.6,5,-5.5),b=T.at(s*9,-6,-7);if(fall.includes(s))this.ribbon([p(s*5.2,8,3.4),add(lerp(p(s*5.6,0,2.4),a,.4),[s*1.2,0,0]),a,b],[3.4,3.8,3,0],H.dir([s*.5,0,-1]),{edge:.45,tn:.35});
   if(back)for(const[x,l,w]of[[1.8,19,5.4],[4.8,15,4.8]]){const c=p(s*x,10,6.4),d=p(s*x*1.35,3,9.6),e=add(d,T.dir([s*(x*.5+wild*3),-l*(1-wild*.75),4+wild*l*.9]));this.ribbon([c,d,e],[w*.8,w,0],H.dir([s*.3,0,1]),{edge:.6,tn:.3,point:.12})}
   for(const[i,[u,v,w]]of[[[8,18,3],[14,26,1],[13,33,2]],[[11,14,6],[20,20,8],[27,28,7]],[[12,9,6],[21,10,6],[29,15,6]]].entries()){const A=p(s*3.8,11-i*1.8,4),U=p(s*u[0]*.9,u[1]*.92,u[2]),V=p(s*v[0]*.86,v[1]*.82,v[2]),Z=p(s*w[0]*.84,w[1]*.79,w[2]);this.bar(A,U,2.3,hair,{d:1.8,rim:2});this.bar(U,V,1.6,thorn);this.bar(V,Z,1,tip,{hd:2});this.bar(U,add(U,H.dir([s*1.5,8-i*2,-2])),.9,tip,{hd:2});if(lamps&&i==1)this.lamp(V,s<0?10:7,.95)}
   const L=[[1,12.4],[s<0?3.4:3.9,10],[4.1,6.8],[s<0?3.9:4.5,4.6]].map(([x,y],i)=>this.cracks?p(s*(4.7+(i==3?.25:0)),y-.3*i,2.4+i*.3):p(s*x,y,i&&i<3?-1.6:-1.5));for(let i=1;i<4;i++)this.bar(L[i-1],L[i],.55,hair,{hd:3,d:.4})});
  this.part(H,0,12.95,-1.1,8.6,.9,1,metal);for(const[x,h]of[[-3.4,3],[-1.8,5],[0,8],[1.8,5],[3.4,3]])this.bar(this.pt(H,x,13.2,-1),this.pt(H,x*1.22,13+h,-.6),.8,metal,{hd:2});this.part(H,0,12.2,-2.05,.7,1.5,.6,()=>()=>[176,34,42,1],{hd:3})}
 /** A wide jaw of black shards in a frame of its own, in head units from the middle of its hinge. */
 jaw(W,P,{w=2.2,d=2.6,teeth=[],floor=1}={}){const q=(s,i)=>W.at(s*P[i][0]*Q,P[i][1]*Q,P[i][2]*Q);both(s=>{for(let i=1;i<P.length;i++)this.bar(q(s,i-1),q(s,i),w,facet,{d,front:W.dir([s,0,0]),rim:1});
   this.ribbon([q(s,0),add(q(s,1),W.dir([s*1.4,-.8,0])),add(q(s,P.length-1),W.dir([0,-3.4,-1.2]))],[2,4.6,0],W.dir([s,-.5,-.4]),{edge:1,tn:.7,point:.12})});
  for(const[s,i,t,l,b]of teeth){const a=add(lerp(q(s,i),q(s,i+1),t),W.dir([0,w*.35,0]));this.shard(a,add(a,W.dir([-s*l*.12,l,-l*b])),2.3+l*.26,W.dir([s*.5,0,-1]))}
  if(floor){const n=P.length-1;this.box(W,[0,(P[n][1]+.1)*Q,(P[n][2]/2+P[0][2]/2)*Q],[P[1][0]*1.7*Q,1,(P[0][2]-P[n][2]-.6)*Q],()=>()=>[72,14,16,1])}}}
/** Uneven teeth: side, piece of the jaw, how far along it, length, lean forward. */
const TEETH=[[1,2,.92,7.4,.1],[-1,2,.7,8.6,.14],[1,2,.3,4.6,.05],[-1,2,.05,5.6,.1],[1,1,.62,7.6,.1],[-1,1,.5,4,.1],[1,1,.1,3.6,.05],[-1,1,.02,5.8,.08]];
const UPPER=[[-.6,3.4],[.9,5],[-2,5.6],[2.4,3.2],[-3.2,3.4],[3.6,4.4]];

/** The teeth of the chosen head, above and below: place, length, lean to the side. First those of the fifth round, then wilder ones: long fangs beside the sun, broken ones between. */
const TIDY=[[[-.65,1.2],[.7,1],[-1.75,1.9],[1.95,2.6],[3.05,4],[-2.85,3.5],[4,2.4],[-3.85,2.3]],[[.05,1],[1.15,1.4],[-1.1,1.2],[2.45,3.1],[-2.3,3.9],[3.55,3.6],[-3.4,3],[4.3,2.4]]],
 WILD=[[[-.55,1.5,-.2],[.45,1,.1],[1.4,2.1,.45],[-1.5,2.4,-.5],[2.7,6.4,.5],[-2.75,7.4,-.1],[3.85,3.6,.5],[-3.8,3.2,-.3]],[[-.05,1.2,.3],[.95,1.9,.4],[-1.05,1.6,-.3],[1.95,3.1,.7],[-1.95,3,-.7],[3.45,7,.6],[-3.55,5.8,-.4]]];
/** Her head on the frame H. kind 1 to 3, open 0 to 1. */
export function face(k,H,T,kind,open,o){const hinge=k.pt(H,0,5.6,2),low=(y,z)=>k.pt(H,0,y,z),upperTeeth=n=>{for(const[x,l]of UPPER.slice(0,n)){const a=k.pt(H,x,seam(x)+.5,-1.2);k.shard(a,add(a,H.dir([0,-l*(.5+open*.5),-.6])),2.6,H.dir([x*.1,0,-1]))}};k.face=k.pt(H,0,open||kind>3?4.4:6.4,-1);k.locks(H,T,o);
 if(kind==1){// closed it is her face, with a thread of fire where it will tear. Open, the lower half splits and goes with the jaw
  k.upper(H,open?2:1,1);const W=new Frame(k.pt(H,0,5.6-open*3.6,2-open*.6),H.x,H.y,H.z).turn(-open*16,0,0);
  both(s=>{const G=open?new Frame(W.at(s*open*2.5*Q,0,-open*1.6*Q),W.x,W.y,W.z).turn(0,s*open*20,s*open*20):W,b=new Frame(G.at(0,.4*Q,0),G.x,G.y,G.z);
   if(!open)return;k.skinPart(b,s*1.56,3.63,-.04,2.6,5.36,2.6,-s*36.7,-1,2)});
  if(!open){k.skinPart(H,0,2.95,-.07,2,4.5,2.6,0,-1,1);both(s=>k.skinPart(H,s*1.56,3.63,-.05,2.6,5.36,2.6,-s*36.7,-1,1))}
  else{k.jaw(W,[[4.6,-.4,.4],[5,-3,-2.4],[3.6,-5.4,-4.6],[.7,-6.4,-5.4]],{teeth:TEETH});k.box(H,[0,-5.2*Q,.9*Q],[7.6*Q,9*Q,1.4],maw(),{hd:2});upperTeeth(6);both(s=>k.bar(k.pt(H,s*4.2,5.8,.6),W.at(s*4.8*Q,-.8*Q,.2*Q),1.6,facet,{rim:1,d:2.4}))}}
 if(kind==2){const g=.5+open*.5;k.upper(H,2,1);const W=new Frame(k.pt(H,0,5.6-g*3.4,2-g*.4),H.x,H.y,H.z).turn(-g*24,0,0);k.jaw(W,[[4.7,0,.6],[5.6,-2.8,-2.6],[4.2,-5.4,-5.4],[.8,-6.6,-6.6]],{teeth:TEETH,w:2.5,d:3});k.box(H,[0,-(4.4+g*1.4)*Q,.1*Q],[8*Q,(6.4+g*3)*Q,1.4],maw(1),{hd:2});upperTeeth(6);
  both(s=>k.bar(k.pt(H,s*4.2,6,.8),W.at(s*4.7*Q,-.4*Q,.4*Q),1.8,facet,{rim:1,d:2.8}))}
 if(kind>3){// the jaw hangs straight under the upper teeth; the sun in the throat stays whole between the short front teeth
  const g=.5+open*.5,J=[[4.7,5.2,1],[4.95,2.5-g*1.8,.5],[3.8,-.3-g*2.8,-.45],[.7,-1.3-g*3.2,-1]],q=(s,i)=>k.pt(H,s*J[i][0],J[i][1],J[i][2]);k.upper(H,2,1);
  both(s=>{for(let i=1;i<4;i++)k.bar(q(s,i-1),q(s,i),[0,1.8,2.1,2.2][i],facet,{d:2.5,front:H.dir([s,0,0]),rim:1});k.ribbon([add(q(s,1),H.dir([s*1.3,-.6,1])),add(q(s,2),H.dir([s*1.4,-1.4,.9])),add(q(s,3),H.dir([-s*.4,-3,.4]))],[2,4,0],H.dir([s,-.5,-.4]),{edge:1,tn:.7,point:.12})});
  k.part(H,0,1-(g-.5)*1.9,-.35,8.2,8+(g-.5)*4,1,gullet(1.35+(g-.5)*.9),{hd:3});k.part(H,0,J[3][1]+.2,.6,6.6,.8,2.6,()=>()=>[60,12,14,1]);
  const edge=x=>{const a=Math.abs(x),i=a<J[3][0]?3:a<J[2][0]?2:1,u=i==3?0:(a-J[i+1][0])/(J[i][0]-J[i+1][0]);return lerp(J[Math.min(3,i+1)],J[i],u)[1]};
  const row=(list,y,way)=>{for(const[x,l,lean=0]of list){const a=k.pt(H,x,y(x),-1.95+Math.abs(x)**2*(kind==5?.045:.09));k.shard(a,add(a,H.dir([-x*.05*l+lean,way*l*Q*(1+(g-.5)*.5),(kind==5?.03:.15)*l])),kind==5?Math.min(2.15,1.15+l*.2):1.35+l*.36,H.dir([x*.12,0,-1]))}};
  const[up,low]=kind==5?WILD:TIDY;row(up,x=>seam(x)+.35,-1);row(low,x=>edge(x)+.5,1)}
 if(kind==3){// a crescent like her sickles cradles the face from ear to ear; its horns are the hinges
  const W=new Frame(k.pt(H,0,6-open*5.6,-.6-open*1.2),H.x,H.y,H.z).turn(-open*30,0,0),p=[],ws=[0,2.6,4.4,5.6,6,5.6,4.4,2.6,0],r=6.5;for(let i=0;i<=8;i++){const a=(-112+i*28)*R;p.push(W.at(Math.sin(a)*r*Q*(1+open*.06),-Math.cos(a)*r*Q*1.06,-Math.cos(a)*1.4*Q))}
  k.upper(H,open?2:0,open?1:0);k.ribbon(p.slice(0,5),ws.slice(0,5),W.dir([0,0,-1]),{fold:26,edge:1,tn:.6,over:.6});k.ribbon(p.slice(4),ws.slice(4),W.dir([0,0,-1]),{fold:26,edge:1,tn:.6,over:.6});
  if(open)[[1,2.6],[2,5],[2.6,3.4],[3.3,6.6],[3.9,4.2],[4.5,7.6],[5.2,3.6],[5.8,5.6],[6.8,3]].forEach(([i,l])=>{const n=Math.floor(i),q=lerp(p[n],p[Math.min(8,n+1)],i-n),c=W.at(0,0,0),u=unit(add(mul(unit(sub(c,q)),.45),W.y)),L=l*1.05;k.shard(add(q,add(mul(u,1.4),W.dir([0,0,-.9]))),add(q,add(mul(u,1.8+L),W.dir([0,0,-1.2-open]))),2.8+l*.16,W.dir([0,0,-1]))});
  if(open){k.box(H,[0,-5.6*Q,1*Q],[8*Q,9.6*Q,1.4],maw(),{hd:2});upperTeeth(4);both(s=>k.bar(k.pt(H,s*4.3,6,.6),W.at(s*5.6*Q,1.6*Q,0),1.5,facet,{rim:1,d:2}))}}}

// ---- the body: hands are sickles, legs are long and those of a person on tiptoe, the train of her gown trails behind
export const POSE={
 rest:{hip:[0,33,10],waist:[0,38.6,8],chest:[0,49.4,-1],neck:[0,56,-8],head:[0,65,-14.5],turn:[-3,5,-6],foot:[[10,2,-7],[-10,2,9]],heel:[[0,6,6],[0,8,6]],pole:.5,hand:[[24,41,-18],[-23,42,-13]],arm:[-.1,.7]},
 swipe:{hip:[0,32,8],waist:[1,37.6,6],chest:[3,47,-5],neck:[4,54,-12],head:[5,62.5,-18],turn:[-4,-8,-9],foot:[[12,2,22],[-13,2,-12]],heel:[[0,9,5],[0,5,6]],pole:.5,hand:[[37,57,-15],[-24,40,6]],arm:[.2,1],strike:1},
 upper:{hip:[1,14,4],waist:[1,20.5,2.6],chest:[2,33,-2],neck:[2,42,-5],head:[2,52,-8],turn:[12,0,8],foot:[[6,-22,12],[-5,-26,14]],heel:[[0,9,4],[0,9,4]],pole:.3,hand:[[15,64,-16],[-20,16,-6]],arm:[.3,.8],strike:2},
 dash:{hip:[0,31,18],waist:[0,32.6,12],chest:[0,36,0],neck:[0,39,-9],head:[1,44,-18],turn:[-10,0,-6],foot:[[7,24,56],[-7,17,50]],heel:[[0,3,-8],[0,3,-8]],pole:.3,hand:[[31,38,-15],[-27,31,-18]],arm:[.3,.6],strike:3},
 weak:{hip:[0,19,10],waist:[0,24,8],chest:[1,33.5,-1],neck:[2,38.5,-8],head:[4,43,-16],turn:[-22,8,-20],foot:[[12,2,-6],[-9,2,30]],heel:[[0,6,6],[0,3,-6]],pole:.6,hand:[[27,20,-14],[-26,18,-8]],arm:[.7,.7]}};
export function unveiled(kind,pose='rest',open=0,strong=1){const k=new Bride('beast4_'+kind,41),five=kind==4,J=five&&pose=='upper'?{...POSE.upper,hand:[[31,60,-13],[-20,16,-6]]}:POSE[pose],weak=pose=='weak',T=five&&(k.cracks=[TEAR,...BREAKS.slice(0,strong?9:2)])&&0||Frame.along(J.waist,J.chest,[0,-.2,-1]),behind=pose=='dash'?1:pose=='upper'?-.5:pose=='swipe'?.35:0;
 k.flesh(J.hip,J.waist,9.6,7,{n:1,front:[0,0,-1]});k.flesh(J.waist,lerp(J.waist,J.chest,.55),6.8,9.6,{n:1,k:.9,front:[0,0,-1]});k.flesh(lerp(J.waist,J.chest,.5),add(J.chest,T.dir([0,1,0])),11.5,13.5,{n:1,k:.8,front:[0,0,-1]});k.flesh(add(J.chest,T.dir([0,0,0])),lerp(J.neck,J.head,.35),5.4,4.4,{n:1});
 // plates close over breast and waist like a bodice of black glass; one crack of light runs down it
 const C=T.move(0,len(sub(J.chest,J.waist)),0);both(s=>{k.blade(C.at(s*6.5,3,-4),T.at(s*1.2,-2,-4.4),7.6,T.dir([s*.35,.1,-1]),{bend:T.dir([s*1.4,0,-2.2]),edge:.6,tn:.7});k.blade(C.at(s*7,2,1),T.at(s*4,-3,1.5),7,T.dir([s,0,0]),{bend:T.dir([s*1.6,0,0]),edge:.5,tn:.5});
  k.blade(C.at(s*2,4,3),C.at(s*17,7.5,2),8,T.dir([0,.8,-.6]),{bend:T.dir([0,3,0]),edge:1,tn:.7,point:.15})});
 const cr=[C.at(.6,1,-6.4),C.at(-.7,-3,-7),C.at(.5,-6,-6.6),C.at(0,-10,-5.4)];for(let i=1;i<4;i++)k.bar(cr[i-1],cr[i],1-i*.15,i==1?()=>()=>[...WHITE,1]:hot,{hd:2,d:.6});
 const z=weak?.5:1,B=T.dir([0,-.35,1]);k.tongues([[C.at(-3.5,3,4),T.dir([-.5,.9,.5]),15*z,6.4,B],[C.at(3.5,1.5,4),T.dir([.5,.9,.5]),13*z,6,B],[C.at(0,-5,4.6),T.dir([0,.6,1]),12*z,5.6,B],[T.at(0,0,4),T.dir([.1,.4,1]),9*z,5,B]]);
 // the train: two long tails of black cloth, torn along the lower edge
 if(five){// it falls from the waist in broad panels and only then drags over the ground, wide like the hem of a bride
  const up=pose=='upper',lie=y=>up?y:Math.max(1.3,y),h=J.waist[1]-1,z=J.waist[2]+3.4;for(const[u,l,w]of[[-1,.8,8.5],[-.5,1.05,9],[0,.92,9.5],[.5,1.12,9],[1,.74,8.5]]){const x=J.waist[0]+u*4,b=behind,dy=Math.abs(u)*.5,q=1-Math.abs(u)*.62,p=[[x,h+dy,z-Math.abs(u)*2.4],[x+u*6,lie(h-11+b*8),z+(7+b*9)*q],[x+u*11,lie(b>0?h-24+b*18:up?h-30:dy+1.3),z+(up?9:19+b*8)*q],[x+u*14,lie(b>0?h-28+b*21:up?h-46:dy+1.1),z+(up?10:19+b*8+17*l)*q]];
   k.ribbon(p.slice(0,3),[5,w,w*1.05],[u*1.1,.45,1-Math.abs(u)*.5],{fold:u?12:16,edge:.3,tn:.25+Math.abs(u)*.3});k.cloth(add(p[2],[0,.2,-1]),p[3],w,[u*.2,1,.1])}}
 else both(s=>{const l=s>0?1:1.15,a=add(J.hip,[s*3,3,4]),f=weak?1:0,p=[a,add(a,[s*5,-12+behind*10,13*l]),add(a,[s*9,-24+behind*21+f*6,29*l]),add(a,[s*10,-28+behind*30+f*11,45*l])].map((v,i)=>pose=='upper'?v:[v[0],Math.max(1.6,v[1]),v[2]]);k.ribbon(p,[7,10,8,2],[s*.6,1,0],{fold:16,edge:.7,tn:.3});for(let i=0;i<3;i++)for(const u of[.25,.75]){const q=lerp(p[i],p[i+1],u);k.cloth(q,add(q,[s*2,-Math.max(2,Math.min(pose=='upper'?12:q[1]-1,15-i*2-u*4)),7]),5,[s,0,0])}});
 both(s=>{for(const[q,l]of[[-3.6,17],[1.4,21]])k.cloth(add(J.hip,[s*4.4,3,q]),add(J.hip,[s*(7+behind*2),3-l*(1-behind*.7),q+3+behind*l*.8]),5,[s,0,q<0?-.7:.2])});
 both(s=>{const n=s>0?0:1,hp=add(J.hip,[s*4.6,-1,0]),foot=J.foot[n],heel=add(foot,J.heel[n]),kneel=weak&&s<0,[kn,an]=reach(hp,heel,20,20,kneel?[-.4,-.7,-1]:[s*J.pole,.15,-1]),o=unit([s*.8,0,-.5]),toe=unit(pose=='dash'?[0,-.2,1]:pose=='upper'?[0,-1,-.2]:kneel?[0,-.2,1]:[s*.18,-.05,-1]),ball=pose=='dash'||pose=='upper'?add(an,mul(toe,6)):foot;
  k.flesh(hp,kn,8.4,5.2,{n:2});k.flesh(kn,an,5.4,3,{n:2});k.seam(kn,sub(an,kn),5.4);k.blade(add(hp,[s*1.6,3,-2]),add(kn,mul(o,2.6)),7.6,o,{bend:mul(o,2.2),edge:.8,tn:.7});k.blade(add(kn,add(mul(unit(sub(hp,kn)),4),mul(o,1.4))),add(an,mul(o,1.4)),5,o,{bend:mul(o,1),edge:.8,tn:.5});
  // a narrow foot on its toes, three claws
  k.bar(an,ball,3,facet,{rim:2,d:3.4});k.bar(ball,add(ball,mul(toe,3.4)),4.2,facet,{rim:2,d:2.4,front:[0,-1,0]});const side=unit(cross(toe,[0,1,.01]));for(const x of[-1.5,0,1.5]){const a=add(add(ball,mul(toe,3)),mul(side,x));k.ribbon([a,add(a,add(mul(toe,x?4:5),[0,-.6,0]))],[2,0],[0,1,0],{fold:35,edge:.8,point:.45,hd:3,full:1})}
  // arms
  const sh0=C.at(s*8.2,2.6,0),hit=J.strike&&s>0,[e,h]=reach(sh0,J.hand[n],16,17,[s*(hit?.5:1),hit?-.4:J.arm[0],hit?1:J.arm[1]]),q=unit([s,.2,-.2]);
  k.flesh(sh0,e,5.4,3.8,{n:1});k.flesh(e,h,4,2.8,{n:1});k.seam(e,sub(h,e),4.2);k.blade(add(e,mul(unit(sub(e,h)),-1)),add(e,mul(unit(sub(e,h)),8)),3.6,q,{edge:1,point:.3});k.blade(add(e,mul(q,1)),add(h,mul(q,1.6)),4.8,q,{edge:.8,tn:.6});k.blade(add(sh0,mul(q,1.4)),add(e,mul(q,1.6)),5.6,q,{edge:.6,tn:.7});
  const g=hit?(J.strike==1?Frame.along(h,add(h,[1,.2,.1]),[0,-.1,-1]):J.strike==2?five?Frame.along(h,add(h,[.42,1,-.1]),[-.12,.1,-1]):Frame.along(h,add(h,[.2,1,-.35]),[0,-.2,-1]):Frame.along(h,add(h,[.8,.1,-.75]),[-.7,-.1,-.7])):pose=='dash'?Frame.along(h,add(h,[-.35,-.25,1]),[-.9,-.2,0]):pose=='swipe'?Frame.along(h,add(h,[-.6,-.6,.5]),[.4,-.3,-1]):weak?Frame.along(h,add(h,[s*.5,-.5,-.8]),[-s,-.1,0]):pose=='upper'?Frame.along(h,add(h,[-.4,-.7,.5]),[.3,-.3,-1]):Frame.along(h,add(h,[s*.25,-1,-.1]),[-s*.75,0,-.75]);
  const rad=22.5,p=[];for(let i=0;i<=8;i++){const a=(-28+i*19)*R;p.push(g.at(0,rad*(Math.sin(a)+.47),rad*(Math.cos(a)-Math.cos(28*R))))}k.scythe(p,g.at(0,rad*.47,-rad*Math.cos(28*R)));k.box(g,[0,.4,0],[4.2,4.4,4.2],facet,{rim:1});if(hit)k.tip=p[8];
  for(const[t,l]of[[.1,14],[.6,12]]){const a=lerp(e,h,t),d=behind>0?l*(1-behind*.5):weak?Math.min(l,a[1]-1):l;k.cloth(a,add(a,[s*1.5,-d,3+behind*l]),4.2,[s*.3,0,-1])}});
 if(J.strike)k.slash={fwd:five&&J.strike==2?[1,0,-.45]:undefined,o:J.strike==1?[4,48,-8]:J.strike==2?(five?[8,42,-16]:[4,34,-6]):[2,36,-4],tip:k.tip,sweep:[0,140,120,110][J.strike],w:[0,10,9,9][J.strike]};
 // the head, and the sun behind it. The second carries the sun in its throat instead
 const H=new Frame(J.head).turn(...J.turn);if(kind!=2&&!five){const r=16.5,D=H.move(0,3.5,11).turn(kind==3?-8:-6,0,0);k.box(D,[0,0,0],[r*2,r*2,1],sun(),{hd:1})}
 face(k,H,C,kind,open,{wild:Math.max(0,behind),lamps:!weak});return k.end()}
Bride.prototype.scythe=function(p,c){const W=[3.6,5.8,7.4,8.2,8,6.8,4.8,2.2];for(let i=0;i<8;i++){const w=W[i],a=p[i],b=p[i+1],n=unit(sub(c,lerp(a,b,.5)));this.bar(a,b,1.6,facet,{d:w,front:n,rim:2,over:.9});const e=mul(n,w*.5+.3);this.bar(add(a,e),add(b,e),.9,i>5?()=>()=>[...WHITE,1]:hot,{hd:1,d:1.4,front:n,over:.5});
 if(i<7){const o=mul(n,-w*.24);this.bar(add(a,o),add(b,o),2.8,facet,{d:w*.45,front:n,rim:2,over:.8})}if(i==2||i==5){const q=add(lerp(a,b,.5),mul(n,-w*.4)),t=unit(sub(a,b));this.blade(q,add(add(q,mul(n,-6)),mul(t,5)),3.6,unit(cross(t,n)),{edge:1,point:.3})}}};
/** The pool it rises from and the portal it leaps out of, both as her sun: a black disk with a burning rim. */
export function gate(kind){const k=new Kit('gate',3);if(kind=='pool')k.box(new Frame([1,.2,4]),[0,0,0],[62,1,62],sun('up'),{hd:1});else k.box(new Frame([0,33,27]),[0,0,0],[66,66,1],sun(),{hd:1});return k.done()}
