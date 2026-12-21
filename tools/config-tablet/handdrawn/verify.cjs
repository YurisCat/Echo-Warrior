const {chromium}=require('playwright');
const assert=require('node:assert/strict'),path=require('node:path'),fs=require('node:fs');
const {pathToFileURL}=require('node:url');
const dir=path.resolve(__dirname,'../../../out/config-tablet/handdrawn');
const out=path.join(dir,'study');
fs.mkdirSync(out,{recursive:true});
const file=pathToFileURL(path.join(dir,'echo-tablet.html')).href;
const row=(key,sel='')=>`.line[data-key="${key}"] ${sel}`;
const errors=[];
(async()=>{
  const browser=await chromium.launch({headless:true,executablePath:process.env.CHROMIUM_PATH});
  try{
    const p=await browser.newPage({offline:true,viewport:{width:1440,height:840}});
    p.on('pageerror',e=>{errors.push(e.message);console.error(e.message)});
    p.setDefaultTimeout(2800);
    const capture=async name=>{
      await p.mouse.move(0,0);await p.waitForTimeout(60);
      await p.screenshot({path:path.join(out,name+'.png')});
    };
    const click=s=>p.click(s), tab=i=>click(`[data-page="${i}"]`), esc=()=>p.keyboard.press('Escape');
    const set=async(key,n)=>{
      await click(row(key,'.value'));await p.fill(row(key,'input'),String(n));await p.keyboard.press('Enter');
    };
    const val=key=>p.evaluate(k=>draft[k],key);
    const direct=async key=>p.evaluate(k=>document.querySelector(k).getBoundingClientRect().toJSON(),key);
    const drag=async(sel,x,y)=>{
      const b=await direct(sel);
      await p.mouse.move(b.x+b.width/2,b.y+b.height/2);
      await p.mouse.down();await p.mouse.move(b.x+b.width/2+x,b.y+b.height/2+y,{steps:6});await p.mouse.up();
    };
    await p.goto(file);await p.evaluate(()=>document.fonts.ready);
    assert.deepEqual(errors,[]);
    await capture('home');
    await p.locator('#device').screenshot({path:path.join(dir,'preview.png')});
    const coords=async selectors=>p.evaluate(ss=>{
      const r=device.getBoundingClientRect();
      return ss.map(k=>{
        const b=document.querySelector(k).getBoundingClientRect();
        return [(b.x-r.x)/viewScale,(b.y-r.y)/viewScale,b.width/viewScale,b.height/viewScale];
      });
    },selectors);
    const selectors=['.brand','#role','#find','.tab','.line .name','.range','.track','.thumb','.less','.digits','.more','#rail','#individual','#close','#importConfig','#exportConfig','#undo','#reset','#save'];
    const expected=[[11,13,193,25],[264,20,17,14],[283,17,120,17],[11,55,97,22],[116,65,114,22],[244,67,88,18],[246,74,84,4],[284,67,9,18],
        [334,67,15,18],[350,67,36,18],[387,67,15,18],[402,41,7,157],[384,41,18,18],[7,203,21,21],
        [31,203,22,21],[56,203,22,21],[217,203,22,21],[243,203,82,21],[328,203,82,21]];
    const positions=await coords(selectors);
    console.log(Object.fromEntries(selectors.map((s,i)=>[s,positions[i]])));
    assert.deepEqual(positions,expected);
    for(let i=0;i<6;i++){
      const img=`.tab[data-page="${i}"] img`;
      assert.deepEqual((await coords([img]))[0],[14,58+24*i,17,16]);
      assert.ok(await p.locator(img).evaluate((el,index)=>el.src===art['category_'+index]&&el.naturalWidth===17,i));
    }
    for(const i of [0,1]){
      const label=`.tab[data-page="${i}"] b`;
      await p.hover(label);
      assert.deepEqual((await coords([label]))[0],[36,58+i*24,64,17]);
      await p.locator('#device').screenshot({path:path.join(out,`tab-hover-${i}.png`)});
    }
    const pulses=()=>p.evaluate(()=>[...document.querySelectorAll('.tab')].map(el=>
      el.getAnimations({subtree:true}).filter(a=>a.animationName==='tab-marker-pulse').length));
    assert.deepEqual(await pulses(),[0,1,0,0,0,0]);
    assert.deepEqual(await p.evaluate(()=>{
      const el=document.querySelector('.tab[data-page="1"]');
      const anim=el.getAnimations({subtree:true}).find(a=>a.animationName==='tab-marker-pulse');
      anim.pause();
      return [0,400,799,800,1200,1599,1600].map(ms=>{
        anim.currentTime=ms;
        return +getComputedStyle(el,'::before').opacity;
      });
    }),[1,1,1,0,0,0,1]);
    await tab(1);
    assert.deepEqual(await pulses(),[0,0,0,0,0,0]);
    await p.hover('.tab[data-page="2"]');
    assert.deepEqual(await pulses(),[0,0,1,0,0,0]);
    assert.equal(await p.getAttribute('.tab[aria-current="true"]','data-page'),'1');
    await p.mouse.move(0,0);
    assert.deepEqual(await pulses(),[0,0,0,0,0,0]);
    await tab(0);
    for(const [state,tip] of [['admin','已确认管理员身份\n修改将正常进行'],['denied','未检测到管理员身份\n修改将被驳回']]){
      await p.mouse.move(0,0);
      const checkSprite=async suffix=>assert.ok(await p.locator('#role').evaluate((el,name)=>{
        const style=getComputedStyle(el);
        const expected=document.createElement('div').style;
        expected.backgroundImage=style.getPropertyValue('--art-role_'+name);
        return !!expected.backgroundImage&&style.backgroundImage===expected.backgroundImage;
      },state+suffix));
      await checkSprite('_dim');
      await p.locator('#device').screenshot({path:path.join(out,`role-${state}-idle.png`)});
      await p.hover('#role');await checkSprite('');await p.waitForTimeout(400);
      assert.equal(await p.innerText('#role'),'');
      assert.equal(await p.innerText('#tip'),tip);
      assert.ok(await p.isVisible('#tip'));
      await p.locator('#device').screenshot({path:path.join(out,`role-${state}.png`)});
      await p.mouse.move(0,0);await checkSprite('_dim');
      await click('#role');
    }
    for(const [q,results] of [['gongjili',['attack','weaponDamageInheritance']],['Gong Ji Li',['attack','weaponDamageInheritance']],
      ['dengjishangxian',['maxLevel']],['duanzanfanji',['pvpStyle']],['jituikangxing',['resist']],['zhenwangchongzhao',['respawn']]]){
      await p.fill('#query',q);
      assert.deepEqual(await p.locator('.line').evaluateAll(lines=>lines.map(el=>el.dataset.key)),results);
    }
    await click('#clear');
    assert.equal(await p.locator('.single:visible,#count:visible').count(),0);
    assert.deepEqual(await p.evaluate(()=>{
      const b=document.querySelector('.value').getBoundingClientRect(),y=b.y+b.height/2;
      return [b.left-viewScale,b.left+viewScale,b.right-viewScale,b.right+viewScale]
        .map(x=>document.elementFromPoint(x,y).className);
    }),['less','value','value','more']);
    await click(row('attack','.name'));
    assert.equal(await p.isVisible(row('attack','input')),false);
    await click(row('attack','.value'));
    await p.fill(row('attack','input'),'1.5');
    await p.waitForTimeout(155);
    assert.deepEqual(await coords([row('attack','.digits')]),[[314,67,72,18]]);
    await click(row('attackSpeed','.more'));
    assert.equal(await val('attack'),1.5);
    assert.equal(await val('attackSpeed'),1);
    assert.equal(await p.isVisible(row('attack','input')),false);
    await p.waitForTimeout(155);
    assert.deepEqual(await coords([row('attack','.digits')]),[[350,67,36,18]]);
    await click(row('attack','.value'));
    await p.fill(row('attack','input'),'-1');
    await click(row('attackSpeed','.more'));
    assert.equal(await val('attackSpeed'),1);
    assert.equal(await p.isVisible(row('attack','input')),true);
    await esc();
    await click(row('attack','.single'));
    await click(row('attack','.value'));
    await tab(1);
    assert.equal(await p.locator('.tab[aria-current=true]').getAttribute('data-page'),'0');
    await p.waitForTimeout(155);
    const thumb=await direct(row('attack','.thumb')),x=thumb.x+thumb.width/2,y=thumb.y+thumb.height/2;
    await p.mouse.move(x,y);await p.mouse.down();
    for(const dx of [48,0,-48,0]){
      await p.mouse.move(x+dx,y,{steps:4});
      assert.ok(await p.isVisible(row('attack','.single')));
      assert.equal(await p.locator('.line.changed').count(),1);
      assert.equal(await p.locator('.tab.modified').count(),1);
    }
    await p.mouse.up();
    assert.equal(await p.locator('.line.changed,.tab.modified,.single:visible').count(),0);
    assert.deepEqual(await p.evaluate(()=>[fields.length,settings.length,fields.filter(f=>!art[f.icon]).length,
      document.fonts.check('8px Grid'),$('portraits').hidden]),[41,89,0,true,true]);
    await click('#compare');await capture('original');await esc();
    assert.equal(await val('pvpStyle'),'brief');
    assert.ok(await p.evaluate(()=>!byKey.protectOthers&&!byKey.equipmentGrowth));
    assert.deepEqual(await p.evaluate(()=>{
      const old=snapshot(draft);old.version=1;delete old.settings.pvpStyle;
      return [true,false].map(protectOthers=>{
        old.settings.protectOthers=protectOthers;return parseSnapshot(JSON.stringify(old)).pvpStyle;
      });
    }),['brief','conflict']);
    const label=await direct(row('attackSpeed','.name span'));
    const moveLabel=async dx=>p.mouse.move(label.x+dx,label.y+label.height/2);
    await p.hover(row('attackSpeed','.name img'));await p.waitForTimeout(390);
    assert.equal(await p.isVisible('#tip'),false);
    await moveLabel(2);await p.waitForTimeout(400);
    assert.ok(await p.isVisible('#tip'));await p.screenshot({path:path.join(out,'hint.png')});
    const tipStart=await direct('#tip');
    await moveLabel(30);
    assert.ok((await direct('#tip')).x>tipStart.x);
    assert.equal(await p.locator(row('attackSpeed','.name span')).evaluate(el=>getComputedStyle(el).backgroundColor),'rgb(0, 220, 31)');
    await moveLabel(label.width+3);await p.waitForTimeout(350);
    assert.equal(await p.isVisible('#tip'),false);
    for(const id of ['close','importConfig','exportConfig','reset','save']){
      await p.hover('#'+id);await p.waitForTimeout(350);
      assert.ok(await p.isVisible('#tip'));
      const [x,y,w,h]=(await coords(['#tip']))[0];
      assert.ok(x>=11.9&&x+w<=405.1&&y>=12.9&&y+h<=196.1,`${id} hint crossed the bezel`);
      if(id==='save')await p.screenshot({path:path.join(out,'footer-tip.png')});
    }
    assert.equal(await p.locator('#tip .tip-title,#tip .tip-foot').count(),0);
    await click('#individual');await click('[data-hero=egyptian_archer]');
    assert.deepEqual(await coords(['#portraits button','#shared']),[[275,41,18,18],[384,41,18,18]]);
    await drag(row('attack','.thumb'),72,0);
    assert.deepEqual(await coords([row('attack','.single')]),[[233,67,9,18]]);
    assert.ok(await val('egyptian_archer.attack')>1);assert.equal(await val('attack'),1);
    await set('attackSpeed',.0001);assert.equal(await val('egyptian_archer.attackSpeed'),.0001);
    await capture('individual');
    for(const [sel,name] of [[row('attack','.name span'),'attribute'],['.tab.modified b','category']]){
      await p.hover(sel);
      const box=(await coords([sel]))[0];
      assert.deepEqual([box[1],box[3]],name==='category'?[58,17]:[65,22]);
      if(name==='category')assert.deepEqual(box,[36,58,64,17]);
      assert.deepEqual(await p.locator(sel).evaluate(el=>[getComputedStyle(el).color,
        getComputedStyle(el).backgroundColor,getComputedStyle(el,'::after').content]),['rgb(0, 0, 0)','rgb(0, 220, 31)','\"*\"']);
      await p.locator('#device').screenshot({path:path.join(out,name+'-hover.png')});
    }
    await click(row('attack','.single'));assert.equal(await val('egyptian_archer.attack'),null);
    await click('#shared');await set('attack',.375);assert.equal(await val('attack'),.375);
    await click(row('attack','.more'));assert.equal(await val('attack'),.385);await click('#undo');assert.equal(await val('attack'),.375);
    await p.evaluate(()=>$('toast').hidden=true);
    await click('#status');await capture('review');assert.doesNotMatch(await p.innerText('#dialog'),/模拟|不写入游戏/);await click('#confirm');
    await p.reload();await p.evaluate(()=>document.fonts.ready);assert.equal(await val('attack'),.375);
    await tab(1);await set('maxLevel',1000000);assert.equal(await val('maxLevel'),1000000);
    await capture('million');await click(row('maxLevel','.beyond'));assert.equal(await val('maxLevel'),200);
    await tab(2);await capture('equipment');
    await p.hover(row('accessoryEffect','.name span'));await p.waitForTimeout(400);
    assert.match(await p.innerText('#tip'),/200%.*4 点.*12 点/);
    await drag('#rail i',0,200);assert.ok(await p.evaluate(()=>list.scrollTop>40));
    await click(row('weaponAreaEffectMode','[data-cycle="1"]'));assert.equal(await val('weaponAreaEffectMode'),'party');
    await click(row('equipmentEnchantments','.toggle'));assert.equal(await val('equipmentEnchantments'),false);
    await capture('controls');await click(row('weaponAreaEffectMode','.code'));await capture('modes');await esc();
    assert.equal(await p.innerText('#bonuses'),'对比继承倍率');
    await click('#bonuses');await capture('bonus');assert.equal(await p.locator('#dialog .summary-row').count(),3);await esc();
    await click('#reset');await click('#some');assert.equal(await val('weaponAreaEffectMode'),'restore');
    await click('#undo');assert.equal(await val('weaponAreaEffectMode'),'party');
    await p.fill('#query','群攻');assert.equal(await p.locator('.line').count(),1);
    assert.deepEqual(await coords(['#rail i']),[[405,41,2,157]]);
    await capture('search');
    await p.hover('.tab[data-page="2"] b');
    const [tabBox,badge]=await coords(['.tab[data-page="2"] b','.tab[data-page="2"] .badge']);
    assert.equal(tabBox[0]+tabBox[2]-badge[0]-badge[2],2);
    assert.equal(await p.locator('.tab[data-page="2"] .badge').evaluate(el=>getComputedStyle(el).color),'rgb(0, 0, 0)');
    assert.deepEqual(await pulses(),[0,0,1,0,0,0]);
    await p.locator('#device').screenshot({path:path.join(out,'tab-hover-search.png')});
    await click('#clear');
    await tab(3);await click(row('pvpStyle','.choice'));
    assert.equal(await p.locator('[data-choice="1"]').getAttribute('aria-pressed'),'true');
    await p.hover('[data-choice="1"]');assert.match(await p.innerText('#modeHelp'),/可能致死[\s\S]*5 秒[\s\S]*不会刷新/);
    await p.locator('#device').screenshot({path:path.join(out,'pvp.png')});
    await p.hover('[data-choice="2"]');assert.match(await p.innerText('#modeHelp'),/10 秒/);
    await click('[data-choice="2"]');assert.equal(await val('pvpStyle'),'conflict');
    await click(row('pvpStyle','[data-cycle="1"]'));assert.equal(await val('pvpStyle'),'cooperation');
    await click(row('pvpStyle','.single'));assert.equal(await val('pvpStyle'),'brief');
    await click('#undo');assert.equal(await val('pvpStyle'),'cooperation');
    const download=p.waitForEvent('download');
    await click('#exportConfig');await click('#exportDraft');
    const data=await (await download).path();
    await click('#reset');await click('#everything');
    await p.setInputFiles('#filePicker',data);await click('#applyImport');
    assert.equal(await val('weaponAreaEffectMode'),'party');
    assert.equal(await val('pvpStyle'),'cooperation');
    await click('#save');await click('#confirm');await click('#role');
    assert.ok(await p.isDisabled('#save'));assert.ok(await p.isDisabled('#exportConfig'));
    await capture('readonly');await click('#role');
    await tab(0);await click('#help');await capture('help');await esc();
    await click('#close');await click('#item');
    await click('#reset');await click('#everything');
    for(const width of [1920,1280,910,670]){
      await p.setViewportSize({width,height:Math.floor(width*9/16)});await p.waitForTimeout(90);
      assert.deepEqual(await coords(selectors),expected);
      for(let i=0;i<6;i++){
        await tab(i);
        assert.ok(await p.evaluate(async page=>{
          const lines=all('.line');
          for(const line of lines){
            const im=line.querySelector('.name img');
            await im.decode();
            const rect=im.getBoundingClientRect(),box=line.querySelector('.name').getBoundingClientRect();
            if(im.src!==art['field_'+line.dataset.key]||im.naturalWidth!==16||im.naturalHeight!==16||
              rect.x-box.x!==3*viewScale||rect.y-box.y!==3*viewScale||
              rect.width!==16*viewScale||rect.height!==16*viewScale)return false;
          }
          return lines.length===[8,6,7,6,8,6][page];
        },i),'hand-painted field icon or frame offset mismatch on page '+i);
        const overflow=await p.evaluate(()=>all('.line .value,.line .name span,.line .choice,.tab b').filter(el=>el.scrollWidth>el.clientWidth+1).map(el=>el.textContent));
        assert.deepEqual(overflow,[]);
      }
      await tab(0);
    }
    assert.deepEqual(errors,[]);console.log('Passed controls, geometry, permissions, JSON, zoom levels and layout checks.');
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
