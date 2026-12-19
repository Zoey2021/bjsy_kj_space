<template>
  <div class="scratch-admin" v-loading="loading">
    <header class="hero">
      <div class="hero-top">
        <button type="button" class="back" @click="router.push('/teacher/tech-world')">← 科技世界</button>
        <div class="open-pill" :class="{ on: communityOpen, off: !communityOpen }">
          <span class="dot" />
          {{ communityOpen ? '学生端开放中' : '学生端已关闭' }}
        </div>
      </div>
      <div class="hero-main">
        <div class="hero-copy">
          <h1>编程作品社区</h1>
          <p>上传作品供学生试玩点赞，审核学生投稿；也可随时改名或关闭社区入口。</p>
        </div>
        <div class="hero-switch">
          <div class="switch-text">
            <b>对学生开放</b>
            <span>{{ communityOpen ? '完成本课学习的学生可以进入' : '学生看不到入口，也无法浏览投稿' }}</span>
          </div>
          <el-switch
            v-model="communityOpen"
            size="large"
            inline-prompt
            active-text="开"
            inactive-text="关"
            :loading="savingSwitch"
            @change="onSwitchChange"
          />
        </div>
      </div>
    </header>

    <div class="body">
      <section class="panel upload-panel">
        <div class="panel-head">
          <h2>上传并发布</h2>
          <span>上传后立即出现在学生社区</span>
        </div>
        <div class="upload-grid">
          <el-form label-position="top" class="upload-form" @submit.prevent>
            <el-form-item label="作品名称" required>
              <el-input v-model="form.title" maxlength="40" show-word-limit placeholder="例如：小猫接苹果" />
            </el-form-item>
            <el-form-item label="Scratch 文件（.sb3）" required>
              <label class="file-drop">
                <input type="file" accept=".sb3,application/octet-stream" @change="onFile" />
                <strong>{{ form.fileName || '点击选择 .sb3 文件' }}</strong>
                <em>Scratch：文件 → 保存到电脑</em>
              </label>
            </el-form-item>
            <el-button type="primary" class="publish-btn" :loading="publishing" @click="publish">
              上传并发布
            </el-button>
          </el-form>
        </div>
      </section>

      <section class="panel list-panel">
        <div class="tabs" role="tablist">
          <button
            v-for="t in tabs"
            :key="t.key"
            type="button"
            role="tab"
            :aria-selected="status === t.key"
            :class="{ on: status === t.key }"
            @click="changeStatus(t.key)"
          >
            {{ t.label }}
            <span v-if="counts[t.key] != null" class="n">{{ counts[t.key] }}</span>
          </button>
        </div>

        <div v-if="!list.length" class="empty">这一栏暂时没有作品。</div>

        <article v-for="item in list" :key="item.id" class="work-card">
          <div class="work-main">
            <div class="title-row">
              <h3>{{ item.title }}</h3>
              <span v-if="item.featured" class="tag feat">老师推荐</span>
              <span class="tag status" :data-st="item.status">{{ item.statusLabel }}</span>
            </div>
            <p class="meta">
              <span>{{ item.authorName || '同学' }}</span>
              <span v-if="item.className"> · {{ item.className }}</span>
              <span v-if="item.createdAt"> · {{ formatTime(item.createdAt) }}</span>
              <span v-if="item.likeCount != null"> · 点赞 {{ item.likeCount }}</span>
            </p>
            <p v-if="item.rejectReason" class="reason">退回原因：{{ item.rejectReason }}</p>
          </div>
          <div class="ops">
            <a
              v-if="item.id"
              class="link"
              :href="playHref(item)"
              target="_blank"
              rel="noopener"
            >试玩</a>
            <a
              v-if="item.id"
              class="link"
              :href="`/api/scratch/teacher/projects/${item.id}/sb3`"
              target="_blank"
              rel="noopener"
            >下载</a>
            <el-button size="small" plain :loading="busyId === item.id" @click="rename(item)">改名</el-button>
            <el-button
              v-if="item.status === 'pending' || item.status === 'rejected' || item.status === 'withdrawn'"
              type="primary"
              size="small"
              :loading="busyId === item.id"
              @click="doReview(item, 'approve')"
            >发布</el-button>
            <el-button
              v-if="item.status === 'pending'"
              size="small"
              :loading="busyId === item.id"
              @click="reject(item)"
            >退回</el-button>
            <el-button
              v-if="item.status === 'published'"
              type="warning"
              size="small"
              :loading="busyId === item.id"
              @click="doReview(item, 'withdraw')"
            >撤回</el-button>
          </div>
        </article>
      </section>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  saveTeacherScratchSettings,
  teacherScratchCounts,
  teacherScratchList,
  teacherScratchPublish,
  teacherScratchRename,
  teacherScratchReview,
  teacherScratchSettings
} from '../../api'

const router = useRouter()
const loading = ref(false)
const publishing = ref(false)
const savingSwitch = ref(false)
const communityOpen = ref(true)
const busyId = ref(null)
const status = ref('published')
const list = ref([])
const counts = ref({})
const form = reactive({ title: '', file: null, fileName: '' })
const tabs = [
  { key: 'published', label: '已发布' },
  { key: 'pending', label: '待审核' },
  { key: 'rejected', label: '已退回' },
  { key: 'withdrawn', label: '已撤回' }
]

const formatTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 19) : '')

const playHref = (item) => {
  const sb3 = item.status === 'published'
    ? `/api/scratch/projects/${item.id}/sb3`
    : `/api/scratch/teacher/projects/${item.id}/sb3`
  return `/scratch-player/index.html?sb3=${encodeURIComponent(sb3)}&fit=1`
}

const onFile = (e) => {
  const f = e.target.files && e.target.files[0]
  form.file = f || null
  form.fileName = f ? f.name : ''
}

const load = async () => {
  loading.value = true
  try {
    const [listRes, countRes, settingsRes] = await Promise.all([
      teacherScratchList(status.value),
      teacherScratchCounts(),
      teacherScratchSettings().catch(() => ({ data: { enabled: true } }))
    ])
    list.value = listRes.data || []
    counts.value = countRes.data || {}
    communityOpen.value = settingsRes.data?.enabled !== false
  } finally {
    loading.value = false
  }
}

const onSwitchChange = async (val) => {
  savingSwitch.value = true
  try {
    const res = await saveTeacherScratchSettings({ enabled: !!val })
    communityOpen.value = res.data?.enabled !== false
    ElMessage.success(val ? '已对学生开放编程作品社区' : '已关闭，学生暂时无法进入')
  } catch {
    communityOpen.value = !val
  } finally {
    savingSwitch.value = false
  }
}

const changeStatus = async (next) => {
  status.value = next
  await load()
}

const publish = async () => {
  if (!form.title.trim()) {
    ElMessage.warning('请填写作品名称')
    return
  }
  if (!form.file) {
    ElMessage.warning('请选择 .sb3 文件')
    return
  }
  publishing.value = true
  try {
    const res = await teacherScratchPublish(form.title.trim(), form.file)
    ElMessage.success(res.data?.message || '已发布到编程作品社区')
    form.title = ''
    form.file = null
    form.fileName = ''
    status.value = 'published'
    await load()
  } finally {
    publishing.value = false
  }
}

const rename = async (item) => {
  let title = ''
  try {
    const { value } = await ElMessageBox.prompt('请输入新的作品名称', '强制改名', {
      confirmButtonText: '保存',
      cancelButtonText: '取消',
      inputValue: item.title || '',
      inputPlaceholder: '1～40 个字',
      inputValidator: (v) => {
        const t = String(v || '').trim()
        if (!t) return '名称不能为空'
        if (t.length > 40) return '最多 40 个字'
        return true
      }
    })
    title = String(value || '').trim()
  } catch {
    return
  }
  if (!title || title === item.title) return
  busyId.value = item.id
  try {
    const res = await teacherScratchRename(item.id, title)
    ElMessage.success(res.data?.message || '作品名称已更新')
    await load()
  } finally {
    busyId.value = null
  }
}

const doReview = async (item, action) => {
  busyId.value = item.id
  try {
    const res = await teacherScratchReview(item.id, { action })
    ElMessage.success(res.data?.message || '已处理')
    await load()
  } finally {
    busyId.value = null
  }
}

const reject = async (item) => {
  let reason = ''
  try {
    const { value } = await ElMessageBox.prompt('可填写退回原因（选填）', '退回作品', {
      confirmButtonText: '确认退回',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：请补充说明或重新导出 sb3'
    })
    reason = value || ''
  } catch {
    return
  }
  busyId.value = item.id
  try {
    const res = await teacherScratchReview(item.id, { action: 'reject', reason })
    ElMessage.success(res.data?.message || '已退回')
    await load()
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.scratch-admin {
  min-height: calc(100vh - 56px);
  background:
    radial-gradient(720px 280px at 8% 0%, rgba(124, 58, 237, 0.12), transparent 60%),
    linear-gradient(180deg, #f5f3ff 0%, #eef2ff 42%, #f8fafc 100%);
}
.hero {
  padding: 16px 22px 20px;
  background: linear-gradient(135deg, #5b4fc7 0%, #7c3aed 48%, #9333ea 100%);
  color: #fff;
  box-shadow: 0 10px 28px rgba(91, 79, 199, 0.28);
}
.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}
.back {
  border: 0;
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  font-weight: 700;
  padding: 6px 12px;
  border-radius: 999px;
  cursor: pointer;
}
.back:hover { background: rgba(255, 255, 255, 0.22); }
.open-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 700;
  padding: 5px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
}
.open-pill .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #86efac;
  box-shadow: 0 0 0 3px rgba(134, 239, 172, 0.28);
}
.open-pill.off .dot {
  background: #fda4af;
  box-shadow: 0 0 0 3px rgba(253, 164, 175, 0.28);
}
.hero-main {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
}
.hero-copy h1 {
  margin: 0 0 6px;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: 0.02em;
}
.hero-copy p {
  margin: 0;
  max-width: 520px;
  font-size: 13px;
  line-height: 1.6;
  opacity: 0.92;
}
.hero-switch {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 14px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(6px);
  min-width: 280px;
}
.switch-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.switch-text b {
  font-size: 14px;
}
.switch-text span {
  font-size: 12px;
  opacity: 0.88;
  line-height: 1.4;
  max-width: 220px;
}
.body {
  max-width: 960px;
  margin: 0 auto;
  padding: 16px 16px 32px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.panel {
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #e9e5ff;
  border-radius: 18px;
  box-shadow: 0 10px 28px rgba(49, 46, 129, 0.06);
  overflow: hidden;
}
.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 18px 0;
}
.panel-head h2 {
  margin: 0;
  font-size: 16px;
  color: #312e81;
}
.panel-head span {
  font-size: 12px;
  color: #94a3b8;
}
.upload-grid { padding: 8px 18px 18px; }
.upload-form { max-width: 560px; }
.file-drop {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
  border: 1.5px dashed #c4b5fd;
  background: linear-gradient(180deg, #faf8ff, #f5f3ff);
  border-radius: 14px;
  padding: 16px 14px;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}
.file-drop:hover {
  border-color: #8b5cf6;
  background: #f3e8ff;
}
.file-drop input {
  position: absolute;
  opacity: 0;
  width: 0;
  height: 0;
}
.file-drop strong {
  color: #5b21b6;
  font-size: 14px;
}
.file-drop em {
  font-style: normal;
  color: #94a3b8;
  font-size: 12px;
}
.publish-btn { min-width: 132px; }
.list-panel { padding: 14px 14px 16px; }
.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.tabs button {
  border: 1px solid #e2e8f0;
  background: #fff;
  border-radius: 999px;
  padding: 7px 13px;
  cursor: pointer;
  font-weight: 700;
  color: #64748b;
  transition: all 0.15s ease;
}
.tabs button.on {
  background: linear-gradient(135deg, #6366f1, #7c3aed);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(99, 102, 241, 0.28);
}
.n {
  margin-left: 4px;
  background: #fee2e2;
  color: #b91c1c;
  border-radius: 999px;
  padding: 0 6px;
  font-size: 12px;
}
.tabs button.on .n {
  background: rgba(255, 255, 255, 0.24);
  color: #fff;
}
.empty {
  padding: 42px 20px;
  text-align: center;
  color: #94a3b8;
  background: #f8fafc;
  border-radius: 14px;
}
.work-card {
  display: flex;
  gap: 14px;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  background: #fff;
  border: 1px solid #ede9fe;
  border-radius: 14px;
  padding: 14px 16px;
  margin-bottom: 10px;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.work-card:hover {
  border-color: #c4b5fd;
  box-shadow: 0 8px 20px rgba(91, 79, 199, 0.08);
}
.title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 4px;
}
.title-row h3 {
  margin: 0;
  font-size: 16px;
  color: #312e81;
}
.tag {
  font-size: 11px;
  font-weight: 700;
  border-radius: 999px;
  padding: 2px 8px;
}
.tag.feat {
  color: #b45309;
  background: #ffedd5;
}
.tag.status {
  color: #475569;
  background: #f1f5f9;
}
.tag.status[data-st='published'] { color: #047857; background: #d1fae5; }
.tag.status[data-st='pending'] { color: #b45309; background: #ffedd5; }
.tag.status[data-st='rejected'] { color: #b91c1c; background: #fee2e2; }
.tag.status[data-st='withdrawn'] { color: #64748b; background: #e2e8f0; }
.meta {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}
.reason {
  margin: 6px 0 0 !important;
  color: #b91c1c !important;
  font-size: 13px;
}
.ops {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}
.link {
  color: #5b4fc7;
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
  padding: 4px 2px;
}
.link:hover { color: #7c3aed; }

@media (max-width: 720px) {
  .hero { padding: 14px 14px 16px; }
  .hero-copy h1 { font-size: 20px; }
  .hero-switch { width: 100%; min-width: 0; }
  .body { padding: 12px 10px 28px; }
}
</style>
