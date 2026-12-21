const {chromium}=require('playwright');
const assert=require('node:assert/strict'),path=require('node:path'),fs=require('node:fs');
const {pathToFileURL}=require('node:url');
const dir=path.resolve(__dirname,'../../../out/config-tablet/handdrawn');
const url=pathToFileURL(path.join(dir,'tooltip-editor.html')).href;
(async()=>{
  const browser=await chromium.launch({headless:true,executablePath:process.env.CHROMIUM_PATH});
  try{
    const page=await browser.newPage({offline:true,viewport:{width:1440,height:900}});
    page.setDefaultTimeout(3200);
    const errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    await page.goto(url);await page.evaluate(()=>document.fonts.ready);
    assert.deepEqual(errors,[]);
    assert.equal(await page.locator('textarea').count(),8);
    assert.equal(await page.innerText('#progress'),'已校对 65 / 65');
    assert.ok(await page.evaluate(()=>rows.every(r=>encode(decode(r.source))===r.source)));
    await page.screenshot({path:path.join(dir,'tooltip-editor.png')});
    await page.click('#review');
    assert.equal(await page.locator('textarea').count(),11);
    assert.equal(await page.locator('.entry .fine:visible').count(),11);
    assert.equal(await page.locator('.entry input:checked').count(),11);
    assert.match(await page.locator('textarea').first().inputValue(),/200%.*4 点.*12 点/);
    await page.screenshot({path:path.join(dir,'study-copy-review.png')});
    await page.locator('.entry').filter({hasText:'PVP 风格'}).locator('textarea').focus();
    assert.equal(await page.inputValue('#variant'),'1');
    assert.match(await page.textContent('#tip'),/可能致死[\s\S]*5 秒[\s\S]*不会刷新/);
    await page.selectOption('#variant','2');
    assert.match(await page.textContent('#tip'),/10 秒/);
    await page.click('[data-group="9"]');
    assert.equal(await page.locator('textarea').first().inputValue(),'已确认管理员身份\n修改将正常进行');
    assert.equal(await page.locator('textarea').last().inputValue(),'未检测到管理员身份\n修改将被驳回');
    await page.click('[data-group="-1"]');
    assert.equal(await page.locator('textarea').count(),65);
    assert.ok(await page.evaluate(()=>[...document.images].every(im=>im.hidden||im.naturalWidth>0)));
    await page.fill('#text-0','测试 50% 的加成。\n换行。');
    await page.locator('.entry input').first().check();
    await page.reload();
    assert.equal(await page.inputValue('#text-0'),'测试 50% 的加成。\n换行。');
    assert.ok(await page.locator('.entry input').first().isChecked());
    await page.fill('#q','动态举例');
    assert.equal(await page.locator('textarea').count(),1);
    await page.fill('textarea','缺少数值');
    await page.click('#export');
    assert.equal(await page.locator('.entry.invalid').count(),1);
    await page.fill('.entry.invalid textarea','攻速提高 {数值}%。');
    assert.match(await page.textContent('#tip'),/提高 25%。/);
    await page.fill('#q','风险提醒');
    await page.focus('textarea');
    assert.equal(await page.inputValue('#variant'),'1');
    assert.ok((await page.textContent('#tip')).includes(await page.inputValue('textarea')));
    const download=page.waitForEvent('download');
    await page.click('#export');
    const file=await (await download).path();
    assert.deepEqual(JSON.parse(fs.readFileSync(file,'utf8')),{
      'gui.echo_warrior.tuner.hint.attack':'测试 50%% 的加成。\n换行。',
      'gui.echo_warrior.tuner.speedExample':'攻速提高 %s%%。'
    });
    await page.evaluate(()=>localStorage.clear());await page.reload();
    await page.setInputFiles('#file',file);
    await page.waitForFunction(()=>document.querySelector('#text-0').value.includes('50%'));
    await page.click('[data-group="-1"]');await page.click('[data-view="edited"]');
    assert.equal(await page.locator('textarea').count(),2);
    await page.evaluate(()=>{
      localStorage.removeItem(storage);
      localStorage.setItem('echo.tuner.copy.zh.v1',JSON.stringify({
        [prefix+'hint.attack']:{value:'保留我的手写稿',done:true},
        [prefix+'hint.accessoryEffect']:{value:'过期的倍率说明',done:false},
        [prefix+'preview']:{value:'旧提示',done:false},
      }));
    });
    await page.goto(url+'#review');await page.reload();
    assert.deepEqual(await page.evaluate(()=>[
      byKey.get(prefix+'hint.attack').value,byKey.get(prefix+'hint.attack').done,
      rows.filter(r=>r.review&&r.done&&r.value===r.original).length,
      byKey.has(prefix+'preview'),byKey.has(prefix+'hint.equipmentGrowth'),
      byKey.has(prefix+'hint.protectOthers'),localStorage.getItem('echo.tuner.copy.zh.v1').includes('旧提示')
    ]),['保留我的手写稿',true,11,false,false,false,true]);
    await page.locator('.entry input').first().uncheck();
    await page.locator('textarea').first().fill('后续校订 150%');
    await page.reload();
    assert.equal(await page.locator('textarea').first().inputValue(),'后续校订 150%');
    assert.equal(await page.locator('.entry input').first().isChecked(),false);
    const downloadAll=page.waitForEvent('download');
    await page.click('#backup');
    const backup=await (await downloadAll).path();
    assert.equal(Object.keys(JSON.parse(fs.readFileSync(backup,'utf8')).entries).length,65);
    await page.evaluate(()=>localStorage.clear());await page.reload();
    page.once('dialog',d=>d.accept());
    await page.setInputFiles('#file',backup);
    await page.waitForFunction(()=>byKey.get(prefix+'hint.attack').value==='保留我的手写稿');
    await page.reload();
    assert.equal(await page.locator('textarea').first().inputValue(),'后续校订 150%');
    assert.equal(await page.locator('.entry input').first().isChecked(),false);
    for(const width of [1280,940,740,390]){
      await page.setViewportSize({width,height:800});
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    }
    assert.deepEqual(errors,[]);
    console.log('PASS: 65 strings, permission hints, approved copy, PvP variants, legacy drafts, full backup, edit export and viewports');
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
