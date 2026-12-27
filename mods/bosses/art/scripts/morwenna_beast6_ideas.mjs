// Sixth round for the beast of the eclipse (#354): the same head, scythes and crouch, but the body tells that it was a woman.
// a: her wedding gown, burned into her. b: her arms and hands, out of which the scythes grew. c: what is best of both.
// node morwenna_beast_sheet.mjs <dir> beast6_a beast6_b beast6_c beast6_overview draws it.
import{sh,mix}from'../../../mob-affixes/art/scripts/kit.mjs';import{hair}from'./morwenna.mjs';
import{Frame,RIM,reach,add,sub,mul,dot,cross,len,unit,lerp,hot,ember,both}from'./morwenna_beast_ideas.mjs';
import{facet,tone}from'./morwenna_beast2_ideas.mjs';import{Bride,face,POSE,metal,TEAR,BREAKS}from'./morwenna_beast4_ideas.mjs';

const R=Math.PI/180,NONE=[0,0,0,0,0],WHITE=[255,240,214],SILVER=[118,114,122],noise=(w,h,r)=>[...Array(w*h)].map(()=>r()),flat=f=>f=='up'||f=='down';
// ---- what she wore
/** The cloth of her gown, charred: deep folds, the row of old silver thread from the bride's hem, and below it a torn edge that
 * still burns. hem: how much of it is torn; thread: with the silver row. */
const dress=(hem=3,thread=1)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*4),torn=[...Array(w)].map((_,x)=>hem?Math.floor(r()*hem*2+(x%5<2?hem:0)):0);
 return(x,y)=>{if(flat(f))return[...tone(.2),0];const left=h-1-torn[x]-y;if(hem&&left<0)return NONE;if(hem&&left<1)return[...(g[y*w+x]>.6?RIM[1]:RIM[2]),1];if(hem&&(x==0||x==w-1))return[...sh(RIM[y>h*.6?2:3],y%13>10?.6:1),1];if(hem&&left<2)return[92,24,22,1];
  if(thread&&h>9&&h-y>>1==hem+5&&x%7<5)return[...sh(SILVER,.75+g[y*w+x]*.2),0];return[...sh(tone([.78,.42,.12,.3][((x>>1)+o)%4]),(y==0?1.3:1)*(.88+g[y*w+x]*.22)),0]}};
/** The bodice: closed up to the throat, two seams that follow the waist, and a lacing in front through which the fire shows. */
const bodice=(y0,lace=1)=>(f,w,h,r,c)=>{const base=dress(0,0)(f,w,h,r),g=noise(w,h,r);return(i,j)=>{if(f!='north'){const v=base(i,j);return f=='south'||flat(f)||j?v:[...sh(SILVER,.6),0]}
  const x=c.size[0]*(1-(i+.5)/w)-c.size[0]/2,a=Math.abs(x),y=y0+c.size[1]*(1-(j+.5)/h),n=g[j*w+i],z=((y/2.1)%1+1)%1,s=Math.abs(z*2-1);
  if(lace&&a<1.5){if(Math.abs(s-a/1.5)<.2)return[...sh(SILVER,.95),0];if(a<.95)return[...(a<.35?(n>.5?RIM[0]:RIM[1]):RIM[3]),1]}if(lace&&a<1.95)return[...sh(SILVER,a<1.7?.8:.5),0];
  const line=c.size[0]*.33+Math.abs(z-.5)*.2;if(Math.abs(a-line)<.22)return[126,34,32,1];const v=(x*x*.05+y*.55+Math.sin(a*1.7)*.6)%2.4;return Math.abs(v-1.2)<.16&&a>2.3?[...sh([86,64,70],.9+n*.3),0]:[...sh(tone(.42+(a<line?.2:0)),.88+n*.24),0]}};
/** What is left of her veil: thin dark gauze with holes burned into it. burn: how far the holes reach up. */
const gauze=(burn=.3,end=1)=>(f,w,h,r)=>{const g=noise(w,h,r),o=Math.floor(r()*3),holes=[...Array(5)].map(()=>[r()*w,h*(1-r()*burn*1.6),1+r()*w*.17]),torn=[...Array(w)].map(()=>end?Math.floor(r()*h*.16):0);
 return(x,y)=>{if(flat(f))return NONE;const left=h-1-torn[x]-y;if(left<0)return NONE;if(end&&left<1)return[...RIM[2],1];if(burn)for(const[a,b,q]of holes){const d=Math.hypot(x+.5-a,(y+.5-b)*.7);if(d<q)return NONE;if(d<q+.7)return[...RIM[g[y*w+x]>.5?2:3],1]}
  const e=x==0||x==w-1;return[...sh([58,46,50],(e?1.35:[1,.72,.86][(x+o)%3])*(.9+g[y*w+x]*.16)),0]}};
/** Her skin below the sleeve, the same charcoal as her face, with cracks that lead to the blade. burn 0 to 1. */
const skin=(burn=.3)=>(f,w,h,r)=>{const g=noise(w,h,r),a=r()*w,s=(r()-.5)*.9,on=r()<burn;return(x,y)=>{const d=Math.abs(x+.5-a-s*(y-h/2)-Math.sin(y*.9)*.7);if(on&&h>5&&!flat(f)&&d<.55)return[...RIM[g[y*w+x]>.4?0:1],1];
  const k=(f=='north'||f=='up'?1:.84)*(.93+g[y*w+x]*.1);return[...sh([102,84,90],k),1]}};

class Woman extends Bride{
 /** Cloth from a down to b, w wide. */
 drape(a,b,w,front,mat,hd=2){const f=Frame.along(b,a,front),l=len(sub(b,a));this.box(f,[0,l/2,0],[w,l,.8],mat,{hd})}
 /** Her hand at the root of the blade. f: at the wrist, y towards the fingers, x out of the back of the hand. how: 'fused', the
  * fingers grown into the back of the blade along path; 'torn', the blade breaks out of the palm; 'folded', for a prayer. */
 herHand(f,s,how,path){const z=f.z;this.bar(f.at(0,-1,0),f.at(0,4.6,0),4.6,skin(.6),{d:1.9,front:f.x,hd:2});const tips=[];
  [-1.65,-.55,.55,1.65].forEach((q,i)=>{const l=[6,7.4,7,5.2][i],a=f.at(.3,4.2,q);let b,c;
   if(how=='fused'){const p=lerp(path[0],path[1],.75),e=lerp(path[1],path[2],i*.25);b=add(p,f.dir([1.5,0,q*1.15]));c=add(e,f.dir([1.1,0,q*1.3]))}
   else if(how=='torn'){b=f.at(2.2,4.2+l*.42,q*1.9);c=f.at(3.6+(i%2),4.2+l*.82,q*2.7)}
   else{b=f.at(0,4.2+l*.5,q*.95);c=f.at(-.3,4.2+l,q*.8)}
   this.bar(a,b,1.15,skin(0),{hd:2,d:1.15,front:f.x});this.bar(b,c,.9,skin(how=='fused'?1:0),{hd:2,d:.95,front:f.x});tips.push(c);
   if(i==2&&s>0)this.box(Frame.along(a,b,f.x),[0,len(sub(b,a))*.5,0],[1.7,.8,1.7],()=>()=>[176,172,182,0],{hd:2})});
  const t=f.at(.2,1.2,-2.2),u=how=='folded'?f.at(-.2,4.6,-3):f.at(1.2,4.4,-4.4);this.bar(t,u,1.2,skin(0),{hd:2,front:f.x});this.bar(u,how=='folded'?f.at(-.2,7,-2.2):f.at(1.8,6.8,-4.6),.9,skin(0),{hd:2,front:f.x});
  if(how!='folded')this.box(f,[0,4.6,0],[2.8,.8,3.2],ember);return tips}}

const MORE={
 rest:{hip:[0,31,9],waist:[0,37.4,7.4],chest:[.6,48.4,.8],neck:[.4,57.5,-4],head:[0,69.4,-9.6],turn:[-2,7,-12],foot:[[6,3,-9],[-6,3,7]],heel:[[0,4.4,4],[0,4.4,5]],pole:.16,hand:[[21,41.5,-17],[-24,47,-14]],arm:[-.35,.5],arm2:[-.1,.5]},
 swipe:{...POSE.swipe,heel:[[0,5.4,5],[0,5.4,6]],neck:[4,55.5,-11],head:[5,65,-17]},upper:{...POSE.upper,neck:[2,43,-4],head:[2,54,-7.5],hand:[[31,60,-13],[-20,18,-8]]},
 dash:{...POSE.dash,neck:[0,40,-9],head:[1,45.5,-19]},weak:{...POSE.weak,hand:[[27,25,-15],[-26,24,-9]],neck:[2,40,-7],head:[4,46.5,-15]},
 // kneeling, her hands together before her breast, the scythes folded round her
 pray:{hip:[0,20.5,6],waist:[0,27,4.8],chest:[0,38.6,1],neck:[0,47,-2.4],head:[0,58.4,-6.6],turn:[-12,5,-12],foot:[[6,2.4,24],[-6,2.4,24]],heel:[[0,1,-4],[0,1,-4]],pole:.2,hand:[[1.9,37.5,-14.5],[-1.9,37.5,-14.5]],arm:[-.8,.3]}};
export function woman(v,pose='rest',open=.3){const k=new Woman('beast6_'+v,61),gown=v!='b',hands=v!='a',J=MORE[pose],weak=pose=='weak',pray=pose=='pray',low=weak||pray,up=pose=='upper',dash=pose=='dash',swipe=pose=='swipe';k.cracks=[TEAR,...BREAKS];k.wild=1;
 const F=[0,0,-1],T=Frame.along(J.waist,J.chest,[0,-.2,-1]),L=len(sub(J.chest,J.waist)),C=T.move(0,L,0),H=new Frame(J.head).turn(...J.turn),count={};let n0=0;const mark=n=>{const c=k.m.bones[0].cubes.length;count[n]=c-n0;n0=c};
 // ---- a narrow waist, a fitted body, sloping shoulders
 k.flesh(J.hip,J.waist,9.4,6.4,{n:1,front:F});
 if(gown){const b=(y,h,w,d,lace)=>k.box(T,[0,y+h/2,0],[w,h,d],bodice(y,lace),{hd:3,rim:2});b(-1.6,5.4,6.4,5.6,1);b(3.4,5,8.2,6.2,1);b(8,L-5.5,10.8,7,1);b(L+2,2.6,11.4,6.2,0);
  k.blade(T.at(0,-.6,-3),T.at(0,-9,-4.4),7,F,{at:.2,root:.9,edge:.8,tn:.5});both(s=>k.box(C.turn(0,0,-s*19),[s*5.4,3.6,.2],[7,2.4,5.6],dress(0,0),{hd:2,rim:1}))}
 else{k.flesh(T.at(0,-.5,0),T.at(0,6,0),6.2,8,{n:1,k:.85,front:F});k.flesh(T.at(0,5,0),C.at(0,3.4,0),10.4,10.8,{n:1,k:.66,front:F});
  both(s=>{k.blade(C.at(s*5.4,3.6,-3.2),T.at(s*1,-2.5,-3.4),6.4,T.dir([s*.35,.1,-1]),{bend:T.dir([s*.9,0,-1.3]),edge:.6,tn:.7});k.blade(C.at(s*5.6,2.4,1.6),T.at(s*3,-3,1.6),6,T.dir([s,0,.3]),{bend:T.dir([s*.8,0,0]),edge:.4,tn:.5});k.box(C.turn(0,0,-s*21),[s*5.2,3.6,.2],[6.6,2.2,4.8],facet,{hd:2,rim:1})});
  const cr=[C.at(.5,2,-4.9),C.at(-.6,-2.4,-5.3),C.at(.4,-6,-4.9),C.at(0,-10,-4)];for(let i=1;i<4;i++)k.bar(cr[i-1],cr[i],.9-i*.12,i==1?()=>()=>[...WHITE,1]:hot,{hd:2,d:.6})}
 // ---- a long neck, closed in by the high collar of the gown or bare and slender
 const nk=C.at(0,2,.6),nh=k.pt(H,0,4,4.6);k.bar(nk,nh,3.4,gown?facet:skin(1),{hd:gown?1:2,rim:2,front:F});
 if(gown){const N=Frame.along(nk,nh,F);k.box(N,[0,3.4,0],[5.4,4.6,5.4],bodice(0,0),{hd:3,rim:1});k.box(N,[0,5.8,0],[5.9,.7,5.9],metal,{hd:2})}mark('body');
 // ---- the hang of all cloth: straight down, or away from where she is going
 const hang=dash?-72:swipe?-16:0,W=new Frame(add(J.waist,[0,-.6,.6])).turn(hang,0,swipe?-8:0),avail=J.waist[1]-1.4,free=up||dash;
 const at=(th,r,drop)=>{const a=th*R,over=free?0:Math.max(0,drop-avail);r+=over*.75;const p=W.at(Math.sin(a)*r,-Math.min(drop,free?99:avail),-Math.cos(a)*r*.9);return free?p:[p[0],Math.max(.9+Math.abs(th)%7*.08,p[1]),p[2]]},out=th=>W.dir([Math.sin(th*R),.25,-Math.cos(th*R)]);
 if(gown){// two tiers as on the bride: a short one over the hips, a long one to the ground. Open before the legs
  const full=v=='a';for(const th of full?[-50,50,-88,88,-130,130,180]:[-58,58,-112,112,180])k.drape(at(th,3,0),at(th,9.4,12+Math.abs(th)%5),full?8.4:9.4,out(th),dress(3,1));
  for(const th of full?[-62,62,-94,94,-126,126,-156,156,180]:[-70,70,-108,108,-146,146,180]){const b=Math.abs(th),e=30+b%9*.6,m=at(th,8,9),w=full?10:12;k.drape(m,at(th,16.5+b*.02,e),w,out(th),dress(b>125?0:5,b<=125));
   if(b>125){const a=at(th,16.5+b*.02,e-.4),l=b>170?22:b>150?17:11;k.drape(a,free?at(th,20,e+l):add(a,[Math.sin(th*R)*l*.7,-.2,l]),w,free?out(th):[0,1,0],dress(6,1))}}}
 else{both(s=>{for(const[x,z,l]of[[5.2,0,14],[3,5.5,24]]){const a=add(J.hip,[s*x,2,z]);k.drape(a,free?add(a,W.dir([s*2,-l,z*.3])):add(a,[s*2.6,-Math.min(l,a[1]-1),z*.5]),4.6,[s,0,z*.25],dress(5,0))}})}mark('skirt');
 // ---- legs: long, smooth, on the tips of her toes as in her dance
 both(s=>{const n=s>0?0:1,hp=add(J.hip,[s*3.8,-1,0]),foot=J.foot[n],heel=add(foot,J.heel[n]),kneel=pray||weak&&s<0,[kn,an]=reach(hp,heel,...(pray?[19,20]:pose=='rest'?[17,17]:[19,19]),kneel?pray?[s*.2,-.8,-.5]:[-.4,-.7,-1]:[s*J.pole,.15,-1]),toe=unit(dash?[0,-.2,1]:up?[0,-1,-.2]:kneel?[0,-.1,1]:[s*.12,-.75,-.62]),o=unit([s*.5,0,-.8]);
  k.flesh(hp,kn,6.6,4.4,{n:1});k.flesh(kn,an,4.8,2.6,{n:1});k.seam(kn,sub(an,kn),4.2);if(!pray)k.blade(add(hp,mul(o,2)),add(kn,mul(o,2.4)),6.2,o,{bend:mul(o,1.6),edge:.7,tn:.7});k.blade(add(kn,add(mul(unit(sub(hp,kn)),2),mul(o,1.6))),add(an,mul(o,.8)),4,o,{bend:mul(o,.7),edge:.7,tn:.6});
  const ball=add(an,mul(toe,6.5));k.bar(an,ball,2.7,facet,{rim:2,d:3});k.ribbon([ball,add(ball,mul(kneel||free?toe:unit([s*.1,-.5,-.85]),4.6))],[3.6,0],kneel?[0,-1,0]:[0,1,-.6],{fold:30,edge:.9,point:.35,hd:3,full:1})});mark('legs');
 // ---- arms
 const ends=[];both(s=>{const n=s>0?0:1,sh0=C.at(s*7.2,2.2,0),hit=J.strike&&s>0,ar=s<0&&J.arm2||J.arm,[e,h]=reach(sh0,J.hand[n],16,16,[s*(hit?.5:1),hit?-.4:ar[0],hit?1:ar[1]]),dn=unit(sub(h,e));
  if(gown){k.bar(sh0,lerp(sh0,e,.86),4.3,dress(0,0),{rim:2,hd:2});k.bar(lerp(sh0,e,.74),lerp(e,h,.16),4.9,dress(2,0),{rim:2,hd:2})}else{k.flesh(sh0,e,4.4,3.2,{n:1});k.blade(add(sh0,[s*1.2,1,0]),add(e,[s*1,0,-.4]),4,unit([s,.2,-.3]),{edge:.7,tn:.6})}
  if(hands){k.bar(e,lerp(e,h,.55),3.2,skin(.6),{hd:2,d:2.9});k.bar(lerp(e,h,.5),h,2.5,skin(1),{hd:2,d:2.2})}else{k.flesh(e,h,3.6,2.6,{n:1});k.seam(e,dn,3.8);k.blade(add(e,[s*1.2,0,-.6]),add(h,[s*.8,0,-.6]),3.8,unit([s,.2,-.4]),{edge:.8,tn:.6})}
  // torn sleeves: open from the elbow like those of the bride
  if(gown)for(const[t,l,w,z]of v=='a'?[[-.28,11,4.4,1],[-.04,19,5.4,1.4],[.16,23,5,.6],[.34,14,3.8,.2]]:[[-.12,14,4.8,1.2],[.1,22,5,.6],[.28,13,3.8,.2]]){const a=t<0?lerp(e,sh0,-t):lerp(e,h,t),d=free&&!up?W.dir([s*2,-l*.8,z]):[s*1.2,-Math.max(2,Math.min(l,a[1]-(up?-20:1))),swipe?l*.4:z];k.drape(add(a,[0,-1,z]),add(a,d),w,[s*.55,0,-1],dress(5,0))}
  const g=hit?(J.strike==1?Frame.along(h,add(h,[1,.2,.1]),[0,-.1,-1]):J.strike==2?Frame.along(h,add(h,[.42,1,-.1]),[-.12,.1,-1]):Frame.along(h,add(h,[.8,.1,-.75]),[-.7,-.1,-.7])):pray?Frame.along(h,add(h,[s*.72,-.66,-.4]),[-s*.7,-.66,-.3]):dash?Frame.along(h,add(h,[-.35,-.25,1]),[-.9,-.2,0]):swipe?Frame.along(h,add(h,[-.6,-.6,.5]),[.4,-.3,-1]):weak?Frame.along(h,add(h,[s*.5,-.5,-.8]),[-s,-.1,0]):up?Frame.along(h,add(h,[-.4,-.7,.5]),[.3,-.3,-1]):s<0?Frame.along(h,add(h,[-.62,-.55,-.2]),[.55,-.75,-.35]):Frame.along(h,add(h,[.3,-1,-.15]),[-.7,-.1,-.75]);
  const rad=22.5,b=g.move(0,hands&&!pray?2.6:0,0),p=[];for(let i=0;i<=8;i++){const a=(-28+i*19)*R;p.push(b.at(0,rad*(Math.sin(a)+.47),rad*(Math.cos(a)-Math.cos(28*R))))}k.scythe(p,b.at(0,rad*.47,-rad*Math.cos(28*R)));if(hit)k.tip=p[8];
  if(!hands)k.box(g,[0,.4,0],[3.8,4,3.8],facet,{rim:1});else{const face=g.x[2]<0?1:-1,hf=pray?Frame.along(h,add(h,[-s*.12,1,-.28]),[-s,0,0]):new Frame(g.at(face*1.1,-.6,0),mul(g.x,face),g.y,mul(g.z,face));
   const q=pray?new Frame(h,[s,0,0],hf.y,unit(cross([s,0,0],hf.y))):hf;k.herHand(q,s,pray?'folded':s>0?'torn':'fused',p);ends.push(q.at(0,4,0))}});mark('arms');
 if(ends.length)k.hands=ends.reverse();
 if(J.strike)k.slash={fwd:J.strike==2?[1,0,-.45]:undefined,o:J.strike==1?[4,48,-8]:J.strike==2?[8,42,-16]:[2,36,-4],tip:k.tip,sweep:[0,140,120,110][J.strike],w:[0,10,9,9][J.strike]};
 // ---- the head, and what falls from it
 const wild=dash?1:swipe?.35:0;face(k,H,C,5,open,{wild,lamps:!low,back:0,fall:gown&&!hands?[1]:[]});mark('head');
 const away=dash?[0,8,26]:swipe?[-4,3,9]:[0,0,0];
 if(gown)for(const[x,l,w]of[[-5,19,4.6],[-2.6,27,4.8],[0,31,5],[2.6,25,4.8],[5,21,4.6]]){const a=k.pt(H,x*.8,12.9,3),b=k.pt(H,x*1.12,8.5,8.4-Math.abs(x)*.25),c=add(C.at(x*.62,6,6.6-Math.abs(x)*.3),mul(away,.45)),d=add(C.at(x*1.05,2.5-l,9.6),mul(away,1.3));if(!up)d[1]=Math.max(1.5,d[1]);const f=[x*.12,.2,1];k.drape(a,b,w,add(f,[0,1,0]),gauze(0,0),2);k.drape(b,c,w*.9,f,gauze(.1,0),2);k.drape(c,d,w*1.05,f,gauze(.34,1),2)}
 // long loose hair: down her back, and over one shoulder
 const strand=(pts,w)=>{for(let i=1;i<pts.length;i++)i<pts.length-1?k.bar(pts[i-1],pts[i],w,hair,{d:1.3,rim:2}):k.ribbon([pts[i-1],pts[i]],[w*1.1,0],i>0?[0,0,pts[i][2]>J.waist[2]?1:-1]:F,{edge:.4,tn:.3,full:1})};
 if(v!='a'){const front=v=='b'?[[5.4,3.4,0],[4,5.4,-6]]:[[5,4.6,-3]];for(const[x,z,l]of front)strand([k.pt(H,5,6,3.4),C.at(x+1,4,-4.4),C.at(x,-5,-6-z*.1),C.at(x-.6,-14+l,-5.6)],3);
  if(v=='b')for(const[x,l]of[[-5,14],[-2.4,22],[.6,26],[3.4,18]]){const m=mul(away,.5);strand([k.pt(H,x*.8,6,6.4),add(C.at(x*1.25,1,7),mul(m,.5)),add(C.at(x*1.45+Math.sin(l)*1.2,1-l*.55,8.4),m),add(C.at(x*1.6,1-l*1.05,8),mul(m,2.2))].map(p=>[p[0],Math.max(1.5,p[1]),p[2]]),4)}}
 mark('hair');k.chest=C.at(0,-4,-4);k.count=count;const m=k.end();return Object.assign(m,{chest:k.chest,hands:k.hands,count,elbow:J.hand})}
