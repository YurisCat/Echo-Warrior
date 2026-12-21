'use strict';
const $=id=>document.getElementById(id);
const all=selector=>[...document.querySelectorAll(selector)];
const svg=id=>`<svg aria-hidden="true"><use href="#${id}"/></svg>`;
const img=name=>`<img alt="" src="${art[name]||art.prism}">`;
const clamp=(n,a,b)=>Math.min(b,Math.max(a,n));
const same=(x,y)=>JSON.stringify(x)===JSON.stringify(y);
const round=n=>Math.round(n*100)/100;
const roleNames=['单人存档','服务器管理员','访客只读'];
const categoryTitles={
  英灵属性:['攻击与感知','生存与机动'],成长经验:['升级与经验','每级增幅'],
  装备饰品:['属性加成','装备规则'],召唤阵亡:['在场限制与保护','阵亡处理'],
  燃料恢复:['召唤器','自然恢复'],特殊规则:['掠夺与附魔','战场与技能']
};
const aliases={
  respawn:'复活 CD 重生',reach:'普攻距离 射程',attackSpeed:'攻速',health:'血量 HP',
  armorEffect:'护甲 防具',move:'移速',sight:'警戒',death:'死亡 掉级',maxLivingEchoesPerController:'数量 召唤',
  gearCurve:'盔甲 武器 装备成长 初始 最终 效果 上限 下限',tbf:'TBF',xpNeed:'升级经验 XP'
};
const session={},scrollPositions=new Map();
const storageKey=()=>`echo.list.v1.${role===0?'local':'server'}`;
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
let role=0,current=0,query='',undoStack=[],saved=load(),draft={...saved};
let tipTimer,toastTimer,tipTarget,returnFocus,curveError=false;
const device=$('device'),list=$('list'),nav=$('categories'),finder=$('query');
const readOnly=()=>role===2;
const changed=f=>!same(draft[f.key],saved[f.key]);
const matched=f=>!query||[f.name,groups[f.group].name,f.text,f.source,f.key,aliases[f.key]].join(' ').toLowerCase().includes(query);
function validCurve(v){
  return !!v&&typeof v.on==='boolean'&&['from','to','low','high'].every(k=>Number.isInteger(v[k]))
    &&v.from>=0&&v.from<v.to&&v.to<=1000000&&v.low>=0&&v.low<=v.high&&v.high<=100;
}
function valid(f,v){
  if(f.kind==='curve')return validCurve(v);
  if(f.kind==='toggle')return typeof v==='boolean';
  if(f.kind==='choice')return Number.isInteger(v)&&v>=0&&v<f.options.length;
  return Number.isFinite(v)&&v>=f.min&&v<=f.max&&(f.step<1?v===round(v):Number.isInteger(v));
}
function load(){
  const key=storageKey();
  let store=session[key];
  try{store??=JSON.parse(localStorage.getItem(key))}catch{}
  return Object.fromEntries(settings.map(f=>[f.key,valid(f,store?.[f.key])?store[f.key]:initial(f)]));
}
function text(f,v){
  if(f.kind==='toggle')return v?'开启':'关闭';
  if(f.kind==='curve')return v.on?`${v.from} 级 ${v.low}% 至 ${v.to} 级 ${v.high}%`:'关闭';
  if(f.kind==='choice')return f.options[v];
  if(v===0&&f.zero)return f.zero;
  return (f.unit==='×'?v.toFixed(2):v)+f.unit;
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
  try{localStorage.setItem('echo.list.skin',mint?'mint':'blue')}catch{}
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
    $('count').textContent=n?`${n} 项独立`:'全部跟随';
  }
  for(const b of $('portraits').children){
    const id=b.dataset.hero,n=countOverrides(id);
    b.setAttribute('aria-pressed',String(activeHero===id));
    b.classList.toggle('has-override',n>0);
    b.dataset.hint=`${heroNames[id]} · ${n?n+' 项独立':'全部跟随'}，点击单独调节`;
  }
}
function refresh(){
  const dirty=dirtyFields();
  refreshScope();
  $('role').innerHTML=svg(role?'Server':'Home')+roleNames[role]+svg('ChevronDown');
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
      flag.textContent=f.hero?(independent(f)?'独立':'跟随共用'):count?`${count} 名独立`:'';
      el.classList.toggle('pinned',independent(f));
    }
  });
  $('undo').disabled=!undoStack.length||readOnly();
  $('reset').disabled=readOnly();
  $('save').disabled=readOnly()||curveError;
  $('status').classList.toggle('pending',!!dirty.length);
  $('status').dataset.n=dirty.length;
  $('status').textContent=readOnly()?'访客仅可查看':dirty.length?`查看 ${dirty.length} 项改动`:'所有更改仅在此预览中生效';
  $('status').tabIndex=dirty.length?0:-1;
}
function commit(patch,remember=true){
  if(readOnly()||Object.keys(patch).every(k=>same(draft[k],patch[k])))return;
  if(remember){undoStack.push(draft);if(undoStack.length>100)undoStack.shift()}
  draft={...draft,...patch};refresh();
}
function buttons(f){
  const v=valueOfField(f), off=readOnly()?'disabled':'';
  if(f.kind==='number'){
    const max=f.slideMax||f.max,step=f.step<1?.01:1;
    return `<input class="range" type="range" min="${f.min}" max="${max}" step="${centered(f)?'any':step}" value="${v}" aria-label="${f.name}滑块" ${off}>
      <div class="stepper"><button class="less" aria-label="减小${f.name}" ${off}>${svg('Minus')}</button>
      <label class="digits"><input type="number" min="${f.min}" max="${f.max}" step="${step}" inputmode="${step<1?'decimal':'numeric'}" aria-label="${f.name}" ${off}><span class="units"></span></label>
      <button class="more" aria-label="增大${f.name}" ${off}>${svg('Plus')}</button></div>`;
  }
  if(f.kind==='choice')return `<button class="choice" ${off}>${f.options[v]}${svg('ChevronDown')}</button>`;
  const on=f.kind==='toggle'?v:v.on;
  return `<button role="switch" aria-label="${f.name}" aria-checked="${on}" class="toggle" ${off}>${on?'开启':'关闭'}<i class="switch"></i></button>`;
}
function row(f){
  const hint=f.hero?`取消独立调节，跟随共用值 ${text(f,draft[f.base])}`:`还原为 ${text(f,f.initial)}`;
  return `<div class="line" data-key="${f.base||f.key}">
    <button class="name" aria-label="${fieldLabel(f)}，${text(f,valueOfField(f))}">${img(f.icon)}<span>${f.name}</span>${f.hero||attributes.includes(f)?'<small class="scope-flag"></small>':''}</button>
    <button class="single" aria-label="${f.hero?f.name+'跟随共用':`还原${f.name}`}" data-hint="${hint}">${svg('RefreshCw')}</button>
    ${buttons(f)}
  </div>`+(f.kind==='curve'&&draft[f.key].on?curvePanel(f):'');
}
// Keep the neutral setting at the middle of each multiplier track, even when caps differ.
const centered=f=>(f.unit==='×'||f.unit==='%')&&f.min<f.initial&&f.initial<f.max;
function scale(n,lo,mid,hi,target){
  return n<=mid?lo+(target-lo)*(n-lo)/(mid-lo):target+(hi-target)*(n-mid)/(hi-mid);
}
function numberState(el,f){
  const n=valueOfField(f),range=el.querySelector('.range'),input=el.querySelector('.digits input');
  const amount=f.unit==='×'?n.toFixed(2):String(n),empty=!!f.zero&&n===0;
  range.value=centered(f)?scale(n,f.min,f.initial,f.max,(f.min+f.max)/2):n;
  range.setAttribute('aria-valuetext',text(f,n));
  range.style.setProperty('--pos',`${(Number(range.value)-f.min)/(+range.max-f.min)*100}%`);
  input.value=amount;
  const digits=input.parentElement;
  digits.style.setProperty('--nw',`${amount.length+.4}ch`);
  digits.classList.toggle('unlimited',empty);digits.classList.toggle('big',amount.length>6);
  digits.querySelector('.units').textContent=empty?f.zero:f.unit;
  el.querySelector('.less').disabled=readOnly()||n<=f.min;
  el.querySelector('.more').disabled=readOnly()||n>=f.max;
  el.querySelector('.name').setAttribute('aria-label',`${fieldLabel(f)}，${text(f,n)}`);
}
function wireNumber(el,f){
  const range=el.querySelector('.range'),input=el.querySelector('.digits input');
  const update=(n,remember=true)=>{
    if(!valid(f,n)){toast(`请填写 ${f.min} 至 ${f.max} 的${f.step<1?'数值，最多两位小数':'整数'}`)}
    else commit({[f.key]:n},remember);
    numberState(el,f);
  };
  numberState(el,f);
  let sliding=false,edited=false;
  range.onpointerdown=()=>{sliding=true;edited=false;hideTip()};
  range.oninput=()=>{
    const raw=+range.value;
    const n=centered(f)?scale(raw,f.min,(f.min+f.max)/2,f.max,f.initial):raw;
    const next=f.step<1?round(n):Math.round(n);
    if(next!==valueOfField(f)){update(next,!sliding||!edited);edited=true}
    else numberState(el,f);
  };
  range.onkeydown=e=>{
    const dir={ArrowRight:1,ArrowUp:1,ArrowLeft:-1,ArrowDown:-1}[e.key];
    if(!dir)return;
    e.preventDefault();update(round(clamp(valueOfField(f)+dir*f.step,f.min,f.max)));
  };
  range.onchange=range.onpointercancel=()=>{sliding=edited=false};
  range.onpointerup=()=>{sliding=edited=false};
  let typed=false;
  input.onfocus=()=>{typed=false;hideTip();input.select()};
  input.oninput=()=>typed=true;
  input.onclick=()=>input.select();
  input.onblur=()=>{if(typed)update(input.valueAsNumber)};
  input.onkeydown=e=>{
    if(e.key==='Enter'||e.key==='Escape'){
      e.preventDefault();e.stopPropagation();
      if(e.key==='Escape'){typed=false;numberState(el,f)}
      input.blur();
    }
  };
  for(const [which,sign] of [['.less',-1],['.more',1]]){
    el.querySelector(which).onclick=()=>update(round(clamp(valueOfField(f)+sign*f.step,f.min,f.max)));
  }
}
function curvePanel(f){
  const v=draft[f.key];
  const pair=(label,lv,pct)=>`<div class="endpoint"><b>${label}</b>
    <label><input type="number" min="0" max="1000000" data-end="${lv}" aria-label="${label}等级" value="${v[lv]}" ${readOnly()?'disabled':''}>级</label>
    <label><input type="number" min="0" max="100" data-end="${pct}" aria-label="${label}效果" value="${v[pct]}" ${readOnly()?'disabled':''}>%</label></div>`;
  return `<div class="curve-panel" data-curve="${f.key}">${pair('起点','from','low')}${pair('终点','to','high')}<output></output></div>`;
}
function wireCurve(panel){
  const key=panel.dataset.curve;
  function read(){
    const v={on:true};
    panel.querySelectorAll('input').forEach(input=>v[input.dataset.end]=input.valueAsNumber);
    const out=panel.querySelector('output');
    const valid=validCurve(v);
    out.classList.toggle('error',!valid);
    if(valid){
      const m=Math.floor((v.from+v.to)/2);
      const pct=l=>round(v.low+(v.high-v.low)*(l-v.from)/(v.to-v.from));
      out.textContent=`${v.from} 级 ${v.low}%　→　`+(m>v.from?`${m} 级 ${pct(m)}%　→　`:'')+`${v.to} 级及以上 ${v.high}%`;
    }else out.textContent='请填整数。终点等级须高于起点，效果须在 0% 到 100% 之间且不能下降。';
    curveError=!!list.querySelector('.curve-panel .error');$('save').disabled=readOnly()||curveError;
    return valid?v:null;
  }
  panel.querySelectorAll('input').forEach(input=>{
    input.onfocus=()=>input.select();input.oninput=read;
    input.onblur=()=>{const v=read();if(v)commit({[key]:v})};
    input.onkeydown=e=>{
      if(e.key==='Escape'||e.key==='Enter'){
        e.preventDefault();e.stopPropagation();
        if(e.key==='Escape')input.value=draft[key][input.dataset.end];
        input.blur();
      }
    };
  });read();
}
function render(pos=list.scrollTop){
  hideTip();curveError=false;
  const hits=fields.filter(f=>query?matched(f):f.group===current);
  $('title').textContent=query?'搜索结果':groups[current].name;
  $('count').textContent=`${hits.length} 项`;
  $('party').hidden=!hits.some(f=>attributes.includes(f));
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
    const reset=()=>{
      if(readOnly())return;
      commit({[f.key]:initial(f)});render();
    };
    el.oncontextmenu=e=>{if(!e.target.matches('input')){e.preventDefault();reset()}};
    el.querySelector('.single').onclick=reset;
    el.onclick=e=>{
      if(e.target.closest('.single,.stepper,.range'))return;
      hideTip();
      if(readOnly()){detail(f);return}
      if(f.kind==='number'){el.querySelector('.digits input').focus();return}
      if(f.kind==='choice'){choices(f);return}
      const old=draft[f.key];
      commit({[f.key]:f.kind==='curve'?{...old,on:!old.on}:!old});
      const wasKeyboard=e.detail===0;
      render();
      const next=list.querySelector(`[data-key="${f.key}"]`);
      if(wasKeyboard)next.querySelector('.toggle').focus({preventScroll:true});
      if(f.kind==='curve'&&draft[f.key].on)next.nextElementSibling.scrollIntoView({block:'nearest'});
    };
  });
  all('.curve-panel').forEach(wireCurve);
  list.scrollTop=pos;refresh();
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
function showTip(el){
  if(!el.isConnected||!$('veil').hidden||el.disabled)return;
  const tip=$('tip'),f=el.dataset.key?scoped(byKey[el.dataset.key]):null;
  if(f){
    const helper=readOnly()?'访客只读':f.kind==='number'?`可填 ${f.min} – ${f.max}${f.unit}`:f.kind==='choice'?'点击选择':'点击切换';
    const label=f.hero?`${heroNames[f.hero]} · ${independent(f)?'独立':'跟随'}`:f.source;
    const baseline=f.hero?`共用 ${text(f,draft[f.base])}`:`默认 ${text(f,f.initial)}`;
    tip.innerHTML=`<div class="tip-title">${img(f.icon)}${f.name}<small>${label}</small></div>
      ${f.text}<div class="tip-foot"><span>${baseline}</span><span>${helper}</span></div>`;
  }else tip.textContent=el.dataset.hint;
  tip.hidden=false;tipTarget=el;
  const box=el.getBoundingClientRect(),w=tip.offsetWidth,h=tip.offsetHeight;
  const x=f?box.left+18:box.left+(box.width-w)/2;
  tip.style.left=clamp(x,7,innerWidth-w-7)+'px';
  tip.style.top=clamp(box.bottom+h+12<innerHeight?box.bottom+8:box.top-h-8,6,innerHeight-h-6)+'px';
}
function hover(e){
  if(e.pointerType==='touch'||e.buttons||e.target.matches('input:focus'))return;
  const target=e.target.closest('[data-hint],.line');
  if(!target||tipTarget===target)return;
  hideTip();tipTarget=target;tipTimer=setTimeout(()=>showTip(target),280);
}
document.addEventListener('pointerover',hover);
document.addEventListener('pointerout',e=>{
  const el=e.target.closest('[data-hint],.line');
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
  modal(fieldLabel(f),`<p>${f.text}</p><div class="summary-row">当前值<span>${text(f,valueOfField(f))}</span></div>
    ${f.hero?`<div class="summary-row">全体共用<span>${text(f,draft[f.base])}</span></div>`:''}
    <div class="summary-row">默认值<span>${text(f,f.initial)}</span></div><p><small>${f.source}　·　访客只读</small></p>`);
}
function choices(f){
  modal(f.name,`<p>${f.text}</p>`+f.options.map((s,i)=>`<button class="mode ${draft[f.key]===i?'chosen':''}" data-choice="${i}">${s}${draft[f.key]===i?`<span>${svg('Check')}</span>`:''}</button>`).join(''));
  all('[data-choice]').forEach(b=>b.onclick=()=>{commit({[f.key]:+b.dataset.choice});dismiss();render()});
}
function review(next){
  if(readOnly())return;
  if(document.activeElement.matches('.digits input,.endpoint input'))document.activeElement.blur();
  if(curveError){toast('请先修正装备成长的等级或百分比');return}
  const dirty=dirtyFields();
  if(!dirty.length){if(next)next();else toast('当前没有待保存的改动');return}
  const describe=(f,state)=>(f.hero?(state[f.key]===null?'跟随 ':'独立 '):'')+text(f,valueOfField(f,state));
  modal(`核对 ${dirty.length} 项改动`,`<p>模拟${role?'服务器':'单人存档'}配置。仅保存在浏览器内，不写入游戏。</p>
    <div class="summary">${dirty.map(f=>`<div class="summary-row">${img(f.hero?f.hero+'_relic':f.icon)}${fieldLabel(f)}<span><em>${describe(f,saved)}</em> → ${describe(f,draft)}</span></div>`).join('')}</div>
    <div class="dialog-actions">${next?'<button class="plain" id="discard">放弃修改</button>':''}<button data-cancel>取消</button><button class="primary" id="confirm">确认保存</button></div>`,true);
  $('confirm').onclick=()=>{
    const key=storageKey();let persisted=true;
    try{localStorage.setItem(key,JSON.stringify(draft,(_,v)=>v===null?undefined:v))}catch{persisted=false}
    saved=session[key]={...draft};undoStack=[];dismiss();refresh();
    if(next)next();else toast(persisted?'已在本浏览器保存':'浏览器限制了存储，仅本次预览有效');
  };
  if(next)$('discard').onclick=()=>{draft={...saved};undoStack=[];dismiss();render();next()};
}
function reset(){
  const visible=fields.filter(f=>query?matched(f):f.group===current).map(scoped);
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
  modal('操作说明',`<p>英灵属性默认全体共用。点头像独立调节，改过的属性直接采用独立值，其余跟随共用值。右键独立项可恢复跟随。</p>`+
    [['查看说明','悬停在设置行上'],['调节数值','拖滑块、点加减或直接输入'],['还原一项','右键该行或点还原图标'],['搜索全部分类','按 / 键'],['撤销与保存','Ctrl + Z　·　Ctrl + S'],['切换配色','点右上角的双色图标']].map(([a,b])=>`<div class="summary-row">${a}<span>${b}</span></div>`).join('')+
    `<p><small>「已有配置」来自 0.5.0。其余数值和规则仅用于界面试排。此页面不连接游戏。</small></p>`,true);
}
function closeTablet(){requestLeave(()=>{hideTip();device.hidden=true;$('item').hidden=false;$('item').focus()})}
function openTablet(){device.hidden=false;$('item').hidden=true;render()}
$('item').onclick=openTablet;$('item').oncontextmenu=e=>{e.preventDefault();openTablet()};
$('role').onclick=chooseRole;$('close').onclick=closeTablet;$('help').onclick=help;
$('theme').onclick=()=>skin(document.documentElement.dataset.skin==='mint'?'blue':'mint');
$('undo').onclick=undo;$('reset').onclick=reset;$('save').onclick=()=>review();
$('status').onclick=()=>{if(settings.some(changed))review()};
$('veil').onclick=e=>{if(e.target===$('veil'))dismiss()};
document.addEventListener('keydown',e=>{
  if(device.hidden||e.isComposing)return;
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
document.querySelector('.brand img').src=art.prism;
$('portraits').innerHTML=relics.map(id=>`<button data-hero="${id}" aria-label="调节${heroNames[id]}">${img(id+'_relic')}</button>`).join('');
$('portraits').onclick=e=>{const b=e.target.closest('button');if(b)selectHero(b.dataset.hero)};
$('shared').onclick=()=>selectHero('');
$('individual').onclick=chooseHero;
let initialSkin='mint';
try{initialSkin=localStorage.getItem('echo.list.skin')||initialSkin}catch{}
skin(initialSkin);tabs();render(0);
