import chromium from '@sparticuz/chromium';
import puppeteer from 'puppeteer-core';
import fs from 'fs';
const times = process.argv.slice(2).map(Number);
const b = await puppeteer.launch({executablePath: await chromium.executablePath(), args:chromium.args, headless:true, defaultViewport:{width:1920,height:1080}});
const pg = await b.newPage();
pg.on('pageerror', e=>console.log('ERR', e.message));
await pg.goto('file://'+process.cwd()+'/'+(process.env.PAGE||'bharosa.html')+'');
await pg.evaluateHandle('document.fonts.ready');
fs.mkdirSync('snaps',{recursive:true});
for (const t of times){ await pg.evaluate(`render(${t})`); await pg.screenshot({path:`snaps/f_${t}.jpg`, type:'jpeg', quality:80}); }
await b.close();
