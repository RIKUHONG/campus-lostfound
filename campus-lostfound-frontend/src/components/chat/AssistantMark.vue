<template>
  <div ref="rootRef" class="md-render" v-html="html" @click="onCodeCopy" />
</template>

<script setup>
/**
 * 助手回复 markdown 渲染（html: false + DOMPurify 清洗，原始 HTML 一律按文本处理）
 * 代码块复制按钮由 markdown.js 的 fence 渲染器输出，此处做事件委托（流式重渲染不绑定丢失）
 */
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { renderMarkdown } from '@/utils/markdown'
import { copyText } from '@/utils/clipboard'

const props = defineProps({
  source: { type: String, default: '' }
})

const rootRef = ref(null)

const html = computed(() => renderMarkdown(props.source))

const onCodeCopy = async (event) => {
  const button = event.target.closest('.md-code-copy')
  if (!button) return
  const code = button.closest('.md-code')?.querySelector('code')?.innerText ?? ''
  if (!code) return
  if (await copyText(code)) {
    button.textContent = '已复制'
    setTimeout(() => {
      button.textContent = '复制'
    }, 1600)
  } else {
    ElMessage.error('复制失败，请手动选择代码复制')
  }
}
</script>

<style>
/* markdown 正文样式（v-html 内容无 scoped 属性，全局命名空间 .md-render 控制） */
.md-render {
  font-size: 14.5px;
  line-height: 1.7;
  color: var(--lf-text);
  word-break: break-word;
}

.md-render > :last-child {
  margin-bottom: 0;
}

.md-render p {
  margin: 0 0 8px;
}

.md-render h1, .md-render h2, .md-render h3, .md-render h4 {
  margin: 14px 0 8px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--lf-text);
}

.md-render h1 { font-size: 17px; }
.md-render h2 { font-size: 16px; }
.md-render h3 { font-size: 15px; }
.md-render h4 { font-size: 14.5px; }

.md-render > h1:first-child,
.md-render > h2:first-child,
.md-render > h3:first-child {
  margin-top: 0;
}

.md-render ul, .md-render ol {
  margin: 2px 0 8px;
  padding-left: 20px;
}

.md-render li {
  margin: 2px 0;
}

.md-render a {
  color: var(--lf-primary);
  text-decoration: none;
  border-bottom: 1px solid rgba(37, 99, 235, 0.25);
}

.md-render a:hover {
  border-bottom-color: var(--lf-primary);
}

.md-render blockquote {
  margin: 6px 0 8px;
  padding: 2px 0 2px 12px;
  border-left: 2px solid var(--lf-border);
  color: var(--lf-text-muted);
}

.md-render hr {
  border: none;
  border-top: 1px solid var(--lf-border-light);
  margin: 12px 0;
}

.md-render strong {
  font-weight: 600;
  color: var(--lf-text);
}

.md-render table {
  border-collapse: collapse;
  margin: 6px 0 10px;
  font-size: 13px;
  max-width: 100%;
  display: block;
  overflow-x: auto;
}

.md-render th, .md-render td {
  border: 1px solid var(--lf-border-light);
  padding: 5px 10px;
  text-align: left;
  line-height: 1.6;
}

.md-render th {
  background: var(--lf-bg-soft);
  font-weight: 500;
  color: var(--lf-text-secondary);
  white-space: nowrap;
}

.md-render :not(pre) > code {
  background: var(--lf-bg);
  border: 1px solid var(--lf-border-light);
  border-radius: 4px;
  padding: 1px 5px;
  font-size: 12.5px;
  font-family: 'JetBrains Mono', Consolas, 'Courier New', monospace;
  color: var(--lf-text-secondary);
}

/* 代码块：语言标签 + 复制按钮（默认 40% 透明度 hover 淡入） */
.md-render .md-code {
  margin: 8px 0 10px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: #fff;
  overflow: hidden;
}

.md-render .md-code-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 3px 6px 3px 12px;
  background: var(--lf-bg-soft);
  border-bottom: 1px solid var(--lf-border-light);
}

.md-render .md-code-lang {
  font-size: 11px;
  letter-spacing: 0.04em;
  color: var(--lf-text-muted);
  text-transform: uppercase;
}

.md-render .md-code-copy {
  border: none;
  background: transparent;
  font-size: 12px;
  color: var(--lf-text-secondary);
  opacity: 0.4;
  padding: 2px 7px;
  border-radius: 4px;
  cursor: pointer;
  transition: opacity var(--lf-transition), color var(--lf-transition);
}

.md-render .md-code:hover .md-code-copy,
.md-render .md-code-copy:hover {
  opacity: 1;
}

.md-render .md-code-copy:hover {
  color: var(--lf-primary);
}

.md-render .md-code pre {
  margin: 0;
  padding: 10px 12px;
  overflow-x: auto;
}

.md-render .md-code code,
.md-render .md-code pre {
  background: transparent;
  font-family: 'JetBrains Mono', Consolas, 'Courier New', monospace;
  font-size: 12.5px;
  line-height: 1.65;
}
</style>
