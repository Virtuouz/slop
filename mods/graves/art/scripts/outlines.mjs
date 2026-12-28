// Outlines of the graves and of the merchants, three for each concept, beside a player.   OUT=<folder> node outlines.mjs
// Shapes are given in blocks, x to the right, y up from the ground.
import fs from'node:fs';import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{text}from'./lib.mjs';
const OUT=process.env.OUT||'./',S=84,CW=520,CH=440,BASE=352,INK=[26,26,32,255],HOLE=[222,223,218,255],PALE=[120,150,164,255];
class Sheet{constructor(c,r){this.W=CW*c;this.H=CH*r;this.o=new Uint8ClampedArray(this.W*this.H*4);for(let i=0;i<this.W*this.H;i++)this.o.set(HOLE,i*4)}
 at(cx,cy){this.ox=cx*CW;this.oy=cy*CH+BASE;for(let x=20;x<CW-20;x++)this.o.set([150,150,146,255],((this.oy+1)*this.W+this.ox+x)*4);
  this.base=1.1;this.poly([[-.25,0],[.25,0],[.25,.7],[.5,.7],[.5,1.4],[.25,1.4],[.25,1.88],[-.25,1.88],[-.25,1.4],[-.5,1.4],[-.5,.7],[-.25,.7]],[128,130,130,255]);this.base=3.7}
 px(p){return[this.ox+(p[0]+this.base)*S,this.oy-p[1]*S]}
 poly(pts,c=INK){const P=pts.map(p=>this.px(p)),y0=Math.max(0,Math.floor(Math.min(...P.map(p=>p[1])))),y1=Math.min(this.H-1,Math.ceil(Math.max(...P.map(p=>p[1]))));
  for(let y=y0;y<=y1;y++){const X=[];P.forEach((a,i)=>{const b=P[(i+1)%P.length];if((a[1]<=y+.5)!=(b[1]<=y+.5))X.push(a[0]+(y+.5-a[1])/(b[1]-a[1])*(b[0]-a[0]))});X.sort((a,b)=>a-b);for(let i=0;i+1<X.length;i+=2)for(let x=Math.max(0,Math.round(X[i]));x<Math.min(this.W,Math.round(X[i+1]));x++)this.o.set(c,(y*this.W+x)*4)}return this}
 line(pts,w=.08,c=INK,w2=w){const n=pts.length-1;for(let i=0;i<n;i++){const[a,b]=[pts[i],pts[i+1]],d=Math.hypot(b[0]-a[0],b[1]-a[1])||1,u=[-(b[1]-a[1])/d/2,(b[0]-a[0])/d/2],p=w+(w2-w)*i/n,q=w+(w2-w)*(i+1)/n;this.poly([[a[0]+u[0]*p,a[1]+u[1]*p],[b[0]+u[0]*q,b[1]+u[1]*q],[b[0]-u[0]*q,b[1]-u[1]*q],[a[0]-u[0]*p,a[1]-u[1]*p]],c);this.oval(b[0],b[1],q/2,q/2,c)}return this}
 oval(x,y,a,b=a,c=INK){return this.poly([...Array(28)].map((_,i)=>[x+Math.cos(i/14*Math.PI)*a,y+Math.sin(i/14*Math.PI)*b]),c)}
 box(x,y,w,h,c=INK){return this.poly([[x,y],[x+w,y],[x+w,y+h],[x,y+h]],c)}
 name(s,k){text(this.o,this.W,s,this.ox+CW/2,this.oy+30,k||3,[28,28,30])}}
const save=(s,f)=>{fs.writeFileSync(OUT+f,png(s.W,s.H,s.o));console.log(f,s.W,s.H)};
// ---------------------------------------------------------------- graves
{const s=new Sheet(3,3);
s.at(0,0);s.poly([[-.35,.25],[-.5,.7],[-.3,1.1],[-.25,1.5],[0,2],[.1,1.5],[.3,1.3],[.45,.8],[.3,.25],[0,.1]]).poly([[-.1,.4],[.1,.4],[.12,.9],[.05,1.15],[-.05,1.15],[-.12,.9]],HOLE);s.name('1A FLAME, A HOLLOW MAN');
s.at(1,0);s.poly([[0,.12],[-.08,.5],[-.22,.7],[-.2,1],[-.42,1.25],[-.4,1.65],[-.15,1.9],[.18,1.88],[.42,1.6],[.38,1.3],[.2,1.1],[.24,.8],[.08,.6]]).poly([[-.7,.0],[-.3,.1],[0,.2],[.35,.08],[.75,0]]).box(-.35,.55,.07,.12).box(.3,.4,.07,.14);s.name('1B FLAME POURS DOWN');
s.at(2,0);for(const[x,h]of[[-.8,.35],[-.5,.5],[-.15,.42],[.2,.55],[.55,.38],[.85,.5]])s.poly([[x-.09,.15],[x,.15+h],[x+.09,.15]]);s.name('1C SEVEN SMALL FLAMES');
s.at(0,1);s.box(-.5,0,.95,.26).poly([[-.3,.2],[.3,.2],[.32,.95],[-.3,.95]]).box(-.12,.88,.5,.48).line([[.2,.85],[.5,.55],[.3,.35]],.2);s.name('2A KNEELS, HEAD BOWED');
s.at(1,1);s.box(-.55,0,1,.26).poly([[-.45,.2],[.1,.2],[.55,.75],[.1,.95]]).box(.35,.5,.48,.45).line([[.45,.7],[.75,.08]],.2);s.name('2B SEARCHES THE GROUND');
s.at(2,1);s.box(-.25,.35,.22,.7).box(.03,.35,.22,.7).box(-.25,1.05,.5,.72).box(-.45,1.0,.2,.72).box(.25,1.0,.2,.72).poly([[-.35,1.6],[.05,1.55],[.15,2],[-.25,2.05]]);s.name('2C HANGS AND WAITS');
s.at(0,2);s.poly([[-.5,.12],[.5,.12],[.56,1],[.46,1.95],[.1,2.1],[-.35,2.05],[-.52,1.4]]).oval(0,.9,.07,.12,HOLE);for(const[x,y,z]of[[-.35,2.05,.5],[.1,2.1,.35],[.4,1.95,.4]])s.line([[x,y],[x+.08,y+z*.6],[x-.02,y+z]],.07,INK,.02);s.name('3A AN OPEN GRAVE, STANDING');
s.at(1,2);s.poly([[-.35,2],[.3,2],[.5,1.2],[.6,.2],[.35,.35],[.2,.15],[-.05,.35],[-.3,.12],[-.6,.3],[-.5,1.2]]);s.name('3B A SHROUD OVER NOBODY');
s.at(2,2);let q=7;const r=()=>(q=q*16807%2147483647)/2147483647;for(let i=0;i<46;i++){const y=.1+r()*1.6,w=y>1.2?.25:y>.5?.42:.55,x=(r()*2-1)*w;s.poly([[x,y],[x-.12,y+.09],[x-.08,y-.05]]).poly([[x,y],[x+.12,y+.09],[x+.08,y-.05]])}s.name('3C MOTHS ON NOBODY');
save(s,'outlines-graves.png')}
// ---------------------------------------------------------------- merchants
{const s=new Sheet(3,3);
const woman=(s,dx=0,k=1.12)=>{const P=a=>a.map(([x,y])=>[x*k+dx,y*k]);s.poly(P([[-.5,0],[.55,0],[.3,.75],[.21,1.03],[.15,1.22],[.22,1.45],[.2,1.52],[.06,1.56],[.06,1.62],[-.06,1.62],[-.06,1.56],[-.2,1.52],[-.22,1.45],[-.15,1.22],[-.21,1.03],[-.32,.75]])).oval(dx,1.74*k,.115*k,.15*k)};
const shirt=(s,x,y,k=1)=>s.poly([[x-.12*k,y],[x+.12*k,y],[x+.34*k,y-.5*k],[x+.22*k,y-.55*k],[x+.17*k,y-.3*k],[x+.2*k,y-.95*k],[x+.05*k,y-.85*k],[x-.18*k,y-1*k],[x-.17*k,y-.3*k],[x-.22*k,y-.6*k],[x-.34*k,y-.55*k]]);
s.at(0,0);woman(s);s.line([[-1.75,1.55],[-.9,1.68],[0,1.7],[.9,1.68],[1.75,1.55]],.08);shirt(s,-1.45,1.5);shirt(s,-.85,1.55,.85);shirt(s,.95,1.55,.9);shirt(s,1.5,1.5);s.line([[-.2,1.62],[-.55,1.35],[-.6,1.68]],.1).line([[.2,1.62],[.55,1.35],[.6,1.68]],.1);s.name('A1 WASHER WITH A YOKE');
s.at(1,0);woman(s,-.2);s.poly([[.4,0],[1.5,0],[1.65,.65],[.3,.65]]).line([[-.05,1.6],[.45,1.2],[.8,.7]],.12);s.poly([[.7,.6],[.95,.9],[1.3,.6]]);s.name('A2 WASHER AT A TUB');
s.at(2,0);woman(s,-.4);s.poly([[-.8,1.2],[-1.35,1.8],[-1.25,2.5],[-.5,2.75],[.1,2.4],[.05,1.9],[-.4,1.95],[-.6,1.6]]);s.line([[-.6,1.65],[-.9,1.9]],.12);s.name('A3 WASHER WITH A BUNDLE');
const horse=(s,dx=0)=>{const P=a=>a.map(([x,y])=>[x+dx,y]);s.poly(P([[-1.05,1.2],[-.9,1.62],[.55,1.6],[.8,1.75],[1.1,2.35],[1.25,2.45],[1.3,2.3],[1.55,1.75],[1.5,1.55],[1.35,1.6],[1.1,1.75],[.85,1.15],[.6,.95],[-.8,1]]));for(const[x,l]of[[-.85,-.05],[-.6,.04],[.4,-.03],[.65,.05]])s.line(P([[x,1.05],[x+l,.55],[x+l*.4,0]]),.15)};
s.at(0,1);horse(s,-.3);s.poly([[-1.35,1.55],[-1.2,2.4],[-.8,2.75],[-.3,2.6],[.05,2.2],[.2,1.6]]).line([[-1.1,2.3],[-1.6,3.1]],.05).line([[-.6,2.6],[-.4,3.35]],.06).line([[-.2,2.4],[.4,3]],.05).poly([[-1.4,1.6],[.3,1.6],[.35,.7],[.1,.55],[-.2,.8],[-.6,.5],[-1,.75],[-1.4,.5]]);s.box(1.03,1.7,.2,.45,PALE);s.name('B1 HORSE WITH A MASK');
s.at(1,1);s.poly([[-1.1,0],[-.95,1.2],[-.6,1.8],[.3,1.7],[.8,2.6],[1.2,2.7],[1.55,2.1],[1.4,1.95],[1,2.1],[.9,1],[1,0],[.7,.15],[.4,0],[0,.15],[-.4,0],[-.8,.15]]);s.name('B2 SOMETHING UNDER A SHEET');
s.at(2,1);s.poly([[-1,.3],[-.8,1],[0,1.3],[.9,1],[1.1,.5],[1.6,.7],[1.7,.45],[1.2,.2],[-.9,0]]).line([[-.7,1],[-.9,2]],.05).line([[-.2,1.2],[-.1,2.2]],.07).line([[.4,1.2],[.8,2]],.05);s.name('B3 HOUND ASLEEP IN SWORDS');
s.at(0,2);s.poly([[-.5,0],[.5,0],[.72,1.75],[.4,2.55],[-.4,2.55],[-.72,1.75]]).poly([[-.3,.4],[.32,.4],[.42,1.7],[.25,2.25],[-.25,2.25],[-.42,1.7]],HOLE).oval(0,1.75,.17,.24).line([[-.3,1.45],[-1.15,1.75],[-1.35,.75],[-1.3,.1]],.13).line([[.3,1.4],[1.1,1.75],[1.55,1.05]],.13).box(1.45,.65,.24,.34);s.name('C1 LODGER IN A COFFIN');
s.at(1,2);s.poly([[-1,0],[1.05,0],[.95,.7],[.55,1.25],[0,1.45],[-.6,1.2],[-.95,.6]]).line([[-.4,1],[-1.3,1.7],[-1.55,.5]],.1).line([[.4,1],[1.2,1.8],[1.6,.7]],.1).oval(.05,1.05,.13,.17,HOLE);s.name('C2 HEAP OF COATS');
s.at(2,2);s.poly([[-.15,0],[.15,0],[.22,1.5],[.3,2.4],[.12,2.6],[.1,3],[-.1,3],[-.12,2.6],[-.3,2.4],[-.22,1.5]]);for(let i=0;i<5;i++)s.line([[-.28,2.35-i*.12],[-.9,2.2-i*.3],[-1,1.4-i*.25]],.05).line([[.28,2.35-i*.12],[.9,2.2-i*.3],[1,1.4-i*.25]],.05);s.name('C3 TALL ONE, MANY ARMS');
save(s,'outlines-merchants.png')}
