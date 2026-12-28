// Round 0: outlines only. Packs from behind, fires from the front, in units of a sixteenth of a block.
import{Canvas,OUT}from'../../../vigils/art/scripts/kit.mjs';
const Z=6,poly=(c,X,Y,p,col)=>{const ys=p.map(q=>q[1]);for(let y=Math.floor(Math.min(...ys)*Z);y<Math.max(...ys)*Z;y++){const xs=[];p.forEach((a,i)=>{const b=p[(i+1)%p.length],v=(y+.5)/Z;if((a[1]>v)!=(b[1]>v))xs.push(a[0]+(v-a[1])/(b[1]-a[1])*(b[0]-a[0]))});xs.sort((a,b)=>a-b);for(let i=0;i+1<xs.length;i+=2)c.rect(Math.round(X+xs[i]*Z),Y-y,Math.max(1,Math.round((xs[i+1]-xs[i])*Z)),1,col)}};
const R=(x,y,w,h)=>[[x,y],[x+w,y],[x+w,y+h],[x,y+h]],O=(x,y,rx,ry=rx)=>[...Array(16)].map((_,i)=>[x+rx*Math.cos(i*Math.PI/8),y+ry*Math.sin(i*Math.PI/8)]);
const man=[R(-4,24,8,8),R(-8,12,16,12),R(-4,0,8,12)],hex=(a,b,c,lo,mid,hi)=>[[-a,lo],[a,lo],[b,mid],[c,hi],[-c,hi],[-b,mid]];
const packs={LEATHER:[[R(1,8,8,7),[[-6,24],[-4,24],[5,14],[3,14]]],[R(-4,13,8,8)],[O(5,12,4,5),R(-1,20,3,3)]],
 COPPER:[[R(-9,19,18,5),R(-4,10,8,9),R(5,13,3,5)],[O(0,17,6),R(-1,23,2,3)],[R(-5,11,10,12),R(5,12,3,5)]],
 IRON:[[R(-6,7,1,27),R(5,7,1,27),R(-8,33,2,1),R(6,33,2,1),R(-5,30,10,1),R(-4,9,8,13),R(-5,10,10,6)],[R(-6,8,12,18)],[R(-5,9,10,14),R(-8,22,16,2),R(-7,17,1,5),R(6,17,1,5)]],
 STEEL:[[R(-5,8,10,14),[[-7,21],[7,21],[0,30]],R(-.5,29,1,6),R(-7,8,2,15),R(5,8,2,15)],[R(-6,8,12,16),O(0,24,6)],[R(-7,8,14,14),R(-7,22,3,4),R(-1.5,22,3,4),R(4,22,3,4)]],
 DIAMOND:[[[[-2,8],[2,8],[12,20],[10,24],[7,24],[5,27],[2,26],[0,28],[-2,26],[-5,27],[-7,24],[-10,24],[-12,20]]],[O(0,18,9),...[0,60,120,180].map(a=>[[7*Math.cos(a/57)-1,18+7*Math.sin(a/57)],[7*Math.cos(a/57)+1,18+7*Math.sin(a/57)],[13*Math.cos(a/57),18+13*Math.sin(a/57)]])],[hex(3,9,6,7,18,27)]],
 NETHERITE:[[hex(4,7.5,4,3,26,34)],[hex(5,8,5,6,22,30),R(-11,20,22,2)],[R(-7,3,14,30)]]};
const kn=[[-8,0],[8,0],[7,8],[5,14],[3,18],[0,19],[-3,18],[-5,14],[-7,8]];
const fires={'CUPPED HANDS':[[kn,R(-9,3,4,3),R(5,3,4,3)],[[[-8,0],[8,0],[8,9],[2,15],[-3,13],[-7,6]],[[8,3],[13,0],[15,6],[12,13],[10,7]]],[R(-3,0,6,20),R(-9,14,18,2),R(-10,14,3,5),R(7,14,3,5)]],
 'HOLLOW KEEPER':[[[[-7,0],[7,0],[6,10],[4,16],[4,21],[0,24],[-4,21],[-4,16],[-6,10]],[[7,0],[12,1],[9,14],[5,15]],[[-7,0],[-12,1],[-9,14],[-5,15]]],[kn,[[-3,17],[3,17],[4,22],[0,29],[-3,22]]],[[[-8,0],[8,0],[8,14],[0,20],[-8,14]]]],
 'THE BURDEN':[[[[-14,0],[13,0],[12,6],[6,11],[-3,10],[-8,6],[-14,3]],[[0,10],[8,10],[11,21],[8,17],[4,26],[1,17],[-3,21]]],[kn,[[-3,18],[3,18],[2,24],[0,30],[-2,24]]],[R(-10,0,20,4),R(-10,4,3,9),R(7,4,3,9),R(-10,12,20,3),[[-4,15],[4,15],[0,25]]]]};
const PICK={LEATHER:0,COPPER:0,IRON:0,STEEL:0,DIAMOND:0,NETHERITE:0,'CUPPED HANDS':0,'HOLLOW KEEPER':0,'THE BURDEN':0};
const c=new Canvas(9*230+40,3*250+120);[...Object.entries(packs),...Object.entries(fires)].forEach(([n,v],i)=>{const X=135+i*230;c.text(n,X,16,2);v.forEach((s,j)=>{const Y=300+j*250,on=PICK[n]==j;if(on)c.rect(X-108,Y-236,216,244,[196,204,190]);if(packs[n])man.forEach(p=>poly(c,X,Y,p,[165,165,162]));s.forEach(p=>poly(c,X,Y,p,[20,20,24]))})});
c.text('THREE OUTLINES EACH - GREEN GROUND IS THE ONE I WENT ON WITH',c.w/2,c.h-30,3);c.save(OUT+'/work/0-outlines.png');
