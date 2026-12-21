// Prototype-only limits. The shared catalog remains unchanged for the earlier pages.
const previewLayout=window.tabletLayout||{};
for(const f of fields){
  if(f.unit==='×')Object.assign(f,{min:.0001,slideMax:f.max,max:100,step:.01});
  if(f.unit==='%')Object.assign(f,{slideMax:f.max,max:1000,step:1});
}
const decimal=n=>n.toFixed(4).replace(/(\.\d\d)0+$/,'$1').replace(/(\.\d\d\d)0$/,'$1');
const topOf=f=>f.slideMax??f.max;
const split=f=>f.min<f.initial&&f.initial<topOf(f);
function ratio(f,n){
  if(!split(f))return (n-f.min)/(topOf(f)-f.min);
  return n<=f.initial?.5*(n-f.min)/(f.initial-f.min):.5+.5*(n-f.initial)/(topOf(f)-f.initial);
}
function atRatio(f,x){
  if(x<=0)return f.min;
  if(x>=1)return topOf(f);
  const n=!split(f)?f.min+(topOf(f)-f.min)*x:
    x<=.5?f.min+(f.initial-f.min)*x*2:f.initial+(topOf(f)-f.initial)*(x-.5)*2;
  return f.step<1?Math.round(n*100)/100:Math.round(n);
}
function numericHTML(f,off){
  const hi=topOf(f);
  return `<div class="track-box">
    <div role="slider" class="range" tabindex="${off?-1:0}" aria-disabled="${!!off}" aria-label="${f.name}滑块" aria-valuemin="${f.min}" aria-valuemax="${hi}">
      <div class="track"><i class="fill"></i>${split(f)?'<i class="neutral"></i>':''}<i class="thumb"></i></div>
      <div class="ticks"><span>${f.min}</span>${split(f)?`<span>${f.initial}</span>`:''}<span>${hi}</span></div>
    </div>
    <button class="beyond" data-hint="回到滑条上限 ${hi}${f.unit}，可撤销" ${off} hidden>自定义 ${svg('Undo')}</button>
  </div>
  <div class="stepper">
    <button class="less" aria-label="减小${f.name}" ${off}>${svg('Minus')}</button>
    <div class="digits"><button class="value" ${off}></button><input hidden type="text" inputmode="${f.step<1?'decimal':'numeric'}" autocomplete="off" aria-label="${f.name}" ${off}></div>
    <button class="more" aria-label="增大${f.name}" ${off}>${svg('Plus')}</button>
  </div>`;
}
function wireNumber(el,f){
  const get=s=>el.querySelector(s);
  const range=get('.range'),input=get('.digits input'),value=get('.value'),beyond=get('.beyond');
  const low=get('.less'),high=get('.more'),hi=topOf(f);
  const travelUnits=previewLayout.travel??72;
  const number=()=>valueOfField(f);
  const step=e=>f.step>=1?(e.ctrlKey?10:1):e.shiftKey?(number()<=.1?.0001:.001):e.ctrlKey?.1:.01;
  function repaint(){
    const n=number(),outside=n>hi;
    const pretty=text(f,n);
    value.textContent=pretty;value.setAttribute('aria-label',`${fieldLabel(f)}，${pretty}，单击输入，左右拖动`);
    range.hidden=outside;beyond.hidden=!outside;
    range.style.setProperty('--left',Math.round(clamp(ratio(f,n),0,1)*travelUnits)+'px');
    previewLayout.number?.(el,f,n,pretty,outside);
    range.setAttribute('aria-valuenow',n);range.setAttribute('aria-valuetext',pretty);
    range.classList.toggle('at-limit',n===hi&&hi<f.max);
    low.disabled=readOnly()||n<=f.min;high.disabled=readOnly()||n>=f.max;
    get('.name').setAttribute('aria-label',`${fieldLabel(f)}，${pretty}`);
    input.value=f.unit==='×'?decimal(n):String(n);
  }
  function change(n){
    n=round(clamp(n,f.min,f.max));
    if(!valid(f,n)||number()===n)return;
    commit({[f.key]:n},!gesture?.edited);
    if(gesture)gesture.edited=true;
    repaint();
  }
  repaint();
  const alignTicks=()=>range.classList.toggle('below',range.getBoundingClientRect().top-list.getBoundingClientRect().top<20*viewScale);
  range.onpointerenter=range.onfocus=alignTicks;
  if(readOnly())return;
  function startInput(){
    hideTip();input.hidden=false;value.hidden=true;input.focus({preventScroll:true});input.select();
  }
  function finishInput(cancel=false,retain=false){
    if(input.hidden)return;
    const raw=input.value.trim().replace('。','.').replace(/[×%级名秒点]$/,'').trim();
    const n=Number(raw);
    if(!cancel){
      if(!/^(?:\d+\.?\d*|\.\d+)$/.test(raw)||!valid(f,n)){
        toast(`请填 ${f.min} 至 ${f.max} 的${f.step<1?'数值，最多四位小数':'整数'}`);
        if(retain){input.setAttribute('aria-invalid','true');input.select();return}
      }else if(n!==number()||input.dataset.typed==='true')commit({[f.key]:n});
    }
    delete input.dataset.typed;input.removeAttribute('aria-invalid');input.hidden=true;value.hidden=false;repaint();
  }
  previewLayout.bindEditor?.(input,()=>finishInput(false,true));
  input.oninput=()=>{input.dataset.typed='true';input.removeAttribute('aria-invalid')};
  input.onblur=()=>finishInput();
  input.onkeydown=e=>{
    if(e.key==='Enter'||e.key==='Escape'){
      e.stopPropagation();e.preventDefault();finishInput(e.key==='Escape',true);
      if(input.hidden)value.focus({preventScroll:true});
    }
  };
  beyond.onclick=()=>change(hi);
  for(const [btn,dir] of [[low,-1],[high,1]]){
    const tick=e=>change(number()+dir*step(e));
    btn.onpointerdown=e=>{
      const a=beginGesture(el,btn,e);if(!a)return;
      tick(e);
      a.timer=setTimeout(()=>{a.repeat=setInterval(()=>tick(e),85)},340);
    };
    btn.onclick=e=>{if(!e.detail)tick(e)};
  }
  value.onclick=e=>{if(!e.detail)startInput()};
  value.onpointerdown=e=>{
    const a=beginGesture(el,value,e);if(!a)return;
    a.move=ev=>{
      if(!a.moved&&Math.abs(ev.clientX-a.start)<4)return;
      a.moved=true;
      const ticks=consume(a,ev);
      let n=number();
      for(let j=0;j<Math.abs(ticks);j++){
        const v=ticks<0?n-.00001:n;
        const d=ev.shiftKey?step(ev):f.step>=1?(v<100?1:v<1000?5:v<10000?50:v<100000?500:5000)
          :v<.01?.0001:v<.1?.001:v<1?.01:v<10?.05:.5;
        n=round(n+Math.sign(ticks)*d);
      }
      if(ticks)change(n);
    };
    a.end=()=>{if(!a.moved)startInput()};
  };
  range.onkeydown=e=>{
    const dir={ArrowLeft:-1,ArrowDown:-1,ArrowRight:1,ArrowUp:1}[e.key];
    if(dir||['End','Home'].includes(e.key)){
      e.preventDefault();change(dir?Math.min(hi,number()+dir*step(e)):e.key==='Home'?f.min:hi);
    }
  };
  range.onpointerdown=e=>{
    const a=beginGesture(el,range,e);if(!a)return;
    alignTicks();range.classList.add('held');
    const rect=range.getBoundingClientRect(),scale=rect.width/range.offsetWidth;
    const left=rect.left+(previewLayout.sliderStart??3)*scale,travel=travelUnits*scale;
    const grab=e.target.closest('.thumb');
    let offset=grab?e.clientX-left-ratio(f,number())*travel:0,wasFine=e.shiftKey;
    a.move=ev=>{
      if(ev.shiftKey){
        const ticks=consume(a,ev);
        if(ticks)change(Math.min(hi,number()+ticks*step(ev)));
      }else{
        if(wasFine)offset=ev.clientX-left-ratio(f,number())*travel;
        const x=clamp((ev.clientX-left-offset)/travel,0,1);
        change(split(f)&&Math.abs(x-.5)<.008?f.initial:atRatio(f,x));
        a.last=ev.clientX;a.remainder=0;
      }
      wasFine=ev.shiftKey;
    };
    if(!grab&&!e.shiftKey)a.move(e);
  };
}
let gesture=null;
function consume(a,e){
  a.remainder+=(e.clientX-a.last)/(e.shiftKey?6:4);a.last=e.clientX;
  const n=Math.trunc(a.remainder);a.remainder-=n;return n;
}
function beginGesture(el,owner,e){
  if(e.button!==0||!e.isPrimary||gesture||readOnly())return;
  if(document.activeElement.matches('input'))document.activeElement.blur();
  hideTip();owner.setPointerCapture(e.pointerId);
  el.classList.add('dragging');
  return gesture={el,owner,id:e.pointerId,start:e.clientX,last:e.clientX,remainder:0};
}
function endGesture(cancel=false){
  const a=gesture;if(!a)return;
  gesture=null;clearTimeout(a.timer);clearInterval(a.repeat);
  a.el.classList.remove('dragging');
  a.owner.classList.remove('held');
  if(a.owner.hasPointerCapture(a.id))a.owner.releasePointerCapture(a.id);
  if(cancel){if(a.edited)undo();return}
  a.end?.();
  previewLayout.endGesture?.(a);
}
document.addEventListener('pointermove',e=>{if(gesture?.id===e.pointerId)gesture.move?.(e)});
document.addEventListener('pointerup',e=>{if(gesture?.id===e.pointerId)endGesture()});
document.addEventListener('pointercancel',e=>{if(gesture?.id===e.pointerId)endGesture(true)});
document.addEventListener('lostpointercapture',e=>{if(gesture?.owner===e.target)endGesture()});
window.addEventListener('blur',()=>{if(gesture)endGesture(true)});
let scaleChoice=0,viewScale=1;
function tipZoom(){return Math.min(viewScale,Math.max(1,Math.floor((innerWidth-12)/178)))}
function setZoom(){
  const max=Math.max(1,Math.min(Math.floor((innerWidth-8)/416),Math.floor((innerHeight-12)/232)));
  viewScale=scaleChoice||Math.min(max,4);
  device.style.zoom=viewScale;$('tip').style.zoom=tipZoom();
  $('zoom').textContent=(scaleChoice?'':'自动 ')+viewScale+'×';
  document.body.classList.toggle('tight',viewScale*232+76>innerHeight);
  syncRail();
}
function syncRail(){
  const rail=$('rail'),thumb=rail.firstElementChild;
  const extent=list.scrollHeight-list.clientHeight;
  rail.hidden=extent<1&&!previewLayout.fullRail;
  if(rail.hidden||!rail.clientHeight)return;
  const height=rail.clientHeight;
  const h=extent>0?Math.max(12,Math.round(height*list.clientHeight/list.scrollHeight)):height;
  thumb.style.height=h+'px';thumb.style.top=(extent>0?Math.round(list.scrollTop/extent*(height-h)):0)+'px';
  rail.classList.toggle('fixed',extent<1);
}
function initTools(){
  $('zoom').onclick=()=>{scaleChoice=(scaleChoice+1)%5;setZoom()};
  if($('guideLink'))$('guideLink').onclick=()=>window.open('drawing-guide.html','_blank','noopener');
  window.addEventListener('resize',setZoom);
  list.addEventListener('scroll',syncRail);
  const rail=$('rail'),thumb=rail.firstElementChild;
  rail.onpointerdown=e=>{
    if(e.button!==0||list.scrollHeight<=list.clientHeight)return;
    rail.setPointerCapture(e.pointerId);
    const b=rail.getBoundingClientRect(),t=thumb.getBoundingClientRect();
    const dy=e.target===thumb?e.clientY-t.top:t.height/2;
    const move=ev=>list.scrollTop=clamp((ev.clientY-b.top-dy)/(b.height-t.height),0,1)*(list.scrollHeight-list.clientHeight);
    rail.onpointermove=move;rail.onlostpointercapture=()=>rail.onpointermove=null;move(e);
  };
  const rowStep=previewLayout.rowStep??21;
  rail.onwheel=e=>{e.preventDefault();list.scrollTop+=Math.sign(e.deltaY)*rowStep};
  list.addEventListener('wheel',e=>{
    if(e.ctrlKey||Math.abs(e.deltaY)<40||!e.deltaY)return;
    e.preventDefault();list.scrollTop+=Math.sign(e.deltaY)*rowStep;
  },{passive:false});
}
