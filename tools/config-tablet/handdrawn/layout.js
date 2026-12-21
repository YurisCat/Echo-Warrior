// Keep the archived prototypes intact. The live tablet takes its copy from the game.
function configureHanddrawn(groups){
  groups[2].right=groups[2].right.filter(f=>f.key!=='equipmentGrowth');
  const rules=groups[3].left;
  const old=rules.findIndex(f=>f.key==='protectOthers');
  if(old<0)throw Error('Missing PvP setting slot');
  rules[old]={key:'pvpStyle',name:tunerText['field.pvpStyle'],
    source:OPTION,kind:'choice',initial:'brief',values:['cooperation','brief','conflict'],
    options:[0,1,2].map(i=>tunerText['option.pvpStyle.'+i]),
    details:[0,1,2].map(i=>tunerText['pvp.'+i]),
    summaries:['不攻击玩家或英灵','固定 5 秒 · 可致死','最后一次主动攻击后 10 秒']};
  groups.forEach((group,index)=>{
    group.icon=`category_${index}`;
    for(const f of [...group.left,...group.right]){
      f.icon='field_'+f.key;
      f.text=tunerText['hint.'+f.key]??f.text;
      f.pinyin=[tunerPinyin['page.'+index],tunerPinyin['field.'+f.key],
        ...(f.options||[]).map((_,i)=>tunerPinyin[`option.${f.key}.${i}`])].join(' ');
    }
  });
}

let lastHero='';
window.tabletLayout={
  travel:74, sliderStart:7.5, rowStep:25, fullRail:true, valueOnly:true,
  copy:tunerText,
  matches(f,query){
    const term=query.replace(/[\s']/g,'').replaceAll('ü','v').replaceAll('lue','lve');
    return !!term&&f.pinyin.includes(term);
  },
  confirmations:new WeakMap(),
  bindEditor(input,confirm){this.confirmations.set(input,confirm)},
  endGesture(a){if(a.edited)refresh()},
  role:1, storage:'echo.handdrawn',
  setup(){
    $('bonuses').textContent=tunerText.bonuses;
    for(const [id,key] of Object.entries({individual:'toIndividual',shared:'toShared',close:'close',importConfig:'import',
      exportConfig:'export',undo:'undo',reset:'reset',save:'save',status:'status'}))$(id).dataset.hint=tunerText[key];
    // Consume the entire outside gesture, including synthesized clicks and right-click resets.
    let confirming=false;
    document.addEventListener('pointerdown',e=>{
      confirming=false;
      const editor=list.querySelector('.digits input:not([hidden])');
      if(!editor||editor.parentElement.contains(e.target))return;
      confirming=true;
      e.preventDefault();e.stopImmediatePropagation();
      this.confirmations.get(editor)?.();
    },true);
    for(const type of ['click','auxclick','contextmenu'])document.addEventListener(type,e=>{
      if(confirming&&(type==='contextmenu'||e.detail>0)){
        e.preventDefault();e.stopImmediatePropagation();
      }
    },true);
    document.fonts.ready.then(()=>{
      for(const row of list.querySelectorAll('.line:has(.value)'))this.measure(row);
    });
    const compare=()=>{
      if(!$('veil').hidden||device.hidden||gesture)return;
      hideTip();
      const on=$('artwork').hidden;
      $('toast').hidden=true;
      $('artwork').hidden=!on;
      $('screen').inert=on;
      $('screen').style.visibility=on?'hidden':'';
      $('compare').setAttribute('aria-pressed',String(on));
      $('compare').textContent=on?'返回预览':'对照原稿';
      $('help').disabled=on;
    };
    $('compare').onclick=$('artwork').onclick=compare;
    document.addEventListener('keydown',e=>{
      if($('artwork').hidden)return;
      if(e.key==='Escape'){e.preventDefault();compare()}
      e.stopPropagation();
    },true);
    new MutationObserver(()=>{
      $('compare').disabled=device.hidden||!$('veil').hidden;
      $('help').disabled=$('compare').disabled||!$('artwork').hidden;
    }).observe(device,{attributes:true,subtree:true,attributeFilter:['hidden']});
  },
  individual(){selectHero(lastHero||relics[0])},
  tipTarget(e){
    const label=e.target.closest('.line .name span');
    if(label){
      this.pointer={x:e.clientX,y:e.clientY};
      return label.closest('.line');
    }
    return e.target.closest('[data-hint],#bonuses');
  },
  positionTip(el,tip){
    if(el.id==='role'){
      const tablet=device.getBoundingClientRect(),s=tablet.width/416;
      tip.style.maxWidth='223px';
      const w=tip.getBoundingClientRect().width;
      tip.style.left=(tablet.left+272.5*s-w/2)/tipZoom()+'px';
      tip.style.top=(tablet.top+37*s)/tipZoom()+'px';
      return true;
    }
    const footer=el.closest('footer');
    if(!footer&&!el.matches('.line'))return false;
    const tablet=device.getBoundingClientRect(),s=tablet.width/416;
    const b=el.getBoundingClientRect(),left=tablet.left+12*s,right=tablet.left+405*s;
    const top=tablet.top+13*s,bottom=tablet.top+196*s;
    tip.style.maxWidth='223px';
    let {width:w,height:h}=tip.getBoundingClientRect(),x,y;
    if(footer){
      x=b.left+(b.width-w)/2;y=bottom-h;
    }else{
      const label=el.querySelector('.name span').getBoundingClientRect();
      x=this.pointer.x+9*s;
      if(label.bottom+2*s+h<=bottom)y=Math.max(label.bottom+2*s,this.pointer.y+10*s);
      else if(label.top-2*s-h>=top)y=Math.min(label.top-2*s-h,this.pointer.y-h-8*s);
      else{
        tip.style.maxWidth=Math.min(172,(right-label.right)/tipZoom()-2)+'px';
        ({width:w,height:h}=tip.getBoundingClientRect());x=right-w;y=this.pointer.y-h/2;
      }
    }
    tip.style.left=clamp(x,left,right-w)/tipZoom()+'px';
    tip.style.top=clamp(y,top,bottom-h)/tipZoom()+'px';
    return true;
  },
  tip(f){
    const key=f.base||f.key;
    const base=tunerText['hint.'+key]||f.text;
    if(key==='weaponSpeedInheritance')return base+'\n'+tunerText.speedExample.replace('%s',(valueOfField(f)/2).toFixed(2));
    if(!f.details)return base;
    const i=choiceIndex(f,valueOfField(f));
    if(key==='pvpStyle')return base+'\n'+f.details[i];
    return base+'\n'+tunerText['aoe.'+i]+(i===1?'\n'+tunerText.risk:'');
  },
  chooseRole(){
    requestLeave(()=>{
      role=readOnly()?1:2;
      saved=load();draft={...saved};undoStack=[];render();
      toast(readOnly()?'未授权 · 只能查看配置':'管理员 · 可以修改配置');
    });
  },
  refresh(dirty){
    if(activeHero)lastHero=activeHero;
    $('portraits').hidden=!activeHero;
    $('shared').hidden=!activeHero;
    $('individual').hidden=!!activeHero;
    $('role').dataset.hint=readOnly()?tunerText.roleDenied:tunerText.roleAdmin;
    $('role').setAttribute('aria-label',$('role').dataset.hint.split('\n')[0]+'，点击切换权限视角');
    $('role').classList.toggle('locked',readOnly());
    $('status').textContent=readOnly()?'仅可查看':dirty.length?`查看 ${dirty.length} 项改动`:'暂无改动';
    $('status').disabled=!dirty.length||readOnly();
    $('status').dataset.hint=tunerText.status;
    $('save').dataset.hint=tunerText.save;
    for(const row of list.querySelectorAll('.line')){
      const f=scoped(byKey[row.dataset.key]);
      const reset=row.querySelector('.single');
      const dragging=gesture?.el===row&&gesture.edited&&gesture.owner.matches('.value,.range');
      if(dragging){
        row.classList.add('changed');
        nav.children[f.group].classList.add('modified');
      }
      reset.hidden=f.reserved||(!dragging&&same(draft[f.key],initial(f)))||readOnly();
      reset.dataset.hint=f.hero?tunerText.inherit:tunerText.resetOne;
    }
  },
  measure(row){
    const sideSpace=((row.classList.contains('extended')?72:36)-row.querySelector('.value').offsetWidth)/2;
    row.style.setProperty('--gap',`${Math.max(1,sideSpace)}px`);
  },
  number(row,f,n,pretty,outside){
    // Preserve the artist's 36 px bezel at normal sizes. The input can borrow space from the track.
    row.classList.toggle('extended',outside);
    const value=row.querySelector('.value');
    const width=[...pretty].reduce((sum,c)=>sum+(c==='.'?2:/[0-9×]/.test(c)?6:c==='%'?5:9),0);
    value.textContent=!outside&&width>32?String(n):pretty;
    this.measure(row);
  },
  choice(f,v,off){
    const i=choiceIndex(f,v);
    const letter=f.key==='weaponAreaEffectMode'?'ABC'[i]:String(i+1);
    return `<div class="options">
      <button class="choice" aria-haspopup="dialog">${text(f,v)}</button>
      <button data-cycle="-1" aria-label="上一项 · ${f.name}" ${off}></button>
      <button class="choice code" aria-label="选择${f.name} · ${text(f,v)}" aria-haspopup="dialog">${letter}</button>
      <button data-cycle="1" aria-label="下一项 · ${f.name}" ${off}></button></div>`;
  },
  wireChoice(row,f){
    row.querySelectorAll('[data-cycle]').forEach(button=>button.onclick=e=>{
      if(readOnly()||f.reserved)return;
      const i=(choiceIndex(f,draft[f.key])+Number(button.dataset.cycle)+f.options.length)%f.options.length;
      commit({[f.key]:f.values?.[i]??i});
      render();
      if(!e.detail)list.querySelector(`[data-key="${f.key}"] [data-cycle="${button.dataset.cycle}"]`).focus({preventScroll:true});
    });
  },
  help(){
    modal('手绘预览',`<p>这是离线试用版，保存只影响此浏览器。点击顶栏身份可切换管理员和未授权视角。</p>`+
      [['单独调整','点击右上角人像，再选一件遗物'],['恢复跟随','点击该行回转箭头或右键该行'],
       ['数值','拖动滑条或数字，点击数字直接输入'],['精细调节','按住 Shift 拖动或点击加减'],
       ['选项','点左右箭头切换，点名称查看全部'],['导入和导出','左下角向下和向上的箭头'],
       ['搜索、撤销、保存','/　·　Ctrl + Z　·　Ctrl + S']].map(([k,v])=>`<div class="summary-row">${k}<span>${v}</span></div>`).join('')+
      `<p>搜索框和改动入口暂用文字与细线试排。点击「对照原稿」查看保存时的可见图层。</p>`,true);
  }
};
