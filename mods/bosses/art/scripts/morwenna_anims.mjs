// Morwenna's animations. Angles in degrees in Blockbench's own axes: she faces -z, so a negative turn about x leans what
// stands above a pivot forward and lets what hangs below it trail behind her.
const N=(len,n,f)=>[...Array(n+1)].map((_,i)=>{const t=+(len*i/n).toFixed(4);return[t,f(i==n?0:t)]});
/** A wave that runs f times in the loop, starting at phase ph. */
const W=(t,L,ph=0,f=1)=>Math.sin(t/L*2*Math.PI*f+ph);
const fix=v=>Array.isArray(v)?v.map(x=>+x.toFixed(3)):+v.toFixed(3);
/** keys from {bone: {r|p|s: t=>value}} */
function loop(L,bones,n=24){return{length:L,loop:'loop',keys:Object.fromEntries(Object.entries(bones).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,f])=>[c,Array.isArray(f)?f:N(L,n,t=>fix(f(t)))]))]))}}
/** A ring that spreads from under her and is gone at the edge: its size runs from a to 1, and the step back is instant. */
function spread(L,offset,times=1,a=.3){const P=L/times,ks=[],start=offset*P,size=t=>a+(1-a)*((((t-start)%P)+P)%P)/P;
 ks.push([0,+size(0).toFixed(3)]);for(let k=0;k<=times;k++){const t=+(start+k*P).toFixed(3);if(t>.002&&t<L-.002)ks.push([+(t-.001).toFixed(3),1],[t,a])}
 ks.push([L,+size(0).toFixed(3)]);return{s:ks}}
const sides=[['left',-1],['right',1]];

/** She stands: a slow breath. The arms rise as at a blessing, her head turns, the drowned grasp. */
function idle(){const L=8,b={},v=(x,y,z,ph=0,f=1)=>t=>{const k=W(t,L,ph,f);return[x*k,y*k,z*k]};
 b.chest={p:v(0,.4,0),r:v(1,1.5,.6,.6)};b.head={r:v(2,4,2,1.4)};b.neck={r:v(-1.5,0,0,1)};
 b.train_2={r:v(0,3,0,-1)};b.train_3={r:v(0,6,0,-2)};
 b.eclipse={s:t=>1+.04*W(t,L),p:v(0,.8,0,-1.2)};b.sun_corona={s:t=>1+.025*W(t,L,.4,3)};
 for(const[n,s]of sides){b['arm_'+n]={r:v(0,0,s*3)};b['forearm_'+n]={r:v(0,0,s*3,-.8)};b['hand_'+n]={r:v(5,0,s*4,-1.6)};b['sleeve_'+n]={r:v(3,0,-s*3,-1.4)};
  b['hair_'+n]={r:v(1,0,s,.4)};b['hair_'+n+'_2']={r:v(2,0,s*2,-.6)}}
 b.hair_back_2={r:v(2,0,1.5,-.8)};b.skirt_mid={r:v(.4,0,.5,-.5)};b.skirt_low={r:v(.3,1,0,-1.2)};
 for(let i=0;i<6;i++){b['lantern_'+i]={r:v(4,0,6,i*1.3)};b['flame_'+i]={s:t=>1+.07*W(t,L,i*2.1,7)+.04*W(t,L,i,13)}}
 for(let i=0;i<7;i++){const f=1+(i%3==0);b['drowned_'+i]={p:t=>[0,3.2*W(t,L,i*1.9),0],r:v(9,0,7,i*2.3,f)}}
 for(let i=0;i<3;i++){b['faithful_'+i]={r:v(7,0,0,-i*.5)};b['ripple_'+i]=spread(L,i/3)}
 return loop(L,b,32)}

/** She glides, and her pool with her: no step, no bob. She leans a little into the way; everything soft hangs back and
 * follows late. The drowned are dragged, go under and come up again ahead. */
function glide(){const L=6,b={},w=(ph=0,f=1)=>t=>W(t,L,ph,f),r=(x,y,z,ax=0,ay=0,az=0,ph=0,f=1)=>({r:t=>{const k=W(t,L,ph,f);return[x+ax*k,y+ay*k,z+az*k]}});
 b.body=r(-4,0,0,.5,0,.8);b.chest={...r(-1,0,0,.4,1,0,-.8),p:t=>[0,.25*W(t,L,0,2),0]};b.neck=r(1.5,0,0);b.head=r(3,0,0,0,1.5,.8,-1.4);
 b.skirt_top=r(-.8,0,0,.3,0,0,-.5,2);b.skirt_mid=r(-1.8,0,0,.6,0,.6,-1,2);b.skirt_low=r(-3,0,0,.7,1.2,0,-1.8,2);b.rose=r(-1.2,0,0,.8,0,0,-1.2,2);
 b.train=r(1,0,0,.6,2.5,0,0);b.train_2=r(0,0,0,.8,5,0,-1.1);b.train_3=r(0,0,0,.8,9,0,-2.2);
 b.eclipse={p:t=>[1.2*W(t,L,-1.6),.6*W(t,L,-.6,2),2.5],s:t=>1+.015*W(t,L)};b.sun_corona={s:t=>1+.025*W(t,L,.4,3)};
 for(const[n,s]of sides){b['arm_'+n]=r(-7,0,-s*5,1.2,0,s*1.2,-.6);b['forearm_'+n]=r(-4,0,-s*2,1.5,0,s*1.5,-1.4);b['hand_'+n]=r(-5,0,0,3,0,s*3,-2.2);
  b['sleeve_'+n]=r(-19,0,-s*2,4,0,s*2,-2,2);b['hair_'+n]=r(-2.5,0,s,1,0,s*.8,-1,2);b['hair_'+n+'_2']=r(-9,0,s,3,0,s*1.5,-2,2)}
 b.hair_back=r(-5,0,0,1.2,0,1,-.8,2);b.hair_back_2=r(-12,0,0,3.5,0,1.8,-2,2);b.veil=r(-4,0,0,1.5,0,0,-1.6,2);
 for(let i=0;i<6;i++){b['lantern_'+i]=r(-19,0,0,5,0,3,i*1.1,2);b['flame_'+i]={s:t=>1+.07*W(t,L,i*2.1,5)+.04*W(t,L,i,9)}}
 // each hand: most of the time it is pulled along, then it goes under and rises again where it was
 const sm=u=>u*u*(3-2*u),ramp=(x,a,c)=>sm(Math.max(0,Math.min(1,(x-a)/(c-a))));
 [13,8,15,11,10,7,10].forEach((h,i)=>{const u=t=>(t/L+i*3/7)%1,down=t=>ramp(u(t),.62,.76)-ramp(u(t),.84,1),back=t=>ramp(u(t),0,.62)*(1-ramp(u(t),.74,.82));
  b['drowned_'+i]={p:t=>[0,-(h+10)*down(t),5*back(t)],r:t=>[16*back(t)-8*down(t),0,4*W(t,L,i*2.3,2)]}});
 for(let i=0;i<3;i++){b['faithful_'+i]=r(6,0,0,3,0,0,-i*2.1);b['ripple_'+i]=spread(L,i/3,2)}
 return loop(L,b,48)}

export function animate(m){
 // shut: the protected state of the concept. The veil comes forward before her face and she bows.
 const shut={length:1,loop:'loop',keys:{neck:{r:[[0,[-6,0,0]]]},veil:{p:[[0,[0,0,-11.8]]]}}};
 m.anims={idle:idle(),walk:glide(),shut};
 // the hand and the pool on their own
 const ring=(L,n)=>Object.fromEntries([...Array(n)].map((_,i)=>[n>1?'ripple_'+i:'ripple',spread(L,i/n)]));
 const grasp=t=>[9*Math.sin(t/4*2*Math.PI),0,7*Math.sin(t/4*4*Math.PI)];
 m.partAnims={
  morwenna_hand:{idle:{length:4,loop:'loop',keys:{hand:{p:N(4,16,t=>fix([0,2*W(t,4),0])),r:N(4,16,t=>fix(grasp(t)))},...ring(4,1)}},
   rise:{length:1.4,loop:'hold',keys:{hand:{p:[[0,[0,-28,0]],[.5,[0,-20,0]],[1,[0,1.5,0]],[1.4,[0,0,0]]],r:[[0,[0,-60,0]],[1,[-10,0,0]],[1.4,[0,0,0]]]},ripple:{s:[[0,.1],[1.4,1]]}}},
   sink:{length:1,loop:'hold',keys:{hand:{p:[[0,[0,0,0]],[.2,[0,1.5,0]],[1,[0,-28,0]]],r:[[0,[0,0,0]],[1,[18,30,0]]]},ripple:{s:[[0,.5],[1,1]]}}}},
  morwenna_pool:{idle:{length:8,loop:'loop',keys:ring(8,3)}}};
}
