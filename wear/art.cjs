const sharp=require('sharp'),fs=require('fs'),dir='face/res/drawable-nodpi/',art='sync/assets/art/';
const svg=(d,w=62,h=96)=>Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'">'+d+'</svg>');
fs.mkdirSync(art,{recursive:true});
const codes=['012345','12','01643','01623','5612','05623','056234','012','0123456','015623'];
const paths=['M0 0H44V72H0Z','M3 12L16 0H23V72','M0 0H44V36H0V72H44','M0 0H44V72H0M44 36H9','M0 0V36H44M36 0V72','M44 0H0V36H44V72H0','M44 0H0V72H44V36H0','M0 0H44L13 72','M0 0H44V72H0ZM0 36H44','M44 36H0V0H44V72H0'];
const cyber=['M0 34V8L8 0H36L44 8V34M44 38V64L36 72H8L0 64V38','M7 14L22 0H30V34M30 38V72','M0 0H36L44 8V28L36 36H8L0 44V72H44','M0 0H36L44 8V28L36 36L44 44V64L36 72H0M32 36H10','M0 0V28L8 36H44M34 0V32M34 40V72','M44 0H8L0 8V32M0 36H36L44 44V64L36 72H0','M44 0H8L0 8V32M0 36V64L8 72H36L44 64V44L36 36H0','M0 0H44V12L27 37M25 41L8 72','M0 28V8L8 0H36L44 8V28L36 36H8ZM0 44L8 36H36L44 44V64L36 72H8L0 64Z','M0 8L8 0H36L44 8V36H8L0 28ZM44 40V64L36 72H0'];
const dots=[[14,17,17,17,17,17,17,17,14],[4,12,20,4,4,4,4,4,31],[14,17,1,2,4,8,16,16,31],[30,1,1,1,14,1,1,1,30],[17,17,17,17,31,1,1,1,1],[31,16,16,16,30,1,1,1,30],[15,16,16,16,30,17,17,17,14],[31,1,1,2,4,8,8,8,8],[14,17,17,17,14,17,17,17,14],[14,17,17,17,15,1,1,1,30]];
const G='#a5ff00',C='#00faff';
async function render(shape,col,k,w,h){
 let draw=(color)=>svg(shape.replaceAll('COLOR',color),w,h),layers=[];
 if(k!==6){
 let blur=await sharp(draw(col)).blur(k===2?6:4).png().toBuffer();layers.push({input:blur});if(k===2)layers.push({input:blur})}
 layers.push({input:draw(k===2?'white':col)});
 return sharp({create:{width:w,height:h,channels:4,background:'#00000000'}}).composite(layers).png().toBuffer()
}
(async()=>{
for(let k=1;k<=6;k++){
for(let side of ['h','m']){
let col=k===3?C:k===4?G:side==='h'?G:C;
if(k>=2){
let L=side==='h'?156:195;
let d=k===2?'<path d="M-7 0V-'+(L-17)+'l7 -17 7 17V0Z"/><path fill="black" d="M-8 -37h16v4H-8ZM-8 -48h16v4H-8Z"/>':k===5?'<path stroke="COLOR" stroke-width="3.5" fill="none" d="M0 -'+L+'L-10 -39 0 0 10 -39Z"/>':k===6?'<rect x="-6" y="-'+L+'" width="12" height="'+L+'" rx="6"/>':Array.from({length:side==='h'?18:22},(_,i)=>'<circle cy="'+(-L+3+i*8.8)+'" r="3.5"/>').join('');
fs.writeFileSync(art+'arm'+k+side+'.png',await render('<g transform="translate(32 212)" fill="COLOR">'+d+'</g>',col,k,64,232));
}
if(side==='m'&&(k===3||k===4))continue;
for(let n=0;n<=10;n++){
let d='',w=n===10?30:68;
if(n===10){col=k===4?G:'white';d=[36,68].map(y=>'<rect x="10" y="'+(y-5)+'" width="10" height="10" rx="'+(k===2?0:5)+'" fill="COLOR" '+(k===6?'stroke="black" stroke-width="12" paint-order="stroke"':'')+'/>').join('');if(k===6)d+=d.replaceAll('stroke-width="12"','stroke-width="0"')}
else{
if(k===1)for(let j of codes[n])d+='<path d="M-18 0L-13 -5H13L18 0L13 5H-13Z" transform="translate('+['22 0','43 18','43 54','22 72','1 54','1 18','22 36'][j]+') rotate('+('1245'.includes(j)?90:0)+')" fill="COLOR"/>';
if(k===3||k===4)d=dots[n].map((v,y)=>Array.from({length:5},(_,x)=>v&(16>>x)?'<circle cx="'+(2+x*10)+'" cy="'+9*y+'" r="3.7" fill="COLOR"/>':'').join('')).join('');
if(k===2||k>=5){
let stroke=(t,c)=>'<path d="'+(k===2?cyber[n]:paths[n])+'" stroke="'+c+'" stroke-width="'+t+'" fill="none" stroke-linecap="'+(k===2?'butt':'round')+'" stroke-linejoin="'+(k===2?'bevel':'round')+'"/>';
d=k===2?stroke(10,'COLOR'):k===5?stroke(14,'COLOR')+stroke(9,'black'):stroke(23,'black')+stroke(11,'COLOR')
}
d='<g transform="translate(12 12)">'+d+'</g>'
}
if(n===10&&side==='m')continue;
fs.writeFileSync(dir+'cy'+k+side+n+'.png',await render(d,col,k,w,96));
}
}
}
})()
