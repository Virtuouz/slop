// Draws the concept pictures: textured rectangles, sun, point lights, all shadows traced, light worked out once per texel.
// Reads scenes from stdin, writes raw RGB to stdout. See scene.mjs for the format. g++ -O3 -march=native -ffast-math -fopenmp
#include <cstdio>
#include <cstdint>
#include <cmath>
#include <vector>
#include <unordered_map>
#include <algorithm>
using namespace std;
struct V{float x,y,z;V operator+(V b)const{return{x+b.x,y+b.y,z+b.z};}V operator-(V b)const{return{x-b.x,y-b.y,z-b.z};}V operator*(float k)const{return{x*k,y*k,z*k};}V operator*(V b)const{return{x*b.x,y*b.y,z*b.z};}};
static float dot(V a,V b){return a.x*b.x+a.y*b.y+a.z*b.z;}
static V cross(V a,V b){return{a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x};}
static V norm(V a){float l=sqrtf(dot(a,a));return a*(1/max(l,1e-9f));}
struct Tex{int w,h;vector<uint8_t>c,g;};
struct Q{int tex;float u,v,w,h;V o,a,b;int flags;float alpha;V tint;V n;float d;V ia,ib;};
enum{TWO=1,NOCAST=2,CATCH=4,UNLIT=8};
struct Light{V p,c;float size,range;};
struct Node{V lo,hi;int l,r,s,n;};
static bool rd(void*p,size_t n){return fread(p,1,n,stdin)==n;}
template<class T>static T R(){T t{};rd(&t,sizeof t);return t;}
static unordered_map<int,Tex>texs;
static vector<Q>qs;static vector<int>ix;static vector<Node>nodes;
static int build(int s,int n){Node N;N.lo={1e9,1e9,1e9};N.hi={-1e9,-1e9,-1e9};V cl=N.lo,ch=N.hi;
 for(int i=s;i<s+n;i++){Q&q=qs[ix[i]];V p[4]={q.o,q.o+q.a,q.o+q.b,q.o+q.a+q.b};for(V&t:p){N.lo={min(N.lo.x,t.x),min(N.lo.y,t.y),min(N.lo.z,t.z)};N.hi={max(N.hi.x,t.x),max(N.hi.y,t.y),max(N.hi.z,t.z)};}V c=(p[0]+p[3])*.5f;cl={min(cl.x,c.x),min(cl.y,c.y),min(cl.z,c.z)};ch={max(ch.x,c.x),max(ch.y,c.y),max(ch.z,c.z)};}
 N.lo=N.lo-V{.01f,.01f,.01f};N.hi=N.hi+V{.01f,.01f,.01f};N.s=s;N.n=n;N.l=N.r=-1;int me=nodes.size();nodes.push_back(N);
 if(n>4){V e=ch-cl;int ax=e.x>e.y?(e.x>e.z?0:2):(e.y>e.z?1:2);auto key=[&](int i){Q&q=qs[i];V c=q.o*2+q.a+q.b;return ax==0?c.x:ax==1?c.y:c.z;};
  int m=n/2;nth_element(ix.begin()+s,ix.begin()+s+m,ix.begin()+s+n,[&](int a,int b){return key(a)<key(b);});int l=build(s,m),r=build(s+m,n-m);nodes[me].l=l;nodes[me].r=r;nodes[me].n=0;}
 return me;}
struct Hit{float t;int q;float u,v;int tx,ty;};
static inline int texel(const Q&q,float u,float v,int&tx,int&ty){const Tex&T=texs.find(q.tex)->second;tx=(int)(q.u+min(u*q.w,q.w-.001f));ty=(int)(q.v+min(v*q.h,q.h-.001f));tx%=T.w;ty%=T.h;return(ty*T.w+tx)*4;}
static vector<const Tex*>qt;
static inline int texelq(int i,float u,float v,int&tx,int&ty){const Q&q=qs[i];const Tex&T=*qt[i];tx=(int)(q.u+min(u*q.w,q.w-.001f));ty=(int)(q.v+min(v*q.h,q.h-.001f));tx%=T.w;ty%=T.h;return(ty*T.w+tx)*4;}
// nearest hit after tmin; shadow: any solid hit
template<bool SH>static bool trace(V o,V d,float tmin,float tmax,Hit&H,int skip=-1){V inv={1/(fabsf(d.x)<1e-9f?1e-9f:d.x),1/(fabsf(d.y)<1e-9f?1e-9f:d.y),1/(fabsf(d.z)<1e-9f?1e-9f:d.z)};int st[64],sp=0;st[sp++]=0;H.q=-1;H.t=tmax;
 while(sp){const Node&N=nodes[st[--sp]];float a=(N.lo.x-o.x)*inv.x,b=(N.hi.x-o.x)*inv.x,t0=min(a,b),t1=max(a,b);a=(N.lo.y-o.y)*inv.y;b=(N.hi.y-o.y)*inv.y;t0=max(t0,min(a,b));t1=min(t1,max(a,b));a=(N.lo.z-o.z)*inv.z;b=(N.hi.z-o.z)*inv.z;t0=max(t0,min(a,b));t1=min(t1,max(a,b));
  if(t1<max(t0,tmin)||t0>H.t)continue;if(N.n==0){st[sp++]=N.l;st[sp++]=N.r;continue;}
  for(int i=N.s;i<N.s+N.n;i++){int k=ix[i];const Q&q=qs[k];if(SH&&(q.flags&(NOCAST|CATCH)))continue;if(k==skip)continue;float dn=dot(d,q.n);if(!(q.flags&TWO)&&dn>=0)if(!SH||true)if(!SH)continue;if(fabsf(dn)<1e-7f)continue;
   float t=(q.d-dot(o,q.n))/dn;if(t<=tmin||t>=H.t)continue;V p=o+d*t-q.o;float u=dot(p,q.ia),v=dot(p,q.ib);if(u<0||v<0||u>1||v>1)continue;int tx,ty;int c=texelq(k,u,v,tx,ty);int al=qt[k]->c[c+3];if(SH?al<150:al<8)continue;H={t,k,u,v,tx,ty};if(SH)return true;}}
 return H.q>=0;}
static inline uint32_t hs(uint32_t a){a^=a>>16;a*=0x7feb352d;a^=a>>15;a*=0x846ca68b;a^=a>>16;return a;}
struct Rn{uint32_t s;float operator()(){s=hs(s+0x9e3779b9u);return(s>>8)/16777216.f;}};
static V sunD,sunC,skyC,gndC;static float sunR;static vector<Light>L;static int aoN;static float aoR;
static V light(int k,float u,float v,uint32_t key,float cu,float cv,V view){const Q&q=qs[k];Rn r{hs(key)};V n=q.n;if(dot(n,view)>0)n=n*-1;V t1=norm(q.a),t2=cross(n,t1);Hit h;
 auto pt=[&](int i,int m){float a=(i%2+.5f)/2-.5f,b=(i/2%2+.5f)/2-.5f;float uu=min(max(u+a*cu*.7f,.001f),.999f),vv=min(max(v+b*cv*.7f,.001f),.999f);return q.o+q.a*uu+q.b*vv+n*.06f;};
 float ao=0;V amb{0,0,0};for(int i=0;i<aoN;i++){float a=6.2832f*(i+r())/aoN,z=sqrtf((i*7%aoN+r())/aoN),s=sqrtf(max(0.f,1-z*z));V d=t1*(cosf(a)*z)+t2*(sinf(a)*z)+n*s;float k2=.5f+.5f*d.y;V c=gndC*(1-k2)+skyC*k2;if(trace<true>(pt(i,aoN),d,.01f,aoR,h))c=c*.22f;amb=amb+c;}
 V o=amb*(1.f/aoN);
 float nl=dot(n,sunD);if(nl>0&&sunC.x+sunC.y+sunC.z>0){int hit=0;for(int i=0;i<4;i++){V d=norm(sunD+V{r()-.5f,r()-.5f,r()-.5f}*sunR);if(!trace<true>(pt(i,4),d,.01f,4000,h))hit++;}o=o+sunC*(nl*hit/4);}
 for(auto&l:L){V c=q.o+q.a*u+q.b*v;V d=l.p-c;float D=sqrtf(dot(d,d));if(D>l.range)continue;float nd=dot(n,d)/D;if(nd<=-.15f)continue;float w=1-D/l.range;w*=w;float f=w/(1+D*D/2600)*(.25f+.75f*max(nd,0.f))*(nd<0?1+nd/.15f:1);int hit=0;
  for(int i=0;i<4;i++){V p=pt(i,4),e=l.p+V{r()-.5f,r()-.5f,r()-.5f}*(2*l.size)-p;float E=sqrtf(dot(e,e));if(!trace<true>(p,e*(1/E),.01f,max(.02f,E-l.size),h))hit++;}
  o=o+l.c*(f*(.04f+.96f*hit/4));}
 return o;}
static float n3(uint32_t a){return(hs(a)>>8)/16777216.f;}
int main(){for(;;){int m;if(!rd(&m,4)||m!=0x51515151)break;int W=R<int>(),H=R<int>(),SS=R<int>();V P=R<V>(),r=R<V>(),up=R<V>(),f=R<V>();float th=R<float>();int ortho=R<int>();
 sunD=norm(R<V>());sunC=R<V>();sunR=R<float>();skyC=R<V>();gndC=R<V>();aoN=R<int>();aoR=R<float>();
 V zen=R<V>(),hor=R<V>();float stars=R<float>();V moonD=norm(R<V>());V moonC=R<V>();float moonS=R<float>();V fogC=R<V>();float fogA=R<float>(),fogB=R<float>();float bloom=R<float>(),shade=R<float>();
 int nl=R<int>();L.resize(nl);if(nl)rd(L.data(),nl*sizeof(Light));
 int nt=R<int>();for(int i=0;i<nt;i++){int id=R<int>();Tex T;T.w=R<int>();T.h=R<int>();T.c.resize(T.w*T.h*4);T.g.resize(T.w*T.h);rd(T.c.data(),T.c.size());rd(T.g.data(),T.g.size());texs[id]=move(T);}
 int nq=R<int>();qs.resize(nq);qt.resize(nq);ix.resize(nq);for(int i=0;i<nq;i++){Q&q=qs[i];q.tex=R<int>();q.u=R<float>();q.v=R<float>();q.w=R<float>();q.h=R<float>();q.o=R<V>();q.a=R<V>();q.b=R<V>();q.flags=R<int>();q.alpha=R<float>();q.tint=R<V>();
  q.n=norm(cross(q.b,q.a));q.d=dot(q.n,q.o);V c=cross(q.a,q.b);float A=dot(c,c);if(A<1e-12f)A=1e-12f;q.ia=cross(q.b,c)*(1/A);q.ib=cross(c,q.a)*(1/A);ix[i]=i;auto it=texs.find(q.tex);if(it==texs.end()){fprintf(stderr,"no texture %d\n",q.tex);return 1;}qt[i]=&it->second;}
 nodes.clear();nodes.reserve(nq*2+2);if(nq)build(0,nq);else{nodes.push_back({{0,0,0},{0,0,0},-1,-1,0,1});return 1;}
 vector<float>im(W*H*3),gl(W*H*3);float asp=(float)W/H;
 #pragma omp parallel
 {struct Ce{uint64_t k;V c;};vector<Ce>cache(1<<15,Ce{~0ull,{0,0,0}});
 #pragma omp for schedule(dynamic,8)
 for(int y=0;y<H;y++)for(int x=0;x<W;x++){V S{0,0,0},G{0,0,0};for(int s=0;s<SS*SS;s++){float px=((x+(s%SS+.5f)/SS)/W*2-1)*th*asp,py=(1-(y+(s/SS+.5f)/SS)/H*2)*th;V o=P,d;if(ortho){o=P+r*px+up*py;d=f;}else d=norm(f+r*px+up*py);
   V col{0,0,0},gg{0,0,0};float a=1,t=.01f;
   for(int layer=0;layer<14&&a>.02f;layer++){Hit h;if(!trace<false>(o,d,t,1e8f,h)){V c;if(shade>0)c=zen;else{float e=min(1.f,max(0.f,d.y*2.2f+.05f));e=sqrtf(e);c=hor*(1-e)+zen*e;
      if(stars>0&&d.y>0){float az=atan2f(d.z,d.x),el=asinf(d.y);int ia=(int)floorf(az*130*cosf(el)),ie=(int)floorf(el*130);if(n3(ia*7919+ie*104729)>.9965f)c=c+V{1,1,1.1f}*(110*stars*n3(ia*31+ie*17));}
      if(moonS>0){V mr=norm(cross(V{0,1,0},moonD)),mu=cross(moonD,mr);float dz=dot(d,moonD);if(dz>0){float mx=dot(d,mr)/dz/moonS,my=dot(d,mu)/dz/moonS;float g=max(fabsf(mx),fabsf(my));int qx=(int)floorf(mx*8+8),qy=(int)floorf(my*8+8);float rr=hypotf(qx-7.5f,qy-7.5f);if(rr<7.4f){float k=.78f+.3f*n3(qx/2*77+qy/3*991+5);if(rr>6.3f)k*=.88f;c=moonC*k;gg=gg+moonC*(a*.35f);}else c=c+moonC*(.10f*max(0.f,1-g/5)*max(0.f,1-g/5));}}}
      col=col+c*a;a=0;break;}
     const Q&q=qs[h.q];const Tex&T=*qt[h.q];int c=(h.ty*T.w+h.tx)*4;float al=T.c[c+3]/255.f*q.alpha;if(T.c[c+3]>=250&&q.alpha>=.999f)al=1;
     float tw=ortho?0:h.t*th*2/H;V tc=V{(float)T.c[c],(float)T.c[c+1],(float)T.c[c+2]}*q.tint;float g=T.g[h.ty*T.w+h.tx]/255.f;V li{1,1,1};
     if(!(q.flags&UNLIT)&&g<.999f){float su=sqrtf(dot(q.a,q.a))/q.w;int lod=1;while(lod*su<tw*1.6f&&lod<64)lod*=2;int iu=(int)(h.u*q.w)/lod,iv=(int)(h.v*q.h)/lod;uint64_t key=((uint64_t)h.q<<34)^((uint64_t)iu<<20)^((uint64_t)iv<<6)^lod^((uint64_t)(dot(q.n,d)>0)<<63);Ce&e=cache[(key*0x9E3779B97F4A7C15ull)>>49];
      if(e.k!=key){e.k=key;e.c=light(h.q,min((iu+.5f)*lod/q.w,.999f),min((iv+.5f)*lod/q.h,.999f),(uint32_t)(h.q*7919+iu*131+iv*17389),lod/q.w,lod/q.h,d);}li=e.c;}
     else if(q.flags&UNLIT)li={1,1,1};
     if(q.flags&CATCH){float full=dot(skyC*(.5f+.5f*q.n.y)+gndC*(.5f-.5f*q.n.y),V{.333f,.333f,.333f})+dot(sunC,V{.333f,.333f,.333f})*max(0.f,dot(q.n,sunD));float k=min(1.f,dot(li,V{.333f,.333f,.333f})/full);al=(1-k)*.62f;tc={24,24,28};li={1,1,1};g=0;}
     V c2=tc*li*(1-g)+tc*(g*1.06f);
     if(fogB>fogA){float k=min(1.f,max(0.f,(h.t-fogA)/(fogB-fogA)));k*=k;c2=c2*(1-k*(1-g*.5f))+fogC*(k*(1-g*.5f));}
     col=col+c2*(a*al);if(g>0)gg=gg+tc*(g*a*al);a*=1-al;t=h.t+.002f;}
   S=S+col;G=G+gg;}
  float k=1.f/(SS*SS);int i=(y*W+x)*3;im[i]=S.x*k;im[i+1]=S.y*k;im[i+2]=S.z*k;gl[i]=G.x*k;gl[i+1]=G.y*k;gl[i+2]=G.z*k;}}
 if(bloom>0){// two soft halos
  for(int pass=0;pass<2;pass++){int rad=max(1,(pass?H/22:H/90));vector<float>a=gl,b(W*H*3);for(int it=0;it<3;it++){
    #pragma omp parallel for
    for(int y=0;y<H;y++)for(int c=0;c<3;c++){float s=0;for(int x=-rad;x<=rad;x++)s+=x>=0&&x<W?a[(y*W+x)*3+c]:0;for(int x=0;x<W;x++){b[(y*W+x)*3+c]=s/(2*rad+1);if(x-rad>=0)s-=a[(y*W+x-rad)*3+c];if(x+rad+1<W)s+=a[(y*W+x+rad+1)*3+c];}}
    #pragma omp parallel for
    for(int x=0;x<W;x++)for(int c=0;c<3;c++){float s=0;for(int y=-rad;y<=rad;y++)s+=y>=0&&y<H?b[(y*W+x)*3+c]:0;for(int y=0;y<H;y++){a[(y*W+x)*3+c]=s/(2*rad+1);if(y-rad>=0)s-=b[((y-rad)*W+x)*3+c];if(y+rad+1<H)s+=b[((y+rad+1)*W+x)*3+c];}}}
   float k=bloom*(pass?.9f:.35f);for(size_t i=0;i<im.size();i++)im[i]+=a[i]*k;}}
 vector<uint8_t>o(W*H*3);for(size_t i=0;i<im.size();i++){float v=im[i]/255;if(v>.8f)v=.8f+.2f*(1-expf(-(v-.8f)/.2f));o[i]=(uint8_t)min(255.f,max(0.f,v*255+.5f));}
 fwrite(o.data(),1,o.size(),stdout);fflush(stdout);}
}
