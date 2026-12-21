'use strict';
const $ = id => document.getElementById(id);
const all = selector => [...document.querySelectorAll(selector)];
const icon = name => `<svg aria-hidden="true"><use href="#${name}"/></svg>`;
const image = (name, cls='') => `<img alt="" class="${cls}" draggable="false" src="${art[name]}">`;
const clamp = (n,lo,hi) => Math.min(hi, Math.max(lo,n));
const round = n => Math.round((n+Number.EPSILON)*1000)/1000;
const same = (a,b) => JSON.stringify(a) === JSON.stringify(b);
const validCurve = v => v && typeof v.on==='boolean' && Number.isInteger(v.from) && Number.isInteger(v.to)
  && v.from>=0 && v.from<v.to && v.to<=1000000 && Number.isInteger(v.low) && Number.isInteger(v.high)
  && v.low>=0 && v.low<=v.high && v.high<=100;
const valid = (f,v) => f.kind==='toggle' ? typeof v==='boolean' : f.kind==='curve' ? validCurve(v)
  : f.kind==='choice' ? Number.isInteger(v) && v>=0 && v<f.options.length
  : Number.isFinite(v) && v>=f.min && v<=f.max && (f.step<1 ? Math.abs(v*100-Math.round(v*100))<1e-7 : Number.isInteger(v));
const scopeNames=['单人存档','服务器管理','访客只读'];
const storageKey=()=>`echo.tablet.demo.v1.${role?'server':'local'}`;
const session={};
function load(){
  const key=storageKey();
  let stored=session[key];
  if(!stored)try{stored=JSON.parse(localStorage.getItem(key))}catch{}
  return Object.fromEntries(fields.map(f=>[f.key,valid(f,stored?.[f.key])?stored[f.key]:f.initial]));
}
let role=0, saved=load(), draft={...saved}, historyStack=[], current=0;
const changes=()=>fields.filter(f=>!same(draft[f.key],saved[f.key]));
const toggler=bool=>`<span class="sw${bool?' on':''}" aria-hidden="true"></span>`;
function format(f,v,full=false){
  if(f.kind==='curve')return !v.on?'关闭':full?`${v.from} 级 ${v.low}% → ${v.to} 级 ${v.high}%`:'开启';
  if(f.kind==='toggle')return v?'开启':'关闭';
  if(f.kind==='choice')return (full?f.options:f.short)[v];
  if(v===0&&f.zero)return f.zero;
  if(f.unit==='×')return v.toFixed(2)+'×';
  return `${v}${f.unit==='%'?'':' '}${f.unit}`;
}
function reading(f){
  const v=draft[f.key],text=format(f,v);
  const showSwitch=f.kind==='toggle'||f.kind==='curve';
  const large=text.length>6;
  return `<span class="reading${f.unit==='×'||f.unit==='%'?'':' words'}${large?' compact':''}">${showSwitch?toggler(f.kind==='curve'?v.on:v):''}${text}</span>`;
}

// The map uses a fixed logical grid independent of the browser's pixel ratio.
const W=1144,H=474;
const centers=groups.map((_,i)=>({x:i%3*W,y:Math.floor(i/3)*H}));
const map=$('map'),world=$('world');
let scale=1,cam={x:0,y:0,z:1},drag=null,flyingTimer,tooltipTimer,toastTimer,activeTip,focusBack;
const stage=$('stage');
let dx=0,dy=0;
function fit(){
  const margin=clamp((Math.min(innerWidth/1.6,innerHeight)-530)*.19,10,94);
  scale=Math.min((innerWidth-2*margin)/1200,(innerHeight-2*margin)/720,1.25);
  if(scale>=1&&scale<1.09)scale=1;
  const mx=(innerWidth-1200*scale)/2,my=(innerHeight-720*scale)/2;
  dx=clamp(dx,-mx+2,mx-2);dy=clamp(dy,-my+2,my-2);
  stage.style.transform=`translate(${mx+dx}px,${my+dy}px) scale(${scale})`;
  hideTip();
}
function branch(x,y,side){
  const sign=side===0?-1:1,ex=x-149*sign, offset=y-237;
  const ex1=572+sign*(Math.abs(offset)>100?128:166);
  const endY=202+offset*.26;
  const midY=y+(endY-y)*.42;
  return `<g><path class="branch" d="M${ex} ${y}H${ex1}L${572+sign*98} ${midY}L${572+sign*69} ${endY}"/>
    <path class="bead" d="M${ex1} ${y-5}l5 5-5 5-5-5z"/></g>`;
}
function init(){
  $('brand').querySelector('img').src=art.prism;
  $('hotbar').innerHTML=image('prism');
  const colors=['#42e5c0','#71b4ff','#f8c764','#a490ff','#6adfa3','#ef9961'];
  const central=['prism','wisdom_legacy','plate_armor_accessory','test_echo_summoner','moondew_bottle_accessory','viking_thors_hammer_accessory'];
  groups.forEach((g,i)=>{
    $('tabs').insertAdjacentHTML('beforeend',`<button class="tab" data-goto="${i}" aria-keyshortcuts="${i+1}">${image(g.icon)}${g.name}</button>`);
    let lines='',buttons='';
    for(const [side,list] of [g.left,g.right].entries()){
      list.forEach((f,j)=>{
        const offset=(j-(list.length-1)/2)*(list.length===4?102:125);
        const x=572+(side===0?-1:1)*(Math.abs(offset)>100?322:370),y=237+offset;
        lines+=branch(x,y,side);
        buttons+=`<button class="node" data-key="${f.key}" style="left:${x}px;top:${y}px">
          <span class="node-inner"></span><span class="slot">${image(f.icon)}</span>
          <span class="label${f.name.length>=6?' long':''}">${f.name}</span>${reading(f)}</button>`;
      });
    }
    const c=centers[i];
    const connector=`${i%3!==2?'<path d="M1066 237h156" stroke="#877256" stroke-dasharray="2 10" stroke-width="3"/>':''}
      ${i<3?'<path d="M572 451v46" stroke="#877256" stroke-dasharray="2 9" stroke-width="3"/>':''}`;
    world.insertAdjacentHTML('beforeend',`<section class="island" aria-label="${g.name}" id="group${i}" style="left:${c.x}px;top:${c.y}px;--glow:${colors[i]}">
      <svg aria-hidden="true" class="links" viewBox="0 0 1144 474">${connector}${lines}</svg>
      <div class="aura"></div><div class="dial"></div>${buttons}
      <button class="hub" data-goto="${i}" aria-label="居中显示${g.name}" data-hint="${g.caption}。点击居中。">${image(central[i],i===0?'prism':'')}</button>
      <div class="hub-label">${g.title}</div><div class="party">${i===0?relics.map(k=>image(k+'_relic')).join(''):g.caption}</div>
      <button class="group-link" data-goto="${i}">${image(g.icon)}${g.name}<small>${g.left.length+g.right.length} 项设置</small></button>
    </section>`);
  });
  all('.node').forEach((n,i)=>{
    const line=all('.links .branch')[i];
    n.addEventListener('pointerenter',()=>line.classList.add('lit'));
    n.addEventListener('pointerleave',()=>line.classList.remove('lit'));
  });
  fit();paint();refresh();
}
function paint(smooth=false){
  clearTimeout(flyingTimer);
  world.classList.toggle('flying',smooth);
  if(smooth)flyingTimer=setTimeout(()=>world.classList.remove('flying'),420);
  const {x,y,z}=cam;
  world.style.transform=`translate(${-x*z}px,${-y*z}px) scale(${z})`;
  $('stars').style.backgroundPosition=`${-x*z*.36}px ${-y*z*.36}px`;
  const over=z<.62;
  world.classList.toggle('overview',over);
  $('scale').textContent=Math.round(z*100)+'%';
  $('minus').disabled=z<=.32;$('plus').disabled=z>=1.6;
  $('overview').setAttribute('aria-pressed',String(over));
  if(!over)current=clamp(Math.round(y/H),0,1)*3+clamp(Math.round(x/W),0,2);
  all('.tab').forEach((t,i)=>{
    t.classList.toggle('active',!over&&i===current);
    t.setAttribute('aria-pressed',String(!over&&i===current));
    const c=centers[i];
    const good=over||Math.abs(c.x-x)<W*.51&&Math.abs(c.y-y)<H*.51;
    const island=$('group'+i);
    island.querySelectorAll('.node,.hub').forEach(b=>b.tabIndex=good&&!over?0:-1);
    island.querySelector('.group-link').tabIndex=over?0:-1;
  });
  hideTip();
}
function bound(){
  const halfX=Math.max(0,W*(3-1/cam.z)/2+72);
  const halfY=Math.max(0,H*(2-1/cam.z)/2+62);
  cam.x=clamp(cam.x,W-halfX,W+halfX);cam.y=clamp(cam.y,H/2-halfY,H/2+halfY);
}
function go(i,smooth=true){
  current=i;cam={...centers[i],z:1};paint(smooth);
}
function overview(){
  if(cam.z<.62)return go(current);
  cam={x:W,y:H/2,z:.32};paint(true);
}
function zoom(factor,px=0,py=0){
  const z=clamp(Math.round(cam.z*factor*100)/100,.32,1.6);
  if(z<=.34){cam={x:W,y:H/2,z:.32};paint();return}
  if(cam.z<.62&&z>=.62&&!px&&!py)return go(current);
  cam.x+=px*(1/cam.z-1/z);cam.y+=py*(1/cam.z-1/z);cam.z=z;
  bound();paint();
}
const pointers=new Map();
let blockClick=false;
function pointerStart(e){
  if(e.button!==0||!$('veil').hidden)return;
  const title=e.currentTarget.id==='handle';
  if(title&&e.target.closest('button'))return;
  blockClick=false;
  pointers.set(e.pointerId,[e.clientX,e.clientY]);
  drag={title,x:e.clientX,y:e.clientY,id:e.pointerId,cam:{...cam},dx,dy};
  if(pointers.size===2&&!title){
    const [a,b]=[...pointers.values()];
    drag.dist=Math.max(1,Math.hypot(a[0]-b[0],a[1]-b[1]));blockClick=true;
  }
}
function pointerMove(e){
  if(!drag||!pointers.has(e.pointerId))return;
  pointers.set(e.pointerId,[e.clientX,e.clientY]);
  if(pointers.size===2&&drag.dist){
    const [a,b]=[...pointers.values()];
    const r=map.getBoundingClientRect();
    zoom(drag.cam.z*Math.hypot(a[0]-b[0],a[1]-b[1])/drag.dist/cam.z,((a[0]+b[0]-r.width)/2-r.left)/scale,((a[1]+b[1]-r.height)/2-r.top)/scale);
    return;
  }
  if(e.pointerId!==drag.id)return;
  const x=e.clientX-drag.x,y=e.clientY-drag.y;
  if(!blockClick&&Math.hypot(x,y)<5)return;
  blockClick=true;
  const el=drag.title?$('handle'):map;
  if(!el.hasPointerCapture(e.pointerId))el.setPointerCapture(e.pointerId);
  if(drag.title){dx=drag.dx+x;dy=drag.dy+y;fit();return}
  map.classList.add('dragging');
  cam.x=drag.cam.x-x/(scale*cam.z);cam.y=drag.cam.y-y/(scale*cam.z);
  bound();paint();
}
function pointerEnd(e){
  if(!drag||!pointers.has(e.pointerId))return;
  pointers.delete(e.pointerId);
  if(pointers.size&&drag.dist){
    const [id,[x,y]]=[...pointers][0];
    drag={id,x,y,cam:{...cam},title:false};return;
  }
  drag=null;pointers.clear();map.classList.remove('dragging');
  if(blockClick)setTimeout(()=>blockClick=false,40);
}
map.addEventListener('pointerdown',pointerStart);$('handle').addEventListener('pointerdown',pointerStart);
window.addEventListener('pointermove',pointerMove);window.addEventListener('pointerup',pointerEnd);window.addEventListener('pointercancel',pointerEnd);
window.addEventListener('resize',fit);
map.addEventListener('wheel',e=>{
  e.preventDefault();
  const r=map.getBoundingClientRect();
  zoom(Math.exp(-clamp(e.deltaY*(e.deltaMode?30:1),-150,150)*.0019),(e.clientX-r.left-r.width/2)/scale,(e.clientY-r.top-r.height/2)/scale);
},{passive:false});
function hideTip(){
  clearTimeout(tooltipTimer);$('tooltip').hidden=true;activeTip=null;
}
function tipFor(el){
  if(!el||!$('veil').hidden||drag||el.disabled)return;
  const f=byKey[el.dataset.key];
  const tip=$('tooltip');
  if(f){
    const read=role===2;
    const action=read?'访客只读':f.kind==='toggle'?'单击切换':'单击调整';
    tip.innerHTML=`<div class="tip-title">${image(f.icon)}${f.name}<span class="source">${f.source}</span></div>
      ${f.text}<div class="tip-foot"><span>默认 ${format(f,f.initial)}</span><span>${action}${read?'':' · 右键还原'}</span></div>`;
  }else tip.textContent=el.dataset.hint;
  tip.hidden=false;activeTip=el;
  const a=el.getBoundingClientRect(),b=tip.getBoundingClientRect();
  const left=clamp(a.left+a.width/2-b.width/2,8,innerWidth-b.width-8);
  let top=a.bottom+10;
  if(top+b.height>innerHeight-8)top=a.top-b.height-10;
  if(top<8&&a.right+b.width+12<innerWidth){tip.style.left=(a.right+10)+'px';top=8}
  else tip.style.left=left+'px';
  tip.style.top=Math.max(6,top)+'px';
}
function hover(e){
  if(e.pointerType==='touch')return;
  const el=e.target.closest('.node,[data-hint]');
  if(!el||el.contains(e.relatedTarget)||activeTip===el||drag||el.matches('.overview .node,.overview .hub'))return;
  hideTip();tooltipTimer=setTimeout(()=>tipFor(el),e.type==='focusin'?90:230);
}
document.addEventListener('pointerover',hover);
document.addEventListener('focusin',e=>{if(e.target.matches(':focus-visible'))hover(e)});
document.addEventListener('pointerout',e=>{const el=e.target.closest('.node,[data-hint]');if(el&&!el.contains(e.relatedTarget))hideTip()});
document.addEventListener('focusout',hideTip);
document.addEventListener('pointerdown',hideTip,true);
function toast(msg){
  clearTimeout(toastTimer);$('toast').textContent=msg;$('toast').hidden=false;
  toastTimer=setTimeout(()=>$('toast').hidden=true,2100);
}
function refresh(){
  const dirty=changes();
  $('scope').innerHTML=icon(role?'Server':'Home')+scopeNames[role]+icon('ChevronDown');
  all('.node').forEach(n=>{
    const f=byKey[n.dataset.key];
    n.classList.toggle('dirty',dirty.includes(f));
    n.querySelector('.reading').outerHTML=reading(f);
    n.setAttribute('aria-label',`${f.name}，${format(f,draft[f.key])}`);
  });
  all('.tab').forEach((t,i)=>t.classList.toggle('dirty',dirty.some(f=>f.group===i)));
  $('undo').disabled=!historyStack.length||role===2;
  $('save').disabled=role===2;$('restore').disabled=role===2;
  $('message').classList.toggle('pending',!!dirty.length);
  $('message').innerHTML=dirty.length?icon('CircleCheck')+`已改 ${dirty.length} 项 · 查看改动`:role===2?'访客可查看，只有管理员能保存':icon('Move')+'拖动星图　·　滚轮缩放';
  $('message').dataset.hint=dirty.length?'检查已修改的设置，确认后再保存。':'拖动空白处平移。点上方分类直接定位，按数字键 1 到 6 也可以。';
}
function change(patch){
  if(role===2||Object.keys(patch).every(k=>same(patch[k],draft[k])))return;
  historyStack.push(draft);
  if(historyStack.length>100)historyStack.shift();
  draft={...draft,...patch};refresh();
}
function undo(){
  if(historyStack.length&&role!==2){draft=historyStack.pop();refresh();toast('已撤销上一次调整')}
}
function activate(key){
  const f=byKey[key];
  if(role===2){viewOnly(f);return}
  if(f.kind==='toggle'){change({[key]:!draft[key]});return}
  if(f.kind==='curve'){curveEditor(f);return}
  if(f.kind==='choice'){pick(f);return}
  numberEditor(f);
}
map.addEventListener('contextmenu',e=>{
  const node=e.target.closest('.node');if(!node)return;
  e.preventDefault();hideTip();
  if(role===2){toast('访客只能查看设置');return}
  const f=byKey[node.dataset.key];change({[f.key]:f.initial});toast(`${f.name}已恢复默认`);
});
document.addEventListener('click',e=>{
  if(blockClick&&e.detail)return;
  const b=e.target.closest('button');if(!b)return;
  hideTip();
  if(b.dataset.goto!==undefined)go(+b.dataset.goto);
  if(b.dataset.key)activate(b.dataset.key);
});

function modal(title,body,symbol='SlidersHorizontal',wide=false,source=''){
  hideTip();$('toast').hidden=true;
  if($('veil').hidden)focusBack=document.activeElement;
  $('tablet').inert=true;$('veil').hidden=false;
  const box=$('dialog');box.classList.toggle('wide',wide);
  box.innerHTML=`<div class="modal-title">${art[symbol]?image(symbol):icon(symbol)}<h2 id="dialog-title">${title}</h2>
    ${source?`<span class="source">${source}</span>`:''}<button id="dismiss" class="icon" aria-label="关闭弹窗">${icon('X')}</button></div>${body}`;
  box.scrollTop=0;$('dismiss').onclick=dismiss;
  box.querySelectorAll('[data-dismiss]').forEach(b=>b.onclick=dismiss);
  (box.querySelector('input:not([type=range]),.option,.primary')||$('dismiss')).focus({preventScroll:true});
}
function dismiss(){
  $('veil').hidden=true;$('tablet').inert=false;$('dialog').replaceChildren();
  if(focusBack?.isConnected)focusBack.focus({preventScroll:true});
  hideTip();
}
$('veil').onclick=e=>{if(e.target===$('veil'))dismiss()};
const cancel='<button data-dismiss>取消</button>';
const done='<div class="buttons"><button class="plain" id="default">恢复默认</button><span class="push"></span>'+cancel+'<button id="apply" class="primary">确定</button></div>';
function viewOnly(f){
  modal(f.name,`<p>${f.text}</p><div class="sample">当前　${format(f,draft[f.key],true)}</div><div class="buttons"><p class="muted">访客只读</p><button data-dismiss>知道了</button></div>`,f.icon,false,f.source);
}
function numberEditor(f){
  const v=draft[f.key],max=f.slideMax||f.max;
  const examples=f.quick||(f.unit==='×'?[.5,1,1.3,2]:f.unit==='%'?[50,100,150,200]:[]);
  modal(f.name,`<p>${f.text}</p>
    <form id="number-form" novalidate>
    <div class="number"><button class="step" type="button" id="dec" aria-label="减小">${icon('Minus')}</button>
    <input id="num" type="number" aria-label="${f.name}" value="${v}" min="${f.min}" max="${f.max}" step="any"><strong>${f.unit}</strong>
    <button class="step" type="button" id="inc" aria-label="增大">${icon('Plus')}</button></div>
    <input id="slider" type="range" aria-label="拖动调整${f.name}" min="${f.min}" max="${max}" value="${v}" step="${f.step<1?.01:1}">
    <div class="row muted"><span>${f.min} – ${max}${f.slideMax?'　可手输至 '+f.max:''}</span><span>默认 ${format(f,f.initial)}</span></div>
    ${examples.length?`<div class="presets">${examples.map(x=>`<button type="button" data-value="${x}">${format(f,x)}</button>`).join('')}</div>`:''}
    <div id="sample" class="sample" hidden></div><p id="error" class="error" role="alert" hidden></p></form>${done}`,f.icon,false,f.source);
  const num=$('num'),slider=$('slider');
  function update(){
    const n=num.valueAsNumber,ok=valid(f,n);
    $('error').hidden=ok;$('apply').disabled=!ok;
    $('error').textContent=`请输入 ${f.min} 至 ${f.max} 之间的${f.step<1?'数值，最多两位小数':'整数'}。`;
    if(ok)slider.value=n;
    const preview={
      attack:`一级军团兵　基础攻击 6 → ${round(6*n)}`,
      reach:`弓箭手　射程 24 → ${round(24*n)} 格`,
      health:`一级军团兵　最大生命 30 → ${round(30*n)}`,
      attackSpeed:`武士　普攻间隔 40 → ${clamp(Math.round(40/n),24,80)} 刻`,
      sight:`军团兵　主动索敌 16 → ${Math.min(32,round(16*n))} 格`,
      xpNeed:`1 级升至 2 级　17 → ${Math.max(1,Math.round(17*n))} 经验`,
      respawn:n===0?'阵亡后可以立即重召':`阵亡后等待 ${n} 秒才能重召`,
      armorEffect:`盔甲原本提供 10 点护甲，调整后提供 ${round(10*n/100)} 点。`,
      weaponEffect:`武器原本提供 10 点攻击，调整后提供 ${round(10*n/100)} 点。`
    }[f.key];
    $('sample').hidden=!ok||!preview;$('sample').textContent=preview||'';
    slider.style.setProperty('--fill',`${100*(slider.valueAsNumber-f.min)/(max-f.min)}%`);
  }
  const set=n=>{num.value=round(clamp(n,f.min,f.max));update()};
  num.oninput=update;slider.oninput=()=>set(+slider.value);
  for(const [id,sign] of [['dec',-1],['inc',1]])$(id).onclick=()=>set((Number.isFinite(num.valueAsNumber)?num.valueAsNumber:v)+sign*f.step);
  all('[data-value]').forEach(b=>b.onclick=()=>set(+b.dataset.value));
  $('default').onclick=()=>set(f.initial);
  $('apply').onclick=()=>{if(valid(f,num.valueAsNumber)){change({[f.key]:num.valueAsNumber});dismiss()}};
  $('number-form').onsubmit=e=>{e.preventDefault();$('apply').click()};
  update();num.select();
}
function pick(f){
  let choice=draft[f.key];
  modal(f.name,`<p>${f.text}</p><div style="margin-top:18px">${f.options.map((name,i)=>`<button class="option" data-choice="${i}">${name}<small></small></button>`).join('')}</div>${done}`,f.icon,false,f.source);
  function select(n){
    choice=n;
    all('[data-choice]').forEach((b,i)=>{b.classList.toggle('chosen',n===i);b.setAttribute('aria-pressed',n===i);b.querySelector('small').innerHTML=n===i?icon('Check'):''});
  }
  all('[data-choice]').forEach((b,i)=>b.onclick=()=>select(i));select(choice);
  $('default').onclick=()=>select(f.initial);
  $('apply').onclick=()=>{change({[f.key]:choice});dismiss()};
}
function curveEditor(f){
  let v={...draft[f.key]};
  const point=(name,level,pct)=>`<div class="endpoint"><b>${name}</b><label><input type="number" id="${level}" aria-label="${name}等级" min="0" max="1000000">级</label><label><input type="number" id="${pct}" aria-label="${name}效果" min="0" max="100">% 效果</label></div>`;
  modal(f.name,`<p>同时作用于盔甲和武器。关闭时，装备按各自设定的倍率提供属性。</p>
    <button class="option" id="followLevel" role="switch"></button>
    <div id="advanced">${point('起点','from','low')}${point('终点','to','high')}
    <svg id="curve" class="curve-line" viewBox="0 0 506 95" aria-label="等级与装备效果的线性关系"></svg>
    <p class="muted" id="curveText"></p><p id="error" class="error" role="alert" hidden></p></div>${done}`,f.icon,true,f.source);
  function update(){
    $('followLevel').innerHTML='随英灵等级成长'+toggler(v.on)+(v.on?'开启':'关闭');
    $('followLevel').setAttribute('aria-checked',v.on);$('advanced').hidden=!v.on;
    const ok=validCurve(v);$('apply').disabled=!ok&&v.on;$('error').hidden=ok;
    $('error').textContent='等级须从小到大，范围为 0 至 1000000。效果须在 0% 至 100% 之间且不能下降。请填整数。';
    $('curveText').hidden=$('curve').hidden=!ok;if(!ok)return;
    const mid=Math.floor((v.from+v.to)/2),pct=round(v.low+(v.high-v.low)*(mid-v.from)/(v.to-v.from));
    const a=84-.73*v.low,b=84-.73*v.high;
    $('curve').innerHTML=`<path stroke="#43626c" stroke-dasharray="3 6" d="M0 47h506M253 0v95"/><path d="M0 ${a}H48L458 ${b}H506" stroke="#77f0d0" stroke-width="3"/><g fill="#ffe19b" stroke="#594439"><circle cx="48" cy="${a}" r="6"/><circle cx="458" cy="${b}" r="6"/></g>`;
    $('curveText').textContent=`${mid} 级发挥 ${pct}%　·　${v.to} 级及以上发挥 ${v.high}%`+(v.from===0?`　·　1 级为 ${round(v.low+(v.high-v.low)/v.to)}%`:'');
  }
  function fill(){for(const k of ['from','to','low','high'])$(k).value=v[k];update()}
  for(const k of ['from','to','low','high'])$(k).oninput=()=>{v[k]=$(k).valueAsNumber;update()};
  $('followLevel').onclick=()=>{v.on=!v.on;update()};
  $('default').onclick=()=>{v={...f.initial};fill()};
  $('apply').onclick=()=>{change({[f.key]:validCurve(v)?v:{...f.initial}});dismiss()};fill();
}

function search(){
  modal('搜索设置','<input id="query" type="search" placeholder="输入名称或说明，例如「复活」「冷却」" aria-label="搜索设置" autocomplete="off"><div class="scroll" id="matches"></div>','Search',true);
  const box=$('query'),list=$('matches');
  function show(){
    const q=box.value.trim().toLowerCase();
    const found=fields.filter(f=>[f.name,f.text,f.key,groups[f.group].name,f.source,
      ({respawn:'复活 CD',reach:'普攻距离 射程',health:'血量 生命值',armorEffect:'护甲 防具',attackSpeed:'攻速',move:'移速',sight:'警戒',death:'死亡 掉级',maxLivingEchoesPerController:'数量 召唤',gearCurve:'盔甲 武器 装备成长',tbf:'TBF',xpNeed:'升级经验'})[f.key]||''].join(' ').toLowerCase().includes(q));
    list.innerHTML=found.map(f=>`<button class="option" data-hit="${f.key}">${image(f.icon)}<b>${f.name}</b><small>${groups[f.group].name}　${format(f,draft[f.key])}</small></button>`).join('')||'<p class="muted">没有找到匹配的设置，试试更短的词。</p>';
    list.scrollTop=0;
    list.querySelectorAll('button').forEach(b=>b.onclick=()=>{
      const f=byKey[b.dataset.hit];dismiss();go(f.group,false);
      const node=document.querySelector(`.node[data-key="${f.key}"]`);
      node.focus({preventScroll:true});node.classList.add('found');setTimeout(()=>node.classList.remove('found'),1800);tipFor(node);
    });
  }
  box.oninput=show;box.onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();list.querySelector('button')?.click()}};show();box.focus();
}
function review(next=null){
  const rows=changes();
  if(!rows.length){toast('没有需要保存的改动');return}
  const target=role?'模拟服务器':'模拟单人存档';
  modal(`核对 ${rows.length} 项改动`,`<p>${target}　·　仅写入当前浏览器，不修改游戏文件。</p>
    <div class="scroll" style="margin-top:12px">${rows.map(f=>`<div class="entry${f.kind==='curve'?' curve-review':''}">${image(f.icon)}<span>${f.name}</span><span><em>${format(f,saved[f.key],true)}</em> → ${format(f,draft[f.key],true)}</span></div>`).join('')}</div>
    <div class="buttons">${next?'<button id="discard" class="plain">放弃改动</button>':''}<span class="push"></span>${cancel}<button id="confirmSave" class="primary">${icon('Check')}确认保存</button></div>`,'Save',true);
  $('confirmSave').onclick=()=>{
    const key=storageKey();let persistent=true;
    try{localStorage.setItem(key,JSON.stringify(draft))}catch{persistent=false}
    session[key]={...draft};saved={...draft};historyStack=[];dismiss();refresh();
    toast(persistent?`已保存到${target} · 仅浏览器内有效`:'浏览器未开放本地存储，改动仅本次打开有效');
    if(next)next();
  };
  if(next)$('discard').onclick=()=>{draft={...saved};historyStack=[];dismiss();refresh();next()};
}
function restore(){
  modal('恢复默认','<p>只改变草稿，保存前可以撤销。</p><button class="option" id="one">仅恢复「'+groups[current].name+'」<small>当前分组</small></button><button class="option" id="every">恢复全部设置<small>6 个分组</small></button>','RefreshCw');
  function reset(scope){
    const keys=fields.filter(f=>scope==='all'||f.group===current);
    change(Object.fromEntries(keys.map(f=>[f.key,f.initial])));dismiss();toast('已恢复默认值');
  }
  $('one').onclick=()=>reset('group');$('every').onclick=()=>reset('all');
}
function chooseScope(){
  const hints=['仅模拟本地配置','模拟服务器配置','查看服务器已保存的设置'];
  modal('切换预览身份',`<p>单人和服务器各保存一份演示数据。不会连接游戏。</p>
    ${scopeNames.map((name,i)=>`<button class="option${i===role?' chosen':''}" data-role="${i}">${icon(i?'Server':'Home')}${name}<small>${hints[i]}</small></button>`).join('')}`,'Server',true);
  all('[data-role]').forEach((b,i)=>b.onclick=()=>{
    if(i===role){dismiss();return}
    function switchTo(){role=i;saved=load();draft={...saved};historyStack=[];refresh();toast(`已切换至${scopeNames[i]}`)}
    if(changes().length)review(switchTo);else{dismiss();switchTo()}
  });
}
function help(){
  modal('如何使用调谐器',`<p>这些设置对全部英灵生效。点击上方分组直接定位，也可以拖动星图、滚轮缩放。拖动标题栏能移动整块平板。</p>
    ${[['查看说明','悬停或用 Tab 聚焦'],['调整数值','点击节点后拖滑块，或直接输入'],['单项还原','右键节点'],['快速定位','按 / 搜索，按 1 至 6 切换分组'],['撤销与保存','Ctrl + Z 撤销　·　Ctrl + S 核对'],['返回与关闭','按 Esc 返回，再点物品可重新打开']].map(([a,b])=>`<div class="entry"><b>${a}</b><span>${b}</span></div>`).join('')}
    <p class="muted" style="margin-top:16px">「已有配置」取自 0.5.0。其余设置均为界面试排，数值范围仅作演示。保存只影响此浏览器。</p>
    <div class="buttons"><button class="primary push" data-dismiss>知道了</button></div>`,'Help',true);
}
function closeTablet(){
  function close(){hideTip();stage.hidden=true;$('reopen').hidden=false;$('reopen').focus({preventScroll:true})}
  if(changes().length)review(close);else close();
}
function reopen(){stage.hidden=false;$('reopen').hidden=true;dx=dy=0;fit();go(current,false)}
$('reopen').onclick=reopen;$('reopen').oncontextmenu=e=>{e.preventDefault();reopen()};
$('scope').onclick=chooseScope;$('search').onclick=search;$('help').onclick=help;$('close').onclick=closeTablet;
$('overview').onclick=overview;$('scale').onclick=()=>go(current);
$('plus').onclick=()=>zoom(1.2);$('minus').onclick=()=>zoom(1/1.2);
$('restore').onclick=restore;$('save').onclick=()=>review();$('undo').onclick=undo;
$('message').onclick=()=>changes().length?review():help();
$('handle').ondblclick=e=>{if(!e.target.closest('button')){dx=dy=0;fit()}};
window.addEventListener('keydown',e=>{
  if(stage.hidden||e.isComposing)return;
  const k=e.key,ctrl=e.ctrlKey||e.metaKey;
  if(ctrl&&k.toLowerCase()==='s'){e.preventDefault();if($('veil').hidden&&role!==2)review();return}
  if(k==='Escape'){
    e.preventDefault();if(!$('veil').hidden)dismiss();else closeTablet();return;
  }
  if(!$('veil').hidden){
    if(k==='Tab'){
      const inputs=all('#dialog button:enabled,#dialog input:enabled').filter(b=>b.getClientRects().length);
      if(e.shiftKey&&document.activeElement===inputs[0]){e.preventDefault();inputs.at(-1).focus()}
      else if(!e.shiftKey&&document.activeElement===inputs.at(-1)){e.preventDefault();inputs[0].focus()}
    }
    return;
  }
  if(ctrl&&k.toLowerCase()==='z'){e.preventDefault();undo();return}
  if(ctrl||e.altKey)return;
  if(k==='/'){e.preventDefault();search()}
  else if(/^[1-6]$/.test(k))go(Number(k)-1);
  else if(k==='0')overview();
  else if(k==='+'||k==='=')zoom(1.2);
  else if(k==='-')zoom(1/1.2);
  else if(k==='Home')go(current);
  else if(k.startsWith('Arrow')){
    e.preventDefault();go(({ArrowLeft:(current+5)%6,ArrowRight:(current+1)%6,ArrowUp:(current+3)%6,ArrowDown:(current+3)%6})[k]??current);
  }
});
init();
