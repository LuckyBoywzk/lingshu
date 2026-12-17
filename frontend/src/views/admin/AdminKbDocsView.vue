<script setup lang="ts">
/**
 * 管理后台 · 知识库文档管理页
 *
 * 路由 /admin/kb/:id/docs，由知识库列表页点击名称或「文档管理」进入；
 * 页头（新增文档）+ 单一主卡片（搜索 + 结构化列表 + 底部分页）。
 *
 * 当前列表为前端占位演示数据（含新增/重命名/删除的本地更新），
 * 后端文档接口就绪后，将 loadDocs 换成 GET /api/document/list
 * （Result<IPage<DocumentVO>>）并把 keyword/page/pageSize 转为请求参数。
 */
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import DocCreateModal, { type DocCreatePayload } from './DocCreateModal.vue'
import DocRenameModal from './DocRenameModal.vue'
import DocDeleteModal from './DocDeleteModal.vue'
import { showToast } from '@/utils/toast'

const route = useRoute()

/** 知识库名称（列表页经 query 透传，缺失时用默认标题） */
const kbName = computed(() => {
  const raw = route.query.name
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' && value ? value : ''
})

/** 当前页文档列表（本地占位数据） */
interface DocItem {
  id: string
  name: string
  tags: string[]
  /** 占位数据直接用格式化好的时间串，接口接入后由后端字段转换 */
  createTime: string
  updateTime: string
}

const docList = ref<DocItem[]>([
  { id: 'doc-1', name: '产品快速入门指南', tags: ['产品', '入门'], createTime: '2026-12-17 10:20', updateTime: '2026-12-17 14:32' },
  { id: 'doc-2', name: 'API 接口参考手册', tags: ['开发', 'API'], createTime: '2026-12-16 09:12', updateTime: '2026-12-17 11:05' },
  { id: 'doc-3', name: '常见问题 FAQ 汇总', tags: ['支持', 'FAQ'], createTime: '2026-12-15 16:47', updateTime: '2026-12-16 10:21' },
  { id: 'doc-4', name: '数据安全与合规白皮书', tags: ['安全', '合规'], createTime: '2026-12-14 13:08', updateTime: '2026-12-15 18:40' },
  { id: 'doc-5', name: '版本发布说明 v2.3', tags: ['发布'], createTime: '2026-12-13 11:30', updateTime: '2026-12-13 11:30' },
  { id: 'doc-6', name: '用户协议与隐私政策', tags: ['法务', '合规'], createTime: '2026-12-11 15:02', updateTime: '2026-12-12 09:54' },
  { id: 'doc-7', name: '私有化部署运维手册', tags: ['部署', '运维'], createTime: '2026-12-10 17:26', updateTime: '2026-12-11 08:19' },
  { id: 'doc-8', name: '产品介绍与核心功能', tags: ['产品'], createTime: '2026-12-09 10:00', updateTime: '2026-12-10 16:44' },
])

/** 分页与搜索状态：搜索为前端实时过滤（占位数据），接口接入后转为服务端参数 */
const page = ref(1)
const pageSize = ref(5)
const keyword = ref('')

/** 搜索框 placeholder 与空态文案中的知识库名称兜底 */
const kbDisplay = computed(() => kbName.value || '当前知识库')

/** 按名称与标签实时过滤（输入即搜索，无防抖延迟） */
const filteredList = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return docList.value
  return docList.value.filter(
      (d) => d.name.toLowerCase().includes(kw) || d.tags.some((t) => t.toLowerCase().includes(kw)),
  )
})

/** 当前页切片数据（前端分页，接口接入后由服务端返回当前页记录） */
const pageList = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredList.value.slice(start, start + pageSize.value)
})

/** 关键词变化：重置回第 1 页 */
watch(keyword, () => {
  page.value = 1
})

/** 搜索按钮触发：给出结果数反馈（与知识库列表页口径一致） */
function handleSearch(): void {
  showToast(filteredList.value.length ? `找到 ${filteredList.value.length} 篇匹配文档` : '未找到匹配文档')
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  keyword.value = ''
}

/** 格式化当前时间：占位数据创建/更新时间使用 */
function nowStr(): string {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/** 新增文档弹窗显隐 */
const createOpen = ref(false)

/** 创建成功：本地插入到列表最前（按创建时间倒序口径）并提示 */
function handleCreated(payload: DocCreatePayload): void {
  docList.value.unshift({
    id: `doc-${Date.now()}`,
    name: payload.name,
    tags: payload.tags,
    createTime: nowStr(),
    updateTime: nowStr(),
  })
  createOpen.value = false
  showToast('文档创建成功')
}

/** 重命名 / 删除弹窗显隐与目标条目 */
const renameOpen = ref(false)
const deleteOpen = ref(false)
const activeDoc = ref<DocItem | null>(null)

function handleRename(doc: DocItem): void {
  activeDoc.value = doc
  renameOpen.value = true
}

/** 重命名成功：本地更新标题与更新时间 */
function handleRenamed(newName: string): void {
  if (activeDoc.value) {
    const target = docList.value.find((d) => d.id === activeDoc.value?.id)
    if (target) {
      target.name = newName
      target.updateTime = nowStr()
    }
  }
  renameOpen.value = false
  showToast('文档重命名成功')
}

function handleDelete(doc: DocItem): void {
  activeDoc.value = doc
  deleteOpen.value = true
}

/** 删除成功：本地移除；当前页删空且不在第 1 页时回退一页 */
function handleDeleted(): void {
  if (activeDoc.value) {
    docList.value = docList.value.filter((d) => d.id !== activeDoc.value?.id)
  }
  deleteOpen.value = false
  showToast('文档删除成功')
  if (pageList.value.length === 0 && page.value > 1) page.value -= 1
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="文档管理" :desc="`管理「${kbDisplay}」下的文档，内容将用于对话检索`">
      <button class="adm-btn adm-btn-primary" type="button" @click="createOpen = true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增文档
      </button>
    </AdminPageHead>

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 docs-card">
        <!-- 卡片顶部工具栏 -->
        <div class="docs-toolbar">
          <div class="docs-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                class="docs-search-input"
                type="text"
                placeholder="搜索文档名称或标签..."
                aria-label="搜索文档名称或标签"
                @keydown.enter="handleSearch"
            />
            <button v-if="keyword" class="docs-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
        </div>

        <!-- 列表视图：12 栅格结构化表格 -->
        <template v-if="pageList.length">
          <div class="docs-thead docs-grid">
            <span>文档信息</span>
            <span>创建与更新</span>
            <span class="docs-th-right">操作</span>
          </div>

          <ul class="docs-list">
            <li v-for="(d, index) in pageList" :key="d.id || `doc-${index}`" class="docs-row docs-grid">
              <!-- 文档信息 -->
              <div class="docs-info">
                <span class="docs-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z" />
                    <path d="M14 2v6h6" />
                    <line x1="9" y1="13" x2="15" y2="13" />
                    <line x1="9" y1="17" x2="13" y2="17" />
                  </svg>
                </span>
                <div class="docs-info-text">
                  <p class="docs-name">{{ d.name }}</p>
                  <div v-if="d.tags.length" class="docs-tags">
                    <span v-for="tag in d.tags" :key="tag" class="docs-tag">{{ tag }}</span>
                  </div>
                </div>
              </div>

              <!-- 创建与更新 -->
              <div class="docs-time">
                <p>创建于 {{ d.createTime }}</p>
                <p>更新于 {{ d.updateTime }}</p>
              </div>

              <!-- 操作区 -->
              <div class="docs-actions">
                <button class="docs-icon-btn" type="button" title="重命名" aria-label="重命名" @click="handleRename(d)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M17 3a2.85 2.85 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                  </svg>
                </button>
                <button class="docs-icon-btn docs-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(d)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M3 6h18" />
                    <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                    <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                  </svg>
                </button>
              </div>
            </li>
          </ul>
        </template>

        <!-- 搜索无结果空态：引导清空搜索 -->
        <div v-else-if="keyword.trim()" class="docs-empty" role="status">
          <p class="docs-empty-title">未找到与「{{ keyword.trim() }}」匹配的文档</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </div>

        <!-- 无文档空态 -->
        <div v-else class="docs-empty" role="status">
          <p class="docs-empty-title">「{{ kbDisplay }}」还没有文档</p>
          <button class="adm-btn adm-btn-primary" type="button" @click="createOpen = true">新增文档</button>
        </div>

        <!-- 底部分页栏 -->
        <CommonPagination
            v-model:page="page"
            v-model:page-size="pageSize"
            :total="filteredList.length"
            :show-jumper="false"
        />
      </article>
    </div>

    <!-- 新增文档弹窗 -->
    <DocCreateModal v-model:open="createOpen" @success="handleCreated" />

    <!-- 重命名文档弹窗 -->
    <DocRenameModal
        v-model:open="renameOpen"
        :current-name="activeDoc?.name ?? ''"
        @success="handleRenamed"
    />

    <!-- 删除文档确认弹窗 -->
    <DocDeleteModal
        v-model:open="deleteOpen"
        :doc-name="activeDoc?.name ?? ''"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与知识库列表卡片口径一致） */
.docs-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* ===== 工具栏 ===== */
.docs-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
  margin-bottom: 4px;
}

/* 搜索输入框：与知识库页搜索框同规格 */
.docs-search {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 300px;
  max-width: 100%;
  height: 36px;
  padding: 0 12px;
  background: var(--adm-bg, #f5f7fb);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
  color: var(--adm-text-3, #94a3b8);
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.docs-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.docs-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  font-family: inherit;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
}

/* 覆盖 admin.css 的 .adm-shell input:focus-visible 全局键盘焦点框：
   聚焦反馈由外层 .docs-search:focus-within 统一呈现 */
.docs-search-input:focus-visible {
  outline: none;
}

.docs-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 清空搜索按钮：搜索框内右侧轻量图标 */
.docs-search-clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.docs-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 12 栅格结构化表格 ===== */
.docs-grid {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 4fr) minmax(0, 3fr);
  gap: 16px;
  align-items: center;
}

.docs-thead {
  padding: 12px 4px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.docs-th-right {
  text-align: right;
}

.docs-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.docs-row {
  padding: 14px 4px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.docs-row:hover {
  background: #f8fafd;
}

/* --- 第一列：文档信息 --- */
.docs-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.docs-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 10px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.docs-info-text {
  flex: 1;
  min-width: 0;
}

.docs-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.docs-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
}

.docs-tag {
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 12px;
  white-space: nowrap;
}

/* --- 第二列：创建与更新 --- */
.docs-time p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第三列：操作区 --- */
.docs-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

/* 次要操作：轻量图标按钮（与知识库列表同规格） */
.docs-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.docs-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.docs-icon-danger:hover {
  background: #fef2f2;
  color: #dc2626;
}

/* ===== 空状态 ===== */
.docs-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 56px 24px;
  text-align: center;
}

.docs-empty-title {
  margin: 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .docs-grid {
    grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr);
    row-gap: 12px;
  }

  .docs-grid .docs-actions {
    grid-column: 2;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .docs-grid {
    grid-template-columns: 1fr;
  }

  .docs-grid .docs-actions {
    grid-column: auto;
    justify-content: flex-start;
  }

  .docs-th-right {
    text-align: left;
  }

  .docs-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .docs-row,
  .docs-icon-btn,
  .docs-search,
  .docs-search-clear {
    transition: none !important;
  }
}
</style>
