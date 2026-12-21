import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js/lib/common'
import 'highlight.js/styles/github.css'
import DOMPurify from 'dompurify'
import markdownKatex from '@traptitech/markdown-it-katex'
import 'katex/dist/katex.min.css'

const escapeHtml = (str) => str
  .replace(/&/g, '&amp;')
  .replace(/</g, '&lt;')
  .replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;')

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  highlight(code, lang) {
    const language = (lang || '').trim().toLowerCase()
    if (language && hljs.getLanguage(language)) {
      try {
        return hljs.highlight(code, { language, ignoreIllegals: true }).value
      } catch (e) {
        // 高亮失败降级为转义文本
      }
    }
    return escapeHtml(code)
  }
})
md.use(markdownKatex, { throwOnError: false, errorColor: '#9f4c38', strict: 'ignore', trust: false })

// 外链统一新窗口打开并断开 opener
const renderLink =
  md.renderer.rules.link_open ||
  ((tokens, idx, options, env, self) => self.renderToken(tokens, idx, options))
md.renderer.rules.link_open = (tokens, idx, options, env, self) => {
  tokens[idx].attrSet('target', '_blank')
  tokens[idx].attrSet('rel', 'noopener noreferrer')
  return renderLink(tokens, idx, options, env, self)
}

// 代码块：包一层带语言标签与复制按钮的容器（复制由渲染组件做事件委托）
md.renderer.rules.fence = (tokens, idx) => {
  const token = tokens[idx]
  const lang = (token.info || '').trim().split(/\s+/)[0].toLowerCase()
  const highlighted = md.options.highlight(token.content, lang) || escapeHtml(token.content)
  const safeLanguage = lang.replace(/[^a-z0-9_+-]/g, '')
  const langClass = safeLanguage ? `hljs language-${safeLanguage}` : 'hljs'
  return (
    `<div class="md-code"><div class="md-code-bar"><span class="md-code-lang">${escapeHtml(lang || 'text')}</span>` +
    `<button type="button" class="md-code-copy">复制</button></div>` +
    `<pre><code class="${langClass}">${highlighted}</code></pre></div>`
  )
}

/**
 * 模型回复 markdown 渲染（聊天场景：单换行成段、自动链接、代码高亮）
 * 输出统一经 DOMPurify 清洗（script/事件属性/危险标签一律剥离）
 */
export const renderMarkdown = (source) => {
  const html = md.render(source || '')
  return DOMPurify.sanitize(html, {
    ADD_ATTR: ['target', 'rel'],
    FORBID_TAGS: ['style', 'script', 'iframe', 'frame', 'form', 'input', 'textarea', 'object', 'embed'],
    FORBID_ATTR: ['onerror', 'onclick', 'onload', 'onmouseover']
  })
}

/**
 * markdown 纯文本化（悬浮助手迷你面板等紧凑场景）：代码块取内容、
 * 链接取文字、标题/引用/强调标记剥除，列表项降为"· "行
 */
export const plainMarkdown = (source) =>
  String(source || '')
    .replace(/```[^\n]*\n?/g, '')
    .replace(/```/g, '')
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/^\s{0,3}#{1,6}\s+/gm, '')
    .replace(/^\s*>\s?/gm, '')
    .replace(/^\s*[-*+]\s+/gm, '· ')
    .replace(/^\s*\d+\.\s+/gm, '')
    .replace(/(\*\*|__|\*|~~|`)/g, '')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()

