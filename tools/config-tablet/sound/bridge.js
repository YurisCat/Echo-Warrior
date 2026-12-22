// This adapter runs only in the listening page's copy of the interactive tablet.
(() => {
  'use strict';
  const audio=parent.tunerSound;
  const style=document.createElement('style');
  style.textContent=`
    html,body,body:has(#device:not([hidden])){min-width:0!important;width:100%;height:100%;overflow:hidden;background:transparent}
    #preview-tools,#scene{display:none!important}
    .case{filter:none}#item{zoom:2;background:#111922e8;border:1px solid #485267;padding:10px 24px}
    #tip{z-index:20}#item small{font-size:7px}
  `;
  document.head.append(style);
  const fit=()=>{
    scaleChoice=Math.min(innerWidth/416,innerHeight/232);
    setZoom();
  };
  window.addEventListener('resize',fit);fit();
  let hovered=null,action='';
  const play=(key,rate=1)=>audio.action(key,rate,
    action==='footer'&&key==='push'?'footer':action==='row'&&key==='undo'?'row':0);
  for(const event of ['pointerdown','keydown'])window.addEventListener(event,audio.unlock,true);
  // The tablet's hover handler has already resolved tipTarget on this event.
  // Use one logical owner per control. Re-rendering a row under a still cursor
  // must not sound like entering it again, even if the DOM nodes were replaced.
  document.addEventListener('pointermove',e=>{
    if(e.pointerType!=='mouse'||e.buttons||gesture)return;
    // Physical controls still show their hints, but only make sound on use.
    if(e.target.closest('footer,#item')){hovered=null;return}
    // Use the actual interactive hit areas. A setting's icon and unused label
    // space are silent; only its highlighted name owns the label contact.
    const target=$('veil').hidden
      ? e.target.closest('#screen button:not(.name),.range,.digits input,#rail:not(.fixed),#find')||tipTarget
      : e.target.closest('#dialog button');
    const row=target?.closest('.line');
    let owner=target;
    if(row){
      const part=target===row?'label':target.matches('.value,input')?'value':
        target.matches('.code')?'code':target.dataset.cycle??target.classList[0];
      owner=`${row.dataset.key}/${part}`;
    }else if(target?.matches('#individual,#shared'))owner='scope';
    if(owner===hovered)return;
    hovered=owner;
    if(!target||target.matches(':disabled,[aria-disabled="true"]')||!audio.hover)return;
    play('hover');
  });
  document.addEventListener('pointerout',e=>{
    if(!e.relatedTarget&&e.target.isConnected)hovered=null;
  });
  document.addEventListener('focusin',e=>{
    if(e.target.matches('.digits input,#query'))play('push');
  });

  // React to actual changes so a clamped button, an unchanged value, or the
  // click consumed by the input guard never produces a spurious tick.
  const commitDraft=commit;
  commit=function(patch,remember){
    const old=draft;
    commitDraft(patch,remember);
    if(old===draft)return;
    if(action==='undo'||action==='row'){play('undo');return}
    if(action==='import'){play('push');return}
    const key=Object.keys(patch)[0], f=settings.find(item=>item.key===key);
    if(!f)return;
    if(f.kind==='toggle'){play(draft[key]?'on':'off');return}
    if(f.kind==='choice'){play('tab');return}
    const from=valueOfField(f,old),to=valueOfField(f);
    if(gesture?.owner.matches('.range,.value')){
      const time=performance.now(),hi=topOf(f);
      const before=clamp(ratio(f,from),0,1),after=clamp(ratio(f,to),0,1);
      const crossed=split(f)&&from!==f.initial&&(from-f.initial)*(to-f.initial)<=0;
      const edge=(to===hi||to===f.min)&&from!==to;
      if((crossed||edge)&&time-(gesture.snapTime??-1000)>150){
        gesture.snapTime=gesture.tickTime=time;
        play('snap',edge?.92:1);
      }else if(time-(gesture.tickTime??-1000)>=76&&
          (Math.round(before*16)!==Math.round(after*16)||gesture.owner.matches('.value'))){
        gesture.tickTime=time;play('tick',.9+.2*after);
      }
      return;
    }
    if(document.activeElement.matches('.digits input')){play('push');return}
    const now=performance.now();
    if(gesture&&now-(gesture.stepTime??-1000)<80)return;
    if(gesture)gesture.stepTime=now;
    play(to>from?'up':'down');
  };
  const changePage=goto, changeHero=selectHero, show=modal, message=toast;
  goto=function(page){
    const changed=page!==current||query;
    changePage(page);
    if(changed)play('tab');
  };
  selectHero=function(hero){
    const previous=activeHero;changeHero(hero);
    if(previous!==hero)play('tab');
  };
  modal=function(title,body,wide){
    show(title,body,wide);
    play($('dialog').querySelector('.file-issue')?'deny':'push');
  };
  toast=function(msg){
    message(msg);
    if(msg.startsWith('请填')||msg.includes('限制了存储')||msg.includes('未授权'))play('deny');
    else if(msg.includes('已在本浏览器保存'))play('save');
    else if(msg.includes('已撤销'))play('undo');
    else if(msg.includes('管理员')||msg.includes('待保存的改动'))play('push');
  };
  function track(e){
    const target=e.target;
    action=(e.type==='contextmenu'||target.closest('.single'))?'row':
           target.closest('#some,#everything')?'undo':target.closest('#applyImport')?'import':
           target.closest('footer button')?'footer':'';
    setTimeout(()=>action='',0);
    if(e.type!=='click')return;
    if(target.closest('#dismiss,[data-cancel],#discard'))play('push');
    else if(target.closest('#exportDraft,#exportSaved'))play('push');
    else if(target.closest('#importConfig'))play('push');
    else if(readOnly()&&target.closest('[data-choice]'))play('deny');
  }
  document.addEventListener('click',track,true);
  document.addEventListener('contextmenu',track,true);
  document.addEventListener('pointerdown',e=>{
    if(readOnly()&&e.target.closest('.stepper,.track-box,.toggle,[data-cycle],#save,#reset,#importConfig,#exportConfig'))play('deny');
  });
  new MutationObserver(()=>play(device.hidden?'halt':'boot')).observe(device,{attributes:true,attributeFilter:['hidden']});
})();
