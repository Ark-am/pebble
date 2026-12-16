// Draw the Ark-am mark and our Watch graphics from curves at each target size.
// Requires sharp and @napi-rs/canvas. Run from the Android project root.
const {createCanvas, Path2D} = require('@napi-rs/canvas')
const fs = require('fs')
const sharp = require('sharp')
const res = 'app/src/main/res/'
const blue = '#2948CE', lime = '#D1F489', navy = '#111B39'
const ark = 'M251 162 Q256 159 261 162 Q278 176 284 195 C305 249 343 322 338 337 Q335 350 303 349 L281 349 Q270 349 270 338 L269 300 C269 289 275 289 278 298 L286 326 Q287 330 292 329 Q301 327 311 328 Q318 329 315 321 C306 292 278 228 268 202 Q256 176 244 202 C234 228 206 292 197 321 Q194 329 201 328 Q211 327 220 329 Q225 330 226 326 L234 298 C237 289 243 289 243 300 L242 338 Q242 349 231 349 L209 349 Q177 350 174 337 C169 322 207 249 228 195 Q234 176 251 162Z'
function rect(c,x,y,w,h,r,color) {
  c.beginPath(); c.roundRect(x,y,w,h,r); c.fillStyle=color; c.fill()
}
function grad(c,x,w,colors) {
  const g=c.createLinearGradient(x,0,x+w,0)
  colors.forEach((col,i)=>g.addColorStop(i/(colors.length-1),col)); return g
}
function mark(c,x,y,size,color) {
  c.save(); c.translate(x,y); c.scale(size/188,size/188); c.translate(-256,-256)
  c.fillStyle=color; c.fill(new Path2D(ark)); c.restore()
}
function icon(c,mono=false) {
  const fg=mono?'white':lime
  rect(c,176,55,160,402,27,fg)
  rect(c,110,101,292,310,68,fg)
  for (const y of [155,240,325]) rect(c,391,y,30,34,9,fg)
  rect(c,91,170,25,51,9,fg)
  if (mono) c.globalCompositeOperation='destination-out'
  mark(c,256,255,207,navy)
}
const numbers = ['01110/11011/11011/11011/11011/11011/01110','00110/01110/00110/00110/00110/00110/01111','01110/11011/11011/01110/11011/11011/01110']
function digit(c,value,x,y) {
  numbers[value].split('/').forEach((row,dy)=>[...row].forEach((bit,dx)=>{
    if(bit==='1') c.fillRect(x+dx*6,y+dy*5,6.15,5.15)
  }))
}
function watch(c,x,y,k) {
  c.save(); c.translate(x,y); c.rotate(0.232); c.scale(k,k)
  // Ribbed silicone strap, separate metal pushers, chamfer and LCD bezel.
  rect(c,-39,-300,78,600,7,grad(c,-39,78,['#152456','#4866E2','#7490FF','#5068DE','#142260']))
  for(let n=-50;n<50;n++)rect(c,-35,n*6,70,2.5,1,'#15276261')
  for(let n=0;n<6;n++)rect(c,-6,78+n*16,12,8,4,'#172D7F')
  for (const dir of [-1,1]) {
    rect(c,-40,dir*61-6,80,12,3,'#191E3A')
    rect(c,-39,dir*62-4,78,7,3,'#252F55')
  }
  for (const [a,b,h] of [[50,-44,22],[50,-10,20],[50,22,22],[-58,-37,23]]) {
    rect(c,a,b+2,9,h,3,'#0A1130'); rect(c,a,b,8,h-1,2,'#8391AD')
    rect(c,a,b,6,h-1,2,'#4B5776')
  }
  rect(c,-53,-62,107,129,17,'#101629')
  rect(c,-53,-64,106,127,17,grad(c,-53,106,['#737E91','#CBD2DF','#66758C','#414B69','#9CA9BF']))
  rect(c,-51,-62,102,123,15,'#101722')
  rect(c,-49,-60,98,119,14,grad(c,-49,98,['#232B40','#343D51','#161D2E']))
  rect(c,-43,-52,86,104,9,'#070D19')
  rect(c,-41,-50,82,100,7,'#ADC86D')
  rect(c,-41,-48,82,98,7,lime)
  c.fillStyle='#12213A'
  digit(c,1,-33,-39);digit(c,0,3,-39);digit(c,0,-33,4);digit(c,2,3,4)
  c.restore()
}
function paint(w,h,draw) {
  const cn=createCanvas(w,h);draw(cn.getContext('2d'));return cn.toBuffer('image/png')
}
function write(name,buf) {fs.mkdirSync(require('path').dirname(name),{recursive:true});fs.writeFileSync(name,buf)}
async function build() {
  const store=paint(1536,1536,c=>{c.scale(3,3); rect(c,0,0,512,512,0,blue);icon(c)})
  write('listing/app-icon-512.png',await sharp(store).resize(512).png().toBuffer())
  const legacy=paint(1536,1536,c=>{c.scale(3,3); rect(c,0,0,512,512,108,blue);icon(c)})
  for (const [density,size] of Object.entries({mdpi:48,hdpi:72,xhdpi:96,xxhdpi:144,xxxhdpi:192})) {
    write(res+'mipmap-'+density+'/ic_launcher.png',await sharp(legacy).resize(size).png().toBuffer())
  }
  for (const mono of [true,false]) {
    const pic=paint(1080,1080,c=>{c.translate(540,540);c.scale(1.43,1.43);c.translate(-256,-256);icon(c,mono)})
    write(res+'drawable-nodpi/'+(mono?'mark_mono':'mark_foreground')+'.png',await sharp(pic).resize(432).png().toBuffer())
  }
  write(res+'drawable-nodpi/watch.png',paint(640,880,c=>watch(c,320,440,4.23)))
  write(res+'drawable/ark.xml','<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="32dp" android:height="32dp" android:viewportWidth="512" android:viewportHeight="512">\n    <group android:pivotX="256" android:pivotY="256" android:scaleX="2.58" android:scaleY="2.58">\n        <path android:fillColor="#2948CE" android:pathData="'+ark+'"/>\n    </group>\n</vector>\n')
  const feature=paint(2048,1000,c=>{
    c.scale(2,2);rect(c,0,0,1024,500,0,blue)
    watch(c,765,250,2.6)
    mark(c,142,148,74,lime)
    c.fillStyle='white'; c.font='bold 98px "Avenir Next", "Helvetica Neue", sans-serif'
    c.fillText('Ark-Link',103,286)
    c.fillStyle='#D8E1FF';c.font='32px "Avenir Next", sans-serif'
    c.fillText('For Pebble watches',108,350)
  })
  write('listing/feature-graphic-1024x500.png',await sharp(feature).resize(1024).removeAlpha().png().toBuffer())
}
build().catch(e=>{console.error(e);process.exitCode=1})
