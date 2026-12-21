<template>
  <article class="mi" :class="isUser ? 'is-user' : 'is-bot'">
    <span v-if="isUser" class="mi-avatar is-user-avatar" aria-hidden="true">{{ userInitial }}</span>
    <span v-else class="mi-avatar is-bot-avatar" aria-hidden="true"><AssistantLogo :size="25" /></span>
    <div class="mi-body">
      <template v-if="isUser">
        <div v-if="message.images?.length" class="mi-images">
          <el-image v-for="(url, index) in message.images" :key="`${url}-${index}`" :src="formatImageUrl(url)" :preview-src-list="message.images.map(formatImageUrl)" :initial-index="index" fit="cover" hide-on-click-modal preview-teleported class="mi-image" :alt="`附件图片 ${index + 1}`" />
        </div>
        <div v-if="message.content" class="mi-bubble">{{ message.content }}</div>
      </template>
      <template v-else>
        <span v-if="message.streaming && !message.plan?.length && !message.reasoning && !message.content" class="mi-waiting"><el-icon class="is-loading" :size="14"><Loading /></el-icon>正在理解任务与制定计划</span>
        <AgentPlan v-if="message.plan?.length" :steps="message.plan" />
        <div v-if="message.reasoning" class="mi-reasoning">
          <button type="button" class="mi-process-toggle" :aria-expanded="reasoningOpen" @click="reasoningOverride = !reasoningOpen">
            <el-icon :size="14"><ArrowDown v-if="reasoningOpen" /><ArrowRight v-else /></el-icon>
            <span>思考过程</span><span v-if="message.streaming && !message.content" class="mi-process-status">思考中</span>
          </button>
          <p v-if="reasoningOpen" class="mi-reasoning-text">{{ message.reasoning }}</p>
        </div>
        <div v-if="message.tools?.length" class="mi-tools" aria-label="工具执行过程">
          <button v-if="hiddenToolsCount" type="button" class="mi-process-toggle mi-history-toggle" :aria-expanded="showAllTools" @click="showAllTools = !showAllTools">
            <el-icon :size="13"><ArrowDown v-if="showAllTools" /><ArrowRight v-else /></el-icon>{{ showAllTools ? '收起已完成步骤' : `查看 ${hiddenToolsCount} 个已完成步骤` }}
          </button>
          <AgentToolRow v-for="tool in visibleTools" :key="tool.id" :tool="tool" :busy="busy" @inspect="emit('inspect', { kind: 'tool', data: tool, message })" @retry="emit('retry', tool)" />
        </div>
        <AssistantMark v-if="message.content" class="mi-answer" :source="message.content" />
        <div v-if="message.sources?.length" class="mi-sources" aria-label="回答来源">
          <span class="mi-sources-label">来源</span>
          <button v-for="(source, index) in message.sources" :key="source.id || index" type="button" class="mi-source" @click="emit('inspect', { kind: 'source', data: source, message })">
            <el-icon :size="13"><Document v-if="source.type === 'guide' || source.type === 'document'" /><Link v-else /></el-icon><span>{{ source.title || `来源 ${index + 1}` }}</span>
          </button>
        </div>
        <div v-if="message.action" class="mi-action">
          <span class="mi-action-label">{{ actionLabel }}</span>
          <p class="mi-action-title">{{ message.action.title || '确认下一步操作' }}</p>
          <p v-if="message.action.description" class="mi-action-description">{{ message.action.description }}</p>
          <dl v-if="actionFields.length" class="mi-action-fields"><template v-for="[key, value] in actionFields" :key="key"><dt>{{ fieldLabel(key) }}</dt><dd>{{ displayValue(value) }}</dd></template></dl>
          <div class="mi-action-footer">
            <span v-if="actionCompleted" class="mi-action-done"><el-icon :size="14"><CircleCheck /></el-icon>已完成</span>
            <button v-else type="button" class="mi-action-confirm" :disabled="busy || message.streaming || message.action.status === 'running'" @click="emit('confirm', message.action)">{{ message.action.status === 'running' ? '正在处理' : message.action.buttonLabel || '确认并继续' }}<el-icon :size="13"><ArrowRight /></el-icon></button>
            <button type="button" class="mi-text-button" @click="emit('inspect', { kind: 'action', data: message.action, message })">查看详情</button>
          </div>
        </div>
        <div v-if="message.error" class="mi-error" role="alert"><el-icon :size="14"><WarningFilled /></el-icon><span>{{ message.error }}</span><button type="button" class="mi-text-button" :disabled="busy" @click="emit('regenerate', message)">重试<el-icon :size="12"><RefreshRight /></el-icon></button></div>
        <p v-else-if="message.stopped && !message.streaming" class="mi-stopped">已停止，已完成的步骤与结果已保留</p>
        <p v-else-if="message.status === 'partial' && !message.streaming" class="mi-stopped">本轮已结束，仍有待处理步骤，可补充信息后继续。</p>
      </template>
      <div v-if="!message.streaming" class="mi-ops" :class="{ 'is-self-end': isUser }">
        <span v-if="timeText" class="mi-time">{{ timeText }}</span><span v-if="!isUser && metricsText" class="mi-time">{{ metricsText }}</span>
        <button v-if="message.content" type="button" class="mi-op" title="复制内容" aria-label="复制内容" @click="copyMessage"><el-icon :size="14"><CopyDocument /></el-icon></button>
        <button v-if="!isUser && canRegenerate && !message.error" type="button" class="mi-op" title="重新生成" aria-label="重新生成" :disabled="busy" @click="emit('regenerate', message)"><el-icon :size="14"><RefreshRight /></el-icon></button>
        <button v-if="!isUser && hasTrace" type="button" class="mi-op mi-replay" title="回放执行过程" aria-label="回放执行过程" @click="emit('replay', message)"><el-icon :size="14"><Clock /></el-icon><span>执行过程</span></button>
      </div>
      <div v-if="!isUser && message.followups?.length && !message.streaming && !message.error" class="mi-followups"><button v-for="question in message.followups" :key="question" type="button" class="mi-followup" :disabled="busy" @click="emit('ask', question)">{{ question }}<el-icon :size="12"><ArrowRight /></el-icon></button></div>
    </div>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowDown, ArrowRight, CircleCheck, Clock, CopyDocument, Document, Link, Loading, RefreshRight, WarningFilled } from '@element-plus/icons-vue'
import AssistantLogo from './AssistantLogo.vue'
import AssistantMark from './AssistantMark.vue'
import AgentPlan from './AgentPlan.vue'
import AgentToolRow from './AgentToolRow.vue'
import { copyText } from '@/utils/clipboard'
import { formatImageUrl } from '@/utils/url'
import { useUserStore } from '@/stores/user'

const props = defineProps({ message: { type: Object, required: true }, canRegenerate: { type: Boolean, default: false }, busy: { type: Boolean, default: false } })
const emit = defineEmits(['regenerate', 'ask', 'inspect', 'retry', 'confirm', 'replay'])
const userStore = useUserStore()
const isUser = computed(() => props.message.role === 'user')
const userInitial = computed(() => (userStore.user?.nickname || userStore.user?.username || '我').slice(0, 1))
const reasoningOverride = ref(null)
const reasoningOpen = computed(() => reasoningOverride.value ?? (props.message.streaming && !props.message.content))
const showAllTools = ref(false)
const hiddenTools = computed(() => { const complete = (props.message.tools || []).filter(tool => tool.status === 'completed'); return complete.length > 3 ? complete.slice(0, -2) : [] })
const hiddenToolsCount = computed(() => hiddenTools.value.length)
const visibleTools = computed(() => showAllTools.value ? props.message.tools || [] : (props.message.tools || []).filter(tool => !hiddenTools.value.includes(tool)))
const hasTrace = computed(() => props.message.runId || props.message.tools?.length || props.message.plan?.length)
const actionCompleted = computed(() => ['completed', 'confirmed'].includes(props.message.action?.status))
const actionLabel = computed(() => actionCompleted.value ? '操作已完成' : ({ register: '待确认登记', close_record: '待确认状态变更', draft: '待确认草稿', publish: '待确认发布', claim: '认领确认', handover: '交接确认' }[props.message.action?.type] || '待确认操作'))
const actionFields = computed(() => ['title','categoryName','locationName','locationDetail','time','description','reason'].map(key=>[key,props.message.action?.fields?.[key]]).filter(([,value])=>value !== null && value !== undefined && value !== ''))
const fieldLabel = key => ({ title: '标题', description: '描述', categoryName: '物品类别', category: '物品类别', location: '地点', locationName: '地点', locationDetail: '地点补充', reason:'原因', contact: '联系方式', time: '时间', lostTime: '丢失时间', foundTime: '拾获时间', itemTitle: '物品', itemId: '物品编号', type: '类型' }[key] || key)
const displayValue = value => Array.isArray(value) ? value.map(displayValue).join('、') : typeof value === 'object' && value !== null ? Object.entries(value).map(([key, item]) => `${fieldLabel(key)}：${displayValue(item)}`).join('；') : String(value)
const timeText = computed(() => props.message.createTime ? String(props.message.createTime).replace('T', ' ').slice(11, 16) : '')
const metricsText = computed(() => {
  const metrics = props.message.metrics || {}
  return [
    Number.isFinite(metrics.durationMs) ? `${(metrics.durationMs / 1000).toFixed(1)} 秒` : '',
    Number.isFinite(metrics.steps) && metrics.steps > 0 ? `${metrics.steps} 个步骤` : '',
    Number.isFinite(metrics.toolCalls) ? `${metrics.toolCalls} 次工具调用` : '',
    Number.isFinite(metrics.tokens) && metrics.tokens > 0 ? `${metrics.tokens} Token` : ''
  ].filter(Boolean).join(' · ')
})
const copyMessage = async () => { if (await copyText(props.message.content)) ElMessage.success('已复制'); else ElMessage.error('复制失败，请手动选择内容复制') }
</script>

<style scoped>
.mi { display: flex; gap: 12px; align-items: flex-start; }
.mi-avatar { width: 30px; height: 30px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; margin-top: 1px; overflow: hidden; }
.is-user-avatar { border-radius: 50%; background: var(--lf-primary-light); color: white; font-size: 13px; }
.mi-body { flex: 1; min-width: 0; display: flex; flex-direction: column; align-items: flex-start; gap: 10px; }
.is-user { flex-direction: row-reverse; }
.is-user .mi-body { align-items: flex-end; gap: 6px; }
.mi-bubble { max-width: 86%; padding: 10px 14px; border-radius: 9px; background: rgba(37, 99, 235, .07); color: var(--lf-text); font-size: 14.5px; line-height: 1.7; white-space: pre-wrap; overflow-wrap: anywhere; }
.mi-images { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; max-width: 100%; }
.mi-image { width: 116px; height: 116px; border-radius: 8px; }
.mi-answer, .mi-tools, .mi-reasoning { width: 100%; min-width: 0; }
.mi-process-toggle { display: inline-flex; align-items: center; gap: 6px; min-height: 26px; padding: 0; background: transparent; border: 0; font-family: inherit; font-size: 12px; color: var(--lf-text-muted); cursor: pointer; text-align: left; }
.mi-process-toggle:hover { color: var(--lf-text-secondary); }
.mi-process-status { margin-left: 4px; font-size: 11px; color: var(--lf-text-muted); }
.mi-reasoning-text { margin: 4px 0 0 20px; max-height: 220px; overflow-y: auto; white-space: pre-wrap; overflow-wrap: anywhere; font-size: 12px; line-height: 1.8; color: var(--lf-text-muted); }
.mi-history-toggle { min-height: 28px; font-size: 11.5px; }
.mi-sources { display: flex; align-items: center; flex-wrap: nowrap; gap: 5px; max-width: 100%; overflow-x: auto; overflow-y: hidden; padding-bottom: 3px; margin-top: 1px; scrollbar-width: thin; }
.mi-sources-label { flex-shrink: 0; margin-right: 3px; color: var(--lf-text-muted); font-size: 11px; }
.mi-source { display: inline-flex; align-items: center; flex-shrink: 0; gap: 4px; max-width: 220px; min-height: 25px; padding: 2px 7px; border: 0; border-radius: 5px; color: var(--lf-text-secondary); background: rgba(31, 35, 41, .045); cursor: pointer; font-family: inherit; font-size: 11px; }
.mi-source span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mi-source:hover { color: var(--lf-primary); background: rgba(37, 99, 235, .07); }
.mi-action { width: min(100%, 520px); box-sizing: border-box; border: 1px solid var(--lf-border); border-radius: 8px; padding: 15px 16px; margin-top: 2px; background: #fff; }
.mi-action-label { color: var(--lf-text-muted); font-size: 11px; }
.mi-action-title { margin: 5px 0 0; font-size: 14px; font-weight: 600; color: var(--lf-text); }
.mi-action-description { margin: 6px 0 0; font-size: 12.5px; line-height: 1.7; color: var(--lf-text-secondary); }
.mi-action-fields { display: grid; grid-template-columns: minmax(65px, auto) 1fr; gap: 6px 15px; margin: 12px 0; font-size: 12px; line-height: 1.7; }
.mi-action-fields dt { color: var(--lf-text-muted); }
.mi-action-fields dd { margin: 0; color: var(--lf-text-secondary); overflow-wrap: anywhere; }
.mi-action-footer { display: flex; align-items: center; gap: 12px; margin-top: 13px; }
.mi-action-confirm { border: 0; border-radius: 5px; background: var(--lf-primary); color: #fff; display: inline-flex; align-items: center; gap: 7px; padding: 7px 11px; font: inherit; font-size: 12px; cursor: pointer; }
.mi-action-confirm:hover:not(:disabled) { background: #1d4ed8; }
.mi-action-done { display: inline-flex; align-items: center; gap: 5px; color: var(--lf-text-secondary); font-size: 12px; }
.mi-waiting { display: flex; gap: 7px; align-items: center; font-size: 12px; color: var(--lf-text-muted); min-height: 28px; }
.mi-action-confirm:disabled, .mi-op:disabled, .mi-text-button:disabled, .mi-followup:disabled { opacity: .45; cursor: not-allowed; }
.mi-text-button { display: inline-flex; align-items: center; gap: 4px; border: 0; background: transparent; color: var(--lf-primary); font: inherit; font-size: 12px; cursor: pointer; padding: 2px 0; }
.mi-text-button:hover:not(:disabled) { text-decoration: underline; }
.mi-error { display: flex; align-items: baseline; flex-wrap: wrap; gap: 7px; font-size: 12.5px; line-height: 1.7; color: #b45309; }
.mi-error > .el-icon { align-self: center; flex-shrink: 0; }
.mi-error > span { overflow-wrap: anywhere; }
.mi-stopped { margin: 0; font-size: 12px; color: var(--lf-text-muted); }
.mi-ops { display: flex; align-items: center; flex-wrap: wrap; gap: 4px; opacity: .4; transition: opacity .15s; min-height: 24px; }
.mi:hover .mi-ops, .mi:focus-within .mi-ops { opacity: 1; }
.mi-time { color: var(--lf-text-muted); font-size: 11px; margin-right: 5px; }
.mi-op { display: inline-flex; align-items: center; justify-content: center; gap: 4px; min-width: 25px; height: 25px; border: 0; border-radius: 4px; padding: 0 5px; color: var(--lf-text-muted); background: transparent; cursor: pointer; font: inherit; font-size: 11px; }
.mi-op:hover:not(:disabled) { color: var(--lf-primary); background: rgba(37, 99, 235, .05); }
.mi-followups { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; }
.mi-followup { display: inline-flex; align-items: center; gap: 6px; text-align: left; border: 1px solid var(--lf-border); border-radius: 6px; padding: 5px 9px; background: transparent; color: var(--lf-text-secondary); font-family: inherit; font-size: 12px; line-height: 1.6; cursor: pointer; }
.mi-followup:hover:not(:disabled) { color: var(--lf-primary); border-color: rgba(37, 99, 235, .3); background: rgba(37, 99, 235, .025); }
button:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 3px; }
@media (max-width: 600px) { .mi { gap: 8px; } .mi-avatar { width: 25px; } .mi-bubble { max-width: 95%; } .mi-image { width: 88px; height: 88px; } .mi-action { padding: 12px; } .mi-source { max-width: 175px; } }
</style>
