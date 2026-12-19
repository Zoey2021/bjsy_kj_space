<template>
  <div class="tech-world">
    <header class="tw-header">
      <div class="header-main">
        <h1><span class="title-icon">🌐</span> 科技世界</h1>
        <p>以教师身份预览学生看到的商城与乐园。预览不会提交作业，也不会扣学生积分。</p>
      </div>
    </header>

    <div class="tw-body">
      <div class="cards">
        <button type="button" class="entry-card" @click="router.push('/teacher/python-lab')">
          <span class="entry-icon">🐍</span>
          <b>Python 实验室</b>
          <span class="entry-desc">上面写程序，下面看结果，用单步看每一行怎么运行。</span>
        </button>
        <div class="entry-card switch-card">
          <button type="button" class="entry-open" @click="router.push('/teacher/tech-world/scratch')">
            <span class="entry-icon">🧩</span>
            <b>编程作品社区</b>
            <span class="entry-desc">开关打开后，完成本课学习的学生才能进入。点进来可上传作品、审核投稿。</span>
          </button>
          <div class="entry-switch">
            <span>{{ scratchOpen ? '学生端开放中' : '学生端已关闭' }}</span>
            <el-switch
              v-model="scratchOpen"
              inline-prompt
              active-text="开"
              inactive-text="关"
              :loading="savingScratch"
              @change="onScratchSwitch"
            />
          </div>
        </div>
        <button type="button" class="entry-card" @click="router.push('/teacher/tech-world/mall')">
          <span class="entry-icon">🎁</span>
          <b>积分商城</b>
          <span class="entry-desc">星星、等级和奖品，按演示积分预览兑换流程。</span>
        </button>
        <div class="entry-card switch-card">
          <button type="button" class="entry-open" @click="router.push('/teacher/tech-world/mystery')">
            <span class="entry-icon">⌨️</span>
            <b>文字大作战</b>
            <span class="entry-desc">科技奥秘里的打字游戏。开关打开后，全班学生才能进入。</span>
          </button>
          <div class="entry-switch">
            <span>{{ typingOpen ? '学生端开放中' : '学生端已关闭' }}</span>
            <el-switch
              v-model="typingOpen"
              inline-prompt
              active-text="开"
              inactive-text="关"
              :loading="savingTyping"
              @change="onTypingSwitch"
            />
          </div>
        </div>
        <button type="button" class="entry-card" @click="router.push('/teacher/tech-world/park')">
          <span class="entry-icon">🎮</span>
          <b>游学乐园</b>
          <span class="entry-desc">打开游戏看看效果，预览模式不扣积分。</span>
        </button>
      </div>
      <p class="note">个人中心、学习记录和积分榜可在打开某一课后，用课时内快捷入口查看。</p>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getScratchSettings,
  getTypingBattleSettings,
  saveTeacherScratchSettings,
  saveTeacherTypingBattleSettings
} from '../../api'

const router = useRouter()
const typingOpen = ref(true)
const savingTyping = ref(false)
const scratchOpen = ref(true)
const savingScratch = ref(false)

const onScratchSwitch = async (val) => {
  savingScratch.value = true
  try {
    const res = await saveTeacherScratchSettings({ enabled: !!val })
    scratchOpen.value = res.data?.enabled !== false
    ElMessage.success(val ? '已打开。完成本课学习的学生可以进入' : '已关闭，学生暂时无法进入')
  } catch {
    scratchOpen.value = !val
  } finally {
    savingScratch.value = false
  }
}

const onTypingSwitch = async (val) => {
  savingTyping.value = true
  try {
    const res = await saveTeacherTypingBattleSettings({ enabled: !!val })
    typingOpen.value = res.data?.enabled !== false
    ElMessage.success(val ? '已对学生开放文字大作战' : '已关闭，学生暂时无法进入')
  } catch {
    typingOpen.value = !val
  } finally {
    savingTyping.value = false
  }
}

onMounted(async () => {
  try {
    const [typingRes, scratchRes] = await Promise.all([
      getTypingBattleSettings(),
      getScratchSettings()
    ])
    typingOpen.value = typingRes.data?.enabled !== false
    scratchOpen.value = scratchRes.data?.enabled !== false
  } catch {
    typingOpen.value = true
    scratchOpen.value = true
  }
})
</script>

<style scoped>
.tech-world {
  min-height: calc(100vh - 56px);
  background: #f5f3ff;
}
.tw-header {
  padding: 14px 20px 16px;
  background: linear-gradient(135deg, #5b4fc7 0%, #7c3aed 45%, #9333ea 100%);
  color: #fff;
  box-shadow: 0 4px 20px rgba(91, 79, 199, 0.35);
}
.header-main h1 {
  margin: 0 0 4px;
  font-size: 18px;
  font-weight: 700;
  display: flex;
  align-items: center;
  gap: 8px;
}
.title-icon { font-size: 20px; }
.header-main p {
  margin: 0;
  font-size: 12px;
  opacity: 0.9;
  line-height: 1.5;
  max-width: 720px;
}
.tw-body {
  padding: 16px 20px 28px;
  max-width: 920px;
}
.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.entry-card {
  text-align: left;
  border: 1px solid #e9e5ff;
  background: #fff;
  border-radius: 14px;
  padding: 18px 16px;
  cursor: pointer;
  box-shadow: 0 2px 12px rgba(91, 79, 199, 0.06);
  transition: border-color 0.15s ease, transform 0.15s ease;
}
.entry-card:hover {
  border-color: #7c3aed;
  transform: translateY(-1px);
}
.entry-icon {
  display: inline-block;
  font-size: 22px;
  margin-bottom: 8px;
}
.entry-card b {
  display: block;
  font-size: 16px;
  color: #312e81;
  margin-bottom: 6px;
}
.entry-card .entry-desc {
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}
.switch-card {
  display: flex;
  flex-direction: column;
  padding: 0;
  cursor: default;
}
.switch-card:hover { transform: none; }
.entry-open {
  text-align: left;
  border: 0;
  background: transparent;
  padding: 18px 16px 12px;
  cursor: pointer;
  font-family: inherit;
}
.entry-open b {
  display: block;
  font-size: 16px;
  color: #312e81;
  margin-bottom: 6px;
}
.entry-switch {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin: 0 12px 12px;
  padding-top: 10px;
  border-top: 1px solid #eef2ff;
  color: #4338ca;
  font-size: 13px;
  font-weight: 700;
}
.note {
  margin: 16px 0 0;
  font-size: 13px;
  color: #64748b;
  line-height: 1.6;
}
@media (max-width: 800px) {
  .cards { grid-template-columns: 1fr; }
}
</style>
