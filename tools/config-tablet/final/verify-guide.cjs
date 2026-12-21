const {chromium}=require('playwright');
const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url'),assert=require('node:assert/strict');
const out=path.resolve(__dirname,'../../../out/config-tablet/final');
const url=pathToFileURL(path.join(out,'drawing-guide.html')).href;
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,headless:true,args:['--disable-gpu']});
  try{
    const p=await browser.newPage({viewport:{width:1440,height:990},offline:true});
    const errors=[];
    p.on('pageerror',e=>errors.push(String(e)));
    p.setDefaultTimeout(3500);
    const shot=async name=>{
      await p.mouse.move(0,0);await p.waitForTimeout(100);
      await p.screenshot({path:path.join(out,'guide-'+name+'.png')});
    };
    const tab=i=>p.locator('#nav button').nth(i).click();
    const button=(parent,name)=>p.locator(parent).getByRole('button',{name,exact:true}).click();
    await p.goto(url);await shot('preview');
    assert.equal(await p.innerText('#dim'),'56 × 16');
    assert.deepEqual(await p.evaluate(()=>selectedBox()),[105,9,56,16]);
    await p.locator('#diagram').click({position:{x:346,y:30}});
    assert.deepEqual(await p.evaluate(()=>selectedBox()),[169,12,9,9]);
    await p.click('[data-id="#exportConfig"]');assert.deepEqual(await p.evaluate(()=>selectedBox()),[165,9,56,16]);
    await p.locator('#diagram').click({position:{x:226,y:144}});
    assert.deepEqual(await p.evaluate(()=>selectedBox()),[109,66,18,18]);
    await p.locator('#diagram').click({position:{x:34,y:124}});
    assert.equal(await p.innerText('#dim'),'18 × 18');
    assert.ok(await p.isVisible('.focus.icon-slot'));
    await p.locator('#diagram').click({position:{x:34,y:172}});
    assert.equal(await p.evaluate(()=>selectedBox()[1]),81);
    await p.click('#grid');await shot('grid');await p.selectOption('#select','.thumb');
    const [download]=await Promise.all([p.waitForEvent('download'),p.click('#crop')]);
    const data=fs.readFileSync(await download.path());
    assert.deepEqual([data.readUInt32BE(16),data.readUInt32BE(20)],[6,10]);
    await p.click('#theme');await p.locator('#views button').nth(1).click();await p.locator('#sizes button').nth(0).click();
    await tab(1);assert.equal(await p.locator('#checklist tr').count(),17);
    await tab(2);await button('#filter','全部控件');
    assert.equal(await p.locator('.part').count(),54);await shot('parts');
    await button('#filter','分类与属性图标');assert.equal(await p.locator('.part').count(),48);await shot('icons');
    await tab(4);assert.equal(await p.locator('.color').count(),21);
    await tab(0);await p.click('#transferJump');
    assert.equal(await p.innerText('#state-name'),'导入配置');
    assert.equal(await p.locator('#gearParts button').count(),5);
    await p.locator('#gearParts button').filter({hasText:'载入草稿'}).click();await shot('transfer');
    await button('#state-list','导出配置');
    assert.equal(await p.locator('#gearParts button').count(),3);
    assert.equal(await p.getAttribute('#sceneCSV','href'),'transfer-coordinates.csv');
    await tab(0);await p.click('#equipmentJump');
    assert.equal(await p.innerText('#state-name'),'装备首屏');
    assert.equal(await p.locator('#gearParts button').count(),9);
    await p.locator('#gearParts button').filter({hasText:'三选一按钮'}).click();
    assert.ok(await p.isVisible('#gearFocus'));await shot('equipment');
    await button('#state-list','装备下半');assert.equal(await p.locator('#gearParts button').count(),2);
    await button('#state-list','风险提醒');
    await p.locator('#gearParts button').filter({hasText:'疯狂派对'}).click();
    assert.equal(await p.locator('#gearParts button').count(),5);
    const box=await p.locator('#gearFocus').boundingBox(),base=await p.locator('#state').boundingBox();
    assert.deepEqual([box.x-base.x,box.y-base.y,box.width,box.height].map(Math.round),[160,196,512,42]);
    await shot('states');
    assert.ok(await p.evaluate(async()=>{
      for(const [id] of states){
        const img=new Image();img.src=imgs[id];await img.decode();
        if(img.naturalWidth!==832||img.naturalHeight<464)return false;
      }
      return true;
    }));
    await p.goto(url+'#equipment');await p.reload();
    assert.equal(await p.innerText('#state-name'),'装备首屏');
    await p.click('#gearMap a:not([download])');assert.equal(await p.innerText('#title'),'装备饰品');
    await p.goto(url);await p.setViewportSize({width:1024,height:760});await shot('small');
    await p.setViewportSize({width:390,height:844});await shot('mobile');await p.click('#equipmentJump');
    assert.ok(await p.evaluate(()=>document.body.scrollWidth<=document.body.clientWidth));
    assert.deepEqual(errors,[]);
    console.log('Verified guide, sprite counts, equipment measurements, images, offline links, crop and mobile layout.');
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
