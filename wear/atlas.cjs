const S=require('sharp');
(async()=>{for(let k=2;k<=6;k++){
let layers=[];
for(let j=0;j<2;j++)for(let i=0;i<=10;i++){
let w=i===10?14:28;
let side=j&&i!==10&&k!==3&&k!==4?'m':'h';
layers.push({input:await S('face/res/drawable-nodpi/cy'+k+side+i+'.png').resize(w,40,{fit:'fill'}).png().toBuffer(),left:i*28,top:j*40})
}
await S({create:{width:294,height:80,channels:4,background:'#00000000'}}).composite(layers).png().toFile('sync/assets/art/num'+k+'.png')
}})()
