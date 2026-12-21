// Run after build.py. Playwright is only needed for verification and reference exports.
const {chromium}=require('playwright');
const fs=require('node:fs');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
const out=path.resolve(__dirname,'../../../out/config-tablet/simple');
const html=path.join(out,'echo-admin.html');
const folder=path.join(out,'reference');
const desktop={width:1360,height:844};
const row=key=>`.line[data-key="${key}"]`;
const tab=i=>`.tab[data-page="${i}"]`;
const errors=[];
const inspect=p=>p.on('pageerror',err=>errors.push(String(err)));

async function checks(p){
  const press=k=>p.keyboard.press(k);
  const group=i=>p.click(tab(i));
  const draftOf=k=>p.evaluate(k=>draft[k],k);
  const input=async(sel,n)=>{
    await p.fill(sel,String(n));
    await p.press(sel,'Enter');
  };
  const set=(k,n)=>input(row(k)+' .digits input',n);
  const as=async role=>{await p.click('#role');await p.click(`[data-role="${role}"]`)};
  const metrics=()=>p.evaluate(()=>[...document.querySelectorAll(
    '#screen,nav,#list,.line,.tab,.name,.name span,.tools,.stepper,.heading,.curve-panel,.endpoint,header,footer'
  )].filter(el=>el.scrollWidth>el.clientWidth+1).map(el=>[el.className||el.tagName,el.innerText,el.scrollWidth,el.clientWidth]));
  await p.goto(pathToFileURL(html).href);
  assert.deepEqual(await p.evaluate(()=>[groups.length,fields.length,new Set(fields.map(f=>f.key)).size,
    fields.filter(f=>f.unit==='×').every(f=>draft[f.key]===1),fields.every(f=>art[f.icon]&&valid(f,draft[f.key]))]),[6,40,40,true,true]);
  const visible=await p.evaluate(()=>[...list.querySelectorAll('.line')].filter(el=>el.getBoundingClientRect().bottom<=list.getBoundingClientRect().bottom).length);
  assert.equal(visible,6);
  await p.hover(row('reach')+' .name');
  await p.waitForSelector('#tip',{state:'visible'});
  assert.match(await p.innerText('#tip'),/射程/);
  const range=await p.locator(row('attack')+' .range').boundingBox();
  await p.mouse.move(range.x+range.width/2,range.y+15);
  await p.mouse.down();await p.mouse.move(range.x+range.width-2,range.y+15,{steps:10});await p.mouse.up();
  assert.equal(await draftOf('attack'),5);
  await p.click('#undo');assert.equal(await draftOf('attack'),1);
  await p.click(row('attack')+' .more');assert.equal(await draftOf('attack'),1.05);
  await p.click(row('attack')+' .name',{button:'right'});assert.equal(await draftOf('attack'),1);
  await set('attack',2);await set('reach',1.3);await set('reach',9);
  assert.equal(await draftOf('reach'),1.3);
  await p.evaluate(()=>list.scrollTop=list.scrollHeight);
  const bottom=await p.evaluate(()=>list.scrollTop);
  assert.ok(bottom>0);
  await p.click('#theme');await group(1);await group(0);
  assert.equal(await p.evaluate(()=>list.scrollTop),bottom);
  assert.equal(await draftOf('attack'),2);
  await press('/');await p.keyboard.insertText('攻速');
  assert.equal(await p.locator('.line').count(),1);
  await p.click('#clear');
  await group(2);
  assert.deepEqual(await p.evaluate(()=>[draft.armorEffect,draft.weaponEffect,draft.gearCurve.on]),[100,100,false]);
  await p.click(row('gearCurve')+' .toggle');
  assert.match(await p.innerText('output'),/40 级 60%/);
  await input('[data-end=to]',0);assert.ok(await p.isDisabled('#save'));
  await input('[data-end=to]',100);assert.match(await p.innerText('output'),/50 级 60%/);
  await group(3);await p.click(row('death')+' .choice');await p.click('[data-choice="2"]');
  assert.equal(await draftOf('death'),2);
  await p.click('#reset');await p.click('#some');assert.equal(await draftOf('death'),0);
  await press('Control+z');assert.equal(await draftOf('death'),2);
  await p.click('#reset');await p.click('#everything');assert.equal(await draftOf('attack'),1);
  await p.click('#undo');await press('Control+s');assert.equal(await p.locator('.summary-row').count(),4);
  await p.click('#confirm');await p.reload();
  assert.deepEqual(await p.evaluate(()=>[draft.attack,draft.reach,draft.gearCurve.to,draft.death,document.documentElement.dataset.skin]),[2,1.3,100,2,'blue']);
  await as(1);assert.equal(await draftOf('attack'),1);
  await set('attack',1.6);await p.click('#save');await p.click('#confirm');await as(2);
  assert.equal(await draftOf('attack'),1.6);assert.ok(await p.isDisabled('#save'));
  assert.ok(await p.isDisabled(row('attack')+' .more'));await p.click(row('attack')+' .name');await p.click('#dismiss');
  await as(0);assert.equal(await draftOf('attack'),2);
  await set('attack',2.5);await p.click('#close');await p.click('#discard');await p.click('#item');
  assert.equal(await draftOf('attack'),2);
  for(const [width,height] of [[1360,844],[1280,720],[900,570],[790,420],[390,844],[360,740]]){
    await p.setViewportSize({width,height});
    for(let i=0;i<6;i++){
      await group(i);
      assert.deepEqual(await metrics(),[],`overflow at ${width}, category ${i}: ${JSON.stringify(await metrics())}`);
    }
  }
  console.log('Passed all 40 settings, mouse and keyboard edits, curve, search, reset, profiles, save/reload and 36 layouts.');
}

async function stress(p){
  // Synthetic records only exist in this test document.
  const extra=`
    for(let i=1;i<=52;i++)groups[0].right.push({...groups[0].left[0],key:'extra'+i,name:'扩展属性'+i});
    for(let i=1;i<=10;i++)groups.push({name:'分类'+i,icon:'health',left:[
      {...groups[0].left[1],key:'append'+i,name:'新增属性'+i}],right:[]});
  `;
  await p.setContent(fs.readFileSync(html,'utf8').replace('const fields = groups.flatMap',extra+'const fields = groups.flatMap'));
  assert.deepEqual(await p.evaluate(()=>[groups.length,fields.length,list.querySelectorAll('.line').length,
    nav.scrollHeight>nav.clientHeight,list.scrollHeight>list.clientHeight]),[16,102,60,true,true]);
  const save=await p.locator('#save').boundingBox();
  await p.click(row('extra52')+' .more');await p.click(tab(15));await p.click(row('append10')+' .more');
  await p.fill('#query','扩展属性52');assert.equal(await p.locator('.line').count(),1);
  assert.deepEqual(await p.locator('#save').boundingBox(),save);
  await p.click('#save');await p.click('#confirm');
  assert.deepEqual(await p.evaluate(()=>[saved.extra52,saved.append10,fields.filter(changed).length]),[1.05,1.05,0]);
  console.log('Passed temporary 16 categories / 102 fields, 60 in one category. Last rows, search, save and fixed footer checked.');
}

async function heroChecks(p){
  const picker=id=>`.hero-option[data-hero="${id}"]`;
  const portrait=id=>`#portraits [data-hero="${id}"]`;
  const choose=async id=>{await p.click('#individual');await p.click(picker(id))};
  const set=async(k,v)=>{await p.fill(row(k)+' .digits input',String(v));await p.keyboard.press('Enter')};
  const get=k=>p.inputValue(row(k)+' .digits input');
  const as=async id=>{await p.click('#role');await p.click(`[data-role="${id}"]`)};
  const archer='egyptian_archer',roman='roman_legionary';
  await p.goto(pathToFileURL(html).href);
  await p.evaluate(()=>localStorage.setItem(storageKey(),JSON.stringify({attack:2,reach:1.4})));
  await p.reload();await choose(archer);
  assert.equal(await get('attack'),'2.00');assert.equal(await get('reach'),'1.40');
  await p.click(row('attack')+' .name');await p.keyboard.press('Enter');
  assert.equal(await p.evaluate(()=>dirtyFields().length),0);
  await set('attack',1.3);await p.click(portrait(roman));
  assert.equal(await get('attack'),'2.00');
  await p.click(row('attackSpeed')+' .more');await p.click('#shared');
  assert.equal(await get('attackSpeed'),'1.00');
  await set('reach',1.5);await set('attack',2.1);await p.click(portrait(archer));
  assert.equal(await get('attack'),'1.30');assert.equal(await get('reach'),'1.50');
  await p.click('#status');
  const summary=await p.innerText('.summary');
  for(const name of ['全体共用','埃及弓箭手','罗马军团兵'])assert.ok(summary.includes(name));
  assert.equal(await p.locator('.summary-row').count(),4);
  await p.click('#confirm');await p.reload();
  await choose(archer);assert.equal(await get('attack'),'1.30');
  await p.click(row('attack')+' .single');assert.equal(await get('attack'),'2.10');
  await p.click('#undo');assert.equal(await get('attack'),'1.30');
  await p.fill('#query','攻速');await set('attackSpeed',1.8);await p.click('#clear');
  assert.equal(await get('attackSpeed'),'1.80');
  await p.click('#reset');await p.click('#some');assert.equal(await get('attackSpeed'),'1.00');
  await p.click(portrait(roman));assert.equal(await get('attackSpeed'),'1.05');
  await p.click('#reset');await p.click('#everything');assert.equal(await get('attackSpeed'),'1.00');
  await p.click('#undo');await p.click('#undo');await p.click('#undo');
  assert.equal(await p.evaluate(()=>dirtyFields().length),0);
  await as(1);await choose(archer);assert.equal(await get('attack'),'1.00');
  await set('attack',1.6);await p.click('#save');await p.click('#confirm');await as(2);
  await choose(archer);assert.equal(await get('attack'),'1.60');
  assert.ok(await p.isDisabled(row('attack')+' .single'));assert.ok(await p.isDisabled(row('attack')+' .more'));
  await p.click(row('attack')+' .name',{button:'right'});assert.equal(await get('attack'),'1.60');
  await as(0);await choose(archer);assert.equal(await get('attack'),'1.30');
  for(const [width,height] of [[1360,844],[900,570],[805,640],[790,420],[390,844],[360,740]]){
    await p.setViewportSize({width,height});
    await choose('aztec_warrior');await set('attackSpeed',1.7);
    const bad=await p.evaluate(()=>[...document.querySelectorAll('.heading,#party,.name,.name span,.scope-flag,.line,#screen')].filter(el=>el.scrollWidth>el.clientWidth+1||el.scrollHeight>el.clientHeight+1).map(el=>el.className+' '+el.innerText));
    assert.deepEqual(bad,[],`hero layout at ${width} ${JSON.stringify(bad)}`);
  }
  for(const id of await p.evaluate(()=>relics)){
    await choose(id);assert.equal(await p.locator('.line').count(),8);
    assert.equal(await p.innerText('#title'),await p.evaluate(id=>heroNames[id],id));
  }
  console.log('Passed hero selection, inheritance, independent edits, old preview migration, scopes, reset, save, search and read-only.');
}

async function exportImages(p){
  const quiet=async()=>{await p.mouse.move(3,3);await p.waitForTimeout(40)};
  const shot=async name=>{await quiet();await p.screenshot({path:path.join(out,name+'.png')})};
  const group=async i=>{await p.click(tab(i));await p.evaluate(()=>list.scrollTop=0);await quiet()};
  const clip=async(name,selector='#device')=>{
    await p.screenshot({omitBackground:true,clip:await p.locator(selector).boundingBox(),path:path.join(folder,name+'.png')});
  };
  await p.goto(pathToFileURL(html).href);
  await shot('mint');await p.click('#theme');await shot('blue');await p.click('#theme');
  await p.hover(row('reach')+' .name');await p.waitForSelector('#tip',{state:'visible'});
  await p.screenshot({path:path.join(out,'hover.png')});
  await group(2);await p.click(row('gearCurve')+' .toggle');await shot('gear');
  await p.reload();
  await p.click('#individual');await shot('select-hero');await p.click('.hero-option[data-hero="egyptian_archer"]');
  await p.fill(row('reach')+' .digits input','1.3');await p.keyboard.press('Enter');
  await shot('individual');
  await p.reload();await quiet();
  await p.addStyleTag({content:'html,body{background:transparent!important}#scene{display:none}#device{filter:none;isolation:isolate}'});
  for(const palette of ['mint','blue']){
    await p.evaluate(name=>skin(name),palette);await group(0);
    await clip(`${palette}-main`);
    const blank=await p.addStyleTag({content:`
      header>*,footer>*,aside>*,.heading>*,#list{visibility:hidden!important}
    `});
    await clip(`${palette}-blank`);await blank.evaluate(el=>el.remove());
    await clip(`${palette}-tab`,tab(0));
    await clip(`${palette}-slider`,row('attack'));
    await p.hover(row('reach')+' .name');await p.waitForSelector('#tip',{state:'visible'});
    await clip(`${palette}-hover`,row('reach'));await clip(`${palette}-tip`,'#tip');
    await p.click('#individual');await quiet();await clip(`${palette}-select-hero`);
    await p.click('.hero-option[data-hero="egyptian_archer"]');
    await p.fill(row('reach')+' .digits input','1.3');await p.keyboard.press('Enter');
    await quiet();await clip(`${palette}-individual`);await clip(`${palette}-scope`,'#party');
    await p.click('#shared');await quiet();await clip(`${palette}-shared`);
    await p.click('#undo');await p.evaluate(()=>$('toast').hidden=true);
    await group(5);await clip(`${palette}-off`,row('allowBossPlunder'));await clip(`${palette}-on`,row('sharePlunderHistory'));
    await group(3);await clip(`${palette}-choice`,row('death'));
  }
  await p.evaluate(()=>skin('mint'));
  for(let i=0;i<6;i++){
    await group(i);await clip(`group-${i+1}`);
    if(await p.evaluate(()=>list.scrollHeight-list.clientHeight>2)){
      await p.evaluate(()=>list.scrollTop=list.scrollHeight);await quiet();await clip(`group-${i+1}-end`);
    }
  }
  await group(2);await p.click(row('gearCurve')+' .toggle');await quiet();await clip('growth');
  await group(0);
  for(const [key,n] of [['attack','2'],['reach','1.3']]){
    await p.fill(row(key)+' .digits input',n);await p.keyboard.press('Enter');
  }
  await quiet();await clip('changes');await p.click('#save');await quiet();await clip('review');
  console.log('Exported transparent tablet, control examples and category references.');
}

async function main(){
  fs.mkdirSync(folder,{recursive:true});
  const browser=await chromium.launch({headless:true,ignoreDefaultArgs:['--hide-scrollbars'],
    executablePath:process.env.CHROMIUM_PATH||undefined,args:['--disable-gpu','--disable-dev-shm-usage']});
  try{
    for(const task of [checks,heroChecks,stress,exportImages]){
      const p=await browser.newPage({viewport:desktop,reducedMotion:'reduce',offline:true});
      inspect(p);p.setDefaultTimeout(3500);
      await task(p);await p.close();assert.deepEqual(errors,[]);
    }
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e);process.exitCode=1});
