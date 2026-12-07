/**
 * AI 消息 Markdown 渲染
 *
 * 技术选型：
 * - markdown-it：主流 Markdown 解析器，支持标题/列表/代码块/引用/表格等标准语法
 * - highlight.js：代码块语法高亮（按需引入 common 语言包，控制包体）
 * - DOMPurify：渲染结果 XSS 过滤，与禁用内嵌 HTML 双保险
 *
 * 带缓存：流式输出期间打字机每帧只追加渲染当前消息，历史消息
 * 内容不变，命中缓存直接返回，避免整列表重复解析
 */
import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'
import hljs from 'highlight.js/lib/common'
import 'highlight.js/styles/github.css'

/** 代码块兜底 HTML 转义 */
function escapeHtml(code: string): string {
  return code
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

const md = new MarkdownIt({
  // 禁止内嵌原始 HTML，防止 XSS；链接自动识别；单个换行转 <br>，贴合聊天场景
  html: false,
  linkify: true,
  breaks: true,
  highlight(code: string, lang: string): string {
    if (lang && hljs.getLanguage(lang)) {
      try {
        return `<pre class="hljs"><code>${hljs.highlight(code, { language: lang, ignoreIllegals: true }).value}</code></pre>`
      } catch {
        // 高亮失败落回转义输出
      }
    }
    return `<pre class="hljs"><code>${escapeHtml(code)}</code></pre>`
  },
})

/** 渲染结果缓存：key 为原始文本 */
const mdCache = new Map<string, string>()

/** Markdown 文本转 HTML（含 XSS 过滤），空文本返回空串 */
export function renderMarkdown(text: string): string {
  if (!text) return ''
  const cached = mdCache.get(text)
  if (cached !== undefined) return cached
  const html = DOMPurify.sanitize(md.render(text))
  // 简单防膨胀：超过上限整体清空，聊天场景命中率高、代价可忽略
  if (mdCache.size > 200) mdCache.clear()
  mdCache.set(text, html)
  return html
}
