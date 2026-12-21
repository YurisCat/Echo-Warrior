'use strict';
const $=id=>document.getElementById(id);
const all=selector=>[...document.querySelectorAll(selector)];
const svg=id=>`<i class="ico i-${id}" aria-hidden="true"></i>`;
const img=name=>`<img alt="" src="${art[name]||art.prism}">`;
const clamp=(n,a,b)=>Math.min(b,Math.max(a,n));
const same=(x,y)=>JSON.stringify(x)===JSON.stringify(y);
const round=n=>Math.round(n*10000)/10000;
const roleNames=['单人存档','服务器管理员','访客只读'];
const categoryTitles={
  英灵属性:['攻击与感知','生存与机动'],成长经验:['升级与经验','每级增幅'],
  装备饰品:['属性继承','武器特效与装备规则'],召唤阵亡:['在场限制与保护','阵亡处理'],
  燃料恢复:['召唤器','自然恢复'],特殊规则:['掠夺与附魔','战场与技能']
};
const aliases={
  respawn:'复活 CD 重生',reach:'普攻距离 射程',attackSpeed:'攻速',health:'血量 HP',
  armorInheritance:'盔甲效果 护甲 防具',weaponDamageInheritance:'武器效果 武器伤害 武器攻击',
  weaponSpeedInheritance:'武器攻速 攻击速度 1.6 巨斧 匕首',weaponAreaEffectMode:'武器群攻特效模式 AOE 多段 群体',
  modSpecialEffects:'模组词条 模组被动 兼容',equipmentGrowth:'装备成长 等级成长',pvpStyle:'保护他人英灵 点到为止',
  move:'移速',sight:'警戒',death:'死亡 掉级',maxLivingEchoesPerController:'数量 召唤',tbf:'TBF',xpNeed:'升级经验 XP'
};
const session={},scrollPositions=new Map();
const storageKey=(version=2)=>`${previewLayout.storage||'echo.pixel'}.v${version}.${role===0?'local':'server'}`;
const bonusFields=fields.filter(f=>f.bonus);
const gearPage=byKey.armorInheritance.group;
const choiceIndex=(f,v)=>f.values?f.values.indexOf(v):v;
// A null entry follows the shared value. Only an explicit edit pins a hero's multiplier.
const attributes=fields.filter(f=>f.group===0&&f.kind==='number'&&f.unit==='×');
const overrides=Object.fromEntries(relics.map(hero=>[hero,Object.fromEntries(attributes.map(f=>
  [f.key,{...f,hero,base:f.key,key:`${hero}.${f.key}`}]))]));
const settings=[...fields,...Object.values(overrides).flatMap(Object.values)];
let activeHero='';
const scoped=f=>overrides[activeHero]?.[f.key]||f;
const initial=f=>f.hero?null:f.initial;
const valueOfField=(f,state=draft)=>state[f.key]??state[f.base];
const dirtyFields=()=>settings.filter(changed);
const independent=f=>!!f.hero&&draft[f.key]!==null;
const countOverrides=id=>Object.values(overrides[id]).filter(independent).length;
const targetName=f=>f.hero?heroNames[f.hero]:attributes.includes(f)?'全体共用':'';
const fieldLabel=f=>targetName(f)?`${targetName(f)} · ${f.name}`:f.name;
let role=previewLayout.role??0,current=location.hash==='#equipment'?gearPage:0,query='',undoStack=[],saved=load(),draft={...saved};
let tipTimer,toastTimer,tipTarget,returnFocus;
const device=$('device'),list=$('list'),nav=$('categories'),finder=$('query');
const readOnly=()=>role===2;
const changed=f=>!same(draft[f.key],saved[f.key]);
const matched=f=>!query||[f.name,f.fullName,groups[f.group].name,f.text,f.source,f.key,aliases[f.key],f.options,f.details,f.warning].join(' ').toLowerCase().includes(query)||!!previewLayout.matches?.(f,query);
function valid(f,v){
  if(f.reserved)return v===f.initial;
  if(f.kind==='toggle')return typeof v==='boolean';
  if(f.kind==='choice')return f.values?f.values.includes(v):Number.isInteger(v)&&v>=0&&v<f.options.length;
  return Number.isFinite(v)&&v>=f.min&&v<=f.max&&(f.step<1?v===round(v):Number.isInteger(v));
}
function load(){
  const key=storageKey();
  let store=session[key];
  // Only unchanged keys (including accessoryEffect and hero overrides) survive v1.
  try{store??=JSON.parse(localStorage.getItem(key)??localStorage.getItem(storageKey(1)))}catch{}
  if(byKey.pvpStyle&&store?.pvpStyle===undefined&&typeof store?.protectOthers==='boolean'){
    store={...store,pvpStyle:store.protectOthers?'brief':'conflict'};
  }
  return Object.fromEntries(settings.map(f=>[f.key,valid(f,store?.[f.key])?store[f.key]:initial(f)]));
}
function text(f,v){
  if(f.kind==='toggle')return v?'开启':'关闭';
  if(f.kind==='choice')return f.options[choiceIndex(f,v)];
  if(v===0&&f.zero)return f.zero;
  return (f.unit==='×'?decimal(v):v)+f.unit;
}
function toast(msg){
  clearTimeout(toastTimer);$('toast').hidden=false;$('toast').textContent=msg;
  toastTimer=setTimeout(()=>$('toast').hidden=true,2200);
}
function skin(name){
  const mint=name==='mint';
  document.documentElement.dataset.skin=mint?'mint':'blue';
  $('skinName').textContent=mint?'黑曜薄荷':'深蓝胡桃';
  $('theme').dataset.hint=`切换为${mint?'深蓝木色':'黑色薄荷绿'}，保留当前修改`;
  try{localStorage.setItem('echo.pixel.skin',mint?'mint':'blue')}catch{}
}
function tabs(){
  nav.innerHTML=groups.map((g,i)=>`<button class="tab" data-page="${i}">${img(g.icon)}<b>${g.name}</b>${svg('ChevronRight')}<span class="badge" hidden></span></button>`).join('');
}
function selectHero(hero){
  activeHero=hero;
  render();
}
function chooseHero(){
  modal('独立调节',`<p>选一名英灵，只改需要单独设定的属性。其余属性继续跟随共用值。</p>
    <div class="hero-grid">${relics.map(id=>{
      const count=countOverrides(id);
      return `<button class="mode hero-option ${activeHero===id?'chosen':''}" data-hero="${id}">
        ${img(id+'_relic')}<span>${heroNames[id]}<small>${count?`${count} 项独立`:'全部跟随'}</small></span>${activeHero===id?svg('Check'):''}
      </button>`;
    }).join('')}</div>`,true);
  all('.hero-option').forEach(b=>b.onclick=()=>{dismiss();selectHero(b.dataset.hero)});
}
function refreshScope(){
  if($('party').hidden)return;
  $('shared').setAttribute('aria-pressed',String(!activeHero));
  $('individual').setAttribute('aria-pressed',String(!!activeHero));
  if(activeHero&&!query){
    $('title').textContent=heroNames[activeHero];
    const n=countOverrides(activeHero);
    $('count').textContent=`${n}/${attributes.length}`;
    $('count').dataset.hint=`${n} 项独立，${attributes.length-n} 项跟随共用`;
  }
  for(const b of $('portraits').children){
    const id=b.dataset.hero,n=countOverrides(id);
    b.setAttribute('aria-pressed',String(activeHero===id));
    b.classList.toggle('has-override',n>0);
    b.dataset.hint=previewLayout.copy?`${heroNames[id]}\n${previewLayout.copy.heroHint}`:`${heroNames[id]} · ${n?n+' 项独立':'全部跟随'}，点击单独调节`;
  }
}
function refresh(){
  const dirty=dirtyFields();
  refreshScope();
  if(!previewLayout.copy)$('role').innerHTML=svg(role?'Server':'Home')+roleNames[role]+svg('ChevronDown');
  all('.tab').forEach((el,i)=>{
    el.setAttribute('aria-current',String(!query&&current===i));
    el.classList.toggle('modified',dirty.some(f=>f.group===i));
    const badge=el.querySelector('.badge');
    badge.hidden=!query;
    if(query)badge.textContent=fields.filter(f=>f.group===i&&matched(f)).length;
  });
  all('.line').forEach(el=>{
    const f=scoped(byKey[el.dataset.key]);
    el.classList.toggle('changed',changed(f));
    el.querySelector('.single').disabled=readOnly()||same(draft[f.key],initial(f));
    const flag=el.querySelector('.scope-flag');
    if(flag){
      const count=f.hero?0:relics.filter(id=>independent(overrides[id][f.key])).length;
      flag.textContent=f.hero?(independent(f)?'独立':'跟随'):count?`${count}人独立`:'';
      el.classList.toggle('pinned',independent(f));
    }
  });
  $('undo').disabled=!undoStack.length||readOnly();
  $('reset').disabled=readOnly();
  $('save').disabled=readOnly();
  $('importConfig').disabled=$('exportConfig').disabled=readOnly();
  $('status').classList.toggle('pending',!!dirty.length);
  $('status').dataset.n=dirty.length;
  $('status').textContent=readOnly()?'访客仅可查看':dirty.length?`查看 ${dirty.length} 项改动`:'仅保存到浏览器';
  $('status').tabIndex=dirty.length?0:-1;
  previewLayout.refresh?.(dirty);
}
function commit(patch,remember=true){
  if(readOnly()||Object.keys(patch).every(k=>same(draft[k],patch[k])))return;
  if(remember){undoStack.push(draft);if(undoStack.length>100)undoStack.shift()}
  draft={...draft,...patch};refresh();
}
function buttons(f){
  const v=valueOfField(f), off=readOnly()||f.reserved?'disabled':'';
  if(f.kind==='number'){
    return numericHTML(f,off);
  }
  if(f.kind==='choice'&&previewLayout.choice)return previewLayout.choice(f,v,off);
  if(f.kind==='choice')return `<button class="choice" aria-haspopup="dialog" ${off}>${text(f,v)}${svg('ChevronDown')}</button>`;
  return `<button role="switch" aria-label="${f.name}" aria-checked="${v}" class="toggle" ${off}>${f.reserved?'待讨论 · ':''}${text(f,v)}<i class="switch"></i></button>`;
}
function row(f){
  const hint=f.hero?`取消独立调节，跟随共用值 ${text(f,draft[f.base])}`:`还原为 ${text(f,f.initial)}`;
  return `<div class="line" data-key="${f.base||f.key}">
    <button class="name" aria-label="${fieldLabel(f)}，${text(f,valueOfField(f))}">${img(f.icon)}<span>${f.name}</span>${f.hero||attributes.includes(f)?'<small class="scope-flag"></small>':''}</button>
    <button class="single" aria-label="${f.hero?f.name+'跟随共用':`还原${f.name}`}" data-hint="${hint}">${svg('RefreshCw')}</button>
    ${buttons(f)}
  </div>`;
}
function render(pos=list.scrollTop){
  hideTip();
  const hits=fields.filter(f=>query?matched(f):f.group===current);
  $('title').textContent=query?'搜索结果':groups[current].name;
  $('count').textContent=`${hits.length} 项`;
  delete $('count').dataset.hint;
  $('party').hidden=!hits.some(f=>attributes.includes(f));
  $('bonuses').hidden=!!query||current!==gearPage;
  $('clear').hidden=!query;
  $('find').querySelector('kbd').hidden=!!query;
  const chunks=query?groups.map((g,i)=>[i===0?`${g.name} · ${heroNames[activeHero]||'全体共用'}`:g.name,hits.filter(f=>f.group===i)]):
    [groups[current].left,groups[current].right].map((entries,i)=>[categoryTitles[groups[current].name]?.[i],entries]);
  list.innerHTML=hits.length?chunks.filter(([,entries])=>entries.length).map(([label,entries])=>
    (label?`<h3 class="section-name">${label}</h3>`:'')+entries.map(f=>row(scoped(f))).join('')).join(''):
    '<div class="empty">没有找到相关设置<button class="box" id="emptyClear">清空搜索</button></div>';
  if($('emptyClear'))$('emptyClear').onclick=clearSearch;
  all('.line').forEach(el=>{
    const f=scoped(byKey[el.dataset.key]);
    if(f.kind==='number')wireNumber(el,f);
    if(f.kind==='choice')previewLayout.wireChoice?.(el,f);
    const reset=()=>{
      if(readOnly()||f.reserved)return;
      commit({[f.key]:initial(f)});render();
    };
    el.oncontextmenu=e=>{if(!e.target.matches('input')){e.preventDefault();reset()}};
    el.querySelector('.single').onclick=reset;
    el.onclick=e=>{
      if(e.target.closest('.single,.stepper,.track-box,[data-cycle]'))return;
      hideTip();
      if(f.details){choices(f);return}
      if(readOnly()||f.reserved){detail(f);return}
      if(f.kind==='number'){
        if(!previewLayout.valueOnly || !e.detail)el.querySelector('.value').click();
        return;
      }
      if(f.kind==='choice'){choices(f);return}
      commit({[f.key]:!draft[f.key]});
      const wasKeyboard=e.detail===0;
      render();
      const next=list.querySelector(`[data-key="${f.key}"]`);
      if(wasKeyboard)next.querySelector('.toggle').focus({preventScroll:true});
    };
  });
  list.scrollTop=pos;refresh();syncRail();
}
function goto(i){
  if(!query)scrollPositions.set(current,list.scrollTop);
  if(i!==0)activeHero='';
  current=i;finder.value='';query='';finder.blur();render(scrollPositions.get(i)||0);
  nav.children[i].scrollIntoView({block:'nearest'});
}
function clearSearch(){goto(current)}
finder.oninput=()=>{
  if(!query)scrollPositions.set(current,list.scrollTop);
  query=finder.value.trim().toLowerCase();render(query?0:scrollPositions.get(current)||0);
};
finder.onkeydown=e=>{
  if(e.isComposing)return;
  if(e.key==='Enter'){e.preventDefault();list.querySelector('.name')?.focus()}
  if(e.key==='Escape'){e.stopPropagation();e.preventDefault();clearSearch()}
};
nav.onclick=e=>{const b=e.target.closest('.tab');if(b)goto(+b.dataset.page)};
$('clear').onpointerdown=e=>e.preventDefault();
$('clear').onclick=e=>{e.preventDefault();clearSearch()};

function hideTip(){clearTimeout(tipTimer);tipTarget=null;$('tip').hidden=true}
function speedExamples(n){
  return `<div class="examples" aria-label="近战普攻频率试算">`+
    [[.8,'巨斧'],[1.6,'长剑'],[2.4,'匕首']].map(([speed,name])=>{
      const delta=round((speed/1.6-1)*n);
      const rate=delta<=-100?'待实测':delta===0?'不变':`${delta>0?'+':''}${delta}%`;
      return `<div>${name} ${speed}<b>${rate}</b></div>`;
    }).join('')+`</div>`;
}
function explanation(f){
  const v=valueOfField(f);
  if(f.details){
    const i=choiceIndex(f,v);
    return `<div class="tip-value">${f.options[i]}</div>${f.details[i]}${f.warning?`<div class="risk">${f.warning}</div>`:''}`;
  }
  if(f.key==='weaponSpeedInheritance')return f.text+speedExamples(v);
  if(f.key==='armorInheritance'||f.key==='weaponDamageInheritance'){
    const stat=f.key==='armorInheritance'?'护甲':'额外攻击力';
    return `${f.text}<div class="tip-value">装备提供 10 点${stat}，计入 ${round(v/10)} 点。</div>`;
  }
  return f.text;
}
// Both the compact hint and the comparison read the committed preview snapshot.
function bonusRows(compare=false){
  return bonusFields.map(f=>`<div class="summary-row">${img(f.icon)}${f.bonus}
    <span>${text(f,saved[f.key])}${compare&&changed(f)?`<em> → 草稿 ${text(f,draft[f.key])}</em>`:''}</span></div>`).join('');
}
function showBonuses(){
  if(previewLayout.copy){
    const copy=previewLayout.copy;
    modal(copy.bonuses,`<p>${copy.bonusHint}</p>${bonusRows(true)}`,true);
    return;
  }
  modal('生效中的加成',`<p>召唤器提示预览 · ${role?'服务器':'单人存档'}</p>${bonusRows(true)}
    <p>攻速只继承相对长剑（1.6）的快慢差异。确认保存后才更新生效值。</p>`,true);
}
$('bonuses').onclick=showBonuses;
function showTip(el){
  if(!el.isConnected||!$('veil').hidden||el.disabled)return;
  const tip=$('tip'),f=el.dataset.key?scoped(byKey[el.dataset.key]):null;
  if(f&&previewLayout.tip){
    tip.textContent=previewLayout.tip(f);
  }else if(f){
    const helper=f.reserved?'预留位置':readOnly()?'访客只读':f.kind==='number'?`可填 ${f.min} – ${f.max}${f.unit}`:f.kind==='choice'?'点击选择':'点击切换';
    const label=f.hero?`${heroNames[f.hero]} · ${independent(f)?'独立':'跟随'}`:f.source;
    const baseline=f.hero?`共用 ${text(f,draft[f.base])}`:`默认 ${text(f,f.initial)}`;
    tip.innerHTML=`<div class="tip-title">${img(f.icon)}${f.fullName||f.name}<small>${label}</small></div>
      ${explanation(f)}<div class="tip-foot"><span>${baseline}</span><span>${helper}</span></div>`;
  }else if(el.id==='bonuses'&&previewLayout.copy){
    tip.textContent=previewLayout.copy.bonusHint;
  }else if(el.id==='bonuses'){
    tip.innerHTML=`<div class="tip-title">召唤器 · 装备加成</div>${bonusRows()}<div class="tip-foot">${bonusFields.some(changed)?'有未保存的比例，点击对照草稿':'攻速以长剑 1.6 为基准'}</div>`;
  }else tip.textContent=el.dataset.hint;
  tip.hidden=false;tipTarget=el;
  if(previewLayout.positionTip?.(el,tip))return;
  const box=el.getBoundingClientRect(),w=tip.getBoundingClientRect().width,h=tip.getBoundingClientRect().height;
  const x=f?box.left+18:box.left+(box.width-w)/2;
  tip.style.left=clamp(x,7,innerWidth-w-7)/tipZoom()+'px';
  tip.style.top=clamp(box.bottom+h+12<innerHeight?box.bottom+8:box.top-h-8,6,innerHeight-h-6)/tipZoom()+'px';
}
function hover(e){
  if(e.pointerType==='touch'||e.buttons||e.target.matches('input:focus')||gesture)return;
  if(e.target.closest('.range')){hideTip();return}
  const target=previewLayout.tipTarget?previewLayout.tipTarget(e):e.target.closest('[data-hint],.line,#bonuses');
  if(!target){hideTip();return}
  if(tipTarget===target){
    if(!$('tip').hidden)previewLayout.positionTip?.(target,$('tip'));
    return;
  }
  hideTip();tipTarget=target;tipTimer=setTimeout(()=>showTip(target),280);
}
document.addEventListener('pointerover',hover);
if(previewLayout.tipTarget)document.addEventListener('pointermove',hover);
document.addEventListener('pointerout',e=>{
  if(previewLayout.tipTarget&&e.target.matches('.name span')&&!e.target.contains(e.relatedTarget)){hideTip();return}
  const el=e.target.closest('[data-hint],.line,#bonuses');
  if(el&&!el.contains(e.relatedTarget))hideTip();
});
document.addEventListener('focusin',e=>{if(e.target.matches(':focus-visible'))hover(e)});
document.addEventListener('focusout',hideTip);
document.addEventListener('pointerdown',hideTip,true);
document.addEventListener('scroll',hideTip,true);
window.addEventListener('resize',hideTip);

function modal(title,body,wide=false){
  hideTip();$('toast').hidden=true;
  if($('veil').hidden)returnFocus=document.activeElement;
  $('screen').inert=true;$('veil').hidden=false;
  const box=$('dialog');box.classList.toggle('wide',wide);
  box.innerHTML=`<div class="bar"><h2 id="dialogTitle">${title}</h2><button class="icon" id="dismiss" aria-label="关闭弹窗">${svg('X')}</button></div>${body}`;
  box.scrollTop=0;
  all('#dismiss,[data-cancel]').forEach(b=>b.onclick=dismiss);
  (box.querySelector('.mode.chosen,.mode,.primary')||$('dismiss')).focus({preventScroll:true});
}
function dismiss(){
  $('veil').hidden=true;$('screen').inert=false;$('dialog').replaceChildren();
  if(returnFocus?.isConnected)returnFocus.focus({preventScroll:true});
  hideTip();
}
function detail(f){
  modal(f.fullName||fieldLabel(f),`<div class="detail">${explanation(f)}</div><div class="summary-row">当前值<span>${text(f,valueOfField(f))}</span></div>
    ${f.hero?`<div class="summary-row">全体共用<span>${text(f,draft[f.base])}</span></div>`:''}
    <div class="summary-row">默认值<span>${text(f,f.initial)}</span></div><p><small>${f.source}　·　${f.reserved?'预留位置':'访客只读'}</small></p>`);
}
function choices(f){
  const selected=choiceIndex(f,draft[f.key]),rich=!!f.details;
  const buttons=f.options.map((s,i)=>{
    const chosen=selected===i;
    return `<button class="mode ${chosen?'chosen':''}" data-choice="${i}" aria-pressed="${chosen}"
      ${readOnly()?'aria-disabled="true"':''}>${rich?`<b>${f.key==='pvpStyle'?i+1:'ABC'[i]}</b>`:''}${s}
      ${rich?`<small>${f.summaries[i]}</small>`:''}<span>${chosen?svg('Check'):''}</span></button>`;
  }).join('');
  modal(f.name+(f.key==='weaponAreaEffectMode'?'模式':'')+(readOnly()?' · 只读':''),`<p>${f.text}</p>${buttons}`+
    (rich?'<div id="modeHelp" aria-live="polite"></div>':''),rich);
  const show=i=>{
    const risky=f.values[i]==='party';
    $('modeHelp').innerHTML=`<b>${f.options[i]}${f.initial===f.values[i]?' · 默认':''}</b>　${f.details[i]}`+
      (risky?`<div class="risk">${f.warning}</div>`:'');
  };
  if(rich)show(selected);
  all('[data-choice]').forEach((b,i)=>{
    if(rich)b.onpointerenter=b.onfocus=()=>show(i);
    b.onclick=()=>{
      if(readOnly())return;
      commit({[f.key]:f.values?.[i]??i});dismiss();render();
      list.querySelector(`[data-key="${f.key}"] .choice`)?.focus({preventScroll:true});
    };
  });
}
function diffRows(changes,before,after){
  const describe=(f,state)=>(f.hero?(state[f.key]===null?'跟随 ':'独立 '):'')+text(f,valueOfField(f,state));
  return changes.map(f=>`<div class="summary-row">${img(f.hero?f.hero+'_relic':f.icon)}${fieldLabel(f)}<span><em>${describe(f,before)}</em> → ${describe(f,after)}</span></div>`).join('');
}
function review(next){
  if(readOnly())return;
  if(document.activeElement.matches('.digits input'))document.activeElement.blur();
  const dirty=dirtyFields();
  if(!dirty.length){if(next)next();else toast('当前没有待保存的改动');return}
  const note=previewLayout.copy?'':`<p>模拟${role?'服务器':'单人存档'}配置。仅保存在浏览器内，不写入游戏。</p>`;
  modal(`核对 ${dirty.length} 项改动`,`${note}
    <div class="summary">${diffRows(dirty,saved,draft)}</div>
    <div class="dialog-actions">${next?'<button class="plain" id="discard">放弃修改</button>':''}<button data-cancel>取消</button><button class="primary" id="confirm">确认保存</button></div>`,true);
  $('confirm').onclick=()=>{
    const key=storageKey();let persisted=true;
    try{localStorage.setItem(key,JSON.stringify(draft,(k,v)=>v===null||byKey[k]?.reserved?undefined:v))}catch{persisted=false}
    saved=session[key]={...draft};undoStack=[];dismiss();refresh();
    if(next)next();else toast(persisted?'已在本浏览器保存':'浏览器限制了存储，仅本次预览有效');
  };
  if(next)$('discard').onclick=()=>{draft={...saved};undoStack=[];dismiss();render();next()};
}
function reset(){
  const visible=fields.filter(f=>!f.reserved&&(query?matched(f):f.group===current)).map(scoped);
  const own=visible.some(f=>f.hero);
  const label=query?'当前搜索结果':own?heroNames[activeHero]+' · 全部跟随共用':current===0?'英灵属性 · 仅共用值':groups[current].name;
  const note=own?'独立属性将恢复跟随当前共用值。':'恢复共用值会保留各英灵的独立设置。';
  modal('恢复默认',`<p>${visible.some(f=>f.group===0)?note:''}恢复后可以撤销，确认保存后才会覆盖本地预览。</p>
    ${visible.length?`<button class="mode" id="some">${label}<span>${visible.length} 项</span></button>`:''}
    <button class="mode" id="everything">全部设置<span>含所有英灵的独立值</span></button>`);
  const apply=items=>{commit(Object.fromEntries(items.map(f=>[f.key,initial(f)])));dismiss();render();toast('已恢复默认值')};
  if($('some'))$('some').onclick=()=>apply(visible);
  $('everything').onclick=()=>apply(settings);
}
function undo(){
  if(readOnly()||!undoStack.length)return;
  draft=undoStack.pop();render();toast('已撤销上一次调整');
}
function requestLeave(fn){if(settings.some(changed))review(fn);else fn()}
function chooseRole(){
  const notes=['模拟本地配置','模拟全服配置','查看服务器的保存结果'];
  modal('预览身份',`<p>单人和服务器分别保存一份演示数据。</p>`+roleNames.map((r,i)=>`<button data-role="${i}" class="mode ${role===i?'chosen':''}">${svg(i?'Server':'Home')}${r}<span>${notes[i]}</span></button>`).join(''));
  all('[data-role]').forEach((b,i)=>b.onclick=()=>{
    dismiss();if(i===role)return;
    requestLeave(()=>{role=i;saved=load();draft={...saved};undoStack=[];render();toast(roleNames[i])});
  });
}
function help(){
  modal('操作说明',`<p>英灵属性默认全体共用。点头像独立调节，改过的属性直接采用独立值，其余跟随共用值。右键独立项可恢复跟随。</p>
    <p>顶栏可导出整套 JSON。导入后先核对差异，载入草稿后可撤销，保存更改后才生效。</p>`+
    [['查看说明','悬停在设置行上'],['调节数值','拖动滑块或数字，单击数值输入'],['精细调节','按住 Shift 拖动或点加减'],['还原一项','右键该行或点还原图标'],['搜索全部分类','按 / 键'],['撤销与保存','Ctrl + Z　·　Ctrl + S'],['切换配色','点右上角的双色图标']].map(([a,b])=>`<div class="summary-row">${a}<span>${b}</span></div>`).join('')+
    `<p><small>「已有配置」来自 0.5.0。「装备方案」采用 12 月 19 日的设计。预览只在浏览器中保存。</small></p>`,true);
}
function closeTablet(){requestLeave(()=>{hideTip();device.hidden=true;$('item').hidden=false;$('item').focus()})}
function openTablet(){device.hidden=false;$('item').hidden=true;render()}
$('item').onclick=openTablet;$('item').oncontextmenu=e=>{e.preventDefault();openTablet()};
$('role').onclick=previewLayout.chooseRole||chooseRole;$('close').onclick=closeTablet;$('help').onclick=previewLayout.help||help;
if($('theme'))$('theme').onclick=()=>skin(document.documentElement.dataset.skin==='mint'?'blue':'mint');
$('undo').onclick=undo;$('reset').onclick=reset;$('save').onclick=()=>review();
$('status').onclick=()=>{if(settings.some(changed))review()};
$('veil').onclick=e=>{if(e.target===$('veil'))dismiss()};
document.addEventListener('keydown',e=>{
  if(device.hidden||e.isComposing)return;
  if(gesture){if(e.key==='Escape'){e.preventDefault();endGesture(true)}return}
  const ctrl=e.ctrlKey||e.metaKey,k=e.key.toLowerCase();
  if(ctrl&&k==='s'){e.preventDefault();if($('veil').hidden)review();return}
  if(k==='escape'){e.preventDefault();if(!$('veil').hidden)dismiss();else if(query)clearSearch();else closeTablet();return}
  if(!$('veil').hidden){
    if(k==='tab'){
      const btns=all('#dialog button');
      if(e.shiftKey&&e.target===btns[0]){e.preventDefault();btns.at(-1).focus()}
      else if(!e.shiftKey&&e.target===btns.at(-1)){e.preventDefault();btns[0].focus()}
    }
    return;
  }
  if(e.target.matches('input:not([type=range])'))return;
  if(ctrl&&k==='z'){e.preventDefault();undo();return}
  if(ctrl||e.altKey)return;
  if(k==='/'){e.preventDefault();finder.focus();finder.select()}
  if(k==='arrowup'||k==='arrowdown'){
    const b=e.target.closest('.tab');
    if(b){e.preventDefault();const i=clamp(+b.dataset.page+(k==='arrowup'?-1:1),0,groups.length-1);goto(i);nav.children[i].focus()}
  }
});
$('item').querySelector('span').innerHTML=img('prism');
const brandIcon=document.querySelector('.brand img');
if(brandIcon)brandIcon.src=art.prism;
$('portraits').innerHTML=relics.map(id=>`<button data-hero="${id}" aria-label="调节${heroNames[id]}">${img(id+'_relic')}</button>`).join('');
$('portraits').onclick=e=>{const b=e.target.closest('button');if(b)selectHero(b.dataset.hero)};
$('shared').onclick=()=>selectHero('');
$('individual').onclick=previewLayout.individual||chooseHero;
initTools();
if($('theme')){
  let initialSkin='mint';
  try{initialSkin=localStorage.getItem('echo.pixel.skin')||initialSkin}catch{}
  skin(initialSkin);
}
previewLayout.setup?.();
tabs();render(0);setZoom();
