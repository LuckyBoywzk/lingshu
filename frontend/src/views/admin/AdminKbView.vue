<script setup lang="ts">
/**
 * 管理后台 · 知识库页：顶部操作区（新增知识库）+ 搜索筛选卡 + 知识库列表。
 * 列表数据当前为前端演示占位，待后端知识库接口就绪后接入真实数据。
 */
import { computed, ref, watch } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import CommonSearchBar from '@/components/CommonSearchBar.vue'

interface KbItem {
  id: number
  name: string
  desc: string
  docs: number
  chunks: number
  status: 'ready' | 'pending'
  updatedAt: string
}

/** 知识库列表演示数据（待后端接口替换） */
const kbList = ref<KbItem[]>([
  { id: 1, name: '产品知识库', desc: '产品说明与常见问题文档', docs: 42, chunks: 864, status: 'ready', updatedAt: '今天 14:20' },
  { id: 2, name: '技术文档库', desc: '接口文档与开发指南', docs: 58, chunks: 1123, status: 'ready', updatedAt: '昨天 18:42' },
  { id: 3, name: '运营素材库', desc: '活动文案与运营素材', docs: 28, chunks: 444, status: 'pending', updatedAt: '12-14 09:30' },
  { id: 4, name: '客户服务知识库', desc: '客服话术与售后流程', docs: 36, chunks: 712, status: 'ready', updatedAt: '12-13 16:08' },
  { id: 5, name: '培训资料库', desc: '新员工培训课程与讲义', docs: 19, chunks: 356, status: 'ready', updatedAt: '12-12 10:45' },
  { id: 6, name: '法务合规库', desc: '合同模板与合规制度', docs: 24, chunks: 503, status: 'pending', updatedAt: '12-11 15:22' },
  { id: 7, name: '市场研究库', desc: '行业报告与竞品分析', docs: 47, chunks: 930, status: 'ready', updatedAt: '12-10 11:17' },
  { id: 8, name: '内部制度库', desc: '行政制度与流程规范', docs: 31, chunks: 588, status: 'ready', updatedAt: '12-09 09:54' },
])

/**
 * 分页状态：列表当前为前端演示数据，接后端后改为把 page/pageSize
 * 作为请求参数由服务端分页，CommonPagination 的用法保持不变。
 */
const page = ref(1)
const pageSize = ref(5)

/**
 * 搜索与筛选：关键词对名称/描述实时匹配，状态为可选筛选条件。
 * 接后端后改为把 keyword/status 作为请求参数由服务端过滤。
 */
const keyword = ref('')
const statusFilter = ref<string>('all')

const filteredList = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return kbList.value.filter((k) => {
    const hitKeyword =
      !kw || k.name.toLowerCase().includes(kw) || k.desc.toLowerCase().includes(kw)
    const hitStatus = statusFilter.value === 'all' || k.status === statusFilter.value
    return hitKeyword && hitStatus
  })
})

/** 联想建议：命中关键词的知识库名称（去重取前 5 个） */
const suggestions = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return []
  const names = kbList.value
    .filter((k) => k.name.toLowerCase().includes(kw) || k.desc.toLowerCase().includes(kw))
    .map((k) => k.name)
  return Array.from(new Set(names)).slice(0, 5)
})

/** 关键词或筛选变化时回到第 1 页，避免停留在越界页码 */
watch([keyword, statusFilter], () => {
  page.value = 1
})

const pagedList = computed(() =>
  filteredList.value.slice((page.value - 1) * pageSize.value, page.value * pageSize.value),
)

/** 操作提示 toast */
const toast = ref('')
let toastTimer: ReturnType<typeof setTimeout> | undefined

function showToast(msg: string): void {
  toast.value = msg
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => (toast.value = ''), 2400)
}

/** 新增知识库：点击反馈；创建流程待后端接口就绪后接入 */
function handleCreate(): void {
  showToast('知识库创建功能即将上线')
}

/** 条目操作：详情页待后端接口就绪后接入 */
function handleOpen(item: KbItem): void {
  showToast(`「${item.name}」详情页开发中`)
}

/** 搜索按钮触发：给出结果数反馈 */
function handleSearch(): void {
  showToast(filteredList.value.length ? `找到 ${filteredList.value.length} 个匹配的知识库` : '未找到匹配的知识库')
}

/** 清空搜索与筛选，恢复完整列表 */
function resetSearch(): void {
  keyword.value = ''
  statusFilter.value = 'all'
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部操作区 -->
    <AdminPageHead title="知识库" desc="管理用于对话检索的知识库与文档">
      <button class="adm-btn adm-btn-primary" type="button" @click="handleCreate">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增知识库
      </button>
    </AdminPageHead>

    <!-- 内容展示区 -->
    <div class="adm-grid">
      <!-- 搜索筛选功能卡 -->
      <article class="adm-card adm-span-12">
        <CommonSearchBar
          v-model="keyword"
          :suggestions="suggestions"
          placeholder="搜索知识库名称或描述"
          @search="handleSearch"
        >
          <template #filters>
            <select v-model="statusFilter" class="adm-input" aria-label="状态筛选">
              <option value="all">全部状态</option>
              <option value="ready">已就绪</option>
              <option value="pending">解析中</option>
            </select>
          </template>
        </CommonSearchBar>
      </article>

      <!-- 知识库列表 -->
      <article class="adm-card adm-span-12">
        <header class="adm-card-head adm-card-head-row">
          <div>
            <h2 class="adm-card-title">知识库列表</h2>
            <span class="adm-card-sub">共 {{ filteredList.length }} 个知识库</span>
          </div>
        </header>

        <ul v-if="pagedList.length" class="kb-list">
          <li v-for="k in pagedList" :key="k.id" class="kb-row">
            <div class="kb-main">
              <p class="kb-name">{{ k.name }}</p>
              <p class="kb-desc">{{ k.desc }}</p>
            </div>
            <div class="kb-figures">
              <div class="kb-figure">
                <b>{{ k.docs }}</b>
                <span>文档</span>
              </div>
              <div class="kb-figure">
                <b>{{ k.chunks }}</b>
                <span>分块</span>
              </div>
            </div>
            <span class="adm-chip" :class="k.status === 'ready' ? 'chip-green' : 'chip-orange'">
              {{ k.status === 'ready' ? '已就绪' : '解析中' }}
            </span>
            <span class="kb-time">{{ k.updatedAt }}</span>
            <button class="adm-btn adm-btn-ghost adm-btn-sm" type="button" @click="handleOpen(k)">管理</button>
          </li>
        </ul>

        <!-- 搜索无结果：引导清空筛选 -->
        <div v-else-if="filteredList.length === 0 && kbList.length > 0" class="kb-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="11" cy="11" r="8" />
            <line x1="21" y1="21" x2="16.65" y2="16.65" />
          </svg>
          <p class="kb-empty-title">未找到匹配的知识库</p>
          <p class="kb-empty-desc">换个关键词试试，或清空搜索条件查看全部</p>
          <button class="adm-btn adm-btn-ghost adm-btn-sm" type="button" @click="resetSearch">清空搜索</button>
        </div>

        <!-- 空状态：无知识库时的引导 -->
        <div v-else class="kb-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <ellipse cx="12" cy="5" rx="9" ry="3" />
            <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" />
            <path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3" />
          </svg>
          <p class="kb-empty-title">暂无知识库</p>
          <p class="kb-empty-desc">点击右上角「新增知识库」创建第一个知识库</p>
        </div>

        <!-- 分页：通用组件，页码/条数/跳转可配置 -->
        <CommonPagination v-model:page="page" v-model:page-size="pageSize" :total="filteredList.length" />
      </article>
    </div>

    <!-- 操作反馈 toast -->
    <Transition name="adm-toast">
      <div v-if="toast" class="adm-toast" role="status" aria-live="polite">{{ toast }}</div>
    </Transition>
  </div>
</template>

<style scoped>
/* ===== 知识库列表 ===== */
.kb-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.kb-row {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 14px 4px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.kb-row:last-child {
  border-bottom: none;
}

.kb-row:hover {
  background: #f8fafd;
}

.kb-main {
  flex: 1;
  min-width: 180px;
}

.kb-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.kb-desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 核心数据指标：数字加粗等宽 */
.kb-figures {
  display: flex;
  align-items: center;
  gap: 28px;
  flex: none;
}

.kb-figure {
  min-width: 48px;
  text-align: right;
}

.kb-figure b {
  display: block;
  font-size: 16px;
  font-weight: 700;
  color: var(--adm-text, #0f172a);
  font-variant-numeric: tabular-nums;
}

.kb-figure span {
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.kb-time {
  flex: none;
  width: 92px;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  font-variant-numeric: tabular-nums;
  text-align: right;
}

/* ===== 空状态 ===== */
.kb-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.kb-empty-title {
  margin: 10px 0 0;
  font-size: 15px;
  font-weight: 500;
  color: var(--adm-text-2, #64748b);
}

.kb-empty-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

/* ===== 窄屏适配：列表行换行堆叠 ===== */
@media (max-width: 900px) {
  .kb-row {
    flex-wrap: wrap;
    gap: 12px 20px;
  }

  .kb-main {
    flex: 1 1 100%;
  }

  .kb-time {
    width: auto;
    text-align: left;
  }
}
</style>
