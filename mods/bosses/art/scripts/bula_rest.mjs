// The pictures of the skulls, the flowers, the stars and the hand (#231). node bula_rest.mjs
import{picture,ground}from'./bula_spells.mjs';

const clamp=v=>Math.max(0,Math.min(1,v)),hash=(x,y,s=0)=>{let h=Math.imul(x,374761393)+Math.imul(y,668265263)+Math.imul(s,1103515245)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296},TAU=Math.PI*2;
const step=(ramp,v)=>ramp[Math.max(0,Math.min(ramp.length-1,Math.floor(clamp(v)*ramp.length)))];
const BONE=[[84,72,56],[132,116,90],[178,160,126],[214,198,162],[236,226,196]],RED=[[38,10,16],[78,18,28],[124,30,38],[168,52,52],[206,96,78]],LEAF=[[24,32,22],[42,56,34],[66,84,48]],NIGHT=[[20,24,48],[38,48,88],[70,88,140],[130,150,196],[214,224,244]],GOLD=[[92,50,14],[160,96,24],[224,154,48],[255,206,96],[255,240,186]];
// bone with its cracks, and the face that lies before it: sockets, nose, a row of teeth
picture('bone',16,16,(x,y)=>{const n=hash(x>>1,y>>1,31);return step(BONE,.85-y/15*.35+(n-.5)*.3-(hash(x,y>>2,32)>.93?.4:0))});
picture('skull',16,16,(x,y)=>{const X=Math.abs(x-7.5),eye=X>1.2&&X<5.6&&y>4&&y<10&&!(X>4.6&&(y<6||y>8)),nose=X<1.2&&y>9&&y<12,teeth=y>13&&X<5&&x%2==0;return eye||nose?[18,12,12]:teeth?BONE[0]:step(BONE,.9-y/15*.3+(hash(x>>1,y>>1,33)-.5)*.25)});
// a petal, its foot below: dark at the edge, pale veins, holes eaten into it
picture('petal',16,16,(x,y)=>{const X=Math.abs(x-7.5)/8,Y=1-y/15,w=Math.sin(Math.PI*Math.min(1,.12+Y*.82))*.95;if(X>w||hash(x>>1,y>>1,34)>.94&&X>w*.5)return null;return step(RED,.75-X/w*.55+(X<.1?.15:0)+(hash(x,y,35)-.5)*.2-Y*.1)});
picture('leaf',16,16,(x,y)=>step(LEAF,.6+(hash(x>>1,y>>1,36)-.5)*.7-(x%5==0?.2:0)));
// how close it feels someone
ground('flower_reach',96,(r,a)=>{const k=hash(Math.floor((a+Math.PI)/TAU*40)%40,0,37);return r>.92?[...RED[4],230]:r>.8-.15*k?[...RED[1],150]:r<.35?[...LEAF[0],110]:null});
// where a star falls: its rim, and what fills it
ground('star_rim',128,(r,a)=>{const ray=Math.abs(((a/TAU*8)%1+1)%1-.5)*2;return r>.93?[...GOLD[4],245]:r>.88?[...GOLD[1],220]:r>.7&&ray>.86?[...GOLD[3],220]:null});
ground('star_fill',128,(r,a)=>{const k=Math.abs(((a/TAU*4)%1+1)%1-.5)*2,edge=.32+.6*k**2.2;return r<edge?[...step(GOLD,.85-r*.5),190]:[...NIGHT[0],120]});
picture('star',16,32,(x,y)=>{const v=.55+.5*(hash(x>>2,y>>2,38)-.5)+(x%5==0?.22:0)-y/31*.25;return step(NIGHT,v)});
// the hand's shadow: palm below, fingers ahead, thumb to its left as it is his right hand; and the half circle of the sweep
const inside=(X,Y)=>{if(Math.hypot(X/1.02,(Y-.3)/.95)<.42)return true;for(const[x,top,lean]of[[-.27,-.72,-.05],[-.06,-.9,0],[.16,-.84,.05],[.36,-.62,.12]])if(Y<.2&&Y>top&&Math.abs(X-x-lean*(.2-Y))<.088)return true;const t=clamp((.35-Y)/.5);return Y<.4&&Y>-.12&&Math.abs(X+.42+.32*t)<.095};
ground('hand_rim',128,r=>r>.95?[...GOLD[4],240]:r>.9?[...GOLD[1],210]:null);
ground('hand_shadow',128,(r,a)=>{const X=r*Math.cos(a),Y=r*Math.sin(a);return inside(X,Y)?[10,8,14,225]:[24,20,28,80]});
ground('sweep',192,(r,a)=>{const X=r*Math.cos(a),Y=r*Math.sin(a);if(Y>.03)return null;if(r>.965||Y>-.03)return[...GOLD[4],240];if(r>.93)return[...GOLD[1],210];const band=((a/TAU*14+r*1.6)%1+1)%1;return band<.4?[10,8,14,190]:[24,20,28,110]});
