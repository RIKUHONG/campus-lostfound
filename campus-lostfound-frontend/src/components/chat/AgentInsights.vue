<template>
  <aside class="agent-insights" aria-labelledby="insights-title">
    <div class="insights-head"><div><span class="insights-eyebrow">{{ sectionLabel }}</span><h2 id="insights-title">{{ title }}</h2></div><button type="button" class="insights-close" aria-label="关闭详情" title="关闭详情" @click="emit('close')"><el-icon :size="17"><Close /></el-icon></button></div>
    <div v-if="selection" class="insights-scroll">
      <template v-if="kind === 'tool'">
        <dl class="insights-meta"><dt>执行状态</dt><dd :class="`is-${data.status}`">{{ statusLabel(data.status) }}</dd><template v-if="Number.isFinite(data.durationMs)"><dt>实际耗时</dt><dd>{{ (data.durationMs / 1000).toFixed(2) }} 秒</dd></template></dl>
        <section v-if="data.input != null" class="insights-section"><h3>输入参数</h3><StructuredValue :value="data.input" /></section>
        <section v-if="data.result != null" class="insights-section"><h3>执行结果</h3><StructuredValue :value="data.result" /></section>
        <div v-if="data.status === 'running'" class="insights-state"><el-icon :size="14" class="is-loading"><Loading /></el-icon><span>工具正在执行，结果会在完成后显示</span></div>
        <div v-if="data.error || data.status === 'failed'" class="insights-error"><p>{{ errorText(data.error) || '工具执行失败，请重试' }}</p><button type="button" class="insights-retry" :disabled="busy" @click="emit('retry', data)"><el-icon :size="13"><RefreshRight /></el-icon>重试此步骤</button></div>
        <p v-if="data.status === 'stopped'" class="insights-note">此步骤已停止，已产生的结果保留在上方。</p>
      </template>

      <template v-else-if="kind === 'source'">
        <p v-if="data.summary || data.description" class="insights-summary">{{ data.summary || data.description }}</p>
        <AssistantMark v-if="data.content" :source="String(data.content)" />
        <section v-if="sourceDetails && Object.keys(sourceDetails).length" class="insights-section"><h3>来源信息</h3><StructuredValue :value="sourceDetails" /></section>
        <a v-if="sourceUrl" class="insights-link" :href="sourceUrl" target="_blank" rel="noopener noreferrer">打开原始来源<el-icon :size="13"><TopRight /></el-icon></a>
      </template>

      <template v-else-if="kind === 'action'">
        <p v-if="data.description" class="insights-summary">{{ data.description }}</p>
        <section v-if="data.fields" class="insights-section"><h3>确认内容</h3><StructuredValue :value="data.fields" /></section>
        <p v-if="['completed', 'confirmed'].includes(data.status)" class="insights-note">此操作已完成</p>
        <button v-else type="button" class="insights-confirm" :disabled="busy || data.status === 'running'" @click="emit('confirm', data)">{{ data.buttonLabel || '确认并继续' }}<el-icon :size="13"><ArrowRight /></el-icon></button>
        <a v-if="sourceUrl" class="insights-link" :href="sourceUrl" target="_blank" rel="noopener noreferrer">查看相关页面<el-icon :size="13"><TopRight /></el-icon></a>
      </template>

      <template v-else>
        <p v-if="message.stopped" class="insights-note">执行已停止。以下为本次实际执行的步骤和结果。</p>
        <dl v-if="traceMetrics.length" class="insights-meta"><template v-for="[label, value] in traceMetrics" :key="label"><dt>{{ label }}</dt><dd>{{ value }}</dd></template></dl>
        <section v-if="message.plan?.length" class="insights-section"><h3>处理计划</h3><ol class="insights-plan"><li v-for="step in message.plan" :key="step.id"><el-icon :size="15" :class="{ 'is-loading': step.status === 'running' }"><Loading v-if="step.status === 'running'" /><CircleCheck v-else-if="step.status === 'completed'" /><CircleClose v-else-if="step.status === 'failed'" /><VideoPause v-else-if="step.status === 'stopped'" /><Remove v-else /></el-icon><span>{{ step.title }}</span><small>{{ statusLabel(step.status) }}</small></li></ol></section>
        <section v-if="message.reasoning" class="insights-section"><details class="trace-details"><summary>思考过程</summary><p class="insights-reasoning">{{ message.reasoning }}</p></details></section>
        <section v-if="message.tools?.length" class="insights-section"><h3>工具与结果</h3><details v-for="tool in message.tools" :key="tool.id" class="trace-details" :open="tool.status === 'failed' || tool.status === 'running'"><summary><span>{{ tool.label || tool.name }}</span><small :class="`is-${tool.status}`">{{ statusLabel(tool.status) }}</small><small v-if="Number.isFinite(tool.durationMs)">{{ (tool.durationMs / 1000).toFixed(1) }}s</small></summary><div class="trace-tool-body"><h4 v-if="tool.input != null">输入</h4><StructuredValue v-if="tool.input != null" :value="tool.input" /><h4 v-if="tool.result != null">结果</h4><StructuredValue v-if="tool.result != null" :value="tool.result" /><div v-if="tool.error || tool.status === 'failed'" class="insights-error"><p>{{ errorText(tool.error) || '执行失败' }}</p><button type="button" class="insights-retry" :disabled="busy" @click="emit('retry', tool)"><el-icon :size="12"><RefreshRight /></el-icon>重试</button></div></div></details></section>
        <section v-if="message.sources?.length" class="insights-section"><h3>使用的来源</h3><ol class="insights-source-list"><li v-for="(source, index) in message.sources" :key="source.id || index"><span>{{ source.title || `来源 ${index + 1}` }}</span><a v-if="safeUrl(source.url)" :href="safeUrl(source.url)" target="_blank" rel="noopener noreferrer" :aria-label="`打开 ${source.title || '来源'}`"><el-icon :size="13"><TopRight /></el-icon></a><p v-if="source.summary">{{ source.summary }}</p></li></ol></section>
        <section v-if="message.content" class="insights-section"><h3>最终结果</h3><AssistantMark :source="message.content" /></section>
        <section v-if="message.action" class="insights-section"><h3>{{ message.action.title || '后续操作' }}</h3><StructuredValue :value="message.action.fields || message.action.description" /></section>
        <p v-if="message.error" class="insights-error">{{ message.error }}</p>
      </template>
    </div>
    <p v-else class="insights-empty">选择工具调用或来源，查看实际执行信息</p>
  </aside>
</template>

<script setup>
import { computed, defineComponent, h } from 'vue'
import { ArrowRight, CircleCheck, CircleClose, Close, Loading, RefreshRight, Remove, TopRight, VideoPause } from '@element-plus/icons-vue'
import AssistantMark from './AssistantMark.vue'
import { formatImageUrl } from '@/utils/url'

const props = defineProps({ selection: { type: Object, default: null }, busy: { type: Boolean, default: false } })
const emit = defineEmits(['close', 'retry', 'confirm'])
const kind = computed(() => props.selection?.kind || '')
const data = computed(() => props.selection?.data || {})
const message = computed(() => props.selection?.message || (['replay', 'trace'].includes(kind.value) ? data.value : {}))
const sectionLabel = computed(() => ({ tool: '工具详情', source: '来源详情', action: '操作详情' }[kind.value] || '执行回放'))
const title = computed(() => kind.value === 'tool' ? data.value.label || data.value.name || '工具调用' : kind.value === 'source' ? data.value.title || '回答来源' : kind.value === 'action' ? data.value.title || '待确认操作' : '本次执行过程')
const statusLabel = status => ({ pending: '待处理', running: '进行中', completed: '已完成', confirmed: '已确认', failed: '失败', stopped: '已停止' }[status] || '待处理')
const safeUrl = value => {
  if (typeof value !== 'string' || !value.trim() || (!/^https?:\/\//i.test(value) && !value.startsWith('/'))) return ''
  try { const url = new URL(value, typeof window === 'undefined' ? 'http://localhost' : window.location.origin); return ['http:', 'https:'].includes(url.protocol) ? url.href : '' } catch { return '' }
}
const sourceUrl = computed(() => safeUrl(data.value.url))
const errorText = error => typeof error === 'string' ? error : error?.message || error?.reason || ''
const sourceDetails = computed(() => {
  const visible = new Set(['categoryName', 'locationName', 'locationDetail', 'time', 'pickupTime', 'lostTime', 'statusLabel', 'score', 'source', 'coverImage'])
  return Object.fromEntries(Object.entries(data.value).filter(([key, value]) => visible.has(key) && value != null && value !== '').map(([key,value]) => [key,key==='source' ? ({user:'师生拾获',staff:'招领处代管'}[value] || value) : value]))
})
const traceMetrics = computed(() => {
  const metrics = message.value.metrics || {}
  return [Number.isFinite(metrics.durationMs) ? ['实际耗时', `${(metrics.durationMs / 1000).toFixed(2)} 秒`] : null, Number.isFinite(metrics.steps) ? ['执行步骤', metrics.steps] : null, Number.isFinite(metrics.toolCalls) ? ['工具调用', `${metrics.toolCalls} 次`] : null, Number.isFinite(metrics.tokens) ? ['使用 Token', metrics.tokens] : null].filter(Boolean)
})
const FIELD_LABELS = { id: '编号', no: '记录编号', title: '标题', name: '名称', description: '描述', summary: '摘要', type: '类型', source: '来源', status: '状态', statusLabel: '当前状态', query: '检索内容', keyword: '关键词', keywords: '关键词', category: '物品类别', categoryId: '类别编号', categoryName: '物品类别', location: '地点', locationId: '地点编号', locationName: '地点', time: '时间', foundTime: '拾获时间', lostTime: '丢失时间', createTime: '发布时间', updateTime: '更新时间', items: '条目', results: '检索结果', matches: '匹配结果', total: '总数', count: '数量', score: '匹配分数', confidence: '置信度', reason: '原因', reasons: '依据', explanation: '说明', content: '内容', answer: '答复', url: '原始链接', image: '图片', imageUrl: '图片', imageUrls: '图片', images: '图片', imageCount: '图片数量', features: '物品特征', attributes: '物品属性', color: '颜色', brand: '品牌', model: '型号', material: '材质', contact: '联系方式', contactInfo: '联系方式', itemId: '物品编号', itemTitle: '物品名称', guide: '办事指南', guides: '办事指南', found: '招领物品', lost: '寻物信息', message: '说明', success: '执行成功', limit: '条数上限', page: '页码', pageSize: '每页条数', filters: '筛选条件', matchedCount: '命中数量' }
const EXTRA_LABELS = { stepId:'所属步骤', imageIndex:'图片序号', pickupTime:'拾获时间', locationDetail:'地点补充', coverImage:'物品照片', dimensions:'向量维度', indexedCount:'已检索记录', corpusScope:'检索范围', availableCount:'可用记录', truncated:'范围受限', textTruncatedCount:'索引文本截断条数', similarityThreshold:'相似度阈值', scoreType:'分数类型', score:'余弦相似度', pageNum:'页码', page:'页码', pages:'总页数', records:'记录', claims:'我的认领申请', scopeNote:'查询范围', recordsUrl:'发布记录入口', claimsUrl:'认领中心入口', result:'执行结果', durationMs:'耗时（毫秒）' }
const labelFor = key => EXTRA_LABELS[key] || FIELD_LABELS[key] || key
const StructuredValue = defineComponent({
  name: 'StructuredValue',
  props: { value: { default: null }, field: { type: String, default: '' } },
  setup(componentProps) {
    const renderValue = (value, field = '', depth = 0) => {
      if (value === null || value === undefined || value === '') return h('span', { class: 'insight-empty-value' }, '暂无内容')
      if (depth > 7) return h('span', String(value))
      if (Array.isArray(value)) return value.length ? h('ol', { class: 'insight-values-list' }, value.map((item, index) => h('li', { key: index }, [renderValue(item, field, depth + 1)]))) : h('span', { class: 'insight-empty-value' }, '暂无结果')
      if (typeof value === 'object') return h('dl', { class: 'insight-values' }, Object.entries(value).flatMap(([key, item]) => [h('dt', { key: `${key}-label` }, labelFor(key)), h('dd', { key }, [renderValue(item, key, depth + 1)])]))
      if (typeof value === 'boolean') return h('span', value ? '是' : '否')
      if (typeof value === 'string' && /image|photo|cover/i.test(field) && safeUrl(value)) return h('img', { src: formatImageUrl(value), alt: '物品图片', class: 'insight-result-image', loading: 'lazy' })
      if (typeof value === 'string' && safeUrl(value)) return h('a', { href: safeUrl(value), target: '_blank', rel: 'noopener noreferrer', class: 'insights-link' }, field === 'url' ? '打开原始链接 ↗' : value)
      return h('span', { class: 'insight-value-text' }, String(value))
    }
    return () => renderValue(componentProps.value, componentProps.field)
  }
})
</script>

<style scoped>
.agent-insights { display: flex; flex-direction: column; min-width: 0; height: 100%; background: var(--lf-bg); border-left: 1px solid var(--lf-border); color: var(--lf-text); }
.insights-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-shrink: 0; padding: 22px 22px 19px; }
.insights-eyebrow { color: var(--lf-text-muted); font-size: 11px; }
.insights-head h2 { margin: 6px 0 0; font-size: 15px; font-weight: 600; line-height: 1.6; overflow-wrap: anywhere; }
.insights-close { display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; width: 26px; height: 26px; padding: 0; background: transparent; border: 0; border-radius: 4px; color: var(--lf-text-muted); cursor: pointer; }
.insights-close:hover { background: rgba(31, 35, 41, .04); color: var(--lf-text); }
.insights-scroll { flex: 1; min-height: 0; padding: 0 22px 28px; overflow-y: auto; overflow-x: hidden; }
.insights-meta { display: grid; grid-template-columns: auto 1fr; gap: 8px 18px; margin: 0 0 22px; font-size: 12px; line-height: 1.6; }
.insights-meta dt { color: var(--lf-text-muted); }
.insights-meta dd { margin: 0; color: var(--lf-text-secondary); font-variant-numeric: tabular-nums; }
.insights-section { margin: 22px 0 0; }
.insights-section:first-child { margin-top: 0; }
.insights-section h3 { margin: 0 0 11px; font-size: 12px; font-weight: 600; color: var(--lf-text-secondary); }
.insights-summary, .insights-note { font-size: 12.5px; line-height: 1.85; color: var(--lf-text-secondary); margin: 0 0 14px; white-space: pre-wrap; overflow-wrap: anywhere; }
.insights-note { color: var(--lf-text-muted); font-size: 12px; }
.insights-state { display: flex; align-items: center; gap: 7px; font-size: 12px; color: var(--lf-text-muted); margin-top: 20px; }
.insights-error { margin-top: 18px; font-size: 12px; line-height: 1.8; color: #b45309; overflow-wrap: anywhere; }
.insights-error p { margin: 0 0 7px; white-space: pre-wrap; }
.insights-retry { display: inline-flex; align-items: center; gap: 5px; border: 0; padding: 3px 0; background: transparent; color: var(--lf-primary); font-family: inherit; font-size: 12px; cursor: pointer; }
.insights-retry:disabled, .insights-confirm:disabled { opacity: .45; cursor: not-allowed; }
.insights-confirm { display: inline-flex; align-items: center; gap: 8px; margin: 22px 0 12px; border: 0; border-radius: 5px; background: var(--lf-primary); color: #fff; font: inherit; font-size: 12px; padding: 8px 12px; cursor: pointer; }
.insights-link, :deep(.insights-link) { display: inline-flex; align-items: center; gap: 5px; color: var(--lf-primary); text-decoration: none; font-size: 12px; line-height: 1.7; overflow-wrap: anywhere; }
a.insights-link { margin-top: 17px; }
.insights-link:hover, :deep(.insights-link:hover) { text-decoration: underline; }
.insights-empty { padding: 0 22px; color: var(--lf-text-muted); font-size: 12px; line-height: 1.8; }
.insights-plan { list-style: none; margin: 0; padding: 0; }
.insights-plan li { display: flex; align-items: flex-start; gap: 7px; font-size: 12px; line-height: 1.8; margin: 7px 0; color: var(--lf-text-secondary); }
.insights-plan .el-icon { margin-top: 3px; color: var(--lf-text-muted); flex-shrink: 0; }
.insights-plan small { font-size: 10.5px; color: var(--lf-text-muted); white-space: nowrap; }
.trace-details { margin: 9px 0; color: var(--lf-text-secondary); font-size: 12px; }
.trace-details summary { cursor: pointer; min-height: 30px; line-height: 30px; }
.trace-details summary small { margin-left: 7px; font-size: 10.5px; color: var(--lf-text-muted); }
.trace-tool-body { padding: 4px 0 10px 13px; }
.trace-tool-body h4 { margin: 12px 0 7px; color: var(--lf-text-muted); font-size: 11px; font-weight: 500; }
.insights-reasoning { font-size: 11.5px; line-height: 1.9; color: var(--lf-text-muted); white-space: pre-wrap; overflow-wrap: anywhere; }
.insights-source-list { list-style: none; padding: 0; margin: 0; }
.insights-source-list li { font-size: 12px; line-height: 1.8; margin: 0 0 13px; color: var(--lf-text-secondary); }
.insights-source-list a { color: var(--lf-primary); display: inline-flex; margin-left: 7px; }
.insights-source-list p { margin: 3px 0 0; font-size: 11.5px; color: var(--lf-text-muted); }
.is-running { color: var(--lf-primary) !important; }
.is-failed { color: #b45309 !important; }
:deep(.insight-values) { display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 8px 14px; margin: 0; font-size: 12px; line-height: 1.8; }
:deep(.insight-values > dt) { margin: 0; max-width: 100px; color: var(--lf-text-muted); overflow-wrap: anywhere; }
:deep(.insight-values > dd) { margin: 0; min-width: 0; color: var(--lf-text-secondary); overflow-wrap: anywhere; }
:deep(.insight-values-list) { list-style: none; padding: 0; margin: 0; font-size: 12px; line-height: 1.8; }
:deep(.insight-values-list > li) { padding: 0 0 14px; }
:deep(.insight-values-list > li:last-child) { padding-bottom: 0; }
:deep(.insight-empty-value) { font-size: 12px; color: var(--lf-text-muted); }
:deep(.insight-value-text) { white-space: pre-wrap; overflow-wrap: anywhere; font-size: 12px; line-height: 1.8; }
:deep(.insight-result-image) { display: block; width: min(100%, 170px); max-height: 160px; object-fit: cover; border-radius: 5px; }
:deep(.md-render) { font-size: 12.5px; line-height: 1.85; }
button:focus-visible, summary:focus-visible, a:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 3px; }
@media (max-width: 600px) { .insights-head { padding: 18px 18px 16px; } .insights-scroll { padding: 0 18px 25px; } }
</style>
