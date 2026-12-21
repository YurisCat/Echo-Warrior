// Full snapshots contain only editable settings. Null keeps each hero's inheritance explicit.
const portable=settings.filter(f=>!f.reserved);
const fileFormat='echo-warrior.tablet-preview';
const fileVersion=byKey.pvpStyle?2:1;
function snapshot(state){
  return {format:fileFormat,version:fileVersion,settings:Object.fromEntries(portable.map(f=>[f.key,state[f.key]]))};
}
function parseSnapshot(raw){
  let data;
  try{data=JSON.parse(raw.replace(/^\uFEFF/,''))}
  catch{throw Error('文件内容不是有效的 JSON。')}
  if(data?.format!==fileFormat)throw Error('请选择由回声调谐器预览导出的 JSON 文件。');
  if(data.version!==1&&data.version!==fileVersion)throw Error('配置版本不兼容。请使用当前预览导出的文件。');
  const values=data.settings;
  if(!values||typeof values!=='object'||Array.isArray(values))throw Error('缺少配置内容。');
  if(data.version===1&&fileVersion===2){
    if(typeof values.protectOthers!=='boolean'||Object.hasOwn(values,'pvpStyle'))throw Error('旧版英灵保护设置无效。');
    values.pvpStyle=values.protectOthers?'brief':'conflict';
    delete values.protectOthers;
  }
  const result={};
  for(const f of portable){
    if(!Object.hasOwn(values,f.key))throw Error(`配置不完整，缺少「${fieldLabel(f)}」。`);
    const v=values[f.key];
    if(!(f.hero&&v===null)&&!valid(f,v))throw Error(`「${fieldLabel(f)}」的值无效。`);
    result[f.key]=v;
  }
  if(Object.keys(values).length!==portable.length)throw Error('文件含有未知或暂未开放的设置。');
  return result;
}
function exportConfig(){
  if(readOnly())return;
  const n=dirtyFields().length;
  modal('导出配置',`<p>包含全部六类设置及每名英灵的独立值。</p>
    <button id="exportSaved" class="mode">${svg('Export')}已生效配置<span>${role?'服务器':'单人存档'} · JSON</span></button>
    ${n?`<button id="exportDraft" class="mode">${svg('Export')}当前草稿<span>含 ${n} 项未保存改动</span></button>`:''}
    <p>下载文件不会保存或应用改动。</p>`,true);
  function download(state,kind){
    const file=new Blob([JSON.stringify(snapshot(state),null,2)+'\n'],{type:'application/json'});
    const link=document.createElement('a');
    link.href=URL.createObjectURL(file);
    link.download=`echo-tablet-${role?'server':'local'}-${kind}.json`;
    document.body.append(link);link.click();link.remove();
    setTimeout(()=>URL.revokeObjectURL(link.href),30000);
    dismiss();
  }
  $('exportSaved').onclick=()=>download(saved,'saved');
  if(n)$('exportDraft').onclick=()=>download(draft,'draft');
}
function showImport(name,values){
  const next={...draft,...values};
  const changes=portable.filter(f=>!same(draft[f.key],next[f.key]));
  if(!changes.length){toast('文件与当前草稿相同');return}
  const note=dirtyFields().length?'将替换当前草稿，可整批撤销。':'载入草稿后可整批撤销。';
  modal(`导入配置 · ${changes.length} 项差异`,`<div class="file-info" id="fileName"></div>
    <p>${role?'服务器':'单人存档'}预览 · ${note}<br>点击「保存更改」后才生效。</p>
    <div class="summary import-list" tabindex="0">${diffRows(changes,draft,next)}</div>
    <div class="dialog-actions"><button data-cancel>取消</button><button class="primary" id="applyImport">载入草稿</button></div>`,true);
  $('fileName').textContent=name;
  $('applyImport').onclick=()=>{
    commit(values);dismiss();render();toast('已载入草稿，可撤销');
  };
}
const picker=$('filePicker');
$('exportConfig').onclick=exportConfig;
$('importConfig').onclick=()=>{
  if(!readOnly()){picker.value='';picker.click()}
};
picker.onchange=async()=>{
  const file=picker.files[0];
  if(!file||readOnly())return;
  modal('导入配置','<p id="reading">正在读取文件…</p>');
  const reading=$('reading');
  try{
    if(file.size>256*1024)throw Error('文件超过 256 KB，请检查所选文件。');
    const raw=await file.text();
    if(!reading.isConnected)return;
    const values=parseSnapshot(raw);
    dismiss();showImport(file.name,values);
  }catch(e){
    if(!reading.isConnected)return;
    modal('未导入配置',`<p class="file-issue"></p><p>草稿和生效值均已保留。</p>
      <div class="dialog-actions"><button data-cancel>取消</button><button id="retryImport" class="primary">重新选择</button></div>`);
    $('dialog').querySelector('.file-issue').textContent=e instanceof DOMException?'文件读取失败。':e.message;
    $('retryImport').onclick=()=>{dismiss();$('importConfig').click()};
  }
};
