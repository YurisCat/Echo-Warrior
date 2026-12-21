const {chromium}=require('playwright');
const assert=require('node:assert/strict'),path=require('node:path'),fs=require('node:fs');
const {pathToFileURL}=require('node:url');
const dir=path.resolve(__dirname,'../../../out/config-tablet/handdrawn');
const url=pathToFileURL(path.join(dir,'icon-guide.html')).href;
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.CHROMIUM_PATH});
 try{
  const p=await browser.newPage({offline:true,viewport:{width:1460,height:940}}),errors=[];
  p.on('pageerror',e=>errors.push(e.message));p.setDefaultTimeout(3700);
  await p.goto(url);await p.evaluate(()=>document.fonts.ready);assert.deepEqual(errors,[]);
  const click=s=>p.click(s), card=k=>`.card[data-key="${k}"]`,nav=g=>`.nav[data-group="${g}"]`;
  assert.equal(await p.locator('.card').count(),41);
  await p.screenshot({path:path.join(dir,'icon-guide.png')});
  assert.ok(await p.evaluate(async()=>{
   for(const r of rows){if(!r.text||!r.name)return false;
    for(const [uri,size] of [[r.tile,r.canvas],[r.source,r.size]]){
     const im=new Image();im.src=uri;await im.decode();
     if(im.naturalWidth!==size[0]||im.naturalHeight!==size[1])return false;
    }
   }const art=rows.filter(r=>r.number);
   return rows.length===67&&art.every(r=>r.size[0]===16&&r.size[1]===16)&&new Set(art.map(r=>r.source)).size===41;
  }));
  for(const [id,file] of [['ase','right-icons-template.aseprite'],['sheet','right-icons.png']]){
   const download=p.waitForEvent('download');await click('#'+id);const tmp=await(await download).path();
   assert.ok(fs.readFileSync(tmp).equals(fs.readFileSync(path.join(dir,file))));
  }
  await click(card('attackSpeed'));const speed=await p.getAttribute('#zoomed','src');
  await click(card('weaponSpeedInheritance'));assert.equal(await p.innerText('#name'),'武器攻速继承');
  assert.notEqual(await p.getAttribute('#zoomed','src'),speed);
  assert.match(await p.innerText('#text'),/25%/);assert.equal(await p.locator('#zoomed').evaluate(im=>im.naturalWidth),16);
  await click('#mesh');assert.ok(!(await p.locator('#work').evaluate(el=>el.classList.contains('grid'))));
  await click('#checker');assert.ok(await p.locator('#stage').evaluate(el=>el.classList.contains('checker')));
  await click('#done');await p.reload();assert.equal(await p.innerText('#progress'),'1 / 41');
  await click('#pending');assert.equal(await p.locator('.card').count(),40);await click('#pending');
  for(const [i,n] of [8,6,7,6,8,6,9,17].entries()){
   await click(nav(i));assert.equal(await p.locator('.card').count(),n);
   assert.ok(await p.evaluate(()=>[...document.querySelectorAll('img')].every(im=>im.complete&&im.naturalWidth>0)));
  }
  await click(nav(-1));await click('#gridView');await p.screenshot({path:path.join(dir,'study','icon-grid.png')});
  await p.fill('#q','gongjili');assert.equal(await p.locator('.card').count(),2);
  await p.fill('#q','PVP');await click(card('pvpStyle'));assert.equal(await p.locator('#options div').count(),3);
  await p.fill('#q','未找到的条目');assert.ok(await p.isVisible('.empty'));await p.fill('#q','');
  await click('#listView');await click(nav(2));await click(card('weaponAreaEffectMode'));
  for(const width of [1210,1060,900,824,680,390,350]){
   await p.setViewportSize({width,height:812});await p.waitForTimeout(70);
   assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'horizontal overflow at '+width);
  }
  await click(card('weaponAreaEffectMode'));assert.ok(await p.isVisible('#inspect'));await click('#close');
  await p.screenshot({path:path.join(dir,'study','icon-mobile.png')});
  assert.deepEqual(errors,[]);console.log('PASS: 41 separate setting icons, 26 controls, all image sizes, PNG/ASE downloads, modes, progress, search and mobile.');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
