const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const out=path.resolve(__dirname,'../../../out/config-tablet/compare');
const url=pathToFileURL(path.join(out,'echo-controls.html')).href;
const q=(letter,el)=>`[data-mode=${letter}] ${el}`;
const errors=[];
async function main(){
  const browser=await chromium.launch({headless:true,executablePath:process.env.CHROMIUM_PATH||undefined,args:['--disable-gpu']});
  try{
    const p=await browser.newPage({viewport:{width:1360,height:844},offline:true,reducedMotion:'reduce'});
    p.setDefaultTimeout(3200);p.on('pageerror',e=>{errors.push(e.message);console.error(e)});
    const shot=async name=>{await p.mouse.move(1,1);await p.waitForTimeout(180);await p.screenshot({path:path.join(out,name+'.png'),fullPage:true})};
    const scene=i=>p.click(`[data-scene="${i}"]`);
    const val=letter=>p.evaluate(letter=>bank().values[letter.charCodeAt(0)-65],letter);
    const click=(letter,el)=>p.click(q(letter,el));
    const input=async(letter,n)=>{
      await click(letter,'.value');await p.fill(q(letter,'.edit'),String(n));await p.keyboard.press('Enter');
    };
    const drag=async(letter,el,start,end,hold=0,steps=10)=>{
      const b=await p.locator(q(letter,el)).boundingBox(),y=b.y+b.height/2;
      await p.mouse.move(b.x+start*b.width,y);await p.mouse.down();
      await p.mouse.move(b.x+end*b.width,y,{steps});
      if(hold)await p.waitForTimeout(hold);
      await p.mouse.up();await p.waitForTimeout(25);
    };
    const overflow=()=>p.evaluate(()=>[...document.querySelectorAll('.device,.panel,.row,.number,.label,.value:not([hidden]),.tools,header,footer,.scenarios,nav,.presets,.actions,.custom:not([hidden])')].filter(el=>el.scrollWidth>el.clientWidth+1).map(el=>[el.className,el.innerText,el.clientWidth,el.scrollWidth]));
    await p.goto(url);
    assert.deepEqual(errors,[]);
    assert.equal(await p.locator('.row').count(),6);
    await shot('preview');await scene(1);await shot('level');await scene(2);await shot('tiny');
    await scene(3);await p.click('#skin');await shot('armor');await p.click('#skin');
    for(const [width,height] of [[1360,844],[1280,720],[1030,720],[920,640],[810,610],[750,520],[695,580],[390,844],[360,740]]){
      await p.setViewportSize({width,height});
      for(let i=0;i<4;i++){
        await scene(i);
        const bad=await overflow();
        assert.deepEqual(bad,[],`overflow at width ${width}, scene ${i}: ${JSON.stringify(bad)}`);
      }
      if([1280,810,390,360].includes(width)){await scene(2);await shot('screen-'+width)}
    }
    await p.setViewportSize({width:1360,height:844});
    console.log('Checked four scenarios at nine viewport sizes.');
    for(const [i,target] of [0.73,2000,0.0075,65].entries()){
      await scene(i);
      for(const letter of 'ABCDEF'){
        await input(letter,target);
        assert.equal(await val(letter),target,`typing ${letter} on ${i}`);
      }
      assert.equal(await p.locator('.done').count(),6);
      await click('ABCDEF'[i],'.favorite');
      if(i===1){
        assert.ok(await p.isVisible(q('C','.custom')));await click('C','.custom button');assert.equal(await val('C'),200);
        await p.keyboard.press('Control+z');assert.equal(await val('C'),2000);
      }
    }
    await p.reload();await scene(2);
    assert.equal(await p.locator('.done').count(),6);
    assert.equal(await p.innerText('#picks b'),'4/4');
    await p.click('#picks');await shot('results');await p.keyboard.press('Escape');
    await p.click('#retry');assert.equal(await val('D'),.01);
    await click('D','.minus');assert.equal(await val('D'),.0099);
    await click('D','.reset');assert.equal(await val('D'),.01);
    await scene(1);await p.click('#retry');
    await click('E','[data-n="1000"]');assert.equal(await val('E'),1000);
    await click('E','.plus');assert.equal(await val('E'),1001);
    await p.keyboard.down('Control');await click('E','.plus');await p.keyboard.up('Control');
    assert.equal(await val('E'),1011);
    await drag('E','.plus',.5,.5,615);assert.ok(await val('E')>1012);
    await input('C',1000000);assert.ok(await p.isDisabled(q('C','.plus')));await shot('custom');
    await input('C',1000001);assert.equal(await val('C'),1000000);await p.keyboard.press('Escape');
    await input('D',10.5);assert.equal(await val('D'),100);await p.keyboard.press('Escape');
    await scene(0);await p.click('#retry');
    await drag('A','.tape',.5,.32);assert.ok(await val('A')<1);
    await p.keyboard.press('Control+z');assert.equal(await val('A'),1);
    await drag('B','.shuttle',.5,.97,340);const after=await val('B');assert.ok(after>1);
    await p.waitForTimeout(250);assert.equal(await val('B'),after);
    await drag('C','.slide',.3,.91);assert.ok(await val('C')>4);
    await drag('D','.slide',.5,.24);assert.ok(await val('D')<.55);
    const previous=await val('D');await drag('D','.value',.5,.8);assert.ok(await val('D')>previous);
    await drag('F','.slide',.5,.75);assert.ok(await val('F')>9&&await val('F')<12);
    await p.click('#fine');await click('E','.minus');assert.equal(await val('E'),.999);
    await p.click('#fine');await click('E','.plus');assert.equal(await val('E'),1.009);
    await p.click('#another');assert.ok((await p.innerText('#target')).includes('1.35'));
    await p.click('#next');assert.equal(await p.evaluate(()=>section),1);
    await p.click('#help');await p.click('#close');
    assert.deepEqual(errors,[]);
    console.log('24 exact targets passed. Numeric entry, hold, micro steps, limits, drag, presets, undo, storage and results passed.');
    const touch=await browser.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true,offline:true});
    touch.on('pageerror',err=>errors.push(err.message));touch.setDefaultTimeout(3000);
    await touch.goto(url);await touch.tap(q('C','.plus'));assert.equal(await touch.evaluate(()=>bank().values[2]),1.01);
    await touch.tap(q('A','.value'));await touch.fill(q('A','.edit'),'.73');await touch.keyboard.press('Enter');
    assert.equal(await touch.evaluate(()=>bank().values[0]),.73);
    await touch.tap(q('D','.favorite'));await touch.tap('#picks');assert.ok(await touch.isVisible('#dialog'));
    assert.deepEqual(errors,[]);console.log('Touch input passed.');
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e);process.exitCode=1});
