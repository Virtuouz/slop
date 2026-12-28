// The strokes of the light behind the blade. Along: the way the blade went, four
// turns long and then again. Across: from the inner end of the blade outwards.
const W=2048,H=64;
// Opaque above a, gone below b.
const fade=(n,b,a)=>255*Math.max(0,Math.min(1,(n-b)/(a-b)));
const hash=n=>{const s=Math.sin(n*127.1+11.7)*43758.5453;return s-Math.floor(s)};
/** Smooth noise that repeats after `loop` cells. */
const noise=(x,seed,loop)=>{const i=Math.floor(x),f=x-i,k=f*f*(3-2*f),at=n=>hash(((n%loop)+loop)%loop+seed*61.7);return at(i)+(at(i+1)-at(i))*k};
const mix=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k);

/** Rows 0 to 31: the dark ribbon. Rows 32 to 63: the bright one of the tip. */
export function streaks(){
 const o=new Uint8ClampedArray(W*H*4);
 for(let j=0;j<32;j++)for(let i=0;i<W;i++){
  const v=j/31,x=i/W;
  // Long strokes that swell and give out, row by row. Dark, so that it stays there
  // against a bright sky, with cold light where the blade is thin.
  const body=noise(x*16,j*3+1,16)*.55+noise(x*41,j*3+2,41)*.45;
  let c=mix([12,9,19],[40,26,54],body);
  const cold=noise(x*9,j*5+90,9),fibre=noise(x*23,j*7+40,23);
  const rim=j>=27||j===3||j===4||j===15||j===21;
  if(rim)c=mix([34,104,116],[108,232,220],cold);
  else if(fibre>.66)c=mix(c,[42,118,122],(fibre-.66)*2.4);
  const a=.95*fade(noise(x*13,j*11+7,13),rim?.13:.24,rim?.19:.3);
  o.set([...c,a],(j*W+i)*4)}
 for(let j=0;j<32;j++)for(let i=0;i<W;i++){
  const v=j/31,x=i/W;
  const gap=noise(x*11,j*13+300,11)*.6+noise(x*29,j*17+301,29)*.4;
  const hot=noise(x*17,j*19+302,17);
  let c=mix([116,230,215],[240,255,248],Math.min(1,hot*1.2+.1));
  if(v<.14||v>.93)c=mix([44,150,150],[126,236,222],hot);
  const a=fade(gap,.39,.47);
  o.set([...c,a],((j+32)*W+i)*4)}
 return o}

/** A soft spot in the left half, for the floor. A soft band in the right one. The corner is solid. */
export function glow(){
 const o=new Uint8ClampedArray(64*64*4);
 for(let j=0;j<64;j++)for(let i=0;i<64;i++){
  const y=(j+.5)/32-1;
  const r=i<32?Math.hypot((i+.5)/16-1,y):Math.abs(y);
  const k=Math.max(0,1-r)**2*255;
  o.set([k,k,k,255],(j*64+i)*4)}
 return o}
