<template>
  <nav class="sb" aria-label="助手会话">
    <div class="sb-head">
      <span class="sb-brand"><AssistantLogo :size="26" /><span>寻物智能体</span></span>
      <button v-if="collapsible" type="button" class="sb-icon-btn" title="收起会话列表" aria-label="收起会话列表" @click="emit('close')"><el-icon :size="16"><Fold /></el-icon></button>
    </div>
    <button type="button" class="sb-new" @click="emit('create')"><el-icon :size="15"><Plus /></el-icon><span>新对话</span></button>
    <div class="sb-label">历史会话</div>
    <p v-if="loading" class="sb-empty" role="status">正在加载会话…</p>
    <p v-else-if="!sessions.length" class="sb-empty">开始对话后，记录会保存在这里</p>
    <ul v-else class="sb-list">
      <li v-for="session in sessions" :key="session.sessionId" class="sb-item" :class="{ 'is-active': session.sessionId === activeId }">
        <input v-if="editingId === session.sessionId" :ref="setEditInput" v-model="editingTitle" class="sb-edit" maxlength="30" aria-label="会话名称" @keydown.enter.prevent="confirmRename(session)" @keydown.esc.stop="cancelRename" @blur="confirmRename(session)" />
        <template v-else>
          <button type="button" class="sb-select" :aria-current="session.sessionId === activeId ? 'true' : undefined" :title="session.title || '新对话'" @click="emit('select', session.sessionId)">
            <span class="sb-item-title">{{ session.title || '新对话' }}</span>
            <span class="sb-item-meta">{{ relativeTime(session.updateTime || session.createTime) }}<span v-if="session.messageCount != null"> · {{ session.messageCount }} 条对话</span></span>
          </button>
          <div class="sb-item-ops">
            <button type="button" class="sb-icon-btn" title="重命名" :aria-label="`重命名 ${session.title || '新对话'}`" @click="startRename(session)"><el-icon :size="13"><EditPen /></el-icon></button>
            <button type="button" class="sb-icon-btn is-danger" title="删除会话" :aria-label="`删除 ${session.title || '新对话'}`" @click="remove(session)"><el-icon :size="13"><Delete /></el-icon></button>
          </div>
        </template>
      </li>
    </ul>
  </nav>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { Delete, EditPen, Fold, Plus } from '@element-plus/icons-vue'
import AssistantLogo from './AssistantLogo.vue'
import { relativeTime } from '@/utils/notifyMeta'
defineProps({ sessions: { type: Array, default: () => [] }, activeId: { type: String, default: '' }, loading: { type: Boolean, default: false }, collapsible: { type: Boolean, default: true } })
const emit = defineEmits(['select', 'create', 'rename', 'delete', 'close'])
const editingId = ref('')
const editingTitle = ref('')
const setEditInput = input => { if (input) { input.focus(); input.select?.() } }
const startRename = session => { editingId.value = session.sessionId; editingTitle.value = session.title || '' }
const confirmRename = session => {
  if (editingId.value !== session.sessionId) return
  const title = editingTitle.value.trim()
  editingId.value = ''
  if (title && title !== session.title) emit('rename', session.sessionId, title)
}
const cancelRename = () => { editingId.value = '' }
const remove = async session => {
  try {
    await ElMessageBox.confirm(`删除「${session.title || '新对话'}」后，聊天记录将无法恢复。`, '删除会话', { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  emit('delete', session.sessionId)
}
</script>

<style scoped>
.sb { display: flex; flex-direction: column; height: 100%; min-height: 0; overflow: hidden; background: transparent; }
.sb-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 18px 16px 14px; }
.sb-brand { display: flex; align-items: center; gap: 8px; color: var(--lf-text); font-size: 14px; font-weight: 600; }
.sb-new { display: flex; align-items: center; gap: 9px; margin: 0 12px 22px; padding: 9px 11px; border: 1px solid var(--lf-border); border-radius: 9px; background: var(--lf-bg-soft); color: var(--lf-text-secondary); font: inherit; font-size: 13px; cursor: pointer; transition: border-color .18s ease-out, background-color .18s ease-out; }
.sb-new:hover { color: var(--lf-primary); border-color: rgba(37, 99, 235, .3); background: rgba(37, 99, 235, .025); }
.sb-label { padding: 0 20px 9px; font-size: 11px; color: var(--lf-text-muted); }
.sb-empty { margin: 0; padding: 6px 20px; font-size: 12px; color: var(--lf-text-muted); line-height: 1.8; }
.sb-list { list-style: none; flex: 1; min-height: 0; overflow-y: auto; margin: 0; padding: 1px 12px 16px; }
.sb-item { position: relative; display: flex; align-items: center; min-height: 64px; margin-bottom: 8px; border: 1px solid rgba(31, 35, 41, .075); border-radius: 9px; background: rgba(255, 255, 255, .75); transition: border-color .18s ease-out, background-color .18s ease-out; }
.sb-item:hover, .sb-item:focus-within { border-color: rgba(37, 99, 235, .2); background: var(--lf-bg-soft); }
.sb-item.is-active { border-color: rgba(37, 99, 235, .27); background: rgba(37, 99, 235, .065); }
.sb-select { display: flex; flex-direction: column; flex: 1; gap: 5px; min-width: 0; border: 0; border-radius: 8px; background: transparent; padding: 10px 11px; color: var(--lf-text); text-align: left; cursor: pointer; font-family: inherit; }
.sb-item-title { width: 100%; font-size: 13px; line-height: 1.5; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sb-item.is-active .sb-item-title { color: var(--lf-primary); font-weight: 500; }
.sb-item-meta { width: 100%; padding-right: 43px; font-size: 10.5px; line-height: 1.6; color: var(--lf-text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.sb-item-ops { position: absolute; right: 6px; bottom: 7px; display: flex; gap: 1px; opacity: .4; transition: opacity .18s ease-out; }
.sb-item-ops .sb-icon-btn { width: 22px; height: 22px; }
.sb-item:hover .sb-item-ops, .sb-item:focus-within .sb-item-ops { opacity: 1; }
.sb-icon-btn { display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; width: 24px; height: 26px; padding: 0; background: transparent; border: 0; border-radius: 4px; color: var(--lf-text-muted); cursor: pointer; }
.sb-icon-btn:hover { color: var(--lf-primary); background: rgba(37, 99, 235, .055); }
.sb-icon-btn.is-danger:hover { color: #b45309; background: rgba(180, 83, 9, .05); }
.sb-edit { width: calc(100% - 18px); margin: 0 9px; padding: 6px 7px; box-sizing: border-box; border: 1px solid rgba(37, 99, 235, .45); border-radius: 5px; outline: 0; background: #fff; color: var(--lf-text); font: inherit; font-size: 12.5px; }
button:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 1px; }
</style>
