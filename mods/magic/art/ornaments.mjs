// Run with node from the repository root. u runs up the shaft, v across it.
import {mkdirSync, writeFileSync} from 'node:fs';
import {crc32, deflateSync} from 'node:zlib';
const root = 'mods/magic/src/main/resources/assets/slop_magic/weapon_looks/part/';
mkdirSync(root+'growth',{recursive:true});
function word(n) {
    const b = Buffer.alloc(4);
    b.writeUInt32BE(n);
    return b;
}
function chunk(name,data) {
    const body=Buffer.concat([Buffer.from(name),data]);
    return Buffer.concat([word(data.length),body,word(crc32(body))]);
}
function png(name,n,height,paint) {
    const stride=1+n*4, rows=Buffer.alloc(stride*height);
    for(let y=0;y<height;y++) for(let x=0;x<n;x++) {
        const pixel=paint(x,y);
        if(pixel!==undefined) rows.writeUInt32BE(pixel*256+255,1+y*stride+x*4);
    }
    writeFileSync(root+name+'.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([word(n),word(height),Buffer.from([8,6,0,0,0])])),
        chunk('IDAT',deflateSync(rows)),chunk('IEND',Buffer.alloc(0))]));
}
const steel=[40,90,140,190,240].map(g=>g*0x10101);
const bark=[0x211623,0x482b32,0x784532,0xad7044,0xe6ab61];
const violet=[0x271441,0x562694,0x9852de,0xe5a7ff,0xffedff];
const sea=[0x122540,0x16576a,0x23b2a3,0x66ebe4,0xd6fff0];
const brass=[0x382035,0x703238,0xc26835,0xffb546,0xffeca6];
const parts={
    wand_grip(u,v,a){
        if(u<7||u>29)return;
        if(u<11||u>25||Math.abs(u-14)<1)return a<2.5?steel:null;
        if(a<1.7)return (Math.floor(u+v*.45)%4===0)?steel:bark;
    },
    gnarled_branch(u,v){
        const bend=Math.sin(u*.5)*.95;
        if(u<1||u>29)return;
        if(Math.abs(u-25)<1.45||Math.abs(u-6)<1)return Math.abs(v-bend)<2.3?steel:null;
        if(u>17&&u<24&&Math.abs(v-1-(u-17)*.65)<1.1)return bark;
        if(u>6&&u<12&&Math.abs(v+1+(u-6)*.63)<1.15)return bark;
        if(Math.abs(v-bend)<1.65+.45*Math.sin(u*1.35))return bark;
    },
    pronged_crystal(u,v,a){
        if(Math.abs(u-34)*.55+a<3.65)return violet;
        if(u>25&&u<29&&a<2.7)return steel;
        if(u>=28&&u<36&&Math.abs(a-Math.min(4,(u-27)*1.2))<1.45-(u-28)*.09)return steel;
    },
    taloned_orb(u,v,a){
        const r=Math.hypot(u-34,v);
        if(u>25&&u<30&&a<2.8)return steel;
        if(u>27&&u<36&&Math.abs(r-5.4)<1.05)return steel;
        if(u>28&&u<33&&Math.abs(a-(33-u)*.75)<1.05)return steel;
        if(r<4.35)return sea;
    },
    brazier(u,v,a){
        if(u>25&&u<30&&a<2.45)return steel;
        if(u>28&&u<35&&a<Math.min(6,2+(u-28)*1.15)){
            if(u>30&&u<33&&a<3.6)return a<1?steel:brass;
            return steel;
        }
        if(u>=35&&u<37&&a<6.4)return brass;
        if(u>36&&u<39&&a>4&&a<5.6)return steel;
    },
    halo(u,v,a){
        const r=Math.hypot(u-33.5,v);
        if(u>25&&u<30&&a<2.2)return steel;
        if((a<1.1||Math.abs(u-33.5)<1.1)&&r>4&&r<7.2)return brass;
        if(r>3.9&&r<6.1)return steel;
        if(a+Math.abs(u-33.5)<2)return brass;
    }
};
for(const [name,shape] of Object.entries(parts)){
    for(const n of [32,16]){
        const suffix=n===32?'':'_icon';
        function sample(x,y){
            const u=(x+n-y)*Math.SQRT1_2*32/n, v=(n-y-x-1)*Math.SQRT1_2*32/n;
            return shape(u,v,Math.abs(v));
        }
        png(name+suffix,n,n,(x,y)=>{
            const ramp=sample(x,y);
            if(!ramp)return;
            const hi=!sample(x-1,y)||!sample(x,y-1);
            const lo=!sample(x+1,y)||!sample(x,y+1);
            return ramp[hi&&lo?2:lo?0:hi?4:(x*3+y*7)%5===1?1:x+y<32*n/32?3:2];
        });
        if(!name.includes('grip')&&!name.includes('branch'))png('growth/'+name+suffix,n,n*2,()=>undefined);
        if(n===32)png(name+'_depth',n,n,(x,y)=>{
            const p=sample(x,y);
            if(p)return 0x202020*(p===sea?6:p===violet?4:p===bark?3:2);
        });
    }
}
for(const [name,grip] of [['wand_grip',[10,22]],['gnarled_branch',[11,21]]])
    writeFileSync(root+name+'.json',JSON.stringify({grip})+'\n');
