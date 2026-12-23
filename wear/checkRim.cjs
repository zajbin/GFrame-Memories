const S=require('sharp');
(async()=>{for(let k=2;k<=6;k++){
let buf=await S('sync/assets/art/num'+k+'.png').ensureAlpha().raw().toBuffer();
let min=99;
for(let side=0;side<2;side++)for(let n=0;n<(side?10:3);n++)for(let y=0;y<40;y++)for(let x=0;x<28;x++){
let off=4*((y+40*side)*294+n*28+x);
if(buf[off+3]>128&&buf[off+1]>120)min=Math.min(min,233-Math.hypot((side?35:-63)+x+.5,y-229.5+[0,0,2,1,1,3,2][k]))
}
console.log(k,min);if(min<0)process.exitCode=1}})()
