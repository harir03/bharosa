import chromium from '@sparticuz/chromium';
import puppeteer from 'puppeteer-core';
import { spawn } from 'child_process';
const [,, startF, endF, out] = process.argv; const FPS=30;
const b = await puppeteer.launch({executablePath: await chromium.executablePath(), args:chromium.args, headless:true, defaultViewport:{width:1920,height:1080}});
const pg = await b.newPage();
pg.on('pageerror', e=>console.log('ERR', e.message));
await pg.goto('file://'+process.cwd()+'/'+(process.env.PAGE||'bharosa.html')+'');
await pg.evaluateHandle('document.fonts.ready');
const ff = spawn('ffmpeg',['-y','-loglevel','error','-f','image2pipe','-framerate',String(FPS),'-c:v','mjpeg','-i','-','-c:v','libx264','-preset','medium','-crf','18','-pix_fmt','yuv420p','-r',String(FPS),out],{stdio:['pipe','inherit','inherit']});
for (let f=+startF; f<+endF; f++){
  await pg.evaluate(`render(${(f/FPS).toFixed(4)})`);
  const buf = await pg.screenshot({type:'jpeg', quality:95, optimizeForSpeed:true});
  if(!ff.stdin.write(buf)) await new Promise(r=>ff.stdin.once('drain',r));
  if(f%300===0) console.log(out, f);
}
ff.stdin.end(); await new Promise(r=>ff.on('close',r)); await b.close();
