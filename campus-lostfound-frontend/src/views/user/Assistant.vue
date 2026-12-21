<template>
  <div class="assistant-page" :class="{ 'has-insights': !!insight }">
    <aside v-if="!sidebarCollapsed && !isNarrow" class="ap-side">
      <SessionSidebar :sessions="sessions" :active-id="activeSessionId" :loading="sessionsLoading"
        @select="selectSession" @create="createSession" @rename="renameSession" @delete="removeSession" @close="collapseSidebar" />
    </aside>
    <el-drawer v-model="drawerVisible" direction="ltr" size="260px" :with-header="false" append-to-body class="assistant-session-drawer">
      <SessionSidebar :sessions="sessions" :active-id="activeSessionId" :loading="sessionsLoading"
        @select="selectSession" @create="createSession" @rename="renameSession" @delete="removeSession" @close="drawerVisible = false" />
    </el-drawer>
    <section class="ap-main" aria-label="寻物智能体对话区域">
      <div class="ap-toolbar">
        <button v-if="sidebarCollapsed || isNarrow" class="ap-icon" type="button" title="展开会话列表" aria-label="展开会话列表" @click="expandSidebar"><el-icon :size="17"><Expand /></el-icon></button>
        <span class="ap-active-title">{{ activeTitle }}</span>
        <span v-if="streaming" class="ap-live"><el-icon class="is-loading" :size="12"><Loading /></el-icon>处理中</span>
        <button class="ap-icon ap-new" title="开启新对话" aria-label="开启新对话" @click="createSession"><el-icon :size="16"><EditPen /></el-icon></button>
        <button v-if="messages.length" class="ap-icon" title="查看本次执行过程" aria-label="查看本次执行过程" @click="showLatestTrace"><el-icon :size="17"><Operation /></el-icon></button>
      </div>
      <div ref="listRef" class="ap-messages" @scroll="onScroll">
        <div class="ap-scroll" :class="{ 'is-empty': !messages.length }" v-loading="messagesLoading" element-loading-background="transparent">
          <div v-if="loadError" class="ap-load-error">{{ loadError }}<button @click="reload">重新加载</button></div>
          <div v-if="!messages.length && !messagesLoading" class="ap-welcome">
            <div class="ap-brand"><AssistantLogo :size="31" /><span>拾光 · 寻物智能体</span></div>
            <h2>把寻找交给我，<br />让失物早一点回家。</h2>
            <p class="ap-intro">说说你丢失或捡到的物品，也可以发一张照片。<br />我会检索线索、核对详情，陪你完成登记与后续跟进。</p>
            <div class="ap-examples" aria-label="选择一个任务开始对话">
              <span class="ap-examples-label">从一件具体的事开始</span>
              <button v-for="item in SUGGESTIONS" :key="item.title" class="ap-example" :disabled="streaming" @click="send(item.text)">
                <el-icon :size="18"><component :is="item.icon" /></el-icon>
                <span class="ap-example-text"><strong>{{ item.title }}</strong><small>{{ item.subtitle }}</small></span>
                <el-icon class="ap-example-arrow" :size="14"><ArrowRight /></el-icon>
              </button>
            </div>
            <div class="ap-capabilities"><span>线索检索</span><i /><span>图片识别</span><i /><span>协助登记</span><i /><span>进度跟踪</span></div>
          </div>
          <div v-else class="ap-list">
            <MessageItem v-for="(message,index) in messages" :key="message.key" :message="message" :busy="streaming || confirming"
              :can-regenerate="!streaming && index === lastAssistantIndex" @regenerate="onRegenerate" @ask="send"
              @inspect="inspect" @replay="(m) => inspect({kind:'replay',message:m,data:m})" @retry="(tool) => retryTool(message,tool)" @confirm="(action) => confirmAction(message,action)" />
          </div>
        </div>
      </div>
      <button v-if="showBackBottom" class="ap-bottom ap-icon" aria-label="回到最新消息" title="回到最新消息" @click="scrollToBottom(true)"><el-icon :size="16"><ArrowDown /></el-icon></button>
      <div class="ap-composer"><ChatComposer ref="composerRef" :busy="streaming" @send="send" @stop="stopStreaming" /></div>
    </section>
    <div v-if="insight" class="ap-insights"><AgentInsights :selection="liveInsight" :busy="streaming || confirming" @close="insight = null" @retry="(tool) => retryTool(insight.message,tool)" @confirm="(action) => confirmAction(insight.message,action)" /></div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, ArrowRight, EditPen, Expand, Loading, Operation, Search, Tickets, Finished } from '@element-plus/icons-vue'
import { useMediaQuery } from '@vueuse/core'
import SessionSidebar from '@/components/chat/SessionSidebar.vue'
import MessageItem from '@/components/chat/MessageItem.vue'
import ChatComposer from '@/components/chat/ChatComposer.vue'
import AssistantLogo from '@/components/chat/AssistantLogo.vue'
import AgentInsights from '@/components/chat/AgentInsights.vue'
import { useAssistantStream } from '@/composables/useAssistantStream'
import { normalizeAgentMessage } from '@/utils/agentStream'
import request from '@/api/request'
import { createChatSessionApi,deleteChatSessionApi,getAssistantMessagesApi,getChatSessionsApi,renameChatSessionApi } from '@/api/assistant'

const SUGGESTIONS = [
  {title:'帮我找找丢失的蓝牙耳机',subtitle:'关键词检索 · 语义匹配 · 核对物品详情',icon:Search,text:'我昨天在图书馆附近丢了一副白色蓝牙耳机。请先按关键词检索，再用语义匹配补充线索，并查看最相关物品的详情，帮我比较地点、时间和物品特征。'},
  {title:'我捡到了东西，帮我登记',subtitle:'补充信息 · 整理登记草稿 · 确认后提交',icon:Tickets,text:'我捡到了一个黑色钱包，想登记招领。请逐步问我还缺哪些信息，整理成完整草稿，等我确认后再提交。'},
  {title:'看看我的寻物和认领进度',subtitle:'查询本人记录 · 核对状态 · 明确下一步',icon:Finished,text:'请查询我发布的寻物信息和提交的认领申请，汇总当前状态，看看有哪些新线索，并告诉我接下来需要做什么。'}
]
const isNarrow=useMediaQuery('(max-width: 1120px)')
const sidebarCollapsed=ref(localStorage.getItem('agent-history-collapsed') === 'true')
const sessions=ref([]),sessionsLoading=ref(false),activeSessionId=ref(''),messages=ref([]),messagesLoading=ref(false),drawerVisible=ref(false),loadError=ref('')
const insight=ref(null),confirming=ref(false),composerRef=ref(null),listRef=ref(null),stickToBottom=ref(true)
const {streaming,start,stop:stopStreaming}=useAssistantStream()
const route=useRoute(),router=useRouter()
let seed=0
const messageKey=()=>`m${Date.now()}-${seed++}`
const genSessionId=()=>crypto.randomUUID()
const activeTitle=computed(()=>sessions.value.find(s=>s.sessionId===activeSessionId.value)?.title || '新对话')
const lastAssistantIndex=computed(()=>messages.value.findLastIndex(m=>m.role==='assistant'))
const showBackBottom=computed(()=>!stickToBottom.value && messages.value.length>1)
const liveInsight=computed(()=>{
  if (!insight.value) return null
  const s=insight.value
  if(s.kind==='tool')return {...s,data:s.message?.tools?.find(t=>t.id===s.data.id)||s.data}
  if(s.kind==='action')return {...s,data:s.message?.action||s.data}
  return s
})
const collapseSidebar=()=>{sidebarCollapsed.value=true;localStorage.setItem('agent-history-collapsed','true')}
const expandSidebar=()=>{if(isNarrow.value)drawerVisible.value=true;else {sidebarCollapsed.value=false;localStorage.setItem('agent-history-collapsed','false')}}
const inspect=(selection)=>{insight.value=selection;if(!isNarrow.value)collapseSidebar()}
const showLatestTrace=()=>{const m=messages.value[lastAssistantIndex.value];if(m)inspect({kind:'replay',message:m,data:m})}
const loadSessions=async()=>{
  sessionsLoading.value=true
  try{const res=await getChatSessionsApi();if(!res.success)throw new Error(res.message);sessions.value=res.data||[]}
  catch(e){loadError.value=e.message||'会话列表加载失败，请重试'}finally{sessionsLoading.value=false}
}
const loadMessages=async(sessionId)=>{
  messagesLoading.value=true;loadError.value=''
  try{const res=await getAssistantMessagesApi(sessionId);if(!res.success)throw new Error(res.message);if(activeSessionId.value===sessionId)messages.value=(res.data||[]).map(item=>({...normalizeAgentMessage(item),key:messageKey()}))}
  catch(e){loadError.value=e.message||'聊天记录加载失败，请重试'}finally{messagesLoading.value=false;scrollToBottom(true)}
}
const selectSession=(sessionId)=>{if(sessionId===activeSessionId.value){drawerVisible.value=false;return}stopStreaming();insight.value=null;activeSessionId.value=sessionId;drawerVisible.value=false;router.replace({query:{session:sessionId}});loadMessages(sessionId)}
const createSession=async()=>{
  stopStreaming();const sessionId=genSessionId()
  try{const res=await createChatSessionApi(sessionId);if(!res.success)throw new Error(res.message);sessions.value.unshift(res.data);activeSessionId.value=sessionId;messages.value=[];insight.value=null;drawerVisible.value=false;router.replace({query:{session:sessionId}});composerRef.value?.focus()}
  catch(e){ElMessage.error(e.message||'新对话创建失败，请重试')}
}
const renameSession=async(sessionId,title)=>{try{const res=await renameChatSessionApi(sessionId,title);if(!res.success)throw new Error(res.message);const s=sessions.value.find(s=>s.sessionId===sessionId);if(s)s.title=title}catch(e){ElMessage.error(e.message||'会话重命名失败，请重试')}}
const removeSession=async(sessionId)=>{try{const res=await deleteChatSessionApi(sessionId);if(!res.success)throw new Error(res.message);sessions.value=sessions.value.filter(s=>s.sessionId!==sessionId);if(activeSessionId.value===sessionId){stopStreaming();activeSessionId.value='';messages.value=[];insight.value=null;router.replace({query:{}})}}catch(e){ElMessage.error(e.message||'会话删除失败，请重试')}}
const send=(text,options={})=>{
  if(typeof options!=='object')options={}
  const content=String(text||'').trim()
  if((!content && !options.images?.length) || streaming.value)return
  let sessionId=activeSessionId.value
  if(!sessionId){sessionId=genSessionId();activeSessionId.value=sessionId;sessions.value.unshift({sessionId,title:content.slice(0,20)||'图片识别与寻物',messageCount:0});router.replace({query:{session:sessionId}})}
  if(!options.regenerate && !options.retryMessageId)messages.value.push({key:messageKey(),role:'user',content,images:options.images||[]})
  const reply=start(sessionId,content,{...options,onSettled:()=>{loadSessions();scrollToBottom()}})
  reply.key=messageKey();messages.value.push(reply);scrollToBottom(true)
}
const onRegenerate=(message)=>{
  if(streaming.value)return
  const index=message ? messages.value.indexOf(message) : messages.value.length
  const user=messages.value.slice(0,index<0?messages.value.length:index).findLast(m=>m.role==='user')
  if(user)send(user.content||'请根据图片重新分析并寻找线索',{regenerate:!message || index===lastAssistantIndex.value,images:user.images||[]})
}
const retryTool=(message,tool)=>{
  if(streaming.value || !message || tool.status!=='failed')return
  send(message.task || '请重试刚才失败的步骤，继续完成当前任务',{regenerate:true,retryMessageId:message.id||message.messageId,retryToolId:tool.id})
}
const confirmAction=async(message,action)=>{
  if(confirming.value || streaming.value || action.status==='confirmed')return
  confirming.value=true
  try{const res=await request.post(`/assistant/actions/${message.id||message.messageId}/${action.id}`);if(!res.success)throw new Error(res.message);message.action=res.data;ElMessage.success(action.type==='register'?'登记已提交，可在我的发布中查看':'操作已确认并完成')}
  catch(e){ElMessage.error(e.message||'操作提交失败，请稍后重试')}finally{confirming.value=false}
}
const onScroll=()=>{const el=listRef.value;if(el)stickToBottom.value=el.scrollHeight-el.scrollTop-el.clientHeight<90}
const scrollToBottom=(force=false)=>nextTick(()=>{const el=listRef.value;if(el&&(force||stickToBottom.value))el.scrollTop=el.scrollHeight})
watch(()=>{const m=messages.value.at(-1);return `${messages.value.length}|${m?.content?.length}|${m?.reasoning?.length}|${m?.tools?.length}|${m?.plan?.map(s=>s.status).join()}`},()=>scrollToBottom())
const reload=()=>{loadSessions();if(activeSessionId.value)loadMessages(activeSessionId.value)}
onMounted(async()=>{await loadSessions();const target=String(route.query.session||'');if(target&&sessions.value.some(s=>s.sessionId===target)){activeSessionId.value=target;await loadMessages(target)}if(!isNarrow.value)composerRef.value?.focus();const q=String(route.query.q||'').trim();if(q){router.replace({query:{...route.query,q:undefined}});send(q)}})
</script>

<style scoped>
.assistant-page{display:flex;height:100%;min-height:0;position:relative;overflow:hidden;background:var(--lf-bg);color:var(--lf-text)}
.ap-side{width:222px;flex-shrink:0;border-right:1px solid var(--lf-border-light)}
.ap-main{display:flex;flex:1;min-width:0;min-height:0;flex-direction:column;position:relative}
.ap-toolbar{height:47px;display:flex;align-items:center;gap:8px;padding:0 20px;flex-shrink:0}
.ap-active-title{font-size:12px;color:var(--lf-text-muted);overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.ap-new{margin-left:auto}.ap-icon{display:inline-flex;align-items:center;justify-content:center;width:30px;height:30px;border:0;border-radius:8px;background:transparent;color:var(--lf-text-muted);cursor:pointer;transition:background .18s ease-out,color .18s ease-out}
.ap-icon:hover{background:rgba(31,35,41,.045);color:var(--lf-primary)}button:focus-visible{outline:1px solid var(--lf-primary);outline-offset:3px}
.ap-live{display:flex;align-items:center;gap:5px;color:var(--lf-primary);font-size:11px;margin-left:4px}
.ap-messages{flex:1;min-height:0;overflow-y:auto;overscroll-behavior:contain;scrollbar-gutter:stable}
.ap-scroll{max-width:850px;padding:22px 40px 32px;margin:0 auto;min-height:100%}.ap-scroll.is-empty{display:flex;align-items:center;max-width:800px;padding-top:8px;padding-bottom:30px}
.ap-list{display:flex;flex-direction:column;gap:34px}.ap-welcome{width:100%;max-width:600px;margin:0 auto}.ap-brand{display:flex;align-items:center;gap:9px;color:var(--lf-text-secondary);font-size:13px;margin-bottom:25px}
.ap-welcome h2{font-size:32px;font-weight:600;line-height:1.5;letter-spacing:-.8px;margin:0 0 14px;color:var(--lf-text)}.ap-intro{font-size:14px;line-height:1.85;color:var(--lf-text-muted);margin-bottom:31px}
.ap-examples{display:flex;flex-direction:column;gap:0;max-width:535px}.ap-examples-label{font-size:11px;letter-spacing:.08em;color:var(--lf-text-muted);margin-bottom:7px}
.ap-example{width:100%;display:flex;align-items:center;gap:13px;padding:13px 7px;text-align:left;border:0;border-radius:8px;background:transparent;color:var(--lf-text-secondary);font:inherit;cursor:pointer;transition:background .18s ease-out}
.ap-example:hover{background:rgba(31,35,41,.035)}.ap-example>.el-icon{color:var(--lf-primary);opacity:.8}.ap-example-text{flex:1;min-width:0;display:flex;flex-direction:column;gap:3px}.ap-example-text strong{font-size:13px;font-weight:500;color:var(--lf-text)}.ap-example-text small{font-size:11.5px;color:var(--lf-text-muted)}.ap-example-arrow{opacity:0;transition:opacity .18s ease-out}.ap-example:hover .ap-example-arrow,.ap-example:focus-visible .ap-example-arrow{opacity:.8}
.ap-capabilities{display:flex;align-items:center;gap:11px;margin-top:27px;font-size:11px;color:var(--lf-text-muted)}.ap-capabilities i{height:3px;width:3px;background:currentColor;opacity:.45;border-radius:50%}
.ap-composer{flex-shrink:0;width:100%;padding:4px 36px 15px}.ap-composer :deep(.composer){max-width:770px;margin:0 auto}.ap-bottom{position:absolute;right:30px;bottom:155px;background:var(--lf-bg-soft);border:1px solid var(--lf-border-light)}
.ap-insights{width:350px;flex-shrink:0;min-height:0;animation:insight-enter .18s ease-out}.ap-load-error{display:flex;gap:12px;color:#a85b38;font-size:12px;padding:15px 0}.ap-load-error button{background:none;border:0;color:var(--lf-primary);cursor:pointer}
@keyframes insight-enter{from{opacity:0}to{opacity:1}}
@container user-content (max-width:1000px){.ap-scroll{padding:18px 26px 28px}.ap-composer{padding:4px 22px 13px}.ap-side{width:205px}.ap-insights{width:320px}.ap-welcome h2{font-size:29px}}
@container user-content (max-width:780px){.ap-insights{position:absolute;inset:0 0 0 auto;width:min(360px,95%);z-index:8}.ap-scroll{padding:15px 20px 28px}.ap-composer{padding:3px 17px 12px}.ap-toolbar{padding:0 15px}.ap-welcome h2{font-size:27px}.ap-brand{margin-bottom:21px}.ap-capabilities{gap:8px}.ap-intro{font-size:13px}.ap-example-text small{font-size:11px}}
@media(prefers-reduced-motion:reduce){.ap-insights{animation:none}}
</style>
<style>.assistant-session-drawer .el-drawer__body{padding:0}</style>
