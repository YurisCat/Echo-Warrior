const {chromium}=require('playwright');
const assert=require('node:assert/strict'),path=require('node:path');
const {pathToFileURL}=require('node:url');
const dir=path.resolve(__dirname,'../../../out/config-tablet/sound');
(async()=>{
  const browser=await chromium.launch({headless:true,executablePath:process.env.CHROMIUM_PATH});
  try{
    const p=await browser.newPage({offline:true,viewport:{width:1440,height:842}});
    const errors=[];p.on('pageerror',e=>errors.push(e.message));p.setDefaultTimeout(3000);
    await p.addInitScript(()=>{
      if(window!==top)return;
      Object.defineProperty(navigator,'clipboard',{value:{async writeText(text){
        if(window.clipBlocked)throw Error('no clipboard');
        window.copied=text;
      }}});
      const proto=AudioBufferSourceNode.prototype, play=proto.start;
      window.testStarts=[];
      proto.start=function(...args){
        const data=this.buffer.getChannelData(0);
        let max=0;
        for(const x of data)max=Math.max(max,Math.abs(x));
        window.testStarts.push({size:data.length,peak:max,gain:this.level.gain.value,rate:this.playbackRate.value,at:performance.now()});
        window.testContext=this.context;
        return play.apply(this,args);
      };
    });
    await p.goto(pathToFileURL(path.join(dir,'echo-sound.html')).href);
    const frame=p.frameLocator('#tablet');
    const click=sel=>p.click(sel), tap=sel=>frame.locator(sel).click();
    const count=()=>p.evaluate(()=>testStarts.length);
    const cue=async name=>assert.equal(await p.getAttribute('.pad[aria-pressed=true]','data-cue'),name);
    const lastDb=()=>p.evaluate(()=>Math.round(200*Math.log10(testStarts.at(-1).gain))/10);
    const chosen={boot:'D',halt:'D',tab:'D',push:'D',tick:'C',snap:'C'};
    const recipe='单项调整　打开平板 D、关闭平板 D、切换分类 D、按键确认 D、滑动刻度 C、越过中点 C';
    const point=async sel=>{
      const b=await frame.locator(sel).boundingBox();
      return [b.x+b.width/2,b.y+b.height/2];
    };
    const selectedMix=async()=>{
      assert.equal(await p.getAttribute('[data-preset=B]','aria-pressed'),'true');
      assert.equal(await p.getAttribute('#over','aria-checked'),'true');
      assert.deepEqual(await p.evaluate(()=>Array.from(document.querySelectorAll('.pad'))
        .filter(b=>b.querySelector('em').textContent).map(b=>[b.dataset.cue,b.querySelector('em').textContent])),
        Object.entries(chosen));
      assert.ok(await p.isDisabled('#resetMix'));
    };
    const ready=async()=>{
      await frame.locator('[data-key="attack"] .more').waitFor();
      await frame.locator('body').evaluate(()=>document.fonts.ready);
    };
    await ready();
    assert.equal(await count(),0);
    await selectedMix();
    await p.screenshot({path:path.join(dir,'preview.png'),fullPage:true});
    await click('#copy');
    assert.equal(await p.evaluate(()=>window.copied),'平板音效 · B 机械按键\n总音量 75%，悬停发声开启\n'+recipe);
    await click('#levelDemo');
    assert.equal(await p.innerText('#round'),'第一轮 · 原版');
    await p.waitForFunction(()=>document.querySelector('#round').textContent.includes('第二轮'),null,{timeout:4000});
    await p.waitForSelector('#levelDemo[aria-pressed=false]');
    const trial=await p.evaluate(()=>testStarts);
    assert.deepEqual(trial.map(t=>Math.round(t.size/48)),[38,84,112,39,49,38,84,112,39,49]);
    assert.deepEqual(trial.map(t=>Math.round(200*Math.log10(t.gain))),[0,91,90,11,13,0,0,0,0,0]);
    await click('#zoneDemo');
    assert.match(await p.innerText('#zoneInfo'),/屏幕内/);
    await p.waitForFunction(()=>document.querySelector('#zoneInfo').textContent.includes('屏幕外'),null,{timeout:4000});
    await p.waitForSelector('#zoneDemo[aria-pressed=false]');
    const zones=await p.evaluate(n=>testStarts.slice(n),trial.length);
    assert.deepEqual(zones.map(t=>Math.round(t.size/48)),[35,35,31,31,31,84,112,39,49,74,38,147,196,86]);
    assert.equal(Math.round(200*Math.log10(zones[10].gain)),13);
    assert.ok(Math.abs(20*Math.log10(zones[0].peak)-(-19.04))<.02);
    await selectedMix();
    // An existing copy of the selected recipe is now the default. A custom
    // choice for another action must still survive the upgrade.
    await p.evaluate(mix=>localStorage.setItem('echo.tuner.sound.v2',JSON.stringify({
      preset:'B',volume:75,muted:false,over:true,mix:{B:mix,C:{deny:'A'}}
    })),chosen);
    await p.reload();await ready();await selectedMix();
    await click('[data-preset=C]');assert.equal(await p.innerText('[data-cue=deny] em'),'A');
    assert.equal(await p.isVisible('#levelDemo'),false);
    await p.evaluate(()=>localStorage.removeItem('echo.tuner.sound.v2'));
    await p.evaluate(()=>localStorage.setItem('echo.tuner.sound.v1',JSON.stringify({
      preset:'A',volume:63,muted:false,over:false,mix:{A:{up:'C'},B:{on:'A',tick:'-'},C:{}}
    })));
    await p.reload();await ready();await selectedMix();
    assert.equal(await p.inputValue('#volume'),'63');
    await tap('[data-page="1"]');await cue('tab');
    assert.equal(await p.getAttribute('[data-voice=D]','aria-pressed'),'true');
    await p.waitForFunction(()=>window.testContext?.state==='running'&&testContext.currentTime>0);
    assert.equal(await count(),1);
    const hoverOnce=async selector=>{
      const n=await count();
      await frame.locator(selector).hover();await cue('hover');
      assert.equal(await count(),n+1,selector+' must play on entry');
      await frame.locator(selector).hover();
      assert.equal(await count(),n+1,selector+' must not repeat');
    };
    for(const selector of ['#query','[data-key="maxLevel"] .less','[data-key="maxLevel"] .value',
      '[data-key="maxLevel"] .more'])await hoverOnce(selector);
    await tap('[data-key="maxLevel"] .more');await cue('up');
    await tap('[data-key="maxLevel"] .less');await cue('down');
    await tap('[data-key="assistXP"] .toggle');await cue('on');
    assert.equal(await p.innerText('#duration'),'B · 39 ms');
    await tap('[data-key="assistXP"] .toggle');await cue('off');
    assert.equal(await p.innerText('#duration'),'B · 49 ms');
    await tap('#undo');await cue('undo');assert.equal(await lastDb(),0);
    const beforeFooter=await count();
    for(const button of await frame.locator('footer button').all()){
      await button.hover();
      assert.equal(await count(),beforeFooter,'footer hover must be silent');
    }
    await frame.locator('#tip').waitFor();
    assert.equal(await count(),beforeFooter,'showing a footer hint must be silent');
    await hoverOnce('[data-key="assistXP"] .toggle');
    await frame.locator('#filePicker').evaluate(el=>el.addEventListener('click',e=>e.preventDefault(),{once:true}));
    await tap('#importConfig');await cue('push');assert.equal(await lastDb(),1.3);
    for(const selector of ['#exportConfig','#status','#reset']){
      await tap(selector);await cue('push');assert.equal(await lastDb(),1.3,selector);
      await hoverOnce('#dismiss');await tap('#dismiss');await cue('push');assert.equal(await lastDb(),0);
    }
    await tap('#save');await cue('push');assert.equal(await lastDb(),1.3);
    await click('#replay');assert.equal(await lastDb(),1.3);
    await tap('#confirm');await cue('save');assert.equal(await lastDb(),0);
    await tap('[data-page="3"]');
    for(const part of ['.choice:not(.code)','[data-cycle="-1"]','.code','[data-cycle="1"]']){
      await hoverOnce('[data-key="pvpStyle"] '+part);
    }
    await tap('[data-page="0"]');await cue('tab');
    await hoverOnce('#rail:not(.fixed)');
    const rect=await frame.locator('[data-key="attack"] .range').boundingBox();
    const x=rect.x+rect.width/2,y=rect.y+rect.height/2;
    const railStart=await count();
    for(const pointX of [x-rect.width*.28,x,x+rect.width*.25,x])await p.mouse.move(pointX,y);
    assert.equal(await count(),railStart+1,'the track and its handle share one contact');
    await cue('hover');
    const start=await count();
    await p.mouse.down();
    await p.mouse.move(x-rect.width*.35,y,{steps:12});await p.mouse.move(x+rect.width*.35,y,{steps:24});
    await p.mouse.up();
    const drag=await p.evaluate(start=>testStarts.slice(start),start);
    assert.ok(drag.length>1&&drag.length<25);
    assert.ok(drag.every(c=>[31,96].includes(Math.round(c.size/48))),'unexpected contact during slider drag');
    assert.ok(drag.some(c=>Math.round(c.size/48)===96),'no C midpoint sound');
    assert.ok(drag.some(c=>Math.round(c.size/48)===31),'no C slider step');
    await tap('[data-key="attack"] .single');await cue('undo');assert.equal(await lastDb(),-2);
    await tap('[data-key="attack"] .value');await cue('push');assert.equal(await lastDb(),0);
    const editor=frame.locator('[data-key="attack"] input');
    await editor.fill('-1');await editor.press('Enter');await cue('deny');
    await editor.press('Escape');
    const beforeClose=await count();
    await tap('#close');await cue('halt');
    await frame.locator('#item').hover();
    assert.equal(await count(),beforeClose+1,'only the close action should sound');
    await tap('#item');await cue('boot');assert.equal(await count(),beforeClose+2);
    await tap('#role');await cue('deny');await tap('#role');
    // Contacts must start on entry, not when the delayed hint appears.
    const positions=await Promise.all(['.tab[data-page="2"] img','.tab[data-page="2"] b',
      '.tab[data-page="1"] b','[data-key="attack"] .name img','[data-key="attack"] .name span',
      '[data-key="attackSpeed"] .name span','#role'].map(point));
    await p.mouse.move(0,0);
    const previous=await count();
    for(const [i,expected] of [1,1,2,2,3,4].entries()){
      await p.mouse.move(...positions[i]);
      assert.equal(await count(),previous+expected,'contact '+i);
    }
    await cue('hover');
    const tip=frame.locator('#tip');
    assert.equal(await tip.isVisible(),false);
    await tip.waitFor();
    await p.mouse.move(positions[5][0]+3,positions[5][1]);
    assert.equal(await count(),previous+4,'tooltip and following the cursor must stay silent');
    await p.mouse.move(...positions[6]);await tip.waitFor();
    assert.equal(await count(),previous+5,'the role icon should sound once');
    await click('#over');
    await p.mouse.move(...positions[2]);await p.mouse.move(x,y);
    await frame.locator('[data-key="attack"] .more').hover();
    await p.mouse.move(...positions[4]);await tip.waitFor();
    assert.equal(await count(),previous+5,'hover switch muted');
    await click('#over');await click('#copy');
    assert.ok((await p.evaluate(()=>window.copied)).endsWith(recipe));
    await click('[data-cue=tab]');await click('[data-voice=B]');
    await p.reload();await ready();await click('[data-cue=tab]');
    assert.equal(await p.getAttribute('[data-voice=B]','aria-pressed'),'true');
    await click('#resetMix');await selectedMix();
    assert.equal(await p.getAttribute('[data-voice=D]','aria-pressed'),'true');
    // Changing category audio leaves the slider sounds alone.
    await click('[data-voice=C]');await p.reload();await ready();
    await tap('[data-page="1"]');await cue('tab');
    assert.equal(await p.getAttribute('[data-voice=C]','aria-pressed'),'true');
    await click('[data-cue=tick]');assert.ok(await p.isDisabled('[data-voice=D]'));
    assert.equal(await p.innerText('#duration'),'C · 31 ms');
    await click('#resetMix');await selectedMix();
    await click('[data-preset=D]');await cue('tab');
    await tap('#close');await cue('halt');assert.equal(await p.innerText('#duration'),'D · 86 ms');
    await tap('#item');await cue('boot');assert.equal(await p.innerText('#duration'),'D · 74 ms');
    await p.mouse.move(0,0);await p.waitForTimeout(260);
    await p.screenshot({path:path.join(dir,'preview-D.png'),fullPage:true});
    await click('#copy');
    assert.match(await p.evaluate(()=>window.copied),/打开平板 D、关闭平板 D、切换分类 D、按键确认 D、滑动刻度 C、越过中点 C、悬停提示 D/);
    await tap('[data-page="1"]');
    const enter=await count();
    await frame.locator('[data-key="assistXP"] .toggle').hover();
    await cue('hover');assert.equal(await p.innerText('#duration'),'D · 35 ms');
    assert.equal(await count(),enter+1,'one contact on a toggle');
    await tap('[data-key="assistXP"] .toggle');
    assert.equal(await count(),enter+2,'click only adds the toggle action');
    await frame.locator('[data-key="assistXP"] .toggle').hover();
    assert.equal(await count(),enter+2,'no second contact after rerender');
    await tap('[data-key="maxLevel"] .value');await cue('push');
    assert.equal(await p.innerText('#duration'),'D · 38 ms');
    await frame.locator('[data-key="maxLevel"] input').press('Escape');
    const shortStart=await count();
    await click('#quickDemo');
    await p.waitForSelector('#quickDemo[aria-pressed=false]',{timeout:4000});
    assert.deepEqual(await p.evaluate(n=>testStarts.slice(n).map(v=>Math.round(v.size/48)),shortStart),[74,35,35,42,35,35,38,86]);
    await click('[data-cue=on]');assert.ok(await p.isDisabled('[data-voice=D]'));
    await click('[data-voice="-"]');await p.reload();await ready();
    assert.equal(await p.getAttribute('[data-preset=D]','aria-pressed'),'true');
    await click('[data-cue=on]');assert.equal(await p.innerText('#duration'),'已关闭');
    await click('#resetMix');assert.equal(await p.innerText('#duration'),'B · 39 ms');
    const names=await p.evaluate(()=>Object.keys(bank.sounds.A));
    assert.equal(names.length,14);
    for(const key of names){
      await click(`[data-cue="${key}"]`);
      const expected=['boot','halt','tab','push','hover'].includes(key)?'D':['tick','snap'].includes(key)?'C':'B';
      assert.ok(await p.evaluate(({key,expected})=>testStarts.at(-1).size===atob(bank.sounds[expected][key].pcm).length/2,{key,expected}));
    }
    await click('[data-preset=B]');await selectedMix();
    for(const id of ['A','B','C']){
      await click(`[data-preset="${id}"]`);
      if(id==='A'){
        assert.equal(await p.innerText('[data-cue=up] em'),'C');
        await click('#resetMix');
      }
      for(const key of names){
        const n=await count();await click(`[data-cue="${key}"]`);await cue(key);
        assert.equal(await count(),n+1);
        if(id==='B'&&chosen[key]){
          assert.ok(await p.evaluate(([k,v])=>testStarts.at(-1).size===atob(bank.sounds[v][k].pcm).length/2,[key,chosen[key]]));
          await click('[data-voice=B]');
        }
        if(id==='B'&&key==='hover')assert.equal(await p.getAttribute('[data-voice=B]','aria-pressed'),'true');
        assert.ok(await p.evaluate(({key,id})=>{
          const last=testStarts.at(-1);
          return last.size===atob(bank.sounds[id][key].pcm).length/2&&last.peak>0&&last.peak<.5;
        },{key,id}));
      }
      if(id==='B'){await click('#resetMix');await selectedMix()}
    }
    await click('[data-voice="B"]');await p.reload();await ready();
    assert.equal(await p.getAttribute('[data-preset=C]','aria-pressed'),'true');
    await click('[data-cue=deny]');assert.equal(await p.getAttribute('[data-voice=B]','aria-pressed'),'true');
    await click('[data-voice="-"]');const n=await count();await click('[data-cue=deny]');assert.equal(await count(),n);
    await click('#resetMix');await click('#mute');const muted=await count();await click('[data-cue=on]');assert.equal(await count(),muted);
    await click('#mute');await click('[data-preset=A]');
    await click('#demo');await p.waitForTimeout(740);await cue('tab');
    await click('#demo');const stopped=await count();await p.waitForTimeout(450);
    assert.equal(await count(),stopped);
    await click('#info');assert.equal(await p.locator('dialog[open] a').count(),4);await p.keyboard.press('Escape');
    await click('#copy');await p.locator('#notice').waitFor();
    assert.match(await p.evaluate(()=>window.copied),/A 复古终端/);
    await p.evaluate(()=>window.clipBlocked=true);await click('#copy');await p.locator('#manual').waitFor();
    assert.equal(await p.inputValue('#selection'),await p.evaluate(()=>window.copied));
    await p.keyboard.press('Escape');
    for(const width of [1920,1366,1152,1024,850,650,390,350]){
      await p.setViewportSize({width,height:Math.round(width*.56)+120});await p.waitForTimeout(55);
      assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'overflow '+width);
      assert.ok(await p.evaluate(()=>[...document.querySelectorAll('[data-preset],.caption,.presets,.strip')].every(el=>el.scrollWidth<=el.clientWidth+1)),'controls clipped '+width);
      assert.ok(await frame.locator('#device').evaluate(el=>{
        const r=el.getBoundingClientRect();
        return Math.abs(r.x)<1.1&&Math.abs(r.y)<1.1&&r.right<=innerWidth+1&&r.bottom<=innerHeight+1;
      }),'tablet cropped '+width);
    }
    assert.deepEqual(errors,[]);
    console.log('PASS: approved B + 4 D + 2 C mix, screen/footer mix, 60% B hover, sliders, number and choice controls, contact deduplication, D quick sequence, v1/v2 preferences, 47 Web Audio buffers, save, mute, copy and 8 widths.');
  }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
