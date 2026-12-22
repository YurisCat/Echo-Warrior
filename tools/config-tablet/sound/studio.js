(() => {
  'use strict';
  const $=id=>document.getElementById(id);
  const paths={
    play:'M6 4 20 12 6 20Z',stop:'M5 5H19V19H5Z',
    boot:'M12 2V11 M6 5A9 9 0 1 0 18 5',
    halt:'M4 4H20V17H4Z M8 21H16 M8 10H16',
    tab:'M3 3H10V10H3Z M14 3H21V10H14Z M3 14H10V21H3Z M14 14H21V21H14Z',
    push:'M4 4 10 21 13 13 21 10Z M14 14 20 20',
    tick:'M3 12H9 M15 12H21 M9 7H15V17H9Z',
    snap:'M3 7V17 M21 7V17 M7 12H17 M12 4V20',
    up:'M4 12H20 M12 4V20',down:'M4 12H20',
    on:'M8 6H16A6 6 0 0 1 16 18H8A6 6 0 0 1 8 6Z M16 10A2 2 0 1 1 15.99 10Z',
    off:'M8 6H16A6 6 0 0 1 16 18H8A6 6 0 0 1 8 6Z M8 10A2 2 0 1 1 7.99 10Z',
    undo:'M8 4 3 9 8 14 M3 9H14A6 6 0 0 1 14 21H9',
    hover:'M12 3A9 9 0 1 1 3 12 M12 7A5 5 0 1 1 7 12 M12 12 3 3 M3 3V7 M3 3H7',
    save:'M4 12 10 18 20 6',deny:'M12 2 22 20H2Z M12 9V13 M12 16V16.2',
    volume:'M3 9H7L12 5V19L7 15H3Z M16 8Q20 12 16 16 M19 5Q26 12 19 19',
    silent:'M3 9H7L12 5V19L7 15H3Z M16 9L22 15 M22 9 16 15',
    info:'M12 2A10 10 0 1 1 11.99 2Z M12 11V17 M12 7V7.1',
    copy:'M9 8H20V21H9Z M5 16H4V3H15V4', x:'M5 5 19 19 M5 19 19 5',
    mouse:'M5 9A7 7 0 0 1 19 9V15A7 7 0 0 1 5 15Z M12 6V10'
  };
  const icon=name=>`<svg viewBox="0 0 24 24" fill="${['play','stop'].includes(name)?'currentColor':'none'}" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round" aria-hidden="true"><path d="${paths[name]}"/></svg>`;
  document.querySelectorAll('i[data-icon]').forEach(i=>i.innerHTML=icon(i.dataset.icon));
  const {sounds,profiles,demo,quick,comparison,zones,defaults}=bank, keys=Object.keys(sounds.A), ids=Object.keys(profiles);
  const store='echo.tuner.sound.v2';
  const prefs={preset:defaults.preset,volume:defaults.volume,muted:false,over:defaults.over,mix:Object.fromEntries(ids.map(id=>[id,{}]))};
  const base=(key,id=prefs.preset)=>defaults.mix[id]?.[key]??id;
  try {
    const currentPrefs=localStorage.getItem(store);
    const saved=JSON.parse(currentPrefs??localStorage.getItem('echo.tuner.sound.v1'));
    if(saved&&ids.includes(saved.preset)&&saved.volume>=0&&saved.volume<=100){
      prefs.volume=Number(saved.volume);prefs.muted=!!saved.muted;
      // The first visit after the new mix keeps the listener's volume and
      // alternate profiles. The previous version stays untouched in storage.
      if(currentPrefs){prefs.preset=saved.preset;prefs.over=!!saved.over}
      for(const id of ids) for(const key of keys){
        if(!currentPrefs&&id===defaults.preset)continue;
        const v=saved.mix?.[id]?.[key];
        if(v!==base(key,id)&&(v==='-'||ids.includes(v)&&sounds[v][key]))prefs.mix[id][key]=v;
      }
    }
  }catch{}
  let current='boot', currentZone=0, ctx, bus, lastVoice, lastHover, demoTimer, running=false, noticeTimer;
  const mix=()=>prefs.mix[prefs.preset];
  const selected=key=>mix()[key]??base(key);
  const sample=key=>sounds[selected(key)==='-'?base(key):selected(key)][key];
  const pads={}, sources=new Set(), cache=new Map(), pcm=new Map();
  function notice(text){
    clearTimeout(noticeTimer); $('notice').textContent=text;$('notice').hidden=false;
    noticeTimer=setTimeout(()=>$('notice').hidden=true,2200);
  }
  function remember(){try{localStorage.setItem(store,JSON.stringify(prefs))}catch{notice('当前浏览器限制了存储，搭配仅本次有效')}}
  function samples(sound){
    if(!pcm.has(sound)){
      const raw=atob(sound.pcm),numbers=new Float32Array(raw.length/2);
      for(let i=0;i<numbers.length;i++)numbers[i]=((raw.charCodeAt(i*2)|(raw.charCodeAt(i*2+1)<<8))<<16>>16)/32768;
      pcm.set(sound,numbers);
    }
    return pcm.get(sound);
  }
  const gain=()=>prefs.muted?0:prefs.volume/100;
  function unlock(){
    try{
      if(!ctx){
        ctx=new AudioContext({latencyHint:'interactive'});
        bus=ctx.createGain();bus.gain.value=gain();bus.connect(ctx.destination);
      }
      if(ctx.state==='suspended')ctx.resume().catch(()=>notice('请点击试听按钮启用声音'));
      return true;
    }catch{notice('无法初始化音频，请用 Chrome 或 Edge 打开');return false}
  }
  function release(src){
    if(!src||!sources.has(src))return;
    src.level.gain.setTargetAtTime(0,ctx.currentTime,.004);
    src.stop(ctx.currentTime+.023);
    sources.delete(src);
  }
  function play(key,rate,offsetDb){
    if(!gain()||!unlock())return;
    const sound=sample(key),quiet=['tick','snap','hover','up','down'].includes(key);
    if(!cache.has(sound)){
      const data=samples(sound),buf=ctx.createBuffer(1,data.length,48000);
      buf.copyToChannel(data,0);cache.set(sound,buf);
    }
    // Let a new contact speak immediately without stacking a trail of clicks.
    if(key==='hover')release(lastHover);
    if(!quiet)release(lastVoice);
    if(sources.size>=4)release(sources.values().next().value);
    const src=ctx.createBufferSource();src.buffer=cache.get(sound);src.playbackRate.value=rate;
    src.level=ctx.createGain();src.level.gain.value=10**(offsetDb/20);
    src.connect(src.level);src.level.connect(bus);
    src.onended=()=>{sources.delete(src);src.disconnect();src.level.disconnect()};
    sources.add(src);if(!quiet)lastVoice=src;
    if(key==='hover')lastHover=src;
    src.start();
  }
  const canvas=$('wave'),pen=canvas.getContext('2d');
  let animation, started=-1000;
  function wave(){
    const dpr=window.devicePixelRatio||1, w=canvas.clientWidth,h=canvas.clientHeight;
    if(w<1)return;
    const data=samples(sample(current)),n=Math.floor(w/4);
    if(canvas.width!==Math.round(w*dpr)||canvas.height!==Math.round(h*dpr)){
      canvas.width=Math.round(w*dpr);canvas.height=Math.round(h*dpr);
    }
    pen.setTransform(dpr,0,0,dpr,0,0);pen.clearRect(0,0,w,h);
    const progress=(performance.now()-started)/Math.max(155,sample(current).ms);
    let max=0;
    for(const x of data)max=Math.max(max,Math.abs(x));
    for(let j=0;j<n;j++){
      let val=0;
      for(let i=Math.floor(j*data.length/n);i<Math.floor((j+1)*data.length/n);i++)val=Math.max(val,Math.abs(data[i]));
      const size=Math.max(2,Math.round((h-2)*(val/max)**.68));
      pen.fillStyle=selected(current)==='-'?'#525e6e':progress>=1?'#71b789':j/n<progress?'#b2ffb3':'#3c6651';
      pen.fillRect(j*4,Math.round((h-size)/2),2,size);
    }
    if(progress<1)animation=requestAnimationFrame(wave);
  }
  new ResizeObserver(()=>{cancelAnimationFrame(animation);wave()}).observe(canvas);
  function view(flash=false){
    const voice=selected(current);
    $('cueName').textContent=sample(current).name;
    $('duration').textContent=voice==='-'?'已关闭':`${voice} · ${sample(current).ms} ms`;
    $('replay').disabled=voice==='-';
    for(const key of keys){
      const pad=pads[key];
      pad.setAttribute('aria-pressed',String(key===current));
      const id=selected(key);
      const show=prefs.preset==='D'?id==='D'||!!mix()[key]:id!==prefs.preset;
      pad.querySelector('em').textContent=id==='-'?'×':show?id:'';
    }
    document.querySelectorAll('[data-voice]').forEach(b=>{
      const id=b.dataset.voice;
      b.disabled=id!=='-'&&!sounds[id][current];
      b.setAttribute('aria-pressed',String(id===voice));
      if(id==='D')b.title=b.disabled?'D 提供平板开关、分类切换、悬停和按键确认':'这项用轻触面板';
    });
    document.querySelectorAll('[data-preset]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.preset===prefs.preset)));
    $('resetMix').disabled=!Object.keys(mix()).length;
    $('over').setAttribute('aria-checked',String(prefs.over));
    const canCompare=comparison.every(([,key])=>selected(key)===base(key,'B'));
    $('levelCheck').hidden=!canCompare;$('mixHint').hidden=canCompare;
    if(flash&&voice!=='-'&&gain()){
      const pad=pads[current];
      pad.classList.add('hit');clearTimeout(pad.timeout);
      pad.timeout=setTimeout(()=>pad.classList.remove('hit'),110);
    }
    started=flash?performance.now():-1000;
    cancelAnimationFrame(animation);wave();
  }
  function volume(){
    $('volume').value=prefs.volume;$('volume').style.setProperty('--amt',prefs.volume+'%');
    $('percent').value=Math.round(100*gain())+'%';
    $('mute').innerHTML=icon(gain()?'volume':'silent');
    $('mute').setAttribute('aria-pressed',String(!gain()));
    $('mute').setAttribute('aria-label',$('mute').title=gain()?'静音':'取消静音');
    if(bus)bus.gain.setTargetAtTime(gain(),ctx.currentTime,.008);
  }
  function trigger(key,rate=1,offsetDb=0){
    if(!keys.includes(key))return;
    current=key;
    currentZone=typeof offsetDb==='string'?offsetDb:0;
    if(selected(key)!=='-')play(key,rate,currentZone?sample(key)[currentZone]:offsetDb);
    view(true);
  }
  function stop(){
    clearTimeout(demoTimer);
    if(running)for(const src of sources)release(src);
    running=false;$('quickDemo').textContent='只听五项';$('quickDemo').setAttribute('aria-pressed','false');
    $('zoneDemo').innerHTML=icon('play')+'屏内外试听';$('zoneDemo').setAttribute('aria-pressed','false');
    $('levelDemo').innerHTML=icon('play')+'音量对比';$('levelDemo').setAttribute('aria-pressed','false');
    $('round').textContent='先原版，后调整版';
    $('demo').innerHTML=icon('play')+'连播演示';
  }
  function run(events){
    stop();unlock();running=events;
    if(events===zones){
      $('zoneDemo').innerHTML=icon('stop')+'停止试听';$('zoneDemo').setAttribute('aria-pressed','true');
    }else if(events===comparison){
      $('levelDemo').innerHTML=icon('stop')+'停止对比';$('levelDemo').setAttribute('aria-pressed','true');
    }else if(events===quick){
      $('quickDemo').textContent='停止试听';$('quickDemo').setAttribute('aria-pressed','true');
    }else $('demo').innerHTML=icon('stop')+'停止演示';
    let i=0;const start=performance.now(),duration=events===zones?4600:events===comparison?4400:events===quick?2500:6700;
    function next(){
      if(i===events.length){stop();return}
      if(events===comparison&&i===0)$('round').textContent='第一轮 · 原版';
      if(events===comparison&&i===events.length/2)$('round').textContent='第二轮 · 调整版';
      const [,key,offsetDb]=events[i++];
      if(events===zones&&i===1)$('zoneInfo').textContent='屏幕内 · 悬停、滑动、加减数值、开关选项';
      if(events===zones&&key==='boot')$('zoneInfo').textContent='屏幕外 · 打开平板、底栏按键、撤销、保存、关闭平板';
      if(key!=='hover'||prefs.over)trigger(key,1,offsetDb);
      demoTimer=setTimeout(next,Math.max(0,start+(events[i]?.[0]??duration)-performance.now()));
    }
    next();
  }
  $('demo').onclick=()=>running===demo?stop():run(demo);
  $('quickDemo').onclick=()=>running===quick?stop():run(quick);
  $('levelDemo').onclick=()=>running===comparison?stop():run(comparison);
  $('zoneDemo').onclick=()=>running===zones?stop():run(zones);
  function audition(key){if(running)stop();trigger(key)}
  for(const key of keys){
    const pad=document.createElement('button');pad.className='pad';pad.dataset.cue=key;
    pad.innerHTML=icon(key)+sounds.A[key].name+'<em></em>';
    pad.onclick=()=>audition(key);
    $('pads').append(pad);pads[key]=pad;
  }
  $('replay').onclick=()=>{if(running)stop();trigger(current,1,currentZone)};
  document.querySelectorAll('[data-preset]').forEach(b=>b.onclick=()=>{
    if(running===comparison)stop();
    prefs.preset=b.dataset.preset;remember();
    if(running)run(running);
    else trigger(prefs.preset==='D'&&!sounds.D[current]?'tab':current);
  });
  document.querySelectorAll('[data-voice]').forEach(b=>b.onclick=()=>{
    const v=b.dataset.voice;stop();
    if(v===base(current))delete mix()[current];else mix()[current]=v;
    if(v==='-')for(const src of sources)release(src);
    remember();trigger(current);
  });
  $('over').onclick=()=>{prefs.over=!prefs.over;remember();if(prefs.over)audition('hover');else view()};
  $('resetMix').onclick=()=>{prefs.mix[prefs.preset]={};remember();audition(current)};
  $('volume').oninput=()=>{prefs.volume=Number($('volume').value);prefs.muted=false;volume();remember()};
  $('volume').onchange=()=>{if(!running&&gain())trigger(current)};
  $('mute').onclick=()=>{if(!prefs.volume){prefs.volume=60;prefs.muted=false}else prefs.muted=!prefs.muted;volume();remember();if(gain()&&!running)trigger(current)};
  $('info').onclick=()=>{stop();$('credits').showModal()};
  $('copy').onclick=async()=>{
    const custom=keys.filter(k=>selected(k)!==(prefs.preset==='D'?'B':prefs.preset)).map(k=>sounds.A[k].name+' '+(selected(k)==='-'?'静音':selected(k)));
    const text=[`平板音效 · ${prefs.preset} ${profiles[prefs.preset]}`,`总音量 ${prefs.volume}%${prefs.muted?'（静音）':''}，悬停发声${prefs.over?'开启':'关闭'}`,
      (prefs.preset==='D'?'其余沿用 B　':'')+(custom.length?'单项调整　'+custom.join('、'):'全部使用基础音色')].join('\n');
    try{await navigator.clipboard.writeText(text);notice('搭配已复制，可以直接贴到对话里')}
    catch{$('selection').value=text;$('manual').showModal();$('selection').select()}
  };
  window.tunerSound={
    unlock, get hover(){return prefs.over&&!!ctx&&ctx.state==='running'&&!running},
    action(key,rate=1,zone=0){if(running)stop();trigger(key,rate,zone)}
  };
  for(const event of ['pointerdown','keydown'])window.addEventListener(event,unlock,{capture:true,once:true});
  document.addEventListener('visibilitychange',()=>{if(document.hidden)stop()});
  volume();view();$('tablet').srcdoc=bank.tablet;
})();
