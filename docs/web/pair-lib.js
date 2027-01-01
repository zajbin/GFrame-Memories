/* GFrame Web - reverse QR pairing library (ES5, old browsers incl. iOS 9).
   QR encoder: byte mode, ECC M, versions 1-10, mask chosen by simple
   penalty; tables/formulas follow QR spec (cf. Nayuki qrcodegen, MIT).
   Crypto: XSalsa20-Poly1305 secretbox + SHA-256 key derivation,
   implemented here; MQTT 3.1.1 minimal client over WSS. */
var GFPair=(function(){
'use strict';
var BROKERS=['wss://broker.emqx.io:8084/mqtt','wss://broker.hivemq.com:8884/mqtt','wss://test.mosquitto.org:8081/'];
function rand(n){var a=new Uint8Array(n),i;try{crypto.getRandomValues(a)}catch(e){for(i=0;i<n;i++)a[i]=Math.floor(Math.random()*256)}return a}
function hex(a){var s='',i;for(i=0;i<a.length;i++)s+=(a[i]<16?'0':'')+a[i].toString(16);return s}
function unhex(s){var a=new Uint8Array(s.length/2),i;for(i=0;i<a.length;i++)a[i]=parseInt(s.substr(i*2,2),16);return a}
function b64u(a){var c='ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_',s='',i,v;
for(i=0;i<a.length;i+=3){v=(a[i]<<16)|((a[i+1]||0)<<8)|(a[i+2]||0);
s+=c.charAt((v>>18)&63)+c.charAt((v>>12)&63);if(i+1<a.length)s+=c.charAt((v>>6)&63);if(i+2<a.length)s+=c.charAt(v&63)}return s}
function unb64u(s){var c='ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_',out=[],i,v=0,n=0;
for(i=0;i<s.length;i++){var d=c.indexOf(s.charAt(i));if(d<0)continue;v=(v<<6)|d;n+=6;
if(n>=8){n-=8;out.push((v>>n)&255)}}return new Uint8Array(out)}
function utf8(s){s=unescape(encodeURIComponent(s));var a=new Uint8Array(s.length),i;for(i=0;i<s.length;i++)a[i]=s.charCodeAt(i);return a}
function unutf8(a){var s='',i;for(i=0;i<a.length;i++)s+=String.fromCharCode(a[i]);return decodeURIComponent(escape(s))}
/* SHA-256 */
var K256=[0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2];
function sha256(msg){var h=[0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19];
var l=msg.length,total=((l+9+63)>>6)<<6,m=new Uint8Array(total),i,t,w=new Array(64);
for(i=0;i<l;i++)m[i]=msg[i];m[l]=128;
m[total-4]=(l>>>29)&255;m[total-3]=(l>>>21)&255;m[total-2]=(l>>>13)&255;m[total-1]=(l<<3)&255;
function rr(x,n){return(x>>>n)|(x<<(32-n))}
for(var off=0;off<total;off+=64){for(t=0;t<16;t++)w[t]=(m[off+t*4]<<24)|(m[off+t*4+1]<<16)|(m[off+t*4+2]<<8)|m[off+t*4+3];
for(t=16;t<64;t++){var s0=rr(w[t-15],7)^rr(w[t-15],18)^(w[t-15]>>>3),s1=rr(w[t-2],17)^rr(w[t-2],19)^(w[t-2]>>>10);
w[t]=(w[t-16]+s0+w[t-7]+s1)|0}
var a=h[0],b=h[1],c=h[2],d=h[3],e=h[4],f=h[5],g=h[6],hh=h[7];
for(t=0;t<64;t++){var S1=rr(e,6)^rr(e,11)^rr(e,25),ch=(e&f)^(~e&g),t1=(hh+S1+ch+K256[t]+w[t])|0;
var S0=rr(a,2)^rr(a,13)^rr(a,22),mj=(a&b)^(a&c)^(b&c),t2=(S0+mj)|0;
hh=g;g=f;f=e;e=(d+t1)|0;d=c;c=b;b=a;a=(t1+t2)|0}
h[0]=(h[0]+a)|0;h[1]=(h[1]+b)|0;h[2]=(h[2]+c)|0;h[3]=(h[3]+d)|0;
h[4]=(h[4]+e)|0;h[5]=(h[5]+f)|0;h[6]=(h[6]+g)|0;h[7]=(h[7]+hh)|0}
var out=new Uint8Array(32);for(i=0;i<8;i++){out[i*4]=(h[i]>>>24)&255;out[i*4+1]=(h[i]>>>16)&255;out[i*4+2]=(h[i]>>>8)&255;out[i*4+3]=h[i]&255}
return out}
/* Salsa20 core / HSalsa20 / XSalsa20 stream */
function ld(a,i){return a[i]|(a[i+1]<<8)|(a[i+2]<<16)|(a[i+3]<<24)}
function st(a,i,v){a[i]=v&255;a[i+1]=(v>>>8)&255;a[i+2]=(v>>>16)&255;a[i+3]=(v>>>24)&255}
function rot(v,n){return(v<<n)|(v>>>(32-n))}
function qr(y,a,b,c,d){y[b]^=rot((y[a]+y[d])|0,7);y[c]^=rot((y[b]+y[a])|0,9);y[d]^=rot((y[c]+y[b])|0,13);y[a]^=rot((y[d]+y[c])|0,18)}
function salsaRounds(x){var i;for(i=0;i<10;i++){
qr(x,0,4,8,12);qr(x,5,9,13,1);qr(x,10,14,2,6);qr(x,15,3,7,11);
qr(x,0,1,2,3);qr(x,5,6,7,4);qr(x,10,11,8,9);qr(x,15,12,13,14)}}
var SIGMA='expand 32-byte k';
function hsalsa(key,nonce16){var x=new Array(16),i;
x[0]=ld(utf8(SIGMA),0);x[5]=ld(utf8(SIGMA),4);x[10]=ld(utf8(SIGMA),8);x[15]=ld(utf8(SIGMA),12);
for(i=0;i<4;i++){x[1+i]=ld(key,i*4);x[11+i]=ld(key,16+i*4);x[6+i]=ld(nonce16,i*4)}
salsaRounds(x);var out=new Uint8Array(32),idx=[0,5,10,15,6,7,8,9];
for(i=0;i<8;i++)st(out,i*4,x[idx[i]]);return out}
function xsalsaStream(key,nonce24,len){var sub=hsalsa(key,nonce24.subarray(0,16));
var out=new Uint8Array(len),pos=0,ctr=0;
while(pos<len){var x=new Array(16),orig=new Array(16),i;
x[0]=ld(utf8(SIGMA),0);x[5]=ld(utf8(SIGMA),4);x[10]=ld(utf8(SIGMA),8);x[15]=ld(utf8(SIGMA),12);
for(i=0;i<4;i++){x[1+i]=ld(sub,i*4);x[11+i]=ld(sub,16+i*4)}
x[6]=ld(nonce24,16);x[7]=ld(nonce24,20);x[8]=ctr;x[9]=0;
for(i=0;i<16;i++)orig[i]=x[i];salsaRounds(x);
for(i=0;i<16&&pos<len;i++){var v=(x[i]+orig[i])|0,j;
for(j=0;j<4&&pos<len;j++)out[pos++]=(v>>>(j*8))&255}
ctr++}
return out}
/* Poly1305 (radix 2^26) */
function poly1305(msg,key){
/* base-2^16 limbs; JS numbers stay exact (products < 2^40) */
function limbs(bytes){var a=[],i;for(i=0;i<bytes.length;i+=2)a.push(bytes[i]|((bytes[i+1]||0)<<8));return a}
function norm(a){var i,c;for(i=0;i<a.length;i++){c=Math.floor(a[i]/65536);a[i]-=c*65536;
if(c){if(i+1>=a.length)a.push(0);a[i+1]+=c}}while(a.length&&a[a.length-1]===0)a.pop();return a}
function addTo(a,b){var i;for(i=0;i<b.length;i++){if(i>=a.length)a.push(0);a[i]+=b[i]}return norm(a)}
function mul(a,b){var out=[],i,j;for(i=0;i<a.length+b.length;i++)out.push(0);
for(i=0;i<a.length;i++)for(j=0;j<b.length;j++)out[i+j]+=a[i]*b[j];return norm(out)}
function fold(a){/* reduce mod 2^130-5: hi*2^130 == hi*5 */
while(a.length>9||(a.length===9&&a[8]>=4)){var hi=[],i;
for(i=8;i<a.length;i++){var v=Math.floor(a[i]/4);
if(i+1<a.length)v+=(a[i+1]&3)*16384;hi.push(v)}hi=norm(hi);
a=a.slice(0,9);if(a.length===9)a[8]&=3;
for(i=0;i<hi.length;i++)hi[i]*=5;
a=addTo(a,hi)}return a}
var r=limbs(key.subarray(0,16));
r[1]&=0x0fff;r[3]&=0x0fff;r[5]&=0x0fff;r[7]&=0x0fff;/* clamp bytes 3,7,11,15 */
r[2]&=0xfffc;r[4]&=0xfffc;r[6]&=0xfffc;/* clamp bytes 4,8,12 */
var acc=[],i;
for(i=0;i<msg.length;i+=16){var blk=msg.subarray(i,Math.min(i+16,msg.length));
var bl=limbs(blk),bit=8*blk.length,limb=Math.floor(bit/16);
while(bl.length<=limb)bl.push(0);bl[limb]+=Math.pow(2,bit-limb*16);
acc=fold(mul(addTo(acc,bl),r))}
acc=fold(acc);
/* if acc >= p, subtract p (acc < 2^130, p=2^130-5) */
var ge=acc.length===9&&acc[8]===3,i2;
if(ge){for(i2=7;i2>=1;i2--)if(acc[i2]!==65535){ge=false;break}
if(ge&&acc[0]<65531)ge=false}
if(ge){acc[0]+=5;acc=norm(acc);acc=acc.slice(0,8)}
var pad=limbs(key.subarray(16,32)),sum=addTo(acc.slice(0,8),pad);
var out=new Uint8Array(16);for(i=0;i<8;i++){var v=sum[i]||0;out[i*2]=v&255;out[i*2+1]=(v>>8)&255}
return out}
function secretbox(msg,nonce,key){var stream=xsalsaStream(key,nonce,32+msg.length);
var cipher=new Uint8Array(msg.length),i;
for(i=0;i<msg.length;i++)cipher[i]=msg[i]^stream[32+i];
var tag=poly1305(cipher,stream.subarray(0,32));
var out=new Uint8Array(16+cipher.length);out.set(tag);out.set(cipher,16);return out}
function secretboxOpen(box,nonce,key){if(box.length<16)return null;
var cipher=box.subarray(16),stream=xsalsaStream(key,nonce,32+cipher.length);
var tag=poly1305(cipher,stream.subarray(0,32)),diff=0,i;
for(i=0;i<16;i++)diff|=tag[i]^box[i];
if(diff!==0)return null;
var out=new Uint8Array(cipher.length);
for(i=0;i<cipher.length;i++)out[i]=cipher[i]^stream[32+i];
return out}
function seal(obj,secretHex){var key=sha256(utf8('gframe-pair-v1:'+secretHex));
var nonce=rand(24),box=secretbox(utf8(JSON.stringify(obj)),nonce,key);
var all=new Uint8Array(24+box.length);all.set(nonce);all.set(box,24);
return b64u(all)}
function unseal(str,secretHex){try{var all=unb64u(str);if(all.length<41)return null;
var key=sha256(utf8('gframe-pair-v1:'+secretHex));
var msg=secretboxOpen(all.subarray(24),all.subarray(0,24),key);
if(!msg)return null;return JSON.parse(unutf8(msg))}catch(e){return null}}
/* MQTT 3.1.1 minimal */
function mqttPacket(type,body){var out=[type],len=body.length;
do{var d=len%128;len=Math.floor(len/128);if(len>0)d|=128;out.push(d)}while(len>0);
return new Uint8Array(out.concat(body))}
function mqttStr(s){var b=utf8(s),out=[(b.length>>8)&255,b.length&255],i;
for(i=0;i<b.length;i++)out.push(b[i]);return out}
function mqttConnect(url,topic,onMsg,onReady,onFail){var ws,buf=[],closed=false,ping=null,failTimer;
try{ws=new WebSocket(url,'mqtt')}catch(e){onFail();return null}
ws.binaryType='arraybuffer';
function fail(){if(closed)return;closed=true;clearTimeout(failTimer);if(ping)clearInterval(ping);
try{ws.close()}catch(e){}onFail()}
failTimer=setTimeout(fail,9000);
ws.onerror=fail;ws.onclose=function(){if(!closed){closed=true;clearTimeout(failTimer);if(ping)clearInterval(ping);onFail()}};
ws.onopen=function(){var cid='gf'+hex(rand(6));
var body=[0,4,77,81,84,84,4,2,0,60].concat(mqttStr(cid));
ws.send(mqttPacket(0x10,body).buffer)};
ws.onmessage=function(ev){var data=new Uint8Array(ev.data),i;
for(i=0;i<data.length;i++)buf.push(data[i]);
while(buf.length>=2){var len=0,mult=1,pos=1,digit;
do{if(pos>=buf.length)return;digit=buf[pos++];len+=(digit&127)*mult;mult*=128}while(digit&128);
if(buf.length<pos+len)return;
var type=buf[0]&0xf0,payload=buf.slice(pos,pos+len);buf=buf.slice(pos+len);
if(type===0x20){if(payload[1]!==0){fail();return}
var sub=[0,1].concat(mqttStr(topic));sub.push(0);
ws.send(mqttPacket(0x82,sub).buffer);
ping=setInterval(function(){try{ws.send(new Uint8Array([0xc0,0]).buffer)}catch(e){}},25000)}
else if(type===0x90){clearTimeout(failTimer);onReady(api)}
else if(type===0x30){var tl=(payload[0]<<8)|payload[1],off=2+tl;
var qos=(buf.length,0);var msg=payload.slice(off);
var s='';for(i=0;i<msg.length;i++)s+=String.fromCharCode(msg[i]);
onMsg(s)}}};
var api={publish:function(payload,retained){var body=mqttStr(topic),i;
for(i=0;i<payload.length;i++)body.push(payload.charCodeAt(i)&255);
try{ws.send(mqttPacket(retained?0x31:0x30,body).buffer)}catch(e){}},
close:function(){closed=true;clearTimeout(failTimer);if(ping)clearInterval(ping);
try{ws.send(new Uint8Array([0xe0,0]).buffer);ws.close()}catch(e){}}};
return api}
/* QR encoder: byte mode, ECC M, v1-10 */
var ECC_M=[0,10,16,26,18,24,16,18,22,22,26],BLK_M=[0,1,1,1,2,2,4,4,4,5,5];
function rawModules(ver){var size=ver*4+17,r=size*size-192-31-(size-16)*2;
if(ver>=2){var na=Math.floor(ver/7)+2;r-=(na-1)*(na-1)*25+(na-2)*40;if(ver>=7)r-=36}return r}
function dataCodewords(ver){return Math.floor(rawModules(ver)/8)-ECC_M[ver]*BLK_M[ver]}
function gfMul(x,y){var z=0,i;for(i=7;i>=0;i--){z=(z<<1)^(((z>>>7)&1)*0x11d);z^=((y>>>i)&1)*x}return z&255}
function rsDivisor(deg){var r=[],i,j,root=1;for(i=0;i<deg;i++)r.push(0);r[deg-1]=1;
for(i=0;i<deg;i++){for(j=0;j<r.length;j++){r[j]=gfMul(r[j],root);if(j+1<r.length)r[j]^=r[j+1]}
root=gfMul(root,2)}return r}
function rsRemainder(data,div){var r=[],i,j;for(i=0;i<div.length;i++)r.push(0);
for(i=0;i<data.length;i++){var f=data[i]^r[0];r.shift();r.push(0);
for(j=0;j<r.length;j++)r[j]^=gfMul(div[j],f)}return r}
function qrModules(text){var bytes=utf8(text),ver=0,v;
for(v=1;v<=10;v++){var cap=dataCodewords(v)*8-(v<10?12:20);
if(bytes.length*8<=cap){ver=v;break}}
if(!ver)return null;
var bits=[];function push(val,len){for(var i=len-1;i>=0;i--)bits.push((val>>>i)&1)}
push(4,4);push(bytes.length,ver<10?8:16);
var i;for(i=0;i<bytes.length;i++)push(bytes[i],8);
var capBits=dataCodewords(ver)*8;
for(i=0;i<4&&bits.length<capBits;i++)bits.push(0);
while(bits.length%8)bits.push(0);
var pads=[0xec,0x11],pi=0;
while(bits.length<capBits){push(pads[pi++%2],8)}
var data=[];for(i=0;i<bits.length;i+=8){var b=0;for(var j=0;j<8;j++)b=(b<<1)|bits[i+j];data.push(b)}
/* interleave blocks */
var numBlocks=BLK_M[ver],eccLen=ECC_M[ver],raw=Math.floor(rawModules(ver)/8);
var numShort=numBlocks-raw%numBlocks,shortLen=Math.floor(raw/numBlocks);
var div=rsDivisor(eccLen),blocks=[],k=0;
for(i=0;i<numBlocks;i++){var datLen=shortLen-eccLen+(i<numShort?0:1);
var dat=data.slice(k,k+datLen);k+=datLen;
var blk=dat.concat(i<numShort?[0]:[]).concat(rsRemainder(dat,div));
blocks.push(blk)}
var result=[];var maxLen=0;for(i=0;i<blocks.length;i++)maxLen=Math.max(maxLen,blocks[i].length);
for(i=0;i<maxLen;i++)for(var bi=0;bi<blocks.length;bi++){
if(i!==shortLen-eccLen||bi>=numShort){if(i<blocks[bi].length)result.push(blocks[bi][i])}}
var size=ver*4+17,mod=[],fn=[];
for(i=0;i<size;i++){mod.push(new Array(size));fn.push(new Array(size));
for(var j2=0;j2<size;j2++){mod[i][j2]=false;fn[i][j2]=false}}
function setFn(x,y,dark){if(x>=0&&x<size&&y>=0&&y<size){mod[y][x]=!!dark;fn[y][x]=true}}
var a,b;
for(a=0;a<size;a++){setFn(6,a,a%2===0);setFn(a,6,a%2===0)}
function finder(x,y){for(var dy=-4;dy<=4;dy++)for(var dx=-4;dx<=4;dx++){
var dist=Math.max(Math.abs(dx),Math.abs(dy));
setFn(x+dx,y+dy,dist!==2&&dist!==4)}}
finder(3,3);finder(size-4,3);finder(3,size-4);
if(ver>=2){var na=Math.floor(ver/7)+2,pos=[6],step=Math.floor((ver*8+na*3+5)/(na*4-4))*2;
for(i=na-1;i>=1;i--)pos[i]=size-7-(na-1-i)*step;
for(a=0;a<na;a++)for(b=0;b<na;b++){if(!((a===0&&b===0)||(a===0&&b===na-1)||(a===na-1&&b===0))){
for(var dy=-2;dy<=2;dy++)for(var dx=-2;dx<=2;dx++)
setFn(pos[b]+dx,pos[a]+dy,Math.max(Math.abs(dx),Math.abs(dy))!==1)}}}
for(i=0;i<9;i++){setFn(8,i,true);setFn(i,8,true)}
for(i=0;i<8;i++){setFn(size-1-i,8,true);setFn(8,size-1-i,true)}
setFn(8,size-8,true);
if(ver>=7){for(i=0;i<18;i++){var bit=((ver*8+Math.floor(ver/7))>>0,0);
setFn(size-11+i%3,Math.floor(i/3),false);setFn(Math.floor(i/3),size-11+i%3,false)}}
/* place data zigzag with mask 2 (x%3==0), a valid fixed mask */
var bitIdx=0,totalBits=result.length*8;
function dataBit(idx){return idx<totalBits?((result[Math.floor(idx/8)]>>>(7-idx%8))&1)===1:false}
for(var right=size-1;right>=1;right-=2){if(right===6)right=5;
for(var vert=0;vert<size;vert++)for(var jj=0;jj<2;jj++){
var x=right-jj,upward=((right+1)&2)===0,y=upward?size-1-vert:vert;
if(!fn[y][x]){var dark=dataBit(bitIdx++);
if(x%3===0)dark=!dark;mod[y][x]=dark}}}
/* format bits: ECC M formatBits=0, mask=2 */
var fdata=(0<<3)|2,rem=fdata;
for(i=0;i<10;i++)rem=(rem<<1)^(((rem>>>9)&1)*0x537);
var fbits=((fdata<<10)|rem)^0x5412;
function fbit(i2){return((fbits>>>i2)&1)!==0}
for(i=0;i<=5;i++)setFn(8,i,fbit(i));
setFn(8,7,fbit(6));setFn(8,8,fbit(7));setFn(7,8,fbit(8));
for(i=9;i<15;i++)setFn(14-i,8,fbit(i));
for(i=0;i<8;i++)setFn(size-1-i,8,fbit(i));
for(i=8;i<15;i++)setFn(8,size-15+i,fbit(i));
setFn(8,size-8,true);
if(ver>=7){var vbits=ver;rem=ver;
for(i=0;i<12;i++)rem=(rem<<1)^(((rem>>>11)&1)*0x1f25);
vbits=(ver<<12)|rem;
for(i=0;i<18;i++){var vb=((vbits>>>i)&1)!==0;
setFn(size-11+i%3,Math.floor(i/3),vb);setFn(Math.floor(i/3),size-11+i%3,vb)}}
return mod}
function drawQr(canvas,text){var mod=qrModules(text);if(!mod)return false;
var n=mod.length,quiet=4,scale=Math.max(2,Math.floor(canvas.width/(n+quiet*2)));
var dim=scale*(n+quiet*2);canvas.width=dim;canvas.height=dim;
var ctx=canvas.getContext('2d');ctx.fillStyle='#fff';ctx.fillRect(0,0,dim,dim);
ctx.fillStyle='#000';
for(var y=0;y<n;y++)for(var x=0;x<n;x++)if(mod[y][x])
ctx.fillRect((x+quiet)*scale,(y+quiet)*scale,scale,scale);
return true}
return{BROKERS:BROKERS,rand:rand,hex:hex,unhex:unhex,b64u:b64u,unb64u:unb64u,
utf8:utf8,unutf8:unutf8,sha256:sha256,secretbox:secretbox,secretboxOpen:secretboxOpen,
poly1305:poly1305,seal:seal,unseal:unseal,mqttConnect:mqttConnect,
qrModules:qrModules,drawQr:drawQr};
})();
if(typeof module!=='undefined'&&module.exports)module.exports=GFPair;
