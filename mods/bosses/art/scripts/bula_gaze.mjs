// The pictures of Bula's gaze (#231): it is a look, not a beam. node bula_gaze.mjs
import{picture,ground}from'./bula_spells.mjs';

const clamp=v=>Math.max(0,Math.min(1,v)),hash=(x,y,s=0)=>{let h=Math.imul(x,374761393)+Math.imul(y,668265263)+Math.imul(s,1103515245)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296},TAU=Math.PI*2;
const GREEN=[[10,42,32],[22,84,56],[52,140,82],[104,190,108],[170,226,146]],step=v=>GREEN[Math.max(0,Math.min(4,Math.floor(clamp(v)*5)))];
const spoke=(a,n)=>Math.floor((a+Math.PI)/TAU*n)%n;
// around the ray: the threads of an iris, that run from the eye to the ground, with gaps between them
picture('threads',48,64,(x,y)=>{const a=hash(x,0,21),b=hash(x>>1,y>>4,22),v=.25+.6*a*(.6+.4*b);return a<.34?[...GREEN[0],32]:[...step(v),Math.round((60+130*a)/32)*32]});
// a ring on its way down the ray, frayed like the edge of an iris
picture('iris_ring',48,8,(x,y)=>{const high=2+Math.floor(hash(x>>1,0,23)*6);return y>high?null:[...step(.95-y/8),230-y*18]});
// on the ground: the iris with an empty middle, its rim apart, and the pupil, a slit
ground('look',128,(r,a)=>{const ray=hash(spoke(a,56),0,24),fine=hash(spoke(a,112),0,25);if(r<.3-.05*ray||r>.8+.2*fine)return null;const v=.95-Math.abs(r-.5)*1.15+.4*(ray-.5);return[...step(v),Math.round((120+110*clamp(v))/16)*16]});
ground('look_rim',128,(r,a)=>{const k=hash(spoke(a,72),0,26);return r>.93?[...GREEN[4],240]:r>.86-(k>.6?.16*k:0)?[...GREEN[1],210]:null});
ground('pupil',64,(r,a)=>{const X=Math.abs(r*Math.cos(a)),Y=r*Math.sin(a),w=.42*(1-Y*Y);return X>=w?null:X>w-.12?[...GREEN[4],240]:[3,12,9,250]});
