const {chromium}=require('playwright');
const path=require('node:path'),{pathToFileURL}=require('node:url'),fs=require('node:fs'),assert=require('node:assert/strict');
const out=path.resolve(__dirname,'../../../out/config-tablet/final');
const url=pathToFileURL(path.join(out,'echo-tablet.html')).href;
const dir=path.join(out,'reference');
fs.mkdirSync(dir,{recursive:true});
const row=(key,part='')=>`.line[data-key="${key}"] ${part}`;
const tab=i=>`.tab[data-page="${i}"]`;
const errors=[];
async function run(browser,task){
  const p=await browser.newPage({viewport:{width:1360,height:844},offline:true});
  p.on('pageerror',e=>{errors.push(e.message);console.error(e)});
  p.setDefaultTimeout(3800);
  await p.goto(url);await p.evaluate(()=>document.fonts.ready);
  await task(p);await p.close();assert.deepEqual(errors,[]);
}
async function set(p,key,v){
  await p.click(row(key,'.value'));await p.fill(row(key,'.digits input'),String(v));await p.keyboard.press('Enter');
}
async function test(p){
  const val=k=>p.evaluate(k=>draft[k],k);
  const click=s=>p.click(s),group=i=>click(tab(i));
  const role=async i=>{await click('#role');await click(`[data-role="${i}"]`)};
  const drag=async(s,delta,hold=0)=>{
    const b=await p.locator(s).boundingBox();
    await p.mouse.move(b.x+b.width/2,b.y+b.height/2);await p.mouse.down();
    await p.mouse.move(b.x+b.width/2+delta,b.y+b.height/2,{steps:6});if(hold)await p.waitForTimeout(hold);
    await p.mouse.up();
  };
  assert.deepEqual(await p.evaluate(()=>[fields.length,settings.length,fields.filter(f=>!art[f.icon]).length,
    attributes.every(f=>ratio(f,1)===.5),document.fonts.check('8px Grid')]),[42,90,0,true,true]);
  await drag(row('attack','.thumb'),108);assert.equal(await val('attack'),5);
  await click('#undo');assert.equal(await val('attack'),1);
  await drag(row('attackSpeed','.value'),-40);assert.equal(await val('attackSpeed'),.9);
  await p.keyboard.down('Shift');await click(row('attackSpeed','.less'));await p.keyboard.up('Shift');
  assert.equal(await val('attackSpeed'),.899);
  await set(p,'attackSpeed',.0075);assert.equal(await val('attackSpeed'),.0075);
  await set(p,'reach',1.3);await p.click('#individual');await click('.hero-option[data-hero=egyptian_archer]');
  await set(p,'reach',.73);await click('#shared');assert.equal(await val('reach'),1.3);
  await click('#portraits [data-hero=egyptian_archer]');assert.equal(await p.innerText(row('reach','.value')),'0.73×');
  await click(row('reach','.single'));assert.equal(await p.innerText(row('reach','.value')),'1.30×');await click('#undo');
  await group(1);await set(p,'maxLevel',2000);
  assert.ok(await p.isVisible(row('maxLevel','.beyond')));await click(row('maxLevel','.beyond'));assert.equal(await val('maxLevel'),200);
  await click('#undo');assert.equal(await val('maxLevel'),2000);
  await drag(row('maxLevel','.more'),0,650);assert.ok(await val('maxLevel')>=2003);
  await click('#undo');assert.equal(await val('maxLevel'),2000);
  await set(p,'maxLevel',1000001);assert.equal(await val('maxLevel'),2000);await p.keyboard.press('Escape');
  await set(p,'maxLevel',1000000);assert.ok(await p.isDisabled(row('maxLevel','.more')));
  await group(2);
  assert.deepEqual(await p.evaluate(()=>fields.filter(f=>f.group===gearPage).map(f=>draft[f.key])),
    [50,50,50,100,'restore',true,true,false]);
  assert.ok(await p.evaluate(()=>groups[gearPage].left.every(f=>ratio(f,f.initial)===.5)&&list.scrollHeight-list.clientHeight===42));
  assert.equal(await p.locator('#party:visible').count(),0);
  assert.ok(await p.isDisabled(row('equipmentGrowth','.toggle')));
  await click(row('equipmentGrowth','.name'));assert.match(await p.innerText('#dialog'),/待讨论/);await click('#dismiss');
  await p.hover(row('weaponSpeedInheritance','.name'));await p.waitForSelector('#tip',{state:'visible'});
  assert.deepEqual(await p.locator('.examples b').allTextContents(),['-25%','不变','+25%']);
  await set(p,'weaponSpeedInheritance',80);assert.equal(await val('attackSpeed'),.0075);
  await p.hover(row('weaponSpeedInheritance','.name'));await p.waitForSelector('#tip',{state:'visible'});
  assert.deepEqual(await p.locator('.examples b').allTextContents(),['-40%','不变','+40%']);
  await set(p,'armorInheritance',0);await set(p,'weaponDamageInheritance',75);
  await click('#bonuses');assert.deepEqual(await p.locator('#dialog .summary-row span').allTextContents(),
    ['50% → 草稿 0%','50% → 草稿 75%','50% → 草稿 80%']);await click('#dismiss');
  const mode=row('weaponAreaEffectMode','.choice');
  await click(mode);
  assert.deepEqual(await p.locator('[data-choice] b').allTextContents(),['A','B','C']);
  assert.match(await p.innerText('#modeHelp'),/尽可能还原 · 默认/);
  await p.hover('[data-choice="1"]');assert.match(await p.innerText('#modeHelp'),/数值失衡.*服务器/);
  await click('[data-choice="1"]');assert.equal(await val('weaponAreaEffectMode'),'party');
  await click(mode);await click('[data-choice="2"]');assert.equal(await val('weaponAreaEffectMode'),'balanced');
  await click('#undo');assert.equal(await val('weaponAreaEffectMode'),'party');
  await click(row('equipmentEnchantments','.toggle'));await click(row('modSpecialEffects','.toggle'));
  assert.equal(await val('preserveEnchantWithMobBooks'),true);
  await click('#reset');await click('#some');assert.equal(await val('weaponAreaEffectMode'),'restore');
  assert.equal(await val('weaponSpeedInheritance'),50);await click('#undo');
  await group(3);await click(row('death','.choice'));await click('[data-choice="2"]');
  await p.fill('#query','攻速');assert.equal(await p.locator('.line .stepper').count(),2);
  await p.fill('#query','疯狂派对');assert.equal(await p.locator('.line').count(),1);await click('#clear');
  await click('#save');assert.ok((await p.innerText('.summary')).includes('埃及弓箭手'));await click('#confirm');
  await p.reload();assert.deepEqual(await p.evaluate(()=>[draft.maxLevel,draft.attackSpeed,draft['egyptian_archer.reach'],draft.death,draft.weaponAreaEffectMode,draft.equipmentEnchantments,draft.modSpecialEffects]),[1000000,.0075,.73,2,'party',false,false]);
  await group(2);await click('#bonuses');
  assert.deepEqual(await p.locator('#dialog .summary-row span').allTextContents(),['0%','75%','80%']);await click('#dismiss');
  await role(1);assert.equal(await val('attackSpeed'),1);assert.equal(await val('weaponSpeedInheritance'),50);
  await set(p,'weaponSpeedInheritance',65);await group(0);await set(p,'attackSpeed',1.35);await click('#save');await click('#confirm');await role(2);assert.equal(await val('attackSpeed'),1.35);
  assert.ok(await p.isDisabled('#save'));await click(row('attack','.name'));await click('#dismiss');
  await group(2);await click(row('weaponAreaEffectMode','.name'));assert.ok(await p.isDisabled('[data-choice="2"]'));
  await p.locator('[data-choice="2"]').press('Enter');
  assert.equal(await val('weaponAreaEffectMode'),'restore');await click('#dismiss');
  await click('#bonuses');assert.deepEqual(await p.locator('#dialog .summary-row span').allTextContents(),['50%','50%','65%']);await click('#dismiss');
  await role(0);await click('#reset');await click('#everything');assert.equal(await val('attackSpeed'),1);await click('#undo');
  await click('#close');await click('#item');
  await p.evaluate(()=>$('toast').hidden=true);
  for(const [width,height,scale] of [[1360,844,3],[1280,720,3],[1024,600,2],[1920,1080,4],[430,275,1]]){
    await p.setViewportSize({width,height});await p.waitForFunction(n=>viewScale===n,scale);
    for(let i=0;i<6;i++){
      await group(i);
      const issues=await p.evaluate(()=>{
        const issues=[];
        for(const e of all('#device,#screen,.name span,.tab b,.heading,.value,.toggle,.choice,#title,.section-name,.scope-flag')){
          if(e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+1)issues.push([e.className,e.textContent.slice(0,16),e.clientWidth,e.scrollWidth]);
        }
        return issues;
      });
      assert.deepEqual(issues,[],`${scale}x / ${i} ${JSON.stringify(issues)}`);
      if(i===2){
        await click(mode);await p.hover('[data-choice="1"]');
        assert.ok(await p.evaluate(()=>all('#dialog,#modeHelp,.mode').every(e=>e.scrollWidth<=e.clientWidth&&e.scrollHeight<=e.clientHeight)));
        await click('#dismiss');
      }
    }
    await group(0);
    for(const id of await p.evaluate(()=>relics)){
      await click(`#portraits [data-hero=${id}]`);
      assert.ok(await p.evaluate(()=>$('title').getBoundingClientRect().right<$('count').getBoundingClientRect().left&&$('count').getBoundingClientRect().right<=$('party').getBoundingClientRect().left));
    }
  }
  console.log('Passed all categories, six heroes, integer scaling, data entry, dragging, long press, undo, save, roles and reset.');
}
async function migration(p){
  await p.evaluate(()=>localStorage.setItem('echo.pixel.v1.local',JSON.stringify({
    armorEffect:100,weaponEffect:120,accessoryEffect:85,gearEnchant:false,gearAffixes:false,gearCurve:{on:true,from:0,to:80,low:20,high:100},
    maxLevel:2000,'egyptian_archer.reach':.67
  })));
  await p.goto(url+'#equipment');await p.reload();
  assert.equal(await p.innerText('#title'),'装备饰品');
  assert.deepEqual(await p.evaluate(()=>[...fields.filter(f=>f.group===gearPage).map(f=>draft[f.key]),draft.maxLevel,draft['egyptian_archer.reach']]),
    [50,50,50,85,'restore',true,true,false,2000,.67]);
  await set(p,'weaponDamageInheritance',90);await p.click('#save');await p.click('#confirm');
  assert.ok(await p.evaluate(()=>!('equipmentGrowth' in JSON.parse(localStorage.getItem(storageKey())))&&JSON.parse(localStorage.getItem(storageKey(1))).weaponEffect===120));
  console.log('Passed v1 preview migration and equipment deep link.');
}
async function transfer(p){
  const click=s=>p.click(s);
  const choose=async doc=>{
    const [picker]=await Promise.all([p.waitForEvent('filechooser'),click('#importConfig')]);
    await picker.setFiles({name:'回声预设.json',mimeType:'application/json',buffer:Buffer.from(typeof doc==='string'?doc:JSON.stringify(doc))});
  };
  const download=async selector=>{
    await click('#exportConfig');
    const [file]=await Promise.all([p.waitForEvent('download'),click(selector)]);
    return JSON.parse(fs.readFileSync(await file.path(),'utf8'));
  };
  await set(p,'attack',2);await click('#portraits [data-hero=egyptian_archer]');await set(p,'reach',1.3);
  await click(tab(2));await set(p,'weaponSpeedInheritance',65);
  await click(row('weaponAreaEffectMode','.choice'));await click('[data-choice="1"]');
  const defaults=await download('#exportSaved'),custom=await download('#exportDraft');
  assert.equal(defaults.settings.attack,1);
  assert.equal(defaults.settings['egyptian_archer.reach'],null);
  assert.equal(custom.settings['egyptian_archer.reach'],1.3);
  assert.equal(custom.settings.weaponAreaEffectMode,'party');
  assert.equal(Object.keys(custom.settings).length,89);
  assert.ok(!('equipmentGrowth' in custom.settings));
  await choose(defaults);await click('[data-cancel]');
  assert.equal(await p.evaluate(()=>draft.attack),2);
  await choose(defaults);await click('#applyImport');
  assert.equal(await p.evaluate(()=>dirtyFields().length),0);
  await click('#undo');assert.deepEqual(await p.evaluate(()=>snapshot(draft)),custom);
  await click('#close');await click('#discard');await click('#item');
  await click('#role');await click('[data-role="1"]');
  await choose(custom);await p.waitForSelector('#applyImport');
  assert.equal(await p.locator('.import-list .summary-row').count(),4);
  assert.match(await p.innerText('#dialog'),/埃及弓箭手/);await click('#applyImport');
  assert.deepEqual(await p.evaluate(()=>snapshot(draft)),custom);
  assert.deepEqual(await p.evaluate(()=>snapshot(saved)),defaults);
  await click('#save');await click('#confirm');
  assert.deepEqual(await download('#exportSaved'),custom);
  await choose(custom);await p.waitForFunction(()=>$('toast').textContent.includes('相同'));
  for(const invalid of ['{',{}, {...custom,version:2},{...custom,settings:{}},...[
    {maxLevel:-1},{equipmentGrowth:true},{weaponAreaEffectMode:'other'},{attack:null},{equipmentEnchantments:0},{'roman_legionary.attack':-1}
  ].map(patch=>({...custom,settings:{...custom.settings,...patch}}))]){
    await choose(invalid);await p.waitForSelector('.file-issue');
    assert.deepEqual(await p.evaluate(()=>snapshot(draft)),custom);await click('#dismiss');
  }
  await click('#role');await click('[data-role="2"]');
  assert.ok(await p.isDisabled('#importConfig')&&await p.isDisabled('#exportConfig'));
  await click('#role');await click('[data-role="0"]');
  assert.deepEqual(await p.evaluate(()=>snapshot(draft)),defaults);
  console.log('Verified JSON round trips, saved/draft separation, cancellation, undo, invalid inputs and roles.');
}
async function capture(p){
  const quiet=async()=>{await p.mouse.move(0,0);await p.waitForTimeout(60)};
  const shot=async name=>{await quiet();await p.screenshot({path:path.join(out,name+'.png')})};
  const scale=async n=>{await p.evaluate(n=>{scaleChoice=n;setZoom()},n);await quiet()};
  const clip=async(name,sel='#device')=>{
    const b=await p.locator(sel).boundingBox();
    if(await p.isVisible('#tip')){
      const t=await p.locator('#tip').boundingBox();
      b.height=Math.max(b.height,t.y+t.height+6-b.y);
    }
    await p.screenshot({path:path.join(dir,name+'.png'),clip:b,omitBackground:true});
  };
  const group=async i=>{await p.click(tab(i));await p.evaluate(()=>list.scrollTop=0);await quiet()};
  const clean=()=>p.addStyleTag({content:`html,body{background:transparent!important}#scene,#preview-tools{display:none!important}.case{filter:none!important}`});
  await shot('preview');await p.click('#theme');await shot('walnut');await p.click('#theme');
  await clean();await scale(2);
  const metric=async names=>p.evaluate(names=>{
    const box=device.getBoundingClientRect();
    return Object.fromEntries(names.map(sel=>{
      const r=document.querySelector(sel).getBoundingClientRect();
      return [sel,[(r.x-box.x)/viewScale,(r.y-box.y)/viewScale,r.width/viewScale,r.height/viewScale]];
    }));
  },names);
  const coords=await metric(['#device','#screen','header','aside','#find','.tab','.tab img','.tab b','#content','.heading','#portraits','#portraits button','.scope-picker','#list','.section-name','.line','.name img','.name span','.single','.range','.track','.thumb','.stepper','.less','.digits','.more','#rail','footer','#undo','#reset','#save','.brand img','#role','#theme','#close','#importConfig','#exportConfig','#importConfig i','#exportConfig i','#help','#status']);
  assert.ok(Object.values(coords).flat().every(Number.isInteger),JSON.stringify(coords));
  console.log(JSON.stringify(coords));fs.writeFileSync(path.join(out,'layout.json'),JSON.stringify(coords,null,2));
  const gearLayout=[];
  const fileLayout=[];
  async function measure(state,labels,layout=gearLayout){
    const boxes=await metric(Object.values(labels));
    for(const [label,selector] of Object.entries(labels))layout.push([state,label,...boxes[selector]]);
  }
  for(const theme of ['mint','blue']){
    await p.evaluate(t=>skin(t),theme);
    for(const n of [1,2,3]){await scale(n);await clip(theme+'-'+n+'x')}
    await scale(1);
    const hide=await p.addStyleTag({content:`#device *{-webkit-text-fill-color:transparent!important;text-shadow:none!important;caret-color:transparent!important}#device input::placeholder{color:transparent!important}#device img{visibility:hidden}`});
    await clip(theme+'-controls');
    await hide.evaluate(e=>e.remove());
  }
  await p.evaluate(()=>skin('mint'));await scale(2);
  for(let i=0;i<6;i++){
    await group(i);await clip('page-'+(i+1));
    if(i===2)await measure('装备首屏',{
      生效中的加成:'#bonuses',盔甲属性继承:row('armorInheritance'),武器攻击力继承:row('weaponDamageInheritance'),
      武器攻速继承:row('weaponSpeedInheritance'),饰品效果倍率:row('accessoryEffect'),武器群攻特效:row('weaponAreaEffectMode'),
      三选一按钮:row('weaponAreaEffectMode','.choice'),装备附魔:row('equipmentEnchantments'),附魔开关:row('equipmentEnchantments','.switch')
    });
    if(await p.evaluate(()=>list.scrollHeight>list.clientHeight)){
      await p.evaluate(()=>list.scrollTop=list.scrollHeight);await quiet();await clip('page-'+(i+1)+'-end');
      if(i===2)await measure('下滚 42 格',{模组特殊效果:row('modSpecialEffects'),装备随等级成长:row('equipmentGrowth')});
    }
  }
  await group(0);await p.hover(row('reach','.name'));await p.waitForSelector('#tip',{state:'visible'});await clip('tooltip');
  await p.hover(row('attack','.range'));await clip('ticks');await quiet();
  await p.click('#individual');await quiet();await clip('picker');
  await p.click('.hero-option[data-hero=egyptian_archer]');await set(p,'reach',1.3);await quiet();await clip('hero');
  await group(1);await set(p,'maxLevel',2000);await quiet();await clip('custom');
  await group(2);
  await p.hover(row('weaponSpeedInheritance','.name'));await p.waitForSelector('#tip',{state:'visible'});await clip('weapon-speed');
  await p.click(row('weaponAreaEffectMode','.choice'));await quiet();await clip('weapon-modes');
  await measure('群攻弹窗',{弹窗:'#dialog',尽可能还原:'[data-choice="0"]',疯狂派对:'[data-choice="1"]',无聊平衡:'[data-choice="2"]',说明区:'#modeHelp'});
  assert.ok(gearLayout.every(r=>r.slice(2).every(Number.isInteger)),JSON.stringify(gearLayout));
  fs.writeFileSync(path.join(out,'equipment-layout.json'),JSON.stringify(gearLayout,null,2));
  await p.hover('[data-choice="1"]');await clip('weapon-party');await p.click('[data-choice="1"]');
  await set(p,'weaponDamageInheritance',75);await p.click('#bonuses');await quiet();await clip('bonuses');await p.click('#dismiss');
  await p.click('#save');await quiet();await clip('review');await p.click('#dismiss');
  await p.click('#exportConfig');await quiet();await clip('export-config');
  await measure('导出配置',{弹窗:'#dialog',已生效配置:'#exportSaved',当前草稿:'#exportDraft'},fileLayout);await p.click('#dismiss');
  await p.evaluate(()=>showImport('回声预设.json',snapshot(saved).settings));await quiet();await clip('import-config');
  await measure('导入配置',{弹窗:'#dialog',文件名:'#fileName',差异列表:'.import-list',取消:'[data-cancel]',载入草稿:'#applyImport'},fileLayout);
  assert.ok(fileLayout.every(r=>r.slice(2).every(Number.isInteger)),JSON.stringify(fileLayout));
  fs.writeFileSync(path.join(out,'transfer-layout.json'),JSON.stringify(fileLayout,null,2));await p.click('#dismiss');
  await p.click('#close');await p.click('#discard');await p.click('#item');
  await p.click('#role');await quiet();await clip('role');await p.click('[data-role="2"]');await p.evaluate(()=>$('toast').hidden=true);
  await group(0);await clip('readonly');
  console.log('Exported drawing references.');
}
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,headless:true,args:['--disable-gpu']});
  try{
    for(const task of [capture,test,migration,transfer])await run(browser,task);
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
