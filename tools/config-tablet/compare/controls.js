'use strict';
const $=id=>document.getElementById(id);
const icon=name=>`<svg aria-hidden="true"><use href="#${name}"/></svg>`;
const image=name=>`<img alt="" src="${sprites[name]}">`;
const clamp=(v,a,b)=>Math.min(b,Math.max(a,v));
const scenarios=[
  {name:'攻击速度',icon:'attack_speed',unit:'×',min:.01,max:100,start:1,soft:5,mid:1,
    step:.01,fine:.001,targets:[.73,1.35,7.5,.125],presets:[.5,.75,1,2],marks:[.01,.1,1,10,100]},
  {name:'等级上限',icon:'level',unit:'级',min:1,max:1000000,start:100,soft:200,mid:100,
    step:1,fine:1,targets:[2000,137,10000,1000000],presets:[30,100,200,1000],marks:[1,10,100,1000,10000,100000,1000000]},
  {name:'微小倍率',icon:'heart_sprout_amber_accessory',unit:'×',min:.0001,max:1,start:.01,soft:1,mid:.01,
    step:.0001,fine:.0001,targets:[.0075,.0012,.0375,.0001],presets:[.001,.005,.01,.1],marks:[.0001,.001,.01,.1,1]},
  {name:'盔甲效果',icon:'plate_armor_accessory',unit:'%',min:0,max:1000,start:100,soft:300,mid:100,
    step:1,fine:1,targets:[65,125,0,450],presets:[0,50,100,200],marks:[0,1,10,100,1000]}
];
const modes=[
  ['A','拖动数字','慢拖微调，快拖加速','按住数字或刻度左右拖。拖得越快，变化越大。单击数字可直接输入。'],
  ['B','分档续调','越靠两端，变化越快','拖动中间的手柄，或按住任意一档。松手手柄回中，数值保留。持续按住可以一路调到实际边界。'],
  ['C','常规滑条','超出刻度可直接输入','整条滑轨等距变化。超过常用上限时仍可加减或输入，点「回到刻度」才会把数值调回上限。'],
  ['D','分段滑条','默认值居中，数字可拖','左半段和右半段各用一半滑轨。想再细一点，按住右侧数字左右拖动。'],
  ['E','快捷预设','选常用值，再点加减','点一个预设即可套用，再用右侧加减微调。也可以直接填任意有效值。'],
  ['F','指数滑条','左边调得细，右边调得快','整条滑轨覆盖完整范围。向右移动相同距离时，数值增长越来越快。']
];
const key='echo.controls.trial.v1';
const fresh=()=>scenarios.map(s=>({values:modes.map(()=>s.start),target:0,star:null}));
const round=(s,v)=>clamp(Math.round(v*(s.unit==='×'?10000:1))/(s.unit==='×'?10000:1),s.min,s.max);
const valid=(s,v)=>Number.isFinite(v)&&v>=s.min&&v<=s.max&&round(s,v)===v;
const fmt=(s,v)=>s.unit==='×'?v.toFixed(4).replace(/(\.\d\d)0+$/,'$1').replace(/(\.\d\d\d)0$/,'$1'):String(v);
const display=(s,v)=>fmt(s,v)+s.unit;
const mark=v=>v===1000000?'100万':v>=10000?v/10000+'万':String(v);
let banks=fresh(),section=0,precise=false,skin='mint',shift=false;
try{
  const data=JSON.parse(localStorage.getItem(key));
  if(data){
    if(data.skin==='blue')skin='blue';
    banks.forEach((b,i)=>{
      const a=data.banks?.[i],s=scenarios[i];
      if(!a)return;
      b.values=b.values.map((v,n)=>valid(s,a.values?.[n])?a.values[n]:v);
      if(Number.isInteger(a.star)&&modes[a.star])b.star=a.star;
      if(Number.isInteger(a.target)&&s.targets[a.target]!==undefined)b.target=a.target;
    });
  }
}catch{}
const scene=()=>scenarios[section],bank=()=>banks[section];
const target=()=>scene().targets[bank().target];
const fine=e=>precise||shift||!!e?.shiftKey;
let active=null,editing=null,tipTimer,tipEl,toastTimer;
const undo=[];
const rows=[];
function persist(){
  try{localStorage.setItem(key,JSON.stringify({banks,skin}))}catch{}
}
function message(text){
  clearTimeout(toastTimer);$('toast').textContent=text;$('toast').hidden=false;
  toastTimer=setTimeout(()=>$('toast').hidden=true,2100);
}
function hideTip(){
  clearTimeout(tipTimer);tipEl=null;$('tip').hidden=true;
}
function showTip(el,title,body){
  const tip=$('tip');tip.replaceChildren();
  if(title){const heading=document.createElement('strong');heading.textContent=title;tip.append(heading)}
  tip.append(body);tip.hidden=false;
  const box=el.getBoundingClientRect(),w=tip.offsetWidth,h=tip.offsetHeight;
  tip.style.left=clamp(box.left+(box.width-w)/2,8,innerWidth-w-8)+'px';
  tip.style.top=(box.bottom+h+13<innerHeight?box.bottom+7:Math.max(6,box.top-h-7))+'px';
}
document.addEventListener('pointerover',e=>{
  const el=e.target.closest('[data-tip]');
  if(e.pointerType==='touch'||!el||active||editing||el===tipEl||$('dialog').open)return;
  hideTip();tipEl=el;
  tipTimer=setTimeout(()=>{if(el.isConnected)showTip(el,el.dataset.title,el.dataset.tip)},420);
});
document.addEventListener('pointerout',e=>{if(tipEl&&!tipEl.contains(e.relatedTarget))hideTip()});
document.addEventListener('scroll',hideTip,true);
document.addEventListener('pointerdown',hideTip,true);
window.addEventListener('resize',hideTip);
function paintSkin(){
  document.documentElement.dataset.skin=skin;
  $('skin').querySelector('span').textContent=skin==='mint'?'黑曜薄荷':'深蓝胡桃';
}
function remember(){
  undo.push({section,values:[...bank().values]});
  if(undo.length>100)undo.shift();
}
function change(i,v){
  if(!Number.isFinite(v))return;
  v=round(scene(),v);
  if(bank().values[i]===v)return;
  if(!active||!active.changed)remember();
  if(active)active.changed=true;
  bank().values[i]=v;paintRow(i);
  if(!active)persist();
}
function toggleStar(i){
  bank().star=bank().star===i?null:i;
  paintStatus();persist();
}
function paintStatus(){
  $('target').textContent=display(scene(),target());
  $('picks').querySelector('b').textContent=banks.filter(b=>b.star!==null).length+'/'+scenarios.length;
  [...$('tabs').children].forEach((el,i)=>{
    el.setAttribute('aria-pressed',String(section===i));el.classList.toggle('picked',banks[i].star!==null);
  });
  rows.forEach((r,i)=>{
    const chosen=bank().star===i;
    r.star.setAttribute('aria-pressed',String(chosen));
    r.star.dataset.tip=chosen?'取消本组选择':'选为本组最顺手的方式';
  });
  $('next').innerHTML=(section===scenarios.length-1?'看结果':'下一组')+icon('Arrow');
  $('fine').setAttribute('aria-pressed',String(fine()));
}
function select(s){
  stop();finishEdit();hideTip();section=s;
  $('toast').hidden=true;rows.length=0;$('rows').replaceChildren();
  modes.forEach((m,i)=>buildRow(i));paintStatus();
}
function logPos(s,v){
  // The zero-capable percentage slider uses log(1 + x).
  const offset=s.min===0?1:0;
  return Math.log((v+offset)/(s.min+offset))/Math.log((s.max+offset)/(s.min+offset));
}
function position(mode,s,v){
  const x=clamp(v,s.min,s.soft);
  if(mode==='F')return logPos(s,v);
  if(mode==='C')return (x-s.min)/(s.soft-s.min);
  return x<=s.mid?.5*(x-s.min)/(s.mid-s.min):.5+.5*(x-s.mid)/(s.soft-s.mid);
}
function fromPosition(mode,s,t){
  t=clamp(t,0,1);
  if(mode==='F'){
    const offset=s.min===0?1:0;
    return (s.min+offset)*Math.pow((s.max+offset)/(s.min+offset),t)-offset;
  }
  if(mode==='C')return s.min+t*(s.soft-s.min);
  return t<=.5?s.min+t*2*(s.mid-s.min):s.mid+(t-.5)*2*(s.soft-s.mid);
}
function ticks(mode,s){
  const values=mode==='F'?s.marks:mode==='D'?[s.min,s.mid,s.soft]:[s.min,s.soft];
  const labels=values.map((v,i)=>{
    const type=i===0?'start':i===values.length-1?'end':v===s.mid?'major':'subtext';
    return `<span class="tick ${type}" style="--p:${100*position(mode,s,v)}%"><em>${mark(v)}</em></span>`;
  }).join('');
  if(mode!=='F')return labels;
  const minor=[];
  for(let n=s.min||1;n<s.max;n*=10){
    for(const j of [2,3,4,5,6,7,8,9])if(n*j<s.max)minor.push(`<span class="tick sub" style="--p:${logPos(s,n*j)*100}%"></span>`);
  }
  return minor.join('')+labels;
}
function numberHTML(mode,s){
  const field=`<div class="field"><button class="value ${mode==='A'||mode==='D'?'scrub':''}" aria-label="${mode} 输入${s.name}"></button>
    <input class="edit" hidden aria-label="${mode} ${s.name}数值" type="text" autocomplete="off" inputmode="${s.unit==='×'?'decimal':'numeric'}"></div>`;
  const step=(sign,name)=>`<button class="step ${sign}" aria-label="${mode} ${name}${s.name}">${icon(sign==='minus'?'Minus':'Plus')}</button>`;
  return `<div class="number">${step('minus','减小')}${mode==='A'?`<div class="tape">${icon('Drag')}${field}${icon('Drag')}</div>`:field}${step('plus','增大')}</div>`;
}
function controlHTML(mode,s,name){
  if(mode==='A')return '';
  if(mode==='E')return `<div class="presets">${s.presets.map(v=>`<button data-n="${v}" aria-label="套用 ${display(s,v)}">${mark(v)}</button>`).join('')}</div>`;
  const access=`role="slider" aria-label="${mode} ${name}" aria-valuemin="${s.min}" aria-valuemax="${mode==='B'||mode==='F'?s.max:s.soft}" tabindex="0"`;
  if(mode==='B')return `<div class="shuttle" ${access}><div class="zones">${['‹‹‹','‹‹','‹','','›','››','›››'].map(v=>`<span>${v}</span>`).join('')}</div><div class="knob">${icon('Drag')}</div></div>`;
  return `<div class="slide" data-curve="${mode==='F'?'log':mode==='D'?'split':'linear'}" ${access}>
    <div class="rail"><div class="fill"></div>${ticks(mode,s)}<div class="thumb"></div></div>
    </div><div class="custom" hidden><span>自定义数值</span><button data-tip="恢复到 ${display(s,s.soft)}，可用 Ctrl + Z 撤销">回到刻度</button></div>
    <div class="over-note" hidden>还可以直接输入</div>`;
}
function buildRow(i){
  const [mode,name,hint,explain]=modes[i],s=scene(),el=document.createElement('section');
  el.className='row';el.dataset.mode=mode;el.setAttribute('aria-label',mode+' '+name);
  el.innerHTML=`<div class="label" data-title="${name}" data-tip="${explain}"><span class="letter">${mode}</span>
    <div><h3>${name}</h3><small>${hint}</small></div></div>
    ${mode==='A'?'':`<div class="control">${controlHTML(mode,s,name)}</div>`}${numberHTML(mode,s)}
    <div class="row-tools"><button class="reset" aria-label="重置 ${mode}" data-tip="重置为 ${display(s,s.start)}">${icon('RefreshCw')}</button>
      <button class="favorite" aria-label="选择 ${mode} ${name}">${icon('Star')}</button></div>`;
  $('rows').append(el);
  const get=sel=>el.querySelector(sel);
  const r={el,mode,i,s,number:get('.number'),star:get('.favorite'),reset:get('.reset'),field:get('.field'),
    value:get('.value'),input:get('.edit'),minus:get('.minus'),plus:get('.plus'),slide:get('.slide,.shuttle'),
    tape:get('.tape'),custom:get('.custom'),note:get('.over-note'),label:get('.letter'),control:get('.control')};
  rows.push(r);
  r.star.onclick=()=>toggleStar(i);
  r.reset.onclick=()=>change(i,s.start);
  r.el.oncontextmenu=e=>{if(e.target!==r.input){e.preventDefault();stop();change(i,s.start)}};
  if(r.custom)r.custom.querySelector('button').onclick=()=>change(i,s.soft);
  if(mode==='E')el.querySelectorAll('[data-n]').forEach(b=>b.onclick=()=>change(i,+b.dataset.n));
  r.value.dataset.tip=`单击输入 ${s.min} ～ ${s.max}${s.unit}`+(['A','D'].includes(mode)?'，左右拖动可调值。':'。');
  r.input.onblur=()=>finishEdit();
  r.input.oninput=()=>r.input.removeAttribute('aria-invalid');
  r.input.onkeydown=e=>{
    if(e.isComposing)return;
    if(e.key==='Enter'||e.key==='Escape'){
      e.preventDefault();e.stopPropagation();
      if(finishEdit(e.key==='Escape',true))r.value.focus({preventScroll:true});
    }
  };
  r.value.onclick=e=>{if(e.detail===0||!['A','D'].includes(mode))edit(r)};
  if(mode==='A'||mode==='D')wireScrub(r);
  if(r.slide)wireRail(r);
  for(const [button,dir] of [[r.minus,-1],[r.plus,1]])wireStep(r,button,dir);
  paintRow(i);
}
function paintRow(i){
  const r=rows[i],s=r.s,n=bank().values[i],done=n===target(),mode=r.mode;
  const out=fmt(s,n);
  r.el.classList.toggle('changed',n!==s.start);
  r.el.classList.toggle('done',done);
  r.label.innerHTML=mode+(done?icon('Check'):'');
  r.label.setAttribute('aria-label',done?mode+' 达到目标':mode);
  r.value.innerHTML=out+`<small>${s.unit}</small>`;
  r.value.setAttribute('aria-label',`${mode} ${s.name} ${out}${s.unit}，点击输入`);
  r.value.classList.toggle('long',out.length>6);
  r.minus.disabled=n<=s.min;r.plus.disabled=n>=s.max;
  r.reset.disabled=n===s.start;
  if(r.slide){
    r.slide.setAttribute('aria-valuenow',String(n));
    r.slide.setAttribute('aria-valuetext',display(s,n));
    if(mode!=='B'){
      const outside=mode!=='F'&&n>s.soft;
      r.slide.hidden=outside;r.custom.hidden=!outside;
      r.note.hidden=mode==='F'||n!==s.soft||s.soft===s.max;
      r.slide.style.setProperty('--x',position(mode,s,n)*100+'%');
    }
  }
  if(mode==='E')r.el.querySelectorAll('[data-n]').forEach(b=>b.setAttribute('aria-pressed',String(n===+b.dataset.n)));
  if(r.tape)r.tape.style.setProperty('--shift',Math.round(104*logPos(s,n))+'px');
}
function edit(r){
  if(editing===r)return;
  finishEdit();hideTip();editing=r;
  r.input.value=fmt(r.s,bank().values[r.i]);r.input.removeAttribute('aria-invalid');
  r.value.hidden=true;r.input.hidden=false;r.input.focus({preventScroll:true});r.input.select();
}
function finishEdit(cancel=false,keepInvalid=false){
  if(!editing)return true;
  const r=editing,s=r.s;
  if(!cancel){
    const raw=r.input.value.trim().replace('。','.').replace(/[%×级]$/,'').trim();
    const v=Number(raw);
    if(!/^(?:\d+\.?\d*|\.\d+)$/.test(raw)||!valid(s,v)){
      message(`请填 ${s.min} ～ ${s.max} ${s.unit==='×'?'范围的数值，最多四位小数':'之间的整数'}`);
      if(keepInvalid){r.input.setAttribute('aria-invalid','true');r.input.select();return false}
    }else change(r.i,v);
  }
  editing=null;r.input.hidden=true;r.value.hidden=false;return true;
}
function stepSize(s,e){
  return fine(e)?s.fine:s.step*(e?.ctrlKey||e?.metaKey?10:1);
}
function scrubbing(s,v,slow){
  if(s.unit!=='×')return slow?1:v<100?1:v<1000?5:v<10000?50:v<100000?500:5000;
  if(s.max===1)return slow?.0001:v<.01?.0001:v<.1?.001:.01;
  if(slow)return v<.1?.0001:v<1?.001:.01;
  return v<.1?.001:v<1?.01:v<10?.05:.5;
}
function stop(cancel=false){
  const a=active;if(!a)return;
  active=null;clearTimeout(a.timer);clearInterval(a.interval);
  document.body.classList.remove('adjusting');a.r.el.classList.remove('drag');
  if(a.r.mode==='B'){
    a.r.slide.classList.remove('moving');a.r.slide.style.removeProperty('--x');
    a.r.slide.querySelectorAll('.hot').forEach(z=>z.classList.remove('hot'));
  }
  if(a.el.hasPointerCapture(a.id))a.el.releasePointerCapture(a.id);
  if(a.changed&&cancel){
    const prev=undo.pop();bank().values=prev.values;paintRow(a.r.i);
  }
  persist();
}
function pointer(r,el,e){
  if(e.button!==0||!e.isPrimary||active)return null;
  finishEdit();hideTip();
  const a={r,el,id:e.pointerId,x:e.clientX,at:e.timeStamp,changed:false,start:bank().values[r.i],last:e};
  active=a;el.setPointerCapture(a.id);
  r.el.classList.add('drag');return a;
}
function wireScrub(r){
  const el=r.tape||r.value;
  el.onpointerdown=e=>{
    if(e.target===r.input)return;
    const a=pointer(r,el,e);if(!a)return;
    a.left=e.clientX;a.carry=0;a.click=true;
    a.move=ev=>{
      if(a.click&&Math.abs(ev.clientX-a.x)<4)return;
      a.click=false;document.body.classList.add('adjusting');
      const dx=ev.clientX-a.left,dt=Math.max(8,ev.timeStamp-a.at);
      a.at=ev.timeStamp;a.left=ev.clientX;
      const speed=Math.abs(dx)/dt,slow=fine(ev);
      const boost=r.mode==='A'&&!slow?(speed>2.2?4:speed>1?2:1):1;
      a.carry+=dx*boost/(slow?7:4);
      const steps=Math.trunc(a.carry);a.carry-=steps;
      let n=bank().values[r.i];
      for(let j=0;j<Math.abs(steps);j++){
        const step=scrubbing(r.s,steps<0?n-.00001:n,slow);
        n=round(r.s,n+Math.sign(steps)*step);
      }
      if(steps)change(r.i,n);
    };
    a.end=()=>{if(a.click)edit(r)};
  };
}
function wireStep(r,b,dir){
  const one=e=>change(r.i,bank().values[r.i]+dir*stepSize(r.s,e));
  b.onpointerdown=e=>{
    const a=pointer(r,b,e);if(!a)return;
    a.timer=setTimeout(()=>{
      a.repeat=true;one(a.last);
      a.interval=setInterval(()=>one(a.last),72);
    },370);
    a.end=()=>{if(!a.repeat)one(e)};
  };
  b.onclick=e=>{if(e.detail===0)one(e)};
}
function wireRail(r){
  const el=r.slide,s=r.s,i=r.i;
  el.onkeydown=e=>{
    const dir={ArrowLeft:-1,ArrowDown:-1,ArrowRight:1,ArrowUp:1,PageDown:-10,PageUp:10}[e.key];
    let v=bank().values[i];
    if(dir)v+=dir*stepSize(s,e);
    else if(e.key==='Home')v=s.min;
    else if(e.key==='End')v=r.mode==='F'||r.mode==='B'?s.max:s.soft;
    else return;
    e.preventDefault();change(i,v);
  };
  el.onpointerdown=e=>{
    const a=pointer(r,el,e);if(!a)return;
    document.body.classList.add('adjusting');
    if(r.mode==='B'){
      const rect=el.getBoundingClientRect(),zones=[...el.querySelectorAll('.zones span')];
      el.classList.add('moving');a.band=0;
      const pulse=()=>{
        const n=bank().values[i],dir=Math.sign(a.band),power=Math.abs(a.band);
        if(!power)return;
        const slow=fine(a.last);
        const scale=power===1?stepSize(s,a.last):scrubbing(s,dir<0?n-.00001:n,slow)*(power===2?2:10);
        change(i,n+dir*scale);
      };
      a.move=ev=>{
        const band=clamp(Math.floor((ev.clientX-rect.left)*7/rect.width),0,6)-3;
        if(band===a.band)return;
        a.band=band;el.style.setProperty('--x',(band+3.5)/7*100+'%');
        zones.forEach((z,n)=>z.classList.toggle('hot',n===band+3&&band!==0));
        clearInterval(a.interval);pulse();
        if(band)a.interval=setInterval(pulse,[0,145,105,75][Math.abs(band)]);
      };
      a.move(e);return;
    }
    const rail=el.querySelector('.rail').getBoundingClientRect();
    const start=position(r.mode,s,a.start);
    a.lastX=e.clientX;a.previous=start;a.slow=fine(e);
    const grab=Math.abs(e.clientX-rail.left-start*rail.width)<=10;
    a.offset=grab?e.clientX-rail.left-start*rail.width:0;
    a.move=ev=>{
      const slow=fine(ev),dx=ev.clientX-a.lastX;
      if(!slow&&a.slow)a.offset=ev.clientX-rail.left-a.previous*rail.width;
      if(slow){
        a.fraction=(a.fraction||0)+dx/4;
        const ticks=Math.trunc(a.fraction);a.fraction-=ticks;
        if(ticks)change(i,clamp(bank().values[i]+ticks*s.fine,s.min,r.mode==='F'?s.max:s.soft));
      }else{
        const t=clamp((ev.clientX-rail.left-a.offset)/rail.width,0,1);
        let v=fromPosition(r.mode,s,t);
        if(s.unit==='×'&&s.max>1)v=Math.round(v*100)/100;
        if(r.mode==='D'&&Math.abs(t-.5)<.008)v=s.mid;
        change(i,v);
      }
      a.lastX=ev.clientX;a.slow=slow;a.previous=position(r.mode,s,bank().values[i]);
    };
    if(!grab&&!a.slow)a.move(e);
  };
}
document.addEventListener('pointermove',e=>{
  if(active?.id!==e.pointerId)return;
  active.last=e;active.move?.(e);
});
document.addEventListener('pointerup',e=>{
  if(active?.id!==e.pointerId)return;
  const a=active;stop();a.end?.();
});
document.addEventListener('pointercancel',e=>{if(active?.id===e.pointerId)stop(true)});
document.addEventListener('lostpointercapture',e=>{if(active?.id===e.pointerId&&active.el===e.target)stop()});
window.addEventListener('blur',()=>{stop();shift=false;paintStatus()});
document.addEventListener('visibilitychange',()=>{if(document.hidden)stop()});
function dialog(title,html){
  hideTip();$('dialog-title').textContent=title;$('dialog-body').innerHTML=html;
  $('dialog').showModal();$('close').focus();
}
function results(){
  const pick=b=>b.star===null?'未选择':modes[b.star][0]+' · '+modes[b.star][1];
  dialog('我的选择',banks.map((b,i)=>`<div class="pick-line">${image(scenarios[i].icon)}${scenarios[i].name}<strong class="${b.star===null?'empty':''}">${pick(b)}</strong></div>`).join('')+
    `<button class="solid" id="copy">${icon('Copy')}复制选择</button><textarea id="text" rows="4" readonly hidden></textarea>`);
  $('copy').onclick=async()=>{
    const text=banks.map((b,i)=>scenarios[i].name+'　'+pick(b)).join('\n');
    try{await navigator.clipboard.writeText(text);$('copy').textContent='已复制'}
    catch{const area=$('text');area.value=text;area.hidden=false;area.select();$('copy').textContent='已选中，可手动复制'}
  };
}
function help(){
  const s=scene();
  dialog('操作提示',[
    ['单击数字','直接输入，回车确认，Esc 取消'],
    ['拖动数字','A 与 D 支持，A 快拖加速'],
    ['长按加减','连续调节，Ctrl 加快'],
    ['微调 / Shift','放慢拖动，每步 '+s.fine+s.unit],
    ['右键一行','还原这行，Ctrl + Z 撤销'],
    ['点星','每组可选一种，随时查看或复制']
  ].map(([a,b])=>`<div class="help-line">${a}<span>${b}</span></div>`).join('')+
    `<p>本组可填 ${s.min} ～ ${s.max}${s.unit}。试用值和选择只保留在本浏览器。模拟范围用于比较手感，不写入游戏配置。</p>`);
}
$('close').onclick=()=>$('dialog').close();
$('dialog').onclick=e=>{if(e.target===$('dialog')){
  const b=e.target.getBoundingClientRect();
  if(e.clientX<b.left||e.clientX>b.right||e.clientY<b.top||e.clientY>b.bottom)$('dialog').close();
}};
$('help').onclick=help;$('picks').onclick=results;
$('skin').onclick=()=>{skin=skin==='mint'?'blue':'mint';paintSkin();persist()};
$('retry').onclick=()=>{
  if(bank().values.some(v=>v!==scene().start))remember();
  bank().values.fill(scene().start);rows.forEach((_,i)=>paintRow(i));persist();
};
$('fine').onclick=()=>{precise=!precise;paintStatus()};
$('another').onclick=()=>{
  bank().target=(bank().target+1)%scene().targets.length;
  paintStatus();rows.forEach((_,i)=>paintRow(i));persist();
};
$('next').onclick=()=>section===scenarios.length-1?results():select(section+1);
$('tabs').innerHTML=scenarios.map((s,i)=>`<button data-scene="${i}">${image(s.icon)}${s.name}</button>`).join('');
$('tabs').onclick=e=>{const tab=e.target.closest('button');if(tab)select(+tab.dataset.scene)};
document.addEventListener('keydown',e=>{
  if(e.key==='Shift'&&!shift){shift=true;paintStatus()}
  if($('dialog').open||editing||e.isComposing)return;
  if(e.key==='Escape'){hideTip();stop(true);return}
  if(active)return;
  if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='z'){
    e.preventDefault();
    const index=undo.findLastIndex(entry=>entry.section===section);
    if(index>=0){bank().values=undo.splice(index,1)[0].values;rows.forEach((_,i)=>paintRow(i));persist()}
    return;
  }
  if(!e.ctrlKey&&!e.metaKey&&!e.altKey&&/^[1-4]$/.test(e.key))select(+e.key-1);
});
document.addEventListener('keyup',e=>{if(e.key==='Shift'){shift=false;paintStatus()}});
paintSkin();select(0);
